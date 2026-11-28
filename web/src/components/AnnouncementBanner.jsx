import { useEffect, useState } from 'react';
import { api } from '../api/client.js';
import { getLocale } from '../i18n/index.js';
import { announcementText } from '../lib/announcement.js';

/**
 * A slim notice at the top of the screen (planned maintenance...). It can't be closed: it stays
 * until the administrator clears it in the add-on options. Shows nothing when there is none.
 */
export function AnnouncementBanner() {
  const [text, setText] = useState('');

  useEffect(() => {
    let cancelled = false;
    api
      .announcement()
      .then(({ announcement }) => {
        if (!cancelled) setText(announcementText(announcement, getLocale()));
      })
      .catch(() => {}); // a notice is never worth an error on screen
    return () => {
      cancelled = true;
    };
  }, []);

  if (!text) return null;
  return (
    <div className="announcement" role="status">
      <span aria-hidden="true">⚠️</span>
      <span className="announcement-text">{text}</span>
    </div>
  );
}
