#!/bin/bash
# Remplace les conteneurs de l'API, du tunnel et du site, un par un : leurs journaux partent avec eux.
#   scripts/renew-logs.sh             tout de suite
#   scripts/renew-logs.sh schedule    le 1er de chaque mois à 4 h 45, par la crontab de cet utilisateur
#
# k3s efface les journaux selon leur taille, jamais selon leur âge : sans mise à jour, un conteneur peu bavard
# les garderait sans fin. La politique de confidentialité promet 90 jours au plus (docs/v1/logs.md). La base
# n'est pas redémarrée : ses sondes écrivent assez pour que ses journaux tournent en quelques jours.
# cron ne lit pas ~/.bashrc : k3s et ses droits se donnent ici.
export PATH="/usr/local/bin:$PATH" KUBECONFIG="${KUBECONFIG:-$HOME/.kube/config}"
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh"

case "${1:-}" in
  schedule)
    line="45 4 1 * * $K3S_DIR/scripts/renew-logs.sh >\"\$HOME/renew-logs.log\" 2>&1"
    { crontab -l 2>/dev/null | grep -v '/renew-logs\.sh' || true; echo "$line"; } | crontab -
    ok "noté dans la crontab : $line"
    exit 0
    ;;
  "") ;;
  *) die "argument inconnu : $1 (rien, ou schedule)" ;;
esac

for name in serelina-api serelina-tunnel serelina-site; do
  step "$name"
  k rollout restart "deployment/$name"
  k rollout status "deployment/$name" --timeout=300s || die "$name ne redémarre pas : kubectl -n $NS get pods"
done
ok "journaux d'avant effacés"
