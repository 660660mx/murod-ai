/* Tezkor oʻyin, turnirlar, doʻst taklif qilish: sodda va bir xil koʻrinishda */
(function () {
'use strict';
const $ = s => document.querySelector(s), C = CARDS, S = STORE, N = NET, { esc, fmt, short } = TABLE, P = SOC.P, need = SOC.need;
const bit = n => `${C.icon('bit')} ${short(n)}`, pick = (k, a, v) => `<div class="opt" role="group">${a.map(([x, h]) => `<button data-do="${k}" data-v="${x}" aria-pressed="${String(x) === String(v)}">${h}</button>`).join('')}</div>`;
const num = (k, v, a, b) => `<div class="nst"><button data-do="${k}" data-d="-1" aria-label="−" ${v <= a ? 'disabled' : ''}>−</button><b>${v}</b><button data-do="${k}" data-d="1" aria-label="+" ${v >= b ? 'disabled' : ''}>+</button></div>`, fld = (l, h, s = '') => `<div class="fq"><h3>${l}</h3>${s ? `<small>${s}</small>` : ''}${h}</div>`;
const mm = ms => { const s = Math.max(0, Math.round(ms / 1000)); return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, 0)}`; };
let at = 0; setInterval(() => document.querySelectorAll('[data-left]').forEach(e => { e.textContent = mm(+e.dataset.left - (Date.now() - at)); }), 1000);

/* ---- 1. Tezkor oʻyin ---- */
const Q = Object.assign({ n: 2, deal: 5, soft: 1 }, S.get('qf', {})), O = { n: 2, deal: 5 };
const offers = L => L.length ? L.map(x => `<div class="row">${C.avatar(x.av, 'ph')}<span class="rt"><b>${esc(x.host || x.name)}</b><small>${x.team ? `${x.ts}×${x.ts}` : `${x.n}/${x.max}`} · ${x.deal} ${t('cards')} · ${x.stake ? TABLE.money(x.stake, x.cur) : t('free')}</small></span><button class="btn sm go" data-act="in" data-id="${x.id}">${t('join')}</button></div>`).join('') : `<p class="mut">${t('qNo')}</p>`;
P.quick = async () => {
  const r = N.ok ? await N.do('rooms') : { list: [] };
  return `<div class="pg">${N.ok ? `<button class="hero" data-do="one">${C.icon('friends')}<span><b class="ds">${t('qOne')}</b><small>${t('qOneS')}</small></span></button>
  <div><div class="hh"><h2>${t('qOff')}</h2><button class="btn sm" data-do="mk">+ ${t('qMk')}</button></div><div id="qof">${offers((r.list || []).filter(x => x.n < x.max))}</div></div>` : need()}
  <section class="pap"><h2>${t('qBotT')}</h2>${fld(t('qNP'), num('qn', Q.n, 2, 20) + pick('qp', [2, 3, 4, 6, 8, 10].map(x => [x, x]), Q.n))}${fld(t('qNC'), pick('qd', [5, 6, 7, 8, 9, 10].map(x => [x, x]), Q.deal))}${fld(t('opp'), pick('qs', [[1, t('qSoft')], [0, t('qBot')]], Q.soft), t(Q.soft ? 'qSoftS' : 'qBotS'))}<button class="btn go" data-do="qb">${t('start')}</button></section></div>`;
};
setInterval(async () => { if (APP.page !== 'quick' || TABLE.open || document.hidden || !N.ok) return; const r = await N.do('rooms'), e = $('#qof'); if (e && r.list) e.innerHTML = offers(r.list.filter(x => x.n < x.max)); }, 4000);
function mkOffer() { const h = () => `<h2>${t('qMk')}</h2>${fld(t('qNP'), pick('on', [2, 3, 4, 5, 6, 8, 10].map(x => [x, x]), O.n))}${fld(t('qNC'), pick('od', [5, 6, 7, 8, 9, 10].map(x => [x, x]), O.deal))}<button class="btn go" data-ok>${t('create')}</button><button class="btn gh" data-x>${t('cancel')}</button>`, f = async e => { const b = e.target.closest('button'); if (!b) return; if ('x' in b.dataset) return APP.dlg(); if ('ok' in b.dataset) { APP.dlg(); const r = await N.run('mk', { n: O.n, deal: O.deal, team: 0, ts: 2, packs: 1, mode: 'single', stake: 0, open: 1, level: 50 }); if (r) TABLE.enter(r.id); return; } O[b.dataset.do === 'on' ? 'n' : 'deal'] = +b.dataset.v; APP.dlg(h(), f); }; APP.dlg(h(), f); }

/* ---- 2. Turnirlar ---- */
const F = Object.assign({ max: 4, fee: 0, gift: 0, deal: 5, packs: 1, form: 'ko', vis: 'all', grp: '' }, S.get('tf', {})); let gs = [], tcode = '';
const prize = () => F.gift + F.fee * F.max, split = n => t(n < 4 ? 'tP1' : 'tP2'), VI = { all: 'tVall', f: 'tVf', g: 'tVg' };
P.tours = async () => {
  const r = await N.do('tours'); if (r.err) return need();
  return `<div class="pg"><section class="pap tcn">${C.icon('tour')}<h2>${t('tTour')}</h2><p>${t('tS')}</p><button class="btn go" data-go="mktour">+ ${t('tT')}</button><button class="btn" data-do="tcode">${t('tC')}</button></section>
  <div><h2>${t('tO')}</h2>${r.list.map(x => `<button class="row" data-go="tour-${x.id}">${C.avatar(x.av, 'ph')}<span class="rt"><b>${esc(x.name)}</b><small>${x.n}/${x.max} · ${t('tPr')} ${short(x.prize)} · ${x.fee ? `${t('tFee')} ${short(x.fee)}` : t('free')}</small></span><span class="btn sm go">${x.st === 'play' ? t('join') : x.inn ? '✓' : t('join')}</span></button>`).join('') || `<p class="mut">${t('noTour')}</p>`}</div></div>`;
};
P.mktour = async () => {
  if (!N.ok) return need(); if (F.vis === 'g') { const c = await N.do('chats'); gs = (c.list || []).filter(x => x.k !== 'dm'); if (!gs.some(x => x.id === F.grp)) F.grp = gs[0]?.id || ''; }
  const mp = E108.minPacks(F.form === 'one' ? F.max : 2, F.deal); if (F.packs < mp) F.packs = mp; if (F.packs > 20) F.packs = 20;
  return `<div class="pg"><section class="pap">${fld(t('qNP'), num('tn', F.max, 2, 20) + pick('tm', [2, 4, 8, 16, 20].map(x => [x, x]), F.max))}
  ${fld(t('tHow'), pick('tform', [['ko', t('tKo')], ['one', t('tOne')]], F.form))}${fld(t('qNC'), pick('tdl', [5, 6, 7, 8, 9, 10].map(x => [x, x]), F.deal))}${fld(t('packs'), num('tpk', F.packs, mp, 20))}
  ${fld(t('tFee'), pick('tfe', [0, 500, 1000, 5000, 10000].map(x => [x, x ? bit(x) : t('free')]), F.fee))}${fld(t('tGift'), pick('tgi', [0, 5000, 10000, 50000].map(x => [x, x ? bit(x) : t('noC')]), F.gift), t('tGiftS'))}
  ${fld(t('tWho'), pick('tvi', Object.entries(VI).map(([k, v]) => [k, t(v)]), F.vis) + (F.vis === 'g' ? gs.length ? `<small>${t('tPick')}</small>` + pick('tgr', gs.map(g => [g.id, esc(g.name)]), F.grp) : `<small>${t('tNoG')}</small>` : ''))}
  <div class="przb"><span>${t('tPr')}<small>${F.fee ? t('tPrM') + ' · ' : ''}${split(F.max)}</small></span><b>${C.icon('bit')} ${fmt(prize())}</b></div><button class="btn go" data-do="tmk">${t('tMk')}</button></section></div>`;
};
const old = P.tour;
P.tour = async id => {
  const r = await N.do('tour', { id, code: tcode }); if (r.err) return r.err === 'net' ? need() : `<div class="pg"><p class="emp">${t(r.err === 'guruh' ? 'tNoG2' : 'bGone')}</p><button class="btn" data-go="tours">${t('tour')}</button></div>`; const x = r.t; if (x.v !== 2) return old(id); at = Date.now();
  const me = N.me.id, own = x.owner === me, inn = x.pl.some(p => p.id === me), seat = p => `<div class="ts0">${C.avatar(p.av)}<b>${esc(p.name)}</b></div>`, info = `<div class="przb"><span>${t('tPr')}<small>${split(x.st === 'lobby' ? x.max : x.pl.length)}</small></span><b>${C.icon('bit')} ${fmt(x.prize)}</b></div><p class="tin">${t('tFee')}: <b>${x.fee ? fmt(x.fee) + ' ' + t('bit') : t('free')}</b> · ${x.deal} ${t('cards')} · ${t(x.form === 'one' ? 'tOne' : 'tKo')} · ${x.vis === 'g' ? esc(x.gname || '') : t(VI[x.vis])}</p>`;
  if (x.st !== 'lobby') { const nm = e => e === null || e === undefined ? '—' : esc(x.en[e][0].name);
    return `<div class="pg"><section class="pap tcn"><h2>${esc(x.name)}</h2>${info}${x.my ? `<button class="btn go" data-act="in" data-id="${x.my}">${t('toMatch')}</button>` : x.st === 'play' ? `<p>${t('tWait')}</p>` : ''}${(x.place || []).slice(0, 2).map((e, i) => e === null || e === undefined ? '' : `<div class="plc p${i}"><i>${i + 1}</i>${C.avatar(x.en[e][0].av)}<b>${nm(e)}</b><span>+${fmt(x.won?.[i] || 0)}</span></div>`).join('')}</section>
    ${x.form === 'one' ? `<div class="tgr">${x.pl.map(seat).join('')}</div>` : (x.rd || []).map((ms, i) => `<h2>${t('stage', { n: i + 1 })}</h2><div>${ms.map(m => `<div class="mr"><span class="${m.w === m.a ? 'ok' : m.w !== null ? 'no' : ''}">${nm(m.a)}</span><i>${m.b === null ? '' : ':'}</i><span class="${m.b !== null && m.w === m.b ? 'ok' : m.w !== null ? 'no' : ''}">${m.b === null ? '' : nm(m.b)}</span></div>`).join('')}</div>`).reverse().join('')}</div>`; }
  return `<div class="pg"><section class="pap tcn"><h2>${own ? t('tMy') : esc(x.name)}</h2><div class="org">${C.avatar(x.ownerAv)}<span><b>${esc(x.ownerName || '')}</b><small>${t('tOrg')}</small></span></div>${x.code ? `<button class="cde" data-do="tcp" data-v="${x.code}"><small>${t('tCode')}</small><b>${x.code}</b></button>` : ''}
  <div class="tgr">${x.pl.map(seat).join('')}${'<div class="ts0 e"><i></i></div>'.repeat(Math.max(0, x.max - x.pl.length))}</div><p>${x.pl.length}/${x.max} · ${t('tAuto')}</p>${info}<p class="tin">${t('tLeft')}: <b class="cnt" data-left="${x.left}">${mm(x.left)}</b></p>
  ${inn ? `<button class="btn go" data-do="tif" data-id="${id}" data-c="${x.code}" data-n="${esc(x.name)}">${t('tInvF')}</button><button class="btn bl" data-do="til" data-c="${x.code}">${t('tInvL')}</button>` : `<button class="btn go" data-do="tjn" data-id="${id}">${t('tJoin')}${x.fee ? ` · ${fmt(x.fee)}` : ''}</button>`}
  ${own && x.pl.length < x.max ? `<div class="rw"><button class="btn" data-do="tbt" data-id="${id}">${t('tBot')}</button>${x.pl.length > 1 ? `<button class="btn" data-do="tst" data-id="${id}">${t('tGo', { n: x.pl.length })}</button>` : ''}</div>` : ''}${own ? `<button class="btn gh" data-act="tk" data-id="${id}">${t('tKill')}</button>` : inn ? `<button class="btn gh" data-act="tx" data-id="${id}">${t('exitT')}</button>` : ''}</section></div>`;
};
const tlink = c => `${N.base}/r/${c}?ref=${N.me.id}`, open = async code => { const r = await N.do('tour', { id: '', code }); if (r.err) return APP.toast(t(r.err === 'guruh' ? 'tNoG2' : 'bGone')); tcode = code; APP.go('tour-' + r.t.id); };
async function invT(id, c, n) { const [r, h] = await Promise.all([N.run('friends'), N.do('chats')]); if (!r) return; const gr = (h.list || []).filter(x => x.k === 'group' || x.k === 'channel' && x.role > 0), L = r.list.slice().sort((a, b) => b.on - a.on);
  APP.dlg(`<h2>${t('tInvF')}</h2><button class="btn bl" data-sh>${t('tInvL')} · SMS, Telegram</button><div class="rs">${L.map(x => `<div style="grid-template-columns:40px 1fr auto">${C.avatar(x.av)}<span>${C.name(x, { sm: 1 })}<br><small>${x.on ? '🟢 ' + t('online') : t('away')}</small></span><button class="btn sm go" data-i="${x.id}">${t('send')}</button></div>`).join('')}${gr.map(x => `<div style="grid-template-columns:40px 1fr auto"><span class="ph gc">${esc(x.name[0])}</span><span>${esc(x.name)}<br><small>${t(x.k)}</small></span><button class="btn sm go" data-gr="${x.id}">${t('toAll')}</button></div>`).join('')}</div><button class="btn gh" data-x>${t('close')}</button>`, async e => { if (e.target.closest('[data-x]')) return APP.dlg(); if (e.target.closest('[data-sh]')) return APP.share(tlink(c), t('tInvM', { c })); const b = e.target.closest('[data-i],[data-gr]'); if (!b) return; b.disabled = true; const z = b.dataset.i ? await N.run('invtour', { id, ids: [b.dataset.i] }) : await N.run('say', { id: b.dataset.gr, inv: { t: c, n } }); if (z) { b.textContent = '✓'; if (z.n !== undefined && b.dataset.gr) APP.toast(t('invAll', { n: z.n })); } else b.disabled = false; }); }
N.on('tinv', d => { S.sfx('turn'); const m = t('tInvG', { n: esc(d.u.nick), t: esc(d.n) }); if (TABLE.open || SOC.inCall) return APP.note(t('tInvG', { n: d.u.nick, t: d.n }), () => open(d.c)); APP.dlg(`<div class="pf">${C.avatar(d.u.av)}<h2>${t('tTour')}</h2>${d.g ? `<p><b>${esc(d.g)}</b></p>` : ''}<p>${m}</p></div><button class="btn go" data-y>${t('join')}</button><button class="btn gh" data-x>${t('cancel')}</button>`, e => { const b = e.target.closest('button'); if (!b) return; APP.dlg(); if ('y' in b.dataset) open(d.c); }); });

/* ---- 3. Doʻst taklif qilish ---- */
const invite = () => N.has && N.me ? APP.share(`${N.base}/?ref=${N.me.id}`, t('invFM')) : APP.share('', t('shareT')), invCard = () => `<button class="hero iv0" data-do="inv">${C.icon('gift')}<span><b class="ds">${t('invF')}</b><small>${t('invFS')}</small></span></button>`;
/* saytda: tepada «Yuklab olish» (Play Marketda chiqqanidan keyin admin yoqadi) */
const web = !self.Capacitor?.isNativePlatform?.(); function banner() { const on = web && N.conf?.pub && !(S.get('dlx', 0) > Date.now()); let e = $('#dlb'); if (!on) { if (e) { e.remove(); document.documentElement.style.removeProperty('--sat'); } return; } if (e) return; e = document.createElement('div'); e.id = 'dlb'; e.innerHTML = `<img src="img/icon.png" alt=""><span><b>108 GO</b><small>${t('dlS')}</small></span><a class="btn sm go" href="https://play.google.com/store/apps/details?id=uz.go108.app&referrer=${encodeURIComponent('ref=' + (S.get('ref', '') || ''))}" target="_blank" rel="noopener">${t('dlB')}</a><button aria-label="${t('close')}">${C.ln('x')}</button>`; $('#app').append(e); document.documentElement.style.setProperty('--sat', '56px'); e.querySelector('button').onclick = () => { S.put('dlx', Date.now() + 864e5); banner(); }; }
N.on('up', banner); N.on('conf', () => setTimeout(banner));

/* ---- bosishlar ---- */
const setF = (k, v) => { F[k] = v; S.put('tf', F); APP.load(); }, setQ = (k, v) => { Q[k] = v; S.put('qf', Q); APP.load(); };
const DO = {
  one: () => APP.online(), mk: mkOffer, qn: b => setQ('n', Math.max(2, Math.min(20, Q.n + +b.dataset.d))), qp: b => setQ('n', +b.dataset.v), qd: b => setQ('deal', +b.dataset.v), qs: b => setQ('soft', +b.dataset.v), qb: () => APP.begin({ n: Q.n, team: 0, ts: 2, deal: Q.deal, packs: E108.minPacks(Q.n, Q.deal), mode: 'single', stake: 0, soft: Q.soft, level: 'auto' }),
  tn: b => setF('max', Math.max(2, Math.min(20, F.max + +b.dataset.d))), tm: b => setF('max', +b.dataset.v), tform: b => setF('form', b.dataset.v), tdl: b => { F.packs = 1; setF('deal', +b.dataset.v); }, tpk: b => setF('packs', F.packs + +b.dataset.d), tfe: b => setF('fee', +b.dataset.v), tgi: b => setF('gift', +b.dataset.v), tvi: b => setF('vis', b.dataset.v), tgr: b => setF('grp', b.dataset.v),
  async tmk(b) { if (F.vis === 'g' && !F.grp) return APP.toast(t('tNoG')); b.disabled = true; const r = await N.run('mktour', { v: 2, ...F }); if (r) { S.sfx('win'); APP.go('tour-' + r.id); } else b.disabled = false; },
  tcode: () => APP.ask(t('tC'), v => open(v.trim().toUpperCase().replace(/.*\/R\//, '').slice(0, 8))), tcp: async b => { try { await navigator.clipboard.writeText(b.dataset.v); APP.toast(t('copied')); } catch { APP.toast(b.dataset.v); } },
  async tjn(b) { b.disabled = true; if (await N.run('jointour', { id: b.dataset.id, code: tcode })) S.sfx('say'); APP.load(); }, tif: b => invT(b.dataset.id, b.dataset.c, b.dataset.n), til: b => APP.share(tlink(b.dataset.c), t('tInvM', { c: b.dataset.c })), async tbt(b) { b.disabled = true; await N.run('bottour', { id: b.dataset.id }); }, async tst(b) { b.disabled = true; await N.run('starttour', { id: b.dataset.id }); APP.load(); },
  topen: b => open(b.dataset.v), inv: invite
};
const clk = SOC.click; SOC.click = e => { const b = e.target.closest('[data-do]'); if (b && DO[b.dataset.do]) { DO[b.dataset.do](b); return true; } return clk(e); };
self.PLAY = { open, invite, invCard, tlink };
})();
