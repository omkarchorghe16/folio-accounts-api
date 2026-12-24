#!/usr/bin/env bash
# Deploys folio-accounts-api to Docker Desktop Kubernetes (namespace dev). The image must exist already:
#   docker build --tag folio-accounts-api:<tag> .
# Secrets come from application-k8s.env (git-ignored). When it is missing, it is created from folio-portfolio-api's
# ignored application-k8s.env (same database, same browser origin), the placeholder admin sign in (admin / admin) and a
# new RSA key pair, so that tokens survive restarts. Nothing secret is printed.
set -euo pipefail

if [[ $# -ne 1 || ! $1 =~ ^[A-Za-z0-9_][A-Za-z0-9_.-]{0,127}$ ]]; then
  printf 'Usage: bash scripts/deploy-local-k8s.sh <local-image-tag>\n' >&2
  exit 2
fi

for command_name in kubectl docker curl; do
  if ! command -v "$command_name" >/dev/null 2>&1; then
    printf '%s is required for local Kubernetes deployment.\n' "$command_name" >&2
    exit 1
  fi
done

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
secret_file="${APP_SECRETS_FILE:-${repo_root}/application-k8s.env}"
portfolio_secret_file="$(cd "${repo_root}/.." && pwd)/folio-portfolio-api/application-k8s.env"
image="folio-accounts-api:$1"
port_forward_pid=""
port_forward_log=""

cleanup() {
  if [[ -n "$port_forward_pid" ]]; then
    kill "$port_forward_pid" 2>/dev/null || true
    wait "$port_forward_pid" 2>/dev/null || true
  fi
  if [[ -n "$port_forward_log" ]]; then
    rm -f "$port_forward_log"
  fi
}
trap cleanup EXIT

create_secret_file() {
  [[ -s "$portfolio_secret_file" ]] || {
    printf 'Missing %s and %s. Create the secrets file (see docs/setup.md).\n' "$secret_file" "$portfolio_secret_file" >&2
    exit 1
  }
  command -v openssl >/dev/null 2>&1 || { printf 'openssl is required to create the signing key.\n' >&2; exit 1; }
  local key_dir
  key_dir="$(mktemp -d)"
  openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "${key_dir}/private.pem" 2>/dev/null
  openssl pkey -in "${key_dir}/private.pem" -pubout -out "${key_dir}/public.pem" 2>/dev/null
  umask 077
  {
    grep -E '^(POSTGRES_URL|POSTGRES_USER|POSTGRES_PASSWORD|FRONTEND_ORIGIN|APP_LOG_LEVEL)=' "$portfolio_secret_file"
    printf 'ADMIN_USERNAME=admin\nADMIN_PASSWORD=admin\n'
    # One line each: the service accepts the PEM text without line breaks.
    printf 'AUTH_PRIVATE_KEY_PEM=%s\n' "$(grep -v -- '-----' "${key_dir}/private.pem" | tr -d '\n')"
    printf 'AUTH_PUBLIC_KEY_PEM=%s\n' "$(grep -v -- '-----' "${key_dir}/public.pem" | tr -d '\n')"
  } > "$secret_file"
  rm -rf "$key_dir"
  printf 'Created %s (git-ignored). Change ADMIN_PASSWORD there outside local development.\n' "$secret_file"
}

[[ -s "$secret_file" ]] || create_secret_file

current_context="$(kubectl config current-context)"
if [[ "$current_context" != "docker-desktop" ]]; then
  printf 'Refusing deployment: current kubectl context is %s, expected docker-desktop.\n' "$current_context" >&2
  exit 1
fi

if ! docker image inspect "$image" >/dev/null 2>&1; then
  printf 'Local image %s was not found. Build it first: docker build --tag %s .\n' "$image" "$image" >&2
  exit 1
fi

kubectl apply -f "${repo_root}/k8s/00-namespace.yaml"
kubectl create secret generic folio-accounts-secrets \
  --namespace dev \
  --from-env-file="$secret_file" \
  --dry-run=client \
  --output yaml | kubectl apply -f -

kubectl apply -f "${repo_root}/k8s/service.yaml"
sed "s|folio-accounts-api:REPLACE_WITH_LOCAL_TAG|${image}|" "${repo_root}/k8s/deployment.yaml" | kubectl apply -f -

kubectl rollout restart --namespace dev deployment/folio-accounts-api
kubectl rollout status --namespace dev deployment/folio-accounts-api

# Keep the Mac's disk in check: the image just deployed and the one before it stay (images in use are kept too).
{ docker images "${image%:*}" --format '{{.CreatedAt}}|{{.Tag}}' | sort -r | cut -d'|' -f2 \
    | grep -vxE "<none>|local|previous|${image##*:}" | tail -n +2 || true; } \
  | while read -r old_tag; do docker rmi "${image%:*}:${old_tag}" >/dev/null 2>&1 || true; done
# Build cache: drop the least recently used beyond 10 GB, so recent builds are still reused.
docker builder prune --all --force --max-used-space 10GB >/dev/null 2>&1 || true

port_forward_log="$(mktemp)"
kubectl port-forward --address 127.0.0.1 --namespace dev service/folio-accounts-api 18083:80 >"$port_forward_log" 2>&1 &
port_forward_pid=$!

for _ in {1..30}; do
  grep -Fq 'Forwarding from 127.0.0.1:18083' "$port_forward_log" && break
  if ! kill -0 "$port_forward_pid" 2>/dev/null; then
    cat "$port_forward_log" >&2
    printf 'Unable to start the Kubernetes port-forward for the readiness check.\n' >&2
    exit 1
  fi
  sleep 1
done

# Readiness, then one read-only call that needs the database (the registration lists).
for path in /actuator/health/readiness /api/v1/registration/options; do
  passed=false
  for _ in {1..15}; do
    if curl --connect-timeout 2 --max-time 10 --fail --silent --output /dev/null "http://127.0.0.1:18083${path}"; then
      passed=true
      break
    fi
    sleep 2
  done
  if [[ "$passed" != true ]]; then
    printf 'Smoke test failed: http://127.0.0.1:18083%s\n' "$path" >&2
    exit 1
  fi
  printf 'Smoke test passed: %s\n' "$path"
done
