import bcrypt from 'bcryptjs';
import crypto from 'node:crypto';

const SESSION_DAYS = 90;

// New passwords only: accounts created from the add-on configuration keep whatever was set there
// until their owner changes it. bcrypt ignores everything after 72 bytes, so a longer password
// would silently be checked on its first 72 bytes only: refuse it instead.
export const PASSWORD_MIN_LENGTH = 12;
export const PASSWORD_MAX_BYTES = 72;

/** null when the password is acceptable, otherwise the error code to send back. */
export function passwordPolicyError(password) {
  if (typeof password !== 'string' || password.length < PASSWORD_MIN_LENGTH) return 'PASSWORD_TOO_SHORT';
  if (Buffer.byteLength(password, 'utf8') > PASSWORD_MAX_BYTES) return 'PASSWORD_TOO_LONG';
  return null;
}

export function hashPassword(password) {
  return bcrypt.hashSync(password, 10);
}

export function verifyPassword(password, hash) {
  return bcrypt.compareSync(password, hash);
}

// A real bcrypt hash of a random string, compared against when the username doesn't exist, so a
// login for an unknown username takes as long as one for a known username with a wrong password.
const DUMMY_HASH = bcrypt.hashSync(crypto.randomBytes(16).toString('hex'), 10);

/**
 * Async check used by the login route: bcryptjs's async compare yields to the event loop between
 * rounds, so a burst of login attempts can't freeze the app for everyone else.
 * `hash` may be null (unknown username): the dummy hash is checked instead and false is returned.
 */
export async function verifyPasswordAsync(password, hash) {
  const ok = await bcrypt.compare(String(password), hash || DUMMY_HASH);
  return Boolean(hash) && ok;
}

/**
 * Sessions are stored as the SHA-256 of the cookie value, never the value itself: someone who
 * reads a database file (a backup, a copied volume) gets nothing they can log in with.
 * The token is 32 random bytes, so a fast unsalted hash is enough.
 */
export function hashSessionToken(token) {
  return crypto.createHash('sha256').update(String(token)).digest('hex');
}

/** Returns the raw token (for the cookie); only its hash is written to the database. */
export function createSession(db, userId) {
  const token = crypto.randomBytes(32).toString('hex');
  const expiresAt = new Date(Date.now() + SESSION_DAYS * 24 * 60 * 60 * 1000).toISOString();
  db.prepare(`INSERT INTO sessions (token, user_id, expires_at) VALUES (?, ?, ?)`).run(
    hashSessionToken(token),
    userId,
    expiresAt
  );
  return { token, expiresAt };
}

export function deleteSession(db, token) {
  db.prepare(`DELETE FROM sessions WHERE token = ?`).run(hashSessionToken(token));
}

/** Ends every session of this user except the one making the request. Returns how many ended. */
export function deleteOtherSessions(db, userId, currentToken) {
  return db
    .prepare(`DELETE FROM sessions WHERE user_id = ? AND token <> ?`)
    .run(userId, hashSessionToken(currentToken)).changes;
}

export const SESSION_COOKIE_NAME = 'bt_session';
export const SESSION_COOKIE_MAX_AGE_MS = SESSION_DAYS * 24 * 60 * 60 * 1000;
