# --- build frontend ---
FROM node:22-bookworm-slim AS webbuild
WORKDIR /web
COPY web/package.json web/package-lock.json* ./
RUN npm install
COPY web/ ./
RUN npm run build

# --- install backend deps (build tools present in case a native prebuilt binary isn't available for this arch) ---
FROM node:22-bookworm-slim AS serverdeps
RUN apt-get update && apt-get install -y --no-install-recommends python3 make g++ && rm -rf /var/lib/apt/lists/*
WORKDIR /app/server
COPY server/package.json server/package-lock.json* ./
RUN npm install --omit=dev

# --- backup tools: restic (encryption + history) and rclone (Google Drive), pinned and checksum-verified ---
FROM debian:bookworm-slim AS backuptools
ARG RESTIC_VERSION=0.20.0
ARG RCLONE_VERSION=1.76.0
RUN apt-get update && apt-get install -y --no-install-recommends ca-certificates curl bzip2 unzip && rm -rf /var/lib/apt/lists/*
RUN set -eu;     arch="$(dpkg --print-architecture)";     case "$arch" in       amd64) restic_sha=0ccd9fa7885074a24603b051e01bf9bd8b5e45d6a1791e9d9887e9e9372107f7; rclone_sha=b00f00b3266c3764413afe599d3ec316f6f43b3e0ea8a0bc1d186d2133e46df7 ;;       arm64) restic_sha=1188daded239bccb5952a01d2ad33e77a0d3dc34f9d9fc1e7fdda618d44938ef; rclone_sha=ee169016675e23a69d77240565133ff7dbc9b33d16fa8f7053d4af39f1eaeb78 ;;       *) echo "unsupported architecture $arch" >&2; exit 1 ;;     esac;     cd /tmp;     curl -fsSLo restic.bz2 "https://github.com/restic/restic/releases/download/v${RESTIC_VERSION}/restic_${RESTIC_VERSION}_linux_${arch}.bz2";     echo "$restic_sha  restic.bz2" | sha256sum -c -;     bunzip2 restic.bz2; install -m 0755 restic /usr/local/bin/restic;     curl -fsSLo rclone.zip "https://downloads.rclone.org/v${RCLONE_VERSION}/rclone-v${RCLONE_VERSION}-linux-${arch}.zip";     echo "$rclone_sha  rclone.zip" | sha256sum -c -;     unzip -q rclone.zip; install -m 0755 "rclone-v${RCLONE_VERSION}-linux-${arch}/rclone" /usr/local/bin/rclone;     restic version; rclone version | head -1

# --- runtime image ---
FROM node:22-bookworm-slim
WORKDIR /app/server
COPY --from=serverdeps /app/server/node_modules ./node_modules
COPY server/ ./
COPY --from=webbuild /web/dist /app/web/dist
COPY --from=backuptools /usr/local/bin/restic /usr/local/bin/rclone /usr/local/bin/
# Go binaries use the system CA store to talk to Google over TLS; the Node image doesn't ship one.
COPY --from=backuptools /etc/ssl/certs/ca-certificates.crt /etc/ssl/certs/ca-certificates.crt

ENV NODE_ENV=production
ENV DB_PATH=/data/baby-tracker.db
EXPOSE 8099

CMD ["node", "src/index.js"]
