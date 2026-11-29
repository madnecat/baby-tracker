# Day-to-day operations on a server

For an installation made with [server.md](server.md). Commands run from `deploy/compose/`. With Home
Assistant, use the add-on's Configuration and Log tabs instead.

## Changing the configuration

1. Edit `secrets/options.json` ([configuration.md](configuration.md) describes every option).
2. Apply it:

   ```sh
   sudo ./apply.sh
   ```

**Run it once before your first edit**, so that it has a good version to come back to.

`apply.sh` checks the file, names the options that changed (never their values), restarts the app if it
has to, and checks that it came back, with emails and backups on if they are configured.

| It says | Meaning |
|---|---|
| `Nothing changed` | The app already runs with this file |
| `OK: recorded the options` | First run: it now has a version to come back to |
| `OK: the announcement is live` | Only the announcement changed: no restart |
| `OK: the app restarted` | Applied. A `WARNING` names what was skipped |
| `note:` | Accepted, but probably not what you meant |
| `REFUSED` | The app was not touched. Fix the file, or `sudo ./apply.sh --restore` |
| `FAILED ... previous version is back` | It did not start: your attempt is in `secrets/options.rejected.json` |

A restart takes a few seconds and affects every household. Nobody is signed out. Avoid 03:30 to 04:00,
when the backup runs. **Don't leave a refused file in place**: the app could not start on a broken one
after a reboot.

`--restore` puts the last applied version back, keeps your edits in `secrets/options.rejected.json`, and
restarts the app if it needs to.

To turn backups or emails off on purpose, use `sudo ./apply.sh --allow-removals`.

### From your own computer

Give the server a name in `~/.ssh/config`:

```
Host my-server
    HostName <address>
    User <user>
    IdentityFile ~/.ssh/<key>
```

Then either:

- **VS Code**: install the *Remote - SSH* extension, press F1, *Remote-SSH: Connect to Host*, choose
  `my-server`, open the `deploy/compose` folder, edit `secrets/options.json`, save, and run
  `sudo ./apply.sh` in its terminal. The file stays on the server. VS Code keeps a local history of edited
  files: exclude this one with the setting `"workbench.localHistory.exclude": { "**/secrets/**": true }`.
- **A terminal**: `ssh my-server`, then `nano secrets/options.json`.

## Recipes

**Show or remove a notice**: fill in or empty `announcement_fr` and `announcement_en`, then apply.

**Add a household**: add an entry to `households`, then apply. `Listed households` must go up by one and
no `WARNING` must follow. If adding it fails and the previous version comes back, the household may already have been
created: look at the log before choosing another slug. Give the parents their username and first password, and ask them to change it
in the app's settings.

**Update the app** (a copy of the data first is wise: check that last night's backup was sent):

```sh
git pull --ff-only && sudo docker compose build app && sudo docker compose up -d app
```

**Read the logs** (they contain usernames, so look before sharing them):

```sh
sudo docker compose logs --tail 50 app
```

**Check the backups**: the log says `Backup sent: N household(s)` every night. An email warns
`admin_email` when one fails, and a monthly one says that all is well. See [backups.md](backups.md).

**Stop and start**: `sudo docker compose stop app`, `sudo docker compose up -d app`. After a reboot,
everything starts by itself.

## When something is wrong

```sh
sudo docker compose ps
sudo docker compose logs --tail 50 app
sudo docker compose logs --tail 20 cloudflared
```

| Symptom | Look at |
|---|---|
| Cloudflare error 1033 | The tunnel is down, or the DNS record points to another tunnel |
| Error 502 | The tunnel works but the app does not answer: is `app` healthy? |
| The app restarts in a loop | Its log. Usually `options.json`: `sudo ./apply.sh --restore` |
| "This site can't be reached" after adding a hostname | DNS caches remember "does not exist" for up to 30 minutes |
| One household can't sign in, others can | The log at startup: its database may have failed to open |
| Nobody receives emails | The log must say `Email reminders are on` |

## Never

- **Run two copies of the app on the same data**, or leave an old installation running after moving: each
  would take entries the other does not have, and emails would go out twice.
- Copy a `data.db` while the app runs, or without its `data.db-wal`: entries would be missing.
- Restore a machine snapshot as if it were a backup: everything entered since is lost.
- Change `backup_password` once backups exist, or the `slug` of a household.
- Publish port 8099 on a public address: the app expects HTTPS in front of it, and a port published by
  Docker bypasses `ufw`.
