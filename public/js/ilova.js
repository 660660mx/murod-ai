// APK (Capacitor) va oddiy brauzer uchun umumiy qatlam. Brauzerda hammasi avvalgidek ishlaydi.
const C = globalThis.Capacitor, P = C?.Plugins || {};
export const APK = !!C?.isNativePlatform?.();
// APK ichida sahifa telefonning o'zidan ochiladi, shuning uchun server manzili alohida yoziladi (sozlama.js)
export const SERVER = APK ? globalThis.STOL_SERVER : globalThis.location?.origin;
export const wsUrl = () => SERVER.replace(/^http/, 'ws');
export const havola = (q = '') => `${SERVER}/${q}`;
export async function ulash(title, text, url) { // true: ulashish oynasi ochildi
  if (APK && P.Share) { try { await P.Share.share({ title, text, url, dialogTitle: 'Do‘stga yuborish' }); } catch (e) { if (!/cancel/i.test(e?.message || '')) return false; } return true; }
  if (navigator.share) { try { await navigator.share({ title, text, url }); return true; } catch (e) { return e.name === 'AbortError'; } }
  return false;
}
export async function nusxala(t) { if (APK && P.Clipboard) return P.Clipboard.write({ string: t }); return navigator.clipboard.writeText(t); }
export function ilovaniUla({ orqaga, havolaKeldi, faol }) {
  if (!APK || !P.App) return;
  P.App.addListener('backButton', () => { if (!orqaga()) P.App.minimizeApp(); });
  P.App.addListener('appStateChange', (s) => faol(!!s.isActive));
  const och = (u) => { if (u) try { havolaKeldi(new URL(u).searchParams); } catch {} };
  P.App.addListener('appUrlOpen', (e) => och(e?.url)); P.App.getLaunchUrl().then((r) => och(r?.url)).catch(() => {});
}
