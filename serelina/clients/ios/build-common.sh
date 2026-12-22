#!/bin/sh
# Lancé par Xcode à chaque build : compile clients/ui en framework iOS, que l'app embarque ensuite.
set -eu
# Xcode n'a pas les réglages du terminal : on cherche un Java récent (un vieux Java 8 traîne souvent sur un Mac).
JAVA_HOME=$(/usr/libexec/java_home -v 17+)
export JAVA_HOME
cd "$SRCROOT/../.."
./gradlew :clients:ui:embedAndSignAppleFrameworkForXcode
