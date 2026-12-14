# waqt · وقت

**Try it: https://noah-hayes-dev.github.io/waqt/** - installs to the home screen, works offline, the text parsing runs entirely on the device. The microphone button uses your browser's own speech service (see below).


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

## The app

https://noah-hayes-dev.github.io/waqt/ opens on the next prayer. Cold open, no tap,
no network: the prayer's name, its time, and how long is left, then today's five
times with the one that is next marked. That is the reason to open it twice a day,
so nothing is put in front of it.

The sentence parser sits underneath it. It is the part that makes this different
from every other prayer app, not the part that brings you back.

It installs to the home screen with its own icon and opens with no browser chrome
and **no network**: a service worker keeps the page, the engine, the manifest and
the icons on the device. Airplane mode is a supported state, not an error.
There is also a native Android app, and it is where the alarm lives. The debug build is at https://github.com/noah-hayes-dev/waqt/releases/latest: download the APK, allow your browser or file manager to install it, then give it notification access and, on Android 12 and later, allow exact alarms. The difference from the page matters for one thing. The page can only hand an hour to the phone's clock app, and the clock app then owns that alarm; the app schedules its own with AlarmManager.setAlarmClock, rings over the lock screen, and re-arms itself after a reboot. It does all of that with no API key; the model is optional.

### Cities and the calculation

The city is a real setting, not the device's timezone. Each city carries its
latitude, longitude and timezone, and the picker has 48 of them, so the times are
wrong only for a place that is not on the list. The convention is named on the
screen, because "why is this two minutes off my mosque" deserves an answer:

| Where | Convention | Angles |
| --- | --- | --- |
| Egypt, Sudan | Egyptian General Authority of Survey | Fajr 19.5°, Isha 17.5° |
| Saudi Arabia, UAE, Qatar, Kuwait, Bahrain, Oman | Umm al-Qura | Fajr 18.5°, Isha 90 min after Maghrib |
| Turkey | Diyanet | Fajr 18°, Isha 17° |
| everywhere else | Muslim World League | Fajr 18°, Isha 17° |

Sunrise and sunset use -0.833° (refraction and the sun's radius), Asr uses the
shadow rule (shadow = object + its noon shadow), and Dhuhr is solar transit.

Measured against published timings on 12 December 2026:

- **Alexandria** (Egyptian authority): Fajr 05:16, Sunrise 06:50, Dhuhr 11:55, Asr 14:41, Maghrib 16:59, Isha 18:23. The authority publishes 05:16, 06:49, 11:54, 14:40, 16:59, 18:23: every value within a minute, and the minute is rounding.
- **Alexandria, 15 July 2026** (DST): 04:22, 06:07, 13:07, 16:46, 20:06, 21:39 against 04:22, 06:07, 13:06, 16:46, 20:06, 21:38. Again within a minute.
- **Makkah** (Umm al-Qura): Fajr 05:28 against 05:27, Isha 19:11 against 19:10, Dhuhr and Asr and Maghrib within a minute.
- **Istanbul** (Diyanet): Fajr 06:33 against 06:40, Maghrib 17:37 against 17:43. Diyanet applies its own temkin offsets to sunrise, sunset and Dhuhr, which is a convention difference of about six minutes, not a geometry error.

So: the solar maths agrees with the authority whose convention it is following to
within a minute, and differs elsewhere by exactly the convention, which is why the
convention is printed on the screen.

### The alert

The prayer screen carries two buttons, both first-class, because they are the only
two things that can reach someone when the app is closed:

- **التقويم** writes an `.ics` event for that prayer with a five-minute alarm. It
  works on any phone, needs nothing running, and is the more reliable of the two.
- **المنبه** exists on Android only and hands the prayer's hour and minute to the
  phone's clock app through `SET_ALARM`, so the person confirms a real system alarm.

Neither is described as an alarm unless it is one, and a swallowed intent leaves a
visible line telling the person to use the calendar instead. A notification that
arrives while the app is open exists for reminders, and the page says plainly that
it is not the thing that survives a closed app.

### The subscription feed

`waqt.ics` is a calendar subscription, not a one-off file: all five prayers for
Alexandria with a five-minute alarm each, two days back and a year ahead, served at
`https://noah-hayes-dev.github.io/waqt/waqt.ics` and reachable from a row on the
prayer screen. Add it once and the calendar keeps itself current.

`make-feed.mjs` builds it from the same engine the app runs, and
`.github/workflows/feed.yml` rebuilds and republishes it twice a day, at 03:17 and
15:17 Cairo, because a scheduled run can be delayed or skipped and a feed that
quietly stops growing is the failure nobody notices until a prayer is missed.
The feed carries the authority's time unshifted, so a person who sets "my mosque
says" will see the app and the calendar differ by those minutes; the app says so
next to the row rather than leaving them to wonder which one is wrong.

Checked against Aladhan's Egyptian-method times for five prayers on six dates spread
through a year, including a Ramadan day and both sides of the Cairo DST change:
worst difference two minutes, and that is rounding, since the feed keeps the seconds
and Aladhan truncates to the minute. That comparison was run by hand, against the
published feed and against Aladhan's API; there is no script for it in this repo, so
re-running it means making those requests yourself.

`index.html` is the whole engine and the page in one file. Typing never leaves the
device. The microphone button, if the browser shows one, hands the audio to the
browser's own speech service to turn it into text, and that service may be online;
the engine only ever sees the text that comes back.

What it remembers, in `localStorage` under `waqt.v1`, and nothing else:

- the last sentence you typed, so a reload or a restart puts you back where you were
- the timezone you picked
- your last eight sentences, tappable, and **re-resolved against now**, so `بكرة`
  saved yesterday means tomorrow again, not yesterday
- your reminders

### فكرني — a reminder, not an exported file

A resolved date-time comes with a **فكرني** button. The reminder is stored on the
device and shown with a countdown that ticks while the app is open. When the time
lands, the app fires a device notification (with a vibration where the phone has
one). Reopen the app after the time passed and it says **فاتت** instead of
pretending.

The honest limit, and the page says it too: **a web app cannot guarantee a
notification while it is closed.** Browsers give a closed page no timer, and
Notification Triggers, the one API that would, never shipped. So the guaranteed
path is the **ضيفه للتقويم** button on the same card, which writes an `.ics` file
your own calendar opens; a calendar reminder fires with the app, the browser and
the network all off. The reminder row carries that button too.

### المنبه — a real system alarm, where the phone allows it

On Android the answer also offers **ظبّط منبه**, which hands the resolved hour and
minute to the phone's own clock app through `android.intent.action.SET_ALARM`. The
clock app opens pre-filled, the person confirms it, and from then on it is a real
alarm: the system's sound, its snooze, its Do Not Disturb rules. If no app on the
phone takes that intent, the link falls back to this page with `?noalarm=1` and the
app says so and points at the calendar file, instead of failing quietly.

The honest limit is in the card: `SET_ALARM` carries an hour and a minute, not a
date, so the alarm rings at that clock time at its next occurrence. A reminder three
days out still wants the `.ics` file, which does carry the date.

Nothing is sent anywhere to make this work: no email, no server, no analytics, no
account. The sentence stays on the phone.

### Share into وقت

The manifest registers a share target, so on Android the phone's share sheet
offers وقت. Share a message from WhatsApp (or anything else) into it and the
sentence lands in the box already resolved. The same route is a plain link:
`?text=...` pre-fills the box, which is what the app's long-press shortcuts use.

### Today's sun times

Under the answer, the app shows today's Fajr, Dhuhr, Asr, Maghrib and Isha for the
selected timezone's city, computed by the same solar code the parser uses for
`بعد المغرب`, with the next one highlighted. Tapping a row resolves it, so the
numbers and the phrase can never disagree.

Every answer still comes with **ضيفه للتقويم**: an `.ics` file built on the device
for the resolved time, with the sentence you typed as the title and the assumption
that decided the time in the event's note, so the reason is still there when the
reminder fires a week later.

### What it needs from the network

Nothing, and no key of any kind. The parser is deterministic, offline and
dependency-free, and a free-tier key that runs out would make the app worse than
no key at all. There is no model call, no account and no server; the app is static
files on GitHub Pages.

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

74 tests, including the phrases people actually use, the ambiguity rules, and DST on both sides of the year.

`index.html` imports `waqt.mjs`, so there is one engine and a change to it reaches the page without being copied; the page code that follows the import is the demo itself.

## License

MIT.

## Changes

### 0.3.0

The app became a prayer app, and the engine became one file:

- **The next prayer is the screen.** Name, time, countdown, then today's five times. The parser moved underneath it.
- **The city is a setting**, 48 cities with coordinates and a named convention, so the times are only wrong for a place that is not listed. Verified against published timings for Alexandria in December and July and for Makkah and Istanbul.
- **Arabic and English**, with the language as data.
- **One engine.** `index.html` imports `waqt.mjs` instead of carrying a copy, and the import carries a version so a cached engine can never pair with a newer page. The service worker now goes to the network first for the page and the engine, and keeps only the icons in a cache-first path.
- **Four parser fixes, all measured:** `الأسبوع الجاي يوم الحد` said on a Saturday was returning tomorrow instead of the 20th (weeks start on Saturday, and the weekday now lands inside next week); `قابلني الجمعة الجاية الساعة ٥` returned five in the morning because a meeting verb now reads as evening, scoped to its own clause so a second clause in the same sentence keeps its own hour; `فكرني قبل ما أنام` returned nothing and now resolves to 23:00 with the assumption stated, along with `بعد ما أصحى` and `الصبح بدري`; and a sentence the parser cannot read now offers three tappable examples instead of a dead end.
- Coverage over the 24 everyday sentences in `tools/coverage.mjs`: **24 of 24 resolve**, up from 21 solid, with the three wrong answers above corrected.

### 0.2.0

The page became an app, with no new dependency and no network call:

- **It installs.** `manifest.webmanifest` and a service worker cache the page, the manifest and the four icons, so it opens from the home screen in its own window with no network. The app still works in a tab, and `index.html` still opens from the filesystem.
- **It remembers.** The last sentence, the timezone, the last eight sentences and the reminders live in `localStorage`; a reload restores the sentence instead of showing an example.
- **Prayer first.** The next prayer, its time and the countdown are the opening screen; today's five times sit under it with the next one marked. The city is a setting with 48 cities, each with its own coordinates and convention, and the convention is named on the screen.
- **Two languages**, Arabic and English, chosen with one button and remembered. Adding a third is a new entry in the text table, not a new code path.
- **فكرني.** A resolved time can be kept as a reminder with a live countdown and a device notification. A closed app cannot be woken by a timer in any browser, so the card says so and carries the `.ics` button, which is the path that fires with the app closed.
- **المنبه.** On Android the resolved time becomes a `SET_ALARM` intent: the clock app opens pre-filled and the person confirms a real system alarm. Where no app answers the intent, `browser_fallback_url` returns to the page with `?noalarm=1` and the app says to use the calendar file.
- **Share into وقت.** A share target in the manifest, and `?text=...` as the same route without it, so a sentence can arrive from another app.
- **Today's sun times** for the selected city, from the same solar code the parser uses for `بعد المغرب`, each row tappable.
- The last eight sentences re-resolve against now when you tap them, so `بكرة` saved yesterday means tomorrow.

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
