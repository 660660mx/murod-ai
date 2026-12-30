/* 108 (101) Card club — oflayn AI. Internet va kalit soʻramaydi.
   Bot raqib kartasini KOʻRMAYDI: koʻrinmagan kartalarni tasodifiy taqsimlab, oʻyinni oldindan oʻynab koʻradi (Monte-Karlo). */
(function (root) {
'use strict';
const E = root.E108 || require('./engine.js');
const { Game, suitOf, rankOf, pointsOf, isKS, shuffle, R6, R7, R8, RQ, RA } = E;

/* Vaznlar botni oʻzi bilan minglab oʻyin oʻynatib topilgan (test/tune.js) */
const WT = { pt: .5, same: 4, qLow: -5.1, qHi: -.6, eOk: 5.9, eNo: -20.7, sev: .1, sevD: 3, ks: -2, ksD: 6.6, six: 4.8, sixD: 1.7, ace: -5.6, aceD: 3.6, rep: 6.2, repNo: 4.2, rank: .3, ten: .3 };
function value(g, i, c, W = WT) {                       // tez baho: qaysi karta foydaliroq
  const h = g.p[i].hand, [k, m] = g.fx(c), r = rankOf(c), s = suitOf(c), nx = g.p[g.next(i)], foe = nx.unit !== g.p[i].unit, sg = foe ? 1 : -1;
  let same = 0, rk = 0; for (const x of h) if (x !== c && !g.w(x)) { if (suitOf(x) === s) same++; if (rankOf(x) === r) rk++; }
  const danger = foe ? Math.max(0, 4 - nx.hand.length) : 0;
  let v = g.pt(c) * W.pt + same * W.same + rk * W.rank;
  if (k === 4) v = h.length <= 2 ? W.qLow : W.qHi;
  else if (k === 3) v += h.some(x => x !== c && (suitOf(x) === s || rankOf(x) === r || g.w(x))) ? W.eOk : W.eNo;
  else if (k === 2 && m < 4) v += (sg * W.sev + danger * W.sevD) * (m < 3 ? 1 : 1.3);
  else if (k === 2) v += sg * W.ks + danger * W.ksD;
  else if (k === 1) v += sg * W.six + danger * W.sixD;
  else if (k === 6) v += sg * W.ace + danger * W.aceD;
  else if (k === 7) v += W.rep;
  else if (k === 5) v += W.ten;
  if (g.nActive === 2 && (k === 1 || k === 6)) v += same ? W.rep : W.repNo;
  return v;
}
/* raqibda shu karta ustiga tushadigan karta yoʻqligi maʼlummi (yerdan olib ham yura olmagan edi) */
function knows(g, x, c) { const o = g.p[x].no; if (!o || o.u) return false; const s = c === null ? g.suit : suitOf(c); return !!(o.s >> s & 1) && (c !== null || g.wild !== null || !!(o.r >> rankOf(g.top) & 1)); }
function quick(g, i, rnd, noise, W) {
  const L = g.legalCards(i); if (!L.length) return { a: 'draw' };
  let b = L[0], bv = -1e9, bad = false; const hot = g.p[i].hand.length > 1 && g.p.some((q, j) => q.hand.length === 1 && g.one(i, j)), care = hot && noise < 5;
  for (const c of L) { let v = value(g, i, c, W) + (rnd() - 0.5) * noise, d = false; if (care) { const x = g.after(i, c); if (g.one(i, x)) { d = !knows(g, x, c); v -= d ? 60 : 8; } } if (v > bv) { bv = v; b = c; bad = d; } }
  /* raqibda 1 ta qoldi, toʻxtatadigan karta yoʻq: avval yerdan olib koʻradi, keyin kerak boʻlsa pas */
  if (bad && !g.pend && !g.cover) { if (!g.drew) return { a: 'draw' }; const x = g.next(i); if (g.one(i, x) && knows(g, x, null)) return { a: 'pass' }; }
  return { a: 'play', c: b, s: g.w(b) ? g.bestSuit(i) : undefined };
}
function apply(g, i, m) {
  const r = m.a === 'play' ? g.play(i, m.c, m.s) : m.a === 'draw' ? g.draw(i) : g.pass(i);
  if (g.unsaid !== null) g.say(g.unsaid); return r;
}
function imagine(g, i, rnd) {                   // koʻrinmagan kartalarni taqsimlash
  const s = Object.create(Game.prototype); Object.assign(s, g); s.rnd = rnd; delete s.shuf; s.ev = null; s.unsaid = null;
  s.score = g.score.slice(); s.out = g.out.slice(); s.pend = g.pend && Object.assign({}, g.pend); s.pile = g.pile.slice();
  const hid = shuffle(g.deck.concat(...g.p.map((q, k) => k === i ? [] : q.hand)), rnd);
  s.p = g.p.map((q, k) => ({ unit: q.unit, hand: k === i ? q.hand.slice() : hid.splice(-q.hand.length || hid.length, q.hand.length), no: q.no && { ...q.no } }));
  s.deck = hid; s.p.forEach((q, k) => { const o = q.no; if (k === i || !o) return; for (let a = 0; a < q.hand.length - o.u; a++) for (let t = 0; t < 8 && hid.length && (o.s >> suitOf(q.hand[a]) & 1 || o.r >> rankOf(q.hand[a]) & 1); t++) { const z = Math.floor(rnd() * hid.length); [q.hand[a], hid[z]] = [hid[z], q.hand[a]]; } }); return s;
}
/* Qaysi yurishlar bor (bir xil kartalar bitta hisoblanadi) */
function moves(g, i) {
  const M = [], h = g.p[i].hand, seen = new Set();
  for (const c of h) if (g.legal(c) && !seen.has(c % 36)) { seen.add(c % 36); if (g.w(c) && h.length > 1) { const n = [0, 0, 0, 0]; for (const x of h) if (!g.w(x)) n[suitOf(x)]++; const any = n.some(x => x), d = g.bestSuit(i); for (let s = 0; s < 4; s++) if (n[s] || !any && s === d) M.push({ a: 'play', c, s, k: 'q' + c % 36 + s }); } else M.push({ a: 'play', c, k: 'p' + c % 36 }); }
  if (g.pend) M.push({ a: 'draw', k: 'd' }); else if (g.cover) { if (!M.length) M.push({ a: 'draw', k: 'd' }); } else if (g.drew) M.push({ a: 'pass', k: 's' }); else M.push({ a: 'draw', k: 'd' });
  return M;
}
function copy(g) { const s = Object.assign(Object.create(Game.prototype), g); s.ev = null; delete s.shuf; s.score = g.score.slice(); s.out = g.out.slice(); s.pend = g.pend && Object.assign({}, g.pend); s.pile = g.pile.slice(); s.deck = g.deck.slice(); s.p = g.p.map(q => ({ unit: q.unit, hand: q.hand.slice(), no: q.no && { ...q.no } })); return s; }
/* Daraxt boʻylab izlash (ISMCTS). open: hamma karta va yerdagi tartib maʼlum (faqat huquqi borlarga).
   cap: nechta oʻyin oʻynab koʻriladi (server soati oʻyin ichida yurmaydi, shuning uchun son bilan cheklanadi) */
function search(g, i, rnd, ms, now, cap = 1500, open = false, all = false) {
  const M = moves(g, i); if (M.length < 2) return M[0] || quick(g, i, rnd, 0);
  const root = { n: 0, ch: new Map() }, t0 = now(); let it = 0;
  do {
    const s = open ? copy(g) : imagine(g, i, rnd); s.rnd = rnd; let node = root; const path = [];
    for (let d = 0; d < 40 && s.phase === 'play'; d++) {
      const who = s.turn, L = moves(s, who); if (!L.length) break; let best = null, bv = -1e9, fresh = [];
      for (const m of L) { let c = node.ch.get(m.k); if (!c) { fresh.push(m); continue; } c.a++; const v = c.w / c.n + .55 * Math.sqrt(Math.log(c.a + 1) / c.n); if (v > bv) { bv = v; best = [m, c]; } }
      if (fresh.length) { let m = fresh[0]; if (fresh.length > 1) { const q = quick(s, who, rnd, 1); m = fresh.find(x => x.a === q.a && (q.a !== 'play' || x.c % 36 === q.c % 36 && (x.s === undefined || x.s === q.s))) || fresh[Math.floor(rnd() * fresh.length)]; } const c = { n: 0, w: 0, a: 1, ch: new Map(), u: s.p[who].unit, m }; node.ch.set(m.k, c); path.push(c); apply(s, who, m); break; }
      path.push(best[1]); node = best[1]; apply(s, who, best[0]);
    }
    for (let st = 0; st < 160 && s.phase === 'play'; st++) apply(s, s.turn, quick(s, s.turn, rnd, 1.5));
    const R = s.score.map(() => .2); if (s.result) s.result.add.forEach((a, u) => { R[u] = u === s.result.unit ? 1 : Math.max(0, .42 - a / 130); });
    root.n++; for (const c of path) { c.n++; c.w += R[c.u]; }
    it++;
  } while (it < cap && now() - t0 < ms);
  let b = null; for (const m of M) { const c = root.ch.get(m.k); m.n = c ? c.n : 0; m.v = c ? c.w / c.n : 0; if (!b || m.n > b.n) b = m; } b.it = it; if (all) Object.defineProperty(b, 'all', { value: M, enumerable: false }); return b;
}
/* skill 0..1 */
function choose(g, i, skill = 0.55, rnd = Math.random, ms = 30, cap = 400, now = () => performance.now()) {
  if (rnd() > skill + 0.25) { const L = g.legalCards(i); if (L.length) { const c = L[Math.floor(rnd() * L.length)]; return { a: 'play', c, s: g.w(c) ? Math.floor(rnd() * 4) : undefined }; } }
  if (skill >= 0.7 && g.nActive <= 10) return search(g, i, rnd, ms * (skill - 0.6) * 5, now, Math.ceil(cap * (skill - 0.6) * 2.5));
  return quick(g, i, rnd, (1 - skill) * 6);
}
/* Botning bitta yurishi; kuchsiz bot «1 ta qoldi»ni unutib qoʻyadi */
/* Odamning yurishi qanchalik toʻgʻri: 0..1. IQ uchun yigʻiladi (yurishdan OLDIN chaqiriladi) */
function grade(g, i, a, c, s, dt) {
  if (g.phase !== 'play' || g.turn !== i || !['play', 'draw', 'pass'].includes(a)) return; const q = g.p[i], L = g.legalCards(i), add = v => { q.ac = (q.ac || 0) + v; q.an = (q.an || 0) + 1; q.cs = v >= .7 ? (q.cs || 0) + 1 : 0; q.bs = Math.max(q.bs || 0, q.cs); if (dt > 0) q.tt = (q.tt || 0) + Math.min(3e4, dt); };
  if (a === 'play' && !L.includes(c)) return add(0); const m = moves(g, i); if (m.length < 2) return; const b = quick(g, i, () => .5, 0); if (b.a !== 'play') return add(a === b.a ? 1 : a === 'play' ? .25 : .5); if (a !== 'play') { if (!g.p.some((_, j) => g.one(i, j))) q.wd = (q.wd || 0) + 1; return add(g.p.some((_, j) => g.one(i, j)) ? .6 : .35); }
  const V = L.map(x => value(g, i, x)), mx = Math.max(...V), mn = Math.min(...V), v = value(g, i, c); let k = c % 36 === b.c % 36 ? 1 : mx > mn ? Math.max(0, (v - mn) / (mx - mn)) : 1; if (g.w(c) && s !== undefined && g.p[i].hand.length > 1 && !g.p[i].hand.some(x => x !== c && suitOf(x) === s) && g.p[i].hand.some(x => !g.w(x))) k *= .5;
  const x = g.next(i); if (g.p[x].unit !== q.unit && g.p[x].hand.length < 5 && !g.w(c) && knows(g, x, c)) q.mm = (q.mm || 0) + 1; add(k);
}
function step(g, i, skill, ms, cap) {
  const m = choose(g, i, skill, Math.random, ms, cap); return move(g, i, m, skill);
}
/* Oddiy raqib: shoshilmaydi, baʼzan adashadi. k: 0..1 oʻyin sifati */
function casual(g, i, k = .35) {
  const L = g.legalCards(i); let m;
  if (!g.pend && !g.cover && !g.drew && L.length && Math.random() < .16 * (1 - k)) m = { a: 'draw' };
  else if (L.length && Math.random() > k) { const c = L[Math.floor(Math.random() * L.length)]; m = { a: 'play', c, s: g.w(c) ? Math.floor(Math.random() * 4) : undefined }; } else m = quick(g, i, Math.random, 9);
  const r = m.a === 'play' ? g.play(i, m.c, m.s) : m.a === 'draw' ? g.draw(i) : g.pass(i); if (g.unsaid === i && Math.random() < .72 + .2 * k) g.say(i); return r;
}
/* Oʻylash vaqti, ms: karta koʻp yoki tanlov qiyin boʻlsa uzoqroq */
const pace = (g, i, iq) => { const n = g.legalCards(i).length; return Math.min(11000, 1700 + Math.random() * 2600 + Math.min(5, n) * 380 * Math.random() + (Math.random() < .12 ? 2500 + Math.random() * 3000 : 0)) * (iq ? Math.max(.55, Math.min(1.3, 1.95 - iq / 105)) : 1); };
function move(g, i, m, skill) {
  const r = m.a === 'play' ? g.play(i, m.c, m.s) : m.a === 'draw' ? g.draw(i) : g.pass(i);
  if (g.unsaid === i && Math.random() < .6 + .4 * skill) g.say(i); return r;
}
/* ---- Darajali botlar: IQ 0 dan 200+ gacha. 200 – «Yengilmas»: hamma kartani koʻradi, 1 ga 1 da unga eng qulay tarqatish tanlanadi (oʻyinchiga oldindan aytiladi) ---- */
const LV = { 120: 60, 130: 120, 140: 200, 150: 300, 160: 420, 170: 560, 180: 720, 190: 900, 200: 1200 };
function level(g, i, iq, rnd = Math.random, big = g.nActive > 4 ? .4 : 1) {
  const L = g.legalCards(i); if (iq >= 120) return trick(g, i, iq, search(g, i, rnd, 1e9, () => 0, Math.max(40, Math.round((LV[Math.min(200, iq)] || 60) * big)), iq >= 200, true), rnd);
  const e = iq >= 100 ? 0 : (100 - iq) / 115; if (L.length && !g.pend && !g.cover && !g.drew && rnd() < e * .3) return { a: 'draw' };
  if (L.length && rnd() < e) { const c = L[Math.floor(rnd() * L.length)]; return { a: 'play', c, s: g.w(c) ? Math.floor(rnd() * 4) : undefined }; } return quick(g, i, rnd, iq >= 110 ? 0 : 3 + (100 - iq) / 12);
}
/* Hiyla: raqib botning qoʻlini oʻqib olmasligi uchun, baʼzan deyarli teng kuchli, lekin kutilmagan yurishni tanlaydi:
   qoʻlida yoʻq turni soʻraydi, 7 ga 7 bilan javob bermay koʻtaradi, 6 yoki tuzni saqlab qoladi. Yutqazadigan yurishni tanlamaydi. b.all – izlash natijasi */
function trick(g, i, iq, b, rnd = Math.random) {
  const M = b?.all; if (!M || M.length < 2 || iq >= 200 && g.nActive === 2) return b; const h = g.p[i].hand, has = s => h.some(c => c !== b.c && !g.w(c) && suitOf(c) === s), eps = .015 + Math.min(.03, (iq - 110) / 3000), A = M.filter(m => m !== b && m.n >= b.it * .06 && m.v >= b.v - eps);
  const T = A.filter(m => m.a === 'play' && b.a === 'play' && g.w(m.c) && !has(m.s) && h.length > 1 || m.a === 'draw' && (g.pend || b.a === 'play' && g.fx(b.c)[0] > 0) || m.a === 'play' && b.a === 'play' && g.fx(b.c)[0] > 0 && g.fx(m.c)[0] === 0);
  if (!T.length || rnd() > .34) return b; const m = T[Math.floor(rnd() * T.length)]; g.p[i].bl = (g.p[i].bl || 0) + 1; return { ...m, trick: 1 };
}
function stepL(g, i, iq, m) { m ||= level(g, i, iq); const r = m.a === 'play' ? g.play(i, m.c, m.s) : m.a === 'draw' ? g.draw(i) : g.pass(i); if (g.unsaid === i && Math.random() < .45 + iq / 180) g.say(i); return r; }
/* bir nechta tarqatishdan i ga eng qulayini tanlaydi: avval tez elash, keyin eng yaxshisini qattiqroq tekshirish */
function favor(make, i, tries = 80, sims = 40, rnd = Math.random) {
  const run = (g, n, z) => { let w = 0; for (let k = 0; k < n; k++) { const s = copy(g); s.rnd = rnd; for (let m = 0; m < 300 && s.phase === 'play'; m++) apply(s, s.turn, quick(s, s.turn, rnd, s.turn === i ? 0 : z)); if (s.result && s.result.unit === s.p[i].unit) w++; } return w / n; };
  let b = null, bv = -1; for (let t = 0; t < tries && bv < 1.99; t++) { const g = make(); if (g.phase !== 'play') continue; let v = run(g, 12, 2); if (v < .9) { if (v > bv) { bv = v; b = g; } continue; } v = run(g, sims, 3); if (v >= .97) v = 1 + run(g, 120, 1.5); if (v > bv) { bv = v; b = g; } } return b || make();
}
const api = { trick, level, stepL, favor, copy, imagine, moves, grade, knows, choose, quick, search, apply, step, move, casual, pace, WT };
if (typeof module !== 'undefined') module.exports = api; root.BOT108 = api;
})(typeof self !== 'undefined' ? self : globalThis);
