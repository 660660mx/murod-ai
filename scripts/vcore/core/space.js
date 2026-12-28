// @ts-check
// Camera space -> virtual world. Front camera: the user faces the screen, so pushing the hand
// toward the phone reaches deeper into the world. Back camera (headset use): same direction as the view.
/** @typedef {import("./math.js").V3} V3 */
export class HandSpace {
  /** @param {{center?:V3,span?:[number,number],reach?:number,scale?:number}} [o] */
  constructor(o = {}) { this.center = o.center ?? /** @type {V3} */ ([0, 1.1, -1.35]); this.span = o.span ?? [2.1, 1.5]; this.reach = o.reach ?? 3.2; this.scale = o.scale ?? 1.5; }
  /** @param {number[]} iso @param {number} depth @param {import("./engine.js").Config} c @param {number} aspect @returns {V3} */
  point(iso, depth, c, aspect) { const sx = c.mirror ? -1 : 1; return [this.center[0] + sx * (iso[0] / aspect - 0.5) * this.span[0], this.center[1] - (iso[1] - 0.5) * this.span[1], this.center[2] + (c.mirror ? 1 : -1) * Math.max(-0.25, Math.min(0.25, depth - c.restDepth)) * this.reach]; }
  /** All 21 joints in the world. @param {{img:number[][],world:number[][],depth:number}} v @param {import("./engine.js").Config} c @param {number} aspect @returns {V3[]} */
  joints(v, c, aspect) {
    const a = [(v.img[5][0] + v.img[9][0]) / 2, (v.img[5][1] + v.img[9][1]) / 2], o = this.point(a, v.depth, c, aspect), w = [0, 1, 2].map((i) => (v.world[5][i] + v.world[9][i]) / 2), m = c.mirror ? [-1, -1, 1] : [1, -1, -1];
    return v.world.map((p) => /** @type {V3} */ ([0, 1, 2].map((i) => o[i] + (p[i] - w[i]) * m[i] * this.scale)));
  }
  /** Where a pinch would hold something. @param {V3[]} j @returns {V3} */
  grip(j) { return /** @type {V3} */ ([0, 1, 2].map((i) => (j[4][i] + j[8][i]) * 0.35 + j[9][i] * 0.3)); }
}
