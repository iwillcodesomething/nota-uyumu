// KVKK bilgilendirmesi ve onayı (docs/GOREV-4.md §0.1, docs/GIZLILIK-PLANI.md G1).
// Onay verilmeden paket açılmaz, dinleme ve mikrofon başlamaz. Onay yalnız bu tarayıcıda, sürümlü bir değerle
// saklanır; değer okunamazsa (depolama kapalı, bozuk, eski sürüm) yeniden sorulur. Sunucuya hiçbir şey gitmez.
import { M } from './metinler'

/** localStorage anahtarı ve geçerli onay sürümü. Bilgilendirme metni değişirse sürüm artırılır, herkese yeniden sorulur. */
export const ONAY_ANAHTARI = 'kvkk-onay'
export const ONAY_SURUMU = 1

/** Depolama kapalıysa bu sayfa oturumunda verilen onay bellekte tutulur (yeniden yüklenince yeniden sorulur). */
let bellekteOnay = false
/** Açık onay penceresi: aynı anda iki istek gelirse ikisi de aynı cevabı bekler. */
let bekleyen: Promise<boolean> | null = null

export function onayVar(): boolean {
  if (bellekteOnay) return true
  try { return localStorage.getItem(ONAY_ANAHTARI) === String(ONAY_SURUMU) } catch { return false }
}

function onayKaydet() {
  bellekteOnay = true
  try { localStorage.setItem(ONAY_ANAHTARI, String(ONAY_SURUMU)) } catch { /* depolama kapalı: bu oturumda geçerli */ }
}

/** Onayı geri alır; bir sonraki işlemde yeniden sorulur. */
export function onayGeriAl() {
  bellekteOnay = false
  try { localStorage.removeItem(ONAY_ANAHTARI) } catch { /* depolama kapalı */ }
}

/** Onay penceresine eklenen bölüm (Görev 6 D3: "Partin ne?" sorusu). [bagla] bölümdeki düğmelere onay verdirebilir. */
export interface OnayEki { html: string; bagla: (d: HTMLDialogElement, onayla: () => void) => void }

/**
 * Onay varsa hemen true döner. Yoksa bilgilendirme penceresini açar; "Anladım, devam et" ile true, Escape ile false.
 * gizlilikAc: "Gizlilik metnini oku" bağlantısının açtığı pencere (ui.ts'teki metin penceresi).
 * ek: pencerenin bilgilendirme metninden sonra gelen bölüm (Görev 6: parti sorusu; partiye dokunmak da onaydır).
 */
export function onayIste(gizlilikAc: () => void, ek?: OnayEki): Promise<boolean> {
  if (onayVar()) return Promise.resolve(true)
  if (bekleyen) return bekleyen
  const bu: Promise<boolean> = new Promise<boolean>((coz) => {
    const d = document.createElement('dialog')
    d.id = 'onay'
    d.className = 'onay'
    d.setAttribute('aria-modal', 'true')
    d.setAttribute('aria-labelledby', 'onay-baslik')
    d.setAttribute('aria-describedby', 'onay-govde')
    d.innerHTML = `<h2 id="onay-baslik">${M.onay.baslik}</h2>
      <p id="onay-govde">${M.onay.govde}</p>
      <p><a href="#" class="dugme yalin" style="padding:0" id="onay-gizlilik">${M.onay.gizlilikOku}</a></p>
      ${ek?.html ?? ''}
      <button class="dugme ${ek ? 'ikincil' : 'birincil'} tam" id="onay-tamam" ${ek ? '' : 'autofocus'}>${M.onay.dugme}</button>`
    let sonuc = false
    // Pencere kapandığı anda sonuçlanır: Escape'te pencere hemen kapanır ama 'close' olayı sonraki görevde gelir; o
    // arada başlayan işlem (ör. dosya seçimi) bu sorunun "hayır"ına takılmasın, kendi sorusunu açsın (Görev 5 T12).
    let bitti = false
    const bitir = () => { if (bitti) return; bitti = true; if (bekleyen === bu) bekleyen = null; coz(sonuc) }
    d.querySelector('#onay-gizlilik')!.addEventListener('click', (e) => { e.preventDefault(); gizlilikAc() })
    const onayla = () => { onayKaydet(); sonuc = true; d.close(); bitir() }
    d.querySelector('#onay-tamam')!.addEventListener('click', onayla)
    ek?.bagla(d, onayla)
    // Odak pencerede kalır: Tab ve Shift+Tab bağlantı ile düğme arasında döner
    d.addEventListener('keydown', (e) => {
      if (e.key !== 'Tab') return
      const odaklar = [...d.querySelectorAll<HTMLElement>('a[href], button')]
      const ilk = odaklar[0], son = odaklar[odaklar.length - 1]
      if (e.shiftKey && (document.activeElement === ilk || !d.contains(document.activeElement))) { e.preventDefault(); son.focus() }
      else if (!e.shiftKey && (document.activeElement === son || !d.contains(document.activeElement))) { e.preventDefault(); ilk.focus() }
    })
    d.addEventListener('cancel', () => bitir()) // Escape: pencere bu olaydan hemen sonra kapanır (engellenmiyor)
    d.addEventListener('close', () => { d.remove(); bitir() })
    document.body.appendChild(d)
    d.showModal()
    // Parti sorusu varsa odak başlıkta (pencere baştan okunur, yanlışlıkla parti seçilmez), yoksa onay düğmesinde
    const ilk = d.querySelector<HTMLElement>(ek ? '#onay-baslik' : '#onay-tamam')!
    if (ek) ilk.tabIndex = -1
    ilk.focus()
  })
  bekleyen = bu
  return bu
}
