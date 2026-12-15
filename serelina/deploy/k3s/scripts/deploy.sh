#!/bin/bash
# Déploie (ou met à jour) la v1.0 dans k3s, sans toucher à la 0.20 (docs/v1/operations.md).
#   scripts/deploy.sh <commit de main>
#
# Dans l'ordre, et on s'arrête à la première erreur :
#   1. la 0.20 répond ; les Secrets existent ;
#   2. la base et la configuration sont à jour, l'API garde son image actuelle ;
#   3. sauvegarde d'avant migration (si elle échoue, rien ne continue) ;
#   4. Job de migration avec la nouvelle image ;
#   5. l'API passe à la nouvelle image, copie par copie, sans coupure ;
#   6. la version répond, et la 0.20 répond toujours.
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh"
commit="${1:-}"
require_commit "$commit"

step "1. Vérifications"
check_020 "avant"
"$KUBECTL" apply -f "$K3S_DIR/base/namespace.yaml" >/dev/null
require_secrets
ok "Secrets présents"

step "2. Base et configuration (l'API ne change pas encore d'image)"
api_now="$(current_image deployment/serelina-api)"
api_tag="${api_now##*:}"
[ -n "$api_now" ] || api_tag="$commit" # premier déploiement : l'API attend la migration (/health/ready en 503)
render "$api_tag" "$commit" | "$KUBECTL" apply -f -
k rollout status statefulset/serelina-db --timeout=300s
ok "base prête"

step "3. Sauvegarde d'avant migration"
backup="serelina-backup-pre-migration-$(date +%Y%m%d-%H%M%S)"
k create job "$backup" --from=cronjob/serelina-backup
wait_job "$backup" 1800 || die "la sauvegarde d'avant migration a échoué : pas de migration, l'API n'a pas changé"
ok "sauvegarde faite"

step "4. Migration"
k delete job serelina-migrate --ignore-not-found --wait
sed "s#ghcr.io/madnecat/serelina-backend:main#$IMAGES/serelina-backend:$commit#" "$K3S_DIR/jobs/migrate.yaml" | "$KUBECTL" apply -f -
wait_job serelina-migrate 600 || die "la migration a échoué : l'API tourne toujours avec son ancienne image ($api_tag). Voir « Si une migration échoue » dans operations.md"
ok "migrations jouées"

step "5. API : nouvelle image, copie par copie"
render "$commit" "$commit" | "$KUBECTL" apply -f -
k rollout status deployment/serelina-api --timeout=300s \
  || die "les nouvelles copies ne sont pas prêtes (les anciennes servent toujours). Retour arrière : scripts/rollback.sh $api_tag"
k rollout status deployment/serelina-tunnel --timeout=120s

step "6. Vérifications"
k exec deploy/serelina-api -c api -- bash -c \
  'exec 3<>/dev/tcp/127.0.0.1/8080 && printf "GET /v1/version HTTP/1.0\r\nHost: localhost\r\n\r\n" >&3 && tail -1 <&3'
echo
check_020 "après"
step "Déployé : $commit"
