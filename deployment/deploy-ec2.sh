#!/usr/bin/env bash
set -euo pipefail
umask 077

read -r command revision extra
if [[ "$command" != deploy || ! "$revision" =~ ^[0-9a-f]{40}$ || -n "$extra" ]]; then
  echo 'Expected deploy followed by a Git commit SHA.' >&2
  exit 2
fi

state=/var/lib/peopledesk
source_repo="$state/source.git"
env_file=/home/ubuntu/hrms_aws/hcl-1540/.env.hrms
host=18-234-111-59.sslip.io

exec 9>"$state/deploy.lock"
flock 9
git --git-dir="$source_repo" fetch --no-tags origin '+refs/heads/main:refs/heads/main'
if [[ "$(git --git-dir="$source_repo" rev-parse refs/heads/main)" != "$revision" ]]; then
  echo 'main has advanced. Deploy the workflow for its current revision.' >&2
  exit 1
fi

release="$state/releases/$revision"
mkdir -p "$state/releases"
if [[ ! -d "$release" ]]; then
  staging=$(mktemp -d "$state/releases/.staging.XXXXXXXX")
  trap 'rm -rf -- "$staging"' EXIT
  git --git-dir="$source_repo" archive "$revision" | tar -x -C "$staging"
  mv -- "$staging" "$release"
  trap - EXIT
fi

cd "$release"
compose() {
  docker compose --project-name hcl-1540 --parallel 2 --env-file "$env_file" \
    -f docker-compose.hrms.yml -f docker-compose.hrms.production.yml \
    -f docker-compose.hrms.aws.yml "$@"
}

compose config --quiet
compose build
compose up -d --no-build --wait --wait-timeout 180
for service in api auth; do
  curl --fail --silent --show-error --retry 20 --retry-delay 3 --max-time 10 \
    "https://$service.$host/actuator/health"
  printf '\n'
done
curl --fail --silent --show-error --retry 10 --retry-delay 3 --max-time 10 \
  "https://people.$host/login/callback" --output /dev/null
printf '%s\n' "$revision" > "$state/current-revision"
