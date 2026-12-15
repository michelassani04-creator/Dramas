// Dramas — API + back-office. Aucune dépendance : Node 18+ suffit.
// Lancer :  ADMIN_PASSWORD="votre-mot-de-passe" node server.js
const http = require('http');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const PORT = process.env.PORT || 8080;
let ADMIN_PASSWORD = process.env.ADMIN_PASSWORD || '';
if (!ADMIN_PASSWORD) {
  ADMIN_PASSWORD = crypto.randomBytes(9).toString('base64url');
  console.log('ADMIN_PASSWORD non défini. Mot de passe temporaire :', ADMIN_PASSWORD);
}
const DATA_DIR = process.env.DATA_DIR || path.join(__dirname, 'data');
const DB_FILE = path.join(DATA_DIR, 'db.json');
fs.mkdirSync(DATA_DIR, { recursive: true });

const defaults = {
  nextId: 1,
  series: [],
  packs: [],
  vipPlans: [],
  promoCodes: [],
  settings: {
    adDailyCap: 3,
    checkinRewards: [5, 10, 10, 15, 15, 20, 50],
    genres: [],
    currency: 'USD',
  },
};
// Stockage : si DATABASE_URL est défini (Postgres externe gratuit : Neon, Supabase...), les données y sont
// conservées même si l'hébergeur redémarre. Sinon, simple fichier local (développement, Termux).
const DATABASE_URL = process.env.DATABASE_URL || '';
let pool = null;
if (DATABASE_URL) {
  const { Pool } = require('pg');
  pool = new Pool({ connectionString: DATABASE_URL, ssl: { rejectUnauthorized: false }, max: 3 });
}

let db = JSON.parse(JSON.stringify(defaults));
let saving = Promise.resolve();

function save() {
  if (pool) {
    const json = JSON.stringify(db);
    saving = saving
      .then(() => pool.query(
        "INSERT INTO kv (k, v) VALUES ('db', $1) ON CONFLICT (k) DO UPDATE SET v = EXCLUDED.v", [json]))
      .catch((e) => console.error('Sauvegarde en base échouée :', e.message));
    return;
  }
  const tmp = DB_FILE + '.tmp';
  fs.writeFileSync(tmp, JSON.stringify(db, null, 2));
  fs.renameSync(tmp, DB_FILE);
}

async function loadDb() {
  if (pool) {
    await pool.query('CREATE TABLE IF NOT EXISTS kv (k text PRIMARY KEY, v jsonb NOT NULL)');
    const r = await pool.query("SELECT v FROM kv WHERE k = 'db'");
    if (r.rows[0]) db = { ...defaults, ...r.rows[0].v }; else save();
    console.log('Stockage : base Postgres externe');
  } else {
    try { db = { ...defaults, ...JSON.parse(fs.readFileSync(DB_FILE, 'utf8')) }; } catch (_) { save(); }
    console.log('Stockage : fichier local', DB_FILE);
  }
}

// ---------- Auth admin ----------
const sessions = new Map(); // token -> expiry
const fails = new Map();    // ip -> {n, until}
function safeEq(a, b) {
  const x = crypto.createHash('sha256').update(String(a)).digest();
  const y = crypto.createHash('sha256').update(String(b)).digest();
  return crypto.timingSafeEqual(x, y);
}
function isAdmin(req) {
  const t = (req.headers.authorization || '').replace('Bearer ', '');
  const exp = sessions.get(t);
  if (!exp || exp < Date.now()) { sessions.delete(t); return false; }
  return true;
}

// ---------- Helpers ----------
function send(res, code, body, type = 'application/json; charset=utf-8') {
  res.writeHead(code, { 'Content-Type': type, 'Access-Control-Allow-Origin': '*', 'Access-Control-Allow-Headers': 'Content-Type, Authorization', 'Access-Control-Allow-Methods': 'GET,POST,PUT,DELETE,OPTIONS' });
  res.end(typeof body === 'string' ? body : JSON.stringify(body));
}
function readBody(req) {
  return new Promise((resolve, reject) => {
    let d = '';
    req.on('data', (c) => { d += c; if (d.length > 5e6) { reject(new Error('too big')); req.destroy(); } });
    req.on('end', () => { try { resolve(d ? JSON.parse(d) : {}); } catch (e) { reject(e); } });
  });
}
const str = (v, max = 5000) => String(v ?? '').slice(0, max);
const num = (v, d = 0) => (Number.isFinite(Number(v)) ? Number(v) : d);

function cleanEpisodes(list) {
  return (Array.isArray(list) ? list : []).map((e, i) => ({
    number: i + 1,
    title: str(e.title, 200),
    videoUrl: str(e.videoUrl, 1000),
    subtitleUrl: str(e.subtitleUrl, 1000),
    price: Math.max(0, Math.floor(num(e.price, 0))), // 0 = gratuit
    publishAt: str(e.publishAt, 40),
  }));
}
function cleanSeries(b, id, old = {}) {
  return {
    id,
    title: str(b.title, 200),
    originalTitle: str(b.originalTitle, 200),
    genre: str(b.genre, 200),
    synopsis: str(b.synopsis, 3000),
    actors: str(b.actors, 500),
    badge: str(b.badge, 20),
    posterUrl: str(b.posterUrl, 1000),
    bannerUrl: str(b.bannerUrl, 1000),
    status: b.status === 'published' ? 'published' : 'draft',
    featured: !!b.featured,
    likes: Math.max(0, Math.floor(num(b.likes, old.likes || 0))),
    episodes: b.episodes ? cleanEpisodes(b.episodes) : old.episodes || [],
    createdAt: old.createdAt || new Date().toISOString(),
  };
}

function publicCatalog() {
  const now = Date.now();
  return {
    config: {
      currency: db.settings.currency,
      genres: db.settings.genres,
      adDailyCap: db.settings.adDailyCap,
      checkinRewards: db.settings.checkinRewards,
      packs: db.packs,
      vipPlans: db.vipPlans,
    },
    series: db.series
      .filter((s) => s.status === 'published')
      .map((s) => ({
        ...s,
        episodes: s.episodes.filter((e) => !e.publishAt || Date.parse(e.publishAt) <= now),
      })),
  };
}

// ---------- Routes ----------
const server = http.createServer(async (req, res) => {
  try {
    const url = new URL(req.url, 'http://x');
    const p = url.pathname;
    if (req.method === 'OPTIONS') return send(res, 204, '');

    if (p === '/' || p === '/admin') {
      return send(res, 200, fs.readFileSync(path.join(__dirname, 'public', 'admin.html'), 'utf8'), 'text/html; charset=utf-8');
    }
    if (p === '/health') return send(res, 200, { ok: true });

    // --- Public (app mobile)
    if (p === '/api/catalog' && req.method === 'GET') return send(res, 200, publicCatalog());

    if (p === '/api/promo/redeem' && req.method === 'POST') {
      const b = await readBody(req);
      const code = str(b.code, 40).trim().toUpperCase();
      const device = str(b.deviceId, 80);
      if (!device) return send(res, 400, { error: 'deviceId requis' });
      const c = db.promoCodes.find((x) => str(x.code).toUpperCase() === code);
      if (!c) return send(res, 404, { error: 'Code invalide' });
      if (c.expiresAt && Date.parse(c.expiresAt) < Date.now()) return send(res, 410, { error: 'Code expiré' });
      c.usedBy = c.usedBy || [];
      if (c.usedBy.includes(device)) return send(res, 409, { error: 'Code déjà utilisé' });
      if (c.maxUses && c.usedBy.length >= c.maxUses) return send(res, 410, { error: 'Code épuisé' });
      c.usedBy.push(device);
      save();
      return send(res, 200, { reward: c.reward });
    }

    // --- Admin
    if (p === '/api/admin/login' && req.method === 'POST') {
      const ip = req.socket.remoteAddress;
      const f = fails.get(ip) || { n: 0, until: 0 };
      if (f.until > Date.now()) return send(res, 429, { error: 'Trop de tentatives, réessayez plus tard' });
      const b = await readBody(req);
      if (!safeEq(b.password, ADMIN_PASSWORD)) {
        f.n += 1;
        if (f.n >= 5) { f.until = Date.now() + 5 * 60 * 1000; f.n = 0; }
        fails.set(ip, f);
        return send(res, 401, { error: 'Mot de passe incorrect' });
      }
      fails.delete(ip);
      const token = crypto.randomBytes(24).toString('hex');
      sessions.set(token, Date.now() + 12 * 3600 * 1000);
      return send(res, 200, { token });
    }

    if (p.startsWith('/api/admin/')) {
      if (!isAdmin(req)) return send(res, 401, { error: 'Non autorisé' });

      if (p === '/api/admin/db' && req.method === 'GET') return send(res, 200, db);

      if (p === '/api/admin/settings' && req.method === 'PUT') {
        const b = await readBody(req);
        db.settings = {
          adDailyCap: Math.max(0, Math.floor(num(b.adDailyCap, 3))),
          checkinRewards: (b.checkinRewards || []).map((x) => Math.max(0, Math.floor(num(x)))).slice(0, 7),
          genres: (b.genres || []).map((g) => str(g, 40)).filter(Boolean),
          currency: str(b.currency || 'USD', 5),
        };
        save();
        return send(res, 200, db.settings);
      }

      if (p === '/api/admin/packs' && req.method === 'PUT') {
        const b = await readBody(req);
        db.packs = (b || []).map((x, i) => ({
          id: str(x.id || 'pack_' + (i + 1), 60),
          tokens: Math.max(0, Math.floor(num(x.tokens))),
          bonus: Math.max(0, Math.floor(num(x.bonus))),
          priceUsd: Math.max(0, num(x.priceUsd)),
          label: str(x.label, 40),
        }));
        save();
        return send(res, 200, db.packs);
      }

      if (p === '/api/admin/vip' && req.method === 'PUT') {
        const b = await readBody(req);
        db.vipPlans = (b || []).map((x, i) => ({
          id: str(x.id || 'vip_' + (i + 1), 60),
          name: str(x.name, 60),
          days: Math.max(1, Math.floor(num(x.days, 7))),
          priceUsd: Math.max(0, num(x.priceUsd)),
        }));
        save();
        return send(res, 200, db.vipPlans);
      }

      if (p === '/api/admin/promo' && req.method === 'PUT') {
        const b = await readBody(req);
        db.promoCodes = (b || []).map((x) => {
          const old = db.promoCodes.find((o) => o.code === x.code) || {};
          return {
            code: str(x.code, 40).trim().toUpperCase(),
            reward: Math.max(0, Math.floor(num(x.reward))),
            maxUses: Math.max(0, Math.floor(num(x.maxUses))),
            expiresAt: str(x.expiresAt, 40),
            usedBy: old.usedBy || [],
          };
        }).filter((x) => x.code);
        save();
        return send(res, 200, db.promoCodes);
      }

      if (p === '/api/admin/series' && req.method === 'POST') {
        const b = await readBody(req);
        const s = cleanSeries(b, db.nextId++);
        db.series.push(s);
        save();
        return send(res, 201, s);
      }

      const m = p.match(/^\/api\/admin\/series\/(\d+)$/);
      if (m) {
        const idx = db.series.findIndex((s) => s.id === Number(m[1]));
        if (idx < 0) return send(res, 404, { error: 'Série introuvable' });
        if (req.method === 'PUT') {
          const b = await readBody(req);
          db.series[idx] = cleanSeries(b, db.series[idx].id, db.series[idx]);
          save();
          return send(res, 200, db.series[idx]);
        }
        if (req.method === 'DELETE') {
          db.series.splice(idx, 1);
          save();
          return send(res, 200, { ok: true });
        }
      }
    }

    send(res, 404, { error: 'Not found' });
  } catch (e) {
    send(res, 400, { error: 'Requête invalide' });
  }
});

loadDb()
  .then(() => server.listen(PORT, () => console.log('Dramas API + admin sur le port', PORT)))
  .catch((e) => { console.error('Démarrage impossible :', e.message); process.exit(1); });
