# Baby Tracker

> **Two versions live in this repository.**
>
> | | Where | Status |
> |---|---|---|
> | **0.20** (this README) | repository root: `server/`, `web/`, `Dockerfile`, `config.yaml`, `deploy/compose/` | in production, maintained |
> | **Serelina v1.0** | `serelina/` (Kotlin: Ktor backend, Compose Multiplatform apps) | in development (folder created with the skeleton), see [`docs/v1/`](docs/v1/) |
>
> The two never share code. A pull request touches one or the other, never both.

Private baby-care event tracker with WHO growth charts. Self-hosted, either on
any Linux server with **Docker Compose** or as a local **Home Assistant add-on**.

## What it does

- Log feedings (bottle), diapers, sleep, medications, outings, temperature,
  and contractions, with a running timer for in-progress events
- Growth tracking (weight, height, head circumference) plotted against WHO
  percentile curves
- Milestones tracking
- History and frequency charts to spot patterns over time
- Multi-household support: each household is a fully independent SQLite
  database (its own parents, child, events, growth, milestones) — there is no
  way for one household's data to be queried alongside another's. The first
  household's parent accounts come from the options; additional households
  are declared in the `households` list option (any number, created
  at boot), or provisioned with `server/scripts/create-household.js`
- Sign-in hardening: failed logins throttled per IP,
  sessions stored only as hashes, 12-character minimum for new passwords,
  "sign out on my other devices", strict security headers (CSP, HSTS...)
- Nightly encrypted backups of every household to Google Drive (restic),
  with a weekly restore test and an email if it fails — see `docs/backups.md`

## Stack

- **Server**: Node.js (Express, better-sqlite3) — `server/`
- **Web**: React + Vite + Recharts — `web/`
- **Packaging**: one Docker image (`Dockerfile`), run by Docker Compose
  (`deploy/compose/`) or by Home Assistant Supervisor (`config.yaml`)

## Installing

The app needs HTTPS in front of it (a Cloudflare Tunnel or a reverse proxy).

- **On a server:**

  ```sh
  git clone https://github.com/madnecat/baby-tracker.git
  cd baby-tracker/deploy/compose
  mkdir -p data secrets && sudo chmod 700 data secrets
  cp options.example.json secrets/options.json && chmod 600 secrets/options.json
  # edit secrets/options.json (choose your passwords), then follow docs/server.md
  sudo chown -R 1000:1000 data secrets
  ```

- **In Home Assistant:** copy this repository into a folder of `/addons` on the Home Assistant machine,
  reload the add-on store, install Baby Tracker, fill in its Configuration tab and start it.

| Guide | |
|---|---|
| [docs/configuration.md](docs/configuration.md) | every option, adding a household, emails, announcements |
| [docs/server.md](docs/server.md) | installing on a server, moving from Home Assistant |
| [docs/operations.md](docs/operations.md) | changing the configuration, updating, troubleshooting |
| [docs/backups.md](docs/backups.md) | encrypted backups and restoring |

## Running locally

```sh
cd server
PORT=8099 PARENT1_USERNAME=thomas PARENT1_PASSWORD=testpass123 PARENT1_DISPLAY_NAME=Thomas \
PARENT2_USERNAME=wife PARENT2_PASSWORD=testpass456 PARENT2_DISPLAY_NAME=Wife \
node src/index.js
```

```sh
cd web
npm run dev
```

## Deploying

There is no automatic deployment: GitHub only tests pull requests. Updating a
server is described in [docs/operations.md](docs/operations.md).

## License

Open source under the [GNU Affero General Public License, version 3](LICENSE).
Copyright (C) 2026 madnecat. This covers both versions. Third-party work keeps
its own license, and the WHO growth tables belong to the World Health
Organization. The Serelina name and logo are not covered by the AGPL.
