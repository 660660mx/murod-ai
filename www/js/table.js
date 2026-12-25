/* Oʻyin stoli. Bitta ekran, ikki manba: telefonning oʻzi (mashq) yoki server (onlayn).
   Ikkalasi ham bir xil holat beradi: V = { st, cfg, host, me, seats, v, ev, left, pay } */
(function () {
'use strict';
const $ = s => document.querySelector(s), { Game, rankOf, suitOf, sum } = E108, C = CARDS, S = STORE;
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => '&#' + c.charCodeAt(0) + ';'), fmt = n => { n = Math.round(n); return String(Math.abs(n)).replace(/\B(?=(\d{3})+$)/g, ' ').replace(/^/, n < 0 ? '−' : ''); };
const short = n => n >= 1e6 ? (n / 1e6).toFixed(n < 1e7 ? 1 : 0) + ' mln' : n >= 1e4 ? Math.round(n / 1e3) + ' ming' : fmt(n);
let V = null, D = null, up = null, busy = false, framed = '', endT, say = [], rtc = null, unread = 0;
const v = () => V.v, me = () => V.me, seat = i => V.seats[i], name = i => i === me() ? (S.me.nick || t('you')) : seat(i)?.name || '';
const open = () => !$('#game').hidden, mine = () => V.st === 'play' && v().phase === 'play' && v().turn === me() && !busy;
const TURN = 15000, money = (n, c) => c === 's' ? `${fmt(n)} ⭐` : `${short(n)} ${t('bit')}`, big = () => (V.cfg.team ? V.cfg.ts * 2 : V.cfg.n) > 8 && NET.conf.sfu;
/* Kuchli bot alohida oqimda oʻylaydi; boʻlmasa shu yerning oʻzida */
let wk, wq = new Map(), wi = 0; function think(g, i, skill) { if (wk === undefined) try { wk = new Worker('js/worker.js'); wk.onmessage = e => { wq.get(e.data.id)?.(e.data.m); wq.delete(e.data.id); }; wk.onerror = () => { wk = null; for (const f of wq.values()) f(null); wq.clear(); }; } catch { wk = null; } if (!wk) return Promise.resolve(null); return new Promise(r => { const id = ++wi; wq.set(id, r); setTimeout(() => { if (wq.delete(id)) r(null); }, 2500); wk.postMessage({ id, g: g.toJSON(), i, skill, ms: 260 }); }); }
const wp = i => { const x = seat(i); return x.bot ? x.pct : x.wp; };

/* ---- 1. Mashq: oʻyin telefonning oʻzida ---- */
function Local(cfg, sv) {
  let g, ms = sv ? sv.ms : 0, t0 = Date.now(), tm, tk = -1, dl = 0, rest = 0, done = false, watch = false; const L = this; L.on = false;
  if (sv) { g = Game.load(sv.g); L.seats = sv.seats; } else {
    const n = cfg.team ? cfg.ts * 2 : cfg.n, off = Math.floor(Math.random() * 20); cfg.n = n; const k = [...Array(20).keys()].map(x => (x + off) % 20).filter(x => x !== S.me.av);
    const pct = () => cfg.level === 'auto' ? Math.round(S.me.skill * 20) * 5 : cfg.level === 'pct' ? cfg.pct : CAT.mixPct(Math.random);
    L.seats = [{ me: 1 }, ...Array.from({ length: n - 1 }, (_, i) => CAT.bot(k[i % k.length] + 20 * Math.floor(i / k.length), pct(), Math.random))];
    S.me.bit -= cfg.stake; g = new Game({ deal: cfg.deal, packs: cfg.packs, mode: cfg.mode, teams: cfg.team ? 2 : 0 }, L.seats.map(() => ({}))); S.save();
  }
  const N = g.p.length, U = g.score.length, u = g.p[0].unit; let pay;
  const mySeat = () => { const c = S.calc(); const m = NET.has && NET.me; return { name: S.me.nick, av: S.me.av, frame: m?.frame, prem: m?.prem, emo: m?.emo, wp: c.pct, rich: S.me.bit, uid: 'me' }; };
  const save = () => S.game.save(done ? null : { g: g.toJSON(), cfg, seats: L.seats, ms: ms + Date.now() - t0 });
  const myTurn = () => g.phase === 'play' && g.turn === 0 && g.active(0) && !watch;
  function push() { if (myTurn()) { if (tk !== g.mv) { tk = g.mv; dl = Date.now() + TURN; } } else tk = -1;  const ev = g.evFor(0); g.ev = []; if (g.phase === 'over') record(g.result.champion === u); else if (g.phase === 'roundEnd' && g.out[u] && !done) record(false); L.seats[0] = mySeat(); save(); show({ st: g.phase === 'over' ? 'done' : 'play', cfg, me: 0, seats: L.seats, v: g.view(0), ev, watch, pay, left: tk < 0 ? 0 : Math.max(1, dl - Date.now()) }); loop(); }
  function record(win) { if (done) return; done = true; const share = cfg.team ? N / 2 : 1; pay = win ? (cfg.stake ? Math.floor(cfg.stake * N / share) : 500) : 0; S.me.bit += pay; const r = g.result, qs = win && r.winner === 0 && r.card !== null && r.card % 36 === 6;
    S.addLog({ t: Date.now(), ms: Math.min(108e5, ms + Date.now() - t0), w: win ? 1 : 0, b: win ? 10 + 5 * Math.min(18, U - 2) : 1, d: pay - cfg.stake, n: N, tm: cfg.team, qs: qs ? 1 : 0 }); S.me.skill = Math.min(1, Math.max(.1, S.me.skill + ((win ? 1 : 0) - 1 / U) * .1)); S.game.save(null); S.save(); }
  function loop() {
    clearTimeout(tm); if (g.phase !== 'play') return; const i = g.turn; if (myTurn()) { if (!document.hidden) tm = setTimeout(() => { if (Date.now() < dl - 40) return loop(); g.timeout(0); push(); }, Math.max(0, dl - Date.now())); return; }
    let d = [1500, 950, 450][S.set.speed] * (N > 12 ? .4 : N > 6 ? .65 : 1); if (g.unsaid === 0) d = Math.max(d, 2600); if (watch) d = 60;
    const k = L.seats[i].pct ? L.seats[i].pct / 100 : .5, mv = g.mv, ask = !watch && k >= .7 && g.nActive <= 10 ? think(g, i, k) : null;
    tm = setTimeout(async () => { if (document.hidden) return loop(); const m = ask && await ask; if (D !== L || g.mv !== mv || g.turn !== i || g.phase !== 'play') return; if (m) BOT108.move(g, i, m, k); else BOT108.step(g, i, k, watch ? 4 : 45, watch ? 10 : 400); push(); }, d);
  }
  L.act = (a, x = {}) => { if (a === 'play') g.play(0, x.c, x.s); else if (a === 'draw') g.draw(0); else if (a === 'pass') g.pass(0); else if (a === 'say') g.say(0); else if (a === 'next') { if (g.phase !== 'roundEnd') return; g.deal(); } else if (a === 'watch') { watch = true; g.deal(); } push(); };
  L.hide = h => { if (tk < 0) return; if (h) { rest = Math.max(1500, dl - Date.now()); clearTimeout(tm); } else if (rest) { dl = Date.now() + rest; rest = 0; } };
  L.again = () => { L.stop(); if (S.me.bit < cfg.stake) { APP.toast(t('noFunds')); return hide(); } start(cfg); };
  L.stop = () => { clearTimeout(tm); if (!done) { ms += Date.now() - t0; t0 = Date.now(); save(); } }; L.quit = () => { if (!done) { g.result = null; record(false); } clearTimeout(tm); };
  L.go = push;
}
/* ---- 2. Onlayn: server stoli ---- */
function Online(id) {
  const L = this; L.on = true; L.id = id; let ws, dead = false, tries = 0, pg; say = []; unread = 0;
  function conn() {
    ws = NET.table(id); ws.onopen = () => { tries = 0; clearInterval(pg); pg = setInterval(() => ws.readyState === 1 && ws.send('{"a":"ping"}'), 25000); };
    ws.onmessage = e => { const d = JSON.parse(e.data); if (d.t === 'v') { show(d); voice(); } else if (d.t === 'chat') { if (d.all) say = d.all; else { say.push(d.one); say = say.slice(-60); if (d.one.i !== me() && !$('#tc')) { unread++; bubble(d.one); } } chatDraw(); badge(); } else if (d.t === 'rtc') rtcGot(d); else if (d.t === 'err') APP.toast(NET.why(d.e)); else if (d.t === 'bye') { dead = true; if (d.r !== 'boshqa') { APP.toast(NET.why(d.r === 'money' ? 'money' : d.r)); hide(); } } };
    ws.onclose = e => { clearInterval(pg); if (dead || e.code === 4000 || e.code === 4001 || D !== L) return; if (++tries > 12) { APP.toast(t('offl')); return hide(); } setTimeout(() => D === L && !dead && conn(), Math.min(6000, 500 * tries)); };
  }
  const send = L.send = o => { if (ws?.readyState === 1) ws.send(JSON.stringify(o)); else APP.toast(t('offl')); };
  L.act = (a, x = {}) => send({ a, ...x }); L.again = () => { const c = V.cfg; L.stop(); hide(); if (c.quick) APP.quick(); else APP.go('create'); }; L.stop = () => { dead = true; clearInterval(pg); rtc?.close(); rtc = null; ws?.close(); }; L.quit = () => { send({ a: 'leave' }); L.stop(); }; L.go = conn;
}
let big0 = false; function rtcMake() { return rtc ||= (big0 = big()) ? new SFU(NET.me.id, sfu => { D?.send?.({ a: 'av', mic: !!rtc?.tr.audio, cam: !!rtc?.tr.video, sfu }); }, () => faces()) : new RTC(NET.me.id, (to, d) => D?.send?.({ a: 'rtc', to, d }), () => faces()); }
const humans = () => V.seats.filter(x => x.uid && !x.bot && x.on && !x.quit);
async function rtcGot(d) { if (big() || humans().length > 8) return; await rtcMake().got(d.from, d.d); faces(); }
/* Katta stolda: hozir yurayotgan, undan oldingi 4 va keyingi 5 kishi eshitiladi; 8 tagacha kamera koʻrinadi */
function near() { const o = [], n = V.seats.length, g = V.v; if (!g) return V.seats.map((_, i) => i); let c = g.turn; o.push(c); for (let k = 1; k <= 5; k++) { o.push((c + g.dir * k + n * 5) % n); if (k < 5) o.push((c - g.dir * k + n * 5) % n); } return [...new Set(o)]; }
function voice() { if (big()) { if (!rtc && !V.seats.some(x => x.sfu && x.uid !== NET.me.id)) return; const o = near(), a = new Set(o), vd = new Set([...o, ...V.seats.keys()].filter(i => V.seats[i].cam && i !== me()).slice(0, 8)); return rtcMake().want(V.seats.map((x, i) => ({ id: x.uid, sfu: x.sfu, a: a.has(i), v: vd.has(i) })).filter(x => x.id && x.sfu)); } if (!rtc) return; if (rtc.tr.audio || rtc.tr.video) { const h = humans(); if (h.length <= 8) rtc.sync(h.map(x => x.uid)); } else { const ids = humans().map(x => x.uid); for (const i of [...rtc.p.keys()]) if (!ids.includes(i)) rtc.drop(i); } }
async function media(k) { if (!big() && humans().length > 8) return APP.toast(t('micMax')); const r = rtcMake(), on = !r.tr[k]; if (await r.set(k, on) === false && on) return; if (!big0) D.send({ a: 'av', mic: !!r.tr.audio, cam: !!r.tr.video }); voice(); top(); }
function faces() { if (!V || !open()) return; V.seats.forEach((x, i) => { const el = $('#p' + i + ' .av'); if (!el) return; const own = i === me(), st = own ? rtc?.local() : rtc?.hasVideo(x.uid) ? rtc.st.get(x.uid) : null; let vd = el.querySelector('video'); if (st) { if (!vd) { vd = document.createElement('video'); vd.playsInline = vd.muted = vd.autoplay = true; if (own) vd.style.transform = 'scaleX(-1)'; el.append(vd); } if (vd.srcObject !== st && (!own || vd.srcObject?.getTracks()[0] !== st.getTracks()[0])) { vd.srcObject = st; vd.play().catch(() => { }); } } else vd?.remove(); }); }

/* ---- 3. Ekran ---- */
function start(c) { if (D) D.stop(); D = new Local({ ...c }); framed = ''; up = null; busy = false; $('#game').hidden = false; D.go(); }
function resume(sv) { D = new Local(sv.cfg, sv); framed = ''; $('#game').hidden = false; D.go(); }
function enter(id) { if (!NET.ok && !NET.has) return APP.toast(t('noServer')); if (D) D.stop(); APP.dlg(); D = new Online(id); V = null; framed = ''; up = null; busy = false; $('#game').hidden = false; $('#game').innerHTML = '<div class="spin"></div>'; D.go(); }
function hide() { clearTimeout(endT); const d = D; D = null; d?.stop(); V = null; framed = ''; $('#game').hidden = true; $('#game').innerHTML = ''; APP.dlg(); APP.home(); }
const saved = () => { const s = S.game.load(); return s && s.seats ? s : null; };
function show(n) {
  const first = !V || V.st !== n.st || V.id !== n.id; V = n; V.at = Date.now(); if (n.v && n.v.turn !== n.me && $('#dlg .su4')) { busy = false; APP.dlg(); } if (!open()) return; if (n.st === 'lobby') return lobby(); if (!n.v) return;
  const key = n.st === 'lobby' ? 'l' : 'g' + n.seats.length + n.me; if (framed !== key) { frame(); framed = key; } if (first && $('#dlg .lob')) APP.dlg();
  if (n.v.phase === 'play' && $('#dlg .rs')) APP.dlg(); events(); draw(); clearTimeout(endT); if (n.v.phase !== 'play') endT = setTimeout(result, first ? 60 : 900);
}
const bar = x => `<div class="gt"><button class="bk" id="gx" aria-label="${t('leave')}">‹</button><span id="gr">${x}</span><span class="sp"></span><span id="gi"></span></div>`;
function top() { const e = $('#gi'); if (!e) return; const on = D.on, r = rtc?.tr || {}; e.innerHTML = `${on ? `<button class="ib ${r.audio ? 'ac' : ''}" data-t="mic" aria-label="${t('mic')}">${C.ln('mic')}</button><button class="ib ${r.video ? 'ac' : ''}" data-t="cam" aria-label="${t('cam')}">${C.ln('cam')}</button><button class="ib" data-t="chat" aria-label="${t('chat')}">${C.ln('chat')}<i id="un" class="un"></i></button>` : ''}<button class="ib ${MUSIC.on ? 'ac' : ''}" data-t="mus" aria-label="${t('music')}">${C.ln('note')}</button>`; e.onclick = z => { const k = z.target.closest('[data-t]')?.dataset.t; if (k === 'mic') media('audio'); if (k === 'cam') media('video'); if (k === 'chat') chat(); if (k === 'mus') MUSIC.open(); }; badge(); }
const badge = () => { const e = $('#un'); if (e) { e.textContent = unread || ''; e.style.display = unread ? '' : 'none'; } };
function frame() {
  const n = V.seats.length, many = n > 9, tm = V.v.o.teams, ord = [...Array(n - 1).keys()].map(k => (me() + 1 + k) % n), mm = V.seats[me()];
  $('#game').innerHTML = bar('') + `<div class="op ${many ? 'many' : ''}" id="ops">${ord.map(i => { const x = seat(i); return `<button class="pl ${tm ? 't' + V.v.p[i].u : ''}" id="p${i}" data-p="${i}">${C.avatar(x.av, '', x.frame)}<span class="ct"></span><span class="nm">${C.name({ ...x, vip: 0 }, { sm: 1, not: 1 })}</span>${C.title(x.av)}<small></small></button>`; }).join('')}</div>
  <div class="mt"><div class="ctr"><button class="dk" id="dk" aria-label="${t('take')}"><span id="dn"></span><div class="card bck"></div></button><div class="pi" id="pi"></div></div><svg class="dir" id="dir" viewBox="0 0 48 48" aria-hidden="true"><path d="M8 24a16 16 0 0 1 29-9M40 24a16 16 0 0 1-29 9" fill="none" stroke="currentColor" stroke-width="4"/><path d="m40 6-1 12-11-4ZM8 42l1-12 11 4Z" fill="currentColor"/></svg></div>
  <div class="ms" id="ms" aria-live="polite"></div><div class="ab"><button class="btn" id="ac">${t('take')}</button><button class="btn one" id="o1">${t('say1')}</button><button class="btn" id="ps">${t('pass')}</button></div>
  <div class="hd" id="hd"></div><div class="own ${tm ? 't' + V.v.p[me()].u : ''}" id="p${me()}">${C.avatar(mm.uid === 'me' ? S.me.av : mm.av, '', mm.frame)}<div><b>${C.name({ ...mm, nick: name(me()), vip: 0 })} <span class="pc">${wp(me())}%</span></b><small id="os"></small></div><div class="r"><b id="oh"></b><small id="oc"></small></div></div>`;
  $('#gx').onclick = back; $('#ps').onclick = () => mine() && act('pass'); $('#ac').onclick = $('#dk').onclick = () => { if (mine()) act('draw'); }; $('#o1').onclick = () => { S.buzz(25); act('say'); };
  $('#hd').onclick = e => { const el = e.target.closest('[data-c]'); if (el) tap(+el.dataset.c); }; $('#ops').onclick = e => { const b = e.target.closest('[data-p]'), x = b && seat(+b.dataset.p); if (x?.uid && NET.ok) APP.prof(x.uid); }; top();
}
function draw() {
  const g = v(), my = mine(), i0 = me(), c108 = g.o.mode === '108';
  $('#gr').innerHTML = `<b>${c108 ? `${t('round')} ${g.round} · 108` : t('one')}</b>${V.cfg.stake ? `<br>${t('bank')} ${money(V.cfg.stake * V.seats.length, V.cfg.cur)}` : ''}`;
  V.seats.forEach((x, i) => { if (i === i0) return; const e = $('#p' + i), q = g.p[i], c = e.querySelector('.ct'); e.classList.toggle('on', g.turn === i && g.phase === 'play'); e.classList.toggle('gone', !!(q.out || x.quit)); c.textContent = q.out ? '–' : q.n;
    e.querySelector('small').innerHTML = `${c108 ? `<b>${g.score[q.u]}</b> · ` : ''}${x.on === false && !x.bot ? t('away') : (x.bot ? x.pct : x.wp) + '%'}<br>${short(x.rich || 0)}`; });
  if (V.seats.length > 9 && g.turn !== i0 && g.phase === 'play') { const o = $('#ops'), e = $('#p' + g.turn); o.scrollTo({ left: e.offsetLeft - o.clientWidth / 2 + 38 }); }
  $('#dn').textContent = g.deck; $('#pi').innerHTML = g.pile.map((c, k, a) => `<div class="pp" style="transform:rotate(${k === a.length - 1 ? 0 : ((c * 47) % 25) - 12}deg)">${C.card(c)}</div>`).join('') + (g.wild !== null ? `<span class="wild">${C.suit(g.wild)}</span>` : '') + (g.pend ? `<span class="pen">+${g.pend.n}</span>` : '');
  const d = $('#dir'); d.classList.toggle('rv', g.dir < 0); d.style.display = g.act > 2 ? '' : 'none';
  $('#ms').innerHTML = g.phase !== 'play' ? '' : `<span>${g.turn === i0 ? t('yourTurn') : t('turnOf', { n: esc(name(g.turn)) })}</span>${V.left && !seat(g.turn).bot && !seat(g.turn).quit ? `<b class="sec" id="sec">${secs()}</b><i class="tb" style="animation-duration:${TURN}ms;animation-delay:-${Math.max(0, TURN - V.left)}ms"></i>` : ''}`; warn();
  $('#ac').disabled = !my || !(g.pend || (g.cover ? true : !g.drew)); $('#ac').textContent = my && g.pend ? t('takeN', { n: g.pend.n }) : t('take'); $('#ps').disabled = !(my && g.drew && !g.cover && !g.pend); $('#o1').disabled = g.phase !== 'play' || g.p[i0].out;
  hand(); $('#p' + i0).classList.toggle('on', g.turn === i0 && g.phase === 'play'); $('#os').textContent = c108 ? `${t('sBall')}: ${g.score[g.p[i0].u]}` : ''; $('#oh').textContent = `${g.hand.length} ${t('cards')}`; $('#oc').textContent = S.set.count ? `${sum(g.hand)} ${t('sBall').toLowerCase()}` : ''; faces();
}
const secs = () => Math.max(0, Math.ceil((V.left - (Date.now() - V.at)) / 1000)), warn = () => { const e = $('#sec'); if (!e || !V) return; const n = secs(); e.textContent = n; $('#ms').classList.toggle('hot', n <= 5); };
setInterval(() => open() && !document.hidden && warn(), 250);
const css = getComputedStyle(document.documentElement);
function hand() {
  const h = v().hand.slice().sort(S.set.sortV ? (a, b) => rankOf(a) - rankOf(b) || suitOf(a) - suitOf(b) : (a, b) => suitOf(a) - suitOf(b) || rankOf(a) - rankOf(b)), el = $('#hd'), w = parseFloat(css.getPropertyValue('--w')), W = el.clientWidth - 18; if (up !== null && !h.includes(up)) up = null;
  const per = Math.max(1, Math.floor((W - w) / 27) + 1), rows = Math.ceil(h.length / per) || 1, size = Math.ceil(h.length / rows); let o = '';
  for (let r = 0; r < rows; r++) { const a = h.slice(r * size, (r + 1) * size), st = a.length > 1 ? Math.min(w + 5, (W - w) / (a.length - 1)) : w; o += `<div class="hr">${a.map((c, k) => C.card(c, c === up ? 'up' : '', `data-c="${c}" role="button" aria-label="${C.NAME(c)}" style="margin-left:${k ? (st - w).toFixed(1) : 0}px"`)).join('')}</div>`; } el.innerHTML = o;
}
/* Uchadigan kartalar */
const calm = matchMedia('(prefers-reduced-motion:reduce)'); let from = null;
function fly(html, a, b, d = 260, wait = 0) {
  if (!a || !b || calm.matches || !a.width || !b.width) return; const x = document.createElement('div'); x.className = 'fly'; x.innerHTML = html; const w = 76; x.style.cssText = `left:${b.left + b.width / 2 - w / 2}px;top:${b.top + b.height / 2 - w * .735}px`; $('#game').append(x); const dx = a.left + a.width / 2 - b.left - b.width / 2, dy = a.top + a.height / 2 - b.top - b.height / 2;
  x.animate([{ transform: `translate3d(${dx}px,${dy}px,0) rotate(-14deg) scale(.8)` }, { transform: `translate3d(${dx * .4}px,${dy * .4 - 18}px,0) rotate(5deg) scale(1.08)`, offset: .6 }, { transform: 'none' }], { duration: d, delay: wait, easing: 'cubic-bezier(.3,.6,.3,1)', fill: 'backwards' }).onfinish = () => x.remove(); setTimeout(() => x.remove(), d + wait + 400);
}
const rect = s => { const e = $(s); return e && e.getBoundingClientRect(); };
function events() {
  const i0 = me(); for (const e of V.ev || []) {
    if (e.t === 'play') { S.sfx('play'); if (!V.watch) fly(C.card(e.c), e.i === i0 ? from : rect('#p' + e.i + ' .av'), rect('#pi')); from = null; }
    else if (e.t === 'take') { const n = e.cards ? e.cards.length : e.n; S.sfx('take'); if (e.i === i0) S.buzz(30); if (!V.watch) for (let k = 0; k < Math.min(4, n); k++) fly('<div class="card bck"></div>', rect('#dk'), rect(e.i === i0 ? '#hd' : '#p' + e.i + ' .av'), 280, k * 80); if (['unsaid', 'false', 'wrong'].includes(e.why)) { if (e.i === i0) { S.sfx('bad'); S.buzz([40, 40, 40]); } APP.toast(`${name(e.i)}: +${n}`); } }
    else if (e.t === 'time') { if (e.i === i0) { S.sfx('bad'); S.buzz(60); APP.toast(t('timeUp')); } else APP.toast(`${name(e.i)}: ${t('timeUp').split(',')[0]}`); }
    else if (e.t === 'say') { S.sfx('say'); bubble({ i: e.i, x: t('say1') }); }
  } V.ev = []; if (v().turn === i0 && v().phase === 'play' && V.last !== i0 && V.seats.length > 2) S.sfx('turn'); V.last = v().turn;
}
function bubble(o) { const e = $('#p' + o.i); if (!e) return; const r = e.getBoundingClientRect(), g = $('#game').getBoundingClientRect(), b = document.createElement('div'); b.className = 'bub'; if (o.k === 's') b.innerHTML = C.sticker(o.x); else b.textContent = o.x; $('#game').append(b); const low = r.top > g.height * .6; b.style.left = Math.max(6, Math.min(g.width - b.offsetWidth - 6, r.left - g.left + 20)) + 'px'; b.style.top = (low ? r.top - g.top - b.offsetHeight - 6 : r.bottom - g.top + 2) + 'px'; setTimeout(() => b.remove(), 3200); }
const act = (a, x) => { up = null; D.act(a, x); };
function tap(c) {
  if (!mine() || (!S.set.oneTap && up !== c)) { up = up === c ? null : c; hand(); return; }
  from = $(`[data-c="${c}"]`)?.getBoundingClientRect(); const g = v();
  if (rankOf(c) === 6 && !g.pend && g.hand.length > 1) { busy = true; APP.dlg(`<h2>${t('pick')}</h2><div class="su4 ${S.set.four ? 'four' : ''}">${[0, 1, 2, 3].map(s => `<button data-s="${s}" aria-label="${'♠♥♣♦'[s]}">${C.suit(s)}</button>`).join('')}</div><button class="btn gh" data-x>${t('cancel')}</button>`, e => { const b = e.target.closest('button'); if (!b) return; busy = false; APP.dlg(); if (b.dataset.s) act('play', { c, s: +b.dataset.s }); else draw(); }); return; }
  act('play', { c });
}
/* Lobbi */
function lobby() {
  const c = V.cfg, host = V.host === NET.me?.id, max = c.team ? c.ts * 2 : c.n, st1 = c.cur === 's'; framed = 'l'; if (c.quick) { $('#game').innerHTML = bar(`<b>${t('quick')}</b>`) + `<div class="lb0"><div class="spin"></div><p>${t('lobby')}</p></div>`; $('#gx').onclick = back; top(); return; }
  const seats = [...Array(Math.min(max, V.seats.length + 1))].map((_, i) => { const x = V.seats[i]; return x ? `<div class="ls ${c.team ? 't' + i % 2 : ''}">${C.avatar(x.av, '', x.frame)}<b>${C.name(x, { sm: 1, not: 1 })}</b>${C.title(x.av)}<small>${x.bot ? x.pct + '% · ' + short(x.rich) : (x.wp ?? 0) + '%'}</small>${host && i !== me() ? `<button data-k="${i}" aria-label="${t('delG')}">${C.ln('x')}</button>` : ''}</div>` : `<div class="ls em">${C.ln('plus')}</div>`; }).join('');
  $('#game').innerHTML = bar(`<b>${esc(c.name)}</b><br>${V.seats.length}/${max}`) + `<div class="lb1"><div class="li"><span>${c.team ? `${c.ts}×${c.ts}` : t('solo')}</span><span>${c.deal} ${t('cards')}</span><span>${c.mode === '108' ? t('to108') : t('one')}</span><span>${c.stake ? money(c.stake, c.cur) : t('free')}</span></div><div class="lg">${seats}</div></div>
  <div class="lf"><div class="rw"><button class="btn gh" data-l="inv">${t('invite')}</button><button class="btn gh" data-l="link">${t('code')}: ${V.id}</button></div>${host ? (st1 ? `<p class="nt2">${t('noBotS')}</p>` : `<label class="lb" for="bp">${t('botPct')}<output id="bpo">${S.last.pct}%</output></label><input type="range" id="bp" min="10" max="100" step="5" value="${S.last.pct}"><div class="rw"><button class="btn gh" data-l="bot">${t('addBot')}</button><button class="btn gh" data-l="fill">${t('fillBot')}</button></div>`) + `<button class="btn go" data-l="go">${t('start')}</button>` : `<p class="nt2">${t('waitHost')}</p>`}</div>`;
  $('#gx').onclick = back; top(); const bp = $('#bp'); if (bp) bp.oninput = () => { S.last.pct = +bp.value; $('#bpo').textContent = bp.value + '%'; S.save(); };
  $('.lb1').onclick = e => { const k = e.target.closest('[data-k]'); if (k) D.send({ a: 'kick', i: +k.dataset.k }); }; $('.lf').onclick = e => { const l = e.target.closest('[data-l]')?.dataset.l; if (l === 'bot' || l === 'fill') D.send({ a: l, pct: S.last.pct }); if (l === 'go') D.send({ a: 'start' }); if (l === 'link') APP.share(NET.link(V.id), t('shareT')); if (l === 'inv') invite(); };
}
async function invite() { const id = V.id, [r, c] = await Promise.all([NET.run('friends'), NET.do('chats')]); if (!r || !V) return; const gr = (c.list || []).filter(x => x.k !== 'dm' && (x.k === 'group' || x.role > 0)); if (!r.list.length && !gr.length) { APP.toast(t('noFr')); return APP.share(NET.link(id), t('shareT')); }
  APP.dlg(`<h2 class="lob">${t('invite')}</h2><div class="rs">${r.list.map(x => `<div style="grid-template-columns:40px 1fr auto">${C.avatar(x.av)}<span>${C.name(x, { sm: 1 })}<br><small>${x.on ? t('online') : t('away')}</small></span><button class="btn sm" data-i="${x.id}">${t('send')}</button></div>`).join('')}${gr.map(x => `<div style="grid-template-columns:40px 1fr auto"><span class="ph gc">${esc(x.name[0])}</span><span>${esc(x.name)}<br><small>${t(x.k)}</small></span><button class="btn sm" data-gr="${x.id}">${t('send')}</button></div>`).join('')}</div><button class="btn" data-sh>${t('invL')}</button><button class="btn gh" data-x>${t('close')}</button>`, async e => { if (e.target.closest('[data-x]')) return APP.dlg(); if (e.target.closest('[data-sh]')) return APP.share(NET.link(id), t('shareT')); const b = e.target.closest('[data-i],[data-gr]'); if (b) { b.disabled = true; if (b.dataset.i ? await NET.run('invite', { id, ids: [b.dataset.i] }) : await NET.run('say', { id: b.dataset.gr, inv: { r: id } })) b.textContent = '✓'; else b.disabled = false; } }); }
/* Stol suhbati */
function chat() { unread = 0; badge(); const inv = NET.me?.inv || [], pk = ['s1', ...['s2', 's3', 's4'].filter(x => inv.includes(x))]; APP.dlg(`<h2>${t('chat')}</h2><div class="tc" id="tc"></div><div class="sts">${pk.flatMap(p => [...Array(6)].map((_, i) => `<button data-st="${p}-${i}">${C.sticker(p + '-' + i)}</button>`)).join('')}</div><div class="rw"><input class="in dk0" id="ti" maxlength="200" placeholder="${t('write')}" autocomplete="off"><button class="btn sm go" data-go2 aria-label="${t('send')}">${C.ln('send')}</button></div><button class="btn gh" data-x>${t('close')}</button>`, e => { if (e.target.closest('[data-x]')) return APP.dlg(); const s = e.target.closest('[data-st]'); if (s) { D.send({ a: 'chat', k: 's', x: s.dataset.st }); return APP.dlg(); } if (e.target.closest('[data-go2]')) go(); }); const go = () => { const x = $('#ti').value.trim(); if (x) D.send({ a: 'chat', x }); $('#ti').value = ''; }; $('#ti').onkeydown = e => { if (e.key === 'Enter') go(); }; chatDraw(); }
function chatDraw() { const e = $('#tc'); if (e) { e.innerHTML = say.map(o => `<p><b>${V?.seats[o.i] ? C.name(V.seats[o.i], { sm: 1, not: 1 }) : esc(o.n)}</b> ${o.k === 's' ? C.sticker(o.x) : esc(o.x)}</p>`).join('') || `<p class="nt">${t('noMsgs')}</p>`; e.scrollTop = 1e6; } }
/* Yakun */
function result() {
  if (!open() || !V?.v || V.v.phase === 'play') return; const g = v(), r = g.result, u = g.p[me()].u, over = g.phase === 'over', win = over && r.champion === u, meOut = g.p[me()].out && !over, pay = D.on ? V.pay : V.pay, key = g.round + g.phase; if (over && V.snd !== key) { V.snd = key; S.sfx(win ? 'win' : 'lose'); S.buzz(win ? [60, 50, 60, 50, 120] : 80); }
  const rows = g.score.map((s, k) => ({ k, s, i: g.p.findIndex(q => q.u === k) })).filter(x => !r.wasOut[x.k]).sort((a, b) => g.o.mode === 'single' ? (b.k === r.unit) - (a.k === r.unit) || a.s - b.s : a.s - b.s), nm = x => g.o.teams ? `${t('team')} ${x.k + 1}${x.k === u ? ' · ' + t('you') : ''}` : esc(name(x.i)), wn = g.o.teams ? t('team') + ' ' + (r.unit + 1) : esc(name(r.winner));
  APP.dlg(`<h2>${over ? t(win ? 'win' : 'lose') : meOut ? t('outYou') : t('roundWin', { n: wn })}</h2>${pay && win ? `<p class="pay">+${V.cfg.cur === 's' && V.cfg.stake ? fmt(pay) + ' ⭐' : fmt(pay) + ' ' + t('bit')}</p>` : ''}<div class="rs">${rows.map(x => `<div class="${x.k === r.unit ? 'w' : ''}">${C.avatar(x.i === me() && !D.on ? S.me.av : seat(x.i).av)}<span>${nm(x)}</span><span class="n">${r.add[x.k] > 0 ? '+' : ''}${r.add[x.k] || (x.k === r.unit ? '✓' : 0)}${r.note[x.k] !== null ? ` (${r.note[x.k]}→${x.s})` : ''}</span><b class="${x.s > 108 ? 'x' : ''}">${x.s}</b></div>`).join('')}</div>
  ${over ? (V.watch || V.cfg.tour ? '' : `<button class="btn go" data-a="again">${t('again')}</button>`) : D.on ? `<i class="tb dk" style="animation-duration:${V.left}ms"></i>` : meOut || V.watch ? `<button class="btn go" data-a="watch">${t('watch')}</button>` : `<button class="btn go" data-a="next">${t('nextR')}</button>`}${!D.on || over ? `<button class="btn gh" data-a="home">${over || meOut || V.watch ? t('home') : t('saveExit')}</button>` : ''}`, e => { const a = e.target.closest('[data-a]')?.dataset.a; if (!a) return; const tr = V.cfg.tour; APP.dlg(); if (a === 'home') { hide(); if (tr) APP.go('tour-' + tr.id); } else if (a === 'again') D.again(); else D.act(a); });
  if (V.watch && !over) endT = setTimeout(() => { if (D && !D.on && V.v.phase === 'roundEnd') { APP.dlg(); D.act('next'); } }, 900);
}
function back() {
  if (!V || V.st === 'done') return hide(); if (V.st === 'lobby') { D.quit(); return hide(); } if (V.watch) return hide(); if (v().phase !== 'play' && !D.on) return; const on = D.on;
  APP.dlg(`<h2>${t('leave')}</h2><p>${on ? t('leftT') : t('leaveT')}</p>${on ? '' : `<button class="btn go" data-a="s">${t('saveExit')}</button>`}<button class="btn" data-a="g">${on ? t('leave') : t('giveUp')}</button><button class="btn gh" data-a="c">${t('cancel')}</button>`, e => { const a = e.target.closest('[data-a]')?.dataset.a; if (!a) return; APP.dlg(); if (a === 's') hide(); else if (a === 'g') { D.quit(); D = null; hide(); } });
}
function forfeit() { const s = saved(); if (s) new Local(s.cfg, s).quit(); else S.game.save(null); }
addEventListener('resize', () => { if (open() && V?.v && $('#hd')) hand(); }); document.addEventListener('visibilitychange', () => { if (D && !D.on && V && V.st === 'play') { D.hide(document.hidden); if (!document.hidden) D.act('_'); } });
self.TABLE = { money, start, resume, saved, forfeit, back, enter, fmt, short, esc, get open() { return open(); }, get V() { return V; }, get D() { return D; } };
})();
