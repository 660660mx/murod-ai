/* 2.4: fazoviy (3D) ovoz — quloqchinda qaysi tomondan kelayotgani bilinadi. Brauzerning oʻz HRTF panneri bilan: yuklab olinadigan fayl yoʻq, oflayn ishlaydi, telefonni qiynamaydi.
   Idora shovxini atrofda, choʻntakdagi telefon pastdan va boʻgʻiq eshitiladi. Admin ovozi oʻzi turgan joydan keladi: yursa, ovozi ham koʻchadi; xona aks-sadosi yengil. */
(function () {
'use strict';
const S = STORE;
function joy(c, dest, x, y, z) { const p = c.createPanner(); p.panningModel = 'HRTF'; p.distanceModel = 'inverse'; p.refDistance = 1; p.rolloffFactor = 1.1; p.positionX ? (p.positionX.value = x, p.positionY.value = y, p.positionZ.value = z) : p.setPosition(x, y, z); p.connect(dest); return p; }
/* filtrlanган shovqin: shivir, bosiq gap-soʻz uchun */
function shovqin(c, dur) { const b = c.createBuffer(1, Math.ceil(c.sampleRate * dur), c.sampleRate), d = b.getChannelData(0); let v = 0; for (let i = 0; i < d.length; i++) { v = v * .97 + (Math.random() * 2 - 1) * .03; d[i] = v; } const s = c.createBufferSource(); s.buffer = b; s.loop = true; return s; }
function och(c, { vol = 1 } = {}) {
  if (!c) return null; const out = c.createGain(); out.gain.value = 0; out.connect(c.destination); const live = { on: true, t: [] };
  try { if (c.listener.forwardX) { c.listener.forwardX.value = 0; c.listener.forwardZ.value = -1; c.listener.upY.value = 1; } else c.listener.setOrientation?.(0, 0, -1, 0, 1, 0); } catch { }
  /* 1. xona shivirlari: orqa-chapda va orqa-oʻngda, juda sekin */
  for (const [x, z] of [[-2.2, 2.4], [2.2, 2.6]]) { const n = shovqin(c, 3), f = c.createBiquadFilter(); f.type = 'bandpass'; f.frequency.value = 500; f.Q.value = .5; const g = c.createGain(); g.gain.value = .5; const p = joy(c, out, x, -.2, z); n.connect(f).connect(g).connect(p); n.start(); live.t.push(n, () => { try { n.stop(); } catch { } }); }
  /* 2. uzoqdagi klaviatura: oldinda, goho-goho */
  const klav = () => { if (!live.on) return; const p = joy(c, out, (Math.random() * 5 - 2.5), -.3, -3 - Math.random() * 2), g = c.createGain(); g.connect(p); const n = 2 + Math.floor(Math.random() * 4); for (let i = 0; i < n; i++) { const o = c.createOscillator(), e = c.createGain(), t = c.currentTime + i * (.06 + Math.random() * .05); o.type = 'square'; o.frequency.value = 1600 + Math.random() * 1200; e.gain.setValueAtTime(0, t); e.gain.linearRampToValueAtTime(.12, t + .003); e.gain.exponentialRampToValueAtTime(.001, t + .03); o.connect(e).connect(g); o.start(t); o.stop(t + .04); } live.k = setTimeout(klav, 1400 + Math.random() * 2600); };
  klav(); live.t.push(() => clearTimeout(live.k));
  out.gain.setValueAtTime(0, c.currentTime); out.gain.linearRampToValueAtTime(.16 * vol, c.currentTime + 1.5);
  /* 3. admin ogʻzi: dunyo nuqtasi kameraga nisbatan. Tiniqlik uchun toʻgʻri ovoz ham biroz qoʻshiladi */
  const og = c.createGain(), pn = joy(c, c.destination, 0, 0, -1), tik = c.createGain(), aks = c.createConvolver(), ag = c.createGain(); pn.refDistance = 2.4; pn.rolloffFactor = .9; tik.gain.value = .32; ag.gain.value = .1;
  { const n = Math.ceil(c.sampleRate * .42), b = c.createBuffer(2, n, c.sampleRate); for (let k = 0; k < 2; k++) { const d = b.getChannelData(k); for (let i = 0; i < n; i++) d[i] = (Math.random() * 2 - 1) * Math.exp(-i / n * 7); } aks.buffer = b; } const pg = c.createGain(); pg.gain.value = .85; og.connect(pg).connect(pn); og.connect(tik).connect(c.destination); og.connect(aks).connect(ag).connect(c.destination);
  const qoy = (p, x, y, z) => { if (p.positionX) { const q = c.currentTime; p.positionX.setTargetAtTime(x, q, .06); p.positionY.setTargetAtTime(y, q, .06); p.positionZ.setTargetAtTime(z, q, .06); } else p.setPosition(x, y, z); };
  /* bir martalik tovush: qadam, stolga qoʻyish, tugma */
  const urish = (x, y, z, hz, ku, dv) => { const q = c.currentTime, s = shovqin(c, .2), l = c.createBiquadFilter(), g = c.createGain(), p = joy(c, c.destination, x, y, z); l.type = 'lowpass'; l.frequency.value = hz; g.gain.setValueAtTime(ku * vol, q); g.gain.exponentialRampToValueAtTime(.0005, q + dv); s.connect(l).connect(g).connect(p); s.start(q); s.stop(q + dv + .02); setTimeout(() => p.disconnect(), dv * 1000 + 300); };
  /* server shkafi: chap tomondan past guvillash */
  const ser = joy(c, out, -1.6, -.6, -1.4), so = c.createOscillator(), sg = c.createGain(); so.frequency.value = 98; so.type = 'triangle'; sg.gain.value = .1; so.connect(sg).connect(ser); so.start(); live.t.push(() => { try { so.stop(); } catch { } });
  let ox = null, oz = 0, qm = 0; const kuzat = setInterval(() => { const b = live.b; if (!b?.cam || !b.A) return; const a = b.A.position, f = (x, y, z) => { const v = b.cam.position.clone().set(x, y, z); return b.cam.worldToLocal(v); }, h = f(a.x, b.oltirgan?.() ? 1.3 : 1.62, a.z); qoy(pn, h.x, h.y, h.z); const q = f(-1.05, .4, -.39); qoy(ser, q.x, q.y, q.z); if (ox != null) { qm += Math.hypot(a.x - ox, a.z - oz); if (qm > .62) { qm = 0; const s = f(a.x, .02, a.z); urish(s.x, s.y, s.z, 420, 1.5, .11); } } ox = a.x; oz = a.z; }, 90); live.t.push(() => clearInterval(kuzat));
  return {
    ogiz: og, sahna(b) { live.b = b; }, urish, joyi: () => pn.positionX ? [pn.positionX.value, pn.positionY.value, pn.positionZ.value] : null,
    /* choʻntakdagi telefon: pastdan, yaqindan, boʻgʻiq jiringlaydi. toxta() bosilsa oʻchadi */
    ring() { const p = joy(c, c.destination, .25, -.55, -.5), lp = c.createBiquadFilter(); lp.type = 'lowpass'; lp.frequency.value = 1200; const g = c.createGain(); g.connect(lp).connect(p); const M = [659, 784, 988, 784], T0 = c.currentTime; let st = false; for (let r = 0; r < 3 && !st; r++) for (let i = 0; i < M.length; i++) { const o = c.createOscillator(), o2 = c.createOscillator(), e = c.createGain(), t = T0 + r * 1.1 + i * .17; o.type = 'sine'; o2.type = 'triangle'; o.frequency.value = M[i]; o2.frequency.value = M[i] * 2; e.gain.setValueAtTime(0, t); e.gain.linearRampToValueAtTime(.22, t + .02); e.gain.exponentialRampToValueAtTime(.001, t + .22); o.connect(e); o2.connect(e); e.connect(g); o.start(t); o2.start(t); o.stop(t + .25); o2.stop(t + .25); live.r = () => { try { g.gain.cancelScheduledValues(c.currentTime); g.gain.setTargetAtTime(0, c.currentTime, .03); } catch { } }; } return () => live.r?.(); },
    toxta() { live.r?.(); },
    stop() { live.on = false; for (const x of live.t) typeof x === 'function' ? x() : 0; try { out.gain.setTargetAtTime(0, c.currentTime, .3); } catch { } setTimeout(() => { try { out.disconnect(); } catch { } }, 500); }
  };
}
self.FAZO = { och };
})();
