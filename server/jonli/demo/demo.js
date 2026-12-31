/* Robot adminning oʻquv telefoni: haqiqiy ilovaning oʻzi, lekin hisobi oʻquv, xotirasi vaqtinchalik, serverga hech narsa yubormaydi.
   Barmoq va buyruqlar suhbat oynasidan postMessage bilan keladi */
(function () {
'use strict';
const q = new URLSearchParams(location.search), L = q.get('l') || 'uz', mem = seed => { const m = new Map(Object.entries(seed)); return { getItem: k => m.has(String(k)) ? m.get(String(k)) : null, setItem: (k, v) => { m.set(String(k), String(v)); }, removeItem: k => { m.delete(String(k)); }, clear: () => m.clear(), key: i => [...m.keys()][i] ?? null, get length() { return m.size; } }; };
const put = (o, k, v) => { try { Object.defineProperty(o, k, { value: v, configurable: true, writable: true }); } catch (e) { console.warn('demo', k); } };
const S = { 'go108.me': JSON.stringify({ ok: true, nick: 'Robot admin', gender: 'm', age: '', region: '', av: 105, bit: 2500000, star: 640, skill: .7, iq: 148 }), 'go108.set': JSON.stringify({ lang: L, sound: q.get('s') === '1', vibr: false, notif: false, speed: 2, botvox: false, idle: false }), 'go108.token': '"oquv"' };
for (const k of ['gd20', 'shr1', 'eyeok', 'hz1', 'tur1']) S['go108.' + k] = '1'; S['go108.tz1'] = JSON.stringify({ p: 2, deal: 5, lv: 60, packs: 1, m: 'bot' });
put(self, 'localStorage', mem(S)); put(self, 'sessionStorage', mem({ 'go108.tgs': '1' })); put(self, 'Capacitor', undefined); put(self, 'Telegram', undefined); put(navigator, 'serviceWorker', { register: () => new Promise(() => { }), ready: new Promise(() => { }), controller: null, addEventListener() { }, getRegistration: async () => null, getRegistrations: async () => [] });
put(navigator, 'share', undefined); put(self, 'open', () => null); put(self, 'Notification', undefined);
/* ---- soxta tarmoq ---- */
let D = null, ws = null; const base = document.currentScript.src.replace(/[^/]*$/, ''), F = self.fetch.bind(self), ready = F(base + 'demo.json').then(r => r.json()).then(d => { const T = Date.now() - d.t, sh = o => { if (Array.isArray(o)) return o.map(sh); if (o && typeof o === 'object') { for (const k in o) o[k] = sh(o[k]); return o; } return typeof o === 'number' && o > 1.7e12 && o < 1.95e12 ? o + T : o; }; D = sh(d); D.me.nick = 'Robot admin'; D.conf.last = 0; D.conf.min = 0; });
const J = o => new Response(JSON.stringify(o), { headers: { 'content-type': 'application/json' } });
put(self, 'fetch', async (u, o) => { const p = new URL(u.url || u, location.href); if (/^\/api\//.test(p.pathname)) { await ready; return J(p.pathname === '/api/auth' ? { ok: 1, token: 'oquv', me: D.me } : { err: 'net' }); } if ((o?.method || 'GET') !== 'GET') return J({ err: 'net' }); return F(u, o); });
const GAME = { mk: 1, avplay: 1, quickmk: 1, tez: 1, one: 1 };
function answer(m) { const { r, m: k, ...a } = m; if (GAME[k]) { setTimeout(() => self.APP?.begin?.({ lv: a.lv ?? 60, n: a.n || 2, team: 0, ts: 2, deal: a.deal || 5, packs: 1, mode: 'single', stake: 0 }), 60); return null; } const c = D.r[k]; if (!c) return { ok: 1, list: [] }; let b = c[0], n = -1; for (const x of c) { let h = 0; for (const z in a) if (JSON.stringify(x[0][z]) === JSON.stringify(a[z])) h++; else h -= .2; if (h > n) { n = h; b = x; } } const y = JSON.parse(JSON.stringify(b[1])); if (a.name && y.c) y.c.nm = a.name; return y; }
class WS { constructor(u) { this.readyState = 0; this.u = String(u); ws = this; ready.then(() => { if (this.x) return; this.readyState = 1; this.onopen?.({}); this._e({ e: 'hi', me: D.me, conf: D.conf, unread: 0 }); }); } _e(o) { const e = { data: JSON.stringify(o) }; this.onmessage?.(e); this.L?.forEach(f => f(e)); } addEventListener(k, f) { if (k === 'message') (this.L ||= []).push(f); } removeEventListener() { } send(s) { if (s === 'p') return; let m; try { m = JSON.parse(s); } catch { return; } setTimeout(() => { const y = answer(m); if (y) this._e({ ...y, r: m.r }); }, 90); } close() { this.x = 1; this.readyState = 3; } }
Object.assign(WS, { CONNECTING: 0, OPEN: 1, CLOSING: 2, CLOSED: 3 }); put(self, 'WebSocket', WS); self.DEMO = 1;
addEventListener('click', e => { const a = e.target.closest?.('a[href]'); if (a && !a.getAttribute('href').startsWith('#')) { e.preventDefault(); up({ link: a.href }); } }, true);
document.addEventListener('DOMContentLoaded', () => document.head.insertAdjacentHTML('beforeend', '<style>#cam,.liveb{display:none!important}*{scrollbar-width:none}.dmh{outline:3px solid #ffb300!important;outline-offset:3px;border-radius:12px;box-shadow:0 0 0 9px rgba(255,179,0,.25)!important}</style>'));
/* ---- buyruqlar ---- */
const up = o => parent.postMessage({ demo: 1, ...o }, '*'), wait = ms => new Promise(r => setTimeout(r, ms)), vis = e => { const r = e.getBoundingClientRect(); return r.width > 2 && r.height > 2 && getComputedStyle(e).visibility !== 'hidden'; };
const find = o => { const A = [...document.querySelectorAll(o.s || 'button,a,.row,[data-go]')].filter(vis); return o.t ? A.find(e => e.textContent.toLowerCase().includes(o.t.toLowerCase())) : A[o.i || 0]; };
async function el(o, ms = 5000) { const t0 = Date.now(); for (;;) { const e = find(o); if (e) return e; if (Date.now() - t0 > ms) return null; await wait(120); } }
async function pos(o) { const e = await el(o, o.ms); if (!e) return null; let r = e.getBoundingClientRect(); if (r.top < 60 || r.bottom > innerHeight - 90) { e.scrollIntoView({ block: 'center', behavior: 'smooth' }); await wait(520); r = e.getBoundingClientRect(); } return { e, x: (r.left + r.width / 2) / innerWidth, y: (r.top + Math.min(r.height, 220) / 2) / innerHeight, w: r.width / innerWidth, h: r.height / innerHeight }; }
const press = e => { for (const k of ['pointerdown', 'pointerup']) e.dispatchEvent(new PointerEvent(k, { bubbles: true, cancelable: true, pointerId: 7, pointerType: 'touch', isPrimary: true, clientX: e.getBoundingClientRect().left + 8, clientY: e.getBoundingClientRect().top + 8 })); e.click(); };
/* oʻyinda tashlash mumkin boʻlgan karta */
const leg = () => { const V = self.TABLE?.V, v = V?.v; if (!v || v.phase !== 'play' || v.turn !== v.i) return null; const top = v.pile.at(-1), su = v.wild ?? E108.suitOf(top), ok = c => v.pend ? (v.pend.k === 7 ? E108.rankOf(c) === 1 : E108.isKS(c)) : E108.rankOf(c) === 6 || E108.rankOf(c) === E108.rankOf(top) && v.wild === null || E108.suitOf(c) === su, c = v.hand.find(ok); return c === undefined ? -1 : c; };
let cur = null; const C = {
  async pos(o) { const p = await pos(o); cur = p?.e || null; return p && { x: p.x, y: p.y, w: p.w, h: p.h }; },
  async press() { if (!cur) return 0; press(cur); return 1; },
  async mark(o) { document.querySelectorAll('.dmh').forEach(e => e.classList.remove('dmh')); if (!o.s && !o.t) return 1; const p = await pos(o); p?.e.classList.add('dmh'); return p && { x: p.x, y: p.y }; },
  async type(o) { const e = await el(o); if (!e) return 0; e.focus?.({ preventScroll: true }); e.value = ''; for (const c of o.x) { e.value += c; e.dispatchEvent(new Event('input', { bubbles: true })); await wait(o.v || 70); } e.dispatchEvent(new Event('change', { bubbles: true })); return 1; },
  async go(o) { try { self.APP.dlg?.(); } catch { } if (self.TABLE?.open) { TABLE.exit?.(); } self.APP.go(o.p); await wait(350); const v = document.querySelector('#view'); if (v) v.scrollTop = 0; return 1; },
  async scroll(o) { const v = document.querySelector('#view'); v?.scrollTo({ top: o.y, behavior: 'smooth' }); await wait(600); return 1; },
  async back() { self.APP.dlg?.(); return 1; },
  async game(o) { if (self.TABLE?.open) TABLE.exit?.(); self.APP.dlg?.(); self.APP.begin({ lv: o.lv ?? 30, n: o.n || 2, team: 0, ts: 2, deal: 5, packs: 1, mode: 'single', stake: 0 }); return 1; },
  /* navbat kelguncha kutadi, keyin karta (yoki «olish», «pas») joyini beradi */
  async turn(o) { const t0 = Date.now(); while (Date.now() - t0 < (o.ms || 14000)) { const b = document.querySelector('#dlg:not([hidden]) [data-s]'); if (b && vis(b)) { cur = b; const p = await pos({ s: '#dlg [data-s]' }); cur = p?.e; return { x: p.x, y: p.y, k: 'suit' }; } const c = leg(); if (c !== null) { const s = c >= 0 ? `[data-c="${c}"]` : document.querySelector('#ps')?.disabled === false ? '#ps' : '#ac', p = await pos({ s, ms: 1500 }); if (p) { cur = p.e; return { x: p.x, y: p.y, k: c >= 0 ? 'card' : s === '#ps' ? 'pas' : 'ol', r: c >= 0 ? E108.rankOf(c) : 0 }; } } if (self.TABLE?.V?.v?.phase === 'over') return { k: 'over' }; await wait(150); } return null; },
  async set(o) { if (o.l && self.STORE) { STORE.set.lang = o.l; } return 1; }
};
addEventListener('message', async e => { if (e.source !== parent || !e.data?.dm) return; const { id, c, ...o } = e.data; let r = null; try { r = Object.hasOwn(C, c) ? await C[c](o) : null; } catch (x) { console.warn('demo', c, x?.message); } up({ id, r }); });
/* tarqatish tugmasi telefon oynasiga chiqadi */
const t0 = setInterval(() => { if (!self.APP || !self.NET?.ok) return; clearInterval(t0); APP.share = u => up({ share: 1 }); up({ ready: 1 }); }, 120);
})();
