// Yuz nuqtalaridan lab oʻlchovlari. Joy, kattalik va bosh burilishidan xoli. (real-game-studio/lab.js asosida moslangan)
const { hypot } = Math;
export const LAB40 = [61, 146, 91, 181, 84, 17, 314, 405, 321, 375, 291, 409, 270, 269, 267, 0, 37, 39, 40, 185, 78, 95, 88, 178, 87, 14, 317, 402, 318, 324, 308, 415, 310, 311, 312, 13, 82, 81, 80, 191];
const I = Object.fromEntries(LAB40.map((n, i) => [n, i]));
export const NB = 10, FPS = 25;
const ay = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]], nk = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2], uz = (a, b) => hypot(a[0] - b[0], a[1] - b[1], a[2] - b[2]);
const vk = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]], nr = (a) => { const l = hypot(...a) || 1; return a.map((x) => x / l); };
/** P: 468/478 nuqta (0..1), w,h: kadr oʻlchami -> { lab: 41x3 (40 lab + iyak), koz: koʻzlar orasi px, yon: burilish } */
export function labOl(P, w, h) {
  const g = (i) => [P[i].x * w, P[i].y * h, (P[i].z ?? 0) * w], kc = g(33), ko = g(263), o = kc.map((v, i) => (v + ko[i]) / 2), X = nr(ay(ko, kc));
  const y0 = ay(g(2), o), k = nk(y0, X), Y = nr(y0.map((v, i) => v - k * X[i])), Z = vk(X, Y), s = uz(ko, kc) || 1, b = g(2), lab = new Float32Array(123);
  [...LAB40, 152].forEach((n, j) => { const d = ay(g(n), b); lab[j * 3] = nk(d, X) / s; lab[j * 3 + 1] = nk(d, Y) / s; lab[j * 3 + 2] = nk(d, Z) / s; });
  const l = hypot(g(1)[0] - g(234)[0], g(1)[1] - g(234)[1]), r = hypot(g(1)[0] - g(454)[0], g(1)[1] - g(454)[1]);
  return { lab, koz: hypot(ko[0] - kc[0], ko[1] - kc[1]), yon: Math.abs(l - r) / (l + r), ogiz: [(g(61)[0] + g(291)[0]) / 2, (g(0)[1] + g(17)[1]) / 2], burchak: Math.atan2(ko[1] - kc[1], ko[0] - kc[0]) };
}
/** 41x3 -> 10 ta oʻlchov: en, ochiqlik, yumaloqlik, chiqish, ust va past lab, iyak, burchak, yuza, qalinlik */
export function belgi(L, o = 0) {
  const p = (n) => { const i = o + (n === 152 ? 40 : I[n]) * 3; return [L[i], L[i + 1], L[i + 2]]; };
  const a = p(61), b = p(291), u = p(0), d = p(17), iu = p(13), id = p(14), ic = p(78), io = p(308), iy = p(152), en = uz(a, b), oc = uz(iu, id), ien = uz(ic, io), oc2 = (uz(p(81), p(178)) + uz(p(311), p(402))) / 2;
  return [en, oc, oc / (ien + 0.05), (u[2] + d[2] - a[2] - b[2]) / 2, u[1], d[1], iy[1], (a[1] + b[1] - u[1] - d[1]) / 2, ien * (oc + oc2) / 2, (uz(iu, u) + uz(d, id)) / 2];
}
/** Notekis vaqtdagi kadrlar -> sekundiga aniq 25 kadr. Yuz yoʻqolgan joy (0,25 s dan uzun) bor=0 */
export function tekisla(K, davom) {
  const n = Math.max(1, Math.floor(davom * FPS)), D = K.length ? K[0].lab.length : 123, lab = new Float32Array(n * D), bor = new Uint8Array(n); let j = 0;
  for (let i = 0; i < n; i++) { const t = i / FPS; while (j + 1 < K.length && K[j + 1].t <= t) j++; const a = K[j], b = K[Math.min(j + 1, K.length - 1)]; if (!a) break;
    const o = b.t - a.t, u = o > 0 ? Math.min(1, Math.max(0, (t - a.t) / o)) : 0; bor[i] = o <= 0.25 && t >= a.t - 0.06 && t <= b.t + 0.06 ? 1 : 0; for (let k = 0; k < D; k++) lab[i * D + k] = a.lab[k] + (b.lab[k] - a.lab[k]) * u; }
  return { n, lab, bor };
}
/** Butun video uchun belgilar; odamning oʻz ogʻziga nisbatan (mediana, tarqalish), shunda har xil odam bir oʻlchovga tushadi */
export function belgilar(lab, bor, n) {
  const F = new Float32Array(n * NB); for (let i = 0; i < n; i++) F.set(belgi(lab, i * 123), i * NB);
  for (let k = 0; k < NB; k++) { const v = []; for (let i = 0; i < n; i++) if (bor[i]) v.push(F[i * NB + k]); v.sort((a, b) => a - b); if (!v.length) continue;
    const q = (x) => v[Math.min(v.length - 1, Math.floor(x * v.length))], m = q(0.5), s = Math.max((q(0.9) - q(0.1)) / 2.56, 0.004); for (let i = 0; i < n; i++) F[i * NB + k] = Math.max(-4, Math.min(4, (F[i * NB + k] - m) / s)); }
  return F;
}
/** Ovoz balandligi bilan ogʻiz ochilishi mosmi? Dublyaj va siljigan ovozni topadi. siljish: +0,08 = lab 0,08 s kech */
export function moslik(F, bor, n, ovoz, sr) {
  const h = Math.round(sr / FPS), E = new Float32Array(n), O = new Float32Array(n); for (let i = 0; i < n; i++) { let s = 1e-9; for (let j = i * h; j < Math.min(ovoz.length, (i + 1) * h); j++) s += ovoz[j] * ovoz[j]; E[i] = Math.log(s / h + 1e-7); O[i] = F[i * NB + 1] + F[i * NB + 6] * 0.5; }
  const sil = (X) => X.map((_, i) => { let s = 0, c = 0; for (let j = Math.max(0, i - 1); j <= Math.min(n - 1, i + 1); j++) { s += X[j]; c++; } return s / c; }), e = sil(E), o = sil(O); let eng = { r: -1, siljish: 0 }; const R = [];
  for (let l = -12; l <= 12; l++) { let c = 0, x = 0, y = 0, xx = 0, yy = 0, xy = 0; for (let i = 0; i < n; i++) { const j = i + l; if (j < 0 || j >= n || !bor[j]) continue; const a = e[i], b = o[j]; c++; x += a; y += b; xx += a * a; yy += b * b; xy += a * b; } const r = c > 20 ? (xy / c - x * y / c / c) / Math.sqrt(Math.max(1e-9, (xx / c - (x / c) ** 2) * (yy / c - (y / c) ** 2))) : 0; R.push(r); if (r > eng.r) eng = { r, siljish: l / FPS }; }
  return { ...eng, nol: R[12] };
}
