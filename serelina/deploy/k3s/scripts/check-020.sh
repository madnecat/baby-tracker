#!/bin/bash
# La 0.20 répond-elle ? Vérifie que son conteneur « app » (projet docker compose baby-tracker) est
# « healthy » : sa propre sonde interroge l'API toutes les 30 s (deploy/compose/docker-compose.yml).
# Ne touche à rien. Lancé avant et après chaque étape sur le VPS.
#   scripts/check-020.sh [moment]
set -euo pipefail
status="$(docker ps --filter label=com.docker.compose.project=baby-tracker \
                    --filter label=com.docker.compose.service=app --format '{{.Status}}')"
case "$status" in
  *"(healthy)"*) echo "   0.20 ${1:-} : ok ($status)" ;;
  *) echo "   0.20 ${1:-} : PAS EN BONNE SANTÉ (« ${status:-introuvable} »)" >&2; exit 1 ;;
esac
