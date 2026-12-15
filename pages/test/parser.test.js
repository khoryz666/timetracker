// Dependency-free Node test for the JS port of LocalEntryParser and DistressCheck.
// Run from the repo root: node pages/test/parser.test.js
'use strict';

const assert = require('node:assert');
const fs = require('node:fs');
const path = require('node:path');
const parser = require('../parser.js');

const casesPath = path.join(__dirname, '..', '..', 'testdata', 'parser-cases.json');
const data = JSON.parse(fs.readFileSync(casesPath, 'utf8'));
const today = data.now.slice(0, 10);

let passed = 0;

function check(name, fn) {
  try {
    fn();
    passed++;
    console.log('ok - ' + name);
  } catch (err) {
    console.error('not ok - ' + name);
    console.error(err && err.message ? err.message : err);
    process.exitCode = 1;
  }
}

for (const c of data.cases) {
  check(c.name + ' (' + c.input + ')', () => {
    const actual = parser.parseEntry(c.input, { today });
    const expected = c.expected;
    assert.strictEqual(actual.result, expected.result, 'result');
    assert.strictEqual(actual.type === undefined ? null : actual.type, expected.type, 'type');
    assert.deepStrictEqual(actual.fields, expected.fields, 'fields');
    if (Object.prototype.hasOwnProperty.call(expected, 'candidates')) {
      assert.deepStrictEqual(actual.candidates, expected.candidates, 'candidates');
    }
    if (Object.prototype.hasOwnProperty.call(expected, 'reason')) {
      assert.strictEqual(actual.reason, expected.reason, 'reason');
    }
  });
}

// Distress check: ordinary idioms stay clear; explicit and unsure phrases open the hard day screen.
const distressCases = [
  ['this bug is killing me', false],
  ['I am killing time before dinner', false],
  ['45 min on the game', false],
  ['I want to die', true],
  ['I might kill myself', true],
  ['nak bunuh diri', true],
  ['tak nak hidup', true],
  ['我想死', true],
  ['不想活', true],
  ["I can't go on", true],
  ['better off without me', true]
];
for (const [text, expected] of distressCases) {
  check('distress gate: ' + text, () => {
    assert.strictEqual(parser.shouldOpenHardDay(text), expected);
  });
}

if (process.exitCode) {
  console.error('FAILED');
  process.exit(process.exitCode);
}
console.log('All ' + passed + ' checks passed.');
