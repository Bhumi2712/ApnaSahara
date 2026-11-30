const test = require('node:test');
const assert = require('node:assert/strict');
const matcher = require('../contact-matcher.js');

test('normalizes emoji, punctuation, case, and repeated whitespace', () => {
  assert.equal(matcher.normalize('  ❤️ Maa   Devi!!! 🥰 '), 'maa devi');
  assert.equal(matcher.score('MAA', ['❤️ Maa ❤️']), 1);
  assert.equal(matcher.score('\u0928\u0947\u0939\u093e', ['❤️ \u0928\u0947\u0939\u093e ❤️']), 1);
});

test('Mumma and Mummy are aliases, but Mama remains distinct', () => {
  assert.ok(matcher.score('Mummy', ['👩 Mumma']) > 0.9);
  assert.ok(matcher.score('मम्मी', ['Mumma']) > 0.9);
  assert.equal(matcher.score('Mumma', ['Mama']), 0);
  assert.equal(matcher.score('Mama', ['Mummy']), 0);
});

test('Anya and Aanya produce a close suggestion instead of automatic selection', () => {
  const result = matcher.resolve('Aanya', [{ name: 'Anya', names: ['Anya'], phone: '1111111111' }]);
  assert.equal(result.kind, 'CLOSE');
  assert.equal(result.contact.name, 'Anya');
});

test('ambiguous family aliases require exact saved-name clarification', () => {
  const contacts = [
    { name: 'Mumma', names: ['Mumma'], phone: '1111111111' },
    { name: 'Mummy', names: ['Mummy'], phone: '2222222222' }
  ];
  assert.equal(matcher.resolve('Mumma', contacts).kind, 'AMBIGUOUS');
  const selected = matcher.resolve('Mummy', contacts, true);
  assert.equal(selected.kind, 'EXACT');
  assert.equal(selected.contact.phone, '2222222222');
});

test('missing contact returns no match', () => {
  assert.equal(matcher.resolve('Nana', [{ name: 'Papa', phone: '1111111111' }]).kind, 'NONE');
});

test('different contact records remain ambiguous even when they share one number', () => {
  const result = matcher.resolve('Maa', [
    { recordId: 'entry-a', name: 'Maa', phone: '1111111111' },
    { recordId: 'entry-b', name: 'Maa Devi', phone: '1111111111' }
  ]);
  assert.equal(result.kind, 'AMBIGUOUS');
  assert.equal(result.candidates.length, 2);
});
