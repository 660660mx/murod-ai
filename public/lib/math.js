// @ts-check
/** @typedef {[number,number,number]} V3 */
export const clamp = (/** @type {number} */ x, lo = 0, hi = 1) => (x < lo ? lo : x > hi ? hi : x);
export const lerp = (/** @type {number} */ a, /** @type {number} */ b, /** @type {number} */ t) => a + (b - a) * t;
/** @param {ArrayLike<number>} a @param {ArrayLike<number>} b @returns {V3} */
export const sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
/** @param {ArrayLike<number>} a @param {ArrayLike<number>} b @returns {V3} */
export const add = (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]];
/** @param {ArrayLike<number>} a @param {number} s @returns {V3} */
export const mul = (a, s) => [a[0] * s, a[1] * s, a[2] * s];
/** @param {ArrayLike<number>} a @param {ArrayLike<number>} b */
export const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
/** @param {ArrayLike<number>} a @param {ArrayLike<number>} b @returns {V3} */
export const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
/** @param {ArrayLike<number>} a */
export const len = (a) => Math.hypot(a[0], a[1], a[2]);
/** @param {ArrayLike<number>} a @param {ArrayLike<number>} b */
export const dist = (a, b) => Math.hypot(a[0] - b[0], a[1] - b[1], a[2] - b[2]);
/** @param {ArrayLike<number>} a @param {V3} [fallback] @returns {V3} */
export const norm = (a, fallback = [0, 0, 0]) => { const l = len(a); return l > 1e-9 ? [a[0] / l, a[1] / l, a[2] / l] : fallback; };
/** @param {ArrayLike<number>} a @param {ArrayLike<number>} b @param {number} t @returns {V3} */
export const mix = (a, b, t) => [lerp(a[0], b[0], t), lerp(a[1], b[1], t), lerp(a[2], b[2], t)];
/** @param {number[]} xs @param {number} q */
export const quantile = (xs, q) => { if (!xs.length) return 0; const s = [...xs].sort((a, b) => a - b); return s[Math.min(s.length - 1, Math.floor(q * s.length))]; };
