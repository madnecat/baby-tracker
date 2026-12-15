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

# Lance un Job de jobs/ (serelina-<nom>, décrit dans jobs/<nom>.yaml) : supprime l'ancien s'il existe,
# puis l'applique avec son image « …:main » remplacée par <image>. N'attend pas : voir wait_job.
#   run_job <nom> <image> [autres expressions sed]
run_job() {
  local name="$1" image="$2"; shift 2
  local seds=(-e "s#ghcr.io/madnecat/serelina-[a-z]*:main#$image#")
  local expr
  for expr in "$@"; do seds+=(-e "$expr"); done
  k delete job "serelina-$name" --ignore-not-found --wait
  sed "${seds[@]}" "$K3S_DIR/jobs/$name.yaml" | "$KUBECTL" apply -f -
}

# Attend la fin d'un Job ; affiche ses logs ; échoue s'il a échoué.
#   wait_job <nom> <secondes> [lignes de logs affichées si réussi, -1 = toutes ; 20 par défaut]
wait_job() {
  local name="$1" timeout="$2" lines="${3:-20}" waited=0 succeeded failed
  while :; do
    succeeded="$(k get job "$name" -o jsonpath='{.status.succeeded}' 2>/dev/null || true)"
    failed="$(k get job "$name" -o jsonpath='{.status.failed}' 2>/dev/null || true)"
    if [ "${succeeded:-0}" -ge 1 ]; then k logs "job/$name" --tail="$lines" || true; return 0; fi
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

# Une sauvegarde tout de suite, tirée du CronJob serelina-backup (la même que celle de la nuit), et
# attend son résultat. Le type (nightly, pre_migration) est déduit du nom du Job par backup.sh.
#   run_backup <manual|pre-migration>
run_backup() {
  local job
  job="serelina-backup-$1-$(date +%Y%m%d-%H%M%S)"
  k create job "$job" --from=cronjob/serelina-backup
  wait_job "$job" 1800
}

# Ce que répond GET /v1/version, demandé depuis l'intérieur d'une copie de l'API (pas de curl dans
# l'image : bash ouvre lui-même la connexion).
api_version() {
  k exec deploy/serelina-api -c api -- bash -c \
    'exec 3<>/dev/tcp/127.0.0.1/8080 && printf "GET /v1/version HTTP/1.0\r\nHost: localhost\r\n\r\n" >&3 && tail -1 <&3'
}
