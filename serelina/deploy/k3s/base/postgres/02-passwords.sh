#!/bin/sh
# Prod (k3s) : donne aux trois comptes de Serelina leurs mots de passe, lus dans le Secret serelina-db
# monté sur /run/secrets/db. Joué une seule fois par l'image postgres, à la création de la base, après
# 01-roles.sql. Les mots de passe ne passent ni par une variable d'environnement ni par les logs.
set -eu
# psql lit lui-même les fichiers (\set avec `cat`) : les mots de passe n'apparaissent pas dans ps.
psql -v ON_ERROR_STOP=1 --no-psqlrc -U "$POSTGRES_USER" -d "$POSTGRES_DB" <<'SQL'
\set app_pw `cat /run/secrets/db/app-password`
\set owner_pw `cat /run/secrets/db/owner-password`
\set backup_pw `cat /run/secrets/db/backup-password`
ALTER ROLE serelina_app PASSWORD :'app_pw';
ALTER ROLE serelina_owner PASSWORD :'owner_pw';
ALTER ROLE serelina_backup PASSWORD :'backup_pw';
SQL
