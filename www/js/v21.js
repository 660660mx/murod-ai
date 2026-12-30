/* 2.1: ixcham bosh sahifa va son belgilari, 1x1 tanlovi, qaytarish, orqaga aylantirish, oʻtkazma, referal, xulosa */
(function () {
'use strict';
const $ = s => document.querySelector(s), C = CARDS, S = STORE, N = NET, { esc, fmt, short } = TABLE, P = SOC.P, nb = n => fmt(n).replace(/ /g, '\u00a0'), v21 = () => N.conf?.v21 || {};
const dlg = (h, f) => APP.dlg(h, e => { const b = e.target.closest('button'); if (!b) return; if ('x' in b.dataset) return APP.dlg(); f?.(b, e); });

/* ---------- 1. Bosh sahifa ---------- */
const row5 = () => `<div class="r5">${[['data-go="mis"', C.icon('mis'), 'h5m', `${(N.me && N.has ? N.me.mis : S.me.mis) || 0}`], N.conf?.gdv ? ['data-h20="guide"', '🎬', 'h5g'] : null, ['data-go="earn"', '💰', 'h5e'], ['data-go="an"', '🔍', 'h5a'], ['data-go="near"', '📶', 'h5n']].filter(Boolean).map(([d, i, k, n]) => `<button ${d}><span>${i}</span><b>${t(k)}</b>${+n ? `<i class="cnt">${n}</i>` : ''}</button>`).join('')}</div>${P.pulB()}`;
/* ---------- haqiqiy daromad: oʻz botidan ulush, dars videosi va reklama maslahatlari ---------- */
const pc = () => N.conf?.pul, inApk = () => !!self.Capacitor?.isNativePlatform?.(); P.pulOk = () => !!(pc() && N.conf?.tg?.u && (pc().a || !inApk())); P.pulB = () => P.pulOk() ? `<button class="pulb" data-go="pul"><span>💵</span><b>${t('pulT')}</b><small>${t('pulS', { n: pc().s })}</small><i>▶</i></button>` : '';
P.pul = () => { const c = pc(); if (!P.pulOk()) return P.earn(); const st = (i, k) => `<div class="puls"><b>${i}</b><p>${t(k, { n: c.s, h: c.h, m: c.m })}</p></div>`; return `<div class="pg"><button class="pulv" data-h20="gpul" style="background-image:url('${N.base}/qollanma/pul-${['uz', 'ru', 'en'].includes(S.set.lang) ? S.set.lang : 'en'}.jpg')" aria-label="${t('pulV')}"><span>▶</span><b>${t('pulV')}</b></button>
  <section class="pap"><h2>💵 ${t('pulT')}</h2><p>${t('pul0', { n: c.s })}</p>${st(1, 'pul1')}${st(2, 'pul2')}${st(3, 'pul3')}<button class="btn go" data-h20="bown">🤖 ${t('pulO')}</button></section>
  <section class="pap"><h2>📣 ${t('pulR')}</h2>${['pulr1', 'pulr2', 'pulr3', 'pulr4'].map(k => `<p>• ${t(k)}</p>`).join('')}<button class="btn" data-do="inv">${t('share')}</button></section><p class="mut">⚠️ ${t('pulN')}</p><button class="btn gh" data-go="earn">💰 ${t('eaT')}</button></div>`; };
let cn = S.get('cn21', {}); const VER = 21, NEWS = { settings: 3, items: 2 }, seen = k => S.get('sn_' + k, 0);
/* har plitkaning burchagidagi son: halaqit bermaydi, kirib koʻrilgach yangilik belgisi yoʻqoladi */
function val(k) {
  const c = cn; if (k === 'champs') return c.ch; if (k === 'live') return c.n; if (k === 'tours') return c.tours; if (k === 'friends') return c.frn ? `${c.fr}/${c.frn}` : ''; if (k === 'leader') return c.lead ? '#' + short(c.lead) : ''; if (k === 'ach') return c.ach != null ? c.ach + '%' : '';
  if (k === 'news') return c.nw && c.nw > seen('news') ? 'r' + Math.min(99, Math.max(1, c.nw - seen('news'))) : ''; if (k in NEWS) return seen(k) < VER ? 'r' + NEWS[k] : ''; return '';
}
const cnt = k => { const v = val(k), r = String(v ?? '')[0] === 'r'; return v ? `<i class="cnt ${r ? 'nw' : ''}" data-cn="${k}">${r ? String(v).slice(1) : v}</i>` : `<i class="cnt" data-cn="${k}" hidden></i>`; };
function counts(o) { cn = o; S.put('cn21', { ...o }); document.querySelectorAll('.tiles [data-cn]').forEach(e => { e.outerHTML = cnt(e.dataset.cn); }); }
const go0 = APP.go; APP.go = (p, k) => { const q = p.split('-')[0]; if (q === 'news') S.put('sn_news', cn.nw || seen('news')); if (q in NEWS) S.put('sn_' + q, VER); return go0(p, k); };

/* ---------- 2. 1x1: odam yoki kuchi teng bot ---------- */
const mine = () => { const m = N.has && N.me, c = S.calc(), n = m ? m.games : c.n, w = m ? m.wp : c.pct; return n > 4 ? Math.max(5, Math.min(95, w)) : 50; }, lvOf = p => Math.max(0, Math.min(200, Math.round(p / 5) * 10));
function one() {
  let p = S.get('o1p', null); const own = Math.round(mine() / 5) * 5; if (p == null) p = own; const nm = () => { const l = lvOf(p); return `<b>${p}%</b> · ${t('lv' + l)} · IQ ${l}${l === 200 ? '+' : ''}${p === own ? ` · <em>${t('o1M')}</em>` : ''}`; };
  dlg(`<h2>⚔️ ${t('o1T')}</h2><button class="btn go o1p" data-p><b>👤 ${t('o1P')}</b><small>${t('o1PS')}</small></button><div class="o1b"><p id="o1n">${nm()}</p><input type="range" id="o1r" min="0" max="100" step="5" value="${p}" aria-label="${t('o1BS')}"><p class="nt">${t('o1BS')}</p><button class="btn" data-b>🤖 ${t('o1B')}</button></div><button class="btn gh" data-x>${t('cancel')}</button>`, async b => {
    if ('p' in b.dataset) { APP.dlg(); return N.ok ? APP.online() : APP.toast(t(N.has ? 'offl' : 'noServer')); } if (!('b' in b.dataset)) return; S.put('o1p', p === own ? null : p); APP.dlg(); const lv = lvOf(p);
    if (N.ok) { const r = await N.run('mk', { lv, n: 2, team: 0, deal: 5, packs: 1, mode: 'single', name: t('lv' + lv) }); if (r) return TABLE.enter(r.id); } APP.begin({ lv, n: 2, team: 0, ts: 2, deal: 5, packs: 1, mode: 'single', stake: 0 });
  }); $('#o1r').oninput = e => { p = +e.target.value; $('#o1n').innerHTML = nm(); };
}

/* ---------- 3. Yurishni qaytarish ---------- */
const canUnd = V => { const c = V.cfg; return !(c.tour || c.long || c.mis || c.near || c.rw || V.wt || V.watch || c.stake && c.cur === 's'); }, human = V => V.seats.some((x, i) => i !== V.me && x.uid && !x.bot && !x.quit), cost = V => (human(V) ? v21().uh : v21().ub) ?? (human(V) ? 50 : 5);
function table(D, V) { const b = $('#undb'); if (b) { b.hidden = !(canUnd(V) && V.v.phase === 'play' && !V.v.p[V.me].out && N.has); b.innerHTML = `↩️<small>${cost(V)}⭐</small>`; } }
function undo(D, V) { if (!N.ok) return APP.toast(t('offl')); const n = cost(V); if (N.me.star < n) return SOC.noStar(n - N.me.star); dlg(`<div class="pf"><span class="gfb">↩️</span><h2>${t('unB')}</h2><p>${t('unS')}</p></div><button class="btn gold" data-y>${t('unB')} · ${n} ⭐</button><button class="btn gh" data-x>${t('cancel')}</button>`, b => { if (!('y' in b.dataset)) return; APP.dlg(); if (D.on) D.send({ a: 'und' }); else D.undo(); }); }

/* ---------- 4. Oʻyinni video kabi orqaga aylantirish ---------- */
const canRw = (D, V) => { const c = V.cfg; return !V.wt && !c.tour && !c.long && !c.mis && !c.near && !(c.stake) && !human(V) && V.v.result?.champion !== V.v.p[V.me].u && (!D.on || D.an?.x) && (D.on || D.g?.rc); };
const rwBtn = (D, V) => canRw(D, V) ? `<button class="btn bl" data-a="rw">${t('rwB')}</button>` : V.v.phase === 'over' && D.on && !human(V) ? '<span id="rwh"></span>' : '';
function rewind(D, V) {
  const x = D.on ? BOOK.parse(D.an.x) : { o: D.g.o, p: V.seats, rc: D.g.rc }, n = x.p.length, tl = D.on ? D.an.tl : D.g.tl, L = BOOK.steps(x.o, n, x.rc), F = []; if (!L.length) return; BOOK.replay({ o: x.o, p: Array(n).fill(0).map(() => ({})), rc: x.rc }, (g, i, a, c, s, at) => { F[at.n] = JSON.stringify(g.view(V.me)); }); const last = V; let k = F.length - 1, tm = 0;
  const e = document.createElement('div'); e.id = 'rwp'; e.innerHTML = `<p id="rwt"></p><input type="range" id="rwr" min="0" max="${F.length - 1}" value="${k}" aria-label="${t('rwB')}"><div class="rw"><button class="ib" data-s="-1" aria-label="−1">⏮</button><button class="ib" data-pl>◀◀</button><button class="ib" data-s="1" aria-label="+1">⏭</button><button class="btn go" data-ok>▶ ${t('rwG')}</button><button class="ib" data-x aria-label="${t('cancel')}">✕</button></div><small>${t('rwN')}</small>`;
  const put = () => { TABLE.V = { ...last, st: 'play', watch: 1, v: JSON.parse(F[k]), ev: [], h: undefined, left: 0, at: Date.now() }; TABLE.draw(); $('#lk').hidden = true; $('#rwt').textContent = t('rwT', { a: k + 1, b: F.length }); $('#rwr').value = k; }, set = q => { k = Math.max(0, Math.min(F.length - 1, q)); put(); }, stop = () => { clearInterval(tm); tm = 0; };
  $('#game').append(e); $('#game').classList.add('rwm'); e.querySelector('#rwr').oninput = z => { stop(); set(+z.target.value); }; const end = () => { stop(); e.remove(); $('#game')?.classList.remove('rwm'); };
  e.onclick = z => { const b = z.target.closest('button'), d = b?.dataset; if (!d) return; if (d.s) { stop(); return set(k + +d.s); } if ('pl' in d) return tm ? stop() : void (tm = setInterval(() => k ? set(k - 1) : stop(), 180)); if ('x' in d) { end(); TABLE.V = last; TABLE.draw(); return TABLE.result(); } if ('ok' in d) { end(); TABLE.V = { ...last, st: 'x' }; if (D.on) { D.an = null; D.send({ a: 'rw', n: k }); } else D.rewind(k); } };
  put(); tm = setInterval(() => k > 0 ? set(k - 1) : stop(), Math.max(60, Math.min(220, 2600 / F.length)));
}

/* ---------- 5. Xatolar va oxirgi 10 oʻyin xulosasi ---------- */
const top3 = L => { const m = {}; for (const k of L) m[k] = (m[k] || 0) + 1; return Object.entries(m).sort((a, b) => b[1] - a[1]); };
function mist(an) { const L = top3(an.r.q?.[an.me] || []); return an.r.P[an.me] ? `<div class="m1"><b>${t('m10M')}</b>${L.length ? `<ul>${L.slice(0, 4).map(([k, n]) => `<li>${t('q_' + k)}${n > 1 ? ` <em>×${n}</em>` : ''}</li>`).join('')}</ul>` : `<p>✨ ${t('m10N')}</p>`}</div>` : ''; }
function sum10(L) {
  const me = x => x.s.findIndex(q => q.id && (q.id === N.me?.id || q.id === 'me')), R = L.map(x => { const i = me(x); return i < 0 ? null : { p: x.P[i], w: x.P[i]?.u === x.w, q: x.q?.[i] || [] }; }).filter(x => x?.p && x.p.A != null); if (R.length < 2) return ''; const av = a => a.length ? a.reduce((x, y) => x + y, 0) / a.length : 0, h = Math.floor(R.length / 2), nw = Math.round(av(R.slice(0, h).map(x => x.p.A))), od = Math.round(av(R.slice(h).map(x => x.p.A))), E = top3(R.flatMap(x => x.q)), all = Math.round(av(R.map(x => x.p.A))), sum = E.reduce((a, x) => a + x[1], 0), z = E.slice(0, 3).reduce((a, x) => a + x[1], 0), up = sum ? Math.max(1, Math.round((100 - all) * z / sum * .7)) : 0, mm = R.map(x => x.p.mm).filter(x => x != null), sp = R.map(x => x.p.sp).filter(Boolean);
  return `<section class="pap m10"><h2>📋 ${t('m10', { n: R.length })}</h2><div class="kv"><div><span>${t('mA')}</span><b>${all}%</b></div><div><span>${t('m10W')}</span><b>${R.filter(x => x.w).length}/${R.length}</b></div>${mm.length ? `<div><span>${t('mM')}</span><b>${Math.round(av(mm))}%</b></div>` : ''}${sp.length ? `<div><span>${t('mS')}</span><b>${t('secS', { n: Math.round(av(sp) * 10) / 10 })}</b></div>` : ''}</div><p><b>${nw > od + 1 ? '📈 ' + t('m10U', { a: od, b: nw }) : nw < od - 1 ? '📉 ' + t('m10D', { a: od, b: nw }) : '➡️ ' + t('m10S', { b: nw })}</b></p>${E.length ? `<h3>${t('m10E')}</h3>${E.slice(0, 5).map(([k, n]) => `<div class="kvr"><span>${t('q_' + k)}</span><b>×${n}</b></div>`).join('')}<p class="mut">${t('m10T', { n: up })}</p>` : `<p>✨ ${t('m10N')}</p>`}</section>`;
}

/* ---------- 6. Oʻtkazma ---------- */
function xfer(u) {
  let k = 'b'; const c = v21(), h = () => { const L = k === 'b' ? [1000, 5000, 10000, 50000, 100000] : [1, 5, 10, 50, 100], my = k === 'b' ? N.me.bit : N.me.star; return `<div class="pf">${C.avatar(u.av, '', u.frame)}<h2>${C.name(u, { sm: 1 })}</h2></div><div class="seg"><button data-k="b" aria-pressed="${k === 'b'}">${t('bit')}</button><button data-k="s" aria-pressed="${k === 's'}">⭐ ${t('stars1')}</button></div><p>${C.icon(k === 'b' ? 'bit' : 'star')} <b>${fmt(my)}</b></p><div class="chips">${L.filter(x => x <= my).map(x => `<button data-n="${x}">${fmt(x)}</button>`).join('')}</div><input class="in dk0" id="xfn" inputmode="numeric" maxlength="12" placeholder="0" aria-label="${t('xfT')}"><p class="nt">${t('xfS', { b: nb(c.xm || 0), s: nb(c.xs || 0), u: t('bit') })}</p><button class="btn gold" data-ok>${t('xfT')}</button><button class="btn gh" data-x>${t('cancel')}</button>`; };
  const f = b => { const d = b.dataset; if (d.k) { k = d.k; return dlg(h(), f); } if (d.n) { $('#xfn').value = d.n; return; } if (!('ok' in d)) return; const n = +$('#xfn').value.replace(/\D/g, ''); if (!n) return $('#xfn').focus(); if (k === 's' && n > N.me.star) return SOC.noStar(n - N.me.star); if (k === 'b' && n > N.me.bit) return APP.toast(t('noFunds')); const a = k === 'b' ? `${fmt(n)} ${t('bit')}` : `${fmt(n)} ⭐`; dlg(`<h2>${t('xfT')}</h2><p>${t('xfQ', { n: esc(u.nick), a })}</p><button class="btn gold" data-y>${t('send')}</button><button class="btn gh" data-x>${t('cancel')}</button>`, async q => { if (!('y' in q.dataset)) return; APP.dlg(); if (await N.run('xfer', { id: u.id, [k === 'b' ? 'bit' : 'star']: n })) { S.sfx('win'); APP.toast(t('sent')); if (!TABLE.open) APP.load(); } }); }; dlg(h(), f);
}
N.on('xfer', d => { S.sfx('win'); const a = [d.bit && `${fmt(d.bit)} ${t('bit')}`, d.star && `${fmt(d.star)} ⭐`].filter(Boolean).join(' + '); APP.note(t('xfG', { n: d.nick, a }), () => APP.go('led')); }); N.on('tback', d => APP.note(t('tfW', { n: `${fmt(d.bit)} ${t('bit')}` })));

/* ---------- 7. Referallar ---------- */
P.ref = async () => { const r = await N.do('refday'); if (r.err) return SOC.need(); const c = v21(), kv = (a, b) => `<div><span>${a}</span><b>${b}</b></div>`; return `<div class="pg"><div class="big"><strong>${r.n}</strong><div>${t('rfT')}<p class="mut">${t('rfA')}: <b>${fmt(r.all)}</b> ${t('bit')}</p></div></div><section class="pap"><p>${t('rfS', { a: c.rw, b: c.rb })}</p><button class="btn go" data-do="inv">${t('share')}</button></section><h2>${t('rfD')}</h2><div class="kv">${kv(t('rfW'), fmt(r.now.win))}${kv(t('rfB'), fmt(r.now.buy))}</div>${r.days.length ? `<div>${r.days.map(d => `<div class="kvr"><span>${d.day}</span><b>+${fmt(d.win + d.buy)} ${t('bit')}</b></div>`).join('')}</div>` : ''}<div>${r.list.map(u => `<button class="row" data-prof="${u.id}">${C.avatar(u.av, 'ph' + (u.on ? ' on' : ''), u.frame)}<span class="rt"><b>${C.name(u)}</b><small>${u.wp}% · ${fmt(u.games)}</small></span></button>`).join('')}</div></div>`; };
async function refday() { if (S.get('rfd', '') === new Date().toDateString()) return; const r = await N.do('refday'); if (r.err) return; S.put('rfd', new Date().toDateString()); if (r.win + r.buy > 0) APP.note(`👥 ${t('rfY')}: +${fmt(r.win + r.buy)} ${t('bit')}`, () => APP.go('ref')); } N.on('up', () => setTimeout(refday, 6000));

const clk = SOC.click; SOC.click = e => { const b = e.target.closest('[data-h21]'); if (!b) return clk(e); const k = b.dataset.h21; ACT[k]?.(b); return true; }; const ACT = {};
self.H21 = { ACT, row5, cnt, counts, one, table, undo, rwBtn, rewind, mist, sum10, xfer, cost, canUnd, human, ad: () => '' };
if (S.me.ok && APP.page === 'home' && !TABLE.open) APP.go('home', true);
})();
