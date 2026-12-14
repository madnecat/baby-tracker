#!/bin/sh
# Docker compose en local seulement : donne aux comptes propriétaire et applicatif leurs mots de passe fictifs.
set -eu
psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" \
  -v pw="$SERELINA_APP_PASSWORD" -v owner_pw="$SERELINA_OWNER_PASSWORD" <<'SQL'
ALTER ROLE serelina_app PASSWORD :'pw';
ALTER ROLE serelina_owner PASSWORD :'owner_pw';
SQL
