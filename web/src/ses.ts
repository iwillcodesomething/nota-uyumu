// Ses motoru: Kotlin çekirdeğinin ürettiği eşliği çalar, isteğe bağlı eşlik kaydını eş zamanlı başlatır,
// mikrofonu AudioWorklet ile dinler ve perde ölçümlerini eser zamanına yazar.
//
// iOS Safari notları (docs/IOS-NOTLARI.md): ses bağlamı yalnızca dokunuşla başlatılabilir; mikrofon açıkken
// ses oturumu "play-and-record" olur, hoparlör sesi kısılabilir → kulaklık önerilir.
import { Calisma, PerdeBulucu, gecikmeBipleri, gecikmeHesapla } from './core'
import workletUrl from './mic-worklet.js?url'

const SENTEZ_HIZI = 22050

export interface OturumSecenekleri {
  calisma: Calisma
  dinle: boolean // true: yalnız dinle, false: söyle (mikrofon)
  kendi: number
  diger: number
  metronom: boolean
  piyano: number
  eslik?: AudioBuffer | null
  eslikDuzeyi: number
  eslikKayma: number
  gecikmeSn: number
  olcum?: (t: number, midi: number) => void
}

let ctx: AudioContext | null = null

/** Ses bağlamını (dokunuş sırasında) hazırlar. iOS'ta ilk dokunuşta çağrılmalıdır. */
export async function sesHazirla(): Promise<AudioContext> {
  if (!ctx) {
    const AC = window.AudioContext ?? (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext
    ctx = new AC({ latencyHint: 'interactive' })
    // Uçtan uca testlerdeki sahte mikrofon aynı ses bağlamını kullanır
    ;(window as unknown as { __nuSesBaglami?: AudioContext }).__nuSesBaglami = ctx
  }
  if (ctx.state !== 'running') await ctx.resume()
  return ctx
}

const sesCozumOnbellegi = new WeakMap<ArrayBuffer, Promise<AudioBuffer>>()
export function sesCoz(veri: ArrayBuffer): Promise<AudioBuffer> {
  let p = sesCozumOnbellegi.get(veri)
  if (!p) {
    p = sesHazirla().then((c) => c.decodeAudioData(veri.slice(0)))
    sesCozumOnbellegi.set(veri, p)
  }
  return p
}

type AudioSessionNav = Navigator & { audioSession?: { type: string } }
function sesOturumu(tur: 'playback' | 'play-and-record') {
  const s = (navigator as AudioSessionNav).audioSession
  if (s) try { s.type = tur } catch { /* eski Safari */ }
}

export class Oturum {
  private kaynaklar: AudioScheduledSourceNode[] = []
  private mikrofon: MediaStream | null = null
  private dugum: AudioWorkletNode | null = null
  private kaynakMik: MediaStreamAudioSourceNode | null = null
  private t0 = 0
  private kayma = 0
  private uzunluk = 0
  bitti = false
  onSayimSn = 0

  constructor(private s: OturumSecenekleri) {}

  /** Hazırlık (sentez + mikrofon). Kullanıcı dokunuşunun içinde çağrılmalıdır (iOS). */
  async baslat(): Promise<void> {
    const c = await sesHazirla()
    sesOturumu(this.s.dinle ? 'playback' : 'play-and-record')
    if (!this.s.dinle) await this.mikrofonAc(c)
    const pcm = this.s.calisma.karisim(SENTEZ_HIZI, this.s.kendi, this.s.diger, this.s.metronom, true, this.s.piyano)
    this.kayma = this.s.calisma.oynatmaKaymasi
    this.onSayimSn = this.s.calisma.onSayimSn
    const buf = c.createBuffer(1, pcm.length, SENTEZ_HIZI)
    buf.copyToChannel(pcm as Float32Array<ArrayBuffer>, 0)
    this.uzunluk = buf.duration
    const sentez = c.createBufferSource()
    sentez.buffer = buf
    sentez.connect(c.destination)
    this.t0 = c.currentTime + 0.15
    sentez.start(this.t0)
    sentez.onended = () => { this.bitti = true }
    this.kaynaklar.push(sentez)
    ;(window as unknown as { __nuEslikSure?: number }).__nuEslikSure = this.s.eslik?.duration ?? 0
    if (this.s.eslik && this.s.eslikDuzeyi > 0) {
      const g = c.createGain(); g.gain.value = this.s.eslikDuzeyi; g.connect(c.destination)
      const e = c.createBufferSource(); e.buffer = this.s.eslik; e.connect(g)
      // Kaydın t anı eser zamanı (t + eslikKayma)'ya denk gelir. Oynatma t=0 → eser zamanı this.kayma.
      const kayitKonumu = this.kayma - this.s.eslikKayma
      const bitisEser = this.s.calisma.bitis
      const sure = Math.max(0, bitisEser - Math.max(this.kayma, this.s.eslikKayma))
      if (kayitKonumu >= 0) e.start(this.t0, kayitKonumu, sure)
      else e.start(this.t0 - kayitKonumu, 0, sure)
      this.kaynaklar.push(e)
    }
  }

  private async mikrofonAc(c: AudioContext) {
    if (!navigator.mediaDevices?.getUserMedia) throw new Error('Bu tarayıcı mikrofonu desteklemiyor.')
    try {
      this.mikrofon = await navigator.mediaDevices.getUserMedia({
        audio: { echoCancellation: false, noiseSuppression: false, autoGainControl: false, channelCount: 1 },
      })
    } catch {
      throw new Error('Mikrofon izni verilmedi. Tarayıcı ayarlarından bu siteye mikrofon izni ver.')
    }
    await c.audioWorklet.addModule(workletUrl)
    this.kaynakMik = c.createMediaStreamSource(this.mikrofon)
    this.dugum = new AudioWorkletNode(c, 'nu-mikrofon', { numberOfInputs: 1, numberOfOutputs: 0, channelCount: 1 })
    const bulucu = new PerdeBulucu(c.sampleRate)
    const yarimPencere = bulucu.pencereSn / 2
    let ilkKare = -1
    let girisSirasi = 0
    this.dugum.port.onmessage = (ev: MessageEvent<{ kare: number; veri: Float32Array }>) => {
      if (this.bitti) return
      const { kare, veri } = ev.data
      if (ilkKare < 0) ilkKare = kare - girisSirasi
      const olc = bulucu.isle(veri)
      girisSirasi += veri.length
      for (let i = 0; i + 1 < olc.length; i += 2) {
        const ctxZamani = (ilkKare + olc[i]) / c.sampleRate
        const eserZamani = ctxZamani - this.t0 + this.kayma - yarimPencere - this.s.gecikmeSn
        this.s.olcum?.(eserZamani, olc[i + 1])
      }
    }
    this.kaynakMik.connect(this.dugum)
  }

  /** Şu an duyulan sesin eser zamanı (saniye). */
  eserZamani(): number {
    if (!ctx) return this.kayma
    const cikis = (ctx as AudioContext & { outputLatency?: number }).outputLatency ?? 0
    return ctx.currentTime - this.t0 - cikis - ctx.baseLatency + this.kayma
  }

  /** 0..1 ilerleme */
  ilerleme(): number {
    const b = this.s.calisma.baslangic, e = this.s.calisma.bitis
    return Math.min(1, Math.max(0, (this.eserZamani() - b) / Math.max(0.001, e - b)))
  }

  get toplamSn() { return this.uzunluk }
  /** Oynatmanın başladığı ses bağlamı zamanı. */
  get baslangicZamani() { return this.t0 }

  durdur() {
    this.bitti = true
    for (const k of this.kaynaklar) try { k.stop() } catch { /* zaten durmuş */ }
    this.kaynaklar = []
    try { this.kaynakMik?.disconnect() } catch { /* */ }
    if (this.dugum) { this.dugum.port.onmessage = null; try { this.dugum.disconnect() } catch { /* */ } }
    this.mikrofon?.getTracks().forEach((t) => t.stop())
    this.mikrofon = null
    sesOturumu('playback')
  }
}

/**
 * Otomatik gecikme ölçümü (Android ile aynı yöntem; core GecikmeOlcumu): bilinen anlarda 880 Hz bipler çalınır,
 * mikrofon söyleme sırasındaki zincirin aynısıyla (AudioWorklet + PerdeBulucu, aynı zaman eşlemesi) dinler.
 * Dönüş: gecikme (ms) ya da ölçülemediyse -1.
 */
export class MikrofonIzniYok extends Error {}

export async function gecikmeOlc(): Promise<number> {
  const asama = async <T>(ad: string, f: () => Promise<T> | T): Promise<T> => {
    try { return await f() } catch (e) { throw new Error(`Ölçülemedi (${ad}: ${(e as Error).name}). Sayfayı yenileyip yeniden dene.`) }
  }
  const c = await asama('ses', sesHazirla)
  sesOturumu('play-and-record')
  if (!navigator.mediaDevices?.getUserMedia) throw new Error('Bu tarayıcı mikrofonu desteklemiyor.')
  let mik: MediaStream
  try {
    mik = await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: false, noiseSuppression: false, autoGainControl: false, channelCount: 1 } })
  } catch (e) {
    console.warn('gecikmeOlc getUserMedia:', (e as Error).name, (e as Error).message)
    throw (e as Error).name === 'NotAllowedError' ? new MikrofonIzniYok() : new Error(`Ölçülemedi (mikrofon: ${(e as Error).name}).`)
  }
  const b = gecikmeBipleri()
  const midi = b[b.length - 1], bipler = Array.from(b.slice(0, -1))
  await asama('worklet', () => c.audioWorklet.addModule(workletUrl))
  const kaynak = await asama('kaynak', () => c.createMediaStreamSource(mik))
  const dugum = await asama('düğüm', () => new AudioWorkletNode(c, 'nu-mikrofon', { numberOfInputs: 1, numberOfOutputs: 0, channelCount: 1 }))
  const bulucu = new PerdeBulucu(c.sampleRate)
  const yarim = bulucu.pencereSn / 2
  const t0 = c.currentTime + 0.3
  const zamanlar: number[] = [], midiler: number[] = []
  let ilkKare = -1, sira = 0
  dugum.port.onmessage = (ev: MessageEvent<{ kare: number; veri: Float32Array }>) => {
    const { kare, veri } = ev.data
    if (ilkKare < 0) ilkKare = kare - sira
    const olc = bulucu.isle(veri)
    sira += veri.length
    for (let i = 0; i + 1 < olc.length; i += 2) { zamanlar.push((ilkKare + olc[i]) / c.sampleRate - t0 - yarim); midiler.push(olc[i + 1]) }
  }
  kaynak.connect(dugum)
  const frek = 440 * Math.pow(2, (midi - 69) / 12)
  for (const t of bipler) {
    const o = c.createOscillator(), g = c.createGain()
    o.frequency.value = frek; g.gain.setValueAtTime(0, t0 + t); g.gain.linearRampToValueAtTime(0.5, t0 + t + 0.005)
    g.gain.setValueAtTime(0.5, t0 + t + 0.29); g.gain.linearRampToValueAtTime(0, t0 + t + 0.3)
    o.connect(g); g.connect(c.destination); o.start(t0 + t); o.stop(t0 + t + 0.32)
  }
  await new Promise((r) => setTimeout(r, (bipler[bipler.length - 1] + 1.2 + 0.3) * 1000))
  kaynak.disconnect(); dugum.port.onmessage = null; mik.getTracks().forEach((t) => t.stop())
  sesOturumu('playback')
  return gecikmeHesapla(Float64Array.from(zamanlar), Float64Array.from(midiler))
}
