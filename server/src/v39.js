/* 29-bosqich: oʻz avatari oʻrnida oʻynaydi (uzilganda, turnirda, chempionatda), turnirga avatar qoʻshish */
import { str, rid } from './util.js';
import { cnow } from './v14.js';
const US = globalThis.USLUB, C = globalThis.CAT, E = e => { throw { err: e }; }, pj = (s, d) => { try { return JSON.parse(s) ?? d; } catch { return d; } };
export function v39Schema(sql) { try { sql.exec('ALTER TABLE chp ADD COLUMN av INT DEFAULT 0'); } catch { } }
export function v39Install(Hub, API) {
  const P = Hub.prototype, row = (h, id) => h.one('SELECT * FROM avs WHERE id=?', String(id || ''));
  /* oʻrindiqqa beriladigan qism: oʻrgangan uslub, kuch, oʻylash tezligi, avtomatik yoqilishi */
  P.avAu = function (u) { const s = pj(u.sty, null) || {}; return { u: s.w ? { w: s.w, n: s.un || 0 } : undefined, ms: s.ms || 0, lv: this.avLv(u), ph: s.ph, on: pj(u.d, {}).avo === 0 ? 0 : 1 }; };
  API.avo = function (u, d) { const x = pj(u.d, {}); if ('on' in d) { x.avo = d.on ? 1 : 0; this.q('UPDATE users SET d=? WHERE id=?', JSON.stringify(x), u.id); } if (d.w) { /* internetsiz oʻyinlarda oʻrganilgani qoʻshiladi: faqat oʻz avatarining uslubiga taʼsir qiladi */
      const n = Math.max(0, Math.min(80, d.n | 0)); if (n && Array.isArray(d.w) && d.w.length === US.N && d.w.every(Number.isFinite)) { this.limit('usl' + u.id, 30, 36e5); const s = pj(u.sty, null) || { n: 0, a: .5, ms: 0, k: 0 }, k = Math.min(400, s.un || 0); s.w = d.w.map((v, i) => Math.round(Math.max(-5, Math.min(5, ((s.w?.[i] || 0) * k + Math.max(-5, Math.min(5, v)) * n) / (k + n))) * 1e3) / 1e3); s.un = (s.un || 0) + n; this.q('UPDATE users SET sty=? WHERE id=?', JSON.stringify(s), u.id); } }
    const s = pj(this.user(u.id).sty, null) || {}; return { on: x.avo === 0 ? 0 : 1, w: s.w, n: s.un || 0, lv: this.avLv(this.user(u.id)) }; };
  P.chAv = function (cid, uid) { return this.one('SELECT av FROM chp WHERE cid=? AND uid=?', cid, uid)?.av ? 1 : 0; };
  P.chAvs = function () { return this.q('SELECT * FROM chp WHERE av=1 AND out=0 LIMIT 300'); };
  const cP = P.cPub; P.cPub = function (c, uid) { const r = cP.call(this, c, uid); if (r.my) r.my.av = this.chAv(c.id, uid); return r; };
  /* chempionat: oʻrnimga avatarim. Qoʻshilmagan boʻlsa, avval oʻzi qoʻshiladi */
  API.cavt = function (u, d) { const id = String(d.id), c = this.cGet(id); if (!c || c.k === 'y') E('erta'); if (!this.one('SELECT 1 x FROM chp WHERE cid=? AND uid=?', id, u.id)) { if (!d.on) return {}; API.cjoin.call(this, u, { id }); } this.q('UPDATE chp SET av=? WHERE cid=? AND uid=?', d.on ? 1 : 0, id, u.id); if (!d.on) this.q('DELETE FROM cwait WHERE cid=? AND uid=?', id, u.id); this.wake(Date.now() + Math.max(400, c.a - cnow() + 500)); return { c: this.cPub(this.cGet(id), u.id), me: this.pub(this.user(u.id), true) }; };
  const cE = P.cEnd; P.cEnd = function (cid, res) { const r = cE.call(this, cid, res); if (res.some(x => this.chAv(cid, x.uid))) this.wake(Date.now() + 1500); return r; };
  /* turnir: k = 'me' – oʻrnimga avatarim, 'with' – men bilan birga, 'add' – tashkilotchi boshqa avatarni qoʻshadi, 'del' – olib tashlash */
  API.tavt = function (u, d) {
    let t = this.tour(String(d.id)); if (!t || t.st !== 'lobby') E('yoʻq'); this.limit('tav' + u.id, 60, 6e5); const k = str(d.k, 5);
    if (k === 'me') { if (!t.pl.some(p => p.id === u.id)) { if (!d.on) return {}; API.jointour.call(this, u, { id: t.id, code: d.code }); t = this.tour(t.id); if (t.st !== 'lobby') return {}; } const p = t.pl.find(p => p.id === u.id); p.as = d.on ? 1 : 0; this.saveT(t); this.tell(t, {}); return { as: p.as }; }
    if (k === 'del') { const i = t.pl.findIndex(p => p.avt === d.av && (p.mine === u.id || !p.mine && t.owner === u.id)); if (i < 0) E('yoʻq'); const [p] = t.pl.splice(i, 1); if (p.mine && t.fee) this.tpay(t, u.id, t.fee, 'avatar turnirdan qaytdi'); this.saveT(t); this.tell(t, {}); return { me: this.pub(this.user(u.id), true) }; }
    const r = row(this, d.av); if (!r || r.off || t.pl.some(p => p.avt === r.id)) E('yoʻq'); const mine = k === 'with'; if (mine ? r.own !== u.id : t.owner !== u.id || !r.onn && r.own !== u.id) E('ruxsat'); if (!mine && t.cur === 's') E('nobot'); if (mine && !this.seeT(t, u, str(d.code, 8).toUpperCase())) E('yoʻq'); if (this.blk(u.id, r.own)) E('blok');
    if (t.pl.length >= t.max) { const b = t.pl.findIndex(p => p.bot && !p.mine && !p.avt); if (b < 0) E('full'); t.pl.splice(b, 1); } const s = this.avSeat(r, u.id); if (!s) E('yoʻq'); if (mine) { const z = this.user(u.id); if ((t.cur === 's' ? z.star : z.bit) < t.fee) E('money'); if (t.fee) this.tpay(t, u.id, -t.fee, 'avatar turnirga kirdi'); s.mine = u.id; }
    t.pl.push(s); this.seatT(t); this.saveT(t); this.tell(t, {}); this.fullT(t); return { me: this.pub(this.user(u.id), true) };
  };
}
