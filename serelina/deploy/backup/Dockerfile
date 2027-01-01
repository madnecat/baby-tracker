# Image de la sauvegarde de la v1.0 (B-116, docs/v1/operations.md) : pg_dump, restic.
# Lancée par le CronJob `serelina-backup` de k3s, jamais par l'API. Contexte de build : serelina/deploy/backup/
#   docker build -t serelina-backup serelina/deploy/backup
# Même PostgreSQL que la base (pg_dump doit être de la même version majeure ou plus récent),
# même restic que la 0.20 (Dockerfile à la racine), version figée et somme vérifiée.

FROM debian:trixie-slim AS tools
ARG RESTIC_VERSION=0.20.0
RUN apt-get update && apt-get install -y --no-install-recommends ca-certificates curl bzip2 && rm -rf /var/lib/apt/lists/*
RUN set -eu; \
    arch="$(dpkg --print-architecture)"; \
    case "$arch" in \
      amd64) restic_sha=0ccd9fa7885074a24603b051e01bf9bd8b5e45d6a1791e9d9887e9e9372107f7 ;; \
      arm64) restic_sha=1188daded239bccb5952a01d2ad33e77a0d3dc34f9d9fc1e7fdda618d44938ef ;; \
      *) echo "unsupported architecture $arch" >&2; exit 1 ;; \
    esac; \
    cd /tmp; \
    curl -fsSLo restic.bz2 "https://github.com/restic/restic/releases/download/v${RESTIC_VERSION}/restic_${RESTIC_VERSION}_linux_${arch}.bz2"; \
    echo "$restic_sha  restic.bz2" | sha256sum -c -; \
    bunzip2 restic.bz2; install -m 0755 restic /usr/local/bin/restic

FROM postgres:18.7
# curl : l'e-mail « la sauvegarde a échoué » (SMTP), comme backups.js dans la 0.20.
RUN apt-get update && apt-get install -y --no-install-recommends curl ca-certificates && rm -rf /var/lib/apt/lists/*
COPY --from=tools /usr/local/bin/restic /usr/local/bin/
COPY --chmod=0755 lib.sh backup.sh restore.sh snapshots.sh /usr/local/bin/
# L'utilisateur « postgres » de l'image (999), jamais root.
USER 999:999
ENV HOME=/tmp
ENTRYPOINT ["/usr/local/bin/backup.sh"]
