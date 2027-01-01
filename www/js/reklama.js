/* Reklama va eʼlon: faqat oʻzimizniki, admin paneldan. Joylari: bosh sahifa, boʻlimlar tepasi, oʻyin tugagach, suhbatlar roʻyxati, ochilganda oyna */
(function () {
'use strict';
const $ = s => document.querySelector(s), N = NET, { esc } = TABLE; let L = [], tk = 0; const kor = new Set(), yop = new Set();
const ol = pos => L.find(a => a.pos === pos && !yop.has(a.id)), med = (a, c = '') => !a.med ? '' : /^image\//.test(a.med.type) ? `<img class="${c}" src="${N.base}/m/${a.med.id}" alt="">` : /^video\//.test(a.med.type) ? `<video class="${c}" src="${N.base}/m/${a.med.id}" muted autoplay loop playsinline></video>` : `<a class="btn sm" href="${N.base}/m/${a.med.id}" target="_blank" rel="noopener">📎 ${esc(a.med.name)}</a>`;
const rang = a => a.c1 ? ` style="background:linear-gradient(100deg,${a.c1},${a.c2 || a.c1});color:${och(a.c1) ? '#1d1206' : '#fff'}"` : '', och = c => { const [r, g, b] = [1, 3, 5].map(i => parseInt(c.slice(i, i + 2), 16)); return r * .3 + g * .59 + b * .11 > 150; };
const tug = (a, c) => a.url ? `<button class="btn ${c}" data-rk="go" data-id="${a.id}">${esc(a.bt || t('adO'))}</button>` : '';
const H = (pos, id = '') => { const a = ol(pos); return a ? `<div class="ad0 rk-${pos} an-${a.an || 'yoq'}" ${id ? `id="${id}"` : ''} data-rid="${a.id}"${rang(a)}>${med(a)}<div>${a.title ? `<b>${esc(a.title)}</b>` : ''}${a.x ? `<span>${esc(a.x)}</span>` : ''}</div>${tug(a, 'sm gold')}<button class="ib" data-rk="x" data-id="${a.id}" aria-label="${t('adX')}">${CARDS.ln('x')}</button></div>` : ''; };
/* koʻrindi: har ochilishda bir marta sanaladi, faqat ekranda turganda */
const io = self.IntersectionObserver ? new IntersectionObserver(E => { for (const e of E) { const id = +e.target.dataset.rid; if (!e.isIntersecting || kor.has(id)) continue; kor.add(id); N.do('adsee', { id, c: 2 }); } }, { threshold: .5 }) : null, kuz = () => document.querySelectorAll('[data-rid]').forEach(e => { if (!e._k) { e._k = 1; io?.observe(e); } });
const qoy = () => {
  if (TABLE.open) return; const p = APP.page.split('-')[0], v = $('#view'); if (!v) return; const el = h => { const d = document.createElement('div'); d.innerHTML = h; return d.firstElementChild; };
  if (p === 'home') { const o = $('#ad0'), h = H('home', 'ad0'); if (!h) o?.remove(); else if (!o) $('.rkh')?.after(el(h)); else if (+o.dataset.rid !== ol('home').id) o.replaceWith(el(h)); }
  else if (!['chat', 'sup', 'hello'].includes(p) && v.firstElementChild && !v.querySelector('.rk-page,.rk-chat,.spin')) { const h = p === 'friends' && H('chat') || H('page'); if (h) (v.querySelector('.pg') || v).prepend(el(h)); }
  kuz();
};
const pop = () => { const a = ol('pop'); if (!a || TABLE.open || APP.page !== 'home' || !$('#dlg').hidden || self.H23?.bc) return; APP.dlg(`<div class="rkp an-${a.an || 'yoq'}" data-rid="${a.id}">${med(a, 'rkm')}${a.title ? `<h2>${esc(a.title)}</h2>` : ''}${a.x ? `<p>${esc(a.x)}</p>` : ''}</div>${tug(a, 'go')}<button class="btn gh" data-rk="x" data-id="${a.id}">${t('close')}</button>`); yop.add(a.id); if (!kor.has(a.id)) { kor.add(a.id); N.do('adsee', { id: a.id, c: 2 }); } };
const ol1 = async () => { if (!N.ok || TABLE.open) return; const r = await N.do('ad'); if (r.err) return; L = r.list || (r.ad ? [{ ...r.ad, pos: 'home', rep: 'once' }] : []); qoy(); if (!tk) { tk = 1; setTimeout(pop, 3500); } };
N.on('up', () => setTimeout(ol1, 2500)); N.on('ad', ol1);
document.addEventListener('click', e => { const b = e.target.closest?.('[data-rk]'); if (!b) return; e.stopPropagation(); const id = +b.dataset.id, a = L.find(x => x.id === id), g = b.dataset.rk === 'go'; if (!a) return; N.do('adsee', { id, c: g ? 1 : 0 }); if (!g || a.rep !== 'always') yop.add(id); document.querySelectorAll(`[data-rid="${id}"]`).forEach(x => { if (!g || a.rep !== 'always') x.remove(); }); if (!$('#dlg').hidden && $('#dlg').querySelector('[data-rk]')) APP.dlg(); if (g && a.url) { if (a.url.startsWith('go:')) { if (TABLE.open) return APP.toast('✓'); APP.go(a.url.slice(3)); } else self.open(a.url, '_blank', 'noopener'); } }, true);
let qt = 0; new MutationObserver(() => { if (!L.length || qt) return; qt = setTimeout(() => { qt = 0; qoy(); }, 60); }).observe($('#view'), { childList: true });
H21.ad = () => H('home', 'ad0'); self.REK = { after: () => { const h = H('after'); if (h) setTimeout(kuz, 300); return h; }, ol: ol1, pop, get L() { return L; } };
})();
