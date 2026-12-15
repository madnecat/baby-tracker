#!/bin/bash
# Liste les sauvegardes restic de la v1.0 (date, type, identifiant), sans rien changer.
#   scripts/snapshots.sh
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh"
image="$(current_image cronjob/serelina-backup)"
[ -n "$image" ] || die "pas encore de CronJob serelina-backup : déployer d'abord"
k delete pod serelina-snapshots --ignore-not-found --wait >/dev/null
k run serelina-snapshots --rm -i --restart=Never --quiet --image="$image" \
  --overrides="$(cat <<JSON
{"spec":{"securityContext":{"runAsUser":999,"runAsGroup":999,"runAsNonRoot":true,"seccompProfile":{"type":"RuntimeDefault"}},
 "containers":[{"name":"snapshots","image":"$image","command":["bash","-c",
   "export RESTIC_CACHE_DIR=/tmp/c RCLONE_CONFIG=/tmp/r.conf; if [[ \$RESTIC_REPOSITORY == rclone:gdrive:* ]]; then export RCLONE_CONFIG_GDRIVE_TYPE=drive RCLONE_CONFIG_GDRIVE_SCOPE=drive.file RCLONE_CONFIG_GDRIVE_TOKEN=\$RCLONE_GDRIVE_TOKEN; fi; restic snapshots --host serelina"],
  "env":[{"name":"RESTIC_PASSWORD_FILE","value":"/run/secrets/backup/restic-password"}],
  "envFrom":[{"secretRef":{"name":"serelina-backup-env"}}],
  "securityContext":{"allowPrivilegeEscalation":false,"capabilities":{"drop":["ALL"]}},
  "volumeMounts":[{"name":"pw","mountPath":"/run/secrets/backup","readOnly":true}]}],
 "volumes":[{"name":"pw","secret":{"secretName":"serelina-backup","items":[{"key":"restic-password","path":"restic-password"}]}}]}}
JSON
)"
