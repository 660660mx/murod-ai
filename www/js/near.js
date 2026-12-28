/* Yonma-yon oʻyin: Bluetooth va Wi-Fi orqali telefondan telefonga, internetsiz. Stol ochgan telefon «server» boʻladi:
   qoidani u tekshiradi, boshqalarga faqat oʻz kartasi va qolganlarning soni boradi. Telefonlar orasidagi ulanish – Near plagini (Android). */
(function () {
'use strict';
const S = STORE, C = CARDS, N = NET, { esc } = TABLE, $ = s => document.querySelector(s), { Game, minPacks } = E108, B = BOT108, TURN = 30000, MAX = 8;
const PL = () => NEAR.mock || (self.Capacitor?.isNativePlatform?.() ? self.Capacitor.Plugins.Near : null), my = () => ({ id: S.get('nid', null) || (S.put('nid', 'n' + Math.random().toString(36).slice(2, 10)), S.get('nid')), name: S.me.nick || N.me?.nick || 'Oʻyinchi', av: typeof (N.me?.av ?? S.me.av) === 'string' && /^(data:|m:)/.test(N.me?.av ?? S.me.av) ? 10 : N.me?.av ?? S.me.av, iq: H16.myIq(), rank: N.me?.rank ?? CAT.rankOf(S.calc().ball, 0, 0, 0), wp: N.me?.wp ?? S.calc().pct });
let role = '', peers = new Map(), seen = new Map(), T = null, ws = null, hub = '', L0 = null, busy = false, want = '';

/* ---------- 1. Stol (ochgan telefonda) ---------- */
function Host(cfg) {
  const t = this, s = t.s = { id: 'bt', st: 'lobby', cfg, seats: [], chat: [], t0: 0 }; let g = null, tm, due = 0, mv = -1;
  const seat = (p, m) => ({ uid: m.id, pid: p, name: String(m.name).slice(0, 20), av: CAT.avOk(m.av) ? m.av : 10, iq: +m.iq || 100, rank: +m.rank || 0, wp: +m.wp || 0, bit: 0, on: true });
  const out = (p, o) => { const x = JSON.stringify(o); if (p === 'me') ws?.got(x); else PL()?.send({ ids: [p], x }).catch(() => { }); }, all = (o, not) => { for (const q of s.seats) if (q.pid && q.on && q.pid !== not) out(q.pid, o); };
  t.push = () => { const S0 = s.seats.map(x => ({ uid: x.uid, name: x.name, av: x.av, iq: x.iq, rank: x.rank, wp: x.wp, rich: x.bot ? x.rich : 0, bot: x.bot, soft: x.soft, pct: x.pct, on: x.bot || x.on, quit: !!x.quit, ok: true, more: x.bot ? undefined : !!x.more })); s.seats.forEach((x, i) => { if (!x.pid || !x.on) return; out(x.pid, { t: 'v', id: 'bt', st: s.st, cfg, host: s.seats.find(q => q.pid === 'me')?.uid, myid: x.uid, me: i, seats: S0, left: due ? Math.max(0, due - Date.now()) : 0, mt: 0, v: g ? g.view(i) : null, ev: g ? g.evFor(i) : [] }); }); if (g) g.ev = []; };
  t.sit = (p, m) => { const k = s.seats.findIndex(x => x.uid === m.id); if (k >= 0) { const x = s.seats[k]; x.pid = p; x.on = true; x.quit = false; out(p, { t: 'chat', all: s.chat }); return next(); } if (s.st !== 'lobby' || s.seats.length >= cfg.n && !s.seats.some(x => x.bot)) return out(p, { t: 'bye', r: s.st === 'lobby' ? 'full' : 'started' }); if (s.seats.length >= cfg.n) s.seats.splice(s.seats.findLastIndex(x => x.bot), 1); s.seats.push(seat(p, m)); out(p, { t: 'chat', all: s.chat }); S.sfx('turn'); t.push(); };
  t.gone = p => { const x = s.seats.find(q => q.pid === p); if (!x) return; if (s.st === 'lobby') { s.seats.splice(s.seats.indexOf(x), 1); return t.push(); } x.on = false; next(); };
  const human = x => !x.bot && !x.quit && x.on;
  function next() {
    clearTimeout(tm); due = 0; if (!g || s.st !== 'play') return t.push(); if (g.phase === 'over') { s.st = 'done'; HONEST.log(g, s.seats, 'y'); for (const x of s.seats) x.more = false; return t.push(); } if (g.phase === 'roundEnd') { due = Date.now() + 7000; t.push(); tm = setTimeout(() => { g.deal(); next(); }, 7000); return; }
    const i = g.turn, x = s.seats[i]; if (human(x)) { if (mv !== g.mv) { mv = g.mv; t.ts = Date.now(); } due = t.ts + TURN; t.push(); tm = setTimeout(() => { g.timeout(i); next(); }, Math.max(50, due - Date.now())); return; }
    t.push(); let d = x.soft ? B.pace(g, i, x.iq) : 1100; if (g.unsaid !== null && human(s.seats[g.unsaid])) d = Math.max(d, 2600); tm = setTimeout(() => { if (x.soft) B.casual(g, i, x.k); else B.step(g, i, x.bot ? x.pct / 100 : .5, 30, 200); next(); }, d);
  }
  function start() { const n = s.seats.length; if (n < 2 || cfg.team && n !== cfg.n) return out('me', { t: 'err', e: 'few' }); cfg.packs = Math.max(1, minPacks(n, cfg.deal)); g = new Game({ deal: cfg.deal, packs: cfg.packs, mode: cfg.mode, teams: cfg.team ? 2 : 0 }, s.seats.map(() => ({}))); s.st = 'play'; s.t0 = Date.now(); mv = -1; next(); }
  const bot = soft => { const used = new Set(s.seats.map(x => x.name)); let x, k = 0; do x = soft ? CAT.soft(Math.floor(Math.random() * 100), Math.random) : CAT.bot(Math.floor(Math.random() * 20), S.last.pct, Math.random); while (used.has(x.name) && ++k < 40); s.seats.push(x); };
  t.msg = (p, d) => {
    const i = s.seats.findIndex(x => x.pid === p); if (i < 0) return; const me = s.seats[i], own = p === 'me'; if (d.a === 'ping') return out(p, { t: 'pong' });
    if (d.a === 'chat') { const x = String(d.x || '').slice(0, 200), k = d.k === 's' ? 's' : 't'; if (!x || Date.now() - (me.ct || 0) < 500) return; me.ct = Date.now(); const o = { i, n: me.name, x, k }; s.chat = [...s.chat, o].slice(-30); return all({ t: 'chat', one: o }); }
    if (d.a === 'rx') return all({ t: 'rx', i, to: +d.to, id: String(d.id).slice(0, 4) }); if (d.a === 'spk' || d.a === 'tip') return;
    if (d.a === 'leave') { if (own) return; if (s.st === 'lobby') s.seats.splice(i, 1); else { me.quit = true; me.on = false; } PL()?.drop({ id: p }).catch(() => { }); return next(); }
    if (s.st === 'lobby') { if (!own) return; if (d.a === 'bot' && s.seats.length < cfg.n) bot(d.soft); if (d.a === 'fill') while (s.seats.length < cfg.n) bot(d.soft); if (d.a === 'kick' && s.seats[d.i] && d.i !== i) { const [x] = s.seats.splice(d.i, 1); if (x.pid) { out(x.pid, { t: 'bye', r: 'kick' }); setTimeout(() => PL()?.drop({ id: x.pid }).catch(() => { }), 400); } } if (d.a === 'start') return start(); return t.push(); }
    if (s.st === 'done') { if (d.a === 'more') { me.more = true; const H = s.seats.filter(human); if (H.every(x => x.more)) { s.seats = s.seats.filter(x => x.bot || human(x)); return start(); } return t.push(); } return; }
    if (g.phase !== 'play') return; if (d.a === 'say') { g.say(i); return t.push(); } if (!['play', 'draw', 'pass'].includes(d.a)) return; const n = Date.now(), mine = g.turn === i; if (!mine && (n - (me.lt || 0) < 700 || d.m && n - (me.lt || 0) < 3000 || n - (me.et || 0) < 700)) return t.push(); if (!mine) { me.et = n; g.act(i, d.a, +d.c); return t.push(); } if (d.a === 'draw' && !g.cover && n - (me.ld || 0) < 700) return; if (d.a === 'draw') me.ld = n; const r = g.act(i, d.a, +d.c, d.s == null ? undefined : Math.max(0, Math.min(3, +d.s))); if (g.turn !== i) { me.lt = n; me.ld = 0; } if (r.err && !['illegal', 'unsaid'].includes(r.err)) return t.push(); next();
  };
  t.end = () => { clearTimeout(tm); all({ t: 'bye', r: 'gone' }, 'me'); };
}
/* ---------- 2. Oʻyin ekrani uchun «ulanish»: xuddi server bilan gaplashgandek ---------- */
function sock() {
  const o = { readyState: 0, onopen: null, onmessage: null, onclose: null, got(x) { o.onmessage?.({ data: x }); }, send(x) { if (role === 'host') { const d = JSON.parse(x); queueMicrotask(() => T?.msg('me', d)); } else if (hub) PL()?.send({ ids: [hub], x }).catch(() => { }); }, close() { if (o.readyState === 3) return; o.readyState = 3; if (ws === o) { ws = null; stop(); } } };
  ws = o; setTimeout(() => { o.readyState = 1; o.onopen?.(); if (role === 'host') T.sit('me', my()); else o.send(JSON.stringify({ hi: my() })); }, 30); return o;
}
const table = N.table; N.table = id => id === 'bt' ? sock() : table(id);
/* ---------- 3. Telefonlar topishishi ---------- */
function on(e) {
  if (role === 'host') { if (e.t === 'in') peers.set(e.id, 1); if (e.t === 'out') { peers.delete(e.id); T?.gone(e.id); } if (e.t === 'msg') { let d; try { d = JSON.parse(e.x); } catch { return; } if (d.hi) { if (T && d.hi.id) T.sit(e.id, d.hi); } else T?.msg(e.id, d); } return; }
  if (e.t === 'see') { seen.set(e.id, e.n); if (want && e.n === want && !hub && ws) PL().join({ id: e.id }).catch(() => { }); list(); } if (e.t === 'lost') { seen.delete(e.id); list(); } if (e.t === 'fail') { busy = false; APP.toast(t('nrFail')); list(); }
  if (e.t === 'in') { hub = e.id; busy = false; want = seen.get(e.id) || want; if (ws) ws.send(JSON.stringify({ hi: my() })); else { PL().quiet?.(); TABLE.enter('bt'); } }
  if (e.t === 'out') { hub = ''; if (ws) { APP.toast(t('nrLost')); PL()?.find({ n: my().name }).catch(() => { }); const w = ws; setTimeout(() => { if (ws === w && !hub) w.got('{"t":"bye","r":"gone"}'); }, 25000); } }
  if (e.t === 'msg') ws?.got(e.x);
}
async function ready() { const p = PL(); if (!p) return APP.toast(t('nrApk')), false; if (!L0) L0 = await p.addListener('near', on); const r = await p.allow(); if (!r.ok) { APP.dlg(`<div class="pf"><span class="gfb">📶</span><h2>${t('nrT')}</h2><p>${t('nrPerm')}</p></div><button class="btn go">${t('eyeOk')}</button>`, () => APP.dlg()); return false; } return true; }
const F = Object.assign({ n: 4, deal: 5, mode: 'single', team: 0 }, S.get('nrf', {}));
async function host() { if (!await ready()) return; await PL().stop().catch(() => { }); role = 'host'; peers.clear(); T = new Host({ n: F.team ? F.n + F.n % 2 : F.n, ts: Math.ceil(F.n / 2), team: F.team && F.n >= 4 ? 1 : 0, deal: F.deal, packs: 1, mode: F.mode, stake: 0, name: t('nrT'), near: 1 }); try { await PL().host({ n: my().name }); } catch (e) { return fail(e); } TABLE.enter('bt'); }
async function find() { if (!await ready()) return; await PL().stop().catch(() => { }); role = 'guest'; seen.clear(); hub = ''; busy = false; want = ''; try { await PL().find({ n: my().name }); } catch (e) { return fail(e); } APP.load(); }
const fail = e => { console.warn('yaqin', e); role = ''; APP.dlg(`<div class="pf"><span class="gfb">📶</span><p>${t('nrOn')}</p></div><button class="btn go">${t('eyeOk')}</button>`, () => APP.dlg()); APP.load(); };
function stop() { if (T) { T.end(); T = null; } if (role) setTimeout(() => PL()?.stop().catch(() => { }), 350); role = ''; hub = ''; want = ''; seen.clear(); peers.clear(); busy = false; }
const rows = () => [...seen].map(([id, n]) => `<div class="row"><span class="ph gc">${esc(n[0] || '?')}</span><span class="rt"><b>${esc(n)}</b><small>${t('nrOpen')}</small></span><button class="btn sm go" data-nr="j:${esc(id)}" ${busy ? 'disabled' : ''}>${t('join')}</button></div>`).join('') || `<div class="spin sm"></div><p class="nt">${t('nrSeek')}</p>`, list = () => { const e = $('#nrl'); if (e) e.innerHTML = rows(); };
const sg = (k, L, v) => `<div class="seg">${L.map(([a, n]) => `<button data-nr="${k}:${a}" aria-pressed="${String(a) === String(v)}">${n}</button>`).join('')}</div>`;
SOC.P.near = async () => { const p = PL(); return `<div class="pg"><section class="pap tcn"><span class="gfb">📶</span><h2>${t('nrT')}</h2><p>${t('nrS')}</p>${p ? '' : `<p class="nt"><b>${t('nrApk')}</b></p><button class="btn go" data-go="inst">📲 ${t('inT')}</button>`}</section>${p ? role === 'guest' ? `<h2>${t('nrFound')}</h2><div id="nrl">${rows()}</div><button class="btn gh" data-nr="x">${t('cancel')}</button>` : `<div class="f"><span class="lb">${t('players')}</span>${sg('n', [2, 3, 4, 5, 6, 8].map(x => [x, x]), F.n)}</div><div class="f"><span class="lb">${t('kind')}</span>${sg('team', [[0, t('solo')], [1, t('team')]], F.team)}</div><div class="f"><span class="lb">${t('dealN')}</span>${sg('deal', [5, 6, 7, 8].map(x => [x, x]), F.deal)}</div><div class="f"><span class="lb">${t('until')}</span>${sg('mode', [['single', t('one')], ['108', t('to108')]], F.mode)}</div><button class="btn go" data-nr="h">${t('nrHost')}</button><button class="btn gold" data-nr="f">${t('nrJoin')}</button>` : ''}<p class="mut">${t('nrN')}</p></div>`; };
document.addEventListener('click', e => { const b = e.target.closest('[data-nr]'); if (!b) return; e.stopPropagation(); const [k, v] = b.dataset.nr.split(/:(.*)/); if (k === 'h') host(); else if (k === 'f') find(); else if (k === 'x') { stop(); APP.load(); } else if (k === 'j') { busy = true; want = seen.get(v); list(); PL().join({ id: v }).catch(x => { busy = false; APP.toast(t('nrFail')); list(); console.warn(x); }); } else { F[k] = k === 'mode' ? v : +v; S.put('nrf', F); APP.load(); } }, true);
/* natija shu telefonning oʻzida yoziladi */
let rec = 0; const done = V => { if (!V.cfg.near || V.st !== 'done' || rec === V.v.round + '|' + V.v.score) return; rec = V.v.round + '|' + V.v.score; const r = V.v.result, w = r?.champion === V.v.p[V.me].u; S.addLog({ t: Date.now(), ms: 0, w: w ? 1 : 0, b: w ? 10 : 1, d: 0, n: V.seats.length, tm: V.cfg.team, qs: 0 }); };
self.NEAR = { mock: null, done, stop, get role() { return role; }, get T() { return T; }, get ok() { return !!PL(); } };
})();
