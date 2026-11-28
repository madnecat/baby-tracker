import test from 'node:test';
import assert from 'node:assert/strict';
import { announcementText } from './announcement.js';

test('the notice is shown in the person’s language', () => {
  const a = { fr: 'Perturbations possibles ce week-end', en: 'Possible disruption this weekend' };
  assert.equal(announcementText(a, 'fr'), a.fr);
  assert.equal(announcementText(a, 'en'), a.en);
  assert.equal(announcementText(null, 'fr'), '');
  assert.equal(announcementText({ fr: 'Seulement en français', en: '' }, 'en'), 'Seulement en français');
});
