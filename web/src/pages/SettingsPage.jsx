import { useState } from 'react';
import { useAuth } from '../lib/AuthContext.jsx';
import { api, errorMessage } from '../api/client.js';
import { t } from '../i18n/index.js';
import { tRich } from '../i18n/rich.jsx';
import { ChildProfileSection } from '../components/ChildProfileSection.jsx';
import { EmailRemindersSection } from '../components/EmailRemindersSection.jsx';
import { FeedingSettingsSection } from '../components/FeedingSettingsSection.jsx';
import { LanguageSection } from '../components/LanguageSection.jsx';
import { PrivacySection } from '../components/PrivacySection.jsx';
import { ThemeSection } from '../components/ThemeSection.jsx';
import { runningScript } from '../lib/updateCheck.js';

export default function SettingsPage() {
  const { user, logout } = useAuth();
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [status, setStatus] = useState(null);
  const [saving, setSaving] = useState(false);
  const [othersStatus, setOthersStatus] = useState(null);
  const [signingOutOthers, setSigningOutOthers] = useState(false);

  async function logoutOthers() {
    setSigningOutOthers(true);
    setOthersStatus(null);
    try {
      const { ended } = await api.logoutOthers();
      setOthersStatus({ ok: true, ended });
    } catch (err) {
      setOthersStatus({ ok: false, error: err });
    } finally {
      setSigningOutOthers(false);
    }
  }

  async function changePassword(e) {
    e.preventDefault();
    setSaving(true);
    setStatus(null);
    try {
      await api.changePassword(currentPassword, newPassword);
      setCurrentPassword('');
      setNewPassword('');
      setStatus({ ok: true });
    } catch (err) {
      setStatus({ ok: false, error: err });
    } finally {
      setSaving(false);
    }
  }

  return (
    <div>
      <h1 className="page-title">{t('settings.title')}</h1>

      <div className="card" style={{ marginBottom: 20 }}>
        {tRich('settings.signedInAs', { name: <strong>{user?.displayName}</strong> })}
      </div>

      <LanguageSection />
      <ThemeSection />

      <ChildProfileSection />

      <FeedingSettingsSection />

      <EmailRemindersSection />

      <h2 className="section-title">{t('settings.password.title')}</h2>
      <div className="card">
        <form onSubmit={changePassword}>
          <div className="field">
            <label htmlFor="current">{t('settings.password.current')}</label>
            <input
              id="current"
              type="password"
              value={currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
              required
              autoComplete="current-password"
            />
          </div>
          <div className="field">
            <label htmlFor="new">{t('settings.password.new')}</label>
            <input
              id="new"
              type="password"
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              required
              minLength={12}
              autoComplete="new-password"
            />
            <p style={{ margin: '8px 0 0', fontSize: '0.85rem', color: 'var(--text-secondary)' }}>
              {t('settings.password.hint')}
            </p>
          </div>
          {status && (
            <p className={status.ok ? 'success-text' : 'error-text'}>{status.ok ? t('settings.password.changed') : errorMessage(status.error)}</p>
          )}
          <button className="btn btn-primary btn-block" disabled={saving}>
            {saving ? t('common.saving') : t('settings.password.submit')}
          </button>
        </form>
      </div>

      <div className="card" style={{ marginTop: 20 }}>
        <p style={{ margin: '0 0 12px', fontSize: '0.85rem', color: 'var(--text-secondary)' }}>
          {t('settings.logOutOthers.hint')}
        </p>
        {othersStatus && (
          <p className={othersStatus.ok ? 'success-text' : 'error-text'}>
            {othersStatus.ok
              ? othersStatus.ended > 0
                ? t('settings.logOutOthers.done', { count: othersStatus.ended })
                : t('settings.logOutOthers.none')
              : errorMessage(othersStatus.error)}
          </p>
        )}
        <button className="btn btn-block" onClick={logoutOthers} disabled={signingOutOthers}>
          {t('settings.logOutOthers')}
        </button>
      </div>

      <PrivacySection />

      <button className="btn btn-block" style={{ marginTop: 4 }} onClick={logout}>
        {t('settings.logOut')}
      </button>

      {/* Which build this device is really running: tells a stale page from a real bug. */}
      <p style={{ marginTop: 16, fontSize: '0.75rem', color: 'var(--text-muted)', textAlign: 'center' }}>
        {t('settings.build', { build: runningScript()?.match(/index-(.+)\.js/)?.[1] ?? 'dev' })}
      </p>
    </div>
  );
}
