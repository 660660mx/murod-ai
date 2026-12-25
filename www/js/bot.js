/* 108 GO — oflayn AI. Internet va kalit soʻramaydi.
   Bot raqib kartasini KOʻRMAYDI: koʻrinmagan kartalarni tasodifiy taqsimlab, oʻyinni oldindan oʻynab koʻradi (Monte-Karlo). */
(function (root) {
'use strict';
const E = root.E108 || require('./engine.js');
const { Game, suitOf, rankOf, pointsOf, isKS, shuffle, R6, R7, R8, RQ, RA } = E;
const LEVEL = { easy: 0.15, mid: 0.55, hard: 0.85, master: 1 };

function value(g, i, c) {                       // tez baho: qaysi karta foydaliroq
  const h = g.p[i].hand, r = rankOf(c), s = suitOf(c), nx = g.p[g.next(i)], foe = nx.unit !== g.p[i].unit;
  const same = h.filter(x => x !== c && suitOf(x) === s && rankOf(x) !== RQ).length, danger = foe ? Math.max(0, 4 - nx.hand.length) : 0;
  let v = pointsOf(c) * 0.5 + same * 0.9;
  if (r === RQ) v = h.length <= 2 ? 7 : -4;
  if (r === R8) v += h.some(x => x !== c && (suitOf(x) === s || rankOf(x) === R8 || rankOf(x) === RQ)) ? 4 : -9;
  if (r === R7) v += foe ? 2 + danger * 2 : -4;
  if (isKS(c)) v += foe ? 4 + danger * 3 : -8;
  if (r === R6) v += foe ? 1.5 + danger * 1.5 : -3;
  if (r === RA) v += foe ? 1 + danger : -2;
  if (g.nActive === 2 && (r === R6 || r === RA)) v += same ? 2.5 : -1;
  return v;
}
function quick(g, i, rnd, noise) {
  const L = g.legalCards(i); if (!L.length) return { a: g.drew && !g.cover && !g.pend ? 'pass' : 'draw' };
  let b = L[0], bv = -1e9;
  for (const c of L) { const v = value(g, i, c) + (rnd() - 0.5) * noise; if (v > bv) { bv = v; b = c; } }
  return { a: 'play', c: b, s: rankOf(b) === RQ ? g.bestSuit(i) : undefined };
}
function apply(g, i, m) {
  const r = m.a === 'play' ? g.play(i, m.c, m.s) : m.a === 'draw' ? g.draw(i) : g.pass(i);
  if (g.unsaid !== null) g.say(g.unsaid); return r;
}
function imagine(g, i, rnd) {                   // koʻrinmagan kartalarni taqsimlash
  const s = Object.create(Game.prototype); Object.assign(s, g); s.rnd = rnd; s.ev = null; s.unsaid = null;
  s.score = g.score.slice(); s.out = g.out.slice(); s.pend = g.pend && Object.assign({}, g.pend); s.pile = g.pile.slice();
  const hid = shuffle(g.deck.concat(...g.p.map((q, k) => k === i ? [] : q.hand)), rnd);
  s.p = g.p.map((q, k) => ({ unit: q.unit, hand: k === i ? q.hand.slice() : hid.splice(-q.hand.length || hid.length, q.hand.length) }));
  s.deck = hid; return s;
}
function search(g, i, rnd, ms, now) {
  const L = g.legalCards(i), M = [];
  for (const c of L) if (!M.some(m => m.c % 36 === c % 36)) {
    if (rankOf(c) === RQ) { const n = [0, 0, 0, 0]; g.p[i].hand.forEach(x => { if (rankOf(x) !== RQ) n[suitOf(x)]++; }); const any = n.some(x => x); for (let s = 0; s < 4; s++) if (n[s] || !any && s === g.bestSuit(i)) M.push({ a: 'play', c, s }); }
    else M.push({ a: 'play', c });
  }
  if (g.pend) M.push({ a: 'draw' }); else if (g.drew && !g.cover) M.push({ a: 'pass' });
  if (M.length < 2) return M[0] || quick(g, i, rnd, 0);
  const u = g.p[i].unit, tot = M.map(() => 0), t0 = now(); let n = 0;
  do {
    const seed = imagine(g, i, rnd);
    for (let k = 0; k < M.length; k++) {
      const s = Object.assign(Object.create(Game.prototype), seed);
      s.score = seed.score.slice(); s.out = seed.out.slice(); s.pend = seed.pend && Object.assign({}, seed.pend);
      s.pile = seed.pile.slice(); s.deck = seed.deck.slice(); s.p = seed.p.map(q => ({ unit: q.unit, hand: q.hand.slice() }));
      apply(s, i, M[k]);
      for (let st = 0; st < 160 && s.phase === 'play'; st++) apply(s, s.turn, quick(s, s.turn, rnd, 1.5));
      if (s.result) { const a = s.result.add; tot[k] += s.result.unit === u ? 45 - a[u] : -a[u]; } else tot[k] -= E.sum(s.p[i].hand);
    }
    n++;
  } while (n < 400 && now() - t0 < ms);
  M.forEach((m, k) => { m.v = tot[k] / n; }); M.n = n;
  return M.reduce((a, b) => b.v > a.v ? b : a);
}
/* skill 0..1 */
function choose(g, i, skill = 0.55, rnd = Math.random, ms = 30, now = () => performance.now()) {
  if (rnd() > skill + 0.25) { const L = g.legalCards(i); if (L.length) { const c = L[Math.floor(rnd() * L.length)]; return { a: 'play', c, s: rankOf(c) === RQ ? Math.floor(rnd() * 4) : undefined }; } }
  if (skill >= 0.8 && g.nActive <= 10) return search(g, i, rnd, ms * (skill >= 1 ? 1.6 : 0.6), now);
  return quick(g, i, rnd, (1 - skill) * 6);
}
const api = { choose, quick, search, apply, LEVEL };
if (typeof module !== 'undefined') module.exports = api; root.BOT108 = api;
})(typeof self !== 'undefined' ? self : globalThis);
