// Ses motoru: Kotlin çekirdeğinin ürettiği eşliği çalar, isteğe bağlı eşlik kaydını eş zamanlı başlatır,
// mikrofonu AudioWorklet ile dinler ve perde ölçümlerini eser zamanına yazar.
//
// iOS Safari notları (docs/IOS-NOTLARI.md): ses bağlamı yalnızca dokunuşla başlatılabilir; mikrofon açıkken
// ses oturumu "play-and-record" olur, hoparlör sesi kısılabilir → kulaklık önerilir.
import { Calisma, PerdeBulucu } from './core'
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
