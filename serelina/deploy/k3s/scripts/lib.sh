# shellcheck shell=bash
# Outils communs des scripts d'exploitation de la v1.0 sur le VPS (B-116, docs/v1/operations.md).
# Chargé par les autres scripts (`. lib.sh`), jamais lancé seul.
set -Eeuo pipefail

K3S_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
NS=serelina
KUBECTL="${KUBECTL:-kubectl}"
IMAGES="${SERELINA_IMAGES:-ghcr.io/madnecat}"

k() { "$KUBECTL" -n "$NS" "$@"; }
step() { printf '\n\033[1m== %s\033[0m\n' "$*"; }
ok() { printf '   ok : %s\n' "$*"; }
die() { printf '\n\033[31mARRÊT : %s\033[0m\n' "$*" >&2; exit 1; }

# La 0.20 doit répondre avant et après chaque étape (architecture.md, « Coexistence sur le VPS »).
check_020() {
  "$K3S_DIR/scripts/check-020.sh" "$1" || die "la 0.20 ne répond pas ($1) : on s'arrête, rien d'autre n'est fait"
}

# Un commit complet (40 caractères) : l'étiquette des images publiées par la CI au merge.
require_commit() {
  [[ "${1:-}" =~ ^[0-9a-f]{40}$ ]] || die "donner le commit complet de main (40 caractères), ex. : git rev-parse origin/main"
}

# Les manifestes de base/, avec « :main » remplacé par le commit à déployer.
#   render <commit de l'API> <commit de la sauvegarde>
render() {
  "$KUBECTL" kustomize "$K3S_DIR/base" \
    | sed -e "s#ghcr.io/madnecat/serelina-backend:main#$IMAGES/serelina-backend:$1#" \
          -e "s#ghcr.io/madnecat/serelina-backup:main#$IMAGES/serelina-backup:$2#"
}

# L'image qui tourne aujourd'hui (vide au premier déploiement).
current_image() { # <deployment|cronjob>/<nom>
  k get "$1" -o jsonpath='{..containers[0].image}' 2>/dev/null || true
}

# Attend la fin d'un Job ; affiche ses logs ; échoue s'il a échoué.
wait_job() { # <nom> <secondes>
  local name="$1" timeout="$2" waited=0 succeeded failed
  while :; do
    succeeded="$(k get job "$name" -o jsonpath='{.status.succeeded}' 2>/dev/null || true)"
    failed="$(k get job "$name" -o jsonpath='{.status.failed}' 2>/dev/null || true)"
    if [ "${succeeded:-0}" -ge 1 ]; then k logs "job/$name" --tail=20 || true; return 0; fi
    if [ "${failed:-0}" -ge 1 ] || [ "$waited" -ge "$timeout" ]; then
      k logs "job/$name" --tail=50 || true
      return 1
    fi
    sleep 5; waited=$((waited + 5))
  done
}

require_secrets() {
  local s
  for s in serelina-db serelina-options serelina-tunnel serelina-backup serelina-backup-env; do
    k get secret "$s" >/dev/null 2>&1 || die "le Secret $s manque : lancer d'abord scripts/create-secrets.sh"
  done
}
