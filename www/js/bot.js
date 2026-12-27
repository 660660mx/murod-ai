/* 108 (101) Card club — oflayn AI. Internet va kalit soʻramaydi.
   Bot raqib kartasini KOʻRMAYDI: koʻrinmagan kartalarni tasodifiy taqsimlab, oʻyinni oldindan oʻynab koʻradi (Monte-Karlo). */
(function (root) {
'use strict';
const E = root.E108 || require('./engine.js');
const { Game, suitOf, rankOf, pointsOf, isKS, shuffle, R6, R7, R8, RQ, RA } = E;

/* Vaznlar botni oʻzi bilan minglab oʻyin oʻynatib topilgan (test/tune.js) */
const WT = { pt: .5, same: 4, qLow: -5.1, qHi: -.6, eOk: 5.9, eNo: -20.7, sev: .1, sevD: 3, ks: -2, ksD: 6.6, six: 4.8, sixD: 1.7, ace: -5.6, aceD: 3.6, rep: 6.2, repNo: 4.2, rank: .3, ten: .3 };
function value(g, i, c, W = WT) {                       // tez baho: qaysi karta foydaliroq
  const h = g.p[i].hand, r = rankOf(c), s = suitOf(c), nx = g.p[g.next(i)], foe = nx.unit !== g.p[i].unit, sg = foe ? 1 : -1;
  let same = 0, rk = 0; for (const x of h) if (x !== c && rankOf(x) !== RQ) { if (suitOf(x) === s) same++; if (rankOf(x) === r) rk++; }
  const danger = foe ? Math.max(0, 4 - nx.hand.length) : 0;
  let v = pointsOf(c) * W.pt + same * W.same + rk * W.rank;
  if (r === RQ) v = h.length <= 2 ? W.qLow : W.qHi;
  else if (r === R8) v += h.some(x => x !== c && (suitOf(x) === s || rankOf(x) === R8 || rankOf(x) === RQ)) ? W.eOk : W.eNo;
  else if (r === R7) v += sg * W.sev + danger * W.sevD;
  else if (isKS(c)) v += sg * W.ks + danger * W.ksD;
  else if (r === R6) v += sg * W.six + danger * W.sixD;
  else if (r === RA) v += sg * W.ace + danger * W.aceD;
  else if (r === 4) v += W.ten;
  if (g.nActive === 2 && (r === R6 || r === RA)) v += same ? W.rep : W.repNo;
  return v;
}
function quick(g, i, rnd, noise, W) {
  const L = g.legalCards(i); if (!L.length) return { a: 'draw' };
  let b = L[0], bv = -1e9;
  for (const c of L) { const v = value(g, i, c, W) + (rnd() - 0.5) * noise; if (v > bv) { bv = v; b = c; } }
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
/* cap: nechta tasavvur (server soati oʻyin ichida yurmaydi, shuning uchun son bilan cheklanadi) */
function search(g, i, rnd, ms, now, cap = 400, open = false) {
  const L = g.legalCards(i), M = [];
  for (const c of L) if (!M.some(m => m.c % 36 === c % 36)) {
    if (rankOf(c) === RQ) { const n = [0, 0, 0, 0]; g.p[i].hand.forEach(x => { if (rankOf(x) !== RQ) n[suitOf(x)]++; }); const any = n.some(x => x); for (let s = 0; s < 4; s++) if (n[s] || !any && s === g.bestSuit(i)) M.push({ a: 'play', c, s }); }
    else M.push({ a: 'play', c });
  }
  if (g.pend) M.push({ a: 'draw' }); else if (g.drew && !g.cover) M.push({ a: 'pass' });
  if (M.length < 2) return M[0] || quick(g, i, rnd, 0);
  const u = g.p[i].unit, tot = M.map(() => 0), t0 = now(); let n = 0;
  do {
    const seed = open ? Object.assign(imagine(g, i, rnd), { p: g.p.map(q => ({ unit: q.unit, hand: q.hand.slice() })), deck: g.deck.slice() }) : imagine(g, i, rnd);
    for (let k = 0; k < M.length; k++) {
      const s = Object.assign(Object.create(Game.prototype), seed);
      s.score = seed.score.slice(); s.out = seed.out.slice(); s.pend = seed.pend && Object.assign({}, seed.pend);
      s.pile = seed.pile.slice(); s.deck = seed.deck.slice(); s.p = seed.p.map(q => ({ unit: q.unit, hand: q.hand.slice() }));
      apply(s, i, M[k]);
      for (let st = 0; st < 160 && s.phase === 'play'; st++) apply(s, s.turn, quick(s, s.turn, rnd, 1.5));
      if (s.result) { const a = s.result.add; tot[k] += s.result.unit === u ? 45 - a[u] : -a[u]; } else tot[k] -= E.sum(s.p[i].hand);
    }
    n++;
  } while (n < cap && now() - t0 < ms);
  M.forEach((m, k) => { m.v = tot[k] / n; }); M.n = n;
  return M.reduce((a, b) => b.v > a.v ? b : a);
}
/* skill 0..1 */
function choose(g, i, skill = 0.55, rnd = Math.random, ms = 30, cap = 400, now = () => performance.now()) {
  if (rnd() > skill + 0.25) { const L = g.legalCards(i); if (L.length) { const c = L[Math.floor(rnd() * L.length)]; return { a: 'play', c, s: rankOf(c) === RQ ? Math.floor(rnd() * 4) : undefined }; } }
  if (skill >= 0.7 && g.nActive <= 10) return search(g, i, rnd, ms * (skill - 0.6) * 5, now, Math.ceil(cap * (skill - 0.6) * 2.5));
  return quick(g, i, rnd, (1 - skill) * 6);
}
/* Botning bitta yurishi; kuchsiz bot «1 ta qoldi»ni unutib qoʻyadi */
function step(g, i, skill, ms, cap) {
  const m = choose(g, i, skill, Math.random, ms, cap); return move(g, i, m, skill);
}
/* Oddiy raqib: shoshilmaydi, baʼzan adashadi. k: 0..1 oʻyin sifati */
function casual(g, i, k = .35) {
  const L = g.legalCards(i); let m;
  if (!g.pend && !g.cover && !g.drew && L.length && Math.random() < .16 * (1 - k)) m = { a: 'draw' };
  else if (L.length && Math.random() > k) { const c = L[Math.floor(Math.random() * L.length)]; m = { a: 'play', c, s: rankOf(c) === RQ ? Math.floor(Math.random() * 4) : undefined }; } else m = quick(g, i, Math.random, 9);
  const r = m.a === 'play' ? g.play(i, m.c, m.s) : m.a === 'draw' ? g.draw(i) : g.pass(i); if (g.unsaid === i && Math.random() < .72 + .2 * k) g.say(i); return r;
}
/* Oʻylash vaqti, ms: karta koʻp yoki tanlov qiyin boʻlsa uzoqroq */
const pace = (g, i) => { const n = g.legalCards(i).length; return Math.min(11000, 1700 + Math.random() * 2600 + Math.min(5, n) * 380 * Math.random() + (Math.random() < .12 ? 2500 + Math.random() * 3000 : 0)); };
function move(g, i, m, skill) {
  const r = m.a === 'play' ? g.play(i, m.c, m.s) : m.a === 'draw' ? g.draw(i) : g.pass(i);
  if (g.unsaid === i && Math.random() < .6 + .4 * skill) g.say(i); return r;
}
const api = { choose, quick, search, apply, step, move, casual, pace, WT };
if (typeof module !== 'undefined') module.exports = api; root.BOT108 = api;
})(typeof self !== 'undefined' ? self : globalThis);
