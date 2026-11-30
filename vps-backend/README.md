# VPS Backend & RakNet UDP 19132 Relay Server

Zero-dependency Node.js backend providing:
- Room Registry (`KPZI-XXXX` unique IDs, Public/Private visibility, Rate-limited Room ID lookup)
- Real-time SSE room stream (`/api/rooms/stream`)
- Host Heartbeat & automatic offline room removal
- Player Join / Leave / Kick enforcement
- Multi-room isolated RakNet UDP Relay & P2P endpoint signaling on UDP port `19132`

## Run on VPS

```bash
cd vps-backend
HTTP_PORT=8080 UDP_PORT=19132 node server.js
```

Optional bearer token protection:
```bash
API_TOKEN=your-secret-token HTTP_PORT=8080 UDP_PORT=19132 node server.js
```

Then configure `VPS_API_BASE_URL`, `VPS_RELAY_HOST`, `VPS_RELAY_UDP_PORT`, and `VPS_API_TOKEN` in AI Studio Secrets.
