import express from 'express';
import cookieParser from 'cookie-parser';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import {
  applyMomRoles,
  assertOptionsFile,
  bootstrapAdditionalHouseholds,
  bootstrapFirstHousehold,
  bootstrapListedHouseholds,
} from './bootstrap.js';
import {
  allHouseholdDbs,
  backupWorkDir,
  closeAllHouseholdDbs,
  householdsDir,
  listHouseholdSlugs,
  migrateLegacySingleHouseholdDb,
  purgeExpiredSessionsEverywhere,
  runMigrationsForAllHouseholds,
} from './households.js';
import { runMigrations } from './migrations.js';
import { authRouter } from './routes/auth.js';
import { eventsRouter } from './routes/events.js';
import { growthRouter } from './routes/growth.js';
import { childRouter } from './routes/child.js';
import { milestonesRouter } from './routes/milestones.js';
import { settingsRouter } from './routes/settings.js';
import { notificationsRouter } from './routes/notifications.js';
import { freezerRouter } from './routes/freezer.js';
import { createMailer, readMailConfig } from './mailer.js';
import { startReminderScheduler } from './reminders.js';
import { securityHeaders } from './securityHeaders.js';
import { readBackupConfig, startBackupScheduler } from './backups.js';
import { announcementRouter } from './announcement.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const PORT = process.env.PORT || 8099;

assertOptionsFile();
migrateLegacySingleHouseholdDb();
bootstrapFirstHousehold();
bootstrapAdditionalHouseholds();
bootstrapListedHouseholds();
runMigrationsForAllHouseholds(runMigrations);
applyMomRoles(allHouseholdDbs().map((h) => h.slug));
purgeExpiredSessionsEverywhere();
setInterval(purgeExpiredSessionsEverywhere, 24 * 60 * 60 * 1000).unref();

const mailer = createMailer(readMailConfig());

const app = express();
app.disable('x-powered-by');
app.use(securityHeaders);
app.use(express.json());
app.use(cookieParser());

app.use('/api/auth', authRouter);
app.use('/api/events', eventsRouter);
app.use('/api/growth', growthRouter);
app.use('/api/child', childRouter);
app.use('/api/milestones', milestonesRouter);
app.use('/api/settings', settingsRouter);
app.use('/api/notifications', notificationsRouter(mailer));
app.use('/api/freezer', freezerRouter);
app.use('/api/announcement', announcementRouter());

const webDist = path.join(__dirname, '..', '..', 'web', 'dist');
// Built files carry a content hash in their name, so they can be kept for ever. index.html is the
// one file whose name never changes and that points at the current build: it must be re-checked
// on every visit, or a phone keeps opening yesterday's app after an update.
app.use(
  '/assets',
  express.static(path.join(webDist, 'assets'), {
    immutable: true,
    maxAge: '1y',
    fallthrough: false,
  })
);
app.use(
  express.static(webDist, {
    index: false,
    setHeaders: (res, filePath) => {
      if (filePath.endsWith('.html')) res.setHeader('Cache-Control', 'no-cache');
    },
  })
);
app.get('*', (req, res, next) => {
  if (req.path.startsWith('/api/')) return next();
  res.setHeader('Cache-Control', 'no-cache');
  res.sendFile(path.join(webDist, 'index.html'));
});

const server = app.listen(PORT, () => {
  console.log(`Baby Tracker listening on port ${PORT}`);
  startReminderScheduler({ getHouseholds: allHouseholdDbs, mailer });
  startBackupScheduler({
    config: readBackupConfig(),
    getHouseholds: allHouseholdDbs,
    listSlugs: listHouseholdSlugs,
    householdsDir: householdsDir(),
    workDir: backupWorkDir(),
    mailer,
  });
});

// Node as a container's first process ignores SIGTERM unless it is handled: without this, every stop
// waits for the kill timeout and leaves -wal files behind.
let stopping = false;
function shutDown() {
  if (stopping) return;
  stopping = true;
  const finish = () => {
    closeAllHouseholdDbs();
    console.log('Baby Tracker stopped.');
    process.exit(0);
  };
  server.close(finish);
  server.closeIdleConnections();
  setTimeout(finish, 3000).unref();
}
process.on('SIGTERM', shutDown);
process.on('SIGINT', shutDown);
