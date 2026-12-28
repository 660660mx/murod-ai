// @ts-check
// Two thresholds (hysteresis) + a minimum hold (debounce) + tracking state. This is what stops false clicks.
export class Latch {
  /** @param {{on:number,off:number,onMs?:number,offMs?:number}} o */
  constructor(o) { this.o = o; this.active = false; this.since = 0; this.edge = -1; }
  /** @param {number} v @param {number} t ms @param {boolean} ok tracking is reliable @returns {"start"|"end"|null} */
  next(v, t, ok = true) {
    const want = this.active ? v > this.o.off : v > this.o.on;
    if (!ok && !this.active) { this.edge = -1; return null; } // never begin on doubtful data
    if (want === this.active) { this.edge = -1; return null; }
    if (this.edge < 0) this.edge = t;
    if (t - this.edge < (want ? this.o.onMs ?? 30 : this.o.offMs ?? 50)) return null;
    this.active = want; this.since = t; this.edge = -1; return want ? "start" : "end";
  }
  cancel() { const was = this.active; this.active = false; this.edge = -1; return was; }
}

/** @typedef {{type:string,side:"Left"|"Right"|"Both",t:number,value?:number,cancelled?:boolean,finger?:number,velocity?:number,pos?:number[]}} GestureEvent */
export class HandGestures {
  /** @param {"Left"|"Right"} side @param {import("./engine.js").Config} cfg */
  constructor(side, cfg) { this.side = side; this.l = { pinch: new Latch(cfg.pinch), fist: new Latch(cfg.fist), open: new Latch(cfg.open), point: new Latch(cfg.point) }; }
  /** @param {import("./tracks.js").HandTrack} k @param {number} t @returns {GestureEvent[]} */
  update(k, t) {
    /** @type {GestureEvent[]} */ const out = [];
    for (const [name, latch] of /** @type {[keyof HandGestures["l"], Latch][]} */ (Object.entries(this.l))) {
      if (k.state === "lost" || !k.f) { if (latch.cancel()) out.push({ type: `${name}:end`, side: this.side, t, cancelled: true }); continue; }
      if (k.state === "coast") continue; // hold the last decision through a short gap
      // While the fist closes the thumb also nears the index finger: a fist is not a pinch.
      const v = name === "pinch" && !latch.active && k.f.curl[2] > 0.55 && k.f.curl[3] > 0.55 ? 0 : k.f[name], e = latch.next(v, t, k.usable);
      if (e) out.push({ type: `${name}:${e}`, side: this.side, t, value: v });
    }
    return out;
  }
  cancel() { for (const l of Object.values(this.l)) l.cancel(); }
}

// Piano-like key presses: each finger has its own resting level, so any hand posture works.
// A press needs enough travel AND speed; neighbours dragged along by the moving finger are ignored.
export class TapDetector {
  f = [0, 1, 2, 3, 4].map(() => ({ rest: NaN, v: 0, last: NaN, down: false, peak: 0, at: -1e9, pos: /** @type {number[]} */ ([]), hold: /** @type {number[]} */ ([]) })); t = 0; warm = 0; noise = 0; jitter = [0, 0, 0, 0, 0]; cand = /** @type {{i:number,t:number,amount:number,speed:number,pos:number[]}[]} */ ([]);
  /** @param {"Left"|"Right"} side @param {{travel:number,speed:number,release:number,sympathy:number,refractoryMs:number,chordMs:number,settle:number,noiseK:number}} o */
  constructor(side, o) { this.side = side; this.o = o; this.reset(); }
  reset() { this.f = [0, 1, 2, 3, 4].map(() => ({ rest: NaN, v: 0, last: NaN, down: false, peak: 0, at: -1e9, pos: /** @type {number[]} */ ([]), hold: /** @type {number[]} */ ([]) })); this.t = 0; this.cand = []; this.warm = 0; this.noise = 0; this.jitter = [0, 0, 0, 0, 0]; }
  /** @param {number[]} level per finger @param {number[][]} tips @param {number} t ms @param {boolean} ok @param {boolean} [still] the hand itself is not travelling or turning @returns {GestureEvent[]} */
  update(level, tips, t, ok, still = true) {
    /** @type {GestureEvent[]} */ const out = []; const dt = (t - this.t) / 1000;
    if (!ok || dt > 0.2) { for (const [i, x] of this.f.entries()) if (x.down) out.push({ type: "key:up", side: this.side, t, finger: i, cancelled: true }); this.reset(); this.t = t; return out; }
    if (dt <= 0) return out; this.t = t; this.warm++;
    // Camera noise, judged by the calmest fingers (a press moves one or two, noise moves all five).
    // Thresholds rise with it, so poor light costs some sensitivity instead of causing false notes.
    this.f.forEach((x, i) => { if (!Number.isNaN(x.last)) this.jitter[i] += 0.08 * (Math.abs(level[i] - x.last) - this.jitter[i]); }); this.noise = [...this.jitter].sort((a, b) => a - b)[1];
    const minTravel = Math.max(this.o.travel, this.noise * this.o.noiseK), minSpeed = Math.max(this.o.speed, (this.noise * this.o.noiseK * 0.6) / dt);
    for (const [i, x] of this.f.entries()) {
      const y = level[i]; if (Number.isNaN(x.rest)) { x.rest = x.last = y; x.pos = tips[i]; continue; }
      const v = (y - x.last) / dt; x.v += 0.7 * (v - x.v); x.last = y; const travel = y - x.rest;
      if (Math.abs(x.v) < this.o.speed * 0.35 && !x.down) x.pos = tips[i]; // where the finger was aimed before it moved
      if (!x.down) {
        if (still && travel > minTravel && x.v > minSpeed && t - x.at > this.o.refractoryMs && this.warm > 5 && !this.cand.some((c) => c.i === i)) this.cand.push({ i, t, amount: travel, speed: x.v, pos: x.pos });
        // Rest level follows slow posture changes; it drops fast and rises slowly so a press is not absorbed.
        x.rest += (travel < 0 ? 0.35 : Math.abs(x.v) < this.o.speed * 0.25 ? this.o.settle : 0) * travel;
      } else { x.peak = Math.max(x.peak, travel); if (travel < x.peak * this.o.release || travel < this.o.travel * 0.4) { x.down = false; x.at = t; x.rest = Math.min(x.rest, y); out.push({ type: "key:up", side: this.side, t, finger: i }); } }
    }
    for (const c of this.cand) c.amount = Math.max(c.amount, this.f[c.i].last - this.f[c.i].rest);
    if (this.cand.length && t - this.cand[0].t >= this.o.chordMs) {
      const top = Math.max(...this.cand.map((c) => c.amount), ...this.f.filter((x) => x.down).map((x) => (x.last - x.rest) * 0.8));
      for (const c of this.cand) { const x = this.f[c.i]; if (c.amount >= top * this.o.sympathy) { x.down = true; x.peak = c.amount; x.hold = c.pos; out.push({ type: "key:down", side: this.side, t, finger: c.i, velocity: Math.min(1, c.speed / (this.o.speed * 5)), pos: c.pos }); } else x.at = t; }
      this.cand = [];
    }
    return out;
  }
}
