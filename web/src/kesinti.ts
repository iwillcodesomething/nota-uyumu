// GOREV-6 D5: çalışma sırasında dışarıdan gelen kesintiler (Android'deki SesKesintisi'nin web karşılığı).
// - Kulaklık çıkarıldı: bir ses aygıtı kayboldu (devicechange; aygıt listesi karşılaştırılır, yeni takılan aygıt
//   kesinti sayılmaz). Eşliksiz söylerken telefon zaten sustuğu için izlenmez.
// - Arama ya da başka bir uygulama sesi aldı: ses bağlamı bizim dışımızda durdu (iOS'ta "interrupted", Android'de
//   "suspended").
// - Sayfa arka plana geçti (arama ekranı, uygulama değişti): Android'deki onStop gibi çalışma durur.

export type KesintiNedeni = 'kulaklik' | 'arama' | 'gizlendi'

/** Ses aygıtı sayıları (giriş, çıkış). İzin verilince aygıt adları ve sayısı artabilir; azalması aygıt çıktı demektir. */
async function sesAygitlari(): Promise<[number, number]> {
  try {
    const l = await navigator.mediaDevices.enumerateDevices()
    return [l.filter((d) => d.kind === 'audioinput').length, l.filter((d) => d.kind === 'audiooutput').length]
  } catch { return [0, 0] }
}

/** Kesintileri izler; ilk kesintide [bildir] bir kez çağrılır. Dönen işlev izlemeyi bırakır. */
// EK2 E4: Dinle kilit ekranında sürer; gizlenme izlenmez (gizlenmeIzlensin: false). Bildirimden duraklatılınca ses
// bağlamını biz durdururuz; bu kesinti sayılmaz (duraklatildi).
export function kesintiIzle(c: AudioContext, secenek: { kulaklikIzlensin: boolean; gizlenmeIzlensin?: boolean; duraklatildi?: () => boolean }, bildir: (n: KesintiNedeni) => void): () => void {
  let bitti = false
  const gonder = (n: KesintiNedeni) => { if (!bitti) { birak(); bildir(n) } }
  let onceki: Promise<[number, number]> = sesAygitlari()
  const aygit = async () => {
    const eski = await onceki
    const yeni = sesAygitlari()
    onceki = yeni
    const simdi = await yeni
    // Bir aygıt çıktıysa kesinti; takılan yeni aygıt ya da okunamayan liste kesinti sayılmaz
    if (simdi[0] + simdi[1] > 0 && (simdi[0] < eski[0] || simdi[1] < eski[1])) gonder('kulaklik')
  }
  const durum = () => { if (c.state !== 'running' && (c.state as string) !== 'closed' && !secenek.duraklatildi?.()) gonder('arama') }
  const gorunurluk = () => { if (document.visibilityState === 'hidden' && secenek.gizlenmeIzlensin !== false) gonder('gizlendi') }
  if (secenek.kulaklikIzlensin) navigator.mediaDevices?.addEventListener?.('devicechange', aygit)
  c.addEventListener('statechange', durum)
  document.addEventListener('visibilitychange', gorunurluk)
  // Çalışma başlarken (mikrofon ve ses bağlamı hazırlanırken) sayfa zaten gizlendiyse olay kaçmıştır: hemen bildir
  queueMicrotask(gorunurluk)
  function birak() {
    bitti = true
    navigator.mediaDevices?.removeEventListener?.('devicechange', aygit)
    c.removeEventListener('statechange', durum)
    document.removeEventListener('visibilitychange', gorunurluk)
  }
  return birak
}
