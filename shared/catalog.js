/* Yutuqlar, buyumlar, sovg'alar: server va menyu bitta ro'yxatdan o'qiydi. Tangalar faqat o'yin ichida, pulga sotilmaydi. */
(function (root, f) { if (typeof module === 'object' && module.exports) module.exports = f(); else root.Catalog = f(); }(typeof self !== 'undefined' ? self : this, function () {
  'use strict';
  const A = (id, name, stat, need, coins, icon) => ({ id, name, stat, need, coins, icon });
  const ACH = [A('w1', 'Ilk g‘alaba', 'wins', 1, 100, 'kubok'), A('w10', '10 marta g‘olib', 'wins', 10, 300, 'kubok'), A('w50', '50 marta g‘olib', 'wins', 50, 1000, 'kubok'), A('w200', '200 marta g‘olib', 'wins', 200, 3000, 'kubok'), A('w1000', '1 000 marta g‘olib', 'wins', 1000, 10000, 'kubok'),
    A('g10', '10 ta o‘yin', 'games', 10, 150, 'raketka'), A('g100', '100 ta o‘yin', 'games', 100, 800, 'raketka'), A('g500', '500 ta o‘yin', 'games', 500, 2500, 'raketka'), A('g2000', '2 000 ta o‘yin', 'games', 2000, 8000, 'raketka'),
    A('r10', '10 zarbali almashuv', 'rally', 10, 150, 'top'), A('r25', '25 zarbali almashuv', 'rally', 25, 500, 'top'), A('r50', '50 zarbali almashuv', 'rally', 50, 1500, 'top'), A('r100', '100 zarbali almashuv', 'rally', 100, 5000, 'top'),
    A('s10', '10 ta kuchli zarba', 'smash', 10, 150, 'olov'), A('s100', '100 ta kuchli zarba', 'smash', 100, 700, 'olov'), A('s1000', '1 000 ta kuchli zarba', 'smash', 1000, 4000, 'olov'),
    A('k3', 'Ketma-ket 3 g‘alaba', 'bestStreak', 3, 250, 'yulduz'), A('k7', 'Ketma-ket 7 g‘alaba', 'bestStreak', 7, 1000, 'yulduz'), A('k15', 'Ketma-ket 15 g‘alaba', 'bestStreak', 15, 4000, 'yulduz'), A('z1', 'Quruq hisobda yutish', 'shutouts', 1, 500, 'yulduz'),
    A('f1', 'Birinchi do‘st', 'friends', 1, 100, 'dost'), A('f5', '5 ta do‘st', 'friends', 5, 400, 'dost'), A('f20', '20 ta do‘st', 'friends', 20, 1500, 'dost'),
    A('t1', 'Birinchi turnir', 'tours', 1, 200, 'jadval'), A('tw1', 'Turnir g‘olibi', 'tourWins', 1, 1000, 'jadval'), A('tw5', '5 ta turnir g‘olibi', 'tourWins', 5, 5000, 'jadval'), A('b20', 'Botni 20 marta yutish', 'botWins', 20, 400, 'bot'),
    A('d7', '7 kun ketma-ket kirish', 'dayBest', 7, 700, 'sovga'), A('e1200', 'Reyting 1 200', 'topRating', 1200, 800, 'daraja'), A('e1500', 'Reyting 1 500', 'topRating', 1500, 3000, 'daraja')];
  const I = (id, kind, name, price, color) => ({ id, kind, name, price, color });
  const ITEMS = [I('rk_red', 'racket', 'Qizil', 0, '#d21f35'), I('rk_blue', 'racket', 'Moviy', 0, '#0284c7'), I('rk_green', 'racket', 'Yashil', 0, '#10b981'), I('rk_gold', 'racket', 'Oltin', 0, '#f59e0b'), I('rk_black', 'racket', 'Qora', 0, '#18181b'), I('rk_violet', 'racket', 'Binafsha', 800, '#7c3aed'), I('rk_pink', 'racket', 'Pushti', 800, '#ec4899'), I('rk_mint', 'racket', 'Yalpiz', 1500, '#5eead4'),
    I('tb_blue', 'table', 'Moviy', 0, '#17508c'), I('tb_green', 'table', 'Yashil', 500, '#1c6b4a'), I('tb_navy', 'table', 'Tungi', 1200, '#14213d'), I('tb_wine', 'table', 'Olcha', 1200, '#6d1f33'), I('tb_grey', 'table', 'Grafit', 2000, '#3a4048'),
    I('fl_red', 'floor', 'Qizil', 0, '#7d2a2c'), I('fl_green', 'floor', 'Yashil', 900, '#2c5a42'), I('fl_blue', 'floor', 'Ko‘k', 900, '#28456b'), I('fl_grey', 'floor', 'Kulrang', 900, '#55585c'),
    I('fr_none', 'frame', 'Hoshiyasiz', 0, 'transparent'), I('fr_white', 'frame', 'Oq chiziq', 300, '#f4f6f5'), I('fr_orange', 'frame', 'To‘p', 1000, '#ff8a1f'), I('fr_gold', 'frame', 'Oltin', 4000, '#e8b93e'), I('fr_champ', 'frame', 'Chempion', -1, '#7fe0ff')];
  const DAILY = [200, 250, 300, 400, 500, 650, 1500], FREE_MS = 4 * 3600e3, FREE = 150;
  const TASKS = [{ id: 'play', name: '3 ta o‘yin o‘ynang', stat: 'play', need: 3, coins: 200 }, { id: 'win', name: '1 marta yuting', stat: 'win', need: 1, coins: 200 }, { id: 'rally', name: '8 zarbali almashuv qiling', stat: 'rally', need: 8, coins: 150 }], TASK_ALL = 250;
  const AVATARS = 12, FEES = [0, 100, 500, 1000], SCORES = [5, 7, 11, 21], GIFTS = [0, 500, 1000, 5000];
  const level = (xp) => Math.floor(Math.sqrt(Math.max(0, xp) / 60)) + 1, levelAt = (l) => 60 * (l - 1) * (l - 1);
  const PROTO = 1; // server va ilova mosligi: xabarlar o'zgarsa oshiriladi
  return { PROTO, ACH, ITEMS, DAILY, FREE_MS, FREE, TASKS, TASK_ALL, AVATARS, FEES, SCORES, GIFTS, level, levelAt };
}));
