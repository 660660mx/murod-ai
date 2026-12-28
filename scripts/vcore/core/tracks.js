// @ts-check
// Keeps "my left hand" and "my right hand" the same two hands even when the model swaps its labels,
// misses a frame or sees one hand twice.
import { PointSetFilter } from "./filters.js";
import { depthOf, features, palmSize, plausible } from "./hand.js";
import { dot } from "./math.js";
import { Predictor } from "./predict.js";

/** @typedef {{side:"Left"|"Right",score:number,lm:number[][],world:number[][]}} RawHand */
export class HandTrack {
  state = /** @type {"lost"|"coast"|"tracked"} */ ("lost"); seen = -1e9; hits = 0; score = 0; vote = 0; turn = 0; depth = 0; rawPos = [0, 0]; vel = [0, 0]; img = /** @type {number[][]} */ ([]); world = /** @type {number[][]} */ ([]); f = /** @type {import("./hand.js").HandFeatures|null} */ (null);
  /** @param {"Left"|"Right"} side @param {import("./engine.js").Config} cfg */
  constructor(side, cfg) { this.side = side; this.cfg = cfg; this.fImg = new PointSetFilter(cfg.filter); this.fWorld = new PointSetFilter({ ...cfg.filter, beta: cfg.filter.beta * 4, minCutoff: cfg.filter.worldCutoff }); this.pred = new Predictor(cfg.predict); this.reset(); }
  reset() { this.state = /** @type {"lost"|"coast"|"tracked"} */ ("lost"); this.seen = -1e9; this.hits = 0; this.score = 0; this.vote = 0; this.img = []; this.world = []; this.f = null; this.depth = 0; this.rawPos = [0, 0]; this.vel = [0, 0]; this.fImg.reset(); this.fWorld.reset(); this.pred.reset(); }
  /** @param {RawHand} h @param {number} t ms @param {number[][]} iso */
  accept(h, t, iso) {
    const p = [(iso[0][0] + iso[9][0]) / 2, (iso[0][1] + iso[9][1]) / 2], dt = Math.max(0.012, (t - this.seen) / 1000); // two pictures close together must not look like high speed
    if (this.state === "lost") { this.fImg.reset(); this.fWorld.reset(); this.pred.reset(); this.hits = 0; this.vel = [0, 0]; this.depth = 0; } else this.vel = [(p[0] - this.rawPos[0]) / dt, (p[1] - this.rawPos[1]) / dt];
    this.rawPos = p; this.seen = t; this.hits++; this.score = h.score; this.vote = Math.max(-8, Math.min(8, this.vote + (h.side === this.side ? 1 : -1)));
    this.img = this.fImg.next(iso, t / 1000); this.world = this.fWorld.next(h.world, t / 1000); const before = this.f; this.f = features(this.img, this.world, this.side); if (before && dt < 0.2) this.turn += 0.12 * (Math.acos(Math.max(-1, Math.min(1, dot(before.normal, this.f.normal)))) / dt - this.turn); else this.turn = 0;
    const d = depthOf(iso, h.world, this.cfg.vfov); this.depth = this.depth ? this.depth + 0.3 * (d - this.depth) : d;
    // A new hand must be seen a few times before it may act: one-frame ghosts never click.
    this.state = this.hits >= this.cfg.confirmFrames ? "tracked" : "coast"; this.pred.observe([this.f.anchor[0], this.f.anchor[1], this.depth], t);
  }
  /** @param {number} t */
  miss(t) { if (this.state !== "lost") this.state = t - this.seen > this.cfg.coastMs ? "lost" : "coast"; }
  get usable() { return this.state === "tracked"; }
}

export class HandPair {
  /** @param {import("./engine.js").Config} cfg */
  constructor(cfg) { this.cfg = cfg; this.Left = new HandTrack("Left", cfg); this.Right = new HandTrack("Right", cfg); this.rejected = 0; }
  /** @param {RawHand[]} raw @param {number} t @param {number} aspect */
  update(raw, t, aspect) {
    /** @type {{h:RawHand, iso:number[][], p:number[]}[]} */ let c = [];
    for (const h of raw) {
      if (h.score < this.cfg.minScore || h.lm?.length !== 21 || h.world?.length !== 21 || !h.lm.every((p) => Number.isFinite(p[0] + p[1] + p[2])) || !plausible(h.world)) { this.rejected++; continue; }
      const iso = h.lm.map((p) => [p[0] * aspect, p[1], p[2] * aspect]); c.push({ h, iso, p: [(iso[0][0] + iso[9][0]) / 2, (iso[0][1] + iso[9][1]) / 2] });
    }
    c.sort((a, b) => b.h.score - a.h.score);
    c = c.filter((x, i) => { // Same place AND same shape: one hand reported twice. Two real hands can meet without being merged.
        const dup = c.slice(0, i).some((y) => { let d = 0; for (let j = 0; j < 21; j++) d += Math.hypot(x.iso[j][0] - y.iso[j][0], x.iso[j][1] - y.iso[j][1]); return d / 21 < palmSize(y.iso) * 0.25; }); if (dup) this.rejected++; return !dup; }).slice(0, 2);
    const T = [this.Left, this.Right];
    // Cost: distance to where each hand should be now, plus a small price for a wrong label.
    const cost = (/** @type {{h:RawHand,p:number[]}} */ x, /** @type {HandTrack} */ k) => { const label = x.h.side === k.side ? 0 : 0.12 * x.h.score; if (k.state === "lost") return 0.3 + label * 3; const dt = Math.min(0.1, (t - k.seen) / 1000); return Math.hypot(x.p[0] - k.rawPos[0] - k.vel[0] * dt, x.p[1] - k.rawPos[1] - k.vel[1] * dt) + label; };
    const use = [false, false];
    if (c.length === 2) { const a = cost(c[0], T[0]) + cost(c[1], T[1]), b = cost(c[0], T[1]) + cost(c[1], T[0]); const o = a <= b ? [0, 1] : [1, 0]; c.forEach((x, i) => { T[o[i]].accept(x.h, t, x.iso); use[o[i]] = true; }); }
    else if (c.length === 1) { const i = cost(c[0], T[0]) <= cost(c[0], T[1]) ? 0 : 1; T[i].accept(c[0].h, t, c[0].iso); use[i] = true; }
    T.forEach((k, i) => { if (!use[i]) k.miss(t); });
    // If both labels have disagreed for a while, the start was wrong, not the model: swap once.
    if (this.Left.vote <= -8 && (this.Right.vote <= -8 || this.Right.state === "lost")) this.swap(); else if (this.Right.vote <= -8 && this.Left.state === "lost") this.swap();
  }
  swap() { const l = this.Left; this.Left = this.Right; this.Right = l; this.Left.side = "Left"; this.Right.side = "Right"; this.Left.vote = this.Right.vote = 0; }
  reset() { this.Left.reset(); this.Right.reset(); }
}
