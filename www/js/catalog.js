/* Umumiy roʻyxatlar: ilova ham, server ham shu faylni ishlatadi */
(function (root) {
'use strict';
const W = ['Malika', 'Nodira', 'Zuhra', 'Dildora', 'Kamola', 'Shahlo', 'Gulnora', 'Feruza', 'Lola', 'Sevara'], M = ['Jasur', 'Sardor', 'Botir', 'Anvar', 'Temur', 'Rustam', 'Aziz', 'Doniyor', 'Otabek', 'Ulugʻbek'];
/* Bot: kuchi foizda, boyligi kuchiga qarab. rnd: 0..1 */
/* har botning oʻz odami bor (odam.js): yuzi, jinsi, yoshi, feʼli */
const OD = () => root.ODAM, pers = (x, i) => { const p = OD()?.get(i); return p ? Object.assign(x, { pid: i, av: 'o' + i, g: p.g }) : x; };
function bot(k, pct, rnd) { const a = k % 20, i = k % 100, id = (a < 10 ? 0 : 50) + (a % 10) + 10 * Math.floor(i / 20), p = OD()?.get(id); pct = Math.max(0, Math.min(100, Math.round(pct * 2) / 2)); return pers({ name: (p ? p.n : a < 10 ? W[a] : M[a - 10]) + (k > 99 ? ' ' + (Math.floor(k / 100) + 1) : '') + ' 🤖', av: a, bot: true, pct, rich: Math.round(2000 * Math.pow(10, pct / 22) * (.7 + rnd() * .7)), iq: Math.round(62 + pct * .88), rank: Math.min(17, Math.floor(pct / 100 * 17.5)) }, id); }
/* 100 ta oddiy raqib: ismi, jinsi, avatari, tezligi har xil; professional emas (oʻrtacha oʻyinchidan ~69% yutqazadi) */
const AVF = [140, 142, 143, 149, 150, 151, 152, 153, 154, 155, 156, 157, 158, 159, 160, 161, 162, 163, 164, 165, 166, 167, 169, 170, 171, 172, 173, 174, 175, 176, 177, 178, 179, 180, 181, 183, 184, 187, 188, 189], AVM = [100, 101, 102, 103, 104, 105, 106, 107, 108, 109, 110, 111, 112, 113, 114, 115, 116, 117, 118, 119, 120, 121, 122, 123, 124, 125, 126, 127, 128, 129, 130, 131, 132, 133, 134, 135, 136, 137, 138, 139, 141, 144, 145, 146, 147, 148, 168, 182, 185, 186];   // yangi avatarlar: ayol, erkak
const SW = 'Aziza Barno Charos Dilnoza Durdona Farangiz Feruza Gavhar Gulbahor Gulnoza Hilola Iroda Kamola Komila Laylo Lobar Madina Mahliyo Malika Maftuna Mohira Munisa Nafisa Nargiza Nigora Nilufar Nodira Oydin Ozoda Parizoda Raʻno Robiya Ruxshona Sabina Sadoqat Saida Sevinch Shahnoza Shahzoda Sitora Umida Yulduz Zarina Zebo Zilola Zuhra Asal Binafsha Dilafruz Mavluda'.split(' '), SM = 'Abbos Abdulla Akbar Akmal Alisher Anvar Asadbek Azamat Aziz Bahodir Behruz Bekzod Bobur Botir Davron Diyor Doniyor Eldor Elyor Farrux Fazliddin Hasan Husan Islom Jahongir Jamshid Jasur Javohir Kamron Laziz Mansur Mirzo Murod Nodir Odil Otabek Oybek Ravshan Rustam Sanjar Sardor Sherzod Shohruh Sunnat Temur Ulugʻbek Umid Xurshid Zafar Ziyod'.split(' ');
function soft(k, rnd) { k %= 100; const f = k < 50, j = k % 50, n = OD()?.get(k)?.n || (f ? SW : SM)[j], A = f ? AVF : AVM, x = j % 7; return pers({ name: x === 1 ? n + ' ' + (80 + j) : x === 3 ? n.toLowerCase() + '_' + (f ? 'uz' : j) : x === 5 ? n + ' ' + 'ABDEKMNRSX'[j % 10] + '.' : n, av: String(A[(j * 7 + (f ? 0 : 3)) % A.length]), bot: true, soft: true, g: f ? 'f' : 'm', k: .04 + (j % 5) * .035, pct: 24 + (j * 5) % 15, iq: 84 + (j % 5) * 6 + j % 4, rank: (j * 3) % 8, rich: Math.round(3000 * Math.pow(10, rnd() * 1.6)) }, k); }
const avOk = a => /^\d{1,3}$/.test(String(a)) && (+a < 42 || +a > 99 && +a < 190), avFree = a => avOk(a) && (+a < 20 || +a > 99);
/* Stikerlar (img/st), reaksiyalar, sovgʻalar */
const N30 = p => n => [...Array(n)].map((_, i) => p + i), PK = { s7: N30('m')(30), s8: N30('w')(28), s9: N30('n')(30), s0: N30('v')(28), s1: ['1f44b', '1f44d', '1f602', '1f60e', '1f44f', '1f60d', '1f64f', '1f525', '1f91d', '1f609', '1f618', '1f914', '1f631', '1f622', '1f62d', '1f621', '1f973', '1f4aa', '1f923', '1f61c', '1f608', '1f92f', '1f634', '1f917'], s5: [...Array(16)].map((_, i) => 'y' + i), s6: [...Array(16)].map((_, i) => 'q' + i), s2: ['1f970', '1f607', '1f92d', '1f92b', '1f60f', '1f644', '1f97a', '1f624', '1f92c', '1f921', '1f47b', '1f4a9', '1f929', '1f605', '1f62c', '1f911'], s4: ['1f3c6', '1f451', '1f48e', '1f680', '1f389', '1f4af', '26a1', '1f31f', '2764', '1f494', '1f382', '1f37e', '1f9f8', '2615', '1f440', '1f308'], s3: ['1f981', '1f42f', '1f43a', '1f98a', '1f43c', '1f43b', '1f431', '1f436', '1f435', '1f430', '1f438', '1f989', '1f427', '1f984', '1f99a', '1f422'] };
/* s7, s8 bepul; s9, s0 – oʻshalarning harakatlanadigani, har biri alohida sotib olinadi */
const FREEP = ['s7', 's8'], ANIP = ['s9', 's0'], stOwn = (x, inv) => { const p = String(x).split('-')[0]; return FREEP.includes(p) || (ANIP.includes(p) ? inv.includes('S:' + x) : inv.includes(p)); };
const RX = [['r1', '1f44f', 'x1'], ['r2', '1f525', 'x2'], ['r3', '1f451', 'x3'], ['r4', '1f91d', 'x4'], ['r5', '2615', 'x5'], ['r6', '1f345', 'x6'], ['r7', '1f45e', 'x7'], ['r8', '1f422', 'x8'], ['r9', '1f327', 'x9'], ['ra', '1f9ca', 'xa'], ['rb', '1f490', 'xb'], ['rc', '2764', 'xc'], ['rd', '1f48b', 'xd'], ['re', '1f498', 'xe'], ['rf', '1f388', 'xf']], RXP = 500;
const GF = { g1: '1f339', g2: '1f9f8', g3: '1f382', g4: '1f3c6', g5: '1f981', g6: '1f3ce', g7: '1f40e', g8: '1f985', g9: '1f9a2', ga: '1f409', gb: '1f3f0', gc: '1f680' };
const stOk = x => { const m = /^(s\d)-(\d{1,2})$/.exec(x); return !!m && !!PK[m[1]]?.[m[2]]; }, stF = x => { const [a, b] = String(x).split('-'); return PK[a]?.[b]; };
/* 300 bosqichli missiya. 1–50 avvalgidek; 51 dan 22 xil topshiriq. x: maqsad soni */
const MIS = 300, MK = ['win', 'fast', 'sev', 'clean', 'pts', 'ace', 'lean', 'que', 'six', 'solo', 'hand', 'ten', 'ks', 'eig', 'comeb', 'deep', 'nodraw', 'black', 'red', 'qfin', 'say', 'rush'];
/* Missiya turlari. Asosiysi raqam (1–300); qoʻshimchalari harf bilan: b – botga qarshi 101, c – davlatlar 195, d – 2x2, q – 4x4 (200 tadan) */
const CC = ('uz kz kg tj tm af pk in np bt bd lk mv mm th la kh vn my sg id bn ph tl cn mn kp kr jp ir iq sy lb ps il jo sa kw bh qa ae om ye tr cy ge am az ru by ua md ro bg gr mk al me rs ba hr si hu sk cz pl lt lv ee fi se no dk is ie gb nl be lu de ch li at it sm va mt fr mc ad es pt ma dz tn ly eg sd ss er dj so et ke ug rw bi tz mw mz mg km mu sc zm zw bw na za ls sz ao cd cg ga gq cm cf td ne ng bj tg gh ci bf ml lr sl gn gw gm sn cv mr st ca us mx gt bz sv hn ni cr pa cu jm ht do bs kn ag dm lc vc bb gd tt co ve gy sr ec pe br bo py uy ar cl au nz pg sb vu fj ws to tv ki nr mh fm pw').split(' ');
const MT = { b: 101, c: CC.length, d: 200, q: 200 }, misP = x => { const m = /^([bcdq])(\d{1,3})$/.exec(String(x)); return m ? { k: m[1], L: +m[2], max: MT[m[1]] } : { k: '', L: +x, max: MIS }; };
const misOkId = x => { const p = misP(x); return Number.isInteger(p.L) && p.L >= 1 && p.L <= p.max; };
function mis2(id, { k: T, L }) {
  const z = L - 1, h = (L * 2654435761 >>> 0) / 4294967296, mil = L % 50 === 0 || L === MT[T];
  if (T === 'b') return { id, L, T, n: 2, pct: z, deal: 5 + z % 3, packs: 1, k: 'win', x: 0, mode: 'single', bit: 1000 + z * 200, star: L === 101 ? 25 : z && z % 25 === 0 ? 5 : 0 };
  if (T === 'c') { const n = 2 + (L < 4 ? L - 1 : Math.floor(h * 10)); return { id, L, T, cc: CC[z], n, pct: Math.round(5 + z / (CC.length - 1) * 95), deal: n > 7 ? 5 : 5 + z % 3, packs: 1, k: n > 6 ? 'top3' : 'win', x: 0, mode: 'single', bit: 1500 + z * 120 + n * 200, star: mil ? 10 : 0 }; }
  const ts = T === 'd' ? 2 : 4; return { id, L, T, n: ts * 2, ts, team: 1, pct: L / 2, deal: 5 + z % 3, packs: 1, k: 'team', x: 0, mode: L % 20 === 0 ? '108' : 'single', bit: Math.round((1000 + z * 120) * (ts > 2 ? 1.5 : 1)), star: mil ? 10 : 0 };
}
function mis(L) {
  { const p = misP(L); if (p.k) return mis2(L, p); L = p.L; }
  if (L > 50) {
    const z = L - 51, long = L % 25 === 0, boss = L % 10 === 0, k = long ? 'long' : boss ? 'boss' : MK[(z * 7 + Math.floor(z / 22) * 3) % MK.length], t = z / 250, n = k === 'solo' || k === 'comeb' ? 2 : 2 + (z * 5 + Math.floor(z / 9)) % (z < 80 ? 4 : z < 170 ? 5 : 6);
    const X = { fast: 14 - Math.floor(t * 5), sev: n > 4 ? 1 : 1 + Math.floor(t * 1.9), pts: 14 + Math.floor(t * 14) + (n - 2) * 9, ace: 1 + Math.floor(t * 1.9), lean: 7 - Math.floor(t * 3), que: 1 + Math.floor(t * 1.5), six: 1 + Math.floor(t * 1.9), hand: 10 - Math.floor(t * 3), ten: 1 + Math.floor(t * 1.5), ks: 1, eig: 1 + Math.floor(t * 1.3), comeb: 10 + Math.floor(t * 2), deep: 4 + Math.floor(t * 4), black: 3 + Math.floor(t * 2.9), red: 3 + Math.floor(t * 2.9), rush: n > 3 ? 1 + Math.floor(t * 1.9) : 2 + Math.floor(t * 1.9) }[k] || 0;
    const deal = k === 'fast' || k === 'rush' ? 5 : k === 'deep' || k === 'black' || k === 'red' || k === 'comeb' ? 8 : 5 + (z * 3) % 4;
    return { L, n: long ? Math.min(n, 4) : n, pct: boss ? 100 : Math.min(95, 35 + Math.round((t * 55 + (z % 5) * 3) / 5) * 5), deal: boss ? 7 : deal, packs: ['sev', 'ace', 'six', 'ten', 'eig', 'que'].includes(k) ? 2 : 1, k, x: X, mode: long ? '108' : 'single', bit: 8000 + z * 60 + (long ? 10000 : boss ? 5000 : 0), star: long ? 10 + Math.floor(L / 25) : boss ? 3 : 0 };
  }
  const k = ['m5', 'win', 'fast', 'clean', 'pts'][L % 5], n = L < 9 ? 2 : L < 26 ? 3 : L < 42 ? 4 : 5, long = L % 10 === 0; return { L, n, pct: Math.min(100, 10 + Math.round(L * 1.85 / 5) * 5), deal: L % 5 === 0 ? 7 : 5 + (L > 20 ? 1 : 0), k: long ? 'long' : k === 'm5' ? 'win' : k, x: k === 'fast' ? Math.max(8, 15 - Math.floor(L / 7)) : k === 'pts' ? 8 + Math.floor(L / 4) + (n - 2) * 6 : 0, mode: long ? '108' : 'single', bit: 500 + L * 150 + (long ? 2000 : 0), star: long ? L / 2 : 0 };
}
/* q.ct: yurilgan kartalar [6,7,8,9,10,J,Q,K,A, qora qirol, qora, qizil]; tk: olgan kartalari; mx: qoʻlidagi eng koʻp karta */
function misOk(L, g, i) {
  const m = mis(L), r = g.result, q = g.p[i], u = q.unit; if (!r || !r.over) return false; if (m.k === 'top3') return r.champion === u || g.score.filter((_, k) => k !== u && k !== r.champion && r.add[k] < r.add[u]).length < 2; if (r.champion !== u) return false; const c = q.ct || [], n = k => c[k] || 0;
  switch (m.k) { case 'fast': return (q.tn || 0) <= m.x; case 'clean': return !q.fl; case 'pts': return r.add.reduce((a, x, k) => a + (k === u ? 0 : x), 0) >= m.x; case 'sev': return n(1) >= m.x; case 'ace': return n(8) >= m.x; case 'que': return n(6) >= m.x; case 'six': return n(0) >= m.x; case 'ten': return n(4) >= m.x; case 'eig': return n(2) >= m.x; case 'ks': return n(7) >= m.x; case 'black': return n(10) >= m.x; case 'red': return n(11) >= m.x; case 'lean': return (q.tk || 0) <= m.x; case 'nodraw': return (q.dr || 0) === 0; case 'hand': return (q.mx || 0) <= m.x; case 'comeb': return (q.mx || 0) >= m.x; case 'deep': return g.p.some((o, k) => k !== i && o.hand.length >= m.x); case 'qfin': return r.card !== null && r.card % 9 === 6; case 'say': return !q.uns; case 'rush': return g.p.every((o, k) => k === i || o.hand.length >= m.x); } return true;
}
/* ---------- Oʻyin IQ si: faqat oʻyindagi mahorat reytingi (55–180), 100 dan boshlanadi ----------
   Har oʻyindan keyin oʻsha oʻyindagi ish bahosi chiqadi (qaror, izchillik, xotira, taxmin, muammoga javob) va oʻyinchining OLDINGI bahosi bilan solishtiriladi:
   yaxshilansa 1–5% qoʻshiladi, yomonlashsa 1–5% ayriladi.
   q – dvigatel yozgan hisob: ac/an yurishlar sifati, bs eng uzun xatosiz zanjir, mm eslab qolib yurdi, st raqibni toʻxtatdi, sd yechim qidirib yerdan oldi, ms xato bilan yutqazib berdi, fl jarima */
function iqScore(q, { win = 0, foes = [100], iq = 100 } = {}) {
  const n = q.an || 0; if (n < 2) return null; const cl = (x, a = 0, b = 1) => Math.max(a, Math.min(b, x)), dec = cl(q.ac / n), seq = cl((q.bs ?? n * dec * .7) / n), mem = cl(.45 + (q.mm || 0) * .22), hard = (q.st || 0) + (q.sd || 0), bad = (q.ms || 0) * 1.5 + (q.fl || 0) * .5, sol = hard + bad ? cl((hard + .5) / (hard + bad + .5)) : .6;
  const foe = foes.reduce((a, x) => a + x, 0) / Math.max(1, foes.length), out = win ? cl(.62 + (foe - iq) / 200, .45, 1) : cl(.4 + (foe - iq) / 260, .15, .6); return Math.round((dec * .42 + seq * .16 + mem * .12 + sol * .16 + out * .14) * 1000) / 1000;
}
function iqNext(iq, q, o) {
  const S = iqScore(q, { ...o, iq }); if (S === null) return iq; const base = o.prev > 0 ? o.prev : .42 + (iq - 55) / 125 * .5; let d = (S - base) * 18 + (o.mis ? .3 : 0); if (iq > 140) d -= (iq - 140) * .02; if (iq < 75) d += (75 - iq) * .03;
  if (Math.abs(d) < .35) return iq; d = Math.sign(d) * Math.max(1, Math.min(5, Math.abs(d))); return Math.round(Math.max(55, Math.min(180, iq * (1 + d / 100))) * 10) / 10;
}
/* Orden va medallar: [belgi, kaliti, chegaralari] */
const MED = [['🎖', 'games', [10, 100, 500, 2000, 10000]], ['🏅', 'wins', [5, 50, 250, 1000, 5000]], ['🔥', 'best', [3, 5, 8, 12, 20]], ['👑', 'qs', [1, 10, 50, 200, 1000]], ['🎯', 'mis', [10, 60, 150, 400, 800]], ['🧠', 'iq', [105, 115, 125, 135, 150]]];
const medals = s => MED.map(([e, k, L]) => ({ e, k, lv: L.filter(x => (s[k] || 0) >= x).length, nx: L.find(x => (s[k] || 0) < x) || 0, v: s[k] || 0 }));
const misSum = (m, q) => (m || 0) + Object.keys(MT).reduce((a, k) => a + (q?.[k] || 0), 0);
/* Bot «hisobi»: kuchiga mos oʻyinlar, ball, medallar */
const botStat = x => { const p = x.pct || 0, r = x.rank || 0, g = x.soft ? 30 + p * 9 : Math.round(20 + p * p * .9); return { games: g, wins: Math.round(g * (x.soft ? p / 100 : .2 + p * .005)), best: Math.round(1 + p / 7), qs: Math.round(g / 30), mis: Math.round(p * p / 25), iq: x.iq || 80, ball: r < 11 ? RANKS[r][1] + 40 + p * 3 : 27000 + p * 900 }; };
/* Darajali botlar: IQ 0 dan 200+ gacha, har biri oʻz ismi bilan. 200 – «Yengilmas» */
const LVN = ['Loqayd', 'Endi kelgan', 'Shoshqaloq', 'Xayolparast', 'Omadga ishongan', 'Havaskor', 'Choyxona mehmoni', 'Qiziquvchan', 'Sinchkov', 'Choʻrtkesar', 'Hisobdon', 'Ziyrak', 'Mergan', 'Ayyor tulki', 'Strateg', 'Grossmeyster', 'Bashoratchi', 'Sirdon', 'Daho', 'Afsona', 'Yengilmas'], LVA = [118, 143, 121, 150, 104, 156, 133, 161, 127, 172, 110, 165, 138, 178, 114, 182, 169, 186, 130, 188, 41];
const lvOk = q => Number.isInteger(q) && q >= 0 && q <= 200 && q % 10 === 0, lvBot = (q, rnd = Math.random, i = 0) => { const k = q / 10; return pers({ name: LVN[k] + ' 🤖', av: String(LVA[k]), bot: true, lv: q, iq: q, pct: Math.round(q / 2), rank: Math.min(17, Math.round(q / 200 * 17)), rich: Math.round(2000 * Math.pow(10, q / 42) * (.7 + rnd() * .7)) }, ((q === 200 ? 57 : k % 2 ? k * 2 + 1 : 50 + k * 2) + i * 37) % 100); };
/* 300 tasi qoʻlda tanlangan, qolgani oraliq pogʻonalar: jami roppa-rosa 1000 */
const ACHN = 1000, STP = [1, 2, 3, 4, 5, 6, 7, 8, 10, 12, 15, 18, 20, 25, 30, 35, 40, 45, 50, 60, 70, 75, 80, 90], NICE = [...STP, ...[1, 1.25, 1.5, 1.75, 2, 2.5, 3, 3.5, 4, 5, 6, 7.5, 9].flatMap(x => [100, 1e3, 1e4, 1e5, 1e6, 1e7, 1e8].map(m => x * m))].filter(Number.isInteger).sort((a, b) => a - b), CAPS = { rank: 0, m3: 101, cc: 195, misn: 996, iq: 180, wch: 30, yn: 50 };
function more(o) {
  const G = new Map(); for (const a of o) { const k = a.k + '|' + (a.x ?? ''); if (!G.has(k)) G.set(k, []); G.get(k).push(a); } const Q = [...G.values()].map(L => { const h = new Set(L.map(a => a.n)), mx = Math.max(...h), top = CAPS[L[0].k] ?? mx * 5; return { L, c: NICE.concat(L[0].k === 'iq' ? [101, 102, 103, 107, 112, 117, 122, 127, 135, 145, 155, 160, 165, 170, 175, 180] : []).filter(n => !h.has(n) && n >= (L[0].k === 'iq' ? 101 : 1) && n <= top && (L[0].k !== 'bit' || n >= 15000)) }; });
  let n = o.length; for (let r = 0; n < ACHN && r < 200; r++) for (const q of Q) { if (n >= ACHN || !q.c.length) continue; const i = Math.floor((r * .618 % 1) * q.c.length), v = q.c.splice(i, 1)[0]; q.L.push({ ...q.L[0], n: v }); n++; } return Q.flatMap(q => q.L.sort((a, b) => a.n - b.n));
}
/* 300 ta yutuq: u – hisob, s – oʻyin statistikasi (tahlil), yn – Yengilmasni necha marta yenggan */
function achv(u, s, yn) {
  const c = s.c || {}, o = [], F = (e, k, v, L, x) => { for (const n of L) o.push({ e, k, v: v || 0, n, x }); }, q = u.mq || {};
  F('🃏', 'games', u.games, [1, 10, 50, 100, 250, 500, 1000, 2000, 5000, 10000]); F('🏅', 'wins', u.wins, [1, 5, 10, 25, 50, 100, 250, 500, 1000, 2500, 5000]); F('🔥', 'best', u.best, [2, 3, 5, 7, 10, 12, 15, 20, 25]); F('⏰', 'hours', Math.floor((u.ms || 0) / 36e4) / 10, [1, 5, 10, 25, 50, 100, 250]); F('💰', 'bit', u.bit, [25000, 50000, 100000, 500000, 1e6, 1e7, 1e8]); F('👸', 'qs', u.qs, [1, 5, 10, 25, 50, 100, 200, 500]); F('👥', 'ref', u.refn, [1, 3, 5, 10, 20, 50, 100]); F('🧠', 'iq', Math.round(u.iq || 0), [105, 110, 115, 120, 125, 130, 140, 150]); F('🎖', 'rank', u.rank, [1, 2, 3, 4, 5, 6, 7, 8, 9, 10]);
  F('🎯', 'a90', c.a90, [1, 5, 10, 25, 50, 100, 250, 500]); F('💯', 'pf', s.pf, [1, 3, 5, 10, 25, 50, 100, 200]); F('🧼', 'nf', c.nf, [1, 5, 10, 25, 50, 100, 250, 500]); F('🤝', 'wt', c.wt, [1, 5, 10, 25, 50, 100, 250]); F('👨‍👩‍👧‍👦', 'w4', c.w4, [1, 5, 10, 25, 50, 100, 250]); F('🏆', 'wtour', c.w_tour, [1, 3, 5, 10, 25, 50, 100]); F('👑', 'wch', c.w_champ, [1, 3, 10]); F('⚡', 'wq', c.w_quick, [1, 10, 50, 100, 250, 500]); F('⏳', 'wl', c.w_long, [1, 3, 10, 25]);
  for (let l = 0; l < 200; l += 10) F('🤖', 'lv', c['lv' + l], [1, 10], l); F('🌟', 'yn', yn, [1, 3, 10]);
  [6, 7, 8, 9, 10, 11, 12, 13, 14].forEach((_, r) => F(['6️⃣', '7️⃣', '8️⃣', '9️⃣', '🔟', '🎩', '👸', '🤴', '🅰️'][r], 'k', c['k' + r], [10, 50, 100, 500, 1000, 5000], r)); F('🛑', 'st', c.st, [1, 10, 50, 100, 250, 500]); F('🫳', 'tk', c.tk, [50, 250, 1000, 5000]);
  F('🥇', 'tacc', c.t_acc, [1, 5, 25, 50, 100]); F('💨', 'tfast', c.t_fast, [1, 5, 25, 50, 100]); F('🐘', 'tmem', c.t_mem, [1, 5, 25, 50, 100]); F('✨', 'tclean', c.t_clean, [1, 5, 25, 50, 100]); F('🌧', 'ul', s.ul, [1, 5, 10, 25, 50, 100]); F('📜', 'rl', c.rl, [1, 5, 10, 25]); F('🔎', 'd', s.d, [500, 2500, 10000]);
  F('🧩', 'misn', u.misn, [1, 10, 25, 50, 100, 200, 400, 600, 800, 996]); F('🌍', 'cc', q.c, [5, 25, 50, 100, 150, 195]); F('🎁', 'gn', u.gn, [1, 5, 10, 25, 50, 100]); F('🔮', 'm3', q.b, [10, 50, 101]); return more(o);
}
const mixPct = rnd => 10 + Math.floor(rnd() * 19) * 5;
/* Unvonlar: ball boʻyicha; mayordan yuqorisi faqat yulduzga */
const RANKS = [['Oddiy askar', 0], ['Katta askar', 100], ['Kichik serjant', 300], ['Serjant', 700], ['Katta serjant', 1500], ['Starshina', 3000], ['Praporshik', 5000], ['Kichik leytenant', 8000], ['Leytenant', 12000], ['Katta leytenant', 18000], ['Kapitan', 27000], ['Mayor', 0, 150], ['Podpolkovnik', 0, 300], ['Polkovnik', 0, 600], ['General-mayor', 0, 1200], ['General-leytenant', 0, 2400], ['General-polkovnik', 0, 4500], ['Armiya generali', 0, 9000]];
const rankOf = (ball, paid, till, now) => { let r = 0; for (let i = 0; i < 11; i++) if (ball >= RANKS[i][1]) r = i; return paid > 10 && till > now ? paid : r; };
const RENT = [[1, .1], [7, .4], [30, 1]];      // kun, narx ulushi
/* Doʻkon: id, turi, narx (b = soʻm(bit), s = yulduz) */
const ITEMS = [
  ...[['f1', 3000], ['f2', 8000], ['f3', 20000], ['f4', 50000], ['f5', 0, 60], ['f6', 0, 150], ['f7', 0, 300], ['f8', 0, 600]].map(([id, b, s]) => ({ id, k: 'frame', b, s: s || 0 })),
  ...[['b1', 0], ['b2', 2000], ['b3', 5000], ['b4', 10000], ['b5', 25000], ['b6', 0, 80], ['b7', 0, 160], ['b8', 0, 300]].map(([id, b, s]) => ({ id, k: 'back', b, s: s || 0 })),
  ...[['s1', 0, 20], ['s5', 0, 25], ['s6', 0, 25], ['s2', 0, 20], ['s4', 0, 30], ['s3', 0, 40]].map(([id, b, s]) => ({ id, k: 'stick', b, s: s || 0 })),
  ...[['g1', 500], ['g2', 1500], ['g3', 5000], ['g4', 15000], ['g5', 0, 20], ['g6', 0, 60], ['g7', 0, 100], ['g8', 0, 150], ['g9', 0, 200], ['ga', 0, 400], ['gb', 0, 600], ['gc', 0, 1000]].map(([id, b, s]) => ({ id, k: 'gift', b, s: s || 0 }))
];
/* Pullik avatarlar: 20–30 ayollar, 31–41 erkaklar. AVT: nomining kaliti */
for (const p of ['s9', 's0']) PK[p].forEach((_, i) => ITEMS.push({ id: `S:${p}-${i}`, k: 'anim', b: 0, s: 10 }));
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
const TASKS = [['play', 3, 300], ['win', 2, 500], ['big', 1, 300], ['inv', 1, 1000]];
const refSum = n => n <= 0 ? 0 : n === 1 ? 10000 : n === 2 ? 25000 : n === 3 ? 40000 : n === 4 ? 45000 : n * 10000;
const BOOST = { n: 200, s: 20, max: 1000 };    // kunlik reytingga ⭐ ball: 200 ball = 20 yulduz, kuniga koʻpi 1000
const ECO = { start: 10000, free: 500, vip: 10000, org: 30, rate: 1000 };
const SHARE = 1000;
const api = { pers, ACHN, FREEP, ANIP, stOwn, iqScore, achv, LVN, lvOk, lvBot, CC, MT, misP, misOkId, iqNext, MED, medals, misSum, botStat, SHARE, soft, avOk, avFree, AVF, AVM, PK, RX, RXP, GF, stOk, stF, MIS, MK, mis, misOk, ECO, AVT, EMO, bot, mixPct, RANKS, rankOf, RENT, ITEMS, SKU, feePct, PRIZE, DAILY, TASKS, refSum, BOOST };
if (typeof module !== 'undefined') module.exports = api; root.CAT = api;
})(typeof self !== 'undefined' ? self : globalThis);
