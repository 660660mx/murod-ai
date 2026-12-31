/* Ulanishlar: Firebase, YouTube, TURN, media server va Google Play kalitlarini paneldan qoʻyish. Kalit bazada shifrlangan turadi, panelga qaytmaydi */
import { str, enc, gToken } from './util.js';
const E = e => { throw { err: e }; }, b64 = u => btoa(String.fromCharCode(...u)), ub = s => Uint8Array.from(atob(s), c => c.charCodeAt(0));
const KEYS = { fcm: ['FCM_SA'], yt: ['YT_KEY'], turn: ['TURN_KEY_ID', 'TURN_KEY_TOKEN'], sfu: ['SFU_APP_ID', 'SFU_APP_TOKEN'], play: ['PLAY_SA'] };
const hide = x => str(String(x?.message || x || 'xato').replace(/[A-Za-z0-9_\-.]{24,}/g, '***'), 200);
export function v29Install(Hub, API, ADM) {
  const P = Hub.prototype;
  const kEnc = h => crypto.subtle.digest('SHA-256', enc.encode('ulk:' + h.env.ADMIN_PASSWORD)).then(d => crypto.subtle.importKey('raw', d, 'AES-GCM', false, ['encrypt', 'decrypt']));
  const seal = async (h, x) => { const iv = crypto.getRandomValues(new Uint8Array(12)); return b64(iv) + '.' + b64(new Uint8Array(await crypto.subtle.encrypt({ name: 'AES-GCM', iv }, await kEnc(h), enc.encode(x)))); };
  const open = async (h, x) => { const [i, c] = x.split('.'); return new TextDecoder().decode(await crypto.subtle.decrypt({ name: 'AES-GCM', iv: ub(i) }, await kEnc(h), ub(c))); };
  /* Cloudflare'da qoʻyilgan kalit ustun; boʻlmasa paneldagisi ishlaydi */
  P.ulLoad = async function () { const S = this.kv('ulk', {}), B = this.env0; this.ulBad = {}; for (const [k, N] of Object.entries(KEYS)) { for (const n of N) this.env[n] = B[n]; if (N.every(n => B[n]) || !S[k]) continue; try { const v = JSON.parse(await open(this, S[k].x)); N.forEach((n, i) => { this.env[n] = v[i]; }); } catch { this.ulBad[k] = 1; } } };
  /* APK ichiga kiradigan ochiq sozlama. Uni Codemagic yigʻishda oʻzi oladi */
  P.gsOut = function () { return this.kv('ulgs', null); };
  const check = { async fcm(h, v) { const sa = JSON.parse(v[0]), k = await gToken(sa, 'firebase.messaging', h.env), r = await fetch(`${h.env.G_FCM || 'https://fcm.googleapis.com'}/v1/projects/${sa.project_id}/messages:send`, { method: 'POST', headers: { authorization: 'Bearer ' + k, 'content-type': 'application/json' }, body: JSON.stringify({ validate_only: true, message: { token: 'sinov', notification: { title: 'sinov' } } }) }); if (r.ok || r.status === 400 || r.status === 404) return; const j = await r.json().catch(() => ({})); throw Error(`${r.status} ${j.error?.message || ''}`); },
    async yt(h, v) { const r = await fetch(`${h.env.G_YT || 'https://www.googleapis.com'}/youtube/v3/videos?part=id&id=jNQXAC9IVRw&key=${encodeURIComponent(v[0])}`); if (!r.ok) throw Error(`${r.status} ${(await r.json().catch(() => ({}))).error?.message || ''}`); },
    async turn(h, v) { const r = await fetch(`${h.env.G_SFU || 'https://rtc.live.cloudflare.com'}/v1/turn/keys/${encodeURIComponent(v[0])}/credentials/generate-ice-servers`, { method: 'POST', headers: { authorization: 'Bearer ' + v[1], 'content-type': 'application/json' }, body: '{"ttl":600}' }); if (!r.ok) throw Error(`${r.status} kalit yoki token mos emas`); },
    async sfu(h, v) { const r = await fetch(`${h.env.G_SFU || 'https://rtc.live.cloudflare.com'}/v1/apps/${encodeURIComponent(v[0])}/sessions/new`, { method: 'POST', headers: { authorization: 'Bearer ' + v[1] } }); if (!r.ok) throw Error(`${r.status} App ID yoki token mos emas`); },
    async play(h, v) { await gToken(JSON.parse(v[0]), 'androidpublisher', h.env); } };
  const test = async (h, k, v) => { try { await check[k](h, v); return ''; } catch (e) { return hide(e); } };
  ADM.culk0 = { p: 'own', f() { const S = this.kv('ulk', {}), g = this.kv('ulgs', null), n = q => this.one(q)?.n || 0; return { list: Object.fromEntries(Object.entries(KEYS).map(([k, N]) => [k, { on: N.every(n => this.env[n]) ? 1 : 0, cf: N.every(n => this.env0[n]) ? 1 : 0, bad: this.ulBad?.[k] || 0, t: S[k]?.t || 0, by: S[k]?.by || '' }])), gs: g ? { prj: g.project_info?.project_id || '' } : null, dev: n('SELECT COUNT(*) n FROM push'), devu: n('SELECT COUNT(DISTINCT uid) n FROM push') }; } };
  ADM.culk = { p: 'own', async f(d, s) {
    this.need(s); this.limit('culk', 40, 36e5);
    if (d.file) { /* fayl turi ichidan aniqlanadi */ let j; try { j = JSON.parse(String(d.file).slice(0, 20000)); } catch { E('ulfayl'); }
      if (j?.project_info && Array.isArray(j.client)) { const c = j.client.filter(c => c.client_info?.android_client_info?.package_name === this.env.ANDROID_PACKAGE); if (!c.length) E('ulpaket'); if (!c[0].api_key?.[0]?.current_key || !c[0].client_info.mobilesdk_app_id) E('ulfayl'); this.setkv('ulgs', { project_info: j.project_info, client: c, configuration_version: '1' }); this.log(s.login, 'ulanish', { k: 'google-services.json' }); return { k: 'gs' }; }
      if (j?.type === 'service_account' && j.private_key && j.client_email && j.project_id) { d.k = /^firebase-adminsdk/.test(j.client_email) ? 'fcm' : 'play'; d.v = [JSON.stringify({ type: j.type, project_id: j.project_id, private_key: j.private_key, client_email: j.client_email })]; } else E('ulfayl'); }
    if (d.push) { if (!this.env.FCM_SA) E('ulyoq'); const T = this.q('SELECT tok FROM push WHERE uid=?', String(d.push)); if (!T.length) E('ulqur'); await this.fcm(T.map(x => ({ tok: x.tok, title: '108 Card club', body: 'Sinov bildirishnomasi keldi', go: 'home' }))); return { n: T.length, left: this.one('SELECT COUNT(*) n FROM push WHERE uid=?', String(d.push)).n }; }
    const k = String(d.k || ''); if (!Object.hasOwn(KEYS, k)) E('yoʻq'); const S = this.kv('ulk', {});
    if (d.del) { delete S[k]; this.setkv('ulk', S); await this.ulLoad(); this.log(s.login, 'ulanish uzildi', { k }); return {}; }
    if (d.test) { if (!KEYS[k].every(n => this.env[n])) E('ulyoq'); return { bad: await test(this, k, KEYS[k].map(n => this.env[n])) }; }
    const v = (Array.isArray(d.v) ? d.v : []).map(x => String(x).trim()); if (v.length !== KEYS[k].length || v.some(x => x.length < 8 || x.length > 6000) || !d.file && (k === 'fcm' || k === 'play' || v.some(x => !/^[\w.-]{8,300}$/.test(x)))) E('kalit');
    const bad = await test(this, k, v); if (bad) return { bad, k }; S[k] = { x: await seal(this, JSON.stringify(v)), t: Date.now(), by: s.login }; this.setkv('ulk', S); await this.ulLoad(); this.log(s.login, 'ulandi', { k }); return { k, cf: KEYS[k].every(n => this.env0[n]) ? 1 : 0 };
  } };
  void API;
}
