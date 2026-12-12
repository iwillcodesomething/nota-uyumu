// v5 F4: Kontrol sekmesi (kaydı esere göre denetleme). Ses cihazdan çıkmaz (R-1): sonuç ve kontrol edilen ses dosyası yalnız
// bu cihazın deposunda (kontrol-depo; A/B dinleme ve "Bu sonuç yanlış" için, kayıtla birlikte silinir);
// mikrofon yalnız kullanıcı "Şimdi kaydet"e basınca açılır (R-4). Analiz bir Web Worker'da (kontrol-isci.ts) koşar; worker
// kurulamazsa aynı işlev ana iş parçacığında koşar. Motor, çekirdeğin `kontrolEt` kapısıdır: ürün motoru (gerçek analiz,
// `UrunKontrol`; Android ile aynı Kotlin kodu, perde izi çekirdeğin SwiftF0'ı). R-3: gri = değerlendirilemedi, asla kırmızı değil.
import { kayitSessiz, kontrolEt, notaOzeti } from './core'
import * as db from './db'
import type { EserKaydi } from './db'
import { M } from './metinler'
import { sesHazirla } from './ses'
import { onayVar } from './onay'
import { bildir, ekran, eserBolumuAc, esc, geriAlinabilirBildir, kitaplik, onayli } from './ui'
import { kontrolGeriYukle, kontrolKaydet, kontrolSesiOku, kontrolSil, kontrolleriOku, ozetler, type KontrolKaydi, type SilinenKontrol } from './kontrol-depo'
import {
  kayma, kaymaCumlesi, tonCumlesiAyarli, type Kayma,
  dogruOrani, dogruNotalar, enHataliAralik, gecmisOzeti, griOrani, hucre, kayitAraligi, noktalar, oncekiyleKarsilastir, ozet, rozet, satirlar, secimAraligi, sonucOku,
  tarih, zamanSatiri, type GecmisNoktasi, type KSonuc, type Onceki, type Satir,
} from './kontrol-tur'
import { abCal, abDurdur, dilimle, dogruSentez, kayitCoz, parcaKur, type AbFaz } from './kontrol-ab'
import { kontrolHataPenceresi } from './hata-paketi'

const K = M.kontrol

// ------------------------------------------------------------------ worker

export interface KontrolIstegi {
  id: number; notaJson: string; eserId: string; parti: string; kaynak: string
  ses: Float32Array; ornekleme: number; baslangicOlcusu: number
  /** "Mutlak değerlendirme": ton düzeltmesi yok (çekirdek KontrolAyari.mutlak). */
  mutlak: boolean
}
export interface KontrolYaniti { id: number; adim?: string; oran?: number; sonuc?: string; hata?: string }
type Ilerleme = (adim: string, oran: number) => void

let isci: Worker | null | undefined // undefined: henüz denenmedi; null: kurulamadı ya da çöktü (bir daha denenmez)
let sonId = 0
/** Son analizin nerede koştuğu ('worker' | 'ana'); yalnız testler okur (body data-kontrol). */
export let sonYol: 'worker' | 'ana' | '' = ''

function isciAl(): Worker | null {
  if (isci !== undefined) return isci
  try { isci = typeof Worker === 'undefined' ? null : new Worker(new URL('./kontrol-isci.ts', import.meta.url), { type: 'module' }) } catch { isci = null }
  return isci
}

function isciyleCalistir(istek: KontrolIstegi, ilerle: Ilerleme): Promise<string> {
  return new Promise((ok, red) => {
    const w = isciAl()
    if (!w) return red(new Error('worker yok'))
    const birak = () => { w.removeEventListener('message', mesaj); w.removeEventListener('error', hata); w.removeEventListener('messageerror', hata) }
    const mesaj = (e: MessageEvent<KontrolYaniti>) => {
      const y = e.data
      if (y?.id !== istek.id) return
      if (y.sonuc !== undefined) { birak(); ok(y.sonuc) }
      else if (y.hata !== undefined) { birak(); red(new Error(y.hata)) }
      else if (y.adim !== undefined) ilerle(y.adim, y.oran ?? 0)
    }
    const hata = (e: Event) => { e.preventDefault(); birak(); w.terminate(); isci = null; red(new Error('worker')) }
    w.addEventListener('message', mesaj)
    w.addEventListener('error', hata)
    w.addEventListener('messageerror', hata)
    w.postMessage(istek) // ses kopyalanır: worker düşerse ana iş parçacığı aynı girdiyle çalışır
  })
}

/** Worker'da çalıştırır; worker yoksa, yüklenemezse ya da hata verirse aynı işlev ana iş parçacığında koşar. */
async function analizEt(istek: KontrolIstegi, ilerle: Ilerleme): Promise<string> {
  try {
    const s = await isciyleCalistir(istek, ilerle)
    sonYol = 'worker'
    document.body.dataset.kontrol = sonYol
    return s
  } catch {
    await new Promise<void>((r) => setTimeout(r, 50)) // gösterge boyansın
    const s = kontrolEt(istek.notaJson, istek.eserId, istek.parti, istek.kaynak, istek.ses, istek.ornekleme, istek.baslangicOlcusu, istek.mutlak, ilerle)
    sonYol = 'ana'
    document.body.dataset.kontrol = sonYol
    return s
  }
}

// ------------------------------------------------------------------ ses girişi

/** Çözülen sesi tek kanala indirir ([-1, 1]); örnekleme hızı ses bağlamınınkidir. */
async function sesCozTek(veri: ArrayBuffer): Promise<{ ses: Float32Array; ornekleme: number } | null> {
  try {
    const c = await sesHazirla()
    const b = await c.decodeAudioData(veri.slice(0))
    const n = b.length, kanal = b.numberOfChannels
    const ses = new Float32Array(n)
    for (let k = 0; k < kanal; k++) { const v = b.getChannelData(k); for (let i = 0; i < n; i++) ses[i] += v[i] / kanal }
    return { ses, ornekleme: b.sampleRate }
  } catch { return null }
}

/** "Şimdi kaydet": MediaRecorder; mikrofon yalnız bu düğmeye basılınca istenir. Ham ses bu sayfanın belleğinden çıkmaz. */
interface Kayitci { bitir(): Promise<Blob | null> }
async function kayitBaslat(): Promise<Kayitci | null> {
  if (!navigator.mediaDevices?.getUserMedia || typeof MediaRecorder === 'undefined') return null
  let akis: MediaStream
  try {
    akis = await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: false, noiseSuppression: false, autoGainControl: false } })
  } catch { return null }
  const parcalar: Blob[] = []
  const r = new MediaRecorder(akis)
  r.ondataavailable = (e) => { if (e.data.size) parcalar.push(e.data) }
  r.start()
  return {
    bitir: () => new Promise((ok) => {
      r.onstop = () => { akis.getTracks().forEach((t) => t.stop()); ok(parcalar.length ? new Blob(parcalar, { type: r.mimeType }) : null) }
      try { r.stop() } catch { akis.getTracks().forEach((t) => t.stop()); ok(null) }
    }),
  }
}

// ------------------------------------------------------------------ sekmeler (kitaplıkla ortak)

/** "Çalış" ve "Kontrol" sekmeleri; kitaplık ve Kontrol ekranının üstünde. */
export function sekmeler(aktif: 'calis' | 'kontrol'): string {
  const d = (ad: string, etiket: string, a: boolean) => `<button type="button" class="sekme" id="sekme-${ad}" aria-current="${a ? 'page' : 'false'}">${etiket}</button>`
  return `<nav class="sekmeler" aria-label="${K.sekmeler}">${d('calis', K.sekmeCalis, aktif === 'calis')}${d('kontrol', K.sekmeKontrol, aktif === 'kontrol')}</nav>`
}

/** Sekme düğmelerini bağlar. */
export function sekmeleriBagla() {
  document.getElementById('sekme-calis')?.addEventListener('click', () => void kitaplik())
  document.getElementById('sekme-kontrol')?.addEventListener('click', () => void kontrolEkrani())
}

/** Kitaplıkta eserin altındaki "Son kontrol" rozetleri (eser kimliği → metin). */
export async function kontrolRozetleri(): Promise<Record<string, string>> {
  const out: Record<string, string> = {}
  try {
    for (const k of await kontrolleriOku()) if (!(k.eserId in out)) out[k.eserId] = rozet(sonucOku(k.sonuc), k.tarih) // yeniden eskiye: ilk = en yeni
  } catch { /* depo kapalı: rozet yok */ }
  return out
}

// ------------------------------------------------------------------ Kontrol sekmesi

interface SecimDurumu { eserId: string; parti: string }
let sonSecim: SecimDurumu | null = null

/**
 * v5 F5 (web): eser sayfasındaki "Kaydımı kontrol et" ve "Bu bölümü yeniden kontrol et" (Android KontrolDurumu.Hedef):
 * Kontrol sekmesi eser ve parti seçili açılır, sorulmaz; kullanıcı dosya seçer ya da kaydeder (mikrofon kendiliğinden
 * açılmaz, R-4). [bolum] varsa analiz o bölümün ilk ölçüsünden başlar (Android ile aynı).
 */
export interface KontrolHedefi { eserId: string; parti: string; partiAdi: string; bolum: [number, number] | null }
let hedef: KontrolHedefi | null = null

/** "Mutlak değerlendirme" anahtarı (bu cihazda kalıcı; varsayılan kapalı: genel ton düzeltilir). */
const MUTLAK = 'kontrol-mutlak'
let mutlakAcik = false

export async function kontrolHedefle(h: KontrolHedefi) {
  hedef = h
  sonSecim = { eserId: h.eserId, parti: h.parti }
  await kontrolEkrani()
}

/** Gelen ses: baytlar ve özgün tür/ad (geçmişte saklanır; A/B ve hata dosyası için). */
interface GelenSes { veri: ArrayBuffer; tur: string; ad: string }

function eserParti(e: EserKaydi): Array<{ id: string; ad: string }> {
  try {
    const o = JSON.parse(notaOzeti(e.nota)) as { partiler: Array<{ id: string; ad: string; eslik?: boolean }> }
    return o.partiler.filter((p) => !p.eslik).map((p) => ({ id: p.id, ad: p.ad }))
  } catch { return [] }
}

const alan = () => !!document.getElementById('kontrol-surukle')
let surukleHedefi: (() => { eser: EserKaydi; parti: string; baslangic: number } | null) | null = null
let surukleKuruldu = false
function surukleKur() {
  if (surukleKuruldu) return
  surukleKuruldu = true
  document.body.addEventListener('dragover', (e) => { if (document.body.dataset.ekran === 'kontrol') e.preventDefault() })
  document.body.addEventListener('drop', (e) => {
    if (document.body.dataset.ekran !== 'kontrol') return
    e.preventDefault()
    const f = e.dataTransfer?.files?.[0]
    const h = surukleHedefi?.()
    if (f && h) void dosyadanBaslat(f, h.eser, h.parti, h.baslangic)
  })
}

export async function kontrolEkrani() {
  abDurdur()
  let eserler: EserKaydi[] = [], gecmis: KontrolKaydi[] = []
  try { eserler = await db.eserler() } catch { /* depo kapalı */ }
  try { gecmis = await kontrolleriOku() } catch { /* depo kapalı */ }
  if (hedef && !eserler.some((e) => e.id === hedef!.eserId)) hedef = null // eser silinmiş
  const h0 = hedef
  mutlakAcik = await db.oku<boolean>(MUTLAK, false).catch(() => false)
  const secili = eserler.find((e) => e.id === sonSecim?.eserId) ?? eserler[0]
  const partiler = secili ? eserParti(secili) : []
  const sonParti = secili ? await db.oku<string | null>('son-parti|' + secili.id, null) : null
  const sParti = partiler.find((p) => p.id === sonSecim?.parti)?.id ?? partiler.find((p) => p.id === sonParti)?.id ?? partiler[0]?.id
  ekran('kontrol', `
    <div class="ust kitaplik-ust"><h1 class="kucuk">${M.uygulama.ad}</h1></div>
    ${sekmeler('kontrol')}
    <h2 class="ara" id="kontrol-baslik">${K.baslik}</h2>
    <p class="alt">${K.aciklama}</p>
    <p class="not-kutusu" id="kontrol-kapsam-notu">${K.kapsamNotu}</p>
    ${secili && h0 ? `
    <section class="kontrol-kart" id="kontrol-hedef" aria-labelledby="kontrol-hedef-baslik">
      <h3 class="mini-baslik" id="kontrol-hedef-baslik">${esc(K.hedefBaslik(secili.baslik, h0.partiAdi))}</h3>
      <p class="alt">${esc(h0.bolum ? K.hedefBolum(K.calisAralik(h0.bolum[0], h0.bolum[1])) : K.hedefGenel)}</p>
      <button type="button" class="dugme yalin" id="kontrol-hedef-vazgec">${K.vazgec}</button>
    </section>` : ''}
    ${secili ? `
    <div class="kontrol-alanlar"${h0 ? ' hidden' : ''}>
      <label class="alan" for="kontrol-eser">${K.eserEtiketi}</label>
      <select id="kontrol-eser" class="secici">${eserler.map((e) => `<option value="${esc(e.id)}"${e.id === secili.id ? ' selected' : ''}>${esc(e.baslik)}</option>`).join('')}</select>
      <label class="alan" for="kontrol-parti">${K.partiEtiketi}</label>
      <select id="kontrol-parti" class="secici">${partiler.map((p) => `<option value="${esc(p.id)}"${p.id === sParti ? ' selected' : ''}>${esc(p.ad)}</option>`).join('')}</select>
    </div>
    <label class="anahtar" for="kontrol-mutlak"><span>${K.mutlak}</span><input type="checkbox" role="switch" id="kontrol-mutlak" aria-describedby="kontrol-mutlak-aciklama"${mutlakAcik ? ' checked' : ''}></label>
    <p class="alt" id="kontrol-mutlak-aciklama">${K.mutlakAciklama}</p>
    <div class="kontrol-dugmeler" id="kontrol-surukle">
      <label class="dugme birincil tam" id="kontrol-dosyadan" for="kontrol-dosya">${K.dosyadanSec}</label>
      <button type="button" class="dugme ikincil tam" id="kontrol-kaydet">${K.simdiKaydet}</button>
    </div>
    <input id="kontrol-dosya" class="gorunmez" type="file" aria-label="${K.dosyaEtiketi}">` : `
    <div class="not-kutusu" id="kontrol-esersiz">${K.esersiz}</div>
    <p><button type="button" class="dugme ikincil" id="kontrol-kitapliga">${K.kitapligaGit}</button></p>`}
    <h2 class="ara" id="kontrol-gecmis-baslik">${K.gecmis}</h2>
    ${gecmis.length === 0 ? `<p class="alt" id="kontrol-gecmis-bos">${K.gecmisBos}</p>` : `<div class="liste" id="kontrol-gecmis" role="list" aria-labelledby="kontrol-gecmis-baslik">
      ${gecmis.map((g) => {
        const ad = g.baslik || g.partiAdi
        return `<div role="listitem" class="kontrol-satir">
          <button type="button" class="satir-btn kontrol-ac" data-id="${esc(g.id)}" aria-label="${esc(K.gecmisAc(ad))}">
            <span class="bilgi"><div class="ad">${esc(K.gecmisBaslik(ad, tarih(g.tarih)))}</div><div class="alt">${esc(gecmisOzeti(sonucOku(g.sonuc)))}</div></span>
          </button>
          <button type="button" class="dugme yalin kontrol-sil" data-id="${esc(g.id)}" aria-label="${esc(K.kaydiSil + ': ' + ad)}">${K.kaydiSil}</button>
        </div>`
      }).join('')}</div>`}
  `)
  sekmeleriBagla()
  const sel = <T extends HTMLElement>(s: string) => document.querySelector<T>(s)
  sel('#kontrol-kitapliga')?.addEventListener('click', () => void kitaplik())
  const eserSelect = sel<HTMLSelectElement>('#kontrol-eser'), partiSelect = sel<HTMLSelectElement>('#kontrol-parti')
  eserSelect?.addEventListener('change', () => { sonSecim = { eserId: eserSelect.value, parti: '' }; void kontrolEkrani() })
  partiSelect?.addEventListener('change', () => { if (eserSelect) sonSecim = { eserId: eserSelect.value, parti: partiSelect.value } })
  sel<HTMLInputElement>('#kontrol-mutlak')?.addEventListener('change', (e) => { mutlakAcik = (e.target as HTMLInputElement).checked; void db.yaz(MUTLAK, mutlakAcik).catch(() => undefined) })
  sel('#kontrol-hedef-vazgec')?.addEventListener('click', () => { hedef = null; void kontrolEkrani() })
  const secim = (): { eser: EserKaydi; parti: string; baslangic: number } | null => {
    if (h0) {
      const e = eserler.find((x) => x.id === h0.eserId)
      return e ? { eser: e, parti: h0.parti, baslangic: h0.bolum?.[0] ?? 0 } : null
    }
    const e = eserler.find((x) => x.id === eserSelect?.value)
    const p = partiSelect?.value
    return e && p ? { eser: e, parti: p, baslangic: 0 } : null
  }
  // dosya seç (KVKK onayı önce)
  sel('#kontrol-dosyadan')?.addEventListener('click', (e) => {
    if (onayVar()) return
    e.preventDefault()
    void onayli().then((ok) => { if (ok) sel<HTMLInputElement>('#kontrol-dosya')?.click() })
  })
  sel<HTMLInputElement>('#kontrol-dosya')?.addEventListener('change', async (ev) => {
    const girdi = ev.target as HTMLInputElement
    const f = girdi.files?.[0]
    girdi.value = ''
    const h = secim()
    if (f && h) await dosyadanBaslat(f, h.eser, h.parti, h.baslangic)
  })
  // sürükle bırak (dinleyiciler bir kez kurulur; hedef her çizimde güncellenir)
  surukleHedefi = alan() ? secim : null
  surukleKur()
  sel('#kontrol-kaydet')?.addEventListener('click', () => { const h = secim(); if (h) void kayitAkisi(h.eser, h.parti, h.baslangic) })
  document.querySelectorAll<HTMLButtonElement>('.kontrol-ac').forEach((b) => b.addEventListener('click', () => {
    const k = gecmis.find((x) => x.id === b.dataset.id)
    if (k) void sonucEkrani(k)
  }))
  document.querySelectorAll<HTMLButtonElement>('.kontrol-sil').forEach((b) => b.addEventListener('click', () => {
    const k = gecmis.find((x) => x.id === b.dataset.id)
    if (k) void silGeriAlinir(k)
  }))
}

async function silGeriAlinir(k: KontrolKaydi) {
  if (!confirm(K.silBaslik + '\n' + K.silMetni)) return
  abDurdur()
  const silinen: SilinenKontrol | null = await kontrolSil(k.id)
  await kontrolEkrani()
  if (!silinen) return
  geriAlinabilirBildir(K.silindi, async () => {
    await kontrolGeriYukle(silinen)
    if (document.body.dataset.ekran === 'kontrol') await kontrolEkrani()
    bildir(K.geriAlindi)
  })
}

// ------------------------------------------------------------------ kayıt akışı (yalnız kullanıcı düğmesiyle)

async function kayitAkisi(eser: EserKaydi, parti: string, baslangic: number) {
  if (!(await onayli())) return
  const kayitci = await kayitBaslat()
  if (!kayitci) { bildir(typeof navigator.mediaDevices?.getUserMedia === 'function' && typeof MediaRecorder !== 'undefined' ? K.kayitAcilamadi : K.kayitYok); return }
  const t0 = Date.now()
  const alan = document.getElementById('kontrol-surukle')
  if (alan) alan.innerHTML = `<p id="kontrol-sure" role="timer">${K.kayitSuruyor('0:00')}</p><button type="button" class="dugme birincil tam" id="kontrol-bitir">${K.kaydiBitir}</button>`
  const sayac = window.setInterval(() => {
    const sn = Math.floor((Date.now() - t0) / 1000)
    const el = document.getElementById('kontrol-sure')
    if (el) el.textContent = K.kayitSuruyor(`${Math.floor(sn / 60)}:${String(sn % 60).padStart(2, '0')}`)
  }, 500)
  document.getElementById('kontrol-bitir')?.addEventListener('click', async () => {
    clearInterval(sayac)
    const blob = await kayitci.bitir()
    if (!blob || Date.now() - t0 < 2000) { bildir(K.kayitKisa); await kontrolEkrani(); return }
    await analizBaslat({ veri: await blob.arrayBuffer(), tur: blob.type, ad: '' }, eser, parti, baslangic)
  })
}

// ------------------------------------------------------------------ analiz

async function dosyadanBaslat(f: File, eser: EserKaydi, parti: string, baslangic: number) {
  if (!(await onayli())) return
  await analizBaslat({ veri: await f.arrayBuffer(), tur: f.type, ad: f.name }, eser, parti, baslangic)
}

function ilerlemeEkrani() {
  ekran('kontrol-analiz', `
    <div class="ust kitaplik-ust"><h1 class="kucuk">${K.analiz}</h1></div>
    <div class="ilerleme" role="progressbar" aria-label="${K.analiz}" aria-valuemin="0" aria-valuemax="100" aria-valuenow="0"><div id="kontrol-cubuk" style="height:100%;width:0;background:var(--vurgu)"></div></div>
    <p id="kontrol-adim" role="status" aria-live="polite" class="alt"></p>
    <p class="alt" id="kontrol-sekme-notu">${K.sekmeKapatma}</p>
  `)
}
const ilerle: Ilerleme = (adim, oran) => {
  const c = document.getElementById('kontrol-cubuk'), a = document.getElementById('kontrol-adim')
  if (c) { c.style.width = `${Math.round(oran * 100)}%`; c.parentElement?.setAttribute('aria-valuenow', String(Math.round(oran * 100))) }
  if (a) a.textContent = adim
}

async function analizBaslat(gelen: GelenSes, eser: EserKaydi, parti: string, baslangic = 0, cozulmus?: { ses: Float32Array; ornekleme: number }) {
  const mutlak = mutlakAcik
  ilerlemeEkrani()
  const ses = cozulmus ?? await sesCozTek(gelen.veri)
  if (!ses) { bildir(K.sesAcilamadi); await kontrolEkrani(); return }
  if (kayitSessiz(ses.ses, ses.ornekleme)) { bildir(K.kayitSessiz); await kontrolEkrani(); return } // K-109
  let json: string
  try {
    json = await analizEt({ id: ++sonId, notaJson: eser.nota, eserId: eser.id, parti, kaynak: 'NOTA', ses: ses.ses, ornekleme: ses.ornekleme, baslangicOlcusu: baslangic, mutlak }, ilerle)
  } catch { bildir(K.analizHata); await kontrolEkrani(); return }
  const sonuc = sonucOku(json)
  if (sonuc.yer.tur === 'bulunamadi') { yerSorusu(gelen, eser, parti, ses); return }
  const partiAdi = eserParti(eser).find((p) => p.id === parti)?.ad ?? parti
  const kayit = await kontrolKaydet({ eserId: eser.id, baslik: eser.baslik, partiAdi, tarih: Date.now(), sonuc: json, ...(mutlak ? { mutlak: true } : {}) }, Date.now(), gelen)
  sonSecim = { eserId: eser.id, parti }
  hedef = null
  await sonucEkrani(kayit)
}

/** YerSonucu.Bulunamadi: "Başlangıç ölçüsünü seç"; aynı ses bu ölçüden başlayarak yeniden çözümlenir. */
function yerSorusu(gelen: GelenSes, eser: EserKaydi, parti: string, ses: { ses: Float32Array; ornekleme: number }) {
  const en = Math.max(1, (JSON.parse(notaOzeti(eser.nota)) as { olculer: string[] }).olculer.length)
  ekran('kontrol-soru', `
    <div class="ust kitaplik-ust"><h1 class="kucuk">${K.soruBaslik}</h1></div>
    <p>${K.soruMetni}</p>
    <label class="alan" for="kontrol-olcu">${K.soruAlan}</label>
    <input id="kontrol-olcu" type="number" inputmode="numeric" min="1" max="${en}" class="secici">
    <p class="alt" id="kontrol-olcu-hata" role="alert"></p>
    <p><button type="button" class="dugme birincil" id="kontrol-soru-tamam">${K.soruTamam}</button> <button type="button" class="dugme yalin" id="kontrol-soru-vazgec">${K.vazgec}</button></p>
  `)
  document.getElementById('kontrol-soru-vazgec')?.addEventListener('click', () => void kontrolEkrani())
  document.getElementById('kontrol-soru-tamam')?.addEventListener('click', () => {
    const v = Number((document.getElementById('kontrol-olcu') as HTMLInputElement).value)
    if (!Number.isInteger(v) || v < 1 || v > en) { document.getElementById('kontrol-olcu-hata')!.textContent = K.soruGecersiz(en); return }
    void analizBaslat(gelen, eser, parti, v, ses)
  })
}

// ------------------------------------------------------------------ sonuç ekranı

const GERI = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M15 5l-7 7 7 7"/></svg>'

/** Porte görünümü: her nota perdesine göre bir daire; yeşil doğru, kırmızı hatalı (yön oku), gri değerlendirilemedi. */
export function porteSvg(s: KSonuc, gri: boolean): string {
  const notalar = [...s.notalar].sort((a, b) => a.olcu - b.olcu || a.i - b.i)
  const hataTuru = new Map<number, { tur: string; yon: number }>()
  // K-072: ERKEN/GEC bölüm uyarısıdır; notaya işaret konmaz (nota rengi perdeden)
  for (const h of s.hatalar) if (h.tur !== 'ERKEN' && h.tur !== 'GEC') for (const i of h.notalar) { if (h.tur === 'FAZLA_NOTA' && hataTuru.has(i)) continue; hataTuru.set(i, { tur: h.tur, yon: h.yon }) }
  const midiler = notalar.map((n) => n.midi).sort((a, b) => a - b)
  const ortanca = midiler.length ? midiler[Math.floor(midiler.length / 2)] : 64
  const adim = 34, bosluk = 14, yukseklik = 150, yarim = 5
  const taban = ortanca - 8
  const y = (m: number) => Math.min(yukseklik - 6, Math.max(24, yukseklik - 34 - (m - taban) * yarim))
  let x = 12, onceki = -1
  const noktalar: string[] = [], olcuYazilari: string[] = [], cizgiler: string[] = []
  for (const n of notalar) {
    if (n.olcu !== onceki) {
      if (onceki !== -1) { x += bosluk; const bx = x - bosluk / 2; cizgiler.push(`<line x1="${bx}" x2="${bx}" y1="${y(taban + 16)}" y2="${y(taban)}" stroke="var(--cizgi)" stroke-width="1"/>`) }
      olcuYazilari.push(`<text x="${x + 2}" y="12" font-size="11" fill="var(--soluk)">${n.olcu}</text>`)
      onceki = n.olcu
    }
    const cx = x + adim / 2, cy = y(n.midi)
    const durum = gri ? 'DEGERLENDIRILEMEDI' : n.durum
    const renk = durum === 'DOGRU' ? 'var(--dogru)' : durum === 'HATALI' ? 'var(--uzak)' : 'var(--hedef)'
    const h = hataTuru.get(n.i)
    const eksik = !gri && durum === 'HATALI' && h?.tur === 'EKSIK_NOTA'
    let ek = ''
    if (!gri && durum === 'HATALI') {
      if (h?.tur === 'PERDE' || h?.tur === 'OKTAV') {
        ek = h.yon > 0
          ? `<path d="M${cx} ${cy - 24} l-5 8 h10 z" fill="var(--uzak)"/>`
          : `<path d="M${cx} ${cy + 24} l-5 -8 h10 z" fill="var(--uzak)"/>`
      } else if (h?.tur === 'ERKEN') ek = `<line x1="${cx - 16}" x2="${cx - 9}" y1="${cy}" y2="${cy}" stroke="var(--uzak)" stroke-width="3"/>`
      else if (h?.tur === 'GEC') ek = `<line x1="${cx + 9}" x2="${cx + 16}" y1="${cy}" y2="${cy}" stroke="var(--uzak)" stroke-width="3"/>`
    }
    noktalar.push(`<circle class="porte-daire" data-durum="${durum}" cx="${cx}" cy="${cy}" r="7" ${eksik ? `fill="none" stroke="${renk}" stroke-width="2"` : `fill="${renk}"`}/>${ek}`)
    x += adim
  }
  const genislik = Math.max(200, x + adim)
  const cizgi5 = [0, 1, 2, 3, 4].map((k) => `<line x1="0" x2="${genislik}" y1="${y(taban + k * 4)}" y2="${y(taban + k * 4)}" stroke="var(--porte)" stroke-width="1"/>`).join('')
  const say = (d: string) => notalar.filter((n) => n.durum === d).length
  const aciklama = gri ? K.porteGriAciklama : K.porteAciklama(say('DOGRU'), say('HATALI'), say('DEGERLENDIRILEMEDI'))
  return `<div class="porte-kaydir" tabindex="0" role="group" aria-label="${esc(aciklama)}" style="overflow-x:auto"><svg id="kontrol-porte" width="${genislik}" height="${yukseklik}" viewBox="0 0 ${genislik} ${yukseklik}" role="img" aria-label="${esc(aciklama)}">${cizgi5}${cizgiler.join('')}${olcuYazilari.join('')}${noktalar.join('')}</svg></div>`
}

/** Zaman çizgisi: doğru oranı (yeşil) ve değerlendirilemeyen oranı (gri) ayrı çizgiler; puan yokken çizgi kopar, sıfır çizilmez. */
export function zamanSvg(n: GecmisNoktasi[]): string {
  const g = 300, h = 80
  const x = (i: number) => (n.length <= 1 ? g / 2 : (g * i) / (n.length - 1))
  const y = (d: number) => h - Math.min(1, Math.max(0, d)) * h
  const seri = (renk: string, f: (p: GecmisNoktasi) => number | null) => {
    const parcalar: string[] = [], noktalar: string[] = []
    let acik: string[] = []
    n.forEach((p, i) => {
      const d = f(p)
      if (d === null) { if (acik.length > 1) parcalar.push(acik.join(' ')); acik = []; return }
      acik.push(`${x(i).toFixed(1)},${y(d).toFixed(1)}`)
      noktalar.push(`<circle cx="${x(i).toFixed(1)}" cy="${y(d).toFixed(1)}" r="3" fill="${renk}"/>`)
    })
    if (acik.length > 1) parcalar.push(acik.join(' '))
    return parcalar.map((p) => `<polyline points="${p}" fill="none" stroke="${renk}" stroke-width="2"/>`).join('') + noktalar.join('')
  }
  return `<svg id="kontrol-zaman-grafik" viewBox="0 0 ${g} ${h}" width="100%" height="${h}" role="img" aria-label="${esc(K.zamanGrafik)}">
    <line x1="0" x2="${g}" y1="0" y2="0" stroke="var(--cizgi)"/><line x1="0" x2="${g}" y1="${h}" y2="${h}" stroke="var(--cizgi)"/>
    ${seri('var(--hedef)', (p) => griOrani(p.olcu))}${seri('var(--dogru)', (p) => dogruOrani(p.olcu))}</svg>`
}

/**
 * Yavaş kayma grafiği: yatay eksen kayıt zamanı, dikey eksen yazılı perdeden sapma (cent, ±150 ile sınırlı). Orta çizgi
 * yazılı perde; noktalar notalar (yeşil doğru, kırmızı hatalı), kalın çizgi genel ton (çekirdek kestirimi).
 */
export function kaymaSvg(k: Kayma): string {
  const g = 300, h = 120, pay = 6
  const sure = Math.max(1, k.son - k.bas)
  const enB = Math.max(50, ...k.noktalar.map((p) => Math.abs(p.cent)), Math.abs(k.tonBas), Math.abs(k.tonSon))
  const x = (t: number) => (pay + ((t - k.bas) / sure) * (g - 2 * pay)).toFixed(1)
  const y = (c: number) => (h / 2 - (Math.max(-enB, Math.min(enB, c)) / enB) * (h / 2 - pay)).toFixed(1)
  const noktalar = k.noktalar.map((p) => `<circle class="kayma-nokta" cx="${x(p.t)}" cy="${y(p.cent)}" r="3" fill="${p.durum === 'HATALI' ? 'var(--uzak)' : 'var(--dogru)'}"/>`).join('')
  return `<svg id="kontrol-kayma-grafik" viewBox="0 0 ${g} ${h}" width="100%" height="${h}" role="img" aria-label="${esc(K.kaymaGrafik(kaymaCumlesi(k)))}">
    <line x1="0" x2="${g}" y1="${h / 2}" y2="${h / 2}" stroke="var(--porte)" stroke-dasharray="4 4"/>
    ${noktalar}<line id="kontrol-kayma-ton" x1="${x(k.bas)}" x2="${x(k.son)}" y1="${y(k.tonBas)}" y2="${y(k.tonSon)}" stroke="var(--vurgu)" stroke-width="3" stroke-linecap="round"/></svg>`
}

function onceSonraHtml(o: Onceki): string {
  const sut = (baslik: string, satirlar: string[]) => `<div class="onceki-sutun"><div class="mini-baslik">${esc(baslik)}</div>${satirlar.map((s) => `<div class="alt">${esc(s)}</div>`).join('')}</div>`
  return `<section class="kontrol-kart" id="kontrol-once-sonra" aria-labelledby="kontrol-os-baslik">
    <h3 id="kontrol-os-baslik" class="mini-baslik">${K.onceSonraBaslik}</h3><p class="alt">${esc(K.calisAralik(o.bas, o.son))}</p>
    <div class="iki" style="align-items:flex-start;gap:24px">${sut(K.onceBaslik(tarih(o.tarih)), hucre(o.once))}${sut(K.simdiBaslik, hucre(o.simdi))}</div></section>`
}

export async function sonucEkrani(k: KontrolKaydi) {
  const s = sonucOku(k.sonuc)
  let tum: KontrolKaydi[] = [k]
  try { tum = await kontrolleriOku(); if (!tum.some((x) => x.id === k.id)) tum.push(k) } catch { /* depo kapalı */ }
  const liste = ozetler(tum)
  const o = ozet(s)
  const onceki = oncekiyleKarsilastir(liste, { id: k.id, tarih: k.tarih, sonuc: s })
  const zaman = noktalar(liste, s.eserId, s.parti)
  const rows = satirlar(s)
  const aralik = enHataliAralik(s)
  const isaretli = new Set<string>()
  const calisAraligi = (): [number, number] | null => {
    const sec = rows.filter((r) => r.hata && isaretli.has(r.kimlik))
    if (sec.length) return secimAraligi(sec.flatMap((r) => { const l: number[] = []; for (let x = r.hata!.olcuBas; x <= Math.max(r.hata!.olcuSon, r.hata!.olcuBas); x++) l.push(x); return l }))
    return aralik
  }
  const eserAdi = k.baslik || k.partiAdi
  const tonMetni = o.eslik ? null : tonCumlesiAyarli(s.ton, !!k.mutlak)
  const ky = kayma(s, !!k.mutlak)
  ekran('kontrol-sonuc', `
    <div class="ust"><button class="geri" id="geri" aria-label="${K.geri}">${GERI}</button><h1 class="bosluk ust-baslik">${esc(eserAdi)}</h1></div>
    <section class="kontrol-kart" id="kontrol-ozet" aria-label="${K.sonucBaslik}">
      ${o.eslik ? `<p id="kontrol-eslik" role="status">${K.eslikIleti}</p>`
        : o.dogruYuzde !== null ? `<p class="yuzde" id="kontrol-dogru">${K.ozetDogru(o.dogruYuzde)}</p>` : `<p id="kontrol-yok">${K.ozetYok}</p>`}
      ${!o.eslik && o.degerlendirilemeyenYuzde > 0 ? `<p class="alt" id="kontrol-gri-oran">${K.ozetDegerlendirilemeyen(o.degerlendirilemeyenYuzde)}</p>` : ''}
      ${tonMetni ? `<p id="kontrol-ton">${esc(tonMetni)}</p>` : ''}
      ${o.bas !== null ? `<p class="alt">${esc(K.ozetBolum(k.partiAdi, o.bas, o.son ?? o.bas))}</p>` : ''}
    </section>
    ${onceki ? onceSonraHtml(onceki) : ''}
    ${o.eslik ? '' : `<section class="kontrol-kart"><h2 class="ara">${K.porteBaslik}</h2>${porteSvg(s, false)}<p class="alt">${K.porteRenkler}</p></section>`}
    ${ky ? `<section class="kontrol-kart" id="kontrol-kayma"><h2 class="ara">${K.kaymaBaslik}</h2>${kaymaSvg(ky)}
      <p class="alt" id="kontrol-kayma-ozet">${esc(kaymaCumlesi(ky))}</p><p class="alt">${K.kaymaRenkler}</p></section>` : ''}
    ${zaman.length > 1 ? `<section class="kontrol-kart" id="kontrol-zaman"><h2 class="ara">${K.zamanBaslik}</h2>${zamanSvg(zaman)}
      ${zaman.map((n) => `<p class="alt kontrol-zaman-satir">${esc(zamanSatiri(n))}</p>`).join('')}</section>` : ''}
    ${o.eslik ? '' : `
    <h2 class="ara">${K.hatalarBaslik}</h2>
    ${rows.length === 0 ? `<p class="alt" id="kontrol-hata-yok">${K.hataYok}</p>` : `<p class="alt" id="kontrol-ab-ipucu">${K.abIpucu}</p><ul class="kontrol-liste" id="kontrol-liste">
      ${rows.map((r) => satirHtml(r)).join('')}</ul>`}`}
    <p class="kontrol-alt-dugmeler"><button type="button" class="dugme ikincil" id="kontrol-yanlis">${M.hata.dugme}</button>
      <button type="button" class="dugme yalin" id="kontrol-sil">${K.kaydiSil}</button></p>
    <div class="alt-cubuk" id="kontrol-calis-cubuk"><div class="ic">
      <section id="kontrol-ab" class="kontrol-ab" aria-labelledby="kontrol-ab-durum" hidden>
        <p class="alt" id="kontrol-ab-satir"></p>
        <p class="kontrol-ab-durum" id="kontrol-ab-durum" role="status" aria-live="polite"></p>
        <p class="alt" id="kontrol-ab-ileti" hidden></p>
        <div class="iki"><button type="button" class="dugme ikincil" id="kontrol-ab-tekrar">${K.abTekrar}</button><button type="button" class="dugme yalin" id="kontrol-ab-durdur">${K.abDurdur}</button></div>
      </section>
      <div id="kontrol-calis-yer"></div>
    </div></div>
    <div id="kontrol-alt-bosluk" aria-hidden="true"></div>
  `)
  // sabit alt çubuk (A/B paneli açılınca uzar) sayfanın sonunu örtmesin: sonda çubuk kadar boşluk
  const altCubuk = document.getElementById('kontrol-calis-cubuk')!, bosluk = document.getElementById('kontrol-alt-bosluk')!
  const boslukAyarla = () => { bosluk.style.height = `${altCubuk.offsetHeight}px` }
  if (typeof ResizeObserver !== 'undefined') new ResizeObserver(boslukAyarla).observe(altCubuk)
  const cubuk = () => {
    const a = calisAraligi()
    const ic = document.getElementById('kontrol-calis-yer')!
    if (!a || o.eslik) { ic.innerHTML = ''; return }
    ic.innerHTML = `<button type="button" class="dugme birincil tam" id="kontrol-calis">${K.calisBolum}: ${esc(K.calisAralik(a[0], a[1]))}</button><p class="alt">${K.calisIpucu}</p>`
    document.getElementById('kontrol-calis')?.addEventListener('click', () => { abDurdur(); void eserBolumuAc(s.eserId, s.parti, a[0], a[1]) })
    boslukAyarla()
  }
  cubuk()
  document.querySelectorAll<HTMLInputElement>('.kontrol-sec').forEach((c) => c.addEventListener('change', () => {
    const i = c.dataset.kimlik ?? ''
    if (c.checked) isaretli.add(i); else isaretli.delete(i)
    cubuk()
  }))
  document.getElementById('geri')?.addEventListener('click', () => void kontrolEkrani())
  document.getElementById('kontrol-sil')?.addEventListener('click', () => void silGeriAlinir(k))
  document.getElementById('kontrol-yanlis')?.addEventListener('click', () => kontrolHataPenceresi(k, () => kontrolSesiOku(k.id), bildir))
  // hikâye 6: satıra dokun → önce doğrusu, sonra kaydın (A/B); satır kimlikle seçilir (K-079)
  let abSatir: Satir | null = null
  let abNesil = 0
  const panel = document.getElementById('kontrol-ab')!
  const durumMetni: Record<AbFaz, string> = { hazirlaniyor: K.abHazirlaniyor, dogrusu: K.abDogrusu, senin: K.abSenin, bitti: K.abBaslik, olmadi: K.abOlmadi }
  const fazYaz = (f: AbFaz) => {
    panel.dataset.faz = f
    document.getElementById('kontrol-ab-durum')!.textContent = durumMetni[f]
  }
  const abKapat = () => {
    abNesil++
    abDurdur()
    abSatir = null
    panel.hidden = true
    delete document.body.dataset.ab
    document.querySelectorAll('.kontrol-hata[data-secili]').forEach((e) => e.removeAttribute('data-secili'))
  }
  const abBaslat = async (r: Satir) => {
    const benim = ++abNesil
    abDurdur()
    abSatir = r
    document.querySelectorAll<HTMLElement>('.kontrol-hata').forEach((e) => { if (e.dataset.kimlik === r.kimlik) e.dataset.secili = '1'; else e.removeAttribute('data-secili') })
    panel.hidden = false
    document.body.dataset.ab = '1'
    document.getElementById('kontrol-ab-satir')!.textContent = r.metin
    const ileti = document.getElementById('kontrol-ab-ileti')!
    ileti.hidden = true
    fazYaz('hazirlaniyor')
    let parca: ReturnType<typeof parcaKur>
    let not: string | null = null
    try {
      const eser = await db.eser(s.eserId).catch(() => undefined)
      const notalar = dogruNotalar(eser?.nota ?? null, s, r)
      if (!notalar.length) throw new Error('nota')
      const hiz = (await sesHazirla()).sampleRate
      const dogru = dogruSentez(notalar, hiz)
      const aralik = kayitAraligi(s, r)
      let dilim: Float32Array | null = null
      if (aralik) {
        const kayitSes = await kontrolSesiOku(k.id)
        const cozuk = kayitSes ? await kayitCoz(k.id, kayitSes.veri) : null
        if (!cozuk) not = K.abSesYok
        else if (!(dilim = dilimle(cozuk.ses, cozuk.hiz, aralik, hiz))) not = K.abKayitYok
      } else not = K.abKayitYok
      parca = parcaKur(dogru, dilim, hiz)
    } catch {
      if (benim === abNesil) { fazYaz('olmadi'); bildir(K.abOlmadi) }
      return
    }
    if (benim !== abNesil) return
    panel.dataset.kayit = parca.kayitBasi >= 0 ? 'var' : 'yok'
    if (not) { ileti.textContent = not; ileti.hidden = false }
    try { await abCal(parca, (f) => { if (benim === abNesil) fazYaz(f) }) } catch { if (benim === abNesil) { fazYaz('olmadi'); bildir(K.abOlmadi) } }
  }
  document.querySelectorAll<HTMLButtonElement>('.kontrol-dinle').forEach((b) => b.addEventListener('click', () => {
    const r = rows.find((x) => x.kimlik === b.dataset.kimlik)
    if (r) void abBaslat(r)
  }))
  document.getElementById('kontrol-ab-tekrar')?.addEventListener('click', () => { if (abSatir) void abBaslat(abSatir) })
  document.getElementById('kontrol-ab-durdur')?.addEventListener('click', abKapat)
}

function satirHtml(r: Satir): string {
  const renk = r.gri ? 'var(--hedef)' : r.uyari ? 'var(--yakin)' : 'var(--uzak)'
  return `<li class="kontrol-hata" data-kimlik="${esc(r.kimlik)}" data-turler="${r.turler.join(' ')}" data-durum="${r.gri ? 'gri' : r.uyari ? 'uyari' : 'hata'}"><span class="kontrol-nokta" aria-hidden="true" style="background:${renk}"></span>
    <button type="button" class="kontrol-dinle" data-kimlik="${esc(r.kimlik)}" aria-label="${esc(K.abDinle(r.metin))}"><span class="kontrol-metin"${r.gri ? ' style="color:var(--soluk)"' : ''}>${esc(r.metin)}</span></button>
    ${r.gri ? '' : `<input type="checkbox" class="kontrol-sec" data-kimlik="${esc(r.kimlik)}" aria-label="${esc(r.metin + '. ' + K.sec)}">`}</li>`
}

export type { KSonuc }
