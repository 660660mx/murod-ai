// manba.js: what makes the sounds. Steps, impacts, wind, leaves, rain, thunder, engines and voices, tied to the physics of the scene. No dependencies.
const { random, floor, min, max, sin, cos, exp, sqrt, log10, PI, hypot, abs } = Math, clamp = (x, a, b) => (x < a ? a : x > b ? b : x);
/** Endless loop without a click: silence from the encoder cut off, the end laid over the start */
export function halqaYasa(x, sr, s = .35) { let a = 0, b = x.length - 1; while (a < b && abs(x[a]) < 2e-4) a++; while (b > a && abs(x[b]) < 2e-4) b--; const n = min(floor(s * sr), floor((b - a) / 3)), L = b - a - n, y = new Float32Array(L + 4); for (let i = 0; i < L; i++) { let v = x[a + i]; if (i < n) { const t = i / n * PI / 2; v = v * sin(t) + x[a + L + i] * cos(t); } y[i] = v; } for (let i = 0; i < 4; i++) y[L + i] = y[i]; return y; }

/** Loudness of nature at the ear, dB SPL. v: wind m/s, R: rain mm/h */
export const shamolDB = (v) => (v < .8 ? 0 : 15 + 50 * log10(v)), bargDB = (v) => (v < 1 ? 0 : 15 + 37 * log10(v)), yomgirDB = (R) => (R <= .05 ? 0 : 36 + 16 * log10(max(R, .1)));

// Struck things ring in their own tones: [Hz, seconds to fade by 60 dB, strength], shov: share of dull noise, past: its low-pass Hz, db: loudness at 1 m when hit at 1 m/s
export const ZARBA = {
  basketbol: { t: [[82, .16, 1], [165, .10, .5], [610, .09, .35], [930, .06, .2]], shov: .25, past: 1800, ds: .03, db: 62 }, futbol: { t: [[95, .12, 1], [190, .08, .4], [420, .05, .2]], shov: .3, past: 1400, ds: .025, db: 64 }, tennis: { t: [[320, .05, 1], [780, .03, .4]], shov: .4, past: 3000, ds: .012, db: 58 }, stoltennis: { t: [[2150, .035, 1], [5900, .015, .4]], shov: .2, past: 9000, ds: .004, db: 50 },
  gisht: { t: [[1750, .05, .7], [3100, .035, .6], [4900, .02, .4], [260, .06, .5]], shov: .9, past: 6000, ds: .018, db: 80 }, yogochquti: { t: [[210, .16, 1], [540, .11, .7], [1120, .07, .45], [1950, .05, .25]], shov: .5, past: 3200, ds: .02, db: 78 }, karton: { t: [[88, .12, 1], [170, .08, .5]], shov: .9, past: 900, ds: .05, db: 64 }, kitob: { t: [[120, .08, 1], [330, .05, .4]], shov: .9, past: 2200, ds: .03, db: 64 },
  butilka: { t: [[390, .07, .8], [980, .05, .7], [1720, .04, .5], [2650, .03, .35]], shov: .6, past: 5200, ds: .02, db: 60 }, banka: { t: [[1310, .22, .8], [2740, .18, .7], [4350, .14, .5], [6120, .10, .3]], shov: .25, past: 8000, ds: .006, db: 66 }, shishaidish: { t: [[2120, .35, 1], [3380, .28, .7], [5230, .2, .45], [7900, .12, .2]], shov: .15, past: 9000, ds: .004, db: 68 }, temir: { t: [[690, .9, .8], [1870, .7, .8], [3660, .5, .5], [6050, .35, .3]], shov: .3, past: 7000, ds: .008, db: 82 }, tana: { t: [[62, .16, 1], [118, .10, .5]], shov: .8, past: 650, ds: .07, db: 68 }, olma: { t: [[190, .05, 1], [420, .03, .4]], shov: .7, past: 1600, ds: .02, db: 58 }, telefon: { t: [[1450, .04, .8], [3200, .03, .6]], shov: .6, past: 7000, ds: .008, db: 64 } };
/** One hit as samples. qattiq 0..1: harder hits sound brighter */
export function zarbaYasa(tur, sr, qattiq = .6) { const z = ZARBA[tur] ?? ZARBA.yogochquti, T = max(...z.t.map((x) => x[1])), n = floor(sr * min(1.4, T * 1.1 + .06)), y = new Float32Array(n); for (const [f, t, a] of z.t) { const w = 2 * PI * f * (.97 + random() * .06) / sr, d = exp(-6.9 / (t * sr)), ph = random() * .6, g = a * (.7 + random() * .6) * (f > 1000 ? .4 + qattiq : 1); let e = g; for (let i = 0; i < n; i++) { y[i] += e * sin(w * i + ph) * (1 - exp(-i / (sr * .0006))); e *= d; } } let l = 0, l2 = 0; const c = 1 - exp(-2 * PI * z.past * (.6 + .8 * qattiq) / sr), dn = exp(-6.9 / (z.ds * 3 * sr)); let e = z.shov * 1.6; for (let i = 0; i < n; i++) { l += (random() * 2 - 1 - l) * c; l2 += (l - l2) * c; y[i] += l2 * e; e *= dn; } let m = 0; for (const v of y) m = max(m, abs(v)); for (let i = 0; i < n; i++) y[i] /= m; return y; }

/** Sounds of things that hit each other. Feed it from the physics engine: urildi(name, place, speed at contact) */
export class Zarbalar {
  constructor(O) { this.O = O; this.son = new Map(); this.t = new Map(); }
  urildi(tur, p, v, kalit = tur) { const O = this.O; if (!O.tayyor || v < .25) return null; const h = performance.now(); if (h - (this.t.get(kalit) ?? -1e9) < 55) return null; this.t.set(kalit, h); const q = clamp(v / 6, 0, 1), z = ZARBA[tur] ? tur : "yogochquti", i = floor(random() * 3), nom = `z_${z}_${q > .45 ? 1 : 0}${i}`; if (!this.son.has(nom)) { O.qosh(nom, zarbaYasa(z, O.ctx.sampleRate, q > .45 ? .9 : .3), O.ctx.sampleRate, { tur: "voqea", db: ZARBA[z].db }); this.son.set(nom, 1); } return O.tovush(nom, { p: [...p], db: ZARBA[z].db + 26 * log10(clamp(v, .25, 15)), tezlik: .94 + random() * .12, halqa: false }); }
}

/** Steps: the moment and the place come from the animation (Jonli.update returns 1 or 2 when a foot lands) */
export const YUZA = { tosh: "qadam_tosh", asfalt: "qadam_asfalt", shagal: "qadam_shagal", barg: "qadam_barg", ot: "qadam_barg", qor: "qadam_qor", yogoch: "qadam_yogoch", hol: "qadam_hol", gilam: "qadam_gilam", tuproq: "qadam_shagal" };
export function qadam(O, p, yuza = "tosh", v = 1.3, vazn = 75) { const n = YUZA[yuza] ?? "qadam_tosh", b = O.buf[n]; if (!b) return null; return O.tovush(n, { p: [...p], db: b.db + 22 * log10(clamp(v / 1.3, .4, 5)) + 8 * log10(vazn / 75) + (yuza === "ot" ? -8 : yuza === "tuproq" ? -8 : 0) + (random() - .5) * 3, halqa: false }); }

/** The sound of weather, all around and tied to the same Muhit as the picture. Call yangila(dt, muhit) every frame */
export class Tabiat {
  /** daraxt: places of trees [[x, y, z]...], qush: may birds sing here */
  constructor(O, { daraxt = [], qush = true, tomlar = [] } = {}) { this.O = O; this.d = daraxt; this.q = qush; this.h = {}; this.tq = 2; this.tch = 0; this.kutish = []; this.t = 0; }
  fon(nom, i, db, p, o = {}) { const k = nom + i; let h = this.h[k]; if (db < 8) { if (h) { h.toxta(1.5); delete this.h[k]; } return; } if (!h || h.tugadi) { h = this.h[k] = this.O.tovush(nom, { p: [...p], db, halqa: true, kirish: 1.2, fon: true, muhim: true, r: 1.5, tezlik: .92 + random() * .16, ...o }); } h.db = db; h.p = p; }
  yangila(dt, M) {
    const O = this.O; this.t += dt; if (!O.tayyor) return; const c = O.p, w = M.shamol(c[0], c[1], c[2], [0, 0, 0]), v = hypot(w[0], w[2]), R = M.qorli ? 0 : M.yogin, oy = M.oy + 1, a = 2 * PI / 3;
    // wind is heard where it meets the ears and edges: on the windward side; four rain fields and tree crowns surround the listener
    const u = v || 1; for (const i of [0, 1]) { const s = i ? -1 : 1; this.fon("shamol", i, shamolDB(v) - 3 + 10 * log10(1), [c[0] - w[0] / u * 1.6 + s * w[2] / u * 1.4, c[1] + .2, c[2] - w[2] / u * 1.6 - s * w[0] / u * 1.4]); } const n = O.telefon ? 3 : 4; for (let i = 0; i < n; i++) { const q = i * 2 * PI / n + .5; this.fon(R > 3 ? "yomgir" : "yomgirmayin", i, yomgirDB(R) - 10 * log10(n) + 12, [c[0] + sin(q) * 4, c[1] - 1, c[2] + cos(q) * 4]); }
    const bor = oy >= 4 && oy <= 10 ? 1 : oy === 3 || oy === 11 ? .4 : 0, T = this.d.map((p) => [hypot(p[0] - c[0], p[1] - c[1], p[2] - c[2]), p]).sort((x, y) => x[0] - y[0]).slice(0, O.telefon ? 2 : 3); T.forEach(([D, p], i) => { const q = M.shamol(p[0], p[1], p[2], w), z = hypot(q[0], q[2]); this.fon("barglar", i, bor ? bargDB(z) + 20 * log10(3) + 10 * log10(bor) : 0, p, { r: 2 }); });
    if (this.q) { const kun = M.quyosh.balandlik > -4, tong = M.quyosh.balandlik < 14, ok = kun && R < 1 && v < 11 && M.harorat > -8; if ((this.tq -= dt * (ok ? (tong ? 2.2 : 1) * (oy >= 3 && oy <= 7 ? 1.6 : .6) : 0)) < 0) { this.tq = 2.5 + random() * 9; const D = T[floor(random() * T.length)], p = D ? [D[1][0] + (random() - .5) * 3, D[1][1] + random() * 1.5, D[1][2] + (random() - .5) * 3] : [c[0] + (random() - .5) * 40, 7, c[2] + (random() - .5) * 40]; const qarga = (oy >= 10 || oy <= 3) && random() < .75; O.tovush(qarga ? "qarga" : "qush", { p, halqa: false, tezlik: qarga ? .92 + random() * .16 : .9 + random() * .3, db: qarga ? 80 : 74 }); }
      const tun = M.quyosh.balandlik < -3 && oy >= 5 && oy <= 10 && M.harorat > 12 && R < .3; for (const i of [0, 1]) this.fon("chigirtka", i, tun ? 50 : 0, [c[0] + (i ? 9 : -6), .1, c[2] + (i ? 5 : -10)]); }
    for (const k of this.kutish) k.t -= dt; for (const k of this.kutish.filter((x) => x.t <= 0)) O.tovush("momaqaldiroq", { p: k.p, db: 119, halqa: false, tezlik: k.s, r: 30, naqsh: "hamma" }); this.kutish = this.kutish.filter((x) => x.t > 0);
  }
  /** Lightning at p: flash now, thunder after distance / 340 m/s. Near: sharp crack; far: long rumble. Returns the delay in seconds */
  chaqmoq(p) { const c = this.O.p, D = hypot(p[0] - c[0], p[1] - c[1], p[2] - c[2]), t = D / 340, k = min(1, 380 / D); this.kutish.push({ t: max(0, t - D * k / 340), p: c.map((v, i) => v + (p[i] - v) * k), s: clamp(1.12 - D / 9000, .6, 1.12) }); return t; }
}
/** Car or motor: pitch follows the engine, tyres follow the road speed */
export class MashinaOvozi { constructor(O, { p = [0, .5, 0], ichki = false } = {}) { this.O = O; this.e = O.tovush("dvigatel", { p: [...p], halqa: true, muhim: ichki, db: 66 }); this.s = O.tovush("shamol", { p: [...p], halqa: true, db: 20, tezlik: 1.7 }); }
  /** p place, yon direction, v m/s, aylanish: engine turns per minute, gaz 0..1, hol: wet road */
  yangila(p, yon, v, aylanish = 800 + v * 90, gaz = .3, hol = 0) { this.e.p = [...p]; this.e.yon = yon; this.e.tezlik = clamp(aylanish / 1500, .5, 3.4); this.e.db = 64 + 14 * gaz + 6 * log10(max(1, aylanish / 900)); this.s.p = [p[0], .15, p[2]]; this.s.db = v < 1 ? 5 : 30 + 30 * log10(v) + 6 * hol; this.s.tezlik = clamp(1.3 + v * .03, 1, 2.6); }
  toxta() { this.e.toxta(.3); this.s.toxta(.3); } }
