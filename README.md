# Baby Tracker

Private baby-care event tracker with WHO growth charts, built to run as a
local **Home Assistant add-on**.

Live at `https://baby.candelaresi.fr` (household-only, behind login).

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
  household's parent accounts come from add-on options; additional households
  are declared in the add-on's `households` list option (any number, created
  at boot), or provisioned with `server/scripts/create-household.js`
- Sign-in hardening: failed logins throttled per IP,
  sessions stored only as hashes, 12-character minimum for new passwords,
  "sign out on my other devices", strict security headers (CSP, HSTS...)
- Nightly encrypted backups of every household to Google Drive (restic),
  with a weekly restore test and an email if it fails — see `docs/backups.md`

## Stack

- **Server**: Node.js (Express, better-sqlite3) — `server/`
- **Web**: React + Vite + Recharts — `web/`
- **Packaging**: Docker image built and run by Home Assistant Supervisor as a
  local add-on (see `config.yaml`, `Dockerfile`)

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

There is no CI/CD — this repo is pushed to GitHub for backup/history only.
Deploys to the live Home Assistant Pi are manual (build, sync over SSH,
reload the add-on). See `.claude/skills/deploy/SKILL.md` for the full
procedure and gotchas.
