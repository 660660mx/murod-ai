/* Sahifalar */
(function () {
'use strict';
const $ = s => document.querySelector(s), C = CARDS, S = STORE, { fmt, esc } = TABLE, TG = 'BotAdminigaMurojat';
let page = 'home', period = 'day', tst;
const APP = self.APP = {
  dlg(h, f) { const d = $('#dlg'); d.hidden = !h; d.innerHTML = h ? `<div class="bx" role="dialog" aria-modal="true">${h}</div>` : ''; d.onclick = f || null; if (h) d.querySelector('button')?.focus({ preventScroll: true }); },
  toast(m) { const e = $('#tst'); e.textContent = m; e.className = ''; clearTimeout(tst); tst = setTimeout(() => { e.className = 'h'; }, 2600); }, home: () => go('home')
};
function look() { I18N.set(S.set.lang); const r = document.documentElement; r.dataset.cloth = S.set.cloth; r.style.setProperty('--back', C.back(S.set.back)); r.style.setProperty('--girih', C.girih); $('#app').classList.toggle('four', S.set.four); }
const NAV = [['home', 0, 'profile'], ['open', 2, 'open'], ['priv', 1, 'priv'], ['create', 3, 'create']];
const fan = '<div class="fan">' + [7, 15, 32, 8].map(c => C.card(c)).join('') + '</div>';
const seg = (id, a, v) => `<div class="seg" data-g="${id}">${a.map(([k, n]) => `<button data-v="${k}" aria-pressed="${String(k) === String(v)}">${n}</button>`).join('')}</div>`;
const sw = (k, n) => `<button class="sw" role="switch" data-sw="${k}" aria-checked="${!!S.set[k]}"><span>${n}</span><i></i></button>`;
const dur = ms => { const m = Math.round(ms / 6e4); return m < 60 ? `${m} ${t('min')}` : `${Math.floor(m / 60)} ${t('hr')} ${m % 60} ${t('min')}`; };

const PG = {
  hello: () => `<div class="hello">${fan}<div class="ds">108 GO</div><h2>${t('hello')}</h2><p>${t('helloT')}</p>${seg('lang', I18N.LANGS, S.set.lang)}<input class="in" id="nick0" maxlength="20" placeholder="${t('nick')}" aria-label="${t('nick')}" value="${esc(S.me.nick)}" autocomplete="off"><button class="sw" role="switch" id="adult" aria-checked="false"><span>${t('adult')}</span><i></i></button><button class="btn go" id="enter">${t('enter')}</button></div>`,
  home() {
    const c = S.calc(), T = [['tour', 1], ['friends', 1], ['stats'], ['ach'], ['items', 1], ['sponsors', 1], ['news', 1], ['settings']];
    return `<section class="me"><button data-go="settings" aria-label="${t('avatar')}">${C.avatar(S.me.av)}</button><div><h1>${esc(S.me.nick)}</h1><p><span class="pc">${c.pct}%</span> ${t('wins')} · ${c.w}/${c.n}</p><div class="wal"><span>${C.icon('bit')}${fmt(S.me.bit)} <small>${t('bit')}</small></span><span>${C.icon('star')}${fmt(S.me.star)} <small>${t('star')}</small></span></div></div></section>
    ${TABLE.saved() ? `<button class="cont" id="cont">${t('cont')}</button>` : ''}<button class="qk" id="qk">${fan}<h2>${t('quick')}</h2><p>${t('quickSub')}</p></button>
    <div class="tiles">${T.map(([k, off]) => `<button data-go="${off ? 'soon-' + k : k}" class="${off ? 'off' : ''}">${C.icon(k)}<span class="ds">${t(k)}</span>${off ? `<span class="tag">${t('soon')}</span>` : ''}</button>`).join('')}</div>`;
  },
  soon: k => `<div class="pg">${C.icon(k === 'open' ? 'friends' : k === 'priv' ? 'friends' : k).replace('class="ic', 'style="font-size:96px;margin:24px auto 0" class="ic')}<h2 style="text-align:center">${t('soon')}</h2><p style="text-align:center">${t('soonT')}</p><button class="btn go" data-go="create">${t('playBots')}</button></div>`,
  create() {
    const l = S.last, n = l.team ? l.ts * 2 : l.n, mp = E108.minPacks(n, l.deal); if (l.packs < mp) l.packs = mp;
    const step = (id, lab, v, a, b, x = '') => `<div class="f"><span class="lb">${lab}<output id="o-${id}">${x || v}</output></span><div class="step" data-st="${id}" data-a="${a}" data-b="${b}"><button data-d="-1" aria-label="−">−</button><input type="range" id="r-${id}" min="${a}" max="${b}" value="${v}" aria-label="${lab}"><button data-d="1" aria-label="+">+</button></div></div>`;
    return `<div class="pg"><div class="f"><span class="lb">${t('kind')}</span>${seg('team', [[0, t('solo')], [1, t('team')]], l.team)}</div>
    ${l.team ? step('ts', t('teamSize'), l.ts, 2, 50, `${l.ts}×${l.ts}`) : step('n', t('players'), l.n, 2, 100)}
    <div class="f"><span class="lb">${t('dealN')}</span>${seg('deal', [5, 6, 7, 8, 9, 10].map(x => [x, x]), l.deal)}</div>
    ${step('packs', t('packs'), l.packs, mp, mp + 10)}
    <div class="f"><span class="lb">${t('until')}</span>${seg('mode', [['single', t('one')], ['108', t('to108')]], l.mode)}</div>
    <div class="f"><span class="lb">${t('level')}</span>${seg('level', ['auto', 'easy', 'mid', 'hard', 'master'].map(x => [x, t(x)]), l.level)}</div>
    <div class="f"><span class="lb">${t('stake')}<output>${fmt(S.me.bit)} ${t('bit')}</output></span>${seg('stake', [0, 100, 500, 1000, 5000, 10000].map(x => [x, x ? fmt(x) : t('free')]), l.stake)}<p class="mut">${l.stake ? t('stakeNote') : t('freeNote')}</p></div>
    <button class="btn go" id="start">${t('start')}</button></div>`;
  },
  stats() {
    const c = S.calc(S.range(period)), d0 = S.range('day'), days = [...Array(7)].map((_, i) => { const a = new Date(d0); a.setDate(a.getDate() - 6 + i); const b = new Date(a); b.setDate(b.getDate() + 1); const x = S.log.filter(e => e.t >= +a && e.t < +b); return { a, w: x.filter(e => e.w).length, n: x.length }; }), mx = Math.max(1, ...days.map(x => x.n));
    return `<div class="pg">${seg('period', ['day', 'week', 'month', 'year', 'all'].map(k => [k, t(k)]), period)}
    ${c.n ? `<div class="big"><strong>${c.pct}%</strong><div>${t('wins')}<div class="pb" style="margin-top:8px"><i style="width:${c.pct}%"></i></div></div></div><div class="kv">${[['sGames', c.n], ['sBall', fmt(c.ball)], ['sWon', c.w], ['sLost', c.n - c.w], ['sStreak', c.best], ['sMoney', (c.money > 0 ? '+' : '') + fmt(c.money)]].map(x => `<div><span>${t(x[0])}</span><b>${x[1]}</b></div>`).join('')}</div><div class="kv" style="display:block"><div><span>${t('sTime')}</span><b>${dur(c.ms)}</b></div></div>` : `<p>${t('noGames')}</p><button class="btn go" data-go="create">${t('playBots')}</button>`}
    <h2>${t('last7')}</h2><div class="bars">${days.map(x => `<div>${x.n ? `${x.w}/${x.n}` : ''}<i style="height:${x.w / mx * 96}px"></i><i style="height:${(x.n - x.w) / mx * 96}px"></i>${x.a.getDate()}.${String(x.a.getMonth() + 1).padStart(2, 0)}</div>`).join('')}</div><p class="mut">${t('rankSoon')}</p></div>`;
  },
  ach() {
    const c = S.calc(), A = [...[10, 100, 500, 2000].map(n => ['aGames', n, c.n]), ...[1, 10, 50, 250, 1000].map(n => ['aWins', n, c.w]), ...[3, 7, 15].map(n => ['aStreak', n, c.best]), ...[1, 10, 100].map(n => ['aHours', n, Math.floor(c.ms / 36e5 * 10) / 10]), ...[25000, 100000, 1000000].map(n => ['aMoney', n, S.me.bit]), ...[1, 10, 50].map(n => ['aQueen', n, c.qs])], ok = A.filter(a => a[2] >= a[1]).length;
    return `<div class="pg"><div class="big"><strong>${ok}/${A.length}</strong><div>${t('ach')}</div></div><div>${A.map(([k, n, v]) => `<div class="ac ${v >= n ? 'ok' : ''}">${C.icon('ach')}<div><b>${t(k, { n: fmt(n) })}</b><span>${fmt(Math.min(v, n))}/${fmt(n)}</span></div><div class="pb" style="display:block"><i style="width:${Math.min(100, v / n * 100)}%"></i></div></div>`).join('')}</div></div>`;
  },
  rules() {
    const p = I18N.pick; return `<div class="pg"><div>${I18N.RULES.map(r => `<div class="ru ${r.c.length ? '' : 'n'}">${r.c.length ? `<div class="cs">${r.c.map(c => C.card(c)).join('')}</div>` : ''}<div><h3>${p(r.t)}</h3><p>${p(r.x)}</p></div></div>`).join('')}</div><h2>${p(I18N.PT.t)}</h2><div class="pts">${[9, 10, 20, 3, 13, 32, 15, 6, 16, 7, 35].map(c => `<div>${C.card(c)}${E108.pointsOf(c)}</div>`).join('')}</div><p>${p(I18N.PT.x)}</p><button class="btn go" data-go="create">${t('playBots')}</button></div>`;
  },
  settings() {
    const m = S.me, s = S.set, inp = (k, x = '') => `<div class="f"><label for="i-${k}">${t(k)}</label><input class="in" id="i-${k}" data-me="${k}" value="${esc(m[k])}" maxlength="24" autocomplete="off" ${x}></div>`;
    return `<div class="pg"><div class="f"><h2>${t('lang')}</h2>${seg('lang', I18N.LANGS, s.lang)}</div>
    <h2>${t('profile')}</h2><div class="f"><span class="lb">${t('avatar')}</span><div class="gridp">${typeof m.av === 'string' ? `<button aria-pressed="true">${C.avatar(m.av)}</button>` : ''}${[...Array(C.AVS)].map((_, i) => `<button data-av="${i}" aria-label="${t('avatar')} ${i + 1}" aria-pressed="${m.av === i}">${C.avatar(i)}</button>`).join('')}</div><label class="btn gh" style="cursor:pointer">${t('upload')}<input type="file" id="ph" accept="image/*" hidden></label></div>
    ${inp('nick')}${inp('user', 'placeholder="@"')}<div class="f"><span class="lb">${t('gender')}</span>${seg('gender', [['m', t('male')], ['f', t('female')], ['', t('none')]], m.gender)}</div>${inp('age', 'inputmode="numeric"')}${inp('region')}
    <div><h2>${t('secSound')}</h2>${sw('sound', t('sound'))}${sw('vibr', t('vibr'))}</div>
    <div><h2>${t('secGame')}</h2>${sw('oneTap', t('oneTap'))}${sw('sortV', t('sortV'))}${sw('glow', t('glow'))}${sw('count', t('count'))}${sw('wrong', t('wrongOn'))}</div><div class="f"><span class="lb">${t('speed')}</span>${seg('speed', [[0, t('slow')], [1, t('norm')], [2, t('fast')]], s.speed)}</div>
    <h2>${t('secLook')}</h2><div class="f"><span class="lb">${t('back')}</span><div class="gridp k">${[...Array(C.BACKS)].map((_, i) => `<button data-bk="${i}" aria-label="${t('back')} ${i + 1}" aria-pressed="${s.back === i}"><span class="bkp" style='background-image:${C.back(i)}'></span></button>`).join('')}</div></div><div class="f"><span class="lb">${t('cloth')}</span><div class="gridp">${['#0d3f3c', '#5a1322', '#1b2f5a', '#3b2a52', '#2c2a28'].map((c, i) => `<button data-cl="${i}" aria-label="${t('cloth')} ${i + 1}" aria-pressed="${s.cloth === i}"><span class="clp" style="background:${c}"></span></button>`).join('')}</div></div>${sw('four', t('four'))}
    <h2>${t('secHelp')}</h2><div class="f"><button class="btn gh" data-go="rules">${t('rules')}</button><button class="btn gh" id="shr">${t('share')}</button><button class="btn gh" data-go="dev">${t('dev')}</button><button class="btn gh" id="rst">${t('reset')}</button></div><p class="mut">108 GO · 0.1</p></div>`;
  },
  dev: () => `<div class="pg"><div class="big"><span style="width:84px">${C.avatar(0)}</span><div><h2>Murodjon</h2><p class="mut">Telegram: @${TG}</p></div></div><p>${t('devT')}</p><a class="btn gold" target="_blank" rel="noopener" href="https://t.me/${TG}">${t('tg')}</a><div class="f"><label for="msg">${t('msg')}</label><textarea class="in" id="msg" maxlength="1000" placeholder="${t('msgPh')}">${esc(S.draft.load())}</textarea></div><a class="btn go" id="stg" target="_blank" rel="noopener" href="https://t.me/${TG}">${t('sendTg')}</a><button class="btn gh" id="sap">${t('sendApp')}</button>${S.box.length ? `<p class="mut">${t('waiting', { n: S.box.length })}</p>` : ''}</div>`
};
const TITLE = { create: 'create', stats: 'stats', ach: 'ach', rules: 'rules', settings: 'settings', dev: 'dev' }, UP = { rules: 'settings', dev: 'settings' };
function go(p, keep) {
  if (!S.me.ok) p = 'hello'; page = p; look(); const [k, a] = p.split('-'), y = keep ? $('#view').scrollTop : 0, ti = k === 'soon' ? t(a) : TITLE[p] && t(TITLE[p]);
  $('#top').innerHTML = ti ? `<div class="bar"><button class="bk" id="bk" aria-label="${t('home')}">‹</button><h1>${ti}</h1></div>` : '';
  $('#view').innerHTML = k === 'soon' ? PG.soon(a) : PG[p](); $('#view').scrollTop = y;
  $('#nav').hidden = p === 'hello'; $('#nav').style.display = p === 'hello' ? 'none' : ''; $('#nav').innerHTML = NAV.map(([q, s, n]) => `<button data-go="${q === 'open' || q === 'priv' ? 'soon-' + q : q}" ${(q === 'home' ? !['create', 'soon-open', 'soon-priv'].includes(p) : p === q || p === 'soon-' + q) ? 'aria-current="page"' : ''}>${C.suit(s)}${t(n)}</button>`).join('');
  if (p === 'dev') msgLink(); if (window.BENCH) return;
}
const msgLink = () => { const m = $('#msg').value.trim(); $('#stg').href = `https://t.me/${TG}` + (m ? '?text=' + encodeURIComponent('108 GO: ' + m) : ''); };
function begin(c) {
  if (S.me.bit < c.stake) return APP.toast(t('noMoney'));
  if (TABLE.saved()) return APP.dlg(`<h2>${t('startNew')}</h2><p>${t('replaceT')}</p><button class="btn go" data-a="c">${t('cont')}</button><button class="btn" data-a="n">${t('startNew')}</button><button class="btn gh" data-a="x">${t('cancel')}</button>`, e => { const a = e.target.closest('[data-a]')?.dataset.a; if (!a) return; APP.dlg(); if (a === 'c') TABLE.resume(TABLE.saved()); else if (a === 'n') { TABLE.forfeit(); if (S.me.bit < c.stake) return APP.toast(t('noMoney')); TABLE.start(c); } });
  TABLE.start(c);
}
function goBack() { if (!$('#dlg').hidden && !TABLE.open) { APP.dlg(); return true; } if (TABLE.open) { if ($('#dlg').hidden) TABLE.back(); return true; } if (page !== 'home' && page !== 'hello') { go(UP[page] || 'home'); return true; } return false; }
$('#app').addEventListener('click', e => {
  if (TABLE.open || !$('#dlg').hidden) return; const b = e.target.closest('button'); if (!b) return; const d = b.dataset, G = b.parentElement.dataset.g;
  if (d.go) return go(d.go);
  if (b.id === 'bk') return goBack();
  if (b.id === 'cont') return TABLE.resume(TABLE.saved());
  if (b.id === 'qk') return begin({ n: 2, team: 0, ts: 2, deal: 5, packs: 1, mode: 'single', stake: 0, level: 'auto' });
  if (b.id === 'start') return begin(S.last);
  if (b.id === 'adult') return b.setAttribute('aria-checked', b.getAttribute('aria-checked') !== 'true');
  if (b.id === 'enter') { const n = $('#nick0').value.trim(); if (!n) { $('#nick0').focus(); return APP.toast(t('helloT')); } if ($('#adult').getAttribute('aria-checked') !== 'true') return APP.toast('18+'); S.me.nick = n; S.me.ok = true; S.save(); return go('home'); }
  if (b.id === 'shr') return share();
  if (b.id === 'rst') return APP.dlg(`<h2>${t('reset')}</h2><p>${t('resetT')}</p><button class="btn go" data-a="y">${t('del')}</button><button class="btn gh" data-a="n">${t('cancel')}</button>`, x => { const a = x.target.closest('[data-a]')?.dataset.a; if (!a) return; APP.dlg(); if (a === 'y') { S.clearLog(); go('settings', true); } });
  if (b.id === 'sap') { const m = $('#msg').value.trim(); if (!m) return $('#msg').focus(); S.addBox({ t: Date.now(), m }); S.draft.save(''); go('dev', true); return APP.toast(t('outbox')); }
  if (d.sw) { S.set[d.sw] = !S.set[d.sw]; S.save(); look(); b.setAttribute('aria-checked', S.set[d.sw]); if (d.sw === 'sound') S.sfx('say'); if (d.sw === 'vibr') S.buzz(40); return; }
  if (d.av) { S.me.av = +d.av; S.save(); return go(page, true); }
  if (d.bk) { S.set.back = +d.bk; S.save(); return go(page, true); }
  if (d.cl) { S.set.cloth = +d.cl; S.save(); return go(page, true); }
  if (d.d) { const w = b.parentElement, r = w.querySelector('input'); r.value = +r.value + +d.d; return stepSet(w.dataset.st, +r.value); }
  if (G) { const v = d.v; if (G === 'lang') { if (page === 'hello') S.me.nick = $('#nick0').value; S.set.lang = v; } else if (G === 'period') period = v; else if (G === 'gender') S.me.gender = v; else if (G === 'speed') S.set.speed = +v; else { const o = S.last; o[G] = ['mode', 'level'].includes(G) ? v : +v; if (['team', 'deal'].includes(G)) o.packs = 1; } S.save(); go(page, true); }
});
function stepSet(k, v) { S.last[k] = v; if (k !== 'packs') S.last.packs = 1; S.save(); go('create', true); }
$('#app').addEventListener('input', e => { const x = e.target; if (x.type === 'range') $('#o-' + x.id.slice(2)).textContent = x.id === 'r-ts' ? `${x.value}×${x.value}` : x.value; if (x.id === 'msg') { S.draft.save(x.value); msgLink(); } if (x.dataset.me) { const k = x.dataset.me; let v = x.value; if (k === 'age') x.value = v = v.replace(/\D/g, '').slice(0, 3); if (k === 'user') x.value = v = v.replace(/[^\w@]/g, '').slice(0, 24); if (k !== 'nick' || v.trim()) { S.me[k] = v; S.save(); } } });
$('#app').addEventListener('change', e => { const x = e.target; if (x.type === 'range') stepSet(x.id.slice(2), +x.value);
  if (x.id === 'ph' && x.files[0]) { const im = new Image(), u = URL.createObjectURL(x.files[0]); im.onload = () => { const c = document.createElement('canvas'), n = 192, k = Math.min(im.width, im.height); c.width = c.height = n; c.getContext('2d').drawImage(im, (im.width - k) / 2, (im.height - k) / 2, k, k, 0, 0, n, n); S.me.av = c.toDataURL('image/jpeg', .85); URL.revokeObjectURL(u); S.save(); go('settings', true); }; im.src = u; } });
async function share() { const m = t('shareT'), P = self.Capacitor?.Plugins?.Share; try { if (P && self.Capacitor.isNativePlatform()) return await P.share({ title: '108 GO', text: m }); await navigator.clipboard.writeText(m); APP.toast(t('copied')); } catch { } }
self.Capacitor?.Plugins?.App?.addListener?.('backButton', () => { if (!goBack()) self.Capacitor.Plugins.App.minimizeApp(); });
APP.go = go; APP.back = goBack; go('home');
})();
