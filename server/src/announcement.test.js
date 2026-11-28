import test from 'node:test';
import assert from 'node:assert/strict';
import express from 'express';
import { ANNOUNCEMENT_MAX_LENGTH, announcementRouter, readAnnouncement } from './announcement.js';

test('no announcement unless one is set', () => {
  assert.equal(readAnnouncement({}), null);
  assert.equal(readAnnouncement({ announcement_fr: '   ', announcement_en: '' }), null);
});

test('one language is enough: it is shown to everyone', () => {
  assert.deepEqual(readAnnouncement({ announcement_fr: 'Migration samedi' }), { fr: 'Migration samedi', en: 'Migration samedi' });
  assert.deepEqual(readAnnouncement({ announcement_fr: 'Samedi', announcement_en: 'Saturday' }), { fr: 'Samedi', en: 'Saturday' });
});

test('the text is tidied and kept short', () => {
  const a = readAnnouncement({ announcement_fr: '  Perturbations\n possibles  ', announcement_en: 'x'.repeat(1000) });
  assert.equal(a.fr, 'Perturbations possibles');
  assert.equal(a.en.length, ANNOUNCEMENT_MAX_LENGTH);
});

test('GET /api/announcement is public and never cached', async () => {
  const app = express();
  app.use('/api/announcement', announcementRouter(() => ({ fr: 'Samedi', en: 'Saturday' })));
  const server = app.listen(0);
  try {
    const res = await fetch(`http://127.0.0.1:${server.address().port}/api/announcement`);
    assert.equal(res.status, 200);
    assert.equal(res.headers.get('cache-control'), 'no-cache');
    assert.deepEqual(await res.json(), { announcement: { fr: 'Samedi', en: 'Saturday' } });
  } finally {
    server.close();
  }
});
