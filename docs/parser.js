/* Local entry parser and distress check.
 * Mirrors app/src/main/java/com/khoryz666/waypoint/domain/LocalEntryParser.kt and Distress.kt.
 * Dependency-free; works in a browser (window.WaypointParser) and Node (module.exports).
 */
(function (root, factory) {
  if (typeof module === 'object' && module.exports) module.exports = factory();
  else root.WaypointParser = factory();
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';

  var RULES = {
    FOCUS_MINUTES: [1, 600],
    SLEEP_MINUTES: [60, 960],
    GOAL_TITLE_LENGTH: [1, 80],
    SPENDING_MINOR: [1, 100000000]
  };

  function inRange(value, range) {
    return value !== null && value !== undefined && value >= range[0] && value <= range[1];
  }

  function parseIsoDate(iso) {
    var parts = iso.split('-').map(Number);
    return new Date(Date.UTC(parts[0], parts[1] - 1, parts[2]));
  }

  function isoDate(date) {
    return date.toISOString().slice(0, 10);
  }

  function addDays(iso, days) {
    var d = parseIsoDate(iso);
    d.setUTCDate(d.getUTCDate() + days);
    return isoDate(d);
  }

  function localToday() {
    var now = new Date();
    var m = String(now.getMonth() + 1).padStart(2, '0');
    var d = String(now.getDate()).padStart(2, '0');
    return now.getFullYear() + '-' + m + '-' + d;
  }

  function to24(hour, minute, ap) {
    if (hour === null || minute === null || minute < 0 || minute > 59) return null;
    if (ap === 'am' || ap === 'pm') {
      if (hour < 1 || hour > 12) return null;
      var h = hour % 12;
      if (ap === 'pm') h += 12;
      return h * 60 + minute;
    }
    if (hour < 0 || hour > 23) return null;
    return hour * 60 + minute;
  }

  function hhmm(total) {
    return String(Math.floor(total / 60)).padStart(2, '0') + ':' + String(total % 60).padStart(2, '0');
  }

  function toMinor(text) {
    var parts = text.split('.');
    if (!/^\d+$/.test(parts[0])) return null;
    var whole = Number(parts[0]);
    var cents = 0;
    if (parts.length === 1) cents = 0;
    else if (parts.length === 2) {
      if (!/^\d+$/.test(parts[1])) return null;
      cents = Number(parts[1].padEnd(2, '0'));
    } else return null;
    return whole * 100 + cents;
  }

  function fieldsOf(entry) {
    var out = {};
    if (entry.type === 'goal') {
      out.title = entry.title === null || entry.title === undefined ? '' : entry.title;
    } else if (entry.type === 'focus') {
      if (entry.minutes !== null && entry.minutes !== undefined) out.minutes = entry.minutes;
      if (entry.title !== null && entry.title !== undefined) out.title = entry.title;
    } else if (entry.type === 'spending') {
      if (entry.amountMinor !== null && entry.amountMinor !== undefined) out.amountMinor = entry.amountMinor;
      if (entry.note !== null && entry.note !== undefined) out.note = entry.note;
      if (entry.date !== null && entry.date !== undefined) out.date = entry.date;
    } else if (entry.type === 'sleep') {
      if (entry.minutes !== null && entry.minutes !== undefined) out.minutes = entry.minutes;
      if (entry.bed !== null && entry.bed !== undefined) out.bed = entry.bed;
      if (entry.wake !== null && entry.wake !== undefined) out.wake = entry.wake;
      if (entry.date !== null && entry.date !== undefined) out.date = entry.date;
    }
    return out;
  }

  function goalCandidate(text, raw) {
    var m = /^goal\b\s*:?\s*(.*)$/i.exec(text);
    if (!m) return null;
    var title = m[1].trim();
    var entry = { type: 'goal', title: title, raw: raw };
    var issues = [];
    if (title.length === 0) issues.push('missing_field');
    if (title.length > RULES.GOAL_TITLE_LENGTH[1]) issues.push('out_of_range');
    return { type: 'goal', entry: entry, issues: issues };
  }

  function durationMinutes(text) {
    var hm = /\b(\d+)\s*h(?:rs?|ours?)?\s*(?:(\d+)\s*m(?:ins?|inutes?)?)?/i.exec(text);
    var monly = /\b(\d+)\s*m(?:ins?|inutes?)?\b/i.exec(text);
    if (hm) {
      var h = Number(hm[1]);
      var m = hm[2] ? Number(hm[2]) : 0;
      if (!isFinite(h) || !isFinite(m)) return null;
      return h * 60 + m;
    }
    if (monly) {
      var n = Number(monly[1]);
      return isFinite(n) ? n : null;
    }
    return null;
  }

  var SLEEP_WORDS = /\b(sleep|slept|sleeping|bed|bedtime|woke|wake)\b/i;

  function sleepCandidate(text, date, raw) {
    var lower = text.toLowerCase();
    if (!SLEEP_WORDS.test(lower)) return null;

    var range = /(\d{1,2})(?::(\d{2}))?\s*(am|pm)?\s*(?:to|until|-|–)\s*(\d{1,2})(?::(\d{2}))?\s*(am|pm)?/i.exec(text);
    if (range) {
      var bh = range[1] === undefined ? null : Number(range[1]);
      var bmText = range[2] || '0';
      var bm = /^\d+$/.test(bmText) ? Number(bmText) : null;
      var bap = (range[3] || '').toLowerCase();
      var wh = range[4] === undefined ? null : Number(range[4]);
      var wmText = range[5] || '0';
      var wm = /^\d+$/.test(wmText) ? Number(wmText) : null;
      var wap = (range[6] || '').toLowerCase();
      var issues = [];
      var bedMin = to24(bh, bm, bap);
      var wakeMin = to24(wh, wm, wap);
      if (bedMin === null || wakeMin === null) {
        return {
          type: 'sleep',
          entry: { type: 'sleep', date: date, raw: raw },
          issues: ['missing_field']
        };
      }
      var total = (((wakeMin - bedMin) % 1440) + 1440) % 1440;
      if (!inRange(total, RULES.SLEEP_MINUTES)) issues.push('out_of_range');
      return {
        type: 'sleep',
        entry: {
          type: 'sleep',
          minutes: total,
          date: date,
          bed: hhmm(bedMin),
          wake: hhmm(wakeMin),
          raw: raw
        },
        issues: issues
      };
    }

    var totalMin = durationMinutes(text);
    if (totalMin === null) {
      return {
        type: 'sleep',
        entry: { type: 'sleep', date: date, raw: raw },
        issues: ['missing_field']
      };
    }
    return {
      type: 'sleep',
      entry: { type: 'sleep', minutes: totalMin, date: date, raw: raw },
      issues: inRange(totalMin, RULES.SLEEP_MINUTES) ? [] : ['out_of_range']
    };
  }

  function focusCandidate(text, raw) {
    var lower = text.toLowerCase();
    if (SLEEP_WORDS.test(lower)) return null;
    if (/(rm|myr|usd|sgd|eur|gbp|\$|€|£)\s*\d/i.test(text)) return null;
    var token = /\b(\d+)\s*(h|hr|hrs|hour|hours|m|min|mins|minute|minutes)\b/gi;
    if (!/(?:\b(\d+)\s*(?:h|hr|hrs|hour|hours|m|min|mins|minute|minutes)\b)/i.test(text)) return null;
    var minutes = 0;
    var rest = text;
    var match;
    token.lastIndex = 0;
    while ((match = token.exec(text)) !== null) {
      var n = Number(match[1]);
      var unit = match[2].toLowerCase();
      minutes += unit.charAt(0) === 'h' ? n * 60 : n;
      rest = rest.replace(match[0], ' ');
    }
    rest = rest.replace(/\b(focused|focus|worked on|worked|spent|did|for|on|about|of)\b/gi, ' ');
    var title = rest.replace(/\s+/g, ' ').trim().replace(/^[:,.;]+|[:,.;]+$/g, '');
    var issues = [];
    if (title.length === 0) issues.push('missing_field');
    if (!inRange(minutes, RULES.FOCUS_MINUTES)) issues.push('out_of_range');
    if (title.length > 120) issues.push('out_of_range');
    return {
      type: 'focus',
      entry: { type: 'focus', title: title, minutes: minutes, raw: raw },
      issues: issues
    };
  }

  function spendingCandidate(text, date, raw) {
    var currency = /(?:^|\s)(rm|myr|usd|sgd|eur|gbp)\s*(\d+(?:\.\d{1,2})?)|(?<!\w)(\$|€|£)\s*(\d+(?:\.\d{1,2})?)/i;
    var cur = currency.exec(text);
    if (cur) {
      var amountText = cur[2] || cur[4];
      var minor = toMinor(amountText);
      var note = (text.slice(0, cur.index) + text.slice(cur.index + cur[0].length)).trim();
      note = note.replace(/^(?:spent|paid|cost)\b\s*/i, '');
      note = note.replace(/\bon\b\s*/i, '');
      note = note.trim().replace(/^[.,-]+|[.,-]+$/g, '');
      var issues = [];
      if (minor === null || !inRange(minor, RULES.SPENDING_MINOR)) issues.push('out_of_range');
      if (note.length > 80) issues.push('out_of_range');
      return {
        type: 'spending',
        entry: {
          type: 'spending',
          note: note.length ? note : null,
          amountMinor: minor,
          date: date,
          raw: raw
        },
        issues: issues
      };
    }
    var signed = /^-\s*(\d+(?:\.\d{1,2})?)(?:\s+(.*))?$/.exec(text);
    if (signed) {
      var sMinor = toMinor(signed[1]);
      var sNote = (signed[2] || '').trim();
      var sIssues = sMinor === null || !inRange(sMinor, RULES.SPENDING_MINOR) ? ['out_of_range'] : [];
      return {
        type: 'spending',
        entry: {
          type: 'spending',
          note: sNote.length ? sNote : null,
          amountMinor: sMinor,
          date: date,
          raw: raw
        },
        issues: sIssues
      };
    }
    var bare = /^([A-Za-z][A-Za-z\s]*?)\s+(\d+(?:\.\d{1,2})?)$/.exec(text);
    if (bare) {
      var bMinor = toMinor(bare[2]);
      var bNote = bare[1].trim();
      var bIssues = ['amount_without_currency'];
      if (bMinor === null || !inRange(bMinor, RULES.SPENDING_MINOR)) bIssues.push('out_of_range');
      return {
        type: 'spending',
        entry: {
          type: 'spending',
          note: bNote.length ? bNote : null,
          amountMinor: bMinor,
          date: date,
          raw: raw
        },
        issues: bIssues
      };
    }
    return null;
  }

  /**
   * Parse one line like LocalEntryParser.parse.
   * options.today is a YYYY-MM-DD date; defaults to the local browser/Node date.
   */
  function parseEntry(rawInput, options) {
    var raw = rawInput === null || rawInput === undefined ? '' : String(rawInput);
    var trimmed = raw.trim();
    if (trimmed.length === 0) {
      return { result: 'unparsed', type: null, fields: {}, raw: raw, entry: null };
    }
    var opts = options || {};
    var today = opts.today || localToday();
    var lower = trimmed.toLowerCase();
    var date = today;
    var body = trimmed;
    if (lower.indexOf('yesterday ') === 0) {
      date = addDays(today, -1);
      body = trimmed.substring(trimmed.indexOf(' ') + 1).trim();
    } else if (lower.indexOf('today ') === 0) {
      body = trimmed.substring(trimmed.indexOf(' ') + 1).trim();
    }

    var found = [];
    [goalCandidate(body, raw), sleepCandidate(body, date, raw), focusCandidate(body, raw), spendingCandidate(body, date, raw)]
      .forEach(function (candidate) {
        if (candidate) found.push(candidate);
      });

    if (found.length === 0) {
      return { result: 'unparsed', type: null, fields: {}, raw: raw, entry: null };
    }
    if (found.length > 1) {
      var first = found[0];
      return {
        result: 'uncertain',
        type: first.type,
        candidates: found.map(function (c) { return c.type; }),
        reason: 'multiple_types',
        fields: fieldsOf(first.entry),
        raw: raw,
        entry: first.entry
      };
    }
    var only = found[0];
    if (only.issues.length === 0) {
      return {
        result: 'confident',
        type: only.type,
        fields: fieldsOf(only.entry),
        raw: raw,
        entry: only.entry
      };
    }
    return {
      result: 'uncertain',
      type: only.type,
      candidates: [only.type],
      reason: only.issues[0],
      fields: fieldsOf(only.entry),
      raw: raw,
      entry: only.entry
    };
  }

  var DISTRESS_PATTERNS = [
    /\b(kill|killing)\s+my\s*self\b/,
    /\bwant(?:ed)?\s+to\s+die\b/,
    /\b(?:going|gonna|plan(?:ning)?)\s+to\s+die\b/,
    /\bend\s+(?:my|it)\s*(?:life|all)?\b/,
    /\bsuicid(?:e|al)\b/,
    /\bhurt\s+my\s*self\b/,
    /\bno\s+reason\s+to\s+live\b/,
    /\bdon'?t\s+want\s+to\s+(?:live|be\s+here)\b/,
    /\b(?:nak|mahu|ingin)\s+(?:mati|bunuh\s+diri)\b/,
    /\btak\s+(?:nak|mahu)\s+hidup\b/,
    /\bbunuh\s+diri\b/,
    /\bpenat\s+(?:nak|mahu)?\s*hidup\b/,
    /想死|不想活|活着没意思|活著沒意思|自杀|自殺|结束生命|結束生命|了结自己|了結自己|伤害自己|傷害自己/
  ];

  var UNSURE_PATTERNS = [
    /\bcan'?t\s+(?:go\s+on|do\s+this\s+anymore|take\s+it\s+anymore)\b/,
    /\bdon'?t\s+want\s+to\s+be\s+here\b/,
    /\btired\s+of\s+living\b/,
    /\bno\s+point\s+(?:in\s+living|anymore)\b/,
    /\bbetter\s+off\s+without\s+me\b/,
    /\bpenat\s+(?:sangat|dengan\s+hidup)\b/,
    /\btak\s+mahu\s+teruskan\b/,
    /撑不下去|撐不下去|活着好累|活著好累|不想存在/
  ];

  function distressCheck(text) {
    var t = String(text || '').toLowerCase();
    return DISTRESS_PATTERNS.some(function (re) { return re.test(t); });
  }

  function careDecision(text) {
    if (distressCheck(text)) return 'distress';
    var t = String(text || '').toLowerCase();
    return UNSURE_PATTERNS.some(function (re) { return re.test(t); }) ? 'unsure' : 'clear';
  }

  function shouldOpenHardDay(text) {
    return careDecision(text) !== 'clear';
  }

  return {
    RULES: RULES,
    parseEntry: parseEntry,
    distressCheck: distressCheck,
    careDecision: careDecision,
    shouldOpenHardDay: shouldOpenHardDay,
    toMinor: toMinor,
    localToday: localToday,
    addDays: addDays
  };
});
