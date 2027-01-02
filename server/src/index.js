/* 108 (101) Card club serveri: kirish eshigi. Hisoblar Hub obyektida, har bir stol alohida Table obyektida. */
import { page } from './pages.js';
import { hookKey } from './tg.js';
import { apkFile } from './tgf.js';
import { same } from './util.js';
import { otaServe } from './ota.js';
let tgT = 0, cf = null;
export { Hub } from './hub.js';
export { Table } from './table.js';
const cors = { 'access-control-allow-origin': '*', 'access-control-allow-headers': 'authorization,content-type,x-name', 'access-control-allow-methods': 'GET,POST,OPTIONS' };
const J = (o, s = 200) => new Response(JSON.stringify(o), { status: s, headers: { 'content-type': 'application/json', ...cors } });
let man = null;
async function guide(req, env, l, x) {
  man ||= await (await env.ASSETS.fetch('http://x/fayl/m.json')).json(); const f = man.gid?.[l]; if (!f) return new Response('yoʻq', { status: 404 }); const C = { 'access-control-allow-origin': '*', 'cache-control': 'public,max-age=86400' };
  if (x === 'jpg') { const r = await env.ASSETS.fetch('http://x/fayl/' + f.th[0]); return new Response(r.body, { headers: { ...C, 'content-type': 'image/jpeg' } }); }
  const H = { ...C, 'content-type': 'video/mp4', 'accept-ranges': 'bytes', etag: `"${f.h}"` }, q = /^bytes=(\d*)-(\d*)$/.exec(req.headers.get('range') || ''); let a = 0, b = f.s - 1; if (q) { if (q[1] === '') { a = Math.max(0, f.s - +q[2]); } else { a = +q[1]; if (q[2]) b = Math.min(b, +q[2]); } if (a > b || a >= f.s) return new Response(null, { status: 416, headers: { 'content-range': 'bytes */' + f.s } }); b = Math.min(b, a + 5e6 - 1); }
  if (req.method === 'HEAD') return new Response(null, { headers: { ...H, 'content-length': String(f.s) } }); const L = []; let o = 0; for (const [n, s] of f.p) { if (o <= b && o + s > a) L.push([n, Math.max(0, a - o), Math.min(s, b - o + 1)]); o += s; }
  const { readable, writable } = new FixedLengthStream(b - a + 1); (async () => { const w = writable.getWriter(); for (const [n, i, j] of L) { const d = new Uint8Array(await (await env.ASSETS.fetch('http://x/fayl/' + n)).arrayBuffer()); await w.write(i || j < d.length ? d.subarray(i, j) : d); } await w.close(); })().catch(() => writable.abort().catch(() => { }));
  return new Response(readable, { status: q ? 206 : 200, headers: { ...H, 'content-length': String(b - a + 1), ...(q ? { 'content-range': `bytes ${a}-${b}/${f.s}` } : {}) } });
}
export default {
  async fetch(req, env, ctx) {
    const u = new URL(req.url), p = u.pathname, hub = env.HUB.get(env.HUB.idFromName('hub'));
    if (req.method === 'OPTIONS') return new Response(null, { headers: cors });
    try {
      if (p === '/ws' || p.startsWith('/m/')) return hub.fetch(req);
      if (p.startsWith('/t/')) return env.TABLE.get(env.TABLE.idFromName(p.slice(3))).fetch(req);
      if (p === '/tg/hook') { const k = env.TELEGRAM_BOT_TOKEN; if (req.method !== 'POST' || !k || !same(req.headers.get('x-telegram-bot-api-secret-token') || '', await hookKey(k))) return J({ err: 'yoʻq' }, 404); return J(await hub.tgHook(await req.json())); }
      if (p.startsWith('/tg/hook/')) { if (req.method !== 'POST') return J({ err: 'yoʻq' }, 404); const r = await hub.tgHookB(p.slice(9).slice(0, 20), req.headers.get('x-telegram-bot-api-secret-token') || '', await req.json()); return r ? J(r) : J({ err: 'yoʻq' }, 404); }
      if (p === '/api/media' || p === '/api/store' || p === '/api/stt' && req.method === 'POST' || p === '/api/vxstt' && req.method === 'POST' || p === '/api/yozuv' || p === '/api/korish' && req.method === 'POST') return hub.fetch(req);
      if (p === '/api/ota') return J(await hub.otaMan((u.searchParams.get('v') || '').slice(0, 20), parseInt(u.searchParams.get('b'), 10) || 0, u.searchParams.get('p') === '1' ? 1 : 0));
      if (p.startsWith('/o/')) { const q = decodeURIComponent(p.slice(3)); try { return await otaServe(hub, q, u.origin); } catch { await new Promise(r => setTimeout(r, 300)); return await otaServe(env.HUB.get(env.HUB.idFromName('hub')), q, u.origin); } }
      if (p === '/api/health') return J({ ok: 1 });
      if (p === '/api/gs') { const g = await hub.gsOut(); return g ? J(g) : J({ err: 'yoʻq' }, 404); }
      if (p.startsWith('/api/') && req.method === 'POST') {
        const len = +req.headers.get('content-length') || 0; if (len > (p === '/api/admin' ? 5e6 : 200000)) return J({ err: 'big' }, 413);
        const ip = req.headers.get('cf-connecting-ip') || 'local', body = await req.json().catch(() => ({})), tok = (req.headers.get('authorization') || '').replace('Bearer ', '');
        if (p === '/api/calldec') return J(await hub.callDec(body));
        if (p === '/api/auth') return J(await hub.auth(body, ip));
        if (p === '/api/admin') return J(await hub.admin(tok, body, ip, (req.headers.get('user-agent') || '').slice(0, 200)));
        return J({ err: 'yoʻq' }, 404);
      }
      if (p.startsWith('/s/')) { const c = await hub.smClick(decodeURIComponent(p.slice(3)).slice(0, 12), req.headers.get('cf-connecting-ip') || 'local', (req.headers.get('user-agent') || '').slice(0, 200)); return new Response(null, { status: 302, headers: { location: `${u.origin}/${c ? '?ref=s-' + c : ''}`, 'cache-control': 'no-store' } }); }
      if (p === '/api/smm/cb' && req.method === 'GET') { const m = await hub.smmCb({ code: (u.searchParams.get('code') || '').slice(0, 2000), state: (u.searchParams.get('state') || '').slice(0, 60) }); return new Response(`<!doctype html><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>108</title><body style="font:18px/1.5 system-ui;background:#0b0e22;color:#eef;display:grid;place-items:center;min-height:90vh;padding:20px;text-align:center"><p>${m.replace(/[&<>]/g, x => '&#' + x.charCodeAt(0) + ';')}</p>`, { headers: { 'content-type': 'text/html;charset=utf-8', 'cache-control': 'no-store', 'referrer-policy': 'no-referrer' } }); }
      if (p.startsWith('/j/')) return Response.redirect(`${u.origin}/?j=${encodeURIComponent(p.slice(3))}${u.searchParams.get('ref') ? '&ref=' + encodeURIComponent(u.searchParams.get('ref')) : ''}`, 302);
      if (p === '/js/config.js' && env.TELEGRAM_BOT_TOKEN && Date.now() - tgT > 6e5) { tgT = Date.now(); ctx.waitUntil(hub.tgUp().catch(() => { })); }
      if (p === '/js/config.js' && (!cf || Date.now() - cf.t > 15000)) cf = { t: Date.now(), v: await hub.otaWeb().catch(() => ({ v: '', ov: {} })) };
      if (p === '/js/config.js') return new Response(`self.GO108 = { server: '', google: ${JSON.stringify(env.GOOGLE_CLIENT_ID || '')}, build: 0, v: ${JSON.stringify(cf.v.v)}, ov: ${JSON.stringify(cf.v.ov)} };\n`, { headers: { 'content-type': 'text/javascript', 'cache-control': 'no-cache' } });
      if (p.startsWith('/r/')) return Response.redirect(`${u.origin}/?t=${encodeURIComponent(p.slice(3))}${u.searchParams.get('ref') ? '&ref=' + encodeURIComponent(u.searchParams.get('ref')) : ''}`, 302);
      if (p.startsWith('/n/')) return Response.redirect(`${u.origin}/?n=${encodeURIComponent(p.slice(3).slice(0, 400))}`, 302);
      if (p.startsWith('/g/')) return Response.redirect(`${u.origin}/?g=${encodeURIComponent(p.slice(3))}`, 302);
      if (p === '/.well-known/assetlinks.json') return new Response(JSON.stringify((env.CERT_SHA256 || '').split(',').map(x => x.trim()).filter(Boolean).length ? [{ relation: ['delegate_permission/common.handle_all_urls'], target: { namespace: 'android_app', package_name: env.ANDROID_PACKAGE, sha256_cert_fingerprints: env.CERT_SHA256.split(',').map(x => x.trim()) } }] : []), { headers: { 'content-type': 'application/json' } });
      if (/^\/+fayl(\/|$)/i.test(p)) return J({ err: 'yoʻq' }, 404); /* bot fayllari: faqat bot va /ilova.apk orqali, admin ilovasi tashqaridan olinmaydi */
      if (p === '/ilova.apk' || p === '/ilova.exe') { const a = await apkFile(env, p.slice(7)); if (!a) return J({ err: 'yoʻq' }, 404); ctx.waitUntil(a.go); return a.res; }
      if (p === '/safety' || p === '/privacy' || p === '/delete-account') return new Response(page(p), { headers: { 'content-type': 'text/html;charset=utf-8' } });
      /* toʻliq qoʻllanma videosi: boʻlaklardan yigʻiladi, istagan joyidan koʻrsa boʻladi */
      { const m = /^\/qollanma\/(pul-)?(uz|ru|en)\.(mp4|jpg)$/.exec(p); if (m) return guide(req, env, (m[1] ? 'p' : '') + m[2], m[3]); }
      return env.ASSETS.fetch(req);
    } catch (e) { console.error(e.stack || e); return J({ err: 'server' }, 500); }
  }
};
