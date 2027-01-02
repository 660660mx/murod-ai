/* 2.0: oʻyin tahlili va hisoboti, aniqlik reytingi, Yengilmas, oʻzgargan qoidalar, uzoq oʻyinlar, jonli kuzatuv, boʻsh raqiblar */
import '../../www/js/engine.js';
import '../../www/js/bot.js';
import '../../www/js/catalog.js';
import '../../www/js/book.js';
import '../../www/js/tahlil.js';
import { str, int } from './util.js';
const DAY = 864e5, E = e => { throw { err: e }; }, C = globalThis.CAT, AN = globalThis.TAHLIL, R = j => globalThis.E108.rules(j), LN = ['uz', 'ru', 'en', 'ko', 'de'], ACN = 10, LIVE = 100, MINE = 10;
const TX = { turn: ['Navbat sizda: {n}', 'Ваш ход: {n}', 'Your turn: {n}', '내 차례: {n}', 'Du bist am Zug: {n}'] };
export function v20Schema(sql) {
  sql.exec(`CREATE TABLE IF NOT EXISTS ana(id TEXT PRIMARY KEY, j TEXT, x TEXT, tl TEXT, pub INT, t INT); CREATE INDEX IF NOT EXISTS an1 ON ana(pub, t); CREATE TABLE IF NOT EXISTS anu(uid TEXT, id TEXT, t INT, PRIMARY KEY(uid, id)); CREATE TABLE IF NOT EXISTS lng(id TEXT, uid TEXT, j TEXT, t INT, tn TEXT DEFAULT '', PRIMARY KEY(id, uid)); CREATE TABLE IF NOT EXISTS yeng(id INTEGER PRIMARY KEY AUTOINCREMENT, uid TEXT, t INT, an TEXT);`);
  for (const x of ["s2 TEXT DEFAULT ''", 'acs REAL DEFAULT 0', 'acn INT DEFAULT 0', 'yt INT DEFAULT 0', 'yn INT DEFAULT 0', 'hx INT DEFAULT 0', "gem TEXT DEFAULT ''", "ac2 TEXT DEFAULT '{}'"]) try { sql.exec('ALTER TABLE users ADD COLUMN ' + x); } catch { }
}
export function v20Install(Hub, API, ADM) {
  const P = Hub.prototype, pj = (s, d) => { try { return JSON.parse(s) || d; } catch { return d; } }, me = (h, id) => ({ me: h.pub(h.user(id), true) }), tell = (h, id) => h.send(id, { e: 'me', ...me(h, id) });
  const pub = P.pub; P.pub = function (u, full) { const r = pub.call(this, u, full); if (u.yt > Date.now()) r.yt = 1; r.acc = u.acn >= 3 ? Math.round(u.acs * 10) / 10 : null; if (full) { r.hx = u.hx || 0; r.yn = u.yn || 0; r.gem = u.gem || ''; } return r; };
  API.gun = function (u) { this.q("UPDATE users SET gid=NULL,gem='' WHERE id=?", u.id); return me(this, u.id); };
  const c20 = P.c20 = function () { return { hx: 100, hxd: 30, hxe: 1, ...(this.conf().v20 || {}) }; };
  const cc = P.cconf; P.cconf = function (uid) { const c = cc.call(this, uid); c.v20 = this.c20(); c.gdv = 1; return c; };

  /* ---- stol ochishdagi yangi imkoniyatlar ---- */
  P.mk20 = function (u, d, c) {
    const rl = R(d.rl); if (rl && !c.quick) c.rl = rl; if (C.lvOk(d.lv)) { c.lv = d.lv; c.stake = 0; c.cur = 'b'; c.open = 0; if (d.lv === 200) { c.n = 2; c.team = 0; c.mode = 'single'; delete c.rl; c.packs = 1; c.deal = 5; } else c.n = c.team ? c.n : Math.min(c.n, 6); }
    if (c.stake && d.eye) c.eye = 1; if ([1, 7, 30].includes(d.long) && !c.quick && c.lv == null) { if (!c.team && c.n !== 2) { c.n = 2; } if (this.one('SELECT COUNT(DISTINCT id) n FROM lng WHERE uid=?', u.id).n >= 10) E('chegara'); c.long = d.long; }
  };
  const room = P.room; P.room = async function (id, o) {
    if (o?.long) { const j = JSON.stringify({ id, nm: o.name, long: o.long, team: o.team, ts: o.ts, mode: o.mode, st: o.st, who: o.who?.map(x => x.nick) }); for (const w of o.who || []) this.q('INSERT INTO lng(id,uid,j,t) VALUES(?,?,?,?) ON CONFLICT(id,uid) DO UPDATE SET j=excluded.j', id, w.id, j, Date.now()); } else if (!o) this.q('DELETE FROM lng WHERE id=?', id);
    return room.call(this, id, o);
  };
  /* uzoq oʻyinda navbat almashdi */
  P.turnNote = function (uid, id, name, on) { this.q('UPDATE lng SET tn=? WHERE id=?', uid, id); const u = this.user(uid); if (!u || on) return; if (this.online(uid)) return void this.send(uid, { e: 'lturn', id, name }); this.push(uid, '', TX.turn[Math.max(0, LN.indexOf(u.lang))].replace('{n}', name || '108'), 'j:' + id); };
  API.longs = function (u) { return { list: this.q('SELECT * FROM lng WHERE uid=? ORDER BY t DESC LIMIT 20', u.id).filter(x => this.rooms.has(x.id) || (this.q('DELETE FROM lng WHERE id=?', x.id), false)).map(x => ({ ...pj(x.j, {}), my: x.tn === u.id, t: x.t })) }; };

  /* ---- hisobot keldi (Table yuboradi) ---- */
  P.ana = function (a) {
    const T = Date.now(), { x, tl, ...j } = a, H = a.s.map((q, i) => ({ q, i })).filter(o => o.q.id && this.user(o.q.id)); if (!H.length) return; j.t = T; this.q('INSERT OR REPLACE INTO ana(id,j,x,tl,pub,t) VALUES(?,?,?,?,?,?)', a.id, JSON.stringify(j), x, tl || '', a.pub ? 1 : 0, T);
    const W = a.r.P.find(p => p.u === a.w), kn = a.tm ? a.tm + 'x' + a.tm : a.n === 2 ? '1x1' : a.n + 'k';
    for (const { q, i } of H) {
      const u = this.user(q.id), p = a.r.P[i], w = p.u === a.w && !q.quit ? 1 : 0, s = pj(u.s2, null), clean = !a.hx[i]; this.q('INSERT OR REPLACE INTO anu VALUES(?,?,?)', u.id, a.id, T); this.q('DELETE FROM anu WHERE uid=? AND id NOT IN (SELECT id FROM anu WHERE uid=? ORDER BY t DESC LIMIT ?)', u.id, u.id, MINE);
      const st = AN.add(s, clean ? p : { ...p, A: null, mm: null }, { w, k: a.rl ? 'rl' : a.k === 'tour' || a.k === 'champ' || a.k === 'long' ? a.k : kn, q: a.r.q?.[i] }); st.c ||= {}; const c = st.c, add = (k, n = 1) => { if (n) c[k] = (c[k] || 0) + n; }; (a.ct[i] || []).slice(0, 9).forEach((n, k) => add('k' + k, n)); add('tk', p.tk); add('st', p.st); if (w) { add('w_' + a.k); if (a.tm) add('wt'); if (a.n > 3 && !a.tm) add('w4'); if (!p.fl) add('nf'); if (a.r.why?.[0]?.[0] === 'luck') add('lk'); if (p.A >= 90) add('a90'); if (a.lv != null) c['lv' + a.lv] = (c['lv' + a.lv] || 0) + 1; } for (const k of ['acc', 'clean', 'fast', 'mem', 'stop']) if (a.r.T[k] === i) add('t_' + k); if (a.rl) add('rl'); if (a.long) add('long');
      const ok = clean && p.A != null && p.n >= 3, n = Math.min(99, u.acn || 0); this.q('UPDATE users SET s2=?,acs=?,acn=acn+? WHERE id=?', JSON.stringify(st), ok ? ((u.acs || 0) * n + p.A) / (n + 1) : u.acs || 0, ok ? 1 : 0, u.id);
      if (w && a.lv === 200 && clean) { this.q('UPDATE users SET yt=?,yn=yn+1 WHERE id=?', T + DAY, u.id); this.q('INSERT INTO yeng(uid,t,an) VALUES(?,?,?)', u.id, T, a.id); for (const f of [u.id, ...this.friends(u.id)]) this.send(f, { e: 'yeng', id: u.id, nick: u.nick }); this.onYeng?.(u, a.id); }
      tell(this, u.id);
    }
    this.q('DELETE FROM ana WHERE id NOT IN (SELECT id FROM ana WHERE pub=1 ORDER BY t DESC LIMIT ?) AND id NOT IN (SELECT id FROM anu) AND id NOT IN (SELECT an FROM yeng ORDER BY id DESC LIMIT 100)', LIVE);
  };
  const sm = r => { const j = JSON.parse(r.j); return { id: r.id, t: r.t, k: j.k, n: j.n, tm: j.tm, w: j.w, nm: j.nm, rl: j.rl, lv: j.lv, s: j.s.slice(0, 8), P: j.r.P.slice(0, 8).map(p => ({ A: p.A, u: p.u, e: p.e, mm: p.mm, lk: p.lk, sp: p.sp })), q: j.r.q?.slice(0, 8), sc: j.r.score.slice(0, 8) }; };
  API.an10 = function (u) { return { list: this.q('SELECT a.id,a.j,a.t FROM anu m JOIN ana a ON a.id=m.id WHERE m.uid=? ORDER BY m.t DESC LIMIT ?', u.id, MINE).map(sm) }; };
  API.ang = function (u, d) { const r = this.one('SELECT * FROM ana WHERE id=?', str(d.id, 40)); if (!r || !r.pub && !this.one('SELECT 1 x FROM anu WHERE uid=? AND id=?', u.id, r.id) && !this.one('SELECT 1 x FROM yeng WHERE an=?', r.id)) E('yoʻq'); return { an: { ...JSON.parse(r.j), x: r.x, tl: r.tl } }; };
  API.live = function () {
    const L = [...this.rooms.values()].filter(r => r.st === 'play' && r.who?.length > 1 && !r.mis && (r.open || r.quick || r.tour)).sort((a, b) => (b.wn || 0) - (a.wn || 0) || b.t - a.t).slice(0, 60).map(r => ({ id: r.id, n: r.n, max: r.max, team: r.team, ts: r.ts, tour: r.tour, name: r.tour ? r.name : '', stake: r.stake, cur: r.cur, rl: r.rl, long: r.long, wn: r.wn || 0, mode: r.mode, who: r.who.slice(0, 6).map(w => { const z = this.user(w.id); return { id: w.id, nick: w.nick, av: z?.av, iq: Math.round(z?.iq ?? 100), acc: z?.acn >= 3 ? Math.round(z.acs) : null }; }) }));
    return { list: L, old: this.q('SELECT id,j,t FROM ana WHERE pub=1 ORDER BY t DESC LIMIT ?', LIVE).map(sm) };
  };
  API.liven = function () { let n = 0; for (const r of this.rooms.values()) if (r.st === 'play' && r.who?.length > 1 && !r.mis && (r.open || r.quick || r.tour)) n++; return { n, free: this.freeL(null).length, tours: this.one("SELECT COUNT(*) n FROM tours WHERE st='lobby'").n }; };
  API.st20 = function (u, d) { const o = d.id ? this.user(String(d.id)) : u; if (!o) E('yoʻq'); return { st: pj(o.s2, null), acs: o.acs, acn: o.acn, yn: o.yn, i: o.acn >= ACN ? this.one('SELECT COUNT(*) n FROM users WHERE acn>=? AND acs>?', ACN, o.acs).n + 1 : 0, all: this.one('SELECT COUNT(*) n FROM users WHERE acn>=?', ACN).n }; };

  /* ---- boʻsh turgan onlayn oʻyinchilar ---- */
  P.freeL = function (u) { const busy = new Set(); for (const r of this.rooms.values()) if (r.st !== 'done') for (const w of r.who || []) if (!r.long && !w.as) busy.add(w.id); const S = new Set(); for (const w of this.ctx.getWebSockets()) { const a = w.deserializeAttachment(); if (a?.uid && w.readyState === 1 && !busy.has(a.uid) && a.uid !== u?.id) S.add(a.uid); } return [...S]; };
  API.free = function (u) { const f = new Set(this.friends(u.id)), L = this.freeL(u).slice(0, 400).map(id => this.user(id)).filter(o => o && o.ban < Date.now() && !o.geo && !this.blk(u.id, o.id) && !this.ucfg(o).noinv).map(o => ({ ...this.pub(o), iq: Math.round(o.iq ?? 100), f: f.has(o.id) ? 1 : 0 })); L.sort((a, b) => b.f - a.f || Math.abs(a.iq - (u.iq ?? 100)) - Math.abs(b.iq - (u.iq ?? 100))); return { list: L.slice(0, 50) }; };
  /* ---- pul tikilgan oʻyinda ham ishlaydigan maslahat ---- */
  API.hlx = function (u) { const c = this.c20(), T = Date.now(); if (!c.hxe) E('stop'); if (u.star < c.hx) E('money'); this.money(u.id, 0, -c.hx, 'maslahat: hamma oʻyinda'); const t = Math.max(T, u.hx || 0) + c.hxd * DAY; this.q('UPDATE users SET hx=?,hlp=MAX(hlp,?) WHERE id=?', t, t, u.id); const z = this.user(u.id); this.rule(u.id, { hl: z.hlp, pk: Math.max(this.peek(z), z.hx), hx: z.hx }); return me(this, u.id); };
  const peek = P.peek; P.peek = u => Math.max(peek(u), Math.min(u.hx || 0, u.hlp || 0));

  /* ---- faxriy taxta: aniqlik va Yengilmasni yengganlar ---- */
  const top = API.top; API.top = function (u, d) {
    const T = Date.now(), yg = () => this.q('SELECT * FROM users WHERE yt>? AND ban<? ORDER BY yt DESC LIMIT 10', T, T).map(x => ({ ...this.pub(x), t: x.yt }));
    if (d.by === 'acc') { const L = this.q('SELECT * FROM users WHERE acn>=? AND ban<? ORDER BY acs DESC,acn DESC LIMIT 100', ACN, T); return { list: L.map((x, i) => ({ ...this.pub(x), v: Math.round(x.acs * 10) / 10, i: i + 1 })), my: { v: Math.round((u.acs || 0) * 10) / 10, i: u.acn >= ACN ? this.one('SELECT COUNT(*) n FROM users WHERE acn>=? AND acs>?', ACN, u.acs).n + 1 : 0 }, mn: ACN, yg: yg() }; }
    if (d.by === 'yeng') { const L = this.q('SELECT * FROM users WHERE yn>0 AND ban<? ORDER BY yn DESC,yt DESC LIMIT 100', T); return { list: L.map((x, i) => ({ ...this.pub(x), v: x.yn, i: i + 1 })), my: { v: u.yn || 0, i: u.yn ? this.one('SELECT COUNT(*) n FROM users WHERE yn>?', u.yn).n + 1 : 0 }, yg: yg() }; }
    return { ...top.call(this, u, d), yg: yg() };
  };
  const wipe = P.wipe; P.wipe = async function (id) { for (const t of ['anu', 'lng', 'yeng']) this.q(`DELETE FROM ${t} WHERE uid=?`, id); return wipe.call(this, id); };
  ADM.v20 = { p: 'own', f(d, s) { const c = this.conf(), o = this.c20(); if ('hx' in d) o.hx = int(d.hx, 1, 1e5, 100); if ('hxd' in d) o.hxd = int(d.hxd, 1, 365, 30); if ('hxe' in d) o.hxe = d.hxe ? 1 : 0; if (Object.keys(d).some(k => k !== 'm')) { c.v20 = { ...(c.v20 || {}), hx: o.hx, hxd: o.hxd, hxe: o.hxe }; this.setkv('conf', c); this.log(s.login, '2.0 sozlamasi', o); } return { c: o }; } };
}
