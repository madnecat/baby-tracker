# shellcheck shell=bash
# Les outils de deploy.sh lancé sans commit : prendre le dernier état de main, puis trouver la version du serveur à
# déployer. Chargé après lib.sh, jamais lancé seul.
REPO="$(git -C "$K3S_DIR" rev-parse --show-toplevel)"

# Ce qui compte pour le serveur, comme les filtres de .github/workflows/serelina-ci.yml : un merge qui ne touche que
# les apps, les outils, la doc ou le numéro de version ne publie pas d'image.
SERVER_PATHS=(':(top,glob)serelina/**' ':(top,exclude,glob)serelina/clients/**' ':(top,exclude,glob)serelina/tools/**'
  ':(top,exclude,glob)serelina/**/*.md')

# Avance le clone jusqu'à origin/main (jamais de fusion). Si quelque chose a bougé, repart du début avec les scripts
# à jour : bash ne doit pas continuer avec un script remplacé en cours de route.
update_clone() { # <script à relancer>
  local before
  [ "$(git -C "$REPO" branch --show-current)" = main ] || die "le clone $REPO n'est pas sur main : git switch main, puis relancer"
  git -C "$REPO" fetch --quiet origin main || die "GitHub ne répond pas (git fetch) : rien n'a changé, relancer plus tard"
  before="$(git -C "$REPO" rev-parse HEAD)"
  git -C "$REPO" merge --quiet --ff-only origin/main \
    || die "le clone $REPO a des changements à lui : voir git status. Rien n'a été déployé"
  [ "$(git -C "$REPO" rev-parse HEAD)" = "$before" ] || exec "$1"
}

server_changed_in() { # <commit de main>
  [ -n "$(git -C "$REPO" diff --no-renames -U0 -I '^version=' "$1^1" "$1" -- "${SERVER_PATHS[@]}")" ]
}

# Met dans LATEST le dernier commit de main dont les images sont publiées. Si le serveur a changé depuis, on s'arrête
# au lieu de déployer une ancienne version en silence.
find_latest() {
  local candidate
  for candidate in $(git -C "$REPO" rev-list --first-parent origin/main); do
    # shellcheck disable=SC2034 # lue par deploy.sh
    if images_exist "$candidate"; then LATEST="$candidate"; return 0; fi
    ! server_changed_in "$candidate" \
      || die "le serveur a changé dans ${candidate:0:7}, mais ses images ne sont pas encore publiées. Attendre que serelina-ci soit verte sur main (la relancer si elle a échoué), puis relancer ce script : https://github.com/madnecat/baby-tracker/actions/workflows/serelina-ci.yml"
  done
  die "aucune image publiée pour les commits de main"
}
