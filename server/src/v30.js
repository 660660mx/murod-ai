/* Oʻyinchi anketasi (majburiy: yil, jins, davlat, viloyat) va uning tahlili: dunyo xaritasi, yosh, jins, hudud */
import '../../www/js/geo.js';
import { str, int, day } from './util.js';
const DAY = 864e5, E = e => { throw { err: e }; }, G = globalThis.GEO108, YR = () => +day().slice(0, 4);
/* yosh guruhlari: [belgi, dan, gacha] */
export const AGES = [['18–24', 18, 24], ['25–34', 25, 34], ['35–44', 35, 44], ['45–54', 45, 54], ['55–64', 55, 64], ['65+', 65, 120]];
export function v30Schema(sql) { for (const x of ['byr INT DEFAULT 0', "co TEXT DEFAULT ''", "rg TEXT DEFAULT ''", 'anqt INT DEFAULT 0']) try { sql.exec('ALTER TABLE users ADD COLUMN ' + x); } catch { } sql.exec('CREATE INDEX IF NOT EXISTS us_geo ON users(co, rg) WHERE anqt>0'); }
/* segment sharti: {co, rg, gen, age} -> [SQL, parametrlar]. Faqat tekshirilgan qiymatlar oʻtadi */
export const segW = (f, t = '') => { const W = [], a = []; f = f && typeof f === 'object' ? f : {}; if (Object.hasOwn(G, f.co || '')) { W.push(t + 'co=?'); a.push(f.co); if (f.rg && G[f.co].some(x => x[0] === f.rg)) { W.push(t + 'rg=?'); a.push(f.rg); } } if (f.gen === 'm' || f.gen === 'f') { W.push(t + 'gender=? AND ' + t + 'anqt>0'); a.push(f.gen); } const g = AGES.find(x => x[0] === f.age); if (g) { W.push(`${t}byr BETWEEN ? AND ?`); a.push(YR() - g[2], YR() - g[1]); } return [W.join(' AND '), a]; };
export function v30Install(Hub, API, ADM) {
  const P = Hub.prototype, N = (h, q, ...a) => h.one(q, ...a)?.n ?? 0;
  const pb = P.pub; P.pub = function (u, full) { const r = pb.call(this, u, full); if (full) Object.assign(r, { anq: u.anqt ? 1 : 0, byr: u.byr, co: u.co, rg: u.rg, age: u.byr ? YR() - u.byr : u.age }); return r; };
  const cc = P.cconf; P.cconf = function (uid) { return { ...cc.call(this, uid), anq: this.env.ANQ_OFF || this.conf().anq === 0 ? 0 : 1 }; };
  API.anq = function (u, d) {
    this.limit('anq' + u.id, 20, 36e5); const y = int(d.byr, 1900, 2100, 0), g = d.gender, L = Object.hasOwn(G, String(d.co)) ? G[d.co] : null, r = L?.find(x => x[0] === d.rg); if (!y || !['m', 'f'].includes(g) || !L || !r) E('anketa'); if (YR() - y < 18) E('yosh18'); if (YR() - y > 110) E('anketa');
    this.q('UPDATE users SET byr=?,age=?,gender=?,co=?,rg=?,region=?,anqt=CASE WHEN anqt>0 THEN anqt ELSE ? END WHERE id=?', y, YR() - y, g, d.co, d.rg, str(d.co === 'UZ' ? r[1] : `${r[1]}, ${d.co}`, 30), Date.now(), u.id); return { me: this.pub(this.user(u.id), true) }; };
  /* anketa toʻlgach, yosh va hudud faqat anketa orqali oʻzgaradi */
  const sv = API.save; API.save = function (u, d) { if (u.anqt) { d = { ...d }; delete d.age; delete d.region; if (d.gender === '') delete d.gender; } return sv.call(this, u, d); };

  ADM.cgeo = { p: 'stats', f(d) {
    const T = Date.now(), act = int(d.act, 0, 365, 0), [w0, a0] = segW(d.f), w = `anqt>0${w0 ? ' AND ' + w0 : ''}${act ? ' AND seen>?' : ''}`, a = [...a0, ...(act ? [T - act * DAY] : [])], y = YR(), AG = `CASE ${AGES.map(([n, x, z]) => `WHEN ${y}-byr BETWEEN ${x} AND ${z} THEN '${n}'`).join(' ')} ELSE '?' END`;
    const pts = this.q(`SELECT co,rg,COUNT(*) n,SUM(gender='m') m,SUM(gender='f') f,ROUND(AVG(${y}-byr),1) age,SUM(seen>?) act,SUM(games) games,ROUND(SUM(wins)*100.0/MAX(1,SUM(games)),1) wp,SUM(anqt>?) new FROM users WHERE ${w} GROUP BY co,rg ORDER BY n DESC`, T - 7 * DAY, T - DAY, ...a);
    return { pts, ages: this.q(`SELECT ${AG} k,gender g,COUNT(*) n FROM users WHERE ${w} GROUP BY 1,2`, ...a), cross: this.q(`SELECT co,rg,${AG} k,COUNT(*) n FROM users WHERE ${w} GROUP BY 1,2,3`, ...a), tot: this.one('SELECT COUNT(*) n,COALESCE(SUM(anqt>0),0) a,COALESCE(SUM(seen>?),0) s,COALESCE(SUM(seen>? AND anqt>0),0) sa FROM users', T - 7 * DAY, T - 7 * DAY), days: this.q('SELECT CAST((anqt+18000000)/86400000 AS INT) d,COUNT(*) n FROM users WHERE anqt>? GROUP BY d ORDER BY d', T - 30 * DAY), on: this.conf().anq === 0 ? 0 : 1, names: AGES.map(x => x[0]) }; } };
  ADM.cgeop = { p: 'users', f(d) { const [w0, a] = segW(d.f), w = `anqt>0${w0 ? ' AND ' + w0 : ''}`, off = int(d.off, 0, 1e6, 0); return { n: N(this, `SELECT COUNT(*) n FROM users WHERE ${w}`, ...a), list: this.q(`SELECT id,nick,av,gender,byr,co,rg,games,wins,seen,anqt FROM users WHERE ${w} ORDER BY ${d.by === 'new' ? 'anqt' : 'seen'} DESC LIMIT 40 OFFSET ?`, ...a, off).map(u => ({ ...u, age: YR() - u.byr, on: this.online(u.id) ? 1 : 0 })) }; } };
  ADM.cgeoset = { p: 'own', f(d, s) { const c = this.conf(); if (d.on) delete c.anq; else c.anq = 0; this.setkv('conf', c); this.log(s.login, d.on ? 'anketa majburiy qilindi' : 'anketa majburiyligi oʻchirildi', ''); } };
}
