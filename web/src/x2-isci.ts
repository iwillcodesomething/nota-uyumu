// EK3 X2 (K-045): Söyle sonrası ölçümün Web Worker'ı. Kotlin/JS çekirdeği burada ayrıca yüklenir (aynı kökten paket
// dosyası; ağ çağrısı yok, R-1) ve zincir (SoyleSonrasiOlcum) ana iş parçacığını dondurmadan koşar. Girdi ve çıktı
// x2.ts'teki X2Istek / X2Yanit; ölçümler üçlü dizi olarak döner, Calisma.soyleSonrasiKareleriKoy ile oturuma geçer.
import { soyleSonrasiKareler } from './cekirdek/nota-uyumu-core.mjs'
import type { X2Istek, X2Yanit } from './x2'

self.onmessage = (e: MessageEvent<X2Istek>) => {
  const d = e.data
  let yanit: X2Yanit
  try {
    const kareler = soyleSonrasiKareler(d.notaJson, d.lineId, d.tempoYuzde, d.veri, d.hiz, d.baslangicSn, d.agirlik, d.ayarJson)
    yanit = { id: d.id, kareler }
    self.postMessage(yanit, { transfer: [kareler.buffer] })
  } catch (err) {
    yanit = { id: d.id, hata: String(err) }
    self.postMessage(yanit)
  }
}
