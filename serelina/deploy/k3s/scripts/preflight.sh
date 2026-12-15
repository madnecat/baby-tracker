#!/bin/bash
# Avant d'installer k3s (docs/v1/operations.md, étape 1). Ne change rien : vérifie seulement.
#   - la 0.20 répond ;
#   - les réseaux de Docker ne chevauchent pas ceux de k3s (10.42.0.0/16 pour les pods, 10.43.0.0/16 pour les services) ;
#   - personne n'écoute déjà sur les ports de k3s ;
#   - mémoire et disque.
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh"

step "La 0.20"
check_020 "avant"

step "Réseaux Docker"
docker=(docker)
docker info >/dev/null 2>&1 || docker=(sudo docker)
# shellcheck disable=SC2046 # plusieurs identifiants, un par argument
subnets="$("${docker[@]}" network inspect $("${docker[@]}" network ls -q) --format '{{range .IPAM.Config}}{{.Subnet}} {{end}}' | tr ' ' '\n' | sed '/^$/d')"
echo "$subnets" | sed 's/^/   /'
if echo "$subnets" | grep -Eq '^10\.(42|43)\.'; then die "un réseau Docker utilise 10.42 ou 10.43 : k3s doit être installé avec --cluster-cidr et --service-cidr ailleurs"; fi
ok "aucun chevauchement avec 10.42.0.0/16 et 10.43.0.0/16"

step "Ports de k3s (6443 API de k3s, 10250 kubelet)"
if ss -ltn | awk '{print $4}' | grep -Eq ':(6443|10250)$'; then die "un programme écoute déjà sur 6443 ou 10250"; fi
ok "libres"

step "Pare-feu"
if command -v ufw >/dev/null; then sudo ufw status | sed 's/^/   /'; else echo "   ufw absent : vérifier le pare-feu de l'hébergeur"; fi
echo "   Attendu : seul 22 (SSH) est autorisé en entrée."

step "Mémoire et disque"
free -h | sed 's/^/   /'
df -h / | sed 's/^/   /'

step "Rien n'a été changé. Étape suivante : installer k3s (docs/v1/operations.md)."
