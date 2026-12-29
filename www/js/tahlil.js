/* Oʻyin tahlili: har bir qarorga 0–100% baho, xatosi va sababi, omad, tezlik, xotira, yon bosish; gʻolib nega yutgani.
   Baho halol: raqib kartasi koʻrilmagan holda, oʻyinchi bilgan narsaga tayanib, bir xil taxminiy dunyolarda har bir yurish solishtiriladi */
(function (root) {
'use strict';
const E = root.E108 || require('./engine.js'), B = root.BOT108 || require('./bot.js'), K = root.BOOK || require('./book.js'), { rankOf, suitOf } = E;
const rng = s => () => { s = (s + 0x6D2B79F5) | 0; let t = Math.imul(s ^ (s >>> 15), 1 | s); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; }, r2 = x => Math.round(x * 1000) / 1000, clamp = (v, a, b) => Math.max(a, Math.min(b, v));
/* oʻyin oxirigacha oʻynab koʻrish: [mukofot, yutdimi] */
function out(s, u, rnd) { for (let k = 0; k < 220 && s.phase === 'play'; k++) B.apply(s, s.turn, B.quick(s, s.turn, rnd, 1.5)); const r = s.result; return !r ? [.2, 0] : r.unit === u ? [1, 1] : [Math.max(0, .42 - r.add[u] / 130), 0]; }
/* hamma yurishni bir xil taxminiy taqsimotlarda solishtirish */
function rate(g, i, rnd, W) {
  const M = B.moves(g, i), u = g.p[i].unit; for (const m of M) { m.x = []; m.w = 0; } for (let w = 0; w < W; w++) { const s0 = B.imagine(g, i, rnd), sd = Math.floor(rnd() * 1e9); for (const m of M) { const s = B.copy(s0); s.rnd = rng(sd); B.apply(s, i, m); const [v, y] = out(s, u, rng(sd ^ 77)); m.x.push(v); m.w += y; } }
  for (const m of M) { m.v = m.x.reduce((a, x) => a + x, 0) / W; m.w /= W; } return M;
}
/* 0–100%: yarmi yutish imkonidan yoʻqotilgani, yarmi shu holatdagi eng yaxshi va eng yomon yurish orasidagi oʻrni */
const acc = (l, sp = 0) => Math.round(l <= 0 ? 100 : 45 * Math.exp(-5 * l) + 55 * (1 - Math.min(1, l / Math.max(sp, .05))));
function why(g, i, m, b) {                                                      // sababi: kalit soʻz
  const h = g.p[i].hand, foe = g.p.some((q, j) => g.one(i, j)); if (m.a === 'play' && !g.legal(m.c)) return 'qoida'; const cx = m.a === 'play' ? g.after(i, m.c) : g.next(i), bx = b.a === 'play' ? g.after(i, b.c) : g.next(i);
  if (foe && g.one(i, cx) && !g.one(i, bx)) return 'toxta'; if (m.a === 'draw' && b.a === 'play') return 'oldi'; if (m.a === 'pass' && b.a === 'play') return 'pas'; if (m.a !== 'play') return 'boshqa';
  if (b.a === 'draw') return 'ol'; if (b.a !== 'play') return 'boshqa'; const mk = g.fx(m.c)[0], bk = g.fx(b.c)[0];
  if (mk === 4 && bk === 4) return 'tur'; if (mk === 4) return 'dama'; if (mk === 3 && !h.some(x => x !== m.c && (suitOf(x) === suitOf(m.c) || rankOf(x) === rankOf(m.c) || g.w(x)))) return 'yopilmas'; if (bk === 2 || bk === 1 || bk === 6) if (![1, 2, 6].includes(mk)) return 'hujum'; if ([1, 2, 6].includes(mk) && ![1, 2, 6].includes(bk)) return 'asra'; if (g.pt(b.c) > g.pt(m.c) + 3) return 'ogir'; return 'joy';
}
/* x: daftar qatori; tl: har qaror vaqti; o.total – taxminiy oʻyinlar soni (aniqlik va tezlik muvozanati) */
function analyze(x, tl = '', o = {}) {
  const d = K.parse(x); if (!d) return null; const n = d.p.length, rnd = rng([...d.rc].reduce((a, c) => Math.imul(a ^ c.charCodeAt(0), 16777619), 7)), T = String(tl || '').split(','), D = d.rc.replace(/\([^)]*\)|![0-9a-z]*;|~[0-9a-z]*;|\*|^[^:]*:[^:]*:|\/[^:]*:[^:]*:/g, '').length || 1, only = o.only, W = clamp(Math.round((o.total || 4500) / D / 3), 10, o.max || 50), SK = D > 260 ? 260 / D : 1, P = d.p.map((q, i) => ({ i, bot: q.bot ? 1 : 0, iq: q.v, n: 0, a: 0, aw: 0, e: [0, 0, 0], bst: 0, t: 0, tn: 0, l: 0, ln: 0, m: 0, mn: 0, fl: 0, un: 0, tk: 0 })), M = []; let k = 0, rd = 0, g0 = null;
  /* omad: tarqatilgan kartalar bilan yutish ehtimoli oʻrtachadan qancha farq qiladi */
  const luck = g => { const U = new Set(g.p.filter((_, i) => g.active(i)).map(q => q.unit)).size, Z = clamp(Math.round(W * 1.2), 10, 40); for (let i = 0; i < n; i++) if (g.active(i) && n <= 12) { let w = 0; for (let z = 0; z < Z; z++) { const s = B.imagine(g, i, rnd); w += out(s, g.p[i].unit, rnd)[1]; } P[i].l += w / Z - 1 / U; P[i].ln++; } };
  const g = K.replay(d, (g, i, a, c, s) => {
    g0 = g; if (g.round !== rd) { rd = g.round; luck(g); } const ms = parseInt(T[k++], 36) * 100 || 0, p = P[i], raw = { a, c, s }; if (ms) { p.t += ms; p.tn++; } if (a === 'play' && !g.legal(c)) { p.n++; p.e[2]++; p.aw += .3; M.push({ i, r: rd, a, c: c % 36, A: 0, q: 'qoida', L: .5, ms }); return; }
    const mm = B.moves(g, i); if (mm.length < 2 || only && !only.includes(i) || SK < 1 && rnd() > SK) return; const R = rate(g, i, rnd, W), key = a === 'play' ? (g.w(c) && g.p[i].hand.length > 1 ? 'q' + c % 36 + (s ?? 0) : 'p' + c % 36) : a === 'draw' ? 'd' : 's'; let m = R.find(z => z.k === key), extra = 0; if (!m) { if (a === 'play' && g.w(c)) { m = R.filter(z => z.k.startsWith('q' + c % 36)).sort((x, y) => x.v - y.v)[0]; extra = .04; } if (!m) return; }
    const b = R.reduce((x, y) => y.v > x.v ? y : x); let l = 0; if (b !== m) { const df = b.x.map((v, z) => v - m.x[z]), mean = df.reduce((x, y) => x + y, 0) / W, sd = Math.sqrt(df.reduce((x, y) => x + (y - mean) ** 2, 0) / W / W); l = Math.max(0, mean - sd * .8 - .012); } l += extra; const sp = b.v - R.reduce((x, y) => y.v < x.v ? y : x).v, A = acc(l, sp), wt = Math.min(.5, sp) + .008;
    /* xotira: raqibda yoʻqligi maʼlum boʻlgan tur yoki darajadan foydalanganmi */
    const x1 = g.next(i); if (g.p[x1].unit !== g.p[i].unit) { const Q = mm.filter(z => z.a === 'play'); const kn = Q.filter(z => g.w(z.c) ? !!(g.p[x1].no && !g.p[x1].no.u && g.p[x1].no.s >> z.s & 1) : B.knows(g, x1, z.c)); if (kn.length && kn.length < Q.length) { p.mn++; if (a === 'play' && kn.includes(mm.find(z => z.k === m.k))) p.m++; } }
    p.n++; p.a += A * wt; p.aw += wt; if (l < .012) p.bst++; const lv = l >= .16 ? 2 : l >= .07 ? 1 : l >= .03 ? 0 : -1; if (lv >= 0) p.e[lv]++;
    M.push({ i, r: rd, a, c: a === 'play' ? c % 36 : undefined, s: a === 'play' && g.w(c) ? s : undefined, A, L: r2(l), w: r2(m.w), bw: r2(b.w), ms, ...(lv >= 0 ? { q: why(g, i, { ...raw }, b), b: { a: b.a, c: b.c === undefined ? undefined : b.c % 36, s: b.s }, h: g.p[i].hand.map(z => z % 36), T: g.top % 36, Z: g.wild ?? undefined, N: g.p.map(z => z.hand.length) } : {}) });
  }); g0 ||= g;
  for (const p of P) { const q = g.p[p.i]; p.A = p.aw ? Math.round(p.a / p.aw * 10) / 10 : null; p.sp = p.tn ? Math.round(p.t / p.tn / 100) / 10 : null; p.lk = p.ln ? Math.round(clamp(50 + p.l / p.ln * 110 - Math.min(12, Math.max(0, (q.tk || 0) - 4) * .6), 1, 99)) : null; p.mm = p.mn ? Math.round(p.m / p.mn * 100) : null; p.fl = q.fl || 0; p.un = q.uns || 0; p.tk = q.tk || 0; p.st = q.st || 0; p.gv = q.gv && Object.keys(q.gv).length ? q.gv : undefined; p.u = q.unit; for (const z of ['a', 'aw', 't', 'tn', 'l', 'ln', 'm']) delete p[z]; }
  const r = g.result, champ = d.ch, H = P.filter(p => p.n > 0), best = (f, L = H) => L.length ? L.reduce((x, y) => f(y) > f(x) ? y : x).i : -1, two = (f, L) => { if (L.length < 2) return -1; const i = best(f, L); return L.every(p => f(p) === f(P[i])) ? -1 : i; }, mis = p => (p.e[0] + p.e[1] * 2 + p.e[2] * 4) / Math.max(1, p.n), side = []; for (const p of P) for (const j in p.gv || {}) side.push([p.i, +j, p.gv[j]]); side.sort((x, y) => y[2] - x[2]);
  const T2 = { acc: two(p => p.A, H.filter(p => p.A != null)), clean: two(p => -mis(p), H), err: H.some(p => p.e[0] + p.e[1] + p.e[2]) ? best(mis) : -1, fast: two(p => -(p.sp ?? 1e9), H.filter(p => p.sp)), slow: two(p => p.sp ?? -1, H.filter(p => p.sp)), unl: two(p => -(p.lk ?? 1e9), P.filter(p => p.lk != null)), lucky: two(p => p.lk ?? -1, P.filter(p => p.lk != null)), mem: two(p => p.mm ?? -1, H.filter(p => p.mn > 1)), side: side.length && side[0][2] >= 3 ? side[0].slice(0, 2) : null, stop: best(p => p.st, P.filter(p => p.st)) };
  /* gʻolib nega yutdi: jamoaning koʻrsatkichlari raqiblar oʻrtachasidan farqi */
  const mine = P.filter(p => p.u === champ), foes = P.filter(p => p.u !== champ), av = (L, f) => { const V = L.map(f).filter(v => v != null); return V.length ? V.reduce((a, v) => a + v, 0) / V.length : null; }, WY = [], df = (f, k, w) => { const a = av(mine, f), b = av(foes, f); if (a != null && b != null) WY.push([k, Math.round(a), Math.round(b), (a - b) * w]); };
  df(p => p.A, 'acc', 1.6); df(p => p.lk, 'luck', 1); df(p => -p.fl * 10, 'fine', 1.2); df(p => p.mm, 'mem', .25); df(p => -(p.e[2] * 10), 'blun', 1.4); if (side.some(z => P[z[1]].u === champ && P[z[0]].u !== champ)) WY.push(['gift', 0, 0, 25]); const L = WY.filter(z => z[3] > 4).sort((a, b) => b[3] - a[3]).slice(0, 3).map(z => z.slice(0, 3));
  const key = M.filter(m => m.L >= .07 && P[m.i].u !== champ).sort((a, b) => b.L - a.L)[0]; return { v: 1, W, n, ch: champ, rounds: d.rc.split('/').length, score: d.score, o: d.o, P, M, T: T2, why: L, key: key ? M.indexOf(key) : -1, won: r ? r.winner : -1 };
}
/* Shaxsiy statistikaga qoʻshish: st – yigʻilgan hisob, p – shu oʻyindagi oʻrni, o: {w: yutdimi, k: turi, foe: raqiblar IQ si} */
function add(st, p, o = {}) {
  const s = st && st.v ? st : { v: 1, n: 0, w: 0, a: 0, an: 0, sp: 0, spn: 0, lk: 0, lkn: 0, mm: 0, mmn: 0, e: [0, 0, 0], d: 0, bst: 0, b: 0, lo: 101, pf: 0, fl: 0, un: 0, tk: 0, fs: 0, lw: 0, ul: 0, h: [], t: {}, m: {} }; s.n++; if (o.w) s.w++;
  if (p.A != null && p.n >= 3) { s.a += p.A; s.an++; s.b = Math.max(s.b, p.A); s.lo = Math.min(s.lo, p.A); if (p.A >= 99.5 && p.n >= 5) s.pf++; s.h = [...s.h, p.A].slice(-40); } if (p.sp) { s.sp += p.sp; s.spn++; s.fs = s.fs ? Math.min(s.fs, p.sp) : p.sp; } if (p.lk != null) { s.lk += p.lk; s.lkn++; if (o.w && p.lk < 40) s.ul++; if (o.w && p.lk > 65) s.lw++; } if (p.mm != null) { s.mm += p.mm; s.mmn++; }
  for (let k = 0; k < 3; k++) s.e[k] += p.e[k]; s.d += p.n; s.bst += p.bst; s.fl += p.fl; s.un += p.un; s.tk += p.tk; for (const q of o.q || []) s.m[q] = (s.m[q] || 0) + 1; const t = s.t[o.k || '1x1'] ||= [0, 0, 0, 0]; t[0]++; if (o.w) t[1]++; if (p.A != null) { t[2] += p.A; t[3]++; } return s;
}
const api = { analyze, rate, acc, add }; if (typeof module !== 'undefined') module.exports = api; root.TAHLIL = api;
})(typeof self !== 'undefined' ? self : globalThis);
