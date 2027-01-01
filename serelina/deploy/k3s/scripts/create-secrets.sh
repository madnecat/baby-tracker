#!/bin/bash
# Crée, une seule fois, les Secrets de la v1.0 dans k3s (docs/v1/operations.md, étape 3).
#   scripts/create-secrets.sh
#
# Les mots de passe de la base, la clé des tentatives de connexion et le mot de passe des sauvegardes
# sont tirés au hasard ici. Le reste est demandé (rien ne s'affiche quand on colle un secret).
# Rien n'est écrit sur le disque, ni dans le dépôt : tout va directement dans k3s (chiffré sur le disque
# du VPS, option --secrets-encryption de l'installation).
#
# Une seule fois : les mots de passe de la base sont fixés à sa création. Pour changer un secret plus
# tard, voir « Changer un secret » dans operations.md.
# shellcheck source=lib.sh disable=SC2154 # variables remplies par ask (printf -v)
. "$(dirname "$0")/lib.sh"

"$KUBECTL" apply -f "$K3S_DIR/base/namespace.yaml" >/dev/null
if k get secret serelina-db >/dev/null 2>&1; then
  die "les Secrets existent déjà (serelina-db). Rien n'a été changé."
fi

random() { openssl rand -base64 48 | tr -d '/+=\n' | cut -c1-40; }
json() { # échappe une valeur pour JSON
  printf '%s' "$1" | sed -e 's/\\/\\\\/g' -e 's/"/\\"/g'
}
ask() { # <variable> <question> [défaut]
  local answer
  read -r -p "   $2${3:+ [$3]} : " answer
  printf -v "$1" '%s' "${answer:-${3:-}}"
}
ask_secret() { # <variable> <question>
  local answer
  read -r -s -p "   $2 (rien ne s'affiche) : " answer; echo
  printf -v "$1" '%s' "$answer"
}

step "Tirés au hasard"
pg_postgres="$(random)"; pg_app="$(random)"; pg_owner="$(random)"; pg_backup="$(random)"
attempts_key="$(openssl rand -base64 32)"
restic_password="$(random)"
ok "mots de passe de la base, clé des tentatives, mot de passe des sauvegardes"

step "Le tunnel Cloudflare « serelina » (Zero Trust → Networks → Tunnels → le jeton du connecteur)"
ask_secret tunnel_token "Jeton du tunnel"
[ -n "$tunnel_token" ] || die "jeton vide"

step "L'adresse du site (les liens des e-mails y mènent : docs/v1/emails.md)"
ask web_origin "webOrigin" "https://serelina.candelaresi.fr"

step "L'envoi des e-mails (le même fournisseur SMTP que la 0.20 convient)"
ask smtp_host "Serveur SMTP"
ask smtp_port "Port (465 = TLS, 587 = STARTTLS)" "465"
case "$smtp_port" in 465) smtp_security=TLS ;; 587) smtp_security=STARTTLS ;; *) ask smtp_security "Chiffrement (TLS ou STARTTLS)" "TLS" ;; esac
ask smtp_user "Identifiant SMTP"
ask_secret smtp_password "Mot de passe SMTP"
ask from_address "Adresse d'expédition"
ask alert_to "Adresse qui reçoit l'e-mail « la sauvegarde a échoué »"

step "Les sauvegardes (restic, chez Cloudflare R2 : un bucket de juridiction UE, une clé limitée à ce bucket)"
ask r2_account "Identifiant du compte Cloudflare (Account ID)"
ask r2_bucket "Nom du bucket" "serelina-backups"
ask r2_key_id "Access Key ID"
ask_secret r2_secret "Secret Access Key"
[[ -n "$r2_account" && -n "$r2_key_id" && -n "$r2_secret" ]] || die "Account ID ou clé de R2 vide"
restic_repository="s3:https://$r2_account.eu.r2.cloudflarestorage.com/$r2_bucket"

case "$smtp_security" in TLS) smtp_url="smtps://$smtp_host:$smtp_port" ;; *) smtp_url="smtp://$smtp_host:$smtp_port" ;; esac

options_common="$(cat <<JSON
  "webOrigin": "$(json "$web_origin")",
  "logLevel": "INFO",
  "mail": {
    "host": "$(json "$smtp_host")",
    "port": $smtp_port,
    "security": "$smtp_security",
    "username": "$(json "$smtp_user")",
    "password": "$(json "$smtp_password")",
    "fromAddress": "$(json "$from_address")"
  },
  "attemptsKey": "$attempts_key",
  "trustedProxies": ["10.42."]
JSON
)"
db_url="jdbc:postgresql://serelina-db:5432/serelina"

step "Création des Secrets dans k3s"
k create secret generic serelina-db \
  --from-file=postgres-password=<(printf '%s' "$pg_postgres") \
  --from-file=app-password=<(printf '%s' "$pg_app") \
  --from-file=owner-password=<(printf '%s' "$pg_owner") \
  --from-file=backup-password=<(printf '%s' "$pg_backup")
k create secret generic serelina-options \
  --from-file=options.json=<(printf '{\n  "database": {"jdbcUrl": "%s", "user": "serelina_app", "password": "%s"},\n%s\n}\n' "$db_url" "$pg_app" "$options_common") \
  --from-file=options-migrate.json=<(printf '{\n  "database": {"jdbcUrl": "%s", "user": "serelina_owner", "password": "%s"},\n%s\n}\n' "$db_url" "$pg_owner" "$options_common")
k create secret generic serelina-tunnel --from-file=token=<(printf '%s' "$tunnel_token")
k create secret generic serelina-backup --from-file=restic-password=<(printf '%s' "$restic_password")
k create secret generic serelina-backup-env \
  --from-file=RESTIC_REPOSITORY=<(printf '%s' "$restic_repository") \
  --from-literal=AWS_DEFAULT_REGION=auto \
  --from-file=AWS_ACCESS_KEY_ID=<(printf '%s' "$r2_key_id") \
  --from-file=AWS_SECRET_ACCESS_KEY=<(printf '%s' "$r2_secret") \
  --from-file=SMTP_URL=<(printf '%s' "$smtp_url") \
  --from-file=SMTP_USER=<(printf '%s' "$smtp_user") \
  --from-file=SMTP_PASSWORD=<(printf '%s' "$smtp_password") \
  --from-file=ALERT_FROM=<(printf '%s' "$from_address") \
  --from-file=ALERT_TO=<(printf '%s' "$alert_to")

step "À GARDER MAINTENANT dans ton gestionnaire de mots de passe"
echo "   Mot de passe des sauvegardes de la v1.0 (restic) : $restic_password"
echo "   Sans lui, les sauvegardes sont illisibles, même pour toi, et il disparaît avec le VPS."
echo "   (Tant que le VPS existe, on peut le relire avec : kubectl -n serelina get secret serelina-backup -o jsonpath='{.data.restic-password}' | base64 -d)"
