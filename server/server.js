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
  accounts: {}, // { [uid]: compte utilisateur + portefeuille }
  nextUid: 100001,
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
  if (!db.accounts || typeof db.accounts !== 'object') db.accounts = {};
  if (!db.nextUid) db.nextUid = 100001;
  rebuildIndex();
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
      simulatedPurchases: ALLOW_SIM,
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


// ---------- Comptes utilisateurs et portefeuille (côté serveur) ----------
const ALLOW_SIM = process.env.ALLOW_SIMULATED_PURCHASES === '1';
const tokenIndex = new Map();   // sha256(token) -> uid
const deviceIndex = new Map();  // deviceId -> uid
const emailIndex = new Map();   // email -> uid
const hash = (t) => crypto.createHash('sha256').update(String(t)).digest('hex');

function clientIp(req) {
  const xf = String(req.headers['x-forwarded-for'] || '').split(',')[0].trim();
  return xf || req.socket.remoteAddress || '?';
}
function rebuildIndex() {
  tokenIndex.clear(); deviceIndex.clear(); emailIndex.clear();
  for (const a of Object.values(db.accounts)) {
    for (const h of a.tokens || []) tokenIndex.set(h, a.uid);
    for (const d of a.deviceIds || []) deviceIndex.set(d, a.uid);
    if (a.email) emailIndex.set(a.email, a.uid);
  }
}
function newAccount(deviceId) {
  const uid = db.nextUid++;
  const a = {
    uid, email: '', pass: '', deviceIds: deviceId ? [deviceId] : [], tokens: [],
    paid: 0, bonus: 0, points: 0, vipUntil: '', unlocked: [],
    checkinDay: 0, lastCheckin: '', lastChest: '', day: '', dayCounts: {}, adsToday: 0,
    doneTasks: [], tx: [], conso: [], createdAt: new Date().toISOString(),
  };
  db.accounts[uid] = a;
  if (deviceId) deviceIndex.set(deviceId, uid);
  return a;
}
function issueToken(a) {
  const t = crypto.randomBytes(32).toString('hex');
  const h = hash(t);
  a.tokens.push(h);
  tokenIndex.set(h, a.uid);
  while (a.tokens.length > 5) tokenIndex.delete(a.tokens.shift());
  return t;
}
function authUser(req) {
  const t = (req.headers.authorization || '').replace('Bearer ', '');
  if (!t) return null;
  const uid = tokenIndex.get(hash(t));
  return uid ? db.accounts[uid] || null : null;
}
function bindDevice(a, device) {
  if (!device) return;
  const prev = deviceIndex.get(device);
  if (prev && prev !== a.uid && db.accounts[prev]) {
    db.accounts[prev].deviceIds = db.accounts[prev].deviceIds.filter((d) => d !== device);
  }
  if (!a.deviceIds.includes(device)) a.deviceIds.push(device);
  deviceIndex.set(device, a.uid);
}
function rollDay(a) {
  const d = dateStr(0);
  if (a.day !== d) { a.day = d; a.dayCounts = {}; a.adsToday = 0; }
}
const isVip = (a) => !!a.vipUntil && a.vipUntil >= dateStr(0);
function extendVip(a, days) {
  const base = isVip(a) ? new Date(a.vipUntil + 'T00:00:00Z') : new Date(dateStr(0) + 'T00:00:00Z');
  base.setUTCDate(base.getUTCDate() + days);
  a.vipUntil = base.toISOString().slice(0, 10);
}
function logTo(arr, text) { arr.unshift(dateStr(0) + ' · ' + text); if (arr.length > 100) arr.length = 100; }
function spend(a, n) {
  if (a.paid + a.bonus < n) return false;
  const fromBonus = Math.min(a.bonus, n);
  a.bonus -= fromBonus; a.paid -= (n - fromBonus);
  return true;
}
function priceOf(s, ep) {
  const e = s.episodes[ep - 1];
  const base = e ? e.price : 0;
  if (!base || !s.offerPercent) return base;
  return Math.max(1, Math.floor(base * (100 - s.offerPercent) / 100));
}
function meView(a) {
  rollDay(a);
  return {
    uid: a.uid, email: a.email, hasPassword: !!a.pass,
    paid: a.paid, bonus: a.bonus, points: a.points,
    vipUntil: a.vipUntil, vip: isVip(a), unlocked: a.unlocked,
    checkinDay: a.checkinDay, lastCheckin: a.lastCheckin, lastChest: a.lastChest,
    dayCounts: a.dayCounts, doneTasks: a.doneTasks, adsToday: a.adsToday,
    tx: a.tx.slice(0, 50), conso: a.conso.slice(0, 50),
  };
}
function hashPw(pw) {
  const salt = crypto.randomBytes(16).toString('hex');
  return salt + ':' + crypto.scryptSync(pw, salt, 32).toString('hex');
}
function checkPw(pw, stored) {
  const [salt, h] = String(stored).split(':');
  if (!salt || !h) return false;
  const x = crypto.scryptSync(pw, salt, 32);
  const y = Buffer.from(h, 'hex');
  return x.length === y.length && crypto.timingSafeEqual(x, y);
}
const rate = new Map();
function limited(key, max, windowMs) {
  const now = Date.now();
  const r = rate.get(key);
  if (!r || r.until < now) { rate.set(key, { n: 1, until: now + windowMs }); return false; }
  r.n += 1;
  return r.n > max;
}
setInterval(() => { const now = Date.now(); for (const [k, v] of rate) if (v.until < now) rate.delete(k); }, 600000).unref();
const validEmail = (e) => /^[^\s@]{1,64}@[^\s@]{1,200}\.[^\s@]{2,}$/.test(e);
const futureDate = (x) => !!x && Date.parse(x) > Date.now();

// Retourne true si la route a été traitée.
async function userRoutes(req, res, p) {
  const method = req.method;
  if (!p.startsWith('/api/auth/') && !['/api/me', '/api/unlock', '/api/checkin', '/api/chest', '/api/exchange', '/api/task', '/api/purchase'].includes(p)) return false;
  const ip = clientIp(req);

  if (p === '/api/auth/guest' && method === 'POST') {
    const b = await readBody(req);
    const device = str(b.deviceId, 80);
    if (device.length < 8) return send(res, 400, { error: 'deviceId invalide' }), true;
    let uid = deviceIndex.get(device);
    let a = uid && db.accounts[uid];
    if (!a) {
      if (limited('guest:' + ip, 20, 3600000)) return send(res, 429, { error: 'Trop de créations de compte, réessayez plus tard' }), true;
      a = newAccount(device);
    }
    const token = issueToken(a);
    save();
    return send(res, 200, { token, me: meView(a) }), true;
  }

  if (p === '/api/auth/login' && method === 'POST') {
    if (limited('login:' + ip, 10, 600000)) return send(res, 429, { error: 'Trop de tentatives, réessayez dans quelques minutes' }), true;
    const b = await readBody(req);
    const email = str(b.email, 200).trim().toLowerCase();
    const uid = emailIndex.get(email);
    const a = uid && db.accounts[uid];
    if (!a || !a.pass || !checkPw(str(b.password, 200), a.pass)) return send(res, 401, { error: 'E-mail ou mot de passe incorrect' }), true;
    bindDevice(a, str(b.deviceId, 80));
    const token = issueToken(a);
    save();
    return send(res, 200, { token, me: meView(a) }), true;
  }

  const a = authUser(req);
  if (!a) return send(res, 401, { error: 'Session invalide' }), true;
  rollDay(a);

  if (p === '/api/me' && method === 'GET') return send(res, 200, { me: meView(a) }), true;

  if (p === '/api/auth/register' && method === 'POST') {
    const b = await readBody(req);
    const email = str(b.email, 200).trim().toLowerCase();
    const pw = str(b.password, 200);
    if (!validEmail(email)) return send(res, 400, { error: 'E-mail invalide' }), true;
    if (pw.length < 6) return send(res, 400, { error: 'Mot de passe : 6 caractères minimum' }), true;
    if (a.pass) return send(res, 409, { error: 'Ce compte a déjà un e-mail' }), true;
    if (emailIndex.has(email)) return send(res, 409, { error: 'Cet e-mail est déjà utilisé' }), true;
    a.email = email; a.pass = hashPw(pw); emailIndex.set(email, a.uid);
    save();
    return send(res, 200, { me: meView(a) }), true;
  }

  if (p === '/api/auth/logout' && method === 'POST') {
    const t = (req.headers.authorization || '').replace('Bearer ', '');
    const h = hash(t);
    a.tokens = a.tokens.filter((x) => x !== h); tokenIndex.delete(h);
    save();
    return send(res, 200, { ok: true }), true;
  }

  if (p === '/api/unlock' && method === 'POST') {
    const b = await readBody(req);
    const s = db.series.find((x) => x.id === int(b.seriesId) && x.status === 'published' && !futureDate(x.releaseAt));
    const ep = int(b.episode);
    const e = s && s.episodes[ep - 1];
    if (!e || futureDate(e.publishAt)) return send(res, 404, { error: 'Épisode introuvable' }), true;
    const key = s.id + ':' + ep;
    if (isVip(a) || e.price === 0 || a.unlocked.includes(key)) return send(res, 200, { me: meView(a) }), true;
    if (s.vipOnly) return send(res, 403, { error: 'Série réservée aux VIP' }), true;
    if (b.ad) {
      if (!ALLOW_SIM) return send(res, 501, { error: 'Publicités bientôt disponibles' }), true;
      if (a.adsToday >= db.settings.adDailyCap) return send(res, 429, { error: 'Limite quotidienne atteinte' }), true;
      a.adsToday += 1;
      a.unlocked.push(key);
      logTo(a.conso, s.title + ' · Ép. ' + ep + ' · publicité');
    } else {
      const cost = priceOf(s, ep);
      if (!spend(a, cost)) return send(res, 402, { error: 'Jetons insuffisants' }), true;
      a.unlocked.push(key);
      logTo(a.conso, s.title + ' · Ép. ' + ep + ' · -' + cost + ' jetons');
    }
    save();
    return send(res, 200, { me: meView(a) }), true;
  }

  if (p === '/api/checkin' && method === 'POST') {
    const rewards = db.settings.checkinRewards;
    if (!rewards.length) return send(res, 400, { error: 'Connexion quotidienne indisponible' }), true;
    if (a.lastCheckin === dateStr(0)) return send(res, 409, { error: 'Déjà pointé aujourd\'hui' }), true;
    const reward = rewards[a.checkinDay % rewards.length];
    a.bonus += reward; a.checkinDay += 1; a.lastCheckin = dateStr(0);
    logTo(a.tx, 'Connexion quotidienne · +' + reward + ' jetons');
    save();
    return send(res, 200, { reward, me: meView(a) }), true;
  }

  if (p === '/api/chest' && method === 'POST') {
    const pts = db.settings.chestPoints;
    if (!pts) return send(res, 400, { error: 'Coffre indisponible' }), true;
    if (a.lastChest === dateStr(0)) return send(res, 409, { error: 'Déjà ouvert aujourd\'hui' }), true;
    a.points += pts; a.lastChest = dateStr(0);
    save();
    return send(res, 200, { points: pts, me: meView(a) }), true;
  }

  if (p === '/api/exchange' && method === 'POST') {
    const b = await readBody(req);
    const it = db.settings.pointItems.find((x) => x.id === str(b.itemId, 60));
    if (!it) return send(res, 404, { error: 'Article introuvable' }), true;
    if (a.points < it.points) return send(res, 402, { error: 'Points insuffisants' }), true;
    a.points -= it.points; extendVip(a, it.days);
    logTo(a.tx, it.title + ' · -' + it.points + ' points');
    save();
    return send(res, 200, { me: meView(a) }), true;
  }

  if (p === '/api/task' && method === 'POST') {
    const b = await readBody(req);
    const t = db.settings.tasks.find((x) => x.id === str(b.taskId, 60));
    if (!t) return send(res, 404, { error: 'Tâche introuvable' }), true;
    if (t.kind === 'ads' && !ALLOW_SIM) return send(res, 501, { error: 'Publicités bientôt disponibles' }), true;
    if (t.limit > 0) {
      if ((a.dayCounts[t.id] || 0) >= t.limit) return send(res, 429, { error: 'Limite atteinte pour aujourd\'hui' }), true;
      a.dayCounts[t.id] = (a.dayCounts[t.id] || 0) + 1;
    } else {
      if (a.doneTasks.includes(t.id)) return send(res, 409, { error: 'Déjà réalisée' }), true;
      a.doneTasks.push(t.id);
    }
    a.bonus += t.reward;
    logTo(a.tx, t.title + ' · +' + t.reward + ' jetons');
    save();
    return send(res, 200, { me: meView(a) }), true;
  }

  if (p === '/api/purchase' && method === 'POST') {
    if (!ALLOW_SIM) return send(res, 501, { error: 'Paiement bientôt disponible' }), true;
    const b = await readBody(req);
    if (b.kind === 'vip') {
      const plan = db.vipPlans.find((x) => x.id === str(b.id, 60));
      if (!plan) return send(res, 404, { error: 'Formule introuvable' }), true;
      extendVip(a, plan.days);
      logTo(a.tx, plan.name + ' · ' + plan.priceUsd + ' $ · SIMULÉ');
    } else {
      const pk = db.packs.find((x) => x.id === str(b.id, 60));
      if (!pk) return send(res, 404, { error: 'Pack introuvable' }), true;
      a.paid += pk.tokens; a.bonus += pk.bonus;
      logTo(a.tx, pk.tokens + '+' + pk.bonus + ' jetons · ' + pk.priceUsd + ' $ · SIMULÉ');
    }
    save();
    return send(res, 200, { me: meView(a) }), true;
  }

  return send(res, 404, { error: 'Not found' }), true;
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

    if (await userRoutes(req, res, p)) return;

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
      const acc = authUser(req);
      const who = acc ? 'u' + acc.uid : str(b.deviceId, 80);
      if (!who) return send(res, 400, { error: 'Session requise' });
      if (limited('promo:' + clientIp(req), 20, 600000)) return send(res, 429, { error: 'Trop de tentatives' });
      const c = db.promoCodes.find((x) => str(x.code).toUpperCase() === code);
      if (!c) return send(res, 404, { error: 'Code invalide' });
      if (c.expiresAt && Date.parse(c.expiresAt) < Date.now()) return send(res, 410, { error: 'Code expiré' });
      c.usedBy = c.usedBy || [];
      if (c.usedBy.includes(who)) return send(res, 409, { error: 'Code déjà utilisé' });
      if (c.maxUses && c.usedBy.length >= c.maxUses) return send(res, 410, { error: 'Code épuisé' });
      c.usedBy.push(who);
      if (acc) {
        acc.bonus += c.reward;
        logTo(acc.tx, 'Code ' + code + ' · +' + c.reward + ' jetons');
      }
      save();
      return send(res, 200, acc ? { reward: c.reward, me: meView(acc) } : { reward: c.reward });
    }

    // --- Admin
    if (p === '/api/admin/login' && req.method === 'POST') {
      const ip = clientIp(req);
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

      if (p === '/api/admin/db' && req.method === 'GET') {
        const { accounts, nextUid, ...rest } = db;
        return send(res, 200, { ...rest, userCount: Object.keys(accounts).length });
      }

      if (p === '/api/admin/users' && req.method === 'GET') {
        const users = Object.values(db.accounts).sort((x, y) => y.uid - x.uid).slice(0, 500).map((a) => ({
          uid: a.uid, email: a.email, paid: a.paid, bonus: a.bonus, points: a.points,
          vipUntil: a.vipUntil, vip: isVip(a), createdAt: a.createdAt,
        }));
        return send(res, 200, users);
      }

      const gm = p.match(/^\/api\/admin\/users\/(\d+)\/grant$/);
      if (gm && req.method === 'POST') {
        const a = db.accounts[gm[1]];
        if (!a) return send(res, 404, { error: 'Utilisateur introuvable' });
        const b = await readBody(req);
        const tokens = int(b.tokens), days = int(b.vipDays);
        a.bonus += tokens;
        if (days) extendVip(a, days);
        logTo(a.tx, 'Cadeau du support · +' + tokens + ' jetons' + (days ? ' · VIP +' + days + ' j' : ''));
        save();
        return send(res, 200, { uid: a.uid, paid: a.paid, bonus: a.bonus, vipUntil: a.vipUntil });
      }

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
