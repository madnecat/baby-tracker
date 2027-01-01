#!/bin/bash
# Sauvegarde de la base v1.0 (B-116, docs/v1/operations.md) :
#   pg_dump (compte serelina_backup, lecture seule) → restic (chiffre, garde l'historique) → Cloudflare R2
# Lancée par k3s : la nuit (CronJob serelina-backup) et avant chaque migration (deploy.sh).
# Écrit une ligne dans backup_runs (écran « Serveur ») et envoie un e-mail si elle échoue.
# Logs : une ligne JSON par événement (backup.started, backup.succeeded, backup.failed), jamais de donnée.
#
# Variables (posées par le CronJob, voir deploy/k3s/base/backup.yaml) :
#   BACKUP_KIND       nightly | pre_migration | manual (sinon déduit du nom du Job : serelina-backup-pre-migration-…,
#                     serelina-backup-manual-… ; les autres sont celles du CronJob, donc de la nuit)
#   PGHOST, PGDATABASE, PGUSER, PGPASSWORD_FILE
#   RESTIC_REPOSITORY (s3:https://…), RESTIC_PASSWORD_FILE, AWS_ACCESS_KEY_ID, AWS_SECRET_ACCESS_KEY, AWS_DEFAULT_REGION
#   SMTP_URL, SMTP_USER, SMTP_PASSWORD, ALERT_FROM, ALERT_TO (facultatifs : l'e-mail d'échec)
#   DISK_PATH         un dossier sur le disque de la base, pour l'espace libre (facultatif)
# Pas de `set -E` : le piège ERR ne doit pas être hérité par les $(…), sinon fail() tournerait deux fois.
set -euo pipefail

# tag : l'étiquette restic, qui décide de ce qu'on garde. kind : la colonne backup_runs.kind, qui ne
# connaît que nightly et pre_migration (une sauvegarde lancée à la main compte comme une de la nuit).
tag="${BACKUP_KIND:-}"
if [ -z "$tag" ]; then
  case "${JOB_NAME:-}" in
    serelina-backup-pre-migration-*) tag=pre_migration ;;
    serelina-backup-manual-*) tag=manual ;;
    *) tag=nightly ;;
  esac
fi
case "$tag" in
  nightly | manual) kind=nightly ;;
  pre_migration) kind=pre_migration ;;
  *) echo "BACKUP_KIND must be nightly, pre_migration or manual" >&2; exit 2 ;;
esac

# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh" # log, use_pg_password_file, wait_for_db, réglages de restic
# shellcheck disable=SC2034 # LOG_FIELDS est lu par log (lib.sh) : chaque ligne porte le type
LOG_FIELDS=",\"kind\":\"$tag\""
use_pg_password_file
now_ms() { date +%s%3N; }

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
  case "$tag" in nightly) kind_label="de la nuit" ;; manual) kind_label="lancée à la main" ;; *) kind_label="d'avant migration" ;; esac
  case "$step" in
    database) step_label="la base ne répond pas" ;;
    repository) step_label="le dépôt des sauvegardes est introuvable ou illisible (Cloudflare R2, sa clé d'accès, mot de passe restic)" ;;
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
  # L'identifiant SMTP passe par un fichier .netrc, jamais par la ligne de commande (visible dans ps).
  local auth=() host
  if [ -n "${SMTP_USER:-}" ]; then
    host="${SMTP_URL#*://}"; host="${host%%[:/]*}"
    printf 'machine %s login %s password %s\n' "$host" "$SMTP_USER" "$SMTP_PASSWORD" >/tmp/netrc
    auth=(--netrc-file /tmp/netrc)
  fi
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

step=database
wait_for_db

# 1. Le dépôt restic : créé à la première sauvegarde seulement. Ensuite, « pas de dépôt » est une erreur
#    (dossier supprimé, mauvais mot de passe) : on ne recrée jamais un dépôt vide par-dessus.
step=repository
code=0
# Son message d'erreur reste dans les logs du Job (la première fois : « repository does not exist »).
restic cat config >/dev/null || code=$?
if [ "$code" -eq 10 ]; then
  restic init >/dev/null
  log INFO backup.repository.created
elif [ "$code" -ne 0 ]; then
  false
fi

# 2. La copie : restic lance lui-même pg_dump (format compressé de PostgreSQL) et lit sa sortie, sans
#    fichier en clair. Si pg_dump échoue, restic n'enregistre rien (pas de copie tronquée).
step=dump
summary="$(restic backup --retry-lock 10m --host serelina --tag "$tag" --json \
  --stdin-filename serelina.dump --stdin-from-command -- pg_dump --format=custom --no-password \
  | grep '"message_type":"summary"')"
dump_bytes="$(printf '%s' "$summary" | grep -o '"total_bytes_processed":[0-9]*' | cut -d: -f2)"

# 3. L'historique gardé. Celles de la nuit, comme la 0.20 : 7 jours, 4 semaines, 12 mois. Celles d'avant
#    migration et celles lancées à la main : les 10 dernières de chaque sorte (une sauvegarde à la main
#    n'efface donc jamais celle de la nuit, ni la précédente faite à la main). Puis, quelle que soit la sorte,
#    rien de plus vieux que 360 jours, et rien d'inutilisé (sans --max-unused 0, restic garde des restes) : la politique de confidentialité le promet (treize mois au plus,
#    avec de la marge). L'an se compte depuis la sauvegarde qu'on vient de faire : si elles
#    échouent toutes, les anciennes restent.
step=forget
if [ "$tag" = nightly ]; then
  restic forget --retry-lock 10m --host serelina --tag nightly --keep-daily 7 --keep-weekly 4 --keep-monthly 12 --quiet
else
  restic forget --retry-lock 10m --host serelina --tag "$tag" --keep-last 10 --quiet
fi
restic forget --retry-lock 10m --host serelina --group-by host --keep-within 360d --prune --max-unused 0 --quiet

# 4. La taille de toutes les sauvegardes gardées, telle qu'elle occupe Cloudflare R2 : c'est la « Taille des
#    sauvegardes » de l'écran « Serveur ». Si restic ne sait pas la donner, la sauvegarde reste réussie, sans taille.
step=record
trap - ERR
size="$(restic stats --mode raw-data --json 2>/dev/null | grep -o '"total_size":[0-9]*' | cut -d: -f2)" || size=""
record ok
log INFO backup.succeeded ",\"durationMs\":$(($(now_ms) - t0)),\"dumpBytes\":${dump_bytes:-0},\"repositoryBytes\":${size:-0}"
