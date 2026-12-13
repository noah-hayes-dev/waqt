import test from 'node:test';
import assert from 'node:assert/strict';
import { parse } from './waqt.mjs';

// Every case here came out of running the engine on phrases it had not seen.
// Reference point: Saturday 5 December 2026, 16:40 in Cairo.
const NOW = '2026-12-05T16:40:00+02:00';
const TZ = 'Africa/Cairo';

function first(text) {
  const out = parse(text, { now: NOW, timezone: TZ });
  assert.ok(out.matches.length > 0, 'no match for: ' + text);
  return out.matches[0];
}

function all(text) {
  return parse(text, { now: NOW, timezone: TZ }).matches;
}

test('a preposition glued onto the word', () => {
  assert.equal(first('الاجتماع اتأجل للخميس اللي جاي').resolved.date, '2026-12-10');
  assert.equal(first('أجّلنا للشهر اللي جاي').resolved.date, '2027-01-05');
  assert.equal(first('يوم الحد').resolved.date, '2026-12-06');
});

test('a day of the month with no month named', () => {
  assert.equal(first('لازم أخلص الشغل قبل يوم ٢٠').resolved.date, '2026-12-20');
  assert.equal(first('عايز أحجز يوم ٢٨ الساعة ٤ العصر').resolved.iso, '2026-12-28T16:00:00+02:00');
  assert.equal(first('يوم ٩ ديسمبر الساعة ١١').resolved.iso, '2026-12-09T11:00:00+02:00');
});

test('"يوم" is a day word, not a one-day duration', () => {
  assert.equal(first('يوم ٥').kind, 'date');
  assert.equal(first('يومين').kind, 'duration');
  assert.equal(first('يومين').resolved.minutes, 2880);
});

test('a date, a part of day and a clock time are one moment', () => {
  assert.equal(first('بعد بكرة الصبح الساعة ٧').resolved.iso, '2026-12-07T07:00:00+02:00');
  assert.equal(first('الحلقة تنزل يوم الحد الساعة ٧ بالليل').resolved.iso, '2026-12-06T19:00:00+02:00');
});

test('months count as calendar months', () => {
  assert.equal(first('بعد شهر من دلوقتي').resolved.iso, '2027-01-05T16:40:00+02:00');
  assert.equal(first('بعد ٣ شهور').resolved.iso, '2027-03-05T16:40:00+02:00');
});

test('month relatives can carry a day', () => {
  assert.equal(first('الشهر اللي جاي يوم ١').resolved.date, '2027-01-01');
  assert.equal(first('الشهر الجاي يوم ٥').resolved.date, '2027-01-05');
});

test('a monthly recurrence can carry a day of the month', () => {
  const m = first('كل شهر يوم ٥');
  assert.equal(m.kind, 'recurrence');
  assert.equal(m.resolved.frequency, 'monthly');
  assert.equal(m.resolved.dayOfMonth, 5);
});

test('no duplicate answers for one moment', () => {
  assert.equal(all('هبعتلك الفايل بكرة الصبح بدري').length, 1);
  assert.equal(all('بعد تلات اسابيع من النهاردة').length, 1);
  assert.equal(all('السنة الجاية في نفس اليوم').length, 1);
});

test('a phrase with no time in it stays unanswered', () => {
  assert.equal(all('هكلمك بعد الصلاة').length, 0);
});

test('a bedtime phrase resolves to the hour it means, and says so', () => {
  const m = first('فكرني قبل ما أنام');
  assert.equal(m.kind, 'datetime');
  assert.equal(m.resolved.time, '23:00');
  assert.ok(m.assumptions.length > 0);
  assert.equal(first('فكرني بعد ما أصحي').resolved.time, '07:00');
});

test('a bare hour straight before a part of day keeps its hour', () => {
  assert.equal(first('بكرة ٩ بالليل').resolved.iso, '2026-12-06T21:00:00+02:00');
  assert.equal(first('الخميس الجاي ٩ بالليل').resolved.iso, '2026-12-10T21:00:00+02:00');
  assert.equal(first('بكرة ٧ الصبح').resolved.iso, '2026-12-06T07:00:00+02:00');
  assert.equal(first('٥ العصر').resolved.iso, '2026-12-05T17:00:00+02:00');
});

test('whole days from now plus a clock time is one answer', () => {
  const m = all('بعد تلات ايام الساعة ٥ العصر');
  assert.equal(m.length, 1);
  assert.equal(m[0].resolved.iso, '2026-12-08T17:00:00+02:00');
  assert.equal(first('بعد يومين الساعة ٧ الصبح').resolved.iso, '2026-12-07T07:00:00+02:00');
});

test('days from now without a clock time still keep the time of day', () => {
  assert.equal(first('بعد ٣ ايام').resolved.iso, '2026-12-08T16:40:00+02:00');
  assert.equal(first('بعد ساعتين').resolved.iso, '2026-12-05T18:40:00+02:00');
});

test('a month date is not read as an hour before a part of day', () => {
  assert.equal(first('١٥ يناير').resolved.date, '2027-01-15');
});

// --- found by running the engine over everyday Masri, 12 December 2026 ------
// Reference point: Saturday 12 December 2026, 10:00 in Cairo.
const NOW2 = '2026-12-12T10:00:00+02:00';

function first2(text) {
  const out = parse(text, { now: NOW2, timezone: TZ });
  assert.ok(out.matches.length > 0, 'no match for: ' + text);
  return out.matches[0];
}

function all2(text) {
  return parse(text, { now: NOW2, timezone: TZ }).matches;
}

test('"تلت" before a plural unit is three, not a third', () => {
  assert.equal(first2('بعد تلت أيام').resolved.iso, '2026-12-15T10:00:00+02:00');
  assert.equal(first2('تلت ساعات').resolved.minutes, 180);
  assert.equal(first2('تلت ساعة').resolved.minutes, 20); // a third of an hour
});

test('a number word and a unit with no preposition is still a duration', () => {
  assert.equal(first2('تلات أيام').resolved.minutes, 4320);
  assert.equal(first2('كمان تلات أيام').resolved.iso, '2026-12-15T10:00:00+02:00');
  assert.equal(first2('كمان ساعة').resolved.iso, '2026-12-12T11:00:00+02:00');
});

test('half and "إلا" on durations', () => {
  assert.equal(first2('بعد ساعتين ونص').resolved.iso, '2026-12-12T12:30:00+02:00');
  assert.equal(first2('بعد ساعه الا ربع').resolved.iso, '2026-12-12T10:45:00+02:00');
  assert.equal(first2('بعد ٢ ساعات إلا ربع').resolved.iso, '2026-12-12T11:45:00+02:00');
});

test('"والنص" with the article', () => {
  assert.equal(first2('الساعة ٧ والنص').resolved.time, '19:30');
  const m = all2('٧ ونص بالليل');
  assert.equal(m.length, 1);
  assert.equal(m[0].resolved.iso, '2026-12-12T19:30:00+02:00');
});

test('"الظهر" with ظ is noon, and 11 at noon is 11 in the morning', () => {
  assert.equal(first2('بكرة الظهر').resolved.iso, '2026-12-13T11:55:00+02:00'); // solar noon, Alexandria
  assert.equal(first2('الساعة ١١ الضهر').resolved.time, '11:00');
  assert.equal(first2('الساعة ١ الضهر').resolved.time, '13:00');
  assert.equal(first2('الساعة ١٢ الضهر').resolved.time, '12:00');
});

test('"الليلة" is tonight', () => {
  assert.equal(first2('الليلة').resolved.time, '19:00');
});

test('impossible dates and times are refused, not invented', () => {
  assert.equal(all2('٣٠ فبراير').length, 0);
  assert.equal(all2('٣١ ابريل').length, 0);
  assert.equal(all2('٢٥:٩٠').length, 0);
  assert.equal(first2('00:30').resolved.iso, '2026-12-13T00:30:00+02:00');
});

test('a weekday named for this same day with "اللي جاي" means next week', () => {
  assert.equal(first2('السبت اللي جاي').resolved.date, '2026-12-19');
  assert.equal(first2('الخميس اللي فات').resolved.date, '2026-12-10');
});

test('before and after a part of day are told apart', () => {
  assert.equal(first2('قبل المغرب').resolved.time, '15:59'); // an hour before computed sunset
  assert.equal(first2('بعد المغرب').resolved.time, '16:59');
});

test('a recurrence and the weekday inside it are one answer', () => {
  const m = all2('كل اسبوع يوم التلات');
  assert.equal(m.length, 1);
  assert.equal(m[0].kind, 'recurrence');
  assert.equal(m[0].resolved.weekday, 'Tuesday');
  // Weeks start on Saturday, so on Saturday 12 December the week after this
  // one is 19-25 December and its Tuesday is the 22nd.
  const w = all2('الاسبوع الجاي يوم التلات');
  assert.equal(w.length, 1);
  assert.equal(w[0].resolved.date, '2026-12-22');
  const sun = all2('الأسبوع الجاي يوم الحد');
  assert.equal(sun.length, 1);
  assert.equal(sun[0].resolved.date, '2026-12-20');
});

test('a day of the month with a month, however it is phrased', () => {
  const a = all2('فكرني يوم ٢٥/١٢ الساعة ٩ الصبح');
  assert.equal(a.length, 1);
  assert.equal(a[0].resolved.iso, '2026-12-25T09:00:00+02:00');
  const b = all2('في يوم ٥ من الشهر الجاي');
  assert.equal(b.length, 1);
  assert.equal(b[0].resolved.date, '2027-01-05');
  const c = all2('يوم ٣٠ الشهر الجاي');
  assert.equal(c.length, 1);
  assert.equal(c[0].resolved.date, '2027-01-30');
});

test('a count anchored on a named day', () => {
  const m = all2('بعد ٣ ايام من بكرة');
  assert.equal(m.length, 1);
  assert.equal(m[0].resolved.date, '2026-12-16');
});

test('"١٢ إلا خمسة" is five to twelve', () => {
  assert.equal(first2('١٢ إلا خمسة').resolved.time, '11:55');
});

test('half a month and half a year', () => {
  assert.equal(first2('بعد شهر ونص').resolved.date, '2027-01-27');
  assert.equal(first2('بعد سنة ونص').resolved.date, '2028-06-12');
});

test('"last" words say last, not next', () => {
  assert.equal(first2('الشهر اللي فات').resolved.date, '2026-11-12');
  assert.equal(first2('الشهر اللي فات').assumptionCodes.includes('date-last-month'), true);
  assert.equal(first2('الأسبوع اللي فات').resolved.date, '2026-12-05');
  assert.equal(first2('الأسبوع اللي فات').assumptionCodes.includes('date-last-week'), true);
});

test('start, middle and end of a month follow the qualifier', () => {
  assert.equal(first2('آخر الشهر الجاي').resolved.date, '2027-01-31');
  assert.equal(first2('آخر الشهر اللي فات').resolved.date, '2026-11-30');
  assert.equal(first2('نص الشهر الجاي').resolved.date, '2027-01-15');
  assert.equal(first2('آخر الشهر').resolved.date, '2026-12-31');
  const m = all2('أول الشهر الجاي الساعة ٨ الصبح');
  assert.equal(m.length, 1);
  assert.equal(m[0].resolved.iso, '2027-01-01T08:00:00+02:00');
});

test('a part of day and a named hour in the same phrase are one answer', () => {
  const m = all2('الليلة بعد المغرب');
  assert.equal(m.length, 1);
  assert.equal(m[0].resolved.time, '16:59');
  assert.equal(first2('بعد الفجر').resolved.time, '05:17'); // computed dawn, not a fixed hour
});

test('three quarters of an hour, and "إلا" on a dual unit', () => {
  assert.equal(first2('هوصل بعد تلات ارباع ساعة').resolved.iso, '2026-12-12T10:45:00+02:00');
  assert.equal(first2('بعد تلات ارباع الساعة').resolved.iso, '2026-12-12T10:45:00+02:00');
  assert.equal(first2('بعد ساعتين إلا تلت').resolved.iso, '2026-12-12T11:40:00+02:00');
});

test('a weekday recurrence keeps its clock time', () => {
  const m = all2('كل اسبوع يوم الخميس الساعة ٨ بالليل');
  assert.equal(m.length, 1);
  assert.equal(m[0].kind, 'recurrence');
  assert.equal(m[0].resolved.weekday, 'Thursday');
  assert.equal(m[0].resolved.time, '20:00');
});

test('prayer-relative phrases are computed for a place, and move with the year', () => {
  const dec = parse('بعد المغرب', { now: '2026-12-12T10:00:00+02:00', timezone: 'Africa/Cairo' }).matches[0];
  const jul = parse('بعد المغرب', { now: '2026-07-12T10:00:00+03:00', timezone: 'Africa/Cairo' }).matches[0];
  assert.equal(dec.resolved.time, '16:59');
  assert.equal(jul.resolved.time, '20:07');
  assert.ok(dec.assumptions.join(' ').includes('الإسكندرية'), 'the place is named in the note');
  assert.equal(parse('الفجر', { now: '2026-12-12T10:00:00+02:00', timezone: 'Africa/Cairo' }).matches[0].resolved.time, '05:17');
  assert.equal(parse('العشاء', { now: '2026-12-12T10:00:00+02:00', timezone: 'Africa/Cairo' }).matches[0].resolved.time, '18:23');
});

test('a timezone with no place refuses a prayer phrase instead of guessing', () => {
  const out = parse('بعد المغرب', { now: '2026-12-12T10:00:00+00:00', timezone: 'UTC' });
  assert.equal(out.matches.length, 0);
});
