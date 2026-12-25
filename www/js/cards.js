/* Kartalar, orqa naqshlar, avatarlar va belgilar */
(function () {
'use strict';
const { suitOf, rankOf } = E108, RN = ['6', '7', '8', '9', '10', 'J', 'Q', 'K', 'A'];
const S = ['M50 4C40 24 8 40 8 64c0 14 10 22 21 22 8 0 14-4 18-10-1 9-4 15-10 20h26c-6-5-9-11-10-20 4 6 10 10 18 10 11 0 21-8 21-22C92 40 60 24 50 4Z', 'M50 94C40 76 6 58 6 32 6 17 17 8 29 8c10 0 17 6 21 14 4-8 11-14 21-14 12 0 23 9 23 24 0 26-34 44-44 62Z', 'M50 5a21 21 0 0 0-17 33 21 21 0 1 0 12 35c-1 10-4 17-10 23h30c-6-6-9-13-10-23a21 21 0 1 0 12-35A21 21 0 0 0 50 5Z', 'M50 3C60 22 72 38 88 50 72 62 60 78 50 97 40 78 28 62 12 50 28 38 40 22 50 3Z'];
const suit = (s, cls = '') => `<svg class="su s${s} ${cls}" viewBox="0 0 100 100" aria-hidden="true"><path d="${S[s]}"/></svg>`;
const X = [27, 50, 73], P = {
  6: [[0, 20], [2, 20], [0, 50], [2, 50], [0, 80], [2, 80]], 7: [[0, 20], [2, 20], [1, 35], [0, 50], [2, 50], [0, 80], [2, 80]], 8: [[0, 20], [2, 20], [1, 35], [0, 50], [2, 50], [1, 65], [0, 80], [2, 80]],
  9: [[0, 18], [2, 18], [0, 39], [2, 39], [1, 50], [0, 61], [2, 61], [0, 82], [2, 82]], 10: [[0, 18], [2, 18], [1, 28.5], [0, 39], [2, 39], [0, 61], [2, 61], [1, 71.5], [0, 82], [2, 82]] };
const NAME = c => RN[rankOf(c)] + '♠♥♣♦'[suitOf(c)];
function face(c) {
  const s = suitOf(c), r = rankOf(c), n = RN[r], cor = `<b>${n}</b>${suit(s)}`;
  const mid = r > 4 && r < 8 ? `<img src="img/${'jqk'[r - 5]}${'shcd'[s]}.webp" alt="" draggable="false">` : r === 8 ? `<i class="ace">${suit(s)}</i>` : P[n].map(([x, y]) => `<i style="left:${X[x]}%;top:${y}%"${y > 50 ? ' class="dn"' : ''}>${suit(s)}</i>`).join('');
  return `<span class="cr s${s}">${cor}</span><span class="mid">${mid}</span><span class="cr br s${s}">${cor}</span>`;
}
const card = (c, cls = '', attr = '') => `<div class="card ${cls}" ${attr}>${face(c)}</div>`;

/* Girih naqshi: sakkiz qirrali yulduz */
const star = (x, y, r, q = .5, n = 8, a = 0) => { let d = ''; for (let i = 0; i < n * 2; i++) { const R = i % 2 ? r * q : r, t = a + Math.PI * i / n - Math.PI / 2; d += (i ? 'L' : 'M') + (x + R * Math.cos(t)).toFixed(1) + ' ' + (y + R * Math.sin(t)).toFixed(1); } return d + 'Z'; };
const BACK = [['#8d1527', '#e8b44a'], ['#10403f', '#dcc48a'], ['#1b2a5c', '#c9b27a'], ['#241a20', '#d2653a'], ['#5b2160', '#e9c0a0'], ['#c98a1b', '#4a1220']];
const uri = s => `url("data:image/svg+xml,${encodeURIComponent(s)}")`;
const back = k => { const [a, b] = BACK[k] || BACK[0]; let g = ''; for (let y = 0; y <= 150; y += 25) for (let x = 0; x <= 100; x += 25) g += `<path d="${star(x, y, 12.5, .72)}"/><path d="${star(x, y, 5.5, .45)}" fill="${b}" stroke="none"/>`;
  return uri(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 150"><rect width="100" height="150" fill="#fffaf0"/><svg x="6" y="6" width="88" height="138" viewBox="6 6 88 138"><rect width="100" height="150" fill="${a}"/><g fill="none" stroke="${b}" stroke-width=".9" opacity=".75">${g}</g><circle cx="50" cy="75" r="23" fill="${a}" stroke="${b}" stroke-width="1.6"/><path d="${star(50, 75, 19, .76)}" fill="none" stroke="${b}" stroke-width="1.2"/><path d="${star(50, 75, 13, .5)}" fill="${b}"/></svg></svg>`); };

/* Avatarlar: odam oʻrniga naqshli nishonlar */
const AV = [['#a81e34', '#ffe2a8', 0], ['#0f5a56', '#ffd98a', 1], ['#c57a12', '#3b0f1b', 2], ['#27397d', '#f3d9b0', 3], ['#5a2465', '#ffcfb0', 4], ['#1d6f8c', '#fff0cf', 5], ['#7a2b14', '#ffc46b', 6], ['#2d2a33', '#e7b95a', 7], ['#87123f', '#f6e6d2', 8], ['#3f5b1e', '#ffe9a6', 9], ['#a3401f', '#fff1d8', 10], ['#143d6b', '#ffb98a', 11]];
const motif = k => k < 4 ? `<g transform="translate(26 25) scale(.48)"><path d="${S[k]}"/></g>` : k === 4 ? `<path d="${star(50, 50, 25, .5, 8)}"/>` : k === 5 ? `<path d="${star(50, 50, 26, .62, 12)}"/><circle cx="50" cy="50" r="8" fill="var(--a)"/>`
  : k === 6 ? '<path d="M50 28c14 0 23 10 23 23S62 75 50 75 27 64 27 51s9-23 23-23Z"/><path d="m41 31 2-11 7 6 7-6 2 11Z"/><g fill="var(--a)"><circle cx="50" cy="45" r="4"/><circle cx="42" cy="54" r="4"/><circle cx="58" cy="54" r="4"/><circle cx="50" cy="63" r="4"/></g>'
  : k === 7 ? '<path d="M27 66 24 36l14 12 12-20 12 20 14-12-3 30Z"/><path d="M28 70h44v5H28z"/>' : k === 8 ? '<path d="M50 74V48" stroke="var(--b)" stroke-width="4"/><path d="M50 50c-14 0-17-12-15-24 5 2 8 5 9 8 1-4 3-8 6-11 3 3 5 7 6 11 1-3 4-6 9-8 2 12-1 24-15 24Z"/><path d="M50 74c-3-10-11-14-19-14 1 9 8 15 19 14Zm0 0c3-10 11-14 19-14-1 9-8 15-19 14Z"/>'
  : k === 9 ? '<path d="M58 26a25 25 0 1 0 15 36 20 20 0 1 1-15-36Z"/><path d="' + star(66, 42, 8, .45, 5) + '"/>' : k === 10 ? '<path d="M50 24 76 72H24Z" fill="none" stroke="var(--b)" stroke-width="5"/><path d="M50 42 63 66H37Z"/>' : '<path d="M22 56q14-22 28-6 14-16 28 6-15-8-24 4l-4 14-4-14q-9-12-24-4Z"/>';
const avatar = (a, cls = '') => typeof a === 'string' ? `<span class="av ${cls}"><img src="${a.startsWith('data:image/') ? a : ''}" alt=""></span>` : (() => { const [x, y, m] = AV[a % 12]; return `<span class="av ${cls}"><svg viewBox="0 0 100 100" style="--a:${x};--b:${y}"><rect width="100" height="100" fill="${x}"/><path d="${star(50, 50, 46, .84)}" fill="none" stroke="${y}" stroke-width="1.6" opacity=".55"/><path d="${star(50, 50, 39, .88, 16)}" fill="none" stroke="${y}" stroke-width=".8" opacity=".5"/><g fill="${y}">${motif(m)}</g></svg></span>`; })();

/* Boʻlim belgilari */
const G = '#e8a92f', G2 = '#b97812', W = '#fff6e2', RD = '#d2354a', BL = '#3f8fd0', GR = '#38a27c';
const IC = {
  tour: `<path d="M14 12H6c0 12 5 17 12 18M50 12h8c0 12-5 17-12 18" fill="none" stroke="${G2}" stroke-width="4"/><path d="M14 7h36c0 18-4 31-18 31S14 25 14 7Z" fill="${G}"/><path d="M20 11h6c0 10 1 16 5 22-8-3-11-11-11-22Z" fill="${W}" opacity=".6"/><path d="M28 37h8v10h-8z" fill="${G2}"/><path d="M19 47h26v9H19z" fill="#7b1626"/>`,
  friends: `<circle cx="22" cy="21" r="10" fill="${BL}"/><path d="M4 54c0-13 7-21 18-21s18 8 18 21Z" fill="${BL}"/><circle cx="43" cy="24" r="9" fill="${GR}"/><path d="M27 54c0-12 6-19 16-19s17 7 17 19Z" fill="${GR}"/>`,
  stats: `<rect x="7" y="34" width="13" height="22" rx="2" fill="${BL}"/><rect x="25.500" y="20" width="13" height="36" rx="2" fill="${G}"/><rect x="44" y="8" width="13" height="48" rx="2" fill="${RD}"/>`,
  ach: `<path d="M18 4h12l4 20-10 6ZM46 4H34l-4 20 10 6Z" fill="${RD}"/><circle cx="32" cy="41" r="18" fill="${G}"/><circle cx="32" cy="41" r="13" fill="none" stroke="${G2}" stroke-width="2"/><path d="${star(32, 41, 10, .45, 5)}" fill="${W}"/>`,
  items: `<path d="M6 26C6 14 13 9 22 9h20c9 0 16 5 16 17Z" fill="#a8551f"/><path d="M6 28h52v26H6z" fill="#8a3f16"/><path d="M6 24h52v6H6zM14 10h6v44h-6zM44 10h6v44h-6z" fill="${G}"/><rect x="26" y="22" width="12" height="15" rx="2" fill="${W}"/><circle cx="32" cy="29" r="2.500" fill="#5a2608"/>`,
  sponsors: `<path d="M9 44 5 16l14 11L32 7l13 20 14-11-4 28Z" fill="${G}"/><path d="M9 47h46v8H9z" fill="${G2}"/><circle cx="32" cy="35" r="4" fill="${RD}"/><circle cx="18" cy="37" r="3" fill="${BL}"/><circle cx="46" cy="37" r="3" fill="${BL}"/>`,
  news: `<path d="M8 24h12l26-15v42L20 37H8Z" fill="${RD}"/><path d="M40 12.500 46 9v42l-6-3.500Z" fill="${W}"/><path d="M14 38h9l4 17h-9Z" fill="#8f1a2c"/><path d="M52 21q7 9 0 18" fill="none" stroke="${G}" stroke-width="4" stroke-linecap="round"/>`,
  settings: `<path d="${star(32, 32, 27, .78, 8)}" fill="#cfd6d8"/><circle cx="32" cy="32" r="17" fill="#9eaaae"/><circle cx="32" cy="32" r="8" fill="#143c3b"/>`,
  star: `<path d="${star(32, 33, 28, .45, 5)}" fill="${G}"/>`, bit: `<rect x="3" y="14" width="58" height="36" rx="5" fill="#2f9169"/><rect x="8" y="19" width="48" height="26" rx="3" fill="none" stroke="#c7f0d8" stroke-width="2"/><path d="${star(32, 32, 10, .7)}" fill="#c7f0d8"/>`
};
const icon = (k, c = '') => `<svg class="ic ${c}" viewBox="0 0 64 64" aria-hidden="true">${IC[k]}</svg>`;
self.CARDS = { suit, card, back, avatar, icon, NAME, BACKS: BACK.length, AVS: AV.length, girih: uri(`<svg xmlns="http://www.w3.org/2000/svg" width="96" height="96" viewBox="0 0 96 96"><g fill="none" stroke="#fff" stroke-opacity=".05" stroke-width="1.200">${[[0, 0], [96, 0], [0, 96], [96, 96], [48, 48]].map(p => `<path d="${star(p[0], p[1], 34, .76)}"/><path d="${star(p[0], p[1], 18, .5)}"/>`).join('')}</g></svg>`) };
})();
