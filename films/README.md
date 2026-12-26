# films

The films shelf on the Waqt site. Two hand-written pages, no build step, no
libraries, and no external requests until someone presses play.

- `index.html` — the shelf. One card per book film.
- `meditations/index.html` — the first film's page: the film, the book, the
  lines worth keeping, the six shorts, and the way back into the tool.
- `meditations/poster.jpg` — 1200×630, the link preview (`og:image`). Neither
  page loads it.

## Why it is built this way

The tool is the reason the site exists, so nothing here may slow it down. No
webfonts (system serif stack), no images above the fold (the poster plate is CSS
gradients), no analytics, no framework. Each page is about 15 KB of HTML and CSS
and one short script.

Video is embedded, never hosted: no storage or bandwidth bill, and the film
exists in both places the moment it goes up.

Playback is click-to-load. YouTube is not contacted until a play button is
pressed, so a reader who only reads the page downloads nothing from YouTube.

## Putting the film up

In `meditations/index.html`, the plate's play button:

```html
<button class="play" type="button" data-yt="" aria-label="Play the film" hidden>
```

Set `data-yt` to the video id. That is the whole change. The button appears, the
line under the plate disappears, and pressing the button swaps the poster for
the player in place. Also change the kicker at the top of the page from
`Film 01 · in production` to `Film 01`, and drop `In production` from the card
on the shelf.

## Putting a short up

Each short is a `<li class="short">` with a hidden `<button data-yt="">`. Set its
`data-yt` to the short's id. The row becomes tappable, a "Watch" label appears,
and tapping opens the vertical player inside the row. Nothing else changes.

## Adding the next book film

Copy `meditations/` to a new folder, replace the text, then add a card to
`films/index.html` pointing at it. Keep the shape: film first, then the book,
then the lines, then the shorts, then the way back to the tool.

## Checking a change

On a phone, not a desktop window:

1. The tool still loads and still resolves a sentence — type
   `فكرني بكرة الساعة ٧ ونص` and check it returns a time.
2. The `أفلام` row sits under the calendar row, and reads `Films / a film, a
   book, six shorts` when the tool is switched to English.
3. The shelf card opens the film page, and both back links return to the tool.
4. Load the site once, then go offline and reload. The tool must come up, and
   `/films/` must come up as itself, not as the tool.
5. With the network panel open on the film page, nothing is requested from
   anywhere else before a play button is pressed.

## Three things to keep true

1. Nothing goes on these pages before it exists on the channel: no page for a
   film that has not been made, no short that has not been published.
2. The line under the plate says only that the film plays here. It used to say
   it plays here the same day it goes to the channel; that promise is off until
   the first film has actually gone up in both places. Put it back after that.
3. Nothing on these pages may make a request on load. If a change adds a font,
   an image, or a script from somewhere else, it is the wrong change.

The service worker (`../sw.js`) caches navigations per address, so edits to
these pages appear on the next visit. Only a change to the precache list in
`sw.js` needs its `CACHE` version bumped.
