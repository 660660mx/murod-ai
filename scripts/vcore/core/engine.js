// @ts-check
import { Authority } from "./authority.js";
import { Body } from "./body.js";
import { HandGestures, TapDetector } from "./gestures.js";
import { Governor, Stats } from "./governor.js";
import { Pointer } from "./pointer.js";
import { HandPair } from "./tracks.js";

/** Every number that shapes the feel. Tuned with `vc eval`; change here, then measure again. */
export const defaults = () => ({
  mirror: true, vfov: 0.9, minScore: 0.5, confirmFrames: 3, coastMs: 180, restDepth: 0.45,
  filter: { minCutoff: 1.6, beta: 10, dCutoff: 3, worldCutoff: 3 },
  predict: { accel: 6, noise: 0.004, maxMs: 80 },
  pinch: { on: 0.78, off: 0.5, onMs: 25, offMs: 45 }, fist: { on: 0.75, off: 0.4, onMs: 60, offMs: 60 },
  open: { on: 0.8, off: 0.35, onMs: 80, offMs: 80 }, point: { on: 0.7, off: 0.35, onMs: 60, offMs: 80 },
  tap: { travel: 0.18, speed: 3, release: 0.55, sympathy: 0.62, refractoryMs: 60, chordMs: 34, settle: 0.04, noiseK: 4, maxMove: 0.8, maxTurn: 1.2 },
  zone: { x: 0.18, y: 0.2, w: 0.64, h: 0.55 }, breakaway: 0.06, snap: 0.05, stopHoldMs: 1500,
});
/** @typedef {ReturnType<typeof defaults>} Config */
/** @typedef {{t:number,w:number,h:number,hands:import("./tracks.js").RawHand[],pose?:{lm:number[][],world:number[][]}|null,inferMs?:number}} Frame t = capture time in ms */
/** @typedef {import("./gestures.js").GestureEvent} GestureEvent */

export class Engine {
  subs = /** @type {((e:GestureEvent)=>void)[]} */ ([]);
  /** @param {Partial<Config>} [c] */
  constructor(c = {}) {
    this.cfg = Object.assign(defaults(), c); this.hands = new HandPair(this.cfg); this.body = new Body(this.cfg); this.auth = new Authority(); this.stats = new Stats(); this.gov = new Governor();
    this.g = { Left: new HandGestures("Left", this.cfg), Right: new HandGestures("Right", this.cfg) }; this.tap = { Left: new TapDetector("Left", this.cfg.tap), Right: new TapDetector("Right", this.cfg.tap) };
    const po = { zone: this.cfg.zone, breakaway: this.cfg.breakaway, snap: this.cfg.snap }; this.ptr = { Left: new Pointer(po), Right: new Pointer(po) };
    this.aspect = 4 / 3; this.t = -1; this.stale = 0; this.bothOpen = -1; this.subs = [];
  }
  /** @param {(e:GestureEvent)=>void} f */
  on(f) { this.subs.push(f); return () => { this.subs = this.subs.filter((x) => x !== f); }; }
  /** @param {Frame} f @returns {GestureEvent[]} */
  ingest(f) {
    if (!(f.t > this.t)) { this.stale++; return []; } // late frame: newer data was already used
    const gap = this.t < 0 ? 0 : f.t - this.t; this.t = f.t; this.aspect = f.w / f.h; if (f.inferMs) this.stats.add("infer", f.inferMs); if (gap) this.stats.add("camera", gap);
    this.hands.update(f.hands ?? [], f.t, this.aspect); if (f.pose !== undefined) this.body.update(f.pose, f.t, this.aspect);
    /** @type {GestureEvent[]} */ let ev = [];
    for (const s of /** @type {const} */ (["Left", "Right"])) {
      const k = this.hands[s]; ev.push(...this.g[s].update(k, f.t));
      if (k.f) ev.push(...this.tap[s].update(k.f.flex, [4, 8, 12, 16, 20].map((i) => k.img[i]), f.t, k.state !== "lost", k.fImg.speed < this.cfg.tap.maxMove && k.turn < this.cfg.tap.maxTurn));
      if (k.f && k.state !== "lost") this.ptr[s].update(this.ptr[s].map(k.f.anchor, this.aspect, this.cfg.mirror), k.f.pinch, this.g[s].l.pinch.active, f.t); else this.ptr[s].seen = false;
    }
    // Two open palms held still: the stop anyone does by instinct. It only stops, so a false one is harmless.
    const L = this.hands.Left, R = this.hands.Right, both = this.g.Left.l.open.active && this.g.Right.l.open.active && L.usable && R.usable && Math.abs(L.f?.facing ?? 0) > 0.7 && Math.abs(R.f?.facing ?? 0) > 0.7 && L.fImg.speed < 0.3 && R.fImg.speed < 0.3;
    if (!both) this.bothOpen = -1; else if (this.bothOpen < 0) this.bothOpen = f.t; else if (f.t - this.bothOpen > this.cfg.stopHoldMs && this.auth.mode === "run") { this.stop(f.t); ev = [{ type: "stop", side: "Both", t: f.t }]; }
    if (this.auth.mode !== "run") ev = ev.filter((e) => e.type === "stop" || e.type.endsWith(":end") || e.type === "key:up");
    if (this.auth.locked) ev = ev.filter((e) => e.type === "stop" || e.type.endsWith(":end") || e.type === "key:up");
    for (const e of ev) for (const s of this.subs) s(e); return ev;
  }
  /** Pose may come from a second, slower worker. @param {{lm:number[][],world:number[][]}|null} p @param {number} t @param {number} aspect */
  ingestPose(p, t, aspect) { if (t > this.body.seen) this.body.update(p, t, aspect); }
  /** Plain-language reason when tracking is weak, so the app can tell the user what to change. @returns {"ok"|"no-hands"|"too-far"|"too-near"|"noisy"|"slow"} */
  quality() {
    const k = [this.hands.Left, this.hands.Right].filter((h) => h.state !== "lost"); if (!k.length) return "no-hands"; const z = Math.min(...k.map((h) => h.depth));
    if (z > 1.1) return "too-far"; if (z < 0.2) return "too-near"; const c = this.stats.get("camera"); if (c.n > 20 && c.p50 > 70) return "slow";
    return Math.max(this.tap.Left.noise, this.tap.Right.noise) * this.cfg.tap.noiseK > 0.3 ? "noisy" : "ok";
  }
  /** Releases everything at once. @param {number} t */
  stop(t) { this.auth.stop(t); for (const s of /** @type {const} */ (["Left", "Right"])) { this.g[s].cancel(); this.tap[s].reset(); } }
  /** Call when the camera stops or the page is hidden: the world must not act on an old picture. @param {number} now */
  watchdog(now) { if (this.t >= 0 && now - this.t > this.cfg.coastMs * 2) return this.ingestEmpty(now); return []; }
  /** @param {number} now */
  ingestEmpty(now) { const any = this.hands.Left.state !== "lost" || this.hands.Right.state !== "lost"; return any ? this.ingest({ t: now, w: this.aspect, h: 1, hands: [], pose: null }) : []; }
  /** Hand landmarks moved to where the hand should be on screen now. For drawing only. @param {"Left"|"Right"} s @param {number} now */
  view(s, now) { const k = this.hands[s]; if (k.state === "lost") return null; const a = k.pred.at(now), d = k.state === "tracked" ? k.pred.delta(now) : [0, 0, 0]; return { img: k.img.map((p) => [p[0] + d[0], p[1] + d[1], p[2]]), world: k.world, depth: k.depth, sigma: a.sigma, state: k.state }; }
}
