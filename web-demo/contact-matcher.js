(function (root) {
  const mummaAliases = new Set(['mumma', 'mummy', 'mamma', 'mom', 'mommy', 'mother', 'मम्मा', 'मम्मी', 'माँ', 'मां']);
  const mamaAliases = new Set(['mama', 'mamaji', 'mamu', 'मामा', 'मामाजी', 'मामू']);

  function normalize(value) {
    return String(value || '').normalize('NFKC').toLowerCase()
      .replace(/[\uFE00-\uFE0F\u20E3]/g, '')
      .replace(/[^\p{L}\p{N}\p{M}]+/gu, ' ')
      .replace(/\s+/g, ' ').trim();
  }

  function family(value) {
    if (mummaAliases.has(value)) return 'mumma';
    if (mamaAliases.has(value)) return 'mama';
    return null;
  }

  function similarity(left, right) {
    const a = Array.from(left), b = Array.from(right);
    const row = Array.from({ length: b.length + 1 }, (_, index) => index);
    for (let i = 1; i <= a.length; i++) {
      let diagonal = row[0];
      row[0] = i;
      for (let j = 1; j <= b.length; j++) {
        const above = row[j];
        row[j] = Math.min(row[j] + 1, row[j - 1] + 1, diagonal + (a[i - 1] === b[j - 1] ? 0 : 1));
        diagonal = above;
      }
    }
    return 1 - row[b.length] / Math.max(a.length, b.length, 1);
  }

  function score(query, names) {
    const normalizedQuery = normalize(query);
    if (!normalizedQuery) return 0;
    const tokens = normalizedQuery.split(' ').filter(Boolean);
    const normalizedNames = (names || []).map(normalize).filter(Boolean);
    if (normalizedNames.includes(normalizedQuery)) return 1;
    const queryFamily = tokens.length === 1 ? family(normalizedQuery) : null;
    if (queryFamily) return normalizedNames.some(name => name.split(' ').some(token => family(token) === queryFamily)) ? 0.94 : 0;
    if (tokens.some(family) || normalizedNames.some(name => name.split(' ').some(family))) return 0;

    let best = 0;
    normalizedNames.forEach(name => {
      const nameTokens = name.split(' ').filter(Boolean);
      if (nameTokens.includes(normalizedQuery)) best = Math.max(best, 0.96);
      else if (name.startsWith(normalizedQuery) || nameTokens.some(token => token.startsWith(normalizedQuery))) best = Math.max(best, 0.86);
      else nameTokens.forEach(token => { best = Math.max(best, similarity(normalizedQuery, token) * 0.92); });
    });
    return best;
  }

  function resolve(query, contacts, preferExact) {
    if (!normalize(query)) return { kind: 'NONE', candidates: [] };
    const ranked = (contacts || []).map(contact => ({
      ...contact,
      confidence: score(query, contact.names || [contact.name])
    })).filter(contact => contact.confidence >= 0.62).sort((a, b) => b.confidence - a.confidence);
    const exact = ranked.filter(contact => contact.confidence === 1);
    if (preferExact && exact.length === 1) return { kind: 'EXACT', contact: exact[0], candidates: exact };
    if (preferExact && exact.length > 1) return { kind: 'AMBIGUOUS', candidates: exact };
    const plausible = ranked.filter(contact => contact.confidence >= 0.72);
    if (plausible.length > 1) return { kind: 'AMBIGUOUS', candidates: plausible };
    if (!ranked.length) return { kind: 'NONE', candidates: [] };
    if (exact.length === 1) return { kind: 'EXACT', contact: exact[0], candidates: exact };
    const best = ranked[0];
    return best.confidence >= 0.84
      ? { kind: 'HIGH', contact: best, candidates: [best] }
      : { kind: 'CLOSE', contact: best, candidates: [best] };
  }

  const api = { normalize, score, resolve };
  root.ApnaSaharaContactMatcher = api;
  if (typeof module !== 'undefined' && module.exports) module.exports = api;
})(globalThis);
