/* 2.9: telefonni qimirlatib oʻynash va doimiy ovoz tugmasi.
   Tortish (oʻziga) – olish yoki pas; oʻngga/chapga – keyingi/oldingi karta; oldinga itarish – yurish. 2–3 sm yetadi.
   Hisob: tezlanish → tezlik (sekin soʻnadi), yoʻnalish birinchi turtkidan olinadi, qaytish harakati sanalmaydi */
(function () {
'use strict';
const S = STORE, C = CARDS, $ = q => document.querySelector(q), W = (...a) => a[{ uz: 0, ru: 1 }[S.set.lang] ?? 2];
/* ================= 1. Harakatni aniqlash ================= */
const LV = [1.45, 1, .72]; /* sezgirlik: past, oʻrta, yuqori */
function aniq(on) {
  let vx = 0, vs = 0, pk = 0, As = 0, tt = 0, blok = 0, qarz = null, tinch = 0, k = 1, tayyor = true, cho = 0, nz = 0, son0 = 0;
  return { set k(x) { k = x; }, tur() { vx = vs = pk = 0; blok = tt + .25; },
    /* a – tezlanish (m/s²), u – tepaga qaragan birlik vektor, rot – burilish (gradus/s) */
    ber(a, u, rot, dt) {
      if (!(dt > 0) || dt > .2) dt = .016; tt += dt; const q = Math.exp(-dt / 2.5), m = Math.hypot(u[2], u[1]) || 1, s = a[1] * -u[2] / m + a[2] * u[1] / m; /* «oʻziga» yoʻnalishi: ekran tik boʻlsa z, yotiq boʻlsa −y */
      const A = Math.hypot(a[0], s), c = Math.exp(-dt / .05); As = As * c + A * (1 - c); pk = Math.max(pk * Math.exp(-dt / .12), A); vx = (vx + a[0] * dt) * q; vs = (vs + s * dt) * q;
      if (As < .5) tinch += dt; else tinch = 0; if (tinch > .07) { const z = Math.exp(-dt / .025); vx *= z; vs *= z; } /* telefon toʻxtadi: tezlik ham nol */
      if (rot > 170) { vx *= .5; vs *= .5; blok = Math.max(blok, tt + .12); return; } const X = Math.abs(vx), Y = Math.abs(vs), v = Math.max(X, Y), e5 = Math.exp(-dt / 4); nz = nz * e5 + Math.min(.25, v) * (1 - e5); const th = Math.max(.062 * k, nz * 2.2, cho); cho *= Math.exp(-dt / .45); /* uzluksiz silkinishda (yurish, mashina) chegara koʻtariladi; katta siltashning qoldigʻi ham sanalmaydi */
      if (!tayyor) { if (v > son0) son0 = v; cho = Math.max(cho, son0 * .42); if (v < th * .45) tayyor = true; else if (qarz && !(vx * qarz.x > 0 || vs * qarz.s > 0) && v > th) { tayyor = true; son0 = 0; } else return; } if (tt < blok || v < th || pk < .75 * k) return; if (qarz && tt > qarz.t) qarz = null;
      const yon = X > Y * 1.2, old = Y > X * 1.2; if (!yon && !old) return; const g = yon ? (vx > 0 ? 'ong' : 'chap') : vs > 0 ? 'tort' : 'it', tk = { ong: 'chap', chap: 'ong', tort: 'it', it: 'tort' }[g]; tayyor = false; son0 = v;
      if (qarz && qarz.g === g) { qarz = { g: '', t: tt + .5, x: yon ? Math.sign(vx) : 0, s: old ? Math.sign(vs) : 0 }; return; } /* qoʻl joyiga qaytdi */
      qarz = { g: tk, t: tt + 1.5, x: yon ? Math.sign(vx) : 0, s: old ? Math.sign(vs) : 0 }; on(g, v);
    } };
}
/* ================= 2. Oʻyin bilan bogʻlash ================= */
let yoq = false, sinov = null, kelgan = 0, son = 0; const cfg = Object.assign({ on: 0, k: 1 }, S.get('hrk', {})), keep = () => S.put('hrk', cfg), ios = /iP(hone|ad|od)/.test(navigator.userAgent) ? -1 : 1;
const D = aniq(g => { son++; if (sinov) return sinov(g); bajar(g); }); D.k = LV[cfg.k] || 1;
const ev = e => { const b = e.accelerationIncludingGravity, a = e.acceleration; if (!b || b.x == null) return; kelgan++; let ax, ay, az, ux, uy, uz; if (a && a.x != null) { ax = a.x; ay = a.y; az = a.z; ux = b.x - ax; uy = b.y - ay; uz = b.z - az; } else { const q = .92; gr[0] = gr[0] * q + b.x * (1 - q); gr[1] = gr[1] * q + b.y * (1 - q); gr[2] = gr[2] * q + b.z * (1 - q); [ux, uy, uz] = gr; ax = b.x - ux; ay = b.y - uy; az = b.z - uz; } const n = Math.hypot(ux, uy, uz) || 1, r = e.rotationRate || {}; const now = e.timeStamp, dt = (now - t0) / 1000; t0 = now; D.ber([ax * ios, ay * ios, az * ios], [ux / n * ios, uy / n * ios, uz / n * ios], Math.hypot(r.alpha || 0, r.beta || 0, r.gamma || 0), dt); }; const gr = [0, 9.8, 0]; let t0 = 0;
const tek = () => D.tur();
function ulan(v) { if (v === yoq) return; yoq = v; const f = v ? addEventListener : removeEventListener; f('devicemotion', ev); f('pointerdown', tek, true); f('pointerup', tek, true); }
const kerak = () => !!(sinov || cfg.on && TABLE.open && !document.hidden); setInterval(() => ulan(kerak()), 500);
function strelka(g, ok) { const e = document.createElement('div'); e.className = 'hrs ' + g + (ok ? '' : ' yoq'); e.innerHTML = '<svg viewBox="0 0 48 48"><path d="M24 4 44 26H32v18H16V26H4Z"/></svg>'; $('#game').append(e); setTimeout(() => e.remove(), 620); }
function bajar(g) {
  const V = TABLE.V, v = V?.v; if (!v || V.st !== 'play' || v.phase !== 'play' || V.watch || V.wt) return;
  const dl = $('#dlg'); if (!dl.hidden) { const B = [...dl.querySelectorAll('.su4 button')]; if (!B.length) return; let i = B.findIndex(b => b.classList.contains('hrt')); if (g === 'it') { if (i < 0) return; S.buzz(25); return B[i].click(); } if (g === 'tort') { S.buzz(15); return dl.querySelector('[data-x]')?.click(); } i = i < 0 ? (g === 'ong' ? 0 : 3) : (i + (g === 'ong' ? 1 : 3)) % 4; B.forEach((b, k) => b.classList.toggle('hrt', k === i)); return S.buzz(10); }
  const H = [...document.querySelectorAll('#hd [data-c]')].map(e => +e.dataset.c); let ok = true;
  if (g === 'ong' || g === 'chap') { if (!H.length) return; let i = H.indexOf(TABLE.up); if (i < 0) { const P = TABLE.mine() ? TABLE.pg() : null, L = P ? H.filter(c => P.legal(c)) : []; i = H.indexOf(g === 'ong' ? L[0] ?? H[0] : L.at(-1) ?? H.at(-1)); } else i = Math.max(0, Math.min(H.length - 1, i + (g === 'ong' ? 1 : -1))); TABLE.sel(H[i]); S.buzz(10); S.sfx('tap'); }
  else if (!TABLE.mine()) { ok = false; }
  else if (g === 'it') { if (TABLE.up === null || TABLE.up === undefined) { ok = false; APP.toast(W('Avval kartani oʻngga yoki chapga surib tanlang', 'Сначала выберите карту движением вправо или влево', 'First pick a card by moving right or left')); } else { const c = TABLE.up; S.buzz(25); if (S.set.oneTap) { TABLE.tap(c); } else TABLE.tap(c); } }
  else { const pas = v.drew && !v.cover && !v.pend; S.buzz(25); TABLE.act(pas ? 'pass' : 'draw', { m: 1 }); }
  strelka(g, ok);
}
/* ================= 3. Tugma va yoʻriqnoma ================= */
const IC = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="8" y="5" width="8" height="14" rx="2"/><path d="M5 9 2.500 12 5 15M19 9l2.500 3-2.500 3"/></svg>';
async function ruxsat() { /* yangi Chromium ham shu funksiyani beradi, lekin Android ilovada ruxsat soʻralmaydi: rad javobi faqat iPhone uchun toʻsiq */ try { if (self.DeviceMotionEvent?.requestPermission) { const r = await DeviceMotionEvent.requestPermission(); if (ios < 0) return r === 'granted'; } } catch { if (ios < 0) return false; } return 'DeviceMotionEvent' in self; }
async function tg() { if (cfg.on) { cfg.on = 0; keep(); paint(); ulan(false); return APP.toast(W('Harakat bilan oʻynash oʻchdi', 'Управление движением выключено', 'Motion play is off')); } if (!await ruxsat()) return APP.toast(W('Bu telefonda harakat sezgichi ochilmadi', 'Датчик движения недоступен', 'The motion sensor is not available')); cfg.on = 1; keep(); paint(); S.buzz(20); ulan(kerak()); if (!cfg.seen) { cfg.seen = 1; keep(); return yoriq(); } APP.toast(W('📱 Harakat bilan oʻynash yoqildi', '📱 Управление движением включено', '📱 Motion play is on')); }
function yoriq() {
  const Q = [['tort', W('Oʻzingizga torting', 'Потяните к себе', 'Pull toward you'), W('karta olasiz; pas mumkin boʻlsa – pas', 'взять карту; если можно – пас', 'draw a card, or pass when allowed')], ['ong', W('Oʻngga yoki chapga suring', 'Сдвиньте вправо или влево', 'Move right or left'), W('tanlov bitta kartaga suriladi', 'выбор сдвигается на одну карту', 'the selection moves by one card')], ['it', W('Oldinga itaring', 'Толкните вперёд', 'Push forward'), W('tanlangan karta yuriladi', 'выбранная карта ходит', 'the selected card is played')]];
  const ulg = { n: 0 }; let tm; const off = () => { sinov = null; clearTimeout(tm); ulan(kerak()); };
  APP.dlg(`<h2>📱 ${W('Harakat bilan oʻynash', 'Игра движением', 'Motion play')}</h2><div class="hrq">${Q.map(([k, a, b]) => `<div data-g="${k}"><i class="hrt1 ${k}">${IC}</i><span><b>${a}</b><small>${b}</small></span></div>`).join('')}</div><p class="nt" id="hrn">${W('2–3 sm tez siltash yetadi. Hozir sinab koʻring – telefonni qimirlating.', 'Достаточно быстрого движения на 2–3 см. Попробуйте сейчас.', 'A quick 2–3 cm move is enough. Try it now.')}</p><div class="seg">${[W('Past', 'Низкая', 'Low'), W('Oʻrta', 'Средняя', 'Medium'), W('Yuqori', 'Высокая', 'High')].map((x, i) => `<button data-k="${i}" aria-pressed="${cfg.k === i}">${x}</button>`).join('')}</div><p class="nt">${W('Sezgirlik. Qoʻlni joyiga qaytarish sanalmaydi.', 'Чувствительность. Возврат руки не считается.', 'Sensitivity. Moving your hand back is not counted.')}</p><button class="btn go" data-x>${W('Tayyor', 'Готово', 'Done')}</button>`, e => { const b = e.target.closest('[data-k]'); if (b) { cfg.k = +b.dataset.k; D.k = LV[cfg.k]; keep(); $('#dlg').querySelectorAll('[data-k]').forEach(z => z.setAttribute('aria-pressed', z === b)); } if (e.target.closest('[data-x]')) { off(); APP.dlg(); } });
  const k0 = kelgan; sinov = g => { const e = $('#hrn'); if (!e) return off(); S.buzz(15); ulg.n++; e.innerHTML = `<b>✓ ${{ tort: W('Oʻzingizga tortdingiz', 'К себе', 'Toward you'), it: W('Oldinga itardingiz', 'Вперёд', 'Forward'), ong: W('Oʻngga', 'Вправо', 'Right'), chap: W('Chapga', 'Влево', 'Left') }[g]}</b>`; const r = $(`.hrq [data-g="${g === 'chap' ? 'ong' : g}"]`); r?.classList.add('ok'); }; ulan(true);
  tm = setTimeout(() => { if (kelgan === k0 && $('#hrn')) $('#hrn').textContent = W('Sezgichdan maʼlumot kelmayapti. Telefon sozlamasida «Harakat sezgichlari» yoqilganini tekshiring.', 'Датчик молчит. Проверьте доступ к датчикам движения.', 'No sensor data. Check that motion sensors are allowed.'); }, 2500);
}
/* ================= 4. Pastda chapdagi doimiy ovoz tugmasi ================= */
const MIC = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.200" stroke-linecap="round"><rect x="9" y="3" width="6" height="11" rx="3" fill="currentColor"/><path d="M5.500 11.500a6.500 6.500 0 0 0 13 0M12 18v3"/><path class="cz" d="M4 4l16 16"/></svg>';
const ov = document.createElement('button'); ov.id = 'ovz'; ov.type = 'button'; ov.dataset.novoice = ''; ov.innerHTML = MIC; ov.hidden = true; $('#app').append(ov); ov.addEventListener('click', e => { e.stopPropagation(); VOICE.toggle(); paint(); setTimeout(paint, 500); });
function paint() {
  const on = !!self.VOICE?.on, n = $('#nav'), b = TABLE.open ? $('#game .own') : n && n.offsetHeight > 20 && !n.hidden ? n : null; ov.hidden = !b; ov.classList.toggle('ac', on); ov.setAttribute('aria-pressed', on); ov.setAttribute('aria-label', W('Ovozli boshqaruv', 'Голосовое управление', 'Voice control') + (on ? ' ✓' : '')); ov.classList.toggle('st', !!TABLE.open); if (b) { const h = b.offsetHeight + 'px'; if (ov.style.height !== h) ov.style.height = h; }
const m = $('#mHr'); if (m) { if (!m.firstElementChild || !m.dataset.h) { m.dataset.h = 1; m.innerHTML = IC; } m.classList.toggle('ac', !!cfg.on); m.setAttribute('aria-pressed', !!cfg.on); }
}
/* stol qayta chizilsa ham tugma har doim ishlaydi: bosish hujjat darajasida ushlanadi */
let hw = 0, ht = 0; document.addEventListener('pointerdown', e => { if (e.target.closest?.('#mHr')) { clearTimeout(ht); ht = setTimeout(() => { hw = Date.now(); yoriq(); }, 480); } }, true); for (const k of ['pointerup', 'pointercancel']) document.addEventListener(k, () => clearTimeout(ht), true);
document.addEventListener('click', e => { if (!e.target.closest?.('#mHr')) return; e.stopPropagation(); if (Date.now() - hw > 600) tg(); }, true);
setInterval(paint, 400); paint();
self.HRK = { aniq, bajar, yoriq, tg, paint, get on() { return !!cfg.on; }, get n() { return son; }, set sinov(f) { sinov = f; } };
})();
