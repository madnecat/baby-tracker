# shellcheck shell=bash
# Outils communs des scripts d'exploitation de la v1.0 sur le VPS (B-116, docs/v1/operations.md).
# Chargé par les autres scripts (`. lib.sh`), jamais lancé seul.
set -Eeuo pipefail

K3S_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
# Les manifestes utilisés : ceux de la copie de travail, sauf après use_manifests_of <commit>.
MANIFESTS="$K3S_DIR"
NS=serelina
KUBECTL="${KUBECTL:-kubectl}"
IMAGES="${SERELINA_IMAGES:-ghcr.io/madnecat}"

k() { "$KUBECTL" -n "$NS" "$@"; }
# psql dans le conteneur de la base, en superutilisateur. Les requêtes passent par l'entrée : rien dans la liste des processus.
db_psql() { k exec -i serelina-db-0 -c postgres -- psql --no-psqlrc -v ON_ERROR_STOP=1 -U postgres -d serelina "$@"; }
step() { printf '\n\033[1m== %s\033[0m\n' "$*"; }
ok() { printf '   ok : %s\n' "$*"; }
die() { printf '\n\033[31mARRÊT : %s\033[0m\n' "$*" >&2; exit 1; }

# Ces scripts ne tournent que sur le VPS (k3s et la 0.20 y sont), jamais sur le Mac ou le PC : lancés
# ailleurs, ils ne trouveraient pas la 0.20 et feraient croire qu'elle est tombée (le 20 déc.).
[ "$(uname -s)" = Linux ] && command -v k3s >/dev/null 2>&1 \
  || die "ce script se lance sur le VPS, en SSH, dans ~/serelina/serelina/deploy/k3s : pas sur cet ordinateur"

# La 0.20 doit répondre avant et après chaque étape (architecture.md, « Coexistence sur le VPS »).
check_020() {
  "$K3S_DIR/scripts/check-020.sh" "$1" || die "vérification de la 0.20 ($1) pas concluante : on s'arrête, rien d'autre n'est fait"
}

# Un commit complet (40 caractères) : l'étiquette des images publiées par la CI au merge.
require_commit() {
  [[ "${1:-}" =~ ^[0-9a-f]{40}$ ]] || die "donner le commit complet de main (40 caractères), ex. : git rev-parse origin/main"
}

# Prend les manifestes tels qu'ils sont DANS ce commit (git archive), et non ceux de la copie de travail :
# déployer ou revenir à un commit applique ses images ET ses manifestes, ensemble.
use_manifests_of() { # <commit>
  local repo tmp
  repo="$(git -C "$K3S_DIR" rev-parse --show-toplevel)"
  git -C "$repo" fetch --quiet origin main || true
  git -C "$repo" cat-file -e "$1^{commit}" 2>/dev/null || die "commit $1 inconnu du dépôt (git fetch ?)"
  tmp="$(mktemp -d)"
  # shellcheck disable=SC2064 # le dossier est connu maintenant
  trap "rm -rf '$tmp'" EXIT
  git -C "$repo" archive "$1" serelina/deploy/k3s | tar -x -C "$tmp"
  MANIFESTS="$tmp/serelina/deploy/k3s"
}

# Les deux images du commit existent-elles dans GHCR ? (la CI les publie au merge, si le serveur change)
# Une panne de GHCR arrête le script : elle ne doit pas passer pour une image absente.
images_exist() { # <commit>
  local name token status
  [[ "$IMAGES" == ghcr.io/* ]] || return 0
  for name in serelina-backend serelina-backup; do
    token="$(curl -fsS "https://ghcr.io/token?scope=repository:${IMAGES#ghcr.io/}/$name:pull" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')" \
      || die "GHCR ne répond pas"
    status="$(curl -sS -o /dev/null -w '%{http_code}' -H "Authorization: Bearer $token" \
      -H 'Accept: application/vnd.oci.image.index.v1+json, application/vnd.docker.distribution.manifest.list.v2+json, application/vnd.oci.image.manifest.v1+json, application/vnd.docker.distribution.manifest.v2+json' \
      "https://ghcr.io/v2/${IMAGES#ghcr.io/}/$name/manifests/$1")" || die "GHCR ne répond pas"
    case "$status" in
      200) ;;
      404) return 1 ;;
      *) die "GHCR répond $status pour l'image $name : relancer plus tard" ;;
    esac
  done
}

require_images() { # <commit>
  images_exist "$1" \
    || die "les images du commit $1 n'existent pas : la CI de ce commit est-elle verte ? (voir operations.md, « Mettre à jour »)"
}

# Le nom du représentant dans l'Union européenne, affiché dans la politique de confidentialité. Il reste hors du
# dépôt : une ConfigMap posée à la main sur le VPS (operations.md, « Le représentant dans l'Union européenne »).
representative_name() {
  k get configmap serelina-representative -o jsonpath='{.data.name}' 2>/dev/null || true
}

# À vérifier avant de changer quoi que ce soit : sinon la page publique afficherait @@REPRESENTATIVE@@. Une version
# d'avant la 0.38.0 n'en a pas besoin.
require_representative() {
  grep -q '@@REPRESENTATIVE@@' "$MANIFESTS"/base/site/privacy.*.html || return 0
  [ -n "$(representative_name)" ] \
    || die "le nom du représentant dans l'Union européenne manque, la politique de confidentialité en a besoin. Rien n'a changé. Le donner avec cette commande, puis relancer :
  read -rp 'Nom : ' NOM && kubectl -n $NS create configmap serelina-representative --from-literal=name=\"\$NOM\""
}

# Les manifestes de base/, avec « :main » remplacé par le commit à déployer, et le nom du représentant.
#   render <commit de l'API> <commit de la sauvegarde>
render() {
  local name
  # Échappé pour le HTML, puis pour sed.
  name="$(representative_name | sed -e 's/&/\&amp;/g' -e 's/</\&lt;/g' -e 's/>/\&gt;/g' | sed -e 's/[\\&#]/\\&/g')"
  "$KUBECTL" kustomize "$MANIFESTS/base" \
    | sed -e "s#ghcr.io/madnecat/serelina-backend:main#$IMAGES/serelina-backend:$1#" \
          -e "s#ghcr.io/madnecat/serelina-backup:main#$IMAGES/serelina-backup:$2#" \
          -e "s#@@REPRESENTATIVE@@#$name#"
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
  sed "${seds[@]}" "$MANIFESTS/jobs/$name.yaml" | "$KUBECTL" apply -f -
}

# Attend la fin d'un Job ; affiche ses logs ; échoue s'il a échoué.
#   wait_job <nom> <secondes> [lignes de logs affichées si réussi, -1 = toutes, 0 = aucune ; 20 par défaut]
wait_job() {
  local name="$1" timeout="$2" lines="${3:-20}" waited=0 succeeded failed
  while :; do
    succeeded="$(k get job "$name" -o jsonpath='{.status.succeeded}' 2>/dev/null || true)"
    failed="$(k get job "$name" -o jsonpath='{.status.failed}' 2>/dev/null || true)"
    if [ "${succeeded:-0}" -ge 1 ]; then k logs "job/$name" --tail="$lines" || true; return 0; fi
    # Une image introuvable ne se réglera pas en attendant : on s'arrête tout de suite.
    case "$(k get pods -l "batch.kubernetes.io/job-name=$name" -o jsonpath='{..waiting.reason}' 2>/dev/null || true)" in
      *ErrImagePull* | *ImagePullBackOff* | *InvalidImageName*)
        echo "   image introuvable pour $name" >&2; return 1 ;;
    esac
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
  # Les logs en direct (comme tail -f) : la sauvegarde parle à Cloudflare R2 et peut être longue.
  k wait pod -l "batch.kubernetes.io/job-name=$job" --for=condition=Ready --timeout=300s >/dev/null 2>&1 || true
  k logs -f "job/$job" 2>/dev/null || true
  wait_job "$job" 1800 0
}

# Ce que répond GET /v1/version, demandé depuis l'intérieur d'une copie de l'API (pas de curl dans
# l'image : bash ouvre lui-même la connexion).
api_version() {
  k exec deploy/serelina-api -c api -- bash -c \
    'exec 3<>/dev/tcp/127.0.0.1/8080 && printf "GET /v1/version HTTP/1.0\r\nHost: localhost\r\n\r\n" >&3 && tail -1 <&3'
}
