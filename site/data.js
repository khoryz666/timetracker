/* Waypoint twin data layer: browser storage, local calculations and sample data.
 * No framework, no network. Mirrors the finished Android rules in plain JS.
 */
(function (root) {
  'use strict';

  var P = root.WaypointParser;
  var STORE_KEY = 'waypointTwinDataV1';

  var NUMBER_WORDS = [
    'zero', 'one', 'two', 'three', 'four', 'five', 'six', 'seven', 'eight', 'nine', 'ten',
    'eleven', 'twelve', 'thirteen', 'fourteen', 'fifteen', 'sixteen', 'seventeen', 'eighteen', 'nineteen', 'twenty'
  ];
  var MONTHS = [
    'January', 'February', 'March', 'April', 'May', 'June',
    'July', 'August', 'September', 'October', 'November', 'December'
  ];
  var SHORT_WEEKDAYS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
  var LONG_WEEKDAYS = ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];
  var SHORT_MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

  function parseIso(iso) {
    var p = String(iso).slice(0, 10).split('-').map(Number);
    return new Date(Date.UTC(p[0], p[1] - 1, p[2]));
  }
  function isoOf(date) {
    return date.toISOString().slice(0, 10);
  }
  function todayIso() {
    var d = new Date();
    return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0');
  }
  function addDays(iso, n) {
    var d = parseIso(iso);
    d.setUTCDate(d.getUTCDate() + n);
    return isoOf(d);
  }
  function dow(iso) { return parseIso(iso).getUTCDay(); }
  function weekStartIso(anchor, weekStartDay) {
    var start = weekStartDay === undefined || weekStartDay === null ? 1 : weekStartDay;
    var diff = (dow(anchor) - start + 7) % 7;
    return addDays(anchor, -diff);
  }
  function dayName(iso) { return LONG_WEEKDAYS[dow(iso)]; }
  function shortWeekday(iso) { return SHORT_WEEKDAYS[dow(iso)]; }
  function longWeekday(iso) { return LONG_WEEKDAYS[dow(iso)]; }
  function formatReviewDate(iso) {
    var d = parseIso(iso);
    return d.getUTCDate() + ' ' + MONTHS[d.getUTCMonth()];
  }
  function formatGoalDate(iso) {
    var d = parseIso(iso);
    return d.getUTCDate() + ' ' + MONTHS[d.getUTCMonth()];
  }
  function formatMediumDate(iso) {
    var d = parseIso(iso);
    return SHORT_MONTHS[d.getUTCMonth()] + ' ' + d.getUTCDate() + ', ' + d.getUTCFullYear();
  }
  function formatWeekRange(fromIso, toIso) {
    var a = parseIso(fromIso);
    var b = parseIso(toIso);
    if (a.getUTCFullYear() === b.getUTCFullYear() && a.getUTCMonth() === b.getUTCMonth()) {
      return a.getUTCDate() + ' to ' + b.getUTCDate() + ' ' + MONTHS[b.getUTCMonth()];
    }
    if (a.getUTCFullYear() === b.getUTCFullYear()) {
      return a.getUTCDate() + ' ' + MONTHS[a.getUTCMonth()] + ' to ' + b.getUTCDate() + ' ' + MONTHS[b.getUTCMonth()];
    }
    return formatReviewDate(fromIso) + ' ' + a.getUTCFullYear() + ' to ' + formatReviewDate(toIso) + ' ' + b.getUTCFullYear();
  }

  function formatSpacedMinutes(totalMinutes) {
    var m = Math.max(0, Math.floor(totalMinutes || 0));
    var h = Math.floor(m / 60);
    var rest = m % 60;
    if (h === 0) return rest + ' min';
    if (rest === 0) return h + ' h';
    return h + ' h ' + rest + ' min';
  }
  function formatCompactMinutes(totalMinutes) {
    var m = Math.max(0, Math.floor(totalMinutes || 0));
    var h = Math.floor(m / 60);
    var rest = m % 60;
    if (h === 0) return rest + 'm';
    if (rest === 0) return h + 'h';
    return h + 'h ' + String(rest).padStart(2, '0') + 'm';
  }
  function formatTableDuration(mins) {
    var m = Math.max(0, Math.floor(mins || 0));
    var h = Math.floor(m / 60);
    var rest = m % 60;
    if (m < 60) return m + ' min';
    if (rest === 0) return h + ' h';
    return h + ' h ' + String(rest).padStart(2, '0');
  }
  function formatElapsed(ms) {
    var s = Math.floor(Math.max(0, ms || 0) / 1000);
    var h = Math.floor(s / 3600);
    var m = Math.floor((s % 3600) / 60);
    var sec = s % 60;
    if (h > 0) return h + ':' + String(m).padStart(2, '0') + ':' + String(sec).padStart(2, '0');
    return m + ':' + String(sec).padStart(2, '0');
  }
  function formatCheckInTime(hhmm) {
    var parts = String(hhmm || '21:00').split(':');
    var hour = Number(parts[0]);
    var min = Number(parts[1] || 0);
    var h = hour % 12 === 0 ? 12 : hour % 12;
    var suffix = hour < 12 ? 'am' : 'pm';
    return h + ':' + String(min).padStart(2, '0') + ' ' + suffix;
  }
  function formatCheckInShort(hhmm) {
    var parts = String(hhmm || '21:00').split(':');
    var hour = Number(parts[0]);
    var min = Number(parts[1] || 0);
    var h = hour % 12 === 0 ? 12 : hour % 12;
    var suffix = hour < 12 ? 'am' : 'pm';
    return min === 0 ? h + ' ' + suffix : h + ':' + String(min).padStart(2, '0') + ' ' + suffix;
  }
  function currencySymbol(code) {
    if (code === 'MYR') return 'RM';
    if (code === 'CNY') return '¥';
    if (code === 'USD') return '$';
    return code || '$';
  }
  function formatMoney(minor, currency) {
    var sym = currencySymbol(currency || 'MYR');
    var n = Math.abs(Number(minor) || 0);
    var hasCents = n % 100 !== 0;
    var whole = Math.floor(n / 100).toLocaleString('en-US');
    var text = hasCents ? whole + '.' + String(n % 100).padStart(2, '0') : whole;
    return (minor < 0 ? '-' : '') + sym + ' ' + text;
  }
  function formatMoneyDelta(minor, currency) {
    return (minor >= 0 ? '+' : '') + formatMoney(minor, currency);
  }
  function parseMinor(text, currency) {
    var clean = String(text || '').replace(/,/g, '').trim();
    if (!/^-?\d+(?:\.\d+)?$/.test(clean)) return null;
    var parts = clean.split('.');
    if (parts.length > 1 && parts[1].length > 2) return null;
    var sign = parts[0].charAt(0) === '-' ? -1 : 1;
    var wholeText = parts[0].replace('-', '');
    var whole = Number(wholeText);
    var cents = parts.length > 1 ? Number(parts[1].padEnd(2, '0')) : 0;
    if (!isFinite(whole) || !isFinite(cents)) return null;
    return sign * (whole * 100 + cents);
  }
  function displayLabel(text) {
    if (!text) return null;
    var t = String(text).trim();
    if (!t) return null;
    return t.charAt(0).toUpperCase() + t.slice(1);
  }
  function parseTimeMinutes(text) {
    var m = /^(\d{1,2}):(\d{2})$/.exec(String(text || '').trim());
    if (!m) return null;
    var h = Number(m[1]);
    var min = Number(m[2]);
    if (h < 0 || h > 23 || min < 0 || min > 59) return null;
    return h * 60 + min;
  }
  function sleepMinutesBetween(bed, wake) {
    var b = parseTimeMinutes(bed);
    var w = parseTimeMinutes(wake);
    if (b === null || w === null) return null;
    return (((w - b) % 1440) + 1440) % 1440;
  }

  function defaultState() {
    return {
      version: 1,
      onboarded: true,
      sample: false,
      nextId: 1,
      profile: {
        currency: 'MYR',
        weekStart: 1,
        sleepMin: 420,
        sleepMax: 510,
        monthlySpendingMinor: null,
        savingsName: null,
        savingsGoalMinor: null,
        displayName: null,
        region: 'MY',
        sleepAppHint: null
      },
      goals: [],
      steps: [],
      balance: [],
      sleep: [],
      sessions: [],
      logEntries: [],
      reviews: {},
      coach: { messages: [], disagreed: [] },
      notes: [],
      settings: {
        nudges: { smallSteps: true, setTimePlace: true, eveningCheckIn: true, proofOfWork: true },
        checkInTime: '21:00',
        trustedContactName: null,
        trustedContactNumber: null,
        aiEnabled: false,
        hasApiKey: false,
        tomorrowTop: null,
        tomorrowTopDate: null,
        readingRecall: false,
        weeklyReviewDay: 0,
        dailyCloseTime: '22:30',
        weeklyReviewTime: '20:00',
        wakingStart: '08:00',
        wakingEnd: '23:30',
        dailyTarget: { nudges: true, focusMin: 30, units: 1, exercise: false }
      },
      tour: {
        active: true,
        step: 0,
        counts: { goal: 0, plan: 0, step: 0, focus: 0, spending: 0, sleep: 0, undo: 0, fixed: 0, review: 0, rest: 0, ai: 0, backup: 0 }
      }
    };
  }

  function loadState() {
    try {
      var raw = root.localStorage.getItem(STORE_KEY);
      if (!raw) return null;
      var s = JSON.parse(raw);
      if (!s || typeof s !== 'object') return null;
      var base = defaultState();
      // Shallow repair for fields added later.
      s.profile = Object.assign({}, base.profile, s.profile || {});
      s.settings = Object.assign({}, base.settings, s.settings || {});
      s.settings.nudges = Object.assign({}, base.settings.nudges, (s.settings && s.settings.nudges) || {});
      s.settings.dailyTarget = Object.assign({}, base.settings.dailyTarget, (s.settings && s.settings.dailyTarget) || {});
      s.tour = Object.assign({}, base.tour, s.tour || {});
      s.tour.counts = Object.assign({}, base.tour.counts, (s.tour && s.tour.counts) || {});
      s.coach = Object.assign({ messages: [], disagreed: [] }, s.coach || {});
      return s;
    } catch (e) {
      return null;
    }
  }
  function saveState(s) {
    try { root.localStorage.setItem(STORE_KEY, JSON.stringify(s)); } catch (e) { /* storage full or blocked */ }
  }
  function clearStorage() {
    try { root.localStorage.removeItem(STORE_KEY); } catch (e) { /* ignore */ }
  }

  function formatSampleTargetDate(today) {
    var year = Number(today.slice(0, 4));
    var candidate = year + '-01-10';
    if (candidate < today) candidate = (year + 1) + '-01-10';
    return candidate;
  }

  function makeSampleState() {
    var today = todayIso();
    var s = defaultState();
    s.sample = true;
    s.onboarded = true;
    s.profile.currency = 'MYR';
    s.profile.monthlySpendingMinor = 40000;
    s.profile.savingsName = 'Tablet fund';
    s.profile.savingsGoalMinor = 30000;
    s.profile.region = 'MY';
    var now = Date.now();
    var goalId = s.nextId++;
    var goalCreated = addDays(today, -5);
    s.goals.push({
      id: goalId,
      title: 'Publish one small game',
      goal: 'Publish one small game',
      targetDate: formatSampleTargetDate(today),
      status: 'active',
      createdAt: now - 5 * 86400000,
      createdDate: goalCreated
    });
    var defs = [
      { title: 'Learn the engine', proof: 'it opens', after: 'dinner', place: 'At the desk', minutes: 25, offset: -2, done: true, reviewDue: false },
      { title: 'Place the first platforms', proof: 'a screenshot', after: 'dinner', place: 'At the desk', minutes: 25, offset: -1, done: true, reviewDue: true },
      { title: 'Draw the player character', proof: 'One 16 × 16 drawing, saved', after: 'dinner', place: 'At the desk', minutes: 25, offset: 0, done: false, reviewDue: false },
      { title: 'Make the player jump', proof: 'a screenshot', after: 'dinner', place: 'At the desk', minutes: 25, offset: 1, done: false, reviewDue: false },
      { title: 'Add one enemy', proof: 'a short clip', after: 'dinner', place: 'At the desk', minutes: 25, offset: 2, done: false, reviewDue: false },
      { title: 'Finish the level', proof: 'the level loads', after: 'dinner', place: 'At the desk', minutes: 30, offset: 4, done: false, reviewDue: false },
      { title: 'Publish it', proof: 'a public link', after: 'dinner', place: 'At the desk', minutes: 30, offset: 7, done: false, reviewDue: false }
    ];
    defs.forEach(function (d, i) {
      var scheduled = addDays(today, d.offset);
      s.steps.push({
        id: s.nextId++,
        goalId: goalId,
        order: i,
        title: d.title,
        proof: d.proof,
        after: d.after,
        place: d.place,
        minutes: d.minutes,
        scheduledFor: scheduled,
        status: d.done ? 'done' : 'todo',
        doneAt: d.done ? parseIso(scheduled).getTime() + 12 * 3600000 : null,
        doneDate: d.done ? scheduled : null,
        reviewDue: d.reviewDue
      });
    });

    // Spending and a starting balance: month spending RM 186, balance RM 240.
    function addBalance(kind, amount, date, note) {
      var id = s.nextId++;
      s.balance.push({ id: id, kind: kind, amount: amount, date: date, note: note, at: parseIso(date).getTime() + 12 * 3600000 });
      return id;
    }
    addBalance('set', 42600, addDays(today, -10), 'Starting balance');
    var spends = [
      ['lunch', 950, today],
      ['groceries', 6000, addDays(today, -2)],
      ['transport', 3500, addDays(today, -3)],
      ['books', 4000, addDays(today, -4)],
      ['coffee', 4150, addDays(today, -5)]
    ];
    spends.forEach(function (row) {
      var date = row[2];
      var at = parseIso(date).getTime() + 12 * 3600000;
      s.balance.push({ id: s.nextId++, kind: 'delta', amount: -row[1], date: date, note: row[0], at: at });
      s.logEntries.push({ id: s.nextId++, type: 'spending', date: date, at: at, amountMinor: row[1], note: row[0] });
    });

    // Last night and earlier nights.
    var nights = [
      [today, 430, '23:00', '06:30'],
      [addDays(today, -1), 420, '23:15', '06:15'],
      [addDays(today, -2), 400, '23:30', '06:10'],
      [addDays(today, -3), 320, '01:00', '06:20']
    ];
    nights.forEach(function (n) {
      var date = n[0];
      s.sleep.push({ id: s.nextId++, date: date, totalMin: n[1], bed: n[2], wake: n[3], at: parseIso(date).getTime() + 7 * 3600000 });
      s.logEntries.push({ id: s.nextId++, type: 'sleep', date: date, at: parseIso(date).getTime() + 7 * 3600000, minutes: n[1] });
    });

    // Focus minutes on earlier days in the week.
    var focus = [
      [-2, 45], [-1, 30], [-4, 50], [-5, 45]
    ];
    focus.forEach(function (f) {
      var date = addDays(today, f[0]);
      var at = parseIso(date).getTime() + 20 * 3600000;
      s.sessions.push({ id: s.nextId++, goalId: goalId, title: 'Publish one small game', minutes: f[1], date: date, at: at });
      s.logEntries.push({ id: s.nextId++, type: 'focus', date: date, at: at, minutes: f[1], title: 'Publish one small game' });
    });
    return s;
  }

  function activeGoal(s) {
    var active = s.goals.filter(function (g) { return g.status === 'active'; });
    active.sort(function (a, b) { return a.createdAt - b.createdAt; });
    return active[0] || null;
  }
  function goalSteps(s, goalId) {
    return s.steps.filter(function (u) { return u.goalId === goalId; }).sort(function (a, b) { return a.order - b.order; });
  }
  function isDone(step) { return step.status === 'done' || step.status === 'weak'; }
  function currentStep(steps) {
    var ordered = steps.slice().sort(function (a, b) { return a.order - b.order; });
    return ordered.find(function (u) { return !isDone(u); }) || null;
  }
  function nextStep(steps, step) {
    return steps.slice().sort(function (a, b) { return a.order - b.order; })
      .find(function (u) { return u.order > step.order && !isDone(u); }) || null;
  }
  function timingLabel(step, isCurrent, today) {
    function relative(date) {
      var days = Math.round((parseIso(date).getTime() - parseIso(today).getTime()) / 86400000);
      if (days === 0) return 'Today';
      if (days === -1) return 'Yesterday';
      if (days === 1) return 'Tomorrow';
      if (days >= 2 && days <= 6) return longWeekday(date);
      return formatGoalDate(date);
    }
    if (isDone(step)) {
      var d = step.doneDate || step.scheduledFor;
      return d ? relative(d) : 'Done';
    }
    if (isCurrent) {
      if (!step.scheduledFor) return 'Today';
      if (step.scheduledFor < today) return 'Late';
      return relative(step.scheduledFor);
    }
    return step.scheduledFor ? relative(step.scheduledFor) : 'Later';
  }

  function dayBoundsIso(dateIso) {
    return parseIso(dateIso).getTime();
  }

  function buildWeekSummary(s, startIso, today) {
    var untilIso = addDays(startIso, 7);
    var goal = activeGoal(s);
    var relevantUnits = goal ? goalSteps(s, goal.id) : s.steps.slice().sort(function (a, b) { return a.order - b.order; });
    function doneDateOf(u) { return u.doneDate || (u.doneAt ? dateOfMs(u.doneAt) : null); }
    var doneInWeek = relevantUnits.filter(function (u) { var d = doneDateOf(u); return d && d >= startIso && d < untilIso; });
    var plannedInWeek = relevantUnits.filter(function (u) { return u.scheduledFor && u.scheduledFor >= startIso && u.scheduledFor < untilIso; });
    var weekUnitIds = {};
    var weekUnits = [];
    doneInWeek.concat(plannedInWeek).forEach(function (u) {
      if (!weekUnitIds[u.id]) { weekUnitIds[u.id] = true; weekUnits.push(u); }
    });
    var logs = s.logEntries.filter(function (e) { return e.date >= startIso && e.date < untilIso; });
    var sessions = s.sessions.filter(function (x) { return x.date >= startIso && x.date < untilIso; });
    var sleep = s.sleep.filter(function (n) { return n.date >= startIso && n.date < untilIso; });

    var rows = [];
    for (var i = 0; i < 7; i++) {
      var date = addDays(startIso, i);
      var doneHere = relevantUnits.filter(function (u) { return doneDateOf(u) === date; }).sort(function (a, b) { return a.order - b.order; });
      var plannedHere = relevantUnits.filter(function (u) {
        return u.scheduledFor === date && !doneHere.some(function (d) { return d.id === u.id; });
      }).sort(function (a, b) { return a.order - b.order; });
      var status = 'free';
      if (doneHere.length) status = 'done';
      else if (plannedHere.length && date < today) status = 'missed';
      var title = doneHere.length ? doneHere[0].title : (plannedHere.length ? plannedHere[0].title : '');
      var focusMin = sessions.filter(function (x) { return x.date === date; }).reduce(function (sum, x) { return sum + (x.minutes || 0); }, 0);
      var night = sleep.find(function (n) { return n.date === date; });
      rows.push({ date: date, step: title, status: status, focusMin: focusMin, sleepMin: night ? night.totalMin : null });
    }
    var monthPrefix = today.slice(0, 7);
    var spendingEvents = s.balance.filter(function (b) { return b.kind === 'delta' && b.amount < 0; });
    var todaySpending = spendingEvents.filter(function (b) { return b.date === today; }).reduce(function (sum, b) { return sum - b.amount; }, 0);
    var monthSpending = spendingEvents.filter(function (b) { return String(b.date).slice(0, 7) === monthPrefix; }).reduce(function (sum, b) { return sum - b.amount; }, 0);
    var sleepAvg = sleep.length ? Math.floor(sleep.reduce(function (sum, n) { return sum + n.totalMin; }, 0) / sleep.length) : null;
    return {
      from: startIso,
      to: addDays(startIso, 6),
      until: untilIso,
      goalTitle: goal ? goal.title : '',
      stepsDone: doneInWeek.length,
      stepsPlanned: weekUnits.length,
      focusMin: rows.reduce(function (sum, r) { return sum + r.focusMin; }, 0),
      entries: logs.length,
      sleepNights: sleep.length,
      sleepAvgMin: sleepAvg,
      spendingTodayMinor: todaySpending,
      spendingMonthMinor: monthSpending,
      rows: rows,
      logIds: logs.map(function (l) { return l.id; }).sort(function (a, b) { return a - b; })
    };
  }
  function dateOfMs(ms) {
    var d = new Date(ms);
    return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0');
  }

  function tooThinForCoach(summary) {
    var noGoalActivity = summary.stepsPlanned === 0 && !summary.rows.some(function (r) { return r.status === 'done'; });
    var noLogs = summary.logIds.length === 0 || summary.entries === 0;
    return noLogs || (summary.entries < 2 && summary.focusMin === 0 && summary.sleepNights === 0) ||
      (noGoalActivity && summary.focusMin === 0 && summary.sleepNights === 0);
  }
  function wantsVerdict(text) {
    var t = String(text || '').toLowerCase();
    return /\b(on track|right\?|doing (well|ok|okay)|good week|on pace|ok\?|okay\?)\b/.test(t);
  }
  function generateSuggestion(summary, openUnits, current, today, disagreed) {
    disagreed = disagreed || [];
    var missed = summary.rows.some(function (r) { return r.status === 'missed'; });
    var saturday = null;
    for (var i = 0; i < 7; i++) {
      var d = addDays(summary.from, i);
      if (dow(d) === 6) { saturday = d; break; }
    }
    var candidates = [];
    if (missed && saturday && saturday >= today && openUnits.some(function (u) { return u.scheduledFor === saturday && !isDone(u); })) {
      candidates.push({ kind: 'SPARE_DAY', text: 'Keep Saturday as a spare day.', action: { kind: 'SPARE_DAY', date: saturday } });
    }
    var overdue = openUnits.filter(function (u) { return !isDone(u) && u.scheduledFor && u.scheduledFor < today; })
      .sort(function (a, b) { return a.order - b.order; })[0];
    if (overdue) {
      candidates.push({ kind: 'MOVE_STEP', text: 'Move "' + overdue.title + '" to today.', action: { kind: 'MOVE_STEP', stepId: overdue.id, to: today } });
    }
    if (current && !isDone(current)) {
      candidates.push({ kind: 'MAKE_SMALLER', text: 'Make "' + current.title + '" smaller.', action: { kind: 'MAKE_SMALLER', stepId: current.id } });
    }
    var found = candidates.find(function (c) { return disagreed.indexOf(c.kind) === -1; });
    return found || null;
  }
  function localCoachReply(s, summary, question, userText, today) {
    var goal = activeGoal(s);
    var units = goal ? goalSteps(s, goal.id) : [];
    var current = currentStep(units);
    if (tooThinForCoach(summary)) {
      var count = summary.entries;
      var detail = count > 0 ? 'Only ' + count + ' log entry this week.' : 'Too little in your log this week yet.';
      return {
        headline: 'Too little to judge.',
        body: [detail],
        refs: summary.logIds,
        suggestion: null
      };
    }
    var behind = summary.stepsPlanned > 0 && summary.stepsDone < summary.stepsPlanned;
    var intentAsksVerdict = question === 'ON_TRACK' || wantsVerdict(userText);
    var headline = behind ? 'Not quite.' :
      (intentAsksVerdict && summary.stepsPlanned > 0 ? 'Yes.' :
        (summary.stepsPlanned > 0 ? 'On track.' : 'This week.'));
    var backedByLog = summary.logIds.length > 0 && summary.entries > 0;
    var body = [];
    if (backedByLog && summary.stepsDone > 0) {
      body.push(summary.stepsDone + (summary.stepsDone === 1 ? ' step' : ' steps') + ' done is real work.');
    }
    var evidence = 'You finished ' + summary.stepsDone + ' of ' + summary.stepsPlanned + (summary.stepsPlanned === 1 ? ' step' : ' steps');
    if (summary.focusMin > 0) evidence += ', ' + formatCompactMinutes(summary.focusMin) + ' focus';
    if (summary.sleepAvgMin !== null) evidence += ', sleep averaged ' + formatCompactMinutes(summary.sleepAvgMin);
    evidence += behind ? '. At that pace the plan finishes late.' : '.';
    body.push(evidence);
    var missed = summary.rows.find(function (r) { return r.status === 'missed'; });
    if (missed) {
      var day = longWeekday(missed.date);
      var shortNight = missed.sleepMin !== null && missed.sleepMin < 420;
      body.push(shortNight ? 'You missed ' + day + ' after a short night.' : 'You missed ' + day + '.');
    } else if (behind) {
      body.push((summary.stepsPlanned - summary.stepsDone) + ' planned steps are still open.');
    }
    return {
      headline: headline,
      body: body,
      refs: summary.logIds,
      suggestion: generateSuggestion(summary, units, current, today, s.coach.disagreed)
    };
  }
  function localReviewDraft(s, summary, today) {
    if (tooThinForCoach(summary)) {
      return { whatWorked: '', whatGotInWay: '', change: '', thin: true };
    }
    var goal = activeGoal(s);
    var units = goal ? goalSteps(s, goal.id) : [];
    var current = currentStep(units);
    var missed = summary.rows.filter(function (r) { return r.status === 'missed'; });
    var doneRows = summary.rows.filter(function (r) { return r.status === 'done'; });
    var backedByLog = summary.entries > 0 && summary.logIds.length > 0;
    var worked;
    if (backedByLog && summary.stepsDone > 0) worked = 'You finished ' + summary.stepsDone + ' of ' + summary.stepsPlanned + (summary.stepsPlanned === 1 ? ' step.' : ' steps.');
    else if (backedByLog) worked = 'You logged ' + summary.entries + ' entries.';
    else worked = 'No log entries back this week up.';
    var gotInWay;
    if (missed.length) {
      var day = longWeekday(missed[0].date);
      var shortNight = missed[0].sleepMin !== null && missed[0].sleepMin < 420;
      gotInWay = shortNight ? 'You missed ' + day + ' after a short night.' : 'You missed ' + day + '.';
    } else {
      var shortRow = summary.rows.find(function (r) { return r.sleepMin !== null && r.sleepMin < 420; });
      if (shortRow) gotInWay = 'One short night on ' + longWeekday(shortRow.date) + '.';
      else gotInWay = 'Nothing got in the way.';
    }
    var suggestion = generateSuggestion(summary, units, current, today, []);
    var change;
    if (suggestion) change = suggestion.text;
    else if (doneRows.length && summary.stepsDone >= summary.stepsPlanned) change = 'Keep the same plan.';
    else change = 'Keep the plan and log again next week.';
    return { whatWorked: worked, whatGotInWay: gotInWay, change: change, thin: false };
  }
  function reviewHeadline(done, planned) {
    if (planned === 0) return 'No steps planned';
    if (done >= 0 && done < NUMBER_WORDS.length && planned >= 0 && planned < NUMBER_WORDS.length) {
      var word = NUMBER_WORDS[done];
      return word.charAt(0).toUpperCase() + word.slice(1) + ' of ' + NUMBER_WORDS[planned];
    }
    return done + ' of ' + planned;
  }

  root.WaypointData = {
    STORE_KEY: STORE_KEY,
    defaultState: defaultState,
    loadState: loadState,
    saveState: saveState,
    clearStorage: clearStorage,
    makeSampleState: makeSampleState,
    todayIso: todayIso,
    addDays: addDays,
    parseIso: parseIso,
    dow: dow,
    weekStartIso: weekStartIso,
    dayName: dayName,
    shortWeekday: shortWeekday,
    longWeekday: longWeekday,
    formatReviewDate: formatReviewDate,
    formatGoalDate: formatGoalDate,
    formatMediumDate: formatMediumDate,
    formatWeekRange: formatWeekRange,
    formatSpacedMinutes: formatSpacedMinutes,
    formatCompactMinutes: formatCompactMinutes,
    formatTableDuration: formatTableDuration,
    formatElapsed: formatElapsed,
    formatCheckInTime: formatCheckInTime,
    formatCheckInShort: formatCheckInShort,
    currencySymbol: currencySymbol,
    formatMoney: formatMoney,
    formatMoneyDelta: formatMoneyDelta,
    parseMinor: parseMinor,
    displayLabel: displayLabel,
    parseTimeMinutes: parseTimeMinutes,
    sleepMinutesBetween: sleepMinutesBetween,
    activeGoal: activeGoal,
    goalSteps: goalSteps,
    isDone: isDone,
    currentStep: currentStep,
    nextStep: nextStep,
    timingLabel: timingLabel,
    buildWeekSummary: buildWeekSummary,
    dateOfMs: dateOfMs,
    tooThinForCoach: tooThinForCoach,
    generateSuggestion: generateSuggestion,
    localCoachReply: localCoachReply,
    localReviewDraft: localReviewDraft,
    reviewHeadline: reviewHeadline
  };
})(typeof window !== 'undefined' ? window : globalThis);
