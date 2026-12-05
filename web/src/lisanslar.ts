// Hakkında → Lisanslar penceresi (GOREV-7 B1). Bütün bileşenler ve lisansları, lisans metinleri, Basic Pitch NOTICE'ı
// ve bu sürümün kaynak kodu bağlantısı (AGPL). Veri app/src/main/assets/lisans/bilesenler.json'dan gelir; Android'in
// Lisanslar ekranı da aynı dosyayı okur (üretici: scripts/lisans_uret.py). Pencere ağdan bir şey istemez: liste
// derlemeye gömülür, metinler ayrı bir parça olarak (service worker önbelleğinden) yüklenir.
import veriMetni from '../../app/src/main/assets/lisans/bilesenler.json?raw'
import { M } from './metinler'

interface Bilesen {
  ad: string; sahip?: string; lisans: string; url: string; aciklama?: string; surum?: string
  paketler?: string[]; metin?: string; notice?: string; npm_metin?: string
}
interface Veri { kaynak: string; lisans: string; lisans_metinleri: Record<string, string>; gruplar: Array<{ id: string; bilesenler: Bilesen[] }> }

export const VERI: Veri = JSON.parse(veriMetni)

/** Yayımlanan sürümün etiketi (CI KAYNAK_ETIKETI); yerel derlemede main. */
export const kaynakAdresi = (etiket: string) => `${VERI.kaynak}/tree/${encodeURIComponent(etiket)}`

const esc = (s: string) => s.replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]!)
/** Yalnız https bağlantıları; başka şema (javascript: vb.) bağlantı olarak yazılmaz. */
const guvenliAdres = (u: string) => (/^https:\/\/[^\s"'<>]+$/.test(u) ? u : null)

const GRUP_SIRASI = ['web', 'uygulama', 'gelistirme'] as const
const grupBasligi = (id: string) => (id === 'web' ? M.lisanslar.grupWeb : id === 'uygulama' ? M.lisanslar.grupUygulama : M.lisanslar.grupGelistirme)

function metinAnahtari(b: Bilesen): string | null {
  return b.metin ? VERI.lisans_metinleri[b.metin] ?? null : b.npm_metin ?? null
}

function bilesenHtml(b: Bilesen, grup: string, i: number): string {
  const L = M.lisanslar
  const url = guvenliAdres(b.url)
  const anahtar = metinAnahtari(b)
  const ek = [b.sahip, b.surum, b.paketler ? L.paketSayisi(b.paketler.length) : ''].filter(Boolean).map((x) => esc(x!)).join(', ')
  return `<li><details data-metin="${esc(anahtar ?? '')}" data-notice="${esc(b.notice ?? '')}">
    <summary id="lb-${grup}-${i}">${esc(L.ozet(b.ad, b.lisans))}</summary>
    ${b.aciklama ? `<p>${esc(b.aciklama)}</p>` : ''}
    ${ek ? `<p class="alt">${ek}</p>` : ''}
    ${url ? `<p class="gizlilik"><a href="${esc(url)}" target="_blank" rel="noopener noreferrer">${esc(L.projeSayfasi(b.ad))}</a></p>` : ''}
    <div class="lisans-metni"></div>
  </details></li>`
}

/** Metinleri gerektiğinde yükler (ayrı parça); yüklenemezse sade bir ileti. */
let metinler: Promise<Record<string, string>> | null = null
const metinleriYukle = () => (metinler ??= import('./lisans-metinleri').then((m) => m.METINLER).catch(() => { metinler = null; return {} as Record<string, string> }))

async function metniGoster(d: HTMLDetailsElement) {
  const yer = d.querySelector<HTMLElement>('.lisans-metni')
  if (!yer || yer.dataset.dolu) return
  yer.dataset.dolu = '1'
  const m = await metinleriYukle()
  const L = M.lisanslar
  const parca = (baslik: string, anahtar: string | undefined) => {
    if (!anahtar) return ''
    const t = Object.prototype.hasOwnProperty.call(m, anahtar) ? m[anahtar] : undefined
    return `<h4>${esc(baslik)}</h4>` + (t ? `<pre class="lisans" tabindex="0" aria-label="${esc(baslik)}">${esc(t)}</pre>` : `<p class="alt">${esc(L.yuklenemedi)}</p>`)
  }
  yer.innerHTML = parca(L.lisansMetni, d.dataset.metin || undefined) + parca(L.notice, d.dataset.notice || undefined)
}

/** Pencereyi açar. Kapanınca odak çağıran öğeye döner (dialog öğesinin kendi davranışı). */
export function lisanslarGoster(etiket: string): HTMLDialogElement {
  const L = M.lisanslar
  const d = document.createElement('dialog')
  d.className = 'lisanslar'
  d.setAttribute('aria-labelledby', 'lisans-baslik')
  const gruplar = GRUP_SIRASI.map((id) => VERI.gruplar.find((g) => g.id === id)).filter((g) => g && g.bilesenler.length)
  d.innerHTML = `<h2 id="lisans-baslik">${esc(L.baslik)}</h2>
    <p>${esc(L.giris)}</p>
    <p class="gizlilik"><a id="lisans-kaynak" href="${esc(kaynakAdresi(etiket))}" target="_blank" rel="noopener noreferrer">${esc(L.kaynakBag(etiket))}</a></p>
    <details data-metin="${esc(VERI.lisans_metinleri['AGPL-3.0'])}"><summary>${esc(L.agplMetni)}</summary><div class="lisans-metni"></div></details>
    ${gruplar.map((g) => `<h3>${esc(grupBasligi(g!.id))}</h3>
      ${g!.id === 'gelistirme' ? `<p class="alt">${esc(L.gelistirmeNot)}</p>` : ''}
      <ul class="bilesenler">${g!.bilesenler.map((b, i) => bilesenHtml(b, g!.id, i)).join('')}</ul>`).join('')}
    <form method="dialog"><button class="dugme ikincil tam">${esc(M.genel.kapat)}</button></form>`
  d.querySelectorAll('details').forEach((x) => x.addEventListener('toggle', () => { if (x.open) void metniGoster(x) }))
  document.body.appendChild(d)
  d.showModal()
  d.addEventListener('close', () => d.remove())
  return d
}
