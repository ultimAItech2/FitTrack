// The web version of FitTrack has been retired. Browsers that installed its
// offline service worker fetch this file on their next visit: it removes the
// cached app and itself, then reloads open pages so they show the notice page
// (which offers the data still stored in the browser as a backup file).
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', (event) => {
  event.waitUntil(
    (async () => {
      for (const key of await caches.keys()) await caches.delete(key);
      await self.registration.unregister();
      for (const client of await self.clients.matchAll({ type: 'window' })) client.navigate(client.url);
    })(),
  );
});
