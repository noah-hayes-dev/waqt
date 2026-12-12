import test from 'node:test';
import assert from 'node:assert/strict';
import { parse } from './waqt.mjs';

// Reference point for this file: Saturday 5 December 2026, 16:40 in Cairo.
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

test('the day words a person actually says', () => {
  assert.equal(first('بكرة').resolved.date, '2026-12-06');
  assert.equal(first('النهاردة').resolved.date, '2026-12-05');
  assert.equal(first('بعد بكرة').resolved.date, '2026-12-07');
  assert.equal(first('امبارح').resolved.date, '2026-12-04');
  assert.equal(first('بكرة الصبح').resolved.iso, '2026-12-06T09:00:00+02:00');
});

test('half and quarter forms, with and without the hour word', () => {
  assert.equal(first('الساعة ٧ ونص').resolved.time, '19:30');
  assert.equal(first('الساعة ٧ وربع').resolved.time, '19:15');
  assert.equal(first('الساعة ٧ إلا ربع').resolved.time, '18:45');
  assert.equal(first('الساعة ١٠ إلا تلت').resolved.time, '21:40');
  assert.equal(first('٧ وربع').resolved.time, '19:15');
  assert.equal(first('٧ إلا ربع').resolved.time, '18:45');
});

test('parts of day on their own', () => {
  // these three are computed from the sun for Alexandria, not fixed hours
  assert.equal(first('الضهر').resolved.time, '11:52');
  assert.equal(first('العصر').resolved.time, '14:40');
  assert.equal(first('بعد المغرب').resolved.time, '16:58');
  assert.equal(first('نص الليل').resolved.time, '00:00');
  assert.equal(first('الصبح').resolved.time, '09:00');
});

test('weekday, week and month forms', () => {
  assert.equal(first('يوم الجمعة الجاي').resolved.date, '2026-12-11');
  assert.equal(first('الجمعة').resolved.date, '2026-12-11');
  assert.equal(first('الأسبوع اللي جاي').resolved.date, '2026-12-12');
  assert.equal(first('الأسبوع الجاي').resolved.date, '2026-12-12');
  assert.equal(first('الشهر الجاي').resolved.date, '2027-01-05');
  assert.equal(first('الشهر اللي فات').resolved.date, '2026-11-05');
});

test('the same time written in digits and in words', () => {
  assert.equal(first('الساعة ٩ الصبح').resolved.iso, first('الساعة تسعة الصبح').resolved.iso);
  assert.equal(first('بعد ٣ أيام').resolved.iso, first('بعد تلات أيام').resolved.iso);
  assert.equal(first('بعد ٢٠ دقيقة').resolved.iso, first('بعد عشرين دقيقة').resolved.iso);
});

test('English that lands in the same note', () => {
  assert.equal(first('tomorrow at 7pm').resolved.iso, '2026-12-06T19:00:00+02:00');
  assert.equal(first('call me at 5:00 p.m.').resolved.iso, '2026-12-05T17:00:00+02:00');
  assert.equal(first('call me at 4:00 p.m.').resolved.iso, '2026-12-06T16:00:00+02:00'); // already past, so tomorrow
  assert.equal(first('in 2 hours').resolved.iso, '2026-12-05T18:40:00+02:00');
  assert.equal(first('next week').resolved.date, '2026-12-12');
  assert.equal(first('friday at 10am').resolved.iso, '2026-12-11T10:00:00+02:00');
  assert.equal(first('day after tomorrow').resolved.date, '2026-12-07');
});

test('a bare number is not a time', () => {
  assert.equal(all('٧').length, 0);
  assert.equal(all('عندي ٣ فيديوهات').length, 0);
  assert.equal(all('٢٠٢٦').length, 0);
});

test('an impossible hour is not answered as if it were fine', () => {
  const ms = all('بكرة الساعة ٢٥');
  assert.ok(ms.every((m) => m.kind !== 'datetime'));
});

test('punctuation next to a phrase does not eat it', () => {
  assert.equal(first('بكرة الساعة ٧ ونص،').resolved.time, '07:30');
  assert.equal(first('بكرة الساعة ٧ ونص؟').resolved.time, '07:30');
  assert.equal(first('بكرة الساعة ٧ ونص.').resolved.time, '07:30');
  const ms = all('الاجتماع يوم التلات الساعة ١٠ الصبح، وكمان فكرني بعد بكرة الساعة ٦ ونص، والحساب مية وعشرين جنيه');
  assert.equal(ms.length, 3);
  assert.equal(ms[0].resolved.iso, '2026-12-08T10:00:00+02:00');
  assert.equal(ms[1].resolved.iso, '2026-12-07T06:30:00+02:00');
  assert.equal(ms[2].resolved.value, 120);
});

test('every answer carries its certainty', () => {
  assert.equal(first('بعد بكرة الساعة ٩ بالليل').certainty, 'exact');
  assert.equal(first('النهاردة الساعة ٧').certainty, 'assumed');
  assert.equal(parse('النهاردة الساعة ٧', { now: NOW }).ambiguous, true);
});
