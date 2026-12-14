/**
 * waqt - Arabic (dialect-first) date, time and number resolver for tool calls.
 *
 * Give it what a person actually said ("فكرني بكرة الساعة ٧ ونص") plus a
 * reference time and a timezone, and it returns ISO 8601 timestamps, the
 * matched span, and every assumption it had to make to get there.
 *
 * Zero dependencies. Standard JavaScript only. Runs in Node and in the browser.
 *
 * MIT.
 */

export const VERSION = '0.4.0';

/* ------------------------------------------------------------------ *
 * 1. Normalisation
 * ------------------------------------------------------------------ */

const CHAR_MAP = {
  'أ': 'ا', 'إ': 'ا', 'آ': 'ا', 'ٱ': 'ا', 'ٲ': 'ا', 'ٳ': 'ا',
  'ى': 'ي', 'ئ': 'ي', 'ؤ': 'و',
  'ة': 'ه', 'ۀ': 'ه',
};

const ARABIC_INDIC = '٠١٢٣٤٥٦٧٨٩';
const EXT_ARABIC_INDIC = '۰۱۲۳۴۵۶۷۸۹';

function isDropped(cp) {
  // harakat, hamza above/below as marks, superscript alef, tatweel
  return (cp >= 0x064b && cp <= 0x0655) || cp === 0x0670 || cp === 0x0640;
}

/**
 * Normalise Arabic text for matching while remembering where every
 * normalised character came from, so spans can be reported on the
 * original string.
 */
export function normalize(text) {
  const out = [];
  const map = [];
  for (let i = 0; i < text.length; i++) {
    const ch = text[i];
    const cp = ch.codePointAt(0);
    if (isDropped(cp)) continue;
    const ai = ARABIC_INDIC.indexOf(ch);
    if (ai !== -1) { out.push(String(ai)); map.push(i); continue; }
    const ei = EXT_ARABIC_INDIC.indexOf(ch);
    if (ei !== -1) { out.push(String(ei)); map.push(i); continue; }
    const mapped = CHAR_MAP[ch];
    out.push(mapped === undefined ? ch : mapped);
    map.push(i);
  }
  map.push(text.length);
  return { text: out.join(''), map };
}

// Arabic punctuation lives inside the 0600-06FF block, so it has to be taken
// out of words before they are scanned: a word followed by a comma must not
// become one token.
const AR_PUNCT = new Set(['\u060C', '\u061B', '\u061F', '\u066A', '\u066B', '\u066C', '\u066D', '\u06D4']);

// Egyptian speech glues prepositions onto the word: للخميس، بالليل، والنهاردة.
const PREFIXES = ['وال', 'فال', 'بال', 'كال', 'لل'];

function lookupWord(map, word) {
  if (word === undefined) return undefined;
  if (map[word] !== undefined) return map[word];
  for (const p of PREFIXES) {
    if (word.length > p.length + 1 && word.startsWith(p)) {
      const rest = word.slice(p.length);
      if (map[rest] !== undefined) return map[rest];
      if (map['ال' + rest] !== undefined) return map['ال' + rest];
    }
  }
  return undefined;
}

function tokenize(norm, map) {
  const tokens = [];
  const t = norm.text;
  let i = 0;
  while (i < t.length) {
    const ch = t[i];
    if (/\s/.test(ch)) { i++; continue; }
    const start = map[i];
    if (/[0-9]/.test(ch)) {
      let j = i;
      while (j < t.length && /[0-9]/.test(t[j])) j++;
      tokens.push({ type: 'num', text: t.slice(i, j), value: Number(t.slice(i, j)), start, end: map[j] });
      i = j;
      continue;
    }
    if (AR_PUNCT.has(ch)) {
      tokens.push({ type: 'punct', text: ch, start, end: map[i + 1] });
      i++;
      continue;
    }
    if (/[\u0600-\u06FFa-zA-Z]/.test(ch)) {
      let j = i;
      while (j < t.length && /[\u0600-\u06FFa-zA-Z]/.test(t[j]) && !AR_PUNCT.has(t[j])) j++;
      tokens.push({ type: 'word', text: t.slice(i, j), start, end: map[j] });
      i = j;
      continue;
    }
    // punctuation we care about: : / . -
    tokens.push({ type: 'punct', text: ch, start, end: map[i + 1] });
    i++;
  }
  return tokens;
}

/* ------------------------------------------------------------------ *
 * 2. Vocabulary
 * ------------------------------------------------------------------ */

const REL_DAY = {
  'النهارده': 0, 'اليوم': 0, 'دلوقتي': 0, 'الان': 0,
  'بكره': 1, 'غدا': 1,
  'امبارح': -1, 'امس': -1, 'امبارحه': -1,
};

const WEEKDAY = {
  'السبت': 6, 'سبت': 6,
  'الاحد': 0, 'الحد': 0, 'احد': 0,
  'الاتنين': 1, 'الاثنين': 1, 'اتنين': 1, 'اثنين': 1,
  'التلات': 2, 'التلاته': 2, 'الثلاثاء': 2, 'الثلاثا': 2, 'ثلاثاء': 2,
  'الاربع': 3, 'الاربعا': 3, 'الاربعاء': 3, 'اربع': 3,
  'الخميس': 4, 'خميس': 4,
  'الجمعه': 5, 'جمعه': 5,
};

const MONTH = {
  'يناير': 1, 'فبراير': 2, 'مارس': 3, 'ابريل': 4, 'مايو': 5, 'يونيو': 6,
  'يوليو': 7, 'اغسطس': 8, 'سبتمبر': 9, 'اكتوبر': 10, 'نوفمبر': 11, 'ديسمبر': 12,
  // Egyptian colloquial spellings seen in the wild
  'اغسطش': 8, 'اكتوبر': 10, 'نوفمبر': 11, 'ديسيمبر': 12,
};

const NUM_WORD = {
  'صفر': 0,
  'واحد': 1, 'وحده': 1, 'واحده': 1,
  'اتنين': 2, 'اثنين': 2, 'تنين': 2, 'اثنان': 2, 'اتنان': 2,
  'تلاته': 3, 'تلات': 3, 'ثلاثه': 3, 'ثلاث': 3,
  'اربعه': 4, 'اربع': 4, 'اربعة': 4,
  'خمسه': 5, 'خمس': 5,
  'سته': 6, 'ست': 6,
  'سبعه': 7, 'سبع': 7,
  'تمانيه': 8, 'تمان': 8, 'تمن': 8, 'ثمانيه': 8,
  'تسعه': 9, 'تسع': 9,
  'عشره': 10, 'عشر': 10,
  'حداشر': 11, 'احداشر': 11, 'احدعشر': 11,
  'اتناشر': 12, 'اثناشر': 12, 'اتنعشر': 12, 'اثناعشر': 12,
  'عشرين': 20, 'تلاتين': 30, 'ثلاثين': 30, 'اربعين': 40, 'خمسين': 50,
  'ستين': 60, 'سبعين': 70, 'تمانين': 80, 'ثمانين': 80, 'تسعين': 90,
  'ميه': 100, 'مايه': 100, 'مئه': 100, 'مئه': 100,
  'ميتين': 200, 'مئتين': 200,
  'تلاتميه': 300, 'ثلاثمئه': 300,
  'اربعميه': 400, 'اربعمئه': 400,
  'خمسميه': 500, 'خمسمئه': 500,
  'ستميه': 600, 'ستمئه': 600,
  'سبعميه': 700, 'سبعمئه': 700,
  'تمنميه': 800, 'تمنمئه': 800, 'ثمانمئه': 800,
  'تسعميه': 900, 'تسعمئه': 900,
  'الف': 1000, 'الفين': 2000,
  'مليون': 1000000, 'مليونين': 2000000,
};

const DURATION_UNIT = {
  'ثانيه': 1 / 60, 'ثواني': 1 / 60, 'ثانيتين': 2 / 60,
  'دقيقه': 1, 'دقايق': 1, 'دقيقتين': 2,
  'ساعه': 60, 'ساعات': 60, 'ساعتين': 120,
  'يوم': 1440, 'ايام': 1440, 'يومين': 2880,
  'اسبوع': 10080, 'اسابيع': 10080, 'اسبوعين': 20160,
  'شهر': 43200, 'شهور': 43200, 'شهرين': 86400,
  'سنه': 525600, 'سنين': 525600, 'سنتين': 1051200,
};

const CURRENCY = {
  'جنيه': 'EGP', 'جنية': 'EGP', 'جينه': 'EGP',
  'ريال': 'SAR', 'دولار': 'USD', 'درهم': 'AED', 'يورو': 'EUR',
};

// Part of day -> representative 24h hour, used only when the hour is
// ambiguous and the phrase names a part of day.
const PERIOD = {
  'الصبح': 'am',
  'الفجر': 'fajr',
  'الضهر': 'noon',
  'الظهر': 'noon',
  'العصر': 'asr',
  'المغرب': 'maghrib',
  'العشا': 'isha',
  'العشاء': 'isha',
  'الليل': 'pm',
  'بالليل': 'pm',
  // spelled without the article, and the MSA endings people type
  'ضهر': 'noon', 'ظهر': 'noon',
  'صباح': 'am', 'صباحا': 'am', 'الصباح': 'am',
  'مساء': 'pm', 'مساءا': 'pm', 'مسائا': 'pm', 'المسا': 'pm',
  'ظهرا': 'noon', 'عصرا': 'asr', 'مغربا': 'maghrib', 'فجرا': 'fajr',
  'ليلا': 'pm', 'بالعشا': 'pm',
  // "الليلة" is tonight, not today
  'الليله': 'pm',
};

// the hour a part of day stands for when no hour is given
const PERIOD_HOUR = { dawn: 5, am: 9, noon: 12, asr: 15, maghrib: 18, pm: 19, midnight: 0 };

// Prayer-relative phrases move through the year, so they are computed for a
// real place rather than answered with a fixed hour. One representative city
// per timezone in the picker; a timezone with no city here cannot answer them.
export const PLACES = {
  'Africa/Cairo': { name: 'الإسكندرية', lat: 31.2001, lon: 29.9187 },
  'Asia/Riyadh': { name: 'الرياض', lat: 24.7136, lon: 46.6753 },
  'Asia/Dubai': { name: 'دبي', lat: 25.2048, lon: 55.2708 },
  'Asia/Amman': { name: 'عمّان', lat: 31.9539, lon: 35.9106 },
  'Africa/Casablanca': { name: 'الدار البيضاء', lat: 33.5731, lon: -7.5898 },
  'Europe/London': { name: 'لندن', lat: 51.5074, lon: -0.1278 },
};

// period name -> which solar event answers it
const SOLAR_PERIODS = {
  fajr: 'fajr', noon: 'noon', asr: 'asr', maghrib: 'sunset', isha: 'isha',
};

const ANCHOR = { 'الشهر': 'month', 'الاسبوع': 'week', 'السنه': 'year', 'العام': 'year' };

const BARE_WEEKDAY = { 'حد': 0, 'تلات': 2, 'اربع': 3, 'خميس': 4, 'جمعه': 5, 'سبت': 6 };

// English is in the mix in real notes ("tomorrow at 7pm"), so the words that
// cannot collide with ordinary English get handled too.
const EN_REL_DAY = { today: 0, tomorrow: 1, yesterday: -1, tonight: 0 };
const EN_WEEKDAY = { sunday: 0, monday: 1, tuesday: 2, wednesday: 3, thursday: 4, friday: 5, saturday: 6 };
const EN_PERIOD = { morning: 'am', afternoon: 'asr', evening: 'pm', night: 'pm', noon: 'noon', midnight: 'midnight', dawn: 'dawn' };
const EN_UNIT = {
  minute: 1, minutes: 1, min: 1, mins: 1,
  hour: 60, hours: 60,
  day: 1440, days: 1440,
  week: 10080, weeks: 10080,
  month: 43200, months: 43200,
  year: 525600, years: 525600,
};

const VAGUE = {
  'حالا': 0, 'دلوقتي': 0, 'الان': 0,
};

// only temporal after "بعد": on its own "شوية" usually means "a bit", not a time
const VAGUE_AFTER = { 'شويه': 15, 'شوي': 15, 'قليل': 15, 'شويتين': 30, 'لحظه': 5, 'لحظة': 5 };

const FRACTION_WORDS = { 'نص': 0.5, 'نصف': 0.5, 'ربع': 0.25, 'تلت': 1 / 3, 'ثلث': 1 / 3 };

// the same words with the article, as they arrive after "و": "٧ والنص"
const FRACTION_ART = { 'النص': 0.5, 'النصف': 0.5, 'الربع': 0.25, 'التلت': 1 / 3, 'الثلث': 1 / 3 };

function fractionValue(word) {
  if (word === undefined) return undefined;
  if (FRACTION_WORDS[word] !== undefined) return FRACTION_WORDS[word];
  return FRACTION_ART[word];
}

/* ------------------------------------------------------------------ *
 * 3. Number parsing
 * ------------------------------------------------------------------ */

function numberWordValue(token) {
  if (!token || token.type !== 'word') return null;
  const t = token.text;
  if (NUM_WORD[t] !== undefined) return NUM_WORD[t];
  // "وعشرين", "وميه" - the conjunction glued onto the word
  if (t.length > 2 && t[0] === 'و' && NUM_WORD[t.slice(1)] !== undefined) return NUM_WORD[t.slice(1)];
  return null;
}

function isConjunction(token) {
  return token && token.type === 'word' && token.text === 'و';
}

/**
 * Read a number written as digits, as words, or as a mix ("٢٥", "مية وعشرين",
 * "تلاته الاف"). Returns {value, end} where end is the next token index.
 */
function readNumber(tokens, i) {
  let j = i;
  let total = 0;
  let current = 0;
  let saw = false;
  while (j < tokens.length) {
    const tok = tokens[j];
    let value = null;
    if (tok.type === 'num') {
      value = tok.value;
      j++;
    } else if (tok.type === 'word') {
      const v = numberWordValue(tok);
      if (v === null) break;
      value = v;
      j++;
    } else {
      break;
    }
    saw = true;
    if (value >= 1000) {
      total += (current === 0 ? 1 : current) * value;
      current = 0;
    } else {
      current += value;
    }
    // a conjunction between number words ("مية و عشرين")
    if (isConjunction(tokens[j]) && (tokens[j + 1] && (tokens[j + 1].type === 'num' || numberWordValue(tokens[j + 1]) !== null))) {
      j++;
    }
  }
  if (!saw) return null;
  return { value: total + current, end: j };
}

/* ------------------------------------------------------------------ *
 * 4. Time-of-day helpers
 * ------------------------------------------------------------------ */

const WEEKDAY_NAMES_EN = ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];
const MONTH_NAMES_EN = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];

/**
 * Solar events for one calendar date at one place, as epoch milliseconds.
 * Standard NOAA approximation: good to a minute or two, which is well inside
 * what a reminder needs.
 *
 * Angles: sunrise/sunset -0.833 (refraction and the sun's radius), fajr
 * -19.5 and isha -17.5 (the Egyptian General Authority convention), asr by
 * the shadow rule (shadow = object + the shadow at noon).
 */
export function solarEvents(y, m, d, lat, lon, method) {
  const opts = method || {};
  const fajrAngle = opts.fajrAngle === undefined ? -19.5 : -opts.fajrAngle;
  const ishaAngle = opts.ishaAngle === undefined ? -17.5 : -opts.ishaAngle;
  const ishaInterval = opts.ishaInterval === undefined ? null : opts.ishaInterval;
  const asrFactor = opts.asrFactor === undefined ? 1 : opts.asrFactor;
  const rad = Math.PI / 180;
  const jdNoon = Date.UTC(y, m - 1, d, 12, 0, 0) / 86400000 + 2440587.5;
  const n = jdNoon - 2451545 + 0.0008;
  const Jstar = n - lon / 360;
  const M = (357.5291 + 0.98560028 * Jstar) % 360;
  const C = 1.9148 * Math.sin(M * rad) + 0.02 * Math.sin(2 * M * rad) + 0.0003 * Math.sin(3 * M * rad);
  const lambda = (M + C + 180 + 102.9372) % 360;
  const Jtransit = 2451545 + Jstar + 0.0053 * Math.sin(M * rad) - 0.0069 * Math.sin(2 * lambda * rad);
  const decl = Math.asin(Math.sin(lambda * rad) * Math.sin(23.44 * rad));
  const declDeg = decl / rad;
  const toMs = (j) => Math.round((j - 2440587.5) * 86400000);
  const crossing = (altDeg) => {
    const cosH = (Math.sin(altDeg * rad) - Math.sin(lat * rad) * Math.sin(decl))
      / (Math.cos(lat * rad) * Math.cos(decl));
    if (!(cosH >= -1 && cosH <= 1)) return null; // the sun never gets there today
    const H = Math.acos(cosH) / rad;
    return { rise: toMs(Jtransit - H / 360), set: toMs(Jtransit + H / 360) };
  };
  const sun = crossing(-0.833);
  const fajr = crossing(fajrAngle);
  const isha = crossing(ishaAngle);
  const asrAlt = Math.atan(1 / (asrFactor + Math.tan(Math.abs(lat - declDeg) * rad))) / rad;
  const asr = crossing(asrAlt);
  const sunsetMs = sun ? sun.set : null;
  const ishaMs = ishaInterval !== null
    ? (sunsetMs === null ? null : sunsetMs + ishaInterval * 60000)
    : (isha ? isha.set : null);
  return {
    noon: toMs(Jtransit),
    sunrise: sun ? sun.rise : null,
    sunset: sunsetMs,
    fajr: fajr ? fajr.rise : null,
    isha: ishaMs,
    asr: asr ? asr.set : null,
  };
}

/**
 * The five prayers for a place, in one call. `place` is { lat, lon } and
 * `method` is { fajrAngle, ishaAngle | ishaInterval, asrFactor }; the defaults
 * are the Egyptian General Authority convention the parser already used.
 */
export function prayerTimes(date, place, method) {
  const t = solarEvents(date.y, date.m, date.d, place.lat, place.lon, method);
  return {
    fajr: t.fajr,
    sunrise: t.sunrise,
    dhuhr: t.noon,
    asr: t.asr,
    maghrib: t.sunset,
    isha: t.isha,
  };
}

function solarFor(date, timezone, period) {
  const place = PLACES[timezone];
  const event = SOLAR_PERIODS[period];
  if (!place || !event) return null;
  const times = solarEvents(date.y, date.m, date.d, place.lat, place.lon);
  const ms = times[event];
  if (ms === null || ms === undefined) return null;
  return { instant: new Date(ms), place, event };
}

function pad2(n) { return String(n).padStart(2, '0'); }

function dateOnly(y, m, d) { return { y, m, d }; }

function addDays(y, m, d, days) {
  const t = new Date(Date.UTC(y, m - 1, d));
  t.setUTCDate(t.getUTCDate() + days);
  return { y: t.getUTCFullYear(), m: t.getUTCMonth() + 1, d: t.getUTCDate() };
}

function lastDayOfMonth(y, m) {
  return new Date(Date.UTC(y, m, 0)).getUTCDate();
}

function weekdayOf(y, m, d) {
  return new Date(Date.UTC(y, m - 1, d)).getUTCDay();
}

function tzOffsetMinutes(instant, timeZone) {
  const dtf = new Intl.DateTimeFormat('en-US', {
    timeZone, hour12: false,
    year: 'numeric', month: '2-digit', day: '2-digit',
    hour: '2-digit', minute: '2-digit', second: '2-digit',
  });
  const parts = {};
  for (const p of dtf.formatToParts(instant)) parts[p.type] = p.value;
  const hour = Number(parts.hour) % 24;
  const asUTC = Date.UTC(Number(parts.year), Number(parts.month) - 1, Number(parts.day), hour, Number(parts.minute), Number(parts.second));
  return Math.round((asUTC - instant.getTime()) / 60000);
}

/** Local wall clock in `timeZone` -> absolute instant. */
export function zonedToInstant(y, m, d, H, M, timeZone) {
  const wall = Date.UTC(y, m - 1, d, H, M, 0);
  let guess = wall;
  for (let k = 0; k < 3; k++) {
    const off = tzOffsetMinutes(new Date(guess), timeZone);
    const next = wall - off * 60000;
    if (next === guess) break;
    guess = next;
  }
  return new Date(guess);
}

export function isoWithOffset(instant, timeZone) {
  const off = tzOffsetMinutes(instant, timeZone);
  const sign = off >= 0 ? '+' : '-';
  const abs = Math.abs(off);
  const local = new Date(instant.getTime() + off * 60000);
  const y = local.getUTCFullYear();
  const m = local.getUTCMonth() + 1;
  const d = local.getUTCDate();
  const H = local.getUTCHours();
  const M = local.getUTCMinutes();
  return {
    local: `${y}-${pad2(m)}-${pad2(d)}T${pad2(H)}:${pad2(M)}:00`,
    iso: `${y}-${pad2(m)}-${pad2(d)}T${pad2(H)}:${pad2(M)}:00${sign}${pad2(Math.floor(abs / 60))}:${pad2(abs % 60)}`,
    date: `${y}-${pad2(m)}-${pad2(d)}`,
    time: `${pad2(H)}:${pad2(M)}`,
    weekday: WEEKDAY_NAMES_EN[weekdayOf(y, m, d)],
    human: `${WEEKDAY_NAMES_EN[weekdayOf(y, m, d)]} ${d} ${MONTH_NAMES_EN[m - 1]} ${y}, ${pad2(H)}:${pad2(M)} (${timeZone})`,
    epochMs: instant.getTime(),
  };
}

function referenceInstant(now, timeZone) {
  if (now instanceof Date) return now;
  if (typeof now === 'string') return new Date(now);
  return new Date();
}

function referenceLocal(instant, timeZone) {
  const off = tzOffsetMinutes(instant, timeZone);
  const local = new Date(instant.getTime() + off * 60000);
  return {
    y: local.getUTCFullYear(), m: local.getUTCMonth() + 1, d: local.getUTCDate(),
    H: local.getUTCHours(), M: local.getUTCMinutes(),
  };
}

/* ------------------------------------------------------------------ *
 * 5. Atom extraction
 * ------------------------------------------------------------------ */

const PLURAL_UNITS = new Set(['ايام', 'ساعات', 'دقايق', 'شهور', 'اسابيع', 'سنين', 'ثواني']);

const DUAL_UNITS = { 'ساعتين': 120, 'يومين': 2880, 'اسبوعين': 20160, 'شهرين': 86400, 'سنتين': 1051200, 'دقيقتين': 2, 'ثانيتين': 2 / 60 };

function readTimeSpec(tokens, i) {
  // tokens[i] is the first token of the time spec
  let j = i;
  let hour = null;
  let minute = 0;
  let explicitMinute = false;
  const notes = [];

  const n = readNumber(tokens, j);
  if (!n) return null;
  hour = n.value;
  j = n.end;

  if (tokens[j] && tokens[j].type === 'punct' && tokens[j].text === ':' && tokens[j + 1] && tokens[j + 1].type === 'num') {
    minute = tokens[j + 1].value;
    j += 2;
    explicitMinute = true;
  } else {
    // "ونص" arrives as one word; "و نص" as two tokens
    const glued = tokens[j] && tokens[j].type === 'word' ? tokens[j].text : '';
    const gluedMap = { 'ونص': 0.5, 'ونصف': 0.5, 'والنص': 0.5, 'والنصف': 0.5, 'والربع': 0.25, 'وربع': 0.25, 'وتلت': 1 / 3, 'وثلث': 1 / 3 };
    if (gluedMap[glued] !== undefined) {
      minute = Math.round(gluedMap[glued] * 60);
      j++;
      explicitMinute = true;
    } else if (isConjunction(tokens[j])) {
      const nxt = tokens[j + 1];
      if (nxt && nxt.type === 'num') {
        minute = nxt.value;
        j += 2;
        explicitMinute = true;
      } else if (nxt && nxt.type === 'word' && fractionValue(nxt.text) !== undefined) {
        minute = Math.round(fractionValue(nxt.text) * 60);
        j += 2;
        explicitMinute = true;
      } else if (nxt && nxt.type === 'word' && numberWordValue(nxt) !== null) {
        minute = numberWordValue(nxt);
        j += 2;
        explicitMinute = true;
      }
    }
    // "إلا ربع" / "إلا تلت" / "إلا عشر"
    if (tokens[j] && tokens[j].type === 'word' && (tokens[j].text === 'الا' || tokens[j].text === 'الا')) {
      const nxt = tokens[j + 1];
      let sub = null;
      if (nxt && nxt.type === 'word' && fractionValue(nxt.text) !== undefined) sub = Math.round(fractionValue(nxt.text) * 60);
      else if (nxt && nxt.type === 'num') sub = nxt.value;
      else if (nxt && nxt.type === 'word' && numberWordValue(nxt) !== null) sub = numberWordValue(nxt);
      if (sub !== null) {
        minute = (60 - sub) % 60;
        hour = hour - (minute === 0 ? 0 : 1);
        if (hour < 0) hour += 24;
        j += 2;
        explicitMinute = true;
        notes.push('read as "' + sub + ' to the hour"');
      }
    }
  }

  if (hour === null || hour > 24 || minute > 59) return null;
  return { H: hour, M: minute, end: j, explicitMinute, notes };
}

/** Read "pm", "p.m.", "am", "a.m.", "م", "ص" after a clock time. */
function readMeridiem(tokens, j) {
  const t = tokens[j];
  if (!t || t.type !== 'word') return null;
  const w = t.text.toLowerCase();
  const dotted = (letter) => {
    if (tokens[j].text.toLowerCase() !== letter) return null;
    if (!(tokens[j + 1] && tokens[j + 1].type === 'punct' && tokens[j + 1].text === '.')) return null;
    if (!(tokens[j + 2] && tokens[j + 2].text.toLowerCase() === 'm')) return null;
    let end = j + 3;
    if (tokens[j + 3] && tokens[j + 3].type === 'punct' && tokens[j + 3].text === '.') end++;
    return end;
  };
  if (w === 'pm') return { period: 'pm', end: j + 1 };
  if (w === 'am') return { period: 'am', end: j + 1 };
  if (w === 'م') return { period: 'pm', end: j + 1 };
  if (w === 'ص') return { period: 'am', end: j + 1 };
  const p = dotted('p');
  if (p !== null) return { period: 'pm', end: p };
  const a = dotted('a');
  if (a !== null) return { period: 'am', end: a };
  return null;
}

function readPeriod(tokens, from, to) {
  // look at tokens [from, to) for a part-of-day word, allowing "نص الليل"
  for (let k = from; k < to; k++) {
    const t = tokens[k];
    if (!t || t.type !== 'word') continue;
    if (t.text === 'نص' && tokens[k + 1] && tokens[k + 1].text === 'الليل') return { period: 'midnight', start: k, end: k + 2 };
    const p = lookupWord(PERIOD, t.text);
    if (p !== undefined) return { period: p, start: k, end: k + 1 };
  }
  return null;
}

/* ------------------------------------------------------------------ *
 * 6. Extraction driver
 * ------------------------------------------------------------------ */

function extractAtoms(tokens) {
  const atoms = [];
  const used = new Array(tokens.length).fill(false);

  const push = (atom, from, to) => {
    for (let k = from; k < to; k++) used[k] = true;
    atoms.push(atom);
  };

  for (let i = 0; i < tokens.length; i++) {
    if (used[i]) continue;
    const tok = tokens[i];
    const next = tokens[i + 1];
    const third = tokens[i + 2];

    // --- "بعد بكرة" (the day after tomorrow) -------------------------
    if (tok.type === 'word' && tok.text === 'بعد' && next && next.type === 'word' && next.text === 'بكره') {
      push({ type: 'date', rel: 2, span: [tok.start, next.end], surface: null, note: 'day after tomorrow' }, i, i + 2);
      continue;
    }

    // --- part of day standing alone: "نص الليل", "بالليل" -------------
    if (tok.type === 'word' && tok.text === 'نص' && next && next.type === 'word' && next.text === 'الليل') {
      push({ type: 'time', H: 0, M: 0, period: 'midnight', span: [tok.start, next.end], explicitHour: true }, i, i + 2);
      continue;
    }

    // --- "الساعة X" --------------------------------------------------
    if (tok.type === 'word' && (tok.text === 'الساعه' || tok.text === 'الساعه' || tok.text === 'الساعة')) {
      const spec = readTimeSpec(tokens, i + 1);
      if (spec) {
        let end = spec.end;
        // the part of day normally follows the hour: "الساعة ٩ الصبح"
        const per = readPeriod(tokens, end, Math.min(tokens.length, end + 3));
        const perBefore = readPeriod(tokens, Math.max(0, i - 2), i);
        const mer = readMeridiem(tokens, end);
        const period = per ? per.period : (perBefore ? perBefore.period : (mer ? mer.period : null));
        if (per) end = Math.max(end, per.end);
        if (mer) end = Math.max(end, mer.end);
        const spanStart = perBefore ? tokens[perBefore.start].start : tok.start;
        push({
          type: 'time', H: spec.H, M: spec.M, period,
          explicitHour: true, explicitMinute: spec.explicitMinute,
          span: [spanStart, tokens[end - 1].end], notes: spec.notes,
        }, i, end);
        continue;
      }
    }

    // --- a bare part of day with a number after it: "الصبح الساعة ٧" ---
    if (tok.type === 'word' && lookupWord(PERIOD, tok.text) !== undefined) {
      // only when nothing else claimed it; handled as a period modifier later
      const spec = next && next.type === 'word' && (next.text === 'الساعه' || next.text === 'الساعه');
      if (spec) continue;
      const per = lookupWord(PERIOD, tok.text);
      if (per === 'midnight') {
        push({ type: 'time', H: 0, M: 0, period: 'midnight', span: [tok.start, tok.end] }, i, i + 1);
        continue;
      }
      push({ type: 'time', H: null, M: 0, period: per, bareAt: i, span: [tok.start, tok.end] }, i, i + 1);
      continue;
    }

    // --- clock with a colon: "٧:٣٠" ----------------------------------
    if (tok.type === 'num' && next && next.type === 'punct' && next.text === ':' && third && third.type === 'num') {
      // "٢٥:٩٠" is not a time: refuse it instead of inventing 02:30
      if (tok.value > 23 || third.value > 59) continue;
      let end = i + 3;
      const mer = readMeridiem(tokens, end);
      if (mer) end = mer.end;
      push({ type: 'time', H: tok.value, M: third.value, period: mer ? mer.period : null, explicitHour: true, explicitMinute: true, span: [tok.start, tokens[end - 1].end] }, i, end);
      continue;
    }

    // --- a bare hour straight before a part of day: "٩ بالليل", "٧ الصبح" ---
    // without this the number is dropped and the part of day falls back to
    // its default hour (19:00 for the evening), which is a wrong answer
    if (tok.type === 'num' && next && next.type === 'word' && lookupWord(PERIOD, next.text) !== undefined
        && lookupWord(PERIOD, next.text) !== 'midnight' && tok.value >= 1 && tok.value <= 12) {
      push({ type: 'time', H: tok.value, M: 0, period: lookupWord(PERIOD, next.text), explicitHour: true, explicitMinute: false, span: [tok.start, next.end] }, i, i + 2);
      continue;
    }

    // --- a bare hour with a fraction: "٧ وربع", "٧ إلا ربع" ------------
    if (tok.type === 'num' && next && next.type === 'word') {
      const glued = { 'وربع': 15, 'ونص': 30, 'وتلت': 20 };
      if (glued[next.text] !== undefined) {
        push({ type: 'time', H: tok.value, M: glued[next.text], explicitHour: true, explicitMinute: true, span: [tok.start, next.end] }, i, i + 2);
        continue;
      }
      if ((next.text === 'الا') && third && third.type === 'word' && fractionValue(third.text) !== undefined) {
        const sub = Math.round(fractionValue(third.text) * 60);
        let H = tok.value - 1;
        if (H < 0) H += 24;
        push({ type: 'time', H, M: (60 - sub) % 60, explicitHour: true, explicitMinute: true, span: [tok.start, third.end] }, i, i + 3);
        continue;
      }
      // "١٢ إلا خمسة" is 11:55
      if ((next.text === 'الا') && third && third.type === 'word' && numberWordValue(third) !== null) {
        const sub = numberWordValue(third);
        let H = tok.value - 1;
        if (H < 0) H += 24;
        push({ type: 'time', H, M: (60 - sub) % 60, explicitHour: true, explicitMinute: true, span: [tok.start, third.end], notes: ['read as "' + sub + ' to the hour"'] }, i, i + 3);
        continue;
      }
    }

    // --- numeric date: "٢٥/١٢" or "٢٥-١٢-٢٠٢٦" ------------------------
    if (tok.type === 'num' && next && next.type === 'punct' && (next.text === '/' || next.text === '-') && third && third.type === 'num') {
      const fourth = tokens[i + 3];
      const fifth = tokens[i + 4];
      const dayOk = tok.value >= 1 && tok.value <= 31;
      const monthOk = third.value >= 1 && third.value <= 12;
      if (!dayOk || !monthOk) continue;
      if (fourth && fourth.type === 'punct' && (fourth.text === '/' || fourth.text === '-') && fifth && fifth.type === 'num') {
        if (fifth.value < 1900 || fifth.value > 2200) continue;
        push({ type: 'date', d: tok.value, m: third.value, y: fifth.value, span: [tok.start, fifth.end] }, i, i + 5);
        continue;
      }
      push({ type: 'date', d: tok.value, m: third.value, span: [tok.start, third.end] }, i, i + 3);
      continue;
    }

    // --- relative day: "بكرة", "النهاردة", "امبارح" -------------------
    if (tok.type === 'word' && lookupWord(REL_DAY, tok.text) !== undefined) {
      push({ type: 'date', rel: lookupWord(REL_DAY, tok.text), span: [tok.start, tok.end] }, i, i + 1);
      continue;
    }

    // --- a day of the month on its own: "يوم ٢٨" ----------------------
    if (tok.type === 'word' && tok.text === 'يوم' && next && next.type === 'num' && next.value >= 1 && next.value <= 31) {
      const after = tokens[i + 2];
      const isSlashDate = after && after.type === 'punct' && (after.text === '/' || after.text === '-');
      const isMonthName = after && after.type === 'word' && MONTH[after.text] !== undefined;
      if (!isSlashDate && !isMonthName) {
        // "يوم ٥ من الشهر الجاي" / "يوم ٣٠ الشهر الجاي"
        let k = i + 2;
        if (tokens[k] && tokens[k].type === 'word' && tokens[k].text === 'من') k++;
        if (tokens[k] && tokens[k].type === 'word' && lookupWord(ANCHOR, tokens[k].text) === 'month') {
          const q = tokens[k + 1];
          const forward = q && q.type === 'word' && ['الجاي', 'الجايه', 'القادم', 'القادمه'].includes(q.text);
          const back = q && q.type === 'word' && q.text === 'اللي' && tokens[k + 2] && ['فات', 'فاتت'].includes(tokens[k + 2].text);
          if (forward || back) {
            const end = back ? k + 3 : k + 2;
            push({ type: 'date', monthRel: forward ? 1 : -1, day: next.value, span: [tok.start, tokens[end - 1].end] }, i, end);
            continue;
          }
        }
        push({ type: 'date', dom: next.value, span: [tok.start, next.end] }, i, i + 2);
        continue;
      }
    }

    // --- weekday: "يوم التلات", "الجمعة الجاي" -----------------------
    if (tok.type === 'word' && (lookupWord(WEEKDAY, tok.text) !== undefined || (tok.text === 'يوم' && next && next.type === 'word' && lookupWord(WEEKDAY, next.text) !== undefined))) {
      const wdTok = tok.text === 'يوم' ? next : tok;
      let end = tok.text === 'يوم' ? i + 2 : i + 1;
      let qualifier = null;
      const q = tokens[end];
      if (q && q.type === 'word' && ['الجاي', 'الجايه', 'القادم', 'القادمه', 'اللي'].includes(q.text)) {
        qualifier = q.text === 'اللي' ? null : q.text;
        end++;
        if (q.text === 'اللي' && tokens[end] && ['جاي', 'جايه', 'القادم', 'القادمه'].includes(tokens[end].text)) { qualifier = 'الجاي'; end++; }
        else if (q.text === 'اللي' && tokens[end] && ['فات', 'فاتت'].includes(tokens[end].text)) { qualifier = 'الفات'; end++; }
      }
      const prev = tokens[i - 1];
      if (prev && prev.type === 'word' && ['الجاي', 'الجايه'].includes(prev.text)) qualifier = prev.text;
      push({ type: 'date', weekday: lookupWord(WEEKDAY, wdTok.text), qualifier, span: [tok.start, tokens[end - 1].end] }, i, end);
      continue;
    }

    // --- month / week / year relatives -------------------------------
    if (tok.type === 'word' && lookupWord(ANCHOR, tok.text) !== undefined) {
      const anchor = lookupWord(ANCHOR, tok.text);
      const q = next;
      if (q && q.type === 'word') {
        if (['الجاي', 'الجايه', 'القادم', 'القادمه'].includes(q.text)) {
          let end = i + 2;
          let day = null;
          if (tokens[end] && tokens[end].type === 'word' && tokens[end].text === 'يوم' && tokens[end + 1] && tokens[end + 1].type === 'num') {
            day = tokens[end + 1].value;
            end += 2;
          }
          push({ type: 'date', monthRel: anchor === 'month' ? 1 : 0, weekRel: anchor === 'week' ? 1 : 0, yearRel: anchor === 'year' ? 1 : 0, day, span: [tok.start, tokens[end - 1].end] }, i, end);
          continue;
        }
        if (q.text === 'اللي' && tokens[i + 2] && ['جاي', 'جايه', 'فات', 'فاتت'].includes(tokens[i + 2].text)) {
          const forward = ['جاي', 'جايه'].includes(tokens[i + 2].text) ? 1 : -1;
          let end = i + 3;
          let day = null;
          if (tokens[end] && tokens[end].type === 'word' && tokens[end].text === 'يوم' && tokens[end + 1] && tokens[end + 1].type === 'num') {
            day = tokens[end + 1].value;
            end += 2;
          }
          push({ type: 'date', monthRel: anchor === 'month' ? forward : 0, weekRel: anchor === 'week' ? forward : 0, yearRel: anchor === 'year' ? forward : 0, day, span: [tok.start, tokens[end - 1].end] }, i, end);
          continue;
        }
      }
    }

    if (tok.type === 'word' && ['اول', 'اخر', 'آخر', 'نص'].includes(tok.text) && next && next.type === 'word' && next.text === 'الشهر') {
      let end = i + 2;
      let rel = 0;
      const q = tokens[end];
      if (q && q.type === 'word' && ['الجاي', 'الجايه', 'القادم', 'القادمه'].includes(q.text)) { rel = 1; end++; }
      else if (q && q.type === 'word' && q.text === 'اللي' && tokens[end + 1] && ['جاي', 'جايه'].includes(tokens[end + 1].text)) { rel = 1; end += 2; }
      else if (q && q.type === 'word' && q.text === 'اللي' && tokens[end + 1] && ['فات', 'فاتت'].includes(tokens[end + 1].text)) { rel = -1; end += 2; }
      push({ type: 'date', monthAnchor: tok.text, monthAnchorRel: rel, span: [tok.start, tokens[end - 1].end] }, i, end);
      continue;
    }

    // --- day number + month name: "٢٥ ديسمبر" ------------------------
    if (tok.type === 'num' && next && next.type === 'word' && MONTH[next.text] !== undefined) {
      const yTok = tokens[i + 2];
      const hasYear = yTok && yTok.type === 'num' && yTok.value > 1000;
      push({ type: 'date', d: tok.value, m: MONTH[next.text], y: hasYear ? yTok.value : null, span: [tok.start, hasYear ? yTok.end : next.end] }, i, hasYear ? i + 3 : i + 2);
      continue;
    }

    // --- "بعد المغرب", "قبل المغرب" -----------------------------------
    if (tok.type === 'word' && (tok.text === 'بعد' || tok.text === 'قبل') && next && next.type === 'word' && lookupWord(PERIOD, next.text) !== undefined) {
      const per = lookupWord(PERIOD, next.text);
      const before = tok.text === 'قبل';
      push({
        type: 'time', H: null, M: 0, period: per, relative: before ? 'before' : 'after',
        span: [tok.start, next.end],
      }, i, i + 2);
      continue;
    }

    // --- duration: "بعد ٣ أيام", "خلال ساعتين", "بعد نص ساعة" --------
    if (tok.type === 'word' && ['بعد', 'خلال', 'في', 'لمده', 'مده', 'كمان'].includes(tok.text)) {
      // "في يوم ٥" names a day of the month, not a one-day duration
      const dayOfMonthFollows = next && next.type === 'word' && next.text === 'يوم' && tokens[i + 2] && tokens[i + 2].type === 'num';
      const dur = dayOfMonthFollows ? null : readDuration(tokens, i + 1);
      if (dur) {
        let end = dur.end;
        // "من النهاردة" / "من دلوقتي" only repeats the reference time
        if (tokens[end] && tokens[end].type === 'word' && tokens[end].text === 'من' && tokens[end + 1] && lookupWord(REL_DAY, tokens[end + 1].text) === 0) end += 2;
        push({ type: 'duration', minutes: dur.minutes, fromRef: true, span: [tok.start, tokens[end - 1].end], surfaceUnit: dur.unit }, i, end);
        continue;
      }
    }

    // --- bare duration: "ساعتين", "نص ساعة", "٣٠ دقيقة" ----------------
    const BARE_TIME_UNIT = new Set(['ثانيه', 'دقيقه', 'ساعه', 'ثواني', 'دقايق', 'ساعات']);
    if ((tok.type === 'word' && (BARE_TIME_UNIT.has(tok.text) || DUAL_UNITS[tok.text] !== undefined || FRACTION_WORDS[tok.text] !== undefined))
        || (tok.type === 'num' && next && next.type === 'word' && DURATION_UNIT[next.text] !== undefined)
        || (tok.type === 'word' && numberWordValue(tok) !== null && next && next.type === 'word' && DURATION_UNIT[next.text] !== undefined)
        || (tok.type === 'word' && readFraction(tokens, i) !== null)) {
      const dur = readDuration(tokens, i);
      if (dur) {
        let end = dur.end;
        let fromRef = false;
        // "يومين من دلوقتي" counts from now, and "دلوقتي" must not come
        // back as a second answer
        if (tokens[end] && tokens[end].type === 'word' && tokens[end].text === 'من' && tokens[end + 1] && lookupWord(REL_DAY, tokens[end + 1].text) === 0) { end += 2; fromRef = true; }
        push({ type: 'duration', minutes: dur.minutes, fromRef, span: [tok.start, tokens[end - 1].end], surfaceUnit: dur.unit }, i, end);
        continue;
      }
    }

    // --- recurrence: "كل يوم", "كل تلات" ----------------------------
    if (tok.type === 'word' && tok.text === 'كل' && next && next.type === 'word') {
      const map = { 'يوم': 'daily', 'اسبوع': 'weekly', 'شهر': 'monthly', 'سنه': 'yearly', 'ساعه': 'hourly' };
      if (map[next.text]) {
        let end = i + 2;
        let dayOfMonth = null;
        if (tokens[end] && tokens[end].type === 'word' && tokens[end].text === 'يوم' && tokens[end + 1] && tokens[end + 1].type === 'num') {
          dayOfMonth = tokens[end + 1].value;
          end += 2;
        }
        push({ type: 'recurrence', freq: map[next.text], dayOfMonth, span: [tok.start, tokens[end - 1].end] }, i, end);
        continue;
      }
      if (WEEKDAY[next.text] !== undefined || BARE_WEEKDAY[next.text] !== undefined) {
        const wd = WEEKDAY[next.text] !== undefined ? WEEKDAY[next.text] : BARE_WEEKDAY[next.text];
        push({ type: 'recurrence', freq: 'weekly', weekday: wd, span: [tok.start, next.end] }, i, i + 2);
        continue;
      }
    }

    // --- English relatives: "day after tomorrow", "tomorrow", "tonight" --
    if (tok.type === 'word') {
      const w = tok.text.toLowerCase();
      if (w === 'day' && next && next.text.toLowerCase() === 'after' && third && third.text.toLowerCase() === 'tomorrow') {
        push({ type: 'date', rel: 2, span: [tok.start, third.end] }, i, i + 3);
        continue;
      }
      if (w === 'next' && next && next.type === 'word' && ['week', 'month', 'year'].includes(next.text.toLowerCase())) {
        const u = next.text.toLowerCase();
        push({ type: 'date', weekRel: u === 'week' ? 1 : 0, monthRel: u === 'month' ? 1 : 0, yearRel: u === 'year' ? 1 : 0, span: [tok.start, next.end] }, i, i + 2);
        continue;
      }
      if (w === 'in' && next && next.type === 'num' && third && third.type === 'word' && EN_UNIT[third.text.toLowerCase()] !== undefined) {
        const minutes = next.value * EN_UNIT[third.text.toLowerCase()];
        push({ type: 'duration', minutes, fromRef: true, span: [tok.start, third.end] }, i, i + 3);
        continue;
      }
      if (w === 'at' && next && next.type === 'num') {
        let end = i + 2;
        let M = 0;
        if (tokens[end] && tokens[end].type === 'punct' && tokens[end].text === ':' && tokens[end + 1] && tokens[end + 1].type === 'num') {
          M = tokens[end + 1].value;
          end += 2;
        }
        const mer = readMeridiem(tokens, end);
        if (mer) end = mer.end;
        push({ type: 'time', H: next.value, M, period: mer ? mer.period : null, explicitHour: true, explicitMinute: M > 0, span: [tok.start, tokens[end - 1].end] }, i, end);
        continue;
      }
      if (EN_REL_DAY[w] !== undefined) {
        if (w === 'tonight') {
          push({ type: 'time', H: null, M: 0, period: 'pm', span: [tok.start, tok.end] }, i, i + 1);
          continue;
        }
        push({ type: 'date', rel: EN_REL_DAY[w], span: [tok.start, tok.end] }, i, i + 1);
        continue;
      }
      if (EN_WEEKDAY[w] !== undefined) {
        push({ type: 'date', weekday: EN_WEEKDAY[w], span: [tok.start, tok.end] }, i, i + 1);
        continue;
      }
      if (EN_PERIOD[w] !== undefined) {
        push({ type: 'time', H: null, M: 0, period: EN_PERIOD[w], span: [tok.start, tok.end] }, i, i + 1);
        continue;
      }
    }

    // --- money: "مية وعشرين جنيه" -----------------------------------
    if (tok.type === 'word' && CURRENCY[tok.text] !== undefined) {
      const back = readNumberBackwards(tokens, i - 1);
      if (back) {
        push({ type: 'amount', value: back.value, currency: CURRENCY[tok.text], span: [tokens[back.start].start, tok.end] }, back.start, i + 1);
        continue;
      }
    }

    // --- vague: "حالا", "بعد شوية" -----------------------------------
    if (tok.type === 'word' && VAGUE[tok.text] !== undefined) {
      push({ type: 'vague', minutes: VAGUE[tok.text], span: [tok.start, tok.end] }, i, i + 1);
      continue;
    }
    if (tok.type === 'word' && tok.text === 'بعد' && next && next.type === 'word' && VAGUE_AFTER[next.text] !== undefined) {
      push({ type: 'vague', minutes: VAGUE_AFTER[next.text], span: [tok.start, next.end] }, i, i + 2);
      continue;
    }
  }

  // "ف العصر المملوكي" is an era, not an afternoon: a part of day that is
  // followed by more of the same noun phrase is dropped, unless the word after
  // it is only a modifier
  const MODIFIERS = new Set(['بدري', 'بالظبط', 'بالضبط', 'كده', 'خالص', 'بشويه', 'بشوي', 'تقريبا', 'يعني']);
  const kept = [];
  for (let k = 0; k < atoms.length; k++) {
    const a = atoms[k];
    if (a.bareAt !== undefined) {
      const nx = tokens[a.bareAt + 1];
      const nextAtom = atoms[k + 1];
      const mergesForward = nextAtom && nextAtom.span[0] - a.span[1] <= 3 && (nextAtom.type === 'time' || nextAtom.type === 'date');
      const prevAtom = atoms[k - 1];
      const mergesBack = prevAtom && a.span[0] - prevAtom.span[1] <= 3 && (prevAtom.type === 'date' || prevAtom.type === 'time');
      // Only the "ف العصر المملوكي" shape is an era. A part of day followed by
      // an ordinary word is still a part of day: "الصبح قبل ما أنزل الشغل".
      const ownToken = tokens[a.bareAt];
      const inPhrase = ownToken && /^ف/.test(ownToken.text);
      const prevToken = tokens[a.bareAt - 1];
      const afterFa = prevToken && (prevToken.text === 'ف' || prevToken.text === 'في');
      if ((inPhrase || afterFa) && nx && nx.type === 'word' && !MODIFIERS.has(nx.text) && !mergesForward && !mergesBack) continue;
    }
    kept.push(a);
  }

  kept.sort((a, b) => a.span[0] - b.span[0]);
  return kept;
}

function readNumberBackwards(tokens, i) {
  // walk back over number words/digits to catch "مية وعشرين جنيه"
  let j = i;
  while (j >= 0) {
    const t = tokens[j];
    if (!t) break;
    if (t.type === 'num' || (t.type === 'word' && numberWordValue(t) !== null)) { j--; continue; }
    if (t.type === 'word' && t.text === 'و') { j--; continue; }
    break;
  }
  const start = j + 1;
  if (start > i) return null;
  const n = readNumber(tokens, start);
  if (!n || n.end !== i + 1) return null;
  return { value: n.value, start };
}

function readFraction(tokens, i) {
  const t = tokens[i];
  if (!t || t.type !== 'word') return null;
  const f = fractionValue(t.text);
  if (f !== undefined) return { value: f, end: i + 1 };
  // "تلات ارباع ساعة" is three quarters of an hour
  if ((t.text === 'تلات' || t.text === 'تلاته') && tokens[i + 1] && tokens[i + 1].type === 'word'
      && (tokens[i + 1].text === 'ارباع' || tokens[i + 1].text === 'أرباع')) {
    return { value: 0.75, end: i + 2 };
  }
  return null;
}

function readDuration(tokens, i) {
  let j = i;
  // a dual unit carries its own number: "ساعتين" = two hours
  if (tokens[j] && tokens[j].type === 'word' && DUAL_UNITS[tokens[j].text] !== undefined) {
    const unitTok = tokens[j];
    j++;
    let minutes = DUAL_UNITS[unitTok.text];
    const w = tokens[j];
    const halfUnit = minutes / 4; // half of one unit: "ساعتين ونص" is 2.5 hours, not 3
    const oneUnit = minutes / 2;
    if (w && w.type === 'word' && ['ونص', 'ونصف'].includes(w.text)) { minutes += halfUnit; j++; }
    else if (isConjunction(w) && tokens[j + 1] && tokens[j + 1].text === 'نص') { minutes += halfUnit; j += 2; }
    else if (w && w.type === 'word' && w.text === 'الا' && tokens[j + 1] && tokens[j + 1].type === 'word') {
      const f = fractionValue(tokens[j + 1].text);
      const n = numberWordValue(tokens[j + 1]);
      if (f !== undefined) { minutes -= oneUnit * f; j += 2; }
      else if (n !== null) { minutes -= n; j += 2; }
    }
    return { minutes: Math.round(minutes), end: j, unit: unitTok.text };
  }
  // fraction first: "نص ساعة", "ربع ساعة", "تلت ساعة"
  let value = null;
  let fracTok = null;
  const frac = readFraction(tokens, j);
  if (frac) {
    fracTok = tokens[j].text;
    value = frac.value;
    j = frac.end;
  } else {
    const n = readNumber(tokens, j);
    if (n) { value = n.value; j = n.end; }
    else if (tokens[j] && tokens[j].type === 'word' && DURATION_UNIT[tokens[j].text] !== undefined) value = 1;
  }
  if (value === null) return null;
  const unitTok = tokens[j];
  if (!unitTok || unitTok.type !== 'word') return null;
  // "تلات ارباع الساعة": the unit can carry the article
  const unitMinutes = DURATION_UNIT[unitTok.text] !== undefined
    ? DURATION_UNIT[unitTok.text]
    : DURATION_UNIT[String(unitTok.text).replace(/^ال/, '')];
  if (unitMinutes === undefined) return null;
  j++;
  // dual forms already carry the "2": "ساعتين" = 120, so only multiply when
  // the unit is a plain unit
  const dual = DUAL_UNITS[unitTok.text] !== undefined || DUAL_UNITS[String(unitTok.text).replace(/^ال/, '')] !== undefined;
  // "تلت أيام" is three days, not a third of a day: a fraction needs a
  // singular unit to mean a fraction
  if (PLURAL_UNITS.has(unitTok.text) && (fracTok === 'تلت' || fracTok === 'ثلث')) value = 3;
  let minutes = dual ? unitMinutes : value * unitMinutes;
  if (dual && value !== 1) minutes = value * unitMinutes;
  // "ساعة ونص"
  const w = tokens[j];
  if (w && w.type === 'word' && ['ونص', 'ونصف'].includes(w.text)) { minutes += unitMinutes * 0.5; j++; }
  else if (isConjunction(w) && tokens[j + 1] && tokens[j + 1].text === 'نص') { minutes += unitMinutes * 0.5; j += 2; }
  // "بعد ساعتين إلا ربع" / "ساعة إلا خمسة": take time off the unit
  else if (w && w.type === 'word' && w.text === 'الا' && tokens[j + 1] && tokens[j + 1].type === 'word') {
    const f = fractionValue(tokens[j + 1].text);
    const n = numberWordValue(tokens[j + 1]);
    if (f !== undefined) { minutes -= unitMinutes * f; j += 2; }
    else if (n !== null) { minutes -= n; j += 2; }
  }
  return { minutes: Math.round(minutes), end: j, unit: unitTok.text };
}

/* ------------------------------------------------------------------ *
 * 7. Resolution
 * ------------------------------------------------------------------ */

function validYmd(y, m, d) {
  if (!(y >= 1900 && y <= 2200)) return false;
  if (!(m >= 1 && m <= 12)) return false;
  if (!(d >= 1 && d <= lastDayOfMonth(y, m))) return false;
  return true;
}

function resolveDate(atom, ref, notes) {
  if (atom.y && atom.m && atom.d) return validYmd(atom.y, atom.m, atom.d) ? dateOnly(atom.y, atom.m, atom.d) : null;
  if (atom.d && atom.m) {
    let y = atom.y;
    if (!y) {
      y = ref.y;
      const candidate = Date.UTC(y, atom.m - 1, atom.d);
      if (candidate < Date.UTC(ref.y, ref.m - 1, ref.d)) y += 1;
      notes.push('no year given: assumed ' + y + ' (next time that date comes round)');
    }
    // 30 February and 31 April do not exist: no answer is better than a wrong one
    return validYmd(y, atom.m, atom.d) ? dateOnly(y, atom.m, atom.d) : null;
  }
  if (atom.dom) {
    let y = ref.y;
    let m = ref.m;
    if (atom.dom < ref.d) {
      m += 1;
      if (m > 12) { m = 1; y += 1; }
      notes.push('no month given: took the next ' + atom.dom + ' (next month)');
    } else {
      notes.push('no month given: took the next ' + atom.dom + ' (this month)');
    }
    const dd = Math.min(atom.dom, lastDayOfMonth(y, m));
    return dateOnly(y, m, dd);
  }
  if (atom.rel !== undefined) {
    const d = addDays(ref.y, ref.m, ref.d, atom.rel);
    if (atom.rel === 0) notes.push('"today" resolved against the reference date');
    return d;
  }
  if (atom.weekday !== undefined) {
    const todayWd = weekdayOf(ref.y, ref.m, ref.d);
    let delta = (atom.weekday - todayWd + 7) % 7;
    if (atom.qualifier === 'الفات') {
      // "الخميس اللي فات" is the Thursday that has already gone
      delta = -(((todayWd - atom.weekday + 7) % 7) || 7);
      notes.push('"last ' + WEEKDAY_NAMES_EN[atom.weekday] + '" taken as the previous one');
      return addDays(ref.y, ref.m, ref.d, delta);
    }
    if (atom.weekNote) {
      // "الأسبوع الجاي يوم الحد" is that weekday in next week, and the week
      // starts on Saturday: find this week's Saturday, then the weekday after
      // the next one.
      const WEEK_START = 6; // Saturday
      const intoThisWeek = (todayWd - WEEK_START + 7) % 7;
      delta = (7 - intoThisWeek) + ((atom.weekday - WEEK_START + 7) % 7);
      notes.push('"next week" with a weekday: took ' + WEEKDAY_NAMES_EN[atom.weekday] + ' of next week');
      return addDays(ref.y, ref.m, ref.d, delta);
    }
    const forward = atom.qualifier && ['الجاي', 'الجايه', 'القادم', 'القادمه'].includes(atom.qualifier);
    if (forward && delta === 0) delta = 7;
    if (delta === 0) notes.push('the weekday is today: used today');
    else notes.push('the weekday resolved to the next ' + WEEKDAY_NAMES_EN[atom.weekday]);
    return addDays(ref.y, ref.m, ref.d, delta);
  }
  if (atom.weekRel) {
    notes.push(atom.weekRel < 0
      ? '"last week" taken as the same weekday last week'
      : '"next week" taken as the same weekday next week');
    return addDays(ref.y, ref.m, ref.d, 7 * atom.weekRel);
  }
  if (atom.monthRel) {
    let m = ref.m + atom.monthRel;
    let y = ref.y;
    while (m > 12) { m -= 12; y += 1; }
    while (m < 1) { m += 12; y -= 1; }
    const d = atom.day ? Math.min(atom.day, lastDayOfMonth(y, m)) : Math.min(ref.d, lastDayOfMonth(y, m));
    const back = atom.monthRel < 0;
    notes.push(atom.day
      ? (back ? '"last month" with a stated day' : '"next month" with a stated day')
      : (back ? '"last month" taken as the same day last month' : '"next month" taken as the same day next month'));
    return dateOnly(y, m, d);
  }
  if (atom.yearRel) {
    notes.push(atom.yearRel < 0
      ? '"last year" taken as the same date last year'
      : '"next year" taken as the same date next year');
    return dateOnly(ref.y + atom.yearRel, ref.m, ref.d);
  }
  if (atom.monthAnchor) {
    const rel = atom.monthAnchorRel || 0;
    const shift = (k) => {
      let m = ref.m + k; let y = ref.y;
      while (m > 12) { m -= 12; y += 1; }
      while (m < 1) { m += 12; y -= 1; }
      return { y, m };
    };
    const when = rel === 0 ? (atom.monthAnchor === 'اول' ? 1 : 0) : rel;
    const target = shift(when);
    if (atom.monthAnchor === 'اول') {
      notes.push(rel < 0 ? '"start of month" taken as the 1st of last month'
        : '"start of month" taken as the 1st of the coming month');
      return dateOnly(target.y, target.m, 1);
    }
    if (atom.monthAnchor === 'نص') {
      notes.push('"middle of the month" taken as the 15th');
      return dateOnly(target.y, target.m, 15);
    }
    notes.push(rel > 0 ? '"end of month" taken as the last day of the coming month'
      : rel < 0 ? '"end of month" taken as the last day of last month'
        : '"end of month" taken as the last day of this month');
    return dateOnly(target.y, target.m, lastDayOfMonth(target.y, target.m));
  }
  return null;
}

function applyPeriod(H, M, period, notes) {
  if (period === 'am') {
    if (H === 12) { notes.push('12 in the morning read as 00:00'); return 0; }
    return H;
  }
  if (period === 'noon') {
    // "١١ الضهر" is 11 in the morning; "١ الضهر" and "٤ الضهر" are the afternoon
    if (H === 12) return 12;
    if (H >= 1 && H <= 6) return H + 12;
    return H;
  }
  if (period === 'pm') {
    if (H === 12) { notes.push('12 with a night word read as midnight'); return 0; }
    if (H < 12) return H + 12;
    return H;
  }
  if (period === 'asr' || period === 'maghrib') {
    if (H < 12) return H + 12;
    return H;
  }
  if (period === 'midnight') {
    if (H === 12 || H === 0) return 0;
    if (H < 12) return H + 12;
    return H;
  }
  return H;
}

// A short, stable code for each kind of guess, so a UI can say it in the
// reader's own language instead of showing the English sentence.
const ASSUMPTION_CODES = [
  [/^hour \d+ could be morning or evening: took the next one/, 'hour-ambiguous-next'],
  [/^hour \d+ could be morning or evening: assumed morning/, 'hour-ambiguous-morning'],
  [/^hour \d+ could be morning or evening: a meeting reads as evening/, 'hour-ambiguous-evening'],
  [/^hour \d+ could be morning or evening: a work or morning word/, 'hour-ambiguous-morning-word'],
  [/^before you sleep/, 'soft-before-sleep'],
  [/^after you wake/, 'soft-after-wake'],
  [/^early morning/, 'soft-early-morning'],
  [/^both readings have already passed/, 'hour-ambiguous-past'],
  [/^that time has already passed today$/, 'time-passed-today'],
  [/^that time already passed today: took tomorrow/, 'time-passed-tomorrow'],
  [/^that time has already passed today/, 'time-passed-today'],
  [/^part of day without an hour/, 'part-of-day-default'],
  [/^"today" resolved against the reference date/, 'date-today'],
  [/^the weekday resolved to the next/, 'date-weekday-next'],
  [/^the weekday is today/, 'date-weekday-today'],
  [/^no year given/, 'date-year-assumed'],
  [/^no month given/, 'date-dom-assumed'],
  [/^"next week" with a weekday/, 'date-week-with-weekday'],
  [/^counted as calendar/, 'duration-calendar'],
  [/computed for .* on that date/, 'prayer-computed'],
  [/^"next month"/, 'date-next-month'],
  [/^"last month"/, 'date-last-month'],
  [/^"next week"/, 'date-next-week'],
  [/^"last week"/, 'date-last-week'],
  [/^"next year"/, 'date-next-year'],
  [/^"last year"/, 'date-last-year'],
  [/^"last [A-Z]/, 'date-weekday-last'],
  [/^before "/, 'period-before'],
  [/^after "/, 'period-after'],
  [/^counted from (?!the reference time)/, 'duration-from-date'],
  [/^"end of month"/, 'date-end-of-month'],
  [/^"start of month"/, 'date-start-of-month'],
  [/^"middle of the month"/, 'date-mid-month'],
  [/^counted from the reference time/, 'duration-from-now'],
  [/^vague interval/, 'vague-interval'],
  [/^"now" resolved/, 'vague-now'],
  [/^12 with a night word/, 'midnight'],
  [/^12 in the morning/, 'midnight'],
  [/^read as "/, 'clock-to-the-hour'],
];

function codeFor(text) {
  for (const [pattern, code] of ASSUMPTION_CODES) if (pattern.test(text)) return code;
  return 'other';
}

function buildMatch(atom, resolved, assumptions, confidence, text) {
  const surface = text.slice(atom.span[0], atom.span[1]);
  return {
    surface,
    span: [atom.span[0], atom.span[1]],
    kind: atom.kindOut,
    resolved,
    certainty: assumptions.length ? 'assumed' : 'exact',
    assumptions,
    assumptionCodes: assumptions.map(codeFor),
    confidence: Math.max(0.4, Math.round((confidence - 0.12 * assumptions.length) * 100) / 100),
  };
}

/* ------------------------------------------------------------------ *
 * 8. Clock resolution
 * ------------------------------------------------------------------ */

/**
 * Turn an hour/minute/part-of-day into one instant, choosing the reading a
 * reminder would want and recording every guess it had to make.
 */
function resolveClock(H, M, period, date, ctx) {
  const { ref, refInstant, timezone, relative } = ctx;
  const morning = !!(ctx && ctx.morning);
  const assumptions = [];
  const isRefDate = (d) => d && d.y === ref.y && d.m === ref.m && d.d === ref.d;
  const at = (d, hh) => zonedToInstant(d.y, d.m, d.d, hh, M, timezone);
  const today = dateOnly(ref.y, ref.m, ref.d);

  if (H === null && SOLAR_PERIODS[period]) {
    let base = date || today;
    let solar = solarFor(base, timezone, period);
    if (!solar && !date) {
      // the event may only exist on the neighbouring date (polar edges)
      const alt = addDays(base.y, base.m, base.d, 1);
      solar = solarFor(alt, timezone, period);
      if (solar) base = alt;
    }
    if (!solar) {
      // no place for this timezone, or the sun does not reach the angle today
      return null;
    }
    let instant = solar.instant;
    if (relative === 'before') instant = new Date(instant.getTime() - 60 * 60000);
    if (!date && relative !== 'before' && instant.getTime() <= refInstant.getTime()) {
      const next = addDays(base.y, base.m, base.d, 1);
      const tomorrow = solarFor(next, timezone, period);
      if (!tomorrow) return null;
      instant = tomorrow.instant;
    }
    const hh = Number(isoWithOffset(instant, timezone).time.slice(0, 2));
    const mm = Number(isoWithOffset(instant, timezone).time.slice(3, 5));
    assumptions.push((relative === 'before' ? 'before ' : relative === 'after' ? 'after ' : '')
      + (period === 'maghrib' ? 'sunset' : period === 'fajr' ? 'dawn' : period === 'isha' ? 'night prayer'
        : period === 'asr' ? 'afternoon prayer' : 'solar noon')
      + ' computed for ' + solar.place.name + ' on that date (' + pad2(hh) + ':' + pad2(mm) + ')');
    return { instant, H: hh, M: mm, assumptions };
  }

  if (H === null) {
    let hh = PERIOD_HOUR[period] !== undefined ? PERIOD_HOUR[period] : 9;
    if (relative === 'before') hh = (hh + 23) % 24;
    let base = date || today;
    let instant = at(base, hh);
    if (!date && instant.getTime() <= refInstant.getTime()) {
      base = addDays(base.y, base.m, base.d, 1);
      instant = at(base, hh);
    }
    assumptions.push('part of day without an hour: assumed ' + pad2(hh) + ':' + pad2(M));
    return { instant, H: hh, M, assumptions };
  }

  if (H === 0) {
    // "00:30" is half past midnight, not half past noon
    const base = date || today;
    let instant = at(base, 0);
    if (!date && instant.getTime() <= refInstant.getTime()) {
      const t = addDays(base.y, base.m, base.d, 1);
      instant = at(t, 0);
      assumptions.push('that time already passed today: took tomorrow');
    }
    return { instant, H: 0, M, assumptions };
  }

  if (period) {
    const hh = applyPeriod(H, M, period, assumptions);
    let base = date || today;
    let instant = at(base, hh);
    if (!date && instant.getTime() <= refInstant.getTime()) {
      base = addDays(base.y, base.m, base.d, 1);
      instant = at(base, hh);
      assumptions.push('that time already passed today: took tomorrow');
    }
    return { instant, H: hh, M, assumptions };
  }

  if (H > 12) {
    let base = date || today;
    let instant = at(base, H);
    if (!date && instant.getTime() <= refInstant.getTime()) {
      base = addDays(base.y, base.m, base.d, 1);
      instant = at(base, H);
      assumptions.push('that time already passed today: took tomorrow');
    }
    return { instant, H, M, assumptions };
  }

  const am = H === 12 ? 12 : H;
  const pm = H === 12 ? 12 : H + 12;

  // a future date with an ambiguous hour. A meeting verb ("قابلني", "ميعاد")
  // means the afternoon or evening reading; anything else takes the morning.
  if (date && !isRefDate(date)) {
    const evening = !!(ctx && ctx.evening);
    const hh = evening && pm <= 23 ? pm : am;
    if (evening) {
      assumptions.push('hour ' + H + ' could be morning or evening: a meeting reads as evening, took ' + pad2(hh) + ':' + pad2(M));
    } else if (morning) {
      assumptions.push('hour ' + H + ' could be morning or evening: a work or morning word reads as morning, took ' + pad2(am) + ':' + pad2(M));
    } else {
      assumptions.push('hour ' + H + ' could be morning or evening: assumed morning (' + pad2(am) + ':' + pad2(M) + '). Say "' + H + ' بالليل" for evening.');
    }
    return { instant: at(date, hh), H: hh, M, assumptions };
  }

  if (morning && !date) {
    const instant = at(today, am);
    if (instant.getTime() > refInstant.getTime()) {
      assumptions.push('hour ' + H + ' could be morning or evening: a work or morning word reads as morning, took ' + pad2(am) + ':' + pad2(M));
      return { instant, H: am, M, assumptions };
    }
    const next = addDays(today.y, today.m, today.d, 1);
    assumptions.push('hour ' + H + ' could be morning or evening: a work or morning word reads as morning; that hour has gone today, took tomorrow ' + pad2(am) + ':' + pad2(M));
    return { instant: at(next, am), H: am, M, assumptions };
  }

  // "الشغل بيبدأ يوم السبت الساعة ٨" said on a Saturday afternoon: the morning
  // reading has gone, and a weekday name means the next one, not this evening.
  if (morning && date && isRefDate(date) && ctx && ctx.fromWeekday) {
    const next = addDays(date.y, date.m, date.d, 7);
    assumptions.push('hour ' + H + ' could be morning or evening: a work or morning word reads as morning; that hour has gone today, took next ' + WEEKDAY_NAMES_EN[weekdayOf(next.y, next.m, next.d)] + ' ' + pad2(am) + ':' + pad2(M));
    return { instant: at(next, am), H: am, M, assumptions };
  }

  const base = date || today;
  const candidates = [];
  for (const hh of new Set([am, pm])) {
    if (hh > 23) continue;
    const instant = at(base, hh);
    if (instant.getTime() > refInstant.getTime()) candidates.push({ hh, instant });
  }
  if (candidates.length) {
    candidates.sort((x, y) => x.instant - y.instant);
    const pick = candidates[0];
    let note = 'hour ' + H + ' could be morning or evening: took the next one (' + pad2(pick.hh) + ':' + pad2(M) + ')';
    if (candidates[1]) note += '; the other reading is ' + pad2(candidates[1].hh) + ':' + pad2(M);
    assumptions.push(note);
    return { instant: pick.instant, H: pick.hh, M, assumptions };
  }

  if (date) {
    const instant = at(base, pm <= 23 ? pm : am);
    assumptions.push('that time has already passed today');
    return { instant, H: pm, M, assumptions };
  }

  const tomorrow = addDays(ref.y, ref.m, ref.d, 1);
  const instant = at(tomorrow, am);
  assumptions.push('both readings have already passed today: took tomorrow ' + pad2(am) + ':' + pad2(M));
  return { instant, H: am, M, assumptions };
}

/* ------------------------------------------------------------------ *
 * 9. Public API
 * ------------------------------------------------------------------ */

/**
 * Parse every temporal expression in `text`.
 *
 * @param {string} text
 * @param {{now?: Date|string, timezone?: string}} [options]
 */
export function parse(text, options = {}) {
  const timezone = options.timezone || 'Africa/Cairo';
  const refInstant = referenceInstant(options.now, timezone);
  const ref = referenceLocal(refInstant, timezone);
  const norm = normalize(text);
  const tokens = tokenize(norm, norm.map);
  const atoms = extractAtoms(tokens);

  // --- merge atoms that belong together --------------------------------
  const merged = [];
  for (let i = 0; i < atoms.length; i++) {
    const a = atoms[i];
    const b = atoms[i + 1];
    const adjacent = a && b && b.span[0] - a.span[1] <= 3;
    if (adjacent && a.type === 'date' && b.type === 'time') {
      merged.push({ type: 'datetime', date: a, time: b, span: [a.span[0], b.span[1]] });
      i++;
      continue;
    }
    if (adjacent && a.type === 'time' && b.type === 'date') {
      merged.push({ type: 'datetime', date: b, time: a, span: [a.span[0], b.span[1]] });
      i++;
      continue;
    }
    // a date, then a part of day, then a clock time are one moment:
    // "بعد بكرة الصبح الساعة ٧"
    if (adjacent && a.type === 'datetime' && b.type === 'time') {
      const t1 = a.time;
      const t2 = b;
      if (t1.H === null && t2.H !== null) {
        merged.push({ type: 'datetime', date: a.date, time: { ...t2, period: t2.period || t1.period }, span: [a.span[0], b.span[1]] });
        i++;
        continue;
      }
      if (t1.H !== null && t2.H === null) {
        merged.push({ type: 'datetime', date: a.date, time: { ...t1, period: t1.period || t2.period }, span: [a.span[0], b.span[1]] });
        i++;
        continue;
      }
    }
    // "بعد تلات ايام الساعة ٥ العصر": whole days from now plus a clock time
    // are one moment on that day, not two answers
    if (adjacent && a.type === 'duration' && a.fromRef && b.type === 'time'
        && DURATION_UNIT[a.surfaceUnit] >= 1440
        && !['شهر', 'شهور', 'شهرين', 'سنه', 'سنين', 'سنتين'].includes(a.surfaceUnit)
        && a.minutes % 1440 === 0) {
      merged.push({ type: 'datetime', date: { type: 'date', rel: a.minutes / 1440, span: a.span }, time: b, span: [a.span[0], b.span[1]] });
      i++;
      continue;
    }
    if (adjacent && a.type === 'recurrence' && (b.type === 'time' || b.type === 'datetime')) {
      merged.push({ type: 'recurrence', freq: a.freq, weekday: a.weekday, time: b, span: [a.span[0], b.span[1]] });
      i++;
      continue;
    }
    // "كل أسبوع يوم التلات": the weekday belongs to the recurrence
    if (adjacent && a.type === 'recurrence' && a.weekday === undefined && b.type === 'date' && b.weekday !== undefined) {
      merged.push({ ...a, weekday: b.weekday, span: [a.span[0], b.span[1]] });
      i++;
      continue;
    }
    // "بعد ٣ أيام من بكرة": the date after "من" anchors the count
    if (b && a.type === 'duration' && a.fromRef && b.type === 'date' && text.slice(a.span[1], b.span[0]).trim() === 'من') {
      merged.push({ ...a, anchorDate: b, span: [a.span[0], b.span[1]] });
      i++;
      continue;
    }
    // "٧ ونص بالليل": a clock time followed by its part of day
    if (adjacent && a.type === 'time' && a.H !== null && b.type === 'time' && b.H === null && b.period) {
      merged.push({ ...a, period: a.period || b.period, span: [a.span[0], b.span[1]] });
      i++;
      continue;
    }
    // "الليلة بعد المغرب": two parts of day in a row are one moment
    if (adjacent && a.type === 'time' && a.H === null && b.type === 'time' && b.H === null) {
      merged.push({ ...b, span: [a.span[0], b.span[1]] });
      i++;
      continue;
    }
    // "الليلة الساعة ٩": a bare part of day then a clock time is one moment
    if (adjacent && a.type === 'time' && a.H === null && b.type === 'time' && b.H !== null) {
      merged.push({ ...b, period: b.period || a.period, span: [a.span[0], b.span[1]] });
      i++;
      continue;
    }
    // "الأسبوع الجاي يوم التلات": the weekday names a day inside that week
    if (adjacent && a.type === 'date' && a.weekRel && b.type === 'date' && b.weekday !== undefined) {
      merged.push({ ...b, qualifier: 'الجاي', weekNote: true, span: [a.span[0], b.span[1]] });
      i++;
      continue;
    }
    merged.push(a);
  }

  // "كل أسبوع يوم الخميس الساعة ٨ بالليل": the clock time belongs to the
  // recurrence that was built from the weekday
  const consolidated = [];
  for (let k = 0; k < merged.length; k++) {
    const a = merged[k];
    const b = merged[k + 1];
    if (a.type === 'recurrence' && !a.time && b && (b.type === 'time' || b.type === 'datetime')
        && b.span[0] - a.span[1] <= 3) {
      consolidated.push({ ...a, time: b, span: [a.span[0], b.span[1]] });
      k++;
      continue;
    }
    consolidated.push(a);
  }

  const matches = [];

  for (const atom of consolidated) {
    const notes = [];
    const assumptions = [];

    if (atom.type === 'datetime') {
      const date = resolveDate(atom.date, ref, assumptions);
      if (!date) continue;
      const fromWeekday = !!(atom.date && atom.date.weekday !== undefined);
      const clock = resolveClock(atom.time.H, atom.time.M || 0, atom.time.period, date, { ref, refInstant, timezone, fromWeekday, evening: eveningNear(norm.text, atom.time.span[0]), morning: morningNear(norm.text, atom.time.span[0]), relative: atom.time.relative });
      if (!clock) continue;
      if (atom.time.notes) assumptions.push(...atom.time.notes);
      assumptions.push(...clock.assumptions);
      atom.kindOut = 'datetime';
      matches.push(buildMatch(atom, isoWithOffset(clock.instant, timezone), assumptions, 0.95, text));
      continue;
    }

    if (atom.type === 'date') {
      const date = resolveDate(atom, ref, assumptions);
      if (!date) continue;
      atom.kindOut = 'date';
      const wd = weekdayOf(date.y, date.m, date.d);
      matches.push(buildMatch(atom, {
        date: `${date.y}-${pad2(date.m)}-${pad2(date.d)}`,
        weekday: WEEKDAY_NAMES_EN[wd],
        human: `${WEEKDAY_NAMES_EN[wd]} ${date.d} ${MONTH_NAMES_EN[date.m - 1]} ${date.y}`,
      }, assumptions, 0.9, text));
      continue;
    }

    if (atom.type === 'time') {
      const clock = resolveClock(atom.H, atom.M || 0, atom.period, null, { ref, refInstant, timezone, evening: eveningNear(norm.text, atom.span[0]), morning: morningNear(norm.text, atom.span[0]), relative: atom.relative });
      if (!clock) continue;
      if (atom.notes) assumptions.push(...atom.notes);
      assumptions.push(...clock.assumptions);
      atom.kindOut = 'datetime';
      matches.push(buildMatch(atom, isoWithOffset(clock.instant, timezone), assumptions, 0.9, text));
      continue;
    }

    if (atom.type === 'duration') {
      const minutes = atom.minutes;
      if (atom.fromRef) {
        const unit = atom.surfaceUnit || '';
        const anchor = atom.anchorDate ? resolveDate(atom.anchorDate, ref, assumptions) : null;
        const baseInstant = anchor ? zonedToInstant(anchor.y, anchor.m, anchor.d, ref.H, ref.M, timezone) : refInstant;
        const monthish = ['شهر', 'شهور', 'شهرين', 'months', 'month'].includes(unit);
        const yearish = ['سنه', 'سنين', 'سنتين', 'years', 'year'].includes(unit);
        let instant;
        if (monthish || yearish) {
          const unitMin = monthish ? 43200 : 525600;
          const count = Math.floor(minutes / unitMin);
          const extraDays = Math.round((minutes - count * unitMin) / 1440);
          let y = anchor ? anchor.y : ref.y;
          let m = anchor ? anchor.m : ref.m;
          let d = anchor ? anchor.d : ref.d;
          if (monthish) {
            m += count;
            while (m > 12) { m -= 12; y += 1; }
          } else {
            y += count;
          }
          d = Math.min(d, lastDayOfMonth(y, m));
          if (extraDays) {
            if (yearish && extraDays >= 28) {
              // half a year is six months, not a day count
              m += Math.round(extraDays / 30);
              while (m > 12) { m -= 12; y += 1; }
              d = Math.min(d, lastDayOfMonth(y, m));
            } else {
              const moved = addDays(y, m, d, extraDays);
              y = moved.y; m = moved.m; d = moved.d;
            }
          }
          instant = zonedToInstant(y, m, d, ref.H, ref.M, timezone);
          assumptions.push('counted as calendar ' + (monthish ? 'months' : 'years')
            + (extraDays ? (yearish && extraDays >= 28 ? ' plus ' + Math.round(extraDays / 30) + ' months' : ' plus ' + extraDays + ' days') : '') + ' from the reference date');
        } else {
          instant = new Date(baseInstant.getTime() + minutes * 60000);
          assumptions.push(anchor
            ? 'counted from ' + text.slice(atom.anchorDate.span[0], atom.anchorDate.span[1]) + ', keeping the reference time of day'
            : 'counted from the reference time, keeping its time of day');
        }
        atom.kindOut = 'datetime';
        matches.push(buildMatch(atom, isoWithOffset(instant, timezone), assumptions, 0.92, text));
      } else {
        atom.kindOut = 'duration';
        matches.push(buildMatch(atom, { minutes, human: humanDuration(minutes) }, assumptions, 0.95, text));
      }
      continue;
    }

    if (atom.type === 'recurrence') {
      const resolved = { frequency: atom.freq };
      if (atom.weekday !== undefined) resolved.weekday = WEEKDAY_NAMES_EN[atom.weekday];
      if (atom.dayOfMonth) resolved.dayOfMonth = atom.dayOfMonth;
      if (atom.time) {
        const t = atom.time.type === 'datetime' ? atom.time.time : atom.time;
        // a weekday recurrence starts on that weekday, not today
        let baseDate = null;
        if (atom.weekday !== undefined) {
          const delta = (atom.weekday - weekdayOf(ref.y, ref.m, ref.d) + 7) % 7;
          baseDate = addDays(ref.y, ref.m, ref.d, delta);
        }
        const clock = resolveClock(t.H, t.M || 0, t.period, baseDate, { ref, refInstant, timezone, evening: eveningNear(norm.text, t.span[0]), morning: morningNear(norm.text, t.span[0]) });
        assumptions.push(...clock.assumptions);
        resolved.time = pad2(clock.H) + ':' + pad2(clock.M);
        resolved.first = isoWithOffset(clock.instant, timezone).iso;
      }
      atom.kindOut = 'recurrence';
      matches.push(buildMatch(atom, resolved, assumptions, 0.95, text));
      continue;
    }

    if (atom.type === 'amount') {
      atom.kindOut = 'amount';
      matches.push(buildMatch(atom, { value: atom.value, currency: atom.currency }, assumptions, 0.95, text));
      continue;
    }

    if (atom.type === 'vague') {
      atom.kindOut = 'datetime';
      const instant = new Date(refInstant.getTime() + atom.minutes * 60000);
      if (atom.minutes === 0) assumptions.push('"now" resolved against the reference time');
      else assumptions.push('vague interval: assumed ' + atom.minutes + ' minutes');
      matches.push(buildMatch(atom, isoWithOffset(instant, timezone), assumptions, 0.6, text));
      continue;
    }
  }

  matches.sort((a, b) => a.span[0] - b.span[0]);

  // "السنة الجاية في نفس اليوم": the trailing "اليوم" restates the date
  // already resolved, so it must not come back as a second answer
  const RESTATED = new Set(['اليوم', 'النهاردة', 'today']);
  for (let k = matches.length - 1; k > 0; k--) {
    const cur = matches[k];
    const prev = matches[k - 1];
    if ((prev.kind === 'date' || prev.kind === 'datetime') && cur.kind === 'date' &&
        RESTATED.has(cur.surface.trim()) && cur.span[0] - prev.span[1] <= 8) {
      matches.splice(k, 1);
    }
  }

  // "قبل ما أنام" and its family carry no clock at all. They are the sentences
  // a reminder app exists for, so they resolve to the hour people mean, and
  // the assumption says which hour that was.
  if (!matches.length) {
    const soft = softPhrase(norm.text);
    if (soft) {
      const base = addDays(ref.y, ref.m, ref.d, soft.dayOff);
      const instant = zonedToInstant(base.y, base.m, base.d, soft.H, 0, timezone);
      matches.push(buildMatch(
        { span: [0, text.length], kindOut: 'datetime' },
        isoWithOffset(instant, timezone),
        [soft.note],
        0.55,
        text
      ));
    }
  }

  const assumed = matches.some((m) => m.certainty === 'assumed');
  return {
    engine: 'waqt ' + VERSION,
    input: text,
    ok: matches.length > 0,
    ambiguous: assumed,
    normalized: norm.text,
    reference: {
      iso: isoWithOffset(refInstant, timezone).iso,
      timezone,
      now: isoWithOffset(refInstant, timezone).human,
    },
    matches,
  };
}

export function parseOne(text, options) {
  const out = parse(text, options);
  return out.matches.length ? out.matches[0] : null;
}

const EVENING_VERB = /(قابلني|نتقابل|اتقابل|هقابل|ميعاد|موعد|اجتماع|مكالمه|كلمني|اشوفك|هشوفك|مقابله|بعد الشغل|بعد الدوام|بعد المحاضرات)/;

// A work or morning word means the morning reading of a bare hour.
const MORNING_WORD = /(الصبح|الصباح|بدري|الشغل|الدوام|المدرسه|الجامعه|الفجر|الامتحان|قبل الشغل)/;

// The verb that governs a clock time is the one in its own clause, so only the
// text just before the time is consulted. "الاجتماع ... الساعة ١٠ الصبح، وكمان
// فكرني بعد بكرة الساعة ٦" must not read the second time as an evening meeting.
function eveningNear(normalized, at) {
  return EVENING_VERB.test(normalized.slice(Math.max(0, at - 45), at));
}

function morningNear(normalized, at) {
  return MORNING_WORD.test(normalized.slice(Math.max(0, at - 45), at));
}

function softPhrase(normalized) {
  const has = (re) => re.test(normalized);
  if (has(/قبل ما (انام|نام|ننام)/)) {
    return { H: 23, dayOff: 0, note: 'before you sleep: assumed 23:00 tonight' };
  }
  if (has(/بعد ما (اصحي|اصحى|نصحى|اصحا)/)) {
    return { H: 7, dayOff: 1, note: 'after you wake: assumed 07:00 tomorrow' };
  }
  if (has(/(الصبح|صباحا) بدري|بدري (الصبح|صباحا)/)) {
    return { H: 6, dayOff: 1, note: 'early morning: assumed 06:00' };
  }
  return null;
}

function humanDuration(minutes) {
  if (minutes < 60) return minutes + (minutes === 1 ? ' minute' : ' minutes');
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  if (h < 24) return h + 'h' + (m ? ' ' + m + 'm' : '');
  const d = Math.floor(h / 24);
  if (d < 60) return d + ' day' + (d === 1 ? '' : 's') + (h % 24 ? ' ' + (h % 24) + 'h' : '');
  const mo = Math.floor(d / 30);
  if (mo < 24) return mo + ' month' + (mo === 1 ? '' : 's');
  const y = Math.floor(d / 365);
  return y + ' year' + (y === 1 ? '' : 's');
}

export default { parse, parseOne, normalize, zonedToInstant, solarFor, solarEvents, prayerTimes, isoWithOffset, PLACES, VERSION };
