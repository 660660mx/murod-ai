// @ts-check
// Hides camera + model delay when DRAWING. It scores itself against what really happened and
// shortens its own horizon when it is not better than doing nothing. It never triggers actions.
import { Kalman1 } from "./filters.js";
import { quantile } from "./math.js";
export class Predictor {
  pending = /** @type {{due:number,x:number[],hold:number[]}[]} */ ([]); err = /** @type {number[]} */ ([]); holdErr = /** @type {number[]} */ ([]); gain = 1; last = -1;
  /** @param {{accel?:number,noise?:number,maxMs?:number}} [o] */
  constructor(o = {}) { this.maxMs = o.maxMs ?? 80; this.k = [0, 1, 2].map((i) => new Kalman1({ accel: (o.accel ?? 6) * (i === 2 ? 0.3 : 1), noise: (o.noise ?? 0.004) * (i === 2 ? 4 : 1) })); this.reset(); }
  reset() { this.k.forEach((k) => k.reset()); this.pending = []; this.err = []; this.holdErr = []; this.gain = 1; this.last = -1; }
  /** @param {number[]} p @param {number} t ms */
  observe(p, t) {
    if (t <= this.last) return; // late or repeated frame
    for (; this.pending.length && this.pending[0].due <= t;) {
      const q = /** @type {{due:number,x:number[],hold:number[]}} */ (this.pending.shift()); if (t - q.due > 20) continue;
      this.err.push(Math.hypot(q.x[0] - p[0], q.x[1] - p[1])); this.holdErr.push(Math.hypot(q.hold[0] - p[0], q.hold[1] - p[1])); if (this.err.length > 60) { this.err.shift(); this.holdErr.shift(); }
      if (this.err.length >= 20) { const a = avg(this.err), b = avg(this.holdErr); this.gain = Math.max(0, Math.min(1, this.gain + (a < b ? 0.05 : -0.1))); }
    }
    this.k.forEach((k, i) => k.update(p[i] ?? 0, t / 1000)); this.last = t;
    this.pending.push({ due: t + 50, x: this.k.map((k) => k.predict((t + 50) / 1000).x), hold: [...p] });
  }
  /** @param {number} t ms @returns {{x:number[],sigma:number,horizonMs:number}} */
  at(t) { const h = Math.max(0, Math.min(this.maxMs, t - this.last)) * this.gain, r = this.k.map((k) => k.predict((this.last + h) / 1000)); return { x: r.map((q) => q.x), sigma: Math.max(r[0].sigma, r[1].sigma), horizonMs: h }; }
  /** Change since the last observation, to shift a whole filtered hand. @param {number} t */
  delta(t) { const a = this.at(t).x; return a.map((x, i) => x - this.k[i].x); }
  stats() { return { n: this.err.length, error: avg(this.err), holdError: avg(this.holdErr), p95: quantile(this.err, 0.95), gain: this.gain }; }
}
const avg = (/** @type {number[]} */ x) => (x.length ? x.reduce((a, b) => a + b, 0) / x.length : 0);
