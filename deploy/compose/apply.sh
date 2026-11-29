#!/usr/bin/env bash
# Applies secrets/options.json: checks it, restarts the app only if needed, and puts the last good
# version back if the app does not start properly. Never prints a value. See docs/operations.md.
#   apply.sh                   check and apply
#   apply.sh --restore         put the last applied version back in options.json
#   apply.sh --allow-removals  accept emptying backup_* or smtp_* options that were filled in
set -u
umask 077
DIR="$(cd "$(dirname "$(readlink -f "${BASH_SOURCE[0]}")")" && pwd)" && cd "$DIR" || exit 1
F=secrets/options.json
GOOD=secrets/options.applied.json
die() { echo "$*" >&2; exit 1; }
command -v jq >/dev/null || die "jq is not installed."
docker compose version >/dev/null 2>&1 || die "Docker Compose is not available."
docker info >/dev/null 2>&1 || die "Can't talk to Docker: run this with sudo."
[ -f "$F" ] || die "$DIR/$F does not exist: start from options.example.json."
exec 9>secrets/.apply.lock
flock -n 9 || die "Already running."

own() { chmod 600 "$1"; if [ "$(id -u)" = 0 ]; then chown "$(stat -c %u:%g secrets)" "$1"; fi; }
own secrets/.apply.lock
# In place, not replaced: the running container keeps seeing the same file.
restore() { cat "$GOOD" > "$F" && own "$F"; }

allow_removals=
case "${1:-}" in
  '') ;;
  --allow-removals) allow_removals=1 ;;
  --restore)
    [ -f "$GOOD" ] || die "Nothing was applied yet."
    restore
    echo "options.json is back to the last applied version."
    exit 0
    ;;
  *) die "Unknown option. See the top of apply.sh." ;;
esac

if ! err="$(jq empty "$F" 2>&1)"; then
  echo "REFUSED: options.json is not valid JSON (comma, quote or brace?). The app was not touched." >&2
  grep -oE 'line [0-9]+, column [0-9]+' <<<"$err" >&2
  die "Fix it, or run apply.sh --restore: the app can not start on a broken file."
fi

problems="$(jq -rs '
  def s: type == "string" and length > 0;
  def parents: [[.parent1_username, .parent1_password], [.parent2_username, .parent2_password]];
  def none: all(parents[]; ((.[0] | s) and (.[1] | s)) | not);
  def half: any(parents[]; (.[0] | s) != (.[1] | s));
  if length != 1 then "the file must hold exactly one object {...}" else .[0] |
  if type != "object" then "the file must be an object {...}" else
    (if none then "the first household needs a parent with a username and a password" else empty end),
    (if ((.households // []) | type) != "array" then "households must be a list [...]" else
      .household2_slug as $h2
      | (.households // []) | to_entries[] | (.key + 1) as $n | .value
      | if type != "object" then "household #\($n) must be an object {...}" else
          (if ((.slug | s) and (.slug | test("^[a-z0-9-]+$"))) | not then "household #\($n): slug must be lowercase letters, digits and dashes" else empty end),
          (if .slug == "household-1" or ((.slug | s) and .slug == $h2) then "household #\($n): this slug is reserved" else empty end),
          (if none then "household #\($n) needs a parent with a username and a password" else empty end),
          (if half then "household #\($n): a parent has a username without a password, or the reverse" else empty end),
          (if .mom_parent != null and .mom_parent != 1 and .mom_parent != 2 then "household #\($n): mom_parent must be 1 or 2" else empty end)
        end
    end),
    ([(.households | arrays)[] | objects | .slug | select(s)] | if length != (unique | length) then "the same slug appears twice" else empty end),
    ([.parent1_username, .parent2_username, .household2_parent1_username, .household2_parent2_username,
      ((.households | arrays)[] | objects | .parent1_username, .parent2_username) | select(s)]
      | if length != (unique | length) then "the same username appears twice" else empty end)
  end end' "$F" 2>/dev/null)" || problems="unexpected structure, compare it with options.example.json"
if [ -n "$problems" ]; then
  echo "REFUSED, the app was not touched:" >&2
  sed 's/^/ - /' <<<"$problems" >&2
  die "Fix it, or run apply.sh --restore."
fi

app_sees_file() { docker compose exec -T app cat /run/secrets/options.json </dev/null 2>/dev/null | cmp -s - "$F"; }
changed=
if [ -f "$GOOD" ]; then
  changed="$(jq -rn --slurpfile a "$GOOD" --slurpfile b "$F" '[($a[0] + $b[0] | keys)[] | select($a[0][.] != $b[0][.])] | join(" ")')"
  if [ -z "$changed" ] && app_sees_file; then echo "Nothing changed."; exit 0; fi
  echo "Changed options: ${changed:-none}"
  echo "Listed households: $(jq '.households // [] | length' "$GOOD") -> $(jq '.households // [] | length' "$F")"
  removed="$(jq -rn --slurpfile a "$GOOD" --slurpfile b "$F" '["backup_password", "backup_gdrive_token", "smtp_host", "smtp_user", "smtp_password"][] | select(($a[0][.] // "") != "" and ($b[0][.] // "") == "")')"
  if [ -n "$removed" ] && [ -z "$allow_removals" ]; then
    echo "REFUSED, the app was not touched. These were filled in and are now empty:" >&2
    sed 's/^/ - /' <<<"$removed" >&2
    die "Backups or emails would stop. If you mean it: apply.sh --allow-removals"
  fi
fi
own "$F"

accept() {
  if [ -f "$GOOD" ]; then cp "$GOOD" secrets/options.previous.json && own secrets/options.previous.json; fi
  cp "$F" "$GOOD" && own "$GOOD"
}

# Announcements are read on every request. Only when the container already sees the new file, though:
# an editor that replaces the file instead of rewriting it leaves the container on the old one.
if [ -n "$changed" ] && ! tr ' ' '\n' <<<"$changed" | grep -qvE '^announcement_(fr|en)$' && app_sees_file; then
  accept
  echo "OK: the announcement is live, no restart needed."
  exit 0
fi

start() {
  docker compose up -d --no-deps --force-recreate --wait --wait-timeout 90 app </dev/null >/dev/null 2>&1 || return 1
  sleep 3
  logs="$(docker compose logs --no-log-prefix app </dev/null 2>&1)"
  grep -q 'listening on port' <<<"$logs" || return 1
  if jq -e '[.smtp_host, .smtp_user, .smtp_password] | all(. != null and . != "")' "$F" >/dev/null; then
    grep -q 'Email reminders are on' <<<"$logs" || return 1
  fi
  if jq -e '[.backup_password, .backup_gdrive_token, .backup_repository] | any(. != null and . != "")' "$F" >/dev/null; then
    grep -q 'Backups are on' <<<"$logs" || return 1
  fi
}

# APPLY_TEST_FAIL=1 simulates a failed start (CI uses it to exercise the way back).
if start && [ "${APPLY_TEST_FAIL:-}" != 1 ]; then
  accept
  if grep -E 'Skipping|Could not|no longer exists' <<<"$logs"; then echo "WARNING: see above, something was not applied."; fi
  echo "OK: the app restarted with the new options."
  exit 0
fi
cp "$F" secrets/options.rejected.json && own secrets/options.rejected.json
[ -f "$GOOD" ] || die "FAILED: the app did not start properly. See: docker compose logs app"
restore
if start; then die "FAILED: the app did not start properly. The previous version is back, your attempt is in secrets/options.rejected.json."; fi
die "FAILED: the app did not start, and neither did the previous version. See: docker compose logs app"
