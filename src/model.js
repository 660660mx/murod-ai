// Lab modeli: kichik neyron tarmoq (kadr -> tovush guruhi) + Viterbi (tovushlar ketma-ketligi -> soʻz). Kutubxonasiz, telefon va kompyuterda bir xil ishlaydi.
import { GURUH, tovushlar, kutilganVaqt } from "./tovush.js"; import { NB, FPS } from "./belgi.js";
export const OYNA = [-7, -5, -4, -3, -2, -1, 0, 1, 2, 3, 4, 5, 7], KIR = OYNA.length * NB, SINF = GURUH.length;
export const tasodif = (s) => () => { s |= 0; s = (s + 0x6d2b79f5) | 0; let t = Math.imul(s ^ (s >>> 15), 1 | s); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };
export class Tarmoq {
  constructor(O = [KIR, 96, 64, SINF], r = tasodif(7)) { this.O = O; this.W = []; this.B = []; for (let l = 0; l + 1 < O.length; l++) { const w = new Float32Array(O[l] * O[l + 1]), s = Math.sqrt(2 / O[l]); for (let i = 0; i < w.length; i++) w[i] = s * Math.sqrt(-2 * Math.log(r() + 1e-9)) * Math.cos(6.2831853 * r()); if (l === O.length - 2) for (let i = 0; i < w.length; i++) w[i] *= 0.1; this.W.push(w); this.B.push(new Float32Array(O[l + 1])); } this.log0 = new Float32Array(SINF).fill(-Math.log(SINF)); this.qadam = 0; }
  static och(j) { const m = new Tarmoq(j.O); m.W = j.W.map((x) => Float32Array.from(x)); m.B = j.B.map((x) => Float32Array.from(x)); m.log0 = Float32Array.from(j.log0); return m; }
  yig() { const q = (a) => Array.from(a, (x) => Math.round(x * 1e4) / 1e4); return { O: this.O, W: this.W.map(q), B: this.B.map(q), log0: q(this.log0) }; }
  nusxa() { return Tarmoq.och({ O: this.O, W: this.W, B: this.B, log0: this.log0 }); }
  /** oldinga hisob; A[l] qatlam natijalari. Oxirgisi: log-ehtimol */
  hisob(x, A) { const L = this.W.length; A[0].set(x); for (let l = 0; l < L; l++) { const n = this.O[l], m = this.O[l + 1], a = A[l], b = A[l + 1], w = this.W[l], o = this.B[l]; for (let j = 0; j < m; j++) { let s = o[j]; const q = j * n; for (let i = 0; i < n; i++) s += a[i] * w[q + i]; b[j] = l < L - 1 && s < 0 ? s * 0.05 : s; } } const y = A[L]; let mx = -1e9; for (const v of y) if (v > mx) mx = v; let s = 0; for (const v of y) s += Math.exp(v - mx); const z = mx + Math.log(s); for (let i = 0; i < y.length; i++) y[i] -= z; return y; }
  joy() { return this.O.map((n) => new Float32Array(n)); }
  /** D: { X: Float32Array(n*KIR), Y: Uint8Array, V: vazn }. Adam, kichik guruhlar, dropout. xabar(davr, xato) */
  oqit(D, { davr = 8, tez = 0.002, guruh = 64, tush = 0.15, r = tasodif(11), xabar } = {}) {
    const n = D.Y.length, L = this.W.length, A = this.joy(), G = this.O.map((x) => new Float32Array(x)), gw = this.W.map((w) => new Float32Array(w.length)), gb = this.B.map((b) => new Float32Array(b.length)), Z = () => [...this.W, ...this.B].map((x) => new Float32Array(x.length)), M1 = Z(), M2 = Z(), T = new Uint32Array(n), x = new Float32Array(this.O[0]); for (let i = 0; i < n; i++) T[i] = i; let q = 0; const jami = Math.ceil(n / guruh) * davr;
    for (let e = 0; e < davr; e++) { for (let i = n - 1; i > 0; i--) { const j = Math.floor(r() * (i + 1)), t = T[i]; T[i] = T[j]; T[j] = t; } let xato = 0, vs = 0;
      for (let b = 0; b < n; b += guruh) { for (const g of gw) g.fill(0); for (const g of gb) g.fill(0); const oxir = Math.min(n, b + guruh); let gv = 0;
        for (let k = b; k < oxir; k++) { const i = T[k], y = D.Y[i], v = D.V ? D.V[i] : 1; for (let c = 0; c < x.length; c++) x[c] = r() < tush ? 0 : D.X[i * x.length + c] / (1 - tush) + (r() - 0.5) * 0.12; const p = this.hisob(x, A); xato -= p[y] * v; vs += v; gv += v; const go = G[L]; for (let c = 0; c < SINF; c++) go[c] = (Math.exp(p[c]) - (c === y ? 0.92 : 0) - 0.08 / SINF) * v;
          for (let l = L - 1; l >= 0; l--) { const N = this.O[l], M = this.O[l + 1], a = A[l], w = this.W[l], g = gw[l], d = G[l + 1], ol = G[l]; if (l) ol.fill(0); for (let j = 0; j < M; j++) { const dj = d[j]; if (!dj) continue; gb[l][j] += dj; const o = j * N; for (let c = 0; c < N; c++) g[o + c] += dj * a[c]; if (l) for (let c = 0; c < N; c++) ol[c] += dj * w[o + c]; } if (l) for (let c = 0; c < N; c++) if (a[c] < 0) ol[c] *= 0.05; } }
        q++; const lr = tez * Math.min(1, q / 40) * (0.5 + 0.5 * Math.cos(Math.PI * Math.min(1, q / jami))) + 1e-5, P = [...this.W, ...this.B], GG = [...gw, ...gb], c1 = 1 - 0.9 ** q, c2 = 1 - 0.999 ** q;
        for (let s = 0; s < P.length; s++) { const p = P[s], g = GG[s], a = M1[s], c = M2[s], wd = s < L ? 0.01 : 0; for (let i = 0; i < p.length; i++) { const d = g[i] / gv; a[i] += (d - a[i]) * 0.1; c[i] += (d * d - c[i]) * 0.001; p[i] -= lr * (a[i] / c1 / (Math.sqrt(c[i] / c2) + 1e-7) + wd * p[i]); } } }
      xabar?.(e + 1, xato / vs, davr); }
    return this; }
  /** butun video: n x SINF log-ehtimol */
  log(F, n) { const o = new Float32Array(n * SINF), A = this.joy(), x = new Float32Array(this.O[0]); for (let i = 0; i < n; i++) { oyna(F, n, i, x); o.set(this.hisob(x, A), i * SINF); } return o; }
}
export function oyna(F, n, i, x, o = 0) { for (let k = 0; k < OYNA.length; k++) { const j = Math.max(0, Math.min(n - 1, i + OYNA[k])) * NB; for (let c = 0; c < NB; c++) x[o + k * NB + c] = F[j + c]; } }
/** Soʻz tovushlarini a..b kadrlarga eng mos joylashtirish. Qaytadi: { ball: har kadrga oʻrtacha, yol: har kadr qaysi tovush } */
export function viterbi(P, log0, T, a, b, yolKerak = false) {
  const n = b - a, m = T.length; if (n < 1 || !m) return { ball: -99, yol: [] }; const e = (t, j) => P[(a + t) * SINF + T[j].g] - 0.7 * log0[T[j].g], d = T.reduce((s, x) => s + x.d, 0); let o = new Float32Array(m).fill(-1e9); const iz = yolKerak ? new Int8Array(n * m) : null;
  o[0] = e(0, 0); if (m > 1) o[1] = e(0, 1) - 1.2;
  for (let t = 1; t < n; t++) { const y = new Float32Array(m); for (let j = 0; j < m; j++) { const uzun = T[j].d / d * n, tur = o[j] - 0.55 / Math.max(1, uzun), kel = j ? o[j - 1] - 0.1 : -1e9, sak = j > 1 ? o[j - 2] - 1.6 : -1e9; let v = tur, z = 0; if (kel > v) { v = kel; z = 1; } if (sak > v) { v = sak; z = 2; } y[j] = v + e(t, j); if (iz) iz[t * m + j] = z; } o = y; }
  let j = m - 1, s = o[j]; if (m > 1 && o[m - 2] - 1.2 > s) { j = m - 2; s = o[j] - 1.2; } const yol = []; if (iz) { for (let t = n - 1; t >= 0; t--) { yol[t] = j; j -= iz[t * m + j]; if (j < 0) j = 0; } }
  const nis = Math.log((n / FPS) / kutilganVaqt(T)); return { ball: s / n - 0.22 * nis * nis * Math.min(1, 12 / n + 0.4), yol };
}
/** Lab kadrlaridan soʻz: lugʻatdan eng yaqinlari */
export function sozTop(P, log0, a, b, lugat, k = 5) { return lugat.map((s) => ({ s, ball: viterbi(P, log0, (kesh[s] ??= tovushlar(s)), a, b).ball })).sort((x, y) => y.ball - x.ball).slice(0, k); }
const kesh = Object.create(null);
