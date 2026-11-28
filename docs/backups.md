# Backups

Every night the app sends an encrypted copy of every household to Google Drive. It runs inside the
app itself (Pi today, VPS tomorrow): no PC, no cron job, nothing to remember.

## What happens

- **When:** every night after 03:30 server time. If the server was off, it runs as soon as it is back.
  On failure it retries every hour.
- **What:** each `households/<slug>/` folder: a consistent copy of `data.db` (SQLite online backup;
  the app keeps running) plus the household's small files. Not `options.json` (it holds passwords;
  the add-on configuration is rebuilt by hand).
- **How:** [restic](https://restic.net) encrypts (AES-256) and sends to the `baby-tracker-backups`
  folder of the administrator's Google Drive through [rclone](https://rclone.org). Google only sees
  unreadable blocks. The server's Google access is limited to the files it created (`drive.file`
  scope): it can't see the rest of the Drive.
- **History kept:** 7 daily, 4 weekly, 12 monthly copies. Older ones are deleted (they sit in the
  Drive bin for 30 days, a safety net), so a deleted household is gone from every backup after
  about 13 months (the "Your data" box says so).
- **Weekly:** `restic check --read-data` (the whole repository is read back), then a real restore test:
  the latest copy is restored to a scratch folder and every household database must be present and
  pass `PRAGMA integrity_check`. A failing check is reported, but that night's copy still counts as sent.
- **Safety:** the repository is created only on the very first run. Afterwards, if it can't be found,
  the run fails and alerts instead of starting an empty one. A household that can't be opened is
  reported (the others are still backed up).
- **Alerts** (to `admin_email`, needs SMTP): one email on the first problem, a reminder if no backup
  has been sent for 48 hours (then daily), and one email when it works again. A backup option that is
  set but incomplete or invalid (half-pasted token...) also sends the email.
  Once a month (and right after the very first backup), a short "backups are OK" email with the
  last backup and the last restore test: if it doesn't come, something is wrong.
  Point `admin_email` at a mailbox that is **not** the Google account holding the backups: if that
  account is locked, the alert must still arrive.
- **Logs:** `Backup sent: N household(s)...` or `Backup failed: ...` in the add-on log.
  State is in `/data/backup/state.json`.

## One-time setup (administrator)

Both values are secrets: they go straight into the add-on configuration, never in a chat or a file in
the repo.

1. **Google token.** On a PC with a browser and rclone installed:

   ```
   rclone authorize "drive" "eyJzY29wZSI6ImRyaXZlLmZpbGUifQ"
   ```

   (The second argument is `{"scope":"drive.file"}` in base64: access to its own files only.)
   A Google page opens: choose the account, allow. Copy what is printed between the arrows
   `--->` and `<---` (recent rclone prints a long `eyJ...` string, older ones a `{"access_token":...}`
   JSON; both work, even wrapped over several lines) into the add-on option
   **Google Drive token (backups)**. In the add-on log, the token's own `expiry` an hour later is
   normal: rclone gets a new access token from the refresh token at every run.
2. **Encryption key.** Generate a long random password in your password manager (30+ characters),
   save it there as "Baby Tracker backup key", and paste it into **Backup encryption key**.
   Without this key the backups can never be read. Never change it once backups exist.
   Keep a second copy outside the password manager (a sealed paper copy at home, or with your
   partner): losing access to the password manager must not mean losing the backups.
3. Set **Administrator email** to `thomas@candelaresi.fr` (alerts and the monthly report go there).
4. Save and restart the add-on. Within a minute or two the log shows
   `Backups are on`, then `Backup sent: N household(s), new backup repository created, check and
   restore test OK`. A `baby-tracker-backups` folder appears in the Drive.

To revoke the server's access: <https://myaccount.google.com/permissions>, remove "rclone".

Write down which Google account holds the backups (in the password manager entry with the key).

Keep using rclone's own Google app (the command above). With the `drive.file` scope, files are
visible per app: a token from a different OAuth client would not see the existing backups. The app
then refuses to start a new repository and alerts (see Safety); to switch on purpose, use a new
folder (`backup_repository`) and keep the old one until it has aged out.

## Restoring

From any machine with restic and rclone (the PC, a new VPS...). Set the secrets in the shell, not on
the command line:

```
export RESTIC_REPOSITORY=rclone:gdrive:baby-tracker-backups
export RESTIC_PASSWORD='<the key from the password manager>'
export RCLONE_CONFIG_GDRIVE_TYPE=drive
export RCLONE_CONFIG_GDRIVE_SCOPE=drive.file
export RCLONE_CONFIG_GDRIVE_TOKEN='<a fresh token: run rclone authorize again, same command as setup>'

restic snapshots                                  # list the copies
restic restore latest --target ./restored         # or a snapshot id instead of latest
```

`./restored/<slug>/data.db` are the household databases. To put them back on a server: stop the
app, replace `/data/households/<slug>/` with the restored folders, start the app. Migrations run as
usual on start, so an older copy upgrades itself.

Restore into a scratch folder first and check it, never straight over live data.

The same steps move the data to a new server (Pi to VPS).

Without rclone: download the `baby-tracker-backups` folder from the Drive website, then
`restic -r ./baby-tracker-backups restore latest --target ./restored` (asks for the key).

## Choices on record

- **Why Google Drive on a personal account is acceptable (UK GDPR):** Google is not a contracted
  processor here, and it may store the files outside the UK. That is acceptable because the data is
  encrypted on the server before it leaves, with a key Google never has: Google only holds unreadable
  blocks. The "Your data" box says where the copies are and that they are encrypted.
- **Home Assistant backups** (`ha backups new`, used before deploys) contain `/data`, so the
  household data *and* the backup key and token together. Keep them on the Pi, or encrypted if they
  are ever uploaded somewhere.
- **On the VPS:** set `TZ` (for example `Europe/London`) in the container, otherwise "03:30" is UTC.
  Pass the key and token as secrets rather than in a plain options file. Consider a free external
  "dead man's switch" ping after each success: alerts sent by the app can't report the app itself
  being down.
