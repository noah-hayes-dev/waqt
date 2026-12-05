import test from 'node:test';
import assert from 'node:assert/strict';
import { parse, parseOne, normalize, zonedToInstant } from './waqt.mjs';

const NOW = '2026-12-05T16:40:00+02:00'; // Saturday afternoon in Cairo
const TZ = 'Africa/Cairo';

function first(text, now = NOW, timezone = TZ) {
  const out = parse(text, { now, timezone });
  assert.ok(out.matches.length > 0, 'no match for: ' + text);
  return out.matches[0];
}

function all(text, now = NOW, timezone = TZ) {
  return parse(text, { now, timezone }).matches;
}

test('normalisation keeps a map back to the original text', () => {
  const n = normalize('السَّاعَة ٧');
  assert.equal(n.text, 'الساعه 7');
  assert.equal(n.map.length, n.text.length + 1);
});

test('explicit timezone offsets follow the zone, including DST', () => {
  const winter = zonedToInstant(2026, 12, 6, 7, 30, 'Africa/Cairo');
  const summer = zonedToInstant(2026, 7, 6, 7, 30, 'Africa/Cairo');
  assert.equal(winter.toISOString(), '2026-12-06T05:30:00.000Z'); // +02:00
  assert.equal(summer.toISOString(), '2026-07-06T04:30:00.000Z'); // +03:00
});

test('tomorrow with a half hour', () => {
  const m = first('فكرني بكرة الساعة ٧ ونص');
  assert.equal(m.kind, 'datetime');
  assert.equal(m.resolved.iso, '2026-12-06T07:30:00+02:00');
  assert.equal(m.surface, 'بكرة الساعة ٧ ونص');
});

test('the same phrase in summer keeps the summer offset', () => {
  const m = first('بكرة الساعة ٧ ونص', '2026-07-05T16:40:00+03:00');
  assert.equal(m.resolved.iso, '2026-07-06T07:30:00+03:00');
});

test('today with an ambiguous hour takes the next reading', () => {
  const m = first('النهاردة الساعة ٧');
  assert.equal(m.resolved.iso, '2026-12-05T19:00:00+02:00');
  assert.ok(m.assumptions.some((a) => a.includes('took the next one')));
});

test('day after tomorrow with an evening part of day', () => {
  const m = first('بعد بكرة الساعة ٩ بالليل');
  assert.equal(m.resolved.iso, '2026-12-07T21:00:00+02:00');
});

test('weekday plus morning hour', () => {
  const m = first('الاجتماع يوم التلات الساعة ١٠ الصبح');
  assert.equal(m.resolved.iso, '2026-12-08T10:00:00+02:00');
});

test('weekday named after the time still merges', () => {
  const m = first('الاجتماع الساعة ٤ العصر يوم الحد');
  assert.equal(m.resolved.iso, '2026-12-06T16:00:00+02:00');
});

test('quarter to seven is the next quarter to seven', () => {
  const m = first('الساعة ٧ إلا ربع');
  assert.equal(m.resolved.iso, '2026-12-05T18:45:00+02:00');
});

test('twelve at night is midnight', () => {
  const m = first('الساعة ١٢ بالليل');
  assert.equal(m.resolved.time, '00:00');
});

test('noon is noon', () => {
  const m = first('الساعة ١٢ الضهر');
  assert.equal(m.resolved.time, '12:00');
});

test('clock with a colon', () => {
  const m = first('٧:٣٠');
  assert.equal(m.resolved.iso, '2026-12-05T19:30:00+02:00');
});

test('relative day', () => {
  assert.equal(first('امبارح').resolved.date, '2026-12-04');
  assert.equal(first('النهاردة').resolved.date, '2026-12-05');
  assert.equal(first('بكرة').resolved.date, '2026-12-06');
  assert.equal(first('بعد بكرة').resolved.date, '2026-12-07');
});

test('numeric date, with and without a year', () => {
  assert.equal(first('٢٥/١٢').resolved.date, '2026-12-25');
  assert.equal(first('٢٥/١٢/٢٠٢٧').resolved.date, '2027-12-25');
});

test('numeric date that has already passed rolls to next year', () => {
  assert.equal(first('٣/١').resolved.date, '2027-01-03');
});

test('day and month name', () => {
  const m = first('٢٥ ديسمبر الساعة ٦ ونص بالليل');
  assert.equal(m.resolved.iso, '2026-12-25T18:30:00+02:00');
});

test('month anchors', () => {
  assert.equal(first('آخر الشهر').resolved.date, '2026-12-31');
  assert.equal(first('أول الشهر').resolved.date, '2027-01-01');
  assert.equal(first('نص الشهر').resolved.date, '2026-12-15');
});

test('next month with a stated day', () => {
  assert.equal(first('الشهر الجاي يوم ٥').resolved.date, '2027-01-05');
});

test('next week and next year', () => {
  assert.equal(first('الاسبوع الجاي').resolved.date, '2026-12-12');
  assert.equal(first('السنة الجاية').resolved.date, '2027-12-05');
});

test('durations counted from the reference time', () => {
  assert.equal(first('بعد ساعتين').resolved.iso, '2026-12-05T18:40:00+02:00');
  assert.equal(first('بعد ٣ أيام').resolved.iso, '2026-12-08T16:40:00+02:00');
  assert.equal(first('بعد نص ساعة').resolved.iso, '2026-12-05T17:10:00+02:00');
  assert.equal(first('في خلال ٣ أيام').resolved.iso, '2026-12-08T16:40:00+02:00');
});

test('bare durations', () => {
  assert.equal(first('نص ساعة').resolved.minutes, 30);
  assert.equal(first('ساعة ونص').resolved.minutes, 90);
  assert.equal(first('٣٠ دقيقة').resolved.minutes, 30);
  assert.equal(first('يومين').resolved.minutes, 2880);
});

test('recurrence, with and without a time', () => {
  const daily = first('كل يوم الساعة ٩ الصبح');
  assert.equal(daily.kind, 'recurrence');
  assert.equal(daily.resolved.frequency, 'daily');
  assert.equal(daily.resolved.time, '09:00');
  assert.equal(daily.resolved.first, '2026-12-06T09:00:00+02:00');

  const weekly = first('كل تلات');
  assert.equal(weekly.kind, 'recurrence');
  assert.equal(weekly.resolved.frequency, 'weekly');
  assert.equal(weekly.resolved.weekday, 'Tuesday');
});

test('money written in words', () => {
  const m = first('مية وعشرين جنيه');
  assert.equal(m.kind, 'amount');
  assert.equal(m.resolved.value, 120);
  assert.equal(m.resolved.currency, 'EGP');

  const big = first('الفين جنيه');
  assert.equal(big.resolved.value, 2000);
});

test('part of day without an hour', () => {
  assert.equal(first('كلمني الصبح').resolved.time, '09:00');
  assert.equal(first('كلمني بالليل').resolved.time, '19:00');
});

test('vague words resolve against the reference time', () => {
  assert.equal(first('حالا').resolved.iso, '2026-12-05T16:40:00+02:00');
  assert.equal(first('بعد شوية').resolved.iso, '2026-12-05T16:55:00+02:00');
});

test('two separate times in one note both come back', () => {
  const ms = all('فكرني بكرة الساعة ٩ الصبح وكمان يوم الخميس الساعة ٥ العصر');
  assert.equal(ms.length, 2);
  assert.equal(ms[0].resolved.iso, '2026-12-06T09:00:00+02:00');
  assert.equal(ms[1].resolved.iso, '2026-12-10T17:00:00+02:00');
});

test('text with nothing temporal returns nothing', () => {
  assert.equal(all('ابعتلي الفايل ده').length, 0);
  assert.equal(all('شكرا يا صاحبي').length, 0);
});

test('every match reports a surface string and a span that agrees with it', () => {
  const text = 'الاجتماع يوم التلات الساعة ١٠ الصبح ومعايا ٥٠٠ جنيه';
  for (const m of all(text)) {
    assert.equal(text.slice(m.span[0], m.span[1]), m.surface);
  }
});

test('confidence drops as assumptions pile up', () => {
  const sure = first('بعد بكرة الساعة ٩ بالليل');
  const unsure = first('النهاردة الساعة ٧');
  assert.ok(sure.confidence > unsure.confidence);
});
