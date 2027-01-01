/* Bot /start: qisqa video, «Oʻynash» tugmasi va Android ilova (APK).
   Fayllar server bilan birga turadi (fayl/). Birinchi odamga yuborilganda Telegramga bir marta yuklanadi, keyin file_id bilan darrov ketadi.
   Admin botga oʻzi yangi APK yuborsa, keyingi server yangilanishigacha oʻshani tarqatadi. */
import { sha, str, code, enc, rid } from './util.js';
import { ub64 } from './ota.js';
const MIN = 6e4, E = e => { throw { err: e }; }, LN = ['uz', 'ru', 'en', 'en', 'en'];
export const FX = {
  start: ['Assalomu alaykum, {n}!\n\n108 (101) Card club – onlayn karta oʻyini. Videoda hammasi qisqacha koʻrsatilgan.\n\n🃏 Shu yerda oʻynash: pastdagi «Oʻynash» tugmasi. Hech narsa oʻrnatilmaydi, roʻyxatdan oʻtilmaydi.\n📲 Ilova qilib oʻrnatish: keyingi xabardagi fayl (Android).\nIkkalasi ham bepul, istaganingizni tanlang.\n\n👥 Doʻstlar bilan yoki kompyuterga qarshi\n📹 Oʻyin ichida ovozli va video qoʻngʻiroq\n💬 Chat, stiker va sovgʻalar\n🎙 Ovoz bilan boshqarish: «yetti chir» desangiz, karta oʻzi tushadi\n🏆 Turnir, chempionat va missiyalar\n\n18+. Oʻyindagi soʻm(bit) va yulduz pulga almashtirilmaydi.',
    'Здравствуйте, {n}!\n\n108 (101) Card club – карточная игра онлайн. В видео коротко показано всё главное.\n\n🃏 Играть прямо здесь: кнопка «Играть» ниже. Без установки и регистрации.\n📲 Установить приложение: файл в следующем сообщении (Android).\nИ то и другое бесплатно, выбирайте сами.\n\n👥 С друзьями или против компьютера\n📹 Голосовые и видеозвонки во время игры\n💬 Чат, стикеры и подарки\n🎙 Управление голосом: скажите «семь крести», и карта ляжет сама\n🏆 Турниры, чемпионаты и миссии\n\n18+. Игровые сум(bit) и звёзды не обмениваются на деньги.',
    'Hello, {n}!\n\n108 (101) Card club is an online card game. The video shows the basics.\n\n🃏 Play right here: the “Play” button below. Nothing to install, no sign-up.\n📲 Install the app: the file in the next message (Android).\nBoth are free, choose whichever you like.\n\n👥 With friends or against the computer\n📹 Voice and video calls during the game\n💬 Chat, stickers and gifts\n🎙 Voice control: say “seven clubs” and the card is played\n🏆 Tournaments, championships and missions\n\n18+. In-game soʻm(bit) and stars cannot be exchanged for money.'],
  apk: ['📲 Android ilova {v} · {s} MB\n\n1. Faylni yuklab oling va ustiga bosing.\n2. Telefon soʻrasa, Telegramga ilova oʻrnatishga ruxsat bering.\n3. «Oʻrnatish» ni bosing, keyin ilovani oching.\n\nTelegramdagi hisobingiz bilan kirmoqchi boʻlsangiz, ilovada «Telegram bilan kirish» ni tanlang. Bu shart emas.\n\niPhone, iPad, Windows yoki Mac uchun pastdagi tugmani bosing.',
    '📲 Приложение для Android {v} · {s} МБ\n\n1. Скачайте файл и нажмите на него.\n2. Если телефон спросит, разрешите Telegram устанавливать приложения.\n3. Нажмите «Установить», затем откройте приложение.\n\nЧтобы войти со своим аккаунтом из Telegram, выберите в приложении «Войти через Telegram». Это не обязательно.\n\nДля iPhone, iPad, Windows или Mac нажмите кнопку ниже.',
    '📲 Android app {v} · {s} MB\n\n1. Download the file and tap it.\n2. If the phone asks, allow Telegram to install apps.\n3. Tap “Install”, then open the app.\n\nTo use your Telegram account in the app, choose “Sign in with Telegram” there. This is optional.\n\nFor iPhone, iPad, Windows or Mac, tap the button below.'],
  gcap: ['🎬 Toʻliq qoʻllanma: 0 dan boshlab hammasi. Savol qolsa, «Adminga yozish» ni bosing.', '🎬 Полная инструкция: всё с нуля. Остались вопросы, нажмите «Написать админу».', '🎬 Full guide: everything from zero. Questions? Tap “Write to admin”.', '🎬 전체 안내: 처음부터 모두. 질문은 “관리자에게 쓰기”.', '🎬 Anleitung: alles von Anfang an. Fragen? „Admin schreiben“.'],
  link: ['📲 Android ilovani shu yerdan yuklab oling:', '📲 Скачайте приложение для Android здесь:', '📲 Download the Android app here:'], dl: ['Yuklab olish', 'Скачать', 'Download'],
  noapk: ['Ilova fayli hozircha yopiq. Oʻyinni pastdagi tugma bilan oching.', 'Файл приложения пока недоступен. Откройте игру кнопкой ниже.', 'The app file is unavailable for now. Open the game with the button below.']
};
const own = { ask: 'Endi yangi APK faylni shu yerga yuboring (Fayl qilib, 15 daqiqa ichida).\n\nFayl nomida versiyasi boʻlsin, masalan 108-Card-club-1.4.113.apk', ok: '✅ Qabul qilindi: {v}, {s} MB. Endi oʻyinchilarga shu fayl boradi.\n\nTekshirish uchun /ilova deb yozing.', bad: 'Bu APK fayl emas. Nomi .apk bilan tugaydigan faylni «Fayl» qilib yuboring.', old: 'Bu havolaning vaqti oʻtgan. Admin paneldan qaytadan bosing.' };
const mb = n => (n / 1048576).toFixed(1).replace('.', ','), fill = (s, o) => s.replace(/\{(\w)\}/g, (_, a) => o[a] ?? '');

export function tgFiles(Hub, ADM, { li, appB, say, T }) {
  const P = Hub.prototype, F = (k, l, o = {}) => fill(FX[k][li(l)] ?? FX[k][2], o);
  P.tgMan = async function () { if (!this.man) { try { const r = await this.env.ASSETS.fetch('http://x/fayl/m.json'); if (r.ok) this.man = await r.json(); } catch { } } const a = this.kv('apkdb', null); if (a) return { ...(this.man || {}), apk: { n: a.n, v: a.v, s: a.s, h: a.h, ct: a.ct, db: a.id, own: 1 } }; return this.man || null; };

  /* faylni boʻlaklab, xotiraga yigʻmasdan Telegramga yuklash */
  P.tgSendUp = async function (m, field, f, body) {
    const B = 'x' + rid(18), kv = Object.entries(body).map(([k, v]) => `--${B}\r\ncontent-disposition: form-data; name="${k}"\r\n\r\n${typeof v === 'object' ? JSON.stringify(v) : v}\r\n`).join('');
    const fileParts = f.db ? this.q('SELECT part, LENGTH(d) n FROM stp WHERE id=? ORDER BY part', f.db).map(x => ({ db: f.db, part: x.part, n: x.n })) : f.p.map(p => ({ url: p[0], n: p[1] }));
    const parts = [enc.encode(`${kv}--${B}\r\ncontent-disposition: form-data; name="${field}"; filename="${f.n}"\r\ncontent-type: ${f.ct}\r\n\r\n`), ...fileParts];
    if (f.th) parts.push(enc.encode(`\r\n--${B}\r\ncontent-disposition: form-data; name="thumbnail"; filename="t.jpg"\r\ncontent-type: image/jpeg\r\n\r\n`), { url: f.th[0], n: f.th[1] }); parts.push(enc.encode(`\r\n--${B}--\r\n`));
    const { readable, writable } = new FixedLengthStream(parts.reduce((s, p) => s + (p.url || p.db ? p.n : p.length), 0));
    const pump = (async () => { for (const p of parts) { if (p.url) { const r = await this.env.ASSETS.fetch('http://x/fayl/' + p.url); if (!r.ok) throw Error('fayl yoʻq: ' + p.url); await r.body.pipeTo(writable, { preventClose: true }); } else if (p.db) { const d = this.one('SELECT d FROM stp WHERE id=? AND part=?', p.db, p.part).d; const w = writable.getWriter(); await w.write(new Uint8Array(d)); w.releaseLock(); } else { const w = writable.getWriter(); await w.write(p); w.releaseLock(); } } await writable.close(); })().catch(e => { console.error('tg fayl', String(e?.message || e).slice(0, 200)); writable.abort(e).catch(() => { }); });
    try { const r = await fetch(`${this.env.TG_API || 'https://api.telegram.org'}/bot${this.tok}/${m}`, { method: 'POST', headers: { 'content-type': 'multipart/form-data; boundary=' + B }, body: readable }), j = await r.json(); if (!j.ok) console.error('telegram', m, j.error_code, str(j.description, 120)); await pump; return j; } catch { return { ok: false, error_code: 0 }; }
  };
  /* k: 'apk' | 'uz' | 'ru' | 'en' */
  P.tgFile = async function (k, tid, caption, btn) {
    const M = await this.tgMan(), apk = k === 'apk' || k === 'exe', src = apk ? M?.[k] : k[0] === '+' ? M?.gid?.[k.slice(1)] : M?.vid?.[k], m = apk ? 'sendDocument' : 'sendVideo', field = apk ? 'document' : 'video';
    const base = c => ({ chat_id: +tid, caption: typeof caption === 'function' ? caption(c) : caption, ...(btn ? { reply_markup: { inline_keyboard: Array.isArray(btn) ? btn : [[btn]] } } : {}), ...(apk ? {} : { supports_streaming: true, ...(src ? { width: src.w, height: src.t, duration: src.d } : {}) }) }), cur = () => { const c = this.kv('tgf' + this.bid, {})[k]; return c && (!src || c.h === src.h) ? c : null; };
    for (let i = 0; i < 2; i++) {
      const c = cur(); if (c) { const r = await this.tgApi(m, { ...base(c), [field]: c.id }); if (r.ok || r.error_code !== 400) return r; const K = this.kv('tgf' + this.bid, {}); if (K[k]?.id === c.id) { delete K[k]; this.setkv('tgf' + this.bid, K); } }
      this.tgUl ||= new Map(); const w = this.tgUl.get(k); if (w) { await w; if (cur()) continue; return { ok: false }; } if (!src) return { ok: false };
      const go = this.tgSendUp(m, field, src, base(src)); this.tgUl.set(k, go.catch(() => { })); let r; try { r = await go; const id = r.ok && (r.result.document || r.result.video || r.result.animation)?.file_id; if (id) { const K = this.kv('tgf' + this.bid, {}); K[k] = { id, h: src.h, v: src.v || '', s: src.s }; this.setkv('tgf' + this.bid, K); } } finally { this.tgUl.delete(k); } return r;
    } return { ok: false };
  };
  P.tgApk = async function (tid, l) {
    if (this.conf().tgaoff) return say(this, tid, F('noapk', l), appB(this, l)); const r = await this.tgFile('apk', tid, c => F('apk', l, { v: c.v, s: mb(c.s) }), { text: T('k_dev', l), callback_data: 'o:x' });
    if (r.ok) this.q('UPDATE tg SET apk=apk+1 WHERE tid=?', tid); else if (r.error_code !== 403) await say(this, tid, F('link', l), { text: F('dl', l), url: (this.env.PUBLIC_URL || '').replace(/\/$/, '') + '/ilova.apk' }); return r;
  };
  /* birinchi xabar: tanlangan tildagi toʻliq qoʻllanma; u ketmasa, qisqa video */
  /* «Ilovalar» boʻlimi: har bir qurilma uchun alohida */
  P.tgDev = function (tid, l) { return this.tgApi('sendMessage', { chat_id: +tid, text: T('dev', l), reply_markup: { inline_keyboard: [[{ text: '🤖 Android', callback_data: 'o:a' }, { text: '🪟 Windows', callback_data: 'o:w' }], [{ text: '🍏 iPhone, iPad', callback_data: 'o:i' }, { text: '💻 Mac', callback_data: 'o:m' }]] } }); };
  P.tgDevK = async function (tid, l, k) {
    this.tgHs ||= new Map(); const h = tid + 'o' + k, n = Date.now(); if (n - (this.tgHs.get(h) || 0) < 8e3) return; this.tgHs.set(h, n); if (k === 'x') return this.tgDev(tid, l); if (k === 'a') return this.tgApk(tid, l);
    const site = (this.env.PUBLIC_URL || '').replace(/\/$/, '') + '/?go=inst&d=' + k, open = { text: T('devw', l), url: site }; if (k === 'i') return say(this, tid, T('devi', l), { text: T('devo', l), web_app: { url: this.tgUrl('inst', l) } }); if (k === 'm') return say(this, tid, T('devm', l), open);
    if (k === 'w') { const r = await this.tgFile('exe', tid, T('devx', l), open); if (!r.ok && r.error_code !== 403) return say(this, tid, T('devx', l), { text: T('devw', l), url: site }); return r; }
  };
  P.tgVideo = async function (tid, l, n, b = appB(this, l)) { const r = await this.tgFile('+' + LN[li(l)], tid, F('start', l, { n }), b); return r.ok || r.error_code === 403 ? r : this.tgShort(tid, l, n, b); };
  P.tgShort = async function (tid, l, n, b = appB(this, l)) { const x = F('start', l, { n }), r = await this.tgFile(LN[li(l)], tid, x, [[b], [{ text: T('k_vid', l), callback_data: 'v:1' }]]); if (!r.ok && r.error_code !== 403) await say(this, tid, x, b); return r; };
  /* toʻliq qoʻllanma; hali yuklanmagan boʻlsa qisqa video */
  P.tgGuide = async function (tid, l) { const r = await this.tgFile('+' + LN[li(l)], tid, F('gcap', l), appB(this, l)); if (r.ok || r.error_code === 403) return r; return this.tgShort(tid, l, this.one('SELECT name FROM tg WHERE tid=?', tid)?.name || ''); };
  /* til keyin almashtirilsa ham oʻsha tildagi qoʻllanma keladi; bir tugma ketma-ket bosilsa, bir marta */
  P.tgGuideL = async function (tid, l) { this.tgHs ||= new Map(); const k = tid + l, t = Date.now(); if (t - (this.tgHs.get(k) || 0) < 15e3) return; this.tgHs.set(k, t); return this.tgGuide(tid, l); };
  /* birinchi xabar: video + «Oʻynash», keyin APK. Tugma ketma-ket bosilsa, fayllar qayta-qayta ketmaydi */
  P.tgHello = async function (tid, l, n, b) {
    this.tgHs ||= new Map(); if (this.tgHs.size > 5000) this.tgHs.clear(); const t = Date.now(); if (t - (this.tgHs.get(tid) || 0) < 15e3) return; this.tgHs.set(tid, t);
    await this.tgVideo(tid, l, n, b); if (!this.conf().tgaoff) await this.tgApk(tid, l);
  };

  /* ---- admin yangi APK qoʻyadi ---- */
  P.tgOwnAsk = async function (tid, c) { const r = this.one("SELECT * FROM tgc WHERE code=? AND k='fayl' AND t>?", str(c, 20), Date.now() - 5 * MIN); if (!r) return say(this, tid, own.old); this.q('DELETE FROM tgc WHERE code=?', r.code); this.setkv('tgfw', { tid, t: Date.now(), who: r.key }); return say(this, tid, own.ask); };
  P.tgOwnDoc = async function (tid, d) {
    const w = this.kv('tgfw', null); if (this.bid || !w || w.tid !== tid || Date.now() - w.t > 15 * MIN) return false; if (!d?.file_id || !/\.apk$/i.test(d.file_name || '')) { await say(this, tid, own.bad); return true; }
    const M = await this.tgMan(), K = this.kv('tgf' + this.bid, {}), v = (/(\d+\.\d+(?:\.\d+)?)/.exec(d.file_name) || [])[1] || ''; K.apk = { id: d.file_id, h: M?.apk?.h || '', v, s: d.file_size || 0, own: 1 }; this.setkv('tgf' + this.bid, K); this.setkv('tgfw', null); this.log(w.who || 'admin', 'botga yangi APK', { v, s: d.file_size }); await say(this, tid, fill(own.ok, { v: v || 'versiyasi nomida yoʻq', s: mb(d.file_size || 0) })); return true;
  };
  ADM.tgfile = { p: 'own', f(d, s) { const b = this.kv('tgbot', null); if (!this.tok || !b) E('yoʻq'); this.q("DELETE FROM tgc WHERE k='fayl' OR t<?", Date.now() - 6 * MIN); const c = code(16); this.q("INSERT INTO tgc(code,k,key,uid,n,t) VALUES(?,'fayl',?,'',0,?)", c, s.login, Date.now()); return { u: `https://t.me/${b.u}?start=f_${c}` }; } };
  /* paneldan toʻgʻridan-toʻgʻri APK yuklash: boʻlaklab DB ga saqlanadi (apkput), soʻng apkdone bilan botga ulanadi. apkdb boʻlmasa hamma narsa avvalgidek */
  ADM.apkput = { p: 'own', f(d, s) { const b = ub64(String(d.b || '')); if (!b.length || b.length > 2e6) E('big'); let id = d.id ? String(d.id) : ''; if (id) { const r = this.one('SELECT id,n FROM st WHERE id=? AND by=? AND kind=?', id, s.login, 'apktmp'); if (!r) E('yoʻq'); if (r.n + b.length > 9e7) E('big'); const pk = this.one('SELECT MAX(part) m FROM stp WHERE id=?', id).m + 1; this.q('INSERT INTO stp VALUES(?,?,?)', id, pk, b); this.q('UPDATE st SET n=n+? WHERE id=?', b.length, id); } else { id = rid(8); this.q('INSERT INTO stp VALUES(?,?,?)', id, 0, b); this.q('INSERT INTO st(id,dir,name,kind,type,n,z,t,del,by,note) VALUES(?,?,?,?,?,?,0,?,0,?,?)', id, 'Fayllar', 'apk-yuklanmoqda', 'apktmp', 'application/vnd.android.package-archive', b.length, Date.now(), s.login, ''); } return { id }; } };
  ADM.apkdone = { p: 'own', f(d, s) { const id = String(d.id), r = this.one('SELECT id,n FROM st WHERE id=? AND by=? AND kind=?', id, s.login, 'apktmp'); if (!r) E('yoʻq'); const n = str(d.n, 80).replace(/["\\\r\n]/g, '') || 'ilova.apk'; if (!/\.apk$/i.test(n)) E('bad'); if (r.n < 1e5) E('kichik'); const v = (/(\d+\.\d+(?:\.\d+)?)/.exec(n) || [])[1] || '', h = rid(16), old = this.kv('apkdb', null); this.q('UPDATE st SET name=?,kind=? WHERE id=?', n, 'apk', id); this.setkv('apkdb', { id, n, v, s: r.n, h, ct: 'application/vnd.android.package-archive' }); if (old?.id && old.id !== id) { this.q('DELETE FROM stp WHERE id=?', old.id); this.q('DELETE FROM st WHERE id=?', old.id); } this.man = null; const K = this.kv('tgf' + this.bid, {}); delete K.apk; this.setkv('tgf' + this.bid, K); this.log(s.login, 'paneldan yangi APK', { v, s: r.n }); return { v, s: r.n }; } };
  ADM.apkdel = { p: 'own', f(d, s) { const a = this.kv('apkdb', null); if (a?.id) { this.q('DELETE FROM stp WHERE id=?', a.id); this.q('DELETE FROM st WHERE id=?', a.id); } this.setkv('apkdb', null); this.man = null; const K = this.kv('tgf' + this.bid, {}); delete K.apk; this.setkv('tgf' + this.bid, K); this.log(s.login, 'paneldagi APK oʻchirildi, serverniki qaytdi'); return {}; } };
  ADM.tgaoff = { p: 'own', f(d, s) { const c = this.conf(); c.tgaoff = d.off ? 1 : 0; this.setkv('conf', c); this.log(s.login, d.off ? 'botda APK toʻxtatildi' : 'botda APK yoqildi', {}); } };
  const old = ADM.tg.f; ADM.tg.f = async function (d, s) { const r = await old.call(this, d, s), M = await this.tgMan(), c = this.kv('tgf' + this.bid, {}).apk, a = c && (!M?.apk || c.h === M.apk.h) ? c : M?.apk; return { ...r, apk: a ? { v: a.v, s: a.s, own: !!a.own } : null, apkn: this.one('SELECT COUNT(*) n FROM tg WHERE apk>0').n, apkoff: !!this.conf().tgaoff, vid: !!M?.vid }; };
}
/* brauzerdan yuklab olish: /ilova.apk (boʻlaklar bitta fayl qilib uzatiladi) */
export async function apkFile(env, k = 'apk') {
  const r = await env.ASSETS.fetch('http://x/fayl/m.json'); if (!r.ok) return null; const a = (await r.json())[k]; if (!a) return null; const { readable, writable } = new FixedLengthStream(a.p.reduce((s, p) => s + p[1], 0));
  const go = (async () => { for (const p of a.p) await (await env.ASSETS.fetch('http://x/fayl/' + p[0])).body.pipeTo(writable, { preventClose: true }); await writable.close(); })().catch(e => writable.abort(e).catch(() => { }));
  return { go, res: new Response(readable, { headers: { 'content-type': a.ct, 'content-disposition': `attachment; filename="${a.n}"`, 'cache-control': 'no-cache' } }) };
}
