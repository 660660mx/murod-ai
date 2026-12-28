// @ts-check
import { quantile } from "./math.js";
// Learns the user's own range. Returns a proposal; nothing changes until apply() is called.
export class Calibrator {
  xs = /** @type {number[]} */ ([]); ys = /** @type {number[]} */ ([]); openP = /** @type {number[]} */ ([]); closeP = /** @type {number[]} */ ([]); depth = /** @type {number[]} */ ([]);
  constructor() { this.reset(); }
  reset() { this.xs = []; this.ys = []; this.openP = []; this.closeP = []; this.depth = []; }
  /** @param {"reach"|"open"|"pinch"} phase @param {import("./tracks.js").HandTrack} k @param {number} aspect */
  sample(phase, k, aspect) { if (!k.usable || !k.f) return; if (phase === "reach") { this.xs.push(k.f.anchor[0] / aspect); this.ys.push(k.f.anchor[1]); this.depth.push(k.depth); } else (phase === "open" ? this.openP : this.closeP).push(k.f.pinch); }
  /** @param {boolean} mirror */
  propose(mirror) {
    /** @type {{zone?:{x:number,y:number,w:number,h:number},pinch?:{on:number,off:number},restDepth?:number,problems:string[]}} */ const r = { problems: [] };
    if (this.xs.length < 30) r.problems.push("reach: too few samples"); else {
      const x0 = quantile(this.xs, 0.05), x1 = quantile(this.xs, 0.95), y0 = quantile(this.ys, 0.05), y1 = quantile(this.ys, 0.95);
      if (x1 - x0 < 0.15 || y1 - y0 < 0.12) r.problems.push("reach: movement was too small"); else { const w = x1 - x0, h = y1 - y0; r.zone = { x: (mirror ? 1 - x1 : x0) + w * 0.05, y: y0 + h * 0.05, w: w * 0.9, h: h * 0.9 }; r.restDepth = quantile(this.depth, 0.5); }
    }
    if (this.openP.length < 15 || this.closeP.length < 15) r.problems.push("pinch: too few samples"); else { const a = quantile(this.openP, 0.95), b = quantile(this.closeP, 0.2); if (b - a < 0.25) r.problems.push("pinch: open and closed look the same"); else r.pinch = { on: +(a + (b - a) * 0.65).toFixed(3), off: +(a + (b - a) * 0.35).toFixed(3) }; }
    return r;
  }
}
/** @param {import("./engine.js").Config} cfg @param {ReturnType<Calibrator["propose"]>} p */
export function apply(cfg, p) { if (p.zone) Object.assign(cfg.zone, p.zone); if (p.pinch) Object.assign(cfg.pinch, p.pinch); if (p.restDepth) cfg.restDepth = p.restDepth; return cfg; }
