#!/bin/bash
# La 0.20 répond-elle ? Ne touche à rien. Lancé avant et après chaque étape sur le VPS.
#   scripts/check-020.sh [moment]
# Vérifie, dans le projet docker compose « baby-tracker » (deploy/compose/docker-compose.yml) :
#   - le conteneur « app » est « healthy » (sa propre sonde interroge l'API toutes les 30 s) ;
#   - le connecteur « cloudflared » de la 0.20 tourne ;
#   - si CHECK_020_URL est posée (ex. dans ~/.bashrc : l'adresse publique d'une page de la 0.20),
#     la 0.20 répond depuis Internet, à travers son tunnel.
set -euo pipefail
if [ "$(uname -s)" != Linux ] || ! command -v k3s >/dev/null 2>&1; then
  echo "   ce script se lance sur le VPS, en SSH, dans ~/serelina/serelina/deploy/k3s : pas sur cet ordinateur" >&2
  exit 1
fi
bad() { echo "   0.20 ${1:-} : PAS EN BONNE SANTÉ ($2)" >&2; exit 1; }

docker=(docker)
if ! docker info >/dev/null 2>&1; then
  # Comme deploy/compose/apply.sh : l'utilisateur n'est pas dans le groupe docker, on passe par sudo.
  # Vérifié ici, à part : un sudo qui échoue (mot de passe pas saisi, refusé) ne doit pas se lire
  # « conteneur introuvable », alors que la 0.20 tourne.
  if ! sudo docker info >/dev/null; then
    echo "   0.20 ${1:-} : impossible de vérifier : « sudo docker » a échoué (mot de passe ?). Lancer « sudo -v », puis relancer." >&2
    exit 1
  fi
  docker=(sudo docker)
fi

state() { # <service>
  "${docker[@]}" ps --filter label=com.docker.compose.project=baby-tracker \
    --filter "label=com.docker.compose.service=$1" --format '{{.Status}}'
}

app="$(state app)"
case "$app" in *"(healthy)"*) ;; *) bad "${1:-}" "app : « ${app:-introuvable} »" ;; esac
tunnel="$(state cloudflared)"
case "$tunnel" in Up*) ;; *) bad "${1:-}" "cloudflared : « ${tunnel:-introuvable} »" ;; esac
if [ -n "${CHECK_020_URL:-}" ]; then
  curl -fsS -o /dev/null --max-time 15 "$CHECK_020_URL" || bad "${1:-}" "$CHECK_020_URL ne répond pas"
fi
echo "   0.20 ${1:-} : ok (app $app, tunnel $tunnel${CHECK_020_URL:+, adresse publique ok})"
