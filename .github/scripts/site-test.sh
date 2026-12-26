#!/bin/bash
# Lance le site des liens (serelina/deploy/k3s/base/site) comme dans k3s, et vérifie ce qu'Apple, Google et un parent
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
[ "$android_id" = "$bundle" ] && grep -q "package=$android_id;" "$site/page.js" || fail "l'identifiant de l'app Android n'est pas le même partout"
scheme=$(sed -n 's/^SERELINA_LINK_SCHEME = //p' clients/ios/Config/Serelina.xcconfig)
grep -q "\`$scheme://open/" "$site/page.js" || fail "page.js n'ouvre pas l'app iPhone par $scheme://"
listed=$(sed -n 's/^ *- .*\(site\/[^ ]*\)$/\1/p' deploy/k3s/base/kustomization.yaml | sort)
[ "$listed" = "$(cd "$site" && printf 'site/%s\n' * | sort)" ] || fail "kustomization.yaml ne liste pas tous les fichiers de site/"
jq -e 'type == "array"' "$site/assetlinks.json" >/dev/null || fail "assetlinks.json n'est pas une liste"
# kubectl apply garde une copie de la ConfigMap dans une annotation, limitée à 256 Ko (les images y sont en base64).
size=$(cat "$site"/* | base64 | tr -d "\n" | wc -c)
[ "$size" -lt 240000 ] || fail "le site fait $size octets en base64 : kubectl apply le refuserait"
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

expect() { # <chemin> <statut> <type>
  local got
  got=$(curl -sS --retry 5 --retry-all-errors --retry-delay 1 -o /dev/null -w '%{http_code} %{content_type}' "$url$1")
  [[ "$got" == "$2 $3"* ]] || fail "$1 répond « $got » au lieu de « $2 $3 »"
  echo "ok : $1 ($got)"
}
expect /.well-known/apple-app-site-association 200 application/json
expect /.well-known/assetlinks.json 200 application/json
for page in / $apple; do expect "$page" 200 text/html; done
expect /page.js 200 application/javascript
expect /inter.woff2 200 font/woff2
expect /apercu.jpg 200 image/jpeg
expect /nulle-part 404 text/html
curl -sS "$url/.well-known/apple-app-site-association" | cmp - "$site/apple-app-site-association" || fail "le fichier d'Apple est modifié en route"
headers=$(curl -sSI "$url/invitation")
grep -qi '^referrer-policy: no-referrer' <<< "$headers" || fail "Referrer-Policy manque"
echo "Le site répond comme prévu."
