/* Haqiqiy stol tennisi fizikasi. SI birliklar: metr, sekund, radian. y=0 stol usti. Server va brauzer bitta shu faylni ishlatadi.
   Manbalar: ITTF qoidalari (to'p 40 mm, 2.7 g; stol 2.74x1.525x0.76; to'r 15.25 sm; 30 sm dan tushsa ~23 sm sakraydi). */
(function (root, f) { if (typeof module === 'object' && module.exports) module.exports = f(); else root.PingPongPhysics = f(); }(typeof self !== 'undefined' ? self : this, function () {
  'use strict';
  const C = {
    TABLE_WIDTH: 1.525, TABLE_LENGTH: 2.74, HALF_WIDTH: 0.7625, HALF_LENGTH: 1.37, TABLE_HEIGHT: 0.76, TABLE_THICKNESS: 0.03,
    NET_HEIGHT: 0.1525, NET_HALF_WIDTH: 0.915, BALL_RADIUS: 0.02, BALL_MASS: 0.0027, PADDLE_RADIUS: 0.082,
    GRAVITY: 9.81, AIR_DENSITY: 1.2, DRAG_COEFF: 0.45,
    TABLE_FRICTION: 0.25, RUBBER_FRICTION: 0.9, SUBSTEP: 1 / 480, WIN_SCORE: 11, SERVE_SWITCH_INTERVAL: 2,
    HALL: { x: 7, zBack: 7, ceil: 5.6 },
  };
  const R = C.BALL_RADIUS, G = C.GRAVITY, AREA = Math.PI * R * R;
  const KA = 0.5 * C.AIR_DENSITY * AREA / C.BALL_MASS;      // havo kuchi / massa / v^2
  const KD = KA * C.DRAG_COEFF;
  const clamp = (v, a, b) => (v < a ? a : v > b ? b : v), num = (v, d) => (Number.isFinite(v) ? v : d);
  const len3 = (x, y, z) => Math.sqrt(x * x + y * y + z * z);
  function normalize3(v) { const l = len3(v.x, v.y, v.z); return l < 1e-6 ? { x: 0, y: 0, z: -1 } : { x: v.x / l, y: v.y / l, z: v.z / l }; }
  /** O'rtacha 0, tarqoqligi 1 bo'lgan tasodif: odam xatosi shunday taqsimlanadi */
  const gauss = () => Math.sqrt(-2 * Math.log(1 - Math.random())) * Math.cos(6.28318 * Math.random());

  // ---------- To'pning parvozi va sakrashi ----------
  /** Tortishish + havo qarshiligi + Magnus (aylanish) kuchi. sx,sy,sz: rad/s */
  function fly(b, h) {
    const v = len3(b.vx, b.vy, b.vz), w = len3(b.sx, b.sy, b.sz);
    let ax = -KD * v * b.vx, ay = -G - KD * v * b.vy, az = -KD * v * b.vz;
    if (w > 1 && v > 0.1) { // ko'tarish koeffitsienti: 1/(2 + v/(r*w))
      const m = KA * v * (1 / (2 + v / (R * w))) / w; ax += m * (b.sy * b.vz - b.sz * b.vy); ay += m * (b.sz * b.vx - b.sx * b.vz); az += m * (b.sx * b.vy - b.sy * b.vx);
    }
    b.x += b.vx * h + ax * h * h / 2; b.y += b.vy * h + ay * h * h / 2; b.z += b.vz * h + az * h * h / 2;
    b.vx += ax * h; b.vy += ay * h; b.vz += az * h;
    const k = 1 - 0.12 * h; b.sx *= k; b.sy *= k; b.sz *= k;
  }
  /** Gorizontal yuzadan sakrash. Ishqalanish aylanishni tezlikka va aksincha almashtiradi (ichi bo'sh shar, I = 2/3 m r^2) */
  function bounceFlat(b, y, e, mu) {
    const vn = -b.vy, cx = b.vx + b.sz * R, cz = b.vz - b.sx * R, ct = Math.hypot(cx, cz); // tegish nuqtasining sirpanish tezligi
    const a = ct > 1e-5 ? Math.min(0.4, mu * (1 + e) * vn / ct) : 0;
    b.y = y; b.vy = e * vn; b.vx -= a * cx; b.vz -= a * cz; b.sz -= 1.5 * a * cx / R; b.sx += 1.5 * a * cz / R;
  }
  const tableE = (vn) => clamp(0.928 - 0.012 * vn, 0.72, 0.92);
  const copy = (b) => ({ x: b.x, y: b.y, z: b.z, vx: b.vx, vy: b.vy, vz: b.vz, sx: b.sx || 0, sy: b.sy || 0, sz: b.sz || 0 });
  const overTable = (b) => Math.abs(b.x) <= C.HALF_WIDTH + R * 0.4 && Math.abs(b.z) <= C.HALF_LENGTH + R * 0.4;
  /** To'pni oldindan hisoblash. stop(b,t,bounces,h) true qaytarsa to'xtaydi. net: to'r balandligi yozib boriladi */
  function simulate(b0, stop, tMax = 1.6, h = 1 / 240) {
    const b = copy(b0), out = { b, t: 0, bounces: [], netY: null };
    while (out.t < tMax) {
      const pz = b.z, py = b.y; fly(b, h); out.t += h;
      if (out.netY === null && pz * b.z <= 0 && pz !== b.z) out.netY = py + (b.y - py) * Math.abs(pz / (b.z - pz));
      if (b.y <= R && b.vy < 0 && py >= R - 0.02) { if (overTable(b)) { bounceFlat(b, R, tableE(-b.vy), C.TABLE_FRICTION); out.bounces.push({ x: b.x, z: b.z, t: out.t }); } }
      if (stop(b, out.t, out.bounces) || b.y < -0.6) break;
    }
    return out;
  }
  /** Shu nuqtadan (tx,tz) ga tushadigan boshlang'ich tezlik: haqiqiy parvoz ichida qidirib topiladi. To'rdan o'tmasa, yoyi balandlashadi */
  function solveShot(p, spin, tx, tz, speed, clear = 0.03) {
    const D = Math.hypot(tx - p.x, tz - p.z); let T = clamp(D / Math.max(2, speed), 0.16, 1.1), best = null;
    for (let k = 0; k < 9; k++) {
      let vx = (tx - p.x) / T, vz = (tz - p.z) / T, vy = (R - p.y) / T + G * T / 2, r = null;
      for (let i = 0; i < 7; i++) {
        const b = { x: p.x, y: p.y, z: p.z, vx, vy, vz, sx: spin.x, sy: spin.y, sz: spin.z }; let t = 0, ny = null; const h = Math.min(1 / 200, T / 24);
        while (t < T - 1e-9) { const s = Math.min(h, T - t), pz = b.z, py = b.y; fly(b, s); t += s; if (ny === null && pz * b.z <= 0 && pz !== b.z) ny = py + (b.y - py) * Math.abs(pz / (b.z - pz)); }
        const ex = tx - b.x, ey = R - b.y, ez = tz - b.z; r = { vx, vy, vz, T, netY: ny, err: Math.hypot(ex, ey, ez) }; if (r.err < 0.004) break; vx += ex / T * 1.1; vy += ey / T; vz += ez / T * 1.1;
      }
      best = r; if (r.netY === null || r.netY > C.NET_HEIGHT + R + clear) break; T *= 1.09;
    }
    return best;
  }
  /** Podacha: avval o'z tomoniga, keyin to'rdan oshib raqib tomoniga tushadi */
  function solveServe(p, side, tx, depth, spin, fast = 0.4) {
    let best = null, bs = 1e9; const want = -side * depth;
    for (let i = 0; i < 6; i++) for (let j = 0; j < 9; j++) {
      const z1 = side * (0.55 + i * 0.13), vz = side * (1.9 + j * 0.42 + fast * 0.4), T = (p.z - z1) / vz; if (T * side * side <= 0.03) continue;
      const vy = (R - p.y) / T + G * T / 2; if (vy > 1.2) continue; const b = { x: p.x, y: p.y, z: p.z, vx: (tx - p.x) / 0.8, vy, vz: -vz, sx: spin.x, sy: spin.y, sz: spin.z };
      const r = simulate(b, (q, t, B) => B.length >= 2, 1.4, 1 / 200); if (r.bounces.length < 2 || r.bounces[0].z * side < 0.05 || r.netY === null || r.netY < C.NET_HEIGHT + R + 0.02 || r.bounces[1].z * side > -0.08) continue;
      const s = Math.abs(r.bounces[1].z - want) + Math.max(0, r.netY - 0.27) * 1.6 + r.bounces[1].t * (0.12 + 0.3 * fast); if (s < bs) { bs = s; best = { b, r }; }
    }
    if (!best) return null; const b = best.b; // yon yo'nalishni aniq moslash
    for (let i = 0; i < 4; i++) { const r = simulate(b, (q, t, B) => B.length >= 2, 1.4, 1 / 200); if (r.bounces.length < 2) break; b.vx += (tx - r.bounces[1].x) / r.bounces[1].t; }
    const r = simulate(b, (q, t, B) => B.length >= 2, 1.4, 1 / 200); if (r.bounces.length < 2) return null; return b;
  }

  // ---------- O'yin holati ----------
  const defaultPaddle = (side) => ({ x: side * 0.3, y: 0.2, z: side * 1.5, prevX: side * 0.3, prevY: 0.2, prevZ: side * 1.5, vx: 0, vy: 0, vz: 0, nx: 0, ny: 0.1, nz: -side, roll: 0, pitch: 0.1, yaw: 0, active: true, peak: 0, bh: null, step: 0, goal: 0 });
  function createMatchState(o = {}) {
    return { winScore: o.winScore || C.WIN_SCORE, assistMode: o.assistMode || 'comfort', mode: o.mode || 'bot', botDifficulty: o.botDifficulty || 'medium', bot: o.bot || null, score: [0, 0], sets: [0, 0], server: 1, phase: 'serve_ready', pauseTimer: 0, winner: 0, lastHitter: 0, bouncesOnSide: [0, 0], serveBounceDone: false, netTouched: false, rallyCount: 0, pointReason: '', time: 0, acc: 0, hitTime: 0, ball: { x: 0, y: 0.2, z: 1.5, vx: 0, vy: 0, vz: 0, sx: 0, sy: 0, sz: 0, visible: true }, paddles: { p1: defaultPaddle(1), p2: defaultPaddle(-1) }, events: [] };
  }
  const getServerForScore = (a, b, win = 11) => { const t = a + b; if (a >= win - 1 && b >= win - 1) return t % 2 === 0 ? 1 : -1; return Math.floor(t / C.SERVE_SWITCH_INTERVAL) % 2 === 0 ? 1 : -1; };
  const pad = (s, side) => (side === 1 ? s.paddles.p1 : s.paddles.p2);
  function holdBall(s) { // to'p bo'sh qo'l kaftida, stol chizig'i orqasida (qoida)
    const p = pad(s, s.server), b = s.ball; b.x = clamp(p.x - s.server * 0.3, -0.75, 0.75); b.y = 0.2; b.z = s.server * 1.56; b.vx = b.vy = b.vz = b.sx = b.sy = b.sz = 0;
  }
  function resetBallForServe(s) { s.phase = 'serve_ready'; s.lastHitter = 0; s.bouncesOnSide = [0, 0]; s.serveBounceDone = false; s.netTouched = false; s.rallyCount = 0; s.ball.visible = true; pad(s, s.server).peak = 0; holdBall(s); }
  function awardPoint(s, w, reason) {
    if (s.phase === 'point_pause' || s.phase === 'match_over') return; s.score[w === 1 ? 0 : 1]++; s.pointReason = reason || ''; s.events.push({ type: 'point', winner: w, reason: s.pointReason, score: [...s.score] });
    const [a, b] = s.score; if ((a >= s.winScore || b >= s.winScore) && Math.abs(a - b) >= 2) { s.phase = 'match_over'; s.winner = a > b ? 1 : -1; s.sets[s.winner === 1 ? 0 : 1]++; s.events.push({ type: 'match_over', winner: s.winner, score: [a, b], sets: [...s.sets] }); }
    else { s.phase = 'point_pause'; s.pauseTimer = 2.1; s.server = getServerForScore(a, b, s.winScore); }
  }
  /** To'pni tashlash: qoida bo'yicha kamida 16 sm yuqoriga, zarba tushayotganda beriladi */
  function triggerQuickServe(s, side) { if (s.phase !== 'serve_ready' || s.server !== side) return false; s.phase = 'serve_toss'; s.ball.vy = 2.15; pad(s, side).peak = 0; s.events.push({ type: 'toss', side }); return true; }
  function strikeServe(s) {
    const side = s.server, p = pad(s, side), b = s.ball, pw = clamp(p.peak / 5, 0, 1), aim = s.serveAim; s.serveAim = null;
    const tx = aim ? aim.x : clamp(p.x * -0.35 + p.vx * 0.1 + (Math.random() - 0.5) * 0.18, -0.6, 0.6), depth = aim ? aim.depth : 0.75 + pw * 0.35;
    const spin = aim ? aim.spin : { x: -side * (30 + 80 * pw), y: clamp(p.vx * 25, -90, 90), z: 0 };
    let v = solveServe(b, side, tx, depth, spin, aim ? aim.fast : pw); if (!v) v = solveServe(b, side, tx, 0.8, { x: 0, y: 0, z: 0 }, 0.2); if (!v) v = { ...copy(b), vx: 0, vy: -1.2, vz: -side * 3 };
    b.vx = v.vx; b.vy = v.vy; b.vz = v.vz; b.sx = v.sx; b.sy = v.sy; b.sz = v.sz; s.phase = 'serve_flight'; s.lastHitter = side; s.bouncesOnSide = [0, 0]; s.serveBounceDone = false; s.netTouched = false; s.rallyCount = 1; s.hitTime = s.time; hitEvent(s, side, true, false); s.goalFor = -side;
  }
  function hitEvent(s, side, isServe, smash) { const b = s.ball; s.events.push({ type: 'hit', side, speed: len3(b.vx, b.vy, b.vz), spin: Math.round(len3(b.sx, b.sy, b.sz)), x: b.x, y: b.y, z: b.z, isServe, smash }); }

  // ---------- Raketka ----------
  function localToCanonicalPaddle(l, side) {
    const s = side === 1 ? 1 : -1, n = normalize3({ x: num(l.nx, 0) * s, y: clamp(num(l.ny, 0.1), -0.7, 0.85), z: num(l.nz, -1) * s });
    return { x: clamp(num(l.x, 0), -1.5, 1.5) * s, y: clamp(num(l.y, 0.2), -0.25, 1.1), z: clamp(num(l.z, 1.5), 0.55, 2.7) * s, vx: clamp(num(l.vx, 0) * s, -14, 14), vy: clamp(num(l.vy, 0), -12, 12), vz: clamp(num(l.vz, 0) * s, -16, 16), nx: n.x, ny: n.y, nz: n.z, roll: clamp(num(l.roll, 0), -3.2, 3.2) * s, pitch: clamp(num(l.pitch, 0), -1.6, 1.6), yaw: clamp(num(l.yaw, 0), -3.2, 3.2) * s, active: l.active !== false, bh: typeof l.bh === 'boolean' ? l.bh : null };
  }
  function applyPaddleInput(s, side, c, dt) {
    const p = pad(s, side); p.prevX = p.x; p.prevY = p.y; p.prevZ = p.z; p.x = c.x; p.y = c.y; p.z = c.z;
    if (c.vx === undefined && dt > 0.001) { p.vx = (p.x - p.prevX) / dt; p.vy = (p.y - p.prevY) / dt; p.vz = (p.z - p.prevZ) / dt; } else { p.vx = c.vx || 0; p.vy = c.vy || 0; p.vz = c.vz || 0; }
    p.nx = c.nx; p.ny = c.ny; p.nz = c.nz; p.roll = c.roll || 0; p.pitch = c.pitch || 0; p.yaw = c.yaw || 0; p.active = c.active !== false; p.bh = c.bh ?? null;
    p.peak = Math.max(p.peak * Math.exp(-(dt || 0.016) * 6), -side * p.vz);
    if (s.phase === 'serve_ready' && s.server === side && -side * p.vz > 1.1 && s.time - (s.readyAt || 0) > 0.7) triggerQuickServe(s, side); // oldinga siltash = podacha
  }
  /** Qulay rejim: to'p yaqinlashganda raketka unga biroz tortiladi (kamera xatosini yopadi). Ekrandagi raketka ham shuni ishlatadi, ko'rgan narsa va hisob bir xil */
  function assistOffset(b, p, side, on = true) {
    if (!on || b.vz * side < 0.3) return { x: 0, y: 0, z: 0 }; const dz = p.z - b.z, t = dz * side > 0 ? dz / b.vz : 0; if (t > 0.35) return { x: 0, y: 0, z: 0 };
    const px = b.x + b.vx * t, py = b.y + b.vy * t - G * t * t / 2, dx = px - p.x, dy = py - p.y, d = Math.hypot(dx, dy); if (d > 0.34 || d < 1e-4) return { x: 0, y: 0, z: 0 };
    const k = clamp(1 - t / 0.35, 0, 1), m = Math.min(d, 0.19 * k) / d; return { x: dx * m, y: dy * m, z: 0 };
  }
  /** Qulay rejim: qisqa to'pga odam o'zi qadam tashlab boradi. Raketka qancha oldinga siljishini hisoblaydi */
  function stepGoal(s, side) {
    const p = pad(s, side); p.goal = 0; if (s.assistMode !== 'comfort' || (side === -1 && s.mode === 'bot')) return; let best = null, own = side === 1 ? s.bouncesOnSide[0] : s.bouncesOnSide[1], y0 = -1;
    simulate(s.ball, (b, t, B) => { const n = own + B.filter((q) => q.z * side > 0).length; if (n >= 2) return true; if (n < 1) return b.z * side > 3; const z = b.z * side; if (z >= p.z * side) { best = 0; return true; } if (b.y > 0.07 && z > 0.45) { best = z - p.z * side; y0 = b.y; } return false; }, 1.6, 1 / 120);
    if (best) p.goal = Math.max(best, -1.1) * side;
  }
  function collide(s, side, f0, f1) { // f0..f1: bu qadam ichida raketka yo'lining qaysi qismi
    if (s.phase !== 'rally' || s.lastHitter === side) return false; const b = s.ball, p = pad(s, side); if (b.z * side < 0.3 || b.vz * side < -0.4) return false;
    if ((side === 1 ? s.bouncesOnSide[0] : s.bouncesOnSide[1]) < 1) return false; // sakrashdan oldin urish mumkin emas
    const comfort = s.assistMode === 'comfort', k = f1, cx = p.prevX + (p.x - p.prevX) * k, cy = p.prevY + (p.y - p.prevY) * k, cz = p.prevZ + (p.z - p.prevZ) * k + (p.step || 0), a = comfort ? assistOffset(b, { x: cx, y: cy, z: cz }, side) : { x: 0, y: 0 };
    const rx = b.x - cx - a.x, ry = b.y - cy - a.y, rz = (b.z - cz) * side, rad = C.PADDLE_RADIUS + R * 0.6 + (comfort ? 0.035 : 0.004);
    const now = rz; const was = p.gap === undefined || p.gapT !== s.hitTime ? now : p.gap; p.gap = now; p.gapT = s.hitTime;
    const thick = comfort ? 0.05 : R + 0.008, cross = Math.abs(now) < thick || (was < 0 && now >= 0) || (was > 0 && now <= 0); if (!cross || Math.hypot(rx, ry) > rad) return false;
    const fwd = clamp(Math.max(-side * p.vz, p.peak * 0.75), -2, 11), up = clamp(p.vy, -6, 6), lat = clamp(p.vx, -7, 7), off = Math.hypot(rx, ry) / rad, inV = len3(b.vx, b.vy, b.vz);
    if (comfort) { // odam niyatini oladi, keyin haqiqiy parvoz qonunlari bilan to'pni yuboradi
      const topspin = clamp(up * 26 + Math.max(0, fwd) * 13, -110, 230), speed = clamp(3.4 + Math.max(0, fwd) * 0.95 + inV * 0.16, 3.2, 13), wild = 0.05 + off * 0.07 + Math.max(0, fwd - 4.5) * 0.045 + Math.max(0, inV - 7) * 0.012;
      const tx = clamp(p.nx * 1.25 + lat * 0.13 + (b.x - cx) * 0.8 - b.x * 0.12, -0.66, 0.66) + gauss() * wild, tz = -side * (clamp(0.72 + Math.max(0, fwd) * 0.075, 0.6, 1.14) + gauss() * wild), spin = { x: -side * topspin, y: clamp(lat * 14, -90, 90), z: 0 };
      const v = solveShot(b, spin, tx, tz, speed, 0.03 - Math.abs(gauss()) * 0.018 - Math.max(0, fwd - 5) * 0.008); Object.assign(b, { vx: v.vx, vy: v.vy, vz: v.vz, sx: spin.x, sy: spin.y, sz: 0 });
    } else rubber(b, normalize3({ x: p.nx, y: p.ny, z: p.nz }), p, side);
    accept(s, side, fwd > 4.2); return true;
  }
  /** Rezina bilan sof fizik to'qnashuv: normal bo'ylab prujina, sirt bo'ylab ushlab aylantirish */
  function rubber(b, n, p, side) {
    if (n.z * side > 0) n = { x: -n.x, y: -n.y, z: -n.z }; const ux = b.vx - p.vx, uy = b.vy - p.vy, uz = b.vz - p.vz, un = ux * n.x + uy * n.y + uz * n.z; if (un >= 0) { b.vz = -side * Math.max(1.5, Math.abs(b.vz)); return; } const e = clamp(0.86 - 0.02 * -un, 0.55, 0.86);
    // tegish nuqtasi r*(-n): nisbiy urinma tezlik
    const qx = -R * n.x, qy = -R * n.y, qz = -R * n.z; let tx = ux - un * n.x + (b.sy * qz - b.sz * qy), ty = uy - un * n.y + (b.sz * qx - b.sx * qz), tz = uz - un * n.z + (b.sx * qy - b.sy * qx); const t = len3(tx, ty, tz), k = t > 1e-5 ? Math.min(0.58, C.RUBBER_FRICTION * (1 + e) * -un / t) : 0;
    const jx = -k * tx, jy = -k * ty, jz = -k * tz; b.vx += -(1 + e) * un * n.x + jx; b.vy += -(1 + e) * un * n.y + jy; b.vz += -(1 + e) * un * n.z + jz; const q = 1.5 / (R * R); b.sx += q * (qy * jz - qz * jy); b.sy += q * (qz * jx - qx * jz); b.sz += q * (qx * jy - qy * jx);
  }
  function accept(s, side, smash) { s.lastHitter = side; s.bouncesOnSide = [0, 0]; s.rallyCount++; s.hitTime = s.time; s.netTouched = false; pad(s, side).peak *= 0.3; pad(s, side).goal = 0; hitEvent(s, side, false, smash); s.goalFor = -side; }

  // ---------- Bir qadam ----------
  function world(s, h) { // to'p, to'r, stol, pol, devor
    const b = s.ball, px = b.x, py = b.y, pz = b.z, live = s.phase === 'rally' || s.phase === 'serve_flight'; fly(b, h);
    if (pz * b.z <= 0 && pz !== b.z) { const k = Math.abs(pz / (b.z - pz)), nx = px + (b.x - px) * k, ny = py + (b.y - py) * k;
      if (Math.abs(nx) <= C.NET_HALF_WIDTH && ny > -0.02 && ny <= C.NET_HEIGHT + R * 0.8) { const v = len3(b.vx, b.vy, b.vz); s.netTouched = true;
        if (ny >= C.NET_HEIGHT - R * 0.75) { const d = (ny - C.NET_HEIGHT) / R; b.vy = Math.abs(b.vy) * 0.25 + 0.35 + d * 0.35 + v * 0.05; b.vz *= 0.5 + 0.35 * clamp(d + 0.4, 0, 1); b.vx *= 0.8; b.sx *= 0.5; s.events.push({ type: 'net', x: nx, y: ny, z: 0, speed: v, clipped: true }); }
        else { b.z = (pz > 0 ? 1 : -1) * (R + 0.004); b.vz *= -0.12; b.vx *= 0.25; b.vy *= 0.3; b.sx *= 0.3; b.sy *= 0.3; s.events.push({ type: 'net', x: nx, y: ny, z: 0, speed: v, clipped: false }); } } }
    if (overTable(b) && b.y <= R && b.vy < 0 && py > -0.015) { const v = -b.vy; if (v < 0.12) { b.y = R; b.vy = 0; b.vx *= 1 - 0.6 * h; b.vz *= 1 - 0.6 * h; } else { bounceFlat(b, R, tableE(v), C.TABLE_FRICTION); const side = b.z >= 0 ? 1 : -1; s.events.push({ type: 'bounce', side, x: b.x, y: 0.002, z: b.z, speed: v }); if (live) judge(s, side); } }
    else if (overTable(b) && b.y > -C.TABLE_THICKNESS - R && b.y < 0 && py <= -C.TABLE_THICKNESS && b.vy > 0) { b.vy *= -0.6; }
    else if (b.y < 0 && b.y > -C.TABLE_THICKNESS - R && Math.abs(b.x) < C.HALF_WIDTH + R && Math.abs(b.z) < C.HALF_LENGTH + R) { // stol yon qirrasi
      if (Math.abs(pz) >= C.HALF_LENGTH + R * 0.4) { b.z = Math.sign(pz) * (C.HALF_LENGTH + R); b.vz *= -0.6; } else if (Math.abs(px) >= C.HALF_WIDTH + R * 0.4) { b.x = Math.sign(px) * (C.HALF_WIDTH + R); b.vx *= -0.6; } }
    const fl = -C.TABLE_HEIGHT + R; if (b.y <= fl && b.vy < 0) { const v = -b.vy; if (live) out(s); if (v < 0.25) { b.y = fl; b.vy = 0; b.vx *= 1 - 0.9 * h; b.vz *= 1 - 0.9 * h; } else { bounceFlat(b, fl, 0.76, 0.35); s.events.push({ type: 'floor', x: b.x, y: -C.TABLE_HEIGHT, z: b.z, speed: v }); } }
    const H = C.HALL; if (Math.abs(b.x) > H.x) { b.x = Math.sign(b.x) * H.x; b.vx *= -0.5; } if (Math.abs(b.z) > H.zBack) { b.z = Math.sign(b.z) * H.zBack; b.vz *= -0.5; } if (b.y > H.ceil) { b.y = H.ceil; b.vy = -Math.abs(b.vy) * 0.5; }
    if (live && Math.abs(b.z) > 4.6) out(s);
  }
  function judge(s, side) {
    if (s.phase === 'serve_flight') { if (!s.serveBounceDone) { if (side === s.server) { s.serveBounceDone = true; s.netTouched = false; } else awardPoint(s, -s.server, "Podacha o'z tomoniga tushmadi"); return; }
      if (side === s.server) return awardPoint(s, -s.server, "Podacha to'rdan o'tmadi"); if (s.netTouched) { s.phase = 'point_pause'; s.pauseTimer = 1.4; s.events.push({ type: 'let' }); return; } s.phase = 'rally'; s.bouncesOnSide = side === 1 ? [1, 0] : [0, 1]; return; }
    if (side === s.lastHitter) return awardPoint(s, -side, "To'p o'z tomoniga tushdi"); const i = side === 1 ? 0 : 1; if (++s.bouncesOnSide[i] >= 2) awardPoint(s, -side, 'Ikki marta sakradi');
  }
  function out(s) { if (s.phase === 'serve_flight') return awardPoint(s, -s.server, s.serveBounceDone ? 'Podacha tashqariga ketdi' : 'Podacha stolga tushmadi'); const o = -s.lastHitter, n = o === 1 ? s.bouncesOnSide[0] : s.bouncesOnSide[1]; if (n >= 1) awardPoint(s, s.lastHitter, 'Ajoyib zarba!'); else awardPoint(s, o, s.netTouched ? "To'rga tegdi" : 'Stoldan tashqariga ketdi'); }

  function stepPhysics(s, dt) {
    s.events = []; const d = clamp(num(dt, 0.016), 0, 0.1); s.acc += d; const h = C.SUBSTEP, n = Math.floor(s.acc / h); s.acc -= n * h;
    if (s.mode === 'bot' && s.bot) s.bot.update(s, d, API);
    for (let i = 0; i < n; i++) { s.time += h; const ph = s.phase, b = s.ball;
      if (ph === 'serve_ready') { holdBall(s); continue; }
      if (ph === 'serve_toss') { b.vy -= G * h; b.y += b.vy * h; if (b.vy < 0 && b.y <= 0.27) strikeServe(s); continue; }
      if (ph === 'point_pause') { s.pauseTimer -= h; if (s.pauseTimer <= 0) { resetBallForServe(s); s.readyAt = s.time; continue; } }
      for (const q of [1, -1]) { const p = pad(s, q); p.step = (p.step || 0) + ((p.goal || 0) - (p.step || 0)) * Math.min(1, h * 11); if (ph !== 'rally' && ph !== 'serve_flight') p.goal = 0; }
      if (s.goalFor) { stepGoal(s, s.goalFor); s.goalFor = 0; }
      world(s, h); if (s.phase === 'rally') { collide(s, 1, i / n, (i + 1) / n); if (s.mode === 'bot' && s.bot) s.bot.tick(s, API); else collide(s, -1, i / n, (i + 1) / n); }
    }
    for (const p of [s.paddles.p1, s.paddles.p2]) { p.prevX = p.x; p.prevY = p.y; p.prevZ = p.z; }
    return s;
  }
  const API = { CONSTANTS: C, clamp, gauss, fly, bounceFlat, tableE, simulate, solveShot, solveServe, rubber, accept, createMatchState, resetBallForServe, triggerQuickServe, localToCanonicalPaddle, applyPaddleInput, assistOffset, stepPhysics, getServerForScore };
  return API;
}));
