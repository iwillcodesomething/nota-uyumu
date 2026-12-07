// Yerel depolama (IndexedDB). Paketler ve eserler yalnızca bu cihazda tutulur; hiçbir sunucuya gitmez.

export interface EserKaydi {
  /** paketId + "/" + eser id */
  id: string
  paketId: string
  paketBaslik: string
  baslik: string
  besteci: string | null
  tempo: number
  /** nota.json metni */
  nota: string
  sesGruplari: string[]
  /** Eşlik kaydı (nota bu kayda göre zamanlanmış). */
  ses?: { veri: ArrayBuffer; tur: string; kayma: number }
  /** Ek görev 3 §4: ayrı parti kayıtları (eserin zaman ekseninde). */
  /** Görev 7 §6.2: [arkaPlan] parti kaydının arka plan oranı (pakette varsa). */
  partiSesleri?: Array<{ parti: string; veri: ArrayBuffer; tur: string; kayma: number; arkaPlan?: number }>
  eklenme: number
}

export interface Ayarlar {
  tempo: number
  tolerans: number
  oktavAffet: boolean
  kendi: number
  diger: number
  eslik: number
  metronom: boolean
  gecikmeMs: number
  kulaklik: boolean
  piyano: number
  /** 2: oktav varsayılanı "hata" oldu (K-018); eski kayıttaki oktavAffet yok sayılır. 3: tolerans ±25/±40 (Görev 4). */
  ayarSurumu?: number
}

export const VARSAYILAN_AYARLAR: Ayarlar = {
  tempo: 100, tolerans: 25, oktavAffet: false, kendi: 0.9, diger: 0.35, eslik: 0.7, metronom: true, gecikmeMs: 150, kulaklik: false, piyano: 0.3,
}

const DB_ADI = 'nota-uyumu'
let dbVaadi: Promise<IDBDatabase> | null = null

function ac(): Promise<IDBDatabase> {
  if (dbVaadi) return dbVaadi
  dbVaadi = new Promise((resolve, reject) => {
    const r = indexedDB.open(DB_ADI, 1)
    r.onupgradeneeded = () => {
      const db = r.result
      db.createObjectStore('eserler', { keyPath: 'id' })
      db.createObjectStore('kv')
    }
    r.onsuccess = () => resolve(r.result)
    r.onerror = () => reject(r.error)
  })
  return dbVaadi
}

function istek<T>(r: IDBRequest<T>): Promise<T> {
  return new Promise((resolve, reject) => { r.onsuccess = () => resolve(r.result); r.onerror = () => reject(r.error) })
}

async function depo(ad: string, mod: IDBTransactionMode) {
  return (await ac()).transaction(ad, mod).objectStore(ad)
}

export async function eserler(): Promise<EserKaydi[]> {
  const list = await istek((await depo('eserler', 'readonly')).getAll() as IDBRequest<EserKaydi[]>)
  return list.sort((a, b) => b.eklenme - a.eklenme || a.baslik.localeCompare(b.baslik, 'tr'))
}

export async function eser(id: string): Promise<EserKaydi | undefined> {
  return istek((await depo('eserler', 'readonly')).get(id) as IDBRequest<EserKaydi | undefined>)
}

export async function eserKaydet(e: EserKaydi): Promise<void> {
  await istek((await depo('eserler', 'readwrite')).put(e))
}

/** EK2 E1: paketin bütün eserleri tek işlemde (transaction) yazılır; biri yazılamazsa hiçbiri kalmaz (yarım veri yok). */
export async function eserleriKaydet(liste: EserKaydi[]): Promise<void> {
  const t = (await ac()).transaction('eserler', 'readwrite')
  const s = t.objectStore('eserler')
  await new Promise<void>((resolve, reject) => {
    t.oncomplete = () => resolve()
    t.onerror = () => reject(t.error)
    t.onabort = () => reject(t.error ?? new DOMException('abort', 'AbortError'))
    try { for (const e of liste) s.put(e) } catch (x) { try { t.abort() } catch { /* zaten bitti */ } reject(x) }
  })
}

export async function eserSil(id: string): Promise<void> {
  await istek((await depo('eserler', 'readwrite')).delete(id))
}

export async function oku<T>(anahtar: string, varsayilan: T): Promise<T> {
  try {
    const v = await istek((await depo('kv', 'readonly')).get(anahtar))
    return (v ?? varsayilan) as T
  } catch { return varsayilan }
}

export async function yaz(anahtar: string, deger: unknown): Promise<void> {
  try { await istek((await depo('kv', 'readwrite')).put(deger, anahtar)) } catch { /* özel pencere vb. */ }
}

/** v5 F4: kv deposundan bir anahtarı siler (Kontrol geçmişi). Şema sürümü değişmez. */
export async function kvSil(anahtar: string): Promise<void> {
  try { await istek((await depo('kv', 'readwrite')).delete(anahtar)) } catch { /* özel pencere vb. */ }
}

/**
 * GOREV-6 D5: kayıtlı veri biçiminin sürümü (kv deposunda 'veriSurumu'). IndexedDB şeması (sürüm 1) değişmedi; şemayı
 * yükseltmek, eski sürümün açık kalmış bir sekmesi varken yeni sekmeyi bekletirdi.
 * - 2 (v2.x, anahtar yok): 'eserler' (EserKaydi), kv: 'ayarlar' (ayarSurumu ile), 'en-iyi', 'son-parti|<eser>', 'gorulenSurum'.
 * - 3 (v3.0): aynı kayıtlar, ayrıca 'veriSurumu' = 3. Taşıma eksik alanlı eser kaydını onarır (liste sıralanırken
 *   açılış takılmasın); hiçbir eseri, sonucu ya da ayarı silmez. Daha yeni sürümün verisine dokunulmaz.
 * - 4 (v4.2, Görev 7 §6.1): kv 'gecmis' (ilerleme geçmişi; Android ile aynı JSON metni, çekirdek `IlerlemeGecmisi`).
 *   Taşıma boş geçmiş yazar; okunamayan geçmişi boşaltır, ham metni 'gecmis-bozuk-yedek'e koyar. 'en-iyi' aynen kalır.
 */
export const VERI_SURUMU = 4

function gecmisSaglam(g: unknown): boolean {
  if (typeof g !== 'string') return false
  try { const o = JSON.parse(g) as unknown; return typeof o === 'object' && o !== null && !Array.isArray(o) } catch { return false }
}

export async function veriyiTasi(): Promise<{ onceki: number; sonraki: number }> {
  let onceki = await oku<number | null>('veriSurumu', null)
  const ham = await istek((await depo('eserler', 'readonly')).getAll() as IDBRequest<Array<Partial<EserKaydi>>>)
  if (onceki === null) onceki = ham.length > 0 || (await oku<unknown>('ayarlar', null)) !== null ? 2 : 0
  if (onceki >= VERI_SURUMU) return { onceki, sonraki: onceki }
  for (const e of ham) {
    if (typeof e.id !== 'string') continue
    const onarim: Partial<EserKaydi> = {}
    if (typeof e.baslik !== 'string') onarim.baslik = e.id.split('/').pop() ?? e.id
    if (typeof e.eklenme !== 'number') onarim.eklenme = 0
    if (!Array.isArray(e.sesGruplari)) onarim.sesGruplari = []
    if (typeof e.paketBaslik !== 'string') onarim.paketBaslik = ''
    if (Object.keys(onarim).length) await eserKaydet({ ...e, ...onarim } as EserKaydi)
  }
  const gecmis = await oku<unknown>('gecmis', null)
  if (gecmis === null) await yaz('gecmis', '{}')
  else if (!gecmisSaglam(gecmis)) { await yaz('gecmis-bozuk-yedek', gecmis); await yaz('gecmis', '{}') }
  await yaz('veriSurumu', VERI_SURUMU)
  return { onceki, sonraki: VERI_SURUMU }
}

/** Kalıcı depolama iste: tarayıcı yer darlığında eserleri silmesin. */
export async function kaliciDepolamaIste(): Promise<void> {
  try { await navigator.storage?.persist?.() } catch { /* desteklenmiyor */ }
}
