// Qo'l kuzatuvi. Kamera -> alohida oqimdagi AI (MediaPipe, telefonning o'zida) -> filtr -> bashorat -> raketka.
// Bashorat kamera va AI kechikishini (odatda 40-90 ms) yopadi: ekrandagi qo'l haqiqiy qo'ldan ortda qolmaydi.
import { OneEuro } from '../lib/filters.js';
import { Predictor } from '../lib/predict.js';
import { APK } from './ilova.js';

const BONES = [[0, 1], [1, 2], [2, 3], [3, 4], [0, 5], [5, 6], [6, 7], [7, 8], [5, 9], [9, 10], [10, 11], [11, 12], [9, 13], [13, 14], [14, 15], [15, 16], [13, 17], [0, 17], [17, 18], [18, 19], [19, 20]];
const clamp = (v, a, b) => (v < a ? a : v > b ? b : v), sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]], cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]], norm = (v) => { const l = Math.hypot(...v) || 1; return [v[0] / l, v[1] / l, v[2] / l]; };
const PRESET = { fast: { minCutoff: 3.4, beta: 5 }, balanced: { minCutoff: 1.9, beta: 3.2 }, smooth: { minCutoff: 1.0, beta: 1.6 } };
const CENTER = { x: 0, y: 0.24, z: 1.52 };

/** Barmoq nuqtalaridan kaft holati (o'yin o'qlari: x o'ngga, y tepaga, -z ekranga). Test ham shuni ishlatadi */
export function palmPose(wl, side, mirror = true) {
  const sx = mirror ? -1 : 1, P = (i) => [wl[i][0] * sx, -wl[i][1], wl[i][2]], up = norm(sub(P(9), P(0))), th = norm(sub(P(5), P(17))); let f = norm(cross(th, up)); if (side === 'Left') f = f.map((v) => -v); // kaft qaragan tomon
  return { up, palm: f, bh: f[2] > 0, roll: Math.atan2(up[0], up[1]) };
}

export class HandTracker {
  constructor({ videoEl, overlayCanvas, onStatusChange }) {
    this.videoEl = videoEl; this.overlayCanvas = overlayCanvas; this.ctx = overlayCanvas.getContext('2d'); this.onStatusChange = onStatusChange || (() => {}); this.mode = 'mouse'; this.mirror = true; this.sensitivity = 1.15; this.preset = 'balanced'; this.size = 480; this.cameraReady = false; this.cameraStarting = false; this.stream = null; this.run = null; this.worker = null; this.busy = 0;
    this.center = { x: 0.5, y: 0.55, span: 0.25 }; this.calibrated = false; this.hist = null; this.raw = null; this.lastSeen = -1e9; this.trackingFps = 0; this.times = []; this.latency = 0; this.infer = 0; this.side = 'Right'; this.vote = 0; this.pointer = { x: 0.25, y: 0.1, on: false }; this.lastUpdate = performance.now();
    this.pose = { x: 0.25, y: 0.22, z: CENTER.z, vx: 0, vy: 0, vz: 0, nx: 0, ny: 0.05, nz: -1, roll: 0, pitch: 0.05, yaw: 0, bh: null, grip: 0.9, handDetected: false, confidence: 0, detectedSide: "O'ng" }; this.makeFilters();
  }
  makeFilters() { const p = PRESET[this.preset]; this.f = [0, 1, 2].map((i) => new OneEuro({ minCutoff: p.minCutoff * (i === 2 ? 0.55 : 1), beta: p.beta * (i === 2 ? 0.6 : 1), dCutoff: 2.5 })); this.fn = [0, 1, 2].map(() => new OneEuro({ minCutoff: 1.8, beta: 1.2, dCutoff: 2 })); this.pred = new Predictor({ accel: 26, noise: 0.007, maxMs: 135 }); this.bh = false; }
  setSmoothing(k) { this.preset = PRESET[k] ? k : 'balanced'; this.makeFilters(); }
  setSensitivity(v) { this.sensitivity = clamp(Number(v) || 1.15, 0.5, 2.4); }
  setMirror(m) { this.mirror = !!m; this.videoEl.style.transform = this.mirror ? 'scaleX(-1)' : 'none'; }
  calibrateCenter() { if (!this.raw || performance.now() - this.lastSeen > 400) return false; this.center = { x: clamp(this.raw.x, 0.2, 0.8), y: clamp(this.raw.y, 0.25, 0.8), span: clamp(this.raw.span, 0.05, 0.6) }; this.calibrated = true; this.makeFilters(); this.onStatusChange({ type: 'calibrated' }); return true; }

  startWorker(delegate = 'GPU') { return new Promise((ok, no) => { const w = new Worker(new URL('./hand.worker.js', import.meta.url), { type: 'module' }), fail = (why) => { clearTimeout(tm); w.terminate(); if (delegate === 'GPU') this.startWorker('CPU').then(ok, no); else no(new Error(why)); }, tm = setTimeout(() => fail('timeout'), 45000); w.onerror = (e) => fail(e.message || 'worker'); w.onmessage = ({ data: m }) => { if (m.type === 'ready') { clearTimeout(tm); this.worker = w; this.delegate = delegate; w.onerror = () => {}; w.onmessage = ({ data }) => { this.busy = 0; if (data.type === 'result') this.ingest(data); }; ok(delegate); } else if (m.type === 'failed') fail(m.error); }; w.postMessage({ type: 'init', delegate }); }); }
  async startCamera() {
    if (this.cameraStarting || this.cameraReady) return this.cameraReady; const err = (message) => { this.onStatusChange({ type: 'error', message }); return false; };
    if (!window.isSecureContext) return err("Kamera faqat https:// manzilda ishlaydi. Saytni https havola orqali oching."); if (!navigator.mediaDevices?.getUserMedia) return err("Bu brauzer kamerani ochib bera olmaydi. Chrome'da oching.");
    this.cameraStarting = true; const run = (this.run = {}); this.onStatusChange({ type: 'loading', message: `Kamera va qo'l AI yuklanmoqda${APK ? '' : ' (birinchi marta 20 MB)'}...` });
    try { const st = await navigator.mediaDevices.getUserMedia({ audio: false, video: { facingMode: 'user', width: { ideal: 640 }, height: { ideal: 480 }, frameRate: { ideal: 60, min: 15 } } }); if (this.run !== run) { st.getTracks().forEach((t) => t.stop()); return false; } this.stream = st; this.videoEl.srcObject = st; await this.videoEl.play(); this.setMirror(this.mirror); st.getVideoTracks()[0].addEventListener('ended', () => this.stopCamera()); if (!this.worker) await this.startWorker(); if (this.run !== run) return false;
      this.cameraReady = true; this.mode = 'camera'; this.calibrated = false; this.hist = null; this.makeFilters(); this.cameraStarting = false; this.onStatusChange({ type: 'ready', mode: 'camera' }); const v = this.videoEl, tick = (now, meta) => { if (this.run !== run) return; const c = meta?.captureTime, t = c && now - c >= 0 && now - c < 400 ? c : now; this.push(t); next(); }, next = () => { if (v.requestVideoFrameCallback) v.requestVideoFrameCallback(tick); else { const a = v.currentTime, g = (n) => (this.run !== run ? 0 : v.currentTime !== a ? tick(n) : requestAnimationFrame(g)); requestAnimationFrame(g); } }; next(); return true;
    } catch (e) { this.cameraStarting = false; this.stopCamera(); const n = e && e.name; return err(n === 'NotAllowedError' && APK ? "Kamera ruxsati berilmadi. Telefon sozlamalari > Ilovalar > Stol Tennisi > Ruxsatlar > Kamera ni yoqing yoki barmoq bilan o'ynang." : n === 'NotAllowedError' ? "Kamera ruxsati berilmadi. Manzil satridagi qulfcha belgisidan kameraga ruxsat bering yoki barmoq bilan o'ynang." : n === 'NotFoundError' ? "Kamera topilmadi. Barmoq yoki sichqoncha bilan o'ynashingiz mumkin." : n === 'NotReadableError' ? 'Kamera boshqa dasturda band. Uni yopib qayta urining.' : "Kamera yoki qo'l AI ishga tushmadi: " + (e && e.message || e)); }
  }
  /** Navbat yo'q: bitta rasm tugamaguncha keyingisi yuborilmaydi, kechikish yig'ilmaydi */
  async push(t) { if (!this.worker || !this.cameraReady) return; if (this.busy) { if (performance.now() - this.busy > 3500) { this.worker.terminate(); this.worker = null; this.busy = 0; this.startWorker(this.delegate).catch(() => {}); } return; } this.busy = performance.now(); try { const v = this.videoEl, s = Math.min(1, this.size / Math.max(v.videoWidth, v.videoHeight)), bitmap = await createImageBitmap(v, { resizeWidth: Math.round(v.videoWidth * s), resizeHeight: Math.round(v.videoHeight * s), resizeQuality: 'low' }); if (!this.worker) { bitmap.close(); this.busy = 0; return; } this.worker.postMessage({ type: 'frame', t, bitmap }, [bitmap]); } catch { this.busy = 0; } }
  stopCamera() { this.run = null; this.stream?.getTracks().forEach((t) => t.stop()); this.stream = null; this.videoEl.srcObject = null; const was = this.cameraReady; this.cameraReady = false; this.cameraStarting = false; this.mode = 'mouse'; this.pose.handDetected = false; this.pose.bh = null; this.ctx.clearRect(0, 0, this.overlayCanvas.width, this.overlayCanvas.height); if (was) this.onStatusChange({ type: 'stopped', mode: 'mouse' }); }

  /** AI natijasi keldi */
  ingest(m) {
    const now = performance.now(); this.times.push(now); while (now - this.times[0] > 1000) this.times.shift(); this.trackingFps = this.times.length; this.infer += (m.ms - this.infer) * 0.1; this.latency += (now - m.t - this.latency) * 0.1; if (!m.lm || !m.wl || m.score < 0.5) { this.draw(null, m); return; }
    const lm = m.lm, asp = m.w / m.h; let x = 0, y = 0; for (const i of [0, 5, 9, 13, 17]) { x += lm[i][0] / 5; y += lm[i][1] / 5; } if (this.mirror) x = 1 - x; const D = (a, b) => Math.hypot((lm[a][0] - lm[b][0]) * asp, lm[a][1] - lm[b][1]);
    // uzoqlik: haqiqiy qo'l o'lchami va rasmdagi o'lcham nisbati, shuning uchun qo'l burilsa adashmaydi
    const spread = (q, k) => { let a = 0, b = 0; for (const p of q) { a += p[0] * k; b += p[1]; } a /= 21; b /= 21; let s = 0; for (const p of q) s += (p[0] * k - a) ** 2 + (p[1] - b) ** 2; return Math.sqrt(s / 21); }, si = spread(lm, asp), sw = spread(m.wl, 1), span = sw > 0.01 ? si / sw * 0.06 : D(0, 9); 
    if (this.raw && now - this.lastSeen < 400 && Math.hypot((x - this.raw.x) * asp, y - this.raw.y) > 0.35 && !this.jumped) { this.jumped = true; this.draw(null, m); return; } // bir kadrlik adashish (yuz, yeng) qo'l deb olinmaydi
    this.jumped = false; this.raw = { x, y, span }; this.img = { x: this.mirror ? 1 - x : x, y, h: si > 0.001 ? sw / si : 1 };
    this.vote = clamp(this.vote + (m.side === 'Left' ? -1 : 1), -6, 6); this.side = this.vote >= 0 ? 'Right' : 'Left'; if (now - this.lastSeen > 500) this.makeFilters(); if (now - this.lastSeen > 1500) this.hist = null; this.lastSeen = now;
    if (!this.calibrated) { const h = (this.hist ??= []); h.push([x, y, span]); if (h.length >= 12) { const md = (i) => h.map((v) => v[i]).sort((a, b) => a - b)[h.length >> 1]; this.center = { x: clamp(md(0), 0.2, 0.8), y: clamp(md(1), 0.3, 0.75), span: clamp(md(2), 0.05, 0.6) }; this.hist = null; this.calibrated = true; this.makeFilters(); } }
    // rasm balandligi = 1. Telefon tik tursa ham, yotiq tursa ham bir xil harakat bir xil masofa beradi
    const k = this.sensitivity * 2.3, gx = clamp(CENTER.x + 0.05 + (x - this.center.x) * asp * k * 1.15, -1.4, 1.4), gy = clamp(CENTER.y - (y - this.center.y) * k * 0.85, -0.12, 1.0), gz = clamp(CENTER.z - Math.log(Math.max(0.02, span) / this.center.span) * 0.95 * this.sensitivity, 0.9, 2.1), t = m.t / 1000, q = [gx, gy, gz].map((v, i) => this.f[i].next(v, t)); this.pred.observe(q, m.t);
    const P = palmPose(m.wl, this.side, this.mirror); if (Math.abs(P.palm[2]) > 0.25) this.bh = P.palm[2] > 0; const s = this.bh ? -1 : 1, n = this.fn; const nx = n[0].next(P.palm[0] * s, t), ny = n[1].next(P.palm[1] * s, t), roll = n[2].next(clamp(P.roll, -1.3, 1.3), t); this.ori = { nx: clamp(nx * 0.7, -0.6, 0.6), ny: clamp(ny * 0.55 + 0.03, -0.35, 0.5), roll }; const tip = [8, 12, 16, 20].reduce((a, i) => a + Math.hypot(...sub(m.wl[i], m.wl[0])), 0) / 4; this.pose.grip = clamp(1.3 - tip * 6.5, 0.15, 1); this.pose.confidence = m.score; this.pose.detectedSide = this.side === 'Right' ? "O'ng" : 'Chap'; this.draw(lm, m);
  }
  /** Raqib videosi uchun: kaft rasmning qayerida (ko'zgulanmagan) */
  handInImage() { return this.cameraReady && this.img && performance.now() - this.lastSeen < 400 ? this.img : null; }
  updatePointer(cx, cy, r) { if (r.width <= 0) return; this.pointer.x = clamp(((cx - r.left) / r.width) * 2 - 1, -1, 1); this.pointer.y = clamp(((cy - r.top) / r.height) * 2 - 1, -1, 1); this.pointer.on = true; }
  update(now) { const dt = clamp((now - this.lastUpdate) / 1000, 0.001, 0.1); this.lastUpdate = now; if (this.mode === 'camera' && this.cameraReady) this.fromCamera(now, dt); else this.fromPointer(now, dt); return this.pose; }
  fromCamera(now, dt) {
    const p = this.pose, age = now - this.lastSeen; p.handDetected = age < 260; if (!p.handDetected || this.pred.last < 0) { p.vx *= 0.85; p.vy *= 0.85; p.vz *= 0.85; return; }
    const a = this.pred.at(now + 28).x, k = 1 - Math.exp(-dt * 80), ox = p.x, oy = p.y, oz = p.z; p.x += (clamp(a[0], -1.45, 1.45) - p.x) * k; p.y += (clamp(a[1], -0.15, 1.05) - p.y) * k; p.z += (clamp(a[2], 0.85, 2.15) - p.z) * k; const v = 1 - Math.exp(-dt * 30); p.vx += (clamp((p.x - ox) / dt, -12, 12) - p.vx) * v; p.vy += (clamp((p.y - oy) / dt, -10, 10) - p.vy) * v; p.vz += (clamp((p.z - oz) / dt, -14, 14) - p.vz) * v;
    const o = this.ori; if (o) { const l = Math.hypot(o.nx, o.ny, 1); p.nx = o.nx / l; p.ny = o.ny / l; p.nz = -1 / l; p.roll = o.roll; p.pitch = Math.asin(p.ny); p.yaw = Math.atan2(p.nx, 1); p.bh = this.bh; }
  }
  fromPointer(now, dt) {
    const p = this.pose, u = this.pointer, tx = u.x * 1.15, ty = 0.24 - u.y * 0.30, k = 1 - Math.exp(-dt * 26), ox = p.x, oy = p.y; p.x += (clamp(tx, -1.3, 1.3) - p.x) * k; p.y += (clamp(ty, 0.0, 0.8) - p.y) * k; const vx = (p.x - ox) / dt, vy = (p.y - oy) / dt; p.vx += (vx - p.vx) * 0.4; p.vy += (vy - p.vy) * 0.4; const push = clamp(p.vy * 2.6 + Math.abs(p.vx) * 0.25, 0, 7); p.z += (CENTER.z - push * 0.035 - p.z) * k; p.vz = -push; // tepaga siltash = oldinga zarba
    p.nx = clamp(-p.x * 0.18 + p.vx * 0.05, -0.4, 0.4); p.ny = clamp(0.04 + p.vy * 0.03, -0.1, 0.3); p.nz = -1; p.roll = clamp(p.vx * 0.06, -0.5, 0.5); p.pitch = p.ny; p.yaw = p.nx; p.bh = null; p.handDetected = false;
  }
  draw(lm, m) { const c = this.overlayCanvas, g = this.ctx; if (c.width !== m.w) { c.width = m.w; c.height = m.h; } g.clearRect(0, 0, c.width, c.height); const X = (v) => (this.mirror ? 1 - v : v) * c.width, Y = (v) => v * c.height; g.strokeStyle = 'rgba(255,255,255,.45)'; g.lineWidth = 1.5; g.beginPath(); g.arc(this.center.x * c.width, this.center.y * c.height, 14, 0, 7); g.stroke(); if (!lm) return; g.lineCap = 'round'; g.strokeStyle = '#ffb02e'; g.lineWidth = 3; for (const [a, b] of BONES) { g.beginPath(); g.moveTo(X(lm[a][0]), Y(lm[a][1])); g.lineTo(X(lm[b][0]), Y(lm[b][1])); g.stroke(); } g.fillStyle = '#fff'; for (const p of lm) { g.beginPath(); g.arc(X(p[0]), Y(p[1]), 3, 0, 7); g.fill(); } }
}
