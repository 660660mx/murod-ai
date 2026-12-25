export const enc = new TextEncoder();
export const hex = b => [...new Uint8Array(b)].map(x => x.toString(16).padStart(2, '0')).join('');
export const rid = (n = 16) => hex(crypto.getRandomValues(new Uint8Array(n)));
const AB = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
export const code = (n = 6) => [...crypto.getRandomValues(new Uint8Array(n))].map(x => AB[x % 32]).join('');
export const sha = async s => hex(await crypto.subtle.digest('SHA-256', enc.encode(s)));
export const same = (a, b) => { if (a.length !== b.length) return false; let r = 0; for (let i = 0; i < a.length; i++) r |= a.charCodeAt(i) ^ b.charCodeAt(i); return r === 0; };
export const pw = async (p, salt) => { const k = await crypto.subtle.importKey('raw', enc.encode(p), 'PBKDF2', false, ['deriveBits']); return hex(await crypto.subtle.deriveBits({ name: 'PBKDF2', hash: 'SHA-256', salt: enc.encode(salt), iterations: 60000 }, k, 256)); };
export const day = (t = Date.now()) => new Date(t + 5 * 36e5).toISOString().slice(0, 10);   // Toshkent vaqti
export const str = (s, n) => String(s ?? '').replace(/[\u0000-\u0008\u000b-\u001f\u202a-\u202e\u2066-\u2069]/g, '').trim().slice(0, n);
export const int = (v, a, b, d = a) => { v = Math.floor(+v); return Number.isFinite(v) ? Math.min(b, Math.max(a, v)) : d; };
/* Google Play xaridini tekshirish */
const b64u = b => btoa(typeof b === 'string' ? b : String.fromCharCode(...new Uint8Array(b))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
const cache = new Map();
export async function gToken(sa, scope, env) {
  const k0 = sa.client_email + scope, c0 = cache.get(k0); if (c0 && c0.t > Date.now()) return c0.v;
  const now = Math.floor(Date.now() / 1000), h = b64u(JSON.stringify({ alg: 'RS256', typ: 'JWT' })), c = b64u(JSON.stringify({ iss: sa.client_email, scope: 'https://www.googleapis.com/auth/' + scope, aud: 'https://oauth2.googleapis.com/token', iat: now, exp: now + 3000 }));
  const der = Uint8Array.from(atob(sa.private_key.replace(/-----[^-]+-----|\s/g, '')), x => x.charCodeAt(0)), k = await crypto.subtle.importKey('pkcs8', der, { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' }, false, ['sign']);
  const s = b64u(await crypto.subtle.sign('RSASSA-PKCS1-v1_5', k, enc.encode(h + '.' + c)));
  const r = await (await fetch(env.G_OAUTH || 'https://oauth2.googleapis.com/token', { method: 'POST', body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: `${h}.${c}.${s}` }) })).json();
  if (!r.access_token) throw Error('google token'); cache.set(k0, { v: r.access_token, t: Date.now() + 3e6 }); return r.access_token;
}
