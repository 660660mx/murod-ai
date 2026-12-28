// @ts-check
import { add, clamp, dist, len, mul, sub } from "./math.js";
/** @typedef {import("./math.js").V3} V3 */
/** @typedef {{id:string,kind:"ball"|"box",r:number,half?:V3,p:V3,v:V3,color:V3,mass:number,fixed?:boolean,grabbable?:boolean,held?:string|null,sleep?:number,tags?:Record<string,unknown>}} Entity */
// Small deterministic physics: balls, axis-aligned boxes, floor and walls. Enough for grab, stack,
// throw and buttons. For rotation, joints or meshes use a real engine (references/world-engine.md).
export class World {
  events = /** @type {{t:number,type:string,who?:string,what?:string,data?:unknown}[]} */ ([]); e = /** @type {Map<string,Entity>} */ (new Map());
  /** @param {{gravity?:number,bounds?:{x:number,z:[number,number],y:number},step?:number}} [o] */
  constructor(o = {}) { this.g = o.gravity ?? -9.8; this.bounds = o.bounds ?? { x: 1.6, z: [-3.2, -0.4], y: 3 }; this.h = o.step ?? 1 / 120; this.acc = 0; this.time = 0; this.e = new Map(); this.events = []; }
  /** @param {Partial<Entity>&{id:string}} e */
  spawn(e) { const n = /** @type {Entity} */ ({ kind: "ball", r: 0.1, p: [0, 1, -1.5], v: [0, 0, 0], color: [1, 1, 1], mass: 1, grabbable: true, held: null, sleep: 0, ...e }); this.e.set(n.id, n); return n; }
  /** @param {string} type @param {string} [who] @param {string} [what] @param {unknown} [data] */
  emit(type, who, what, data) { this.events.push({ t: this.time, type, who, what, data }); if (this.events.length > 400) this.events.shift(); }
  drain() { const x = this.events; this.events = []; return x; }
  /** @param {number} dt real seconds */
  step(dt) { this.acc += Math.min(dt, 0.1); let n = 0; while (this.acc >= this.h && n++ < 12) { this.acc -= this.h; this.time += this.h; this.sub(this.h); } }
  /** @param {number} h */
  sub(h) {
    const all = [...this.e.values()];
    for (const o of all) {
      if (o.fixed || o.held || (o.sleep ?? 0) > 60) continue;
      o.v[1] += this.g * h; const damp = Math.exp(-0.4 * h); o.v = mul(o.v, damp); const s = len(o.v); if (s > 12) o.v = mul(o.v, 12 / s); o.p = add(o.p, mul(o.v, h)); let hit = 0;
      const B = this.bounds, wall = (/** @type {0|1|2} */ i, /** @type {number} */ lo, /** @type {number} */ hi) => { for (const [lim, sg] of [[lo + o.r, 1], [hi - o.r, -1]]) if ((o.p[i] - lim) * sg < 0) { o.p[i] = lim; if (o.v[i] * sg < 0) { hit = Math.max(hit, Math.abs(o.v[i])); o.v[i] *= Math.abs(o.v[i]) < 0.35 ? 0 : -0.42; } if (i === 1) { const f = Math.max(0, 1 - 4 * h); o.v[0] *= f; o.v[2] *= f; } } };
      wall(0, -B.x, B.x); wall(1, 0, B.y); wall(2, B.z[0], B.z[1]); if (hit > 0.8) this.emit("impact", o.id, "bounds", hit);
      o.sleep = len(o.v) < 0.03 ? (o.sleep ?? 0) + 1 : 0;
    }
    for (let i = 0; i < all.length; i++) for (let k = i + 1; k < all.length; k++) this.pair(all[i], all[k]);
  }
  /** @param {Entity} a @param {Entity} b */
  pair(a, b) {
    if ((a.fixed || (a.sleep ?? 0) > 60) && (b.fixed || (b.sleep ?? 0) > 60) && !a.held && !b.held) return;
    const d = sub(b.p, a.p); /** @type {V3} */ let n; let depth;
    if (a.kind === "box" && b.kind === "box") { const ha = a.half ?? [a.r, a.r, a.r], hb = b.half ?? [b.r, b.r, b.r], o = d.map((x, i) => ha[i] + hb[i] - Math.abs(x)); if (Math.min(...o) <= 0) return; const i = o.indexOf(Math.min(...o)); n = [0, 0, 0]; n[i] = d[i] >= 0 ? 1 : -1; depth = o[i]; }
    else if (a.kind !== b.kind) { const box = a.kind === "box" ? a : b, ball = box === a ? b : a, hb = box.half ?? [box.r, box.r, box.r], q = /** @type {V3} */ (ball.p.map((x, i) => clamp(x, box.p[i] - hb[i], box.p[i] + hb[i]))); let m = sub(ball.p, q), l = len(m); if (l >= ball.r) return; if (l < 1e-6) { m = [0, 1, 0]; l = 1; depth = ball.r; } else depth = ball.r - l; n = mul(m, 1 / l); if (box === b) n = mul(n, -1); }
    else { const l = len(d); if (l >= a.r + b.r) return; n = l < 1e-6 ? [0, 1, 0] : mul(d, 1 / l); depth = a.r + b.r - l; }
    const wa = a.fixed || a.held ? 0 : 1 / a.mass, wb = b.fixed || b.held ? 0 : 1 / b.mass, w = wa + wb; if (!w) return;
    const c = Math.max(0, depth - 0.0005) / w * 0.8; a.p = sub(a.p, mul(n, c * wa)); b.p = add(b.p, mul(n, c * wb));
    const rv = (b.v[0] - a.v[0]) * n[0] + (b.v[1] - a.v[1]) * n[1] + (b.v[2] - a.v[2]) * n[2];
    if (rv < 0) { const e = rv < -0.5 ? 0.3 : 0, j = (-(1 + e) * rv) / w; a.v = sub(a.v, mul(n, j * wa)); b.v = add(b.v, mul(n, j * wb)); if (rv < -0.8) this.emit("impact", a.id, b.id, -rv); if (-rv > 0.05) { a.sleep = 0; b.sleep = 0; } }
    const f = 0.06; if (Math.abs(n[1]) > 0.7) { const tx = (b.v[0] - a.v[0]) * f / w, tz = (b.v[2] - a.v[2]) * f / w; a.v = add(a.v, [tx * wa, 0, tz * wa]); b.v = sub(b.v, [tx * wb, 0, tz * wb]); }
  }
}

// USER -> OBJECT -> ACTION -> RESULT: far -> target -> held -> released.
export class Grabber {
  target = /** @type {string|null} */ (null); held = /** @type {string|null} */ (null); hist = /** @type {[number,V3][]} */ ([]);
  /** @param {World} w @param {"Left"|"Right"} side @param {{reach?:number}} [o] */
  constructor(w, side, o = {}) { this.w = w; this.side = side; this.reach = o.reach ?? 0.13; this.target = null; this.held = null; this.off = /** @type {V3} */ ([0, 0, 0]); this.hist = []; }
  /** @param {V3|null} p hand point in the world @param {number} t ms */
  move(p, t) {
    if (!p) { this.target = null; return; }
    this.hist.push([t, p]); while (this.hist.length && t - this.hist[0][0] > 120) this.hist.shift();
    if (this.held) { const o = this.w.e.get(this.held); if (!o) { this.held = null; return; } this.off = mul(this.off, 0.85); o.p = add(p, this.off); o.p[1] = Math.max(o.r, o.p[1]); o.v = [0, 0, 0]; o.sleep = 0; return; }
    let best = null, bd = Infinity; for (const o of this.w.e.values()) { if (!o.grabbable || o.held) continue; const d = dist(o.p, p) - o.r - (o.id === this.target ? 0.03 : 0); if (d < bd) { bd = d; best = o.id; } }
    const next = bd < this.reach ? best : null; if (next !== this.target) { this.target = next; if (next) this.w.emit("target", this.side, next); }
  }
  /** @returns {string|null} */
  grab() { if (this.held || !this.target || !this.hist.length) return null; const o = this.w.e.get(this.target); if (!o || o.held) return null; o.held = this.side; this.held = o.id; this.off = sub(o.p, this.hist[this.hist.length - 1][1]); this.w.emit("grab", this.side, o.id); return o.id; }
  /** A lost hand drops the object gently; only a real release throws. @param {boolean} [cancelled] */
  release(cancelled = false) {
    const o = this.held ? this.w.e.get(this.held) : null; this.held = null; if (!o) return; o.held = null; o.sleep = 0; const a = this.hist[0], b = this.hist[this.hist.length - 1], dt = a && b ? (b[0] - a[0]) / 1000 : 0;
    o.v = cancelled || dt < 0.03 ? [0, 0, 0] : mul(sub(b[1], a[1]), 1 / dt); const s = len(o.v); if (s > 7) o.v = mul(o.v, 7 / s); this.w.emit(cancelled ? "drop" : "release", this.side, o.id, len(o.v));
  }
}
