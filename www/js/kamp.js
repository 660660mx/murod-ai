/* T4 — Bosqichma-bosqich kampaniya: Oʻzbekiston boʻylab yurish.
   Har joyda IQ'ingizdan ~30% kuchli bot(lar); bosqich sari raqiblar soni ortadi. */
(function () {
'use strict';
const S = STORE, t = self.t, esc = s => String(s ?? '').replace(/[&<>"']/g, c => '&#' + c.charCodeAt(0) + ';');

/* 72 ta mashhur joy — yoʻnalish tartibida (Toshkentdan Qoraqalpogʻistongacha) */
const PLACES = [
  ['Amir Temur xiyoboni', 'Toshkent'], ['Chorsu bozori', 'Toshkent'], ['Hazrati Imom', 'Toshkent'], ['Minor masjidi', 'Toshkent'], ['Toshkent TV minorasi', 'Toshkent'], ['Magic City', 'Toshkent'], ['Yangi Oʻzbekiston bogʻi', 'Toshkent'],
  ['Chorvoq suv ombori', 'Toshkent v.'], ['Chimyon choʻqqisi', 'Toshkent v.'], ['Beldersoy', 'Toshkent v.'], ['Amirsoy', 'Toshkent v.'], ['Bekobod', 'Toshkent v.'],
  ['Sardoba', 'Sirdaryo'], ['Zomin milliy bogʻi', 'Jizzax'], ['Baxmal', 'Jizzax'],
  ['Registon', 'Samarqand'], ['Shohizinda', 'Samarqand'], ['Bibixonim masjidi', 'Samarqand'], ['Goʻri Amir', 'Samarqand'], ['Ulugʻbek rasadxonasi', 'Samarqand'], ['Imom Buxoriy', 'Samarqand'], ['Afrosiyob', 'Samarqand'], ['Siyob bozori', 'Samarqand'], ['Konigil qogʻoz', 'Samarqand'],
  ['Oqsaroy (Shahrisabz)', 'Qashqadaryo'], ['Koʻk Gumbaz', 'Qashqadaryo'], ['Doʻt Kumbaz', 'Qashqadaryo'], ['Qarshi', 'Qashqadaryo'],
  ['Termiz', 'Surxondaryo'], ['Sulton Saodat', 'Surxondaryo'], ['Al-Hakim at-Termiziy', 'Surxondaryo'], ['Boysun togʻlari', 'Surxondaryo'], ['Sangardak sharsharasi', 'Surxondaryo'],
  ['Poi Kalon', 'Buxoro'], ['Ark qalʼasi', 'Buxoro'], ['Labi Hovuz', 'Buxoro'], ['Chor Minor', 'Buxoro'], ['Somoniylar maqbarasi', 'Buxoro'], ['Chashma Ayub', 'Buxoro'], ['Bahouddin Naqshband', 'Buxoro'], ['Sitorai Mohi Xosa', 'Buxoro'],
  ['Nurota', 'Navoiy'], ['Sentob qishlogʻi', 'Navoiy'], ['Oqtosh', 'Navoiy'], ['Qizilqum', 'Navoiy'],
  ['Ichan Qalʼa', 'Xiva'], ['Kalta Minor', 'Xiva'], ['Islomxoʻja minorasi', 'Xiva'], ['Toshhovli saroyi', 'Xiva'], ['Juma masjidi', 'Xiva'], ['Pahlavon Mahmud', 'Xiva'],
  ['Urganch', 'Xorazm'], ['Tuproqqalʼa', 'Xorazm'], ['Ayozqalʼa', 'Xorazm'],
  ['Qoʻqon saroyi', 'Fargʻona'], ['Margʻilon ipak', 'Fargʻona'], ['Rishton sopol', 'Fargʻona'], ['Chimyon', 'Fargʻona'], ['Shohimardon', 'Fargʻona'], ['Fargʻona bogʻi', 'Fargʻona'],
  ['Bobur bogʻi', 'Andijon'], ['Andijon bozori', 'Andijon'], ['Qorasuv', 'Andijon'],
  ['Chortoq', 'Namangan'], ['Pop', 'Namangan'], ['Namangan gullari', 'Namangan'],
  ['Moʻynoq kemalari', 'Qoraqalpogʻiston'], ['Orol dengizi', 'Qoraqalpogʻiston'], ['Nukus (Savitskiy)', 'Qoraqalpogʻiston'], ['Mizdakxan', 'Qoraqalpogʻiston'], ['Chilpiq', 'Qoraqalpogʻiston'], ['Ustyurt platosi', 'Qoraqalpogʻiston'], ['Sudochye koʻli', 'Qoraqalpogʻiston']
];

const myIq = () => { const m = (self.ME && ME()) || null; return Math.round(m?.iq ?? S.me.iq ?? 100); };
/* bosqich sozlamasi: bot IQ = odam IQ × 1.3; raqiblar soni bosqich sari 2 → 7 */
function stageCfg(i) {
  const lv = Math.max(60, Math.min(195, Math.round(myIq() * 1.3)));
  const n = Math.min(7, 2 + Math.floor(i / 12));
  return { n, team: 0, mode: 'single', packs: 1, deal: 5, stake: 0, soft: 0, level: 'mix', lv, kamp: i };
}

const row = (p, i, st) => `<button class="kp kp-${st}"${st === 'now' ? ` data-kpl="${i}"` : ''}${st === 'lock' ? ' disabled' : ''}>
  <i class="kpn">${st === 'ok' ? '✓' : i + 1}</i>
  <div class="kpi"><b>${esc(p[0])}</b><small>${esc(p[1])} · ${t('kampOpp', { n: Math.min(7, 2 + Math.floor(i / 12)) })}</small></div>
  <em class="kps">${st === 'ok' ? t('kampDone') : st === 'now' ? t('kampPlay') : '🔒'}</em></button>`;

function page() {
  const done = S.get('kamp', 0), total = PLACES.length, pct = Math.round(done / total * 100);
  const list = PLACES.map((p, i) => row(p, i, i < done ? 'ok' : i === done ? 'now' : 'lock')).join('');
  return `<div class="pg kamp">
    <div class="kamp-h"><h2>🇺🇿 ${t('kampT')}</h2><p class="mut">${t('kampBanS')}</p>
    <div class="pb"><i style="width:${pct}%"></i></div>
    <p class="mut">${done}/${total}${done >= total ? ' · 🏆 ' + t('kampAll') : ''}</p></div>
    <div class="kpath">${list}</div></div>`;
}

function banner() {
  const done = S.get('kamp', 0), total = PLACES.length;
  return `<button class="kamp-ban" data-go="kamp"><span class="kb-f">🇺🇿</span><div class="kb-t"><b>${t('kampT')}</b><small>${done}/${total} · ${t('kampBanS')}</small></div><span class="kb-go">${done >= total ? '🏆' : '▶'}</span></button>`;
}

let at = null;
self.KAMP = {
  n: () => Math.min(PLACES.length, (S.get('kamp', 0) || 0) + 1),
  page, banner, PLACES,
  play(i) { if (i !== S.get('kamp', 0)) return; at = i; APP.begin(stageCfg(i)); },
  won(i) { const d = S.get('kamp', 0); if (i === d && d < PLACES.length) { S.put('kamp', d + 1); try { S.sfx('win'); } catch {} } },
  /* oʻyin yopilganda kampaniya sahifasiga qaytish */
  back() { if (at == null) return false; const won = S.get('kamp', 0) > at; at = null; if (won) { const d = S.get('kamp', 0); APP.toast?.(t('kampWin', { n: PLACES[d - 1][0] })); } APP.go('kamp', true); return true; }
};
if (self.SOC && SOC.P) SOC.P.kamp = () => page();
document.addEventListener('click', e => { const b = e.target.closest && e.target.closest('[data-kpl]'); if (b) self.KAMP.play(+b.dataset.kpl); });
})();
