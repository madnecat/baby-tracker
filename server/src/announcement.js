import express from 'express';
import { loadOptions } from './bootstrap.js';

// A short notice shown at the top of the app to everyone (for example planned maintenance), set
// in the add-on options in French and in English. Read on every request, so saving the options is
// enough: no rebuild. Public on purpose (the login screen shows it too), so it must never hold
// anything private.

export const ANNOUNCEMENT_MAX_LENGTH = 300;

const clean = (value) => String(value || '').replace(/\s+/g, ' ').trim().slice(0, ANNOUNCEMENT_MAX_LENGTH);

/** { fr, en } with each missing language falling back to the other, or null when there is none. */
export function readAnnouncement(options = loadOptions()) {
  const fr = clean(options.announcement_fr);
  const en = clean(options.announcement_en);
  if (!fr && !en) return null;
  return { fr: fr || en, en: en || fr };
}

export function announcementRouter(read = readAnnouncement) {
  const router = express.Router();
  router.get('/', (req, res) => {
    res.setHeader('Cache-Control', 'no-cache');
    res.json({ announcement: read() });
  });
  return router;
}
