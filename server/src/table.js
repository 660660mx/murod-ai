/* Bitta stol: lobbi, oʻyin, botlar, chat, ovoz/video uchun ulash. Hamma yurishni server tekshiradi. */
import { DurableObject } from 'cloudflare:workers';
import '../../www/js/engine.js';
import '../../www/js/bot.js';
import '../../www/js/catalog.js';
import { str, int } from './util.js';
const { Game, minPacks } = globalThis.E108, B = globalThis.BOT108, C = globalThis.CAT;
const TURN = 15000;
export class Table extends DurableObject {
  constructor(ctx, env) { super(ctx, env); ctx.blockConcurrencyWhile(async () => { this.s = await ctx.storage.get('s') || null; if (this.s?.g) this.g = Game.load(this.s.g); }); }
  hub() { return this.env.HUB.get(this.env.HUB.idFromName('hub')); }
  save() { this.s.g = this.g ? this.g.toJSON() : null; return this.ctx.storage.put('s', this.s); }
  size() { const c = this.s.cfg; return c.team ? c.ts * 2 : c.n; }
  /* Hub chaqiradi */
  async open(id, cfg, host, seats) {
    this.s = { id, cfg, host, seats: [], st: 'lobby', t: Date.now(), chat: [] }; this.g = null;
    for (const x of seats || []) this.s.seats.push(this.seat(x));
    if (cfg.quick) this.s.fill = Date.now() + 9000;
    await this.plan(); await this.save();
    if (cfg.tour) await this.begin(); return true;
  }
  seat(u) { return u.bot ? { ...u } : { uid: u.id, name: u.nick, av: u.av, frame: u.frame, rank: u.rank, wp: u.wp, bit: u.bit, star: u.star, prem: u.prem, emo: u.emo, vip: u.vip, away: 0, quit: false }; }
  async sit(u) {                                  // tekshirilgan oʻyinchi oʻtiradi
    const s = this.s; if (!s) return { err: 'gone' }; const k = s.seats.findIndex(x => x.uid === u.id);
    if (k >= 0) { if (s.seats[k].quit) return { err: 'left' }; return { ok: 1 }; }
    if (s.st !== 'lobby') return { err: 'started' }; if (s.kick?.includes(u.id)) return { err: 'kick' };
    if (s.seats.length >= this.size()) { const b = s.seats.findLastIndex(x => x.bot); if (b < 0) return { err: 'full' }; s.seats.splice(b, 1); }
    s.seats.push(this.seat(u)); if (!s.host) s.host = u.id; await this.save(); this.list(); this.push();
    if (s.cfg.quick && s.seats.length >= this.size()) await this.begin();
    return { ok: 1 };
  }
  list() { const s = this.s, c = s.cfg; if (c.tour) return; this.hub().room(s.id, s.st === 'done' || !s.seats.some(x => !x.bot && !x.quit) ? null : { id: s.id, st: s.st, n: s.seats.filter(x => !x.quit).length, max: this.size(), name: c.name, open: c.open, quick: c.quick, team: c.team, ts: c.ts, deal: c.deal, packs: c.packs, mode: c.mode, stake: c.stake, cur: c.cur, host: s.seats.find(x => x.uid === s.host)?.name, av: s.seats.find(x => x.uid === s.host)?.av }); }
  async fetch(req) {
    if (req.headers.get('upgrade') !== 'websocket') return new Response('ws', { status: 426 });
    const u = await this.hub().who(new URL(req.url).searchParams.get('k')), [c, w] = Object.values(new WebSocketPair());
    this.ctx.acceptWebSocket(w, [u ? u.id : 'x']); 
    const bad = r => { w.send(JSON.stringify({ t: 'bye', r })); w.close(4000, r); return new Response(null, { status: 101, webSocket: c }); };
    if (!u) return bad('auth'); if (!this.s) return bad('gone');
    const r = await this.sit(u); if (r.err) return bad(r.err);
    for (const o of this.ctx.getWebSockets(u.id)) if (o !== w) try { o.close(4001, 'boshqa'); } catch { }
    w.serializeAttachment({ uid: u.id }); const p = this.s.seats.find(x => x.uid === u.id); p.away = 0;
    w.send(JSON.stringify({ t: 'chat', all: this.s.chat })); this.push(); await this.plan();
    return new Response(null, { status: 101, webSocket: c });
  }
  on() { const o = new Set(); for (const w of this.ctx.getWebSockets()) { const a = w.deserializeAttachment(); if (a && w.readyState === 1) o.add(a.uid); } return o; }
  push(ev = true) {
    const s = this.s, on = this.on(), c = s.cfg;
    const seats = s.seats.map(x => ({ uid: x.uid, name: x.name, av: x.av, frame: x.frame, prem: x.prem, emo: x.emo, sfu: x.sfu, rank: x.rank, wp: x.wp, bot: x.bot, pct: x.pct, rich: x.bot ? x.rich : x.bit, vip: x.vip, on: x.bot || on.has(x.uid), quit: x.quit, mic: x.mic, cam: x.cam }));
    for (const w of this.ctx.getWebSockets()) {
      const a = w.deserializeAttachment(); if (!a || w.readyState !== 1) continue; const i = s.seats.findIndex(x => x.uid === a.uid);
      try { w.send(JSON.stringify({ t: 'v', id: s.id, st: s.st, cfg: c, host: s.host, me: i, seats, left: s.due ? Math.max(0, s.due - Date.now()) : 0, fill: s.fill ? Math.max(0, s.fill - Date.now()) : 0, v: this.g ? this.g.view(i) : null, ev: this.g && ev ? this.g.evFor(i) : [], pay: s.pay?.[a.uid] })); } catch { }
    }
    if (this.g) this.g.ev = [];
  }
  cast(o, not) { const x = JSON.stringify(o); for (const w of this.ctx.getWebSockets()) { const a = w.deserializeAttachment(); if (a && a.uid !== not) try { w.send(x); } catch { } } }
  async begin() {
    const s = this.s, c = s.cfg; if (s.st !== 'lobby' || s.seats.length < 2 || (c.team && s.seats.length !== this.size())) return { err: 'few' };
    if (c.stake) { const bad = await this.hub().charge(s.id, c.stake, c.cur, s.seats.filter(x => !x.bot).map(x => x.uid)); if (bad.length) { s.seats = s.seats.filter(x => !bad.includes(x.uid)); for (const b of bad) for (const w of this.ctx.getWebSockets(b)) { w.send(JSON.stringify({ t: 'bye', r: 'money' })); w.close(4000, 'money'); } if (!s.seats.some(x => x.uid === s.host)) s.host = s.seats.find(x => !x.bot)?.uid; await this.save(); this.push(); return { err: 'money' }; } }
    const n = s.seats.length; if (c.packs < minPacks(n, c.deal)) c.packs = minPacks(n, c.deal);
    this.g = new Game({ deal: c.deal, packs: c.packs, mode: c.mode, teams: c.team ? 2 : 0 }, s.seats.map(() => ({})));
    s.st = 'play'; s.t0 = Date.now(); s.fill = 0; s.bank = c.stake * n; this.list(); await this.next();
    return { ok: 1 };
  }
  /* Holat oʻzgargach: rejalash, saqlash, yuborish */
  async next() {
    const g = this.g, s = this.s;
    if (g.phase === 'over') return this.finish(g.result.champion);
    if (g.phase === 'play' && !s.seats.some((x, i) => !x.bot && !x.quit && g.active(i))) {   // odam qolmadi: tez yakunlash
      for (let k = 0; k < 4000 && g.phase !== 'over'; k++) { if (g.phase === 'roundEnd') g.deal(); B.step(g, g.turn, .4, 0, 1); g.ev = []; }
      return this.finish(g.phase === 'over' ? g.result.champion : g.p[g.turn].unit);
    }
    await this.plan(); this.push(); await this.save();
  }
  autoSeat(x) { return x.bot || x.quit; }
  async plan() {
    const s = this.s, g = this.g; if (!s) return; let d = 0;
    if (s.st === 'play') {
      if (g.phase === 'roundEnd') d = 7000;
      else { const x = s.seats[g.turn], big = g.nActive > 8; if (this.autoSeat(x)) { d = big ? 450 : 1000 + Math.random() * 500; const u = g.unsaid; if (u !== null && !this.autoSeat(s.seats[u])) d = Math.max(d, 2600); } else { if (s.tk !== g.mv) { s.tk = g.mv; s.tS = Date.now(); } d = Math.max(50, s.tS + (x.away ? 4000 : TURN) - Date.now()); } }
    } else if (s.st === 'lobby') d = s.fill ? Math.max(200, s.fill - Date.now()) : 20 * 6e4; else d = 10 * 6e4;
    s.due = Date.now() + d; await this.ctx.storage.setAlarm(s.due);
  }
  async alarm() {
    const s = this.s, g = this.g; if (!s) return;
    if (s.st === 'done') { for (const w of this.ctx.getWebSockets()) w.close(4000, 'done'); await this.ctx.storage.deleteAll(); this.s = this.g = null; return; }
    if (s.st === 'lobby') {
      if (s.fill) { while (s.seats.length < this.size()) if (!this.addBot()) break; await this.begin(); return; }
      s.st = 'done'; this.list(); this.cast({ t: 'bye', r: 'gone' }); return this.plan();
    }
    if (Date.now() < s.due - 60) return this.ctx.storage.setAlarm(s.due);
    if (g.phase === 'roundEnd') { g.deal(); return this.next(); }
    const i = g.turn, x = s.seats[i];
    if (this.autoSeat(x)) B.step(g, i, x.bot ? x.pct / 100 : .5, 1e9, 40); else { if (!this.on().has(x.uid)) x.away = 1; g.timeout(i); }   // 15 soniya tugadi: navbat oʻtadi
    await this.next();
  }
  addBot(pct) { const s = this.s; if (s.cfg.cur === 's') return false; const used = new Set(s.seats.map(x => x.av)); let k = Math.floor(Math.random() * 20), t = 0; while (used.has(k % 20) && t++ < 20) k++; if (t >= 20) k = s.seats.length + 20; const p = pct || (s.cfg.level && s.cfg.level !== 'mix' ? +s.cfg.level : C.mixPct(Math.random)); s.seats.push(C.bot(k, p, Math.random)); return true; }
  async finish(unit) {
    const s = this.s, g = this.g, c = s.cfg; s.st = 'done'; s.pay = {};
    const U = g.score.length, share = c.team ? s.seats.length / 2 : 1, qs = g.result && g.result.card !== null && g.result.card % 36 === 6 ? g.result.winner : -1, ms = Date.now() - s.t0;
    const bots = s.seats.filter(x => x.bot).length, res = s.seats.map((x, i) => x.bot ? null : { uid: x.uid, w: g.p[i].unit === unit && !x.quit ? 1 : 0, qs: qs === i ? 1 : 0 }).filter(Boolean);
    if (!g.result) g.result = { winner: g.p.findIndex(q => q.unit === unit), unit, card: null, add: Array(U).fill(0), before: g.score.slice(), note: Array(U).fill(null), wasOut: g.out.slice(), over: true, champion: unit };
    g.phase = 'over'; g.result.over = true; g.result.champion = unit;
    s.pay = await this.hub().finish({ tid: s.id, res, n: s.seats.length, units: U, ms, stake: c.stake, cur: c.cur, each: Math.floor(s.bank / share), bots, team: c.team, tour: c.tour, unit });
    this.list(); await this.plan(); this.push(); await this.save();
  }
  async webSocketMessage(w, m) { try { return await this.msg(w, m); } catch (e) { console.error('stol', e.stack || e); } }
  async msg(w, m) {
    const a = w.deserializeAttachment(), s = this.s; if (!a || !s || typeof m !== 'string' || m.length > 20000) return; let d; try { d = JSON.parse(m); } catch { return; }
    const i = s.seats.findIndex(x => x.uid === a.uid); if (i < 0) return; const me = s.seats[i], g = this.g, host = s.host === a.uid;
    if (d.a === 'ping') return w.send('{"t":"pong"}');
    if (d.a === 'rtc') { if (s.seats.some(x => x.uid === d.to)) for (const o of this.ctx.getWebSockets(d.to)) o.send(JSON.stringify({ t: 'rtc', from: a.uid, d: d.d })); return; }
    if (d.a === 'av') { me.mic = !!d.mic; me.cam = !!d.cam; me.sfu = d.sfu && /^[\w-]{8,80}$/.test(d.sfu.s || '') ? { s: d.sfu.s, a: str(d.sfu.a, 40), v: str(d.sfu.v, 40) } : null; return this.push(false); }
    if (d.a === 'chat') { const x = str(d.x, 200); if (!x || Date.now() - (me.ct || 0) < 600 || await this.hub().muted(a.uid)) return; me.ct = Date.now(); const o = { i, n: me.name, x, k: d.k === 's' ? 's' : 't' }; s.chat = [...s.chat, o].slice(-40); this.cast({ t: 'chat', one: o }); return; }
    if (s.st === 'lobby') {
      if (d.a === 'leave') { s.seats.splice(i, 1); if (host) s.host = s.seats.find(x => !x.bot)?.uid || null; w.close(4000, 'leave'); if (!s.host) s.st = 'done'; this.list(); this.push(); await this.plan(); return this.save(); }
      if (!host) return;
      if (d.a === 'bot' && s.seats.length < this.size()) this.addBot(d.pct ? int(d.pct, 10, 100) : 0);
      else if (d.a === 'fill') { while (s.seats.length < this.size()) if (!this.addBot(d.pct ? int(d.pct, 10, 100) : 0)) break; }
      else if (d.a === 'kick' && s.seats[d.i] && d.i !== i) { const [x] = s.seats.splice(d.i, 1); if (!x.bot) { (s.kick ||= []).push(x.uid); for (const o of this.ctx.getWebSockets(x.uid)) { o.send('{"t":"bye","r":"kick"}'); o.close(4000, 'kick'); } } }
      else if (d.a === 'swap' && s.seats[d.i] && s.seats[d.j]) [s.seats[d.i], s.seats[d.j]] = [s.seats[d.j], s.seats[d.i]];
      else if (d.a === 'start') { const r = await this.begin(); if (r.err) w.send(JSON.stringify({ t: 'err', e: r.err })); return; }
      this.list(); this.push(); return this.save();
    }
    if (s.st !== 'play') return;
    if (d.a === 'leave') { me.quit = true; w.close(4000, 'leave'); if (!g.active(i)) { if (!s.seats.some(x => !x.bot && !x.quit)) return this.next(); return this.save(); } const left = [...new Set(s.seats.map((x, k) => x.quit || !g.active(k) ? -1 : g.p[k].unit))].filter(x => x >= 0); if (left.length === 1) return this.finish(left[0]); if (g.phase === 'play' && g.turn === i) return this.next(); if (!s.seats.some(x => !x.bot && !x.quit)) return this.next(); this.push(); return this.save(); }
    if (me.away) me.away = 0;
    if (g.phase !== 'play') return;
    if (d.a === 'say') { g.say(i); this.push(); return this.save(); }
    let r; const c = int(d.c, 0, 36 * 60, -1);
    if (d.a === 'play') r = g.play(i, c, d.s == null ? undefined : int(d.s, 0, 3)); else if (d.a === 'draw') r = g.draw(i); else if (d.a === 'pass') r = g.pass(i); else return;
    if (r.err && !['illegal', 'unsaid'].includes(r.err)) return this.push();
    await this.next();
  }
  async webSocketClose(w) {
    const a = w.deserializeAttachment(), s = this.s; if (!a || !s) return; const i = s.seats.findIndex(x => x.uid === a.uid); if (i < 0 || this.ctx.getWebSockets(a.uid).some(o => o !== w && o.readyState === 1)) return;
    s.seats[i].mic = s.seats[i].cam = false; s.seats[i].sfu = null; if (s.st === 'play' && !s.seats[i].quit) s.seats[i].away = 1;
    if (s.st === 'lobby' && s.cfg.quick) { s.seats.splice(i, 1); if (!s.seats.some(x => !x.bot)) s.st = 'done'; this.list(); await this.plan(); await this.save(); }
    this.push();
  }
  async kill() { const s = this.s; if (!s || s.st === 'done') return; if (s.st === 'play' && s.cfg.stake) await this.hub().giveback(s.id, s.cfg.stake, s.cfg.cur, s.seats.filter(x => !x.bot).map(x => x.uid)); s.st = 'done'; this.list(); this.cast({ t: 'bye', r: 'gone' }); await this.plan(); await this.save(); }
  async webSocketError(w) { return this.webSocketClose(w); }
}
