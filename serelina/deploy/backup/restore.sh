#!/bin/bash
# Restauration de la base v1.0 depuis une sauvegarde restic (B-116, docs/v1/operations.md).
# Lancée par deploy/k3s/scripts/restore.sh, dans un Job, l'API arrêtée. Jamais automatiquement.
#   restore.sh <snapshot>   (un identifiant de `restic snapshots`, ou « latest »)
# Rejoue la copie avec le superutilisateur (PGUSER=postgres), dans une seule transaction (si une étape échoue, la
# base reste comme avant). Tout le schéma serelina est supprimé d'abord, et pas seulement ce que contient la copie
# (`pg_restore --clean`) : une copie d'avant une migration ne connaît pas ce que celle-ci a ajouté (B-114, V008).
set -Eeuo pipefail

snapshot="${1:?usage: restore.sh <snapshot|latest>}"
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh" # log, use_pg_password_file, réglages de restic
trap 'log ERROR backup.restore.failed' ERR
use_pg_password_file

log INFO backup.restore.started
# Dans les premières secondes d'un conteneur, la base peut refuser la connexion : k3s n'a pas encore appliqué à ce
# conteneur la règle réseau qui lui ouvre la base (base/network-policies.yaml). On attend donc, une minute au plus.
waited=0
until pg_isready --quiet --timeout=3; do
  if [ "$waited" -ge 30 ]; then log ERROR backup.restore.db.unreachable; false; fi
  waited=$((waited + 1)); sleep 2
done
# COMMIT n'est envoyé qu'une fois la copie lue en entier : si restic ou pg_restore s'arrête en route, psql se
# ferme sans l'avoir reçu et PostgreSQL annule tout.
{
  echo 'SET client_min_messages = warning; BEGIN; DROP SCHEMA IF EXISTS serelina CASCADE;'
  restic dump --host serelina "$snapshot" serelina.dump | pg_restore --exit-on-error --file=- && echo 'COMMIT;'
} | psql --no-psqlrc --no-password --quiet --output=/dev/null --set=ON_ERROR_STOP=1 --dbname="$PGDATABASE"
log INFO backup.restore.succeeded
