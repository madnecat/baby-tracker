#!/bin/bash
# Reprend un foyer de la 0.20 dans la v1.0 (B-117). Le protocole complet : docs/v1/operations.md, « Migrer une
# famille ». Ne change rien dans la 0.20, et ne la coupe pas.
#   scripts/migrate-020.sh list                  le numéro de chaque foyer
#   scripts/migrate-020.sh rehearse              la répétition à blanc : tous les foyers, rien n'est gardé
#   scripts/migrate-020.sh migrate <n>           la bascule du foyer <n>
#   scripts/migrate-020.sh check <n> <instant>   le lendemain : a-t-on encore noté quelque chose dans la 0.20 ?
#
# `list` et `migrate` affichent des identifiants : ne pas coller leur sortie dans une conversation ni une PR.
# `rehearse` et `check` n'affichent que des nombres et des raisons.
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh"
# shellcheck source=lib-020.sh
. "$(dirname "$0")/lib-020.sh"
action="${1:-}"

list() {
  local file n=0
  echo "   (à garder pour soi : ces noms viennent des familles)"
  while IFS= read -r file; do n=$((n + 1)); printf '   %2d  %s\n' "$n" "$(basename "$(dirname "$file")")"; done < <(files_020)
  [ "$n" -gt 0 ] || die "aucun foyer dans $HOUSEHOLDS_020 (autre dossier : HOUSEHOLDS_020=… devant la commande)"
}

rehearse() {
  local files file n=0 refused=()
  mapfile -t files < <(files_020)
  [ "${#files[@]}" -gt 0 ] || die "aucun foyer dans $HOUSEHOLDS_020"
  check_020 "avant"
  start_pod
  for file in "${files[@]}"; do
    n=$((n + 1))
    step "Foyer $n"
    send_copy "$file" "$n"
    import_020 repetition </dev/null || refused+=("$n")
  done
  check_020 "après"
  step "Répétition finie : $n foyers, rien n'a été gardé"
  [ "${#refused[@]}" -eq 0 ] || die "à corriger avant leur bascule, foyers : ${refused[*]} (operations.md, « Une ligne refusée »)"
  ok "tous passeraient"
}

read_mapping() { # remplit $mapping, jusqu'à une ligne vide
  local line
  mapping=""
  while IFS= read -r line && [ -n "$line" ]; do mapping+="$line"$'\n'; done
}

migrate() { # <numéro>
  local n="$1" file since report household answer mapping
  file="$(file_020 "$n")"
  step "Foyer $n : $(basename "$(dirname "$file")")"
  check_020 "avant"
  start_pod
  # Noté avant la copie : tout ce qui est écrit ensuite dans la 0.20 n'est pas dans la v1.0.
  since="$(date -u +%Y-%m-%dT%H:%M:%SZ)"
  send_copy "$file" "$n"

  step "Les parents de ce foyer"
  ask_020 "$file" "SELECT '   ' || username || CASE WHEN id = (SELECT mom_user_id FROM settings) THEN '   (« Maman »)' ELSE '' END FROM users ORDER BY id"
  echo
  echo "   Une ligne par parent : son identifiant, une espace, son adresse (ou - s'il ne veut pas de compte)."
  echo "   Facultatif : maman=<identifiant> et fuseau=<région> (sinon Europe/London). Finir par une ligne vide."
  read_mapping

  step "Essai (rien n'est gardé)"
  printf '%s' "$mapping" | import_020 essai || die "rien n'a changé : corriger, puis relancer"
  echo
  read -r -p "   Les adresses sont bien celles que la famille a confirmées ? Taper « importer » : " answer
  [ "$answer" = importer ] || die "abandon, rien n'a été changé"

  step "Import"
  report="$(printf '%s' "$mapping" | import_020 import)" || { printf '%s\n' "$report"; die "rien n'a été importé"; }
  printf '%s\n' "$report"
  household="$(printf '%s\n' "$report" | sed -n 's/^IMPORTÉ.* : \([0-9a-f-]\{36\}\)$/\1/p')"

  step "Archive de la 0.20 (chiffrée, avec les sauvegardes)"
  if archive_020 add "$household" "$IN_POD"; then
    ok "archivé"
  else
    echo "   L'archive a échoué, mais la famille est bien migrée. À relancer : scripts/archives-020.sh add $n $household" >&2
  fi
  check_020 "après"

  step "Foyer $n migré"
  echo "   À garder jusqu'à demain, pour vérifier que plus personne n'écrit dans la 0.20 :"
  echo "     scripts/migrate-020.sh check $n $since"
}

check() { # <numéro> <instant de la copie>
  local file counts
  [[ "${2:-}" =~ ^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}Z$ ]] || die "donner l'instant affiché à la fin de la bascule, ex. 2027-01-15T19:30:00Z"
  file="$(file_020 "$1")"
  # datetime() lit les deux formats de la 0.20 (celui de SQLite et l'ISO avec Z).
  counts="$(ask_020 "$file" "
    SELECT 'Saisies ajoutées : ' || count(*) FROM events WHERE datetime(created_at) >= datetime('$2');
    SELECT 'Saisies modifiées : ' || count(*) FROM events WHERE datetime(updated_at) >= datetime('$2') AND datetime(created_at) < datetime('$2');
    SELECT 'Mesures ajoutées : ' || count(*) FROM growth_measurements WHERE datetime(created_at) >= datetime('$2');
    SELECT 'Poches ajoutées ou décongelées : ' || count(*) FROM freezer_bags WHERE datetime(created_at) >= datetime('$2') OR datetime(used_at) >= datetime('$2');")"
  step "Dans la 0.20 depuis la bascule du foyer $1"
  printf '%s\n' "$counts" | sed 's/^/   /'
  if printf '%s\n' "$counts" | grep -qv ' : 0$'; then
    echo "   Quelqu'un note encore dans la 0.20 : prévenir la famille, qui recopie ces saisies dans Serelina."
  else
    ok "plus personne n'y écrit"
  fi
}

case "$action" in list | rehearse | migrate | check) ;; *) die "usage : scripts/migrate-020.sh list | rehearse | migrate <n> | check <n> <instant>" ;; esac
require_sqlite
case "$action" in
  list) list ;;
  rehearse) rehearse ;;
  migrate) migrate "${2:-}" ;;
  check) check "${2:-}" "${3:-}" ;;
esac
