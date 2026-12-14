#!/usr/bin/env bash
# Deploys a commit whose images CI published, then checks the result.
#   deploy.sh <40-character commit id>
set -euo pipefail

app=/opt/fintracker
die() { echo "deploy: $*" >&2; exit 1; }

[[ $# -eq 1 && "$1" =~ ^[0-9a-f]{40}$ ]] || die "usage: $0 <40-character commit id>"
[[ $EUID -eq 0 ]] || die "run as root"
sha="$1"
cd "$app"
[[ -f .env ]] || die "no $app/.env; run setup.sh first"
host="$(grep -m1 '^HOST=' .env | cut -d= -f2)"
[[ -n "$host" ]] || die "HOST is empty in $app/.env"

git fetch --quiet origin
git checkout --quiet --detach "$sha"

export FINTRACKER_VERSION="$sha"
compose=(docker compose -f docker-compose.yml -f ops/deploy/compose.prod.yml)
"${compose[@]}" pull --quiet

# The first certificate is issued before nginx exists, so certbot answers on :80 itself.
if [[ ! -d "/etc/letsencrypt/live/$host" ]]; then
  certbot certonly --standalone --non-interactive --agree-tos \
    --register-unsafely-without-email -d "$host"
fi

"${compose[@]}" up -d --wait --wait-timeout 900 --remove-orphans

# Renewals go through nginx's webroot, so nginx keeps running.
if grep -q '^authenticator = standalone' "/etc/letsencrypt/renewal/$host.conf"; then
  certbot reconfigure --non-interactive --cert-name "$host" \
    --webroot --webroot-path /var/www/acme
fi

install -d -m 755 /var/lib/fintracker
echo "$sha" >/var/lib/fintracker/deployed
bash "$app/ops/deploy/check.sh"
