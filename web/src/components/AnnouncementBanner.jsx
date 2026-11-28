import { useEffect, useState } from 'react';
import { api } from '../api/client.js';
import { getLocale, t } from '../i18n/index.js';
import { announcementText, dismiss, isDismissed } from '../lib/announcement.js';

/** A slim notice at the top of the screen (planned maintenance...), closable. Shows nothing when there is none. */
export function AnnouncementBanner() {
  const [text, setText] = useState('');

  useEffect(() => {
    let cancelled = false;
    api
      .announcement()
      .then(({ announcement }) => {
        const next = announcementText(announcement, getLocale());
        if (!cancelled && next && !isDismissed(next)) setText(next);
      })
      .catch(() => {}); // a notice is never worth an error on screen
    return () => {
      cancelled = true;
    };
  }, []);

  if (!text) return null;
  return (
    <div className="announcement" role="status">
      <span className="announcement-icon" aria-hidden="true">
        ⚠️
      </span>
      <span className="announcement-text">{text}</span>
      <button
        type="button"
        className="announcement-close"
        aria-label={t('common.close')}
        onClick={() => {
          dismiss(text);
          setText('');
        }}
      >
        ×
      </button>
    </div>
  );
}
