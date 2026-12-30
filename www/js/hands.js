/* Kamera oldida qoʻl bilan boshqarish. Kursor – qoʻl; ikki barmoqni qisish – bosish; kartani qisib yuqoriga tortish – yurish.
   Mushtni ushlab turish – karta olish, kaftni ochib turish – pas, koʻrsatkich barmoq – «1 ta qoldi». Surat telefondan chiqmaydi. */
(function () {
'use strict';
const S = STORE, $ = s => document.querySelector(s), C = CARDS, FL = ['hand.wasm.gz', 'hand.task'], HOLD = { fist: 750, open: 1000, point: 900 };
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
    if (!wk) wk = await model(F0); if (run !== me) return; eng = new VC.Engine({ zone: { x: .2, y: .2, w: .6, h: .5 }, snap: .04, breakaway: .035 }); eng.on(event); st = 'on'; S.put('hn1', 1); tries = 0; view(); loop(me); draw(); paint(); APP.toast(t('hnOn')); if (!S.get('hnh', 0)) { S.put('hnh', 1); how(); }
  } catch (e) { console.warn('kamera', e); stop(); APP.toast(t(/NotAllowed|NotFound|NotReadable/.test(e?.name) ? 'hnCam' : 'hnErr')); }
}
function stop() { run = null; st = 'off'; stream?.getTracks().forEach(x => HANDS.fake || x.stop()); stream = vid = null; cancelAnimationFrame(raf); cur = null; drop(true); hold = null; $('#hnc')?.remove(); $('#hnv')?.remove(); document.querySelectorAll('.hnt').forEach(e => e.classList.remove('hnt')); paint(); if (wk) { const w = wk; setTimeout(() => { if (st === 'off' && wk === w) { w.terminate(); wk = null; } }, 60000); } }
const toggle = () => st === 'off' ? start() : (stop(), APP.toast(t('hnOff')));
/* har doim bittadan kadr: sekin telefonda kechikish yigʻilmaydi. Jim turganda kadr kamayadi */
function loop(me) {
  const f = async (now, meta) => {
    if (run !== me) return; const nx = () => vid?.requestVideoFrameCallback ? vid.requestVideoFrameCallback(f) : requestAnimationFrame(f); if (document.hidden) return setTimeout(() => run === me && nx(), 500);
    if (busy && performance.now() - busy > 4000 && ++tries < 4) { wk.terminate(); wk = null; busy = performance.now(); const F = await files(true); if (F) wk = await model(F, 'CPU').catch(() => null); busy = 0; if (!wk) return stop(); }
    const idle = performance.now() - lastSeen > 4000 && q++ % 4; if (!busy && !idle && vid?.videoWidth) { busy = performance.now(); const c = meta?.captureTime, T = c && now - c >= 0 && now - c < 500 ? c : performance.now(), k = Math.min(1, 320 / Math.max(vid.videoWidth, vid.videoHeight)); try { const b = await createImageBitmap(vid, { resizeWidth: Math.round(vid.videoWidth * k), resizeHeight: Math.round(vid.videoHeight * k), resizeQuality: 'low' }); if (run === me && wk) wk.postMessage({ type: 'frame', t: T, bitmap: b }, [b]); else b.close(); } catch { busy = 0; } } nx();
  }; f(performance.now());
}
function got(m) { if (!eng || st !== 'on') return; stat.n++; stat.ms = stat.ms * .9 + m.ms * .1; const n = performance.now(); if (n - stat.t > 1000) { stat.fps = Math.round(stat.n * 1000 / (n - stat.t)); stat.n = 0; stat.t = n; } if (m.hands.length) lastSeen = n; const gp = Math.min(600, m.t - (stat.p || m.t)); stat.p = m.t; stat.gp = (stat.gp || 60) * .85 + gp * .15; eng.cfg.coastMs = Math.max(180, Math.min(900, stat.gp * 2.8));   /* sekin telefonda qoʻl har kadr orasida «yoʻqolib» qolmasin */ eng.ingest({ t: m.t, w: m.w, h: m.h, hands: m.hands, inferMs: m.ms }); HANDS.last = m; }
/* ---------- kursor va nishonlar ---------- */
const root = () => $('#dlg').hidden ? TABLE.open ? $('#game') : $('#app') : $('#dlg'), NO = '#wip,#rst,[data-act="buy"],[data-act="iap"],[data-act="rank"],[data-act="boost"],[data-swap]';
let T0 = 0, TG = []; function targets(f) { const n = performance.now(); if (!f && n - T0 < 180) return TG; T0 = n; const g = $('#app').getBoundingClientRect(); W = g.width; H = g.height; const o = []; for (const e of root().querySelectorAll('button,a.btn,[data-c],input,label.btn')) { if (e.disabled || e.matches(NO) || $('#dlg').hidden && e.closest('#dlg') || e.closest('#hnv')) continue; let r = e.getBoundingClientRect(); if (r.width < 6 || r.bottom < 0 || r.top > H) continue; let w = r.width; if (e.dataset.c && e.closest('#hd')) { const x = e.nextElementSibling?.getBoundingClientRect(); if (x && x.top === r.top) w = Math.min(w, x.left - r.left); } o.push({ id: o.length, e, x: (r.left - g.left) / W, y: (r.top - g.top) / H, w: w / W, h: r.height / H }); } return TG = o; }
const side = () => ['Right', 'Left'].find(s => eng.hands[s].state !== 'lost');
function draw() {
  raf = requestAnimationFrame(draw); if (st !== 'on') return; const now = performance.now(); eng.watchdog(now); const s = side(), c = $('#hnc'); if (!c) return; $('#hnv')?.classList.toggle('ok', !!s); if (!s) { c.style.opacity = 0; mark(null); cur = null; if (hold) hold = null; return; }
  const p = eng.ptr[s], pin = eng.g[s].l.pinch.active, L = targets(), id = p.pick(L), g = id === null ? null : L[id]; cur = { s, x: p.x, y: p.y, g }; if (!down) mark(g?.e || null); c.style.opacity = 1; c.style.transform = `translate(${p.x * W}px,${p.y * H}px)`; c.classList.toggle('pin', pin);
  if (down) { const dx = (p.x - down.x) * W, dy = (p.y - down.y) * H; if (down.card) { const e = $(`#hd [data-c="${down.card}"]`); if (e) e.style.transform = `translate(${dx}px,${Math.min(20, dy)}px) scale(1.06)`; c.classList.toggle('go', dy < -70); } else if (down.sc) down.sc.scrollTop = down.top - dy * 1.6; }
  ring(c, now);
}
const mark = e => { const o = $('.hnt'); if (o === e) return; o?.classList.remove('hnt'); e?.classList.add('hnt'); };
/* ushlab turiladigan ishoralar: faqat oʻz navbatida, halqa toʻlgach bajariladi */
function ring(c, now) {
  const V = TABLE.V, g = V?.v, on = TABLE.open && $('#dlg').hidden && g?.phase === 'play' && !down; let k = null; if (on && cur) { const l = eng.g[cur.s].l, still = eng.hands[cur.s].fImg?.speed < .55; if (still && l.fist.active && TABLE.mine() && !$('#ac')?.disabled) k = 'fist'; else if (still && l.open.active && TABLE.mine() && g.drew && !g.cover) k = 'open'; else if (still && l.point.active && !l.pinch.active && g.hand.length <= 2 && g.said !== V.me) k = 'point'; }
  if (!k) { hold = null; c.style.setProperty('--p', 0); c.dataset.k = ''; return; } if (hold?.k !== k) hold = { k, t: now, done: false }; const f = Math.min(1, (now - hold.t) / HOLD[k]); c.style.setProperty('--p', f); c.dataset.k = t({ fist: 'take', open: 'pass', point: 'say1' }[k]);
  if (f >= 1 && !hold.done) { hold.done = true; S.buzz(35); if (k === 'fist') TABLE.act('draw', { m: 1 }); else if (k === 'open') TABLE.act('pass', { m: 1 }); else TABLE.act('say'); HANDS.did = k; hold.t = now + 1e9; }
}
function event(e) {
  if (st !== 'on' || !cur || e.side !== cur.s) return; if (e.type === 'pinch:start') { const L = targets(true), id = eng.ptr[e.side].pick(L), g = id === null ? null : L[id], p = eng.ptr[e.side]; down = { x: p.x, y: p.y, e: g?.e, t: e.t }; const c = g?.e.dataset.c; if (c !== undefined && g.e.closest('#hd')) { down.card = c; S.buzz(12); } else if (g) S.buzz(12); else { const sc = $('#dlg').hidden ? TABLE.open ? $('#fp .fb0') : $('#view') : $('#dlg .bx'); if (sc) { down.sc = sc; down.top = sc.scrollTop; } } g?.e.classList.add('hnd'); }
  if (e.type === 'pinch:end') drop(e.cancelled);
}
function drop(cancel) {
  const d = down; down = null; if (!d) return; d.e?.classList.remove('hnd'); $('#hnc')?.classList.remove('go'); if (d.card) { const e = $(`#hd [data-c="${d.card}"]`); if (e) e.style.transform = ''; } if (cancel || !cur) return; const dy = (cur.y - d.y) * H, dx = (cur.x - d.x) * W;
  if (d.card !== undefined) { if (dy < -70) { const c = +d.card, wild = TABLE.V?.v && TABLE.w(c) && !TABLE.V?.v?.pend && TABLE.V?.v?.hand.length > 1; if (!TABLE.mine()) return APP.toast(t('vcTurn')); if (wild) { TABLE.tap(c); if ($('#dlg').hidden) TABLE.tap(c); } else TABLE.play(c); HANDS.did = 'play'; } else if (Math.hypot(dx, dy) < 40) TABLE.tap(+d.card); return; }
  if (d.e && document.contains(d.e) && Math.hypot(dx, dy) < 60) { S.buzz(18); HANDS.did = 'tap'; if (d.e.matches('input')) d.e.focus(); d.e.click(); T0 = 0; }
}
/* ---------- koʻrinish ---------- */
function view() { let c = $('#hnc'); if (!c) { c = document.createElement('div'); c.id = 'hnc'; c.innerHTML = '<svg viewBox="0 0 60 60"><circle cx="30" cy="30" r="25" class="a"/><circle cx="30" cy="30" r="25" class="b" pathLength="1"/><circle cx="30" cy="30" r="8" class="c"/></svg>'; $('#app').append(c); } let v = $('#hnv'); if (!v) { v = document.createElement('div'); v.id = 'hnv'; v.innerHTML = `<button data-hn="off" aria-label="${t('hnOff')}">${C.ln('x')}</button><button data-hn="how">?</button>`; $('#app').append(v); } v.prepend(vid); }
const how = () => APP.dlg(`<h2>✋ ${t('hnT')}</h2><div class="hnl">${[['👌', 'hn1'], ['👌⬆️', 'hn2'], ['✊', 'hn3'], ['🖐', 'hn4'], ['☝️', 'hn5'], ['👌↕️', 'hn6']].map(([e, k]) => `<p><b>${e}</b><span>${t(k)}</span></p>`).join('')}</div><p class="nt">${t('hnTip')}</p><button class="btn go">${t('eyeOk')}</button>`, e => { if (e.target.closest('button')) APP.dlg(); });
function offer() { APP.dlg(`<div class="pf"><span class="gfb">✋</span><h2>${t('hnT')}</h2><p>${t('hnS')}</p><p class="nt">${t('hnP')}</p><p><b id="hnp"></b></p></div><button class="btn go" data-y>${t('vcDl')} · 12 MB</button><button class="btn gh" data-x>${t('cancel')}</button>`, async e => { if (e.target.closest('[data-x]')) return APP.dlg(); const b = e.target.closest('[data-y]'); if (!b || dl >= 0) return; b.disabled = true; if (await files()) { if ($('#hnp')) APP.dlg(); start(); } else b.disabled = false; }); }
const paint = () => { const p = $('#hnp'); if (p) p.textContent = dl >= 0 ? t('vcLd', { n: dl }) : ''; $('#hnb')?.classList.toggle('ac', st !== 'off'); document.querySelectorAll('[data-hn="tg"][role=switch]').forEach(e => e.setAttribute('aria-checked', st !== 'off')); };
const settings = () => `<h2>✋ ${t('hnT')}</h2><div class="f"><button class="sw" role="switch" data-hn="tg" aria-checked="${st !== 'off'}"><span>${t('hnT')}</span><i></i></button><p class="mut">${t('hnS')} ${t('hnP')}</p><button class="btn gh" data-hn="how">📖 ${t('hnH')}</button></div>`;
document.addEventListener('click', e => { const b = e.target.closest('[data-hn]'); if (!b) return; e.stopPropagation(); const k = b.dataset.hn; if (k === 'how') how(); else toggle(); }, true);
document.addEventListener('visibilitychange', () => { if (st === 'on' && document.hidden && !SOC.inCall && !TABLE.cl) { stop(); HANDS.back = 1; } else if (!document.hidden && HANDS.back) { HANDS.back = 0; start(); } });
self.HANDS = { files, model, get on() { return st !== 'off'; }, get st() { return st; }, get eng() { return eng; }, get cur() { return cur; }, stat, start, stop, toggle, settings, share, how, model, fake: null, last: null, did: '', _got: got };
})();
