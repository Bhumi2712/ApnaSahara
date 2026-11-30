(function (root) {
  const demoContacts = {
    'demo-papa': { id: 'demo-papa', name: 'Papa (Demo)', aliases: ['Papa', 'पापा'], phone: '', isDemo: true },
    'demo-mama': { id: 'demo-mama', name: 'Mama (Demo)', aliases: ['Mama', 'मामा'], phone: '', isDemo: true },
    'demo-mumma': { id: 'demo-mumma', name: 'Mumma (Demo)', aliases: ['Mumma', 'Mummy', 'Mumma ji', 'मम्मा', 'मम्मी', 'माँ', 'मां'], phone: '', isDemo: true },
    'demo-bhai': { id: 'demo-bhai', name: 'Bhai (Demo)', aliases: ['Bhai', 'Bhaiya', 'भाई', 'भैया'], phone: '', isDemo: true },
    'demo-emergency': { id: 'demo-emergency', name: 'Emergency Contact (Demo)', aliases: ['Emergency Contact', 'आपातकालीन संपर्क'], phone: '', isEmergency: true, isDemo: true }
  };

  function createContactDirectory(storage, contactsKey = 'apna_sahara_web_contacts', seedKey = 'apna_sahara_web_demo_contacts_seeded') {
    const seedVersionKey = `${seedKey}_version`;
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
          storage.setItem(seedVersionKey, '2');
        } else if (Number(storage.getItem(seedVersionKey) || 1) < 2) {
          // Add the new, separate Mumma demo record once for existing demo users.
          // Do not reseed contacts they may have intentionally deleted.
          const mumma = demoContacts['demo-mumma'];
          if (mumma && !contacts[mumma.id]) contacts[mumma.id] = { ...mumma, aliases: [...mumma.aliases] };
          save(contacts);
          storage.setItem(seedVersionKey, '2');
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
