// Görev 7 §6.3: cihaz kontrolü sihirbazı (web). Android ile aynı adımlar ve aynı rapor biçimi (core CihazKontrolu).
// Ölçümler yalnız bu tarayıcıda kalır; rapor kullanıcının kendi paylaşımıyla çıkar (ağ çağrısı yok, R-1).
import { cihazRaporu, cihazSeviye } from './core'
import { M } from './metinler'
import { MikrofonIzniYok, dinleGecikmesiMs, gecikmeOlc, mikrofonKaydet } from './ses'
import { bildir, ekran, esc, onayli } from './ui'

type Adim = 'giris' | 'sessiz' | 'sesli' | 'gecikme' | 'cikis' | 'dinle' | 'ekran' | 'rapor'
const ADIMLAR: Adim[] = ['giris', 'sessiz', 'sesli', 'gecikme', 'cikis', 'dinle', 'ekran', 'rapor']

interface Girdi {
  platform: string; cihaz: string; sistem: string; uygulama: string; tarih: string
  mikrofon?: number[]; hoparlorMikrofonMs?: number; cikislar?: string[]; kulaklikVar?: boolean | null
  dinleGecikmeMs?: number; kareler?: number[]; atlanan: string[]
}

function tarayici(): string {
  const ua = navigator.userAgent
  const m = /Version\/([\d.]+).*Safari/.exec(ua) ?? /Chrome\/([\d.]+)/.exec(ua) ?? /Firefox\/([\d.]+)/.exec(ua)
  const ad = /Chrome\//.test(ua) ? 'Chrome' : /Firefox\//.test(ua) ? 'Firefox' : /Safari\//.test(ua) ? 'Safari' : 'Tarayıcı'
  return m ? `${ad} ${m[1]}` : ad
}

function cihazAdi(): string {
  const ua = navigator.userAgent
  if (/iPhone|iPad/.test(ua)) return /iPad/.test(ua) ? 'iPad' : 'iPhone'
  if (/Macintosh/.test(ua)) return 'Mac'
  if (/Android/.test(ua)) return 'Android'
  if (/Windows/.test(ua)) return 'Windows'
  return 'Bilinmeyen'
}

function tarihMetni(): string {
  const d = new Date(), iki = (n: number) => String(n).padStart(2, '0')
  return `${iki(d.getDate())}.${iki(d.getMonth() + 1)}.${d.getFullYear()} ${iki(d.getHours())}:${iki(d.getMinutes())}`
}

/** Raporun o adıma ait satırları (Android'deki adimOzeti ile aynı). */
function adimOzeti(adim: Adim, ozet: string): string {
  const onek: Partial<Record<Adim, string[]>> = { sesli: ['Mikrofon'], gecikme: ['Hoparlör'], cikis: ['Kulaklık'], dinle: ['Dinle'], ekran: ['Ekran', 'Kaydırma'] }
  const l = ozet.split('\n').filter((s) => (onek[adim] ?? []).some((o) => s.startsWith(o)))
  return l.join('\n') || M.cihaz.kayitAlindi
}

export async function cihazKontroluEkrani(geri: () => void) {
  const C = M.cihaz
  const g: Girdi = { platform: 'web', cihaz: cihazAdi(), sistem: tarayici(), uygulama: __SURUM__, tarih: tarihMetni(), atlanan: [] }
  let sira = 0, sonuc: string | null = null, uyari: string | null = null, calisiyor = false
  let sessiz: Float32Array | null = null
  const rapor = () => Array.from(cihazRaporu(JSON.stringify({ ...g, tarih: tarihMetni() })))

  const ilerle = () => { sira = Math.min(sira + 1, ADIMLAR.length - 1); sonuc = null; uyari = null; ciz() }
  const yapilamadi = (neden: string) => { g.atlanan.push(`${ADIMLAR[sira]}: ${neden}`); ilerle(); uyari = neden; ciz() }

  async function olc() {
    const a = ADIMLAR[sira]
    if (a !== 'cikis' && a !== 'dinle' && !(await onayli())) return
    calisiyor = true; ciz()
    try {
      if (a === 'sessiz') sessiz = (await mikrofonKaydet(2)).ses
      else if (a === 'sesli') {
        const k = await mikrofonKaydet(2)
        g.mikrofon = Array.from(cihazSeviye(sessiz ?? new Float32Array(0), k.ses, Math.round(k.sr)))
      } else if (a === 'gecikme') {
        const ms = await gecikmeOlc()
        if (ms < 0) { calisiyor = false; return yapilamadi(C.bipDuyulmadi) }
        g.hoparlorMikrofonMs = ms
      } else if (a === 'cikis') {
        // Safari ses çıkışlarını listelemez; listelenenler adlarıyla, kulaklık bilinemiyorsa boş kalır
        const ay = await navigator.mediaDevices?.enumerateDevices?.().catch(() => []) ?? []
        g.cikislar = ay.filter((d) => d.kind === 'audiooutput').map((d) => d.label || d.deviceId || '?')
        const k = g.cikislar.some((l) => /headphone|headset|kulaklık|airpods|bluetooth/i.test(l))
        g.kulaklikVar = g.cikislar.length ? k : null
        if (!g.cikislar.length) { calisiyor = false; return yapilamadi(C.cikisYok) }
      } else if (a === 'dinle') {
        const ms = await dinleGecikmesiMs()
        if (ms == null) { calisiyor = false; return yapilamadi(C.dinleYok) }
        g.dinleGecikmeMs = ms
      }
      sonuc = adimOzeti(a, rapor()[1])
    } catch (e) {
      calisiyor = false
      return yapilamadi(e instanceof MikrofonIzniYok ? C.izinYok : (e as Error).message)
    }
    calisiyor = false; ciz()
  }

  /** Ekran adımı: listeyi 3 sn kaydırır, requestAnimationFrame aralıklarını toplar. */
  function ekranOlc() {
    const l = document.getElementById('cihaz-liste')
    if (!l) return
    const kareler: number[] = []
    let once = -1, bas = -1
    const kare = (t: number) => {
      if (bas < 0) bas = t
      if (once >= 0) kareler.push(t - once)
      once = t
      l.scrollTop = (t - bas) / 3000 * (l.scrollHeight - l.clientHeight)
      if (t - bas < 3000) requestAnimationFrame(kare)
      else { g.kareler = kareler; sonuc = adimOzeti('ekran', rapor()[1]); ciz() }
    }
    requestAnimationFrame(kare)
  }

  function paylas() {
    const [json, ozet] = rapor()
    const dosya = new File([json], 'cihaz-kontrolu.json', { type: 'application/json' })
    const nav = navigator as Navigator & { canShare?: (d: ShareData) => boolean }
    if (nav.share && nav.canShare?.({ files: [dosya] })) { void nav.share({ files: [dosya], text: ozet }).catch(() => { /* vazgeçti */ }); return }
    const a = document.createElement('a')
    a.href = URL.createObjectURL(dosya); a.download = dosya.name; a.click()
    setTimeout(() => URL.revokeObjectURL(a.href), 1000)
    void navigator.clipboard?.writeText(ozet).then(() => bildir(C.panoya), () => { /* izin yok */ })
  }

  function ciz() {
    const a = ADIMLAR[sira], A = C.adimlar[a]
    const ozet = a === 'rapor' ? rapor()[1] : ''
    ekran('cihaz', `
      <div class="ust"><button class="geri" id="cihaz-geri" aria-label="${M.ayarlar.geri}">←</button></div>
      <h1 class="sayfa">${C.baslik}</h1>
      <progress id="cihaz-ilerleme" max="${ADIMLAR.length}" value="${sira + 1}" aria-label="${C.adimSayaci(sira + 1, ADIMLAR.length)}"></progress>
      <p class="alt" id="cihaz-adim">${C.adimSayaci(sira + 1, ADIMLAR.length)}</p>
      <h2 class="ara">${A.baslik}</h2>
      <p>${A.aciklama}</p>
      ${uyari ? `<p class="alt" id="cihaz-uyari">${esc(C.yapilamadi(uyari))}</p>` : ''}
      ${calisiyor ? `<p role="status">${C.olculuyor}</p>` : ''}
      ${a === 'ekran' && !sonuc ? `<div id="cihaz-liste" class="cihaz-liste" aria-hidden="true">${Array.from({ length: 200 }, (_, i) => `<p>${C.satir(i + 1)}</p>`).join('')}</div>` : ''}
      ${sonuc ? `<pre class="cihaz-sonuc" id="cihaz-sonuc" aria-live="polite">${esc(sonuc)}</pre>` : ''}
      ${a === 'rapor' ? `<pre class="cihaz-sonuc" id="cihaz-rapor">${esc(ozet)}</pre>` : ''}
      <div class="eylemler">
        ${a === 'rapor' ? `<button class="dugme tam" id="cihaz-paylas">${C.paylas}</button><button class="dugme ikincil tam" id="cihaz-bitir">${C.bitir}</button>`
          : sonuc || a === 'giris' ? `<button class="dugme tam" id="cihaz-sonraki">${a === 'giris' ? C.basla : C.sonraki}</button>`
          : a !== 'ekran' ? `<button class="dugme tam" id="cihaz-olc" ${calisiyor ? 'disabled' : ''}>${C.olc}</button>` : ''}
        ${a !== 'giris' && a !== 'rapor' && !sonuc ? `<button class="dugme ikincil tam" id="cihaz-atla" ${calisiyor ? 'disabled' : ''}>${C.atla}</button>` : ''}
      </div>`)
    const on = (id: string, f: () => void) => document.getElementById(id)?.addEventListener('click', f)
    on('cihaz-geri', geri); on('cihaz-bitir', geri)
    on('cihaz-sonraki', ilerle)
    on('cihaz-olc', () => void olc())
    on('cihaz-atla', () => { g.atlanan.push(`${a}: ${C.atlandi}`); ilerle() })
    on('cihaz-paylas', paylas)
    if (a === 'ekran' && !sonuc) ekranOlc()
  }
  ciz()
}
