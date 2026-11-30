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
  const quickActionPanel = document.getElementById('quickActionPanel');
  const quickActionForm = document.getElementById('quickActionForm');
  const quickActionContact = document.getElementById('quickActionContact');
  const quickActionMessage = document.getElementById('quickActionMessage');
  const quickMessageField = document.getElementById('quickMessageField');
  const reminderStore = window.ApnaSaharaReminderStore.createReminderStore(localStorage);
  const manualReminderForm = document.getElementById('manualReminderForm');
  const reminderFeedback = document.getElementById('reminderFeedback');
  const completedRemindersList = document.getElementById('completedRemindersList');
  const alarmNotification = document.getElementById('alarmNotification');
  let soundEnabled = localStorage.getItem('apna_sahara_web_reminder_sound') === 'true';

  // Quick Action Buttons
  const btnQuickCall = document.getElementById('btnQuickCall');
  const btnQuickMsg = document.getElementById('btnQuickMsg');
  const btnQuickReminder = document.getElementById('btnQuickReminder');
  const btnQuickSos = document.getElementById('btnQuickSos');

  // Configurable Contacts Directory
  const contactDirectory = window.ApnaSaharaContactStore.createContactDirectory(localStorage);
  let demoContacts = contactDirectory.load();
  let quickActionIntent = 'CALL_CONTACT';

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
        setMicState('error', `Speech unavailable (${event.error}). Use text input.`);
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
  renderConversations();
  renderSosContacts();
  document.getElementById('btnSoundToggle').setAttribute('aria-pressed', String(soundEnabled));
  document.getElementById('btnSoundToggle').textContent = soundEnabled ? 'Reminder sound enabled' : 'Enable reminder sound';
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
  document.getElementById('cancelContactEdit').addEventListener('click', resetContactForm);
  addContactForm.addEventListener('submit', event => {
    event.preventDefault();
    const name = document.getElementById('inputContactName').value.trim();
    const rawPhone = document.getElementById('inputContactPhone').value.trim();
    const phone = rawPhone.replace(/\D/g, '');
    const id = document.getElementById('inputContactId').value;
    if (!name || (phone && (phone.length < 8 || phone.length > 15))) {
      setFeedback('Enter a name. A configured phone number must contain 8 to 15 digits.', true);
      return;
    }
    const duplicate = allDemoContacts().some(contact => contact.id !== id && contact.phone && contact.phone === phone && contactMatcher.normalize(contact.name) === contactMatcher.normalize(name));
    if (duplicate) {
      setFeedback('That same contact name and number are already saved.', true);
      return;
    }
    const current = id ? demoContacts[id] : null;
    const contactId = id || `contact-${makeId()}`;
    const previous = demoContacts[contactId];
    demoContacts[contactId] = { ...(current || {}), id: contactId, name, phone, internationalPhone: rawPhone.startsWith('+'), isEmergency: document.getElementById('inputContactEmergency').checked, isDemo: current?.isDemo === true };
    if (!saveContacts()) {
      if (previous) demoContacts[contactId] = previous; else delete demoContacts[contactId];
      return;
    }
    resetContactForm();
    renderContacts();
    renderSosContacts();
    setFeedback(`Saved ${name}. This browser contact directory is separate from device contacts.`);
  });

  contactsList.addEventListener('click', event => {
    const button = event.target.closest('button[data-contact-action]');
    if (!button) return;
    const contact = demoContacts[button.dataset.contactId];
    if (!contact) return;
    if (button.dataset.contactAction === 'edit') {
      document.getElementById('inputContactId').value = button.dataset.contactId;
      document.getElementById('inputContactName').value = contact.name;
      document.getElementById('inputContactPhone').value = contact.phone ? `${contact.internationalPhone ? '+' : ''}${contact.phone}` : '';
      document.getElementById('inputContactEmergency').checked = contact.isEmergency === true;
      document.getElementById('saveContactButton').textContent = 'Save changes';
      document.getElementById('cancelContactEdit').classList.remove('hidden');
      document.getElementById('inputContactName').focus();
    } else if (window.confirm(`Delete ${contact.name} from this browser's contacts?`)) {
      const removed = demoContacts[button.dataset.contactId];
      delete demoContacts[button.dataset.contactId];
      if (!saveContacts()) {
        demoContacts[button.dataset.contactId] = removed;
        return;
      }
      renderContacts();
      renderSosContacts();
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
      confirmPendingAction(false, true);
    });
  }

  btnClearReminders.addEventListener('click', () => {
    if (!window.confirm('Clear all active and completed reminders from this browser?')) return;
    try {
      reminderStore.clear();
      renderReminders();
      setFeedback('All browser reminders were cleared.');
    } catch (error) {
      console.error('Could not clear browser reminders:', error);
      setFeedback('Could not clear reminders because browser storage is unavailable.', true);
    }
  });

  manualReminderForm.addEventListener('submit', event => {
    event.preventDefault();
    saveManualReminder();
  });
  document.getElementById('cancelReminderEdit').addEventListener('click', resetReminderForm);
  document.getElementById('reminderDateTimeInput').addEventListener('focus', updateReminderDateMinimum);
  updateReminderDateMinimum();
  remindersList.addEventListener('click', handleReminderButton);
  completedRemindersList.addEventListener('click', handleReminderButton);
  document.getElementById('btnSoundToggle').addEventListener('click', event => {
    soundEnabled = !soundEnabled;
    localStorage.setItem('apna_sahara_web_reminder_sound', String(soundEnabled));
    event.currentTarget.setAttribute('aria-pressed', String(soundEnabled));
    event.currentTarget.textContent = soundEnabled ? 'Reminder sound enabled' : 'Enable reminder sound';
    if (soundEnabled) playReminderSound();
  });

  document.getElementById('closeQuickAction').addEventListener('click', () => quickActionPanel.classList.add('hidden'));
  quickActionForm.addEventListener('submit', event => {
    event.preventDefault();
    const contact = demoContacts[quickActionContact.value];
    if (!contact) return;
    quickActionPanel.classList.add('hidden');
    if (quickActionIntent === 'CALL_CONTACT') createCallProposal(contact.name, toContactMatch(contact));
    else createWhatsAppProposal(contact.name, quickActionMessage.value.trim(), toContactMatch(contact));
  });
  document.getElementById('closeSosPanel').addEventListener('click', () => document.getElementById('sosPanel').classList.add('hidden'));
  document.getElementById('closeCallDemo').addEventListener('click', () => document.getElementById('callDemoPanel').classList.add('hidden'));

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
        }).catch(error => {
          console.warn('Notification permission request failed:', error);
          setFeedback('This browser could not request notification permission. In-app reminders still work while the page is open.', true);
        });
      } else {
        speakResponse('Aapke browser mein desktop notifications support nahi hai.');
      }
    });
  }

  // 4 Main Quick Action Buttons
  btnQuickCall.addEventListener('click', () => {
    openQuickAction('CALL_CONTACT');
  });

  btnQuickMsg.addEventListener('click', () => {
    openQuickAction('WHATSAPP_MESSAGE');
  });

  btnQuickReminder.addEventListener('click', () => {
    document.getElementById('reminderTitleInput').focus();
    setFeedback('Choose a title and date/time, then save the reminder.');
  });

  btnQuickSos.addEventListener('click', () => {
    if (window.confirm('Open emergency instructions and configured call links? This demo will not send an alert or location.')) showSosPanel();
  });

  document.addEventListener('visibilitychange', () => {
    if (!document.hidden) checkDueReminders();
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
      setMicState('idle', 'Voice unavailable. Type your command below.');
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
    const classified = window.ApnaSaharaAssistantCore.classifyIntent(rawText);
    statusText.textContent = `Recognized: ${rawText} • Action: ${classified.intent.replaceAll('_', ' ')}`;
    if (pendingProposal && classified.intent === 'CANCEL_ACTION') {
      if (classified.target === 'REMINDER') {
        pendingProposal = null;
        confirmCard.classList.add('hidden');
        cancelReminderCommand();
      } else {
        confirmPendingAction(false, true);
      }
      return;
    }

    // A new, explicit command replaces an unanswered clarification without ever matching it as a contact.
    if (pendingProposal && classified.intent !== 'UNKNOWN') {
      pendingProposal = null;
      confirmCard.classList.add('hidden');
    }

    // 1. Check Voice Confirmation state first if waiting for user decision
    if (pendingProposal) {
      if (pendingProposal.missingDetail === 'REMINDER_CANCELLATION') {
        handleReminderCancellationReply(rawText);
        return;
      }
      if (pendingProposal.missingDetail === 'REMINDER_DETAILS') {
        const merged = `${rawText} ${pendingProposal.sourceText}`;
        startVoiceReminder(merged);
        return;
      }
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
      askConfirmationAgain();
      return;
    }

    if (classified.intent === 'SET_REMINDER') {
      startVoiceReminder(rawText);
      return;
    }
    if (classified.intent === 'SHOW_REMINDERS') {
      const active = getSavedReminders().filter(item => item.status !== 'completed');
      const response = active.length
        ? `You have ${active.length} active reminder${active.length === 1 ? '' : 's'}: ${active.map(item => `${item.title}, ${item.dueAt ? new Date(item.dueAt).toLocaleString() : 'date/time needs review'}`).join('; ')}.`
        : 'There are no active reminders.';
      addChatMessage(response, false);
      speakResponse(response);
      appState = 'idle';
      setMicState('idle', 'Reminders shown');
      return;
    }
    if (classified.intent === 'CANCEL_ACTION') {
      if (classified.target === 'REMINDER') cancelReminderCommand();
      else {
        const response = 'There is no pending action to cancel.';
        addChatMessage(response, false);
        speakResponse(response);
        appState = 'idle';
        setMicState('idle', 'No pending action');
      }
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
      const prompt = 'Open emergency help instructions? This browser demo will not send an alert or share your location.';
      pendingProposal = { intent: 'SOS', action: () => showSosPanel() };
      showConfirmation(prompt);
      speakResponse(prompt, autoStartMicForConfirmation);
      return;
    }

    // 5. WhatsApp Message Intent (handles "पापा को नमस्ते बोल व्हाट्सएप पर", "Mummy ko WhatsApp par hello message bhejo", etc.)
    const isWhatsAppMessage = classified.intent === 'WHATSAPP_MESSAGE';

    if (isWhatsAppMessage) {
      const recipient = window.ApnaSaharaAssistantCore.extractRecipient(rawText);
      const message = window.ApnaSaharaAssistantCore.extractMessage(rawText);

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
    const isCallIntent = classified.intent === 'CALL_CONTACT';
    if (isCallIntent) {
      const recipient = window.ApnaSaharaAssistantCore.extractRecipient(rawText);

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
    const fallbackMsg = 'I could not identify that action. You can ask me to call someone, prepare a WhatsApp message, set a reminder, or show reminders.';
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

  function startVoiceReminder(sourceText) {
    const parsed = window.ApnaSaharaAssistantCore.parseReminder(sourceText);
    if (parsed.error) {
      pendingProposal = null;
      confirmCard.classList.add('hidden');
      addChatMessage(parsed.error, false);
      speakResponse(parsed.error);
      setMicState('error', parsed.error);
      return;
    }
    if (parsed.missing.length) {
      pendingProposal = { intent: 'SET_REMINDER', missingDetail: 'REMINDER_DETAILS', sourceText };
      const prompts = {
        time: 'What time should I set for this reminder?',
        'time-of-day': 'Do you mean AM or PM? Please say morning, afternoon, evening, AM, or PM.',
        title: 'What should I call this reminder?',
        date: 'That time has passed today. Should I use tomorrow, or did you mean another date?'
      };
      const prompt = parsed.missing.map(detail => prompts[detail]).join(' ');
      appState = 'awaiting_confirmation';
      setMicState('awaiting-confirmation', prompt);
      addChatMessage(prompt, false);
      speakResponse(prompt, autoStartMicForConfirmation);
      return;
    }
    finalizeReminderProposal(parsed.title, parsed.dueAt);
  }

  function finalizeReminderProposal(title, dueAt) {
    const displayTime = new Date(dueAt).toLocaleString();
    const prompt = `Set the reminder "${title}" for ${displayTime}? Say Yes or No.`;
    pendingProposal = {
      intent: 'SET_REMINDER', title, dueAt,
      action: () => {
        const result = saveReminder(title, dueAt);
        if (result.created) {
          const success = `Saved "${title}" for ${new Date(dueAt).toLocaleString()}. This browser page must remain open for its notification.`;
          setFeedback(success);
          addChatMessage(success, false);
          speakResponse(`Reminder saved for ${new Date(dueAt).toLocaleString()}.`);
        } else {
          const failure = result.error
            ? 'The reminder could not be saved in this browser. Check available local storage.'
            : 'That reminder is already saved for this exact time.';
          setFeedback(failure, true);
          addChatMessage(failure, false);
          speakResponse(failure);
        }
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
    const whatsappUrl = window.ApnaSaharaAssistantCore.getWhatsAppHandoff(resolvedContact, messageBody);
    const hasConfiguredWhatsAppNumber = Boolean(whatsappUrl);
    const prompt = hasConfiguredWhatsAppNumber
      ? `WhatsApp preview for ${resolvedContact.name}: "${messageBody}". Open the chat? You must press Send yourself.`
      : `Demo conversation preview for ${resolvedContact.name}: "${messageBody}". Continue? No WhatsApp message will be sent.`;
    addChatMessage(`Message preview • To: ${resolvedContact.name} • ${messageBody}`, false);
    pendingProposal = {
      intent: 'WHATSAPP_MESSAGE', recipient: resolvedContact.name,
      message: messageBody, phone: resolvedContact.phone,
      action: () => {
        appState = 'executing';
        if (hasConfiguredWhatsAppNumber) {
          const bubble = addChatMessage(`Opening WhatsApp for ${resolvedContact.name}. Review the prefilled message and press Send yourself.`, false);
          const link = document.createElement('a');
          link.href = whatsappUrl;
          link.target = '_blank';
          link.rel = 'noopener noreferrer';
          link.textContent = 'Open WhatsApp chat';
          bubble.appendChild(document.createElement('br'));
          bubble.appendChild(link);
          window.open(whatsappUrl, '_blank', 'noopener');
        } else {
          const conversations = getStoredConversations();
          conversations.push({ id: makeId(), contactId: resolvedContact.id || resolvedContact.recordId, contactName: resolvedContact.name, message: messageBody, createdAt: new Date().toISOString(), status: 'demo-preview-only' });
          localStorage.setItem('apna_sahara_web_conversations', JSON.stringify(conversations));
          renderConversations();
          addChatMessage(`Saved an in-browser demo conversation preview for ${resolvedContact.name}. No message was sent.`, false);
        }
        speakResponse('Your preview is ready. No message was sent.');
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
    const callTarget = window.ApnaSaharaAssistantCore.getCallHandoff(resolvedContact);
    const prompt = callTarget
      ? `Do you want to open the dialer for ${resolvedContact.name} at the configured number ending ${resolvedContact.phone.slice(-4)}? Say Yes or No.`
      : `Open the in-app demo call preview for ${resolvedContact.name}? No phone call will be placed.`;
    pendingProposal = {
      intent: 'CALL', recipient: resolvedContact.name, phone: resolvedContact.phone,
      action: () => {
        if (callTarget) {
          const panel = document.getElementById('callDemoPanel');
          const content = document.getElementById('callDemoContent');
          content.replaceChildren();
          const text = document.createElement('p');
          text.textContent = `Configured number for ${resolvedContact.name}: ${resolvedContact.phone}. Choose the dialer link to place the call.`;
          const link = document.createElement('a');
          link.href = callTarget;
          link.textContent = 'Open phone dialer';
          content.append(text, link);
          document.getElementById('callDemoTitle').textContent = 'Configured call handoff';
          panel.classList.remove('hidden');
          addChatMessage(`Call handoff is ready for ${resolvedContact.name}. Tap the dialer link to place the call.`, false);
        } else {
          showCallDemo(resolvedContact);
        }
        appState = 'idle';
        setMicState('success', 'Call preview ready');
      }
    };
    showConfirmation(prompt);
    speakResponse(prompt, autoStartMicForConfirmation);
  }

  function showConfirmation(prompt) {
    confirmPrompt.textContent = prompt;
    confirmCard.classList.remove('hidden');
    appState = 'awaiting_confirmation';
    setMicState('awaiting-confirmation', 'Awaiting confirmation by voice or button.');
  }

  function confirmPendingAction(confirmed, wasCancelled = false) {
    const proposal = pendingProposal;
    if (!proposal) return;
    pendingProposal = null;
    confirmCard.classList.add('hidden');
    if (confirmed && typeof proposal.action === 'function') {
      appState = 'executing';
      proposal.action();
      if (appState === 'executing') appState = 'idle';
      setMicState('success', 'Action completed');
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
      const name = String(value.name || key).trim();
      if (!name) return;
      const id = String(value.id || key);
      const validPhone = phone.length >= 8 && phone.length <= 15 ? phone : '';
      records.set(id, { id, recordId: id, name, names: [name, ...(Array.isArray(value.aliases) ? value.aliases : [])], phone: validPhone, internationalPhone: value.internationalPhone === true, isEmergency: value.isEmergency === true, isDemo: value.isDemo === true });
    });
    return Array.from(records.values());
  }

  function resolveContact(recipientName, restrictedCandidates = allDemoContacts(), preferExact = false) {
    return contactMatcher.resolve(recipientName, restrictedCandidates, preferExact);
  }
  function saveContacts() {
    try {
      contactDirectory.save(demoContacts);
      return true;
    } catch (error) {
      console.error('Contact storage failed:', error);
      setFeedback('Contacts could not be saved in this browser. Check available local storage.', true);
      return false;
    }
  }

  function renderContacts() {
    const contacts = allDemoContacts();
    contactCount.textContent = String(contacts.length);
    contactsList.replaceChildren();
    if (!contacts.length) {
      const empty = document.createElement('p');
      empty.className = 'card-desc';
      empty.textContent = 'No contacts saved in this browser yet.';
      contactsList.appendChild(empty);
      return;
    }
    contacts.forEach(contact => {
      const item = document.createElement('div');
      item.className = 'contact-item';
      const label = document.createElement('span');
      label.textContent = `${contact.name}${contact.isDemo ? ' • Demo contact' : ''}${contact.isEmergency ? ' • Emergency contact' : ''}${contact.phone ? ` • Configured number: ${contact.phone}` : ' • No number configured'}`;
      item.appendChild(label);
      const actions = document.createElement('div');
      actions.className = 'contact-actions';
      for (const [action, text] of [['edit', 'Edit'], ['delete', 'Delete']]) {
        const button = document.createElement('button');
        button.type = 'button';
        button.dataset.contactAction = action;
        button.dataset.contactId = contact.id;
        button.className = 'btn-secondary-sm';
        button.textContent = text;
        actions.appendChild(button);
      }
      item.appendChild(actions);
      contactsList.appendChild(item);
    });
  }

  function getSavedReminders() {
    return reminderStore.all();
  }

  function deleteReminder(id) {
    reminderStore.remove(id);
    renderReminders();
  }

  function renderReminders() {
    const reminders = getSavedReminders();
    const active = reminders.filter(item => item.status !== 'completed');
    const completed = reminders.filter(item => item.status === 'completed');
    renderReminderList(remindersList, active, true);
    renderReminderList(completedRemindersList, completed, false);
    renderAlarmSummary(active);
  }

  function renderReminderList(container, reminders, allowEdit) {
    container.replaceChildren();
    if (!reminders.length) {
      const empty = document.createElement('div');
      empty.className = 'empty-reminders';
      empty.textContent = allowEdit ? 'No active reminders yet. Add one above or ask by voice.' : 'No completed reminders yet.';
      container.appendChild(empty);
      return;
    }
    reminders.sort((a, b) => (Date.parse(a.dueAt) || Infinity) - (Date.parse(b.dueAt) || Infinity));
    reminders.forEach(item => {
      const card = document.createElement('article');
      card.className = 'reminder-item';
      const details = document.createElement('div');
      const title = document.createElement('div');
      title.className = 'reminder-title';
      title.textContent = `◷ ${item.title}`;
      details.appendChild(title);
      const time = document.createElement('div');
      time.className = 'reminder-time';
      time.textContent = item.needsScheduleReview
        ? `Previous time-only reminder: ${item.time || 'time unavailable'}. Choose a date and time to schedule it.`
        : `${new Date(item.dueAt).toLocaleString()}${item.status === 'completed' ? ` • Completed ${new Date(item.completedAt).toLocaleString()}` : ''}`;
      details.appendChild(time);
      card.appendChild(details);
      const actions = document.createElement('div');
      actions.className = 'reminder-actions';
      if (allowEdit) {
        if (item.dueAt && !item.needsScheduleReview) actions.appendChild(makeReminderButton('complete', item.id, 'Done'));
        actions.appendChild(makeReminderButton('edit', item.id, 'Edit'));
      }
      actions.appendChild(makeReminderButton('delete', item.id, 'Delete'));
      card.appendChild(actions);
      container.appendChild(card);
    });
  }

  function makeReminderButton(action, id, label) {
    const button = document.createElement('button');
    button.type = 'button';
    button.className = 'btn-secondary-sm';
    button.dataset.reminderAction = action;
    button.dataset.reminderId = String(id);
    button.textContent = label;
    return button;
  }

  function renderAlarmSummary(active) {
    const next = active.filter(item => item.dueAt && !item.needsScheduleReview)
      .sort((a, b) => Date.parse(a.dueAt) - Date.parse(b.dueAt))[0];
    const summary = document.getElementById('nextAlarmSummary');
    const countdown = document.getElementById('nextAlarmCountdown');
    if (!next) {
      summary.textContent = active.length ? 'Some older reminders need a date/time review.' : 'No upcoming reminders';
      countdown.textContent = '';
      return;
    }
    summary.textContent = `${next.title} • ${new Date(next.dueAt).toLocaleString()} • Active`;
    const remaining = Date.parse(next.dueAt) - Date.now();
    if (remaining <= 0) countdown.textContent = 'Due now';
    else {
      const minutes = Math.floor(remaining / 60000);
      const days = Math.floor(minutes / 1440);
      const hours = Math.floor((minutes % 1440) / 60);
      const remainder = minutes % 60;
      countdown.textContent = `In ${days ? `${days}d ` : ''}${hours ? `${hours}h ` : ''}${remainder}m`;
    }
  }

  function setupBrowserNotificationLoop() {
    checkDueReminders();
    setInterval(() => {
      checkDueReminders();
      renderAlarmSummary(getSavedReminders().filter(item => item.status !== 'completed'));
    }, 5000);
  }

  function checkDueReminders() {
    const result = reminderStore.completeDue(Date.now());
    if (!result.count) return;
    result.reminders.forEach(item => {
      const message = `Reminder due: ${item.title}`;
      alarmNotification.textContent = message;
      alarmNotification.classList.remove('hidden');
      addChatMessage(message, false);
      if ('Notification' in window && Notification.permission === 'granted') {
        try { new Notification(`ApnaSahara reminder: ${item.title}`, { body: new Date(item.dueAt).toLocaleString() }); }
        catch (error) { console.warn('Could not show browser notification:', error); }
      }
      if (soundEnabled) playReminderSound();
    });
    renderReminders();
  }

  function playReminderSound() {
    const AudioContextType = window.AudioContext || window.webkitAudioContext;
    if (!AudioContextType) return;
    try {
      const context = new AudioContextType();
      const oscillator = context.createOscillator();
      const gain = context.createGain();
      oscillator.frequency.value = 740;
      gain.gain.value = 0.08;
      oscillator.connect(gain);
      gain.connect(context.destination);
      oscillator.start();
      oscillator.stop(context.currentTime + 0.18);
      oscillator.onended = () => context.close();
    } catch (error) { console.warn('Reminder sound is unavailable:', error); }
  }

  function saveManualReminder() {
    const title = document.getElementById('reminderTitleInput').value.trim();
    const localValue = document.getElementById('reminderDateTimeInput').value;
    const due = new Date(localValue);
    if (!title || !localValue || Number.isNaN(due.getTime())) {
      setFeedback('Enter both a reminder title and a valid date/time.', true);
      return;
    }
    if (due.getTime() <= Date.now()) {
      setFeedback('Choose a future date and time. Past reminders cannot be scheduled.', true);
      return;
    }
    const id = document.getElementById('editingReminderId').value;
    try {
      if (id) {
        const updated = reminderStore.update(id, { title, dueAt: due.toISOString(), status: 'active' });
        if (!updated) {
          setFeedback('The reminder could not be found. Refresh the list and try again.', true);
          return;
        }
        setFeedback(`Updated reminder: ${title}.`);
      } else {
        const result = saveReminder(title, due.toISOString());
        if (result.error) {
          setFeedback('The reminder could not be saved in this browser. Check available local storage.', true);
          return;
        }
        if (!result.created) {
          setFeedback('That reminder is already saved for this exact time.', true);
          return;
        }
        setFeedback(`Saved reminder: ${title}.`);
      }
      resetReminderForm();
      renderReminders();
    } catch (error) {
      console.error('Reminder save failed:', error);
      setFeedback('The reminder could not be saved. Browser storage may be unavailable.', true);
    }
  }

  function saveReminder(title, dueAt) {
    try {
      const result = reminderStore.add({ title, dueAt });
      renderReminders();
      return result;
    } catch (error) {
      console.error('Reminder storage failed:', error);
      return { created: false, error };
    }
  }

  function resetReminderForm() {
    manualReminderForm.reset();
    document.getElementById('editingReminderId').value = '';
    document.getElementById('saveReminderButton').textContent = 'Add reminder';
    document.getElementById('cancelReminderEdit').classList.add('hidden');
  }

  function handleReminderButton(event) {
    const button = event.target.closest('button[data-reminder-action]');
    if (!button) return;
    const item = getSavedReminders().find(reminder => String(reminder.id) === button.dataset.reminderId);
    if (!item) return;
    if (button.dataset.reminderAction === 'complete') {
      reminderStore.update(item.id, { status: 'completed', completedAt: new Date().toISOString() });
      renderReminders();
      setFeedback(`Marked "${item.title}" complete.`);
    } else if (button.dataset.reminderAction === 'delete') {
      if (window.confirm(`Delete reminder "${item.title}"?`)) deleteReminder(item.id);
    } else if (button.dataset.reminderAction === 'edit') {
      document.getElementById('editingReminderId').value = String(item.id);
      document.getElementById('reminderTitleInput').value = item.title;
      if (item.dueAt) {
        const localDate = new Date(Date.parse(item.dueAt) - new Date().getTimezoneOffset() * 60000);
        document.getElementById('reminderDateTimeInput').value = localDate.toISOString().slice(0, 16);
      } else {
        document.getElementById('reminderDateTimeInput').value = '';
      }
      document.getElementById('saveReminderButton').textContent = 'Save changes';
      document.getElementById('cancelReminderEdit').classList.remove('hidden');
      document.getElementById('reminderTitleInput').focus();
    }
  }

  function setFeedback(message, isError = false) {
    reminderFeedback.textContent = message;
    reminderFeedback.classList.toggle('error', isError);
  }

  function localDateTimeValue(date) {
    const local = new Date(date.getTime() - date.getTimezoneOffset() * 60000);
    return local.toISOString().slice(0, 16);
  }

  function updateReminderDateMinimum() {
    document.getElementById('reminderDateTimeInput').min = localDateTimeValue(new Date(Date.now() + 60000));
  }

  function resetContactForm() {
    addContactForm.reset();
    document.getElementById('inputContactId').value = '';
    document.getElementById('inputContactEmergency').checked = false;
    document.getElementById('saveContactButton').textContent = '+ Save Contact';
    document.getElementById('cancelContactEdit').classList.add('hidden');
  }

  function makeId() {
    return window.crypto?.randomUUID ? window.crypto.randomUUID() : `${Date.now()}-${Math.random().toString(36).slice(2)}`;
  }

  function toContactMatch(contact) {
    return { id: contact.id, recordId: contact.id, name: contact.name, names: [contact.name, ...(contact.aliases || [])], phone: String(contact.phone || '').replace(/\D/g, ''), internationalPhone: contact.internationalPhone === true, isDemo: contact.isDemo === true };
  }

  function openQuickAction(intent) {
    quickActionIntent = intent;
    const contacts = allDemoContacts();
    quickActionContact.replaceChildren();
    contacts.forEach(contact => {
      const option = document.createElement('option');
      option.value = contact.id;
      option.textContent = `${contact.name}${contact.isDemo ? ' • Demo' : ''}${contact.phone ? ` • ${contact.phone}` : ' • No number'}`;
      quickActionContact.appendChild(option);
    });
    const isMessage = intent === 'WHATSAPP_MESSAGE';
    document.getElementById('quickActionTitle').textContent = isMessage ? 'Prepare a WhatsApp message' : 'Choose someone to call';
    quickMessageField.classList.toggle('hidden', !isMessage);
    document.getElementById('quickActionMessage').required = isMessage;
    quickActionMessage.value = '';
    quickActionPanel.classList.remove('hidden');
    quickActionPanel.scrollIntoView({ behavior: 'smooth', block: 'center' });
    if (isMessage) quickActionMessage.focus(); else quickActionContact.focus();
  }

  function getStoredConversations() {
    try {
      const value = JSON.parse(localStorage.getItem('apna_sahara_web_conversations') || '[]');
      return Array.isArray(value) ? value : [];
    } catch (_) { return []; }
  }

  function renderConversations() {
    const list = document.getElementById('conversationList');
    list.replaceChildren();
    const conversations = getStoredConversations();
    if (!conversations.length) {
      const empty = document.createElement('p');
      empty.className = 'card-desc';
      empty.textContent = 'Confirmed demo previews will appear here. Nothing is sent from this list.';
      list.appendChild(empty);
      return;
    }
    conversations.slice().reverse().forEach(item => {
      const preview = document.createElement('article');
      preview.className = 'conversation-preview';
      const recipient = document.createElement('strong');
      recipient.textContent = `To ${item.contactName}`;
      const message = document.createElement('p');
      message.textContent = item.message;
      const status = document.createElement('small');
      status.textContent = `Demo preview only • ${new Date(item.createdAt).toLocaleString()} • Not sent`;
      preview.append(recipient, message, status);
      list.appendChild(preview);
    });
  }

  function showCallDemo(contact) {
    const panel = document.getElementById('callDemoPanel');
    const content = document.getElementById('callDemoContent');
    content.replaceChildren();
    document.getElementById('callDemoTitle').textContent = 'In-app demo call screen';
    const message = document.createElement('p');
    message.textContent = `${contact.name} is a demo contact with no configured phone number. No call was placed.`;
    content.appendChild(message);
    panel.classList.remove('hidden');
    addChatMessage(`Opened the in-app demo call preview for ${contact.name}. No call was placed.`, false);
    speakResponse('Demo call preview opened. No call was placed.');
  }

  function renderSosContacts() {
    const list = document.getElementById('sosContactsList');
    if (!list) return;
    list.replaceChildren();
    const configured = allDemoContacts().filter(contact => contact.isEmergency && contact.phone);
    if (!configured.length) {
      const note = document.createElement('p');
      note.className = 'card-desc';
      note.textContent = 'No emergency contact has a configured number. Add a number you trust in Contacts before using the call handoff.';
      list.appendChild(note);
      return;
    }
    configured.forEach(contact => {
      const row = document.createElement('div');
      row.className = 'contact-item';
      const label = document.createElement('span');
      label.textContent = `${contact.name} • ${contact.phone}`;
      const call = document.createElement('a');
      call.href = `tel:${contact.phone}`;
      call.textContent = 'Open dialer';
      row.append(label, call);
      list.appendChild(row);
    });
  }

  function showSosPanel() {
    const panel = document.getElementById('sosPanel');
    panel.classList.remove('hidden');
    panel.scrollIntoView({ behavior: 'smooth', block: 'center' });
    addChatMessage('Emergency instructions shown. No SOS alert or location was sent.', false);
    speakResponse('Emergency help instructions are shown. No alert or location was sent.');
  }

  function cancelReminderCommand() {
    const active = getSavedReminders().filter(item => item.status !== 'completed');
    if (!active.length) {
      addChatMessage('There are no active reminders to cancel.', false);
      speakResponse('There are no active reminders to cancel.');
      return;
    }
    if (active.length === 1) {
      proposeReminderCancellation(active[0]);
      return;
    }
    pendingProposal = { intent: 'CANCEL_REMINDER', missingDetail: 'REMINDER_CANCELLATION', reminders: active };
    const prompt = `Which reminder should I remove? ${active.map(item => item.title).join(', ')}. Say its title.`;
    appState = 'awaiting_confirmation';
    setMicState('awaiting-confirmation', prompt);
    addChatMessage(prompt, false);
    speakResponse(prompt, autoStartMicForConfirmation);
  }

  function handleReminderCancellationReply(text) {
    const proposal = pendingProposal;
    if (!proposal) return;
    const query = contactMatcher.normalize(text);
    const matches = proposal.reminders.filter(item => contactMatcher.normalize(item.title) === query);
    if (matches.length !== 1) {
      const prompt = matches.length ? 'More than one reminder has that title. Please edit or delete it from the list.' : `I could not identify one reminder. Say one of these titles: ${proposal.reminders.map(item => item.title).join(', ')}.`;
      appState = 'awaiting_confirmation';
      setMicState('awaiting-confirmation', prompt);
      addChatMessage(prompt, false);
      speakResponse(prompt, autoStartMicForConfirmation);
      return;
    }
    pendingProposal = null;
    proposeReminderCancellation(matches[0]);
  }

  function proposeReminderCancellation(item) {
    const prompt = `Remove the reminder "${item.title}"? Say Yes or No.`;
    pendingProposal = { intent: 'CANCEL_REMINDER', action: () => {
      deleteReminder(item.id);
      setFeedback(`Removed reminder: ${item.title}.`);
      addChatMessage(`Removed reminder: ${item.title}.`, false);
      speakResponse('Reminder removed.');
    } };
    showConfirmation(prompt);
    speakResponse(prompt, autoStartMicForConfirmation);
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
