#!/bin/bash
# Les archives de bascule : le fichier 0.20 de chaque foyer migré, chiffré, rangé avec les sauvegardes (B-117,
# docs/v1/migration-0.20.md, « L'archive de bascule »).
#   scripts/archives-020.sh list                    chaque archive, et celles à effacer
#   scripts/archives-020.sh forget <foyer v1.0>     efface celles d'un foyer, pour de bon
#   scripts/archives-020.sh add <n> <foyer v1.0>    refait une archive qui a échoué pendant la bascule
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh"
# shellcheck source=lib-020.sh
. "$(dirname "$0")/lib-020.sh"

list() {
  local archives existing limit id date home note
  start_pod
  archives="$(archive_020 list)" || die "impossible de lire les archives (Google Drive ?)"
  existing="$(echo "SELECT id FROM serelina.households;" | db_psql -qAt)" || die "la base ne répond pas"
  limit="$(date -u -d '1 year ago' +%F)"
  [ -n "$archives" ] || { ok "aucune archive"; return 0; }
  while read -r id date home; do
    note=""
    if ! grep -qxF "$home" <<<"$existing"; then note="   ce foyer n'existe plus dans la v1.0 : à effacer si la famille est partie, à garder si l'import est à refaire"
    elif [[ "$date" < "$limit" ]]; then note="   À EFFACER : plus d'un an"; fi
    printf '   %s  %s  foyer %s%s\n' "$date" "$id" "$home" "$note"
  done <<<"$archives"
}

forget() { # <foyer v1.0>
  local answer
  require_household "${1:-}"
  read -r -p "   Effacer pour de bon les archives 0.20 du foyer $1 ? Taper « effacer » : " answer
  [ "$answer" = effacer ] || die "abandon, rien n'a été effacé"
  start_pod
  archive_020 forget "$1" || die "rien n'a été effacé"
  ok "effacées"
}

add() { # <numéro> <foyer v1.0>
  local file answer
  require_sqlite
  require_household "${2:-}"
  file="$(file_020 "${1:-}")"
  # Le numéro d'un foyer change si un foyer est ajouté dans la 0.20 : on relit le nom.
  read -r -p "   Archiver « $(basename "$(dirname "$file")") » pour ce foyer v1.0 ? Taper « archiver » : " answer
  [ "$answer" = archiver ] || die "abandon"
  start_pod
  send_copy "$file" "$(date -u +%FT%TZ)"
  archive_020 add "$2" "$IN_POD" || die "l'archive a encore échoué"
  ok "archivé"
}

case "${1:-}" in
  list) list ;;
  forget) forget "${2:-}" ;;
  add) add "${2:-}" "${3:-}" ;;
  *) die "usage : scripts/archives-020.sh list | forget <foyer> | add <n> <foyer>" ;;
esac
