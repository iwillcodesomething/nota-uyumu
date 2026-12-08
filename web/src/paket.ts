// Koro Paketi (.notauyumu; eski .nuk) okuyucu. Uzantıya bakılmaz, içerik (sihirli bayt, zip + paket.json) denetlenir.
// Biçim: docs/PAKET-BICIMI.md. EK2 E1: bütün denetimler Kotlin çekirdeğinin güvenli içe aktarma katmanından (Android ile
// aynı kodlar); her ret kodlu bir PaketHatasi'dır, metni M.ice'tan gelir. Paketin hiçbir eseri ancak hepsi doğrulanınca
// kaydedilir (atomik, db.eserleriKaydet).
import { unzipSync, strFromU8 } from 'fflate'
import { iceDosyaTuru, iceNotaDenetle, icePaketDenetle, iceSinirlar, iceYolGuvenli, iceZipSonuVar, iceZipTuru } from './core'
import type { EserKaydi } from './db'
import { M } from './metinler'

interface Manifest {
  baslik: string
  eserler: Array<{
    id: string; baslik: string; besteci: string | null; tempo: number; sesGruplari: string[]; nota: string
    sesler: Array<{ dosya: string; tur: string; ad: string; parti: string | null; rol: string; kayma: number; arkaPlan?: number }>
  }>
}

interface Sinirlar { paket: number; zipAcikToplam: number; zipDosya: number; zipOran: number; zipOranEsik: number; manifest: number; notaJson: number }
let sinirlarOnbellek: Sinirlar | null = null
export function sinirlar(): Sinirlar {
  sinirlarOnbellek ??= JSON.parse(iceSinirlar()) as Sinirlar
  return sinirlarOnbellek
}

/** Ret: kod (core/ice/IceHata.kt), içerikten tanınan tür ve yalnız "Ayrıntılar"da gösterilen teknik açıklama. */
export class PaketHatasi extends Error {
  constructor(readonly kod: string, readonly ayrinti = '', readonly tur: string | null = null) {
    super(kod === 'YANLIS_TUR' ? M.ice.yanlisTur(tur ?? 'BILINMIYOR') : (M.ice.kodlar[kod] ?? M.ice.kodlar.BEKLENMEYEN))
  }
}

function i8(u: Uint8Array): Int8Array { return new Int8Array(u.buffer, u.byteOffset, u.byteLength) }

/** Okumadan önce: boyut. Dosyanın kendisi okunmadan reddedilir. */
export function onDenetim(boyut: number): void {
  if (boyut === 0) throw new PaketHatasi('BOS_DOSYA', 'size=0', 'BOS')
  if (boyut > sinirlar().paket) throw new PaketHatasi('COK_BUYUK', `size=${Math.round(boyut / 1048576)}MB`)
}

/** Paketi açar, doğrular ve kaydedilmeye hazır eser kayıtlarını döner. Yalnız PaketHatasi fırlatır. */
export function paketiAc(veri: Uint8Array): { baslik: string; eserler: EserKaydi[] } {
  try {
    return paketiAcIc(veri)
  } catch (e) {
    if (e instanceof PaketHatasi) throw e
    const h = e as { name?: string; message?: string }
    // Bellek yetmezliği tarayıcıda RangeError olarak gelir
    throw new PaketHatasi(h?.name === 'RangeError' ? 'COK_BUYUK' : 'BEKLENMEYEN', `${h?.name ?? 'Error'}: ${String(h?.message ?? e).slice(0, 200)}`)
  }
}

function paketiAcIc(veri: Uint8Array): { baslik: string; eserler: EserKaydi[] } {
  const S = sinirlar()
  onDenetim(veri.length)
  const tur = iceDosyaTuru(i8(veri.subarray(0, 4096)))
  if (tur !== 'ZIP') throw new PaketHatasi('YANLIS_TUR', `content=${tur}`, tur)
  if (!iceZipSonuVar(i8(veri.subarray(Math.max(0, veri.length - 65557)))))
    throw new PaketHatasi('ZIP_KESIK', `no-eocd size=${veri.length}`, 'ZIP')
  // Merkez dizin önce süzgeçten geçer: ad, sayı, bildirilen açılmış boyut ve oran. fflate açılmış hâl için bildirilen
  // boyutta yer ayırır; bildirilenden büyük veri yazılamaz.
  const adlar: string[] = []
  let toplam = 0
  let dosyalar: Record<string, Uint8Array>
  try {
    dosyalar = unzipSync(veri, {
      filter: (f) => {
        adlar.push(f.name)
        if (adlar.length > S.zipDosya) throw new PaketHatasi('ZIP_COK_DOSYA', `files>${S.zipDosya}`, 'ZIP')
        if (!iceYolGuvenli(f.name)) throw new PaketHatasi('ZIP_YOL_ASIMI', `path=${f.name.slice(0, 120)}`, 'ZIP')
        toplam += f.originalSize
        if (toplam > S.zipAcikToplam) throw new PaketHatasi('ZIP_BOMBASI', `total=${Math.round(toplam / 1048576)}MB`, 'ZIP')
        if (f.originalSize > S.zipOranEsik && f.originalSize > S.zipOran * Math.max(f.size, 1))
          throw new PaketHatasi('ZIP_BOMBASI', `${f.name}: ratio=${Math.round(f.originalSize / Math.max(f.size, 1))}:1`, 'ZIP')
        const json = f.name.endsWith('.json')
        if (json && f.originalSize > (f.name === 'paket.json' ? S.manifest : S.notaJson))
          throw new PaketHatasi('ZIP_BOMBASI', `${f.name}: size=${Math.round(f.originalSize / 1024)}KB`, 'ZIP')
        return true
      },
    })
  } catch (e) {
    if (e instanceof PaketHatasi) throw e
    throw new PaketHatasi('ZIP_BOZUK', `fflate: ${String((e as Error)?.message ?? e).slice(0, 200)}`, 'ZIP')
  }
  const altTur = iceZipTuru(adlar)
  if (altTur === 'ZIP') throw new PaketHatasi('PAKET_DEGIL', 'no paket.json', altTur)
  if (altTur !== 'KORO_PAKETI') throw new PaketHatasi('YANLIS_TUR', `zip-content=${altTur}`, altTur)
  const m = dosyalar['paket.json']
  const d = JSON.parse(icePaketDenetle(strFromU8(m))) as { tamam: boolean; kod?: string; ayrinti?: string; manifest?: Manifest }
  if (!d.tamam || !d.manifest) throw new PaketHatasi(d.kod ?? 'MANIFEST_BOZUK', d.ayrinti ?? '')
  const manifest = d.manifest
  const paketId = paketKimligi(manifest)
  const simdi = Date.now()
  const eserler: EserKaydi[] = manifest.eserler.map((e, i) => {
    const notaVeri = dosyalar[e.nota]
    if (!notaVeri) throw new PaketHatasi('NOTA_BOZUK', `missing=${e.nota}`)
    const nota = strFromU8(notaVeri)
    const n = JSON.parse(iceNotaDenetle(nota)) as { tamam: boolean; kod?: string; ayrinti?: string }
    if (!n.tamam) throw new PaketHatasi(n.kod ?? 'NOTA_BOZUK', `'${e.baslik}': ${n.ayrinti ?? ''}`)
    // Ana eşlik: partisiz (tutti) kayıt; yoksa ve tek bir eşlik kaydı varsa (eski biçim) o. Birden çok parti kaydı
    // varsa hepsi parti kaydıdır (Ek görev 3 §4).
    const eslikler = e.sesler.filter((s) => s.rol === 'eslik')
    const kayittan = (() => { try { return !!(JSON.parse(nota) as { kayittan?: boolean }).kayittan } catch { return false } })()
    const eslik = eslikler.find((s) => s.parti === null) ?? (eslikler.length === 1 && kayittan ? eslikler[0] : undefined)
    const sesVeri = eslik ? dosyalar[eslik.dosya] : undefined
    // Ek görev 3 §4: ayrı parti kayıtları (eşlik olarak seçilen kayıt hariç)
    const partiSesleri = e.sesler
      .filter((s) => s.rol === 'eslik' && s.parti !== null && s !== eslik && dosyalar[s.dosya])
      // Görev 7 §6.2: hazırlayanın hesapladığı arka plan oranı (varsa)
      .map((s) => ({ parti: s.parti as string, veri: dosyalar[s.dosya].slice().buffer, tur: s.tur, kayma: s.kayma,
        ...(typeof s.arkaPlan === 'number' && isFinite(s.arkaPlan) ? { arkaPlan: s.arkaPlan } : {}) }))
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
