import { defineConfig, type Plugin } from 'vite'
import { existsSync, readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { M } from './src/metinler'

const KAYNAK = 'https://github.com/iwillcodesomething/nota-uyumu'

/**
 * Uygulama bildirimi (manifest). Metinler src/metinler.ts'ten gelir; arayüz metinlerinin tek kaynağı odur
 * (docs/UYUM-GOREVI.md §3). Renkler tasarim/tokens.json'un aydınlık zemini.
 */
const manifest = {
  id: './',
  name: M.uygulama.ad,
  short_name: M.uygulama.ad,
  description: M.uygulama.aciklama,
  lang: 'tr',
  dir: 'ltr',
  start_url: './',
  scope: './',
  display: 'standalone',
  orientation: 'portrait',
  background_color: '#F6F7F9',
  theme_color: '#F6F7F9',
  categories: ['music', 'education'],
  icons: [
    { src: 'ikon-192.png', sizes: '192x192', type: 'image/png', purpose: 'any' },
    { src: 'ikon-512.png', sizes: '512x512', type: 'image/png', purpose: 'any' },
    { src: 'ikon-maskable-512.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' },
  ],
  // Görev 6 D3: uygulama bir Koro Paketi ile açılabilir. Android'de ana ekrana eklenmiş uygulama paylaşım listesinde
  // çıkar (WhatsApp → Paylaş → Nota Uyumu; sw-sablon.js dosyayı alır); masaüstünde dosya ilişkilendirmesi (launchQueue).
  share_target: {
    action: './paylas-al', method: 'POST', enctype: 'multipart/form-data',
    params: { files: [{ name: 'paket', accept: ['.notauyumu', '.nuk', 'application/zip', 'application/octet-stream', 'application/x-zip-compressed'] }] },
  },
  file_handlers: [{ action: './', accept: { 'application/x-notauyumu': ['.notauyumu', '.nuk'] } }],
  launch_handler: { client_mode: 'focus-existing' },
}

/** index.html'deki %nu:...% yer tutucularını ve manifest'i metin modülünden doldurur (geliştirme ve derleme). */
function metinler(): Plugin {
  const yerTutucu: Record<string, string> = { ad: M.uygulama.ad, sayfaAciklamasi: M.uygulama.sayfaAciklamasi }
  const json = JSON.stringify(manifest, null, 2)
  return {
    name: 'nota-uyumu-metinler',
    transformIndexHtml(html) {
      return html.replace(/%nu:(\w+)%/g, (_, k: string) => {
        if (!(k in yerTutucu)) throw new Error(`index.html: bilinmeyen metin ${k}`)
        return yerTutucu[k].replace(/&/g, '&amp;').replace(/"/g, '&quot;').replace(/</g, '&lt;')
      })
    },
    configureServer(server) {
      server.middlewares.use((req, res, next) => {
        if (!req.url?.endsWith('/manifest.webmanifest')) return next()
        res.setHeader('Content-Type', 'application/manifest+json'); res.end(json)
      })
    },
    generateBundle() {
      this.emitFile({ type: 'asset', fileName: 'manifest.webmanifest', source: json })
    },
  }
}

/**
 * Çevrimdışı çalışma için service worker: derlemede üretilen bütün dosyaların listesi sw.js'e yazılır.
 * İlk açılışta hepsi önbelleğe alınır; sonra uygulama internetsiz açılır. (bkz. docs/hafiza/KARARLAR.md K-009)
 */
function serviceWorker(): Plugin {
  return {
    name: 'nota-uyumu-sw',
    apply: 'build',
    generateBundle(_, bundle) {
      const files = Object.keys(bundle).filter((f) => !f.endsWith('.map'))
      // Örnek eser (≈3 KB, CI'da public/'e kopyalanır) da önbelleğe girer: "Örnek eseri aç" internetsiz de çalışsın
      const ornek = existsSync(resolve(__dirname, 'public/ornek.nuk')) ? ['./ornek.nuk'] : []
      // Set: aynı adres iki kez olursa cache.addAll reddeder (manifest metinler() eklentisinden pakete girer)
      const assets = [...new Set(['./', ...files.map((f) => './' + f), './manifest.webmanifest', './ikon-192.png', './ikon-512.png', './apple-touch-icon.png', './ikon-maskable-512.png', './lisanslar.txt', ...ornek])]
      const version = Date.now().toString(36)
      const src = readFileSync(resolve(__dirname, 'src/sw-sablon.js'), 'utf8')
        .replace('__SURUM__', version)
        .replace('__DOSYALAR__', JSON.stringify(assets))
      this.emitFile({ type: 'asset', fileName: 'sw.js', source: src })
      // AGPL: lisanslar ve kaynak kodu bağlantısı uygulamanın içinden okunabilsin
      const notices = readFileSync(resolve(__dirname, '../THIRD_PARTY_NOTICES.md'), 'utf8')
      this.emitFile({ type: 'asset', fileName: 'lisanslar.txt', source: M.uygulama.lisansBasligi(KAYNAK) + notices })
    },
  }
}

export default defineConfig({
  base: './',
  build: { target: 'es2020', assetsInlineLimit: 0, sourcemap: false },
  // EK3 X2: Söyle sonrası ölçümün Web Worker'ı (src/x2-isci.ts) ES modülü olarak paketlenir (Kotlin/JS çekirdeği .mjs)
  worker: { format: 'es' },
  // metinler() önce: manifest.webmanifest sw.js'in dosya listesindedir
  plugins: [metinler(), serviceWorker()],
  // Sürüm package.json'dan; sürüm notlarının tek kaynağı Android varlığı (app/src/main/assets/yenilikler.txt)
  define: {
    __SURUM__: JSON.stringify(JSON.parse(readFileSync(resolve(__dirname, 'package.json'), 'utf8')).version),
    // GOREV-7 B1: Lisanslar penceresindeki kaynak kodu bağlantısı bu sürümün etiketine gider (CI verir)
    __KAYNAK_ETIKETI__: JSON.stringify(process.env.KAYNAK_ETIKETI || 'main'),
  },
  server: { port: 5173 },
})
