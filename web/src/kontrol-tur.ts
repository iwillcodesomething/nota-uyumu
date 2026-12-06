// v5 F4: Kontrol sonucunun web tarafındaki türleri ve DOM'a dokunmayan hesapları. Sözleşme çekirdekteki
// KontrolSonucu JSON'udur (core/.../kontrol/KontrolSonucu.kt, DEĞİŞMEZ); burada yalnız okunur. Metinler M.kontrol'den
// (Android KontrolMetni.kt ile aynı cümleler). Geçmiş hesapları Kotlin KontrolGecmisi'nin birebir karşılığıdır
// (tests/kontrol.spec.ts aynı örnekleri sınar). R-3: gri (değerlendirilemedi) asla hatalı sayılmaz, oranı ayrı verilir.
import { M } from './metinler'

export type NotaDurumu = 'DOGRU' | 'HATALI' | 'DEGERLENDIRILEMEDI'
export type HataTuru = 'PERDE' | 'OKTAV' | 'ERKEN' | 'GEC' | 'EKSIK_NOTA' | 'FAZLA_NOTA'

export interface KNota {
  i: number; olcu: number; midi: number; bas: number | null; son: number | null
  durum: NotaDurumu; cent: number | null; ms: number | null; gri: string | null
}
export interface KHata {
  tur: HataTuru; olcuBas: number; olcuSon: number; notalar: number[]; yon: number
  cent: number | null; ms: number | null; bas: number; son: number
  /** K-079: aynı nota konumuna düşen öbür hatalar (bu birincil); yalnız doluysa JSON'da bulunur. */
  ekler?: KHata[]
}
export type KYer = { tur: 'bulundu'; olcuBas: number; olcuSon: number; kayitBasSn: number } | { tur: 'bulunamadi'; neden: string }
export interface KSonuc {
  surum: number; eserId: string; parti: string; kaynak: string; yer: KYer
  notalar: KNota[]; hatalar: KHata[]; ton: { kaymaCent: number; egimCentDk: number } | null
  eslikGuvenilmez?: boolean
}

/** Kotlin KontrolHatasi.oncelik birebir: nota hatası > ritim uyarısı > fazla nota. */
export function hataOnceligi(t: HataTuru): number {
  return t === 'OKTAV' || t === 'PERDE' || t === 'EKSIK_NOTA' ? 0 : t === 'ERKEN' || t === 'GEC' ? 1 : 2
}

/**
 * K-079 (Kotlin KontrolSonucu.tekillestir birebir): bir nota konumu (ilk nota indeksi + ölçü) hata listesinde en fazla bir
 * kez; aynı konumdakiler birincil (önceliğe göre, eşitlikte ilk) altında `ekler`'de birleşir, hiçbir hata kaybolmaz.
 * Yinelenme yoksa aynı nesne döner. Eski (K-079 öncesi) kayıtlar yüklenirken de uygulanır.
 */
export function tekillestir(s: KSonuc): KSonuc {
  const konum = (h: KHata) => (h.notalar.length ? `${h.notalar[0]}:${h.olcuBas}` : null)
  const ks = s.hatalar.map(konum).filter((k): k is string => k !== null)
  if (new Set(ks).size === ks.length && s.hatalar.every((h) => !h.ekler?.length)) return s
  const gruplar = new Map<string, KHata[]>()
  s.hatalar.forEach((h, i) => {
    const k = konum(h) ?? `konumsuz-${i}`
    const g = gruplar.get(k) ?? []
    const { ekler, ...yalin } = h
    g.push(yalin, ...(ekler ?? []).map(({ ekler: _e, ...e }) => e))
    gruplar.set(k, g)
  })
  const hatalar = [...gruplar.values()].map((g) => {
    if (g.length === 1) return g[0]
    let b = g[0]
    for (const h of g) if (hataOnceligi(h.tur) < hataOnceligi(b.tur)) b = h
    return { ...b, ekler: g.filter((h) => h !== b) }
  })
  return { ...s, hatalar }
}

/** Birleşmiş hataları geri açar (her hata kendi aralığıyla), kayıt zamanına göre sıralı. */
export function hatalarAcik(s: KSonuc): KHata[] {
  if (s.hatalar.every((h) => !h.ekler?.length)) return s.hatalar
  return s.hatalar.flatMap((h) => { const { ekler, ...y } = h; return [y as KHata, ...(ekler ?? [])] }).sort((a, b) => a.bas - b.bas)
}

export function sonucOku(json: string): KSonuc { return tekillestir(JSON.parse(json) as KSonuc) }

/** Geçmişte saklanan bir kontrol: kimlik, tarih (ms), eser başlığı ve sonuç JSON'u. */
export interface KayitOzeti { id: string; tarih: number; sonuc: KSonuc }

const yuzde = (d: number) => Math.round(d * 100)

// ---------------------------------------------------------------- bölüm ölçümü ve geçmiş

export interface BolumOlcusu { dogru: number; hatali: number; gri: number; hata: number; puanYok: boolean }
export const dogruOrani = (o: BolumOlcusu): number | null => (o.puanYok || o.dogru + o.hatali === 0 ? null : o.dogru / (o.dogru + o.hatali))
export const griOrani = (o: BolumOlcusu): number => { const t = o.dogru + o.hatali + o.gri; return t === 0 ? 0 : o.gri / t }

/** [bas]..[son] ölçülerinin sayıları; aralığa hiç nota düşmüyorsa null (kayıt bu bölümü kapsamıyor). */
export function bolum(s: KSonuc, bas: number, son: number): BolumOlcusu | null {
  const n = s.notalar.filter((x) => x.olcu >= bas && x.olcu <= son)
  if (n.length === 0) return null
  const hata = s.hatalar.filter((h) => h.olcuBas <= son && h.olcuSon >= bas).length
  if (s.eslikGuvenilmez) return { dogru: 0, hatali: 0, gri: n.length, hata, puanYok: true }
  const say = (d: NotaDurumu) => n.filter((x) => x.durum === d).length
  return { dogru: say('DOGRU'), hatali: say('HATALI'), gri: say('DEGERLENDIRILEMEDI'), hata, puanYok: false }
}

export function kapsam(s: KSonuc): [number, number] | null { return s.yer.tur === 'bulundu' ? [s.yer.olcuBas, s.yer.olcuSon] : null }

export interface GecmisNoktasi { id: string; tarih: number; bas: number; son: number; olcu: BolumOlcusu }

/** Eserin (ve verilirse partinin) kontrolleri, eskiden yeniye; yer bulunamayan kayıt çizgiye girmez. */
export function noktalar(liste: KayitOzeti[], eserId: string, parti?: string): GecmisNoktasi[] {
  return liste
    .filter((k) => k.sonuc.eserId === eserId && (parti === undefined || k.sonuc.parti === parti))
    .sort((a, b) => a.tarih - b.tarih)
    .flatMap((k) => {
      const a = kapsam(k.sonuc)
      const o = a ? bolum(k.sonuc, a[0], a[1]) : null
      return a && o ? [{ id: k.id, tarih: k.tarih, bas: a[0], son: a[1], olcu: o }] : []
    })
}

export interface Onceki { tarih: number; bas: number; son: number; once: BolumOlcusu; simdi: BolumOlcusu }

/** Aynı eser ve parti için bu kontrolden hemen önceki kontrol; o bölümü kapsıyorsa önce/sonra çifti. */
export function oncekiyleKarsilastir(liste: KayitOzeti[], k: KayitOzeti): Onceki | null {
  const a = kapsam(k.sonuc)
  if (!a) return null
  const simdi = bolum(k.sonuc, a[0], a[1])
  const once = liste.filter((x) => x.id !== k.id && x.tarih < k.tarih && x.sonuc.eserId === k.sonuc.eserId && x.sonuc.parti === k.sonuc.parti)
    .sort((x, y) => y.tarih - x.tarih)[0]
  if (!simdi || !once) return null
  const o = bolum(once.sonuc, a[0], a[1])
  return o ? { tarih: once.tarih, bas: a[0], son: a[1], once: o, simdi } : null
}

/** Hatalı ölçülerin bitişik öbekleri (3, 4, 5 ve 9 gelirse [3,5] ve [9,9]); eşlik nedeniyle güvenilmezse yok. */
export function hataliAraliklar(s: KSonuc): Array<[number, number]> {
  if (s.eslikGuvenilmez) return []
  const olcular = new Set<number>()
  for (const h of hatalarAcik(s)) for (let o = h.olcuBas; o <= Math.max(h.olcuSon, h.olcuBas); o++) olcular.add(o)
  for (const n of s.notalar) if (n.durum === 'HATALI') olcular.add(n.olcu)
  const sirali = [...olcular].sort((a, b) => a - b)
  const out: Array<[number, number]> = []
  let bas = -1, onceki = -1
  for (const o of sirali) {
    if (bas < 0) bas = o
    else if (o !== onceki + 1) { out.push([bas, onceki]); bas = o }
    onceki = o
  }
  if (bas >= 0) out.push([bas, onceki])
  return out
}

/** "Bu bölümü çalış" öntanımı: içinde en çok hata olan öbek (eşitlikte erken olan); hata yoksa null. */
export function enHataliAralik(s: KSonuc): [number, number] | null {
  let en: [number, number] | null = null, enSayi = -1
  for (const r of hataliAraliklar(s)) {
    const say = s.hatalar.filter((h) => h.olcuBas <= r[1] && h.olcuSon >= r[0]).length
      + s.notalar.filter((n) => n.durum === 'HATALI' && n.olcu >= r[0] && n.olcu <= r[1]).length
    if (say > enSayi) { en = r; enSayi = say }
  }
  return en
}

export function secimAraligi(olcular: number[]): [number, number] | null {
  return olcular.length === 0 ? null : [Math.min(...olcular), Math.max(...olcular)]
}

// ---------------------------------------------------------------- metinler

const K = M.kontrol

export function tarih(ms: number): string {
  return new Date(ms).toLocaleDateString('tr-TR', { day: 'numeric', month: 'short', year: 'numeric' })
}

/** 35 centten azı "biraz"; öbürü ses sayısı (100 cent = yarım ses). */
export function miktar(cent: number): string {
  const c = Math.abs(cent)
  if (c < 35) return K.miktarBiraz
  const yarimler = Math.max(1, Math.round(c / 100))
  if (yarimler === 1) return K.miktarYarim
  return yarimler % 2 === 0 ? K.miktarTam(yarimler / 2) : K.miktarBucuk(Math.floor(yarimler / 2))
}
const yon = (y: number) => (y < 0 ? K.yonPes : K.yonTiz)
const saniye = (ms: number) => (Math.abs(ms) / 1000).toLocaleString('tr-TR', { minimumFractionDigits: 1, maximumFractionDigits: 1 })

export function griNeden(n: string | null): string {
  switch (n) {
    case 'GURULTU': return K.griGurultu
    case 'ESLIK': return K.griEslik
    case 'SESSIZ': return K.griSessiz
    case 'KISA_NOTA': return K.griKisa
    case 'KAYNAK_BELIRSIZ': return K.griBelirsiz
    default: return K.griOlculemedi
  }
}

/** Notanın ölçüdeki sırası (1 tabanlı). */
export function siraOlcude(s: KSonuc, notaIndeksi: number, olcu: number): number {
  return Math.max(1, s.notalar.filter((n) => n.olcu === olcu && n.i <= notaIndeksi).length)
}

export type RitimTuru = 'ACELE' | 'SURUKLEME' | 'ERKEN_GIRIS' | 'GEC_GIRIS'
/** Kotlin BolumRitim.GIRIS_BOSLUK_SN ile aynı. */
const GIRIS_BOSLUK_SN = 0.25

/**
 * K-072: ERKEN/GEC bölüm ritim uyarısının gösterilen türü (Kotlin BolumRitim.tur birebir): bölgenin ilk notasından önce
 * kayıtta ≥ 0,25 sn sessizlik → erken/geç giriş, yoksa acele/sürükleme. Sözleşmede tür alanı yok; mevcut alanlardan.
 */
export function ritimTuru(s: KSonuc, h: KHata): RitimTuru {
  const ilk = h.notalar[0]
  const k = s.notalar.findIndex((n) => n.i === ilk && n.olcu >= h.olcuBas && n.olcu <= h.olcuSon && n.bas !== null)
  let onceki: KNota | undefined
  if (k > 0) for (let j = k - 1; j >= 0; j--) if (s.notalar[j].son !== null) { onceki = s.notalar[j]; break }
  const bas = k >= 0 ? s.notalar[k].bas : null
  const giris = onceki !== undefined && bas !== null && bas - (onceki.son as number) >= GIRIS_BOSLUK_SN
  return h.yon < 0 ? (giris ? 'ERKEN_GIRIS' : 'ACELE') : (giris ? 'GEC_GIRIS' : 'SURUKLEME')
}

const olcuMetni = (bas: number, son: number) => (son > bas ? `${bas}–${son}` : `${bas}`)

export function hataMetni(h: KHata, sira: number, tur?: RitimTuru): string {
  switch (h.tur) {
    case 'PERDE': return K.hPerde(h.olcuBas, sira, miktar(h.cent ?? 0), yon(h.yon))
    case 'OKTAV': return K.hOktav(h.olcuBas, sira, yon(h.yon))
    case 'ERKEN':
    case 'GEC': {
      const t = tur ?? (h.tur === 'ERKEN' ? 'ACELE' : 'SURUKLEME')
      const f = t === 'ACELE' ? K.hAcele : t === 'SURUKLEME' ? K.hSurukleme : t === 'ERKEN_GIRIS' ? K.hErken : K.hGec
      return f(olcuMetni(h.olcuBas, h.olcuSon), saniye(h.ms ?? 0))
    }
    case 'EKSIK_NOTA': return K.hEksik(h.olcuBas, sira)
    default: return K.hFazla(h.olcuBas)
  }
}

/** Birleşik satırda ek hatanın kısa metni (Android KontrolMetni.ekMetni ile aynı). */
export function ekMetni(s: KSonuc, h: KHata): string {
  switch (h.tur) {
    case 'PERDE': return K.ekPerde(miktar(h.cent ?? 0), yon(h.yon))
    case 'OKTAV': return K.ekOktav(yon(h.yon))
    case 'EKSIK_NOTA': return K.ekEksik
    case 'ERKEN':
    case 'GEC': {
      const t = ritimTuru(s, h)
      return t === 'ACELE' ? K.ekAcele : t === 'SURUKLEME' ? K.ekSurukleme : t === 'ERKEN_GIRIS' ? K.ekErken : K.ekGec
    }
    default: return K.ekFazla
  }
}

/**
 * [uyari]: K-072 bölüm ritim uyarısı (ERKEN/GEC): turuncu, kırmızı değil (R-3). [kimlik]: satırın benzersiz kimliği (seçim,
 * işaret bununla). [turler]: satırdaki bütün hata türleri (birincil önce; K-079 birleşik satır).
 */
export interface Satir { kimlik: string; olcu: number; notaIndeksi: number; metin: string; gri: boolean; hata: KHata | null; uyari?: boolean; turler: HataTuru[] }

/**
 * Ölçü sırasına dizili hata ve gri satırlar; bir nota konumu (nota + ölçü) EN FAZLA bir satır (K-079): hata ve gri aynı
 * notadaysa tek satır (hata birincil), ek türler metne " + " ile eklenir. Eşlik nedeniyle güvenilmezse liste yoktur.
 */
export function satirlar(s0: KSonuc): Satir[] {
  if (s0.eslikGuvenilmez) return []
  const s = tekillestir(s0)
  const out = new Map<string, Satir>()
  for (const h of s.hatalar) {
    const ilk = h.notalar[0] ?? -1
    const ritim = h.tur === 'ERKEN' || h.tur === 'GEC'
    const ekler = h.ekler ?? []
    let metin = hataMetni(h, siraOlcude(s, ilk, h.olcuBas), ritim ? ritimTuru(s, h) : undefined)
    const kisa: string[] = []
    for (const e of ekler) { const m = ekMetni(s, e); if (!kisa.includes(m)) kisa.push(m) }
    const fazla = ekler.filter((e) => e.tur === 'FAZLA_NOTA').length
    for (const m of kisa) metin = K.birlesik(metin, m === K.ekFazla && fazla > 1 ? K.ekFazlaCok(fazla) : m)
    let kimlik = `${ilk}:${h.olcuBas}`
    while (out.has(kimlik)) kimlik += "'"
    out.set(kimlik, { kimlik, olcu: h.olcuBas, notaIndeksi: ilk, metin, gri: false, hata: h, uyari: ritim, turler: [h.tur, ...ekler.map((e) => e.tur)] })
  }
  for (const n of s.notalar.filter((x) => x.durum === 'DEGERLENDIRILEMEDI')) {
    const k = `${n.i}:${n.olcu}`
    const var_ = out.get(k)
    if (var_) { var_.metin = K.birlesik(var_.metin, K.ekGri(griNeden(n.gri))); continue }
    let kimlik = k
    while (out.has(kimlik)) kimlik += "'"
    out.set(kimlik, { kimlik, olcu: n.olcu, notaIndeksi: n.i, metin: K.hGri(n.olcu, siraOlcude(s, n.i, n.olcu), griNeden(n.gri)), gri: true, hata: null, turler: [] })
  }
  return [...out.values()].sort((a, b) => a.olcu - b.olcu || a.notaIndeksi - b.notaIndeksi)
}

export function tonCumlesi(ton: KSonuc['ton']): string | null {
  if (!ton) return null
  if (Math.abs(ton.kaymaCent) < 10) return K.tonDogru
  return ton.kaymaCent < 0 ? K.tonPes(miktar(ton.kaymaCent)) : K.tonTiz(miktar(ton.kaymaCent))
}

export interface Ozet {
  dogruYuzde: number | null; degerlendirilemeyenYuzde: number; ton: string | null; eslik: boolean
  bas: number | null; son: number | null; dogru: number; hatali: number; gri: number
}

export function ozet(s: KSonuc): Ozet {
  const y = s.yer.tur === 'bulundu' ? s.yer : null
  const eslik = !!s.eslikGuvenilmez
  const say = (d: NotaDurumu) => s.notalar.filter((n) => n.durum === d).length
  const dogru = say('DOGRU'), hatali = say('HATALI'), gri = say('DEGERLENDIRILEMEDI')
  return {
    dogruYuzde: eslik || dogru + hatali === 0 ? null : yuzde(dogru / (dogru + hatali)),
    degerlendirilemeyenYuzde: s.notalar.length === 0 ? 0 : yuzde(gri / s.notalar.length),
    ton: eslik ? null : tonCumlesi(s.ton), eslik, bas: y?.olcuBas ?? null, son: y?.olcuSon ?? null, dogru, hatali, gri,
  }
}

/** Önce/sonra sütununun satırları: doğru oranı (yoksa dürüst ileti), değerlendirilemeyen oranı ayrı, hata sayısı. */
export function hucre(o: BolumOlcusu): string[] {
  const d = dogruOrani(o)
  return [d === null ? K.hucreDogruYok : K.hucreDogru(yuzde(d)), K.hucreGri(yuzde(griOrani(o))), K.hucreHata(o.hata)]
}

export function zamanSatiri(n: GecmisNoktasi): string {
  const d = dogruOrani(n.olcu), g = yuzde(griOrani(n.olcu))
  return d === null ? K.zamanSatirYok(tarih(n.tarih), n.bas, n.son, g) : K.zamanSatir(tarih(n.tarih), n.bas, n.son, yuzde(d), g)
}

/** Kitaplıkta eserin altında: "Son kontrol: %80 doğru, 4 Ara 2026" (puan yoksa yalnız tarih). */
export function rozet(s: KSonuc, tarihMs: number): string {
  const d = s.eslikGuvenilmez ? null : ozet(s).dogruYuzde
  return d === null ? K.rozetYok(tarih(tarihMs)) : K.rozet(d, tarih(tarihMs))
}

/** Geçmiş kartının ikinci satırı. */
export function gecmisOzeti(s: KSonuc): string {
  const o = ozet(s)
  if (o.bas === null) return ''
  const son = o.son ?? o.bas
  if (o.eslik) return K.gecmisOzetEslik(o.bas, son)
  return o.dogruYuzde === null ? K.gecmisOzetYok(o.bas, son) : K.gecmisOzet(o.bas, son, o.dogruYuzde)
}

// ---------------------------------------------------------------- A/B dinleme (hikâye 6; Android KontrolDinleyici ile aynı kurallar)

/** A/B'de çalınacak doğru nota: yazılı perde, eser zamanında başlangıç ve süre (sn). */
export interface AbNota { midi: number; bas: number; sure: number }

/** Kayıt diliminin hata aralığının iki yanındaki pay (sn); Android KontrolDinleyici.PAY_SN. */
export const AB_PAY_SN = 0.15
/** Doğrusu ile kayıt arasındaki sessizlik (ms); Android KontrolDinleyici.ARA_MS. */
export const AB_ARA_MS = 300
/** Doğrusunda bir notanın en kısa süresi (sn); Android ile aynı. */
export const AB_EN_KISA_SN = 0.45

/** Satırın notası (gri satır ya da hatanın ilk notası): aynı nota indeksi, satırın ölçüsünde. */
function satirNotasi(s: KSonuc, r: Satir): KNota | undefined {
  return s.notalar.find((n) => n.i === r.notaIndeksi && n.olcu === r.olcu) ?? s.notalar.find((n) => n.i === r.notaIndeksi)
}

/**
 * Kayıtta dinletilecek dilim (sn; pay eklenmeden). Android HataSatiri.kayitAraligi birebir: birleşik satırda bütün hatalar
 * (eksik nota hariç: kayıtta yeri yok), yoksa satırın notasının kayıttaki yeri; hiçbiri yoksa null.
 */
export function kayitAraligi(s: KSonuc, r: Satir): [number, number] | null {
  const l = r.hata ? [r.hata, ...(r.hata.ekler ?? [])].filter((h) => h.tur !== 'EKSIK_NOTA') : []
  if (l.length) return [Math.min(...l.map((h) => h.bas)), Math.max(...l.map((h) => h.son))]
  const n = satirNotasi(s, r)
  return n && n.bas !== null && n.son !== null ? [n.bas, n.son] : null
}

interface NotaDosyasi { partiler?: Array<{ id: string; ad?: string; parti?: string; notalar?: unknown[][] }> }

/**
 * Doğru çalınacak notalar (Android KontrolDurumu.dogruNotalar): hatanın notaları (yoksa satırın notası) partinin yazılı
 * notalarından, eser zamanında. Nota yoksa ya da okunamazsa (eser silinmiş) sonuçtaki yazılı perdeler, süre kayıttan.
 */
export function dogruNotalar(notaJson: string | null, s: KSonuc, r: Satir): AbNota[] {
  const idx = r.hata?.notalar.length ? r.hata.notalar : [r.notaIndeksi]
  if (notaJson) {
    try {
      const o = JSON.parse(notaJson) as NotaDosyasi
      const hat = o.partiler?.find((p) => p.id === s.parti) ?? o.partiler?.find((p) => p.ad === s.parti)
      const ns = hat?.notalar ?? []
      const al = (i: number): AbNota | null => {
        const a = ns[i]
        return Array.isArray(a) && typeof a[0] === 'number' && typeof a[1] === 'number' && typeof a[2] === 'number' ? { midi: a[0], bas: a[1], sure: a[2] } : null
      }
      const l = idx.map(al).filter((x): x is AbNota => x !== null)
      if (l.length) return l
      const ilk = al(0)
      if (hat && ilk) return [ilk]
    } catch { /* bozuk nota: sonuçtan */ }
  }
  let t = 0
  return idx.flatMap((i) => {
    const n = s.notalar.find((x) => x.i === i && x.olcu >= r.olcu) ?? s.notalar.find((x) => x.i === i)
    if (!n) return []
    const d = n.bas !== null && n.son !== null ? Math.max(AB_EN_KISA_SN, n.son - n.bas) : 0.6
    const a = { midi: n.midi, bas: t, sure: d }
    t += d
    return [a]
  })
}

/**
 * Doğru notaları çekirdeğin sentezine verilecek tek partili, tek ölçülü nota dosyası (ScoreCodec biçimi): notalar ilk
 * notadan başlar, en kısası [AB_EN_KISA_SN]; sondan 0,15 sn pay (Android KontrolDinleyici.hazirla ile aynı).
 */
export function abNotaJson(notalar: AbNota[]): string {
  const bas = notalar.length ? Math.min(...notalar.map((n) => n.bas)) : 0
  const satirlar = notalar.map((n, k) => [n.midi, n.bas - bas, Math.max(n.sure, AB_EN_KISA_SN), 1, k])
  const son = Math.max(0.5, ...satirlar.map((n) => (n[1] as number) + (n[2] as number))) + 0.15
  return JSON.stringify({
    bicim: 'nota-uyumu-nota', surum: 1, baslik: 'ab', besteci: '', tempo: 60, kayittan: false,
    olculer: [{ etiket: '1', bas: 0, son, vuruslar: [0], ceyrek: 4 }],
    partiler: [{ id: 'ab', ad: 'ab', parti: 'ab', notalar: satirlar }],
  })
}

// ---------------------------------------------------------------- genel ton ve yavaş kayma (hikâye 5)

/** Çekirdek TonKestirimi: ton(t) = kaymaCent + egimCentDk / 60 · t (t kayıt saniyesi, cent). */
export function tonDegeri(ton: NonNullable<KSonuc['ton']>, t: number): number { return ton.kaymaCent + (ton.egimCentDk / 60) * t }

/** Grafikte bir nota: kayıt ortası (sn) ve yazılı perdeden sapması (cent; ton düzeltmesi geri eklenmiş). */
export interface KaymaNoktasi { t: number; cent: number; durum: NotaDurumu }
export interface Kayma { noktalar: KaymaNoktasi[]; bas: number; son: number; tonBas: number; tonSon: number }

/** Kaba hata (yanlış nota, oktav) grafiği ezmesin: çekirdek TonKestirimi.KABA_CENT ile aynı sınır. */
export const KAYMA_KABA_CENT = 150

/**
 * Yavaş kayma grafiğinin verisi. Sonuçtaki nota sapmaları ton düzeltmesinden SONRADIR (göreli); grafik ham sapmayı
 * gösterir: sapma + ton(t). [mutlak] değerlendirmede düzeltme yapılmadığı için sapma olduğu gibidir. Ton yoksa, eşlik
 * nedeniyle güvenilmezse ya da 3'ten az ölçülmüş nota varsa null.
 */
export function kayma(s: KSonuc, mutlak = false): Kayma | null {
  if (!s.ton || s.eslikGuvenilmez) return null
  const ton = s.ton
  const noktalar = s.notalar
    .filter((n) => n.durum !== 'DEGERLENDIRILEMEDI' && n.cent !== null && n.bas !== null && n.son !== null)
    .map((n) => { const t = ((n.bas as number) + (n.son as number)) / 2; return { t, cent: (n.cent as number) + (mutlak ? 0 : tonDegeri(ton, t)), durum: n.durum } })
    .filter((p) => Math.abs(p.cent) <= KAYMA_KABA_CENT)
    .sort((a, b) => a.t - b.t)
  if (noktalar.length < 3) return null
  const bas = noktalar[0].t, son = noktalar[noktalar.length - 1].t
  return { noktalar, bas, son, tonBas: tonDegeri(ton, bas), tonSon: tonDegeri(ton, son) }
}

/** "perden doğru" ya da "yarım ses pes" gibi (10 centten az sapma doğru sayılır, tonCumlesi ile aynı). */
export function tonDurumu(cent: number): string {
  return Math.abs(cent) < 10 ? K.kaymaDogru : `${miktar(cent)} ${yon(cent)}`
}

/** Grafiğin altındaki cümle: başta/sonda ton; kayıt boyunca ≥ 15 cent değiştiyse yön. */
export function kaymaCumlesi(k: Kayma): string {
  const fark = k.tonSon - k.tonBas
  const ek = fark <= -15 ? K.kaymaPeslesti : fark >= 15 ? K.kaymaTizlesti : K.kaymaSabit
  return K.kaymaOzet(tonDurumu(k.tonBas), tonDurumu(k.tonSon), ek)
}

/** Ton cümlesi; mutlak değerlendirmede notalar düzeltilmediği için başka cümle. */
export function tonCumlesiAyarli(ton: KSonuc['ton'], mutlak: boolean): string | null {
  if (!mutlak || !ton || Math.abs(ton.kaymaCent) < 10) return tonCumlesi(ton)
  return ton.kaymaCent < 0 ? K.tonPesMutlak(miktar(ton.kaymaCent)) : K.tonTizMutlak(miktar(ton.kaymaCent))
}
