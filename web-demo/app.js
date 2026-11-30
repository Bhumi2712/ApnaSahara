/**
 * ApnaSahara (अपना सहारा) — Senior Voice Assistant Web Demo
 * State Machine: idle -> listening -> processing -> awaiting_confirmation -> executing -> idle
 */

document.addEventListener('DOMContentLoaded', () => {
  const phoneClock = document.getElementById('phoneClock');
  const updatePhoneClock = () => { phoneClock.textContent = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }); };
  updatePhoneClock();
  setInterval(updatePhoneClock, 60000);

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
  let seenFinalTranscripts = new Set();
  let pendingProposal = null; // { intent, prompt, recipient, message, title, time, action, missingDetail }
  let recognition = null;
  let voiceSessionActive = false;
  let recognitionRetryCount = 0;
  let recognitionRestartTimer = null;
  let speechGeneration = 0;
  let speechActive = false;
  let conversationStyle = 'hinglish';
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
      seenFinalTranscripts = new Set();
      const labelText = pendingProposal ? responseText('Haan, nahi, ya contact ka naam boliye...', 'Say yes, no, or the contact name...') : responseText('Sun raha hoon... baat poori karke ruk jaiye.', 'Listening... finish speaking to continue.');
      setMicState('listening', labelText);
    };

    recognition.onresult = (event) => {
      let interimTranscript = '';

      for (let i = event.resultIndex; i < event.results.length; ++i) {
        if (event.results[i].isFinal) {
          const transcript = event.results[i][0].transcript.trim();
          const segmentKey = `${i}:${transcript}`;
          if (transcript && !seenFinalTranscripts.has(segmentKey)) {
            seenFinalTranscripts.add(segmentKey);
            accumulatedFinalTranscript += ` ${transcript}`;
          }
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
        speakResponse(responseText('Mic permission chahiye. Aap type karke bhi bol sakte hain.', 'Microphone permission is needed. You can type instead.'));
        voiceSessionActive = false;
        setMicState('idle', 'Permission Required');
      } else if (event.error !== 'no-speech' && event.error !== 'aborted') {
        voiceSessionActive = false;
        setMicState('error', responseText(`Awaaz pehchan nahi paayi (${event.error}). Neeche type karke bhejein.`, `Speech recognition is unavailable (${event.error}). Type your command below.`));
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
          setMicState('idle', responseText('Awaaz nahi mili. Dobara mic dabaiye ya type karein.', 'No speech heard. Tap the mic or type your command.'));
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
            speakResponse(responseText('Desktop notifications on ho gaye.', 'Desktop notifications are enabled.'));
          } else {
            speakResponse(responseText('Notification permission nahi mili.', 'Notification permission was denied.'));
          }
        }).catch(error => {
          console.warn('Notification permission request failed:', error);
          setFeedback('This browser could not request notification permission. In-app reminders still work while the page is open.', true);
        });
      } else {
        speakResponse(responseText('Is browser mein desktop notifications nahi chalte.', 'This browser does not support desktop notifications.'));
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
    speechGeneration++;
    speechActive = false;
    window.speechSynthesis?.cancel();
    appState = 'listening';

    if (recognition) {
      try {
        recognition.lang = languageLocales[selectedLanguage] || 'hi-IN';
        recognition.start();
      } catch (_) {
        appState = 'idle';
        voiceSessionActive = false;
      setMicState('idle', responseText('Mic abhi busy hai. Thodi der mein dobara try karein ya type karein.', 'The microphone is busy. Try again or type your command.'));
      }
    } else {
      voiceSessionActive = false;
      setMicState('idle', responseText('Is browser mein voice nahi chal rahi. Neeche type karein.', 'Voice recognition is unavailable. Type your command below.'));
      textInput.focus();
    }
  }

  function stopListening() {
    const cancelledPendingAction = Boolean(pendingProposal);
    voiceSessionActive = false;
    recognitionRetryCount = 0;
    speechGeneration++;
    speechActive = false;
    clearTimeout(recognitionRestartTimer);
    window.speechSynthesis?.cancel();
    if (recognition) {
      try { recognition.abort(); } catch (_) {}
    }
    pendingProposal = null;
    confirmCard.classList.add('hidden');
    document.getElementById('whatsappMessageEditor').classList.add('hidden');
    appState = 'idle';
    const status = cancelledPendingAction
      ? responseText('Baat yahin rok di. Pending kaam cancel ho gaya.', 'Conversation stopped. The pending action was cancelled.')
      : responseText('Voice conversation rok di.', 'Voice conversation stopped.');
    setMicState('idle', status);
    if (cancelledPendingAction) addChatMessage(status, false);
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

    if (!pendingProposal) conversationStyle = window.ApnaSaharaAssistantCore.detectResponseLanguage(rawText);
    speechGeneration++;
    speechActive = false;
    window.speechSynthesis?.cancel();
    clearTimeout(recognitionRestartTimer);
    pauseRecognition();
    appState = 'processing';
    setMicState('processing', responseText('Samajh raha hoon...', 'Processing your request...'));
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
    if (classified.intent === 'CANCEL_ACTION' && classified.target === 'PENDING' && isConversationStop(rawText)) {
      stopListening();
      return;
    }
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
      conversationStyle = window.ApnaSaharaAssistantCore.detectResponseLanguage(rawText);
    }

    // 1. Check Voice Confirmation state first if waiting for user decision
    if (pendingProposal) {
      if (pendingProposal.missingDetail === 'REMINDER_CANCELLATION') {
        handleReminderCancellationReply(rawText);
        return;
      }
      if (pendingProposal.missingDetail === 'REMINDER_DETAILS') {
        const clarification = window.ApnaSaharaAssistantCore.mergeReminderClarification(pendingProposal.sourceText, rawText);
        if (clarification.kind === 'ANOTHER_DATE') {
          pendingProposal.missingDetail = 'REMINDER_SPECIFIC_DATE';
          const prompt = responseText('Kaunsi tareekh rakhoon? Jaise 15 December ya kal boliye.', 'Which date should I use? Say a date such as 15 December, or say tomorrow.');
          addChatMessage(prompt, false);
          speakResponse(prompt, autoStartMicForConfirmation);
          return;
        }
        startVoiceReminder(clarification.text);
        return;
      }
      if (pendingProposal.missingDetail === 'REMINDER_DATE_CHOICE') {
        if (/(?:another date|different date|koi aur date|doosri tareekh|dusri tareekh|दूसरी तारीख|कोई और तारीख)/u.test(window.ApnaSaharaAssistantCore.normalize(rawText))) {
          pendingProposal.missingDetail = 'REMINDER_SPECIFIC_DATE';
          const prompt = responseText('Kaunsi tareekh rakhoon? Jaise 15 December ya kal boliye.', 'Which date should I use? Say a date such as 15 December, or say tomorrow.');
          addChatMessage(prompt, false);
          speakResponse(prompt, autoStartMicForConfirmation);
          return;
        }
        startVoiceReminder(`${pendingProposal.sourceText} ${rawText}`);
        return;
      }
      if (pendingProposal.missingDetail === 'REMINDER_SPECIFIC_DATE') {
        startVoiceReminder(`${pendingProposal.sourceText} ${rawText}`);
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
        ? responseText(`Aapke ${active.length} active reminder hain: ${active.map(item => `${item.title}, ${item.dueAt ? new Date(item.dueAt).toLocaleString() : 'date/time review chahiye'}`).join('; ')}.`, `You have ${active.length} active reminders: ${active.map(item => `${item.title}, ${item.dueAt ? new Date(item.dueAt).toLocaleString() : 'date/time needs review'}`).join('; ')}.`)
        : responseText('Abhi koi active reminder nahi hai.', 'There are no active reminders.');
      addChatMessage(response, false);
      speakResponse(response);
      appState = 'idle';
      setMicState('idle', responseText('Reminders dikhaye gaye.', 'Reminders shown'));
      return;
    }
    if (classified.intent === 'CANCEL_ACTION') {
      if (classified.target === 'REMINDER') cancelReminderCommand();
      else {
        const response = responseText('Abhi koi pending kaam nahi hai jise cancel karna ho.', 'There is no pending action to cancel.');
        addChatMessage(response, false);
        speakResponse(response);
        appState = 'idle';
        setMicState('idle', responseText('Koi pending kaam nahi hai.', 'No pending action'));
      }
      return;
    }

    // 3. Open WhatsApp Direct Intent ("WhatsApp kholo", "व्हाट्सएप खोलो")
    if (containsKeywords(lower, ['whatsapp kholo', 'open whatsapp', 'whatsapp open', 'व्हाट्सएप खोलो', 'व्हाट्सऐप खोलो', 'व्हाट्सएप चलाओ']) && !containsKeywords(lower, ['bhejo', 'likho', 'send', 'message', 'msg', 'भेजो', 'लिखो'])) {
      window.open('https://web.whatsapp.com', '_blank');
      const confirmMsg = responseText('WhatsApp Web khol diya gaya hai.', 'WhatsApp Web is open.');
      addChatMessage(confirmMsg, false);
      speakResponse(confirmMsg);
      appState = 'idle';
      setMicState('idle', responseText('WhatsApp khul gaya', 'WhatsApp opened'));
      return;
    }

    // 4. Honest SOS Intent
    if (containsKeywords(lower, ['madad', 'help', 'emergency', 'sos', 'bachao', 'khatra', 'मदद', 'बचाओ', 'आपातकाल', 'खतरा'])) {
      const prompt = responseText('Emergency help ke instructions kholoon? Is demo se alert ya location nahi bheji jayegi.', 'Open emergency help instructions? This demo will not send an alert or share your location.');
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
        const askMsg = responseText('Kisko WhatsApp bhejna hai? Contact ka naam boliye.', 'Who should receive the WhatsApp message? Say the saved contact name.');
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
        const askMsg = responseText('Kisko call karna hai? Contact ka naam boliye.', 'Who would you like to call? Say the saved contact name.');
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
    if (containsKeywords(lower, ['date', 'taarikh', 'aaj', 'today', 'समय', 'तारीख', 'आज']) && containsKeywords(lower, ['batao', 'kya', 'bataiye', 'बताओ', 'what', 'tell'])) {
      const resp = responseText(`Aaj ki tareekh ${new Date().toLocaleDateString('hi-IN', { weekday: 'long', year: 'numeric', month: 'long', day: 'numeric' })} hai.`, `Today's date is ${new Date().toLocaleDateString('en-IN', { weekday: 'long', year: 'numeric', month: 'long', day: 'numeric' })}.`);
      addChatMessage(resp, false);
      speakResponse(resp);
      appState = 'idle';
      setMicState('idle', 'Mujhse Bolein...');
      return;
    }

    if (containsKeywords(lower, ['reminders', 'yaad']) && containsKeywords(lower, ['dikhao', 'batao', 'list', 'दिखाओ'])) {
      const reminders = getSavedReminders();
      const resp = reminders.length > 0
        ? responseText(`Aapke ${reminders.length} active reminders hain: ` + reminders.map(r => `${r.title} (${r.dueAt ? new Date(r.dueAt).toLocaleString() : 'date/time review chahiye'})`).join(', '), `You have ${reminders.length} active reminders: ` + reminders.map(r => `${r.title} (${r.dueAt ? new Date(r.dueAt).toLocaleString() : 'date/time needs review'})`).join(', '))
        : responseText('Abhi koi active reminder nahi hai.', 'There are no active reminders.');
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
      const confirmMsg = responseText(`${appName} khul gaya.`, `${appName} is open.`);
      addChatMessage(confirmMsg, false);
      speakResponse(confirmMsg);
      appState = 'idle';
      setMicState('idle', `${appName} Opened`);
      return;
    }

    // Unsupported Command Fallback
    const fallbackMsg = responseText('Samajh nahi aaya. Aap call, WhatsApp message, ya reminder ke liye bol sakte hain.', 'I did not understand that. You can ask me to call someone, prepare a WhatsApp message, or set a reminder.');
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
      const prompt = responseText(`Kya aapka matlab ${suggestion.name} hai? Haan ya nahi boliye.`, `Did you mean ${suggestion.name}? Say yes or no.`);
      promptContactClarification({ intent, missingDetail: 'CONTACT_SUGGESTION', recipientName: recipient, message, suggestedContact: suggestion, contactCandidates: candidates }, prompt);
      return;
    }
    if (resolution.kind === 'AMBIGUOUS') {
      const choices = resolution.candidates.map(item => item.name).join(', ');
      promptContactClarification({ intent, missingDetail: 'CONTACT_CHOICE', recipientName: recipient, message, contactCandidates: resolution.candidates }, responseText(`Ek se zyada contact mile: ${choices}. Saved contact ka poora naam boliye.`, `More than one contact matches: ${choices}. Say the exact saved name.`));
      return;
    }
    const prompt = candidates.length
      ? responseText(`${recipient} naam ka contact nahi mila. Saved contact ka naam boliye, ya cancel boliye.`, `I could not match ${recipient}. Say the saved contact name, or say Cancel.`)
      : responseText('Demo contacts nahi mile. Contacts mein naam add karke dobara try karein.', 'No demo contacts are saved. Add one in Contacts and try again.');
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
      promptContactClarification(proposal, responseText('Naam samajh nahi aaya. Saved contact ka naam saaf boliye, ya cancel boliye.', 'I could not match that name. Say the saved contact name clearly, or say Cancel.'));
    }
  }

  function startVoiceReminder(sourceText) {
    const parsed = window.ApnaSaharaAssistantCore.parseReminder(sourceText);
    if (parsed.error) {
      pendingProposal = null;
      confirmCard.classList.add('hidden');
      const error = parsed.error === 'That date and time have already passed.'
        ? responseText('Ye tareekh aur waqt nikal chuka hai. Koi aane wala waqt boliye.', 'That date and time have passed. Please choose a future time.')
        : parsed.error === 'That calendar date is invalid.'
          ? responseText('Ye tareekh sahi nahi lag rahi. Tareekh dobara boliye.', 'That calendar date is invalid. Please say another date.')
          : responseText('Waqt samajh nahi aaya. Sahi waqt dobara boliye.', parsed.error);
      addChatMessage(error, false);
      speakResponse(error);
      setMicState('error', error);
      return;
    }
    if (parsed.missing.length) {
      pendingProposal = { intent: 'SET_REMINDER', missingDetail: 'REMINDER_DETAILS', sourceText };
      const prompts = {
        time: responseText('Kis time ka reminder lagana hai?', 'What time should I set for this reminder?'),
        'time-of-day': responseText('Subah ya shaam? AM ya PM boliye.', 'Do you mean AM or PM? Please say morning, afternoon, evening, AM, or PM.'),
        title: responseText('Kis baat ka reminder lagana hai?', 'What should I call this reminder?'),
        date: responseText('Aaj ka ye time nikal chuka hai. Kal isi time ka reminder laga doon? Doosri tareekh chahiye to boliye.', 'That time has passed today. Should I use tomorrow, or another date?')
      };
      if (parsed.missing.includes('date')) {
        pendingProposal.missingDetail = 'REMINDER_DATE_CHOICE';
      }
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
    const prompt = responseText(`"${title}" ka reminder ${displayTime} ke liye laga doon? Haan ya nahi boliye.`, `Set the reminder "${title}" for ${displayTime}? Say yes or no.`);
    pendingProposal = {
      intent: 'SET_REMINDER', title, dueAt,
      action: () => {
        const result = saveReminder(title, dueAt);
        if (result.created) {
          const success = responseText(`"${title}" ka reminder ${new Date(dueAt).toLocaleString()} ke liye save ho gaya. Notification ke liye page khula rehna chahiye.`, `Saved "${title}" for ${new Date(dueAt).toLocaleString()}. This page must remain open for notifications.`);
          setFeedback(success);
          addChatMessage(success, false);
          speakResponse(responseText(`Reminder ${new Date(dueAt).toLocaleString()} ke liye save ho gaya.`, `Reminder saved for ${new Date(dueAt).toLocaleString()}.`));
        } else {
          const failure = result.error
            ? responseText('Reminder is browser mein save nahi ho paaya. Browser storage check karein.', 'The reminder could not be saved in this browser. Check browser storage.')
            : responseText('Isi waqt ka ye reminder pehle se maujood hai.', 'That reminder is already saved for this exact time.');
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
    document.getElementById('whatsappFallbackNote').classList.add('hidden');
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
      const prompt = responseText(`${resolvedContact.name} ko kya message bhejna hai?`, `What message should I prepare for ${resolvedContact.name}?`);
      promptContactClarification({ intent: 'WHATSAPP_MESSAGE', missingDetail: 'MESSAGE', recipientName: resolvedContact.name, resolvedContact }, prompt);
      return;
    }
    messageBody = window.ApnaSaharaAssistantCore.generateMessage(messageBody, resolvedContact.name);
    const messageEditor = document.getElementById('whatsappMessagePreview');
    const messageEditorLabel = document.getElementById('whatsappMessageEditor');
    messageEditor.value = messageBody;
    messageEditorLabel.classList.remove('hidden');
    const whatsappUrl = window.ApnaSaharaAssistantCore.getWhatsAppHandoff(resolvedContact, messageBody);
    const hasConfiguredWhatsAppNumber = Boolean(whatsappUrl);
    const prompt = hasConfiguredWhatsAppNumber
      ? responseText(`${resolvedContact.name} ke liye message dekhein aur edit karein: "${messageBody}". Confirm karne par WhatsApp khulega; Send aap khud dabayenge.`, `Review or edit this message for ${resolvedContact.name}: "${messageBody}". Confirm to open WhatsApp; you must tap Send yourself.`)
      : responseText(`${resolvedContact.name} ke liye demo message dekhein: "${messageBody}". Confirm karne par sirf browser mein preview save hoga; message nahi bheja jayega.`, `Review this demo message for ${resolvedContact.name}: "${messageBody}". Confirm to save an in-browser preview only; nothing will be sent.`);
    addChatMessage(`Message preview • To: ${resolvedContact.name} • ${messageBody}`, false);
    pendingProposal = {
      intent: 'WHATSAPP_MESSAGE', recipient: resolvedContact.name,
      message: messageBody, phone: resolvedContact.phone,
      action: () => {
        const finalMessage = messageEditor.value.trim() || messageBody;
        const finalUrl = window.ApnaSaharaAssistantCore.getWhatsAppHandoff(resolvedContact, finalMessage);
        appState = 'executing';
        if (finalUrl) {
          const bubble = addChatMessage(responseText(`WhatsApp kholne ke liye neeche dabaiye. Message bhejne ke liye WhatsApp mein Send aapko dabana hoga.`, `Tap below to open WhatsApp. You must tap Send inside WhatsApp to send the message.`), false);
          const link = document.createElement('a');
          link.href = finalUrl;
          link.target = '_blank';
          link.rel = 'noopener noreferrer';
          link.textContent = responseText('WhatsApp kholiye', 'Open WhatsApp');
          bubble.appendChild(document.createElement('br'));
          bubble.appendChild(link);
          document.getElementById('whatsappFallbackNote').classList.remove('hidden');
        } else {
          const conversations = getStoredConversations();
          conversations.push({ id: makeId(), contactId: resolvedContact.id || resolvedContact.recordId, contactName: resolvedContact.name, message: finalMessage, createdAt: new Date().toISOString(), status: 'demo-preview-only' });
          localStorage.setItem('apna_sahara_web_conversations', JSON.stringify(conversations));
          renderConversations();
          addChatMessage(responseText(`${resolvedContact.name} ke liye demo preview save hua. Koi message nahi bheja gaya.`, `Saved an in-browser demo preview for ${resolvedContact.name}. No message was sent.`), false);
        }
        messageEditorLabel.classList.add('hidden');
        speakResponse(finalUrl
          ? responseText('Preview taiyar hai. WhatsApp kholkar message check karein aur Send khud dabaiye.', 'The preview is ready. Review it in WhatsApp and tap Send yourself.')
          : responseText('Demo preview taiyar hai. Koi message nahi bheja gaya.', 'The demo preview is ready. No message was sent.'));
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
      ? responseText(`${resolvedContact.name} ko ${resolvedContact.phone} par call karne ke liye dialer kholoon? Haan ya nahi boliye.`, `Open the dialer for ${resolvedContact.name} at ${resolvedContact.phone}? Say yes or no.`)
      : responseText(`${resolvedContact.name} demo contact hai. Sirf demo call screen kholoon? Koi call nahi lagegi.`, `${resolvedContact.name} is a demo contact. Open the demo call screen? No call will be placed.`);
    pendingProposal = {
      intent: 'CALL', recipient: resolvedContact.name, phone: resolvedContact.phone,
      action: () => {
        if (callTarget) {
          const panel = document.getElementById('callDemoPanel');
          const content = document.getElementById('callDemoContent');
          content.replaceChildren();
          const text = document.createElement('p');
          text.textContent = responseText(`${resolvedContact.name}: ${resolvedContact.phone}. Call lagane ke liye dialer link dabaiye.`, `${resolvedContact.name}: ${resolvedContact.phone}. Tap the dialer link to place the call.`);
          const link = document.createElement('a');
          link.href = callTarget;
          link.textContent = responseText('Phone dialer kholiye', 'Open phone dialer');
          content.append(text, link);
          document.getElementById('callDemoTitle').textContent = 'Configured call handoff';
          panel.classList.remove('hidden');
          addChatMessage(responseText(`${resolvedContact.name} ke liye dialer taiyar hai. Call karne ke liye link dabaiye.`, `The dialer is ready for ${resolvedContact.name}. Tap the link to place the call.`), false);
        } else {
          showCallDemo(resolvedContact);
        }
        appState = 'idle';
        setMicState('success', responseText('Call preview taiyar hai', 'Call preview is ready'));
      }
    };
    showConfirmation(prompt);
    speakResponse(prompt, autoStartMicForConfirmation);
  }

  function showConfirmation(prompt) {
    confirmPrompt.textContent = prompt;
    confirmCard.classList.remove('hidden');
    appState = 'awaiting_confirmation';
    setMicState('awaiting-confirmation', responseText('Awaaz se haan/nahi boliye, ya button dabaiye.', 'Say yes or no, or choose a button.'));
  }

  function confirmPendingAction(confirmed, wasCancelled = false) {
    const proposal = pendingProposal;
    if (!proposal) return;
    if (confirmed && proposal.intent === 'WHATSAPP_MESSAGE') {
      const editedMessage = document.getElementById('whatsappMessagePreview').value.trim();
      if (!editedMessage) {
        const prompt = responseText('Message khaali hai. Pehle message likhiye.', 'The message is empty. Enter a message before continuing.');
        confirmPrompt.textContent = prompt;
        speakResponse(prompt, autoStartMicForConfirmation);
        return;
      }
      proposal.message = editedMessage;
    }
    pendingProposal = null;
    confirmCard.classList.add('hidden');
    document.getElementById('whatsappMessageEditor').classList.add('hidden');
    if (confirmed && typeof proposal.action === 'function') {
      appState = 'executing';
      proposal.action();
      if (appState === 'executing') appState = 'idle';
      if (!speechActive) setMicState('success', responseText('Kaam ho gaya', 'Action completed'));
      return;
    }
    appState = 'idle';
    const response = confirmed
      ? responseText('Is kaam ke liye zaroori jaankari nahi mili, isliye kuch nahi kiya.', 'The action is missing required details, so nothing was done.')
      : wasCancelled ? responseText('Theek hai, cancel kar diya. Aage nahi badhunga.', 'Cancelled. I will not continue that action.') : responseText('Theek hai, ye kaam nahi karunga.', 'Okay. I will not do that.');
    addChatMessage(response, false);
    speakResponse(response);
    setMicState('idle', 'Mujhse Bolein...');
  }

  function askConfirmationAgain() {
    const prompt = responseText('Samajh nahi aaya. Haan, nahi, ya cancel boliye.', 'I did not understand. Please say yes, no, or cancel.');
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

  function responseText(hinglish, english) {
    return conversationStyle === 'en' ? english : hinglish;
  }

  function isConversationStop(text) {
    return /^(?:stop|ruk ja|ruk jao|ruko|band karo|रुक जा|रुक जाओ|रुको|बंद करो)$/u.test(window.ApnaSaharaAssistantCore.normalize(text));
  }

  function extractRecipientAndMessage(rawText) {
    return {
      recipient: window.ApnaSaharaAssistantCore.extractRecipient(rawText) || null,
      message: window.ApnaSaharaAssistantCore.extractMessage(rawText) || null
    };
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
    message.textContent = responseText(`${contact.name} demo contact hai aur number set nahi hai. Koi call nahi lagi.`, `${contact.name} is a demo contact with no configured number. No call was placed.`);
    content.appendChild(message);
    panel.classList.remove('hidden');
    addChatMessage(responseText(`${contact.name} ka demo call preview khola. Koi call nahi lagi.`, `Opened the in-app demo call preview for ${contact.name}. No call was placed.`), false);
    speakResponse(responseText('Demo call preview khula. Koi call nahi lagi.', 'Demo call preview opened. No call was placed.'));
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
    const message = responseText('Emergency help ke instructions dikhaye gaye. Koi SOS alert ya location nahi bheji gayi.', 'Emergency help instructions are shown. No SOS alert or location was sent.');
    addChatMessage(message, false);
    speakResponse(message);
  }

  function cancelReminderCommand() {
    const active = getSavedReminders().filter(item => item.status !== 'completed');
    if (!active.length) {
      const message = responseText('Hataane ke liye koi active reminder nahi hai.', 'There are no active reminders to cancel.');
      addChatMessage(message, false);
      speakResponse(message);
      return;
    }
    if (active.length === 1) {
      proposeReminderCancellation(active[0]);
      return;
    }
    pendingProposal = { intent: 'CANCEL_REMINDER', missingDetail: 'REMINDER_CANCELLATION', reminders: active };
    const prompt = responseText(`Kaunsa reminder hataana hai? ${active.map(item => item.title).join(', ')}. Uska naam boliye.`, `Which reminder should I remove? ${active.map(item => item.title).join(', ')}. Say its title.`);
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
      const prompt = matches.length
        ? responseText('Is naam ke kai reminder hain. List se sahi wala edit ya delete karein.', 'More than one reminder has that title. Please edit or delete it from the list.')
        : responseText(`Reminder samajh nahi aaya. Inmein se ek naam boliye: ${proposal.reminders.map(item => item.title).join(', ')}.`, `I could not identify one reminder. Say one of these titles: ${proposal.reminders.map(item => item.title).join(', ')}.`);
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
    const prompt = responseText(`"${item.title}" reminder hata doon? Haan ya nahi boliye.`, `Remove the reminder "${item.title}"? Say yes or no.`);
    pendingProposal = { intent: 'CANCEL_REMINDER', action: () => {
      deleteReminder(item.id);
      setFeedback(`Removed reminder: ${item.title}.`);
      addChatMessage(responseText(`"${item.title}" reminder hata diya.`, `Removed reminder: ${item.title}.`), false);
      speakResponse(responseText('Reminder hata diya.', 'Reminder removed.'));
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
    speechActive = true;
    const finish = () => {
      if (finished || generation !== speechGeneration) return;
      finished = true;
      speechActive = false;
      const waiting = Boolean(pendingProposal);
      const state = waiting ? 'awaiting-confirmation' : 'idle';
      const label = waiting
        ? responseText('Awaaz se jawab dijiye ya button dabaiye.', 'Say your answer or choose a button.')
        : responseText('Boliye, main sun raha hoon.', 'Ready for your next command.');
      setMicState(state, label);
      onEndCallback?.();
      if (voiceSessionActive) scheduleRecognitionRestart(350);
    };
    setMicState('speaking', responseText('Bol raha hoon...', 'Speaking...'));
    if ('speechSynthesis' in window) {
      window.speechSynthesis.cancel();
      const utterance = new SpeechSynthesisUtterance(text);
      utterance.lang = conversationStyle === 'en' ? 'en-IN' : 'hi-IN';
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
