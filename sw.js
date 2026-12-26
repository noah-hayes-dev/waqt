/* وقت — waqt service worker.
 *
 * The whole app is one page plus its icons, so the shell is small and the
 * cache is the app. Nothing here talks to a server, and nothing is tracked.
 */

const CACHE = 'waqt-v13';
const SHELL = [
  './',
  './index.html',
  './waqt.mjs?v=0.4.1',
  './manifest.webmanifest',
  './icon-192.png',
  './icon-512.png',
  './maskable-512.png',
  './apple-touch-icon.png',
  './films/',
  './films/meditations/',
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE)
      .then((cache) => cache.addAll(SHELL))
      .then(() => self.skipWaiting())
      .catch(() => self.skipWaiting())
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
  const request = event.request;
  if (request.method !== 'GET') return;

  let url;
  try { url = new URL(request.url); } catch (_) { return; }
  if (url.origin !== self.location.origin) return;

  // The shelf runs its own worker, scoped to /waqt/library/. Leave the library
  // and the book pages out of the tool's cache entirely.
  if (url.pathname.startsWith('/waqt/library/') || url.pathname.startsWith('/waqt/e/')) return;

  if (request.mode === 'navigate') {
    event.respondWith(
      fetch(request)
        .then((response) => {
          const copy = response.clone();
          // Cache the page under its own address. Storing every navigation as
          // './index.html' would serve the films page as the tool the next time
          // the tool is opened without a connection.
          caches.open(CACHE).then((cache) => cache.put(request, copy)).catch(() => {});
          return response;
        })
        .catch(() => caches.match(request).then((hit) => hit || caches.match('./index.html')).then((hit) => hit || caches.match('./')))
    );
    return;
  }

  // Icons are immutable enough to serve from the cache. The page and the engine
  // are not: a cached engine paired with a newer page is exactly the kind of
  // half-updated app that fails in ways nobody can explain. Those go to the
  // network first and fall back to the cache only when the network is gone.
  const cacheFirst = /\.(png|svg|ico)$/.test(url.pathname);
  if (cacheFirst) {
    event.respondWith(
      caches.match(request).then((hit) => hit || fetch(request).then((response) => {
        const copy = response.clone();
        caches.open(CACHE).then((cache) => cache.put(request, copy)).catch(() => {});
        return response;
      }))
    );
    return;
  }

  event.respondWith(
    fetch(request).then((response) => {
      const copy = response.clone();
      caches.open(CACHE).then((cache) => cache.put(request, copy)).catch(() => {});
      return response;
    }).catch(() => caches.match(request))
  );
});

self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  event.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((list) => {
      for (const client of list) {
        if ('focus' in client) return client.focus();
      }
      if (self.clients.openWindow) return self.clients.openWindow('./');
    })
  );
});
