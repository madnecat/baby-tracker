# Running on a server (Docker Compose)

The same image as the Home Assistant add-on, run by `deploy/compose/`. **One app per database, always.**
Run the commands from `deploy/compose/`, as a user with uid 1000 (`data/` and `secrets/` must belong to it),
with `sudo` before `docker` unless that user is in the `docker` group.

You need a Linux server with Docker Compose 2.24 or later, `git` and `jq`, a domain name, and something that serves HTTPS
in front of the app (signing in does not work over plain http): the Cloudflare Tunnel included here, or
your own reverse proxy. Once it runs, see [operations.md](operations.md).

## Secrets

In `deploy/compose/secrets/` (folder 700, files 600, ignored by git), never in a chat:

- `options.json`: copy `options.example.json` and fill it in ([configuration.md](configuration.md)), or, when
  moving from Home Assistant, the add-on's options, complete. For the test only, remove `backup_*` (a test copy
  must never write into the real backup folder) and `smtp_*` (it must never email families).
  Check it with `jq -e 'type == "object"' secrets/options.json > /dev/null && echo valid`.
- `tunnel.env`: `TUNNEL_TOKEN=...` of a **new** tunnel, never the Pi's (Cloudflare would spread the
  traffic over both servers).

After a change, run `apply.sh` ([operations.md](operations.md)): it refuses a broken file and puts the
previous one back if the app does not start.

## Install or update

```sh
mkdir -p data
sudo chown -R 1000:1000 data secrets   # the app runs as uid 1000
docker compose build
docker compose up -d      # or "up -d app" to leave the tunnel out
docker compose logs --tail 30 app
sudo ./apply.sh           # records this configuration as the one to come back to
```

Reminders and the nightly backup follow London time, unless a `.env` file here says otherwise, for example
`TZ=Europe/Paris`.

**With Cloudflare**, create a tunnel, put its token in `secrets/tunnel.env`, and give it a published
application (your hostname) whose service is `http://app:8099`.

**Without Cloudflare**, start only `app`, and publish it to your reverse proxy on the server itself with a
`docker-compose.override.yml`:

```yaml
services:
  app:
    ports: ["127.0.0.1:8099:8099"]
```

Make the proxy overwrite the `CF-Connecting-IP` header with the client's address: the limit on failed
sign-ins counts on it, and a client could otherwise choose its value.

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

Copy whole household folders, **including `data.db-wal`** when there is one: an app that was killed rather
than stopped cleanly (any version before 0.20.0) leaves its latest entries there. `data.db-shm` is not needed.

Then compare the number of households and the latest entries with the source. A test copy holds real
families' data: protect the test hostname with Cloudflare Access.

## Cutover

1. Set the add-on's start on boot to manual and turn its watchdog and auto-update off, **then** stop it:
   versions before 0.20.0 end up in the state "error", which the watchdog would restart. Check that it no
   longer answers. Never start it while the server is live. Its data is in a Home Assistant backup made
   now (`ha backups new --app ...`).
2. Copy `households/` as above, and `backup/state.json` into `data/backup/`: it is what stops the app
   from creating a new, empty backup repository. Delete the old test copies.
3. Put the complete `options.json` in place and recreate the app. The log must say
   `Email reminders are on` and `Backups are on`.
4. Move the public hostname to the new tunnel: add its route to the new tunnel beforehand, then edit the
   target of the existing DNS record to `<new tunnel id>.cfargotunnel.com`. Don't delete the record: DNS
   caches would remember "does not exist" for up to 30 minutes. Answers are mixed for a minute or two.
5. The next `Backup sent` must show the expected number of households, and must **not** say
   `new backup repository created`.

Rolling back: before step 4, stop the server's app and start the add-on. After it, newer entries exist
only on the server: stop it, copy the data back, start the add-on, then switch the hostname.
