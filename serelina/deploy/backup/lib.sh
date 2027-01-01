# shellcheck shell=bash
# Outils communs des scripts de l'image de sauvegarde (backup.sh, restore.sh, snapshots.sh).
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

# Dans les premières secondes d'un conteneur, la base peut refuser la connexion, sans doute le temps que k3s applique
# la règle réseau qui la lui ouvre (k3s/base/network-policies.yaml). On attend donc, environ une minute au plus.
wait_for_db() {
  local end=$((SECONDS + 60))
  until pg_isready --quiet --timeout=3; do
    if [ "$SECONDS" -ge "$end" ]; then log ERROR backup.db.unreachable; return 1; fi
    sleep 2
  done
}

# restic : son cache dans /tmp (seul dossier inscriptible du conteneur). Il parle lui-même à Cloudflare R2 (S3),
# avec les variables AWS_* du Secret serelina-backup-env.
export RESTIC_CACHE_DIR=/tmp/restic-cache
