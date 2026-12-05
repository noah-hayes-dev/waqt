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
  assert.equal(all('فكرني قبل ما أنام').length, 0);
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
