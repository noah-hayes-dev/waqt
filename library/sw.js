/* The Open Shelf — service worker, scoped to /waqt/library/.
   The shell (the shelf home, its CSS, its icons) is precached so the shelf opens
   without a connection. Book pages and their parts are cached as they are read.
   Audio is never cached. */
const CACHE = 'shelf-v1';
const SHELL = [
  '/waqt/library/',
  '/waqt/assets/library.css',
  '/waqt/library/icons/icon-192.png',
  '/waqt/library/icons/icon-512.png',
  '/waqt/library/icons/apple-touch-icon.png'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE).then((c) => c.addAll(SHELL)).then(() => self.skipWaiting()).catch(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k !== CACHE).map((k) => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  const req = event.request;
  if (req.method !== 'GET') return;
  let url;
  try { url = new URL(req.url); } catch (_) { return; }
  if (url.origin !== self.location.origin) return;      // audio and links live elsewhere
  if (url.pathname.startsWith('/waqt/audio/')) return;  // never cache audio

  const isAsset = /\.(css|png|jpg|jpeg|ico|svg)$/.test(url.pathname);
  if (isAsset) {
    event.respondWith(
      caches.match(req).then((hit) => hit || fetch(req).then((res) => {
        const copy = res.clone();
        caches.open(CACHE).then((c) => c.put(req, copy)).catch(() => {});
        return res;
      }).catch(() => hit))
    );
    return;
  }

  // pages: network first, so a corrected page is never stale; cache as a fallback
  event.respondWith(
    fetch(req).then((res) => {
      const copy = res.clone();
      caches.open(CACHE).then((c) => c.put(req, copy)).catch(() => {});
      return res;
    }).catch(() => caches.match(req).then((hit) => hit || caches.match('/waqt/library/')))
  );
});
