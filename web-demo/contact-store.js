(function (root) {
  const demoContacts = {
    'demo-papa': { id: 'demo-papa', name: 'Papa (Demo)', aliases: ['Papa', 'पापा'], phone: '', isDemo: true },
    'demo-mama': { id: 'demo-mama', name: 'Mama (Demo)', aliases: ['Mama', 'मामा'], phone: '', isDemo: true },
    'demo-bhai': { id: 'demo-bhai', name: 'Bhai (Demo)', aliases: ['Bhai', 'भाई'], phone: '', isDemo: true },
    'demo-emergency': { id: 'demo-emergency', name: 'Emergency Contact (Demo)', aliases: ['Emergency Contact', 'आपातकालीन संपर्क'], phone: '', isEmergency: true, isDemo: true }
  };

  function createContactDirectory(storage, contactsKey = 'apna_sahara_web_contacts', seedKey = 'apna_sahara_web_demo_contacts_seeded') {
    function load() {
      try {
        const stored = storage.getItem(contactsKey);
        const decoded = stored ? JSON.parse(stored) : {};
        const contacts = decoded && typeof decoded === 'object' && !Array.isArray(decoded) ? decoded : {};
        if (storage.getItem(seedKey) !== 'true') {
          Object.entries(demoContacts).forEach(([id, contact]) => {
            if (!contacts[id]) contacts[id] = { ...contact, aliases: [...contact.aliases] };
          });
          save(contacts);
          storage.setItem(seedKey, 'true');
        }
        return contacts;
      } catch (_) {
        return Object.fromEntries(Object.entries(demoContacts).map(([id, contact]) => [id, { ...contact, aliases: [...contact.aliases] }]));
      }
    }

    function save(contacts) {
      storage.setItem(contactsKey, JSON.stringify(contacts));
    }

    return { load, save };
  }

  root.ApnaSaharaContactStore = { createContactDirectory };
  if (typeof module !== 'undefined' && module.exports) module.exports = root.ApnaSaharaContactStore;
})(globalThis);
