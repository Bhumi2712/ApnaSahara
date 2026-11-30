(function (root) {
  function createReminderStore(storage, key = 'apna_sahara_web_reminders', makeId = defaultId) {
    function all() {
      try {
        const value = JSON.parse(storage.getItem(key) || '[]');
        if (!Array.isArray(value)) return [];
        return value.map(item => {
          if (item && item.dueAt) return { status: 'active', ...item };
          // Preserve reminders from the former time-only format without inventing a date.
          return item && typeof item === 'object'
            ? { ...item, status: item.status || 'active', needsScheduleReview: true }
            : null;
        }).filter(Boolean);
      } catch (_) {
        return [];
      }
    }
    function save(items) {
      storage.setItem(key, JSON.stringify(items));
      return items;
    }
    function add({ title, dueAt }) {
      const items = all();
      const duplicate = items.find(item => item.status === 'active' && item.title.trim().toLowerCase() === title.trim().toLowerCase() && item.dueAt === dueAt);
      if (duplicate) return { created: false, reminder: duplicate };
      const reminder = { id: makeId(), title: title.trim(), dueAt, status: 'active', createdAt: new Date().toISOString() };
      save([...items, reminder]);
      return { created: true, reminder };
    }
    function update(id, changes) {
      let found = null;
      const items = all().map(item => {
        if (String(item.id) !== String(id)) return item;
        found = { ...item, ...changes, id: item.id };
        if (changes.title) found.title = changes.title.trim();
        delete found.needsScheduleReview;
        return found;
      });
      if (found) save(items);
      return found;
    }
    function remove(id) {
      const items = all();
      const remaining = items.filter(item => String(item.id) !== String(id));
      if (remaining.length === items.length) return false;
      save(remaining);
      return true;
    }
    function clear() { save([]); }
    function completeDue(now = Date.now()) {
      let count = 0;
      const items = all().map(item => {
        if (item.status === 'active' && item.dueAt && Date.parse(item.dueAt) <= now) {
          count++;
          return { ...item, status: 'completed', completedAt: new Date(now).toISOString() };
        }
        return item;
      });
      if (count) save(items);
      return { count, reminders: items.filter(item => item.status === 'completed' && Date.parse(item.completedAt) === now) };
    }
    return { all, add, update, remove, clear, completeDue };
  }

  function defaultId() {
    return typeof crypto !== 'undefined' && crypto.randomUUID
      ? crypto.randomUUID()
      : `${Date.now()}-${Math.random().toString(36).slice(2)}`;
  }

  root.ApnaSaharaReminderStore = { createReminderStore };
  if (typeof module !== 'undefined' && module.exports) module.exports = root.ApnaSaharaReminderStore;
})(globalThis);
