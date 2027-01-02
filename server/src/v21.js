/* 2.1: IQ bahosi, orqaga qaytarish, oʻtkazma, referal ulushi, tezkor turnir, son belgilari */
import '../../www/js/engine.js';
import '../../www/js/bot.js';
import '../../www/js/catalog.js';
import { str, int, day } from './util.js';
const DAY = 864e5, E = e => { throw { err: e }; }, C = globalThis.CAT;
export function v21Schema(sql) {
  sql.exec(`CREATE TABLE IF NOT EXISTS refd(uid TEXT, day TEXT, win INT DEFAULT 0, buy INT DEFAULT 0, seen INT DEFAULT 0, PRIMARY KEY(uid, day)); CREATE TABLE IF NOT EXISTS xfr(id INTEGER PRIMARY KEY AUTOINCREMENT, a TEXT, b TEXT, bit INT, star INT, t INT); CREATE INDEX IF NOT EXISTS xf1 ON xfr(a, t);`);
  for (const x of ['qa REAL DEFAULT 0', 'refb INT DEFAULT 0']) try { sql.exec('ALTER TABLE users ADD COLUMN ' + x); } catch { }
  try { sql.exec('CREATE INDEX IF NOT EXISTS u21 ON users(refb)'); sql.exec('CREATE INDEX IF NOT EXISTS u22 ON users(ref)'); } catch { }
}
export function v21Install(Hub, API, ADM) {
  const P = Hub.prototype, me = (h, id) => ({ me: h.pub(h.user(id), true) }), tell = (h, id) => h.send(id, { e: 'me', ...me(h, id) });
  /* hammasi admin paneldan oʻzgaradi */
  const c21 = P.c21 = function () { return { rw: 5, rb: 25, ub: 5, uh: 50, un: 5, xm: 1000000, xs: 1000, xg: 5, ...(this.conf().v21 || {}) }; };
  const cc = P.cconf; P.cconf = function (uid) { const c = cc.call(this, uid); c.v21 = this.c21(); return c; };
  const pub = P.pub; P.pub = function (u, full) { const r = pub.call(this, u, full); r.qa = u.qa || 0; if (full) r.refb = u.refb || 0; return r; };

  /* ---- referal: yutuqdan rw%, yulduz xarididan rb% (soʻm bitda) ---- */
  P.refPay = function (uid, bit, k) {
    const u = this.user(uid), r = u?.ref && this.user(u.ref); bit = Math.floor(bit); if (!r || r.id === uid || bit < 1 || r.ban > Date.now()) return; this.q('UPDATE users SET bit=bit+?,refb=refb+? WHERE id=?', bit, bit, r.id);
    this.q(`INSERT INTO refd(uid,day,${k}) VALUES(?,?,?) ON CONFLICT(uid,day) DO UPDATE SET ${k}=${k}+excluded.${k}`, r.id, day(), bit); tell(this, r.id);
  };
  const money = P.money; P.money = function (uid, bit, star, why, by) {
    money.call(this, uid, bit, star, why, by); const w = String(why), c = this.c21(), rate = this.eco().rate || 1000;
    if (w === 'yutuq' || /^turnir \d-oʻrin/.test(w)) this.refPay(uid, (Math.max(0, bit) + Math.max(0, star) * rate) * c.rw / 100, 'win');
    else if (star > 0 && /^(Google Play|Telegram Stars) (?!qaytar)/.test(w)) this.refPay(uid, star * rate * c.rb / 100, 'buy');
  };
  /* kuniga bir marta: kechagi referal daromadi */
  API.refday = function (u) { const L = this.q('SELECT * FROM refd WHERE uid=? AND day<? AND seen=0', u.id, day()); if (L.length) this.q('UPDATE refd SET seen=1 WHERE uid=? AND day<?', u.id, day()); const n = this.one('SELECT win,buy FROM refd WHERE uid=? AND day=?', u.id, day()) || { win: 0, buy: 0 }; return { win: L.reduce((a, x) => a + x.win, 0), buy: L.reduce((a, x) => a + x.buy, 0), now: n, all: u.refb || 0, n: this.one('SELECT COUNT(*) n FROM users WHERE ref=?', u.id).n, days: this.q('SELECT day,win,buy FROM refd WHERE uid=? ORDER BY day DESC LIMIT 30', u.id), list: this.q('SELECT * FROM users WHERE ref=? ORDER BY seen DESC LIMIT 100', u.id).map(x => this.pub(x)) }; };
  const top = API.top; API.top = function (u, d) {
    if (d.by !== 'ref') return top.call(this, u, d); const T = Date.now(), L = this.q('SELECT u.*,(SELECT COUNT(*) FROM users z WHERE z.ref=u.id) rn FROM users u WHERE (refb>0 OR refn>0) AND ban<? ORDER BY rn DESC,refb DESC LIMIT 100', T), n = this.one('SELECT COUNT(*) n FROM users WHERE ref=?', u.id).n;
    return { ...top.call(this, u, { ...d, by: 'bit' }), list: L.map((x, i) => ({ ...this.pub(x), v: x.rn, g: x.refb, i: i + 1 })), my: { v: n, i: n ? this.one('SELECT COUNT(*) n FROM (SELECT COUNT(*) c FROM users WHERE ref IS NOT NULL GROUP BY ref HAVING c>?)', n).n + 1 : 0 } };
  };

  /* ---- oʻyin natijasi: IQ bahosi eslab qolinadi; ortga qaytarilgan oʻyin hisobga kirmaydi ---- */
  const fin = P.finish; P.finish = function (f) { if (f.rw) return {}; const r = fin.call(this, f); for (const x of f.res) if (x.iqs > 0) this.q('UPDATE users SET qa=CASE WHEN qa>0 THEN qa*.75+?*.25 ELSE ? END WHERE id=?', x.iqs, x.iqs, x.uid); return r; };
  /* yurishni qaytarish narxi */
  P.undPay = function (uid, human) { const c = this.c21(), n = human ? c.uh : c.ub, u = this.user(uid); if (!u) return { err: 'yoʻq' }; if (u.star < n) return { err: 'money', n }; this.money(uid, 0, -n, 'yurishni qaytarish'); tell(this, uid); return { ok: 1, n }; };
  P.undCfg = function () { return this.c21(); };
  API.und = function (u) { const r = this.undPay(u.id, 0); if (r.err) E(r.err); return me(this, u.id); };

  /* ---- soʻm(bit) va yulduz oʻtkazish ---- */
  API.xfer = function (u, d) {
    const c = this.c21(), o = this.user(String(d.id)), bit = int(d.bit, 0, 1e12, 0), star = int(d.star, 0, 1e9, 0); if (!o || o.id === u.id || o.ban > Date.now()) E('yoʻq'); if (!bit && !star) E('boʻsh'); this.limit('xf' + u.id, 20, 36e5); if (this.blk(u.id, o.id)) E('blok');
    if ((u.games || 0) < c.xg || Date.now() - u.created < DAY) E('xyangi'); const s = this.one('SELECT COALESCE(SUM(bit),0) b,COALESCE(SUM(star),0) s FROM xfr WHERE a=? AND t>?', u.id, Date.now() - DAY); if (s.b + bit > c.xm || s.s + star > c.xs) E('xlim'); if (u.bit < bit || u.star < star) E('money');
    this.money(u.id, -bit, -star, 'oʻtkazma → ' + o.nick, o.id); this.money(o.id, bit, star, 'oʻtkazma ← ' + u.nick, u.id); this.q('INSERT INTO xfr(a,b,bit,star,t) VALUES(?,?,?,?,?)', u.id, o.id, bit, star, Date.now()); tell(this, o.id); this.send(o.id, { e: 'xfer', bit, star, nick: u.nick }); return me(this, u.id);
  };

  /* ---- tezkor turnir: 1 daqiqada boshlanadi, boʻsh joylar kuchi mos botlar bilan toʻladi ---- */
  const mt = API.mktour; API.mktour = async function (u, d) { if (!d.fast) return mt.call(this, u, d); const r = await mt.call(this, u, { ...d, cur: 'b', v: 2, tgc: 0 }), t = this.tour(r.id); if (t && t.st === 'lobby') { t.fast = 1; t.ex = Date.now() + 6e4; this.saveT(t); this.wake(t.ex + 200); } return r; };
  const ref = P.refund; P.refund = function (t) {
    if (!t.fast || t.st !== 'lobby' || t.ex > Date.now() || !t.pl.some(p => p.id)) return ref.call(this, t); const H = t.pl.filter(p => p.id).map(p => this.user(p.id)).filter(Boolean), avg = H.reduce((a, x) => a + (x.adj ?? (x.games > 4 ? x.wins / x.games * 100 : 50)), 0) / Math.max(1, H.length);
    while (t.pl.length < t.max) t.pl.push({ ...C.bot(t.t % 100 + t.pl.length * 37, Math.max(10, Math.min(95, avg + (Math.random() - .5) * 16)), Math.random) }); this.seatT(t); this.saveT(t); this.tourStart(t);
  };
  const te = P.tourEnd; P.tourEnd = function (t, place) {
    if (t.fast && place[0] != null && t.en?.[place[0]]?.every(p => p.bot && !p.mine)) {      // bot yutdi: tikilgan pul egalariga qaytadi
      t.st = 'done'; t.place = place; t.won = []; t.back = 1; for (const p of t.pl) if ((p.id || p.mine) && t.fee) { const ow = p.id || p.mine; this.tpay(t, ow, t.fee, 'turnir: bot yutdi, qaytdi'); this.send(ow, { e: 'tback', name: t.name, bit: t.fee }); tell(this, ow); } if (t.own) { this.tpay(t, t.owner, t.own, 'turnir sovrini qaytdi'); tell(this, t.owner); } this.saveT(t); this.tell(t, {}); return;
    } return te.call(this, t, place);
  };

  /* ---- bosh sahifadagi son belgilari ---- */
  const ln = API.liven; API.liven = function (u) {
    const r = ln.call(this), T = Date.now(), fr = this.friends(u.id), nw = this.one('SELECT MAX(id) n FROM news').n || 0, s = this.API21ach?.(u);
    return { ...r, fr: fr.filter(x => this.online(x)).length, frn: fr.length, nw, nwt: this.one('SELECT COUNT(*) n FROM news').n, lead: u.games || u.bit ? this.one('SELECT COUNT(*) n FROM users WHERE ball>? AND ban<?', u.ball, T).n + 1 : 0, ch: this.chN?.() ?? 0, ach: s || 0, ref: this.one('SELECT COUNT(*) n FROM users WHERE ref=?', u.id).n };
  };
  P.chN = function () { if (!(this.chc?.t > Date.now())) this.chc = { t: Date.now() + 6e4, n: API.champs.call(this, { id: '' }).list.length }; return this.chc.n; };
  P.API21ach = function (u) { let s = {}; try { s = JSON.parse(u.s2) || {}; } catch { } const p = this.pub(u, true), L = C.achv({ ...p, iq: u.iq, misn: C.misSum(u.mis, p.mq), gn: (p.inv || []).filter(x => x.startsWith('G:')).length }, s, u.yn); return Math.round(L.filter(a => a.v >= a.n).length / L.length * 1000) / 10; };
  ADM.v21 = { p: 'own', f(d, s) { const c = this.conf(), o = this.c21(), R = { rw: 50, rb: 100, ub: 1e5, uh: 1e5, un: 50, xm: 1e12, xs: 1e9, xg: 1000 }; let ch = 0; for (const k in R) if (k in d) { o[k] = int(d[k], 0, R[k], o[k]); ch = 1; } if (ch) { c.v21 = { ...(c.v21 || {}), ...Object.fromEntries(Object.keys(R).map(k => [k, o[k]])) }; this.setkv('conf', c); this.log(s.login, '2.1 sozlamasi', o); } return { c: o, xf: this.q('SELECT x.*,a.nick an,b.nick bn FROM xfr x LEFT JOIN users a ON a.id=x.a LEFT JOIN users b ON b.id=x.b ORDER BY x.id DESC LIMIT 60') }; } };
  const wipe = P.wipe; P.wipe = async function (id) { this.q('DELETE FROM refd WHERE uid=?', id); this.q('DELETE FROM xfr WHERE a=? OR b=?', id, id); this.q('UPDATE users SET ref=NULL WHERE ref=?', id); return wipe.call(this, id); };
}
