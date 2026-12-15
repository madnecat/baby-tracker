#!/bin/bash
# Liste les sauvegardes restic de la v1.0 (date, type, identifiant), sans rien changer.
# Lancée par deploy/k3s/scripts/snapshots.sh, dans un Job (deploy/k3s/jobs/snapshots.yaml).
set -Eeuo pipefail
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh"
restic snapshots --host serelina
