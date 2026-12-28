/* Ilovani oʻrnatish: Android (APK), iPhone va iPad, Windows, Mac. Oʻrnatilgan ilova ichida koʻrinmaydi */
(function () {
'use strict';
const S = STORE, N = NET, $ = s => document.querySelector(s), nat = !!self.Capacitor?.isNativePlatform?.(), G = TGW, UA = navigator.userAgent, qs = new URLSearchParams(G.q0);
const iPad = /Macintosh/.test(UA) && navigator.maxTouchPoints > 1, ios = /iPhone|iPad|iPod/.test(UA) || iPad, dev = ios ? 'i' : /Android/.test(UA) ? 'a' : /Windows/.test(UA) ? 'w' : /Mac OS X|Macintosh/.test(UA) ? 'm' : 'l', saf = /^((?!chrome|chromium|crios|fxios|edg|android).)*safari/i.test(UA);
const full = () => matchMedia('(display-mode:standalone),(display-mode:minimal-ui),(display-mode:window-controls-overlay)').matches || navigator.standalone === true;
if (qs.get('app')) try { sessionStorage.setItem('go108.app', '1'); } catch { }
let ask = null, sel = ''; const inApp = () => nat || full() || (() => { try { return !!sessionStorage.getItem('go108.app') && !G.on; } catch { return false; } })();
addEventListener('beforeinstallprompt', e => { e.preventDefault(); ask = e; if (APP.page === 'inst') APP.load(); }); addEventListener('appinstalled', () => { ask = null; APP.toast(t('inDone')); });

/* iPhone: manifest boʻlmasa belgi shu ochiq turgan manzilni saqlaydi, shunda hisob ham birga oʻtadi (iPhone da belgidagi ilovaning xotirasi alohida) */
if (!nat && !G.on) {
  if (!ios) { const l = document.createElement('link'); l.rel = 'manifest'; l.href = '/manifest.webmanifest'; document.head.append(l); }
  if ('serviceWorker' in navigator && location.protocol !== 'file:') addEventListener('load', () => navigator.serviceWorker.register('/sw.js').catch(() => { }));
  const m = /[#&]k=([\w-]{10,60})/.exec(G.k0); if (m) { if (full()) { history.replaceState(null, '', '/?app=1'); if (!S.get('token', '')) N.post('/api/auth', { hand: m[1] }).then(r => { if (!r.ok) return; S.put('token', r.token); Object.assign(S.me, { ok: true, adult: true, nick: r.me.nick }); S.save(); N.off(); N.start(); APP.go('home'); }); } else history.replaceState(null, '', location.pathname + location.search); }
}
const page = async () => { if (!ios || G.on || full() || !N.ok || !saf) return; if (/#k=/.test(location.hash)) return; const r = await N.do('hand', { l: 1 }); if (r.h && APP.page === 'inst') history.replaceState(null, '', '/?app=1#k=' + r.h); };
const clear = () => { if (/#k=/.test(location.hash) && !full()) history.replaceState(null, '', '/'); };

/* rasmlar */
const I = { a: '<path d="M7 17V10h10v7a1 1 0 0 1-1 1h-1v3h-2v-3h-2v3H9v-3H8a1 1 0 0 1-1-1M4 10h2v6H4zm14 0h2v6h-2zM7.200 9a5 5 0 0 1 2.300-3.800L8.300 3.400l.7-.4 1.300 1.900a5.400 5.400 0 0 1 3.400 0L15 3l.7.4-1.200 1.800A5 5 0 0 1 16.800 9z"/>', i: '<path fill-rule="evenodd" d="M8 2h8a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2m0 3v13h8V5zm4 14.200a.9.9 0 1 0 0 1.800.9.9 0 0 0 0-1.800"/>', w: '<path d="M3 5.500 11 4.300V11.500H3zM12.200 4.100 21 2.800V11.500H12.200zM3 12.700H11V19.800L3 18.600zM12.200 12.700H21V21.300L12.200 20z"/>', m: '<path fill-rule="evenodd" d="M5 4h14a1.500 1.500 0 0 1 1.500 1.500V16h-17V5.500A1.500 1.500 0 0 1 5 4m.5 2v8h13V6zM1.500 17.200h21v.8a2 2 0 0 1-2 2h-17a2 2 0 0 1-2-2z"/>' };
const ic = k => `<svg viewBox="0 0 24 24" class="ini" aria-hidden="true">${I[k]}</svg>`, shr = '<svg viewBox="0 0 24 24" class="ins"><path fill="none" stroke="currentColor" stroke-width="1.900" stroke-linecap="round" stroke-linejoin="round" d="M12 15V3.500m-4 3.700 4-3.700 4 3.700M8 10.500H5.500v10h13v-10H16"/></svg>', plus = '<svg viewBox="0 0 24 24" class="ins"><path fill="none" stroke="currentColor" stroke-width="1.900" stroke-linecap="round" d="M7.500 3.500h9a4 4 0 0 1 4 4v9a4 4 0 0 1-4 4h-9a4 4 0 0 1-4-4v-9a4 4 0 0 1 4-4M12 8v8m-4-4h8"/></svg>', icon = '<img class="ins" src="img/pwa/192.png" alt="">', chr = '<svg viewBox="0 0 24 24" class="ins"><path fill="none" stroke="currentColor" stroke-width="1.900" stroke-linecap="round" stroke-linejoin="round" d="M3.500 5h17v11h-17zM8 20h8M12 7.500v5m-2.300-2.300 2.300 2.300 2.300-2.300"/></svg>', fil = '<svg viewBox="0 0 24 24" class="ins"><path fill="none" stroke="currentColor" stroke-width="1.900" stroke-linecap="round" stroke-linejoin="round" d="M12 3.500v11m-4-4 4 4 4-4M4.500 16v4.500h15V16"/></svg>', ok = '<svg viewBox="0 0 24 24" class="ins"><path fill="none" stroke="currentColor" stroke-width="2.200" stroke-linecap="round" stroke-linejoin="round" d="m5 12.500 4.500 4.500L19 7.500"/></svg>';
const steps = L => `<ol class="ist">${L.map(([i, x]) => `<li>${i}<span>${x}</span></li>`).join('')}</ol>`, NMS = { a: 'Android', i: 'iPhone, iPad', w: 'Windows', m: 'Mac' };
const btn = (a, l, c = 'go') => `<button class="btn ${c}" data-inst="${a}">${l}</button>`;
function body(k) {
  const out = k === dev && G.on && (k === 'i' || k === 'm');
  if (k === 'a') return btn('apk', `📲 ${t('inApk')}`) + steps([[fil, t('inA1')], [ok, t('inA2')], [icon, t('inA3')]]);
  if (k === 'w') return (ask && dev === 'w' ? btn('ask', `⚡ ${t('inNow')}`) + `<p class="nt">${t('inOr')}</p>` : '') + btn('exe', `🪟 ${t('inExe')}`, ask && dev === 'w' ? '' : 'go') + steps([[fil, t('inW1')], [ok, t('inW2')], [icon, t('inW3')]]) + `<h3>${t('inWb')}</h3>` + steps([[chr, t('inC1')], [icon, t('inW3')]]);
  if (k === 'm') return (ask && dev === 'm' ? btn('ask', `⚡ ${t('inNow')}`) : out ? btn('out', `🧭 ${t('inOpen')}`) : '') + `<h3>Safari</h3>` + steps([[shr, t('inM1')], [icon, t('inM2')]]) + `<h3>Chrome</h3>` + steps([[chr, t('inC1')], [icon, t('inM2')]]);
  return (out || dev === 'i' && !saf ? btn('out', `🧭 ${t('inSaf')}`) : '') + steps([[shr, t('inI1')], [plus, t('inI2')], [icon, t('inI3')]]) + (dev === 'i' && saf && !G.on ? `<p class="nt">${t('inI4')}</p>` : '');
}
SOC.P.inst = async () => { if (!sel) sel = NMS[qs.get('d')] ? qs.get('d') : NMS[dev] ? dev : 'w'; page(); const o = Object.keys(NMS).sort((a, b) => (b === dev) - (a === dev)); return `<div class="pg inp"><p>${t('inS')}</p><div class="ing">${o.map(k => `<button data-ink="${k}" aria-pressed="${k === sel}">${ic(k)}<b>${NMS[k]}</b>${k === dev ? `<small>${t('inYou')}</small>` : ''}</button>`).join('')}</div><div class="inb">${body(sel)}</div>${sel === dev ? '' : `<button class="btn gh" data-inst="copy">🔗 ${t('inCopy')}</button>`}<p class="mut">${t('inSame')}</p></div>`; };
const strip = () => inApp() || +S.get('inx', 0) > Date.now() ? '' : `<div class="inst0"><button data-inst="page">${dev === 'l' ? ic('w') : ic(dev)}<span><b>${t('inT')}</b><small>${dev === 'l' ? t('inS0') : NMS[dev]}</small></span><i>${t('inB')}</i></button><button class="inx" data-inst="x" aria-label="${t('close')}">×</button></div>`;
const url = d => `${location.origin}/?go=inst&d=${d}`, ext = (u, br) => { const W = G.on && G.W; if (W?.openLink) try { return W.openLink(u, br ? { try_browser: br } : undefined); } catch { try { return W.openLink(u); } catch { } } const a = document.createElement('a'); a.href = u; a.target = '_blank'; a.rel = 'noopener'; a.click(); };
document.addEventListener('click', async e => {
  const k = e.target.closest('[data-ink]'); if (k) { e.stopPropagation(); sel = k.dataset.ink; return APP.load(); } const b = e.target.closest('[data-inst]'); if (!b) return; e.stopPropagation(); const a = b.dataset.inst;
  if (a === 'page') { sel = ''; return APP.go('inst'); } if (a === 'x') { S.put('inx', Date.now() + 7 * 864e5); return b.parentNode.remove(); }
  if (a === 'ask' && ask) { const p = ask; ask = null; p.prompt(); await p.userChoice.catch(() => { }); return APP.load(); }
  if (a === 'apk' || a === 'exe') { const u = `${location.origin}/ilova.${a}`; if (G.on) return ext(u, dev === 'a' ? 'chrome' : ''); location.href = u; return APP.toast(t('inGo')); }
  if (a === 'copy') { try { await navigator.clipboard.writeText(url(sel)); APP.toast(t('copied')); } catch { APP.toast(url(sel)); } return; }
  if (a === 'out') { let h = ''; if (N.ok) { b.disabled = true; const r = await N.do('hand'); b.disabled = false; if (r.h) h = '#h=' + r.h; } const u = url(dev) + h; if (G.on) return ext(u, 'safari'); location.href = 'x-safari-' + u; }
}, true);
/* boshqa sahifaga oʻtilsa, kalitli manzil olib tashlanadi */
let was = ''; setInterval(() => { if (APP.page !== was) { if (was === 'inst') clear(); was = APP.page; } }, 400);
/* klaviatura: kompyuterda qulay */
addEventListener('keydown', e => { if (e.ctrlKey || e.metaKey || e.altKey || /INPUT|TEXTAREA|SELECT/.test(e.target.tagName)) return; if (e.key === 'Escape') return void APP.goBack(); if (!TABLE.open || !$('#dlg').hidden) return; const q = { ' ': '#ac', d: '#ac', p: '#ps', '1': '#o1' }[e.key.toLowerCase()]; if (q && !e.repeat && $(q) && !$(q).hidden) { e.preventDefault(); $(q).click(); } });
/* oʻrnatilgan ilova: avatarlar ham internetsiz koʻrinsin */
if (!nat && !G.on && inApp() && 'serviceWorker' in navigator) navigator.serviceWorker.ready.then(r => setTimeout(() => { const L = []; for (const [a, b] of [[0,41],[100,189]]) for (let i = a; i <= b; i++) L.push(`/img/av/${i}.webp`); r.active?.postMessage({ keep: L }); }, 4000)).catch(() => { });
self.INST = { strip, inApp, dev, get ask() { return ask; } };
/* havola orqali toʻgʻri oʻrnatish sahifasiga. Telegramdan kalit bilan kelgan boʻlsa, avval hisob ochiladi */
if (qs.get('go') === 'inst') { const t0 = Date.now(), wait = /#h=/.test(G.k0) || G.on, T = setInterval(() => { if (wait && !(N.ok && APP.page !== 'hello') && Date.now() - t0 < 5000) return; clearInterval(T); if (TABLE.open) return; if (!G.on) history.replaceState(null, '', '/'); APP.go('inst'); }, 120); } else if (['home', 'hello'].includes(APP.page) && !TABLE.open) APP.go(APP.page, true);
})();
