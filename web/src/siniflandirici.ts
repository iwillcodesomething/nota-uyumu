// EK3 X2 (K-043): ses türü sınıflandırıcısının ağırlık dosyası. Android'deki varlığın kendisi (scripts/mn04_disa_aktar.py
// üretir); Vite onu pakete ayrı bir dosya olarak koyar, service worker çevrimdışı için önbelleğe alır. Okuma aynı kökendeki
// paket dosyasıdır, dış ağ çağrısı değildir (R-1; scripts/uyum/ag-izinli.txt). Çekirdeğe (SesTuruSiniflandirici) Kotlin
// ByteArray olarak, yani Int8Array verilir.
import mn04Url from '../../app/src/main/assets/siniflandirici/mn04.bin?url'

let bekleyen: Promise<Int8Array> | null = null

/** Ağırlık baytları; bir kez okunur. Okunamazsa hata fırlatır (bir sonraki çağrı yeniden dener). */
export function siniflandiriciAgirligi(): Promise<Int8Array> {
  bekleyen ??= (async () => {
    const r = await fetch(mn04Url)
    if (!r.ok) throw new Error(`mn04.bin ${r.status}`) // çağıran kullanıcı iletisini metinler.ts'ten verir
    return new Int8Array(await r.arrayBuffer())
  })().catch((e: unknown) => { bekleyen = null; throw e })
  return bekleyen
}
