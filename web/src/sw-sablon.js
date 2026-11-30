// Nota Uyumu service worker. Uygulama dosyalarını önbelleğe alır; eserler ve paketler IndexedDB'dedir.
// Hiçbir şey sunucuya gönderilmez.
const SURUM = 'nu-__SURUM__'
const DOSYALAR = __DOSYALAR__

self.addEventListener('install', (e) => {
  e.waitUntil(caches.open(SURUM).then((c) => c.addAll(DOSYALAR)).then(() => self.skipWaiting()))
})

self.addEventListener('activate', (e) => {
  e.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k.startsWith('nu-') && k !== SURUM).map((k) => caches.delete(k))))
      .then(() => self.clients.claim()),
  )
})

self.addEventListener('fetch', (e) => {
  const req = e.request
  if (req.method !== 'GET' || new URL(req.url).origin !== self.location.origin) return
  e.respondWith(
    caches.match(req, { ignoreSearch: true, ignoreVary: true }).then((hit) => {
      if (hit) return hit
      return fetch(req).catch(() => (req.mode === 'navigate' ? caches.match('./') : Response.error()))
    }),
  )
})
