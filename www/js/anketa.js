/* Majburiy anketa: tugʻilgan yil, jins, davlat, viloyat. Toʻlmaguncha oʻyin ochilmaydi. Aniq manzil soʻralmaydi */
(function () {
'use strict';
const S = STORE, N = NET, $ = s => document.querySelector(s), { esc } = TABLE;
const W = { h: ['Oʻzingiz haqingizda', 'О себе', 'About you', '내 정보', 'Über dich'], p: ['Davom etish uchun toʻldiring. Bir marta soʻraladi.', 'Заполните, чтобы продолжить. Спрашиваем один раз.', 'Fill this in to continue. We ask only once.', '계속하려면 입력하세요. 한 번만 묻습니다.', 'Zum Fortfahren ausfüllen. Wir fragen nur einmal.'], y: ['Tugʻilgan yil', 'Год рождения', 'Year of birth', '출생 연도', 'Geburtsjahr'], g: ['Jins', 'Пол', 'Gender', '성별', 'Geschlecht'], c: ['Davlat', 'Страна', 'Country', '국가', 'Land'], r: ['Viloyat yoki hudud', 'Область или регион', 'Region', '지역', 'Region'], s: ['Tanlang', 'Выберите', 'Choose', '선택', 'Auswählen'], ok: ['Davom etish', 'Продолжить', 'Continue', '계속', 'Weiter'], n: ['Hudud va jins profilingizda koʻrinadi. Yosh faqat statistika uchun. Aniq manzil va GPS soʻralmaydi.', 'Регион и пол видны в профиле. Возраст только для статистики. Точный адрес и GPS не запрашиваем.', 'Region and gender show on your profile. Age is used only for statistics. We never ask for an exact address or GPS.', '지역과 성별은 프로필에 표시됩니다. 나이는 통계에만 쓰입니다. 정확한 주소나 GPS는 묻지 않습니다.', 'Region und Geschlecht stehen im Profil. Das Alter dient nur der Statistik. Keine genaue Adresse, kein GPS.'], u: ['Bu oʻyin 18 yoshdan kattalar uchun.', 'Игра только для лиц старше 18 лет.', 'This game is for people aged 18 and over.', '이 게임은 만 18세 이상만 이용할 수 있습니다.', 'Dieses Spiel ist ab 18 Jahren.'], e: ['Hamma qatorni toʻldiring', 'Заполните все поля', 'Fill in every field', '모든 항목을 입력하세요', 'Bitte alles ausfüllen'], l: ['Maʼlumot yuklanmadi, internetni tekshiring', 'Данные не загрузились, проверьте интернет', 'Could not load the data, check your connection', '데이터를 불러오지 못했습니다. 인터넷을 확인하세요', 'Daten nicht geladen, prüfe die Verbindung'], x: ['Yopish', 'Закрыть', 'Close', '닫기', 'Schließen'], b: ['Yosh, jins va hududni oʻzgartirish', 'Изменить возраст, пол и регион', 'Change age, gender and region', '나이, 성별, 지역 변경', 'Alter, Geschlecht, Region ändern'] };
const LX = () => Math.max(0, ['uz', 'ru', 'en', 'ko', 'de'].indexOf(S.set.lang)), w = k => W[k][LX()];
let P = null; const geo = () => P ||= new Promise((ok, no) => { if (self.GEO108) return ok(); const s = document.createElement('script'); s.src = OV('js/geo.js'); s.onload = ok; s.onerror = () => { P = null; s.remove(); no(); }; document.head.append(s); });
let NM = {}; const cname = c => { const l = S.set.lang; if (!NM[l]) try { NM[l] = new Intl.DisplayNames([l, 'en'], { type: 'region' }); } catch { NM[l] = { of: x => x }; } return NM[l].of(c) || c; };
const near = 'UZ KZ KG TJ TM RU TR KR'.split(' '), rn = r => S.set.lang === 'ru' && r[4] || r[1], opt = (v, n, s) => `<option value="${esc(v)}"${String(s) === String(v) ? ' selected' : ''}>${esc(n)}</option>`, regs = (c, v) => `<option value="">${w('s')}</option>` + (self.GEO108?.[c] || []).map(r => opt(r[0], rn(r), v)).join('');
/* vaqt mintaqasidan davlat taxmini: faqat tanlab qoʻyiladi, odam oʻzi tasdiqlaydi */
const guess = () => { try { const z = Intl.DateTimeFormat().resolvedOptions().timeZone; return { 'Asia/Tashkent': 'UZ', 'Asia/Samarkand': 'UZ', 'Asia/Almaty': 'KZ', 'Asia/Bishkek': 'KG', 'Asia/Dushanbe': 'TJ', 'Asia/Ashgabat': 'TM', 'Europe/Moscow': 'RU', 'Europe/Istanbul': 'TR', 'Asia/Seoul': 'KR', 'Europe/Berlin': 'DE' }[z] || ''; } catch { return ''; } };
let el = null, edit = false; const shut = () => { el?.remove(); el = null; };
async function show(ed) {
  if (el) return; edit = !!ed; el = document.createElement('div'); el.id = 'anq'; el.setAttribute('role', 'dialog'); el.setAttribute('aria-modal', 'true'); el.setAttribute('aria-label', w('h')); ($('#app') || document.body).append(el); paint({ ...(S.me.anq || {}), ...(N.me?.anq ? { byr: N.me.byr, gender: N.me.gender, co: N.me.co, rg: N.me.rg } : {}) });
}
const cur = () => ({ byr: +$('#aqy').value || 0, gender: el.querySelector('[data-aqg][aria-pressed=true]')?.dataset.aqg || '', co: $('#aqc').value, rg: $('#aqr').value });
async function paint(v) {
  const e0 = el; let bad = 0; try { await geo(); } catch { bad = 1; } if (el !== e0 || !el) return; const Y = new Date().getFullYear(), gn = v.gender || (['m', 'f'].includes(S.me.gender) ? S.me.gender : ''), co = v.co || guess();
  if (bad) { el.innerHTML = `<div class="bx"><h2>${w('h')}</h2><p>${w('l')}</p><button class="btn go" data-aq="re">${w('ok')}</button></div>`; return; }
  const all = Object.keys(GEO108).filter(c => !near.includes(c)).map(c => [c, cname(c)]).sort((a, b) => a[1].localeCompare(b[1], S.set.lang));
  el.innerHTML = `<form class="bx"><h2>${w('h')}</h2><p>${w('p')}</p>${edit ? '' : `<div class="seg aql">${I18N.LANGS.map(([k, n]) => `<button type="button" data-aql="${k}" aria-pressed="${k === S.set.lang}">${n}</button>`).join('')}</div>`}
  <label>${w('y')}<select class="in" id="aqy"><option value="">${w('s')}</option>${Array.from({ length: 101 }, (_, i) => Y - 10 - i).map(y => opt(y, y, v.byr)).join('')}</select></label>
  <div><span class="lb">${w('g')}</span><div class="seg">${[['m', t('male')], ['f', t('female')]].map(([k, n]) => `<button type="button" data-aqg="${k}" aria-pressed="${gn === k}">${n}</button>`).join('')}</div></div>
  <label>${w('c')}<select class="in" id="aqc"><option value="">${w('s')}</option>${near.map(c => opt(c, cname(c), co)).join('')}<option disabled>──────</option>${all.map(([c, n]) => opt(c, n, co)).join('')}</select></label>
  <label>${w('r')}<select class="in" id="aqr">${regs(co, v.rg)}</select></label><p class="nt" id="aqe" role="alert"></p><button class="btn go">${w('ok')}</button>${edit ? `<button type="button" class="btn gh" data-aq="x">${w('x')}</button>` : ''}<p class="nt">${w('n')}</p></form>`;
}
document.addEventListener('change', e => { if (el && e.target.id === 'aqc') $('#aqr').innerHTML = regs(e.target.value, ''); });
document.addEventListener('click', e => { const o = e.target.closest('[data-anketa]'); if (o) { e.stopPropagation(); return void show(1); } if (!el || !el.contains(e.target)) return; e.stopPropagation(); const b = e.target.closest('button'); if (!b) return; if (b.dataset.aqg) return el.querySelectorAll('[data-aqg]').forEach(x => x.setAttribute('aria-pressed', x === b)); if (b.dataset.aql) { const v = cur(); S.set.lang = b.dataset.aql; S.save(); APP.load?.(); return void paint(v); } if (b.dataset.aq === 'x') return shut(); if (b.dataset.aq === 're') return void paint({}); }, true);
document.addEventListener('submit', async e => {
  if (!el || !el.contains(e.target)) return; e.preventDefault(); const v = cur(), er = $('#aqe'), b = el.querySelector('.btn.go'); er.textContent = ''; if (!v.byr || !v.gender || !v.co || !v.rg) return void (er.textContent = w('e')); if (new Date().getFullYear() - v.byr < 18) return void (er.textContent = w('u'));
  if (N.ok) { b.disabled = true; const r = await N.do('anq', v); b.disabled = false; if (r.err) return void (er.textContent = r.err === 'yosh18' ? w('u') : r.err === 'anketa' ? w('e') : N.why(r.err)); }
  S.me.anq = v; S.me.gender = v.gender; S.save(); shut(); if (edit) { APP.load?.(); } APP.anqDone?.();
});
/* qachon soʻraladi: hisob ochilgan, oʻyin stoli ochiq emas va anketa hali yoʻq */
async function check() {
  if (el || !S.me.ok || APP.page === 'hello' || TABLE.open) return; if (N.ok) { if (!N.me || N.me.anq || !N.conf?.anq) return; if (S.me.anq) { const r = await N.do('anq', S.me.anq); if (!r.err || r.err === 'net') return; S.me.anq = null; S.save(); } return show(); }
  if (!N.token && !S.me.anq && !(N.has && navigator.onLine)) show();
}
N.on('up', () => setTimeout(check, 400)); setInterval(check, 2500); APP.anketa = show; APP.anqTxt = () => w('b');
})();
