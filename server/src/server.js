'use strict';
const https = require('node:https');
const http = require('node:http');
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { db, DATA_DIR, hashPassword, checkPassword, getSetting, setSetting } = require('./db');
const core = require('./core');
const contacts = require('./contacts');
const { sanitizeWebp } = require('./webp');
const stats = require('./stats');
const backup = require('./backup');
const push = require('./push');
const auth = require('./auth');
const diag = require('./diag');
const callcfg = require('./callcfg');
const { apkVersion } = require('./apkinfo');
const bazaar = require('./bazaar');
const stickers = require('./stickers');
const usage = require('./usage');
const gcall = require('./gcall');
const ugroups = require('./ugroups');
const { domainName } = require('./web');
require('./license').enforce(); // 1.25: packaged server only (install approval); nothing in the source tree

const PORT = +(process.env.PORT || 8443);
const CERT_DIR = process.env.CERT_DIR || path.join(DATA_DIR, '..', 'certs');
const MAX_LEGACY = +(process.env.MAX_FILE_MB || 25) * 1024 * 1024;       // old single-shot /api/upload
const MAX_UPLOAD = +(process.env.MAX_UPLOAD_MB || 2048) * 1024 * 1024;   // chunked uploads
const MAX_TOTAL = +(process.env.MAX_TOTAL_MB || 10000) * 1024 * 1024;
const MIN_FREE = +(process.env.MIN_FREE_MB || 1500) * 1024 * 1024;
const CHUNK_MAX = 16 * 1024 * 1024;
// 1.18.1: one user cannot fill the server: files they uploaded (kept FILE_TTL_DAYS) plus uploads still open
const MAX_USER = +(process.env.MAX_USER_MB || 3000) * 1024 * 1024;
const MAX_OPEN_UPLOADS = +(process.env.MAX_OPEN_UPLOADS || 8);
const FILE_TTL_DAYS = +(process.env.FILE_TTL_DAYS || 30);
const MSG_TTL_DAYS = +(process.env.MSG_TTL_DAYS || 90);
const EDIT_WINDOW = +(process.env.EDIT_WINDOW_HOURS || 48) * 3600e3;
const SESSION_DAYS = 90;
const PUBLIC_HOST = process.env.PUBLIC_HOST || '';
const PLAIN = process.env.PLAIN_HTTP === '1';
let TURN_SECRET = '';
try { if (process.env.TURN_SECRET_FILE) TURN_SECRET = fs.readFileSync(process.env.TURN_SECRET_FILE, 'utf8').trim(); } catch { }

const FILES_DIR = path.join(DATA_DIR, 'files');
const UPLOADS_DIR = path.join(DATA_DIR, 'uploads');
const AVATARS_DIR = path.join(DATA_DIR, 'avatars');
const DAY = 864e5;
const now = () => Date.now();
const sha256 = (s) => crypto.createHash('sha256').update(s).digest('hex');
const DUMMY = hashPassword('dummy-password');

const q = {
  addSess: db.prepare('INSERT INTO sessions(th,username,created,via,device) VALUES(?,?,?,?,?)'),
  sess: db.prepare('SELECT s.username AS username, s.created AS created, s.via AS via, u.disabled AS disabled FROM sessions s JOIN users u ON u.username=s.username WHERE s.th=?'),
  delSess: db.prepare('DELETE FROM sessions WHERE th=?'),
  setKey: db.prepare('UPDATE users SET pubkey=? WHERE username=?'),
  setBackup: db.prepare('UPDATE users SET key_backup=?, pubkey=? WHERE username=?'),
  addMsg: db.prepare('INSERT INTO messages(sender,target,kind,payload,file_id,ts,fx,silent) VALUES(?,?,?,?,?,?,?,?)'),
  msg: db.prepare('SELECT * FROM messages WHERE id=?'),
  editMsg: db.prepare('UPDATE messages SET payload=?, edited=? WHERE id=?'),
  delMsg: db.prepare("UPDATE messages SET deleted=1, payload='', file_id=NULL WHERE id=?"),
  addChange: db.prepare('INSERT INTO msg_changes(msg_id,kind,ts) VALUES(?,?,?)'),
  maxChange: db.prepare('SELECT COALESCE(MAX(seq),0) AS s FROM msg_changes'),
  addHist: db.prepare('INSERT INTO msg_history(msg_id,payload,ts) VALUES(?,?,?)'),
  hist: db.prepare('SELECT payload, ts FROM msg_history WHERE msg_id=? ORDER BY id'),
  fileMsgs: db.prepare('SELECT sender, target FROM messages WHERE file_id=? AND deleted=0'),
  addFile: db.prepare('INSERT INTO files(id,owner,size,ts) VALUES(?,?,?,?)'),
  file: db.prepare('SELECT * FROM files WHERE id=?'),
  totalFiles: db.prepare('SELECT COALESCE(SUM(size),0) AS t FROM files'),
  totalUploads: db.prepare('SELECT COALESCE(SUM(size),0) AS t FROM uploads'),
  userFiles: db.prepare('SELECT COALESCE(SUM(size),0) AS t FROM files WHERE owner=?'),
  userUploads: db.prepare('SELECT COALESCE(SUM(size),0) AS t, COUNT(*) AS n FROM uploads WHERE owner=?'),
  addUp: db.prepare('INSERT INTO uploads(id,owner,size,off,ts) VALUES(?,?,?,0,?)'),
  up: db.prepare('SELECT * FROM uploads WHERE id=?'),
  setOff: db.prepare('UPDATE uploads SET off=?, ts=? WHERE id=?'),
  delUp: db.prepare('DELETE FROM uploads WHERE id=?'),
  setName: db.prepare('UPDATE users SET display_name=? WHERE username=?'),
  setBio: db.prepare('UPDATE users SET bio=? WHERE username=?'),
  // avatar_ver > 0 = has a photo; removing it flips the sign so the next upload still gets a fresh version
  bumpAvatar: db.prepare('UPDATE users SET avatar_ver=abs(avatar_ver)+1 WHERE username=?'),
  dropAvatar: db.prepare('UPDATE users SET avatar_ver=-abs(avatar_ver) WHERE username=?'),
  setPin: db.prepare('INSERT INTO pins(convo,message_id,by,ts) VALUES(?,?,?,?) ON CONFLICT(convo) DO UPDATE SET message_id=excluded.message_id, by=excluded.by, ts=excluded.ts'),
  delPin: db.prepare('DELETE FROM pins WHERE convo=?'),
  pin: db.prepare('SELECT * FROM pins WHERE convo=?'),
  allPins: db.prepare('SELECT * FROM pins'),
  setLastSeen: db.prepare('UPDATE users SET last_seen=? WHERE username=?'),
  setPrivacy: db.prepare('UPDATE users SET hide_seen=?, hide_last_seen=? WHERE username=?'),
  setFindable: db.prepare('UPDATE users SET findable=? WHERE username=?'),
  rcpt: db.prepare('SELECT delivered, seen FROM receipts WHERE username=? AND convo=?'),
  setRcpt: db.prepare('INSERT INTO receipts(username,convo,delivered,seen) VALUES(?,?,?,?) ON CONFLICT(username,convo) DO UPDATE SET delivered=excluded.delivered, seen=excluded.seen'),
  maxFrom: db.prepare('SELECT COALESCE(MAX(id),0) AS m FROM messages WHERE sender=? AND target=?'),
  maxIn: db.prepare('SELECT COALESCE(MAX(id),0) AS m FROM messages WHERE target=?'),
  react: db.prepare('INSERT INTO reactions(msg_id,username,emoji,seq) VALUES(?,?,?,?) ON CONFLICT(msg_id,username) DO UPDATE SET emoji=excluded.emoji, seq=excluded.seq'),
  myReact: db.prepare('SELECT emoji FROM reactions WHERE msg_id=? AND username=?'),
  maxReact: db.prepare('SELECT COALESCE(MAX(seq),0) AS s FROM reactions'),
  reactsOf: db.prepare('SELECT username, emoji FROM reactions WHERE msg_id=? AND emoji IS NOT NULL'),
  delReacts: db.prepare('DELETE FROM reactions WHERE msg_id=?'),
};

// ---------- helpers ----------
function send(res, code, obj) {
  const b = Buffer.from(JSON.stringify(obj));
  res.writeHead(code, { 'Content-Type': 'application/json', 'Content-Length': b.length, 'Cache-Control': 'no-store' });
  res.end(b);
}
function readJson(req, limit) {
  return new Promise((resolve, reject) => {
    let size = 0;
    const chunks = [];
    req.on('data', (c) => {
      size += c.length;
      if (size > limit) { reject(Object.assign(new Error('too large'), { code: 413 })); req.destroy(); }
      else chunks.push(c);
    });
    req.on('end', () => {
      try { resolve(JSON.parse(Buffer.concat(chunks).toString() || '{}')); }
      catch { reject(Object.assign(new Error('bad json'), { code: 400 })); }
    });
    req.on('error', reject);
  });
}
function readBody(req, limit) {
  return new Promise((resolve, reject) => {
    let size = 0;
    const chunks = [];
    req.on('data', (c) => {
      size += c.length;
      if (size > limit) { reject(Object.assign(new Error('too large'), { code: 413 })); req.destroy(); }
      else chunks.push(c);
    });
    req.on('end', () => resolve(Buffer.concat(chunks)));
    req.on('error', reject);
  });
}
function authInfo(req) {
  const m = /^Bearer ([a-f0-9]{64})$/.exec(req.headers.authorization || '');
  if (!m) return null;
  const th = sha256(m[1]);
  const row = q.sess.get(th);
  if (!row || row.disabled) return null;
  if (now() - row.created > SESSION_DAYS * DAY) { q.delSess.run(th); return null; }
  return { user: row.username, th, created: row.created, via: row.via };
}

// ---------- login rate limit ----------
const fails = new Map();
const limited = (key, max) => { const f = fails.get(key); return !!f && f.n >= max && now() - f.t < 600000; };
const addFail = (key) => {
  const f = fails.get(key);
  if (!f || now() - f.t > 600000) fails.set(key, { n: 1, t: now() });
  else { f.n++; f.t = now(); }
};
// 1.18.1: counters over a fixed window (wrong sign-in codes per account and day, password guesses per account and hour)
const windows = new Map(); // key -> { n, t }
const overWindow = (key, max, ms) => { const w = windows.get(key); return !!w && now() - w.t < ms && w.n >= max; };
const addWindow = (key, ms) => { const w = windows.get(key); windows.set(key, w && now() - w.t < ms ? { n: w.n + 1, t: w.t } : { n: 1, t: now() }); };
setInterval(() => {
  const t = now();
  for (const [k, f] of fails) if (t - f.t > 600000) fails.delete(k);
  for (const [k, w] of windows) if (t - w.t > DAY) windows.delete(k);
}, 600e3).unref();
const CODE_FAILS_DAY = +(process.env.CODE_FAILS_PER_DAY || 15);
const PW_FAILS_HOUR = +(process.env.PW_FAILS_PER_HOUR || 100);

// ---------- live connections (SSE) ----------
// username -> Set(res). Each connection carries res.dev (the device's id) and res.active: the app is on
// screen. Android keeps its connection open in the background, so "connected" is not "online".
const clients = new Map();
function emit(user, event, data, id) {
  const set = clients.get(user);
  if (!set || !set.size) return false;
  const chunk = (id ? `id: ${id}\n` : '') + `event: ${event}\ndata: ${JSON.stringify(data)}\n\n`;
  for (const r of set) r.write(chunk);
  return true;
}
const isConnected = (u) => !!clients.get(u) && clients.get(u).size > 0;
const connectedUsers = () => [...clients.keys()].filter(isConnected);
/** Online = some device has the app on screen right now. */
function isOnline(u) {
  const set = clients.get(u);
  if (set) for (const r of set) if (r.active) return true;
  return false;
}
/** 1.22.1: release-notes.json = { "<version name>": ["short line", ...] } (read once, ships with the code). */
let notesCache = null;
function releaseNotes(v) {
  if (!notesCache) { try { notesCache = JSON.parse(fs.readFileSync(path.join(__dirname, 'release-notes.json'), 'utf8')); } catch { notesCache = {}; } }
  const n = notesCache[v];
  return Array.isArray(n) ? n.filter((x) => typeof x === 'string').slice(0, 10) : [];
}
/** 1.22: last full-screen sticker effect per user (ms); one per FX_GAP. */
const FX_GAP = 5000;
const fxLast = new Map();
const msgJson = (m, reactions, namer) => ({
  id: m.id, from: m.sender, target: m.target, kind: m.kind, payload: m.payload, fileId: m.file_id, ts: m.ts, edited: m.edited || null, ...(m.fx ? { fx: 1 } : {}), ...(m.silent ? { silent: 1 } : {}),
  ...(reactions && reactions.length ? { reactions: Object.fromEntries(reactions.map((r) => [namer ? namer(m.id, r.username) : r.username, r.emoji])) } : {}),
});
/** An edit or delete-for-everyone of message m, as clients receive it (seq orders all changes). */
const changeJson = (seq, kind, m) => (kind === 'del'
  ? { seq, kind, id: m.id, from: m.sender, target: m.target }
  : kind === 'clear'
  // 1.27: the whole private chat was deleted for both sides: every message up to id `upto` and local lines (calls) up to `ts`
  ? { seq, kind, id: m.id, from: m.sender, target: m.target, upto: Number(m.payload) || 0, ts: m.ts }
  : { seq, kind, id: m.id, from: m.sender, target: m.target, payload: m.payload, edited: m.edited });
setInterval(() => { for (const set of clients.values()) for (const r of set) r.write(': ping\n\n'); }, 15000);
// keeps "last seen" right even if the server stops without the users going offline first
setInterval(() => { const t = now(); for (const u of clients.keys()) if (isOnline(u)) q.setLastSeen.run(t, u); }, 60000);

/** connected people who are allowed to know about `username` (plus the user themself) */
function audienceOf(username) {
  // people who only share a message request do not follow each other's presence or profile changes
  return connectedUsers().filter((u) => { if (u === username) return true; const c = core.contacts(u).get(username); return !!c && !c.req; });
}
function broadcastTo(users, event, data) { for (const u of users) emit(u, event, data); }
function refreshAll() { for (const u of connectedUsers()) emit(u, 'refresh', {}); }

const RECENTLY = 3 * DAY;
/**
 * What `viewer` may know about u's presence. Hiding "last seen" works both ways (like Telegram): when
 * either of the two hides it, the viewer sees neither online nor the time, only "recently" (within 3 days).
 */
function presenceOf(u, viewer) {
  const online = isOnline(u.username);
  if (viewer && viewer !== u.username) {
    const v = core.q.user.get(viewer);
    if (u.hide_last_seen || (v && v.hide_last_seen)) return { online: false, last_seen: null, recently: online || (u.last_seen || 0) > now() - RECENTLY, hidden: true };
  }
  return { online, last_seen: online ? null : u.last_seen || null, recently: false };
}
function presenceChanged(username, online) {
  if (!online) q.setLastSeen.run(now(), username);
  const u = core.q.user.get(username);
  if (!u) return;
  for (const v of audienceOf(username)) {
    // a hidden presence is not announced at all (the timing of the event would give it away)
    if (v !== username && (u.hide_last_seen || core.q.user.get(v).hide_last_seen)) continue;
    emit(v, 'presence', { user: username, ...presenceOf(u, v) });
  }
}
function profileChanged(username) {
  const u = core.q.user.get(username);
  if (!u) return;
  broadcastTo(audienceOf(username), 'profile', { username, display_name: u.display_name, avatar_ver: u.avatar_ver, bio: u.bio || null });
}
function kick(username) {
  gcalls.dropUser(username); // 1.19: out of any group call
  const was = isOnline(username);
  const set = clients.get(username);
  if (set) for (const r of [...set]) { try { r.end(); } catch { } }
  clients.delete(username);
  if (was) presenceChanged(username, false);
}

// ---------- 1.19: group calls (rooms in memory, see gcall.js) ----------
const gcalls = gcall.create({ core, emit, isConnected, usage, okEmoji: (e) => okEmoji(e) });
setInterval(() => gcalls.sweep(), 10000);
const gcallCfgFor = () => { const c = gcall.cfg(); return { on: c.on, video: c.video, max_voice: c.max_voice, max_video: c.max_video }; };

// ---------- 1.20: groups users make themselves ----------
function ugroupsFor(user) {
  const c = ugroups.cfg();
  return { on: c.on, limit: ugroups.limitOf(user), owned: ugroups.ownedCount(user), max_members: c.max_members, calls: c.calls, chan_on: c.chan_on, chan_max: c.chan_max };
}
/** 1.21: the channel behind a target key, or null. */
function chanOfKey(key) {
  if (!/^g:\d+$/.test(String(key || ''))) return null;
  const g = core.groupByKey(key);
  return ugroups.isChan(g) ? g : null;
}
// In a channel, members see how many reacted with what, not who: another member's name is replaced by a
// stable stand-in per message ('~' + 10 hex), so taking a reaction back still matches. Owner/admins see names.
let anonSecret = getSetting('anon_secret', '');
if (!anonSecret) { anonSecret = require('node:crypto').randomBytes(32).toString('hex'); setSetting('anon_secret', anonSecret); }
function reactNamer(viewer, target) {
  const g = chanOfKey(target);
  if (!g || ugroups.canManage(viewer, g)) return (id, u) => u;
  return (id, u) => (u === viewer ? u : '~' + require('node:crypto').createHmac('sha256', anonSecret).update(id + ':' + u).digest('hex').slice(0, 10));
}
function groupModerator(user, target) {
  if (!/^g:\d+$/.test(target)) return false;
  const g = core.groupByKey(target);
  return ugroups.isUser(g) && ugroups.canManage(user, g);
}
/** Where an invite link opens: the web app on the domain (or the server address). */
function inviteLink(token) {
  if (!token) return null;
  const dom = PLAIN ? '' : domainName(path.join(CERT_DIR, 'le'));
  const port = +(process.env.WEB_PORT || 443);
  const host = dom || PUBLIC_HOST;
  if (!host) return null;
  return `https://${host}${port === 443 ? '' : ':' + port}${dom ? '/app' : '/'}#join=${token}`;
}
/** Everyone who should reload their chat list after a change to group g (plus extra people, e.g. removed). */
function groupChanged(g, extra = []) {
  const who = new Set([...ugroups.audienceOf(g), ...extra]);
  for (const u of who) emit(u, 'refresh', {});
}
async function ugroupRoute(req, res, p, url, user) {
  const ok = (o) => send(res, 200, o);
  const groupOut = (g) => {
    const full = core.groupByKey(g.gkey);
    if (!full || !core.isMember(user, full.id)) return { id: g.id, key: g.gkey, name: g.name, left: true };
    const info = ugroups.info(user, full);
    return { id: full.id, key: full.gkey, name: full.name, members: ugroups.visibleMembers(user, full), call: gcall.groupAllowed(full.gkey), ...info, invite_link: inviteLink(info.invite) };
  };
  try {
    if (p === '/api/ugroups' && req.method === 'GET') return ok(ugroupsFor(user));
    if (p === '/api/ugroups/create' && req.method === 'POST') {
      const b = await readJson(req, 16384);
      if (limited('ugcreate:' + user, 10)) return send(res, 429, { error: 'rate_limited' });
      addFail('ugcreate:' + user);
      const g = ugroups.create(user, b);
      groupChanged(g);
      return ok({ group: groupOut(g) });
    }
    const jm = /^\/api\/ugroups\/join\/([A-Za-z0-9_-]{12,32})$/.exec(p);
    if (jm) {
      if (limited('ugjoin:' + user, 30)) return send(res, 429, { error: 'rate_limited' });
      if (req.method === 'GET') { addFail('ugjoin:' + user); return ok(ugroups.preview(user, jm[1])); }
      if (req.method === 'POST') {
        addFail('ugjoin:' + user);
        const g = ugroups.join(user, jm[1]);
        groupChanged(g, [user]);
        return ok({ group: groupOut(g) });
      }
    }
    const m = /^\/api\/ugroups\/(\d+)(?:\/([a-z]+))?$/.exec(p);
    if (!m) return send(res, 404, { error: 'not_found' });
    const id = Number(m[1]);
    const op = m[2] || '';
    if (op === '' && req.method === 'GET') {
      const g = ugroups.mine(user, id);
      const out = groupOut(g);
      if (ugroups.canManage(user, g)) out.roles = db.prepare('SELECT uc.username, uc.role, uc.joined, uc.via, u.display_name FROM user_categories uc LEFT JOIN users u ON u.username=uc.username WHERE uc.category_id=? ORDER BY uc.joined, uc.username').all(g.id);
      else out.roles = db.prepare(`SELECT username, role FROM user_categories WHERE category_id=? ${ugroups.isChan(g) ? "AND role IN ('owner','admin')" : ''} ORDER BY CASE role WHEN 'owner' THEN 0 WHEN 'admin' THEN 1 ELSE 2 END, username`).all(g.id);
      return ok(out);
    }
    // 1.21: the shared channel key (sealed copies), and the 👁 counts
    if (op === 'keys' && req.method === 'GET') return ok(ugroups.chanKeys(user, id));
    if (op === 'keys' && req.method === 'POST') {
      const b = await readJson(req, 400000);
      const r = ugroups.putChanKeys(user, id, b);
      for (const u of r.got) if (u !== user) emit(u, 'chankey', { convo: r.g.gkey });
      return ok({ stored: r.got.length });
    }
    if (op === 'views' && req.method === 'GET') return ok({ seen: ugroups.chanViews(user, id) });
    // older posts of a channel (a new member reads what came before): up to 100 before message `before`
    if (op === 'posts' && req.method === 'GET') {
      const g = ugroups.mine(user, id);
      if (!ugroups.isChan(g)) return send(res, 404, { error: 'not_found' });
      const before = Math.max(0, Number(url.searchParams.get('before')) || 0) || Number.MAX_SAFE_INTEGER;
      const rows = db.prepare('SELECT * FROM messages WHERE target=? AND deleted=0 AND id<? ORDER BY id DESC LIMIT 100').all(g.gkey, before).reverse();
      const namer = reactNamer(user, g.gkey);
      return ok({ posts: rows.map((m) => msgJson(m, q.reactsOf.all(m.id), namer)) });
    }
    if (op === 'qr' && req.method === 'GET') {
      const g = ugroups.managed(user, id);
      const link = inviteLink(g.invite);
      if (!link) return send(res, 404, { error: 'no_invite' });
      const body = Buffer.from(require('./web').qrSvg(link));
      res.writeHead(200, { 'Content-Type': 'image/svg+xml', 'Content-Length': body.length, 'Cache-Control': 'no-store', 'X-Content-Type-Options': 'nosniff' });
      res.end(body);
      return;
    }
    if (op === 'avatar' && (req.method === 'POST' || req.method === 'DELETE')) {
      const g = ugroups.managed(user, id);
      const dest = path.join(AVATARS_DIR, 'grp-' + g.id + '.webp');
      if (req.method === 'POST') {
        const len = Number(req.headers['content-length']);
        if (!len || len > 400 * 1024) { res.setHeader('Connection', 'close'); return send(res, 413, { error: 'avatar_too_large' }); }
        const clean = sanitizeWebp(await readBody(req, 400 * 1024));
        if (!clean) return send(res, 400, { error: 'bad_avatar' });
        fs.writeFileSync(dest + '.tmp', clean);
        fs.renameSync(dest + '.tmp', dest);
        db.prepare('UPDATE categories SET avatar_ver=abs(avatar_ver)+1 WHERE id=?').run(g.id);
      } else {
        try { fs.unlinkSync(dest); } catch { }
        db.prepare('UPDATE categories SET avatar_ver=-abs(avatar_ver) WHERE id=?').run(g.id);
      }
      groupChanged(g);
      return ok({ group: groupOut(g) });
    }
    if (req.method !== 'POST') return send(res, 404, { error: 'not_found' });
    const b = await readJson(req, 16384);
    let g; let extra = [];
    if (op === 'edit') g = ugroups.edit(user, id, b);
    else if (op === 'add') { g = ugroups.managed(user, id); ugroups.add(user, id, b.users); }
    else if (op === 'remove') { g = ugroups.remove(user, id, b.user); extra = [String(b.user || '').toLowerCase()]; }
    else if (op === 'role') g = ugroups.setRole(user, id, b.user, String(b.role || ''));
    else if (op === 'transfer') { ugroups.owned(user, id); g = ugroups.transfer(id, user, b.user); }
    else if (op === 'invite') { ugroups.invite(user, id, !!b.revoke); g = ugroups.mine(user, id); }
    else if (op === 'leave') { g = ugroups.leave(user, id); extra = [user]; }
    else if (op === 'delete') { const old = core.membersOf(id); g = ugroups.del(user, id); extra = old; }
    else return send(res, 404, { error: 'not_found' });
    if (core.groupByKey(g.gkey)) groupChanged(core.groupByKey(g.gkey), extra);
    else for (const u of extra) emit(u, 'refresh', {});
    return ok({ group: groupOut(g) });
  } catch (e) {
    if (!e.code || typeof e.code !== 'number') throw e;
    return send(res, e.code, { error: e.message, ...(e.detail ? { detail: e.detail } : {}) });
  }
}

// ---------- permissions ----------
function resolveTarget(user, target) {
  if (target === 'all' || /^g:\d+$/.test(target)) {
    const cat = core.groupByKey(target);
    if (!cat) return { error: 'no_such_group', code: 404 };
    if (!core.isMember(user, cat.id)) return { error: 'not_member', code: 403 };
    return { type: 'group', cat };
  }
  // 1.29: «پیام‌های ذخیره‌شده» = a private chat with oneself
  if (target === user) return savedOn() ? { type: 'self', peer: user } : { error: 'saved_off', code: 403 };
  if (!core.activeUser(target)) return { error: 'no_such_user', code: 404 };
  if (!core.canDM(user, target)) return { error: 'not_allowed', code: 403 };
  return { type: 'dm', peer: target };
}
function pinKey(user, tr) { return tr.type === 'group' ? tr.cat.gkey : core.convoKey(user, tr.peer); }

const B64 = /^[A-Za-z0-9+/]+={0,2}$/;
function keyBackupOf(u) {
  if (!u || !u.key_backup) return null;
  try { return JSON.parse(u.key_backup); } catch { return null; }
}
/**
 * { v, kdf:'pbkdf2-sha256', iter, salt, iv, ct, pub } — all binary fields base64.
 * v1 is locked with the login password, v2 (since 1.3.0) with a separate key password; the server cannot tell them apart.
 */
function cleanKeyBackup(k) {
  if (!k || typeof k !== 'object' || (k.v !== 1 && k.v !== 2) || k.kdf !== 'pbkdf2-sha256') return null;
  const iter = Number(k.iter);
  if (!Number.isInteger(iter) || iter < 100000 || iter > 5000000) return null;
  const ok = (x, min, max) => typeof x === 'string' && x.length >= min && x.length <= max && B64.test(x);
  if (!ok(k.salt, 16, 64) || !ok(k.iv, 16, 24) || !ok(k.ct, 64, 2048) || !ok(k.pub, 64, 1024)) return null;
  return { v: k.v, kdf: 'pbkdf2-sha256', iter, salt: k.salt, iv: k.iv, ct: k.ct, pub: k.pub };
}

function publicUser(u, extra, viewer) {
  // across a message request neither side sees the other's online / last seen
  const pres = extra && extra.req ? { online: false, last_seen: null, recently: false, hidden: true } : presenceOf(u, viewer);
  return { username: u.username, display_name: u.display_name || null, pubkey: u.pubkey || null, avatar_ver: u.avatar_ver, bio: u.bio || null, ...pres, ...extra };
}

function replay(user, since) {
  const gk = core.groupsOf(user).map((g) => g.gkey);
  const sql = `SELECT * FROM messages WHERE id>? AND deleted=0 AND (target=? OR sender=?${gk.length ? ` OR target IN (${gk.map(() => '?').join(',')})` : ''}) ORDER BY id LIMIT 2000`;
  return db.prepare(sql).all(since, user, user, ...gk);
}

/** Reaction changes after number `since` on messages the user can see (and had already received). */
function replayReactions(user, since, msgSince) {
  const gk = core.groupsOf(user).map((g) => g.gkey);
  const sql = `SELECT r.seq AS seq, r.msg_id AS id, r.username AS user, r.emoji AS emoji, m.sender AS sender, m.target AS target
    FROM reactions r JOIN messages m ON m.id=r.msg_id
    WHERE r.seq>? AND m.id<=? AND m.deleted=0 AND (m.target=? OR m.sender=?${gk.length ? ` OR m.target IN (${gk.map(() => '?').join(',')})` : ''}) ORDER BY r.seq LIMIT 5000`;
  const namers = new Map();
  const namer = (t) => { if (!namers.has(t)) namers.set(t, reactNamer(user, t)); return namers.get(t); };
  return db.prepare(sql).all(since, msgSince, user, user, ...gk)
    .map((r) => ({ seq: r.seq, id: r.id, from: r.sender, target: r.target, user: namer(r.target)(r.id, r.user), emoji: r.emoji }));
}

/**
 * Delivery and read receipts are watermarks: receipts(username, convo) says "every message of this
 * conversation up to id `delivered` reached one of the user's devices, up to `seen` was read".
 * convo is 'dm:a:b' for private chats and the group key for groups. Clients get them from the
 * user's own point of view: { convo (peer or group key), user, delivered, seen }.
 */
function receiptsFor(user) {
  const gk = core.groupsOf(user).map((g) => g.gkey);
  const pre = 'dm:' + user + ':', suf = ':' + user;
  const rows = db.prepare(`SELECT * FROM receipts WHERE substr(convo,1,?)=? OR (substr(convo,1,3)='dm:' AND substr(convo,-?)=?)${gk.length ? ` OR convo IN (${gk.map(() => '?').join(',')})` : ''}`)
    .all(pre.length, pre, suf.length, suf, ...gk);
  const me = core.q.user.get(user);
  const chans = new Set(core.groupsOf(user).filter((g) => g.kind === 'chan').map((g) => g.gkey));
  return rows.filter((r) => !chans.has(r.convo) || r.username === user).map((r) => {
    if (!r.convo.startsWith('dm:')) return { convo: r.convo, user: r.username, delivered: r.delivered, seen: r.seen };
    const [a, b] = r.convo.slice(3).split(':');
    // hiding "seen" works both ways in private chats: who hides it does not see it from others either
    return { convo: a === user ? b : a, user: r.username, delivered: r.delivered, seen: r.username !== user && me.hide_seen ? 0 : r.seen };
  });
}

function applyReceipt(user, me, it) {
  const tr = resolveTarget(user, String((it && it.target) || '').toLowerCase());
  if (tr.error || tr.type === 'self') return;
  const key = tr.type === 'group' ? tr.cat.gkey : core.convoKey(user, tr.peer);
  // never past the newest message that actually came in
  const max = tr.type === 'group' ? q.maxIn.get(key).m : q.maxFrom.get(tr.peer, user).m;
  const num = (x) => (Number.isInteger(x) && x > 0 ? Math.min(x, max) : 0);
  const old = q.rcpt.get(user, key) || { delivered: 0, seen: 0 };
  const seen = Math.max(old.seen, tr.type === 'dm' && me.hide_seen ? 0 : num(it.seen));
  const delivered = Math.max(old.delivered, num(it.delivered), num(it.seen));
  if (seen === old.seen && delivered === old.delivered) return;
  q.setRcpt.run(user, key, delivered, seen);
  if (tr.type === 'group') {
    // a channel: nobody learns who read what (the 👁 count comes from /views); only the user's own devices
    for (const u of tr.cat.kind === 'chan' ? [user] : core.membersOf(tr.cat.id)) emit(u, 'receipt', { convo: key, user, delivered, seen });
  } else {
    const peer = core.q.user.get(tr.peer);
    emit(tr.peer, 'receipt', { convo: user, user, delivered, seen: peer && peer.hide_seen ? 0 : seen });
    emit(user, 'receipt', { convo: tr.peer, user, delivered, seen }); // the user's other devices: read there too
  }
}

/** The user may see message m (and react to it). */
function canSee(user, m) {
  if (!m || m.deleted || m.kind.startsWith('sig_')) return false;
  if (m.target === 'all' || /^g:\d+$/.test(m.target)) { const cat = core.groupByKey(m.target); return !!cat && core.isMember(user, cat.id); }
  return m.sender === user || m.target === user;
}

// at least one emoji, no letters, digits or spaces, at most a few code units (flags, skin tones, ZWJ sequences)
const EMOJI_RE = /^[^\x00-\x7f]{1,16}$/;
const okEmoji = (e) => typeof e === 'string' && EMOJI_RE.test(e) && /\p{Extended_Pictographic}|\p{Regional_Indicator}/u.test(e);

/** What a closed web app shows for a new message: never its text (that is end-to-end encrypted). */
function pushData(m, tr, request) {
  const sender = core.q.user.get(m.sender);
  const who = (sender && sender.display_name) || m.sender;
  if (tr.type === 'group' && tr.cat.kind === 'chan') return { t: 'msg', convo: tr.cat.gkey, id: m.id, title: tr.cat.name, body: 'پست تازه' };
  return tr.type === 'group'
    ? { t: 'msg', convo: tr.cat.gkey, id: m.id, title: tr.cat.name, body: who + ': پیام تازه' }
    : { t: 'msg', convo: m.sender, id: m.id, title: who, body: request ? 'درخواست پیام تازه' : 'پیام تازه' };
}

/** Edits and deletions after change number `since` of messages the user can see (and had already received). */
function replayChanges(user, since, msgSince) {
  const gk = core.groupsOf(user).map((g) => g.gkey);
  const sql = `SELECT c.seq AS seq, c.kind AS ckind, m.* FROM msg_changes c JOIN messages m ON m.id=c.msg_id
    WHERE c.seq>? AND (m.id<=? OR c.kind='clear') AND (m.target=? OR m.sender=?${gk.length ? ` OR m.target IN (${gk.map(() => '?').join(',')})` : ''}) ORDER BY c.seq LIMIT 2000`;
  return db.prepare(sql).all(since, msgSince, user, user, ...gk).map((r) => changeJson(r.seq, r.ckind, r));
}

/** Everyone who receives the live events of message m. */
function msgAudience(m) {
  if (m.target === 'all' || /^g:\d+$/.test(m.target)) {
    const cat = core.groupByKey(m.target);
    return cat ? core.membersOf(cat.id) : [m.sender];
  }
  return [m.target, m.sender];
}

/**
 * Stores message m and sends it live to everyone in the chat (a closed iPhone web app gets a push).
 * request = the 1.7 message-request state when the sender is not connected to the receiver (else null).
 */
function deliver(user, target, tr, kind, payload, fileId, ts, fx, silent, request) {
  const r = q.addMsg.run(user, target, kind, payload, fileId, ts, fx, silent);
  const m = { id: Number(r.lastInsertRowid), sender: user, target, kind, payload, file_id: fileId, ts, fx, silent };
  // a declined request still takes the message (the sender is not told) but nothing pops up for the receiver
  const quiet = request && request.status !== 'pending';
  const recipients = tr.type === 'group' ? core.membersOf(tr.cat.id) : tr.type === 'self' || quiet ? [user] : [target, user];
  for (const u of recipients) emit(u, 'msg', msgJson(m), m.id);
  // nobody has the app on screen: wake their closed web apps (iPhone) with a notification (a request: its first message only)
  const ping = !request || request.first;
  for (const u of recipients) if (ping && u !== user && !isOnline(u) && push.hasSubs(u)) push.notify(u, { ...pushData(m, tr, !!request), ...(silent ? { silent: 1 } : {}) }).catch(() => { });
  return m;
}

// ---------- 1.29: saved messages and scheduled messages (admin panel card «امکانات پیام») ----------
const savedOn = () => getSetting('feat_saved', '1') === '1';
const schedOn = () => getSetting('feat_sched', '1') === '1';
const SCHED_MAX = +(process.env.SCHED_MAX || 100);            // waiting per user
const SCHED_DAYS = +(process.env.SCHED_DAYS || 30);           // at most this far ahead
const sq = {
  add: db.prepare('INSERT INTO scheduled(sender,target,kind,payload,file_id,at,created,silent) VALUES(?,?,?,?,?,?,?,?)'),
  count: db.prepare('SELECT COUNT(*) AS n FROM scheduled WHERE sender=?'),
  get: db.prepare('SELECT * FROM scheduled WHERE id=?'),
  mine: db.prepare('SELECT * FROM scheduled WHERE sender=? ORDER BY at, id'),
  due: db.prepare('SELECT * FROM scheduled WHERE at<=? AND failed IS NULL ORDER BY at, id LIMIT 200'),
  del: db.prepare('DELETE FROM scheduled WHERE id=?'),
  setAt: db.prepare('UPDATE scheduled SET at=?, failed=NULL WHERE id=?'),
  setPayload: db.prepare('UPDATE scheduled SET payload=?, failed=NULL WHERE id=?'),
  fail: db.prepare('UPDATE scheduled SET failed=? WHERE id=?'),
};
const schedJson = (r) => ({ id: r.id, target: r.target, kind: r.kind, payload: r.payload, fileId: r.file_id, at: r.at, silent: r.silent ? 1 : 0, failed: r.failed || null });
function okAt(at) {
  const t = now();
  return Number.isFinite(at) && at >= t - 60e3 && at <= t + SCHED_DAYS * DAY;
}
function schedule(user, target, kind, payload, fileId, at, silent) {
  if (!schedOn()) return { error: 'sched_off', code: 403 };
  if (!okAt(at)) return { error: 'bad_time', code: 400 };
  if (sq.count.get(user).n >= SCHED_MAX) return { error: 'sched_full', code: 429 };
  const id = Number(sq.add.run(user, target, kind, payload, fileId, Math.round(at), now(), silent).lastInsertRowid);
  emit(user, 'scheduled', { list: sq.mine.all(user).map(schedJson) });
  return { id, at: Math.round(at) };
}
/** Sends every scheduled message whose time has come; one that cannot go any more is marked failed for its sender. */
function runScheduled() {
  const touched = new Set();
  for (const r of sq.due.all(now())) {
    touched.add(r.sender);
    const tr = resolveTarget(r.sender, r.target);
    let why = tr.error || null;
    if (!why && tr.type === 'group' && !ugroups.canWrite(r.sender, tr.cat)) why = tr.cat.frozen ? 'group_frozen' : 'admins_only';
    if (!why && tr.type === 'group' && !ugroups.postKeyOk(tr.cat, r.payload)) why = 'chan_key_old';
    if (!why && r.file_id && !q.file.get(r.file_id)) why = 'bad_file';
    if (why) { sq.fail.run(why, r.id); continue; }
    sq.del.run(r.id);
    const m = deliver(r.sender, r.target, tr, r.kind, r.payload, r.file_id, now(), 0, r.silent, null);
    emit(r.sender, 'scheduled_sent', { id: r.id, msg: m.id });
  }
  for (const u of touched) emit(u, 'scheduled', { list: sq.mine.all(u).map(schedJson) });
}
setInterval(() => { try { runScheduled(); } catch (e) { console.error('scheduled', e.message); } }, +(process.env.SCHED_TICK_MS || 10000)).unref();

// ---------- 1.29: per-user synced settings (folders, archive) ----------
const PREF_KEYS = new Set(['chatlist']);
const pq = {
  get: db.prepare('SELECT v, ts FROM user_prefs WHERE username=? AND k=?'),
  set: db.prepare('INSERT INTO user_prefs(username,k,v,ts) VALUES(?,?,?,?) ON CONFLICT(username,k) DO UPDATE SET v=excluded.v, ts=excluded.ts'),
};

/** A user may attach (forward) a file they uploaded or one that arrived in a conversation they are in. */
function canUseFile(user, fileId) {
  const f = q.file.get(fileId);
  if (!f) return false;
  if (f.owner === user) return true;
  const groups = new Set(core.groupsOf(user).map((g) => g.gkey));
  return q.fileMsgs.all(fileId).some((m) => m.sender === user || m.target === user || groups.has(m.target));
}

function pinsFor(user) {
  const gk = new Set(core.groupsOf(user).map((g) => g.gkey));
  const out = [];
  for (const p of q.allPins.all()) {
    if (gk.has(p.convo)) out.push({ convo: p.convo, messageId: p.message_id, by: p.by });
    else if (p.convo.startsWith('dm:')) {
      const [a, b] = p.convo.slice(3).split(':');
      if (a === user) out.push({ convo: b, messageId: p.message_id, by: p.by });
      else if (b === user) out.push({ convo: a, messageId: p.message_id, by: p.by });
    }
  }
  return out;
}

const smsSent = new Map(); // phone -> time of the last SMS code (one per minute)
const signupTickets = new Map(); // ticket -> { phone, t }: a number proven by SMS, waiting for its username
const signupsByIp = new Map();   // ip -> { n, t }: accounts opened from this address in the last day
const SIGNUPS_PER_IP = +(process.env.SIGNUPS_PER_IP || 5);
const lookups = new Map(); // username -> { n, t }: numbers looked up today
const LOOKUP_DAY = +(process.env.LOOKUP_PER_DAY || 5000); // 1.17: the app re-matches the contacts by itself once a day
const nameLookups = new Map(); // username -> { n, t }: @usernames looked up today
const LOOKUP_NAMES = +(process.env.LOOKUP_NAMES_PER_DAY || 300);
setInterval(() => {
  const t = now();
  for (const [k, v] of signupTickets) if (t - v.t > 15 * 60e3) signupTickets.delete(k);
  for (const [k, v] of signupsByIp) if (t - v.t > DAY) signupsByIp.delete(k);
}, 600e3).unref();
const DEVICE_RE = /[^\p{L}\p{N} .,()\-_/]/gu;

/**
 * Opens a session for user u (signed in by `via`: password, sms, device or admin) and tells the user's
 * other devices that a new one signed in. b.device is a short label the app sends ("Android", "iPhone web").
 */
function newSession(u, via, b) {
  const token = crypto.randomBytes(32).toString('hex');
  const device = String(b.device || '').replace(DEVICE_RE, '').trim().slice(0, 40) || null;
  q.addSess.run(sha256(token), u.username, now(), via, device);
  emit(u.username, 'login_alert', { ts: now(), via, device });
  // with a key backup the account keeps one identity key on every device: a new device restores it instead
  const kb = keyBackupOf(u);
  if (typeof b.pubkey === 'string' && b.pubkey.length <= 1024 && (!kb || kb.pub === b.pubkey)) q.setKey.run(b.pubkey, u.username);
  return { token, username: u.username, key_backup: kb, via };
}

// ---------- the Android app for download (the admin uploads it in the panel) ----------
const APK = path.join(DATA_DIR, 'apk', 'sepan.apk');
function apkInfo() {
  try { const st = fs.statSync(APK); return st.isFile() && st.size > 0 ? { size: st.size, mtime: st.mtimeMs } : null; } catch { return null; }
}
/** GET /download/sepan.apk: public like the setup page (the app holds nothing secret). */
function serveApk(req, res) {
  const info = apkInfo();
  if (!info) return send(res, 404, { error: 'no_apk' });
  const head = {
    'Content-Type': 'application/vnd.android.package-archive', 'Accept-Ranges': 'bytes',
    'Content-Disposition': 'attachment; filename="sepan.apk"', 'Cache-Control': 'no-cache', 'X-Content-Type-Options': 'nosniff',
  };
  // 1.31: "Range: bytes=N-" resumes an interrupted in-app download (one open-ended range only)
  let start = 0;
  const m = /^bytes=(\d+)-$/.exec(String(req.headers.range || ''));
  if (m) {
    start = Number(m[1]);
    if (!(start < info.size)) {
      res.writeHead(416, { ...head, 'Content-Range': `bytes */${info.size}` });
      return res.end();
    }
    res.writeHead(206, { ...head, 'Content-Length': info.size - start, 'Content-Range': `bytes ${start}-${info.size - 1}/${info.size}` });
  } else res.writeHead(200, { ...head, 'Content-Length': info.size });
  if (req.method === 'HEAD') return res.end();
  const rs = fs.createReadStream(APK, { start });
  rs.on('error', () => res.destroy());
  res.on('close', () => rs.destroy());
  rs.pipe(res);
}

function freeSpace() { try { const s = fs.statfsSync(FILES_DIR); return s.bavail * s.bsize; } catch { return Infinity; } }

// ---------- routes ----------
async function route(req, res) {
  const url = new URL(req.url, 'http://x');
  const p = url.pathname;
  res.setHeader('X-Content-Type-Options', 'nosniff');

  if (p === '/api/health') return send(res, 200, { ok: true });
  if (p === '/download/sepan.apk' && (req.method === 'GET' || req.method === 'HEAD')) return serveApk(req, res);
  // 1.9: the version of the APK the admin uploaded, so the app can offer an update (never forced)
  if (p === '/api/app/version' && req.method === 'GET') {
    // 1.28.1: the Bazaar build only updates through Café Bazaar: the version Bazaar publishes, and its page
    if (url.searchParams.get('store') === 'bazaar') {
      const name = await bazaar.version();
      return send(res, 200, name ? { store: 'bazaar', name, url: bazaar.PAGE, notes: releaseNotes(name) } : { store: 'bazaar', name: null });
    }
    const info = apkInfo();
    const v = info ? apkVersion(APK) : null;
    return send(res, 200, v ? { code: v.code, name: v.name, size: info.size, notes: releaseNotes(v.name) } : { code: null });
  }
  // 1.22.1: the short «what's new / fixed» list of a version, shown by the apps once after an update
  if (p === '/api/app/notes' && req.method === 'GET') {
    const v = String(url.searchParams.get('v') || '').slice(0, 20);
    return send(res, 200, { v, notes: releaseNotes(v) });
  }

  if (p === '/api/login' && req.method === 'POST') {
    const b = await readJson(req, 4096);
    if (!auth.passwordLogin()) return send(res, 403, { error: 'password_login_disabled' });
    const username = String(b.username || '').toLowerCase();
    const ip = req.socket.remoteAddress;
    // 1.18.1: the lock is per account AND address, so guessing from elsewhere cannot lock the owner out;
    // a very high count from everywhere (PW_FAILS_HOUR an hour) still stops a spread-out guess
    const ukey = 'u:' + username.slice(0, 40) + '|' + ip;
    if (limited('ip:' + ip, 20) || limited(ukey, 5) || limited('net:' + auth.netOf(ip), 100) || overWindow('pwh:' + username.slice(0, 40), PW_FAILS_HOUR, 3600e3)) return send(res, 429, { error: 'rate_limited' });
    const u = core.q.user.get(username);
    const ok = u ? checkPassword(b.password || '', u.pass) : (checkPassword(b.password || '', DUMMY), false);
    if (!ok || u.disabled) {
      addFail('ip:' + ip); addFail(ukey); addFail('net:' + auth.netOf(ip));
      if (u) addWindow('pwh:' + username, 3600e3);
      return send(res, 401, { error: 'bad_credentials' });
    }
    fails.delete(ukey);
    return send(res, 200, newSession(u, 'password', b));
  }

  // ---- sign-in by mobile number (see auth.js) ----
  // what the login screen offers: SMS codes, the old username + password, the Android app download
  if (p === '/api/auth/config' && req.method === 'GET') {
    return send(res, 200, { sms: auth.smsReady(), password: auth.passwordLogin(), apk: !!apkInfo(), signup: auth.openSignup() });
  }
  // sends a login code by SMS. An unknown number gets the same answer as a known one (no way to probe numbers).
  if (p === '/api/auth/sms' && req.method === 'POST') {
    const b = await readJson(req, 1024);
    const phone = auth.normPhone(b.phone);
    if (!phone) return send(res, 400, { error: 'bad_phone' });
    // the SMS login only texts Iranian numbers; a foreign number signs in with a code from another device or the admin
    if (!auth.isIran(phone)) return send(res, 400, { error: 'sms_foreign' });
    const ip = req.socket.remoteAddress;
    if (limited('smsip:' + ip, 10) || limited('sms:' + phone, 3)) return send(res, 429, { error: 'rate_limited' });
    const wait = Math.ceil((smsSent.get(phone) || 0) + 60e3 - now());
    if (wait > 0) return send(res, 429, { error: 'wait', wait: Math.ceil(wait / 1000) });
    if (!auth.smsReady()) return send(res, 503, { error: 'sms_unavailable' });
    addFail('smsip:' + ip); addFail('sms:' + phone);
    smsSent.set(phone, now());
    const username = auth.findUser(phone);
    // with open sign-up a new number gets a code too; it opens the sign-up form instead of an account
    const holder = username || (auth.openSignup() && !auth.phoneMap().has(phone) ? 'tel:' + phone : null);
    if (holder) {
      const { code } = auth.issue(holder, username ? 'sms' : 'signup');
      try { await auth.sendSms(phone, code, { ip }); } catch (e) {
        smsSent.delete(phone);
        return e.message === 'sms_busy' ? send(res, 429, { error: 'sms_busy' }) : send(res, 503, { error: 'sms_unavailable' });
      }
    }
    return send(res, 200, { ok: true, ttl: auth.TTL.sms / 1000 });
  }
  // signs in with a code: from the SMS, from another signed-in device of the user, or from the admin
  if (p === '/api/auth/code' && req.method === 'POST') {
    const b = await readJson(req, 4096);
    const ident = String(b.phone || b.username || '').slice(0, 40);
    const ip = req.socket.remoteAddress;
    const username = auth.findUser(ident);
    // 1.18.1: counted per real account (or number), whatever spelling the request used for it, plus a daily cap
    const key = 'code:' + (username || auth.normPhone(ident) || ident.trim().toLowerCase());
    if (limited('ip:' + ip, 20) || limited(key, 5) || overWindow('codeday:' + key, CODE_FAILS_DAY, DAY)) return send(res, 429, { error: 'rate_limited' });
    const via = username && auth.consume(username, b.code, ['sms', 'device', 'admin']);
    if (!via) {
      // a new number with open sign-up: the code proves the number, the client then asks for a username
      const phone = !username && auth.openSignup() && auth.normPhone(ident);
      if (phone && auth.consume('tel:' + phone, b.code, ['signup'])) {
        fails.delete(key);
        const ticket = crypto.randomBytes(24).toString('hex');
        signupTickets.set(ticket, { phone, t: now() });
        return send(res, 200, { signup: true, ticket, phone });
      }
      addFail('ip:' + ip); addFail(key); addWindow('codeday:' + key, DAY); return send(res, 401, { error: 'bad_code' });
    }
    fails.delete(key);
    return send(res, 200, newSession(core.q.user.get(username), via, b));
  }
  // open sign-up, second step: the number was proven by SMS (ticket from /api/auth/code), now the account
  if (p === '/api/auth/signup' && req.method === 'POST') {
    const b = await readJson(req, 4096);
    const tk = signupTickets.get(String(b.ticket || ''));
    if (!tk || now() - tk.t > 15 * 60e3 || !auth.openSignup()) return send(res, 400, { error: 'bad_ticket' });
    const username = String(b.username || '').trim().toLowerCase();
    if (!core.NAME_RE.test(username) || username === 'all' || /^\d+$/.test(username)) return send(res, 400, { error: 'invalid_username' });
    if (core.q.user.get(username)) return send(res, 409, { error: 'user_exists' });
    if (auth.phoneMap().has(tk.phone)) { signupTickets.delete(b.ticket); return send(res, 409, { error: 'phone_taken' }); }
    const ip = req.socket.remoteAddress;
    const day = signupsByIp.get(ip);
    if (day && now() - day.t < DAY && day.n >= SIGNUPS_PER_IP) return send(res, 429, { error: 'rate_limited' });
    const cat = auth.signupCategory();
    try { core.createUser(username, b.display_name, cat ? [cat] : []); }
    catch (e) { return send(res, e.message === 'user_limit' ? 403 : 400, { error: e.message }); }
    db.prepare('UPDATE users SET phone=? WHERE username=?').run(tk.phone, username);
    signupTickets.delete(b.ticket);
    signupsByIp.set(ip, day && now() - day.t < DAY ? { n: day.n + 1, t: day.t } : { n: 1, t: now() });
    if (cat) refreshAll(); // the default group gained a member
    return send(res, 200, { ...newSession(core.q.user.get(username), 'sms', b), created: true });
  }

  const a = authInfo(req);
  if (!a) return send(res, 401, { error: 'unauthorized' });
  const user = a.user;
  usage.track(user, req, res); // 1.14: per-user traffic for the admin panel (request/response bodies)

  if (p === '/api/logout' && req.method === 'POST') { q.delSess.run(a.th); return send(res, 200, { ok: true }); }

  // a code for signing in on a new device, shown on this (signed-in) one; works without SMS or internet
  if (p === '/api/auth/devicecode' && req.method === 'POST') {
    if (limited('dev:' + user, 10)) return send(res, 429, { error: 'rate_limited' });
    addFail('dev:' + user);
    const { code, expires } = auth.issue(user, 'device');
    return send(res, 200, { code, expires, ttl: auth.TTL.device / 1000, phone: !!auth.phoneOf(user) });
  }
  // an SMS code that stands in for the login password when the key backup changes (accounts that sign in by SMS)
  if (p === '/api/auth/reauth' && req.method === 'POST') {
    const phone = auth.phoneOf(user);
    if (!phone) return send(res, 400, { error: 'no_phone' });
    if (!auth.smsReady()) return send(res, 503, { error: 'sms_unavailable' });
    if (limited('sms:' + phone, 3)) return send(res, 429, { error: 'rate_limited' });
    addFail('sms:' + phone);
    const { code } = auth.issue(user, 'reauth');
    try { await auth.sendSms(phone, code, { ip: req.socket.remoteAddress }); } catch (e) { return send(res, e.message === 'sms_busy' ? 429 : 503, { error: e.message === 'sms_busy' ? 'sms_busy' : 'sms_unavailable' }); }
    return send(res, 200, { ok: true, ttl: auth.TTL.reauth / 1000 });
  }

  if (p === '/api/me' && req.method === 'GET') {
    const u = core.q.user.get(user);
    return send(res, 200, {
      username: user, display_name: u.display_name || null, avatar_ver: u.avatar_ver, bio: u.bio || null,
      hide_seen: !!u.hide_seen, hide_last_seen: !!u.hide_last_seen, findable: !!u.findable, phone: u.phone ? auth.normPhone(u.phone) : null,
      allow_requests: u.allow_requests !== 0, requests_on: contacts.requestsOn(), ...diag.meInfo(user),
      call_route: callcfg.routeAllowed(user), // 1.15: may pick the call path in a call (admin panel, users tab)
      gcall: gcallCfgFor(), // 1.19: group calls (admin panel, card «تماس گروهی»)
      ugroups: ugroupsFor(user), // 1.20: groups users make themselves
      feats: { saved: savedOn(), sched: schedOn(), sched_max: SCHED_MAX, sched_days: SCHED_DAYS }, // 1.29
    });
  }

  if (p === '/api/users' && req.method === 'GET') {
    const out = [publicUser(core.q.user.get(user), { dm: false }, user)];
    for (const [name, v] of core.contacts(user)) out.push(publicUser(core.q.user.get(name), v.req ? { dm: v.dm, req: v.req } : { dm: v.dm }, user));
    return send(res, 200, out);
  }

  // privacy: hide "seen" (private chats) and "last seen / online"; both work both ways
  if (p === '/api/privacy' && req.method === 'POST') {
    const b = await readJson(req, 1024);
    const u = core.q.user.get(user);
    const hs = typeof b.hide_seen === 'boolean' ? b.hide_seen : !!u.hide_seen;
    const hl = typeof b.hide_last_seen === 'boolean' ? b.hide_last_seen : !!u.hide_last_seen;
    const fd = typeof b.findable === 'boolean' ? b.findable : !!u.findable;
    const ar = typeof b.allow_requests === 'boolean' ? b.allow_requests : u.allow_requests !== 0;
    q.setPrivacy.run(hs ? 1 : 0, hl ? 1 : 0, user);
    q.setFindable.run(fd ? 1 : 0, user);
    db.prepare('UPDATE users SET allow_requests=? WHERE username=?').run(ar ? 1 : 0, user);
    if (hl !== !!u.hide_last_seen) {
      const nu = core.q.user.get(user);
      for (const v of audienceOf(user)) if (v !== user) emit(v, 'presence', { user, ...presenceOf(nu, v) });
    }
    return send(res, 200, { hide_seen: hs, hide_last_seen: hl, findable: fd, allow_requests: ar });
  }

  // the app went to the foreground / background on device `dev`
  if (p === '/api/presence' && req.method === 'POST') {
    const b = await readJson(req, 1024);
    const dev = String(b.dev || '').slice(0, 64);
    const set = clients.get(user);
    const was = isOnline(user);
    if (set && dev) for (const r of set) if (r.dev === dev) r.active = !!b.active;
    if (was !== isOnline(user)) presenceChanged(user, !was);
    return send(res, 200, { ok: true });
  }

  // delivered / seen watermarks, several conversations at once: { items: [{ target, delivered, seen }] }
  if (p === '/api/receipts' && req.method === 'POST') {
    const b = await readJson(req, 65536);
    const me = core.q.user.get(user);
    for (const it of (Array.isArray(b.items) ? b.items : []).slice(0, 500)) applyReceipt(user, me, it);
    return send(res, 200, { ok: true });
  }

  // "typing…" in a group (private chats use the older sig_typing signal)
  if (p === '/api/typing' && req.method === 'POST') {
    const b = await readJson(req, 1024);
    const tr = resolveTarget(user, String(b.target || '').toLowerCase());
    if (tr.error) return send(res, tr.code, { error: tr.error });
    if (tr.type === 'group') { if (tr.cat.kind !== 'chan') for (const u of core.membersOf(tr.cat.id)) if (u !== user) emit(u, 'typing', { convo: tr.cat.gkey, from: user }); }
    else if (tr.type === 'dm') emit(tr.peer, 'typing', { convo: user, from: user });
    return send(res, 200, { ok: true });
  }

  // emoji reaction: one per person per message; emoji null removes it
  if (p === '/api/react' && req.method === 'POST') {
    const b = await readJson(req, 1024);
    const m = q.msg.get(Number(b.id));
    if (!canSee(user, m)) return send(res, 404, { error: 'no_such_message' });
    const tr = resolveTarget(user, m.sender === user || /^g:\d+$|^all$/.test(m.target) ? m.target : m.sender);
    if (tr.error) return send(res, tr.code, { error: tr.error });
    const emoji = b.emoji == null || b.emoji === '' ? null : b.emoji;
    if (emoji !== null && !okEmoji(emoji)) return send(res, 400, { error: 'bad_emoji' });
    const cur = q.myReact.get(m.id, user);
    if ((cur ? cur.emoji : null) === emoji) return send(res, 200, { ok: true });
    const seq = q.maxReact.get().s + 1;
    q.react.run(m.id, user, emoji, seq);
    const ev = { seq, id: m.id, from: m.sender, target: m.target, user, emoji };
    if (chanOfKey(m.target)) for (const u of new Set(msgAudience(m))) emit(u, 'react', { ...ev, user: reactNamer(u, m.target)(m.id, user) });
    else for (const u of new Set(msgAudience(m))) emit(u, 'react', ev);
    return send(res, 200, { ok: true, seq });
  }

  // ---- Web Push for the web version (notifications while it is closed) ----
  if (p === '/api/push/key' && req.method === 'GET') return send(res, 200, { key: push.publicKey() });
  if (p === '/api/push/subscribe' && req.method === 'POST') {
    const b = await readJson(req, 4096);
    if (!push.subscribe(user, a.th, b.subscription)) return send(res, 400, { error: 'bad_subscription' });
    return send(res, 200, { ok: true });
  }
  if (p === '/api/push/unsubscribe' && req.method === 'POST') {
    const b = await readJson(req, 4096);
    push.unsubscribe(user, b.endpoint);
    return send(res, 200, { ok: true });
  }
  // sends a test notification to this user's browsers and reports what the push services answered
  if (p === '/api/push/test' && req.method === 'POST') {
    if (limited('push:' + user, 10)) return send(res, 429, { error: 'rate_limited' });
    addFail('push:' + user);
    return send(res, 200, { results: await push.notify(user, { t: 'test', title: require('./brand').appName(), body: 'اعلان آزمایشی رسید ✓' }) });
  }

  if (p === '/api/groups' && req.method === 'GET') {
    const gc = gcall.cfg();
    return send(res, 200, core.groupsOf(user).map((g) => ({ id: g.id, key: g.gkey, name: g.name, members: ugroups.visibleMembers(user, g), call: gcall.groupAllowed(g.gkey, gc), ...ugroups.info(user, g) })));
  }

  // ---- 1.20: groups users make themselves (see ugroups.js) ----
  if (p.startsWith('/api/ugroups')) {
    const r = await ugroupRoute(req, res, p, url, user);
    if (r !== false) return;
  }
  const gam = /^\/api\/gavatar\/(\d+)$/.exec(p);
  if (gam && req.method === 'GET') {
    const g = db.prepare('SELECT * FROM categories WHERE id=?').get(Number(gam[1]));
    if (!g || !core.isMember(user, g.id)) return send(res, 404, { error: 'not_found' });
    const fp = path.join(AVATARS_DIR, 'grp-' + g.id + '.webp');
    if (!fs.existsSync(fp)) return send(res, 404, { error: 'no_avatar' });
    const buf = fs.readFileSync(fp);
    res.writeHead(200, { 'Content-Type': 'image/webp', 'Content-Length': buf.length, 'Cache-Control': 'private, max-age=31536000, immutable' });
    return res.end(buf);
  }

  // ---- 1.19: group calls ----
  if (p === '/api/gcall' && req.method === 'GET') return send(res, 200, { cfg: gcallCfgFor(), rooms: gcalls.list(user) });
  if (p.startsWith('/api/gcall/') && req.method === 'POST') {
    const b = await readJson(req, 70000);
    const op = p.slice('/api/gcall/'.length);
    try {
      if (op === 'start') return send(res, 200, { room: gcalls.start(user, b) });
      if (op === 'join') return send(res, 200, { room: gcalls.join(user, b.id, { cam: b.cam === true }) });
      if (op === 'leave') { gcalls.leave(user, b.id); return send(res, 200, { ok: true }); }
      if (op === 'decline') { gcalls.decline(user, b.id); return send(res, 200, { ok: true }); }
      if (op === 'invite') return send(res, 200, { room: gcalls.invite(user, b.id, b.users) });
      if (op === 'sig') return send(res, 200, { delivered: gcalls.sig(user, b.id, b.to, String(b.kind || ''), b.payload) });
      if (op === 'act') return send(res, 200, { room: gcalls.act(user, b.id, b) });
      if (op === 'host') return send(res, 200, { room: gcalls.host(user, b.id, b.user, String(b.action || '')) });
    } catch (e) {
      if (!e.code) throw e;
      return send(res, e.code, { error: e.message, ...(e.room ? { room: e.room } : {}) });
    }
    return send(res, 404, { error: 'not_found' });
  }

  if (p === '/api/pubkey' && req.method === 'POST') {
    const b = await readJson(req, 4096);
    if (typeof b.pubkey !== 'string' || b.pubkey.length > 1024) return send(res, 400, { error: 'bad_pubkey' });
    const kb = keyBackupOf(core.q.user.get(user));
    if (kb && kb.pub !== b.pubkey) return send(res, 409, { error: 'key_backup_mismatch' });
    q.setKey.run(b.pubkey, user);
    return send(res, 200, { ok: true });
  }

  // password-encrypted copy of the identity private key (the server cannot open it); see docs/ARCHITECTURE.md
  if (p === '/api/keybackup' && req.method === 'GET') return send(res, 200, { key_backup: keyBackupOf(core.q.user.get(user)) });
  if (p === '/api/keybackup' && req.method === 'POST') {
    const b = await readJson(req, 8192);
    const me = core.q.user.get(user);
    // the account must be confirmed, so a stolen session alone cannot swap the key: by the login password,
    // by an SMS code (/api/auth/reauth), or by a sign-in with a one-time code in the last 30 minutes
    if (limited('pw:' + user, 5)) return send(res, 429, { error: 'rate_limited' });
    const pw = typeof b.password === 'string' ? b.password : '';
    const fresh = a.via !== 'password' && now() - a.created < 30 * 60e3;
    const proven = pw ? checkPassword(pw, me.pass) || !!auth.consume(user, pw, ['reauth']) : fresh;
    if (!proven) { addFail('pw:' + user); return send(res, 403, { error: 'bad_password' }); }
    const kb = cleanKeyBackup(b.key_backup);
    if (!kb) return send(res, 400, { error: 'bad_key_backup' });
    const before = me.pubkey;
    q.setBackup.run(JSON.stringify(kb), kb.pub, user);
    if (before !== kb.pub) broadcastTo(audienceOf(user).filter((x) => x !== user), 'refresh', {});
    return send(res, 200, { ok: true });
  }

  // 1.9: the user changes their own login password: the current one (or an SMS code from /api/auth/reauth),
  // then the new one; every other session of the user is logged out
  if (p === '/api/password' && req.method === 'POST') {
    const b = await readJson(req, 4096);
    if (limited('pw:' + user, 5)) return send(res, 429, { error: 'rate_limited' });
    const cur = typeof b.current === 'string' ? b.current : '';
    const nw = typeof b.password === 'string' ? b.password : '';
    if (nw.length < 8 || nw.length > 128) return send(res, 400, { error: 'weak_password' });
    const me = core.q.user.get(user);
    if (!cur || !(checkPassword(cur, me.pass) || auth.consume(user, cur, ['reauth']))) { addFail('pw:' + user); return send(res, 403, { error: 'bad_password' }); }
    db.prepare('UPDATE users SET pass=? WHERE username=?').run(hashPassword(nw), user);
    db.prepare('DELETE FROM sessions WHERE username=? AND th<>?').run(user, a.th);
    kick(user); // the other devices get 401 on reconnect; this one reconnects with its still valid token
    return send(res, 200, { ok: true });
  }

  if (p === '/api/profile' && req.method === 'POST') {
    const b = await readJson(req, 4096);
    if (typeof b.display_name === 'string') q.setName.run(core.cleanDisplay(b.display_name) || null, user);
    if (typeof b.bio === 'string') q.setBio.run(core.cleanBio(b.bio) || null, user);
    profileChanged(user);
    const u = core.q.user.get(user);
    return send(res, 200, { display_name: u.display_name || null, bio: u.bio || null });
  }

  if (p === '/api/avatar' && req.method === 'POST') {
    const len = Number(req.headers['content-length']);
    if (!len || len > 400 * 1024) { res.setHeader('Connection', 'close'); return send(res, 413, { error: 'avatar_too_large' }); }
    const clean = sanitizeWebp(await readBody(req, 400 * 1024));
    if (!clean) return send(res, 400, { error: 'bad_avatar' });
    const dest = path.join(AVATARS_DIR, user + '.webp');
    fs.writeFileSync(dest + '.tmp', clean);
    fs.renameSync(dest + '.tmp', dest);
    q.bumpAvatar.run(user);
    profileChanged(user);
    return send(res, 200, { avatar_ver: core.q.user.get(user).avatar_ver });
  }

  if (p === '/api/avatar' && req.method === 'DELETE') {
    try { fs.unlinkSync(path.join(AVATARS_DIR, user + '.webp')); } catch { }
    q.dropAvatar.run(user);
    profileChanged(user);
    return send(res, 200, { avatar_ver: core.q.user.get(user).avatar_ver });
  }

  const am = /^\/api\/avatar\/([a-z0-9_]{2,20})$/.exec(p);
  if (am && req.method === 'GET') {
    const who = am[1];
    if (who !== user && !core.contacts(user).has(who)) return send(res, 404, { error: 'not_found' });
    const fp = path.join(AVATARS_DIR, who + '.webp');
    if (!fs.existsSync(fp)) return send(res, 404, { error: 'no_avatar' });
    const buf = fs.readFileSync(fp);
    res.writeHead(200, { 'Content-Type': 'image/webp', 'Content-Length': buf.length, 'Cache-Control': 'private, max-age=31536000, immutable' });
    return res.end(buf);
  }

  // ---- 1.10 sticker packs (see stickers.js) ----
  if (p.startsWith('/api/sticker')) {
    const r = await stickerRoute(req, res, p, url, user);
    if (r !== false) return;
  }

  if (p === '/api/events' && req.method === 'GET') {
    const since = Number(url.searchParams.get('since') || req.headers['last-event-id'] || 0) || 0;
    req.socket.setTimeout(0);
    req.socket.setKeepAlive(true, 30000);
    res.writeHead(200, { 'Content-Type': 'text/event-stream', 'Cache-Control': 'no-cache', Connection: 'keep-alive', 'X-Accel-Buffering': 'no' });
    res.write('retry: 2000\n\n');
    // csince: last edit/delete the client has seen; -1 = none yet (it only learns the current number)
    const csParam = url.searchParams.get('csince');
    // rsince: last reaction change the client has seen; -1 = none yet (it only learns the current number)
    const rsParam = url.searchParams.get('rsince');
    const namers = new Map();
    const namer = (t) => { if (!namers.has(t)) namers.set(t, reactNamer(user, t)); return namers.get(t); };
    for (const m of replay(user, since)) res.write(`id: ${m.id}\nevent: msg\ndata: ${JSON.stringify(msgJson(m, q.reactsOf.all(m.id), namer(m.target)))}\n\n`);
    if (csParam != null) {
      const cs = Number(csParam);
      if (Number.isInteger(cs) && cs >= 0) for (const c of replayChanges(user, cs, since)) res.write(`event: change\ndata: ${JSON.stringify(c)}\n\n`);
      res.write(`event: cseq\ndata: ${JSON.stringify({ seq: q.maxChange.get().s })}\n\n`);
    }
    if (rsParam != null) {
      const rs = Number(rsParam);
      if (Number.isInteger(rs) && rs >= 0) for (const r of replayReactions(user, rs, since)) res.write(`event: react\ndata: ${JSON.stringify(r)}\n\n`);
      res.write(`event: rseq\ndata: ${JSON.stringify({ seq: q.maxReact.get().s })}\n\n`);
      res.write(`event: receipts\ndata: ${JSON.stringify({ list: receiptsFor(user) })}\n\n`);
    }
    for (const pn of pinsFor(user)) res.write(`event: pin\ndata: ${JSON.stringify(pn)}\n\n`);
    // clients from before 1.4 send no `active`: they count as on screen whenever connected, as before
    res.dev = String(url.searchParams.get('dev') || '').slice(0, 64);
    res.ip = diag.cleanIp(req.socket.remoteAddress);
    res.active = url.searchParams.get('active') !== '0';
    let set = clients.get(user);
    if (!set) clients.set(user, (set = new Set()));
    const wasOnline = isOnline(user);
    set.add(res);
    if (!wasOnline && isOnline(user)) presenceChanged(user, true);
    req.on('close', () => {
      const was = isOnline(user);
      set.delete(res);
      if (!set.size && clients.get(user) === set) clients.delete(user);
      if (was && !isOnline(user)) presenceChanged(user, false);
    });
    return;
  }

  // ---- 1.29: scheduled messages of the signed-in user ----
  if (p === '/api/scheduled' && req.method === 'GET') return send(res, 200, { list: sq.mine.all(user).map(schedJson) });
  if (p.startsWith('/api/scheduled/') && req.method === 'POST') {
    const b = await readJson(req, 131072 + 1024);
    const r = sq.get.get(Number(b.id));
    if (!r || r.sender !== user) return send(res, 404, { error: 'no_such_message' });
    const what = p.slice('/api/scheduled/'.length);
    if (what === 'delete') sq.del.run(r.id);
    else if (what === 'update') {
      if (b.at != null) { if (!okAt(Number(b.at))) return send(res, 400, { error: 'bad_time' }); sq.setAt.run(Math.round(Number(b.at)), r.id); }
      if (b.payload != null) {
        if (typeof b.payload !== 'string' || !b.payload || b.payload.length > 131072) return send(res, 400, { error: 'bad_payload' });
        sq.setPayload.run(b.payload, r.id);
      }
    } else if (what === 'now') { sq.setAt.run(now(), r.id); runScheduled(); }
    else return send(res, 404, { error: 'not_found' });
    const list = sq.mine.all(user).map(schedJson);
    emit(user, 'scheduled', { list });
    return send(res, 200, { ok: true, list });
  }
  // ---- 1.29: settings synced between the user's own devices (sealed for the user: the server cannot read them) ----
  if (p === '/api/prefs' && req.method === 'GET') {
    const k = String(url.searchParams.get('k') || '');
    if (!PREF_KEYS.has(k)) return send(res, 400, { error: 'bad_key' });
    const r = pq.get.get(user, k);
    return send(res, 200, r ? { v: r.v, ts: r.ts } : { v: null, ts: 0 });
  }
  if (p === '/api/prefs' && req.method === 'POST') {
    const b = await readJson(req, 65536 + 512);
    const k = String(b.k || '');
    if (!PREF_KEYS.has(k)) return send(res, 400, { error: 'bad_key' });
    if (typeof b.v !== 'string' || b.v.length > 65536) return send(res, 400, { error: 'bad_value' });
    const ts = now();
    pq.set.run(user, k, b.v, ts);
    emit(user, 'prefs', { k, ts, dev: String(b.dev || '').slice(0, 64) });
    return send(res, 200, { ok: true, ts });
  }

  if (p === '/api/send' && req.method === 'POST') {
    const b = await readJson(req, 131072 + 1024);
    const target = String(b.target || 'all').toLowerCase();
    const kind = String(b.kind || 'text');
    if (!/^[a-z_]{1,16}$/.test(kind)) return send(res, 400, { error: 'bad_kind' });
    if (typeof b.payload !== 'string' || b.payload.length > 131072) return send(res, 400, { error: 'bad_payload' });
    let tr = resolveTarget(user, target);
    if (b.at != null && (tr.error || kind.startsWith('sig_'))) return send(res, tr.error ? tr.code : 400, { error: tr.error || 'bad_kind' });
    let request = null; // 1.7: a message to someone not connected travels as a message request
    if (tr.error === 'not_allowed') {
      if (kind === 'sig_invite') {
        // a call from a stranger never rings: it is noted on the request as a missed call
        if (contacts.missedCall(user, target) === 'pending') { emit(target, 'contacts', {}); emit(target, 'refresh', {}); }
        emit(user, 'refresh', {});
        return send(res, 403, { error: 'not_connected' });
      }
      if (!kind.startsWith('sig_')) {
        try { request = contacts.requestMessage(user, target, b.fileId != null); } catch (e) {
          return send(res, e.message === 'rate_limited' ? 429 : 403, { error: e.message });
        }
        if (request === 'connected') request = null;
        emit(user, 'refresh', {}); emit(target, 'refresh', {}); emit(target, 'contacts', {}); emit(user, 'contacts', {});
        tr = { type: 'dm', peer: target };
      }
    } else if (tr.type === 'dm' && !kind.startsWith('sig_') && contacts.acceptByReply(user, target)) {
      // answering a message request accepts it
      for (const u of [user, target]) { emit(u, 'contacts', {}); emit(u, 'refresh', {}); }
    }
    if (tr.error) return send(res, tr.code, { error: tr.error });
    if (tr.type === 'group' && !kind.startsWith('sig_') && !ugroups.canWrite(user, tr.cat)) return send(res, 403, { error: tr.cat.frozen ? 'group_frozen' : 'admins_only' });
    // 1.21: a channel post is sealed with the channel key's current version (older = a removed member could read it)
    if (tr.type === 'group' && !kind.startsWith('sig_') && !ugroups.postKeyOk(tr.cat, b.payload)) return send(res, 409, { error: 'chan_key_old', kv: tr.cat.ckv });
    if (kind.startsWith('sig_')) { // live-only signalling (typing, calls) — private chats only, never stored
      if (tr.type !== 'dm') return send(res, 400, { error: 'sig_needs_target' });
      const delivered = emit(target, 'sig', { from: user, kind, payload: b.payload });
      usage.signal(user, target, kind, delivered); // 1.14: call counts and lengths
      return send(res, 200, { delivered });
    }
    let fileId = null;
    if (b.fileId != null) {
      if (!/^[a-f0-9]{32}$/.test(String(b.fileId))) return send(res, 400, { error: 'bad_file' });
      if (!canUseFile(user, b.fileId)) return send(res, 400, { error: 'bad_file' });
      fileId = b.fileId;
    }
    const silent = b.silent === 1 ? 1 : 0;
    // 1.29: «ارسال زمان‌دار» — kept (still sealed) until `at`, then sent like any other message (see runScheduled)
    if (b.at != null) {
      if (request) return send(res, 403, { error: 'not_connected' });
      const r = schedule(user, target, kind, b.payload, fileId, Number(b.at), silent);
      if (r.error) return send(res, r.code, { error: r.error });
      return send(res, 200, { scheduled: r.id, at: r.at });
    }
    const ts = now();
    // 1.22: the full-screen sticker effect, at most once per FX_GAP per user (a sooner one goes as a plain sticker)
    let fx = 0;
    if (b.fx === 1 && !fileId && !request) {
      if (ts - (fxLast.get(user) || 0) >= FX_GAP) { fx = 1; fxLast.set(user, ts); }
    }
    const m = deliver(user, target, tr, kind, b.payload, fileId, ts, fx, silent, request);
    return send(res, 200, request ? { id: m.id, ts, fx, request: true, left: contacts.REQ_MSGS - (contacts.lists(user).outgoing.find((r) => r.username === target) || { msgs: contacts.REQ_MSGS }).msgs } : { id: m.id, ts, fx });
  }

  // ---- edit / delete for everyone / edit history (sender only) ----
  if ((p === '/api/edit' || p === '/api/delete') && req.method === 'POST') {
    const b = await readJson(req, 2 * 131072 + 2048);
    const m = q.msg.get(Number(b.id));
    // 1.20: the owner and admins of a user group may delete (not edit) anybody's message there
    const modDel = !!m && !m.deleted && m.sender !== user && p === '/api/delete' && groupModerator(user, m.target);
    if (!m || m.deleted || (m.sender !== user && !modDel) || m.kind.startsWith('sig_')) return send(res, 404, { error: 'no_such_message' });
    const tr = resolveTarget(user, m.target);
    // a message request can always be taken back (deleted), even before the other side accepts it
    if (tr.error && !(p === '/api/delete' && tr.error === 'not_allowed')) return send(res, tr.code, { error: tr.error });
    const t = now();
    if (p === '/api/edit') {
      if (typeof b.payload !== 'string' || !b.payload || b.payload.length > 131072) return send(res, 400, { error: 'bad_payload' });
      if (b.prev != null && (typeof b.prev !== 'string' || b.prev.length > 131072)) return send(res, 400, { error: 'bad_payload' });
      if (t - m.ts > EDIT_WINDOW) return send(res, 403, { error: 'edit_window_passed' });
      if (tr.type === 'group' && !ugroups.postKeyOk(tr.cat, b.payload)) return send(res, 409, { error: 'chan_key_old', kv: tr.cat.ckv });
      q.editMsg.run(b.payload, t, m.id);
      if (b.prev) q.addHist.run(m.id, b.prev, t);
    } else {
      q.delMsg.run(m.id);
      db.prepare('DELETE FROM msg_history WHERE msg_id=?').run(m.id);
      q.delReacts.run(m.id);
    }
    const kind = p === '/api/edit' ? 'edit' : 'del';
    const seq = Number(q.addChange.run(m.id, kind, t).lastInsertRowid);
    const ch = changeJson(seq, kind, q.msg.get(m.id));
    for (const u of new Set(msgAudience(m))) emit(u, 'change', ch);
    return send(res, 200, { ok: true, seq, edited: kind === 'edit' ? t : null });
  }
  // ---- 1.27: delete a whole private chat for both sides ----
  // Every message between the two (both directions) is removed from the server, and a 'clear' change tells
  // both people's devices to empty the chat (also lines that live only on the device, like call logs).
  if (p === '/api/clear-chat' && req.method === 'POST') {
    const b = await readJson(req, 2048);
    const peer = String(b.peer || '').toLowerCase();
    if (!peer || peer === user || peer === 'all' || /^g:/.test(peer) || !core.q.user.get(peer)) return send(res, 404, { error: 'no_such_user' });
    if (limited('clearchat:' + user, 20)) return send(res, 429, { error: 'rate_limited' });
    addFail('clearchat:' + user);
    const t = now();
    const ids = db.prepare(`SELECT id FROM messages WHERE ((sender=? AND target=?) OR (sender=? AND target=?)) AND deleted=0 AND kind NOT LIKE 'sig_%'`)
      .all(user, peer, peer, user).map((r) => r.id);
    const upto = Number(db.prepare(`SELECT COALESCE(MAX(id),0) AS m FROM messages WHERE ((sender=? AND target=?) OR (sender=? AND target=?)) AND kind NOT LIKE 'sig_%'`)
      .get(user, peer, peer, user).m);
    let mid = 0, seq = 0;
    db.exec('BEGIN');
    try {
      for (const id of ids) {
        q.delMsg.run(id);
        db.prepare('DELETE FROM msg_history WHERE msg_id=?').run(id);
        q.delReacts.run(id);
      }
      q.delPin.run(core.convoKey(user, peer));
      // a marker row (never delivered as a message) that the change points at; its payload is `upto`
      mid = Number(q.addMsg.run(user, peer, 'sig_clear', String(upto), null, t, 0, 0).lastInsertRowid);
      db.prepare('UPDATE messages SET deleted=1 WHERE id=?').run(mid);
      seq = Number(q.addChange.run(mid, 'clear', t).lastInsertRowid);
      db.exec('COMMIT');
    } catch (e) { db.exec('ROLLBACK'); throw e; }
    const ch = changeJson(seq, 'clear', q.msg.get(mid));
    emit(user, 'change', ch);
    emit(peer, 'change', ch);
    return send(res, 200, { ok: true, seq, upto, removed: ids.length });
  }
  if (p === '/api/history' && req.method === 'GET') {
    const m = q.msg.get(Number(url.searchParams.get('id')));
    if (!m || m.sender !== user) return send(res, 404, { error: 'no_such_message' });
    return send(res, 200, { versions: q.hist.all(m.id) });
  }

  if (p === '/api/pin' && req.method === 'POST') {
    const b = await readJson(req, 2048);
    const target = String(b.target || '').toLowerCase();
    const tr = resolveTarget(user, target);
    if (tr.error) return send(res, tr.code, { error: tr.error });
    if (tr.type === 'group' && ugroups.isUser(tr.cat) && !ugroups.canManage(user, tr.cat)) return send(res, 403, { error: 'not_group_admin' });
    const key = pinKey(user, tr);
    if (b.messageId == null) {
      q.delPin.run(key);
    } else {
      const m = q.msg.get(Number(b.messageId));
      const okMsg = m && (tr.type === 'group' ? m.target === tr.cat.gkey : ((m.sender === user && m.target === tr.peer) || (m.sender === tr.peer && m.target === user)));
      if (!okMsg) return send(res, 400, { error: 'bad_message' });
      q.setPin.run(key, m.id, user, now());
    }
    const mid = b.messageId == null ? null : Number(b.messageId);
    if (tr.type === 'group') for (const u of core.membersOf(tr.cat.id)) emit(u, 'pin', { convo: key, messageId: mid, by: user });
    else { emit(tr.peer, 'pin', { convo: user, messageId: mid, by: user }); emit(user, 'pin', { convo: tr.peer, messageId: mid, by: user }); }
    return send(res, 200, { ok: true });
  }

  // ---- finding members by mobile number (the phone's contacts, or one number typed in) ----
  // The list is matched and forgotten. The answer holds only members who allow it (name and username, no
  // more), at most LOOKUP_DAY numbers per user per day, so the directory cannot be harvested.
  if (p === '/api/contacts/lookup' && req.method === 'POST') {
    const b = await readJson(req, 262144);
    const list = (Array.isArray(b.phones) ? b.phones : []).slice(0, 2000).map((x) => auth.normPhone(x)).filter(Boolean);
    const uniq = [...new Set(list)];
    const used = lookups.get(user);
    const day = used && now() - used.t < DAY ? used : { n: 0, t: now() };
    if (day.n + uniq.length > LOOKUP_DAY) return send(res, 429, { error: 'rate_limited' });
    lookups.set(user, { n: day.n + uniq.length, t: day.t });
    const want = new Set(uniq);
    const known = core.contacts(user);
    const out = [];
    for (const r of db.prepare("SELECT username, display_name, phone FROM users WHERE disabled=0 AND findable=1 AND phone IS NOT NULL AND phone<>''").all()) {
      const ph = auth.normPhone(r.phone);
      if (!ph || !want.has(ph) || r.username === user || core.isBlocked(user, r.username)) continue;
      out.push({ phone: ph, username: r.username, display_name: r.display_name || null, connected: contacts.connected(user, r.username), known: known.has(r.username) });
    }
    return send(res, 200, { matches: out });
  }

  // ---- finding a member by exact @username (1.7): enough to open a chat or a message request ----
  // Exact names only (no prefix search), LOOKUP_NAMES a day, so the member list cannot be harvested.
  if (p === '/api/users/find' && req.method === 'GET') {
    const name = String(url.searchParams.get('u') || '').trim().replace(/^@/, '').toLowerCase();
    if (!core.NAME_RE.test(name)) return send(res, 400, { error: 'bad_username' });
    const used = nameLookups.get(user);
    const day = used && now() - used.t < DAY ? used : { n: 0, t: now() };
    if (day.n >= LOOKUP_NAMES) return send(res, 429, { error: 'rate_limited' });
    nameLookups.set(user, { n: day.n + 1, t: day.t });
    const u = core.activeUser(name);
    if (!u || core.isBlocked(user, name)) return send(res, 404, { error: 'no_such_user' });
    if (name === user) return send(res, 200, { username: user, display_name: u.display_name || null, me: true });
    const c = core.contacts(user).get(name);
    const linked = contacts.connected(user, name) || (!!c && !c.req && c.dm);
    const canWrite = linked || (!!c && c.req === 'in') || (!!c && c.req === 'declined')
      || (contacts.requestsOn() && contacts.takesRequests(name));
    return send(res, 200, {
      username: name, display_name: u.display_name || null, pubkey: u.pubkey || null, bio: u.bio || null,
      avatar_ver: c ? u.avatar_ver : 0, connected: linked, req: c && c.req ? c.req : null, can_message: canWrite, max_request_msgs: contacts.REQ_MSGS,
    });
  }

  // ---- connection requests between users (fill the visibility matrix without the admin) ----
  if (p === '/api/contacts/requests' && req.method === 'GET') return send(res, 200, contacts.lists(user));
  const cm = /^\/api\/contacts\/(request|respond|cancel|remove|block|unblock)$/.exec(p);
  if (cm && req.method === 'POST') {
    const b = await readJson(req, 4096);
    const other = String(b.username || '').trim().toLowerCase();
    try {
      let result = 'ok';
      if (cm[1] === 'request') result = contacts.request(user, other);
      else if (cm[1] === 'respond') contacts.respond(user, other, !!b.accept);
      else if (cm[1] === 'cancel') contacts.cancel(user, other);
      else if (cm[1] === 'block') contacts.block(user, other);
      else if (cm[1] === 'unblock') contacts.unblock(user, other);
      else contacts.remove(user, other);
      emit(other, 'contacts', {});
      emit(user, 'contacts', {});
      if (result === 'connected' || cm[1] !== 'request') { emit(other, 'refresh', {}); emit(user, 'refresh', {}); }
      return send(res, 200, { result });
    } catch (e) {
      const code = e.message === 'no_such_user' || e.message === 'no_request' ? 404 : e.message === 'not_allowed' ? 403 : 400;
      return send(res, code, { error: e.message });
    }
  }

  // ---- call diagnostics, test feature for the users listed in the panel (see diag.js) ----
  if (p === '/api/diag/trace' && req.method === 'POST') {
    if (!diag.enabledFor(user)) return send(res, 404, { error: 'not_found' });
    const b = await readJson(req, 1024);
    const peer = String(b.peer || '').toLowerCase();
    if (!core.canDM(user, peer)) return send(res, 403, { error: 'not_allowed' });
    if (limited('diag:' + user, 20)) return send(res, 429, { error: 'rate_limited' });
    addFail('diag:' + user);
    const set = clients.get(peer);
    const conns = set ? [...set] : [];
    const peerConn = conns.find((r) => r.active) || conns[0];
    const myIp = diag.cleanIp(req.socket.remoteAddress);
    const [me, other] = await Promise.all([diag.trace(myIp), peerConn ? diag.trace(peerConn.ip) : Promise.resolve({ ip: null, error: 'offline' })]);
    return send(res, 200, { server: PUBLIC_HOST || null, me, peer: other });
  }

  if (p === '/api/turn' && req.method === 'GET') {
    if (!TURN_SECRET || !PUBLIC_HOST) return send(res, 503, { error: 'turn_not_configured' });
    const ttl = 86400;
    const username = (Math.floor(now() / 1000) + ttl) + ':' + user;
    const credential = crypto.createHmac('sha1', TURN_SECRET).update(username).digest('base64');
    // 1.10.1: plus the call path settings from the admin panel (policy, switch limits, video cap, TURN/TLS)
    return send(res, 200, { ...callcfg.turnInfo(PUBLIC_HOST, user), username, credential, ttl });
  }

  // ----- legacy single-shot upload (kept for old app versions) -----
  if (p === '/api/upload' && req.method === 'POST') {
    const len = Number(req.headers['content-length']);
    if (!len || len > MAX_LEGACY) { res.setHeader('Connection', 'close'); return send(res, 413, { error: 'file_too_large', maxBytes: MAX_LEGACY }); }
    if (q.totalFiles.get().t + q.totalUploads.get().t + len > MAX_TOTAL) { res.setHeader('Connection', 'close'); return send(res, 507, { error: 'storage_full' }); }
    if (q.userFiles.get(user).t + q.userUploads.get(user).t + len > MAX_USER) { res.setHeader('Connection', 'close'); return send(res, 507, { error: 'user_quota', maxBytes: MAX_USER }); }
    const id = crypto.randomBytes(16).toString('hex');
    const tmp = path.join(FILES_DIR, id + '.part');
    const final = path.join(FILES_DIR, id);
    const ws = fs.createWriteStream(tmp);
    let size = 0;
    req.on('data', (c) => { size += c.length; if (size > len) { req.destroy(); ws.destroy(); } });
    req.on('close', () => { if (!req.complete) { ws.destroy(); fs.unlink(tmp, () => { }); } });
    ws.on('error', () => { fs.unlink(tmp, () => { }); if (!res.headersSent) send(res, 500, { error: 'write_failed' }); });
    ws.on('finish', () => {
      if (size !== len) { fs.unlink(tmp, () => { }); return send(res, 400, { error: 'size_mismatch' }); }
      fs.renameSync(tmp, final);
      q.addFile.run(id, user, size, now());
      send(res, 200, { fileId: id, size });
    });
    req.pipe(ws);
    return;
  }

  // ----- chunked / resumable upload -----
  if (p === '/api/uploads' && req.method === 'POST') {
    const b = await readJson(req, 1024);
    const size = Number(b.size);
    if (!Number.isInteger(size) || size < 1) return send(res, 400, { error: 'bad_size' });
    if (size > MAX_UPLOAD) return send(res, 413, { error: 'file_too_large', maxBytes: MAX_UPLOAD });
    if (q.totalFiles.get().t + q.totalUploads.get().t + size > MAX_TOTAL) return send(res, 507, { error: 'storage_full' });
    if (freeSpace() - size < MIN_FREE) return send(res, 507, { error: 'disk_full' });
    const mine = q.userUploads.get(user);
    if (mine.n >= MAX_OPEN_UPLOADS) return send(res, 429, { error: 'too_many_uploads' });
    if (q.userFiles.get(user).t + mine.t + size > MAX_USER) return send(res, 507, { error: 'user_quota', maxBytes: MAX_USER });
    const id = crypto.randomBytes(16).toString('hex');
    fs.closeSync(fs.openSync(path.join(UPLOADS_DIR, id + '.part'), 'w'));
    q.addUp.run(id, user, size, now());
    return send(res, 200, { uploadId: id, offset: 0, size, chunkMax: CHUNK_MAX });
  }

  const um = /^\/api\/uploads\/([a-f0-9]{32})$/.exec(p);
  if (um) {
    const up = q.up.get(um[1]);
    if (!up || up.owner !== user) return send(res, 404, { error: 'no_such_upload' });
    if (req.method === 'GET') return send(res, 200, { offset: up.off, size: up.size });
    if (req.method === 'PATCH') {
      const reqOff = Number(req.headers['upload-offset']);
      const len = Number(req.headers['content-length']);
      if (!Number.isInteger(reqOff) || !len || len > CHUNK_MAX || reqOff + len > up.size) {
        res.setHeader('Connection', 'close'); return send(res, 400, { error: 'bad_chunk' });
      }
      if (reqOff !== up.off) { res.setHeader('Connection', 'close'); return send(res, 409, { error: 'offset_mismatch', offset: up.off }); }
      if (inflight.has(up.id)) { res.setHeader('Connection', 'close'); return send(res, 409, { error: 'busy', offset: up.off }); }
      inflight.add(up.id);
      const part = path.join(UPLOADS_DIR, up.id + '.part');
      const ws = fs.createWriteStream(part, { flags: 'r+', start: reqOff });
      let got = 0;
      const done = () => inflight.delete(up.id);
      req.on('data', (c) => { got += c.length; if (got > len) { req.destroy(); ws.destroy(); } });
      req.on('close', () => { if (!req.complete) { ws.destroy(); done(); } });
      ws.on('error', () => { done(); if (!res.headersSent) send(res, 500, { error: 'write_failed' }); });
      ws.on('finish', () => {
        done();
        if (got !== len) return send(res, 400, { error: 'size_mismatch', offset: up.off });
        const newOff = reqOff + len;
        if (newOff === up.size) {
          fs.renameSync(part, path.join(FILES_DIR, up.id));
          q.addFile.run(up.id, user, up.size, now());
          q.delUp.run(up.id);
          return send(res, 200, { offset: newOff, done: true, fileId: up.id, size: up.size });
        }
        q.setOff.run(newOff, now(), up.id);
        send(res, 200, { offset: newOff, done: false });
      });
      req.pipe(ws);
      return;
    }
  }

  // ----- download (with Range support so big files can resume) -----
  const fm = /^\/api\/file\/([a-f0-9]{32})$/.exec(p);
  if (fm && req.method === 'GET') {
    const f = q.file.get(fm[1]);
    if (!f) return send(res, 404, { error: 'not_found' });
    let start = 0, end = f.size - 1, status = 200;
    const range = req.headers.range;
    if (range) {
      const m = /^bytes=(\d*)-(\d*)$/.exec(range);
      if (!m || (m[1] === '' && m[2] === '')) { res.writeHead(416, { 'Content-Range': `bytes */${f.size}` }); return res.end(); }
      if (m[1] === '') start = Math.max(0, f.size - Number(m[2]));
      else { start = Number(m[1]); if (m[2] !== '') end = Math.min(Number(m[2]), f.size - 1); }
      if (start > end || start >= f.size) { res.writeHead(416, { 'Content-Range': `bytes */${f.size}` }); return res.end(); }
      status = 206;
    }
    const rs = fs.createReadStream(path.join(FILES_DIR, fm[1]), { start, end });
    rs.on('open', () => {
      const h = { 'Content-Type': 'application/octet-stream', 'Content-Length': end - start + 1, 'Accept-Ranges': 'bytes', 'Cache-Control': 'private, max-age=86400' };
      if (status === 206) h['Content-Range'] = `bytes ${start}-${end}/${f.size}`;
      res.writeHead(status, h);
      rs.pipe(res);
    });
    rs.on('error', () => { if (!res.headersSent) send(res, 404, { error: 'not_found' }); else res.destroy(); });
    res.on('close', () => rs.destroy());
    return;
  }

  return send(res, 404, { error: 'not_found' });
}
/** The /api/stickers… and /api/sticker/<id> routes; false when the path is not one of them. */
async function stickerRoute(req, res, p, url, user) {
  const im = /^\/api\/sticker\/([a-f0-9]{32})$/.exec(p);
  if (im && req.method === 'GET') {
    const img = stickers.image(im[1]);
    if (!img) return send(res, 404, { error: 'no_such_sticker' });
    res.writeHead(200, { 'Content-Type': img.mime, 'Content-Length': img.data.length, 'Cache-Control': 'private, max-age=31536000, immutable' });
    return res.end(img.data);
  }
  // the user's other devices reload their sticker panel
  const changed = (users) => { for (const u of users || [user]) emit(u, 'stickers', {}); };
  try {
    if (p === '/api/stickers' && req.method === 'GET') return send(res, 200, stickers.listFor(user));
    if (p === '/api/stickers/packs' && req.method === 'POST') {
      const b = await readJson(req, 2048);
      const id = stickers.createPack(user, b.title);
      changed();
      return send(res, 200, stickers.packFor(user, id));
    }
    if (p === '/api/stickers/order' && req.method === 'POST') {
      const b = await readJson(req, 65536);
      stickers.reorder(user, b.packs);
      changed();
      return send(res, 200, { ok: true });
    }
    const pm = /^\/api\/stickers\/pack\/([a-f0-9]{16})(?:\/(add|remove|rename|sticker))?$/.exec(p);
    if (pm) {
      const [, id, act] = pm;
      if (!act && req.method === 'GET') {
        const pk = stickers.packFor(user, id);
        return pk ? send(res, 200, pk) : send(res, 404, { error: 'no_such_pack' });
      }
      if (!act && req.method === 'DELETE') { changed(stickers.deletePack(user, id)); return send(res, 200, { ok: true }); }
      if (act === 'add' && req.method === 'POST') { stickers.addToCollection(user, id); changed(); return send(res, 200, stickers.packFor(user, id)); }
      if (act === 'remove' && req.method === 'POST') { stickers.removeFromCollection(user, id); changed(); return send(res, 200, { ok: true }); }
      if (act === 'rename' && req.method === 'POST') {
        const b = await readJson(req, 2048);
        stickers.renamePack(user, id, b.title);
        changed();
        return send(res, 200, stickers.packFor(user, id));
      }
      if (act === 'sticker' && req.method === 'POST') {
        const max = stickers.config().max_kb * 1024;
        const len = Number(req.headers['content-length']);
        if (!len || len > max) { res.setHeader('Connection', 'close'); return send(res, 413, { error: 'sticker_too_large', maxBytes: max }); }
        if (limited('stk:' + user, 300)) return send(res, 429, { error: 'rate_limited' });
        addFail('stk:' + user);
        const s = stickers.addSticker(user, id, await readBody(req, max), url.searchParams.get('emoji'));
        changed();
        return send(res, 200, s);
      }
    }
    const sm = /^\/api\/stickers\/sticker\/([a-f0-9]{32})$/.exec(p);
    if (sm && req.method === 'DELETE') { stickers.deleteSticker(user, sm[1]); changed(); return send(res, 200, { ok: true }); }
  } catch (e) {
    if (e instanceof stickers.StickerError) return send(res, e.status, { error: e.message });
    throw e;
  }
  return false;
}
const inflight = new Set();

const handler = (req, res) => {
  route(req, res).catch((e) => {
    if (!res.headersSent) send(res, e.code === 413 || e.code === 400 ? e.code : 500, { error: e.code ? e.message : 'server_error' });
    else res.destroy();
  });
};

let tlsOptions = null;
if (!PLAIN) {
  tlsOptions = {
    key: fs.readFileSync(path.join(CERT_DIR, 'key.pem')),
    cert: fs.readFileSync(path.join(CERT_DIR, 'cert.pem')),
    minVersion: 'TLSv1.2',
  };
}
const server = PLAIN ? http.createServer(handler) : https.createServer(tlsOptions, handler);
server.requestTimeout = 15 * 60 * 1000;
server.keepAliveTimeout = 65000;

// ---------- cleanup ----------
function cleanup() {
  try {
    const fcut = now() - FILE_TTL_DAYS * DAY;
    // 1.29: files kept in «پیام‌های ذخیره‌شده» or waiting in a scheduled message stay (they count toward the owner's quota)
    const keepF = `id NOT IN (SELECT file_id FROM messages WHERE sender=target AND deleted=0 AND file_id IS NOT NULL)
      AND id NOT IN (SELECT file_id FROM scheduled WHERE file_id IS NOT NULL)`;
    for (const f of db.prepare(`SELECT id FROM files WHERE ts<? AND ${keepF}`).all(fcut)) { try { fs.unlinkSync(path.join(FILES_DIR, f.id)); } catch { } }
    db.prepare(`DELETE FROM files WHERE ts<? AND ${keepF}`).run(fcut);
    db.prepare('DELETE FROM messages WHERE ts<? AND (sender<>target OR deleted=1)').run(now() - MSG_TTL_DAYS * DAY);
    db.prepare('DELETE FROM scheduled WHERE failed IS NOT NULL AND at<?').run(now() - SCHED_DAYS * DAY);
    db.prepare('DELETE FROM msg_history WHERE msg_id NOT IN (SELECT id FROM messages)').run();
    db.prepare('DELETE FROM reactions WHERE msg_id NOT IN (SELECT id FROM messages)').run();
    push.cleanup();
    usage.cleanup();
    auth.cleanup();
    db.prepare('DELETE FROM msg_changes WHERE ts<?').run(now() - MSG_TTL_DAYS * DAY);
    db.prepare('DELETE FROM sessions WHERE created<?').run(now() - SESSION_DAYS * DAY);
    for (const u of db.prepare('SELECT id FROM uploads WHERE ts<?').all(now() - DAY)) {
      try { fs.unlinkSync(path.join(UPLOADS_DIR, u.id + '.part')); } catch { }
      q.delUp.run(u.id);
    }
    for (const n of fs.readdirSync(FILES_DIR)) {
      if (!n.endsWith('.part')) continue;
      const fp = path.join(FILES_DIR, n);
      if (now() - fs.statSync(fp).mtimeMs > 3600e3) fs.unlinkSync(fp);
    }
  } catch (e) { console.error('cleanup error', e.message); }
}
setInterval(cleanup, 3600e3);
cleanup();

stats.start();
usage.start();
require('./turnlog').start(process.env.TURN_LOG_FILE, usage.add); // 1.19: TURN relay traffic per user
backup.startScheduler();

// ---------- admin panel (separate listener, localhost by default) ----------
const ctx = { kick, refreshAll, stickersChanged: (users) => { for (const u of users || connectedUsers()) emit(u, 'stickers', {}); }, appUpdated: () => { for (const u of connectedUsers()) emit(u, 'app_update', {}); }, profileChanged, onlineUsers: connectedUsers, isOnline: isConnected, apkPath: APK, apkInfo };
require('./adminpanel').start(ctx, tlsOptions);

// ---------- web version / PWA for iPhone (own port and certificate, same API) ----------
const siteInfo = () => ({ title: getSetting('site_title', ''), about: getSetting('site_about', ''), contact: getSetting('site_contact', '') });
require('./web').start(handler, {
  plain: PLAIN, certDir: path.join(CERT_DIR, 'web'), publicHost: PUBLIC_HOST, serveApk, apkInfo, site: siteInfo, acmeDir: path.join(DATA_DIR, 'acme'),
});

server.listen(PORT, '0.0.0.0', () => console.log(`messenger listening on ${PORT} (${PLAIN ? 'PLAIN HTTP - test only' : 'TLS'})`));
for (const s of ['SIGTERM', 'SIGINT']) process.on(s, () => { server.close(); process.exit(0); });
module.exports = { ctx };
