/* Ovoz va video: 8 tagacha odam qurilmalar orasida toʻgʻridan-toʻgʻri, koʻp boʻlsa media server orqali */
(function () {
'use strict';
function peer({ caller, ice, signal, onTrack, onState }) {
  const pc = new RTCPeerConnection({ iceServers: ice }), wanted = { audio: null, video: null }, slots = {}, waiting = [];
  const setTrack = async (k, tr) => { wanted[k] = tr; await slots[k]?.sender.replaceTrack(tr); };
  const offer = async r => { await pc.setLocalDescription(await pc.createOffer({ iceRestart: !!r })); signal({ sdp: pc.localDescription }); };
  pc.onicecandidate = e => e.candidate && signal({ ice: e.candidate }); pc.ontrack = e => onTrack(e.track);
  pc.onconnectionstatechange = () => { onState?.(pc.connectionState); if (pc.connectionState === 'failed') caller ? offer(true) : signal({ restart: true }); };
  const handle = async m => {
    if (m.restart && caller && pc.signalingState === 'stable') return offer(true);
    if (m.sdp) {
      if (m.sdp.type !== (caller ? 'answer' : 'offer')) return; await pc.setRemoteDescription(m.sdp); for (const c of waiting.splice(0)) await pc.addIceCandidate(c); if (caller) return;
      for (const x of pc.getTransceivers()) { const k = x.receiver.track.kind; slots[k] = x; x.direction = 'sendrecv'; await x.sender.replaceTrack(wanted[k]); } await pc.setLocalDescription(); signal({ sdp: pc.localDescription });
    } else if (m.ice) { if (pc.remoteDescription) await pc.addIceCandidate(m.ice); else waiting.push(m.ice); }
  };
  let chain = Promise.resolve(); if (caller) chain = chain.then(() => { for (const k of ['audio', 'video']) { slots[k] = pc.addTransceiver(k, { direction: 'sendrecv' }); slots[k].sender.replaceTrack(wanted[k]); } return offer(); });
  return { pc, setTrack, close: () => pc.close(), receive: m => (chain = chain.then(() => handle(m)).catch(e => console.warn('rtc', e))) };
}
/* send(to, data); change() ekran yangilash */
self.RTC = class {
  constructor(me, send, change) { this.me = me; this.send = send; this.change = change; this.p = new Map(); this.st = new Map(); this.tr = { audio: null, video: null }; }
  async ice() { return this.is ||= NET.do('ice').then(r => r.ice || [{ urls: 'stun:stun.l.google.com:19302' }]); }
  async ensure(id) {
    if (this.p.has(id)) return this.p.get(id); const ice = await this.ice(); if (this.p.has(id)) return this.p.get(id); const s = new MediaStream(); this.st.set(id, s);
    const x = peer({ caller: this.me < id, ice, signal: d => this.send(id, d), onTrack: k => { s.getTracks().filter(o => o.kind === k.kind).forEach(o => s.removeTrack(o)); s.addTrack(k); k.onunmute = k.onmute = () => this.change(); this.play(id); this.change(); }, onState: v => { if (v === 'closed') this.drop(id); } });
    this.p.set(id, x); x.setTrack('audio', this.tr.audio); x.setTrack('video', this.tr.video); return x;
  }
  play(id) { let a = this.au?.get(id); if (!a) { (this.au ||= new Map()).set(id, a = new Audio()); a.autoplay = true; } a.srcObject = this.st.get(id); a.play().catch(() => { }); }
  async sync(ids) { for (const i of ids) if (i !== this.me && !this.p.has(i)) { await this.ensure(i); if (this.me > i) this.send(i, { hi: 1 }); } for (const i of [...this.p.keys()]) if (!ids.includes(i)) this.drop(i); }
  async got(id, d) { if (d.bye) return this.drop(id); (await this.ensure(id)).receive(d); }
  drop(id) { this.p.get(id)?.close(); this.p.delete(id); this.st.delete(id); const a = this.au?.get(id); if (a) { a.srcObject = null; this.au.delete(id); } this.change(); }
  async grab(k) { try { return (await navigator.mediaDevices.getUserMedia(k === 'audio' ? { audio: { echoCancellation: true, noiseSuppression: true, autoGainControl: true } } : { video: { facingMode: 'user', width: { ideal: 320 }, height: { ideal: 320 }, frameRate: { ideal: 20 } } })).getTracks()[0]; } catch { APP.toast(t('noMic')); return null; } }
  async set(k, on) {
    if (on) { this.tr[k]?.stop(); this.tr[k] = await this.grab(k); if (!this.tr[k]) return false; } else { this.tr[k]?.stop(); this.tr[k] = null; }
    for (const x of this.p.values()) await x.setTrack(k, this.tr[k]); this.change(); return on;
  }
  local() { return this.tr.video ? new MediaStream([this.tr.video]) : null; }
  hasVideo(id) { return !!this.st.get(id)?.getVideoTracks().some(x => !x.muted && x.readyState === 'live'); }
  close() { for (const i of [...this.p.keys()]) { this.send(i, { bye: 1 }); this.drop(i); } for (const k of ['audio', 'video']) { this.tr[k]?.stop(); this.tr[k] = null; } }
};
/* Katta stol va davra: bitta ulanish media serverga. kerakli odamlargina eshitiladi/koʻrinadi */
self.SFU = class extends self.RTC {
  constructor(me, tell, change) { super(me, () => { }, change); this.tell = tell; this.pc = null; this.sid = ''; this.nm = { audio: '', video: '' }; this.md = {}; this.k = 0; this.sub = new Map(); this.info = new Map(); this.byMid = new Map(); this.ch = Promise.resolve(); this.dead = false; }
  api(op, o = {}) { return NET.do('sfu', { op, sid: this.sid, ...o }).then(r => { if (r.err) throw Error('sfu ' + r.err); return r.x || r; }); }
  run(f) { return this.ch = this.ch.then(() => this.dead ? 0 : f()).catch(e => console.warn('sfu', e.message)); }
  async open() {
    if (this.pc) return; this.sid = (await this.api('new')).sid; const pc = this.pc = new RTCPeerConnection({ iceServers: await this.ice(), bundlePolicy: 'max-bundle' });
    pc.ontrack = e => { const w = this.byMid.get(e.transceiver.mid); if (!w) return; const s = this.st.get(w.id) || new MediaStream(); this.st.set(w.id, s); s.getTracks().filter(x => x.kind === e.track.kind).forEach(x => s.removeTrack(x)); s.addTrack(e.track); e.track.onunmute = e.track.onmute = () => this.change(); this.play(w.id); this.change(); };
    pc.onconnectionstatechange = () => { if (pc.connectionState === 'failed' && !this.dead) this.reset(); };
  }
  reset() { this.pc?.close(); this.pc = null; this.sid = ''; this.nm = { audio: '', video: '' }; this.md = {}; this.sub.clear(); this.byMid.clear(); this.st.clear(); for (const k of ['audio', 'video']) if (this.tr[k]) this.pub(k); this.pull(); this.change(); }
  pub(k) { return this.run(async () => { await this.open(); if (!this.tr[k]) return; const x = this.pc.addTransceiver(this.tr[k], { direction: 'sendonly' }); await this.pc.setLocalDescription(await this.pc.createOffer()); const n = k[0] + ++this.k, r = await this.api('tracks', { sd: this.pc.localDescription, tracks: [{ mid: x.mid, trackName: n }] }); await this.pc.setRemoteDescription(r.sessionDescription); this.nm[k] = n; this.md[k] = x; this.say(); }); }
  unpub(k) { return this.run(async () => { const x = this.md[k]; this.nm[k] = ''; delete this.md[k]; this.say(); if (x && this.pc) { await x.sender.replaceTrack(null); await this.api('close', { tracks: [{ mid: x.mid }] }); } }); }
  say() { this.tell({ s: this.sid, a: this.nm.audio, v: this.nm.video }); }
  async set(k, on) { if (on) { const s = await this.grab(k); if (!s) return false; this.tr[k] = s; this.change(); await this.pub(k); } else { this.tr[k]?.stop(); this.tr[k] = null; this.change(); await this.unpub(k); } return on; }
  /* list: [{id, sfu, a, v}] – a/v: eshitish va koʻrish kerakmi */
  want(list) { this.info = new Map(list.filter(x => x.id !== this.me && x.sfu?.s).map(x => [x.id, x])); this.p = new Map([...this.info.keys()].map(k => [k, 1])); this.pull(); }
  pull() { return this.run(async () => {
    const need = new Map(); for (const [id, x] of this.info) for (const k of ['a', 'v']) if (x[k] && x.sfu[k]) need.set(id + k, { id, k, s: x.sfu.s, n: x.sfu[k] });
    const off = [...this.sub].filter(([q, x]) => need.get(q)?.n !== x.n || need.get(q)?.s !== x.s); for (const [q, x] of off) { this.sub.delete(q); this.byMid.delete(x.mid); const st = this.st.get(x.id); st?.getTracks().filter(o => o.kind[0] === x.k).forEach(o => st.removeTrack(o)); } if (off.length) { await this.api('close', { tracks: off.map(x => ({ mid: x[1].mid })) }).catch(() => { }); this.change(); }
    const add = [...need].filter(([q]) => !this.sub.has(q)); if (!add.length) return; await this.open(); const r = await this.api('tracks', { tracks: add.map(x => ({ sessionId: x[1].s, trackName: x[1].n })) });
    (r.tracks || []).forEach((o, j) => { const e = add.find(x => x[1].n === o.trackName && x[1].s === o.sessionId) || add[j]; if (o.errorCode || !e) return; this.sub.set(e[0], { ...e[1], mid: o.mid }); this.byMid.set(o.mid, e[1]); });
    if (r.requiresImmediateRenegotiation) { await this.pc.setRemoteDescription(r.sessionDescription); await this.pc.setLocalDescription(await this.pc.createAnswer()); await this.api('reneg', { sd: this.pc.localDescription }); }
  }); }
  async sync() { } drop(id) { this.info.delete(id); this.p.delete(id); this.st.delete(id); const a = this.au?.get(id); if (a) { a.srcObject = null; this.au.delete(id); } this.pull(); this.change(); }
  close() { this.dead = true; for (const k of ['audio', 'video']) { this.tr[k]?.stop(); this.tr[k] = null; } this.pc?.close(); this.pc = null; for (const a of this.au?.values() || []) a.srcObject = null; }
};
})();
