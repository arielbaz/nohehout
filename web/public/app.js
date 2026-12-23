/* Nohehout — version web (PWA). Toutes les données restent dans le stockage local du téléphone. */
(function () {
  'use strict';

  var LRI = '\u2066', PDI = '\u2069';
  var DAY_KEY = 'nohehout_day_';
  var SETTINGS_KEY = 'nohehout_settings';
  var LANG_KEY = 'nohehout_lang';
  var REM_KEY = 'nohehout_rem_last';
  var COLLEL_KEY = 'nohehout_collel';
  var DEFAULT_COLLEL = 'Collel Lev Mordehaï';
  var ARRIVAL_LEAD = 30;
  var DEFAULT_SETTINGS = { s1Start: 555, s1End: 780, s2Start: 960, s2End: 1140, reminderMinute: 555, reminderEnabled: true, graceMinutes: 0, hebrewCalendar: true };

  /* ======================= TRADUCTIONS ======================= */
  var I18N = {
    fr: {
      locale: 'fr-FR',
      greetMorning: 'BONJOUR', greetAfternoon: 'BON APRÈS-MIDI',
      settings: 'Réglages', cancel: 'Annuler', close: 'Fermer', deleteAll: 'Tout effacer', ok: 'OK',
      sederWord: 'Seder',
      chip1: 'SEDER ' + LRI + 'א' + PDI, chip2: 'SEDER ' + LRI + 'ב' + PDI,
      btnArrive: 'Arrivé au Collel', btnFix: "Corriger l'heure", btnEdit: 'Modifier', btnLeave: 'Reparti du Collel',
      restDay: 'Ne compte pas', restDetail: 'Ne compte pas · les horaires sont du dimanche au jeudi',
      restToast: 'Ce jour ne compte pas (les horaires sont du dimanche au jeudi).',
      sessionEnded: function (t) { return 'Séance terminée à ' + t; },
      heroWaitingDetail: function (s, r, b) { return s + ' · ' + r + ' · touchez « ' + b + ' »'; },
      heroLateDetail: function (l, a, e) { return l + ' min de retard · arrivée à ' + a + ' · fin normale à ' + e; },
      heroOntimeDetail: function (a, e) { return 'Arrivée à ' + a + ' · fin normale à ' + e; },
      departedSuffix: function (t) { return ' · parti à ' + t; },
      sessionClosed: function (t, e) { return 'Sortie enregistrée à ' + t + ' (fin normale : ' + e + ')'; },
      monthThis: 'CE MOIS-CI',
      monthSub: function (m, y) { return 'de retard cumulé · ' + m + ' ' + y; },
      monthSubPeriod: function (p) { return 'de retard cumulé · ' + p; },
      lastDays: 'Derniers jours', today: "Aujourd'hui", yesterday: 'Hier',
      presentTap: 'Présent · touchez pour saisir vos heures', present: 'Présent',
      toastArrival: function (t, l) { return l > 0 ? 'Arrivée enregistrée à ' + t + ' · ' + l + ' min de retard' : 'Arrivée enregistrée à ' + t + " · à l'heure"; },
      dialogDepartureTitle: 'Enregistrer votre départ ?',
      dialogDepartureMsg: function (t, s, e) { return 'Départ à ' + t + '. La fin normale de ' + s + ' est à ' + e + '.'; },
      dialogDepartureMsgEarly: function (t, s, e, m) { return 'Départ à ' + t + '. La fin normale de ' + s + ' est à ' + e + ' : ' + m + ' min seront comptées comme retard.'; },
      dialogDepartureYes: 'Oui, je repars',
      toastDeparture: function (t) { return 'Départ enregistré à ' + t; },
      toastDepartedLate: function (t, l) { return 'Départ enregistré à ' + t + ' · ' + l + ' min de retard'; },
      recapTitle: 'Récapitulatif',
      monthBigSubPlain: 'de retard cumulé sur le mois', monthBigSubHours: function (d) { return 'de retard cumulé · soit ' + d; },
      statLateDays: 'Jours en retard', monthDetailTitle: 'Détail du mois', monthHint: 'Touchez un jour pour saisir ou corriger',
      btnAddDay: 'Saisir / modifier une journée',
      monthEmpty: 'Aucun pointage ce mois-ci.\nToutes les journées sont considérées présentes.',
      editArrival: 'Arrivée', editDeparture: function (e) { return 'Départ (sinon ' + e + ')'; },
      editNotPointed: 'Non pointée', editNormalEnd: 'Fin normale', chipOntime: "à l'heure", chipEarly: "avant l'heure", chipEarlyMin: function (n) { return '-' + n + ' min'; },
      chipLate: function (n) { return '+' + n + ' min'; },
      editClearedToast: 'Journée réinitialisée (présent par défaut)',
      confirmClearTitle: 'Effacer cette journée ?', confirmClearMsg: "Les heures d'arrivée et de départ seront supprimées. La journée sera considérée présente.", editDelete: 'Effacer',
      settingsHeader: 'CONFIGURATION',
      seder1Morning: 'SEDER ' + LRI + 'א' + PDI + ' · MATIN', morningSchedule: 'Horaire du matin',
      startTime: 'Heure de début', endTime: 'Heure de fin (clôture normale)',
      seder2Afternoon: 'SEDER ' + LRI + 'ב' + PDI + ' · APRÈS-MIDI', afternoonSchedule: "Horaire de l'après-midi",
      dailyReminder: 'RAPPEL QUOTIDIEN', morningNotif: 'Notification du matin',
      reminderDesc: "Chaque matin, une notification vous rappelle de valider votre heure d'arrivée.",
      reminderTime: 'Heure du rappel',
      reminderOnInfo: function (t) { return 'Chaque matin à ' + t + ', une notification vous rappelle de valider votre arrivée.'; },
      reminderOffInfo: 'Rappel désactivé.',
      reminderWebNote: "Sur le Web, le rappel s'affiche lorsque l'application est ouverte ou en arrière-plan. Installez Nohehout sur l'écran d'accueil pour un accès hors ligne.",
      lateCounting: 'COMPTAGE DES RETARDS', tolerance: 'Tolérance',
      graceZeroInfo: "Chaque minute de retard compte, à l'arrivée comme au départ anticipé (5 min de retard = 5 min comptées).",
      graceInfo: function (n) { return 'Les ' + n + ' premières minutes de retard (arrivée tardive ou départ anticipé) ne sont pas comptées.'; },
      toleranceMinutes: 'Minutes de tolérance',
      calendarTitle: 'CALENDRIER', calendarLabel: 'Calendrier hébraïque',
      calendarDesc: "Compte les retards par mois hébraïque, du 1er au 1er du mois suivant (ex. du 1 Tichri au 1 Hèchvan), et affiche les dates hébraïques sur l'accueil, dans le récapitulatif mensuel et la fiche d'édition. Désactivez pour utiliser le calendrier grégorien.",
      languageTitle: 'LANGUE', languageLabel: "Langue de l'application", languageFr: 'Français', languageHe: 'עברית',
      localTitle: 'DONNÉES', localLabel: 'Enregistrement local',
      localNote: "Tout est enregistré uniquement dans ce téléphone (stockage local du navigateur). Aucune donnée n'est envoyée sur Internet.",
      localDevice: 'Cet appareil',
      installBtn: "Installer Nohehout sur l'écran d'accueil",
      footer: 'Nohehout · Collel Lev Mordehai · Web v1.7\nLes journées non saisies sont considérées présentes.',
      notifReminderTitle: function (s) { return 'Nohehout · ' + s; },
      notifReminderText: function (s, h) { return "C'est l'heure de valider votre arrivée (" + s + ' · ' + h + ').'; },
      notifActionArrive: "J'arrive",
      notifDenied: 'Notifications refusées par le navigateur.',
      installDone: 'Application installée sur le téléphone.'
    },
    he: {
      locale: 'he-IL',
      greetMorning: 'בוקר טוב', greetAfternoon: 'צהריים טובים',
      settings: 'הגדרות', cancel: 'ביטול', close: 'סגירה', deleteAll: 'מחיקת הכל', ok: 'אישור',
      sederWord: 'סדר',
      chip1: 'סדר ' + LRI + 'א' + PDI, chip2: 'סדר ' + LRI + 'ב' + PDI,
      btnArrive: 'הגעתי לכולל', btnFix: 'תיקון השעה', btnEdit: 'שינוי', btnLeave: 'יצאתי מהכולל',
      restDay: 'לא נספר', restDetail: 'לא נספר · השעות חלות מיום ראשון עד יום חמישי',
      restToast: 'היום הזה לא נספר (השעות חלות מיום ראשון עד יום חמישי).',
      sessionEnded: function (t) { return 'המפגש הסתיים ב-' + t; },
      heroWaitingDetail: function (s, r, b) { return s + ' · ' + r + ' · הקישו על «' + b + '»'; },
      heroLateDetail: function (l, a, e) { return 'איחור של ' + l + ' דק׳ · הגעה ב-' + a + ' · סיום רגיל ב-' + e; },
      heroOntimeDetail: function (a, e) { return 'הגעה ב-' + a + ' · סיום רגיל ב-' + e; },
      departedSuffix: function (t) { return ' · יציאה ב-' + t; },
      sessionClosed: function (t, e) { return 'היציאה נרשמה ב-' + t + ' (סיום רגיל: ' + e + ')'; },
      monthThis: 'החודש',
      monthSub: function (m, y) { return 'איחור מצטבר · ' + m + ' ' + y; },
      monthSubPeriod: function (p) { return 'איחור מצטבר · ' + p; },
      lastDays: 'ימים אחרונים', today: 'היום', yesterday: 'אתמול',
      presentTap: 'נוכח · הקישו להזנת השעות', present: 'נוכח',
      toastArrival: function (t, l) { return l > 0 ? 'ההגעה נרשמה ב-' + t + ' · איחור של ' + l + ' דק׳' : 'ההגעה נרשמה ב-' + t + ' · בזמן'; },
      dialogDepartureTitle: 'לרשום יציאה?',
      dialogDepartureMsg: function (t, s, e) { return 'יציאה ב-' + t + '. הסיום הרגיל של ' + s + ' הוא ב-' + e + '.'; },
      dialogDepartureMsgEarly: function (t, s, e, m) { return 'יציאה ב-' + t + '. הסיום הרגיל של ' + s + ' הוא ב-' + e + ': ' + m + ' דק׳ ייספרו כאיחור.'; },
      dialogDepartureYes: 'כן, יצאתי',
      toastDeparture: function (t) { return 'היציאה נרשמה ב-' + t; },
      toastDepartedLate: function (t, l) { return 'היציאה נרשמה ב-' + t + ' · איחור של ' + l + ' דק׳'; },
      recapTitle: 'סיכום',
      monthBigSubPlain: 'איחור מצטבר בחודש', monthBigSubHours: function (d) { return 'איחור מצטבר · כלומר ' + d; },
      statLateDays: 'ימים עם איחור', monthDetailTitle: 'פירוט החודש', monthHint: 'הקישו על יום כדי להזין או לתקן',
      btnAddDay: 'הזנה / עריכת יום',
      monthEmpty: 'אין דיווחים החודש.\nכל הימים נחשבים לנוכחות.',
      editArrival: 'הגעה', editDeparture: function (e) { return 'יציאה (אחרת ' + e + ')'; },
      editNotPointed: 'לא דווח', editNormalEnd: 'סיום רגיל', chipOntime: 'בזמן', chipEarly: 'לפני הזמן', chipEarlyMin: function (n) { return '-' + n + ' דק׳'; },
      chipLate: function (n) { return '+' + n + ' דק׳'; },
      editClearedToast: 'היום אופס (נוכח לפי ברירת מחדל)',
      confirmClearTitle: 'למחוק את היום הזה?', confirmClearMsg: 'שעות ההגעה והיציאה יימחקו. היום ייחשב לנוכחות.', editDelete: 'מחיקה',
      settingsHeader: 'הגדרות',
      seder1Morning: 'סדר ' + LRI + 'א' + PDI + ' · בוקר', morningSchedule: 'שעות הבוקר',
      startTime: 'שעת התחלה', endTime: 'שעת סיום (סגירה רגילה)',
      seder2Afternoon: 'סדר ' + LRI + 'ב' + PDI + ' · צהריים', afternoonSchedule: 'שעות הצהריים',
      dailyReminder: 'תזכורת יומית', morningNotif: 'התראת בוקר',
      reminderDesc: 'בכל בוקר תישלח התראה לאישור שעת ההגעה.',
      reminderTime: 'שעת התזכורת',
      reminderOnInfo: function (t) { return 'בכל בוקר ב-' + t + ' תישלח התראה לאישור ההגעה.'; },
      reminderOffInfo: 'התזכורת כבויה.',
      reminderWebNote: 'בדפדפן, התזכורת תופיע כשהאפליקציה פתוחה או ברקע. התקינו את Nohehout על מסך הבית לגישה גם בלי אינטרנט.',
      lateCounting: 'ספירת איחורים', tolerance: 'סבילות',
      graceZeroInfo: 'כל דקת איחור נספרת, גם בהגעה מאוחרת וגם ביציאה מוקדמת (5 דק׳ איחור = 5 דק׳).',
      graceInfo: function (n) { return n + ' הדקות הראשונות של איחור (הגעה מאוחרת או יציאה מוקדמת) אינן נספרות.'; },
      toleranceMinutes: 'דקות סבילות',
      calendarTitle: 'לוח', calendarLabel: 'לוח עברי',
      calendarDesc: 'מחשב איחורים לפי חודש עברי, מא׳ בחודש עד א׳ בחודש הבא (למשל מ־א׳ תשרי עד א׳ בחשוון), ומציג תאריכים עבריים במסך הבית, בסיכום החודשי ובחלון העריכה. כבו כדי להשתמש בלוח הגריגוריאני.',
      languageTitle: 'שפה', languageLabel: 'שפת האפליקציה', languageFr: 'צרפתית', languageHe: 'עברית',
      localTitle: 'נתונים', localLabel: 'שמירה מקומית',
      localNote: 'הכול נשמר רק בטלפון הזה (אחסון מקומי של הדפדפן). שום מידע לא נשלח לאינטרנט.',
      localDevice: 'המכשיר הזה',
      installBtn: 'התקנת Nohehout על מסך הבית',
      footer: 'Nohehout · Collel Lev Mordehai · גרסה 1.7\nימים ללא דיווח נחשבים לנוכחות.',
      notifReminderTitle: function (s) { return 'Nohehout · ' + s; },
      notifReminderText: function (s, h) { return 'הגיע הזמן לאשר את ההגעה (' + s + ' · ' + h + ').'; },
      notifActionArrive: 'הגעתי',
      notifDenied: 'ההתראות נדחו על ידי הדפדפן.',
      installDone: 'האפליקציה הותקנה על הטלפון.'
    }
  };

  /* ======================= ÉTAT ======================= */
  var lang = 'fr';
  var T = I18N.fr;
  var settings = null;
  var selected = 0;
  var chosenByUser = false;
  var currentView = 'home';
  var monthAnchor = null;
  var editDateKey = null;
  var timeCb = null;
  var confirmCb = null;
  var deferredInstall = null;

  /* ======================= STOCKAGE LOCAL ======================= */
  function lsGet(k, fallback) {
    try { var v = localStorage.getItem(k); return v === null ? fallback : v; } catch (e) { return fallback; }
  }
  function lsSet(k, v) { try { localStorage.setItem(k, v); } catch (e) {} }
  function lsDel(k) { try { localStorage.removeItem(k); } catch (e) {} }

  function loadSettings() {
    var raw = lsGet(SETTINGS_KEY, null);
    var s = Object.assign({}, DEFAULT_SETTINGS);
    if (raw) {
      try {
        var o = JSON.parse(raw);
        Object.keys(DEFAULT_SETTINGS).forEach(function (k) {
          if (o[k] !== undefined && o[k] !== null) s[k] = o[k];
        });
      } catch (e) {}
    }
    return s;
  }
  function saveSettings() { lsSet(SETTINGS_KEY, JSON.stringify(settings)); }

  function emptyDay() { return { s1: { a: null, d: null, l: null }, s2: { a: null, d: null, l: null } }; }
  function normalizeDay(day, s) {
    s = s || settings;
    ['s1', 's2'].forEach(function (sk, idx) {
      var r = day[sk];
      r.l = r.a === null ? null : sessionLate(r, idx, s);
    });
    return day;
  }
  function loadDay(key) {
    var raw = lsGet(DAY_KEY + key, null);
    var day = emptyDay();
    if (!raw) return day;
    try {
      var o = JSON.parse(raw);
      ['s1', 's2'].forEach(function (sk) {
        var r = o[sk] || {};
        day[sk] = { a: num(r.a), d: num(r.d), l: num(r.l) };
      });
    } catch (e) {}
    if (settings) normalizeDay(day);
    return day;
  }
  function num(v) { return (typeof v === 'number' && isFinite(v)) ? v : null; }
  function saveDay(key, day) { normalizeDay(day); lsSet(DAY_KEY + key, JSON.stringify({ s1: day.s1, s2: day.s2 })); }
  function clearDay(key) { lsDel(DAY_KEY + key); }
  function sessionOf(day, i) { return i === 0 ? day.s1 : day.s2; }
  function withSession(day, i, rec) {
    var copy = { s1: Object.assign({}, day.s1), s2: Object.assign({}, day.s2) };
    if (i === 0) copy.s1 = rec; else copy.s2 = rec;
    return copy;
  }
  function isPointed(day) { return day.s1.a !== null || day.s2.a !== null; }
  function lateTotal(day) { return sessionLate(day.s1, 0, settings) + sessionLate(day.s2, 1, settings); }

  /* ======================= DATES & HORAIRES ======================= */
  function pad2(n) { return (n < 10 ? '0' : '') + n; }
  function fmt(m) { return pad2(Math.floor(m / 60)) + ':' + pad2(m % 60); }
  function rangeStr(a, b) { return LRI + fmt(a) + ' → ' + fmt(b) + PDI; }
  function sederLetter(i) { return LRI + (i === 0 ? 'א' : 'ב') + PDI; }
  function sederName(i) { return T.sederWord + ' ' + sederLetter(i); }
  function startOf(i, s) { s = s || settings; return i === 0 ? s.s1Start : s.s2Start; }
  function endOf(i, s) { s = s || settings; return i === 0 ? s.s1End : s.s2End; }
  function nowMin() { var d = new Date(); return d.getHours() * 60 + d.getMinutes(); }
  function dateKey(d) { return d.getFullYear() + '-' + pad2(d.getMonth() + 1) + '-' + pad2(d.getDate()); }
  function keyToDate(key) { var p = key.split('-'); return new Date(+p[0], +p[1] - 1, +p[2]); }
  function isSchoolDay(d) { var w = d.getDay(); return w !== 5 && w !== 6; }

  /* ======================= CALENDRIER HÉBRAÏQUE ======================= */
  // Mois 0..12 : Tichri (0) … Eloul (12). En année commune, l'indice 5 (Adar I) n'existe pas ;
  // l'indice 6 est Adar, ou Adar II en année embolismique.
  var HEB_MONTHS_FR = ['Tichri', 'Hèchvan', 'Kislev', 'Tévèt', 'Chevat', 'Adar I', 'Adar', 'Nissan', 'Iyar', 'Sivan', 'Tamouz', 'Av', 'Eloul'];
  var HEB_MONTHS_HE = ['תשרי', 'חשוון', 'כסלו', 'טבת', 'שבט', 'אדר א׳', 'אדר', 'ניסן', 'אייר', 'סיון', 'תמוז', 'אב', 'אלול'];
  var HEB_ICU = { tishri: 0, heshvan: 1, kislev: 2, tevet: 3, shevat: 4, 'adar i': 5, adar: 6, 'adar ii': 6, nisan: 7, iyar: 8, sivan: 9, tamuz: 10, av: 11, elul: 12 };
  var HEB_ONES = ['', 'א', 'ב', 'ג', 'ד', 'ה', 'ו', 'ז', 'ח', 'ט'];
  var HEB_TENS = ['', 'י', 'כ', 'ל', 'מ', 'נ', 'ס', 'ע', 'פ', 'צ'];
  var HEB_HUNDREDS = ['', 'ק', 'ר', 'ש', 'ת'];
  var hebFmtCache = null;

  function hebParts(date) {
    if (!hebFmtCache) {
      hebFmtCache = new Intl.DateTimeFormat('en-u-ca-hebrew', { timeZone: 'UTC', year: 'numeric', month: 'long', day: 'numeric' });
    }
    var noon = new Date(Date.UTC(date.getFullYear(), date.getMonth(), date.getDate(), 12));
    var parts = hebFmtCache.formatToParts(noon);
    var y = 0, mo = 0, day = 0, name = '';
    parts.forEach(function (p) {
      if (p.type === 'year') y = parseInt(p.value, 10);
      else if (p.type === 'month') name = p.value;
      else if (p.type === 'day') day = parseInt(p.value, 10);
    });
    mo = HEB_ICU[String(name).toLowerCase()];
    return { year: y, month: mo, day: day };
  }
  function addDays(date, n) { return new Date(date.getFullYear(), date.getMonth(), date.getDate() + n); }
  function isHebrewLeap(y) { return ((7 * y + 1) % 19) < 7; }
  function hebrewMonthContaining(date) {
    var hp = hebParts(date);
    var start = addDays(date, -(hp.day - 1));
    var len = hebParts(addDays(start, 29)).day === 1 ? 29 : 30;
    return { hebrew: true, year: hp.year, month: hp.month, start: start, end: addDays(start, len - 1), days: len };
  }
  function nextHebrewMonth(y, m) {
    if (m === 12) return { year: y + 1, month: 0 };
    if (!isHebrewLeap(y) && m === 4) return { year: y, month: 6 };
    return { year: y, month: m + 1 };
  }
  function shiftHebrewMonth(anchor, delta) {
    var y = anchor.year, m = anchor.month, start = anchor.start;
    var step = delta >= 0 ? 1 : -1;
    for (var k = 0; k < Math.abs(delta); k++) {
      if (step > 0) {
        var len = hebParts(addDays(start, 29)).day === 1 ? 29 : 30;
        start = addDays(start, len);
        var nm = nextHebrewMonth(y, m);
        y = nm.year; m = nm.month;
      } else {
        var last = addDays(start, -1);
        var hp = hebParts(last);
        y = hp.year; m = hp.month; start = addDays(last, -(hp.day - 1));
      }
    }
    var days = hebParts(addDays(start, 29)).day === 1 ? 29 : 30;
    return { hebrew: true, year: y, month: m, start: start, end: addDays(start, days - 1), days: days };
  }
  function gregorianMonthContaining(date) {
    var y = date.getFullYear(), m = date.getMonth();
    var start = new Date(y, m, 1);
    var days = new Date(y, m + 1, 0).getDate();
    return { hebrew: false, year: y, month: m, start: start, end: addDays(start, days - 1), days: days };
  }
  function monthContaining(date) {
    return settings && settings.hebrewCalendar === false ? gregorianMonthContaining(date) : hebrewMonthContaining(date);
  }
  function shiftMonthAnchor(anchor, delta) {
    if (anchor && anchor.hebrew === false) {
      return gregorianMonthContaining(new Date(anchor.year, anchor.month + delta, 1));
    }
    return shiftHebrewMonth(anchor, delta);
  }
  function hebrewGematria(value) {
    if (value <= 0) return String(value);
    var n = value, s = '';
    while (n >= 400) { s += 'ת'; n -= 400; }
    if (n >= 100) { s += HEB_HUNDREDS[Math.floor(n / 100)]; n %= 100; }
    if (n === 15) s += 'טו';
    else if (n === 16) s += 'טז';
    else {
      if (n >= 10) { s += HEB_TENS[Math.floor(n / 10)]; n %= 10; }
      if (n > 0) s += HEB_ONES[n];
    }
    return s.length <= 1 ? s : s.slice(0, -1) + '״' + s.slice(-1);
  }
  function hebrewMonthName(month) {
    var he = lang === 'he';
    var idx = month.month;
    var name;
    if (idx === 5) name = he ? 'אדר א׳' : 'Adar I';
    else if (idx === 6 && isHebrewLeap(month.year)) name = he ? 'אדר ב׳' : 'Adar II';
    else name = (he ? HEB_MONTHS_HE : HEB_MONTHS_FR)[idx];
    return capitalize(name);
  }
  function hebrewYearLabel(y) { return lang === 'he' ? hebrewGematria(y % 1000) : String(y); }
  function hebrewDayLabel(d) { return lang === 'he' ? hebrewGematria(d) : String(d); }
  function hebrewDateLabel(date) {
    var hp = hebParts(date);
    return hebrewDayLabel(hp.day) + ' ' + hebrewMonthName({ year: hp.year, month: hp.month }) + ' ' + hebrewYearLabel(hp.year);
  }
  /** Période comptable du mois hébraïque : du 1er du mois au 1er du mois suivant. */
  function hebrewPeriodLabel(anchor) {
    var next = nextHebrewMonth(anchor.year, anchor.month);
    var n1 = hebrewMonthName({ year: anchor.year, month: anchor.month });
    var n2 = hebrewMonthName({ year: next.year, month: next.month });
    var y1 = hebrewYearLabel(anchor.year), y2 = hebrewYearLabel(next.year);
    if (lang === 'he') {
      return next.year === anchor.year
        ? 'מ־א׳ ב' + n1 + ' עד א׳ ב' + n2 + ' ' + y1
        : 'מ־א׳ ב' + n1 + ' ' + y1 + ' עד א׳ ב' + n2 + ' ' + y2;
    }
    return next.year === anchor.year
      ? 'du 1 ' + n1 + ' au 1 ' + n2 + ' ' + y1
      : 'du 1 ' + n1 + ' ' + y1 + ' au 1 ' + n2 + ' ' + y2;
  }
  function gregorianRange(anchor) {
    var a = anchor.start, b = anchor.end;
    var dFmt = new Intl.DateTimeFormat(T.locale, { day: 'numeric', month: 'short' });
    var dFmtY = new Intl.DateTimeFormat(T.locale, { day: 'numeric', month: 'short', year: 'numeric' });
    if (a.getFullYear() === b.getFullYear()) return dFmt.format(a) + ' – ' + dFmtY.format(b);
    return dFmtY.format(a) + ' – ' + dFmtY.format(b);
  }
  function lateMinutes(arr, start, grace) { return arr === null ? 0 : Math.max(0, arr - start - grace); }
  /* Retard compté : minutes de retard à l'arrivée + minutes parties avant la fin normale, moins la tolérance. */
  function sessionLate(rec, i, s) {
    if (rec.a === null) return 0;
    s = s || settings;
    var total = Math.max(0, rec.a - startOf(i, s)) + (rec.d !== null ? Math.max(0, endOf(i, s) - rec.d) : 0);
    return Math.max(0, total - s.graceMinutes);
  }
  function activeSession(now, s) { return now <= s.s1End ? 0 : 1; }
  function canRecordArrival(now, i, s) { var st = i === 0 ? s.s1Start : s.s2Start, en = i === 0 ? s.s1End : s.s2End; return now >= st - ARRIVAL_LEAD && now <= en; }
  function canRecordDeparture(now, i, s) { var st = i === 0 ? s.s1Start : s.s2Start, en = i === 0 ? s.s1End : s.s2End; return now >= st && now <= en; }

  function monthStatsRange(anchor) {
    var total = 0, s1 = 0, s2 = 0, lateDays = 0, pointed = 0;
    for (var d = 0; d < anchor.days; d++) {
      var date = addDays(anchor.start, d);
      if (!isSchoolDay(date)) continue;
      var rec = loadDay(dateKey(date));
      var l1 = rec.s1.a !== null ? sessionLate(rec.s1, 0, settings) : 0;
      var l2 = rec.s2.a !== null ? sessionLate(rec.s2, 1, settings) : 0;
      if (rec.s1.a !== null) pointed++;
      if (rec.s2.a !== null) pointed++;
      s1 += l1; s2 += l2; total += l1 + l2;
      if (l1 > 0 || l2 > 0) lateDays++;
    }
    return { total: total, s1: s1, s2: s2, lateDays: lateDays, pointed: pointed };
  }

  function formatDuration(min) {
    if (lang === 'he') {
      if (min < 60) return min + ' דק׳';
      var hh = Math.floor(min / 60), mm = min % 60;
      return mm === 0 ? hh + ' ש׳' : hh + ' ש׳ ' + pad2(mm);
    }
    if (min < 60) return min + ' min';
    var h = Math.floor(min / 60), m2 = min % 60;
    return m2 === 0 ? h + ' h' : h + ' h ' + pad2(m2);
  }

  function capitalize(s) { return s ? s.charAt(0).toUpperCase() + s.slice(1) : s; }
  function weekdayLong(d) { return new Intl.DateTimeFormat(T.locale, { weekday: 'long' }).format(d); }
  function weekdayShort(d) { return new Intl.DateTimeFormat(T.locale, { weekday: 'short' }).format(d); }
  function monthLong(d) { return new Intl.DateTimeFormat(T.locale, { month: 'long' }).format(d); }
  function dateFullLong(d) {
    var y = d.getFullYear(), m = d.getMonth() + 1, day = d.getDate();
    var out = capitalize(weekdayLong(d)) + ' ' + day + ' ' + monthLong(d) + ' ' + y;
    if (lang === 'he') out = capitalize(weekdayLong(d)) + ', ' + day + ' ב' + monthLong(d) + ' ' + y;
    return out;
  }
  function dateFullYear(d) {
    var out = capitalize(weekdayLong(d)) + ' ' + d.getDate() + ' ' + monthLong(d) + ' ' + d.getFullYear();
    if (lang === 'he') out = capitalize(weekdayLong(d)) + ', ' + d.getDate() + ' ב' + monthLong(d) + ' ' + d.getFullYear();
    return out;
  }
  function shortDayTitle(d) {
    var out = capitalize(weekdayLong(d)) + ' ' + d.getDate() + ' ' + monthLong(d);
    if (lang === 'he') out = capitalize(weekdayLong(d)) + ', ' + d.getDate() + ' ב' + monthLong(d);
    return out;
  }

  function $(id) { return document.getElementById(id); }
  function esc(s) { return String(s).replace(/[&<>"]/g, function (c) { return ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]; }); }

  /* ======================= TOAST & DIALOGUES ======================= */
  var toastTimer = null;
  function showToast(msg) {
    var t = $('toast');
    t.textContent = msg;
    t.hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(function () { t.hidden = true; }, 2800);
  }

  function applyStatic() {
    document.documentElement.lang = lang === 'he' ? 'he' : 'fr';
    document.documentElement.dir = lang === 'he' ? 'rtl' : 'ltr';
    $('btnSettings').textContent = T.settings;
    $('chipS1').textContent = T.chip1;
    $('chipS2').textContent = T.chip2;
    $('btnArriveLabel').textContent = T.btnArrive;
    $('lblMonthThis').textContent = T.monthThis;
    $('lblRecent').textContent = T.lastDays;
    $('lblRecap').textContent = T.recapTitle;
    $('btnMonthSettings').textContent = T.settings;
    $('lblStatS1').textContent = T.sederWord + ' ' + sederLetter(0);
    $('lblStatS2').textContent = T.sederWord + ' ' + sederLetter(1);
    $('lblStatLateDays').textContent = T.statLateDays;
    $('lblMonthDetail').textContent = T.monthDetailTitle;
    $('lblMonthHint').textContent = T.monthHint;
    $('btnAddDay').textContent = T.btnAddDay;
    $('monthEmpty').textContent = T.monthEmpty;
    $('lblSettingsHeader').textContent = T.settingsHeader;
    $('lblSettingsTitle').textContent = T.settings;
    $('settingsFooter').textContent = T.footer;
    $('btnInstall').textContent = T.installBtn;
  }

  function openConfirm(title, msg, yesLabel, noLabel, cb) {
    $('confirmTitle').textContent = title;
    $('confirmMsg').textContent = msg;
    $('btnConfirmYes').textContent = yesLabel;
    $('btnConfirmNo').textContent = noLabel;
    confirmCb = cb;
    $('confirmOverlay').hidden = false;
  }
  function closeConfirm() { $('confirmOverlay').hidden = true; confirmCb = null; }

  function openTimePicker(initial, title, onOk) {
    var hSel = $('pickHour'), mSel = $('pickMinute');
    if (!hSel.options.length) {
      for (var h = 0; h < 24; h++) { var oh = document.createElement('option'); oh.value = h; oh.textContent = pad2(h); hSel.appendChild(oh); }
      for (var m = 0; m < 60; m++) { var om = document.createElement('option'); om.value = m; om.textContent = pad2(m); mSel.appendChild(om); }
    }
    initial = ((initial % 1440) + 1440) % 1440;
    hSel.value = String(Math.floor(initial / 60));
    mSel.value = String(initial % 60);
    $('timeTitle').textContent = title;
    $('btnTimeCancel').textContent = T.cancel;
    $('btnTimeOk').textContent = T.ok;
    timeCb = onOk;
    $('timeOverlay').hidden = false;
  }
  function closeTimePicker() { $('timeOverlay').hidden = true; timeCb = null; }

  /* ======================= NAVIGATION ======================= */
  function showView(v) {
    currentView = v;
    $('viewHome').hidden = v !== 'home';
    $('viewMonth').hidden = v !== 'month';
    $('viewSettings').hidden = v !== 'settings';
    if (v === 'home') renderHome();
    else if (v === 'month') renderMonth();
    else renderSettings();
    window.scrollTo(0, 0);
  }

  /* ======================= ACCUEIL ======================= */
  function renderHome() {
    var now = nowMin();
    var today = new Date();
    var key = dateKey(today);
    var school = isSchoolDay(today);
    var day = loadDay(key);
    var rec = sessionOf(day, selected);
    var start = startOf(selected), end = endOf(selected);
    var late = sessionLate(rec, selected, settings);
    var sName = sederName(selected);
    var range = rangeStr(start, end);
    var locale = T.locale;

    $('liveClock').textContent = fmt(now);
    $('greet').textContent = now < 720 ? T.greetMorning : T.greetAfternoon;
    $('heroDate').textContent = dateFullLong(today) + (settings.hebrewCalendar !== false ? ' · ' + hebrewDateLabel(today) : '');

    $('chipS1').classList.toggle('active', selected === 0);
    $('chipS2').classList.toggle('active', selected === 1);

    var status = '', detail = '', showArrive = false, showActions = false, showLeave = false, closed = '';

    if (!school) {
      status = T.restDay;
      detail = T.restDetail;
    } else if (rec.a === null) {
      status = sName;
      if (now > end) {
        detail = T.sessionEnded(fmt(end));
      } else if (canRecordArrival(now, selected, settings)) {
        showArrive = true;
        detail = T.heroWaitingDetail(sName, range, T.btnArrive);
      } else {
        detail = sName + ' · ' + range;
      }
    } else {
      status = fmt(rec.a);
      var base = late > 0 ? T.heroLateDetail(late, fmt(rec.a), fmt(end)) : T.heroOntimeDetail(fmt(rec.a), fmt(end));
      detail = sName + ' · ' + range + ' · ' + base + (rec.d !== null ? T.departedSuffix(fmt(rec.d)) : '');
      showActions = true;
      showLeave = rec.d === null && canRecordDeparture(now, selected, settings);
      if (rec.d !== null) closed = T.sessionClosed(fmt(rec.d), fmt(end));
      else if (now > end) closed = T.sessionEnded(fmt(end));
    }

    $('heroStatus').textContent = status;
    $('heroDetail').textContent = detail;
    $('btnArrive').hidden = !showArrive;
    $('rowActions').hidden = !showActions;
    $('btnLeave').hidden = !showLeave;
    $('btnFix').textContent = rec.d === null ? T.btnFix : T.btnEdit;
    $('btnLeave').textContent = T.btnLeave;
    $('sessionClosed').hidden = !closed;
    $('sessionClosed').textContent = closed;

    // Résumé du mois en cours : mois hébraïque (1er → 29/30) ou mois grégorien selon le réglage
    if (settings.hebrewCalendar !== false) {
      var hMonth = hebrewMonthContaining(today);
      var stats = monthStatsRange(hMonth);
      $('monthTotal').textContent = formatDuration(stats.total);
      $('monthSub').textContent = T.monthSubPeriod(hebrewPeriodLabel(hMonth));
    } else {
      var gMonth = gregorianMonthContaining(today);
      var gStats = monthStatsRange(gMonth);
      $('monthTotal').textContent = formatDuration(gStats.total);
      $('monthSub').textContent = T.monthSub(monthLong(today).toLowerCase(locale), today.getFullYear());
    }

    renderRecent(today);
  }

  function renderRecent(today) {
    var wrap = $('listRecent');
    wrap.innerHTML = '';
    for (var off = 0; off < 5; off++) {
      var d = new Date(today.getFullYear(), today.getMonth(), today.getDate() - off);
      var key = dateKey(d);
      var rec = loadDay(key);
      var school = isSchoolDay(d);
      var btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'recent-row';
      btn.setAttribute('data-date', key);

      var title = off === 0 ? T.today : (off === 1 ? T.yesterday : shortDayTitle(d));
      var sub = '';
      var pillsHtml = '';

      if (!school) {
        sub = T.restDay;
        pillsHtml = '<span class="pill neutral">–</span>';
      } else if (!isPointed(rec)) {
        sub = T.presentTap;
        pillsHtml = '<span class="pill ok ok-big">✓</span>';
      } else {
        var parts = [];
        [0, 1].forEach(function (i) {
          var r = sessionOf(rec, i);
          if (r.a !== null) parts.push(sederLetter(i) + ' ' + fmt(r.a));
        });
        sub = parts.join('  ');
        pillsHtml =
          pillHtml(LRI + 'א' + PDI, rec.s1, 'warn') +
          pillHtml(LRI + 'ב' + PDI, rec.s2, 'rose');
      }

      btn.innerHTML =
        '<span class="day-badge">' + d.getDate() + '</span>' +
        '<span class="recent-main"><span class="recent-title">' + esc(title) + '</span><span class="recent-sub" style="display:block">' + esc(sub) + '</span></span>' +
        '<span class="pills">' + pillsHtml + '</span>';
      wrap.appendChild(btn);
    }
  }

  function pillHtml(letter, rec, colorClass) {
    if (rec.a === null) return '<span class="pill neutral">' + letter + ' –</span>';
    if ((rec.l || 0) > 0) return '<span class="pill ' + colorClass + '">' + letter + ' -' + rec.l + '</span>';
    return '<span class="pill ok">' + letter + ' ✓</span>';
  }

  /* ======================= ACTIONS ACCUEIL ======================= */
  function syncDay(key, date, index, rec) {
    var day = loadDay(key);
    day = withSession(day, index, rec);
    saveDay(key, day);
    return day;
  }

  function recordArrival() {
    var date = new Date();
    var key = dateKey(date);
    var now = nowMin();
    var index = selected;
    if (!isSchoolDay(date)) { showToast(T.restToast); renderHome(); return; }
    if (!canRecordArrival(now, index, settings)) { renderHome(); return; }
    var day = loadDay(key);
    var rec = sessionOf(day, index);
    if (rec.a !== null) { renderHome(); return; }
    rec = { a: now, d: null, l: null };
    var late = sessionLate(rec, index, settings);
    rec.l = late;
    syncDay(key, date, index, rec);
    showToast(T.toastArrival(fmt(now), late));
    renderHome();
  }

  function correctArrival() {
    var key = dateKey(new Date());
    var index = selected;
    var rec = sessionOf(loadDay(key), index);
    var initial = rec.a !== null ? rec.a : startOf(index);
    openTimePicker(initial, sederName(index) + ' · ' + T.editArrival, function (minute) {
      var day = loadDay(key);
      var updated = sessionOf(day, index);
      updated = { a: minute, d: updated.d, l: null };
      if (updated.d !== null && updated.d < minute) updated.d = null;
      updated.l = sessionLate(updated, index, settings);
      syncDay(key, new Date(), index, updated);
      renderHome();
    });
  }

  function recordEarlyDeparture() {
    var date = new Date();
    var key = dateKey(date);
    var index = selected;
    var now = nowMin();
    var end = endOf(index);
    var rec = sessionOf(loadDay(key), index);
    if (rec.a === null || rec.d !== null) return;
    if (!isSchoolDay(date) || !canRecordDeparture(now, index, settings)) { renderHome(); return; }
    var early = Math.max(0, end - now);
    openConfirm(
      T.dialogDepartureTitle,
      early > 0
        ? T.dialogDepartureMsgEarly(fmt(now), sederName(index), fmt(end), early)
        : T.dialogDepartureMsg(fmt(now), sederName(index), fmt(end)),
      T.dialogDepartureYes, T.cancel,
      function () {
        var r = sessionOf(loadDay(key), index);
        r = { a: r.a, d: now, l: null };
        r.l = sessionLate(r, index, settings);
        syncDay(key, date, index, r);
        showToast(r.l > 0 ? T.toastDepartedLate(fmt(now), r.l) : T.toastDeparture(fmt(now)));
        renderHome();
      }
    );
  }

  /* ======================= RÉCAPITULATIF DU MOIS ======================= */
  function openMonth(anchor) {
    monthAnchor = anchor;
    showView('month');
  }

  function renderMonth() {
    var anchor = monthAnchor;
    if (!anchor || (anchor.hebrew === false) !== (settings.hebrewCalendar === false)) {
      anchor = monthContaining(new Date());
    }
    monthAnchor = anchor;
    var isHebrew = anchor.hebrew !== false;
    var stats = monthStatsRange(anchor);
    var today = new Date();
    var todayKey = dateKey(today);
    var isThisMonth = dateKey(anchor.start) <= todayKey && todayKey <= dateKey(anchor.end);

    $('monthLabel').textContent = (isHebrew
      ? hebrewMonthName(anchor) + ' ' + hebrewYearLabel(anchor.year)
      : monthLong(anchor.start) + ' ' + anchor.year).toUpperCase();
    if ($('monthRange')) $('monthRange').textContent = isHebrew ? hebrewPeriodLabel(anchor) + '\n' + gregorianRange(anchor) : '';
    $('monthBig').textContent = T === I18N.he ? formatDuration(stats.total) : stats.total + ' min';
    $('monthBigSub').textContent = stats.total >= 60 ? T.monthBigSubHours(formatDuration(stats.total)) : T.monthBigSubPlain;
    $('statS1').textContent = T === I18N.he ? formatDuration(stats.s1) : stats.s1 + ' min';
    $('statS2').textContent = T === I18N.he ? formatDuration(stats.s2) : stats.s2 + ' min';
    $('statLateDays').textContent = lang === 'he' ? stats.lateDays + ' ימים' : stats.lateDays + ' j';

    var wrap = $('monthDays');
    wrap.innerHTML = '';
    for (var d = 1; d <= anchor.days; d++) {
      var date = addDays(anchor.start, d - 1);
      var rec = loadDay(dateKey(date));
      var school = isSchoolDay(date);
      var isToday = dateKey(date) === todayKey;
      var btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'day-card' + (isToday ? ' today' : '');
      btn.setAttribute('data-date', dateKey(date));

      var rows = '';
      [0, 1].forEach(function (i) {
        var s = sessionOf(rec, i);
        var letter = i === 0 ? LRI + 'א' + PDI : LRI + 'ב' + PDI;
        var valHtml, pillHtmlStr = '';
        if (!school) {
          valHtml = '<span class="day-value muted">' + esc(T.restDay) + '</span>';
        } else if (s.a === null) {
          valHtml = '<span class="day-value muted">' + esc(T.present) + '</span>';
        } else {
          var dep = s.d !== null ? s.d : endOf(i);
          valHtml = '<span class="day-value">' + esc(fmt(s.a) + ' → ' + fmt(dep)) + '</span>';
          var late = sessionLate(s, i, settings);
          pillHtmlStr = late > 0
            ? '<span class="pill warn day-badge-pill">-' + late + '</span>'
            : '<span class="pill ok day-badge-pill">✓</span>';
        }
        rows += '<span class="day-session"><span class="day-letter">' + letter + '</span>' + valHtml + pillHtmlStr + '</span>';
      });

      var total = lateTotal(rec);
      var badge = '';
      if (school && isPointed(rec)) {
        badge = total > 0 ? '<span class="pill warn day-total">-' + total + '</span>' : '<span class="pill ok day-total">✓</span>';
      }

      btn.innerHTML =
        '<span class="day-col"><span class="day-num' + (isToday ? ' today' : '') + '">' + esc(isHebrew ? hebrewDayLabel(d) : String(d)) + '</span><span class="day-dow">' + esc(weekdayShort(date)) + '</span></span>' +
        '<span class="day-sessions">' + rows + '</span>' + badge;
      wrap.appendChild(btn);
    }
    $('monthEmpty').hidden = stats.pointed !== 0;

    if (isThisMonth) {
      var tEl = wrap.querySelector('.day-card.today');
      if (tEl && tEl.scrollIntoView) {
        setTimeout(function () { tEl.scrollIntoView({ block: 'center' }); }, 60);
      }
    }
  }

  /* ======================= ÉDITION D'UNE JOURNÉE ======================= */
  function openEdit(key) {
    editDateKey = key;
    renderEdit();
    $('editOverlay').hidden = false;
  }
  function closeEdit() { $('editOverlay').hidden = true; editDateKey = null; }

  function renderEdit() {
    if (!editDateKey) return;
    var date = keyToDate(editDateKey);
    var day = loadDay(editDateKey);
    var school = isSchoolDay(date);
    $('editTitle').textContent = dateFullYear(date) + (settings.hebrewCalendar !== false ? ' · ' + hebrewDateLabel(date) : '');
    $('btnEditClear').textContent = T.deleteAll;
    $('btnEditClose').textContent = T.close;

    var html = '';
    if (!school) html += '<div class="edit-note">' + esc(T.restDetail) + '</div>';

    for (var i = 0; i < 2; i++) {
      var rec = sessionOf(day, i);
      var st = startOf(i), en = endOf(i);
      html += '<div class="edit-header">' + esc(T.sederWord.toUpperCase() + ' ' + sederLetter(i) + '  ·  ' + rangeStr(st, en)) + '</div>';
      html += editRow(i, 'arr', T.editArrival, rec.a !== null ? fmt(rec.a) : T.editNotPointed, rec.a !== null ? chipFor(rec, i) : null, rec.a !== null);
      if (rec.a !== null) {
        var earlyMin = rec.d !== null ? Math.max(0, en - rec.d) : 0;
        var depChip = rec.d !== null ? (earlyMin > 0 ? { text: T.chipEarlyMin(earlyMin), cls: 'warn' } : { text: T.chipOntime, cls: 'ok' }) : null;
        html += editRow(i, 'dep', T.editDeparture(fmt(en)), rec.d !== null ? fmt(rec.d) : T.editNormalEnd, depChip, rec.d !== null);
      }
    }
    $('editBody').innerHTML = html;
  }

  function chipFor(rec, i) {
    var late = lateMinutes(rec.a, startOf(i), settings.graceMinutes);
    return late > 0 ? { text: T.chipLate(late), cls: 'warn' } : { text: T.chipOntime, cls: 'ok' };
  }

  function editRow(i, kind, label, value, chip, canClear) {
    var chipHtml = chip ? '<span class="pill ' + chip.cls + '">' + esc(chip.text) + '</span>' : '';
    var xHtml = canClear ? '<button type="button" class="edit-x" data-act="clear" data-kind="' + kind + '" data-i="' + i + '" aria-label="' + esc(T.editDelete) + '">✕</button>' : '';
    return '<div class="edit-row">' +
      '<button type="button" class="edit-row edit-row-btn" data-act="edit" data-kind="' + kind + '" data-i="' + i + '" style="padding:0;flex:1;gap:6px">' +
      '<span class="edit-label">' + esc(label) + '</span>' + chipHtml +
      '<span class="edit-value' + (kind === 'arr' && value === T.editNotPointed ? ' muted' : '') + '">' + esc(value) + '</span>' +
      '</button>' + xHtml + '</div>';
  }

  function editSession(i, kind) {
    var key = editDateKey;
    var day = loadDay(key);
    var rec = sessionOf(day, i);
    if (kind === 'arr') {
      if (rec.a === null) {
        // Saisie d'une arrivée : on propose l'heure de début du seder.
        openTimePicker(startOf(i), sederName(i) + ' · ' + T.editArrival, function (minute) {
          setArrival(key, i, minute);
        });
      } else {
        openTimePicker(rec.a, sederName(i) + ' · ' + T.editArrival, function (minute) {
          setArrival(key, i, minute);
        });
      }
    } else {
      var initial = rec.d !== null ? rec.d : endOf(i);
      openTimePicker(initial, sederName(i) + ' · ' + T.editDeparture(fmt(endOf(i))), function (minute) {
        setDeparture(key, i, minute);
      });
    }
  }

  function setArrival(key, i, minute) {
    var day = loadDay(key);
    var rec = sessionOf(day, i);
    var updated = { a: minute, d: rec.d, l: null };
    if (updated.d !== null && updated.d < minute) updated.d = null;
    updated.l = sessionLate(updated, i, settings);
    saveDay(key, withSession(day, i, updated));
    renderEdit(); renderMonth();
  }
  function setDeparture(key, i, minute) {
    var day = loadDay(key);
    var rec = sessionOf(day, i);
    if (rec.a === null) return;
    var updated = { a: rec.a, d: minute, l: null };
    updated.l = sessionLate(updated, i, settings);
    saveDay(key, withSession(day, i, updated));
    renderEdit(); renderMonth();
  }
  function clearDeparture(key, i) {
    var day = loadDay(key);
    var rec = sessionOf(day, i);
    if (rec.a === null) return;
    var updated = { a: rec.a, d: null, l: null };
    updated.l = sessionLate(updated, i, settings);
    saveDay(key, withSession(day, i, updated));
    renderEdit(); renderMonth();
  }
  function clearSession(key, i) {
    var day = loadDay(key);
    day = withSession(day, i, { a: null, d: null, l: null });
    if (!isPointed(day)) clearDay(key); else saveDay(key, day);
    renderEdit(); renderMonth();
  }
  function clearWholeDay(key) {
    openConfirm(T.confirmClearTitle, T.confirmClearMsg, T.editDelete, T.cancel, function () {
      clearDay(key);
      showToast(T.editClearedToast);
      renderEdit(); renderMonth();
    });
  }

  /* ======================= RÉGLAGES ======================= */
  function renderSettings() {
    var s = settings;
    var cal = T === I18N.he;
    function timeRow(label, id) {
      return '<div class="set-row"><span class="set-row-label">' + esc(label) + '</span>' +
        '<input type="time" class="time-input" data-set="' + id + '" value="' + fmt(s[id]) + '"></div>';
    }
    function sep() { return '<div class="set-sep"></div>'; }
    var html = '';

    html += '<div class="set-card"><span class="label">' + esc(T.seder1Morning) + '</span>' +
      '<div class="set-h">' + esc(T.morningSchedule) + '</div>' +
      timeRow(T.startTime, 's1Start') + sep() + timeRow(T.endTime, 's1End') + '</div>';

    html += '<div class="set-card"><span class="label">' + esc(T.seder2Afternoon) + '</span>' +
      '<div class="set-h">' + esc(T.afternoonSchedule) + '</div>' +
      timeRow(T.startTime, 's2Start') + sep() + timeRow(T.endTime, 's2End') + '</div>';

    html += '<div class="set-card">' +
      '<div class="set-row" style="margin-top:0"><div style="flex:1"><span class="label">' + esc(T.dailyReminder) + '</span>' +
      '<div class="set-h">' + esc(T.morningNotif) + '</div></div>' +
      '<label class="switch"><input type="checkbox" id="swReminder"' + (s.reminderEnabled ? ' checked' : '') + '><span class="slider"></span></label></div>' +
      '<div class="set-desc">' + esc(s.reminderEnabled ? T.reminderOnInfo(fmt(s.reminderMinute)) : T.reminderOffInfo) + '</div>' +
      '<div class="set-desc">' + esc(T.reminderWebNote) + '</div>' +
      sep() + timeRow(T.reminderTime, 'reminderMinute') + '</div>';

    html += '<div class="set-card"><span class="label">' + esc(T.lateCounting) + '</span>' +
      '<div class="set-h">' + esc(T.tolerance) + '</div>' +
      '<div class="set-desc">' + esc(s.graceMinutes === 0 ? T.graceZeroInfo : T.graceInfo(s.graceMinutes)) + '</div>' +
      '<div class="set-row"><span class="set-row-label">' + esc(T.toleranceMinutes) + '</span>' +
      '<div class="stepper"><button type="button" class="step-btn" data-grace="-1">−</button>' +
      '<span class="step-val">' + (lang === 'he' ? s.graceMinutes + ' דק׳' : s.graceMinutes + ' min') + '</span>' +
      '<button type="button" class="step-btn" data-grace="1">+</button></div></div></div>';

    html += '<div class="set-card"><span class="label">' + esc(T.calendarTitle) + '</span>' +
      '<div class="set-row" style="margin-top:0"><div style="flex:1"><span class="set-h" style="margin-top:0">' + esc(T.calendarLabel) + '</span>' +
      '<div class="set-desc" style="margin-left:0">' + esc(T.calendarDesc) + '</div></div>' +
      '<label class="switch"><input type="checkbox" id="swHebrewCalendar"' + (s.hebrewCalendar !== false ? ' checked' : '') + '><span class="slider"></span></label></div></div>';

    html += '<div class="set-card"><span class="label">' + esc(T.languageTitle) + '</span>' +
      '<div class="set-h">' + esc(T.languageLabel) + '</div>' +
      '<button type="button" class="set-row set-row-btn" data-lang="fr"><span class="set-row-label">' + esc(T.languageFr) + '</span><span class="lang-check' + (lang === 'fr' ? '' : ' off') + '">✓</span></button>' +
      '<div class="set-sep"></div>' +
      '<button type="button" class="set-row set-row-btn" data-lang="he"><span class="set-row-label">' + esc(T.languageHe) + '</span><span class="lang-check' + (lang === 'he' ? '' : ' off') + '">✓</span></button>' +
      '</div>';

    html += '<div class="set-card"><span class="label">' + esc(T.localTitle) + '</span>' +
      '<div class="set-h">' + esc(T.localLabel) + '</div>' +
      '<div class="set-desc">' + esc(T.localNote) + '</div>' +
      '<div class="set-row"><span class="set-row-label">' + esc(T.localDevice) + '</span><span class="val-pill">' + esc(deviceLabel()) + '</span></div></div>';

    $('settingsBody').innerHTML = html;
  }

  function deviceLabel() {
    var ua = navigator.userAgent || '';
    if (/iPhone|iPad|iPod/i.test(ua)) return 'iOS';
    if (/Android/i.test(ua)) return 'Android';
    if (/Mac/i.test(ua)) return 'Mac';
    if (/Windows/i.test(ua)) return 'Windows';
    return 'Web';
  }

  function setSetting(id, value) {
    if (id === 'reminderMinute' || id === 's1Start' || id === 's1End' || id === 's2Start' || id === 's2End') {
      if (typeof value !== 'number' || isNaN(value)) return;
      settings[id] = Math.max(0, Math.min(1439, value));
    }
    saveSettings();
  }

  function changeGrace(delta) {
    settings.graceMinutes = Math.max(0, Math.min(60, settings.graceMinutes + delta));
    saveSettings();
    renderSettings();
  }

  function setLanguage(newLang) {
    if (newLang === lang) return;
    lang = newLang;
    T = I18N[lang];
    lsSet(LANG_KEY, lang);
    applyStatic();
    if (currentView === 'settings') renderSettings();
    else if (currentView === 'month') renderMonth();
    else renderHome();
    setupReminderChannel();
  }

  /* ======================= RAPPEL / NOTIFICATIONS ======================= */
  function notificationsSupported() { return 'Notification' in window; }

  function setupReminderChannel() {
    if (notificationsSupported() && Notification.permission === 'granted' && navigator.serviceWorker && navigator.serviceWorker.ready) {
      navigator.serviceWorker.ready.then(function (reg) {
        try {
          reg.getNotifications({ tag: 'nohehout-channel' }).then(function (list) {
            if (!list.length) reg.showNotification(T.notifReminderTitle(sederName(0)), { tag: 'nohehout-channel', silent: true, showTrigger: undefined, body: T.notifChannelBody || '' });
          });
        } catch (e) {}
      }).catch(function () {});
    }
  }

  function checkReminder() {
    if (!settings.reminderEnabled || !notificationsSupported() || Notification.permission !== 'granted') return;
    var now = new Date();
    if (!isSchoolDay(now)) return;
    var nm = now.getHours() * 60 + now.getMinutes();
    if (nm !== settings.reminderMinute) return;
    var stamp = dateKey(now) + ' ' + settings.reminderMinute;
    if (lsGet(REM_KEY, '') === stamp) return;
    var idx = activeSession(nm, settings);
    var day = loadDay(dateKey(now));
    if (sessionOf(day, idx).a !== null) return;
    lsSet(REM_KEY, stamp);
    var sName = sederName(idx);
    var title = T.notifReminderTitle(sName);
    var body = T.notifReminderText(sName, fmt(startOf(idx)));
    navigateWorkerNotification(title, body);
  }

  function navigateWorkerNotification(title, body) {
    var opts = {
      body: body, icon: 'icons/icon-192.png', badge: 'icons/icon-192.png', tag: 'nohehout-reminder', renotify: true,
      data: { url: './?arrive=1' }, actions: [{ action: 'arrive', title: T.notifActionArrive }]
    };
    if (navigator.serviceWorker && navigator.serviceWorker.ready) {
      navigator.serviceWorker.ready.then(function (reg) {
        try { reg.showNotification(title, opts).catch(function () { fallbackNotify(title, body); }); }
        catch (e) { fallbackNotify(title, body); }
      }).catch(function () { fallbackNotify(title, body); });
    } else {
      fallbackNotify(title, body);
    }
  }
  function fallbackNotify(title, body) {
    try { new Notification(title, { body: body, icon: 'icons/icon-192.png', tag: 'nohehout-reminder' }); } catch (e) {}
  }

  function toggleReminder(on) {
    if (!on) { settings.reminderEnabled = false; saveSettings(); renderSettings(); return; }
    if (!notificationsSupported()) {
      showToast(T.notifDenied);
      settings.reminderEnabled = false; saveSettings(); renderSettings();
      return;
    }
    if (Notification.permission === 'granted') {
      settings.reminderEnabled = true; saveSettings(); renderSettings();
      return;
    }
    if (Notification.permission === 'denied') {
      showToast(T.notifDenied);
      settings.reminderEnabled = false; saveSettings(); renderSettings();
      return;
    }
    Notification.requestPermission().then(function (p) {
      settings.reminderEnabled = (p === 'granted');
      saveSettings();
      if (p !== 'granted') showToast(T.notifDenied);
      renderSettings();
    }).catch(function () {
      settings.reminderEnabled = false; saveSettings(); renderSettings();
    });
  }

  /* ======================= ÉVÉNEMENTS ======================= */
  function bindEvents() {
    $('chipS1').addEventListener('click', function () { selected = 0; chosenByUser = true; renderHome(); });
    $('chipS2').addEventListener('click', function () { selected = 1; chosenByUser = true; renderHome(); });
    $('btnArrive').addEventListener('click', recordArrival);
    $('btnFix').addEventListener('click', correctArrival);
    $('btnLeave').addEventListener('click', recordEarlyDeparture);
    $('btnSettings').addEventListener('click', function () { showView('settings'); });
    $('cardMonth').addEventListener('click', function () { openMonth(monthContaining(new Date())); });

    $('listRecent').addEventListener('click', function (e) {
      var row = e.target.closest('[data-date]');
      if (!row) return;
      var key = row.getAttribute('data-date');
      var d = keyToDate(key);
      openMonth(monthContaining(d));
      openEdit(key);
    });

    $('btnMonthBack').addEventListener('click', function () { showView('home'); });
    $('btnMonthSettings').addEventListener('click', function () { showView('settings'); });
    $('btnPrevMonth').addEventListener('click', function () {
      monthAnchor = shiftMonthAnchor(monthAnchor, -1); renderMonth();
    });
    $('btnNextMonth').addEventListener('click', function () {
      monthAnchor = shiftMonthAnchor(monthAnchor, 1); renderMonth();
    });
    $('btnAddDay').addEventListener('click', function () {
      var picker = $('datePicker');
      var today = new Date();
      var isThis = dateKey(monthAnchor.start) <= dateKey(today) && dateKey(today) <= dateKey(monthAnchor.end);
      picker.value = isThis ? dateKey(today) : dateKey(monthAnchor.start);
      if (picker.showPicker) { try { picker.showPicker(); } catch (e) { picker.click(); } } else picker.click();
    });
    $('datePicker').addEventListener('change', function (e) {
      var key = e.target.value;
      if (!key) return;
      var d = keyToDate(key);
      var m = monthContaining(d);
      if (!monthAnchor || dateKey(m.start) !== dateKey(monthAnchor.start)) {
        monthAnchor = m; renderMonth();
      }
      openEdit(key);
    });
    $('monthDays').addEventListener('click', function (e) {
      var card = e.target.closest('[data-date]');
      if (card) openEdit(card.getAttribute('data-date'));
    });

    $('btnSettingsBack').addEventListener('click', function () { showView(currentView === 'settings' ? 'home' : 'home'); });

    $('settingsBody').addEventListener('change', function (e) {
      var el = e.target;
      if (el && el.getAttribute && el.getAttribute('data-set')) {
        var parts = el.value.split(':');
        if (parts.length === 2) {
          setSetting(el.getAttribute('data-set'), parseInt(parts[0], 10) * 60 + parseInt(parts[1], 10));
          renderSettings();
        }
      }
    });
    $('settingsBody').addEventListener('click', function (e) {
      var t = e.target;
      var g = t.closest ? t.closest('[data-grace]') : null;
      if (g) { changeGrace(parseInt(g.getAttribute('data-grace'), 10)); return; }
      var l = t.closest ? t.closest('[data-lang]') : null;
      if (l) { setLanguage(l.getAttribute('data-lang')); return; }
    });
    $('settingsBody').addEventListener('change', function (e) {
      if (!e.target) return;
      if (e.target.id === 'swReminder') toggleReminder(e.target.checked);
      else if (e.target.id === 'swHebrewCalendar') {
        settings.hebrewCalendar = e.target.checked;
        saveSettings();
        monthAnchor = null;
        renderSettings();
      }
    });

    $('btnEditClose').addEventListener('click', closeEdit);
    $('btnEditClear').addEventListener('click', function () { if (editDateKey) clearWholeDay(editDateKey); });
    $('editOverlay').addEventListener('click', function (e) { if (e.target === $('editOverlay')) closeEdit(); });
    $('editBody').addEventListener('click', function (e) {
      var btn = e.target.closest('[data-act]');
      if (!btn) return;
      var act = btn.getAttribute('data-act');
      var i = parseInt(btn.getAttribute('data-i'), 10);
      var kind = btn.getAttribute('data-kind');
      var key = editDateKey;
      if (!key) return;
      if (act === 'edit') editSession(i, kind);
      else if (act === 'clear') {
        if (kind === 'arr') clearSession(key, i); else clearDeparture(key, i);
      }
    });

    $('btnTimeCancel').addEventListener('click', closeTimePicker);
    $('btnTimeOk').addEventListener('click', function () {
      var minute = parseInt($('pickHour').value, 10) * 60 + parseInt($('pickMinute').value, 10);
      var cb = timeCb;
      closeTimePicker();
      if (cb) cb(minute);
    });
    $('timeOverlay').addEventListener('click', function (e) { if (e.target === $('timeOverlay')) closeTimePicker(); });

    $('btnConfirmNo').addEventListener('click', closeConfirm);
    $('btnConfirmYes').addEventListener('click', function () {
      var cb = confirmCb;
      closeConfirm();
      if (cb) cb();
    });
    $('confirmOverlay').addEventListener('click', function (e) { if (e.target === $('confirmOverlay')) closeConfirm(); });

    $('btnInstall').addEventListener('click', function () {
      if (!deferredInstall) return;
      deferredInstall.prompt();
      deferredInstall.userChoice.then(function () { deferredInstall = null; $('installWrap').hidden = true; }).catch(function () {});
    });

    window.addEventListener('beforeinstallprompt', function (e) {
      e.preventDefault();
      deferredInstall = e;
      $('installWrap').hidden = false;
    });
    window.addEventListener('appinstalled', function () { $('installWrap').hidden = true; showToast(T.installDone); });

    document.addEventListener('keydown', function (e) {
      if (e.key === 'Escape') {
        if (!$('confirmOverlay').hidden) closeConfirm();
        else if (!$('timeOverlay').hidden) closeTimePicker();
        else if (!$('editOverlay').hidden) closeEdit();
      }
    });

    if (navigator.serviceWorker) {
      navigator.serviceWorker.addEventListener('message', function (e) {
        if (e.data && e.data.type === 'arrive') {
          if (!chosenByUser) selected = activeSession(nowMin(), settings);
          recordArrival();
          showView('home');
        }
      });
    }
  }

  /* ======================= DÉMARRAGE ======================= */
  function tick() {
    $('liveClock').textContent = fmt(nowMin());
    if (currentView === 'home') {
      // Rafraîchit l'écran d'accueil (changement d'heure, passage de seder, etc.)
      var prev = selected;
      if (!chosenByUser) selected = activeSession(nowMin(), settings);
      if (prev !== selected || !$('btnArrive').hidden || !$('rowActions').hidden || !$('sessionClosed').hidden) renderHome();
    }
    checkReminder();
  }

  // ---- Sauvegarde CSV : export et import des pointages ----
  function toMinutes(s) {
    var m = /^(\d{1,2}):(\d{2})$/.exec(String(s || '').trim());
    if (!m) return null;
    var v = (+m[1]) * 60 + (+m[2]);
    return v >= 0 && v < 1440 ? v : null;
  }
  function csvMsg(text) { var el = $('csvMsg'); if (el) el.textContent = text; }
  function exportCsv() {
    var rows = ['date;seder;arrivee;depart;retard_min'];
    var keys = [];
    try {
      for (var i = 0; i < localStorage.length; i++) {
        var k = localStorage.key(i);
        if (k && k.indexOf(DAY_KEY) === 0) keys.push(k.substring(DAY_KEY.length));
      }
    } catch (e) {}
    keys.sort();
    keys.forEach(function (key) {
      var day = loadDay(key);
      [0, 1].forEach(function (i) {
        var rec = sessionOf(day, i);
        if (rec.a === null && rec.d === null) return;
        rows.push([key, i + 1,
          rec.a === null ? '' : fmt(rec.a),
          rec.d === null ? '' : fmt(rec.d),
          rec.l === null ? '' : rec.l].join(';'));
      });
    });
    if (rows.length === 1) { csvMsg('Aucun pointage à exporter.'); return; }
    var blob = new Blob(['\ufeff' + rows.join('\n') + '\n'], { type: 'text/csv;charset=utf-8' });
    var url = URL.createObjectURL(blob);
    var a = document.createElement('a');
    a.href = url;
    a.download = 'nohehout-' + dateKey(new Date()) + '.csv';
    document.body.appendChild(a);
    a.click();
    setTimeout(function () { URL.revokeObjectURL(url); a.remove(); }, 1000);
    csvMsg(rows.length - 1 + ' ligne(s) exportée(s).');
  }
  function parseCsvRows(text) {
    var lines = String(text || '').replace(/^\ufeff/, '').split(/\r?\n/);
    var rows = [], skipped = 0;
    lines.forEach(function (line, idx) {
      if (!line.trim()) return;
      if (idx === 0 && /^date/i.test(line.trim())) return;
      var f = line.indexOf(';') >= 0 ? line.split(';') : line.split(',');
      var key = (f[0] || '').trim(), seder = (f[1] || '').trim();
      var i = seder === '1' ? 0 : seder === '2' ? 1 : -1;
      var a = toMinutes(f[2]), d = toMinutes(f[3]);
      if (!/^\d{4}-\d{2}-\d{2}$/.test(key) || i < 0 || (a === null && d === null)) { skipped++; return; }
      rows.push({ key: key, i: i, a: a, d: d });
    });
    return { rows: rows, skipped: skipped };
  }
  var pendingImport = null;
  function prepareImport(text) {
    var parsed = parseCsvRows(text);
    var conflicts = [];
    parsed.rows.forEach(function (row) {
      var cur = sessionOf(loadDay(row.key), row.i);
      ['a', 'd'].forEach(function (f) {
        var nv = row[f];
        if (nv === null || cur[f] === null || cur[f] === nv) return;
        conflicts.push({ key: row.key, i: row.i, field: f, cur: cur[f], nw: nv, useNew: false });
      });
    });
    pendingImport = { rows: parsed.rows, skipped: parsed.skipped, conflicts: conflicts };
    if (conflicts.length === 0) { applyImport(false); return; }
    renderConflicts();
  }
  function applyImport(replaceAll) {
    if (!pendingImport) return;
    var working = {}, count = 0;
    var conflictAt = {};
    pendingImport.conflicts.forEach(function (c) { conflictAt[c.key + '|' + c.i + '|' + c.field] = c; });
    pendingImport.rows.forEach(function (row) {
      if (!working[row.key]) working[row.key] = loadDay(row.key);
      var day = working[row.key];
      var rec = Object.assign({}, sessionOf(day, row.i));
      ['a', 'd'].forEach(function (f) {
        var nv = row[f];
        if (nv === null) return;
        if (rec[f] === null) { rec[f] = nv; return; }
        if (rec[f] === nv) return;
        var c = conflictAt[row.key + '|' + row.i + '|' + f];
        if (replaceAll === true || (replaceAll !== false && c && c.useNew)) rec[f] = nv;
      });
      rec.l = rec.a === null ? null : sessionLate(rec, row.i, settings);
      working[row.key] = withSession(day, row.i, rec);
      count++;
    });
    Object.keys(working).forEach(function (key) { saveDay(key, working[key]); });
    var msg = count + ' ligne(s) importée(s)' + (pendingImport.skipped ? ', ' + pendingImport.skipped + ' ignorée(s)' : '') + '.';
    pendingImport = null;
    closeConflicts();
    csvMsg(msg);
    if (currentView === 'home') renderHome();
  }
  function renderConflicts() {
    var body = $('csvConflictBody');
    var html = '';
    pendingImport.conflicts.forEach(function (c, k) {
      var label = c.key + ' · Seder ' + (c.i + 1) + ' · ' + (c.field === 'a' ? 'Arrivée' : 'Départ');
      html += '<div class="csv-row"><span class="csv-row-label">' + esc(label) + '</span>' +
        '<button type="button" class="csv-choice" data-k="' + k + '" data-new="0" aria-pressed="' + (!c.useNew) + '">Actuel : ' + fmt(c.cur) + '</button>' +
        '<button type="button" class="csv-choice" data-k="' + k + '" data-new="1" aria-pressed="' + (!!c.useNew) + '">Fichier : ' + fmt(c.nw) + '</button></div>';
    });
    body.innerHTML = html;
    $('csvOverlay').hidden = false;
  }
  function closeConflicts() { $('csvOverlay').hidden = true; $('csvConflictBody').innerHTML = ''; }
  function setAllConflicts(useNew) {
    if (!pendingImport) return;
    pendingImport.conflicts.forEach(function (c) { c.useNew = useNew; });
    renderConflicts();
  }
  function importCsv(text) { prepareImport(text); }
  function bindCollel() {
    var input = $('inputCollel');
    input.value = collelName();
    input.addEventListener('input', function () { lsSet(COLLEL_KEY, input.value.trim() || DEFAULT_COLLEL); renderCollel(); });
    renderCollel();
  }
  function collelName() { return lsGet(COLLEL_KEY, DEFAULT_COLLEL) || DEFAULT_COLLEL; }
  function renderCollel() { var el = $('lblCollel'); if (el) el.textContent = collelName(); }
  function bindData() {
    $('btnExportCsv').addEventListener('click', exportCsv);
    $('csvConflictBody').addEventListener('click', function (ev) {
      var b = ev.target.closest && ev.target.closest('.csv-choice');
      if (!b || !pendingImport) return;
      var c = pendingImport.conflicts[+b.getAttribute('data-k')];
      c.useNew = b.getAttribute('data-new') === '1';
      renderConflicts();
    });
    $('btnCsvCancel').addEventListener('click', function () { pendingImport = null; closeConflicts(); csvMsg('Import annulé.'); });
    $('btnCsvKeepAll').addEventListener('click', function () { setAllConflicts(false); });
    $('btnCsvReplaceAll').addEventListener('click', function () { setAllConflicts(true); });
    $('btnCsvApply').addEventListener('click', function () { applyImport(undefined); });
    bindCollel();
    $('btnImportCsv').addEventListener('click', function () { $('fileImportCsv').click(); });
    $('fileImportCsv').addEventListener('change', function (e) {
      var file = e.target.files && e.target.files[0];
      if (!file) return;
      var reader = new FileReader();
      reader.onload = function () { importCsv(reader.result); e.target.value = ''; };
      reader.readAsText(file, 'utf-8');
    });
  }

  function init() {
    lang = lsGet(LANG_KEY, 'fr') === 'he' ? 'he' : 'fr';
    T = I18N[lang];
    settings = loadSettings();
    selected = activeSession(nowMin(), settings);
    var today = new Date();
    monthAnchor = monthContaining(today);

    applyStatic();
    bindEvents();
    renderHome();

    if (navigator.serviceWorker && navigator.serviceWorker.register) {
      navigator.serviceWorker.register('sw.js').catch(function () {});
    }

    // Ouverture depuis la notification avec l'action « J'arrive »
    try {
      var params = new URLSearchParams(location.search);
      if (params.get('arrive') === '1') {
        selected = activeSession(nowMin(), settings);
        recordArrival();
        history.replaceState(null, '', location.pathname);
      }
    } catch (e) {}

    bindData();

    setInterval(tick, 15000);
    tick();
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init);
  else init();
})();
