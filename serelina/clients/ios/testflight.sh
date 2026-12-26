#!/bin/sh
# Construit la version publiée de l'app iPhone et l'envoie à TestFlight, sur un Mac connecté au compte Apple payant
# dans Xcode (README, « Envoyer sur TestFlight »).
#   clients/ios/testflight.sh            construit et vérifie, n'envoie rien
#   clients/ios/testflight.sh --envoyer  envoie ce qui vient d'être construit
# Pour les testeurs internes seulement : une version envoyée ainsi ne peut pas partir sur l'App Store par erreur.
set -eu
cd "$(dirname "$0")"
OUT=build/testflight
ARCHIVE=$OUT/Serelina.xcarchive
PLIST=$ARCHIVE/Products/Applications/Serelina.app/Info.plist
LOG=$OUT/xcodebuild.log

die() { echo "Arrêt : $1" >&2; exit 1; }
read_plist() { /usr/libexec/PlistBuddy -c "Print :$1" "$2" 2>/dev/null || true; }
run() { # la sortie de Xcode est très longue : dans un fichier, sauf les erreurs
  "$@" >"$LOG" 2>&1 || { grep -E "error:|\*\* .* FAILED" "$LOG" | head -20 >&2; die "le détail est dans clients/ios/$LOG"; }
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
    # Une version publiée ne doit connaître que l'API en ligne.
    [ -z "$(read_plist SerelinaTestApiUrl "$PLIST")" ] || die "cette version connaît une API de test : retirer SERELINA_TEST_API_URL sans [config=Debug] de Signature.local.xcconfig"
    echo "Prête : $(describe)"
    echo "Pour l'envoyer à Apple : clients/ios/testflight.sh --envoyer"
    ;;
  --envoyer)
    [ -d "$ARCHIVE" ] || die "rien à envoyer : lancer d'abord sans --envoyer"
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
	<key>testFlightInternalTestingOnly</key><true/>
	<key>manageAppVersionAndBuildNumber</key><true/>
</dict>
</plist>
PLIST
    run xcodebuild -exportArchive -archivePath "$ARCHIVE" -exportOptionsPlist "$OUT/envoi.plist" -allowProvisioningUpdates
    echo "Envoyée. Elle apparaît dans App Store Connect > Serelina > TestFlight une fois traitée par Apple."
    ;;
  *) die "usage : clients/ios/testflight.sh [--envoyer]" ;;
esac
