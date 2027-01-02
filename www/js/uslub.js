/* Egasining oʻyin uslubi: har bir haqiqiy yurishdan oʻrganadi (shartli logit, 12 belgi) va avatar yurishini shunga moslaydi. Serverda ham, telefonda ham bir xil ishlaydi */
(function (root) {
'use strict';
const N = 12, B = () => root.BOT108, st = c => Math.floor(c % 36 / 9), rk = c => c % 9, zero = () => Array(N).fill(0), cl = (x, a, b) => Math.max(a, Math.min(b, x));
/* tanlovning belgilari: hujum, oʻtkazib yuborish, almashtiruvchi karta, ochkosi kattasini tashlash, juftini saqlash, bor turini koʻpaytirish, turni almashtirish, raqib kam kartali payt hujum, sabr (ixtiyoriy olish), oxirgi kartalar, tuz, yettilik */
function f(g, i, m) {
  const v = zero(), h = g.p[i].hand, near = g.p.some((q, j) => j !== i && g.active(j) && q.unit !== g.p[i].unit && q.hand.length < 3) ? 1 : 0; if (m.a !== 'play') { v[8] = 1; v[7] = near * -.5; return v; }
  const c = m.c, k = g.fx(c)[0], w = g.w(c), R = h.filter(x => x !== c), same = R.filter(x => st(x) === st(c) && !g.w(x)).length, pair = R.some(x => rk(x) === rk(c));
  v[0] = k === 1 || k > 4 || k === 2 || k === 3 || k === 7 ? 1 : 0; v[1] = k === 2 ? 1 : 0; v[2] = w ? 1 : 0; v[3] = g.sum ? cl(g.sum([c]) / 12, 0, 2) : 0; v[4] = pair ? 1 : 0; v[5] = R.length ? same / R.length : 0; v[6] = st(c) !== st(g.top ?? c) && !w ? 1 : 0; v[7] = near * v[0]; v[9] = R.length < 3 ? v[3] : 0; v[10] = rk(c) === 8 ? 1 : 0; v[11] = rk(c) === 1 ? 1 : 0; return v;
}
const dot = (a, b) => { let s = 0; for (let i = 0; i < N; i++) s += (a[i] || 0) * b[i]; return s; };
function opts(g, i) { const L = g.legalCards(i).map(c => ({ a: 'play', c })); if (L.length && !g.pend && !g.cover && !g.drew) L.push({ a: 'draw' }); return L; }
/* yurishdan OLDIN chaqiriladi. u: {w, n} */
function learn(u, g, i, a, c) {
  if (g.phase !== 'play' || g.turn !== i) return u; const L = opts(g, i); if (L.length < 2) return u; const k = L.findIndex(m => m.a === a && (a !== 'play' || m.c === c)); if (k < 0) return u;
  u = u && u.w ? u : { w: zero(), n: 0 }; const F = L.map(m => f(g, i, m)), s = F.map(x => dot(u.w, x)), mx = Math.max(...s), e = s.map(x => Math.exp(x - mx)), Z = e.reduce((p, q) => p + q, 0), lr = .35 / (1 + u.n / 120) + .03;
  for (let j = 0; j < N; j++) { let d = F[k][j]; for (let q = 0; q < L.length; q++) d -= e[q] / Z * F[q][j]; u.w[j] = Math.round(cl(u.w[j] * .9985 + lr * d, -5, 5) * 1e3) / 1e3; } u.n++; return u;
}
/* nomzod yurishlardan egasi tanlaydiganini oladi. Ochiq yutuq qoʻldan boy berilmaydi: eng yaxshi yurishdan «tol» dan koʻp yomonini tanlamaydi */
function pick(u, g, i, m, lv, rnd = Math.random) {
  if (!u?.w || u.n < 8 || g.pend || g.cover || m.a === 'pass') return m; const L = opts(g, i); if (L.length < 2) return m; const A = m.all, sure = cl(u.n / 60, .2, 1), tol = A ? .07 : 0, O = A && L.map(x => { const z = A.filter(k => k.a === x.a && (x.a !== 'play' || k.c === x.c)).sort((p, q) => q.v - p.v)[0]; return z ? { ...x, v: z.v, s: z.s, n: z.n } : null; }).filter(x => x && x.v >= (m.v ?? 0) - tol) || L; if (O.length < 2) return m;
  const s = O.map(x => dot(u.w, f(g, i, x)) * sure * 1.35 + (x.v !== undefined ? (x.v - m.v) * 14 : 0) + (x.a === m.a && x.c === m.c ? .35 * (1 - sure) + .25 : 0)), mx = Math.max(...s), e = s.map(x => Math.exp((x - mx) * 1.4)), Z = e.reduce((p, q) => p + q, 0); let r = rnd() * Z, k = 0; while (k < e.length - 1 && (r -= e[k]) > 0) k++;
  const z = O[k]; if (z.a === m.a && z.c === m.c) return m; if (z.a === 'draw') return { a: 'draw' }; const h = g.p[i].hand.filter(x => x !== z.c && !g.w(x)), T = [0, 0, 0, 0]; h.forEach(x => T[st(x)]++); return { a: 'play', c: z.c, s: g.w(z.c) ? z.s ?? T.indexOf(Math.max(...T)) : undefined };
}
/* avatarning bitta yurishi */
function step(g, i, lv, u) { const m = B().level(g, i, lv); return B().stepL(g, i, lv, pick(u, g, i, m, lv)); }
/* soʻz bilan: eng kuchli odatlar [kalit, kuchi] */
const NM = ['hujum', 'otkaz', 'almash', 'katta', 'juft', 'tur', 'yangi', 'bosim', 'sabr', 'oxir', 'tuz', 'yetti']; const odat = u => u?.w ? u.w.map((x, k) => [NM[k], x]).filter(x => Math.abs(x[1]) > .45).sort((a, b) => Math.abs(b[1]) - Math.abs(a[1])).slice(0, 4) : [];
/* kuchni egasiga tenglash: avatarning gʻalaba foizi egasinikidan farq qilsa, darajasi asta suriladi */
const moz = (lv, o, a) => { if ((a?.g || 0) < 6 || (o?.g || 0) < 6) return lv; const k = Math.min(1, a.g / 40), d = (o.w / o.g - a.w / a.g) * 100; return lv + cl(d * .9, -35, 35) * k; };
const api = { learn, pick, step, odat, moz, f, N }; if (typeof module !== 'undefined') module.exports = api; root.USLUB = api;
})(typeof self !== 'undefined' ? self : globalThis);
