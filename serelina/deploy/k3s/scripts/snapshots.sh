#!/bin/bash
# Liste les sauvegardes restic de la v1.0 (date, type, identifiant), sans rien changer.
#   scripts/snapshots.sh
# Le Job jobs/snapshots.yaml lance `restic snapshots` avec l'image de la sauvegarde, puis on le supprime.
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh"
image="$(current_image cronjob/serelina-backup)"
[ -n "$image" ] || die "pas encore de CronJob serelina-backup : déployer d'abord"
run_job snapshots "$image" >/dev/null
wait_job serelina-snapshots 300 -1 || die "impossible de lire la liste des sauvegardes (logs ci-dessus)"
k delete job serelina-snapshots --wait=false >/dev/null
