/**
 * ApnaSahara (अपना सहारा) — Senior Voice Assistant Web Demo
 * State Machine: idle -> listening -> processing -> awaiting_confirmation -> executing -> idle
 */

document.addEventListener('DOMContentLoaded', () => {
  // DOM Elements
  const micButton = document.getElementById('micButton');
  const statusPill = document.getElementById('statusPill');
  const statusText = document.getElementById('statusText');
  const textInputForm = document.getElementById('textInputForm');
  const textInput = document.getElementById('textInput');
  const chatHistory = document.getElementById('chatHistory');
  const chatSection = document.getElementById('chatSection');
  const confirmCard = document.getElementById('confirmCard');
  const confirmPrompt = document.getElementById('confirmPrompt');
  const btnConfirmYes = document.getElementById('btnConfirmYes');
  const btnConfirmNo = document.getElementById('btnConfirmNo');
  const btnConfirmCancel = document.getElementById('btnConfirmCancel');
  const remindersList = document.getElementById('remindersList');
  const btnClearReminders = document.getElementById('btnClearReminders');
  const btnNotifPerm = document.getElementById('btnNotifPerm');

  // Quick Action Buttons
  const btnQuickCall = document.getElementById('btnQuickCall');
  const btnQuickMsg = document.getElementById('btnQuickMsg');
  const btnQuickReminder = document.getElementById('btnQuickReminder');
  const btnQuickSos = document.getElementById('btnQuickSos');

  // Configurable Contacts Directory
  let demoContacts = getStoredContacts();

  // State Variables & State Machine
  let appState = 'idle'; // 'idle' | 'listening' | 'processing' | 'awaiting_confirmation' | 'executing'
  let hasProcessedCurrentSpeech = false;
  let accumulatedFinalTranscript = '';
  let pendingProposal = null; // { intent, prompt, recipient, message, title, time, action, missingDetail }
  let recognition = null;

  // Initialize Speech Recognition
  const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
  if (SpeechRecognition) {
    recognition = new SpeechRecognition();
    recognition.continuous = false;
    recognition.interimResults = true;
    recognition.lang = 'hi-IN'; // Hindi / Hinglish locale

    recognition.onstart = () => {
      appState = pendingProposal ? 'awaiting_confirmation' : 'listening';
      hasProcessedCurrentSpeech = false;
      accumulatedFinalTranscript = '';
      const labelText = pendingProposal ? "Bolein 'Haan' ya 'Nahi'..." : "Sun raha hoon... Bolein!";
      setMicState('listening', labelText);
    };

    recognition.onresult = (event) => {
      let interimTranscript = '';

      for (let i = event.resultIndex; i < event.results.length; ++i) {
        if (event.results[i].isFinal) {
          accumulatedFinalTranscript += ' ' + event.results[i][0].transcript;
        } else {
          interimTranscript += event.results[i][0].transcript;
        }
      }

      if (interimTranscript.trim()) {
        statusText.textContent = `"${interimTranscript.trim()}"`;
      }
    };

    recognition.onerror = (event) => {
      console.warn('Speech recognition error event:', event.error);
      if (event.error === 'not-allowed') {
        speakResponse('Microphone permission zaroori hai. Type karke bhi bol sakte hain.');
        setMicState('idle', 'Permission Required');
      } else if (event.error !== 'no-speech') {
        setMicState('idle', 'Mujhse Bolein...');
      }
      appState = 'idle';
    };

    recognition.onend = () => {
      const fullUtterance = accumulatedFinalTranscript.trim();
      accumulatedFinalTranscript = '';

      // Execute command ONLY ONCE upon recognition completion
      if (fullUtterance && !hasProcessedCurrentSpeech) {
        hasProcessedCurrentSpeech = true;
        processUserInput(fullUtterance);
      } else if (appState !== 'processing' && !pendingProposal) {
        appState = 'idle';
        setMicState('idle', 'Mujhse Bolein...');
      }
    };
  }

  // Render Initial UI State
  renderReminders();
  addChatMessage('Namaste! Main aapka ApnaSahara hoon. Mic dabakar ya text likhkar apni baat bolein.', false);

  // Setup Browser Notification Loop
  setupBrowserNotificationLoop();

  // --- Event Listeners ---

  micButton.addEventListener('click', () => {
    if (appState === 'processing' || appState === 'executing') return;
    if (appState === 'listening') {
      stopListening();
    } else {
      startListening();
    }
  });

  textInputForm.addEventListener('submit', (e) => {
    e.preventDefault();
    const query = textInput.value.trim();
    if (query) {
      textInput.value = '';
      processUserInput(query);
    }
  });

  btnConfirmYes.addEventListener('click', () => {
    confirmPendingAction(true);
  });

  btnConfirmNo.addEventListener('click', () => {
    confirmPendingAction(false);
  });

  if (btnConfirmCancel) {
    btnConfirmCancel.addEventListener('click', () => {
      confirmPendingAction(false);
    });
  }

  btnClearReminders.addEventListener('click', () => {
    localStorage.removeItem('apna_sahara_web_reminders');
    renderReminders();
    speakResponse('Sabhi reminders saaf kar diye gaye hain.');
  });

  if (btnNotifPerm) {
    btnNotifPerm.addEventListener('click', () => {
      if ('Notification' in window) {
        Notification.requestPermission().then((perm) => {
          if (perm === 'granted') {
            btnNotifPerm.textContent = '🔔 Notifications Active';
            speakResponse('Desktop notifications active kar diye gaye hain.');
          } else {
            speakResponse('Notification permission deny ho gayi hai.');
          }
        });
      } else {
        speakResponse('Aapke browser mein desktop notifications support nahi hai.');
      }
    });
  }

  // 4 Main Quick Action Buttons
  btnQuickCall.addEventListener('click', () => {
    processUserInput('पापा को कॉल करो');
  });

  btnQuickMsg.addEventListener('click', () => {
    processUserInput('Papa ko WhatsApp par namaste bhejo');
  });

  btnQuickReminder.addEventListener('click', () => {
    processUserInput('रात 10:00 की दवाई का रिमाइंडर लगा दो');
  });

  btnQuickSos.addEventListener('click', () => {
    processUserInput('मदद करो');
  });

  // --- Speech & User Input Flow ---

  function startListening() {
    window.speechSynthesis?.cancel();
    if (appState === 'listening') return; // Prevent duplicate sessions
    appState = 'listening';

    if (recognition) {
      try {
        recognition.start();
      } catch (e) {
        try { recognition.stop(); } catch (_) {}
        setTimeout(() => {
          try { recognition.start(); } catch (_) {}
        }, 200);
      }
    } else {
      setMicState('listening', 'Type karke bolein...');
      textInput.focus();
    }
  }

  function stopListening() {
    if (recognition) {
      try { recognition.stop(); } catch (_) {}
    }
    appState = 'idle';
    setMicState('idle', 'Mujhse Bolein...');
  }

  function processUserInput(rawText) {
    const cleaned = normalizeText(rawText);
    if (!cleaned) return;

    stopListening();
    appState = 'processing';
    setMicState('processing', 'Samajh raha hoon...');
    addChatMessage(rawText, true);

    setTimeout(() => {
      handleIntentClassification(rawText, cleaned);
    }, 400);
  }

  // --- Text Normalization Engine ---

  function normalizeText(text) {
    if (!text) return '';
    return text
      .trim()
      .replace(/[।\?,!\."']/g, ' ') // Strips Hindi & English punctuation
      .replace(/\s+/g, ' ');         // Normalizes whitespace
  }

  // --- Multilingual Intent Classification & Entity Extraction ---

  function handleIntentClassification(rawText, normalizedText) {
    const lower = normalizedText.toLowerCase();

    // 0. Explicit Cancellation check (ONLY when user explicitly cancels/stops)
    const isExplicitCancel = containsKeywords(lower, ['cancel', 'ruko', 'nahi chahiye', 'रद्द', 'रहने दो', 'रद्द करो', 'mat karo', 'mat kar']);
    if (isExplicitCancel && pendingProposal) {
      confirmPendingAction(false);
      return;
    }

    // 1. Check Voice Confirmation state first if waiting for user decision
    if (pendingProposal) {
      if (isPositiveConfirmation(lower)) {
        confirmPendingAction(true);
        return;
      }
      if (isNegativeConfirmation(lower)) {
        confirmPendingAction(false);
        return;
      }

      // Handle multi-turn detail resolution
      if (pendingProposal.missingDetail === 'RECIPIENT') {
        const { recipient } = extractRecipientAndMessage(rawText, normalizedText);
        const resolvedRecipient = recipient || rawText.trim();
        updatePendingProposalWithRecipient(resolvedRecipient);
        return;
      }
      if (pendingProposal.missingDetail === 'MESSAGE') {
        const { message } = extractRecipientAndMessage(rawText, normalizedText);
        const messageBody = message || rawText.trim();
        updatePendingProposalWithMessage(messageBody);
        return;
      }
      if (pendingProposal.missingDetail === 'TIME_AM_PM') {
        if (containsKeywords(lower, ['subah', 'morning', 'सुबह', 'am'])) {
          finalizeReminderTime(pendingProposal.title, `${pendingProposal.rawHour}:00 AM`);
        } else if (containsKeywords(lower, ['shaam', 'evening', 'dopahar', 'raat', 'night', 'शाम', 'दोपहर', 'रात', 'pm'])) {
          finalizeReminderTime(pendingProposal.title, `${pendingProposal.rawHour}:00 PM`);
        } else {
          const askMsg = 'Kripya Subah (AM) ya Shaam (PM) batayein.';
          addChatMessage(askMsg, false);
          speakResponse(askMsg, () => {
            autoStartMicForConfirmation();
          });
        }
        return;
      }
    }

    // 2. Set Reminder Intent (Checked BEFORE WhatsApp & Call so "reminder laga do" never collides)
    const isReminderIntent = containsKeywords(lower, ['reminder', 'dawai', 'dawa', 'yaad', 'medicine', 'doctor', 'appointment', 'goli', 'दवाई', 'दवा', 'याद', 'डॉक्टर', 'रिमाइंडर', 'बजे']);
    if (isReminderIntent) {
      const title = extractReminderTitle(rawText, normalizedText);
      const reminderParsed = parseReminderTime(rawText, normalizedText);

      if (reminderParsed.isAmbiguous) {
        pendingProposal = {
          intent: 'REMINDER',
          missingDetail: 'TIME_AM_PM',
          title: title,
          rawHour: reminderParsed.rawHour
        };
        const askMsg = `${reminderParsed.rawHour} baje Subah (${reminderParsed.rawHour}:00 AM) ya Shaam (${reminderParsed.rawHour}:00 PM)? Kripya Subah ya Shaam batayein.`;
        addChatMessage(askMsg, false);
        speakResponse(askMsg, () => {
          autoStartMicForConfirmation();
        });
        return;
      }

      if (reminderParsed.isTomorrowPromptNeeded) {
        pendingProposal = {
          intent: 'REMINDER',
          missingDetail: 'TOMORROW_CONFIRM',
          title: title,
          timeStr: reminderParsed.timeStr,
          action: () => {
            saveReminder(title, reminderParsed.timeStr);
            const confirmMsg = `"${title}" (${reminderParsed.timeStr}) ka reminder set kar diya gaya hai.`;
            addChatMessage(confirmMsg, false);
            speakResponse(confirmMsg);
          }
        };
        const prompt = `Aaj ${reminderParsed.originalTimeStr} ka samay beet chuka hai. Kya main kal ke liye reminder set kar doon? Haan ya Nahi bolein.`;
        showConfirmation(prompt);
        speakResponse(prompt, () => {
          autoStartMicForConfirmation();
        });
        return;
      }

      finalizeReminderProposal(title, reminderParsed.timeStr);
      return;
    }

    // 3. Open WhatsApp Direct Intent ("WhatsApp kholo", "व्हाट्सएप खोलो")
    if (containsKeywords(lower, ['whatsapp kholo', 'open whatsapp', 'whatsapp open', 'व्हाट्सएप खोलो', 'व्हाट्सऐप खोलो', 'व्हाट्सएप चलाओ']) && !containsKeywords(lower, ['bhejo', 'likho', 'send', 'message', 'msg', 'भेजो', 'लिखो'])) {
      window.open('https://web.whatsapp.com', '_blank');
      const confirmMsg = 'WhatsApp Web khol diya gaya hai.';
      addChatMessage(confirmMsg, false);
      speakResponse(confirmMsg);
      appState = 'idle';
      setMicState('idle', 'WhatsApp Opened');
      return;
    }

    // 4. Honest SOS Intent
    if (containsKeywords(lower, ['madad', 'help', 'emergency', 'sos', 'bachao', 'khatra', 'मदद', 'बचाओ', 'आपातकाल', 'खतरा'])) {
      const resp = 'This is a demo SOS. No real alert, SMS, or location was sent.';
      addChatMessage(resp, false);
      speakResponse('This is a demo SOS. No real alert or location was sent.');
      triggerSosAlert();
      appState = 'idle';
      setMicState('idle', 'Demo SOS Triggered');
      return;
    }

    // 5. WhatsApp Message Intent (handles "पापा को नमस्ते बोल व्हाट्सएप पर", "Mummy ko WhatsApp par hello message bhejo", etc.)
    const isWhatsAppMessage =
      containsKeywords(lower, ['whatsapp', 'व्हाट्सएप', 'व्हाट्सऐप', 'message', 'msg', 'sms', 'bhejo', 'likho', 'namaste', 'बोल', 'नमस्ते', 'मैसेज', 'संदेश', 'भेजो', 'लिखो']) &&
      !containsKeywords(lower, ['kholo', 'open']);

    if (isWhatsAppMessage) {
      const { recipient, message } = extractRecipientAndMessage(rawText, normalizedText);

      // Handle missing recipient
      if (!recipient) {
        pendingProposal = {
          intent: 'WHATSAPP_MESSAGE',
          missingDetail: 'RECIPIENT',
          message: message || 'hello'
        };
        const askMsg = 'Aap kisko WhatsApp message bhejna chahte hain? Contact ka naam batayein.';
        addChatMessage(askMsg, false);
        speakResponse(askMsg, () => {
          autoStartMicForConfirmation();
        });
        return;
      }

      // Handle missing message body
      if (!message) {
        const resolvedContact = resolveContact(recipient);
        pendingProposal = {
          intent: 'WHATSAPP_MESSAGE',
          missingDetail: 'MESSAGE',
          recipientName: recipient,
          resolvedContact: resolvedContact
        };
        const askMsg = `${resolvedContact.name} ko kya message bhejna hai? Kripya message batayein.`;
        addChatMessage(askMsg, false);
        speakResponse(askMsg, () => {
          autoStartMicForConfirmation();
        });
        return;
      }

      // Both Recipient & Message present -> Ask Confirmation & Auto-activate Mic!
      createWhatsAppProposal(recipient, message);
      return;
    }

    // 6. Phone Call Intent (Explicit call verbs only: call, phone, dial, ring, कॉल, फोन, मिलाओ)
    const isCallIntent = containsKeywords(lower, ['call', 'phone', 'dial', 'ring', 'कॉल', 'फोन', 'मिलाओ']);
    if (isCallIntent) {
      const { recipient } = extractRecipientAndMessage(rawText, normalizedText);

      if (!recipient) {
        pendingProposal = {
          intent: 'CALL',
          missingDetail: 'RECIPIENT'
        };
        const askMsg = 'Aap kisko call karna chahte hain? Contact ka naam batayein.';
        addChatMessage(askMsg, false);
        speakResponse(askMsg, () => {
          autoStartMicForConfirmation();
        });
        return;
      }

      createCallProposal(recipient);
      return;
    }

    // 7. General Questions / Date Queries ("आज की तारीख बताओ", "मेरे reminders दिखाओ")
    if (containsKeywords(lower, ['date', 'taarikh', 'aaj', 'समय', 'ताारीख', 'आज']) && containsKeywords(lower, ['batao', 'kya', 'bataiye', 'बताओ'])) {
      const dateStr = new Date().toLocaleDateString('hi-IN', { weekday: 'long', year: 'numeric', month: 'long', day: 'numeric' });
      const resp = `Aaj ki taarikh hai: ${dateStr}`;
      addChatMessage(resp, false);
      speakResponse(resp);
      appState = 'idle';
      setMicState('idle', 'Mujhse Bolein...');
      return;
    }

    if (containsKeywords(lower, ['reminders', 'yaad']) && containsKeywords(lower, ['dikhao', 'batao', 'list', 'दिखाओ'])) {
      const reminders = getSavedReminders();
      const resp = reminders.length > 0
        ? `Aapke ${reminders.length} active reminders hain: ` + reminders.map(r => `${r.title} (${r.time})`).join(', ')
        : 'Abhi koi active reminder nahi hai.';
      addChatMessage(resp, false);
      speakResponse(resp);
      appState = 'idle';
      setMicState('idle', 'Mujhse Bolein...');
      return;
    }

    // 8. Open App / General Intent
    if (containsKeywords(lower, ['kholo', 'open', 'chalao', 'youtube', 'facebook', 'camera', 'खोलो', 'चलाओ', 'यूट्यूब', 'फेसबुक', 'कैमरा'])) {
      let appName = 'YouTube';
      let appUrl = 'https://www.youtube.com';

      if (lower.includes('facebook') || lower.includes('फेसबुक')) {
        appName = 'Facebook';
        appUrl = 'https://www.facebook.com';
      } else if (lower.includes('camera') || lower.includes('कैमरा')) {
        appName = 'Camera';
      }

      window.open(appUrl, '_blank');
      const confirmMsg = `${appName} khol diya gaya hai.`;
      addChatMessage(confirmMsg, false);
      speakResponse(confirmMsg);
      appState = 'idle';
      setMicState('idle', `${appName} Opened`);
      return;
    }

    // Unsupported Command Fallback
    const fallbackMsg = 'Main aapki baat samajh raha hoon. Aap Call karne, WhatsApp message bhejne, ya Reminder lagane ke liye bol sakte hain.';
    addChatMessage(fallbackMsg, false);
    speakResponse(fallbackMsg);
    appState = 'idle';
    setMicState('idle', 'Mujhse Bolein...');
  }

  // --- Multi-Turn Detail & Proposal Helpers ---

  function updatePendingProposalWithRecipient(recipient) {
    if (!pendingProposal) return;
    const intent = pendingProposal.intent;
    const message = pendingProposal.message || 'hello';
    pendingProposal = null;

    if (intent === 'WHATSAPP_MESSAGE') {
      createWhatsAppProposal(recipient, message);
    } else if (intent === 'CALL') {
      createCallProposal(recipient);
    }
  }

  function updatePendingProposalWithMessage(messageBody) {
    if (!pendingProposal) return;
    const recipient = pendingProposal.recipientName || 'मम्मी';
    pendingProposal = null;

    createWhatsAppProposal(recipient, messageBody);
  }

  function finalizeReminderTime(title, timeStr) {
    pendingProposal = null;
    finalizeReminderProposal(title, timeStr);
  }

  function finalizeReminderProposal(title, timeStr) {
    const prompt = `Kya main "${title}" (${timeStr}) ka reminder set kar doon? Haan ya Nahi bolein.`;

    pendingProposal = {
      intent: 'REMINDER',
      title: title,
      time: timeStr,
      action: () => {
        saveReminder(title, timeStr);
        const confirmMsg = `"${title}" (${timeStr}) ka browser reminder set kar diya gaya hai.`;
        addChatMessage(confirmMsg, false);
        speakResponse(confirmMsg);
      }
    };

    showConfirmation(prompt);
    speakResponse(prompt, () => {
      autoStartMicForConfirmation();
    });
  }

  function createWhatsAppProposal(recipient, messageBody) {
    const resolvedContact = resolveContact(recipient);
    console.log(`[ApnaSahara Log] Transcript Recipient: "${recipient}" | Resolved Contact: "${resolvedContact.name}" | Phone: "${resolvedContact.phone}"`);

    const prompt = `Kya aap ${resolvedContact.name} ko WhatsApp par "${messageBody}" bhejna chahte hain? Haan ya Nahi bolein.`;

    pendingProposal = {
      intent: 'WHATSAPP_MESSAGE',
      recipient: resolvedContact.name,
      message: messageBody,
      phone: resolvedContact.phone,
      action: () => {
        appState = 'executing';
        let waUrl = '';
        let confirmMsg = '';

        if (resolvedContact.phone) {
          const encodedMsg = encodeURIComponent(messageBody);
          waUrl = `https://wa.me/${resolvedContact.phone}?text=${encodedMsg}`;
          confirmMsg = `WhatsApp khol diya gaya hai for ${resolvedContact.name} (+${resolvedContact.phone}). Message pre-filled hai. Send button dabayein.`;
          window.open(waUrl, '_blank');
        } else {
          confirmMsg = `${resolvedContact.name} ka phone number saved nahi hai. Please contact number add karein.`;
        }

        addChatMessage(confirmMsg, false);
        speakResponse(confirmMsg);
        appState = 'idle';
      }
    };

    showConfirmation(prompt);
    speakResponse(prompt, () => {
      autoStartMicForConfirmation();
    });
  }

  function createCallProposal(recipient) {
    const resolvedContact = resolveContact(recipient);
    console.log(`[ApnaSahara Log] Call Recipient: "${recipient}" | Resolved Contact: "${resolvedContact.name}" | Phone: "${resolvedContact.phone}"`);

    const prompt = `Kya aap ${resolvedContact.name} ko call karna chahte hain? Haan ya Nahi bolein.`;

    pendingProposal = {
      intent: 'CALL',
      recipient: resolvedContact.name,
      phone: resolvedContact.phone,
      action: () => {
        appState = 'executing';
        let confirmMsg = '';
        if (resolvedContact.phone) {
          window.location.href = `tel:+${resolvedContact.phone}`;
          confirmMsg = `${resolvedContact.name} (+${resolvedContact.phone}) ko call karne ke liye dialer khol diya gaya hai.`;
        } else {
          window.location.href = 'tel:';
          confirmMsg = `${resolvedContact.name} ka phone number saved nahi hai.`;
        }
        addChatMessage(confirmMsg, false);
        speakResponse(confirmMsg);
        appState = 'idle';
      }
    };

    showConfirmation(prompt);
    speakResponse(prompt, () => {
      autoStartMicForConfirmation();
    });
  }

  // --- Automatic Microphone Activation for Confirmation ---

  function autoStartMicForConfirmation() {
    if (pendingProposal && appState !== 'listening') {
      startListening();
    }
  }

  // --- Entity Extraction & Text Parsing Helpers ---

  function containsKeywords(text, keywords) {
    return keywords.some(kw => text.includes(kw));
  }

  function isPositiveConfirmation(text) {
    return containsKeywords(text, [
      'haan', 'ha', 'yes', 'yeah', 'yep', 'ok', 'okay', 'confirm', 'kar do', 'bhej do',
      'हाँ', 'हां', 'ठीक है', 'जी', 'बिल्कुल', 'कर दो', 'भेज दो', 'सही'
    ]);
  }

  function isNegativeConfirmation(text) {
    return containsKeywords(text, [
      'nahi', 'no', 'mat', 'cancel', 'ruko', 'rehne do', 'never',
      'नहीं', 'ना', 'मत', 'रद्द', 'रहने दो', 'रुको'
    ]);
  }

  function extractRecipientAndMessage(rawText, normalizedText) {
    let text = rawText.trim();
    let lower = normalizedText.toLowerCase();

    let recipient = null;
    let message = null;

    // Pattern 1: Match text before "ko" / "को" / "ke liye" / "के लिए"
    // e.g. "Mummy ko WhatsApp par hello message bhejo", "पापा को नमस्ते बोल व्हाट्सएप पर"
    const koMatch = text.match(/(?:^|और|खोलो|and|open)\s*(.+?)\s+(?:ko|को|ke\s+liye|के\s+लिए)\s+(.+)$/iu);
    if (koMatch) {
      recipient = cleanRecipientName(koMatch[1]);
      message = cleanMessageText(koMatch[2]);
    }

    // Pattern 2: Command without "ko" / "को" e.g. "WhatsApp par hello bhejo"
    if (!message && (lower.includes('whatsapp') || lower.includes('message') || lower.includes('bhejo') || lower.includes('भेजो') || lower.includes('बोल'))) {
      message = cleanMessageText(text);
    }

    // Fallback recipient search in saved contacts directory
    if (!recipient) {
      for (const key in demoContacts) {
        if (text.toLowerCase().includes(key.toLowerCase())) {
          recipient = demoContacts[key].name;
          break;
        }
      }
    }

    return { recipient, message };
  }

  function cleanRecipientName(str) {
    if (!str) return null;
    let cleaned = str
      .replace(/मेरा|मेरी|मेरे|व्हाट्सएप|व्हाट्सऐप|खोलो|ओपन|करो|और|मैसेज|संदेश|कॉल|फोन/gi, '')
      .replace(/mera|meri|mere|whatsapp|kholo|open|karo|aur|message|msg|call|phone/gi, '')
      .trim();
    return cleaned.length >= 2 ? cleaned : null;
  }

  function cleanMessageText(str) {
    if (!str) return null;
    let text = str.trim();

    // 1. Check connector words "ki", "that", "saying", "कि"
    const kiMatch = text.match(/(?:\b(?:ki|that|saying|likho|bolna)\b|कि|लिखो)\s+(.+)$/i);
    if (kiMatch) {
      let extracted = cleanMessageBodyText(kiMatch[1]);
      if (extracted) return extracted;
    }

    let cleaned = cleanMessageBodyText(text);
    return cleaned.length >= 1 ? cleaned : null;
  }

  function cleanMessageBodyText(text) {
    if (!text) return '';
    let str = text.trim();

    // Remove leading command words ("whatsapp par", "whatsapp pe", "whatsapp", "message", "मैसेज", etc.)
    str = str.replace(/^(?:whatsapp\s+(?:par|per|mein|pe|me|ka|पर|पे|में|का)?\s*|व्हाट्सएप\s+(?:पर|पे|में|का)?\s*|व्हाट्सऐप\s+(?:पर|पे|में|का)?\s*|message|msg|sms|sandesh|मैसेज|संदेश)\s*/gi, '');

    // Remove trailing command words ("message bhejo", "bhejo", "bhej do", "send karo", "message", "भेजो", "बोल", "बोल दो", etc.)
    str = str.replace(/\s+(?:message|msg|sms|sandesh|मैसेज|संदेश)?\s*(?:bhejo|bhej\s+do|send\s+karo|send\s+kardo|send|karo|kardo|kar\s+do|bolo|bol\s+do|likho|likh\s+do|भेजो|भेज\s+दो|करो|कर\s+दो|लिखो|लिख\s+दो|बोलो|बोल\s+दो|bol|बोल)$/gi, '');

    // Remove leftover trailing "message" or "msg"
    str = str.replace(/\s+(?:message|msg|sms|sandesh|मैसेज|संदेश)$/gi, '');

    // Transliterate Devanagari to Natural Roman Hinglish
    str = transliterateDevanagariToRoman(str);

    return str.trim();
  }

  function transliterateDevanagariToRoman(text) {
    if (!text) return '';
    const map = {
      'अ': 'a', 'आ': 'aa', 'इ': 'i', 'ई': 'ee', 'उ': 'u', 'ऊ': 'oo', 'ऋ': 'ri', 'ए': 'e', 'ऐ': 'ai', 'ओ': 'o', 'औ': 'au', 'अं': 'an', 'अः': 'ah',
      'क': 'k', 'ख': 'kh', 'ग': 'g', 'घ': 'gh', 'ङ': 'ng',
      'च': 'ch', 'छ': 'chh', 'ज': 'j', 'झ': 'jh', 'ञ': 'ny',
      'ट': 't', 'ठ': 'th', 'ड': 'd', 'ढ': 'dh', 'ण': 'n',
      'त': 't', 'थ': 'th', 'द': 'd', 'ध': 'dh', 'न': 'n',
      'प': 'p', 'फ': 'ph', 'ब': 'b', 'भ': 'bh', 'म': 'm',
      'य': 'y', 'र': 'r', 'ल': 'l', 'व': 'v',
      'श': 'sh', 'ष': 'sh', 'स': 's', 'ह': 'h',
      'क्ष': 'ksh', 'त्र': 'tr', 'ज्ञ': 'gy',
      'ा': 'aa', 'ि': 'i', 'ी': 'ee', 'ु': 'u', 'ू': 'oo', 'ृ': 'ri', 'े': 'e', 'ै': 'ai', 'ो': 'o', 'ौ': 'au',
      'ं': 'n', 'ँ': 'n', 'ः': 'h', '्': '',
      '१': '1', '२': '2', '३': '3', '४': '4', '५': '5', '६': '6', '७': '7', '८': '8', '९': '9', '०': '0',
      ' ': ' '
    };

    if (!/[\u0900-\u097F]/.test(text)) return text;

    let result = '';
    for (let i = 0; i < text.length; i++) {
      const ch = text[i];
      if (map[ch] !== undefined) {
        result += map[ch];
      } else {
        result += ch;
      }
    }
    return result.replace(/\s+/g, ' ').trim();
  }

  function parseReminderTime(rawText, normalizedText) {
    const lower = normalizedText.toLowerCase();
    let hour = 8;
    let minute = 0;
    let isPM = false;

    if (lower.includes('raat') || lower.includes('night') || lower.includes('shaam') || lower.includes('evening') || lower.includes('रात') || lower.includes('शाम') || lower.includes('pm')) {
      isPM = true;
    }

    const timeMatch = rawText.match(/(\d{1,2})(?::(\d{2}))?\s*(?:baje|am|pm|बजे)?/i);
    if (timeMatch) {
      hour = parseInt(timeMatch[1], 10);
      if (timeMatch[2]) {
        minute = parseInt(timeMatch[2], 10);
      }
      if (isPM && hour < 12) {
        hour += 12;
      }
    }

    const now = new Date();
    const reminderDate = new Date();
    reminderDate.setHours(hour, minute, 0, 0);

    let isTomorrowPromptNeeded = false;
    if (reminderDate <= now) {
      isTomorrowPromptNeeded = true;
    }

    const originalTimeStr = `${hour % 12 || 12}:${minute < 10 ? '0' + minute : minute} ${hour >= 12 ? 'PM' : 'AM'}`;
    const timeStr = `${hour % 12 || 12}:${minute < 10 ? '0' + minute : minute} ${hour >= 12 ? 'PM' : 'AM'}`;

    return { timeStr, originalTimeStr, hour, minute, isTomorrowPromptNeeded };
  }

  // --- Strict Alias Resolution for "Mumma / मम्मा" (Mother) vs "Mama / मामा" (Uncle) ---

  function resolveContact(recipientName) {
    if (!recipientName) return { name: 'मम्मी / मम्मा (Mummy)', phone: null, isKnown: false };

    const key = recipientName.trim().toLowerCase();

    // Exact Alias Lists
    const mummaAliases = ['mumma', 'mummy', 'mom', 'mamma', 'मम्मा', 'मम्मी', 'मां', 'माँ', 'माताजी'];
    const mamaAliases = ['mama', 'mamaji', 'mamu', 'मामा', 'मामाजी'];
    const papaAliases = ['papa', 'dad', 'daddy', 'पापा', 'पिताजी', 'father'];

    if (mummaAliases.includes(key)) {
      return { name: 'मम्मी / मम्मा (Mummy)', phone: demoContacts['mumma']?.phone || demoContacts['mummy']?.phone || null, isKnown: true };
    }
    if (mamaAliases.includes(key)) {
      return { name: 'मामा (Mama)', phone: demoContacts['mama']?.phone || demoContacts['मामा']?.phone || null, isKnown: true };
    }
    if (papaAliases.includes(key)) {
      return { name: 'पापा (Papa)', phone: demoContacts['papa']?.phone || demoContacts['पापा']?.phone || null, isKnown: true };
    }

    if (demoContacts[key]) {
      return { name: demoContacts[key].name, phone: demoContacts[key].phone, isKnown: true };
    }

    for (const k in demoContacts) {
      if (k.toLowerCase() === key) {
        return { name: demoContacts[k].name, phone: demoContacts[k].phone, isKnown: true };
      }
    }

    return { name: recipientName, phone: null, isKnown: false };
  }

  function extractReminderTitle(rawText, normalizedText) {
    const lower = normalizedText.toLowerCase();
    if (lower.includes('dawai') || lower.includes('dawa') || lower.includes('medicine') || lower.includes('दवाई') || lower.includes('दवा') || lower.includes('गोली')) {
      return 'रात की दवाई (Night Medicine)';
    }
    if (lower.includes('doctor') || lower.includes('appointment') || lower.includes('डॉक्टर') || lower.includes('अपॉइंटमेंट')) {
      return 'Doctor Appointment';
    }
    return 'General Reminder';
  }

  function getStoredContacts() {
    try {
      const data = localStorage.getItem('apna_sahara_web_contacts');
      if (data) {
        const parsed = JSON.parse(data);
        if (!parsed['mummy'] && !parsed['मम्मी'] && !parsed['mumma'] && !parsed['मम्मा']) {
          parsed['mumma'] = { name: 'मम्मी / मम्मा (Mummy)', phone: null };
          parsed['mummy'] = { name: 'मम्मी / मम्मा (Mummy)', phone: null };
        }
        if (!parsed['mama'] && !parsed['मामा']) {
          parsed['mama'] = { name: 'मामा (Mama)', phone: null };
          parsed['मामा'] = { name: 'मामा (Mama)', phone: null };
        }
        if (!parsed['papa'] && !parsed['पापा']) {
          parsed['papa'] = { name: 'पापा (Papa)', phone: null };
          parsed['पापा'] = { name: 'पापा (Papa)', phone: null };
        }
        return parsed;
      }
      return {
        'mumma': { name: 'मम्मी / मम्मा (Mummy)', phone: null },
        'mummy': { name: 'मम्मी / मम्मा (Mummy)', phone: null },
        'mama': { name: 'मामा (Mama)', phone: null },
        'मामा': { name: 'मामा (Mama)', phone: null },
        'papa': { name: 'पापा (Papa)', phone: null },
        'पापा': { name: 'पापा (Papa)', phone: null }
      };
    } catch (e) {
      return {
        'mumma': { name: 'मम्मी / मम्मा (Mummy)', phone: null },
        'mama': { name: 'मामा (Mama)', phone: null },
        'papa': { name: 'पापा (Papa)', phone: null }
      };
    }
  }

  function saveContacts() {
    localStorage.setItem('apna_sahara_web_contacts', JSON.stringify(demoContacts));
  }

  function getSavedReminders() {
    try {
      const data = localStorage.getItem('apna_sahara_web_reminders');
      return data ? JSON.parse(data) : [
        { id: 101, title: 'दवाई की याद (Medicine)', time: '08:00 AM' }
      ];
    } catch (e) {
      return [{ id: 101, title: 'दवाई की याद (Medicine)', time: '08:00 AM' }];
    }
  }

  function deleteReminder(id) {
    let reminders = getSavedReminders();
    reminders = reminders.filter(r => r.id !== id);
    localStorage.setItem('apna_sahara_web_reminders', JSON.stringify(reminders));
    renderReminders();
  }

  function renderReminders() {
    const reminders = getSavedReminders();
    remindersList.innerHTML = '';

    if (reminders.length === 0) {
      remindersList.innerHTML = '<div class="empty-reminders">Abhi koi active reminder nahi hai.</div>';
      return;
    }

    reminders.forEach(item => {
      const div = document.createElement('div');
      div.className = 'reminder-item';
      div.innerHTML = `
        <div>
          <span class="reminder-title">💊 ${escapeHtml(item.title)}</span>
          <br/>
          <span class="reminder-time">⏰ ${escapeHtml(item.time)} <span style="font-size:11px; opacity:0.8;">[💾 Browser Local]</span></span>
        </div>
        <button class="btn-delete-reminder" data-id="${item.id}" title="Delete reminder">🗑️</button>
      `;
      remindersList.appendChild(div);
    });

    document.querySelectorAll('.btn-delete-reminder').forEach(btn => {
      btn.addEventListener('click', (e) => {
        const id = parseInt(e.currentTarget.getAttribute('data-id'), 10);
        if (id) deleteReminder(id);
      });
    });
  }

  function setupBrowserNotificationLoop() {
    setInterval(() => {
      const now = new Date();
      const currentHours = now.getHours();
      const currentMins = now.getMinutes();
      const suffix = currentHours >= 12 ? 'PM' : 'AM';
      const displayHours = currentHours % 12 || 12;
      const formattedHour = displayHours < 10 ? `0${formattedHour}` : `${formattedHour}`;
      const formattedMins = currentMins < 10 ? `0${currentMins}` : `${currentMins}`;
      const timeNowStr = `${formattedHour}:${formattedMins} ${suffix}`;

      const reminders = getSavedReminders();
      reminders.forEach(r => {
        if (r.time === timeNowStr && !r.triggered) {
          r.triggered = true;
          if ('Notification' in window && Notification.permission === 'granted') {
            new Notification(`ApnaSahara Reminder: ${r.title}`, {
              body: `Samay ho gaya hai: ${r.time}`
            });
          }
          speakResponse(`ApnaSahara Reminder: ${r.title}. Samay ho gaya hai.`);
          addChatMessage(`⏰ REMINDER ALARM: ${r.title} (${r.time})`, false);
        }
      });
    }, 25000);
  }

  function addChatMessage(text, isUser) {
    const div = document.createElement('div');
    div.className = `chat-bubble ${isUser ? 'user' : 'assistant'}`;
    const timeStr = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    div.innerHTML = `${escapeHtml(text)} <span class="chat-time">${timeStr}</span>`;
    chatHistory.appendChild(div);
    chatSection.scrollTop = chatSection.scrollHeight;
  }

  function setMicState(state, text) {
    micButton.className = `mic-button ${state}`;
    statusPill.className = `status-pill ${state}`;
    statusText.textContent = text;
  }

  function speakResponse(text, onEndCallback) {
    if ('speechSynthesis' in window) {
      window.speechSynthesis.cancel();
      const utterance = new SpeechSynthesisUtterance(text);
      utterance.lang = 'hi-IN';
      utterance.rate = 0.9;
      if (onEndCallback) {
        utterance.onend = () => {
          onEndCallback();
        };
      }
      window.speechSynthesis.speak(utterance);
    } else if (onEndCallback) {
      setTimeout(onEndCallback, 1500);
    }
  }

  function triggerSosAlert() {
    document.body.style.backgroundColor = '#FEF2F2';
    setTimeout(() => {
      document.body.style.backgroundColor = 'var(--bg-slate)';
    }, 3000);
  }

  function escapeHtml(str) {
    return str.replace(/[&<>"']/g, m => ({
      '&': '&amp;',
      '<': '&lt;',
      '>': '&gt;',
      '"': '&quot;',
      "'": '&#039;'
    })[m]);
  }
});
