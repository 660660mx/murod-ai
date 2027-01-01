/* Markaz: hisoblar, doʻstlar, chatlar, xonalar roʻyxati, turnirlar, doʻkon, admin */
import { DurableObject } from 'cloudflare:workers';
import '../../www/js/engine.js';
import '../../www/js/bot.js';
import '../../www/js/odam.js';
import '../../www/js/catalog.js';
import { install, schema } from './v14.js';
import { tgInstall, tgSchema } from './tg.js';
import { v15Install, v15Schema } from './v15.js';
import { v16Install, v16Schema } from './v16.js';
import { tggInstall, tggSchema } from './tgg.js';
import { v17Install, v17Schema } from './v17.js';
import { v18Install } from './v18.js';
import { v20Install, v20Schema } from './v20.js';
import { tg20Install, tg20Schema } from './tg20.js';
import { v21Install, v21Schema } from './v21.js';
import { v23Install } from './v23.js';
import { v22Install, v22Schema } from './v22.js';
import { v24Install, v24Schema } from './v24.js';
import { v25Install, v25Schema } from './v25.js';
import { v26Install, v26Schema } from './v26.js';
import { v27Install, v27Schema } from './v27.js';
import { v28Install, v28Schema } from './v28.js';
import { v29Install } from './v29.js';
import { v30Install, v30Schema } from './v30.js';
import { v31Install, v31Schema } from './v31.js';
import { v32Install, v32Schema } from './v32.js';
import { v33Install, v33Schema } from './v33.js';
import { v34Install } from './v34.js';
import { v36Install, v36Schema } from './v36.js';
import { v37Install, v37Schema } from './v37.js';
import { otaInstall, otaSchema } from './ota.js';
import { uiInstall, uiSchema } from './ui.js';
import { omInstall, omSchema } from './ombor.js';
import { rid, code, sha, same, pw, day, str, int, gToken } from './util.js';
const { Game, minPacks } = globalThis.E108, B = globalThis.BOT108, C = globalThis.CAT;
const DAY = 864e5, E = e => { throw { err: e }; };
/* Push matnlari: [uz, ru, en, ko, de] */
const LN = ['uz', 'ru', 'en', 'ko', 'de'], PX = { inv: ['{n} sizni oʻyinga chaqiryapti', '{n} зовёт вас в игру', '{n} invites you to play', '{n}님이 게임에 초대했습니다', '{n} lädt dich zum Spiel ein'], req: ['{n} doʻst boʻlmoqchi', '{n} хочет дружить', '{n} wants to be friends', '{n}님의 친구 요청', '{n} möchte befreundet sein'], ring: ['{n} qoʻngʻiroq qilyapti', '{n} звонит', '{n} is calling', '{n} 전화', '{n} ruft an'], match: ['Turnirda oʻyiningiz boshlandi: {n}', 'Ваш матч начался: {n}', 'Your match has started: {n}', '경기가 시작되었습니다: {n}', 'Dein Spiel beginnt: {n}'], gift: ['{n} sizga sovgʻa yubordi', '{n} отправил вам подарок', '{n} sent you a gift', '{n}님이 선물을 보냈습니다', '{n} hat dir etwas geschenkt'], file: ['Fayl yubordi', 'Отправил файл', 'Sent a file', '파일을 보냈습니다', 'Hat eine Datei gesendet'], reply: ['Murojaatingizga javob keldi', 'Ответ на ваше обращение', 'Reply to your message', '문의 답변이 도착했습니다', 'Antwort auf deine Nachricht'] };
const PU = `(SELECT uid FROM push UNION SELECT uid FROM tg WHERE chat=1 AND ntf=1 AND uid<>'')`;   // bildirishnoma oladiganlar
const PERMS = ['users', 'money', 'chat', 'news', 'tours', 'shop', 'stats'];
export class Hub extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env); this.env0 = env; this.env = { ...env }; this.q = (s, ...a) => ctx.storage.sql.exec(s, ...a).toArray(); this.one = (s, ...a) => this.q(s, ...a)[0];
    this.rate = new Map(); this.rooms = new Map();
    ctx.blockConcurrencyWhile(async () => {
      ctx.storage.sql.exec(`
      CREATE TABLE IF NOT EXISTS users(id TEXT PRIMARY KEY, nick TEXT, user TEXT UNIQUE, gender TEXT DEFAULT '', age INT DEFAULT 0, region TEXT DEFAULT '', av TEXT DEFAULT '10', frame TEXT DEFAULT '', bit INT DEFAULT 10000, star INT DEFAULT 0, vip INT DEFAULT 0, rk INT DEFAULT 0, rkt INT DEFAULT 0, ball INT DEFAULT 0, games INT DEFAULT 0, wins INT DEFAULT 0, streak INT DEFAULT 0, best INT DEFAULT 0, qs INT DEFAULT 0, ms INT DEFAULT 0, adj INT, ref TEXT, refn INT DEFAULT 0, gid TEXT UNIQUE, created INT, seen INT, ban INT DEFAULT 0, mute INT DEFAULT 0, inv TEXT DEFAULT '[]', d TEXT DEFAULT '{}', prem INT DEFAULT 0, emo TEXT DEFAULT '', lang TEXT DEFAULT 'uz');
      CREATE TABLE IF NOT EXISTS push(tok TEXT PRIMARY KEY, uid TEXT, t INT); CREATE INDEX IF NOT EXISTS p1 ON push(uid);
      CREATE TABLE IF NOT EXISTS pq(id INTEGER PRIMARY KEY AUTOINCREMENT, uid TEXT, title TEXT, body TEXT, go TEXT);
      CREATE INDEX IF NOT EXISTS u1 ON users(nick COLLATE NOCASE); CREATE INDEX IF NOT EXISTS u2 ON users(seen);
      CREATE TABLE IF NOT EXISTS tokens(h TEXT PRIMARY KEY, uid TEXT, t INT); CREATE INDEX IF NOT EXISTS t1 ON tokens(uid);
      CREATE TABLE IF NOT EXISTS days(uid TEXT, day TEXT, games INT DEFAULT 0, wins INT DEFAULT 0, ball INT DEFAULT 0, ms INT DEFAULT 0, money INT DEFAULT 0, buy INT DEFAULT 0, PRIMARY KEY(uid, day)); CREATE INDEX IF NOT EXISTS d1 ON days(day);
      CREATE TABLE IF NOT EXISTS friends(a TEXT, b TEXT, st INT, PRIMARY KEY(a, b)); CREATE INDEX IF NOT EXISTS f1 ON friends(b);
      CREATE TABLE IF NOT EXISTS blocks(a TEXT, b TEXT, PRIMARY KEY(a, b));
      CREATE TABLE IF NOT EXISTS chats(id TEXT PRIMARY KEY, k TEXT, name TEXT, open INT, owner TEXT, t INT, code TEXT);
      CREATE TABLE IF NOT EXISTS mem(chat TEXT, uid TEXT, role INT DEFAULT 0, seen INT DEFAULT 0, PRIMARY KEY(chat, uid)); CREATE INDEX IF NOT EXISTS m1 ON mem(uid);
      CREATE TABLE IF NOT EXISTS msgs(id INTEGER PRIMARY KEY AUTOINCREMENT, chat TEXT, uid TEXT, k TEXT, x TEXT, m TEXT, t INT, del INT DEFAULT 0); CREATE INDEX IF NOT EXISTS ms1 ON msgs(chat, id);
      CREATE TABLE IF NOT EXISTS media(id TEXT, part INT, type TEXT, name TEXT, size INT, uid TEXT, keep INT DEFAULT 0, t INT, data BLOB, PRIMARY KEY(id, part));
      CREATE TABLE IF NOT EXISTS tours(id TEXT PRIMARY KEY, j TEXT, st TEXT, t INT);
      CREATE TABLE IF NOT EXISTS buys(token TEXT PRIMARY KEY, uid TEXT, sku TEXT, ord TEXT, t INT, st TEXT, ex INT DEFAULT 0);
      CREATE TABLE IF NOT EXISTS led(id INTEGER PRIMARY KEY AUTOINCREMENT, uid TEXT, bit INT, star INT, why TEXT, by TEXT, t INT); CREATE INDEX IF NOT EXISTS l1 ON led(uid, id);
      CREATE TABLE IF NOT EXISTS news(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, body TEXT, img TEXT, t INT);
      CREATE TABLE IF NOT EXISTS app(id INTEGER PRIMARY KEY AUTOINCREMENT, uid TEXT, x TEXT, t INT, reply TEXT, st INT DEFAULT 0);
      CREATE TABLE IF NOT EXISTS rep(id INTEGER PRIMARY KEY AUTOINCREMENT, by TEXT, uid TEXT, msg INT, why TEXT, t INT, st INT DEFAULT 0);
      CREATE TABLE IF NOT EXISTS staff(login TEXT PRIMARY KEY, h TEXT, salt TEXT, perms TEXT, t INT, off INT DEFAULT 0);
      CREATE TABLE IF NOT EXISTS sess(h TEXT PRIMARY KEY, login TEXT, t INT);
      CREATE TABLE IF NOT EXISTS audit(id INTEGER PRIMARY KEY AUTOINCREMENT, who TEXT, act TEXT, x TEXT, t INT);
      CREATE TABLE IF NOT EXISTS kv(k TEXT PRIMARY KEY, v TEXT);`);
      for (const x of ["users ADD COLUMN mis INT DEFAULT 0", "users ADD COLUMN lim TEXT DEFAULT '{}'", 'msgs ADD COLUMN ex INT DEFAULT 0', "msgs ADD COLUMN re TEXT DEFAULT ''", "rep ADD COLUMN med TEXT DEFAULT ''", "rep ADD COLUMN ctx TEXT DEFAULT ''", 'users ADD COLUMN refp INT DEFAULT 0', 'users ADD COLUMN avn INT DEFAULT 0', 'users ADD COLUMN refj INT DEFAULT 0', 'users ADD COLUMN avx INT DEFAULT 0', 'users ADD COLUMN avp TEXT']) try { ctx.storage.sql.exec('ALTER TABLE ' + x); } catch { }
      ctx.storage.sql.exec('CREATE TABLE IF NOT EXISTS warns(id INTEGER PRIMARY KEY AUTOINCREMENT, uid TEXT, x TEXT, by TEXT, t INT, seen INT DEFAULT 0); CREATE INDEX IF NOT EXISTS ms2 ON msgs(ex) WHERE ex>0;');
      schema(ctx.storage.sql); tgSchema(ctx.storage.sql); v15Schema(ctx.storage.sql); v16Schema(ctx.storage.sql); tggSchema(ctx.storage.sql); v17Schema(ctx.storage.sql); v20Schema(ctx.storage.sql); v21Schema(ctx.storage.sql); v22Schema(ctx.storage.sql); v25Schema(ctx.storage.sql); otaSchema(ctx.storage.sql); uiSchema(ctx.storage.sql); tg20Schema(ctx.storage.sql); omSchema(ctx.storage.sql); v24Schema(ctx.storage.sql); v26Schema(ctx.storage.sql); v27Schema(ctx.storage.sql); v28Schema(ctx.storage.sql); v30Schema(ctx.storage.sql); v31Schema(ctx.storage.sql); v32Schema(ctx.storage.sql); v36Schema(ctx.storage.sql); v37Schema(ctx.storage.sql); v33Schema(ctx.storage.sql); const cl = this.kv('calls', []); if (cl.length) this.calls = new Map(cl.map(([c, s]) => [c, new Set(s)]));
      const r = await ctx.storage.get('rooms'); if (r) this.rooms = new Map(r); await this.ulLoad().catch(e => console.error('ulanish', String(e?.message || e).slice(0, 120)));
      if (!await ctx.storage.getAlarm()) await ctx.storage.setAlarm(Date.now() + 6 * 36e5); this.callBoot();
    });
  }
  kv(k, d) { const r = this.one('SELECT v FROM kv WHERE k=?', k); return r ? JSON.parse(r.v) : d; }
  setkv(k, v) { this.q('INSERT INTO kv VALUES(?,?) ON CONFLICT(k) DO UPDATE SET v=excluded.v', k, JSON.stringify(v)); }
  limit(k, n, ms) { const t = Date.now(); let a = this.rate.get(k); if (!a || a.t < t) { if (this.rate.size > 20000) this.rate.clear(); a = { n: 0, t: t + ms }; this.rate.set(k, a); } if (++a.n > n) E('slow'); }
  async alarm() {
    const t = Date.now(); if (this.one('SELECT 1 x FROM pq LIMIT 1')) await this.drain(); if (this.tok && day() !== this.kv('admday', '')) { this.setkv('admday', day()); try { this.admDaily(); } catch (e) { } }
    this.purge(); this.q("UPDATE users SET av=COALESCE(avp,'104'),avx=0 WHERE avx>0 AND avx<?", t); await this.omTick().catch(e => console.error('ombor', String(e?.err || e?.message || e).slice(0, 200))); const tx = Math.min(this.uiTick(), this.exTours(), this.cTick(), await this.tgRemind().catch(() => t + 36e5)); if (t - this.kv('clean', 0) > 6 * 36e5) { this.setkv('clean', t); this.q('DELETE FROM media WHERE keep=0 AND t<?', t - 30 * DAY); this.q("DELETE FROM media WHERE uid='dalil' AND t<?", t - 180 * DAY); this.q('DELETE FROM rep WHERE t<?', t - 180 * DAY); this.q('DELETE FROM sess WHERE t<?', t - SESS); this.q("DELETE FROM tours WHERE t<? AND st='done'", t - 14 * DAY); await this.playSync().catch(e => console.error('play', e)); await this.tgUp().catch(e => console.error('tg', e)); this.q('DELETE FROM tgc WHERE t<?', t - 36e5); }
    await this.ctx.storage.setAlarm(t + (this.one('SELECT 1 x FROM pq LIMIT 1') ? 1500 : Math.max(1000, Math.min(6 * 36e5, tx - t))));
  }
  /* muddati oʻtgan turnirlar: pul qaytadi */
  fullT(t) { if (t.v === 2 && t.st === 'lobby' && t.pl.length >= t.max && (!t.ex || t.ex > Date.now())) this.tourStart(t); }
  exTours() { for (const x of this.q("SELECT j FROM tours WHERE st='lobby'")) this.fullT(JSON.parse(x.j)); let n = Infinity; const T = Date.now(); for (const r of this.q("SELECT j FROM tours WHERE st='lobby'")) { const t = JSON.parse(r.j); if (!t.ex) continue; if (t.ex <= T) this.refund(t); else n = Math.min(n, t.ex); } return n === Infinity ? T + 6 * 36e5 : n; }
  wake(at) { this.ctx.waitUntil((async () => { const al = await this.ctx.storage.getAlarm(); if (!al || al > at) await this.ctx.storage.setAlarm(at); })()); }
  purge() { for (const m of this.q('SELECT id,m FROM msgs WHERE ex>0 AND ex<? LIMIT 200', Date.now())) { if (m.m) this.q('DELETE FROM media WHERE id=? AND keep=0', JSON.parse(m.m).id); this.q('DELETE FROM msgs WHERE id=?', m.id); } }
  eco() { return { ...C.ECO, ...(this.conf().eco || {}) }; }
  /* ---- push-bildirishnoma (Firebase) ---- */
  async fcm(rows) {                              // rows: {tok,title,body,go,hi}
    if (!this.env.FCM_SA || !rows.length) return; const sa = JSON.parse(this.env.FCM_SA), k = await gToken(sa, 'firebase.messaging', this.env);
    await Promise.all(rows.map(async m => { const message = m.data ? { token: m.tok, data: m.data, android: { priority: 'HIGH', ttl: m.ttl } } : { token: m.tok, notification: { title: m.title, body: m.body }, data: { go: m.go || '', ...(m.c ? { c: String(m.c) } : {}) }, android: { priority: 'HIGH', ttl: m.hi ? '40s' : '86400s', notification: { channel_id: m.hi ? 'call' : 'go108', tag: m.go || undefined } } }; const r = await fetch(`${this.env.G_FCM || 'https://fcm.googleapis.com'}/v1/projects/${sa.project_id}/messages:send`, { method: 'POST', headers: { authorization: 'Bearer ' + k, 'content-type': 'application/json' }, body: JSON.stringify({ message }) }); this.campAdd(m.c, r.ok ? 'ok' : 'bad'); if (r.status === 404 || r.status === 400) { const b = await r.text(); if (/UNREGISTERED|registration token/i.test(b)) this.q('DELETE FROM push WHERE tok=?', m.tok); } }));
  }
  push(uid, key, name, go, body) {                   // faqat ilovasi yopiq odamga. Qoʻngʻiroq: v34.js, callPush
    if (!this.pushOn || this.online(uid)) return; const T = this.env.FCM_SA ? this.q('SELECT tok FROM push WHERE uid=?', uid) : [], l = Math.max(0, LN.indexOf(this.user(uid)?.lang)), hi = key === 'ring' || key === 'inv' || key === 'match';
    const title = key ? PX[key][l].replace('{n}', name) : name, x = body ? (PX[body]?.[l] || body) : ''; if (!T.length) return void this.ctx.waitUntil(this.tgNote(uid, title, x, go || '', hi).catch(e => console.error('tg', e))); this.ctx.waitUntil(this.fcm(T.map(y => ({ tok: y.tok, title, body: x || '108 (101) Card club', go, hi }))).catch(e => console.error('fcm', e)));
  }
  async drain() { const L = this.q('SELECT * FROM pq ORDER BY id LIMIT 40'), out = [], tn = []; for (const m of L) if (!this.env.FCM_SA || !this.one('SELECT 1 x FROM push WHERE uid=?', m.uid)) { if (!this.online(m.uid)) { tn.push(this.tgNote(m.uid, m.title, m.body, m.go || '')); this.campAdd(m.c, 'tg'); } } else for (const x of this.q('SELECT tok FROM push WHERE uid=?', m.uid)) out.push({ tok: x.tok, title: m.title, body: m.body, go: m.go, c: m.c }); if (L.length) this.q('DELETE FROM pq WHERE id<=?', L.at(-1).id); await Promise.all([this.fcm(out.slice(0, 45)), ...tn]).catch(e => console.error('push', e)); }
  async blast(title, body, go) { this.q(`INSERT INTO pq(uid,title,body,go) SELECT DISTINCT uid,?,?,? FROM ${PU}`, title, body, go); await this.ctx.storage.setAlarm(Date.now() + 500); }
  /* ---- Google Play: obunani yangilash, qaytarilgan xaridni ayirish ---- */
  async play(path) { const k = await gToken(JSON.parse(this.env.PLAY_SA), 'androidpublisher', this.env), r = await fetch(`${this.env.G_PLAY || 'https://androidpublisher.googleapis.com'}/androidpublisher/v3/applications/${this.env.ANDROID_PACKAGE}/purchases/${path}`, { headers: { authorization: 'Bearer ' + k } }); if (!r.ok) throw Error('play ' + r.status); return r.json(); }
  async playSync() {
    if (!this.env.PLAY_SA) return; const now = Date.now();
    for (const b of this.q("SELECT * FROM buys WHERE sku='vip_month' AND ex>? AND ex<? LIMIT 20", now - 40 * DAY, now + DAY)) { const r = await this.play('subscriptionsv2/tokens/' + encodeURIComponent(b.token)).catch(() => null), ex = Date.parse(r?.lineItems?.[0]?.expiryTime); if (ex && ex !== b.ex) { this.q('UPDATE buys SET ex=? WHERE token=?', ex, b.token); if (ex > now) this.q('UPDATE users SET vip=MAX(vip,?) WHERE id=?', ex, b.uid); } }
    const v = await this.play('voidedpurchases?type=1&maxResults=200&startTime=' + (now - 29 * DAY)).catch(() => null); let n = 0;
    for (const x of v?.voidedPurchases || []) { const b = this.one("SELECT * FROM buys WHERE token=? AND st='ok'", x.purchaseToken); if (!b) continue; n++; this.q("UPDATE buys SET st='qaytgan' WHERE token=?", b.token); const p = C.SKU[b.sku]; if (p.vip) this.q('UPDATE users SET vip=0 WHERE id=?', b.uid); else this.money(b.uid, 0, -p.s, 'xarid qaytarildi ' + b.sku); this.log('Google Play', 'xarid qaytdi', { id: b.uid, sku: b.sku }); } return n;
  }

  /* ---- hisob ---- */
  user(id) { return this.one('SELECT * FROM users WHERE id=?', id); }
  pub(u, full) { const r = { id: u.id, nick: u.nick, user: u.user, av: u.av, frame: u.frame, gender: u.gender, region: u.region, ball: u.ball, games: u.games, wins: u.wins, wp: u.adj ?? (u.games ? Math.round(u.wins / u.games * 100) : 0), wpx: u.adj !== null, prem: !!u.prem, emo: u.prem ? u.emo : '', rank: C.rankOf(u.ball, u.rk, u.rkt, Date.now()), vip: u.vip > Date.now(), bit: u.bit, star: u.star, mis: u.mis || 0, hl: u.hlp > Date.now(), on: this.online(u.id), seen: u.seen }; if (full) Object.assign(r, { age: u.age, vipT: u.vip, rkt: u.rkt, streak: u.streak, best: u.best, qs: u.qs, ms: u.ms, refn: u.refn, avl: Math.max(0, 1 + (u.refj || 0) - (u.avn || 0)), avx: u.avx || 0, callw: JSON.parse(u.d || '{}').callw || 0, inv: JSON.parse(u.inv), mute: u.mute, hlp: u.hlp, hpk: this.peek(u), cfg: this.ucfg(u), lim: JSON.parse(u.lim || '{}'), google: !!u.gid, tg: (g => g ? { chat: g.chat, ntf: g.ntf } : null)(this.tgOf(u.id)), daily: this.daily(u) }); return r; }
  online(id) { return this.ctx.getWebSockets(id).some(w => w.readyState === 1); }
  daily(u) { const d = JSON.parse(u.d), t = day(); return { can: d.day !== t, n: d.day === day(Date.now() - DAY) || d.day === t ? d.n || 0 : 0, box: Math.max(0, (d.box || 0) + 4 * 36e5 - Date.now()), task: d.td === t ? d.task || {} : {}, got: d.td === t ? d.got || [] : [] }; }
  money(uid, bit, star, why, by = '') { this.q('UPDATE users SET bit=MAX(0,bit+?), star=MAX(0,star+?) WHERE id=?', bit, star, uid); this.q('INSERT INTO led(uid,bit,star,why,by,t) VALUES(?,?,?,?,?,?)', uid, bit, star, why, by, Date.now()); }
  async auth(b, ip) {
    try {
      this.limit('auth' + ip, 200, 6e5); const now = Date.now(); let u, gid = null, gem = '', tg = null;
      if (b.google) { if (!this.env.GOOGLE_CLIENT_ID) E('nogoogle'); const r = await fetch((this.env.G_INFO || 'https://oauth2.googleapis.com/tokeninfo') + '?id_token=' + encodeURIComponent(b.google)), g = await r.json(); if (!r.ok || g.aud !== this.env.GOOGLE_CLIENT_ID || +g.exp * 1000 < now) E('google'); gid = g.sub; gem = str(g.email, 80); u = this.one('SELECT * FROM users WHERE gid=?', gid); if (u && b.token && !b.sw) { const o = this.one('SELECT uid FROM tokens WHERE h=?', await sha(b.token)), z = o && o.uid !== u.id && this.user(o.uid); if (z && !z.gid && !this.tgOf(z.id) && (z.games || z.star)) return { err: 'gother', nick: u.nick, bit: u.bit, star: u.star }; } }
      if (b.info) return { ok: 1, tg: this.tok ? this.kv('tgbot', null)?.u || '' : '' };
      if (b.tgc === 'new') { this.limit('tgc' + ip, 20, 6e5); const r = this.tgCode('login', ''); return { ok: 1, key: r.key, n: r.n, u: r.u }; }
      if (b.tgc || b.hand) { u = this.tgClaim(b.tgc || b.hand); if (!u) E('eski'); }
      else if (b.tg) { const B0 = await this.bot(str(b.b, 20)); if (!B0) E('tg'); tg = await B0.tgCheck(b.tg); const r = B0.tgSeen(tg, tg.pm), k = b.token ? await sha(b.token) : ''; u = r.uid && this.user(r.uid); if (u && u.ban > now) E('ban'); if (u && k && this.one('SELECT uid FROM tokens WHERE h=?', k)?.uid === u.id) return { ok: 1, token: b.token, me: this.pub(u, true) }; if (!u && !b.adult) E('new'); b.token = ''; b.nick ||= tg.nick; if (b.tg && !u) { const z = B0.tgSeen(tg); if (z.uid) u = this.user(z.uid); } }
      if (!u && b.token) { const t = this.one('SELECT uid FROM tokens WHERE h=?', await sha(b.token)); if (t) { u = this.user(t.uid); if (u && gid && !u.gid) this.q('UPDATE users SET gid=? WHERE id=?', gid, u.id); if (u && u.ban > now) E('ban'); if (u && !gid) return { ok: 1, token: b.token, me: this.pub(u, true) }; } }
      if (!u) {
        this.limit('new' + ip, 60, 36e5); const nick = str(b.nick, 20); if (!nick || !b.adult) E('nick'); let id; do id = String(1e7 + Math.floor(Math.random() * 9e7)); while (this.user(id));
        const ref = b.ref && this.user(String(b.ref)) ? String(b.ref) : null;
        this.q('INSERT INTO users(id,nick,user,gender,age,region,av,gid,ref,created,seen,bit) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)', id, nick, 'u' + id, ['m', 'f'].includes(b.gender) ? b.gender : '', int(b.age, 0, 120, 0), str(b.region, 30), C.avFree(b.av) ? String(b.av) : '10', gid, ref, now, now, this.eco().start); u = this.user(id); if (tg) { this.tgBind(tg.id, id); this.q('UPDATE users SET lang=? WHERE id=?', LN.includes(b.lang) ? b.lang : 'uz', id); } if (ref) this.referred(ref, u);
      }
      if (u.ban > now) E('ban'); if (gid) this.q('UPDATE users SET gem=? WHERE id=? AND gid=?', gem, u.id, gid); const token = rid(24); this.q('INSERT INTO tokens VALUES(?,?,?)', await sha(token), u.id, now); return { ok: 1, token, me: this.pub(this.user(u.id), true) };
    } catch (e) { if (e.err) return e; throw e; }
  }
  /* doʻst taklif havolasi orqali kirdi: bonus darrov, ikkalasi doʻst boʻladi */
  referred(ref, u) {
    const r = this.user(ref), T = day(), d = JSON.parse(r.d); if (d.td !== T) { d.td = T; d.task = {}; d.got = []; } const n = d.rn = d.rd === T ? (d.rn || 0) + 1 : 1; d.rd = T; d.task.inv = (d.task.inv || 0) + 1; this.q('UPDATE users SET d=?, refj=refj+1 WHERE id=?', JSON.stringify(d), r.id);
    for (const [a, b] of [[r.id, u.id], [u.id, r.id]]) this.q('INSERT INTO friends VALUES(?,?,1) ON CONFLICT(a,b) DO UPDATE SET st=1', a, b);
    if (n <= 20) { const g = (this.c20().ref ?? 10000); this.q('UPDATE users SET refn=refn+1 WHERE id=?', r.id); this.money(r.id, g, 0, 'taklif', u.id); this.send(r.id, { e: 'ref', bit: g, nick: u.nick }); } this.q('UPDATE users SET refp=1 WHERE id=?', u.id); this.send(r.id, { e: 'me', me: this.pub(this.user(r.id), true) });
  }
  async who(k) { if (!k) return null; const t = this.one('SELECT uid FROM tokens WHERE h=?', await sha(k)); const u = t && this.user(t.uid); return u && u.ban < Date.now() ? { ...this.pub(u), lim: JSON.parse(u.lim || '{}'), hl: u.hlp, pk: this.peek(u), hx: u.hx } : null; }
  muted(id) { return (this.user(id)?.mute || 0) > Date.now(); }

  async fetch(req) {
    const u = new URL(req.url);
    if (u.pathname.startsWith('/m/')) {
      const p = this.q('SELECT type,name,size,data FROM media WHERE id=? ORDER BY part', u.pathname.slice(3)); if (!p.length) return new Response('yoʻq', { status: 404 });
      const n = p.reduce((a, x) => a + x.data.byteLength, 0), o = new Uint8Array(n); let k = 0; for (const x of p) { o.set(new Uint8Array(x.data), k); k += x.data.byteLength; }
      const safe = /^(image\/(jpeg|png|gif|webp)|video\/(mp4|webm)|audio\/(mpeg|mp4|webm|ogg|wav))$/.test(p[0].type), h = { 'content-type': safe ? p[0].type : 'application/octet-stream', 'cache-control': 'public,max-age=2592000,immutable', 'x-content-type-options': 'nosniff', 'access-control-allow-origin': '*', 'accept-ranges': 'bytes', 'content-security-policy': "default-src 'none'" };
      if (!safe) h['content-disposition'] = `attachment; filename*=UTF-8''${encodeURIComponent(p[0].name)}`;
      const r = /^bytes=(\d+)-(\d*)$/.exec(req.headers.get('range') || ''); if (r) { const a = +r[1], b = Math.min(n - 1, r[2] ? +r[2] : n - 1); if (a <= b) return new Response(o.slice(a, b + 1), { status: 206, headers: { ...h, 'content-range': `bytes ${a}-${b}/${n}` } }); }
      return new Response(o, { headers: h });
    }
    if (u.pathname === '/api/store') return this.omFetch(req, u);
    if (u.pathname === '/api/vxstt') return this.vxStt(req);
    if (u.pathname === '/api/stt' || u.pathname === '/api/korish') return this.robHttp(req, u.pathname.slice(5));
    if (u.pathname === '/api/media') {
      const cors = { 'access-control-allow-origin': '*', 'content-type': 'application/json' }, J = (o, s = 200) => new Response(JSON.stringify(o), { status: s, headers: cors }), tok = (req.headers.get('authorization') || '').replace('Bearer ', '');
      const w = await this.who(tok), st = w ? null : await this.sessOf(tok); if (!w && !st) return J({ err: 'auth' }, 401); if (st && (st.ro || st.off)) return J({ err: 'ruxsat' }, 403); try { this.limit('med' + (w?.id || st.login), 40, 6e5); } catch { return J({ err: 'slow' }, 429); }
      if (w && this.muted(w.id)) return J({ err: 'mute' }, 403); const b = await req.arrayBuffer(); if (!b.byteLength || b.byteLength > (st ? 4e7 : 8e6)) return J({ err: 'big' }, 413);
      if (w && this.one('SELECT COALESCE(SUM(LENGTH(data)),0) s FROM media WHERE uid=? AND t>?', w.id, Date.now() - DAY).s > 6e7) return J({ err: 'quota' }, 413);
      const id = rid(12), type = str(req.headers.get('content-type'), 60).split(';')[0]; let nm = 'fayl'; try { nm = str(decodeURIComponent(req.headers.get('x-name') || 'fayl'), 80); } catch { }
      for (let i = 0, k = 0; i < b.byteLength; i += 1e6, k++) this.q('INSERT INTO media(id,part,type,name,size,uid,keep,t,data) VALUES(?,?,?,?,?,?,?,?,?)', id, k, type, nm, b.byteLength, w?.id || 'admin', w ? 0 : 1, Date.now(), b.slice(i, i + 1e6));
      return J({ ok: 1, id, type, name: nm, size: b.byteLength });
    }
    if (req.headers.get('upgrade') !== 'websocket') return new Response('ws', { status: 426 });
    const w = await this.who(u.searchParams.get('k')), [c, s] = Object.values(new WebSocketPair());
    if (!w) { s.accept(); s.send('{"e":"bye","r":"auth"}'); s.close(4003, 'auth'); return new Response(null, { status: 101, webSocket: c }); }
    const was = this.online(w.id); this.ctx.acceptWebSocket(s, [w.id]); s.serializeAttachment({ uid: w.id }); this.q('UPDATE users SET seen=? WHERE id=?', Date.now(), w.id); this.visit(w.id); try { this.platIn(w.id, u.searchParams.get('p') || '', req.headers.get('user-agent')); } catch (e) { console.error('platforma', e); }
    s.send(JSON.stringify({ e: 'hi', req: this.q('SELECT u.* FROM friends f JOIN users u ON u.id=f.a WHERE f.b=? AND f.st=0 LIMIT 20', w.id).map(x => this.pub(x)), sup: this.one("SELECT COUNT(*) n FROM sup WHERE uid=? AND adm<>'' AND seen=0", w.id).n, me: this.pub(this.user(w.id), true), conf: this.cconf(w.id), unread: this.unread(w.id), warns: this.q('SELECT id,x,t FROM warns WHERE uid=? AND seen=0', w.id) })); this.callHi(w.id, s); if (!was) this.presence(w.id, true);
    return new Response(null, { status: 101, webSocket: c });
  }
  cconf(uid) { return { ...this.conf(), eco: this.eco(), sfu: !!this.env.SFU_APP_ID, yt: !!this.env.YT_KEY, push: !!this.env.FCM_SA, tg: this.tok ? this.tgInfo(uid) : null, tgpr: this.tok && !this.conf().tgoff ? this.tgPrice() : null }; }
  conf() { return this.kv('conf', { min: 0, last: 0, note: '', shop: {}, off: [], eco: {}, stop: '' }); }
  presence(id, on) { const u = this.user(id); for (const f of this.friends(id)) this.send(f, { e: 'on', id, on, nick: u?.nick }); }
  friends(id) { return this.q('SELECT b FROM friends WHERE a=? AND st=1', id).map(x => x.b); }
  send(uid, o) { const x = JSON.stringify(o); let n = 0; for (const w of this.ctx.getWebSockets(uid)) try { w.send(x); n++; } catch { } return n; }
  unread(id) { return this.one('SELECT COUNT(*) n FROM mem m JOIN msgs x ON x.chat=m.chat AND x.id>m.seen AND x.uid<>m.uid WHERE m.uid=?', id).n + this.one('SELECT COUNT(*) n FROM friends WHERE b=? AND st=0', id).n; }
  async webSocketClose(w) { const a = w.deserializeAttachment(); if (a && !this.ctx.getWebSockets(a.uid).some(o => o !== w && o.readyState === 1)) { this.q('UPDATE users SET seen=? WHERE id=?', Date.now(), a.uid); this.presence(a.uid, false); this.callLost(a.uid); } }
  async webSocketError(w) { return this.webSocketClose(w); }
  async webSocketMessage(w, m) {
    const a = w.deserializeAttachment(); if (!a || typeof m !== 'string' || m.length > 40000) return; if (m === 'p') return w.send('{"e":"p"}'); let d; try { d = JSON.parse(m); } catch { return; }
    let r; try { d.m === 'rtc' ? this.limit('rt' + a.uid, 6000, 6e4) : this.limit('ws' + a.uid, 240, 6e4); const u = this.user(a.uid); if (!u || u.ban > Date.now()) { w.close(4003, 'ban'); return; } const f = Object.hasOwn(API, d.m) && API[d.m]; if (!f) E('yoʻq'); r = await f.call(this, u, d) || {}; r.ok = 1; } catch (e) { if (!e.err) console.error(d.m, e.stack || e); r = { err: e.err || 'server', ...(e.n ? { n: e.n } : {}) }; }
    try { w.send(JSON.stringify({ r: d.r, ...r })); } catch { }
  }

  /* ---- xona va natija (Table chaqiradi) ---- */
  async room(id, o) { if (o) this.rooms.set(id, { ...o, t: Date.now() }); else this.rooms.delete(id); for (const [k, r] of this.rooms) if (Date.now() - r.t > (r.long ? 40 * DAY : 3 * 36e5)) this.rooms.delete(k); await this.ctx.storage.put('rooms', [...this.rooms]); }
  charge(tid, stake, cur, uids) { const f = cur === 's' ? 'star' : 'bit', bad = uids.filter(x => (this.user(x)?.[f] ?? 0) < stake); if (bad.length) return bad; for (const x of uids) this.money(x, cur === 's' ? 0 : -stake, cur === 's' ? -stake : 0, 'tikish', tid); return []; }
  giveback(tid, stake, cur, uids) { for (const x of uids) this.money(x, cur === 's' ? 0 : stake, cur === 's' ? stake : 0, 'stol yopildi', tid); }
  chatOk(uid, st) { const u = this.user(uid); if (!u || u.mute > Date.now()) return false; return !st || C.stOk(st) && C.stOwn(st, JSON.parse(u.inv)); }
  react(uid, to, a, id) { try { const u = this.user(uid); if (!u || u.mute > Date.now()) E('mute'); if (a === 'gift') { if (!to) E('kimga'); API.buy.call(this, u, { id, to }); this.send(uid, { e: 'me', me: this.pub(this.user(uid), true) }); return { ok: 1 }; } if (!C.RX.some(x => x[0] === id)) E('yoʻq'); if (u.bit < C.RXP) E('money'); this.money(uid, -C.RXP, 0, 'reaksiya'); this.send(uid, { e: 'me', me: this.pub(this.user(uid), true) }); return { ok: 1 }; } catch (e) { if (e.err) return e; throw e; } }
  treport(by, uid, why, med, ctx) { try { this.limit('rep' + by, 20, 36e5); } catch { return; } this.evid(by, uid, 0, why, med, ctx); }
  evid(by, uid, msg, why, med, ctx) { if (med) { const m = this.one('SELECT id FROM media WHERE id=? AND uid=? AND part=0', med, by); if (m) this.q("UPDATE media SET keep=1,uid='dalil' WHERE id=?", med); else med = ''; } this.q('INSERT INTO rep(by,uid,msg,why,t,med,ctx) VALUES(?,?,?,?,?,?,?)', by, uid, msg, why, Date.now(), med || '', ctx ? JSON.stringify(ctx).slice(0, 12000) : ''); this.admDM('⚠️ Yangi shikoyat: ' + (why ? String(why).slice(0, 80) : '-'), 'reps', 'rep'); }
  finish(f) {
    const pay = {}, now = Date.now(), td = day();
    for (const x of f.res) {
      const u = this.user(x.uid); if (!u) continue; const real = f.n - f.bots, p = x.w ? (f.stake ? f.each : f.tour || f.mis ? 0 : Math.round((z => z.free * z.mul)(this.ecoU(x.uid)))) : 0, star = f.stake && f.cur === 's'; pay[x.uid] = p;
      const ball = x.w ? Math.round((10 + 5 * Math.min(18, f.units - 2)) * (real > 1 ? 1 : .5)) : 1, st = x.w ? u.streak + 1 : 0;
      this.q('UPDATE users SET games=games+1,wins=wins+?,ball=ball+?,streak=?,best=MAX(best,?),qs=qs+?,ms=ms+? WHERE id=?', x.w, ball, st, st, x.w ? x.qs : 0, f.ms, u.id); if (p) this.money(u.id, star ? 0 : p, star ? p : 0, 'yutuq', f.tid);
      this.q('INSERT INTO days(uid,day,games,wins,ball,ms,money) VALUES(?,?,1,?,?,?,?) ON CONFLICT(uid,day) DO UPDATE SET games=games+1,wins=wins+excluded.wins,ball=ball+excluded.ball,ms=ms+excluded.ms,money=money+excluded.money', u.id, td, x.w, ball, f.ms, star ? 0 : p - f.stake);
      const d = JSON.parse(u.d); if (d.td !== td) { d.td = td; d.task = {}; d.got = []; } d.task.play = (d.task.play || 0) + 1; if (x.w) d.task.win = (d.task.win || 0) + 1; if (f.n >= 4) d.task.big = (d.task.big || 0) + 1; this.q('UPDATE users SET d=? WHERE id=?', JSON.stringify(d), u.id);
      if (u.games + 1 === 3 && u.ref && !u.refp) { const r = this.user(u.ref); if (r) { const g = (this.c20().ref ?? 10000); this.q('UPDATE users SET refn=refn+1 WHERE id=?', r.id); this.money(r.id, g, 0, 'taklif', u.id); this.send(r.id, { e: 'ref', bit: g, nick: u.nick }); } }
      this.iqAdd(u.id, x.iq); if (f.mis) this.send(u.id, this.misGot(u, f.mis));
      this.send(u.id, { e: 'me', me: this.pub(this.user(u.id), true) });
    }
    this.cYear(f); if (f.tour?.c) this.cEnd(f.tour.c, f.res); else if (f.tour) f.tour.one ? this.tourOne(f.tour.id, f.rank) : this.tourWin(f.tour.id, f.tour.r, f.tour.k, f.unit); return pay;
  }

  /* ---- turnir ---- */
  tour(id) { const r = this.one('SELECT j FROM tours WHERE id=?', id); return r && JSON.parse(r.j); }
  saveT(t) { this.q('INSERT INTO tours VALUES(?,?,?,?) ON CONFLICT(id) DO UPDATE SET j=excluded.j, st=excluded.st', t.id, JSON.stringify(t), t.st, Date.now()); }
  tell(t, o) { for (const p of new Set([t.owner, ...t.pl.filter(x => x.id).map(x => x.id)])) this.send(p, { e: 'tour', id: t.id, ...o }); }
  tpay(t, uid, n, why) { t.cur === 's' ? this.money(uid, 0, n, why, t.id) : this.money(uid, n, 0, why, t.id); }
  paidT(t) { return t.pl.filter(p => p.id).length; }
  prizeT(t) { return t.v === 2 ? t.own + t.fee * this.paidT(t) : t.prize; }
  seeT(t, u, code) { return t.v !== 2 || t.vis === 'all' || t.owner === u.id || t.pl.some(p => p.id === u.id) || (t.vis === 'g' ? !!this.one('SELECT 1 x FROM mem WHERE chat=? AND uid=? AND role>=0', t.grp, u.id) : (!!code && code === t.code) || !!this.one('SELECT 1 x FROM friends WHERE a=? AND b=? AND st=1', t.owner, u.id)); }
  /* hamma bitta stolda */
  tourOne(id, rank) { const t = this.tour(id); if (!t || t.st !== 'play') return; t.rd[0][0].w = rank[0]; this.tourEnd(t, [rank[0], rank[1] ?? null, rank[2] ?? null]); }
  /* jamoalar: har kimga joy. tm – jamoa raqami */
  seatT(t, uid, want) {
    if (!t.team || t.v !== 2) return; const N = t.max / t.ts, cnt = k => t.pl.filter(p => p.tm === k).length; const w = Number.isInteger(want) && want >= 0 && want < N ? want : null, me = uid && t.pl.find(p => p.id === uid);
    if (me && w !== null && me.tm !== w) { if (cnt(w) < t.ts) me.tm = w; else { const b = t.pl.find(p => p.tm === w && p.bot); if (!b) E('full'); b.tm = me.tm; me.tm = w; } }
    for (const p of t.pl) if (!Number.isInteger(p.tm) || p.tm >= N) { let k = 0; while (k < N && cnt(k) >= t.ts) k++; p.tm = k; }
  }
  tourStart(t) {
    if (t.v === 2) t.prize = this.prizeT(t);
    if (t.form === 'one') {
      t.pl = globalThis.E108.shuffle(t.pl, Math.random); t.en = t.pl.map(p => [p]); t.st = 'play'; const T = code(12), n = t.pl.length; t.rd = [[{ all: 1, a: null, b: null, w: null, t: T }]]; this.saveT(t);
      const cfg = { n, ts: 1, team: 0, deal: t.deal, packs: Math.max(t.packs, minPacks(n, t.deal)), mode: t.mode, stake: 0, open: 0, cash: t.prize ? 1 : 0, name: t.name, rl: t.rl, eye: t.eye, tour: { id: t.id, one: 1 } };
      this.ctx.waitUntil(this.env.TABLE.get(this.env.TABLE.idFromName(T)).open(T, cfg, null, t.pl.map(p => this.seatOf(p))).catch(e => console.error('stol', e)));
      for (const p of t.pl) if (p.id) this.send(p.id, { e: 'match', t: T, name: t.name, rd: 1 }), this.push(p.id, 'match', t.name, 'j:' + T); return this.tell(t, {});
    }
    const ts = t.team ? t.ts : 1; if (t.v === 2 && t.team) { this.seatT(t); t.en = globalThis.E108.shuffle([...new Set(t.pl.map(p => p.tm))], Math.random).map(k => t.pl.filter(p => p.tm === k)); t.pl = t.en.flat(); t.st = 'play'; t.rd = []; return this.tourRound(t, t.en.map((_, i) => i)); }
    t.pl = globalThis.E108.shuffle(t.pl, Math.random); t.en = []; for (let i = 0; i + ts <= t.pl.length; i += ts) t.en.push(t.pl.slice(i, i + ts));
    t.st = 'play'; t.rd = []; this.tourRound(t, t.en.map((_, i) => i));
  }
  tourRound(t, alive) {
    const r = t.rd.length, ms = []; let size = 1; while (size < alive.length) size *= 2; const bye = r === 0 ? size - alive.length : 0; const a = alive.slice(), rest = a.splice(0, bye);
    for (const x of rest) ms.push({ a: x, b: null, w: x }); for (let i = 0; i < a.length; i += 2) ms.push({ a: a[i], b: a[i + 1] ?? null, w: a[i + 1] === undefined ? a[i] : null });
    t.rd.push(ms); this.saveT(t);
    ms.forEach((m, k) => { if (m.w !== null) return; const A = t.en[m.a], Bn = t.en[m.b];
      if ([...A, ...Bn].every(p => p.bot)) { m.w = this.simBots(A, Bn) ? m.b : m.a; return; }
      m.t = code(12); const seats = []; for (let i = 0; i < A.length; i++) seats.push(this.seatOf(A[i]), this.seatOf(Bn[i]));
      const cfg = { n: seats.length, ts: A.length, team: A.length > 1 ? 1 : 0, deal: t.deal, packs: Math.max(t.packs, minPacks(seats.length, t.deal)), mode: t.mode, stake: 0, open: 0, cash: t.prize ? 1 : 0, name: t.name, rl: t.rl, eye: t.eye, tour: { id: t.id, r, k } };
      this.ctx.waitUntil(this.env.TABLE.get(this.env.TABLE.idFromName(m.t)).open(m.t, cfg, null, seats).catch(e => console.error('stol', e)));
      for (const p of [...A, ...Bn]) if (p.id) this.send(p.id, { e: 'match', t: m.t, name: t.name, rd: r + 1 }), this.push(p.id, 'match', t.name, 'j:' + m.t);
    });
    this.saveT(t); this.tell(t, {}); this.tourNext(t);
  }
  seatOf(p) { const z = p.bot ? null : this.user(p.id); if (z) return { ...this.pub(z), lim: JSON.parse(z.lim || '{}'), hl: z.hlp, pk: this.peek(z), hx: z.hx }; return p.bot ? p : this.pub( { id: p.id, nick: '?', av: '0', games: 0, wins: 0, ball: 0, adj: null, rk: 0, rkt: 0, vip: 0, bit: 0, star: 0 }); }
  simBots(A, Bn) { const n = A.length * 2, g = new Game({ deal: 5, packs: minPacks(n, 5), teams: 2 }, Array(n).fill({})); g.ev = []; for (let k = 0; k < 3000 && g.phase === 'play'; k++) { const i = g.turn, p = (i % 2 ? Bn : A)[i >> 1]; B.step(g, i, Math.min(.69, p.pct / 100), 0, 1); g.ev = []; } return g.result ? g.result.unit : 0; }
  tourWin(id, r, k, unit) { const t = this.tour(id); if (!t || t.st !== 'play') return; const m = t.rd[r]?.[k]; if (!m || m.w !== null) return; m.w = unit ? m.b : m.a; this.saveT(t); this.tell(t, {}); this.tourNext(t); }
  tourNext(t) {
    const L = t.rd[t.rd.length - 1]; if (L.some(m => m.w === null)) return; const w = L.map(m => m.w); if (w.length > 1) return this.tourRound(t, w);
    const f = L[0], P = [f.w, f.a === f.w ? f.b : f.a], S = t.rd.length > 1 ? t.rd[t.rd.length - 2].map(m => m.b === null ? null : m.a === m.w ? m.b : m.a).filter(x => x !== null) : [];
    this.tourEnd(t, [P[0], P[1], S.length ? S.sort((x, y) => (this.lossDepth(t, y) - this.lossDepth(t, x)))[0] : null]);
  }
  tourEnd(t, place) {
    t.st = 'done'; t.place = place; t.won = []; const PZ = t.cur === 's' ? [100, 0, 0] : t.v === 2 ? ((t.en?.length || t.pl.length) < 4 ? [100, 0, 0] : [70, 30, 0]) : C.PRIZE;
    t.place.forEach((e, i) => { if (e === null || e === undefined) return; const each = Math.floor(t.prize * PZ[i] / 100 / t.en[e].length); t.won.push(each); for (const p of t.en[e]) if (p.id && each) { this.tpay(t, p.id, each, `turnir ${i + 1}-oʻrin`); this.send(p.id, { e: 'prize', cur: t.cur, bit: each, i: i + 1, name: t.name }); } });
    const real = t.pl.filter(p => p.id && p.id !== t.owner).length, o = this.user(t.owner); if (t.cur !== 's' && o && o.vip > Date.now() && real >= t.pl.length / 2 && t.prize) { t.org = Math.floor(t.prize * this.eco().org / 100); this.money(o.id, t.org, 0, 'turnir tashkilotchisi', t.id); this.send(o.id, { e: 'prize', bit: t.org, i: 0, name: t.name }); }
    this.saveT(t); this.tell(t, {});
  }
  lossDepth(t, e) { return t.en[e].some(p => p.id) ? 1 : 0; }
  tourPub(t, uid) { const nm = p => ({ id: p.id, name: p.bot ? p.name : this.user(p.id)?.nick || '?', av: p.bot ? p.av : this.user(p.id)?.av, bot: p.bot, pct: p.pct, tm: p.tm }); return { ...t, prize: t.st === 'lobby' ? this.prizeT(t) : t.prize, left: t.ex ? Math.max(0, t.ex - Date.now()) : 0, gname: t.grp ? this.one('SELECT name FROM chats WHERE id=?', t.grp)?.name : undefined, ownerAv: this.user(t.owner)?.av, code: t.owner === uid || (t.v === 2 && t.pl.some(p => p.id === uid)) ? t.code : undefined, locked: t.v !== 2 && !!t.code, ownerName: this.user(t.owner)?.nick, pl: t.pl.map(nm), en: t.en?.map(x => x.map(nm)), my: t.rd?.at(-1)?.find(m => m.t && m.w === null && (m.all ? t.pl.some(p => p.id === uid) : [m.a, m.b].some(e => t.en[e]?.some(p => p.id === uid))))?.t }; }

  /* ---- admin ---- */
  async sessOf(tok) {
    if (!tok) return null; const h = await sha(tok), s = this.one('SELECT * FROM sess WHERE h=?', h); if (!s || Date.now() - s.t > SESS) return null;
    /* egasi paroli Cloudflare da almashsa, hamma eski kirishlar yopiladi */
    if (s.login === 'egasi') { const p = (await sha('sess:' + (this.env.ADMIN_PASSWORD || ''))).slice(0, 16), o = this.kv('pwh', ''); if (o !== p) { this.setkv('pwh', p); if (o) { this.q("DELETE FROM sess WHERE login='egasi'"); return null; } } }
    if (Date.now() - s.t > DAY / 2) this.q('UPDATE sess SET t=? WHERE h=?', Date.now(), h); if (s.login === 'egasi') return { login: 'egasi', perms: PERMS, own: true }; const f = this.one('SELECT * FROM staff WHERE login=? AND off=0', s.login); return f ? { login: f.login, perms: JSON.parse(f.perms) } : null; }
  async admin(tok, d, ip) {
    try {
      if (d.m === 'login') {
        this.limit('adm' + ip, 6, 9e5); this.limit('admall', 60, 9e5); const l = str(d.login, 30).toLowerCase(), p = String(d.pass || ''); let ok = false;
        if (l === 'egasi') { const s = this.env.ADMIN_PASSWORD; if (!s || s.length < 8) E('noset'); ok = same(await sha(p), await sha(s)); } else { const f = this.one('SELECT * FROM staff WHERE login=? AND off=0', l); ok = f && same(await pw(p, f.salt), f.h); }
        if (!ok) E('parol'); const k = rid(24); if (l === 'egasi') { const p = (await sha('sess:' + this.env.ADMIN_PASSWORD)).slice(0, 16), o = this.kv('pwh', ''); if (o !== p) { if (o) this.q("DELETE FROM sess WHERE login='egasi'"); this.setkv('pwh', p); } } this.q('INSERT INTO sess(h,login,t,su) VALUES(?,?,?,?)', await sha(k), l, Date.now(), Date.now()); this.log(l, 'kirdi', ip); return { ok: 1, token: k };
      }
      const s = await this.sessOf(tok); if (!s) E('auth'); const f = Object.hasOwn(ADM, d.m) && ADM[d.m]; if (d.m === 'logout') { if (d.all) this.q('DELETE FROM sess WHERE login=? AND h<>?', s.login, await sha(tok)); else this.q('DELETE FROM sess WHERE h=?', await sha(tok)); this.log(s.login, d.all ? 'boshqa qurilmalardan chiqarildi' : 'chiqdi', ip); return { ok: 1 }; } if (!f) E('yoʻq'); if (f.p && !s.own && !(f.p !== 'own' && s.perms.includes(f.p))) E('ruxsat'); return { ok: 1, ...(await f.f.call(this, d, s) || {}) };
    } catch (e) { if (e.err) return e; console.error(d.m, e.stack || e); return { err: 'server' }; }
  }
  log(who, act, x) { this.q('INSERT INTO audit(who,act,x,t) VALUES(?,?,?,?)', who, act, typeof x === 'string' ? x : JSON.stringify(x), Date.now()); }
  price(i) { const p = this.conf().shop?.[i.id]; return { ...i, ...(p || {}) }; }
  async wipe(id) { const av = this.user(id)?.av; if (this.tok) this.ctx.waitUntil(this.tgStop(id).catch(e => console.error('tg', e))); for (const [t, c] of [['tg', 'uid'], ['warns', 'uid'], ['tokens', 'uid'], ['days', 'uid'], ['friends', 'a'], ['friends', 'b'], ['blocks', 'a'], ['blocks', 'b'], ['mem', 'uid'], ['mx', 'uid'], ['jr', 'uid'], ['mo', 'uid'], ['msgs', 'uid'], ['media', 'uid'], ['app', 'uid'], ['push', 'uid'], ['led', 'uid'], ['users', 'id']]) this.q(`DELETE FROM ${t} WHERE ${c}=?`, id); for (const w of this.ctx.getWebSockets(id)) w.close(4003, 'oʻchdi'); return av; }
}
const SESS = 30 * DAY;   // admin 30 kun kirmasa, parol qayta soʻraladi
const CHAT = { dm: 0, group: 1, channel: 2 };
const API = {
  me(u) { return { me: this.pub(u, true), conf: this.cconf(u.id) }; },
  save(u, d) {
    const nick = str(d.nick ?? u.nick, 20) || u.nick, usr = str(d.user ?? u.user, 24).replace(/^@/, '').toLowerCase(); if (!/^[a-z0-9_]{4,24}$/.test(usr)) E('user'); const o = this.one('SELECT id FROM users WHERE user=?', usr); if (o && o.id !== u.id) E('band');
    let av = String(d.av ?? u.av); if (d.av != null && String(d.av) !== String(u.av)) { if (!/^\d{1,3}$/.test(av)) { const id = av.replace(/^m:/, ''), m = this.one('SELECT type FROM media WHERE id=? AND uid=? AND part=0', id, u.id); if (!m || !/^image\/(jpeg|png|webp|gif)$/.test(m.type)) E('rasm'); if (!u.prem) { const cost = m.type === 'image/gif' ? 10 : 7; if (u.star < cost) E('money'); this.money(u.id, 0, -cost, m.type === 'image/gif' ? 'gif avatar' : 'surat avatar'); } this.q('UPDATE media SET keep=1 WHERE id=?', id); const prev = /^\d{1,3}$/.test(u.av) ? u.av : (u.avp || '104'); av = 'm:' + id; this.q('UPDATE users SET avx=?,avp=? WHERE id=?', u.prem ? 0 : Date.now() + DAY, prev, u.id); } else { if (!C.avOk(av) || (!C.avFree(av) && !JSON.parse(u.inv).includes('a' + +av))) E('buyum'); if (u.avx) this.q('UPDATE users SET avx=0 WHERE id=?', u.id); } }
    const emo = d.emo == null ? u.emo : C.EMO.includes(d.emo) && u.prem ? d.emo : '';
    const fr = String(d.frame ?? u.frame); if (fr && !JSON.parse(u.inv).includes(fr)) E('buyum');
    this.q('UPDATE users SET nick=?,user=?,gender=?,age=?,region=?,av=?,frame=?,emo=?,lang=? WHERE id=?', nick, usr, ['m', 'f', ''].includes(d.gender) ? d.gender : u.gender, d.age == null ? u.age : int(d.age, 0, 120, 0), str(d.region ?? u.region, 30), av, fr, emo, LN.includes(d.lang) ? d.lang : u.lang, u.id); return { me: this.pub(this.user(u.id), true) };
  },
  async wipe(u) { await this.wipe(u.id); },
  /* doʻstlar */
  find(u, d) {
    const q = str(d.q, 24).replace(/^@/, '').replace(/[%_]/g, ''), g = ['m', 'f'].includes(d.g) ? d.g : '', lim = d.on ? 400 : 60;
    let r = this.q(`SELECT * FROM users WHERE id<>? AND ban<? AND (?='' OR gender=?) AND (?='' OR nick LIKE ? OR user LIKE ? OR id=?) AND id NOT IN (SELECT a FROM blocks WHERE b=?) ORDER BY seen DESC LIMIT ?`, u.id, Date.now(), g, g, q, `%${q}%`, `%${q}%`, q, u.id, lim).map(x => this.pub(x)); if (d.on) r = r.filter(x => x.on);
    const f = new Map(this.q('SELECT b,st FROM friends WHERE a=?', u.id).map(x => [x.b, x.st])); return { list: r.sort((a, b) => b.on - a.on).slice(0, 60).map(x => ({ ...x, f: f.get(x.id) ?? -1 })) };
  },
  friends(u) { const L = this.q('SELECT u.* FROM friends f JOIN users u ON u.id=f.b WHERE f.a=? AND f.st=1', u.id).map(x => this.pub(x)).sort((a, b) => b.on - a.on || b.seen - a.seen); return { list: L, req: this.q('SELECT u.* FROM friends f JOIN users u ON u.id=f.a WHERE f.b=? AND f.st=0', u.id).map(x => this.pub(x)) }; },
  add(u, d) {
    const o = this.user(String(d.id)); if (!o || o.id === u.id) E('yoʻq'); if (this.one('SELECT 1 x FROM blocks WHERE a=? AND b=?', o.id, u.id)) E('blok'); this.limit('add' + u.id, 60, 36e5);
    const back = this.one('SELECT st FROM friends WHERE a=? AND b=?', o.id, u.id); if (back) { this.q('INSERT INTO friends VALUES(?,?,1) ON CONFLICT(a,b) DO UPDATE SET st=1', u.id, o.id); this.q('UPDATE friends SET st=1 WHERE a=? AND b=?', o.id, u.id); this.send(o.id, { e: 'friend', u: this.pub(u) }); return { st: 1 }; }
    this.q('INSERT OR IGNORE INTO friends VALUES(?,?,0)', u.id, o.id); this.send(o.id, { e: 'req', u: this.pub(u) }); this.push(o.id, 'req', u.nick, 'friends'); return { st: 0 };
  },
  del(u, d) { this.q('DELETE FROM friends WHERE (a=? AND b=?) OR (a=? AND b=?)', u.id, d.id, d.id, u.id); },
  block(u, d) { API.del.call(this, u, d); if (d.off) this.q('DELETE FROM blocks WHERE a=? AND b=?', u.id, d.id); else if (this.user(String(d.id))) this.q('INSERT OR IGNORE INTO blocks VALUES(?,?)', u.id, String(d.id)); },
  prof(u, d) { const o = this.user(String(d.id)); if (!o) E('yoʻq'); const f = this.one('SELECT st FROM friends WHERE a=? AND b=?', u.id, o.id); return { u: { ...this.pub(o), best: o.best, ms: o.ms, lvl: o.mis || 0, gifts: JSON.parse(o.inv).filter(x => x.startsWith('G:')).slice(-12) }, f: f ? f.st : -1, bl: !!this.one('SELECT 1 x FROM blocks WHERE a=? AND b=?', u.id, o.id) }; },
  report(u, d) { this.limit('rep' + u.id, 20, 36e5); const m = d.msg ? this.one('SELECT * FROM msgs WHERE id=?', int(d.msg, 0, 1e15)) : null; if (m && !this.one('SELECT 1 x FROM mem WHERE chat=? AND uid=? AND role>=0', m.chat, u.id)) E('yoʻq'); const ch = m?.chat || (d.chat && this.one('SELECT chat FROM mem WHERE chat=? AND uid=? AND role>=0', String(d.chat), u.id)?.chat), cx = ch ? { suhbat: this.q('SELECT x.uid,x.k,x.x,u.nick FROM msgs x LEFT JOIN users u ON u.id=x.uid WHERE x.chat=? AND x.del=0 AND x.id<=? ORDER BY x.id DESC LIMIT 12', ch, m ? m.id + 3 : 9e15).reverse().map(y => `${y.nick}: ${y.k === 't' ? y.x : '[' + y.k + ']'}`) } : null; this.evid(u.id, String(m?.uid || d.id), m?.id || 0, str(d.why, 300), str(d.med, 40), cx); },
  warnok(u) { this.q('UPDATE warns SET seen=1 WHERE uid=?', u.id); },
  typ(u, d) { const c = String(d.id); if (!this.one('SELECT 1 x FROM mem WHERE chat=? AND uid=? AND role>=0', c, u.id)) return; for (const p of this.q('SELECT uid FROM mem WHERE chat=? AND role>=0 LIMIT 50', c)) if (p.uid !== u.id) this.send(p.uid, { e: 'typ', chat: c, nick: u.nick }); },
  /* missiya */
  async mis(u, d) { const L = int(d.L, 1, C.MIS, (u.mis || 0) + 1); if (L > (u.mis || 0) + 1) E('erta'); this.limit('room' + u.id, 30, 6e5); const m = C.mis(L), id = code(12); await this.env.TABLE.get(this.env.TABLE.idFromName(id)).open(id, { n: m.n, ts: 1, team: 0, deal: m.deal, packs: minPacks(m.n, m.deal), mode: m.mode, stake: 0, cur: 'b', open: 0, level: m.pct, name: 'missiya', mis: L }, u.id, []); return { id }; },
  appeal(u, d) { this.limit('app' + u.id, 10, 36e5); const x = str(d.x, 1000); if (!x) E('boʻsh'); this.q('INSERT INTO app(uid,x,t) VALUES(?,?,?)', u.id, x, Date.now()); return { list: this.q('SELECT x,t,reply FROM app WHERE uid=? ORDER BY id DESC LIMIT 10', u.id) }; },
  appeals(u) { return { list: this.q('SELECT x,t,reply FROM app WHERE uid=? ORDER BY id DESC LIMIT 10', u.id) }; },
  /* chat */
  chats(u) {
    return { list: this.q(`SELECT c.*, (SELECT q FROM mx WHERE chat=c.id AND uid=m.uid) q0, m.seen, m.role, (SELECT COUNT(*) FROM msgs WHERE chat=c.id AND id>m.seen AND uid<>m.uid) un, (SELECT MAX(id) FROM msgs WHERE chat=c.id) li, (SELECT COUNT(*) FROM mem WHERE chat=c.id) n FROM mem m JOIN chats c ON c.id=m.chat WHERE m.uid=? ORDER BY li DESC LIMIT 100`, u.id).map(c => { const l = c.li && this.one('SELECT x,k,uid,t,del FROM msgs WHERE id=?', c.li); const o = { id: c.id, k: c.k, name: c.name, un: c.un, n: c.n, role: c.role, av: c.av, uname: c.un, q: !!c.q0, last: l && !l.del ? { x: l.x, k: l.k, t: l.t, me: l.uid === u.id, n: c.k === 'group' ? this.user(l.uid)?.nick : undefined } : null }; if (c.k === 'dm') { const p = this.user(c.id.split(':').find(x => x !== u.id) || ''); if (!p) return null; o.u = this.pub(p); o.name = p.nick; } return o; }).filter(Boolean) };
  },
  pubchats(u, d) { const q = str(d.q, 24).replace(/[%_]/g, ''); return { list: this.q(`SELECT c.id,c.k,c.name,c.av,c.un uname,(SELECT COUNT(*) FROM mem WHERE chat=c.id) n,(SELECT COUNT(*) FROM mem WHERE chat=c.id AND uid=?) inn FROM chats c WHERE c.open=1 AND c.k<>'dm' AND (?='' OR c.name LIKE ? OR c.un LIKE ?) ORDER BY n DESC LIMIT 50`, u.id, q.replace(/^@/, ''), `%${q}%`, `%${q.replace(/^@/, '')}%`) }; },
  mkchat(u, d) { const n = str(d.name, 40); if (n.length < 2 || !['group', 'channel'].includes(d.k)) E('nom'); this.limit('mk' + u.id, 10, DAY); const id = 'c' + rid(8); this.q('INSERT INTO chats(id,k,name,open,owner,t,code) VALUES(?,?,?,?,?,?,?)', id, d.k, n, d.open ? 1 : 0, u.id, Date.now(), code(8)); this.q('INSERT INTO mem VALUES(?,?,2,0)', id, u.id); return { id }; },
  joinchat(u, d) { const c = d.code ? this.one("SELECT * FROM chats WHERE code=? OR (un<>'' AND un=?)", str(d.code, 12).toUpperCase(), str(d.code, 25).replace(/^@/, '').toLowerCase()) : this.one('SELECT * FROM chats WHERE id=? AND open=1', String(d.id)); if (!c || c.k === 'dm') E('yoʻq'); const ex = this.one('SELECT role FROM mem WHERE chat=? AND uid=?', c.id, u.id); if (ex?.role === -1) E('blok'); if (!ex) this.q('INSERT INTO mem VALUES(?,?,0,?)', c.id, u.id, this.one('SELECT COALESCE(MAX(id),0) i FROM msgs WHERE chat=?', c.id).i); return { id: c.id }; },
  leavechat(u, d) { const c = this.one('SELECT * FROM chats WHERE id=?', String(d.id)); if (!c || c.k === 'dm') E('yoʻq'); if (c.owner === u.id) { for (const t of ['mem', 'msgs']) this.q(`DELETE FROM ${t} WHERE chat=?`, c.id); this.q('DELETE FROM chats WHERE id=?', c.id); } else this.q('DELETE FROM mem WHERE chat=? AND uid=? AND role>=0', c.id, u.id); },
  mems(u, d) { const m = this.one('SELECT role FROM mem WHERE chat=? AND uid=?', String(d.id), u.id); if (!m || m.role < 0) E('yoʻq'); const c = this.one('SELECT * FROM chats WHERE id=?', String(d.id)); return { id: c.id, av: c.av, uname: c.un, perm: JSON.parse(c.perm || '{}'), code: m.role > 0 || c.open ? c.code : null, name: c.name, k: c.k, open: c.open, role: m.role, list: this.q('SELECT u.*,m.role r FROM mem m JOIN users u ON u.id=m.uid WHERE m.chat=? AND m.role>=0 ORDER BY m.role DESC, u.seen DESC LIMIT 200', c.id).map(x => ({ ...this.pub(x), role: x.r })) }; },
  /* doʻstlarni guruh yoki kanalga taklif qilish: lichkasiga taklif xabari boradi */
  ginv(u, d) { const c = this.one("SELECT c.*,m.role FROM chats c JOIN mem m ON m.chat=c.id AND m.uid=? WHERE c.id=? AND c.k<>'dm'", u.id, String(d.id)); if (!c || c.role < 0 || (!c.open && c.role < 1)) E('ruxsat'); this.limit('ginv' + u.id, 100, 36e5); let n = 0; for (const x of (d.ids || []).slice(0, 25)) { const id = String(x); if (!this.one('SELECT 1 x FROM friends WHERE a=? AND b=? AND st=1', u.id, id) || this.one('SELECT 1 x FROM mem WHERE chat=? AND uid=?', c.id, id)) continue; const r = API.dm.call(this, u, { id }); API.say.call(this, u, { id: r.id, inv: { c: c.code, n: c.name, k: c.k } }); n++; } return { n }; },
  setmem(u, d) { const c = String(d.id), m = this.one('SELECT role FROM mem WHERE chat=? AND uid=?', c, u.id), o = this.one('SELECT role FROM mem WHERE chat=? AND uid=?', c, String(d.uid)); if (!m || !o || m.role < 1 || o.role >= m.role) E('ruxsat'); this.q('UPDATE mem SET role=? WHERE chat=? AND uid=?', d.role === -1 ? -1 : m.role === 2 && d.role === 1 ? 1 : 0, c, String(d.uid)); },
  dm(u, d) { const o = this.user(String(d.id)); if (!o || o.id === u.id) E('yoʻq'); this.canWrite(u, o); const id = [u.id, o.id].sort().join(':'); if (!this.one('SELECT 1 x FROM chats WHERE id=?', id)) { this.q('INSERT INTO chats(id,k,name,open,owner,t,code) VALUES(?,?,?,0,?,?,?)', id, 'dm', '', u.id, Date.now(), code(12)); this.q('INSERT INTO mem VALUES(?,?,0,0),(?,?,0,0)', id, u.id, id, o.id); } return { id, u: this.pub(o) }; },
  msgs(u, d) {
    const m = this.one('SELECT role FROM mem WHERE chat=? AND uid=?', String(d.id), u.id); if (!m || m.role < 0) E('yoʻq'); this.purge(); const L = this.q('SELECT x.*,u.nick,u.av,u.prem,u.emo,u.vip FROM msgs x LEFT JOIN users u ON u.id=x.uid WHERE x.chat=? AND x.id<? AND x.id>? AND (?=0 OR x.tp=?) ORDER BY x.id DESC LIMIT 50', String(d.id), d.before || 9e15, m.role < 1 && JSON.parse(this.one('SELECT perm FROM chats WHERE id=?', String(d.id))?.perm || '{}').hidh ? this.mx(String(d.id), u.id).fr || 0 : 0, int(d.tp, 0, 9e15, 0), int(d.tp, 0, 9e15, 0)).reverse(); this.secPurge(); if (L.length && String(d.id)[0] === 'c') this.q("UPDATE msgs SET vw=vw+1 WHERE chat=? AND id>(SELECT seen FROM mem WHERE chat=? AND uid=?) AND uid<>? AND id>=?", String(d.id), String(d.id), u.id, u.id, L[0].id); if (!d.before && L.length) this.q('UPDATE mem SET seen=? WHERE chat=? AND uid=?', L.at(-1).id, String(d.id), u.id);
    const c = this.one('SELECT * FROM chats WHERE id=?', String(d.id)); return { vc: this.calls?.get(c.id)?.size || 0, list: L.map(x => ({ id: x.id, uid: x.uid, k: x.k, x: x.del ? '' : x.x, m: x.del ? null : x.m && JSON.parse(x.m), t: x.t, del: x.del, ex: x.ex || 0, re: x.re && !x.del ? JSON.parse(x.re) : null, ...this.msgX(x, u.id), nick: x.nick, av: x.av, prem: !!x.prem, emo: x.prem ? x.emo : '', vip: x.vip > Date.now() })), k: c.k, name: c.name, av: c.av, uname: c.un, n: this.one('SELECT COUNT(*) n FROM mem WHERE chat=? AND role>=0', c.id).n, pin: this.pinOf(c.id, JSON.parse(c.perm || '{}').pin), perm: JSON.parse(c.perm || '{}'), role: m.role, seen: c.k === 'dm' ? this.one('SELECT seen FROM mem WHERE chat=? AND uid<>?', c.id, u.id)?.seen : 0 };
  },
  say(u, d) {
    if (u.mute > Date.now()) E('mute'); this.limit('say' + u.id, 30, 3e4); const c = this.one('SELECT c.*,m.role FROM chats c JOIN mem m ON m.chat=c.id AND m.uid=? WHERE c.id=?', u.id, String(d.id)); if (!c || c.role < 0) E('yoʻq'); if (c.k === 'channel' && c.role < 1) E('ruxsat');
    if (c.k === 'dm') { const o = c.id.split(':').find(x => x !== u.id); this.canWrite(u, this.user(o) || E('yoʻq')); } else if (c.role < 1 && JSON.parse(c.perm || '{}').nosay) E('ruxsat');
    let k = 't', x = str(d.x, 2000), m = null; if (d.inv) { k = 'inv'; x = JSON.stringify(d.inv.t ? { t: str(d.inv.t, 8), n: str(d.inv.n, 30) } : d.inv.r ? { r: str(d.inv.r, 12) } : { c: str(d.inv.c, 12), n: str(d.inv.n, 40), k: d.inv.k === 'channel' ? 'channel' : 'group' }); } else if (d.k === 'st') { k = 'st'; x = str(d.x, 8); if (!C.stOk(x) || !C.stOwn(x, JSON.parse(u.inv))) E('buyum'); } else if (d.med && !this._f) { const f = this.one('SELECT id,type,name,size FROM media WHERE id=? AND uid=? AND part=0', String(d.med), u.id); if (!f) E('fayl'); k = f.type.startsWith('image/') ? 'img' : f.type.startsWith('video/') && d.note ? 'vn' : f.type.startsWith('video/') ? 'vid' : f.type.startsWith('audio/') ? 'aud' : 'file'; m = JSON.stringify(f); } else if (!x) E('boʻsh');
    this.sayOk(u, c, k, x, d); const _f = this._f; if (_f) { k = _f.k; x = _f.x; m = _f.m; if (m) this.q('UPDATE media SET keep=1 WHERE id=?', JSON.parse(m).id); } const tt = [30, 3600, 86400, 604800].includes(d.ttl) ? d.ttl : this.chTtl(c), sec = m && !_f && (k === 'img' || k === 'vid') && [1, 3, 10, 30, 60].includes(d.sec) ? d.sec : 0;
    const t = Date.now(), ex = tt ? t + tt * 1000 : 0, q0 = d.re && this.one('SELECT x.id,x.k,x.x,u.nick FROM msgs x LEFT JOIN users u ON u.id=x.uid WHERE x.id=? AND x.chat=? AND x.del=0', int(d.re, 0, 9e15), c.id), re = q0 ? { id: q0.id, n: q0.nick, x: q0.k === 't' ? q0.x.slice(0, 80) : '', k: q0.k } : null;
    if (k === 'inv' && c.k !== 'dm') this.limit('gi' + u.id + c.id, 2, 12e4);
    this.q('INSERT INTO msgs(chat,uid,k,x,m,t,ex,re,sec,sx,fw) VALUES(?,?,?,?,?,?,?,?,?,?,?)', c.id, u.id, k, x, m, t, ex, re ? JSON.stringify(re) : '', sec, sec ? t + (c.k === 'dm' ? 7 : 1) * DAY : 0, _f?.fw || ''); if (ex) this.ctx.waitUntil((async () => { const al = await this.ctx.storage.getAlarm(); if (!al || al > ex) await this.ctx.storage.setAlarm(ex + 1000); })()); const id = this.one('SELECT last_insert_rowid() i').i; this.q('UPDATE mem SET seen=? WHERE chat=? AND uid=?', id, c.id, u.id); if (this._tp) this.q('UPDATE msgs SET tp=? WHERE id=?', this._tp, id);
    const o = { id, tp: this._tp || 0, uid: u.id, k, x, m: sec ? null : m && JSON.parse(m), t, ex, re, sec: sec || undefined, fw: _f?.fw || '', rx: {}, vw: 0, nick: u.nick, av: u.av, prem: !!u.prem, emo: u.prem ? u.emo : '', vip: u.vip > t }, Q0 = new Set(c.k === 'dm' ? [] : this.q('SELECT uid FROM mx WHERE chat=? AND q=1', c.id).map(y => y.uid)), tx = k === 't' ? x.slice(0, 140) : k === 'inv' ? '108 (101) Card club' : 'file', off = [];
    for (const p of this.q('SELECT uid FROM mem WHERE chat=? AND role>=0 LIMIT 3000', c.id)) if (p.uid !== u.id && !this.send(p.uid, { e: 'msg', chat: c.id, k: c.k, name: c.name, q: Q0.has(p.uid) || undefined, msg: o }) && !Q0.has(p.uid)) off.push(p.uid);
    /* oʻyinga taklif: guruhdagi hammaga birdan */
    if ((d.inv?.r || d.inv?.t) && c.k !== 'dm') { const T = str(d.inv.t, 8), R = str(d.inv.r, 12); let n = 0; for (const p of this.q('SELECT uid FROM mem WHERE chat=? AND role>=0 LIMIT 3000', c.id)) if (p.uid !== u.id) { n++; if (!this.send(p.uid, T ? { e: 'tinv', id: '', c: T, n: str(d.inv.n, 30), u: this.pub(u), g: c.name } : { e: 'invite', id: R, u: this.pub(u), g: c.name }) && this.pushOn) { const l = Math.max(0, LN.indexOf(this.user(p.uid)?.lang)); this.q(`INSERT INTO pq(uid,title,body,go) SELECT DISTINCT uid,?,?,? FROM ${PU} WHERE uid=?`, c.name, PX.inv[l].replace('{n}', u.nick), T ? 't:' + T : 'j:' + R, p.uid); } } this.ctx.waitUntil(this.ctx.storage.setAlarm(t + 500)); return { msg: o, n }; }
    if (this.pushOn && off.length) { if (c.k === 'dm') this.push(off[0], null, u.nick, 'chat-' + c.id, tx); else { this.gp ||= new Map(); if (c.k === 'channel' || t - (this.gp.get(c.id) || 0) > 6e5) { this.gp.set(c.id, t); for (const x of off.slice(0, 1000)) this.q(`INSERT INTO pq(uid,title,body,go) SELECT DISTINCT uid,?,?,? FROM ${PU} WHERE uid=?`, c.name, `${u.nick}: ${tx === 'file' ? '📎' : tx}`, 'chat-' + c.id, x); this.ctx.waitUntil(this.ctx.storage.setAlarm(t + 500)); } } }
    return { msg: o };
  },
  seen(u, d) { this.q('UPDATE mem SET seen=MAX(seen,?) WHERE chat=? AND uid=?', int(d.n, 0, 9e15), String(d.id), u.id); return { unread: this.unread(u.id) }; },
  unsay(u, d) { const m = this.one('SELECT * FROM msgs WHERE id=?', int(d.id, 0, 9e15)); if (!m) return; const r = this.one('SELECT role FROM mem WHERE chat=? AND uid=?', m.chat, u.id); if (m.uid !== u.id && !(r?.role > 0)) E('ruxsat'); this.q('UPDATE msgs SET del=1 WHERE id=?', m.id); for (const p of this.q('SELECT uid FROM mem WHERE chat=?', m.chat)) this.send(p.uid, { e: 'unsay', chat: m.chat, id: m.id }); },
  /* qoʻngʻiroq: xona aʼzolari orasida */
  rtc(u, d) { const c = String(d.chat), to = String(d.to); if (to === 'adm') { const A = this.aq().get(c); if (A && this.calls?.get(c)?.has(u.id) && A.q.length < 400) A.q.push({ from: u.id, nick: u.nick, d: d.d }); return; } if (!this.one('SELECT 1 x FROM mem a JOIN mem b ON a.chat=b.chat WHERE a.chat=? AND a.uid=? AND b.uid=? AND a.role>=0', c, u.id, to)) E('yoʻq'); this.send(to, { e: 'rtc', chat: c, from: u.id, nick: u.nick, av: d.d?.sdp || d.d?.hi ? u.av : undefined, d: d.d }); },
  callst(u, d) { (this.cst ||= new Map()).set(String(d.chat) + '|' + u.id, { mic: !!d.mic, cam: !!d.cam }); },
  callsfu(u, d) { const c = String(d.chat), s = this.calls?.get(c); if (!s?.has(u.id)) E('yoʻq'); (this.cs ||= new Map()).set(c + u.id, d.sfu); for (const x of s) if (x !== u.id) this.send(x, { e: 'callsfu', chat: c, id: u.id, nick: u.nick, sfu: d.sfu }); },
  /* Katta davra uchun media server (Cloudflare Realtime SFU): kalit faqat serverda */
  async sfu(u, d) {
    const e = this.env; if (!e.SFU_APP_ID || !e.SFU_APP_TOKEN) E('nosfu'); this.limit('sfu' + u.id, 200, 6e4); this.ss ||= new Map(); const base = `${e.G_SFU || 'https://rtc.live.cloudflare.com'}/v1/apps/${e.SFU_APP_ID}/sessions/`, call = async (p, m, b) => { const r = await fetch(base + p, { method: m, headers: { authorization: 'Bearer ' + e.SFU_APP_TOKEN, 'content-type': 'application/json' }, body: b ? JSON.stringify(b) : undefined, signal: AbortSignal.timeout(7000) }).catch(x => { console.error('sfu', p, x.name); E('sfu'); }); const j = await r.json().catch(() => ({})); if (!r.ok || j.errorCode) { console.error('sfu', p, r.status, j.errorDescription || ''); E('sfu'); } return j; };
    if (d.op === 'new') { const r = await call('new', 'POST'); this.ss.set(r.sessionId, u.id); return { sid: r.sessionId }; } const sid = String(d.sid); if (this.ss.get(sid) !== u.id) E('ruxsat');
    const tr = (d.tracks || []).slice(0, 40).map(t => d.op === 'close' ? { mid: String(t.mid) } : t.sessionId ? { location: 'remote', sessionId: str(t.sessionId, 80), trackName: str(t.trackName, 40) } : { location: 'local', mid: String(t.mid), trackName: str(t.trackName, 40) }), sd = d.sd && { type: d.sd.type === 'answer' ? 'answer' : 'offer', sdp: String(d.sd.sdp).slice(0, 60000) };
    if (d.op === 'tracks') return { x: await call(sid + '/tracks/new', 'POST', { ...(sd ? { sessionDescription: sd } : {}), tracks: tr }) }; if (d.op === 'reneg') return { x: await call(sid + '/renegotiate', 'PUT', { sessionDescription: sd }) }; if (d.op === 'close') return { x: await call(sid + '/tracks/close', 'PUT', { tracks: tr, force: true }) }; E('yoʻq');
  },
  async ice() { const e = this.env; if (!e.TURN_KEY_ID || !e.TURN_KEY_TOKEN) return { ice: [{ urls: 'stun:stun.cloudflare.com:3478' }, { urls: 'stun:stun.l.google.com:19302' }] }; const r = await fetch(`https://rtc.live.cloudflare.com/v1/turn/keys/${e.TURN_KEY_ID}/credentials/generate-ice-servers`, { method: 'POST', headers: { authorization: `Bearer ${e.TURN_KEY_TOKEN}`, 'content-type': 'application/json' }, body: '{"ttl":14400}' }); return { ice: (await r.json()).iceServers }; },
  /* oʻyin */
  rooms(u) { return { list: [...this.rooms.values()].filter(r => r.open && !r.quick && !r.tour && !r.mis && r.st === 'lobby').sort((a, b) => b.t - a.t).slice(0, 80).map(({ who, ...r }) => r) }; },
  async mk(u, d) {
    this.limit('room' + u.id, 30, 6e5); const team = d.team ? 1 : 0, ts = int(d.ts, 2, 50, 2), n = team ? ts * 2 : int(d.n, 2, 100, 2), deal = int(d.deal, 5, 10, 5), stake = int(d.stake, 0, 1e9, 0), cur = d.cur === 's' && stake ? 's' : 'b'; if ((cur === 's' ? u.star : u.bit) < stake) E('money'); if (this.conf().stop) E('stop');
    const id = d.quick ? code(12) : code(6), cfg = { n, ts, team, deal, packs: int(d.packs, minPacks(n, deal), minPacks(n, deal) + 20), mode: d.mode === '108' ? '108' : 'single', stake, cur, open: d.open ? 1 : 0, quick: !!d.quick, level: d.level === 'mix' ? 'mix' : int(d.level, 10, 100, 50), name: str(d.name, 30) || u.nick }; this.mk20(u, d, cfg);
    await this.env.TABLE.get(this.env.TABLE.idFromName(id)).open(id, cfg, d.nohost ? null : u.id, []); return { id };
  },
  async quick(u, d) { const T = [2, 3, 4, 5].includes(d?.ts) ? d.ts : 0; for (const r of this.rooms.values()) if (r.quick && r.st === 'lobby' && (T ? r.team && r.ts === T : !r.team) && r.n < r.max && Date.now() - r.t < (T ? 19000 : 9000)) return { id: r.id }; return API.mk.call(this, u, { quick: 1, n: 2, team: T ? 1 : 0, ts: T || 2, deal: 5, packs: 1, mode: 'single', stake: 0, level: 'mix' }); },
  invite(u, d) { this.limit('inv' + u.id, 40, 6e5); let n = 0; for (const x of (d.ids || []).slice(0, 50)) if (!this.blk(u.id, String(x)) && (this.fr(u.id, String(x)) || this.online(String(x)))) n += this.send(String(x), { e: 'invite', id: str(d.id, 12), u: this.pub(u) }) ? 1 : (this.push(String(x), 'inv', u.nick, 'j:' + str(d.id, 12)), 0); return { n }; },
  /* yulduz sovgʻa qilish */
  sendstar(u, d) { const n = Number.isInteger(d.n) && d.n > 0 && d.n <= 1e7 ? d.n : 0, o = this.user(String(d.id)); if (!n || !o || o.id === u.id) E('yoʻq'); if (this.one('SELECT 1 x FROM blocks WHERE a=? AND b=?', o.id, u.id)) E('blok'); if (u.star < n) E('money'); this.limit('ss' + u.id, 30, 36e5); this.money(u.id, 0, -n, 'yulduz sovgʻasi: ' + o.nick, o.id); this.money(o.id, 0, n, 'yulduz sovgʻasi: ' + u.nick, u.id); this.send(o.id, { e: 'star', n, u: this.pub(u) }); this.send(o.id, { e: 'me', me: this.pub(this.user(o.id), true) }); this.push(o.id, 'gift', u.nick, 'home', `⭐ ${n}`); return { me: this.pub(this.user(u.id), true) }; },
  pushtok(u, d) { const t = str(d.tok, 400); if (!t) { this.q('DELETE FROM push WHERE uid=?', u.id); return {}; } this.q('INSERT INTO push VALUES(?,?,?) ON CONFLICT(tok) DO UPDATE SET uid=excluded.uid,t=excluded.t', t, u.id, Date.now()); return {}; },
  async yt(u, d) { this.limit('yt' + u.id, 30, 6e5); const q = str(d.q, 80); if (!this.env.YT_KEY) E('noyt'); const key = 'yt:' + q.toLowerCase(), c = this.kv(key); if (c && Date.now() - c.t < 7 * DAY) return { list: c.l }; const r = await (await fetch(`${this.env.G_YT || 'https://www.googleapis.com'}/youtube/v3/search?part=snippet&type=video&videoEmbeddable=true&maxResults=15&q=${encodeURIComponent(q)}&key=${this.env.YT_KEY}`)).json(); if (!r.items) E('noyt'); const l = r.items.map(x => ({ id: x.id.videoId, t: str(x.snippet.title, 120), c: str(x.snippet.channelTitle, 60) })); this.setkv(key, { t: Date.now(), l }); return { list: l }; },
  /* turnir */
  tours(u) { this.exTours(); return { list: this.q("SELECT j FROM tours WHERE st<>'done' ORDER BY t DESC LIMIT 60").map(x => JSON.parse(x.j)).filter(t => t.v === 2 ? this.seeT(t, u) && (t.st === 'lobby' || t.pl.some(p => p.id === u.id)) : t.open || t.owner === u.id || t.pl.some(p => p.id === u.id)).map(t => ({ v: t.v, cur: t.cur, form: t.form, vis: t.vis, deal: t.deal, packs: t.packs, rl: t.rl ? 1 : 0, id: t.id, name: t.name, n: t.pl.length, max: t.max, prize: this.prizeT(t), fee: t.fee, team: t.team, ts: t.ts, st: t.st, locked: t.v !== 2 && !!t.code, owner: this.user(t.owner)?.nick, av: this.user(t.owner)?.av, inn: t.pl.some(p => p.id === u.id) })) }; },
  mktour(u, d) {
    if (d.v === 2) {
      this.limit('tour' + u.id, 15, 36e5); if (this.conf().stop) E('stop'); const ts = d.team ? int(d.ts, 2, 10, 2) : 1, max = ts > 1 ? ts * int(d.teams, 2, 16, 2) : int(d.max, 2, 20, 4), fee = int(d.fee, 0, 1e9, 0), own = int(d.gift, 0, 1e12, 0), deal = int(d.deal, 5, 10, 5), form = d.form === 'one' && ts === 1 ? 'one' : 'ko', vis = ['f', 'g'].includes(d.vis) ? d.vis : 'all', grp = vis === 'g' ? String(d.grp) : null, cur = d.cur === 's' && fee + own > 0 ? 's' : 'b'; if ((cur === 's' ? u.star : u.bit) < fee + own) E('money');
      if (vis === 'g' && !this.one("SELECT 1 x FROM mem m JOIN chats c ON c.id=m.chat WHERE c.id=? AND c.k<>'dm' AND m.uid=? AND m.role>=0", grp, u.id)) E('yoʻq'); if (this.q("SELECT j FROM tours WHERE st='lobby'").map(x => JSON.parse(x.j)).filter(x => x.owner === u.id).length >= 5) E('chegara');
      const t = { v: 2, cur, id: code(8), code: code(6), name: str(d.name, 30) || u.nick, owner: u.id, team: ts > 1 ? 1 : 0, ts, max, fee, own, prize: 0, deal, packs: int(d.packs, 1, 20, 1), mode: d.mode === '108' ? '108' : 'single', form, vis, grp, open: vis === 'all' ? 1 : 0, st: 'lobby', pl: [{ id: u.id, tm: 0 }], t: Date.now(), ex: Date.now() + 36e5, rl: globalThis.E108.rules(d.rl), eye: d.eye ? 1 : 0 };
      if (own) this.tpay(t, u.id, -own, 'turnir sovrini'); if (fee) this.tpay(t, u.id, -fee, 'turnirga kirish'); this.saveT(t); this.wake(t.ex + 500); this.send(u.id, { e: 'me', me: this.pub(this.user(u.id), true) }); return { id: t.id };
    }
    this.limit('tour' + u.id, 10, 36e5); const team = d.team ? 1 : 0, ts = team ? int(d.ts, 2, 10, 2) : 1, max = int(d.max, ts * 2, 1000, 8), prize = int(d.prize, 0, 1e12, 0); if (max % ts) E('son'); const fee = Math.ceil(prize * C.feePct(max) / 100), own = Math.max(0, prize - fee * max); if (u.bit < own) E('money');
    if (own) this.money(u.id, -own, 0, 'turnir sovrini'); const t = { id: code(8), name: str(d.name, 30) || u.nick, owner: u.id, team, ts, max, prize, fee, own, deal: int(d.deal, 5, 10, 5), packs: int(d.packs, 1, 20, 1), mode: d.mode === '108' ? '108' : 'single', open: d.open ? 1 : 0, code: d.open ? null : code(6), st: 'lobby', pl: [], t: Date.now() }; this.saveT(t); return { id: t.id };
  },
  tour(u, d) { let t = this.tour(String(d.id)); if (!t && d.code) t = this.q("SELECT j FROM tours WHERE st<>'done'").map(x => JSON.parse(x.j)).find(x => x.code === str(d.code, 8).toUpperCase()); if (!t) E('yoʻq'); if (!this.seeT(t, u, str(d.code, 8).toUpperCase())) E(t.vis === 'g' ? 'guruh' : 'yoʻq'); if (t.ex && t.st === 'lobby' && t.ex < Date.now()) this.refund(t); return { t: this.tourPub(t, u.id) }; },
  jointour(u, d) { const t = this.tour(String(d.id)); if (!t || t.st !== 'lobby') E('yoʻq'); if (t.pl.some(p => p.id === u.id)) return {}; if (t.ex && t.ex < Date.now()) { this.refund(t); E('yoʻq'); } if (t.v === 2) { if (!this.seeT(t, u, str(d.code, 8).toUpperCase())) E(t.vis === 'g' ? 'guruh' : 'kod'); } else if (t.code && t.owner !== u.id && t.code !== str(d.code, 8).toUpperCase()) E('kod'); if (t.pl.length >= t.max) { const b = t.pl.findIndex(p => p.bot); if (b < 0) E('full'); t.pl.splice(b, 1); } if ((t.cur === 's' ? u.star : u.bit) < t.fee) E('money'); if (t.fee) this.tpay(t, u.id, -t.fee, 'turnirga kirish'); t.pl.push({ id: u.id }); this.seatT(t, u.id, d.tm); this.saveT(t); this.tell(t, {}); this.send(u.id, { e: 'me', me: this.pub(this.user(u.id), true) }); this.fullT(t); return {}; },
  /* turnirga taklif: doʻstlarga yoki butun guruhga */
  invtour(u, d) { const t = this.tour(String(d.id)); if (!t || t.st !== 'lobby' || !(t.owner === u.id || t.pl.some(p => p.id === u.id))) E('yoʻq'); this.limit('inv' + u.id, 40, 6e5); let n = 0; for (const x of (d.ids || []).slice(0, 50)) { const id = String(x); if (this.blk(u.id, id) || !(this.fr(u.id, id) || this.online(id))) continue; n++; if (!this.send(id, { e: 'tinv', id: t.id, c: t.code, n: t.name, u: this.pub(u) })) this.push(id, 'inv', u.nick, 't:' + t.code); } return { n }; },
  exittour(u, d) { const t = this.tour(String(d.id)); if (!t || t.st !== 'lobby') E('yoʻq'); const k = t.pl.findIndex(p => p.id === u.id); if (k >= 0) { t.pl.splice(k, 1); if (t.fee) this.tpay(t, u.id, t.fee, 'turnirdan qaytdi'); this.saveT(t); this.tell(t, {}); } return {}; },
  bottour(u, d) { const t = this.tour(String(d.id)); if (!t || t.owner !== u.id || t.st !== 'lobby') E('ruxsat'); if (t.cur === 's' && !d.off) E('nobot'); if (d.off) t.pl = t.pl.filter(p => !p.bot); else for (let i = 0; i < (d.all ? t.max : 1) && t.pl.length < t.max; i++) t.pl.push(C.bot((t.t || 0) % 100 + t.pl.length * 37, d.pct ? int(d.pct, 10, 100) : C.mixPct(Math.random), Math.random)); this.seatT(t); this.saveT(t); this.tell(t, {}); this.fullT(t); return {}; },
  /* sherik tanlash: boshqa jamoadagi boʻsh joyga (yoki bot oʻrniga) oʻtish */
  tteam(u, d) { const t = this.tour(String(d.id)); if (!t || t.st !== 'lobby' || !t.team) E('yoʻq'); if (!t.pl.some(p => p.id === u.id)) E('yoʻq'); this.seatT(t, u.id, d.tm); this.saveT(t); this.tell(t, {}); return {}; },
  starttour(u, d) { const t = this.tour(String(d.id)); if (!t || t.owner !== u.id || t.st !== 'lobby') E('ruxsat'); if (t.v === 2 && t.team) { this.seatT(t); const T = [...new Set(t.pl.map(p => p.tm))]; if (t.cur !== 's') for (const k of T) while (t.pl.filter(p => p.tm === k).length < t.ts) t.pl.push({ ...C.bot((t.t || 0) % 100 + t.pl.length * 37, C.mixPct(Math.random), Math.random), tm: k }); if (T.length < 2 || T.some(k => t.pl.filter(p => p.tm === k).length < t.ts)) E('few'); this.saveT(t); }
    if (t.pl.length % t.ts || t.pl.length < t.ts * 2) E('few'); if (t.v === 2) { this.tourStart(t); return {}; } const got = t.own + t.fee * t.pl.filter(p => p.id).length; if (got < t.prize) { const need = t.prize - got; if (u.bit < need) E('money'); this.money(u.id, -need, 0, 'turnir sovrini', t.id); t.own += need; } this.tourStart(t); return {}; },
  killtour(u, d) { const t = this.tour(String(d.id)); if (!t || t.owner !== u.id || t.st !== 'lobby') E('ruxsat'); this.refund(t); return {}; },
  /* reyting va doʻkon */
  top(u, d) {
    const per = d.p, T = Date.now(), f = per === 'day' ? day() : per === 'week' ? day(T - ((new Date(T + 5 * 36e5).getUTCDay() + 6) % 7) * DAY) : per === 'month' ? day().slice(0, 8) + '01' : per === 'year' ? day().slice(0, 5) + '01-01' : '0', by = d.by;
    if (by === 'star' || by === 'bit') { const L = this.q(`SELECT * FROM users WHERE ${by}>0 AND ban<? ORDER BY ${by} DESC, id LIMIT 100`, T); return { list: L.map((x, i) => ({ ...this.pub(x), v: x[by], i: i + 1 })), my: { v: u[by], i: this.one(`SELECT COUNT(*) n FROM users WHERE ${by}>?`, u[by]).n + 1 } }; }
    if (by === 'mis') { const L = this.q('SELECT * FROM users WHERE mis>0 AND ban<? ORDER BY mis DESC, wins DESC LIMIT 100', T); return { list: L.map((x, i) => ({ ...this.pub(x), v: x.mis, i: i + 1 })), my: { v: u.mis || 0, i: u.mis ? this.one('SELECT COUNT(*) n FROM users WHERE mis>?', u.mis).n + 1 : 0 } }; }
    if (by === 'rank') { const L = this.q('SELECT * FROM users WHERE ban<? ORDER BY (CASE WHEN rkt>? THEN rk ELSE 0 END) DESC, ball DESC LIMIT 100', T, T); return { list: L.map((x, i) => ({ ...this.pub(x), v: x.ball, i: i + 1 })), my: { v: u.ball, i: 0 } }; }
    const mn = { day: 1, week: 3, month: 5, year: 10 }[per] || 10, V = { games: 'SUM(d.games)', time: 'SUM(d.ms)', money: 'SUM(d.money)', wp: `CASE WHEN SUM(d.games)>=${mn} THEN ROUND(SUM(d.wins)*100.0/SUM(d.games)) ELSE 0 END` }[by];
    if (V) { const L = this.q(`SELECT u.*, ${V} v0, SUM(d.games) g FROM days d JOIN users u ON u.id=d.uid WHERE d.day>=? AND u.ban<? GROUP BY d.uid HAVING v0>0 ORDER BY v0 DESC, g DESC LIMIT 100`, f, T), my = this.one(`SELECT ${V} v FROM days d WHERE uid=? AND day>=?`, u.id, f)?.v || 0; return { list: L.map((x, i) => ({ ...this.pub(x), v: x.v0, g: x.g, i: i + 1 })), my: { v: my, i: my > 0 ? this.one(`SELECT COUNT(*) n FROM (SELECT ${V} v FROM days d WHERE d.day>=? GROUP BY d.uid HAVING v>?)`, f, my).n + 1 : 0 }, mn }; }
    const L = this.q('SELECT u.*, SUM(d.ball) b, SUM(d.buy) by0, SUM(d.games) g, SUM(d.wins) w, SUM(d.ms) m, SUM(d.money) mn FROM days d JOIN users u ON u.id=d.uid WHERE d.day>=? AND u.ban<? GROUP BY d.uid ORDER BY b+by0 DESC, u.id LIMIT 100', f, T);
    const my = this.one('SELECT COALESCE(SUM(ball),0) b, COALESCE(SUM(buy),0) y, COALESCE(SUM(games),0) g, COALESCE(SUM(wins),0) w, COALESCE(SUM(ms),0) m, COALESCE(SUM(money),0) mn FROM days WHERE uid=? AND day>=?', u.id, f), i = this.one('SELECT COUNT(*) n FROM (SELECT SUM(ball+buy) s FROM days WHERE day>=? GROUP BY uid HAVING s>?)', f, my.b + my.y).n + 1;
    return { list: L.map((x, k) => ({ ...this.pub(x), v: x.b + x.by0, sb: x.by0 > 0, i: k + 1 })), my: { v: my.b + my.y, sb: my.y > 0, i: my.b + my.y ? i : 0, g: my.g, w: my.w, ms: my.m, money: my.mn }, all: this.one('SELECT COUNT(DISTINCT uid) n FROM days WHERE day>=?', f).n };
  },
  week(u) { return { list: this.q('SELECT day,games,wins,ball FROM days WHERE uid=? AND day>=?', u.id, day(Date.now() - 6 * DAY)) }; },
  shop() { const c = this.conf(); return { items: C.ITEMS.filter(i => !c.off?.includes(i.id)).map(i => this.price(i)) }; },
  buy(u, d) {
    const i0 = C.ITEMS.find(x => x.id === d.id); if (!i0 || this.conf().off?.includes(i0.id)) E('yoʻq'); const i = this.price(i0), inv = JSON.parse(u.inv), to = d.to ? this.user(String(d.to)) : null; if (i.k !== 'gift' && inv.includes(i.id)) E('bor'); if (i.k === 'gift' && (!to || to.id === u.id)) E('kimga'); if (u.bit < i.b || u.star < i.s) E('money');
    this.money(u.id, -i.b, -i.s, 'xarid ' + i.id); if (i.k === 'prem') this.q('UPDATE users SET prem=? WHERE id=?', Date.now(), u.id); if (i.k === 'gift') { this.push(to.id, 'gift', u.nick, 'home'); const v = JSON.parse(to.inv); v.push('G:' + i.id + ':' + u.nick.slice(0, 20)); this.q('UPDATE users SET inv=? WHERE id=?', JSON.stringify([...v.filter(x => !x.startsWith('G:')), ...v.filter(x => x.startsWith('G:')).slice(-250)]), to.id); this.send(to.id, { e: 'gift', g: i.id, u: this.pub(u) }); } else { inv.push(i.id); this.q('UPDATE users SET inv=? WHERE id=?', JSON.stringify(inv), u.id); } return { me: this.pub(this.user(u.id), true) };
  },
  rank(u, d) { const r = C.RANKS[int(d.i, 11, 17)], q = C.RENT.find(x => x[0] === +d.days); if (!q) E('yoʻq'); const s = Math.ceil(r[2] * q[1]); if (u.star < s) E('money'); this.money(u.id, 0, -s, 'unvon ' + r[0]); const same = u.rk === int(d.i, 11, 17) && u.rkt > Date.now(); this.q('UPDATE users SET rk=?,rkt=? WHERE id=?', int(d.i, 11, 17), (same ? u.rkt : Date.now()) + q[0] * DAY, u.id); return { me: this.pub(this.user(u.id), true) }; },
  boost(u) { const t = day(), r = this.one('SELECT buy FROM days WHERE uid=? AND day=?', u.id, t); if ((r?.buy || 0) + C.BOOST.n > C.BOOST.max) E('chegara'); if (u.star < C.BOOST.s) E('money'); this.money(u.id, 0, -C.BOOST.s, '⭐ ball'); this.q('INSERT INTO days(uid,day,buy) VALUES(?,?,?) ON CONFLICT(uid,day) DO UPDATE SET buy=buy+excluded.buy', u.id, t, C.BOOST.n); return { me: this.pub(this.user(u.id), true) }; },
  /* VIP ni oʻyin yulduzi bilan sotib olish: kunlik 39, oylik 279, yillik 1988 */
  buyvip(u, d) { const P = { d1: [1, 39], m1: [30, 279], y1: [365, 1988] }[d.p]; if (!P) E('yoʻq'); const [days, s] = P; if (u.star < s) E('money'); this.money(u.id, 0, -s, 'VIP ' + days + ' kun'); const base = u.vip > Date.now() ? u.vip : Date.now(); this.q('UPDATE users SET vip=? WHERE id=?', base + days * DAY, u.id); return { me: this.pub(this.user(u.id), true) }; },
  ucall(u, d) { const x = JSON.parse(u.d || '{}'); x.callw = [0, 1, 2].includes(+d.w) ? +d.w : 0; this.q('UPDATE users SET d=? WHERE id=?', JSON.stringify(x), u.id); return { me: this.pub(this.user(u.id), true) }; },
  shr(u) { const x = JSON.parse(u.d), t = day(); if (x.shr === t) return { bit: 0 }; x.shr = t; this.q('UPDATE users SET d=? WHERE id=?', JSON.stringify(x), u.id); this.money(u.id, C.SHARE, 0, 'ulashish'); this.send(u.id, { e: 'me', me: this.pub(this.user(u.id), true) }); return { bit: C.SHARE }; },
  gift(u, d) {
    const x = JSON.parse(u.d), t = day(); let b = 0; if (d.k === 'day') { if (x.day === t) E('olindi'); x.n = x.day === day(Date.now() - DAY) ? (x.n || 0) % 7 + 1 : 1; x.day = t; b = C.DAILY[x.n - 1] + (u.vip > Date.now() ? this.ecoU(u.id).vip : 0); } else if (d.k === 'box') { if ((x.box || 0) + 4 * 36e5 > Date.now()) E('olindi'); x.box = Date.now(); b = 200 + Math.floor(Math.random() * 9) * 50; } else { const q = C.TASKS.find(y => y[0] === d.k); if (!q || x.td !== t || (x.task?.[q[0]] || 0) < q[1] || x.got?.includes(q[0])) E('erta'); x.got.push(q[0]); b = q[2] + (x.got.length === C.TASKS.length ? 500 : 0); } b = Math.round(b * this.ecoU(u.id).mul);
    this.q('UPDATE users SET d=? WHERE id=?', JSON.stringify(x), u.id); this.money(u.id, b, 0, 'sovgʻa ' + d.k); return { bit: b, me: this.pub(this.user(u.id), true) };
  },
  news() { return { list: this.q('SELECT * FROM news ORDER BY id DESC LIMIT 30') }; },
  led(u) { return { list: this.q('SELECT bit,star,why,t FROM led WHERE uid=? ORDER BY id DESC LIMIT 60', u.id) }; },
  async pay(u, d) {
    const p = C.SKU[d.sku], tok = str(d.token, 1000); if (!p || !tok) E('yoʻq'); if (!this.env.PLAY_SA) E('nopay'); const old = this.one('SELECT * FROM buys WHERE token=?', tok); if (old && !p.sub) { if (old.uid !== u.id) E('band'); return { me: this.pub(u, true) }; }
    const r = await this.play(p.sub ? `subscriptionsv2/tokens/${encodeURIComponent(tok)}` : `products/${encodeURIComponent(d.sku)}/tokens/${encodeURIComponent(tok)}`).catch(() => E('tolov')); let exp = 0;
    if (p.sub) { const l = r.lineItems?.find(x => x.productId === d.sku), ex = exp = l && Date.parse(l.expiryTime); if (!ex || ex < Date.now() || (old && old.uid !== u.id)) E('tolov'); this.q('UPDATE users SET vip=MAX(vip,?) WHERE id=?', ex, u.id); } else { if (r.purchaseState !== 0) E('tolov'); if (this.one('SELECT 1 x FROM buys WHERE token=?', tok)) return {}; this.money(u.id, 0, p.s, 'Google Play ' + d.sku); }
    this.q("INSERT INTO buys VALUES(?,?,?,?,?,'ok',?) ON CONFLICT(token) DO UPDATE SET ex=excluded.ex", tok, u.id, d.sku, r.orderId || r.latestOrderId || '', Date.now(), exp || 0); return { me: this.pub(this.user(u.id), true) };
  }
};
Hub.prototype.rule = function (uid, o) { for (const r of this.rooms.values()) if (r.who?.some(x => x.id === uid)) this.ctx.waitUntil(this.env.TABLE.get(this.env.TABLE.idFromName(r.id)).rule(uid, o).catch(e => console.error('rule', e))); };
Hub.prototype.calln = function (ch) { if (ch?.k !== 'group') return; const n = this.calls?.get(ch.id)?.size || 0; for (const p of this.q('SELECT uid FROM mem WHERE chat=? AND role>=0 LIMIT 300', ch.id)) this.send(p.uid, { e: 'calln', chat: ch.id, n }); };
Hub.prototype.refund = function (t) { for (const p of t.pl) if (p.id && t.fee) this.tpay(t, p.id, t.fee, 'turnir bekor'); if (t.own) this.tpay(t, t.owner, t.own, 'turnir bekor'); t.st = 'done'; t.off = 1; this.saveT(t); this.tell(t, { off: 1 }); };
const uq = d => String(d.id);
const ADM = {
  who: { f(d, s) { return { login: s.login, own: !!s.own, perms: s.perms, all: PERMS }; } },
  home: { f() {
    const t = day(), w = day(Date.now() - 13 * DAY), n = (q, ...a) => this.one(q, ...a).n; return { on: new Set(this.ctx.getWebSockets().map(x => x.deserializeAttachment()?.uid)).size, users: n('SELECT COUNT(*) n FROM users'), new: n('SELECT COUNT(*) n FROM users WHERE created>?', Date.now() - DAY), active: n('SELECT COUNT(*) n FROM days WHERE day=?', t), rooms: this.rooms.size, games: n('SELECT COALESCE(SUM(games),0) n FROM days WHERE day=?', t), app: n('SELECT COUNT(*) n FROM app WHERE st=0'), rep: n('SELECT COUNT(*) n FROM rep WHERE st=0'), buys: n('SELECT COUNT(*) n FROM buys'), buys30: n('SELECT COUNT(*) n FROM buys WHERE t>?', Date.now() - 30 * DAY), bit: n('SELECT COALESCE(SUM(bit),0) n FROM users'), star: n('SELECT COALESCE(SUM(star),0) n FROM users'), size: this.ctx.storage.sql.databaseSize,
      days: this.q('SELECT day,COUNT(*) u,SUM(games) g FROM days WHERE day>=? GROUP BY day ORDER BY day', w), push: n('SELECT COUNT(DISTINCT uid) n FROM push'), sold: this.q('SELECT sku,COUNT(*) n FROM buys WHERE st=\'ok\' AND t>? GROUP BY sku', Date.now() - 30 * DAY) }; } },
  users: { p: 'users', f(d) { const q = str(d.q, 30).replace(/^@/, '').replace(/[%_]/g, ''), o = { seen: 'seen', bit: 'bit', star: 'star', ball: 'ball', created: 'created', prem: 'prem DESC, star' }[d.by] || 'seen'; return { list: this.q(`SELECT * FROM users WHERE (?='' OR nick LIKE ? OR user LIKE ? OR id=?) AND (?=0 OR ban>?) ORDER BY ${o} DESC LIMIT 50 OFFSET ?`, q, `%${q}%`, `%${q}%`, q, d.ban ? 1 : 0, Date.now(), int(d.off, 0, 1e6)).map(u => ({ ...this.pub(u), ban: u.ban, mute: u.mute })) }; } },
  user: { p: 'users', f(d) { const u = this.user(uq(d)); if (!u) E('yoʻq'); return { warns: this.q('SELECT x,by,t,seen FROM warns WHERE uid=? ORDER BY id DESC LIMIT 20', u.id), u: { ...this.pub(u, true), ban: u.ban, adj: u.adj, created: u.created, ref: u.ref }, led: this.q('SELECT * FROM led WHERE uid=? ORDER BY id DESC LIMIT 50', u.id), buys: this.q('SELECT sku,ord,t FROM buys WHERE uid=? ORDER BY t DESC', u.id), days: this.q('SELECT * FROM days WHERE uid=? ORDER BY day DESC LIMIT 14', u.id), rep: this.q('SELECT why,t FROM rep WHERE uid=? ORDER BY id DESC LIMIT 10', u.id) }; } },
  money: { p: 'money', f(d, s) { const b = int(d.bit, -1e12, 1e12, 0), t = int(d.star, -1e9, 1e9, 0), u = this.user(uq(d)); if (!u || (!b && !t)) E('yoʻq'); this.money(u.id, b, t, str(d.why, 80) || 'admin', s.login); this.log(s.login, 'pul', { id: u.id, nick: u.nick, bit: b, star: t }); this.send(u.id, { e: 'me', me: this.pub(this.user(u.id), true) }); } },
  edit: { p: 'stats', f(d, s) {   // statistikani tuzatish: jurnalga yoziladi, foiz qoʻlda qoʻyilsa ⭐ bilan koʻrinadi
    const u = this.user(uq(d)); if (!u) E('yoʻq'); const g = int(d.games ?? u.games, 0, 1e7), w = Math.min(g, int(d.wins ?? u.wins, 0, 1e7)), b = int(d.ball ?? u.ball, 0, 1e9), a = d.adj === null || d.adj === '' ? null : d.adj === undefined ? u.adj : int(d.adj, 0, 100); this.q('UPDATE users SET games=?,wins=?,ball=?,adj=?,best=? WHERE id=?', g, w, b, a, int(d.best ?? u.best, 0, 1e6), u.id); this.log(s.login, 'statistika', { id: u.id, nick: u.nick, edi: [u.games, u.wins, u.ball, u.adj], boʻldi: [g, w, b, a] }); this.send(u.id, { e: 'me', me: this.pub(this.user(u.id), true) }); } },
  day: { p: 'stats', f(d, s) { const x = str(d.day, 10); if (!/^\d{4}-\d\d-\d\d$/.test(x) || !this.user(uq(d))) E('sana'); const n = int(d.buy, 0, 1e7); this.q('INSERT INTO days(uid,day,buy) VALUES(?,?,?) ON CONFLICT(uid,day) DO UPDATE SET buy=excluded.buy', uq(d), x, n); this.log(s.login, '⭐ ball', { id: uq(d), day: x, n }); } },
  vip: { p: 'money', f(d, s) { const n = int(d.days, 0, 3650), u = this.user(uq(d)); if (!u) E('yoʻq'); this.q('UPDATE users SET vip=? WHERE id=?', n ? Math.max(Date.now(), u.vip) + n * DAY : 0, u.id); this.log(s.login, 'vip', { id: u.id, kun: n }); this.send(u.id, { e: 'me', me: this.pub(this.user(u.id), true) }); } },
  rank: { p: 'money', f(d, s) { const n = int(d.days, 0, 3650); this.q('UPDATE users SET rk=?,rkt=? WHERE id=?', int(d.i, 0, 17), n ? Date.now() + n * DAY : 0, uq(d)); this.log(s.login, 'unvon', { id: uq(d), i: d.i, kun: n }); const u = this.user(uq(d)); if (u) this.send(u.id, { e: 'me', me: this.pub(u, true) }); } },
  item: { p: 'money', f(d, s) { const u = this.user(uq(d)), i = C.ITEMS.find(x => x.id === d.item); if (!u || !i) E('yoʻq'); let v = JSON.parse(u.inv); if (i.k === 'prem') this.q('UPDATE users SET prem=? WHERE id=?', d.off ? 0 : Date.now(), u.id); if (d.off && i.k === 'ava' && u.av === i.id.slice(1)) this.q("UPDATE users SET av='10' WHERE id=?", u.id); if (d.off) v = v.filter(x => x !== i.id); else v.push(i.k === 'gift' ? 'G:' + i.id + ':108 (101) Card club' : i.id); this.q('UPDATE users SET inv=? WHERE id=?', JSON.stringify([...new Set(v)]), u.id); this.log(s.login, 'buyum', { id: u.id, item: i.id, off: d.off }); } },
  ban: { p: 'users', f(d, s) { const h = int(d.h, 0, 876000), c = d.k === 'mute' ? 'mute' : 'ban', t = h ? Date.now() + h * 36e5 : 0; this.q(`UPDATE users SET ${c}=? WHERE id=?`, t, uq(d)); this.log(s.login, c === 'ban' ? 'blok' : 'jim', { id: uq(d), soat: h, why: str(d.why, 100) }); if (c === 'ban' && t) this.rule(uq(d), { ban: 1 }); if (c === 'ban' && t) for (const w of this.ctx.getWebSockets(uq(d))) w.close(4003, 'ban'); } },
  nick: { p: 'users', f(d, s) { const n = str(d.nick, 20); if (!n) E('nom'); this.q("UPDATE users SET nick=?, av=CASE WHEN ? THEN '10' ELSE av END WHERE id=?", n, d.av ? 1 : 0, uq(d)); this.log(s.login, 'nik', { id: uq(d), n, av: !!d.av }); } },
  wipe: { p: 'own', async f(d, s) { await this.wipe(uq(d)); this.log(s.login, 'hisob oʻchdi', { id: uq(d) }); } },
  apps: { p: 'users', f(d) { return { list: this.q('SELECT a.*,u.nick FROM app a LEFT JOIN users u ON u.id=a.uid WHERE a.st=? ORDER BY a.id DESC LIMIT 100', d.done ? 1 : 0) }; } },
  reply: { p: 'users', f(d, s) { const a = this.one('SELECT * FROM app WHERE id=?', int(d.id, 0, 9e15)); if (!a) E('yoʻq'); const x = str(d.x, 1000); this.q('UPDATE app SET reply=?,st=1 WHERE id=?', x, a.id); this.log(s.login, 'javob', { id: a.id }); this.send(a.uid, { e: 'reply', x }); this.push(a.uid, 'reply', '', 'dev', x.slice(0, 140)); } },
  reps: { p: 'chat', f(d) { return { list: this.q('SELECT r.*,a.nick bn,b.nick un,b.av uav,b.ban uban,(SELECT COUNT(*) FROM warns WHERE uid=r.uid) wn,(SELECT COUNT(*) FROM rep WHERE uid=r.uid) rn,m.x,m.k,m.m,m.del FROM rep r LEFT JOIN users a ON a.id=r.by LEFT JOIN users b ON b.id=r.uid LEFT JOIN msgs m ON m.id=r.msg WHERE r.st=? ORDER BY r.id DESC LIMIT 100', d.done ? 1 : 0) }; } },
  repdone: { p: 'chat', f(d, s) { const r = this.one('SELECT * FROM rep WHERE id=?', int(d.id, 0, 9e15)); if (!r) E('yoʻq'); this.q('UPDATE rep SET st=1 WHERE id=?', r.id); if (d.del && r.msg) { this.q('UPDATE msgs SET del=1 WHERE id=?', r.msg); const m = this.one('SELECT chat FROM msgs WHERE id=?', r.msg); for (const p of this.q('SELECT uid FROM mem WHERE chat=?', m.chat)) this.send(p.uid, { e: 'unsay', chat: m.chat, id: r.msg }); } this.log(s.login, 'shikoyat', { id: r.id, del: !!d.del }); } },
  /* Jonli: kim qayerda, kamera va mikrofon holati */
  live: { p: 'chat', f() { const on = [...new Set(this.ctx.getWebSockets().map(w => w.deserializeAttachment()?.uid).filter(Boolean))], at = new Map(); for (const r of this.rooms.values()) for (const x of r.who || []) at.set(x.id, { r: r.id, mic: x.mic, cam: x.cam }); for (const [c, s] of this.calls || []) for (const x of s) { const z = this.cst?.get(c + '|' + x) || {}; at.set(x, { c: 1, mic: z.mic, cam: z.cam }); } return { n: on.length, list: on.slice(0, 400).map(id => { const u = this.user(id), a = at.get(id) || {}; return u && { id, nick: u.nick, av: u.av, prem: !!u.prem, emo: u.emo, lim: JSON.parse(u.lim || '{}'), mute: u.mute, ...a }; }).filter(Boolean).sort((a, b) => (b.cam ? 2 : 0) + (b.mic ? 1 : 0) - (a.cam ? 2 : 0) - (a.mic ? 1 : 0)), rooms: [...this.rooms.values()], calls: [...this.calls || []].map(([c, s]) => ({ id: c, n: s.size, k: c.includes(':') ? 'dm' : 'group', name: c.includes(':') ? c.split(':').map(x => this.user(x)?.nick || '?').join(' ↔ ') : this.one('SELECT name FROM chats WHERE id=?', c)?.name })) }; } },
  look: { p: 'chat', async f(d, s) { const id = uq(d); if (!this.rooms.has(id)) E('yoʻq'); if (!d.again) this.log(s.login, 'stolni ochiq kuzatdi', { id }); return { t: await this.env.TABLE.get(this.env.TABLE.idFromName(id)).look() }; } },
  lim: { p: 'chat', f(d, s) { const u = this.user(uq(d)), k = d.k === 'cam' ? 'cam' : 'mic'; if (!u) E('yoʻq'); const L = JSON.parse(u.lim || '{}'); L[k] = d.h ? Date.now() + int(d.h, 1, 876000) * 36e5 : 0; this.q('UPDATE users SET lim=? WHERE id=?', JSON.stringify(L), u.id); this.log(s.login, k === 'cam' ? 'kamera taqiqi' : 'mikrofon taqiqi', { id: u.id, soat: d.h || 0 }); this.send(u.id, { e: 'lim', lim: L }); this.rule(u.id, { lim: L }); } },
  warn: { p: 'chat', f(d, s) { const u = this.user(uq(d)), x = str(d.x, 400); if (!u || !x) E('nom'); this.q('INSERT INTO warns(uid,x,by,t) VALUES(?,?,?,?)', u.id, x, s.login, Date.now()); this.log(s.login, 'ogohlantirish', { id: u.id, x }); this.send(u.id, { e: 'warn', x }); this.push(u.id, null, '108 (101) Card club', 'home', x.slice(0, 140)); return { n: this.one('SELECT COUNT(*) n FROM warns WHERE uid=?', u.id).n }; } },
  /* faqat ochiq guruh va kanallar; yopiq guruh va lichka shikoyatsiz koʻrinmaydi */
  pubmsgs: { p: 'chat', f(d) { const c = this.one("SELECT * FROM chats WHERE id=? AND open=1 AND k<>'dm'", uq(d)); if (!c) E('yopiq'); return { name: c.name, list: this.q('SELECT x.id,x.uid,x.k,x.x,x.m,x.t,x.del,u.nick FROM msgs x LEFT JOIN users u ON u.id=x.uid WHERE x.chat=? ORDER BY x.id DESC LIMIT 100', c.id) }; } },
  delmsg: { p: 'chat', f(d, s) { const m = this.one("SELECT x.id,x.chat FROM msgs x JOIN chats c ON c.id=x.chat WHERE x.id=? AND c.open=1", int(d.id, 0, 9e15)); if (!m) E('yoʻq'); this.q('UPDATE msgs SET del=1 WHERE id=?', m.id); for (const p of this.q('SELECT uid FROM mem WHERE chat=?', m.chat)) this.send(p.uid, { e: 'unsay', chat: m.chat, id: m.id }); this.log(s.login, 'xabar oʻchdi', { id: m.id }); } },
  chats: { p: 'chat', f(d) { const q = str(d.q, 30).replace(/[%_]/g, ''); return { list: this.q("SELECT c.id,c.k,c.name,c.open,c.t,u.nick owner,(SELECT COUNT(*) FROM mem WHERE chat=c.id) n FROM chats c LEFT JOIN users u ON u.id=c.owner WHERE c.k<>'dm' AND (?='' OR c.name LIKE ?) ORDER BY n DESC LIMIT 100", q, `%${q}%`) }; } },
  delchat: { p: 'chat', f(d, s) { for (const t of ['mem', 'msgs']) this.q(`DELETE FROM ${t} WHERE chat=?`, uq(d)); this.q('DELETE FROM chats WHERE id=?', uq(d)); this.log(s.login, 'guruh oʻchdi', { id: uq(d) }); } },
  news: { f() { return { list: this.q('SELECT * FROM news ORDER BY id DESC LIMIT 50') }; } },
  mknews: { p: 'news', f(d, s) { const t = str(d.title, 100); if (!t) E('nom'); this.q('INSERT INTO news(title,body,img,t) VALUES(?,?,?,?)', t, str(d.body, 4000), /^[a-f0-9]{24}$/.test(d.img || '') ? d.img : '', Date.now()); this.log(s.login, 'yangilik', t); for (const w of this.ctx.getWebSockets()) try { w.send(JSON.stringify({ e: 'news', title: t })); } catch { } if (d.push) this.ctx.waitUntil(this.blast(t, str(d.body, 140), 'news')); } },
  blast: { p: 'news', async f(d, s) { const t = str(d.title, 80); if (!t) E('nom'); await this.blast(t, str(d.body, 200), str(d.go, 20) || 'home'); this.log(s.login, 'hammaga xabar', t); return { n: this.one('SELECT COUNT(DISTINCT uid) n FROM push').n }; } },
  killroom: { p: 'tours', async f(d, s) { const id = uq(d); if (!this.rooms.has(id)) E('yoʻq'); this.ctx.waitUntil(this.env.TABLE.get(this.env.TABLE.idFromName(id)).kill()); this.log(s.login, 'stol yopildi', { id }); } },
  seteco: { p: 'own', f(d, s) { const c = this.conf(); c.eco = { ...(c.eco || {}), start: int(d.start, 0, 1e9), free: int(d.free, 0, 1e6), vip: int(d.vip, 0, 1e7), org: int(d.org, 0, 100), rate: int(d.rate, 1, 1e6, 1000) }; c.stop = str(d.stop, 200); this.setkv('conf', c); this.log(s.login, 'iqtisod', { ...c.eco, stop: c.stop }); for (const w of this.ctx.getWebSockets()) try { w.send(JSON.stringify({ e: 'conf', conf: this.cconf(w.deserializeAttachment()?.uid) })); } catch { } } },
  sync: { p: 'money', async f(d, s) { if (!this.env.PLAY_SA) E('nopay'); const n = await this.playSync(); this.log(s.login, 'Play bilan solishtirdi', { qaytgan: n || 0 }); return { n: n || 0 }; } },
  csv: { p: 'users', f(d) { return { list: this.q('SELECT id,nick,user,gender,age,region,games,wins,ball,bit,star,vip,prem,created,seen FROM users ORDER BY created LIMIT 20000') }; } },
  delnews: { p: 'news', f(d, s) { this.q('DELETE FROM news WHERE id=?', int(d.id, 0, 9e15)); this.log(s.login, 'yangilik oʻchdi', { id: d.id }); } },
  tours: { p: 'tours', f() { return { list: this.q('SELECT j FROM tours ORDER BY t DESC LIMIT 60').map(x => { const t = JSON.parse(x.j); return { id: t.id, name: t.name, st: t.st, n: t.pl.length, max: t.max, prize: t.prize, owner: this.user(t.owner)?.nick, off: t.off }; }), rooms: [...this.rooms.values()] }; } },
  killtour: { p: 'tours', f(d, s) { const t = this.tour(uq(d)); if (!t || t.st !== 'lobby') E('yoʻq'); this.refund(t); this.log(s.login, 'turnir bekor', { id: t.id }); } },
  shop: { p: 'shop', f() { const c = this.conf(); return { items: C.ITEMS.map(i => ({ ...this.price(i), off: !!c.off?.includes(i.id) })), sku: C.SKU }; } },
  price: { p: 'shop', f(d, s) { if (!C.ITEMS.some(i => i.id === d.id)) E('yoʻq'); const c = this.conf(); c.shop = { ...c.shop, [d.id]: { b: int(d.b, 0, 1e9, 0), s: int(d.s, 0, 1e7, 0) } }; c.off = (c.off || []).filter(x => x !== d.id); if (d.off) c.off.push(d.id); this.setkv('conf', c); this.log(s.login, 'narx', { id: d.id, b: d.b, s: d.s, off: d.off }); } },
  buys: { p: 'money', f() { return { list: this.q('SELECT b.sku,b.ord,b.t,b.uid,b.st,b.ex,u.nick FROM buys b LEFT JOIN users u ON u.id=b.uid ORDER BY b.t DESC LIMIT 200'), by: this.q("SELECT sku,COUNT(*) n FROM buys WHERE t>? GROUP BY sku", Date.now() - 30 * DAY) }; } },
  conf: { f() { return { conf: this.conf(), eco: this.eco(), set: { google: !!this.env.GOOGLE_CLIENT_ID, pay: !!this.env.PLAY_SA, push: !!this.env.FCM_SA, sfu: !!this.env.SFU_APP_ID, turn: !!this.env.TURN_KEY_ID, yt: !!this.env.YT_KEY, tg: !!this.tok } }; } },
  setconf: { p: 'own', f(d, s) { const c = this.conf(); c.last = int(d.last, 0, 1e9, 0); c.min = int(d.min, 0, 1e9, 0); c.note = str(d.note, 200); c.pub = d.pub ? 1 : 0; this.setkv('conf', c); this.log(s.login, 'sozlama', c); for (const w of this.ctx.getWebSockets()) try { w.send(JSON.stringify({ e: 'conf', conf: this.cconf(w.deserializeAttachment()?.uid) })); } catch { } } },
  staff: { p: 'own', f() { return { list: this.q('SELECT login,perms,t,off FROM staff ORDER BY t').map(x => ({ ...x, perms: JSON.parse(x.perms) })), all: PERMS }; } },
  mkstaff: { p: 'own', async f(d, s) { const l = str(d.login, 30).toLowerCase(); if (!/^[a-z0-9_]{3,30}$/.test(l) || l === 'egasi') E('login'); const pr = JSON.stringify((d.perms || []).filter(x => PERMS.includes(x))), old = this.one('SELECT 1 x FROM staff WHERE login=?', l); if (d.pass) { if (String(d.pass).length < 8) E('qisqa'); const salt = rid(8), h = await pw(String(d.pass), salt); this.q('INSERT INTO staff VALUES(?,?,?,?,?,0) ON CONFLICT(login) DO UPDATE SET h=excluded.h,salt=excluded.salt,perms=excluded.perms,off=0', l, h, salt, pr, Date.now()); this.q('DELETE FROM sess WHERE login=?', l); } else { if (!old) E('qisqa'); this.q('UPDATE staff SET perms=? WHERE login=?', pr, l); } this.log(s.login, 'xodim', { l, perms: pr }); } },
  delstaff: { p: 'own', f(d, s) { this.q('DELETE FROM staff WHERE login=?', str(d.login, 30)); this.q('DELETE FROM sess WHERE login=?', str(d.login, 30)); this.log(s.login, 'xodim oʻchdi', d.login); } },
  audit: { p: 'own', f(d) { return { list: this.q('SELECT * FROM audit ORDER BY id DESC LIMIT 100 OFFSET ?', int(d.off, 0, 1e6)) }; } }
};
install(Hub, API, ADM);
v15Install(Hub, API); v16Install(Hub, API, ADM); tgInstall(Hub, API, ADM); tggInstall(Hub, API, ADM); v17Install(Hub, API, ADM); v18Install(Hub, API, ADM); v20Install(Hub, API, ADM); otaInstall(Hub, API, ADM); uiInstall(Hub, API, ADM); tg20Install(Hub, API, ADM); omInstall(Hub, API, ADM); v21Install(Hub, API, ADM); v22Install(Hub, API, ADM); v23Install(Hub, API, ADM); v24Install(Hub, API, ADM); v25Install(Hub, API, ADM); v26Install(Hub, API, ADM); v27Install(Hub, API, ADM); v28Install(Hub, API, ADM); v29Install(Hub, API, ADM); v30Install(Hub, API, ADM); v31Install(Hub, API, ADM); v32Install(Hub, API, ADM, pw); v33Install(Hub, API, ADM); v34Install(Hub, API); v36Install(Hub, API, ADM); v37Install(Hub, API, ADM);
