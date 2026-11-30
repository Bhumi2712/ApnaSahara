const test = require('node:test');
const assert = require('node:assert/strict');
const { createContactDirectory } = require('../contact-store.js');
const matcher = require('../contact-matcher.js');

function memoryStorage(initial = {}) {
  const values = new Map(Object.entries(initial));
  return {
    getItem: key => values.has(key) ? values.get(key) : null,
    setItem: (key, value) => values.set(key, String(value)),
    removeItem: key => values.delete(key)
  };
}

test('seeds local demo contacts without replacing existing user contacts', () => {
  const original = { id: 'user-1', name: 'Papa', phone: '9912345678' };
  const storage = memoryStorage({ apna_sahara_web_contacts: JSON.stringify({ 'user-1': original }) });
  const contacts = createContactDirectory(storage).load();
  assert.deepEqual(contacts['user-1'], original);
  assert.equal(contacts['demo-papa'].aliases.includes('पापा'), true);
  assert.equal(contacts['demo-mama'].aliases.includes('मामा'), true);
  assert.equal(contacts['demo-mumma'].aliases.includes('Mummy'), true);
  assert.equal(contacts['demo-bhai'].aliases.includes('भाई'), true);
  assert.equal(contacts['demo-bhai'].aliases.includes('Bhaiya'), true);
  assert.equal(contacts['demo-emergency'].isEmergency, true);
  const matchable = Object.values(contacts).map(contact => ({ ...contact, names: [contact.name, ...(contact.aliases || [])] }));
  assert.equal(matcher.resolve('भैया', matchable).contact.id, 'demo-bhai');
  assert.equal(matcher.resolve('मम्मी', matchable).contact.id, 'demo-mumma');
  assert.equal(matcher.resolve('मामा', matchable).contact.id, 'demo-mama');
});

test('persists contact add, edit and delete without re-seeding deleted demos', () => {
  const storage = memoryStorage();
  const directory = createContactDirectory(storage);
  const contacts = directory.load();
  contacts['custom-1'] = { id: 'custom-1', name: 'Asha', phone: '', isDemo: false };
  directory.save(contacts);

  const reloaded = createContactDirectory(storage).load();
  assert.equal(reloaded['custom-1'].name, 'Asha');
  reloaded['custom-1'] = { ...reloaded['custom-1'], name: 'Asha Devi', phone: '919876543210' };
  delete reloaded['demo-bhai'];
  directory.save(reloaded);

  const afterEdit = createContactDirectory(storage).load();
  assert.equal(afterEdit['custom-1'].name, 'Asha Devi');
  assert.equal(afterEdit['custom-1'].phone, '919876543210');
  assert.equal(afterEdit['demo-bhai'], undefined);
});

test('adds the new Mumma demo once to older directories without restoring deleted contacts', () => {
  const papa = { id: 'demo-papa', name: 'My edited Papa', phone: '919111111111', isDemo: true };
  const storage = memoryStorage({
    apna_sahara_web_contacts: JSON.stringify({ 'demo-papa': papa, 'demo-mama': { id: 'demo-mama', name: 'Mama (Demo)', phone: '' } }),
    apna_sahara_web_demo_contacts_seeded: 'true'
  });
  const contacts = createContactDirectory(storage).load();
  assert.deepEqual(contacts['demo-papa'], papa);
  assert.equal(contacts['demo-mumma'].name, 'Mumma (Demo)');
  assert.equal(contacts['demo-bhai'], undefined);
});
