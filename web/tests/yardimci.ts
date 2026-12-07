import { zipSync, strToU8 } from 'fflate'
import type { Page } from '@playwright/test'

/**
 * Test eseri: 4/4, ♩=120, 4 ölçü, iki parti. Bas: Do3 Re3 Mi3 Fa3 (ölçü başına bir birlik), Soprano: üstte akor.
 * Biçim: docs/PAKET-BICIMI.md (nota.json sürüm 1).
 */
export function testNotasi(): string {
  const olculer = [0, 1, 2, 3].map((i) => ({ etiket: String(i + 1), bas: i * 2, son: (i + 1) * 2, vuruslar: [0, 0.5, 1, 1.5].map((b) => i * 2 + b), ceyrek: 4 }))
  const bas = [48, 50, 52, 53].map((m, i) => [m, i * 2, 2, i + 1, i + 1])
  const sop = [72, 74, 76, 77].map((m, i) => [m, i * 2, 2, i + 1, i + 11, i === 0 ? 'Ey' : undefined].filter((x) => x !== undefined))
  return JSON.stringify({
    bicim: 'nota-uyumu-nota', surum: 1, baslik: 'Test Korali', besteci: 'Deneme', tempo: 120, kayittan: false,
    olculer,
    partiler: [
      { id: 'p0-v1', ad: 'Soprano', parti: 'Soprano', notalar: sop },
      { id: 'p1-v1', ad: 'Bas', parti: 'Bas', notalar: bas },
    ],
  })
}

/** Mono 16 bit WAV (her tarayıcı çözer). */
export function wav(ornekler: Float32Array, hiz = 22050): Uint8Array {
  const b = new ArrayBuffer(44 + ornekler.length * 2), v = new DataView(b)
  const yaz = (o: number, t: string) => { for (let i = 0; i < t.length; i++) v.setUint8(o + i, t.charCodeAt(i)) }
  yaz(0, 'RIFF'); v.setUint32(4, 36 + ornekler.length * 2, true); yaz(8, 'WAVEfmt '); v.setUint32(16, 16, true)
  v.setUint16(20, 1, true); v.setUint16(22, 1, true); v.setUint32(24, hiz, true); v.setUint32(28, hiz * 2, true)
  v.setUint16(32, 2, true); v.setUint16(34, 16, true); yaz(36, 'data'); v.setUint32(40, ornekler.length * 2, true)
  ornekler.forEach((x, i) => v.setInt16(44 + i * 2, Math.max(-1, Math.min(1, x)) * 32767, true))
  return new Uint8Array(b)
}

/** Kayda göre hazırlanmış (kayittan) test eseri: çalışma sesi = bas partisinin sinüs hâli, 8 sn. */
export function kayitliTestPaketi(): Buffer {
  const nota = JSON.parse(testNotasi()); nota.kayittan = true
  const hiz = 22050, ses = new Float32Array(hiz * 8)
  const bas = [48, 50, 52, 53]
  for (let i = 0; i < ses.length; i++) { const f = 440 * Math.pow(2, (bas[Math.min(3, Math.floor(i / hiz / 2))] - 69) / 12); ses[i] = 0.3 * Math.sin(2 * Math.PI * f * i / hiz) }
  const manifest = {
    bicim: 'nota-uyumu-koro-paketi', surum: 1, baslik: 'Kayıtlı Test',
    eserler: [{ id: 'kayitli', baslik: 'Kayıtlı Test', besteci: null, tempo: 120, sesGruplari: ['Soprano', 'Bas'], nota: 'eserler/1/nota.json',
      sesler: [{ dosya: 'eserler/1/ses-1.wav', tur: 'audio/wav', ad: 'Çalışma sesi', parti: null, rol: 'eslik', kayma: 0 }], sayfalar: [] }],
  }
  return Buffer.from(zipSync({ 'paket.json': strToU8(JSON.stringify(manifest)), 'eserler/1/nota.json': strToU8(JSON.stringify(nota)), 'eserler/1/ses-1.wav': wav(ses, hiz) }))
}

/** Ek görev 3 §4: her partinin ayrı kaydı olan paket (tutti yok). */
export function partiKayitliTestPaketi(): Buffer {
  const hiz = 22050
  const ton = (midiler: number[]) => {
    const x = new Float32Array(hiz * 8)
    for (let i = 0; i < x.length; i++) { const f = 440 * Math.pow(2, (midiler[Math.min(3, Math.floor(i / hiz / 2))] - 69) / 12); x[i] = 0.2 * Math.sin(2 * Math.PI * f * i / hiz) }
    return x
  }
  const manifest = {
    bicim: 'nota-uyumu-koro-paketi', surum: 1, baslik: 'Parti Kayıtlı',
    eserler: [{ id: 'parti-kayitli', baslik: 'Parti Kayıtlı', besteci: null, tempo: 120, sesGruplari: ['Soprano', 'Bas'], nota: 'eserler/1/nota.json',
      sesler: [
        { dosya: 'eserler/1/ses-1.wav', tur: 'audio/wav', ad: 'Soprano kaydı', parti: 'p0-v1', rol: 'eslik', kayma: 0 },
        { dosya: 'eserler/1/ses-2.wav', tur: 'audio/wav', ad: 'Bas kaydı', parti: 'p1-v1', rol: 'eslik', kayma: 0 },
      ], sayfalar: [] }],
  }
  return Buffer.from(zipSync({ 'paket.json': strToU8(JSON.stringify(manifest)), 'eserler/1/nota.json': strToU8(testNotasi()),
    'eserler/1/ses-1.wav': wav(ton([72, 74, 76, 77]), hiz), 'eserler/1/ses-2.wav': wav(ton([48, 50, 52, 53]), hiz) }))
}

export function testPaketi(nota = testNotasi()): Buffer {
  const manifest = {
    bicim: 'nota-uyumu-koro-paketi', surum: 1, uygulama: 'test', olusturma: '2026-11-30T00:00:00Z', baslik: 'Test Konseri',
    eserler: [{ id: 'test-korali', baslik: 'Test Korali', besteci: 'Deneme', tempo: 120, sesGruplari: ['Soprano', 'Bas'], nota: 'eserler/1/nota.json', musicxml: null, sesler: [], sayfalar: [] }],
  }
  return Buffer.from(zipSync({ 'paket.json': strToU8(JSON.stringify(manifest)), 'eserler/1/nota.json': strToU8(nota) }))
}

/**
 * v5 Kontrol (gerçek motor) için eser: 4/4, ♩=120, 8 ölçü, ölçü başına dört dörtlük. Bas ezgisinde ölçü 1–3 = 5–7 (özdeş
 * bölüm: o bölümü söyleyen kayıt eserde tek yere oturmaz). Soprano ayrı bir ezgi. Çekirdekteki
 * `KontrolUctanUcaTest` (ozdesBolum…, basPartisi…) aynı bas ezgisini sınar.
 */
export const KONTROL_BAS = [48, 50, 52, 53, 55, 53, 52, 50, 52, 55, 57, 55, 53, 52, 50, 47, 48, 50, 52, 53, 55, 53, 52, 50, 52, 55, 57, 55, 53, 52, 50, 48]
const KONTROL_SOP = [72, 71, 69, 67, 69, 71, 72, 74, 76, 74, 72, 71, 69, 67, 65, 64, 65, 67, 69, 71, 72, 71, 69, 67, 69, 71, 72, 74, 72, 71, 69, 72]

export function kontrolPaketi(): Buffer {
  const olculer = Array.from({ length: 8 }, (_, i) => ({ etiket: String(i + 1), bas: i * 2, son: (i + 1) * 2, vuruslar: [0, 0.5, 1, 1.5].map((b) => i * 2 + b), ceyrek: 4 }))
  const notalar = (ezgi: number[], grup: number) => ezgi.map((m, i) => [m, i * 0.5, 0.5, Math.floor(i / 4) + 1, grup + i])
  return testPaketi(JSON.stringify({
    bicim: 'nota-uyumu-nota', surum: 1, baslik: 'Test Korali', besteci: 'Deneme', tempo: 120, kayittan: false, olculer,
    partiler: [
      { id: 'p0-v1', ad: 'Soprano', parti: 'Soprano', notalar: notalar(KONTROL_SOP, 100) },
      { id: 'p1-v1', ad: 'Bas', parti: 'Bas', notalar: notalar(KONTROL_BAS, 1) },
    ],
  }))
}

/**
 * Söylenmiş gibi sentetik kayıt (WAV): [midiler] 0,8 sn'den art arda [adim] sn arayla (varsayılan 0,5), her biri adim − 0,03 sn; 6 harmonik (1/k), 30 ms atak,
 * 40 ms bırakma, gecikmeli ±30 c vibrato, −55 dB taban gürültüsü (çekirdek `X4Sentez` gibi). Gerçek kayıt değil (telif yok).
 */
export function soylenmisKayit(midiler: number[], hiz = 22050, adim = 0.5) {
  const x = new Float32Array(Math.floor((0.8 + midiler.length * adim + 0.8) * hiz))
  midiler.forEach((m, k) => {
    const i0 = Math.floor((0.8 + k * adim) * hiz), uzun = adim - 0.03
    let faz = 0
    for (let i = i0; i < Math.min(x.length, i0 + Math.floor(uzun * hiz)); i++) {
      const t = (i - i0) / hiz
      const vib = 30 * Math.min(1, Math.max(0, (t - 0.15) / 0.15)) * Math.sin(2 * Math.PI * 5.5 * t)
      faz += (2 * Math.PI * 440 * Math.pow(2, (m - 69 + vib / 100) / 12)) / hiz
      const z = Math.min(1, t / 0.03) * Math.min(1, Math.max(0, (uzun - t) / 0.04))
      let v = 0
      for (let h = 1; h <= 6; h++) v += Math.sin(h * faz) / h
      x[i] += 0.25 * z * v
    }
  })
  let d = 5
  const genlik = Math.pow(10, -55 / 20)
  for (let i = 0; i < x.length; i++) { d = (Math.imul(1664525, d) + 1013904223) >>> 0; x[i] += genlik * (d / 4294967296 - 0.5) }
  return { name: 'kayit.wav', mimeType: 'audio/wav', buffer: Buffer.from(wav(x, hiz)) }
}

/** Çok eserli paket (UYUM #132): iki eser, ikincisi tek partili (Alto). */
export function cokEserliPaket(): Buffer {
  const ikinci = JSON.parse(testNotasi())
  ikinci.baslik = 'İkinci Eser'
  ikinci.partiler = [{ ...ikinci.partiler[1], id: 'p0-v1', ad: 'Alto', parti: 'Alto' }]
  const manifest = {
    bicim: 'nota-uyumu-koro-paketi', surum: 1, uygulama: 'test', olusturma: '2026-12-01T00:00:00Z', baslik: 'Bahar Konseri',
    eserler: [
      { id: 'test-korali', baslik: 'Test Korali', besteci: 'Deneme', tempo: 120, sesGruplari: ['Soprano', 'Bas'], nota: 'eserler/1/nota.json', musicxml: null, sesler: [], sayfalar: [] },
      { id: 'ikinci', baslik: 'İkinci Eser', besteci: null, tempo: 120, sesGruplari: ['Alto'], nota: 'eserler/2/nota.json', musicxml: null, sesler: [], sayfalar: [] },
    ],
  }
  return Buffer.from(zipSync({ 'paket.json': strToU8(JSON.stringify(manifest)), 'eserler/1/nota.json': strToU8(testNotasi()), 'eserler/2/nota.json': strToU8(JSON.stringify(ikinci)) }))
}

/**
 * Sahte mikrofonun sesi. 'ses' (varsayılan): sentetik insan sesi, kaynak-süzgeç modeli: her notada 20 harmonik, genlik
 * 1/k × ünlü biçimleyicileri (formant ≈500, 1100, 2500 Hz; "a"/"o" arası), şarkı vibratosu ±25 cent 5,5 Hz (vibratosuz
 * düz ses sessizlikten sonraki ilk notada kapıya takılabiliyordu: yerelde 17 koşunun 4'ünde ilk ölçü "arkaplan" sayıldı,
 * vibratoyla 24 koşuda 0; CI iphone form testi). Söyle sonrası kapı (EK3 X2, mn04) insan sesi
 * olmayanı "yabancı" sayar; yalın sinüs insan sesi değildir ve kapı onu büyük ölçüde kapatır (ürün davranışı, K-047).
 * 'konusma': aynı ses, ama perdesi tonlama gibi kayan (±3 yarım ses, 3,7 Hz) ve hece ritmiyle (4 Hz) açılıp kapanan;
 * şarkı değil konuşmaya benzer, kapı onu yabancı sayar (kapının "arka planda konuşma" yolunu sınamak için). Yalın sinüs bu
 * iş için kullanılmaz: kapı onu zamanlamaya göre kimi koşuda %80, kimi koşuda %20 kapatıyor (CI 326'da oynak).
 * 'sinus': yalın sinüs (eski sahte mikrofon).
 */
export type SahteSes = 'ses' | 'konusma' | 'sinus'

/**
 * Sahte mikrofon: getUserMedia, uygulamanın kendi ses bağlamında bir osilatör akışı döndürür. Oturum başlayınca
 * uygulama __nuTestBasladi kancasını çağırır; partinin notaları tam zamanında (+ kaydırma yarım ses) çalınır.
 */
export async function sahteMikrofon(page: Page, kaydirma = 0, tur: SahteSes = 'ses') {
  await page.addInitScript(([k, sesTuru]) => {
    const w = window as unknown as Record<string, any>
    w.__nuKaydirma = k
    // WebKit'te navigator.mediaDevices örneğine atama kalıcı olmuyor (o zaman WebKit'in kendi deneme mikrofonu
    // kullanılıyordu); prototipe tanımlanır
    Object.defineProperty(MediaDevices.prototype, 'getUserMedia', { configurable: true, writable: true, value: async () => {
      const c: AudioContext = w.__nuSesBaglami
      const osc = c.createOscillator()
      const g = c.createGain(); g.gain.value = 0
      const dest = c.createMediaStreamDestination()
      if (sesTuru === 'sinus') osc.connect(g)
      g.connect(dest); osc.start()
      w.__nuSahte = { osc, g }
      return dest.stream
    } })
    /** Sentetik ünlü: f0'a göre harmonik genlikleri (1/k × biçimleyici zarfı); PeriodicWave tepe değere göre düzgelenir. */
    const unlu = (c: AudioContext, f: number) => {
      const H = 20, re = new Float32Array(H + 1), im = new Float32Array(H + 1)
      const tepe = (x: number, m: number, s: number) => Math.exp(-((x - m) ** 2) / (2 * s * s))
      for (let h = 1; h <= H; h++) {
        const fh = f * h
        im[h] = (tepe(fh, 500, 200) + 0.7 * tepe(fh, 1100, 250) + 0.3 * tepe(fh, 2500, 400) + 0.05) / h
      }
      return c.createPeriodicWave(re, im)
    }
    w.__nuTestBasladi = (b: { t0: number; kayma: number; notalar: number[]; dinle: boolean }) => {
      w.__nuTestBilgi = b
      if (b.dinle || !w.__nuSahte) return
      const { osc, g } = w.__nuSahte
      const c: AudioContext = w.__nuSesBaglami
      for (let i = 0; i < b.notalar.length; i += 4) {
        const st = b.notalar[i], du = b.notalar[i + 1], m = b.notalar[i + 2] + w.__nuKaydirma
        const t = b.t0 + (st - b.kayma)
        const f = 440 * Math.pow(2, (m - 69) / 12)
        if (sesTuru === 'sinus') osc.frequency.setValueAtTime(f, t)
        else {
          const bas = Math.max(c.currentTime, t), son = Math.max(c.currentTime, t + du)
          const o = c.createOscillator()
          o.setPeriodicWave(unlu(c, f)); o.frequency.value = f
          if (sesTuru === 'ses') {
            // Şarkı vibratosu: ±25 cent, 5,5 Hz (insan sesinde 5–7 Hz); notanın ortalama perdesi değişmez
            const l = c.createOscillator(), d = c.createGain()
            l.frequency.value = 5.5; d.gain.value = 25
            l.connect(d); d.connect(o.detune); l.start(bas); l.stop(son)
            o.connect(g)
          }
          else {
            // Konuşma: perde ±3 yarım ses 3,7 Hz'te kayar (tonlama), genlik 4 Hz'te açılıp kapanır (hece ritmi)
            const lfo = (hz: number, derinlik: number, hedef: AudioParam) => {
              const l = c.createOscillator(), d = c.createGain()
              l.frequency.value = hz; d.gain.value = derinlik
              l.connect(d); d.connect(hedef); l.start(bas); l.stop(son)
            }
            const hece = c.createGain(); hece.gain.value = 0.5
            lfo(3.7, 300, o.detune); lfo(4, 0.5, hece.gain)
            o.connect(hece); hece.connect(g)
          }
          o.start(bas); o.stop(son)
        }
        g.gain.setValueAtTime(0.3, t + 0.01)
        g.gain.setValueAtTime(0, t + du - 0.03)
      }
    }
  }, [kaydirma, tur] as const)
}

/**
 * Söyle (K-024): tarayıcıda her seferinde "Kulaklık takılı mı?" sorulur. [yol] 'kulaklik': Kulaklık tak → Başla
 * (tam eşlik); 'esliksiz': Eşliksiz söyle (başlangıç notası, sonra sessizlik).
 */
export async function soyle(page: Page, yol: 'kulaklik' | 'esliksiz' = 'kulaklik', dugme = 'Söyle') {
  await page.getByRole('button', { name: dugme, exact: true }).click()
  const soru = page.getByRole('dialog', { name: 'Kulaklık takılı mı?' })
  if (yol === 'esliksiz') return soru.getByRole('button', { name: 'Eşliksiz söyle', exact: true }).click()
  await soru.getByRole('button', { name: 'Kulaklık tak', exact: true }).click()
  await soru.getByRole('button', { name: 'Başla', exact: true }).click()
}

/** Deneysel hoparlör modunu açar (K-024; arayüzde yok, yalnız ölçüm ve bu testler için). */
export async function deneyselHoparlor(page: Page) {
  await page.addInitScript(() => { try { localStorage.setItem('nu-hoparlor-deneysel', '1') } catch { /* */ } })
}

/**
 * GOREV-6 D6: telifsiz, sentetik uzun eser. 24 sayfalık bir koro notasına denk: 672 ölçü (sayfa başı 28), dört parti
 * (Soprano, Alto, Tenor, Bas), 4/4, 100 vuruş/dk, her ölçüde dört dörtlük (yaklaşık 27 dakika, 10 752 nota). Perdeler
 * basit bir gam döngüsünden üretilir; hiçbir esere dayanmaz.
 */
export function uzunNota(olcuSayisi = 672): string {
  const sn = 0.6 // 100 vuruş/dk'da bir dörtlük
  const olculer = Array.from({ length: olcuSayisi }, (_, i) => ({
    etiket: String(i + 1), bas: i * 4 * sn, son: (i + 1) * 4 * sn, vuruslar: [0, 1, 2, 3].map((b) => (i * 4 + b) * sn), ceyrek: 4,
  }))
  const gam = [0, 2, 4, 5, 7, 9, 11, 12, 11, 9, 7, 5, 4, 2]
  const parti = (id: string, ad: string, kok: number, kayma: number) => ({
    id, ad, parti: ad,
    notalar: Array.from({ length: olcuSayisi * 4 }, (_, k) => [kok + gam[(k + kayma) % gam.length], k * sn, sn, Math.floor(k / 4) + 1, k + 1]),
  })
  return JSON.stringify({
    bicim: 'nota-uyumu-nota', surum: 1, baslik: 'Uzun Deneme', besteci: null, tempo: 100, kayittan: false, olculer,
    partiler: [parti('s', 'Soprano', 67, 0), parti('a', 'Alto', 60, 3), parti('t', 'Tenor', 55, 5), parti('b', 'Bas', 43, 7)],
  })
}

export function uzunPaket(): Buffer {
  const manifest = {
    bicim: 'nota-uyumu-koro-paketi', surum: 1, uygulama: 'test', olusturma: '2026-12-02T00:00:00Z', baslik: 'Uzun Deneme',
    eserler: [{ id: 'uzun', baslik: 'Uzun Deneme', besteci: null, tempo: 100, sesGruplari: ['Soprano', 'Alto', 'Tenor', 'Bas'], nota: 'eserler/1/nota.json', musicxml: null, sesler: [], sayfalar: [] }],
  }
  return Buffer.from(zipSync({ 'paket.json': strToU8(JSON.stringify(manifest)), 'eserler/1/nota.json': strToU8(uzunNota()) }))
}
