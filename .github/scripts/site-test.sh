#!/bin/bash
# Lance le site des liens (serelina/deploy/k3s/base/site) comme dans k3s, et vérifie ce qu'Apple et Google
# reçoivent (docs/v1/emails.md, « Les liens d'app »).
#   .github/scripts/site-test.sh          avec Docker, l'image de site.yaml
#   .github/scripts/site-test.sh <url>    contre un site déjà lancé, ou en ligne
#   .github/scripts/site-test.sh files    les fichiers seulement, comparés à ceux des apps
set -euo pipefail
cd "$(dirname "$0")/../../serelina"
site=deploy/k3s/base/site
fail() { echo "ÉCHEC : $*" >&2; exit 1; }

# --- Les fichiers ---
bundle=$(sed -n 's/^SERELINA_BUNDLE_ID = //p' clients/ios/Config/Serelina.xcconfig)
app=$(jq -r '.applinks.details[0].appIDs[0]' "$site/apple-app-site-association")
[[ "$app" =~ ^[A-Z0-9]{10}\.(.+)$ && "${BASH_REMATCH[1]}" == "$bundle" ]] \
  || fail "apple-app-site-association : « $app » n'est pas « <identifiant d'équipe Apple>.$bundle »"
apple=$(jq -r '.applinks.details[0].components[]."/"' "$site/apple-app-site-association" | sort)
android=$(sed -n 's/.*android:path="\([^"]*\)".*/\1/p' clients/android/src/release/AndroidManifest.xml | sort)
[ "$apple" = "$android" ] || fail "les liens de l'iPhone et d'Android ne sont pas les mêmes"
android_id=$(sed -n 's/^ *applicationId = "\(.*\)"/\1/p' clients/android/build.gradle.kts)
[ "$android_id" = "$bundle" ] || fail "l'app Android et l'app iPhone n'ont pas le même identifiant"
listed=$(sed -n 's/^ *- .*\(site\/[^ ]*\)$/\1/p' deploy/k3s/base/kustomization.yaml | sort)
[ "$listed" = "$(cd "$site" && printf 'site/%s\n' * | sort)" ] || fail "kustomization.yaml ne liste pas tous les fichiers de site/"
jq -e 'type == "array"' "$site/assetlinks.json" >/dev/null || fail "assetlinks.json n'est pas une liste"
# La version gardée avec le compte (P-30) est la date des quatre pages légales.
legal=$(sed -n 's/^internal const val LEGAL_VERSION = "\(.*\)"/\1/p' clients/ui/src/commonMain/kotlin/fr/candelaresi/serelina/ui/account/LegalLinks.kt)
for page in privacy terms; do
  for lang in fr en; do
    grep -qF "<time datetime=\"${legal:?LEGAL_VERSION introuvable}\">" "$site/$page.$lang.html" || fail "$page.$lang.html n'a pas la date $legal de LEGAL_VERSION"
  done
done
grep -qF "CONSENT_VERSION = \"$legal\"" tools/demo-apple/accounts.py || fail "tools/demo-apple/accounts.py n'a pas la date $legal de LEGAL_VERSION"
# Le nom du représentant n'est pas dans le dépôt : deploy.sh le met à la place de cette marque.
mark=@@REPRESENTATIVE@@
for lang in fr en; do
  [ "$(grep -cF "$mark, <a href=\"mailto:representant-ue@candelaresi.fr\">" "$site/privacy.$lang.html")" = 1 ] || fail "privacy.$lang.html n'a pas la ligne du représentant"
done
[ "${1:-}" != files ] || { echo "Les fichiers du site et ceux des apps vont ensemble."; exit 0; }

# --- Le site qui tourne ---
if [ $# -gt 0 ]; then
  url="$1"
else
  image=$(sed -n 's/^ *image: \(nginxinc[^ ]*\).*/\1/p' deploy/k3s/base/site.yaml)
  copy=$(mktemp -d)
  mkdir "$copy/site" "$copy/config"
  cp "$site"/* "$copy/site"
  mv "$copy/site/nginx.conf" "$copy/config/default.conf"
  chmod -R a+rX "$copy"
  container=$(docker run -d --rm --read-only --tmpfs /tmp --user 101:101 --cap-drop ALL -p 127.0.0.1:18092:8080 \
    -v "$copy/site:/site:ro" -v "$copy/config:/etc/nginx/conf.d:ro" --entrypoint nginx "$image" -g 'daemon off;')
  trap 'docker logs "$container" 2>&1 | tail -20; docker stop "$container" >/dev/null' EXIT
  url=http://127.0.0.1:18092
fi

expect() { # <chemin> <statut> [type]
  local got wanted="$2 ${3:-}"
  got=$(curl -sS --retry 5 --retry-all-errors --retry-delay 1 -o /dev/null -w '%{http_code} %{content_type}' "$url$1")
  [[ "$got" == "$wanted"* ]] || fail "$1 répond « $got » au lieu de « $wanted »"
  echo "ok : $1 ($got)"
}
expect /.well-known/apple-app-site-association 200 application/json
expect /.well-known/assetlinks.json 200 application/json
expect /nulle-part 404
expect /confidentialite 200 text/html
expect /conditions 200 text/html
expect /pages.css 200 text/css
expect /bandeau.svg 200 image/svg+xml
language() { # <chemin> <langue du navigateur> <langue attendue>
  curl -sS -H "Accept-Language: $2" "$url$1" | grep -q "<html lang=\"$3\">" || fail "$1 avec un navigateur en « $2 » n'est pas en « $3 »"
}
for page in /confidentialite /conditions; do
  language "$page" fr-FR,fr fr
  language "$page" en-GB,en en
  language "$page" de-DE,de en
  language "$page?lang=en" fr-FR,fr en
  language "$page?lang=fr" en-GB,en fr
done
for lang in fr en; do
  page=$(curl -sS "$url/confidentialite?lang=$lang")
  grep -qF representant-ue@candelaresi.fr <<<"$page" || fail "/confidentialite en « $lang » ne donne pas le représentant"
  if [ $# -gt 0 ] && grep -qF "$mark" <<<"$page"; then fail "/confidentialite en « $lang » affiche $mark au lieu du nom"; fi
done
headers=$(curl -sS -o /dev/null -D - "$url/confidentialite")
grep -qi '^x-robots-tag: noindex' <<<"$headers" || fail "/confidentialite n'est pas exclue des moteurs de recherche"
echo "ok : les pages légales, en français et en anglais"
curl -sS "$url/.well-known/apple-app-site-association" | cmp - "$site/apple-app-site-association" || fail "le fichier d'Apple est modifié en route"
echo "Le site répond comme prévu."
