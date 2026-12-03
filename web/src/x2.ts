// EK3 X2 (K-045): Söyle sonrası ölçüm. Kural çekirdekte (SoyleSonrasiOlcum, ayar X2Ayar; Android'deki ağır işle aynı kod).
// Burada yalnız ses ve (kapı açıkken) sınıflandırıcı ağırlığı verilir. Ağırlık yükleyicisi dinamik import'la ve yalnız kapı
// açıkken yüklenir: kapı kapalıyken 3,9 MB'lık dosya ne okunur ne belleğe girer. Ağ yok (aynı köken paket dosyası, R-1).
// Zincir bir Web Worker'da (x2-isci.ts) koşar: 60 sn'lik kayıtta ana iş parçacığında ~18 sn donma olurdu. Worker
// kurulamazsa ya da hata verirse aynı işlev ana iş parçacığında koşar; iki durumda da çağıran bekleme göstergesi gösterir.
import { soyleSonrasiKareler, x2Ayari, type Calisma } from './core'

interface X2Ayari { yenidenOlcer: boolean; kapiAcik: boolean; perdeKaynagi: string }
/**
 * Test kancası (Android'deki IsKancalari.x2Ayar karşılığı): sayfa betiklerinden önce `__NU_X2_TEST_AYARI__` konursa
 * ürün ayarının (X2Ayar.URUN) yerine geçer. Uygulama kendisi hiçbir zaman koymaz.
 */
type X2TestAyari = Partial<Pick<X2Ayari, 'kapiAcik' | 'perdeKaynagi'>>

const TEST_AYARI = (globalThis as { __NU_X2_TEST_AYARI__?: X2TestAyari }).__NU_X2_TEST_AYARI__
const AYAR: X2Ayari = (() => {
  const urun = JSON.parse(x2Ayari()) as X2Ayari
  if (!TEST_AYARI) return urun
  const a = { ...urun, ...TEST_AYARI }
  return { ...a, yenidenOlcer: a.kapiAcik || a.perdeKaynagi !== 'YIN' }
})()
/** Çekirdeğe giden ayar: boş = ürün ayarı. */
const AYAR_JSON = TEST_AYARI ? JSON.stringify({ kapiAcik: AYAR.kapiAcik, perdeKaynagi: AYAR.perdeKaynagi }) : ''

/** Oturum sesi tutulmalı mı (Söyle sonrası yeniden ölçüm için). Varsayılan ayarda false: davranış X2 öncesiyle aynı. */
export const x2KayitGerekir: boolean = AYAR.yenidenOlcer

export interface X2Kayit { veri: Float32Array; hiz: number; baslangicSn: number }
/** Oturumun notası (Calisma kurucusuna verilenler); worker aynı notayı kurar. */
export interface X2Girdi { notaJson: string; lineId: string; tempoYuzde: number }
export interface X2Istek extends X2Girdi { id: number; veri: Float32Array; hiz: number; baslangicSn: number; agirlik: Int8Array | null; ayarJson: string }
export type X2Yanit = { id: number; kareler: Float64Array; hata?: undefined } | { id: number; kareler?: undefined; hata: string }

/** Bu oturumda Söyle sonrası ölçüm yapılacak mı (çağıran bekleme göstergesini buna göre gösterir). */
export function soyleSonrasiGerekir(calisma: Calisma, kayit: X2Kayit | null): kayit is X2Kayit {
  return AYAR.yenidenOlcer && !!kayit && kayit.veri.length > 0 && calisma.hedefliMi()
}

let isci: Worker | null | undefined // undefined: henüz denenmedi; null: kurulamadı ya da çöktü (bir daha denenmez)
let sonId = 0
/** Son ölçümün nerede koştuğu ('worker' | 'ana'); yalnız testler okur (body data-x2). */
export let sonYol: 'worker' | 'ana' | '' = ''

function isciAl(): Worker | null {
  if (isci !== undefined) return isci
  try {
    isci = typeof Worker === 'undefined' ? null : new Worker(new URL('./x2-isci.ts', import.meta.url), { type: 'module' })
  } catch { isci = null }
  return isci
}

/** Worker'da ölçer; worker yoksa, yüklenemezse ya da hata verirse reddeder (çağıran ana iş parçacığına düşer). */
function isciyleOlc(istek: X2Istek): Promise<Float64Array> {
  return new Promise((ok, red) => {
    const w = isciAl()
    if (!w) return red(new Error('worker yok'))
    const birak = () => { w.removeEventListener('message', mesaj); w.removeEventListener('error', hata); w.removeEventListener('messageerror', hata) }
    const mesaj = (e: MessageEvent<X2Yanit>) => {
      if (e.data?.id !== istek.id) return
      birak()
      if (e.data.kareler) ok(e.data.kareler); else red(new Error(e.data.hata))
    }
    // Modül yüklenemedi ya da worker çöktü: bu worker bir daha kullanılmaz
    const hata = (e: Event) => { e.preventDefault(); birak(); w.terminate(); isci = null; red(new Error('worker')) }
    w.addEventListener('message', mesaj)
    w.addEventListener('error', hata)
    w.addEventListener('messageerror', hata)
    // Ses ve ağırlık kopyalanır (aktarılmaz): worker düşerse ana iş parçacığı aynı girdiyle ölçer, ağırlık önbellekte kalır
    w.postMessage(istek)
  })
}

/** Göstergenin boyanması için ana iş parçacığını kısa bir süre bırakır (ana iş parçacığında ölçmeden önce). */
const boyansin = () => new Promise<void>((r) => setTimeout(r, 50))

/**
 * Canlı ölçümlerin yerine kayıttan ölçülenleri koyar (ayar istemiyorsa ya da kayıt yoksa bir şey yapmaz). Ağırlık
 * okunamazsa kapısız ölçülür (Android'deki "yuklenemedi" yolu). Dönen: yeniden ölçülen kare sayısı ya da -1.
 */
export async function soyleSonrasiOlc(calisma: Calisma, kayit: X2Kayit | null, girdi: X2Girdi): Promise<number> {
  if (!soyleSonrasiGerekir(calisma, kayit)) return -1
  let agirlik: Int8Array | null = null
  if (AYAR.kapiAcik) {
    try {
      const { siniflandiriciAgirligi } = await import('./siniflandirici')
      agirlik = await siniflandiriciAgirligi()
    } catch { agirlik = null }
  }
  const istek: X2Istek = { ...girdi, id: ++sonId, veri: kayit.veri, hiz: kayit.hiz, baslangicSn: kayit.baslangicSn, agirlik, ayarJson: AYAR_JSON }
  let kareler: Float64Array
  try {
    kareler = await isciyleOlc(istek)
    sonYol = 'worker'
  } catch {
    await boyansin()
    kareler = soyleSonrasiKareler(istek.notaJson, istek.lineId, istek.tempoYuzde, istek.veri, istek.hiz, istek.baslangicSn, istek.agirlik, istek.ayarJson)
    sonYol = 'ana'
  }
  return calisma.soyleSonrasiKareleriKoy(kareler)
}
