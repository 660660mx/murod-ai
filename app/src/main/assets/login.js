// Murod AI — Energo ID sahifasida akkauntning login va parolini kiritib "Kirish" ni bosadi.
// Faqat ilova ichida, faqat Energo ID / ElektroLearn kirish sahifalarida ishga tushiriladi.
(function () {
'use strict';
if (window.__murodLogin) return; window.__murodLogin = true;
const NB = window.MurodNative || null;
const MU = window.__murod || {};
const ACC = MU.acc || 0;

const low = s => String(s || '').toLowerCase().replace(/[ʻʼ’‘`´']/g, '').replace(/\s+/g, ' ').trim();
const sleep = ms => new Promise(r => setTimeout(r, ms));
function visible(el) {
  if (!el || !el.getBoundingClientRect) return false;
  const r = el.getBoundingClientRect(); if (r.width < 2 || r.height < 2) return false;
  const s = getComputedStyle(el); return s.visibility !== 'hidden' && s.display !== 'none' && s.opacity !== '0';
}
const txt = el => low(el.innerText || el.value || (el.getAttribute && el.getAttribute('aria-label')) || '');
function getCred() { try { const s = NB && NB.getCred ? NB.getCred() : ''; return s ? JSON.parse(s) : null; } catch (e) { return null; } }
function rep(kind, key, obj) { try { if (NB && NB.rep) NB.rep(kind, key, JSON.stringify(obj)); } catch (e) {} }

// React/Vue maydonlari ham qiymatni qabul qilishi uchun "native" setter + input/change hodisalari
function setVal(el, v) {
  try { el.focus(); } catch (e) {}
  try { Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(el, v); } catch (e) { el.value = v; }
  el.dispatchEvent(new Event('input', { bubbles: true }));
  el.dispatchEvent(new Event('change', { bubbles: true }));
  try { el.blur(); } catch (e) {}
}
function press(el) {
  try { el.scrollIntoView({ block: 'center' }); } catch (e) {}
  const r = el.getBoundingClientRect(), x = r.left + r.width / 2, y = r.top + r.height / 2;
  const o = { bubbles: true, cancelable: true, composed: true, clientX: x, clientY: y, view: window, button: 0, isPrimary: true, pointerId: 1 };
  const f = (C, t, ex) => { try { el.dispatchEvent(new (window[C] || MouseEvent)(t, Object.assign({}, o, ex || {}))); } catch (e) {} };
  f('PointerEvent', 'pointerdown', { buttons: 1 }); f('MouseEvent', 'mousedown', { buttons: 1 });
  f('PointerEvent', 'pointerup'); f('MouseEvent', 'mouseup'); f('MouseEvent', 'click');
}

function findForm() {
  const pw = Array.from(document.querySelectorAll('input[type=password]')).find(visible); if (!pw) return null;
  const inputs = Array.from(document.querySelectorAll('input')).filter(i => visible(i) && !['password', 'checkbox', 'radio', 'hidden', 'submit', 'button', 'file', 'image'].includes((i.type || 'text').toLowerCase()));
  let user = null; for (const i of inputs) { if (pw.compareDocumentPosition(i) & Node.DOCUMENT_POSITION_PRECEDING) user = i; }
  return { user: user || inputs[0] || null, pw };
}
const LOGIN_W = ['kirish', 'tizimga kirish', 'кириш', 'войти', 'вход', 'login', 'log in', 'sign in'];
function findSubmit(form) {
  const cands = Array.from(document.querySelectorAll('button,[role=button],input[type=submit],input[type=button]')).filter(visible);
  for (const w of LOGIN_W) {
    const b = cands.find(c => { const t = txt(c); return t === w || t.startsWith(w + ' ') || t.startsWith(w + '→') || t.startsWith(w + ' →'); });
    if (b) return b;
  }
  const f = form.pw.form;
  if (f) { const b = Array.from(f.querySelectorAll('button[type=submit],input[type=submit],button:not([type])')).find(visible); if (b) return b; }
  return null;
}
// "Parolni yangilang" sahifasi: bir nechta parol maydoni, login maydoni yo'q
function findPwChange() {
  const pws = Array.from(document.querySelectorAll('input[type=password]')).filter(visible);
  if (pws.length < 2) return null;
  const body = low(document.body.innerText).slice(0, 4000);
  const looksPw = /parolni yangilang|yangi parol|parolni uzgartir|parolni o.zgartir|новый пароль|измените пароль|change password/i.test(body);
  if (!looksPw && pws.length < 3) return null;   // 2 ta parol + matn yo'q bo'lsa, ehtiyot uchun o'tkazib yuboramiz
  return pws;
}
const PWSAVE_W = ['saqlash va kirish', 'saqlash', 'yangilash', 'tasdiqlash', 'davom etish', 'kirish', 'сохранить', 'сохранить и войти', 'обновить', 'save'];
function findPwSaveBtn() {
  const cands = Array.from(document.querySelectorAll('button,[role=button],input[type=submit],input[type=button]')).filter(visible);
  for (const w of PWSAVE_W) { const b = cands.find(c => { const t = txt(c); return t === w || t.startsWith(w + ' ') || t.startsWith(w + '→') || t.includes(w); }); if (b) return b; }
  return cands.length ? cands[cands.length - 1] : null;
}

const CONSENT_W = ['ruxsat berish', 'ruxsat etish', 'tasdiqlash', 'davom etish', 'разрешить', 'продолжить', 'allow', 'authorize', 'continue'];
function findConsent() {
  const cands = Array.from(document.querySelectorAll('button,[role=button],input[type=submit],a')).filter(visible);
  for (const w of CONSENT_W) { const b = cands.find(c => { const t = txt(c); return t === w || t.startsWith(w + ' '); }); if (b) return b; }
  return null;
}

// kichik belgi: qaysi akkaunt kiritilayotganini ko'rsatadi
let chip = null;
function show(msg, bad) {
  try {
    if (!chip) { chip = document.createElement('div'); chip.style.cssText = 'position:fixed;z-index:2147483647;left:4px;top:4px;padding:3px 9px;border-radius:8px;color:#fff;font:700 13px system-ui,sans-serif;pointer-events:none;max-width:96vw;white-space:nowrap;overflow:hidden'; document.documentElement.appendChild(chip); }
    chip.style.background = bad ? '#b3261e' : '#16476E';
    chip.textContent = (ACC ? '#' + ACC + ' ' : '') + msg;
  } catch (e) {}
}

let tries = 0, pwTries = 0, consents = 0, lastAt = 0, busy = false, failed = false;
const t0 = Date.now();
async function step() {
  if (busy || failed) return; busy = true;
  try {
    const cred = getCred();
    if (!cred || !cred.u) return;                 // bu oynaga akkaunt kiritilmagan
    const now = Date.now();
    // 0) "Parolni yangilang" sahifasi: uch maydonga ham shu akkaunt parolini yozib saqlaymiz
    const pwc = findPwChange();
    if (pwc && pwc.length && cred.p) {
      if (now - lastAt < 6000) return;
      if (pwTries >= 5) { if (pwTries === 5) { pwTries++; show('⚠ parol yangilanmadi: ' + cred.u, true); rep('loginfail', 'pw' + (ACC || cred.u), { acc: ACC, login: cred.u, note: 'parol yangilash' }); } return; }
      pwTries++; lastAt = now;
      show('🔑 parol yangilanmoqda: ' + cred.u);
      for (const el of pwc) { setVal(el, cred.p); await sleep(120); }
      await sleep(250);
      const b = findPwSaveBtn();
      if (b) press(b);
      else { try { const fm = pwc[0].form; if (fm && fm.requestSubmit) fm.requestSubmit(); } catch (e) {} }
      return;
    }
    const f = findForm();
    if (f && f.user) {
      if (now - lastAt < 6000) return;
      if (tries >= 5) {
        failed = true; show('⚠ login o\'tmadi: ' + cred.u, true);
        rep('loginfail', 'acc' + (ACC || cred.u), { acc: ACC, login: cred.u });
        return;
      }
      tries++; lastAt = now;
      show('🔑 login kiritilmoqda: ' + cred.u);
      setVal(f.user, cred.u); await sleep(150);
      setVal(f.pw, cred.p || ''); await sleep(350);
      const b = findSubmit(f);
      if (b) press(b);
      else { try { if (f.pw.form && f.pw.form.requestSubmit) f.pw.form.requestSubmit(); else f.pw.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true })); } catch (e) {} }
      return;
    }
    // login sahifasidan keyin "Ruxsat berish" kabi tasdiq oynasi chiqsa
    const c = findConsent();
    if (c && consents < 5 && now - lastAt > 3000) { consents++; lastAt = now; show('✔ tasdiqlanmoqda'); press(c); }
  } catch (e) {} finally { busy = false; }
}
const timer = setInterval(() => { if (Date.now() - t0 > 180000) { clearInterval(timer); return; } step(); }, 1000);
step();
})();
