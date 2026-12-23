// Web oynatıcı ekranları: Kitaplık → Eser → Çalışma → Sonuç. Çerçevesiz, sade DOM.
import { Calisma, DokunTempo, sesIsinmasiNotasi, ilkAkorOlcusu, akordaNotaSesi, kendiSesiHazirla, ilkNotaHedefi, zorAraliklarJson, aralikGecmisiEkle, altPartiSecimi, arkaPlanAsildi, esnet, formOzeti, calismaPlani, gunlukOneri, gecmiseEkle, gecmisOzeti, notaOzeti, partiEsle, partiKodlari, perdeAdi, puanRengi } from './core'
import * as db from './db'
import type { Ayarlar, EserKaydi } from './db'
import { kartCiz, kartPaylas } from './kart'
import { PaketHatasi, onDenetim, paketiAc } from './paket'
import { MikrofonIzniYok, Oturum, gecikmeOlc, sesCoz, sesHazirla } from './ses'
import yeniliklerMetni from '../../app/src/main/assets/yenilikler.txt?raw'
import { M, olcuAraligi } from './metinler'
import { onayGeriAl, onayIste, onayVar, type OnayEki } from './onay'
import { bekleyenCokme, cokmeSoruldu, gunlukSatirlari } from './hata'
import { kesintiIzle } from './kesinti'
import { iosNotuGosterilsinMi, medyaOturumuKur } from './medya-oturumu'
import { lisanslarGoster } from './lisanslar'
import { gelistiriciAcik, gelistiriciAyarla, hataDugmesi, hataIcinSakla, hataPenceresi } from './hata-paketi'
import { kontrolHedefle, kontrolRozetleri, sekmeler, sekmeleriBagla } from './kontrol'
import { cihazKontroluEkrani } from './cihaz'
import { ilkNotaAdimi, ilkNotaPenceresi, zorAralikAdimlari } from './ilk-nota'
import { soyleSonrasiGerekir, soyleSonrasiOlc, sonYol, x2KayitGerekir, type X2Girdi } from './x2'
import { DILIM_BOYU, digerleriOku, digerleriYaz, gorunumOku, gorunumYaz, porteOnYukle, porteYukle, type Gorunum, type Porte } from './porte'

const KAYNAK = 'https://github.com/iwillcodesomething/nota-uyumu'
const app = () => document.getElementById('app')!
/** Geri düğmesinin simgesi; düğmenin adı aria-label'dadır. */
const GERI_SIMGESI = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M15 5l-7 7 7 7"/></svg>'

interface Ozet {
  baslik: string; besteci: string | null; tempo: number; kayittan: boolean; sure: number
  /** Notada yazılı ölçü sayısı; olculer çalınma sırasındadır (tekrarlar açılmış). */
  olcuSayisi?: number
  olculer: string[]; partiler: Array<{
    id: string; ad: string; aralik: string; notaSayisi: number; eslik?: boolean
    /** EK3 X3: alt parti (Tenor 1/2): grup, 1 ya da 2, bölme yolu (akor, ses, ortak, kayit). */
    altParti?: { grup: string; no: number; yol: string } | null
    /** "Partin ne?" kodu (S1…B2); numaralı tek aileli adlarda. */
    kod?: string | null
  }>
  /** EK3 X3: alt parti grupları; farkli: iki alt partinin notaları farklı. */
  altPartiler?: Array<{ grup: string; ad: string; yol: string; hatlar: string[]; farkli: boolean }>
}
/** Eserin formu (çekirdek formOzeti): sade metin ve çalınma sırası. */
interface FormOzeti { var: boolean; metin: string; yol: string; kullanici: boolean }
/** Canlı gösterge (çekirdek Calisma.canliSapma). */
interface CanliSapma { hedef: string; hedefden: string; cent: number; isaretli: number; yon: 'tiz' | 'pes' | 'dengede'; yakina: string | null }
interface Rapor {
  parti: string; genel: number; olculer: Array<{ sira: number; etiket: string; dogruluk: number }>
  zor: Array<{ sira: number; etiket: string; dogruluk: number }>; egilimCent: number | null
  /** GOREV-5 T6: eğilim kararı (çekirdek); tavsiye yoksa null. */
  egilim: { yon: 'pes' | 'tiz' | 'dengede'; cent: number; biraz: boolean } | null
  /** GOREV-5 T5: en fazla 3 çalışma döngüsü (en fazla 2 ölçü), en düşük puanlı önce. */
  zorYerler: Array<{ ilk: number; son: number; ilkEtiket: string; sonEtiket: string; puan: number; ipucu?: { tur: 'pes' | 'tiz' | 'sessiz' | 'atlama'; cent: number; yarimSes?: number } | null }>
  sesliOran: number; notaSayisi: number; degerlendirilenOran?: number; puanGosterilir?: boolean
  /** EK3 X2: puan yoksa nedeni (WebCore degerlendir). */
  puanYokNedeni?: 'hoparlor' | 'kapi' | null
  /** Görev 7 Ek 1 §1.4: değerlendirilemeyen notaların nedenleri [anahtar, sayı]. */
  nedenler?: Array<[string, number]>
  degerlendirilenOlcuOrani?: number; kayitKontrolOnerilir?: boolean
}

let ayarlar: Ayarlar = { ...db.VARSAYILAN_AYARLAR }
/** Açık eser için seçimler */
type Secim = { eser: EserKaydi; ozet: Ozet; parti: string; ilk: number; son: number }
let secim: Secim | null = null
let oturum: Oturum | null = null
let sonRapor: Rapor | null = null
let sonYeniRekor = false
/** Görev 7 §6.1: sonuç ekranındaki eser ve partinin son denemeleri (genel puan) ve geçen haftaya göre gelişme. */
interface GecmisOzeti { genel: number[]; gelisme: { etiket: string; once: number; sonra: number } | null }
interface CalismaPlani {
  yerler: Array<{ ilk: number; son: number; ilkEtiket: string; sonEtiket: string; ortalama: number; zayif: number; deneme: number; onceDinle?: boolean }>
  tempo: number | null
  oturan: { etiket: string; once: number; simdi: number } | null
  hizlandir: number | null; hizlandirIlk: number | null; hizlandirSon: number | null
}
let sonPlan: CalismaPlani | null = null
/** K-106 (v7 P6): kitaplığın "Bugünün çalışması" önerisi (çekirdek `GunlukCalisma`). */
interface GunlukOneri { eser: string; parti: string; ilk: number; son: number; ilkEtiket: string; sonEtiket: string; ortalama: number; tempo: number }
let sonGecmis: GecmisOzeti = { genel: [], gelisme: null }

/**
 * K-024: hoparlörle puanlama deneysel; varsayılan kapalı, arayüzde yok. Yalnız ölçüm ve deney için tarayıcıda
 * localStorage 'nu-hoparlor-deneysel' = '1' ile açılır (o zaman eski "Kulaklık takılı" anahtarı ve hoparlör modu döner).
 */
const HOPARLOR_DENEYSEL = (() => { try { return localStorage.getItem('nu-hoparlor-deneysel') === '1' } catch { return false } })()
/** Söyleme yolu: kulaklıkla tam eşlik, eşliksiz (başlangıç notasından sonra sessiz) ya da deneysel hoparlör. */
type SoyleYolu = 'kulaklik' | 'esliksiz' | 'hoparlor'

/**
 * Ana ekrana ekleme (enhance-pwa): Chromium'un kendi istemi bastırılır; kitaplıkta en az bir eser varken (uygulama
 * işe yaradıktan sonra) yazılı bir düğme gösterilir. Safari bu olayı göndermez; orada yardım metnindeki adım kalır.
 */
let kurulumIstegi: (Event & { prompt: () => Promise<unknown> }) | null = null
window.addEventListener('beforeinstallprompt', (e) => {
  e.preventDefault()
  kurulumIstegi = e as Event & { prompt: () => Promise<unknown> }
  if (document.body.dataset.ekran === 'kitaplik') void kitaplik()
})
window.addEventListener('appinstalled', () => { kurulumIstegi = null })

// ------------------------------------------------------------------ yardımcılar

export function esc(s: string | null | undefined): string {
  return (s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]!)
}

let bildirimZaman = 0
/** Sorun raporu için son iletiler ve yakalanmamış hatalar (yalnız bu cihazda, paylaşılırsa görünür). */
const sonIletiler: string[] = []
function iletiEkle(m: string) { sonIletiler.push(m); if (sonIletiler.length > 15) sonIletiler.shift() }
window.addEventListener('error', (e) => iletiEkle(M.rapor.hata(`${e.message} (${(e.filename || '').split('/').pop()}:${e.lineno})`)))
window.addEventListener('unhandledrejection', (e) => iletiEkle(M.rapor.hata(String((e.reason as Error)?.message ?? e.reason))))

/**
 * Kısa ileti. [ayrinti] (EK2 E1, dosya reddi) verilirse iletinin altında kapalı "Ayrıntılar" bölümünde durur; metin
 * dosyadan gelebileceği için yalnız textContent ile yazılır.
 */
export function bildir(mesaj: string, ayrinti?: string) {
  iletiEkle(mesaj)
  const b = document.getElementById('bildirim')!
  b.textContent = mesaj
  if (ayrinti) {
    const d = document.createElement('details')
    const s = document.createElement('summary')
    s.textContent = M.ice.ayrintilar
    const p = document.createElement('pre')
    p.textContent = ayrinti
    d.append(s, p)
    b.append(d)
  }
  b.classList.add('goster')
  clearTimeout(bildirimZaman)
  // Uzun iletiler (mikrofon izni gibi) okunacak kadar kalır: 4,5 sn + kelime başına 0,3 sn
  bildirimZaman = window.setTimeout(() => b.classList.remove('goster'), 4500 + mesaj.split(/\s+/).length * 300 + (ayrinti ? 6000 : 0))
}

/** EK3 X1: silmeden sonra "Geri al" bu kadar süre görünür. */
export const GERI_ALMA_MS = 10_000

/**
 * EK3 X1: iletinin yanında [GERI_ALMA_MS] boyunca "Geri al" düğmesi. Süre dolunca ya da başka bir ileti gelince düğme
 * kalkar; geri alma bir kez çalışır.
 */
export function geriAlinabilirBildir(mesaj: string, geriAl: () => Promise<void>) {
  bildir(mesaj)
  const b = document.getElementById('bildirim')!
  const d = document.createElement('button')
  d.type = 'button'; d.id = 'geri-al'; d.className = 'dugme yalin'; d.textContent = M.eser.geriAl
  let bitti = false
  d.addEventListener('click', () => {
    if (bitti) return
    bitti = true; clearTimeout(bildirimZaman); d.remove(); b.classList.remove('goster')
    void geriAl()
  })
  b.append(d)
  clearTimeout(bildirimZaman)
  bildirimZaman = window.setTimeout(() => { bitti = true; d.remove(); b.classList.remove('goster') }, GERI_ALMA_MS)
}

/**
 * EK3 X1: "Eseri bu cihazdan sil". Eser kaydı hemen silinir (sekme bu arada kapanırsa silme tamamdır, yarım durum
 * kalmaz) ve bellekte tutulur; "Geri al" aynı kaydı (parti kayıtları dahil) geri yazar. En iyi sonuçlar ve son seçilen
 * parti (kv deposu) hiç silinmez: eser geri alınınca ya da yeniden eklenince ilerleme yerindedir.
 */
async function eserSilGeriAlinir(kayit: db.EserKaydi) {
  await db.eserSil(kayit.id); secim = null
  await kitaplik()
  geriAlinabilirBildir(M.eser.silindi, async () => {
    await db.eserKaydet(kayit)
    if (document.body.dataset.ekran === 'kitaplik') await kitaplik()
    bildir(M.eser.geriAlindi)
  })
}

/** Odaktaki denetimin yeniden çizimden sonra bulunabilmesi için seçicisi. */
function odakSecicisi(): string | null {
  const el = document.activeElement as HTMLElement | null
  if (!el || !app().contains(el)) return null
  if (el.id) return '#' + CSS.escape(el.id)
  for (const a of ['ses', 'tol', 'sira', 'id']) {
    const v = el.dataset[a]
    if (v !== undefined) return `[data-${a}="${CSS.escape(v)}"]`
  }
  return null
}

/**
 * Ekranı çizer. Başka ekrana geçişte sayfa başa döner ve odak başlığa gider (ekran okuyucu yeni ekranı okur).
 * Aynı ekran yeniden çizilince (ayar değişti) kaydırma yeri ve odak korunur; klavyeyle ayar yapan yerini kaybetmez.
 */
export function ekran(ad: string, html: string) {
  const ayni = document.body.dataset.ekran === ad
  const odak = ayni ? odakSecicisi() : null
  const y = window.scrollY
  document.body.dataset.ekran = ad
  app().innerHTML = html
  if (ayni) {
    window.scrollTo(0, y)
    if (odak) app().querySelector<HTMLElement>(odak)?.focus({ preventScroll: true })
    return
  }
  window.scrollTo(0, 0)
  const h1 = app().querySelector<HTMLElement>('h1')
  if (h1) { h1.tabIndex = -1; h1.focus({ preventScroll: true }) }
}

const $ = <T extends HTMLElement = HTMLElement>(sel: string) => app().querySelector<T>(sel)!
const on = (sel: string, ev: string, fn: (e: Event) => void) => app().querySelector(sel)?.addEventListener(ev, fn)

function sureMetni(sn: number) {
  const s = Math.round(sn)
  return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`
}

// G7 §4.2: renk kuralı çekirdekte (PuanRengi; Android ile aynı). Renk değerleri tokens.css'te.
const RENK_DEGISKENI: Record<string, string> = { yesil: 'var(--dogru)', sari: 'var(--sari)', kirmizi: 'var(--uzak)' }
const renk = (a: number) => RENK_DEGISKENI[puanRengi(a)]

async function enIyi(): Promise<Record<string, number>> { return db.oku('en-iyi', {} as Record<string, number>) }

function ayarKaydet() { void db.yaz('ayarlar', ayarlar) }

function standalone(): boolean {
  return window.matchMedia?.('(display-mode: standalone)').matches || (navigator as Navigator & { standalone?: boolean }).standalone === true
}

function ios(): boolean {
  return /iPad|iPhone|iPod/.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1)
}

// ------------------------------------------------------------------ parti (Görev 6 D2)

/** Koristin partisi: S1…B2 (çekirdek partiKodlari) ya da BILMIYORUM. Yalnız bu tarayıcıda (localStorage) saklanır. */
const PARTI_ANAHTARI = 'nu-parti'
const BILMIYORUM = '?'
/** Depolama kapalıysa bu sayfa oturumunda seçilen parti bellekte tutulur. */
let bellekteParti: string | null = null

function kayitliParti(): string | null {
  if (bellekteParti) return bellekteParti
  try { return localStorage.getItem(PARTI_ANAHTARI) } catch { return null }
}
function partiKaydet(kod: string) {
  bellekteParti = kod
  try { localStorage.setItem(PARTI_ANAHTARI, kod) } catch { /* depolama kapalı: bu oturumda geçerli */ }
}
/** Parti hiç sorulmadı (ya da kayıt okunamıyor): ilk açılışta sorulur. */
function partiSorulmadi(): boolean {
  const k = kayitliParti()
  return k !== BILMIYORUM && !partiKodlari().includes(k ?? '')
}
const partiAdi = (kod: string | null) => (kod && M.partiSecimi.adlar[kod]) || M.partiSecimi.bilmiyorum

/** Parti seçenekleri: dokununca seçilen düğmeler (soru penceresi) ya da radyo grubu (Ayarlar). */
function partiIzgarasi(secili: string | null, radyo: boolean): string {
  const kodlar = [...partiKodlari(), BILMIYORUM]
  return `<div class="secenek-izgara" ${radyo ? `role="radiogroup" aria-labelledby="ayar-parti"` : ''}>${kodlar.map((k) => radyo
    ? `<button class="dugme ikincil secenek${k === BILMIYORUM ? ' genis' : ''}" role="radio" aria-checked="${k === secili}" tabindex="${k === secili || (!secili && k === kodlar[0]) ? 0 : -1}" data-kod="${k}"><span class="tik" aria-hidden="true"></span>${partiAdi(k)}</button>`
    : `<button class="dugme ikincil secenek${k === BILMIYORUM ? ' genis' : ''}" data-kod="${k}">${partiAdi(k)}</button>`).join('')}</div>`
}

/** KVKK onay penceresine eklenen parti sorusu: partiye dokunmak hem partiyi kaydeder hem onaydır (tek dokunuş). */
function partiEki(): OnayEki {
  return {
    html: `<h3 id="psoru">${M.partiSecimi.soru}</h3><p class="alt">${M.partiSecimi.aciklama}</p>${partiIzgarasi(null, false)}<p class="alt">${M.partiSecimi.onayNotu}</p>`,
    bagla: (d, onayla) => d.querySelectorAll<HTMLButtonElement>('[data-kod]').forEach((b) => b.addEventListener('click', () => { partiKaydet(b.dataset.kod!); onayla() })),
  }
}

/** Onay verilmiş ama parti sorulmamışsa (önceki sürümden gelen) yalnız parti sorulur. Escape: bir dahaki açılışta yeniden. */
function partiSor(): Promise<void> {
  return new Promise((coz) => {
    const d = document.createElement('dialog')
    d.id = 'psorusu'
    d.setAttribute('aria-labelledby', 'psoru')
    d.innerHTML = `<h2 id="psoru" tabindex="-1">${M.partiSecimi.soru}</h2><p class="alt">${M.partiSecimi.aciklama}</p>${partiIzgarasi(null, false)}`
    document.body.appendChild(d)
    d.addEventListener('close', () => { d.remove(); coz() })
    d.querySelectorAll<HTMLButtonElement>('[data-kod]').forEach((b) => b.addEventListener('click', () => { partiKaydet(b.dataset.kod!); d.close() }))
    d.showModal()
    d.querySelector<HTMLElement>('#psoru')!.focus()
  })
}

/**
 * Eserin açılacağı parti: bu eserde elle seçilen (son-parti) varsa o; yoksa kayıtlı partinin en yakın eşleşmesi
 * (çekirdek partiEsle, Android ile aynı kural); eşleşme yoksa ilk parti ve sorulur ([sor] true).
 */
function acilacakParti(sesler: Ozet['partiler'], sonParti: string | null): { id: string | null; sor: boolean; otomatik: boolean } {
  const el = sesler.find((p) => p.id === sonParti)
  if (el) return { id: el.id, sor: false, otomatik: false }
  const k = kayitliParti()
  if (!k || !partiKodlari().includes(k)) return { id: null, sor: false, otomatik: false }
  const i = partiEsle(k, sesler.map((p) => p.ad))
  return i >= 0 ? { id: sesler[i].id, sor: false, otomatik: true } : { id: null, sor: sesler.length > 1, otomatik: false }
}

/** EK3 X3: korist alt parti sorusunu bir kez cevapladı mı (Android: korist/alt_parti_onay). */
const ALT_PARTI_ANAHTARI = 'nu-alt-parti-onay'
let bellekteAltParti = false
function altPartiOnaylandi(): boolean {
  if (bellekteAltParti) return true
  try { return localStorage.getItem(ALT_PARTI_ANAHTARI) === '1' } catch { return false }
}
function altPartiOnayla() {
  bellekteAltParti = true
  try { localStorage.setItem(ALT_PARTI_ANAHTARI, '1') } catch { /* depolama kapalı: bu oturumda geçerli */ }
}

/**
 * EK3 X3 madde 5: kayıtlı parti bölünmüş bir partiye eşlendi ve iki alt parti farklı (çekirdek AltParti.secimGerekli,
 * Android ile aynı kural). Bir kez sorulur; seçim kayıtlı parti olur (S1…B2) ve sonraki eserlerde de geçerlidir.
 */
function altPartiYonlendir(s: Secim) {
  if (altPartiOnaylandi()) return
  const hatlar = JSON.parse(altPartiSecimi(s.eser.nota, s.parti)) as Array<{ id: string; ad: string; kod: string | null }>
  if (hatlar.length !== 2) return
  const acik = s.parti
  const ad = s.ozet.altPartiler?.find((g) => g.hatlar.includes(hatlar[0].id))?.ad ?? hatlar[0].ad.replace(/ 1$/, '')
  const d = document.createElement('dialog')
  d.id = 'altparti'
  d.setAttribute('aria-labelledby', 'altparti-baslik')
  d.setAttribute('aria-describedby', 'altparti-metni')
  d.innerHTML = `<h2 id="altparti-baslik" tabindex="-1">${esc(M.altParti.secimBaslik(ad))}</h2><p id="altparti-metni">${esc(M.altParti.secimMetni(ad))}</p>
    <div class="secenek-izgara">${hatlar.map((h) => `<button class="dugme ikincil secenek" data-id="${esc(h.id)}" aria-pressed="${h.id === acik}">${esc(h.ad)}</button>`).join('')}</div>
    <form method="dialog"><button class="dugme yalin tam">${M.genel.kapat}</button></form>`
  document.body.appendChild(d)
  d.addEventListener('close', () => { d.remove(); altPartiOnayla() })
  d.querySelectorAll<HTMLButtonElement>('[data-id]').forEach((b) => b.addEventListener('click', () => {
    const h = hatlar.find((x) => x.id === b.dataset.id)!
    if (h.kod && partiKodlari().includes(h.kod)) partiKaydet(h.kod)
    d.close()
    if (secim && secim.eser.id === s.eser.id) { secim.parti = h.id; void eserEkrani() }
  }))
  d.showModal()
  d.querySelector<HTMLElement>('#altparti-baslik')!.focus()
}

/** Eserde kayıtlı parti yok: hangi partinin çalışılacağı sorulur; seçim bu eser için hatırlanır. */
function partiYokSor(s: Secim) {
  const sesler = s.ozet.partiler.filter((p) => !p.eslik)
  const d = document.createElement('dialog')
  d.id = 'pyok'
  d.setAttribute('aria-labelledby', 'pyok-baslik')
  d.setAttribute('aria-describedby', 'pyok-metni')
  d.innerHTML = `<h2 id="pyok-baslik" tabindex="-1">${M.partiSecimi.yokBaslik}</h2><p id="pyok-metni">${M.partiSecimi.yok(esc(partiAdi(kayitliParti())))}</p>
    <div class="secenek-izgara">${sesler.map((p) => `<button class="dugme ikincil secenek" data-id="${esc(p.id)}">${esc(p.ad)}</button>`).join('')}</div>
    <form method="dialog"><button class="dugme yalin tam">${M.genel.kapat}</button></form>`
  document.body.appendChild(d)
  d.addEventListener('close', () => d.remove())
  d.querySelectorAll<HTMLButtonElement>('[data-id]').forEach((b) => b.addEventListener('click', () => {
    d.close()
    s.parti = b.dataset.id!; void db.yaz('son-parti|' + s.eser.id, s.parti); void eserEkrani()
  }))
  d.showModal()
  d.querySelector<HTMLElement>('#pyok-baslik')!.focus()
}

// ------------------------------------------------------------------ kitaplık

/** Son çalışılan eser en üstte (Görev 6 D1): eser başına son Dinle/Söyle zamanı. */
async function sonCalismalar(): Promise<Record<string, number>> { return db.oku('son-calisma', {} as Record<string, number>) }
async function sonCalismaYaz(id: string) {
  const m = await sonCalismalar(); m[id] = Date.now(); await db.yaz('son-calisma', m)
}

const AYAR_SIMGESI = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z"/></svg>'

/** İlk açılış rehberi (Görev 6 D3): koro grubundaki dosya ve açma düğmesi, kendi örnek eserimizle çizilmiş iki görsel. */
function rehber(): string {
  const K = M.kitaplik
  return `<section class="rehber" aria-labelledby="rehber-baslik">
    <h2 class="ara" id="rehber-baslik">${K.rehberBaslik}</h2>
    <p>${K.rehberMetin}</p>
    <ol class="rehber-adimlar">
      <li><figure>
        <div class="gorsel sohbet" aria-hidden="true">
          <div class="sohbet-ust">${K.rehberGrup}</div>
          <div class="balon"><div class="kimden">${K.rehberSef}</div>
            <div class="dosya"><span class="dosya-simge"></span><span><b>${K.rehberDosya}</b><br><small>${K.rehberDosyaAlt}</small></span></div>
            <div>${K.rehberMesaj}</div><span class="dokunus"></span></div>
        </div>
        <figcaption>${ios() ? K.rehberAdim1Ios : K.rehberAdim1Android}</figcaption>
      </figure></li>
      <li><figure>
        <div class="gorsel uygulama" aria-hidden="true">
          <div class="mini-baslik">${M.uygulama.ad}</div>
          <div class="mini-satir">${K.rehberDosya}</div>
          <div class="mini-dugme">${K.paketAc}<span class="dokunus"></span></div>
        </div>
        <figcaption>${K.rehberAdim2}</figcaption>
      </figure></li>
    </ol>
  </section>`
}

/** K-108 (B): üç adımlık tanıtım kartının kapatıldığı bayrak (yalnız bu tarayıcıda). */
const TANITIM = 'nu-tanitim'
function tanitimAcik(): boolean {
  try { return localStorage.getItem(TANITIM) !== '1' } catch { return false }
}

/** V13: yerleşik ses ısınmasının kitaplık kimliği. */
const ISINMA_ID = 'yerlesik/ses-isinmasi'

export async function kitaplik() {
  oturum?.durdur(); oturum = null
  // IndexedDB kapalıysa (bazı özel pencereler) boş ekran yerine ne yapılacağı söylenir
  let list: EserKaydi[] = [], depoYok = false
  try { list = await db.eserler() } catch { depoYok = true }
  // Son çalışılan (ya da son eklenen) en üstte
  const son = await sonCalismalar().catch(() => ({} as Record<string, number>))
  list.sort((a, b) => Math.max(son[b.id] ?? 0, b.eklenme) - Math.max(son[a.id] ?? 0, a.eklenme))
  const K = M.kitaplik
  const rozetler = await kontrolRozetleri()
  let gunluk: GunlukOneri | null = null
  try { gunluk = JSON.parse(gunlukOneri(await db.oku<string | null>('gecmis', null), JSON.stringify(list.map((e) => e.id)), Date.now())) as GunlukOneri | null } catch { /* geçmiş okunamadı: öneri yok */ }
  const gunlukEser = gunluk ? list.find((e) => e.id === gunluk!.eser) : undefined
  ekran('kitaplik', `
    <div class="ust kitaplik-ust"><h1 class="kucuk">${M.uygulama.ad}</h1><span class="bosluk"></span>
      <button class="geri simge" id="ayarlar" aria-label="${K.ayarlar}">${AYAR_SIMGESI}</button></div>
    ${sekmeler('calis')}
    ${depoYok ? `<p class="not-kutusu" role="alert">${M.genel.depolamaYok}</p>` : ''}
    ${gunluk && gunlukEser ? `<section id="gunluk-calisma"><h2 class="ara">${K.gunlukBaslik}</h2>
      <p><button class="dugme ikincil tam" id="gunluk-dugme">${esc(K.gunlukDugme(gunlukEser.baslik, olcuAraligi(gunluk.ilkEtiket, gunluk.sonEtiket), gunluk.tempo))}</button></p>
      <p class="alt">${esc(K.gunlukNot(Math.round(gunluk.ortalama * 100)))}</p></section>` : ''}
    ${list.length > 0 ? `<div class="liste" id="eserler" role="list" aria-label="${K.eserlerin}">
      ${list.map((e) => `
        <div role="listitem"><button class="satir-btn eser" data-id="${esc(e.id)}">
          <span class="bilgi"><div class="ad">${esc(e.baslik)}</div>
          <div class="alt">${esc([e.paketBaslik, e.besteci].filter(Boolean).join(', '))}</div>
          ${rozetler[e.id] ? `<div class="alt kontrol-rozet">${esc(rozetler[e.id])}</div>` : ''}</span>
          <span class="ok" aria-hidden="true"><svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 5l7 7-7 7"/></svg></span>
        </button></div>`).join('')}
    </div>` : depoYok ? '' : `${rehber()}
      ${location.protocol !== 'file:' ? `<p class="alt">${K.bosOrnekli}</p><button class="dugme ikincil" id="ornek">${K.ornekAc}</button>` : `<p class="alt">${K.bos}</p>`}`}
    ${depoYok || list.some((e) => e.id === ISINMA_ID) ? '' : `<p><button class="dugme yalin" id="isinma">${K.isinmaEkle}</button></p>`}
    ${tanitimAcik() ? `<section class="tanitim" id="tanitim" aria-labelledby="tanitim-baslik">
      <h2 class="ara" id="tanitim-baslik">${K.tanitimBaslik}</h2>
      <ol class="tanitim-adimlar">${K.tanitimAdimlar.map((a) => `<li>${a}</li>`).join('')}</ol>
      <p><button class="dugme yalin" id="tanitim-kapat">${K.tanitimAnladim}</button></p></section>` : ''}
    ${kurulumIstegi && list.length > 0 && !standalone() ? `<p><button class="dugme yalin" id="kur">${K.anaEkranaEkle}</button></p>` : ''}
    <p class="gizlilik">${K.gizlilikKisa} <a href="#" id="gizlilik">${K.gizlilikBag}</a></p>
    <!-- accept verilmez: iPhone tanımadığı uzantıyı (.notauyumu, .nuk) "accept" listesinde gri gösterip seçtirmez -->
    <input id="paket-sec" class="gorunmez" type="file" aria-label="${K.dosyaSecEtiketi}">
    <div class="alt-cubuk"><div class="ic">
      <label class="dugme birincil" for="paket-sec">${K.paketAc}</label>
    </div></div>
  `)
  // KVKK: onay yoksa dosya seçici açılmadan önce sorulur
  on('label[for="paket-sec"]', 'click', (e) => {
    if (onayVar()) return
    e.preventDefault()
    void onayli().then((ok) => { if (ok) document.querySelector<HTMLInputElement>('#paket-sec')?.click() })
  })
  on('#paket-sec', 'change', async (ev) => {
    const girdi = ev.target as HTMLInputElement
    const f = girdi.files?.[0]
    if (f) await paketYukle(f)
    girdi.value = ''
  })
  on('#tanitim-kapat', 'click', () => {
    try { localStorage.setItem(TANITIM, '1') } catch { /* depolama kapalı: bu açılışta kapanır */ }
    document.querySelector('#tanitim')?.remove()
  })
  // V13: yerleşik ses ısınması (V8); kitaplığa bir kez eklenir, sonra her eser gibi açılır
  on('#isinma', 'click', async () => {
    if (!(await onayli())) return
    const baslik = K.isinmaBaslik
    const kayit: EserKaydi = {
      id: ISINMA_ID, paketId: 'yerlesik', paketBaslik: K.isinmaAlt, baslik, besteci: null, tempo: 84,
      nota: sesIsinmasiNotasi(baslik), sesGruplari: ['Soprano', 'Alto', 'Tenor', 'Bas'], eklenme: Date.now(),
    }
    try { await db.eserKaydet(kayit) } catch { bildir(M.genel.depolamaYok); return }
    await eserAc(ISINMA_ID)
  })
  on('#ornek', 'click', async () => {
    if (!(await onayli())) return
    try {
      const r = await fetch('./ornek.nuk')
      if (!r.ok) throw new Error()
      await paketYukle(new File([await r.arrayBuffer()], 'ornek.nuk'))
    } catch { bildir(K.ornekYok) }
  })
  sekmeleriBagla()
  app().querySelectorAll<HTMLButtonElement>('.eser').forEach((b) => b.addEventListener('click', () => eserAc(b.dataset.id!)))
  on('#kur', 'click', async () => {
    const istek = kurulumIstegi; kurulumIstegi = null
    if (!istek) return
    await istek.prompt()
    void kitaplik()
  })
  on('#gunluk-dugme', 'click', () => { if (gunluk) void gunlukAc(gunluk) })
  on('#gizlilik', 'click', (e) => { e.preventDefault(); gizlilikGoster() })
  on('#ayarlar', 'click', () => void ayarlarEkrani())
}

/** K-106: öneriyi aç: eser, o parti, o ölçüler ve önerilen tempo (eser açılışı tempoyu sıfırlasa da öneri uygulanır). */
async function gunlukAc(o: GunlukOneri) {
  await eserAc(o.eser)
  if (!secim || secim.eser.id !== o.eser) return
  const n = secim.ozet.olculer.length
  if (o.son > n) return
  if (secim.ozet.partiler.some((p) => p.id === o.parti && !p.eslik)) secim.parti = o.parti
  if (o.tempo !== ayarlar.tempo) { ayarlar.tempo = o.tempo; ayarKaydet() }
  secim.ilk = o.ilk; secim.son = o.son
  await eserEkrani()
}

// ------------------------------------------------------------------ ayarlar (Görev 6 D1, D2)

async function ayarlarEkrani() {
  const A = M.ayarlar, K = M.kitaplik
  const eserSayisi = (await db.eserler().catch(() => [])).length
  ekran('ayarlar', `
    <div class="ust"><button class="geri" id="geri" aria-label="${A.geri}">${GERI_SIMGESI}</button></div>
    <h1 class="sayfa">${A.baslik}</h1>
    <h2 class="ara" id="ayar-parti">${A.partin}</h2>
    <p class="alt">${M.partiSecimi.ayarAciklama}</p>
    ${partiIzgarasi(kayitliParti(), true)}
    ${kayitliParti() === BILMIYORUM ? `<p class="alt">${M.partiSecimi.bilmiyorumNot}</p>` : ''}
    ${anahtar('gelistirici', A.gelistirici, gelistiriciAcik())}
    <p class="alt">${A.gelistiriciAciklama}</p>
    <h2 class="ara">${M.cihaz.baslik}</h2>
    <p class="alt">${M.cihaz.ayarAciklama}</p>
    <button class="dugme ikincil tam" id="cihaz-kontrolu">${M.cihaz.baslik}</button>
    <h2 class="ara">${A.yardim}</h2>
    <details>
      <summary>${K.nasilAcarim}</summary>
      <ol class="adimlar">${(ios() ? K.adimlarIos : K.adimlarAndroid).map((a) => `<li>${a}</li>`).join('')}</ol>
      ${!standalone() ? `<p>${ios() ? K.anaEkranIos : K.anaEkranDiger} ${K.anaEkranSonra}</p>` : ''}
    </details>
    <h2 class="ara">${A.gizlilik}</h2>
    <p class="gizlilik">${K.gizlilik}${onayVar() ? ` <a href="#" id="onay-geri">${M.onay.geriAl}</a>` : ''}</p>
    <h2 class="ara">${A.hakkinda}</h2>
    <p class="gizlilik">${K.acikKaynak} <a href="${KAYNAK}" target="_blank" rel="noopener">${K.kaynakKodu}</a>, <a href="#" id="lisanslar">${K.lisanslar}</a></p>
    <p class="gizlilik">${K.surum(__SURUM__)} <a href="#" id="yenilikler">${K.yenilikler}</a>, <a href="#" id="sorun">${K.sorunBildir}</a></p>
  `)
  on('#geri', 'click', () => void kitaplik())
  const secenekler = [...app().querySelectorAll<HTMLButtonElement>('[data-kod]')]
  const sec = (b: HTMLButtonElement) => { partiKaydet(b.dataset.kod!); bildir(M.partiSecimi.kaydedildi(partiAdi(b.dataset.kod!))); void ayarlarEkrani() }
  secenekler.forEach((b, i) => {
    b.addEventListener('click', () => sec(b))
    // Radyo grubu: oklarla seçim değişir, grup tek Tab durağıdır
    b.addEventListener('keydown', (e) => {
      const yon = e.key === 'ArrowDown' || e.key === 'ArrowRight' ? 1 : e.key === 'ArrowUp' || e.key === 'ArrowLeft' ? -1 : 0
      if (!yon) return
      e.preventDefault()
      const sonraki = secenekler[(i + yon + secenekler.length) % secenekler.length]
      sonraki.focus(); sec(sonraki)
    })
  })
  on('#cihaz-kontrolu', 'click', () => void cihazKontroluEkrani(() => void ayarlarEkrani()))
  on('#gelistirici', 'change', (e) => gelistiriciAyarla((e.target as HTMLInputElement).checked)) // EK3 X0
  on('#onay-geri', 'click', (e) => { e.preventDefault(); onayGeriAl(); bildir(M.onay.geriAlindi); void ayarlarEkrani() })
  on('#yenilikler', 'click', (e) => { e.preventDefault(); yenilikleriGoster() })
  on('#sorun', 'click', (e) => { e.preventDefault(); void sorunBildir(eserSayisi) })
  on('#lisanslar', 'click', (e) => { e.preventDefault(); lisanslarGoster(__KAYNAK_ETIKETI__) })
}

function metinPenceresi(baslik: string, metin: string, ek = '') {
  const d = document.createElement('dialog')
  d.setAttribute("aria-labelledby", "pencere-baslik")
  d.innerHTML = `<h2 id="pencere-baslik">${esc(baslik)}</h2><pre class="lisans" tabindex="0" role="region" aria-labelledby="pencere-baslik">${esc(metin)}</pre>${ek}<form method="dialog"><button class="dugme ikincil tam">${M.genel.kapat}</button></form>`
  document.body.appendChild(d); d.showModal(); d.addEventListener('close', () => d.remove())
  return d
}

/** KVKK onayı (onay.ts): paket açma, dinleme ve mikrofon bu kapıdan geçer. */
export const onayli = () => onayIste(gizlilikGoster, partiSorulmadi() ? partiEki() : undefined)
function gizlilikGoster() { metinPenceresi(M.onay.gizlilikBasligi, `${M.kitaplik.gizlilik}\n\n${M.onay.gizlilikEk}`) }

function yenilikleriGoster() { metinPenceresi(M.kitaplik.yenilikler, yeniliklerMetni) }

function sorunRaporu(eserSayisi: number): string {
  const R = M.rapor
  return [
    R.ilkSatir,
    R.tarih(new Date().toLocaleString('tr-TR')),
    R.surum(__SURUM__),
    R.tarayici(navigator.userAgent),
    R.ekran(document.body.dataset.ekran ?? '?', innerWidth, innerHeight, eserSayisi, standalone()),
    '', R.sonIletiler, ...(sonIletiler.length ? sonIletiler.map((m) => '- ' + m) : [R.yok]),
    ...(gunlukSatirlari().length ? ['', R.hataGunlugu, ...gunlukSatirlari()] : []),
    '', R.neYapiyordun,
  ].join('\n')
}

async function sorunBildir(eserSayisi: number) {
  const metin = sorunRaporu(eserSayisi)
  const d = metinPenceresi(M.rapor.baslik, metin, `<p class="alt">${M.rapor.sesGirmez}</p><button class="dugme birincil tam" id="rapor-paylas">${M.rapor.paylas}</button>`)
  d.querySelector('#rapor-paylas')!.addEventListener('click', () => void raporuPaylas(metin))
}

/** Paylaşım sayfası (WhatsApp, e-posta); yoksa panoya. Ağ çağrısı yok. */
async function raporuPaylas(metin: string) {
  try {
    if (navigator.share) await navigator.share({ title: M.rapor.paylasimBasligi, text: metin })
    else { await navigator.clipboard.writeText(metin); bildir(M.rapor.panoya) }
  } catch { /* kullanıcı paylaşımı kapattı */ }
}

/** GOREV-6 D5: önceki açılışta yakalanmamış hata olduysa bir kez sorulur. */
async function cokmeSorusu() {
  if (!bekleyenCokme()) return
  const eserSayisi = (await db.eserler().catch(() => [])).length
  const C = M.cokme
  const d = document.createElement('dialog')
  d.setAttribute('aria-labelledby', 'cokme-baslik')
  d.innerHTML = `<h2 id="cokme-baslik">${C.baslik}</h2><p>${C.soru}</p><p class="alt">${C.aciklama}</p>
    <button class="dugme birincil tam" id="cokme-paylas">${C.paylas}</button>
    <form method="dialog"><button class="dugme ikincil tam" id="cokme-hayir">${C.simdiDegil}</button></form>`
  document.body.appendChild(d)
  d.addEventListener('close', () => { cokmeSoruldu(); d.remove() })
  d.querySelector('#cokme-paylas')!.addEventListener('click', () => {
    const metin = sorunRaporu(eserSayisi)
    cokmeSoruldu(); d.close()
    void raporuPaylas(metin)
  })
  d.showModal()
}

export async function paketYukle(f: File) {
  if (!(await onayli())) return
  try {
    // EK2 E1: boyut dosya okunmadan önce denetlenir (1 GB'lık dosya belleğe alınmaz)
    onDenetim(f.size)
    // Büyük paketlerde (kayıtlı) açma birkaç saniye sürer; dokunuşun karşılıksız kalmadığı görünsün
    if (f.size > 2_000_000) bildir(M.paket.aciliyor)
    const { baslik, eserler } = paketiAc(new Uint8Array(await f.arrayBuffer()))
    // Bütün eserler tek işlemde: biri yazılamazsa hiçbiri kalmaz
    await db.eserleriKaydet(eserler)
    void db.kaliciDepolamaIste()
    bildir(M.paket.acildi(baslik, eserler.length))
    if (eserler.length === 1) await eserAc(eserler[0].id)
    else await kitaplik()
  } catch (e) {
    const ad = (e as DOMException)?.name
    if (e instanceof PaketHatasi) bildir(e.message, `${e.kod}${e.tur ? ` (${e.tur})` : ''}\n${e.ayrinti}`)
    else bildir(ad === "QuotaExceededError" ? M.paket.yerYok
      : ad === "InvalidStateError" || ad === "UnknownError" || ad === "SecurityError" ? M.genel.depolamaYok : M.paket.acilamadi,
      `${ad ?? ''}: ${String((e as Error)?.message ?? e).slice(0, 200)}`)
  }
}

// ------------------------------------------------------------------ eser

export async function eserAc(id: string) {
  const e = await db.eser(id)
  if (!e) { bildir(M.eser.bulunamadi); return kitaplik() }
  const ozet = JSON.parse(notaOzeti(e.nota)) as Ozet
  const sonParti = await db.oku<string | null>('son-parti|' + id, null)
  const sesler = ozet.partiler.filter((p) => !p.eslik)
  // Görev 6 D2: eserde elle seçilen parti, yoksa kayıtlı partinin en yakın eşleşmesi; eşleşme yoksa sorulur
  const acilacak = acilacakParti(sesler, sonParti)
  const parti = acilacak.id ?? (sesler[0] ?? ozet.partiler[0]).id
  const yeni = !secim || secim.eser.id !== id
  if (yeni) {
    secim = { eser: e, ozet, parti, ilk: 1, son: ozet.olculer.length }
    // Görev 4 B: kayıtlı eser kayıttaki tempoda, %100 açılır (yavaşlatma ayarı başka eserden kalmasın)
    if (kayitli(secim) && ayarlar.tempo !== 100) { ayarlar.tempo = 100; ayarKaydet() }
  } else secim = { ...secim!, eser: e, ozet }
  await eserEkrani()
  if (yeni && acilacak.sor) partiYokSor(secim!)
  else if (yeni && acilacak.otomatik) altPartiYonlendir(secim!)
}

/**
 * v5 F5: Kontrol sonucundan "Bu bölümü çalış" ile çalışılan bölüm (Android KontrolDurumu.calisilan). Eser sayfasında
 * başlık ve "Bu bölümü yeniden kontrol et" gösterilir; kapatılana ya da yeniden kontrole geçilene kadar kalır.
 */
let calisilan: { eserId: string; parti: string; partiAdi: string; ilk: number; son: number } | null = null

/** v5 F4: Kontrol sonucundan "Bu bölümü çalış": eser sayfası parti ve ölçü aralığıyla açılır. */
export async function eserBolumuAc(id: string, parti: string, ilk: number, son: number) {
  await eserAc(id)
  if (!secim || secim.eser.id !== id) return
  const n = secim.ozet.olculer.length
  if (secim.ozet.partiler.some((p) => p.id === parti && !p.eslik)) secim.parti = parti
  secim.ilk = Math.min(Math.max(1, ilk), n)
  secim.son = Math.min(Math.max(secim.ilk, son), n)
  const p = secim.ozet.partiler.find((x) => x.id === secim!.parti)
  calisilan = { eserId: id, parti: secim.parti, partiAdi: p?.ad ?? secim.parti, ilk: secim.ilk, son: secim.son }
  await eserEkrani()
}

/** Eserde kayıt var mı (kayda göre zamanlanmış, tutti kaydı ya da parti kayıtları). */
function kayitli(s: Secim): boolean {
  return s.ozet.kayittan || !!s.eser.ses || (s.eser.partiSesleri?.length ?? 0) > 0
}

/** Görev 4 B: hangi tempo ve hızda çalındığı ("Kayıttaki tempo, %100" ya da "%80, 72 vuruş/dk"). */
function tempoYazisi(s: Secim): string {
  const o = s.ozet
  return kayitli(s) ? M.eser.tempoKayittaki(ayarlar.tempo) : M.eser.tempoDegeri(ayarlar.tempo, o.tempo > 0 ? Math.round(o.tempo * ayarlar.tempo / 100) : null)
}

/** V14/V15: tek bir kısa sesi çalar (akor ya da söyleyişini dinle); ekran değişince ya da yeniden basınca durur. */
let akorCalan: { ctx: AudioContext; src: AudioBufferSourceNode } | null = null
function akorDurdur() {
  const a = akorCalan
  akorCalan = null
  if (!a) return
  try { a.src.stop() } catch { /* zaten durmuş */ }
  void a.ctx.close()
}
/** [veri]yi [hiz] örnek/sn ile çalar; kendiliğinden bitince [bitince] çağrılır. Veri boşsa false. */
function sesCal(veri: Float32Array, hiz: number, bitince: () => void): boolean {
  akorDurdur()
  if (veri.length === 0) return false
  const ctx = new AudioContext()
  const tampon = ctx.createBuffer(1, veri.length, hiz)
  tampon.copyToChannel(new Float32Array(veri), 0)
  const src = ctx.createBufferSource()
  src.buffer = tampon; src.connect(ctx.destination)
  src.onended = () => { if (akorCalan?.src === src) { akorDurdur(); bitince() } }
  akorCalan = { ctx, src }
  src.start()
  return true
}

async function eserEkrani() {
  const s = secim!
  porteOnYukle() // Görev 7 §5.1: porte kütüphanesi çalışma ekranı açılmadan yüklenir
  const o = s.ozet
  const E = M.eser
  const rekor = await enIyi()
  const sesVar = !!s.eser.ses
  const tumu = s.ilk === 1 && s.son === o.olculer.length
  const F = M.form
  const form = JSON.parse(formOzeti(s.eser.nota, JSON.stringify(F.sablon))) as FormOzeti
  const seciliParti = s.parti
  const calisilanBu = calisilan?.eserId === s.eser.id ? calisilan : null
  // V14 (Android V11): seçili aralığın ilk akorlu ölçüsünde kendi notanı akorun içinde duy
  let akorOlcu = 0
  try { akorOlcu = ilkAkorOlcusu(s.eser.nota, s.parti, s.ilk) } catch { akorOlcu = 0 }
  akorDurdur()
  // V16 (Android V2, V9, V12): seçili aralığın ilk notası ve partinin zor aralıkları (geçmişe göre en çok kaçırılan önce)
  const aralikAnahtari = 'aralik|' + s.eser.id + '|' + s.parti
  let ilkMidi = -1
  let zor: Array<[number, number, number]> = []
  try {
    ilkMidi = ilkNotaHedefi(s.eser.nota, s.parti, s.ilk)
    zor = JSON.parse(zorAraliklarJson(s.eser.nota, s.parti, await db.oku<string>(aralikAnahtari, ''))) as Array<[number, number, number]>
  } catch { ilkMidi = -1; zor = [] }
  ekran('eser', `
    <div class="ust"><button class="geri" id="geri" aria-label="${E.geri}">${GERI_SIMGESI}</button></div>
    <h1 class="sayfa">${esc(o.baslik)}</h1>
    <p class="alt">${esc([o.besteci, E.olcuSayisi(o.olcuSayisi ?? o.olculer.length), o.tempo > 0 && !o.kayittan ? E.vurusDk(Math.round(o.tempo)) : null, sureMetni(o.sure)].filter(Boolean).join(', '))}</p>
    ${calisilanBu ? `<section class="kontrol-kart" id="eser-bolum" aria-label="${esc(M.kontrol.bolumYeniden)}">
      <p class="alt" id="eser-bolum-metni">${esc(M.kontrol.bolumBanner(calisilanBu.partiAdi, M.kontrol.calisAralik(calisilanBu.ilk, calisilanBu.son)))}</p>
      <p class="kontrol-alt-dugmeler"><button type="button" class="dugme ikincil" id="eser-bolum-yeniden">${M.kontrol.bolumYeniden}</button>
        <button type="button" class="dugme yalin" id="eser-bolum-kapat">${M.kontrol.bolumKapat}</button></p>
    </section>` : ''}
    ${form.var ? `<section class="form" aria-labelledby="form-baslik">
      <h2 class="ara" id="form-baslik">${F.baslik}</h2>
      <div class="bolum">
        <p id="form-metni">${esc(form.metin)}</p>
        ${form.kullanici ? `<p class="alt">${F.senDuzelttin}</p>` : ''}
        <p class="alan">${F.calmaSirasi}</p>
        <p id="form-yolu">${esc(form.yol)}</p>
        <p class="alt">${F.aciklama}</p>
      </div>
    </section>` : ''}
    <h2 class="ara" id="pbaslik">${E.partin}</h2>
    <div class="ses-secici" role="radiogroup" aria-labelledby="pbaslik" aria-describedby="pbilgi">
      ${o.partiler.filter((p) => !p.eslik).map((p) => `<button class="ses-sec" role="radio" aria-checked="${p.id === seciliParti}" tabindex="${p.id === seciliParti ? 0 : -1}" data-ses="${esc(p.id)}"><span class="tik" aria-hidden="true"></span>${esc(p.ad)}</button>`).join('')}
    </div>
    ${(() => {
      // Görev 6 D2: parti kartları kompakt seçiciye döndü; seçili partinin aralığı ve en iyi sonucu tek satırda
      const p = o.partiler.find((x) => x.id === s.parti)
      const r = rekor[s.eser.id + '|' + s.parti]
      return p ? `<p class="alt" id="pbilgi">${esc(E.partiAltSatiri(p.aralik, p.notaSayisi))}${r !== undefined ? `, ${E.enIyi} <span style="color:${renk(r)}">%${Math.round(r * 100)}</span>` : ''}</p>` : ''
    })()}
    <p><button type="button" class="dugme ikincil" id="eser-kontrol">${M.kontrol.eserKontrol}</button></p>
    ${ilkMidi >= 0 ? `<p class="kontrol-alt-dugmeler"><button type="button" class="dugme ikincil" id="ilk-ses-bul">${M.ilkNota.dugme}</button>
      ${zor.length ? `<button type="button" class="dugme ikincil" id="zor-sicrama">${esc(M.ilkNota.zorDugme(zor.length))}</button>` : ''}</p>` : ''}
    ${akorOlcu > 0 ? `<p><button type="button" class="dugme yalin" id="akor-dinle">${esc(E.akordaNota(o.olculer[akorOlcu - 1] ?? String(akorOlcu)))}</button></p>` : ''}
    <h2 class="ara">${E.calisma}</h2>
    <div class="bolum">
      <label class="alan" for="tempo">${E.tempo} <span class="deger">${tempoYazisi(s)}</span></label>
      <input id="tempo" type="range" min="40" max="130" step="5" value="${ayarlar.tempo}">
      ${o.kayittan ? `<p class="alt">${E.kayittanNot}</p>` : `<button class="dugme yalin" id="dokun-tempo">${E.dokunTempo}</button>`}
      ${o.olculer.length > 1 ? `
      <p class="alan" id="olculer-etiket">${E.olculer} <span class="deger">${tumu ? E.olculerHepsi(esc(o.olculer[0]), esc(o.olculer[o.olculer.length - 1])) : E.olculerAralik(esc(o.olculer[s.ilk - 1]), esc(o.olculer[s.son - 1]))}</span></p>
      <div class="iki" role="group" aria-labelledby="olculer-etiket">
        <select id="ilk" aria-label="${E.ilkOlcu}">${o.olculer.map((l, i) => `<option value="${i + 1}" ${i + 1 === s.ilk ? 'selected' : ''}>${esc(l)}</option>`).join('')}</select>
        <span aria-hidden="true" style="flex:0">–</span>
        <select id="son" aria-label="${E.sonOlcu}">${o.olculer.map((l, i) => `<option value="${i + 1}" ${i + 1 === s.son ? 'selected' : ''}>${esc(l)}</option>`).join('')}</select>
      </div>` : ''}
      <p class="alan" id="titizlik-etiket">${E.titizlik}</p>
      <div class="secim" role="group" aria-labelledby="titizlik-etiket">
        ${E.toleranslar.map(([c, ad]) => `<button data-tol="${c}" aria-pressed="${ayarlar.tolerans === c}">${E.tolerans(ad, c)}</button>`).join('')}
      </div>
    </div>
    <h2 class="ara">${E.ses}</h2>
    <div class="bolum">
      <label class="alan" for="kendi">${E.kendiPartin} <span class="deger">${duzey(ayarlar.kendi)}</span></label>
      <input id="kendi" type="range" min="0" max="1" step="0.05" value="${ayarlar.kendi}">
      <label class="alan" for="diger">${E.digerPartiler} <span class="deger">${duzey(ayarlar.diger)}</span></label>
      <input id="diger" type="range" min="0" max="1" step="0.05" value="${ayarlar.diger}">
      ${o.partiler.some((p) => p.eslik) ? `<label class="alan" for="piyano">${E.piyano} <span class="deger">${duzey(ayarlar.piyano)}</span></label>
      <input id="piyano" type="range" min="0" max="1" step="0.05" value="${ayarlar.piyano}">` : ''}
      ${sesVar ? `<label class="alan" for="eslik">${E.calismaSesi} <span class="deger">${duzey(ayarlar.eslik)}${ayarlar.tempo !== 100 ? E.calismaSesiHiz(ayarlar.tempo) : ''}</span></label>
      <input id="eslik" type="range" min="0" max="1" step="0.05" value="${ayarlar.eslik}">` : ''}
      ${!o.kayittan ? anahtar('metronom', E.metronom, ayarlar.metronom) : ''}
      ${anahtar('oktav', E.oktav, ayarlar.oktavAffet)}
      ${HOPARLOR_DENEYSEL ? `${anahtar('kulaklik', E.kulaklik, ayarlar.kulaklik)}
      <p class="alt">${E.kulaklikNot}</p>` : `<p class="alt">${E.kulaklikIpucu}</p>`}
      <details><summary>${E.gecikmeAyari}</summary>
        <label class="alan" for="gecikme">${E.gecikme} <span class="deger">${E.ms(ayarlar.gecikmeMs)}</span></label>
        <input id="gecikme" type="range" min="0" max="400" step="10" value="${ayarlar.gecikmeMs}">
        <p class="alt">${E.gecikmeOlcNot}</p>
        <button class="dugme ikincil" id="gecikme-olc">${E.gecikmeOlc}</button>
        <p class="alt">${E.gecikmeElleNot}</p>
      </details>
    </div>
    <p><button class="dugme yalin" id="sil" style="color:var(--uzak);padding:0">${E.sil}</button></p>
    <div class="alt-cubuk"><div class="ic">
      <button class="dugme ikincil" id="dinle">${E.dinle}</button>
      <button class="dugme birincil" id="soyle">${E.soyle}</button>
    </div></div>
  `)
  on('#geri', 'click', () => { akorDurdur(); secim = null; void kitaplik() })
  // v5 F5: eser sayfasından Kontrol (eser ve parti seçili gelir, sorulmaz; kayıt seçimi ve kayıt kullanıcının elinde, R-4)
  const partiAdi = (id: string) => o.partiler.find((x) => x.id === id)?.ad ?? id
  on('#eser-kontrol', 'click', () => {
    const b = calisilanBu && calisilanBu.parti === s.parti ? [calisilanBu.ilk, calisilanBu.son] as [number, number] : null
    void kontrolHedefle({ eserId: s.eser.id, parti: s.parti, partiAdi: partiAdi(s.parti), bolum: b })
  })
  on('#eser-bolum-yeniden', 'click', () => {
    const c = calisilanBu!
    calisilan = null
    void kontrolHedefle({ eserId: c.eserId, parti: c.parti, partiAdi: c.partiAdi, bolum: [c.ilk, c.son] })
  })
  on('#eser-bolum-kapat', 'click', () => { calisilan = null; void eserEkrani() })
  on('#ilk-ses-bul', 'click', async () => {
    if (!(await onayli())) return
    akorDurdur()
    ilkNotaPenceresi([ilkNotaAdimi(ilkMidi)], ayarlar.tolerans, ayarlar.oktavAffet)
  })
  on('#zor-sicrama', 'click', async () => {
    if (!(await onayli())) return
    akorDurdur()
    const etiket = (sira: number) => o.olculer[sira - 1] ?? String(sira)
    ilkNotaPenceresi(zorAralikAdimlari(zor, etiket), ayarlar.tolerans, ayarlar.oktavAffet, (i, buldun) => {
      const [a, b] = zor[i]
      void db.oku<string>(aralikAnahtari, '').then((g) => db.yaz(aralikAnahtari, aralikGecmisiEkle(g, a, b, buldun)))
    })
  })
  on('#akor-dinle', 'click', (ev) => {
    const d = ev.currentTarget as HTMLButtonElement
    const etiket = () => { d.textContent = E.akordaNota(o.olculer[akorOlcu - 1] ?? String(akorOlcu)) }
    if (akorCalan) { akorDurdur(); etiket(); return }
    const hiz = 44100
    if (sesCal(akordaNotaSesi(s.eser.nota, s.parti, akorOlcu, hiz), hiz, etiket)) d.textContent = E.akorDurdur
  })
  on('#sil', 'click', async () => {
    if (!confirm(E.silOnay(o.baslik))) return
    await eserSilGeriAlinir(s.eser)
  })
  const partiSec = (id: string) => { s.parti = id; void db.yaz('son-parti|' + s.eser.id, s.parti); void eserEkrani() }
  const partiDugmeleri = [...app().querySelectorAll<HTMLButtonElement>('.ses-sec')]
  partiDugmeleri.forEach((b, i) => {
    b.addEventListener('click', () => partiSec(b.dataset.ses!))
    // Radyo grubu: oklarla parti değişir (WAI-ARIA radio group); grup tek Tab durağıdır
    b.addEventListener('keydown', (e) => {
      const yon = e.key === 'ArrowDown' || e.key === 'ArrowRight' ? 1 : e.key === 'ArrowUp' || e.key === 'ArrowLeft' ? -1 : 0
      if (!yon) return
      e.preventDefault()
      const sonraki = partiDugmeleri[(i + yon + partiDugmeleri.length) % partiDugmeleri.length]
      sonraki.focus(); partiSec(sonraki.dataset.ses!)
    })
  })
  const aralik = (id: string, fn: (v: number) => void) => on(id, 'change', (e) => { fn(Number((e.target as HTMLInputElement).value)); ayarKaydet(); void eserEkrani() })
  aralik('#tempo', (v) => { ayarlar.tempo = v })
  const dt = new DokunTempo()
  on('#dokun-tempo', 'click', (e) => {
    const bpm = dt.dokun(performance.now() / 1000)
    const b = e.currentTarget as HTMLButtonElement
    if (isNaN(bpm)) { b.textContent = E.dokunDevam(dt.sayi); return }
    if (o.tempo > 0) ayarlar.tempo = Math.min(130, Math.max(40, Math.round(bpm / o.tempo * 20) * 5))
    b.textContent = E.dokunSonuc(Math.round(bpm), ayarlar.tempo)
    ayarKaydet()
    const r = document.querySelector<HTMLInputElement>('#tempo'); if (r) r.value = String(ayarlar.tempo)
  })
  aralik('#kendi', (v) => { ayarlar.kendi = v })
  aralik('#diger', (v) => { ayarlar.diger = v })
  aralik('#piyano', (v) => { ayarlar.piyano = v })
  aralik('#eslik', (v) => { ayarlar.eslik = v })
  aralik('#gecikme', (v) => { ayarlar.gecikmeMs = v })
  on('#gecikme-olc', 'click', async () => {
    if (!(await onayli())) return
    const d = $<HTMLButtonElement>('#gecikme-olc'); d.disabled = true; d.textContent = E.dinliyor
    try {
      const ms = await gecikmeOlc()
      if (ms < 0) bildir(E.gecikmeOlculemedi)
      else {
        ayarlar.gecikmeMs = Math.round(ms / 10) * 10; ayarKaydet()
        bildir(E.gecikmeOlculdu(ms)); return eserEkrani()
      }
    } catch (e) { bildir(e instanceof MikrofonIzniYok ? E.gecikmeIzin : (e as Error).message) }
    d.disabled = false; d.textContent = E.gecikmeOlc
  })
  on('#ilk', 'change', (e) => { s.ilk = Number((e.target as HTMLSelectElement).value); if (s.son < s.ilk) s.son = s.ilk; void eserEkrani() })
  on('#son', 'change', (e) => { s.son = Number((e.target as HTMLSelectElement).value); if (s.ilk > s.son) s.ilk = s.son; void eserEkrani() })
  app().querySelectorAll<HTMLButtonElement>('[data-tol]').forEach((b) => b.addEventListener('click', () => { ayarlar.tolerans = Number(b.dataset.tol); ayarKaydet(); void eserEkrani() }))
  const anahtarBagla = (id: string, fn: (v: boolean) => void) => on('#' + id, 'change', (e) => { fn((e.target as HTMLInputElement).checked); ayarKaydet() })
  anahtarBagla('metronom', (v) => { ayarlar.metronom = v })
  anahtarBagla('oktav', (v) => { ayarlar.oktavAffet = v })
  anahtarBagla('kulaklik', (v) => { ayarlar.kulaklik = v })
  on('#dinle', 'click', () => void calis(true))
  on('#soyle', 'click', () => void soyle())
}

/**
 * Söyle (K-024). Tarayıcı kulaklığı güvenilir algılayamadığı için her seferinde sorulur: Kulaklık tak (takınca
 * Başla) ya da Eşliksiz söyle (başlangıç notası, sonra sessizlik ve ekranda vuruş). Hoparlör seçeneği yoktur.
 */
async function soyle() {
  if (!(await onayli())) return // KVKK onayı soru penceresinden önce (GOREV-4 §0.1)
  if (HOPARLOR_DENEYSEL) return calis(false, ayarlar.kulaklik ? 'kulaklik' : 'hoparlor')
  const S = M.soyleSoru
  let akor = await db.oku('esliksiz-akor', false)
  const d = document.createElement('dialog')
  d.id = 'soyle-soru'
  d.setAttribute('aria-labelledby', 'soru-baslik')
  d.setAttribute('aria-describedby', 'soru-metni')
  d.innerHTML = `<h2 id="soru-baslik">${S.baslik}</h2><p id="soru-metni">${S.metin}</p>
    <div id="soru-secim">${anahtar('akor', S.akor, akor)}
      <p class="iki"><button class="dugme ikincil" id="kulaklik-tak">${S.kulaklikTak}</button><button class="dugme birincil" id="esliksiz-soyle">${S.esliksiz}</button></p>
    </div>
    <form method="dialog"><button class="dugme yalin tam" id="soru-vazgec">${S.vazgec}</button></form>`
  document.body.appendChild(d)
  d.addEventListener('close', () => d.remove())
  d.showModal()
  const bul = <T extends HTMLElement>(sel: string) => d.querySelector<T>(sel)!
  bul<HTMLInputElement>('#akor').addEventListener('change', (e) => { akor = (e.target as HTMLInputElement).checked; void db.yaz('esliksiz-akor', akor) })
  bul('#esliksiz-soyle').addEventListener('click', () => { d.close(); void calis(false, 'esliksiz', akor) })
  bul('#kulaklik-tak').addEventListener('click', () => {
    bul('#soru-metni').textContent = S.bekle
    bul('#soru-secim').innerHTML = `<p><button class="dugme birincil tam" id="soru-basla">${S.basla}</button></p>`
    const b = bul<HTMLButtonElement>('#soru-basla')
    b.addEventListener('click', () => { d.close(); void calis(false, 'kulaklik') })
    b.focus()
  })
}

function duzey(g: number) { return g <= 0.01 ? M.genel.kapali : M.eser.duzey(g) }
function anahtar(id: string, ad: string, acik: boolean) {
  return `<label class="anahtar" for="${id}"><span>${ad}</span><input type="checkbox" role="switch" id="${id}" ${acik ? 'checked' : ''}></label>`
}

// ------------------------------------------------------------------ çalışma

interface Canli { t: number; midi: number; derece: number; kopuk: boolean }

/** Kaydı perdesi korunarak yavaşlatır; eser ve tempo başına bir kez hesaplanır. */
const esnetmeOnbellegi = new Map<string, AudioBuffer>()
async function esnetilmis(id: string, kayit: AudioBuffer, tempo: number): Promise<AudioBuffer> {
  const anahtar = `${id}|${tempo}`
  const var_ = esnetmeOnbellegi.get(anahtar)
  if (var_) return var_
  bildir(M.calisma.esnetiliyor(tempo))
  await new Promise((r) => setTimeout(r, 30))
  const c = await sesHazirla()
  // Önce 22,05 kHz tek kanala indir: esnetme 2–4 kat hızlanır, çalışma için ses kalitesi yeterli
  const HIZ = 22050
  const oac = new OfflineAudioContext(1, Math.ceil(kayit.duration * HIZ), HIZ)
  const kaynak = oac.createBufferSource(); kaynak.buffer = kayit; kaynak.connect(oac.destination); kaynak.start()
  const indirgenmis = await oac.startRendering()
  const veri = esnet(indirgenmis.getChannelData(0), HIZ, tempo / 100)
  const b = c.createBuffer(1, veri.length, HIZ)
  b.copyToChannel(veri as Float32Array<ArrayBuffer>, 0)
  esnetmeOnbellegi.clear()
  esnetmeOnbellegi.set(anahtar, b)
  return b
}

/**
 * EK2 E4: Dinle'nin kilit ekranı denetimleri. Duraklat/oynat ses bağlamını durdurur/sürdürür; bir ölçü geri/ileri
 * Dinle'yi o ölçüden yeniden başlatır (aralığın sonu korunur). [bitirAl] oturumu bitmiş sayar (true: alındı).
 */
function dinleDenetimleri(s: Secim, partiAdi: string, o: Oturum, c: AudioContext, olculer: Array<[number, number, string, boolean?]>,
  duraklatildi: (d: boolean) => void, bitirAl: () => boolean, durdur: () => void): () => void {
  let durdu = false
  const birak = medyaOturumuKur(s.eser.baslik, partiAdi, {
    // Duraklatma bayrağı resume() bitene kadar kalkmaz: suspend()'in statechange olayı geç işlenirse (yavaş makine,
    // hızlı duraklat-oynat) ses bağlamı hâlâ 'suspended' görünür; bayrak erken inerse kesinti izleyicisi bunu arama
    // sanıp Dinle'yi bitirirdi. Bu arada yeniden duraklatıldıysa bayrak inmez.
    oynat: () => { durdu = false; void c.resume().catch(() => { /* bağlam kapanmış */ }).finally(() => { if (!durdu) duraklatildi(false) }) },
    duraklat: () => { durdu = true; duraklatildi(true); void c.suspend() },
    olcuAtla: (fark) => {
      if (!bitirAl()) return
      const t = o.eserZamani()
      const simdiki = Math.max(s.ilk, olculer.findIndex(([b, e]) => t >= b && t < e) + 1)
      const ilk = Math.min(Math.max(1, simdiki + fark), s.ozet.olculer.length)
      kapat()
      o.durdur(); oturum = null
      secim = { ...s, ilk, son: Math.max(ilk, s.son) }
      void calis(true)
    },
    durdur,
  })
  function kapat() { birak(); if (durdu) { durdu = false; duraklatildi(false); void c.resume() } }
  return kapat
}

async function calis(dinle: boolean, yol: SoyleYolu = 'kulaklik', akor = false) {
  if (!(await onayli())) return
  const s = secim!
  void sonCalismaYaz(s.eser.id).catch(() => { /* depolama kapalı: sıralama eklenme zamanına göre kalır */ })
  // Hazırlık (kayıt çözme, esnetme) birkaç saniye sürebilir: düğmeler kilitlenir, basılan "Hazırlanıyor…" der.
  // Böylece ikinci dokunuş ikinci bir oturum başlatmaz.
  const dugmeler = [...app().querySelectorAll<HTMLButtonElement>('#dinle, #soyle, #tekrar')]
  const basilan = app().querySelector<HTMLButtonElement>(dinle ? '#dinle' : '#soyle, #tekrar')
  const eskiAd = basilan?.textContent ?? ''
  dugmeler.forEach((d) => { d.disabled = true })
  if (basilan) { basilan.textContent = M.genel.hazirlaniyor; basilan.setAttribute('aria-busy', 'true') }
  const geriAl = () => { dugmeler.forEach((d) => { d.disabled = false }); if (basilan) { basilan.textContent = eskiAd; basilan.removeAttribute('aria-busy') } }
  // Ses bağlamı dokunuşun içinde başlatılmalı (iOS)
  try { await sesHazirla() } catch { geriAl(); bildir(M.calisma.sesBaslamadi); return }
  const calisma = new Calisma(s.eser.nota, s.parti, ayarlar.tempo, s.ilk, s.son, ayarlar.tolerans, ayarlar.oktavAffet)
  const x2Girdi: X2Girdi = { notaJson: s.eser.nota, lineId: s.parti, tempoYuzde: ayarlar.tempo } // EK3 X2 worker'ı aynı notayı kurar
  const hoparlor = !dinle && yol === 'hoparlor'
  // K-024: eşliksiz söylerken yalnız başlangıç notası çalar; çalışma sesi ve parti kayıtları açılmaz
  const esliksiz = !dinle && yol === 'esliksiz'
  let eslik: AudioBuffer | null = null
  if (s.eser.ses && ayarlar.eslik > 0 && !hoparlor && !esliksiz) {
    try {
      eslik = await sesCoz(s.eser.ses.veri)
      if (ayarlar.tempo !== 100) eslik = await esnetilmis(s.eser.id, eslik, ayarlar.tempo)
    } catch { bildir(M.calisma.eslikAcilamadi) }
  }
  // Ek görev 3 §4: ayrı parti kayıtları. Dinlerken ve kulaklıkla söylerken kendi partin de kendi kaydından çalar;
  // hoparlörle söylerken kendi kaydın çalmaz, öbür partiler gerçek kayıtlarından çalar.
  const partiKayitlari: Array<{ parti: string; buf: AudioBuffer; duzey: number; kayma: number }> = []
  for (const p of esliksiz ? [] : s.eser.partiSesleri ?? []) {
    if (hoparlor && p.parti === s.parti) continue
    try {
      let buf = await sesCoz(p.veri)
      if (ayarlar.tempo !== 100) buf = await esnetilmis(`${s.eser.id}#${p.parti}`, buf, ayarlar.tempo)
      const kendisi = p.parti === s.parti
      const duzey = kendisi ? (dinle ? Math.max(ayarlar.kendi, 0.6) : ayarlar.kendi) : (hoparlor ? ayarlar.diger * 0.6 : ayarlar.diger)
      partiKayitlari.push({ parti: p.parti, buf, duzey, kayma: p.kayma * 100 / ayarlar.tempo })
    } catch { /* bu kayıt açılamazsa o parti sentezle çalar */ }
  }
  const canli: Canli[] = []
  let puanYok = false
  let puanNedeni = ''
  // GOREV-5 T4: hedefe göre sapma (çekirdek Gosterge.sapma, Android ile aynı)
  let sonSapma: CanliSapma | null = null
  const notalar = calisma.notalar()
  const sozler = calisma.sozler() // V19: notanın altında hecesi (Android çalışma ekranı gibi)
  // G5 T10: legato bağları [ilk orta, midi, sonraki orta, midi]
  const baglar = calisma.baglar()
  const olculer = JSON.parse(calisma.olculer()) as Array<[number, number, string, boolean?]>
  // GOREV-3-EK §2.1: kayda tam oturmayan ölçüler (1 tabanlı sıra); notaları gri, puana katılmaz
  const guvensiz = new Set(olculer.flatMap((o, i) => (o[3] === false ? [i + 1] : [])))
  const griEtiketler = olculer.filter((o) => o[3] === false && o[1] > calisma.baslangic + 1e-6 && o[0] < calisma.bitis - 1e-6).map((o) => o[2]).join(',')
  hataIcinSakla(null)
  const yeni = new Oturum({
    calisma, dinle,
    kendi: dinle ? Math.max(ayarlar.kendi, 0.6) : hoparlor ? 0 : ayarlar.kendi,
    diger: hoparlor ? ayarlar.diger * 0.6 : ayarlar.diger,
    metronom: ayarlar.metronom && !s.ozet.kayittan && !eslik && !partiKayitlari.length,
    piyano: ayarlar.piyano,
    eslik, eslikDuzeyi: ayarlar.eslik, eslikKayma: (s.eser.ses?.kayma ?? 0) * 100 / ayarlar.tempo,
    partiKayitlari,
    gecikmeSn: ayarlar.gecikmeMs / 1000,
    hoparlor,
    esliksiz: esliksiz ? { akor } : undefined,
    // EK3 X0 (hata paketi) ve EK3 X2 (Söyle sonrası kayıttan ölçüm; yalnız hedefli söylemede, hoparlör yolu eski akış)
    kayitTut: !dinle && (gelistiriciAcik() || (x2KayitGerekir && !hoparlor)),
    hoparlorDurumu: (durum, yok) => {
      puanYok = yok
      if (yok) puanNedeni = durum === M.calisma.sesYoluDegisti ? `${durum}.` : ''
      const el = document.getElementById('durum')
      if (el) el.textContent = hoparlor ? M.calisma.hoparlorDurum(durum.replace(/\.$/, '')) : durum
    },
    olcum: (t, midi, guv = true) => {
      const d = calisma.ornekEkleG(t, midi, guv)
      // K-090: gösterge zamanı (oturum içi gecikme kestirimi düşülmüş; puan ham ölçümle)
      const te = calisma.sonZaman
      calisma.notaIsabetiEkle(te, midi, guv, d) // porte nota başı rengi için sayaç (Android ile aynı CanliNotaSayaci; ses yokken sayılmaz; gösterim)
      // Görev 7 §5.2: çizgi gösterim için yumuşatılmış perdeyle (puan ham ölçümle); kopuk noktaya çizgi çekilmez
      const geri = canli.length > 0 && te < canli[canli.length - 1].t // kestirim değişince geri sıçrama: çizgi çekilmez
      canli.push({ t: te, midi: calisma.cizgiMidi, derece: d, kopuk: calisma.cizgiKopuk || geri })
      if (canli.length > 4000) canli.splice(0, 1000)
      sonSapma = JSON.parse(calisma.canliSapma()) as CanliSapma | null
    },
  })
  oturum?.durdur()
  oturum = yeni
  const partiAdi = s.ozet.partiler.find((p) => p.id === s.parti)?.ad ?? ''
  // Görev 7 §5.1: porte (varsayılan) ya da piyano rulosu; seçim hatırlanır
  let gorunum: Gorunum = await gorunumOku()
  const digerleriModu = await digerleriOku()
  const C0 = M.calisma
  let porte: Porte | null = null
  const porteYik = () => { porte?.yik(); porte = null; window.__nuPorte = undefined }
  ekran('calisma', `
    <div class="ust"><button class="geri" id="geri" aria-label="${M.calisma.geri}">${GERI_SIMGESI}</button>
      <div class="bosluk"><h1 class="ust-baslik">${esc(partiAdi)}</h1><div class="alt">${dinle ? M.calisma.dinliyorsun : M.calisma.soyluyorsun}${M.calisma.tempo(tempoYazisi(s))}</div></div>
      <div class="alt" id="olcu" aria-live="off"></div>
      <button class="geri" id="renk-yardim" aria-label="${M.renkler.baslik}" aria-controls="renk-aciklamasi" aria-expanded="false">?</button></div>
    <section class="renk-aciklamasi" id="renk-aciklamasi" hidden aria-labelledby="renk-baslik">
      <h2 class="ara" id="renk-baslik">${M.renkler.baslik}</h2>
      <ul class="renk-listesi">${([['dogru', M.renkler.yesil], ['yakin', M.renkler.sari], ['uzak', M.renkler.kirmizi], ['soluk', M.renkler.gri]] as const)
        .map(([r, m]) => `<li><span class="renk-nokta" style="background:var(--${r})" aria-hidden="true"></span>${m}</li>`).join('')}</ul>
      <p class="alt">${M.renkler.cubuk}</p>
      <div style="text-align:right"><button class="dugme ikincil" id="renk-anladim">${M.renkler.anladim}</button></div>
    </section>
    <div class="geri-sayim" id="sayim" aria-live="assertive"></div>
    ${esliksiz ? `<div id="vurus" role="img" aria-label="${M.calisma.vurusGostergesi}" style="display:flex;align-items:center;justify-content:center;gap:16px;min-height:48px">
      <span id="vurus-noktalar" aria-hidden="true" style="display:flex;align-items:center;gap:16px"></span><span class="alt" id="vurus-metni" aria-hidden="true"></span></div>` : ''}
    <div class="gorunum-satiri">
      <div class="secim" role="group" aria-label="${C0.gorunum}">
        <button id="gorunum-porte" aria-pressed="${gorunum === 'porte'}">${C0.gorunumPorte}</button>
        <button id="gorunum-rulo" aria-pressed="${gorunum === 'rulo'}">${C0.gorunumRulo}</button>
      </div>
      <label class="digerleri" id="digerleri-satiri" ${gorunum === 'porte' ? '' : 'hidden'}><input type="checkbox" id="digerleri-gizle" ${digerleriModu === 'gizli' ? 'checked' : ''}> ${C0.digerleriniGizle}</label>
    </div>
    <div class="porte" id="porte" role="img" aria-label="${esc(C0.porteGorunumu(partiAdi))}" tabindex="0" ${gorunum === 'porte' ? '' : 'hidden'}></div>
    <canvas class="serit" id="serit" role="img" aria-label="${M.calisma.porte}" data-gri="${esc(griEtiketler)}" ${gorunum === 'rulo' ? '' : 'hidden'}></canvas>
    <div class="gosterge"><span class="alt" id="durum">${dinle ? M.calisma.kendiOnde : hoparlor ? M.calisma.hoparlorAyar : esliksiz ? M.calisma.esliksizDurum : ''}</span><span class="cent" id="cent" aria-live="off"></span></div>
    <div class="alt" id="oturmadi" aria-live="polite"></div>
    ${x2KayitGerekir && !dinle && !hoparlor ? '<div class="x2-bekle" id="x2-bekle" role="status" aria-live="polite"></div>' : ''}
    <div class="ilerleme"><div id="ilerleme"></div></div>
    <div class="alt-cubuk"><div class="ic"><button class="dugme ${dinle ? 'ikincil' : 'birincil'}" id="bitir">${dinle ? M.calisma.durdur : M.calisma.bitir}</button></div></div>
  `)
  let medyaBirak = () => {} // EK2 E4: kilit ekranı denetimleri (yalnız Dinle)
  on('#geri', 'click', () => { porteYik(); medyaBirak(); yeni.durdur(); oturum = null; void eserEkrani() })
  on('#bitir', 'click', () => bitir(true))
  // Görev 7 §5.3: renk açıklaması ilk Söyle'de bir kez, sonra "?" ile (Android ile aynı)
  const renkKart = $('#renk-aciklamasi'), renkDugme = $('#renk-yardim')
  const renkGoster = (acik: boolean) => { renkKart.hidden = !acik; renkDugme.setAttribute('aria-expanded', String(acik)) }
  renkDugme.addEventListener('click', () => { if (renkKart.hidden) renkGoster(true); else { renkGoster(false); void db.yaz('renk-aciklamasi', true) } })
  $('#renk-anladim').addEventListener('click', () => { renkGoster(false); void db.yaz('renk-aciklamasi', true); renkDugme.focus() })
  if (!dinle && !(await db.oku('renk-aciklamasi', false))) renkGoster(true)
  try {
    await yeni.baslat()
  } catch (e) {
    yeni.durdur(); oturum = null
    const ad = (e as Error).name
    bildir(ad === 'NotAllowedError' ? M.calisma.mikIzinYok
      : ad === 'NotFoundError' ? M.calisma.mikYok
      : (e as Error).message || M.calisma.baslatilamadi)
    return eserEkrani()
  }
  // GOREV-6 D5: kulaklık çıkması, arama ya da başka uygulamanın sesi, uygulamadan çıkma: çalışma durur, ne olduğu yazar
  // EK2 E4: Dinle kilit ekranında ve başka uygulamadayken sürer (gizlenme kesinti değil); Söyle eskisi gibi durur
  const sesBaglami = await sesHazirla()
  let medyaDuraklatildi = false
  const kesintiBirak = kesintiIzle(sesBaglami, { kulaklikIzlensin: dinle || yol === 'kulaklik', gizlenmeIzlensin: !dinle, duraklatildi: () => medyaDuraklatildi }, (n) => {
    if (bitirildi || oturum !== yeni) return
    bitirildi = true
    porteYik()
    medyaBirak()
    yeni.durdur(); oturum = null
    bildir(n === 'kulaklik' ? M.kesinti.kulaklik : n === 'arama' ? M.kesinti.arama : M.kesinti.gizlendi)
    void eserEkrani()
  })
  if (dinle) medyaBirak = dinleDenetimleri(s, partiAdi, yeni, sesBaglami, olculer, (d) => { medyaDuraklatildi = d }, () => {
    if (bitirildi) return false
    bitirildi = true; kesintiBirak(); return true
  }, () => bitir(true))
  else if (iosNotuGosterilsinMi()) bildir(M.arkaPlan.iosEkranAcik) // iOS: tarayıcıda arka planda mikrofon yok
  ;(window as unknown as { __nuTestBasladi?: (b: unknown) => void }).__nuTestBasladi?.({
    t0: yeni.baslangicZamani, kayma: calisma.oynatmaKaymasi, notalar: Array.from(notalar), dinle,
    esliksizSessizlik: esliksiz ? calisma.esliksizSessizlik : null,
  })

  // Eşliksiz söylerken tempo ekranda (K-024): ölçüdeki her vuruş bir nokta, gelen vuruş yanıp söner. Hareket azaltma
  // tercihinde yanıp sönme yok: o anki vuruş sabit dolu, yanında "Vuruş 2 / 4" yazar.
  const vuruslar = esliksiz ? calisma.vuruslar() : null
  const hareketAz = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false
  let vurusSirasi = 0, vurusSayisi = 0
  const vurusCiz = (now: number) => {
    if (!vuruslar) return
    const n = vuruslar.length / 4
    while (vurusSirasi < n && vuruslar[vurusSirasi * 4] <= now) vurusSirasi++
    const k = vurusSirasi - 1
    if (k < 0) return
    const sira = vuruslar[k * 4 + 1], sayi = vuruslar[k * 4 + 2]
    const kap = document.getElementById('vurus-noktalar')
    if (!kap) return
    if (sayi !== vurusSayisi) {
      vurusSayisi = sayi
      kap.innerHTML = Array.from({ length: sayi }, (_, i) => `<span class="vurus-nokta" style="display:block;border-radius:50%;width:${i === 0 ? 24 : 16}px;height:${i === 0 ? 24 : 16}px;background:var(--cizgi)"></span>`).join('')
    }
    const gecen = now - vuruslar[k * 4]
    kap.querySelectorAll<HTMLElement>('.vurus-nokta').forEach((el, i) => {
      const simdi = i + 1 === sira
      el.style.background = simdi ? 'var(--vurgu)' : 'var(--cizgi)'
      el.style.opacity = simdi && !hareketAz ? String(Math.max(0.25, 1 - gecen / 0.3)) : '1'
      el.dataset.simdi = simdi ? '1' : ''
    })
    if (hareketAz) { const m = $('#vurus-metni'); const t = M.calisma.vurus(sira, sayi); if (m.textContent !== t) m.textContent = t }
  }

  const canvas = $<HTMLCanvasElement>('#serit')
  const g = canvas.getContext('2d')!
  // Görev 7 §5.2: dikey ölçek partinin aralığı ±2 yarım ses (Android ile aynı çekirdek hesabı)
  const [lo, hi] = Array.from(calisma.ruloAraligi())
  let bitirildi = false
  const css = getComputedStyle(document.documentElement)
  const R = (ad: string) => css.getPropertyValue('--' + ad).trim()
  const renkler = { porte: R('porte'), cizgi: R('cizgi'), hedef: R('hedef'), vurgu: R('vurgu'), metin: R('metin'), soluk: R('soluk'), dogru: R('dogru'), yakin: R('yakin'), uzak: R('uzak') }

  // ---- Görev 7 §5.1: porte görünümü (OSMD, ölçü dilimleriyle; sürücü Android ile ortak)
  const porteKap = $<HTMLElement>('#porte')
  let porteKuruluyor = false
  const porteRenkleri: Array<string | null> = []
  let renkZamani = 0
  const porteBaslat = async () => {
    if (porte || porteKuruluyor) return
    porteKuruluyor = true
    try {
      const P = await porteYukle()
      if (bitirildi || oturum !== yeni) return
      const ayar = JSON.parse(calisma.porteAyari(DILIM_BOYU)) as { dilimler: number[][] }
      porte = new P(porteKap, ayar, {
        xml: (i) => calisma.porteDilimi(ayar.dilimler[i][0], ayar.dilimler[i][1]),
        renkler: { metin: renkler.metin, vurgu: renkler.vurgu, zemin: R('yuzey'), bant: 'color-mix(in srgb, var(--vurgu) 10%, transparent)' },
        digerleri: ($<HTMLInputElement>('#digerleri-gizle').checked ? 'gizli' : 'soluk'),
        baslangicOlcu: s.ilk,
      })
      window.__nuPorte = porte
      porteRenkleri.length = 0
    } catch {
      // Kütüphane yüklenemedi (ör. eski tarayıcı): rulo gösterilir, tercih değişmez
      gorunumUygula('rulo')
    } finally { porteKuruluyor = false }
  }
  /** Porte imleci ve nota başı renkleri. Renk mevcut canlı veriden (Android'deki rulo ile aynı kural); porte yalnız gösterir. */
  const porteGuncelle = (now: number) => {
    if (!porte) return
    porte.zaman(now)
    if (performance.now() - renkZamani < 100) return
    renkZamani = performance.now()
    const isabet = dinle ? null : calisma.notaIsabetleri()
    for (let k = 0; k * 4 < notalar.length; k++) {
      const st = notalar[k * 4], du = notalar[k * 4 + 1]
      const gri = guvensiz.has(notalar[k * 4 + 3])
      let r: string | null = null
      if (gri) r = renkler.soluk
      else if (st <= now && now < st + du) r = renkler.vurgu
      else if (st + du <= now && isabet && !Number.isNaN(isabet[k])) r = renk(isabet[k])
      if (porteRenkleri[k] !== r) { porteRenkleri[k] = r; porte.renk(k, r) }
    }
  }
  const gorunumUygula = (g: Gorunum) => {
    gorunum = g
    porteKap.hidden = g !== 'porte'
    canvas.hidden = g !== 'rulo'
    $('#gorunum-porte').setAttribute('aria-pressed', String(g === 'porte'))
    $('#gorunum-rulo').setAttribute('aria-pressed', String(g === 'rulo'))
    $('#digerleri-satiri').hidden = g !== 'porte'
    if (g === 'porte') void porteBaslat()
  }
  on('#gorunum-porte', 'click', () => { gorunumUygula('porte'); void gorunumYaz('porte') })
  on('#gorunum-rulo', 'click', () => { gorunumUygula('rulo'); void gorunumYaz('rulo') })
  on('#digerleri-gizle', 'change', (e) => {
    const m = (e.target as HTMLInputElement).checked ? 'gizli' : 'soluk'
    void digerleriYaz(m)
    porte?.digerleri(m)
    porteRenkleri.length = 0
  })
  if (gorunum === 'porte') void porteBaslat()

  function bitir(elle: boolean) {
    if (bitirildi) return
    bitirildi = true
    porteYik()
    kesintiBirak()
    medyaBirak()
    const son = yeni.eserZamani()
    yeni.durdur(); oturum = null
    if (dinle) return void eserEkrani()
    if (puanYok) { bildir(puanNedeni || M.calisma.puanYok); return void eserEkrani() }
    // K-023: telefonun sesi koristin sesinden güçlüyse doğru notalar duyulmayabilir; puan gösterilmez
    if (hoparlor && !calisma.hoparlorPuanGuvenilir()) { bildir(M.calisma.puanYankiBaskin); return void eserEkrani() }
    if (son - calisma.baslangic < 1.5 || calisma.ornekSayisi === 0) {
      bildir(M.calisma.kisaKayit)
      return void eserEkrani()
    }
    hataIcinSakla({ calisma, oturum: yeni, bitisAni: elle ? son : calisma.bitis, yol }) // EK3 X0
    void sonucHesapla(calisma, elle ? son : calisma.bitis, hoparlor ? null : yeni, x2Girdi, esliksiz)
  }

  const ciz = () => {
    if (bitirildi || oturum !== yeni) return
    const now = yeni.eserZamani()
    if (gorunum === 'porte') porteGuncelle(now)
    else ruloCiz(now)
    sonKare(now)
  }
  const ruloCiz = (now: number) => {
    const dpr = window.devicePixelRatio || 1
    const W = canvas.clientWidth, H = canvas.clientHeight
    if (canvas.width !== Math.round(W * dpr)) { canvas.width = Math.round(W * dpr); canvas.height = Math.round(H * dpr) }
    g.setTransform(dpr, 0, 0, dpr, 0, 0)
    g.clearRect(0, 0, W, H)
    const once = 2.5, sonra = 5
    const x = (t: number) => ((t - now + once) / (once + sonra)) * W
    const y = (m: number) => H - ((m - lo) / (hi - lo)) * H
    const satir = H / (hi - lo)
    // kayan porte: her Do ve Sol için ince yatay çizgi (perde referansı)
    g.font = '11px Atkinson, system-ui'
    for (let m = Math.ceil(lo); m <= hi; m++) {
      if (m % 12 !== 0 && m % 12 !== 7) continue
      g.strokeStyle = renkler.porte; g.lineWidth = m % 12 === 0 ? 1.5 : 1
      g.beginPath(); g.moveTo(0, y(m)); g.lineTo(W, y(m)); g.stroke()
      g.fillStyle = renkler.soluk; g.fillText(perdeAdi(m), 4, y(m) - 3)
    }
    // kayda oturmayan ölçüler: soluk zemin
    for (const [b, e, , guv] of olculer) {
      if (guv !== false || e < now - once || b > now + sonra) continue
      g.globalAlpha = 0.12; g.fillStyle = renkler.soluk; g.fillRect(x(b), 0, x(e) - x(b), H); g.globalAlpha = 1
    }
    // ölçü çizgileri
    g.strokeStyle = renkler.cizgi; g.lineWidth = 1
    for (const [b] of olculer) { const xx = x(b); if (xx >= 0 && xx <= W) { g.beginPath(); g.moveTo(xx, 0); g.lineTo(xx, H); g.stroke() } }
    // hedef notalar
    for (let i = 0; i < notalar.length; i += 4) {
      const st = notalar[i], du = notalar[i + 1], m = notalar[i + 2]
      if (st > now + sonra || st + du < now - once) continue
      const x0 = x(st), x1 = x(st + du)
      const gri = guvensiz.has(notalar[i + 3])
      g.fillStyle = gri ? renkler.soluk : st <= now && now < st + du ? renkler.vurgu : renkler.hedef
      g.globalAlpha = gri ? 0.35 : 0.85
      g.beginPath(); g.roundRect(x0, y(m) - satir * 0.45, Math.max(4, x1 - x0 - 2), satir * 0.9, 5); g.fill()
      g.globalAlpha = 1
      g.fillStyle = renkler.metin; g.fillText(perdeAdi(m), x0 + 3, y(m) - satir * 0.5 - 3)
      const soz = sozler[i / 4]
      if (soz) { g.fillStyle = st <= now && now < st + du ? renkler.metin : renkler.soluk; g.fillText(soz, x0 + 2, y(m) + satir * 0.5 + 12) }
    }
    // legato bağları: alttan eğri
    g.strokeStyle = renkler.soluk; g.lineWidth = 1.5
    for (let i = 0; i < baglar.length; i += 4) {
      const ta = baglar[i], tb = baglar[i + 2]
      if (tb < now - once || ta > now + sonra) continue
      const ya = y(baglar[i + 1]) + satir * 0.5, yb = y(baglar[i + 3]) + satir * 0.5
      g.beginPath(); g.moveTo(x(ta), ya); g.quadraticCurveTo((x(ta) + x(tb)) / 2, Math.max(ya, yb) + 10, x(tb), yb); g.stroke()
    }
    // söylenen perde (Görev 7 §5.2): çizgi; ses yokken ve nota değişiminde kesilir, dikey bağlantı yok
    const dereceRengi = (d: number) => d === 0 ? renkler.dogru : d === 1 ? renkler.yakin : d === 2 ? renkler.uzak : renkler.soluk
    g.lineWidth = 4; g.lineCap = 'round'
    let onceki: Canli | null = null
    for (const c of canli) {
      if (c.t < now - once || isNaN(c.midi)) { onceki = null; continue }
      if (onceki && !c.kopuk) {
        g.strokeStyle = dereceRengi(c.derece)
        g.beginPath(); g.moveTo(x(onceki.t), y(onceki.midi)); g.lineTo(x(c.t), y(c.midi)); g.stroke()
      } else if (c.kopuk) { g.fillStyle = dereceRengi(c.derece); g.beginPath(); g.arc(x(c.t), y(c.midi), 2, 0, Math.PI * 2); g.fill() }
      onceki = c
    }
    g.lineCap = 'butt'
    // şimdi çizgisi
    g.strokeStyle = renkler.metin; g.lineWidth = 2
    g.beginPath(); g.moveTo(x(now), 0); g.lineTo(x(now), H); g.stroke()
  }
  const sonKare = (now: number) => {
    vurusCiz(now)
    const sayim = $('#sayim')
    if (now < calisma.baslangic) {
      const vurus = yeni.onSayimSn > 0 ? yeni.onSayimSn / Math.max(1, Math.round(yeni.onSayimSn / 0.5)) : 0.5
      sayim.textContent = String(Math.max(1, Math.ceil((calisma.baslangic - now) / Math.max(0.2, vurus))))
    } else sayim.textContent = ''
    $('#olcu').textContent = now >= calisma.baslangic ? M.calisma.olcu(calisma.olcuEtiketi(now)) : ''
    const simdiki = olculer.findIndex(([b, e]) => now >= b && now < e) + 1
    const oturmadi = now >= calisma.baslangic && guvensiz.has(simdiki) ? M.calisma.oturmadi : ''
    const ot = $('#oturmadi')
    if (ot.textContent !== oturmadi) ot.textContent = oturmadi
    const cent = $('#cent')
    if (!dinle && sonSapma) {
      const C = M.calisma, sp = sonSapma
      const yazi = (sp.yon === 'tiz' ? C.canliTiz(sp.hedefden, sp.cent) : sp.yon === 'pes' ? C.canliPes(sp.hedefden, sp.cent) : C.canliTam(sp.hedef))
        + (sp.yakina ? C.canliYakin(sp.yakina) : '')
      if (cent.textContent !== yazi) cent.textContent = yazi
      // PUANLAMA.md: kırmızı eşiği toleransla ölçeklenir, hiçbir ayarda 80 centi aşmaz
      const c = Math.abs(sp.isaretli)
      cent.style.color = c <= ayarlar.tolerans ? 'var(--dogru)' : c < Math.min(80, ayarlar.tolerans * 80 / 35) ? 'var(--yakin)' : 'var(--uzak)'
    } else cent.textContent = ''
    $('#ilerleme').style.width = `${yeni.ilerleme() * 100}%`
    if (yeni.bitti || now > calisma.bitis + 0.4) return bitir(false)
    requestAnimationFrame(ciz)
  }
  requestAnimationFrame(ciz)
}

// ------------------------------------------------------------------ sonuç

/** V18: sonuç dosyası için son puanlanan çalışma (çekirdek yeniden özetler). */
let sonCalisma: { calisma: Calisma; bitisAni: number } | null = null

/** V18: dosyayı paylaşım sayfasıyla gönderir; tarayıcı bu dosyayı paylaşamıyorsa indirir. */
async function dosyaPaylas(dosya: File, metin: string): Promise<'paylasildi' | 'indirildi' | 'vazgecildi'> {
  const nav = navigator as Navigator & { canShare?: (d: ShareData) => boolean }
  if (nav.share && nav.canShare?.({ files: [dosya] })) {
    try { await nav.share({ files: [dosya], text: metin }); return 'paylasildi' } catch (e) {
      if ((e as DOMException)?.name === 'AbortError') return 'vazgecildi'
    }
  }
  const a = document.createElement('a')
  a.href = URL.createObjectURL(dosya); a.download = dosya.name
  document.body.appendChild(a); a.click(); a.remove()
  setTimeout(() => URL.revokeObjectURL(a.href), 5000)
  return 'indirildi'
}

/** V17: giriş zamanlaması özeti (çekirdek Calisma.girisOzeti). */
interface GirisOzeti { genelKaymaSn: number | null; bolum: boolean; uyarilar: Array<{ etiket: string; gec: boolean; farkSn: number }>; toplam: number }
let sonGiris: GirisOzeti | null = null

/** V17: sonuç ekranındaki giriş satırı (Android ResultScreen GirisMetni ile aynı: genel kayma, en çok 3 uyarı, kalan sayı). */
function girisMetni(g: GirisOzeti): string | null {
  const S = M.sonuc
  const sn = (x: number) => Math.abs(x).toFixed(1).replace('.', ',')
  const p: string[] = []
  if (g.genelKaymaSn != null) p.push(g.genelKaymaSn > 0 ? S.girisGenelGec(sn(g.genelKaymaSn)) : S.girisGenelErken(sn(g.genelKaymaSn)))
  for (const u of g.uyarilar.slice(0, 3)) {
    p.push((g.bolum ? (u.gec ? S.girisGecBolum : S.girisErkenBolum) : (u.gec ? S.girisGec : S.girisErken))(u.etiket, sn(u.farkSn)))
  }
  if (g.toplam > 3) p.push(S.girisDaha(g.toplam - 3))
  return p.length ? p.join(' ') : null
}

/** V15: son Söyle oturumunun mikrofon sesi (yalnız bellekte; sayfa kapanınca gider, hiçbir yere yazılmaz). */
let sonKendiSes: { veri: Float32Array; hiz: number } | null = null

async function sonucHesapla(calisma: Calisma, bitisAni: number, o: Oturum | null = null, x2Girdi?: X2Girdi, esliksiz = false) {
  const s = secim!
  // EK3 X2 (K-045): ayar istiyorsa puan, kaydedilen sesten ortak zincirle yeniden ölçülerek (canlı gösterge değişmez).
  // Ölçüm Web Worker'da sürer (olmazsa ana iş parçacığında); bu arada çalışma ekranında bekleme göstergesi durur.
  const kayit = o && x2Girdi ? o.kayit() : null
  sonKendiSes = kayit ? { veri: kayit.veri, hiz: kayit.hiz } : null // V15: sonuç ekranında "Söyleyişini dinle"
  if (x2Girdi && soyleSonrasiGerekir(calisma, kayit)) {
    const yer = document.querySelector<HTMLElement>('#x2-bekle')
    const bitirDugmesi = document.querySelector<HTMLButtonElement>('#bitir')
    if (bitirDugmesi) { bitirDugmesi.disabled = true; bitirDugmesi.setAttribute('aria-busy', 'true') }
    if (yer) yer.innerHTML = `<progress aria-label="${M.calisma.inceleniyor}"></progress><span>${M.calisma.inceleniyor}</span>`
    try { await soyleSonrasiOlc(calisma, kayit, x2Girdi) } finally { if (yer) yer.textContent = '' }
    document.body.dataset.x2 = sonYol
    // Beklerken "geri" ile ekrandan çıkıldıysa sonuç gösterilmez
    if (yer && !yer.isConnected) return
  }
  const r = JSON.parse(calisma.degerlendir(bitisAni)) as Rapor
  if (r.puanGosterilir === false) {
    // EK3 X2: metin sonuçtaki gerçek nedene göre (Söyle sonrası kapı mı, hoparlör mü)
    bildir(r.puanYokNedeni === 'kapi' ? M.sonuc.puanVerilmediKapi : M.sonuc.puanVerilmedi(Math.round((r.degerlendirilenOran ?? 0) * 100)))
    return void eserEkrani()
  }
  sonRapor = r
  sonCalisma = { calisma, bitisAni }
  // V17 (Android V3): giriş zamanlaması; yalnız bilgi. Eşliksizde zaman referansı yok, hesaplanmaz.
  sonGiris = null
  if (!esliksiz) { try { sonGiris = JSON.parse(calisma.girisOzeti(bitisAni)) as GirisOzeti } catch { sonGiris = null } }
  sonYeniRekor = false
  const tumu = s.ilk === 1 && s.son === s.ozet.olculer.length
  if (tumu && r.notaSayisi > 0) {
    const rekor = await enIyi()
    const k = s.eser.id + '|' + s.parti
    if ((rekor[k] ?? -1) < r.genel) { rekor[k] = r.genel; await db.yaz('en-iyi', rekor); sonYeniRekor = true }
  }
  // Görev 7 §6.1: son 10 deneme (genel + ölçü puanları) cihazda; Android ile aynı çekirdek kodu
  sonGecmis = { genel: [], gelisme: null }
  sonPlan = null
  try {
    const k = s.eser.id + '|' + s.parti, simdi = Date.now()
    let metin = await db.oku<string | null>('gecmis', null)
    if (r.notaSayisi > 0) {
      metin = gecmiseEkle(metin, k, simdi, r.genel, JSON.stringify(r.olculer.map((m) => [m.sira, m.etiket, m.dogruluk])), ayarlar.tempo)
      await db.yaz('gecmis', metin)
    }
    sonGecmis = JSON.parse(gecmisOzeti(metin, k, simdi)) as GecmisOzeti
    sonPlan = JSON.parse(calismaPlani(metin, k, ayarlar.tempo)) as CalismaPlani | null
  } catch { /* geçmiş yazılamadı: sonuç yine gösterilir */ }
  sonucEkrani()
}

/** Görev 7 §6.1: son denemelerin küçük çizgi grafiği (eskiden yeniye) ve "geçen haftaya göre en çok gelişen ölçü". */
function gecmisHtml(g: GecmisOzeti, kayittan: boolean): string {
  const S = M.sonuc
  let html = ''
  if (g.genel.length >= 2) {
    const W = 280, H = 56, p = 6, n = g.genel.length
    const nokta = (i: number) => [p + (W - 2 * p) * i / (n - 1), p + (H - 2 * p) * (1 - Math.min(1, Math.max(0, g.genel[i])))]
    const yol = g.genel.map((_, i) => nokta(i).map((v) => v.toFixed(1)).join(',')).join(' ')
    const daireler = g.genel.map((v, i) => { const [x, y] = nokta(i); const son = i === n - 1
      return `<circle cx="${x.toFixed(1)}" cy="${y.toFixed(1)}" r="${son ? 5 : 3.5}" fill="${son ? 'var(--vurgu)' : renk(v)}"/>` }).join('')
    const aciklama = S.gecmisAciklama(n, ...g.genel.map((v) => Math.round(v * 100)))
    html += `<section class="not-kutusu" id="gecmis"><h2 class="ara" style="margin-top:0">${S.gecmisBaslik}</h2>
      <svg id="gecmis-grafigi" role="img" aria-label="${esc(aciklama)}" viewBox="0 0 ${W} ${H}" width="100%" height="${H}" preserveAspectRatio="none">
      <line x1="${p}" x2="${W - p}" y1="${H - p}" y2="${H - p}" stroke="var(--cizgi)" stroke-width="1"/>
      <polyline points="${yol}" fill="none" stroke="var(--vurgu)" stroke-width="2" stroke-linecap="round" vector-effect="non-scaling-stroke"/>${daireler}</svg></section>`
  }
  if (g.gelisme) html += `<div class="not-kutusu" id="gecmis-gelisme">${esc(S.gecmisGelisme(kayittan, g.gelisme.etiket, Math.round(g.gelisme.once * 100), Math.round(g.gelisme.sonra * 100)))}</div>`
  return html
}

/** K-091 (v7): son denemelerde ısrarla zayıf kalan yerler; ilk yer önerilen tempoyla açılır. */
function planHtml(p: CalismaPlani | null, kayittan: boolean): string {
  if (!p) return ''
  const S = M.sonuc
  let html = ''
  if (p.oturan) html += `<div class="not-kutusu" id="plan-oturan">${esc(S.planOturan(kayittan, p.oturan.etiket, Math.round(p.oturan.once * 100), Math.round(p.oturan.simdi * 100)))}</div>`
  if (p.hizlandir != null) html += `<div class="not-kutusu" id="plan-hizlandir">${S.planHizlandir}</div>
    <p><button class="dugme ikincil tam" id="plan-hizlandir-dugme">${esc(S.planHizlandirDugme(p.hizlandir))}</button></p>`
  if (p.yerler.length) html += `<section id="calisma-plani"><h2 class="ara">${S.planBaslik}</h2>${p.yerler.map((y, i) => {
    const tempo = i === 0 ? p.tempo : null
    return `<p><button class="dugme ikincil tam plan" data-plan="${i}">${esc(S.planDugme(olcuAraligi(y.ilkEtiket, y.sonEtiket), tempo))}</button></p>
    <p class="alt">${esc(S.planNot(y.deneme, y.zayif, tempo))}</p>${y.onceDinle ? `
    <p class="alt plan-once-dinle-not">${esc(S.planOnceDinleNot(Math.round(y.ortalama * 100)))}</p>
    <p><button class="dugme ikincil plan-dinle" data-plan="${i}">${S.planOnceDinle}</button></p>` : ''}`
  }).join('')}</section>`
  return html
}

/** K-115: değerlendirilemeyen (gri) notalar tek kutuda: neden biliniyorsa neden + puan tabanı, bilinmiyorsa oran. */
function griKutusu(nedenler: Array<[string, number]>, degerlendirilen: number): string {
  const S = M.sonuc
  const icerde = Math.round(degerlendirilen * 100)
  if (nedenler.length) {
    const arkaplan = nedenler.some(([k]) => k !== 'kisa' && k !== 'belirsiz' && k !== 'hizalama')
    const metin = [S.nedenOzet(nedenler), degerlendirilen < 0.999 ? S.puanTabani(icerde) : '', arkaplan ? S.sessizYer : ''].filter(Boolean).join(' ')
    return `<div class="not-kutusu" id="nedenler">${esc(metin)}</div>`
  }
  return degerlendirilen < 0.999 ? `<div class="not-kutusu">${S.kismen(100 - icerde, icerde)}</div>` : ''
}

function sonucEkrani() {
  const r = sonRapor!, s = secim!
  const S = M.sonuc
  const pct = Math.round(r.genel * 100)
  const zor = r.zorYerler
  const egilimMetni = r.egilim == null ? null
    : r.egilim.yon === 'dengede' ? S.egilimDengede
    : (r.egilim.yon === 'tiz' ? (r.egilim.biraz ? S.egilimTiz : S.egilimTizCok) : (r.egilim.biraz ? S.egilimPes : S.egilimPesCok))(r.egilim.cent)
  const temiz = r.olculer.filter((m) => puanRengi(m.dogruluk) === 'yesil').length
  const degerlendirilen = r.degerlendirilenOran ?? 1
  ekran('sonuc', `
    <div class="ust"><button class="geri" id="geri" aria-label="${S.geri}">${GERI_SIMGESI}</button><h1 class="bosluk ust-baslik">${esc(r.parti)}</h1></div>
    <p class="yuzde" id="yuzde" data-renk="${puanRengi(r.genel)}" style="--puan-renk:${renk(r.genel)}"><span class="gorunmez">${S.genel}</span>%${pct}</p>
    <p>${esc(S.hukum(r.genel))} ${r.olculer.length ? S.temizOlcu(r.olculer.length, temiz) : ''}</p>
    ${sonYeniRekor ? `<p style="color:var(--vurgu);font:var(--etiket)">${S.enIyi}</p>` : ''}
    ${gecmisHtml(sonGecmis, s.ozet.kayittan)}
    ${egilimMetni ? `<div class="not-kutusu" id="egilim">${esc(egilimMetni)}</div>` : ''}
    ${(() => { const m = sonGiris ? girisMetni(sonGiris) : null; return m ? `<div class="not-kutusu" id="giris-zamani">${esc(m)}</div>` : '' })()}
    ${(r.degerlendirilenOlcuOrani ?? 1) < 0.999 ? `<div class="not-kutusu" id="olcu-orani">${S.olcuOrani(Math.round((r.degerlendirilenOlcuOrani ?? 1) * 100))}</div>` : ''}
    ${r.kayitKontrolOnerilir ? `<div class="not-kutusu" id="kayit-kontrol">${S.kayitKontrol}</div>` : ''}
    ${griKutusu(r.nedenler ?? [], degerlendirilen)}
    ${r.sesliOran < 0.45 ? `<div class="not-kutusu">${S.azDuyuldu(Math.round(r.sesliOran * 100))}</div>` : ''}
    ${(s.eser.partiSesleri ?? []).some((p) => typeof p.arkaPlan === 'number' && arkaPlanAsildi(p.arkaPlan)) ? `<p class="alt" id="kayit-kalitesi">${S.kayitKalitesi}</p>` : ''}
    <h2 class="ara">${S.olculer}</h2>
    <div class="olcu-seridi">${r.olculer.map((m) => `<button class="olcu" data-sira="${m.sira}" aria-label="${esc(S.olcuEtiketi(m.etiket, Math.round(m.dogruluk * 100)))}"><span class="karo" data-renk="${puanRengi(m.dogruluk)}" style="--puan-renk:${renk(m.dogruluk)}">${Math.round(m.dogruluk * 100)}</span><small>${esc(m.etiket)}</small></button>`).join('')}</div>
    <p class="alt">${S.olcuIpucu}</p>
    ${zor.length ? `<h2 class="ara">${S.zorBaslik}</h2>
    <div class="zor-yerler" style="display:flex;flex-wrap:wrap;gap:8px">${zor.map((z, i) => {
      const aralik = olcuAraligi(z.ilkEtiket, z.sonEtiket)
      return `<button class="dugme ikincil zor" data-zor="${i}" aria-label="${esc(S.zorYer(aralik))}">${esc(aralik)}</button>`
    }).join('')}</div>
    ${zor.map((z) => z.ipucu ? `<p class="alt zor-ipucu">${esc(S.zorIpucu(olcuAraligi(z.ilkEtiket, z.sonEtiket), z.ipucu.tur, z.ipucu.cent, z.ipucu.yarimSes ?? 0))}</p>` : '').join('')}` : ''}
    ${planHtml(sonPlan, s.ozet.kayittan)}
    ${sonKendiSes ? `<p><button class="dugme ikincil tam" id="kendini-dinle">${S.kendiniDinle}</button></p>` : ''}
    <p><button class="dugme ikincil tam" id="paylas">${S.gonder}</button></p>
    ${sonCalisma && r.notaSayisi > 0 ? `<p><button class="dugme yalin tam" id="sef-dosyasi">${S.sefDosyasi}</button></p>` : ''}
    <p class="gizlilik">${S.gonderNot}</p>
    ${hataDugmesi()}
    <div class="alt-cubuk"><div class="ic"><button class="dugme birincil" id="tekrar">${S.tekrar}</button></div></div>
  `)
  on('#geri', 'click', () => { akorDurdur(); void eserEkrani() })
  on('#tekrar', 'click', () => { akorDurdur(); void soyle() })
  on('#kendini-dinle', 'click', (ev) => {
    const d = ev.currentTarget as HTMLButtonElement
    if (akorCalan) { akorDurdur(); d.textContent = S.kendiniDinle; return }
    const k = sonKendiSes
    if (!k) return
    if (sesCal(kendiSesiHazirla(k.veri, k.hiz), k.hiz, () => { d.textContent = S.kendiniDinle })) d.textContent = S.kendiniDinleDurdur
    else bildir(S.kendiSesiYok)
  })
  app().querySelectorAll<HTMLButtonElement>('.olcu').forEach((b) => b.addEventListener('click', () => {
    const k = Number(b.dataset.sira); s.ilk = k; s.son = k; void eserEkrani()
  }))
  on('#plan-hizlandir-dugme', 'click', () => {
    const p = sonPlan!
    if (p.hizlandir == null || p.hizlandirIlk == null || p.hizlandirSon == null) return
    ayarlar.tempo = p.hizlandir; ayarKaydet()
    s.ilk = p.hizlandirIlk; s.son = p.hizlandirSon; void eserEkrani()
  })
  app().querySelectorAll<HTMLButtonElement>('.plan').forEach((b) => b.addEventListener('click', () => {
    const i = Number(b.dataset.plan), y = sonPlan!.yerler[i], t = i === 0 ? sonPlan!.tempo : null
    if (t != null && t !== ayarlar.tempo) { ayarlar.tempo = t; ayarKaydet() }
    s.ilk = y.ilk; s.son = y.son; void eserEkrani()
  }))
  // K-105 (v7): çok zayıf döngüde önce dinle
  app().querySelectorAll<HTMLButtonElement>('.plan-dinle').forEach((b) => b.addEventListener('click', async () => {
    const i = Number(b.dataset.plan), y = sonPlan!.yerler[i], t = i === 0 ? sonPlan!.tempo : null
    if (t != null && t !== ayarlar.tempo) { ayarlar.tempo = t; ayarKaydet() }
    s.ilk = y.ilk; s.son = y.son; await eserEkrani(); await calis(true)
  }))
  app().querySelectorAll<HTMLButtonElement>('.zor').forEach((b) => b.addEventListener('click', () => {
    const z = zor[Number(b.dataset.zor)]; s.ilk = z.ilk; s.son = z.son; void eserEkrani()
  }))
  on('#hata-bildir', 'click', () => hataBildir()) // EK3 X0
  on('#sef-dosyasi', 'click', async () => {
    const c = sonCalisma
    if (!c) return
    const iki = (n: number) => String(n).padStart(2, '0')
    const d = new Date()
    const tarih = `${d.getFullYear()}-${iki(d.getMonth() + 1)}-${iki(d.getDate())}T${iki(d.getHours())}:${iki(d.getMinutes())}:${iki(d.getSeconds())}`
    const json = c.calisma.sonucDosyasi(c.bitisAni, s.eser.id, s.ozet.baslik, tarih, ayarlar.tempo, sonGiris?.toplam ?? 0)
    const parti = s.ozet.partiler.find((p) => p.id === s.parti)?.ad ?? r.parti
    const ad = 'nota-uyumu-sonuc-' + tarih.replace(/\D/g, '') + '.nusonuc'
    const dosya = new File([json], ad, { type: 'application/octet-stream' })
    if (await dosyaPaylas(dosya, S.sefDosyasiMetni(s.ozet.baslik, parti)) === 'indirildi') bildir(S.sefDosyasiIndirildi)
  })
  on('#paylas', 'click', async () => {
    const parti = s.ozet.partiler.find((p) => p.id === s.parti)?.ad ?? r.parti
    const tumu = s.ilk === 1 && s.son === s.ozet.olculer.length
    const K = M.kart
    const kart = kartCiz({
      eser: s.ozet.baslik, parti, aralik: tumu ? null : olcuAraligi(s.ozet.olculer[s.ilk - 1], s.ozet.olculer[s.son - 1]),
      genel: r.genel, zor: r.zor, tarih: new Date(), olcuOrani: r.degerlendirilenOlcuOrani,
      egilim: r.egilimCent == null ? null : r.egilimCent <= -12 ? K.egilimPes(Math.round(-r.egilimCent)) : r.egilimCent >= 12 ? K.egilimTiz(Math.round(r.egilimCent)) : K.egilimDengede,
    })
    const metin = S.paylasimMetni(s.ozet.baslik, parti, pct, r.zor.map((m) => m.etiket))
    const sonuc = await kartPaylas(kart, metin)
    if (sonuc === 'indirildi') bildir(S.kartIndirildi)
  })
}

/** EK3 X0: "Bu sonuç yanlış" penceresi; eser ve ayarlar buradan, analiz ve ses çekirdekteki oturumdan. */
function hataBildir() {
  const s = secim!
  hataPenceresi({
    eserBaslik: s.ozet.baslik, eserId: s.eser.id, partiAdi: s.ozet.partiler.find((p) => p.id === s.parti)?.ad ?? '',
    ayarlar: { tempoYuzde: ayarlar.tempo, gecikmeMs: ayarlar.gecikmeMs, kendiDuzey: ayarlar.kendi, digerDuzey: ayarlar.diger,
      piyanoDuzey: ayarlar.piyano, kayitDuzey: ayarlar.eslik, metronom: ayarlar.metronom, hoparlorDeneysel: HOPARLOR_DENEYSEL },
  }, bildir)
}

// ------------------------------------------------------------------ başlangıç

/** Web Share Target ile gelen paketin service worker'daki geçici yeri (sw-sablon.js ile aynı ad). */
const PAYLASILAN_ONBELLEK = 'paylasilan'

/**
 * Görev 6 D3: uygulama bir paketle açıldı mı? İki yol: (1) Android'de ana ekrana eklenmiş uygulamaya WhatsApp'tan
 * "Paylaş" (Web Share Target: service worker dosyayı önbelleğe koyar, sayfayı ?paylasilan ile açar); (2) masaüstünde
 * kurulu uygulamada dosyaya çift tıklama (File Handling API, launchQueue). Ağ çağrısı yok; dosya cihazda kalır.
 */
async function gelenPaket(): Promise<File | null> {
  if (new URLSearchParams(location.search).has('paylasilan')) {
    history.replaceState(null, '', location.pathname)
    try {
      const c = await caches.open(PAYLASILAN_ONBELLEK)
      const r = await c.match('paket')
      if (r) {
        await c.delete('paket')
        return new File([await r.blob()], decodeURIComponent(r.headers.get('x-ad') ?? 'paket.notauyumu'))
      }
    } catch { /* önbellek kapalı */ }
    return null
  }
  const kuyruk = (window as unknown as { launchQueue?: { setConsumer: (f: (p: { files?: Array<{ getFile: () => Promise<File> }> }) => void) => void } }).launchQueue
  if (!kuyruk) return null
  return new Promise((coz) => {
    let ilk = true
    kuyruk.setConsumer((p) => {
      const h = p.files?.[0]
      if (ilk) { ilk = false; if (h) void h.getFile().then(coz, () => coz(null)); else coz(null); return }
      // Uygulama açıkken yeni dosya: doğrudan açılır
      if (h) void h.getFile().then((f) => paketYukle(f))
    })
    // Dosyasız açılışta tüketici hiç çağrılmayabilir
    setTimeout(() => { if (ilk) { ilk = false; coz(null) } }, 500)
  })
}

export async function baslat() {
  // GOREV-6 D5: v2.x verisi v3 biçimine (depolama kapalıysa kitaplık ne yapılacağını yazar)
  await db.veriyiTasi().catch(() => undefined)
  const kayitli = await db.oku<Partial<Ayarlar>>('ayarlar', {})
  if ((kayitli.ayarSurumu ?? 1) < 2) delete kayitli.oktavAffet // K-018: oktav varsayılanı artık "hata"
  // Görev 4: tolerans seçenekleri ±25 (Normal) ve ±40 (Rahat); eski kayıttaki 20/35/50 yeni varsayılana döner
  if ((kayitli.ayarSurumu ?? 1) < 3 || ![25, 40].includes(kayitli.tolerans ?? 25)) delete kayitli.tolerans
  ayarlar = { ...db.VARSAYILAN_AYARLAR, ...kayitli, ayarSurumu: 3 }
  // Kitaplık çizilmeden önce bakılır: ilk açılışta kullanıcı hemen paket açarsa Yenilikler o eserin üstüne çıkmasın
  const eserVardi = (await db.eserler().catch(() => [])).length > 0
  // Görülen sürüm hemen kaydedilir: açılış bitmeden sayfa yenilenirse Yenilikler ikinci kez çıkmasın (G6, CI'da bulundu)
  const gorulen = await db.oku<string | null>('gorulenSurum', null)
  if (gorulen !== __SURUM__) await db.yaz('gorulenSurum', __SURUM__)
  const gelen = gelenPaket()
  await kitaplik()
  // KVKK: ilk açılışta bir kez bilgilendirme ve onay; vazgeçilirse ilk işlemde yeniden sorulur
  // Vazgeçilirse ekranda değişen bir şey yok: yeniden çizim kullanıcının o anki işlemiyle yarışmasın (T12 sırasında bulundu)
  // Görev 6 D3: parti sorusu aynı pencerede; partiye dokunmak onaydır (paketle açılışta ilk sese 2 dokunuş: parti, Dinle)
  if (!onayVar()) { if (await onayli()) await kitaplik() }
  else if (partiSorulmadi()) await partiSor()
  // Uygulama bir paketle açıldıysa (paylaşım hedefi ya da dosya ilişkilendirmesi) doğrudan o esere gidilir
  const f = await gelen
  if (f) await paketYukle(f)
  // Sürüm değiştiyse Yenilikler bir kez gösterilir (ilk kurulumda değil: o zaman söylenecek yenilik yok)
  if (gorulen !== __SURUM__ && (gorulen !== null || eserVardi)) yenilikleriGoster()
  await cokmeSorusu()
}
