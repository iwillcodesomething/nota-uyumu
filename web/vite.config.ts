import { defineConfig, type Plugin } from 'vite'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

/**
 * Çevrimdışı çalışma için service worker: derlemede üretilen bütün dosyaların listesi sw.js'e yazılır.
 * İlk açılışta hepsi önbelleğe alınır; sonra uygulama internetsiz açılır. (bkz. docs/KARARLAR.md K-009)
 */
function serviceWorker(): Plugin {
  return {
    name: 'nota-uyumu-sw',
    apply: 'build',
    generateBundle(_, bundle) {
      const files = Object.keys(bundle).filter((f) => !f.endsWith('.map'))
      const assets = ['./', ...files.map((f) => './' + f), './manifest.webmanifest', './ikon-192.png', './ikon-512.png', './apple-touch-icon.png', './ikon-maskable-512.png', './lisanslar.txt']
      const version = Date.now().toString(36)
      const src = readFileSync(resolve(__dirname, 'src/sw-sablon.js'), 'utf8')
        .replace('__SURUM__', version)
        .replace('__DOSYALAR__', JSON.stringify(assets))
      this.emitFile({ type: 'asset', fileName: 'sw.js', source: src })
      // AGPL: lisanslar ve kaynak kodu bağlantısı uygulamanın içinden okunabilsin
      const notices = readFileSync(resolve(__dirname, '../THIRD_PARTY_NOTICES.md'), 'utf8')
      this.emitFile({ type: 'asset', fileName: 'lisanslar.txt', source:
        'Nota Uyumu — GNU AGPL-3.0\nKaynak kodu: https://github.com/iwillcodesomething/nota-uyumu\n\n' + notices })
    },
  }
}

export default defineConfig({
  base: './',
  build: { target: 'es2020', assetsInlineLimit: 0, sourcemap: false },
  plugins: [serviceWorker()],
  // Sürüm package.json'dan; sürüm notlarının tek kaynağı Android varlığı (app/src/main/assets/yenilikler.txt)
  define: { __SURUM__: JSON.stringify(JSON.parse(readFileSync(resolve(__dirname, 'package.json'), 'utf8')).version) },
  server: { port: 5173 },
})
