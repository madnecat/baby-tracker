#!/usr/bin/env bash
# Applies secrets/options.json: checks it, restarts the app only if needed, and puts the last good
# version back if the app does not start properly. Never prints a password or a token (warnings copied
# from the app's log can contain usernames). See docs/operations.md.
#   apply.sh                   check and apply
#   apply.sh --first           first run on an app whose options were edited since it started
#   apply.sh --restore         put the last applied version back, and apply it
#   apply.sh --allow-removals  accept emptying backup_* or smtp_* options that were filled in
set -u
umask 077
DIR="$(cd "$(dirname "$(readlink -f "${BASH_SOURCE[0]}")")" && pwd)" && cd "$DIR" || exit 1
F=secrets/options.json
GOOD=secrets/options.applied.json
MARK=secrets/.applied
die() { echo "$*" >&2; exit 1; }
mode="${1:-}"
case "$mode" in '' | --first | --restore | --allow-removals) ;; *) die "Unknown option. See the top of apply.sh." ;; esac
command -v jq >/dev/null || die "jq is not installed."
docker compose version >/dev/null 2>&1 || die "Docker Compose is not available."
docker info >/dev/null 2>&1 || die "Can't talk to Docker: run this with sudo."
[ -d secrets ] || die "$DIR/secrets does not exist."
exec 9>secrets/.apply.lock || die "Can't write in $DIR/secrets: run this with sudo."
flock -n 9 || die "Already running."

# The app runs as uid 1000, whoever owns the folder.
own() { chmod 600 "$1" && { [ "$(id -u)" != 0 ] || chown 1000:1000 "$1"; }; }
own secrets/.apply.lock
is_object() { [ -s "$1" ] && [ "$(jq -s 'length == 1 and (.[0] | type) == "object"' "$1" 2>/dev/null)" = true ]; }
# Atomic, so that a full disk or a crash can't leave half a file.
save() { cp "$1" "$2.tmp" && cmp -s "$1" "$2.tmp" && own "$2.tmp" && sync "$2.tmp" && mv -f "$2.tmp" "$2"; }
# In place, not replaced: the running container keeps seeing the same file.
restore() {
  is_object "$GOOD" || { echo "The last applied version is missing or damaged." >&2; return 1; }
  cat "$GOOD" > "$F" && own "$F" && cmp -s "$GOOD" "$F"
}

if [ -e "$GOOD" ] && ! is_object "$GOOD"; then die "$GOOD is damaged. Nothing was touched."; fi
if [ "$mode" = --restore ]; then
  [ -f "$GOOD" ] || die "Nothing was applied yet."
  if [ -d "$F" ]; then rmdir "$F" || die "$F is a folder and is not empty."; fi # Docker creates it when the file is missing
  if [ -s "$F" ] && ! cmp -s "$F" "$GOOD"; then
    save "$F" secrets/options.rejected.json || die "Can't keep a copy of your edits. Nothing was touched."
    echo "Your edits are kept in secrets/options.rejected.json."
  fi
  restore || die "Could not put the last applied version back."
  echo "options.json is back to the last applied version."
fi
[ -f "$F" ] || die "$F does not exist. New installation: copy options.example.json. Otherwise: apply.sh --restore"

if ! err="$(jq empty "$F" 2>&1)"; then
  echo "REFUSED: options.json is not valid JSON (comma, quote or brace?). The app was not touched." >&2
  grep -oE 'line [0-9]+, column [0-9]+' <<<"$err" >&2
  die "Fix it, or run apply.sh --restore: the app can not start on a broken file."
fi

# What would be ignored or go wrong is refused; what the app accepts is only reported ("note:").
report="$(jq -rs '
  def s: type == "string" and length > 0;
  def parents: [[.parent1_username, .parent1_password], [.parent2_username, .parent2_password]];
  def both: (.[0] | s) and (.[1] | s);
  def none: all(parents[]; both | not);
  def half: any(parents[]; (.[0] | s) != (.[1] | s));
  def mom: .mom_parent | . == null or . == "" or . == 0 or . == 1 or . == 2 or . == "1" or . == "2";
  if length != 1 then "the file must hold exactly one object {...}" else .[0] |
  if type != "object" then "the file must be an object {...}" else
    (if none then "note: the first household has no parent with a username and a password" else empty end),
    (if mom then empty else "note: mom_parent should be 1 or 2" end),
    ([.. | strings | select(startswith("change-me"))] | if length > 0 then "a password is still the one of the example" else empty end),
    (if ((.households // []) | type) != "array" then "households must be a list [...]" else
      .household2_slug as $h2
      | (.households // []) | to_entries[] | (.key + 1) as $n | .value
      | if type != "object" then "household #\($n) must be an object {...}" else
          (if ((.slug | s) and (.slug | test("^[a-z0-9-]+$"))) | not then "household #\($n): slug must be lowercase letters, digits and dashes" else empty end),
          (if .slug == "household-1" or ((.slug | s) and .slug == $h2) then "household #\($n): this slug is reserved" else empty end),
          (if none then "household #\($n) needs a parent with a username and a password"
           elif half then "note: household #\($n): a parent without both a username and a password is ignored" else empty end),
          (if mom then empty else "note: household #\($n): mom_parent should be 1 or 2" end)
        end
    end),
    ([(.households | arrays)[] | objects | .slug | select(s)] | if length != (unique | length) then "the same slug appears twice" else empty end),
    ([., (select(.household2_slug | s) | {parent1_username: .household2_parent1_username, parent1_password: .household2_parent1_password,
          parent2_username: .household2_parent2_username, parent2_password: .household2_parent2_password}),
      ((.households | arrays)[] | objects)] | [.[] | parents[] | select(both) | .[0]]
      | if length != (unique | length) then "the same username appears twice" else empty end)
  end end' "$F" 2>/dev/null)" || report="unexpected structure, compare it with options.example.json"
grep '^note: ' <<<"$report"
problems="$(grep -v '^note: ' <<<"$report" | grep .)"
if [ -n "$problems" ]; then
  echo "REFUSED, the app was not touched:" >&2
  sed 's/^/ - /' <<<"$problems" >&2
  die "Fix it, or run apply.sh --restore."
fi

container() { docker compose ps -q app 2>/dev/null; }
inspect() { docker inspect -f "$1" "$(container)" 2>/dev/null; }
running() { [ "$(inspect '{{.State.Health.Status}}')" = healthy ]; }
app_sees_file() { docker compose exec -T app cat /run/secrets/options.json </dev/null 2>/dev/null | cmp -s - "$F"; }
# Which start of which container loaded the applied version.
boot() { inspect '{{.Id}} {{.State.StartedAt}}'; }
loaded() { running && [ -s "$MARK" ] && [ "$(cat "$MARK")" = "$(boot)" ] && app_sees_file; }
mark() { boot > "$MARK.tmp" && own "$MARK.tmp" && mv -f "$MARK.tmp" "$MARK"; }
accept() {
  if [ -f "$GOOD" ]; then save "$GOOD" secrets/options.previous.json; fi
  save "$F" "$GOOD" && mark || die "The app runs with the new options, but they could not be recorded (disk full?). Fix that and run apply.sh again."
}

changed=
if [ -f "$GOOD" ]; then
  changed="$(jq -rn --slurpfile a "$GOOD" --slurpfile b "$F" '[($a[0] + $b[0] | keys)[] | select($a[0][.] != $b[0][.])] | join(" ")')" || die "Can't compare with the last applied version. Nothing was touched."
  if [ -z "$changed" ] && loaded; then echo "Nothing changed."; exit 0; fi
  echo "Changed options: ${changed:-none, but the app has been restarted since: applying again}"
  echo "Listed households: $(jq '.households // [] | length' "$GOOD") -> $(jq '.households // [] | length' "$F")"
  removed="$(jq -rn --slurpfile a "$GOOD" --slurpfile b "$F" '["backup_password", "backup_gdrive_token", "smtp_host", "smtp_user", "smtp_password"][] | select(($a[0][.] // "") != "" and ($b[0][.] // "") == "")')" || die "Can't compare with the last applied version. Nothing was touched."
  if [ -n "$removed" ] && [ "$mode" != --allow-removals ]; then
    echo "REFUSED, the app was not touched. These were filled in and are now empty:" >&2
    sed 's/^/ - /' <<<"$removed" >&2
    die "Backups or emails would stop. If you mean it: apply.sh --allow-removals"
  fi
elif running; then
  # First run on a running app: record what it runs with. If the file was edited since, there would be
  # no good version to come back to.
  if app_sees_file && [ "$(stat -c %Y "$F")" -lt "$(date -d "$(inspect '{{.State.StartedAt}}')" +%s)" ]; then
    accept
    echo "OK: recorded the options the app runs with. You can edit them now."
    exit 0
  fi
  [ "$mode" = --first ] || die "REFUSED: the options were edited since the app started, and no earlier version is recorded to come back to. If you are sure of them: apply.sh --first"
fi

own "$F" || die "Can't set the owner of options.json. Nothing was touched."
# The app's own parser, as the app's own user: jq accepts things Node does not (line breaks inside a string).
if ! docker compose run --rm --no-deps -T app node -e 'JSON.parse(require("fs").readFileSync(process.env.OPTIONS_PATH, "utf8"))' </dev/null >/dev/null 2>&1; then
  die "REFUSED: the app can not read options.json (a line break inside a value?). It was not touched. Fix it, or run apply.sh --restore."
fi

# Announcements are read on every request. Only when the container already sees the new file, though:
# an editor that replaces the file instead of rewriting it leaves the container on the old one.
if [ -n "$changed" ] && ! tr ' ' '\n' <<<"$changed" | grep -qvE '^announcement_(fr|en)$' && loaded; then
  accept
  echo "OK: the announcement is live, no restart needed."
  exit 0
fi

start() {
  docker compose up -d --no-deps --force-recreate --wait --wait-timeout 90 app </dev/null >/dev/null 2>&1 || return 1
  sleep 3
  logs="$(docker compose logs --no-log-prefix app </dev/null 2>&1)"
  grep -q 'listening on port' <<<"$logs" || return 1
  if grep -q 'could not be opened or migrated' <<<"$logs"; then return 1; fi
  if jq -e '[.smtp_host, .smtp_user, .smtp_password] | all(. != null and . != "")' "$F" >/dev/null; then
    grep -q 'Email reminders are on' <<<"$logs" || return 1
  fi
  if jq -e '[.backup_password, .backup_gdrive_token, .backup_repository] | any(. != null and . != "")' "$F" >/dev/null; then
    grep -q 'Backups are on' <<<"$logs" || return 1
  fi
}

# From here to the end, a lost connection or Ctrl-C must not leave the app half-way.
trap '' HUP INT TERM PIPE
# APPLY_TEST_FAIL=1 simulates a failed start (CI uses it to exercise the way back).
if start && [ "${APPLY_TEST_FAIL:-}" != 1 ]; then
  accept
  if grep -iE 'skipping|could not|no longer|does not match|is ignored' <<<"$logs"; then echo "WARNING: see above, something was not applied."; fi
  echo "OK: the app restarted with the new options."
  exit 0
fi
[ -f "$GOOD" ] || die "FAILED: the app did not start properly. See: docker compose logs app"
save "$F" secrets/options.rejected.json
restore || die "FAILED: the app did not start, and the previous version could not be put back. See: docker compose logs app"
if start; then
  mark
  die "FAILED: the app did not start properly. The previous version is back, your attempt is in secrets/options.rejected.json."
fi
die "FAILED: the app did not start, and neither did the previous version. See: docker compose logs app"
