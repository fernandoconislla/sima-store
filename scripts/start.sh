#!/bin/sh
# SIMA Store starts without requiring a user-created .env.
set -eu

SECRET_FILE="/data/.jwt-secret"
if [ -z "${JWT_SECRET:-}" ]; then
  if [ ! -s "$SECRET_FILE" ]; then
    umask 077
    python -c 'import secrets; print(secrets.token_hex(32))' > "$SECRET_FILE"
    echo "SIMA Store: generated and saved a new JWT signing key in the persistent Docker volume."
  fi
  JWT_SECRET=$(cat "$SECRET_FILE")
  export JWT_SECRET
fi

exec uvicorn app.main:app --host 0.0.0.0 --port "${PORT:-8100}" --workers 1
