/* Telegram: bot, Mini App orqali kirish, hisob ulash, Telegram Stars toʻlovi va bildirishnoma.
   Kalit faqat Cloudflare sirida: TELEGRAM_BOT_TOKEN. U jurnalga ham, xatolarga ham yozilmaydi. */
import '../../www/js/catalog.js';
import { tgFiles } from './tgf.js';
import { enc, hex, rid, code, sha, str, int, day } from './util.js';
const DAY = 864e5, MIN = 6e4, VER = 4, E = e => { throw { err: e }; }, C = globalThis.CAT, SUB = 2592000;
/* Boshlangʻich narx, Telegram yulduzida. Admin paneldan oʻzgaradi */
export const TGP = { stars_55: 50, stars_165: 150, stars_560: 500, stars_1900: 1500, stars_6800: 5000, stars_20000: 15000, stars_34000: 25000, vip_month: 250 };
const LN = ['uz', 'ru', 'en'], li = l => Math.max(0, LN.indexOf(String(l || 'uz').slice(0, 2)) === -1 ? (l ? 2 : 0) : LN.indexOf(String(l || 'uz').slice(0, 2)));
const X = {
  hi: ['Assalomu alaykum, {n}!\n\n108 (101) Card club – onlayn karta oʻyini. Doʻstlaringiz bilan yoki kompyuterga qarshi oʻynang.\n\nPastdagi tugmani bosing. Oʻyin 18 yoshdan kattalar uchun. Oʻyindagi soʻm(bit) va yulduz pulga almashtirilmaydi.', 'Здравствуйте, {n}!\n\n108 (101) Card club – карточная игра онлайн. Играйте с друзьями или против компьютера.\n\nНажмите кнопку ниже. Игра для лиц старше 18 лет. Игровые сум(bit) и звёзды не обмениваются на деньги.', 'Hello, {n}!\n\n108 (101) Card club is an online card game. Play with friends or against the computer.\n\nTap the button below. The game is for people over 18. In-game soʻm(bit) and stars cannot be exchanged for money.'],
  play: ['🃏 Oʻynash', '🃏 Играть', '🃏 Play'], open: ['Ochish', 'Открыть', 'Open'], join: ['Sizni oʻyinga chaqirishdi. Tugmani bossangiz, toʻgʻri stolga tushasiz.', 'Вас зовут в игру. Кнопка сразу откроет стол.', 'You are invited to a game. The button takes you straight to the table.'],
  need: ['Avval oʻyinni bir marta oching, keyin bu buyruq ishlaydi.', 'Сначала один раз откройте игру, потом команда заработает.', 'Open the game once first, then this command will work.'],
  gift: ['🎁 Kunlik sovgʻa: +{n} soʻm(bit)', '🎁 Подарок дня: +{n} сум(bit)', '🎁 Daily gift: +{n} soʻm(bit)'], got: ['Bugungi sovgʻani oldingiz. Ertaga yana keling.', 'Сегодняшний подарок уже получен. Приходите завтра.', 'You already took today’s gift. Come back tomorrow.'],
  top: ['🏆 Haftaning eng yaxshilari', '🏆 Лучшие за неделю', '🏆 Best of the week'], none: ['Bu hafta hali hech kim oʻynamadi.', 'На этой неделе ещё никто не играл.', 'Nobody has played this week yet.'], ball: ['ball', 'очков', 'points'],
  rules: ['Qoidalar qisqacha:\n• Rangi yoki qiymati bir xil kartani tashlaysiz, boʻlmasa olasiz.\n• Dama – istalgan rang, 7 – keyingi odam karta oladi, tuz – navbat oʻtib ketadi.\n• Bitta karta qolganda «1 ta qoldi» deng.\n• 108 ochkoga yetgan oʻyindan chiqadi.\n\nToʻliq qoidalar oʻyin ichida.', 'Коротко о правилах:\n• Кладёте карту той же масти или достоинства, иначе берёте.\n• Дама – любая масть, 7 – следующий берёт карты, туз – пропуск хода.\n• Когда осталась одна карта, скажите «осталась одна».\n• Набравший 108 очков выбывает.\n\nПолные правила есть в игре.', 'Rules in short:\n• Play a card of the same suit or rank, otherwise draw.\n• A queen sets any suit, a 7 makes the next player draw, an ace skips a turn.\n• With one card left, say “one left”.\n• Reaching 108 points puts you out.\n\nFull rules are in the game.'],
  help: ['Savolingiz boʻlsa, shu yerga yozing: administrator oʻqiydi va javobi shu botga keladi.\n\n/play – oʻynash\n/app – Android ilova\n/video – qisqa video\n/top – reyting\n/gift – kunlik sovgʻa\n/rules – qoidalar\n/notify – bildirishnomani yoqish yoki oʻchirish\n/paysupport – toʻlov boʻyicha yordam\n/terms – shartlar', 'Напишите вопрос прямо сюда: администратор прочитает, ответ придёт в этот бот.\n\n/play – играть\n/app – приложение для Android\n/video – короткое видео\n/top – рейтинг\n/gift – подарок дня\n/rules – правила\n/notify – включить или выключить уведомления\n/paysupport – помощь с оплатой\n/terms – условия', 'Write your question here: the administrator will read it and the answer will come to this bot.\n\n/play – play\n/app – Android app\n/video – short video\n/top – ranking\n/gift – daily gift\n/rules – rules\n/notify – turn notifications on or off\n/paysupport – payment help\n/terms – terms'],
  pays: ['Toʻlov boʻyicha yordam. Muammoni shu yerga bitta xabar qilib yozing (nima sotib oldingiz, nima boʻldi). Kerak boʻlsa, yulduzlaringiz qaytariladi.', 'Помощь с оплатой. Опишите проблему одним сообщением (что купили и что случилось). При необходимости звёзды вернут.', 'Payment help. Describe the problem in one message (what you bought and what happened). Stars are refunded when needed.'], last: ['Oxirgi toʻlovlaringiz:', 'Ваши последние оплаты:', 'Your recent payments:'],
  sent: ['Adminga yuborildi. Javob shu yerga keladi.', 'Отправлено администратору. Ответ придёт сюда.', 'Sent to the administrator. The answer will come here.'], text: ['Hozircha faqat matn qabul qilaman. Surat yoki videoni oʻyin ichidagi «Murojaat» orqali yuboring.', 'Пока принимаю только текст. Фото или видео отправьте через «Обращение» в игре.', 'I accept text only for now. Send photos or videos through “Contact” in the game.'], slow: ['Juda koʻp xabar. Birozdan keyin yozing.', 'Слишком много сообщений. Напишите чуть позже.', 'Too many messages. Try a little later.'],
  terms: ['Shartlar: oʻyin 18+. Oʻyindagi soʻm(bit) va yulduz – oʻyin ichidagi belgi, pulga yoki Telegram Stars ga qaytarilmaydi. Telegram Stars bilan olingan narsa darrov beriladi. Xato boʻlsa /paysupport ga yozing. VIP har 30 kunda oʻzi uzayadi, uni Telegram → Sozlamalar → Mening yulduzlarim ichida toʻxtatasiz.\n\nMaxfiylik: {u}', 'Условия: игра 18+. Игровые сум(bit) и звёзды – внутренние знаки, они не возвращаются в деньги или Telegram Stars. Купленное за Telegram Stars выдаётся сразу. При ошибке пишите /paysupport. VIP продлевается каждые 30 дней, остановить можно в Telegram → Настройки → Мои звёзды.\n\nКонфиденциальность: {u}', 'Terms: the game is 18+. In-game soʻm(bit) and stars are game tokens and cannot be turned into money or Telegram Stars. Items bought with Telegram Stars are delivered at once. If something goes wrong, use /paysupport. VIP renews every 30 days; stop it in Telegram → Settings → My Stars.\n\nPrivacy: {u}'],
  on: ['🔔 Bildirishnoma yoqildi', '🔔 Уведомления включены', '🔔 Notifications are on'], off: ['🔕 Bildirishnoma oʻchirildi', '🔕 Уведомления выключены', '🔕 Notifications are off'],
  link: ['«{n}» hisobi shu Telegramga ulanadi.\n\nIlovada qaysi raqam koʻrinib turibdi? Oʻshani bosing.\n\n⚠️ Buni siz boshlamagan boʻlsangiz yoki havolani boshqa odam yuborgan boʻlsa, hech narsa bosmang.', 'Аккаунт «{n}» будет привязан к этому Telegram.\n\nКакое число показано в приложении? Нажмите его.\n\n⚠️ Если вы этого не начинали или ссылку прислал кто-то другой, ничего не нажимайте.', 'The account “{n}” will be linked to this Telegram.\n\nWhich number does the app show? Tap it.\n\n⚠️ If you did not start this, or someone else sent you the link, do not tap anything.'],
  login: ['Ilovaga «{n}» hisobi bilan kirish soʻralmoqda.\n\nIlovada qaysi raqam koʻrinib turibdi? Oʻshani bosing.\n\n⚠️ Buni siz boshlamagan boʻlsangiz, hech narsa bosmang: hisobingizga begona kirib oladi.', 'Запрошен вход в приложение под аккаунтом «{n}».\n\nКакое число показано в приложении? Нажмите его.\n\n⚠️ Если вы этого не начинали, ничего не нажимайте: в аккаунт войдёт чужой человек.', 'Someone is asking to sign in to the app as “{n}”.\n\nWhich number does the app show? Tap it.\n\n⚠️ If you did not start this, do not tap anything: a stranger would get into your account.'],
  mrg: ['\n\nTelegramdagi «{n}» hisobingiz bunga qoʻshiladi: pul, yulduz, doʻst va buyumlar birlashadi. Orqaga qaytarib boʻlmaydi.', '\n\nВаш аккаунт «{n}» из Telegram объединится с ним: деньги, звёзды, друзья и вещи сложатся. Отменить нельзя.', '\n\nYour Telegram account “{n}” will be merged into it: money, stars, friends and items are combined. This cannot be undone.'],
  done: ['✅ Tayyor. Ilovaga qayting.', '✅ Готово. Вернитесь в приложение.', '✅ Done. Go back to the app.'], bad: ['Raqam toʻgʻri kelmadi. Ilovada qaytadan boshlang.', 'Число не совпало. Начните в приложении заново.', 'The number did not match. Start again in the app.'], old: ['Bu havolaning vaqti oʻtgan. Ilovada qaytadan boshlang.', 'Срок ссылки истёк. Начните в приложении заново.', 'This link has expired. Start again in the app.'], busy: ['Hozir ulab boʻlmaydi: bu hisob yoki Telegram allaqachon boshqasiga ulangan yoki oʻyin, turnir ketmoqda.', 'Сейчас привязать нельзя: аккаунт или Telegram уже привязан к другому, либо идёт игра или турнир.', 'Cannot link now: this account or Telegram is already linked elsewhere, or a game or tournament is running.'],
  thx: ['✅ Toʻlov qabul qilindi: {n}', '✅ Оплата принята: {n}', '✅ Payment received: {n}'], back: ['↩️ {n} Telegram Stars qaytarildi', '↩️ Возвращено {n} Telegram Stars', '↩️ {n} Telegram Stars refunded'], nope: ['Hozir sotib boʻlmaydi. Oʻyinni qayta ochib, yana urinib koʻring.', 'Сейчас купить нельзя. Откройте игру заново и повторите.', 'This cannot be bought now. Reopen the game and try again.'],
  vip: ['VIP, 30 kun', 'VIP, 30 дней', 'VIP, 30 days'], st: ['{n} ta oʻyin yulduzi', '{n} игровых звёзд', '{n} game stars'], dsc: ['108 (101) Card club ichida ishlatiladi. Pulga qaytarilmaydi.', 'Используется внутри 108 (101) Card club. На деньги не обменивается.', 'Used inside 108 (101) Card club. Cannot be exchanged for money.'],
  about: ['Onlayn karta oʻyini: doʻstlar bilan, turnir, chempionat, ovoz va video. 18+', 'Карточная игра онлайн: с друзьями, турниры, чемпионаты, голос и видео. 18+', 'Online card game: with friends, tournaments, championships, voice and video. 18+']
};
const CMD = [['play', 'Oʻynash', 'Играть', 'Play'], ['app', 'Android ilova', 'Приложение для Android', 'Android app'], ['video', 'Qisqa video', 'Короткое видео', 'Short video'], ['top', 'Reyting', 'Рейтинг', 'Ranking'], ['gift', 'Kunlik sovgʻa', 'Подарок дня', 'Daily gift'], ['rules', 'Qoidalar', 'Правила', 'Rules'], ['notify', 'Bildirishnoma', 'Уведомления', 'Notifications'], ['paysupport', 'Toʻlov boʻyicha yordam', 'Помощь с оплатой', 'Payment help'], ['terms', 'Shartlar', 'Условия', 'Terms'], ['help', 'Yordam', 'Помощь', 'Help']];
const fmt = n => String(n).replace(/\B(?=(\d{3})+$)/g, ' '), T = (k, l, o = {}) => X[k][li(l)].replace(/\{(\w)\}/g, (_, a) => o[a] ?? '');
const mac = async (k, s) => new Uint8Array(await crypto.subtle.sign('HMAC', await crypto.subtle.importKey('raw', typeof k === 'string' ? enc.encode(k) : k, { name: 'HMAC', hash: 'SHA-256' }, false, ['sign']), enc.encode(s)));
export const hookKey = async token => (await sha('hook:' + token)).slice(0, 48);

export function tgSchema(sql) {
  sql.exec(`CREATE TABLE IF NOT EXISTS tg(tid TEXT PRIMARY KEY, uid TEXT DEFAULT '', chat INT DEFAULT 0, ntf INT DEFAULT 1, lang TEXT DEFAULT 'uz', name TEXT DEFAULT '', t INT); CREATE INDEX IF NOT EXISTS tg1 ON tg(uid);
  CREATE TABLE IF NOT EXISTS tgc(code TEXT PRIMARY KEY, k TEXT, key TEXT, uid TEXT, n INT, got TEXT DEFAULT '', t INT);
  CREATE TABLE IF NOT EXISTS tgp(ch TEXT PRIMARY KEY, tid TEXT, uid TEXT, sku TEXT, amt INT, t INT, st TEXT, ex INT DEFAULT 0, one TEXT DEFAULT ''); CREATE INDEX IF NOT EXISTS tgp1 ON tgp(uid);`); try { sql.exec('ALTER TABLE tg ADD COLUMN apk INT DEFAULT 0'); } catch { }
}

export function tgInstall(Hub, API, ADM) {
  const P = Hub.prototype, mine = (h, id) => ({ me: h.pub(h.user(id), true) });
  Object.defineProperty(P, 'tok', { get() { return this.env.TELEGRAM_BOT_TOKEN || ''; } });
  Object.defineProperty(P, 'pushOn', { get() { return !!(this.env.FCM_SA || this.tok); } });
  P.tgApi = async function (m, b = {}) {
    let j; try { j = await (await fetch(`${this.env.TG_API || 'https://api.telegram.org'}/bot${this.tok}/${m}`, { method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify(b) })).json(); } catch { j = { ok: false, error_code: 0, description: 'ulanmadi' }; }
    if (!j.ok) { if (j.error_code === 403 && b.chat_id) this.q('UPDATE tg SET chat=0 WHERE tid=?', String(b.chat_id)); else console.error('telegram', m, j.error_code, str(j.description, 120)); } return j;
  };
  const url = (h, q = '') => (h.env.PUBLIC_URL || 'https://go108.murodjon108.workers.dev').replace(/\/$/, '') + '/' + q, info = h => h.kv('tgbot', null);
  P.tgUrl = function (go) { return url(this, go ? '?go=' + encodeURIComponent(go) : ''); };
  P.tgLink = function (p) { const b = info(this); return b ? `https://t.me/${b.u}?${b.main ? 'startapp' : 'start'}=${p}` : ''; };
  const say = (h, tid, text, btn, extra) => h.tgApi('sendMessage', { chat_id: +tid, text, link_preview_options: { is_disabled: true }, ...(btn ? { reply_markup: { inline_keyboard: [[btn]] } } : {}), ...extra }), appB = (h, l, k = 'play', go = '') => ({ text: T(k, l), web_app: { url: h.tgUrl(go) } });

  /* ---- botni sozlash: oʻzi, bir marta ---- */
  P.tgUp = async function (force) {
    if (!this.tok) return { err: 'yoʻq' }; const v = VER + (await sha(this.tok)).slice(0, 10), k = this.kv('tgup', {}); if (!force && k.v === v && Date.now() - k.t < DAY / 2) return { ok: 1 };
    if (!force && Date.now() - (this.tgTry || 0) < 5 * MIN) return { err: 'slow' }; this.tgTry = Date.now();
    const m = await this.tgApi('getMe'); if (!m.ok) return { err: 'token' }; this.setkv('tgbot', { id: m.result.id, u: m.result.username, main: !!m.result.has_main_web_app });
    if (force || k.v !== v) {
      const w = await this.tgApi('setWebhook', { url: url(this, 'tg/hook'), secret_token: await hookKey(this.tok), allowed_updates: ['message', 'callback_query', 'pre_checkout_query', 'my_chat_member'], max_connections: 20 }); if (!w.ok) return { err: 'webhook' };
      for (const i of [0, 1, 2]) { const lc = i ? { language_code: LN[i] } : {}, L = { commands: CMD.map(c => ({ command: c[0], description: c[i + 1] })), ...lc }; await this.tgApi('setMyCommands', L); if (!i) await this.tgApi('setMyCommands', { ...L, language_code: 'uz' }); await this.tgApi('setMyDescription', { description: X.hi[i].split('\n\n').slice(1).join('\n\n'), ...lc }); await this.tgApi('setMyShortDescription', { short_description: X.about[i], ...lc }); }
      await this.tgApi('setChatMenuButton', { menu_button: { type: 'web_app', text: 'Oʻynash', web_app: { url: url(this) } } });
    }
    this.setkv('tgup', { v, t: Date.now() }); return { ok: 1 };
  };

  /* ---- Mini App maʼlumotini tekshirish (Telegram imzosi) ---- */
  P.tgCheck = async function (data) {
    if (!this.tok) E('notg'); if (typeof data !== 'string' || data.length > 8000) E('tg'); const p = new URLSearchParams(data), h = p.get('hash') || ''; p.delete('hash');
    const s = [...p].sort((a, b) => a[0] < b[0] ? -1 : 1).map(([k, v]) => k + '=' + v).join('\n'), good = hex(await mac(await mac('WebAppData', this.tok), s)); let d = good.length ^ h.length; for (let i = 0; i < good.length; i++) d |= good.charCodeAt(i) ^ (h.charCodeAt(i) || 0); if (d) E('tg');
    if (!(Date.now() / 1000 - +p.get('auth_date') < 86400)) E('tgold'); let u; try { u = JSON.parse(p.get('user')); } catch { } if (!u?.id || u.is_bot) E('tg'); return { id: String(u.id), nick: str([u.first_name, u.last_name].filter(Boolean).join(' '), 20) || 'Oʻyinchi', lang: str(u.language_code, 5), pm: !!u.allows_write_to_pm };
  };
  P.tgSeen = function (g, chat) { this.q('INSERT INTO tg(tid,chat,lang,name,t) VALUES(?,?,?,?,?) ON CONFLICT(tid) DO UPDATE SET chat=MAX(chat,excluded.chat),lang=excluded.lang,name=excluded.name,t=excluded.t', g.id, chat ? 1 : 0, LN[li(g.lang)], g.nick, Date.now()); return this.one('SELECT * FROM tg WHERE tid=?', g.id); };
  P.tgOf = function (uid) { return this.one('SELECT * FROM tg WHERE uid=?', uid); };
  P.tgBind = function (tid, uid) { this.q('UPDATE tg SET uid=? WHERE tid=?', uid, tid); };

  /* ---- hisobni ulash va Telegram orqali ilovaga kirish ---- */
  P.tgCode = function (k, uid) { const b = info(this); if (!this.tok || !b) E('notg'); this.q('DELETE FROM tgc WHERE t<? OR (uid<>\'\' AND uid=?)', Date.now() - 6 * MIN, uid); const c = code(16), key = rid(24), n = 10 + crypto.getRandomValues(new Uint8Array(1))[0] % 90; this.q('INSERT INTO tgc(code,k,key,uid,n,t) VALUES(?,?,?,?,?,?)', c, k, key, uid, n, Date.now()); return { code: c, key, n, u: `https://t.me/${b.u}?start=l_${c}` }; };
  P.tgClaim = function (key) { const r = this.one('SELECT * FROM tgc WHERE key=? AND t>?', str(key, 60), Date.now() - 5 * MIN); if (!r) E('eski'); if (!r.got) E('kut'); this.q('DELETE FROM tgc WHERE code=?', r.code); return this.user(r.got); };
  API.tglink = function (u) { if (this.tgOf(u.id)) E('bor'); this.limit('tgl' + u.id, 10, 6e5); const r = this.tgCode('link', u.id); return { n: r.n, u: r.u }; };
  /* Telegram ichida kamera ishlamasa: shu hisob bilan Chromeʼda ochish uchun bir martalik kalit */
  API.hand = function (u) { this.limit('hand' + u.id, 10, 6e5); const key = rid(24); this.q('INSERT INTO tgc(code,k,key,uid,n,got,t) VALUES(?,?,?,?,0,?,?)', code(16), 'hand', key, '', u.id, Date.now() - 3 * MIN); return { h: key }; };
  API.tgw = function (u, d) { const r = this.tgOf(u.id); if (!r) return {}; if (d.pm) this.q('UPDATE tg SET chat=1 WHERE tid=?', r.tid); if ('ntf' in d) this.q('UPDATE tg SET ntf=? WHERE tid=?', d.ntf ? 1 : 0, r.tid); return mine(this, u.id); };
  const playing = (h, id) => [...h.rooms.values()].some(r => r.who?.some(x => x.id === id)) || [...h.calls || []].some(([, s]) => s.has(id)) || h.q("SELECT j FROM tours WHERE st<>'done'").some(x => { const t = JSON.parse(x.j); return t.owner === id || t.pl.some(p => p.id === id); });
  /* ikki hisobni birlashtirish: b hisobi a ga qoʻshiladi. Boshlangʻich pul ikki marta berilmaydi */
  P.merge = async function (a, b) {
    const A = this.user(a), B = this.user(b), inv = [...new Set([...JSON.parse(A.inv), ...JSON.parse(B.inv)])], bit = Math.max(0, B.bit - this.eco().start);
    this.money(a, bit, B.star, 'Telegram hisobi qoʻshildi', b); this.q('UPDATE users SET vip=MAX(vip,?),hlp=MAX(hlp,?),hpk=MAX(hpk,?),prem=MAX(prem,?),ball=ball+?,games=games+?,wins=wins+?,ms=ms+?,qs=qs+?,best=MAX(best,?),mis=MAX(mis,?),inv=? WHERE id=?', B.vip, B.hlp, B.hpk, B.prem || 0, B.ball, B.games, B.wins, B.ms, B.qs, B.best, B.mis || 0, JSON.stringify(inv), a); if (B.rkt > A.rkt) this.q('UPDATE users SET rk=?,rkt=? WHERE id=?', B.rk, B.rkt, a);
    for (const f of this.q('SELECT * FROM friends WHERE (a=? OR b=?) AND st=1', b, b)) { const o = f.a === b ? f.b : f.a; if (o === a) continue; for (const [x, y] of [[a, o], [o, a]]) this.q('INSERT INTO friends VALUES(?,?,1) ON CONFLICT(a,b) DO UPDATE SET st=1', x, y); }
    for (const x of this.q('SELECT b FROM blocks WHERE a=?', b)) if (x.b !== a) this.q('INSERT OR IGNORE INTO blocks VALUES(?,?)', a, x.b);
    for (const d of this.q('SELECT * FROM days WHERE uid=?', b)) this.q('INSERT INTO days(uid,day,games,wins,ball,ms,money,buy) VALUES(?,?,?,?,?,?,?,?) ON CONFLICT(uid,day) DO UPDATE SET games=games+excluded.games,wins=wins+excluded.wins,ball=ball+excluded.ball,ms=ms+excluded.ms,money=money+excluded.money,buy=buy+excluded.buy', a, d.day, d.games, d.wins, d.ball, d.ms, d.money, d.buy);
    for (const m of this.q("SELECT m.* FROM mem m JOIN chats c ON c.id=m.chat WHERE m.uid=? AND c.k<>'dm'", b)) this.q('INSERT INTO mem(chat,uid,role,seen) VALUES(?,?,?,?) ON CONFLICT(chat,uid) DO UPDATE SET role=MAX(role,excluded.role)', m.chat, a, m.role, m.seen); this.q('UPDATE chats SET owner=? WHERE owner=?', a, b); this.q("UPDATE msgs SET uid=? WHERE uid=? AND chat IN (SELECT id FROM chats WHERE k<>'dm')", a, b);
    for (const t of ['buys', 'tgp', 'sup']) this.q(`UPDATE ${t} SET uid=? WHERE uid=?`, a, b); this.q("UPDATE tg SET uid='' WHERE uid=?", b); await this.wipe(b); this.log('Telegram', 'hisoblar birlashdi', { a, b });
  };

  /* ---- Telegram Stars ---- */
  P.tgPrice = function () { const c = this.conf(); return { ...TGP, ...(c.tgp || {}) }; };
  const nameOf = (sku, l) => { const s = C.SKU[sku]; return s.vip ? T('vip', l) : T('st', l, { n: fmt(s.s) }); };
  API.tgbuy = async function (u, d) {
    const s = C.SKU[d.sku], c = this.conf(), g = this.tgOf(u.id); if (!this.tok || c.tgoff || !g) E('nopay'); const amt = this.tgPrice()[d.sku]; if (!s || !(amt > 0)) E('yoʻq'); if (s.sub && this.one("SELECT 1 x FROM tgp WHERE uid=? AND sku=? AND st='ok' AND ex>?", u.id, d.sku, Date.now() + DAY)) E('bor'); this.limit('tgb' + u.id, 30, 6e5);
    const l = u.lang || g.lang, r = await this.tgApi('createInvoiceLink', { title: nameOf(d.sku, l).slice(0, 32), description: T('dsc', l), payload: `${d.sku}:${u.id}:${rid(6)}`, provider_token: '', currency: 'XTR', prices: [{ label: nameOf(d.sku, l), amount: amt }], ...(s.sub ? { subscription_period: SUB } : {}) }); if (!r.ok) E('tolov'); return { link: r.result };
  };
  const parse = p => { const [sku, uid] = String(p || '').split(':'); return { sku, uid, s: Object.hasOwn(C.SKU, sku) ? C.SKU[sku] : null }; };
  P.tgPaid = async function (tid, p, l) {
    const { sku, uid, s } = parse(p.invoice_payload), ch = str(p.telegram_payment_charge_id, 300); if (!ch || this.one('SELECT 1 x FROM tgp WHERE ch=?', ch)) return; const u = this.user(uid), now = Date.now();
    if (!u || !s || p.currency !== 'XTR') { this.q("INSERT INTO tgp(ch,tid,uid,sku,amt,t,st) VALUES(?,?,?,?,?,?,'kutmoqda')", ch, tid, uid, sku, int(p.total_amount, 0, 1e9), now); const r = await this.tgApi('refundStarPayment', { user_id: +tid, telegram_payment_charge_id: ch }); if (r.ok) this.q("UPDATE tgp SET st='qaytgan' WHERE ch=?", ch); return; }
    const ex = s.sub ? Math.max(now, (+p.subscription_expiration_date || 0) * 1000 || now + SUB * 1000) : 0;
    this.q("INSERT INTO tgp(ch,tid,uid,sku,amt,t,st,ex) VALUES(?,?,?,?,?,?,'ok',?)", ch, tid, uid, sku, int(p.total_amount, 0, 1e9), now, ex); if (s.vip) this.q('UPDATE users SET vip=MAX(vip,?) WHERE id=?', ex, uid); else this.money(uid, 0, s.s, 'Telegram Stars ' + sku);
    this.send(uid, { e: 'me', ...mine(this, uid) }); this.send(uid, { e: 'tgpaid', sku }); if (!p.is_recurring || p.is_first_recurring) await say(this, tid, T('thx', l, { n: nameOf(sku, l) }), appB(this, l, 'open'));
  };
  /* pul qaytdi: narsa ham ayiriladi */
  P.tgTake = function (ch, who) { const r = this.one("SELECT * FROM tgp WHERE ch=? AND st='ok'", ch); if (!r) return null; this.q("UPDATE tgp SET st='qaytgan' WHERE ch=?", ch); const s = C.SKU[r.sku], u = this.user(r.uid); if (u && s.vip) this.q('UPDATE users SET vip=MIN(vip,?) WHERE id=? AND vip<=?', Date.now(), r.uid, r.ex); else if (u) this.money(r.uid, 0, -s.s, 'Telegram Stars qaytarildi ' + r.sku); if (u) this.send(r.uid, { e: 'me', ...mine(this, r.uid) }); this.log(who, 'Telegram toʻlovi qaytdi', { id: r.uid, sku: r.sku, amt: r.amt }); return r; };
  P.tgStop = async function (uid) { for (const r of this.q("SELECT * FROM tgp WHERE uid=? AND ex>? AND st='ok'", uid, Date.now())) await this.tgApi('editUserStarSubscription', { user_id: +r.tid, telegram_payment_charge_id: r.ch, is_canceled: true }); };

  /* ---- bildirishnoma ---- */
  P.tgNote = async function (uid, title, body, go, hi) {
    if (!this.tok) return; const g = this.tgOf(uid); if (!g?.chat || !g.ntf) return; const k = uid + go, t = Date.now(); this.tgn ||= new Map(); if (this.tgn.size > 5000) this.tgn.clear(); if (t - (this.tgn.get(k) || 0) < (hi ? 8e3 : 45e3)) return; this.tgn.set(k, t);
    await say(this, g.tid, body && !/Card club$/.test(body) ? `${title}\n${body}` : title, appB(this, this.user(uid)?.lang || g.lang, 'open', go));
  };

  /* ---- botga kelgan xabarlar ---- */
  P.tgHook = async function (d) {
    if (!this.tok) return {}; const q = d.pre_checkout_query;
    if (q) { const { sku, uid, s } = parse(q.invoice_payload), u = this.user(uid), good = !!s && !!u && u.ban < Date.now() && !this.conf().tgoff && q.currency === 'XTR' && q.total_amount === this.tgPrice()[sku]; return { method: 'answerPreCheckoutQuery', pre_checkout_query_id: q.id, ok: good, ...(good ? {} : { error_message: T('nope', q.from.language_code) }) }; }
    const cb = d.callback_query; if (cb) { await this.tgTap(cb).catch(e => { if (!e.err) throw e; }); return { method: 'answerCallbackQuery', callback_query_id: cb.id }; }
    const mc = d.my_chat_member; if (mc) { if (mc.chat.type === 'private') this.q('UPDATE tg SET chat=? WHERE tid=?', mc.new_chat_member.status === 'member' ? 1 : 0, String(mc.chat.id)); return {}; }
    const m = d.message; if (!m?.from || m.from.is_bot) return {}; const l = m.from.language_code, tid = String(m.from.id);
    if (m.successful_payment) { this.tgSeen({ id: tid, nick: str(m.from.first_name, 20), lang: l }, 1); await this.tgPaid(tid, m.successful_payment, l); return {}; }
    if (m.refunded_payment) { this.tgTake(m.refunded_payment.telegram_payment_charge_id, 'Telegram'); return {}; }
    const b = info(this), tx = m.text || '', [, cmd, at, arg] = /^\/([a-z]+)(?:@(\w+))?(?:\s+([\w-]{1,64}))?/i.exec(tx) || []; if (at && b && at.toLowerCase() !== b.u.toLowerCase()) return {};
    if (m.chat.type !== 'private') { if (['play', 'start'].includes(cmd)) await this.tgApi('sendMessage', { chat_id: m.chat.id, text: '108 (101) Card club', reply_markup: { inline_keyboard: [[{ text: T('play', l), url: this.tgLink('go') }]] } }); return {}; }
    try { this.limit('tgm' + tid, 40, 6e5); } catch { return {}; }
    const g = this.tgSeen({ id: tid, nick: str([m.from.first_name, m.from.last_name].filter(Boolean).join(' '), 20) || 'Oʻyinchi', lang: l }, 1), u = g.uid && this.user(g.uid), R = (k, o, btn) => say(this, tid, T(k, l, o), btn), hello = b => this.tgHello(tid, l, g.name, b).catch(e => console.error('tg start', String(e?.message || e).slice(0, 200)));
    if (m.document && await this.tgOwnDoc(tid, m.document)) return {};
    switch ((cmd || '').toLowerCase()) {
      case 'start': { const [k, v, ref] = (arg || '').split('_'); if (k === 'l' && v) return await this.tgAsk(tid, v, l), {}; if (k === 'f' && v) return await this.tgOwnAsk(tid, v), {}; if (/^[jtgr]$/.test(k) && v) { const r = k === 'r' ? v : ref; const b = { text: T('play', l), web_app: { url: url(this, '?' + (k === 'r' ? '' : `${k}=${encodeURIComponent(v)}&`) + (r ? 'ref=' + encodeURIComponent(r) : '')) } }; if (k !== 'r') return await R('join', { n: g.name }, b), {}; this.ctx.waitUntil(hello(b)); return {}; } this.ctx.waitUntil(hello()); return {}; }
      case 'app': case 'ilova': case 'apk': this.ctx.waitUntil(this.tgApk(tid, l).catch(() => { })); return {}; case 'video': this.ctx.waitUntil(this.tgVideo(tid, l, g.name).catch(() => { })); return {};
      case 'play': await R('hi', { n: g.name }, appB(this, l)); return {};
      case 'top': { const L = this.q('SELECT u.nick,SUM(d.ball+d.buy) b FROM days d JOIN users u ON u.id=d.uid WHERE d.day>=? AND u.ban<? GROUP BY d.uid HAVING b>0 ORDER BY b DESC LIMIT 10', day(Date.now() - 6 * DAY), Date.now()); await say(this, tid, T('top', l) + '\n\n' + (L.map((x, i) => `${['🥇', '🥈', '🥉'][i] || i + 1 + '.'} ${x.nick} – ${fmt(x.b)} ${T('ball', l)}`).join('\n') || T('none', l)), appB(this, l, 'open', 'leader')); return {}; }
      case 'gift': { if (!u) return await R('need', {}, appB(this, l)), {}; let r; try { r = API.gift.call(this, u, { k: 'day' }); } catch (e) { if (!e.err) throw e; } await R(r ? 'gift' : 'got', { n: fmt(r?.bit || 0) }, appB(this, l)); return {}; }
      case 'rules': await R('rules', {}, appB(this, l, 'open', 'rules')); return {}; case 'help': await R('help', {}, appB(this, l)); return {}; case 'terms': await R('terms', { u: url(this, 'privacy') }); return {};
      case 'notify': case 'stop': { const n = cmd === 'stop' ? 0 : g.ntf ? 0 : 1; this.q('UPDATE tg SET ntf=? WHERE tid=?', n, tid); await R(n ? 'on' : 'off'); return {}; }
      case 'paysupport': { (this.tgPay ||= new Map()).set(tid, Date.now()); const L = this.q('SELECT * FROM tgp WHERE tid=? ORDER BY t DESC LIMIT 5', tid); await say(this, tid, T('pays', l) + (L.length ? `\n\n${T('last', l)}\n` + L.map(x => `${day(x.t)} · ${C.SKU[x.sku] ? nameOf(x.sku, l) : x.sku} · ${fmt(x.amt)} Stars${x.st === 'ok' ? '' : ' ↩️'}`).join('\n') : '')); return {}; }
    }
    if (cmd) { await R('help', {}, appB(this, l)); return {}; } if (!tx) { await R('text'); return {}; } if (!u) { await R('need', {}, appB(this, l)); return {}; }
    try { this.limit('sup' + u.id, 30, 36e5); } catch { await R('slow'); return {}; }
    const pay = Date.now() - (this.tgPay?.get(tid) || 0) < 15 * MIN; this.tgPay?.delete(tid); this.q('INSERT INTO sup(uid,k,x,m,t) VALUES(?,?,?,NULL,?)', u.id, pay ? 'toʻlov' : 'murojaat', str(tx, 2000), Date.now()); await R('sent'); return {};
  };
  P.tgAsk = async function (tid, c, l) {
    const r = this.one("SELECT * FROM tgc WHERE code=? AND k<>'hand' AND got='' AND t>?", str(c, 20), Date.now() - 5 * MIN), g = this.one('SELECT * FROM tg WHERE tid=?', tid), old = g.uid && this.user(g.uid); if (!r) return say(this, tid, T('old', l));
    let x; if (r.k === 'link') { const u = this.user(r.uid); if (!u || this.tgOf(u.id) || old?.gid || old?.id === u.id) return say(this, tid, T('busy', l)); x = T('link', l, { n: u.nick }) + (old ? T('mrg', l, { n: old.nick }) : ''); } else { if (!old) return say(this, tid, T('need', l), appB(this, l)); x = T('login', l, { n: old.nick }); }
    const s = new Set([r.n]); while (s.size < 3) s.add(10 + Math.floor(Math.random() * 90)); const K = [...s].sort((a, b) => a - b); return say(this, tid, x, null, { reply_markup: { inline_keyboard: [K.map(n => ({ text: String(n), callback_data: `l:${r.code}:${n}` }))] } });
  };
  P.tgTap = async function (cb) {
    const tid = String(cb.from.id), l = cb.from.language_code, [k, c, n] = String(cb.data || '').split(':'); if (k !== 'l') return; const M = t => this.tgApi('editMessageText', { chat_id: +tid, message_id: cb.message?.message_id, text: t });
    const r = this.one("SELECT * FROM tgc WHERE code=? AND got='' AND t>?", c, Date.now() - 5 * MIN), g = this.one('SELECT * FROM tg WHERE tid=?', tid); if (!r || !g) return M(T('old', l)); if (+n !== r.n) { this.q('DELETE FROM tgc WHERE code=?', c); return M(T('bad', l)); }
    if (r.k === 'login') { if (!g.uid || !this.user(g.uid)) return M(T('need', l)); this.q('UPDATE tgc SET got=? WHERE code=?', g.uid, c); return M(T('done', l)); }
    const u = this.user(r.uid), old = g.uid && this.user(g.uid); if (!u || this.tgOf(u.id) || old?.gid || old?.id === u.id || (old && (playing(this, old.id) || playing(this, u.id)))) return M(T('busy', l)); this.q('DELETE FROM tgc WHERE code=?', c);
    if (old) await this.merge(u.id, old.id); this.tgBind(tid, u.id); this.send(u.id, { e: 'tgok', ...mine(this, u.id) }); return M(T('done', l));
  };

  /* ---- admin ---- */
  ADM.tg = { p: 'money', async f() {
    const b = info(this), n = (q, ...a) => this.one(q, ...a).n; let bal = null, wh = null; if (this.tok) { const [x, y] = await Promise.all([this.tgApi('getMyStarBalance'), this.tgApi('getWebhookInfo')]); if (x.ok) bal = x.result.amount; if (y.ok) wh = { ok: !!y.result.url, wait: y.result.pending_update_count, err: Date.now() / 1000 - (y.result.last_error_date || 0) < 3600 ? str(y.result.last_error_message, 200) : '' }; }
    const c = this.conf(); return { on: !!this.tok, bot: b, bal, wh, off: !!c.tgoff, pr: this.tgPrice(), users: n("SELECT COUNT(*) n FROM tg WHERE uid<>''"), chat: n('SELECT COUNT(*) n FROM tg WHERE chat=1'), sum: n("SELECT COALESCE(SUM(amt),0) n FROM tgp WHERE st='ok' AND t>?", Date.now() - 30 * DAY), list: this.q('SELECT p.*,u.nick FROM tgp p LEFT JOIN users u ON u.id=p.uid ORDER BY p.t DESC LIMIT 200') };
  } };
  ADM.tgset = { p: 'money', f(d, s) { const c = this.conf(); if (d.pr) { c.tgp = { ...(c.tgp || {}) }; for (const k of Object.keys(C.SKU)) if (k in d.pr) c.tgp[k] = int(d.pr[k], 0, C.SKU[k].sub ? 10000 : 100000, 0); } if ('off' in d) c.tgoff = d.off ? 1 : 0; this.setkv('conf', c); this.log(s.login, 'Telegram narxlari', { pr: c.tgp, off: c.tgoff }); for (const w of this.ctx.getWebSockets()) try { w.send(JSON.stringify({ e: 'conf', conf: this.cconf() })); } catch { } } };
  ADM.tgfix = { p: 'money', async f() { const r = await this.tgUp(true); if (r.err) E(r.err); return { bot: info(this) }; } };
  ADM.tgback = { p: 'money', async f(d, s) { const r = this.one("SELECT * FROM tgp WHERE ch=? AND st<>'qaytgan'", str(d.ch, 300)); if (!r) E('yoʻq'); const x = await this.tgApi('refundStarPayment', { user_id: +r.tid, telegram_payment_charge_id: r.ch }); if (!x.ok && !/ALREADY_REFUNDED/i.test(x.description || '')) E('tolov'); if (r.ex) await this.tgApi('editUserStarSubscription', { user_id: +r.tid, telegram_payment_charge_id: r.ch, is_canceled: true }); if (!this.tgTake(r.ch, s.login)) this.q("UPDATE tgp SET st='qaytgan' WHERE ch=?", r.ch); await say(this, r.tid, T('back', this.one('SELECT lang FROM tg WHERE tid=?', r.tid)?.lang, { n: fmt(r.amt) })); } };
  tgFiles(Hub, ADM, { li, appB, say });
  const hm = ADM.home.f; ADM.home.f = function (d, s) { return { ...hm.call(this, d, s), tg: this.one("SELECT COUNT(*) n FROM tg WHERE uid<>''").n }; };
  const us = ADM.users.f; ADM.users.f = function (d, s) { const r = us.call(this, d, s); for (const u of r.list) u.tg = !!this.tgOf(u.id); return r; };
}
