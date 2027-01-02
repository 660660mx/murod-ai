/* Bitta stol: lobbi, oʻyin, botlar, chat, ovoz/video uchun ulash. Hamma yurishni server tekshiradi. */
import { smart } from './v23.js';
import { avStep, learn } from './v24.js';
import { DurableObject } from 'cloudflare:workers';
import '../../www/js/engine.js';
import '../../www/js/bot.js';
import '../../www/js/odam.js';
import '../../www/js/catalog.js';
import '../../www/js/book.js';
import '../../www/js/tahlil.js';
import '../../www/js/gap.js';
import { str, int, sha } from './util.js';
const { Game, minPacks } = globalThis.E108, B = globalThis.BOT108, C = globalThis.CAT, GP = globalThis.GAP, AN = globalThis.TAHLIL;
const TURN = 30000, READY = 30000, DEAD = 80000, GONE = 120000, IDLE = 20;   // DEAD: ilova har 25 s da signal beradi; GONE: hamma chiqib ketsa kutish; IDLE: ketma-ket hech kim yurmagan navbatlar
/* egasining odatiy qisqa gaplari va stikerlari: avatar ham shularni ishlatadi. Raqam, havola va uzun gap yigʻilmaydi */
const gapT = (x, o) => { const t = String(o.x).trim(); if (o.k !== 's' && (t.length > 32 || t.length < 2 || /\d{3}|https?:|@|\.\w{2,}/.test(t))) return; const k = (o.k === 's' ? 's:' : 't:') + t, p = x.ph = { ...(x.ph || {}) }; p[k] = (p[k] || 0) + 1; const L = Object.entries(p).sort((a, b) => b[1] - a[1]); if (L.length > 14) x.ph = Object.fromEntries([...L.slice(0, 11), [k, p[k]]]); };
const egaGap = (x, o) => { const L = Object.entries(x?.sty?.ph || {}).filter(z => z[1] > 1); if (!x?.avt || !L.length || Math.random() > .55) return o; let r = Math.random() * L.reduce((a, z) => a + z[1], 0), k = 0; while (k < L.length - 1 && (r -= L[k][1]) > 0) k++; const z = L[k][0]; return { ...o, x: z.slice(2), k: z[0] === 's' ? 's' : 't' }; };
export class Table extends DurableObject {
  constructor(ctx, env) { super(ctx, env); ctx.blockConcurrencyWhile(async () => { this.s = await ctx.storage.get('s') || null; if (this.s?.g) this.g = Game.load(this.s.g); this.lg = await ctx.storage.get('lg') || []; }); }
  hub() { return this.env.HUB.get(this.env.HUB.idFromName('hub')); }
  save() { if (this.lg?.length) this.ctx.storage.put('lg', this.lg); this.s.g = this.g ? this.g.toJSON() : null; return this.ctx.storage.put('s', this.s); }
  size() { const c = this.s.cfg; return c.team ? c.ts * 2 : c.n; }
  /* Hub chaqiradi */
  async open(id, cfg, host, seats) {
    const G0 = await this.hub().gconf(); this.s = { id, cfg, host, turn: G0.turn * 1000, seats: [], st: 'lobby', t: Date.now(), chat: [] }; this.g = null; this.lg = [];
    for (const x of seats || []) this.s.seats.push(this.seat(x));
    if (cfg.lv != null) while (this.s.seats.length < this.size() - 1) this.s.seats.push(C.lvBot(cfg.lv, Math.random, this.s.seats.length)); if (cfg.quick) this.s.fill = Date.now() + G0.wait * 1000; if (cfg.tour) this.s.rd = Date.now() + (this.s.seats.every(x => x.bot || x.ok) ? 1500 : READY);
    await this.plan(); await this.save();
    return true;
  }
  seat(u) { return u.bot ? { ...u } : { uid: u.id, name: u.nick, av: u.av, frame: u.frame, rank: u.rank, wp: u.wp, bit: u.bit, star: u.star, prem: u.prem, emo: u.emo, vip: u.vip, iq: u.iq, ql: u.ql, lim: u.lim, hl: u.hl || 0, pk: u.pk || 0, hx: u.hx || 0, qa: u.qa || 0, away: 0, quit: false, au: u.au, as: u.as ? 2 : 0, ok: !!u.as, u: u.au?.u, ph: u.au?.ph }; }
  async sit(u) {                                  // tekshirilgan oʻyinchi oʻtiradi
    const s = this.s; if (!s) return { err: 'gone' }; const k = s.seats.findIndex(x => x.uid === u.id);
    if (k >= 0) { if (s.seats[k].quit) return { err: 'left' }; return { ok: 1 }; }
    if (s.st !== 'lobby' || s.rd) return { err: 'started' }; if (s.kick?.includes(u.id)) return { err: 'kick' };
    if (s.cfg.lob && s.seats.filter(x => !x.bot).length >= s.cfg.ts) return { err: 'full' };
    if (s.seats.length >= this.size()) { const b = s.seats.findLastIndex(x => x.bot); if (b < 0) return { err: 'full' }; s.seats.splice(b, 1); }
    s.seats.push(this.seat(u)); if (!s.host) s.host = u.id; await this.save(); this.list(); this.push();
    if (s.cfg.now) { s.seats.sort((a, b) => !!a.bot - !!b.bot); while (s.seats.length < this.size()) if (!this.addBot(s.cfg.now)) break; const r = await this.begin(); if (r.err) return { err: r.err === 'few' ? 'gone' : r.err }; } else if (s.cfg.mis && !s.cfg.lob) { this.misFill(); await this.begin(); } else if (s.cfg.lv != null) { s.seats.sort((a, b) => !!a.bot - !!b.bot); await this.begin(); } else if (s.cfg.quick && s.seats.length >= this.size()) await this.begin();
    return { ok: 1 };
  }
  /* missiya stoli: odamlar bitta jamoada, qolgan joylar botlar bilan toʻldiriladi */
  misFill() {
    const s = this.s, m = C.mis(s.cfg.mis), H = s.seats.filter(x => !x.bot); s.seats = []; if (!m.team) s.seats = H; while (s.seats.length < m.n) { if (m.team && s.seats.length % 2 === 0 && H.length) s.seats.push(H.shift()); else this.addBot(m.pct); } if (m.packs) s.cfg.packs = Math.max(s.cfg.packs, m.packs);
  }
  list() { const s = this.s, c = s.cfg; this.hub().room(s.id, s.st === 'done' || !s.seats.some(x => !x.bot && !x.quit) ? null : { id: s.id, st: s.st, n: s.seats.filter(x => !x.quit).length, max: this.size(), who: s.seats.filter(x => !x.bot && !x.quit).map(x => ({ id: x.uid, nick: x.name, as: x.as ? 1 : undefined, mic: !!x.mic, cam: !!x.cam, cl: !!x.cl })), rl: c.rl ? 1 : 0, long: c.long || 0, lv: c.lv, avt: c.avt, wn: this.wn || 0, tour: !!c.tour, mis: c.mis, name: c.name, open: c.open, quick: c.quick, team: c.team, ts: c.ts, deal: c.deal, packs: c.packs, mode: c.mode, stake: c.stake, cur: c.cur, host: s.seats.find(x => x.uid === s.host)?.name, av: s.seats.find(x => x.uid === s.host)?.av }); }
  async fetch(req) {
    if (req.headers.get('upgrade') !== 'websocket') return new Response('ws', { status: 426 });
    const u = await this.hub().who(new URL(req.url).searchParams.get('k')), [c, w] = Object.values(new WebSocketPair());
    this.ctx.acceptWebSocket(w, [u ? u.id : 'x']); 
    const eye = new URL(req.url).searchParams.get('w') === '1' && this.s && !this.s.seats.some(x => x.uid === u?.id), bad = r => { w.send(JSON.stringify({ t: 'bye', r })); w.close(4000, r); return new Response(null, { status: 101, webSocket: c }); };
    if (!u) return bad('auth'); if (!this.s) return bad('gone');
    if (eye) { const s = this.s, W = this.ctx.getWebSockets().filter(o => o.deserializeAttachment()?.w); if (s.st !== 'play' || !this.pubT()) return bad('gone'); if (W.length >= 80) return bad('full'); w.serializeAttachment({ uid: 'w' + u.id, w: 1, t: Date.now() }); w.send(JSON.stringify({ t: 'chat', all: s.chat })); this.wn = W.filter(o => o !== w).length + 1; this.push(false); return new Response(null, { status: 101, webSocket: c }); }
    if (!this.s.seats.some(x => x.uid === u.id) && !this.s.cfg.tour && !await this.hub().canPlay(u.id)) return bad('geo');
    const r = await this.sit(u); if (r.err) return bad(r.err);
    for (const o of this.ctx.getWebSockets(u.id)) if (o !== w) try { o.close(4001, 'boshqa'); } catch { }
    w.serializeAttachment({ uid: u.id, t: Date.now() }); if (this.s.em) { this.s.em = 0; this.s.tk = -1; } const p = this.s.seats.find(x => x.uid === u.id); p.away = 0; if (p.as && this.s.st === 'play') this.asSet(this.s.seats.indexOf(p), 0); p.ip = (await sha('ip' + (req.headers.get('cf-connecting-ip') || ''))).slice(0, 10); if (p.clk) p.cl = true;
    w.send(JSON.stringify({ t: 'chat', all: this.s.chat })); await this.plan(); this.push();
    return new Response(null, { status: 101, webSocket: c });
  }
  /* haqiqatan ulanib turganlar: telefon oʻchib qolsa ulanish «ochiq» koʻrinishi mumkin, shuning uchun oxirgi signal vaqti ham qaraladi */
  live() { const o = new Set(), t = Date.now(); this.up ||= t; for (const w of this.ctx.getWebSockets()) { const a = w.deserializeAttachment(); if (a?.uid && w.readyState === 1 && t - (a.t || this.up) < (+this.env.TB_DEAD || DEAD)) o.add(a.uid); } return o; }
  /* oʻyinda birorta ham odam qolmadimi */
  empty() { const s = this.s; if (s?.st !== 'play' || s.cfg.long) return false; const H = s.seats.filter(x => !x.bot && !x.quit); if (!H.length) return false; const L = this.live(); return !H.some(x => L.has(x.uid) || x.as || this.asAuto(x)); }
  /* tashlab ketilgan stolni yopish: hamma odam boʻlsa pul qaytadi, bot bilan yoki turnirda oʻyin darrov yakunlanadi */
  async abandon() { const s = this.s, c = s.cfg; s.em = 0; if (!c.tour && !c.mis && s.seats.length > 1 && s.seats.every(x => !x.bot && !x.quit)) return this.kill(); for (const x of s.seats) if (!x.bot) x.quit = true; if (this.g.phase === 'roundEnd') this.g.deal(); return this.next(); }
  /* oʻrinbosar avatar: oʻyinchi uzilsa, ketsa yoki oʻzi yoqsa, uning avatari shu joydan davom ettiradi. Missiya (bosqich) stollarida yoʻq */
  asOk(x) { return !!x?.au && !x.bot && !x.quit && !this.s.cfg.mis; }
  asAuto(x) { return this.asOk(x) && x.au.on && !this.s.cfg.long && this.env.AVO !== '0'; }
  asSet(i, v) { const x = this.s.seats[i]; if (x.as === v) return; x.as = v; x.to = 0; x.to0 = 0; if (v) x.asn = 1; this.cast({ t: 'avo', i, k: v }); }
  on() { const o = new Set(); for (const w of this.ctx.getWebSockets()) { const a = w.deserializeAttachment(); if (a && w.readyState === 1) o.add(a.uid); } return o; }
  /* begonalar tomosha qilishi mumkinmi: ochiq stol, tezkor oʻyin, turnir; kamida 2 ta odam */
  pubT() { const s = this.s, c = s.cfg; return !!(c.open || c.quick || c.tour) && !c.mis && s.seats.filter(x => !x.bot).length > 1; }
  push(ev = true) {
    const s = this.s, on = this.on(), c = s.cfg;
    const seats = s.seats.map(x => ({ uid: x.uid, name: x.name, av: x.av, frame: x.frame, prem: x.prem, emo: x.emo, ql: x.ql, sfu: x.cl ? x.sfu : null, rank: x.rank, wp: x.wp, bot: x.bot, soft: x.soft, lv: x.avt ? undefined : x.lv, iq: x.iq, cl: x.cl && (x.bot || on.has(x.uid)), pct: x.pct, rich: x.bot ? x.rich : x.bit, pid: x.pid, g: x.g, avt: x.avt, vx: x.vx, fel: x.fel, ow: x.avt ? x.on : undefined, mem: x.mem, ag: x.ag, vip: x.vip, as: x.as || undefined, asx: this.asOk(x) || undefined, on: x.bot || on.has(x.uid), quit: x.quit, ok: x.bot || !!x.ok, more: x.bot ? undefined : !!x.more, mic: x.mic, cam: x.cam, pk: !x.bot && x.pk > Date.now() && (!this.cash() || !!c.eye && x.hx > Date.now()), hx: !x.bot && this.cash() && x.hx > Date.now() && x.hl > Date.now() })); this.rec();
    for (const w of this.ctx.getWebSockets()) {
      const a = w.deserializeAttachment(); if (!a || w.readyState !== 1) continue; const i = s.seats.findIndex(x => x.uid === a.uid); if (i < 0 && !a.w) continue;
      try { w.send(JSON.stringify({ t: 'v', id: s.id, wt: a.w, wn: this.wn || undefined, end: s.end ? Math.max(0, s.end - Date.now()) : undefined, st: s.st, rw: s.rw || undefined, cfg: c, host: s.host, rd: s.rd ? Math.max(1, s.rd - Date.now()) : 0, mt: s.mt ? Math.max(1, s.mt - Date.now()) : 0, mod: s.mod > Date.now(), me: Math.max(0, i), seats, left: s.due ? Math.max(0, s.due - Date.now()) : 0, fill: s.fill ? Math.max(0, s.fill - Date.now()) : 0, v: this.g ? this.g.view(i) : null, ev: this.g && ev ? this.g.evFor(i) : [], pay: s.pay?.[a.uid], iqd: s.iqd?.[a.uid], h: this.help(i) })); } catch { }
    }
    if (this.g) this.g.ev = [];
  }
  canUnd() { const c = this.s.cfg; return !(c.tour || c.long || c.mis || c.stake && c.cur === 's'); }
  canRw() { const c = this.s.cfg; return !c.stake && !c.tour && !c.mis && !c.long && this.s.seats.filter(x => !x.bot).length === 1; }
  async undo(i) {
    const s = this.s, g = this.g, x = s.seats[i], K = globalThis.BOOK; if (s.st !== 'play' || !g || g.phase !== 'play' || !g.rc || !this.canUnd()) return { err: 'undno' }; const c = await this.hub().undCfg(); if ((x.un || 0) >= c.un) return { err: 'undlim' }; if (this.ub) return { err: 'slow' }; this.ub = 1;
    try { const n = s.seats.length, L = K.steps(g.o, n, g.rc), k = L.findLastIndex(z => z.i === i && z.r === g.round); if (k < 0) return { err: 'undno' }; const r = await this.hub().undPay(x.uid, s.seats.some((y, q) => q !== i && !y.bot && !y.quit)); if (r.err) return r;
      const z = K.back(g.o, n, g.rc, g.tl, L[k].n); if (!z) return { err: 'undno' }; z.p.forEach((q, j) => { for (const f of ['ac', 'an', 'cs', 'bs', 'mm', 'tt', 'wd', 'gv']) if (g.p[j][f] !== undefined) q[f] = g.p[j][f]; }); z.mv = g.mv + 1; this.g = z; x.un = (x.un || 0) + 1; x.star -= r.n; x.lt = x.ld = 0; s.tk = -1; this.cast({ t: 'und', i, n: r.n }); await this.plan(); this.push(); await this.save(); return { ok: 1 };
    } catch (e) { console.error('qaytarish', e.stack || e); return { err: 'server' }; } finally { this.ub = 0; }
  }
  /* pul yoki ⭐ tikilgan oʻyinda pulli ustunlik berilmaydi */
  cash() { const c = this.s.cfg; return !!(c.stake || c.cash || c.mis); }
  help(i) {
    const g = this.g, x = this.s.seats[i], t = Date.now(); if (!g || !x || x.bot || !g.active(i) || !(x.hl > t) || g.phase !== 'play') return undefined; const k = this.cash(), o = { pile: g.pile.map(c => c % 36), cash: k && !(x.hx > t), eye: k ? this.s.cfg.eye ? 1 : 0 : undefined }; if (o.cash || k && !this.s.cfg.eye) return o;
    o.top = g.deck.length ? g.deck[g.deck.length - 1] : null; if (x.pk > t) o.p = g.p.map((q, k) => k === i ? null : q.hand.slice()); return o;
  }
  /* oʻyin daftari: har bir harakat vaqti bilan */
  rec() { if (!this.g?.ev?.length || this.s.seats.filter(x => !x.bot).length < 2 || (this.lg ||= []).length > 6000) return; const t = Date.now() - (this.s.t0 || Date.now()); for (const e of this.g.ev) this.lg.push(e.t === 'deal' ? { ...e, ms: t, top: this.g.pile[0], hands: this.g.p.map(q => q.hand.slice()) } : { ...e, ms: t }); }
  async archive() { const s = this.s, H = s.seats.filter(x => !x.bot); if (H.length < 2 || !this.lg?.length) return; const j = JSON.stringify({ id: s.id, t0: s.t0, t1: Date.now(), cfg: s.cfg, seats: s.seats.map(x => ({ id: x.uid, name: x.name, bot: !!x.bot, pct: x.pct })), score: this.g.score, champion: this.g.result?.champion, pay: s.pay, karta: '0-35: tur=floor(k%36/9) [pika,olma,chir,gisht], daraja=k%9 [6,7,8,9,10,J,Q,K,A]', log: this.lg }), z = await new Response(new Blob([j]).stream().pipeThrough(new CompressionStream('gzip'))).arrayBuffer(); await this.hub().arch(s.id, s.seats.length, JSON.stringify(H.map(x => [x.uid, x.name])), z); this.lg = []; await this.ctx.storage.delete('lg'); }
  cast(o, not) { const x = JSON.stringify(o); for (const w of this.ctx.getWebSockets()) { const a = w.deserializeAttachment(); if (a && a.uid !== not) try { w.send(x); } catch { } } }
  async begin() {
    const s = this.s, c = s.cfg; if (s.st !== 'lobby' || s.seats.length < 2 || (c.team && s.seats.length !== this.size())) return { err: 'few' };
    if (c.stake) { const bad = await this.hub().charge(s.id, c.stake, c.cur, s.seats.filter(x => !x.bot).map(x => x.uid)); if (bad.length) { s.seats = s.seats.filter(x => !bad.includes(x.uid)); for (const b of bad) for (const w of this.ctx.getWebSockets(b)) { w.send(JSON.stringify({ t: 'bye', r: 'money' })); w.close(4000, 'money'); } if (!s.seats.some(x => x.uid === s.host)) s.host = s.seats.find(x => !x.bot)?.uid; await this.save(); this.push(); return { err: 'money' }; } }
    const AV = s.seats.filter(x => x.avt).map(x => x.avt); if (AV.length && c.stake && !await this.hub().avTake(s.id, c.stake, c.cur, AV)) { await this.hub().giveback(s.id, c.stake, c.cur, s.seats.filter(x => !x.bot).map(x => x.uid)); s.st = 'done'; await this.save(); return { err: 'avlim' }; }
    s.rd = 0; const n = s.seats.length; if (c.packs < minPacks(n, c.deal)) c.packs = minPacks(n, c.deal);
    const mk = () => new Game({ deal: c.deal, packs: c.packs, mode: c.mode, teams: c.team ? 2 : 0, rl: c.rl }, s.seats.map(() => ({})));
    this.g = c.lv === 200 && n === 2 ? B.favor(mk, 1) : mk(); this.gm = {}; if (c.long) s.end = Date.now() + c.long * 864e5;
    s.st = 'play'; s.rw = s.uN = 0; s.t0 = Date.now(); s.fill = 0; s.bank = c.stake * n; this.list(); await this.next();
    return { ok: 1 };
  }
  /* Holat oʻzgargach: rejalash, saqlash, yuborish */
  async next() {
    const g = this.g, s = this.s; this.talk();
    if (g.phase === 'over') return this.finish(g.result.champion);
    const see = s.cfg.tour ? null : this.live(); if (g.phase === 'play' && !s.seats.some((x, i) => !x.bot && !x.quit && (g.active(i) || see?.has(x.uid) || s.cfg.long))) {   // odam qolmadi: tez yakunlash
      g.rc = undefined; for (let k = 0; k < 4000 && g.phase !== 'over'; k++) { if (g.phase === 'roundEnd') g.deal(); B.step(g, g.turn, .4, 0, 1); g.ev = []; }
      return this.finish(g.phase === 'over' ? g.result.champion : g.p[g.turn].unit);
    }
    await this.plan(); this.push(); await this.save(); if (s.cfg.long && g.phase === 'play') this.nudge();
  }
  /* uzoq oʻyin: navbati kelgan, lekin hozir yoʻq odamga bildirishnoma */
  nudge() { const s = this.s, x = s.seats[this.g.turn]; if (!x || x.bot || x.quit || s.nd === this.g.turn + 1) return; s.nd = this.g.turn + 1; this.ctx.waitUntil(this.hub().turnNote(x.uid, s.id, s.cfg.name, this.on().has(x.uid)).catch(e => console.error('navbat', e))); }
  /* botlar vaziyatga qarab gapiradi */
  talk() { const s = this.s, g = this.g; if (!g?.ev?.length || s.cfg.nochat || !s.seats.some(x => x.bot)) return; for (const o of GP.react(g.ev, g, s.seats, this.gm ||= {}, Date.now())) this.botSay(egaGap(s.seats[o.i], o)); }
  botSay(o) { if (!o) return; const id = this.s.id; this.ctx.waitUntil(new Promise(r => setTimeout(r, o.d)).then(() => { const s = this.s; if (!s || s.id !== id || !s.seats[o.i]?.bot) return; const m = { i: o.i, n: s.seats[o.i].name, x: o.x, k: o.k }; s.chat = [...s.chat, m].slice(-40); this.cast({ t: 'chat', one: m }); })); }
  autoSeat(x) { return x.bot || x.quit || !!x.as; }
  async plan() {
    const s = this.s, g = this.g; if (!s) return; let d = 0;
    if (s.st === 'play') {
      if (this.empty()) { s.em ||= Date.now(); d = Math.max(200, s.em + (+this.env.TB_GONE || GONE) - Date.now()); }   // hech kim yoʻq: navbat toʻxtaydi, bitta tekshiruv qoladi
      else if (g.phase === 'roundEnd') d = s.cfg.long ? 20000 : 7000;
      else { const x = s.seats[g.turn], big = g.nActive > 8; if (this.autoSeat(x)) { d = ((x.avt ? x.sty?.ms : x.as ? x.au?.ms : 0) ? Math.max(.5, Math.min(1.6, (x.avt ? x.sty.ms : x.au.ms) / 5200)) : globalThis.ODAM.tez(x.pid)) * (x.lv != null || x.as ? Math.max(900, 2600 - (x.lv ?? x.au?.lv ?? 100) * 6 + Math.random() * 1400) : x.soft ? B.pace(g, g.turn, x.iq) / (g.nActive > 5 ? 3 : 1) : big ? 450 : 1650 - (x.iq || 100) * 6 + Math.random() * 500); const u = g.unsaid; if (s.lb === g.turn) d = Math.min(d, 650 + Math.random() * 350); s.lb = g.turn; if (u !== null && !this.autoSeat(s.seats[u])) d = Math.max(d, 2600); if (s.seats.some(y => y.as) && !this.live().size) d = Math.min(d, 420); /* hech kim koʻrmayapti: avatarlar tez oʻynaydi */ } else { s.lb = -1; if (s.tk !== g.mv) { s.tk = g.mv; s.tS = Date.now(); s.rp = null; } d = s.cfg.long ? Math.max(1000, s.end - Date.now()) : Math.max(50, (s.rp ? 6e4 : 0) + s.tS + (x.away ? this.asAuto(x) ? 5000 : 10000 : s.turn || TURN) - Date.now()); } }
    } else if (s.st === 'lobby') d = s.rd ? Math.max(100, s.rd - Date.now()) : s.fill ? Math.max(200, s.fill - Date.now()) : s.cfg.long ? 864e5 : 20 * 6e4; else d = s.mt ? Math.max(100, s.mt - Date.now()) : 10 * 6e4;
    s.due = Date.now() + d; await this.ctx.storage.setAlarm(s.due);
  }
  async alarm() {
    const s = this.s, g = this.g; if (!s) return;
    if (s.st === 'done') { if (s.mt) { if (Date.now() < s.mt - 60) return this.plan(); return this.restart(true); } const L = this.live(); if (Date.now() - (s.dn || 0) < 72e5 && s.seats.filter(x => x.cl && L.has(x.uid)).length > 1) return this.plan(); for (const w of this.ctx.getWebSockets()) w.close(4000, 'done'); await this.ctx.storage.deleteAll(); this.s = this.g = null; return; }
    if (s.st === 'lobby') {
      if (s.rd) { if (Date.now() < s.rd - 60) return this.plan(); const r = await this.begin(); if (r.ok) return; s.rd = 0; if (s.cfg.tour) return this.kill(); this.push(); await this.plan(); return this.save(); }
      if (s.fill) { while (s.seats.length < this.size()) if (!this.addSoft()) break; s.cfg.comp = 1; await this.begin(); return; }
      s.st = 'done'; this.list(); this.cast({ t: 'bye', r: 'gone' }); return this.plan();
    }
    if (Date.now() < s.due - 60) return this.ctx.storage.setAlarm(s.due);
    if (this.empty()) {
      if (s.em && Date.now() - s.em >= (+this.env.TB_GONE || GONE) - 100) return this.abandon();
      if (!s.em) { s.em = Date.now(); for (const x of s.seats) if (!x.bot && !x.quit) { x.away = 1; x.mic = x.cam = x.cl = false; x.sfu = null; } for (const w of this.ctx.getWebSockets()) try { w.close(4002, 'jim'); } catch { } this.list(); } await this.plan(); return this.save();
    }
    if (s.em) { s.em = 0; s.tk = -1; await this.plan(); return this.save(); }
    if (s.cfg.long && s.end && Date.now() >= s.end - 500) return this.longEnd(); if (g.phase === 'roundEnd') { g.deal(); return this.next(); } if (!s.seats[g.turn].bot) s.seats[g.turn].lt = Date.now();
    const i = g.turn, x = s.seats[i];
    if (s.cfg.long && !this.autoSeat(x)) return this.plan();
    if (!this.autoSeat(x) && this.asAuto(x) && (x.away || !this.on().has(x.uid) || (x.to = (x.to || 0) + 1) >= 2)) this.asSet(i, 1);
    if (x.as && !x.quit) { avStep(g, i, { lv: x.au?.lv ?? x.iq ?? 100, u: x.u }); s.idl = 0; } else if (x.avt) avStep(g, i, x); else if (x.lv != null && !x.quit) B.stepL(g, i, x.lv); else if (x.soft) B.casual(g, i, x.k); else if (this.autoSeat(x)) B.step(g, i, x.bot ? x.pct / 100 : .5, 1e9, g.nActive > 5 ? 70 : 140); else { if (!this.on().has(x.uid)) x.away = 1; g.timeout(i); if ((s.idl = (s.idl || 0) + 1) >= (+this.env.TB_IDLE || IDLE)) { s.idl = 0; return this.abandon(); } }   // 30 soniya tugadi: navbat oʻtadi
    await this.next();
  }
  addSoft() { const s = this.s; if (s.cfg.cur === 's') return false; const used = new Set(s.seats.map(x => x.name)); let x, t = 0; do x = C.soft(Math.floor(Math.random() * 100), Math.random); while (used.has(x.name) && ++t < 60); s.seats.push(x); return true; }
  addBot(pct) { const s = this.s; if (s.cfg.cur === 's') return false; const used = new Set(s.seats.map(x => x.pid)); let k = Math.floor(Math.random() * 100), t = 0, x; const p = pct ?? (s.cfg.level && s.cfg.level !== 'mix' ? +s.cfg.level : C.mixPct(Math.random)); do x = C.bot(k++, p, Math.random); while (used.has(x.pid) && ++t < 100); if (t >= 100) x = C.bot(100 + s.seats.length, p, Math.random); s.seats.push(x); return true; }
  /* muddat tugadi, oʻyin tugamadi: yurishlari aniqroq tomon yutadi; teng boʻlsa ochkosi kam tomon */
  async longEnd() { const g = this.g, s = this.s, U = g.score.length, V = Array(U).fill(0).map(() => []); try { g.result = { champion: 0 }; const x = globalThis.BOOK.line(g, s.seats, { src: 's' }), r = x && AN.analyze(x, g.tl); for (const p of r?.P || []) if (p.A != null) V[p.u].push(p.A); } catch (e) { console.error('muddat', e); } g.result = null; const L = [...Array(U).keys()].filter(u => !g.out[u]).map(u => ({ u, a: V[u].length ? V[u].reduce((a, b) => a + b, 0) / V[u].length : 0, s: g.score[u] + g.p.filter(q => q.unit === u).reduce((a, q) => a + g.sum(q.hand), 0) })).sort((a, b) => b.a - a.a || a.s - b.s); s.lw = { u: L[0].u, a: L.map(z => [z.u, Math.round(z.a * 10) / 10]) }; return this.finish(L[0].u); }
  async finish(unit) {
    const s = this.s, g = this.g, c = s.cfg; s.st = 'done'; s.pay = {}; s.iqd = {}; s.dn = Date.now(); s.mt = 0; for (const x of s.seats) x.more = false;
    for (const x of s.seats) x.un = 0; if (this.canRw() && g.rc) s.rcx = { o: g.o, n: s.seats.length, rc: g.rc, tl: g.tl };
    const U = g.score.length, share = c.team ? s.seats.length / 2 : 1, qs = g.result && g.result.card !== null && g.result.card % 36 === 6 ? g.result.winner : -1, ms = Date.now() - s.t0;
    const bots = s.seats.filter(x => x.bot).length, res = s.seats.map((x, i) => x.bot ? null : { uid: x.uid, w: g.p[i].unit === unit && !x.quit ? 1 : 0, qs: qs === i ? 1 : 0, sg: x.sg, u: x.ul ? x.u : undefined, ph: x.ph, as: x.asn ? 1 : 0 }).filter(Boolean); const avs = s.seats.map((x, i) => x.avt && { id: x.avt, w: g.p[i].unit === unit ? 1 : 0 }).filter(Boolean); for (const x of s.seats) { delete x.sg; x.ul = 0; x.asn = 0; }
    if (!g.result) g.result = { winner: g.p.findIndex(q => q.unit === unit), unit, card: null, add: Array(U).fill(0), before: g.score.slice(), note: Array(U).fill(null), wasOut: g.out.slice(), over: true, champion: unit };
    g.phase = 'over'; g.result.over = true; g.result.champion = unit;
    /* IQ: hamma yurishlar sifati boʻyicha. Pullik maslahat ishlagan oʻyin hisoblanmaydi */
    for (const r of res) { const i = s.seats.findIndex(x => x.uid === r.uid), x = s.seats[i], q = g.p[i]; if (x.hl > s.t0 && (!this.cash() || x.hx > s.t0)) continue; const foes = s.seats.filter((y, k) => g.p[k].unit !== q.unit).map(y => y.iq || 100), a = x.iq || 100, b = s.rw ? a : C.iqNext(a, q, { win: r.w, foes, n: U, prev: x.qa, mis: c.mis && r.w }); r.iqs = C.iqScore(q, { win: r.w, foes, iq: a }) || 0; if (r.iqs) x.qa = x.qa > 0 ? x.qa * .75 + r.iqs * .25 : r.iqs; r.iq = Math.round((b - a) * 10) / 10; if (r.iq) { s.iqd[x.uid] = r.iq; x.iq = b; } }
    s.pay = await this.hub().finish({ rw: s.rw ? 1 : 0, tid: s.id, res, avs, n: s.seats.length, units: U, ms, stake: c.stake, cur: c.cur, each: Math.floor(s.bank / share), bots, team: c.team, tour: c.tour, unit, rank: this.places(), mis: c.mis ? { L: c.mis, ok: C.misOk(c.mis, g, s.seats.findIndex(x => !x.bot)) } : null });
    await this.after(unit).catch(e => console.error('daftar', e)); this.list(); await this.plan(); this.push(); await this.report(unit).catch(e => console.error('tahlil', e)); await this.archive().catch(e => console.error('arxiv', e)); await this.save();
  }
  /* oʻyin tugagach toʻliq hisobot: hamma koʻradi, oxirgi oʻyinlar roʻyxatiga tushadi */
  async report(unit) {
    const s = this.s, g = this.g, c = s.cfg, x = globalThis.BOOK.line(g, s.seats, { src: 's' }) || s.xl; if (!x) return; const r = AN.analyze(x, g.tl); if (!r) return; const { M, ...R } = r; R.key = M[r.key] || null; R.long = s.lw; R.q = s.seats.map((_, i) => M.filter(m => m.i === i && m.q).map(m => m.q));
    const st = s.seats.map(y => ({ id: y.bot ? undefined : y.uid, name: y.name, av: y.av, bot: y.bot ? 1 : 0, lv: y.lv, iq: Math.round(y.iq || 100), quit: y.quit ? 1 : 0 })); s.an = { id: s.id + s.t0.toString(36), r: R, x, tl: g.tl, s: st }; this.cast({ t: 'an', an: s.an, rw: s.rw ? 1 : 0 }); if (!s.rw) await this.hub().ana({ ...s.an, k: c.mis ? 'mis' : c.tour ? c.tour.c ? 'champ' : 'tour' : c.long ? 'long' : c.lv != null ? 'bot' : c.quick ? 'quick' : 'room', n: s.seats.length, tm: c.team ? c.ts : 0, pub: this.pubT() ? 1 : 0, w: unit, nm: c.tour ? c.name : '', rl: c.rl ? 1 : 0, lv: c.lv, hx: s.seats.map(y => !y.bot && y.hl > s.t0 && (!this.cash() || y.hx > s.t0) ? 1 : 0), ct: g.p.map(q => q.ct || []) });
  }
  /* daftarga yozish va yon bosganni sezish */
  async after(unit) {
    const s = this.s, g = this.g, c = s.cfg, h = this.hub(), n = s.seats.length, K = globalThis.BOOK; if (g.rc) { const x = K.line(g, s.seats, { src: 's', quit: s.seats.some(y => y.quit) }); if (x) await h.book(K.kind(!!c.team, n / 2, n), x); }
    const H = s.seats.map((x, i) => ({ x, i, q: g.p[i] })).filter(o => !o.x.bot), L = []; for (const o of H) { const Q = { gv: o.q.gv, ac: o.q.ac, an: o.q.an, wd: o.q.wd, fl: o.q.fl, ms: o.q.ms }; for (const w of H) if (w !== o && w.q.unit !== o.q.unit && o.q.unit !== unit && (w.q.unit === unit || o.q.gv?.[w.i])) { L.push({ a: o.x.uid, b: w.x.uid, j: w.i, q: Q, quit: o.x.quit ? 1 : 0, stake: c.stake || 0, same: o.x.ip && o.x.ip === w.x.ip ? 1 : 0, g: s.id }); } if (o.q.an) await h.accAdd(o.x.uid, o.q.ac || 0, o.q.an); }
    if (L.length && L.length < 200) await h.susp(L);
  }
  /* shu stolning oʻzida yana oʻynash: hamma rozi boʻlsa darrov, boʻlmasa 20 soniyadan keyin rozi boʻlganlar bilan. Suhbat uzilmaydi */
  async restart(late) {
    const s = this.s, c = s.cfg, L = this.on(), H = s.seats.filter(x => !x.bot && !x.quit && L.has(x.uid)); for (const x of H) if (x.more && !await this.hub().canPlay(x.uid)) x.more = false; const Y = H.filter(x => x.more); if (!Y.length) { s.mt = 0; return this.plan(); } if (!late && Y.length < H.length) return;
    const bots = s.seats.filter(x => x.bot), was = s.seats.length, keep = s.seats.filter(x => x.bot || Y.includes(x)), min = c.team ? this.size() : 2;
    if (keep.length < min && c.cur !== 's' && (c.team || bots.length)) { const old = s.seats; s.seats = keep; while (s.seats.length < min && this.addSoft()); if (s.seats.length < min) s.seats = old; else c.comp = 1; } else if (keep.length >= min) s.seats = keep;
    if (s.seats.length < min || s.seats.some(x => !x.bot && !Y.includes(x))) { s.mt = 0; for (const x of s.seats) x.more = false; this.cast({ t: 'mno' }); this.push(false); await this.plan(); return this.save(); }
    if (!s.seats.some(x => x.uid === s.host)) s.host = Y[0].uid; for (const x of s.seats) if (!x.bot) { if (c.cur !== 's') x.bit += (s.pay?.[x.uid] || 0) - (c.stake || 0); else x.star += (s.pay?.[x.uid] || 0) - (c.stake || 0); x.more = false; x.away = 0; x.as = 0; x.to = 0; x.ok = true; x.lt = x.et = x.ld = 0; }
    if (s.seats.length !== was && !c.team) c.n = Math.max(2, s.seats.length); for (const w of this.ctx.getWebSockets()) { const a = w.deserializeAttachment(); if (a?.uid && !s.seats.some(x => x.uid === a.uid)) { try { w.send('{"t":"bye","r":"started"}'); w.close(4000, 'started'); } catch { } } }
    s.mt = 0; s.st = 'lobby'; s.pay = s.an = s.lw = s.rp = null; s.rpu = {}; s.end = 0; s.idl = s.em = 0; s.tk = -1; this.g = null; this.lg = []; const r = await this.begin(); if (r.err) { s.st = 'done'; this.cast({ t: 'bye', r: r.err === 'money' ? 'money' : 'gone' }); await this.plan(); await this.save(); }
  }
  /* oʻrinlar: gʻolib, keyin eng kam ochko (yoki eng oxirgi chiqqan) */
  places() { const g = this.g, r = g.result, U = g.score.length, w = r.champion, L = [...Array(U).keys()].filter(u => u !== w), single = g.o.mode === 'single', left = u => g.p.every((q, i) => q.unit !== u || this.s.seats[i].quit); return [w, ...L.sort((a, b) => left(a) - left(b) || (single ? r.add[a] - r.add[b] : r.wasOut[a] - r.wasOut[b] || g.score[a] - g.score[b]))]; }
  async webSocketMessage(w, m) { try { return await this.msg(w, m); } catch (e) { console.error('stol', e.stack || e); } }
  async msg(w, m) {
    const a = w.deserializeAttachment(), s = this.s; if (a?.w) { if (m === '{"a":"ping"}') w.send('{"t":"pong"}'); return; } if (!a || !s || typeof m !== 'string' || m.length > 20000) return; let d; try { d = JSON.parse(m); } catch { return; }
    const i = s.seats.findIndex(x => x.uid === a.uid); if (i < 0) return; const me = s.seats[i], g = this.g, host = s.host === a.uid;
    if (Date.now() - (a.t || 0) > 5000) { a.t = Date.now(); w.serializeAttachment(a); } if (d.a === 'ping') { if (s.em) { s.em = 0; s.tk = -1; await this.plan(); } return w.send('{"t":"pong"}'); }
    if (d.a === 'rtc' && d.to === 'adm') { if (this.aq && this.aq.length < 400) this.aq.push({ from: a.uid, d: d.d }); return; }
    /* hammaga yoki bitta odamga gapirish: chiziq chizish uchun */
    if (d.a === 'spk') { const to = int(d.to, -1, 200, -1); if (me.cl) this.cast({ t: 'spk', i, to, on: !!d.on, v: !!d.v }, a.uid); return; }
    /* maslahat: raqib kartasiga qaramaydi, minglab taxminiy oʻyin oʻynab koʻradi */
    if (d.a === 'tip') { if (!g || g.phase !== 'play' || g.turn !== i || !(me.hl > Date.now()) || this.cash() && !(me.hx > Date.now()) || Date.now() - (me.tt || 0) < 900) return; me.tt = Date.now(); const m0 = B.search(g, i, Math.random, 1e9, () => 0, g.nActive > 5 ? 500 : 1600, me.pk > Date.now() && (!this.cash() || !!s.cfg.eye)); return w.send(JSON.stringify({ t: 'tip', a: m0.a, c: m0.c, s: m0.s, v: m0.v, mv: g.mv })); }
    if (d.a === 'rtc') { if (me.cl && s.seats.some(x => x.uid === d.to && x.cl)) for (const o of this.ctx.getWebSockets(d.to)) o.send(JSON.stringify({ t: 'rtc', from: a.uid, d: d.d })); return; }
    /* ovoz va video: faqat rozi boʻlganlar orasida */
    if (d.a === 'ask') { if (Date.now() - (me.at || 0) < 6000) return; me.at = Date.now(); me.cl = me.clk = true; this.cast({ t: 'ask', i, v: !!d.v }, a.uid); return this.push(false); }
    if (d.a === 'ok') { if (d.y) { me.cl = me.clk = true; this.push(false); } else this.cast({ t: 'no', i }, a.uid); return; }
    if (d.a === 'hang') { me.cl = me.clk = me.mic = me.cam = false; me.sfu = null; this.cast({ t: 'hang', i }, a.uid); this.list(); return this.push(false); }
    if (d.a === 'rep') { const x = s.seats[int(d.i, 0, 200, -1)]; if (!x?.uid || x.uid === a.uid || Date.now() - (me.rt || 0) < 5000) return; me.rt = Date.now(); await this.hub().treport(a.uid, x.uid, str(d.why, 300), str(d.med, 40), { stol: s.id, oyinchilar: s.seats.map(y => y.name), kamera: !!x.cam, mikrofon: !!x.mic, chat: s.chat.filter(y => y.k !== 's').slice(-20).map(y => y.n + ': ' + y.x) }); return w.send('{"t":"rep"}'); }
    if (d.a === 'chip') { const k = int(d.i, 0, 200, -1), x = s.seats[k]; if (!x?.bot || s.st !== 'play' || s.cfg.stake || s.cfg.tour || s.cfg.mis || s.cfg.long || s.seats.filter(y => !y.bot && !y.quit).length > 1 || Date.now() - (me.chT || 0) < 3000) return; me.chT = Date.now(); x.lv0 ??= x.lv ?? -1; x.chip = d.k ? 1 : 0; x.lv = d.k ? 180 : x.lv0; if (x.lv < 0) delete x.lv; this.cast({ t: 'chip', i: k, k: d.k ? 'chip' : '' }); return this.save(); }
    if (d.a === 'rx' || d.a === 'gift') { const to = int(d.to, 0, 200, -1), x = s.seats[to]; if (!x || to === i || Date.now() - (me.xt || 0) < 700) return; me.xt = Date.now(); const r = await this.hub().react(a.uid, x.uid || '', d.a, str(d.id, 4)); if (r.err) return w.send(JSON.stringify({ t: 'err', e: r.err })); this.cast({ t: d.a, i, to, id: str(d.id, 4) }); return; }
    if (d.a === 'av') { const L = me.lim || {}, n = Date.now(); me.mic = !!d.mic && !!me.cl && !(L.mic > n); me.cam = !!d.cam && !!me.cl && !(L.cam > n); this.list(); me.sfu = d.sfu && /^[\w-]{8,80}$/.test(d.sfu.s || '') ? { s: d.sfu.s, a: str(d.sfu.a, 40), v: str(d.sfu.v, 40) } : null; return this.push(false); }
    if (d.a === 'chat') { const x = str(d.x, 200); if (!x || Date.now() - (me.ct || 0) < 600 || !(await this.hub().chatOk(a.uid, d.k === 's' ? x : ''))) return; me.ct = Date.now(); const o = { i, n: me.name, x, k: d.k === 's' ? 's' : 't' }; s.chat = [...s.chat, o].slice(-40); gapT(me, o); this.cast({ t: 'chat', one: o }); if (!s.cfg.nochat) { const r = o.k === 's' ? GP.sticker(s.seats, this.gm ||= {}, Date.now()) : GP.reply(x, s.seats, this.gm ||= {}, Date.now()); if (r && o.k !== 's' && smart(x)) this.ctx.waitUntil(this.hub().botTalk(a.uid, x, { n: s.seats[r.i].name, p: s.seats[r.i].pid }, this.g ? `${this.g.nActive} players, you hold ${this.g.p[r.i].hand.length} cards, the player holds ${this.g.p[i]?.hand.length ?? 0}` : '').catch(() => '').then(z => this.botSay(z ? { ...r, k: 't', x: z, d: 300 } : r))); else this.botSay(r); } return; }
    /* qoidani oʻqish: har oʻyinchiga bitta oʻyinda bir marta, 1 daqiqagacha vaqt toʻxtaydi */
    if (d.a === 'rul') { if (s.st !== 'play' || g.phase !== 'play' || g.turn !== i || s.cfg.long) return; if (d.on) { if ((s.rpu ||= {})[a.uid]) return; s.rpu[a.uid] = 1; s.rp = Date.now(); } else if (s.rp) { s.tS += Math.min(6e4, Date.now() - s.rp); s.rp = null; } else return; await this.plan(); this.push(false); return this.save(); }
    /* yurishni qaytarish: oʻzining oxirgi qarori oldiga (raqib yurgan boʻlsa ham) */
    /* botlar majburan rozi; tirik raqib boʻlsa avval undan soʻraladi (20 soniya) */
    if (d.a === 'und') { const H = s.seats.map((y, k) => k).filter(k => k !== i && !s.seats[k].bot && !s.seats[k].quit && !this.g?.p[k]?.out), on = this.on(); if (H.length && s.st === 'play' && this.canUnd()) { if (this.uq?.t > Date.now()) return w.send(JSON.stringify({ t: 'err', e: 'slow' })); if (!H.some(k => on.has(s.seats[k].uid))) return w.send(JSON.stringify({ t: 'unr', y: 0 })); this.uq = { i, need: H.filter(k => on.has(s.seats[k].uid)), t: Date.now() + 2e4 }; for (const k of this.uq.need) for (const o of this.ctx.getWebSockets(s.seats[k].uid)) o.send(JSON.stringify({ t: 'unq', i })); return; } }
    if (d.a === 'unr') { const q = this.uq; if (!q || q.t < Date.now() || !q.need.includes(i)) return; const W = this.ctx.getWebSockets(s.seats[q.i].uid); if (!d.y) { this.uq = null; for (const o of W) o.send(JSON.stringify({ t: 'unr', y: 0, i })); return; } q.need = q.need.filter(k => k !== i); if (q.need.length) return; this.uq = null; const r = await this.undo(q.i); if (r.err) for (const o of W) o.send(JSON.stringify({ t: 'err', e: r.err, n: r.n })); return; }
    if (d.a === 'und') { const r = await this.undo(i); if (r.err) w.send(JSON.stringify({ t: 'err', e: r.err, n: r.n })); return; }
    /* botga yutqazgan oʻyinni istalgan joyidan davom ettirish */
    if (d.a === 'rw') { if (s.st !== 'done' || !this.canRw() || !s.rcx) return w.send(JSON.stringify({ t: 'err', e: 'undno' })); const x = s.rcx, z = globalThis.BOOK.back(x.o, x.n, x.rc, x.tl, int(d.n, 0, 1e5, 0)); if (!z) return; this.g = z; s.st = 'play'; s.rw = 1; s.mt = 0; s.pay = s.an = s.iqd = null; s.t0 = Date.now(); s.tk = -1; me.away = 0; this.gm = {}; this.list(); await this.plan(); this.push(); return this.save(); }
    if (s.st === 'lobby') {
      if (d.a === 'ready' && s.rd) { me.ok = true; if (s.seats.every(x => x.bot || x.ok)) { const r = await this.begin(); if (r.ok) return; } this.push(); return this.save(); }
      if (d.a === 'leave' && s.rd && s.cfg.tour) { me.quit = me.ok = true; w.close(4000, 'leave'); this.push(); return this.save(); }
      if (d.a === 'leave') { s.seats.splice(i, 1); if (host) s.host = s.seats.find(x => !x.bot)?.uid || null; w.close(4000, 'leave'); if (!s.host) s.st = 'done'; this.list(); this.push(); await this.plan(); return this.save(); }
      if (!host || s.rd) return;
      if (s.cfg.lob && ['bot', 'fill', 'swap'].includes(d.a)) return; if (d.a === 'start' && s.cfg.lob) this.misFill();
      if (d.a === 'bot' && s.seats.length < this.size()) d.soft ? this.addSoft() : this.addBot(d.pct ? int(d.pct, 1, 100) : null);
      else if (d.a === 'ava') { if (s.cfg.stake) return w.send('{"t":"err","e":"avstk"}'); if (s.seats.length >= this.size() || s.seats.some(x => x.avt === d.id)) return; const x = await this.hub().avAdd(a.uid, String(d.id)); if (!x) return w.send('{"t":"err","e":"yoʻq"}'); s.seats.push(x); }
      else if (d.a === 'fill') { while (s.seats.length < this.size()) if (!(d.soft ? this.addSoft() : this.addBot(d.pct ? int(d.pct, 1, 100) : null))) break; }
      else if (d.a === 'kick' && s.seats[d.i] && d.i !== i) { const [x] = s.seats.splice(d.i, 1); if (!x.bot) { (s.kick ||= []).push(x.uid); for (const o of this.ctx.getWebSockets(x.uid)) { o.send('{"t":"bye","r":"kick"}'); o.close(4000, 'kick'); } } }
      else if (d.a === 'swap' && s.seats[d.i] && s.seats[d.j]) [s.seats[d.i], s.seats[d.j]] = [s.seats[d.j], s.seats[d.i]];
      else if (d.a === 'start') { if (s.seats.length < 2) return w.send('{"t":"err","e":"few"}'); if (!s.cfg.long && s.seats.filter(x => !x.bot).length > 1) { s.rd = Date.now() + READY; for (const x of s.seats) x.ok = false; me.ok = true; this.list(); this.push(); await this.plan(); return this.save(); } const r = await this.begin(); if (r.err) w.send(JSON.stringify({ t: 'err', e: r.err })); return; }
      this.list(); this.push(); return this.save();
    }
    if (s.st === 'done') { if (d.a === 'more' && !me.more && !s.cfg.tour && !s.cfg.mis) { me.more = true; s.mt ||= Date.now() + 20000; await this.plan(); this.push(false); await this.save(); return this.restart(false); } if (d.a === 'leave') { me.quit = true; w.close(4000, 'leave'); } return; }
    if (s.st !== 'play') return;
    if (d.a === 'avo') { if (!this.asOk(me)) return w.send('{"t":"err","e":"undno"}'); this.asSet(i, d.on ? 2 : 0); s.tk = -1; await this.plan(); this.push(false); return this.save(); }
    /* chiqdi, oʻrniga avatari qoladi: oʻyin taslim hisoblanmaydi, natija oʻziniki */
    if (d.a === 'leave' && d.av && this.asOk(me) && g.active(i)) { this.asSet(i, 2); w.close(4000, 'leave'); this.list(); await this.plan(); this.push(); return this.save(); }
    if (d.a === 'leave') { me.quit = true; w.close(4000, 'leave'); if (!g.active(i)) { if (!s.seats.some(x => !x.bot && !x.quit)) return this.next(); return this.save(); } const left = [...new Set(s.seats.map((x, k) => x.quit || !g.active(k) ? -1 : g.p[k].unit))].filter(x => x >= 0); if (left.length === 1) return this.finish(left[0]); if (g.phase === 'play' && g.turn === i) return this.next(); if (!s.seats.some(x => !x.bot && !x.quit)) return this.next(); this.push(); return this.save(); }
    if (me.away) me.away = 0;
    if (g.phase !== 'play') return;
    if (d.a === 'say') { g.say(i); this.push(); return this.save(); }
    if (!['play', 'draw', 'pass'].includes(d.a)) return; s.idl = 0; me.to = 0; if (me.as) this.asSet(i, 0); const now = Date.now(), my = g.turn === i;
    if (!my) { if (now - (me.lt || 0) < 700 || (d.m && now - (me.lt || 0) < 3000) || now - (me.et || 0) < 700) return this.push(); me.et = now; g.act(i, d.a, int(d.c, 0, 36 * 60, -1)); this.push(); return this.save(); }
    if (d.a === 'draw' && !g.cover && now - (me.ld || 0) < 700) return; if (d.a === 'draw') me.ld = now;
    let r; const c = int(d.c, 0, 36 * 60, -1);
    learn(g, i, me, d.a, c, s.tk === g.mv ? now - s.tS : 0); B.grade(g, i, d.a, c, d.s == null ? undefined : int(d.s, 0, 3), s.tk === g.mv ? now - s.tS : 0); g.tq = s.tk === g.mv ? now - s.tS : 0; r = g.act(i, d.a, c, d.s == null ? undefined : int(d.s, 0, 3)); if (g.turn !== i) { me.lt = now; me.ld = 0; }
    if (r.err && !['illegal', 'unsaid'].includes(r.err)) return this.push();
    await this.next();
  }
  async webSocketClose(w) {
    const a = w.deserializeAttachment(), s = this.s; if (!a || !s) return; if (a.w) { this.wn = this.ctx.getWebSockets().filter(o => o !== w && o.readyState === 1 && o.deserializeAttachment()?.w).length; return this.push(false); } const i = s.seats.findIndex(x => x.uid === a.uid); if (i < 0 || this.ctx.getWebSockets(a.uid).some(o => o !== w && o.readyState === 1)) return;
    s.seats[i].mic = s.seats[i].cam = s.seats[i].cl = false; s.seats[i].sfu = null; if (s.st === 'play' && !s.seats[i].quit) s.seats[i].away = 1;
    if (s.st === 'lobby' && s.cfg.quick) { s.seats.splice(i, 1); if (!s.seats.some(x => !x.bot)) s.st = 'done'; this.list(); await this.plan(); await this.save(); }
    if (s.st === 'done' && s.mt) { s.seats[i].more = false; await this.restart(false); }
    this.push(); if (s.st === 'play' && !s.em && this.empty()) { this.list(); await this.plan(); await this.save(); } else if (s.st === 'play' && this.asAuto(s.seats[i]) && this.g?.turn === i) { await this.plan(); await this.save(); }
  }
  /* Moderator: ochiq kuzatuv (oʻyinchilarga koʻrinib turadi) va cheklash */
  async asig(o) { if (o.off) { this.aq = null; this.cast({ t: 'hangadm' }); return { q: [] }; } this.aq ||= []; for (const x of o.out || []) for (const w of this.ctx.getWebSockets(String(x.to))) w.send(JSON.stringify({ t: 'rtc', from: 'adm', nick: '🛡 Administrator', d: x.d })); const q = this.aq; this.aq = []; return { q, in: this.s ? this.s.seats.filter(x => x.cl && !x.bot).map(x => x.uid) : [] }; }
  async look() { const s = this.s; if (!s) return null; const was = s.mod > Date.now(); s.mod = Date.now() + 15000; if (!was) { this.cast({ t: 'mod' }); this.push(false); } return { id: s.id, st: s.st, cfg: s.cfg, chat: s.chat, seats: s.seats.map(x => ({ id: x.uid, name: x.name, av: x.av, bot: !!x.bot, mic: !!x.mic, cam: !!x.cam, quit: !!x.quit })), turn: this.g?.turn, n: this.g?.p.map(q => q.hand.length), top: this.g?.pile.at(-1) ?? null, wild: this.g?.wild ?? null, score: this.g?.score, unit: this.g?.p.map(q => q.unit), ev: (this.lg || []).filter(e => e.t !== 'deal').slice(-12), cl: s.seats.filter(x => x.cl && !x.bot).map(x => x.uid) }; }
  async rule(uid, o) { const s = this.s, i = s?.seats.findIndex(x => x.uid === uid) ?? -1; if (i < 0) return; const x = s.seats[i]; if (o.hl != null) { x.hl = o.hl; x.pk = o.pk; if (o.hx != null) x.hx = o.hx; this.push(false); } if (o.lim) { x.lim = o.lim; const n = Date.now(), c = o.lim.cam > n, m = o.lim.mic > n; if (c) x.cam = false; if (m) x.mic = false; for (const w of this.ctx.getWebSockets(uid)) w.send(JSON.stringify({ t: 'lim', cam: c, mic: m })); this.list(); this.push(false); } if (o.ban) for (const w of this.ctx.getWebSockets(uid)) { try { w.send('{"t":"bye","r":"ban"}'); if (s.st === 'play') await this.msg(w, '{"a":"leave"}'); w.close(4000, 'ban'); } catch (e) { console.error('ban', e); } } await this.save(); }
  async kill() { const s = this.s; if (!s || s.st === 'done') return; if (s.st === 'play' && s.cfg.stake) await this.hub().giveback(s.id, s.cfg.stake, s.cfg.cur, s.seats.filter(x => !x.bot).map(x => x.uid)), await this.hub().avBack(s.cfg.stake, s.cfg.cur, s.seats.filter(x => x.avt).map(x => x.avt)); s.st = 'done'; this.list(); this.cast({ t: 'bye', r: 'gone' }); await this.plan(); await this.save(); }
  async webSocketError(w) { return this.webSocketClose(w); }
}
