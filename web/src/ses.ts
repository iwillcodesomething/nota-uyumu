// Ses motoru: Kotlin çekirdeğinin ürettiği eşliği çalar, isteğe bağlı eşlik kaydını eş zamanlı başlatır,
// mikrofonu AudioWorklet ile dinler ve perde ölçümlerini eser zamanına yazar.
//
// iOS Safari notları (docs/IOS-NOTLARI.md): ses bağlamı yalnızca dokunuşla başlatılabilir; mikrofon açıkken
// ses oturumu "play-and-record" olur, hoparlör sesi kısılabilir → kulaklık önerilir.
import { Calisma, PerdeBulucu, gecikmeBipleri, gecikmeHesapla, kalibrasyonSinyali } from './core'
import workletUrl from './mic-worklet.js?url'
import { M } from './metinler'

const SENTEZ_HIZI = 22050
/** EK3 X0: hata paketine giren ham kaydın hızı. */
const KAYIT_HIZI = 22050
/** GOREV-6 D6: Dinle'ye basınca sesin başlaması için ses bağlamı saatinde bırakılan pay ve ilk parçanın uzunluğu. */
const BASLAMA_PAYI_SN = 0.05
const ILK_PARCA_SN = 0.5
const PARCA_SN = 2
const AKIS_ILERI_SN = 6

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
  /** Ek görev 3 §4: ayrı parti kayıtları; her biri kendi ses düzeyiyle (eser zamanında, kayma: kaydın başladığı eser saniyesi). */
  partiKayitlari?: Array<{ parti: string; buf: AudioBuffer; duzey: number; kayma: number }>
  gecikmeSn: number
  olcum?: (t: number, midi: number, guvenilir?: boolean) => void
  /** Hoparlörle söyleme (kulaklık yok): kalibrasyon + hedefi bilen değerlendirme (docs/GOREV-2-EK.md §2). */
  hoparlor?: boolean
  /**
   * Eşliksiz söyle (K-024): yalnız başlangıç notası ([akor]: öbür partilerle akor) çalar, sonra ses çıkmaz. Eşlik
   * kaydı ve parti kayıtları verilmez; mikrofon yalnız koristi duyar ve normal puanlanır.
   */
  esliksiz?: { akor: boolean }
  /**
   * EK3 X0: mikrofon sesi oturum boyunca bellekte tutulur (22,05 kHz mono; yalnız bu sekmede, hata paketine kullanıcı
   * açıkça eklerse girer). Yalnız Ayarlar → "Geliştirici yardımı" açıkken.
   */
  kayitTut?: boolean
  /** Kalibrasyon bitince: arayüz durumu ve puan verilip verilmeyeceği. */
  hoparlorDurumu?: (durum: string, puanYok: boolean, kulaklik: boolean) => void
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
  // Hoparlör modu
  private pcm: Float32Array | null = null
  private sweep: Float32Array | null = null
  private hsr = 24000
  private ts = 0
  private eksen: number[] = []
  private eksenBas = -1
  private yarimOrnek = NaN
  private kalibre = false
  private kulaklik = false
  private eksenSayac = 0
  private mikrofonAkiyor = false
  private mikrofonGeldi: (() => void) | null = null

  /** Mikrofondan ilk blok gelene kadar bekler (en çok [ms]); akış bazı tarayıcılarda açıldıktan sonra geç başlar. */
  private ilkMikrofonBlogu(ms: number): Promise<void> {
    if (this.mikrofonAkiyor) return Promise.resolve()
    return new Promise((tamam) => {
      const sure = setTimeout(() => { this.mikrofonGeldi = null; tamam() }, ms)
      this.mikrofonGeldi = () => { clearTimeout(sure); this.mikrofonGeldi = null; tamam() }
    })
  }

  /** Eksen örneği j'de hoparlöre giden ses (sweep ya da eşlik; doğrusal ara değer). */
  private refAt(j: number): number {
    if (this.sweep && j < this.sweep.length) return this.sweep[j]
    const x = (this.ts + j / this.hsr - this.t0) * SENTEZ_HIZI
    const p = this.pcm!
    const i = Math.floor(x)
    if (i < 0 || i + 1 >= p.length) return 0
    return p[i] + (p[i + 1] - p[i]) * (x - i)
  }

  /** Hoparlör modunda mikrofon blokları: 2'ye seyreltip eksene ekler; kalibrasyon sonrası hedefli zincire verir. */
  private hoparlorBlok(c: AudioContext, kare: number, veri: Float32Array): boolean {
    if (this.kulaklik || !this.sweep) return false
    const blok: number[] = []
    for (let i = 0; i < veri.length; i++) {
      const t = (kare + i) / c.sampleRate
      if (t < this.ts) continue
      if (isNaN(this.yarimOrnek)) { this.yarimOrnek = veri[i]; continue }
      blok.push((this.yarimOrnek + veri[i]) / 2); this.yarimOrnek = NaN
    }
    if (blok.length === 0) return true
    if (!this.kalibre) {
      for (const v of blok) this.eksen.push(v)
      if (this.eksen.length < this.sweep.length + this.hsr / 4) return true
      this.kalibre = true
      const baslangic = this.ts - this.t0 + this.kayma
      const k = JSON.parse(this.s.calisma.hoparlorBaslat(this.hsr, Float32Array.from(this.eksen), baslangic)) as { kulaklik: boolean; durum: string; puanYok: boolean }
      this.s.hoparlorDurumu?.(k.durum, k.puanYok, k.kulaklik)
      if (k.kulaklik) { this.kulaklik = true; return false }
      this.isleHoparlor(Float32Array.from(this.eksen), 0)
      this.eksenSayac = this.eksen.length
      this.eksen = []
      return true
    }
    this.isleHoparlor(Float32Array.from(blok), this.eksenSayac)
    this.eksenSayac += blok.length
    return true
  }

  private isleHoparlor(mik: Float32Array, bas: number) {
    const ref = new Float32Array(mik.length)
    for (let i = 0; i < mik.length; i++) ref[i] = this.refAt(bas + i)
    const t0 = performance.now()
    const o = this.s.calisma.hoparlorIsle(mik, ref)
    // 2.8: işlemci yükü (işlem süresi / ses süresi); sorun raporu ve testler okur
    const y = ((window as unknown as { __nuHoparlorYuk?: { ms: number; sn: number } }).__nuHoparlorYuk ??= { ms: 0, sn: 0 })
    y.ms += performance.now() - t0; y.sn += mik.length / this.hsr
    for (let i = 0; i + 2 < o.length; i += 3) this.s.olcum?.(o[i], o[i + 1], o[i + 2] > 0.5)
  }
  private kayma = 0
  private uzunluk = 0
  bitti = false
  onSayimSn = 0

  constructor(private s: OturumSecenekleri) {}

  /** Hazırlık (sentez + mikrofon). Kullanıcı dokunuşunun içinde çağrılmalıdır (iOS). */
  async baslat(): Promise<void> {
    const c = await sesHazirla()
    sesOturumu(this.s.dinle ? 'playback' : 'play-and-record')
    const hop = !this.s.dinle && !!this.s.hoparlor
    const kayitli = (this.s.partiKayitlari ?? []).map((k) => k.parti)
    // GOREV-6 D6: eşlik akış hâlinde, ses bağlamının kendi hızında üretilir; ilk yarım saniye hazır olunca çalmaya
    // başlar (uzun eserde bütün eseri önceden üretmek saniyeler ve yüzlerce MB alıyordu). Hoparlör modu referans için
    // bütün karışımı ister; o yol eskisi gibi tek seferde üretir.
    const esliksiz = !this.s.dinle && this.s.esliksiz
    const akisHizi = c.sampleRate
    const pcm = hop ? this.s.calisma.karisim(SENTEZ_HIZI, this.s.kendi, this.s.diger, this.s.metronom, true, this.s.piyano, hop, kayitli) : null
    const toplam = pcm ? pcm.length
      : esliksiz ? this.s.calisma.esliksizHazirla(akisHizi, esliksiz.akor)
      : this.s.calisma.karisimHazirla(akisHizi, this.s.kendi, this.s.diger, this.s.metronom, true, this.s.piyano, false, kayitli)
    this.pcm = pcm
    if (hop) {
      this.hsr = Math.round(c.sampleRate / 2)
      this.sweep = kalibrasyonSinyali(this.hsr)
      this.ts = Infinity // sweep zamanlanana kadar gelen mikrofon blokları atılır
    }
    if (!this.s.dinle) await this.mikrofonAc(c)
    if (hop) {
      // GOREV-5 T12: sweep, mikrofonun ilk bloğu geldikten sonra zamanlanır. Önce zamanlanınca mikrofon geç açılan
      // tarayıcıda (WebKit) sweep'in başı ya da tamamı kaçıyor, kalibrasyon gürültülü, yankılı ya da kulaklık sanıyordu.
      await this.ilkMikrofonBlogu(2000)
      // Kalibrasyon sweep'i eşlikten hemen önce çalar; mikrofon aynı ses bağlamının saatine göre eksene yerleşir
      const sb = c.createBuffer(1, this.sweep!.length, this.hsr)
      sb.copyToChannel(this.sweep as Float32Array<ArrayBuffer>, 0)
      const sn = c.createBufferSource(); sn.buffer = sb; sn.connect(c.destination)
      this.ts = c.currentTime + 0.25
      sn.start(this.ts)
      this.kaynaklar.push(sn)
    }
    this.kayma = this.s.calisma.oynatmaKaymasi
    this.onSayimSn = this.s.calisma.onSayimSn
    if (pcm) {
      const buf = c.createBuffer(1, pcm.length, SENTEZ_HIZI)
      buf.copyToChannel(pcm as Float32Array<ArrayBuffer>, 0)
      this.uzunluk = buf.duration
      const sentez = c.createBufferSource()
      sentez.buffer = buf
      sentez.connect(c.destination)
      this.t0 = this.ts + this.sweep!.length / this.hsr + 0.05
      sentez.start(this.t0)
      sentez.onended = () => { this.bitti = true }
      this.kaynaklar.push(sentez)
    } else {
      this.uzunluk = toplam / akisHizi
      this.akisToplam = toplam
      this.akisKonum = 0
      // İlk parça önce üretilir; başlangıç anı (ses bağlamı saatinde küçük bir pay ileride) ondan sonra seçilir
      const ilk = this.s.calisma.karisimParca(Math.round(ILK_PARCA_SN * akisHizi))
      this.t0 = c.currentTime + BASLAMA_PAYI_SN
      this.parcaYerlestir(c, ilk)
      this.akisSur(c)
    }
    ;(window as unknown as { __nuEslikSure?: number }).__nuEslikSure = this.s.eslik?.duration ?? 0
    ;(window as unknown as { __nuPartiKayitlari?: string[] }).__nuPartiKayitlari = (this.s.partiKayitlari ?? []).filter((k) => k.duzey > 0).map((k) => k.parti)
    for (const k of this.s.partiKayitlari ?? []) {
      if (k.duzey <= 0) continue
      const g = c.createGain(); g.gain.value = k.duzey; g.connect(c.destination)
      const e = c.createBufferSource(); e.buffer = k.buf; e.connect(g)
      const konum = this.kayma - k.kayma
      const sure = Math.max(0, this.s.calisma.bitis - Math.max(this.kayma, k.kayma))
      if (konum >= 0) e.start(this.t0, konum, sure)
      else e.start(this.t0 - konum, 0, sure)
      this.kaynaklar.push(e)
    }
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
    if (!navigator.mediaDevices?.getUserMedia) throw new Error(M.calisma.mikDesteklenmiyor)
    try {
      this.mikrofon = await navigator.mediaDevices.getUserMedia({
        audio: { echoCancellation: false, noiseSuppression: false, autoGainControl: false, channelCount: 1 },
      })
    } catch (e) {
      // Hatanın adı (NotAllowedError, NotFoundError…) korunur; arayüz ona göre ne yapılacağını söyler
      const ad = (e as Error)?.name
      const hata = new Error(ad === 'NotFoundError' ? M.calisma.mikYok : M.calisma.mikIzinYok)
      hata.name = ad === 'NotFoundError' ? 'NotFoundError' : 'NotAllowedError'
      throw hata
    }
    // Söylerken kulaklık takılır/çıkarılırsa kalibrasyon geçersizleşir (§2.2): bu oturumda puan verilmez
    // Eşliksiz söylerken uygulama sustuğu için ses yolu değişikliği puanı etkilemez
    if (!this.s.esliksiz) {
      this.yolDinleyici = () => this.s.hoparlorDurumu?.(M.calisma.sesYoluDegisti, true, false)
      navigator.mediaDevices.addEventListener?.('devicechange', this.yolDinleyici)
    }
    await c.audioWorklet.addModule(workletUrl)
    this.kaynakMik = c.createMediaStreamSource(this.mikrofon)
    this.dugum = new AudioWorkletNode(c, 'nu-mikrofon', { numberOfInputs: 1, numberOfOutputs: 0, channelCount: 1 })
    const bulucu = new PerdeBulucu(c.sampleRate)
    const yarimPencere = bulucu.pencereSn / 2
    // Söylerken (dinlerken değil) ve deneysel hoparlör modu dışında hedef bilgili karar
    const hedefli = !this.s.dinle && !this.s.hoparlor
    if (hedefli) this.s.calisma.hedefliBaslat(c.sampleRate)
    let ilkKare = -1
    let girisSirasi = 0
    this.dugum.port.onmessage = (ev: MessageEvent<{ kare: number; veri: Float32Array }>) => {
      if (this.bitti) return
      const { kare, veri } = ev.data
      this.mikrofonAkiyor = true
      this.mikrofonGeldi?.()
      if (this.s.kayitTut) this.kayitEkle(c, kare, veri)
      if (this.hoparlorBlok(c, kare, veri)) return
      if (ilkKare < 0) ilkKare = kare - girisSirasi
      const olc = bulucu.isle(veri)
      if (hedefli) this.s.calisma.hedefliBlok(veri)
      girisSirasi += veri.length
      for (let i = 0; i + 1 < olc.length; i += 2) {
        const ctxZamani = (ilkKare + olc[i]) / c.sampleRate
        const eserZamani = ctxZamani - this.t0 + this.kayma - yarimPencere - this.s.gecikmeSn
        if (!hedefli) { this.s.olcum?.(eserZamani, olc[i + 1]); continue }
        // GOREV-5 T1: hedef bilgili karar (Android ve ölçümlerle aynı çekirdek kodu)
        const [m, g] = this.s.calisma.hedefliKarar(eserZamani, olc[i + 1])
        this.s.olcum?.(eserZamani, m, g === 1)
      }
    }
    this.kaynakMik.connect(this.dugum)
  }

  // EK3 X0: hata paketi için oturum sesi (doğrusal ara değerle 22,05 kHz'e indirilir; en çok 15 dakika)
  private kayitParcalari: Float32Array[] = []
  private kayitUzunluk = 0
  private kayitBas = NaN
  private kayitKonum = 0
  private kayitGirdi = 0
  private kayitOnceki = 0

  private kayitEkle(c: AudioContext, kare: number, veri: Float32Array) {
    // İlk bloğun ses bağlamı zamanı; eser zamanına kayit()'ta çevrilir (mikrofon t0 belirlenmeden açılır)
    if (isNaN(this.kayitBas)) this.kayitBas = kare / c.sampleRate
    if (this.kayitUzunluk > KAYIT_HIZI * 900 || veri.length === 0) return
    const oran = c.sampleRate / KAYIT_HIZI
    const out: number[] = []
    while (this.kayitKonum < this.kayitGirdi + veri.length - 1) {
      const i = Math.floor(this.kayitKonum) - this.kayitGirdi
      const a = i < 0 ? this.kayitOnceki : veri[i], b = veri[i + 1]
      out.push(a + (b - a) * (this.kayitKonum - Math.floor(this.kayitKonum)))
      this.kayitKonum += oran
    }
    this.kayitOnceki = veri[veri.length - 1]
    this.kayitGirdi += veri.length
    this.kayitParcalari.push(Float32Array.from(out))
    this.kayitUzunluk += out.length
  }

  /** Oturumun mikrofon sesi (kayitTut açıksa): örnekler, hız ve ilk örneğin eser zamanı. */
  kayit(): { veri: Float32Array; hiz: number; baslangicSn: number } | null {
    if (!this.kayitUzunluk) return null
    const veri = new Float32Array(this.kayitUzunluk)
    let o = 0
    for (const p of this.kayitParcalari) { veri.set(p, o); o += p.length }
    return { veri, hiz: KAYIT_HIZI, baslangicSn: this.kayitBas - this.t0 + this.kayma - this.s.gecikmeSn }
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

  // GOREV-6 D6: akış hâlinde eşlik. Parçalar ses bağlamının hızında üretilir ve art arda, örnek örnek bitişik
  // zamanlanır (yeniden örnekleme yok, ek yerinde çıtırtı olmaz). Çalan yerin en az AKIS_ILERI_SN önü hazır tutulur.
  private akisToplam = 0
  private akisKonum = 0
  private akisZamanlayici = 0

  private parcaZamanla(c: AudioContext, n: number): boolean { return this.parcaYerlestir(c, this.s.calisma.karisimParca(n)) }

  private parcaYerlestir(c: AudioContext, veri: Float32Array): boolean {
    if (veri.length === 0) return false
    const b = c.createBuffer(1, veri.length, c.sampleRate)
    b.copyToChannel(veri as Float32Array<ArrayBuffer>, 0)
    const k = c.createBufferSource(); k.buffer = b; k.connect(c.destination)
    k.start(this.t0 + this.akisKonum / c.sampleRate)
    this.akisKonum += veri.length
    const son = this.akisKonum >= this.akisToplam
    k.onended = () => {
      if (son) this.bitti = true
      const i = this.kaynaklar.indexOf(k); if (i >= 0) this.kaynaklar.splice(i, 1)
    }
    this.kaynaklar.push(k)
    return true
  }

  private akisSur(c: AudioContext) {
    if (this.bitti || this.akisKonum >= this.akisToplam) return
    const ileri = this.t0 + this.akisKonum / c.sampleRate - c.currentTime
    if (ileri < AKIS_ILERI_SN) this.parcaZamanla(c, Math.round(PARCA_SN * c.sampleRate))
    this.akisZamanlayici = window.setTimeout(() => this.akisSur(c), ileri < AKIS_ILERI_SN ? 0 : 200)
  }
  /** Oynatmanın başladığı ses bağlamı zamanı. */
  get baslangicZamani() { return this.t0 }

  private yolDinleyici: (() => void) | null = null

  durdur() {
    this.bitti = true
    clearTimeout(this.akisZamanlayici)
    if (this.yolDinleyici) navigator.mediaDevices?.removeEventListener?.('devicechange', this.yolDinleyici)
    this.yolDinleyici = null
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
    try { return await f() } catch (e) { throw new Error(M.ses.olculemedi(ad, (e as Error).name)) }
  }
  const c = await asama('ses', sesHazirla)
  sesOturumu('play-and-record')
  if (!navigator.mediaDevices?.getUserMedia) throw new Error(M.calisma.mikDesteklenmiyor)
  let mik: MediaStream
  try {
    mik = await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: false, noiseSuppression: false, autoGainControl: false, channelCount: 1 } })
  } catch (e) {
    console.warn('gecikmeOlc getUserMedia:', (e as Error).name, (e as Error).message)
    throw (e as Error).name === 'NotAllowedError' ? new MikrofonIzniYok() : new Error(M.ses.olculemedi('mikrofon', (e as Error).name))
  }
  const b = gecikmeBipleri()
  const midi = b[b.length - 1], bipler = Array.from(b.slice(0, -1))
  await asama('worklet', () => c.audioWorklet.addModule(workletUrl))
  const kaynak = await asama('kaynak', () => c.createMediaStreamSource(mik))
  const dugum = await asama('dugum', () => new AudioWorkletNode(c, 'nu-mikrofon', { numberOfInputs: 1, numberOfOutputs: 0, channelCount: 1 }))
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

/**
 * Görev 7 §6.3 (cihaz kontrolü): mikrofondan [sn] saniye ham kayıt (söyleme zinciriyle aynı worklet). Bellekte kalır,
 * saklanmaz. Dönüş: örnekler ve örnekleme hızı.
 */
export async function mikrofonKaydet(sn: number): Promise<{ ses: Float32Array; sr: number }> {
  const c = await sesHazirla()
  sesOturumu('play-and-record')
  if (!navigator.mediaDevices?.getUserMedia) throw new Error(M.calisma.mikDesteklenmiyor)
  let mik: MediaStream
  try {
    mik = await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: false, noiseSuppression: false, autoGainControl: false, channelCount: 1 } })
  } catch (e) {
    throw (e as Error).name === 'NotAllowedError' ? new MikrofonIzniYok() : new Error(M.ses.olculemedi('mikrofon', (e as Error).name))
  }
  await c.audioWorklet.addModule(workletUrl)
  const kaynak = c.createMediaStreamSource(mik)
  const dugum = new AudioWorkletNode(c, 'nu-mikrofon', { numberOfInputs: 1, numberOfOutputs: 0, channelCount: 1 })
  const parcalar: Float32Array[] = []
  dugum.port.onmessage = (ev: MessageEvent<{ kare: number; veri: Float32Array }>) => { parcalar.push(ev.data.veri.slice()) }
  kaynak.connect(dugum)
  await new Promise((r) => setTimeout(r, sn * 1000))
  kaynak.disconnect(); dugum.port.onmessage = null; mik.getTracks().forEach((t) => t.stop())
  sesOturumu('playback')
  const n = parcalar.reduce((a, p) => a + p.length, 0)
  const ses = new Float32Array(n)
  let i = 0
  for (const p of parcalar) { ses.set(p, i); i += p.length }
  return { ses, sr: c.sampleRate }
}

/** Görev 7 §6.3: tarayıcının bildirdiği çalma gecikmesi (ms): outputLatency (Safari'de yok) + baseLatency. */
export async function dinleGecikmesiMs(): Promise<number | null> {
  const c = await sesHazirla()
  const cikis = (c as AudioContext & { outputLatency?: number }).outputLatency
  const taban = c.baseLatency
  if (cikis == null && taban == null) return null
  return ((cikis ?? 0) + (taban ?? 0)) * 1000
}
