// @ts-check
import { clamp, cross, dist, dot, len, mix, norm, sub } from "./math.js";
// MediaPipe order: 0 wrist, 1-4 thumb, 5-8 index, 9-12 middle, 13-16 ring, 17-20 pinky.
export const FINGERS = /** @type {const} */ (["thumb", "index", "middle", "ring", "pinky"]);
export const BONES = [[0, 1], [1, 2], [2, 3], [3, 4], [0, 5], [5, 6], [6, 7], [7, 8], [5, 9], [9, 10], [10, 11], [11, 12], [9, 13], [13, 14], [14, 15], [15, 16], [13, 17], [0, 17], [17, 18], [18, 19], [19, 20]];

/** Size of the palm: the yardstick that makes every threshold independent of distance to the camera.
 * @param {ArrayLike<number>[]} p */
export const palmSize = (p) => (dist(p[0], p[5]) + dist(p[0], p[17]) + dist(p[0], p[9]) + dist(p[5], p[17])) / 4;

/** @typedef {{pinch:number,pinchAll:number[],curl:number[],flex:number[],fist:number,open:number,point:number,normal:import("./math.js").V3,palm:import("./math.js").V3,anchor:number[],facing:number,size:number}} HandFeatures */
/** @param {number[][]} img isotropic image landmarks @param {number[][]} w metric landmarks @param {"Left"|"Right"} side @returns {HandFeatures} */
export function features(img, w, side) {
  const s = palmSize(w) || 1e-6;
  // Pinch as 0..1. Contact is about 0.2 palm sizes because landmarks sit inside the fingertip.
  const pinchAll = [8, 12, 16, 20].map((i) => clamp(1 - (dist(w[4], w[i]) / s - 0.2) / 0.75));
  const curl = FINGERS.map((_f, f) => {
    const b = 1 + f * 4, a = norm(sub(w[b + 1], w[b])), c = norm(sub(w[b + 3], w[b + 2]));
    const bend = Math.acos(clamp(dot(a, c), -1, 1)), base = f ? Math.acos(clamp(dot(norm(sub(w[b], w[0])), a), -1, 1)) : 0;
    return clamp((bend + base * 0.7) / (f ? 2.6 : 1.2));
  });
  const flip = side === "Right" ? 1 : -1;
  const normal = norm(cross(sub(w[5], w[0]), sub(w[17], w[0])), [0, 0, -1]); const n = /** @type {import("./math.js").V3} */ (normal.map((x) => x * flip));
  // Fingertip height over the palm plane, per finger length. Negative-to-positive means bending toward the palm.
  const flex = FINGERS.map((_f, f) => { const b = 1 + f * 4, l = dist(w[b], w[b + 1]) + dist(w[b + 1], w[b + 2]) + dist(w[b + 2], w[b + 3]); return dot(sub(w[b + 3], w[b]), n) / (l || 1); });
  const four = (curl[1] + curl[2] + curl[3] + curl[4]) / 4;
  return {
    pinch: pinchAll[0], pinchAll, curl, flex, fist: clamp((Math.min(curl[1], curl[2], curl[3], curl[4]) - 0.25) / 0.4), open: clamp((0.4 - Math.max(...curl.slice(1))) / 0.25),
    point: clamp((Math.min(curl[2], curl[3], curl[4]) - curl[1] - 0.1) / 0.35), normal: n, palm: mix(mix(w[0], w[9], 0.6), mix(w[5], w[17], 0.5), 0.4),
    // The knuckles barely move when fingers pinch, so a cursor tied to them does not slip on click.
    anchor: [(img[5][0] + img[9][0]) / 2, (img[5][1] + img[9][1]) / 2], facing: -n[2], size: palmSize(img),
  };
}

/** Distance to the camera in metres from one ordinary camera: how large the metric hand appears in the image.
 * @param {ArrayLike<number>[]} img isotropic, 1 = image height @param {ArrayLike<number>[]} w @param {number} vfov radians */
export function depthOf(img, w, vfov = 0.9) {
  const spread = (/** @type {ArrayLike<number>[]} */ p) => { let mx = 0, my = 0; for (const q of p) { mx += q[0]; my += q[1]; } mx /= p.length; my /= p.length; let s = 0; for (const q of p) s += (q[0] - mx) ** 2 + (q[1] - my) ** 2; return Math.sqrt(s / p.length); };
  const si = spread(img); return si > 1e-6 ? (spread(w) / si) * (0.5 / Math.tan(vfov / 2)) : 0;
}

/** Physically impossible hands (a common detector failure on sleeves and faces) are rejected before they can click.
 * @param {ArrayLike<number>[]} w */
export function plausible(w) {
  const s = palmSize(w); if (!(s > 0.03 && s < 0.16)) return false;
  for (let f = 1; f < 5; f++) { const b = 1 + f * 4, l = len(sub(w[b + 1], w[b])) + len(sub(w[b + 2], w[b + 1])) + len(sub(w[b + 3], w[b + 2])); if (l < s * 0.35 || l > s * 2.2) return false; }
  return true;
}
