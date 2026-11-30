'use strict';

const http = require('http');
const dgram = require('dgram');
const crypto = require('crypto');
const { URL } = require('url');

const HTTP_PORT = Number(process.env.HTTP_PORT || 8080);
const UDP_PORT = Number(process.env.UDP_PORT || 19132);
const API_TOKEN = process.env.API_TOKEN || '';
const HEARTBEAT_TIMEOUT_MS = 18000;
const LOOKUP_RATE_WINDOW_MS = 60000;
const LOOKUP_RATE_MAX = 25;

// In-memory room store keyed by roomId (e.g. KPZI-5738)
const rooms = new Map();
// SSE subscribers
const sseClients = new Set();
// Rate limiting map for Room ID lookup: ip -> { count, windowStart }
const lookupRateMap = new Map();
// UDP session bindings: roomId -> { hostEndpoint, clients: Map<sessionId, { ip, port, playerId, lastSeen }> }
const udpSessions = new Map();

const CODE_CHARS = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
const RAKNET_MAGIC = Buffer.from('00ffff00fefefefefdfdfdfd12345678', 'hex');

function generateUniqueRoomId() {
  for (let attempt = 0; attempt < 50; attempt++) {
    let prefix = '';
    for (let i = 0; i < 4; i++) {
      prefix += CODE_CHARS[crypto.randomInt(CODE_CHARS.length)];
    }
    const num = String(crypto.randomInt(1000, 9999));
    const roomId = `${prefix}-${num}`;
    if (!rooms.has(roomId)) return roomId;
  }
  return `KPZI-${crypto.randomInt(10000, 99999)}`;
}

function isRoomAlive(room, now = Date.now()) {
  return now - room.lastHeartbeat <= HEARTBEAT_TIMEOUT_MS;
}

function hashRoomPassword(password) {
  const salt = crypto.randomBytes(16).toString('hex');
  const hash = crypto.scryptSync(password, salt, 64).toString('hex');
  return { salt, hash };
}

function verifyRoomPassword(password, salt, expectedHash) {
  if (!password || !salt || !expectedHash) return false;
  const derived = crypto.scryptSync(password, salt, 64);
  const expected = Buffer.from(expectedHash, 'hex');
  if (derived.length !== expected.length) return false;
  return crypto.timingSafeEqual(derived, expected);
}

function toPublicRoomDto(room) {
  return {
    roomId: room.roomId,
    name: room.name,
    ownerName: room.ownerName,
    ownerId: room.ownerId,
    currentPlayers: room.currentPlayers,
    maxPlayers: room.maxPlayers,
    version: room.version,
    gameMode: room.gameMode,
    visibility: room.visibility,
    isOpen: room.isOpen,
    isFull: room.currentPlayers >= room.maxPlayers,
    hasPassword: Boolean(room.passwordHash),
    lastHeartbeat: room.lastHeartbeat,
    players: room.players.map((p) => ({
      playerId: p.playerId,
      playerName: p.playerName,
      joinedAt: p.joinedAt,
      isHost: p.isHost,
    })),
  };
}

function broadcastRoomsEvent(eventType = 'rooms_updated') {
  const publicRooms = Array.from(rooms.values())
    .filter((r) => r.visibility === 'PUBLIC' && r.isOpen && isRoomAlive(r))
    .map(toPublicRoomDto);
  const payload = `event: ${eventType}\ndata: ${JSON.stringify({ rooms: publicRooms, timestamp: Date.now() })}\n\n`;
  for (const res of sseClients) {
    try {
      res.write(payload);
    } catch {
      sseClients.delete(res);
    }
  }
}

function sendJson(res, status, data) {
  const body = JSON.stringify(data);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Content-Length': Buffer.byteLength(body),
  });
  res.end(body);
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let size = 0;
    req.on('data', (chunk) => {
      size += chunk.length;
      if (size > 65536) {
        reject(new Error('Payload too large'));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on('end', () => {
      try {
        const raw = Buffer.concat(chunks).toString('utf8');
        resolve(raw ? JSON.parse(raw) : {});
      } catch {
        reject(new Error('Invalid JSON'));
      }
    });
    req.on('error', reject);
  });
}

function checkAuth(req) {
  if (!API_TOKEN) return true;
  const auth = req.headers['authorization'] || '';
  return auth === `Bearer ${API_TOKEN}`;
}

function checkLookupRateLimit(ip) {
  const now = Date.now();
  const entry = lookupRateMap.get(ip);
  if (!entry || now - entry.windowStart > LOOKUP_RATE_WINDOW_MS) {
    lookupRateMap.set(ip, { count: 1, windowStart: now });
    return true;
  }
  entry.count += 1;
  return entry.count <= LOOKUP_RATE_MAX;
}

const httpServer = http.createServer(async (req, res) => {
  if (!checkAuth(req)) {
    return sendJson(res, 401, { error: 'Unauthorized' });
  }

  const reqUrl = new URL(req.url, `http://${req.headers.host || 'localhost'}`);
  const path = reqUrl.pathname;
  const method = req.method;
  const clientIp = (req.headers['x-forwarded-for'] || req.socket.remoteAddress || '').split(',')[0].trim();

  try {
    // Health endpoint
    if (method === 'GET' && path === '/api/health') {
      return sendJson(res, 200, { ok: true, activeRooms: rooms.size, udpPort: UDP_PORT });
    }

    // Real-time SSE stream
    if (method === 'GET' && path === '/api/rooms/stream') {
      res.writeHead(200, {
        'Content-Type': 'text/event-stream',
        'Cache-Control': 'no-cache',
        Connection: 'keep-alive',
      });
      sseClients.add(res);
      const publicRooms = Array.from(rooms.values())
        .filter((r) => r.visibility === 'PUBLIC' && r.isOpen && isRoomAlive(r))
        .map(toPublicRoomDto);
      res.write(`event: rooms_updated\ndata: ${JSON.stringify({ rooms: publicRooms, timestamp: Date.now() })}\n\n`);
      req.on('close', () => sseClients.delete(res));
      return;
    }

    // List public open rooms
    if (method === 'GET' && path === '/api/rooms') {
      const modeFilter = (reqUrl.searchParams.get('mode') || '').toUpperCase();
      const q = (reqUrl.searchParams.get('q') || '').trim().toLowerCase();
      const now = Date.now();
      const list = Array.from(rooms.values())
        .filter((r) => r.visibility === 'PUBLIC' && r.isOpen && isRoomAlive(r, now))
        .filter((r) => !modeFilter || modeFilter === 'ALL' || r.gameMode === modeFilter)
        .filter((r) => !q || r.name.toLowerCase().includes(q) || r.ownerName.toLowerCase().includes(q) || r.roomId.toLowerCase().includes(q))
        .map(toPublicRoomDto);
      return sendJson(res, 200, { rooms: list });
    }

    // Create room
    if (method === 'POST' && path === '/api/rooms') {
      const body = await readJsonBody(req);
      const name = String(body.name || '').trim().slice(0, 48);
      const ownerName = String(body.ownerName || 'Player').trim().slice(0, 32);
      const ownerId = String(body.ownerId || '').trim();
      const maxPlayers = Math.max(2, Math.min(16, Number(body.maxPlayers || 8)));
      const gameMode = ['SURVIVAL', 'CREATIVE', 'PVP'].includes(String(body.gameMode || '').toUpperCase())
        ? String(body.gameMode).toUpperCase()
        : 'SURVIVAL';
      const visibility = String(body.visibility || '').toUpperCase() === 'PRIVATE' ? 'PRIVATE' : 'PUBLIC';
      const version = String(body.version || '0.14.3').slice(0, 16);
      const rawPassword = typeof body.password === 'string' ? body.password.trim().slice(0, 64) : '';

      if (!name || !ownerId) {
        return sendJson(res, 400, { error: 'Room name and ownerId are required' });
      }

      const roomId = generateUniqueRoomId();
      const hostSecret = crypto.randomBytes(24).toString('hex');
      const now = Date.now();
      const passwordRecord = rawPassword ? hashRoomPassword(rawPassword) : null;
      const room = {
        roomId,
        hostSecret,
        name,
        ownerName,
        ownerId,
        currentPlayers: 1,
        maxPlayers,
        version,
        gameMode,
        visibility,
        isOpen: true,
        passwordSalt: passwordRecord ? passwordRecord.salt : null,
        passwordHash: passwordRecord ? passwordRecord.hash : null,
        lastHeartbeat: now,
        players: [{ playerId: ownerId, playerName: ownerName, joinedAt: now, isHost: true }],
        kickedPlayerIds: new Set(),
      };
      rooms.set(roomId, room);
      udpSessions.set(roomId, { hostEndpoint: null, clients: new Map(), voicePeers: new Map() });
      broadcastRoomsEvent();
      return sendJson(res, 201, {
        room: toPublicRoomDto(room),
        hostSecret,
        relayPort: UDP_PORT,
      });
    }

    // Room-specific routes: /api/rooms/:roomId/...
    const roomMatch = path.match(/^\/api\/rooms\/([A-Z0-9-]+)(?:\/(heartbeat|join|leave|kick))?$/i);
    if (roomMatch) {
      const roomId = roomMatch[1].toUpperCase();
      const action = (roomMatch[2] || '').toLowerCase();
      const room = rooms.get(roomId);

      // Rate-limited lookup by Room ID
      if (method === 'GET' && !action) {
        if (!checkLookupRateLimit(clientIp)) {
          return sendJson(res, 429, { error: 'Too many room lookups, please wait' });
        }
        if (!room || !isRoomAlive(room)) {
          return sendJson(res, 404, { error: 'Room not found or offline' });
        }
        return sendJson(res, 200, { room: toPublicRoomDto(room) });
      }

      if (!room) {
        return sendJson(res, 404, { error: 'Room not found' });
      }

      if (method === 'PATCH' && !action) {
        const body = await readJsonBody(req);
        if (body.hostSecret !== room.hostSecret) {
          return sendJson(res, 403, { error: 'Invalid host credentials' });
        }
        if (typeof body.name === 'string' && body.name.trim()) {
          room.name = body.name.trim().slice(0, 48);
        }
        if (body.visibility === 'PUBLIC' || body.visibility === 'PRIVATE') {
          room.visibility = body.visibility;
        }
        if (typeof body.isOpen === 'boolean') {
          room.isOpen = body.isOpen;
        }
        if (typeof body.maxPlayers === 'number') {
          room.maxPlayers = Math.max(2, Math.min(16, body.maxPlayers));
        }
        if (body.clearPassword === true) {
          room.passwordSalt = null;
          room.passwordHash = null;
        } else if (typeof body.password === 'string' && body.password.trim()) {
          const passwordRecord = hashRoomPassword(body.password.trim().slice(0, 64));
          room.passwordSalt = passwordRecord.salt;
          room.passwordHash = passwordRecord.hash;
        }
        room.lastHeartbeat = Date.now();
        broadcastRoomsEvent();
        return sendJson(res, 200, { room: toPublicRoomDto(room) });
      }

      if (method === 'DELETE' && !action) {
        const body = await readJsonBody(req);
        if (body.hostSecret !== room.hostSecret) {
          return sendJson(res, 403, { error: 'Invalid host credentials' });
        }
        rooms.delete(roomId);
        udpSessions.delete(roomId);
        broadcastRoomsEvent();
        return sendJson(res, 200, { closed: true });
      }

      if (method === 'POST' && action === 'heartbeat') {
        const body = await readJsonBody(req);
        if (body.hostSecret !== room.hostSecret) {
          return sendJson(res, 403, { error: 'Invalid host credentials' });
        }
        room.lastHeartbeat = Date.now();
        if (typeof body.currentPlayers === 'number') {
          room.currentPlayers = Math.max(1, Math.min(room.maxPlayers, body.currentPlayers));
        } else {
          room.currentPlayers = Math.max(1, room.players.length);
        }
        broadcastRoomsEvent();
        return sendJson(res, 200, { room: toPublicRoomDto(room) });
      }

      if (method === 'POST' && action === 'join') {
        const body = await readJsonBody(req);
        const playerId = String(body.playerId || '').trim();
        const playerName = String(body.playerName || 'Player').trim().slice(0, 32);
        const clientVersion = String(body.version || '0.14.3');
        const suppliedPassword = typeof body.password === 'string' ? body.password.trim().slice(0, 64) : '';
        if (!playerId) return sendJson(res, 400, { error: 'playerId is required' });
        if (!room.isOpen || !isRoomAlive(room)) {
          return sendJson(res, 410, { error: 'Room is closed or offline' });
        }
        if (!clientVersion.startsWith('0.14')) {
          return sendJson(res, 409, { error: 'Game version mismatch (requires 0.14)' });
        }
        if (room.kickedPlayerIds.has(playerId)) {
          return sendJson(res, 403, { error: 'You were removed from this room by the host', code: 'KICKED' });
        }
        const alreadyIn = room.players.some((p) => p.playerId === playerId);
        if (room.passwordHash && !alreadyIn) {
          if (!suppliedPassword) {
            return sendJson(res, 401, { error: 'Room password required', code: 'PASSWORD_REQUIRED' });
          }
          if (!verifyRoomPassword(suppliedPassword, room.passwordSalt, room.passwordHash)) {
            return sendJson(res, 403, { error: 'Incorrect room password', code: 'INVALID_PASSWORD' });
          }
        }
        if (!alreadyIn && room.currentPlayers >= room.maxPlayers) {
          return sendJson(res, 409, { error: 'Room is full' });
        }
        if (!alreadyIn) {
          room.players.push({ playerId, playerName, joinedAt: Date.now(), isHost: false });
          room.currentPlayers = Math.max(room.currentPlayers, room.players.length);
          broadcastRoomsEvent();
        }
        const session = udpSessions.get(roomId);
        const p2pHost = session && session.hostEndpoint ? session.hostEndpoint : null;
        return sendJson(res, 200, {
          room: toPublicRoomDto(room),
          relayPort: UDP_PORT,
          p2pCandidate: p2pHost ? { ip: p2pHost.ip, port: p2pHost.port } : null,
        });
      }

      if (method === 'POST' && action === 'leave') {
        const body = await readJsonBody(req);
        const playerId = String(body.playerId || '').trim();
        room.players = room.players.filter((p) => p.playerId !== playerId || p.isHost);
        room.currentPlayers = Math.max(1, room.players.length);
        const session = udpSessions.get(roomId);
        if (session) {
          for (const [sid, c] of session.clients.entries()) {
            if (c.playerId === playerId) session.clients.delete(sid);
          }
          if (session.voicePeers) {
            session.voicePeers.delete(playerId);
          }
        }
        broadcastRoomsEvent();
        return sendJson(res, 200, { room: toPublicRoomDto(room) });
      }

      if (method === 'POST' && action === 'kick') {
        const body = await readJsonBody(req);
        if (body.hostSecret !== room.hostSecret) {
          return sendJson(res, 403, { error: 'Invalid host credentials' });
        }
        const targetId = String(body.targetPlayerId || '').trim();
        if (!targetId || targetId === room.ownerId) {
          return sendJson(res, 400, { error: 'Cannot kick host' });
        }
        room.kickedPlayerIds.add(targetId);
        room.players = room.players.filter((p) => p.playerId !== targetId);
        room.currentPlayers = Math.max(1, room.players.length);
        const session = udpSessions.get(roomId);
        if (session) {
          for (const [sid, c] of session.clients.entries()) {
            if (c.playerId === targetId) session.clients.delete(sid);
          }
          if (session.voicePeers) {
            session.voicePeers.delete(targetId);
          }
        }
        broadcastRoomsEvent();
        return sendJson(res, 200, { room: toPublicRoomDto(room) });
      }
    }

    sendJson(res, 404, { error: 'Not found' });
  } catch (err) {
    sendJson(res, 400, { error: err.message || 'Bad request' });
  }
});

// UDP RakNet Relay & P2P Signaling Server
const udpServer = dgram.createSocket('udp4');

udpServer.on('message', (msg, rinfo) => {
  if (msg.length < 2) return;

  // Handle standard RakNet Unconnected Ping (0x01) directly for RTT measurement
  if (msg[0] === 0x01 && msg.length >= 25) {
    const pingTime = msg.subarray(1, 9);
    const motd = Buffer.from('MCPE;KPZI Relay;45;0.14.3;0;8', 'utf8');
    const pong = Buffer.alloc(1 + 8 + 8 + 16 + 2 + motd.length);
    pong[0] = 0x1c;
    pingTime.copy(pong, 1);
    pong.writeBigInt64BE(123456789n, 9);
    RAKNET_MAGIC.copy(pong, 17);
    pong.writeUInt16BE(motd.length, 33);
    motd.copy(pong, 35);
    udpServer.send(pong, rinfo.port, rinfo.address);
    return;
  }

  // Relay Framing Protocol: 0xFE 0xFD <type> ...
  if (msg[0] === 0xfe && msg[1] === 0xfd && msg.length >= 3) {
    const type = msg[2];
    const body = msg.subarray(3).toString('utf8');

    if (type === 0x01) {
      // HOST_REGISTER: JSON { roomId, hostSecret }
      try {
        const { roomId, hostSecret } = JSON.parse(body);
        const room = rooms.get(String(roomId).toUpperCase());
        if (!room || room.hostSecret !== hostSecret) return;
        const session = udpSessions.get(room.roomId) || { hostEndpoint: null, clients: new Map() };
        session.hostEndpoint = { ip: rinfo.address, port: rinfo.port, lastSeen: Date.now() };
        udpSessions.set(room.roomId, session);
        const ack = Buffer.concat([
          Buffer.from([0xfe, 0xfd, 0x11]),
          Buffer.from(JSON.stringify({ ok: true, observedIp: rinfo.address, observedPort: rinfo.port })),
        ]);
        udpServer.send(ack, rinfo.port, rinfo.address);
      } catch {}
      return;
    }

    if (type === 0x02) {
      // CLIENT_REGISTER: JSON { roomId, playerId, sessionId }
      try {
        const { roomId, playerId, sessionId } = JSON.parse(body);
        const key = String(roomId).toUpperCase();
        const room = rooms.get(key);
        const session = udpSessions.get(key);
        if (!room || !session || room.kickedPlayerIds.has(playerId)) return;
        const sid = Number(sessionId) || crypto.randomInt(1, 0x7fffffff);
        session.clients.set(sid, { ip: rinfo.address, port: rinfo.port, playerId, lastSeen: Date.now() });
        const ack = Buffer.concat([
          Buffer.from([0xfe, 0xfd, 0x12]),
          Buffer.from(
            JSON.stringify({
              ok: true,
              sessionId: sid,
              hostP2p: session.hostEndpoint ? { ip: session.hostEndpoint.ip, port: session.hostEndpoint.port } : null,
            })
          ),
        ]);
        udpServer.send(ack, rinfo.port, rinfo.address);
      } catch {}
      return;
    }

    if (type === 0x03) {
      // RELAY_PING -> echo back 0x04
      const pong = Buffer.from(msg);
      pong[2] = 0x04;
      udpServer.send(pong, rinfo.port, rinfo.address);
      return;
    }

    if (type === 0x05 && msg.length > 7) {
      // RELAY_DATA: [0xFE, 0xFD, 0x05, <4-byte sessionId BE>, <direction 1=C->H, 2=H->C>, <roomIdLen>, <roomId>, <raw RakNet payload>]
      const sessionId = msg.readUInt32BE(3);
      const direction = msg[7];
      const roomLen = msg[8];
      if (msg.length < 9 + roomLen) return;
      const roomId = msg.subarray(9, 9 + roomLen).toString('utf8').toUpperCase();
      const session = udpSessions.get(roomId);
      if (!session) return;

      if (direction === 1 && session.hostEndpoint) {
        udpServer.send(msg, session.hostEndpoint.port, session.hostEndpoint.ip);
      } else if (direction === 2) {
        const client = session.clients.get(sessionId);
        if (client) {
          udpServer.send(msg, client.port, client.ip);
        }
      }
      return;
    }

    if (type === 0x06) {
      // VOICE_REGISTER: JSON { roomId, playerId, playerName, muted }
      try {
        const { roomId, playerId, playerName, muted } = JSON.parse(body);
        const key = String(roomId || '').toUpperCase();
        const pid = String(playerId || '').trim();
        const pname = String(playerName || 'Player').trim().slice(0, 32);
        const room = rooms.get(key);
        const session = udpSessions.get(key);
        if (!room || !session || !pid || room.kickedPlayerIds.has(pid)) return;
        if (!session.voicePeers) session.voicePeers = new Map();
        session.voicePeers.set(pid, {
          ip: rinfo.address,
          port: rinfo.port,
          playerId: pid,
          playerName: pname,
          muted: Boolean(muted),
          speaking: false,
          lastSeen: Date.now(),
        });
        const peers = Array.from(session.voicePeers.values()).map((p) => ({
          playerId: p.playerId,
          playerName: p.playerName,
          muted: p.muted,
          speaking: p.speaking,
        }));
        const ack = Buffer.concat([
          Buffer.from([0xfe, 0xfd, 0x16]),
          Buffer.from(JSON.stringify({ ok: true, peers })),
        ]);
        udpServer.send(ack, rinfo.port, rinfo.address);
      } catch {}
      return;
    }

    if (type === 0x07 && msg.length > 10) {
      // VOICE_AUDIO: [0xFE, 0xFD, 0x07, <roomIdLen:1>, <roomId>, <senderIdLen:1>, <senderId>, <seq:4 BE>, <audioFrame>]
      const roomLen = msg[3];
      if (msg.length < 5 + roomLen) return;
      const roomId = msg.subarray(4, 4 + roomLen).toString('utf8').toUpperCase();
      const senderLen = msg[4 + roomLen];
      const headerEnd = 5 + roomLen + senderLen + 4;
      if (msg.length < headerEnd) return;
      const senderId = msg.subarray(5 + roomLen, 5 + roomLen + senderLen).toString('utf8');

      const room = rooms.get(roomId);
      const session = udpSessions.get(roomId);
      if (!room || !session || !session.voicePeers || room.kickedPlayerIds.has(senderId)) return;

      const senderPeer = session.voicePeers.get(senderId);
      if (senderPeer) {
        senderPeer.ip = rinfo.address;
        senderPeer.port = rinfo.port;
        senderPeer.lastSeen = Date.now();
        senderPeer.muted = false;
      }

      const now = Date.now();
      for (const [peerId, peer] of session.voicePeers.entries()) {
        if (now - peer.lastSeen > 15000) {
          session.voicePeers.delete(peerId);
          continue;
        }
        if (peerId !== senderId) {
          udpServer.send(msg, peer.port, peer.ip);
        }
      }
      return;
    }

    if (type === 0x08) {
      // VOICE_STATE: JSON { roomId, playerId, playerName, muted, speaking, leave }
      try {
        const { roomId, playerId, playerName, muted, speaking, leave } = JSON.parse(body);
        const key = String(roomId || '').toUpperCase();
        const pid = String(playerId || '').trim();
        const room = rooms.get(key);
        const session = udpSessions.get(key);
        if (!room || !session || !pid || room.kickedPlayerIds.has(pid)) return;
        if (!session.voicePeers) session.voicePeers = new Map();

        if (leave) {
          session.voicePeers.delete(pid);
        } else {
          const existing = session.voicePeers.get(pid);
          session.voicePeers.set(pid, {
            ip: rinfo.address,
            port: rinfo.port,
            playerId: pid,
            playerName: String(playerName || (existing ? existing.playerName : 'Player')).slice(0, 32),
            muted: Boolean(muted),
            speaking: Boolean(speaking) && !muted,
            lastSeen: Date.now(),
          });
        }

        const peers = Array.from(session.voicePeers.values()).map((p) => ({
          playerId: p.playerId,
          playerName: p.playerName,
          muted: p.muted,
          speaking: p.speaking,
        }));
        const broadcastPkt = Buffer.concat([
          Buffer.from([0xfe, 0xfd, 0x16]),
          Buffer.from(JSON.stringify({ ok: true, peers })),
        ]);
        for (const peer of session.voicePeers.values()) {
          udpServer.send(broadcastPkt, peer.port, peer.ip);
        }
      } catch {}
    }
  }
});

// Reap offline rooms every 5 seconds when host heartbeat stops
setInterval(() => {
  const now = Date.now();
  let changed = false;
  for (const [roomId, room] of rooms.entries()) {
    if (!isRoomAlive(room, now)) {
      rooms.delete(roomId);
      udpSessions.delete(roomId);
      changed = true;
    } else {
      const session = udpSessions.get(roomId);
      if (session && session.voicePeers) {
        for (const [pid, peer] of session.voicePeers.entries()) {
          if (now - peer.lastSeen > 15000) {
            session.voicePeers.delete(pid);
          }
        }
      }
    }
  }
  if (changed) broadcastRoomsEvent();
}, 5000);

httpServer.listen(HTTP_PORT, '0.0.0.0', () => {
  console.log(`[HTTP/SSE] Room Coordinator listening on port ${HTTP_PORT}`);
});

udpServer.bind(UDP_PORT, '0.0.0.0', () => {
  console.log(`[UDP] RakNet Relay listening on port ${UDP_PORT}`);
});
