#!/bin/bash
# L'archive de bascule d'un foyer de la 0.20 (B-117, docs/v1/migration-0.20.md) : la dernière copie de son fichier,
# dans le même dépôt restic chiffré que les sauvegardes, sous un autre nom de machine (« serelina-bascule ») : le
# ménage de la nuit, limité à « serelina », n'y touche jamais. Lancée par deploy/k3s/scripts/archives-020.sh et
# migrate-020.sh, dans le pod jobs/import-020.yaml.
#   archive-020.sh add <foyer v1.0> <fichier>   ajoute l'archive
#   archive-020.sh list                         une ligne par archive : identifiant, date, foyer v1.0
#   archive-020.sh get <foyer v1.0>             rend le fichier de ce foyer, sur la sortie
#   archive-020.sh forget <foyer v1.0>          efface les archives de ce foyer, pour de bon
set -Eeuo pipefail
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh" # réglages restic et rclone
host=serelina-bascule

require_household() { # un UUID : l'identifiant du foyer v1.0, jamais un nom
  [[ "${1:-}" =~ ^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$ ]] || { echo "identifiant de foyer attendu (UUID)" >&2; exit 2; }
}
list() { # dans le JSON de restic, chaque sauvegarde donne sa date, puis son étiquette, puis son identifiant court
  restic cat config >/dev/null || return 1 # dépôt illisible : une erreur, pas une liste vide
  restic snapshots --retry-lock 10m --host "$host" --json \
    | grep -oE '"time":"[^"]*"|"foyer-[0-9a-f-]*"|"short_id":"[^"]*"' \
    | tr -d '"' \
    | awk '/^time:/ { date = substr($0, 6, 10) } /^foyer-/ { home = substr($0, 7) } /^short_id:/ { print substr($0, 10), date, home }' \
    || true # aucune archive : grep ne trouve rien
}

case "${1:-}" in
  add)
    require_household "${2:-}"
    [ -s "${3:-}" ] || { echo "fichier vide ou absent" >&2; exit 2; }
    restic backup --retry-lock 10m --host "$host" --tag "foyer-$2" --stdin --stdin-filename foyer-0.20.db --quiet <"$3"
    ;;
  list)
    list
    ;;
  get)
    require_household "${2:-}"
    restic dump --host "$host" --tag "foyer-$2" latest foyer-0.20.db
    ;;
  forget)
    require_household "${2:-}"
    archives="$(list)" || { echo "les archives sont illisibles" >&2; exit 1; }
    ids="$(printf '%s\n' "$archives" | awk -v home="$2" '$3 == home { print $1 }')"
    [ -n "$ids" ] || { echo "aucune archive pour ce foyer" >&2; exit 1; }
    # shellcheck disable=SC2086 # un identifiant par mot
    restic forget --retry-lock 10m --prune --quiet $ids
    ;;
  *) echo "usage : archive-020.sh add <foyer> <fichier> | list | get <foyer> | forget <foyer>" >&2; exit 2 ;;
esac
