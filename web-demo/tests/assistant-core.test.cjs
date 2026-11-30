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
  assert.equal(core.classifyIntent('भाई को व्हाट्सएप पर हेलो बोलो').intent, 'WHATSAPP_MESSAGE');
  assert.equal(core.classifyIntent('भाई को मैसेज भेजो').intent, 'WHATSAPP_MESSAGE');
  assert.equal(core.classifyIntent('भाई को कॉल लगाओ').intent, 'CALL_CONTACT');
  assert.equal(core.classifyIntent('पापा को फोन करो').intent, 'CALL_CONTACT');
  assert.equal(core.classifyIntent('मम्मी को व्हाट्सएप करो').intent, 'WHATSAPP_MESSAGE');
  assert.equal(core.classifyIntent('कॉल समवन').intent, 'CALL_CONTACT');
  assert.equal(core.classifyIntent('कैंसिल').intent, 'CANCEL_ACTION');
  assert.equal(core.classifyIntent('रुक जाओ').intent, 'CANCEL_ACTION');
});

test('extracts WhatsApp recipient and message independently', () => {
  assert.equal(core.extractRecipient('Papa ko hello message karo'), 'papa');
  assert.equal(core.extractMessage('Papa ko hello message karo'), 'hello');
  assert.equal(core.extractMessage('Mama ko WhatsApp par namaste bhejo'), 'namaste');
  assert.equal(core.extractRecipient('Call Mama'), 'mama');
  assert.equal(core.extractRecipient('कॉल समवन'), '');
  assert.equal(core.extractMessage('भाई को व्हाट्सएप पर हेलो बोलो'), 'हेलो');
  assert.equal(core.extractMessage('भाई को मैसेज भेजो'), '');
  assert.equal(core.extractMessage('मम्मी को व्हाट्सएप करो'), '');
  assert.equal(core.extractMessage('Papa ko WhatsApp message bhejna hai'), '');
  assert.equal(core.extractMessage('Bhai ko WhatsApp pe bolna ki main 10 minute mein aa rahi hoon'), 'main 10 minute mein aa rahi hoon');
  assert.equal(core.generateMessage('हेलो', 'Bhai (Demo)'), 'Hi bhai!');
  assert.equal(core.generateMessage('मैं 10 मिनट में आ रही हूँ', 'Bhai (Demo)'), 'Main 10 minute mein aa rahi hoon');
  assert.equal(core.detectResponseLanguage('भाई को कॉल लगाओ'), 'hinglish');
  assert.equal(core.detectResponseLanguage('Bhai ko call karo'), 'hinglish');
  assert.equal(core.detectResponseLanguage('Call my brother'), 'en');
  assert.equal(core.mergeReminderClarification('4 baje pani peene ka reminder lagao', 'PM').text, '4 pm pani peene ka reminder lagao');
  assert.equal(core.parseReminder(core.mergeReminderClarification('४ बजे पानी पीने का reminder लगाओ', 'PM').text, new Date(2026, 0, 1, 8)).missing.length, 0);
  assert.equal(core.mergeReminderClarification('4 baje pani peene ka reminder lagao', 'another date').kind, 'ANOTHER_DATE');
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
  const tomorrowEnglish = core.parseReminder('Tomorrow at 10 AM remind me to take medicine', now);
  assert.equal(new Date(tomorrowEnglish.dueAt).getDate(), 2);
  assert.equal(new Date(tomorrowEnglish.dueAt).getHours(), 10);
  assert.equal(tomorrowEnglish.title, 'take medicine');
  const setEnglish = core.parseReminder('Set reminder for tomorrow at 10 AM to take medicine', now);
  assert.equal(setEnglish.title, 'take medicine');
  const hindiDate = core.parseReminder('15 दिसंबर को 5 PM appointment याद दिलाना', now);
  assert.equal(new Date(hindiDate.dueAt).getDate(), 15);
  assert.equal(new Date(hindiDate.dueAt).getMonth(), 11);
  assert.equal(hindiDate.title, 'appointment');
  const relative = core.parseReminder('10 minutes later remind me to drink water', now);
  assert.equal(new Date(relative.dueAt).getTime() - now.getTime(), 10 * 60000);
  assert.equal(relative.title, 'drink water');
  const relativeHindi = core.parseReminder('10 मिनट बाद पानी पीना याद दिलाना', now);
  assert.equal(new Date(relativeHindi.dueAt).getTime() - now.getTime(), 10 * 60000);
  assert.equal(relativeHindi.title, 'पानी पीना');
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
