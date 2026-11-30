(function (root) {
  const reminderWords = ['reminder', 'reminders', 'remind me', 'yaad dilana', 'yaad dilaana', 'yaad dila', 'yaad rakh', 'alarm', 'alarms', 'रिमाइंडर', 'याद दिलाना', 'अलार्म'];
  const scheduleWords = ['set', 'add', 'create', 'lagao', 'laga do', 'laga dena', 'bana do', 'yaad dilana', 'yaad dilaana', 'remind me', 'याद दिलाना', 'लगा दो', 'लगाओ'];
  const cancelWords = ['cancel', 'cancel it', 'cancel karo', 'stop', 'ruk ja', 'ruk jao', 'ruko', 'band karo', 'chhod do', 'chhodo', 'कैंसिल', 'कैंसल', 'रुक जा', 'रुक जाओ', 'रुको', 'बंद करो', 'छोड़ दो'];
  const showWords = ['show', 'list', 'dikhao', 'batao', 'kitne', 'lage hue', 'what are', 'which', 'दिखाओ', 'बताओ', 'कितने', 'कौन से'];
  const callWords = ['call', 'phone', 'dial', 'ring', 'someone', 'समवन', 'phone lagao', 'फोन लगाओ', 'फोन करो', 'कॉल करो', 'कॉल लगाओ', 'कॉल लगाओ', 'कॉल समवन', 'मिला दो'];
  const messageWords = ['whatsapp', 'व्हाट्सएप', 'व्हाट्सऐप', 'message', 'msg', 'sms', 'sandesh', 'संदेश', 'मैसेज'];
  const sendWords = ['bhejo', 'bhej do', 'bhejna', 'bhejna hai', 'send', 'send karo', 'karo', 'करो', 'भेजो', 'भेज दो', 'भेजना', 'भेजना है', 'लिखो'];
  const numberWords = {
    ek: 1, one: 1, do: 2, two: 2, teen: 3, three: 3, char: 4, chaar: 4, four: 4,
    paanch: 5, panch: 5, five: 5, che: 6, chhe: 6, six: 6, saat: 7, seven: 7,
    aath: 8, eight: 8, nau: 9, nine: 9, das: 10, ten: 10, gyarah: 11, eleven: 11,
    barah: 12, bara: 12, twelve: 12,
    'एक': 1, 'दो': 2, 'तीन': 3, 'चार': 4, 'पांच': 5, 'पाँच': 5,
    'छह': 6, 'छः': 6, 'सात': 7, 'आठ': 8, 'नौ': 9, 'दस': 10,
    'ग्यारह': 11, 'बारह': 12
  };
  const months = {
    january: 0, jan: 0, february: 1, feb: 1, march: 2, mar: 2, april: 3, apr: 3,
    may: 4, june: 5, jun: 5, july: 6, jul: 6, august: 7, aug: 7, september: 8,
    sep: 8, october: 9, oct: 9, november: 10, nov: 10, december: 11, dec: 11,
    'जनवरी': 0, 'फरवरी': 1, 'मार्च': 2, 'अप्रैल': 3, 'मई': 4, 'जून': 5,
    'जुलाई': 6, 'अगस्त': 7, 'सितंबर': 8, 'अक्टूबर': 9, 'नवंबर': 10, 'दिसंबर': 11
  };
  const monthPattern = Object.keys(months).sort((a, b) => b.length - a.length).join('|');

  function normalizeDigits(value) {
    return String(value || '').replace(/[०-९]/g, digit => String(digit.charCodeAt(0) - 0x0966));
  }

  function normalize(value) {
    return normalizeDigits(value).normalize('NFKC').toLowerCase()
      .replace(/[^\p{L}\p{N}\p{M}]+/gu, ' ').replace(/\s+/g, ' ').trim();
  }

  function hasPhrase(text, phrases) {
    const padded = ` ${normalize(text)} `;
    return phrases.some(phrase => padded.includes(` ${normalize(phrase)} `));
  }

  function classifyIntent(text) {
    const value = normalize(text);
    const reminderMentioned = hasPhrase(value, reminderWords) || hasPhrase(value, ['dawa', 'dawai', 'medicine', 'goli', 'दवा', 'दवाई', 'गोली', 'appointment', 'अपॉइंटमेंट']);
    const removal = hasPhrase(value, ['hata do', 'hatao', 'delete', 'remove', 'cancel', 'हटा दो', 'हटाओ', 'मिटा दो']);
    if (reminderMentioned && removal) return { intent: 'CANCEL_ACTION', target: 'REMINDER' };
    if (hasPhrase(value, cancelWords)) return { intent: 'CANCEL_ACTION', target: 'PENDING' };
    if (reminderMentioned && hasPhrase(value, showWords)) return { intent: 'SHOW_REMINDERS' };
    if (reminderMentioned && (hasPhrase(value, scheduleWords) || hasPhrase(value, ['baje', 'am', 'pm', 'बजे']) || hasPhrase(value, reminderWords))) {
      return { intent: 'SET_REMINDER' };
    }

    const saysCall = hasPhrase(value, callWords);
    const saysMessage = hasPhrase(value, messageWords) ||
      (hasPhrase(value, sendWords) && hasPhrase(value, ['ko', 'को']) && hasPhrase(value, ['hello', 'hi', 'namaste', 'नमस्ते', 'हेलो']));
    if (saysMessage && !saysCall) return { intent: 'WHATSAPP_MESSAGE' };
    if (saysCall) return { intent: 'CALL_CONTACT' };
    return { intent: 'UNKNOWN' };
  }

  function extractRecipient(text) {
    const normalized = normalize(text);
    const generic = new Set(['someone', 'somebody', 'समवन', 'किसी को', 'anyone']);
    const koMatch = normalized.match(/^(.+?)\s+(?:ko|को)\s+/u);
    let recipient = koMatch?.[1] || '';
    if (!recipient) {
      const prefixMatch = normalized.match(/^(?:(?:please|mujhe|mere|meri|my)\s+)*(?:call|phone|dial|ring|कॉल|फोन)\s+(.+?)\s*$/u);
      recipient = prefixMatch?.[1] || '';
    }
    recipient = recipient.replace(/\b(?:please|mujhe|mere|meri|my|now|please)\b/gi, '').trim();
    return generic.has(recipient) ? '' : recipient;
  }

  function extractMessage(text) {
    const match = String(text || '').trim().match(/(?:\bko\b|को)\s+(.+)$/iu);
    if (!match) return '';
    let message = match[1];
    message = message.replace(/^(?:(?:whatsapp|व्हाट्सएप|व्हाट्सऐप)\s+(?:par|pe|पर|पे)\s*|(?:whatsapp|व्हाट्सएप|व्हाट्सऐप)\s*)/iu, '');
    message = message.replace(/^(?:bolna|bolo|bol do|boliye|बोलो|बोलना|बोलिए|बोल दो)(?:\s+(?:ki|कि))?\s+/iu, '');
    message = message.replace(/^(?:ki|कि)\s+/iu, '');
    message = message.replace(/\s+(?:(?:message|msg|sms|मैसेज|संदेश)\s+)?(?:bhejo|bhej do|bhejna hai|bhejna|send karo|send|karo|karna|kar do|bolo|bol do|bolna|लिखो|करो|करना|कर दो|भेजो|भेज दो|भेजना है|बोलो|बोलना|बोलिए|बोल दो)$/iu, '');
    message = message.replace(/\s+(?:message|msg|sms|मैसेज|संदेश)$/iu, '');
    // A platform/action phrase without message content must trigger clarification,
    // not become the literal WhatsApp message body.
    if (/^(?:whatsapp|व्हाट्सएप|व्हाट्सऐप|message|msg|sms|मैसेज|संदेश|bhejo|भेजो|karo|करो|करना|बोलो)$/iu.test(message.trim())) return '';
    return message.replace(/^[\s:,-]+|[\s.!?,]+$/gu, '').trim();
  }

  function generateMessage(rawMessage, contactName = '') {
    let message = String(rawMessage || '').normalize('NFKC').trim();
    if (!message) return '';
    const greeting = normalize(message);
    const isBhai = /(?:^|\s)(?:bhai|bhaiya|भाई|भैया)(?:$|\s)/u.test(normalize(contactName));
    if (/^(?:हेलो|हैलो|नमस्ते|नमस्कार|hello|hi)$/iu.test(greeting)) {
      const word = /^(?:hello)$/iu.test(greeting) ? 'Hello' : 'Hi';
      return isBhai ? `${word} bhai!` : `${word}!`;
    }
    const replacements = [
      [/\bmain\b/giu, 'main'], [/मैं/gu, 'main'], [/\bmein\b/giu, 'mein'], [/में/gu, 'mein'],
      [/\bminute\b/giu, 'minute'], [/मिनट/gu, 'minute'], [/\baa?\s*rahi\s*hoon\b/giu, 'aa rahi hoon'],
      [/आ\s*रही\s*हूँ/gu, 'aa rahi hoon'], [/आ\s*रहा\s*हूँ/gu, 'aa raha hoon'],
      [/\bbhaiya\b/giu, 'bhaiya'], [/भैया/gu, 'bhaiya'], [/भाई/gu, 'bhai']
    ];
    replacements.forEach(([pattern, replacement]) => { message = message.replace(pattern, replacement); });
    return message.charAt(0).toLocaleUpperCase() + message.slice(1);
  }

  function detectResponseLanguage(text) {
    const value = String(text || '');
    if (/[\u0900-\u097F]/u.test(value)) return 'hinglish';
    const normalized = normalize(value);
    if (/\b(?:ko|karo|kar|lagao|bhejo|bhej|yaad|dilana|kal|aaj|subah|shaam|raat|mujhe|batao|dikhao|ruko|haan|nahi)\b/u.test(normalized)) return 'hinglish';
    return 'en';
  }

  function mergeReminderClarification(sourceText, answer) {
    const normalized = normalize(answer);
    if (/(?:another date|different date|koi aur date|doosri tareekh|dusri tareekh|दूसरी तारीख|कोई और तारीख)/u.test(normalized)) {
      return { kind: 'ANOTHER_DATE' };
    }
    const meridiem = normalized.match(/^(am|pm)$/u)?.[1];
    if (meridiem) {
      const withMeridiem = String(sourceText).replace(/([0-9०-९]{1,2})(?::[0-9०-९]{1,2})?\s*(?:baje|बजे)/iu, `$1 ${meridiem}`);
      if (withMeridiem !== sourceText) return { kind: 'MERGED', text: withMeridiem };
    }
    if (/^(?:morning|afternoon|evening|subah|dopahar|shaam|raat|सुबह|दोपहर|शाम|रात)$/u.test(normalized)) {
      return { kind: 'MERGED', text: `${answer} ${sourceText}` };
    }
    return { kind: 'MERGED', text: `${sourceText} ${answer}` };
  }

  function parseDate(text, now) {
    const normalized = normalize(text);
    const date = new Date(now.getFullYear(), now.getMonth(), now.getDate());
    if (hasPhrase(normalized, ['kal', 'tomorrow', 'कल'])) {
      date.setDate(date.getDate() + 1);
      return { date, explicit: true };
    }
    if (hasPhrase(normalized, ['aaj', 'today', 'आज'])) return { date, explicit: true };
    const match = normalized.match(new RegExp(`(?:^|\\s)(\\d{1,2})\\s+(${monthPattern})(?:\\s+(\\d{4}))?(?=$|\\s)`, 'u'));
    if (!match) return { date, explicit: false };
    const day = Number(match[1]);
    const month = months[match[2]];
    let year = match[3] ? Number(match[3]) : now.getFullYear();
    let result = new Date(year, month, day);
    if (result.getMonth() !== month || result.getDate() !== day) return { error: 'That calendar date is invalid.' };
    if (!match[3] && result < date) {
      year++;
      result = new Date(year, month, day);
    }
    return { date: result, explicit: true };
  }

  function extractTime(text) {
    const normalized = normalize(text);
    let source = normalized;
    source = source.replace(/(?<![\p{L}\p{N}\p{M}])(एक|दो|तीन|चार|पांच|पाँच|छह|छः|सात|आठ|नौ|दस|ग्यारह|बारह)(?=\s+(?:baje|बजे))(?![\p{L}\p{N}\p{M}])/gu, word => String(numberWords[word]));
    for (const [word, number] of Object.entries(numberWords)) {
      source = source.replace(new RegExp(`\\b${word}\\s+(?=(?:baje|am|pm|o'clock)\\b)`, 'g'), `${number} `);
    }
    source = normalizeDigits(source);
    const parts = '(?:subah|morning|raat|night|shaam|sham|evening|dopahar|afternoon|सुबह|रात|शाम|दोपहर)';
    const prefixMatch = source.match(new RegExp(`(?:^|\\s)(${parts})\\s+(\\d{1,2})(?::(\\d{1,2}))?\\s*(am|pm)?(?:\\s*(?:baje|o'clock|बजे))?(?=$|\\s)`,'u'));
    const explicitMatch = source.match(/(?:^|\s)(\d{1,2})(?::(\d{1,2}))?\s*(am|pm)(?=$|\s)/u);
    const bajeMatch = source.match(/(?:^|\s)(\d{1,2})(?::(\d{1,2}))?\s*(?:baje|o'clock|बजे)(?=$|\s)/u);
    const match = prefixMatch || explicitMatch || bajeMatch;
    if (!match) return null;
    const prefixPart = prefixMatch ? prefixMatch[1] : '';
    let hour = Number(prefixMatch ? prefixMatch[2] : match[1]);
    const minute = Number(prefixMatch ? match[3] || 0 : match[2] || 0);
    const meridiem = (prefixMatch ? match[4] : explicitMatch ? match[3] : '') || '';
    const part = prefixPart.toLowerCase();
    if (!Number.isInteger(hour) || minute > 59) return { error: 'That time is invalid.' };
    if (meridiem) {
      if (hour < 1 || hour > 12) return { error: 'Use an hour from 1 to 12 with AM or PM.' };
      if (meridiem === 'pm' && hour < 12) hour += 12;
      if (meridiem === 'am' && hour === 12) hour = 0;
      return { hour, minute, explicit: true };
    }
    if (hour > 23) return { error: 'That hour is invalid.' };
    if (/raat|night|shaam|sham|evening|रात|शाम/.test(part)) {
      if (hour < 12) hour += 12;
      return { hour, minute, explicit: true };
    }
    if (/subah|morning|सुबह/.test(part)) {
      if (hour === 12) hour = 0;
      return { hour, minute, explicit: true };
    }
    if (/dopahar|afternoon|दोपहर/.test(part)) {
      if (hour < 12) hour += 12;
      return { hour, minute, explicit: true };
    }
    if (hour > 12 || hour === 0) return { hour, minute, explicit: true };
    return { hour, minute, explicit: false };
  }

  function extractTitle(text) {
    let title = normalizeDigits(String(text || '')).normalize('NFKC');
    title = title.replace(/\b\d+\s*(?:minutes?|mins?|minute|min|मिनट)\s*(?:later|baad|बाद)/giu, ' ');
    title = title.replace(/\b\d{1,2}(?::\d{1,2})?\s*(?:am|pm|baje|o'clock|बजे)(?![\p{L}\p{N}\p{M}])/giu, ' ');
    title = title.replace(/(?<![\p{L}\p{N}\p{M}])(?:ek|one|do|two|teen|three|char|chaar|four|paanch|panch|five|che|chhe|six|saat|seven|aath|eight|nau|nine|das|ten|gyarah|eleven|barah|bara|twelve|एक|दो|तीन|चार|पांच|पाँच|छह|छः|सात|आठ|नौ|दस|ग्यारह|बारह)\s+(?:baje|बजे)(?![\p{L}\p{N}\p{M}])/giu, ' ');
    title = title.replace(new RegExp(`\\b\\d{1,2}\\s+(?:${monthPattern})(?:\\s+\\d{4})?(?![\\p{L}\\p{M}])`, 'giu'), ' ');
    const remove = [
      'reminder', 'yaad dilana', 'yaad dilaana', 'yaad dila', 'yaad rakhna', 'remind me',
      'laga do', 'lagao', 'laga dena', 'bana do', 'kar do', 'set', 'add', 'create', 'please', 'aaj', 'kal', 'today', 'tomorrow',
      'subah', 'morning', 'raat', 'night', 'shaam', 'sham', 'evening', 'dopahar', 'afternoon',
      'baje', 'o clock', 'am', 'pm', 'ka', 'ki', 'ko', 'ke liye', 'par', 'pe', 'for', 'at', 'remind me', 'to', 'hata do', 'hatao',
      'रिमाइंडर', 'याद दिलाना', 'याद रखना', 'लगा दो', 'लगाओ', 'आज', 'कल', 'सुबह', 'रात', 'शाम', 'दोपहर', 'बजे', 'का', 'की', 'को', 'के लिए'
    ];
    remove.sort((a, b) => b.length - a.length).forEach(term => {
      const escaped = term.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
      title = title.replace(new RegExp(`(?<![\\p{L}\\p{N}\\p{M}])${escaped}(?![\\p{L}\\p{N}\\p{M}])`, 'giu'), ' ');
    });
    return title.replace(/[.,!?]+/g, ' ').replace(/\s+/g, ' ').trim();
  }

  function parseReminder(text, now = new Date()) {
    const normalized = normalize(text);
    const relative = normalized.match(/(?:^|\s)(\d+)\s*(?:minutes?|mins?|minute|min|मिनट)\s*(?:later|baad|बाद)(?=$|\s)/u);
    if (relative) {
      const title = extractTitle(text);
      if (!title) return { title: '', missing: ['title'], relativeMinutes: Number(relative[1]) };
      const dueAt = new Date(now.getTime() + Number(relative[1]) * 60000);
      return { title, dueAt: dueAt.toISOString(), explicitDate: true, relativeMinutes: Number(relative[1]), missing: [] };
    }
    const dateResult = parseDate(text, now);
    if (dateResult.error) return { error: dateResult.error, missing: [] };
    const timeResult = extractTime(text);
    if (timeResult && timeResult.error) return { error: timeResult.error, missing: [] };
    const title = extractTitle(text);
    const missing = [];
    if (!timeResult) missing.push('time');
    else if (!timeResult.explicit) missing.push('time-of-day');
    if (!title) missing.push('title');
    if (missing.length) return { title, missing, explicitDate: dateResult.explicit };
    const due = new Date(dateResult.date);
    due.setHours(timeResult.hour, timeResult.minute, 0, 0);
    if (due.getTime() <= now.getTime()) {
      if (!dateResult.explicit) return { title, missing: ['date'], reason: 'past-today' };
      return { error: 'That date and time have already passed.', missing: [] };
    }
    return { title, dueAt: due.toISOString(), explicitDate: dateResult.explicit, missing: [] };
  }

  function getCallHandoff(contact) {
    const phone = String(contact?.phone || '').replace(/\D/g, '');
    return phone.length >= 8 && phone.length <= 15 ? `tel:${phone}` : null;
  }

  function getWhatsAppHandoff(contact, message) {
    const phone = String(contact?.phone || '').replace(/\D/g, '');
    if (contact?.internationalPhone !== true || phone.length < 8 || phone.length > 15 || !String(message || '').trim()) return null;
    return `https://wa.me/${phone}?text=${encodeURIComponent(message)}`;
  }

  root.ApnaSaharaAssistantCore = { normalize, classifyIntent, extractRecipient, extractMessage, generateMessage, detectResponseLanguage, mergeReminderClarification, parseReminder, getCallHandoff, getWhatsAppHandoff };
  if (typeof module !== 'undefined' && module.exports) module.exports = root.ApnaSaharaAssistantCore;
})(globalThis);
