#!/bin/bash
# Sauvegarde de la base v1.0 (B-116, docs/v1/operations.md) :
#   pg_dump (compte serelina_backup, lecture seule) → restic (chiffre, garde l'historique) → rclone (Google Drive)
# Lancée par k3s : la nuit (CronJob serelina-backup) et avant chaque migration (deploy.sh).
# Écrit une ligne dans backup_runs (écran « Serveur ») et envoie un e-mail si elle échoue.
# Logs : une ligne JSON par événement (backup.started, backup.succeeded, backup.failed), jamais de donnée.
#
# Variables (posées par le CronJob, voir deploy/k3s/base/backup.yaml) :
#   BACKUP_KIND       nightly | pre_migration (sinon déduit du nom du Job : serelina-backup-pre-migration-…)
#   PGHOST, PGDATABASE, PGUSER, PGPASSWORD_FILE
#   RESTIC_REPOSITORY, RESTIC_PASSWORD_FILE, RCLONE_GDRIVE_TOKEN (si le dépôt est rclone:gdrive:…)
#   SMTP_URL, SMTP_USER, SMTP_PASSWORD, ALERT_FROM, ALERT_TO (facultatifs : l'e-mail d'échec)
#   DISK_PATH         un dossier sur le disque de la base, pour l'espace libre (facultatif)
set -Eeuo pipefail

kind="${BACKUP_KIND:-}"
if [ -z "$kind" ]; then
  case "${JOB_NAME:-}" in
    serelina-backup-pre-migration-*) kind=pre_migration ;;
    *) kind=nightly ;;
  esac
fi
case "$kind" in nightly | pre_migration) ;; *) echo "BACKUP_KIND must be nightly or pre_migration" >&2; exit 2 ;; esac

now_ms() { date +%s%3N; }
log() { # niveau, événement, champs JSON en plus (déjà formatés, valeurs sûres)
  printf '{"ts":"%s","level":"%s","event":"%s","kind":"%s"%s}\n' "$(date -u +%Y-%m-%dT%H:%M:%S.%3NZ)" "$1" "$2" "$kind" "${3:-}"
}

export PGPASSWORD; PGPASSWORD="$(cat "$PGPASSWORD_FILE")"
export RESTIC_CACHE_DIR=/tmp/restic-cache
# Le dépôt rclone « gdrive » est décrit par des variables, comme dans la 0.20 (server/src/backups.js) :
# rclone ne voit que les fichiers qu'il a créés lui-même (drive.file).
export RCLONE_CONFIG=/tmp/rclone.conf
if [[ "$RESTIC_REPOSITORY" == rclone:gdrive:* ]]; then
  export RCLONE_CONFIG_GDRIVE_TYPE=drive RCLONE_CONFIG_GDRIVE_SCOPE=drive.file
  export RCLONE_CONFIG_GDRIVE_TOKEN="${RCLONE_GDRIVE_TOKEN:?RCLONE_GDRIVE_TOKEN is missing}"
fi

started_at="$(date -u +%Y-%m-%dT%H:%M:%SZ)"
t0="$(now_ms)"
step=start
size=""

record() { # statut : une ligne dans backup_runs, que l'écran « Serveur » lit (B-114)
  local free=""
  if [ -n "${DISK_PATH:-}" ] && [ -d "$DISK_PATH" ]; then
    free="$(df -P "$DISK_PATH" | awk 'NR==2 { sub("%", "", $5); print 100 - $5 }')"
  fi
  psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 \
    -v kind="$kind" -v started="$started_at" -v status="$1" -v size="${size:-}" -v free="$free" <<'SQL' >/dev/null 2>&1 \
    || log WARN backup.record.failed
INSERT INTO backup_runs (kind, started_at, finished_at, status, size_bytes, disk_free_percent)
VALUES (:'kind', :'started', now(), :'status', NULLIF(:'size', '')::bigint, NULLIF(:'free', '')::smallint);
SQL
}

alert() { # l'e-mail « la sauvegarde a échoué » : sans donnée, seulement l'étape et l'heure
  if [ -z "${SMTP_URL:-}" ] || [ -z "${ALERT_TO:-}" ]; then
    log WARN backup.alert.skipped ',"reason":"smtp_not_configured"'
    return 0
  fi
  local mail=/tmp/alert.eml kind_label step_label
  case "$kind" in nightly) kind_label="de la nuit" ;; *) kind_label="d'avant migration" ;; esac
  case "$step" in
    repository) step_label="le dépôt des sauvegardes est introuvable ou illisible (Google Drive, mot de passe restic)" ;;
    dump) step_label="la copie de la base n'a pas pu être faite ou envoyée" ;;
    forget) step_label="la copie est faite, mais les anciennes sauvegardes n'ont pas pu être effacées" ;;
    *) step_label="étape « $step »" ;;
  esac
  {
    printf 'From: Serelina <%s>\r\nTo: <%s>\r\n' "$ALERT_FROM" "$ALERT_TO"
    printf 'Subject: Serelina : la sauvegarde a =?UTF-8?Q?=C3=A9chou=C3=A9?=\r\n'
    printf 'Date: %s\r\nAuto-Submitted: auto-generated\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\n' "$(date -R)"
    printf 'La sauvegarde %s de Serelina a échoué : %s.\r\n' "$kind_label" "$step_label"
    printf 'Commencée le %s (heure de Paris). Pas de nouvel essai automatique.\r\n\r\n' \
      "$(TZ=Europe/Paris date -d "$started_at" '+%d/%m/%Y à %H:%M')"
    printf 'Logs sur le VPS : kubectl -n serelina logs job/%s\r\n' "${JOB_NAME:-<nom du job>}"
  } >"$mail"
  local auth=()
  [ -n "${SMTP_USER:-}" ] && auth=(--user "$SMTP_USER:$SMTP_PASSWORD")
  if curl --silent --show-error --ssl-reqd --max-time 60 --url "$SMTP_URL" "${auth[@]}" \
      --mail-from "$ALERT_FROM" --mail-rcpt "$ALERT_TO" --upload-file "$mail" >/dev/null 2>&1; then
    log INFO backup.alert.sent
  else
    log ERROR backup.alert.failed
  fi
}

fail() {
  trap - ERR
  log ERROR backup.failed ",\"step\":\"$step\",\"durationMs\":$(($(now_ms) - t0))"
  record failed
  alert
  exit 1
}
trap fail ERR

log INFO backup.started

# 1. Le dépôt restic : créé à la première sauvegarde seulement. Ensuite, « pas de dépôt » est une erreur
#    (dossier supprimé, mauvais mot de passe) : on ne recrée jamais un dépôt vide par-dessus.
step=repository
code=0
restic cat config >/dev/null 2>&1 || code=$?
if [ "$code" -eq 10 ]; then
  restic init >/dev/null
  log INFO backup.repository.created
elif [ "$code" -ne 0 ]; then
  false
fi

# 2. La copie : pg_dump (format compressé de PostgreSQL) envoyé directement à restic, sans fichier en clair.
step=dump
summary="$(pg_dump --format=custom --no-password \
  | restic backup --stdin --stdin-filename serelina.dump --host serelina --tag "$kind" --json \
  | grep '"message_type":"summary"')"
dump_bytes="$(printf '%s' "$summary" | grep -o '"total_bytes_processed":[0-9]*' | cut -d: -f2)"

# 3. L'historique gardé, comme la 0.20 : 7 jours, 4 semaines, 12 mois. Les copies d'avant migration : les 10 dernières.
step=forget
if [ "$kind" = nightly ]; then
  restic forget --host serelina --tag nightly --keep-daily 7 --keep-weekly 4 --keep-monthly 12 --prune --quiet
else
  restic forget --host serelina --tag pre_migration --keep-last 10 --prune --quiet
fi

# 4. La taille de toutes les sauvegardes gardées, telle qu'elle occupe Google Drive : c'est la « Taille des
#    sauvegardes » de l'écran « Serveur ». Si restic ne sait pas la donner, la sauvegarde reste réussie, sans taille.
step=record
trap - ERR
size="$(restic stats --mode raw-data --json 2>/dev/null | grep -o '"total_size":[0-9]*' | cut -d: -f2)" || size=""
record ok
log INFO backup.succeeded ",\"durationMs\":$(($(now_ms) - t0)),\"dumpBytes\":${dump_bytes:-0},\"repositoryBytes\":${size:-0}"
