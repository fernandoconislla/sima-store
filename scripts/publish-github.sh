#!/usr/bin/env bash
# Publica el repositorio principal por primera vez; necesita GitHub CLI autenticado.
set -euo pipefail
OWNER="fernandoconislla"
NAME="sima-store"
VISIBILITY="${1:-private}"
if [[ "$VISIBILITY" != "private" && "$VISIBILITY" != "public" ]]; then
  echo 'Uso: ./scripts/publish-github.sh [private|public]' >&2
  exit 2
fi
if ! command -v gh >/dev/null 2>&1; then
  echo 'Instala GitHub CLI (gh) e inicia sesión con: gh auth login' >&2
  exit 1
fi
if ! gh auth status >/dev/null 2>&1; then
  echo 'Autentícate antes de publicar: gh auth login' >&2
  exit 1
fi
cd "$(dirname "$0")/.."
if ! git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
  git init -b main
fi
if [[ -n "$(git status --porcelain)" ]]; then
  if ! git config user.name >/dev/null; then
    git config user.name "$(gh api user --jq .login)"
  fi
  if ! git config user.email >/dev/null; then
    git config user.email "$(gh api user --jq .login)@users.noreply.github.com"
  fi
  git add .
  git commit -m 'Import SIMA Store Python MVP, Swagger and brand identity'
fi
if gh repo view "$OWNER/$NAME" >/dev/null 2>&1; then
  echo "Repo existente: $OWNER/$NAME"
  if git remote get-url origin >/dev/null 2>&1; then
    git remote set-url origin "https://github.com/$OWNER/$NAME.git"
  else
    git remote add origin "https://github.com/$OWNER/$NAME.git"
  fi
  git push -u origin main
else
  gh repo create "$OWNER/$NAME" "--$VISIBILITY"     --description 'SIMA Store — Android digital game retailer lab (Python API, Swagger, brand assets)'     --source . --remote origin --push
fi
printf 'Publicado: https://github.com/%s/%s
' "$OWNER" "$NAME"
