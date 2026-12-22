# shellcheck shell=bash
# Outils communs de migrate-020.sh et archives-020.sh (B-117, docs/v1/migration-0.20.md) : lire les foyers de la
# 0.20 sans rien y changer, et le pod de la bascule. Chargé après lib.sh, jamais lancé seul.

# Le dossier des foyers de la 0.20 sur le VPS (deploy/compose), un sous-dossier par foyer.
HOUSEHOLDS_020="${HOUSEHOLDS_020:-$HOME/baby-tracker/deploy/compose/data/households}"
# La copie de travail, à root seul, effacée en sortant.
COPY_DIR=/root/bascule
POD=serelina-import-020
IN_POD=/bascule/foyer.db

require_sqlite() {
  command -v sqlite3 >/dev/null 2>&1 || die "sqlite3 manque sur le VPS : sudo apt install sqlite3"
}

# Les fichiers des foyers, un par ligne, dans l'ordre des noms : le numéro d'un foyer est son rang ici.
files_020() {
  sudo find "$HOUSEHOLDS_020" -mindepth 2 -maxdepth 2 -name data.db | LC_ALL=C sort
}

# Le fichier du foyer <n>.
file_020() { # <numéro>
  local file
  [[ "${1:-}" =~ ^[1-9][0-9]*$ ]] || die "donner le numéro du foyer (scripts/migrate-020.sh list)"
  file="$(files_020 | sed -n "${1}p")"
  [ -n "$file" ] || die "pas de foyer numéro $1 (scripts/migrate-020.sh list)"
  printf '%s' "$file"
}

# Une question posée au fichier d'un foyer, en lecture seule : la 0.20 peut tourner pendant ce temps.
ask_020() { # <fichier> <requête>
  sudo sqlite3 -readonly -batch -noheader "$1" "$2"
}

# En sortant, quoi qu'il arrive (fin, erreur, Ctrl-C) : ni pod, ni copie. L'un n'empêche pas l'autre.
cleanup_020() {
  k delete pod "$POD" --ignore-not-found --wait=false >/dev/null 2>&1 || true
  sudo rm -rf "$COPY_DIR" || echo "   À FAIRE : la copie n'a pas pu être effacée : sudo rm -rf $COPY_DIR" >&2
}

# Démarre le pod de la bascule, avec les images qui tournent déjà (API et sauvegarde).
start_pod() {
  local api backup
  api="$(current_image deployment/serelina-api)"; backup="$(current_image cronjob/serelina-backup)"
  [ -n "$api" ] && [ -n "$backup" ] || die "la v1.0 n'est pas déployée ici"
  # Un seul script de bascule à la fois : un second effacerait le pod et la copie du premier.
  exec 9>"${XDG_RUNTIME_DIR:-/tmp}/serelina-020.lock"
  flock -n 9 || die "une autre commande de bascule est en cours dans une autre fenêtre"
  trap cleanup_020 EXIT
  k delete pod "$POD" --ignore-not-found --wait >/dev/null
  sed -e "s#ghcr.io/madnecat/serelina-backend:main#$api#" -e "s#ghcr.io/madnecat/serelina-backup:main#$backup#" \
    "$K3S_DIR/jobs/import-020.yaml" | "$KUBECTL" apply -f - >/dev/null
  k wait "pod/$POD" --for=condition=Ready --timeout=300s >/dev/null || die "le pod de la bascule ne démarre pas (kubectl -n $NS describe pod $POD)"
  k exec "$POD" -c import -- test -x /opt/serelina-import/bin/import-0-20 \
    || die "l'API déployée est plus ancienne que l'outil de migration (0.16.0) : déployer d'abord une version récente"
}

# L'empreinte de ce que contient un fichier (enfant, saisies, mesures, poches), pour voir le lendemain si quelque
# chose a changé. Les poches près de leur date limite n'y sont pas : la 0.20 les passe elle-même à « périmée ».
print_020() { # <fichier> <instant>
  ask_020 "$1" "SELECT * FROM child; SELECT * FROM events ORDER BY id; SELECT * FROM growth_measurements ORDER BY id;
    SELECT * FROM freezer_bags WHERE expires_on > date('$2', '+7 days') ORDER BY id;" | sha256sum | cut -c1-16
}

# Copie un foyer (commande .backup de SQLite : cohérente même pendant que la 0.20 écrit), l'envoie au pod, puis
# efface la copie du disque. $PRINT : l'empreinte de ce qui a été copié.
send_copy() { # <fichier de la 0.20> <instant>
  local copy="$COPY_DIR/foyer.db" here there
  sudo install -d -m 700 -o root -g root "$COPY_DIR"
  sudo rm -f "$copy"
  sudo sh -c 'umask 077; exec sqlite3 -readonly "$1" ".backup $2"' sh "$1" "$copy" || die "la copie du foyer a échoué"
  sudo cat "$copy" | k exec -i "$POD" -c import -- sh -c "umask 077; cat >$IN_POD"
  here="$(sudo cat "$copy" | sha256sum)"
  there="$(k exec "$POD" -c import -- sh -c "sha256sum <$IN_POD")"
  # shellcheck disable=SC2034 # lue par migrate-020.sh
  PRINT="$(print_020 "$copy" "$2")"
  sudo rm -f "$copy" "$copy-wal" "$copy-shm"
  [ "$here" = "$there" ] || die "la copie du foyer est arrivée abîmée dans le pod : relancer"
}

# La commande d'import (backend/import-0-20), sur la copie envoyée ; ce qu'elle doit lire arrive par l'entrée.
import_020() { # <repetition|essai|import>
  k exec -i "$POD" -c import -- /opt/serelina-import/bin/import-0-20 "$1" "$IN_POD"
}

# Les archives de bascule (deploy/backup/archive-020.sh).
archive_020() { # <add|list|get|forget> …
  k exec "$POD" -c archive -- archive-020.sh "$@"
}

require_household() { # <foyer v1.0>
  [[ "${1:-}" =~ ^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$ ]] || die "donner l'identifiant du foyer v1.0 (scripts/archives-020.sh list)"
}
