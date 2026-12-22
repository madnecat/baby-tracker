#!/bin/bash
# Fait d'un compte Serelina un administrateur, ou lui retire ce rôle (B-114, docs/v1/operations.md).
#   scripts/admin.sh add       demande l'adresse e-mail du compte
#   scripts/admin.sh remove
#   scripts/admin.sh list      combien d'administrateurs, et depuis quand
#
# La table `admins` ne se remplit qu'ici, sur le serveur : l'API ne sait pas y écrire. Le compte doit exister
# et avoir confirmé son adresse.
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh"
action="${1:-}"
[[ "$action" =~ ^(add|remove|list)$ ]] || die "usage : scripts/admin.sh add | remove | list"

# Tout passe par l'entrée de psql : l'adresse n'apparaît pas dans la liste des processus.
sql() { k exec -i serelina-db-0 -c postgres -- psql --no-psqlrc -v ON_ERROR_STOP=1 -qAt -U postgres -d serelina; }

if [ "$action" = list ]; then
  echo "SET search_path = serelina; SELECT account_id || '  depuis le ' || granted_at::date FROM admins ORDER BY granted_at;" | sql
  exit 0
fi

read -r -p "   Adresse e-mail du compte : " email
# Seulement des caractères sans danger dans la requête : ni guillemet, ni barre oblique inverse, ni espace.
[[ "$email" =~ ^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+$ ]] || die "adresse pas valable"

if [ "$action" = add ]; then
  found="$(printf "SET search_path = serelina;
WITH compte AS (SELECT id FROM accounts WHERE lower(email) = lower('%s') AND email_verified_at IS NOT NULL),
     ajout AS (INSERT INTO admins (account_id) SELECT id FROM compte ON CONFLICT DO NOTHING)
SELECT count(*) FROM compte;\n" "$email" | sql)"
  [ "$found" = 1 ] || die "aucun compte confirmé à cette adresse : rien n'a changé"
  ok "ce compte est administrateur (effet immédiat)"
else
  found="$(printf "SET search_path = serelina;
WITH retrait AS (DELETE FROM admins USING accounts WHERE id = account_id AND lower(email) = lower('%s') RETURNING 1)
SELECT count(*) FROM retrait;\n" "$email" | sql)"
  [ "$found" = 1 ] || die "pas d'administrateur à cette adresse : rien n'a changé"
  ok "ce compte n'est plus administrateur (effet immédiat)"
fi
