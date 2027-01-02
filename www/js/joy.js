/* 2.9: YouTube yoki istalgan sayt oʻyin stolida. Oyna uchun stol tepasidan alohida joy ajratiladi, qolgan hamma narsa (raqiblar, toʻplam, tugmalar, qoʻldagi kartalar) uning ostida ixcham turadi — hech narsa yopilmaydi */
(function () {
'use strict';
const $ = q => document.querySelector(q), G = $('#game'); let o = null, el = null, r0 = '';
const ro = new ResizeObserver(() => olch());
function olch() { if (!o || !el?.isConnected) return; const r = el.getBoundingClientRect(), a = $('#app').getBoundingClientRect(), k = [r.left, r.top, r.width, r.height].map(Math.round).join(); if (k === r0 || r.height < 60) return; r0 = k; o({ x: r.left - a.left, y: r.top - a.top, w: r.width, h: r.height }); }
/* stol qayta chizilsa, ajratilgan joy ham qayta qoʻyiladi */
function qoy() { if (!o) return; if (!TABLE.open || !G.querySelector('.gt') || !G.querySelector('.hd')) return; if (!el) { el = document.createElement('div'); el.id = 'bdk'; ro.observe(el); } if (el.parentNode !== G) { G.querySelector('.gt').after(el); } $('#app').classList.add('joyli'); requestAnimationFrame(olch); }
new MutationObserver(qoy).observe(G, { childList: true }); addEventListener('resize', () => setTimeout(olch, 120)); setInterval(olch, 600);
self.JOY = { och(f) { o = f; r0 = ''; qoy(); return !!el?.isConnected; }, yop() { o = null; r0 = ''; el?.remove(); $('#app').classList.remove('joyli'); if (TABLE.open && TABLE.V?.v) dispatchEvent(new Event('resize')); }, get on() { return !!o; }, qoy };
})();
