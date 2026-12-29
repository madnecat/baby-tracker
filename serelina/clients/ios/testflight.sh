#!/bin/sh
# Construit la version publiée de l'app iPhone et l'envoie à Apple, sur un Mac connecté au compte Apple payant
# dans Xcode (README, « Envoyer sur TestFlight »).
#   clients/ios/testflight.sh              construit et vérifie, n'envoie rien
#   clients/ios/testflight.sh --envoyer    l'envoie à TestFlight, pour les testeurs internes seulement : elle ne peut pas
#                                          partir sur l'App Store par erreur
#   clients/ios/testflight.sh --app-store  l'envoie pour l'App Store (docs/v1/stores.md) ; TestFlight la reçoit aussi. Rien
#                                          n'est publié : elle attend d'être choisie dans App Store Connect
set -eu
cd "$(dirname "$0")"
OUT=build/testflight
ARCHIVE=$OUT/Serelina.xcarchive
APP=$ARCHIVE/Products/Applications/Serelina.app
PLIST=$APP/Info.plist
TIMERS=$APP/PlugIns/SerelinaTimers.appex
LINKS=../../deploy/k3s/base/site/apple-app-site-association
LOG=$OUT/xcodebuild.log

die() { echo "Arrêt : $1" >&2; exit 1; }
read_plist() { /usr/libexec/PlistBuddy -c "Print :$1" "$2" 2>/dev/null || true; }
run() { # la sortie de Xcode est très longue : dans un fichier, sauf les erreurs
  "$@" >"$LOG" 2>&1 || { grep -E "error:|\*\* .* FAILED" "$LOG" | head -20 >&2; die "le détail est dans clients/ios/$LOG"; }
}
# Ce qui passerait chez Apple sans marcher ensuite sur l'iPhone.
check_archive() {
  # Une version publiée ne doit connaître que l'API en ligne.
  [ -z "$(read_plist SerelinaTestApiUrl "$PLIST")" ] || die "cette version connaît une API de test : retirer SERELINA_TEST_API_URL sans [config=Debug] de Signature.local.xcconfig"
  # iOS n'ouvre les liens que si l'équipe et l'identifiant sont ceux du fichier du site (docs/v1/emails.md).
  app_id="$(read_plist ApplicationProperties:Team "$ARCHIVE/Info.plist").$(read_plist CFBundleIdentifier "$PLIST")"
  grep -qF "\"$app_id\"" "$LINKS" || die "$app_id n'est pas l'app du site des liens : vérifier DEVELOPMENT_TEAM dans Signature.local.xcconfig"
  codesign -d --entitlements - --xml "$APP" 2>/dev/null | grep -qF "applinks:serelina.candelaresi.fr" || die "l'app n'a pas le droit d'ouvrir les liens : activer Associated Domains sur l'identifiant de l'app chez Apple"
  # Le minuteur sur l'écran verrouillé, une extension signée à part.
  [ "$(read_plist CFBundleIdentifier "$TIMERS/Info.plist")" = "$(read_plist CFBundleIdentifier "$PLIST").timers" ] || die "le minuteur de l'écran verrouillé manque dans l'app"
  codesign --verify --deep --strict "$APP" 2>/dev/null || die "la signature de l'app ou du minuteur est incomplète"
}
describe() {
  echo "Serelina $(read_plist CFBundleShortVersionString "$PLIST"), $(read_plist CFBundleIdentifier "$PLIST"), équipe $(read_plist ApplicationProperties:Team "$ARCHIVE/Info.plist"), commit $(cat "$OUT/commit")"
}

case "${1:-}" in
  "")
    [ -z "$(git status --porcelain -- ../..)" ] || die "des fichiers de serelina/ ne sont pas commités"
    rm -rf "$OUT"
    mkdir -p "$OUT"
    git rev-parse --short HEAD >"$OUT/commit"
    echo "Construction (longue la première fois)…"
    run xcodebuild archive -project Serelina.xcodeproj -scheme Serelina -configuration Release \
      -destination 'generic/platform=iOS' -archivePath "$ARCHIVE" -allowProvisioningUpdates
    check_archive
    echo "Prête : $(describe)"
    echo "Pour l'envoyer à Apple : clients/ios/testflight.sh --envoyer (TestFlight) ou --app-store"
    ;;
  --envoyer | --app-store)
    if [ "$1" = --app-store ]; then internal=false; else internal=true; fi
    [ -d "$ARCHIVE" ] || die "rien à envoyer : lancer d'abord clients/ios/testflight.sh sans option"
    check_archive
    echo "Envoi à Apple : $(describe)"
    # Xcode choisit un numéro de build libre (manageAppVersionAndBuildNumber).
    cat >"$OUT/envoi.plist" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
	<key>method</key><string>app-store-connect</string>
	<key>destination</key><string>upload</string>
	<key>signingStyle</key><string>automatic</string>
	<key>teamID</key><string>$(read_plist ApplicationProperties:Team "$ARCHIVE/Info.plist")</string>
	<key>testFlightInternalTestingOnly</key><$internal/>
	<key>manageAppVersionAndBuildNumber</key><true/>
</dict>
</plist>
PLIST
    run xcodebuild -exportArchive -archivePath "$ARCHIVE" -exportOptionsPlist "$OUT/envoi.plist" -allowProvisioningUpdates
    echo "Envoyée. Elle apparaît dans App Store Connect > Serelina > TestFlight une fois traitée par Apple."
    ;;
  *) die "usage : clients/ios/testflight.sh [--envoyer | --app-store]" ;;
esac
