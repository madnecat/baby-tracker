#!/bin/bash
# Déploie (ou met à jour) la v1.0 dans k3s, sans toucher à la 0.20 (docs/v1/operations.md).
#   scripts/deploy.sh             la dernière version du serveur sur main ; met d'abord ce clone à jour
#   scripts/deploy.sh <commit>    ce commit de main, sans toucher au clone
#
# Dans l'ordre, et on s'arrête à la première erreur :
#   1. la 0.20 répond ; les Secrets et le nom du représentant existent ;
#   2. sauvegarde d'avant migration, avant de toucher à quoi que ce soit dans k3s (si elle échoue, rien
#      ne continue) ; au premier déploiement, la base est d'abord créée ;
#   3. la base et la configuration sont à jour, l'API garde son image actuelle ;
#   4. Job de migration avec la nouvelle image ;
#   5. l'API passe à la nouvelle image, copie par copie, sans coupure ;
#   6. le site des liens tourne, la version répond, et la 0.20 répond toujours.
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh"
# shellcheck source=lib-latest.sh
. "$(dirname "$0")/lib-latest.sh"

if [ $# -eq 0 ]; then
  step "Recherche de la dernière version du serveur"
  update_clone "$K3S_DIR/scripts/deploy.sh"
  find_latest
  commit="$LATEST"
else
  commit="$1"
  require_commit "$commit"
  git -C "$REPO" fetch --quiet origin main || true
fi
api_now="$(current_image deployment/serelina-api)"
api_tag="${api_now##*:}"
chosen="$(git -C "$REPO" log -1 --date=format:%d/%m/%Y --format='%H (%s, %cd)' "$commit")" || die "commit $commit inconnu du dépôt"
echo "   en ligne   : ${api_tag:-rien}"
echo "   à déployer : $chosen"

step "1. Vérifications"
check_020 "avant"
require_images "$commit"
ok "images du commit présentes dans GHCR"
use_manifests_of "$commit"
ok "manifestes pris dans le commit $commit"
"$KUBECTL" apply -f "$MANIFESTS/base/namespace.yaml" >/dev/null
require_secrets
ok "Secrets présents"
require_representative

if [ -n "$api_now" ]; then
  step "2. Sauvegarde d'avant migration (rien n'a encore changé dans k3s)"
  run_backup pre-migration || die "la sauvegarde d'avant migration a échoué : rien n'a changé"
  ok "sauvegarde faite"
  step "3. Base et configuration (l'API garde son image $api_tag)"
  render "$api_tag" "$commit" | "$KUBECTL" apply -f -
  k rollout status statefulset/serelina-db --timeout=300s
else
  # Premier déploiement : la base est créée, puis une première sauvegarde (vide) crée le dépôt restic.
  # L'API démarre mais reste « pas prête » (/health/ready en 503) jusqu'à la migration.
  api_tag="$commit"
  step "2. Création de la base"
  render "$commit" "$commit" | "$KUBECTL" apply -f -
  k rollout status statefulset/serelina-db --timeout=300s
  step "3. Première sauvegarde (crée le dépôt des sauvegardes)"
  run_backup pre-migration || die "la première sauvegarde a échoué : vérifier le dépôt restic et la clé de Cloudflare R2"
fi
ok "base prête"

step "4. Migration"
run_job migrate "$IMAGES/serelina-backend:$commit"
wait_job serelina-migrate 600 || die "la migration a échoué : l'API tourne toujours avec son ancienne image ($api_tag). Voir « Si une migration échoue » dans operations.md"
ok "migrations jouées"

step "5. API : nouvelle image, copie par copie"
render "$commit" "$commit" | "$KUBECTL" apply -f -
k rollout status deployment/serelina-api --timeout=300s \
  || die "les nouvelles copies ne sont pas prêtes (les anciennes servent toujours). Retour arrière : scripts/rollback.sh $api_tag"
k rollout status deployment/serelina-tunnel --timeout=120s

step "6. Vérifications"
# Un site en panne n'arrête rien : l'API est déjà à jour, et les apps déjà installées gardent leurs liens.
k rollout status deployment/serelina-site --timeout=120s \
  || printf '\n\033[31mATTENTION : le site des liens (serelina-site) ne tourne pas. Voir : kubectl -n serelina describe pod -l app=serelina-site\033[0m\n'
api_version
echo
check_020 "après"
step "Déployé : $commit"
