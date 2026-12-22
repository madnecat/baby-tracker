# Image du backend v1.0. Contexte de build : le dossier serelina/
#   docker build -f backend/Dockerfile -t serelina-backend .
# Versions figées, mises à jour par Dependabot (docs/v1/veille.md).

FROM eclipse-temurin:25.0.5.1_2-jdk-resolute AS build
WORKDIR /src
# D'abord le wrapper et les fichiers de build : leur couche reste en cache tant qu'ils ne changent pas.
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle gradle
COPY build-logic build-logic
COPY shared shared
COPY backend backend
COPY architecture-tests architecture-tests
# Les tests tournent dans la CI (./gradlew check), pas ici.
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew --no-daemon -Pserelina.clients=false :backend:app:installDist :backend:import-0-20:installDist

FROM eclipse-temurin:25.0.5.1_2-jre-resolute
# Un utilisateur sans droits, jamais root.
RUN groupadd --system --gid 10001 serelina \
 && useradd --system --uid 10001 --gid serelina --no-create-home --shell /usr/sbin/nologin serelina
COPY --from=build /src/backend/app/build/install/app /opt/serelina
# L'import des foyers de la 0.20 (B-117), lancé à la main sur le VPS, jamais par l'API.
COPY --from=build /src/backend/import-0-20/build/install/import-0-20 /opt/serelina-import
USER 10001:10001
# 8080 : l'API. 8081 : les sondes de santé, jamais publié.
EXPOSE 8080 8081
# 60 % de la limite du pod pour le tas : à 75 %, le reste de la JVM dépassait la limite et le pod était tué (mesuré en B-113).
ENV JAVA_OPTS="-XX:MaxRAMPercentage=60 -XX:+ExitOnOutOfMemoryError -Duser.timezone=UTC --enable-native-access=ALL-UNNAMED"
# Pour docker compose (k3s a ses propres sondes) : sans curl, avec bash.
HEALTHCHECK --interval=10s --timeout=3s --start-period=30s --retries=3 \
  CMD ["bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/8081 && printf 'GET /health/ready HTTP/1.0\\r\\n\\r\\n' >&3 && head -1 <&3 | grep -q ' 200 '"]
ENTRYPOINT ["/opt/serelina/bin/app"]
