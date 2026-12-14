#!/usr/bin/env bash
# OS hardening for the Fintracker host. Knows nothing about the app.
#   harden.sh --user NAME            stage A: everything except SSH login
#   harden.sh --user NAME --lock     stage B: key + TOTP, rolls back unless confirmed
#   harden.sh --user NAME --confirm  from a new NAME session via sudo: keep stage B
#   harden.sh --user NAME --check    report only
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
files="$here/files"
rollback_minutes=10
packages=(fail2ban libpam-google-authenticator libqrencode4 libpam-tmpdir apparmor-utils ufw unattended-upgrades needrestart python3-systemd)
unwanted=(snapd binutils crash lynis menu)
private_paths=(/etc/crontab:600 /etc/ssh/sshd_config:600 /etc/cron.d:700 /etc/cron.daily:700 /etc/cron.hourly:700 /etc/cron.weekly:700 /etc/cron.monthly:700)
totp_setup="google-authenticator -t -d -f -r 3 -R 30 -w 3"
# Removing apport would also remove the ubuntu-server metapackage, so it is masked instead.
apport_units=(apport.service apport-forward.socket apport-autoreport.path apport-autoreport.timer)

# source -> destination, all mode 644
managed=(
  "sysctl.conf:/etc/sysctl.d/90-harden.conf"
  "modprobe.conf:/etc/modprobe.d/harden.conf"
  "coredump.conf:/etc/systemd/coredump.conf.d/harden.conf"
  "limits.conf:/etc/security/limits.d/harden.conf"
  "journald.conf:/etc/systemd/journald.conf.d/harden.conf"
  "fail2ban-jail.local:/etc/fail2ban/jail.d/harden.local"
  "fail2ban.local:/etc/fail2ban/fail2ban.d/harden.local"
  "needrestart.conf:/etc/needrestart/conf.d/harden.conf"
  "apt-unattended.conf:/etc/apt/apt.conf.d/52harden"
)

die() { echo "harden: $*" >&2; exit 1; }
usage() { die "usage: $0 --user NAME [--lock | --confirm | --check]"; }

mode=apply
user=""
while [[ $# -gt 0 ]]; do
  case "$1" in
    --user) [[ $# -ge 2 ]] || usage; user="$2"; shift 2 ;;
    --lock) mode=lock; shift ;;
    --confirm) mode=confirm; shift ;;
    --check) mode=check; shift ;;
    *) usage ;;
  esac
done
[[ "$user" =~ ^[a-z][a-z0-9_-]{0,31}$ ]] || usage
[[ $EUID -eq 0 ]] || die "run as root"

home_of() { getent passwd "$1" | cut -d: -f6 || true; }
password_state() { passwd -S "$1" 2>/dev/null | awk '{print $2}'; }
installed() { [[ "$(dpkg-query -W -f='${Status}' "$1" 2>/dev/null)" == "install ok installed" ]]; }
has_modern_key() { [[ -f "$1" ]] && grep -qE '^(ssh-ed25519|sk-ssh-ed25519@openssh.com) ' "$1"; }
sshd_conf() { local conf; conf="$(<"$files/sshd.conf")"; printf '%s\n' "${conf//@USER@/$user}"; }

preflight() {
  # shellcheck source=/dev/null
  . /etc/os-release
  [[ "$ID" == ubuntu && "$VERSION_ID" == 26.04 ]] || die "needs Ubuntu 26.04, found $PRETTY_NAME"
}

install_managed() {
  local entry
  for entry in "${managed[@]}"; do
    install -D -m 644 -o root -g root "$files/${entry%%:*}" "${entry#*:}"
  done
}

setup_user() {
  id "$user" &>/dev/null || adduser --disabled-password --comment "" "$user"
  usermod -aG sudo "$user"
  if id -nG "$user" | tr ' ' '\n' | grep -qx docker; then gpasswd -d "$user" docker; fi
  local home group
  home="$(home_of "$user")"
  group="$(id -gn "$user")"
  install -d -m 700 -o "$user" -g "$group" "$home/.ssh"
  [[ -s "$home/.ssh/authorized_keys" ]] ||
    install -m 600 -o "$user" -g "$group" /root/.ssh/authorized_keys "$home/.ssh/authorized_keys"
  if [[ "$(password_state "$user")" != P && -t 0 ]]; then
    echo "Set $user's password. It is only for sudo, never for SSH."
    passwd "$user"
  fi
}

restrict_paths() {
  local entry
  for entry in "${private_paths[@]}"; do chmod "${entry#*:}" "${entry%%:*}"; done
}

disable_apport() {
  installed apport || return 0
  sed -i 's/^enabled=1$/enabled=0/' /etc/default/apport
  systemctl disable --now "${apport_units[@]}"
  systemctl mask "${apport_units[@]}"
}

setup_shm() {
  grep -qE '^\S+\s+/dev/shm\s' /etc/fstab ||
    echo 'tmpfs /dev/shm tmpfs defaults,nosuid,nodev,noexec 0 0' >>/etc/fstab
  mount -o remount,nosuid,nodev,noexec /dev/shm
}

setup_ufw() {
  sed -i 's|^IPT_SYSCTL=.*|IPT_SYSCTL=/etc/sysctl.d/90-harden.conf|' /etc/default/ufw
  ufw default deny incoming
  ufw default allow outgoing
  ufw allow 22/tcp comment ssh
  ufw logging low
  ufw --force enable
}

apply() {
  preflight
  has_modern_key /root/.ssh/authorized_keys ||
    die "root's authorized_keys needs an ssh-ed25519 or sk-ssh-ed25519 key"
  export DEBIAN_FRONTEND=noninteractive
  local dpkg_opts=(-o Dpkg::Options::=--force-confdef -o Dpkg::Options::=--force-confold)
  apt-get update
  apt-get -y "${dpkg_opts[@]}" full-upgrade
  apt-get -y "${dpkg_opts[@]}" install --no-install-recommends "${packages[@]}"
  local pkg present=()
  for pkg in "${unwanted[@]}"; do if installed "$pkg"; then present+=("$pkg"); fi; done
  if [[ ${#present[@]} -gt 0 ]]; then apt-get -y purge "${present[@]}"; fi
  timedatectl set-timezone Etc/UTC

  setup_user
  install_managed
  restrict_paths
  disable_apport
  sysctl --quiet --system
  systemctl restart systemd-journald
  setup_shm
  systemctl enable fail2ban
  systemctl restart fail2ban
  systemctl enable --now unattended-upgrades.service apt-daily.timer apt-daily-upgrade.timer
  systemctl mask ctrl-alt-del.target
  setup_ufw

  if check; then
    echo "All checks pass."
    return
  fi
  cat <<EOF

Stage A done. Next, as $user:
  1. If FAIL lists the password: ssh -t root@<host> passwd $user
  2. ssh $user@<host>, then run: $totp_setup
     Scan the QR code; keep the emergency codes in your password manager.
  3. sudo bash $0 --user $user --lock
EOF
}

lock() {
  preflight
  local home secret
  home="$(home_of "$user")"
  secret="$home/.google_authenticator"
  [[ -f "$secret" ]] || die "no TOTP secret: log in as $user and run: $totp_setup"
  [[ "$(stat -c '%a %U' "$secret")" == "400 $user" ]] || die "$secret must be mode 400 and owned by $user"
  [[ "$(password_state "$user")" == P ]] || die "$user has no password, so sudo would not work after the lock"
  has_modern_key "$home/.ssh/authorized_keys" || die "$user needs an ssh-ed25519 or sk-ssh-ed25519 key"
  installed libpam-google-authenticator || die "run stage A first"

  [[ -f /etc/pam.d/sshd.orig ]] || cp -p /etc/pam.d/sshd /etc/pam.d/sshd.orig
  install -m 755 -o root -g root "$files/harden-rollback" /usr/local/sbin/harden-rollback
  systemctl stop harden-rollback.timer 2>/dev/null || true
  systemctl reset-failed harden-rollback.service 2>/dev/null || true
  systemd-run --quiet --unit=harden-rollback --on-active="${rollback_minutes}m" /usr/local/sbin/harden-rollback

  sshd_conf >/etc/ssh/sshd_config.d/00-harden.conf
  chmod 644 /etc/ssh/sshd_config.d/00-harden.conf
  install -m 644 -o root -g root "$files/pam-sshd" /etc/pam.d/sshd
  if ! sshd -t; then
    systemctl stop harden-rollback.timer
    /usr/local/sbin/harden-rollback
    die "sshd -t failed; rolled back"
  fi
  systemctl reload-or-restart ssh.service
  cat <<EOF

SSH now needs key + code. Keep this session open.
Within $rollback_minutes minutes, in a new terminal:
  ssh $user@<host>              (asks for the code)
  sudo bash $0 --user $user --confirm
Otherwise the SSH change rolls back on its own.
EOF
}

confirm() {
  [[ "${SUDO_USER:-}" == "$user" ]] || die "run this via sudo from a new $user session"
  systemctl is-active --quiet harden-rollback.timer || die "no pending rollback; run --lock again"
  systemctl stop harden-rollback.timer
  passwd -l root >/dev/null
  check
}

fails=0
pass() { printf 'ok    %s\n' "$1"; }
fail() { printf 'FAIL  %s\n' "$1"; fails=$((fails + 1)); }
expect() {
  local name="$1"
  shift
  if "$@" &>/dev/null; then pass "$name"; else fail "$name"; fi
}

check_files() {
  local entry
  for entry in "${managed[@]}"; do
    expect "file ${entry#*:}" cmp -s "$files/${entry%%:*}" "${entry#*:}"
  done
}

check_sysctl() {
  local key value
  while IFS='=' read -r key value; do
    key="${key// /}"
    value="${value// /}"
    [[ -z "$key" || "$key" == \#* ]] && continue
    expect "sysctl $key = $value" test "$(sysctl -n "$key" 2>/dev/null)" = "$value"
  done <"$files/sysctl.conf"
}

check_sshd() {
  local effective key value
  effective="$(sshd -T -C "user=$user,host=check,addr=192.0.2.1" 2>/dev/null || true)"
  while read -r key value; do
    [[ -z "$key" ]] && continue
    expect "sshd $key $value" grep -qxF "${key,,} $value" <<<"$effective"
  done < <(sshd_conf)
  expect "pam sshd is the TOTP stack" cmp -s "$files/pam-sshd" /etc/pam.d/sshd
}

# Ports opened by ops/deploy carry a ufw comment starting "deploy:".
deploy_ports() {
  ufw show added | grep "comment 'deploy: " | grep -oE 'allow [0-9]+/tcp' | grep -oE '[0-9]+' | sort -un || true
}

listeners_only_ssh_and_deploy() {
  local allowed proto address
  allowed="$(printf '22\n%s\n' "$(deploy_ports)")"
  while read -r proto address; do
    [[ "$proto" == tcp ]] || return 1
    grep -qx "${address##*:}" <<<"$allowed" || return 1
  done < <(ss -Htuln | awk '$5 !~ /^(127\.|\[::1\]|.*%lo:)/ {print $1, $5}' | sort -u)
  ss -Htln | awk '{print $4}' | grep -qx '0.0.0.0:22'
}

check() {
  fails=0
  local home pkg entry
  home="$(home_of "$user")"
  expect "user $user exists" id "$user"
  expect "$user is in sudo" bash -c "id -nG '$user' | tr ' ' '\n' | grep -qx sudo"
  expect "$user is not in docker" bash -c "! id -nG '$user' | tr ' ' '\n' | grep -qx docker"
  expect "$user has a password (for sudo)" test "$(password_state "$user")" = P
  expect "$user has an ed25519 key" has_modern_key "$home/.ssh/authorized_keys"
  expect "$user has a TOTP secret, mode 400" test "$(stat -c '%a %U' "$home/.google_authenticator" 2>/dev/null)" = "400 $user"
  expect "root password locked" test "$(password_state root)" = L
  for pkg in "${packages[@]}"; do expect "package $pkg" installed "$pkg"; done
  for pkg in "${unwanted[@]}"; do expect "package $pkg absent" bash -c "! dpkg-query -W -f='\${Status}' '$pkg' 2>/dev/null | grep -q 'install ok installed'"; done
  for entry in "${private_paths[@]}"; do
    expect "mode ${entry#*:} ${entry%%:*}" test "$(stat -c '%a' "${entry%%:*}" 2>/dev/null)" = "${entry#*:}"
  done
  expect "timezone UTC" test "$(timedatectl show -p Timezone --value)" = Etc/UTC
  expect "clock synchronized" test "$(timedatectl show -p NTPSynchronized --value)" = yes
  expect "apparmor enabled" aa-enabled -q
  expect "per-user temp dirs (pam_tmpdir)" grep -q pam_tmpdir /etc/pam.d/common-session
  expect "apport masked" test "$(systemctl is-enabled apport.service 2>/dev/null || true)" = masked
  expect "core dumps not piped to apport" bash -c "! grep -q apport /proc/sys/kernel/core_pattern"
  check_files
  check_sysctl
  expect "modules blocked (dccp)" bash -c "modprobe -n -v dccp 2>&1 | grep -q /bin/false"
  expect "/dev/shm nosuid,nodev,noexec" bash -c "findmnt -no OPTIONS /dev/shm | tr ',' '\n' | grep -cxE 'nosuid|nodev|noexec' | grep -qx 3"
  expect "ufw active" bash -c "ufw status | grep -qx 'Status: active'"
  expect "ufw default deny in, allow out" bash -c "ufw status verbose | grep -q 'Default: deny (incoming), allow (outgoing)'"
  expect "ufw allows only 22/tcp, plus rules marked deploy:" test "$(ufw show added | grep '^ufw ' | grep -v "comment 'deploy: " | paste -sd ' ')" = "ufw allow 22/tcp comment 'ssh'"
  expect "ufw covers IPv6" grep -qx 'IPV6=yes' /etc/default/ufw
  expect "ufw applies our sysctl file" grep -qx 'IPT_SYSCTL=/etc/sysctl.d/90-harden.conf' /etc/default/ufw
  expect "fail2ban sshd jail" fail2ban-client status sshd
  expect "unattended upgrades on" bash -c "apt-config dump APT::Periodic::Unattended-Upgrade | grep -qF '\"1\"'"
  expect "reboot window 04:00" bash -c "apt-config dump Unattended-Upgrade::Automatic-Reboot-Time | grep -qF '\"04:00\"'"
  expect "apt-daily-upgrade timer" systemctl is-active --quiet apt-daily-upgrade.timer
  expect "ctrl-alt-del does not reboot" test "$(systemctl is-enabled ctrl-alt-del.target 2>/dev/null)" = masked
  check_sshd
  expect "no pending SSH rollback" bash -c "! systemctl is-active --quiet harden-rollback.timer"
  expect "public listeners: ssh, plus ports marked deploy: in ufw" listeners_only_ssh_and_deploy
  [[ -f /run/reboot-required ]] && echo "note  reboot required"
  echo "$fails failed"
  [[ $fails -eq 0 ]]
}

case "$mode" in
  apply) apply ;;
  lock) lock ;;
  confirm) confirm ;;
  check) check ;;
esac
