// EK2 E4 (web/PWA): Dinle için kilit ekranı ve bildirim denetimleri (Media Session API). Tarayıcı izin verdiği sürece
// (Android Chrome, iOS Safari 15+, masaüstü) kilit ekranında eser adı, oynat/duraklat ve bir ölçü geri/ileri görünür.
// Arka planda çalma tarayıcıya bağlıdır (iOS'ta sınırlı; docs/PLATFORM-SINIRLARI.md). Söyle'de kullanılmaz: iOS'ta
// arka planda mikrofon yok.

export type MedyaEylemleri = {
  oynat: () => void
  duraklat: () => void
  /** Bir ölçü ileri (+1) ya da geri (-1). */
  olcuAtla: (fark: number) => void
  durdur: () => void
}

/** Kaydedilen eylemler (testler okur). */
export const MEDYA_EYLEMLERI = ['play', 'pause', 'stop', 'previoustrack', 'nexttrack', 'seekbackward', 'seekforward'] as const

/** Media Session'ı kurar; dönen işlev denetimleri kaldırır. Tarayıcı desteklemiyorsa hiçbir şey yapmaz. */
export function medyaOturumuKur(baslik: string, parti: string, e: MedyaEylemleri): () => void {
  const ms = (navigator as Navigator & { mediaSession?: MediaSession }).mediaSession
  if (!ms) return () => {}
  try {
    if (typeof MediaMetadata !== 'undefined') ms.metadata = new MediaMetadata({ title: baslik, artist: parti, album: 'Nota Uyumu' })
  } catch { /* eski tarayıcı */ }
  const isleyiciler: Record<(typeof MEDYA_EYLEMLERI)[number], () => void> = {
    play: () => { e.oynat(); ms.playbackState = 'playing' },
    pause: () => { e.duraklat(); ms.playbackState = 'paused' },
    stop: () => e.durdur(),
    previoustrack: () => e.olcuAtla(-1),
    nexttrack: () => e.olcuAtla(+1),
    seekbackward: () => e.olcuAtla(-1),
    seekforward: () => e.olcuAtla(+1),
  }
  for (const ad of MEDYA_EYLEMLERI) {
    try { ms.setActionHandler(ad, isleyiciler[ad]) } catch { /* bu eylem desteklenmiyor */ }
  }
  ms.playbackState = 'playing'
  return () => {
    for (const ad of MEDYA_EYLEMLERI) { try { ms.setActionHandler(ad, null) } catch { /* */ } }
    ms.playbackState = 'none'
    try { ms.metadata = null } catch { /* */ }
  }
}

/** iPhone/iPad (iPadOS masaüstü kimliğiyle de): tarayıcıda arka planda mikrofon yok. */
export function iosMu(): boolean {
  const ua = navigator.userAgent
  return /iPhone|iPad|iPod/.test(ua) || (/Macintosh/.test(ua) && navigator.maxTouchPoints > 1)
}

const IOS_NOTU = 'ios-ekran-notu'

/** iOS'ta Söyle ilk kez başlarken bir kez gösterilecek not var mı (gösterildi olarak işaretler). */
export function iosNotuGosterilsinMi(): boolean {
  if (!iosMu()) return false
  try {
    if (localStorage.getItem(IOS_NOTU)) return false
    localStorage.setItem(IOS_NOTU, '1')
  } catch { /* depolama kapalı: yine bir kez gösterilir */ }
  return true
}
