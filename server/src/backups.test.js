import test from 'node:test';
import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import Database from 'better-sqlite3';
import {
  DEFAULT_REPOSITORY,
  KEEP,
  RESTIC_NO_REPOSITORY,
  alertEmail,
  displayRepository,
  ensureRepository,
  isBackupDue,
  isCheckDue,
  isReportDue,
  normalizeGdriveToken,
  nextAlert,
  readBackupConfig,
  resticEnv,
  runBackup,
  runRestic,
  sanitizeState,
  startBackupScheduler,
  verifyLatestRestore,
} from './backups.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const schemaSql = fs.readFileSync(path.join(__dirname, '..', 'schema.sql'), 'utf8');

// The restic binary: RESTIC_BIN, else `restic` on PATH. Integration tests skip without it.
const RESTIC = process.env.RESTIC_BIN || 'restic';
let hasRestic = true;
try {
  execFileSync(RESTIC, ['version'], { stdio: 'ignore' });
} catch {
  hasRestic = false;
}
const needsRestic = { skip: hasRestic ? false : 'restic is not installed (set RESTIC_BIN)' };

const at = (iso) => new Date(iso);
const TOKEN = '{"access_token":"x","token_type":"Bearer","refresh_token":"y","expiry":"2030-01-01T00:00:00Z"}';

// ---- configuration ----

test('backups are simply off while no backup option is set', () => {
  assert.deepEqual(readBackupConfig({}), { enabled: false });
});

test('a half-done configuration is an error to report, not a silent "off"', () => {
  assert.match(readBackupConfig({ backup_password: 'k' }).error, /backup_gdrive_token is empty/);
  assert.match(readBackupConfig({ backup_gdrive_token: TOKEN }).error, /backup_password/);
  assert.match(readBackupConfig({ backup_password: 'k', backup_gdrive_token: '{"access_tok' }).error, /not what rclone authorize printed/);
  assert.equal(readBackupConfig({ backup_password: 'k' }).enabled, false);
});

test('a complete configuration uses the Google Drive folder by default', () => {
  const c = readBackupConfig({ backup_password: 'k', backup_gdrive_token: TOKEN }, {});
  assert.equal(c.enabled, true);
  assert.equal(c.repository, DEFAULT_REPOSITORY);
  assert.equal(c.gdriveToken, TOKEN);
});

test('the Google token is accepted in every shape rclone authorize prints', () => {
  const plain = JSON.parse(TOKEN);
  const envelope = JSON.stringify({ client_id: '', client_secret: '', token: TOKEN });
  const blob = Buffer.from(envelope).toString('base64');
  const urlSafeBlob = Buffer.from(envelope).toString('base64url');
  for (const pasted of [
    TOKEN,
    envelope,
    blob,
    urlSafeBlob,
    `--->\n${blob.slice(0, 40)}\n${blob.slice(40)}\n<---`, // wrapped by the terminal, arrows included
    `  ${blob}  `,
  ]) {
    assert.deepEqual(JSON.parse(normalizeGdriveToken(pasted)), plain, pasted.slice(0, 30));
  }
  const c = readBackupConfig({ backup_password: 'k', backup_gdrive_token: blob }, {});
  assert.equal(c.enabled, true);
  assert.deepEqual(JSON.parse(c.gdriveToken), plain);
});

test('anything else is refused with a clear message', () => {
  for (const bad of ['hello', '{"foo":1}', 'eyJub3QganNvbg', '{"token":"{\\"nope\\":1}"}']) {
    assert.equal(normalizeGdriveToken(bad), null, bad);
  }
  assert.match(readBackupConfig({ backup_password: 'k', backup_gdrive_token: 'hello' }).error, /not what rclone authorize printed/);
});

test('a local repository needs no Google token', () => {
  const c = readBackupConfig({ backup_password: 'k', backup_repository: '/backups/repo' }, {});
  assert.equal(c.enabled, true);
  assert.equal(c.gdriveToken, null);
});

test('credentials in a repository URL never reach the log', () => {
  assert.equal(displayRepository('rest:https://user:secret@host/repo'), 'rest:https://***@host/repo');
  assert.equal(displayRepository(DEFAULT_REPOSITORY), DEFAULT_REPOSITORY);
});

test('restic gets its secrets by environment, and Google access is limited to its own files', () => {
  const env = resticEnv({ repository: DEFAULT_REPOSITORY, password: 'k', gdriveToken: TOKEN }, '/w', { PATH: '/bin', TZ: 'Europe/London' });
  assert.equal(env.RESTIC_PASSWORD, 'k');
  assert.equal(env.RCLONE_CONFIG_GDRIVE_TYPE, 'drive');
  assert.equal(env.RCLONE_CONFIG_GDRIVE_SCOPE, 'drive.file');
  assert.equal(env.RCLONE_CONFIG_GDRIVE_TOKEN, TOKEN);
  assert.equal(env.TZ, 'Europe/London');
  // Nothing else from the server's environment leaks to the child (SMTP password, options...).
  const plain = resticEnv({ repository: '/r', password: 'k' }, '/w', { PATH: '/bin', SMTP_PASSWORD: 'no' });
  assert.equal(plain.SMTP_PASSWORD, undefined);
  assert.equal(plain.RCLONE_CONFIG_GDRIVE_TOKEN, undefined);
});

// ---- the repository is never re-created by mistake (fake restic: chosen exit codes) ----

function fakeRun(codes) {
  const calls = [];
  const run = async (args) => {
    calls.push(args[0]);
    return { code: codes[args[0]] ?? 0, stdout: '', stderr: `${args[0]} said no`, reason: null };
  };
  return { run, calls };
}

test('an existing repository is used as is', async () => {
  const { run, calls } = fakeRun({ cat: 0 });
  assert.equal(await ensureRepository(run, { allowInit: true, repository: 'r' }), false);
  assert.deepEqual(calls, ['cat']);
});

test('a network or password error never leads to creating a repository', async () => {
  for (const code of [1, 12, -1]) {
    const { run, calls } = fakeRun({ cat: code });
    await assert.rejects(ensureRepository(run, { allowInit: true, repository: 'r' }), /repository check failed/);
    assert.deepEqual(calls, ['cat']);
  }
});

test('the first run creates the repository', async () => {
  const { run, calls } = fakeRun({ cat: RESTIC_NO_REPOSITORY });
  assert.equal(await ensureRepository(run, { allowInit: true, repository: 'r' }), true);
  assert.deepEqual(calls, ['cat', 'init']);
});

test('once backups exist, a vanished repository is reported, not replaced by an empty one', async () => {
  const { run, calls } = fakeRun({ cat: RESTIC_NO_REPOSITORY });
  await assert.rejects(ensureRepository(run, { allowInit: false, repository: 'r' }), /no longer visible/);
  assert.deepEqual(calls, ['cat']);
});

test('a missing restic binary says so instead of "exit -1" with no detail', async () => {
  const r = await runRestic({ repository: '/r', password: 'k', resticBin: path.join(os.tmpdir(), 'no-such-restic') }, os.tmpdir(), ['version']);
  assert.equal(r.code, -1);
  assert.match(r.reason, /ENOENT/);
});

// ---- scheduling and alerts ----

test('the backup is due once a night, after 03:30 local time', () => {
  const night = (h, m) => new Date(2026, 10, 28, h, m);
  assert.equal(isBackupDue({}, night(3, 29)), false);
  assert.equal(isBackupDue({}, night(3, 30)), true);
  assert.equal(isBackupDue({ lastSuccessAt: night(3, 31).toISOString() }, night(14, 0)), false);
  // Yesterday's success doesn't count for tonight.
  assert.equal(isBackupDue({ lastSuccessAt: new Date(2026, 10, 27, 3, 31).toISOString() }, night(9, 0)), true);
  // Server off at night: the backup runs as soon as it's back.
  assert.equal(isBackupDue({ lastSuccessAt: new Date(2026, 10, 26, 3, 31).toISOString() }, night(18, 0)), true);
});

test('after a failure it retries an hour later, not every tick', () => {
  const state = { lastAttemptAt: new Date(2026, 10, 28, 3, 30).toISOString() };
  assert.equal(isBackupDue(state, new Date(2026, 10, 28, 4, 0)), false);
  assert.equal(isBackupDue(state, new Date(2026, 10, 28, 4, 31)), true);
});

test('the repository check and restore test run once a week', () => {
  assert.equal(isCheckDue({}, at('2026-11-28T03:30:00Z')), true);
  assert.equal(isCheckDue({ lastCheckAt: '2026-11-25T03:30:00Z' }, at('2026-11-28T03:30:00Z')), false);
  assert.equal(isCheckDue({ lastCheckAt: '2026-11-21T03:30:00Z' }, at('2026-11-28T03:30:00Z')), true);
});

test('a timestamp from the future (clock jump) is dropped instead of blocking backups for ever', () => {
  const now = at('2026-11-28T12:00:00Z');
  const s = sanitizeState({ lastSuccessAt: '2027-01-01T00:00:00Z', lastAttemptAt: 'garbage', lastCheckAt: '2026-11-27T00:00:00Z' }, now);
  assert.deepEqual(s, { lastCheckAt: '2026-11-27T00:00:00Z' });
  assert.equal(isBackupDue(s, now), true);
});

test('alerts: one email per problem streak, a reminder if still broken after 48 h, one when fixed', () => {
  let r = nextAlert({ lastSuccessAt: '2026-11-27T03:30:00Z' }, at('2026-11-28T03:30:00Z'), 'failure');
  assert.equal(r.alert, 'failed');
  // Hourly retries keep failing: no flood.
  r = nextAlert(r.state, at('2026-11-28T04:30:00Z'), 'failure');
  assert.equal(r.alert, null);
  r = nextAlert(r.state, at('2026-11-28T22:00:00Z'), null);
  assert.equal(r.alert, null);
  // 48 h without a backup sent.
  r = nextAlert(r.state, at('2026-11-29T03:31:00Z'), 'failure');
  assert.equal(r.alert, 'stale');
  r = nextAlert(r.state, at('2026-11-29T10:00:00Z'), 'failure');
  assert.equal(r.alert, null);
  r = nextAlert(r.state, at('2026-11-30T03:32:00Z'), 'failure');
  assert.equal(r.alert, 'stale');
  r = nextAlert(r.state, at('2026-11-30T04:32:00Z'), 'success');
  assert.equal(r.alert, 'recovered');
  assert.equal(r.state.alertedAt, undefined);
  r = nextAlert({ ...r.state, lastSuccessAt: '2026-11-30T04:32:00Z' }, at('2026-12-01T03:30:00Z'), 'success');
  assert.equal(r.alert, null);
});

test('a scheduler that never manages to run warns after 48 h', () => {
  assert.equal(nextAlert({ firstSeenAt: '2026-11-26T03:00:00Z' }, at('2026-11-28T03:01:00Z'), null).alert, 'stale');
});

test('the "all good" email goes out once a month, on the first clean run', () => {
  assert.equal(isReportDue({}, new Date(2026, 10, 28)), true);
  assert.equal(isReportDue({ lastReportAt: new Date(2026, 10, 1, 4).toISOString() }, new Date(2026, 10, 28)), false);
  assert.equal(isReportDue({ lastReportAt: new Date(2026, 10, 28, 4).toISOString() }, new Date(2026, 11, 1, 4)), true);
  const mail = alertEmail('monthly', { lastSuccessAt: '2026-12-01T03:31:00Z', lastCheckAt: '2026-11-29T03:31:00Z', lastHouseholds: 6 });
  assert.match(mail.subject, /OK/);
  assert.match(mail.text, /6 household/);
  assert.match(mail.text, /2026-11-29 03:31 UTC/);
});

test('alert emails say what happened', () => {
  const failed = alertEmail('failed', { lastSuccessAt: '2026-11-27T03:30:00Z', lastError: 'restic backup failed (exit 1): boom' });
  assert.match(failed.subject, /problem/);
  assert.match(failed.text, /boom/);
  assert.match(failed.text, /2026-11-27 03:30 UTC/);
  assert.match(alertEmail('stale', {}).text, /never/);
  assert.match(alertEmail('recovered', { lastSuccessAt: '2026-11-28T03:30:00Z' }).subject, /working again/);
});

// ---- real restic, local repository ----

function makeHousehold(householdsDir, slug, username) {
  const dir = path.join(householdsDir, slug);
  fs.mkdirSync(dir, { recursive: true });
  const db = new Database(path.join(dir, 'data.db'));
  db.pragma('journal_mode = WAL');
  db.exec(schemaSql);
  db.prepare(`INSERT INTO users (username, display_name, password_hash) VALUES (?, ?, 'h')`).run(username, username);
  fs.writeFileSync(path.join(dir, 'config-list-household.json'), JSON.stringify({ slug }));
  return { slug, db };
}

function sandbox() {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'bt-backup-'));
  const householdsDir = path.join(root, 'households');
  const households = [makeHousehold(householdsDir, 'household-1', 'alice'), makeHousehold(householdsDir, 'kim', 'kim')];
  const config = readBackupConfig(
    { backup_password: 'correct horse battery staple', backup_repository: path.join(root, 'repo') },
    { RESTIC_BIN: RESTIC }
  );
  const workDir = path.join(root, 'backup');
  const cleanup = () => {
    for (const h of households) h.db.close();
    fs.rmSync(root, { recursive: true, force: true });
  };
  return { root, householdsDir, households, config, workDir, cleanup };
}

function restic(config, workDir, args, cwd) {
  return execFileSync(RESTIC, args, { env: resticEnv(config, workDir), encoding: 'utf8', cwd });
}

const snapshotCount = (s) => JSON.parse(restic(s.config, s.workDir, ['snapshots', '--json'])).length;

test('first run creates the encrypted repository, backs up every household and passes a real restore test', needsRestic, async () => {
  const s = sandbox();
  try {
    const first = await runBackup({ ...s, withCheck: true });
    assert.deepEqual(first, { households: 2, createdRepository: true, missing: [], verified: 2, checkError: null });

    // A write while the app runs lands in the next snapshot.
    s.households[0].db.prepare(`INSERT INTO users (username, display_name, password_hash) VALUES ('bob','bob','h')`).run();
    const second = await runBackup({ ...s, allowInit: false });
    assert.equal(second.createdRepository, false);

    const snapshots = JSON.parse(restic(s.config, s.workDir, ['snapshots', '--json']));
    assert.equal(snapshots.length, 2);
    assert.ok(snapshots.every((x) => x.hostname === 'baby-tracker' && x.tags.includes('households')));

    const target = path.join(s.root, 'restored');
    restic(s.config, s.workDir, ['restore', 'latest', '--target', target]);
    const db = new Database(path.join(target, 'household-1', 'data.db'), { readonly: true });
    assert.equal(db.prepare('SELECT count(*) AS n FROM users').get().n, 2);
    db.close();
    assert.ok(fs.existsSync(path.join(target, 'kim', 'config-list-household.json')));

    // The plaintext staging and restore-test copies never stay on disk.
    assert.equal(fs.existsSync(path.join(s.workDir, 'staging')), false);
    assert.equal(fs.existsSync(path.join(s.workDir, 'restore-test')), false);
    // And the repository is unreadable without the key: no plaintext, wrong key refused.
    assert.throws(() => restic({ ...s.config, password: 'wrong' }, s.workDir, ['snapshots']));
    const repoData = path.join(s.root, 'repo', 'data');
    const bytes = fs
      .readdirSync(repoData, { recursive: true })
      .map((f) => path.join(repoData, f))
      .filter((f) => fs.statSync(f).isFile())
      .map((f) => fs.readFileSync(f).toString('latin1'))
      .join('');
    assert.equal(bytes.includes('alice'), false);
  } finally {
    s.cleanup();
  }
});

test('a household that cannot be opened is reported, while the others are still backed up', needsRestic, async () => {
  const s = sandbox();
  try {
    const result = await runBackup({ ...s, households: [s.households[0]], expectedSlugs: ['household-1', 'kim'], withCheck: true });
    assert.deepEqual(result.missing, ['kim']);
    assert.equal(result.verified, 1);
    assert.equal(snapshotCount(s), 1);
  } finally {
    s.cleanup();
  }
});

test('the restore test notices a household missing from the backup', needsRestic, async () => {
  const s = sandbox();
  try {
    await runBackup({ ...s, households: [s.households[0]] });
    const run = (args, opts) => runRestic(s.config, s.workDir, args, opts);
    await assert.rejects(verifyLatestRestore(run, path.join(s.root, 't'), ['household-1', 'kim']), /missing from the backup: kim/);
    assert.equal(fs.existsSync(path.join(s.root, 't')), false);
  } finally {
    s.cleanup();
  }
});

test('a failing weekly check is reported separately: the backup itself was still sent', needsRestic, async () => {
  const s = sandbox();
  try {
    const real = (args, opts) => runRestic(s.config, s.workDir, args, opts);
    const run = async (args, opts) => (args[0] === 'check' ? { code: 1, stdout: '', stderr: 'pack is damaged', reason: null } : real(args, opts));
    const result = await runBackup({ ...s, withCheck: true, run });
    assert.match(result.checkError, /check failed .*pack is damaged/);
    assert.equal(snapshotCount(s), 1);
  } finally {
    s.cleanup();
  }
});

test('history policy: 7 daily, 4 weekly, 12 monthly copies, older ones deleted', needsRestic, async () => {
  const s = sandbox();
  try {
    await runBackup({ ...s });
    // Older copies: every 10 days over the past 500 days.
    const old = path.join(s.root, 'old');
    fs.mkdirSync(old);
    fs.writeFileSync(path.join(old, 'x'), 'x');
    const today = new Date();
    for (let d = 1; d <= 500; d += 10) {
      const t = new Date(today.getTime() - d * 86400000).toISOString().slice(0, 19).replace('T', ' ');
      restic(s.config, s.workDir, ['backup', '.', '--host', 'baby-tracker', '--tag', 'households', '--time', t, '--quiet'], old);
    }
    await runBackup({ ...s, allowInit: false });
    const left = JSON.parse(restic(s.config, s.workDir, ['snapshots', '--json'])).map((x) => new Date(x.time));
    const oldest = Math.min(...left.map((t) => t.getTime()));
    assert.ok(left.length <= KEEP.daily + KEEP.weekly + KEEP.monthly, `${left.length} copies kept`);
    assert.ok(left.length >= KEEP.monthly, `${left.length} copies kept`);
    // Nothing older than about 13 months survives.
    assert.ok(today - oldest < 400 * 86400000, `oldest copy is ${Math.round((today - oldest) / 86400000)} days old`);
  } finally {
    s.cleanup();
  }
});

function scheduler(s, extra) {
  return startBackupScheduler({
    config: s.config,
    getHouseholds: () => s.households,
    householdsDir: s.householdsDir,
    workDir: s.workDir,
    intervalMs: 1e9,
    firstDelayMs: 1e9,
    ...extra,
  });
}

function fakeMailer() {
  const sent = [];
  return { sent, config: { adminEmail: 'admin@example.test' }, send: async (m) => sent.push(m) };
}

test('scheduler: an unusable configuration emails the admin instead of staying silent', async () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'bt-backup-'));
  const mailer = fakeMailer();
  try {
    const sch = startBackupScheduler({
      config: readBackupConfig({ backup_password: 'k', backup_gdrive_token: '{"half' }),
      getHouseholds: () => [],
      householdsDir: root,
      workDir: path.join(root, 'backup'),
      mailer,
      intervalMs: 1e9,
      firstDelayMs: 1e9,
      clock: () => new Date(2026, 10, 28, 3, 31),
    });
    await sch.tick();
    sch.stop();
    assert.equal(mailer.sent.length, 1);
    assert.match(mailer.sent[0].text, /not what rclone authorize printed/);
    assert.equal(mailer.sent[0].text.includes('{"half'), false);
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

test('scheduler: a failure emails the admin once, the fix says so, and a done night does nothing more', needsRestic, async () => {
  const s = sandbox();
  const mailer = fakeMailer();
  let now = new Date(2026, 10, 28, 3, 31);
  try {
    await runBackup({ ...s }); // repository created with the real key
    const bad = scheduler(s, { config: { ...s.config, password: 'wrong key' }, mailer, clock: () => now });
    await bad.tick();
    bad.stop();
    assert.equal(mailer.sent.length, 1);
    assert.match(mailer.sent[0].subject, /problem/);
    assert.equal(mailer.sent[0].to, 'admin@example.test');

    now = new Date(2026, 10, 28, 4, 35);
    const good = scheduler(s, { mailer, clock: () => now });
    await good.tick();
    const afterFirst = snapshotCount(s);
    await good.tick(); // already done tonight
    good.stop();
    assert.equal(snapshotCount(s), afterFirst);
    assert.equal(mailer.sent.length, 2);
    assert.match(mailer.sent[1].subject, /working again/);

    // Next night: clean run, first "all good" report of the month, then nothing more this month.
    now = new Date(2026, 10, 29, 3, 40);
    const later = scheduler(s, { mailer, clock: () => now });
    await later.tick();
    now = new Date(2026, 10, 30, 3, 40);
    await later.tick();
    later.stop();
    assert.equal(mailer.sent.length, 3);
    assert.match(mailer.sent[2].subject, /backups are OK/);
    const state = JSON.parse(fs.readFileSync(path.join(s.workDir, 'state.json'), 'utf8'));
    assert.ok(state.lastSuccessAt && state.lastCheckAt);
  } finally {
    s.cleanup();
  }
});

test('scheduler: a household that cannot be opened triggers an alert', needsRestic, async () => {
  const s = sandbox();
  const mailer = fakeMailer();
  try {
    const sch = scheduler(s, {
      getHouseholds: () => [s.households[0]],
      listSlugs: () => ['household-1', 'kim'],
      mailer,
      clock: () => new Date(2026, 10, 28, 3, 31),
    });
    await sch.tick();
    sch.stop();
    assert.equal(mailer.sent.length, 1);
    assert.match(mailer.sent[0].text, /kim could not be opened/);
    assert.equal(snapshotCount(s), 1);
  } finally {
    s.cleanup();
  }
});
