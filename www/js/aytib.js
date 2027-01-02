/* 2.5: ovoz bilan hammasi: «Azizga yoz: kechqurun kelaman», «guruhga yoz…», «Sherali Joʻrayev qoʻshigʻini qoʻy», klaviatura oʻrniga istalgan maydonga aytib yozish.
   Xabar hech qachon oʻzi ketib qolmaydi: eshitilgani koʻrsatiladi, «ha» deyilsa (yoki bosilsa) yuboriladi */
(function () {
'use strict';
const $ = s => document.querySelector(s), S = STORE, N = NET, W5 = (...a) => a[{ uz: 0, ru: 1, en: 2, ko: 3, de: 4 }[S.set.lang] ?? 2] ?? a[2], nq = s => String(s).replace(/[ʻʼ‘’`´]/g, "'").replace(/\s+/g, ' ').trim(), low = s => nq(s).toLowerCase(), sim = VMIND.sim;
/* kichik lugʻatga qoʻshiladigan kalit soʻzlar: shular eshitilsa, gap toʻliq qayta oʻqiladi */
const TRIG = { uz: ['yoz', 'yozib yubor', 'deb yoz', 'xabar yoz', 'ayt', 'yubor', 'guruhga yoz', 'kanalga yoz', 'hammaga ayt', "qo'shiq qo'y", "qo'shig'ini qo'y", "qo'yib ber", "musiqa qo'y", 'radio'], ru: ['напиши', 'скажи', 'отправь', 'передай', 'напиши в группу', 'напиши всем', 'включи песню', 'поставь', 'включи музыку', 'включи', 'радио'], en: ['write', 'text', 'tell', 'send message', 'write to the group', 'play the song', 'play song', 'play music', 'radio'] };
const RX = { uz: /(^|\s)(yoz\w*|ayt\w*|yubor\w*|xabar|qo'y\w*|qo'shi[qg]\S*|musiqa\S*|radio\S*)(\s|$)/, ru: /(^|\s)(напиш\S*|скаж\S*|отправ\S*|переда\S*|включ\S*|постав\S*|песн\S*|музык\S*|радио)(\s|$)/, en: /(^|\s)(write|text|tell|send|message|play|song|music|radio)(\s|$)/ };

/* ================= 1. Gapni tahlil qilish ================= */
const HAMMA = /^(hamma|stol|stoldagilar|o'yinchilar|raqib|raqiblar|всем|всех|столу|игрокам|сопернику|everyone|everybody|all|the table|table|players|opponent)$/, SHU = /^(shu|bu|shu yer|bu yer|shun|bun|сюда|здесь|ему|ей|here|him|her|them|this chat)$/, GUR = /^(guruh|gruppa|gurux|guruhimiz|группу|в группу|группе|group|the group|my group)$/, KAN = /^(kanal|kanalim|канал|в канал|channel|the channel|my channel)$/;
const toz = s => s.replace(/^[\s,:;.\-–—«"]+|[\s,:;\-–—»"]+$/g, '');
function tahlil(x, l = S.set.lang) {
  const s = nq(x), q = s.toLowerCase(); let m;
  /* musiqa */
  const M = l === 'uz' ? [/^(?:menga |bizga |iltimos |endi )*(.*?)\s*(?:ning )?(?:qo'shi[gq]\S*|musiqa\S*|ashula\S*|kuy\S*|trek\S*)\s+(?:topib |eshittirib |)(?:qo'y\S*|eshittir\S*|ijro et\S*|chal\S*)(?:\s+ber\S*)?\.?$/, /^(?:menga |bizga )*(radio\b.*?|.*?\bradio(?:si)?)(?:ni|ga)?\s*(?:qo'y\S*|yoq\S*|och\S*)?(?:\s+ber\S*)?\.?$/, /^(.+?)ni\s+(?:topib )?(?:qo'yib ber\S*|eshittir\S*)\.?$/] : l === 'ru' ? [/^(?:пожалуйста |давай )?(?:включи|поставь|найди и включи|включите|запусти|сыграй)\s+(?:мне |нам )?(?:песню|песни|музыку|трек|композицию)\s*(.*)$/, /^(?:включи|поставь)\s+(радио.*)$/, /^(?:поставь)\s+(.+)$/] : [/^(?:please |can you )?play\s+(?:me |us )?(?:the |a |some )?(?:song|songs|music|track)\s*(?:by |called |from )?\s*(.*)$/, /^(?:play|turn on)\s+(.*radio.*)$/, /^(?:please )?play\s+(.+ by .+)$/];
  for (const r of M) if (m = r.exec(q)) { const t = toz(m[1] || '').replace(/(ning|ni)$/, l === 'uz' ? '' : '$1').replace(/^(biror|bitta|bir|yaxshi|какую-нибудь|any|some)\s*/, '').trim(); if (!/\b(ovoz|karta|sozlama)/.test(t)) return { k: 'mus', q: t }; }
  /* xabar: kimga + matn. Manzil bir necha soʻzdan iborat boʻlishi mumkin */
  const T = s.split(' '), L = T.map(w => w.toLowerCase().replace(/[.,:;!?]+$/, '')); if (l === 'uz') {
    const F = /^(yoz|yozgin|yozing|yozvor|yozib|ayt|aytgin|ayting|aytib|yubor|yuborgin|jo'nat)$/; let i = L.findIndex(w => F.test(w)); if (i < 0) { i = L.indexOf('xabar'); if (i < 0) return null; }
    const dat = w => /(ga|ka|qa)$/.test(w) && w.length > 3, kes = w => w.replace(/(ga|ka|qa)$/, ''); let a = -1; for (let j = 0; j < Math.min(L.length, 7); j++) if (dat(L[j]) && j !== i) { a = j; break; } if (a < 0) return null; const nm = [...L.slice(0, a).filter((w, j) => j !== i && !/^(xabar|sms|menga|iltimos|endi|telegram)$/.test(w)), kes(L[a])];
    let e = Math.max(a, i) + 1, tx; if (i > a + 1 && !/^(xabar|sms|shuni|buni)$/.test(L[a + 1]) ) { /* «Azizga kechqurun kelaman deb yoz» */ const d = L[i - 1] === 'deb' ? i - 1 : i; tx = T.slice(a + 1, d).join(' '); if (L.length > i + 2 && d === i) tx = T.slice(e).join(' '); } else { while (/^(xabar|sms|yubor|yoz|ber|qo'y|yozib|aytib|deb|shuni|buni|quyidagini)$/.test(L[e] || '')) e++; tx = T.slice(e).join(' '); }
    return { k: 'yoz', n: nm.join(' '), x: toz(tx) };
  }
  m = l === 'ru' ? /^(?:пожалуйста )?(?:напиши|скажи|отправь|передай|напишите)\s+(?:сообщение |смс )?(.+)$/.exec(q) : /^(?:please )?(?:write|text|tell|send|message)\s+(?:a )?(?:message )?(?:to )?(.+)$/.exec(q); if (!m) return null; const off = s.length - m[1].length, R = s.slice(off).split(' ');
  return { k: 'yoz', R, x: '' };
}

/* ================= 2. Kimga ekanini topish ================= */
let K = [], kt = 0; const odam = async () => { if (N.ok && Date.now() - kt > 45000) { kt = Date.now(); const [a, b] = await Promise.all([N.do('chats'), N.do('friends')]), m = new Map(); for (const c of a.list || []) m.set(c.id, { id: c.id, k: c.k, n: c.name, role: c.role }); const bor = new Set((a.list || []).filter(c => c.u).map(c => c.u.id)); for (const u of b.list || []) if (!bor.has(u.id)) m.set('u:' + u.id, { u: u.id, k: 'dm', n: u.nick }); K = [...m.values()]; } return K; };
/* nom oʻxshashligi: toʻliq nom va har bir soʻzi boʻyicha */
const KL = { а: 'a', б: 'b', в: 'v', г: 'g', д: 'd', е: 'e', ё: 'yo', ж: 'j', з: 'z', и: 'i', й: 'y', к: 'k', л: 'l', м: 'm', н: 'n', о: 'o', п: 'p', р: 'r', с: 's', т: 't', у: 'u', ф: 'f', х: 'x', ц: 's', ч: 'ch', ш: 'sh', щ: 'sh', ъ: '', ы: 'i', ь: '', э: 'e', ю: 'yu', я: 'ya', ў: "o'", қ: 'q', ғ: "g'", ҳ: 'h' }, lot = s => low(s).replace(/[а-яёўқғҳ]/g, c => KL[c] ?? c);
const oxsh = (a, b) => { const A = lot(a).replace(/[^\p{L}\p{N}' ]/gu, '').trim(), B = lot(b).replace(/[^\p{L}\p{N}' ]/gu, '').trim(); if (!A || !B) return 0; const P = A.split(' '), Q = B.split(' '); let s = sim(A.replace(/ /g, ''), B.replace(/ /g, '')); let n = 0; for (const p of P) n += Math.max(...Q.map(q => q.length > 2 || p.length < 3 ? sim(p, q) : 0)); return Math.max(s, n / P.length * (P.length >= Q.length ? 1 : .96)); };
const top1 = (n, L) => { const R = L.map(o => ({ o, s: oxsh(n, o.n) })).sort((a, b) => b.s - a.s); return R[0]?.s >= .74 ? { ...R[0], gap: R[0].s - (R[1]?.s || 0), b: R[1] } : null; };
const MAXS = n => { if (HAMMA.test(n)) return TABLE.open ? { k: 'stol', n: W5('Stoldagilar', 'Стол', 'The table', '테이블', 'Der Tisch') } : null; if (SHU.test(n)) return SOC.cur && APP.page.startsWith('chat-') ? { k: 'dm', id: SOC.cur.id, n: S.get('cn', '') } : null; const g = GUR.test(n) ? 'group' : KAN.test(n) ? 'channel' : ''; if (!g) return undefined; if (SOC.cur?.k === g && APP.page.startsWith('chat-')) return { k: g, id: SOC.cur.id, n: SOC.cur.name }; const L = K.filter(c => c.k === g && (g === 'group' || c.role > 0)); return L[0] ? { ...L[0] } : null; };
async function kimga(p) {
  await odam(); if (p.R) { let b = null; for (let i = Math.min(4, p.R.length); i >= 1; i--) { const n = low(p.R.slice(0, i).join(' ')).replace(/[.,:;]+$/, ''), sp = MAXS(n); if (sp !== undefined) return sp && { o: sp, x: toz(p.R.slice(i).join(' ').replace(/^(что|that|,)\s*/i, '')) }; const z = top1(n.replace(/^в (группу|канал) /, ''), K); if (z && (!b || z.s > b.s + .03)) b = { ...z, i }; } return b && { o: b.o, s: b.s, gap: b.gap, b: b.b, x: toz(p.R.slice(b.i).join(' ').replace(/^(что|that|,)\s*/i, '')) }; }
  const sp = MAXS(p.n); if (sp !== undefined) return sp && { o: sp, x: p.x }; const z = top1(p.n.replace(/\s*(guruhi|kanali|guruh|kanal)$/, ''), K); return z && { ...z, x: p.x };
}
const katta = x => x ? x[0].toUpperCase() + x.slice(1) : x, belgi = o => ({ group: '👥 ', channel: '📢 ', stol: '🃏 ' }[o.k] || '');
async function yubor(o, x) {
  if (o.k === 'stol') { if (!TABLE.open || !TABLE.D) return false; TABLE.D.send({ a: 'chat', x }); return true; } let id = o.id; if (!id) { const r = await N.run('dm', { id: o.u }); if (!r) return false; id = r.id; kt = 0; }
  const r = await N.run('say', { id, x }); if (!r) return false; if (SOC.cur?.id === id && APP.page === 'chat-' + id) { SOC.cur.list.push(r.msg); SOC.redrawM(); } return true;
}

/* xato eshitilgan soʻzni yuborishdan oldin qoʻlda tuzatish */
const tahrir = (o, tx) => APP.dlg(`<h2>✏️ ${belgi(o)}${o.n.replace(/[<&"]/g, '')}</h2><textarea class="in dk0" id="atx" rows="4" maxlength="2000"></textarea><button class="btn go" data-y>${W5('Yuborish', 'Отправить', 'Send', '보내기', 'Senden')}</button><button class="btn gh" data-x>${t('cancel')}</button>`, async e => { const b = e.target.closest('button'); if (!b) return; if ('x' in b.dataset) return APP.dlg(); const x = $('#atx').value.trim(); if (!x) return; b.disabled = true; if (await yubor(o, x)) { APP.dlg(); APP.toast('✓'); } else b.disabled = false; }) || ($('#atx').value = tx);

/* ================= 3. Buyruqni bajarish ================= */
async function bajar(x, l, jim) {
  const p = tahlil(x, l); if (!p) return false; if (p.k === 'mus') { MUSIC.top(p.q); return true; } if (!N.ok) { VOICE.ayt(t('offl')); return true; } const z = await kimga(p); if (!z) { if (!p.n && !p.R) return false; const n = p.n || p.R[0]; if (!x || String(n).length < 3 || jim || /^(men|sen|un|biz|siz|ular|kim|nim|hech kim|ота|ona|unga|мне|нам|ему|ей|им|что|me|us|him|her|them|you)$/.test(n)) return false; VOICE.ayt(W5(`«${n}» roʻyxatingizda topilmadi`, `«${n}» не найден в списке`, `“${n}” is not in your list`, `“${n}”을(를) 찾을 수 없어요`, `„${n}“ nicht gefunden`)); return true; }
  const o = z.o, tx = katta(tinish(z.x, l)); if (!tx) { if (o.k === 'stol') return false; const id = o.id || (await N.run('dm', { id: o.u }))?.id; if (id) { if (TABLE.open) { VOICE.ayt(W5('Xabar matnini ham ayting', 'Скажите и текст', 'Say the text too', '내용도 말해 주세요', 'Sag auch den Text')); return true; } SOC.openChat(id, o.n); setTimeout(() => $('#cx') && yozish($('#cx')), 900); } return true; }
  const yana = z.gap < .06 && z.b?.s > .74 ? z.b.o : null, mk = q => ({ txt: `${belgi(q)}${q.n}`, f: async () => await yubor(q, tx) ? W5('Yuborildi', 'Отправлено', 'Sent', '보냈어요', 'Gesendet') + ' ✓' : false }); self.UZAI?.ozi?.(l); VOICE.sora(`${belgi(o)}${o.n}: «${tx}»`, mk(o), yana ? mk(yana) : null, { y: yana ? '' : W5('Yuborish', 'Отправить', 'Send', '보내기', 'Senden'), ms: 15000, ed: () => tahrir(o, tx) }); return true;
}
/* voice.js chaqiradi: kalit soʻz eshitilgan boʻlsa, gap ochiq lugʻat bilan qayta oʻqiladi */
async function eshit(pcm, r, y, E, c) {
  const l = E.l, h = low([r?.text, y].filter(Boolean).join(' ')), aniq = RX[l]?.test(h) || c?.a === 'to' && c.k === 'w', uzun = pcm.length > 16000 * 1.7 && /\[unk\]/.test(r?.text || '') && ['draw', 'pass', 'low', undefined].includes(c?.a);
  if (!aniq && !uzun) return false; const x = y && RX[l].test(low(y)) ? y : await VOICE.free(pcm, E); if (x && await bajar(x, l, !aniq)) return true;
  /* uzun gap ichidan tasodifan «olaman» eshitilsa, karta olinmaydi: toʻliq oʻqilganda ham shu soʻz boʻlishi kerak */
  return uzun && ['draw', 'pass'].includes(c?.a) && !!x && x.split(' ').length > 3 && !/(^|\s)(ol\w*|o'tkaz\w*|pas|бер\S*|взя\S*|пас|пропус\S*|draw|take|pass)(\s|$)/.test(low(x));
}

/* ================= 4. Aytib yozish: klaviatura oʻrniga ================= */
const BEL = { uz: [[/\s*\b(nuqtali vergul)\b/gi, ';'], [/\s*\b(ikki nuqta)\b/gi, ':'], [/\s*\b(uch nuqta|ko'p nuqta)\b/gi, '…'], [/\s*\b(so'roq belgisi)\b/gi, '?'], [/\s*\b(undov belgisi)\b/gi, '!'], [/\s*\b(vergul)\b/gi, ','], [/\s*\b(nuqta)\b/gi, '.'], [/\s*\b(yangi qator)\b\s*/gi, '\n']], ru: [[/\s*точка с запятой/gi, ';'], [/\s*двоеточие/gi, ':'], [/\s*многоточие/gi, '…'], [/\s*вопросительный знак/gi, '?'], [/\s*восклицательный знак/gi, '!'], [/\s*запятая/gi, ','], [/\s*точка/gi, '.'], [/\s*(новая строка|с новой строки)\s*/gi, '\n']], en: [[/\s*\bsemicolon\b/gi, ';'], [/\s*\bcolon\b/gi, ':'], [/\s*\bquestion mark\b/gi, '?'], [/\s*\bexclamation (mark|point)\b/gi, '!'], [/\s*\bcomma\b/gi, ','], [/\s*\b(full stop|period)\b/gi, '.'], [/\s*\bnew line\b\s*/gi, '\n']] };
/* «vergul», «nuqta», «soʻroq belgisi», «yangi qator» → belgining oʻzi; keyingi soʻz bosh harf bilan */
function tinish(x, l = S.set.lang) { let s = nq(x); for (const [r, v] of BEL[l] || []) s = s.replace(r, v); s = s.replace(/([.!?…]\s+|\n)(\p{Ll})/gu, (_, a, b) => a + b.toUpperCase()).replace(/ +([,.;:!?])/g, '$1').trim(); return l === 'uz' ? s.replace(/([oOgG])'/g, '$1ʻ').replace(/'/g, 'ʼ') : s; }
const mos = e => e?.matches?.('input:not([type]),input[type=text],input[type=search],textarea') && !e.readOnly && !e.disabled && !e.matches('[data-nodik],[autocomplete=username],[inputmode=numeric],#cd') && e.maxLength !== 1 && !(e.maxLength > 0 && e.maxLength < 9);
let tug = null, F = null; const qoy = () => { if (!tug || !F || !document.contains(F)) return yash(); const r = F.getBoundingClientRect(), a = $('#app').getBoundingClientRect(); tug.style.left = Math.min(a.width - 46, Math.max(4, r.right - a.left - 44)) + 'px'; tug.style.top = Math.max(4, r.top - a.top - 48) + 'px'; tug.classList.toggle('on', VOICE.DC === F); }, yash = () => { tug?.remove(); tug = null; };
function chiq(e) { F = e; if (!tug) { tug = document.createElement('button'); tug.id = 'dkm'; tug.type = 'button'; tug.dataset.novoice = ''; tug.setAttribute('aria-label', W5('Aytib yozish', 'Диктовать', 'Dictate', '받아쓰기', 'Diktieren')); tug.innerHTML = '🎙'; tug.onpointerdown = z => { z.preventDefault(); z.stopPropagation(); }; tug.onclick = z => { z.stopPropagation(); if (VOICE.DC === F) VOICE.dict(null); else yozish(F); setTimeout(qoy, 60); }; $('#app').append(tug); clearInterval(chiq.t); chiq.t = setInterval(() => { if (!tug) return clearInterval(chiq.t); qoy(); }, 400); } qoy(); }
/* ovozli boshqaruv oʻchiq boʻlsa, oʻzi yoqiladi va yozib boʻlgach yana oʻchadi */
async function yozish(e) { if (!VOICE.LNG.includes(S.set.lang)) return APP.toast(W5('', '', 'Dictation works in Uzbek, Russian and English', '받아쓰기는 우즈베크어, 러시아어, 영어만 됩니다', 'Diktat nur auf Usbekisch, Russisch, Englisch')); const o = VOICE.on; if (!o) { await VOICE.start(); for (let i = 0; i < 150 && VOICE.st === 'load'; i++) await new Promise(r => setTimeout(r, 100)); if (VOICE.st !== 'on') return; } VOICE.dict(e, () => { if (!o) VOICE.stop(false); qoy(); }); qoy(); self.UZAI?.ozi?.(S.set.lang); }
document.addEventListener('focusin', e => { if (mos(e.target) && VOICE.LNG.includes(S.set.lang)) chiq(e.target); }); document.addEventListener('focusout', () => setTimeout(() => { if (!mos(document.activeElement) && VOICE.DC !== F) yash(); }, 180)); addEventListener('resize', () => setTimeout(qoy, 250)); $('#view')?.addEventListener('scroll', qoy, { passive: true });
self.AYTIB = { tahlil, kimga, bajar, eshit, tinish, yozish, yubor, TRIG, RX, oxsh, yangila: qoy, set odamlar(x) { K = x; kt = Date.now(); } };
})();
