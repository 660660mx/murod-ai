/* Botlarning gapi: telefonda ham, serverda ham shu fayl. Internetsiz, kalitsiz. Vaziyatga qarab stiker yoki soʻz tanlaydi, yozganga javob beradi.
   Soʻz oʻrniga kalit qaytadi («b», kalit:raqam), matnni har kim oʻz tilida koʻradi (i18n20: GAPS) */
(function (root) {
'use strict';
const N = { hi: 6, win: 7, lose: 7, hit: 7, ouch: 7, one: 5, worry: 6, slow: 5, miss: 5, unl: 6, lucky: 5, idle: 6, think: 5, r_hi: 5, r_how: 5, r_bot: 4, r_gg: 5, r_laugh: 5, r_bad: 5, r_thx: 4, r_bye: 4, r_tip: 5, r_love: 4, r_name: 3, r_luck: 4, r_yes: 4, r_no: 4, r_ask: 6, r_any: 9, r_call: 4, r_again: 4 };
const ST = { hi: [0, 23, 8], win: [16, 3, 17, 18], lose: [13, 4, 8, 6], hit: [20, 3, 19, 9], ouch: [12, 14, 15, 21], one: [3, 9, 7], worry: [12, 11, 6], slow: [22, 11], miss: [2, 18, 11], unl: [14, 13, 21], lucky: [7, 16, 3], idle: [11, 22, 9], think: [11], r_hi: [0, 23], r_gg: [8, 4], r_laugh: [2, 18], r_bad: [13, 11], r_thx: [6, 23], r_love: [5, 9], r_luck: [1, 6], r_bye: [0] };
const CYR = { а: 'a', б: 'b', в: 'v', г: 'g', д: 'd', е: 'e', ё: 'yo', ж: 'j', з: 'z', и: 'i', й: 'y', к: 'k', л: 'l', м: 'm', н: 'n', о: 'o', п: 'p', р: 'r', с: 's', т: 't', у: 'u', ф: 'f', х: 'x', ц: 's', ч: 'ch', ш: 'sh', щ: 'sh', ъ: '', ы: 'i', ь: '', э: 'e', ю: 'yu', я: 'ya', ў: 'o', қ: 'q', ғ: 'g', ҳ: 'h' };
const norm = s => ' ' + String(s).toLowerCase().replace(/[а-яёўқғҳ]/g, c => CYR[c] ?? c).replace(/[ʻʼ‘’'`´]/g, '').replace(/[^\p{L}\p{N}?]+/gu, ' ').trim() + ' ';
/* tartib muhim: birinchi mos kelgani olinadi */
const RE = [['r_bot', /bot|robot|kompyuter|kompyutr|computer|sun.?iy|odammi|odammis|chelovek|human|real(mi|miz)|봇|사람/], ['r_bad', / (ahmoq|tentak|jinni|yomon|durak|tupoy|idiot|stupid|noob|axmoq|yutqaz|lox|firibgar|cheat|바보|dumm)/], ['r_again', /yana (oyna|bir)|qayta|eshyo|yesho|again|revansh|rematch|한 판 더|nochmal/], ['r_call', /qongiroq|ovoz|eshit|mikrofon|kamera|zvon|call|voice|전화|anruf/], ['r_how', /qalay|qande|qanday|yaxshimi|ishlar|tuzuk|kak del|kak ti|how are|how r|sup |어떻게|wie geht/], ['r_hi', / (salom|assalom|asalom|slm|privet|zdravst|hello|hi|hey|안녕|hallo)/], ['r_name', /isming|kimsan|kimsiz|kto ti|kak zovut|your name|who are|이름|wer bist/], ['r_thx', /rahmat|raxmat|spasib|thank|thx|고마|감사|danke/], ['r_bye', / (xayr|hayr|paka|poka|bye|korishguncha|잘가|tschu)/], ['r_gg', /gg|zor|barakalla|ofarin|qoyil|molodes|krasav|well played|nice|good game|잘했|gut gespielt/], ['r_laugh', /(ha){2,}|(xa){2,}|(xi){2,}|lol|kulgi|smeshno|ㅋㅋ|ㅎㅎ/], ['r_love', /sevaman|yaxshi kora|lyublyu|love|사랑|liebe/], ['r_tip', /maslahat|nima yur|orgat|yordam|sovet|pomog|help|advice|tip |도와|hilf/], ['r_luck', /omad|udach|luck|행운|gluck/], ['r_no', / (yoq|net|no|nope|아니|nein) /], ['r_yes', / (ha|xa|xop|boldi|ok|okay|da|yes|네|응|ja) /], ['r_ask', /\?/]];
const intent = x => { const s = norm(x); for (const [k, r] of RE) if (r.test(s)) return k; return 'r_any'; };
const pick = (k, rnd, last) => { let n = Math.floor(rnd() * N[k]); if (last === k + ':' + n) n = (n + 1) % N[k]; return k + ':' + n; };
/* m – shu botning xotirasi {t, k}. Qaytadi: {k:'s'|'b', x} yoki null */
const make = (k, m, rnd) => { const st = ST[k]; if (st && rnd() < .42) return { k: 's', x: 's1-' + st[Math.floor(rnd() * st.length)] }; const x = pick(k, rnd, m.k); m.k = x; return { k: 'b', x }; };
/* Oʻyin voqealaridan bittasiga munosabat. ev: dvigatel voqealari, g: oʻyin, S: oʻrindiqlar, M: {bot: xotira}, now: ms. Qaytadi: [{i, k, x, d}] */
function react(ev, g, S, M, now, rnd = Math.random) {
  const A = [], bots = S.map((x, i) => x.bot && !x.mute && (g.active(i) || g.phase !== 'play') ? i : -1).filter(i => i >= 0); if (!bots.length) return A; const crowd = Math.max(1, bots.length / 2.5);
  const say = (i, k, p, gap = 14e3) => { const m = M[i] ||= { t: 0 }; if (now - m.t < gap || now - (M.t || 0) < 3500 || rnd() > p / crowd) return; m.t = M.t = now; A.push({ i, ...make(k, m, rnd), d: 700 + rnd() * 1700 }); }, un = i => g.p[i].unit;
  for (const e of ev) {
    if (e.t === 'deal') { if (g.round < 2) say(bots[Math.floor(rnd() * bots.length)], 'hi', .8 * crowd, 0); continue; }
    if (e.t === 'take') { const n = e.cards ? e.cards.length : e.n || 0; if (['unsaid', 'false', 'wrong', 'early'].includes(e.why)) { const b = bots.find(i => un(i) !== un(e.i)); if (b !== undefined && b !== e.i) say(b, 'miss', .4); } else if (n >= 2) { if (S[e.i].bot) say(e.i, n > 3 ? 'ouch' : 'unl', n > 3 ? .8 : .3); else { const b = bots.filter(i => un(i) !== un(e.i)); if (b.length) say(b[Math.floor(rnd() * b.length)], 'hit', n > 3 ? .7 : .3); } } }
    if (e.t === 'say' && !S[e.i].bot) { const b = bots.filter(i => un(i) !== un(e.i)); if (b.length) say(b[Math.floor(rnd() * b.length)], 'worry', .5); }
    if (e.t === 'play' && S[e.i].bot && g.p[e.i].hand.length === 1) say(e.i, 'one', .35); if (e.t === 'time' && !S[e.i].bot) say(bots[0], 'slow', .5);
  }
  if (g.phase !== 'play' && g.result && M.r !== g.round) { M.r = g.round; const w = g.result.unit, W = bots.filter(i => un(i) === w), L = bots.filter(i => un(i) !== w); if (W.length) say(W[0], 'win', .9 * crowd, 0); else if (L.length) say(L[Math.floor(rnd() * L.length)], 'lose', .9 * crowd, 0); }
  return A;
}
/* jimlik choʻzilsa yoki odam uzoq oʻylasa */
function quiet(g, S, M, now, wait, rnd = Math.random) { const bots = S.map((x, i) => x.bot && !x.mute ? i : -1).filter(i => i >= 0); if (!bots.length || wait < 14e3) return null; const i = bots[Math.floor(rnd() * bots.length)], m = M[i] ||= { t: 0 }; if (now - (M.t || 0) < 25e3 || rnd() > .5) return null; m.t = M.t = now; return { i, ...make(rnd() < .6 ? 'slow' : 'idle', m, rnd), d: 300 }; }
/* odam yozganiga javob: bitta bot, 1–4 soniyadan keyin */
function reply(x, S, M, now, rnd = Math.random) {
  const bots = S.map((q, i) => q.bot && !q.mute ? i : -1).filter(i => i >= 0); if (!bots.length || now - (M.q || 0) < 2500) return null; const s = norm(x), named = bots.find(i => { const n = norm(S[i].name).trim().split(' ')[0]; return n.length > 2 && s.includes(' ' + n); }), hum = S.filter(q => !q.bot && !q.quit).length; if (named === undefined && hum > 1 && rnd() > .35) return null;
  const i = named ?? bots[Math.floor(rnd() * bots.length)], m = M[i] ||= { t: 0 }, k = intent(x); M.q = M.t = m.t = now; const r = make(k, m, k === 'r_bot' || k === 'r_name' ? () => .99 * rnd() * .57 + .43 : rnd); return { i, ...r, d: 1000 + rnd() * 2600 };
}
/* stikerga javob */
const sticker = (S, M, now, rnd = Math.random) => { const bots = S.map((q, i) => q.bot && !q.mute ? i : -1).filter(i => i >= 0); if (!bots.length || now - (M.q || 0) < 5000 || rnd() > .5) return null; M.q = M.t = now; return { i: bots[Math.floor(rnd() * bots.length)], k: 's', x: 's1-' + [2, 9, 1, 19, 18, 23, 3][Math.floor(rnd() * 7)], d: 900 + rnd() * 1500 }; };
const api = { react, quiet, reply, sticker, intent, N, ok: x => { const m = /^(\w+):(\d+)$/.exec(x); return !!m && +m[2] < (N[m[1]] || 0); } }; if (typeof module !== 'undefined') module.exports = api; root.GAP = api;
})(typeof self !== 'undefined' ? self : globalThis);
