#!/bin/bash
# Reprend un foyer de la 0.20 dans la v1.0 (B-117). Le protocole complet : docs/v1/operations.md, « Migrer une
# famille depuis la 0.20 ». Ne change rien dans la 0.20, et ne la coupe pas.
#   scripts/migrate-020.sh list                              le numéro de chaque foyer
#   scripts/migrate-020.sh rehearse                          la répétition à blanc : tous les foyers, rien n'est gardé
#   scripts/migrate-020.sh migrate <n>                       la bascule du foyer <n>
#   scripts/migrate-020.sh migrate-archive <foyer v1.0>      refait un import annulé, depuis son archive
#   scripts/migrate-020.sh check <n> <instant> <empreinte>   le lendemain : a-t-on encore écrit dans la 0.20 ?
#
# `list` et `migrate` affichent des identifiants : ne pas coller leur sortie dans une conversation ni une PR.
# `rehearse` et `check` n'affichent que des nombres et des raisons.
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh"
# shellcheck source=lib-020.sh
. "$(dirname "$0")/lib-020.sh"

now_utc() { date -u +%Y-%m-%dT%H:%M:%SZ; }

list() {
  local file n=0
  echo "   (à garder pour soi : ces noms viennent des familles)"
  while IFS= read -r file; do n=$((n + 1)); printf '   %2d  %s\n' "$n" "$(basename "$(dirname "$file")")"; done < <(files_020)
  [ "$n" -gt 0 ] || die "aucun foyer dans $HOUSEHOLDS_020 (autre dossier : HOUSEHOLDS_020=… devant la commande)"
}

rehearse() {
  local files file n=0 refused=()
  require_sqlite
  mapfile -t files < <(files_020)
  [ "${#files[@]}" -gt 0 ] || die "aucun foyer dans $HOUSEHOLDS_020"
  check_020 "avant"
  start_pod
  for file in "${files[@]}"; do
    n=$((n + 1))
    step "Foyer $n"
    send_copy "$file" "$(now_utc)"
    import_020 repetition </dev/null || refused+=("$n")
  done
  check_020 "après"
  step "Répétition finie : $n foyers, rien n'a été gardé"
  [ "${#refused[@]}" -eq 0 ] || die "à corriger avant leur bascule, foyers : ${refused[*]} (operations.md, « Une ligne refusée »)"
  ok "tous passeraient"
}

read_mapping() { # ce qui est collé, jusqu'à une ligne vide
  local line
  while IFS= read -r line && [ -n "$line" ]; do printf '%s\n' "$line"; done
}

# Le foyer v1.0 de la première adresse collée, demandé à la base ; vide si elle n'a pas de compte.
household_in_db() { # <ce qui a été collé>
  local email
  email="$(printf '%s\n' "$1" | awk '!/^(maman|fuseau)=/ && $NF ~ /@/ { print $NF; exit }' | sed "s/'/''/g")"
  printf "SELECT m.household_id FROM serelina.memberships m JOIN serelina.accounts a ON a.id = m.account_id WHERE lower(a.email) = lower('%s');\n" "$email" | db_psql -qAt
}

# Adresses, essai, confirmation, import, archive, à partir d'un fichier de la 0.20. $since et $PRINT sont remplis.
import_household() { # <fichier> <numéro pour refaire l'archive, ou vide>
  local file="$1" n="$2" report household answer mapping
  # Noté avant la copie : tout ce qui est écrit ensuite dans la 0.20 n'est pas dans la v1.0.
  since="$(now_utc)"
  send_copy "$file" "$since"

  step "Les parents de ce foyer"
  ask_020 "$file" "SELECT '   ' || username || CASE WHEN id = (SELECT mom_user_id FROM settings) THEN '   (« Maman »)' ELSE '' END FROM users ORDER BY id"
  echo
  echo "   Une ligne par parent : son identifiant, une espace, son adresse (ou - s'il ne veut pas de compte)."
  echo "   Facultatif : maman=<identifiant> et fuseau=<région> (sinon Europe/London). Finir par une ligne vide."
  mapping="$(read_mapping)"

  step "Essai (rien n'est gardé)"
  printf '%s\n' "$mapping" | import_020 essai || die "rien n'a changé : corriger, puis relancer"
  echo
  read -r -p "   Les adresses et le fuseau sont bien ceux que la famille a confirmés ? Taper « importer » : " answer
  [ "$answer" = importer ] || die "abandon, rien n'a été changé"

  step "Import"
  report="$(printf '%s\n' "$mapping" | import_020 import)" || true
  printf '%s\n' "$report"
  # La phrase de fin de la commande (ImportCommand.kt).
  household="$(printf '%s\n' "$report" | sed -n 's/^IMPORTÉ\. Foyer v1\.0 : \([0-9a-f-]\{36\}\)$/\1/p')"
  if [ -z "$household" ]; then
    # Refusé, ou connexion coupée au mauvais moment : seule la base sait. L'essai vient de passer, donc ces adresses
    # n'avaient pas de compte. Le pod est d'abord arrêté, pour que plus rien ne puisse s'enregistrer.
    k delete pod "$POD" --ignore-not-found --wait >/dev/null
    household="$(household_in_db "$mapping")" || die "résultat inconnu, la base ne répond pas. Relancer plus tard : si l'essai dit « a déjà un compte », la famille est migrée"
    [ -n "$household" ] || die "rien n'a été importé"
    echo "   La réponse s'est perdue, mais la famille est bien migrée. Foyer v1.0 : $household"
  fi

  # Tout de suite : ce qui suit peut échouer, ces lignes ne doivent pas se perdre.
  if [ -n "$n" ]; then
    step "Foyer $n migré. À garder pour demain, pour vérifier que plus personne n'écrit dans la 0.20"
    echo "     scripts/migrate-020.sh check $n $since $PRINT"
  else
    step "Foyer migré depuis son archive"
  fi

  step "Archive de la 0.20 (chiffrée, avec les sauvegardes)"
  if archive_020 add "$household" "$IN_POD"; then
    ok "archivé"
  elif [ -n "$n" ]; then
    echo "   L'archive a échoué, mais la famille est bien migrée. À relancer : scripts/archives-020.sh add $n $household" >&2
  else
    echo "   La nouvelle archive a échoué, mais la famille est bien migrée. Garder l'ancienne archive." >&2
  fi
  "$K3S_DIR/scripts/check-020.sh" "après" || echo "   La famille est migrée, mais la 0.20 est à regarder." >&2
}

migrate() { # <numéro>
  local file since
  require_sqlite
  file="$(file_020 "${1:-}")"
  step "Foyer $1 : $(basename "$(dirname "$file")")"
  check_020 "avant"
  start_pod
  import_household "$file" "$1"
}

migrate_archive() { # <foyer v1.0 de l'import annulé>
  local file="$COPY_DIR/archive.db" since
  require_sqlite
  require_household "${1:-}"
  check_020 "avant"
  start_pod
  sudo install -d -m 700 -o root -g root "$COPY_DIR"
  archive_020 get "$1" | sudo sh -c 'umask 077; cat >"$1"' sh "$file" || die "archive illisible (scripts/archives-020.sh list)"
  import_household "$file" ""
}

check() { # <numéro> <instant de la copie> <empreinte>
  local file counts
  require_sqlite
  [[ "${2:-}" =~ ^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}Z$ && "${3:-}" =~ ^[0-9a-f]{16}$ ]] \
    || die "recopier la commande affichée pendant la bascule : check <n> <instant> <empreinte>"
  file="$(file_020 "$1")"
  step "Dans la 0.20 depuis la bascule du foyer $1"
  if [ "$(print_020 "$file" "$2")" = "$3" ]; then ok "rien n'a changé"; return 0; fi
  # datetime() lit les deux formats de la 0.20 (celui de SQLite et l'ISO avec Z).
  counts="$(ask_020 "$file" "
    SELECT 'Saisies ajoutées : ' || count(*) FROM events WHERE datetime(created_at) >= datetime('$2');
    SELECT 'Saisies modifiées : ' || count(*) FROM events WHERE datetime(updated_at) >= datetime('$2') AND datetime(created_at) < datetime('$2');
    SELECT 'Mesures ajoutées : ' || count(*) FROM growth_measurements WHERE datetime(created_at) >= datetime('$2');
    SELECT 'Poches ajoutées ou décongelées : ' || count(*) FROM freezer_bags WHERE datetime(created_at) >= datetime('$2') OR datetime(used_at) >= datetime('$2');")"
  printf '%s\n' "$counts" | sed 's/^/   /'
  echo "   Quelque chose a changé dans la 0.20 : prévenir la famille, qui le recopie dans Serelina."
  echo "   Que des zéros : une saisie supprimée, une mesure ou une poche corrigée, l'enfant modifié (ou un autre foyer : vérifier le numéro avec « list »)."
}

case "${1:-}" in
  list) list ;;
  rehearse) rehearse ;;
  migrate) migrate "${2:-}" ;;
  migrate-archive) migrate_archive "${2:-}" ;;
  check) check "${2:-}" "${3:-}" "${4:-}" ;;
  *) die "usage : scripts/migrate-020.sh list | rehearse | migrate <n> | migrate-archive <foyer> | check <n> <instant> <empreinte>" ;;
esac
