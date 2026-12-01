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
  partiSesleri?: Array<{ parti: string; veri: ArrayBuffer; tur: string; kayma: number }>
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

/** Kalıcı depolama iste: tarayıcı yer darlığında eserleri silmesin. */
export async function kaliciDepolamaIste(): Promise<void> {
  try { await navigator.storage?.persist?.() } catch { /* desteklenmiyor */ }
}
