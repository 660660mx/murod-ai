// jonli.js: brings recorded human movement to a figure. No dependencies, no engine: input is speed and intention, output is skin matrices.
// Units: metres, seconds, radians. y is up, the figure faces +z, +x is its left.
const { sin, cos, hypot, sqrt, min, max, abs, PI, atan2, acos, exp, floor, random } = Math;
export const clamp = (x, a = 0, b = 1) => (x < a ? a : x > b ? b : x), lerp = (a, b, t) => a + (b - a) * t, damp = (a, b, k, dt) => a + (b - a) * (1 - exp(-k * dt)), smooth = (t) => (t = clamp(t), t * t * (3 - 2 * t));
/* ---- flat quaternion maths (array, offset) so nothing is allocated per frame ---- */
const qm = (o, i, a, j, b, k) => { const ax = a[j], ay = a[j + 1], az = a[j + 2], aw = a[j + 3], bx = b[k], by = b[k + 1], bz = b[k + 2], bw = b[k + 3]; o[i] = aw * bx + ax * bw + ay * bz - az * by; o[i + 1] = aw * by - ax * bz + ay * bw + az * bx; o[i + 2] = aw * bz + ax * by - ay * bx + az * bw; o[i + 3] = aw * bw - ax * bx - ay * by - az * bz; };
const qv = (o, i, q, j, x, y, z) => { const a = q[j], b = q[j + 1], c = q[j + 2], w = q[j + 3], tx = 2 * (b * z - c * y), ty = 2 * (c * x - a * z), tz = 2 * (a * y - b * x); o[i] = x + w * tx + b * tz - c * ty; o[i + 1] = y + w * ty + c * tx - a * tz; o[i + 2] = z + w * tz + a * ty - b * tx; };
const qn = (q, i) => { const l = 1 / (sqrt(q[i] ** 2 + q[i + 1] ** 2 + q[i + 2] ** 2 + q[i + 3] ** 2) || 1); q[i] *= l; q[i + 1] *= l; q[i + 2] *= l; q[i + 3] *= l; };
const nl = (o, i, a, j, b, k, t) => { const s = a[j] * b[k] + a[j + 1] * b[k + 1] + a[j + 2] * b[k + 2] + a[j + 3] * b[k + 3] < 0 ? -t : t, u = 1 - t; for (let n = 0; n < 4; n++) o[i + n] = a[j + n] * u + b[k + n] * s; qn(o, i); };
/** Shortest rotation that turns direction a into direction b (not normalised), written to o. */
const qab = (o, i, ax, ay, az, bx, by, bz) => { const l = 1 / (sqrt((ax * ax + ay * ay + az * az) * (bx * bx + by * by + bz * bz)) || 1), d = (ax * bx + ay * by + az * bz) * l; if (d < -.99999) { o[i] = 1; o[i + 1] = o[i + 2] = o[i + 3] = 0; return; } o[i] = (ay * bz - az * by) * l; o[i + 1] = (az * bx - ax * bz) * l; o[i + 2] = (ax * by - ay * bx) * l; o[i + 3] = 1 + d; qn(o, i); };
const T4 = new Float32Array(16), T3 = new Float32Array(12);

export const SUYAK = { root: 0, pelvis: 1, spine: 2, spine1: 3, spine2: 4, neck: 5, head: 6, clavL: 7, armL: 8, foreL: 9, handL: 10, clavR: 11, armR: 12, foreR: 13, handR: 14, thighL: 15, calfL: 16, footL: 17, toeL: 18, thighR: 19, calfR: 20, footR: 21, toeR: 22 }, TANA = 23;
const S = SUYAK;

/** Reads a figure written by scripts/odam.py. Images stay encoded: decode them with createImageBitmap(blob, {premultiplyAlpha:"none", colorSpaceConversion:"none"}). */
export function odamOch(ab) {
  const d = new DataView(ab), jl = d.getUint32(12, true), js = JSON.parse(new TextDecoder().decode(new Uint8Array(ab, 20, jl))), B = 28 + jl, C = { 5126: Float32Array, 5121: Uint8Array, 5123: Uint16Array, 5125: Uint32Array }, N = { SCALAR: 1, VEC2: 2, VEC3: 3, VEC4: 4, MAT4: 16 };
  const acc = (i) => { const a = js.accessors[i], v = js.bufferViews[a.bufferView], K = C[a.componentType], n = a.count * N[a.type]; return new K(ab.slice(B + v.byteOffset, B + v.byteOffset + n * K.BYTES_PER_ELEMENT)); };
  const sk = js.skins[0], n = sk.joints.length, par = new Int16Array(n).fill(-1), T = new Float32Array(n * 3), R = new Float32Array(n * 4); sk.joints.forEach((id, i) => { const o = js.nodes[id]; T.set(o.translation, i * 3); R.set(o.rotation, i * 4); for (const c of o.children ?? []) par[sk.joints.indexOf(c)] = i; });
  const p0 = js.meshes[0].primitives[0].attributes, attr = { pos: acc(p0.POSITION), nor: acc(p0.NORMAL), uv: acc(p0.TEXCOORD_0), jn: acc(p0.JOINTS_0), wt: acc(p0.WEIGHTS_0) };
  const img = js.images.map((m) => { const v = js.bufferViews[m.bufferView]; return new Blob([new Uint8Array(ab, B + v.byteOffset, v.byteLength)], { type: m.mimeType }); });
  return { skelet: { n, par, T, R, ib: acc(sk.inverseBindMatrices), nom: sk.joints.map((i) => js.nodes[i].name) }, attr, lod: js.meshes.map((m) => m.primitives.map((p) => ({ i: acc(p.indices), mat: p.material }))), rasm: { base: img[0], normal: img[1], mr: img[2], soch: img[3] }, boy: js.extras?.boy ?? 1.75 };
}

/**
 * Rounds off the angular outline of heads, shoulders and hands while loading, at no cost in file size (Phong tessellation).
 * Only edges that would really move are split. farq: smallest movement in metres. Call it for figures that come close to the camera.
 */
export function silliqla(g, { farq = .0003, mat = [0, 1], kuch = .7 } = {}) {
  const A = g.attr, n0 = A.pos.length / 3, key = new Map(), id = new Int32Array(n0), N = []; for (let i = 0; i < n0; i++) { const k = `${Math.round(A.pos[i * 3] * 2e4)},${Math.round(A.pos[i * 3 + 1] * 2e4)},${Math.round(A.pos[i * 3 + 2] * 2e4)}`; let j = key.get(k); if (j === undefined) { key.set(k, (j = N.length)); N.push([0, 0, 0]); } id[i] = j; for (let c = 0; c < 3; c++) N[j][c] += A.nor[i * 3 + c]; } for (const v of N) { const l = hypot(...v) || 1; v[0] /= l; v[1] /= l; v[2] /= l; } // one normal per place, so no cracks open
  const pos = [...A.pos], nor = [...A.nor], uv = [...A.uv], jn = [...A.jn], wt = [...A.wt], E = new Map(); let son = n0; const orta = (a, b) => {
    const k = a < b ? a * 1e6 + b : b * 1e6 + a, e = E.get(k); if (e !== undefined) return e; const na = N[id[a]], nb = N[id[b]], d = [0, 0, 0]; for (let c = 0; c < 3; c++) d[c] = A.pos[b * 3 + c] - A.pos[a * 3 + c]; const ha = (d[0] * na[0] + d[1] * na[1] + d[2] * na[2]) / 2, hb = -(d[0] * nb[0] + d[1] * nb[1] + d[2] * nb[2]) / 2, x = [0, 1, 2].map((c) => -kuch * .5 * (ha * na[c] + hb * nb[c])), L = hypot(...d); if (hypot(...x) < farq || L < .004 || na[0] * nb[0] + na[1] * nb[1] + na[2] * nb[2] < .2) { E.set(k, -1); return -1; }
    for (let c = 0; c < 3; c++) { pos.push((A.pos[a * 3 + c] + A.pos[b * 3 + c]) / 2 + x[c]); nor.push(A.nor[a * 3 + c] + A.nor[b * 3 + c]); } const l = hypot(nor[son * 3], nor[son * 3 + 1], nor[son * 3 + 2]) || 1; for (let c = 0; c < 3; c++) nor[son * 3 + c] /= l; uv.push((A.uv[a * 2] + A.uv[b * 2]) / 2, (A.uv[a * 2 + 1] + A.uv[b * 2 + 1]) / 2);
    const W = new Map(); for (const v of [a, b]) for (let c = 0; c < 4; c++) { const w = A.wt[v * 4 + c]; if (w) W.set(A.jn[v * 4 + c], (W.get(A.jn[v * 4 + c]) ?? 0) + w); } const T = [...W].sort((p, q) => q[1] - p[1]).slice(0, 4), sum = T.reduce((p, q) => p + q[1], 0) || 1, M = A.wt instanceof Uint8Array ? 255 : A.wt instanceof Uint16Array ? 65535 : 1; let qol = M; T.forEach((t, i) => { t[1] = M === 1 ? t[1] / sum : i ? Math.round(t[1] / sum * M) : 0; qol -= t[1]; }); if (M !== 1) T[0][1] = qol; for (let c = 0; c < 4; c++) { jn.push(T[c]?.[0] ?? 0); wt.push(T[c]?.[1] ?? 0); } E.set(k, son); return son++; };
  for (const p of g.lod[0]) { if (!mat.includes(p.mat)) continue; const o = [], I = p.i; for (let i = 0; i < I.length; i += 3) { let a = I[i], b = I[i + 1], c = I[i + 2], x = orta(a, b), y = orta(b, c), z = orta(c, a); const s = (x >= 0) + (y >= 0) + (z >= 0); if (s === 0) { o.push(a, b, c); continue; } if (s === 3) { o.push(a, x, z, x, b, y, z, y, c, x, y, z); continue; }
      for (let q = 0; q < 3 && !(s === 1 ? x >= 0 : z < 0); q++) [a, b, c, x, y, z] = [b, c, a, y, z, x]; if (s === 1) o.push(a, x, c, x, b, c); else o.push(x, b, y, a, x, y, a, y, c); } p.i = new Uint32Array(o); }
  g.attr = { pos: new Float32Array(pos), nor: new Float32Array(nor), uv: new Float32Array(uv), jn: new A.jn.constructor(jn), wt: new A.wt.constructor(wt) }; return g;
}

/** Recorded clips from scripts/harakat.py. */
export class Harakatlar {
  constructor(ab) {
    const d = new DataView(ab), hl = d.getUint32(4, true), H = JSON.parse(new TextDecoder().decode(new Uint8Array(ab, 8, hl))), O = 8 + hl; this.nb = H.suyak.length; this.son = H.son; this.k = {};
    for (const c of H.klip) { const nb = this.nb, N = c.N; let q, e = O + c.o + N * 6; if (!c.d) { q = new Int16Array(ab, e, N * nb * 3); e += N * nb * 6; } else { // bones that rest in this clip are stored once
      const D = [...c.d].map((x) => x === "1"), nd = D.filter(Boolean).length, a = new Int16Array(ab, e, N * nd * 3), t = new Int16Array(ab, e + N * nd * 6, (nb - nd) * 3); e += N * nd * 6 + (nb - nd) * 6; q = new Int16Array(N * nb * 3); for (let b = 0, i = 0, j = 0; b < nb; b++) { for (let f = 0; f < N; f++) for (let x = 0; x < 3; x++) q[(f * nb + b) * 3 + x] = D[b] ? a[(f * nd + i) * 3 + x] : t[j * 3 + x]; D[b] ? i++ : j++; } } this.k[c.n] = { ...c, r: new Int16Array(ab, O + c.o, N * 3), q, c: new Uint8Array(ab, e, N) }; }
  }
  /** Pose at phase f (0..1) of a clip. Only the first nb bones. Returns foot contact bits. */
  namuna(c, f, r, q, nb = this.nb) {
    f = clamp(f) * (c.N - 1); const a = min(floor(f), c.N - 2), t = f - a, S3 = this.nb * 3, Q = c.q, K = 1 / 32767; for (let i = 0; i < 3; i++) r[i] = lerp(c.r[a * 3 + i], c.r[a * 3 + 3 + i], t) / 8000;
    for (let b = 0, i = a * S3, o = 0; b < nb; b++, i += 3, o += 4) { const x = Q[i] * K, y = Q[i + 1] * K, z = Q[i + 2] * K, w = sqrt(max(0, 1 - x * x - y * y - z * z)), j = i + S3, X = Q[j] * K, Y = Q[j + 1] * K, Z = Q[j + 2] * K, W = sqrt(max(0, 1 - X * X - Y * Y - Z * Z)), s = x * X + y * Y + z * Z + w * W < 0 ? -t : t, u = 1 - t; q[o] = x * u + X * s; q[o + 1] = y * u + Y * s; q[o + 2] = z * u + Z * s; q[o + 3] = w * u + W * s; qn(q, o); }
    return c.c[a];
  }
}

// How much a gesture layer owns each body bone when the legs keep walking
const YUQORI = new Float32Array(80).fill(1); for (const [i, v] of [[0, 0], [1, 0], [2, .15], [3, .5], [15, 0], [16, 0], [17, 0], [18, 0], [19, 0], [20, 0], [21, 0], [22, 0]]) YUQORI[i] = v;
const YURISH = { m: ["m_walk_stroll_01", "m_walk_neutral_01", "m_walk_neutral_02", "m_walk_fast_01", "m_run_slow_01", "m_run_neutral_01", "m_run_fast_01"], f: ["f_walk_slow_01", "f_walk_neutral_02", "f_walk_fast_01", "f_run_slow_01", "f_run_neutral_01", "f_run_fast_01"] };

// Expressions: how far each face joint slides, metres in head space [up, forward, towards the left]. The right side mirrors the left by name
const IFODA = {
  tabassum: { RMouthCorner: [.0092, -.0041, -.0070], LMouthCorner: [.0092, -.0041, .0070], RCheek: [.0057, .0030, -.0016], LCheek: [.0057, .0030, .0016], REyeBlinkBottom: [.0019, 0, 0], LEyeBlinkBottom: [.0019, 0, 0], RCaninus: [.0027, .0005, -.0016], LCaninus: [.0027, .0005, .0016], RMouthBottom: [.0016, -.0016, -.0030], LMouthBottom: [.0016, -.0016, .0030], MUpperLip: [.0008, -.0014, 0], RUpperlip: [.0014, -.0011, -.0011], LUpperlip: [.0014, -.0011, .0011], ROuterEyebrow: [-.0008, 0, 0], LOuterEyebrow: [-.0008, 0, 0] },
  hayrat: { RInnerEyebrow: [.0052, 0, 0], LInnerEyebrow: [.0052, 0, 0], MMiddleEyebrow: [.0046, 0, 0], ROuterEyebrow: [.0046, 0, 0], LOuterEyebrow: [.0046, 0, 0], REyeBlinkTop: [.0017, 0, 0], LEyeBlinkTop: [.0017, 0, 0], RMouthCorner: [-.0006, .0006, .0014], LMouthCorner: [-.0006, .0006, -.0014] },
  jahl: { RInnerEyebrow: [-.0046, .0010, .0018], LInnerEyebrow: [-.0046, .0010, -.0018], MMiddleEyebrow: [-.0040, .0010, 0], ROuterEyebrow: [.0008, 0, 0], LOuterEyebrow: [.0008, 0, 0], REyeBlinkTop: [-.0016, 0, 0], LEyeBlinkTop: [-.0016, 0, 0], RMouthCorner: [-.0022, 0, .0008], LMouthCorner: [-.0022, 0, -.0008], RMasseter: [0, .0008, -.0014], LMasseter: [0, .0008, .0014] },
  gam: { RInnerEyebrow: [.0036, 0, .0006], LInnerEyebrow: [.0036, 0, -.0006], MMiddleEyebrow: [.0020, 0, 0], ROuterEyebrow: [-.0014, 0, 0], LOuterEyebrow: [-.0014, 0, 0], REyeBlinkTop: [-.0014, 0, 0], LEyeBlinkTop: [-.0014, 0, 0], RMouthCorner: [-.0034, 0, .0004], LMouthCorner: [-.0034, 0, -.0004], MBottomLip: [.0008, .0008, 0] } };

/** One living figure. update() then read .m (skin matrices, n*16), .W (bone rotations) and .P (bone positions), all relative to the feet point. */
export class Jonli {
  constructor(skelet, har, { jins = "m", seed = random() * 1e4, yurish } = {}) {
    const n = skelet.n; this.sk = skelet; this.h = har; this.j = jins; this.n = n; this.m = new Float32Array(n * 16); this.W = new Float32Array(n * 4); this.P = new Float32Array(n * 3); this.q = new Float32Array(n * 4); this.q.set(skelet.R); this.r = new Float32Array(3); this.a = [0, 1, 2].map(() => ({ q: new Float32Array(har.nb * 4), r: new Float32Array(3) }));
    this.kl = (yurish ?? YURISH[jins]).map((x) => har.k[x]).filter(Boolean).sort((a, b) => a.v - b.v); this.sc = skelet.T[1] / har.son; this.ph = (seed * .37) % 1; this.v = 0; this.t = (seed * 1.3) % 60; this.qat = []; this.lean = this.roll = 0; this.look = [0, 0]; this.koz = [0, 0]; this.kozT = 0; this.qis = 0; this.qisT = 1 + (seed % 3); this.jag = 0; this.oyoq = [0, 1].map(() => ({ w: 0, on: false, x: 0, y: 0, z: 0 })); this.past = 0; this.dam = null; this.tanla(); this.bit = 3; this.ifo = { tabassum: 0, hayrat: 0, jahl: 0, gam: 0 }; this.qiya = ((seed * 7.7) % 1 - .5) * .36; this.qosh = this.qoshT = 0; this.yuzD = new Float32Array((n - 53) * 3);
    // facts of this body, measured from its own bind pose
    const T = skelet.T; this.len = { thigh: hypot(T[48], T[49], T[50]), calf: hypot(T[51], T[52], T[53]), arm: hypot(T[27], T[28], T[29]), fore: hypot(T[30], T[31], T[32]) };
  }
  tanla() { const p = this.j + "_idle_", L = ["neutral_01", "neutral_03", "breathe_01", "look_around_01", "look_around_02", "waiting_01", "waiting_02", "neutral_04", "neutral_05", "neutral_06", "neutral_07"].map((x) => this.h.k[p + x]).filter(Boolean); this.bosh = L[floor(random() * L.length)]; this.boshT = random() * .7 * this.bosh.T; }
  /** Continue from a given pose (after a fall): q local rotations, r hips place. It melts into whatever plays next. */
  holatdan(q, r, davom = 1) { this.eskiH = { q: q.slice(), r: [...r], t: 0, T: davom }; this.oyoq.forEach((o) => { o.on = false; o.w = 0; }); }
  /** Play a clip over the walk. soha: "yuqori" keeps the legs walking, "butun" takes the whole body. */
  oyna(nom, { soha = "yuqori", halqa = true, kirish = .35, tezlik = 1, boshi = 0 } = {}) { const c = this.h.k[nom] ?? this.h.k[this.j + "_" + nom]; if (!c) return null; const old = this.qat.find((x) => x.c === c && !x.out); if (old) return old; const x = { c, t: boshi * c.T, w: 0, soha, halqa, kirish, tezlik, out: false }; this.qat.push(x); return x; }
  toxtat(x, chiqish = .35) { for (const l of x ? [x] : this.qat) { l.out = true; l.kirish = chiqish; } }
  /**
   * v m/s forward, acc m/s², turn rad/s, qara [yaw, pitch] towards what it watches or null, gapir 0..1 mouth.
   * p, yaw, yer(x,z): world place, for planted feet and slopes. qol/oyoqM: hand and foot targets in figure space (steering wheel, pedals).
   */
  update(dt, { v = 0, acc = 0, turn = 0, air = false, qara = null, gapir = 0, p = null, yaw = 0, yer = null, qol = null, oyoqM = null, aniq = 0, shamol = null, his = null, ifoda = null, oqish = false, lab = null, bosh = null, chet = null } = {}) {
    const H = this.h, nb = aniq ? TANA : H.nb, [A, B, C] = this.a, q = this.q; this.t += dt; this.v = damp(this.v, v, 14, dt); const s = abs(this.v);
    // 1. standing: one of several real recordings, changed now and then
    this.boshT += dt; if (this.boshT > this.bosh.T) { this.eski = { c: this.bosh, w: 1 }; this.tanla(); this.boshT = 0; } this.bit = H.namuna(this.bosh, this.boshT / this.bosh.T, A.r, A.q, nb); if (this.eski) { H.namuna(this.eski.c, 1, C.r, C.q, nb); this.aral(A, C, smooth(this.eski.w), nb); if ((this.eski.w -= dt * 1.6) <= 0) this.eski = null; }
    // 2. walking and running: two neighbouring recordings mixed on the same step
    const K = this.kl, w0 = clamp(s / (K[0].v * .8)); let step = 0; if (w0 > .001) {
      let i = 0; while (i < K.length - 2 && s > K[i + 1].v) i++; const a = K[i], b = K[i + 1], t = clamp((s - a.v) / (b.v - a.v)), stride = lerp(a.v * a.T, b.v * b.T, t) * this.sc, old = this.ph; this.ph = (old + (s * dt) / (stride * max(w0, .45))) % 1; const f = (c) => (this.ph + c.ph) % 1;
      const ba = H.namuna(a, f(a), B.r, B.q, nb), bb = H.namuna(b, f(b), C.r, C.q, nb); this.aral(B, C, t, nb); const bit = t < .5 ? ba : bb; if (w0 > .5) this.bit = bit; this.aral(A, B, smooth(w0), nb); if (floor(old * 2) !== floor(this.ph * 2)) step = this.ph < .5 ? 1 : 2;
    }
    q.set(A.q.subarray(0, nb * 4)); this.r.set(A.r);
    // 3. gestures and full body clips
    for (const l of this.qat) { l.t += dt * l.tezlik; if (l.t >= l.c.T) { if (l.halqa) l.t %= l.c.T; else { l.t = l.c.T; if (!l.out) { l.out = true; l.kirish = .4; l.tugadi = true; } } } l.w = clamp(l.w + (l.out ? -dt : dt) / l.kirish); if (!l.w) continue; const bit = H.namuna(l.c, l.t / l.c.T, C.r, C.q, nb), w = smooth(l.w); if (l.soha === "butun") { for (let i = 0; i < 3; i++) this.r[i] = lerp(this.r[i], C.r[i], w); if (w > .5) this.bit = bit; } for (let b = 0; b < nb; b++) { const k = l.soha === "butun" ? w : w * YUQORI[b]; if (k) nl(q, b * 4, q, b * 4, C.q, b * 4, k); } }
    this.qat = this.qat.filter((l) => l.w > 0 || !l.out);
    const E = this.eskiH; if (E) { E.t += dt; const w = smooth(E.t / E.T); if (w >= 1) this.eskiH = null; else { for (let i = 0; i < 3; i++) this.r[i] = lerp(E.r[i], this.r[i], w); for (let b = 0; b < nb; b++) nl(q, b * 4, E.q, b * 4, q, b * 4, w); this.bit = 0; } }
    // 4. balance: the body leans into turns by the angle physics asks for, and against its own acceleration
    this.roll = damp(this.roll, clamp(-atan2(s * turn, 9.81) * .8, -.3, .3), 7, dt); this.lean = damp(this.lean, clamp(acc / 9.81 * .6, -.16, .2), 6, dt); this.havo = damp(this.havo ?? 0, air ? 1 : 0, 10, dt);
    // wind pushes with 1/2 rho Cd A v|v|: a standing person leans against it. Cold makes the shoulders tremble, bright sun and dust close the eyes
    const wv = shamol ? hypot(shamol[0], shamol[2]) : 0, wa = wv ? atan2(.429 * wv * wv, 736) / wv : 0; this.wl = damp(this.wl ?? 0, shamol ? -shamol[2] * wa : 0, 3, dt); this.wr = damp(this.wr ?? 0, shamol ? shamol[0] * wa : 0, 3, dt); this.tit = his ? his.titrash : 0; this.qisiq = damp(this.qisiq ?? 0, his ? his.qisiq * (1 - .5 * clamp(abs(this.look[1]))) : 0, 2, dt);
    // breath: 14 a minute at rest, about 45 when running hard. nafasChiq is true in the frame when breathing out starts
    this.zoriq = damp(this.zoriq ?? 0, clamp((s - 1.2) / 4), .25, dt); const nf = this.nafas ?? (this.seed0 ??= random()); this.nafas = (nf + dt * lerp(14, 45, this.zoriq) / 60) % 1; this.nafasChiq = nf < .45 && this.nafas >= .45;
    // 5. where it looks: eyes first, then head, then chest
    const L = this.look, want = qara ? [clamp(qara[0], -1.25, 1.25), clamp(qara[1], -.6, .5)] : [0, 0]; L[0] = damp(L[0], want[0], 5, dt); L[1] = damp(L[1], want[1], 5, dt); if ((this.kozT -= dt) < 0) { this.kozT = .3 + random() * random() * 3; this.koz = [(random() - .5) * .22, (random() - .5) * .1]; }
    // blinks a minute, measured: women at rest 19, men 11, talking 26, walking 31, reading 4.5 (Bentivoglio 1997, Sforza 2008, Chidi-Egboka 2023). Some come in pairs
    if ((this.qisT -= dt) < 0) { const daq = oqish ? 4.5 : s > .4 ? 31 : gapir > .1 ? 26 : this.j === "f" ? 19 : 11; this.qisT = random() < .1 ? .3 : .45 + (60 / daq - .45) * -Math.log(1 - random() * .96) * 1.12; this.qis = 1; }
    // the face: expressions come in half a second and leave slowly, one side a little stronger; brows lift on stressed words
    if (gapir > .1 && (this.qoshT -= dt) < 0) { this.qoshT = .8 + random() * 3; this.qosh = random() < .6 ? .35 + random() * .4 : 0; } if (gapir <= .1 || lab) this.qosh = 0; this.lab = lab; this.boshQ ??= [0, 0]; for (const i of [0, 1]) this.boshQ[i] = damp(this.boshQ[i], bosh ? bosh[i] : 0, 16, dt); if (chet && (chet[0] || chet[1]) && this.kozT > .4) { this.koz = [chet[0], chet[1]]; this.kozT = .4; } for (const k in this.ifo) { const w = (ifoda?.[k] ?? 0) + (k === "hayrat" ? this.qosh * gapir : 0); this.ifo[k] = damp(this.ifo[k], w, w > this.ifo[k] ? 6 : 2.2, dt); } this.qis = max(0, this.qis - dt / .2); this.qisK = max(smooth(this.qis > .5 ? (1 - this.qis) * 2.2 : this.qis * 2.2), (this.qisiq ?? 0) * .42); this.jag = lab ? lab.jag * 2.1 : damp(this.jag, gapir * max(0, .35 + .4 * sin(this.t * 17.3) + .35 * sin(this.t * 11.1 + 1) + .2 * sin(this.t * 5.3)), 24, dt);
    if (!aniq) this.yuzHisob(); this.fk(nb, aniq); if (qol) for (const i of [0, 1]) if (qol[i]) this.ik(i ? S.armR : S.armL, qol[i], [i ? -.35 : .35, -.8, -.45]); if (oyoqM) for (const i of [0, 1]) if (oyoqM[i]) this.ik(i ? S.thighR : S.thighL, oyoqM[i], null);
    if (p && !oyoqM && !air) this.oyoqlar(dt, p, yaw, yer, s); this.teri(aniq ? TANA : this.n); return step;
  }
  aral(A, B, t, nb) { if (t <= 0) return; for (let i = 0; i < 3; i++) A.r[i] = lerp(A.r[i], B.r[i], t); for (let b = 0; b < nb; b++) nl(A.q, b * 4, A.q, b * 4, B.q, b * 4, t); }
  /** Forward kinematics with the look, lean, blink and jaw added in body space. */
  fk(nb, aniq) {
    const { par, T, R } = this.sk, { W, P, q } = this, n = this.n, k = this.sc; const Lk = this.look, Bq = this.boshQ ?? [0, 0], L = [Lk[0] + Bq[0], Lk[1] + Bq[1]]; for (let b = 0; b < n; b++) {
      const o = b * 4, i = b * 3; if (b >= nb) { q[o] = R[o]; q[o + 1] = R[o + 1]; q[o + 2] = R[o + 2]; q[o + 3] = R[o + 3]; }
      if (b === 0) { P[0] = this.r[0] * k; P[1] = this.r[1] * k; P[2] = this.r[2] * k; const le = (this.lean + (this.wl ?? 0)) / 2, ro = (this.roll + (this.wr ?? 0)) / 2; T4[0] = sin(le); T4[1] = 0; T4[2] = 0; T4[3] = cos(le); T4[4] = 0; T4[5] = 0; T4[6] = sin(ro); T4[7] = cos(ro); qm(T4, 8, T4, 0, T4, 4); qm(W, 0, T4, 8, q, 0); qv(T3, 0, T4, 8, P[0], P[1], P[2]); P[0] = T3[0]; P[1] = T3[1]; P[2] = T3[2]; continue; }
      const p = par[b], po = p * 4; if (b >= 53 && !aniq) this.yuz(b, o); qm(W, o, W, po, q, o); qv(T3, 0, W, po, T[i], T[i + 1], T[i + 2]); P[i] = P[p * 3] + T3[0]; P[i + 1] = P[p * 3 + 1] + T3[1]; P[i + 2] = P[p * 3 + 2] + T3[2];
      if (b >= 53 && !aniq && this.qisK > .01) { const nm = b - 53, d = nm === 20 || nm === 21 ? -.0112 : nm === 12 || nm === 13 ? .0028 : 0; if (d) { qv(T3, 0, W, po, d * this.qisK, abs(d) * .12 * this.qisK, 0); P[i] += T3[0]; P[i + 1] += T3[1]; P[i + 2] += T3[2]; } } // lids slide over the eye, their joints sit on the lid edge
      if (b >= 53 && !aniq) { const D = this.yuzD, k3 = (b - 53) * 3; if (D[k3] || D[k3 + 1] || D[k3 + 2]) { qv(T3, 0, W, S.head * 4, D[k3], D[k3 + 1], D[k3 + 2]); P[i] += T3[0]; P[i + 1] += T3[1]; P[i + 2] += T3[2]; } }
      const u = b === S.spine2 ? .16 : b === S.neck ? .34 : b === S.head ? .42 : 0; if (u && (abs(L[0]) > .002 || abs(L[1]) > .002)) { const y = L[0] * u / 2, x = L[1] * u / 2, cy = cos(y), sy = sin(y), cx = cos(x), sx = sin(x); T4[0] = cy * sx; T4[1] = sy * cx; T4[2] = -sy * sx; T4[3] = cy * cx; qm(T4, 4, T4, 0, W, o); W.set(T4.subarray(4, 8), o); }
      if ((b === S.spine1 || b === S.clavL || b === S.clavR) && (this.zoriq > .05 || this.tit > .02)) { const n = this.nafas < .45 ? smooth(this.nafas / .45) : 1 - smooth((this.nafas - .45) / .55), a = (b === S.spine1 ? -.05 : 0) * this.zoriq * n / 2 + this.tit * .012 * sin(this.t * 57 + b) * (.6 + .4 * sin(this.t * 7.3)); T4[0] = sin(a); T4[1] = 0; T4[2] = 0; T4[3] = cos(a); qm(T4, 4, T4, 0, W, o); W.set(T4.subarray(4, 8), o); }
      if (b === S.armL || b === S.armR) if (this.havo > .01) { const a = (b === S.armL ? 1 : -1) * .55 * this.havo / 2; T4[0] = 0; T4[1] = 0; T4[2] = sin(a); T4[3] = cos(a); qm(T4, 4, T4, 0, W, o); W.set(T4.subarray(4, 8), o); }
    }
  }
  yuzHisob() { const D = this.yuzD.fill(0), ix = this.yuzIx ??= Object.fromEntries(this.sk.nom.slice(53).map((x, i) => [x, i])); for (const k in this.ifo) { const w = this.ifo[k]; if (w > .01) for (const nm in IFODA[k]) { const i = ix[nm]; if (i === undefined) continue; const d = IFODA[k][nm], a = w * (1 + (nm[0] === "L" ? this.qiya : nm[0] === "R" ? -this.qiya : 0)); D[i * 3] += d[0] * a; D[i * 3 + 1] += d[1] * a; D[i * 3 + 2] += d[2] * a; } }
    const l = this.lab; if (l) { const w = l.keng, r = max(0, -w), q = max(0, w), c = l.yopiq, f = l.tish, p = (nm, x, y, z) => { const i = ix[nm]; if (i !== undefined) { D[i * 3] += x; D[i * 3 + 1] += y; D[i * 3 + 2] += z; } }, up = .0016 * l.jag * (1 - c); // spread, round, pressed, lip on teeth
      for (const [s, g] of [["R", -1], ["L", 1]]) { p(s + "MouthCorner", .0006 * q, -.0016 * q + .0034 * r, g * (.0042 * q - .0078 * r)); p(s + "Upperlip", up + .0008 * q - .0011 * c, .0030 * r - .0006 * q, -g * .0022 * r); p(s + "MouthBottom", -.0004 * q + .0030 * c + .0028 * f, .0030 * r - .0020 * f, g * (.0016 * q - .0040 * r)); p(s + "Cheek", .0006 * q, 0, 0); p(s + "Masseter", 0, 0, -g * .0012 * l.jag); } p("MUpperLip", up + .0008 * q - .0013 * c, .0040 * r - .0004 * c, 0); p("MBottomLip", .0036 * c + .0034 * f - .0004 * q, .0038 * r - .0026 * f + .0004 * c, 0); p("MTongue", .002 * l.jag, 0, 0); }
    /* skin folds for the shader: forehead lines, frown between the brows, smile lines */ const I = this.ifo; this.ajin = [clamp(I.hayrat * 1.1 + I.gam * .35), clamp(I.jahl + I.gam * .3), clamp(I.tabassum * .95 + (this.qisiq ?? 0) * .4)]; }
  yuz(b, o) { // face bones: blink, eyes, jaw. Bone z is the hinge of lids and jaw
    const q = this.q, z = (a) => { T4[0] = 0; T4[1] = 0; T4[2] = sin(a / 2); T4[3] = cos(a / 2); qm(T4, 4, q, o, T4, 0); q.set(T4.subarray(4, 8), o); }, nm = b - 53;
    if (nm === 2) z(this.jK * this.jag); else if (nm < 2) { const y = clamp(this.koz[0] + this.look[0] * .25, -.4, .4) / 2; T4[0] = sin(y); T4[1] = 0; T4[2] = 0; T4[3] = cos(y); qm(T4, 4, q, o, T4, 0); q.set(T4.subarray(4, 8), o); z(-this.koz[1]); }
  }
  /** Two bone reach: a = first bone (upper arm or thigh). The next two bones in the list are its middle and end. */
  ik(a, t, pole) {
    const { P, W } = this, b = a + 1, c = a + 2, A = a * 3, B = b * 3, C = c * 3, l1 = a < 15 ? this.len.arm : this.len.thigh, l2 = a < 15 ? this.len.fore : this.len.calf; let x = t[0] - P[A], y = t[1] - P[A + 1], z = t[2] - P[A + 2]; const D = hypot(x, y, z) || 1e-6, d = clamp(D, abs(l1 - l2) + .01, (l1 + l2) * .9985); x /= D; y /= D; z /= D;
    let px = P[B] - P[A], py = P[B + 1] - P[A + 1], pz = P[B + 2] - P[A + 2]; if (pole) { px = pole[0]; py = pole[1]; pz = pole[2]; } let k = px * x + py * y + pz * z; px -= k * x; py -= k * y; pz -= k * z; k = hypot(px, py, pz); if (k < 1e-4) { px = 0; py = 0; pz = 1; k = z; px -= k * x; py -= k * y; pz -= k * z; k = hypot(px, py, pz) || 1; } px /= k; py /= k; pz /= k;
    const ca = clamp((l1 * l1 + d * d - l2 * l2) / (2 * l1 * d), -1, 1), sa = sqrt(1 - ca * ca), kx = P[A] + (x * ca + px * sa) * l1, ky = P[A + 1] + (y * ca + py * sa) * l1, kz = P[A + 2] + (z * ca + pz * sa) * l1, ex = P[A] + x * d, ey = P[A + 1] + y * d, ez = P[A + 2] + z * d;
    qab(T4, 0, P[B] - P[A], P[B + 1] - P[A + 1], P[B + 2] - P[A + 2], kx - P[A], ky - P[A + 1], kz - P[A + 2]); qab(T4, 4, P[C] - P[B], P[C + 1] - P[B + 1], P[C + 2] - P[B + 2], ex - kx, ey - ky, ez - kz); qm(T4, 8, T4, 0, W, a * 4); W.set(T4.subarray(8, 12), a * 4); qm(T4, 8, T4, 4, W, b * 4); W.set(T4.subarray(8, 12), b * 4); P[B] = kx; P[B + 1] = ky; P[B + 2] = kz; const mx = ex - P[C], my = ey - P[C + 1], mz = ez - P[C + 2]; if (a < 15) { qm(T4, 8, T4, 4, W, c * 4); W.set(T4.subarray(8, 12), c * 4); } P[C] = ex; P[C + 1] = ey; P[C + 2] = ez; this.bola(c, a < 15);
  }
  /** Recompute everything below bone c after it moved. */
  bola(c) { const { par, T } = this.sk, { W, P, q } = this, ok = this.ost?.[c] ?? ((this.ost ??= {})[c] = [...Array(this.n).keys()].filter((b) => { for (let p = par[b]; p >= 0; p = par[p]) if (p === c) return true; return false; })); for (const b of ok) { const o = b * 4, p = par[b], i = b * 3; qm(W, o, W, p * 4, q, o); qv(T3, 0, W, p * 4, T[i], T[i + 1], T[i + 2]); P[i] = P[p * 3] + T3[0]; P[i + 1] = P[p * 3 + 1] + T3[1]; P[i + 2] = P[p * 3 + 2] + T3[2]; } }
  /** A foot that carries weight stays exactly where it stood. On slopes the hips sink until the lower foot reaches the ground. */
  oyoqlar(dt, p, yaw, yer, s) {
    const c = cos(yaw), n = sin(yaw), P = this.P, F = [S.footL, S.footR]; let past = 0; const tg = F.map((f, k) => {
      const i = f * 3, j = i + 3, o = this.oyoq[k], wx = p[0] + P[j] * c + P[j + 2] * n, wz = p[2] - P[j] * n + P[j + 2] * c, /* the ball of the foot is the pivot, the heel may lift */ dn = !!(this.bit & (1 << k)); if (dn && !o.on) { o.on = true; o.x = wx; o.z = wz; } if (!dn) o.on = false; const e = hypot(o.x - wx, o.z - wz); if (o.on && e > .22) { o.x = wx; o.z = wz; } o.w = damp(o.w, o.on ? 1 : 0, o.on ? 40 : 14, dt); if (o.on) { o.dx = o.x - wx; o.dz = o.z - wz; } const X = (o.dx ?? 0) * o.w, Z = (o.dz ?? 0) * o.w, h = yer ? clamp(yer(wx, wz) - p[1], -.35, .35) : 0; o.h = damp(o.h ?? 0, h, 16, dt); past = min(past, o.h); return [P[i] + X * c - Z * n, P[i + 1] + o.h, P[i + 2] + X * n + Z * c];
    }); this.past = damp(this.past, past, 12, dt); if (abs(this.past) > .001) for (let b = 0; b < this.n; b++) P[b * 3 + 1] += this.past; F.forEach((f, k) => { if (hypot(tg[k][0] - P[f * 3], tg[k][1] - P[f * 3 + 1], tg[k][2] - P[f * 3 + 2]) > .0005) this.ik(f - 2, tg[k], null); });
  }
  /** Mouth place and direction in figure space, for breath, speech bubbles and sound: [x, y, z, dx, dy, dz] */
  ogiz(o = new Float32Array(6)) { qv(o, 0, this.W, S.head * 4, .035, .135, 0); for (let k = 0; k < 3; k++) o[k] += this.P[S.head * 3 + k]; qv(T3, 0, this.W, S.head * 4, -.35, .94, 0); o[3] = T3[0]; o[4] = T3[1]; o[5] = T3[2]; return o; }
  /** Skin matrices from bone rotations and places. */
  teri(nb = this.n) {
    const { m, W, P } = this, { ib, par } = this.sk; for (let b = 0; b < this.n; b++) {
      const o = b * 16; if (b >= nb && nb < this.n) { m.copyWithin(o, par[b] * 16, par[b] * 16 + 16); continue; }
      const i = b * 4, x = W[i], y = W[i + 1], z = W[i + 2], w = W[i + 3], a = 1 - 2 * (y * y + z * z), d = 2 * (x * y + w * z), g = 2 * (x * z - w * y), e = 2 * (x * y - w * z), f = 1 - 2 * (x * x + z * z), h = 2 * (y * z + w * x), j = 2 * (x * z + w * y), k = 2 * (y * z - w * x), l = 1 - 2 * (x * x + y * y);
      for (let c = 0; c < 4; c++) { const A = ib[o + c * 4], B = ib[o + c * 4 + 1], C = ib[o + c * 4 + 2]; m[o + c * 4] = a * A + e * B + j * C; m[o + c * 4 + 1] = d * A + f * B + k * C; m[o + c * 4 + 2] = g * A + h * B + l * C; m[o + c * 4 + 3] = 0; } m[o + 12] += P[b * 3]; m[o + 13] += P[b * 3 + 1]; m[o + 14] += P[b * 3 + 2]; m[o + 15] = 1;
    }
  }
}
Jonli.prototype.jK = .1; // how far the jaw opens, radians
export { qm, qv, qn, nl, qab };
