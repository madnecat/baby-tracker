#!/bin/bash
# Lance tout de suite une sauvegarde (la même que celle de la nuit), et attend son résultat.
#   scripts/backup-now.sh
# shellcheck source=lib.sh
. "$(dirname "$0")/lib.sh"
run_backup manual || die "la sauvegarde a échoué (l'e-mail d'échec est parti si le SMTP est réglé)"
step "Sauvegarde faite"
