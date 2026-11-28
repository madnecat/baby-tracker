import { execFile } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import Database from 'better-sqlite3';
import { loadOptions } from './bootstrap.js';

// Nightly encrypted off-server backup of every household database (see docs/backups.md).
//
// restic encrypts on the server before anything is sent (the password never leaves the server;
// the repository only holds keys encrypted with it) and keeps the history; rclone is the transport
// to Google Drive. Both are static binaries baked into the image. Credentials come from the add-on
// options and only ever reach the child processes as environment variables: never on a command
// line, never in a log or an email.

export const DEFAULT_REPOSITORY = 'rclone:gdrive:baby-tracker-backups';
export const BACKUP_HOUR = 3;
export const BACKUP_MINUTE = 30;
export const RETRY_AFTER_MS = 60 * 60 * 1000;
export const STALE_AFTER_MS = 48 * 60 * 60 * 1000;
export const STALE_REMINDER_MS = 24 * 60 * 60 * 1000;
export const CHECK_EVERY_MS = 7 * 24 * 60 * 60 * 1000;
// What the history keeps. With the Drive bin (30 days) a deleted household is gone from every copy
// after about 13 months; the "Your data" box says so (privacy.backups.body).
export const KEEP = { daily: 7, weekly: 4, monthly: 12 };
const SNAPSHOT_HOST = 'baby-tracker';
const SNAPSHOT_TAG = 'households';
const RESTIC_TIMEOUT_MS = 30 * 60 * 1000;
// restic's exit code for "there is no repository at that location" (restic >= 0.17).
export const RESTIC_NO_REPOSITORY = 10;
const BACKUP_OPTIONS = ['backup_password', 'backup_gdrive_token', 'backup_repository'];

/**
 * Backup settings from the add-on options:
 * - { enabled: false } when none of the backup options is set (backups simply off);
 * - { enabled: false, error } when they are set but incomplete or invalid, so the scheduler can
 *   email the admin instead of failing silently;
 * - { enabled: true, ... } otherwise.
 */
export function readBackupConfig(options = loadOptions(), env = process.env) {
  if (!BACKUP_OPTIONS.some((k) => String(options[k] || '').trim())) return { enabled: false };
  const password = String(options.backup_password || '');
  const repository = String(options.backup_repository || '').trim() || DEFAULT_REPOSITORY;
  const token = String(options.backup_gdrive_token || '').trim();
  const usesDrive = repository.startsWith('rclone:gdrive:');
  const off = (error) => ({ enabled: false, error, repository });
  let gdriveToken = null;
  if (!password) return off('backup_password (the encryption key) is empty');
  if (usesDrive) {
    if (!token) return off('backup_gdrive_token is empty');
    gdriveToken = normalizeGdriveToken(token);
    if (!gdriveToken) return off('backup_gdrive_token is not what rclone authorize printed');
  }
  return {
    enabled: true,
    repository,
    password,
    gdriveToken,
    resticBin: env.RESTIC_BIN || 'restic',
    rcloneBin: env.RCLONE_BIN || 'rclone',
  };
}

/**
 * The Google token as rclone wants it ({"access_token":...,"refresh_token":...}), from whatever
 * `rclone authorize` printed and the admin pasted: that JSON itself, recent rclone's base64 blob
 * (`eyJ...`, possibly wrapped over several lines or with the arrows around it), or the
 * {"client_id","client_secret","token":"<JSON as a string>"} envelope inside that blob.
 * Returns null when it is none of these.
 */
export function normalizeGdriveToken(raw, depth = 0) {
  const text = String(raw || '').trim();
  if (!text || depth > 2) return null;
  if (text.startsWith('{')) {
    let parsed;
    try {
      parsed = JSON.parse(text);
    } catch {
      return null;
    }
    if (parsed && typeof parsed.access_token === 'string') return JSON.stringify(parsed);
    if (parsed && typeof parsed.token === 'string') return normalizeGdriveToken(parsed.token, depth + 1);
    if (parsed && typeof parsed.token === 'object') return normalizeGdriveToken(JSON.stringify(parsed.token), depth + 1);
    return null;
  }
  const b64 = text.replace(/[^A-Za-z0-9+/=_-]/g, '').replace(/^-+|-+$/g, '');
  if (!b64.startsWith('eyJ')) return null;
  const decoded = Buffer.from(b64.replace(/-/g, '+').replace(/_/g, '/'), 'base64').toString('utf8');
  return normalizeGdriveToken(decoded, depth + 1);
}

/** The repository location for logs: any user:password in a URL is masked. */
export function displayRepository(repository) {
  return String(repository).replace(/\/\/[^/@]*@/, '//***@');
}

/** Environment for restic: its secrets, and the rclone remote "gdrive" defined entirely by env vars. */
export function resticEnv(config, workDir, baseEnv = process.env) {
  const env = {
    PATH: baseEnv.PATH || '/usr/local/bin:/usr/bin:/bin',
    HOME: baseEnv.HOME || '/tmp',
    RESTIC_REPOSITORY: config.repository,
    RESTIC_PASSWORD: config.password,
    RESTIC_CACHE_DIR: path.join(workDir, 'cache'),
    // The remote is defined by the RCLONE_CONFIG_GDRIVE_* variables below, which win over any file;
    // this only keeps rclone from looking for (or writing) a config in a home folder.
    RCLONE_CONFIG: path.join(workDir, 'rclone.conf'),
  };
  if (baseEnv.TZ) env.TZ = baseEnv.TZ; // restic's day buckets follow the same clock as the scheduler
  if (baseEnv.SystemRoot) env.SystemRoot = baseEnv.SystemRoot; // Windows (local tests) needs it
  if (config.gdriveToken) {
    env.RCLONE_CONFIG_GDRIVE_TYPE = 'drive';
    // Only files created through rclone's app: the server can't see the rest of the Drive.
    env.RCLONE_CONFIG_GDRIVE_SCOPE = 'drive.file';
    env.RCLONE_CONFIG_GDRIVE_TOKEN = config.gdriveToken;
  }
  return env;
}

/**
 * Runs restic and resolves (never rejects) with { code, stdout, stderr, reason }. A run that hangs
 * is killed hard after 30 minutes, so the scheduler can never stay stuck.
 */
export function runRestic(config, workDir, args, { cwd } = {}) {
  const fullArgs = [...args];
  if (config.repository.startsWith('rclone:')) fullArgs.push('-o', `rclone.program=${config.rcloneBin}`);
  return new Promise((resolve) => {
    execFile(
      config.resticBin,
      fullArgs,
      {
        env: resticEnv(config, workDir),
        cwd,
        timeout: RESTIC_TIMEOUT_MS,
        killSignal: 'SIGKILL',
        maxBuffer: 16 * 1024 * 1024,
      },
      (error, stdout, stderr) => {
        let code = 0;
        let reason = null;
        if (error) {
          code = typeof error.code === 'number' ? error.code : -1;
          if (error.killed || error.signal) reason = `stopped after ${RESTIC_TIMEOUT_MS / 60000} min (${error.signal || 'killed'})`;
          else if (code === -1) reason = error.message; // e.g. restic not found
        }
        resolve({ code, stdout: String(stdout), stderr: String(stderr), reason });
      }
    );
  });
}

function resticError(step, result) {
  const output = (result.stderr || result.stdout || '').trim().split('\n').slice(-3).join(' | ');
  const detail = [result.reason, output].filter(Boolean).join(': ');
  return new Error(`restic ${step} failed (exit ${result.code}): ${detail.slice(0, 500)}`);
}

/**
 * Makes sure the repository exists. It is created only on the very first run (`allowInit`), and
 * only when restic says there is none: after a first success, "no repository" means the folder was
 * moved or deleted, or the token can't see it any more. That is reported, never papered over with
 * a fresh empty repository that would split the history.
 */
export async function ensureRepository(run, { allowInit, repository }) {
  const probe = await run(['cat', 'config']);
  if (probe.code === 0) return false;
  if (probe.code !== RESTIC_NO_REPOSITORY) throw resticError('repository check', probe);
  if (!allowInit) {
    throw new Error(
      `the backup repository is no longer visible at ${displayRepository(repository)} ` +
        '(moved or deleted, or a Google token from another app?). Not creating a new one: see docs/backups.md.'
    );
  }
  const init = await run(['init']);
  if (init.code !== 0) throw resticError('init', init);
  return true;
}

/**
 * Consistent copies of every household into `stagingDir/<slug>/`: the SQLite online backup of
 * data.db (the app keeps running and writing), plus the household's other small files.
 */
export async function stageHouseholds(households, householdsDir, stagingDir) {
  fs.rmSync(stagingDir, { recursive: true, force: true });
  fs.mkdirSync(stagingDir, { recursive: true });
  for (const { slug, db } of households) {
    const target = path.join(stagingDir, slug);
    fs.mkdirSync(target);
    const source = path.join(householdsDir, slug);
    for (const name of fs.readdirSync(source)) {
      if (name.startsWith('data.db')) continue;
      const file = path.join(source, name);
      if (fs.statSync(file).isFile()) fs.copyFileSync(file, path.join(target, name));
    }
    await db.backup(path.join(target, 'data.db'));
  }
}

/** Restores the latest snapshot into `targetDir` and checks every expected database is there and intact. */
export async function verifyLatestRestore(run, targetDir, expectedSlugs) {
  fs.rmSync(targetDir, { recursive: true, force: true });
  try {
    const restored = await run(['restore', 'latest', '--host', SNAPSHOT_HOST, '--tag', SNAPSHOT_TAG, '--target', targetDir]);
    if (restored.code !== 0) throw resticError('restore', restored);
    const files = findDataDbs(targetDir);
    const slugs = files.map((f) => path.basename(path.dirname(f)));
    const missing = expectedSlugs.filter((s) => !slugs.includes(s));
    if (missing.length) throw new Error(`restore test: household(s) missing from the backup: ${missing.join(', ')}`);
    for (const file of files) {
      const db = new Database(file, { readonly: true });
      try {
        const result = db.pragma('integrity_check', { simple: true });
        if (result !== 'ok') throw new Error(`restore test: ${path.basename(path.dirname(file))} is damaged (${result})`);
        // Intact is not enough: it must also be a real household database.
        db.prepare('SELECT count(*) FROM users').get();
      } finally {
        db.close();
      }
    }
    return slugs.length;
  } finally {
    fs.rmSync(targetDir, { recursive: true, force: true });
  }
}

function findDataDbs(dir) {
  const out = [];
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) out.push(...findDataDbs(full));
    else if (entry.name === 'data.db') out.push(full);
  }
  return out;
}

/**
 * One run: stage, send, apply the history policy and, when `withCheck`, verify the whole repository
 * and do a real restore test. Throws when nothing could be sent. Problems that happen after the
 * data reached the repository are returned instead (`missing`, `checkError`), so the caller still
 * records the backup as sent while alerting.
 *
 * `expectedSlugs` is every household folder on disk: one that can't be opened (and so isn't in
 * `households`) is reported as missing rather than silently left out.
 */
export async function runBackup({
  config,
  households,
  expectedSlugs = households.map((h) => h.slug),
  householdsDir,
  workDir,
  withCheck = false,
  allowInit = true,
  run = (args, opts) => runRestic(config, workDir, args, opts),
}) {
  const stagingDir = path.join(workDir, 'staging');
  fs.mkdirSync(path.join(workDir, 'cache'), { recursive: true });
  try {
    const createdRepository = await ensureRepository(run, { allowInit, repository: config.repository });
    if (households.length === 0) throw new Error('no household could be opened, nothing to back up');
    await stageHouseholds(households, householdsDir, stagingDir);

    const backup = await run(['backup', '.', '--host', SNAPSHOT_HOST, '--tag', SNAPSHOT_TAG, '--retry-lock', '10m', '--quiet'], {
      cwd: stagingDir,
    });
    if (backup.code !== 0) throw resticError('backup', backup);

    const forget = await run([
      'forget', '--host', SNAPSHOT_HOST, '--tag', SNAPSHOT_TAG, '--group-by', 'host,tags',
      '--keep-daily', String(KEEP.daily), '--keep-weekly', String(KEEP.weekly),
      '--keep-monthly', String(KEEP.monthly), '--prune', '--retry-lock', '10m', '--quiet',
    ]);
    if (forget.code !== 0) throw resticError('forget', forget);

    const sent = households.map((h) => h.slug);
    const missing = expectedSlugs.filter((s) => !sent.includes(s));
    let verified = null;
    let checkError = null;
    if (withCheck) {
      try {
        // The repository is a few MB: read all of it back.
        const check = await run(['check', '--read-data', '--retry-lock', '10m']);
        if (check.code !== 0) throw resticError('check', check);
        verified = await verifyLatestRestore(run, path.join(workDir, 'restore-test'), sent);
      } catch (e) {
        checkError = e.message;
      }
    }
    return { households: sent.length, createdRepository, missing, verified, checkError };
  } finally {
    fs.rmSync(stagingDir, { recursive: true, force: true });
  }
}

// ---- scheduling and alerts (pure, so they can be tested without clocks or restic) ----

/** True when tonight's backup is due: past 03:30 local time, not yet done today, not retried too soon. */
export function isBackupDue(state, now) {
  const todayAt = new Date(now);
  todayAt.setHours(BACKUP_HOUR, BACKUP_MINUTE, 0, 0);
  if (now < todayAt) return false;
  if (state.lastSuccessAt && new Date(state.lastSuccessAt) >= todayAt) return false;
  if (state.lastAttemptAt && now - new Date(state.lastAttemptAt) < RETRY_AFTER_MS) return false;
  return true;
}

export function isCheckDue(state, now) {
  return !state.lastCheckAt || now - new Date(state.lastCheckAt) >= CHECK_EVERY_MS;
}

/** Drops timestamps from the future (the clock jumped once): they would block backups and alerts. */
export function sanitizeState(state, now) {
  const clean = { ...state };
  for (const key of ['firstSeenAt', 'lastAttemptAt', 'lastSuccessAt', 'lastCheckAt', 'alertedAt', 'lastReportAt']) {
    const t = clean[key] ? new Date(clean[key]) : null;
    if (t && (Number.isNaN(t.getTime()) || t - now > RETRY_AFTER_MS)) delete clean[key];
  }
  return clean;
}

/**
 * Which email to send after a tick, if any: 'failed' on the first problem of a streak, 'stale'
 * when no backup has been sent for 48 h (then at most once a day), 'recovered' on the first clean
 * run after an alert. Returns { alert, state } with `alertedAt` updated.
 */
export function nextAlert(state, now, outcome) {
  const next = { ...state };
  if (outcome === 'success') {
    delete next.alertedAt;
    return { alert: state.alertedAt ? 'recovered' : null, state: next };
  }
  if (outcome === 'failure' && !state.alertedAt) {
    next.alertedAt = now.toISOString();
    return { alert: 'failed', state: next };
  }
  const since = new Date(state.lastSuccessAt || state.firstSeenAt || now);
  const stale = now - since >= STALE_AFTER_MS;
  const alertedRecently = state.alertedAt && now - new Date(state.alertedAt) < STALE_REMINDER_MS;
  if (stale && !alertedRecently) {
    next.alertedAt = now.toISOString();
    return { alert: 'stale', state: next };
  }
  return { alert: null, state: next };
}

/**
 * True when the monthly "all good" email is due: the first clean run of each calendar month (and
 * the very first one, which confirms the setup works). Its silence is itself a warning.
 */
export function isReportDue(state, now) {
  if (!state.lastReportAt) return true;
  const last = new Date(state.lastReportAt);
  return last.getFullYear() !== now.getFullYear() || last.getMonth() !== now.getMonth();
}

const utc = (iso) => (iso ? new Date(iso).toISOString().replace('T', ' ').slice(0, 16) + ' UTC' : 'never');

export function alertEmail(kind, { lastSuccessAt, lastError, lastCheckAt, lastHouseholds }) {
  const last = utc(lastSuccessAt);
  if (kind === 'monthly') {
    return {
      subject: 'Baby Tracker: backups are OK',
      text:
        'Monthly check: the nightly backups to Google Drive are working.\n' +
        `Last backup sent: ${last}` +
        (lastHouseholds ? ` (${lastHouseholds} household(s))` : '') +
        `\nLast full check and restore test: ${utc(lastCheckAt)}\n` +
        '\nYou get this email once a month. If one month it does not come, check the add-on log.\n',
    };
  }
  if (kind === 'recovered') {
    return {
      subject: 'Baby Tracker: backups are working again',
      text: `The nightly backup to Google Drive worked again (${last}).\n`,
    };
  }
  if (kind === 'stale') {
    return {
      subject: 'Baby Tracker: no backup for more than 48 hours',
      text:
        `No backup has reached Google Drive since ${last}.\n` +
        (lastError ? `Last error: ${lastError}\n` : '') +
        '\nThe app keeps retrying every hour. See docs/backups.md for what to check.\n',
    };
  }
  return {
    subject: 'Baby Tracker: problem with the nightly backup',
    text:
      `Error: ${lastError}\nLast backup sent: ${last}\n` +
      '\nThe app retries every hour; you will get another email when it works again, or if no backup has been sent for 48 hours.\n',
  };
}

function readState(file) {
  try {
    return JSON.parse(fs.readFileSync(file, 'utf8'));
  } catch {
    return {};
  }
}

function writeState(file, state) {
  fs.writeFileSync(`${file}.tmp`, JSON.stringify(state, null, 2));
  fs.renameSync(`${file}.tmp`, file);
}

/** Turns a run's result into the problem to report, or null when everything went fine. */
function problemOf(result) {
  const problems = [];
  if (result.missing.length) problems.push(`household(s) ${result.missing.join(', ')} could not be opened and were not backed up`);
  if (result.checkError) problems.push(`backup sent, but the weekly check failed: ${result.checkError}`);
  return problems.length ? problems.join('; ') : null;
}

/**
 * Checks every 10 minutes whether a backup is due and runs it; never two at once. Emails the admin
 * on trouble (including a configuration that is set but unusable) and once a month when all is
 * well. Silent when backups are off.
 */
export function startBackupScheduler({
  config,
  getHouseholds,
  listSlugs = () => getHouseholds().map((h) => h.slug),
  householdsDir,
  workDir,
  mailer,
  intervalMs = 10 * 60 * 1000,
  firstDelayMs = 60 * 1000,
  clock = () => new Date(),
}) {
  if (!config.enabled && !config.error) {
    console.log('Backups are off: the backup options are not set.');
    return null;
  }
  if (config.error) console.error(`Backups can't run: ${config.error}.`);
  fs.mkdirSync(workDir, { recursive: true });
  const stateFile = path.join(workDir, 'state.json');
  let running = false;

  const notify = async (alert, state) => {
    if (!alert) return;
    const to = mailer?.config?.adminEmail;
    if (!to) {
      console.warn(`Backup alert "${alert}" not emailed: admin_email or SMTP is not configured.`);
      return;
    }
    try {
      await mailer.send({ to, ...alertEmail(alert, state) });
    } catch (e) {
      console.error(`Could not email the backup alert: ${e.message}`);
    }
  };

  // Loads the state, lets `step` change it, saves it only if it changed, then sends any alert.
  const withState = async (step) => {
    const before = readState(stateFile);
    const now = clock();
    let state = sanitizeState(before, now);
    if (!state.firstSeenAt) state.firstSeenAt = now.toISOString();
    const outcome = await step(state, now, () => writeState(stateFile, state));
    let { alert, state: updated } = nextAlert(state, clock(), outcome);
    if (outcome === 'success' && !alert && isReportDue(updated, clock())) {
      alert = 'monthly';
      updated = { ...updated, lastReportAt: clock().toISOString() };
    }
    if (JSON.stringify(updated) !== JSON.stringify(before)) writeState(stateFile, updated);
    await notify(alert, updated);
  };

  const attempt = async (state, now, save) => {
    if (!isBackupDue(state, now)) return null;
    state.lastAttemptAt = now.toISOString();
    if (config.error) {
      state.lastError = config.error;
      return 'failure';
    }
    save();
    const withCheck = isCheckDue(state, now);
    try {
      const result = await runBackup({
        config,
        households: getHouseholds(),
        expectedSlugs: listSlugs(),
        householdsDir,
        workDir,
        withCheck,
        allowInit: !state.lastSuccessAt,
      });
      state.lastSuccessAt = clock().toISOString();
      state.lastHouseholds = result.households;
      if (withCheck) state.lastCheckAt = state.lastSuccessAt;
      const problem = problemOf(result);
      console.log(
        `Backup sent: ${result.households} household(s)` +
          (result.createdRepository ? ', new backup repository created' : '') +
          (result.verified !== null ? `, check and restore test OK (${result.verified} household(s))` : '') +
          '.'
      );
      if (problem) {
        state.lastError = problem;
        console.error(`Backup problem: ${problem}`);
        return 'failure';
      }
      delete state.lastError;
      return 'success';
    } catch (e) {
      state.lastError = e.message;
      console.error(`Backup failed: ${e.message}`);
      return 'failure';
    }
  };

  const tick = async () => {
    try {
      // A run still going (or stuck) must not stop the "no backup for 48 h" email.
      if (running) return await withState(() => null);
      running = true;
      try {
        await withState(attempt);
      } finally {
        running = false;
      }
    } catch (e) {
      console.error(`Backup scheduler error: ${e.message}`);
    }
  };

  const first = setTimeout(tick, firstDelayMs);
  first.unref();
  const timer = setInterval(tick, intervalMs);
  timer.unref();
  if (config.enabled) {
    console.log(
      `Backups are on: every night after ${BACKUP_HOUR}:${String(BACKUP_MINUTE).padStart(2, '0')} to ${displayRepository(config.repository)}.`
    );
  }
  return { stop: () => (clearTimeout(first), clearInterval(timer)), tick };
}
