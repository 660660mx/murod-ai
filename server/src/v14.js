/* 1.4: chempionatlar, ⭐ almashish, maslahat, guruh sozlamalari, qoʻngʻiroq cheklovi, ochiq admin kuzatuvi, oʻyin arxivi, murojaatlar */
import { code, day, str, int } from './util.js';
const DAY = 864e5, TZ = 5 * 36e5, HOUR = 36e5, WAIT = 3e5, E = e => { throw { err: e }; }, C = globalThis.CAT, { minPacks } = globalThis.E108;
/* Toshkent vaqti bilan kun boshi (00:01) va oxiri (23:59) */
const at = (d, h = 0, m = 0) => Date.parse(d + 'T00:00:00Z') - TZ + h * 36e5 + m * 6e4, add = (d, n) => new Date(Date.parse(d + 'T00:00:00Z') + n * DAY).toISOString().slice(0, 10);
const eom = d => { const [y, m] = d.split('-').map(Number); return new Date(Date.UTC(y, m, 0)).toISOString().slice(0, 10); };
/* Qaysi chempionat qachon: [yozilish boshi, yozilish oxiri, oʻyin boshi, oʻyin oxiri] */
export function champs(now) {
  const d = day(now), o = [], put = (k, s, ra, rb, a, b) => o.push({ id: k + s, k, ra, rb, a, b });
  for (const x of [d, add(d, 1)]) put('d', x, at(add(x, -1), 0, 1), at(add(x, -1), 23, 59), at(x, 0, 1), at(x, 23, 59));
  const w = (new Date(d + 'T00:00:00Z').getUTCDay() + 6) % 7; for (const x of [add(d, -w), add(d, 7 - w)]) put('w', x, at(add(x, -1), 0, 1), at(add(x, -1), 23, 59), at(x, 0, 1), at(x, 23, 59));
  for (const x of [d.slice(0, 8) + '01', add(eom(d), 1)]) put('m', x, at(add(x, -1), 0, 1), at(add(x, -1), 23, 59), at(x, 0, 1), at(eom(x), 23, 59));
  for (const y of [d.slice(0, 4), String(+d.slice(0, 4) + 1)]) put('y', y, at(y + '-01-01', 0, 1), at(y + '-11-25', 23, 59), at(y + '-01-01', 0, 1), at(y + '-11-25', 23, 59));
  return o;
}
const CAP = 1000, CST = { d: [1, 1, 1], w: [2, 2, 2], m: [3, 3, 3], y: [10, 9, 8, 7, 6, 5, 4, 3, 2, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1] };
export const HLP = { 1: 5, 7: 15, 30: 30, 365: 200 };
export function schema(sql) {
  for (const x of ['users ADD COLUMN hlp INT DEFAULT 0', 'users ADD COLUMN hpk INT DEFAULT 0', "users ADD COLUMN cfg TEXT DEFAULT '{}'", "chats ADD COLUMN av TEXT DEFAULT ''", "chats ADD COLUMN un TEXT DEFAULT ''", "chats ADD COLUMN perm TEXT DEFAULT '{}'"]) try { sql.exec('ALTER TABLE ' + x); } catch { }
  sql.exec(`CREATE TABLE IF NOT EXISTS champ(id TEXT PRIMARY KEY, st TEXT, win TEXT, t INT);
  CREATE TABLE IF NOT EXISTS chp(cid TEXT, uid TEXT, w INT DEFAULT 0, g INT DEFAULT 0, out INT DEFAULT 0, tb TEXT DEFAULT '', t INT DEFAULT 0, PRIMARY KEY(cid, uid)); CREATE INDEX IF NOT EXISTS chp1 ON chp(cid, w);
  CREATE TABLE IF NOT EXISTS cwait(cid TEXT, uid TEXT, w INT, t INT, PRIMARY KEY(cid, uid));
  CREATE TABLE IF NOT EXISTS invm(uid TEXT, m TEXT, n INT DEFAULT 0, PRIMARY KEY(uid, m));
  CREATE TABLE IF NOT EXISTS arch(id TEXT PRIMARY KEY, t INT, wk TEXT, n INT, who TEXT, z BLOB); CREATE INDEX IF NOT EXISTS ar1 ON arch(wk, t);
  CREATE TABLE IF NOT EXISTS sup(id INTEGER PRIMARY KEY AUTOINCREMENT, uid TEXT, adm TEXT DEFAULT '', k TEXT, x TEXT, m TEXT, t INT, seen INT DEFAULT 0); CREATE INDEX IF NOT EXISTS su1 ON sup(uid, id);`);
}
const wkOf = t => { const d = day(t); return add(d, -((new Date(d + 'T00:00:00Z').getUTCDay() + 6) % 7)); };

let SH = 0; const now = () => Date.now() + SH;   // SH faqat sinovda (env.TEST) oʻzgaradi
export const cnow = () => now();
export function install(Hub, API, ADM) {
  ADM.tshift = { p: 'own', f(d) { if (this.env.TEST !== '1') E('yoʻq'); if (d.wait) this.q('UPDATE cwait SET t=t-?', d.wait); if (d.to != null) SH = d.to; this.cTick(); return { now: now() }; } };
  const P = Hub.prototype, me = (h, id) => ({ me: h.pub(h.user(id), true) }), tellMe = (h, id) => h.send(id, { e: 'me', ...me(h, id) });
  P.fr = function (a, b) { return !!this.one('SELECT 1 x FROM friends WHERE a=? AND b=? AND st=1', a, b); };
  P.blk = function (a, b) { return !!this.one('SELECT 1 x FROM blocks WHERE (a=? AND b=?) OR (a=? AND b=?)', a, b, b, a); };
  P.ucfg = function (u) { return JSON.parse(u.cfg || '{}'); };
  /* doʻst boʻlmagan odam yozolmasin deb belgilangan boʻlsa */
  P.canWrite = function (u, o) { if (this.blk(u.id, o.id)) E('blok'); if (this.ucfg(o).nodm && !this.fr(u.id, o.id)) E('nodm'); };
  API.setp = function (u, d) { const c = this.ucfg(u); if ('nodm' in d) c.nodm = d.nodm ? 1 : 0; this.q('UPDATE users SET cfg=? WHERE id=?', JSON.stringify(c), u.id); return me(this, u.id); };
  API.blocked = function (u) { return { list: this.q('SELECT u.* FROM blocks b JOIN users u ON u.id=b.b WHERE b.a=?', u.id).map(x => this.pub(x)) }; };

  /* ---- ⭐ → soʻm(bit) ---- */
  API.swap = function (u, d) { const n = Number.isInteger(d.n) && d.n > 0 && d.n <= 1e7 ? d.n : 0; if (!n) E('yoʻq'); if (u.star < n) E('money'); this.money(u.id, n * this.eco().rate, -n, '⭐ → soʻm(bit)'); return me(this, u.id); };
  /* ---- maslahat ---- */
  API.hlp = function (u, d) { const n = +d.days, s = HLP[n]; if (!s) E('yoʻq'); if (u.star < s) E('money'); const t = Date.now(); this.money(u.id, 0, -s, 'maslahat ' + n + ' kun'); this.q('UPDATE users SET hlp=?, hpk=? WHERE id=?', Math.max(t, u.hlp) + n * DAY, n >= 30 ? Math.max(t, u.hpk) + n * DAY : u.hpk, u.id); this.rule(u.id, { hl: this.user(u.id).hlp, pk: this.peek(this.user(u.id)) }); return me(this, u.id); };
  P.peek = u => Math.min(u.vip || 0, u.hlp || 0);   /* VIP va istalgan muddatli maslahat */

  /* ---- ketma-ket kunlar va oylik taklif ---- */
  P.visit = function (id) {
    const u = this.user(id); if (!u) return; const x = JSON.parse(u.d), t = day(); if (x.ld === t) return; x.lc = x.ld === day(Date.now() - DAY) ? (x.lc || 0) + 1 : 1; if (x.lc === 1) x.lg = []; if (x.lc > 365) { x.lc = 1; x.lg = []; } x.ld = t; this.q('UPDATE users SET d=? WHERE id=?', JSON.stringify(x), id);
  };
  P.hours = function (u) { const x = JSON.parse(u.d), L = new Set(this.q('SELECT day FROM days WHERE uid=? AND ms>=? AND day>?', u.id, HOUR, x.h5 || '0').map(r => r.day)); let d = day(), n = 0; if (!L.has(d)) d = add(d, -1); while (L.has(d)) { n++; d = add(d, -1); } return n; };
  P.streaks = function (u) { const x = JSON.parse(u.d), t = day().slice(0, 7), L = this.q('SELECT i.n,u.nick,u.id FROM invm i JOIN users u ON u.id=i.uid WHERE i.m=? ORDER BY i.n DESC LIMIT 3', t); return { days: x.lc || 0, got: x.lg || [], hours: this.hours(u), today: this.one('SELECT ms FROM days WHERE uid=? AND day=?', u.id, day())?.ms || 0, inv: L, myinv: this.one('SELECT n FROM invm WHERE uid=? AND m=?', u.id, t)?.n || 0 }; };
  API.streaks = function (u) { return this.streaks(u); };
  API.sgift = function (u, d) {
    const x = JSON.parse(u.d); let s = 0; if (d.k === 'h5') { if (this.hours(u) < 5) E('erta'); x.h5 = day(); s = 1; } else { const n = +d.k, S = { 10: 2, 30: 3, 365: 50 }[n]; if (!S || (x.lc || 0) < n || x.lg?.includes(n)) E('erta'); (x.lg ||= []).push(n); s = S; }
    this.q('UPDATE users SET d=? WHERE id=?', JSON.stringify(x), u.id); this.money(u.id, 0, s, 'sovgʻa: ' + d.k); return { star: s, ...me(this, u.id) };
  };
  const ref0 = P.referred; P.referred = function (r, u) { ref0.call(this, r, u); this.q('INSERT INTO invm VALUES(?,?,1) ON CONFLICT(uid,m) DO UPDATE SET n=n+1', r, day().slice(0, 7)); };

  /* ---- chempionat: kunlik, haftalik, oylik (1x1, yutqazgan chiqadi) va yillik (eng koʻp gʻalaba) ---- */
  P.cGet = function (id) { return champs(now()).find(c => c.id === id); };
  P.cWin = function (id) { const r = this.one('SELECT win FROM champ WHERE id=? AND st=\'done\'', id); return r ? JSON.parse(r.win).map(x => { const u = this.user(x.id); return { ...x, nick: u?.nick || x.nick, av: u?.av || '10', prem: !!u?.prem }; }) : null; };
  P.cPub = function (c, uid) {
    const t = now(), my = this.one('SELECT * FROM chp WHERE cid=? AND uid=?', c.id, uid), n = this.one('SELECT COUNT(*) n FROM chp WHERE cid=?', c.id).n;
    return { ...c, now: t, n, cap: c.k === 'y' ? 0 : CAP, reg: t >= c.ra && t <= c.rb, live: t >= c.a && t <= c.b, my: my ? { w: my.w, g: my.g, out: my.out, tb: my.tb } : null, wait: this.one('SELECT t FROM cwait WHERE cid=? AND uid=?', c.id, uid)?.t || 0, left: this.one('SELECT COUNT(*) n FROM chp WHERE cid=? AND out=0', c.id).n, star: CST[c.k],
      top: this.q('SELECT p.w,p.g,p.out,u.id,u.nick,u.av,u.prem FROM chp p JOIN users u ON u.id=p.uid WHERE p.cid=? AND p.g>0 ORDER BY p.w DESC,p.g DESC,p.t LIMIT ?', c.id, c.k === 'y' ? 20 : 10) };
  };
  API.champs = function (u) { const L = champs(now()).map(c => this.cPub(c, u.id)), pr = {}; for (const k of 'dwmy') { const r = this.one("SELECT id FROM champ WHERE st='done' AND id LIKE ? AND win<>'[]' ORDER BY id DESC LIMIT 1", k + '%'); if (r) pr[k] = { id: r.id, win: this.cWin(r.id) }; } return { list: L, prev: pr }; };
  API.cjoin = function (u, d) { const c = this.cGet(String(d.id)), t = now(); if (!c || t < c.ra || t > c.rb) E('erta'); if (c.k !== 'y' && this.one('SELECT COUNT(*) n FROM chp WHERE cid=?', c.id).n >= CAP) E('full'); this.q('INSERT OR IGNORE INTO chp(cid,uid,t) VALUES(?,?,?)', c.id, u.id, t); this.q("INSERT OR IGNORE INTO champ VALUES(?,'reg','[]',?)", c.id, c.b); this.wake(Math.max(c.a, t) + 500 - SH); return { c: this.cPub(c, u.id) }; };
  API.cleave = function (u, d) { const c = this.cGet(String(d.id)); if (!c || now() >= c.a) E('erta'); this.q('DELETE FROM chp WHERE cid=? AND uid=?', c.id, u.id); return { c: this.cPub(c, u.id) }; };
  API.cplay = function (u, d) {
    const c = this.cGet(String(d.id)), t = now(), p = c && this.one('SELECT * FROM chp WHERE cid=? AND uid=?', c.id, u.id); if (!p || c.k === 'y' || t < c.a || t > c.b) E('erta'); if (p.out) E('chiqdi'); if (p.tb) { if (this.rooms.has(p.tb) || t - p.t < 9e4) return { id: p.tb }; this.q("UPDATE chp SET tb='' WHERE cid=? AND uid=?", c.id, u.id); }
    if (d.off) { this.q('DELETE FROM cwait WHERE cid=? AND uid=?', c.id, u.id); return {}; }
    this.q('DELETE FROM cwait WHERE uid=?', u.id); const L = this.q('SELECT * FROM cwait WHERE cid=? ORDER BY ABS(w-?),t', c.id, p.w).filter(x => this.online(x.uid) || (this.q('DELETE FROM cwait WHERE cid=? AND uid=?', c.id, x.uid), false)), o = L.find(x => x.w === p.w || t - x.t > 12e4);
    if (o) { this.q('DELETE FROM cwait WHERE cid=? AND uid=?', c.id, o.uid); return { id: this.cOpen(c, [u.id, o.uid]) }; } this.q('INSERT INTO cwait VALUES(?,?,?,?)', c.id, u.id, p.w, t); this.wake(t + WAIT + 200 - SH); return { wait: t };
  };
  P.cOpen = function (c, ids) {
    const T = code(12), nm = c.k === 'x' ? c.nm : { d: 'Kunlik', w: 'Haftalik', m: 'Oylik' }[c.k] + ' chempionat', seats = ids.map(x => this.seatOf({ id: x })); if (seats.length < 2) seats.push(C.bot(Math.floor(Math.random() * 100), 50, Math.random)); for (const x of ids) this.q('UPDATE chp SET tb=?,t=? WHERE cid=? AND uid=?', T, now(), c.id, x);
    this.ctx.waitUntil(this.env.TABLE.get(this.env.TABLE.idFromName(T)).open(T, { n: 2, ts: 1, team: 0, deal: 6, packs: minPacks(2, 6), mode: 'single', stake: 0, open: 0, cash: 1, name: nm, tour: { c: c.id } }, null, seats).catch(e => console.error('stol', e))); for (const x of ids) if (!this.send(x, { e: 'match', t: T, name: nm, rd: 0 })) this.push(x, 'match', nm, 'j:' + T); return T;
  };
  P.cEnd = function (cid, res) { for (const x of res) { this.q('UPDATE chp SET g=g+1, w=w+?, out=?, tb=\'\', t=? WHERE cid=? AND uid=?', x.w, x.w ? 0 : 1, now(), cid, x.uid); this.send(x.uid, { e: 'champ', id: cid, w: x.w }); } };
  P.cYear = function (f) { if (f.n - f.bots < 2) return; const c = champs(now()).find(x => x.k === 'y' && now() >= x.a && now() <= x.b); if (c) for (const x of f.res) this.q('UPDATE chp SET g=g+1, w=w+?, t=? WHERE cid=? AND uid=?', x.w, now(), c.id, x.uid); };
  /* budilnik: kutayotganlarga bot, tugagan chempionatlarga mukofot, boshlanganiga xabar */
  P.cTick = function () {
    const t = now(); let nx = t + 6 * HOUR; const near = x => { if (x > t) nx = Math.min(nx, x + 300); };
    for (const x of this.q('SELECT * FROM cwait')) { if (t - x.t < WAIT) { near(x.t + WAIT); continue; } this.q('DELETE FROM cwait WHERE cid=? AND uid=?', x.cid, x.uid); const c = this.cGet(x.cid); if (c && t < c.b && this.online(x.uid)) this.cOpen(c, [x.uid]); }
    for (const r of this.q("SELECT * FROM champ WHERE st<>'done'")) {
      if (r.t > t) near(r.t); const c = this.cGet(r.id);
      if (c && r.st === 'reg') { if (t >= c.a) { this.q("UPDATE champ SET st='live' WHERE id=?", r.id); const go = 'champs'; for (const p of this.q('SELECT uid FROM chp WHERE cid=?', r.id)) this.send(p.uid, { e: 'cstart', id: r.id }); if (this.pushOn) { this.q("INSERT INTO pq(uid,title,body,go) SELECT DISTINCT p.uid,'108 (101) Card club',?,? FROM (SELECT uid FROM push UNION SELECT uid FROM tg WHERE chat=1 AND ntf=1 AND uid<>'') p JOIN chp c ON c.uid=p.uid WHERE c.cid=?", '🏆 Chempionat boshlandi', go, r.id); } } else near(c.a); }
      if (r.t + 6e5 <= t || (r.t <= t && !this.one("SELECT 1 x FROM chp WHERE cid=? AND tb<>'' AND t>?", r.id, t - 6e5))) {
        const k = r.id[0], S = CST[k], W = this.q('SELECT p.uid id,p.w,p.g,u.nick FROM chp p JOIN users u ON u.id=p.uid WHERE p.cid=? AND p.w>0 ORDER BY p.w DESC,p.g DESC,p.t LIMIT ?', r.id, S.length).map((x, i) => ({ ...x, i: i + 1, s: S[i] }));
        this.q("UPDATE champ SET st='done',win=? WHERE id=?", JSON.stringify(W), r.id); this.q('DELETE FROM cwait WHERE cid=?', r.id); for (const x of W) { this.money(x.id, 0, x.s, `chempionat ${r.id}: ${x.i}-oʻrin`); this.send(x.id, { e: 'cprize', i: x.i, s: x.s, id: r.id }); tellMe(this, x.id); } this.q('DELETE FROM chp WHERE cid=? AND w=0', r.id);
      } else if (r.t <= t) near(t + 6e4);
    }
    const m = day(now()).slice(0, 7), lm = this.kv('invm', m); if (lm !== m) { const b = this.one('SELECT * FROM invm WHERE m=? ORDER BY n DESC LIMIT 1', lm); if (b) { this.money(b.uid, 0, 5, 'oyning eng faol taklifchisi'); this.send(b.uid, { e: 'cprize', i: 1, s: 5, id: 'inv' }); tellMe(this, b.uid); } this.q('DELETE FROM invm WHERE m<?', lm); } this.setkv('invm', m); near(at(eom(day(now())), 24, 1));
    for (const [k, v] of Object.entries(this.kv('ctime', {}))) { if (v <= Date.now()) this.callCut(k); else near(v); } this.q('DELETE FROM arch WHERE t<?', t - 90 * DAY); return nx - SH;
  };

  /* ---- qoʻngʻiroq: doʻst boʻlmaganga faqat VIP, VIP boʻlmaganga 1 soat ---- */
  P.callOk = function (u, ch) { if (ch.k === 'dm') { const o = ch.id.split(':').find(x => x !== u.id); if (this.blk(u.id, o)) E('blok'); const ow = this.user(o), cw = ow ? (JSON.parse(ow.d || '{}').callw || 0) : 0; if (cw === 2) E('nocallu'); if (cw === 1 && !this.fr(u.id, o)) E('fronly'); } const c = this.conf(); if (c.nocall) E('nocall'); if (JSON.parse(u.lim || '{}').call > Date.now()) E('nocall'); };
  P.callT = function (c, id, off) { const T = this.kv('ctime', {}), k = c + '|' + id; if (off) { if (!(k in T)) return; delete T[k]; } else { if (this.user(id).vip > Date.now()) return 0; const lim = Date.now() + (this.conf().callmin || 10) * 6e4; T[k] = T[k] > Date.now() ? T[k] : lim; this.wake(T[k] + 300); } this.setkv('ctime', T); return T[k]; };
  P.callCut = function (k, r = 'hour') { const [c, id] = k.split('|'); this.callT(c, id, 1); const s = this.calls?.get(c); this.send(id, { e: 'callcut', chat: c, r }); if (s?.delete(id)) { if (!s.size) this.calls.delete(c); this.keepCalls(); for (const x of s) this.send(x, { e: 'callout', chat: c, id }); this.calln(this.one('SELECT * FROM chats WHERE id=?', c)); } };
  P.keepCalls = function () { this.setkv('calls', [...this.calls || []].map(([c, s]) => [c, [...s]])); };

  /* ---- guruh: rasm, @havola, ruxsatlar, odam qoʻshish ---- */
  const role = (h, c, u) => h.one("SELECT c.*,m.role FROM chats c JOIN mem m ON m.chat=c.id AND m.uid=? WHERE c.id=? AND c.k<>'dm' AND m.role>=0", u, String(c));
  API.setchat = function (u, d) {
    const c = role(this, d.id, u.id); if (!c || c.role < 1) E('ruxsat'); const name = str(d.name ?? c.name, 40); if (name.length < 2) E('nom'); let av = c.av, un = str(d.un ?? c.un, 24).replace(/^@/, '').toLowerCase();
    if (un && !/^[a-z0-9_]{4,24}$/.test(un)) E('user'); if (un && un !== c.un && (this.one('SELECT 1 x FROM chats WHERE un=?', un) || this.one('SELECT 1 x FROM users WHERE user=?', un))) E('band');
    if (d.av) { const m = this.one('SELECT id,type FROM media WHERE id=? AND uid=? AND part=0', String(d.av), u.id); if (!m || !/^image\/(jpeg|png|webp)$/.test(m.type)) E('rasm'); this.q('UPDATE media SET keep=1 WHERE id=?', m.id); av = m.id; }
    const p = { ...JSON.parse(c.perm || '{}') }; for (const k of ['noadd', 'nosay', 'nocall']) if (k in d) p[k] = d[k] ? 1 : 0; this.q('UPDATE chats SET name=?,av=?,un=?,perm=?,open=? WHERE id=?', name, av, un, JSON.stringify(p), 'open' in d ? (d.open ? 1 : 0) : c.open, c.id); return {};
  };
  API.addmem = function (u, d) {
    const c = role(this, d.id, u.id); if (!c || (c.role < 1 && (c.k === 'channel' || JSON.parse(c.perm || '{}').noadd))) E('ruxsat'); this.limit('ginv' + u.id, 100, HOUR); let n = 0, inv = 0; const li = this.one('SELECT COALESCE(MAX(id),0) i FROM msgs WHERE chat=?', c.id).i;
    for (const x of (d.ids || []).slice(0, 30)) { const o = this.user(String(x)); if (!o || o.id === u.id || this.blk(u.id, o.id) || this.one('SELECT 1 x FROM mem WHERE chat=? AND uid=?', c.id, o.id)) continue; if (this.fr(u.id, o.id)) { this.q('INSERT INTO mem VALUES(?,?,0,?)', c.id, o.id, li); this.mxset(c.id, o.id, 'fr', li); this.send(o.id, { e: 'gadd', chat: c.id, name: c.name, by: u.nick }); n++; } else if (!this.ucfg(o).nodm) { const r = API.dm.call(this, u, { id: o.id }); API.say.call(this, u, { id: r.id, inv: { c: c.code, n: c.name, k: c.k } }); inv++; } } return { n, inv };
  };

  /* ---- murojaat: shikoyat, taklif, suhbat (surat va video bilan) ---- */
  const KS = ['shikoyat', 'taklif', 'murojaat'];
  API.sup = function (u) { this.q("UPDATE sup SET seen=1 WHERE uid=? AND adm<>''", u.id); return { list: this.q('SELECT id,adm,k,x,m,t,seen FROM sup WHERE uid=? ORDER BY id DESC LIMIT 100', u.id).reverse().map(x => ({ ...x, adm: !!x.adm, m: x.m && JSON.parse(x.m) })) }; };
  API.supsay = function (u, d) { this.limit('sup' + u.id, 30, HOUR); const x = str(d.x, 2000); let m = null; if (d.med) { const f = this.one('SELECT id,type,name,size FROM media WHERE id=? AND uid=? AND part=0', String(d.med), u.id); if (!f) E('fayl'); this.q('UPDATE media SET keep=1 WHERE id=?', f.id); m = JSON.stringify(f); } if (!x && !m) E('boʻsh'); this.q('INSERT INTO sup(uid,k,x,m,t) VALUES(?,?,?,?,?)', u.id, KS.includes(d.k) ? d.k : 'murojaat', x, m, Date.now()); this.admDM('🆘 Yangi murojaat: ' + str(x || '-', 80), 'msgs', 'sup'); return API.sup.call(this, u); };

  /* ---- arxiv: kamida 2 odam qatnashgan har bir oʻyin ---- */
  P.arch = function (id, n, who, z) { const t = Date.now(); this.q('INSERT OR REPLACE INTO arch VALUES(?,?,?,?,?,?)', id + ':' + t, t, wkOf(t), n, who, z); };

  /* ================= ADMIN ================= */
  /* Kuzatuv ochiq: suhbat yoki stoldagilar ekranida qizil chet va koʻz belgisi yonadi */
  P.modOn = function (c, on = 1) { for (const p of this.q('SELECT uid FROM mem WHERE chat=? AND role>=0 LIMIT 500', c)) this.send(p.uid, { e: 'mod', chat: c, on }); };
  const nm = (h, c) => c.k === 'dm' ? c.id.split(':').map(x => h.user(x)?.nick || '?').join(' ↔ ') : c.name;
  ADM.allchats = { p: 'chat', f(d) { const q = str(d.q, 30).replace(/[%_]/g, ''), u = d.uid ? String(d.uid) : ''; return { list: this.q(`SELECT c.*,(SELECT MAX(id) FROM msgs WHERE chat=c.id) li,(SELECT COUNT(*) FROM mem WHERE chat=c.id) n FROM chats c WHERE (?='' OR EXISTS(SELECT 1 FROM mem WHERE chat=c.id AND uid=?)) AND (?='' OR c.k=?) AND (?='' OR c.name LIKE ? OR (c.k='dm' AND EXISTS(SELECT 1 FROM mem m JOIN users z ON z.id=m.uid WHERE m.chat=c.id AND z.nick LIKE ?))) ORDER BY li DESC LIMIT 100`, u, u, str(d.k, 8), str(d.k, 8), q, `%${q}%`, `%${q}%`).map(c => { const l = c.li && this.one('SELECT t,k,x FROM msgs WHERE id=?', c.li); return { id: c.id, k: c.k, name: nm(this, c), n: c.n, open: c.open, t: l?.t || c.t, call: this.calls?.get(c.id)?.size || 0 }; }) }; } };
  ADM.watch = { p: 'chat', f(d, s) { const c = this.one('SELECT * FROM chats WHERE id=?', String(d.id)); if (!c) E('yoʻq'); if (!d.again) this.log(s.login, 'suhbatni ochiq kuzatdi', { id: c.id, nom: nm(this, c) }); this.modOn(c.id); return { k: c.k, name: nm(this, c), call: [...this.calls?.get(c.id) || []].map(x => ({ id: x, nick: this.user(x)?.nick, ...(this.cst?.get(c.id + '|' + x) || {}) })), mem: this.q('SELECT u.id,u.nick,u.av,m.role FROM mem m JOIN users u ON u.id=m.uid WHERE m.chat=? ORDER BY m.role DESC LIMIT 100', c.id), list: this.q('SELECT x.id,x.uid,x.k,x.x,x.m,x.t,x.del,u.nick FROM msgs x LEFT JOIN users u ON u.id=x.uid WHERE x.chat=? ORDER BY x.id DESC LIMIT 100', c.id) }; } };
  ADM.watchoff = { p: 'chat', f(d) { this.modOn(String(d.id), 0); } };
  ADM.dmsg = { p: 'chat', f(d, s) { const m = this.one('SELECT * FROM msgs WHERE id=?', int(d.id, 0, 9e15)); if (!m) E('yoʻq'); this.q('UPDATE msgs SET del=1 WHERE id=?', m.id); for (const p of this.q('SELECT uid FROM mem WHERE chat=?', m.chat)) this.send(p.uid, { e: 'unsay', chat: m.chat, id: m.id }); this.log(s.login, 'xabar oʻchdi', { id: m.id }); } };
  /* Admin qoʻngʻiroqqa koʻrinib qoʻshiladi: hamma ekranida kichik «Administrator» oynasi chiqadi */
  P.aq = function () { return this.asig ||= new Map(); };
  ADM.cjoin = { p: 'chat', f(d, s) { const c = String(d.id), S = this.calls?.get(c); if (!S?.size) E('yoʻq'); this.log(s.login, 'qoʻngʻiroqqa ochiq qoʻshildi', { id: c }); this.aq().set(c, { t: Date.now(), q: [] }); this.modOn(c); return { others: [...S], ice: null }; } };
  ADM.csig = { p: 'chat', f(d) { const c = String(d.id), A = this.aq().get(c); if (!A) E('yoʻq'); A.t = Date.now(); for (const x of d.out || []) this.send(String(x.to), { e: 'rtc', chat: c, from: 'adm', nick: '🛡 Administrator', d: x.d }); const q = A.q; A.q = []; if (d.off) { this.aq().delete(c); for (const x of this.calls?.get(c) || []) this.send(x, { e: 'callout', chat: c, id: 'adm' }); this.modOn(c, 0); } return { q, in: [...this.calls?.get(c) || []] }; } };
  ADM.ice = { p: 'chat', f() { return API.ice.call(this); } };
  ADM.tsig = { p: 'chat', async f(d, s) { const id = String(d.id); if (!this.rooms.has(id)) E('yoʻq'); if (d.first) this.log(s.login, 'stol suhbatiga ochiq qoʻshildi', { id }); return this.env.TABLE.get(this.env.TABLE.idFromName(id)).asig({ out: d.out, off: d.off }); } };
  ADM.ccut = { p: 'chat', f(d, s) { const c = String(d.id), L = d.uid ? [String(d.uid)] : [...this.calls?.get(c) || []]; for (const x of L) this.callCut(c + '|' + x, 'admin'); if (d.h && d.uid) { const u = this.user(String(d.uid)), l = JSON.parse(u.lim || '{}'); l.call = Date.now() + int(d.h, 1, 876000) * HOUR; this.q('UPDATE users SET lim=? WHERE id=?', JSON.stringify(l), u.id); } this.log(s.login, 'qoʻngʻiroqni uzdi', { id: c, uid: d.uid, soat: d.h }); } };
  ADM.nocall = { p: 'chat', f(d, s) { const u = this.user(String(d.id)); if (!u) E('yoʻq'); const l = JSON.parse(u.lim || '{}'); l.call = d.h ? Date.now() + int(d.h, 1, 876000) * HOUR : 0; this.q('UPDATE users SET lim=? WHERE id=?', JSON.stringify(l), u.id); if (d.h) for (const [c, S] of [...this.calls || []]) if (S.has(u.id)) this.callCut(c + '|' + u.id, 'admin'); this.log(s.login, 'qoʻngʻiroq taqiqi', { id: u.id, soat: d.h || 0 }); } };
  ADM.setcall = { p: 'own', f(d, s) { const c = this.conf(); c.callmin = int(d.min, 1, 1440, 60); c.nocall = d.off ? 1 : 0; this.setkv('conf', c); this.log(s.login, 'qoʻngʻiroq sozlamasi', { daqiqa: c.callmin, yopiq: c.nocall }); } };
  ADM.full = { p: 'users', f(d) {   // oʻyinchining toʻliq kartasi
    const u = this.user(String(d.id)); if (!u) E('yoʻq'); const S = f => this.one('SELECT COALESCE(SUM(games),0) g,COALESCE(SUM(wins),0) w,COALESCE(SUM(ms),0) ms,COALESCE(SUM(money),0) m FROM days WHERE uid=? AND day>=?', u.id, f), t = Date.now();
    return { u: { ...this.pub(u, true), ban: u.ban, created: u.created, hlp: u.hlp, hpk: u.hpk }, day: S(day()), week: S(day(t - 6 * DAY)), month: S(day(t - 29 * DAY)), year: S(day(t - 364 * DAY)), days: this.q('SELECT day,games,wins,ms FROM days WHERE uid=? ORDER BY day DESC LIMIT 30', u.id), friends: this.q('SELECT u.id,u.nick,u.av FROM friends f JOIN users u ON u.id=f.b WHERE f.a=? AND f.st=1 LIMIT 200', u.id).map(x => ({ ...x, on: this.online(x.id) })), games: this.q("SELECT id,t,n,who FROM arch WHERE who LIKE ? ORDER BY t DESC LIMIT 30", `%"${u.id}"%`), room: [...this.rooms.values()].find(r => r.who?.some(x => x.id === u.id))?.id || null, call: [...this.calls || []].find(([, s]) => s.has(u.id))?.[0] || null };
  } };
  ADM.arch = { p: 'stats', f() { return { weeks: this.q('SELECT wk,COUNT(*) n,SUM(LENGTH(z)) b,MIN(t) a,MAX(t) z FROM arch GROUP BY wk ORDER BY wk DESC'), last: this.q('SELECT id,t,n,who FROM arch ORDER BY t DESC LIMIT 40') }; } };
  const b64 = b => { const a = new Uint8Array(b); let s = ''; for (let i = 0; i < a.length; i += 8192) s += String.fromCharCode(...a.subarray(i, i + 8192)); return btoa(s); };
  ADM.archget = { p: 'stats', f(d) { const r = this.one('SELECT * FROM arch WHERE id=?', String(d.id)); if (!r) E('yoʻq'); return { t: r.t, z: b64(r.z) }; } };
  ADM.archwk = { p: 'stats', f(d, s) { const o = int(d.off, 0, 1e7, 0), L = this.q('SELECT id,t,z FROM arch WHERE wk=? ORDER BY t LIMIT 60 OFFSET ?', str(d.wk, 10), o); if (!o) this.log(s.login, 'arxiv yuklab oldi', d.wk); return { list: L.map(x => ({ id: x.id, t: x.t, z: b64(x.z) })) }; } };
  ADM.sups = { p: 'users', f(d) { return { list: this.q("SELECT s.uid,u.nick,u.av,MAX(s.id) id,MAX(s.t) t,SUM(CASE WHEN s.adm='' AND s.seen=0 THEN 1 ELSE 0 END) un,(SELECT k FROM sup WHERE uid=s.uid AND adm='' ORDER BY id DESC LIMIT 1) k,(SELECT x FROM sup WHERE uid=s.uid ORDER BY id DESC LIMIT 1) x FROM sup s LEFT JOIN users u ON u.id=s.uid GROUP BY s.uid ORDER BY un>0 DESC, id DESC LIMIT 200").map(x => x.nick ? x : { ...x, nick: this.tgName(x.uid) }) }; } };
  P.tgName = function (id) { id = String(id); const g = id.startsWith('tg') && this.one('SELECT name FROM tg WHERE tid=?', id.slice(2)); return g ? g.name + ' (Telegram)' : undefined; };
  ADM.supget = { p: 'users', f(d) { this.q("UPDATE sup SET seen=1 WHERE uid=? AND adm=''", String(d.id)); return { nick: this.user(String(d.id))?.nick || this.tgName(d.id), list: this.q('SELECT * FROM sup WHERE uid=? ORDER BY id DESC LIMIT 200', String(d.id)).reverse().map(x => ({ ...x, m: x.m && JSON.parse(x.m) })) }; } };
  ADM.supsay = { p: 'users', f(d, s) { const u = this.user(String(d.id)), x = str(d.x, 2000); if (!u && x && this.tgName(d.id)) { const id = String(d.id); this.q('INSERT INTO sup(uid,adm,k,x,t) VALUES(?,?,?,?,?)', id, s.login, 'javob', x, Date.now()); this.log(s.login, 'javob', { id }); this.ctx.waitUntil((async () => { const g = this.one('SELECT * FROM tg WHERE tid=?', id.slice(2)), h = await this.bot(g?.bid); if (h) await h.tgApi('sendMessage', { chat_id: +g.tid, text: '👤 Admin: ' + x }); })()); return {}; } if (!u) E('yoʻq'); let m = null; if (d.med) { const f = this.one('SELECT id,type,name,size FROM media WHERE id=? AND part=0', String(d.med)); if (f) m = JSON.stringify(f); } if (!x && !m) E('boʻsh'); this.q('INSERT INTO sup(uid,adm,k,x,m,t) VALUES(?,?,?,?,?,?)', u.id, s.login, 'javob', x, m, Date.now()); this.log(s.login, 'javob', { id: u.id }); this.send(u.id, { e: 'sup', x }); this.push(u.id, 'reply', '', 'sup', x.slice(0, 140)); } };
  ADM.champs = { p: 'tours', f() { return { list: champs(Date.now()).map(c => this.cPub(c, '')), done: this.q("SELECT id,win,t FROM champ WHERE st='done' ORDER BY t DESC LIMIT 20").map(x => ({ ...x, win: JSON.parse(x.win) })) }; } };
  const hm = ADM.home.f; ADM.home.f = function (d, s) { const o = hm.call(this, d, s), n = (q, ...a) => this.one(q, ...a).n; return { ...o, sup: n("SELECT COUNT(DISTINCT uid) n FROM sup WHERE adm='' AND seen=0"), calls: [...this.calls || []].reduce((a, [, x]) => a + x.size, 0), arch: n('SELECT COUNT(*) n FROM arch'), hlp: n('SELECT COUNT(*) n FROM users WHERE hlp>?', Date.now()), vip: n('SELECT COUNT(*) n FROM users WHERE vip>?', Date.now()) }; };
}
