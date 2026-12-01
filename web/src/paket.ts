// Koro Paketi (.notauyumu; eski .nuk) okuyucu. Uzantıya bakılmaz, içerik (zip + paket.json) denetlenir. Biçim: docs/PAKET-BICIMI.md. Doğrulama Kotlin çekirdeğinde (paketBilgisi, notaOzeti).
import { unzipSync, strFromU8 } from 'fflate'
import { paketBilgisi, notaOzeti } from './core'
import type { EserKaydi } from './db'

const SINIR = 300 * 1024 * 1024

interface Manifest {
  baslik: string
  eserler: Array<{
    id: string; baslik: string; besteci: string | null; tempo: number; sesGruplari: string[]; nota: string
    sesler: Array<{ dosya: string; tur: string; ad: string; parti: string | null; rol: string; kayma: number }>
  }>
}

export class PaketHatasi extends Error {}

function kotlinMesaji(e: unknown): string {
  const m = (e as { message?: string })?.message
  return typeof m === 'string' && m.length > 0 ? m : 'Paket açılamadı; dosya bozuk olabilir.'
}

/** Paketi açar, doğrular ve kaydedilmeye hazır eser kayıtlarını döner. */
export function paketiAc(veri: Uint8Array): { baslik: string; eserler: EserKaydi[] } {
  if (veri.length < 4 || veri[0] !== 0x50 || veri[1] !== 0x4b) throw new PaketHatasi('Bu dosya bir Koro Paketi değil. Gruptaki, adı .notauyumu (eski paketlerde .nuk) ile biten dosyayı seç.')
  let dosyalar: Record<string, Uint8Array>
  let toplam = 0
  try {
    dosyalar = unzipSync(veri, {
      filter: (f) => {
        toplam += f.originalSize
        if (toplam > SINIR) throw new PaketHatasi('Paket çok büyük (300 MB üstü).')
        return true
      },
    })
  } catch (e) {
    if (e instanceof PaketHatasi) throw e
    throw new PaketHatasi('Paket açılamadı; dosya bozuk ya da eksik inmiş olabilir.')
  }
  const m = dosyalar['paket.json']
  if (!m) throw new PaketHatasi('Bu dosya bir Koro Paketi değil (paket.json yok).')
  let manifest: Manifest
  try {
    manifest = JSON.parse(paketBilgisi(strFromU8(m))) as Manifest
  } catch (e) {
    throw new PaketHatasi(kotlinMesaji(e))
  }
  const paketId = paketKimligi(manifest)
  const simdi = Date.now()
  const eserler: EserKaydi[] = manifest.eserler.map((e, i) => {
    const notaVeri = dosyalar[e.nota]
    if (!notaVeri) throw new PaketHatasi(`Pakette “${e.baslik}” notası eksik.`)
    const nota = strFromU8(notaVeri)
    try { notaOzeti(nota) } catch (x) { throw new PaketHatasi(kotlinMesaji(x)) }
    // Ana eşlik: partisiz (tutti) kayıt; yoksa ve tek bir eşlik kaydı varsa (eski biçim) o. Birden çok parti kaydı
    // varsa hepsi parti kaydıdır (Ek görev 3 §4).
    const eslikler = e.sesler.filter((s) => s.rol === 'eslik')
    const kayittan = (() => { try { return !!(JSON.parse(nota) as { kayittan?: boolean }).kayittan } catch { return false } })()
    const eslik = eslikler.find((s) => s.parti === null) ?? (eslikler.length === 1 && kayittan ? eslikler[0] : undefined)
    const sesVeri = eslik ? dosyalar[eslik.dosya] : undefined
    // Ek görev 3 §4: ayrı parti kayıtları (eşlik olarak seçilen kayıt hariç)
    const partiSesleri = e.sesler
      .filter((s) => s.rol === 'eslik' && s.parti !== null && s !== eslik && dosyalar[s.dosya])
      .map((s) => ({ parti: s.parti as string, veri: dosyalar[s.dosya].slice().buffer, tur: s.tur, kayma: s.kayma }))
    return {
      id: `${paketId}/${e.id}`,
      paketId,
      paketBaslik: manifest.baslik,
      baslik: e.baslik,
      besteci: e.besteci,
      tempo: e.tempo,
      nota,
      sesGruplari: e.sesGruplari,
      ses: eslik && sesVeri ? { veri: sesVeri.slice().buffer, tur: eslik.tur, kayma: eslik.kayma } : undefined,
      partiSesleri: partiSesleri.length ? partiSesleri : undefined,
      eklenme: simdi - i,
    }
  })
  return { baslik: manifest.baslik, eserler }
}

/** Aynı paket tekrar açılınca eserler güncellensin diye başlıktan türetilen kararlı kimlik. */
function paketKimligi(m: Manifest): string {
  const s = m.baslik + '|' + m.eserler.map((e) => e.id).join(',')
  let h = 2166136261
  for (let i = 0; i < s.length; i++) { h ^= s.charCodeAt(i); h = Math.imul(h, 16777619) }
  return 'p' + (h >>> 0).toString(36)
}
