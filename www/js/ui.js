/* 1.7: admin paneldan keladigan koʻrinish: tugmalar, matnlar, ranglar, yashirilgan boʻlimlar, eʼlon. Internet boʻlmasa oxirgi kelgani ishlaydi */
(function () {
'use strict';
const S = STORE, N = NET, C = CARDS, { esc } = TABLE, $ = s => document.querySelector(s), LN = ['uz', 'ru', 'en', 'ko', 'de'], O = new Map(); let U = {};
const go = x => { if (!x) return; if (/^https:/.test(x)) { const g = /^https:\/\/(t\.me|telegram\.me)\//.test(x); if (g) return H16.tgOpen(x); return window.open(x, '_blank', 'noopener'); } APP.go(x); }, src = m => `${N.base}/m/${m}`;
/* matnlar: asl nusxasi saqlanadi, sozlama olib tashlansa qaytadi */
function texts(T) { for (const [k, v] of O) I18N.D[k] = v; O.clear(); for (const [k, v] of Object.entries(T || {})) { const a = I18N.D[k]; if (!Array.isArray(a)) continue; O.set(k, a); I18N.D[k] = a.map((x, i) => v[LN[i]] || x); } }
const SEL = { quick: '#qk', rank: '.rkh', music: '[data-t=mus]', voice: '#vcm,.vcm', hands: '[data-hn]' };
function css() { let e = $('#uics'); if (!e) { e = document.createElement('style'); e.id = 'uics'; document.head.append(e); } const c = U.css || {}; e.textContent = (U.hide || []).map(k => `${SEL[k] || `#view [data-go="${k}"],#nav [data-go="${k}"]`}{display:none!important}`).join('') + (c.acc ? `:root{--red:${c.acc}!important;--ont:${lum(c.acc) > .55 ? '#1c1005' : '#fff'}!important}` : '') + (c.felt ? `:root{--felt:${c.felt}!important;--deep:color-mix(in srgb,${c.felt} 72%,#000)!important}` : '') + (c.bg ? `#view{background:linear-gradient(#0009,#0009),url(${src(c.bg)}) center/cover fixed!important}` : ''); }
const lum = h => { const [r, g, b] = [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16) / 255); return .3 * r + .59 * g + .11 * b; };
/* eʼlon oynasi: oʻyin va qoʻngʻiroq paytida chiqmaydi */
const due = () => { const p = U.pop; if (!p || TABLE.open || SOC.call || SOC.ringing || APP.page !== 'home') return null; const last = S.get('pop.' + p.id, 0); return (p.f === 'once' ? last : p.f === 'day' ? last === new Date().toDateString() : pop.on === p.id) ? null : p; };
/* ovoz yuklash taklifi eʼlonni toʻsmaydi: eʼlon birinchi, taklif undan keyin qaytadi. Boshqa oyna ochiq boʻlsa, u yopilishi kutiladi */
function pop() { const p = due(), D = $('#dlg'); if (!p) return; if (!D.hidden) { if (!D.querySelector('[data-yuk]')) return; APP.yukQayta?.(); } const k = 'pop.' + p.id, d = new Date().toDateString(); pop.on = p.id; S.put(k, d); APP.dlg(`<div class="pf up0">${p.img ? `<img src="${src(p.img)}" alt="">` : ''}<h2>${esc(p.t)}</h2>${p.x ? `<p style="white-space:pre-wrap">${esc(p.x)}</p>` : ''}</div>${p.go ? `<button class="btn go" data-y>${esc(p.b || t('open'))}</button>` : ''}<button class="btn gh" data-x>${t('close')}</button>`, e => { const b = e.target.closest('button'); if (!b) return; APP.dlg(); if ('y' in b.dataset) go(p.go); }); }
const card = () => { const c = U.card; return c ? `<button class="mstl uc0" ${c.go ? 'data-uc' : 'disabled'}>${c.img ? `<img src="${src(c.img)}" alt="">` : C.icon('news')}<span><b class="ds">${esc(c.t)}</b>${c.x ? `<small>${esc(c.x)}</small>` : ''}</span></button>` : ''; };
/* bosh sahifadagi tugmalar qatori: standart roʻyxat yoki admin tuzgani */
const DEF = ['bot', 'g', 'c', 'inv', 'adm', 'rob'].map(k => ({ k, on: 1 }));
function strip() {
  if (!N.has || !S.me.ok) return ''; const o = N.ok && N.conf.tgm || {}, bu = !TGW.on && N.conf?.tg?.u, B = { bot: bu && [`data-tgu="https://t.me/${esc(bu)}"`, 'bot', t('qBot'), 'Telegram bot @' + bu], g: o.g && [`data-tgu="${esc(o.g.u)}"`, 'two', t('qGrp'), `${t('tgG')}: ${o.g.n}`], c: o.c && [`data-tgu="${esc(o.c.u)}"`, 'send', t('qChn'), `${t('tgC')}: ${o.c.n}`], inv: ['id="shr"', 'addp', t('qInv'), t('invF')], adm: ['data-go="sup"', 'chat', t('qAdm'), t('suT')], rob: ['data-go="robo" data-h23="adm"', 'rob', t('qRob'), t('rbT')] }, D3 = { bot: 'bot', g: 'group', c: 'channel', inv: 'invite', adm: 'admin', rob: 'roboa' };
  let S0 = U.strip || DEF; if (!S0.some(x => x.k === 'rob')) { const i = S0.findIndex(x => x.k === 'adm'); S0 = [...S0]; S0.splice(i < 0 ? S0.length : i + 1, 0, { k: 'rob', on: 1 }); }
  const L = S0.filter(x => x.on).map(x => { const b = x.k === 'x' ? [`data-ux="${esc(x.u)}"`, x.ic || 'globe', x.n, x.n] : B[x.k]; return b && [x.u && x.k !== 'x' ? `data-ux="${esc(x.u)}"` : b[0], x.ic || b[1], x.n ? esc(x.n) : b[2], b[3], !x.ic && D3[x.k]]; }).filter(Boolean);
  return L.length ? `<div class="tgr6 n${L.length}">${L.map(([a, k, l, f, d]) => `<button class="gl" ${a} aria-label="${esc(f)}">${d ? I3(d) : C.ln(k)}<b>${l}</b></button>`).join('')}</div>` : '';
}
function set(u) { const x = JSON.stringify(u || {}); if (x === JSON.stringify(U)) return; U = u || {}; S.put('ui', U); texts(U.txt); css(); if (!TABLE.open && S.me.ok && ['home', 'settings', 'quick'].includes(APP.page)) APP.load(); else APP.nav(); }
document.addEventListener('click', e => { const b = e.target.closest('[data-ux],[data-uc]'); if (!b) return; e.stopPropagation(); go(b.dataset.ux || U.card?.go); }, true);
new MutationObserver(() => { if ($('#dlg').hidden) setTimeout(() => { if (!$('#dlg').hidden) return; pop(); if ($('#dlg').hidden) APP.bootYukla?.(); }, 400); }).observe($('#dlg'), { attributes: true, attributeFilter: ['hidden'] });
self.UIX = { strip, card, due, get U() { return U; } };
N.on('up', () => { set(N.conf.ui); setTimeout(pop, 1500); }); N.on('conf', d => { N.conf = d.conf; set(d.conf.ui); setTimeout(pop, 600); }); setInterval(pop, 20000);
set(S.get('ui', {}));
})();
