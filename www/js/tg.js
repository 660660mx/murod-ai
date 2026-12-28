/* Telegram Mini App: Telegram ichida ochilganini aniqlaydi. Boshqa joyda (APK, Chrome) hech narsa yuklanmaydi */
(function () {
'use strict';
const ss = { get(k) { try { return sessionStorage.getItem(k); } catch { return null; } }, put(k, v) { try { v === null ? sessionStorage.removeItem(k) : sessionStorage.setItem(k, v); } catch { } } };
const native = !!self.Capacitor?.isNativePlatform?.(), h = new URLSearchParams(location.hash.slice(1)); let data = native ? '' : h.get('tgWebAppData') || ss.get('go108.tg') || '', user = null, p = new URLSearchParams(data);
try { user = JSON.parse(p.get('user') || 'null'); } catch { } if (!user?.id) data = '';
if (data) {
  ss.put('go108.tg', data); try { ss.put('__telegram__initParams', ss.get('__telegram__initParams') || JSON.stringify(Object.fromEntries(h))); } catch { }
  /* botda tanlangan til */
  try { const l = new URLSearchParams(location.search).get('l'); if (['uz', 'ru', 'en', 'ko', 'de'].includes(l) && localStorage.getItem('go108.tgl') !== l) { localStorage.setItem('go108.tgl', l); user.language_code = l; const c = JSON.parse(localStorage.getItem('go108.set') || '{}'); c.lang = l; localStorage.setItem('go108.set', JSON.stringify(c)); } } catch { }
  /* bitta telefonda ikki Telegram hisobi boʻlsa, maʼlumoti aralashmasin */
  try { const id = localStorage.getItem('go108.tgu'); if (id !== String(user.id)) { for (const k of Object.keys(localStorage)) if (k.startsWith('go108.') && k !== 'go108.voice') localStorage.removeItem(k); localStorage.setItem('go108.tgu', String(user.id)); localStorage.setItem('go108.set', JSON.stringify({ lang: ['uz', 'ru', 'en', 'ko', 'de'].includes(user.language_code) ? user.language_code : user.language_code ? 'en' : 'uz' })); } } catch { }
}
const qs = new URLSearchParams(location.search), bid = (/^\d{4,20}$/.exec(qs.get('b') || '') || [ss.get('go108.bid') || ''])[0]; if (data && bid) ss.put('go108.bid', bid);
const G = self.TGW = { bid, q0: location.search, k0: location.hash, on: !!data, data, user, hand: !data && !native ? h.get('h') || '' : '', start: (ss.get('go108.tgs') ? '' : h.get('tgWebAppStartParam') || p.get('start_param') || ''), get W() { return self.Telegram?.WebApp; }, ready: null };
if (G.on) { ss.put('go108.tgs', '1'); document.documentElement.classList.add('tgw'); G.ready = new Promise(r => { const s = document.createElement('script'); s.src = 'https://telegram.org/js/telegram-web-app.js'; s.onload = () => r(self.Telegram?.WebApp || null); s.onerror = () => r(null); document.head.append(s); }); }
if (G.hand) history.replaceState(null, '', location.pathname + location.search);
})();
