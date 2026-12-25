/* Umumiy roʻyxatlar: ilova ham, server ham shu faylni ishlatadi */
(function (root) {
'use strict';
const W = ['Malika', 'Nodira', 'Zuhra', 'Dildora', 'Kamola', 'Shahlo', 'Gulnora', 'Feruza', 'Lola', 'Sevara'], M = ['Jasur', 'Sardor', 'Botir', 'Anvar', 'Temur', 'Rustam', 'Aziz', 'Doniyor', 'Otabek', 'Ulugʻbek'];
/* Bot: kuchi foizda, boyligi kuchiga qarab. rnd: 0..1 */
function bot(k, pct, rnd) { const a = k % 20; pct = Math.max(10, Math.min(100, Math.round(pct / 5) * 5)); return { name: (a < 10 ? W[a] : M[a - 10]) + (k > 19 ? ' ' + (Math.floor(k / 20) + 1) : '') + ' 🤖', av: a, bot: true, pct, rich: Math.round(2000 * Math.pow(10, pct / 22) * (.7 + rnd() * .7)) }; }
const mixPct = rnd => 10 + Math.floor(rnd() * 19) * 5;
/* Unvonlar: ball boʻyicha; mayordan yuqorisi faqat yulduzga */
const RANKS = [['Oddiy askar', 0], ['Katta askar', 100], ['Kichik serjant', 300], ['Serjant', 700], ['Katta serjant', 1500], ['Starshina', 3000], ['Praporshik', 5000], ['Kichik leytenant', 8000], ['Leytenant', 12000], ['Katta leytenant', 18000], ['Kapitan', 27000], ['Mayor', 0, 150], ['Podpolkovnik', 0, 300], ['Polkovnik', 0, 600], ['General-mayor', 0, 1200], ['General-leytenant', 0, 2400], ['General-polkovnik', 0, 4500], ['Armiya generali', 0, 9000]];
const rankOf = (ball, paid, till, now) => { let r = 0; for (let i = 0; i < 11; i++) if (ball >= RANKS[i][1]) r = i; return paid > 10 && till > now ? paid : r; };
const RENT = [[1, .1], [7, .4], [30, 1]];      // kun, narx ulushi
/* Doʻkon: id, turi, narx (b = soʻm(bit), s = yulduz) */
const ITEMS = [
  ...[['f1', 3000], ['f2', 8000], ['f3', 20000], ['f4', 50000], ['f5', 0, 60], ['f6', 0, 150], ['f7', 0, 300], ['f8', 0, 600]].map(([id, b, s]) => ({ id, k: 'frame', b, s: s || 0 })),
  ...[['b1', 0], ['b2', 2000], ['b3', 5000], ['b4', 10000], ['b5', 25000], ['b6', 0, 80], ['b7', 0, 160], ['b8', 0, 300]].map(([id, b, s]) => ({ id, k: 'back', b, s: s || 0 })),
  ...[['s1', 0], ['s2', 5000], ['s3', 15000], ['s4', 0, 50]].map(([id, b, s]) => ({ id, k: 'stick', b, s: s || 0 })),
  ...[['g1', 500], ['g2', 1500], ['g3', 5000], ['g4', 15000], ['g5', 0, 20], ['g6', 0, 60], ['g7', 0, 200], ['g8', 0, 500]].map(([id, b, s]) => ({ id, k: 'gift', b, s: s || 0 }))
];
/* Pullik avatarlar: 20–30 ayollar, 31–41 erkaklar. AVT: nomining kaliti */
const AVT = { 20: 'soldier', 21: 'chef', 22: 'ambul', 23: 'captain', 24: 'press', 25: 'opa', 26: 'opaxon', 27: 'ladyboss', 28: 'hokima', 29: 'queen', 30: 'empress', 31: 'soldier', 32: 'surgeon', 33: 'sport', 34: 'navy', 35: 'officer', 36: 'aka', 37: 'akaxon', 38: 'boss', 39: 'hokim', 40: 'king', 41: 'emperor' };
const AB = [500000, 1000000, 2500000, 5000000, 10000000], AS = [400, 600, 3300, 6000, 10000, 20000];   // yulduz: taxminan 7, 10, 50, 90, 150, 299 dollar
for (const o of [20, 31]) for (let i = 0; i < 11; i++) ITEMS.push({ id: 'a' + (o + i), k: 'ava', b: i < 5 ? AB[i] : 0, s: i < 5 ? 0 : AS[i - 5] });
ITEMS.push({ id: 'prem', k: 'prem', b: 0, s: 34000 });                                                  // ism oxiriga ✅ va stiker, taxminan 500 dollar
const EMO = ['👑', '🔥', '⚡', '💎', '🦁', '🐺', '🦅', '🐉', '🌹', '🌙', '⭐', '🎯', '🎮', '🎵', '⚽', '🏎', '🚀', '🏆', '💪', '😎', '😈', '🤴', '👸', '🇺🇿'];
/* Google Playdagi mahsulotlar (narxni Play Console belgilaydi) */
const SKU = { stars_55: { s: 55 }, stars_165: { s: 165 }, stars_560: { s: 560 }, stars_1900: { s: 1900 }, stars_6800: { s: 6800 }, stars_20000: { s: 20000 }, stars_34000: { s: 34000 }, vip_month: { vip: 31, sub: true } };
/* Turnirga kirish: sovringa nisbatan foiz */
const FEE = [[2, 50], [4, 20], [8, 8], [10, 5], [16, 3], [32, 1.5]];
const feePct = n => { for (const [k, p] of FEE) if (n <= k) return p; return Math.round(4800 / n) / 100; };
const PRIZE = [60, 30, 10];
const DAILY = [500, 700, 900, 1000, 1200, 1500, 3000];
const TASKS = [['play', 3, 300], ['win', 2, 500], ['big', 1, 300]];
const refSum = n => n <= 0 ? 0 : n === 1 ? 10000 : n === 2 ? 25000 : n === 3 ? 40000 : n === 4 ? 45000 : n * 10000;
const BOOST = { n: 200, s: 20, max: 1000 };    // kunlik reytingga ⭐ ball: 200 ball = 20 yulduz, kuniga koʻpi 1000
const ECO = { start: 10000, free: 500, vip: 10000, org: 30 };
const api = { ECO, AVT, EMO, bot, mixPct, RANKS, rankOf, RENT, ITEMS, SKU, feePct, PRIZE, DAILY, TASKS, refSum, BOOST };
if (typeof module !== 'undefined') module.exports = api; root.CAT = api;
})(typeof self !== 'undefined' ? self : globalThis);
