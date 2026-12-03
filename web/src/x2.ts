// EK3 X2 (K-045): Söyle sonrası ölçüm. Kural çekirdekte (SoyleSonrasiOlcum, ayar X2Ayar; Android'deki ağır işle aynı kod).
// Burada yalnız ses ve (kapı açıkken) sınıflandırıcı ağırlığı verilir. Ağırlık yükleyicisi dinamik import'la ve yalnız kapı
// açıkken yüklenir: kapı kapalıyken 3,9 MB'lık dosya ne okunur ne belleğe girer. Ağ yok (aynı köken paket dosyası, R-1).
import { x2Ayari, type Calisma } from './core'

interface X2Ayari { yenidenOlcer: boolean; kapiAcik: boolean; perdeKaynagi: string }

const AYAR = JSON.parse(x2Ayari()) as X2Ayari

/** Oturum sesi tutulmalı mı (Söyle sonrası yeniden ölçüm için). Varsayılan ayarda false: davranış X2 öncesiyle aynı. */
export const x2KayitGerekir: boolean = AYAR.yenidenOlcer

/**
 * Canlı ölçümlerin yerine kayıttan ölçülenleri koyar (ayar istemiyorsa ya da kayıt yoksa bir şey yapmaz). Ağırlık
 * okunamazsa kapısız ölçülür (Android'deki "yuklenemedi" yolu). Dönen: yeniden ölçülen kare sayısı ya da -1.
 */
export async function soyleSonrasiOlc(calisma: Calisma, kayit: { veri: Float32Array; hiz: number; baslangicSn: number } | null): Promise<number> {
  if (!AYAR.yenidenOlcer || !kayit) return -1
  let agirlik: Int8Array | null = null
  if (AYAR.kapiAcik) {
    try {
      const { siniflandiriciAgirligi } = await import('./siniflandirici')
      agirlik = await siniflandiriciAgirligi()
    } catch { agirlik = null }
  }
  return calisma.soyleSonrasiOlc(kayit.veri, kayit.hiz, kayit.baslangicSn, agirlik)
}
