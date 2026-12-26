/* One player per book page.

   Two kinds of book:
   - our own narration is ONE file with chapters inside it, so the chapter list
     seeks inside that file and never swaps its source;
   - a LibriVox book is a file per part, so the list swaps the source.
   Both are driven from the same <details class="chaps"> list, so a book with
   263 parts still loads as one page and plays one file at a time. */
(function () {
  var audio = document.getElementById('a') || document.querySelector('audio');
  if (!audio) return;

  // A play is not a page view. Tell the counter once per page load, the first
  // time someone actually starts the audio. (Podcast apps fetch the file
  // directly and are not counted here.)
  var counted = false;
  audio.addEventListener('play', function () {
    if (counted) return;
    counted = true;
    try {
      fetch('https://nabta-scores.qkkqjk.workers.dev/play?g=shelf-plays', {
        method: 'POST', keepalive: true
      }).catch(function () {});
    } catch (e) {}
  });

  var list = document.querySelector('details.chaps ol');
  if (!list) return;
  var btns = [].slice.call(list.querySelectorAll('button[data-src], button[data-start]'));
  if (!btns.length) return;
  var now = document.getElementById('now');
  var slug = (location.pathname.match(/\/library\/b\/([^/]+)\//) || [])[1] || 'book';
  var key = 'shelf:' + slug;
  var single = !btns[0].hasAttribute('data-src');
  var cur = -1;

  function titleOf(b) {
    var t = b.querySelector('.t');
    return t ? t.textContent : (b.getAttribute('data-title') || '');
  }

  function paint() {
    btns.forEach(function (b, i) { b.setAttribute('aria-current', i === cur ? 'true' : 'false'); });
    if (now && cur > -1) {
      now.textContent = (single ? 'Chapter ' : 'Playing part ') + (cur + 1) + ' of ' + btns.length +
        ' \u00b7 ' + titleOf(btns[cur]);
    }
  }

  function startOf(i) {
    return parseFloat(btns[i].getAttribute('data-start') || '0');
  }

  function play(i, autoplay) {
    if (i < 0 || i >= btns.length) return;
    cur = i;
    if (single) {
      try { audio.currentTime = startFor(i, lang); } catch (e) {}
      try { localStorage.setItem(key, String(Math.round(startFor(i, lang)))); } catch (e) {}
    } else {
      audio.src = btns[i].getAttribute('data-src');
      audio.load();
      try { localStorage.setItem(key, String(i)); } catch (e) {}
    }
    paint();
    if (autoplay !== false) {
      var p = audio.play();
      if (p && p.catch) p.catch(function () {});
    }
  }

  list.addEventListener('click', function (e) {
    var b = e.target.closest ? e.target.closest('button[data-src], button[data-start]') : null;
    if (!b) return;
    e.preventDefault();
    var i = parseInt(b.getAttribute('data-i'), 10);
    if (i === cur) { if (audio.paused) audio.play(); else audio.pause(); return; }
    play(i, true);
  });

  if (single) {
    // language: the same chapter, in the other recording. Captions follow.
    var langBtns = [].slice.call(document.querySelectorAll('.langswitch button[data-lang]'));
    var lang = 'en';
    langBtns.forEach(function (b) { if (b.getAttribute('aria-pressed') === 'true') lang = b.getAttribute('data-lang'); });

    function startFor(i, lg) {
      var v = btns[i].getAttribute('data-start-' + lg);
      return parseFloat(v || btns[i].getAttribute('data-start') || '0');
    }

    function captionsFor(lg) {
      var tracks = audio.textTracks || [];
      var wasOn = false;
      for (var j = 0; j < tracks.length; j++) if (tracks[j].mode === 'showing') wasOn = true;
      for (var k = 0; k < tracks.length; k++) {
        var el = tracks[k];
        var code = (el.language || '').toLowerCase();
        if (code === lg) el.mode = wasOn ? 'showing' : 'hidden';
        else el.mode = 'disabled';
      }
    }

    function setLang(lg, btn) {
      if (lg === lang) return;
      var wasPlaying = !audio.paused;
      var i = cur > -1 ? cur : 0;
      lang = lg;
      langBtns.forEach(function (b) { b.setAttribute('aria-pressed', b === btn ? 'true' : 'false'); });
      audio.src = btn.getAttribute('data-src');
      audio.load();
      var seek = function () {
        audio.removeEventListener('loadedmetadata', seek);
        try { audio.currentTime = startFor(i, lg); } catch (e) {}
        captionsFor(lg);
        sync();
      };
      audio.addEventListener('loadedmetadata', seek);
      if (wasPlaying) { var p = audio.play(); if (p && p.catch) p.catch(function () {}); }
    }

    langBtns.forEach(function (b) {
      b.addEventListener('click', function (e) { e.preventDefault(); setLang(b.getAttribute('data-lang'), b); });
    });

    var sync = function () {
      var t = audio.currentTime, i = 0;
      for (var k = 0; k < btns.length; k++) if (startFor(k, lang) <= t + 0.25) i = k;
      if (i !== cur) { cur = i; paint(); }
    };
    audio.addEventListener('timeupdate', sync);
    audio.addEventListener('loadedmetadata', sync);
    try {
      var at = parseInt(localStorage.getItem(key) || '0', 10);
      if (at > 0) {
        audio.addEventListener('loadedmetadata', function once() {
          audio.removeEventListener('loadedmetadata', once);
          try { audio.currentTime = at; } catch (e) {}
          sync();
        });
      }
    } catch (e) {}
    paint();
    return;
  }

  audio.addEventListener('ended', function () { if (cur + 1 < btns.length) play(cur + 1, true); });

  try {
    var saved = parseInt(localStorage.getItem(key) || '-1', 10);
    if (saved > 0 && saved < btns.length) play(saved, false);
  } catch (e) {}
})();
