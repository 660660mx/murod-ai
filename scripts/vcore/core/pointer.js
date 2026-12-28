// @ts-check
import { clamp } from "./math.js";
// Hand position -> screen cursor. Freezes while a pinch closes, so the click lands where the user aimed.
export class Pointer {
  frozen = /** @type {number[]|null} */ (null); target = /** @type {string|null} */ (null); hist = /** @type {number[][]} */ ([]);
  /** @param {{zone:{x:number,y:number,w:number,h:number},breakaway:number,snap:number}} o */
  constructor(o) { this.o = o; this.x = 0.5; this.y = 0.5; this.frozen = null; this.dragging = false; this.target = null; this.off = [0, 0]; this.seen = false; this.hist = []; }
  /** @param {number[]} anchor isotropic image coords @param {number} aspect @param {boolean} mirror */
  map(anchor, aspect, mirror) { const z = this.o.zone, nx = anchor[0] / aspect, x = ((mirror ? 1 - nx : nx) - z.x) / z.w; return [clamp(x), clamp((anchor[1] - z.y) / z.h)]; }
  /** @param {number[]} p mapped point @param {number} pinch 0..1 @param {boolean} down @param {number} t */
  update(p, pinch, down, t) {
    this.seen = true; this.hist.push([t, p[0], p[1], pinch]); while (this.hist.length && t - this.hist[0][0] > 150) this.hist.shift();
    const closing = pinch - this.hist[0][3] > 0.2;
    if (!this.frozen && (closing || down) && !this.dragging) { const h = this.hist.find((q) => t - q[0] <= 100) ?? this.hist[0]; this.frozen = closing ? [h[1], h[2]] : [p[0], p[1]]; }
    if (this.frozen) {
      const far = Math.hypot(p[0] - this.frozen[0], p[1] - this.frozen[1]) > this.o.breakaway;
      if (down && far) { this.off = [this.frozen[0] - p[0], this.frozen[1] - p[1]]; this.frozen = null; this.dragging = true; } else if (!down && (far || !closing)) { this.frozen = null; }
    }
    if (!down) this.dragging = false;
    if (!this.dragging) { this.off[0] *= 0.8; this.off[1] *= 0.8; }
    const q = this.frozen ?? [clamp(p[0] + this.off[0]), clamp(p[1] + this.off[1])]; this.x = q[0]; this.y = q[1]; return this;
  }
  /** Pulls the choice to the nearest control; leaving costs more than entering, so it does not flicker.
   * @param {{id:string,x:number,y:number,w:number,h:number}[]} targets normalized rects */
  pick(targets) {
    let best = null, bd = Infinity;
    for (const r of targets) { const dx = Math.max(r.x - this.x, 0, this.x - r.x - r.w), dy = Math.max(r.y - this.y, 0, this.y - r.y - r.h), d = Math.hypot(dx, dy) - (r.id === this.target ? this.o.snap * 0.5 : 0); if (d < bd) { bd = d; best = r.id; } }
    this.target = bd <= this.o.snap ? best : null; return this.target;
  }
}
