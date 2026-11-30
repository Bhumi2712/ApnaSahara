const test = require('node:test');
const assert = require('node:assert/strict');
const confirmation = require('../confirmation.js');

test('recognizes supported complete positive and negative answers', () => {
  for (const answer of ['haan', 'han', 'yes', 'जी हाँ', 'theek hai', 'haan kar do']) {
    assert.equal(confirmation.classify(answer), 'YES', answer);
  }
  for (const answer of ['nahi', 'nahi chahiye', 'no', 'नहीं']) {
    assert.equal(confirmation.classify(answer), 'NO', answer);
  }
});

test('keeps cancellation distinct from a negative answer', () => {
  assert.equal(confirmation.classify('cancel'), 'CANCEL');
  assert.equal(confirmation.classify('ruko'), 'CANCEL');
  assert.equal(confirmation.classify('no'), 'NO');
});

test('does not accept confirmation-like substrings or unrelated sentences', () => {
  for (const speech of ['WhatsApp', 'Maharaj', 'I said yes yesterday', 'maybe do it', 'I know']) {
    assert.equal(confirmation.classify(speech), 'AMBIGUOUS', speech);
  }
});

test('normalizes punctuation and capitalization without substring matching', () => {
  assert.equal(confirmation.classify('  YES!  '), 'YES');
  assert.equal(confirmation.classify('No, thanks'), 'NO');
});
