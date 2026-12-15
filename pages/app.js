/* Waypoint digital twin UI. Static JS; localStorage only; no network requests.
 * The app inside the phone is a web copy of the finished Android app, not the app itself.
 */
(function () {
  'use strict';

  var P = window.WaypointParser;
  var D = window.WaypointData;
  var VIEW_KEY = 'waypointTwinViewV1';

  var state = D.loadState() || D.defaultState();
  var ui = loadView() || defaultUi();

  function defaultUi() {
    var t = D.todayIso();
    return {
      screen: 'today',
      params: {},
      previewError: false,
      logInput: '',
      logImages: 0,
      logCard: null,
      logError: null,
      logSaved: null,
      logOrigin: null,
      findGoal: { idea: '', selectedIndex: 0, own: false, customFinish: '', targetDate: D.addDays(t, 30) },
      firstSteps: null,
      proof: { kind: null, value: '', error: null },
      dialog: null,
      hardDayMessage: null,
      hardDayFrom: 'coach',
      hardWriting: false,
      hardNote: '',
      hardSaved: false,
      review: {},
      notice: null,
      exportNotice: null,
      dailyCloseTomorrow: ''
    };
  }

  function loadView() {
    try {
      var raw = window.localStorage.getItem(VIEW_KEY);
      if (!raw) return null;
      var v = JSON.parse(raw);
      if (!v || typeof v.screen !== 'string') return null;
      var base = defaultUi();
      base.screen = v.screen;
      base.params = v.params && typeof v.params === 'object' ? v.params : {};
      return base;
    } catch (err) {
      return null;
    }
  }
  function saveView() {
    try {
      window.localStorage.setItem(VIEW_KEY, JSON.stringify({ screen: ui.screen, params: ui.params }));
    } catch (err) { /* ignore */ }
  }
  function save() { D.saveState(state); }

  /* ---------- tiny HTML helpers ---------- */
  function e(v) {
    return String(v === null || v === undefined ? '' : v)
      .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
  }
  var ICONS = {
    today: ['M4 11l8-7 8 7v9H4z', 2.2],
    route: ['M6 20c0-6 12-6 12-12M6 20h.01M18 5v3', 2.2],
    log: ['M12 5v14M5 12h14', 2.2],
    coach: ['M4 5h16v11H9l-5 4z', 2.2],
    life: ['M20 14.5A8.5 8.5 0 1 1 9.5 4a7 7 0 0 0 10.5 10.5z', 2.2],
    arrowUp: ['M12 19V5M6 11l6-6 6 6', 1.75],
    plus: ['M12 5v14M5 12h14', 1.75],
    back: ['M15 5l-7 7 7 7', 1.75],
    check: ['M5 12.5l4.5 4.5L19 7.5', 1.75],
    settings: ['M4 7h10M18 7h2M4 17h2M10 17h10M14 5v4M6 15v4', 1.75],
    lock: ['M6 11V8a6 6 0 0 1 12 0v3M5 11h14v9H5z', 1.75],
    close: ['M6 6l12 12M18 6L6 18', 2],
    chevron: ['M9 5l7 7-7 7', 2],
    person: ['M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 20c0-4 16-4 16 0', 1.75],
    phone: ['M8 3h8v18H8zM11 18h2', 1.75],
    chat: ['M4 5h16v12H8l-4 3z', 1.75],
    attach: ['M21 12.5l-8.5 8.5a5 5 0 0 1-7-7L14 5.5a3.5 3.5 0 0 1 5 5L10.5 19a2 2 0 0 1-3-3L15 8.5', 1.75],
    camera: ['M4 8h3l2-3h6l2 3h3v11H4zM12 16a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7z', 1.75]
  };
  function icon(name, size) {
    var def = ICONS[name] || ICONS.plus;
    var s = size || 22;
    return '<svg class="icon" width="' + s + '" height="' + s + '" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="' + def[1] + '" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="' + def[0] + '"/></svg>';
  }
  function hair() { return '<div class="hairline"></div>'; }
  function header(title, opts) {
    opts = opts || {};
    var left = '';
    if (opts.back) {
      left += '<button type="button" class="icon-btn" data-action="' + e(opts.back) + '" aria-label="' + e(opts.backLabel || 'Back') + '">' + icon('back') + '</button>';
    }
    if (opts.label) left += '<span class="header-label">' + e(opts.label) + '</span>';
    var right = opts.right || '';
    return '<header class="header' + (opts.back ? ' with-back' : '') + '">' +
      '<div class="header-left">' + left + (opts.title ? '<h1 class="h1">' + e(opts.title) + '</h1>' : '') + '</div>' + right + '</header>';
  }
  function backHeader(title, action, backLabel) {
    return header(title, { back: action, backLabel: backLabel || 'Back' });
  }
  function errorBox(text) { return '<p class="error-text" role="alert">' + e(text) + '</p>'; }
  function errorRow(text) { return '<p class="error-row" role="alert"><span aria-hidden="true">!</span> ' + e(text) + '</p>'; }
  function emptyBlock(title, hint, actionHtml) {
    return '<div class="empty-block"><h2 class="title-md">' + e(title) + '</h2>' +
      (hint ? '<p class="muted body">' + e(hint) + '</p>' : '') + (actionHtml || '') + '</div>';
  }
  function iconBtn(action, name, label, extra) {
    return '<button type="button" class="icon-btn" data-action="' + e(action) + '" aria-label="' + e(label) + '"' + (extra || '') + '>' + icon(name) + '</button>';
  }
  function goButton(screen, label, from, cls) {
    return '<button type="button" class="btn ' + (cls || 'outline') + '" data-action="nav" data-screen="' + e(screen) + '"' + (from ? ' data-from="' + e(from) + '"' : '') + '>' + e(label) + '</button>';
  }
  function textBtn(label, action, cls, extra) {
    return '<button type="button" class="btn-text ' + (cls || '') + '" data-action="' + e(action) + '"' + (extra || '') + '>' + e(label) + '</button>';
  }

  /* ---------- tour ---------- */
  var TOUR_STEPS = [
    {
      id: 'goal', title: 'Add a goal entry', screen: 'log', screenLabel: 'Log',
      hint: 'Open Log, type the example and tap Read entry. A confident entry saves and offers Undo.',
      example: 'goal: publish one small game',
      highlight: ['log-input', 'log-submit', 'tab-log'],
      done: function () { return state.tour.counts.goal > 0; }
    },
    {
      id: 'focus', title: 'Add a focus entry', screen: 'log', screenLabel: 'Log',
      hint: 'Type minutes on a goal and tap Read entry.',
      example: '45 min on the small game',
      highlight: ['log-input', 'log-submit', 'tab-log'],
      done: function () { return state.tour.counts.focus > 0; }
    },
    {
      id: 'spending', title: 'Add a spending entry', screen: 'log', screenLabel: 'Log',
      hint: 'Type an amount with RM and tap Read entry.',
      example: 'lunch RM 9.50',
      highlight: ['log-input', 'log-submit', 'tab-log'],
      done: function () { return state.tour.counts.spending > 0; }
    },
    {
      id: 'sleep', title: 'Add a sleep entry', screen: 'log', screenLabel: 'Log',
      hint: 'Type a bed and wake time and tap Read entry.',
      example: 'slept 11pm to 6:30',
      highlight: ['log-input', 'log-submit', 'tab-log'],
      done: function () { return state.tour.counts.sleep > 0; }
    },
    {
      id: 'undo', title: 'Undo one entry', screen: 'log', screenLabel: 'Log',
      hint: 'Save any entry, then tap Undo on the Saved card. Undo removes exactly that row.',
      example: 'lunch RM 4',
      highlight: ['log-input', 'log-submit', 'log-undo', 'tab-log'],
      done: function () { return state.tour.counts.undo > 0; }
    },
    {
      id: 'fix', title: 'Fix an uncertain entry', screen: 'log', screenLabel: 'Log',
      hint: 'Type the example. It opens the confirm card; check the fields and tap Save.',
      example: 'bus 3',
      highlight: ['log-input', 'log-submit', 'tab-log'],
      done: function () { return state.tour.counts.fixed > 0; }
    },
    {
      id: 'plan', title: 'Make a plan (goal + steps)', screen: 'route', screenLabel: 'Route',
      hint: 'Open Route and add a small step to the goal. A plan is a goal with at least one step.',
      example: 'Add first step',
      highlight: ['plan-add', 'tab-route'],
      done: function () { return state.tour.counts.plan > 0; }
    },
    {
      id: 'review', title: 'Make a weekly review', screen: 'coach', screenLabel: 'Coach',
      hint: 'Open Coach, tap "Your log" to open Review, then tap Use this.',
      example: 'Your log, this week',
      highlight: ['coach-log-link', 'tab-coach'],
      done: function () { return state.tour.counts.review > 0; }
    },
    {
      id: 'ai', title: 'See where AI is set up', screen: 'privacy', screenLabel: 'Settings',
      hint: 'Open Settings from Today, then tap Turn AI on to see the AI screen. AI actions say "Only in the Android app".',
      example: 'Turn AI on',
      highlight: ['privacy-ai'],
      done: function () { return state.tour.counts.ai > 0; }
    },
    {
      id: 'backup', title: 'See where backup is set up', screen: 'privacy', screenLabel: 'Settings',
      hint: 'Back in Your data, tap Set up backup to see the Backup screen.',
      example: 'Set up backup',
      highlight: ['privacy-backup'],
      done: function () { return state.tour.counts.backup > 0; }
    }
  ];

  function currentTourStep() {
    if (!state.tour.active) return null;
    if (state.tour.step >= TOUR_STEPS.length) return null;
    return TOUR_STEPS[state.tour.step];
  }
  function tourHl() {
    var step = currentTourStep();
    if (!step) return '';
    for (var i = 0; i < arguments.length; i++) {
      if (step.highlight.indexOf(arguments[i]) !== -1) return ' tour-highlight';
    }
    return '';
  }
  function bump(key) {
    if (!state.tour.active) return;
    if (Object.prototype.hasOwnProperty.call(state.tour.counts, key)) state.tour.counts[key]++;
  }
  function advanceTour() {
    if (!state.tour.active) return;
    var guard = 0;
    while (state.tour.step < TOUR_STEPS.length && TOUR_STEPS[state.tour.step].done(state) && guard < 50) {
      state.tour.step++;
      guard++;
    }
  }
  function tourBump(key) {
    var prev = state.tour.step;
    bump(key);
    advanceTour();
    return prev;
  }
  function tourAutoGo(prevStep) {
    if (!state.tour.active || state.tour.step === prevStep) return false;
    var next = state.tour.step < TOUR_STEPS.length ? TOUR_STEPS[state.tour.step] : null;
    if (!next) return false;
    if (next.id === 'plan' && ui.screen === 'log') { save(); go('route'); return true; }
    if (next.id === 'review' && ui.screen === 'route') { save(); go('coach'); return true; }
    return false;
  }

  /* ---------- goal templates (ported from GoalTemplates.kt, English) ---------- */
  var LT = {
    GAME: ['game', 'games', 'gamedev', 'unity', 'godot'],
    EXERCISE: ['exercise', 'workout', 'run', 'running', 'jog', 'jogging', 'gym', 'swim', 'swimming', 'walk', 'walking', 'pushup', 'pushups', 'yoga', 'bike', 'cycling', 'fit', 'fitness', 'healthy'],
    MATH: ['math', 'maths', 'algebra', 'calculus', 'geometry', 'equation', 'equations'],
    WRITING: ['write', 'writing', 'essay', 'blog', 'article', 'journal', 'draft'],
    READING: ['read', 'reading', 'book', 'books', 'novel', 'novels', 'chapter'],
    STUDY: ['study', 'learn', 'learning', 'course', 'language', 'exam', 'vocabulary', 'vocab', 'spanish', 'french', 'japanese', 'korean', 'english'],
    PROJECT: ['project', 'app', 'website', 'build', 'code', 'coding', 'program', 'startup', 'business']
  };
  function goalTypeFor(text) {
    var lower = String(text || '').toLowerCase();
    var tokens = lower.split(/[^a-z0-9]+/).filter(function (x) { return x.length > 0; });
    function matches(words) { return words.some(function (w) { return tokens.indexOf(w) !== -1; }); }
    if (matches(LT.GAME)) return 'GAME';
    if (matches(LT.EXERCISE)) return 'EXERCISE';
    if (matches(LT.MATH)) return 'MATH';
    if (matches(LT.WRITING)) return 'WRITING';
    if (matches(LT.READING)) return 'READING';
    if (matches(LT.STUDY)) return 'STUDY';
    if (matches(LT.PROJECT)) return 'PROJECT';
    return 'PROJECT';
  }
  var FINISH = {
    GAME: ['Publish one small game', 'Finish three game tutorials', 'Draw ten game characters'],
    EXERCISE: ['Run 5 km without stopping', 'Exercise three times a week for a month', 'Do 20 push-ups in one go'],
    READING: ['Finish one book', 'Read 20 pages a day for two weeks', 'Finish a book and write a page about it'],
    WRITING: ['Finish the first draft', 'Write 1,000 words', 'Publish one short piece'],
    STUDY: ['Pass the exam', 'Finish one course', 'Learn 50 new words'],
    MATH: ['Solve one full practice paper', 'Master the first three chapters', 'Do 20 problems without notes'],
    PROJECT: ['Finish the first working version', 'Ship one small project', 'Complete the plan and share it']
  };
  function goalTemplatesFinishLines(idea) { return FINISH[goalTypeFor(idea)].slice(); }
  function goalTemplatesSteps(idea) {
    var desk = { after: 'dinner', place: 'At the desk' };
    function step(title, proof, minutes, after, place) {
      return { title: title, proof: proof, after: after || desk.after, place: place || desk.place, minutes: minutes };
    }
    switch (goalTypeFor(idea)) {
      case 'GAME': return [
        step('Install the game engine', 'it opens', 25),
        step('Put a square on the screen', 'a screenshot', 25),
        step('Move it with the arrow keys', 'a 5-second clip', 25)
      ];
      case 'EXERCISE': return [
        step('Warm up for five minutes', 'a check on your watch', 10, 'waking up', 'At home'),
        step('Walk or jog for 20 minutes', 'the distance on your phone', 20, 'after work', 'Outside'),
        step('Stretch for five minutes', 'how your legs feel', 10, 'after the walk', 'At home')
      ];
      case 'READING': return [
        step('Pick the book and set a bookmark', 'the book on your desk', 10),
        step('Read 20 pages', 'the new bookmark page', 25),
        step('Write three lines about what you read', 'three written lines', 10)
      ];
      case 'WRITING': return [
        step('Open the draft and write the title', 'a saved file', 15),
        step('Write one paragraph without editing', '100 new words', 25),
        step('Read it once and fix one sentence', 'the edited paragraph', 10)
      ];
      case 'STUDY': return [
        step('Set up your notes for chapter one', 'one page of notes', 15),
        step('Study one short chapter', 'five key points written down', 25),
        step('Test yourself from memory', 'ten recalled points', 10)
      ];
      case 'MATH': return [
        step('List the formulas for chapter one', 'one sheet of formulas', 15),
        step('Work through five problems', 'five worked solutions', 25),
        step('Check one wrong answer by hand', 'the corrected answer', 10)
      ];
      default: return [
        step('Write the smallest next result', 'one sentence on paper', 10),
        step('Do the first 25-minute piece', 'a saved file', 25),
        step('Show it to one person', 'their reply', 15)
      ];
    }
  }

  /* ---------- navigation ---------- */
  var TAB_SCREENS = { today: true, route: true, log: true, coach: true, life: true };
  function go(screen, params, opts) {
    opts = opts || {};
    if (state.tour.active) {
      if (screen === 'aiSettings') bump('ai');
      if (screen === 'backup') bump('backup');
      advanceTour();
    }
    save();
    var prevScreen = ui.screen;
    ui.screen = screen;
    ui.params = params || {};
    ui.dialog = null;
    if (!opts.keepNotice) ui.notice = null;
    if (screen === 'review') ui.review = {};
    if (screen === 'proof') ui.proof = { kind: null, value: '', error: null };
    if (screen === 'hardDay') {
      ui.hardDayFrom = (params && params.from) || 'coach';
      ui.hardDayMessage = (params && typeof params.message === 'string' && params.message.trim()) ? params.message : null;
      ui.hardWriting = false;
      ui.hardNote = '';
      ui.hardSaved = false;
      ui.dialog = null;
    }
    if (screen === 'dailyClose') ui.dailyCloseTomorrow = state.settings.tomorrowTop || '';
    ui.focusAfterRender = true;
    saveView();
    renderAll();
  }

  /* ---------- sidebar ---------- */
  function renderSidebar() {
    var el = document.getElementById('sidebar');
    if (!el) return;
    var tour = state.tour;
    var active = tour.active;
    var complete = active && tour.step >= TOUR_STEPS.length;
    var step = currentTourStep();
    var items = TOUR_STEPS.map(function (s, i) {
      var done = active ? i < tour.step : s.done();
      var current = active && i === tour.step;
      return '<li class="step-item' + (done ? ' done' : '') + (current ? ' current' : '') + '">' +
        '<span class="step-dot" aria-hidden="true">' + (done ? '✓' : (i + 1)) + '</span>' +
        '<span class="step-name">' + e(s.title) + '</span>' +
        '<span class="sr-only">' + (done ? 'done' : (current ? 'current' : 'not yet')) + '</span></li>';
    }).join('');
    var detail = '';
    if (!active) {
      detail = '<div class="step-detail"><p class="detail-kicker">Free use</p><p>Explore any screen. Entries, plan and review still save in this browser. Resume or restart the tour when ready.</p></div>';
    } else if (complete) {
      detail = '<div class="step-detail"><p class="detail-kicker">Walkthrough complete</p><p>You added all four entry types, undid one, fixed an uncertain entry, made a plan and a weekly review, and found the AI and backup screens.</p></div>';
    } else if (step) {
      detail = '<div class="step-detail">' +
        '<p class="detail-kicker">Step ' + (tour.step + 1) + ' of ' + TOUR_STEPS.length + '</p>' +
        '<h3>' + e(step.title) + '</h3>' +
        '<p>' + e(step.hint) + '</p>' +
        '<p class="example-line">Try: <code>' + e(step.example) + '</code></p>' +
        '<button type="button" class="btn outline small" data-action="tour-go">Open ' + e(step.screenLabel) + '</button>' +
        '</div>';
    }
    var navButtons = '<div class="tour-buttons">' +
      '<button type="button" class="btn outline small" data-action="tour-back"' + (active && tour.step > 0 ? '' : ' disabled') + '>Back</button>' +
      '<button type="button" class="btn outline small" data-action="tour-skip"' + (active && !complete ? '' : ' disabled') + '>Skip</button>' +
      '<button type="button" class="btn outline small" data-action="tour-restart">Restart</button>' +
      '<button type="button" class="btn ' + (active ? 'outline' : 'primary') + ' small" data-action="tour-free">' + (active ? 'Free use' : 'Resume tour') + '</button>' +
      '</div>';
    var checkinOff = !state.settings.nudges.eveningCheckIn;
    el.innerHTML =
      '<div class="panel-head"><p class="eyebrow">Guided walkthrough</p>' +
      '<h2>Learn Waypoint by using it</h2>' +
      '<p class="panel-note">This is a web copy of the Android app, not the app itself. Data stays in this browser.</p></div>' +
      '<ol class="step-list">' + items + '</ol>' + detail + navButtons +
      '<div class="panel-section">' +
      '<p class="eyebrow">Data</p>' +
      '<div class="tour-buttons">' +
      '<button type="button" class="btn outline small" data-action="load-sample">Load sample data</button>' +
      '<button type="button" class="btn outline small" data-action="reset-data">Reset</button>' +
      '</div>' +
      (state.sample ? '<p class="sample-note">Sample data loaded: the small-game story from the wireframes.</p>' : '<p class="sample-note">Starts empty.</p>') +
      '</div>' +
      '<div class="panel-section">' +
      '<p class="eyebrow">Twin controls</p>' +
      '<p class="panel-note">Screens that open from Android notifications or first run are reachable here in the web copy.</p>' +
      '<div class="tour-buttons">' +
      '<button type="button" class="btn outline small" data-action="open-first-run">First run</button>' +
      '<button type="button" class="btn outline small" data-action="open-pause"' + (checkinOff ? ' disabled title="Evening check-in is off in Nudges"' : '') + '>Pause check-in</button>' +
      '<button type="button" class="btn outline small" data-action="open-today">Open Today</button>' +
      '</div>' +
      '<label class="check-line"><input type="checkbox" data-change="previewError"' + (ui.previewError ? ' checked' : '') + '> Show error states</label>' +
      '<label class="check-line">Hard day region ' +
      '<select data-change="profile.region" aria-label="Hard day region">' +
      '<option value="MY"' + (state.profile.region === 'MY' ? ' selected' : '') + '>Malaysia</option>' +
      '<option value="OTHER"' + (state.profile.region !== 'MY' ? ' selected' : '') + '>Other</option>' +
      '</select></label>' +
      '</div>';
  }

  /* ---------- main render ---------- */
  function renderAll() {
    var app = document.getElementById('phone-app');
    if (!app) return;
    var oldWrap = document.getElementById('screen-wrap');
    var oldScreen = oldWrap ? oldWrap.getAttribute('data-screen') : null;
    var oldScroll = oldWrap ? oldWrap.scrollTop : 0;
    app.innerHTML = phoneHtml();
    var newWrap = document.getElementById('screen-wrap');
    if (newWrap) {
      if (oldScreen === ui.screen) newWrap.scrollTop = oldScroll;
      if (ui.focusAfterRender) {
        ui.focusAfterRender = false;
        try { newWrap.focus({ preventScroll: true }); } catch (err) { newWrap.focus(); }
      }
    }
    renderSidebar();
    syncFocusTicker();
  }

  function phoneHtml() {
    var banner = state.sample
      ? '<div class="sample-banner" role="status">Sample data: the small-game story from the wireframes.</div>'
      : '';
    var screen = screenHtml();
    var tabs = TAB_SCREENS[ui.screen] ? tabBarHtml() : '';
    var dialog = ui.dialog ? dialogHtml() : '';
    return banner +
      '<div class="screen-wrap" id="screen-wrap" data-screen="' + e(ui.screen) + '" tabindex="-1">' + screen + '</div>' +
      tabs + dialog;
  }

  function tabBarHtml() {
    var tabs = [
      ['today', 'Today', 'today'],
      ['route', 'Route', 'route'],
      ['log', 'Log', 'log'],
      ['coach', 'Coach', 'coach'],
      ['life', 'Life', 'life']
    ];
    return '<nav class="tabbar" aria-label="Main">' + tabs.map(function (t) {
      var current = ui.screen === t[0];
      var hl = tourHl('tab-' + t[0]);
      return '<button type="button" class="tab' + (current ? ' active' : '') + hl + '" data-action="nav" data-screen="' + t[0] + '"' +
        (current ? ' aria-current="page"' : '') + '>' + icon(t[2], 22) + '<span>' + t[1] + '</span></button>';
    }).join('') + '</nav>';
  }

  var ERROR_SCREENS = {
    today: { kind: 'today', text: "Couldn't load today." },
    coach: { kind: 'header', title: 'Coach', back: 'nav', backValue: 'today', text: "Couldn't load your week." },
    life: { kind: 'plain', title: 'Life', text: "Couldn't load life." },
    review: { kind: 'back', title: '', back: 'nav', backValue: 'coach', text: "Couldn't load the review." },
    sleepHistory: { kind: 'back', title: 'Sleep', back: 'nav', backValue: 'life', text: "Couldn't load history." },
    spendingHistory: { kind: 'back', title: 'Spending', back: 'nav', backValue: 'life', text: "Couldn't load history." },
    privacy: { kind: 'back', title: 'Your data', back: 'nav', backValue: 'today', text: "Couldn't load your privacy settings." },
    nudges: { kind: 'backHead', title: 'How Waypoint nudges you', backLabel: 'Settings', back: 'nav', backValue: 'privacy', text: "Couldn't load settings." },
    focus: { kind: 'dark', backValue: 'today', text: "Couldn't load focus." },
    backup: { kind: 'back', title: 'Backup', back: 'nav', backValue: 'privacy', text: 'Something went wrong. Nothing was changed.' }
  };

  function errorScreenHtml() {
    var info = ERROR_SCREENS[ui.screen];
    if (!info) return null;
    if (info.kind === 'today') {
      var today = D.todayIso();
      return '<main class="screen">' +
        '<header class="header"><div class="header-left"><h1 class="h1">' + e(D.dayName(today)) + '</h1></div>' +
        '<button type="button" class="icon-btn" data-action="nav" data-screen="privacy" aria-label="Settings">' + icon('settings') + '</button></header>' +
        errorBox(info.text) + '</main>';
    }
    if (info.kind === 'plain') {
      return '<main class="screen">' + header(info.title) + errorBox(info.text) + '</main>';
    }
    if (info.kind === 'header') {
      return '<main class="screen">' + header(info.title, { right: iconBtn('nav', 'lock', 'What the coach can see', ' data-screen="privacy"') }) + errorBox(info.text) + '</main>';
    }
    if (info.kind === 'dark') {
      return '<main class="screen dark" style="gap:20px">' +
        '<header class="header with-back"><div class="header-left"><button type="button" class="icon-btn on-dark" data-action="nav" data-screen="today" aria-label="Back">' + icon('back') + '</button></div></header>' +
        '<p class="on-ink" style="font-size:17px">' + e(info.text) + '</p></main>';
    }
    if (info.kind === 'backHead') {
      return '<main class="screen">' +
        '<header class="header with-back"><div class="header-left"><button type="button" class="icon-btn" data-action="nav" data-screen="privacy" aria-label="Back">' + icon('back') + '</button><span class="header-label">' + e(info.backLabel) + '</span></div></header>' +
        '<h1 class="h1">' + e(info.title) + '</h1>' + errorBox(info.text) + '</main>';
    }
    return '<main class="screen">' +
      '<header class="header with-back"><div class="header-left"><button type="button" class="icon-btn" data-action="nav" data-screen="' + e(info.backValue || 'today') + '" aria-label="Back">' + icon('back') + '</button>' +
      (info.title ? '<h1 class="h1">' + e(info.title) + '</h1>' : '') + '</div></header>' +
      errorBox(info.text) + '</main>';
  }

  function screenHtml() {
    if (ui.previewError && ERROR_SCREENS[ui.screen]) {
      var er = errorScreenHtml();
      if (er) return er;
    }
    switch (ui.screen) {
      case 'welcome': return screenWelcome();
      case 'findGoal': return screenFindGoal();
      case 'firstSteps': return screenFirstSteps();
      case 'today': return screenToday();
      case 'route': return screenRoute();
      case 'log': return screenLog();
      case 'coach': return screenCoach();
      case 'life': return screenLife();
      case 'focus': return screenFocus();
      case 'proof': return screenProof();
      case 'review': return screenReview();
      case 'pause': return screenPause();
      case 'hardDay': return screenHardDay();
      case 'nudges': return screenNudges();
      case 'privacy': return screenPrivacy();
      case 'aiSettings': return screenAiSettings();
      case 'backup': return screenBackup();
      case 'recalls': return screenRecalls();
      case 'sleepHistory': return screenSleepHistory();
      case 'spendingHistory': return screenSpendingHistory();
      case 'dataManage': return screenDataManage();
      case 'settingsLegacy': return screenSettingsLegacy();
      case 'dailyTarget': return screenDailyTarget();
      case 'dailyClose': return screenDailyClose();
      default: return screenToday();
    }
  }

  /* ---------- screen: Welcome ---------- */
  function screenWelcome() {
    return '<main class="screen dark welcome">' +
      '<p class="brand-line">Waypoint</p>' +
      '<svg class="welcome-route" width="342" height="250" viewBox="0 0 342 250" fill="none" aria-hidden="true">' +
      '<path d="M28 232C28 168 150 206 150 142S300 120 300 34" stroke="#6E76A6" stroke-width="2" stroke-dasharray="2 8" stroke-linecap="round"/>' +
      '<path d="M28 232C28 168 150 206 150 142" stroke="#FFFFFF" stroke-width="2.5" stroke-linecap="round"/>' +
      '<circle cx="28" cy="232" r="6" fill="#FFFFFF"/><circle cx="88" cy="184" r="6" fill="#FFFFFF"/>' +
      '<circle cx="150" cy="142" r="13" fill="#F5B021"/><circle cx="232" cy="106" r="5" fill="#14193A" stroke="#8F97C2" stroke-width="2"/>' +
      '<circle cx="300" cy="34" r="8" fill="#14193A" stroke="#FFFFFF" stroke-width="2.5"/></svg>' +
      '<h1 class="display white">Pick one thing. Do a small piece of it every day.</h1>' +
      '<p class="body-lg on-ink">Small steps. Honest feedback.</p>' +
      '<div class="welcome-actions">' +
      '<button type="button" class="btn primary" data-action="nav" data-screen="findGoal" data-from="welcome">Choose a goal</button>' +
      '<button type="button" class="btn ghost-on-ink" data-action="nav" data-screen="backup" data-from="welcome">Restore a backup</button>' +
      '</div>' +
      '<p class="body-sm on-ink center">No account. AI optional.</p>' +
      '</main>';
  }

  /* ---------- screen: FindGoal ---------- */
  function findFinishOptions() {
    return goalTemplatesFinishLines(ui.findGoal.idea);
  }
  function findFinishLine() {
    if (ui.findGoal.own) return ui.findGoal.customFinish.trim();
    var opts = findFinishOptions();
    var idx = Math.min(Math.max(0, ui.findGoal.selectedIndex), opts.length - 1);
    return (opts[idx] || '').trim();
  }
  function screenFindGoal() {
    var options = findFinishOptions();
    var idx = Math.min(Math.max(0, ui.findGoal.selectedIndex), options.length - 1);
    var finishLine = findFinishLine();
    var optsHtml = options.map(function (o, i) {
      var selected = !ui.findGoal.own && i === idx;
      return '<button type="button" class="finish-option' + (selected ? ' selected' : '') + '" role="radio" aria-checked="' + (selected ? 'true' : 'false') + '" data-action="pick-finish" data-index="' + i + '">' + e(o) + '</button>';
    }).join('');
    optsHtml += '<button type="button" class="finish-option' + (ui.findGoal.own ? ' selected' : '') + '" role="radio" aria-checked="' + (ui.findGoal.own ? 'true' : 'false') + '" data-action="pick-finish-own">Write my own</button>';
    return '<main class="screen">' +
      '<header class="header with-back"><div class="header-left">' +
      '<button type="button" class="icon-btn" data-action="find-back" aria-label="Back">' + icon('back') + '</button>' +
      '<span class="header-label">1 of 2</span></div></header>' +
      '<h1 class="h1">What do you want to finish?</h1>' +
      '<div class="field-group"><label class="field-label" for="idea-input">Your idea</label>' +
      '<input id="idea-input" class="input" data-bind="find.idea" value="' + e(ui.findGoal.idea) + '" placeholder="I want to..."></div>' +
      '<div class="finish-block"><h2 class="title-md">Give it a finish line</h2>' +
      '<div class="finish-options" id="finish-options" role="radiogroup" aria-label="Finish line">' + optsHtml + '</div></div>' +
      (ui.findGoal.own ? '<div class="field-group"><label class="field-label" for="finish-custom">Finish line</label>' +
        '<input id="finish-custom" class="input" data-bind="find.customFinish" value="' + e(ui.findGoal.customFinish) + '" placeholder="What does done look like?"></div>' : '') +
      '<div class="finish-by-row">' +
      '<button type="button" class="finish-by-btn" data-action="date-open" data-target="find">' +
      '<span class="muted body">Finish by</span>' +
      '<span class="title-sm">' + (ui.findGoal.targetDate ? e(D.formatGoalDate(ui.findGoal.targetDate)) : 'Set date') + '</span></button>' +
      (ui.findGoal.targetDate ? '<button type="button" class="btn-text" data-action="find-clear-date">Clear</button>' : '') +
      '</div>' +
      '<div class="spacer"></div>' +
      '<button id="find-next" type="button" class="btn primary" data-action="find-next"' + (finishLine ? '' : ' disabled') + '>Make steps</button>' +
      '</main>';
  }
  function refreshFindGoalDom() {
    var wrap = document.getElementById('finish-options');
    if (!wrap) return;
    var options = findFinishOptions();
    var idx = Math.min(Math.max(0, ui.findGoal.selectedIndex), options.length - 1);
    var html = options.map(function (o, i) {
      var selected = !ui.findGoal.own && i === idx;
      return '<button type="button" class="finish-option' + (selected ? ' selected' : '') + '" role="radio" aria-checked="' + (selected ? 'true' : 'false') + '" data-action="pick-finish" data-index="' + i + '">' + e(o) + '</button>';
    }).join('');
    html += '<button type="button" class="finish-option' + (ui.findGoal.own ? ' selected' : '') + '" role="radio" aria-checked="' + (ui.findGoal.own ? 'true' : 'false') + '" data-action="pick-finish-own">Write my own</button>';
    wrap.innerHTML = html;
    var next = document.getElementById('find-next');
    if (next) next.disabled = !findFinishLine();
  }

  /* ---------- screen: FirstSteps ---------- */
  function screenFirstSteps() {
    var fs = ui.firstSteps;
    if (!fs) return '<main class="screen">' + errorBox('Nothing to plan yet.') + '</main>';
    var selectedIndex = Math.min(Math.max(0, fs.selectedIndex || 0), Math.max(0, fs.steps.length - 1));
    var selected = fs.steps[selectedIndex] || null;
    var rows = fs.steps.map(function (p, i) {
      var active = i === selectedIndex;
      return '<button type="button" class="first-step-row" data-action="first-edit-step" data-index="' + i + '">' +
        '<span class="step-num' + (active ? ' active' : '') + '">' + (i + 1) + '</span>' +
        '<span class="first-step-text"><span class="step-title">' + e(p.title || 'Untitled step') + '</span>' +
        (p.proof ? '<span class="body-sm muted">Proof: ' + e(p.proof) + '</span>' : '') + '</span></button>' +
        (i < fs.steps.length - 1 ? hair() : '');
    }).join('');
    var when = selected ? (
      '<div class="when-block"><h2 class="title-md">When</h2>' +
      '<button type="button" class="info-row row-btn" data-action="first-edit-step" data-index="' + selectedIndex + '">' +
      '<span class="muted body">After</span><span class="title-sm">' + e(selected.after || '—') + '</span></button>' + hair() +
      '<button type="button" class="info-row row-btn" data-action="first-edit-step" data-index="' + selectedIndex + '">' +
      '<span class="muted body">Where</span><span class="title-sm">' + e(selected.place || '—') + '</span></button>' + hair() +
      '<button type="button" class="info-row row-btn" data-action="first-edit-step" data-index="' + selectedIndex + '">' +
      '<span class="muted body">For</span><span class="title-sm">' + (selected.minutes ? e(selected.minutes + ' minutes') : '—') + '</span></button></div>'
    ) : '';
    return '<main class="screen">' +
      '<header class="header with-back"><div class="header-left">' +
      '<button type="button" class="icon-btn" data-action="first-back" aria-label="Back">' + icon('back') + '</button>' +
      '<span class="header-label">2 of 2</span></div></header>' +
      '<h1 class="h1">Start small</h1>' +
      '<p class="body-lg muted">' + fs.steps.length + ' steps, five a week</p>' +
      (fs.steps.length ? '<div class="card step-list-card">' + rows + '</div>' : '<div class="card"><p class="muted body">Add at least one step</p></div>') +
      '<button type="button" class="btn-text strong" data-action="first-add-step">Add step</button>' +
      when +
      '<div class="spacer"></div>' +
      (fs.error ? errorBox(fs.error) : '') +
      '<p class="body-sm muted center">Written on this phone. Tap to edit.</p>' +
      '<button type="button" class="btn primary' + tourHl('plan-add') + '" data-action="first-start">Start</button>' +
      '</main>';
  }

  /* ---------- screen: Today ---------- */
  function todayLogged() {
    var today = D.todayIso();
    var goal = D.activeGoal(state);
    var list = [];
    state.sleep.filter(function (n) { return n.date === today; }).forEach(function (n) {
      list.push({ at: D.parseIso(today).getTime(), order: 0, label: 'Sleep', value: D.formatSpacedMinutes(n.totalMin) });
    });
    state.balance.filter(function (b) { return b.kind === 'delta' && b.amount < 0 && b.date === today; }).forEach(function (b) {
      list.push({ at: b.at || 0, order: 1, label: D.displayLabel(b.note) || 'Spending', value: D.formatMoney(-b.amount, state.profile.currency) });
    });
    state.sessions.filter(function (s) { return s.date === today; }).forEach(function (s) {
      var g = state.goals.find(function (x) { return x.id === s.goalId; });
      var title = (g && g.title) || s.title || 'Focus';
      list.push({ at: s.at || 0, order: 2, label: title, value: D.formatSpacedMinutes(s.minutes) });
    });
    state.goals.filter(function (g) { return g.createdDate === today; }).forEach(function (g) {
      list.push({ at: g.createdAt || 0, order: 3, label: g.title, value: 'Goal' });
    });
    list.sort(function (a, b) { return a.at - b.at || a.order - b.order; });
    return list;
  }
  function screenToday() {
    var today = D.todayIso();
    var goal = D.activeGoal(state);
    var units = goal ? D.goalSteps(state, goal.id) : [];
    var doneTodayUnit = goal ? units.find(function (u) { return D.isDone(u) && (u.scheduledFor === today || u.doneDate === today); }) : null;
    var open = units.filter(function (u) { return !D.isDone(u); });
    var nextUnit = open.find(function (u) { return !u.scheduledFor || u.scheduledFor <= today; }) || open[0] || null;
    var step = goal ? nextUnit : null;
    var doneToday = goal ? doneTodayUnit : null;
    var noGoal = !goal;
    var needsFirstStep = !!goal && units.length === 0;
    var allDone = !!goal && units.length > 0 && !step;
    var logged = todayLogged();
    var settingsBtn = '<button type="button" class="icon-btn" data-action="nav" data-screen="privacy" aria-label="Settings">' + icon('settings') + '</button>';
    var html = '<main class="screen">' +
      '<header class="header"><div class="header-left"><div>' +
      '<h1 class="h1">' + D.dayName(today) + '</h1>' +
      (goal && !ui.previewError ? '<p class="body muted">' + e(goal.title) + '</p>' : '') +
      '</div></div>' + settingsBtn + '</header>';
    if (noGoal) {
      html += '<div class="card"><h2 class="title-lg">Choose a goal</h2>' +
        '<p class="muted body">Pick what you\'re working towards.</p>' +
        '<button type="button" class="btn primary" data-action="nav" data-screen="findGoal" data-from="today">Choose a goal</button></div>';
    } else if (needsFirstStep) {
      html += '<div class="card"><h2 class="title-lg">Add first step</h2>' +
        '<p class="muted body">Break it into one small step.</p>' +
        '<button type="button" class="btn primary" data-action="nav" data-screen="route">Add first step</button></div>';
    } else {
      if (doneToday) {
        html += '<div class="card tight"><div class="row gap-12">' +
          '<span class="success-check">' + icon('check', 22) + '</span>' +
          '<div><p class="label-sm success-text">Done for today</p><p class="title-md">' + e(doneToday.title) + '</p></div></div></div>';
      }
      if (step) {
        var index = units.indexOf(step) + 1;
        var cue = state.settings.nudges.setTimePlace
          ? [step.after || '', step.place || ''].filter(function (x) { return x.trim(); }).join(', ')
          : '';
        var isTomorrow = step.scheduledFor === D.addDays(today, 1);
        html += '<section class="ink-card">' +
          '<div class="row-between"><span class="label on-ink">Step ' + index + ' of ' + units.length + '</span>' +
          (step.minutes ? '<span class="label on-ink">' + step.minutes + ' min</span>' : '') + '</div>' +
          '<h2 class="headline-md white">' + e(step.title) + '</h2>' +
          '<div class="stack-4">' +
          (step.proof ? '<p class="body-lg white">' + e(step.proof) + '</p>' : '') +
          (cue ? '<p class="body on-ink">' + e(cue) + '</p>' : '') +
          (isTomorrow ? '<p class="body on-ink">Tomorrow</p>' : '') +
          '</div>' +
          '<button type="button" class="btn primary" data-action="today-start" data-id="' + step.id + '">Start</button>' +
          '</section>';
      }
      if (allDone && !doneToday) {
        html += '<div class="card">' + emptyBlock('All steps done.') + '</div>';
      } else if (allDone) {
        html += '<p class="body muted pad-x-4">All steps done.</p>';
      }
    }
    html += '<button type="button" class="today-log-row" data-action="nav" data-screen="log">' +
      '<span class="body-lg muted">What did you do?</span>' +
      '<span class="plus-box">' + icon('plus', 22) + '</span></button>' +
      '<div class="logged-block"><h2 class="label-sm muted">Logged</h2>';
    if (!logged.length) {
      html += '<p class="body muted logged-empty">Nothing logged today.</p>';
    } else {
      logged.forEach(function (item, i) {
        html += '<div class="logged-row"><span class="logged-label">' + e(item.label) + '</span><span class="body muted">' + e(item.value) + '</span></div>' +
          (i !== logged.length - 1 ? hair() : '');
      });
    }
    html += '</div></main>';
    return html;
  }
  function startFocus(stepId, from) {
    var step = state.steps.find(function (u) { return u.id === stepId; });
    if (step && (!state.focus || state.focus.stepId !== stepId)) {
      state.focus = { stepId: stepId, startedAt: Date.now() };
      save();
    }
    go('focus', { stepId: stepId, from: from || 'today' });
  }
  function stopFocusRecord() {
    if (!state.focus) return null;
    var elapsed = Date.now() - state.focus.startedAt;
    var minutes = Math.floor(elapsed / 60000);
    var step = state.steps.find(function (u) { return u.id === state.focus.stepId; });
    var goal = step ? state.goals.find(function (g) { return g.id === step.goalId; }) : null;
    if (minutes > 0 && step) {
      var at = Date.now();
      var sessionId = state.nextId++;
      var logId = state.nextId++;
      state.sessions.push({ id: sessionId, goalId: step.goalId, title: goal ? goal.title : step.title, minutes: minutes, date: D.todayIso(), at: at });
      state.logEntries.push({ id: logId, type: 'focus', date: D.todayIso(), at: at, minutes: minutes, title: step.title, sessionId: sessionId });
    }
    state.focus = null;
    save();
    return step;
  }

  /* ---------- screen: Focus ---------- */
  function screenFocus() {
    var stepId = Number(ui.params.stepId);
    var step = state.steps.find(function (u) { return u.id === stepId; });
    var backBtn = '<button type="button" class="icon-btn on-dark" data-action="focus-back" aria-label="Back">' + icon('back') + '</button>';
    if (!step) {
      return '<main class="screen dark">' +
        '<header class="header with-back"><div class="header-left">' + backBtn + '</div></header>' +
        '<p class="white title-md" style="margin-top:48px">Step not found.</p></main>';
    }
    var siblings = D.goalSteps(state, step.goalId);
    var index = siblings.indexOf(step) + 1;
    var elapsedMs = state.focus && state.focus.stepId === stepId ? Date.now() - state.focus.startedAt : 0;
    var target = Math.max(1, step.minutes || 25);
    var pct = Math.max(0, Math.min(1, elapsedMs / (target * 60000))) * 100;
    var elapsed = D.formatElapsed(elapsedMs);
    var keep = Math.floor(elapsedMs / 60000);
    return '<main class="screen dark">' +
      '<header class="header with-back"><div class="header-left">' + backBtn +
      '<span class="header-label on-ink-label">Step ' + index + ' of ' + siblings.length + '</span></div></header>' +
      '<div class="focus-top">' +
      '<p id="focus-elapsed" class="focus-time">' + elapsed + '</p>' +
      '<div id="focus-progress" class="focus-progress" role="img" aria-label="' + elapsed + ' of ' + target + ' minutes done">' +
      '<div class="focus-rail"></div><div id="focus-fill" class="focus-fill" style="width:' + pct + '%"></div>' +
      '<div id="focus-knob" class="focus-knob" style="left:calc(' + pct + '% - 9px)"></div></div></div>' +
      '<div class="focus-step"><h1 class="white focus-title">' + e(step.title) + '</h1>' +
      (step.proof ? '<p class="body-lg on-ink">' + e(step.proof) + '</p>' : '') + '</div>' +
      '<div class="spacer"></div>' +
      '<div class="focus-bottom">' +
      '<div class="row gap-12 top"><span class="on-ink">' + icon('phone', 22) + '</span>' +
      '<p class="body-lg on-ink">Phone face down until it buzzes.</p></div>' +
      '<button type="button" class="btn primary" data-action="focus-finish">Finished</button>' +
      '<button id="focus-stop-label" type="button" class="btn ghost-on-ink" data-action="focus-finish">Stop, keep ' + keep + ' min</button>' +
      '</div></main>';
  }
  var focusTicker = null;
  function syncFocusTicker() {
    var should = ui.screen === 'focus' && state.focus;
    if (should && !focusTicker) focusTicker = window.setInterval(tickFocus, 1000);
    if (!should && focusTicker) { window.clearInterval(focusTicker); focusTicker = null; }
  }
  function tickFocus() {
    if (ui.screen !== 'focus' || !state.focus) { syncFocusTicker(); return; }
    var step = state.steps.find(function (u) { return u.id === state.focus.stepId; });
    var elapsedMs = Date.now() - state.focus.startedAt;
    var target = Math.max(1, (step && step.minutes) || 25);
    var pct = Math.max(0, Math.min(1, elapsedMs / (target * 60000))) * 100;
    var elapsed = D.formatElapsed(elapsedMs);
    var el = document.getElementById('focus-elapsed');
    if (!el) { syncFocusTicker(); return; }
    el.textContent = elapsed;
    var fill = document.getElementById('focus-fill');
    if (fill) fill.style.width = pct + '%';
    var knob = document.getElementById('focus-knob');
    if (knob) knob.style.left = 'calc(' + pct + '% - 9px)';
    var prog = document.getElementById('focus-progress');
    if (prog) prog.setAttribute('aria-label', elapsed + ' of ' + target + ' minutes done');
    var stop = document.getElementById('focus-stop-label');
    if (stop) stop.textContent = 'Stop, keep ' + Math.floor(elapsedMs / 60000) + ' min';
  }

  /* ---------- screen: Log ---------- */
  function typeTabsHtml(selected) {
    var tabs = [['goal', 'Goal'], ['focus', 'Focus'], ['spending', 'Spending'], ['sleep', 'Sleep']];
    return '<div class="type-tabs" role="tablist" aria-label="Entry type">' + tabs.map(function (t) {
      var active = t[0] === selected;
      return '<button type="button" role="tab" aria-selected="' + (active ? 'true' : 'false') + '" class="type-tab' + (active ? ' active' : '') + '" data-action="log-type" data-type="' + t[0] + '">' + t[1] + '</button>';
    }).join('') + '</div>';
  }
  function confirmField(label, bind, value, type, extra) {
    return '<div class="confirm-row"><label class="muted body">' + e(label) + '</label>' +
      '<input class="confirm-input" data-bind="' + bind + '" value="' + e(value || '') + '"' + (type ? ' type="' + type + '"' : '') + (extra || '') + '></div>';
  }
  function currencyDisplay(code) { return D.currencySymbol(code); }
  function confirmCardHtml() {
    var card = ui.logCard;
    var fields = '';
    if (card.type === 'goal') {
      fields += confirmField('Title', 'card.title', card.title);
    } else if (card.type === 'focus') {
      fields += confirmField('Minutes', 'card.minutes', card.minutes, 'text', ' inputmode="numeric"');
      fields += confirmField('Goal', 'card.title', card.title);
    } else if (card.type === 'spending') {
      fields += confirmField('Amount, ' + currencyDisplay(state.profile.currency), 'card.amount', card.amount, 'text', ' inputmode="decimal"');
      fields += confirmField('Note', 'card.note', card.note);
      fields += '<div class="confirm-row"><label class="muted body" for="card-date">Day</label>' +
        '<input id="card-date" class="confirm-input" type="date" data-bind="card.date" value="' + e(card.date) + '"></div>';
    } else {
      fields += confirmField('Bed', 'card.bed', card.bed, 'text', ' placeholder="23:00"');
      fields += confirmField('Wake', 'card.wake', card.wake, 'text', ' placeholder="06:30"');
      fields += confirmField('Total minutes', 'card.minutes', card.minutes, 'text', ' inputmode="numeric"');
      fields += '<div class="confirm-row"><label class="muted body" for="card-date">Day</label>' +
        '<input id="card-date" class="confirm-input" type="date" data-bind="card.date" value="' + e(card.date) + '"></div>';
    }
    var err = ui.logError;
    var errText = err ? logErrorText(err) : '';
    return '<div class="card confirm-card">' +
      '<div><h2 class="title-lg">Is this right?</h2><p class="body muted">Not saved yet.</p></div>' +
      typeTabsHtml(card.type) + fields +
      (errText ? errorRow(errText) : '') +
      '<div class="btn-row">' +
      '<button type="button" class="btn primary" data-action="log-save">Save</button>' +
      '<button type="button" class="btn outline" data-action="log-discard">Discard</button>' +
      '</div></div>';
  }
  function logErrorText(kind) {
    var map = {
      title: 'Add a title.', titleLong: 'Keep the title under 80 characters.', goal: 'Add a goal.',
      minutes: 'Minutes must be between 1 and 600.', amount: 'Enter an amount above zero.',
      sleep: 'Sleep must be between 1 and 16 hours.', bedWake: 'Check the bed and wake times.',
      date: 'Pick a day.', save: 'Something went wrong.'
    };
    return map[kind] || 'Something went wrong.';
  }
  function screenLog() {
    var input = ui.logInput;
    var canSubmit = input.trim().length > 0 || ui.logImages > 0;
    var html = '<main class="screen">' +
      '<header class="header"><div class="header-left"><h1 class="h1">Log</h1></div></header>' +
      '<div class="log-search-row">' +
      '<div class="log-input-box">' +
      '<textarea id="log-input" class="log-input' + tourHl('log-input') + '" rows="1" aria-label="What did you do?" placeholder="What did you do?" data-bind="logInput" data-enter="log-submit">' + e(input) + '</textarea>' +
      '<label class="icon-btn attach-label" title="Attach images" aria-label="Attach images">' + icon('attach') +
      '<input type="file" accept="image/*" multiple hidden data-log-images="attach"></label>' +
      '<label class="icon-btn attach-label" title="Take photo" aria-label="Take photo">' + icon('camera') +
      '<input type="file" accept="image/*" capture="environment" hidden data-log-images="camera"></label>' +
      '</div>' +
      '<button type="button" id="log-submit" class="log-submit' + tourHl('log-submit') + '" data-action="log-submit" aria-label="Read entry"' + (canSubmit ? '' : ' disabled') + '>' + icon('arrowUp') + '</button>' +
      '</div>';
    if (ui.logImages > 0) {
      html += '<div class="images-row"><span class="body">Photos: ' + ui.logImages + '</span>' +
        '<button type="button" class="btn-text" data-action="log-remove-images">Remove photos</button></div>';
    }
    if (ui.logError && !ui.logCard) html += errorRow(logErrorText(ui.logError));
    if (ui.logSaved) {
      html += '<div class="card tight"><div class="row-between gap-12">' +
        '<span class="title-md">Saved.</span>' +
        '<button type="button" class="btn outline small undo-btn' + tourHl('log-undo') + '" data-action="log-undo">Undo</button>' +
        '</div></div>';
    }
    if (ui.logCard) html += confirmCardHtml();
    html += '<div class="try-block"><p class="body muted">Try</p>' +
      ['slept 11pm to 6:30', '45 min on the game', 'lunch RM 9.50'].map(function (txt) {
        return '<button type="button" class="try-item" data-action="log-try" data-text="' + e(txt) + '">' + e(txt) + '</button>';
      }).join('') + '</div>' +
      '</main>';
    return html;
  }
  function cardFromEntry(entry, raw, currency, fallbackType) {
    var type = entry && entry.type ? entry.type : (fallbackType || 'goal');
    var amount = '';
    if (entry && entry.amountMinor !== null && entry.amountMinor !== undefined) {
      var factor = 100;
      amount = String(entry.amountMinor / factor).replace(/\.0+$/, '');
    }
    return {
      type: type,
      title: (entry && entry.title) || '',
      note: (entry && entry.note) || '',
      minutes: entry && entry.minutes !== null && entry.minutes !== undefined ? String(entry.minutes) : '',
      amount: amount,
      date: (entry && entry.date) || D.todayIso(),
      bed: (entry && entry.bed) || '',
      wake: (entry && entry.wake) || '',
      raw: raw || (entry && entry.raw) || '',
      currency: currency || state.profile.currency
    };
  }
  function buildDraftFromCard(card) {
    var type = card.type;
    if (type === 'goal') {
      var title = String(card.title || '').trim();
      if (!title) return { error: 'title' };
      if (title.length > 80) return { error: 'titleLong' };
      return { draft: { type: 'goal', title: title, raw: card.raw } };
    }
    if (type === 'focus') {
      var minsText = String(card.minutes || '').trim();
      if (!/^\d+$/.test(minsText)) return { error: 'minutes' };
      var mins = Number(minsText);
      if (mins < 1 || mins > 600) return { error: 'minutes' };
      var ftitle = String(card.title || '').trim();
      if (!ftitle) return { error: 'goal' };
      if (ftitle.length > 120) return { error: 'titleLong' };
      return { draft: { type: 'focus', title: ftitle, minutes: mins, date: card.date || D.todayIso(), raw: card.raw } };
    }
    if (type === 'spending') {
      var amount = D.parseMinor(card.amount, state.profile.currency);
      if (amount === null || amount < 1 || amount > 100000000) return { error: 'amount' };
      var note = String(card.note || '').trim();
      var dateOk = /^\d{4}-\d{2}-\d{2}$/.test(card.date || '');
      if (!dateOk) return { error: 'date' };
      return { draft: { type: 'spending', note: note || null, amountMinor: amount, date: card.date, raw: card.raw } };
    }
    var bed = String(card.bed || '').trim();
    var wake = String(card.wake || '').trim();
    var total = null;
    if (bed && wake) {
      total = D.sleepMinutesBetween(bed, wake);
      if (total === null) return { error: 'bedWake' };
    } else if (bed || wake) {
      return { error: 'bedWake' };
    } else {
      var typed = String(card.minutes || '').trim();
      if (!/^\d+$/.test(typed)) return { error: 'sleep' };
      total = Number(typed);
    }
    if (total === null || total < 60 || total > 960) return { error: 'sleep' };
    if (!/^\d{4}-\d{2}-\d{2}$/.test(card.date || '')) return { error: 'date' };
    return { draft: { type: 'sleep', minutes: total, date: card.date, bed: bed || null, wake: wake || null, raw: card.raw } };
  }
  function saveEntry(entry) {
    var at = Date.now();
    var date = entry.date || D.todayIso();
    if (entry.type === 'goal') {
      var goalId = state.nextId++;
      var logId = state.nextId++;
      var title = String(entry.title || '').trim();
      state.goals.push({
        id: goalId, title: title, goal: '', targetDate: null, status: 'active',
        createdAt: at, createdDate: date
      });
      state.logEntries.push({ id: logId, type: 'goal', date: date, at: at, title: title });
      return { type: 'goal', id: goalId, goalId: goalId, logId: logId };
    }
    if (entry.type === 'focus') {
      var trackId = null;
      var active = D.activeGoal(state);
      if (active && active.title.trim().toLowerCase() === String(entry.title || '').trim().toLowerCase()) trackId = active.id;
      var sessionId = state.nextId++;
      var fLogId = state.nextId++;
      var minutes = entry.minutes;
      state.sessions.push({ id: sessionId, goalId: trackId, title: String(entry.title || '').trim(), minutes: minutes, date: date, at: at });
      state.logEntries.push({ id: fLogId, type: 'focus', date: date, at: at, minutes: minutes, title: entry.title || '', sessionId: sessionId });
      return { type: 'focus', id: sessionId, sessionId: sessionId, logId: fLogId };
    }
    if (entry.type === 'spending') {
      var balanceId = state.nextId++;
      var sLogId = state.nextId++;
      state.balance.push({
        id: balanceId, kind: 'delta', amount: -entry.amountMinor, date: date,
        note: entry.note || null, at: at, logId: sLogId
      });
      state.logEntries.push({ id: sLogId, type: 'spending', date: date, at: at, amountMinor: entry.amountMinor, note: entry.note || null });
      return { type: 'spending', id: balanceId, balanceId: balanceId, logId: sLogId };
    }
    var sleepDate = date;
    var totalMin = entry.minutes;
    if (entry.bed && entry.wake) totalMin = D.sleepMinutesBetween(entry.bed, entry.wake);
    if (totalMin === null || totalMin === undefined) throw new Error('sleep minutes');
    var prev = state.sleep.find(function (n) { return n.date === sleepDate; }) || null;
    var sleepId = state.nextId++;
    var slLogId = state.nextId++;
    state.sleep = state.sleep.filter(function (n) { return n.date !== sleepDate; });
    state.sleep.push({
      id: sleepId, date: sleepDate, totalMin: totalMin,
      bed: entry.bed || null, wake: entry.wake || null, at: at
    });
    state.logEntries.push({ id: slLogId, type: 'sleep', date: sleepDate, at: at, minutes: totalMin });
    return { type: 'sleep', id: sleepId, sleepId: sleepId, logId: slLogId, prevSleep: prev };
  }
  function undoEntry(handle) {
    if (!handle) return;
    if (handle.type === 'goal') {
      state.goals = state.goals.filter(function (g) { return g.id !== handle.id; });
      state.steps = state.steps.filter(function (u) { return u.goalId !== handle.id; });
    } else if (handle.type === 'focus') {
      state.sessions = state.sessions.filter(function (s) { return s.id !== handle.id; });
    } else if (handle.type === 'spending') {
      state.balance = state.balance.filter(function (b) { return b.id !== handle.id; });
    } else if (handle.type === 'sleep') {
      state.sleep = state.sleep.filter(function (n) { return n.id !== handle.id; });
      if (handle.prevSleep) state.sleep.push(handle.prevSleep);
    }
    if (handle.logId) state.logEntries = state.logEntries.filter(function (l) { return l.id !== handle.logId; });
  }
  function logSubmit() {
    var raw = ui.logInput;
    var text = raw.trim();
    if (!text && ui.logImages === 0) return;
    ui.logError = null;
    if (P.shouldOpenHardDay(text)) {
      ui.logCard = null;
      go('hardDay', { from: 'log', message: text });
      return;
    }
    var result = P.parseEntry(text, { today: D.todayIso() });
    if (result.result === 'confident') {
      try {
        var handle = saveEntry(result.entry);
        ui.logSaved = handle;
        ui.logCard = null;
        ui.logOrigin = null;
        ui.logInput = '';
        ui.logImages = 0;
        var prev = tourBump(result.type);
        save();
        if (tourAutoGo(prev)) return;
        renderAll();
      } catch (err) {
        ui.logCard = cardFromEntry(result.entry, text, state.profile.currency);
        ui.logOrigin = 'confident';
        ui.logError = 'save';
        renderAll();
      }
      return;
    }
    if (result.result === 'uncertain') {
      ui.logCard = cardFromEntry(result.entry, text, state.profile.currency);
      ui.logOrigin = 'uncertain';
    } else {
      ui.logCard = cardFromEntry(null, text, state.profile.currency, ui.logImages > 0 ? 'sleep' : 'goal');
      ui.logOrigin = 'unparsed';
    }
    ui.logSaved = null;
    renderAll();
  }

  /* ---------- screen: Proof ---------- */
  function stepMeta(after, minutes) {
    if (after && minutes) return 'After ' + after + ', ' + minutes + ' minutes';
    if (after) return 'After ' + after;
    if (minutes) return minutes + ' minutes';
    return '';
  }
  function screenProof() {
    var stepId = Number(ui.params.stepId);
    var step = state.steps.find(function (u) { return u.id === stepId; });
    var back = '<button type="button" class="icon-btn" data-action="proof-back" aria-label="Back">' + icon('back') + '</button>';
    if (!step) {
      return '<main class="screen">' +
        '<header class="header with-back"><div class="header-left">' + back + '</div></header>' +
        '<div class="empty-block"><h2 class="title-md">Step not found</h2>' +
        '<p class="muted body">It may have been removed from the route.</p>' +
        '<button type="button" class="btn outline" data-action="proof-back">Back</button></div></main>';
    }
    var siblings = D.goalSteps(state, step.goalId);
    var index = siblings.indexOf(step) + 1;
    var next = D.nextStep(siblings, step);
    var proofEnabled = state.settings.nudges.proofOfWork;
    var html = '<main class="screen">' +
      '<header class="header with-back"><div class="header-left">' + back +
      '<span class="header-label">Step ' + index + ' of ' + siblings.length + '</span></div></header>' +
      '<div class="proof-scroll">' +
      '<h2 class="title-lg">' + e(step.title) + '</h2>';
    if (proofEnabled) {
      var kind = ui.proof.kind;
      var value = ui.proof.value || '';
      var hasProof = !!(kind && value.trim());
      var stage;
      if ((kind === 'photo' || kind === 'file') && value) {
        stage = '<span class="title-md ink-text">' + e(kind === 'photo' ? 'Photo' : 'File') + '</span>' +
          '<span class="body-sm muted">' + e(value) + '</span>';
      } else if ((kind === 'link' || kind === 'line') && value) {
        stage = '<span class="body-lg ink-text">' + e(value) + '</span>';
      } else if (kind === 'link' || kind === 'line') {
        stage = '<span class="body-lg muted">' + (step.proof ? e('Done when: ' + step.proof) : 'Add proof or just tap done.') + '</span>';
      } else {
        stage = '<span class="body-lg muted">' + (step.proof ? e('Done when: ' + step.proof) : 'Add proof or just tap done.') + '</span>';
      }
      html += '<div class="proof-stage">' + stage + '</div>' +
        '<div class="proof-choices">' +
        '<label class="proof-choice' + (kind === 'photo' ? ' selected' : '') + '">Photo<input type="file" accept="image/*" hidden data-proof-file="photo"></label>' +
        '<label class="proof-choice' + (kind === 'camera' ? ' selected' : '') + '">Camera<input type="file" accept="image/*" capture="environment" hidden data-proof-file="photo"></label>' +
        '<label class="proof-choice' + (kind === 'file' ? ' selected' : '') + '">File<input type="file" hidden data-proof-file="file"></label>' +
        '<button type="button" class="proof-choice' + (kind === 'link' ? ' selected' : '') + '" data-action="proof-kind" data-kind="link">Link</button>' +
        '<button type="button" class="proof-choice' + (kind === 'line' ? ' selected' : '') + '" data-action="proof-kind" data-kind="line">Line</button>' +
        '</div>';
      if (kind === 'link') {
        html += '<div class="field-group"><label class="field-label" for="proof-value">Link</label>' +
          '<input id="proof-value" class="input" data-bind="proof.value" value="' + e(value) + '" placeholder="Paste a link"></div>';
      } else if (kind === 'line') {
        html += '<div class="field-group"><label class="field-label" for="proof-value">Line</label>' +
          '<input id="proof-value" class="input" data-bind="proof.value" value="' + e(value) + '" placeholder="One line about what you did"></div>';
      }
      if (hasProof) {
        html += '<div class="row-between"><button type="button" class="btn-text strong" data-action="proof-clear">' + (kind === 'photo' ? 'Retake photo' : 'Change') + '</button>' +
          '<span class="body muted">Saved on this phone</span></div>';
      }
    }
    html += '<div class="proof-exists"><h1 class="h1">It exists now.</h1>' +
      (step.minutes ? '<p class="body-lg muted">' + step.minutes + ' minutes planned. What would you fix?</p>' : '') +
      (!proofEnabled && step.proof ? '<p class="body muted">Done when: ' + e(step.proof) + '</p>' : '') + '</div>';
    if (next) {
      var meta = stepMeta(next.after, next.minutes);
      html += '<div class="next-step-block"><p class="label-sm muted">Tomorrow</p>' +
        '<p class="title-md">' + e(next.title) + '</p>' +
        (meta ? '<p class="body muted">' + e(meta) + '</p>' : '') + '</div>';
    }
    html += '</div>' +
      (ui.proof.error ? errorBox(ui.proof.error) : '') +
      '<button type="button" class="btn ink" data-action="proof-done">Done for today</button>' +
      '</main>';
    return html;
  }

  /* ---------- screen: Route ---------- */
  function screenRoute() {
    var goal = D.activeGoal(state);
    if (!goal) {
      return '<main class="screen">' + emptyBlock('No goal yet', 'Pick one thing to finish.',
        '<button type="button" class="btn primary" data-action="nav" data-screen="findGoal" data-from="route">Choose a goal</button>') + '</main>';
    }
    var units = D.goalSteps(state, goal.id);
    var current = D.currentStep(units);
    var doneCount = units.filter(D.isDone).length;
    var dueCount = units.filter(function (u) { return u.reviewDue; }).length;
    var html = '<main class="screen">' +
      '<header class="header"><div class="header-left"><h1 class="h1">' + e(goal.title) + '</h1></div></header>' +
      '<div class="row-between route-progress">' +
      '<p class="title-sm">' + doneCount + ' of ' + units.length + ' steps done</p>' +
      (goal.targetDate ? '<p class="body muted">Finish by ' + e(D.formatGoalDate(goal.targetDate)) + '</p>' : '') + '</div>' +
      '<button type="button" class="row-btn recall-row" data-action="nav" data-screen="recalls">' +
      '<span class="body-lg">Recall</span><span class="body muted">' + dueCount + ' due</span></button>';
    if (!units.length) {
      html += '<div class="empty-block"><h2 class="title-md">Start small</h2>' +
        '<p class="muted body">Add the first small step.</p>' +
        '<button type="button" class="btn outline' + tourHl('plan-add') + '" data-action="route-add-step">Add first step</button></div>';
    } else {
      html += '<ol class="route-list">' + units.map(function (u, i) {
        var done = D.isDone(u);
        var isCurrent = current && u.id === current.id;
        var timing = D.timingLabel(u, isCurrent, D.todayIso());
        var marker;
        if (done) marker = '<span class="route-marker done">' + icon('check', 15) + '</span>';
        else if (isCurrent) marker = '<span class="route-marker current"><span class="current-dot"></span></span>';
        else marker = '<span class="route-marker todo"></span>';
        return '<li class="route-item' + (done ? ' done' : '') + '">' +
          (i < units.length - 1 ? '<span class="route-line' + (done ? ' done' : '') + '"></span>' : '') +
          '<button type="button" class="route-row" data-action="route-edit-step" data-id="' + u.id + '">' +
          marker +
          '<span class="route-text"><span class="route-title' + (isCurrent ? ' current' : '') + (done ? ' done' : '') + '">' + e(u.title) + '</span>' +
          '<span class="route-timing">' + e(timing) + '</span></span></button></li>';
      }).join('') + '</ol>' +
        '<button type="button" class="btn-text strong' + tourHl('plan-add') + '" data-action="route-add-step">Add step</button>';
    }
    if (units.length) {
      if (!current) {
        html += '<p class="body muted center">All steps done.</p>' +
          '<button type="button" class="btn outline" data-action="nav" data-screen="today">Back to Today</button>';
      } else if (state.settings.nudges.smallSteps) {
        html += '<div class="spacer"></div><button type="button" class="btn outline" data-action="route-split-current">Make today smaller</button>';
      }
    }
    html += '</main>';
    return html;
  }
  function defaultSplitFor(step) {
    var firstMinutes = step.minutes ? Math.max(1, Math.floor(step.minutes / 2)) : null;
    var secondMinutes = step.minutes ? Math.max(1, step.minutes - (firstMinutes || 0)) : null;
    return {
      firstTitle: step.title,
      firstProof: step.proof || '',
      firstAfter: step.after || '',
      firstPlace: step.place || '',
      firstMinutes: firstMinutes ? String(firstMinutes) : '',
      secondTitle: step.title + ' (part 2)',
      secondProof: step.proof || '',
      secondAfter: step.after || '',
      secondPlace: step.place || '',
      secondMinutes: secondMinutes ? String(secondMinutes) : ''
    };
  }
  function splitStepNow(step, split) {
    var first = step;
    first.title = String(split.firstTitle).trim();
    first.proof = String(split.firstProof).trim();
    first.after = split.firstAfter || '';
    first.place = split.firstPlace || '';
    first.minutes = split.firstMinutes ? Number(split.firstMinutes) : null;
    first.status = 'todo';
    first.doneAt = null;
    first.doneDate = null;
    first.reviewDue = false;
    state.steps.filter(function (u) { return u.goalId === step.goalId && u.order > step.order; }).forEach(function (u) { u.order++; });
    var second = {
      id: state.nextId++, goalId: step.goalId, order: step.order + 1,
      title: String(split.secondTitle).trim(), proof: String(split.secondProof).trim(),
      after: split.secondAfter || '', place: split.secondPlace || '',
      minutes: split.secondMinutes ? Number(split.secondMinutes) : null,
      scheduledFor: step.scheduledFor ? D.addDays(step.scheduledFor, 1) : null,
      status: 'todo', doneAt: null, doneDate: null, reviewDue: false
    };
    state.steps.push(second);
    return second;
  }

  /* ---------- screen: Recall ---------- */
  function screenRecalls() {
    var goal = D.activeGoal(state);
    var units = goal ? D.goalSteps(state, goal.id) : [];
    var due = units.filter(function (u) { return u.reviewDue; });
    var html = '<main class="screen">' +
      '<header class="header with-back"><div class="header-left">' +
      '<button type="button" class="icon-btn" data-action="nav" data-screen="route" aria-label="Back">' + icon('back') + '</button>' +
      '<h1 class="h1">Route</h1></div></header>';
    if (!due.length) {
      html += emptyBlock('Nothing to review.');
    } else {
      html += due.map(function (u) {
        if (ui.recallStepId === u.id) {
          return '<div class="card"><h2 class="title-md">Recall</h2>' +
            (goal ? '<p class="body-sm muted">' + e(goal.title) + '</p>' : '') +
            '<p class="body" style="color:var(--muted)">' + e(u.title) + '</p>' +
            '<p class="body-lg">Explain "' + e(u.title) + '" from memory.</p>' +
            '<textarea class="input textarea" rows="3" data-bind="recallAnswer" placeholder="Explain it from memory">' + e(ui.recallAnswer || '') + '</textarea>' +
            '<div class="btn-row">' +
            '<button type="button" class="btn outline small" data-action="recall-grade" data-grade="solid">Solid</button>' +
            '<button type="button" class="btn outline small" data-action="recall-grade" data-grade="partial">Partly</button>' +
            '<button type="button" class="btn outline small" data-action="recall-grade" data-grade="weak">Weak</button></div>' +
            '<button type="button" class="btn-text" data-action="recall-skip">Skip</button></div>';
        }
        return '<div class="card"><h2 class="title-md">Recall</h2>' +
          (goal ? '<p class="body-sm muted">' + e(goal.title) + '</p>' : '') +
          '<p class="body-lg">' + e(u.title) + '</p>' +
          '<button type="button" class="btn outline" data-action="recall-open" data-id="' + u.id + '">Review this step</button></div>';
      }).join('');
    }
    html += '</main>';
    return html;
  }

  /* ---------- screen: Coach ---------- */
  function coachWeekRange() {
    var today = D.todayIso();
    var start = D.weekStartIso(today, state.profile.weekStart);
    return D.formatWeekRange(start, D.addDays(start, 6));
  }
  function coachMessagesForRender() {
    var today = D.todayIso();
    var msgs = state.coach.messages.slice();
    var ephemeral = [];
    if (!msgs.length) {
      var start = D.weekStartIso(today, state.profile.weekStart);
      var summary = D.buildWeekSummary(state, start, today);
      var reply = D.localCoachReply(state, summary, null, null, today);
      ephemeral.push({ id: 'initial', role: 'coach', kind: 'message', text: reply.headline + '\n' + reply.body.join('\n'), refs: reply.refs, createdAt: Date.now() });
      if (reply.suggestion) {
        ephemeral.push({ id: 'initial-s', role: 'coach', kind: 'suggestion', text: reply.suggestion.text, suggestion: reply.suggestion, accepted: null, createdAt: Date.now() + 1 });
      }
    }
    return { persisted: msgs.length > 0, messages: msgs.length ? msgs : ephemeral };
  }
  function coachMessageHtml(msg) {
    if (msg.role === 'user' && msg.kind === 'disagreement') {
      return '<div class="bubble-row"><div class="user-bubble">I disagree</div></div>';
    }
    if (msg.role === 'user') {
      return '<div class="bubble-row"><div class="user-bubble">' + e(msg.text) + '</div></div>';
    }
    if (msg.kind === 'suggestion') {
      if (msg.accepted !== null && msg.accepted !== undefined) return '';
      var text = msg.suggestion ? msg.suggestion.text : (msg.text || '');
      return '<div class="card suggestion-card"><p class="label-sm muted">Try this</p>' +
        '<p class="title-md">' + e(text) + '</p>' +
        '<div class="btn-row"><button type="button" class="btn primary small" data-action="coach-accept" data-id="' + e(msg.id) + '">Add it</button>' +
        '<button type="button" class="btn outline small" data-action="coach-disagree" data-id="' + e(msg.id) + '">I disagree</button></div></div>';
    }
    var lines = String(msg.text || '').split('\n').map(function (l) { return l.trim(); }).filter(function (l) { return l.length; });
    var headline = lines[0] || '';
    var body = lines.slice(1);
    var parts = '';
    if (!body.length) parts = '<p class="body-lg">' + e(headline) + '</p>';
    else parts = '<h2 class="headline-sm">' + e(headline) + '</h2>' + body.map(function (p) { return '<p class="body-lg">' + e(p) + '</p>'; }).join('');
    return '<div class="coach-message">' + parts +
      '<button type="button" class="log-link-row' + tourHl('coach-log-link') + '" data-action="nav" data-screen="review">' +
      icon('route', 18) + '<span class="body-sm muted">Your log, ' + e(coachWeekRange()) + '</span></button></div>';
  }
  function screenCoach() {
    var data = coachMessagesForRender();
    var html = '<main class="screen">' +
      '<header class="header"><div class="header-left"><h1 class="h1">Coach</h1></div>' +
      '<button type="button" class="icon-btn" data-action="nav" data-screen="privacy" aria-label="What the coach can see">' + icon('lock') + '</button></header>' +
      '<div class="coach-messages">' + data.messages.map(coachMessageHtml).join('') + '</div>' +
      '<div class="spacer"></div>' +
      '<p class="body-sm muted">Ask about this week</p>' +
      '<button type="button" class="btn outline" data-action="coach-ask" data-q="ON_TRACK">Am I on track?</button>' +
      '<button type="button" class="btn outline" data-action="coach-ask" data-q="WHAT_GOT_IN_WAY">What got in the way?</button>' +
      '<button type="button" class="btn outline" data-action="coach-ask" data-q="WHAT_TO_CHANGE">What should I change?</button>' +
      '<div class="row-end"><button type="button" class="btn-text" data-action="nav" data-screen="hardDay" data-from="coach">Hard day</button></div>' +
      '</main>';
    return html;
  }
  function askCoach(question, label) {
    var today = D.todayIso();
    var now = Date.now();
    var start = D.weekStartIso(today, state.profile.weekStart);
    var summary = D.buildWeekSummary(state, start, today);
    var reply = D.localCoachReply(state, summary, question, label, today);
    state.coach.messages.push({ id: state.nextId++, role: 'user', kind: 'message', text: label, createdAt: now });
    state.coach.messages.push({
      id: state.nextId++, role: 'coach', kind: 'message',
      text: reply.headline + '\n' + reply.body.join('\n'), refs: reply.refs, createdAt: now + 1
    });
    if (reply.suggestion) {
      state.coach.messages.push({
        id: state.nextId++, role: 'coach', kind: 'suggestion', text: reply.suggestion.text,
        suggestion: reply.suggestion, accepted: null, createdAt: now + 2
      });
    }
    save();
    renderAll();
    var wrap = document.getElementById('screen-wrap');
    if (wrap) wrap.scrollTop = wrap.scrollHeight;
  }
  function applyCoachSuggestion(suggestion) {
    if (!suggestion || !suggestion.action) return;
    var a = suggestion.action;
    if (a.kind === 'MAKE_SMALLER') {
      var step = state.steps.find(function (u) { return u.id === a.stepId; });
      if (step) splitStepNow(step, defaultSplitFor(step));
    } else if (a.kind === 'MOVE_STEP') {
      var move = state.steps.find(function (u) { return u.id === a.stepId; });
      if (move) move.scheduledFor = a.to;
    } else if (a.kind === 'SPARE_DAY') {
      var goal = D.activeGoal(state);
      if (goal) {
        D.goalSteps(state, goal.id).forEach(function (u) {
          if (!D.isDone(u) && u.scheduledFor === a.date) u.scheduledFor = D.addDays(a.date, 1);
        });
      }
    }
  }

  /* ---------- screen: Review ---------- */
  function loadReviewData() {
    var today = D.todayIso();
    var start = D.weekStartIso(today, state.profile.weekStart);
    var summary = D.buildWeekSummary(state, start, today);
    var existing = state.reviews[start];
    if (existing && existing.submittedAt) {
      return {
        weekStart: start, summary: summary,
        draft: { whatWorked: existing.whatWorked || '', whatGotInWay: existing.whatGotInWay || '', change: existing.change || '' },
        writtenBy: existing.writtenBy || 'local', writtenDate: existing.writtenDate || existing.date || today,
        thin: !!existing.thin, thinMessage: existing.thinMessage || 'Too little in your log this week to write a review.',
        saved: true
      };
    }
    var local = D.localReviewDraft(state, summary, today);
    return {
      weekStart: start, summary: summary,
      draft: { whatWorked: local.whatWorked, whatGotInWay: local.whatGotInWay, change: local.change },
      writtenBy: 'local', writtenDate: today,
      thin: local.thin, thinMessage: 'Too little in your log this week to write a review.',
      saved: false
    };
  }
  function screenReview() {
    var today = D.todayIso();
    if (!ui.review.loaded || ui.review.loaded.weekStart !== D.weekStartIso(today, state.profile.weekStart)) {
      var loaded = loadReviewData();
      ui.review = {
        loaded: loaded,
        editing: false,
        draft: Object.assign({}, loaded.draft),
        base: Object.assign({}, loaded.draft),
        saveError: false
      };
    }
    var loaded = ui.review.loaded;
    var summary = loaded.summary;
    var draft = ui.review.draft;
    var range = D.formatWeekRange(summary.from, summary.to);
    var rowsHtml = summary.rows.map(function (row) {
      var missed = row.status === 'missed';
      var status = row.status === 'done' ? 'Done' : (missed ? 'Missed' : 'Free');
      return '<tr class="' + (missed ? 'missed-row' : '') + '">' +
        '<th scope="row">' + D.shortWeekday(row.date) + '</th>' +
        '<td' + (missed ? ' class="strong"' : ' class="muted-cell"') + '>' + status + '</td>' +
        '<td class="right">' + D.formatTableDuration(row.focusMin) + '</td>' +
        '<td class="right' + (missed ? ' strong' : '') + '">' + (row.sleepMin !== null ? D.formatTableDuration(row.sleepMin) : '—') + '</td></tr>';
    }).join('');
    var weekCell = '<tr class="week-row"><th scope="row">Week</th><td>' + summary.stepsDone + ' of ' + summary.stepsPlanned + '</td>' +
      '<td class="right">' + D.formatTableDuration(summary.focusMin) + '</td>' +
      '<td class="right">' + (summary.sleepAvgMin !== null ? 'avg ' + D.formatTableDuration(summary.sleepAvgMin) : '—') + '</td></tr>';
    var sections;
    if (loaded.thin) {
      sections = '<p class="body-lg thin-review">' + e(loaded.thinMessage) + '</p>';
    } else if (ui.review.editing) {
      sections = '<div class="review-sections">' +
        '<label class="field-group"><span class="label-sm muted">What worked</span>' +
        '<textarea class="input textarea" rows="2" data-bind="review.whatWorked">' + e(draft.whatWorked) + '</textarea></label>' +
        '<label class="field-group"><span class="label-sm muted">What got in the way</span>' +
        '<textarea class="input textarea" rows="2" data-bind="review.whatGotInWay">' + e(draft.whatGotInWay) + '</textarea></label>' +
        '<div class="review-this-week"><label class="field-group"><span class="label-sm muted">This week</span>' +
        '<textarea class="input textarea" rows="2" data-bind="review.change">' + e(draft.change) + '</textarea></label></div></div>';
    } else {
      sections = '<div class="review-sections">' +
        '<div><h2 class="label-sm muted">What worked</h2><p class="body-review">' + e(draft.whatWorked) + '</p></div>' +
        '<div><h2 class="label-sm muted">What got in the way</h2><p class="body-review">' + e(draft.whatGotInWay) + '</p></div>' +
        '<div class="review-this-week"><h2 class="label-sm muted">This week</h2><p class="title-lg">' + e(draft.change) + '</p></div></div>';
    }
    return '<main class="screen review-screen">' +
      '<header class="header with-back"><div class="header-left">' +
      '<button type="button" class="icon-btn" data-action="review-back" aria-label="Back">' + icon('back') + '</button>' +
      '<span class="header-label">' + e(range) + '</span></div></header>' +
      '<h1 class="h1 review-headline">' + e(D.reviewHeadline(summary.stepsDone, summary.stepsPlanned)) + '</h1>' +
      '<table class="review-table"><thead><tr><th class="col-day">Day</th><th class="col-step">Step</th><th class="col-focus right">Focus</th><th class="col-slept right">Slept</th></tr></thead>' +
      '<tbody>' + rowsHtml + '</tbody><tfoot>' + weekCell + '</tfoot></table>' +
      '<p class="body-sm muted">Written on this phone · ' + e(D.formatReviewDate(loaded.writtenDate)) + '</p>' +
      (ui.review.saveError ? errorBox("Couldn't save the review.") : '') +
      sections +
      '<div class="spacer"></div>' +
      '<div class="btn-row">' +
      '<button type="button" class="btn primary" data-action="review-use">Use this</button>' +
      '<button type="button" class="btn outline" data-action="review-edit">' + (ui.review.editing ? 'Cancel' : 'Edit') + '</button>' +
      '</div></main>';
  }
  function saveReview() {
    var loaded = ui.review.loaded;
    if (!loaded) return;
    var today = D.todayIso();
    var draft = ui.review.draft;
    state.reviews[loaded.weekStart] = {
      whatWorked: String(draft.whatWorked || '').trim(),
      whatGotInWay: String(draft.whatGotInWay || '').trim(),
      change: String(draft.change || '').trim(),
      writtenBy: 'local',
      submittedAt: Date.now(),
      date: today,
      writtenDate: today,
      thin: loaded.thin,
      thinMessage: loaded.thin ? loaded.thinMessage : ''
    };
    var prev = tourBump('review');
    save();
    go('today');
    return prev;
  }

  /* ---------- screen: Life ---------- */
  function missedNextStep(day, units) {
    if (units.some(function (u) { return u.scheduledFor; })) {
      return units.some(function (u) { return u.scheduledFor === day && !D.isDone(u); });
    }
    var doneThatDay = units.some(function (u) { return u.doneDate === day; });
    var openThatDay = units.some(function (u) { return !D.isDone(u) && (!u.doneDate || u.doneDate > day); });
    return day < D.todayIso() && openThatDay && !doneThatDay;
  }
  function lifeCard(title, rows, action, actionLabel) {
    var rowsHtml = rows.map(function (r, i) {
      return '<span class="life-row"><span class="body-lg muted">' + e(r[0]) + '</span><span class="body-lg strong">' + e(r[1]) + '</span></span>' +
        (i < rows.length - 1 ? '<span class="hairline"></span>' : '');
    }).join('');
    return '<button type="button" class="life-card" data-action="' + action + '" data-screen="' + e(actionLabel) + '" aria-label="' + e(title + ' ' + actionLabel) + '">' +
      '<span class="title-lg">' + e(title) + '</span>' + rowsHtml + '</button>';
  }
  function screenLife() {
    var today = D.todayIso();
    var weekStart = D.weekStartIso(today, state.profile.weekStart);
    var weekEnd = D.addDays(weekStart, 7);
    var weekRecords = state.sleep.filter(function (n) { return n.date >= weekStart && n.date < weekEnd; });
    var lastNight = state.sleep.find(function (n) { return n.date === today; });
    var weeklyAvg = weekRecords.length ? Math.floor(weekRecords.reduce(function (s, n) { return s + n.totalMin; }, 0) / weekRecords.length) : null;
    var targetText = state.profile.sleepMin === state.profile.sleepMax
      ? D.formatSpacedMinutes(state.profile.sleepMin)
      : D.formatSpacedMinutes(state.profile.sleepMin) + ' – ' + D.formatSpacedMinutes(state.profile.sleepMax);
    var monthPrefix = today.slice(0, 7);
    var spendingEvents = state.balance.filter(function (b) { return b.kind === 'delta' && b.amount < 0; });
    var todaySpend = spendingEvents.filter(function (b) { return b.date === today; }).reduce(function (s, b) { return s - b.amount; }, 0);
    var monthSpend = spendingEvents.filter(function (b) { return String(b.date).slice(0, 7) === monthPrefix; }).reduce(function (s, b) { return s - b.amount; }, 0);
    var monthName = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'][Number(today.slice(5, 7)) - 1];
    var monthText = D.formatMoney(monthSpend, state.profile.currency);
    if (state.profile.monthlySpendingMinor !== null && state.profile.monthlySpendingMinor !== undefined) {
      monthText += ' of ' + D.formatMoney(state.profile.monthlySpendingMinor, state.profile.currency);
    }
    var spendingRows = [
      ['Today', D.formatMoney(todaySpend, state.profile.currency)],
      [monthName, monthText]
    ];
    if (state.profile.savingsGoalMinor !== null && state.profile.savingsGoalMinor !== undefined) {
      var balance = state.balance.reduce(function (sum, b) { return sum + (Number(b.amount) || 0); }, 0);
      if (balance < 0) balance = 0;
      spendingRows.push([
        state.profile.savingsName || 'Savings',
        D.formatMoney(balance, state.profile.currency) + ' of ' + D.formatMoney(state.profile.savingsGoalMinor, state.profile.currency)
      ]);
    }
    var goal = D.activeGoal(state);
    var units = goal ? D.goalSteps(state, goal.id) : [];
    var patternNights = state.sleep.filter(function (n) { return n.totalMin < 360 && missedNextStep(D.addDays(n.date, 1), units); }).length;
    var html = '<main class="screen">' +
      '<header class="header"><div class="header-left"><h1 class="h1">Life</h1></div></header>' +
      lifeCard('Sleep', [
        ['Last night', lastNight ? D.formatSpacedMinutes(lastNight.totalMin) : '—'],
        ['Weekly average', weeklyAvg !== null ? D.formatSpacedMinutes(weeklyAvg) : '—'],
        ['Your target', targetText]
      ], 'nav', 'sleepHistory') +
      lifeCard('Spending', spendingRows, 'nav', 'spendingHistory') +
      '<div class="pattern-block">' +
      (patternNights >= 2
        ? '<p class="title-md">Under 6 hours of sleep, you missed the next step.</p>' +
          '<p class="body muted">' + (patternNights === 2 ? 'Only two nights so far' : 'Only ' + patternNights + ' nights so far') + '</p>'
        : '<p class="body muted">Too few nights to see a pattern.</p>') +
      '</div>' +
      '<div class="spacer"></div>' +
      '<button type="button" class="btn outline" data-action="nav" data-screen="log">Add entry</button>' +
      '</main>';
    return html;
  }

  /* ---------- screens: histories ---------- */
  function screenSleepHistory() {
    var records = state.sleep.slice().sort(function (a, b) { return a.date < b.date ? 1 : (a.date > b.date ? -1 : 0); });
    var html = '<main class="screen">' +
      '<header class="header with-back"><div class="header-left">' +
      '<button type="button" class="icon-btn" data-action="nav" data-screen="life" aria-label="Back">' + icon('back') + '</button>' +
      '<h1 class="h1">Sleep</h1></div></header>';
    if (!records.length) {
      html += '<div class="empty-block"><h2 class="title-md">No nights yet.</h2>' +
        '<button type="button" class="btn primary" data-action="sleep-new">Add a night</button></div>';
    } else {
      html += records.map(function (r) {
        return '<button type="button" class="card tight list-card" data-action="sleep-edit" data-id="' + r.id + '">' +
          '<span class="body-lg">' + e(D.formatMediumDate(r.date)) + '</span>' +
          '<span class="title-sm">' + e(D.formatSpacedMinutes(r.totalMin)) + '</span></button>';
      }).join('') +
        '<button type="button" class="btn primary" data-action="sleep-new">Add a night</button>';
    }
    html += '</main>';
    return html;
  }
  function screenSpendingHistory() {
    var records = state.balance.slice().sort(function (a, b) { return (b.at || 0) - (a.at || 0); });
    var html = '<main class="screen">' +
      '<header class="header with-back"><div class="header-left">' +
      '<button type="button" class="icon-btn" data-action="nav" data-screen="life" aria-label="Back">' + icon('back') + '</button>' +
      '<h1 class="h1">Spending</h1></div></header>';
    if (!records.length) {
      html += emptyBlock('No spending yet.');
    } else {
      html += records.map(function (r) {
        var label = D.displayLabel(r.note) || 'Spending';
        var amount = r.kind === 'set' ? '= ' + D.formatMoney(r.amount, state.profile.currency) : D.formatMoneyDelta(r.amount, state.profile.currency);
        return '<div class="card tight spending-card">' +
          '<button type="button" class="spend-main" data-action="spend-delete-open" data-id="' + r.id + '">' +
          '<span class="spend-text"><span class="body-lg">' + e(label) + '</span>' +
          '<span class="body-sm muted">' + e(D.formatMediumDate(r.date)) + '</span></span>' +
          '<span class="title-sm">' + e(amount) + '</span></button>' +
          '<button type="button" class="btn-text danger" data-action="spend-delete-open" data-id="' + r.id + '">Delete</button></div>';
      }).join('');
    }
    html += '</main>';
    return html;
  }

  /* ---------- screen: Pause ---------- */
  function openStepToday() {
    var goal = D.activeGoal(state);
    var units = goal ? D.goalSteps(state, goal.id) : [];
    return D.currentStep(units);
  }
  function screenPause() {
    var step = openStepToday();
    var checkTime = state.settings.checkInTime || '21:00';
    return '<main class="screen pause-screen">' +
      '<header class="header"><div class="header-left"><span class="body-sm muted strong">' + e(D.formatCheckInTime(checkTime)) + ' check-in</span></div>' +
      '<button type="button" class="icon-btn" data-action="pause-close" aria-label="Close">' + icon('close') + '</button></header>' +
      '<div class="pause-main">' +
      '<h1 class="display">Five minutes?</h1>' +
      '<p class="body-lg muted">Just draw the outline.</p>' +
      (!step ? '<p class="body muted">No open step today.</p>' : '') +
      '</div>' +
      '<div class="spacer"></div>' +
      '<div class="pause-actions">' +
      '<button type="button" class="btn primary" data-action="pause-start"' + (!step ? ' disabled' : '') + '>Start</button>' +
      '<button type="button" class="btn outline" data-action="pause-tomorrow"' + (!step ? ' disabled' : '') + '>Tomorrow</button>' +
      '<button type="button" class="btn ghost" data-action="pause-close">Not tonight</button>' +
      '<button type="button" class="btn-text muted" data-action="nav" data-screen="nudges">You set this check-in</button>' +
      '</div></main>';
  }

  /* ---------- screen: HardDay ---------- */
  function screenHardDay() {
    var isMy = state.profile.region === 'MY';
    var bubble = (ui.hardDayMessage && ui.hardDayMessage.trim()) || 'Everything feels like too much today';
    var contactName = state.settings.trustedContactName;
    var contactNumber = state.settings.trustedContactNumber;
    var contactLabel = contactNumber ? 'Message ' + (contactName || contactNumber) : 'Choose someone you trust';
    var contactRow;
    if (contactNumber) {
      var smsNumber = String(contactNumber).replace(/[^\d+]/g, '');
      contactRow = '<a class="hard-row" href="sms:' + e(smsNumber) + '">' +
        '<span class="hard-icon">' + icon('person') + '</span>' +
        '<span class="hard-text"><span class="hard-title">' + e(contactLabel) + '</span>' +
        '<span class="body-sm muted">You write it, you send it</span></span>' + icon('chevron', 18) + '</a>' + hair();
    } else {
      contactRow = '<button type="button" class="hard-row" data-action="contact-open">' +
        '<span class="hard-icon">' + icon('person') + '</span>' +
        '<span class="hard-text"><span class="hard-title">' + e(contactLabel) + '</span>' +
        '<span class="body-sm muted">You write it, you send it</span></span>' + icon('chevron', 18) + '</button>' + hair();
    }
    var helplineRow;
    if (isMy) {
      helplineRow = '<a class="hard-row" href="tel:0376272929">' +
        '<span class="hard-icon">' + icon('phone') + '</span>' +
        '<span class="hard-text"><span class="hard-title">Call Befrienders KL</span>' +
        '<span class="body-sm muted">03-7627 2929, 24 hours, free</span></span>' + icon('chevron', 18) + '</a>' + hair();
    } else {
      helplineRow = '<a class="hard-row" href="https://findahelpline.com" target="_blank" rel="noopener noreferrer">' +
        '<span class="hard-icon">' + icon('phone') + '</span>' +
        '<span class="hard-text"><span class="hard-title">Find a helpline</span>' +
        '<span class="body-sm muted">https://findahelpline.com</span></span>' + icon('chevron', 18) + '</a>' + hair();
    }
    var danger = isMy
      ? 'If you might be in danger now, call <a class="inline-link" href="tel:999">999</a>.'
      : 'If you might be in danger now, call your local emergency number.';
    var html = '<main class="screen hard-screen">' +
      '<header class="header with-back"><div class="header-left">' +
      '<button type="button" class="icon-btn" data-action="hard-back" aria-label="Back">' + icon('back') + '</button>' +
      '<span class="header-label">Coach</span></div></header>' +
      '<div class="bubble-row"><div class="user-bubble">' + e(bubble) + '</div></div>' +
      '<div class="stack-12"><h1 class="hard-headline">That sounds heavy.</h1>' +
      '<p class="body-lg">I am an app. A person can help more than I can. Who could you tell?</p></div>' +
      '<div class="hard-card">' + contactRow + helplineRow +
      '<button type="button" class="hard-row" data-action="hard-writing">' +
      '<span class="hard-icon">' + icon('chat') + '</span>' +
      '<span class="hard-text"><span class="hard-title">Keep writing here</span>' +
      '<span class="body-sm muted">Private note</span></span>' + icon('chevron', 18) + '</button></div>';
    if (ui.hardWriting) {
      html += '<div class="stack-10">' +
        '<textarea class="input textarea hard-note" rows="4" data-bind="hardNote" placeholder="Write what you want. It stays on this phone.">' + e(ui.hardNote || '') + '</textarea>' +
        '<button type="button" class="btn primary" data-action="hard-note-save"' + ((ui.hardNote || '').trim() ? '' : ' disabled') + '>Save</button>' +
        (ui.hardSaved ? '<p class="body-sm success-text">Saved on this phone.</p>' : '') + '</div>';
    }
    html += '<p class="danger-line">' + danger + '</p>' +
      '<div class="spacer"></div>' +
      '<button type="button" class="btn ink" data-action="hard-rest">Rest today</button>' +
      '<p class="body-sm muted center">The step moves to tomorrow.</p>' +
      '</main>';
    return html;
  }

  /* ---------- screen: Nudges ---------- */
  function switchRow(key, title, subtitle) {
    var checked = !!state.settings.nudges[key];
    return '<div class="nudge-row"><div class="nudge-text"><span class="nudge-title">' + e(title) + '</span>' +
      '<span class="body-sm muted">' + e(subtitle) + '</span></div>' +
      '<button type="button" class="switch-hit" role="switch" aria-checked="' + (checked ? 'true' : 'false') + '" aria-label="' + e(title) + '" data-action="nudge-toggle" data-key="' + key + '">' +
      '<span class="switch' + (checked ? ' on' : '') + '"><span class="knob"></span></span></button></div>';
  }
  function screenNudges() {
    var n = state.settings.nudges;
    return '<main class="screen">' +
      '<header class="header with-back"><div class="header-left">' +
      '<button type="button" class="icon-btn" data-action="nav" data-screen="privacy" aria-label="Back">' + icon('back') + '</button>' +
      '<span class="header-label">Settings</span></div></header>' +
      '<h1 class="h1">How Waypoint nudges you</h1>' +
      '<div class="nudge-list">' +
      switchRow('smallSteps', 'Small steps', 'Easier to start') + hair() +
      switchRow('setTimePlace', 'A set time and place', 'Easier to remember') + hair() +
      switchRow('eveningCheckIn', 'Evening check-in', D.formatCheckInShort(state.settings.checkInTime) + ', only if the step is open') + hair() +
      switchRow('proofOfWork', 'Proof of work', 'You can see progress') + hair() +
      '<button type="button" class="row-btn checkin-row" data-action="nudge-time">' +
      '<span class="nudge-title">Check-in time</span>' +
      '<span class="body muted">' + e(D.formatCheckInTime(state.settings.checkInTime)) + '</span>' + icon('chevron', 18) + '</button>' +
      '</div>' +
      '<div class="card never-card"><h2 class="title-md">Never</h2>' +
      '<p class="body-lg muted">Streaks to lose, surprise rewards, guilt, endless feeds or ads</p></div>' +
      '</main>';
  }

  /* ---------- screen: Privacy ---------- */
  function screenPrivacy() {
    return '<main class="screen">' +
      '<header class="header with-back"><div class="header-left">' +
      '<button type="button" class="icon-btn" data-action="nav" data-screen="today" aria-label="Back">' + icon('back') + '</button>' +
      '<h1 class="h1">Your data</h1></div></header>' +
      '<div class="card"><h2 class="privacy-heading">On this phone</h2>' +
      '<p class="privacy-body">Everything you log. No Waypoint server.</p></div>' +
      '<div class="card"><h2 class="privacy-heading">Sent to DeepSeek if you use AI</h2>' +
      '<p class="privacy-body">Your message and a short summary. Never photos or your full log.</p>' +
      '<button type="button" class="btn outline small' + tourHl('privacy-ai') + '" data-action="nav" data-screen="aiSettings">Turn AI on</button></div>' +
      '<div class="card"><h2 class="privacy-heading">Backup to your Google Drive</h2>' +
      '<p class="privacy-body">Encrypted on this phone first. Lose the passphrase, lose the backup.</p>' +
      '<button type="button" class="btn outline small' + tourHl('privacy-backup') + '" data-action="nav" data-screen="backup">Set up backup</button></div>' +
      '<div class="card privacy-links">' +
      '<button type="button" class="privacy-link-row" data-action="nav" data-screen="nudges"><span>How Waypoint nudges you</span>' + icon('chevron', 18) + '</button>' + hair() +
      '<button type="button" class="privacy-link-row" data-action="nav" data-screen="dataManage"><span>Export or delete everything</span>' + icon('chevron', 18) + '</button>' + hair() +
      '<button type="button" class="privacy-link-row" data-action="nav" data-screen="settingsLegacy"><span>More settings</span>' + icon('chevron', 18) + '</button>' + hair() +
      '<button type="button" class="privacy-link-row" data-action="nav" data-screen="dailyClose"><span>End of day</span>' + icon('chevron', 18) + '</button>' +
      '</div>' +
      '<p class="body-sm muted pad-x-4">Data is stored on your phone. Only what you send to the AI, and encrypted backups you turn on, leave it.</p>' +
      '</main>';
  }

  /* ---------- screens: AI and Backup ---------- */
  function androidNotice() {
    return ui.notice ? '<p class="notice" role="status">' + e(ui.notice) + '</p>' : '';
  }
  function screenAiSettings() {
    return '<main class="screen">' +
      '<header class="header with-back"><div class="header-left">' +
      '<button type="button" class="icon-btn" data-action="nav" data-screen="privacy" aria-label="Back">' + icon('back') + '</button>' +
      '<h1 class="h1">AI</h1></div></header>' +
      androidNotice() +
      '<div class="card"><h2 class="title-md">AI is off</h2>' +
      '<p class="body muted">Everything works without it. Turn it on to send a message and a short summary to DeepSeek. Never photos or your full log.</p>' +
      '<button type="button" class="btn primary" data-action="android-only">Turn AI on</button></div>' +
      '<div class="card"><h2 class="title-md">DeepSeek API key</h2>' +
      '<p class="body muted">No key saved.</p>' +
      '<p class="body-sm muted">Stored encrypted on this phone. Never backed up.</p>' +
      '<div class="info-row"><span class="body muted">Model</span><span class="title-sm">deepseek-flash</span></div>' + hair() +
      '<div class="info-row"><span class="body muted">Monthly budget (CNY)</span><span class="title-sm">50</span></div>' +
      '<button type="button" class="btn outline small" data-action="android-only">Set up key</button></div>' +
      '<p class="body-sm muted">Everything else still works without AI.</p>' +
      '</main>';
  }
  function screenBackup() {
    var backScreen = ui.params.from === 'welcome' ? 'welcome' : 'privacy';
    return '<main class="screen">' +
      '<header class="header with-back"><div class="header-left">' +
      '<button type="button" class="icon-btn" data-action="nav" data-screen="' + backScreen + '" aria-label="Back">' + icon('back') + '</button>' +
      '<h1 class="h1">Backup</h1></div></header>' +
      androidNotice() +
      '<div class="card"><h2 class="title-md">Backup is off</h2>' +
      '<p class="body muted">Set a passphrase to turn it on. Encrypted on this phone first. Lose the passphrase, lose the backup.</p>' +
      '<button type="button" class="btn primary" data-action="android-only">Set up backup</button></div>' +
      '<div class="card"><h2 class="title-md">Google Drive</h2>' +
      '<p class="body muted">Not connected</p>' +
      '<p class="body-sm muted">Waypoint can only see its own hidden app data folder in Drive.</p>' +
      '<button type="button" class="btn outline small" data-action="android-only">Connect Google Drive</button></div>' +
      '<div class="card"><h2 class="title-md">Restore a backup</h2>' +
      '<p class="body-sm muted">Connect Google Drive to list backups.</p>' +
      '<button type="button" class="btn outline small" data-action="android-only">Load backups</button></div>' +
      '</main>';
  }

  /* ---------- screen: Data manage ---------- */
  function screenDataManage() {
    return '<main class="screen">' +
      '<header class="header with-back"><div class="header-left">' +
      '<button type="button" class="icon-btn" data-action="nav" data-screen="privacy" aria-label="Back">' + icon('back') + '</button>' +
      '<h1 class="h1">Your data</h1></div></header>' +
      '<p class="body muted pad-x-4">Data is stored on your phone. Only what you send to the AI, and encrypted backups you turn on, leave it.</p>' +
      '<div class="card"><p class="body-sm muted">Saves a JSON file on this phone, then lets you share it.</p>' +
      '<button type="button" class="btn primary" data-action="export-data">Export everything</button>' +
      (ui.exportNotice ? '<p class="body-sm success-text" role="status">' + e(ui.exportNotice) + '</p>' : '') + '</div>' +
      '<div class="card"><p class="body-sm muted">This permanently deletes every goal, step, log, proof, sleep night, spending entry, review, coach message and private note on this phone. It also removes your DeepSeek key, GitHub token and backup passphrase, and resets the app to first run.</p>' +
      '<button type="button" class="btn outline small" data-action="delete-open">Delete everything</button></div>' +
      '</main>';
  }

  /* ---------- screens: legacy settings, daily plan, daily close ---------- */
  function screenSettingsLegacy() {
    var s = state.settings;
    var profile = state.profile;
    var tz = 'Device (' + (Intl.DateTimeFormat().resolvedOptions().timeZone || 'local') + ')';
    var weekNames = { 0: 'Sunday', 1: 'Monday', 6: 'Saturday' };
    return '<main class="screen">' +
      '<header class="header with-back"><div class="header-left">' +
      '<button type="button" class="icon-btn" data-action="nav" data-screen="privacy" aria-label="Back">' + icon('back') + '</button>' +
      '<h1 class="h1">Settings</h1></div></header>' +
      '<div class="card settings-card"><h2 class="title-md">Profile</h2>' +
      '<div class="info-row"><span class="body muted">Language</span><span class="title-sm">English</span></div>' + hair() +
      '<button type="button" class="row-btn info-row" data-action="text-edit" data-target="displayName" data-label="Name" data-title="Name"><span class="body muted">Name</span><span class="title-sm">' + e(profile.displayName || 'Set') + '</span></button>' + hair() +
      '<div class="info-row"><span class="body muted">Time zone</span><span class="body-sm strong">' + e(tz) + '</span></div>' + hair() +
      '<label class="info-row"><span class="body muted">Week starts on</span><select class="inline-select" data-change="profile.weekStart" aria-label="Week starts on">' +
      '<option value="1"' + (profile.weekStart === 1 ? ' selected' : '') + '>Mon</option>' +
      '<option value="0"' + (profile.weekStart === 0 ? ' selected' : '') + '>Sun</option>' +
      '<option value="6"' + (profile.weekStart === 6 ? ' selected' : '') + '>Sat</option></select></label>' + hair() +
      '<label class="info-row"><span class="body muted">Currency</span><select class="inline-select" data-change="profile.currency" aria-label="Currency">' +
      '<option value="MYR"' + (profile.currency === 'MYR' ? ' selected' : '') + '>MYR (RM)</option>' +
      '<option value="USD"' + (profile.currency === 'USD' ? ' selected' : '') + '>USD ($)</option>' +
      '<option value="CNY"' + (profile.currency === 'CNY' ? ' selected' : '') + '>CNY (¥)</option></select></label></div>' +
      '<div class="card settings-card"><h2 class="title-md">Plan and reminders</h2>' +
      '<button type="button" class="row-btn info-row" data-action="nav" data-screen="dailyTarget"><span class="body muted">Daily plan</span>' + icon('chevron', 18) + '</button>' + hair() +
      '<div class="info-row"><span class="body muted">End-of-day reminder</span><span class="title-sm">22:30</span></div>' + hair() +
      '<div class="info-row"><span class="body muted">Weekly review day</span><span class="title-sm">' + e(weekNames[s.weeklyReviewDay] || 'Sunday') + '</span></div>' + hair() +
      '<div class="info-row"><span class="body muted">Weekly review time</span><span class="title-sm">20:00</span></div>' + hair() +
      '<label class="info-row"><span class="body muted">Quiz me after reading</span><input type="checkbox" data-change="setting.readingRecall"' + (s.readingRecall ? ' checked' : '') + '></label></div>' +
      '<div class="card settings-card"><h2 class="title-md">DeepSeek</h2>' +
      '<p class="body-sm muted">AI is off. All AI actions say "Only in the Android app".</p>' +
      '<button type="button" class="btn outline small" data-action="nav" data-screen="aiSettings">Open AI settings</button></div>' +
      '<div class="card settings-card"><h2 class="title-md">GitHub</h2>' +
      '<p class="body-sm muted">Shows your commits on Project goals.</p>' +
      '<button type="button" class="btn outline small" data-action="android-only">Set up GitHub</button>' + androidNotice() + '</div>' +
      '<div class="card settings-card"><h2 class="title-md">Sleep</h2>' +
      '<button type="button" class="row-btn info-row" data-action="text-edit" data-target="sleepAppHint" data-label="Sleep app (for screenshots)" data-title="Sleep app"><span class="body muted">Your sleep app</span><span class="title-sm">' + e(profile.sleepAppHint || 'Set') + '</span></button></div>' +
      '<div class="card settings-card"><h2 class="title-md">Backup to Google Drive</h2>' +
      '<p class="body-sm muted">Encrypted on this phone first. Lose the passphrase, lose the backup.</p>' +
      '<button type="button" class="btn outline small" data-action="nav" data-screen="backup">Open backup</button></div>' +
      '</main>';
  }
  function screenDailyTarget() {
    var t = state.settings.dailyTarget;
    return '<main class="screen">' +
      '<header class="header with-back"><div class="header-left">' +
      '<button type="button" class="icon-btn" data-action="nav" data-screen="settingsLegacy" aria-label="Back">' + icon('back') + '</button>' +
      '<h1 class="h1">Daily plan</h1></div></header>' +
      '<div class="card">' +
      '<div class="nudge-row"><div class="nudge-text"><span class="nudge-title">Remind me after 3 hours with no log</span></div>' +
      '<button type="button" class="switch-hit" role="switch" aria-checked="' + (t.nudges ? 'true' : 'false') + '" aria-label="Remind me after 3 hours with no log" data-action="daily-target-toggle" data-key="nudges">' +
      '<span class="switch' + (t.nudges ? ' on' : '') + '"><span class="knob"></span></span></button></div>' + hair() +
      '<div class="info-row"><label class="body muted" for="dt-focus">Total focus minutes</label>' +
      '<input id="dt-focus" class="small-number" type="number" min="0" inputmode="numeric" data-bind="settings.dailyTarget.focusMin" value="' + e(t.focusMin) + '"></div>' + hair() +
      '<div class="info-row"><label class="body muted" for="dt-units">Total steps done</label>' +
      '<input id="dt-units" class="small-number" type="number" min="0" inputmode="numeric" data-bind="settings.dailyTarget.units" value="' + e(t.units) + '"></div>' + hair() +
      '<div class="nudge-row"><div class="nudge-text"><span class="nudge-title">Exercise today</span></div>' +
      '<button type="button" class="switch-hit" role="switch" aria-checked="' + (t.exercise ? 'true' : 'false') + '" aria-label="Exercise today" data-action="daily-target-toggle" data-key="exercise">' +
      '<span class="switch' + (t.exercise ? ' on' : '') + '"><span class="knob"></span></span></button></div>' +
      '</div></main>';
  }
  function screenDailyClose() {
    var logged = todayLogged();
    return '<main class="screen">' +
      '<header class="header with-back"><div class="header-left">' +
      '<button type="button" class="icon-btn" data-action="nav" data-screen="privacy" aria-label="Back">' + icon('back') + '</button>' +
      '<h1 class="h1">End of day</h1></div></header>' +
      '<div class="card"><h2 class="title-md">Today</h2>' +
      (logged.length ? logged.map(function (x) { return '<p class="body muted">' + e(x.label + ' · ' + x.value) + '</p>'; }).join('') : '<p class="body muted">Nothing logged today.</p>') +
      '</div>' +
      '<div class="card"><h2 class="title-md">Tomorrow\'s most important thing</h2>' +
      '<textarea class="input textarea" rows="3" data-bind="dailyCloseTomorrow" aria-label="Tomorrow\'s most important thing">' + e(ui.dailyCloseTomorrow || '') + '</textarea>' +
      '<button type="button" class="btn primary" data-action="daily-close-save">Save</button></div>' +
      '</main>';
  }

  /* ---------- dialogs ---------- */
  function dialogField(label, bind, value, type, extra) {
    return '<div class="field-group"><label class="field-label">' + e(label) + '</label>' +
      '<input class="input" data-bind="' + bind + '" value="' + e(value === null || value === undefined ? '' : value) + '"' + (type ? ' type="' + type + '"' : '') + (extra || '') + '></div>';
  }
  function dialogShell(title, body, actions) {
    return '<div class="dialog-scrim"><div class="dialog" role="dialog" aria-modal="true" aria-label="' + e(title) + '">' +
      '<h2 class="title-lg">' + e(title) + '</h2>' + body +
      '<div class="dialog-actions">' + actions + '</div></div></div>';
  }
  function dialogHtml() {
    var d = ui.dialog;
    if (!d) return '';
    if (d.type === 'datePick') {
      var title = d.target === 'find' ? 'Finish by' : 'Day';
      return dialogShell(title,
        dialogField(title, 'dialog.value', d.value, 'date'),
        textBtn('Cancel', 'dialog-close') + '<button type="button" class="btn primary small auto" data-action="dialog-date-save">Save</button>');
    }
    if (d.type === 'stepEdit') {
      var preserveAfterPlace = state.settings.nudges.setTimePlace;
      var body = dialogField('Title', 'dialog.title', d.title) +
        dialogField('Done when', 'dialog.proof', d.proof, 'text', ' placeholder="What proves it is done?"') +
        (preserveAfterPlace
          ? dialogField('After', 'dialog.after', d.after, 'text', ' placeholder="dinner"') +
            dialogField('Where', 'dialog.place', d.place, 'text', ' placeholder="At the desk"')
          : '') +
        dialogField('Minutes', 'dialog.minutes', d.minutes, 'text', ' inputmode="numeric" placeholder="25"') +
        '<div class="field-group"><label class="field-label">Scheduled for</label>' +
        '<input class="input" type="date" data-bind="dialog.scheduledFor" value="' + e(d.scheduledFor || '') + '"></div>' +
        (d.isCurrent ? '<div class="btn-row">' +
          '<button type="button" class="btn outline small" data-action="dialog-step-focus">Start focus</button>' +
          '<button type="button" class="btn outline small" data-action="dialog-step-finish">Finish step</button></div>' : '') +
        (d.error ? errorBox(d.error) : '');
      var actions = '';
      if (d.id) actions += textBtn('Delete', 'dialog-step-delete', 'danger');
      actions += textBtn('Cancel', 'dialog-close') + '<button type="button" class="btn primary small auto" data-action="dialog-step-save">Save</button>';
      return dialogShell(d.id ? 'Edit step' : 'New step', body, actions);
    }
    if (d.type === 'confirmStepDelete') {
      return dialogShell('Delete step?', '<p class="body muted">This step and its proof will be removed.</p>',
        textBtn('Cancel', 'dialog-close') + '<button type="button" class="btn primary small auto" data-action="dialog-step-delete-confirm">Delete</button>');
    }
    if (d.type === 'splitStep') {
      var splitBody = '<p class="body muted">Edit both halves before saving.</p>' +
        '<p class="label-sm muted">First step</p>' +
        dialogField('Title', 'dialog.firstTitle', d.firstTitle) +
        dialogField('Done when', 'dialog.firstProof', d.firstProof) +
        dialogField('Minutes', 'dialog.firstMinutes', d.firstMinutes, 'text', ' inputmode="numeric"') +
        hair() + '<p class="label-sm muted">Second step</p>' +
        dialogField('Title', 'dialog.secondTitle', d.secondTitle) +
        dialogField('Done when', 'dialog.secondProof', d.secondProof) +
        dialogField('Minutes', 'dialog.secondMinutes', d.secondMinutes, 'text', ' inputmode="numeric"') +
        (d.error ? errorBox(d.error) : '');
      return dialogShell('Make today smaller', splitBody,
        textBtn('Cancel', 'dialog-close') + '<button type="button" class="btn primary small auto" data-action="dialog-split-save">Save split</button>');
    }
    if (d.type === 'firstStepEdit') {
      var fsBody = dialogField('Title', 'dialog.title', d.title) +
        dialogField('Done when', 'dialog.proof', d.proof, 'text', ' placeholder="What proves it is done?"') +
        dialogField('After', 'dialog.after', d.after, 'text', ' placeholder="dinner"') +
        dialogField('Where', 'dialog.place', d.place, 'text', ' placeholder="At the desk"') +
        dialogField('Minutes', 'dialog.minutes', d.minutes, 'text', ' inputmode="numeric" placeholder="25"') +
        (d.error ? errorBox(d.error) : '');
      var fsActions = '';
      if (d.index !== null && d.index !== undefined) fsActions += textBtn('Delete', 'dialog-first-step-delete', 'danger');
      fsActions += textBtn('Cancel', 'dialog-close') + '<button type="button" class="btn primary small auto" data-action="dialog-first-step-save">Save</button>';
      return dialogShell(d.index === null || d.index === undefined ? 'New step' : 'Edit step', fsBody, fsActions);
    }
    if (d.type === 'sleepEdit') {
      var total = D.sleepMinutesBetween(d.bed, d.wake);
      var valid = total !== null && total >= 60 && total <= 960;
      var sleepBody = dialogField('Wake date', 'dialog.date', d.date, 'date') +
        dialogField('Bed time', 'dialog.bed', d.bed, 'time') +
        dialogField('Wake time', 'dialog.wake', d.wake, 'time') +
        (valid ? '<p class="body muted">' + D.formatSpacedMinutes(total) + '</p>'
          : errorBox('Check the times. Sleep must be 1 to 16 hours.')) +
        (d.error ? errorBox(d.error) : '');
      var sleepActions = '';
      if (d.id) sleepActions += textBtn('Delete', 'dialog-sleep-delete', 'danger');
      sleepActions += textBtn('Cancel', 'dialog-close') + '<button type="button" class="btn primary small auto" data-action="dialog-sleep-save">Save</button>';
      return dialogShell(d.isNew ? 'Add a night' : 'Edit night', sleepBody, sleepActions);
    }
    if (d.type === 'confirmSleepDelete') {
      return dialogShell('Delete night?', '<p class="body muted">This removes the night from your records.</p>',
        textBtn('Cancel', 'dialog-close') + '<button type="button" class="btn primary small auto" data-action="dialog-sleep-delete-confirm">Delete</button>');
    }
    if (d.type === 'confirmSpendingDelete') {
      return dialogShell('Delete this entry?', '<p class="body muted">' + e(d.amountText || '') + '</p>',
        textBtn('Cancel', 'dialog-close') + '<button type="button" class="btn primary small auto" data-action="dialog-spend-delete-confirm">Delete</button>');
    }
    if (d.type === 'contact') {
      var contactBody = dialogField('Name', 'dialog.name', d.name) +
        dialogField('Phone number', 'dialog.number', d.number, 'tel') +
        '<p class="body-sm muted">Saved on this phone only for the hard day screen.</p>' +
        (d.error ? errorBox(d.error) : '');
      return dialogShell('Choose someone you trust', contactBody,
        textBtn('Cancel', 'dialog-close') + '<button type="button" class="btn primary small auto" data-action="dialog-contact-save">Save</button>');
    }
    if (d.type === 'checkInTime') {
      return dialogShell('Check-in time', dialogField('Time', 'dialog.value', d.value, 'time'),
        textBtn('Cancel', 'dialog-close') + '<button type="button" class="btn primary small auto" data-action="dialog-time-save">Save</button>');
    }
    if (d.type === 'textEdit') {
      return dialogShell(d.title || 'Edit', dialogField(d.label || 'Value', 'dialog.value', d.value),
        textBtn('Cancel', 'dialog-close') + '<button type="button" class="btn primary small auto" data-action="dialog-text-save">Save</button>');
    }
    if (d.type === 'deleteEverything') {
      return dialogShell('Delete everything?',
        '<p class="body muted">This permanently deletes every goal, step, log, proof, sleep night, spending entry, review, coach message and private note on this phone. It also removes your DeepSeek key, GitHub token and backup passphrase, and resets the app to first run.</p>',
        textBtn('Cancel', 'dialog-close') + '<button type="button" class="btn primary small auto" data-action="dialog-delete-confirm">Delete everything</button>');
    }
    return '';
  }

  /* ---------- actions ---------- */
  function openStepDialog(step, goalId) {
    ui.dialog = {
      type: 'stepEdit', id: step ? step.id : null,
      goalId: goalId || (step ? step.goalId : null),
      title: step ? step.title : '', proof: step ? step.proof : '',
      after: step ? step.after : '', place: step ? step.place : '',
      minutes: step ? (step.minutes ? String(step.minutes) : '') : '25',
      scheduledFor: step ? (step.scheduledFor || '') : D.todayIso(),
      isCurrent: !!(step && D.currentStep(D.goalSteps(state, step.goalId)) && D.currentStep(D.goalSteps(state, step.goalId)).id === step.id),
      error: null
    };
    renderAll();
  }
  function openFirstStepDialog(index) {
    var fs = ui.firstSteps;
    if (!fs) return;
    var p = index !== null && index !== undefined ? fs.steps[index] : { title: '', proof: '', after: '', place: '', minutes: 25 };
    ui.dialog = {
      type: 'firstStepEdit', index: index === undefined ? null : index,
      title: p.title || '', proof: p.proof || '', after: p.after || '', place: p.place || '',
      minutes: p.minutes ? String(p.minutes) : '25', error: null
    };
    renderAll();
  }
  function createGoalWithPlans(fs) {
    var today = D.todayIso();
    var now = Date.now();
    var goalId = state.nextId++;
    var title = fs.title.trim();
    state.goals.push({
      id: goalId, title: title, goal: fs.finishLine.trim() || title,
      targetDate: fs.targetDate || null, status: 'active', createdAt: now, createdDate: today
    });
    fs.steps.forEach(function (p, i) {
      state.steps.push({
        id: state.nextId++, goalId: goalId, order: i,
        title: String(p.title || '').trim(), proof: String(p.proof || '').trim(),
        after: String(p.after || '').trim(), place: String(p.place || '').trim(),
        minutes: p.minutes ? Number(p.minutes) : null,
        scheduledFor: i === 0 ? today : null,
        status: 'todo', doneAt: null, doneDate: null, reviewDue: false
      });
    });
    state.onboarded = true;
    return goalId;
  }

  function handleAction(action, ds) {
    /* navigation and tour */
    if (action === 'nav') {
      var screen = ds.screen;
      var params = {};
      if (ds.from) params.from = ds.from;
      if (ds.message !== undefined) params.message = ds.message;
      go(screen, params);
      return;
    }
    if (action === 'tour-go') {
      var ts = currentTourStep();
      if (ts) go(ts.screen);
      return;
    }
    if (action === 'tour-back') {
      if (state.tour.active && state.tour.step > 0) {
        state.tour.step--;
        save();
        var bs = TOUR_STEPS[state.tour.step];
        go(bs.screen);
      }
      return;
    }
    if (action === 'tour-skip') {
      if (state.tour.active && state.tour.step < TOUR_STEPS.length) {
        state.tour.step++;
        advanceTour();
        save();
        var ss = currentTourStep();
        go(ss ? ss.screen : 'today');
      }
      return;
    }
    if (action === 'tour-restart') {
      state.tour = { active: true, step: 0, counts: { goal: 0, focus: 0, spending: 0, sleep: 0, undo: 0, fixed: 0, plan: 0, review: 0, ai: 0, backup: 0 } };
      save();
      go('log');
      return;
    }
    if (action === 'tour-free') {
      state.tour.active = !state.tour.active;
      if (state.tour.active) advanceTour();
      save();
      renderAll();
      return;
    }
    if (action === 'load-sample') {
      var keptTour = state.tour;
      state = D.makeSampleState();
      state.tour = keptTour;
      ui.logInput = '';
      ui.logCard = null;
      ui.logSaved = null;
      ui.logError = null;
      ui.logImages = 0;
      save();
      go('today');
      return;
    }
    if (action === 'reset-data') {
      state = D.defaultState();
      ui = defaultUi();
      ui.screen = 'today';
      D.clearStorage();
      try { window.localStorage.removeItem(VIEW_KEY); } catch (err) { /* ignore */ }
      save();
      saveView();
      renderAll();
      return;
    }
    if (action === 'open-first-run') { go('welcome'); return; }
    if (action === 'open-pause') {
      if (!state.settings.nudges.eveningCheckIn) return;
      go('pause');
      return;
    }
    if (action === 'open-today') {
      if (!state.onboarded) state.onboarded = true;
      save();
      go('today');
      return;
    }

    /* Welcome / FindGoal / FirstSteps */
    if (action === 'find-back') {
      go(ui.params.from === 'welcome' ? 'welcome' : 'today');
      return;
    }
    if (action === 'pick-finish') {
      ui.findGoal.own = false;
      ui.findGoal.selectedIndex = Number(ds.index);
      renderAll();
      return;
    }
    if (action === 'pick-finish-own') {
      if (!ui.findGoal.own && !ui.findGoal.customFinish) ui.findGoal.customFinish = findFinishLine();
      ui.findGoal.own = true;
      renderAll();
      return;
    }
    if (action === 'find-clear-date') {
      ui.findGoal.targetDate = null;
      renderAll();
      return;
    }
    if (action === 'date-open') {
      var target = ds.target || 'find';
      var currentValue = target === 'find' ? (ui.findGoal.targetDate || '') : (ui.logCard ? ui.logCard.date : '');
      ui.dialog = { type: 'datePick', target: target, value: currentValue || D.todayIso() };
      renderAll();
      return;
    }
    if (action === 'find-next') {
      var finish = findFinishLine();
      if (!finish) return;
      var planIdea = finish;
      ui.firstSteps = {
        title: finish, finishLine: finish, targetDate: ui.findGoal.targetDate,
        steps: goalTemplatesSteps(planIdea),
        selectedIndex: 0, error: null
      };
      go('firstSteps');
      return;
    }
    if (action === 'first-back') { go('findGoal'); return; }
    if (action === 'first-edit-step') { openFirstStepDialog(Number(ds.index)); return; }
    if (action === 'first-add-step') { openFirstStepDialog(null); return; }
    if (action === 'first-start') {
      var fs = ui.firstSteps;
      if (!fs) return;
      var err = null;
      if (!fs.steps.length) err = 'Add at least one step';
      else if (fs.steps.some(function (p) { return !String(p.title || '').trim(); })) err = 'Add a title to every step';
      if (err) { fs.error = err; renderAll(); return; }
      createGoalWithPlans(fs);
      var prevPlan = tourBump('plan');
      save();
      ui.firstSteps = null;
      go('today');
      return;
    }

    /* Today / Focus / Proof */
    if (action === 'today-start') { startFocus(Number(ds.id), 'today'); return; }
    if (action === 'focus-back') {
      stopFocusRecord();
      go(ui.params.from === 'route' ? 'route' : 'today');
      return;
    }
    if (action === 'focus-finish') {
      var finishedStepId = Number(ui.params.stepId);
      stopFocusRecord();
      go('proof', { stepId: finishedStepId, from: 'focus' });
      return;
    }
    if (action === 'proof-back') { go('today'); return; }
    if (action === 'proof-kind') {
      var kind = ds.kind;
      if (ui.proof.kind !== kind) ui.proof.value = '';
      ui.proof.kind = kind;
      ui.proof.error = null;
      renderAll();
      return;
    }
    if (action === 'proof-clear') {
      ui.proof = { kind: null, value: '', error: null };
      renderAll();
      return;
    }
    if (action === 'proof-done') {
      var proofStepId = Number(ui.params.stepId);
      var pstep = state.steps.find(function (u) { return u.id === proofStepId; });
      if (pstep) {
        pstep.status = 'done';
        pstep.doneAt = Date.now();
        pstep.doneDate = D.todayIso();
        pstep.reviewDue = true;
        if (state.settings.nudges.proofOfWork && ui.proof.kind && (ui.proof.value || '').trim()) {
          pstep.savedProof = { kind: ui.proof.kind, value: ui.proof.value.trim() };
        }
      }
      save();
      go('today');
      return;
    }

    /* Log */
    if (action === 'log-submit') { logSubmit(); return; }
    if (action === 'log-type') {
      if (!ui.logCard) return;
      ui.logCard.type = ds.type;
      ui.logError = null;
      renderAll();
      return;
    }
    if (action === 'log-save') {
      if (!ui.logCard) return;
      var built = buildDraftFromCard(ui.logCard);
      if (built.error) { ui.logError = built.error; renderAll(); return; }
      try {
        var saved = saveEntry(built.draft);
        var origin = ui.logOrigin;
        ui.logSaved = saved;
        ui.logCard = null;
        ui.logError = null;
        ui.logInput = '';
        ui.logImages = 0;
        ui.logOrigin = null;
        var prev = state.tour.step;
        if (origin === 'uncertain' || origin === 'unparsed') {
          prev = tourBump('fixed');
        } else {
          tourBump(built.draft.type);
        }
        save();
        if (tourAutoGo(prev)) return;
        renderAll();
      } catch (err) {
        ui.logError = 'save';
        renderAll();
      }
      return;
    }
    if (action === 'log-discard') {
      ui.logCard = null;
      ui.logError = null;
      ui.logInput = '';
      ui.logImages = 0;
      ui.logOrigin = null;
      renderAll();
      return;
    }
    if (action === 'log-undo') {
      if (!ui.logSaved) return;
      undoEntry(ui.logSaved);
      ui.logSaved = null;
      ui.logError = null;
      var prevUndo = tourBump('undo');
      save();
      if (tourAutoGo(prevUndo)) return;
      renderAll();
      return;
    }
    if (action === 'log-try') {
      ui.logInput = ds.text || '';
      ui.logError = null;
      renderAll();
      return;
    }
    if (action === 'log-remove-images') { ui.logImages = 0; renderAll(); return; }

    /* Route / Recall */
    if (action === 'route-add-step') {
      var goalForAdd = D.activeGoal(state);
      if (!goalForAdd) { go('findGoal'); return; }
      openStepDialog(null, goalForAdd.id);
      return;
    }
    if (action === 'route-edit-step') {
      var editStepObj = state.steps.find(function (u) { return u.id === Number(ds.id); });
      if (editStepObj) openStepDialog(editStepObj);
      return;
    }
    if (action === 'route-split-current') {
      var g = D.activeGoal(state);
      var cur = g ? D.currentStep(D.goalSteps(state, g.id)) : null;
      if (!cur) return;
      var defaults = defaultSplitFor(cur);
      ui.dialog = Object.assign({ type: 'splitStep', stepId: cur.id, error: null }, defaults);
      renderAll();
      return;
    }
    if (action === 'recall-open') {
      ui.recallStepId = Number(ds.id);
      ui.recallAnswer = '';
      renderAll();
      return;
    }
    if (action === 'recall-grade' || action === 'recall-skip') {
      var rstep = state.steps.find(function (u) { return u.id === ui.recallStepId; });
      if (rstep) rstep.reviewDue = false;
      ui.recallStepId = null;
      ui.recallAnswer = '';
      save();
      renderAll();
      return;
    }

    /* Proof done, Coach, Review */
    if (action === 'coach-ask') {
      var labels = { ON_TRACK: 'Am I on track?', WHAT_GOT_IN_WAY: 'What got in the way?', WHAT_TO_CHANGE: 'What should I change?' };
      askCoach(ds.q, labels[ds.q] || ds.q);
      return;
    }
    if (action === 'coach-accept' || action === 'coach-disagree') {
      var cid = ds.id;
      var data = coachMessagesForRender();
      var msg = data.messages.find(function (m) { return String(m.id) === String(cid); });
      if (!msg) return;
      if (action === 'coach-accept') {
        applyCoachSuggestion(msg.suggestion);
        if (data.persisted) {
          var persisted = state.coach.messages.find(function (m) { return String(m.id) === String(cid); });
          if (persisted) persisted.accepted = true;
        }
        state.coach.messages.push({ id: state.nextId++, role: 'coach', kind: 'message', text: 'Added to your route.', createdAt: Date.now() });
      } else {
        if (msg.suggestion && msg.suggestion.kind) {
          if (state.coach.disagreed.indexOf(msg.suggestion.kind) === -1) state.coach.disagreed.push(msg.suggestion.kind);
        }
        if (data.persisted) {
          var pers = state.coach.messages.find(function (m) { return String(m.id) === String(cid); });
          if (pers) pers.accepted = false;
        }
        var now = Date.now();
        state.coach.messages.push({ id: state.nextId++, role: 'user', kind: 'disagreement', text: 'I disagree', createdAt: now });
        state.coach.messages.push({ id: state.nextId++, role: 'coach', kind: 'message', text: "Noted. I won't repeat it.", createdAt: now + 1 });
      }
      save();
      renderAll();
      return;
    }
    if (action === 'review-back') { go('coach'); return; }
    if (action === 'review-edit') {
      if (ui.review.editing) {
        ui.review.editing = false;
        ui.review.draft = Object.assign({}, ui.review.base);
      } else {
        ui.review.editing = true;
        ui.review.base = Object.assign({}, ui.review.draft);
      }
      renderAll();
      return;
    }
    if (action === 'review-use') { saveReview(); return; }

    /* Life histories */
    if (action === 'sleep-new') {
      ui.dialog = { type: 'sleepEdit', id: null, isNew: true, date: D.todayIso(), bed: '23:30', wake: '07:00', error: null };
      renderAll();
      return;
    }
    if (action === 'sleep-edit') {
      var rec = state.sleep.find(function (n) { return n.id === Number(ds.id); });
      if (!rec) return;
      ui.dialog = { type: 'sleepEdit', id: rec.id, isNew: false, date: rec.date, bed: rec.bed || '23:30', wake: rec.wake || '07:00', error: null };
      renderAll();
      return;
    }
    if (action === 'spend-delete-open') {
      var ev = state.balance.find(function (b) { return b.id === Number(ds.id); });
      if (!ev) return;
      var amountText = ev.kind === 'set' ? '= ' + D.formatMoney(ev.amount, state.profile.currency) : D.formatMoneyDelta(ev.amount, state.profile.currency);
      ui.dialog = { type: 'confirmSpendingDelete', id: ev.id, amountText: amountText };
      renderAll();
      return;
    }

    /* Pause / HardDay */
    if (action === 'pause-close') { go('today'); return; }
    if (action === 'pause-start') {
      var pstep = openStepToday();
      if (pstep) startFocus(pstep.id, 'today');
      return;
    }
    if (action === 'pause-tomorrow') {
      var tstep = openStepToday();
      if (tstep) { tstep.scheduledFor = D.addDays(D.todayIso(), 1); save(); }
      go('today');
      return;
    }
    if (action === 'contact-open') {
      ui.dialog = {
        type: 'contact', name: state.settings.trustedContactName || '',
        number: state.settings.trustedContactNumber || '', error: null
      };
      renderAll();
      return;
    }
    if (action === 'hard-back') { go(ui.hardDayFrom || 'coach'); return; }
    if (action === 'hard-writing') {
      ui.hardWriting = !ui.hardWriting;
      ui.hardSaved = false;
      renderAll();
      return;
    }
    if (action === 'hard-note-save') {
      var noteText = (ui.hardNote || '').trim();
      if (!noteText) return;
      state.notes.push({ id: state.nextId++, text: noteText, at: Date.now() });
      ui.hardNote = '';
      ui.hardSaved = true;
      save();
      renderAll();
      return;
    }
    if (action === 'hard-rest') {
      var restStep = openStepToday();
      if (restStep) { restStep.scheduledFor = D.addDays(D.todayIso(), 1); save(); }
      go('today');
      return;
    }

    /* Nudges / Privacy / AI / Backup / Data */
    if (action === 'nudge-toggle') {
      var key = ds.key;
      state.settings.nudges[key] = !state.settings.nudges[key];
      save();
      renderAll();
      return;
    }
    if (action === 'nudge-time') {
      ui.dialog = { type: 'checkInTime', value: state.settings.checkInTime || '21:00' };
      renderAll();
      return;
    }
    if (action === 'android-only') {
      ui.notice = 'Only in the Android app';
      renderAll();
      return;
    }
    if (action === 'export-data') {
      try {
        var blob = new Blob([JSON.stringify(state, null, 2)], { type: 'application/json' });
        var url = URL.createObjectURL(blob);
        var a = document.createElement('a');
        a.href = url;
        a.download = 'waypoint-export.json';
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        URL.revokeObjectURL(url);
        ui.exportNotice = 'Exported to this browser.';
      } catch (err) {
        ui.exportNotice = "Couldn't export your data.";
      }
      renderAll();
      return;
    }
    if (action === 'delete-open') {
      ui.dialog = { type: 'deleteEverything' };
      renderAll();
      return;
    }
    if (action === 'text-edit') {
      var target = ds.target;
      ui.dialog = {
        type: 'textEdit', target: target, title: ds.title || 'Edit',
        label: ds.label || 'Value',
        value: target === 'displayName' ? (state.profile.displayName || '') : (state.profile.sleepAppHint || '')
      };
      renderAll();
      return;
    }
    if (action === 'daily-target-toggle') {
      state.settings.dailyTarget[ds.key] = !state.settings.dailyTarget[ds.key];
      save();
      renderAll();
      return;
    }
    if (action === 'daily-close-save') {
      state.settings.tomorrowTop = (ui.dailyCloseTomorrow || '').trim() || null;
      state.settings.tomorrowTopDate = D.addDays(D.todayIso(), 1);
      save();
      go('privacy');
      return;
    }

    /* Dialog actions */
    if (action === 'dialog-close') { ui.dialog = null; renderAll(); return; }
    if (action === 'dialog-date-save') {
      var d = ui.dialog;
      if (!d) return;
      if (d.target === 'find') ui.findGoal.targetDate = d.value || null;
      else if (ui.logCard) ui.logCard.date = d.value || D.todayIso();
      ui.dialog = null;
      renderAll();
      return;
    }
    if (action === 'dialog-step-save') {
      var sd = ui.dialog;
      if (!sd) return;
      var stitle = String(sd.title || '').trim();
      if (!stitle) { sd.error = 'Add a title to every step'; renderAll(); return; }
      var mins = String(sd.minutes || '').trim();
      var minVal = /^\d+$/.test(mins) && Number(mins) > 0 ? Number(mins) : null;
      if (sd.id) {
        var targetStep = state.steps.find(function (u) { return u.id === sd.id; });
        if (targetStep) {
          targetStep.title = stitle;
          targetStep.proof = String(sd.proof || '').trim();
          targetStep.after = String(sd.after || '').trim();
          targetStep.place = String(sd.place || '').trim();
          targetStep.minutes = minVal;
          targetStep.scheduledFor = sd.scheduledFor || null;
        }
      } else {
        var goalId = sd.goalId || (D.activeGoal(state) && D.activeGoal(state).id);
        if (!goalId) { ui.dialog = null; go('findGoal'); return; }
        var maxOrder = state.steps.filter(function (u) { return u.goalId === goalId; }).reduce(function (m, u) { return Math.max(m, u.order); }, -1);
        state.steps.push({
          id: state.nextId++, goalId: goalId, order: maxOrder + 1,
          title: stitle, proof: String(sd.proof || '').trim(),
          after: String(sd.after || '').trim(), place: String(sd.place || '').trim(),
          minutes: minVal, scheduledFor: sd.scheduledFor || D.todayIso(),
          status: 'todo', doneAt: null, doneDate: null, reviewDue: false
        });
      }
      var prevStep = tourBump(sd.id ? 'noop' : 'plan');
      if (!sd.id) advanceTour();
      save();
      ui.dialog = null;
      if (!sd.id && tourAutoGo(prevStep)) return;
      renderAll();
      return;
    }
    if (action === 'dialog-step-focus') {
      var fid = ui.dialog && ui.dialog.id;
      ui.dialog = null;
      if (fid) startFocus(fid, 'route');
      return;
    }
    if (action === 'dialog-step-finish') {
      var fpid = ui.dialog && ui.dialog.id;
      ui.dialog = null;
      if (fpid) go('proof', { stepId: fpid, from: 'route' });
      return;
    }
    if (action === 'dialog-step-delete') {
      var did = ui.dialog && ui.dialog.id;
      if (!did) return;
      ui.dialog = { type: 'confirmStepDelete', id: did };
      renderAll();
      return;
    }
    if (action === 'dialog-step-delete-confirm') {
      var delId = ui.dialog && ui.dialog.id;
      state.steps = state.steps.filter(function (u) { return u.id !== delId; });
      save();
      ui.dialog = null;
      renderAll();
      return;
    }
    if (action === 'dialog-split-save') {
      var sp = ui.dialog;
      if (!sp) return;
      if (!String(sp.firstTitle || '').trim() || !String(sp.secondTitle || '').trim()) {
        sp.error = 'Add a title to every step';
        renderAll();
        return;
      }
      var stepToSplit = state.steps.find(function (u) { return u.id === sp.stepId; });
      if (stepToSplit) splitStepNow(stepToSplit, sp);
      save();
      ui.dialog = null;
      renderAll();
      return;
    }
    if (action === 'dialog-first-step-save') {
      var fd = ui.dialog;
      var fsState = ui.firstSteps;
      if (!fd || !fsState) return;
      var ftitle = String(fd.title || '').trim();
      if (!ftitle) { fd.error = 'Add a title to every step'; renderAll(); return; }
      var fmins = /^\d+$/.test(String(fd.minutes || '').trim()) && Number(fd.minutes) > 0 ? Number(fd.minutes) : null;
      var plan = {
        title: ftitle, proof: String(fd.proof || '').trim(),
        after: String(fd.after || '').trim(), place: String(fd.place || '').trim(),
        minutes: fmins
      };
      if (fd.index !== null && fd.index !== undefined) {
        fsState.steps[fd.index] = plan;
        fsState.selectedIndex = fd.index;
      } else {
        fsState.steps.push(plan);
        fsState.selectedIndex = fsState.steps.length - 1;
      }
      fsState.error = null;
      ui.dialog = null;
      renderAll();
      return;
    }
    if (action === 'dialog-first-step-delete') {
      var fd2 = ui.firstSteps;
      var idx = ui.dialog && ui.dialog.index;
      if (fd2 && idx !== null && idx !== undefined) {
        fd2.steps.splice(idx, 1);
        fd2.selectedIndex = Math.min(fd2.selectedIndex || 0, Math.max(0, fd2.steps.length - 1));
      }
      ui.dialog = null;
      renderAll();
      return;
    }
    if (action === 'dialog-sleep-save') {
      var sl = ui.dialog;
      if (!sl) return;
      var total = D.sleepMinutesBetween(sl.bed, sl.wake);
      if (total === null || total < 60 || total > 960 || !sl.date) {
        sl.error = 'Check the times. Sleep must be 1 to 16 hours.';
        renderAll();
        return;
      }
      if (sl.id) {
        var existingNight = state.sleep.find(function (n) { return n.id === sl.id; });
        if (existingNight) {
          existingNight.date = sl.date;
          existingNight.bed = sl.bed;
          existingNight.wake = sl.wake;
          existingNight.totalMin = total;
        }
      } else {
        state.sleep.push({ id: state.nextId++, date: sl.date, bed: sl.bed, wake: sl.wake, totalMin: total, at: Date.now() });
      }
      save();
      ui.dialog = null;
      renderAll();
      return;
    }
    if (action === 'dialog-sleep-delete') {
      var sdel = ui.dialog && ui.dialog.id;
      if (sdel) { ui.dialog = { type: 'confirmSleepDelete', id: sdel }; renderAll(); }
      return;
    }
    if (action === 'dialog-sleep-delete-confirm') {
      var sdid = ui.dialog && ui.dialog.id;
      state.sleep = state.sleep.filter(function (n) { return n.id !== sdid; });
      save();
      ui.dialog = null;
      renderAll();
      return;
    }
    if (action === 'dialog-spend-delete-confirm') {
      var spendId = ui.dialog && ui.dialog.id;
      var evToDelete = state.balance.find(function (b) { return b.id === spendId; });
      state.balance = state.balance.filter(function (b) { return b.id !== spendId; });
      if (evToDelete && evToDelete.logId) state.logEntries = state.logEntries.filter(function (l) { return l.id !== evToDelete.logId; });
      save();
      ui.dialog = null;
      renderAll();
      return;
    }
    if (action === 'dialog-contact-save') {
      var cd = ui.dialog;
      if (!cd) return;
      var nm = String(cd.name || '').trim();
      var num = String(cd.number || '').trim();
      if (!nm || !num) { cd.error = 'Add a name and number.'; renderAll(); return; }
      state.settings.trustedContactName = nm;
      state.settings.trustedContactNumber = num;
      save();
      ui.dialog = null;
      renderAll();
      return;
    }
    if (action === 'dialog-time-save') {
      var td = ui.dialog;
      if (!td) return;
      if (!/^([01]\d|2[0-3]):[0-5]\d$/.test(String(td.value || ''))) return;
      state.settings.checkInTime = td.value;
      save();
      ui.dialog = null;
      renderAll();
      return;
    }
    if (action === 'dialog-text-save') {
      var tx = ui.dialog;
      if (!tx) return;
      if (tx.target === 'displayName') state.profile.displayName = String(tx.value || '').trim() || null;
      if (tx.target === 'sleepAppHint') state.profile.sleepAppHint = String(tx.value || '').trim() || null;
      save();
      ui.dialog = null;
      renderAll();
      return;
    }
    if (action === 'dialog-delete-confirm') {
      state = D.defaultState();
      state.onboarded = false;
      D.clearStorage();
      D.saveState(state);
      ui = defaultUi();
      ui.screen = 'welcome';
      saveView();
      renderAll();
      return;
    }
  }

  /* ---------- field binding ---------- */
  function updateLogSubmit() {
    var btn = document.getElementById('log-submit');
    if (btn) btn.disabled = !(ui.logInput.trim().length > 0 || ui.logImages > 0);
  }
  function handleBind(el) {
    var bind = el.getAttribute('data-bind');
    if (!bind) return;
    var val = el.type === 'checkbox' ? el.checked : el.value;
    if (bind === 'logInput') {
      ui.logInput = val;
      updateLogSubmit();
      return;
    }
    if (bind.indexOf('card.') === 0) {
      if (ui.logCard) ui.logCard[bind.slice(5)] = val;
      return;
    }
    if (bind.indexOf('find.') === 0) {
      var fk = bind.slice(5);
      ui.findGoal[fk] = val;
      if (fk === 'idea') {
        if (!ui.findGoal.own) ui.findGoal.selectedIndex = 0;
        refreshFindGoalDom();
      } else if (fk === 'customFinish') {
        var next = document.getElementById('find-next');
        if (next) next.disabled = !findFinishLine();
      }
      return;
    }
    if (bind === 'proof.value') { ui.proof.value = val; return; }
    if (bind === 'hardNote') {
      ui.hardNote = val;
      var saveBtn = document.querySelector('[data-action="hard-note-save"]');
      if (saveBtn) saveBtn.disabled = !val.trim();
      return;
    }
    if (bind.indexOf('review.') === 0) {
      if (ui.review && ui.review.draft) ui.review.draft[bind.slice(7)] = val;
      return;
    }
    if (bind.indexOf('dialog.') === 0) {
      if (ui.dialog) ui.dialog[bind.slice(7)] = val;
      return;
    }
    if (bind === 'settings.dailyTarget.focusMin') {
      state.settings.dailyTarget.focusMin = Math.max(0, parseInt(val, 10) || 0);
      save();
      return;
    }
    if (bind === 'settings.dailyTarget.units') {
      state.settings.dailyTarget.units = Math.max(0, parseInt(val, 10) || 0);
      save();
      return;
    }
    if (bind === 'dailyCloseTomorrow') { ui.dailyCloseTomorrow = val; return; }
    if (bind === 'recallAnswer') { ui.recallAnswer = val; return; }
  }
  function handleChange(el) {
    var change = el.getAttribute('data-change');
    if (!change) return;
    if (change === 'previewError') { ui.previewError = el.checked; renderAll(); return; }
    if (change === 'profile.region') {
      state.profile.region = el.value === 'OTHER' ? 'OTHER' : 'MY';
      save();
      renderAll();
      return;
    }
    if (change === 'profile.weekStart') {
      state.profile.weekStart = Number(el.value);
      save();
      renderAll();
      return;
    }
    if (change === 'profile.currency') {
      state.profile.currency = el.value;
      save();
      renderAll();
      return;
    }
    if (change === 'setting.readingRecall') {
      state.settings.readingRecall = !!el.checked;
      save();
      return;
    }
  }

  /* ---------- recording player: load on demand, no autoplay, no early 404 ---------- */
  function initVideo() {
    var video = document.getElementById('walkthrough-video');
    var loadBtn = document.getElementById('load-video');
    var status = document.getElementById('video-status');
    if (!video || !loadBtn) return;
    function fail() {
      if (status) status.textContent = 'Recording not added yet. See pages/media/README.md for what still needs to be recorded.';
    }
    video.addEventListener('error', fail);
    loadBtn.addEventListener('click', function () {
      if (status) status.textContent = 'Loading media/walkthrough.mp4…';
      loadBtn.hidden = true;
      video.setAttribute('src', 'media/walkthrough.mp4');
      video.load();
      var p = video.play();
      if (p && p.catch) p.catch(function () { /* user can press play; error handler covers missing file */ });
    });
    video.addEventListener('loadedmetadata', function () {
      if (status) status.textContent = 'Real app recording: Android emulator in airplane mode, separate from this web copy.';
    });
  }

  /* ---------- events and start ---------- */
  function init() {
    var app = document.getElementById('app');
    if (!app) return;
    app.addEventListener('click', function (ev) {
      var el = ev.target.closest('[data-action]');
      if (!el) return;
      if (el.tagName === 'A') return;
      if (el.disabled) return;
      ev.preventDefault();
      handleAction(el.getAttribute('data-action'), el.dataset, el);
    });
    app.addEventListener('input', function (ev) {
      var el = ev.target.closest('[data-bind]');
      if (!el) return;
      if (el.type === 'date' || el.type === 'time') return;
      handleBind(el);
    });
    app.addEventListener('change', function (ev) {
      var bindEl = ev.target.closest('[data-bind]');
      if (bindEl) {
        handleBind(bindEl);
        if (bindEl.type === 'date' || bindEl.type === 'time') renderAll();
        return;
      }
      var changeEl = ev.target.closest('[data-change]');
      if (changeEl) { handleChange(changeEl); return; }
      var proofFile = ev.target.closest('[data-proof-file]');
      if (proofFile) {
        var pf = proofFile.files && proofFile.files[0];
        if (pf) {
          ui.proof.kind = proofFile.getAttribute('data-proof-file') === 'file' ? 'file' : 'photo';
          ui.proof.value = pf.name;
          ui.proof.error = null;
          renderAll();
        }
        return;
      }
      var logFiles = ev.target.closest('[data-log-images]');
      if (logFiles) {
        var count = logFiles.files ? logFiles.files.length : 0;
        if (count) {
          ui.logImages = Math.min(7, ui.logImages + count);
          renderAll();
        }
      }
    });
    app.addEventListener('keydown', function (ev) {
      var target = ev.target;
      if (!target.closest) return;
      var enterEl = target.closest('[data-enter]');
      if (enterEl && ev.key === 'Enter' && !ev.shiftKey) {
        ev.preventDefault();
        handleAction(enterEl.getAttribute('data-enter'), enterEl.dataset, enterEl);
        return;
      }
      if ((ev.key === 'Enter' || ev.key === ' ') && target.matches('[role="button"][data-action]')) {
        ev.preventDefault();
        target.click();
      }
    });
    initVideo();
    renderAll();
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init);
  else init();
})();
