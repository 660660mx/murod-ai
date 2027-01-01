/* Ovoz va video: 8 tagacha odam qurilmalar orasida toʻgʻridan-toʻgʻri, koʻp boʻlsa media server orqali */
(function () {
'use strict';
/* Zaxira yoʻl: ikki telefon toʻgʻridan-toʻgʻri ulana olmasa, ovoz (va mayda kadrlar) oʻz serverimiz orqali boradi */
const b64 = u => { let s = ''; for (let i = 0; i < u.length; i += 8192) s += String.fromCharCode(...u.subarray(i, i + 8192)); return btoa(s); }, un64 = s => Uint8Array.from(atob(s), c => c.charCodeAt(0));
const mu = x => { const s = x < 0 ? 128 : 0; x = Math.min(1, Math.abs(x)); return s | Math.round(Math.log(1 + 255 * x) / Math.log(256) * 127); }, unmu = b => { const m = (b & 127) / 127, v = (Math.pow(256, m) - 1) / 255; return b & 128 ? -v : v; };
let AC; const ctx = () => { AC ||= new AudioContext(); if (AC.state !== 'running') AC.resume().catch(() => { }); return AC; };
const RATE = 12000, WK = `registerProcessor('cap', class extends AudioWorkletProcessor { constructor() { super(); this.b = []; this.k = 0; } process(i) { const x = i[0][0]; if (x) { const r = sampleRate / ${RATE}; for (; this.k < x.length; this.k += r) this.b.push(x[this.k | 0]); this.k -= x.length; if (this.b.length >= ${RATE / 5}) { this.port.postMessage(Float32Array.from(this.b)); this.b = []; } } return true; } })`;
class Mic {                                      // mikrofonni 200 ms boʻlaklarga boʻladi
  constructor(track, out) { this.on = true; (async () => { const c = ctx(); if (!c.wk) { const u = URL.createObjectURL(new Blob([WK], { type: 'text/javascript' })); c.wk = c.audioWorklet.addModule(u); } await c.wk; if (!this.on) return; this.s = c.createMediaStreamSource(new MediaStream([track])); this.n = new AudioWorkletNode(c, 'cap', { numberOfOutputs: 1 }); this.g = c.createGain(); this.g.gain.value = 0; this.s.connect(this.n).connect(this.g).connect(c.destination); let q = 0; this.n.port.onmessage = e => { const x = e.data; let m = 0; for (const v of x) m += v * v; q = Math.sqrt(m / x.length) < .004 ? q + 1 : 0; if (q > 4) return; const o = new Uint8Array(x.length); for (let i = 0; i < x.length; i++) o[i] = mu(x[i]); out(b64(o)); }; })().catch(e => console.warn('mic', e)); }
  stop() { this.on = false; this.s?.disconnect(); this.n?.disconnect(); this.g?.disconnect(); }
}
class Ear {                                      // kelgan boʻlaklarni ketma-ket, uzilishsiz ijro etadi
  constructor(change) { this.d = ctx().createMediaStreamDestination(); this.t = 0; this.c = document.createElement('canvas'); this.c.width = this.c.height = 240; this.vt = null; this.change = change; }
  audio(s) { const c = ctx(), u = un64(s), b = c.createBuffer(1, u.length, RATE), x = b.getChannelData(0); for (let i = 0; i < u.length; i++) x[i] = unmu(u[i]); const n = c.createBufferSource(); n.buffer = b; n.connect(this.d); const now = c.currentTime; if (this.t < now + .02) this.t = now + .22; if (this.t > now + 1.2) return; n.start(this.t); this.t += b.duration; }
  video(s, st) { const im = new Image(); im.onload = () => { this.c.getContext('2d').drawImage(im, 0, 0, 240, 240); if (!this.vt) { this.vt = this.c.captureStream(8).getVideoTracks()[0]; st.addTrack(this.vt); this.change(); } clearTimeout(this.vx); this.vx = setTimeout(() => this.noVideo(st), 4000); }; im.src = 'data:image/webp;base64,' + s; }
  noVideo(st) { if (this.vt) { st.removeTrack(this.vt); this.vt.stop(); this.vt = null; this.change(); } }
}
/* Baland ovoz: tovush 2 barobar kuchaytiriladi (buzilmasligi uchun cheklagich bilan), ilovada telefon karnayi ham yoqiladi */
const LOUD = self.LOUD = {
  on: !!self.STORE?.get('loud', 1), all: new Set(),
  fit(a) { this.all.add(a); const s = a.srcObject; a.lg?.disconnect(); a.lg = null; a.muted = false; if (!this.on || !s?.getAudioTracks().length) return; try { const c = ctx(), src = c.createMediaStreamSource(new MediaStream([s.getAudioTracks()[0]])), g = c.createGain(), l = c.createDynamicsCompressor(); g.gain.value = 2; l.threshold.value = -10; l.ratio.value = 12; l.attack.value = .003; l.release.value = .2; src.connect(g).connect(l).connect(c.destination); a.muted = true; a.lg = { disconnect() { src.disconnect(); l.disconnect(); } }; } catch { a.muted = false; } },
  /* oxirgi suhbat tugagach telefon karnayi oʻz holiga qaytadi */
  live: new Set(), use(r, on) { if (on) { this.live.add(r); this.native(this.on); } else if (this.live.delete(r) && !this.live.size) this.native(false); },
  native(v) { self.Capacitor?.Plugins?.Go108?.loud?.({ on: v }).catch(() => { }); },
  set(v) { this.on = !!v; STORE.put('loud', v ? 1 : 0); for (const a of this.all) a.srcObject ? this.fit(a) : this.all.delete(a); if (this.live.size) this.native(this.on); }
};
/* Qoʻngʻiroq ohanglari: telefonning oʻzida yasaladi. ring – kelayotgan, back – gudok, busy – band, end – tugadi */
const TONE = self.TONE = {
  g: null, tm: 0,
  stop() { clearInterval(this.tm); if (this.g) { const g = this.g, T = AC.currentTime; this.g = null; g.gain.cancelScheduledValues(T); g.gain.setTargetAtTime(0, T, .03); setTimeout(() => g.disconnect(), 300); } },
  /* L: [chastotalar, qachon, qancha]; every: necha soniyada takrorlanadi */
  go(L, every, vol, type = 'sine') { this.stop(); if (self.STORE?.set.sound === false) return; try { const c = ctx(), g = this.g = c.createGain(); g.gain.value = vol; g.connect(c.destination); const one = () => { const T0 = c.currentTime + .05; for (const [F, at, len] of L) for (const f of F) { const o = c.createOscillator(), e = c.createGain(), T = T0 + at; o.type = type; o.frequency.value = f; e.gain.setValueAtTime(.0001, T); e.gain.exponentialRampToValueAtTime(1 / F.length, T + .02); e.gain.setValueAtTime(1 / F.length, T + Math.max(.03, len - .05)); e.gain.exponentialRampToValueAtTime(.0001, T + len); o.connect(e).connect(g); o.start(T); o.stop(T + len + .05); } }; one(); if (every) this.tm = setInterval(one, every * 1000); } catch { } },
  ring() { const A = [[659, 831], [831, 988], [988, 1319], [831, 988]]; this.go([...A.map((f, i) => [f, i * .19, .2]), ...A.map((f, i) => [f, .95 + i * .19, .2])], 2.6, .5, 'triangle'); },
  back() { this.go([[[425], 0, 1]], 4, .16); }, busy() { this.go([0, .5, 1, 1.5].map(x => [[425], x, .25]), 0, .18); }, end() { this.go([[[480], 0, .14], [[360], .17, .2]], 0, .16); }
};
function peer({ caller, ice, signal, onTrack, onState }) {
  const pc = new RTCPeerConnection({ iceServers: ice }), wanted = { audio: null, video: null }, slots = {}, waiting = [];
  const setTrack = async (k, tr) => { wanted[k] = tr; await slots[k]?.sender.replaceTrack(tr); };
  const offer = async r => { await pc.setLocalDescription(await pc.createOffer({ iceRestart: !!r })); signal({ sdp: pc.localDescription }); };
  pc.onicecandidate = e => e.candidate && signal({ ice: e.candidate }); pc.ontrack = e => onTrack(e.track);
  pc.onconnectionstatechange = () => { onState?.(pc.connectionState); if (pc.connectionState === 'failed') caller ? offer(true) : signal({ restart: true }); };
  const handle = async m => {
    if (m.hi) { if (caller && pc.localDescription && !pc.remoteDescription) signal({ sdp: pc.localDescription }); return; }
    if (m.restart && caller && pc.signalingState === 'stable') return offer(true);
    if (m.sdp) {
      if (m.sdp.type !== (caller ? 'answer' : 'offer') || caller && pc.signalingState !== 'have-local-offer') return; await pc.setRemoteDescription(m.sdp); for (const c of waiting.splice(0)) await pc.addIceCandidate(c); if (caller) return;
      for (const x of pc.getTransceivers()) { const k = x.receiver.track.kind; slots[k] = x; x.direction = 'sendrecv'; await x.sender.replaceTrack(wanted[k]); } await pc.setLocalDescription(); signal({ sdp: pc.localDescription });
    } else if (m.ice) { if (pc.remoteDescription) await pc.addIceCandidate(m.ice); else waiting.push(m.ice); }
  };
  let chain = Promise.resolve(); if (caller) chain = chain.then(() => { for (const k of ['audio', 'video']) { slots[k] = pc.addTransceiver(k, { direction: 'sendrecv' }); slots[k].sender.replaceTrack(wanted[k]); } return offer(); });
  return { pc, setTrack, close: () => pc.close(), receive: m => (chain = chain.then(() => handle(m)).catch(e => console.warn('rtc', e))) };
}
/* send(to, data); change() ekran yangilash */
self.RTC = class {
  constructor(me, send, change) { this.me = me; this.send = send; this.change = change; this.p = new Map(); this.st = new Map(); this.tr = { audio: null, video: null }; this.only = null; this.hush = false; this.hd = 0; this.rear = false; this.gone = false; }
  /* 1 – toʻgʻridan-toʻgʻri, 2 – zaxira yoʻl, 0 – ulanmagan */
  live(id) { const x = this.p.get(id); return !x ? 0 : x.pc.connectionState === 'connected' ? 1 : x.ear ? 2 : 0; }
  /* tasvir sifati: yakka qoʻngʻiroqda HD, guruhda oʻrtacha, stolda kichik */
  rate(x) { const s = x.pc.getSenders().find(y => y.track?.kind === 'video'); if (!s) return; try { const p = s.getParameters(); if (!p.encodings?.length) return; p.encodings[0].maxBitrate = [25e4, 5e5, 18e5][this.hd]; s.setParameters(p).catch(() => { }); } catch { } }
  /* kimga ketadi: only = null (hammaga), '*' (hush boʻlsa ham hammaga) yoki bitta odam */
  tgt(k, id) { const r = this.tr[k]; if (!r) return null; if (this.only && this.only !== '*') return this.only === id || id === 'adm' && k === 'video' ? r : null; return k === 'audio' && this.hush && this.only !== '*' ? null : r; }
  async apply() { for (const [i, x] of this.p) for (const k of ['audio', 'video']) await x.setTrack(k, this.tgt(k, i)); for (const x of this.p.values()) this.rate(x); }
  setOnly(id) { this.only = id; return this.apply(); }
  setHush(h) { this.hush = !!h; return this.apply(); }
  async ice() { return this.is ||= NET.do('ice').then(r => r.ice || [{ urls: 'stun:stun.l.google.com:19302' }]); }
  async ensure(id) {
    if (this.p.has(id)) return this.p.get(id); const ice = await this.ice(); if (this.p.has(id)) return this.p.get(id); const s = new MediaStream(); this.st.set(id, s);
    const sid = Math.random().toString(36).slice(2, 10), x = peer({ caller: this.me === 'adm' || id !== 'adm' && this.me < id, ice, signal: d => this.send(id, { ...d, s: sid }), onTrack: k => { s.getTracks().filter(o => o.kind === k.kind).forEach(o => s.removeTrack(o)); s.addTrack(k); k.onunmute = k.onmute = () => this.change(); this.play(id); this.change(); }, onState: v => { if (v === 'closed' && this.p.get(id) === x) this.drop(id); if (v === 'connected') this.rate(x); this.route(id); this.change(); } });
    x.sid = sid; x.t0 = Date.now(); x.tm = setTimeout(() => this.route(id), 6500); if (this.me !== 'adm' && (this.me > id || id === 'adm')) this.send(id, { hi: 1, s: sid });
    this.p.set(id, x); x.setTrack('audio', this.tgt('audio', id)); x.setTrack('video', this.tgt('video', id)); return x;
  }
  play(id) { let a = this.au?.get(id); if (!a) { (this.au ||= new Map()).set(id, a = new Audio()); a.autoplay = true; } a.srcObject = this.st.get(id); a.play().catch(() => { }); LOUD.fit(a); }
  async sync(ids) { for (const i of ids) if (i !== this.me && i !== 'adm' && !this.p.has(i)) await this.ensure(i); for (const i of [...this.p.keys()]) if (i !== 'adm' && !ids.includes(i)) this.drop(i); }
  /* boshqa telefon qayta ulangan boʻlsa (yangi s), ulanish yangidan quriladi */
  async got(id, d) {
    if (d.bye) return this.drop(id); let x = await this.ensure(id); if (d.au || d.vi) return this.hear(id, x, d); if (d.s && x.rs && x.rs !== d.s) { this.drop(id); x = await this.ensure(id); } if (d.s) x.rs = d.s; x.receive(d);
  }
  /* 6 soniyada ulanmasa yoki uzilsa: zaxira yoʻl; ulangach yana toʻgʻridan-toʻgʻri */
  bad(x) { const s = x.pc.connectionState; return s !== 'connected' && (s === 'failed' || s === 'disconnected' || Date.now() - x.t0 > 6000) || self.RELAY_ONLY; }
  back(id, x) { if (!x.ear || this.bad(x)) return; const e = x.ear, st = this.st.get(id); x.ear = null; clearTimeout(e.vx); if (!st) return; st.getTracks().forEach(o => st.removeTrack(o)); e.vt?.stop(); x.pc.getReceivers().forEach(r => r.track && st.addTrack(r.track)); this.play(id); this.change(); }
  route() {
    for (const [i, x] of this.p) this.back(i, x);
    const L = [...this.p].filter(([, x]) => this.bad(x)).map(([i]) => i); this.rl = L; if (this.mk && (!L.length || this.mk.tr !== this.tr.audio)) { this.mk.stop(); this.mk = null; }
    if (L.length && this.tr.audio && !this.mk) { this.mk = new Mic(this.tr.audio, au => { for (const i of this.rl) if (this.tgt('audio', i)) this.send(i, { au }); }); this.mk.tr = this.tr.audio; }
    if (L.length && this.tr.video) { if (!this.vk || this.vk.tr !== this.tr.video) { this.vstop(); const v = document.createElement('video'), c = document.createElement('canvas'); v.muted = v.playsInline = true; v.srcObject = new MediaStream([this.tr.video]); v.play().catch(() => { }); c.width = c.height = 240; const T = setInterval(() => { if (!v.videoWidth || !this.rl.length) return; const k = Math.min(v.videoWidth, v.videoHeight); c.getContext('2d').drawImage(v, (v.videoWidth - k) / 2, (v.videoHeight - k) / 2, k, k, 0, 0, 240, 240); const s = c.toDataURL('image/webp', .45).split(',')[1]; if (s.length < 19000) for (const i of this.rl) if (this.tgt('video', i)) this.send(i, { vi: s }); }, 280); this.vk = { tr: this.tr.video, stop() { clearInterval(T); v.srcObject = null; } }; } } else this.vstop();
  }
  vstop() { this.vk?.stop(); this.vk = null; }
  hear(id, x, d) { if (x.pc.connectionState === 'connected' && !self.RELAY_ONLY) return; const st = this.st.get(id); if (!st) return; if (!x.ear) { x.ear = new Ear(() => this.change()); if (d.au || !st.getAudioTracks().length) { st.getAudioTracks().forEach(o => st.removeTrack(o)); st.addTrack(x.ear.d.stream.getAudioTracks()[0]); this.play(id); } } if (d.au) { x.ear.audio(d.au); this.lv ||= new Map(); this.lv.set(id, Date.now()); } if (d.vi) x.ear.video(d.vi, st); }
  /* tarmoq uzilib ulandi: mikrofon yoniq qoladi, ulanishlar yangilanadi */
  reset() { for (const i of [...this.p.keys()]) this.drop(i); }
  drop(id) { clearTimeout(this.p.get(id)?.tm); this.p.get(id)?.close(); this.p.delete(id); this.st.delete(id); const a = this.au?.get(id); if (a) { a.lg?.disconnect(); a.srcObject = null; this.au.delete(id); LOUD.all.delete(a); } this.change(); }
  async grab(k) { const sh = k === 'audio' ? self.VOICE?.share?.() : self.HANDS?.share?.(); if (sh) return sh; try { return (await navigator.mediaDevices.getUserMedia(k === 'audio' ? { audio: { echoCancellation: true, noiseSuppression: true, autoGainControl: true } } : { video: { facingMode: this.rear ? 'environment' : 'user', ...[{ width: { ideal: 320 }, height: { ideal: 320 }, frameRate: { ideal: 20 } }, { width: { ideal: 640 }, height: { ideal: 480 }, frameRate: { ideal: 24 } }, { width: { ideal: 1280 }, height: { ideal: 720 }, frameRate: { ideal: 30 } }][this.hd] } })).getTracks()[0]; } catch { self.TGW?.noMic?.() || APP.toast(t('noMic')); return null; } }
  async set(k, on) {
    if (on) { this.tr[k]?.stop(); const s = await this.grab(k); if (this.gone) { s?.stop(); return false; } this.tr[k] = s; if (!s) { this.change(); return false; } if (k === 'audio') LOUD.use(this, true); } else { this.tr[k]?.stop(); this.tr[k] = null; }
    await this.apply(); this.route(); this.change(); return on;
  }
  /* old va orqa kamera. Bir vaqtda ikki kamera ochilmaydi: avval eskisi yopiladi; yangisi ochilmasa, eskisi qaytadi */
  async flip() { if (!this.tr.video) return; this.rear = !this.rear; this.tr.video.stop(); let s = await this.grab('video'); if (!s && !this.gone) { this.rear = !this.rear; s = await this.grab('video'); } if (this.gone) { s?.stop(); return; } this.tr.video = s; await this.swap(s); this.change(); }
  async swap() { await this.apply(); this.route(); }
  local() { return this.tr.video ? new MediaStream([this.tr.video]) : null; }
  hasVideo(id) { return !!this.st.get(id)?.getVideoTracks().some(x => !x.muted && x.readyState === 'live'); }
  /* kim gapiryapti: 0..1 */
  async levels() { const o = {}; for (const [i, x] of this.p) { if (x.pc.connectionState !== 'connected') { if (Date.now() - (this.lv?.get(i) || 0) < 500) o[i] = .3; continue; } try { (await x.pc.getStats()).forEach(r => { if (r.type === 'inbound-rtp' && r.kind === 'audio') o[i] = r.audioLevel || 0; }); } catch { } } return o; }
  close() { this.gone = true; LOUD.use(this, false); this.mk?.stop(); this.mk = null; this.vstop(); for (const i of [...this.p.keys()]) { this.send(i, { bye: 1 }); this.drop(i); } for (const k of ['audio', 'video']) { this.tr[k]?.stop(); this.tr[k] = null; } }
};
/* Katta stol va davra: bitta ulanish media serverga. kerakli odamlargina eshitiladi/koʻrinadi */
self.SFU = class extends self.RTC {
  constructor(me, tell, change) { super(me, () => { }, change); this.tell = tell; this.pc = null; this.sid = ''; this.nm = { audio: '', video: '' }; this.md = {}; this.k = 0; this.sub = new Map(); this.info = new Map(); this.byMid = new Map(); this.ch = Promise.resolve(); this.dead = false; }
  api(op, o = {}) { return NET.do('sfu', { op, sid: this.sid, ...o }).then(r => { if (r.err) throw Error('sfu ' + r.err); return r.x || r; }); }
  run(f) { return this.ch = this.ch.then(() => this.dead ? 0 : f()).catch(e => { console.warn('sfu', e.message); if (/^sfu /.test(e.message) && !this.dead) this.fail?.(); }); }
  async open() {
    if (this.pc) return; this.sid = (await this.api('new')).sid; const pc = this.pc = new RTCPeerConnection({ iceServers: await this.ice(), bundlePolicy: 'max-bundle' });
    pc.ontrack = e => { const w = this.byMid.get(e.transceiver.mid); if (!w) return; const s = this.st.get(w.id) || new MediaStream(); this.st.set(w.id, s); s.getTracks().filter(x => x.kind === e.track.kind).forEach(x => s.removeTrack(x)); s.addTrack(e.track); e.track.onunmute = e.track.onmute = () => this.change(); this.play(w.id); this.change(); };
    pc.onconnectionstatechange = () => { if (pc.connectionState === 'failed' && !this.dead) this.reset(); };
  }
  reset() { this.pc?.close(); this.pc = null; this.sid = ''; this.nm = { audio: '', video: '' }; this.md = {}; this.sub.clear(); this.byMid.clear(); this.st.clear(); for (const k of ['audio', 'video']) if (this.tr[k]) this.pub(k); this.pull(); this.change(); }
  pub(k) { return this.run(async () => { await this.open(); if (!this.tr[k]) return; const x = this.pc.addTransceiver(this.tr[k], { direction: 'sendonly' }); await this.pc.setLocalDescription(await this.pc.createOffer()); const n = k[0] + ++this.k, r = await this.api('tracks', { sd: this.pc.localDescription, tracks: [{ mid: x.mid, trackName: n }] }); await this.pc.setRemoteDescription(r.sessionDescription); this.nm[k] = n; this.md[k] = x; this.say(); }); }
  unpub(k) { return this.run(async () => { const x = this.md[k]; this.nm[k] = ''; delete this.md[k]; this.say(); if (x && this.pc) { await x.sender.replaceTrack(null); await this.api('close', { tracks: [{ mid: x.mid }] }); } }); }
  say() { this.tell({ s: this.sid, a: this.nm.audio, v: this.nm.video }); }
  async set(k, on) { if (on) { const s = await this.grab(k); if (this.dead) { s?.stop(); return false; } if (!s) return false; this.tr[k] = s; if (k === 'audio') LOUD.use(this, true); this.change(); await this.pub(k); } else { this.tr[k]?.stop(); this.tr[k] = null; this.change(); await this.unpub(k); } return on; }
  /* list: [{id, sfu, a, v}] – a/v: eshitish va koʻrish kerakmi */
  want(list) { this.info = new Map(list.filter(x => x.id !== this.me && x.sfu?.s).map(x => [x.id, x])); this.p = new Map([...this.info.keys()].map(k => [k, 1])); this.pull(); }
  pull() { return this.run(async () => {
    const need = new Map(); for (const [id, x] of this.info) for (const k of ['a', 'v']) if (x[k] && x.sfu[k]) need.set(id + k, { id, k, s: x.sfu.s, n: x.sfu[k] });
    const off = [...this.sub].filter(([q, x]) => need.get(q)?.n !== x.n || need.get(q)?.s !== x.s); for (const [q, x] of off) { this.sub.delete(q); this.byMid.delete(x.mid); const st = this.st.get(x.id); st?.getTracks().filter(o => o.kind[0] === x.k).forEach(o => st.removeTrack(o)); } if (off.length) { await this.api('close', { tracks: off.map(x => ({ mid: x[1].mid })) }).catch(() => { }); this.change(); }
    const add = [...need].filter(([q]) => !this.sub.has(q)); if (!add.length) return; await this.open(); const r = await this.api('tracks', { tracks: add.map(x => ({ sessionId: x[1].s, trackName: x[1].n })) });
    (r.tracks || []).forEach((o, j) => { const e = add.find(x => x[1].n === o.trackName && x[1].s === o.sessionId) || add[j]; if (o.errorCode || !e) return; this.sub.set(e[0], { ...e[1], mid: o.mid }); this.byMid.set(o.mid, e[1]); });
    if (r.requiresImmediateRenegotiation) { await this.pc.setRemoteDescription(r.sessionDescription); await this.pc.setLocalDescription(await this.pc.createAnswer()); await this.api('reneg', { sd: this.pc.localDescription }); }
  }); }
  async swap(s) { await this.md.video?.sender.replaceTrack(s); } live(id) { return this.st.get(id)?.getTracks().length ? 1 : 0; }
  async sync() { } async apply() { } route() { } async levels() { return {}; } drop(id) { this.info.delete(id); this.p.delete(id); this.st.delete(id); const a = this.au?.get(id); if (a) { a.srcObject = null; this.au.delete(id); } this.pull(); this.change(); }
  close() { this.dead = this.gone = true; LOUD.use(this, false); for (const k of ['audio', 'video']) { this.tr[k]?.stop(); this.tr[k] = null; } this.pc?.close(); this.pc = null; for (const a of this.au?.values() || []) { a.lg?.disconnect(); a.srcObject = null; LOUD.all.delete(a); } }
};
})();
