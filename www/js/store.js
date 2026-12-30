/* Telefonda saqlash: profil, sozlamalar, oʻyin tarixi, tugallanmagan oʻyin */
(function () {
'use strict';
const get = (k, d) => { try { const v = localStorage.getItem('go108.' + k); return v ? JSON.parse(v) : d; } catch { return d; } };
const put = (k, v) => { try { v === null ? localStorage.removeItem('go108.' + k) : localStorage.setItem('go108.' + k, JSON.stringify(v)); return true; } catch { return false; } };
const me = Object.assign({ ok: false, nick: '', user: '', gender: '', age: '', region: '', av: 104, bit: 10000, star: 0, skill: 0.45 }, get('me', {}));
const set = Object.assign({ lang: (navigator.language || 'uz').slice(0, 2), sound: true, idle: true, fon: true, vibr: true, oneTap: false, sortV: false, count: true, speed: 1, back: 0, four: false, hue: 189, sat: 45, lite: 34, acc: 0, vol: 70, notif: true }, get('set', {}));
if (!['uz', 'ru', 'en', 'ko', 'de'].includes(set.lang)) set.lang = 'uz';
const last = Object.assign({ n: 4, team: 0, ts: 2, deal: 5, packs: 1, mode: 'single', stake: 0, level: 'mix', soft: 0, pct: 50, open: 1, on: 1, cur: 'b' }, get('last', {}));
if (!['mix', 'pct', 'auto'].includes(last.level)) last.level = 'mix'; if (typeof me.av === 'number' && !CAT.avOk(me.av)) me.av = 104;
let log = get('log', []), box = get('box', []);
const st = {
  get, put,
  me, set, last, save() { put('me', me); put('set', set); put('last', last); },
  get log() { return log; }, addLog(r) { log.push(r); if (log.length > 5000) log = log.slice(-5000); put('log', log); }, clearLog() { log = []; put('log', log); },
  get box() { return box; }, addBox(m) { box.push(m); put('box', box); },
  game: { load: () => get('game', null), save: g => put('game', g) }, draft: { load: () => get('draft', ''), save: v => put('draft', v) },
  range(p) { const d = new Date(); d.setHours(0, 0, 0, 0); if (p === 'week') d.setDate(d.getDate() - (d.getDay() + 6) % 7); if (p === 'month') d.setDate(1); if (p === 'year') d.setMonth(0, 1); return p === 'all' ? 0 : +d; },
  calc(from = 0) { const r = { n: 0, w: 0, ms: 0, ball: 0, money: 0, best: 0, qs: 0 }; let s = 0; for (const x of log) if (x.t >= from) { r.n++; r.ms += x.ms; r.ball += x.b; r.money += x.d; if (x.qs) r.qs++; if (x.w) { r.w++; s++; if (s > r.best) r.best = s; } else s = 0; } r.pct = r.n ? Math.round(r.w / r.n * 100) : 0; return r; }
};
/* Tovush: fayl emas, telefonning oʻzida yasaladi */
let ac, noise;
function ctx() { if (!ac) { ac = new (self.AudioContext || self.webkitAudioContext)(); noise = ac.createBuffer(1, ac.sampleRate * .3, ac.sampleRate); const d = noise.getChannelData(0); for (let i = 0; i < d.length; i++) d[i] = Math.random() * 2 - 1; } if (ac.state === 'suspended') ac.resume(); return ac; }
function hiss(f, len, vol, at = 0) { const c = ctx(), s = c.createBufferSource(), b = c.createBiquadFilter(), g = c.createGain(), T = c.currentTime + at; s.buffer = noise; b.type = 'bandpass'; b.frequency.setValueAtTime(f, T); b.frequency.exponentialRampToValueAtTime(f * .45, T + len); b.Q.value = .8; g.gain.setValueAtTime(vol, T); g.gain.exponentialRampToValueAtTime(.001, T + len); s.connect(b).connect(g).connect(c.destination); s.start(T, Math.random() * .1, len); }
function tone(f, len, vol, at = 0, type = 'triangle') { const c = ctx(), o = c.createOscillator(), g = c.createGain(), T = c.currentTime + at; o.type = type; o.frequency.value = f; g.gain.setValueAtTime(.0001, T); g.gain.exponentialRampToValueAtTime(vol, T + .012); g.gain.exponentialRampToValueAtTime(.0001, T + len); o.connect(g).connect(c.destination); o.start(T); o.stop(T + len + .02); }
st.sfx = k => { if (!set.sound) return; st.sfxT = performance.now(); try { if (k === 'play') { hiss(2600, .07, .5); hiss(320, .06, .55, .015); } else if (k === 'take') hiss(3800, .11, .28); else if (k === 'bad') { tone(190, .16, .22); tone(150, .22, .22, .11); } else if (k === 'say') { tone(660, .12, .2); tone(990, .18, .2, .1); } else if (k === 'turn') tone(740, .14, .1); else if (k === 'win') [523, 659, 784, 1047].forEach((f, i) => tone(f, .35, .2, i * .12)); else if (k === 'lose') [392, 330, 262].forEach((f, i) => tone(f, .35, .16, i * .16)); } catch { } };
st.buzz = p => { if (set.vibr && navigator.vibrate) try { navigator.vibrate(p); } catch { } };
self.STORE = st;
})();
