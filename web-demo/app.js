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
  const languageSelect = document.getElementById('languageSelect');
  const stopVoiceButton = document.getElementById('stopVoiceButton');
  const contactsCard = document.getElementById('contactsCard');
  const contactsList = document.getElementById('contactsList');
  const contactCount = document.getElementById('contactCount');
  const addContactForm = document.getElementById('addContactForm');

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
  let voiceSessionActive = false;
  let recognitionRetryCount = 0;
  let recognitionRestartTimer = null;
  let speechGeneration = 0;
  let selectedLanguage = localStorage.getItem('apna_sahara_web_language') || 'hi';
  const languageLocales = { hi: 'hi-IN', en: 'en-IN', 'hi-en': 'hi-IN', pa: 'pa-IN', bn: 'bn-IN', mr: 'mr-IN', gu: 'gu-IN', ta: 'ta-IN', te: 'te-IN', kn: 'kn-IN', ml: 'ml-IN', or: 'or-IN', as: 'as-IN', ur: 'ur-IN' };
  languageSelect.value = languageLocales[selectedLanguage] ? selectedLanguage : 'hi';
  selectedLanguage = languageSelect.value;

  // Initialize Speech Recognition
  const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
  if (SpeechRecognition) {
    recognition = new SpeechRecognition();
    recognition.continuous = false;
    recognition.interimResults = true;
    recognition.lang = languageLocales[selectedLanguage];

    recognition.onstart = () => {
      appState = pendingProposal ? 'awaiting_confirmation' : 'listening';
      hasProcessedCurrentSpeech = false;
      accumulatedFinalTranscript = '';
      const labelText = pendingProposal ? "Say Yes, No, or the contact name..." : "Listening... say Stop to end";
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
        voiceSessionActive = false;
        setMicState('idle', 'Permission Required');
      } else if (event.error !== 'no-speech' && event.error !== 'aborted') {
        voiceSessionActive = false;
        setMicState('idle', `Speech unavailable (${event.error}). Use text input.`);
      }
      if (event.error !== 'no-speech' && event.error !== 'aborted') appState = 'idle';
    };

    recognition.onend = () => {
      const fullUtterance = accumulatedFinalTranscript.trim();
      accumulatedFinalTranscript = '';

      // Execute command ONLY ONCE upon recognition completion
      if (fullUtterance && !hasProcessedCurrentSpeech) {
        hasProcessedCurrentSpeech = true;
        recognitionRetryCount = 0;
        processUserInput(fullUtterance);
      } else if (voiceSessionActive && appState !== 'processing' && appState !== 'executing') {
        appState = 'idle';
        if (recognitionRetryCount < 2) {
          recognitionRetryCount++;
          scheduleRecognitionRestart(500);
        } else {
          voiceSessionActive = false;
          appState = 'idle';
          setMicState('idle', 'No speech heard. Tap mic to try again.');
        }
      } else if (appState !== 'processing' && appState !== 'executing' && !voiceSessionActive) {
        appState = 'idle';
        setMicState('idle', 'Mujhse Bolein...');
      }
    };
  }

  // Render Initial UI State
  renderReminders();
  renderContacts();
  languageSelect.addEventListener('change', () => {
    selectedLanguage = languageSelect.value;
    localStorage.setItem('apna_sahara_web_language', selectedLanguage);
    if (recognition) {
      recognition.lang = languageLocales[selectedLanguage] || 'hi-IN';
      if (appState === 'listening') {
        try { recognition.stop(); } catch (_) {}
      }
    }
    addChatMessage(`Speech language selected: ${languageSelect.options[languageSelect.selectedIndex].text}`, false);
  });
  addChatMessage('Namaste! Main aapka ApnaSahara hoon. Mic dabakar ya text likhkar apni baat bolein.', false);

  // Setup Browser Notification Loop
  setupBrowserNotificationLoop();

  // --- Event Listeners ---

  micButton.addEventListener('click', () => {
    if (appState === 'processing' || appState === 'executing') return;
    if (voiceSessionActive) {
      stopListening();
    } else {
      voiceSessionActive = true;
      recognitionRetryCount = 0;
      startListening();
    }
  });

  stopVoiceButton.addEventListener('click', stopListening);

  document.getElementById('btnToggleContacts').addEventListener('click', () => contactsCard.classList.toggle('hidden'));
  document.getElementById('btnCloseContacts').addEventListener('click', () => contactsCard.classList.add('hidden'));
  addContactForm.addEventListener('submit', event => {
    event.preventDefault();
    const name = document.getElementById('inputContactName').value.trim();
    const phone = document.getElementById('inputContactPhone').value.replace(/\D/g, '');
    if (!name || phone.length < 8 || phone.length > 15) {
      window.alert('Enter a contact name and a phone number with 8 to 15 digits.');
      return;
    }
    if (allDemoContacts().some(contact => normalizeContactName(contact.name) === normalizeContactName(name) || contact.phone === phone)) {
      window.alert('This contact name or number is already saved. Edit the existing demo contact first.');
      return;
    }
    demoContacts[name] = { name, phone };
    saveContacts();
    addContactForm.reset();
    renderContacts();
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
      confirmPendingAction(false, true);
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
    if (appState === 'listening') return;
    window.speechSynthesis?.cancel();
    appState = 'listening';

    if (recognition) {
      try {
        recognition.lang = languageLocales[selectedLanguage] || 'hi-IN';
        recognition.start();
      } catch (_) {
        appState = 'idle';
        voiceSessionActive = false;
        setMicState('idle', 'Speech service is busy. Use text input or tap mic again.');
      }
    } else {
      voiceSessionActive = false;
      setMicState('listening', 'Type karke bolein...');
      textInput.focus();
    }
  }

  function stopListening() {
    voiceSessionActive = false;
    recognitionRetryCount = 0;
    speechGeneration++;
    clearTimeout(recognitionRestartTimer);
    window.speechSynthesis?.cancel();
    if (recognition) {
      try { recognition.abort(); } catch (_) {}
    }
    appState = 'idle';
    setMicState('idle', 'Mujhse Bolein...');
  }

  function pauseRecognition() {
    if (recognition && appState === 'listening') {
      try { recognition.stop(); } catch (_) {}
    }
  }

  function scheduleRecognitionRestart(delay) {
    clearTimeout(recognitionRestartTimer);
    recognitionRestartTimer = setTimeout(() => {
      if (voiceSessionActive && appState !== 'processing' && appState !== 'executing') startListening();
    }, delay);
  }

  function processUserInput(rawText) {
    const cleaned = normalizeText(rawText);
    if (!cleaned) return;

    pauseRecognition();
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
    return text.normalize('NFKC').trim().replace(/[\p{P}\p{S}]+/gu, ' ').replace(/\s+/g, ' ');
  }
  // --- Multilingual Intent Classification & Entity Extraction ---

  function handleIntentClassification(rawText, normalizedText) {
    const lower = normalizedText.toLowerCase();
    if (pendingProposal && window.ApnaSaharaConfirmation.classify(rawText) === 'CANCEL') {
      confirmPendingAction(false, true);
      return;
    }

    // 1. Check Voice Confirmation state first if waiting for user decision
    if (pendingProposal) {
      if (pendingProposal.missingDetail === 'CONTACT_SUGGESTION' || pendingProposal.missingDetail === 'CONTACT_CHOICE') {
        handleContactReply(rawText, lower);
        return;
      }
      if (pendingProposal.missingDetail === 'MESSAGE') {
        updatePendingProposalWithMessage(rawText.trim());
        return;
      }
      if (pendingProposal.action) {
        const decision = window.ApnaSaharaConfirmation.classify(rawText);
        if (decision === 'YES') confirmPendingAction(true);
        else if (decision === 'NO') confirmPendingAction(false);
        else if (decision === 'CANCEL') confirmPendingAction(false, true);
        else askConfirmationAgain();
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

      askConfirmationAgain();
      return;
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
          message: message || ''
        };
        const askMsg = 'Aap kisko WhatsApp message bhejna chahte hain? Contact ka naam batayein.';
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
    const message = pendingProposal.message || '';
    pendingProposal = null;
    if (intent === 'WHATSAPP_MESSAGE') createWhatsAppProposal(recipient, message);
    else if (intent === 'CALL') createCallProposal(recipient);
  }

  function updatePendingProposalWithMessage(messageBody) {
    if (!pendingProposal) return;
    const recipient = pendingProposal.recipientName || '';
    const resolvedContact = pendingProposal.resolvedContact || null;
    pendingProposal = null;
    createWhatsAppProposal(recipient, messageBody, resolvedContact);
  }

  function promptContactClarification(proposal, message) {
    pendingProposal = proposal;
    confirmCard.classList.add('hidden');
    appState = 'awaiting_confirmation';
    addChatMessage(message, false);
    speakResponse(message, autoStartMicForConfirmation);
  }

  function askContactResolution(intent, recipient, message, resolution) {
    const candidates = allDemoContacts();
    if (resolution.kind === 'CLOSE') {
      const suggestion = resolution.contact;
      const prompt = `Did you mean ${suggestion.name}? Say Yes or No.`;
      promptContactClarification({ intent, missingDetail: 'CONTACT_SUGGESTION', recipientName: recipient, message, suggestedContact: suggestion, contactCandidates: candidates }, prompt);
      return;
    }
    if (resolution.kind === 'AMBIGUOUS') {
      const choices = resolution.candidates.map(item => item.name).join(', ');
      promptContactClarification({ intent, missingDetail: 'CONTACT_CHOICE', recipientName: recipient, message, contactCandidates: resolution.candidates }, `More than one contact matches: ${choices}. Please say the exact saved name.`);
      return;
    }
    const prompt = candidates.length
      ? `I could not match ${recipient}. Please say the exact saved contact name, or say Cancel.`
      : 'No demo contacts with phone numbers are saved. Add a contact in the Contacts panel, then try again.';
    promptContactClarification({ intent, missingDetail: 'CONTACT_CHOICE', recipientName: recipient, message, contactCandidates: candidates }, prompt);
  }

  function handleContactReply(rawText, lower) {
    const proposal = pendingProposal;
    if (!proposal) return;
    const decision = window.ApnaSaharaConfirmation.classify(rawText);
    if (proposal.missingDetail === 'CONTACT_SUGGESTION' && decision === 'YES') {
      pendingProposal = null;
      if (proposal.intent === 'CALL') createCallProposal(proposal.suggestedContact.name, proposal.suggestedContact);
      else createWhatsAppProposal(proposal.suggestedContact.name, proposal.message, proposal.suggestedContact);
      return;
    }
    if (proposal.missingDetail === 'CONTACT_SUGGESTION' && decision === 'NO') {
      const choices = (proposal.contactCandidates || []).map(item => item.name).join(', ');
      promptContactClarification(
        { ...proposal, missingDetail: 'CONTACT_CHOICE', suggestedContact: null },
        choices ? `Okay. Which saved contact did you mean: ${choices}? Say the exact name.` : 'Okay. Please say the exact saved contact name, or Cancel.'
      );
      return;
    }
    const resolution = resolveContact(rawText, proposal.contactCandidates || [], true);
    if (resolution.kind === 'EXACT' || resolution.kind === 'HIGH') {
      pendingProposal = null;
      if (proposal.intent === 'CALL') createCallProposal(resolution.contact.name, resolution.contact);
      else createWhatsAppProposal(resolution.contact.name, proposal.message, resolution.contact);
    } else if (resolution.kind === 'CLOSE') {
      const suggestion = resolution.contact;
      promptContactClarification(
        { ...proposal, missingDetail: 'CONTACT_SUGGESTION', suggestedContact: suggestion },
        `Did you mean ${suggestion.name}? Say Yes or No.`
      );
    } else if (resolution.kind === 'AMBIGUOUS') {
      const choices = resolution.candidates.map(item => item.name).join(', ');
      promptContactClarification({ ...proposal, contactCandidates: resolution.candidates }, `More than one contact matches: ${choices}. Please say the exact saved name.`);
    } else {
      promptContactClarification(proposal, 'I could not match that name. Please say a saved contact name clearly, or say Cancel.');
    }
  }

  function finalizeReminderTime(title, timeStr) {
    pendingProposal = null;
    finalizeReminderProposal(title, timeStr);
  }

  function finalizeReminderProposal(title, timeStr) {
    const prompt = `Kya main "${title}" (${timeStr}) ka reminder set kar doon? Haan ya Nahi bolein.`;
    pendingProposal = {
      intent: 'REMINDER', title, time: timeStr,
      action: () => {
        saveReminder(title, timeStr);
        const confirmMsg = `"${title}" (${timeStr}) ka browser reminder set kar diya gaya hai.`;
        addChatMessage(confirmMsg, false);
        speakResponse(confirmMsg);
      }
    };
    showConfirmation(prompt);
    speakResponse(prompt, autoStartMicForConfirmation);
  }

  function createWhatsAppProposal(recipient, messageBody, matchedContact = null) {
    let resolvedContact = matchedContact;
    if (!resolvedContact) {
      const resolution = resolveContact(recipient);
      if (resolution.kind === 'EXACT' || resolution.kind === 'HIGH') resolvedContact = resolution.contact;
      else {
        askContactResolution('WHATSAPP_MESSAGE', recipient, messageBody || '', resolution);
        return;
      }
    }
    if (!messageBody || !messageBody.trim()) {
      const prompt = `What message should I prefill for ${resolvedContact.name}?`;
      promptContactClarification({ intent: 'WHATSAPP_MESSAGE', missingDetail: 'MESSAGE', recipientName: resolvedContact.name, resolvedContact }, prompt);
      return;
    }
    const prompt = `Should I open WhatsApp for ${resolvedContact.name} with this message: "${messageBody}"? Say Yes or No. You will press Send yourself.`;
    pendingProposal = {
      intent: 'WHATSAPP_MESSAGE', recipient: resolvedContact.name,
      message: messageBody, phone: resolvedContact.phone,
      action: () => {
        appState = 'executing';
        const waUrl = `https://wa.me/${resolvedContact.phone}?text=${encodeURIComponent(messageBody)}`;
        const confirmMsg = `Opening WhatsApp for ${resolvedContact.name}. The message is prefilled; press Send yourself.`;
        const opened = window.open(waUrl, '_blank', 'noopener');
        const bubble = addChatMessage(confirmMsg, false);
        if (!opened) {
          const link = document.createElement('a');
          link.href = waUrl;
          link.target = '_blank';
          link.rel = 'noopener noreferrer';
          link.textContent = 'Open WhatsApp chat';
          bubble.appendChild(document.createElement('br'));
          bubble.appendChild(link);
        }
        speakResponse(confirmMsg);
        appState = 'idle';
      }
    };
    showConfirmation(prompt);
    speakResponse(prompt, autoStartMicForConfirmation);
  }

  function createCallProposal(recipient, matchedContact = null) {
    let resolvedContact = matchedContact;
    if (!resolvedContact) {
      const resolution = resolveContact(recipient);
      if (resolution.kind === 'EXACT' || resolution.kind === 'HIGH') resolvedContact = resolution.contact;
      else {
        askContactResolution('CALL', recipient, '', resolution);
        return;
      }
    }
    const prompt = `Do you want to open the dialer to call ${resolvedContact.name}? Say Yes or No.`;
    pendingProposal = {
      intent: 'CALL', recipient: resolvedContact.name, phone: resolvedContact.phone,
      action: () => {
        appState = 'executing';
        const confirmMsg = `Opening the dialer for ${resolvedContact.name}.`;
        window.location.href = `tel:${resolvedContact.phone}`;
        addChatMessage(confirmMsg, false);
        speakResponse(confirmMsg);
        appState = 'idle';
      }
    };
    showConfirmation(prompt);
    speakResponse(prompt, autoStartMicForConfirmation);
  }

  function showConfirmation(prompt) {
    confirmPrompt.textContent = prompt;
    confirmCard.classList.remove('hidden');
    appState = 'awaiting_confirmation';
    setMicState('processing', 'Please confirm by voice or button.');
  }

  function confirmPendingAction(confirmed, wasCancelled = false) {
    const proposal = pendingProposal;
    if (!proposal) return;
    pendingProposal = null;
    confirmCard.classList.add('hidden');
    if (confirmed && typeof proposal.action === 'function') {
      appState = 'executing';
      proposal.action();
      setMicState('processing', 'Speaking response...');
      return;
    }
    appState = 'idle';
    const response = confirmed
      ? 'This action is missing required details and was not performed.'
      : wasCancelled ? 'Cancelled. I will not continue that action.' : 'No problem. I will not do that.';
    addChatMessage(response, false);
    speakResponse(response);
    setMicState('idle', 'Mujhse Bolein...');
  }

  function askConfirmationAgain() {
    const prompt = 'I did not understand. Please answer Yes or No, or say Cancel.';
    addChatMessage(prompt, false);
    speakResponse(prompt, autoStartMicForConfirmation);
  }

  // --- Automatic Microphone Activation for Confirmation ---

  function autoStartMicForConfirmation() {
    if (pendingProposal && voiceSessionActive && appState !== 'listening') {
      startListening();
    }
  }

  // --- Entity Extraction & Text Parsing Helpers ---

  function containsKeywords(text, keywords) {
    return keywords.some(kw => text.includes(kw));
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

  const contactMatcher = window.ApnaSaharaContactMatcher;

  function normalizeContactName(value) {
    return contactMatcher.normalize(value);
  }

  function allDemoContacts() {
    const records = new Map();
    Object.entries(demoContacts || {}).forEach(([key, value]) => {
      if (!value || typeof value !== 'object') return;
      const phone = String(value.phone || '').replace(/\D/g, '');
      if (phone.length < 8 || phone.length > 15) return;
      const name = String(value.name || key).trim();
      const recordId = String(key);
      records.set(recordId, { recordId, name, names: [name], phone });
    });
    return Array.from(records.values());
  }

  function resolveContact(recipientName, restrictedCandidates = allDemoContacts(), preferExact = false) {
    return contactMatcher.resolve(recipientName, restrictedCandidates, preferExact);
  }
  function getStoredContacts() {
    try {
      const data = localStorage.getItem('apna_sahara_web_contacts');
      return data ? JSON.parse(data) : {};
    } catch (_) {
      return {};
    }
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

  function saveContacts() {
    localStorage.setItem('apna_sahara_web_contacts', JSON.stringify(demoContacts));
  }

  function renderContacts() {
    const contacts = allDemoContacts();
    contactCount.textContent = String(contacts.length);
    contactsList.replaceChildren();
    if (!contacts.length) {
      const empty = document.createElement('p');
      empty.className = 'card-desc';
      empty.textContent = 'No contacts with phone numbers saved in this browser yet.';
      contactsList.appendChild(empty);
      return;
    }
    contacts.forEach(contact => {
      const item = document.createElement('div');
      item.className = 'contact-item';
      const label = document.createElement('span');
      label.textContent = `${contact.name} • ${contact.phone}`;
      item.appendChild(label);
      contactsList.appendChild(item);
    });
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
      const formattedHour = displayHours < 10 ? `0${displayHours}` : `${displayHours}`;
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
    return div;
  }

  function setMicState(state, text) {
    micButton.className = `mic-button ${state}`;
    statusPill.className = `status-pill ${state}`;
    statusText.textContent = text;
    stopVoiceButton.hidden = !voiceSessionActive;
    micButton.setAttribute('aria-label', voiceSessionActive ? 'Stop voice conversation' : 'Start voice conversation');
  }

  function speakResponse(text, onEndCallback) {
    const generation = ++speechGeneration;
    let finished = false;
    const finish = () => {
      if (finished || generation !== speechGeneration) return;
      finished = true;
      onEndCallback?.();
      if (voiceSessionActive) scheduleRecognitionRestart(350);
    };
    if ('speechSynthesis' in window) {
      window.speechSynthesis.cancel();
      const utterance = new SpeechSynthesisUtterance(text);
      utterance.lang = languageLocales[selectedLanguage] || 'hi-IN';
      utterance.rate = 0.9;
      utterance.onend = finish;
      utterance.onerror = finish;
      window.speechSynthesis.speak(utterance);
    } else {
      setTimeout(finish, 300);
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
