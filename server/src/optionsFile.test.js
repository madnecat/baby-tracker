import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { assertOptionsFile } from './bootstrap.js';

test('an OPTIONS_PATH that is missing or invalid stops the start, without quoting its content', () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'options-'));
  const file = path.join(dir, 'options.json');
  try {
    assert.doesNotThrow(() => assertOptionsFile(''));
    assert.throws(() => assertOptionsFile(file), /ENOENT/);
    fs.writeFileSync(file, 'hunter2');
    assert.throws(() => assertOptionsFile(file), (e) => /not valid JSON/.test(e.message) && !e.message.includes('hunter2'));
    fs.writeFileSync(file, '[]');
    assert.throws(() => assertOptionsFile(file), /JSON object/);
    fs.writeFileSync(file, '{"a":1}');
    assert.doesNotThrow(() => assertOptionsFile(file));
  } finally {
    fs.rmSync(dir, { recursive: true });
  }
});
