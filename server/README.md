# ChaOS Dialer — Phase 3 Global Signaling & coturn Backend

Self-hosted, **GMS-free** WebRTC signaling and STUN/TURN infrastructure designed to work worldwide—including mainland China, non-Google Android ROMs, and restrictive corporate/mobile networks.

## Components
- **`signaling/`** (Go 1.22 + Gorilla WebSocket)
  - `GET /healthz` — health check for GeoDNS/load balancers
  - `POST /v1/register` — registers a `userId`, display name, optional **salted SHA-256 `phoneHash`** (never plaintext phone numbers), and optional push target
  - `POST /v1/lookup` — checks whether a `userId` or salted `phoneHash` is registered and online
  - `GET /v1/turn-credentials` — issues **short-lived HMAC-SHA1 ephemeral credentials** for `coturn` (`UDP 3478`, `TCP 3478`, and **`TLS 443`**; never uses `stun.l.google.com`)
  - `GET /ws` — authenticated WebSocket relay (`call_invite`, `call_ringing`, `call_answer`, `call_reject`, `call_cancel`, `call_hangup`, `ice_candidate`, `heartbeat`)
  - Pluggable `PushDispatcher` interface (`FCM`, `UNIFIED_PUSH`, `MIPUSH`, `HMS`, `OPPO`, `VIVO`, `HONOR`, `NONE`)
- **`coturn/turnserver.conf.example`** — hardened STUN/TURN relay config with RFC1918 private-IP blocking and port `443` TLS fallback.
- **`docker-compose.yml`** — runs both services on one node.

## Quick Deploy (per region)
1. Copy `server/.env.example` → `server/.env` and set a strong random `TURN_SHARED_SECRET`.
2. Copy `server/coturn/turnserver.conf.example` → `server/coturn/turnserver.conf`, set `external-ip`, `realm`, `server-name`, `static-auth-secret` (matching `TURN_SHARED_SECRET`), and TLS cert paths.
3. Put a TLS reverse proxy (Caddy / Nginx) in front of `signaling:8443` to terminate `wss://signal.your-domain.com/ws`.
4. Run:
   ```bash
   cd server
   docker compose up -d --build
   ```

## Multi-Region & China Notes
- Deploy at least two matching nodes (e.g., **EU/US** + **Singapore / Hong Kong**) behind GeoDNS or client endpoint failover.
- Always open `3478/udp`, `3478/tcp`, `443/tcp` (TURNS), and `49152-65535/udp` in your cloud firewall.
- If hosting a node *inside* mainland China, complete required local ICP/entity filing before going live.
- **Persistence:** This initial scaffold stores users in memory for fast development/testing; swap `Registry` to PostgreSQL/Redis before production launch.
