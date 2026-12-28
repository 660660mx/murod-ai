/* 1.7: reyting tuzatildi, ochiq oʻyinlar guruhga oʻzi chiqadi, yashirin guruhlar */
import { str, int } from './util.js';
const HOUR = 36e5, E = e => { throw { err: e }; };
export function v18Install(Hub, API, ADM) {
  const P = Hub.prototype, pf = c => { try { return JSON.parse(c?.perm || '{}'); } catch { return {}; } }, row = (h, c) => h.one("SELECT * FROM chats WHERE id=? AND k<>'dm'", String(c)), vis = c => c.open ? 0 : pf(c).hid ? 2 : 1;

  /* ---- reyting: «Boylar» hozirgi pulga qarab; tanlangan davrda hech kim oʻynamagan boʻlsa, kengroq davr koʻrsatiladi ---- */
  const top = API.top, ORD = ['day', 'week', 'month', 'year', 'all'];
  API.top = function (u, d) {
    if (d.by === 'money') return top.call(this, u, { ...d, by: 'bit' }); if (!['ball', 'games', 'time', 'wp', undefined].includes(d.by)) return top.call(this, u, d);
    let k = Math.max(0, ORD.indexOf(d.p)), r; for (; k < ORD.length; k++) { r = top.call(this, u, { ...d, p: ORD[k] }); if (r.list.some(x => x.v > 0)) break; } k = Math.min(k, 4); return ORD[k] === d.p ? r : { ...r, p2: ORD[k] };
  };
  /* aʼzolar: avval onlaynlar, keyin oxirgi kirganiga qarab */
  const mems = API.mems; API.mems = function (u, d) { const r = mems.call(this, u, d), c = row(this, r.id); r.list.sort((a, b) => b.on - a.on || b.seen - a.seen); return { ...r, vis: vis(c), code: vis(c) === 2 ? null : r.code }; };
  const find = API.find; API.find = function (u, d) { const r = find.call(this, u, d); r.list.sort((a, b) => b.on - a.on || b.seen - a.seen); return r; };

  /* ---- guruh turi: 0 ochiq, 1 yopiq (havola bilan), 2 yashirin (faqat admin qoʻshadi) ---- */
  const sv = (h, id, v) => { const c = row(h, id), p = pf(c); if (v === 2) p.hid = 1; else delete p.hid; if (v === 2) delete p.appr; h.q('UPDATE chats SET open=?,perm=?,un=? WHERE id=?', v === 0 ? 1 : 0, JSON.stringify(p), v === 2 ? '' : c.un, c.id); if (v === 2) h.q('DELETE FROM jr WHERE chat=?', c.id); };
  const mk = API.mkchat; API.mkchat = function (u, d) { const v = 'vis' in d ? int(d.vis, 0, 2, 1) : d.open ? 0 : 1, r = mk.call(this, u, { ...d, open: v === 0 }); if (v === 2) sv(this, r.id, 2); return r; };
  const set = API.setchat; API.setchat = function (u, d) {
    const { vis: v0, ...o } = d; if (v0 === undefined && !('open' in o)) { const c = row(this, d.id); if (c && pf(c).hid && (o.un || o.appr)) E('yashirin'); return set.call(this, u, o); }
    const v = v0 === undefined ? (o.open ? 0 : 1) : int(v0, 0, 2, 1); set.call(this, u, { ...o, open: v === 0 ? 1 : 0 }); sv(this, d.id, v); this.glog(String(d.id), u.id, 'set', ['ochiq', 'yopiq', 'yashirin'][v]); return { vis: v };
  };
  const hidden = (h, u, d) => { const c = d.code ? h.one("SELECT * FROM chats WHERE code=? OR (un<>'' AND un=?)", str(d.code, 12).toUpperCase(), str(d.code, 25).replace(/^@/, '').toLowerCase()) : row(h, d.id); return c && c.k !== 'dm' && pf(c).hid && !h.one('SELECT 1 x FROM mem WHERE chat=? AND uid=? AND role>=0', c.id, u.id); };
  const jn = API.joinchat; API.joinchat = function (u, d) { if (hidden(this, u, d)) E('yashirin'); return jn.call(this, u, d); };
  const gi = API.ginv; API.ginv = function (u, d) { if (pf(row(this, d.id)).hid) E('yashirin'); return gi.call(this, u, d); };
  const nl = API.newlink; API.newlink = function (u, d) { if (pf(row(this, d.id)).hid) E('yashirin'); return nl.call(this, u, d); };
  const am = API.addmem; API.addmem = function (u, d) {
    const c = row(this, d.id); if (!c || !pf(c).hid) return am.call(this, u, d); const m = this.one('SELECT role FROM mem WHERE chat=? AND uid=?', c.id, u.id); if (!m || m.role < 1) E('ruxsat');
    this.limit('ginv' + u.id, 100, HOUR); let n = 0, no = 0; const li = this.one('SELECT COALESCE(MAX(id),0) i FROM msgs WHERE chat=?', c.id).i;
    for (const x of (d.ids || []).slice(0, 30)) { const o = this.user(String(x)); if (!o || o.id === u.id || this.blk(u.id, o.id) || this.one('SELECT 1 x FROM mem WHERE chat=? AND uid=?', c.id, o.id)) continue; if (!this.fr(u.id, o.id) && this.ucfg(o).nodm) { no++; continue; } this.q('INSERT INTO mem VALUES(?,?,0,?)', c.id, o.id, li); this.mxset(c.id, o.id, 'fr', li); this.send(o.id, { e: 'gadd', chat: c.id, name: c.name, by: u.nick }); n++; }
    if (n) this.gsend(c.id, { e: 'gn', chat: c.id, n: this.one('SELECT COUNT(*) n FROM mem WHERE chat=? AND role>=0', c.id).n }); return { n, inv: 0, no };
  };
  const mark = (h, L) => { for (const x of L) if (x.k !== 'dm') { const c = row(h, x.id); if (c) x.vis = vis(c); } return L; };
  const chats = API.chats; API.chats = function (u, d) { const r = chats.call(this, u, d); mark(this, r.list); return r; };
  const pc = API.pubchats; API.pubchats = function (u, d) { const r = pc.call(this, u, d); mark(this, r.list); return r; };
  const ms = API.msgs; API.msgs = function (u, d) { const r = ms.call(this, u, d); if (r.k !== 'dm') { const c = row(this, d.id); if (c) r.vis = vis(c); } return r; };
  const ac = ADM.allchats.f; ADM.allchats.f = function (d, s) { const r = ac.call(this, d, s); mark(this, r.list); return r; };

  /* ---- odam izlayotgan har bir ochiq oʻyin va turnir havolasi rasmiy guruhga oʻzi chiqadi ---- */
  const au = h => ({ r: 1, t: 1, del: 1, ...(h.conf().tgau || {}) }), grp = h => { const g = h.tok && h.conf().tgm?.g; const r = g && h.one('SELECT * FROM tgg WHERE cid=? AND off=0', g); return r || null; }, bg = (h, f) => h.ctx.waitUntil(f().catch(e => console.error('guruhga', String(e?.err || e?.message || e).slice(0, 200))));
  const lim = (h, uid) => { try { h.limit('au' + uid, 5, 6e5); h.limit('auall', 18, 6e4); return true; } catch { return false; } };
  const room = P.room; P.room = async function (id, o) {
    await room.call(this, id, o); if (!o || o.st !== 'lobby' || !o.open || o.quick || o.tour || o.mis || !o.who?.length || !au(this).r) return; this.auw ||= new Set(); if (this.auw.has(id)) return; const g = grp(this); if (!g) return; this.auw.add(id); if (this.auw.size > 500) this.auw = new Set([id]);
    /* bir necha soniya kutiladi: darrov botlar bilan boshlab yuborilgan stol guruhga chiqmasin */
    bg(this, async () => { await new Promise(z => setTimeout(z, +this.env.AU_MS || 3500)); const r = this.rooms.get(id), h = r?.who?.[0]; if (!r || r.st !== 'lobby' || r.n >= r.max || !h || this.one('SELECT 1 x FROM tgm WHERE id=? LIMIT 1', id) || !lim(this, h.id)) return; await this.root().tggRoom(id, g.cid, 'uz', h.id); this.send(h.id, { e: 'tgau', k: 'r' }); });
  };
  const cc = P.cconf; P.cconf = function (uid) { const c = cc.call(this, uid); c.tgau = au(this).r; return c; };
  /* tugagan oʻyinning xabari guruhdan oʻchadi: guruh toza turadi */
  const up = P.tggUp; P.tggUp = async function (id) {
    const r = this.rooms.get(id); if (!au(this).del || r && r.st !== 'done') return up.call(this, id); const L = this.q('SELECT * FROM tgm WHERE id=?', id); this.q('DELETE FROM tgm WHERE id=?', id);
    for (const m of L) { const h = await this.bot(m.bid); if (h) await h.tgApi('deleteMessage', { chat_id: +m.cid, message_id: m.mid }); }
  };
  const mt = API.mktour; API.mktour = async function (u, d) { const r = await mt.call(this, u, d), t = this.tour(r.id), g = grp(this); if (g && au(this).t && t && t.v === 2 && t.vis === 'all' && t.st === 'lobby' && lim(this, u.id)) bg(this, async () => { await this.root().tggTour(t.id, g.cid, 'uz'); this.send(u.id, { e: 'tgau', k: 't' }); }); return r; };
  const tgo = API.tggo; API.tggo = async function (u, d) { const g = grp(this); if (g && this.one('SELECT 1 x FROM tgm WHERE id=? AND cid=?', str(d.id, 12), g.cid)) return { u: g.un ? 'https://t.me/' + g.un : g.link }; return tgo.call(this, u, d); };
  ADM.tgau = { p: 'own', f(d, s) { const c = this.conf(); c.tgau = { ...au(this) }; for (const k of ['r', 't', 'del']) if (k in d) c.tgau[k] = d[k] ? 1 : 0; this.setkv('conf', c); this.log(s.login, 'guruhga avtomatik havola', c.tgau); return c.tgau; } };
  const gs = ADM.tggs.f; ADM.tggs.f = async function (d, s) { return { ...await gs.call(this, d, s), au: au(this) }; };
}
