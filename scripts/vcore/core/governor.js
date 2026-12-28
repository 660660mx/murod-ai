// @ts-check
import { quantile } from "./math.js";
export class Stats {
  m = /** @type {Map<string,number[]>} */ (new Map());
  constructor(n = 180) { this.n = n; this.m = new Map(); this.dropped = 0; }
  /** @param {string} k @param {number} ms */
  add(k, ms) { if (!Number.isFinite(ms)) return; const a = this.m.get(k) ?? this.m.set(k, []).get(k); if (!a) return; a.push(ms); if (a.length > this.n) a.shift(); }
  /** @param {string} k */
  get(k) { const a = this.m.get(k) ?? []; return { n: a.length, p50: quantile(a, 0.5), p95: quantile(a, 0.95) }; }
  report() { const o = /** @type {Record<string,{n:number,p50:number,p95:number}>} */ ({}); for (const k of this.m.keys()) { const g = this.get(k); o[k] = { n: g.n, p50: +g.p50.toFixed(2), p95: +g.p95.toFixed(2) }; } return o; }
}
export const TIERS = [
  { name: "eco", video: 256, poseEvery: 6, scale: 0.6, shadows: false },
  { name: "low", video: 320, poseEvery: 4, scale: 0.75, shadows: true },
  { name: "mid", video: 480, poseEvery: 3, scale: 1, shadows: true },
  { name: "high", video: 640, poseEvery: 2, scale: 1.5, shadows: true },
];
// Drops quality quickly, raises it slowly, and waits longer after each failed raise, so it does not oscillate.
export class Governor {
  /** @param {{frameMs?:number,inferMs?:number,tier?:number}} [o] */
  constructor(o = {}) { this.frameMs = o.frameMs ?? 20; this.inferMs = o.inferMs ?? 45; this.tier = o.tier ?? 2; this.good = 0; this.need = 8; this.raised = -1e9; this.last = 0; this.auto = true; }
  /** @param {Stats} s @param {number} t */
  update(s, t) {
    if (!this.auto || t - this.last < 1000) return null; this.last = t; const f = s.get("frame"), i = s.get("infer"); if (f.n < 30) return null;
    const bad = f.p95 > this.frameMs * 1.5 || (i.n > 10 && i.p95 > this.inferMs * 1.5), fine = f.p95 < this.frameMs && (i.n <= 10 || i.p95 < this.inferMs * 0.75);
    if (bad && this.tier > 0) { if (t - this.raised < 10000) this.need = Math.min(120, this.need * 2); this.tier--; this.good = 0; s.m.clear(); return "down"; }
    this.good = fine ? this.good + 1 : 0; if (this.good >= this.need && this.tier < TIERS.length - 1) { this.tier++; this.good = 0; this.raised = t; s.m.clear(); return "up"; } return null;
  }
  get q() { return TIERS[this.tier]; }
}
