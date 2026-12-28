// V16 (Android V2 "İlk notanı bul", V9 "Zor aralıkları çalış"): önce nota çalar, sonra dinler. Çalma ve dinleme sırayla
// olur; çalarken gelen mikrofon blokları atılır, bu yüzden kulaklıksız da çalışır. Ses bellekte işlenir, hiçbir yere
// yazılmaz ve gönderilmez. Karar Android ile aynı çekirdek kodu (IlkNotaBulucu).
import workletUrl from './mic-worklet.js?url'
import { IlkNotaDinleyici, PerdeBulucu, notaTonu, perdeAdi } from './core'
import { M } from './metinler'

/** Pencerenin bir adımı: çalınan nota, söylenmesi beklenen nota ve adımın metinleri. */
export interface IlkNotaAdimi {
  calinanMidi: number
  hedefMidi: number
  baslik: string
  caliyor: string
  buldun: string
}

const CALMA_SN = 2.0
const EN_COK_DINLEME_SN = 30

/**
 * Pencereyi açar. [sonuc] her dinleme bitince (mikrofon açıldıysa) adımın sırası ve "Buldun" ile çağrılır.
 * Birden çok adımda "Sonraki" ile sıradakine geçilir.
 */
export function ilkNotaPenceresi(adimlar: IlkNotaAdimi[], tolerans: number, oktavAffet: boolean, sonuc?: (i: number, buldun: boolean) => void) {
  if (adimlar.length === 0) return
  const N = M.ilkNota
  const d = document.createElement('dialog')
  d.id = 'ilk-ses'
  d.setAttribute('aria-labelledby', 'ilk-ses-baslik')
  d.setAttribute('aria-describedby', 'ilk-ses-aciklama')
  // V21: ilerleme çubuğunun adı var; durum satırı ekran okuyucuya okunur (role=status), açıklama pencerenin tanımı
  d.innerHTML = `<h2 id="ilk-ses-baslik" tabindex="-1"></h2>
    <p id="ilk-ses-durum" role="status" aria-live="polite"></p>
    <progress id="ilk-ses-ilerleme" max="1" value="0" aria-label="${N.ilerleme}"></progress>
    <p class="alt" id="ilk-ses-aciklama">${N.aciklama(tolerans)}</p>
    <p class="kontrol-alt-dugmeler"><button type="button" class="dugme ikincil" id="ilk-ses-tekrar">${N.tekrar}</button>
      ${adimlar.length > 1 ? `<button type="button" class="dugme ikincil" id="ilk-ses-sonraki">${N.sonraki}</button>` : ''}</p>
    <form method="dialog"><button class="dugme yalin tam">${M.genel.kapat}</button></form>`
  document.body.appendChild(d)
  const $ = <T extends HTMLElement>(s: string) => d.querySelector<T>(s)!
  let sira = 0
  let tur = 0
  let kapandi = false
  let ctx: AudioContext | null = null
  let akis: MediaStream | null = null
  let dugum: AudioWorkletNode | null = null

  const durum = (metin: string) => { $('#ilk-ses-durum').textContent = metin }
  const dugmeler = (acik: boolean) => {
    d.setAttribute('aria-busy', String(!acik))
    $<HTMLButtonElement>('#ilk-ses-tekrar').disabled = !acik
    const s = d.querySelector<HTMLButtonElement>('#ilk-ses-sonraki')
    if (s) s.disabled = !acik
  }
  const birak = () => {
    if (dugum) { dugum.port.onmessage = null; dugum.disconnect(); dugum = null }
    akis?.getTracks().forEach((t) => t.stop()); akis = null
    void ctx?.close(); ctx = null
  }
  d.addEventListener('close', () => { kapandi = true; birak(); d.remove() })

  async function calVeDinle() {
    const benim = ++tur
    const a = adimlar[sira]
    $('#ilk-ses-baslik').textContent = a.baslik
    $<HTMLProgressElement>('#ilk-ses-ilerleme').value = 0
    dugmeler(false)
    durum(a.caliyor)
    birak()
    try {
      // Mikrofon önce açılır (izin sorusu çalmadan önce gelsin); çalarken gelen bloklar atılır
      akis = await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: false, noiseSuppression: false, autoGainControl: false, channelCount: 1 } })
      ctx = new AudioContext()
      await ctx.audioWorklet.addModule(workletUrl)
    } catch {
      if (benim !== tur || kapandi) return
      birak(); durum(N.mikrofonYok); dugmeler(true); return
    }
    if (benim !== tur || kapandi) return
    const c = ctx
    const ton = notaTonu(a.calinanMidi, c.sampleRate, CALMA_SN)
    const tampon = c.createBuffer(1, ton.length, c.sampleRate)
    tampon.copyToChannel(new Float32Array(ton), 0)
    const src = c.createBufferSource()
    src.buffer = tampon; src.connect(c.destination)
    if (c.state === 'suspended') await c.resume()
    src.start()
    // Çalma süresi + çıkış gecikmesi payı (Bluetooth kulaklıkta birkaç yüz ms)
    await new Promise((r) => setTimeout(r, CALMA_SN * 1000 + 350))
    if (benim !== tur || kapandi) return
    durum(N.soyle)
    const dinleyici = new IlkNotaDinleyici(a.hedefMidi, tolerans, oktavAffet)
    const bulucu = new PerdeBulucu(c.sampleRate)
    const yarim = bulucu.pencereSn * c.sampleRate / 2
    let okunan = 0
    let bitti = false
    const bitir = (buldun: boolean) => {
      if (bitti) return
      bitti = true
      birak()
      durum(buldun ? a.buldun : N.sureDoldu)
      if (buldun) $<HTMLProgressElement>('#ilk-ses-ilerleme').value = 1
      dugmeler(true)
      sonuc?.(sira, buldun)
    }
    dugum = new AudioWorkletNode(c, 'nu-mikrofon', { numberOfInputs: 1, numberOfOutputs: 0, channelCount: 1 })
    dugum.port.onmessage = (ev: MessageEvent<{ kare: number; veri: Float32Array }>) => {
      if (bitti || benim !== tur || kapandi) return
      okunan += ev.data.veri.length
      const o = bulucu.isle(ev.data.veri)
      let son: Float64Array | number[] | null = null
      for (let j = 0; j + 1 < o.length; j += 2) son = dinleyici.ekle((o[j] - yarim) / c.sampleRate, o[j + 1])
      if (son) {
        const [cent, yon, oktav, ilerleme, buldun] = Array.from(son)
        $<HTMLProgressElement>('#ilk-ses-ilerleme').value = ilerleme
        if (buldun === 1) return bitir(true)
        durum(yon === 0 || Number.isNaN(cent) ? N.soyle
          : oktav < 0 ? N.oktavPes : oktav > 0 ? N.oktavTiz
          : yon === 3 ? N.icinde : yon === 1 ? N.pes(Math.round(Math.abs(cent))) : N.tiz(Math.round(Math.abs(cent))))
      }
      if (okunan > EN_COK_DINLEME_SN * c.sampleRate) bitir(false)
    }
    c.createMediaStreamSource(akis!).connect(dugum)
  }

  $('#ilk-ses-tekrar').addEventListener('click', () => void calVeDinle())
  d.querySelector('#ilk-ses-sonraki')?.addEventListener('click', () => { sira = (sira + 1) % adimlar.length; void calVeDinle() })
  d.showModal()
  $('#ilk-ses-baslik').focus()
  void calVeDinle()
}

/** "İlk notanı bul" adımı. */
export function ilkNotaAdimi(midi: number): IlkNotaAdimi {
  const ad = perdeAdi(midi)
  return { calinanMidi: midi, hedefMidi: midi, baslik: M.ilkNota.baslik(ad), caliyor: M.ilkNota.caliyor, buldun: M.ilkNota.buldun }
}

/** "Zor aralıkları çalış" adımları (V9): ilk nota çalar, ikinci nota beklenir. [olcuEtiketi] ölçü sırasından etikete. */
export function zorAralikAdimlari(araliklar: Array<[number, number, number]>, olcuEtiketi: (sira: number) => string): IlkNotaAdimi[] {
  const N = M.ilkNota
  return araliklar.map(([ilk, ikinci, olcu], i) => {
    const a = perdeAdi(ilk), b = perdeAdi(ikinci)
    return { calinanMidi: ilk, hedefMidi: ikinci, baslik: N.zorBaslik(i + 1, araliklar.length, a, b, olcuEtiketi(olcu)), caliyor: N.zorCaliyor(a, b), buldun: N.zorBuldun }
  })
}
