#!/bin/bash
# Retour arrière : remet l'API (et la sauvegarde) sur l'image d'un commit précédent, SANS migration.
#   scripts/rollback.sh <commit précédent>
# La base garde son schéma : c'est possible parce que chaque migration reste compatible avec la version
# d'avant (on ajoute d'abord, on supprime dans une version suivante, base-de-donnees.md). Si ce n'est pas
# le cas, il faut restaurer la sauvegarde d'avant migration : scripts/restore.sh.
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh"
commit="${1:-}"
require_commit "$commit"

step "Vérifications"
check_020 "avant"
require_images "$commit"
use_manifests_of "$commit"
require_secrets
require_representative
echo "   L'API tourne avec : $(current_image deployment/serelina-api)"

step "Retour à $commit"
render "$commit" "$commit" | "$KUBECTL" apply -f -
k rollout status deployment/serelina-api --timeout=300s || die "les copies de $commit ne sont pas prêtes"

check_020 "après"
step "Revenu à $commit"
