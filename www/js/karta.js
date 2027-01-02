/* 2.5: shovqinda yoki soʻzning bir qismi yoʻqolganda ham qaysi karta aytilganini topish.
   Asosi: oʻyinchi faqat QOʻLIDAGI kartani yurishi mumkin. Eshitilgan boʻlaklar (uchta tanigichdan) shu bir nechta kartaga solishtiriladi.
   Ishonch yetmasa taxmin qilinmaydi: «… aytdingizmi?» deb soʻraladi */
(function () {
'use strict';
const V = typeof module !== 'undefined' ? require('./vmind.js') : self.VMIND, norm = s => String(s).toLowerCase().replace(/[ʻʼ‘’`´]/g, "'").replace(/ё/g, 'е').replace(/[^\p{L}' ]+/gu, ' ').trim();
/* soʻz boʻlagi oʻxshashligi: butun, boshi, oxiri yoki oʻrtasi */
const memo = new Map(); function part(a, b) {
  const k = a + '|' + b; let v = memo.get(k); if (v !== undefined) return v; const x = V.key(a), y = V.key(b); v = V.sim(a, b); if (v < .95 && x.length >= 2 && y.length >= 3) {
    const n = x.length, m = y.length; if (n < m) for (let i = 0; i + n <= m; i++) { const s = 1 - V.dist(x, y.slice(i, i + n)) / n, e = i === 0 || i + n === m ? 1 : .82; if (s > .6) v = Math.max(v, s * e * (.34 + .6 * Math.min(1, n / m))); }
    else for (let i = 0; i + m <= n; i++) { const s = 1 - V.dist(x.slice(i, i + m), y) / m; if (s > .72) v = Math.max(v, s * (.62 + .33 * m / n)); } }
  if (memo.size > 40000) memo.clear(); memo.set(k, v); return v;
}
/* T: [[soʻz, ishonch]] → har qiymat va har belgi uchun 0..1 dalil */
function dalil(T, w) {
  const f = L => L.map(A => { let b = 0; for (const a of A) { const P = norm(a).split(' '); for (let i = 0; i < T.length; i++) { let s = 0; if (P.length === 1) s = part(T[i][0], P[0]) * T[i][1]; else if (T[i + 1]) s = (part(T[i][0], P[0]) + part(T[i + 1][0], P[1])) / 2 * Math.min(T[i][1], T[i + 1][1]); if (s > b) b = s; } } return b; }); return { r: f(w.r), s: f(w.s) };
}
const toks = x => Array.isArray(x) ? x.filter(z => z.word !== '[unk]').flatMap(z => norm(z.word).split(' ').map(y => [y, .45 + .55 * (z.conf ?? 1)])) : norm(x || '').split(/\s+/).filter(y => y.length > 1).map(y => [y, 1]);
/* m: { v: toʻliq lugʻat, h: qoʻldagi kartalar lugʻati, a: erkin matn }, qol: [[qiymat, belgi]], yur: [[..]] qonuniy yurishlar */
function top(m, qol, w, yur = null) {
  const D = [[toks(m.v), 1], [toks(m.h), .8], [toks(m.a), 1.15]].filter(x => x[0].length).map(([T, k]) => [dalil(T, w), k]); if (!D.length && !m.o?.length) return null; const all = D.reduce((a, x) => a + x[1], 0), E = { r: Array(9).fill(0), s: Array(4).fill(0) };
  for (const [d, k] of D) for (const q of ['r', 's']) d[q].forEach((v, i) => { E[q][i] += v * v * k / all; }); const oz0 = new Map((m.o || []).map(([k, d]) => [k, Math.max(0, Math.min(1, (1 - d) / .45))])), oz = (r, s) => Math.max(oz0.get('r' + r + 's' + s) || 0, (oz0.get('r' + r) || 0) * .6, (oz0.get('s' + s) || 0) * .45);
  const mr = Math.max(...E.r), ms = Math.max(...E.s), L = [], U = new Set();
  for (const [r, s] of qol) { const k = r * 4 + s; if (U.has(k)) continue; U.add(k); const ok = !yur || yur.some(z => z[0] === r && z[1] === s); L.push({ r, s, n: E.r[r] * 1.1 + E.s[s] * .9 - .35 * Math.max(0, mr - E.r[r]) - .25 * Math.max(0, ms - E.s[s]) + (ok ? .3 : 0) + oz(r, s) * .9, er: Math.max(E.r[r], oz(r, s)), es: Math.max(E.s[s], oz(r, s)), ok, oz: oz(r, s) }); }
  if (!L.length) return null; L.sort((a, b) => b.n - a.n); const [a, b] = L; 
  /* begona gap belgisi: ishonch bilan eshitilgan, lekin kartaga oʻxshamaydigan soʻzlar */
  const f = V0(w), uz = (Array.isArray(m.v) ? m.v : []).some(x => x.word === '[unk]' && x.end - x.start > .8) ? 1 : 0, beg = uz + toks(m.v).concat(toks(m.a)).filter(([t, c]) => c > .72 && t.length > 2 && Math.max(...f.map(z => part(t, z))) < .6).length; return { ...a, gap: a.n - (b?.n ?? 0), b, mr, ms, L, beg, sec: m.sec || 1 };
}
const vm = new Map(), V0 = w => { let v = vm.get(w); if (!v) vm.set(w, v = [...new Set([...w.r.flat(), ...w.s.flat()].flatMap(z => norm(z).split(' ')))]); return v; };
/* 2 – yuradi, 1 – «…mi?» deb soʻraydi, 0 – eʼtiborsiz */
function hukm(z) {
  if (!z || z.sec > 3.4) return 0; const b = z.beg * .22 + Math.max(0, z.sec - 2) * .3, q = z.er * .55 + z.es * .45 - b, O = z.L.slice(1), qr = O.filter(x => x.r === z.r), qs = O.filter(x => x.s === z.s), er = qs.length ? .6 : .3, es = qr.length ? .6 : .3;
  if (z.er > er && z.es > es && q > .4 && z.gap > .3 && !z.beg || z.er > .7 && !qr.length && z.es < .3 && z.ms < .4 && z.gap > .42 && !z.beg && z.sec < 1.9) return 2; return q > .17 && z.gap > .02 && Math.max(z.er, z.es) > .36 && z.beg < 2 ? 1 : 0;
}
/* Uzilib-uzilib kelgan ovozni yamash: keskin jim boʻlib qolgan 35–190 ms joylar ikki yonidagi tovush bilan toʻldiriladi (qir=1 boʻlsa, kesib tashlanadi) */
function yama(x, qir = 0) {
  const H = 80, n = Math.floor(x.length / H), e = new Float32Array(n); let pk = 0; for (let i = 0; i < n; i++) { let s = 0; for (let j = i * H; j < i * H + H; j++) s += x[j] * x[j]; e[i] = Math.sqrt(s / H); } const S = [...e].sort((a, b) => a - b); pk = S[Math.floor(n * .92)] || 0; if (!pk) return null;
  const G = [], lo = i => e[i] < pk * .16, nr = (i, d) => Math.max(e[i + d] || 0, e[i + 2 * d] || 0); for (let i = 3; i < n - 3; i++) if (lo(i) && !lo(i - 1)) { let j = i; while (j < n && lo(j)) j++; const L = j - i; if (L >= 7 && L <= 40 && j < n - 3) { const a = nr(i, -1), b = nr(j - 1, 1), m = Math.max(...e.slice(i + 1, j - 1)) + 1e-6; if (a > m * 2.2 && b > m * 2.2) G.push([i * H, j * H]); } i = j; }
  if (!G.length) return null; if (qir) { const o = []; let p = 0; for (const [a, b] of G) { o.push(x.slice(p, a)); p = b; } o.push(x.slice(p)); const y = new Float32Array(o.reduce((q, z) => q + z.length, 0)); let k = 0; for (const z of o) { y.set(z, k); k += z.length; } return y; }
  const y = x.slice(), K = 480; for (const [a, b] of G) { const L = b - a; for (let i = 0; i < L; i++) { const t = i / L, l = x[Math.max(0, a - 1 - (i % (2 * K) < K ? i % K : K - 1 - i % K))] || 0, q = L - 1 - i, r = x[Math.min(x.length - 1, b + (q % (2 * K) < K ? q % K : K - 1 - q % K))] || 0; y[a + i] += .8 * (l * (1 - t) + r * t); } } return y;
}
const api = { top, hukm, yama, part, dalil, toks, norm }; if (typeof module !== 'undefined') module.exports = api; else self.KARTA = api;
})();
