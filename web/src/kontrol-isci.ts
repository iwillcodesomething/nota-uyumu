// v5 F4: Kontrol analizinin Web Worker'ı (x2-isci.ts düzeni). Kotlin/JS çekirdeği burada ayrıca yüklenir (aynı kökten dosya;
// ağ çağrısı yok, R-1). Girdi ve çıktı kontrol.ts'teki KontrolIstegi / KontrolYaniti; ilerleme iletileri ana iş parçacığına gider.
import { kontrolEt } from './cekirdek/nota-uyumu-core.mjs'
import type { KontrolIstegi, KontrolYaniti } from './kontrol'

self.onmessage = (e: MessageEvent<KontrolIstegi>) => {
  const d = e.data
  try {
    const sonuc = kontrolEt(d.notaJson, d.eserId, d.parti, d.kaynak, d.ses, d.ornekleme, d.baslangicOlcusu, d.mutlak,
      (adim: string, oran: number) => { self.postMessage({ id: d.id, adim, oran } satisfies KontrolYaniti) })
    self.postMessage({ id: d.id, sonuc } satisfies KontrolYaniti)
  } catch (err) {
    self.postMessage({ id: d.id, hata: String(err) } satisfies KontrolYaniti)
  }
}
