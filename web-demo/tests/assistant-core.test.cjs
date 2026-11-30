const test = require('node:test');
const assert = require('node:assert/strict');
const core = require('../assistant-core.js');

test('classifies action intent before contact or entity handling', () => {
  assert.equal(core.classifyIntent('Subah 10 baje dawa ka reminder laga do').intent, 'SET_REMINDER');
  assert.equal(core.classifyIntent('Cancel').intent, 'CANCEL_ACTION');
  assert.equal(core.classifyIntent('Reminder hata do').target, 'REMINDER');
  assert.equal(core.classifyIntent('Kaun se reminders lage hue hain?').intent, 'SHOW_REMINDERS');
  assert.equal(core.classifyIntent('Papa ko call karo').intent, 'CALL_CONTACT');
  assert.equal(core.classifyIntent('Papa ko hello message karo').intent, 'WHATSAPP_MESSAGE');
  assert.equal(core.classifyIntent('Mama ko WhatsApp par namaste bhejo').intent, 'WHATSAPP_MESSAGE');
});

test('extracts WhatsApp recipient and message independently', () => {
  assert.equal(core.extractRecipient('Papa ko hello message karo'), 'papa');
  assert.equal(core.extractMessage('Papa ko hello message karo'), 'hello');
  assert.equal(core.extractMessage('Mama ko WhatsApp par namaste bhejo'), 'namaste');
  assert.equal(core.extractMessage('Papa ko WhatsApp message bhejna hai'), '');
});

test('parses reminder time, title, date and Devanagari numerals', () => {
  const now = new Date(2026, 0, 1, 8, 0);
  const morning = core.parseReminder('Subah 10 baje dawa ka reminder laga do', now);
  assert.equal(morning.title, 'dawa');
  assert.equal(new Date(morning.dueAt).getHours(), 10);
  assert.equal(core.parseReminder('Raat 10 baje medicine yaad dilana', now).title, 'medicine');
  const fourPm = core.parseReminder('4 PM ko pani peene ka reminder lagao', now);
  assert.equal(fourPm.title, 'pani peene');
  assert.equal(new Date(fourPm.dueAt).getHours(), 16);
  const tomorrow = core.parseReminder('Kal subah 8 baje appointment yaad dilana', now);
  assert.equal(new Date(tomorrow.dueAt).getDate(), 2);
  const devanagariHour = core.parseReminder('सुबह १० बजे दवा का रिमाइंडर लगा दो', now);
  assert.equal(devanagariHour.title, 'दवा');
  assert.equal(new Date(devanagariHour.dueAt).getHours(), 10);
  const spelledHindiHour = core.parseReminder('शाम पाँच बजे पानी पीना याद दिलाना', now);
  assert.equal(spelledHindiHour.title, 'पानी पीना');
  assert.equal(new Date(spelledHindiHour.dueAt).getHours(), 17);
});

test('clarifies ambiguous or missing reminder details and rejects past dates', () => {
  assert.deepEqual(core.parseReminder('Medicine reminder', new Date(2026, 0, 1, 8)).missing, ['time']);
  assert.deepEqual(core.parseReminder('4 baje pani peene ka reminder lagao', new Date(2026, 0, 1, 8)).missing, ['time-of-day']);
  assert.deepEqual(core.parseReminder('Dawa ka reminder laga do', new Date(2026, 0, 1, 8)).missing, ['time']);
  assert.equal(core.parseReminder('15 December 2025 ko dawa 5 PM reminder', new Date(2026, 0, 1)).error, 'That date and time have already passed.');
});

test('call and WhatsApp handoffs require user-configured phone details', () => {
  const demoContact = { phone: '', internationalPhone: false };
  assert.equal(core.getCallHandoff(demoContact), null);
  assert.equal(core.getWhatsAppHandoff(demoContact, 'Hello'), null);
  assert.equal(core.getCallHandoff({ phone: '919876543210' }), 'tel:919876543210');
  assert.equal(core.getWhatsAppHandoff({ phone: '919876543210', internationalPhone: true }, 'Hello!'), 'https://wa.me/919876543210?text=Hello!');
  assert.equal(core.getWhatsAppHandoff({ phone: '9876543210', internationalPhone: false }, 'Hello'), null);
});
