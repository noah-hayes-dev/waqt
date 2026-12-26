/* The shelf's own worker, scoped to the library so the tool's cache never fills
   with book pages. Audio is never cached: it is streamed from where it lives. */
(function () {
  if (!('serviceWorker' in navigator)) return;
  if (location.protocol !== 'https:' && location.hostname !== 'localhost' && location.hostname !== '127.0.0.1') return;
  navigator.serviceWorker.register('/waqt/library/sw.js', { scope: '/waqt/library/' }).catch(function () {});
})();
