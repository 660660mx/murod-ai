// yiqilish.js: a body that falls the way a body falls. 17 weighted points, joint limits, ground friction, g = 9.81.
// Works on a Jonli figure: takes over its current pose and speed, gives back a pose to stand up from.
import { SUYAK as S, qm, qv, qn, nl, qab } from "./jonli.js";
const { hypot, min, max, sqrt, sin, cos, atan2, ceil, abs } = Math;
//            pelvis chest head shL elL haL shR elR haR hiL knL anL toL hiR knR anR toR
const BONE = [1, 5, 6, S.armL, S.foreL, S.handL, S.armR, S.foreR, S.handR, S.thighL, S.calfL, S.footL, S.toeL, S.thighR, S.calfR, S.footR, S.toeR];
const MASS = [10, 14, 5, 5, 2.4, 1.4, 5, 2.4, 1.4, 6, 5, 2.2, 1.1, 6, 5, 2.2, 1.1]; // about 75 kg, shares from anthropometric tables (legs 32 %, arms 10 %, head 7 %)
const RAD = [.115, .10, .1, .075, .045, .035, .075, .045, .035, .10, .06, .05, .03, .10, .06, .05, .03];
const N = 17, G = 9.81, T = new Float32Array(16), V = new Float32Array(3);
const frame = (o, i, x, y) => { // rotation whose x and y axes follow the two given directions
  let l = hypot(...x) || 1; const X = x.map((k) => k / l), d = X[0] * y[0] + X[1] * y[1] + X[2] * y[2]; let Y = y.map((k, n) => k - d * X[n]); l = hypot(...Y) || 1; Y = Y.map((k) => k / l); const Z = [X[1] * Y[2] - X[2] * Y[1], X[2] * Y[0] - X[0] * Y[2], X[0] * Y[1] - X[1] * Y[0]], t = X[0] + Y[1] + Z[2]; let q;
  if (t > 0) { const s = sqrt(t + 1) * 2; q = [(Y[2] - Z[1]) / s, (Z[0] - X[2]) / s, (X[1] - Y[0]) / s, s / 4]; } else if (X[0] > Y[1] && X[0] > Z[2]) { const s = sqrt(1 + X[0] - Y[1] - Z[2]) * 2; q = [s / 4, (Y[0] + X[1]) / s, (Z[0] + X[2]) / s, (Y[2] - Z[1]) / s]; } else if (Y[1] > Z[2]) { const s = sqrt(1 + Y[1] - X[0] - Z[2]) * 2; q = [(Y[0] + X[1]) / s, s / 4, (Z[1] + Y[2]) / s, (Z[0] - X[2]) / s]; } else { const s = sqrt(1 + Z[2] - X[0] - Y[1]) * 2; q = [(Z[0] + X[2]) / s, (Z[1] + Y[2]) / s, s / 4, (X[1] - Y[0]) / s]; }
  o.set(q, i);
};
const inv = (o, i, a, j) => { o[i] = -a[j]; o[i + 1] = -a[j + 1]; o[i + 2] = -a[j + 2]; o[i + 3] = a[j + 3]; };

export class Yiqilish {
  /** j: Jonli, p/yaw: where it stands, v: its speed [x,y,z] in the world. yer(x,z): ground height. devor(p, r): pushes p out of walls (optional). */
  constructor(j, { p, yaw = 0, v = [0, 0, 0], yer = () => 0, devor = null, ishqalanish = .62 }) {
    this.j = j; this.p0 = [...p]; this.yer = yer; this.devor = devor; this.mu = ishqalanish; this.x = new Float32Array(N * 3); this.o = new Float32Array(N * 3); this.v = new Float32Array(N * 3); this.t = 0; this.tinch = 0; this.zarb = 0; const c = cos(yaw), s = sin(yaw), P = j.P, n = j.n; this.W0 = new Float32Array(n * 4); const ry = [0, sin(yaw / 2), 0, cos(yaw / 2)];
    for (let b = 0; b < n; b++) { T.set(ry); qm(this.W0, b * 4, T, 0, j.W, b * 4); } BONE.forEach((b, i) => { const x = P[b * 3], z = P[b * 3 + 2]; this.x[i * 3] = p[0] + x * c + z * s; this.x[i * 3 + 1] = p[1] + P[b * 3 + 1]; this.x[i * 3 + 2] = p[2] - x * s + z * c; });
    qv(V, 0, this.W0, S.head * 4, .1, .04, 0); for (let k = 0; k < 3; k++) this.x[6 + k] += V[k]; /* middle of the head, not its joint */ for (let i = 0; i < N; i++) for (let k = 0; k < 3; k++) this.v[i * 3 + k] = v[k]; this.x0 = this.x.slice();
    const D = (a, b) => hypot(this.x[a * 3] - this.x[b * 3], this.x[a * 3 + 1] - this.x[b * 3 + 1], this.x[a * 3 + 2] - this.x[b * 3 + 2]), L = j.len, C = (this.C = []), R = (a, b, lo, hi = lo, k = 1) => C.push([a, b, lo, hi, k]);
    for (const g of [[0, 9, 13], [1, 3, 6]]) for (let a = 0; a < 3; a++) for (let b = a + 1; b < 3; b++) R(g[a], g[b], D(g[a], g[b])); R(0, 1, D(0, 1)); for (const [a, b] of [[3, 9], [6, 13], [3, 13], [6, 9]]) R(a, b, D(a, b) * .74, D(a, b) * 1.09, .5); R(1, 2, D(1, 2)); R(2, 3, .17, .34, .6); R(2, 6, .17, .34, .6); R(0, 2, D(0, 1) * 1.02, 9);
    for (const a of [3, 6]) { R(a, a + 1, L.arm); R(a + 1, a + 2, L.fore); R(a, a + 2, (L.arm + L.fore) * .38, (L.arm + L.fore) * .985); R(a + 2, 0, .2, 9, .6); R(a + 2, 1, .17, 9, .6); R(a + 1, 0, .2, 9, .6); } for (const a of [9, 13]) { R(a, a + 1, L.thigh); R(a + 1, a + 2, L.calf); R(a, a + 2, (L.thigh + L.calf) * .36, (L.thigh + L.calf) * .995); const f = D(a + 2, a + 3); R(a + 2, a + 3, f); R(a + 1, a + 3, hypot(L.calf, f) * .84, L.calf + f * .72); R(a + 1, 1, .3, 9, .5); } R(10, 14, .13, 9, .7); R(11, 15, .1, 9, .7); R(10, 15, .1, 9, .7); R(11, 14, .1, 9, .7);
    this.tonus = [[9, 11], [13, 15], [1, 10], [1, 14], [3, 5], [6, 8], [2, 0], [1, 9], [1, 13]].map(([a, b]) => [a, b, D(a, b)]); /* reflexes: for about half a second the body fights to keep its shape */ this.F0 = new Float32Array(8); this.ramka(this.F0); this.D = new Float32Array(N * 4); this.im = MASS.map((m) => 1 / m);
  }
  ramka(o) { const x = this.x, d = (a, b) => [x[a * 3] - x[b * 3], x[a * 3 + 1] - x[b * 3 + 1], x[a * 3 + 2] - x[b * 3 + 2]], up = d(1, 0); frame(o, 0, d(9, 13), up); frame(o, 4, d(3, 6), up); }
  /** Hit: speed change around a point, fading with distance. y of the point decides whether the legs or the chest go first. */
  urish(nuqta, dv, r = .55) { for (let i = 0; i < N; i++) { const d2 = (this.x[i * 3] - nuqta[0]) ** 2 + (this.x[i * 3 + 1] - nuqta[1]) ** 2 + (this.x[i * 3 + 2] - nuqta[2]) ** 2, w = Math.exp(-d2 / (r * r)); for (let k = 0; k < 3; k++) this.v[i * 3 + k] += dv[k] * w; } }
  /** Struck by a vehicle: what is below the bonnet edge takes the car's speed, the upper body stays behind and is thrown over. */
  mashina(vel, qirra = .85) { const V = hypot(vel[0], vel[2]); for (let i = 0; i < N; i++) { const h = this.x[i * 3 + 1] - this.p0[1], w = h < qirra ? .95 : max(.42, .95 - (h - qirra) * .85); this.v[i * 3] += (vel[0] - this.v[i * 3]) * w; this.v[i * 3 + 2] += (vel[2] - this.v[i * 3 + 2]) * w; this.v[i * 3 + 1] += min(3.2, V * .13) * (h < qirra ? 1 : .8); } }
  yangila(dt) {
    const n = max(1, ceil(dt * 240 - 1e-6)), h = dt / n, { x, o, v, C, im } = this; this.t += dt; for (let q = 0; q < n; q++) {
      for (let i = 0; i < N * 3; i += 3) { const s = hypot(v[i], v[i + 1], v[i + 2]), a = 1 / (1 + h * .0028 * s); /* air: 1/2 rho Cd A v^2 / m, about 55 m/s at the end of a long fall */ v[i] *= a; v[i + 1] = v[i + 1] * a - G * h; v[i + 2] *= a; o[i] = x[i]; o[i + 1] = x[i + 1]; o[i + 2] = x[i + 2]; x[i] += v[i] * h; x[i + 1] += v[i + 1] * h; x[i + 2] += v[i + 2] * h; }
      const kt = .16 * Math.exp(-this.t * 3.2); for (let it = 0; it < 6; it++) { if (kt > .004) for (const [a, b, L] of this.tonus) { const A = a * 3, B = b * 3, dx = x[B] - x[A], dy = x[B + 1] - x[A + 1], dz = x[B + 2] - x[A + 2], d = hypot(dx, dy, dz) || 1e-6, g = ((d - L) / d / (im[a] + im[b])) * kt; x[A] += dx * g * im[a]; x[A + 1] += dy * g * im[a]; x[A + 2] += dz * g * im[a]; x[B] -= dx * g * im[b]; x[B + 1] -= dy * g * im[b]; x[B + 2] -= dz * g * im[b]; }
        for (const [a, b, lo, hi, k] of C) { const A = a * 3, B = b * 3; let dx = x[B] - x[A], dy = x[B + 1] - x[A + 1], dz = x[B + 2] - x[A + 2]; const d = hypot(dx, dy, dz) || 1e-6, e = d < lo ? d - lo : d > hi ? d - hi : 0; if (!e) continue; const w = im[a] + im[b], g = (e / d / w) * k; dx *= g; dy *= g; dz *= g; x[A] += dx * im[a]; x[A + 1] += dy * im[a]; x[A + 2] += dz * im[a]; x[B] -= dx * im[b]; x[B + 1] -= dy * im[b]; x[B + 2] -= dz * im[b]; } this.tizza(9); this.tizza(13);
        for (let i = 0; i < N; i++) { const k = i * 3, g = this.yer(x[k], x[k + 2]) + RAD[i], e = g - x[k + 1]; if (e > 0) { x[k + 1] = g; const dx = x[k] - o[k], dz = x[k + 2] - o[k + 2], l = hypot(dx, dz), m = min(l, this.mu * (e + .0004)); if (l > 1e-7) { x[k] -= (dx / l) * m; x[k + 2] -= (dz / l) * m; } const u = -v[k + 1]; if (u > this.zarb) this.zarb = u; } } }
      if (this.devor) for (const i of [0, 1, 2, 5, 8, 10, 11, 14, 15]) this.devor(x, i * 3, RAD[i]);
      const f = 1 / h; for (let i = 0; i < N * 3; i++) v[i] = (x[i] - o[i]) * f; this.ichki(h);
    }
    let e = 0; for (let i = 0; i < N; i++) e = max(e, hypot(v[i * 3], v[i * 3 + 1], v[i * 3 + 2])); this.tinch = e < .22 ? this.tinch + dt : 0; this.qoy();
  }
  /** Muscles are never fully limp: they slow the movement of limbs against the body, not the fall itself. */
  ichki(h) { const { v } = this; let m = 0, a = 0, b = 0, c = 0; for (let i = 0; i < N; i++) { const k = MASS[i]; m += k; a += v[i * 3] * k; b += v[i * 3 + 1] * k; c += v[i * 3 + 2] * k; } a /= m; b /= m; c /= m; const g = 1 - Math.exp(-h * 1.6); for (let i = 0; i < N * 3; i += 3) { v[i] += (a - v[i]) * g; v[i + 1] += (b - v[i + 1]) * g; v[i + 2] += (c - v[i + 2]) * g; } }
  /** A knee bends one way only. */
  tizza(a) { const { x, im } = this, d = (p, q) => [x[p * 3] - x[q * 3], x[p * 3 + 1] - x[q * 3 + 1], x[p * 3 + 2] - x[q * 3 + 2]], L = d(9, 13), U = d(1, 0); let fx = L[1] * U[2] - L[2] * U[1], fy = L[2] * U[0] - L[0] * U[2], fz = L[0] * U[1] - L[1] * U[0]; const H = a * 3, K = H + 3, A = H + 6; let lx = x[A] - x[H], ly = x[A + 1] - x[H + 1], lz = x[A + 2] - x[H + 2]; const ll = lx * lx + ly * ly + lz * lz || 1, t = (fx * lx + fy * ly + fz * lz) / ll; fx -= t * lx; fy -= t * ly; fz -= t * lz; const l = hypot(fx, fy, fz); if (l < 1e-3) return; fx /= l; fy /= l; fz /= l; const e = (x[K] - (x[H] + x[A]) / 2) * fx + (x[K + 1] - (x[H + 1] + x[A + 1]) / 2) * fy + (x[K + 2] - (x[H + 2] + x[A + 2]) / 2) * fz; if (e < .006) { const c = (.006 - e) * .5; x[K] += fx * c; x[K + 1] += fy * c; x[K + 2] += fz * c; for (const q of [H, A]) { x[q] -= fx * c * .5; x[q + 1] -= fy * c * .5; x[q + 2] -= fz * c * .5; } } }
  /** Writes the fallen pose into the figure. Its place is now p0 with yaw 0. */
  qoy() {
    const { j, x, x0, W0, D } = this, { par, T: Tr } = j.sk, W = j.W, P = j.P, F = new Float32Array(8); this.ramka(F); for (const k of [0, 4]) { inv(T, 0, this.F0, k); qm(D, k, F, k, T, 0); } // D[0] pelvis, D[1] chest
    const al = (o, base, a, b) => { qv(V, 0, D, base * 4, x0[b * 3] - x0[a * 3], x0[b * 3 + 1] - x0[a * 3 + 1], x0[b * 3 + 2] - x0[a * 3 + 2]); qab(T, 4, V[0], V[1], V[2], x[b * 3] - x[a * 3], x[b * 3 + 1] - x[a * 3 + 1], x[b * 3 + 2] - x[a * 3 + 2]); qm(T, 8, T, 4, D, base * 4); D.set(T.subarray(8, 12), o * 4); };
    al(2, 1, 1, 2); al(3, 1, 3, 4); al(4, 3, 4, 5); al(6, 1, 6, 7); al(7, 6, 7, 8); for (const a of [9, 13]) { al(a, 0, a, a + 1); al(a + 1, a, a + 1, a + 2); al(a + 2, a + 1, a + 2, a + 3); } nl(D, 64, D, 0, D, 4, .5); // slot 16: middle of the spine
    const own = { 0: 0, 1: 0, 2: 0, 3: 16, 4: 1, 5: 1, 6: 2, 7: 1, 11: 1, 8: 3, 9: 4, 10: 4, 12: 6, 13: 7, 14: 7, 15: 9, 16: 10, 17: 11, 18: 11, 19: 13, 20: 14, 21: 15, 22: 15 }, at = { [S.armL]: 3, [S.armR]: 6, [S.thighL]: 9, [S.thighR]: 13 }, src = this.src ??= Array.from({ length: j.n }, (_, b) => { while (b > 22) b = par[b]; return own[b]; });
    for (let b = 0; b < j.n; b++) { qm(W, b * 4, D, src[b] * 4, W0, b * 4); qn(W, b * 4); const i = b * 3; if (b === 0) { P[0] = x[0] - this.p0[0]; P[1] = x[1] - this.p0[1]; P[2] = x[2] - this.p0[2]; } else if (at[b]) { const k = at[b] * 3; P[i] = x[k] - this.p0[0]; P[i + 1] = x[k + 1] - this.p0[1]; P[i + 2] = x[k + 2] - this.p0[2]; } else { const p = par[b]; qv(V, 0, W, p * 4, Tr[i], Tr[i + 1], Tr[i + 2]); P[i] = P[p * 3] + V[0]; P[i + 1] = P[p * 3 + 1] + V[1]; P[i + 2] = P[p * 3 + 2] + V[2]; } } j.teri();
  }
  get yuzi() { const x = this.x, L = [x[27] - x[39], x[28] - x[40], x[29] - x[41]], U = [x[3] - x[0], x[4] - x[1], x[5] - x[2]]; return L[2] * U[0] - L[0] * U[2]; } // forward direction, y part: > 0 lies on the back
  /** Hands the pose back to the figure for standing up. Returns the new place { p, yaw }. */
  turish(davom = 1.1) {
    const { x, j } = this, a = [x[3] - x[0], x[5] - x[2]], s = this.yuzi > 0 ? -1 : 1, yaw = atan2(a[0] * s, a[1] * s), p = [x[0], this.yer(x[0], x[2]), x[2]], c = [0, sin(-yaw / 2), 0, cos(-yaw / 2)], n = j.n, W = new Float32Array(n * 4), q = new Float32Array(n * 4); for (let b = 0; b < n; b++) { T.set(c); qm(W, b * 4, T, 0, j.W, b * 4); }
    for (let b = 0; b < n; b++) { if (b) { inv(T, 0, W, j.sk.par[b] * 4); qm(q, b * 4, T, 0, W, b * 4); } else q.set(W.subarray(0, 4)); qn(q, b * 4); } j.holatdan(q, [0, (x[1] - p[1]) / j.sc, 0], davom); return { p, yaw };
  }
}
