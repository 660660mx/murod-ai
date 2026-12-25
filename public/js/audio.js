// 3D ovoz: har bir tovush o'z joyidan, odam qulog'i o'lchovlari (HRTF) orqali eshitiladi. Zal aks-sadosi hajmi va devorlaridan hisoblanadi.
import { Ovoz3D } from '../lib/ovoz3d.js';
const exp = Math.exp, sin = Math.sin, PI2 = Math.PI * 2, rnd = Math.random;
/** Urilgan narsa o'z ohanglarida jaranglaydi: [Hz, so'nish s, kuch]; click: keng polosali zarba */
function hit(sr, modes, { click = 0.5, clickT = 0.0012, low = 0, lowF = 180, lowT = 0.03, len = 0.12, att = 0.00012 } = {}) { const n = Math.floor(sr * len), y = new Float32Array(n); for (const [f, t, a] of modes) { const w = PI2 * f * (0.985 + rnd() * 0.03) / sr, ph = rnd() * 0.5; for (let i = 0; i < n; i++) y[i] += a * sin(w * i + ph) * exp(-i / (t * sr)); } let l = 0; for (let i = 0; i < n; i++) { const t = i / sr; l += (rnd() * 2 - 1 - l) * 0.7; y[i] = (y[i] + l * click * exp(-t / clickT) + low * sin(PI2 * lowF * t) * exp(-t / lowT)) * (1 - exp(-t / att)); } let m = 0; for (const v of y) m = Math.max(m, Math.abs(v)); for (let i = 0; i < n; i++) y[i] /= m; return y; }
function noiseSweep(sr, len, f, q, env) { const n = Math.floor(sr * len), y = new Float32Array(n); let a = 0, b = 0; for (let i = 0; i < n; i++) { const t = i / n, w = 2 * Math.sin(Math.PI * Math.min(0.24, f(t) / sr)), x = rnd() * 2 - 1; const h = x - a - q * b; b += w * h; a += w * b; y[i] = b * env(t); } let m = 0; for (const v of y) m = Math.max(m, Math.abs(v)); for (let i = 0; i < n; i++) y[i] /= m || 1; return y; }

class SoundEngine {
  constructor() { this.O = null; this.muted = false; this.ready = false; this.ear = [[0, 0.9, 2.2], [0, 0, -1]]; this.lastStep = 0; }
  /** Brauzer ovozni faqat bosilgandan keyin yoqadi */
  init() { if (this.O) { if (this.O.ctx && this.O.ctx.state === 'suspended') this.O.ctx.resume().catch(() => {}); return this.p; } const O = this.O = new Ovoz3D({ asos: '/assets/' }); this.p = O.ishga().then(() => { this.make(); O.muhit({ T: 21, namlik: 45, yerAks: 0.5, xona: { hajm: 1450, yuza: 840, yutish: [0.17, 0.30] } }); O.ovozlik(this.muted ? 0 : 1); this.ready = true; this.ambient(); }).catch((e) => console.warn('Ovoz ishlamadi:', e.message)); return this.p; }
  make() { const O = this.O, sr = O.ctx.sampleRate, add = (n, f, db) => { for (let i = 0; i < 4; i++) O.qosh(n + i, f(), sr, { tur: 'voqea', db }); };
    add('stol', () => hit(sr, [[1080, 0.0075, 1], [2050, 0.004, 0.45], [4300, 0.002, 0.3], [430, 0.013, 0.35]], { click: 0.5, low: 0.28, lowF: 165, lowT: 0.022 }), 74);
    add('raketka', () => hit(sr, [[820, 0.0085, 1], [1420, 0.006, 0.55], [2700, 0.0025, 0.25]], { click: 0.35, clickT: 0.002, low: 0.45, lowF: 240, lowT: 0.013, att: 0.0003 }), 76);
    add('smash', () => hit(sr, [[960, 0.009, 1], [1720, 0.006, 0.7], [3500, 0.003, 0.5]], { click: 0.95, clickT: 0.0022, low: 0.6, lowF: 210, lowT: 0.017 }), 84);
    add('pol', () => hit(sr, [[690, 0.009, 1], [1500, 0.004, 0.4]], { click: 0.3, low: 0.4, lowF: 120, lowT: 0.03 }), 64);
    add('tor', () => { const a = noiseSweep(sr, 0.16, (t) => 1400 - 900 * t, 0.8, (t) => exp(-t * 7)), b = hit(sr, [[310, 0.02, 1], [140, 0.05, 0.8]], { click: 0.2, len: 0.16 }); return a.map((v, i) => v * 0.5 + (b[i] || 0) * 0.6); }, 62);
    add('siltash', () => noiseSweep(sr, 0.2, (t) => 350 + 900 * sin(Math.PI * t), 0.5, (t) => sin(Math.PI * t) ** 2), 50);
    add('kross', () => { const n = Math.floor(sr * 0.11), y = new Float32Array(n); let ph = 0; const f0 = 1500 + rnd() * 900; for (let i = 0; i < n; i++) { const t = i / n; ph += PI2 * (f0 * (1 + 0.25 * t) + 120 * (rnd() - 0.5)) / sr; y[i] = (sin(ph) + 0.4 * sin(2 * ph) + 0.3 * (rnd() - 0.5)) * sin(Math.PI * t) ** 1.5; } return y; }, 56);
    add('bip', () => { const n = Math.floor(sr * 0.5), y = new Float32Array(n); for (let i = 0; i < n; i++) { const t = i / sr; y[i] = (sin(PI2 * 880 * t) + 0.3 * sin(PI2 * 1760 * t)) * Math.min(1, t / 0.005) * exp(-t / 0.16); } return y; }, 58); }
  ambient() { this.O.tovush('shamol', { p: [-5, 4.4, -4], db: 33, halqa: true, tezlik: 0.6, muhim: true, r: 1.5 }); this.O.tovush('shamol', { p: [5, 4.4, 1], db: 32, halqa: true, tezlik: 0.52, muhim: true, r: 1.5 }); }
  play(n, p, db, rate = 1, extra = {}) { if (!this.ready || this.muted) return null; return this.O.tovush(n + (rnd() * 4 | 0), { p: [...p], db, tezlik: rate * (0.97 + rnd() * 0.06), halqa: false, r: 0.03, ...extra }); }
  /** Kamera qayerda bo'lsa, quloq o'sha yerda */
  listen(p, f) { this.ear = [p, f]; if (this.O) this.O.tingla(p, f); }
  setMuted(m) { this.muted = !!m; if (this.O && this.O.ctx) this.O.ovozlik(m ? 0 : 1); }
  paddle(p, speed = 5, smash = false) { this.play(smash ? 'smash' : 'raketka', p, 53 + 22 * Math.log10(Math.max(1, speed) / 2) + (smash ? 5 : 0), 0.95 + Math.min(0.12, speed * 0.01), { muhim: true }); }
  table(p, v = 2) { this.play('stol', p, 54 + 22 * Math.log10(Math.max(0.15, v) / 2), 0.98 + Math.min(0.1, v * 0.015), { muhim: true }); }
  floor(p, v = 3) { this.play('pol', p, 56 + 22 * Math.log10(Math.max(0.15, v) / 3)); }
  net(p, v = 5) { this.play('tor', p, 56 + 14 * Math.log10(Math.max(0.5, v) / 5)); }
  whoosh(p, v) { this.play('siltash', p, 38 + 26 * Math.log10(Math.max(1, v) / 3), 0.8 + v * 0.05); }
  step(p, v = 1) { const now = performance.now(); if (!this.ready || this.muted || now - this.lastStep < 70) return; this.lastStep = now; const b = this.O.buf.qadam_yogoch; if (b) this.O.tovush('qadam_yogoch', { p: [...p], db: 52 + Math.min(9, v * 4), halqa: false }); if (v > 0.9 && rnd() < 0.35) this.play('kross', p, 45 + Math.min(8, v * 3)); }
  point(won) { this.play('bip', [2.6, 0.4, 0], 52, won ? 1 : 0.8); }
  applause(sec = 2.4, db = 60) { if (!this.ready || this.muted) return; for (const p of [[-5.5, 0.4, -2], [5.8, 0.4, 0.5]]) { const h = this.O.tovush('qarsak', { p, db, halqa: true, kirish: 0.25, r: 2 }); setTimeout(() => h.toxta(0.9), sec * 1000); } }
  chime() { if (!this.ready) return; this.play('bip', [this.ear[0][0], this.ear[0][1], this.ear[0][2] - 0.8], 56, 1); setTimeout(() => this.play('bip', [this.ear[0][0], this.ear[0][1], this.ear[0][2] - 0.8], 56, 1.5), 140); }
}
export const soundEngine = new SoundEngine();
