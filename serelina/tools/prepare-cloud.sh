#!/usr/bin/env bash
# Prépare une session cloud de Claude à compiler les apps : JDK 25, SDK Android, et des adresses de téléchargement que
# le réseau du cloud laisse passer. Sans effet sur un Mac ni dans la CI : le script refuse de tourner ailleurs.
#
#   bash serelina/tools/prepare-cloud.sh
#
# À relancer dans chaque nouvelle session ; ce qui est déjà installé n'est pas refait. Rien n'est à commiter.

set -euo pipefail

if [[ "${CLAUDE_CODE_REMOTE:-}" != true || -n "${CI:-}" || "$(uname -s)" != Linux ]]; then
    echo "prepare-cloud.sh : réservé aux sessions cloud de Claude, rien n'est changé." >&2
    exit 1
fi

# La version et l'empreinte viennent de https://dl.google.com/android/repository/repository2-3.xml
CMDLINE_TOOLS_URL="https://dl.google.com/android/repository/commandlinetools-linux-17093898_latest.zip"
CMDLINE_TOOLS_SHA1="004febf4fc1c08a429c3a8bb9811ce5b48c69652"

serelina="$(cd "$(dirname "$0")/.." && pwd)"
sdk="$HOME/.android-sdk"

# Foojay, d'où Gradle tire son JDK, n'est pas joignable : celui d'Ubuntu.
if ! ls -d /usr/lib/jvm/java-25-openjdk-* > /dev/null 2>&1; then
    apt-get update -qq
    DEBIAN_FRONTEND=noninteractive apt-get install -y -qq openjdk-25-jdk-headless > /dev/null
fi

if [[ ! -x "$sdk/cmdline-tools/latest/bin/sdkmanager" ]]; then
    download="$(mktemp -d)"
    curl -fsSL -o "$download/tools.zip" "$CMDLINE_TOOLS_URL"
    echo "$CMDLINE_TOOLS_SHA1  $download/tools.zip" | sha1sum --check --quiet
    unzip -q "$download/tools.zip" -d "$download"
    mkdir -p "$sdk/cmdline-tools"
    mv "$download/cmdline-tools" "$sdk/cmdline-tools/latest"
    rm -r "$download"
fi
# Installer la version que demande le projet accepte la licence ; Gradle télécharge ensuite le reste lui-même.
constants="$serelina/build-logic/src/main/kotlin/SerelinaAndroid.kt"
platform="android-$(sed -n 's/^const val ANDROID_COMPILE_SDK = //p' "$constants").$(sed -n 's/^const val ANDROID_COMPILE_SDK_MINOR = //p' "$constants")"
if [[ ! -d "$sdk/platforms/$platform" ]]; then
    # `yes` meurt d'un tube fermé à la fin : ce n'est pas un échec.
    { yes 2>/dev/null || true; } | "$sdk/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$sdk" "platforms;$platform" > /dev/null
fi

# Maven Central refuse souvent le cloud (429) : son miroir officiel chez Google.
mkdir -p ~/.gradle/init.d
cat > ~/.gradle/init.d/serelina-cloud.gradle.kts <<'GRADLE'
val mirror = "https://maven-central.storage-download.googleapis.com/maven2"

fun RepositoryHandler.useMirror() = all {
    if (this is MavenArtifactRepository && "repo.maven.apache.org" in url.toString()) setUrl(mirror)
}

// Le portail des plugins renvoie lui aussi vers Maven Central : le miroir passe avant lui, et Google pour les outils d'Android.
fun RepositoryHandler.pluginsFromMirror() {
    maven(mirror)
    google()
    gradlePluginPortal()
}

beforeSettings {
    pluginManagement.repositories.pluginsFromMirror()
    dependencyResolutionManagement.repositories.maven(mirror)
    dependencyResolutionManagement.repositories.google()
    dependencyResolutionManagement.repositories.useMirror()
}
allprojects {
    buildscript.repositories.pluginsFromMirror()
    buildscript.repositories.useMirror()
    repositories.useMirror()
}
GRADLE

# Dans des fichiers, et pas dans des variables : elles ne passent pas d'une commande de Claude à la suivante.
echo "sdk.dir=$sdk" > "$serelina/local.properties"

# Le fichier demande un JDK Adoptium, téléchargé chez Foojay. Allégé ici seulement : git ne voit pas le changement.
# Pour l'annuler (git refuse de changer de branche, ou le fichier doit vraiment changer), depuis `serelina/` :
#   git update-index --no-assume-unchanged gradle/gradle-daemon-jvm.properties
#   git checkout -- gradle/gradle-daemon-jvm.properties
jvm=gradle/gradle-daemon-jvm.properties
git -C "$serelina" update-index --assume-unchanged "$jvm"
sed -i '/^toolchainUrl\./d; /^toolchainVendor=/d' "$serelina/$jvm"

echo "Prêt. Par exemple : cd serelina && ./gradlew :clients:ui:jvmTest"
