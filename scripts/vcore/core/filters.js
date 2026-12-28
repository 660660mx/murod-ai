// @ts-check
// One Euro: strong smoothing at rest, little lag in fast motion.
const alpha = (/** @type {number} */ cutoff, /** @type {number} */ dt) => { const r = 2 * Math.PI * cutoff * dt; return r / (r + 1); };
export class OneEuro {
  x = NaN; raw = NaN; dx = 0; t = 0;
  /** @param {{minCutoff?:number,beta?:number,dCutoff?:number}} [o] */
  constructor(o = {}) { this.minCutoff = o.minCutoff ?? 1.5; this.beta = o.beta ?? 8; this.dCutoff = o.dCutoff ?? 1; this.reset(); }
  reset() { this.x = NaN; this.raw = NaN; this.dx = 0; this.t = 0; }
  /** @param {number} v @param {number} t seconds */
  next(v, t) {
    if (!Number.isFinite(v)) return this.x;
    if (Number.isNaN(this.x)) { this.x = this.raw = v; this.t = t; return v; }
    const dt = t - this.t; if (dt <= 0) return this.x;
    this.dx += alpha(this.dCutoff, dt) * ((v - this.raw) / dt - this.dx);
    this.x += alpha(this.minCutoff + this.beta * Math.abs(this.dx), dt) * (v - this.x);
    this.raw = v; this.t = t; return this.x;
  }
}

// Filters a whole landmark set with ONE speed estimate, so fingers of a moving hand
// do not lag by different amounts and distort the hand.
export class PointSetFilter {
  x = /** @type {number[][]|null} */ (null); raw = /** @type {number[][]|null} */ (null); speed = 0; t = 0; mean = [0, 0];
  /** @param {{minCutoff?:number,beta?:number,dCutoff?:number,zScale?:number}} [o] */
  constructor(o = {}) { this.minCutoff = o.minCutoff ?? 1.5; this.beta = o.beta ?? 8; this.dCutoff = o.dCutoff ?? 2; this.zScale = o.zScale ?? 0.5; this.reset(); }
  reset() { this.x = null; this.raw = null; this.speed = 0; this.t = 0; this.mean = [0, 0]; }
  /** @param {ArrayLike<number>[]} pts @param {number} t seconds @returns {number[][]} */
  next(pts, t) {
    if (!this.x || !this.raw || this.x.length !== pts.length) { this.x = pts.map((p) => [p[0], p[1], p[2]]); this.raw = this.x.map((p) => [...p]); this.t = t; this.speed = 0; return this.x; }
    const dt = t - this.t; if (dt <= 0) return this.x;
    let mx = 0, my = 0; for (let i = 0; i < pts.length; i++) { mx += pts[i][0] - this.raw[i][0]; my += pts[i][1] - this.raw[i][1]; }
    // Rigid motion of the set, plus each point's own motion on top of it.
    this.mean[0] += alpha(this.dCutoff, dt) * (mx / pts.length / dt - this.mean[0]); this.mean[1] += alpha(this.dCutoff, dt) * (my / pts.length / dt - this.mean[1]);
    this.speed = Math.hypot(this.mean[0], this.mean[1]);
    const out = this.x.map((x, i) => {
      const p = pts[i], r = /** @type {number[][]} */ (this.raw)[i], own = Math.hypot(p[0] - r[0] - mx / pts.length, p[1] - r[1] - my / pts.length) / dt;
      const c = this.minCutoff + this.beta * Math.max(this.speed, own * 0.5), a = alpha(c, dt), az = alpha(c * this.zScale, dt);
      return [x[0] + a * (p[0] - x[0]), x[1] + a * (p[1] - x[1]), x[2] + az * (p[2] - x[2])];
    });
    this.x = out; this.raw = pts.map((p) => [p[0], p[1], p[2]]); this.t = t; return out;
  }
}

// Constant-velocity Kalman filter for one axis. Gives a velocity and an honest uncertainty that grows with time.
export class Kalman1 {
  x = 0; v = 0; p = [1, 0, 1]; t = NaN;
  /** @param {{accel?:number,noise?:number}} [o] accel: expected acceleration (units/s²); noise: measurement sigma */
  constructor(o = {}) { this.q = (o.accel ?? 8) ** 2; this.r = (o.noise ?? 0.004) ** 2; this.reset(); }
  reset() { this.x = 0; this.v = 0; this.p = [1, 0, 1]; this.t = NaN; }
  /** @param {number} z @param {number} t seconds */
  update(z, t) {
    if (Number.isNaN(this.t)) { this.x = z; this.v = 0; this.p = [this.r, 0, 4]; this.t = t; return; }
    const dt = t - this.t; if (dt <= 0) return;
    const [a, b, c] = this.p, q = this.q, d2 = dt * dt;
    const pa = a + 2 * dt * b + d2 * c + (q * d2 * d2) / 4, pb = b + dt * c + (q * d2 * dt) / 2, pc = c + q * d2;
    const px = this.x + this.v * dt, k = pa / (pa + this.r), g = pb / (pa + this.r), e = z - px;
    this.x = px + k * e; this.v += g * e; this.p = [(1 - k) * pa, (1 - k) * pb, pc - g * pb]; this.t = t;
  }
  /** @param {number} t seconds @returns {{x:number, sigma:number}} */
  predict(t) { const dt = Math.max(0, t - this.t), [a, b, c] = this.p, d2 = dt * dt; return { x: this.x + this.v * dt, sigma: Math.sqrt(Math.max(0, a + 2 * dt * b + d2 * c + (this.q * d2 * d2) / 4)) }; }
}

// Smooth follower with limited speed and acceleration. For cameras and navigation, not for hands (it adds lag on purpose).
export class SlewLimiter {
  constructor(maxV = 3, maxA = 12, omega = 6) { this.maxV = maxV; this.maxA = maxA; this.omega = omega; this.goal = 0; this.x = 0; this.v = 0; }
  /** @param {number} target @param {number} dt */
  step(target, dt) {
    const c = (/** @type {number} */ x, /** @type {number} */ m) => Math.max(-m, Math.min(m, x)), n = Math.max(1, Math.ceil(dt * 120)), h = dt / n;
    for (let i = 0; i < n; i++) { this.goal += c(target - this.goal, this.maxV * h); this.v += c(this.omega * this.omega * (this.goal - this.x) - 2 * this.omega * this.v, this.maxA) * h; this.x += this.v * h; } return this.x;
  }
}
