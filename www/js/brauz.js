/* 2.4: robot adminning brauzeri — suhbat ichida haqiqiy saytni ochib koʻrsatadi va tushuntiradi.
   Ichida ochib boʻladigan saytlar (Wikipedia, qidiruv, oʻyin sayti) darhol koʻrinadi; YouTube, Instagram, TikTok, Telegram kabi
   saytlar oʻz ichida ochilishni taqiqlaydi, shuning uchun ular foydalanuvchining OʻZ brauzerida ochiladi (ilova aralashmaydi, kirish xavfsiz). */
(function () {
'use strict';
const S = STORE, W = (...a) => a[{ uz: 0, ru: 1 }[S.set.lang] ?? 2], { esc } = TABLE, G8 = self.Capacitor?.isNativePlatform?.() ? self.Capacitor.Plugins : null;
/* oʻz ichida ochib boʻlmaydigan (framebusting) saytlar — bularni tashqi brauzerda ochamiz */
const TASHQI = /youtube\.com|youtu\.be|instagram\.com|tiktok\.com|t\.me|telegram\.|facebook\.com|accounts\.google|mail\.google|login|signin|\/auth/i;
const I = (d) => `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${d}</svg>`;
const IC = { back: I('<path d="M15 5l-7 7 7 7"/>'), ext: I('<path d="M14 4h6v6M20 4l-9 9M18 13v6a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h6"/>'), x: I('<path d="M6 6l12 12M18 6L6 18"/>'), go: I('<path d="M5 12h14M13 5l7 7-7 7"/>') };
const norm = u => { u = String(u || '').trim(); if (!u) return ''; if (/^https?:\/\//i.test(u)) return u; if (/^[\w-]+(\.[\w-]+)+/.test(u)) return 'https://' + u; return 'https://www.google.com/search?q=' + encodeURIComponent(u); };
const tashqiOch = u => { try { if (G8?.Browser?.open) return G8.Browser.open({ url: u }); } catch { } if (self.BROW?.open && G8) return BROW.open(u); window.open(u, '_blank', 'noopener'); };

function och(host, o = {}) {
  const e = document.createElement('div'); e.className = 'brz';
  e.innerHTML = `<div class="brzt"><button data-k="back" aria-label="‹">${IC.back}</button><input class="brzu in" inputmode="url" placeholder="${W('Sayt yoki qidiruv', 'Сайт или поиск', 'Site or search')}"><button data-k="ext" aria-label="${W('Oʻz brauzerimda', 'В своём браузере', 'In my browser')}">${IC.ext}</button><button data-k="x" aria-label="${t('close')}">${IC.x}</button></div><div class="brzb"><iframe class="brzf" referrerpolicy="no-referrer" sandbox="allow-scripts allow-same-origin allow-forms allow-popups allow-popups-to-escape-sandbox"></iframe><div class="brzm" hidden></div><div class="brzl" hidden><i class="spin"></i></div></div>`;
  host.append(e); const fr = e.querySelector('.brzf'), inp = e.querySelector('.brzu'), msg = e.querySelector('.brzm'), ld = e.querySelector('.brzl'); let cur = '', tm = 0, on = true;
  const tashqiKort = (u, why) => { msg.hidden = false; ld.hidden = true; fr.style.visibility = 'hidden'; msg.innerHTML = `<div class="brzc"><b>${W('Bu saytni shu yerda koʻrsatib boʻlmaydi', 'Этот сайт нельзя показать здесь', 'This site cannot be shown here')}</b><p>${why || W('Xavfsizlik uchun uni oʻz brauzeringizda ochaman. Kirish va parollar faqat sizda qoladi.', 'Для безопасности открою его в вашем браузере. Входы и пароли остаются только у вас.', 'For safety it opens in your own browser. Logins and passwords stay only with you.')}</p><button class="btn go" data-k="ext2">🌐 ${W('Oʻz brauzerimda ochish', 'Открыть в браузере', 'Open in my browser')}</button></div>`; };
  function goto(u, label) { u = norm(u); if (!u) return; cur = u; inp.value = u.replace(/^https?:\/\//, ''); msg.hidden = true; clearTimeout(tm);
    if (TASHQI.test(u)) { tashqiKort(u); o.koʻrsat?.(label || u, true); return; }
    fr.style.visibility = 'hidden'; ld.hidden = false; let yuklandi = false; fr.onload = () => { yuklandi = true; clearTimeout(tm); if (!on) return; ld.hidden = true; fr.style.visibility = 'visible'; }; tm = setTimeout(() => { if (!yuklandi && on) tashqiKort(u, W('Sayt javob bermadi. Oʻz brauzeringizda ochib koʻraylik.', 'Сайт не ответил. Откроем в вашем браузере.', 'The site did not respond. Let us open it in your browser.')); }, 6000); try { fr.src = u; } catch { tashqiKort(u); } o.koʻrsat?.(label || u, false); }
  e.addEventListener('click', z => { const k = z.target.closest('[data-k]')?.dataset.k; if (!k) return; z.stopPropagation(); if (k === 'x') return o.yop?.(); if (k === 'ext' || k === 'ext2') return tashqiOch(cur); if (k === 'back') { try { fr.contentWindow.history.back(); } catch { } } });
  inp.addEventListener('keydown', z => { if (z.key === 'Enter') goto(inp.value); });
  return { e, goto, url: () => cur, yop() { on = false; clearTimeout(tm); e.remove(); } };
}
self.BRAUZ = { och, tashqi: u => TASHQI.test(norm(u)), tashqiOch: u => tashqiOch(norm(u)) };
})();
