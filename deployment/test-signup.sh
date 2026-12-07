#!/usr/bin/env bash
set -euo pipefail
umask 077
work=$(mktemp -d)
compose() { docker compose --project-name peopledesk-signup-ci --parallel 2 --env-file "$work/env" -f docker-compose.hrms.yml -f "$work/mysql.yml" "$@"; }
cleanup() {
  local result=$?
  if (( result != 0 )); then
    compose ps || true
    compose logs --tail 65 auth attendance payroll gateway 2>&1 \
      | sed -E 's#(https?://[^:[:space:]]+:)[^@[:space:]]+@#\1[redacted]@#g' \
      | grep -E 'Caused by:|FeignException|Unable to find instance|Application run failed' | tail -25 || true
  fi
  compose down --volumes --remove-orphans >/dev/null 2>&1 || true
  rm -rf "$work"
}
trap cleanup EXIT

cat > "$work/mysql.yml" <<'YAML'
services:
  mysql:
    environment:
      MYSQL_ROOT_HOST: "%"
YAML
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out "$work/private" 2>/dev/null
openssl pkey -in "$work/private" -pubout -out "$work/public"
oneline() { awk '{printf "%s%s", (NR == 1 ? "" : "\\n"), $0}' "$1"; }
service_password=$(openssl rand -hex 24)
export TEST_LEGACY_PASSWORD=$(openssl rand -hex 24)
export TEST_SIGNUP_PASSWORD=$(openssl rand -hex 24)
root_password=$(openssl rand -hex 24)
{
  printf 'MYSQL_ROOT_PASSWORD=%s\nDB_USERNAME=root\nDB_PASSWORD=%s\n' "$root_password" "$root_password"
  printf 'EUREKA_USERNAME=registry\nEUREKA_PASSWORD=%s\n' "$(openssl rand -hex 24)"
  printf "JWT_PRIVATE_KEY_PEM='%s'\nJWT_PUBLIC_KEY_PEM='%s'\n" "$(oneline "$work/private")" "$(oneline "$work/public")"
  printf 'JWT_KEY_ID=signup-ci\nOIDC_CLIENT_ID=peopledesk-web\n'
  printf 'AUTH_RATE_LIMIT_HMAC_KEY=%s\n' "$(openssl rand -hex 24)"
  printf 'PAYROLL_SERVICE_CLIENT_ID=payroll-service\nPAYROLL_SERVICE_CLIENT_SECRET=%s\n' "$service_password"
  printf "PAYROLL_SERVICE_CLIENT_SECRET_HASH='%s'\n" "$(printf '%s\n' "$service_password" | htpasswd -niBC 12 payroll | cut -d: -f2)"
  printf "BOOTSTRAP_ADMIN_PASSWORD_HASH='%s'\n" "$(printf '%s\n' "$TEST_LEGACY_PASSWORD" | htpasswd -niBC 12 legacy | cut -d: -f2)"
  cat <<'ENV'
BOOTSTRAP_ADMIN_EMAIL=legacy@example.invalid
JWT_ISSUER_URI=http://localhost:8083
OIDC_REDIRECT_URI=http://localhost:5173/login/callback
OIDC_POST_LOGOUT_REDIRECT_URI=http://localhost:5173/login
SIGNUP_ENABLED=true
ENV
} > "$work/env"

compose up -d --build mysql auth eureka
ready() { curl -fsS --retry 45 --retry-delay 2 --retry-all-errors --max-time 3 "$1" >/dev/null; }
ready http://localhost:8083/actuator/health
compose up -d --build frontend
ready http://localhost:8080/actuator/health
ready http://localhost:5173/register
python3 deployment/test-signup.py verify
compose restart mysql
compose up -d --no-build --wait --wait-timeout 120 mysql
compose restart auth
ready http://localhost:8083/actuator/health
python3 deployment/test-signup.py persistence
