/* Kamera oldida qoʻl bilan boshqarish. Kursor – qoʻl; ikki barmoqni qisish – bosish; kartani qisib yuqoriga tortish – yurish.
   Qoʻlni chap-oʻngga surish – kartani tanlash, silkitish – shu kartani yurish, musht – pas, qarsak yoki baland koʻtarilgan kaft – karta olish,
   bitta barmoq – «1 ta qoldi». Surat ham, ovoz ham telefondan chiqmaydi. */
(function () {
'use strict';
const S = STORE, $ = s => document.querySelector(s), C = CARDS, FL = ['hand.wasm.gz', 'hand.task'], HOLD = { fist: 700, need: 700, open: 900, point: 900 };
let st = 'off', eng = null, wk = null, busy = 0, vid = null, stream = null, run = null, dl = -1, cur = null, down = null, hold = null, q = 0, tries = 0, lastSeen = 0, raf = 0, W = 1, H = 1, stat = { n: 0, ms: 0, t: 0, fps: 0 };
/* ---------- fayl: bir marta yuklanadi, keyin internetsiz ---------- */
const db = () => new Promise((r, j) => { const o = indexedDB.open('go108-ovoz', 1); o.onupgradeneeded = () => o.result.createObjectStore('f'); o.onsuccess = () => r(o.result); o.onerror = () => j(o.error); }), tx = async (m, f) => { const d = await db(); return new Promise((r, j) => { const x = d.transaction('f', m), y = f(x.objectStore('f')); x.oncomplete = () => { d.close(); r(y?.result); }; x.onerror = x.onabort = () => j(x.error); }); };
const get = k => tx('readonly', s => s.get(k)).catch(() => null), hex = b => [...new Uint8Array(b)].map(x => x.toString(16).padStart(2, 0)).join('');
async function files(ask) {
  const face = ask === 'face', FILES = face ? ['hand.wasm.gz', 'face.task'] : FL; if (face) ask = 0;
  const A = await Promise.all(FILES.map(n => get('h:' + n))); if (A.every(Boolean)) return A; if (ask) return null; dl = 0; paint(); try {
    const base = NET.base + '/ovoz/', L = (await (await fetch(base + 'list.json', { cache: 'no-cache' })).json())[face ? 'face' : 'hand'], all = L.reduce((a, x) => a + x.b, 0); let got = 0;
    for (const f of L) { if (await get('h:' + f.n)) continue; const r = await fetch(base + f.n + '?' + f.h.slice(0, 8)); if (!r.ok) throw Error(r.status); const rd = r.body.getReader(), P = []; let n = 0; for (;;) { const { done, value } = await rd.read(); if (done) break; P.push(value); n += value.length; dl = Math.floor((got + n) / all * 100); paint(); } const b = new Blob(P); if (hex(await crypto.subtle.digest('SHA-256', await b.arrayBuffer())) !== f.h) throw Error('hash'); await tx('readwrite', s => s.put(b, 'h:' + f.n)); got += f.b; }
    navigator.storage?.persist?.().catch(() => { }); return await Promise.all(FILES.map(n => get('h:' + n)));
  } catch (e) { console.warn('qoʻl', e); APP.toast(t(navigator.onLine === false ? 'offl' : 'hnErr')); return null; } finally { dl = -1; paint(); }
}
/* ---------- model: bitta alohida oqim; videokartada ishlamasa protsessorda ---------- */
function model(F, face, dg = S.get('hnd', 'GPU')) {
  return new Promise(async (ok, no) => {
    const wasm = await new Response(F[0].stream().pipeThrough(new DecompressionStream('gzip'))).arrayBuffer(), mdl = await F[1].arrayBuffer(), w = new Worker('hand/worker.js', { type: 'module' }), z = setTimeout(() => bad('vaqt'), 40000);
    const bad = e => { clearTimeout(z); w.terminate(); console.warn('qoʻl modeli', dg, e); if (dg === 'GPU') { S.put('hnd', 'CPU'); model(F, face, 'CPU').then(ok, no); } else no(Error(e)); }; w.onerror = e => bad(e.message);
    w.onmessage = ({ data: m }) => { if (m.type === 'ready') { clearTimeout(z); w.onerror = null; S.put('hnd', dg); HANDS.delegate = dg; ok(w); } else if (m.type === 'failed') bad(m.error); else { busy = 0; if (m.type === 'result') got(m); } }; w.postMessage({ type: 'init', wasm, model: mdl, delegate: dg, face }, [wasm, mdl]);
  });
}
/* ---------- kamera: suhbat ketayotgan boʻlsa oʻsha kameraning nusxasi ---------- */
const live = x => x?.readyState === 'live' ? x : null, callV = () => live(TABLE.rtc?.tr?.video) || live(SOC.call?.rtc?.tr?.video), share = () => { const x = st !== 'off' && !HANDS.fake && live(stream?.getVideoTracks()[0]); return x ? x.clone() : null; };
async function camera() { const c = callV(); return HANDS.fake || (c ? new MediaStream([c.clone()]) : await navigator.mediaDevices.getUserMedia({ audio: false, video: { facingMode: 'user', width: { ideal: 640 }, height: { ideal: 480 }, frameRate: { ideal: 30, min: 12 } } })); }
async function start() {
  if (st !== 'off') return; const F0 = await files(true); if (!F0) return offer(); st = 'load'; const me = run = {}; paint();
  try {
    const s = await camera(); if (run !== me) return s.getTracks().forEach(x => x.stop()); stream = s; vid = document.createElement('video'); vid.muted = vid.playsInline = true; vid.srcObject = s; await vid.play(); s.getVideoTracks()[0].onended = () => { if (run === me) { stop(); setTimeout(start, 900); } };
    if (!wk) wk = await model(F0); if (run !== me) return; eng = new VC.Engine({ zone: { x: .2, y: .2, w: .6, h: .5 }, snap: .04, breakaway: .035 }); eng.on(event); st = 'on'; ear(me); S.put('hn1', 1); tries = 0; view(); loop(me); draw(); paint(); APP.toast(t('hnOn')); if (!S.get('hnh', 0)) { S.put('hnh', 1); how(); }
  } catch (e) { console.warn('kamera', e); stop(); APP.toast(t(/NotAllowed|NotFound|NotReadable/.test(e?.name) ? 'hnCam' : 'hnErr')); }
}
function stop() { run = null; st = 'off'; deaf(); sel.e = null; sel.k = -1; stream?.getTracks().forEach(x => HANDS.fake || x.stop()); stream = vid = null; cancelAnimationFrame(raf); cur = null; drop(true); hold = null; $('#hnc')?.remove(); $('#hnv')?.remove(); document.querySelectorAll('.hnt').forEach(e => e.classList.remove('hnt')); paint(); if (wk) { const w = wk; setTimeout(() => { if (st === 'off' && wk === w) { w.terminate(); wk = null; } }, 60000); } }
const toggle = () => st === 'off' ? start() : (stop(), APP.toast(t('hnOff')));
/* har doim bittadan kadr: sekin telefonda kechikish yigʻilmaydi. Jim turganda kadr kamayadi */
function loop(me) {
  const f = async (now, meta) => {
    if (run !== me) return; const nx = () => vid?.requestVideoFrameCallback ? vid.requestVideoFrameCallback(f) : requestAnimationFrame(f); if (document.hidden) return setTimeout(() => run === me && nx(), 500);
    if (busy && performance.now() - busy > 4000 && ++tries < 4) { wk.terminate(); wk = null; busy = performance.now(); const F = await files(true); if (F) wk = await model(F, 'CPU').catch(() => null); busy = 0; if (!wk) return stop(); }
    const idle = performance.now() - lastSeen > 4000 && q++ % 4; if (!busy && !idle && vid?.videoWidth) { busy = performance.now(); const c = meta?.captureTime, T = c && now - c >= 0 && now - c < 500 ? c : performance.now(), k = Math.min(1, 320 / Math.max(vid.videoWidth, vid.videoHeight)); try { const b = await createImageBitmap(vid, { resizeWidth: Math.round(vid.videoWidth * k), resizeHeight: Math.round(vid.videoHeight * k), resizeQuality: 'low' }); if (run === me && wk) wk.postMessage({ type: 'frame', t: T, bitmap: b }, [b]); else b.close(); } catch { busy = 0; } } nx();
  }; f(performance.now());
}
/* ---------- silkitish: 0,9 soniyada qoʻl uch marta u yoq-bu yoqqa borib kelsa ---------- */
const SK = { a: [], t: 0 };
function shake(m) {
  const h = m.hands[0]; if (!h) { if (m.t - (SK.a.at(-1)?.t || 0) > 350) SK.a = []; return false; } const d = Math.hypot(h.lm[9][0] - h.lm[0][0], (h.lm[9][1] - h.lm[0][1]) * m.h / m.w) || .1, x = (h.lm[0][0] + h.lm[9][0]) / 2 / d; SK.a.push({ t: m.t, x }); while (SK.a.length && m.t - SK.a[0].t > 950) SK.a.shift();
  let lo = SK.a[0].x, hi = lo, dir = 0, n = 0; for (const { x: v } of SK.a) { if (dir >= 0) { hi = Math.max(hi, v); if (hi - v > .42) { if (dir) n++; dir = -1; lo = v; continue; } } if (dir <= 0) { lo = Math.min(lo, v); if (v - lo > .42) { if (dir) n++; dir = 1; hi = v; } } }
  if (n < 2 || m.t - SK.t < 1300) return false; SK.t = m.t; SK.a = []; return true;
}
/* ---------- qarsak: juda qisqa, keskin tovush. Faqat kamera qoʻl qimirlaganini koʻrgan boʻlsa hisoblanadi ---------- */
const CLAP = `class Clap{constructor(r){this.r=r;this.B=Math.round(r*.004);this.i=0;this.e=0;this.d=0;this.y=0;this.bg=1e-5;this.q=[];this.t=0;this.last=-9}
 block(e,d){this.t+=.004;const Q=this.q;Q.push([e,d]);if(Q.length>40)Q.shift();if(Q.length<40){this.bg=this.bg*.98+e*.02;return false}const p=Q[8][0],pre=Math.max(Q[0][0],Q[1][0],Q[2][0],Q[3][0]);this.bg=this.bg*.995+Math.min(Q[0][0],this.bg*4)*.005;
 if(p<9e-4||p<this.bg*40||p<pre*18||this.t-this.last<.35)return false;for(let i=9;i<40;i++)if(Q[i][0]>p*1.6)return false;let tail=0,mid=0;for(let i=28;i<40;i++)tail+=Q[i][0]/12;for(let i=16;i<24;i++)mid+=Q[i][0]/8;const hf=(Q[8][1]+Q[9][1])/(Q[8][0]+Q[9][0]);if(tail>p*.035||mid>p*.22||hf<.12)return false;this.last=this.t;return true}
 feed(x){let hit=false;for(let j=0;j<x.length;j++){const v=x[j],w=v-this.y;this.y=v;this.e+=v*v;this.d+=w*w*(this.r/16000)**2/4;if(++this.i===this.B){if(this.block(this.e/this.B,this.d/this.B))hit=true;this.i=0;this.e=0;this.d=0}}return hit}}`;
let mic = null, micN = null, clapT = 0, moveT = 0, ac;
async function ear(me) {
  if (S.get('hnc', 1) === 0 || mic || HANDS.fake && !HANDS.fakeMic) return; try {
    const s = HANDS.fakeMic || (self.VOICE?.share?.() ? new MediaStream([VOICE.share()]) : await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: false, autoGainControl: false } })); if (run !== me) return s.getTracks().forEach(x => x.stop());
    mic = s; ac ||= new AudioContext(); ac.resume?.().catch(() => { }); ac.cl ||= ac.audioWorklet.addModule(URL.createObjectURL(new Blob([CLAP + `;registerProcessor('clp',class extends AudioWorkletProcessor{constructor(){super();this.c=new Clap(sampleRate)}process(i){const x=i[0][0];if(x&&this.c.feed(x))this.port.postMessage(1);return true}})`], { type: 'text/javascript' }))); await ac.cl; if (mic !== s) return;
    const src = ac.createMediaStreamSource(s), n = new AudioWorkletNode(ac, 'clp', { numberOfOutputs: 1 }), g = ac.createGain(); g.gain.value = 0; src.connect(n).connect(g).connect(ac.destination); n.port.onmessage = clap; micN = () => { src.disconnect(); n.disconnect(); g.disconnect(); };
  } catch (e) { console.info('qarsak: mikrofon yoʻq', e?.name); }
}
const deaf = () => { micN?.(); micN = null; if (!HANDS.fakeMic) mic?.getTracks().forEach(x => x.stop()); mic = null; };
const canPlay = () => TABLE.open && $('#dlg').hidden && TABLE.V?.v?.phase === 'play';
function clap() { clapT = performance.now(); if (st !== 'on' || !canPlay() || clapT - (S.sfxT || 0) < 260 || clapT - moveT > 700) return; if (!TABLE.mine() || $('#ac')?.disabled) return; S.buzz(35); TABLE.act('draw', { m: 1 }); HANDS.did = 'clap'; flash('👏 ' + t('take')); }
const flash = x => { const c = $('#hnc'); if (!c) return; c.dataset.k = x; c.classList.add('fl'); clearTimeout(flash.t); flash.t = setTimeout(() => c.classList.remove('fl'), 900); };
/* tanlangan kartani yurish; dama boʻlsa rang oynasi ochiladi, u ham shu tarzda tanlanadi */
function throwIt() {
  const e = sel.e; if (!e || !document.contains(e) || down) return; if (e.dataset.s !== undefined) { S.buzz(30); HANDS.did = 'suit'; return e.click(); } if (!canPlay()) return; if (!TABLE.mine()) return APP.toast(t('vcTurn')); const c = +e.dataset.c, v = TABLE.V.v; S.buzz(30); HANDS.did = 'shake'; if (TABLE.w(c) && !v.pend && v.hand.length > 1) { TABLE.tap(c); if ($('#dlg').hidden) TABLE.tap(c); } else TABLE.play(c); flash('👋');
}
/* qoʻl chap-oʻngga: kartalar ichidan bittasi tanlanadi. Qoʻl tepaga koʻtarilsa oddiy kursor ishlaydi */
const sel = { e: null, k: -1, c: null, t: 0 };
function choose(p, now) {
  const L = $('#dlg').hidden ? canPlay() && p.y > .42 ? [...document.querySelectorAll('#hd [data-c]')] : [] : [...document.querySelectorAll('#dlg .su4 [data-s]')]; if (!L.length || down) { sel.k = -1; if (!L.length) sel.e = null; return null; }
  const n = L.length, z = b01((p.x - .06) / .88) * n; if (sel.k < 0 || sel.k >= n || Math.abs(z - .5 - sel.k) > .68) { const k = Math.min(n - 1, Math.floor(z)); if (k !== sel.k) { sel.k = k; sel.t = now; } } const e = L[sel.k]; if (sel.e !== e && (now - sel.t > 170 || !sel.e || !document.contains(sel.e))) sel.e = e; return e;
}
const b01 = x => Math.max(0, Math.min(.9999, x));
function got(m) { if (!eng || st !== 'on') return; if (shake(m)) throwIt(); if (m.hands[0]) { const w = m.hands[0].lm[9], o = got.w, dt = m.t - (got.t || 0); if (o && dt > 0 && Math.hypot(w[0] - o[0], w[1] - o[1]) / dt * 1000 > .35) moveT = performance.now(); got.w = w; got.t = m.t; } else if (got.w) { moveT = performance.now(); got.w = null; } stat.n++; stat.ms = stat.ms * .9 + m.ms * .1; const n = performance.now(); if (n - stat.t > 1000) { stat.fps = Math.round(stat.n * 1000 / (n - stat.t)); stat.n = 0; stat.t = n; } if (m.hands.length) lastSeen = n; const gp = Math.min(600, m.t - (stat.p || m.t)); stat.p = m.t; stat.gp = (stat.gp || 60) * .85 + gp * .15; eng.cfg.coastMs = Math.max(180, Math.min(900, stat.gp * 2.8));   /* sekin telefonda qoʻl har kadr orasida «yoʻqolib» qolmasin */ eng.ingest({ t: m.t, w: m.w, h: m.h, hands: m.hands, inferMs: m.ms }); HANDS.last = m; }
/* ---------- kursor va nishonlar ---------- */
const root = () => $('#dlg').hidden ? TABLE.open ? $('#game') : $('#app') : $('#dlg'), NO = '#wip,#rst,[data-act="buy"],[data-act="iap"],[data-act="rank"],[data-act="boost"],[data-swap]';
let T0 = 0, TG = []; function targets(f) { const n = performance.now(); if (!f && n - T0 < 180) return TG; T0 = n; const g = $('#app').getBoundingClientRect(); W = g.width; H = g.height; const o = []; for (const e of root().querySelectorAll('button,a.btn,[data-c],input,label.btn')) { if (e.disabled || e.matches(NO) || $('#dlg').hidden && e.closest('#dlg') || e.closest('#hnv')) continue; let r = e.getBoundingClientRect(); if (r.width < 6 || r.bottom < 0 || r.top > H) continue; let w = r.width; if (e.dataset.c && e.closest('#hd')) { const x = e.nextElementSibling?.getBoundingClientRect(); if (x && x.top === r.top) w = Math.min(w, x.left - r.left); } o.push({ id: o.length, e, x: (r.left - g.left) / W, y: (r.top - g.top) / H, w: w / W, h: r.height / H }); } return TG = o; }
const side = () => ['Right', 'Left'].find(s => eng.hands[s].state !== 'lost');
function draw() {
  raf = requestAnimationFrame(draw); if (st !== 'on') return; const now = performance.now(); eng.watchdog(now); const s = side(), c = $('#hnc'); if (!c) return; $('#hnv')?.classList.toggle('ok', !!s); if (!s) { c.style.opacity = 0; mark(null); cur = null; if (hold) hold = null; return; }
  const p = eng.ptr[s], pin = eng.g[s].l.pinch.active, L = targets(), ch = choose(p, now), id = ch ? null : p.pick(L), g = ch ? { e: ch } : id === null ? null : L[id]; cur = { s, x: p.x, y: p.y, g }; if (!down) mark(g?.e || null); c.style.opacity = 1; c.style.transform = `translate(${p.x * W}px,${p.y * H}px)`; c.classList.toggle('pin', pin);
  if (down) { const dx = (p.x - down.x) * W, dy = (p.y - down.y) * H; if (down.card) { const e = $(`#hd [data-c="${down.card}"]`); if (e) e.style.transform = `translate(${dx}px,${Math.min(20, dy)}px) scale(1.06)`; c.classList.toggle('go', dy < -70); } else if (down.sc) down.sc.scrollTop = down.top - dy * 1.6; }
  ring(c, now);
}
const mark = e => { const o = $('.hnt'); if (o === e) return; o?.classList.remove('hnt'); e?.classList.add('hnt'); };
/* ushlab turiladigan ishoralar: faqat oʻz navbatida, halqa toʻlgach bajariladi */
function ring(c, now) {
  const V = TABLE.V, g = V?.v, on = TABLE.open && $('#dlg').hidden && g?.phase === 'play' && !down; let k = null; if (on && cur) { const l = eng.g[cur.s].l, still = eng.hands[cur.s].fImg?.speed < .55; if (still && l.fist.active && TABLE.mine()) k = g.drew && !g.cover ? 'fist' : 'need'; else if (still && l.open.active && cur.y < .36 && TABLE.mine() && !$('#ac')?.disabled) k = 'open'; else if (still && l.point.active && !l.pinch.active && g.hand.length <= 2 && g.said !== V.me) k = 'point'; }
  if (!k) { hold = null; c.style.setProperty('--p', 0); if (!c.classList.contains('fl')) c.dataset.k = ''; return; } if (hold?.k !== k) hold = { k, t: now, done: false }; const f = Math.min(1, (now - hold.t) / HOLD[k]); c.style.setProperty('--p', f); c.dataset.k = t({ fist: 'pass', need: 'hnNeed', open: 'take', point: 'say1' }[k]);
  if (f >= 1 && !hold.done) { hold.done = true; S.buzz(35); if (k === 'need') APP.toast(t('hnNeed')); else if (k === 'fist') TABLE.act('pass', { m: 1 }); else if (k === 'open') TABLE.act('draw', { m: 1 }); else TABLE.act('say'); HANDS.did = k; hold.t = now + 1e9; }
}
function event(e) {
  if (st !== 'on' || !cur || e.side !== cur.s) return; if (e.type === 'pinch:start') { const L = targets(true), p = eng.ptr[e.side], ch = choose(p, performance.now()), id = ch ? null : p.pick(L), g = ch ? { e: ch } : id === null ? null : L[id]; down = { x: p.x, y: p.y, e: g?.e, t: e.t }; const c = g?.e.dataset.c; if (c !== undefined && g.e.closest('#hd')) { down.card = c; S.buzz(12); } else if (g) S.buzz(12); else { const sc = $('#dlg').hidden ? TABLE.open ? $('#fp .fb0') : $('#view') : $('#dlg .bx'); if (sc) { down.sc = sc; down.top = sc.scrollTop; } } g?.e.classList.add('hnd'); }
  if (e.type === 'pinch:end') drop(e.cancelled);
}
function drop(cancel) {
  const d = down; down = null; if (!d) return; d.e?.classList.remove('hnd'); $('#hnc')?.classList.remove('go'); if (d.card) { const e = $(`#hd [data-c="${d.card}"]`); if (e) e.style.transform = ''; } if (cancel || !cur) return; const dy = (cur.y - d.y) * H, dx = (cur.x - d.x) * W;
  if (d.card !== undefined) { if (dy < -70) { const c = +d.card, wild = TABLE.V?.v && TABLE.w(c) && !TABLE.V?.v?.pend && TABLE.V?.v?.hand.length > 1; if (!TABLE.mine()) return APP.toast(t('vcTurn')); if (wild) { TABLE.tap(c); if ($('#dlg').hidden) TABLE.tap(c); } else TABLE.play(c); HANDS.did = 'play'; } else if (Math.hypot(dx, dy) < 40) TABLE.tap(+d.card); return; }
  if (d.e && document.contains(d.e) && Math.hypot(dx, dy) < 60) { S.buzz(18); HANDS.did = 'tap'; if (d.e.matches('input')) d.e.focus(); d.e.click(); T0 = 0; }
}
/* ---------- koʻrinish ---------- */
function view() { let c = $('#hnc'); if (!c) { c = document.createElement('div'); c.id = 'hnc'; c.innerHTML = '<svg viewBox="0 0 60 60"><circle cx="30" cy="30" r="25" class="a"/><circle cx="30" cy="30" r="25" class="b" pathLength="1"/><circle cx="30" cy="30" r="8" class="c"/></svg>'; $('#app').append(c); } let v = $('#hnv'); if (!v) { v = document.createElement('div'); v.id = 'hnv'; v.innerHTML = `<button data-hn="off" aria-label="${t('hnOff')}">${C.ln('x')}</button><button data-hn="how">?</button>`; $('#app').append(v); } v.prepend(vid); }
const how = () => APP.dlg(`<h2>✋ ${t('hnT')}</h2><div class="hnl">${[['✋↔️', 'hn7'], ['👋', 'hn8'], ['✊', 'hn3'], ['👏', 'hn4'], ['☝️', 'hn5'], ['👌', 'hn1'], ['👌⬆️', 'hn2'], ['👌↕️', 'hn6']].map(([e, k]) => `<p><b>${e}</b><span>${t(k)}</span></p>`).join('')}</div><p class="nt">${t('hnTip')}</p><button class="btn go">${t('eyeOk')}</button>`, e => { if (e.target.closest('button')) APP.dlg(); });
function offer() { APP.dlg(`<div class="pf"><span class="gfb">✋</span><h2>${t('hnT')}</h2><p>${t('hnS')}</p><p class="nt">${t('hnP')}</p><p><b id="hnp"></b></p></div><button class="btn go" data-y>${t('vcDl')} · 12 MB</button><button class="btn gh" data-x>${t('cancel')}</button>`, async e => { if (e.target.closest('[data-x]')) return APP.dlg(); const b = e.target.closest('[data-y]'); if (!b || dl >= 0) return; b.disabled = true; if (await files()) { if ($('#hnp')) APP.dlg(); start(); } else b.disabled = false; }); }
const paint = () => { const p = $('#hnp'); if (p) p.textContent = dl >= 0 ? t('vcLd', { n: dl }) : ''; $('#hnb')?.classList.toggle('ac', st !== 'off'); document.querySelectorAll('[data-hn="tg"][role=switch]').forEach(e => e.setAttribute('aria-checked', st !== 'off')); };
const settings = () => `<h2>✋ ${t('hnT')}</h2><div class="f"><button class="sw" role="switch" data-hn="tg" aria-checked="${st !== 'off'}"><span>${t('hnT')}</span><i></i></button><p class="mut">${t('hnS')} ${t('hnP')}</p><button class="sw" role="switch" data-hn="clap" aria-checked="${S.get('hnc', 1) !== 0}"><span>👏 ${t('hnCl')}</span><i></i></button><p class="mut">${t('hnClS')}</p><button class="btn gh" data-hn="how">📖 ${t('hnH')}</button></div>`;
document.addEventListener('click', e => { const b = e.target.closest('[data-hn]'); if (!b) return; e.stopPropagation(); const k = b.dataset.hn; if (k === 'how') how(); else if (k === 'clap') { const v = S.get('hnc', 1) === 0 ? 1 : 0; S.put('hnc', v); b.setAttribute('aria-checked', !!v); if (v) ear(run); else deaf(); } else toggle(); }, true);
document.addEventListener('visibilitychange', () => { if (st === 'on' && document.hidden && !SOC.inCall && !TABLE.cl) { stop(); HANDS.back = 1; } else if (!document.hidden && HANDS.back) { HANDS.back = 0; start(); } });
self.HANDS = { files, model, get on() { return st !== 'off'; }, get st() { return st; }, get eng() { return eng; }, get cur() { return cur; }, stat, start, stop, toggle, settings, share, how, model, fake: null, last: null, did: '', CLAP, sel, clap, moved: () => { moveT = performance.now(); }, _got: got };
})();
