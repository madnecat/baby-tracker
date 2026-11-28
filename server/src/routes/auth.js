import { Router } from 'express';
import {
  verifyPasswordAsync,
  hashPassword,
  createSession,
  deleteSession,
  deleteOtherSessions,
  passwordPolicyError,
  PASSWORD_MIN_LENGTH,
  PASSWORD_MAX_BYTES,
  SESSION_COOKIE_NAME,
  SESSION_COOKIE_MAX_AGE_MS,
} from '../auth.js';
import { findHouseholdByUsername } from '../households.js';
import { requireAuth } from '../middleware/requireAuth.js';
import {
  clientIp,
  createFailureCounter,
  createLoginThrottle,
  PASSWORD_CHANGE_MAX_FAILURES,
  PASSWORD_CHANGE_WINDOW_MS,
} from '../loginThrottle.js';

const PASSWORD_POLICY_MESSAGES = {
  PASSWORD_TOO_SHORT: `The new password must be at least ${PASSWORD_MIN_LENGTH} characters long.`,
  PASSWORD_TOO_LONG: `The new password is too long (${PASSWORD_MAX_BYTES} bytes at most).`,
};

export function createAuthRouter({
  throttle = createLoginThrottle(),
  passwordChangeThrottle = createFailureCounter(PASSWORD_CHANGE_MAX_FAILURES, PASSWORD_CHANGE_WINDOW_MS),
} = {}) {
  const authRouter = Router();
  const sweeper = setInterval(() => {
    throttle.sweep();
    passwordChangeThrottle.sweep();
  }, 10 * 60 * 1000);
  sweeper.unref?.();

  authRouter.post('/login', async (req, res, next) => {
    try {
      const { username, password } = req.body || {};
      if (!username || !password || typeof username !== 'string' || typeof password !== 'string') {
        return res.status(400).json({ error: 'username and password are required', code: 'AUTH_MISSING_FIELDS' });
      }

      const ip = clientIp(req);
      const waitMs = throttle.retryAfterMs(ip);
      if (waitMs > 0) {
        res.setHeader('Retry-After', String(Math.ceil(waitMs / 1000)));
        return res
          .status(429)
          .json({ error: 'Too many failed sign-in attempts. Try again later.', code: 'AUTH_RATE_LIMITED' });
      }
      // Counted as a failure up front, before the (async) password check, so a burst of parallel
      // requests can't all get past the limit; a correct password takes it back below.
      throttle.recordAttempt(ip);

      const found = findHouseholdByUsername(username);
      // Unknown usernames are checked against a dummy hash, so they take as long as a wrong password.
      const ok = await verifyPasswordAsync(password, found?.result.password_hash ?? null);
      if (!ok) {
        console.warn(`Failed sign-in from ${ip}`);
        return res.status(401).json({ error: 'Invalid username or password', code: 'AUTH_INVALID_CREDENTIALS' });
      }
      throttle.recordSuccess(ip);

      const { token } = createSession(found.db, found.result.id);
      res.cookie(SESSION_COOKIE_NAME, token, {
        httpOnly: true,
        secure: true,
        sameSite: 'lax',
        maxAge: SESSION_COOKIE_MAX_AGE_MS,
      });
      res.json({
        id: found.result.id,
        username: found.result.username,
        displayName: found.result.display_name,
        language: found.result.language ?? null,
        theme: found.result.theme ?? null,
      });
    } catch (e) {
      next(e);
    }
  });

authRouter.post('/logout', requireAuth, (req, res) => {
    deleteSession(req.db, req.sessionToken);
    res.clearCookie(SESSION_COOKIE_NAME);
    res.status(204).end();
  });

  authRouter.get('/session', requireAuth, (req, res) => {
    res.json(req.user);
  });

  // The person's app language (en | fr). It is stored on their account so every device and their
  // reminder emails follow it.
  authRouter.patch('/language', requireAuth, (req, res) => {
    const { language } = req.body || {};
    if (language !== 'en' && language !== 'fr') {
      return res.status(400).json({ error: 'language must be "en" or "fr".', code: 'LANGUAGE_INVALID' });
    }
    req.db.prepare(`UPDATE users SET language = ? WHERE id = ?`).run(language, req.user.id);
    res.json({ language });
  });

  // The person's colour theme: "light", "dark", or null to follow each device's own setting.
  // Stored on the account so it follows them to every device, like the language.
  authRouter.patch('/theme', requireAuth, (req, res) => {
    const { theme } = req.body || {};
    if (theme !== 'light' && theme !== 'dark' && theme !== null) {
      return res.status(400).json({ error: 'theme must be "light", "dark" or null.', code: 'THEME_INVALID' });
    }
    req.db.prepare(`UPDATE users SET theme = ? WHERE id = ?`).run(theme, req.user.id);
    res.json({ theme });
  });

  authRouter.patch('/password', requireAuth, async (req, res, next) => {
    try {
      const { currentPassword, newPassword } = req.body || {};
      if (!currentPassword || !newPassword || typeof currentPassword !== 'string' || typeof newPassword !== 'string') {
        return res.status(400).json({ error: 'currentPassword and newPassword are required', code: 'PASSWORD_FIELDS_REQUIRED' });
      }
      const policyError = passwordPolicyError(newPassword);
      if (policyError) {
        return res.status(400).json({ error: PASSWORD_POLICY_MESSAGES[policyError], code: policyError });
      }
      const key = `${req.householdSlug}:${req.user.id}`;
      const waitMs = passwordChangeThrottle.retryAfterMs(key);
      if (waitMs > 0) {
        res.setHeader('Retry-After', String(Math.ceil(waitMs / 1000)));
        return res
          .status(429)
          .json({ error: 'Too many wrong current passwords. Try again later.', code: 'PASSWORD_RATE_LIMITED' });
      }
      passwordChangeThrottle.fail(key);
      const user = req.db.prepare(`SELECT * FROM users WHERE id = ?`).get(req.user.id);
      if (!(await verifyPasswordAsync(currentPassword, user.password_hash))) {
        return res.status(401).json({ error: 'Current password is incorrect', code: 'PASSWORD_WRONG' });
      }
      passwordChangeThrottle.undoOne(key);
      req.db
        .prepare(`UPDATE users SET password_hash = ? WHERE id = ?`)
        .run(hashPassword(newPassword), req.user.id);
      // A new password should lock out whoever might know the old one: every other device signs out.
      deleteOtherSessions(req.db, req.user.id, req.sessionToken);
      res.status(204).end();
    } catch (e) {
      next(e);
    }
  });

  // "Sign out everywhere else": ends every session of this user except this one (lost phone, a
  // shared computer...). Returns how many were ended.
  authRouter.post('/logout-others', requireAuth, (req, res) => {
    const ended = deleteOtherSessions(req.db, req.user.id, req.sessionToken);
    res.json({ ended });
  });

  return authRouter;
}

export const authRouter = createAuthRouter();
