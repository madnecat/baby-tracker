#!/bin/bash
# « On en est où ? » : ce qui tourne, les dernières sauvegardes, la version. Ne change rien.
#   scripts/status.sh
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh"
step "Copies (pods)"
k get pods -o wide
step "Images"
echo "   API        : $(current_image deployment/serelina-api)"
echo "   Sauvegarde : $(current_image cronjob/serelina-backup)"
step "Tâches (Jobs)"
k get cronjob,jobs
step "Dernières sauvegardes (table backup_runs)"
k exec serelina-db-0 -c postgres -- psql -U postgres -d serelina -c \
  "SELECT kind, status, finished_at, pg_size_pretty(size_bytes) AS taille, disk_free_percent AS disque_libre_pct
   FROM serelina.backup_runs ORDER BY finished_at DESC LIMIT 5" || true
step "Version de l'API"
k exec deploy/serelina-api -c api -- bash -c \
  'exec 3<>/dev/tcp/127.0.0.1/8080 && printf "GET /v1/version HTTP/1.0\r\nHost: localhost\r\n\r\n" >&3 && tail -1 <&3' || true
echo
"$K3S_DIR/scripts/check-020.sh" "maintenant" || true
