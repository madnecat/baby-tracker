#!/bin/bash
# Crée un compte PostgreSQL personnel, en lecture seule, pour interroger la base de la v1.0 (B-114,
# docs/v1/base-de-donnees.md, « Accès à PostgreSQL » ; mode d'emploi dans docs/v1/operations.md).
#   scripts/create-db-user.sh <nom>        le relancer change le mot de passe
#
# Ce compte lit les tables sans rien pouvoir écrire. Il reste soumis à la règle par ligne : sans foyer déclaré, les
# tables des foyers lui paraissent vides. Aucun droit n'est posé sur les tables elles-mêmes (seulement le rôle intégré
# pg_read_all_data) : une sauvegarde se restaure donc aussi sur un serveur où ce compte n'existe pas.
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh"
name="${1:-}"
[[ "$name" =~ ^[a-z][a-z0-9_]{1,30}$ ]] || die "usage : scripts/create-db-user.sh <nom> (minuscules, chiffres, _)"
case "$name" in postgres | pg_* | serelina_*) die "« $name » est réservé à la base ou à l'app" ;; esac

read -r -s -p "   Mot de passe de « $name » (rien ne s'affiche, 16 caractères ou plus) : " password; echo
[[ "$password" =~ ^[A-Za-z0-9._~+=-]{16,128}$ ]] || die "16 caractères ou plus, parmi : lettres sans accent, chiffres et . _ ~ + = -"

# Par l'entrée de psql : le mot de passe n'apparaît pas dans la liste des processus.
k exec -i serelina-db-0 -c postgres -- psql --no-psqlrc -v ON_ERROR_STOP=1 -q --single-transaction -U postgres -d serelina <<SQL
SELECT format('CREATE ROLE %I', '$name') WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '$name') \gexec
ALTER ROLE $name LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS PASSWORD '$password';
GRANT pg_read_all_data TO $name;
ALTER ROLE $name SET default_transaction_read_only = on;
ALTER ROLE $name SET search_path = serelina;
SQL
ok "compte « $name » prêt, en lecture seule"
