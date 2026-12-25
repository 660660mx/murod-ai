'use strict';

const http = require('http');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const zlib = require('zlib');
const { WebSocketServer } = require('ws');
const Physics = require('./shared/physics');
const { Store } = require('./server-lib/store');
const { Social } = require('./server-lib/social');
const Catalog = require('./shared/catalog');

const PORT = Number(process.env.PORT) || 3456;
const PUBLIC_DIR = path.join(__dirname, 'public');
const SHARED_DIR = path.join(__dirname, 'shared');

const MIME_TYPES = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'application/javascript; charset=utf-8',
  '.mjs': 'application/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.wasm': 'application/wasm',
  '.task': 'application/octet-stream',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.woff2': 'font/woff2',
  '.webp': 'image/webp',
  '.mp3': 'audio/mpeg',
  '.glb': 'model/gltf-binary',
  '.bin': 'application/octet-stream',
  '.txt': 'text/plain; charset=utf-8',
  '.jpg': 'image/jpeg',
  '.ico': 'image/x-icon',
};

const clients = new Map(); // id -> clientObj
const invites = new Map(); // inviteId -> { id, fromId, toId, winScore, assistMode, createdAt, timer }
const rooms = new Map();   // roomId -> roomObj
const codeToRoom = new Map(); // shortCode -> roomId
const matchQueue = [];     // array of clientIds
const store = new Store();
const social = new Social(store, {
  send: (c, o) => safeSend(c.ws, o),
  startMatch: (a, b, o) => createOnlineRoom(a, b, o),
  onlineChanged: () => lobbySoon(),
});
let lobbyTimer = null;
function lobbySoon() {
  if (!lobbyTimer) lobbyTimer = setTimeout(() => { lobbyTimer = null; broadcastLobby(); }, 150);
}

function makeId(len = 8) {
  return crypto.randomBytes(len).toString('hex').slice(0, len);
}

function makeRoomCode() {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let code = '';
  for (let i = 0; i < 6; i++) {
    code += chars[crypto.randomInt(chars.length)];
  }
  return codeToRoom.has(code) ? makeRoomCode() : code;
}

function safeSend(ws, obj) {
  if (ws && ws.readyState === 1) {
    ws.send(JSON.stringify(obj));
  }
}

function sanitizeName(name) {
  const cleaned = String(name || '').trim().replace(/[<>]/g, '').slice(0, 22);
  return cleaned || `O'yinchi-${Math.floor(100 + Math.random() * 900)}`;
}

const cleanScore = (n) => ([5, 7, 11, 15, 21].includes(Number(n)) ? Number(n) : 11);

function round3(n) {
  return Math.round(n * 1000) / 1000;
}

function serializePaddle(p) {
  return {
    x: round3(p.x),
    y: round3(p.y),
    z: round3(p.z),
    vx: round3(p.vx),
    vy: round3(p.vy),
    vz: round3(p.vz),
    nx: round3(p.nx),
    ny: round3(p.ny),
    nz: round3(p.nz),
    roll: round3(p.roll),
    pitch: round3(p.pitch),
    yaw: round3(p.yaw),
    step: round3(p.step || 0),
    bh: p.bh ?? null,
    active: p.active,
  };
}

function serializePlayerSummary(c) {
  const a = c.acc;
  return {
    acc: a ? a.id : null,
    user: a ? a.user : null,
    avatar: a ? a.avatar : 0,
    frame: a ? a.wear.frame : null,
    badge: a ? a.badge : null,
    rating: a ? a.rating : null,
    level: a ? Catalog.level(a.xp) : 1,
    id: c.id,
    name: c.name,
    avatarColor: c.avatarColor,
    paddleColor: c.paddleColor,
    status: c.status, // 'idle' | 'searching' | 'in_match' | 'waiting_room'
    wins: c.wins,
    matches: c.matches,
    ping: c.ping,
    controlMode: c.controlMode || 'camera',
  };
}

/** Hamma ko'radigan, raqib kutayotgan o'yinlar */
function openRooms() {
  const out = [];
  for (const r of rooms.values()) {
    const h = !r.p2Id && !r.private && clients.get(r.p1Id);
    if (h && !h.offline) out.push({ id: r.id, host: serializePlayerSummary(h), winScore: r.state.winScore, assistMode: r.state.assistMode, fee: r.fee });
  }
  return out.slice(0, 60);
}

/** Kirish narxi ikkala tomondan boshlanishda olinadi, g'olib hammasini oladi */
function takeFee(room, c1, c2) {
  if (!room.fee) return true;
  if (!c1.acc || !c2.acc || c1.acc.coins < room.fee || c2.acc.coins < room.fee) return false;
  for (const c of [c1, c2]) { c.acc.coins -= room.fee; social.push(c.acc); }
  return true;
}

function finishMatch(room, winner, forfeit = false) {
  if (room.statsRecorded || !room.p2Id) return;
  room.statsRecorded = true;
  const p1 = clients.get(room.p1Id), p2 = clients.get(room.p2Id);
  for (const [c, side] of [[p1, 1], [p2, -1]]) if (c) { c.matches += 1; if (winner === side) c.wins += 1; }
  social.result(room, winner, { p1, p2, forfeit, played: room.state.score[0] + room.state.score[1] });
  for (const c of [p1, p2]) if (c) safeSend(c.ws, { type: 'match_result', won: (c.side === winner), forfeit, delta: room.delta || 0, tour: !!room.tour });
  if (room.tour && !forfeit) setTimeout(() => cleanupRoom(room.id, 'tour_next'), 6000);
  lobbySoon();
}

function broadcastLobby() {
  const players = [];
  for (const c of clients.values()) {
    if (c.registered) {
      players.push(serializePlayerSummary(c));
    }
  }
  // Sort: idle/searching first, then wins desc
  players.sort((a, b) => {
    const order = { searching: 0, idle: 1, waiting_room: 2, in_match: 3 };
    const oa = order[a.status] ?? 4;
    const ob = order[b.status] ?? 4;
    if (oa !== ob) return oa - ob;
    return b.wins - a.wins;
  });

  const payload = JSON.stringify({
    type: 'lobby_state',
    players,
    onlineCount: players.length,
    rooms: openRooms(),
    activeMatches: rooms.size,
  });

  for (const c of clients.values()) {
    if (c.registered && c.ws.readyState === 1) {
      c.ws.send(payload);
    }
  }
}

function removeFromQueue(clientId) {
  const idx = matchQueue.indexOf(clientId);
  if (idx !== -1) matchQueue.splice(idx, 1);
}

function cancelInvitesForClient(clientId, reason = 'cancelled') {
  for (const [invId, inv] of invites.entries()) {
    if (inv.fromId === clientId || inv.toId === clientId) {
      clearTimeout(inv.timer);
      invites.delete(invId);
      const otherId = inv.fromId === clientId ? inv.toId : inv.fromId;
      const other = clients.get(otherId);
      if (other) {
        safeSend(other.ws, {
          type: 'invite_resolved',
          inviteId: invId,
          status: reason,
        });
      }
    }
  }
}

function createOnlineRoom(p1Client, p2Client, options = {}) {
  const roomId = makeId(10);
  const winScore = cleanScore(options.winScore);
  const assistMode = options.assistMode === 'pro' ? 'pro' : 'comfort';
  const state = Physics.createMatchState({
    mode: 'online',
    winScore,
    assistMode,
  });
  Physics.resetBallForServe(state);

  const room = {
    id: roomId,
    code: options.code || null,
    p1Id: p1Client.id,
    p2Id: p2Client ? p2Client.id : null,
    state,
    rematchVotes: new Set(),
    lastTickNs: process.hrtime.bigint(),
    interval: null,
    private: options.private !== false,
    fee: Catalog.FEES.includes(options.fee) ? options.fee : 0,
    tour: options.tour || null,
    match: options.match || null,
    ids: [p1Client.acc?.id, p2Client?.acc?.id],
    stat: [{ rally: 0, smash: 0 }, { rally: 0, smash: 0 }],
    handPoses: { p1: null, p2: null },
  };

  rooms.set(roomId, room);

  if (p2Client && !takeFee(room, p1Client, p2Client)) room.fee = 0;
  removeFromQueue(p1Client.id);
  cancelInvitesForClient(p1Client.id, 'busy');
  p1Client.roomId = roomId;
  p1Client.side = 1;
  p1Client.status = p2Client ? 'in_match' : 'waiting_room';

  if (p2Client) {
    removeFromQueue(p2Client.id);
    cancelInvitesForClient(p2Client.id, 'busy');
    p2Client.roomId = roomId;
    p2Client.side = -1;
    p2Client.status = 'in_match';
    startRoomSimulation(room);

    safeSend(p1Client.ws, {
      type: 'match_start',
      roomId,
      side: 1,
      winScore,
      assistMode,
      opponent: serializePlayerSummary(p2Client),
      fee: room.fee,
      tour: !!room.tour,
    });
    safeSend(p2Client.ws, {
      type: 'match_start',
      roomId,
      side: -1,
      winScore,
      assistMode,
      opponent: serializePlayerSummary(p1Client),
      fee: room.fee,
      tour: !!room.tour,
    });
  }

  broadcastLobby();
  return room;
}

const RESUME_MS = Number(process.env.RESUME_MS) || 25000;
const opponentOf = (room, c) => clients.get(c.id === room.p1Id ? room.p2Id : room.p1Id);

/** Aloqa uzildi: o'yin to'xtab turadi, 25 soniya ichida qaytsa davom etadi */
function holdRoom(client) {
  const room = rooms.get(client.roomId), opp = room && opponentOf(room, client);
  if (!room || !opp || opp.offline || !client.registered) return false;
  client.offline = true;
  room.paused = true;
  client.dropTimer = setTimeout(() => {
    cleanupRoom(client.roomId, 'opponent_disconnected', client.id);
    clients.delete(client.id);
    social.bye(client);
    broadcastLobby();
  }, RESUME_MS);
  safeSend(opp.ws, { type: 'opponent_lost', seconds: RESUME_MS / 1000 });
  return true;
}

function startRoomSimulation(room) {
  if (room.interval) return;
  room.lastTickNs = process.hrtime.bigint();
  room.interval = setInterval(() => {
    const nowNs = process.hrtime.bigint();
    const dt = Number(nowNs - room.lastTickNs) / 1e9;
    room.lastTickNs = nowNs;

    if (room.paused) return;
    Physics.stepPhysics(room.state, dt);

    const p1 = clients.get(room.p1Id);
    const p2 = clients.get(room.p2Id);
    if (!p1 || !p2) {
      cleanupRoom(room.id, 'opponent_left');
      return;
    }

    for (const ev of room.state.events) {
      if (ev.type === 'hit' && ev.smash) room.stat[ev.side === 1 ? 0 : 1].smash++;
      else if (ev.type === 'point') for (const q of room.stat) q.rally = Math.max(q.rally, room.state.rallyCount);
      else if (ev.type === 'match_over') finishMatch(room, ev.winner);
    }

    const snapshot = {
      type: 'match_state',
      t: Date.now(),
      phase: room.state.phase,
      server: room.state.server,
      score: room.state.score,
      sets: room.state.sets,
      winner: room.state.winner,
      pointReason: room.state.pointReason,
      rallyCount: room.state.rallyCount,
      ball: {
        x: round3(room.state.ball.x),
        y: round3(room.state.ball.y),
        z: round3(room.state.ball.z),
        vx: round3(room.state.ball.vx),
        vy: round3(room.state.ball.vy),
        vz: round3(room.state.ball.vz),
        sx: Math.round(room.state.ball.sx),
        sy: Math.round(room.state.ball.sy),
        sz: Math.round(room.state.ball.sz),
      },
      p1: serializePaddle(room.state.paddles.p1),
      p2: serializePaddle(room.state.paddles.p2),
      p1Grip: room.handPoses.p1,
      p2Grip: room.handPoses.p2,
      events: room.state.events,
    };

    const raw = JSON.stringify(snapshot);
    if (p1.ws.readyState === 1) p1.ws.send(raw);
    if (p2.ws.readyState === 1) p2.ws.send(raw);
  }, 1000 / 60);
}

function cleanupRoom(roomId, reason = 'ended', initiatorId = null) {
  const room = rooms.get(roomId);
  if (!room) return;
  if (initiatorId && room.p2Id && !room.statsRecorded) finishMatch(room, initiatorId === room.p1Id ? -1 : 1, true); // tashlab ketgan yutqazadi
  if (room.interval) {
    clearInterval(room.interval);
    room.interval = null;
  }
  if (room.code) {
    codeToRoom.delete(room.code);
  }
  rooms.delete(roomId);

  const ids = [room.p1Id, room.p2Id].filter(Boolean);
  for (const cid of ids) {
    const c = clients.get(cid);
    if (c && c.offline) { clearTimeout(c.dropTimer); clients.delete(cid); social.bye(c); continue; }
    if (c) {
      c.camOn = false;
      c.roomId = null;
      c.side = 0;
      c.status = 'idle';
      if (cid !== initiatorId) {
        safeSend(c.ws, {
          type: 'match_ended',
          reason,
        });
      }
    }
  }
  broadcastLobby();
}

/** Kuchi yaqin raqib: kutgan sari oraliq kengayadi, 12 soniyadan keyin istalgan odam */
function tryMatchmaking() {
  const now = Date.now();
  for (let i = matchQueue.length - 1; i >= 0; i--) { const c = clients.get(matchQueue[i]); if (!c || c.status !== 'searching') matchQueue.splice(i, 1); }
  for (let i = 0; i < matchQueue.length; i++) {
    const c1 = clients.get(matchQueue[i]), r1 = c1.acc ? c1.acc.rating : 1000;
    let best = null, bd = Infinity;
    for (let j = 0; j < matchQueue.length; j++) {
      if (i === j) continue;
      const c2 = clients.get(matchQueue[j]);
      if (c1.acc && c2.acc && (c1.acc.blocked.includes(c2.acc.id) || c2.acc.blocked.includes(c1.acc.id))) continue;
      const d = Math.abs(r1 - (c2.acc ? c2.acc.rating : 1000));
      if (d < bd) { bd = d; best = c2; }
    }
    const waited = (now - (c1.searchAt || now)) / 1000;
    if (best && (bd <= 120 + waited * 40 || waited > 12)) { createOnlineRoom(c1, best, { winScore: 11, assistMode: 'comfort' }); return tryMatchmaking(); }
  }
}
setInterval(() => { if (matchQueue.length > 1) tryMatchmaking(); }, 1000).unref();

// HTTP static server
const server = http.createServer((req, res) => {
  let reqPath;
  try { // buzuq manzil serverni yiqitmasin
    reqPath = decodeURIComponent(new URL(req.url, 'http://x').pathname);
  } catch {
    res.writeHead(400);
    res.end('Bad request');
    return;
  }
  if (req.method !== 'GET' && req.method !== 'HEAD') {
    res.writeHead(405);
    res.end();
    return;
  }

  if (reqPath === '/favicon.ico') {
    res.writeHead(204);
    res.end();
    return;
  }

  if (reqPath === '/health') {
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify({
      ok: true,
      onlinePlayers: Array.from(clients.values()).filter((c) => c.registered).length,
      activeMatches: rooms.size,
      queueSize: matchQueue.length,
    }));
    return;
  }

  let filePath;
  if (reqPath === '/shared/physics.js' || reqPath === '/shared/bot.js' || reqPath === '/shared/catalog.js') {
    filePath = path.join(SHARED_DIR, path.basename(reqPath));
  } else {
    if (reqPath === '/') reqPath = '/index.html';
    const safeRel = path.normalize(reqPath).replace(/^(\.\.[/\\])+/, '');
    filePath = path.join(PUBLIC_DIR, safeRel);
    if (!filePath.startsWith(PUBLIC_DIR + path.sep) || filePath.includes('\0')) {
      res.writeHead(403);
      res.end('Forbidden');
      return;
    }
  }

  fs.stat(filePath, (err, stat) => {
    if (err || !stat.isFile()) {
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end('Not found');
      return;
    }
    const ext = path.extname(filePath).toLowerCase();
    const mime = MIME_TYPES[ext] || 'application/octet-stream';
    const big = /^\/(vendor|assets)\//.test(reqPath);
    const head = {
      'Content-Type': mime,
      'Cache-Control': big ? 'public, max-age=604800' : 'no-cache',
      'X-Content-Type-Options': 'nosniff',
      'Permissions-Policy': 'camera=(self), microphone=()',
      Vary: 'Accept-Encoding',
    };
    const gz = /\.(html|css|js|mjs|json|wasm|bin)$/.test(filePath) && /\bgzip\b/.test(req.headers['accept-encoding'] || '');
    if (!gz) {
      res.writeHead(200, { ...head, 'Content-Length': stat.size });
      if (req.method === 'HEAD') return res.end();
      fs.createReadStream(filePath).on('error', () => res.destroy()).pipe(res);
      return;
    }
    gzipped(filePath, stat, (e, buf) => {
      if (e) { res.writeHead(500); res.end(); return; }
      res.writeHead(200, { ...head, 'Content-Encoding': 'gzip', 'Content-Length': buf.length });
      res.end(req.method === 'HEAD' ? undefined : buf);
    });
  });
});

// Siqilgan fayllar xotirada saqlanadi: 14 MB lik AI qismi telefonga ancha tez tushadi
const gzCache = new Map();
function gzipped(file, stat, cb) {
  const key = `${file}:${stat.mtimeMs}:${stat.size}`, hit = gzCache.get(key);
  if (hit) return hit.then((b) => cb(null, b), cb);
  const p = new Promise((ok, no) => fs.readFile(file, (e, d) => (e ? no(e) : zlib.gzip(d, { level: 7 }, (e2, b) => (e2 ? no(e2) : ok(b))))));
  gzCache.set(key, p);
  p.then((b) => cb(null, b), (e) => { gzCache.delete(key); cb(e); });
}

// WebSocket server
const wss = new WebSocketServer({ server, maxPayload: 65536 });

wss.on('connection', (ws) => {
  const clientId = makeId(6);
  let client = {
    id: clientId,
    token: crypto.randomBytes(16).toString('hex'),
    ws,
    registered: false,
    name: `O'yinchi-${Math.floor(100 + Math.random() * 900)}`,
    avatarColor: '#0ea5e9',
    paddleColor: '#e11d48',
    status: 'idle',
    wins: 0,
    matches: 0,
    ping: 24,
    controlMode: 'camera',
    roomId: null,
    side: 0,
    lastPingSent: Date.now(),
  };
  clients.set(clientId, client);

  ws.on('error', () => {});
  ws.on('pong', () => { client.alive = true; });
  client.alive = true;
  let count = 0, since = Date.now(), frames = 0, frameSec = 0;
  ws.on('message', (rawMsg, isBinary) => {
    if (isBinary) { // to'g'ridan ulanish bo'lmaganda raqib videosi: faqat ruxsat bergan o'yinchidan, faqat raqibiga
      const sec = Math.floor(Date.now() / 1000);
      if (sec !== frameSec) { frameSec = sec; frames = 0; }
      const room = client.camOn && client.roomId ? rooms.get(client.roomId) : null;
      const opp = room && opponentOf(room, client);
      if (opp && ++frames <= 14 && opp.ws.readyState === 1 && opp.ws.bufferedAmount < 120000) opp.ws.send(rawMsg, { binary: true });
      return;
    }
    if (rawMsg.length > 16384) return;
    if (++count > 400) { // sekundiga 200 tadan ko'p xabar: xato yoki hujum
      if (Date.now() - since < 2000) { ws.terminate(); return; }
      count = 0; since = Date.now();
    }
    let msg;
    try {
      msg = JSON.parse(rawMsg.toString());
    } catch {
      return;
    }
    if (!msg || typeof msg.type !== 'string') return;
    client.lastMsg = Date.now();
    if (social.handle(client, msg)) { if (msg.type === 'login') lobbySoon(); return; }

    switch (msg.type) {
      case 'resume': {
        let old = null;
        if (typeof msg.token === 'string' && msg.token.length === 32) for (const c of clients.values()) if (c.offline && c.token === msg.token) old = c;
        if (!old || client.roomId) { safeSend(ws, { type: 'resume_failed' }); return; }
        clearTimeout(old.dropTimer);
        clients.delete(client.id);
        old.ws = ws; old.offline = false; old.alive = true; old.camOn = false;
        client = old;
        const room = rooms.get(client.roomId), opp = room && opponentOf(room, client);
        if (!room || !opp) { safeSend(ws, { type: 'resume_failed' }); return; }
        room.paused = false;
        safeSend(ws, { type: 'welcome', self: serializePlayerSummary(client), token: client.token });
        safeSend(ws, { type: 'match_start', resumed: true, roomId: room.id, side: client.side, winScore: room.state.winScore, assistMode: room.state.assistMode, opponent: serializePlayerSummary(opp) });
        safeSend(opp.ws, { type: 'opponent_back' });
        break;
      }

      case 'rtc': {
        const room = client.roomId && rooms.get(client.roomId), opp = room && opponentOf(room, client);
        if (opp) safeSend(opp.ws, { type: 'rtc', desc: msg.desc, ice: msg.ice, path: msg.path });
        break;
      }

      case 'cam': {
        const room = client.roomId && rooms.get(client.roomId), opp = room && opponentOf(room, client);
        client.camOn = msg.on === true;
        const n = (v, a, b) => (Number.isFinite(v) ? Math.min(b, Math.max(a, v)) : null);
        if (opp) safeSend(opp.ws, { type: 'cam', on: client.camOn, top: n(msg.top, 0, 0.8), head: n(msg.head, 0, 1), cx: n(msg.cx, 0, 1), asp: n(msg.asp, 0.4, 2.4), hx: n(msg.hx, 0, 1), hy: n(msg.hy, 0, 1), h: n(msg.h, 0.1, 4) });
        break;
      }

      case 'hello':
      case 'set_profile': {
        client.registered = true;
        if (client.acc) social.wear(client);
        else client.name = sanitizeName(msg.name);
        if (typeof msg.avatarColor === 'string' && /^#[0-9a-fA-F]{6}$/.test(msg.avatarColor)) {
          client.avatarColor = msg.avatarColor;
        }
        if (!client.acc && typeof msg.paddleColor === 'string' && /^#[0-9a-fA-F]{6}$/.test(msg.paddleColor)) {
          client.paddleColor = msg.paddleColor;
        }
        if (msg.controlMode === 'camera' || msg.controlMode === 'mouse') {
          client.controlMode = msg.controlMode;
        }
        safeSend(ws, {
          type: 'welcome',
          self: serializePlayerSummary(client),
          token: client.token,
          proto: Catalog.PROTO,
        });
        broadcastLobby();
        break;
      }

      case 'ping_req': {
        safeSend(ws, { type: 'ping_res', t: msg.t });
        if (typeof msg.rtt === 'number' && msg.rtt >= 0 && msg.rtt < 2000) {
          client.ping = Math.round(msg.rtt);
        }
        break;
      }

      case 'find_match': {
        if (client.roomId || client.status === 'in_match') return;
        removeFromQueue(client.id);
        client.status = 'searching';
        client.searchAt = Date.now();
        matchQueue.push(client.id);
        broadcastLobby();
        tryMatchmaking();
        break;
      }

      case 'cancel_find_match': {
        removeFromQueue(client.id);
        if (!client.roomId) client.status = 'idle';
        broadcastLobby();
        break;
      }

      case 'send_invite': {
        const target = msg.toAcc ? social.on.get(msg.toAcc) : clients.get(msg.toId);
        if (target && target.acc && client.acc && target.acc.blocked.includes(client.acc.id)) { safeSend(ws, { type: 'error_toast', message: `${target.name} hozir band.` }); return; }
        if (!target || target.id === client.id) {
          safeSend(ws, { type: 'error_toast', message: "O'yinchi topilmadi." });
          return;
        }
        if (target.status !== 'idle') {
          safeSend(ws, { type: 'error_toast', message: `${target.name} hozir band.` });
          return;
        }
        if (client.status !== 'idle') {
          safeSend(ws, { type: 'error_toast', message: "Avval joriy qidiruv/xona holatini yakunlang." });
          return;
        }
        const inviteId = makeId(6);
        const winScore = cleanScore(msg.winScore);
        const assistMode = msg.assistMode === 'pro' ? 'pro' : 'comfort';
        const timer = setTimeout(() => {
          const inv = invites.get(inviteId);
          if (!inv) return;
          invites.delete(inviteId);
          safeSend(client.ws, { type: 'invite_resolved', inviteId, status: 'expired' });
          safeSend(target.ws, { type: 'invite_resolved', inviteId, status: 'expired' });
        }, 30000);

        invites.set(inviteId, {
          id: inviteId,
          fromId: client.id,
          toId: target.id,
          winScore,
          assistMode,
          createdAt: Date.now(),
          timer,
        });

        safeSend(client.ws, {
          type: 'invite_sent',
          inviteId,
          to: serializePlayerSummary(target),
        });
        safeSend(target.ws, {
          type: 'invite_received',
          inviteId,
          from: serializePlayerSummary(client),
          winScore,
          assistMode,
        });
        break;
      }

      case 'cancel_invite': {
        const inv = invites.get(msg.inviteId);
        if (!inv || inv.fromId !== client.id) return;
        clearTimeout(inv.timer);
        invites.delete(inv.id);
        const target = clients.get(inv.toId);
        if (target) safeSend(target.ws, { type: 'invite_resolved', inviteId: inv.id, status: 'cancelled' });
        safeSend(client.ws, { type: 'invite_resolved', inviteId: inv.id, status: 'cancelled' });
        break;
      }

      case 'respond_invite': {
        const inv = invites.get(msg.inviteId);
        if (!inv || inv.toId !== client.id) {
          safeSend(ws, { type: 'error_toast', message: "Taklif muddati tugagan." });
          return;
        }
        clearTimeout(inv.timer);
        invites.delete(inv.id);
        const sender = clients.get(inv.fromId);
        if (!sender || sender.status !== 'idle') {
          safeSend(ws, { type: 'error_toast', message: "Taklif yuboruvchi boshqa o'yinga kirgan." });
          return;
        }

        if (msg.accept && client.roomId) {
          if (client.status === 'in_match') return;
          cleanupRoom(client.roomId, 'left', client.id);
        }
        if (msg.accept) {
          createOnlineRoom(sender, client, {
            winScore: inv.winScore,
            assistMode: inv.assistMode,
          });
        } else {
          safeSend(sender.ws, {
            type: 'invite_resolved',
            inviteId: inv.id,
            status: 'declined',
            byName: client.name,
          });
        }
        break;
      }

      case 'create_room': {
        if (Catalog.FEES.includes(msg.fee) && msg.fee > 0 && (!client.acc || client.acc.coins < msg.fee)) { safeSend(ws, { type: 'error_toast', message: 'Tangangiz yetmaydi.' }); return; }
        if (client.roomId) cleanupRoom(client.roomId, 'left', client.id);
        removeFromQueue(client.id);
        const code = makeRoomCode();
        const room = createOnlineRoom(client, null, {
          code,
          private: msg.private !== false,
          fee: msg.fee,
          winScore: cleanScore(msg.winScore),
          assistMode: msg.assistMode === 'pro' ? 'pro' : 'comfort',
        });
        codeToRoom.set(code, room.id);
        lobbySoon();
        safeSend(ws, {
          type: 'room_created',
          roomId: room.id,
          code,
          private: room.private,
          fee: room.fee,
          winScore: room.state.winScore,
        });
        break;
      }

      case 'join_room': {
        const code = String(msg.code || '').trim().toUpperCase();
        const open = msg.roomId ? rooms.get(msg.roomId) : null;
        const roomId = codeToRoom.get(code);
        const room = open && !open.private ? open : roomId ? rooms.get(roomId) : null;
        if (!room || room.p2Id) {
          safeSend(ws, { type: 'error_toast', message: code ? `"${code}" xonasi topilmadi yoki to'lgan.` : "Bu o'yin boshlanib bo'lgan." });
          return;
        }
        const host = clients.get(room.p1Id);
        if (!host || host.id === client.id) {
          safeSend(ws, { type: 'error_toast', message: "Bu xonaga ulanib bo'lmaydi." });
          return;
        }
        if (!takeFee(room, host, client)) { safeSend(ws, { type: 'error_toast', message: `Kirish narxi ${room.fee} tanga: ikkalangizda ham yetarli bo'lishi kerak.` }); return; }
        if (client.roomId) cleanupRoom(client.roomId, 'left', client.id);
        removeFromQueue(client.id);
        cancelInvitesForClient(client.id, 'busy');
        room.ids = [host.acc?.id, client.acc?.id];
        room.p2Id = client.id;
        client.roomId = room.id;
        client.side = -1;
        client.status = 'in_match';
        host.status = 'in_match';
        codeToRoom.delete(room.code);

        Physics.resetBallForServe(room.state);
        startRoomSimulation(room);

        safeSend(host.ws, {
          type: 'match_start',
          roomId: room.id,
          side: 1,
          winScore: room.state.winScore,
          assistMode: room.state.assistMode,
          opponent: serializePlayerSummary(client),
          fee: room.fee,
        });
        safeSend(client.ws, {
          type: 'match_start',
          roomId: room.id,
          side: -1,
          winScore: room.state.winScore,
          assistMode: room.state.assistMode,
          opponent: serializePlayerSummary(host),
          fee: room.fee,
        });
        broadcastLobby();
        break;
      }

      case 'cancel_room': {
        if (client.roomId) {
          cleanupRoom(client.roomId, 'cancelled', client.id);
        }
        break;
      }

      case 'paddle': {
        if (!client.roomId) return;
        const room = rooms.get(client.roomId);
        if (!room || !room.p2Id) return;
        const canonical = Physics.localToCanonicalPaddle(msg, client.side);
        Physics.applyPaddleInput(room.state, client.side, canonical, 1 / 60);
        if (typeof msg.grip === 'number') {
          if (client.side === 1) room.handPoses.p1 = msg.grip;
          else room.handPoses.p2 = msg.grip;
        }
        break;
      }

      case 'serve': {
        if (!client.roomId) return;
        const room = rooms.get(client.roomId);
        if (!room) return;
        Physics.triggerQuickServe(room.state, client.side);
        break;
      }

      case 'reaction': {
        if (!client.roomId) return;
        const room = rooms.get(client.roomId);
        if (!room) return;
        const oppId = client.side === 1 ? room.p2Id : room.p1Id;
        const opp = clients.get(oppId);
        if (opp) {
          safeSend(opp.ws, {
            type: 'reaction',
            fromName: client.name,
            text: String(msg.text || '').slice(0, 32),
          });
        }
        break;
      }

      case 'rematch_request': {
        if (!client.roomId) return;
        const room = rooms.get(client.roomId);
        if (!room || room.tour || room.state.phase !== 'match_over') return;
        room.rematchVotes.add(client.id);
        const oppId = client.side === 1 ? room.p2Id : room.p1Id;
        const opp = clients.get(oppId);
        if (room.rematchVotes.size >= 2 && opp) {
          room.rematchVotes.clear();
          room.statsRecorded = false;
          room.delta = 0;
          room.stat = [{ rally: 0, smash: 0 }, { rally: 0, smash: 0 }];
          if (!takeFee(room, clients.get(room.p1Id), clients.get(room.p2Id))) room.fee = 0;
          const prevSets = [...room.state.sets];
          room.state = Physics.createMatchState({
            mode: 'online',
            winScore: room.state.winScore,
            assistMode: room.state.assistMode,
          });
          room.state.sets = prevSets;
          Physics.resetBallForServe(room.state);
          const p1 = clients.get(room.p1Id);
          const p2 = clients.get(room.p2Id);
          if (p1) safeSend(p1.ws, { type: 'rematch_started', sets: prevSets });
          if (p2) safeSend(p2.ws, { type: 'rematch_started', sets: prevSets });
        } else if (opp) {
          safeSend(opp.ws, { type: 'rematch_requested', fromName: client.name });
        }
        break;
      }

      case 'leave_match': {
        if (client.roomId) {
          cleanupRoom(client.roomId, 'opponent_left', client.id);
        }
        break;
      }
    }
  });

  ws.on('close', () => {
    if (client.ws !== ws) return; // boshqa ulanish bilan qaytgan
    removeFromQueue(client.id);
    cancelInvitesForClient(client.id, 'offline');
    if (client.roomId && client.status === 'in_match' && holdRoom(client)) return;
    if (client.roomId) cleanupRoom(client.roomId, 'opponent_disconnected', client.id);
    clients.delete(client.id);
    social.bye(client);
    broadcastLobby();
  });
});

// Uzilib qolgan ulanishlarni topish
setInterval(() => {
  for (const c of clients.values()) {
    if (c.offline) continue;
    if (!c.alive) { c.ws.terminate(); continue; }
    c.alive = false;
    try { c.ws.ping(); } catch {}
  }
}, 15000);

// Periodic lobby heartbeat to keep latency & counts synced
setInterval(() => {
  if (clients.size > 0) broadcastLobby();
}, 4000);

for (const sig of ['SIGTERM', 'SIGINT']) process.on(sig, () => { store.flush(); setTimeout(() => process.exit(0), 700); });

store.load().then(() => server.listen(PORT, '0.0.0.0', () => {
  console.log(`Stol Tennisi server: http://localhost:${PORT} (hisoblar: ${store.acc.size})`);
}));
