#!/bin/sh
# Remet la base locale à zéro et recharge le foyer de démo (C-218). Données fictives seulement :
# la base vit dans le volume jetable de docker compose, jamais une autre base.
# Usage, depuis serelina/ :  sh local/demo-reset.sh
set -eu
cd "$(dirname "$0")/.."

# Reconstruit l'image avant d'effacer la base : après un git pull, on ne rejoue pas l'ancienne API.
docker compose build migrate api
docker compose down -v
docker compose up -d --wait db
docker compose run --rm migrate
docker compose up -d --wait api mailpit
./gradlew :backend:persistence:loadDemoHousehold
