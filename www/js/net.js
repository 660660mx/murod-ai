/* Server bilan aloqa: bitta doimiy ulanish, soʻrov-javob va xabarlar */
(function () {
'use strict';
const S = STORE, on = {}, q = new Map(); const RT = { n: 0, ms: 0, x: 0 }; let pt = 0, rt0 = 0, ws, k = 0, wait = 0, tm, pg, dead = false;
const web = /^https?:$/.test(location.protocol) && !self.Capacitor?.isNativePlatform?.() && !/claude|anthropic/.test(location.hostname);
const N = self.NET = {
  base: (GO108.server || (web ? location.origin : '')).replace(/\/$/, ''), ok: false, me: null, conf: {}, unread: 0, get has() { return !!N.base; }, get token() { return S.get('token', ''); },
  on(e, f) { (on[e] ||= []).push(f); }, fire(e, d) { (on[e] || []).forEach(f => f(d)); },
  setMe(m) { if (!m) return; N.me = m; S.put('meOn', m); N.fire('me', m); },
  async post(p, b) { const c = new AbortController(), t = setTimeout(() => c.abort(), 15000); try { const r = await fetch(N.base + p, { method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify(b), signal: c.signal }); return await r.json(); } catch { return { err: 'net' }; } finally { clearTimeout(t); } },
  async start(google, sw) {
    if (!N.has || !S.me.ok) return false; dead = false; const m = S.me, r = await N.post('/api/auth', { token: N.token, google, sw, tg: self.TGW?.on ? TGW.data : undefined, b: self.TGW?.bid || undefined, nick: m.nick, adult: true, gender: m.gender, age: m.age, region: m.region, av: CAT.avFree(m.av) ? m.av : 10, lang: S.set.lang, ref: S.get('ref', '') });
    if (r.err === 'gother') { await N.start(); APP.gask(google, r); return false; } if (r.err) { if (r.err === 'ban') { dead = true; APP.toast(t('blocked')); } else if (r.err !== 'net') APP.toast(N.why(r.err)); else retry(); return false; }
    S.put('token', r.token); N.setMe(r.me); open(); return true;
  },
  do(m, o = {}) { return new Promise(r => { if (!N.ok) return r({ err: 'net' }); const id = ++k, x = setTimeout(() => { q.delete(id); r({ err: 'net' }); }, 15000); q.set(id, d => { clearTimeout(x); if (d.me) N.setMe(d.me); r(d); }); ws.send(JSON.stringify({ ...o, m, r: id })); }); },
  async run(m, o) { const r = await N.do(m, o); if (r.err === 'geo') { HONEST.ask(''); return null; } if (r.err) { APP.toast(N.why(r.err)); return null; } return r; },
  why: e => /^(lg(no|bad|pw|bor|old|one)|svlim)$/.test(e) ? t(e) : /^(phB|chmin|chvip|avlim)$/.test(e) ? t('e_' + e) : e === 'avstk' ? EGZ.stkT() : t({ net: 'offl', slow: 'slow', money: 'noFunds', band: 'taken', user: 'badUser', full: 'bFull', mute: 'muted', ban: 'blocked', gone: 'bGone', auth: 'bAuth', tg: 'bAuth', tgold: 'bAuth', notg: 'tgOff', kick: 'bKick', started: 'bGone', left: 'bGone', few: 'few', avinv: 'avN0', guruh: 'tNoG2', chegara: 'limit', big: 'tooBig', quota: 'tooBig', nopay: 'noPay', stop: 'stopped', nosfu: 'micMax', nodm: 'noDm', callend: 'callGone', busy: 'callBusy', nocall: 'noCall', nocallu: 'eCallNo', fronly: 'eCallFr', nobot: 'tNoBot', yashirin: 'eHid', tikmax: 'eTmax', gmute: 'eMute', nomed: 'eMed', nostk: 'eStk', nolnk: 'eLnk', nofw: 'eFw', ruxsat: 'eRight', ochilgan: 'secOp', blok: 'eBlk', shut: 'eShut', geo: 'geT', tgno: 'eTgno', tggr: 'eTggr', erta: 'eErta', medh: 'eMedh', undno: 'undno', undlim: 'undlim', xyangi: 'xyangi', xlim: 'xlim', bormed: 'eBorm', 'yoʻq': 'bGone' }[e] || 'err'),
  async upload(f, name) { if (f.size > 8e6) { APP.toast(t('tooBig')); return null; } try { const r = await (await fetch(N.base + '/api/media', { method: 'POST', headers: { authorization: 'Bearer ' + N.token, 'content-type': (f.type || 'application/octet-stream').split(';')[0], 'x-name': encodeURIComponent(name || f.name || 'fayl') }, body: f })).json(); if (r.err) { APP.toast(N.why(r.err)); return null; } return r; } catch { APP.toast(t('offl')); return null; } },
  table: (id, q = '') => new WebSocket(`${N.base.replace(/^http/, 'ws')}/t/${id}?k=${N.token}${q}`), link: id => `${N.base}/j/${id}${N.me ? '?ref=' + N.me.id : ''}`, off() { dead = true; ws?.close(); }
};
/* javob vaqti va uzilishlar soni: 5 daqiqada bir serverga yuboriladi */
function rtt() { if (!N.ok || Date.now() - rt0 < 3e5 || !RT.n) return; rt0 = Date.now(); N.do('rtt', { n: RT.n, ms: Math.round(RT.ms / RT.n), x: RT.x }); RT.n = RT.ms = RT.x = 0; }
function open() {
  clearTimeout(tm); if (ws) { ws.onclose = null; ws.close(); } ws = new WebSocket(`${N.base.replace(/^http/, 'ws')}/ws?k=${N.token}&p=${self.TGW?.on ? 'tg' : self.Capacitor?.isNativePlatform?.() ? 'apk' : matchMedia('(display-mode:standalone)').matches || navigator.standalone ? 'pwa' : 'web'}`);
  ws.onmessage = e => { const d = JSON.parse(e.data); if (d.r && !d.e) { const f = q.get(d.r); q.delete(d.r); return f?.(d); } if (d.e === 'p') { if (pt) { const z = performance.now() - pt; pt = 0; if (z < 20000) { RT.n++; RT.ms += z; } rtt(); } return; } if (d.e === 'hi') { N.ok = true; wait = 0; N.conf = d.conf; N.unread = d.unread; N.setMe(d.me); N.fire('up'); if (d.warns?.length) N.fire('warns', { list: d.warns }); if (d.req?.length) N.fire('reqs', { list: d.req }); if (d.sup) N.fire('sup', { n: d.sup }); clearInterval(pg); pg = setInterval(() => { try { pt = performance.now(); ws.send('p'); } catch { } }, 40000); return; } if (d.e === 'bye') { S.put('token', ''); return; } if (d.e === 'me') return N.setMe(d.me); N.fire(d.e, d); };
  ws.onclose = e => { const was = N.ok; N.ok = false; clearInterval(pg); for (const f of q.values()) f({ err: 'net' }); q.clear(); if (was) { N.fire('down'); if (!document.hidden && !dead && navigator.onLine) RT.x++; } if (e.code === 4003 || dead) return; retry(); };
}
function retry() { clearTimeout(tm); wait = Math.min(30000, (wait || 700) * 1.7); tm = setTimeout(() => N.token ? open() : N.start(), wait); }
document.addEventListener('visibilitychange', () => { if (!document.hidden && N.has && S.me.ok && !N.ok && !dead) { wait = 0; retry(); } });
})();
