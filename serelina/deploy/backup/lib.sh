# shellcheck shell=bash
# Outils communs des scripts de l'image de sauvegarde (backup.sh, restore.sh, snapshots.sh, archive-020.sh).
# Chargé par eux (`. lib.sh`), jamais lancé seul. Ne lit que des variables posées par k3s.

# Une ligne JSON par événement, jamais de donnée.
#   log <niveau> <événement> [champs JSON en plus, déjà formatés, valeurs sûres]
# LOG_FIELDS : des champs ajoutés à chaque ligne (backup.sh y met le type de sauvegarde).
log() {
  printf '{"ts":"%s","level":"%s","event":"%s"%s%s}\n' \
    "$(date -u +%Y-%m-%dT%H:%M:%S.%3NZ)" "$1" "$2" "${LOG_FIELDS:-}" "${3:-}"
}

# Le mot de passe de PostgreSQL, lu dans le fichier monté depuis le Secret serelina-db.
use_pg_password_file() {
  export PGPASSWORD; PGPASSWORD="$(cat "$PGPASSWORD_FILE")"
}

# restic et rclone : caches dans /tmp (seul dossier inscriptible du conteneur).
# Le dépôt rclone « gdrive » est décrit par des variables, comme dans la 0.20 (server/src/backups.js) :
# rclone ne voit que les fichiers qu'il a créés lui-même (drive.file).
export RESTIC_CACHE_DIR=/tmp/restic-cache RCLONE_CONFIG=/tmp/rclone.conf
if [[ "$RESTIC_REPOSITORY" == rclone:gdrive:* ]]; then
  export RCLONE_CONFIG_GDRIVE_TYPE=drive RCLONE_CONFIG_GDRIVE_SCOPE=drive.file
  export RCLONE_CONFIG_GDRIVE_TOKEN="${RCLONE_GDRIVE_TOKEN:?RCLONE_GDRIVE_TOKEN is missing}"
fi
