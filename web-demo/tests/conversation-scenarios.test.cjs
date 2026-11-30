const test = require('node:test');
const assert = require('node:assert/strict');
const core = require('../assistant-core.js');
const matcher = require('../contact-matcher.js');
const confirmation = require('../confirmation.js');
const { createContactDirectory } = require('../contact-store.js');

function demoContacts() {
  const values = new Map();
  const storage = {
    getItem: key => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, String(value))
  };
  return Object.values(createContactDirectory(storage).load()).map(contact => ({
    ...contact,
    names: [contact.name, ...(contact.aliases || [])]
  }));
}

test('TEST A: Hindi WhatsApp greeting resolves Bhai and prepares Hinglish text without sending', () => {
  const command = 'भाई को व्हाट्सएप पर हेलो बोलो';
  assert.equal(core.classifyIntent(command).intent, 'WHATSAPP_MESSAGE');
  const contact = matcher.resolve(core.extractRecipient(command), demoContacts()).contact;
  const message = core.generateMessage(core.extractMessage(command), contact.name);
  assert.equal(contact.id, 'demo-bhai');
  assert.equal(message, 'Hi bhai!');
  assert.equal(core.getWhatsAppHandoff(contact, message), null);
});

test('TEST B: Papa resolves, but an unconfigured demo number cannot open a real dialer', () => {
  const command = 'पापा को कॉल लगाओ';
  assert.equal(core.classifyIntent(command).intent, 'CALL_CONTACT');
  const contact = matcher.resolve(core.extractRecipient(command), demoContacts()).contact;
  assert.equal(contact.id, 'demo-papa');
  assert.equal(core.getCallHandoff(contact), null);
});

test('TEST C and G: Hindi and mixed reminder commands resolve to tomorrow at 10 AM', () => {
  const now = new Date(2026, 0, 1, 8);
  const hindi = 'कल सुबह 10 बजे दवाई का रिमाइंडर लगाओ';
  assert.equal(core.classifyIntent(hindi).intent, 'SET_REMINDER');
  const parsedHindi = core.parseReminder(hindi, now);
  assert.deepEqual(parsedHindi.missing, []);
  assert.equal(parsedHindi.title, 'दवाई');
  assert.equal(new Date(parsedHindi.dueAt).getDate(), 2);
  assert.equal(new Date(parsedHindi.dueAt).getHours(), 10);

  const mixed = 'कल सुबह 10 बजे reminder laga do';
  assert.equal(core.classifyIntent(mixed).intent, 'SET_REMINDER');
  assert.deepEqual(core.parseReminder(mixed, now).missing, ['title']);
});

test('TEST D: Roman Hinglish message meaning is preserved and phrasing cleaned', () => {
  const command = 'Bhai ko WhatsApp pe bolna ki main 10 minute mein aa rahi hoon';
  assert.equal(core.classifyIntent(command).intent, 'WHATSAPP_MESSAGE');
  assert.equal(core.generateMessage(core.extractMessage(command), 'Bhai (Demo)'), 'Main 10 minute mein aa rahi hoon');
});

test('TEST E: Hindi stop phrase is classified as cancellation, not a contact', () => {
  assert.equal(core.classifyIntent('रुक जाओ').intent, 'CANCEL_ACTION');
  assert.equal(confirmation.classify('रुक जाओ'), 'CANCEL');
});

test('TEST F: Mummy resolves to Mumma, while Mama remains a separate contact', () => {
  const contacts = demoContacts();
  assert.equal(matcher.resolve('मम्मी', contacts).contact.id, 'demo-mumma');
  assert.equal(matcher.resolve('मामा', contacts).contact.id, 'demo-mama');
  assert.notEqual(matcher.resolve('मम्मी', contacts).contact.id, matcher.resolve('मामा', contacts).contact.id);
});
