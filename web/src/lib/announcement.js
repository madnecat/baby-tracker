/**
 * The notice set by the administrator (add-on options), shown at the top of every screen for as
 * long as it is set. People can't close it: the administrator removes it when it no longer applies.
 */

/** The text for this language (the server already fills a missing language with the other one). */
export function announcementText(announcement, locale) {
  if (!announcement) return '';
  return String(announcement[locale] || announcement.fr || announcement.en || '').trim();
}
