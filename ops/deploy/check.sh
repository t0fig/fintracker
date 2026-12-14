#!/usr/bin/env bash
# Checks the deployed stack and the host setup it relies on. Report only.
set -euo pipefail

app=/opt/fintracker
[[ $EUID -eq 0 ]] || { echo "check: run as root" >&2; exit 1; }
host="$(grep -m1 '^HOST=' "$app/.env" | cut -d= -f2)"
deployed="$(cat /var/lib/fintracker/deployed 2>/dev/null || true)"
containers=(fintracker_database fintracker_iam fintracker_api fintracker_frontend fintracker_reverse_proxy)

fails=0
pass() { printf 'ok    %s\n' "$1"; }
fail() { printf 'FAIL  %s\n' "$1"; fails=$((fails + 1)); }
expect() {
  local name="$1"
  shift
  if "$@" &>/dev/null; then pass "$name"; else fail "$name"; fi
}

expect "docker logs go to journald" test "$(docker info --format '{{.LoggingDriver}}')" = journald
expect "docker live-restore on" test "$(docker info --format '{{.LiveRestoreEnabled}}')" = true
expect "docker repository signed by its key" grep -qx 'Signed-By: /etc/apt/keyrings/docker.asc' /etc/apt/sources.list.d/docker.sources
expect "docker in unattended upgrades" test -f /etc/apt/apt.conf.d/53fintracker-docker
expect "ufw allows 80/tcp and 443/tcp" bash -c "ufw show added | grep -q \"allow 80/tcp comment 'deploy: http'\" && ufw show added | grep -q \"allow 443/tcp comment 'deploy: https'\""
expect ".env readable by root only" test "$(stat -c '%a %U' "$app/.env")" = "600 root"
expect "certbot timer active" systemctl is-active --quiet certbot.timer
expect "renewal through the webroot" grep -q '^authenticator = webroot' "/etc/letsencrypt/renewal/$host.conf"
expect "renewal reloads nginx" test -x /etc/letsencrypt/renewal-hooks/deploy/fintracker-reload-nginx

for c in "${containers[@]}"; do
  expect "$c healthy" test "$(docker inspect -f '{{.State.Health.Status}}' "$c" 2>/dev/null)" = healthy
done
for c in fintracker_iam fintracker_api fintracker_frontend; do
  expect "$c runs commit ${deployed:0:7}" bash -c "docker inspect -f '{{.Config.Image}}' $c | grep -q ':$deployed\$'"
done
expect "only nginx publishes ports, 80 and 443" test "$(docker ps --format '{{.Names}} {{.Ports}}' | grep -E '(0\.0\.0\.0|\[::\]):' | sed -E 's/ .*//' | sort -u | paste -sd ' ')" = fintracker_reverse_proxy

expect "https://$host/ answers 200" test "$(curl -s -o /dev/null -w '%{http_code}' "https://$host/")" = 200
if ip -6 addr show scope global | grep -q inet6; then
  expect "https://$host/ answers 200 over IPv6" test "$(curl -6 -s -o /dev/null -w '%{http_code}' --max-time 10 "https://$host/")" = 200
fi
expect "http:// redirects to https://" test "$(curl -s -o /dev/null -w '%{http_code} %{redirect_url}' "http://$host/")" = "301 https://$host/"
expect "HSTS header sent" bash -c "curl -sI 'https://$host/' | grep -qi '^strict-transport-security: max-age=31536000'"
expect "certificate valid for 14 more days" bash -c "echo | openssl s_client -connect '$host:443' -servername '$host' 2>/dev/null | openssl x509 -noout -checkend $((14 * 86400))"
expect "admin console not reachable" test "$(curl -s -o /dev/null -w '%{http_code}' "https://$host/auth/admin/")" = 404
expect "privacy page published" test "$(curl -s -o /dev/null -w '%{http_code}' "https://$host/privacy")" = 200

echo "$fails failed"
[[ $fails -eq 0 ]]
