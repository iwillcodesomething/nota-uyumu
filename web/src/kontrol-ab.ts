// v5 hikâye 6 (web): Kontrol sonucunda hata satırına dokununca A/B dinleme. Önce doğrusu (çekirdeğin sentezi, Android
// KontrolDinleyici ile aynı SynthRenderer; yalnız o satırın notaları), 300 ms ara, sonra koristin kaydından o dilim
// (±0,15 sn pay, ses düzeyi dengelenmiş). Ses yalnız bu cihazda: kayıt IndexedDB'den (kontrol-depo) okunur, ağ yok (R-1).
// Kayıt yoksa (eski kayıt, saklanamayan büyük dosya) yalnız doğrusu çalar ve bu söylenir.
import { Calisma } from './core'
import { sesHazirla } from './ses'
import { AB_ARA_MS, AB_PAY_SN, abNotaJson, type AbNota } from './kontrol-tur'

export type AbFaz = 'hazirlaniyor' | 'dogrusu' | 'senin' | 'bitti' | 'olmadi'

/** Hazırlanan tek parça: doğrusu, ara, kayıt dilimi. [kayitBasi] < 0: kayıttan dilim yok. */
export interface AbParca { ornekler: Float32Array; hiz: number; dogruSonu: number; kayitBasi: number }

/** Doğru notaların sentezi ([hiz] Hz, tepe 0,6). */
export function dogruSentez(notalar: AbNota[], hiz: number): Float32Array {
  const c = new Calisma(abNotaJson(notalar), 'ab', 100, 1, 1, 50, false)
  const x = Float32Array.from(c.karisim(hiz, 1, 0, false, false, 0))
  dengele(x)
  return x
}

function dengele(x: Float32Array) {
  let tepe = 0
  for (let i = 0; i < x.length; i++) tepe = Math.max(tepe, Math.abs(x[i]))
  if (tepe > 1e-4) { const k = 0.6 / tepe; for (let i = 0; i < x.length; i++) x[i] *= k }
}

/** Kayıttan [aralik] ± [AB_PAY_SN] dilimi, [hedefHiz]'a çevrilmiş, ses düzeyi dengelenmiş; çok kısa ya da boşsa null. */
export function dilimle(kayit: Float32Array, hiz: number, aralik: [number, number], hedefHiz = hiz): Float32Array | null {
  const a = Math.min(kayit.length, Math.max(0, Math.floor((aralik[0] - AB_PAY_SN) * hiz)))
  const b = Math.min(kayit.length, Math.max(0, Math.floor((aralik[1] + AB_PAY_SN) * hiz)))
  if (b - a < hiz / 20) return null
  const d = yenidenOrnekle(kayit.subarray(a, b), hiz, hedefHiz)
  dengele(d)
  return d
}

/** Doğrusal ara değerle hız çevirme (yalnız dinletmek için; ölçüm yolunda kullanılmaz). Aynı hızda kopya döner. */
function yenidenOrnekle(x: Float32Array, hiz: number, hedef: number): Float32Array {
  if (hiz === hedef) return x.slice()
  const n = Math.max(1, Math.round((x.length * hedef) / hiz))
  const y = new Float32Array(n)
  for (let i = 0; i < n; i++) {
    const t = (i * hiz) / hedef, j = Math.floor(t), f = t - j
    y[i] = j + 1 < x.length ? x[j] + (x[j + 1] - x[j]) * f : x[Math.min(j, x.length - 1)]
  }
  return y
}

/** Doğrusu + ara + kayıt dilimi (hepsi [hiz] Hz). */
export function parcaKur(dogru: Float32Array, dilim: Float32Array | null, hiz: number): AbParca {
  if (!dilim) return { ornekler: dogru, hiz, dogruSonu: dogru.length, kayitBasi: -1 }
  const ara = Math.round((hiz * AB_ARA_MS) / 1000)
  const x = new Float32Array(dogru.length + ara + dilim.length)
  x.set(dogru, 0)
  x.set(dilim, dogru.length + ara)
  return { ornekler: x, hiz, dogruSonu: dogru.length, kayitBasi: dogru.length + ara }
}

// ------------------------------------------------------------------ çözülmüş kayıt önbelleği (son açılan kontrol)

let onbellek: { id: string; ses: Float32Array; hiz: number } | null = null

/** Kaydı çözer (tek kanal, ses bağlamının hızında); aynı kontrol için bir kez. Çözülemezse null. */
export async function kayitCoz(id: string, veri: ArrayBuffer): Promise<{ ses: Float32Array; hiz: number } | null> {
  if (onbellek?.id === id) return onbellek
  try {
    const c = await sesHazirla()
    const b = await c.decodeAudioData(veri.slice(0))
    const n = b.length, k = b.numberOfChannels
    const ses = new Float32Array(n)
    for (let j = 0; j < k; j++) { const v = b.getChannelData(j); for (let i = 0; i < n; i++) ses[i] += v[i] / k }
    onbellek = { id, ses, hiz: b.sampleRate }
    return onbellek
  } catch { return null }
}

// ------------------------------------------------------------------ çalma

interface Calan { kaynak: AudioBufferSourceNode; zaman: number[] }
let calan: Calan | null = null
let nesil = 0

/** Son çalınan parça; yalnız uçtan uca testler okur (sesin içeriği sınanır). */
export let sonParca: AbParca | null = null

/** Çalan A/B'yi durdurur (ekran değişince, Durdur, yeni satır). */
export function abDurdur() {
  nesil++
  if (!calan) return
  calan.zaman.forEach((t) => clearTimeout(t))
  try { calan.kaynak.stop() } catch { /* zaten bitti */ }
  calan.kaynak.disconnect()
  calan = null
}

/**
 * Parçayı çalar; [faz] 'dogrusu', kayıt dilimi başlayınca 'senin', bitince 'bitti' ile çağrılır. Başka bir çalma
 * başlarsa ya da [abDurdur] çağrılırsa bu çalmanın geri çağrımları susar.
 */
export async function abCal(p: AbParca, faz: (f: AbFaz) => void): Promise<void> {
  abDurdur()
  const benim = ++nesil
  const c = await sesHazirla()
  if (benim !== nesil) return
  const buf = c.createBuffer(1, p.ornekler.length, p.hiz)
  buf.copyToChannel(p.ornekler as Float32Array<ArrayBuffer>, 0)
  const kaynak = c.createBufferSource()
  kaynak.buffer = buf
  kaynak.connect(c.destination)
  const zaman: number[] = []
  calan = { kaynak, zaman }
  sonParca = p
  ;(window as unknown as { __nuAbParca?: AbParca }).__nuAbParca = p // uçtan uca testler sesin içeriğini sınar
  kaynak.onended = () => { if (benim === nesil) { calan = null; faz('bitti') } }
  kaynak.start()
  faz('dogrusu')
  if (p.kayitBasi >= 0) zaman.push(window.setTimeout(() => { if (benim === nesil) faz('senin') }, (p.kayitBasi / p.hiz) * 1000))
}
