/* 1.4: maslahat, bittasiga gapirish, koʻz belgisi, kichik qoʻngʻiroq oynasi */
(function () {
'use strict';
const $ = s => document.querySelector(s), C = CARDS, S = STORE, { rankOf, suitOf } = E108, esc = s => String(s ?? '').replace(/[&<>"']/g, c => '&#' + c.charCodeAt(0) + ';');
const T = () => TABLE, V = () => TABLE.V, fmt = n => TABLE.fmt(n), ent = () => NET.me || S.get('meOn', null) || {}, has = () => (ent().hlp || 0) > Date.now(), hx = () => Math.min(ent().hx || 0, ent().hlp || 0) > Date.now(), peek = () => hx() || Math.min(ent().hlp || 0, Math.max(ent().vipT || 0, ent().vip === true && !ent().vipT ? 9e15 : 0)) > Date.now();
const eye = '<svg class="eye" viewBox="0 0 48 30" aria-hidden="true"><path d="M2 15C9 5 16 1.500 24 1.500S39 5 46 15C39 25 32 28.500 24 28.500S9 25 2 15Z" fill="#fff" stroke="#b3202e" stroke-width="2.600"/><g class="ir"><circle cx="24" cy="15" r="8.500" fill="#b3202e"/><circle cx="24" cy="15" r="4" fill="#1a0507"/><circle cx="26.500" cy="12" r="1.700" fill="#fff"/></g></svg>';
const eyeInfo = () => APP.dlg(`<div class="pf"><span class="eyb">${eye}</span><h2>${t('eyeT')}</h2><p>${t('eyeS')}</p></div><button class="btn go">${t('eyeOk')}</button>`, e => { if (e.target.closest('button')) { S.put('eyeok', 1); APP.dlg(); } });

/* ---------- 1. Maslahat ---------- */
let tip = null, panel = false, asked = -1;
/* mashq oʻyini: telefonning oʻzida hisoblanadi */
const local = (g, cfg) => { if (!has() || g.phase !== 'play' || !g.active(0)) return undefined; const cash = !!(cfg.stake || cfg.mis) && !hx(), o = { pile: g.pile.map(c => c % 36), cash }; if (cash) return o; o.top = g.deck.at(-1) ?? null; if (peek()) o.p = g.p.map((q, k) => k ? q.hand.slice() : null); return o; };
const mini = c => `<i class="mc s${suitOf(c)}">${C.RN[rankOf(c)]}${'♠♥♣♦'[suitOf(c)]}</i>`;
function buyHelp() {
  const L = [[1, 5], [7, 15], [30, 30], [365, 200]]; APP.dlg(`<div class="pf"><span class="gfb">💡</span><h2>${t('hpT')}</h2><p>${t('hpS')}</p><p class="nt">${t('hpPk')}</p>${has() ? `<p><b>${t('hpTill', { n: dt(ent().hlp) })}</b></p>` : ''}</div>${L.map(([d, s]) => `<button class="btn ${d === 30 ? 'gold' : ''}" data-d="${d}">${t('days', { n: d })} · ${s} ⭐</button>`).join('')}${NET.ok && NET.conf.v20?.hxe ? `<button class="btn bl" data-hx>💡 ${t('hxT')} · ${NET.conf.v20.hx} ⭐</button>` : ''}${NET.ok ? '' : `<p class="nt">${t('hpOff')}</p>`}<button class="btn gh" data-x>${t('close')}</button>`, async e => {
    if (e.target.closest('[data-x]')) return APP.dlg(); if (e.target.closest('[data-hx]')) return H20.buyX(); const b = e.target.closest('[data-d]'); if (!b) return; if (!NET.ok) return APP.toast(t('offl')); const s = L.find(x => x[0] === +b.dataset.d)[1]; if (NET.me.star < s) return SOC.noStar(s - NET.me.star); b.disabled = true; if (await NET.run('hlp', { days: +b.dataset.d })) { S.sfx('win'); APP.dlg(); if (TABLE.open) { panel = true; if (!TABLE.D.on) TABLE.D.act('_'); draw(); } else APP.load(); } else b.disabled = false; });
}
const dt = ms => { const d = new Date(ms), p = n => String(n).padStart(2, 0); return `${p(d.getDate())}.${p(d.getMonth() + 1)}.${d.getFullYear()}`; };
const nameC = c => `${C.RN[rankOf(c)]}${'♠♥♣♦'[suitOf(c)]}`;
function ask() {
  const v = V(); if (!v?.h || v.h.cash || v.v.turn !== v.me || v.v.phase !== 'play') return; const k = v.v.hand.length + '|' + v.v.pile.at(-1) + '|' + v.v.drew + '|' + v.v.pend?.n; if (asked === k) return; asked = k; tip = null;
  if (TABLE.D.on) { TABLE.D.quiet({ a: 'tip' }); setTimeout(() => { if (!tip && asked === k && panel) { asked = -1; ask(); } }, 1500); } else { const g = TABLE.D.g; setTimeout(() => { if (asked !== k || !g || g.turn !== 0) return; const m = BOT108.search(g, 0, Math.random, 900, () => performance.now(), 14000, peek()); msg({ t: 'tip', a: m.a, c: m.c, s: m.s, v: m.v }); }, 60); }
}
function draw() {
  const v = V(); if (!v?.v) return; self.VOICE?.gate(); const g = v.v, h = v.h; $('#mTip')?.classList.toggle('ac', panel && !!h); $('#mVc')?.classList.toggle('ac', !!self.VOICE?.on);
  v.seats.forEach((x, i) => { const e = $('#p' + i + ' .pkc'); if (!e) return; const p = S.get('opx', 0) ? null : h?.p?.[i]; e.innerHTML = (x.pk ? '<b class="pe">👁</b>' : x.hx ? '<b class="pe">💡</b>' : '') + (p ? p.slice().sort((a, b) => suitOf(a) - suitOf(b) || rankOf(a) - rankOf(b)).slice(0, 14).map(mini).join('') : ''); });
  if (g.turn !== v.me) { tip = null; asked = -1; } if (panel && h) ask(); mark();
  let e = $('#hp'); if (!panel || !h) return e?.remove(); if (!e) { e = document.createElement('div'); e.id = 'hp'; $('#game').append(e); e.onclick = z => { const b = z.target.closest('button'); if (!b) return; if ('x' in b.dataset) { panel = false; draw(); } if ('do' in b.dataset) doTip(); if ('one' in b.dataset) { TABLE.act('say'); b.remove(); } if ('ox' in b.dataset) { S.put('opx', S.get('opx', 0) ? 0 : 1); draw(); } if ('b' in b.dataset) buyHelp(); if ('hx' in b.dataset) H20.buyX(); }; }
  const n = Array(36).fill(g.o.packs), gone = Array(36).fill(0); for (const c of h.pile) { n[c]--; gone[c]++; } for (const c of g.hand) n[c % 36]--;
  const off = S.get('opx', 0), opp = h.cash ? `<button class="btn gh hob" data-hx>💡 ${t('hxT')}</button>` : h.eye === 0 ? `<p class="nt">${t('hxNo')}</p>` : h.p && off ? `<button class="btn gh hob" data-ox>${t('opS')}</button>` : h.p ? `<button class="btn gh hob ox" data-ox>${t('opH')}</button><div class="hop"><p class="ht">👁 ${t('hpOpp')}</p>${h.p.map((p, i) => p ? `<p class="ho"><b>${esc(v.seats[i].name)}</b> ${p.slice().sort((a, b) => suitOf(a) - suitOf(b) || rankOf(a) - rankOf(b)).map(mini).join('')}</p>` : '').join('')}</div>` : `<button class="btn gh hob" data-b>👁 ${t('hpOpen')}</button>`;
  const best = h.cash ? `<p class="nt">${t('hpCash')}</p>` : `<div class="hb"><small>${t('hpBest')}</small><b>${g.turn !== v.me ? t('hpWait') : tip ? tip.a === 'play' ? t('hpPlay', { c: nameC(tip.c) }) + (tip.s != null && TABLE.w(tip.c) ? ' → ' + '♠♥♣♦'[tip.s] : '') : t(tip.a === 'draw' ? 'hpDraw' : 'hpPass') : t('hpThink')}</b>${tip && g.turn === v.me ? `<button class="btn sm go" data-do>${t('hpDo')}</button>` : ''}${tip?.v > 0 && g.turn === v.me ? `<small class="h1">${t('hpW', { n: Math.min(99, Math.round(tip.v * 100)) })}</small>` : ''}${say2() ? `<small class="h1">+ «${t('say1')}»</small>` : ''}</div>${say1() ? `<button class="btn one h1b" data-one>${t('say1')}</button>` : ''}${opp}${h.top != null ? `<p class="ht">${t('hpTop')}: ${mini(h.top)}</p>` : ''}`;
  const y = e.scrollTop; e.innerHTML = `<div class="hh0"><b>💡 ${t('hpT')}</b><button data-b>⭐</button><button data-x aria-label="${t('close')}">${C.ln('x')}</button></div>${best}<table><tr><td></td>${C.RN.map(r => `<th>${r}</th>`).join('')}</tr>${[1, 3, 0, 2].map(s => `<tr><th class="s${s}">${'♠♥♣♦'[s]}</th>${[...Array(9)].map((_, r) => { const k = s * 9 + r; return `<td class="${n[k] > 0 ? '' : 'z'}">${n[k] > 0 ? n[k] : gone[k] ? '✕' : '·'}</td>`; }).join('')}</tr>`).join('')}</table><p class="nt">${t('hpLeft')}: ${n.reduce((a, x) => a + Math.max(0, x), 0)} · ✕ ${t('hpGone')}: ${h.pile.length}</p>`; e.scrollTop = y;
}
function mark() { document.querySelectorAll('#hd .card').forEach(x => x.classList.toggle('best', panel && tip?.a === 'play' && +x.dataset.c === tip.c)); $('#ac')?.classList.toggle('best', panel && tip?.a === 'draw'); $('#ps')?.classList.toggle('best', panel && tip?.a === 'pass'); $('#o1')?.classList.toggle('best', panel && (say2() || say1())); }
/* 2 ta karta qolganda yurishdan oldin «1 ta qoldi» ham aytiladi; bitta qolib aytilmagan boʻlsa, alohida tugma */
const say2 = () => { const v = V(), g = v?.v; return !!g && g.phase === 'play' && tip?.a === 'play' && g.turn === v.me && g.hand.length === 2; }, say1 = () => { const v = V(), g = v?.v; return !!g && g.phase === 'play' && g.hand.length === 1 && g.said !== v.me; };
function doTip() { if (!tip || !TABLE.mine()) return; const m = tip, one = say2(); tip = null; if (one) TABLE.act('say'); if (m.a === 'play') TABLE.play(m.c, TABLE.w(m.c) ? m.s : undefined); else TABLE.act(m.a, { m: 1 }); }
const toggle = () => { if (!has()) return buyHelp(); panel = !panel; asked = -1; if (panel && !V()?.h && !TABLE.D.on) TABLE.D.act('_'); draw(); };

/* ---------- 2. Hammaga yoki bitta odamga gapirish ---------- */
let hold = null, wasHeld = 0, temp = false; const wv = new Map();
async function talk(to) {
  const v = V(); if (!TABLE.D?.on || !v || hold) return; const x = to < 0 ? null : v.seats[to]; if (to >= 0 && (!x?.uid || x.bot)) return; if (!TABLE.humans().some(q => q.uid !== NET.me.id)) return APP.toast(t('nobody'));
  const me = hold = { to }; S.buzz(20); document.body.classList.add('tk'); $(to < 0 ? '#mAll' : '#p' + to)?.classList.add('hold'); APP.toast(to < 0 ? t('talkA') : t('talkOne', { n: x.name }));
  if (!TABLE.cl) await TABLE.media('audio'); const R = TABLE.rtc; if (!R || hold !== me) return; await R.setOnly(to < 0 ? '*' : x.uid); if (!R.tr.audio) { temp = true; await TABLE.track('audio'); } if (hold !== me) return end(); TABLE.D.quiet({ a: 'spk', to, on: 1, v: !!R.tr.video }); wave(v.me, to, true);
}
async function end() { const h = hold; hold = null; wasHeld = Date.now(); document.body.classList.remove('tk'); document.querySelectorAll('.hold').forEach(e => e.classList.remove('hold')); const R = TABLE.rtc, v = V(); if (h) { TABLE.D?.quiet?.({ a: 'spk', to: h.to, on: 0 }); if (v) wave(v.me, h.to, false); } if (R) { if (temp && R.tr.audio) await TABLE.track('audio'); temp = false; await R.setOnly(null); } }
function wave(i, to, on) { if (on) wv.set(i, { to, t: Date.now() }); else wv.delete(i); if (wv.size) loop(); }
let raf = 0; const mid = i => { const e = $('#p' + i + ' .av'), g = $('#game'); if (!e || !g) return null; const r = e.getBoundingClientRect(), b = g.getBoundingClientRect(); return [r.left - b.left + r.width / 2, r.top - b.top + r.height / 2]; };
/* ovozga oʻxshab tebranadigan chiziq */
function loop() {
  cancelAnimationFrame(raf); const g = $('#game'); if (!g || g.hidden || !wv.size) return $('#wv')?.remove(); let s = $('#wv'); if (!s) { g.insertAdjacentHTML('beforeend', '<svg id="wv" aria-hidden="true"></svg>'); s = $('#wv'); }
  const T0 = performance.now() / 1000; let h = ''; for (const [i, w] of wv) { if (Date.now() - w.t > 9e4) { wv.delete(i); continue; } const a = mid(i); if (!a) continue; if (w.to < 0) { for (let k = 0; k < 3; k++) { const q = (T0 * .9 + k / 3) % 1; h += `<circle cx="${a[0]}" cy="${a[1]}" r="${24 + q * 60}" stroke-opacity="${(1 - q) * .9}"/>`; } continue; } const b = mid(w.to); if (!b) continue;
    const dx = b[0] - a[0], dy = b[1] - a[1], L = Math.hypot(dx, dy) || 1, nx = -dy / L, ny = dx / L; for (const [c, am, sp, wd] of [['g', 11, 9, 5], ['w', 7, -12, 2.2]]) { let d = ''; for (let k = 0; k <= 60; k++) { const q = k / 60, A = Math.sin(q * Math.PI) * am * (.55 + .45 * Math.sin(T0 * 5 + q * 4)) * Math.sin(q * L / 13 - T0 * sp); d += (k ? 'L' : 'M') + (a[0] + dx * q + nx * A).toFixed(1) + ' ' + (a[1] + dy * q + ny * A).toFixed(1); } h += `<path class="${c}" d="${d}" stroke-width="${wd}"/>`; } }
  s.innerHTML = h; raf = requestAnimationFrame(loop);
}
let pt; addEventListener('pointerdown', e => { if (!TABLE.open) return; const p = e.target.closest('#ops [data-p]'), a = e.target.closest('#mAll'); if (!p && !a) return; clearTimeout(pt); pt = setTimeout(() => talk(a ? -1 : +p.dataset.p), a ? 120 : 380); }, { passive: true });
const up = () => { clearTimeout(pt); if (hold) end(); }; addEventListener('pointerup', up); addEventListener('pointercancel', up); addEventListener('blur', up); addEventListener('contextmenu', e => { if (e.target.closest('#game')) e.preventDefault(); });

function msg(d) { if (d.t === 'spk') return wave(d.i, d.to, !!d.on); if (d.t === 'tip') { tip = d; draw(); } }
function frame() {
  $('#mTip').onclick = toggle; $('#mInv').onclick = () => PLAY.invite(); $('#mVc').onclick = () => self.VOICE?.toggle(); const a = $('#mAll'); if (a) a.onclick = () => { if (Date.now() - wasHeld > 500) APP.toast(t('talkAll') + '. ' + t('talkHint')); };
  if (TABLE.D.on && !S.get('eyeok', 0)) { S.put('eyeok', 1); setTimeout(() => TABLE.open && $('#dlg').hidden && eyeInfo(), 900); }
}
/* Suhbat oynasida qizil chet: administrator hozir ichkarida */
let mx; function mod(on) { $('#app').classList.toggle('modx', !!on); clearTimeout(mx); if (on) mx = setTimeout(() => $('#app').classList.remove('modx'), 16000); }
self.H14 = { local, draw, frame, msg, eye, eyeInfo, mod, buyHelp, toggle, dt, has, held: () => !!hold || Date.now() - wasHeld < 400, media() { self.VOICE?.gate?.(); }, off() { hold = null; wv.clear(); tip = null; asked = -1; } };

/* ---------- 3. Kichik oyna: surish va oʻlchamini oʻzgartirish (qoʻngʻiroq, brauzer) ---------- */
self.FLOAT = function (e, key, o = {}) {
  const lim = () => ({ w: innerWidth, h: innerHeight }), min = o.min || 72, ratio = o.ratio || 1.25; let p = S.get(key, null) || { x: 1e4, y: o.y ?? 120, w: o.w || 104 };
  const put = () => { const L = lim(); p.w = Math.max(min, Math.min(L.w - 12, p.w)); const h = p.w * ratio; p.x = Math.max(6, Math.min(L.w - p.w - 6, p.x)); p.y = Math.max(6, Math.min(L.h - h - 6, p.y)); e.style.cssText = `left:${p.x}px;top:${p.y}px;width:${p.w}px;height:${h}px;right:auto;bottom:auto`; o.move?.({ x: p.x, y: p.y, w: p.w, h }); }, P = new Map(); let st = null, moved = false;
  const pts = () => [...P.values()], dist = () => { const [a, b] = pts(); return Math.hypot(a.x - b.x, a.y - b.y); };
  e.onpointerdown = z => { if (z.target.closest('[data-nodrag]')) return; P.set(z.pointerId, { x: z.clientX, y: z.clientY }); e.setPointerCapture?.(z.pointerId); moved = false; st = { x: z.clientX, y: z.clientY, px: p.x, py: p.y, w: p.w, rs: !!z.target.closest('[data-rs]'), d: P.size > 1 ? dist() : 0 }; };
  e.onpointermove = z => { if (!P.has(z.pointerId) || !st) return; P.set(z.pointerId, { x: z.clientX, y: z.clientY }); if (P.size > 1) { p.w = st.w * dist() / (st.d || 1); moved = true; return put(); } const dx = z.clientX - st.x, dy = z.clientY - st.y; if (Math.hypot(dx, dy) > 7) moved = true; if (!moved) return; if (st.rs) p.w = st.w + dx; else { p.x = st.px + dx; p.y = st.py + dy; } put(); };
  e.onpointerup = e.onpointercancel = z => { P.delete(z.pointerId); if (!P.size && st) { st = null; S.put(key, p); if (!moved && !z.target.closest('[data-rs]')) o.tap?.(); } }; put(); return { put, free() { e.onpointerdown = e.onpointermove = e.onpointerup = e.onpointercancel = null; e.style.cssText = ''; } };
};
})();
