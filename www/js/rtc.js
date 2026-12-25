/* Ovoz va video: 8 tagacha odam, qurilmalar orasida toʻgʻridan-toʻgʻri */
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
  async set(k, on) {
    if (on) { try { const s = await navigator.mediaDevices.getUserMedia(k === 'audio' ? { audio: { echoCancellation: true, noiseSuppression: true, autoGainControl: true } } : { video: { facingMode: 'user', width: { ideal: 320 }, height: { ideal: 320 }, frameRate: { ideal: 20 } } }); this.tr[k] = s.getTracks()[0]; } catch { APP.toast(t('noMic')); return false; } } else { this.tr[k]?.stop(); this.tr[k] = null; }
    for (const x of this.p.values()) await x.setTrack(k, this.tr[k]); this.change(); return on;
  }
  local() { return this.tr.video ? new MediaStream([this.tr.video]) : null; }
  hasVideo(id) { return !!this.st.get(id)?.getVideoTracks().some(x => !x.muted && x.readyState === 'live'); }
  close() { for (const i of [...this.p.keys()]) { this.send(i, { bye: 1 }); this.drop(i); } for (const k of ['audio', 'video']) { this.tr[k]?.stop(); this.tr[k] = null; } }
};
})();
