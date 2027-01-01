/* Qoʻngʻiroq: butun hayoti shu yerda — terish, jiringlash, band, javob, rad, uzilish, qayta ulanish, vaqt cheklovi.
   calls: suhbat → ichidagi odamlar.  cm: suhbat → { by, t, vid, ans, ring:{odam:kalit}, lost:{odam:muddat}, mesh } */
import { str, rid } from './util.js';
const E = (e, n) => { throw { err: e, n }; }, MIN = 6e4;
export const RING = 45e3;                                     // shuncha vaqt jiringlaydi
const GRACE = 20e3, REST = 30 * MIN;                          // GRACE: tarmoq uzilsa kutish; REST: bepul daqiqalar qayta toʻlishi
export function v34Install(Hub, API) {
  const P = Hub.prototype, now = () => Date.now();
  const chatOf = (h, c) => h.one('SELECT * FROM chats WHERE id=?', c), other = (c, id) => c.split(':').find(x => x !== id);

  /* server qayta ishga tushsa: qaytib kelmaganlar GRACE dan keyin chiqariladi */
  P.callBoot = function () {
    this.calls ||= new Map(); this.cm = new Map(this.kv('callm', [])); const T = now(); let w = 0;
    for (const [c, s] of this.calls) { let m = this.cm.get(c); if (!m) this.cm.set(c, m = { by: '', t: T, vid: false, ans: T, ring: {}, lost: {} }); for (const x of s) if (!this.online(x) && !m.lost[x]) { m.lost[x] = T + GRACE; w = 1; } }
    for (const c of [...this.cm.keys()]) if (!this.calls.has(c)) this.cm.delete(c); if (w) { this.keepCalls(); this.wake(T + GRACE + 200); }
  };
  P.keepCalls = function () { this.setkv('calls', [...this.calls || []].map(([c, s]) => [c, [...s]])); this.setkv('callm', [...this.cm || []]); };

  /* kim qoʻngʻiroq qila oladi. Javob berayotgan odamga «kim qoʻngʻiroq qila oladi» sozlamasi taalluqli emas */
  P.callOk = function (u, ch, live) {
    if (ch.k === 'dm') { const o = other(ch.id, u.id); if (this.blk(u.id, o)) E('blok'); if (!live) { const w = this.user(o), cw = w ? JSON.parse(w.d || '{}').callw || 0 : 0; if (cw === 2) E('nocallu'); if (cw === 1 && !this.fr(u.id, o)) E('fronly'); } }
    if (this.conf().nocall || JSON.parse(u.lim || '{}').call > now()) E('nocall');
  };

  /* ---- bepul daqiqalar: faqat suhbat paytida sanaladi, uzib qayta terish hisobni yangilamaydi ---- */
  P.callMax = function () { return (this.conf().callmin || 10) * MIN; };
  P.callLeft = function (c, id) { const x = this.kv('cuse', {})[c + '|' + id]; return this.callMax() - (x && now() - x.t < REST ? x.u : 0); };
  P.callT = function (c, id, off) {
    const T = this.kv('ctime', {}), k = c + '|' + id, t = now();
    if (off) { if (!(k in T)) return 0; const U = this.kv('cuse', {}); for (const q of Object.keys(U)) if (t - U[q].t >= REST) delete U[q]; U[k] = { u: Math.max(0, Math.min(this.callMax(), this.callMax() - (T[k] - t))), t }; delete T[k]; this.setkv('cuse', U); this.setkv('ctime', T); return 0; }
    if (this.user(id)?.vip > t) { if (k in T) { delete T[k]; this.setkv('ctime', T); } return 0; }
    if (!(k in T)) { T[k] = t + this.callLeft(c, id); this.setkv('ctime', T); } this.wake(T[k] + 300); return T[k];
  };
  P.callCut = function (k, r = 'hour') {
    const [c, id] = k.split('|'); if (r === 'hour' && this.user(id)?.vip > now()) { this.callT(c, id); this.send(id, { e: 'callon', chat: c, till: 0, now: now(), t0: this.cm.get(c)?.ans || now() }); return; }
    if (this.calls.get(c)?.has(id)) this.send(id, { e: 'callcut', chat: c, r, n: this.callMax() / MIN }); this.callT(c, id, 1); this.callLeave(c, id, r === 'hour' ? 'lim' : 'admin');
  };

  /* ---- jiringlash ---- */
  const ringMsg = (h, c, m) => { const ch = chatOf(h, c), b = h.user(m.by); return { e: 'ring', chat: c, k: ch.k, uid: m.by, name: ch.k === 'dm' ? b?.nick : ch.name, by: b?.nick, av: b?.av, video: !!m.vid, left: Math.max(0, m.t + RING - now()) }; };
  P.callPush = function (uid, c, m, why) {
    if (!this.pushOn) return 0; const T = this.env.FCM_SA ? this.q('SELECT tok FROM push WHERE uid=?', uid) : [], ch = chatOf(this, c), nm = (ch?.k === 'dm' ? this.user(m.by)?.nick : ch?.name) || '';
    if (why) { if (T.length) this.ctx.waitUntil(this.fcm(T.map(x => ({ tok: x.tok, ttl: '60s', data: { kind: 'callend', chat: c, why, name: nm, lang: this.user(uid)?.lang || 'uz', t: String(m.t) } }))).catch(e => console.error('fcm', e))); return 0; }
    if (!T.length) { if (!this.online(uid)) this.push(uid, 'ring', nm, 'chat-' + c); return 0; }
    this.ctx.waitUntil(this.fcm(T.map(x => ({ tok: x.tok, ttl: '40s', data: { kind: 'call', name: nm, video: m.vid ? '1' : '0', chat: c, go: 'chat-' + c, lang: this.user(uid)?.lang || 'uz', u: uid, k: m.ring[uid] || '', url: this.env.PUBLIC_URL || '', t: String(m.t) } }))).catch(e => console.error('fcm', e))); return 1;
  };
  /* jiringlashni toʻxtatish: ilovada ham, yopiq telefonda ham. why: ans | no | end | miss */
  P.ringOff = function (c, m, L, why) { for (const id of L) { if (!m.ring[id]) continue; delete m.ring[id]; this.send(id, { e: 'ringoff', chat: c, why, n: this.user(m.by)?.nick }); this.callPush(id, c, m, why); } };
  /* ilova hozir ochildi, qoʻngʻiroq esa hali jiringlayapti */
  P.callHi = function (uid, w) { for (const [c, m] of this.cm || []) if (m.ring[uid] && now() - m.t < RING - 2000) try { w.send(JSON.stringify(ringMsg(this, c, m))); } catch { } };

  /* ---- chiqish va tugash ---- */
  P.callEnd = function (c, why) {
    const s = this.calls.get(c), m = this.cm.get(c), ch = chatOf(this, c); if (!s && !m) return;
    if (m) this.ringOff(c, m, Object.keys(m.ring), m.ans ? 'end' : 'miss'); for (const x of s || []) { this.callT(c, x, 1); this.cs?.delete(c + x); this.cst?.delete(c + '|' + x); this.send(x, { e: 'callend', chat: c, r: why }); }
    this.calls.delete(c); this.cm.delete(c); this.keepCalls(); this.calln(ch);
  };
  P.callLeave = function (c, id, why = 'end') {
    const s = this.calls.get(c), m = this.cm.get(c); if (!s?.delete(id)) return; this.callT(c, id, 1); this.cs?.delete(c + id); this.cst?.delete(c + '|' + id); if (m) delete m.lost[id];
    for (const x of s) this.send(x, { e: 'callout', chat: c, id }); const ch = chatOf(this, c); if (!s.size || ch?.k === 'dm') return this.callEnd(c, why); this.keepCalls(); this.calln(ch);
  };
  P.callNo = function (c, u) {
    const m = this.cm?.get(c), s = this.calls?.get(c); if (!m?.ring[u.id]) return {}; this.ringOff(c, m, [u.id], 'no'); for (const x of s || []) this.send(x, { e: 'calldecline', chat: c, by: u.nick });
    if (chatOf(this, c)?.k === 'dm') this.callEnd(c, 'no'); else this.keepCalls(); return {};
  };
  /* yopiq telefondagi «Rad etish»: kalit faqat shu odamga shu qoʻngʻiroq bilan yuborilgan */
  P.callDec = function (b) { const c = str(b.c, 60), id = str(b.u, 40), k = str(b.k, 40), m = this.cm?.get(c), u = this.user(id); if (!u || !k || m?.ring[id] !== k) return { ok: 0 }; this.callNo(c, u); return { ok: 1 }; };
  /* ulanish uzildi: suhbat darrov tugatilmaydi, telefon qaytib kelishi kutiladi */
  P.callLost = function (uid) { let w = 0; for (const [c, s] of this.calls || []) if (s.has(uid)) { const m = this.cm.get(c); if (m) { m.lost[uid] = now() + GRACE; w = 1; } } if (w) { this.keepCalls(); this.wake(now() + GRACE + 200); } };
  P.callTick = function () {
    const T = now(); let n = Infinity;
    for (const [c, m] of [...this.cm || []]) {
      for (const [id, at] of Object.entries(m.lost)) if (at <= T) this.callLeave(c, id, 'net'); else n = Math.min(n, at);
      if (!this.cm.has(c) || !Object.keys(m.ring).length) continue; const end = m.t + RING + 4000; if (end > T) { n = Math.min(n, end); continue; }
      if (!m.ans && chatOf(this, c)?.k === 'dm') this.callEnd(c, 'noans'); else { this.ringOff(c, m, Object.keys(m.ring), 'miss'); this.keepCalls(); }
    } return n;
  };

  /* ---- asosiy buyruq. ans: javob, re: tarmoqdan keyin qaytish, soft: jiringlatmasdan kirish, no: rad, off: chiqish ---- */
  API.call = function (u, d) {
    const c = String(d.chat); if (!this.one('SELECT 1 x FROM mem WHERE chat=? AND uid=? AND role>=0', c, u.id)) E('yoʻq'); if (d.no) return this.callNo(c, u); if (d.off) { this.callLeave(c, u.id); return {}; }
    this.limit('call' + u.id, 60, 6e5); const T = now(), ch = chatOf(this, c), dm = ch.k === 'dm', o = dm && other(c, u.id);
    for (const x of [...this.calls.get(c) || []]) if (!this.online(x) && !(this.cm.get(c)?.lost[x] > T)) this.callLeave(c, x);
    let s = this.calls.get(c), m = this.cm.get(c); const live = !!s?.size, back = live && s.has(u.id); if (!live && (d.ans || d.re || d.soft && dm)) E('callend'); if (d.re && !back) E('callend'); this.callOk(u, ch, live);
    const free = u.vip > T || this.callLeft(c, u.id) > 3000; if (!back && !free) E('calllim', Math.max(1, Math.ceil((REST - (T - this.kv('cuse', {})[c + '|' + u.id].t)) / MIN)));
    const inCall = x => [...this.calls].some(([k, S]) => k !== c && S.has(x)); if (!live && dm && inCall(o)) { this.send(o, { e: 'callmiss', chat: c, n: u.nick }); E('busy'); }
    const sfu = !!this.env.SFU_APP_ID && !dm && !m?.mesh; if (!back && live && s.size >= (sfu ? 30 : 10)) E('full'); for (const [k, S] of [...this.calls]) if (k !== c && S.has(u.id)) this.callLeave(k, u.id);
    if (!live) { this.calls.set(c, s = new Set()); this.cm.set(c, m = { by: u.id, t: T, vid: !!d.video, ans: 0, ring: {}, lost: {} }); }
    const others = [...s].filter(x => x !== u.id); s.add(u.id); delete m.lost[u.id]; this.ringOff(c, m, [u.id], 'ans'); let till = 0, rg;
    if (others.length) { const first = !m.ans; if (first) m.ans = T; till = this.callT(c, u.id); if (first) for (const x of others) this.send(x, { e: 'callon', chat: c, till: this.callT(c, x), now: T, t0: m.ans }); }
    if (!live) for (const p of this.q('SELECT uid FROM mem WHERE chat=? AND role>=0 LIMIT 200', c)) { if (p.uid === u.id) continue; if (!dm && d.soft) { this.send(p.uid, { e: 'vcnote', chat: c, name: ch.name, by: u.nick }); continue; } if (inCall(p.uid)) continue; m.ring[p.uid] = rid(12); const on = this.send(p.uid, ringMsg(this, c, m)) > 0, ps = this.callPush(p.uid, c, m); if (dm) rg = on ? 1 : ps ? 2 : 0; }
    if (Object.keys(m.ring).length) this.wake(m.t + RING + 4200); this.keepCalls(); this.calln(ch); const ou = dm && this.user(o);
    return { till, now: T, t0: m.ans, others, sfu, dm, rg, to: ou ? { id: ou.id, n: ou.nick, a: ou.av } : { n: ch.name }, max: this.callMax() / MIN, peers: Object.fromEntries(others.map(x => [x, { n: this.user(x)?.nick, a: this.user(x)?.av, s: this.cs?.get(c + x) }])) };
  };
  /* media server ishlamasa, hamma toʻgʻridan-toʻgʻri ulanishga oʻtadi. Xatoni serverning oʻzi koʻrgan boʻlishi shart */
  const sf = API.sfu, cs = API.callsfu; API.sfu = async function (u, d) { try { return await sf.call(this, u, d); } catch (e) { if (e?.err === 'sfu' || e?.err === 'nosfu' || !e?.err) (this.sfx ||= new Map()).set(u.id, now()); throw e; } };
  API.callsfu = function (u, d) {
    if (!d.fail) return cs.call(this, u, d); const c = String(d.chat), s = this.calls.get(c), m = this.cm.get(c); if (!s?.has(u.id) || !m) E('yoʻq'); if (m.mesh) return { mesh: 1 }; if (!(now() - (this.sfx?.get(u.id) || 0) < 30000)) E('yoʻq'); if (s.size > 10) E('full');
    m.mesh = 1; this.keepCalls(); for (const x of s) this.send(x, { e: 'callmesh', chat: c, ids: [...s] }); return { mesh: 1 };
  };
}
