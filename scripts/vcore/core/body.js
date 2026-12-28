// @ts-check
import { add, cross, dot, len, mix, mul, norm, sub } from "./math.js";
import { PointSetFilter } from "./filters.js";
/** @typedef {import("./math.js").V3} V3 */
// MediaPipe pose indexes.
export const P = { nose: 0, lEar: 7, rEar: 8, lShoulder: 11, rShoulder: 12, lElbow: 13, rElbow: 14, lWrist: 15, rWrist: 16, lHip: 23, rHip: 24, lKnee: 25, rKnee: 26, lAnkle: 27, rAnkle: 28, lHeel: 29, rHeel: 30, lToe: 31, rToe: 32 };

/** Two-bone IK: exact elbow or knee for a hand or foot target. @param {V3} root @param {V3} target @param {number} a @param {number} b @param {V3} pole direction the joint should bend toward */
export function twoBoneIK(root, target, a, b, pole) {
  const to = sub(target, root), raw = len(to), reach = a + b, d = Math.max(Math.abs(a - b) + 1e-4, Math.min(reach * 0.999, raw)), dir = norm(to, [0, -1, 0]);
  let side = sub(pole, mul(dir, dot(pole, dir))); if (len(side) < 1e-5) side = cross(dir, Math.abs(dir[1]) < 0.9 ? [0, 1, 0] : [1, 0, 0]); side = norm(side);
  const c = (a * a + d * d - b * b) / (2 * a * d), s = Math.sqrt(Math.max(0, 1 - c * c));
  return { joint: add(root, add(mul(dir, a * c), mul(side, a * s))), end: add(root, mul(dir, d)), reached: raw <= reach };
}

// Avatar proportions in metres. Any character works: directions come from the user, lengths from the avatar.
export const PROPORTIONS = { hipW: 0.1, spine: 0.48, shoulderW: 0.18, neck: 0.1, head: 0.14, upperArm: 0.28, foreArm: 0.25, thigh: 0.42, shin: 0.41, foot: 0.2 };
const CHAIN = /** @type {const} */ ([["lElbow", "lShoulder", "upperArm", "lShoulder", "lElbow"], ["lWrist", "lElbow", "foreArm", "lElbow", "lWrist"], ["rElbow", "rShoulder", "upperArm", "rShoulder", "rElbow"], ["rWrist", "rElbow", "foreArm", "rElbow", "rWrist"], ["lKnee", "lHip", "thigh", "lHip", "lKnee"], ["lAnkle", "lKnee", "shin", "lKnee", "lAnkle"], ["rKnee", "rHip", "thigh", "rHip", "rKnee"], ["rAnkle", "rKnee", "shin", "rKnee", "rAnkle"], ["lToe", "lAnkle", "foot", "lAnkle", "lToe"], ["rToe", "rAnkle", "foot", "rAnkle", "rToe"]]);
/** @type {Record<string,V3>} */
const REST = { lElbow: [0.15, -1, 0.05], lWrist: [0.05, -1, 0.15], rElbow: [-0.15, -1, 0.05], rWrist: [-0.05, -1, 0.15], lKnee: [0, -1, 0.02], lAnkle: [0, -1, -0.02], rKnee: [0, -1, 0.02], rAnkle: [0, -1, -0.02], lToe: [0, -0.2, 1], rToe: [0, -0.2, 1] };

export class Body {
  seen = -1e9; hipY = 0; hipV = 0; state = /** @type {"lost"|"tracked"} */ ("lost");
  w = /** @type {V3[]} */ ([]); vis = /** @type {number[]} */ ([]); dirs = /** @type {Record<string,V3>} */ ({});
  base = /** @type {{hipY:number,shoulder:number}|null} */ (null); last = /** @type {{hipY:number,shoulder:number}|null} */ (null);
  move = { leanX: 0, leanZ: 0, crouch: 0, raiseL: 0, raiseR: 0, turn: 0, jump: false, confidence: 0 };
  /** @param {import("./engine.js").Config} cfg */
  constructor(cfg) { this.cfg = cfg; this.filter = new PointSetFilter({ ...cfg.filter, minCutoff: 1.5, beta: 3, zScale: 0.4 }); this.reset(); }
  reset() { this.filter.reset(); this.seen = -1e9; this.state = "lost"; this.w = []; this.vis = []; this.dirs = {}; this.base = null; this.last = null; this.move = { leanX: 0, leanZ: 0, crouch: 0, raiseL: 0, raiseR: 0, turn: 0, jump: false, confidence: 0 }; this.hipY = 0; this.hipV = 0; }
  /** @param {{lm:number[][],world:number[][]}|null|undefined} p lm rows: x,y,z,visibility @param {number} t ms @param {number} aspect */
  update(p, t, aspect) {
    if (!p || p.lm?.length !== 33 || p.world?.length !== 33) { if (t - this.seen > this.cfg.coastMs * 2) this.state = "lost"; return; }
    if (this.state === "lost") this.filter.reset();
    // Model axes: y down, z away. World axes here: y up, z toward the viewer.
    const f = this.filter.next(p.world, t / 1000), dt = (t - this.seen) / 1000; this.w = f.map((q) => [q[0], -q[1], -q[2]]); this.vis = p.lm.map((q) => q[3] ?? 1); this.state = "tracked"; this.seen = t;
    const ok = (/** @type {number[]} */ ...i) => Math.min(...i.map((k) => this.vis[k])), hip = mix(this.w[P.lHip], this.w[P.rHip], 0.5), sh = mix(this.w[P.lShoulder], this.w[P.rShoulder], 0.5), up = norm(sub(sh, hip), [0, 1, 0]), m = this.move;
    const torso = ok(P.lShoulder, P.rShoulder, P.lHip, P.rHip); m.confidence = torso;
    // Hip height in the image, in shoulder widths, so distance to the camera does not matter.
    const imgHip = (p.lm[P.lHip][1] + p.lm[P.rHip][1]) / 2, sw = Math.hypot((p.lm[P.lShoulder][0] - p.lm[P.rShoulder][0]) * aspect, p.lm[P.lShoulder][1] - p.lm[P.rShoulder][1]);
    if (torso > 0.5) {
      m.leanX = up[0]; m.leanZ = up[2]; const s = sub(this.w[P.lShoulder], this.w[P.rShoulder]); m.turn = Math.atan2(-s[2], s[0]);
      const y = -imgHip; if (dt > 0 && dt < 0.2) this.hipV += 0.5 * ((y - this.hipY) / dt - this.hipV); this.hipY = y;
      if (this.base) { const h = (y - this.base.hipY) / this.base.shoulder; m.crouch = Math.max(0, Math.min(1, -h / 0.9)); m.jump = h > 0.22 && Math.abs(this.hipV) > 0.05; }
    }
    m.raiseL = ok(P.lShoulder, P.lWrist) > 0.5 ? norm(sub(this.w[P.lWrist], this.w[P.lShoulder]))[1] : 0; m.raiseR = ok(P.rShoulder, P.rWrist) > 0.5 ? norm(sub(this.w[P.rWrist], this.w[P.rShoulder]))[1] : 0;
    this.last = { hipY: -imgHip, shoulder: Math.max(0.02, sw) };
  }
  /** Call while the user stands naturally. */
  calibrate() { if (this.state !== "tracked" || this.move.confidence < 0.5 || !this.last) return false; this.base = { ...this.last }; return true; }
  /** Avatar joints. Joints the camera cannot see ease to a rest pose and are listed in `estimated`, never reported as tracked.
   * @param {typeof PROPORTIONS} [B] @param {number} [dt] @param {{Left?:V3,Right?:V3}} [hands] wrist targets in avatar space */
  avatar(B = PROPORTIONS, dt = 1 / 60, hands = {}) {
    const j = /** @type {Record<string,V3>} */ ({}), estimated = /** @type {string[]} */ ([]); const live = this.state === "tracked", W = this.w, seen = (/** @type {number[]} */ ...i) => live && Math.min(...i.map((k) => this.vis[k])) > 0.5;
    const ease = (/** @type {string} */ k, /** @type {V3|null} */ want, /** @type {V3} */ rest) => { if (!want) estimated.push(k); const cur = this.dirs[k] ?? rest, a = want ? 1 - Math.exp(-dt * 30) : 1 - Math.exp(-dt * 3); return (this.dirs[k] = norm(mix(cur, norm(want ?? rest), a), rest)); };
    const torso = seen(P.lShoulder, P.rShoulder, P.lHip, P.rHip), across = ease("across", torso ? sub(W[P.lShoulder], W[P.rShoulder]) : null, [1, 0, 0]), hips = ease("hips", torso ? sub(W[P.lHip], W[P.rHip]) : null, [1, 0, 0]);
    const up = ease("spine", torso ? sub(mix(W[P.lShoulder], W[P.rShoulder], 0.5), mix(W[P.lHip], W[P.rHip], 0.5)) : null, [0, 1, 0]);
    j.hip = [0, 0, 0]; j.lHip = mul(hips, B.hipW); j.rHip = mul(hips, -B.hipW); j.chest = mul(up, B.spine); j.lShoulder = add(j.chest, mul(across, B.shoulderW)); j.rShoulder = add(j.chest, mul(across, -B.shoulderW));
    const head = seen(P.lEar, P.rEar, P.lShoulder, P.rShoulder) ? sub(mix(W[P.lEar], W[P.rEar], 0.5), mix(W[P.lShoulder], W[P.rShoulder], 0.5)) : null; j.neck = add(j.chest, mul(up, B.neck)); j.head = add(j.neck, mul(ease("head", head, up), B.head));
    for (const [out, from, bone, a, b] of CHAIN) j[out] = add(j[from], mul(ease(out, seen(P[a], P[b]) ? sub(W[P[b]], W[P[a]]) : null, REST[out]), B[bone]));
    for (const [side, s] of /** @type {const} */ ([["Left", "l"], ["Right", "r"]])) { const h = hands[side]; if (!h) continue; const pole = seen(P[`${s}Elbow`]) ? sub(j[`${s}Elbow`], j[`${s}Shoulder`]) : /** @type {V3} */ ([s === "l" ? 0.4 : -0.4, -1, -0.3]); const k = twoBoneIK(j[`${s}Shoulder`], h, B.upperArm, B.foreArm, pole); j[`${s}Elbow`] = k.joint; j[`${s}Wrist`] = k.end; for (const n of [`${s}Elbow`, `${s}Wrist`]) { const i = estimated.indexOf(n); if (i >= 0 && n.endsWith("Wrist")) estimated.splice(i, 1); } }
    // Plant the lowest foot on the floor so the avatar neither floats nor sinks.
    const floor = Math.min(j.lAnkle[1], j.rAnkle[1], j.lToe[1], j.rToe[1]); for (const k of Object.keys(j)) j[k] = [j[k][0], j[k][1] - floor + 0.05, j[k][2]];
    return { joints: j, estimated };
  }
}
export const AVATAR_BONES = [["hip", "chest"], ["chest", "neck"], ["neck", "head"], ["lShoulder", "rShoulder"], ["lHip", "rHip"], ["lShoulder", "lElbow"], ["lElbow", "lWrist"], ["rShoulder", "rElbow"], ["rElbow", "rWrist"], ["lHip", "lKnee"], ["lKnee", "lAnkle"], ["lAnkle", "lToe"], ["rHip", "rKnee"], ["rKnee", "rAnkle"], ["rAnkle", "rToe"]];
