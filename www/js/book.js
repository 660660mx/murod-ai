/* Oʻyinlar daftari. Bir qator = bitta oʻyin, qisqa kod. Kelajakda boshqa modelni oʻrgatish uchun butun holatni qayta tiklaydi.
   Koʻrinishi: 108v1|turi|vaqt|karta,dasta,rejim,jamoa|oʻyinchilar|partiyalar|natija
   Oʻyinchi: H120 = odam (IQ 120), B50 = bot (kuchi 50%), S95 = oddiy kompyuter raqib (IQ 95). Ism va ID yozilmaydi.
   Partiya: birinchi oʻyinchi : aralashgan taxta (oxirgi belgi birinchi beriladi) : harakatlar
   Karta: 0-9a-z = tur*9+daraja; tur 0♠ 1♥ 2♣ 3♦; daraja 6,7,8,9,10,J,Q,K,A. Dama ketida soʻralgan tur: A♠ B♥ C♣ D♦
   . = yerdan oldi   , = pas   * = vaqti tugadi   !n; = n-oʻyinchi «1 ta qoldi» dedi   ~n; = n-oʻyinchi navbatsiz bosdi   (…) = taxta qayta aralashdi */
(function (root) {
'use strict';
const E = root.E108 || require('./engine.js'), { Game, K36, rankOf, suitOf } = E;
/* oʻzgargan qoida qisqa yozuvda: karta vazifalari, qora qirol, ochkolar, qolgan sozlamalar */
const RK = ['q4', 'st', 'op', 'say', 'un', 'ey', 'fo', 'du', 'qb', 's8', 'ms'], pack = z => [...z.c.map(x => x.join('')), z.ks ? z.ks.join('') : '99'].join('') + '.' + z.pt.map(x => K36[x] ?? 'z').join('') + '.' + RK.map(k => z[k]).join(''), unpack = s => { const [a, p, r] = s.split('.'), n = a.match(/../g).map(x => [+x[0], +x[1]]); return E.rules({ c: n.slice(0, 9), ks: n[9][0] === 9 ? null : n[9], pt: [...p].map(x => K36.indexOf(x)), ...Object.fromEntries(RK.map((k, i) => [k, +r[i]])) }); };
const kind = (team, ts, n) => team ? `${ts}x${ts}` : n === 2 ? '1x1' : `${n}-kishi`;
/* seats: [{bot, soft, pct, iq}], src: s server, o oflayn, y yonma-yon */
function line(g, seats, o) {
  const r = g.result; if (!g.rc || !r) return ''; const P = seats.map(x => x.soft ? 'S' + Math.round(x.iq || 90) : x.bot ? 'B' + (x.pct ?? 50) : 'H' + Math.round(x.iq || 100)).join(','), a = g.o;
  return ['108v1', kind(!!a.teams, seats.length / 2, seats.length), Math.floor((o.t || Date.now()) / 6e4).toString(36), `${a.deal},${a.packs},${a.mode === '108' ? 'L' : '1'},${a.teams ? 2 : 0},${o.src || 's'}${o.quit ? 'q' : ''}${a.rl ? ',' + pack(a.rl) : ''}`, P, g.rc, `${r.champion}:${g.score.join(',')}`].join('|');
}
const parse = s => { const [v, k, t, o, p, rc, z] = s.split('|'); if (v !== '108v1') return null; const [deal, packs, mode, teams, src, rl] = o.split(','); return { k, t: parseInt(t, 36) * 6e4, o: { deal: +deal, packs: +packs, mode: mode === 'L' ? '108' : 'single', teams: +teams, ...(rl ? { rl: unpack(rl) } : {}) }, src, p: p.split(',').map(x => ({ bot: x[0] !== 'H', soft: x[0] === 'S', v: +x.slice(1) })), rc, ch: +z.split(':')[0], score: z.split(':')[1].split(',').map(Number) }; };
/* yozuvni qayta oʻynash. see(g, i, a, c, s): har bir oʻz navbatidagi qaror OLDIDAN chaqiriladi */
function replay(x, see) {   // see true qaytarsa, oʻyin shu qaror oldida toʻxtaydi (back)
  const d = typeof x === 'string' ? parse(x) : x, rounds = d.rc.split('/'), at = { q: 0, i: 0, n: 0 }; let R, g = null; const num = c => K36.indexOf(c);
  const load = q => { const [st, dk, mv] = rounds[q].split(':'); return { st: num(st[0]) + (st[1] ? num(st[1].toLowerCase()) * 36 : 0), dk, mv }; };
  /* aralashtirish oʻrniga yozilgan tartib qoʻyiladi */
  const rnd = () => .5, order = (a, s) => { const by = new Map(); for (const c of a) { const k = c % 36; if (!by.has(k)) by.set(k, []); by.get(k).push(c); } return [...s].map(c => by.get(num(c)).pop()); };
  g = Object.create(Game.prototype); Object.assign(g, { o: d.o, rnd, p: d.p.map((_, i) => ({ hand: [], unit: d.o.teams ? i % d.o.teams : i })), ev: [], round: 0, starter: 0 }); const U = d.o.teams || d.p.length; g.score = Array(U).fill(0); g.out = Array(U).fill(false);
  const deal = () => { R = load(g.round); g.starter = R.st; const S = R.dk, old = g.shuf; g.shuf = a => order(a, S); Game.prototype.deal.call(g); g.shuf = old; }; deal();
  for (let q = 0; q < rounds.length; q++) {
    if (q) deal(); const m = R.mv, pre = []; for (let i = 0; i < m.length; i++) if (m[i] === '(') { const j = m.indexOf(')', i); pre.push([i, m.slice(i + 1, j)]); i = j; } g.shuf = a => order(a, pre.shift()[1]);
    for (let i = 0; i < m.length; i++) {
      const c = m[i]; if (c === '(') { i = m.indexOf(')', i); continue; } const t = g.turn; at.q = q; at.i = i; if (c === '!' || c === '~') { const j = m.indexOf(';', i), w = parseInt(m.slice(i + 1, j), 36); if (c === '!') g.say(w); else g.early(w); i = j; continue; }
      if (c === '*') { g.timeout(t); continue; } if (c === '.') { if (see?.(g, t, 'draw', undefined, undefined, at) === true) return g; at.n++; g.act(t, 'draw'); continue; } if (c === ',') { if (see?.(g, t, 'pass', undefined, undefined, at) === true) return g; at.n++; g.act(t, 'pass'); continue; }
      const k = num(c), id = g.p[t].hand.find(y => y % 36 === k); if (id === undefined) throw Error('yozuv buzilgan'); let s; if (g.w(id)) s = 'ABCD'.indexOf(m[++i]); if (see?.(g, t, 'play', id, s, at) === true) return g; at.n++; g.act(t, 'play', id, s);
    }
  } return g;
}
/* oʻyin holati {o, p, rc, tl}: hamma qarorlar roʻyxati */
const src = (o, n, rc) => ({ o, p: Array(n).fill(0).map(() => ({})), rc });
function steps(o, n, rc) { const L = []; replay(src(o, n, rc), (g, i, a, c, s, at) => { L.push({ i, a, c, s, r: g.round, n: at.n }); }); return L; }
/* k-qaror oldidagi holatga qaytaradi: kartalar, taxta tartibi, ochkolar xuddi oʻsha paytdagidek. Natija – davom ettirsa boʻladigan jonli oʻyin */
function back(o, n, rc, tl, k, rnd = Math.random) {
  let P = null; const g = replay(src(o, n, rc), (z, i, a, c, s, at) => { if (at.n !== k) return; P = { q: at.q, i: at.i, n: at.n }; return true; }); if (!P) return null; const R = rc.split('/'), [st, dk, mv] = R[P.q].split(':');
  delete g.shuf; g.rnd = rnd; g.ev = []; g.rc = [...R.slice(0, P.q), [st, dk, mv.slice(0, P.i)].join(':')].join('/'); g.tl = (tl || '').split(',').slice(0, P.n).map(x => x + ',').join(''); g.tq = 0; return g;
}
/* Oʻrgatish uchun tayyor misollar: har bir qaror – bitta JSON qatori (holat → yurish, sifati, natija) */
function samples(x) {
  const d = parse(x), out = [], n = c => K36[c % 36]; const g = replay(d, (g, i, a, c, s) => { const v = { p: i, kim: d.p[i].bot ? 'bot' : 'odam', daraja: d.p[i].v, qol: g.p[i].hand.map(n).sort().join(''), ust: n(g.top), tur: g.suit, jarima: g.pend ? g.pend.n : 0, yop: g.cover ? 1 : 0, oldi: g.drew ? 1 : 0, soni: g.p.map(q => q.hand.length), yon: g.dir, ketgan: g.pile.map(n).join(''), bor: g.legalCards(i).map(n).join(''), yurish: a === 'play' ? n(c) + (s === undefined ? '' : 'ABCD'[s]) : a === 'draw' ? '.' : ',' }; out.push([v, g.p[i].unit, g.round]); });
  const u = d.ch; return out.map(([v, w]) => JSON.stringify({ ...v, yutdi: w === u ? 1 : 0 }));
}
const api = { pack, unpack, kind, line, parse, replay, steps, back, samples }; if (typeof module !== 'undefined') module.exports = api; root.BOOK = api;
})(typeof self !== 'undefined' ? self : globalThis);
