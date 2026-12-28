// @ts-check
// One gate for everything that can act. Order: stop > cancel > explicit > gesture > context > prediction.
export const SOURCES = /** @type {const} */ (["prediction", "context", "gesture", "voice", "explicit"]);
/** @typedef {{source:typeof SOURCES[number],action:string,consequential?:boolean,confidence?:number}} Command */
export class Authority {
  pending = /** @type {{action:string,until:number}|null} */ (null); log = /** @type {{t:number,what:string,ok:boolean,why:string}[]} */ ([]);
  /** @param {{confirmMs?:number}} [o] */
  constructor(o = {}) { this.mode = /** @type {"run"|"paused"|"stopped"} */ ("run"); this.locked = false; this.confirmMs = o.confirmMs ?? 4000; this.pending = null; this.log = []; }
  stop(/** @type {number} */ t) { this.mode = "stopped"; this.pending = null; this.note(t, "STOP", true, "emergency stop"); }
  pause(/** @type {number} */ t) { if (this.mode === "run") { this.mode = "paused"; this.note(t, "pause", true, ""); } }
  /** Only a real touch, key or voice of the user may resume; a gesture seen by the camera may not.
   * @param {"explicit"|"gesture"} by @param {number} t */
  resume(by, t) { if (by !== "explicit") return this.note(t, "resume", false, "needs touch or key"); this.mode = "run"; return this.note(t, "resume", true, ""); }
  /** @param {Command} c @param {number} t */
  ask(c, t) {
    if (this.mode !== "run") return this.note(t, c.action, false, this.mode);
    if (this.locked && c.source !== "explicit") return this.note(t, c.action, false, "interaction lock");
    if (c.source === "prediction") return this.note(t, c.action, false, "a prediction may prepare, never act");
    if (c.source === "context" && (c.consequential || (c.confidence ?? 0) < 0.9)) return this.note(t, c.action, false, "context is not enough");
    if (c.consequential) {
      if (this.pending && this.pending.action === c.action && t <= this.pending.until && t > this.pending.until - this.confirmMs + 400) { this.pending = null; return this.note(t, c.action, true, "confirmed"); }
      this.pending = { action: c.action, until: t + this.confirmMs }; return this.note(t, c.action, false, "confirm again");
    }
    return this.note(t, c.action, true, "");
  }
  cancel() { this.pending = null; }
  /** @param {number} t @param {string} what @param {boolean} ok @param {string} why */
  note(t, what, ok, why) { const r = { t, what, ok, why }; this.log.push(r); if (this.log.length > 200) this.log.shift(); return r; }
}
