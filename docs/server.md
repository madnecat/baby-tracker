# Running on a server (Docker Compose)

The same image as the Home Assistant add-on, run by `deploy/compose/`. **One app per database, always.**
Run the commands from `deploy/compose/`, as a user with uid 1000 (`data/` and `secrets/` must belong to it).

## Secrets

In `deploy/compose/secrets/` (folder 700, files 600, ignored by git), never in a chat:

- `options.json`: the add-on's options, complete. For the test only, remove `backup_*` (a test copy
  must never write into the real backup folder) and `smtp_*` (it must never email families).
  Check it with `jq -e 'type == "object"' secrets/options.json > /dev/null && echo valid`.
- `tunnel.env`: `TUNNEL_TOKEN=...` of a **new** tunnel, never the Pi's (Cloudflare would spread the
  traffic over both servers).

Options are read at start: after a change, `docker compose up -d --force-recreate app`.

## Install or update

```sh
mkdir -p data
docker compose build
docker compose up -d
docker compose logs --tail 30 app
```

## Copying data in

Always into an **empty** `data/households`, with the app stopped: a leftover `data.db-wal` from another
database silently replaces the copied data. The source is a restic restore, or an app that is stopped.

```sh
docker compose stop app
mv data/households "data/households.old-$(date +%s)"
# copy households/ into data/, then:
sudo chown -R 1000:1000 data
docker compose up -d app
```

Then compare the number of households and the latest entries with the source. A test copy holds real
families' data: protect the test hostname with Cloudflare Access.

## Cutover

1. Stop the Pi add-on and set its start on boot to manual. Never start it while the server is live.
2. Copy `households/` as above, and `backup/state.json` into `data/backup/`: it is what stops the app
   from creating a new, empty backup repository. Delete the old test copies.
3. Put the complete `options.json` in place and recreate the app. The log must say
   `Email reminders are on` and `Backups are on`.
4. Move the public hostname to the new tunnel.
5. The next `Backup sent` must show the expected number of households, and must **not** say
   `new backup repository created`.

Rolling back: before step 4, stop the server's app and start the add-on. After it, newer entries exist
only on the server: stop it, copy the data back, start the add-on, then switch the hostname.
