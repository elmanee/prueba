const CACHE = 'gpago-shell-v2';
const SHELL = [
  '/',
  '/index.html',
  '/styles.css',
  '/editorial.css',
  '/app.js',
  '/api.js',
  '/manifest.json',
  '/offline.html',
  '/favicon.svg',
  '/node_modules/bootstrap-icons/font/bootstrap-icons.css',
];
self.addEventListener('install', event => event.waitUntil(caches.open(CACHE).then(cache => cache.addAll(SHELL))));
self.addEventListener('activate', event => event.waitUntil(caches.keys().then(keys => Promise.all(keys.filter(key => key !== CACHE).map(key => caches.delete(key))))));
self.addEventListener('fetch', event => {
  const url = new URL(event.request.url);
  if (url.origin !== self.location.origin || event.request.method !== 'GET') return;
  if (url.pathname.startsWith('/auth') || url.pathname.startsWith('/api/')) return;
  event.respondWith(fetch(event.request).catch(() => caches.match(event.request).then(hit => hit || caches.match('/offline.html'))));
});
