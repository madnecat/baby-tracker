#!/bin/bash
# Restauration de la base v1.0 depuis une sauvegarde restic (B-116, docs/v1/operations.md).
# Lancée par deploy/k3s/scripts/restore.sh, dans un Job, l'API arrêtée. Jamais automatiquement.
#   restore.sh <snapshot>   (un identifiant de `restic snapshots`, ou « latest »)
# Rejoue la copie avec le superutilisateur (PGUSER=postgres) : supprime puis recrée les objets du schéma
# serelina, dans une seule transaction (si une étape échoue, la base reste comme avant).
set -Eeuo pipefail

snapshot="${1:?usage: restore.sh <snapshot|latest>}"
log() { printf '{"ts":"%s","level":"%s","event":"%s"%s}\n' "$(date -u +%Y-%m-%dT%H:%M:%S.%3NZ)" "$1" "$2" "${3:-}"; }
trap 'log ERROR backup.restore.failed' ERR

export PGPASSWORD; PGPASSWORD="$(cat "$PGPASSWORD_FILE")"
export RESTIC_CACHE_DIR=/tmp/restic-cache RCLONE_CONFIG=/tmp/rclone.conf
if [[ "$RESTIC_REPOSITORY" == rclone:gdrive:* ]]; then
  export RCLONE_CONFIG_GDRIVE_TYPE=drive RCLONE_CONFIG_GDRIVE_SCOPE=drive.file
  export RCLONE_CONFIG_GDRIVE_TOKEN="${RCLONE_GDRIVE_TOKEN:?RCLONE_GDRIVE_TOKEN is missing}"
fi

log INFO backup.restore.started
restic dump --host serelina "$snapshot" serelina.dump \
  | pg_restore --no-password --dbname="$PGDATABASE" --clean --if-exists --single-transaction --exit-on-error
log INFO backup.restore.succeeded
