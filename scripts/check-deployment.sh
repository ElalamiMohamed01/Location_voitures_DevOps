#!/usr/bin/env bash
# No AWS calls; never print the value of a credential.
set -euo pipefail
missing=0
for name in AWS_REGION EKS_CLUSTER_NAME AWS_ROLE_ARN; do
  value="${!name-}"
  if [[ -z "${value//[[:space:]]/}" ]]; then
    echo "::error::Missing $name for ${1:?environment required}" >&2
    missing=1
  fi
done
(( missing == 0 )) || exit 1
[[ "$AWS_REGION" =~ ^[a-z]{2}(-[a-z]+)+-[0-9]+$ ]] || { echo 'Invalid AWS_REGION' >&2; exit 1; }
[[ "$EKS_CLUSTER_NAME" =~ ^[A-Za-z0-9][A-Za-z0-9_-]{0,99}$ ]] || { echo 'Invalid EKS_CLUSTER_NAME' >&2; exit 1; }
[[ "$AWS_ROLE_ARN" =~ ^arn:aws:iam::[0-9]{12}:role/[a-zA-Z0-9_+=,.@/-]+$ ]] || { echo 'Invalid AWS_ROLE_ARN' >&2; exit 1; }
