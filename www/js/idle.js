/* Ilova ochiq, lekin 50 soniya hech narsa qilinmasa: bitta ovozli taklif. Fonda, stolda, qoʻngʻiroqda, yozayotganda va musiqa paytida gapirmaydi */
(function () {
'use strict';
const S = STORE, LIM = 50000, GAP = 5 * 60000; let last = Date.now(), said = 0, au = null, el = null, armed = true;
setInterval(() => document.body.classList.toggle('tinch', Date.now() - last > 15000 || TABLE.open || !!SOC.call || SOC.ringing), 2500);
const hide = () => { el?.remove(); el = null; }, hush = () => { if (au) { au.pause(); au = null; } };
const busy = () => document.hidden || !document.hasFocus() || TABLE.open || SOC.call || SOC.ringing || S.set.idle === false || !S.me.ok || !$('#dlg').hidden || MUSIC.on || ['hello'].includes(APP.page) || APP.page.startsWith('chat-') || /INPUT|TEXTAREA/.test(document.activeElement?.tagName || '') || [...document.querySelectorAll('audio,video')].some(x => !x.paused);
const $ = s => document.querySelector(s), act = e => { last = Date.now(); armed = true; if (el && !el.contains(e.target)) hide(); hush(); };
for (const k of ['pointerdown', 'keydown', 'wheel', 'touchmove']) addEventListener(k, act, { capture: true, passive: true });
document.addEventListener('visibilitychange', () => { last = Date.now(); if (document.hidden) { hush(); hide(); } });
function go() {
  said = Date.now(); armed = false; hide(); el = document.createElement('div'); el.id = 'idl'; el.innerHTML = `<b>${t('idT')}</b><p>${t('idS')}</p><div class="rw"><button class="btn go" data-i="inv">${t('invF')}</button><button class="btn" data-i="q">${t('quick')}</button></div><button class="ix" data-i="x" aria-label="${t('close')}">×</button>`;
  el.onclick = e => { const k = e.target.closest('[data-i]')?.dataset.i; if (!k) return; hide(); hush(); if (k === 'inv') PLAY.invite(); if (k === 'q') APP.quick(); }; $('#app').append(el);
  if (S.set.sound !== false && self.VOICE?.st !== 'on') { au = new Audio(`voice/idle-${S.set.lang}.mp3`); au.volume = .85; au.play().catch(() => { au = null; }); au.onended = () => { au = null; }; }
}
setInterval(() => { if (busy()) { if (TABLE.open || SOC.inCall) last = Date.now(); if (TABLE.open) { hide(); hush(); } return; } if (armed && Date.now() - last >= (self.IDLE_MS || LIM) && Date.now() - said >= (self.IDLE_MS ? 0 : GAP)) go(); }, 1000);
self.IDLE = { get on() { return !!el; }, get au() { return au; } };
})();
