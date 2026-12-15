#!/bin/bash
# Restaure une sauvegarde dans la base de la v1.0. Opération lourde : l'API est arrêtée pendant ce temps.
#   scripts/restore.sh <snapshot|latest>
# Les identifiants des sauvegardes : scripts/snapshots.sh
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh"
snapshot="${1:?usage: scripts/restore.sh <snapshot|latest>}"
[[ "$snapshot" =~ ^([0-9a-f]{8,64}|latest)$ ]] || die "snapshot : un identifiant restic (8 caractères ou plus) ou « latest »"

step "Vérifications"
check_020 "avant"
require_secrets
echo "   La base de la v1.0 va être remplacée par la sauvegarde « $snapshot »."
read -r -p "   Taper « restaurer » pour continuer : " answer
[ "$answer" = restaurer ] || die "abandon, rien n'a été changé"

# Quoi qu'il arrive ensuite (erreur, Ctrl-C), l'API et la sauvegarde de la nuit sont relancées en sortant.
restart_all() {
  k scale deployment/serelina-api --replicas=2 >/dev/null || true
  k patch cronjob serelina-backup -p '{"spec":{"suspend":false}}' >/dev/null || true
}
trap restart_all EXIT

step "Arrêt de l'API et des sauvegardes"
k patch cronjob serelina-backup -p '{"spec":{"suspend":true}}'
k scale deployment/serelina-api --replicas=0
k wait --for=delete pod -l app=serelina-api --timeout=120s || true

step "Restauration"
backup_image="$(current_image cronjob/serelina-backup)"
run_job restore "$backup_image" "s#\bSNAPSHOT\b#$snapshot#"
restored=yes
wait_job serelina-restore 3600 || restored=no

step "Redémarrage de l'API et des sauvegardes"
restart_all
k rollout status deployment/serelina-api --timeout=300s \
  || echo "   L'API n'est pas prête : la sauvegarde restaurée est peut-être plus ancienne que son image. Voir « Restaurer une sauvegarde » dans operations.md (retour arrière d'abord)."
check_020 "après"
[ "$restored" = yes ] || die "la restauration a échoué : la base est restée comme avant (une seule transaction)"
step "Restauré : $snapshot"
