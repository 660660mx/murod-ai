/* Halol oʻyin: qallob belgisi, yon bosish ogohlantirishi, joylashuvni tasdiqlash; oflayn oʻyinlar daftarga yuboriladi */
(function () {
'use strict';
const N = NET, S = STORE, $ = s => document.querySelector(s), esc = TABLE.esc, dlg = (i, h, x, b, f) => APP.dlg(`<div class="pf"><span class="gfb">${i}</span><h2>${h}</h2>${x}</div>${b}`, f);
/* qurilma belgisi: ikki akkaunt bitta telefondanmi. Boshqa joyda ishlatilmaydi */
const dev = () => { let x = ''; try { x = localStorage.getItem('dev108') || ''; if (!x) localStorage.setItem('dev108', x = [...crypto.getRandomValues(new Uint8Array(12))].map(b => b.toString(16).padStart(2, 0)).join('')); } catch { } return x; };
let q = []; const late = f => { if (TABLE.open && TABLE.V?.st === 'play') q.push(f); else f(); }; setInterval(() => { if (q.length && !(TABLE.open && TABLE.V?.st === 'play') && $('#dlg').hidden) q.shift()(); }, 900);
N.on('yon', d => late(() => dlg('⚠️', t('hoT'), `<p>${t('hoS', { n: esc(d.nick) })}</p><p><b>${t('hoN', { n: d.n, m: d.max })}</b></p><p class="nt">${t('hoA')}</p>`, `<button class="btn go">${t('eyeOk')}</button>`, e => e.target.closest('button') && APP.dlg())));
N.on('qallob', d => late(() => dlg('🚫', t('hoL'), `<p>${t('hoLS')}</p><p class="nt">${t('hoA')}</p>`, `<button class="btn go">${t('eyeOk')}</button>`, e => e.target.closest('button') && APP.dlg())));
function ask(nick) { dlg('📍', t('geT'), `<p>${t(nick ? 'geS1' : 'geS', { n: esc(nick || '') })}</p><p class="nt">${t('geP')}</p>`, `<button class="btn go" data-y>📍 ${t('geB')}</button><button class="btn gh" data-a>${t('geAdm')}</button><button class="btn gh" data-x>${t('close')}</button>`, async e => { const b = e.target.closest('button'); if (!b) return; if ('x' in b.dataset) return APP.dlg(); if ('a' in b.dataset) { APP.dlg(); if (!TABLE.open) APP.go('sup'); return; } b.disabled = true; b.textContent = '…'; send(b); }); }
N.on('geo', d => late(() => ask(d.nick)));
/* Telegram ichida uning oʻz joylashuv xizmati, boshqa joyda brauzer/ilovaniki */
function pos() {
  const L = TGW.on && TGW.W?.LocationManager; if (L && TGW.W.isVersionAtLeast?.('8.0')) return new Promise((r, j) => L.init(() => { if (!L.isLocationAvailable) return j({ code: 2 }); L.getLocation(x => x ? r({ la: x.latitude, lo: x.longitude, ac: Math.round(x.horizontal_accuracy || 100) }) : j({ code: 1, open: () => L.openSettings() })); }));
  return new Promise((r, j) => navigator.geolocation ? navigator.geolocation.getCurrentPosition(x => r({ la: x.coords.latitude, lo: x.coords.longitude, ac: Math.round(x.coords.accuracy) }), j, { enableHighAccuracy: true, timeout: 20000, maximumAge: 0 }) : j({ code: 2 }));
}
async function send(b) { try { const p = await (HONEST.fake || pos)(), r = await N.do('geo', p); if (r.err) { APP.toast(t(r.err === 'geoac' ? 'geAc' : 'err')); if (b) { b.disabled = false; b.textContent = '📍 ' + t('geB'); } return; } APP.dlg(); if (!r.near) APP.toast(t('geOk')); } catch (e) { APP.toast(t(e?.code === 1 ? 'geNo' : 'geOff')); e?.open?.(); if (b) { b.disabled = false; b.textContent = '📍 ' + t('geB'); } } }
/* oflayn va yonma-yon oʻyinlar: internet boʻlganda daftarga */
const log = (g, seats, src) => { const x = BOOK.line(g, seats, { src }); if (!x) return; const L = S.get('bkq', []); L.push(x); while (L.length > 40 || JSON.stringify(L).length > 3e5) L.shift(); S.put('bkq', L); flush(); };
let busy = false; async function flush() { if (busy || !N.ok) return; const L = S.get('bkq', []); if (!L.length) return; busy = true; let k = 0, z = 0; while (k < L.length && z + L[k].length < 35000) z += L[k++].length; k = Math.max(1, k); const r = L[0].length > 38000 ? { ok: 1 } : await N.do('book', { l: L.slice(0, k) }); busy = false; if (r.ok) { S.put('bkq', S.get('bkq', []).slice(k)); if (L.length > k) setTimeout(flush, 1500); } }
N.on('up', () => { N.do('dev', { x: dev() }); setTimeout(flush, 4000); if (N.me?.geo) late(() => ask('')); });
self.HONEST = { ask, log, flush, fake: null, send };
})();
