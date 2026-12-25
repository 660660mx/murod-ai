// Haqiqiy odam (Microsoft Rocketbox, MIT) stol tennisi o'ynaydi: raketkani ushlaydi, oyog'i bilan qadam tashlaydi, to'pga qaraydi.
import * as THREE from 'three';
import { Jonli, clamp, damp, smooth } from '../lib/jonli.js';
import { odamYasa } from '../lib/three-odam.js';
import { buildRacket } from './racket.js';

export const FLOOR = -0.76;
const V = THREE.Vector3, Q = THREE.Quaternion;
// Qo'l suyagi ichidagi o'lchovlar: x barmoqlar tomoni, y kaft tomoni, z bosh barmoq tomoni
const A0 = new V(0.4, 0, 0.917), H0 = new V(0.083, 0.031, 0.004), BLADE = 0.108;
const C0 = H0.clone().addScaledVector(A0, BLADE); // parrak markazi
const qmul = (o, i, a, b) => { const [ax, ay, az, aw] = a, [bx, by, bz, bw] = b; o[i] = aw * bx + ax * bw + ay * bz - az * by; o[i + 1] = aw * by - ax * bz + ay * bw + az * bx; o[i + 2] = aw * bz + ax * by - ay * bx + az * bw; o[i + 3] = aw * bw - ax * bx - ay * by - az * bz; };

/** Yozib olingan harakat ustiga stol tennisi turishi qo'shiladi */
class Tennischi extends Jonli {
  constructor(sk, har, o) { super(sk, har, o); this.cho = 0; this.egil = 0; this.bur = 0; this.yon = 0; this.oldi = 0; const c = har.k.m_umbrella_idle_01, q = new Float32Array(har.nb * 4); har.namuna(c, 0.3, [0, 0, 0], q); // tutqichni ushlagan barmoqlar (chap qo'ldan o'ngga ko'zgulanadi)
    this.tut = new Float32Array(60); for (let b = 0; b < 15; b++) { const i = (23 + b) * 4, k = b * 4; this.tut.set([-q[i], -q[i + 1], q[i + 2], q[i + 3]], k); } this.och = har.k.m_idle_neutral_01; }
  tanla() { const L = ['neutral_01', 'neutral_03', 'breathe_01'].map((x) => this.h.k[this.j + '_idle_' + x]).filter(Boolean); this.bosh = L[Math.floor(Math.random() * L.length)]; this.boshT = Math.random() * 0.7 * this.bosh.T; }
  fk(nb, an) {
    const q = this.q, r = this.r; r[1] -= this.cho / this.sc; r[2] -= (Math.sin(this.egil) * r[1] * this.sc + this.cho * 0.45) / this.sc; r[0] -= Math.sin(this.yon) * -r[1] * 0.6;
    this.wl = this.egil; this.wr = this.yon; const s = Math.sin(this.bur / 2), c = Math.cos(this.bur / 2); qmul(T, 0, [0, s, 0, c], q.subarray(0, 4)); q.set(T.subarray(0, 4), 0);
    if (this.ushla > 0) { for (let b = 0; b < 15; b++) { const i = (38 + b) * 4, k = b * 4, w = b >= 3 && b < 6 ? 0.42 : 1; let d = 0; for (let n = 0; n < 4; n++) d += q[i + n] * this.tut[k + n]; const g = d < 0 ? -1 : 1; let l = 0; const v = [0, 0, 0, 0]; const R = this.sk.R; let dr = 0; for (let n = 0; n < 4; n++) dr += R[i + n] * this.tut[k + n]; for (let n = 0; n < 4; n++) { v[n] = R[i + n] * (dr < 0 ? -1 : 1) * (1 - w) + this.tut[k + n] * w; l += v[n] * v[n]; } l = Math.sqrt(l); for (let n = 0; n < 4; n++) q[i + n] = v[n] / l * (g || 1); } }
    if (this.kaft) for (let b = 0; b < 15; b++) { const i = (23 + b) * 4; q.set(this.sk.R.subarray(i, i + 4), i); }
    super.fk(nb, an);
  }
  teri(nb) { // IK dan keyin bilakni aniq burish
    if (this.qolQ) this.burish(14, this.qolQ); if (this.chapQ) this.burish(10, this.chapQ); super.teri(nb);
  }
  burish(b, w) { // bilakdan ko'p burilgan qismini tirsakka ham beramiz, aks holda bilak qisilib qoladi
    const f = b - 1, a = new Q().fromArray(this.W, b * 4), t = new Q().copy(w), d = t.clone().multiply(a.clone().invert()); const ax = new V(this.P[b * 3] - this.P[f * 3], this.P[b * 3 + 1] - this.P[f * 3 + 1], this.P[b * 3 + 2] - this.P[f * 3 + 2]).normalize(), p = ax.x * d.x + ax.y * d.y + ax.z * d.z, tw = new Q(ax.x * p, ax.y * p, ax.z * p, d.w); if (tw.lengthSq() > 1e-6) { tw.normalize(); if (tw.w < 0) tw.set(-tw.x, -tw.y, -tw.z, -tw.w); const h = new Q().slerp(tw, 0.55); new Q().fromArray(this.W, f * 4).premultiply(h).toArray(this.W, f * 4); }
    t.toArray(this.W, b * 4); this.bola(b);
  }
}
const T = new Float32Array(4);

export class Player3D {
  /** side: 1 bizning tomon (-z ga qaraydi), -1 raqib. self: birinchi shaxs (bosh ko'rsatilmaydi) */
  static async create({ glb, har, jins = 'm', side = -1, self = false, naqsh = null, aniso = 4, color = '#d21f35', texScale = 1 }) {
    const o = new Player3D(); o.side = side; o.self = self; o.k = self ? 1.15 : 1; o.y0 = FLOOR - (self ? 0.3 : 0); o.yaw0 = side === 1 ? Math.PI : 0;
    const fig = await odamYasa(glb, har, { jins, seed: self ? 11 : 37, anizotropiya: aniso, naqsh, silliq: true, rasmOlchami: texScale });
    const j0 = fig.jonli, j = new Tennischi(j0.sk, har, { jins, seed: self ? 11 : 37 }); fig.jonli = j; o.fig = fig; o.j = j; // skelet matritsalari yangi harakatlantiruvchidan olinadi
    fig.traverse((m) => { if (m.isSkinnedMesh) m.skeleton.update = function () { this.boneMatrices.set(j.m); if (this.boneTexture) this.boneTexture.needsUpdate = true; }; });
    if (self) { o.hideHead(); fig.scale.setScalar(o.k); } o.group = new THREE.Group(); o.group.add(fig); o.racket = buildRacket(color); o.group.add(o.racket.group);
    o.body = { x: 0, z: side * 2.05, vx: 0, vz: 0 }; o.feet = [0, 1].map(() => ({ x: 0, z: 0, fx: 0, fz: 0, t: 1, init: false })); o.C = new V(side * 0.2, 0.2, side * 1.5); o.n = new V(0, 0, -side); o.bh = 0; o.bhW = 0; o.roll = 0; o.look = new V(0, 0.2, 0); o.stepCb = null; o.mode = 'ready'; o.handErr = 0; o.pose = 1; o.left = null; return o;
  }
  hideHead() { // birinchi shaxsda faqat qo'llar ko'rinadi, soya va aksda esa butun gavda
    const add = []; this.fig.lod[0].traverse((m) => { if (!m.isSkinnedMesh) return; const g = m.geometry, si = g.attributes.skinIndex.array, sw = g.attributes.skinWeight.array, head = (v) => { let h = 0, s = 0; for (let k = 0; k < 4; k++) { const b = si[v * 4 + k], w = sw[v * 4 + k]; s += w; if (!(b >= 8 && b <= 10) && !(b >= 12 && b <= 14) && !(b >= 23 && b <= 52)) h += w; } return h > s * 0.55; }; const I = g.index.array, out = []; for (let i = 0; i < I.length; i += 3) if (!head(I[i]) && !head(I[i + 1]) && !head(I[i + 2])) out.push(I[i], I[i + 1], I[i + 2]);
      const full = m.clone(); full.geometry = g; full.material = new THREE.MeshBasicMaterial({ colorWrite: false, depthWrite: false }); full.bind(m.skeleton, m.bindMatrix); full.castShadow = true; full.receiveShadow = false; full.layers.mask = m.layers.mask; full.boundingSphere = m.boundingSphere; if (m.customDepthMaterial) full.customDepthMaterial = m.customDepthMaterial; add.push([m.parent, full]);
      const g2 = new THREE.BufferGeometry(); for (const k in g.attributes) g2.setAttribute(k, g.attributes[k]); g2.setIndex(new THREE.BufferAttribute(new Uint32Array(out), 1)); g2.boundingSphere = g.boundingSphere; m.geometry = g2; m.castShadow = false; }); for (const [p, m] of add) p.add(m);
    this.fig.lod.slice(1).forEach((x) => this.fig.remove(x)); this.fig.lod.length = 1;
  }
  /** Video ko'rsatilganda beldan yuqorisi haqiqiy tasvir, oyoqlar va poldagi soya 3D odamniki */
  setGhost(v, waist = 0) { this.clip ??= new THREE.Plane(new V(0, -1, 0), 0); this.clip.constant = waist; if (this.ghost === v) return; this.ghost = v; this.fig.traverse((m) => { if (m.isMesh) { m.material.clippingPlanes = v ? [this.clip] : null; m.material.needsUpdate = true; } }); }
  setColor(hex) { this.racket.setColor(hex); }

  /** racket: {x,y,z,nx,ny,nz,roll,bh}, bodyX/bodyZ ixtiyoriy, ball: {x,y,z}. holding: qo'lida to'p bor */
  update(dt, { racket: p, bodyX, bodyZ, ball, holding = false, crouch = 1, camera, cam = null, mood = null, swing = 0 }) {
    const s = this.side, B = this.body, j = this.j; dt = Math.min(dt, 0.05);
    const rx = p.x * s; // o'z o'ng tomoniga musbat: side=1 da +x, side=-1 da -x
    const rel = (p.x - B.x) * s; let bh = this.bh; if (p.bh !== undefined && p.bh !== null) bh = p.bh ? 1 : 0; else if (bh ? rel > 0.16 : rel < -0.02) bh = bh ? 0 : 1; this.bh = bh; this.bhW = damp(this.bhW, bh, 14, dt);
    // tana raketkaga qulay joyda turadi: o'ng zarbada 40 sm yonda, chap zarbada ro'parada
    const gx = bodyX ?? clamp((rx - (bh ? -0.02 : 0.30) * this.k) * s, -1.5, 1.5), gz = bodyZ ?? s * clamp(p.z * s + (this.self ? 0.52 : bh ? 0.5 : 0.52), this.self ? 2.0 : 1.72, 3); const k = 1 - Math.exp(-dt * (bodyX === undefined ? 7 : 30)), ox = B.x, oz = B.z; B.x += (gx - B.x) * k; B.z += (gz - B.z) * k; if (dt > 0) { B.vx = damp(B.vx, (B.x - ox) / dt, 12, dt); B.vz = damp(B.vz, (B.z - oz) / dt, 12, dt); }
    this.pose = damp(this.pose, crouch, 4, dt); const c = this.pose; j.cho = (this.self ? 0.05 : 0.15) * c; this.reach = damp(this.reach || 0, clamp(this.handErr * 1.6, 0, 0.3), this.handErr > 0.02 ? 20 : 5, dt); j.egil = this.reach + (this.self ? 0.10 : 0.30) * c - B.vz * s * -0.02; j.yon = clamp((B.vx * s) * -0.035, -0.12, 0.12) + (bh ? 0.02 : -0.03) * c; const wantTurn = (bh ? 0.18 : -0.42) * c - clamp(rel - 0.3, -0.3, 0.5) * 0.5; j.bur = damp(j.bur, wantTurn, 9, dt);
    // raqib kamerasidan: boshi yon tomonga egilsa yoki cho'kkalasa, 3D odam ham shunday qiladi
    if (cam && cam.asp) { this.cTop = damp(this.cTop ?? cam.top, cam.top, 0.4, dt); const H = (cam.h || 0.8) + 0.34; j.yon += clamp((cam.head - cam.cx) * cam.asp * H * -1.1, -0.28, 0.28); j.cho += clamp((cam.top - this.cTop) * H, -0.05, 0.32); }
    this.fig.position.set(B.x, this.y0, B.z); this.fig.rotation.y = this.yaw0;
    const toL = (v, o = new V()) => { const x = v.x - B.x, z = v.z - B.z; return o.set(s === 1 ? -x : x, v.y - this.y0, s === 1 ? -z : z).divideScalar(this.k); }, dirL = (v) => new V(s === 1 ? -v.x : v.x, v.y, s === 1 ? -v.z : v.z);
    // raketka holati
    const C = toL(new V(p.x, p.y, p.z)), n = dirL(new V(p.nx, p.ny, p.nz)).normalize(); if (n.z < 0.2) { n.z = 0.2; n.normalize(); } const nn = this.nL ?? (this.nL = n.clone()); nn.lerp(n, 1 - Math.exp(-dt * 22)).normalize();
    // yelka taxminiy joyi, undan qo'l yo'nalishi, undan raketka qiyaligi: odam bilagi shunday ishlaydi
    const S = new V(-0.2, 1.38 - j.cho, 0.06), F = C.clone().sub(S); F.addScaledVector(nn, -F.dot(nn)); const g1 = F.clone().add(new V(-0.22, -0.06, 0)).normalize(), g2 = F.clone().multiplyScalar(0.6).add(new V(0.34, 0.02, 0)).normalize(); const w = smooth(this.bhW);
    const mk = (g, f) => { g.addScaledVector(f, -g.dot(f)).normalize(); const t = g.clone().cross(f), m = new THREE.Matrix4().makeBasis(g, f, t); return new Q().setFromRotationMatrix(m); }; const roll = clamp(p.roll || 0, -1.2, 1.2) * 0.6 * (s === 1 ? 1 : -1); const spin = new Q().setFromAxisAngle(nn, roll * s); const q1 = mk(g1, nn.clone()), q2 = mk(g2, nn.clone().negate()); const hq = q1.slerp(q2, w).premultiply(spin); this.hq ??= hq.clone(); this.hq.slerp(hq, 1 - Math.exp(-dt * 26));
    const wrist = C.clone().sub(C0.clone().applyQuaternion(this.hq)); const act = this.free ?? 0; j.ushla = 1; j.qolQ = act > 0.5 ? null : this.hq;
    // chap qo'l: muvozanat yoki to'pni kaftda ushlash
    let L; if (holding && ball) { L = toL(new V(ball.x, ball.y, ball.z)).add(new V(0, -0.045, -0.085)); j.chapQ = this.palmUp ??= new Q().setFromRotationMatrix(new THREE.Matrix4().makeBasis(new V(0, 0, 1), new V(0, 1, 0), new V(-1, 0, 0))); j.kaft = true; } else { const t = j.t; L = new V(0.34 + 0.05 * Math.sin(t * 1.7), 1.02 - j.cho * 0.6 + 0.03 * Math.sin(t * 2.1), 0.34).add(new V(0, 0, (bh ? 0.04 : 0.08))); j.chapQ = null; j.kaft = false; }
    this.L ??= L.clone(); this.L.lerp(L, 1 - Math.exp(-dt * (holding ? 16 : 8)));
    const feet = this.steps(dt, c); const lk = ball ? toL(new V(ball.x, ball.y, ball.z)) : new V(0, 1.5, 3); lk.sub(new V(0, 1.62 - j.cho, 0.15)); const yaw = Math.atan2(lk.x, Math.max(0.2, lk.z)) - j.bur * 0.8, pitch = -Math.atan2(lk.y, Math.hypot(lk.x, lk.z)) - j.egil * 0.7;
    j.update(dt, { v: 0, qara: [clamp(yaw, -1.1, 1.1), clamp(pitch, -0.6, 0.6)], qol: act > 0.5 ? null : [this.L.toArray(), wrist.toArray()], oyoqM: feet, ifoda: mood, aniq: 0 }); this.fig.u.hBosh.value.set(j.P[18], j.P[19] + 0.1, j.P[20] + 0.01); if (j.ajin) this.fig.u.hAjin.value.set(...j.ajin);
    if (camera && !this.self) { const d = Math.hypot(camera.position.x - B.x, camera.position.z - B.z); this.fig.lod.forEach((x, i) => (x.visible = i === (d < 9 && !this.low ? 0 : 1))); }
    // raketka doim kaftda: suyakdan hisoblanadi
    const hp = new V(j.P[42], j.P[43], j.P[44]), rq = new Q().fromArray(j.W, 56), u = A0.clone().applyQuaternion(rq), f = new V(0, 1, 0).applyQuaternion(rq), c1 = C0.clone().applyQuaternion(rq).add(hp), x = u.clone().cross(f.clone().negate()); const m = new THREE.Matrix4().makeBasis(x, u, f.clone().negate()); this.racket.group.quaternion.setFromRotationMatrix(m); this.racket.group.position.copy(c1); this.handErr = c1.distanceTo(C);
    this.handErr *= this.k; this.racket.group.position.multiplyScalar(this.k).applyAxisAngle(new V(0, 1, 0), this.yaw0).add(this.fig.position); this.racket.group.quaternion.premultiply(new Q().setFromAxisAngle(new V(0, 1, 0), this.yaw0)); if (this.ghost) { this.racket.group.position.set(p.x, p.y, Math.max(p.z, -1.86)); this.racket.group.rotation.set(-(p.ny || 0) * 0.6, Math.PI + (p.nx || 0) * 0.7, clamp(p.roll || 0, -1.2, 1.2) * 0.8 + (this.bh ? -0.35 : 0.35), 'YXZ'); } this.racket.update(dt);
  }
  /** Oyoqlar: vazn tushgan oyoq joyidan siljimaydi, uzoqlashsa qadam tashlanadi */
  steps(dt, c) {
    const s = this.side, B = this.body, W = 0.13 + 0.15 * c, out = []; const other = (i) => this.feet[1 - i].t >= 1;
    for (const i of [0, 1]) { const f = this.feet[i], lx = i ? -W : W, lz = i ? -0.10 * c : 0.06 * c, ix = B.x + (s === 1 ? -lx : lx) + B.vx * 0.10, iz = B.z + (s === 1 ? -lz : lz) + B.vz * 0.10; if (!f.init) { f.x = f.fx = ix; f.z = f.fz = iz; f.init = true; }
      const e = Math.hypot(ix - f.x, iz - f.z); if (f.t >= 1 && ((e > 0.13 && other(i)) || e > 0.5)) { f.t = 0; f.fx = f.x; f.fz = f.z; } let y = 0; if (f.t < 1) { f.t = Math.min(1, f.t + dt / 0.17); const k = smooth(f.t); f.x = f.fx + (ix - f.fx) * k; f.z = f.fz + (iz - f.fz) * k; y = Math.sin(Math.PI * f.t) * 0.055; if (f.t >= 1 && this.stepCb) this.stepCb([f.x, FLOOR, f.z], Math.hypot(B.vx, B.vz)); }
      const dx = f.x - B.x, dz = f.z - B.z; out.push([(s === 1 ? -dx : dx) / this.k, 0.095 + y, (s === 1 ? -dz : dz) / this.k]); } return out;
  }
  gesture(name) { this.free = 1; this.j.oyna(name, { soha: 'yuqori', halqa: false, kirish: 0.4 }); }
  stopGesture() { if (this.free) { this.free = 0; this.j.toxtat(); } }
  headPos(o = new V()) { const P = this.j.P; return o.set(P[18], P[19] + 0.09, P[20] + 0.08).multiplyScalar(this.k).applyAxisAngle(new V(0, 1, 0), this.yaw0).add(this.fig.position); }
}
