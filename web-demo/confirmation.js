(function (root) {
  const positive = new Set([
    'haan', 'han', 'haan ji', 'han ji', 'haanji', 'hanji', 'yes', 'yes please',
    'yeah', 'yep', 'ok', 'okay', 'confirm', 'please do', 'go ahead', 'yes do it', 'yes go ahead',
    'haan kar do', 'han kar do', 'haan bhej do', 'han bhej do',
    'theek hai', 'thik hai', 'kar do', 'kardo', 'bhej do', 'bhejdo', 'bilkul', 'sahi hai',
    'हाँ', 'हां', 'जी', 'जी हाँ', 'जी हां', 'ठीक है', 'कर दो', 'भेज दो', 'बिल्कुल', 'सही है'
  ]);
  const negative = new Set([
    'nahi', 'nahin', 'nhi', 'na', 'nahi chahiye', 'no', 'nope', 'no thanks', 'mat karo', 'rehne do',
    'नहीं', 'नही', 'ना', 'मत करो', 'रहने दो'
  ]);
  const cancellation = new Set([
    'cancel', 'cancel it', 'cancel karo', 'cancel kar do', 'stop', 'ruko', 'ruk jao', 'chhodo', 'chodo', 'रद्द', 'रद्द करो', 'कैंसिल', 'कैंसल', 'रुक जा', 'रुक जाओ', 'रुको', 'बंद करो', 'छोड़ो'
  ]);

  function normalize(text) {
    return String(text || '').normalize('NFKC').toLowerCase()
      .replace(/[’']/g, ' ')
      .replace(/[^\p{L}\p{N}\p{M}]+/gu, ' ')
      .replace(/\s+/g, ' ').trim();
  }

  function classify(text) {
    const normalized = normalize(text);
    if (cancellation.has(normalized)) return 'CANCEL';
    if (positive.has(normalized)) return 'YES';
    if (negative.has(normalized)) return 'NO';
    return 'AMBIGUOUS';
  }

  const api = { normalize, classify };
  root.ApnaSaharaConfirmation = api;
  if (typeof module !== 'undefined' && module.exports) module.exports = api;
})(globalThis);
