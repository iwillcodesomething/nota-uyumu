// GOREV-6 D5: genel hata yakalayıcı. Yakalanmamış hata ve reddedilmiş söz (promise) yerel hata günlüğüne yazılır
// (localStorage, yalnız bu tarayıcıda); bir sonraki açılışta kullanıcıya bir kez rapor paylaşmak isteyip istemediği
// sorulur (ui.ts). Ağ çağrısı yok: rapor yalnız kullanıcı paylaşırsa çıkar.

const GUNLUK = 'nu-hata-gunlugu'
const BEKLIYOR = 'nu-cokme-bekliyor'
const EN_COK = 10

export interface HataKaydi { zaman: string; surum: string; mesaj: string; yigin: string }

function oku(): HataKaydi[] {
  try { return JSON.parse(localStorage.getItem(GUNLUK) ?? '[]') as HataKaydi[] } catch { return [] }
}

/** Hatayı günlüğe yazar ve bir sonraki açılış için işaretler. */
export function hatayiYaz(mesaj: string, yigin = ''): void {
  try {
    const g = oku()
    g.push({ zaman: new Date().toISOString(), surum: __SURUM__, mesaj: mesaj.slice(0, 500), yigin: yigin.split('\n').slice(0, 20).join('\n') })
    localStorage.setItem(GUNLUK, JSON.stringify(g.slice(-EN_COK)))
    localStorage.setItem(BEKLIYOR, '1')
  } catch { /* depolama kapalı ya da dolu: günlük tutulamaz, uygulama sürer */ }
}

let kurulu = false

/** window.onerror ve unhandledrejection dinleyicileri. Başka sitelerin (eklenti) hataları yazılmaz. */
export function hataYakalayiciKur(): void {
  if (kurulu) return
  kurulu = true
  window.addEventListener('error', (e) => {
    if (e.filename && !e.filename.startsWith(location.origin)) return
    const h = e.error as Error | undefined
    hatayiYaz(e.message || String(h), h?.stack ?? `${(e.filename || '').split('/').pop()}:${e.lineno}`)
  })
  window.addEventListener('unhandledrejection', (e) => {
    const h = e.reason as Error | undefined
    hatayiYaz(String(h?.message ?? e.reason), h?.stack ?? '')
  })
}

/** Önceki açılışta yazılmış ve henüz sorulmamış hata var mı. */
export function bekleyenCokme(): HataKaydi | null {
  try {
    if (localStorage.getItem(BEKLIYOR) !== '1') return null
    return oku().at(-1) ?? null
  } catch { return null }
}

/** Soru yanıtlandı (paylaşıldı ya da vazgeçildi): bir daha sorulmaz; günlük raporda kalır. */
export function cokmeSoruldu(): void {
  try { localStorage.removeItem(BEKLIYOR) } catch { /* */ }
}

/** Sorun raporuna eklenen günlük satırları (en yeni sonda). */
export function gunlukSatirlari(): string[] {
  return oku().flatMap((k) => [`${k.zaman} ${k.surum}: ${k.mesaj}`, ...(k.yigin ? k.yigin.split('\n').slice(0, 8).map((s) => '  ' + s.trim()) : [])])
}
