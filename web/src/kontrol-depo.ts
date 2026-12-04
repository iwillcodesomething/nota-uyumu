// v5 F4: Kontrol geçmişi, yalnız bu cihazda (IndexedDB kv deposu; şema sürümü değişmez, eski sekmeyi bekletmez).
// Anahtarlar: 'kontrol-dizin' (kimlik listesi) ve 'kontrol|<kimlik>' (kayıt). Ses kaydı SAKLANMAZ: yalnız sonuç tutulur
// (web'de A/B dinleme yok; kayıt cihazdan hiç çıkmaz ve diske de yazılmaz). Ağ yok (R-1).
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
}

const DIZIN = 'kontrol-dizin'
const anahtar = (id: string) => 'kontrol|' + id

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

export async function kontrolKaydet(k: Omit<KontrolKaydi, 'id'>, simdi = Date.now()): Promise<KontrolKaydi> {
  const kayit: KontrolKaydi = { ...k, id: 'k' + simdi + '-' + Math.random().toString(36).slice(2, 8) }
  await db.yaz(anahtar(kayit.id), kayit)
  await db.yaz(DIZIN, [...(await db.oku<string[]>(DIZIN, [])).filter((x) => x !== kayit.id), kayit.id])
  return kayit
}

/** Silme: "Geri al" için kayıt çağırana döner ([kontrolGeriYukle] ile yerine konur). */
export async function kontrolSil(id: string): Promise<KontrolKaydi | null> {
  const k = await db.oku<KontrolKaydi | null>(anahtar(id), null)
  await db.kvSil(anahtar(id))
  await db.yaz(DIZIN, (await db.oku<string[]>(DIZIN, [])).filter((x) => x !== id))
  return k
}

export async function kontrolGeriYukle(k: KontrolKaydi): Promise<void> {
  await db.yaz(anahtar(k.id), k)
  const ids = await db.oku<string[]>(DIZIN, [])
  if (!ids.includes(k.id)) await db.yaz(DIZIN, [...ids, k.id])
}

export function ozetler(liste: KontrolKaydi[]): KayitOzeti[] {
  return liste.map((k) => ({ id: k.id, tarih: k.tarih, sonuc: sonucOku(k.sonuc) }))
}
