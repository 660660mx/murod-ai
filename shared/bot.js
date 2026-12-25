/* Oflayn AI raqib. Internet, kalit, model fayli kerak emas. Uch qismi bor:
   1) KO'Z: to'pni kechikib va biroz xato ko'radi (odamdagi 0.2 s reaksiya);
   2) TANA: cheklangan tezlik va tezlanish bilan yuradi, qo'li yetmasa ura olmaydi;
   3) MIYA: o'yinchining odatlarini sanab boradi, qayerga urishini oldindan taxmin qiladi, zaif tomonini topadi va hisobga qarab kuchini moslaydi. */
(function (root, f) { if (typeof module === 'object' && module.exports) module.exports = f(); else root.PingPongBot = f(); }(typeof self !== 'undefined' ? self : this, function () {
  'use strict';
  const clamp = (v, a, b) => (v < a ? a : v > b ? b : v), lerp = (a, b, t) => a + (b - a) * t, smooth = (t) => (t = clamp(t, 0, 1), t * t * (3 - 2 * t));
  const LEVEL = { easy: { react: 0.36, speed: 1.7, see: 0.055, aim: 0.66, power: 3.7, spin: 25, reach: 0.72 }, medium: { react: 0.25, speed: 2.6, see: 0.030, aim: 0.27, power: 5.4, spin: 100, reach: 0.82 }, hard: { react: 0.18, speed: 3.7, see: 0.014, aim: 0.15, power: 8.6, spin: 180, reach: 0.88 } };
  const zone = (x) => (x < -0.25 ? 0 : x > 0.25 ? 2 : 1);

  /** O'yinchi haqida bilganlari. Saqlanadi va keyingi o'yinda davom etadi */
  class Mind {
    constructor(d) { this.go = d && d.go || [0, 1, 2].map(() => [1, 1, 1]); this.miss = d && d.miss || [1, 1, 1]; this.tried = d && d.tried || [3, 3, 3]; this.level = d && Number.isFinite(d.level) ? d.level : 0; this.n = d && d.n || 0; }
    /** o'yinchi "from" zonasidan "to" zonasiga urdi. Yangi kuzatuv og'irroq: odam uslubini o'zgartiradi */
    saw(from, to) { const r = this.go[from]; for (let i = 0; i < 3; i++) r[i] *= 0.94; r[to] += 1; this.n++; }
    guess(from) { const r = this.go[from], s = r[0] + r[1] + r[2]; return { x: (r[2] - r[0]) / s * 0.48, sure: clamp((Math.max(...r) / s - 0.34) / 0.5, 0, 1) }; }
    result(z, missed) { this.tried[z] = this.tried[z] * 0.96 + 1; this.miss[z] = this.miss[z] * 0.96 + (missed ? 1 : 0); }
    /** Eng ko'p xato qiladigan zona tomon nishon, lekin har doim emas, aks holda o'yinchi buni sezadi */
    target() { const w = [0, 1, 2].map((i) => Math.pow(this.miss[i] / this.tried[i] + 0.08, 1.3)), s = w[0] + w[1] + w[2]; let r = Math.random() * s; for (let i = 0; i < 3; i++) if ((r -= w[i]) <= 0) return i; return 1; }
    data() { return { go: this.go, miss: this.miss, tried: this.tried, level: this.level, n: this.n }; }
  }

  class Bot {
    constructor({ difficulty = 'medium', mind = null } = {}) { this.base = LEVEL[difficulty] || LEVEL.medium; this.mind = new Mind(mind); this.body = { x: 0.25, z: -2.0, vx: 0, vz: 0 }; this.plan = null; this.seen = -1; this.wait = 1; this.stroke = null; this.t = 0; this.cur = { x: -0.05, y: 0.18, z: -1.6 }; this.expect = 0; this.lastTarget = 1; this.mood = { tabassum: 0, gam: 0, hayrat: 0 }; this.bh = false; this.tiredness = 0; }
    get cfg() { const b = this.base, k = clamp(this.mind.level, -2, 1), q = 1 + this.tiredness * 0.25; return { react: b.react * (1 - 0.18 * k) * q, speed: b.speed * (1 + 0.18 * k) / q, see: b.see * (1 - 0.4 * k), aim: b.aim * (1 - 0.5 * k) * q, power: b.power * (1 + 0.22 * k), spin: b.spin * (1 + 0.2 * k), reach: b.reach }; }

    update(s, dt, P) {
      if (dt <= 0) return; this.t += dt; const c = this.cfg, b = s.ball, p = s.paddles.p2, B = this.body; for (const k in this.mood) this.mood[k] *= Math.exp(-dt / 1.6);
      if (s.phase !== this.phase) { if (s.phase === 'serve_ready') { this.wait = 1.1 + Math.random() * 0.9; this.plan = this.stroke = null; } if (s.phase === 'point_pause' || s.phase === 'match_over') this.learnPoint(s); this.phase = s.phase; }
      this.tiredness = clamp(this.tiredness + (s.phase === 'rally' ? Math.hypot(B.vx, B.vz) * dt * 0.004 : -dt * 0.012), 0, 1);
      let gx = this.expect * 0.45 + 0.27, gz = -2.02, hand = null, blend = 9; // raketka o'ng qo'lda: raqib +z ga qaraydi, uning o'ngi -x
      if (s.phase === 'serve_ready' && s.server === -1) { gx = 0.42; gz = -1.98; hand = { x: B.x - 0.42, y: 0.24, z: -1.72 }; if ((this.wait -= dt) <= 0) { const z = this.mind.target(), top = Math.random() < 0.5; this.lastTarget = z; s.serveAim = { x: [-0.45, 0, 0.45][z] + P.gauss() * 0.07, depth: 0.55 + Math.random() * 0.55, spin: { x: (top ? 1 : -0.55) * c.spin * (0.4 + Math.random() * 0.6), y: P.gauss() * c.spin * 0.4, z: 0 }, fast: Math.random() * c.power / 9 }; P.triggerQuickServe(s, -1); } }
      else if (s.phase === 'serve_toss' && s.server === -1) { gx = 0.42; gz = -1.95; const T = (b.vy + Math.sqrt(Math.max(0, b.vy * b.vy + 19.62 * (b.y - 0.27)))) / 9.81, k = smooth(1 - T / 0.32); hand = { x: lerp(B.x - 0.5, b.x, k), y: lerp(0.34, b.y - 0.01, k), z: lerp(-1.98, b.z - 0.03, k) }; blend = 40; this.followUntil = this.t + 0.22; }
      if ((s.phase === 'rally' || s.phase === 'serve_flight') && s.lastHitter === 1) {
        if (this.seen !== s.hitTime) { this.seen = s.hitTime; this.reactAt = s.time + c.react * (0.85 + Math.random() * 0.35) * (1 - 0.3 * this.mind.guess(zone(b.x)).sure); this.plan = null; this.from = zone(b.x); }
        const q = this.plan, left = q ? q.t - s.time : 9;
        if (s.time >= this.reactAt && (!q || (left > 0.14 && s.time > q.again))) this.think(s, c, P);
        else if (q && left > 0.004) { const r = P.simulate(b, (w, t) => t >= left, left + 0.02, 1 / 480).b, k = left < 0.14 ? 0.35 : 0; q.x += (r.x - q.x) * k; q.y += (r.y - q.y) * k; q.z += (r.z - q.z) * k; } // oxirgi lahzada qo'l to'pga moslanadi
      } else if (s.lastHitter === -1 && this.seen !== -2 && (s.phase === 'rally' || s.phase === 'serve_flight')) { this.seen = -2; const r = P.simulate(b, (q, t, bn) => bn.some((w) => w.z > 0) && q.z > 1.45, 1.6); this.expect = this.mind.guess(zone(r.b.x)).x; this.plan = null; }
      const L = this.plan;
      if (L) { gx = L.body.x; gz = L.body.z; const left = L.t - s.time; // zarba: orqaga, oldinga, davomi
        const w = smooth((0.42 - left) / 0.24), f = clamp(1 - left / 0.13, 0, 1), back = 0.30 * L.pow + 0.10; if (left > -0.02) { const k = f * f; hand = { x: L.x + (L.bh ? 0.10 : -0.16) * w * (1 - k), y: L.y - (0.10 + 0.1 * L.pow) * w * (1 - k), z: L.z - back * w * (1 - k) }; blend = left < 0.13 ? 60 : 16; } }
      if (this.t < (this.followUntil || 0) && this.hitP) { const k = 1 - (this.followUntil - this.t) / 0.28; hand = { x: this.hitP.x + (this.bh ? -0.14 : 0.2) * k, y: this.hitP.y + 0.24 * k, z: this.hitP.z + 0.26 * Math.sin(k * 1.9) }; blend = 30; }
      // tana: tezlanish 9 m/s^2 gacha, joyiga silliq to'xtaydi
      const ax = clamp((gx - B.x) * 60 - B.vx * 13, -9.5, 9.5), az = clamp((gz - B.z) * 50 - B.vz * 12, -8, 8); B.vx += ax * dt; B.vz += az * dt; const v = Math.hypot(B.vx, B.vz); if (v > c.speed) { B.vx *= c.speed / v; B.vz *= c.speed / v; } B.x = clamp(B.x + B.vx * dt, -1.5, 1.8); B.z = clamp(B.z + B.vz * dt, -3.3, -1.7);
      if (!hand) hand = { x: B.x - 0.26 + 0.012 * Math.sin(this.t * 2.3), y: 0.17 + 0.012 * Math.sin(this.t * 3.1), z: B.z + 0.46 };
      const sx = B.x - 0.18, dx = hand.x - sx, dy = hand.y - 0.55, dz = hand.z - B.z, d = Math.hypot(dx, dy, dz), m = c.reach + 0.12; if (d > m) { hand.x = sx + dx * m / d; hand.y = 0.55 + dy * m / d; hand.z = B.z + dz * m / d; } // qo'l uzunligi
      const k = 1 - Math.exp(-dt * blend), H = this.cur; p.prevX = H.x; p.prevY = H.y; p.prevZ = H.z; H.x += (hand.x - H.x) * k; H.y += (hand.y - H.y) * k; H.z += (hand.z - H.z) * k;
      p.x = H.x; p.y = H.y; p.z = H.z; p.vx = (p.x - p.prevX) / dt; p.vy = (p.y - p.prevY) / dt; p.vz = (p.z - p.prevZ) / dt; if (!L && this.t >= (this.followUntil || 0)) this.bh = false; p.bh = this.bh; const f = L ? L.face : { x: 0, y: 0.1 }; p.nx = f.x; p.ny = f.y; p.nz = 1; p.yaw = Math.atan2(f.x, 1); p.pitch = f.y; p.roll = 0; p.bodyX = B.x; p.bodyZ = B.z;
    }
    /** To'p qayerga kelishini o'z ko'zi bilan (xatosi bor) hisoblaydi va qayerda turib urishni tanlaydi */
    think(s, c, P) {
      const b = s.ball, B = this.body; let best = null, bs = 1e9; const left0 = this.plan ? Math.max(0.05, this.plan.t - s.time) : 0.5, e = c.see * clamp(left0 / 0.5, 0.25, 1); const q = { ...b, vx: b.vx + P.gauss() * e * 2, vy: b.vy + P.gauss() * e, vz: b.vz * (1 + P.gauss() * e * 0.6) }; let ok = false;
      P.simulate(q, (w, t, bn) => { const n = bn.filter((r) => r.z < 0).length + s.bouncesOnSide[1]; if (n >= 2) return true; if (n < 1 || w.z > -1.0) return w.z < -3.4; ok = true; // sakrab bo'lgan, chegaraga yaqin
        const over = w.z > -1.38 && w.y < 0.06; if (w.y < -0.2 || over) return false; const bh = w.x > B.x + 0.02, bx = w.x + (bh ? -0.02 : 0.42), bz = clamp(w.z - 0.52, -3.2, -1.75), need = Math.max(0, Math.hypot(bx - B.x, bz - B.z) - 0.25) / c.speed; let r = Math.abs(w.y - 0.2) * 1.2 + Math.max(0, need + 0.1 - t) * 6 + Math.abs(w.vy) * 0.08 + Math.abs(w.z + 1.6) * 0.35 + Math.max(0, Math.hypot(w.x - bx + 0.18, w.y - 0.55, w.z - bz) - c.reach) * 8; if (this.plan) r = Math.abs(t - (this.plan.t - s.time)) + Math.abs(w.y - this.plan.y) * 0.3; if (r < bs) { bs = r; best = { x: w.x, y: w.y, z: w.z, t: s.time + t, bh, body: { x: bx, z: bz } }; } return w.z < -3.4; }, 1.5);
      if (!best) { this.plan = null; return; } const old = this.plan; if (old) best.bh = old.bh; this.bh = best.bh;
      const stretch = clamp(Math.hypot(best.body.x - B.x, best.body.z - B.z) - c.speed * (best.t - s.time), 0, 0.6); best.pow = old ? old.pow : clamp(0.35 + Math.random() * 0.65 - stretch * 1.2, 0.15, 1) * (best.y > 0.24 ? 1 : 0.75); best.stretch = stretch; best.zone = old ? old.zone : this.mind.target(); best.again = s.time + 0.07; best.face = { x: clamp(([-0.45, 0, 0.45][best.zone] - best.x) * 0.22, -0.4, 0.4), y: best.y < 0.1 ? 0.25 : 0.02 }; this.plan = best;
    }
    /** Har mayda qadamda: zarba lahzasi keldimi va qo'l yetdimi */
    tick(s, P) { const L = this.plan; if (!L || s.lastHitter !== 1 || s.time < L.t) return; const b = s.ball, H = this.cur, d = Math.hypot(H.x - b.x, H.y - b.y, H.z - b.z); if (s.bouncesOnSide[1] !== 1 || d > 0.17) { this.plan = null; this.reactAt = s.time + 9; return; } H.x = b.x; H.y = b.y; H.z = b.z - 0.025; this.strike(s, P); }
    /** Raketka to'pga tegdi. To'p tezligi, cho'zilish va charchoq xatoni oshiradi: xato to'rga yoki tashqariga olib boradi */
    strike(s, P) {
      const L = this.plan, b = s.ball, c = this.cfg, inV = Math.hypot(b.vx, b.vy, b.vz), inS = Math.hypot(b.sx, b.sy, b.sz); this.hitP = { x: b.x, y: b.y, z: b.z }; this.followUntil = this.t + 0.28; const e = c.aim * (0.55 + inV * 0.05 + inS * 0.0016 + L.stretch * 2.2 + L.pow * 0.25 + Math.min(0.5, s.rallyCount * 0.012)) * (Math.random() < 0.06 ? 1.8 : 1);
      const sp = 3.5 + (c.power - 3.5) * L.pow * clamp(b.y / 0.2, 0.6, 1.2), top = (b.y < 0.08 && Math.random() < 0.6 ? -0.45 : 0.35 + L.pow * 0.65) * c.spin, spin = { x: top, y: P.gauss() * c.spin * 0.18, z: 0 }; const tx = clamp([-0.45, 0, 0.45][L.zone] + P.gauss() * e, -0.95, 0.95), tz = 0.92 + (L.pow - 0.4) * 0.22 + P.gauss() * e * 1.25;
      const v = P.solveShot(b, spin, tx, Math.max(0.12, tz), sp, 0.035 - Math.abs(P.gauss()) * e * 0.42); Object.assign(b, { vx: v.vx, vy: v.vy, vz: v.vz, sx: spin.x, sy: spin.y, sz: 0 }); this.lastTarget = L.zone; this.plan = null; P.accept(s, -1, sp > 7.2); return true;
    }
    learnPoint(s) { const won = s.score[1] > (this.sc ? this.sc[1] : 0), lost = s.score[0] > (this.sc ? this.sc[0] : 0); this.sc = [...s.score]; if (!won && !lost) return; this.mind.result(this.lastTarget, won); if (won) { this.mood.tabassum = 0.7; } else { this.mood[s.rallyCount > 5 ? 'hayrat' : 'gam'] = 0.6; } // qiziqarli o'yin: farq katta bo'lsa o'zini moslaydi
      const d = s.score[0] - s.score[1]; this.mind.level = clamp(this.mind.level * 0.97 + clamp(d, -4, 4) * 0.035, -2, 1); }
    /** O'yinchi zarbasi raqib tomoniga tushganda chaqiriladi: odatni o'rganish */
    bounced(x) { if (this.from !== undefined && this.from !== null) { this.mind.saw(this.from, zone(x)); this.from = null; } }
  }
  return { Bot, Mind, LEVEL };
}));
