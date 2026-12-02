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

// Görev 6 D3: paylaşım hedefi (manifest share_target). WhatsApp'tan "Paylaş → Nota Uyumu" ile gelen paket bu
// cihazdaki geçici önbelleğe konur, sayfa ?paylasilan ile açılır ve paketi oradan alır (ui.ts gelenPaket). Ağ yok.
const PAYLASILAN = 'paylasilan'
self.addEventListener('fetch', (e) => {
  const req = e.request
  const url = new URL(req.url)
  if (req.method !== 'POST' || url.origin !== self.location.origin || !url.pathname.endsWith('/paylas-al')) return
  e.respondWith((async () => {
    try {
      const f = (await req.formData()).get('paket')
      if (f && typeof f !== 'string') {
        const c = await caches.open(PAYLASILAN)
        await c.put('paket', new Response(f, { headers: { 'x-ad': encodeURIComponent(f.name || 'paket.notauyumu') } }))
      }
    } catch { /* bozuk istek: sayfa paketsiz açılır */ }
    return Response.redirect(new URL('./?paylasilan=1', self.location).href, 303)
  })())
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
