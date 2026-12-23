#!/bin/bash
# Dit si les gros jobs d'une CI de la v1.0 doivent tourner : écrit utile=true ou utile=false (docs/v1/tests.md).
#   .github/scripts/ci-utile.sh <fichier du workflow>
#
# Le filtre `paths` de GitHub ne voit que des fichiers entiers. Or la version est commune au backend et aux apps :
# la monter pour une carte d'app lançait toute la CI du backend, et inversement. Ici, un changement qui ne touche
# que la ligne de version ne compte pas. La liste des dossiers reste celle du workflow (`paths` de pull_request).
set -euo pipefail
workflow="$1"

answer() { # <true|false> <raison>
  echo "utile=$1 : $2"
  echo "utile=$1" >> "$GITHUB_OUTPUT"
  exit 0
}

case "$GITHUB_EVENT_NAME" in
  pull_request)
    # Le commit testé est la fusion de la PR dans main : son premier parent est main.
    bases=("$(git rev-parse HEAD^1)")
    ;;
  push)
    # Depuis le commit d'avant, et aussi depuis la dernière CI verte de main : si celle d'un changement du backend a
    # échoué ou a été annulée, le merge suivant la rejoue et publie l'image, même s'il ne touche que les apps.
    green=$(gh api "repos/$GITHUB_REPOSITORY/actions/workflows/$(basename "$workflow")/runs?branch=main&event=push&status=success&per_page=1" \
      --jq '.workflow_runs[0].head_sha // empty')
    [ -n "$green" ] || answer true "aucune CI verte sur main"
    # Le parent se lit avant : ce fetch peut couper l'historique au commit testé.
    bases=("$(git rev-parse HEAD^1)" "$green")
    git fetch --quiet --depth=1 origin "$green"
    ;;
  *) answer true "lancée à la main" ;;
esac

# Les filtres de GitHub, écrits pour git : "!dossier/**" devient ":(exclude,glob)dossier/**".
patterns=$(yq -r '.on.pull_request.paths[]' "$workflow")
mapfile -t paths < <(sed -e 's/^!/:(exclude,glob)/; t' -e 's/^/:(glob)/' <<< "$patterns")

for base in "${bases[@]}"; do
  changes=$(git diff --no-renames -U0 -I '^version=' -I '^MARKETING_VERSION = ' "$base" HEAD -- "${paths[@]}")
  [ -n "$changes" ] || continue
  grep '^diff --git' <<< "$changes"
  answer true "ces fichiers ont changé depuis $base"
done
answer false "rien d'autre que la version n'a changé"
