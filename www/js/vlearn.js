/* Ovozni soʻzma-soʻz oʻrganish. Har soʻzning oʻzingiz aytgan namunasi telefonda saqlanadi va yangi gap shu namunalarga
   taqqoslanadi (MFCC belgilar, vaqtga moslashgan solishtirish). Shuning uchun sheva, talaffuz va oʻzingiz oʻylab topgan soʻz ham ishlaydi. */
(function () {
'use strict';
const SR = 16000, WIN = 400, HOP = 160, N = 512, MEL = 26, CEP = 12, DIM = CEP * 2 + 1, KEEP = 6;
const cos = new Float64Array(N / 2), sin = new Float64Array(N / 2), ham = new Float64Array(WIN), rev = new Uint16Array(N); for (let i = 0; i < N / 2; i++) { cos[i] = Math.cos(2 * Math.PI * i / N); sin[i] = Math.sin(2 * Math.PI * i / N); } for (let i = 0; i < WIN; i++) ham[i] = .54 - .46 * Math.cos(2 * Math.PI * i / (WIN - 1)); for (let i = 0; i < N; i++) { let r = 0; for (let b = 0; b < 9; b++) if (i >> b & 1) r |= 256 >> b; rev[i] = r; }
const m2 = f => 1127 * Math.log(1 + f / 700), edge = []; for (let i = 0; i < MEL + 2; i++) edge.push(700 * (Math.exp((m2(120) + (m2(7200) - m2(120)) * i / (MEL + 1)) / 1127) - 1) * N / SR);
const dct = []; for (let k = 1; k <= CEP; k++) { const a = new Float64Array(MEL); for (let i = 0; i < MEL; i++) a[i] = Math.cos(Math.PI * k * (i + .5) / MEL) * (1 + 11 * Math.sin(Math.PI * k / 22)) / 12; dct.push(a); }
function fft(re, im) { for (let i = 0; i < N; i++) { const j = rev[i]; if (j > i) { let t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t; } } for (let s = 2; s <= N; s <<= 1) { const h = s >> 1, q = N / s; for (let i = 0; i < N; i += s) for (let j = 0; j < h; j++) { const c = cos[j * q], d = -sin[j * q], a = i + j, b = a + h, x = re[b] * c - im[b] * d, y = re[b] * d + im[b] * c; re[b] = re[a] - x; im[b] = im[a] - y; re[a] += x; im[a] += y; } } }
/* tovush → belgilar. Jim boshi va oxiri kesiladi; oʻrtacha va yoyilish tenglashtiriladi (mikrofon va xona farqi yoʻqoladi) */
function feats(x) {
  const n = Math.max(0, Math.floor((x.length - WIN) / HOP) + 1); if (n < 12) return null; const C = [], E = new Float64Array(n), re = new Float64Array(N), im = new Float64Array(N), L = new Float64Array(MEL);
  for (let f = 0; f < n; f++) { re.fill(0); im.fill(0); let e = 1e-9; const o = f * HOP; for (let i = 0; i < WIN; i++) { const v = x[o + i], p = o + i ? x[o + i - 1] : 0; e += v * v; re[i] = (v - .97 * p) * ham[i]; } E[f] = 10 * Math.log10(e / WIN); fft(re, im); for (let m = 0; m < MEL; m++) { const a = edge[m], b = edge[m + 1], c = edge[m + 2]; let s = 1e-10; for (let k = Math.ceil(a); k <= c && k < 256; k++) s += (re[k] * re[k] + im[k] * im[k]) * (k < b ? (k - a) / (b - a) : (c - k) / (c - b)); L[m] = Math.log(s); } const c = new Float32Array(CEP); for (let k = 0; k < CEP; k++) { let s = 0; for (let m = 0; m < MEL; m++) s += L[m] * dct[k][m]; c[k] = s; } C.push(c); }
  const S = [...E].sort((a, b) => a - b), top = S[Math.floor(n * .95)], low = S[Math.floor(n * .08)], th = Math.max(top - 32, low + Math.min(9, (top - low) * .35)); let a = 0, z = n - 1; while (a < z && !(E[a] > th && E[a + 1] > th)) a++; while (z > a && !(E[z] > th && E[z - 1] > th)) z--; a = Math.max(0, a - 2); z = Math.min(n - 1, z + 2); if (z - a < 11) return null;
  return norm(C.slice(a, z + 1), E.slice(a, z + 1), a);
}
function norm(C, E, off) {
  const n = C.length, F = new Float32Array(n * DIM), mu = new Float64Array(CEP), sd = new Float64Array(CEP); let mx = -1e9; for (const e of E) mx = Math.max(mx, e); for (const c of C) for (let k = 0; k < CEP; k++) mu[k] += c[k] / n; for (const c of C) for (let k = 0; k < CEP; k++) sd[k] += (c[k] - mu[k]) ** 2 / n;
  for (let i = 0; i < n; i++) { const p = C[Math.max(0, i - 2)], q = C[Math.min(n - 1, i + 2)]; for (let k = 0; k < CEP; k++) { const s = Math.sqrt(sd[k]) + .15; F[i * DIM + k] = (C[i][k] - mu[k]) / s; F[i * DIM + CEP + k] = (q[k] - p[k]) / s * .55; } F[i * DIM + CEP * 2] = Math.max(-40, E[i] - mx) / 14; }
  return { n, F, off: off || 0 };
}
const part = (f, a, z) => { a = Math.max(0, a); z = Math.min(f.n, z); return z - a < 10 ? null : { n: z - a, F: f.F.slice(a * DIM, z * DIM), off: 0 }; };
/* U ning har kadri bir marta hisoblanadi; namunada 0, 1 yoki 2 qadam yuriladi. S[j] – j-kadrdan boshlash narxi. Javob: j-kadrda tugash narxi */
function walk(U, T, S) {
  const n = U.n, m = T.n, out = new Float64Array(n + 1).fill(1e9), A = U.F, B = T.F; let P = new Float64Array(m).fill(1e9), Q = new Float64Array(m), H = new Uint8Array(m), G = new Uint8Array(m);
  for (let j = 0; j < n; j++) {
    for (let i = 0; i < m; i++) {
      let b = P[i] + (H[i] >= 2 ? 1.6 : .22), h = H[i] + 1; if (i && P[i - 1] <= b) { b = P[i - 1]; h = 0; } if (i > 1 && P[i - 2] + .3 < b) { b = P[i - 2] + .3; h = 0; } if (i < 3 && S[j] + i * .3 < b) { b = S[j] + i * .3; h = 0; }
      if (b > 1e8) { Q[i] = 1e9; continue; } let s = 0; const x = j * DIM, y = i * DIM; for (let k = 0; k < DIM; k++) { const d = A[x + k] - B[y + k]; s += d * d; } Q[i] = b + Math.sqrt(s / DIM); G[i] = h;
    } let t = P; P = Q; Q = t; t = H; H = G; G = t; out[j + 1] = Math.min(P[m - 1], (m > 1 ? P[m - 2] : 1e9) + .3, (m > 2 ? P[m - 3] : 1e9) + .6);
  } return out;
}
const zero = n => { const a = new Float64Array(n + 1).fill(1e9); a[0] = 0; for (let i = 1; i < 6 && i <= n; i++) a[i] = i * .7; return a; };
const tail = (o, n) => Math.min(o[n], ...[1, 2, 3, 4, 5].map(k => n > k ? o[n - k] + k * .7 : 1e9));
/* ikki soʻz orasidagi jimlik yoki «yuraman» kabi mayda soʻz: arzon emas, lekin mumkin */
const gap = o => { const a = Float64Array.from(o); for (let i = 1; i < a.length; i++) a[i] = Math.min(a[i], a[i - 1] + 1.05); return a; };
const best = (U, L, S) => { let r = null; for (const T of L) { if (T.n > U.n * 2.4) continue; const o = walk(U, T, S); if (!r) r = o; else for (let i = 0; i < o.length; i++) if (o[i] < r[i]) r[i] = o[i]; } return r; };
/* D – {belgi: [namuna,…]}; joiz – shu yerda mumkin boʻlgan belgilar. r0…r8 daraja, s0…s3 rang, qolgani – buyruq */
function ask(U, D, joiz) {
  if (!U) return null; const Z = zero(U.n), R = [], K = Object.keys(D).filter(k => D[k]?.length && (!joiz || joiz(k))), rk = K.filter(k => /^r\d$/.test(k)), sk = K.filter(k => /^s\d$/.test(k)), one = K.filter(k => !/^[rs]\d$/.test(k));
  for (const k of one) { const o = best(U, D[k], Z); if (o) R.push([k, tail(o, U.n) / U.n]); } for (const k of rk) { const o = best(U, D[k], Z); if (!o) continue; R.push([k, tail(o, U.n) / U.n]); if (sk.length) { const g = gap(o); for (const s of sk) { if (joiz?.birga && !joiz.birga(k + s)) continue; const q = best(U, D[s], g); if (q) R.push([k + s, tail(q, U.n) / U.n]); } } } if (!rk.length || joiz?.suit || joiz?.birga) for (const k of sk) { const o = best(U, D[k], Z); if (o) R.push([k, tail(o, U.n) / U.n]); }
  if (!R.length) return null; R.sort((a, b) => a[1] - b[1]); return { k: R[0][0], d: R[0][1], gap: R[1] ? R[1][1] - R[0][1] : .2, k2: R[1]?.[0], all: R };
}
/* yangi namuna: juda oʻxshashi almashtiriladi, joy toʻlsa eng «begona»si chiqadi */
function add(D, k, f, own) { if (!f || f.n < 10 || f.n > 260) return false; const A = D[k] ||= [], z = { n: f.n, F: f.F, own: own ? 1 : 0 }; A.push(z); if (A.length > KEEP) { const c = A.map((a, i) => A.reduce((s, b, j) => i === j ? s : s + dist(a, b), 0) + (a.own ? 0 : .15) - (i === A.length - 1 ? .05 : 0)); A.splice(c.indexOf(Math.max(...c)), 1); } return true; }
const dist = (a, b) => (tail(walk(a, b, zero(a.n)), a.n) / a.n + tail(walk(b, a, zero(b.n)), b.n) / b.n) / 2;
const ok = r => !!r && r.d < .85 && (r.gap > .055 || r.d < .55 && r.gap > .03), sure = r => !!r && r.d < .7 && r.gap > .1;
const V = { feats, part, ask, add, dist, ok, sure, HOP }; if (typeof module !== 'undefined' && module.exports) module.exports = V; else self.VLEARN = V;
})();
