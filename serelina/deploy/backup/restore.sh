#!/bin/bash
# Restauration de la base v1.0 depuis une sauvegarde restic (B-116, docs/v1/operations.md).
# Lancée par deploy/k3s/scripts/restore.sh, dans un Job, l'API arrêtée. Jamais automatiquement.
#   restore.sh <snapshot>   (un identifiant de `restic snapshots`, ou « latest »)
# Rejoue la copie avec le superutilisateur (PGUSER=postgres) : supprime puis recrée les objets du schéma
# serelina, dans une seule transaction (si une étape échoue, la base reste comme avant).
set -Eeuo pipefail

snapshot="${1:?usage: restore.sh <snapshot|latest>}"
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh" # log, use_pg_password_file, réglages restic et rclone
trap 'log ERROR backup.restore.failed' ERR
use_pg_password_file

log INFO backup.restore.started
restic dump --host serelina "$snapshot" serelina.dump \
  | pg_restore --no-password --dbname="$PGDATABASE" --clean --if-exists --single-transaction --exit-on-error
log INFO backup.restore.succeeded
