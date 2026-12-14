#!/bin/sh
# Docker compose en local seulement : donne au compte applicatif son mot de passe fictif.
set -eu
psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" \
  -v pw="$SERELINA_APP_PASSWORD" <<'SQL'
ALTER ROLE serelina_app PASSWORD :'pw';
SQL
