/* Ovoz bilan boshqarish. Tinglash, tushunish va egasini tanish faqat telefonning oʻzida bajariladi, tashqariga hech narsa ketmaydi. */
(function () {
'use strict';
const S = STORE, W = VWORDS, C = CARDS, { rankOf, suitOf } = E108, $ = s => document.querySelector(s), RATE = 16000, FR = 512;
const LN = [['uz', 'Oʻzbekcha', 51], ['ru', 'Русский', 46], ['en', 'English', 41]];
const cfg = Object.assign({ l: 'uz', on: 0, own: 1, talk: 1 }, S.get('voice', {})), keep = () => S.put('voice', cfg), auto = () => { if (!cfg.sel) cfg.l = ['uz', 'ru'].includes(S.set.lang) ? S.set.lang : 'en'; };   /* tanlanmagan boʻlsa ilova tilida */
/* 2.1: hamma narsa ovoz bilan */
for (const [l, o] of Object.entries({"uz": {"nums": "raqamlar|raqamlarni ko'rsat|raqam ko'rsat|nomerlar", "dict": "yozib ol|aytib yozaman|yozaman|matn yoz", "dicx": "tamom|tugadi|bo'ldi", "dicd": "o'chir|oxirgisini o'chir", "flow": "sekin pastga|o'zi pastga", "flowu": "sekin yuqoriga|o'zi yuqoriga", "hold": "to'xta|to'xtat"}, "ru": {"nums": "номера|покажи номера|цифры", "dict": "диктовка|записывай|пиши текст", "dicx": "готово|конец|всё", "dicd": "удали слово|сотри", "flow": "медленно вниз|листай вниз", "flowu": "медленно вверх|листай вверх", "hold": "стоп|остановись"}, "en": {"nums": "numbers|show numbers", "dict": "dictate|write text|start typing", "dicx": "done|finish|that is all", "dicd": "delete word|erase", "flow": "slowly down|keep scrolling", "flowu": "slowly up", "hold": "stop|wait"}})) for (const [k, v] of Object.entries(o)) W[l].c[k] = [...new Set([...(W[l].c[k] || []), ...v.split('|')])];
/* 2.1 dan til fayli toʻliq: faqat buyruq emas, erkin gapni ham tushunadi. Eski (kichik) fayl buyruqlar uchun ishlayveradi */
const FULL = {"uz": 50945472, "ru": 46234715, "en": 41251657}, full = {}, chkFull = async l => { const b = await get('m:' + l).catch(() => null); return full[l] = !!b && b.size >= FULL[l] * .97; };
let upA = 0; const upg = l => { if (upA) return; upA = 1; APP.note('🎙 ' + t('vcUp', { n: LN.find(x => x[0] === l)[2] }), async () => { if (!await fetchLang(l)) return; const on = st === 'on'; if (eng?.l === l) { if (on) stop(false); eng?.kill(); eng = null; gkey = ''; } if (on) start(); APP.toast('✓'); }); };
let have = {}, me = null, st = 'off', dl = null, eng = null, spk = null, mic = null, rid = 0, gkey = '', wantG = 0, busyG = false, q = new Map(), qi = 0, enr = null;

/* ---------- 1. Ombor va yuklab olish ---------- */
let dbp; const db = () => dbp ||= new Promise((r, j) => { const o = indexedDB.open('go108-ovoz', 1); o.onupgradeneeded = () => o.result.createObjectStore('f'); o.onsuccess = () => r(o.result); o.onerror = () => { dbp = null; j(o.error); }; });
const tx = async (m, f) => { const d = await db(); return new Promise((r, j) => { const x = d.transaction('f', m), y = f(x.objectStore('f')); x.oncomplete = () => r(y?.result); x.onerror = x.onabort = () => j(x.error); }); };
const get = k => tx('readonly', s => s.get(k)), set = (k, v) => tx('readwrite', s => s.put(v, k)), del = k => tx('readwrite', s => s.delete(k));
const hex = b => [...new Uint8Array(b)].map(x => x.toString(16).padStart(2, 0)).join('');
async function fetchLang(l) {
  if (dl) return false; dl = { l, p: 0 }; paint(); try {
    navigator.storage?.persist?.().catch(() => { }); const base = NET.base + '/ovoz/', L = (await (await fetch(base + 'list.json', { cache: 'no-cache' })).json())[l], all = L.reduce((a, x) => a + x.b, 0), parts = []; let got = 0;
    for (const f of L) {
      const key = 'p:' + f.h; let b = await get(key).catch(() => null); if (b && b.size !== f.b) b = null;
      for (let k = 0; !b && k < 4; k++) try { const r = await fetch(base + f.n + '?' + f.h.slice(0, 8)), rd = r.body.getReader(), a = []; if (!r.ok) throw Error(r.status); let n = 0; for (;;) { const { done, value } = await rd.read(); if (done) break; a.push(value); n += value.length; dl.p = Math.floor((got + n) / all * 100); paint(); } const x = new Blob(a); if (hex(await crypto.subtle.digest('SHA-256', await x.arrayBuffer())) !== f.h) throw Error('hash'); b = x; await set(key, b); } catch (e) { if (k === 3) throw e; await new Promise(r => setTimeout(r, 1500 * (k + 1))); }
      got += f.b; dl.p = Math.floor(got / all * 100); paint(); parts.push(b);
    }
    await set('m:' + l, new Blob(parts, { type: 'application/gzip' })); for (const f of L) await del('p:' + f.h); have[l] = 1; await chkFull(l); return true;
  } catch (e) { console.warn('ovoz', e); APP.toast(t(navigator.onLine === false ? 'offl' : /quota/i.test(e?.name || '') ? 'vcFull' : 'vcErr')); return false; } finally { dl = null; paint(); }
}

/* ---------- 2. Tushunish (Vosk) va egasini tanish ---------- */
function vosk(l) {
  return new Promise(async (ok, no) => {
    const b = await get('m:' + l); if (!b) return no(Error('model')); const w = new Worker('voice/vosk.js'), u = URL.createObjectURL(b); let up = false; w.onerror = e => { if (!up) no(e); };
    let sent = 0, came = 0, acc = [], wait = null; /* tot – shu tanuvchiga berilgan jami namuna: soʻz vaqti shundan sanaladi */ const id = () => 'r' + rid;
    w.onmessage = ({ data: d }) => { if (!d) return; if (d.event === 'load') { URL.revokeObjectURL(u); up = true; ok(E); } else if (d.event === 'error' && !up) no(Error(d.error)); else if (d.recognizerId && d.recognizerId === id() && /result|error/.test(d.event)) { came++; if (d.result?.result) acc.push(...d.result.result); if (wait && came >= wait.n) wait.f(); } };
    const E = { l, tot: 0, t0: 0, grammar(g) { const n = ++rid; E.tot = E.t0 = 0; sent = came = 0; acc = []; w.postMessage({ action: 'create', recognizerId: 'r' + n, sampleRate: RATE, grammar: g }); w.postMessage({ action: 'set', key: 'words', recognizerId: 'r' + n, value: true }); if (n > 1) w.postMessage({ action: 'remove', recognizerId: 'r' + (n - 1) }); },
      feed(x) { E.tot += x.length; const d = x.map(v => v * 32768); sent++; w.postMessage({ action: 'audioChunk', recognizerId: id(), data: d, sampleRate: RATE }, [d.buffer]); },
      end() { return new Promise(r => { const z = setTimeout(() => fin(1), 7000), fin = bad => { clearTimeout(z); wait = null; const a = acc; acc = []; r(bad ? null : { text: a.map(o => o.word).join(' '), result: a }); }; wait = { n: ++sent, f: fin }; w.postMessage({ action: 'retrieveFinalResult', recognizerId: id() }); }); }, kill() { w.terminate(); } };
    w.postMessage({ action: 'set', key: 'logLevel', value: -2 }); w.postMessage({ action: 'load', modelUrl: u });
  });
}
function spkGo() { if (spk) return spk; try { spk = new Worker('voice/spk.js'); spk.onmessage = e => { const d = e.data; if (d.err) console.warn('spk', d.err); q.get(d.id)?.(d.v || null); q.delete(d.id); }; spk.onerror = () => { for (const f of q.values()) f(null); q.clear(); spk = null; }; spk.postMessage({ id: 0 }); } catch { spk = null; } return spk; }
/* bir gapni cheklovsiz lugʻat bilan qayta oʻqish */
const free = async (pcm, E = eng) => { if (self.UZAI?.bor(E?.l || cfg.l)) try { const x = await UZAI.eshit(pcm, E?.l || cfg.l); if (x) return x; } catch { } if (!E) return null; if (!full[E.l]) { if (await chkFull(E.l) === false) { upg(E.l); return ''; } } gkey = ''; E.grammar(''); for (let i = 0; i < pcm.length; i += 4000) E.feed(pcm.slice(i, i + 4000)); const r = await E.end(); return r?.text || ''; };
const print = x => new Promise(r => { const w = spkGo(); if (!w) return r(null); const id = ++qi; q.set(id, r); setTimeout(() => { if (q.delete(id)) r(null); }, 5000); w.postMessage({ id, x }); });
const dot = (a, b) => { let s = 0; for (let i = 0; i < a.length; i++) s += a[i] * b[i]; return s; }, mean = A => { const o = new Float32Array(A[0].length); for (const a of A) for (let i = 0; i < o.length; i++) o[i] += a[i]; const n = Math.sqrt(dot(o, o)) || 1; return o.map(x => x / n); };

/* ---------- 3. Mikrofon va gap chegarasini topish ---------- */
const WK = `registerProcessor('ovz',class extends AudioWorkletProcessor{constructor(){super();this.b=new Float32Array(${FR});this.n=0;this.k=0;this.p=0;this.r=sampleRate/${RATE}}process(i){const x=i[0][0];if(x)for(let j=0;j<x.length;j++){this.p+=x[j];this.k++;if(this.k>=this.r){this.b[this.n++]=this.p/this.k;this.k-=this.r;if(this.k<0)this.k=0;this.p=0;if(this.n===${FR}){this.port.postMessage(this.b);this.b=new Float32Array(${FR});this.n=0}}}return true}})`;
let ac, floor = .004; const seg = { on: false, up: 0, dn: 0, pre: [], a: [], n: 0, skip: false };
/* Qoʻngʻiroq ketayotgan boʻlsa, oʻsha mikrofonning nusxasi olinadi: ikkinchi marta ochilsa telefon birini oʻchirib qoʻyadi */
const callTr = () => [TABLE.rtc, SOC.call?.rtc].map(x => x?.tr?.audio).find(x => x?.readyState === 'live');
async function micGo() {
  if (mic) return; const ct = !VOICE.fake && callTr(), s = VOICE.fake || ct && new MediaStream([Object.assign(ct.clone(), { enabled: true })]) || await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: true, autoGainControl: true, channelCount: 1 } }); if (mic) return s.getTracks().forEach(x => x.stop());
  try { ac ||= new AudioContext({ sampleRate: RATE }); if (ac.state !== 'running') ac.resume().catch(() => { }); ac.wk ||= ac.audioWorklet.addModule(URL.createObjectURL(new Blob([WK], { type: 'text/javascript' }))); await ac.wk; const src = ac.createMediaStreamSource(s), n = new AudioWorkletNode(ac, 'ovz', { numberOfOutputs: 1 }), g = ac.createGain(); g.gain.value = 0; src.connect(n).connect(g).connect(ac.destination); n.port.onmessage = e => frame(e.data); mic = { s, stop() { src.disconnect(); n.disconnect(); g.disconnect(); if (!VOICE.fake) s.getTracks().forEach(x => x.stop()); } }; s.getTracks()[0].onended = () => { if (mic?.s === s) { micOff(); if (st === 'on' && !document.hidden) setTimeout(() => micGo().catch(() => { }), 1200); } }; }
  catch (e) { s.getTracks().forEach(x => x.stop()); throw e; }
}
/* suhbat mikrofoni kerak boʻlsa: ovozli boshqaruv tinglayotgan mikrofondan nusxa beriladi */
const share = () => { const x = mic && !VOICE.fake && mic.s.getAudioTracks().find(x => x.readyState === 'live'); return x ? Object.assign(x.clone(), { enabled: true }) : null; };
function micOff() { mic?.stop(); mic = null; seg.on = false; seg.a = []; seg.pre = []; }
/* Jim turganda hech narsa hisoblanmaydi: batareya tejaladi */
function frame(x) {
  if (st !== 'on' && !enr) return; let e = 0; for (const v of x) e += v * v; e = Math.sqrt(e / x.length); if (seg.mute > performance.now()) { if (seg.on) seg.skip = true; } seg.pk = Math.max(e, (seg.pk || 0) * (seg.on ? .995 : .9)); const loud = e > Math.max(.006, floor * 2.4, seg.on ? seg.pk * .13 : 0);
  if (!seg.on) { if (!loud) floor = floor * .97 + e * .03; seg.pre.push(x); if (seg.pre.length > 9) seg.pre.shift(); seg.up = loud ? seg.up + 1 : 0; if (seg.up < 3) return; seg.on = true; seg.skip = H14.held() || !!seg.lock; seg.dn = 0; seg.a = seg.pre.splice(0); seg.up = 0; if (!enr && !seg.skip) { regram(); if (eng) eng.t0 = eng.tot; for (const f of seg.a) eng?.feed(f); } return; }
  seg.a.push(x); if (!enr && !seg.skip) eng?.feed(x); seg.dn = loud ? 0 : seg.dn + 1; if (seg.a.length > 220) { floor = Math.min(.05, floor * 1.6 + .002); seg.skip = true; }   /* 7 soniyadan uzun gap buyruq emas */
  if (seg.dn < 11) return; const a = seg.a, sk = seg.skip || H14.held(); seg.on = false; seg.a = []; seg.pre = a.slice(-3); const n = a.length - 6; if (n < 8 && !enr) { eng?.end(); return; } const y = new Float32Array(n * FR); for (let i = 0; i < n; i++) y.set(a[i], i * FR); if (enr) return enr(y); if (sk) { eng?.end(); return; } heard(y);
}

/* ---------- 4. Hozir nimalarni aytish mumkin ---------- */
const NO = '[data-act="buy"],[data-act="iap"],[data-act="boost"],[data-act="rank"],[data-swap],#wip,#rst,[data-vc],[data-novoice]';   /* pul va oʻchirish faqat qoʻl bilan */
const plain = s => s.toLowerCase().replace(/[ʻʼ‘’'`´]/g, "'").replace(/ё/g, 'ё').replace(/[^\p{L}\p{N}' ]+/gu, ' ').replace(/\s+/g, ' ').trim(), box = () => $('#dlg').hidden ? TABLE.open ? $('#game') : $('#app') : $('#dlg');
const seen = e => { const r = e.getBoundingClientRect(); return r.width > 4 && r.height > 4 && !e.disabled; };
function labels() { const o = new Map(); for (const e of box().querySelectorAll('button,a.btn')) { if (e.matches(NO) || e.closest('#hd') || !seen(e) || $('#dlg').hidden && e.closest('#dlg')) continue; const w = e.querySelector('.rt b,.ds'), L = [e.getAttribute('aria-label'), w?.textContent, e.textContent]; for (const s of L) { const p = s && plain(s); if (!p || p.length > 34 || p.split(' ').length > 4 || /^\d+$/.test(p) || p.length < 3) continue; if (!o.has(p)) o.set(p, []); if (!o.get(p).includes(e)) o.get(p).push(e); } } return o; }
const mode = () => NM ? 'pick' : SOC.ringing ? 'ring' : !$('#dlg').hidden ? $('#dlg .su4') ? 'suit' : $('#dlg input') ? 'code' : 'dlg' : TABLE.open ? 'table' : /^(priv|tours)$/.test(APP.page) ? 'code' : 'menu';
const FILL = { uz: ['tashlayman', 'yuraman', "qo'yaman", 'yur', 'tashla'], ru: ['хожу', 'кладу', 'ставлю', 'моя'], en: ['of', 'i', 'play', 'the', 'put', 'my', 'card'] };
/* ketma-ket yurish: «8 qora, 8 chir, dama, qora boʻlsin». WILD – dama aytgan rangni bildiradigan soʻzlar */
const WILD = { uz: ["bo'lsin", "bo'ladi"], ru: ['будет', 'пусть', 'масть', 'заказываю'], en: ['suit', 'make', 'it', 'be', 'let'] }, SEP = { uz: ['keyin', 'va', 'yana', 'ustiga'], ru: ['потом', 'затем', 'и'], en: ['then', 'and'] };
const TBL = ['draw', 'pass', 'one', 'surrender', 'tip', 'dotip', 'who', 'howmany', 'top', 'myhand', 'score', 'hand', 'mic', 'cam', 'hang', 'chat', 'music', 'musnext', 'musprev', 'volup', 'voldn', 'stickers', 'invite', 'sort', 'again', 'next', 'ready', 'start', 'yes', 'no', 'off', 'back', 'help', 'nums', 'dict', 'up', 'down', 'hold'];
const DLG = ['yes', 'no', 'off', 'back', 'enter', 'clear', 'ready', 'start', 'home', 'mktour', 'up', 'down', 'pend', 'ptop', 'again', 'next', 'send', 'nums', 'dict', 'flow', 'flowu', 'hold'];
const minds = {}, mind = l => minds[l] ||= new VMIND.Mind(l, { c: W[l].c, stop: VX[l].stop }), oov = {}; const inV = l => oov[l] ||= new Set(VX[l].no);
let fr = []; const names = async () => { if (NET.ok && Date.now() - (names.t || 0) > 6e4) { names.t = Date.now(); const r = await NET.do('friends'); if (r.list) fr = r.list.map(u => ({ n: u.nick, id: u.id })); } };
function words() {
  const w = W[eng.l], m = mode(), o = [], nums = () => o.push(...Object.values(w.n).flat()), cm = L => L.forEach(k => o.push(...w.c[k].filter(p => !p.split(' ').some(x => inV(eng.l).has(x))))); if (DC && document.contains(DC)) cm(['dicx', 'send', 'clear', 'dicd']); else
  if (m === 'pick') { nums(); cm(['no', 'back', 'off', 'nums', 'up', 'down']); } else if (m === 'ring') o.push(...w.call.y, ...w.call.n); else {
    if (m === 'table' || m === 'suit') { for (const r of w.r) for (const a of r) { o.push(a); if (m === 'table') for (const s of w.s) for (const b of s.slice(0, 4)) o.push(a + ' ' + b); } for (const s of w.s) o.push(...s); o.push(...FILL[eng.l], ...WILD[eng.l], ...SEP[eng.l]); for (const s of w.s) for (const b of s.slice(0, 2)) o.push(eng.l === 'ru' ? 'пусть будет ' + b : eng.l === 'en' ? 'make it ' + b : b + " bo'lsin"); cm(TBL); }
    else if (m === 'menu') { cm(Object.keys(w.c)); nums(); o.push(...VX[eng.l].stop); names(); for (const f of fr) for (const x of plain(f.n).split(' ')) if (x.length > 2) o.push(x, ...(eng.l === 'uz' ? [x + 'ga', x + 'ni'] : [])); if (/^chat/.test(APP.page)) o.push(...QUICK[eng.l]); }
    else { cm(DLG); nums(); if (m === 'code') for (const x of Object.values(w.l)) o.push(...x); }
    if (m === 'table') o.push(...VX[eng.l].stop.filter(x => x.length > 3)); if (m !== 'table') o.push(...w.o); for (const k of labels().keys()) o.push(k);
  } return { key: m + '|' + eng.l, g: [...new Set(o)] };
}
function regram() { if (!eng) return; const x = words(), g = JSON.stringify([...x.g, '[unk]']); if (g === gkey) return; gkey = g; eng.grammar(g); }

/* ---------- 5. Gapni buyruqqa aylantirish ---------- */
const at = (T, i, L) => { let b = null; L.forEach((V, k) => { for (const v of V) { const p = v.split(' '); if (p.every((x, j) => T[i + j] === x) && (!b || p.length > b.n)) b = { k, n: p.length }; } }); return b; };
function card(T, w, f) {
  T = T.filter(x => !f.includes(x)); let r = null, s = [], i = 0; while (i < T.length) { const a = at(T, i, w.r), b = at(T, i, w.s); if (a && r === null && (!b || a.n >= b.n)) { r = a.k; i += a.n; } else if (b && s.length < 2) { s.push(b.k); i += b.n; } else return null; }
  return r === null && !s.length ? null : { r, s };
}
function cards(T, w, l) {
  const sk = [...FILL[l], ...SEP[l]], wl = WILD[l], out = []; T = T.filter(x => !sk.includes(x) || wl.includes(x)); let i = 0, mark = false;
  while (i < T.length) {
    if (wl.includes(T[i])) { const p = out.at(-1); if (p?.r === 6 && p.s.length === 1 && p.late) { p.w = p.s.pop(); } else mark = true; i++; continue; }
    let c = null; for (const k of ['one', 'draw', 'pass']) for (const v of w.c[k]) { const q = v.split(' '); if (q.every((x, j) => T[i + j] === x) && (!c || q.length > c.n)) c = { k, n: q.length }; } if (c) { out.push({ a: c.k }); i += c.n; mark = false; continue; }
    const a = at(T, i, w.r), b = at(T, i, w.s); if (a && (!b || a.n >= b.n)) { out.push({ r: a.k, s: [] }); i += a.n; mark = false; continue; }
    if (!b) return null; const p = out.at(-1); if (!p || p.a) return null; if (p.r === 6) { if (mark && p.w === undefined) p.w = b.k; else if (!p.s.length) { p.s.push(b.k); p.late = 1; } else if (p.w === undefined) p.w = b.k; else return null; } else if (p.s.length) return null; else p.s.push(b.k); mark = false; i += b.n;
  }
  return out.length > 1 || out[0]?.w !== undefined ? out : null;
}
function num(T, w) { let a = 0, c = 0, any = false; const M = new Map(Object.entries(w.n).flatMap(([k, v]) => v.map(x => [x, +k]))); for (const x of T) { const n = M.get(x); if (n === undefined) return null; any = true; if (n >= 1000) { a += (c || 1) * n; c = 0; } else if (n === 100) c = (c || 1) * 100; else c += n; } return any ? a + c : null; }
const QUICK = { uz: ['salom', 'qalaysan', 'qalaysiz', 'yaxshi', 'rahmat', "o'ynaymizmi", 'hozir kelaman', 'kutib tur', 'zo\'r', 'tabriklayman', 'xayr', 'ertaga', 'kechqurun'], ru: ['привет', 'как дела', 'хорошо', 'спасибо', 'сыграем', 'сейчас приду', 'подожди', 'отлично', 'поздравляю', 'пока', 'завтра', 'вечером'], en: ['hello', 'how are you', 'good', 'thank you', 'shall we play', 'i am coming', 'wait a minute', 'great', 'congratulations', 'bye', 'tomorrow', 'tonight'] };
const TO = { uz: { w: /^(yoz|xabar|yozaman)/, c: /^(qo'ng'iroq|telefon|chaqir)/, p: /^(o'yn|o'yin|chaqir|taklif)/, s: /^(profil|kim|ko'rsat)/ }, ru: { w: /^(напи|сообщ)/, c: /^(позвон|звон|набер)/, p: /^(игр|сыгр|позов|пригл)/, s: /^(профил|покаж)/ }, en: { w: /^(write|message|text)/, c: /^(call|phone)/, p: /^(play|invite)/, s: /^(profile|show)/ } };
/* Avval aniq mos kelishi, boʻlmasa maʼnosi boʻyicha eng yaqini. Shubhali boʻlsa «shuni aytdingizmi?» deb soʻraladi */
function understand(r, l, m) {
  const a = exact(r, l, m); if (a && a.a !== 'low' || m === 'pick') return a; const R = r.result || [], w = W[l], M = mind(l), txt = R.map(x => x.word).join(' '); if (!R.length || m === 'ring') return a; const sure = R.filter(x => x.word !== '[unk]'), cf = sure.length ? sure.reduce((s, x) => s + x.conf, 0) / sure.length : 0;
  if (m === 'table' || m === 'suit') { const V = [...w.r.flat(), ...w.s.flat(), ...FILL[l], ...WILD[l], ...SEP[l], ...['one', 'draw', 'pass'].flatMap(k => w.c[k].join(' ').split(' '))], K = sure.flatMap(x => { let b = '', s = .72; for (const v of V) { const z = VMIND.sim(x.word, v); if (z > s) { s = z; b = v; } } return b ? [b] : VX[l].stop.includes(x.word) ? [] : ['?']; }), c = K.length && !K.includes('?') ? card(K, w, FILL[l]) : null; if (c && (m === 'suit' ? c.r === null && c.s.length === 1 : c.r !== null && (c.s.length < 2 || c.r === 6)) && cf > .3) return { a: 'card', txt, soft: cf < .42, ...c }; const q = m === 'table' && K.length && !K.includes('?') ? cards(K, w, l) : null; if (q && cf > .3) return { a: 'seq', txt, q }; if (m === 'suit') return a; }
  /* doʻst nomi bilan: «Lolaga yoz», «Anvarni oʻyinga chaqir» */
  if (m === 'menu' && fr.length && sure.length > 1) { const T = M.toks(txt), n = M.name(T, fr, .78); if (n) for (const k of ['w', 'c', 'p', 's']) if (T.some(x => x !== n.t && TO[l][k].test(x))) return { a: 'to', k, id: n.o.id, txt: n.o.n }; }
  if (m === 'code') return a; const ex = [...labels()].map(([p, e], i) => ({ k: 'tap' + i, p, e: e[0] })), b = M.ask(txt, { only: m === 'table' ? new Set(TBL) : m === 'dlg' ? new Set(DLG) : null, extra: ex }); if (!b) return a;
  const c = b.e ? { a: 'tap', e: b.e, txt: b.p } : { a: b.k === 'one' && m !== 'table' ? 'one1' : b.k, txt: b.p }; VOICE.score = [b.k, b.s, b.gap, cf]; const s = b.s * (.8 + .2 * Math.min(1, cf / .6)); /* stolda oddiy suhbat buyruq boʻlib ketmasin: talab qattiqroq, shubhalisi soʻralmaydi */ if (m === 'table') return s >= (txt.includes('[unk]') ? .92 : .8) && b.gap > .04 ? c : a; if (s >= .75 && (b.gap > .04 || b.s > .9)) return c; if (s >= .63 && !txt.includes('[unk]') && R.length < 7) return { a: 'ask', c, txt: b.p }; return a;
}
function exact(r, l, m) {
  const w = W[l]; let T = []; for (const x of r.result || []) { if (x.word === '[unk]') { if (x.end - x.start > .32) return null; continue; } T.push(x); } if (!T.length) return null;
  const low = Math.min(...T.map(x => x.conf)), txt = T.map(x => x.word).join(' '), K = txt.split(' '); T = K; const has = L => L.includes(txt), o = (a, x = {}, need = .55) => low >= need ? { a, txt, ...x } : { a: 'low', txt };
  if (m === 'pick') { const n = num(K, w); if (n !== null) return o('num', { n }); for (const k of ['no', 'back', 'off', 'nums', 'up', 'down']) if (w.c[k].includes(txt)) return o(k === 'back' ? 'no' : k); return null; }
  if (m === 'ring') return has(w.call.y) ? o('cy') : has(w.call.n) ? o('cn') : null;
  if (m === 'table' || m === 'suit') { const c = card(T, w, FILL[l]); if (c && (m === 'suit' ? c.r === null && c.s.length === 1 : c.r !== null && (c.s.length < 2 || c.r === 6))) return o('card', c, .42); if (m === 'table') { const q = cards(K, w, l); if (q) return o('seq', { q }, .42); } }
  if (m === 'menu' && /^chat/.test(APP.page) && QUICK[l].includes(txt)) return o('quicktext');
  const L = labels().get(txt), ci = m === 'table' ? TBL : m === 'suit' ? ['no', 'off'] : Object.keys(w.c); for (const k of ci) if (w.c[k].includes(txt)) return o(k === 'one' && m !== 'table' ? 'one1' : k); if (L) return o('tap', { e: L[0] });
  const i = w.o.indexOf(txt); if (i >= 0) return o('nth', { i }); const oi = w.o.indexOf(K[0]); if (oi >= 0 && K.length > 1) { const A = labels().get(K.slice(1).join(' ')); if (A?.[oi]) return o('tap', { e: A[oi] }); }
  if (m === 'code') { let s = '', j = 0; const ls = Object.entries(w.l); while (j < K.length) { const n = num([K[j]], w), a = at(K, j, ls.map(x => x[1])); if (n !== null && n < 10) { s += n; j++; } else if (a) { s += ls[a.k][0]; j += a.n; } else { s = ''; break; } } if (s) return o('type', { s }); }
  const n = num(K, w); if (n !== null) return o('num', { n });
  for (const k of ['players', 'cards', 'packs', 'stake', 'star', 'mis']) for (const v of w.c[k]) { const p = v.split(' '), e = K.slice(-p.length).join(' ') === v, z = num(K.slice(0, -p.length), w); if (e && z !== null) return o('set', { k, n: z }); const z2 = K.slice(0, p.length).join(' ') === v ? num(K.slice(p.length), w) : null; if (z2 !== null) return o('set', { k, n: z2 }); }
  return null;
}
const click = e => { if (!e) return false; e.scrollIntoView?.({ block: 'nearest' }); e.click(); return true; }, dq = s => $('#dlg ' + s);
/* true – bajarildi, false – hozir boʻlmaydi, matn – sababi */
function run(c) {
  const T = TABLE, m = mode(), go = p => { if (!$('#dlg').hidden) APP.dlg(); if (T.open) return false; APP.go(p); return true; }, l = S.last;
  switch (c.a) {
    case 'nums': numsOn(!NM); return true; case 'dict': return dictOn();
    case 'flow': case 'flowu': { const e = scr(); clearInterval(flow.t); flow.t = setInterval(() => { const y = e.scrollTop; e.scrollTop += c.a === 'flow' ? 2 : -2; if (e.scrollTop === y || !document.contains(e)) clearInterval(flow.t); }, 33); return true; } case 'hold': clearInterval(flow.t); return true;
    case 'cy': return click($('#rng [data-a="y"]')); case 'cn': return click($('#rng [data-a="n"]'));
    case 'card': {
      if (m === 'suit') return click(dq(`[data-s="${c.s[0]}"]`)); const v = T.V?.v; if (!v || !T.mine()) return t('vcTurn'); const A = [...new Set(v.hand.filter(x => rankOf(x) === c.r).map(x => x % 36))]; let k = c.s.length ? A.find(x => suitOf(x) === c.s[0]) : A.length === 1 ? A[0] : undefined, w2 = c.s[1];
      const pg = T.pg(), lg = x => pg.legal(x), LG = A.filter(lg); if (k === undefined && !c.s.length && LG.length === 1) k = LG[0]; if (k === undefined && !c.s.length) return A.length ? t('vcWhich') : t('vcNo'); if (k === undefined && c.r === 6 && c.s.length === 1 && A.length === 1) { k = A[0]; w2 = c.s[0]; } if (k === undefined) return t('vcNo'); const id = v.hand.find(x => x % 36 === k);
      if (T.w(id) && w2 === undefined && !v.pend && v.hand.length > 1) { const e = $(`#hd [data-c="${id}"]`); if (!e) return false; T.tap(id); if (mode() !== 'suit') T.tap(id); return true; } T.play(id, w2); return true;
    }
    /* bir nechta karta: navbat oʻzida qolsa davom etadi (masalan 8 ustiga), xato boʻlsa oʻyin qoidasidagi jarima */
    case 'seq': (async () => {
      const wait = f => new Promise(ok => { const t0 = Date.now(), h = setInterval(() => { if (f() || Date.now() - t0 > 2600) { clearInterval(h); ok(f()); } }, 60); }), D0 = T.D; let done = 0;
      for (const x of c.q) {
        if (T.D !== D0 || !T.open || T.V?.v?.phase !== 'play') break; if (x.a === 'one') { T.act('say'); done++; continue; }
        if (!T.mine()) { bar(t(done ? 'vcSeqT' : 'vcTurn'), 0); break; } if (x.a) { T.act(x.a, { m: 1 }); done++; await new Promise(z => setTimeout(z, 750)); continue; }
        const H = T.V.v.hand, R = H.filter(k => rankOf(k) === x.r), U = [...new Set(R.map(k => k % 36))]; let id, w2 = x.w; if (x.s.length) id = R.find(k => suitOf(k) === x.s[0]); else if (U.length === 1) id = R[0]; else if (U.length) { const z = T.V.v, top = z.pile.at(-1), su = z.wild ?? suitOf(top); id = R.find(k => suitOf(k) === su) ?? R[0]; }
        if (id === undefined && x.r === 6 && x.s.length && U.length === 1) { id = R[0]; w2 ??= x.s[0]; } if (id === undefined) { bar(t('vcNo') + ': ' + say({ a: 'card', r: x.r, s: x.s }), 0); break; }
        const n = H.length; if (T.w(id) && w2 === undefined && !T.V.v.pend && n > 1) { T.tap(id); if (mode() !== 'suit') T.tap(id); done++; break; }
        T.play(id, w2); if (!await wait(() => T.V?.v && !T.V.v.hand.includes(id))) break; done++; S.buzz(15); if (c.q.indexOf(x) < c.q.length - 1) await wait(() => T.mine() || T.V?.v?.phase !== 'play');
      }
      VOICE.seqN = done; regram();
    })(); return true;
    case 'draw': case 'pass': { if (!T.open) return false; const e = $(c.a === 'draw' ? '#ac' : '#ps'); return e && !e.disabled ? T.mine() ? click(e) : t('vcTurn') : false; }
    case 'one': return click($('#o1')); case 'surrender': if (!T.open) return false; T.back(); return true;
    case 'tip': return T.open ? (H14.toggle(), true) : go('home'); case 'dotip': return click($('#hp [data-do]'));
    case 'mic': case 'cam': { if (SOC.inCall) return click($(`#call [data-k="${c.a}"]`)); if (!T.open || !T.D.on) return false; T.media(c.a === 'mic' ? 'audio' : 'video'); return true; }
    case 'hang': if (SOC.call) { SOC.endCall(); return true; } if (T.open && T.cl) { T.hang(); return true; } return false;
    case 'chat': return T.open ? click($('[data-t="chat"]')) : (SOC.G.fr('chat'), go('friends')); case 'music': MUSIC.toggle(); return true; case 'stickers': return click($('#rfs')); case 'sort': S.set.sortV = !S.set.sortV; S.save(); if (T.open) T.redraw?.(); return true;
    case 'invite': PLAY.invite(); return true; case 'ready': return click($('#rdb')) || click(dq('.go'));
    case 'yes': return click(dq('.btn.go') || dq('.btn.gold') || $('#rdb')); case 'no': if (NM) { numsOn(false); return true; } return click(dq('[data-x]') || dq('.btn.gh') || dq('[data-a="n"]') || dq('[data-a="x"]')) || (APP.goBack(), true);
    case 'back': case 'home': if (c.a === 'home' && !T.open) return go('home'); APP.goBack(); return true;
    case 'again': case 'next': case 'cont': return click(dq(c.a === 'again' ? '[data-a="again"],.btn.go' : '.btn.go')) || click($('#cont'));
    case 'quick': if (T.open) return false; APP.quick(); return true; case 'start': return click($('#start') || $('#stb0') || dq('.btn.go') || $('#rdb')) || (T.open ? click($('#game .btn.go')) : go('create'));
    case 'enter': return click(dq('.btn.go') || $('#view [data-act="code"]') || $('#view [data-act="tcode"]')); case 'clear': { const e = dq('input') || $('#cd,#tc0'); if (!e) return false; e.value = ''; return true; }
    case 'type': { const e = dq('input') || $('#cd,#tc0'); if (!e) return false; e.value = (e.value + c.s).slice(0, e.maxLength > 0 ? e.maxLength : 12); return true; }
    case 'find': case 'chats': case 'groups': SOC.G.fr({ find: 'find', chats: 'chat', groups: 'group' }[c.a]); return go('friends'); case 'friends': SOC.G.fr('list'); return go('friends');
    case 'nextmis': if (T.open) return false; FUN.mis(Math.min(CAT.MIS, H16.done('') + 1)); return true;
    case 'mine': if (NET.ok || !T.open) H16.mine(); return true; case 'misb': case 'misc': case 'misd': case 'misq': SOC.G.mt(c.a[3]); return go('mis'); case 'iqtop': SOC.G.tb('iq'); return go('leader'); case 'inst': case 'dev': case 'sup': case 'stats': return go(c.a);
    case 'iqask': return ans(t('vaIq', { n: H16.myIq() })); case 'money': { const z = NET.me || S.me; return ans(t('vaBit', { b: T.fmt(z.bit), s: T.fmt(z.star || 0) })); } case 'clock': return ans(new Date().toTimeString().slice(0, 5));
    case 'who': { const v = T.V?.v; if (!v) return false; return ans(v.turn === T.V.me ? t('yourTurn') : t('turnOf', { n: T.name(v.turn) })); }
    case 'howmany': { const v = T.V?.v; if (!v) return false; return ans(v.p.map((q, i) => i === T.V.me || q.out ? '' : `${T.name(i).replace(/ 🤖/, '')}: ${q.n}`).filter(Boolean).join(', ') + ` · ${t('hpLeft')}: ${v.deck}`); }
    case 'top': { const v = T.V?.v; if (!v) return false; const k = v.pile.at(-1); return ans(C.NAME(k) + (v.wild !== null ? ' → ' + '♠♥♣♦'[v.wild] : '') + (v.pend ? ' +' + v.pend.n : '')); } case 'myhand': { const v = T.V?.v; if (!v) return false; return ans(v.hand.map(k => C.RN[rankOf(k)] + '♠♥♣♦'[suitOf(k)]).join(', ')); }
    case 'score': { const v = T.V?.v; if (!v) return false; return ans(v.o.teams ? v.score.join(' : ') : v.p.map((q, i) => `${T.name(i).replace(/ 🤖/, '')}: ${v.score[q.u]}`).join(', ')); }
    case 'musnext': case 'musprev': MUSIC[c.a === 'musnext' ? 'next' : 'prev']?.(); return true; case 'volup': case 'voldn': { const n = Math.max(0, Math.min(100, (S.set.vol ?? 70) + (c.a === 'volup' ? 20 : -20))); S.set.vol = n; S.save(); MUSIC.vol?.(n); return ans(t('vaVol', { n }), 1); }
    case 'hand': if (!self.HANDS) return false; HANDS.toggle(); return true; case 'near': if (!self.NEAR) return false; return go('near');
    case 'reload': APP.load(); return true; case 'fulls': (document.fullscreenElement ? document.exitFullscreen() : document.documentElement.requestFullscreen?.())?.catch?.(() => { }); return true; case 'help': help(); return true; case 'teach': teach(); return true;
    case 'sndon': case 'sndoff': S.set.sound = c.a === 'sndon'; S.save(); return true; case 'luz': case 'lru': case 'len': S.set.lang = c.a.slice(1) === 'en' ? 'en' : c.a.slice(1); S.save(); APP.look(); APP.load(); return true;
    case 'send': return click(dq('[data-go2]') || $('[data-act="csend"]') || dq('.btn.go'));
    case 'quicktext': { const e = $('#cx') || dq('#ti'); if (!e) return false; e.value = (e.value ? e.value + ' ' : '') + c.txt; e.dispatchEvent(new Event('input', { bubbles: true })); return true; }
    case 'to': { if (T.open) return false; if (c.k === 's') SOC.prof(c.id); else if (c.k === 'p') SOC.playWith(c.id); else NET.run('dm', { id: c.id }).then(z => { if (!z) return; if (c.k === 'w') SOC.openChat(z.id, z.u.nick); else SOC.startCall(z.id, false); }); return true; }
    case 'ptop': case 'pend': { const e = $('#dlg').hidden ? $('#view') : $('#dlg .bx'); e.scrollTo({ top: c.a === 'ptop' ? 0 : e.scrollHeight, behavior: 'smooth' }); return true; }
    case 'up': case 'down': { const e = scr(); if (NM) setTimeout(() => NM && numsOn(true), 600); e.scrollBy({ top: e.clientHeight * (c.a === 'up' ? -.7 : .7), behavior: 'smooth' }); return true; }
    case 'off': toggle(); return true; case 'tap': return click(c.e);
    case 'nth': { const L = [...box().querySelectorAll($('#dlg').hidden ? '.pg .row,.tiles>button' : '.btn,.row')].filter(e => seen(e) && !e.matches(NO)), e = L[c.i]; return e ? click(e.matches('button') ? e : e.querySelector('.rt[data-prof],button:not([data-act="buy"])')) : false; }
    case 'team': case 'solo': case 'online': case 'practice': case 'one1': case 'to108': case 'free': { if (T.open) return false; if (c.a === 'team' || c.a === 'solo') { l.team = c.a === 'team' ? 1 : 0; l.packs = 1; } if (c.a === 'online' || c.a === 'practice') l.on = c.a === 'online' ? 1 : 0; if (c.a === 'one1') l.mode = 'single'; if (c.a === 'to108') l.mode = '108'; if (c.a === 'free') { l.cur = 'b'; l.stake = 0; } S.save(); return go('create'); }
    case 'num': if (NM) { const e = NM[c.n - 1]; if (!e || !document.contains(e)) return t('vcNum'); numsOn(false); if (e.matches('input,textarea')) { e.focus(); return e.matches('[type=range],[type=checkbox]') ? click(e) : dictOn(e); } return click(e); } if (APP.page === 'mis') { FUN.mis(c.n); return true; } if (m === 'code') return run({ a: 'type', s: String(c.n) }); return false;
    case 'set': { if (T.open) return false; const n = c.n; if (c.k === 'mis') { if (n < 1 || n > CAT.MIS) return false; FUN.mis(n); return true; } if (c.k === 'players') { if (n < 2 || n > 100) return t('vcRange'); if (l.team) { if (n % 2 || n < 4) return t('vcRange'); l.ts = n / 2; } else l.n = n; l.packs = 1; } if (c.k === 'cards') { if (n < 5 || n > 10) return t('vcRange'); l.deal = n; l.packs = 1; } if (c.k === 'packs') l.packs = Math.max(1, n); if (c.k === 'stake') { if (n && (n < 100 || n > 1e6)) return t('vcRange'); l.cur = 'b'; l.stake = n; } if (c.k === 'star') { if (n < 10 || n > 1e4 || n % 10) return t('vcRange'); l.cur = 's'; l.on = 1; l.stake = n; } S.save(); return go('create'); }
    case 'players': case 'cards': case 'packs': case 'stake': case 'star': return go('create');
    default: return go(c.a);
  }
}
let pq = null;
/* ---------- raqamlar: ekrandagi har bir tugma ustiga raqam chiqadi, raqam aytilsa bosiladi ---------- */
const flow = {}, scr = () => $('#dlg').hidden ? TABLE.open ? $('#fp .fb0') || $('#game') : $('#view') : $('#dlg .bx'); var NM = null, DC = null;
function numsOn(on) {
  $('#nmb')?.remove(); clearTimeout(numsOn.t); NM = null; if (on) { const a = $('#app').getBoundingClientRect(), L = [...box().querySelectorAll('button,a[href],a.btn,input,textarea,select,[data-c],[data-go],[data-prof],label.btn')].filter(e => { if (e.matches(NO) || !seen(e) || $('#dlg').hidden && e.closest('#dlg') || e.closest('#vb,#hnv')) return false; const r = e.getBoundingClientRect(); return r.bottom > a.top + 4 && r.top < a.bottom - 4 && !e.parentElement.closest('button'); }); if (!L.length) return; NM = L.slice(0, 99); const d = document.createElement('div'); d.id = 'nmb'; d.innerHTML = NM.map((e, i) => { const r = e.getBoundingClientRect(); return `<b style="left:${Math.max(0, r.left - a.left)}px;top:${Math.max(0, r.top - a.top)}px">${i + 1}</b>`; }).join(''); $('#app').append(d); bar(t('vcNum'), 1); numsOn.t = setTimeout(() => numsOn(false), 20000); } regram();
}
/* ---------- aytib yozish: ochiq lugʻat bilan, «tamom» deyilguncha ---------- */
function dictOn(e) { DC = e || [...box().querySelectorAll('input:not([type=range]):not([type=checkbox]):not([type=file]),textarea')].find(seen) || null; if (!DC) return false; DC.focus({ preventScroll: true }); clearTimeout(dictOn.t); dictOn.t = setTimeout(() => { DC = null; regram(); }, 60000); regram(); return ans(t('dicOn'), 1); }
async function dictated(pcm, r, E) {
  const w = W[E.l], T = (r?.text || '').trim(), is = k => w.c[k].includes(T), end = () => { DC = null; clearTimeout(dictOn.t); regram(); }; if (is('dicx')) { end(); return bar('✓', 1); } if (is('send')) { end(); return bar(run({ a: 'send' }) === true ? '✓' : t('vcNow'), 1); } if (is('clear')) { DC.value = ''; DC.dispatchEvent(new Event('input', { bubbles: true })); return bar('✓', 1); }
  if (is('dicd')) DC.value = DC.value.trim().replace(/\s*\S+$/, ''); else { const x = (await free(pcm, E) || '').replace(/\[unk\]/g, '').replace(/'/g, 'ʻ').trim(); if (!x || !DC) return bar(t('vcWhat'), 0); const v = DC.value.trim(); DC.value = (v ? v + ' ' + x : x[0].toUpperCase() + x.slice(1)).slice(0, DC.maxLength > 0 ? DC.maxLength : 1000); bar(x, 1); } DC?.dispatchEvent(new Event('input', { bubbles: true })); clearTimeout(dictOn.t); dictOn.t = setTimeout(() => { DC = null; regram(); }, 60000);
}
/* ---------- shaxsiy lugʻat: odam oʻz ogʻzi bilan oʻrgatgan soʻzlar ---------- */
let LR = {}, lsv; const lrK = () => 'lrn:' + cfg.l, lrD = () => LR[cfg.l] ||= {}, lrSave = () => { clearTimeout(lsv); lsv = setTimeout(() => set(lrK(), lrD()).catch(() => { }), 800); };
const OWN = ['draw', 'pass', 'one', 'yes', 'no', 'tip', 'dotip', 'nums', 'dict', 'back', 'home', 'quick', 'create', 'friends', 'chats', 'tours', 'mis', 'leader', 'settings', 'up', 'down', 'music', 'mic', 'cam', 'who', 'howmany', 'surrender'];
const lrNm = k => { const w = W[cfg.l]; return /^r\d$/.test(k) ? w.r[k[1]][0] : /^s\d$/.test(k) ? w.s[k[1]][0] : w.c[k][0]; }, lrTo = k => { const q = /^(?:r(\d))?(?:s(\d))?$/.exec(k); return q && k ? { a: 'card', r: q[1] === undefined ? null : +q[1], s: q[2] === undefined ? [] : [+q[2]], own: 1 } : { a: k, txt: W[cfg.l].c[k]?.[0] || k, own: 1 }; };
const lrOk = m => { const T = new Set(m === 'table' ? TBL : m === 'dlg' ? DLG : m === 'menu' ? OWN.filter(k => !['draw', 'pass', 'one', 'surrender', 'dotip', 'who', 'howmany'].includes(k)) : ['yes', 'no']), f = k => /^r\d$/.test(k) ? m === 'table' : /^s\d$/.test(k) ? m === 'table' || m === 'suit' : m === 'suit' ? k === 'no' : T.has(k); if (m === 'suit') f.suit = 1; return f; };
function mine(pcm, m) { if (m === 'code' || m === 'pick') return null; const D = LR[eng.l]; if (!D || !Object.keys(D).length) return null; const r = VLEARN.ask(VLEARN.feats(pcm), D, lrOk(m)); VOICE.lr = r; return r; }
/* oʻzi tushungan gaplardan ham oʻrganadi: soʻz vaqtiga qarab kesib oladi */
function learnFrom(pcm, r, c, E) {
  const L = r.result || []; if (!L.length || L.some(x => x.word === '[unk]' || x.conf < .8)) return; const D = LR[E.l] ||= {}, w = W[E.l], F = VLEARN.feats(pcm); if (!F) return; if (c.a !== 'card') { if (OWN.includes(c.a) && w.c[c.a].includes(r.text)) { VLEARN.add(D, c.a, F); lrSave(); } return; }
  const T = L.map(x => x.word); let i = 0; while (i < T.length) { const a = at(T, i, w.r), b = at(T, i, w.s), z = a && (!b || a.n >= b.n) ? ['r' + a.k, a.n] : b ? ['s' + b.k, b.n] : null; if (!z) { i++; continue; } const f0 = Math.round((L[i].start * RATE - E.t0) / VLEARN.HOP) - F.off, f1 = Math.round((L[i + z[1] - 1].end * RATE - E.t0) / VLEARN.HOP) - F.off, p = VLEARN.part(F, f0 - 2, f1 + 2); if (p) { VLEARN.add(D, z[0], p); lrSave(); } i += z[1]; }
}
async function lrTeach(K, need = 2) {
  const wasOn = st === 'on', D = lrD(); if (!mic) try { await micGo(); } catch { return APP.toast(t('noMic')); } $('#vb')?.remove(); let i = 0, n = 0, msg = '';
  const fin = () => { enr = null; if (!wasOn && st === 'off') micOff(); lrSave(); if (st === 'on') bar(); lrPage(); }, show = () => APP.dlg(`<div class="pf"><span class="gfb">🎙</span><h2>${t('lrT')}</h2><h2 class="tch">«${lrNm(K[i])}»</h2><p>${'●'.repeat(n)}${'○'.repeat(need - n)}</p><p class="nt">${msg || t(/^[rs]\d$/.test(K[i]) ? 'lrAsk' : 'lrOwn')}</p>${K.length > 1 ? `<p class="nt">${i + 1}/${K.length}</p><i class="pb"><i style="width:${i / K.length * 100}%"></i></i>` : ''}</div>${K.length > 1 ? `<button class="btn" data-n>${t('lrSkip')}</button>` : ''}<button class="btn gh" data-x>${t('close')}</button>`, e => { if (e.target.closest('[data-x]')) fin(); if (e.target.closest('[data-n]')) { n = 0; msg = ''; if (++i >= K.length) fin(); else show(); } });
  show(); enr = x => { const F = VLEARN.feats(x), k = K[i]; if (!F || F.n < 14) { msg = t('vcLong'); return show(); } const o = VLEARN.ask(F, D, z => z !== k); if (o && !/^r\ds/.test(o.k) && o.d < .5 && !D[k]?.some(z => VLEARN.dist(z, F) < o.d + .08)) { msg = t('lrSim', { w: lrNm(o.k) }); return show(); } VLEARN.add(D, k, F, 1); S.buzz(25); msg = ''; if (++n >= need) { n = 0; if (++i >= K.length) return fin(); } show(); };
}
const CK = [...Array(9).keys()].map(i => 'r' + i).concat([0, 1, 2, 3].map(i => 's' + i));
function lrPage() { const D = lrD(), chip = k => `<button class="lrc ${D[k]?.length ? 'ok' : ''}" data-lr="${k}">${/^r/.test(k) ? `<b>${C.RN[k[1]]}</b>` : /^s\d/.test(k) ? `<b>${'♠♥♣♦'[k[1]]}</b>` : ''}${lrNm(k)}<i>${D[k]?.length || ''}</i></button>`, n = Object.values(D).filter(a => a.length).length; APP.dlg(`<h2>🎙 ${t('lrT')}</h2><p class="mut">${t('lrS')}</p><button class="btn go" data-lr="all">${t('lrAll')}</button><div class="lrg">${CK.map(chip).join('')}</div><h3>${t('lrC')}</h3><p class="mut">${t('lrOwn')}</p><div class="lrg">${OWN.map(chip).join('')}</div>${n ? `<button class="btn gh" data-lr="del">${t('lrDel')} (${n})</button>` : ''}<button class="btn gh" data-x>${t('close')}</button>`, async e => { const b = e.target.closest('[data-lr]'); if (e.target.closest('[data-x]')) return APP.dlg(); if (!b) return; const k = b.dataset.lr; if (k === 'del') { LR[cfg.l] = {}; await del(lrK()).catch(() => { }); return lrPage(); } if (k === 'all') lrTeach([...CK, 'draw', 'pass', 'one', 'yes', 'no', 'tip']); else lrTeach([k], 3); }); }
const askBar = x => { bar(t('vaAsk', { x }), 1); const e = $('#vb'); if (!e) return; clearTimeout(bt); e.classList.add('q'); let b = e.querySelector('.vq'); if (!b) { b = document.createElement('p'); b.className = 'vq'; b.innerHTML = `<button data-vc="qy">${t('vaY')}</button><button data-vc="qn">${t('vaN')}</button>`; e.append(b); } bt = setTimeout(() => { pq = null; bar(); }, 7000); talk(t('vaAsk', { x })); };
/* javob: ekranda, telefonda shu tildagi ovoz boʻlsa aytib ham beriladi. Gapirayotganda oʻzini eshitmaydi */
function talk(x) { if (!cfg.talk || !self.speechSynthesis) return; const L = cfg.l, v = speechSynthesis.getVoices().find(z => z.lang.toLowerCase().startsWith(L)); if (!v) return; const u = new SpeechSynthesisUtterance(String(x).replace(/[♠♥♣♦→·🤖⭐]/g, m => ({ '♠': ' ♠', '·': ',' }[m] || ' '))); u.voice = v; u.lang = v.lang; u.rate = 1.1; seg.mute = performance.now() + 9000; u.onend = u.onerror = () => { seg.mute = performance.now() + 250; }; speechSynthesis.cancel(); speechSynthesis.speak(u); }
const ans = (x, q) => { bar(x, 1); clearTimeout(bt); bt = setTimeout(() => bar(), 4200); if (!q) talk(x); VOICE.said = x; return 'said'; };
const help = () => { const w = W[cfg.l], g = [['vhPage', ['friends', 'mis', 'misc', 'tours', 'champs', 'leader', 'items', 'gifts', 'settings', 'back']], ['vhGame', ['quick', 'create', 'draw', 'pass', 'one', 'tip', 'dotip', 'who', 'howmany', 'surrender']], ['vhTalk', ['mic', 'cam', 'hang', 'chat', 'music', 'musnext', 'volup']], ['lrAny', ['nums', 'dict', 'dicx', 'up', 'down', 'flow', 'hold']], ['vhAsk', ['iqask', 'money', 'clock', 'score', 'myhand', 'top']]]; APP.dlg(`<h2>🎙 ${t('vhT')}</h2><div class="vhl"><p class="nt">${t('vcSay')}</p>${g.map(([k, L]) => `<h3>${t(k)}</h3><p>${L.map(x => `<span>«${w.c[x][0]}»</span>`).join(' ')}</p>`).join('')}</div><button class="btn go" data-x>${t('close')}</button>`, e => { if (e.target.closest('[data-x]')) APP.dlg(); }); };
/* ovoz egasiga oʻxshashlik: umumiy oʻrtacha va eng yaqin uchta namuna */
const like = v => { const a = dot(v, me.v); if (!me.a?.length) return a; const d = me.a.map(x => dot(v, x)).sort((x, y) => y - x); return Math.max(a, (d[0] + d[1] + (d[2] ?? d[1])) / 3 + .04); };
async function heard(pcm) {
  seg.lock = 1; const E = eng, m = mode(), t0 = performance.now(), lk = DC ? null : mine(pcm, m); try {
    const p = cfg.own && me ? print(pcm) : null, r = await E.end(); if (eng !== E) return bar(); if (DC) { if (!document.contains(DC)) DC = null; else { if (p) { const v = await p; if (v && like(v) < me.thr - .05) return bar(t('vcNotMe'), 0); } return await dictated(pcm, r, E); } }
    if (!r?.text && !VLEARN.ok(lk) && !self.UZAI?.bor(E.l)) return bar(); let c = r?.text ? understand(r, E.l, m) : null;
    /* ikkinchi fikr: aniq tanigich (tinyasr). Kichik lugʻat tushunmagan yoki ikkilangan gapni qayta oʻqiydi */
    if ((!c || c.a === 'low' || c.a === 'ask') && self.UZAI?.bor(E.l) && UZAI.st.asr === 'tayyor' && pcm.length > RATE * .3) try { const y = await UZAI.eshit(pcm, E.l); if (y) { const T = y.toLowerCase().replace(/[ʻʼ]/g, "'").replace(/[.,!?…]/g, '').trim(), r2 = { text: T, result: T.split(/\s+/).map((word, i) => ({ word, conf: .92, start: i * .3, end: i * .3 + .28 })) }, c2 = understand(r2, E.l, m); if (c2 && c2.a !== 'low' && (!c || c2.a !== 'ask')) { c = c2; r.text ||= T; } } } catch (e) { console.warn('ikkinchi fikr', e?.message); }
    if (lk && VLEARN.ok(lk) && (m !== 'table' || lk.d < .8)) { const z = lrTo(lk.k), lo = Math.min(1, ...(r?.result || []).map(x => x.conf)); if (m === 'ring') z.a = z.a === 'yes' ? 'cy' : 'cn'; if (!c || c.a === 'low' || c.a === 'ask' || VLEARN.sure(lk) && lo < .8 && (c.a !== z.a || c.a === 'card' && (c.r !== z.r || c.s[0] !== z.s[0]) && !(c.r === z.r && !z.s.length))) c = z; } if (pq) { const z = pq; pq = null; if (Date.now() < z.t && c && (c.a === 'yes' || c.a === 'no' || c.a === 'cy')) c = c.a === 'no' ? { a: 'hush' } : z.c; } VOICE.last = { r, c }; if ((self.H23?.full || !c || c.a === 'low' || c.a === 'ask') && self.H22?.heard && pcm.length > RATE * (self.H23?.bc ? .45 : .9) && await H22.heard(pcm, r, E)) return bar(); if (!c) return bar(!r?.text || r.text.includes('[unk]') ? '' : t('vcWhat'), 0);
    if (c.a === 'low') return bar(t('vcWhat'), 0); if (p) { const v = await p, k = v ? like(v) : 1, th = me.thr - (pcm.length < RATE * .9 ? .05 : 0); VOICE.last.k = k; if (v && k < th) return bar(t('vcNotMe'), 0); if (v && k > me.thr + .16 && me.n < 60) { me.v = mean([me.v.map(x => x * 12), v]); me.n++; if (me.n % 10 === 0) set('me', me).catch(() => { }); } }
    if (c.a === 'hush') return bar(); if (c.a === 'ask') { pq = { c: c.c, t: Date.now() + 7000 }; return askBar(c.txt); }
    if (mode() !== m && m !== 'menu') return bar(); const o = run(c); VOICE.last.ms = Math.round(performance.now() - t0); if (o === true && !c.own && r?.text) learnFrom(pcm, r, c, E); if (o === 'said') return; bar(o === true ? '✓ ' + say(c) : typeof o === 'string' ? o : t('vcNow'), o === true ? 1 : 0); setTimeout(() => { if (!seg.on) regram(); }, 260);
  } finally { seg.lock = 0; }
}
const say = c => c.a === 'seq' ? c.q.map(x => x.a ? t({ one: 'say1', draw: 'take', pass: 'pass' }[x.a]) : C.RN[x.r] + x.s.map(s => '♠♥♣♦'[s]).join('') + (x.w !== undefined ? '→' + '♠♥♣♦'[x.w] : '')).join(' · ') : c.a === 'card' ? (c.r !== null ? C.RN[c.r] : '') + c.s.map(s => '♠♥♣♦'[s]).join(' → ') : c.a === 'type' ? c.s : c.txt;

/* ---------- 6. Koʻrinish ---------- */
let bt; function bar(x, ok) {
  let e = $('#vb'); if (st === 'off' && !enr) return e?.remove(); if (!e) { e = document.createElement('div'); e.id = 'vb'; e.innerHTML = `<i></i><span></span><button data-vc="off" aria-label="${t('vcOff')}">${C.ln('x')}</button>`; $('#app').append(e); } e.classList.toggle('g', TABLE.open); e.classList.toggle('mini', x === undefined || x === ''); if (e.classList.contains('q')) { e.classList.remove('q'); e.querySelector('.vq')?.remove(); } e.classList.toggle('bad', !!x && !ok); e.querySelector('span').textContent = st === 'load' ? t('vcWait') : x || ''; clearTimeout(bt); if (x) bt = setTimeout(() => bar(), 1700); }
const paint = () => { const e = $('#vcs'); if (e) e.innerHTML = inner(); const p = $('#vcp'); if (p && dl) p.textContent = t('vcLd', { n: dl.p }); $('#mVc')?.classList.toggle('ac', VOICE.on); };
const inner = () => `<button class="sw" role="switch" data-vc="tg" aria-checked="${VOICE.on}"><span>${t('vcT')}</span><i></i></button><p class="mut">${t('vcS', { n: LN.find(x => x[0] === cfg.l)[2] })}</p>
  <span class="lb">${t('vcLang')}</span>${LN.map(([k, n, mb]) => `<div class="row vl"><button class="rt" data-vc="l:${k}"><b>${cfg.l === k ? '● ' : ''}${n}</b><small>${have[k] ? '✓' : mb + ' MB'}</small></button>${dl?.l === k ? `<b>${dl.p}%</b>` : have[k] ? `<button class="btn sm gh" data-vc="d:${k}">${t('del')}</button>` : `<button class="btn sm go" data-vc="g:${k}">${t('vcGet')}</button>`}</div>`).join('')}
  <button class="sw" role="switch" data-vc="own" aria-checked="${!!cfg.own}"><span>${t('vcOwn')}</span><i></i></button><p class="mut">${t(me ? 'vcEnOk' : 'vcEnS')}</p><div class="rw"><button class="btn ${me ? 'gh' : 'go'}" data-vc="en">${t('vcEn')}</button>${me ? `<button class="btn gh" data-vc="cl">${t('vcClr')}</button>` : ''}</div><button class="sw" role="switch" data-vc="talk" aria-checked="${!!cfg.talk}"><span>${t('vaTalk')}</span><i></i></button><button class="btn" data-vc="lrn">🗣 ${t('lrT')}</button><button class="btn gh" data-vc="help">📖 ${t('vhT')}</button><p class="mut">${t('vcSay')}</p>`;
const settings = () => { auto(); return `<h2>🎙 ${t('vcT')}</h2><div class="f" id="vcs">${inner()}</div>${self.UZAI && self.DecompressionStream ? `<button class="btn" data-uzai>🎙 ${t('uzB')}</button>` : ''}`; };

/* ---------- 7. Yoqish, oʻchirish, ovozni oʻrgatish ---------- */
async function start() {
  if (st !== 'off') return; auto(); if (!have[cfg.l]) return offer(); st = 'load'; bar(t('vcWait'), 1); paint(); try { await micGo(); if (eng?.l !== cfg.l) { eng?.kill(); eng = null; gkey = ''; rid = 0; const E = await vosk(cfg.l); if (st !== 'load') { E.kill(); return; } eng = E; } if (cfg.own) spkGo(); st = 'on'; cfg.on = 1; keep(); regram(); gate(); bar(t('vcOn'), 1); paint(); if (cfg.own && !me && !S.get('vcAsk', 0)) { S.put('vcAsk', 1); if (!TABLE.open) teach(); } }
  catch (e) { console.warn('ovoz', e); st = 'off'; micOff(); bar(); paint(); APP.toast(t(e?.name === 'NotAllowedError' || e?.name === 'NotFoundError' ? 'noMic' : 'vcErr')); if (e?.message === 'model') { have[cfg.l] = 0; paint(); } }
}
function stop(sv = true) { st = 'off'; micOff(); if (sv) { cfg.on = 0; keep(); } gate(); $('#vb')?.remove(); paint(); }
function toggle() { if (st === 'off') { S.buzz(20); start(); } else { stop(); APP.toast(t('vcOff')); } H14.draw?.(); }
function offer() { const L = LN.find(x => x[0] === cfg.l); APP.dlg(`<div class="pf"><span class="gfb">🎙</span><h2>${t('vcT')}</h2><p>${t('vcS', { n: L[2] })}</p><p class="nt">${t('vcSay')}</p><p><b id="vcp"></b></p></div><button class="btn go" data-y>${t('vcDl')} · ${L[1]}</button><button class="btn gh" data-x>${t('cancel')}</button>`, async e => { if (e.target.closest('[data-x]')) return APP.dlg(); const b = e.target.closest('[data-y]'); if (!b || dl) return; b.disabled = true; if (await fetchLang(cfg.l)) { if ($('#vcp')) APP.dlg(); start(); } else b.disabled = false; }); }
const TEACH = {
  uz: ['yetti chir, olti olma', 'olaman, pas, bitta qoldi', 'tezkor oʻyin, doʻstlar', 'sakkiz gʻisht, oʻn qora', 'karol pika, tuz olma', 'taslim boʻlaman, orqaga', 'menga maslahat ber', 'bosh sahifaga qayt', 'missiyalarni ochib ber', 'dama, chir boʻlsin', 'kamerani yoq, mikrofonni oʻchir', 'keyingi missiyani boshla', 'musiqani qoʻy, balandroq qil', 'turnirlarga kir, chempionat', 'hozir kimning navbati', 'kimda nechta karta qoldi', 'yangi oʻyin ochamiz', 'doʻstimni oʻyinga chaqir', 'sozlamalarni koʻrsat', 'yana bir marta oʻynaymiz', 'ha, roziman, boshlaymiz', 'yoʻq, kerak emas, yop'],
  ru: ['семь крести, шесть черви', 'беру, пас, одна карта', 'быстрая игра, друзья', 'восемь бубны, десять пики', 'король пики, туз черви', 'настройки, назад', 'дай мне подсказку', 'вернись на главную', 'открой миссии', 'дама, пусть будет крести', 'включи камеру, выключи микрофон', 'начни следующую миссию', 'включи музыку, сделай громче', 'открой турниры и чемпионат', 'чей сейчас ход', 'у кого сколько карт', 'создай новую игру', 'позови друга в игру', 'покажи рейтинг', 'сыграем ещё раз', 'да, согласен, начинаем', 'нет, не надо, закрой'],
  en: ['seven clubs, six hearts', 'draw, pass, last card', 'quick game, friends', 'eight diamonds, ten spades', 'king of spades, ace of hearts', 'settings, go back', 'give me some advice', 'go to the home page', 'open the missions', 'queen, make it clubs', 'turn on the camera, turn off the microphone', 'start the next mission', 'play music, make it louder', 'open tournaments and championship', 'whose turn is it now', 'how many cards are left', 'create a new game', 'invite my friend to play', 'show me the ranking', 'let us play once more', 'yes, I agree, let us start', 'no, never mind, close it'] };
async function teach() {
  const L = TEACH[cfg.l], V = []; let k = 0, busy = false; const wasOn = st === 'on'; if (!mic) try { await micGo(); } catch { return APP.toast(t('noMic')); } spkGo(); $('#vb')?.remove();
  const fin = async ok => { enr = null; if (!$('#dlg').hidden) APP.dlg(); if (!wasOn && st === 'off') micOff(); if (ok) { const all = V.map((v, i) => { const O = V.filter((_, j) => j !== i); me = { v: mean(O), a: O }; return like(v); }).sort((x, y) => x - y); me = { v: mean(V), a: V, thr: Math.max(.4, Math.min(.64, all[Math.floor(all.length * .1)] - .1)), n: V.length }; cfg.own = 1; keep(); await set('me', me); APP.toast(t('vcEnOk')); } paint(); if (st === 'on') bar(); };
  const show = m => APP.dlg(`<div class="pf"><span class="gfb">🎙</span><h2>${t('vcEn')}</h2><p>${t('vcEnS')}</p><h2 class="tch">«${L[k]}»</h2><p class="nt">${k + 1}/${L.length}${m ? ' · ' + m : ''}</p><i class="pb"><i style="width:${k / L.length * 100}%"></i></i></div>${k >= 10 ? `<button class="btn go" data-ok>${t('vaEnough')}</button>` : ''}<button class="btn gh" data-x>${t('cancel')}</button>`, e => { if (e.target.closest('[data-x]')) fin(false); if (e.target.closest('[data-ok]')) fin(true); }); show(); enr = async x => { if (busy) return; if (x.length < RATE * .7) return show(t('vcLong')); busy = true; const v = await print(x); busy = false; if (!enr) return; if (!v) return show(t('vcWhat')); if (V.length > 1 && dot(v, mean(V)) < .3) return show(t('vcWhat')); V.push(v); S.buzz(25); if (++k >= L.length) return fin(true); show(); };
}
/* navbat sizda boʻlganda aytgan buyrugʻingiz suhbatdoshga ketmaydi; navbat oʻtgach suhbat davom etadi */
function gate() { const R = TABLE.rtc; if (!R?.setHush) return; const h = st === 'on' && TABLE.open && !!TABLE.V?.v && TABLE.V.v.phase === 'play' && TABLE.V.v.turn === TABLE.V.me; if (R.hush !== h) R.setHush(h); }
self.VOICE = { get LR() { return LR; }, get NM() { return NM; }, get DC() { return DC; }, lrTeach, lrPage, numsOn, hush: ms => { seg.mute = performance.now() + ms; }, free, cards, share, print, like, help, talk, get mic() { return mic; }, mind, get on() { return st !== 'off'; }, toggle, gate, settings, start, stop, understand, card, num, run, mode, teach, fetchLang, last: null, fake: null, get st() { return st; }, get me() { return me; }, set me(x) { me = x; }, get eng() { return eng; }, cfg };
document.addEventListener('click', async e => {
  const b = e.target.closest('[data-vc]'); if (!b) return; e.stopPropagation(); const [k, l] = b.dataset.vc.split(':');
  if (k === 'off' || k === 'tg') toggle(); if (k === 'l' && l !== cfg.l) { const w = st === 'on'; cfg.l = l; cfg.sel = 1; keep(); if (w) { stop(false); start(); } paint(); } if (k === 'g') { if (await fetchLang(l) && !have[cfg.l]) { cfg.l = l; cfg.sel = 1; keep(); paint(); } } if (k === 'd') { await del('m:' + l); have[l] = 0; if (eng?.l === l) { stop(); eng.kill(); eng = null; } paint(); }
  if (k === 'help') help(); if (k === 'talk') { cfg.talk = cfg.talk ? 0 : 1; keep(); paint(); } if (k === 'qy' && pq) { const z = pq.c; pq = null; const o = run(z); if (o !== 'said') bar(o === true ? '✓ ' + say(z) : typeof o === 'string' ? o : t('vcNow'), o === true ? 1 : 0); } if (k === 'qn') { pq = null; bar(); }
  if (k === 'own') { cfg.own = cfg.own ? 0 : 1; keep(); paint(); } if (k === 'en') teach(); if (k === 'lrn') lrPage(); if (k === 'cl') { me = null; await del('me'); paint(); }
}, true);
/* boshqa oynaga oʻtilsa mikrofon boʻshatiladi; qaytganda davom etadi. Qoʻngʻiroq paytida ushlab turiladi */
document.addEventListener('visibilitychange', () => { if (st !== 'on') return; if (document.hidden) { if (!SOC.inCall) micOff(); } else micGo().catch(() => { }); });
(async () => { try { for (const [k] of LN) have[k] = (await tx('readonly', s => s.count('m:' + k))) ? 1 : 0; me = await get('me') || null; for (const [k] of LN) { const d = await get('lrn:' + k); if (d) LR[k] = d; } } catch { } paint(); if (cfg.on && have[cfg.l] && S.me.ok) { const f = () => { removeEventListener('pointerup', f, true); if (cfg.on) start(); }; const p = await navigator.permissions?.query?.({ name: 'microphone' }).catch(() => null); if (p?.state === 'granted' && navigator.userActivation?.hasBeenActive) f(); else addEventListener('pointerup', f, true); } })();
})();
