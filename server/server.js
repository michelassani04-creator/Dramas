// Dramas — API + back-office. Node 18+.
// Lancer :  ADMIN_PASSWORD="votre-mot-de-passe" node server.js
// Stockage : DATABASE_URL (Postgres externe) si défini, sinon fichier local data/db.json.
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
  views: {}, // { [seriesId]: { total, days: { 'YYYY-MM-DD': n } } }
  settings: {
    adDailyCap: 3,
    checkinRewards: [5, 10, 10, 15, 15, 20, 50],
    genres: [],
    currency: 'USD',
    categoryGroups: [],
    topSections: [],
    chestPoints: 100,
    tasks: [],
    pointItems: [],
    termsUrl: '',
    privacyUrl: '',
    supportEmail: '',
    supportUrl: '',
    onboarding: [],
  },
};

// ---------- Stockage ----------
const DATABASE_URL = process.env.DATABASE_URL || '';
let pool = null;
if (DATABASE_URL) {
  const { Pool } = require('pg');
  pool = new Pool({ connectionString: DATABASE_URL, ssl: { rejectUnauthorized: false }, max: 3 });
}

let db = JSON.parse(JSON.stringify(defaults));
let saving = Promise.resolve();
let saveTimer = null;

function normalize() {
  db = { ...defaults, ...db };
  db.settings = { ...defaults.settings, ...(db.settings || {}) };
  if (!db.views || typeof db.views !== 'object') db.views = {};
}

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
// Les compteurs de vues sont enregistrés par lots (au plus toutes les 20 s).
function scheduleSave() {
  if (saveTimer) return;
  saveTimer = setTimeout(() => { saveTimer = null; save(); }, 20000);
}

async function loadDb() {
  if (pool) {
    await pool.query('CREATE TABLE IF NOT EXISTS kv (k text PRIMARY KEY, v jsonb NOT NULL)');
    const r = await pool.query("SELECT v FROM kv WHERE k = 'db'");
    if (r.rows[0]) db = r.rows[0].v;
    normalize();
    if (!r.rows[0]) save();
    console.log('Stockage : base Postgres externe');
  } else {
    try { db = JSON.parse(fs.readFileSync(DB_FILE, 'utf8')); normalize(); }
    catch (_) { normalize(); save(); }
    console.log('Stockage : fichier local', DB_FILE);
  }
}

process.on('SIGTERM', async () => {
  try { if (saveTimer) { clearTimeout(saveTimer); saveTimer = null; } save(); await saving; } catch (_) {}
  process.exit(0);
});

// ---------- Vues ----------
function dateStr(offsetDays = 0) {
  return new Date(Date.now() - offsetDays * 86400000).toISOString().slice(0, 10);
}
function viewStats(id) {
  const v = db.views[id];
  const out = { total: 0, day: 0, week: 0, month: 0, year: 0 };
  if (!v) return out;
  out.total = v.total || 0;
  const c = { day: dateStr(0), week: dateStr(6), month: dateStr(29), year: dateStr(364) };
  for (const [d, n] of Object.entries(v.days || {})) {
    if (d >= c.day) out.day += n;
    if (d >= c.week) out.week += n;
    if (d >= c.month) out.month += n;
    if (d >= c.year) out.year += n;
  }
  return out;
}
const seenToday = new Set();
let seenDay = '';
function addView(id, device) {
  const day = dateStr(0);
  if (seenDay !== day || seenToday.size > 200000) { seenToday.clear(); seenDay = day; }
  const k = device + ':' + id;
  if (seenToday.has(k)) return;
  seenToday.add(k);
  const v = db.views[id] || (db.views[id] = { total: 0, days: {} });
  v.total += 1;
  v.days[day] = (v.days[day] || 0) + 1;
  const cutoff = dateStr(400);
  for (const d of Object.keys(v.days)) if (d < cutoff) delete v.days[d];
  scheduleSave();
}

// ---------- Auth admin ----------
const sessions = new Map();
const fails = new Map();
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
const int = (v, d = 0) => Math.max(0, Math.floor(num(v, d)));
const httpUrl = (v) => { const s = str(v, 500).trim(); return /^https?:\/\//i.test(s) ? s : ''; };
const list = (v, max = 40, n = 30) => (Array.isArray(v) ? v : str(v).split(','))
  .map((x) => str(x, max).trim()).filter(Boolean).slice(0, n);

const AUDIENCES = ['', 'Hommes', 'Femmes', 'LGBTQ+'];
const TASK_KINDS = ['ads', 'reserve', 'link', 'notif', 'email', 'invite'];

function cleanEpisodes(l) {
  return (Array.isArray(l) ? l : []).map((e, i) => ({
    number: i + 1,
    title: str(e.title, 200),
    videoUrl: str(e.videoUrl, 1000),
    subtitleUrl: str(e.subtitleUrl, 1000),
    price: int(e.price),
    publishAt: str(e.publishAt, 40),
  }));
}
function cleanSeries(b, id, old = {}) {
  return {
    id,
    title: str(b.title, 200),
    originalTitle: str(b.originalTitle, 200),
    genre: str(b.genre, 200),
    tags: list(b.tags),
    studio: str(b.studio, 80).trim(),
    synopsis: str(b.synopsis, 3000),
    actors: str(b.actors, 500),
    badge: str(b.badge, 20),
    posterUrl: str(b.posterUrl, 1000),
    bannerUrl: str(b.bannerUrl, 1000),
    status: b.status === 'published' ? 'published' : 'draft',
    featured: !!b.featured,
    dubbed: !!b.dubbed,
    anime: !!b.anime,
    vipOnly: !!b.vipOnly,
    audience: AUDIENCES.includes(b.audience) ? b.audience : '',
    releaseAt: str(b.releaseAt, 40),
    offerPercent: Math.min(90, int(b.offerPercent)),
    likes: int(b.likes, old.likes || 0),
    episodes: b.episodes ? cleanEpisodes(b.episodes) : old.episodes || [],
    createdAt: old.createdAt || new Date().toISOString(),
  };
}

function publicCatalog() {
  const now = Date.now();
  const s = db.settings;
  return {
    config: {
      currency: s.currency,
      genres: s.genres,
      adDailyCap: s.adDailyCap,
      checkinRewards: s.checkinRewards,
      packs: db.packs,
      vipPlans: db.vipPlans,
      categoryGroups: s.categoryGroups,
      topSections: s.topSections,
      chestPoints: s.chestPoints,
      tasks: s.tasks,
      pointItems: s.pointItems,
      termsUrl: s.termsUrl,
      privacyUrl: s.privacyUrl,
      supportEmail: s.supportEmail || '',
      supportUrl: s.supportUrl || '',
      onboarding: s.onboarding || [],
    },
    series: db.series
      .filter((x) => x.status === 'published')
      .map((x) => {
        const soon = !!x.releaseAt && Date.parse(x.releaseAt) > now;
        const v = viewStats(x.id);
        return {
          ...x,
          comingSoon: soon,
          episodes: soon ? [] : (x.episodes || []).filter((e) => !e.publishAt || Date.parse(e.publishAt) <= now),
          views: v.total, viewsDay: v.day, viewsWeek: v.week, viewsMonth: v.month, viewsYear: v.year,
        };
      }),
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

    // --- Public (application mobile)
    if (p === '/api/catalog' && req.method === 'GET') return send(res, 200, publicCatalog());

    if (p === '/api/view' && req.method === 'POST') {
      const b = await readBody(req);
      const id = int(b.seriesId);
      const device = str(b.deviceId, 80);
      if (device && db.series.some((s) => s.id === id && s.status === 'published')) addView(id, device);
      return send(res, 200, { ok: true });
    }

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
          adDailyCap: int(b.adDailyCap, 3),
          checkinRewards: (Array.isArray(b.checkinRewards) ? b.checkinRewards : []).map((x) => int(x)).slice(0, 7),
          genres: list(b.genres),
          currency: str(b.currency || 'USD', 5),
          categoryGroups: (Array.isArray(b.categoryGroups) ? b.categoryGroups : [])
            .map((g) => list(g)).filter((g) => g.length).slice(0, 6),
          topSections: list(b.topSections, 40, 10),
          chestPoints: int(b.chestPoints),
          tasks: (Array.isArray(b.tasks) ? b.tasks : []).map((t) => ({
            id: str(t.id, 40).trim() || crypto.randomBytes(4).toString('hex'),
            title: str(t.title, 80),
            reward: int(t.reward),
            kind: TASK_KINDS.includes(t.kind) ? t.kind : 'link',
            url: httpUrl(t.url),
            limit: int(t.limit),
          })).filter((t) => t.title).slice(0, 20),
          pointItems: (Array.isArray(b.pointItems) ? b.pointItems : []).map((t) => ({
            id: str(t.id, 40).trim() || crypto.randomBytes(4).toString('hex'),
            title: str(t.title, 80),
            points: int(t.points),
            days: Math.max(1, int(t.days, 1)),
          })).filter((t) => t.title).slice(0, 20),
          termsUrl: httpUrl(b.termsUrl),
          privacyUrl: httpUrl(b.privacyUrl),
          supportEmail: /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(str(b.supportEmail, 120).trim()) ? str(b.supportEmail, 120).trim() : '',
          supportUrl: httpUrl(b.supportUrl),
          onboarding: (Array.isArray(b.onboarding) ? b.onboarding : [])
            .map((o) => ({ title: str(o.title, 60), text: str(o.text, 160) })).filter((o) => o.title).slice(0, 5),
        };
        save();
        return send(res, 200, db.settings);
      }

      if (p === '/api/admin/packs' && req.method === 'PUT') {
        const b = await readBody(req);
        db.packs = (Array.isArray(b) ? b : []).map((x, i) => ({
          id: str(x.id || 'pack_' + (i + 1), 60),
          tokens: int(x.tokens),
          bonus: int(x.bonus),
          priceUsd: Math.max(0, num(x.priceUsd)),
          label: str(x.label, 40),
        }));
        save();
        return send(res, 200, db.packs);
      }

      if (p === '/api/admin/vip' && req.method === 'PUT') {
        const b = await readBody(req);
        db.vipPlans = (Array.isArray(b) ? b : []).map((x, i) => ({
          id: str(x.id || 'vip_' + (i + 1), 60),
          name: str(x.name, 80),
          days: Math.max(1, int(x.days, 7)),
          priceUsd: Math.max(0, num(x.priceUsd)),
          compareUsd: Math.max(0, num(x.compareUsd)),
          badge: str(x.badge, 30),
          withAds: !!x.withAds,
          note: str(x.note, 200),
        }));
        save();
        return send(res, 200, db.vipPlans);
      }

      if (p === '/api/admin/promo' && req.method === 'PUT') {
        const b = await readBody(req);
        db.promoCodes = (Array.isArray(b) ? b : []).map((x) => {
          const old = db.promoCodes.find((o) => o.code === str(x.code, 40).trim().toUpperCase()) || {};
          return {
            code: str(x.code, 40).trim().toUpperCase(),
            reward: int(x.reward),
            maxUses: int(x.maxUses),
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
          delete db.views[db.series[idx].id];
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
