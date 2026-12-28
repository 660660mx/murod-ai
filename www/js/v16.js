/* 1.6: IQ, unvon va medallar, toʻliq profil kartasi (odam ham, bot ham), missiya turlari */
(function () {
'use strict';
const $ = s => document.querySelector(s), C = CARDS, S = STORE, N = NET, { fmt, esc, short } = TABLE;
S.me.iq ??= 100; S.me.mq ??= {};
const acc = () => N.has && N.me ? N.me : null, myIq = () => Math.round(acc()?.iq ?? S.me.iq);
const iq = n => n ? `<i class="iq ${n >= 120 ? 'hi' : n < 85 ? 'lo' : ''}">IQ-${Math.round(n)}</i>` : '';
const lbl = r => I18N.rank(r);
/* unvon va keyingi unvongacha yoʻl */
function rankBar(ball, rank) {
  const R = CAT.RANKS; if (rank >= 10) return `<div class="rkb">${C.pagon(rank)}<div><b>${lbl(rank)}</b><small>${t('rkMx')}</small><i class="pb"><i style="width:100%"></i></i></div></div>`; const a = R[rank][1], b = R[rank + 1][1];
  return `<div class="rkb">${C.pagon(rank)}<div><b>${lbl(rank)}</b><small>${t('rkNx', { r: lbl(rank + 1) })} · ${t('rkLf', { n: fmt(Math.max(0, b - ball)) })}</small><i class="pb"><i style="width:${Math.max(2, Math.min(100, (ball - a) / (b - a) * 100))}%"></i></i></div>${C.pagon(rank + 1)}</div>`;
}
const medal = s => `<div class="mdl">${CAT.medals(s).map(m => `<span class="${m.lv ? '' : 'z'}" title="${t('md_' + m.k)}"><b class="l${m.lv}">${m.e}</b><small>${t('md_' + m.k)}</small><i>${m.lv ? '★'.repeat(m.lv) : fmt(m.v) + '/' + fmt(m.nx)}</i></span>`).join('')}</div>`;
const gifts = L => { const n = new Map(); for (const g of L) { const k = g.split(':')[1]; n.set(k, (n.get(k) || 0) + 1); } return L.length ? `<p class="gl gl2">${[...n].map(([k, c]) => `<span>${C.giftI(k)}${c > 1 ? `<b>×${c}</b>` : ''}</span>`).join('')}</p>` : `<p class="nt">${t('gfNo')}</p>`; };
/* bitta karta: odam, bot yoki oʻzim. o.gifts boʻlmasa sovgʻa qatori chiqmaydi */
function card(u, o = {}) {
  const st = { games: u.games, wins: u.wins, best: u.best, qs: u.qs, mis: u.misn, iq: Math.max(u.iq || 0, u.iqb || 0) };
  return `<div class="pf pf6">${C.avatar(u.av, '', u.frame)}<h2>${C.name(u, { sm: 1, not: 1, noiq: 1 })}</h2>${C.title(u.av)}${o.sub ? `<p>${o.sub}</p>` : ''}<div class="iqb"><b>IQ-${Math.round(u.iq || 100)}</b><small>${t('iqT')}${u.iqb > u.iq ? ` · ${t('iqB')} ${u.iqb}` : ''}</small></div>${rankBar(u.ball || 0, u.rank || 0)}<p><span>${C.icon('bit')} <b>${short(u.bit || 0)}</b></span>${u.star !== undefined ? `<span>${C.icon('star')} <b>${fmt(u.star)}</b></span>` : ''}</p><p><b class="pc">${u.wp ?? 0}%${u.wpx ? '⭐' : ''}</b> · ${fmt(u.wins || 0)}/${fmt(u.games || 0)} · ${fmt(u.ball || 0)} ${t('sBall').toLowerCase()}${u.ms ? ' · ' + APP.dur(u.ms) : ''}</p>${o.more || ''}<h3>${t('mdT')}</h3>${medal(st)}${o.gifts ? `<h3>${t('gfAll')}${u.gn ? ' · ' + u.gn : ''}</h3>${gifts(o.gifts)}` : ''}</div>`;
}
/* Bot kartasi: ismi, IQ si, unvoni, medallari, boyligi; kompyuter ekani yozib qoʻyiladi */
function bot(x) { const s = CAT.botStat(x), u = { name: x.name, av: x.av, iq: x.iq || 80, rank: x.rank || 0, bit: x.rich, wp: x.pct, ...s, misn: s.mis }; APP.dlg(card(u, { sub: x.soft ? t('botC2') : t('botC', { n: x.pct }) }) + `<button class="btn go">${t('close')}</button>`, z => z.target.closest('button') && APP.dlg()); }
/* Oʻz kartam: internetsiz ham ochiladi */
async function mine() {
  const m = acc(); let u; if (m && N.ok) { const r = await N.do('prof', { id: m.id }); if (r.u) u = r.u; } if (!u) { const c = S.calc(), b = m || {}; u = { ...b, nick: b.nick || S.me.nick, av: b.av ?? S.me.av, iq: myIq(), rank: b.rank ?? CAT.rankOf(c.ball, 0, 0, 0), ball: b.ball ?? c.ball, bit: b.bit ?? S.me.bit, star: b.star, games: b.games ?? c.n, wins: b.wins ?? c.w, best: b.best ?? c.best, qs: b.qs ?? c.qs, wp: b.wp ?? c.pct, ms: b.ms ?? c.ms, misn: CAT.misSum(b.mis ?? S.me.mis, b.mq ?? S.me.mq), gifts: (b.inv || []).filter(x => x.startsWith('G:')) }; }
  APP.dlg(card(u, { gifts: u.gifts || [], sub: u.id ? `@${esc(u.user)} · ID ${u.id}` : '' }) + `<p class="nt">${t('iqS')}</p><button class="btn" data-a="r">${t('rkAll')}</button>${TABLE.open ? '' : `<button class="btn gh" data-a="s">${t('settings')}</button>`}<button class="btn gh" data-a="x">${t('close')}</button>`, e => { const a = e.target.closest('[data-a]')?.dataset.a; if (!a) return; if (a === 'r') return ladder(u.rank, mine); APP.dlg(); if (a === 's') APP.go('settings'); });
}
const ladder = (now, back) => APP.dlg(`<h2>${t('rkAll')}</h2><div class="rkl">${CAT.RANKS.map((r, i) => `<div class="${i === now ? 'on' : i < now ? 'ok' : ''}">${C.pagon(i)}<span><b>${lbl(i)}</b><small>${i < 11 ? fmt(r[1]) + ' ' + t('sBall').toLowerCase() : fmt(r[2]) + ' ⭐'}</small></span>${i <= now ? '<i>✓</i>' : ''}</div>`).join('')}</div><button class="btn go">${t('close')}</button>`, e => { if (e.target.closest('button')) { APP.dlg(); back?.(); } });

/* ---------- Missiyalar ---------- */
const KS = ['', 'b', 'c', 'd', 'q'], mx = k => k ? CAT.MT[k] : CAT.MIS, done = k => { const m = acc(); return k ? (m ? m.mq : S.me.mq)?.[k] || 0 : (m ? m.mis : S.me.mis) || 0; };
let tab = '', pg = -1; SOC.G.mt = v => { tab = v === '-' ? '' : v; pg = -1; }; SOC.G.mp = v => { pg = +v; };
const dn = {}; const land = cc => { const l = S.set.lang; dn[l] ||= (() => { try { return new Intl.DisplayNames([l, 'en'], { type: 'region' }); } catch { return null; } })(); return l === 'uz' ? I18N.CN[CAT.CC.indexOf(cc)] : dn[l]?.of(cc.toUpperCase()) || cc.toUpperCase(); }, flag = cc => String.fromCodePoint(...[...cc.toUpperCase()].map(c => 127397 + c.charCodeAt(0)));
const title = L => { const p = CAT.misP(L), m = CAT.mis(L); return p.k === 'c' ? `${flag(m.cc)} ${land(m.cc)}` : p.k ? `${t('mt_' + p.k)} · ${p.L}` : t('misN', { n: p.L }); };
const goal = m => t('mk_' + m.k, { n: m.n, x: m.x }), prize = m => `+${fmt(m.bit)} ${t('bit')}${m.star ? ` · +${m.star} ⭐` : ''}`, stage = (k, n) => k ? k + n : n;
SOC.P.mis = async () => {
  const k = tab, L = done(k), M = mx(k), nx = Math.min(M, L + 1), per = 25, P = Math.ceil(M / per), g = pg < 0 || pg >= P ? Math.floor((nx - 1) / per) : pg; setTimeout(() => ($('.ms1.nw')?.scrollIntoView({ block: 'center' }), document.querySelectorAll('.mps [aria-pressed=true]').forEach(e => e.scrollIntoView({ inline: 'center', block: 'nearest' }))), 60);
  return `<div class="pg"><div class="seg mps mtt" data-g="mt">${KS.map(x => `<button data-v="${x || '-'}" aria-pressed="${x === k}">${t('mt_' + x)}<small>${done(x)}/${mx(x)}</small></button>`).join('')}</div><div class="big"><strong>${L}</strong><div>${L}/${M}<div class="pb" style="margin-top:8px"><i style="width:${L / M * 100}%"></i></div><p class="mut">${t('ms_' + k)}</p></div></div><div class="seg mps" data-g="mp">${[...Array(P)].map((_, i) => `<button data-v="${i}" aria-pressed="${i === g}">${i * per + 1}–${Math.min(M, i * per + per)}${L >= Math.min(M, i * per + per) ? ' ✓' : ''}</button>`).join('')}</div><div>${[...Array(Math.min(per, M - g * per))].map((_, i) => { const n = g * per + i + 1, id = stage(k, n), m = CAT.mis(id); return `<div class="ms1 ${n <= L ? 'ok' : n === nx ? 'nw' : 'lk'}"><b class="mn ${k === 'c' ? 'fl' : ''}">${k === 'c' ? flag(m.cc) : n <= L ? '✓' : n}</b><span class="rt"><b>${k === 'c' ? `${n}. ${esc(land(m.cc))}${n <= L ? ' ✓' : ''}` : goal(m)}</b>${k === 'c' ? `<small>${goal(m)}</small>` : ''}<small>${t('misInf', { n: m.n, p: m.pct, d: m.deal })}</small><small class="mp">${prize(m)}</small></span>${n <= nx ? `<button class="btn sm ${n === nx ? 'go' : ''}" data-mis="${id}">${t(n === nx && L < M ? 'misGo' : 'again')}</button>` : ''}</div>`; }).join('')}</div></div>`;
};
async function open(L, how) {
  L = /^[bcdq]/.test(String(L)) ? String(L) : +L; if (!CAT.misOkId(L)) return; const m = CAT.mis(L); if (acc() && !N.ok) return APP.toast(t('offl'));
  if (m.team && acc() && how === undefined) return APP.dlg(`<div class="pf"><span class="gfb">🤝</span><h2>${title(L)}</h2><p>${t('mpS')}</p><p class="nt">${t('mpL', { n: m.ts })}</p></div><button class="btn go" data-h="0">🤖 ${t('mpB')}</button><button class="btn gold" data-h="1">👥 ${t('mpF')}</button><button class="btn gh" data-x>${t('cancel')}</button>`, e => { const b = e.target.closest('button'); if (!b) return; APP.dlg(); if (b.dataset.h) open(L, +b.dataset.h); });
  if (acc()) { const r = await N.run('mis', { L, lob: how ? 1 : 0 }); if (r) TABLE.enter(r.id); return; }
  APP.begin({ n: m.n, team: m.team ? 1 : 0, ts: m.ts || 2, deal: m.deal, packs: Math.max(m.packs || 1, E108.minPacks(m.n, m.deal)), mode: m.mode, stake: 0, level: 'pct', pct: m.pct, mis: L });
}
let last = null; const got = d => { last = d; if (d.nw) { S.sfx('win'); if (!acc()) { const p = CAT.misP(d.L); if (p.k) S.me.mq = { ...S.me.mq, [p.k]: p.L }; else S.me.mis = p.L; S.me.bit += d.bit; S.save(); } } const e = $('#msr'); if (e) e.innerHTML = html(); };
const html = () => { const d = last; if (!d) return ''; const p = CAT.misP(d.L), nx = d.ok && p.L < p.max ? stage(p.k, p.L + 1) : d.L; return `<p class="${d.ok ? 'pay' : 'nt'}">${title(d.L)}: ${t(d.ok ? 'misOk' : 'misNo')}${d.nw ? `<br>${prize({ bit: d.bit, star: d.star })}` : ''}</p><button class="btn go" data-a="mis" data-l="${nx}">${t(nx !== d.L ? 'misNx' : 'again')}</button>`; };
/* oflayn natija: shu bosqich navbatdagisimi */
const localGot = (L, ok) => { const p = CAT.misP(L), m = CAT.mis(L), nw = ok && p.L === done(p.k) + 1 && !acc(); got({ L, ok, nw, bit: nw ? m.bit : 0, star: 0 }); };
Object.assign(FUN, { mis: open, misGot: got, misHtml: html, newMis() { last = null; }, goal }); N.on('mis', got);

/* ---------- Oʻyin tugagach: IQ oʻzgarishi, xato jarimasi, yangi unvon ---------- */
function after(V) {
  const r = V.v.result, nm = i => esc(TABLE.name(i)); let h = ''; if (r?.mist?.n) h += `<p class="mst">⚠️ ${t('misT1', { a: nm(r.mist.i), b: nm(r.winner), n: r.mist.n })}</p>${r.mist.i === V.me ? `<p class="nt">${t('misYou')}</p>` : ''}`;
  if (V.v.phase === 'over' && V.iqd) h += `<p class="iqd ${V.iqd > 0 ? 'up' : 'dn'}">🧠 IQ-${myIq()} <b>${V.iqd > 0 ? '+' : '−'}${Math.abs(V.iqd)}</b></p>`; return h;
}
/* oflayn oʻyin IQ si (hisobsiz oʻyinchi uchun telefonda saqlanadi) */
function localIq(g, seats, win, cfg) { if (acc()) return 0; const a = S.me.iq, u = g.p[0].unit, foes = seats.filter((x, k) => k && g.p[k].unit !== u).map(x => x.iq || 90), b = CAT.iqNext(a, g.p[0], { win: win ? 1 : 0, foes, n: g.score.length, big: win && g.result ? g.result.add.reduce((x, y) => x + Math.max(0, y), 0) : 0, mis: cfg.mis && win }); S.me.iq = b; S.me.iqg = (S.me.iqg || 0) + 1; return Math.round((b - a) * 10) / 10; }
/* yangi unvon: sahifa ustida tabrik */
let rk = null; function watch(m) { if (!m) return; if (rk !== null && m.rank > rk) { const r = m.rank; S.sfx('win'); setTimeout(() => APP.note(t('rkUp', { r: lbl(r) }), () => mine()), 1200); } rk = m.rank; }
N.on('me', watch);
/* ---------- Telegram guruh va kanal ---------- */
const tgOpen = u => { if (TGW.on && TGW.W?.openTelegramLink) return TGW.W.openTelegramLink(u); window.open(u, '_blank', 'noopener'); }, tgm = () => N.ok && N.conf.tgm || {};
/* bosh sahifada bitta qator: bot, guruh, kanal, doʻst chaqirish, adminga yozish */
const strip = () => {
  if (!N.has || !S.me.ok) return ''; const o = tgm(), bu = !TGW.on && N.conf?.tg?.u, L = [bu && [`data-tgu="https://t.me/${esc(bu)}"`, 'bot', 'qBot', 'Telegram bot @' + bu], o.g && [`data-tgu="${esc(o.g.u)}"`, 'two', 'qGrp', `${t('tgG')}: ${o.g.n}`], o.c && [`data-tgu="${esc(o.c.u)}"`, 'send', 'qChn', `${t('tgC')}: ${o.c.n}`], ['id="shr"', 'addp', 'qInv', t('invF')], ['data-go="sup"', 'chat', 'qAdm', t('suT')]].filter(Boolean);
  return `<div class="tgr6">${L.map(([a, k, l, f]) => `<button ${a} aria-label="${esc(f)}">${C.ln(k)}<b>${t(l)}</b></button>`).join('')}</div>`;
};
document.addEventListener('click', e => { const b = e.target.closest('[data-tgu]'); if (b) { e.stopPropagation(); tgOpen(b.dataset.tgu); } }, true);
const toGroup = async (id, b) => { if (b) b.disabled = true; const r = await N.run('tggo', { id }); if (r) { S.sfx('win'); APP.toast(t('tgSent')); } else if (b) b.disabled = false; };
let adm = { t: 0, ok: false }; const isAdm = async () => { if (!TGW.on && !N.me?.tg || !tgm().c) return false; if (Date.now() - adm.t > 6e5) { const r = await N.do('tgadm'); adm = { t: Date.now(), ok: !!r.ok1 }; } return adm.ok; };
self.H16 = { strip, toGroup, isAdm, tgm, card, bot, mine, ladder, rankBar, medal, gifts, iq, myIq, title, after, localIq, localGot, land, flag, done };
})();
