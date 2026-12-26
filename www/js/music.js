/* Musiqa: telefondagi qoʻshiqlar roʻyxati (yopilsa ham saqlanadi), YouTube kichik suzuvchi oynada */
(function () {
'use strict';
const $ = s => document.querySelector(s), C = CARDS, S = STORE, esc = s => String(s).replace(/[&<>"']/g, c => '&#' + c.charCodeAt(0) + ';'), A = new Audio();
let L = [], i = -1, url = '', tab = 'my', Y = [], yi = -1, err = 0; A.volume = S.set.vol / 100; const M = S.get('mus', { rep: 1, shuf: 0 });
/* ---- saqlash: IndexedDB ---- */
let dbp; const db = () => dbp ||= new Promise((r, j) => { const q = indexedDB.open('go108mus', 1); q.onupgradeneeded = () => q.result.createObjectStore('f', { keyPath: 'id', autoIncrement: true }); q.onsuccess = () => r(q.result); q.onerror = () => j(q.error); });
const tx = async (m, f) => { const d = await db(); return new Promise((r, j) => { const t = d.transaction('f', m), q = f(t.objectStore('f')); t.oncomplete = () => r(q.result); t.onerror = t.onabort = () => j(t.error); }); };
const loaded = (async () => { try { L = (await tx('readonly', s => s.getAll())).map(x => ({ id: x.id, name: x.name, b: x.b })); } catch { } })();
const clock = s => Number.isFinite(s) ? `${Math.floor(s / 60)}:${String(Math.floor(s % 60)).padStart(2, 0)}` : '0:00';
function play(n) {
  if (!L.length) return; $('#ytb')?.remove(); i = (n + L.length) % L.length; if (url) URL.revokeObjectURL(url); A.src = url = URL.createObjectURL(L[i].b); A.play().catch(() => { });
  if ('mediaSession' in navigator) { navigator.mediaSession.metadata = new MediaMetadata({ title: L[i].name, artist: '108 GO' }); for (const [k, f] of [['nexttrack', () => step(1)], ['previoustrack', () => step(-1)], ['play', () => A.play()], ['pause', () => A.pause()]]) try { navigator.mediaSession.setActionHandler(k, f); } catch { } } draw();
}
const step = d => play(M.shuf && L.length > 1 ? (i + 1 + Math.floor(Math.random() * (L.length - 1))) % L.length : i + d);
A.onended = () => { err = 0; if (M.rep === 2) return play(i); if (!M.rep && i === L.length - 1 && !M.shuf) return draw(); step(1); }; A.onerror = () => { if (A.src && err++ < L.length) step(1); }; A.onplay = A.onpause = () => { if ($('#mu')) draw(); };
A.ontimeupdate = () => { const e = $('#mt'); if (e && !e.matches(':active')) { e.max = A.duration || 1; e.value = A.currentTime; $('#mtt').textContent = `${clock(A.currentTime)} / ${clock(A.duration)}`; } };
async function add(files) { await loaded; const n0 = L.length; for (const f of files) { const name = f.name.replace(/\.\w+$/, ''); let id = -Date.now() - Math.random(); try { id = await tx('readwrite', s => s.add({ name, b: f })); } catch { } L.push({ id, name, b: f }); } if (A.paused) play(n0); draw(); }
/* ---- YouTube ---- */
const ytId = u => (/(?:youtu\.be\/|[?&]v=|shorts\/|embed\/|live\/)([\w-]{11})/.exec(u) || [])[1], ytList = u => (/[?&]list=([\w-]{10,60})/.exec(u) || [])[1];
/* YouTube qoidasi: pleyer 200×200 dan kichik boʻlmasligi kerak */
function size(b, w) { const M = $('#app').clientWidth - 16; w = Math.max(200, Math.min(M, Math.round(w))); b.style.width = w + 'px'; b.querySelector('iframe').style.height = Math.max(200, Math.round(w * 9 / 16)) + 'px'; const l = parseFloat(b.style.left); if (l + w > M + 8) b.style.left = Math.max(8, M + 8 - w) + 'px'; S.put('yts', w); }
function yt(u, name) {
  const id = ytId(u), li = ytList(u); if (!id && !li) return APP.toast(t('badLink')); A.pause(); const old = $('#ytb'), pos = old ? `left:${old.style.left};top:${old.style.top};right:${old.style.right};bottom:${old.style.bottom}` : ''; old?.remove(); const b = document.createElement('div'); b.id = 'ytb'; b.style.cssText = pos; const org = /^https?:$/.test(location.protocol) ? '&enablejsapi=1&origin=' + encodeURIComponent(location.origin) : '';
  b.innerHTML = `<div class="yh"><span>YouTube</span><button data-y="z" aria-label="${t('sizeW')}">${C.ln('size')}</button><button data-y="-1" aria-label="${t('prev')}">${C.ln('prev')}</button><button data-y="1" aria-label="${t('next1')}">${C.ln('next')}</button><button data-y="x" aria-label="${t('close')}">${C.ln('x')}</button></div><iframe src="https://www.youtube.com/embed/${id || 'videoseries'}?autoplay=1&playsinline=1&rel=0${li ? '&list=' + li : ''}${org}" allow="autoplay; encrypted-media; picture-in-picture" referrerpolicy="strict-origin-when-cross-origin" allowfullscreen title="YouTube"></iframe><i class="yz" aria-hidden="true"></i>`;
  $('#app').append(b); size(b, S.get('yts', 200)); const h = b.querySelector('.yh'), fr = b.querySelector('iframe'); let s;
  const saved = () => S.get('yt2', []), turn = d => { const a = Y.length ? Y : saved(); if (!a.length) return; yi = (yi + d + a.length) % a.length; const x = a[yi]; yt('https://youtu.be/' + x.id, x.t); };
  b.onclick = e => { const k = e.target.closest('[data-y]')?.dataset.y; if (k === 'z') { const w = b.offsetWidth, M = $('#app').clientWidth - 16; return size(b, w < 260 ? 280 : w < M - 20 ? M : 200); } if (k === 'x') { b.remove(); removeEventListener('message', end); } else if (k) turn(+k); };
  const end = e => { if (e.source !== fr.contentWindow) return; try { const d = JSON.parse(e.data); if (d.event === 'infoDelivery' && d.info?.playerState === 0 && !li) { removeEventListener('message', end); turn(1); } } catch { } }; addEventListener('message', end); fr.onload = () => fr.contentWindow?.postMessage('{"event":"listening"}', '*');
  h.onpointerdown = e => { if (e.target.closest('button')) return; const r = b.getBoundingClientRect(), a = $('#app').getBoundingClientRect(); s = [e.clientX - r.left, e.clientY - r.top, a]; h.setPointerCapture(e.pointerId); }; h.onpointermove = e => { if (!s) return; const a = s[2]; b.style.left = Math.max(0, Math.min(a.width - b.offsetWidth, e.clientX - s[0] - a.left)) + 'px'; b.style.top = Math.max(0, Math.min(a.height - b.offsetHeight, e.clientY - s[1] - a.top)) + 'px'; b.style.right = b.style.bottom = 'auto'; }; h.onpointerup = () => { s = null; };
  const z = b.querySelector('.yz'); let q; z.onpointerdown = e => { const r = b.getBoundingClientRect(); b.style.left = r.left - $('#app').getBoundingClientRect().left + 'px'; b.style.right = 'auto'; q = [e.clientX, b.offsetWidth]; b.classList.add('rs0'); z.setPointerCapture(e.pointerId); e.preventDefault(); }; z.onpointermove = e => q && size(b, q[1] + e.clientX - q[0]); z.onpointerup = z.onpointercancel = () => { q = null; b.classList.remove('rs0'); };
  if (id) { const y = saved().filter(x => x.id !== id); y.unshift({ id, t: name || 'YouTube ' + id }); S.put('yt2', y.slice(0, 30)); }
}
async function search() { const q = $('#yl').value.trim(); if (!q) return; if (ytId(q) || ytList(q)) { yi = -1; yt(q); return APP.dlg(); } if (!NET.conf.yt) return APP.toast(t('badLink')); const r = await NET.run('yt', { q }); if (r) { Y = r.list; draw(); $('#yl').value = q; } }
function draw() {
  const m = $('#mu'); if (!m) return; const yts = Y.length ? Y : S.get('yt2', []);
  m.innerHTML = `<div class="seg"><button data-mt="my" aria-pressed="${tab === 'my'}">${t('myList')}</button><button data-mt="yt" aria-pressed="${tab === 'yt'}">YouTube</button></div>` + (tab === 'my' ? `
  ${L.length ? `<div class="mnow"><b>${esc(L[i]?.name || L[0].name)}</b><input type="range" id="mt" min="0" max="${A.duration || 1}" step="any" value="${A.currentTime}" aria-label="${t('music')}"><small id="mtt">${clock(A.currentTime)} / ${clock(A.duration)}</small></div>
  <div class="mc5"><button data-m="s" class="ib2 ${M.shuf ? 'ac' : ''}" aria-pressed="${!!M.shuf}" aria-label="${t('shuffle')}">${C.ln('shuf')}</button><button data-m="p" class="ib2" aria-label="${t('prev')}">${C.ln('prev')}</button><button data-m="t" class="ib2 big" aria-label="${t('play')}">${C.ln(A.paused ? 'play' : 'pause')}</button><button data-m="n" class="ib2" aria-label="${t('next1')}">${C.ln('next')}</button><button data-m="r" class="ib2 ${M.rep ? 'ac' : ''}" aria-label="${t('repeat')}">${C.ln('rep')}${M.rep === 2 ? '<i>1</i>' : ''}</button></div>
  <div class="ml">${L.map((x, k) => `<div class="${k === i ? 'on' : ''}"><button data-k="${k}">${esc(x.name)}</button><button data-del="${k}" aria-label="${t('delG')}">${C.ln('x')}</button></div>`).join('')}</div>` : ''}
  <label class="btn go" style="cursor:pointer">${t('addMus')}<input type="file" id="mf" accept="audio/*,video/mp4" multiple hidden></label><label class="lb" for="mv">${t('vol')}</label><input type="range" id="mv" min="0" max="100" value="${S.set.vol}">` : `
  <label class="lb" for="yl">${NET.conf.yt ? t('ytFind') : t('ytLink')}</label><div class="rw"><input class="in dk0" id="yl" placeholder="${NET.conf.yt ? t('find') : 'https://youtu.be/...'}" autocomplete="off"><button class="btn sm" data-m="y" aria-label="${t('play')}">${C.ln(NET.conf.yt ? 'find' : 'play')}</button></div>
  ${yts.length ? `<div class="ml">${yts.map((x, k) => `<div class="${k === yi ? 'on' : ''}"><button data-yt="${k}">${esc(x.t)}${x.c ? `<small>${esc(x.c)}</small>` : ''}</button></div>`).join('')}</div>` : ''}<p class="nt">${t('ytHow')} ${t('ytMin')}</p><a class="btn" href="https://www.youtube.com/" target="_blank" rel="noopener">${t('ytOpen')}</a>`);
}
self.MUSIC = { get on() { return !A.paused || !!$('#ytb'); }, yt(u) { const m = /https?:\/\/\S+/.exec(u); yt(m ? m[0] : u); }, async open() {
  await loaded; APP.dlg(`<h2>${t('music')}</h2><div id="mu"></div><button class="btn gh" data-x>${t('close')}</button>`, async e => {
    if (e.target.closest('[data-x]')) return APP.dlg(); const b = e.target.closest('button'); if (!b) return; const d = b.dataset;
    if (d.mt) tab = d.mt; else if (d.m === 't') { if (A.src && i >= 0) A.paused ? A.play() : A.pause(); else play(0); } else if (d.m === 'n') step(1); else if (d.m === 'p') A.currentTime > 4 ? A.currentTime = 0 : step(-1); else if (d.m === 's') M.shuf = M.shuf ? 0 : 1; else if (d.m === 'r') M.rep = (M.rep + 1) % 3; else if (d.m === 'y') return search();
    else if (d.k) play(+d.k); else if (d.yt) { yi = +d.yt; const x = (Y.length ? Y : S.get('yt2', []))[yi]; yt('https://youtu.be/' + x.id, x.t); return APP.dlg(); }
    else if (d.del) { const k = +d.del, [x] = L.splice(k, 1); tx('readwrite', s => s.delete(x.id)).catch(() => { }); if (k === i) { A.pause(); A.removeAttribute('src'); i = -1; if (L.length) play(k % L.length); } else if (k < i) i--; } S.put('mus', M); draw(); }); draw();
  $('#mu').onchange = e => { if (e.target.id === 'mf' && e.target.files.length) add([...e.target.files]); }; $('#mu').onkeydown = e => { if (e.key === 'Enter' && e.target.id === 'yl') search(); };
  $('#mu').oninput = e => { if (e.target.id === 'mv') { S.set.vol = +e.target.value; A.volume = S.set.vol / 100; S.save(); } if (e.target.id === 'mt') A.currentTime = +e.target.value; };
} };
})();
