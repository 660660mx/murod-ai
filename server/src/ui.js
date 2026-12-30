/* 1.7: koʻrinish va sozlamalar admin paneldan: hammaga, guruhga yoki bitta oʻyinchiga; vaqti bilan. Ommaviy amallar. Oʻyin qoidalari */
import { str, int, rid } from './util.js';
const E = e => { throw { err: e }; }, DAY = 864e5, LN = ['uz', 'ru', 'en', 'ko', 'de'], C = globalThis.CAT;
export const HID = ['quick', 'mis', 'near', 'champs', 'tours', 'friends', 'leader', 'ach', 'items', 'sponsors', 'news', 'gifts', 'open', 'priv', 'create', 'rank', 'music', 'voice', 'hands'], STK = ['bot', 'g', 'c', 'inv', 'adm', 'rob', 'x'], ICN = ['bot', 'two', 'send', 'addp', 'chat', 'globe', 'note', 'flag', 'ring', 'phone', 'cam', 'find', 'smile', 'plus', 'qr'];
const PAGES = ['home', 'quick', 'mis', 'near', 'champs', 'tours', 'mktour', 'friends', 'leader', 'ach', 'items', 'sponsors', 'news', 'gifts', 'sup', 'rules', 'settings', 'create', 'open', 'inst', 'robo', 'robocall', 'avatars', 'pul', 'phone'];
const goOk = x => { const s = str(x, 300); if (!s) return ''; if (PAGES.includes(s)) return s; try { const u = new URL(s); return u.protocol === 'https:' ? u.href : ''; } catch { return ''; } }, img = x => /^[a-f0-9]{24}$/.test(x || '') ? x : '', col = x => /^#[0-9a-f]{6}$/i.test(x || '') ? x : '';
export function uiSchema(sql) { sql.exec("CREATE TABLE IF NOT EXISTS ui(id TEXT PRIMARY KEY, name TEXT, who TEXT, j TEXT, a INT DEFAULT 0, b INT DEFAULT 0, st INT DEFAULT 1, t INT, by TEXT DEFAULT '')"); }
/* faqat maʼlum maydonlar saqlanadi: notoʻgʻri qiymat oʻyinni buzmasin */
export function clean(j) {
  const o = {}; j = j && typeof j === 'object' ? j : {};
  if (Array.isArray(j.strip)) o.strip = j.strip.slice(0, 10).filter(x => STK.includes(x?.k)).map(x => ({ k: x.k, on: x.on ? 1 : 0, n: str(x.n, 16), u: goOk(x.u), ic: ICN.includes(x.ic) ? x.ic : '' })).filter(x => x.k !== 'x' || x.n && x.u);
  if (Array.isArray(j.hide)) o.hide = [...new Set(j.hide.filter(x => HID.includes(x)))];
  if (j.txt) { o.txt = {}; for (const [k, v] of Object.entries(j.txt).slice(0, 300)) if (/^[A-Za-z]\w{0,15}$/.test(k)) { const z = {}; for (const l of LN) if (typeof v?.[l] === 'string' && v[l].trim()) z[l] = str(v[l], 800); if (Object.keys(z).length) o.txt[k] = z; } }
  if (j.css) { o.css = {}; for (const k of ['acc', 'felt']) if (col(j.css[k])) o.css[k] = j.css[k]; if (img(j.css.bg)) o.css.bg = j.css.bg; }
  if (j.pop && str(j.pop.t, 100)) o.pop = { id: str(j.pop.id, 12) || rid(4), t: str(j.pop.t, 100), x: str(j.pop.x, 1000), img: img(j.pop.img), b: str(j.pop.b, 30), go: goOk(j.pop.go), f: ['once', 'day', 'open'].includes(j.pop.f) ? j.pop.f : 'once' };
  if (j.card && str(j.card.t, 60)) o.card = { t: str(j.card.t, 60), x: str(j.card.x, 160), img: img(j.card.img), go: goOk(j.card.go) };
  if (j.eco) { o.eco = {}; const m = +j.eco.mul; if (m > 0 && m <= 10 && m !== 1) o.eco.mul = Math.round(m * 100) / 100; if (j.eco.free !== '' && j.eco.free != null) o.eco.free = int(j.eco.free, 0, 1e6); if (j.eco.vip !== '' && j.eco.vip != null) o.eco.vip = int(j.eco.vip, 0, 1e7); }
  for (const k of Object.keys(o)) if (k !== 'strip' && typeof o[k] === 'object' && !Object.keys(o[k]).length && !Array.isArray(o[k])) delete o[k]; return o;
}
/* kimga: SQL sharti va qiymatlari */
export const WHO = { all: () => ['1=1'], ids: w => [`id IN (${w.v.map(() => '?').join(',')})`, ...w.v], vip: () => ['vip>?', Date.now()], novip: () => ['vip<=?', Date.now()], prem: () => ['prem>0'], lang: w => ['lang=?', w.v], new: w => ['created>?', Date.now() - w.v * DAY], idle: w => ['seen<?', Date.now() - w.v * DAY], act: w => ['seen>?', Date.now() - w.v * DAY], few: w => ['games<?', w.v], many: w => ['games>=?', w.v], tg: () => ["id IN (SELECT uid FROM tg WHERE uid<>'')"], poor: w => ['bit<?', w.v] };
export const who = w => { const k = w?.k; if (!Object.hasOwn(WHO, k || '')) E('kimga'); if (k === 'ids') { const v = [...new Set((Array.isArray(w.v) ? w.v : []).map(x => String(x).replace(/\D/g, '')).filter(Boolean))].slice(0, 90); if (!v.length) E('kimga'); return { k, v }; } if (k === 'lang') return { k, v: LN.includes(w.v) ? w.v : 'uz' }; if (['new', 'idle', 'act'].includes(k)) return { k, v: int(w.v, 1, 3650, 7) }; if (['few', 'many', 'poor'].includes(k)) return { k, v: int(w.v, 0, 1e9, 10) }; return { k }; };
export function uiInstall(Hub, API, ADM) {
  const P = Hub.prototype, rules = h => h.uiR ||= h.q('SELECT * FROM ui WHERE st=1').map(r => ({ ...r, who: JSON.parse(r.who), j: JSON.parse(r.j) })), RKN = { all: 0, ids: 9 };
  const hit = (h, uid, w) => { if (w.k === 'all') return true; if (!uid) return false; if (w.k === 'ids') return w.v.includes(uid); const [q, ...a] = WHO[w.k](w); return !!h.one(`SELECT 1 x FROM users WHERE id=? AND ${q}`, uid, ...a); };
  /* umumiysi avval, shaxsiysi oxirida: shaxsiysi ustun turadi */
  P.uiFor = function (uid) { const t = Date.now(), o = {}; for (const r of rules(this).filter(r => r.a <= t && (!r.b || r.b > t)).sort((x, y) => (RKN[x.who.k] ?? 5) - (RKN[y.who.k] ?? 5) || x.t - y.t)) { if (!hit(this, uid, r.who)) continue; const j = r.j; if (j.strip) o.strip = j.strip; if (j.hide) o.hide = [...new Set([...(o.hide || []), ...j.hide])]; for (const k of ['txt', 'css', 'eco']) if (j[k]) o[k] = { ...(o[k] || {}), ...j[k] }; for (const k of ['pop', 'card']) if (j[k]) o[k] = j[k]; } return o; };
  P.ecoU = function (uid) { return { mul: 1, ...this.eco(), ...(this.uiFor(uid).eco || {}) }; };
  const cc = P.cconf; P.cconf = function (uid) { const c = cc.call(this, uid); c.ui = this.uiFor(uid); if (c.ui.eco) { c.eco = { ...c.eco, ...c.ui.eco }; delete c.ui.eco; } return c; };
  P.uiNext = function () { const t = Date.now(); let n = Infinity; for (const r of rules(this)) for (const x of [r.a, r.b]) if (x > t) n = Math.min(n, x); return n; };
  P.uiTick = function () { const n = this.kv('uiT', 0), t = Date.now(); if (n && n <= t) { this.setkv('uiT', 0); this.otaTell(); } const x = this.uiNext(); if (x !== Infinity && this.kv('uiT', 0) !== x) this.setkv('uiT', x); return x === Infinity ? t + 6 * 36e5 : x + 200; };
  const chg = h => { h.uiR = null; h.otaTell(); const n = h.uiNext(); h.setkv('uiT', n === Infinity ? 0 : n); if (n !== Infinity) h.wake(n + 200); };
  const cnt = (h, w) => { const [q, ...a] = WHO[w.k](w); return h.one(`SELECT COUNT(*) n FROM users WHERE ban<? AND ${q}`, Date.now(), ...a).n; };
  ADM.uis = { p: 'own', f() { return { HID, ICN, PAGES, game: this.gconf(), list: this.q('SELECT * FROM ui ORDER BY t DESC').map(r => { const w = JSON.parse(r.who); return { ...r, who: w, j: JSON.parse(r.j), n: cnt(this, w), names: w.k === 'ids' ? w.v.slice(0, 5).map(x => this.user(x)?.nick || x) : null }; }) }; } };
  ADM.uiput = { p: 'own', f(d, s) { const w = who(d.who), j = clean(d.j), id = /^[a-z0-9]{8}$/.test(d.id || '') ? d.id : rid(4), a = int(d.a, 0, 4e12, 0), b = int(d.b, 0, 4e12, 0); if (b && b <= Math.max(a, Date.now())) E('vaqt'); if (!Object.keys(j).length) E('boʻsh'); this.q('INSERT INTO ui VALUES(?,?,?,?,?,?,?,?,?) ON CONFLICT(id) DO UPDATE SET name=excluded.name,who=excluded.who,j=excluded.j,a=excluded.a,b=excluded.b,st=excluded.st,t=excluded.t,by=excluded.by', id, str(d.name, 50) || 'Sozlama', JSON.stringify(w), JSON.stringify(j), a, b, d.st === 0 ? 0 : 1, Date.now(), s.login); this.log(s.login, 'koʻrinish sozlamasi', { id, name: d.name, kimga: w, nima: Object.keys(j) }); chg(this); return { id, n: cnt(this, w) }; } };
  ADM.uion = { p: 'own', f(d, s) { this.q('UPDATE ui SET st=? WHERE id=?', d.on ? 1 : 0, str(d.id, 10)); this.log(s.login, d.on ? 'sozlama yoqildi' : 'sozlama oʻchirildi', { id: d.id }); chg(this); } };
  ADM.uidel = { p: 'own', f(d, s) { const r = this.one('SELECT * FROM ui WHERE id=?', str(d.id, 10)); if (!r) E('yoʻq'); this.trash?.('Sozlama: ' + r.name, 'ui', r); this.q('DELETE FROM ui WHERE id=?', r.id); this.log(s.login, 'sozlama oʻchirib tashlandi', { id: r.id, name: r.name }); chg(this); } };
  ADM.uicnt = { p: 'own', f(d) { return { n: cnt(this, who(d.who)) }; } };

  /* ---- oʻyin qoidalari: yangi ochilgan stollarga ---- */
  const G0 = { turn: 30, wait: 15, max: 0, deal: 5 }; P.gconf = function () { return { ...G0, ...(this.conf().game || {}) }; };
  ADM.setgame = { p: 'own', f(d, s) { const c = this.conf(); c.game = { turn: int(d.turn, 10, 180, 30), wait: int(d.wait, 3, 60, 9), max: int(d.max, 0, 1e9, 0), deal: int(d.deal, 5, 10, 5) }; this.setkv('conf', c); this.log(s.login, 'oʻyin qoidalari', c.game); this.otaTell(); return c.game; } };
  const mk = API.mk; API.mk = function (u, d) { const m = this.gconf().max; if (m && d.cur !== 's' && +d.stake > m) E('tikmax'); return mk.call(this, u, d); };

  /* ---- ommaviy amal: tanlangan odamlarning hammasiga birdan ---- */
  const ACT = { bit: 'pul', star: 'yulduz', vip: 'VIP kun', msg: 'xabar', item: 'buyum', mute: 'yozish taqiqi' };
  ADM.mass = { p: 'own', f(d, s) {
    const w = who(d.who), k = d.act; if (!Object.hasOwn(ACT, k)) E('yoʻq'); if (d.dry) return { n: cnt(this, w) }; this.need(s); const t = Date.now(), [q, ...a] = WHO[w.k](w), L = this.q(`SELECT id FROM users WHERE ban<? AND ${q}`, t, ...a).map(x => x.id), why = str(d.why, 80) || 'admin', v = k === 'msg' ? str(d.v, 1500) : k === 'item' ? C.ITEMS.find(x => x.id === d.v && !['gift', 'prem'].includes(x.k)) : int(d.v, -1e9, 1e9, 0); if (!v && !(k === 'mute' && +d.v === 0)) E('boʻsh');
    for (const id of L) { if (k === 'bit' || k === 'star') this.money(id, k === 'bit' ? v : 0, k === 'star' ? v : 0, why, s.login); if (k === 'vip') this.q('UPDATE users SET vip=MAX(vip,?)+? WHERE id=?', t, Math.max(1, v) * DAY, id); if (k === 'mute') this.q('UPDATE users SET mute=? WHERE id=?', v > 0 ? t + v * 36e5 : 0, id); if (k === 'item') { const i = JSON.parse(this.user(id).inv); if (!i.includes(v.id)) { i.push(v.id); this.q('UPDATE users SET inv=? WHERE id=?', JSON.stringify(i), id); } }
      if (k === 'msg') { this.q('INSERT INTO sup(uid,adm,k,x,t) VALUES(?,?,?,?,?)', id, s.login, 'javob', v, t); this.send(id, { e: 'sup', x: v.slice(0, 120) }); this.q('INSERT INTO pq(uid,title,body,go) VALUES(?,?,?,?)', id, '108 (101) Card club', v.slice(0, 180), 'sup'); } else if (this.online(id)) this.send(id, { e: 'me', me: this.pub(this.user(id), true) }); }
    if (k === 'msg') this.wake(t + 500); this.log(s.login, 'ommaviy: ' + ACT[k], { kimga: w, nechta: L.length, v: k === 'item' ? v.id : v }); return { n: L.length }; } };
}
