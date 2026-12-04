// Drop PWA — Service Worker
// Strategy:
//   - Pages (HTML navigations)       → Network-first, cached copy when offline
//   - Same-origin static (icons etc) → Cache-first
//   - CDN JS (pinned versions)        → Cache-first (URLs are versioned / immutable)
//   - Supabase API / Realtime         → Never touched (live data)
//   - Supabase Storage public images  → Cache-first, 7-day expiry
//
// Bump VERSION whenever this file's logic changes.

const VERSION = 'v3';
const SHELL_CACHE = 'drop-shell-' + VERSION;
const RUNTIME_CACHE = 'drop-runtime-' + VERSION;

// Relative to this file, so it also works when hosted under a sub-path
const SHELL_ASSETS = [
  'Drop.html',
  'manifest.json',
  'icons/icon-192.png',
  'icons/icon-512.png',
  'icons/icon-512-maskable.png',
  'icons/apple-touch-icon.png',
  'icons/favicon-32.png',
];

self.addEventListener('install', event => {
  event.waitUntil(
    caches.open(SHELL_CACHE).then(cache =>
      // Cache each asset on its own — one 404 must not break the whole install
      Promise.all(SHELL_ASSETS.map(u => cache.add(u).catch(() => null)))
    ).then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', event => {
  const keep = [SHELL_CACHE, RUNTIME_CACHE];
  event.waitUntil(
    caches.keys()
      .then(keys => Promise.all(keys.filter(k => keep.indexOf(k) === -1).map(k => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', event => {
  const request = event.request;
  if (request.method !== 'GET') return;

  const url = new URL(request.url);
  if (url.protocol !== 'http:' && url.protocol !== 'https:') return;

  // Supabase
  if (/supabase\.(co|in)$/.test(url.hostname) || url.pathname.indexOf('/rest/v1/') !== -1 ||
      url.pathname.indexOf('/realtime/') !== -1 || url.pathname.indexOf('/storage/v1/') !== -1) {
    if (url.pathname.indexOf('/storage/v1/object/public/') !== -1) {
      event.respondWith(cacheFirstWithExpiry(request, 7));
    }
    return; // everything else: straight to network
  }

  // Versioned CDN scripts
  if (url.hostname === 'cdn.jsdelivr.net' || url.hostname === 'unpkg.com') {
    event.respondWith(cacheFirst(request, RUNTIME_CACHE));
    return;
  }

  if (url.origin !== self.location.origin) return;

  // HTML pages → network-first so new deploys show up immediately
  const accept = request.headers.get('accept') || '';
  if (request.mode === 'navigate' || accept.indexOf('text/html') !== -1) {
    event.respondWith(networkFirst(request));
    return;
  }

  event.respondWith(cacheFirst(request, SHELL_CACHE));
});

async function networkFirst(request) {
  const cache = await caches.open(SHELL_CACHE);
  try {
    const response = await fetch(request);
    if (response && response.ok) cache.put(request, response.clone());
    return response;
  } catch (e) {
    const cached = await cache.match(request, { ignoreSearch: true });
    if (cached) return cached;
    const shell = await cache.match('Drop.html');
    if (shell) return shell;
    return new Response('Offline — please reconnect', {
      status: 503,
      headers: { 'Content-Type': 'text/plain; charset=utf-8' }
    });
  }
}

async function cacheFirst(request, cacheName) {
  const cache = await caches.open(cacheName);
  const cached = await cache.match(request);
  if (cached) return cached;
  const response = await fetch(request);
  if (response && response.ok) cache.put(request, response.clone());
  return response;
}

async function cacheFirstWithExpiry(request, maxAgeDays) {
  const cache = await caches.open(RUNTIME_CACHE);
  const cached = await cache.match(request);
  if (cached) {
    const date = cached.headers.get('date');
    if (!date || (Date.now() - new Date(date).getTime()) / 86400000 < maxAgeDays) return cached;
  }
  try {
    const response = await fetch(request);
    if (response && response.ok) cache.put(request, response.clone());
    return response;
  } catch (e) {
    return cached || new Response('Offline', { status: 503 });
  }
}
