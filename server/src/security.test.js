// Sign-in hardening: password policy, hashed sessions, failed-login throttle, signing other devices
// out, and the browser security headers. Runs the real auth router against real household files
// in a temporary DATA_DIR (households.js reads it at import time, hence the dynamic imports).
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import express from 'express';
import cookieParser from 'cookie-parser';

const DATA_DIR = fs.mkdtempSync(path.join(os.tmpdir(), 'bt-security-'));
process.env.DATA_DIR = DATA_DIR;
process.env.DB_PATH = path.join(DATA_DIR, 'legacy-does-not-exist.db');

const { passwordPolicyError, hashSessionToken, createSession, deleteOtherSessions } = await import('./auth.js');
const households = await import('./households.js');
const { createAuthRouter } = await import('./routes/auth.js');
const { createLoginThrottle, createFailureCounter, clientIp } = await import('./loginThrottle.js');
const { runMigrations, LATEST_VERSION } = await import('./migrations.js');
const { securityHeaders, CONTENT_SECURITY_POLICY } = await import('./securityHeaders.js');

households.provisionHousehold('house-a', [
  { username: 'alice', displayName: 'Alice', password: 'alice-password-1' },
  { username: 'bob', displayName: 'Bob', password: 'bob-password-12' },
]);
const dbA = households.getHouseholdDb('house-a');

async function startApp(t, throttleOptions, passwordChangeThrottle) {
  const app = express();
  app.use(securityHeaders);
  app.use(express.json());
  app.use(cookieParser());
  app.use('/api/auth', createAuthRouter({ throttle: createLoginThrottle(throttleOptions), passwordChangeThrottle }));
  const server = await new Promise((resolve) => {
    const s = app.listen(0, '127.0.0.1', () => resolve(s));
  });
  t.after(() => server.close());
  const base = `http://127.0.0.1:${server.address().port}/api/auth`;
  return async (method, url, { body, cookie, ip } = {}) => {
    const headers = {};
    if (body) headers['Content-Type'] = 'application/json';
    if (cookie) headers.Cookie = `bt_session=${cookie}`;
    if (ip) headers['CF-Connecting-IP'] = ip;
    const res = await fetch(base + url, { method, headers, body: body ? JSON.stringify(body) : undefined });
    const text = await res.text();
    const setCookie = res.headers.get('set-cookie') || '';
    return {
      status: res.status,
      headers: res.headers,
      body: text ? JSON.parse(text) : null,
      cookie: setCookie.match(/bt_session=([^;]+)/)?.[1] ?? null,
    };
  };
}

const login = (call, username, password, ip) => call('POST', '/login', { body: { username, password }, ip });

// ------------------------------------------------------------------ password policy

test('password policy: at least 12 characters, at most 72 bytes', () => {
  assert.equal(passwordPolicyError('short'), 'PASSWORD_TOO_SHORT');
  assert.equal(passwordPolicyError('elevenchars'), 'PASSWORD_TOO_SHORT');
  assert.equal(passwordPolicyError('twelve chars'), null);
  assert.equal(passwordPolicyError('a'.repeat(72)), null);
  assert.equal(passwordPolicyError('a'.repeat(73)), 'PASSWORD_TOO_LONG');
  assert.equal(passwordPolicyError('é'.repeat(37)), 'PASSWORD_TOO_LONG', '74 bytes in UTF-8');
  assert.equal(passwordPolicyError(undefined), 'PASSWORD_TOO_SHORT');
  assert.equal(passwordPolicyError(['an array of 12 chars']), 'PASSWORD_TOO_SHORT');
});

// ------------------------------------------------------------------ sessions are stored hashed

test('the database only ever holds the hash of a session cookie', () => {
  const { token } = createSession(dbA, 1);
  const rows = dbA.prepare(`SELECT token FROM sessions`).all().map((r) => r.token);
  assert.ok(!rows.includes(token));
  assert.ok(rows.includes(hashSessionToken(token)));
  assert.equal(households.findHouseholdBySessionToken(token).result.username, 'alice');
  assert.equal(households.findHouseholdBySessionToken(hashSessionToken(token)), null, 'the stored value is not a usable cookie');
});

test('deleteOtherSessions keeps the current session and other users\' sessions', () => {
  dbA.exec(`DELETE FROM sessions`);
  const mine = createSession(dbA, 1).token;
  createSession(dbA, 1);
  createSession(dbA, 1);
  const bobs = createSession(dbA, 2).token;
  assert.equal(deleteOtherSessions(dbA, 1, mine), 2);
  assert.ok(households.findHouseholdBySessionToken(mine));
  assert.ok(households.findHouseholdBySessionToken(bobs));
});

// ------------------------------------------------------------------ login + throttle

test('login: right password signs in, wrong or unknown gets the same 401, malformed input 400', async (t) => {
  const call = await startApp(t);
  const ok = await login(call, 'alice', 'alice-password-1');
  assert.equal(ok.status, 200);
  assert.ok(ok.cookie);
  assert.equal((await call('GET', '/session', { cookie: ok.cookie })).body.username, 'alice');

  const wrong = await login(call, 'alice', 'nope');
  const unknown = await login(call, 'nobody', 'nope');
  assert.equal(wrong.status, 401);
  assert.deepEqual(unknown.body, wrong.body, 'no hint whether the username exists');

  const objectBody = await call('POST', '/login', { body: { username: { $ne: 1 }, password: 'x' } });
  assert.equal(objectBody.status, 400);
  assert.equal(objectBody.body.code, 'AUTH_MISSING_FIELDS');
});

test('throttle: after N failures from one IP the next try is refused with 429 and Retry-After, even with the right password', async (t) => {
  const call = await startApp(t, { ipMax: 3 });
  for (let i = 0; i < 3; i += 1) assert.equal((await login(call, 'alice', 'bad', '203.0.113.7')).status, 401);
  const blocked = await login(call, 'alice', 'alice-password-1', '203.0.113.7');
  assert.equal(blocked.status, 429);
  assert.equal(blocked.body.code, 'AUTH_RATE_LIMITED');
  assert.ok(Number(blocked.headers.get('retry-after')) > 0);
  // another IP is not affected
  assert.equal((await login(call, 'alice', 'alice-password-1', '198.51.100.9')).status, 200);
});

test('throttle: wrong passwords from other addresses never lock the real owner out', async (t) => {
  const call = await startApp(t, { ipMax: 3 });
  for (let i = 0; i < 30; i += 1) await login(call, 'bob', 'bad', `203.0.113.${i + 1}`);
  assert.equal((await login(call, 'bob', 'bob-password-12', '198.51.100.20')).status, 200);
});

test('throttle: a burst of parallel attempts cannot get past the limit', async (t) => {
  const call = await startApp(t, { ipMax: 3 });
  const results = await Promise.all(Array.from({ length: 10 }, () => login(call, 'alice', 'bad', '192.0.2.44')));
  const statuses = results.map((r) => r.status);
  assert.equal(statuses.filter((s) => s === 401).length, 3);
  assert.equal(statuses.filter((s) => s === 429).length, 7);
});

test('throttle: a successful login does not count as a failure, but does not wipe earlier ones', () => {
  const th = createLoginThrottle({ ipMax: 2 });
  th.recordAttempt('1.2.3.4'); // wrong
  th.recordAttempt('1.2.3.4');
  th.recordSuccess('1.2.3.4'); // right: taken back
  assert.equal(th.retryAfterMs('1.2.3.4'), 0);
  th.recordAttempt('1.2.3.4'); // wrong again: 2 failures now
  assert.ok(th.retryAfterMs('1.2.3.4') > 0);
});

test('throttle: the window expires and sweep forgets old entries', () => {
  const th = createLoginThrottle({ ipMax: 1, ipWindowMs: 1000 });
  th.recordAttempt('1.2.3.4', 0);
  assert.equal(th.retryAfterMs('1.2.3.4', 500), 500);
  assert.equal(th.retryAfterMs('1.2.3.4', 1000), 0);
  th.recordAttempt('5.6.7.8', 0);
  th.sweep(5000);
  assert.equal(th.trackedKeys(), 0);
});

test('failure counter: memory stays bounded under a flood of distinct keys', () => {
  const c = createFailureCounter(3, 60000);
  for (let i = 0; i < 10050; i += 1) c.fail(`k${i}`, 1);
  assert.equal(c.size(), 10000);
});

test('clientIp: the Cloudflare header is only believed from the tunnel connector network', () => {
  const req = (h, addr) => ({ get: (n) => h[n.toLowerCase()], socket: { remoteAddress: addr } });
  const cf = { 'cf-connecting-ip': '203.0.113.7' };
  assert.equal(clientIp(req(cf, '172.30.33.4')), '203.0.113.7', 'Home Assistant add-on network');
  assert.equal(clientIp(req(cf, '::ffff:172.18.0.3')), '203.0.113.7', 'Docker Compose network');
  assert.equal(clientIp(req(cf, '127.0.0.1')), '203.0.113.7');
  assert.equal(clientIp(req(cf, '192.168.0.50')), '192.168.0.50', 'a LAN client cannot pick its address');
  assert.equal(clientIp(req(cf, '172.32.0.1')), '172.32.0.1', 'outside 172.16.0.0/12');
  assert.equal(clientIp(req({ 'cf-connecting-ip': '2001:db8::1' }, '172.30.33.4')), '2001:db8::1');
  assert.equal(clientIp(req({ 'cf-connecting-ip': 'evil value; x' }, '172.30.33.4')), '172.30.33.4');
  assert.equal(clientIp(req({}, '172.30.33.4')), '172.30.33.4');
});

// ------------------------------------------------------------------ password change and sign-out

test('changing the password: policy enforced, other devices signed out, this one kept', async (t) => {
  dbA.exec(`DELETE FROM sessions`);
  const call = await startApp(t);
  const phone = (await login(call, 'alice', 'alice-password-1', '10.0.0.1')).cookie;
  const laptop = (await login(call, 'alice', 'alice-password-1', '10.0.0.2')).cookie;
  const bob = (await login(call, 'bob', 'bob-password-12', '10.0.0.3')).cookie;

  const tooShort = await call('PATCH', '/password', { cookie: laptop, body: { currentPassword: 'alice-password-1', newPassword: 'short' } });
  assert.equal(tooShort.status, 400);
  assert.equal(tooShort.body.code, 'PASSWORD_TOO_SHORT');
  const wrong = await call('PATCH', '/password', { cookie: laptop, body: { currentPassword: 'nope', newPassword: 'a brand new password' } });
  assert.equal(wrong.body.code, 'PASSWORD_WRONG');
  assert.equal((await call('GET', '/session', { cookie: phone })).status, 200, 'failed changes sign nobody out');

  const changed = await call('PATCH', '/password', { cookie: laptop, body: { currentPassword: 'alice-password-1', newPassword: 'a brand new password' } });
  assert.equal(changed.status, 204);
  assert.equal((await call('GET', '/session', { cookie: laptop })).status, 200);
  assert.equal((await call('GET', '/session', { cookie: phone })).status, 401);
  assert.equal((await call('GET', '/session', { cookie: bob })).status, 200);
  assert.equal((await login(call, 'alice', 'a brand new password', '10.0.0.4')).status, 200);
});

test('logout-others ends every other session of this user and says how many', async (t) => {
  dbA.exec(`DELETE FROM sessions`);
  const call = await startApp(t);
  const here = (await login(call, 'bob', 'bob-password-12', '10.0.1.1')).cookie;
  const there = (await login(call, 'bob', 'bob-password-12', '10.0.1.2')).cookie;
  const res = await call('POST', '/logout-others', { cookie: here });
  assert.deepEqual(res.body, { ended: 1 });
  assert.equal((await call('GET', '/session', { cookie: here })).status, 200);
  assert.equal((await call('GET', '/session', { cookie: there })).status, 401);
  assert.equal((await call('POST', '/logout-others')).status, 401, 'needs a session');
});

test('password change: wrong current passwords are limited per account', async (t) => {
  dbA.exec(`DELETE FROM sessions`);
  const call = await startApp(t, undefined, createFailureCounter(2, 60000));
  const bob = (await login(call, 'bob', 'bob-password-12', '10.0.2.1')).cookie;
  const tryWith = (currentPassword) =>
    call('PATCH', '/password', { cookie: bob, body: { currentPassword, newPassword: 'another long password' } });
  assert.equal((await tryWith('wrong-1')).status, 401);
  assert.equal((await tryWith('wrong-2')).status, 401);
  const blocked = await tryWith('bob-password-12');
  assert.equal(blocked.status, 429);
  assert.equal(blocked.body.code, 'PASSWORD_RATE_LIMITED');
});

// ------------------------------------------------------------------ migrations

test('a brand-new household database is stamped with the latest version, so nothing re-runs on it', () => {
  households.provisionHousehold('house-new', [{ username: 'carol', displayName: 'Carol', password: 'carol-password-1' }]);
  const db = households.getHouseholdDb('house-new');
  assert.equal(db.pragma('user_version', { simple: true }), LATEST_VERSION);
  const { token } = createSession(db, 1);
  runMigrations(db); // what a restart does
  assert.equal(households.findHouseholdBySessionToken(token).result.username, 'carol', 'still signed in');
});

test('a failing migration step leaves neither its changes nor its version behind', () => {
  dbA.exec(`DELETE FROM sessions`);
  const { token } = createSession(dbA, 1);
  const stored = hashSessionToken(token);
  // Rewind to a v7 database holding a raw token, then make migration 8 fail half-way.
  dbA.prepare(`UPDATE sessions SET token = ?`).run(token);
  dbA.pragma('user_version = 7');
  dbA.exec(`CREATE TABLE api_tokens (id INTEGER PRIMARY KEY)`);
  dbA.exec(`CREATE TRIGGER boom BEFORE UPDATE ON sessions BEGIN SELECT RAISE(ABORT, 'boom'); END`);
  const realLog = console.log;
  console.log = () => {};
  try {
    assert.throws(() => runMigrations(dbA), /boom/);
  } finally {
    console.log = realLog;
  }
  assert.equal(dbA.pragma('user_version', { simple: true }), 7);
  assert.equal(dbA.prepare(`SELECT token FROM sessions`).get().token, token, 'not half-hashed');
  dbA.exec(`DROP TRIGGER boom`);
  console.log = () => {};
  try {
    runMigrations(dbA);
    runMigrations(dbA); // a second run is a no-op
  } finally {
    console.log = realLog;
  }
  assert.equal(dbA.pragma('user_version', { simple: true }), LATEST_VERSION);
  assert.equal(dbA.prepare(`SELECT token FROM sessions`).get().token, stored, 'hashed exactly once');
  assert.ok(households.findHouseholdBySessionToken(token));
});

// ------------------------------------------------------------------ headers

test('every response carries the security headers', async (t) => {
  const call = await startApp(t);
  const res = await call('GET', '/session');
  assert.equal(res.headers.get('content-security-policy'), CONTENT_SECURITY_POLICY);
  assert.match(CONTENT_SECURITY_POLICY, /script-src 'self'(;|$)/, 'no inline or remote scripts');
  assert.match(CONTENT_SECURITY_POLICY, /frame-ancestors 'none'/);
  assert.equal(res.headers.get('x-content-type-options'), 'nosniff');
  assert.equal(res.headers.get('x-frame-options'), 'DENY');
  assert.match(res.headers.get('strict-transport-security'), /max-age=\d+/);
  assert.equal(res.headers.get('referrer-policy'), 'same-origin');
});
