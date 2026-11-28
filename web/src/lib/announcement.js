/**
 * The notice set by the administrator (add-on options), shown at the top of every screen until the
 * person closes it. Closing remembers that exact text on this device: a new or changed notice shows
 * again. Storage can be blocked (private mode), so every access is guarded; the notice then simply
 * comes back on the next visit.
 */

export const ANNOUNCEMENT_STORAGE_KEY = 'baby-tracker.announcement-dismissed';

/** The text for this language (the server already fills a missing language with the other one). */
export function announcementText(announcement, locale) {
  if (!announcement) return '';
  return String(announcement[locale] || announcement.fr || announcement.en || '').trim();
}

export function isDismissed(text, storage = globalThis.localStorage) {
  try {
    return Boolean(text) && storage?.getItem(ANNOUNCEMENT_STORAGE_KEY) === text;
  } catch {
    return false;
  }
}

export function dismiss(text, storage = globalThis.localStorage) {
  try {
    storage?.setItem(ANNOUNCEMENT_STORAGE_KEY, text);
  } catch {
    // Only hidden for this visit.
  }
}
