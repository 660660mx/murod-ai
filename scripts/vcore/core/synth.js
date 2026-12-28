// @ts-check
// Synthetic person with known truth: hands and body, camera noise, gaps, label swaps and ghosts.
// Lets every part run and be measured with no camera and no model.
import { add, clamp, lerp, mix, mul, norm, sub } from "./math.js";
/** @typedef {import("./math.js").V3} V3 */
/** @param {number} seed */
export function rng(seed) { let a = seed >>> 0; const u = () => { a = (a + 0x6d2b79f5) | 0; let t = Math.imul(a ^ (a >>> 15), 1 | a); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; }; return { u, n: () => Math.sqrt(-2 * Math.log(u() + 1e-12)) * Math.cos(2 * Math.PI * u()) }; }
// Right palm toward the camera, fingers up. Camera axes: x right, y down, z away. Metres.
const BASE = [[0.028, -0.022], [0.022, -0.088], [0.002, -0.092], [-0.018, -0.086], [-0.036, -0.075]], SEG = [[0.04, 0.032, 0.026], [0.042, 0.026, 0.021], [0.046, 0.029, 0.022], [0.042, 0.028, 0.022], [0.033, 0.021, 0.019]], DIR = [[0.75, -0.66], [0.12, -0.99], [0, -1], [-0.1, -0.99], [-0.2, -0.98]];
/** @typedef {{pos:V3,curl?:number[],tap?:number[],pinch?:number,yaw?:number,pitch?:number,roll?:number}} HandPose curl/tap per finger 0..1 */
/** @param {HandPose} h @param {"Left"|"Right"} side @returns {V3[]} camera-space joints */
export function handJoints(h, side) {
  const p = /** @type {V3[]} */ ([[0, 0, 0]]);
  for (let f = 0; f < 5; f++) {
    let at = /** @type {V3} */ ([BASE[f][0], BASE[f][1], 0]); p.push(at); const d = norm([DIR[f][0], DIR[f][1], 0]), c = clamp(h.curl?.[f] ?? 0.08), tap = clamp(h.tap?.[f] ?? 0); let ang = tap * 0.75;
    for (let s = 0; s < 3; s++) { ang += c * (f ? [1.25, 1.55, 0.9][s] : [0.5, 0.6, 0.6][s]); at = add(at, mul([d[0] * Math.cos(ang), d[1] * Math.cos(ang), -Math.sin(ang)], SEG[f][s])); p.push(at); }
  }
  const k = clamp(h.pinch ?? 0); if (k > 0) { const m = add(mix(p[4], p[8], 0.5), [0, 0.012, -0.03]), gap = /** @type {V3} */ ([0.006, 0, 0]); for (const [tip, sg] of [[4, 1], [8, -1]]) { const to = add(m, mul(gap, sg)), dl = sub(to, p[tip]); for (const [q, w] of [[tip, 1], [tip - 1, 0.62], [tip - 2, 0.28]]) p[q] = add(p[q], mul(dl, w * k)); } }
  const [cy, sy, cp, sp, cr, sr] = [h.yaw ?? 0, h.pitch ?? 0, h.roll ?? 0].flatMap((a) => [Math.cos(a), Math.sin(a)]);
  return p.map((q) => { let [x, y, z] = q; if (side === "Left") x = -x; [x, z] = [x * cy + z * sy, -x * sy + z * cy]; [y, z] = [y * cp - z * sp, y * sp + z * cp]; [x, y] = [x * cr - y * sr, x * sr + y * cr]; return add([x, y, z], h.pos); });
}
/** @param {V3[]} cam @param {number} aspect @param {number} vfov */
export function project(cam, aspect, vfov = 0.9) { const f = 0.5 / Math.tan(vfov / 2), z0 = cam[0][2], iso = cam.map((p) => [0.5 * aspect + (f * p[0]) / p[2], 0.5 + (f * p[1]) / p[2], ((p[2] - z0) * f) / z0]), c = mul(cam.reduce((a, b) => add(a, b), /** @type {V3} */ ([0, 0, 0])), 1 / cam.length); return { iso, lm: iso.map((q) => [q[0] / aspect, q[1], q[2] / aspect]), world: cam.map((p) => /** @type {number[]} */ (sub(p, c))) }; }

/** @typedef {{noise?:number,drop?:number,burst?:number,swap?:number,ghost?:number,fps?:number,latency?:number,seed?:number,aspect?:number}} Camera */
export class SynthCamera {
  gap = /** @type {Record<string,number>} */ ({}); slow = /** @type {Record<string,number[]>} */ ({});
  /** @param {(t:number)=>{Left?:HandPose,Right?:HandPose,pose?:{lm:number[][],world:number[][]}|null}} scene t in ms @param {Camera} [o] */
  constructor(scene, o = {}) { this.scene = scene; this.o = { noise: 0.0022, drop: 0.02, burst: 0.004, swap: 0.01, ghost: 0.004, fps: 30, latency: 60, seed: 1, aspect: 4 / 3, ...o }; this.r = rng(this.o.seed); this.gap = {}; this.slow = {}; }
  /** @param {number} t @returns {import("./engine.js").Frame} */
  frame(t) {
    const s = this.scene(t), { n, u } = this.r, o = this.o; const hands = /** @type {import("./tracks.js").RawHand[]} */ ([]);
    for (const side of /** @type {const} */ (["Left", "Right"])) {
      const h = s[side]; if (!h) continue; if (u() < o.burst) this.gap[side] = t + 60 + u() * 200; if (t < (this.gap[side] ?? 0) || u() < o.drop) continue;
      const q = project(handJoints(h, side), o.aspect), w = (this.slow[side] ??= [0, 0]); w[0] = w[0] * 0.85 + n() * o.noise * 0.5; w[1] = w[1] * 0.85 + n() * o.noise * 0.5; // whole-hand wander + per-point noise, depth three times worse
      hands.push({ side: u() < o.swap ? (side === "Left" ? "Right" : "Left") : side, score: 0.85 + u() * 0.14, lm: q.lm.map((p) => [p[0] + (n() * o.noise + w[0]) / o.aspect, p[1] + n() * o.noise + w[1], p[2] + n() * o.noise * 3]), world: q.world.map((p) => [p[0] + n() * o.noise * 0.5, p[1] + n() * o.noise * 0.5, p[2] + n() * o.noise * 1.3]) });
    }
    if (u() < o.ghost) { const g = project(handJoints({ pos: [(u() - 0.5) * 0.3, (u() - 0.5) * 0.2, 0.5], pinch: u() }, "Right"), o.aspect); hands.push({ side: "Right", score: 0.6, lm: g.lm, world: g.world }); }
    return { t, w: o.aspect * 480, h: 480, hands, pose: s.pose };
  }
}
/** Standing person. a: arm raise 0..1 per side, crouch 0..1, lean -1..1, hidden: indexes the camera cannot see
 * @param {{armL?:number,armR?:number,crouch?:number,lean?:number,jump?:number,hidden?:number[]}} [o] */
export function person(o = {}) {
  const c = o.crouch ?? 0, l = (o.lean ?? 0) * 0.35, w = /** @type {V3[]} */ (Array.from({ length: 33 }, () => [0, -0.6, 0]));
  for (const [s, sg, a] of /** @type {[number,number,number][]} */ ([[0, 1, o.armL ?? 0], [1, -1, o.armR ?? 0]])) {
    const sh = /** @type {V3} */ ([sg * 0.18 + l * 0.48, -0.48, 0]), an = lerp(0.15, 3.0, a), e = add(sh, [sg * Math.sin(an) * 0.28, Math.cos(an) * 0.28, 0]), wr = add(e, [sg * Math.sin(an) * 0.25, Math.cos(an) * 0.25, -0.05]), hip = /** @type {V3} */ ([sg * 0.1, 0, 0]), kn = add(hip, [0, 0.42 * Math.cos(c * 1.2), -0.42 * Math.sin(c * 1.2)]), ank = add(kn, [0, 0.41 * Math.cos(c * 1.2), 0.41 * Math.sin(c * 1.2)]);
    w[11 + s] = sh; w[13 + s] = e; w[15 + s] = wr; w[23 + s] = hip; w[25 + s] = kn; w[27 + s] = ank; w[29 + s] = add(ank, [0, 0.04, 0.05]); w[31 + s] = add(ank, [0, 0.05, -0.15]); w[7 + s] = [sg * 0.07 + l * 0.7, -0.68, 0];
  }
  w[0] = [l * 0.7, -0.68, -0.1]; const drop = 0.83 * (1 - Math.cos(c * 1.2)) - (o.jump ?? 0) * 0.25, f = 0.5 / Math.tan(0.45), z = 2.6;
  return { world: w.map((p) => [...p]), lm: w.map((p, i) => [0.5 + (f * p[0]) / (z + p[2]) / (4 / 3), 0.5 + (f * (p[1] + drop)) / (z + p[2]), p[2] / z, o.hidden?.includes(i) ? 0.1 : 0.95]) };
}
