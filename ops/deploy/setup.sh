#!/usr/bin/env bash
# Prepares a host hardened by ops/harden to run Fintracker. Safe to run again.
#   setup.sh --host fintracker.example.com
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
files="$here/files"
app=/opt/fintracker
repo=https://github.com/t0fig/fintracker.git
docker_key_fingerprint=9DC858229FC7DD38854AE2D88D81803C0EBFCD88
packages=(ca-certificates curl gnupg git openssl certbot nano)
docker_packages=(docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin)

die() { echo "setup: $*" >&2; exit 1; }

host=""
while [[ $# -gt 0 ]]; do
  case "$1" in
    --host) [[ $# -ge 2 ]] || die "--host needs a value"; host="$2"; shift 2 ;;
    *) die "usage: $0 --host NAME" ;;
  esac
done
[[ "$host" =~ ^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$ ]] || die "usage: $0 --host NAME"
[[ $EUID -eq 0 ]] || die "run as root"
# shellcheck source=/dev/null
. /etc/os-release
[[ "$ID" == ubuntu && "$VERSION_ID" == 26.04 ]] || die "needs Ubuntu 26.04, found $PRETTY_NAME"
ufw status | grep -qx 'Status: active' || die "run ops/harden first"

install_docker() {
  local key
  key="$(mktemp)"
  curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o "$key"
  [[ "$(gpg --show-keys --with-colons "$key" | awk -F: '$1 == "fpr" { print $10; exit }')" == "$docker_key_fingerprint" ]] ||
    die "Docker's signing key does not have the expected fingerprint"
  install -D -m 644 "$key" /etc/apt/keyrings/docker.asc
  rm -f "$key"
  cat >/etc/apt/sources.list.d/docker.sources <<EOF
Types: deb
URIs: https://download.docker.com/linux/ubuntu
Suites: $VERSION_CODENAME
Components: stable
Signed-By: /etc/apt/keyrings/docker.asc
EOF
  apt-get update
  apt-get -y install "${docker_packages[@]}"
  install -m 644 "$files/apt-docker.conf" /etc/apt/apt.conf.d/53fintracker-docker
  if ! cmp -s "$files/daemon.json" /etc/docker/daemon.json; then
    install -D -m 644 "$files/daemon.json" /etc/docker/daemon.json
    systemctl restart docker
  fi
  systemctl enable --now docker
}

setup_certbot() {
  install -d -m 755 /var/www/acme
  install -D -m 755 "$files/certbot-reload-nginx" /etc/letsencrypt/renewal-hooks/deploy/fintracker-reload-nginx
  systemctl enable --now certbot.timer
}

generate_env() {
  local key value
  while IFS='=' read -r key _ || [[ -n "$key" ]]; do
    [[ -z "$key" ]] && continue
    case "$key" in
      HOST) value="$host" ;;
      KEYCLOAK_REGISTRATION_ALLOWED) value=false ;;
      KEYCLOAK_GOOGLE_* | KEYCLOAK_GITHUB_*) value="" ;;
      PRIVACY_LOG_DAYS) value=14 ;;
      PRIVACY_*) value="" ;;
      *_USER | KEYCLOAK_ADMIN) value="u$(openssl rand -hex 8)" ;;
      DEMO_USER_PASSWORD) value="Dm-$(openssl rand -hex 24)-X9" ;;
      *) value="$(openssl rand -hex 24)" ;;
    esac
    printf '%s=%s\n' "$key" "$value"
  done <"$app/.env.template"
}

setup_app() {
  [[ -d "$app/.git" ]] || git clone --quiet "$repo" "$app"
  if [[ ! -f "$app/.env" ]]; then
    (umask 077 && generate_env >"$app/.env")
    echo "Wrote $app/.env with new random secrets. Fill in the PRIVACY_ values, then"
    echo "store a copy in your password manager:"
    echo "  sudo nano $app/.env"
  fi
  chmod 600 "$app/.env"
}

export DEBIAN_FRONTEND=noninteractive
apt-get -y install --no-install-recommends "${packages[@]}"
install_docker
ufw allow 80/tcp comment 'deploy: http'
ufw allow 443/tcp comment 'deploy: https'
setup_certbot
setup_app
echo "Setup done. Next: sudo bash $app/ops/deploy/deploy.sh <commit>"
