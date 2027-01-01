/* 2.5: robot admin bilan suhbat yozuvi (faqat rozilik bilan, 30 kun) va reklama joylari.
   Yozuvni faqat egasi koʻradi: fayl ochiq havola bilan berilmaydi, seans kaliti soʻraladi. */
import { str, int } from './util.js';
import { who, WHO } from './ui.js';
import { yoshi } from './kim.js';
const E = e => { throw { err: e }; }, DAY = 864e5, KUN = 30, MXB = 26e6, JAMI = 12e8, pj = (x, d) => { try { return JSON.parse(x) ?? d; } catch { return d; } };
export function v36Schema(sql) {
  sql.exec("CREATE TABLE IF NOT EXISTS yoz(s TEXT PRIMARY KEY, uid TEXT, t INT, dur INT DEFAULT 0, n INT DEFAULT 0, ty TEXT, l TEXT DEFAULT '', v TEXT DEFAULT '', log TEXT DEFAULT '[]', bel TEXT DEFAULT '{}', st INT DEFAULT 0); CREATE INDEX IF NOT EXISTS yoz_t ON yoz(t); CREATE TABLE IF NOT EXISTS yozm(k TEXT PRIMARY KEY, x TEXT, b TEXT, n INT DEFAULT 1, t INT); CREATE TABLE IF NOT EXISTS yozi(s TEXT PRIMARY KEY, x TEXT, t INT); CREATE TABLE IF NOT EXISTS yozp(s TEXT, p INT, d BLOB, PRIMARY KEY(s, p))");
  for (const x of ["pos TEXT DEFAULT 'home'", "who TEXT DEFAULT ''", "rep TEXT DEFAULT 'once'", "bt TEXT DEFAULT ''", "c1 TEXT DEFAULT ''", "c2 TEXT DEFAULT ''", 'pr INT DEFAULT 0', 'nn INT DEFAULT 0']) try { sql.exec('ALTER TABLE adv ADD COLUMN ' + x); } catch { }
  for (const x of ['t INT DEFAULT 0', 'c INT DEFAULT 0']) try { sql.exec('ALTER TABLE advs ADD COLUMN ' + x); } catch { }
}
export const JOY = ['home', 'page', 'after', 'pop', 'chat'];
export function v36Install(Hub, API, ADM) {
  const P = Hub.prototype, SID = /^[a-z0-9]{9}$/, BEL = ['tayyor', 'javobsiz', 'tushunmadi'], hdr = { 'access-control-allow-origin': '*', 'cache-control': 'no-store', 'x-content-type-options': 'nosniff' }, J = (o, s = 200) => new Response(JSON.stringify(o), { status: s, headers: { ...hdr, 'content-type': 'application/json' } });
  const del = (h, s) => { h.q('DELETE FROM yozp WHERE s=?', s); h.q('DELETE FROM yoz WHERE s=?', s); };

  /* ================= 1. Yozuv ================= */
  P.yozHttp = async function (req) {
    const u = new URL(req.url), s = u.searchParams.get('s') || '', tok = (req.headers.get('authorization') || '').replace('Bearer ', ''); if (!SID.test(s)) return J({ err: 'yoʻq' }, 404);
    if (req.method === 'GET') { const a = await this.sessOf(tok); if (!a || a.off || !a.own) return J({ err: 'ruxsat' }, 403); const r = this.one('SELECT ty,n FROM yoz WHERE s=?', s); if (!r) return J({ err: 'yoʻq' }, 404); const L = this.q('SELECT d FROM yozp WHERE s=? ORDER BY p', s), o = new Uint8Array(L.reduce((a, x) => a + x.d.byteLength, 0)); let k = 0; for (const x of L) { o.set(new Uint8Array(x.d), k); k += x.d.byteLength; } return new Response(o, { headers: { ...hdr, 'content-type': /^video\/(mp4|webm)$/.test(r.ty) ? r.ty : 'application/octet-stream' } }); }
    if (req.method !== 'POST') return J({ err: 'yoʻq' }, 404); const w = await this.who(tok); if (!w) return J({ err: 'auth' }, 401); const me = this.user(w.id); if (yoshi(me) < 18) return J({ err: 'yosh' }, 403); if (this.conf().yozoff) return J({ err: 'off' }, 403);
    const b = await req.arrayBuffer(), p = int(u.searchParams.get('p'), 0, 400, -1); if (p < 0 || !b.byteLength || b.byteLength > 19e5) return J({ err: 'big' }, 413); let r = this.one('SELECT * FROM yoz WHERE s=?', s);
    if (!r) { if (p !== 0) return J({ err: 'yoʻq' }, 404); if (this.one('SELECT COUNT(*) n FROM yoz WHERE uid=? AND t>?', w.id, Date.now() - DAY).n >= 8) return J({ err: 'slow' }, 429); this.yozTozala(); const ty = u.searchParams.get('t') || ''; this.q('INSERT INTO yoz(s,uid,t,ty) VALUES(?,?,?,?)', s, w.id, Date.now(), /^video\/(mp4|webm)$/.test(ty) ? ty : 'video/webm'); r = { uid: w.id, n: 0 }; }
    if (r.uid !== w.id || r.st) return J({ err: 'ruxsat' }, 403); if (r.n + b.byteLength > MXB) return J({ err: 'big' }, 413); if (!this.one('SELECT 1 x FROM yozp WHERE s=? AND p=?', s, p)) { this.q('INSERT INTO yozp VALUES(?,?,?)', s, p, b); this.q('UPDATE yoz SET n=n+? WHERE s=?', b.byteLength, s); } return J({ ok: 1 });
  };
  /* muddati oʻtgani va joydan oshgani (eskisidan boshlab) oʻchadi: odamga 30 kun deb vaʼda qilingan */
  P.yozTozala = function () { for (const r of this.q('SELECT s FROM yoz WHERE t<?', Date.now() - KUN * DAY)) del(this, r.s); this.q('DELETE FROM yozm WHERE t<?', Date.now() - 180 * DAY); let n = this.one('SELECT COALESCE(SUM(n),0) n FROM yoz').n; if (n > JAMI) for (const r of this.q('SELECT s,n FROM yoz ORDER BY t')) { if (n <= JAMI) break; del(this, r.s); n -= r.n; } };
  const fe = P.fetch; P.fetch = async function (req) { return new URL(req.url).pathname === '/api/yozuv' ? this.yozHttp(req) : fe.call(this, req); };
  const pg = P.purge; P.purge = function () { pg.call(this); const t = Date.now(); if (t - (this.yozT || 0) > 36e5) { this.yozT = t; this.yozTozala(); } };
  const wp = P.wipe; P.wipe = async function (id) { for (const r of this.q('SELECT s FROM yoz WHERE uid=?', id)) del(this, r.s); return wp.call(this, id); };
  API.yozend = function (u, d) {
    const r = this.one('SELECT * FROM yoz WHERE s=? AND uid=?', str(d.s, 9), u.id); if (!r || r.st) return {}; const L = (Array.isArray(d.log) ? d.log : []).slice(0, 400).map(x => ({ t: int(x?.t, 0, 3600, 0), k: ['men', 'admin', 'belgi'].includes(x?.k) ? x.k : 'belgi', x: str(x?.x, 700) })), B = {}; for (const k of BEL) { const n = int(d.bel?.[k], 0, 999, 0); if (n) B[k] = n; }
    this.q('UPDATE yoz SET st=1,dur=?,log=?,bel=?,l=?,v=? WHERE s=?', int(d.dur, 0, 3600, 0), JSON.stringify(L), JSON.stringify(B), str(d.l, 3), str(d.v, 20), r.s);
    /* muammolar daftari: ismsiz, faqat robot tushunmagan gap va necha marta uchragani */
    let q = ''; for (const x of L) { if (x.k === 'men') q = x.x; else if (x.k === 'belgi' && q && BEL.includes(x.x)) { const k = q.toLowerCase().trim().slice(0, 200); this.q('INSERT INTO yozm(k,x,b,t) VALUES(?,?,?,?) ON CONFLICT(k) DO UPDATE SET n=n+1,t=excluded.t', k, q.slice(0, 200), x.x, Date.now()); q = ''; } } return {};
  };
  /* odam oʻzi oʻchiradi: bittasini yoki hammasini */
  API.yozdel = function (u, d) { for (const r of d.all ? this.q('SELECT s FROM yoz WHERE uid=?', u.id) : this.q('SELECT s FROM yoz WHERE uid=? AND s=?', u.id, str(d.s, 9))) del(this, r.s); return {}; };
  ADM.yozl = { p: 'own', f(d, s) {
    if (d.del) { del(this, str(d.del, 9)); this.log(s.login, 'suhbat yozuvi oʻchirildi', { s: d.del }); } if (d.s && 'note' in d) { const x = str(d.note, 1500), s0 = str(d.s, 9); if (x) this.q('INSERT INTO yozi VALUES(?,?,?) ON CONFLICT(s) DO UPDATE SET x=excluded.x,t=excluded.t', s0, x, Date.now()); else this.q('DELETE FROM yozi WHERE s=?', s0); } if (d.hal) this.q('DELETE FROM yozm WHERE k=?', str(d.hal, 200)); if ('off' in d) { const c = this.conf(); c.yozoff = d.off ? 1 : 0; this.setkv('conf', c); this.log(s.login, 'suhbat yozish', { off: c.yozoff }); }
    if (d.get) { const r = this.one('SELECT * FROM yoz WHERE s=?', str(d.get, 9)); if (!r) E('yoʻq'); const u = this.user(r.uid); this.log(s.login, 'suhbat yozuvi koʻrildi', { s: r.s }); return { r: { ...r, note: this.one('SELECT x FROM yozi WHERE s=?', r.s)?.x || '', log: pj(r.log, []), bel: pj(r.bel, {}), nick: u?.nick || 'oʻchgan', age: u ? yoshi(u) : 0, g: u?.gender || '' } }; }
    const f = d.f, L = this.q(`SELECT s,uid,t,dur,n,l,bel,st,s IN (SELECT s FROM yozi) nt FROM yoz ${f === 'muammo' ? "WHERE bel<>'{}'" : f === 'izoh' ? 'WHERE s IN (SELECT s FROM yozi)' : ''} ORDER BY t DESC LIMIT 100`).map(r => ({ ...r, bel: pj(r.bel, {}), nick: this.user(r.uid)?.nick || 'oʻchgan' }));
    const a = this.one('SELECT COUNT(*) n,COALESCE(SUM(n),0) b,COALESCE(SUM(dur),0) d FROM yoz'); return { list: L, mu: this.q('SELECT * FROM yozm ORDER BY n DESC,t DESC LIMIT 60'), a, off: this.conf().yozoff ? 1 : 0, kun: KUN, izoh: this.q('SELECT s,x note,t FROM yozi ORDER BY t DESC LIMIT 60') };
  } };

  /* ================= 2. Reklama: joyi, kimga, qachon, necha marta ================= */
  const hit = (h, uid, w) => { if (!w || w.k === 'all') return true; if (w.k === 'ids') return w.v.includes(uid); const [q, ...a] = WHO[w.k](w); return !!h.one(`SELECT 1 x FROM users WHERE id=? AND ${q}`, uid, ...a); };
  const out = a => ({ id: a.id, k: a.k, title: a.title, x: a.x, url: a.url, med: a.med ? pj(a.med, null) : null, an: a.an, pos: a.pos || 'home', rep: a.rep || 'once', bt: a.bt, c1: a.c1, c2: a.c2 });
  API.ad = function (u) {
    const T = Date.now(), S = new Map(this.q('SELECT ad,t FROM advs WHERE uid=?', u.id).map(x => [x.ad, x.t || 1])), L = this.q('SELECT * FROM adv WHERE act=1 AND t0<=? AND (t1=0 OR t1>?) ORDER BY pr DESC, id DESC LIMIT 60', T, T).filter(a => { const s = S.get(a.id), rep = a.rep || 'once'; if (s > 0 && (rep === 'once' || rep === 'day' && T - s < DAY)) return false; return hit(this, u.id, pj(a.who, null)); }).map(out);
    return { ad: L.find(a => a.pos === 'home') || null, list: L.slice(0, 20) };
  };
  /* c: 1 bosildi, 0 yopildi, 2 koʻrindi. advs.t: -1 koʻrgan, hali yopmagan; 0 eski yozuv; katta son – yopgan vaqti */
  API.adsee = function (u, d) {
    const id = int(d.id, 1, 1e12, 0), a = this.one('SELECT id FROM adv WHERE id=?', id); if (!a) return {}; const r = this.one('SELECT 1 x FROM advs WHERE ad=? AND uid=?', id, u.id), c = +d.c; if (c === 2) { this.limit('ads' + u.id, 400, 36e5); this.q('UPDATE adv SET nn=nn+1 WHERE id=?', id); if (!r) { this.q('INSERT INTO advs(ad,uid,t) VALUES(?,?,-1)', id, u.id); this.q('UPDATE adv SET see=see+1 WHERE id=?', id); } return {}; }
    if (!r) { this.q('INSERT INTO advs(ad,uid) VALUES(?,?)', id, u.id); this.q('UPDATE adv SET see=see+1 WHERE id=?', id); } if (c && !this.one('SELECT 1 x FROM advs WHERE ad=? AND uid=? AND c=1', id, u.id)) { this.q('UPDATE adv SET clk=clk+1 WHERE id=?', id); this.q('UPDATE advs SET c=1 WHERE ad=? AND uid=?', id, u.id); } this.q('UPDATE advs SET t=? WHERE ad=? AND uid=?', Date.now(), id, u.id); return {};
  };
  const tell = h => { for (const w of h.ctx.getWebSockets()) try { w.send('{"e":"ad"}'); } catch { } }, old = ADM.ads.f, CL = x => /^#[0-9a-f]{6}$/i.test(x || '') ? x : '';
  ADM.ads = { p: 'news', f(d, s) {
    if (d.cnt) { const [q, ...a] = WHO[who(d.cnt).k](who(d.cnt)); return { n: this.one(`SELECT COUNT(*) n FROM users WHERE ban<? AND ${q}`, Date.now(), ...a).n }; }
    if (d.add || d.edit) {
      const o = { title: str(d.title, 80), x: str(d.x, 600), url: str(d.url, 400), bt: str(d.bt, 30), an: ['nur', 'sakra', 'kel', 'puls'].includes(d.an) ? d.an : '', pos: JOY.includes(d.pos) ? d.pos : 'home', rep: ['once', 'day', 'always'].includes(d.rep) ? d.rep : 'once', c1: CL(d.c1), c2: CL(d.c2), pr: int(d.pr, 0, 9, 0), who: d.who ? JSON.stringify(who(d.who)) : '' }; if (o.url && !/^(https:\/\/|go:[a-z]{2,12}$)/.test(o.url)) E('havola');
      o.t0 = int(d.t0, 0, 4e12, 0); o.t1 = d.t1 ? int(d.t1, 0, 4e12, 0) : int(d.days, 0, 365, 0) ? Math.max(o.t0, Date.now()) + int(d.days, 0, 365, 0) * DAY : 0; if (o.t1 && o.t1 <= Math.max(o.t0, Date.now())) E('vaqt'); const e = d.edit && this.one('SELECT * FROM adv WHERE id=?', int(d.edit, 1, 1e12, 0)); if (d.edit && !e) E('yoʻq'); o.med = e && d.med === undefined ? e.med : ''; if (d.med) { const f = this.one('SELECT id,type,name,size FROM media WHERE id=? AND part=0', String(d.med)); if (!f) E('fayl'); this.q('UPDATE media SET keep=1 WHERE id=?', f.id); o.med = JSON.stringify(f); } if (!o.x && !o.title && !o.med) E('boʻsh');
      const K = Object.keys(o); if (e) { this.q(`UPDATE adv SET ${K.map(k => k + '=?').join(',')} WHERE id=?`, ...K.map(k => o[k]), e.id); if (d.reset) this.q('DELETE FROM advs WHERE ad=?', e.id); } else this.q(`INSERT INTO adv(k,act,t,${K.join(',')}) VALUES('ad',1,?,${K.map(() => '?').join(',')})`, Date.now(), ...K.map(k => o[k])); this.log(s.login, e ? 'reklama oʻzgardi' : 'reklama', { t: o.title, joy: o.pos }); tell(this);
    } else if (d.del || 'act' in d) { old.call(this, d, s); tell(this); }
    return { list: this.q('SELECT * FROM adv ORDER BY id DESC LIMIT 60').map(a => ({ ...a, med: a.med ? pj(a.med, null) : null, who: pj(a.who, null) })) };
  } };
}
