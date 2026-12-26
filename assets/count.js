/* Counts page loads and episode plays on our own worker. No cookies, no ids, no third party.
   Any URL carrying test=1 is not counted, so my own checks do not inflate the numbers. */
(function () {
  if (/[?&]test=1/.test(location.search)) return;
  var BASE = 'https://nabta-scores.qkkqjk.workers.dev';
  function hit(g) {
    try { fetch(BASE + '/play?g=' + encodeURIComponent(g), { method: 'POST', keepalive: true }).catch(function () {}); } catch (e) {}
  }
  hit('shelf-views');
  var m = /[?&]src=([a-z0-9-]{2,16})/.exec(location.search);
  var src = m ? m[1] : '';
  if (src) hit('view-' + src);
  var audio = document.getElementById('a') || document.querySelector('audio');
  if (!audio) return;
  audio.addEventListener('play', function () {
    var key = 'c:' + (audio.currentSrc || audio.src || '');
    try {
      if (sessionStorage.getItem(key)) return;
      sessionStorage.setItem(key, '1');
    } catch (e) {}
    hit('shelf-plays');
    if (src) hit('play-' + src);
  });
})();
