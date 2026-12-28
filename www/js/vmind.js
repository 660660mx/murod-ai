/* Ovozli gapni maʼnosi boʻyicha tushunish: xato eshitilgan, qoʻshimchali yoki aralash aytilgan gapni eng yaqin buyruqqa keltiradi. Internet kerak emas. */
(function (root) {
'use strict';
/* oʻxshash eshitiladigan tovushlar: almashsa kam jarima */
const G = ['aoo\'', 'iyeu', 'ou', 'dt', 'bpvf', 'zsj', 'qkgx', 'hx', 'mn', 'lr', 'кгх', 'дт', 'бп', 'вф', 'зсц', 'жшщ', 'оа', 'еиэ', 'ыи', 'мн', 'ую'], NEAR = new Map(); for (const g of G) for (const a of g) for (const b of g) if (a !== b) NEAR.set(a + b, 1);
const key = w => w.toLowerCase().replace(/[ʻʼ‘’`´]/g, "'").replace(/ё/g, 'е').replace(/o'/g, 'u').replace(/g'/g, 'g').replace(/'/g, '').replace(/sh/g, 'ш').replace(/ch/g, 'ч').replace(/ng/g, 'n').replace(/ph/g, 'f').replace(/(.)\1+/g, '$1').replace(/ь|ъ/g, '');
const memo = new Map();
function dist(a, b) {                              // tovushga qarab oʻlchanadigan masofa
  const n = a.length, m = b.length; let p = Array(m + 1); for (let j = 0; j <= m; j++) p[j] = j; for (let i = 1; i <= n; i++) { const q = [i]; for (let j = 1; j <= m; j++) { const x = a[i - 1], y = b[j - 1], c = x === y ? 0 : NEAR.has(x + y) ? .4 : 1; q[j] = Math.min(p[j] + (/[aoiueаоиуеы]/.test(x) ? .7 : 1), q[j - 1] + (/[aoiueаоиуеы]/.test(y) ? .7 : 1), p[j - 1] + c); if (i > 1 && j > 1 && x === b[j - 2] && a[i - 2] === y) q[j] = Math.min(q[j], (p.z?.[j - 2] ?? 9) + .6); } q.z = p; p = q; } return p[m];
}
/* ikki soʻz oʻxshashligi 0..1; boshi bir xil boʻlsa qoʻshimcha farqi kechiriladi (turnirlarga ~ turnir) */
function sim(a, b) {
  if (a === b) return 1; const k = a + '|' + b; let v = memo.get(k); if (v !== undefined) return v; const x = key(a), y = key(b), s = Math.min(x.length, y.length), l = Math.max(x.length, y.length); if (x === y) v = 1; else if (!s) v = 0; else { v = Math.max(0, 1 - dist(x, y) / l); if (s >= 4 && l - s <= 6) { const h = 1 - dist(x.slice(0, s), y.slice(0, s)) / s; if (h > .8) v = Math.max(v, h * .93); } if (s < 3) v = v > .99 ? 1 : v * .55; } if (memo.size > 60000) memo.clear(); memo.set(k, v); return v;
}
/* T – aytilgan soʻzlar, P – namuna. Muhim soʻzlar vazni katta */
function phrase(T, P, w) {
  if (!P.length || !T.length) return 0; let a = 0, A = 0; const used = new Set(); for (const p of P) { let b = 0, bi = -1; for (let i = 0; i < T.length; i++) if (!used.has(i)) { const s = sim(T[i], p); if (s > b) { b = s; bi = i; } } const W = w(p); A += W; if (b > .56) { used.add(bi); a += W * b * b; } }
  let R = 0, r = 0; for (let i = 0; i < T.length; i++) { const W = w(T[i]); R += W; if (used.has(i)) r += W; } const rec = a / A, pre = r / (R + (T.unk || 0) * .8); return rec * (.52 + .48 * pre) + .035 * (Math.min(4, used.size) - 1);
}
class Mind {
  constructor(l, X) {
    this.l = l; this.stop = new Set(X.stop); this.I = []; const df = new Map(); for (const k in X.c) for (const p of X.c[k]) { const all = p.split(' '), t = all.filter(x => !this.stop.has(x)); this.I.push({ k, t: t.length ? t : all, p }); for (const x of new Set(all)) df.set(x, (df.get(x) || 0) + 1); }
    this.w = x => (this.stop.has(x) ? .25 : 1) * (.55 + Math.min(1.2, key(x).length / 6)) * (1 + 1 / (df.get(x) || 1)) / 1.5;
  }
  toks(s) { return String(s).replace(/\[unk\]/g, ' ').toLowerCase().replace(/[ʻʼ‘’`´]/g, "'").replace(/[^\p{L}\p{N}' ]+/gu, ' ').split(/\s+/).filter(x => x && x !== 'unk'); }
  /* only: shu yerda ruxsat berilgan buyruqlar; extra: ekrandagi tugmalar [{k,p}] */
  ask(text, { only = null, extra = [] } = {}) {
    const unk = (String(text).match(/\[unk\]/g) || []).length, all = this.toks(text); let T = all.filter(x => !this.stop.has(x)); if (!T.length) T = all; if (!T.length) return null; T.unk = all.unk = unk; const best = new Map(), put = (k, s, o) => { const b = best.get(k); if (!b || s > b.s) best.set(k, { k, s, ...o }); };
    for (const o of this.I) if (!only || only.has(o.k)) put(o.k, phrase(T, o.t, this.w), { p: o.p }); for (const e of extra) put(e.k, Math.max(phrase(T, this.toks(e.p).filter(x => !this.stop.has(x)), this.w), phrase(all, this.toks(e.p), this.w)) + .01, { p: e.p, e: e.e });
    const L = [...best.values()].sort((a, b) => b.s - a.s); if (!L.length) return null; const [a, b] = L; return { ...a, gap: a.s - (b?.s || 0), b, T };
  }
  /* roʻyxatdan eng yaqin nom (doʻst ismi, davlat) */
  name(T, L, need = .66) { let r = null; for (const o of L) { const N = this.toks(o.n); for (const n of N) if (n.length > 2) for (const t of T) { let s = sim(t, n); const y = key(n), x = key(t); if (x.length > y.length && y.length > 2) s = Math.max(s, (1 - dist(x.slice(0, y.length), y) / y.length) * .97); if (s >= need && (!r || s > r.s)) r = { o, s, t }; } } return r; }
}
const api = { Mind, sim, dist, key }; if (typeof module !== 'undefined') module.exports = api; root.VMIND = api;
})(typeof self !== 'undefined' ? self : globalThis);
