/* 2.2: oʻyinchilar chempionati, avatar botlar, 1 bosishda oʻyin */
import '../../www/js/odam.js';
import '../../www/js/engine.js';
import '../../www/js/bot.js';
import '../../www/js/catalog.js';
import '../../www/js/uslub.js';
import { str, int, rid, code } from './util.js';
import { cnow } from './v14.js';
const US = globalThis.USLUB, C = globalThis.CAT, B = globalThis.BOT108, OD = globalThis.ODAM, { minPacks } = globalThis.E108, DAY = 864e5, E = e => { throw { err: e }; }, day = (t = Date.now()) => new Date(t + 18e6).toISOString().slice(0, 10), pj = (s, d) => { try { return JSON.parse(s) ?? d; } catch { return d; } };
const tell = (h, id) => { const u = h.user(id); if (u) h.send(id, { e: 'me', me: h.pub(u, true) }); }, me = (h, id) => ({ me: h.pub(h.user(id), true) }), nb = n => String(Math.round(n || 0)).replace(/\B(?=(\d{3})+$)/g, ' ');
export function v24Schema(sql) {
  sql.exec(`CREATE TABLE IF NOT EXISTS uch(id TEXT PRIMARY KEY, own TEXT, nm TEXT, cur TEXT, stake INT, fee INT DEFAULT 0, mx INT DEFAULT 100, ra INT, a INT, b INT, st TEXT DEFAULT 'on'); CREATE INDEX IF NOT EXISTS uch1 ON uch(st, b);
  CREATE TABLE IF NOT EXISTS avs(id TEXT PRIMARY KEY, own TEXT, nm TEXT, pid INT, me INT DEFAULT 0, fel INT DEFAULT 0, onn INT DEFAULT 1, off INT DEFAULT 0, pb INT DEFAULT 0, ps INT DEFAULT 0, mb INT DEFAULT 0, ms INT DEFAULT 0, games INT DEFAULT 0, wins INT DEFAULT 0, bit INT DEFAULT 0, star INT DEFAULT 0, vip INT DEFAULT 0, fr TEXT DEFAULT '', inv TEXT DEFAULT '[]', vx TEXT DEFAULT '{}', t INT); CREATE INDEX IF NOT EXISTS avs1 ON avs(own); CREATE INDEX IF NOT EXISTS avs2 ON avs(onn, wins);
  CREATE TABLE IF NOT EXISTS avd(av TEXT, day TEXT, g INT DEFAULT 0, w INT DEFAULT 0, bit INT DEFAULT 0, star INT DEFAULT 0, seen INT DEFAULT 0, PRIMARY KEY(av, day));
  CREATE TABLE IF NOT EXISTS avm(av TEXT, uid TEXT, g INT DEFAULT 0, w INT DEFAULT 0, t INT, PRIMARY KEY(av, uid));`);
  try { sql.exec("ALTER TABLE users ADD COLUMN sty TEXT DEFAULT ''"); } catch { }
}
/* ---- avatar egasidan oʻrgangan uslubda yuradi: kuchi IQ dan, hujum yoki sabr – egasining tanlovlaridan ---- */
const atk = (g, c) => g.fx(c)[0] > 0;
export function avStep(g, i, x) {
  if (x.u?.w || x.sty?.w) return US.step(g, i, x.lv, x.u || x.sty);
  const m = B.level(g, i, x.lv), s = x.sty; let z = m;
  if (s?.n >= 10 && m.a === 'play' && !g.pend) {
    const L = g.legalCards(i), A = L.filter(c => atk(g, c)), Q = L.filter(c => !atk(g, c)); if (A.length && Q.length) { const w = Math.random() < s.a; if (w !== atk(g, m.c) && Math.random() < .5) { const P = w ? A : Q, ok = m.all ? P.filter(c => m.all.some(k => k.a === 'play' && k.c === c && k.v >= m.v - .05)) : P.filter(c => !g.w(c)); if (ok.length) { const c = ok[Math.floor(Math.random() * ok.length)]; z = { a: 'play', c, s: g.w(c) ? m.all?.find(k => k.c === c)?.s ?? 0 : undefined }; } } }
  }
  return B.stepL(g, i, x.lv, z);
}
/* odam yurishidan uslub: hujum ham, tinch karta ham bor payt nimani tanladi, qancha oʻyladi */
export function learn(g, i, x, a, c, dt) { if (a !== 'play' && a !== 'draw') return; x.u = US.learn(x.u, g, i, a, c); x.ul = 1; const L = g.legalCards(i); if (a === 'play' && !L.includes(c)) return; const y = x.sg ||= [0, 0, 0, 0]; if (dt > 0) { y[2] += Math.min(3e4, dt); y[3]++; } if (a === 'play' && L.some(q => atk(g, q)) && L.some(q => !atk(g, q))) { y[0]++; if (atk(g, c)) y[1]++; } }

export function v24Install(Hub, API, ADM) {
  const P = Hub.prototype;
  P.c24 = function () { return { bot2: 5e6, star2: 500, bot3: 2e6, star3: 300, avv: 150, mxa: 10, chs: 1, chb: 50000, ...(this.conf().v24 || {}) }; };
  const cc = P.cconf; P.cconf = function (uid) { const c = cc.call(this, uid); delete c.v24; const q = this.c24(); c.ch24 = { s: q.chs, b: q.chb }; return c; };

  /* ================= 1 bosish: xona ochiladi va oʻyinchi kirishi bilan oʻyin boshlanadi ================= */
  const mk20 = P.mk20; P.mk20 = function (u, d, c) { mk20.call(this, u, d, c); if (d.now && !c.quick && !c.long) { c.now = int(d.pct, 1, 100, 60); c.open = 0; } };

  /* ================= Oʻyinchilar chempionati ================= */
  const UC = (h, r) => r && ({ id: r.id, k: 'x', nm: r.nm, own: r.own, cur: r.cur, stake: r.stake, fee: r.fee, ra: r.ra, rb: r.a - 1, a: r.a, b: r.b, mx: r.mx }), prize = r => Math.max(1, Math.floor(r.stake / 2)), pay = (h, uid, cur, n, why, by) => { if (n) { cur === 's' ? h.money(uid, 0, n, why, by) : h.money(uid, n, 0, why, by); } };
  const cG = P.cGet; P.cGet = function (id) { return String(id)[0] === 'x' ? UC(this, this.one("SELECT * FROM uch WHERE id=? AND st='on'", id)) : cG.call(this, id); };
  const cP = P.cPub; P.cPub = function (c, uid) { const r = cP.call(this, c, uid); if (c.k !== 'x') return r; const o = this.user(c.own); r.cap = c.mx; r.star = null; r.win = prize(c); r.pot = c.fee * r.n; r.ow = o && { id: o.id, nick: o.nick, av: o.av, vip: o.vip > Date.now() }; return r; };
  const cL = API.champs; API.champs = function (u) { const r = cL.call(this, u); for (const x of this.q("SELECT * FROM uch WHERE st='on' ORDER BY a LIMIT 60")) if (!this.blk(u.id, x.own)) r.list.push(this.cPub(UC(this, x), u.id)); r.c = { s: this.c24().chs, b: this.c24().chb }; return r; };
  API.cmk = function (u, d) {
    this.limit('cmk' + u.id, 6, DAY); if (this.conf().stop) E('stop'); const q = this.c24(), cur = d.cur === 's' ? 's' : 'b', stake = int(d.stake, 0, 1e9, 0), vip = u.vip > Date.now(), fee = int(d.fee, 0, 1e9, 0), nm = str(d.name, 30) || u.nick, st = [10, 30, 60, 180, 720, 1440].includes(+d.st) ? +d.st : 60, du = [1, 3, 12, 24].includes(+d.du) ? +d.du : 3, T = cnow();
    if (stake < (cur === 's' ? q.chs : q.chb)) E('chmin'); if (fee && !vip) E('chvip'); if ((cur === 's' ? u.star : u.bit) < stake) E('money'); if (this.one("SELECT COUNT(*) n FROM uch WHERE own=? AND st='on'", u.id).n >= 3) E('chegara');
    const id = 'x' + code(8), a = T + st * 6e4, b = a + du * 36e5; pay(this, u.id, cur, -stake, 'chempionat ochildi', id); this.q('INSERT INTO uch(id,own,nm,cur,stake,fee,mx,ra,a,b) VALUES(?,?,?,?,?,?,?,?,?,?)', id, u.id, nm, cur, stake, fee, int(d.max, 2, 1000, 100), T, a, b); this.q("INSERT INTO champ VALUES(?,'reg','[]',?)", id, b); this.wake(a + 500); return { id, c: this.cPub(this.cGet(id), u.id), ...me(this, u.id) };
  };
  const cJ = API.cjoin; API.cjoin = function (u, d) {
    const c = this.cGet(String(d.id)); if (c?.k !== 'x') return cJ.call(this, u, d); if (cnow() >= c.a) E('erta'); if (this.one('SELECT 1 x FROM chp WHERE cid=? AND uid=?', c.id, u.id)) return { c: this.cPub(c, u.id) }; if (this.one('SELECT COUNT(*) n FROM chp WHERE cid=?', c.id).n >= c.mx) E('full'); if ((c.cur === 's' ? u.star : u.bit) < c.fee) E('money');
    pay(this, u.id, c.cur, -c.fee, 'chempionatga tikish', c.id); this.q('INSERT INTO chp(cid,uid,t) VALUES(?,?,?)', c.id, u.id, cnow()); return { c: this.cPub(c, u.id), ...me(this, u.id) };
  };
  const cX = API.cleave; API.cleave = function (u, d) { const c = this.cGet(String(d.id)), had = c?.k === 'x' && cnow() < c.a && this.one('SELECT 1 x FROM chp WHERE cid=? AND uid=?', c.id, u.id), r = cX.call(this, u, d); if (had) { pay(this, u.id, c.cur, c.fee, 'chempionatdan chiqdi', c.id); return { ...r, ...me(this, u.id) }; } return r; };
  /* tugadi: gʻolib tashkilotchi tikkanining yarmini, qatnashchilar tikkani esa toʻliq gʻoliblarga. Kamida ikki odam va bitta gʻalaba boʻlmasa, hammasi qaytadi */
  P.cUser = function (id) {
    const r = this.one("SELECT * FROM uch WHERE id=? AND st='on'", id); if (!r) return []; const L = this.q('SELECT p.uid id,p.w,p.g,u.nick FROM chp p JOIN users u ON u.id=p.uid WHERE p.cid=? ORDER BY p.w DESC,p.g DESC,p.t', id), W = L.filter(x => x.w > 0); this.q("UPDATE uch SET st='done' WHERE id=?", id); this.q('DELETE FROM cwait WHERE cid=?', id);
    if (L.length < 2 || !W.length) { pay(this, r.own, r.cur, r.stake, 'chempionat boʻlmadi, qaytdi', id); this.send(r.own, { e: 'cback', nm: r.nm }); tell(this, r.own); for (const x of L) { pay(this, x.id, r.cur, r.fee, 'chempionat boʻlmadi, qaytdi', id); if (r.fee) { this.send(x.id, { e: 'cback', nm: r.nm }); tell(this, x.id); } } return []; }
    const pot = r.fee * L.length, S = pot && W.length > 2 && L.length > 4 && r.cur === 'b' ? [60, 30, 10] : [100]; let left = pot; const Z = W.slice(0, S.length).map((x, i) => { const p = i ? Math.floor(pot * S[i] / 100) : 0; left -= p; return { ...x, i: i + 1, p }; }); Z[0].p = left + prize(r);
    for (const x of Z) { pay(this, x.id, r.cur, x.p, `chempionat ${x.i}-oʻrin`, id); this.send(x.id, { e: 'cprize', i: x.i, s: x.p, cur: r.cur, id }); tell(this, x.id); } return Z.map(x => ({ id: x.id, w: x.w, g: x.g, nick: x.nick, i: x.i, s: x.p, cur: r.cur }));
  };
  const cT = P.cTick; P.cTick = function () {
    const t = cnow(); for (const r of this.q("SELECT c.id,c.t FROM champ c WHERE c.st<>'done' AND c.id LIKE 'x%' AND c.t<=?", t)) { if (r.t + 6e5 > t && this.one("SELECT 1 x FROM chp WHERE cid=? AND tb<>'' AND t>?", r.id, t - 6e5)) continue; const W = this.cUser(r.id); this.q("UPDATE champ SET st='done',win=? WHERE id=?", JSON.stringify(W), r.id); }
    for (const r of this.q("SELECT * FROM uch WHERE st='on' AND a<=? AND a>?", t, t - 3e5)) if (this.one('SELECT COUNT(*) n FROM chp WHERE cid=?', r.id).n < 2) { this.q("UPDATE champ SET st='done',win='[]' WHERE id=?", r.id); this.cUser(r.id); }
    return cT.call(this);
  };

  /* ================= Avatarlar ================= */
  const row = (h, id) => h.one('SELECT * FROM avs WHERE id=?', String(id || '')), mine = (h, u, id) => { const r = row(h, id); if (!r || r.own !== u.id) E('yoʻq'); return r; };
  /* kuchi, xotirasi, strategiyasi – egasining hozirgi koʻrsatkichlaridan */
  P.avLv = function (o) { const sA = this.one('SELECT COALESCE(SUM(games),0) g,COALESCE(SUM(wins),0) w FROM avs WHERE own=?', o.id), a = this.abil(o), z = k => a.ok && a[k] != null ? (a[k] - 70) / 6 : 0; return Math.round(Math.max(45, Math.min(180, US.moz((o.iq ?? 100) + z('mem') + z('strat') + z('move'), { g: o.games, w: o.wins }, sA)))); };
  P.avPub = function (r, uid) {
    const o = this.user(r.own), q = this.c24(); if (!o) return null; const p = OD.get(r.pid) || OD.get(50), m = uid && uid !== r.own ? this.one('SELECT g,w FROM avm WHERE av=? AND uid=?', r.id, uid) : null, vip = r.vip > Date.now(); return { id: r.id, name: r.nm + ' 🤖', nm: r.nm, av: r.me ? o.av : 'o' + r.pid, pid: r.pid, g: p.g, fel: r.fel, own: { id: o.id, nick: o.nick, av: o.av }, games: r.games, wins: r.wins, wp: r.games ? Math.round(r.wins / r.games * 100) : 0, iq: this.avLv(o), vip: vip ? 1 : 0, frame: r.fr || undefined, on: r.onn && !r.off ? 1 : 0, mb: Math.min(r.mb, r.pb), ms: Math.min(r.ms, r.ps), vx: pj(r.vx, {}), me: m ? { g: m.g, w: m.w } : null };
  };
  const full = (h, r) => ({ ...h.avPub(r), pb: r.pb, ps: r.ps, lb: r.mb, ls: r.ms, bit: r.bit, star: r.star, me0: r.me, onn: r.onn, off: r.off, vt: r.vip, inv: pj(r.inv, []), days: h.q('SELECT day,g,w,bit,star FROM avd WHERE av=? ORDER BY day DESC LIMIT 7', r.id) });
  const price = (h, n) => { const q = h.c24(); return n === 0 ? { b: 0, s: 0 } : n === 1 ? { b: q.bot2, s: q.star2 } : { b: q.bot3, s: q.star3 }; };
  API.avs = function (u) { const L = this.q('SELECT * FROM avs WHERE own=? ORDER BY t', u.id), a = this.abil(u), s = pj(u.sty, null); return { list: L.map(r => full(this, r)), pr: price(this, L.length), vip: u.vip > Date.now() ? 1 : 0, mx: this.c24().mxa, avv: this.c24().avv, sty: { a, iq: Math.round(u.iq ?? 100), n: s?.n || 0, at: s?.n ? Math.round(s.a * 100) : null, ms: s?.ms || 0, od: US.odat(s), un: s?.un || 0, ph: Object.keys(s?.ph || {}).slice(0, 6) }, sum: this.one('SELECT COALESCE(SUM(games),0) g,COALESCE(SUM(wins),0) w,COALESCE(SUM(bit),0) b,COALESCE(SUM(star),0) s FROM avs WHERE own=?', u.id) }; };
  API.avl = function (u, d) { const q = str(d.q, 30), L = this.q(`SELECT a.* FROM avs a JOIN users o ON o.id=a.own WHERE a.onn=1 AND a.off=0 AND o.ban<? ${q ? 'AND (a.nm LIKE ? OR o.nick LIKE ?)' : ''} ORDER BY (a.vip>?) DESC,a.wins DESC,a.t DESC LIMIT 100`, ...(q ? [Date.now(), `%${q}%`, `%${q}%`, Date.now()] : [Date.now(), Date.now()])); return { list: L.filter(r => !this.blk(u.id, r.own)).map(r => this.avPub(r, u.id)).filter(Boolean) }; };
  const look = d => { const pid = int(d.pid, 0, OD.n - 1, 50); return { nm: str(d.name, 20).replace(/🤖/g, '').trim(), pid, me: d.me ? 1 : 0, fel: int(d.fel, 0, 11, 0) }; };
  API.avmk = function (u, d) {
    if (!(u.vip > Date.now())) E('chvip'); this.limit('avk' + u.id, 10, DAY); const n = this.one('SELECT COUNT(*) n FROM avs WHERE own=?', u.id).n, p = price(this, n), k = look(d); if (n >= this.c24().mxa) E('chegara'); if (k.nm.length < 2) E('nom');
    if (p.b || p.s) { const s = d.pay === 's'; if (s ? u.star < p.s : u.bit < p.b) E('money'); this.money(u.id, s ? 0 : -p.b, s ? -p.s : 0, 'avatar yaratish'); } const id = rid(10); this.q('INSERT INTO avs(id,own,nm,pid,me,fel,t) VALUES(?,?,?,?,?,?,?)', id, u.id, k.nm, k.pid, k.me, k.fel, Date.now()); return { id, ...me(this, u.id) };
  };
  API.avset = function (u, d) {
    const r = mine(this, u, d.id), k = { nm: r.nm, pid: r.pid, me: r.me, fel: r.fel, ...(d.name != null ? look({ pid: r.pid, me: r.me, fel: r.fel, ...d }) : {}) }; if (k.nm.length < 2) E('nom'); this.q('UPDATE avs SET nm=?,pid=?,me=?,fel=?,onn=?,mb=?,ms=? WHERE id=?', k.nm, k.pid, k.me, k.fel, 'on' in d ? d.on ? 1 : 0 : r.onn, int(d.mb, 0, 1e9, r.mb), int(d.ms, 0, 1e6, r.ms), r.id);
    if (d.vx) { const v = pj(r.vx, {}); for (const e of ['hi', 'win', 'lose', 'one']) if (e in d.vx) { const id = d.vx[e]; if (!id) { delete v[e]; continue; } const m = this.one('SELECT id,type FROM media WHERE id=? AND uid=? AND part=0', String(id), u.id); if (!m || !/^(audio|video)\//.test(m.type)) E('yoʻq'); this.q('UPDATE media SET keep=1 WHERE id=?', m.id); v[e] = m.id; } this.q('UPDATE avs SET vx=? WHERE id=?', JSON.stringify(v), r.id); } if ('vp' in d || 'em' in d) { const v = pj(row(this, r.id).vx, {}); if ('vp' in d) { const p = d.vp; if (Array.isArray(p) && p.length === 7 && p.every(Number.isFinite) && p[0] > 60 && p[0] < 420 && p.slice(1, 6).every(x => Math.abs(x) < 40) && p[6] > .7 && p[6] < 1.4) v.p = p.map(x => Math.round(x * 100) / 100); else delete v.p; } if ('em' in d) { const e = d.em; if (Array.isArray(e) && e.length === 4 && e.every(x => x >= 0 && x <= 1)) v.e = e.map(x => Math.round(x * 100) / 100); else delete v.e; } this.q('UPDATE avs SET vx=? WHERE id=?', JSON.stringify(v), r.id); } return { a: full(this, row(this, r.id)) };
  };
  /* hamyon: egasi ajratadi yoki qaytarib oladi. Tikilgan oʻyinda yutqazsa shundan ketadi */
  API.avput = function (u, d) { const r = mine(this, u, d.id), b = int(d.bit, -1e12, 1e12, 0), s = int(d.star, -1e9, 1e9, 0); if (!b && !s) E('boʻsh'); if (r.pb + b < 0 || r.ps + s < 0 || b > 0 && u.bit < b || s > 0 && u.star < s) E('money'); this.money(u.id, -b, -s, b + s > 0 ? 'avatar hamyoniga' : 'avatar hamyonidan', r.id); this.q('UPDATE avs SET pb=pb+?,ps=ps+? WHERE id=?', b, s, r.id); return { a: full(this, row(this, r.id)), ...me(this, u.id) }; };
  /* avatarga pullik narsa: VIP, hoshiya */
  API.avbuy = function (u, d) {
    const r = mine(this, u, d.id), inv = pj(r.inv, []); if (d.item === 'vip') { const s = this.c24().avv; if (u.star < s) E('money'); this.money(u.id, 0, -s, 'avatarga VIP', r.id); this.q('UPDATE avs SET vip=? WHERE id=?', Math.max(Date.now(), r.vip) + 30 * DAY, r.id); }
    else { const i0 = C.ITEMS.find(x => x.id === d.item && x.k === 'frame'); if (!i0) E('yoʻq'); if (!inv.includes(i0.id)) { const i = this.price(i0); if (u.bit < i.b || u.star < i.s) E('money'); this.money(u.id, -i.b, -i.s, 'avatarga ' + i.id, r.id); inv.push(i0.id); } this.q('UPDATE avs SET inv=?,fr=? WHERE id=?', JSON.stringify(inv), r.fr === i0.id ? '' : i0.id, r.id); } return { a: full(this, row(this, r.id)), ...me(this, u.id) };
  };
  API.avdel = function (u, d) { const r = mine(this, u, d.id); if ([...this.rooms.values()].some(x => x.avt === r.id && x.st === 'play')) E('band'); if (r.pb || r.ps) this.money(u.id, r.pb, r.ps, 'avatar oʻchirildi, hamyoni qaytdi', r.id); for (const t of ['avd', 'avm']) this.q(`DELETE FROM ${t} WHERE av=?`, r.id); this.q('DELETE FROM avs WHERE id=?', r.id); return me(this, u.id); };
  /* stoldagi oʻrin: avatar (bot) egasining kuchi, uslubi, feʼli va gaplari bilan */
  P.avSeat = function (r, uid) { const a = this.avPub(r, uid), o = a && this.user(r.own); if (!a) return null; const s = pj(o.sty, null) || {}; return { name: a.name, av: a.av, bot: true, avt: r.id, pid: r.pid, g: a.g, fel: r.fel, frame: a.frame, lv: a.iq, iq: a.iq, pct: a.wp || 50, rank: C.rankOf(o.ball, 0, 0, 0), rich: r.pb, vip: r.vip, vx: a.vx, sty: { w: s.w, n: s.un || 0, a: s.a, ms: s.ms, ph: s.ph }, ag: [a.games, a.wins], mem: a.me, on: a.own.nick }; };
  P.avAdd = function (uid, id) { const r = row(this, id); if (!r || !r.onn && r.own !== uid || r.off || this.blk(uid, r.own)) return null; return this.avSeat(r, uid); };
  /* k: bitta raqib, «2x2» – yonimda, «vs2» – qarshimda, n – hamma oʻzi uchun (qolgan joylar boshqa avatarlar va botlar) */
  API.avplay = async function (u, d) {
    this.limit('avp' + u.id, 60, 36e5); const r = row(this, d.id); if (!r || !r.onn && r.own !== u.id || r.off) E('yoʻq'); if (this.blk(u.id, r.own)) E('blok'); if (this.conf().stop) E('stop'); const k = ['2x2', 'vs2'].includes(d.k) ? d.k : '', n = k ? 4 : int(d.n, 2, 6, 2), own = r.own === u.id, cur = d.cur === 's' ? 's' : 'b', stake = own || n > 2 ? 0 : int(d.stake, 0, 1e9, 0), a = this.avPub(r, u.id); if (!a) E('yoʻq'); if (stake && stake > (cur === 's' ? a.ms : a.mb)) E('avlim'); if (stake && (cur === 's' ? u.star : u.bit) < stake) E('money');
    const deal = int(d.deal, 5, 10, 5), id = code(12), seat = this.avSeat(r, u.id), F = [], used = new Set([r.id]); if (n > 2) { const L = this.q('SELECT a.* FROM avs a JOIN users o ON o.id=a.own WHERE a.onn=1 AND a.off=0 AND o.ban<? ORDER BY RANDOM() LIMIT 12', Date.now()).filter(x => !used.has(x.id) && !this.blk(u.id, x.own)).map(x => this.avSeat(x, u.id)).filter(Boolean); while (F.length < n - 2) F.push(L.pop() || C.bot(Math.floor(Math.random() * 100) + F.length, Math.max(20, Math.min(95, u.games > 4 ? u.wins / u.games * 100 : 50)), Math.random)); }
    const seats = k === '2x2' ? [F[0], seat, F[1]] : k === 'vs2' ? [seat, F[0], F[1]] : [seat, ...F];
    await this.env.TABLE.get(this.env.TABLE.idFromName(id)).open(id, { n, ts: k ? 2 : 1, team: k ? 1 : 0, deal, packs: minPacks(n, deal), mode: d.mode === '108' ? '108' : 'single', stake, cur: stake ? cur : 'b', open: 0, now: 50, name: a.name, avt: r.id }, u.id, seats); return { id };
  };
  P.avTake = function (tid, stake, cur, ids) { const f = cur === 's' ? 'ps' : 'pb'; for (const i of ids) if (!((row(this, i)?.[f] ?? 0) >= stake)) return false; for (const i of ids) this.q(`UPDATE avs SET ${f}=${f}-? WHERE id=?`, stake, i); return true; };
  P.avBack = function (stake, cur, ids) { const f = cur === 's' ? 'ps' : 'pb'; for (const i of ids) this.q(`UPDATE avs SET ${f}=${f}+? WHERE id=?`, stake, i); };
  /* natija: foyda darrov egasining hisobiga, tikilgani hamyonga qaytadi. Oʻyin egasining hisobiga ham, avatar boʻlimiga ham yoziladi */
  const fin = P.finish; P.finish = function (f) {
    const r = fin.call(this, f); if (f.rw) return r;
    for (const x of f.res) if (x.sg?.[0] + x.sg?.[3] > 0) { const u = this.user(x.uid); if (!u) continue; const s = pj(u.sty, null) || { n: 0, a: .5, ms: 0, k: 0 }, k = Math.min(200, s.n), [n, a, ms, m] = x.sg; if (n) { s.a = (s.a * k + a) / (k + n); s.n += n; } if (m) { const q = Math.min(300, s.k); s.ms = Math.round((s.ms * q + ms) / (q + m)); s.k += m; } if (x.u?.w?.length === US.N) { s.w = x.u.w; s.un = x.u.n; } if (x.ph) s.ph = x.ph; s.a = Math.round(s.a * 1000) / 1000; this.q('UPDATE users SET sty=? WHERE id=?', JSON.stringify(s), u.id); }
    for (const x of f.avs || []) {
      const a = row(this, x.id); if (!a) continue; const H = f.res.find(z => this.user(z.uid)); if (!H || H.uid === a.own) { if (f.stake) this.avBack(f.stake, f.cur, [a.id]); continue; } const D = day(), star = f.cur === 's', g = f.stake ? x.w ? f.each - f.stake : -f.stake : 0, pf = Math.max(0, g); if (f.stake && x.w) this.avBack(f.stake, f.cur, [a.id]);
      this.q('UPDATE avs SET games=games+1,wins=wins+?,bit=bit+?,star=star+? WHERE id=?', x.w, star ? 0 : g, star ? g : 0, a.id); this.q('INSERT INTO avd(av,day,g,w,bit,star) VALUES(?,?,1,?,?,?) ON CONFLICT(av,day) DO UPDATE SET g=g+1,w=w+excluded.w,bit=bit+excluded.bit,star=star+excluded.star', a.id, D, x.w, star ? 0 : g, star ? g : 0); this.q('INSERT INTO avm(av,uid,g,w,t) VALUES(?,?,1,?,?) ON CONFLICT(av,uid) DO UPDATE SET g=g+1,w=w+excluded.w,t=excluded.t', a.id, H.uid, x.w, Date.now());
      if (pf) this.money(a.own, star ? 0 : pf, star ? pf : 0, 'avatar foydasi', a.id); if (f.ms < 2e4 && this.env.TEST !== '1') continue; const ball = x.w ? 8 : 1; this.q('UPDATE users SET games=games+1,wins=wins+?,ball=ball+? WHERE id=?', x.w, ball, a.own); this.q('INSERT INTO days(uid,day,games,wins,ball,ms,money) VALUES(?,?,1,?,?,0,?) ON CONFLICT(uid,day) DO UPDATE SET games=games+1,wins=wins+excluded.wins,ball=ball+excluded.ball,money=money+excluded.money', a.own, D, x.w, ball, star ? 0 : g); tell(this, a.own); if (pf) this.send(a.own, { e: 'avwin', n: a.nm, bit: star ? 0 : pf, star: star ? pf : 0 });
    }
    return r;
  };
  /* kechagi foyda: kuniga bir marta */
  const sumD = (h, uid, D) => h.one('SELECT COALESCE(SUM(d.g),0) g,COALESCE(SUM(d.w),0) w,COALESCE(SUM(d.bit),0) bit,COALESCE(SUM(d.star),0) star FROM avd d JOIN avs a ON a.id=d.av WHERE a.own=? AND d.day=?', uid, D);
  API.avday = function (u) { const D = day(Date.now() - DAY), r = sumD(this, u.id, D); return { ...r, d: D }; };
  const TX = { uz: ['🎭 Avatardan kelgan foyda', (s, g, w) => `Kecha: ${s}. ${g} ta oʻyin, ${w} ta gʻalaba.`], ru: ['🎭 Доход от аватара', (s, g, w) => `Вчера: ${s}. Игр: ${g}, побед: ${w}.`], en: ['🎭 Avatar profit', (s, g, w) => `Yesterday: ${s}. Games: ${g}, wins: ${w}.`] };
  P.avNote = function () { const D = day(Date.now() - DAY); for (const { own } of this.q('SELECT DISTINCT a.own FROM avd d JOIN avs a ON a.id=d.av WHERE d.day=?', D)) { const s = sumD(this, own, D), u = this.user(own); if (!u) continue; const [T, F] = TX[u.lang] || TX.en, sg = n => (n > 0 ? '+' : '') + nb(n), m = [s.bit || !s.star ? sg(s.bit) + ' soʻm(bit)' : '', s.star ? sg(s.star) + ' ⭐' : ''].filter(Boolean).join(', '); this.q('INSERT INTO pq(uid,title,body,go) VALUES(?,?,?,?)', own, T, F(m.replace(/(\d) (?=\d{3})/g, '$1 '), s.g, s.w), 'avatars'); } this.q('DELETE FROM avd WHERE day<?', day(Date.now() - 60 * DAY)); };
  const ut = P.uiTick; P.uiTick = function () { const n = ut.call(this), t = Date.now(), D = day(), T9 = Date.parse(D + 'T09:00:00Z') - 5 * 36e5; if (t >= T9) { if (this.kv('avn', '') !== D) { this.setkv('avn', D); if (t < T9 + 6 * 36e5) { this.avNote(); return Math.min(n, t + 500); } } return Math.min(n, T9 + DAY); } return Math.min(n, T9); };
  /* faxriylar: avatarlar */
  const top = API.top; API.top = function (u, d) { if (d.by !== 'avt') return top.call(this, u, d); const L = this.q('SELECT a.* FROM avs a JOIN users o ON o.id=a.own WHERE a.games>0 AND a.off=0 AND o.ban<? ORDER BY a.wins DESC,a.bit DESC LIMIT 100', Date.now()), i = L.findIndex(r => r.own === u.id); return { ...top.call(this, u, { ...d, by: 'bit' }), list: L.map((r, k) => ({ ...this.avPub(r, u.id), i: k + 1, v: r.wins, bit: r.bit })), my: { v: i < 0 ? 0 : L[i].wins, i: i + 1 } }; };
  const wipe = P.wipe; P.wipe = async function (id) { for (const r of this.q('SELECT id FROM avs WHERE own=?', id)) for (const t of ['avd', 'avm']) this.q(`DELETE FROM ${t} WHERE av=?`, r.id); this.q('DELETE FROM avs WHERE own=?', id); this.q('DELETE FROM avm WHERE uid=?', id); return wipe.call(this, id); };
  /* avatar bilan video suhbat: egasining feʼli va uslubi */
  const suh = API.suh; API.suh = function (u, d) { const r = d.av && row(this, d.av), o = r && this.user(r.own); if (!o) return suh.call(this, u, d); const s = pj(o.sty, null); return suh.call(this, u, { ...d, g: `${str(d.g, 120)}. You are "${str(r.nm, 20)}", the game avatar (a bot) of player ${str(o.nick, 20)}, character: ${OD.AI[r.fel]}; IQ ${Math.round(o.iq ?? 100)}, ${r.wins} wins of ${r.games}${s?.n ? s.a > .55 ? '; you like attacking early' : '; you like waiting patiently' : ''}${(z => z.length ? `; you often say: ${z.join(', ')}` : '')(Object.entries(s?.ph || {}).filter(x => !/^s:/.test(x[0])).sort((a, b) => b[1] - a[1]).slice(0, 3).map(x => str(x[0], 24)))}`.slice(0, 300) }); };

  /* ================= admin ================= */
  ADM.av24 = { p: 'users', f(d, s) {
    const K = { bot2: 1e12, star2: 1e6, bot3: 1e12, star3: 1e6, avv: 1e6, mxa: 100, chs: 1e6, chb: 1e12 }, c = this.conf(), q = this.c24(); let ch = 0; for (const k in K) if (k in d) { q[k] = int(d[k], k === 'mxa' || k === 'chs' || k === 'chb' ? 1 : 0, K[k], q[k]); ch = 1; } if ('adl' in d) { const a = str(d.adl, 40).replace(/^.*t\.me\/|^@/, ''); if (a && !/^\w{5,32}$/.test(a)) E('user'); c.adl = a; ch = 1; } if (ch) { c.v24 = q; this.setkv('conf', c); this.log(s.login, '2.2 sozlamasi', q); }
    if (d.off && row(this, d.off)) { const r = row(this, d.off); this.q('UPDATE avs SET off=? WHERE id=?', r.off ? 0 : 1, r.id); this.log(s.login, 'avatar ' + (r.off ? 'yoqildi' : 'oʻchirildi'), { id: r.id, nm: r.nm }); }
    return { c: q, adl: c.adl || 'BotAdminigaMurojat', list: this.q('SELECT a.id,a.nm,a.pid,a.off,a.onn,a.games,a.wins,a.bit,a.star,a.pb,a.ps,u.nick,u.id uid FROM avs a JOIN users u ON u.id=a.own ORDER BY a.games DESC LIMIT 200'), ch: this.q("SELECT c.*,u.nick,(SELECT COUNT(*) FROM chp WHERE cid=c.id) n FROM uch c JOIN users u ON u.id=c.own ORDER BY c.ra DESC LIMIT 60") };
  } };
}
