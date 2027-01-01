/* 1.7: yangi APK siz yangilanish. Ilovada faqat oʻzgargan fayllar yuklanadi; yangi versiya ochilmasa, telefon oʻzi eskisiga qaytadi */
(function () {
'use strict';
const S = STORE, N = NET, G = GO108, nat = !!self.Capacitor?.isNativePlatform?.(), U = () => OTA.mock || (nat ? self.Capacitor.Plugins.CapacitorUpdater : null); let busy = false, note = '';
const lsd = k => { try { localStorage.removeItem(k); } catch { } }, busyNow = () => TABLE.open || !!SOC.call || SOC.ringing;
/* yangi versiya tayyor: oʻyin paytida soʻralmaydi */
/* jimgina yangilanish: odam band boʻlmaganda oʻzi almashadi, hech narsa soʻralmaydi. Sinov versiyasidagina soʻraladi */
let calm = 0; for (const k of ['pointerdown', 'keydown', 'touchmove']) addEventListener(k, () => { calm = Date.now(); }, { capture: true, passive: true });
const free = () => !busyNow() && document.querySelector('#dlg')?.hidden !== false && !/INPUT|TEXTAREA|SELECT/.test(document.activeElement?.tagName || '') && !document.querySelector('#gdv') && !MUSIC.on; let quietT = 0;
function silent(v, f) { if (note === v) return; note = v; const L = S.get('otaR', {}); if (L.v === v && Date.now() - L.t < 36e5) return; clearInterval(quietT); const go = () => { if (!free()) return; if (!document.hidden && !(['home', 'hello'].includes(APP.page) && Date.now() - calm > (self.OTA_MS || 12000))) return; clearInterval(quietT); S.put('otaR', { v, t: Date.now() }); if (!document.hidden) S.put('pgk', APP.page); f(); }; quietT = setInterval(go, 1000); document.addEventListener('visibilitychange', () => { if (document.hidden) go(); }); }
/* yangi versiya: bitta tugma, bosilsa oʻzi yangilanadi. Yangilanmaguncha oʻynab boʻlmaydi; oʻyin ketayotgan boʻlsa tugashini kutadi (uzoq oʻyinda darrov) */
let gate = 0; const playing = () => { const V = TABLE.open && TABLE.V; return !!V && !(V.cfg?.long || V.wt) || !!SOC.call || SOC.ringing; };
function must(v, f) { if (note === v) return; note = v; clearInterval(gate); const show = () => { if (playing() || document.querySelector('#upg')) return; clearInterval(gate); const e = document.createElement('div'); e.id = 'upg'; e.setAttribute('role', 'alertdialog'); e.innerHTML = `<div class="bx"><div class="pf"><span class="gfb">🚀</span><h2>${t('upT')}</h2><p>${t('upS')}</p></div><button class="btn go">${t('upB')}</button></div>`; document.querySelector('#app').append(e); e.querySelector('button').onclick = z => { z.target.disabled = true; z.target.innerHTML = '<i class="spin sm"></i>'; S.put('pgk', APP.page); setTimeout(f, 60); setTimeout(() => { e.remove(); note = ''; }, 15000); }; }; gate = setInterval(show, 1200); show(); }
function offer(v, f, test) { if (!test) return self.OTA_MS ? silent(v, f) : must(v, f); if (note === v) return; if (busyNow()) return void setTimeout(() => offer(v, f, test), 15000); note = v; APP.dlg(`<div class="pf"><h2>${t(test ? 'otT' : 'otR')}</h2><p>${t(test ? 'otTs' : 'otRs')}</p></div><button class="btn go" data-y>${t('otY')}</button><button class="btn gh" data-x>${t('otL')}</button>`, e => { const b = e.target.closest('button'); if (!b) return; APP.dlg(); if ('y' in b.dataset) f(); }); }
/* ilova ochildi va ishlayapti */
async function ready() { const p = U(); if (p) { try { await p.notifyAppReady(); const c = await p.current(); if (c?.bundle?.id === 'builtin' && G.v) S.put('otaB', G.v); } catch (e) { console.warn('ota', e); } } else try { const L = JSON.parse(localStorage.getItem('otaT') || 'null'); if (L) { L.n = 0; localStorage.setItem('otaT', JSON.stringify(L)); } } catch { } }
const tell = (v, ok) => { const k = v + ok; if (N.ok && S.get('otaS', '') !== k) N.do('otar', { v, ok }).then(r => r.err || S.put('otaS', k)); };
/* saytda yangilash: eski nusxa keshdan chiqmasligi uchun kod avval oʻchiriladi */
async function fresh() { const v = N.conf?.ota?.v; for (let i = 0; v && !N.conf.ota.t && i < 9; i++) { try { if ((await (await fetch('/js/config.js', { cache: 'no-store' })).text()).includes(v)) break; } catch { } await new Promise(r => setTimeout(r, 1800)); } try { for (const k of await caches.keys()) if (k.startsWith('go108-')) { const c = await caches.open(k); for (const r of await c.keys()) if (/\/$|\.(js|css)$/.test(new URL(r.url).pathname)) await c.delete(r); } } catch { } location.reload(); }
async function check() {
  const o = N.conf?.ota; if (!N.ok || !o) return; if (G.v) tell(G.v, 1);
  if (!U()) { if (nat) return; if (o.t && o.v !== G.v) { try { localStorage.setItem('otaT', JSON.stringify({ v: o.v, ov: o.ov, n: 0 })); } catch { return; } return offer(o.v, fresh, 1); } if (!o.t && G.test) { lsd('otaT'); return offer(o.v || 'x', fresh); } if (!o.t) lsd('otaT'); if (!o.t && o.v && G.v && o.v !== G.v) offer(o.v, fresh); return; }
  const v = o.v; if (!v || v === G.v || busy) return; if (S.get('otaX', '') === v) return; busy = true; const p = U();
  try {
    if (v === S.get('otaB', '')) { await p.next({ id: 'builtin' }); return offer(v, () => p.reset({ toLastSuccessful: false }), o.t); }
    const L = (await p.list()).bundles || []; let b = L.find(x => x.version === v); if (b?.status === 'error') { S.put('otaX', v); return tell(v, 0); }
    if (!b || !['success', 'pending'].includes(b.status)) { const r = await (await fetch(`${N.base}/api/ota?v=${encodeURIComponent(v)}&b=${G.build || 0}&p=${G.push ? 1 : 0}`)).json(); if (r.err) return; const n = S.get('otaN', {}), k = n.v === v ? n.n + 1 : 1; S.put('otaN', { v, n: k }); if (k > 6) { S.put('otaX', v); return; } b = await p.download({ url: N.base + '/ota', version: v, manifest: r.man }); }
    await p.next({ id: b.id }); offer(v, () => p.set({ id: b.id }), o.t);
  } catch (e) { console.warn('ota', String(e?.message || e)); setTimeout(check, 10 * 6e4); } finally { busy = false; }
}
self.OTA = { mock: null, check, ready, get v() { return G.v || ''; } };
N.on('up', () => setTimeout(check, 2500)); N.on('conf', () => setTimeout(check, 800)); addEventListener('load', () => setTimeout(ready, 1500));
})();
