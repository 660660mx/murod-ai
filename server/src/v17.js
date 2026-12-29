/* 1.6: oʻyinlar daftari (har tur alohida fayl) va qallobni sezish (yon bosish, ikki akkaunt, joylashuvni tasdiqlash) */
import { int, str, day } from './util.js';
const DAY = 864e5, E = e => { throw { err: e }; }, LAB = 5 * DAY, NG = 5, NEAR = 150, GEOT = 20 * 6e4;   // LAB: belgi muddati; NG: bir kunda nechta; NEAR: metr
export function v17Schema(sql) {
  sql.exec(`CREATE TABLE IF NOT EXISTS book(id INTEGER PRIMARY KEY AUTOINCREMENT, k TEXT, x TEXT, t INT); CREATE INDEX IF NOT EXISTS bk1 ON book(k, id);
  CREATE TABLE IF NOT EXISTS qal(id INTEGER PRIMARY KEY AUTOINCREMENT, a TEXT, b TEXT, g TEXT, s INT, why TEXT, t INT); CREATE INDEX IF NOT EXISTS ql1 ON qal(a, t);
  CREATE TABLE IF NOT EXISTS qgeo(a TEXT, b TEXT, t INT, la REAL, lo REAL, ac INT, ta INT, lb REAL, lob REAL, acb INT, tb INT, st TEXT DEFAULT '', PRIMARY KEY(a, b)); CREATE TABLE IF NOT EXISTS qok(a TEXT, b TEXT, t INT, PRIMARY KEY(a, b));`);
  for (const x of ['ql INT DEFAULT 0', 'geo INT DEFAULT 0', 'ac REAL DEFAULT 0', 'an INT DEFAULT 0', "dev TEXT DEFAULT ''", "qd TEXT DEFAULT ''", 'qn INT DEFAULT 0']) try { sql.exec('ALTER TABLE users ADD COLUMN ' + x); } catch { }
}
/* Bitta oʻyinda i odam j odamga yutqazib berganmi: 0 dan boshlab ball. 4 va undan koʻpi – shubhali */
export function suspect(q, j, { iq = 100, base = 0, bn = 0, quit = 0, stake = 0, same = 0, dev = 0, rep = 0 }) {
  const why = [], gv = Math.min(12, q.gv?.[j] || 0), acc = q.an ? q.ac / q.an : 1, drop = bn >= 8 ? base - acc : 0; let s = 0, core = 0; const add = (n, w, c) => { s += n; if (c) core += n; why.push(w); };
  if (gv >= 6) add(4, 'toʻxtatadigan kartasi bor edi, bir necha marta yurmadi', 1); else if (gv >= 3) add(2, 'toʻxtatadigan kartasi bor edi, yurmadi', 1); else if (gv) add(1, 'yerdan olmasdan yurdi', 1); if ((q.wd || 0) >= 3) add(q.wd >= 6 ? 3 : 2, `yurishi bor turib ${q.wd} marta yurmadi`, 1); if (q.an >= 4 && drop > .22) add(q.an >= 6 && drop > .3 ? 3 : 2, `odatdagidan ${Math.round(drop * 100)}% yomon yurdi`, 1); else if (bn < 8 && q.an >= 5 && acc < .3) add(iq > 95 ? 2 : 1, 'eng yomon kartalarni yurdi', 1); if ((q.fl || 0) >= 4) add(1, `${q.fl} ta jarima`, 1); if (quit && q.an < 3) add(1, 'boshidayoq chiqib ketdi', 1);
  if (core < 3) return { s: 0, why: [] }; if (stake) add(1, 'pul tikilgan'); if (dev) add(2, 'bitta qurilma'); else if (same) add(1, 'bitta internet'); if (rep >= 3) add(1, `bugun ${rep}-marta shu odamga`); return { s, why };
}
const dist = (a, b, c, d) => { const R = 6371e3, r = Math.PI / 180, x = Math.sin((c - a) * r / 2) ** 2 + Math.cos(a * r) * Math.cos(c * r) * Math.sin((d - b) * r / 2) ** 2; return 2 * R * Math.asin(Math.min(1, Math.sqrt(x))); };
export function v17Install(Hub, API, ADM) {
  const P = Hub.prototype, me = (h, id) => ({ me: h.pub(h.user(id), true) }), tell = (h, id) => h.send(id, { e: 'me', ...me(h, id) }), pr = (a, b) => a < b ? [a, b] : [b, a];
  const pub = P.pub; P.pub = function (u, full) { const r = pub.call(this, u, full); if (u.ql > Date.now()) r.ql = 1; if (full) { r.qlt = u.ql > Date.now() ? u.ql : 0; r.geo = u.geo ? 1 : 0; } return r; };
  /* ---- daftar ---- */
  P.book = function (k, x) { if (x && x.length < 7e4 && this.kv('bookoff', 0) !== 1) this.q('INSERT INTO book(k,x,t) VALUES(?,?,?)', str(k, 20), x, Date.now()); };
  /* telefonda (internetsiz, botlar bilan) oʻynalganlari: internet kelganda yuboriladi */
  API.book = function (u, d) { this.limit('bk' + u.id, 20, 36e5); let n = 0; for (const x of (Array.isArray(d.l) ? d.l : []).slice(0, 40)) { const s = String(x), m = /^108v1\|([\w-]{3,12})\|\w{4,9}\|\d+,\d+,[1L],[02],[oy]q?(?:,[\w.]{20,60})?\|[HBS\d,.]{2,900}\|[0-9a-zA-D.,:;/*!~()]{36,60000}\|-?\d+:[-\d,]{1,900}$/.exec(s); if (m) { this.book(m[1], s); n++; } } return { n }; };
  ADM.books = { p: 'stats', f() { return { off: this.kv('bookoff', 0), list: this.q('SELECT k,COUNT(*) n,SUM(LENGTH(x))+COUNT(*) b,MIN(t) a,MAX(t) z FROM book GROUP BY k ORDER BY n DESC') }; } };
  ADM.bookget = { p: 'stats', f(d) { const L = this.q('SELECT id,x FROM book WHERE k=? AND id>? ORDER BY id LIMIT 3000', str(d.k, 20), int(d.from, 0, 9e15)); let b = 0, n = 0; for (const r of L) { b += r.x.length; n++; if (b > 3e6) break; } const Z = L.slice(0, n); return { x: Z.map(r => r.x).join('\n'), last: Z.at(-1)?.id || 0, more: n < L.length || L.length === 3000 }; } };
  ADM.bookdel = { p: 'own', f(d, s) { const k = str(d.k, 20); if (d.upto) this.q('DELETE FROM book WHERE k=? AND id<=?', k, int(d.upto, 0, 9e15)); else this.q('DELETE FROM book WHERE k=?', k); this.log(s.login, 'daftar tozalandi', k); } };
  ADM.bookoff = { p: 'own', f(d) { this.setkv('bookoff', d.on ? 0 : 1); } };

  /* ---- qallobni sezish: Table har oʻyindan keyin odamlar juftligini yuboradi ---- */
  P.susp = function (L) {
    for (const x of L) {
      const a = this.user(x.a), b = this.user(x.b); if (!a || !b) continue; const T = Date.now(), d0 = T - DAY; if (this.one('SELECT 1 x FROM qok WHERE a=? AND b=? AND t>?', ...pr(a.id, b.id), T)) continue;
      const D = day(), qn = (a.qd === D ? a.qn : 0) + 1; if (this.sq !== x.g + a.id) { this.sq = x.g + a.id; this.q('UPDATE users SET qd=?,qn=? WHERE id=?', D, qn, a.id); }
      const rep = this.one('SELECT COUNT(*) n FROM qal WHERE a=? AND b=? AND t>?', a.id, b.id, d0).n, dev = !!a.dev && a.dev === b.dev, r = suspect(x.q, x.j, { iq: a.iq, base: a.an ? a.ac : 0, bn: a.an, quit: x.quit, stake: x.stake, same: x.same, dev, rep: rep + 1 }); if (r.s < 4) continue;
      this.q('INSERT INTO qal(a,b,g,s,why,t) VALUES(?,?,?,?,?,?)', a.id, b.id, str(x.g, 14), r.s, r.why.join('; '), T); const n = this.one('SELECT COUNT(*) n FROM qal WHERE a=? AND t>?', a.id, d0).n, m = rep + 1, many = n >= qn * .3;   // koʻp oʻynagan boʻsh oʻyinchi: ulushi kichik boʻlsa ayblanmaydi
      this.send(a.id, { e: 'yon', n, max: NG, nick: b.nick }); if (a.games >= 10 && many && n >= NG && !(a.ql > T)) this.qlab([a.id], `kuniga ${n} marta yon bosdi`);
      /* bir odamga 3 marta yoki bitta qurilmadan 2 marta: ikkalasidan joylashuv soʻraladi */
      if (many && (m >= 3 || dev && m >= 2) && !this.one("SELECT 1 x FROM qgeo WHERE a=? AND b=? AND (st='' OR t>?)", ...pr(a.id, b.id), d0)) { this.q("INSERT INTO qgeo(a,b,t,st) VALUES(?,?,?,'') ON CONFLICT(a,b) DO UPDATE SET t=excluded.t,la=NULL,lo=NULL,ta=NULL,lb=NULL,lob=NULL,tb=NULL,st=''", ...pr(a.id, b.id), T); for (const z of [a, b]) { this.q('UPDATE users SET geo=1 WHERE id=?', z.id); this.send(z.id, { e: 'geo', nick: (z === a ? b : a).nick }); tell(this, z.id); } this.log('oʻyin aqli', 'joylashuv soʻraldi', { a: a.id, b: b.id, marta: m }); }
    }
  };
  P.qlab = function (ids, why) { const t = Date.now() + LAB; for (const id of ids) { this.q('UPDATE users SET ql=? WHERE id=?', t, id); this.send(id, { e: 'qallob', t }); tell(this, id); } this.log('oʻyin aqli', 'qallob belgisi', { ids, why }); };
  /* odatdagi oʻyin sifati: yangi oʻyinlar bilan sekin yangilanadi */
  P.accAdd = function (id, ac, an) { if (an < 3) return; const u = this.user(id); if (!u) return; const n = Math.min(40, u.an || 0), v = ((u.ac || 0) * n + ac / an) / (n + 1); this.q('UPDATE users SET ac=?,an=an+1 WHERE id=?', v, id); };
  P.geoFree = function (id) { if (!this.one("SELECT 1 x FROM qgeo WHERE (a=? OR b=?) AND st=''", id, id)) { this.q('UPDATE users SET geo=0 WHERE id=?', id); tell(this, id); } };
  API.geo = function (u, d) {
    this.limit('geo' + u.id, 20, 36e5); const la = +d.la, lo = +d.lo, ac = int(d.ac, 0, 1e6, 1e5); if (!(Math.abs(la) <= 90 && Math.abs(lo) <= 180) || !la && !lo) E('geoerr'); if (ac > 3000) E('geoac'); const T = Date.now(); let near = 0, wait = 0;
    for (const g of this.q("SELECT * FROM qgeo WHERE (a=? OR b=?) AND st=''", u.id, u.id)) {
      if (g.a === u.id) this.q('UPDATE qgeo SET la=?,lo=?,ac=?,ta=? WHERE a=? AND b=?', la, lo, ac, T, g.a, g.b); else this.q('UPDATE qgeo SET lb=?,lob=?,acb=?,tb=? WHERE a=? AND b=?', la, lo, ac, T, g.a, g.b); const z = this.one('SELECT * FROM qgeo WHERE a=? AND b=?', g.a, g.b); if (!z.ta || !z.tb) { wait++; continue; }
      if (Math.abs(z.ta - z.tb) > GEOT) { const old = z.ta < z.tb ? z.a : z.b; this.q(`UPDATE qgeo SET ${z.ta < z.tb ? 'ta' : 'tb'}=NULL WHERE a=? AND b=?`, z.a, z.b); this.q('UPDATE users SET geo=1 WHERE id=?', old); this.send(old, { e: 'geo', nick: u.nick, again: 1 }); tell(this, old); wait++; continue; }
      const m = dist(z.la, z.lo, z.lb, z.lob), yes = m <= NEAR + Math.min(150, (z.ac + z.acb) / 2); this.q('UPDATE qgeo SET st=?,la=NULL,lo=NULL,lb=NULL,lob=NULL WHERE a=? AND b=?', yes ? 'yaqin' : 'uzoq', z.a, z.b); this.log('oʻyin aqli', yes ? 'ikkalasi bir joyda' : 'ikkalasi uzoqda', { a: z.a, b: z.b, metr: Math.round(m) }); if (yes) { near = 1; this.qlab([z.a, z.b], 'ikki akkaunt bir joyda, yon bosgan'); } for (const id of [z.a, z.b]) this.geoFree(id);
    }
    /* oʻzi tasdiqladi: ikkinchisini kutib oʻtirmaydi, oʻynayveradi */
    this.q('UPDATE users SET geo=0 WHERE id=?', u.id); return { near, wait, ...me(this, u.id) };
  };
  /* tasdiqlamaguncha onlayn oʻyin yopiq (telefondagi mashq ochiq) */
  const guard = u => { if (u.geo) E('geo'); }; for (const k of ['mk', 'quick', 'mis', 'jointour', 'mktour', 'cjoin']) { const f = API[k]; if (f) API[k] = function (u, d) { guard(u); return f.call(this, u, d); }; }
  P.canPlay = function (id) { return !this.user(id)?.geo; };
  API.dev = function (u, d) { const x = /^[a-z0-9]{12,40}$/.test(d.x || '') ? d.x : ''; if (x && x !== u.dev) this.q('UPDATE users SET dev=? WHERE id=?', x, u.id); return {}; };
  /* ---- admin ---- */
  ADM.quals = { p: 'chat', f() { const T = Date.now(), N = id => this.user(id)?.nick || 'oʻchgan'; return { lab: this.q('SELECT * FROM users WHERE ql>? ORDER BY ql DESC LIMIT 200', T).map(u => ({ ...this.pub(u), t: u.ql })), geo: this.q("SELECT a,b,t,ta,tb,st FROM qgeo ORDER BY t DESC LIMIT 60").map(g => ({ ...g, an: N(g.a), bn: N(g.b) })), list: this.q('SELECT * FROM qal ORDER BY id DESC LIMIT 100').map(x => ({ ...x, an: N(x.a), bn: N(x.b) })) }; } };
  ADM.qualset = { p: 'chat', f(d, s) { const id = String(d.id), u = this.user(id); if (!u) E('yoʻq'); if (d.on) this.q('UPDATE users SET ql=? WHERE id=?', Date.now() + int(d.days, 1, 365, 5) * DAY, id); else { this.q('UPDATE users SET ql=0,geo=0 WHERE id=?', id); this.q("UPDATE qgeo SET st='bekor',la=NULL,lo=NULL,lb=NULL,lob=NULL WHERE (a=? OR b=?) AND st=''", id, id); this.q('DELETE FROM qal WHERE a=? AND t>?', id, Date.now() - DAY); } this.log(s.login, d.on ? 'qallob belgisi qoʻydi' : 'qallob belgisini oldi', { id }); tell(this, id); } };
  ADM.qualok = { p: 'chat', f(d, s) { const [a, b] = pr(String(d.a), String(d.b)); this.q('INSERT INTO qok VALUES(?,?,?) ON CONFLICT(a,b) DO UPDATE SET t=excluded.t', a, b, Date.now() + 30 * DAY); for (const id of [a, b]) if (this.user(id)) ADM.qualset.f.call(this, { id }, s); this.log(s.login, 'bu juftlik halol', { a, b }); } };
  const home = ADM.home.f; ADM.home.f = function (d, s) { const r = home.call(this, d, s), T = Date.now(); r.ql = this.one('SELECT COUNT(DISTINCT a) n FROM qal WHERE t>?', T - DAY).n; r.qln = this.one('SELECT COUNT(*) n FROM users WHERE ql>?', T).n; r.book = this.one('SELECT COUNT(*) n FROM book').n; return r; };
  ADM.giftall = { p: 'own', f(d, s) { const b = int(d.bit, 0, 1e6, 0), k = int(d.star, 0, 500, 0), T = Date.now(), L = this.q('SELECT id FROM users WHERE seen>? AND ban<?', T - int(d.days, 1, 3650, 7) * DAY, T); if (!b && !k) E('nom'); if (d.dry) return { n: L.length }; this.limit('giftall', 3, 36e5); const why = str(d.why, 80) || 'Sovgʻa'; for (const u of L) { this.money(u.id, b, k, why, s.login); tell(this, u.id); } this.log(s.login, 'hammaga sovgʻa', { bit: b, star: k, n: L.length, why }); return { n: L.length }; } };
  const wipe = P.wipe; P.wipe = async function (id) { for (const t of ['qal', 'qgeo', 'qok']) this.q(`DELETE FROM ${t} WHERE a=? OR b=?`, id, id); return wipe.call(this, id); };
}
