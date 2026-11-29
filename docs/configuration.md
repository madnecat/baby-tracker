# Configuration

Everything is set with one list of options, the same for both ways of running the app:

| | Home Assistant add-on | Server (Docker Compose) |
|---|---|---|
| Where | the add-on's Configuration tab | `deploy/compose/secrets/options.json` |
| Starting point | the defaults shown there | `deploy/compose/options.example.json` |
| To apply | Save, then restart the add-on | `apply.sh` (see [operations.md](operations.md)) |

Options are read **when the app starts**, except the announcements, which are read on every request.
They hold passwords: never commit them, never paste them in a chat or an issue.

## First household

| Option | |
|---|---|
| `parent1_username`, `parent1_password` | Required. Used to create the account, on the first start |
| `parent1_display_name` | Name shown in the app (default: the username) |
| `parent2_username`, `parent2_password`, `parent2_display_name` | The other parent, optional |
| `mom_parent` | `1` or `2`: which parent is Mum, for her medication reminders. Optional |
| `session_secret` | No longer used, can stay empty |

For this household, the usernames are read once too: changing one here later does **not** rename the
account, and Mum's reminders stop if that parent is `mom_parent`.

Passwords are only used **to create** an account. After that, parents change theirs in the app.

## More households

Add an entry to the `households` list, then apply. Each household has its own database and can't see
the others.

In Home Assistant, the Configuration tab has a form for the list. On a server, in `options.json`:

```json
"households": [
  {
    "slug": "smith",
    "parent1_username": "jo",
    "parent1_password": "a-long-first-password",
    "parent1_display_name": "Jo",
    "parent2_username": "robin",
    "parent2_password": "another-long-password",
    "parent2_display_name": "Robin",
    "mom_parent": 1
  }
]
```

Entries are separated by a comma, with none after the last one.

- `slug`: lowercase letters, digits and dashes. It names the household's folder: **never change it**.
  `household-1` is reserved for the first household.
- A household needs at least one parent, and a parent needs both a username and a password.
- **Usernames are unique across all households**: there is no household picker when signing in.
- For a listed household, changing a username renames the account. Adding the second parent later creates the account.
- **Removing an entry deletes nothing**: the data stays and its parents can still sign in. Its slug
  can't be reused for another family.
- A bad entry is skipped and logged (`Skipping "households" entry ...`), without affecting the others.

`household2_*` is an older way of adding one more household. If you use it, leave it as it is. Otherwise,
use the list.

## Emails (optional)

Medication reminders, administrator alerts. Off unless `smtp_host`, `smtp_user` and `smtp_password` are
all set.

| Option | |
|---|---|
| `smtp_host`, `smtp_port` | Mail server. `465` (TLS) by default, other ports must support STARTTLS |
| `smtp_user`, `smtp_password` | Mail account |
| `smtp_from` | Sender (default: `smtp_user`) |
| `public_url` | Address of the app, for the link in emails |
| `admin_email` | Receives households' requests and backup alerts |

## Backups (optional, recommended)

`backup_password`, `backup_gdrive_token` and `backup_repository`: see [backups.md](backups.md). Without
`backup_password`, the backups can never be read: keep it somewhere other than the server.

## Announcement (optional)

`announcement_fr` and `announcement_en`: a short notice shown to everyone at the top of the app, 300
characters at most. Empty for none. If only one is filled in, everyone sees it. **It is public** (the
sign-in page shows it too). No restart needed.
