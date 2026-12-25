/* Oʻyin stoli */
(function () {
'use strict';
const $ = s => document.querySelector(s), { Game, rankOf, suitOf, pointsOf, sum, isKS } = E108, C = CARDS, S = STORE;
const esc = s => String(s).replace(/[&<>"']/g, c => '&#' + c.charCodeAt(0) + ';');
const NAMES = ['Jasur', 'Malika', 'Sardor', 'Nodira', 'Botir', 'Zuhra', 'Ulugʻbek', 'Dildora', 'Anvar', 'Kamola', 'Temur', 'Shahlo', 'Rustam', 'Gulnora', 'Aziz', 'Feruza', 'Doniyor', 'Lola', 'Otabek', 'Sevara'];
let g, cfg, ms, t0, tm, up = null, tip = null, busy = false, watch = false, done = false, endT;
const nick = i => i === 0 ? (S.me.nick || t('you')) : g.p[i].name;
const fmt = n => Math.round(n).toLocaleString('ru-RU').replace(/\u00a0/g, ' ');
const myUnit = () => g.p[0].unit, units = () => g.score.length;
const skill = () => cfg.level === 'auto' ? S.me.skill : BOT108.LEVEL[cfg.level];

function start(c) {
  cfg = Object.assign({}, c); const team = cfg.team, n = team ? cfg.ts * 2 : cfg.n; cfg.n = n;
  const nm = E108.shuffle(NAMES.slice(), Math.random);
  const pl = Array.from({ length: n }, (_, i) => i ? { name: nm[(i - 1) % nm.length] + (i > nm.length ? ' ' + (Math.floor((i - 1) / nm.length) + 1) : ''), av: (S.me.av === i % 12 ? i + 6 : i) % 12, bot: true } : { name: '', bot: false });
  S.me.bit -= cfg.stake; ms = 0; done = false; watch = false;
  g = new Game({ deal: cfg.deal, packs: cfg.packs, mode: cfg.mode, teams: team ? 2 : 0, wrongPenalty: S.set.wrong }, pl);
  S.save(); show();
}
function resume(sv) { g = Game.load(sv.g); cfg = sv.cfg; ms = sv.ms; done = false; watch = !!sv.watch; g.o.wrongPenalty = S.set.wrong; show(); if (g.phase !== 'play') result(); }
const saved = () => S.game.load();
const store = () => { if (!done || watch) S.game.save(watch ? null : { g: g.toJSON(), cfg, ms: ms + Date.now() - t0, watch }); };
function show() { up = tip = null; busy = false; t0 = Date.now(); $('#game').hidden = false; frame(); update(); store(); loop(); }
function hide() { clearTimeout(tm); clearTimeout(endT); $('#game').hidden = true; $('#game').innerHTML = ''; APP.dlg(); APP.home(); }

function frame() {
  const many = g.p.length > 9;
  $('#game').innerHTML = `<div class="gt"><button class="bk" id="gx" aria-label="${t('leave')}">‹</button><span id="gr"></span><span class="sp"></span><span id="gb"></span></div>
  <div class="op ${many ? 'many' : ''}" id="ops">${g.p.map((q, i) => i ? `<div class="pl ${g.o.teams ? 't' + q.unit : ''}" id="p${i}">${C.avatar(q.av)}<span class="ct"></span><span class="nm">${esc(q.name)}</span><small></small></div>` : '').join('')}</div>
  <div class="mt"><div class="ctr"><button class="dk" id="dk" aria-label="${t('take')}"><span id="dn"></span><div class="card bck"></div></button><div class="pi" id="pi"></div></div><svg class="dir" id="dir" width="44" height="44" viewBox="0 0 48 48" aria-hidden="true"><path d="M8 24a16 16 0 0 1 29-9M40 24a16 16 0 0 1-29 9" fill="none" stroke="currentColor" stroke-width="4"/><path d="m40 6-1 12-11-4ZM8 42l1-12 11 4Z" fill="currentColor"/></svg></div>
  <div class="ms" id="ms" aria-live="polite"></div>
  <div class="ab"><button class="btn gh" id="ht">${t('hint')}</button><button class="btn" id="ac"></button><button class="btn gh" id="ps">${t('pass')}</button></div>
  <div class="hd" id="hd"></div>
  <div class="own ${g.o.teams ? 't' + myUnit() : ''}" id="p0">${C.avatar(S.me.av)}<div><b>${esc(nick(0))} <span class="pc">${S.calc().pct}%</span></b><small id="os"></small></div><div class="r"><b id="oh"></b><small id="oc"></small></div></div>`;
  $('#gx').onclick = back; $('#ht').onclick = hint; $('#ps').onclick = () => act(() => g.pass(0));
  $('#ac').onclick = () => g.unsaid === 0 ? say() : take(); $('#dk').onclick = () => { if (g.turn === 0) take(); };
  $('#hd').onclick = e => { const el = e.target.closest('[data-c]'); if (el) tap(+el.dataset.c); };
}
const mine = () => g.phase === 'play' && g.turn === 0 && !busy;
function msg() {
  if (g.phase !== 'play') return '';
  if (g.turn) return t('turnOf', { n: esc(nick(g.turn)) });
  if (g.pend) return t(g.pend.k === 7 ? 'mP7' : 'mPK', { n: g.pend.n });
  const has = g.legalCards(0).length; let m = g.cover ? t('mCover') : g.drew ? t('mDrew') : has ? t('yourTurn') : t('mNone');
  return m;
}
function sorted() { const h = g.p[0].hand.slice(); return h.sort(S.set.sortV ? (a, b) => rankOf(a) - rankOf(b) || suitOf(a) - suitOf(b) : (a, b) => [0, 1, 2, 3][suitOf(a)] - suitOf(b) || rankOf(a) - rankOf(b)); }
function update() {
  const my = mine(), sc = i => g.o.mode === '108' ? g.score[g.p[i].unit] : null;
  $('#gr').innerHTML = `${g.o.mode === '108' ? `<b>${t('round')} ${g.round}</b> · 108` : `<b>${t('one')}</b>`}`;
  $('#gb').innerHTML = cfg.stake ? `${t('bank')} <b>${fmt(cfg.stake * g.p.length)}</b>` : t('free');
  g.p.forEach((q, i) => { if (!i) return; const e = $('#p' + i), n = q.hand.length, c = e.querySelector('.ct');
    e.classList.toggle('on', g.turn === i && g.phase === 'play'); e.classList.toggle('gone', !g.active(i)); c.textContent = g.active(i) ? n : '–'; c.classList.toggle('w', n === 1 && g.active(i));
    e.querySelector('small').textContent = sc(i) === null ? t('bot') : `${t('bot')} · ${sc(i)}`; });
  if (g.p.length > 9 && g.turn && g.phase === 'play') { const o = $('#ops'), e = $('#p' + g.turn); o.scrollTo({ left: e.offsetLeft - o.clientWidth / 2 + 38 }); }
  $('#dn').textContent = g.deck.length;
  $('#pi').innerHTML = g.pile.slice(-4).map((c, k, a) => `<div style="position:absolute;inset:0;transform:rotate(${k === a.length - 1 ? 0 : ((c * 47) % 25) - 12}deg)">${C.card(c)}</div>`).join('') + (g.wild !== null ? `<span class="wild">${C.suit(g.wild)}</span>` : '') + (g.pend ? `<span class="pen">+${g.pend.n}</span>` : '');
  $('#dir').classList.toggle('rv', g.dir < 0); $('#dir').style.display = g.nActive > 2 ? '' : 'none';
  $('#ms').innerHTML = msg();
  const a = $('#ac'), un = g.unsaid === 0; a.className = 'btn' + (un ? ' say' : my && !g.legalCards(0).length && !g.drew ? ' gold' : '');
  a.textContent = un ? t('say1') : my && g.pend ? t('takeN', { n: g.pend.n }) : t('take'); a.disabled = !un && !(my && (g.pend || !g.legalCards(0).length && !g.drew));
  $('#ps').disabled = !(my && g.drew && !g.cover); $('#ht').disabled = !my;
  hand();
  $('#p0').classList.toggle('on', g.turn === 0 && g.phase === 'play');
  $('#os').textContent = sc(0) === null ? '' : `${t('sBall')}: ${sc(0)}`; $('#oh').textContent = `${g.p[0].hand.length} ${t('cards')}`; $('#oc').textContent = S.set.count ? `${sum(g.p[0].hand)} ${t('sBall').toLowerCase()}` : '';
}
function hand() {
  const h = sorted(), my = mine(), el = $('#hd'), w = parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--w')), W = el.clientWidth - 18;
  if (up !== null && !h.includes(up)) up = null;
  const per = Math.max(1, Math.floor((W - w) / 27) + 1), rows = Math.ceil(h.length / per) || 1, size = Math.ceil(h.length / rows); let out = '';
  for (let r = 0; r < rows; r++) { const a = h.slice(r * size, (r + 1) * size), step = a.length > 1 ? Math.min(w + 5, (W - w) / (a.length - 1)) : w;
    out += `<div class="hr">${a.map((c, k) => C.card(c, (c === up ? 'up ' : '') + (c === tip ? 'tip ' : '') + (my && S.set.glow && !g.legal(c) ? 'dim' : ''), `data-c="${c}" role="button" aria-label="${C.NAME(c)}" style="margin-left:${k ? (step - w).toFixed(1) : 0}px"`)).join('')}</div>`; }
  el.innerHTML = out;
}
/* Uchadigan karta */
const calm = matchMedia('(prefers-reduced-motion:reduce)');
function fly(html, a, b, d = 260, wait = 0) {
  if (!a || !b || calm.matches || !a.width || !b.width) return; const box = document.createElement('div'); box.className = 'fly'; box.innerHTML = html; const w = 76;
  box.style.cssText = `left:${b.left + b.width / 2 - w / 2}px;top:${b.top + b.height / 2 - w * .735}px`; document.body.append(box);
  const dx = a.left + a.width / 2 - b.left - b.width / 2, dy = a.top + a.height / 2 - b.top - b.height / 2;
  box.animate([{ transform: `translate(${dx}px,${dy}px) rotate(-14deg) scale(.8)` }, { transform: `translate(${dx * .4}px,${dy * .4 - 18}px) rotate(5deg) scale(1.08)`, offset: .6 }, { transform: 'none' }], { duration: d, delay: wait, easing: 'cubic-bezier(.3,.6,.3,1)', fill: 'backwards' }).onfinish = () => box.remove(); setTimeout(() => box.remove(), d + wait + 400);
}
const rect = s => { const e = $(s); return e && e.getBoundingClientRect(); };
function events(from) {
  const quiet = g.p.length > 9 && !watch ? false : watch;
  for (const e of g.ev) {
    if (e.t === 'play') { S.sfx('play'); if (!quiet) fly(C.card(e.c), e.i ? rect('#p' + e.i + ' .av') : from, rect('#pi')); }
    else if (e.t === 'take') { S.sfx('take'); if (!e.i) S.buzz(30); if (!quiet) for (let k = 0; k < Math.min(4, e.cards.length); k++) fly('<div class="card bck"></div>', rect('#dk'), rect(e.i ? '#p' + e.i + ' .av' : '#hd'), 280, k * 80);
      if (e.why === 'unsaid') APP.toast(t('unsaid', { n: nick(e.i) })); }
    else if (e.t === 'say') S.sfx('say');
    else if (e.t === 'wrong') { S.sfx('bad'); S.buzz([40, 40, 40]); APP.toast(t('wrong')); }
  }
  g.ev = [];
}
function act(f, from) { if (!mine()) return; const r = f(); tip = null; up = null; after(from); return r; }
function after(from) { events(from); update(); if (g.phase !== 'play') { store(); clearTimeout(tm); endT = setTimeout(result, 900); } else { store(); loop(); } }
function tap(c) {
  if (!mine()) { up = up === c ? null : c; hand(); return; }
  if (!S.set.oneTap && up !== c) { up = c; hand(); return; }
  const from = $(`[data-c="${c}"]`)?.getBoundingClientRect(), go = s => { const r = act(() => g.play(0, c, s), from); if (r && r.err === 'illegal' && !g.o.wrongPenalty) { S.sfx('bad'); APP.toast(t('wrongSoft')); } };
  if (g.legal(c) && rankOf(c) === 6 && g.p[0].hand.length > 1) { busy = true; APP.dlg(`<h2>${t('pick')}</h2><div class="su4 ${S.set.four ? 'four' : ''}">${[0, 1, 2, 3].map(s => `<button data-s="${s}" aria-label="${'♠♥♣♦'[s]}">${C.suit(s)}</button>`).join('')}</div><button class="btn gh" data-x>${t('cancel')}</button>`, e => { const b = e.target.closest('button'); if (!b) return; busy = false; APP.dlg(); if (b.dataset.s) go(+b.dataset.s); else update(); }); return; }
  go();
}
function take() { if (!mine()) return; const r = act(() => g.draw(0)); if (r && r.err === 'have') APP.toast(t('have')); }
function say() { if (g.say(0)) { S.buzz(25); events(); update(); store(); } }
function hint() {
  if (!mine()) return; const m = BOT108.search(g, 0, Math.random, 60, () => performance.now()); let k = 'hDraw', v;
  if (m.a === 'pass') k = 'hPass'; else if (m.a === 'play') { const r = rankOf(m.c); tip = up = m.c; k = isKS(m.c) ? 'hK' : ['h6', 'h7', 'h8', 'hN', 'h10', 'hN', 'hQ', 'hN', 'hA'][r]; if (r === 6) v = { s: '♠♥♣♦'[m.s ?? g.bestSuit(0)] }; }
  hand(); APP.toast(t(k, v));
}
function loop() {
  clearTimeout(tm); if (g.phase !== 'play') return;
  const i = g.turn; if (!i && g.active(0)) { if (g.p.length > 2) S.sfx('turn'); return; }
  let d = [1500, 900, 420][S.set.speed] * (g.p.length > 12 ? .4 : g.p.length > 6 ? .65 : 1); if (g.unsaid === 0) d = Math.max(d, 2600); if (watch) d = 70;
  tm = setTimeout(() => {
    if (document.hidden) return loop();
    const k = skill(), m = BOT108.choose(g, i, k, Math.random, watch ? 4 : 30);
    if (m.a === 'play') g.play(i, m.c, m.s); else if (m.a === 'draw') g.draw(i); else g.pass(i);
    if (g.unsaid !== null && g.unsaid !== 0 && Math.random() < .72 + .28 * k) g.say(g.unsaid);
    after();
  }, d);
}
/* Yakun */
function record(win, qs) {
  if (done) return; done = true; const N = g.p.length, U = units(), share = g.o.teams ? N / 2 : 1, pay = win ? (cfg.stake ? Math.floor(cfg.stake * N / share) : 500) : 0;
  S.me.bit += pay; const e = Math.max(0, Math.min(36e5 * 3, ms + Date.now() - t0));
  S.addLog({ t: Date.now(), ms: e, w: win ? 1 : 0, b: win ? 10 + 5 * Math.min(18, U - 2) : 1, d: pay - cfg.stake, n: N, tm: g.o.teams ? 1 : 0, qs: qs ? 1 : 0 });
  S.me.skill = Math.min(1, Math.max(.1, S.me.skill + ((win ? 1 : 0) - 1 / U) * .1)); S.game.save(null); S.save(); return pay;
}
function result() {
  if (!g || g.phase === 'play' || $('#game').hidden) return; const r = g.result, u = myUnit(), over = r.over, meOut = g.out[u] && !over;
  const win = over && r.champion === u, first = !done && (over || meOut); let pay = 0;
  const qs = r.winner === 0 && r.card !== null && rankOf(r.card) === 6 && suitOf(r.card) === 0;
  if (first) { pay = record(win, qs); S.sfx(win ? 'win' : 'lose'); S.buzz(win ? [60, 50, 60, 50, 120] : 80); }
  const rows = g.score.map((s, k) => ({ k, s, i: g.p.findIndex(q => q.unit === k) })).filter(x => !r.wasOut[x.k]).sort((a, b) => (b.k === r.unit && g.o.mode === 'single') - (a.k === r.unit && g.o.mode === 'single') || a.s - b.s);
  const nm = x => g.o.teams ? `${t('team')} ${x.k + 1}${x.k === u ? ' · ' + t('you') : ''}` : esc(nick(x.i));
  const title = over ? t(win ? 'win' : 'lose') : meOut ? t('outYou') : t('roundWin', { n: g.o.teams ? t('team') + ' ' + (r.unit + 1) : esc(nick(r.winner)) });
  APP.dlg(`<h2>${title}</h2>${pay ? `<p><b>+${fmt(pay)} ${t('bit')}</b></p>` : ''}<div class="rs">${rows.map(x => `<div class="${x.k === r.unit ? 'w' : ''}">${C.avatar(x.i ? g.p[x.i].av : S.me.av)}<span>${nm(x)}</span><span class="n">${r.add[x.k] > 0 ? '+' : ''}${r.add[x.k] || (x.k === r.unit ? '✓' : 0)}${r.note[x.k] !== null ? ` (${r.note[x.k]}→${x.s})` : ''}</span><b class="${g.out[x.k] ? 'x' : ''}">${x.s}</b></div>`).join('')}</div>
  ${over ? (watch ? '' : `<button class="btn go" data-a="again">${t('again')}</button>`) : meOut || watch ? `<button class="btn go" data-a="watch">${t('watch')}</button>` : `<button class="btn go" data-a="next">${t('nextR')}</button>`}
  <button class="btn gh" data-a="home">${over || meOut || watch ? t('home') : t('saveExit')}</button>`, e => {
    const a = e.target.closest('[data-a]')?.dataset.a; if (!a) return; APP.dlg();
    if (a === 'home') { if (!over && !meOut && !watch) { ms += Date.now() - t0; t0 = Date.now(); store(); } hide(); }
    else if (a === 'again') { if (S.me.bit < cfg.stake) { APP.toast(t('noMoney')); return hide(); } start(cfg); }
    else { if (a === 'watch') watch = true; g.deal(); g.ev = []; up = null; update(); store(); loop(); }
  });
  if (watch && !over) endT = setTimeout(() => { if (!$('#dlg').hidden && g.phase === 'roundEnd') { APP.dlg(); g.deal(); g.ev = []; update(); loop(); } }, 1200);
}
function back() {
  if (watch) return hide(); if (g.phase !== 'play') return;
  clearTimeout(tm); APP.dlg(`<h2>${t('leave')}</h2><p>${t('leaveT')}</p><button class="btn go" data-a="s">${t('saveExit')}</button><button class="btn" data-a="g">${t('giveUp')}</button><button class="btn gh" data-a="c">${t('cancel')}</button>`, e => {
    const a = e.target.closest('[data-a]')?.dataset.a; if (!a) return; APP.dlg(); if (a === 's') { store(); hide(); } else if (a === 'g') { record(false); hide(); } else loop();
  });
}
function forfeit() { const s = saved(); if (!s) return; g = Game.load(s.g); cfg = s.cfg; ms = s.ms; t0 = Date.now(); done = false; record(false); }
addEventListener('resize', () => { if (g && !$('#game').hidden) hand(); });
document.addEventListener('visibilitychange', () => { if (!g || $('#game').hidden) return; if (document.hidden) { ms += Date.now() - t0; t0 = Date.now(); if (!done) store(); } else { t0 = Date.now(); loop(); } });
self.TABLE = { start, resume, saved, forfeit, back, fmt, esc, get open() { return !$('#game').hidden; }, get g() { return g; }, set g(x) { g = x; }, refresh: () => { up = null; events(); update(); loop(); } };
})();
