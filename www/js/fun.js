/* Stoldagi stiker, reaksiya, sovgʻa; rozilik bilan ovoz-video; shikoyat; missiyalar */
(function () {
'use strict';
const $ = s => document.querySelector(s), C = CARDS, S = STORE, N = NET, { esc, fmt } = TABLE, PKS = Object.keys(CAT.PK);
const calm = matchMedia('(prefers-reduced-motion:reduce)'), V = () => TABLE.V, on = () => TABLE.D?.on, im = (f, c = '') => `<img class="${c}" src="img/st/${f}.webp" alt="" draggable="false">`;
let tab = 'st', pk = 's1', to = -1;
const own = p => p === 's1' || !!N.me?.inv?.includes(p) && N.has;
const nameOf = i => TABLE.name(i), cost = i => i.s ? `${C.icon('star', 'dks')} ${fmt(i.s)}` : `${C.icon('bit')} ${TABLE.short(i.b)}`;

/* ---- 1. Panel: stikerlar, reaksiyalar, sovgʻalar ---- */
function close() { $('#fp')?.remove(); }
function panel() { if ($('#fp')) return close(); const e = document.createElement('div'); e.id = 'fp'; $('#game').append(e); e.onclick = click; draw(); }
function draw() {
  const e = $('#fp'), v = V(); if (!e || !v) return; const L = v.seats.map((x, i) => i).filter(i => i !== v.me && !v.seats[i].quit && (tab !== 'gf' || v.seats[i].uid)); if (!L.includes(to)) to = L.includes(v.v?.turn) ? v.v.turn : L[0] ?? -1;
  const T = [['st', 'stkT'], ['rx', 'rxT'], ...(on() ? [['gf', 'gfT']] : [])];
  const who = L.length > 1 ? `<div class="fw"><span>${t('toW')}</span>${L.slice(0, 40).map(i => `<button data-to="${i}" aria-pressed="${i === to}" aria-label="${esc(nameOf(i))}">${C.avatar(v.seats[i].av)}</button>`).join('')}</div>` : '';
  let h = ''; if (tab === 'st') h = `<div class="fk">${PKS.map(p => `<button data-pk="${p}" aria-pressed="${p === pk}" aria-label="${t(p)}">${im(CAT.PK[p][0])}${own(p) ? '' : '<i>🔒</i>'}</button>`).join('')}</div><p>${t(pk)}</p><div class="fg">${CAT.PK[pk].map((f, i) => `<button data-st="${pk}-${i}">${im(f)}</button>`).join('')}</div>${own(pk) ? '' : lock(pk)}`;
  if (tab === 'rx') h = `${who}<div class="fg r">${CAT.RX.map(([id, f, n]) => `<button data-rx="${id}">${im(f)}<small>${t(n)}</small></button>`).join('')}</div><p class="fc">${C.icon('bit')} ${CAT.RXP}</p>`;
  if (tab === 'gf') h = L.length ? `${who}<div class="fg g">${CAT.ITEMS.filter(i => i.k === 'gift').map(i => `<button data-gf="${i.id}">${im(CAT.GF[i.id])}<small>${t(i.id)}</small><b>${cost(i)}</b></button>`).join('')}</div>` : `<p class="fc">${t('noFr')}</p>`;
  const y = e.querySelector('.fb0')?.scrollTop || 0; e.innerHTML = `<div class="ft">${T.map(([k, n]) => `<button data-tb="${k}" aria-pressed="${k === tab}">${t(n)}</button>`).join('')}<button class="fx" data-x aria-label="${t('close')}">${C.ln('x')}</button></div><div class="fb0">${h}</div>`; e.querySelector('.fb0').scrollTop = y;
}
const lock = p => { const i = CAT.ITEMS.find(x => x.id === p); return `<button class="btn gold" data-buy="${p}">${t('buyB')} · ${cost(i)}</button>`; };
async function click(e) {
  const b = e.target.closest('button'); if (!b) return; const d = b.dataset; if ('x' in d) return close(); if (d.tb) { tab = d.tb; return draw(); } if (d.pk) { pk = d.pk; return draw(); } if (d.to) { to = +d.to; return draw(); }
  if (d.buy) return buy(d.buy); if (d.st) { if (!own(d.st.split('-')[0])) return buy(d.st.split('-')[0]); close(); if (on()) TABLE.D.send({ a: 'chat', k: 's', x: d.st }); else TABLE.bubble({ i: V().me, k: 's', x: d.st }); return; }
  if (d.rx) { if (to < 0) return; const bit = on() ? N.me.bit : S.me.bit; if (bit < CAT.RXP) return APP.toast(t('noFunds')); close(); if (on()) return TABLE.D.send({ a: 'rx', to, id: d.rx }); S.me.bit -= CAT.RXP; S.save(); return rx({ i: V().me, to, id: d.rx }); }
  if (d.gf) { const g = CAT.ITEMS.find(i => i.id === d.gf); if (g.s > N.me.star) return APP.toast(t('needStar', { n: fmt(g.s - N.me.star) })); if (g.b > N.me.bit) return APP.toast(t('noFunds')); const go = () => { close(); TABLE.D?.send?.({ a: 'gift', to, id: d.gf }); }; if (!g.s || g.s < 100) return go();
    APP.dlg(`<div class="pf"><span class="gfb">${im(CAT.GF[g.id])}</span><h2>${t(g.id)}</h2><p>${cost(g)} → ${esc(nameOf(to))}</p></div><button class="btn gold" data-y>${t('send')}</button><button class="btn gh" data-n>${t('cancel')}</button>`, z => { const q = z.target.closest('button'); if (!q) return; APP.dlg(); if ('y' in q.dataset) go(); }); }
}
async function buy(p) { if (!N.ok) return APP.toast(t(N.has ? 'offl' : 'noServer')); const i = CAT.ITEMS.find(x => x.id === p); if (i.s > N.me.star) return APP.toast(t('needStar', { n: fmt(i.s - N.me.star) })); if (i.b > N.me.bit) return APP.toast(t('noFunds')); APP.dlg(`<h2>${t(p)}</h2><p>${cost(i)}</p><button class="btn gold" data-y>${t('buyB')}</button><button class="btn gh" data-n>${t('cancel')}</button>`, async z => { const q = z.target.closest('button'); if (!q) return; APP.dlg(); if ('y' in q.dataset && await N.run('buy', { id: p })) { S.sfx('win'); draw(); } }); }

/* ---- 2. Harakatlar: reaksiya uchib boradi, sovgʻa butun ekranda ochiladi ---- */
const mid = i => { const e = $('#p' + i + ' .av') || $('#p' + i), g = $('#game'); if (!e || !g) return null; const r = e.getBoundingClientRect(), b = g.getBoundingClientRect(); return { x: Math.max(30, Math.min(b.width - 30, r.left - b.left + r.width / 2)), y: r.top - b.top + r.height / 2, e, w: b.width, h: b.height }; };
const put = (h, c, x, y) => { const e = document.createElement('div'); e.className = c; e.innerHTML = h; e.style.left = x + 'px'; e.style.top = y + 'px'; $('#game').append(e); return e; };
const HIT = { r6: 1, r7: 1, r8: 1, r9: 1, ra: 1 };
function rx(o) {
  const f = CAT.RX.find(x => x[0] === o.id), a = mid(o.i), b = mid(o.to); if (!f || !a || !b) return; const n = f[1]; S.sfx('say');
  const e = put(im(n), 'fxi', b.x, b.y), dx = a.x - b.x, dy = a.y - b.y, lift = -Math.min(170, 60 + Math.hypot(dx, dy) * .3), spin = HIT[o.id] ? 540 : 0, T = calm.matches ? 1 : 850;
  e.animate([{ transform: `translate(${dx}px,${dy}px) scale(.5) rotate(0)` }, { transform: `translate(${dx * .5}px,${dy * .5 + lift}px) scale(1.25) rotate(${spin * .5}deg)`, offset: .5, easing: 'ease-in' }, { transform: `translate(0,0) scale(1) rotate(${spin}deg)` }], { duration: T, easing: 'ease-out' }).onfinish = () => {
    if (o.to === V()?.me) S.buzz(HIT[o.id] ? [40, 30, 40] : 25); if (!calm.matches) b.e.animate(HIT[o.id] ? [0, -9, 8, -6, 4, 0].map(x => ({ transform: `translateX(${x}px) rotate(${x}deg)` })) : [{ transform: 'scale(1)' }, { transform: 'scale(1.18)' }, { transform: 'scale(1)' }], { duration: 480 });
    e.animate([{ transform: 'scale(1)' }, { transform: 'scale(2)' }, { transform: 'scale(1.8)' }], { duration: 300, fill: 'forwards' });
    if (!calm.matches) for (let k = 0; k < 6; k++) { const q = put(im(n), 'fxi s', b.x, b.y), w = Math.PI * 2 * k / 6 + .3; q.animate([{ transform: 'scale(.4)', opacity: 1 }, { transform: `translate(${Math.cos(w) * 88}px,${Math.sin(w) * 88 + (HIT[o.id] ? 46 : -22)}px) scale(.62)`, opacity: 0 }], { duration: 900 + k * 60, easing: 'cubic-bezier(.2,.7,.4,1)', fill: 'forwards' }).onfinish = () => q.remove(); setTimeout(() => q.remove(), 2200); }
    setTimeout(() => { e.animate([{ opacity: 1, transform: 'scale(1.8)' }, { opacity: 0, transform: 'translateY(-50px) scale(1.3)' }], { duration: 420, fill: 'forwards' }).onfinish = () => e.remove(); }, 1500); setTimeout(() => e.remove(), 2600);
  };
}
function gift(o) {
  const f = CAT.GF[o.id], b = mid(o.to); if (!f || !$('#game')) return; $('#gfx')?.remove(); const e = document.createElement('div'); e.id = 'gfx'; e.innerHTML = `<i class="ray"></i>${im(f, 'gm')}<p>${t('sentTo', { a: esc(nameOf(o.i)), b: esc(nameOf(o.to)), g: `<b>${t(o.id)}</b>` })}</p>`; $('#game').append(e); S.sfx('win'); if (o.to === V()?.me) S.buzz([60, 50, 120]);
  setTimeout(() => { const g = e.querySelector('.gm'), r = g?.getBoundingClientRect(), q = $('#game')?.getBoundingClientRect(); if (g && b && !calm.matches) g.animate([{ transform: 'none' }, { transform: `translate(${b.x - (r.left - q.left + r.width / 2)}px,${b.y - (r.top - q.top + r.height / 2)}px) scale(.2)`, opacity: .2 }], { duration: 600, easing: 'ease-in', fill: 'forwards' }); e.classList.add('out'); setTimeout(() => e.remove(), 620); }, 3000);
}

/* ---- 3. Ovoz va video: faqat rozilik bilan ---- */
function ask(o) {
  const v = V(); if (!v || v.seats[v.me]?.cl) return APP.toast(t('joinC', { n: nameOf(o.i) })); $('#askc')?.remove(); const e = document.createElement('div'); e.id = 'askc'; e.setAttribute('role', 'alertdialog'); S.sfx('turn'); S.buzz([80, 60, 80]);
  e.innerHTML = `${C.avatar(v.seats[o.i].av)}<b>${t(o.v ? 'askV' : 'askA', { n: esc(nameOf(o.i)) })}</b><div class="rw"><button class="btn go" data-k="v">${t('yesV')}</button><button class="btn" data-k="a">${t('yesA')}</button><button class="btn" data-k="n">${t('noC')}</button></div>`; $('#game').append(e); const x = setTimeout(() => e.remove(), 30000);
  e.onclick = z => { const k = z.target.closest('[data-k]')?.dataset.k; if (!k) return; clearTimeout(x); e.remove(); if (k === 'n') return TABLE.D?.send?.({ a: 'ok', y: 0 }); TABLE.D?.send?.({ a: 'ok', y: 1 }); TABLE.joined(k === 'v'); };
}

/* ---- 4. Shikoyat: ekran surati (video kadri, stol, chat) ---- */
function snap({ vid, title, seats = [], lines = [] }) {
  const c = document.createElement('canvas'), W = c.width = 720, H = c.height = 1180, x = c.getContext('2d'); x.fillStyle = '#10201f'; x.fillRect(0, 0, W, H); x.fillStyle = '#f0b63a'; x.font = '700 28px sans-serif'; x.fillText('108 (101) Card club · ' + new Date().toLocaleString('uz'), 24, 44); x.fillStyle = '#fff'; x.fillText(String(title).slice(0, 44), 24, 84);
  let y = 108; if (vid?.videoWidth) { const k = Math.min(W / vid.videoWidth, 620 / vid.videoHeight), w = vid.videoWidth * k, h = vid.videoHeight * k; try { x.drawImage(vid, (W - w) / 2, y, w, h); y += h + 26; } catch { } } else { x.fillStyle = '#9db5ae'; x.font = '24px sans-serif'; x.fillText('(kamera oʻchiq edi)', 24, y + 26); y += 62; }
  x.font = '24px sans-serif'; x.fillStyle = '#cfe0d6'; for (const l of seats.slice(0, 8)) { x.fillText(String(l).slice(0, 54), 24, y += 32); } y += 18; x.fillStyle = '#fff'; for (const l of lines.slice(-14)) { if (y > H - 30) break; x.fillText(String(l).slice(0, 56), 24, y += 34); } const o = document.createElement('canvas'); o.width = W; o.height = Math.min(H, y + 30); o.getContext('2d').drawImage(c, 0, 0); return new Promise(r => o.toBlob(r, 'image/jpeg', .8));
}
const why = (L, go, note = true) => { let w = 'rp1', who = L.length === 1 ? L[0].id : null; const h = () => `<h2>${t('repQ')}</h2>${L.length > 1 ? `<p>${t('pickW')}</p><div class="chips">${L.map(x => `<button data-w="${esc(x.id)}" aria-pressed="${x.id === who}">${esc(x.n)}</button>`).join('')}</div>` : `<p><b>${esc(L[0].n)}</b></p>`}<div class="chips">${['rp1', 'rp2', 'rp3', 'rp4'].map(k => `<button data-r="${k}" aria-pressed="${k === w}">${t(k)}</button>`).join('')}</div><input class="in dk0" id="rpx" maxlength="200" placeholder="${t('repT')}">${note ? `<p class="nt">${t('repN')}</p>` : ''}<button class="btn go" data-ok ${who === null ? 'disabled' : ''}>${t('send')}</button><button class="btn gh" data-x>${t('cancel')}</button>`;
  const f = e => { const b = e.target.closest('button'); if (!b) return; const d = b.dataset; if ('x' in d) return APP.dlg(); const v = $('#rpx').value; if (d.w !== undefined) who = L.find(x => String(x.id) === d.w).id; if (d.r) w = d.r; if ('ok' in d) { APP.dlg(); return go(who, `${I18N.D[w][0]}${v.trim() ? ': ' + v.trim() : ''}`); } APP.dlg(h(), f); $('#rpx').value = v; }; APP.dlg(h(), f); };
async function report() {
  const v = V(); if (!on() || !v) return; const L = v.seats.map((x, i) => ({ id: i, n: x.name, uid: x.uid })).filter(x => x.uid && x.id !== v.me); if (!L.length) return APP.toast(t('compP'));
  /* kadr shu zahoti olinadi, keyin sabab soʻraladi */
  const shots = new Map(await Promise.all(L.slice(0, 8).map(async x => [x.id, await snap({ vid: TABLE.video(x.uid), title: x.n, seats: v.seats.map((q, i) => `${q.name}${q.cam ? ' · kamera' : ''}${q.mic ? ' · mikrofon' : ''}${i === v.v?.turn ? ' · navbat' : ''}`), lines: TABLE.say.filter(q => q.k !== 's').map(q => q.n + ': ' + q.x) })])));
  why(L, async (i, w) => { const b = shots.get(i), m = b && await N.upload(b, 'dalil.jpg'); TABLE.D?.send?.({ a: 'rep', i, why: w, med: m?.id || '' }); });
}

/* ---- 5. Missiyalar: 300 bosqich, 25 tadan sahifada ---- */
const lvl = () => N.has && N.me ? N.me.mis || 0 : S.me.mis || 0, goal = m => t('mk_' + m.k, { n: m.n, x: m.x }), prize = m => `+${fmt(m.bit)} ${t('bit')}${m.star ? ` · +${m.star} ⭐` : ''}`;
let mpg = -1; SOC.G.mp = v => { mpg = +v; };
SOC.P.mis = async () => {
  const L = lvl(), nx = Math.min(CAT.MIS, L + 1), pg = mpg < 0 ? Math.floor((nx - 1) / 25) : mpg;
  setTimeout(() => ($('.ms1.nw')?.scrollIntoView({ block: 'center' }), $('.mps [aria-pressed=true]')?.scrollIntoView({ inline: 'center', block: 'nearest' })), 60);
  return `<div class="pg"><div class="big"><strong>${L}</strong><div>${t('misOf', { n: L })}<div class="pb" style="margin-top:8px"><i style="width:${L / CAT.MIS * 100}%"></i></div></div></div><div class="seg mps" data-g="mp">${[...Array(CAT.MIS / 25)].map((_, i) => `<button data-v="${i}" aria-pressed="${i === pg}">${i * 25 + 1}–${i * 25 + 25}${L >= i * 25 + 25 ? ' ✓' : ''}</button>`).join('')}</div><div>${[...Array(25)].map((_, i) => { const k = pg * 25 + i + 1, m = CAT.mis(k); return `<div class="ms1 ${k <= L ? 'ok' : k === nx ? 'nw' : 'lk'}"><b class="mn">${k <= L ? '✓' : k}</b><span class="rt"><b>${goal(m)}</b><small>${t('misInf', { n: m.n, p: m.pct, d: m.deal })}</small><small class="mp">${prize(m)}</small></span>${k <= nx ? `<button class="btn sm ${k === nx ? 'go' : ''}" data-mis="${k}">${t(k === nx ? 'misGo' : 'again')}</button>` : ''}</div>`; }).join('')}</div></div>`;
};
async function mis(L) { const m = CAT.mis(L); if (N.has && N.me) { if (!N.ok) return APP.toast(t('offl')); const r = await N.run('mis', { L }); if (r) TABLE.enter(r.id); return; } APP.begin({ n: m.n, team: 0, ts: 2, deal: m.deal, packs: Math.max(m.packs || 1, E108.minPacks(m.n, m.deal)), mode: m.mode, stake: 0, level: 'pct', pct: m.pct, mis: L }); }
/* natija: server yoki telefondagi hisob */
let last = null; const misGot = d => { last = d; if (d.nw) { S.sfx('win'); if (!N.has || !N.me) { S.me.mis = d.L; S.me.bit += d.bit; S.save(); } } const e = $('#msr'); if (e) e.innerHTML = misHtml(); };
const misHtml = () => { const d = last; if (!d) return ''; return `<p class="${d.ok ? 'pay' : 'nt'}">${t('misN', { n: d.L })}: ${t(d.ok ? 'misOk' : 'misNo')}${d.nw ? `<br>${prize({ bit: d.bit, star: d.star })}` : ''}</p>${d.ok && d.L < CAT.MIS ? `<button class="btn go" data-a="mis" data-l="${d.L + 1}">${t('misNx')}</button>` : `<button class="btn go" data-a="mis" data-l="${d.L}">${t('again')}</button>`}`; };
N.on('mis', misGot);

/* ---- 6. Admin ogohlantirishi va cheklovlar ---- */
function warn(L) { if (!L.length) return; S.sfx('bad'); APP.dlg(`<div class="pf"><span class="gfb wn">⚠️</span><h2>${t('warnT')}</h2>${L.map(x => `<p><b>${esc(x.x)}</b></p>`).join('')}<p class="nt">${t('warnN')}</p></div><button class="btn go" data-y>${t('warnOk')}</button>`, e => { if (e.target.closest('[data-y]')) { APP.dlg(); N.do('warnok'); } }); }
N.on('warn', d => warn([d])); N.on('warns', d => warn(d.list)); N.on('lim', d => { const n = Date.now(); if (N.me) N.me.lim = d.lim; if (d.lim.cam > n) APP.toast(t('limCam')); if (d.lim.mic > n) APP.toast(t('limMic')); });
self.FUN = { panel, close, rx, gift, ask, report, snap, why, mis, misGot, misHtml, newMis() { last = null; }, goal, PKS, own };
})();
