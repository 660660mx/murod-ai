/* Musiqa: telefondagi qoʻshiqlar koʻrinmasdan chalinadi, YouTube kichik suzuvchi oynada */
(function () {
'use strict';
const $ = s => document.querySelector(s), C = CARDS, S = STORE, esc = s => String(s).replace(/[&<>"']/g, c => '&#' + c.charCodeAt(0) + ';'); let L = [], i = -1; const A = new Audio(); A.volume = S.set.vol / 100; A.onended = () => play(i + 1); A.onplay = A.onpause = () => { if ($('#mu')) draw(); };
function play(n) { if (!L.length) return; i = (n + L.length) % L.length; A.src = L[i].url; A.play().catch(() => { }); if ('mediaSession' in navigator) { navigator.mediaSession.metadata = new MediaMetadata({ title: L[i].name, artist: '108 GO' }); try { navigator.mediaSession.setActionHandler('nexttrack', () => play(i + 1)); navigator.mediaSession.setActionHandler('previoustrack', () => play(i - 1)); } catch { } } }
const ytId = u => (/(?:youtu\.be\/|[?&]v=|shorts\/|embed\/|live\/)([\w-]{11})/.exec(u) || [])[1], ytList = u => (/[?&]list=([\w-]{10,60})/.exec(u) || [])[1];
function yt(u) {
  const id = ytId(u), li = ytList(u); if (!id && !li) return APP.toast(t('badLink')); A.pause(); $('#ytb')?.remove(); const b = document.createElement('div'); b.id = 'ytb'; const org = /^https?:$/.test(location.protocol) ? '&origin=' + encodeURIComponent(location.origin) : '';
  b.innerHTML = `<div class="yh"><span>YouTube</span><button aria-label="${t('close')}">${C.ln('x')}</button></div><iframe src="https://www.youtube.com/embed/${id || 'videoseries'}?autoplay=1&playsinline=1&rel=0${li ? '&list=' + li : ''}${org}" allow="autoplay; encrypted-media; picture-in-picture" referrerpolicy="strict-origin-when-cross-origin" allowfullscreen title="YouTube"></iframe>`;
  $('#app').append(b); b.querySelector('button').onclick = () => b.remove(); const h = b.querySelector('.yh'); let s;
  h.onpointerdown = e => { if (e.target.closest('button')) return; const r = b.getBoundingClientRect(), a = $('#app').getBoundingClientRect(); s = [e.clientX - r.left, e.clientY - r.top, a]; h.setPointerCapture(e.pointerId); }; h.onpointermove = e => { if (!s) return; const a = s[2]; b.style.left = Math.max(0, Math.min(a.width - b.offsetWidth, e.clientX - s[0] - a.left)) + 'px'; b.style.top = Math.max(0, Math.min(a.height - b.offsetHeight, e.clientY - s[1] - a.top)) + 'px'; b.style.right = b.style.bottom = 'auto'; }; h.onpointerup = () => { s = null; };
  const y = S.get('yt', []).filter(x => x !== u); y.unshift(u); S.put('yt', y.slice(0, 6)); APP.dlg();
}
function draw() {
  const m = $('#mu'); if (!m) return; m.innerHTML = `<label class="btn go" style="cursor:pointer">${t('myFiles')}<input type="file" id="mf" accept="audio/*,video/mp4" multiple hidden></label>
  ${L.length ? `<div class="mc"><button data-m="t" class="btn">${C.ln(A.paused ? 'play' : 'pause')}</button><b>${esc(L[i]?.name || '')}</b><button data-m="n" class="btn">${C.ln('next')}</button></div>` : ''}
  <label class="lb" for="mv">${t('vol')}</label><input type="range" id="mv" min="0" max="100" value="${S.set.vol}">
  <label class="lb" for="yl">${t('ytLink')}</label><div class="rw"><input class="in dk0" id="yl" inputmode="url" placeholder="https://youtu.be/..." autocomplete="off"><button class="btn sm" data-m="y">${C.ln('play')}</button></div>
  <p class="nt">${t('ytHow')} ${t('ytMin')}</p><a class="btn" href="https://www.youtube.com/" target="_blank" rel="noopener">${t('ytOpen')}</a>`;
}
self.MUSIC = { get on() { return !A.paused || !!$('#ytb'); }, open() {
  APP.dlg(`<h2>${t('music')}</h2><div id="mu"></div><button class="btn gh" data-x>${t('close')}</button>`, e => { if (e.target.closest('[data-x]')) return APP.dlg(); const m = e.target.closest('[data-m]')?.dataset.m; if (m === 't') A.paused ? A.play() : A.pause(); if (m === 'n') play(i + 1); if (m === 'y') yt($('#yl').value.trim()); if (m) draw(); }); draw();
  $('#mu').onchange = e => { if (e.target.id !== 'mf' || !e.target.files.length) return; L.forEach(x => URL.revokeObjectURL(x.url)); L = [...e.target.files].map(f => ({ name: f.name.replace(/\.\w+$/, ''), url: URL.createObjectURL(f) })); $('#ytb')?.remove(); play(0); draw(); };
  $('#mu').oninput = e => { if (e.target.id === 'mv') { S.set.vol = +e.target.value; A.volume = S.set.vol / 100; S.save(); } };
} };
})();
