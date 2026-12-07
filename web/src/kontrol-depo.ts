// v5 F4: Kontrol geçmişi, yalnız bu cihazda (IndexedDB kv deposu; şema sürümü değişmez, eski sekmeyi bekletmez).
// Anahtarlar: 'kontrol-dizin' (kimlik listesi), 'kontrol|<kimlik>' (kayıt) ve 'kontrol-ses|<kimlik>' (kontrol edilen ses
// dosyasının baytları; A/B dinleme "senin kaydın" ve "Bu sonuç yanlış" ham kaydı için). Android'deki gibi ses yalnız bu
// cihazda, uygulamanın kendi deposunda durur (GOREV-v5-KONTROL C1) ve kayıtla birlikte silinir. Ağ yok (R-1).
import * as db from './db'
import { sonucOku, type KayitOzeti } from './kontrol-tur'

export interface KontrolKaydi {
  id: string
  eserId: string
  /** Kontrol anındaki eser başlığı (eser silinse de geçmiş okunur). */
  baslik: string
  /** Partinin görünen adı. */
  partiAdi: string
  tarih: number
  /** KontrolSonucu JSON'u (çekirdek sözleşmesi). */
  sonuc: string
  /** "Mutlak değerlendirme" açıkken yapıldı (ton düzeltmesi yok); eski kayıtlarda yok = kapalı. */
  mutlak?: boolean
}

const DIZIN = 'kontrol-dizin'
const anahtar = (id: string) => 'kontrol|' + id
const sesAnahtari = (id: string) => 'kontrol-ses|' + id

/** Kontrol edilen ses dosyası (özgün baytlar; tür, dosya uzantısı için). */
export interface KontrolSesi { veri: ArrayBuffer; tur: string; ad: string }

/** Bundan büyük ses dosyası saklanmaz (A/B'de yalnız doğrusu çalar). 3 dk WAV (48 kHz, stereo, 16 bit) ~35 MB. */
export const SES_SINIRI = 64 * 1024 * 1024

/** Geçmiş, yeniden eskiye. Bozuk kayıt atlanır (arayüze sızmaz). */
export async function kontrolleriOku(): Promise<KontrolKaydi[]> {
  const ids = await db.oku<string[]>(DIZIN, [])
  const out: KontrolKaydi[] = []
  for (const id of ids) {
    const k = await db.oku<KontrolKaydi | null>(anahtar(id), null)
    if (!k || typeof k.sonuc !== 'string') continue
    try { sonucOku(k.sonuc); out.push(k) } catch { /* bozuk kayıt */ }
  }
  return out.sort((a, b) => b.tarih - a.tarih)
}

export async function kontrolKaydet(k: Omit<KontrolKaydi, 'id'>, simdi = Date.now(), ses?: KontrolSesi | null): Promise<KontrolKaydi> {
  const kayit: KontrolKaydi = { ...k, id: 'k' + simdi + '-' + Math.random().toString(36).slice(2, 8) }
  // ses önce: yer yoksa (kota) sonuç yine saklanır, A/B yalnız doğrusunu çalar
  if (ses && ses.veri.byteLength > 0 && ses.veri.byteLength <= SES_SINIRI) await kontrolSesiYaz(kayit.id, ses)
  await db.yaz(anahtar(kayit.id), kayit)
  await db.yaz(DIZIN, [...(await db.oku<string[]>(DIZIN, [])).filter((x) => x !== kayit.id), kayit.id])
  return kayit
}

async function kontrolSesiYaz(id: string, ses: KontrolSesi): Promise<boolean> {
  try { await db.yaz(sesAnahtari(id), ses); return true } catch { return false }
}

/** Kaydın sesi; saklanmadıysa (eski kayıt, sınırı aşan dosya, kota) null. */
export async function kontrolSesiOku(id: string): Promise<KontrolSesi | null> {
  try {
    const s = await db.oku<KontrolSesi | null>(sesAnahtari(id), null)
    return s && s.veri instanceof ArrayBuffer && s.veri.byteLength > 0 ? s : null
  } catch { return null }
}

/** Silinen kontrol: "Geri al" için kayıt ve sesi bellekte tutulur ([kontrolGeriYukle]). */
export interface SilinenKontrol { kayit: KontrolKaydi; ses: KontrolSesi | null }

/** Silme: kayıt ve sesi depodan kalkar; "Geri al" için çağırana döner. */
export async function kontrolSil(id: string): Promise<SilinenKontrol | null> {
  const k = await db.oku<KontrolKaydi | null>(anahtar(id), null)
  const ses = await kontrolSesiOku(id)
  await db.kvSil(anahtar(id))
  await db.kvSil(sesAnahtari(id))
  await db.yaz(DIZIN, (await db.oku<string[]>(DIZIN, [])).filter((x) => x !== id))
  return k ? { kayit: k, ses } : null
}

export async function kontrolGeriYukle(s: SilinenKontrol): Promise<void> {
  const k = s.kayit
  if (s.ses) await kontrolSesiYaz(k.id, s.ses)
  await db.yaz(anahtar(k.id), k)
  const ids = await db.oku<string[]>(DIZIN, [])
  if (!ids.includes(k.id)) await db.yaz(DIZIN, [...ids, k.id])
}

export function ozetler(liste: KontrolKaydi[]): KayitOzeti[] {
  return liste.map((k) => ({ id: k.id, tarih: k.tarih, sonuc: sonucOku(k.sonuc) }))
}
