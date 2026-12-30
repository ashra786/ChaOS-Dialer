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

## Quick Deploy on Any Ubuntu VPS (Oracle Cloud Always Free / Hetzner / DO / Vultr)
1. Open firewall ports on your VPS: `22/tcp`, `80/tcp`, `443/tcp`, `3478/udp`, `3478/tcp`, and `49152-65535/udp`.
2. Point your domain (or a free `duckdns.org` subdomain) A-record to your VPS public IPv4.
3. Run:
   ```bash
   git clone https://github.com/ashra786/ChaOS-Dialer.git
   cd ChaOS-Dialer
   bash server/deploy-vps.sh
   ```
   *(Installs Docker if missing, generates a strong random `TURN_SHARED_SECRET`, configures Caddy automatic free Let's Encrypt HTTPS/WSS + `coturn`, and starts everything.)*

*(Manual option: copy `server/.env.example` → `server/.env`, `server/coturn/turnserver.conf.example` → `server/coturn/turnserver.conf`, `server/Caddyfile.example` → `server/Caddyfile`, and run `docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build`.)*

## Enabling Zero-Config Calling in the App
Once `https://<SIGNAL_DOMAIN>/healthz` returns `{"status":"ok"}`:
1. Set `DEFAULT_SIGNALING_SERVER_URL = "https://<SIGNAL_DOMAIN>"` in `VoipConfigStore.kt`.
2. Rebuild and release **`v1.8.1`** — every user auto-registers a unique `chaos_*` ID silently on first launch with **zero URL pasting**.

## Local Windows Docker Desktop Test
```powershell
cd server
docker compose -f docker-compose.yml -f docker-compose.local.yml up -d --build
```

## Multi-Region & China Notes
- Deploy at least two matching nodes (e.g., **EU/US** + **Singapore / Hong Kong**) behind GeoDNS or client endpoint failover.
- Always open `3478/udp`, `3478/tcp`, `443/tcp` (TURNS), and `49152-65535/udp` in your cloud firewall.
- If hosting a node *inside* mainland China, complete required local ICP/entity filing before going live.
- **Persistence:** This initial scaffold stores users in memory for fast development/testing; swap `Registry` to PostgreSQL/Redis before production launch.
