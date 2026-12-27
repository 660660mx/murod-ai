/* Telegram: kirish, bogʻlash, toʻlov, toʻliq ekran. app.js dan keyin yuklanadi */
(function () {
'use strict';
const G = TGW, N = NET, S = STORE, $ = s => document.querySelector(s), { esc, fmt } = TABLE, native = !!self.Capacitor?.isNativePlatform?.(); let W = null, timer;
const has = v => { try { return !!W?.isVersionAtLeast?.(v); } catch { return false; } }, mob = () => ['android', 'ios'].includes(W?.platform), safe = f => { try { return f(); } catch { return undefined; } };
N.on('conf', d => { if (d.conf) { N.conf = d.conf; if (APP.page === 'sponsors' && !TABLE.open) APP.load(); } });
const bot = () => N.conf?.tg?.u || S.get('tgb', '');

/* havolalar Telegram ichida ochiladigan qilib almashtiriladi */
G.url = u => { const b = N.conf?.tg; if (!b || !u) return u; try { const x = new URL(u), m = /^\/([jrg])\/@?([\w-]+)/.exec(x.pathname), r = x.searchParams.get('ref') || ''; const k = m ? ({ j: 'j', r: 't', g: 'g' }[m[1]]) + '_' + m[2].replace(/_/g, '-') : r ? 'r_' + r : ''; if (!k || (m && m[1] === 'g' && /_/.test(m[2]))) return u; return `https://t.me/${b.u}?${b.main ? 'startapp' : 'start'}=${k}${m && r ? '_' + r : ''}`; } catch { return u; } };
const sh = APP.share; APP.share = (u, m) => { if (!G.on || !W || !u) return sh(u, m); safe(() => W.openTelegramLink(`https://t.me/share/url?url=${encodeURIComponent(G.url(u))}&text=${encodeURIComponent(m)}`)); APP.shared(u); return true; };

/* toʻlov */
if (G.on) {
  APP.pay.price = id => { const p = N.conf?.tgpr?.[id]; return p > 0 ? `${fmt(p)} Telegram Stars` : ''; };
  APP.pay.buy = async id => { if (!W || !has('6.1')) return APP.toast(t('noPay')); const r = await N.do('tgbuy', { sku: id }); if (r.err) return APP.toast(r.err === 'bor' ? t('tgBr') : N.why(r.err)); W.openInvoice(r.link, s => { if (s === 'paid') { if (Date.now() - got < 15e3) return; APP.toast(t('tgPw')); setTimeout(() => N.do('me'), 2500); } else if (s === 'failed') APP.toast(t('err')); }); };
  let got = 0; N.on('tgpaid', () => { got = Date.now(); S.sfx('win'); APP.toast(t('tgPd')); if (APP.page === 'sponsors' && !TABLE.open) APP.load(); });
}

/* birinchi kirish: hisob bor boʻlsa savolsiz ochiladi */
G.first = async () => {
  const r = await N.post('/api/auth', { b: G.bid, tg: G.data, token: N.token }); if (r.ok) { Object.assign(S.me, { ok: true, adult: true, nick: r.me.nick, gender: r.me.gender || '' }); S.save(); S.put('token', r.token); N.start(); return APP.go('home'); }
  if (r.err === 'net') { clearTimeout(timer); timer = setTimeout(G.first, 3000); return; } if (r.err === 'ban') return APP.toast(t('blocked')); if (!S.me.nick) S.me.nick = [G.user.first_name, G.user.last_name].filter(Boolean).join(' ').slice(0, 20); APP.go('hello'); if (r.err === 'notg') APP.toast(t('tgOff')); };

/* kamera yoki mikrofon ochilmasa */
G.noMic = () => { if (!G.on || !W) return false; const id = TABLE.open && TABLE.V?.id; APP.dlg(`<h2>${t('noMic')}</h2><p>${t('tgCm')}</p><button class="btn go" data-y>${t('tgCh')}</button><button class="btn gh" data-x>${t('close')}</button>`, async e => { const b = e.target.closest('button'); if (!b) return; if ('y' in b.dataset) { b.disabled = true; const r = await N.run('hand'); if (r) safe(() => W.openLink(`${N.base}/${id && /^[A-Z0-9]+$/.test(id) ? '?j=' + id : ''}#h=${r.h}`)); } APP.dlg(); }); return true; };

/* Chrome: Telegramdan bir martalik kalit bilan kelgan */
async function hand() { const k = G.hand; G.hand = ''; const r = await N.post('/api/auth', { hand: k }); if (!r.ok) return APP.toast(t('tgEnd')); const go = () => { S.put('token', r.token); Object.assign(S.me, { ok: true, adult: true, nick: r.me.nick }); S.save(); N.off(); N.start(); APP.go('home'); }; if (N.token && N.me && N.me.id !== r.me.id || S.me.ok && S.get('meOn', null)?.id && S.get('meOn').id !== r.me.id) APP.dlg(`<h2>Telegram</h2><p>${esc(t('tgSw', { n: r.me.nick }))}</p><button class="btn go" data-y>${t('tgY')}</button><button class="btn gh" data-x>${t('cancel')}</button>`, e => { const b = e.target.closest('button'); if (!b) return; APP.dlg(); if ('y' in b.dataset) go(); }); else go(); }

/* APK va sayt: bogʻlash va Telegram orqali kirish */
const numb = (r, l) => APP.dlg(`<div class="pf"><h2>${l}</h2><p>${t('tgNo')}</p><b class="tgn">${r.n}</b><p class="nt">${t('tgWt')}</p></div><a class="btn go" href="${esc(r.u)}" target="_blank" rel="noopener">${t('tgOp')}</a><button class="btn gh" data-x>${t('cancel')}</button>`, e => { if (e.target.closest('[data-x]')) { clearInterval(timer); timer = 0; APP.dlg(); } });
async function link() { const r = await N.do('tglink'); if (r.err) return APP.toast(r.err === 'notg' ? t('tgOff') : r.err === 'bor' ? t('tgOk') : N.why(r.err)); numb(r, t('tgLk')); }
async function login() {
  const e0 = $('#adult'); if (e0 && !S.me.adult) return APP.toast('18+'); const r = await N.post('/api/auth', { tgc: 'new' }); if (!r.ok) return APP.toast(r.err === 'notg' ? t('tgOff') : N.why(r.err)); numb(r, t('tgIn')); clearInterval(timer); const end = Date.now() + 29e4; let busy = false;
  timer = setInterval(async () => { if (busy) return; if (Date.now() > end) { clearInterval(timer); APP.dlg(); return APP.toast(t('tgEnd')); } busy = true; const q = await N.post('/api/auth', { tgc: r.key }); busy = false; if (!timer) return; if (q.ok) { clearInterval(timer); timer = 0; APP.dlg(); S.put('token', q.token); Object.assign(S.me, { ok: true, adult: true, nick: q.me.nick }); S.save(); N.start(); APP.go('home'); } else if (q.err === 'eski') { clearInterval(timer); APP.dlg(); APP.toast(t('tgEnd')); } }, 2500);
}
N.on('tgok', d => { if (d.me) N.setMe(d.me); if (!$('#dlg').hidden && $('.tgn')) APP.dlg(); S.sfx('win'); APP.toast(t('tgOk')); if (APP.page === 'settings') APP.load(); });
APP.tgBtn = () => !G.on && N.has && S.get('tgb', '') ? `<button class="btn" data-tg="login">${t('tgIn')}</button>` : '';
APP.tgSet = () => { const m = N.me; if (!m || !(G.on || bot())) return ''; if (!m.tg) return `<h2>Telegram</h2><div class="f"><button class="btn" data-tg="link">${t('tgLk')}</button><p class="mut">${t('tgLkS')}</p></div>`; return `<h2>Telegram</h2><div class="f"><p>✓ ${t('tgOk')}</p><button class="sw" role="switch" data-tg="ntf" aria-checked="${!!(m.tg.chat && m.tg.ntf)}"><span>${t('tgNt')}</span><i></i></button>${G.on && has('8.0') && mob() ? `<button class="sw" role="switch" data-tg="fs" aria-checked="${!!W.isFullscreen}"><span>${t('tgFs')}</span><i></i></button><button class="btn gh" data-tg="home">${t('tgHm')}</button>` : ''}${G.on ? `<p class="mut">${t('tgAp')}</p>` : ''}</div>`; };
const pm = () => new Promise(r => has('6.9') ? safe(() => W.requestWriteAccess(ok => r(!!ok))) ?? 0 : r(false));
document.addEventListener('click', async e => {
  const a = G.on && W && e.target.closest('a[href]'); if (a && /^https:\/\/t\.me\//.test(a.href)) { e.preventDefault(); return void safe(() => W.openTelegramLink(a.href)); } if (a && /^https:/.test(a.href) && a.target === '_blank') { e.preventDefault(); return void safe(() => W.openLink(a.href)); }
  const b = e.target.closest('[data-tg]'); if (!b) return; e.stopPropagation(); const k = b.dataset.tg; if (k === 'link') return link(); if (k === 'login') return login(); if (k === 'home') return void safe(() => W.addToHomeScreen()); if (k === 'fs') { safe(() => W.isFullscreen ? W.exitFullscreen() : W.requestFullscreen()); S.put('tgfs', W.isFullscreen ? 1 : 0); return; }
  if (k === 'ntf') { const g = N.me.tg, on = !(g.chat && g.ntf); if (on && !g.chat) { if (!G.on) return void open(`https://t.me/${bot()}`, '_blank'); if (!await pm()) return; } const r = await N.run('tgw', { ntf: on, pm: on && G.on ? 1 : 0 }); if (r) APP.load(); }
}, true);

/* Telegram oynasi */
function room() { if (!W) return; const a = W.safeAreaInset || {}, c = W.contentSafeAreaInset || {}, r = document.documentElement.style; r.setProperty('--sat', (a.top || 0) + (c.top || 0) + 'px'); r.setProperty('--sab', (a.bottom || 0) + (c.bottom || 0) + 'px'); }
async function up() {
  W = await G.ready; if (!W) return; safe(() => W.ready()); safe(() => W.expand()); if (has('7.7')) safe(() => W.disableVerticalSwipes()); if (has('6.1')) { safe(() => W.setHeaderColor('#fbf4e4')); safe(() => W.setBackgroundColor('#082c2a')); } room(); for (const e of ['safeAreaChanged', 'contentSafeAreaChanged', 'fullscreenChanged', 'viewportChanged']) safe(() => W.onEvent(e, () => { room(); if (e === 'fullscreenChanged' && APP.page === 'settings' && !TABLE.open) APP.load(); }));
  if (has('8.0') && mob() && S.get('tgfs', 1)) safe(() => W.requestFullscreen()); if (has('6.1')) { safe(() => W.BackButton.onClick(() => APP.goBack())); let was = null; setInterval(() => { const on = TABLE.open || !$('#dlg').hidden || !['home', 'hello'].includes(APP.page) || SOC.inCall; if (on !== was) { was = on; safe(() => W.BackButton[on ? 'show' : 'hide']()); } }, 300); }
  let c0 = null; setInterval(() => { const on = TABLE.open || !!SOC.inCall; if (on !== c0) { c0 = on; if (has('6.2')) safe(() => W[on ? 'enableClosingConfirmation' : 'disableClosingConfirmation']()); } }, 700);
}
if (G.on) { up(); if (!S.me.ok) G.first(); N.on('up', async () => { const g = N.me?.tg; if (g && !g.chat && !S.get('tgpm', 0) && !TABLE.open) { S.put('tgpm', 1); await G.ready; if (await pm()) N.do('tgw', { pm: 1 }); } }); }
else { if (G.hand) hand(); if (N.has) N.post('/api/auth', { info: 1 }).then(r => { if (r.ok) { const was = S.get('tgb', ''); S.put('tgb', r.tg || ''); if (was !== (r.tg || '') && ['hello'].includes(APP.page)) { S.me.nick = $('#nick0')?.value || S.me.nick; APP.go('hello', true); } } }); }
})();
