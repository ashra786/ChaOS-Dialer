#!/usr/bin/env bash
set -euo pipefail

# One-command Ubuntu VPS setup for ChaOS Dialer Phase 3/5 (Oracle Cloud Always Free / Hetzner / DO / Vultr).
# Run from the repository root or server/ directory on your VPS:
#   bash server/deploy-vps.sh

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

read -rp "Signaling domain (e.g. signal.yourdomain.com): " SIGNAL_DOMAIN
read -rp "TURN domain (e.g. turn.yourdomain.com, can be same as signaling if separate port): " TURN_DOMAIN
read -rp "VPS public IPv4 address: " VPS_PUBLIC_IP

if [[ -z "$SIGNAL_DOMAIN" || -z "$TURN_DOMAIN" || -z "$VPS_PUBLIC_IP" ]]; then
  echo "ERROR: All three values are required."
  exit 1
fi

if ! command -v docker >/dev/null 2>&1; then
  echo "Installing Docker..."
  curl -fsSL https://get.docker.com | sh
fi

if ! docker compose version >/dev/null 2>&1; then
  echo "ERROR: docker compose plugin not found. Install docker-compose-plugin first."
  exit 1
fi

SECRET="$(openssl rand -hex 32)"

cat > "$SCRIPT_DIR/.env" <<EOF
TURN_HOST=${TURN_DOMAIN}
TURN_SHARED_SECRET=${SECRET}
ALLOWED_ORIGIN=
EOF

cat > "$SCRIPT_DIR/Caddyfile" <<EOF
${SIGNAL_DOMAIN} {
    reverse_proxy signaling:8443
}
EOF

cat > "$SCRIPT_DIR/coturn/turnserver.conf" <<EOF
listening-port=3478
listening-ip=0.0.0.0
external-ip=${VPS_PUBLIC_IP}
realm=${TURN_DOMAIN}
server-name=${TURN_DOMAIN}
use-auth-secret
static-auth-secret=${SECRET}
fingerprint
lt-cred-mech
no-cli
no-multicast-peers
no-loopback-peers
denied-peer-ip=10.0.0.0-10.255.255.255
denied-peer-ip=172.16.0.0-172.31.255.255
denied-peer-ip=192.168.0.0-192.168.255.255
denied-peer-ip=127.0.0.0-127.255.255.255
denied-peer-ip=169.254.0.0-169.254.255.255
min-port=49152
max-port=65535
user-quota=4
total-quota=500
stale-nonce=600
log-file=stdout
EOF

echo "Starting ChaOS Dialer signaling + coturn + Caddy..."
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build

echo ""
echo "Deployment complete!"
echo "  Health check: https://${SIGNAL_DOMAIN}/healthz"
echo "  WebSocket:    wss://${SIGNAL_DOMAIN}/ws"
echo "  Set DEFAULT_SIGNALING_SERVER_URL in VoipConfigStore.kt to: https://${SIGNAL_DOMAIN}"
echo ""
echo "Note: For turns://...:443 fallback on strict firewalls, point coturn TLS cert/pkey"
echo "to your TLS certificate or run coturn on a dedicated TURN IP/host."
