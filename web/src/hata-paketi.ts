// EK3 X0: "Bu sonuç yanlış" hata dosyası. Paket çekirdekte kurulur (Calisma.hataPaketi; Android ile aynı şema,
// docs/HATA-PAKETI.md). Ağ çağrısı yok (R-1): dosya paylaşım sayfasıyla ya da indirme olarak kullanıcıya verilir.
import { zipSync, strToU8 } from 'fflate'
import { hataDosyaAdi, type Calisma } from './core'
import { M } from './metinler'
import type { Oturum } from './ses'
import type { KontrolKaydi, KontrolSesi } from './kontrol-depo'

const ANAHTAR = 'nu-gelistirici'

/** Ayarlar → "Geliştirici yardımı" (yalnız bu tarayıcıda). Web'de hazırlayan rolü yok: düğme yalnız bununla görünür. */
export function gelistiriciAcik(): boolean {
  try { return localStorage.getItem(ANAHTAR) === '1' } catch { return false }
}

export function gelistiriciAyarla(acik: boolean) {
  try { if (acik) localStorage.setItem(ANAHTAR, '1'); else localStorage.removeItem(ANAHTAR) } catch { /* depolama kapalı */ }
}

interface SonOturum { calisma: Calisma; oturum: Oturum; bitisAni: number; yol: string }
let son: SonOturum | null = null

/** Puanlanan son oturum (sonuç ekranı açılmadan önce); ses yalnız bellekte. */
export function hataIcinSakla(o: SonOturum | null) { son = o }

export interface EserBilgisi { eserBaslik: string; eserId: string; partiAdi: string; ayarlar: Record<string, unknown> }

/** Sonuç ekranındaki düğme (görünürse). */
export function hataDugmesi(): string {
  return gelistiriciAcik() && son ? `<p><button class="dugme ikincil tam" id="hata-bildir">${M.hata.dugme}</button></p>` : ''
}

function yerelTarih(d: Date): string {
  const iki = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${iki(d.getMonth() + 1)}-${iki(d.getDate())}T${iki(d.getHours())}:${iki(d.getMinutes())}:${iki(d.getSeconds())}`
}

/** Paketi kurar; onay yoksa ses girmez. */
export function hataPaketiKur(e: EserBilgisi, not: string, onay: boolean, simdi = new Date()): File {
  const o = son!
  const tarih = yerelTarih(simdi)
  const kayit = onay ? o.oturum.kayit() : null
  const bilgi = {
    uygulamaSurumu: __SURUM__, platform: 'web', cihaz: navigator.userAgent, tarih,
    eserBaslik: e.eserBaslik, eserId: e.eserId, partiAdi: e.partiAdi,
    ayarlar: { yol: o.yol, ...e.ayarlar, gelistiriciYardimi: true }, not, onay,
    ek: { kayitHizi: kayit?.hiz ?? null },
  }
  const bayt = o.calisma.hataPaketi(JSON.stringify(bilgi), o.bitisAni, kayit?.veri ?? null, kayit?.hiz ?? 22050, kayit?.baslangicSn ?? 0)
  return new File([new Uint8Array(bayt.buffer, bayt.byteOffset, bayt.byteLength) as Uint8Array<ArrayBuffer>], hataDosyaAdi(tarih), { type: 'application/zip' })
}

/** "Bu sonuç yanlış" penceresi: not, "Ham kaydı ekle" (varsayılan kapalı), açıklama, Dosyayı hazırla. */
export function hataPenceresi(e: EserBilgisi, bildir: (m: string) => void) {
  hataPenceresiAc(e.eserBaslik, async (not, onay) => hataPaketiKur(e, not, onay), bildir)
}

/**
 * v5 (web): Kontrol sonucunun hata dosyası; Android KontrolDurumu.hataPaketiKur ile aynı içerik: hata.json (aynı şema,
 * ayarlar.ekran = "kontrol"), kontrol-sonuc.json (çekirdek KontrolSonucu JSON'u, olduğu gibi) ve yalnız kullanıcı "Ham
 * kaydı ekle"yi işaretlediyse kontrol edilen ses dosyası (kayit.<uzantı>, özgün baytlar). Ağ yok (R-1).
 */
export function kontrolHataPaketiKur(k: KontrolKaydi, ses: KontrolSesi | null, not: string, onay: boolean, simdi = new Date()): File {
  const tarih = yerelTarih(simdi)
  const s = JSON.parse(k.sonuc) as { eserId: string; parti: string; kaynak: string; surum: number; yer: { tur: string; olcuBas?: number; olcuSon?: number } }
  const bulundu = s.yer?.tur === 'bulundu'
  const ham = onay && ses ? ses : null
  const bilgi = {
    bicim: 'nota-uyumu-hata', surum: 1,
    uygulama: { surum: __SURUM__, kod: null }, platform: 'web', cihaz: navigator.userAgent, tarih,
    eser: { baslik: k.baslik, id: s.eserId }, parti: { lineId: s.parti, ad: k.partiAdi },
    olcuAraligi: { ilk: bulundu ? s.yer.olcuBas ?? 0 : 0, son: bulundu ? s.yer.olcuSon ?? 0 : 0, ilkEtiket: null, sonEtiket: null },
    ayarlar: { ekran: 'kontrol', kaynak: s.kaynak, sonucSurumu: s.surum, mutlak: !!k.mutlak },
    not: not.trim() ? not.trim() : null, hamKayitVar: ham !== null, onay: { hamKayit: onay }, kayit: null,
  }
  const dosyalar: Record<string, Uint8Array> = {
    'hata.json': strToU8(JSON.stringify(bilgi)),
    'kontrol-sonuc.json': strToU8(k.sonuc),
  }
  if (ham) dosyalar['kayit.' + sesUzantisi(ham)] = new Uint8Array(ham.veri)
  const zip = zipSync(dosyalar, { level: 0 })
  return new File([zip as Uint8Array<ArrayBuffer>], hataDosyaAdi(tarih), { type: 'application/zip' })
}

/** Ses dosyasının uzantısı: adından (güvenliyse), yoksa türünden; bilinmiyorsa "ses" (Android ile aynı). */
export function sesUzantisi(s: { ad: string; tur: string }): string {
  const ad = /\.([a-z0-9]{1,5})$/i.exec(s.ad)?.[1]?.toLowerCase()
  if (ad) return ad
  const t = s.tur.toLowerCase()
  if (t.includes('ogg') || t.includes('opus')) return 'ogg'
  if (t.includes('webm')) return 'webm'
  if (t.includes('mp4') || t.includes('m4a') || t.includes('aac')) return 'm4a'
  if (t.includes('mpeg') || t.includes('mp3')) return 'mp3'
  if (t.includes('wav')) return 'wav'
  if (t.includes('flac')) return 'flac'
  return 'ses'
}

/** Kontrol sonucu için "Bu sonuç yanlış" penceresi. */
export function kontrolHataPenceresi(k: KontrolKaydi, sesOku: () => Promise<KontrolSesi | null>, bildir: (m: string) => void) {
  hataPenceresiAc(k.baslik || k.partiAdi, async (not, onay) => kontrolHataPaketiKur(k, onay ? await sesOku() : null, not, onay), bildir)
}

function hataPenceresiAc(baslik: string, kur: (not: string, onay: boolean) => Promise<File>, bildir: (m: string) => void) {
  const H = M.hata
  const d = document.createElement('dialog')
  d.setAttribute('aria-labelledby', 'hata-baslik')
  d.innerHTML = `<h2 id="hata-baslik">${H.baslik}</h2><p>${H.aciklama}</p>
    <label class="alan" for="hata-not">${H.not}</label>
    <textarea id="hata-not" rows="3" maxlength="500" placeholder="${H.notOrnek}" style="width:100%;box-sizing:border-box;font:inherit"></textarea>
    <label class="anahtar" for="hata-kayit"><span>${H.kayitEkle}</span><input type="checkbox" id="hata-kayit"></label>
    <p class="alt" id="hata-kvkk">${H.kvkk}</p>
    <button class="dugme birincil tam" id="hata-hazirla">${H.hazirla}</button>
    <form method="dialog"><button class="dugme ikincil tam">${H.vazgec}</button></form>`
  document.body.appendChild(d)
  d.addEventListener('close', () => d.remove())
  d.querySelector('#hata-hazirla')!.addEventListener('click', async () => {
    const not = d.querySelector<HTMLTextAreaElement>('#hata-not')!.value.trim()
    const onay = d.querySelector<HTMLInputElement>('#hata-kayit')!.checked
    d.close()
    let dosya: File
    try { dosya = await kur(not, onay) } catch { bildir(H.hazirlanamadi); return }
    if (await paylas(dosya, H.paylasimMetni(baslik)) === 'indirildi') bildir(H.indirildi)
  })
  d.showModal()
}

/** Web Share API (dosyayla); yoksa indirme. */
async function paylas(dosya: File, metin: string): Promise<'paylasildi' | 'indirildi' | 'vazgecildi'> {
  const nav = navigator as Navigator & { canShare?: (d: ShareData) => boolean }
  if (nav.share && nav.canShare?.({ files: [dosya] })) {
    try { await nav.share({ files: [dosya], text: metin }); return 'paylasildi' } catch (err) {
      if ((err as DOMException)?.name === 'AbortError') return 'vazgecildi'
    }
  }
  const a = document.createElement('a')
  a.href = URL.createObjectURL(dosya); a.download = dosya.name
  document.body.appendChild(a); a.click(); a.remove()
  setTimeout(() => URL.revokeObjectURL(a.href), 5000)
  return 'indirildi'
}
