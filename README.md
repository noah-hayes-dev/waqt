# waqt · وقت

**Try it: https://noah-hayes-dev.github.io/waqt/** - one page, works on a phone, the text parsing runs entirely in the browser. The microphone button uses your browser's own speech service (see below).


Resolve Arabic the way people actually speak it into dates, times and numbers that a tool call can use.

```bash
$ waqt --now 2026-12-05T16:40:00 --tz Africa/Cairo "فكرني بكرة الساعة ٧ ونص"
input      فكرني بكرة الساعة ٧ ونص
reference  2026-12-05T16:40:00+02:00  (Africa/Cairo)

match      بكرة الساعة ٧ ونص
kind       datetime
resolved   2026-12-06T07:30:00+02:00
human      Sunday 6 December 2026, 07:30 (Africa/Cairo)
confidence 0.83
assumed    hour 7 could be morning or evening: assumed morning (07:30). Say "7 بالليل" for evening.
```

One file, no dependencies, no network, no API key. Runs in Node and in the browser. The parser never makes a network call. The demo page's microphone button is a separate thing: it uses the browser's own speech recognition, and in Chrome that sends the audio to Google's speech service.

## Why this exists

Arabic function calling is where agents fall over. An independent Arabic AI research review of the public function-calling datasets reports GPT-4o zero-shot argument exact match of **0.070** on Arabic requests, with the main failure being argument extraction: dialect time words get passed through untouched, so `"date": "بكرة"` ends up in a booking call instead of a date ([Bayanat Labs, October 2026](https://www.bayanatlabs.com/insights/arabic-function-calling-datasets)).

The libraries that do exist handle MSA, or manuscript dates, or transliteration. A GitHub search for `arabic temporal tagger` and `arabic time expression extraction` returns no repositories at all.

`waqt` does the small, boring, high-stakes part: it turns what a person said into an ISO 8601 timestamp, and it says out loud what it had to assume.

## The demo page

`index.html` is the whole engine and the page in one file. Open it in any
browser, on a phone or a laptop, with no server and no network. Type a phrase and
it resolves in front of you. Typing never leaves your device. The microphone button, if your browser shows one, hands the audio to the browser's speech service to turn it into text, and that service may be online. The engine only ever sees the text that comes back.

Every answer comes with a **ضيفه للتقويم** button: it writes an `.ics` file on your
own device for the resolved time, with the sentence you typed as the title and the
assumption that decided the time in the event's note, so the reason is still there
when the reminder fires a week later. Nothing is uploaded and no account is needed;
your phone's own calendar opens the file.

It is also the repository's front page: https://noah-hayes-dev.github.io/waqt/

To run the CLI without cloning, copy `waqt.mjs` and `waqt-cli.mjs` into one folder and run `node waqt-cli.mjs "بكرة الساعة ٧"`.

## Install

```bash
git clone <this repo> waqt
cd waqt
node waqt-cli.mjs "بكرة الساعة ٧ ونص"
```

No `npm install`. Node 18 or newer. In the browser, import `waqt.mjs` directly.

## Use it as a library

```js
import { parse } from './waqt.mjs';

const out = parse('فكرني بكرة الساعة ٧ ونص', {
  now: '2026-12-05T16:40:00+02:00',   // the moment the person spoke
  timezone: 'Africa/Cairo',           // their zone, DST included
});

out.matches[0].resolved.iso;          // "2026-12-06T07:30:00+02:00"
out.matches[0].certainty;             // "assumed"
out.matches[0].assumptions;           // ["hour 7 could be morning or evening: assumed morning (07:30)..."]
```

`parse` returns every match in the text, each with the exact span it came from:

```json
{
  "ok": true,
  "ambiguous": true,
  "input": "فكرني بكرة الساعة ٧ ونص",
  "reference": { "iso": "2026-12-05T16:40:00+02:00", "timezone": "Africa/Cairo" },
  "matches": [
    {
      "surface": "بكرة الساعة ٧ ونص",
      "span": [7, 24],
      "kind": "datetime",
      "resolved": {
        "iso": "2026-12-06T07:30:00+02:00",
        "date": "2026-12-06",
        "time": "07:30",
        "weekday": "Sunday",
        "human": "Sunday 6 December 2026, 07:30 (Africa/Cairo)"
      },
      "certainty": "assumed",
      "confidence": 0.83,
      "assumptions": ["hour 7 could be morning or evening: assumed morning (07:30). Say \"7 بالليل\" for evening."]
    }
  ]
}
```

## The rule it is built around

A timestamp that looks right and is wrong is worse than no timestamp. So:

- Every match carries `certainty`: `exact` when the phrase determined the answer, `assumed` when it did not.
- Every guess is written into `assumptions` in plain language.
- When a phrase could be two times, the answer names the other one too.
- A bare number is not a time. `٧` on its own returns nothing.

## What it understands

| Kind | Examples |
| --- | --- |
| Day words | النهاردة · بكرة · بعد بكرة · امبارح · أول امبارح |
| Weekdays | يوم التلات · الجمعة الجاية · الخميس اللي فات · الحد · يوم الخميس |
| Weeks, months, years | الأسبوع اللي جاي · الشهر الجاي · الشهر اللي فات · السنة الجاية · أول الشهر · نص الشهر · آخر الشهر · للشهر اللي جاي · الأسبوع الجاي يوم التلات · يوم ٣٠ الشهر الجاي |
| Dates | ٢٥/١٢ · ٢٥-١٢-٢٠٢٦ · ٢٥ ديسمبر · ٥ يناير الساعة ٩ · يوم ٢٨ · يوم ٩ ديسمبر الساعة ١١ |
| Clock | الساعة ٧ · ٧:٣٠ · ٧ ونص · ٧ وربع · ٧ إلا ربع · ١٠ إلا تلت · الساعة تسعة |
| Parts of day | الصبح · الضهر · الظهر · العصر · المغرب · العشاء · بالليل · نص الليل · الفجر · الليلة · بعد المغرب · قبل المغرب (الفجر والضهر والعصر والمغرب والعشاء بتتحسب من الشمس، مش ساعة ثابتة) |
| Durations | بعد ساعتين · بعد ٣ أيام · تلت أيام · كمان تلات أيام · بعد ساعتين ونص · بعد ساعه إلا ربع · خلال نص ساعة · بعد شهر ونص · يومين · ٣٠ دقيقة |
| Recurrence | كل يوم الساعة ٩ الصبح · كل أسبوع · كل تلات · كل شهر |
| Numbers and money | مية وعشرين · ألفين · تلاته الاف · ٥٠٠ جنيه · ٢٠ دولار |
| English in the same note | tomorrow at 7pm · 4:00 p.m. · in 2 hours · next week · friday at 10am · day after tomorrow |

Digits, Arabic-Indic digits (٧) and numbers written as words all work, including the Egyptian forms: تلاتين، ميتين، تمنميه، تلاتلاف.

Timezones come from `Intl`, so DST is right: Cairo resolves to +02:00 in December and +03:00 in July, and a phrase resolved in July keeps the July offset.

## What it does not do

- **No speech recognition of its own.** The engine resolves text. The demo page's microphone button borrows the browser's speech recognition (`ar-EG`), which may send audio to the browser vendor's server. Feed the library what Whisper or a person typed if you need everything local.
- **No Arabizi.** `bukra` is not `بكرة` here. Transliteration is a different problem with its own tools.
- **No English month names.** `May` and `March` are ordinary English words, and guessing wrong there is exactly the mistake this library avoids.
- **No chains.** "بعد ٣ أيام من يوم التلات" resolves the first part only.
- **No ranges.** "من بكرة لحد الجمعة" comes back as two dates, not one span.
- **No calendar arithmetic beyond the clock.** No working days, no holidays. Prayer-relative phrases are the exception: `الفجر`, `الضهر`, `العصر`, `المغرب` and `العشاء` are computed from the sun for a representative city per timezone (Alexandria for Cairo, and so on), using -19.5 degrees for dawn and -17.5 for the night prayer. A timezone with no city in `PLACES` refuses them instead of guessing.
- **Egyptian and Gulf phrasing first.** Levantine and Moroccan forms are only partly covered.

## Tests

```bash
node --test waqt.test.mjs waqt-phrases.test.mjs waqt-regressions.test.mjs
```

71 tests, including the phrases people actually use, the ambiguity rules, and DST on both sides of the year.

`index.html` carries the same engine as `waqt.mjs`, so a change to the engine has to be copied into the page as well; the page code that follows the engine in that file is the demo itself.

## License

MIT.

## Changes

### 0.1.5

- `بعد المغرب` was a flat 18:00. Prayer-relative phrases are now computed from the sun for a real place and move with the year: in Alexandria sunset is 16:59 on 12 December and 20:07 on 12 July. Fajr, asr and isha are computed too, with the angles named in the note; a timezone with no known city refuses the phrase rather than guessing.
- The page's assumption notes are Arabic all the way down: the three notes that still fell back to English now have labels, and there is no English fallback left.
- When an hour could be morning or evening, the note is now the first thing on the card, and it offers the other reading as one tap that updates the time and the calendar file.

### 0.1.4

- The page can now export a reminder: an `.ics` file built in the browser, one button per answer, with the resolved time, the sentence, and the assumption in the event note. Timed events get a 15-minute alarm; a date with no clock time becomes an all-day event.

### 0.1.3

- `تلات ارباع ساعة` and `بعد تلات ارباع الساعة` now mean forty-five minutes; the unit may carry the article.
- `بعد ساعتين إلا تلت` takes the third off instead of ignoring it.
- `كل اسبوع يوم الخميس الساعة ٨ بالليل` came back as a recurrence with no time plus a stray datetime. One answer now.

### 0.1.2

Fixed after running the engine over everyday Masri sentences:

- `بعد تلت أيام` was read as a third of a day. A fraction word before a plural unit is a count: `تلت أيام` is three days, `تلت ساعة` is twenty minutes.
- `تلات أيام`, `كمان تلات أيام` and `يومين من دلوقتي` now resolve; before, they matched nothing or lost the count.
- `بعد ساعتين ونص` gave three hours, and `بعد ٢ ساعات إلا ربع` ignored the `إلا`. Half and `إلا` now apply to the unit.
- `الساعة ٧ والنص` gave 7:00 and `٧ ونص بالليل` came back twice. Both give one answer, 19:30.
- `الظهر` (with ظ) was not a part of day, so `بكرة الظهر` silently dropped the noon. It is noon now, and `١١ الضهر` is 11:00 rather than 23:00.
- `الليلة` matched nothing. It is tonight.
- `٣٠ فبراير`, `٣١ ابريل` and `٢٥:٩٠` were answered as if they existed. They are refused now, and `00:30` is half past midnight instead of half past noon.
- `السبت اللي جاي` said on a Saturday returned that same day. `الخميس اللي فات` returned the coming Thursday. Both point at the right week now.
- `قبل المغرب` and `بعد المغرب` both gave 18:00. They are an hour apart now, and the assumption says which reading was taken.
- `كل اسبوع يوم التلات` and `الاسبوع الجاي يوم التلات` each returned two answers. One now.
- `يوم ٢٥/١٢ الساعة ٩ الصبح`, `في يوم ٥ من الشهر الجاي` and `يوم ٣٠ الشهر الجاي` lost the day. They resolve whole.
- `١٢ إلا خمسة` matched nothing.
- `بعد شهر ونص` became two months and `بعد سنة ونص` became two years. Half a month is fifteen days and half a year is six months.
- `الشهر اللي فات` and `الأسبوع اللي فات` said "next" in their assumption while returning the past date.
