/* 1.6: oʻyin IQ si, yangi missiyalar (botga qarshi 101, davlatlar, 2x2, 4x4), medallar, butunlay yopiq guruh */
import { code, int, str } from './util.js';
const C = globalThis.CAT, { minPacks } = globalThis.E108, E = e => { throw { err: e }; }, IQN = 5;   // IQN: roʻyxatga chiqish uchun eng kam hisobli oʻyin
export function v16Schema(sql) { for (const x of ['iq REAL DEFAULT 100', 'iqg INT DEFAULT 0', 'iqb REAL DEFAULT 100', "mq TEXT DEFAULT '{}'"]) try { sql.exec('ALTER TABLE users ADD COLUMN ' + x); } catch { } sql.exec('CREATE INDEX IF NOT EXISTS u3 ON users(iq) WHERE iqg>=5'); }
export function v16Install(Hub, API, ADM) {
  const P = Hub.prototype, mq = u => { try { return JSON.parse(u.mq || '{}'); } catch { return {}; } };
  const pub = P.pub; P.pub = function (u, full) { const r = pub.call(this, u, full); r.iq = Math.round(u.iq ?? 100); r.iqg = u.iqg || 0; if (full) r.mq = mq(u); return r; };
  const who = P.who; P.who = async function (k) { return who.call(this, k); };
  P.iqAdd = function (id, d) { if (!d) return; this.q('UPDATE users SET iq=MAX(55,MIN(180,iq+?)),iqg=iqg+1 WHERE id=?', d, id); this.q('UPDATE users SET iqb=MAX(iqb,iq) WHERE id=? AND iqg>=?', id, IQN); };
  /* missiya natijasi: har bir odamning navbatdagi bosqichi boʻlsa hisobga oʻtadi */
  P.misGot = function (u, f) {
    const p = C.misP(f.L), m = C.mis(f.L); if (!p.k) { const nw = f.ok && p.L === (u.mis || 0) + 1; if (nw) { this.q('UPDATE users SET mis=? WHERE id=?', p.L, u.id); this.money(u.id, m.bit, m.star, 'missiya ' + p.L); } return { e: 'mis', L: p.L, ok: f.ok, nw, bit: nw ? m.bit : 0, star: nw ? m.star : 0 }; }
    const q = mq(u), nw = f.ok && p.L === (q[p.k] || 0) + 1; if (nw) { q[p.k] = p.L; this.q('UPDATE users SET mq=? WHERE id=?', JSON.stringify(q), u.id); this.money(u.id, m.bit, m.star, 'missiya ' + { b: 'bot', c: 'davlat', d: '2x2', q: '4x4' }[p.k] + ' ' + p.L); } return { e: 'mis', L: f.L, ok: f.ok, nw, bit: nw ? m.bit : 0, star: nw ? m.star : 0 };
  };
  API.mis = async function (u, d) {
    const L = /^[bcdq]/.test(String(d.L)) ? String(d.L) : +d.L; if (!C.misOkId(L)) E('yoʻq'); if (this.conf().stop) E('stop'); const p = C.misP(L), done = p.k ? mq(u)[p.k] || 0 : u.mis || 0; if (p.L > done + 1) E('erta'); this.limit('room' + u.id, 30, 6e5);
    const m = C.mis(L), lob = m.team && d.lob ? 1 : 0, id = code(lob ? 6 : 12); await this.env.TABLE.get(this.env.TABLE.idFromName(id)).open(id, { n: m.n, ts: m.ts || 1, team: m.team ? 1 : 0, deal: m.deal, packs: Math.max(m.packs || 1, minPacks(m.n, m.deal)), mode: m.mode, stake: 0, cur: 'b', open: 0, level: m.pct, name: 'missiya', mis: L, lob }, u.id, []); return { id };
  };
  const prof = API.prof; API.prof = function (u, d) { const r = prof.call(this, u, { id: d.id || u.id }), o = this.user(String(d.id || u.id)), q = mq(o); r.u.mq = q; r.u.qs = o.qs; r.u.iqb = Math.round(o.iqb ?? 100); r.u.misn = C.misSum(o.mis, q); r.u.gn = JSON.parse(o.inv).filter(x => x.startsWith('G:')).length; r.u.gifts = JSON.parse(o.inv).filter(x => x.startsWith('G:')).slice(-40).reverse(); r.u.self = o.id === u.id; r.u.rkt = o.rkt; return r; };
  const top = API.top; API.top = function (u, d) {
    if (d.by !== 'iq') return top.call(this, u, d); const T = Date.now(), L = this.q('SELECT * FROM users WHERE iqg>=? AND ban<? ORDER BY iq DESC, iqg DESC LIMIT 100', IQN, T);
    return { list: L.map((x, i) => ({ ...this.pub(x), v: Math.round(x.iq), i: i + 1 })), my: { v: Math.round(u.iq ?? 100), i: (u.iqg || 0) >= IQN ? this.one('SELECT COUNT(*) n FROM users WHERE iqg>=? AND iq>?', IQN, u.iq).n + 1 : 0 }, mn: IQN };
  };
  /* ---- butunlay yopiq guruh va kanal: faqat admin qoʻshadi, begonaga koʻrinmaydi ---- */
  const pf = c => JSON.parse(c?.perm || '{}'), sc = API.setchat; API.setchat = function (u, d) {
    if ('shut' in d) { const c = this.one("SELECT c.*,m.role FROM chats c JOIN mem m ON m.chat=c.id AND m.uid=? WHERE c.id=? AND c.k<>'dm'", u.id, String(d.id)); if (!c || c.role < 1) E('ruxsat'); const p = pf(c); p.shut = d.shut ? 1 : 0; if (p.shut) { p.noadd = 1; this.q("UPDATE chats SET open=0,un='',code=? WHERE id=?", code(8), c.id); this.q('DELETE FROM jr WHERE chat=?', c.id); } this.q('UPDATE chats SET perm=? WHERE id=?', JSON.stringify(p), c.id); this.glog(c.id, u.id, 'set', p.shut ? '+yopiq' : '−yopiq'); this.gsend(c.id, { e: 'gset', chat: c.id, perm: p }); const { shut, ...z } = d; if (Object.keys(z).filter(k => !['id', 'm', 'r'].includes(k)).length === 0) return {}; d = z; }
    const c = this.one('SELECT * FROM chats WHERE id=?', String(d.id)); if (c && pf(c).shut && (d.open || d.un || 'noadd' in d && !d.noadd)) E('shut'); return sc.call(this, u, d);
  };
  const jc = API.joinchat; API.joinchat = function (u, d) { const c = d.code ? this.one("SELECT * FROM chats WHERE code=? OR (un<>'' AND un=?)", str(d.code, 12).toUpperCase(), str(d.code, 25).replace(/^@/, '').toLowerCase()) : null; if (c && pf(c).shut && !this.one('SELECT 1 x FROM mem WHERE chat=? AND uid=? AND role>=0', c.id, u.id)) E('shut'); return jc.call(this, u, d); };
  const mems = API.mems; API.mems = function (u, d) { const r = mems.call(this, u, d); if (r.perm?.shut) { r.code = null; if (r.role < 1) r.list = r.list.map(x => x.role > 0 || x.id === u.id ? x : { ...x, seen: 0 }); } return r; };
  const gi = API.ginv; API.ginv = function (u, d) { const c = this.one('SELECT * FROM chats WHERE id=?', String(d.id)); if (c && pf(c).shut) E('shut'); return gi.call(this, u, d); };
  /* admin: IQ ni tuzatish */
  ADM.iq = { p: 'users', f(d, s) { const n = int(d.n, 55, 180, 100), u = this.user(String(d.id)); if (!u) E('yoʻq'); this.q('UPDATE users SET iq=?,iqb=MAX(iqb,?) WHERE id=?', n, n, u.id); this.log(s.login, 'IQ', { id: u.id, n }); this.send(u.id, { e: 'me', me: this.pub(this.user(u.id), true) }); } };
}
