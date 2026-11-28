import { useState } from 'react';
import { t } from '../i18n/index.js';

// How long an inactive household is kept before it is deleted (by hand, by the administrator).
// Shown in the text; change it here if the retention period changes.
export const RETENTION_YEARS = 2;
// Where households write for a copy or the deletion of their data (and other data-protection questions).
export const CONTACT_EMAIL = 'thomas@candelaresi.fr';

const TOPICS = ['why', 'where', 'backups', 'who', 'howLong', 'rights', 'breach'];
const WHAT_ITEMS = ['account', 'child', 'entries', 'email', 'cookie'];

const headingStyle = { margin: '16px 0 4px', fontSize: '0.95rem' };
const textStyle = { margin: 0, fontSize: '0.85rem', color: 'var(--text-secondary)' };

/** Settings box: what data the app keeps, why, where, who sees it, how long, and how to get it deleted. */
export function PrivacySection() {
  const [open, setOpen] = useState(false);

  return (
    <>
      <h2 className="section-title">{t('privacy.title')}</h2>
      <div className="card" style={{ marginBottom: 20 }}>
        <p style={{ margin: '0 0 12px' }}>{t('privacy.summary')}</p>
        <button
          type="button"
          className="chip"
          onClick={() => setOpen((v) => !v)}
          aria-expanded={open}
          aria-controls="privacy-details"
        >
          {open ? t('privacy.hide') : t('privacy.show')}
        </button>

        {open && (
          <div id="privacy-details">
            <h3 style={headingStyle}>{t('privacy.what.title')}</h3>
            <ul style={{ ...textStyle, paddingLeft: 18 }}>
              {WHAT_ITEMS.map((item) => (
                <li key={item} style={{ marginBottom: 4 }}>
                  {t(`privacy.what.${item}`)}
                </li>
              ))}
            </ul>
            {TOPICS.map((topic) => (
              <div key={topic}>
                <h3 style={headingStyle}>{t(`privacy.${topic}.title`)}</h3>
                <p style={textStyle}>{t(`privacy.${topic}.body`, { years: RETENTION_YEARS })}</p>
                {topic === 'rights' && (
                  <p style={{ ...textStyle, marginTop: 4 }}>
                    <a href={`mailto:${CONTACT_EMAIL}`}>{CONTACT_EMAIL}</a>
                  </p>
                )}
              </div>
            ))}
          </div>
        )}
      </div>
    </>
  );
}
