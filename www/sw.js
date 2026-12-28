/* Sayt ilova boʻlib oʻrnatilganda internetsiz ham ochilsin (botlar bilan oʻyin ishlaydi). Tarmoq bor boʻlsa, doim yangisi olinadi */
const K = 'go108-2', OK = p => p === '/' || /^\/(js|css|img|voice|hand|o)\//.test(p) || p === '/manifest.webmanifest';
self.addEventListener('install', e => { self.skipWaiting(); e.waitUntil((async () => { const c = await caches.open(K), h = await (await fetch('/', { cache: 'no-cache' })).text(), L = [...h.matchAll(/(?:src|href)="((?:js|css|img)\/[^"]+)"/g)].map(m => '/' + m[1]); for (const f of (/data-js="([^"]+)"/.exec(h) || ['', ''])[1].split(' ')) if (f) L.push(`/js/${f}.js`); L.push('/js/worker.js', '/js/lib/qrgen.js', '/js/lib/jsqr.js'); for (const s of 'jqk') for (const m of 'cdhs') L.push(`/img/${s}${m}.webp`); const css = await (await fetch('/css/fonts.css')).text(); for (const m of css.matchAll(/url\(["']?([^"')]+)["']?\)/g)) if (!m[1].startsWith('data:')) L.push(new URL(m[1], location.origin + '/css/').pathname); await Promise.allSettled(['/', ...new Set(L)].map(u => c.add(u))); })()); });
/* suratlar keyinroq, bekor turganda bittalab saqlanadi */
self.addEventListener('message', e => { if (Array.isArray(e.data?.keep)) e.waitUntil((async () => { const c = await caches.open(K); for (const u of e.data.keep.slice(0, 400)) if (/^\/img\//.test(u) && !await c.match(u)) await c.add(u).catch(() => { }); })()); });
self.addEventListener('activate', e => e.waitUntil((async () => { for (const k of await caches.keys()) if (k.startsWith('go108-') && k !== K) await caches.delete(k); await clients.claim(); })()));
self.addEventListener('fetch', e => {
  const u = new URL(e.request.url); if (e.request.method !== 'GET' || u.origin !== location.origin || !OK(u.pathname) || e.request.headers.has('range')) return; const key = u.pathname;
  e.respondWith((async () => {
    const c = await caches.open(K), net = fetch(e.request).then(r => { if (r.ok && r.status === 200 && +(r.headers.get('content-length') || 0) < 3e6) c.put(key, r.clone()).catch(() => { }); return r; });
    /* rasm va ovoz oʻzgarmaydi: avval saqlangani */
    const old = await c.match(key); if (old && /^\/(img|voice|hand)\/|^\/o\/.*[0-9a-f]{64}/.test(key)) { net.catch(() => { }); return old; } if (!old) return net;
    return Promise.race([net.catch(() => old), new Promise(r => setTimeout(() => r(old), 6000))]);
  })());
});
