#!/usr/bin/env bash
# Only deploy the published, scanned digest. Keep the previous revision for rollback.
set -euo pipefail
namespace=${1:?namespace required}
digest=${2:?image digest required}
[[ "$namespace" == staging || "$namespace" == production ]] || exit 2
[[ "$digest" =~ ^sha256:[a-f0-9]{64}$ ]] || { echo 'Invalid digest' >&2; exit 2; }
image="ghcr.io/${GITHUB_REPOSITORY,,}@$digest"
k=(kubectl --request-timeout=20s -n "$namespace")
deployment=deployment/location-api
"${k[@]}" get "$deployment" -o name >/dev/null || {
  echo 'Cannot find location-api. Check cluster access and bootstrap the overlay with Ansible.' >&2
  exit 1
}
"${k[@]}" set image "$deployment" "api=$image"
kubectl -n "$namespace" rollout status "$deployment" --timeout=180s
actual=$("${k[@]}" get "$deployment" -o 'jsonpath={.spec.template.spec.containers[?(@.name=="api")].image}')
[[ "$actual" == "$image" ]] || { echo 'Unexpected deployed image' >&2; exit 1; }
# Check the running API, not just the Deployment. Bind only to loopback.
kubectl -n "$namespace" port-forward --address 127.0.0.1 "$deployment" 18081:8080 &
forward=$!
trap 'kill "$forward" 2>/dev/null || true; wait "$forward" 2>/dev/null || true' EXIT
for attempt in {1..15}; do
  if curl -fsS --max-time 3 http://127.0.0.1:18081/actuator/health/readiness 2>/dev/null |
      python3 -c 'import json,sys; sys.exit(json.load(sys.stdin).get("status") != "UP")' 2>/dev/null; then
    echo "Ready: $namespace $digest"
    exit 0
  fi
  kill -0 "$forward" 2>/dev/null || break
  sleep 1
done
echo 'Readiness check failed' >&2
exit 1
