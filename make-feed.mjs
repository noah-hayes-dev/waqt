// make-feed.mjs — publishes waqt.ics, a calendar subscription feed of the five
// prayers for Alexandria, computed by the same engine the app uses.
//
// It is meant to be run by .github/workflows/feed.yml once a day, which commits
// the regenerated file. The feed is a rolling window: two days back (so a phone
// that wakes up mid-morning still finds today) and a year ahead.
//
//   node make-feed.mjs            writes waqt.ics
//   node make-feed.mjs --check    prints a summary and exits non-zero on trouble

import { prayerTimes, VERSION } from './waqt.mjs';
import { readFileSync, writeFileSync } from 'node:fs';

// The app's default city is CITIES[0] in index.html: Alexandria, Egyptian
// General Authority of Survey. These are the same numbers as that row.
const PLACE = { lat: 31.2001, lon: 29.9187 };
const METHOD = { fajrAngle: 19.5, ishaAngle: 17.5 };
const METHOD_NAME = 'الهيئة المصرية العامة للمساحة';
const CITY = 'الإسكندرية';
const TZ = 'Africa/Cairo';

const PRAYERS = [
  ['fajr', 'الفجر'],
  ['dhuhr', 'الظهر'],
  ['asr', 'العصر'],
  ['maghrib', 'المغرب'],
  ['isha', 'العشاء'],
];

const BACK_DAYS = 2;
const AHEAD_DAYS = 365;

function pad2(n) { return String(n).padStart(2, '0'); }

// the civil date in Cairo right now, not the date on the machine
function todayInCairo() {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: TZ, year: 'numeric', month: '2-digit', day: '2-digit',
  }).formatToParts(new Date());
  const get = (t) => Number(parts.find((p) => p.type === t).value);
  return { y: get('year'), m: get('month'), d: get('day') };
}

function addDays({ y, m, d }, n) {
  const t = Date.UTC(y, m - 1, d) + n * 86400000;
  const x = new Date(t);
  return { y: x.getUTCFullYear(), m: x.getUTCMonth() + 1, d: x.getUTCDate() };
}

function stamp(ms) {
  const x = new Date(ms);
  return x.getUTCFullYear() + pad2(x.getUTCMonth() + 1) + pad2(x.getUTCDate()) +
    'T' + pad2(x.getUTCHours()) + pad2(x.getUTCMinutes()) + pad2(x.getUTCSeconds()) + 'Z';
}

function escape(text) {
  return String(text).replace(/\\/g, '\\\\').replace(/;/g, '\\;').replace(/,/g, '\\,').replace(/\n/g, '\\n');
}

// RFC 5545 wants lines folded at 75 octets, continuation lines starting with a space
function fold(line) {
  const bytes = Buffer.from(line, 'utf8');
  if (bytes.length <= 75) return line;
  const out = [];
  let start = 0;
  let limit = 75;
  while (start < bytes.length) {
    let end = Math.min(start + limit, bytes.length);
    // do not cut a multi-byte character in half
    while (end < bytes.length && end > start && (bytes[end] & 0xc0) === 0x80) end--;
    out.push((start === 0 ? '' : ' ') + bytes.slice(start, end).toString('utf8'));
    start = end;
    limit = 74;
  }
  return out.join('\r\n');
}

export function buildFeed() {
  const start = addDays(todayInCairo(), -BACK_DAYS);
  const total = BACK_DAYS + AHEAD_DAYS + 1;
  const now = stamp(Date.now());
  const lines = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//waqt//waqt feed ' + VERSION + '//AR',
    'CALSCALE:GREGORIAN',
    'METHOD:PUBLISH',
    'X-WR-CALNAME:' + escape('مواقيت الصلاة — ' + CITY),
    'X-WR-CALDESC:' + escape('المواقيت الخمسة لمدينة ' + CITY + '، ' + METHOD_NAME + '، من تطبيق وقت.'),
    'X-WR-TIMEZONE:' + TZ,
    'REFRESH-INTERVAL;VALUE=DURATION:PT6H',
    'X-PUBLISHED-TTL:PT6H',
  ];
  const days = [];
  for (let i = 0; i < total; i++) {
    const date = addDays(start, i);
    const p = prayerTimes(date, PLACE, METHOD);
    const dayTag = date.y + '-' + pad2(date.m) + '-' + pad2(date.d);
    days.push({ date: dayTag, times: {} });
    for (const [key, ar] of PRAYERS) {
      const ms = p[key];
      if (typeof ms !== 'number' || !isFinite(ms)) throw new Error('no ' + key + ' for ' + dayTag);
      days[days.length - 1].times[key] = ms;
      const title = ar + ' — ' + CITY;
      lines.push(
        'BEGIN:VEVENT',
        'UID:waqt-' + dayTag + '-' + key + '@noah-hayes-dev.github.io',
        'DTSTAMP:' + now,
        'DTSTART:' + stamp(ms),
        'DTEND:' + stamp(ms + 20 * 60000),
        'SUMMARY:' + escape(title),
        'DESCRIPTION:' + escape(ar + ' · ' + CITY + '\n' + METHOD_NAME + '\nمن تطبيق وقت: https://noah-hayes-dev.github.io/waqt/'),
        'TRANSP:OPAQUE',
        'BEGIN:VALARM',
        'TRIGGER:-PT5M',
        'ACTION:DISPLAY',
        'DESCRIPTION:' + escape(title),
        'END:VALARM',
        'END:VEVENT',
      );
    }
  }
  lines.push('END:VCALENDAR');
  const body = lines.map(fold).join('\r\n') + '\r\n';
  return { body, days, start, total };
}

// The generator is exported so the browser can build the same file from the
// same engine when it publishes; the CLI below is what the daily workflow runs.
const isCli = process.argv[1] && import.meta.url === new URL('file://' + process.argv[1]).href;
if (!isCli) {
  // imported, not run
} else {
const { body, days, start, total } = buildFeed();
const newLast = days[days.length - 1].date;

// Running twice in one day must not produce a second commit: if the published
// feed already reaches the same last day, leave both files exactly as they are.
let previous = null;
try { previous = JSON.parse(readFileSync('waqt-feed.json', 'utf8')); } catch (e) {}
const unchanged = previous && previous.lastEvent === newLast && !process.argv.includes('--force');

if (unchanged) {
  console.log('waqt.ics already covers up to ' + newLast + '; nothing to publish');
} else {
writeFileSync('waqt.ics', body, 'utf8');

// A few hundred bytes the app can fetch on its own to notice that this feed has
// stopped being rebuilt, without downloading the calendar itself.
const status = {
  version: VERSION,
  generated: new Date().toISOString(),
  city: CITY,
  method: METHOD_NAME,
  days: days.length,
  events: days.length * PRAYERS.length,
  firstEvent: days[0].date,
  lastEvent: days[days.length - 1].date,
};
writeFileSync('waqt-feed.json', JSON.stringify(status, null, 2) + '\n', 'utf8');
}

// sanity: five times a day, in order, all inside their own civil day
let problems = 0;
for (const day of days) {
  const order = PRAYERS.map(([k]) => day.times[k]);
  for (let i = 1; i < order.length; i++) {
    if (order[i] <= order[i - 1]) { console.log('out of order on ' + day.date); problems++; }
  }
  const first = new Date(order[0]);
  const last = new Date(order[order.length - 1]);
  if (first.toISOString().slice(0, 10) !== day.date && last.toISOString().slice(0, 10) !== day.date) {
    console.log('a prayer falls outside ' + day.date); problems++;
  }
}
console.log('waqt.ics: ' + total + ' days from ' + start.y + '-' + pad2(start.m) + '-' + pad2(start.d) +
  ', ' + (days.length * PRAYERS.length) + ' events, ' + Buffer.byteLength(body, 'utf8') + ' bytes');
console.log('engine ' + VERSION + ', ' + CITY + ', ' + METHOD_NAME + ', problems: ' + problems);
if (process.argv.includes('--check') && problems) process.exit(1);
}
