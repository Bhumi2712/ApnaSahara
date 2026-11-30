const test = require('node:test');
const assert = require('node:assert/strict');
const { createReminderStore } = require('../reminder-store.js');

function memoryStorage(initial = null) {
  const values = new Map(initial ? [['reminders', JSON.stringify(initial)]] : []);
  return {
    getItem: key => values.has(key) ? values.get(key) : null,
    setItem: (key, value) => values.set(key, String(value)),
    removeItem: key => values.delete(key)
  };
}

test('persists reminders, avoids duplicate schedules, edits and removes by stable id', () => {
  const storage = memoryStorage();
  let counter = 0;
  const store = createReminderStore(storage, 'reminders', () => `id-${++counter}`);
  const dueAt = '2026-12-01T10:00:00.000Z';
  const saved = store.add({ title: 'Medicine', dueAt });
  assert.equal(saved.created, true);
  assert.equal(store.add({ title: ' medicine ', dueAt }).created, false);
  assert.equal(createReminderStore(storage, 'reminders').all()[0].id, saved.reminder.id);
  assert.equal(store.update(saved.reminder.id, { title: 'Water' }).title, 'Water');
  assert.equal(store.remove(saved.reminder.id), true);
  assert.equal(store.all().length, 0);
});

test('moves due reminders to completed exactly once and preserves legacy records for review', () => {
  const legacy = [{ id: 7, title: 'Old reminder', time: '08:00 AM' }];
  const storage = memoryStorage(legacy);
  let counter = 0;
  const store = createReminderStore(storage, 'reminders', () => `id-${++counter}`);
  assert.equal(store.all()[0].needsScheduleReview, true);
  const saved = store.add({ title: 'Doctor', dueAt: '2026-12-01T10:00:00.000Z' }).reminder;
  const dueMs = Date.parse(saved.dueAt) + 1;
  assert.equal(store.completeDue(dueMs).count, 1);
  assert.equal(store.all().find(item => item.id === saved.id).status, 'completed');
  assert.equal(store.completeDue(dueMs).count, 0);
  assert.equal(store.all().find(item => item.id === 7).needsScheduleReview, true);
});
