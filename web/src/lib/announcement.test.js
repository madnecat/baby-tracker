import test from 'node:test';
import assert from 'node:assert/strict';
import { ANNOUNCEMENT_STORAGE_KEY, announcementText, dismiss, isDismissed } from './announcement.js';

function memoryStorage() {
  const data = new Map();
  return { getItem: (k) => (data.has(k) ? data.get(k) : null), setItem: (k, v) => data.set(k, String(v)) };
}

test('the notice is shown in the person’s language', () => {
  const a = { fr: 'Perturbations possibles ce week-end', en: 'Possible disruption this weekend' };
  assert.equal(announcementText(a, 'fr'), a.fr);
  assert.equal(announcementText(a, 'en'), a.en);
  assert.equal(announcementText(null, 'fr'), '');
  assert.equal(announcementText({ fr: 'Seulement en français', en: '' }, 'en'), 'Seulement en français');
});

test('closing hides that exact notice on this device; a new one shows again', () => {
  const storage = memoryStorage();
  assert.equal(isDismissed('Migration samedi', storage), false);
  dismiss('Migration samedi', storage);
  assert.equal(isDismissed('Migration samedi', storage), true);
  assert.equal(isDismissed('Migration samedi et dimanche', storage), false);
  assert.equal(storage.getItem(ANNOUNCEMENT_STORAGE_KEY), 'Migration samedi');
});

test('blocked storage never breaks the app', () => {
  const blocked = { getItem: () => { throw new Error('blocked'); }, setItem: () => { throw new Error('blocked'); } };
  assert.equal(isDismissed('x', blocked), false);
  assert.doesNotThrow(() => dismiss('x', blocked));
});
