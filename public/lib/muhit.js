// muhit.js: one weather and one sun for the whole scene. No dependencies, no engine. Everything that sways, casts a shadow, gets wet or freezes asks here.
// Axes: x east, y up, z south (north is -z). Metres, seconds, m/s, degrees C, mm/h. Plain ASCII names, so a page without a charset still runs it.
const { sin, cos, tan, asin, acos, atan2, sqrt, exp, log, min, max, abs, floor, hypot, PI } = Math, R = PI / 180;
const clamp = (x, a = 0, b = 1) => (x < a ? a : x > b ? b : x), lerp = (a, b, t) => a + (b - a) * t, smooth = (a, b, x) => { x = clamp((x - a) / (b - a)); return x * x * (3 - 2 * x); };
const h1 = (n) => { let h = Math.imul(n | 0, 374761393) ^ 0x5bd1e995; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };
const n1 = (x, s) => { const i = floor(x), f = x - i, u = f * f * (3 - 2 * f); return (lerp(h1(i + s * 7919), h1(i + 1 + s * 7919), u) - .5) * 2; };
const n2 = (x, y, s) => { const j = floor(y), f = y - j, u = f * f * (3 - 2 * f); return lerp(n1(x, s + j * 131), n1(x, s + j * 131 + 131), u); };

/** Sun position (NOAA method). kun: day of year, soat: local clock hours. Error below about 0.3 degrees. */
export function quyoshOrni(kun, soat, lat, lon, tz) {
  const g = (2 * PI / 365) * (kun - 1 + (soat - 12) / 24), eq = 229.18 * (.000075 + .001868 * cos(g) - .032077 * sin(g) - .014615 * cos(2 * g) - .040849 * sin(2 * g)), d = .006918 - .399912 * cos(g) + .070257 * sin(g) - .006758 * cos(2 * g) + .000907 * sin(2 * g) - .002697 * cos(3 * g) + .00148 * sin(3 * g);
  const ha = ((soat * 60 + eq + 4 * lon - 60 * tz) / 4 - 180) * R, p = lat * R, s = sin(p) * sin(d) + cos(p) * cos(d) * cos(ha), h = asin(clamp(s, -1, 1)), az = atan2(sin(ha), cos(ha) * sin(p) - tan(d) * cos(p)) + PI; // from north, clockwise
  return { balandlik: h / R, azimut: ((az / R) % 360 + 360) % 360, yon: [sin(az) * cos(h), sin(h), -cos(az) * cos(h)] };
}
export function kunChiqish(kun, lat, lon, tz) { const f = (a, b, up) => { for (let i = 0; i < 40; i++) { const m = (a + b) / 2; (quyoshOrni(kun, m, lat, lon, tz).balandlik > -.83) === up ? (b = m) : (a = m); } return (a + b) / 2; }; const n = 12 + tz - lon / 15; return [f(n - 12, n, true), f(n, n + 12, false)]; }

/* ---- air and water ---- */
/** Saturation vapour pressure, hPa (Magnus). */
export const toyingan = (t) => 6.112 * exp((17.62 * t) / (243.12 + t));
/** Is breath visible? Warm wet breath (34 C, 95 %) mixes with outside air; where the mixture is over-saturated, droplets appear. 0 none .. 1 thick. */
export function nafasBugi(t, namlik) { let b = 0; const e0 = .95 * toyingan(34), e1 = (namlik / 100) * toyingan(t); for (let k = .05; k < 1; k += .05) b = max(b, lerp(e1, e0, k) - toyingan(lerp(t, 34, k))); return clamp(b / 5); }
/** Terminal speed of a raindrop, mm to m/s (Atlas). */
export const tomchiTezligi = (d) => max(.5, 9.65 - 10.3 * exp(-.6 * d));
export const TUSHISH = { yomgir: 6.5, jala: 8.2, shivalama: 2.2, qor: 1.1, bargxazon: 1.5, patga: .3 }; // m/s
/** Wind force on a thing, newtons. CdA: standing adult about 0.7 m2, cyclist 0.5, 1 m2 board 1.2. */
export const shamolKuchi = (v, CdA) => .5 * 1.225 * CdA * v * abs(v);
/** How far a standing person must lean into the wind, radians. 10 m/s: 3 degrees, 20 m/s: 13 degrees. */
export const odamOgishi = (v, massa = 75, CdA = .7) => atan2(shamolKuchi(v, CdA), massa * 9.81);
/** Water surface: mean square slope for a wind speed (Cox and Munk 1954). Use sqrt(value) as roughness of far water. */
export const suvNishabi = (v) => .003 + .00512 * v;
export const BOFORT = [[.3, "tutun tik koʻtariladi"], [1.6, "tutun ogʻadi, barg qimirlamaydi"], [3.4, "yuzga seziladi, barg shitirlaydi"], [5.5, "mayda shox va bayroq tinmay tebranadi"], [8, "chang va qogʻoz uchadi, shoxcha egiladi"], [10.8, "yosh daraxt chayqaladi"], [13.9, "katta shox chayqaladi, soyabon ushlash qiyin"], [17.2, "butun daraxt chayqaladi, yurish qiyin"], [20.8, "shoxcha sinadi, odam engashib yuradi"], [99, "boʻron, narsalar uchadi"]].map(([v, t]) => ({ v, t }));

// Day low and high through the year, approximate climate of Tashkent. Pass tmin and tmax for another place or for today's real forecast.
const TOSHKENT = [[-2, 7], [0, 10], [5, 16], [10, 23], [15, 29], [19, 34], [21, 36], [19, 35], [13, 29], [8, 22], [3, 14], [0, 8]];

export class Muhit {
  constructor({ lat = 41.31, lon = 69.24, tz = 5, sana = new Date(), soat = 10, tmin = null, tmax = null, shahar = true, urug = 7, tezlashtirish = 1 } = {}) {
    Object.assign(this, { lat, lon, tz, soat, tmin, tmax, urug, tezlashtirish }); this.sanaQoy(sana); this.z0 = shahar ? .8 : .03; this.t = 0; this.bulut = .15; this.yogin = 0; this.tuman = 0; this.hol = 0; this.kolmak = 0; this.qor = 0; this.siljish = null; // siljish: fixed air temperature, C
    this.sh = { yon: 315, v: 3, zarb: .22 }; this.W = [0, 0, 0]; this.yangila(0);
  }
  sanaQoy(d) { this.oy = d.getMonth(); this.kun = floor((Date.UTC(d.getFullYear(), d.getMonth(), d.getDate()) - Date.UTC(d.getFullYear(), 0, 0)) / 864e5); [this.chiqish, this.botish] = kunChiqish(this.kun, this.lat, this.lon, this.tz); }
  /** yon: compass degrees the wind comes FROM (0 north, 90 east), v: m/s at 10 m over open ground, zarb: gustiness 0..0.4 */
  shamolQoy(yon, v, zarb = .22) { this.sh = { yon, v, zarb }; }
  /** Wind at a place and time. Gusts are carried along by the wind itself, so a wave of moving leaves runs down the street. */
  shamol(x = 0, y = 2, z = 0, o = this.W, t = this.t) {
    const { yon, v, zarb } = this.sh, a = (yon + 180 + 9 * n1(t / 47, 3) * (v > .2 ? 1 : 0)) * R, dx = sin(a), dz = -cos(a), prof = clamp(log(max(y, this.z0 * 1.5) / this.z0) / log(10 / .03), .08, 1.6) * (this.z0 > .3 ? 1.75 : 1), U = v * prof;
    const s = x * dx + z * dz - max(v, .4) * t, c = x * dz - z * dx, S = this.urug, g = n2(s / 55, c / 40, S) * .62 + n2(s / 17, c / 13, S + 11) * .42 + n2(s / 5, c / 5, S + 23) * .24, q = n2(s / 21, c / 13, S + 37) * .55 + n2(s / 6, c / 5, S + 41) * .3, k = zarb * 2.55, u = max(0, U * (1 + g * k)), w = U * q * k * .75;
    o[0] = dx * u + dz * w; o[1] = U * n2(s / 9, c / 7, S + 53) * k * .35; o[2] = dz * u - dx * w; return o;
  }
  yangila(dt) {
    this.t += dt; const h = (dt * this.tezlashtirish) / 3600; this.soat = (this.soat + h + 24) % 24; const q = (this.quyosh = quyoshOrni(this.kun, this.soat, this.lat, this.lon, this.tz)), e = q.balandlik, sh = sin(e * R), c = this.bulut;
    // Sunlight: thicker air near the horizon removes blue first
    const m = e > -1 ? 1 / (max(sh, .012) + .15 * Math.pow(max(e, -1) + 3.885, -1.253)) : 60, ochiq = e > -.8 ? 1 : 0, toza = 1 - smooth(.35, .95, c); q.rang = [.052, .112, .265].map((b) => exp(-b * m)); q.lyuks = ochiq * 128e3 * exp(-.21 * m) * toza * smooth(-.8, 1.5, e); q.osmonLyuks = e > -8 ? (800 + 15500 * sqrt(max(0, sh))) * lerp(1, 1.5, sin(c * PI)) * (1 - .55 * smooth(.7, 1, c)) * smooth(-8, 2, e) + .3 : .3;
    q.soyaKuchi = clamp((q.lyuks * max(sh, 0)) / (q.lyuks * max(sh, 0) + q.osmonLyuks)); /* how dark a shadow is: share of light it takes away */ q.yarimSoya = .0093 + .05 * smooth(.2, .6, c); // width of the soft edge per metre between object and shadow
    // Air temperature: lowest at sunrise, highest about three hours after noon
    const [lo, hi] = [this.tmin ?? TOSHKENT[this.oy][0], this.tmax ?? TOSHKENT[this.oy][1]], up = this.chiqish, pk = 15.2, s = this.soat, f = s >= up && s <= pk ? (1 - cos(PI * (s - up) / (pk - up))) / 2 : (1 + cos(PI * (s > pk ? s - pk : s + 24 - pk) / (24 - pk + up))) / 2, am = 1 - .55 * c, T0 = lerp(lo + (hi - lo) * (1 - am) * .5, hi - (hi - lo) * (1 - am) * .6, f) - min(4, this.yogin * .8);
    this.harorat = this.siljish ?? T0; const td = min(this.harorat - .3, lo - 1 + 6 * clamp(this.yogin) + 3 * c); this.namlik = clamp(100 * toyingan(this.siljish != null ? this.harorat - (T0 - td) * .8 : td) / toyingan(this.harorat), 12, 100); if (this.yogin > .1) this.namlik = max(this.namlik, 88);
    const qizdir = (q.lyuks / 1e5) * max(sh, 0); this.yer = this.harorat + 26 * qizdir * (1 - .75 * this.hol) - 3 * (1 - c) * smooth(3, -6, e); this.qorli = this.harorat < 1.2;
    // Water on the ground, mm. Dries by heat, dry air and wind (Dalton's law with Penman's numbers)
    const v2 = this.sh.v * .7, mm = (p) => p * .75006, quri = max(0, .35 * (.5 + .54 * v2) * (mm(toyingan(this.yer)) - mm(toyingan(this.harorat)) * this.namlik / 100)) / 24, yom = this.qorli ? 0 : this.yogin; this.suv = clamp((this.suv ?? 0) + (yom - quri - max(0, (this.suv ?? 0) - 1.2) * 2.2) * h, 0, 8); this.hol = smooth(0, .35, this.suv); this.kolmak = smooth(.5, 2.4, this.suv);
    if (this.qorli) this.qor += this.yogin * h * 9; else { const er = min(this.qor, (4.2 * (this.harorat - .5) / 24 + yom * .06 + qizdir * .9) * h * 7); this.qor -= er; this.suv += er / 9; } this.qor = max(0, this.qor * (1 - .012 * h)); // snow depth, mm
    this.bug = nafasBugi(this.harorat, this.namlik); this.jimir = smooth(9, 24, this.yer - this.harorat) * smooth(20, 32, this.harorat) * (1 - smooth(4, 9, this.sh.v)); this.koz = 1 - this.tuman; this.korinish = lerp(lerp(28e3, 9e3, c), 120, Math.pow(this.tuman, .35)) / (1 + this.yogin * (this.qorli ? 2.2 : .35)); return this;
  }
  /** Direction and speed of falling rain or snow at a place: gravity against air, pushed by the wind. */
  yogishYoni(x, y, z, tur = this.qorli ? "qor" : this.yogin > 8 ? "jala" : "yomgir") { const w = this.shamol(x, y, z); return [w[0], -TUSHISH[tur] + w[1], w[2]]; }
  /** What people do about it: 0..1 values to feed the figure and to choose clothes. */
  odam(v = 0) { const w = this.sh.v * .55, T = this.harorat, his = T < 10 && w > 1.3 ? 13.12 + .6215 * T - 11.37 * Math.pow(w * 3.6, .16) + .3965 * T * Math.pow(w * 3.6, .16) : T + (T > 26 ? (this.namlik - 40) * .06 + 4 * (this.quyosh.lyuks / 1e5) : 0); return { his, titrash: smooth(-2, -16, his) * (1 - smooth(1, 3, v)), sovuq: smooth(8, -8, his), ter: smooth(27, 40, his + v * 3.2), qisiq: max(smooth(4e4, 1e5, this.quyosh.lyuks) * .55, smooth(7, 14, this.sh.v) * .6), kiyim: his > 24 ? "yengil" : his > 14 ? "koylak" : his > 5 ? "kurtka" : "qalin palto", yurish: 1 + .12 * smooth(6, -6, his) + .22 * clamp(this.yogin / 4) - .12 * smooth(30, 40, his) }; }
}

/** Cloth: flag, scarf, curtain, awning, skirt edge. Real weight per square metre, air pushes every small triangle by its angle to the wind. */
export class Mato {
  /** ustun x qator points, en x boy metres. joy(u, v) gives the start place, mahkam(i, j) tells which points are held. ogirlik: kg/m2 (silk .06, flag .11, cotton .2, wool .4, canvas .6) */
  constructor({ ustun = 16, qator = 10, en = 1.5, boy = 1, joy, mahkam = (i) => i === 0, ogirlik = .15, qattiq = .15, takror = 2 }) {
    const n = ustun * qator; Object.assign(this, { ustun, qator, n, ogirlik }); this.x = new Float32Array(n * 3); this.o = new Float32Array(n * 3); this.nor = new Float32Array(n * 3); this.uv = new Float32Array(n * 2); this.h = new Uint8Array(n); const I = [], id = (i, j) => j * ustun + i, C = (this.C = []);
    for (let j = 0; j < qator; j++) for (let i = 0; i < ustun; i++) { const k = id(i, j), u = i / (ustun - 1), v = j / (qator - 1); this.x.set(joy(u, v), k * 3); this.uv.set([u, 1 - v], k * 2); this.h[k] = mahkam(i, j) ? 1 : 0; if (i < ustun - 1 && j < qator - 1) I.push(k, k + ustun, k + 1, k + 1, k + ustun, k + ustun + 1); }
    const dx = en / (ustun - 1), dy = boy / (qator - 1), ad = (i, j, a, b, l, s) => { if (a >= 0 && a < ustun && b < qator) C.push([id(i, j), id(a, b), l, s]); }; for (let j = 0; j < qator; j++) for (let i = 0; i < ustun; i++) { ad(i, j, i + 1, j, dx, 1); ad(i, j, i, j + 1, dy, 1); ad(i, j, i + 1, j + 1, hypot(dx, dy), .5); ad(i, j, i - 1, j + 1, hypot(dx, dy), .5); ad(i, j, i + 2, j, 2 * dx, qattiq); ad(i, j, i, j + 2, 2 * dy, qattiq); }
    this.takror = takror; this.ca = Uint16Array.from(C.flatMap((c) => [c[0] * 3, c[1] * 3])); this.cl = Float32Array.from(C.flatMap((c) => [c[2], c[3]]));
    // Tethers: no point may be farther from a held point than the cloth allows. This keeps cloth from stretching like rubber with very few passes
    const held = [...Array(n).keys()].filter((k) => this.h[k]); this.ta = []; this.tl = []; if (held.length) for (let k = 0; k < n; k++) if (!this.h[k]) { let b = 0, bl = 1e9; for (const q of held) { const l = hypot(((k % ustun) - (q % ustun)) * dx, (floor(k / ustun) - floor(q / ustun)) * dy); if (l < bl) { bl = l; b = q; } } this.ta.push(k * 3, b * 3); this.tl.push(bl * 1.002); }
    this.i = new Uint16Array(I); this.o.set(this.x); this.m = (ogirlik * en * boy) / n; this.dt = 1 / 240; /* many small steps beat many passes */ this.q = 0; this.normal();
  }
  /** shamol(x, y, z) returns [vx, vy, vz]. toqnash(x, k) may push a point out of a body. */
  yangila(dt, shamol, toqnash = null) { this.q = min(this.q + dt, .05); while (this.q >= this.dt) { this.q -= this.dt; this.qadam(this.dt, shamol, toqnash); } this.normal(); }
  qadam(h, shamol, toqnash) {
    const { x, o, i: I, n, m } = this, f = (this.f ??= new Float32Array(n * 3)).fill(0), w = [0, 0, 0]; for (let k = 0; k < n; k++) f[k * 3 + 1] = -9.81 * m; // N
    for (let t = 0; t < I.length; t += 3) { const a = I[t] * 3, b = I[t + 1] * 3, c = I[t + 2] * 3; if (t % 6 === 0) { const s = shamol(x[a], x[a + 1], x[a + 2]); w[0] = s[0]; w[1] = s[1]; w[2] = s[2]; }
      const e0 = x[b] - x[a], e1 = x[b + 1] - x[a + 1], e2 = x[b + 2] - x[a + 2], g0 = x[c] - x[a], g1 = x[c + 1] - x[a + 1], g2 = x[c + 2] - x[a + 2], nx = e1 * g2 - e2 * g1, ny = e2 * g0 - e0 * g2, nz = e0 * g1 - e1 * g0, L = hypot(nx, ny, nz) || 1e-9, u = 1 / (3 * h), vx = w[0] - (x[a] + x[b] + x[c] - o[a] - o[b] - o[c]) * u, vy = w[1] - (x[a + 1] + x[b + 1] + x[c + 1] - o[a + 1] - o[b + 1] - o[c + 1]) * u, vz = w[2] - (x[a + 2] + x[b + 2] + x[c + 2] - o[a + 2] - o[b + 2] - o[c + 2]) * u, vn = (vx * nx + vy * ny + vz * nz) / L, A = L / 2, p = (.5 * 1.225 * .85 * vn * abs(vn) * A) / 3 / L, s = (.5 * 1.225 * .06 * hypot(vx, vy, vz) * A) / 3; // pressure along the normal and a little skin friction
      for (const k of [a, b, c]) { f[k] += p * nx + s * vx; f[k + 1] += p * ny + s * vy; f[k + 2] += p * nz + s * vz; } }
    const k2 = (h * h) / m, lim = .9; for (let k = 0; k < n; k++) { if (this.h[k]) continue; for (let d = 0; d < 3; d++) { const j = k * 3 + d, v = clamp((x[j] - o[j]) * .9985 + clamp(f[j] * k2, -.02, .02), -lim * .12, lim * .12); o[j] = x[j]; x[j] += v; } if (toqnash) toqnash(x, k * 3); }
    const { ca, cl, ta, tl, h: H } = this, one = (A, B, l, s) => { const dx = x[B] - x[A], dy = x[B + 1] - x[A + 1], dz = x[B + 2] - x[A + 2], d = sqrt(dx * dx + dy * dy + dz * dz) || 1e-9, wa = H[A / 3] ? 0 : 1, wb = H[B / 3] ? 0 : 1; if (!(wa + wb)) return; const g = (s * (d - l)) / d / (wa + wb); if (wa) { x[A] += dx * g; x[A + 1] += dy * g; x[A + 2] += dz * g; } if (wb) { x[B] -= dx * g; x[B + 1] -= dy * g; x[B + 2] -= dz * g; } }, nc = cl.length / 2;
    for (let it = 0; it < this.takror; it++) { if (it & 1) for (let c = nc - 1; c >= 0; c--) one(ca[c * 2], ca[c * 2 + 1], cl[c * 2], cl[c * 2 + 1]); else for (let c = 0; c < nc; c++) one(ca[c * 2], ca[c * 2 + 1], cl[c * 2], cl[c * 2 + 1]); for (let t = 0; t < tl.length; t++) { const A = ta[t * 2], B = ta[t * 2 + 1], dx = x[A] - x[B], dy = x[A + 1] - x[B + 1], dz = x[A + 2] - x[B + 2], d = sqrt(dx * dx + dy * dy + dz * dz); if (d > tl[t]) { const g = tl[t] / d; x[A] = x[B] + dx * g; x[A + 1] = x[B + 1] + dy * g; x[A + 2] = x[B + 2] + dz * g; } } }
  }
  normal() { const { x, nor, i: I } = this; nor.fill(0); for (let t = 0; t < I.length; t += 3) { const a = I[t] * 3, b = I[t + 1] * 3, c = I[t + 2] * 3, e0 = x[b] - x[a], e1 = x[b + 1] - x[a + 1], e2 = x[b + 2] - x[a + 2], g0 = x[c] - x[a], g1 = x[c + 1] - x[a + 1], g2 = x[c + 2] - x[a + 2], nx = e1 * g2 - e2 * g1, ny = e2 * g0 - e0 * g2, nz = e0 * g1 - e1 * g0; for (const k of [a, b, c]) { nor[k] += nx; nor[k + 1] += ny; nor[k + 2] += nz; } } for (let k = 0; k < nor.length; k += 3) { const l = 1 / (hypot(nor[k], nor[k + 1], nor[k + 2]) || 1); nor[k] *= l; nor[k + 1] *= l; nor[k + 2] *= l; } }
}
/** Tree or pole as a bending beam: returns tip shift [x, z] in metres for wind w at its crown. Bigger trees swing slower. */
export class Daraxt { constructor(boy = 7, yumshoq = 1) { this.f = 2.6 / sqrt(boy) / yumshoq; this.k = .0011 * boy * yumshoq; this.x = [0, 0]; this.v = [0, 0]; } yangila(dt, w) { const o = 2 * PI * this.f, n = max(1, Math.ceil(dt * 60)), h = dt / n, U = hypot(w[0], w[2]); for (let q = 0; q < n; q++) for (const d of [0, 1]) { const hedef = this.k * U * w[d * 2]; this.v[d] += ((hedef - this.x[d]) * o * o - 2 * .09 * o * this.v[d]) * h; this.x[d] += this.v[d] * h; } return this.x; } }

/** The same travelling gusts for a vertex shader. Uniforms: shU = vec4(direction the air moves x, z, speed, gustiness), shT = Muhit.t. Set them with shaderga(). */
export const SHAMOL_GLSL = `uniform vec4 shU; uniform float shT;
float shH(vec2 p){ vec3 q=fract(vec3(p.xyx)*.1031); q+=dot(q,q.yzx+33.33); return fract((q.x+q.y)*q.z)*2.-1.; }
float shN(vec2 p){ vec2 i=floor(p),f=fract(p); f=f*f*(3.-2.*f); return mix(mix(shH(i),shH(i+vec2(1,0)),f.x),mix(shH(i+vec2(0,1)),shH(i+vec2(1,1)),f.x),f.y); }
vec3 shamolJ(vec3 p){ vec2 d=shU.xy; float s=dot(p.xz,d)-max(shU.z,.4)*shT,c=p.x*d.y-p.z*d.x; float g=shN(vec2(s/55.,c/40.))*.62+shN(vec2(s/17.,c/13.))*.42+shN(vec2(s/5.,c/5.))*.24,q=shN(vec2(s/21.,c/13.)+9.)*.55+shN(vec2(s/6.,c/5.)+9.)*.3,k=shU.w*2.55,h=clamp(log(max(p.y,.05)/.03)/5.8,.08,1.6); float u=shU.z*h*max(0.,1.+g*k),w=shU.z*h*q*k*.75; return vec3(d.x*u+d.y*w,shU.z*h*q*k*.3,d.y*u-d.x*w); }`;
Muhit.prototype.shaderga = function (u) { const a = (this.sh.yon + 180 + 9 * n1(this.t / 47, 3) * (this.sh.v > .2 ? 1 : 0)) * R; u.shU.value.set(sin(a), -cos(a), this.sh.v, this.sh.zarb); u.shT.value = this.t; };
