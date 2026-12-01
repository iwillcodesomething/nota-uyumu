// Web oynatıcı ekranları: Kitaplık → Eser → Çalışma → Sonuç. Çerçevesiz, sade DOM.
import { Calisma, DokunTempo, esnet, notaOzeti, perdeAdi } from './core'
import * as db from './db'
import type { Ayarlar, EserKaydi } from './db'
import { kartCiz, kartPaylas } from './kart'
import { PaketHatasi, paketiAc } from './paket'
import { MikrofonIzniYok, Oturum, gecikmeOlc, sesCoz, sesHazirla } from './ses'
import yeniliklerMetni from '../../app/src/main/assets/yenilikler.txt?raw'

const KAYNAK = 'https://github.com/iwillcodesomething/nota-uyumu'
const app = () => document.getElementById('app')!

interface Ozet {
  baslik: string; besteci: string | null; tempo: number; kayittan: boolean; sure: number
  olculer: string[]; partiler: Array<{ id: string; ad: string; aralik: string; notaSayisi: number; eslik?: boolean }>
}
interface Rapor {
  parti: string; genel: number; olculer: Array<{ sira: number; etiket: string; dogruluk: number }>
  zor: Array<{ sira: number; etiket: string; dogruluk: number }>; egilimCent: number | null; egilimMetni: string | null
  sesliOran: number; notaSayisi: number; degerlendirilenOran?: number; puanGosterilir?: boolean
}

let ayarlar: Ayarlar = { ...db.VARSAYILAN_AYARLAR }
/** Açık eser için seçimler */
let secim: { eser: EserKaydi; ozet: Ozet; parti: string; ilk: number; son: number } | null = null
let oturum: Oturum | null = null
let sonRapor: Rapor | null = null
let sonYeniRekor = false

// ------------------------------------------------------------------ yardımcılar

function esc(s: string | null | undefined): string {
  return (s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]!)
}

let bildirimZaman = 0
/** Sorun raporu için son iletiler ve yakalanmamış hatalar (yalnız bu cihazda, paylaşılırsa görünür). */
const sonIletiler: string[] = []
function iletiEkle(m: string) { sonIletiler.push(m); if (sonIletiler.length > 15) sonIletiler.shift() }
window.addEventListener('error', (e) => iletiEkle(`Hata: ${e.message} (${(e.filename || '').split('/').pop()}:${e.lineno})`))
window.addEventListener('unhandledrejection', (e) => iletiEkle(`Hata: ${String((e.reason as Error)?.message ?? e.reason)}`))

export function bildir(mesaj: string) {
  iletiEkle(mesaj)
  const b = document.getElementById('bildirim')!
  b.textContent = mesaj
  b.classList.add('goster')
  clearTimeout(bildirimZaman)
  bildirimZaman = window.setTimeout(() => b.classList.remove('goster'), 4500)
}

function ekran(ad: string, html: string) {
  document.body.dataset.ekran = ad
  app().innerHTML = html
  window.scrollTo(0, 0)
}

const $ = <T extends HTMLElement = HTMLElement>(sel: string) => app().querySelector<T>(sel)!
const on = (sel: string, ev: string, fn: (e: Event) => void) => app().querySelector(sel)?.addEventListener(ev, fn)

function sureMetni(sn: number) {
  const s = Math.round(sn)
  return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`
}

const renk = (a: number) => (a >= 0.8 ? 'var(--dogru)' : a >= 0.55 ? 'var(--yakin)' : 'var(--uzak)')

async function enIyi(): Promise<Record<string, number>> { return db.oku('en-iyi', {} as Record<string, number>) }

function ayarKaydet() { void db.yaz('ayarlar', ayarlar) }

function standalone(): boolean {
  return window.matchMedia?.('(display-mode: standalone)').matches || (navigator as Navigator & { standalone?: boolean }).standalone === true
}

function ios(): boolean {
  return /iPad|iPhone|iPod/.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1)
}

// ------------------------------------------------------------------ kitaplık

export async function kitaplik() {
  oturum?.durdur(); oturum = null
  const list = await db.eserler()
  ekran('kitaplik', `
    <h1>Nota Uyumu</h1>
    <p class="alt">Partini dinle, söyle, nerede kaydığını gör.</p>
    <label class="dugme birincil tam" for="paket-sec" style="margin-top:var(--b3)">Koro Paketi aç</label>
    <!-- accept verilmez: iPhone tanımadığı uzantıyı (.notauyumu, .nuk) "accept" listesinde gri gösterip seçtirmez -->
    <input id="paket-sec" class="gorunmez" type="file" aria-label="Koro Paketi dosyası seç">
    <p class="alt">Gruptaki, adı .notauyumu (eski paketlerde .nuk) ile biten dosyayı seç.</p>
    <h2 class="ara">Eserlerin</h2>
    ${list.length === 0 ? `<p class="alt">Henüz eser yok. Bir Koro Paketi aç${location.protocol !== 'file:' ? ' ya da örnek eserle dene.</p><button class="dugme ikincil" id="ornek">Örnek eseri aç</button>' : '.</p>'}` : ''}
    <div class="liste" id="eserler">
      ${list.map((e) => `
        <button class="satir-btn eser" data-id="${esc(e.id)}">
          <span class="bilgi"><div class="ad">${esc(e.baslik)}</div>
          <div class="alt">${esc([e.paketBaslik, e.besteci].filter(Boolean).join(', '))}</div></span>
          <span class="ok" aria-hidden="true"><svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 5l7 7-7 7"/></svg></span>
        </button>`).join('')}
    </div>
    <details>
      <summary>Gruptan gelen dosyayı nasıl açarım?</summary>
      ${ios() ? `<ol class="adimlar">
        <li>WhatsApp'ta adı .notauyumu (ya da .nuk) ile biten dosyaya dokun. "Önizleme yok" görmen normal.</li>
        <li>Sağ üstteki paylaş simgesine dokun, listeden <b>Dosyalar'a Kaydet</b>'i seç, <b>Kaydet</b> de.</li>
        <li>Bu sayfaya dön, <b>Koro Paketi aç</b>'a dokun. Açılan pencerede <b>Göz At</b>'a geç, dosyayı İndirilenler ya da iPhone'umda altında bul ve dokun.</li>
      </ol>` :
        `<ol class="adimlar">
        <li>WhatsApp'ta adı .notauyumu (ya da .nuk) ile biten dosyayı indir.</li>
        <li>Bu sayfada <b>Koro Paketi aç</b>'a dokun, İndirilenler'den ya da WhatsApp klasöründen dosyayı seç.</li>
        <li>Telefonunda Nota Uyumu uygulaması yüklüyse dosyaya dokunup doğrudan "Nota Uyumu ile aç" da diyebilirsin.</li>
      </ol>`}
      ${!standalone() ? `<p>${ios() ? `Safari'de paylaş simgesinden Ana Ekrana Ekle'yi seç.` : `Tarayıcı menüsünden Ana ekrana ekle'yi seç.`} Bir kez açtıktan sonra internet olmadan da çalışır.</p>` : ''}
    </details>
    <p class="gizlilik">Kaydın telefonundan çıkmaz. Söylediğin yalnız bu cihazda değerlendirilir, eserler de yalnız burada saklanır.</p>
    <p class="gizlilik">Açık kaynak, GNU AGPL-3.0. <a href="${KAYNAK}" target="_blank" rel="noopener">Kaynak kodu</a>, <a href="#" id="lisanslar">lisanslar</a></p>
    <p class="gizlilik">Sürüm ${__SURUM__}. <a href="#" id="yenilikler">Yenilikler</a>, <a href="#" id="sorun">sorun bildir</a></p>
  `)
  on('#paket-sec', 'change', async (ev) => {
    const f = (ev.target as HTMLInputElement).files?.[0]
    if (f) await paketYukle(f)
  })
  on('#ornek', 'click', async () => {
    try {
      const r = await fetch('./ornek.nuk')
      if (!r.ok) throw new Error()
      await paketYukle(new File([await r.arrayBuffer()], 'ornek.nuk'))
    } catch { bildir('Örnek paket bulunamadı.') }
  })
  app().querySelectorAll<HTMLButtonElement>('.eser').forEach((b) => b.addEventListener('click', () => eserAc(b.dataset.id!)))
  on('#yenilikler', 'click', (e) => { e.preventDefault(); yenilikleriGoster() })
  on('#sorun', 'click', (e) => { e.preventDefault(); void sorunBildir(list.length) })
  on('#lisanslar', 'click', async (e) => {
    e.preventDefault()
    let metin = 'Lisans metni okunamadı.'
    try { metin = await (await fetch('./lisanslar.txt')).text() } catch { /* çevrimdışı ve önbellekte yok */ }
    const d = document.createElement('dialog')
    d.innerHTML = `<h2>Açık kaynak lisanslar</h2><pre class="lisans">${esc(metin)}</pre><form method="dialog"><button class="dugme ikincil tam">Kapat</button></form>`
    document.body.appendChild(d); d.showModal(); d.addEventListener('close', () => d.remove())
  })
}

function metinPenceresi(baslik: string, metin: string, ek = '') {
  const d = document.createElement('dialog')
  d.innerHTML = `<h2>${esc(baslik)}</h2><pre class="lisans">${esc(metin)}</pre>${ek}<form method="dialog"><button class="dugme ikincil tam">Kapat</button></form>`
  document.body.appendChild(d); d.showModal(); d.addEventListener('close', () => d.remove())
  return d
}

function yenilikleriGoster() { metinPenceresi('Yenilikler', yeniliklerMetni) }

function sorunRaporu(eserSayisi: number): string {
  return [
    'Nota Uyumu sorun raporu (web)',
    `Tarih: ${new Date().toLocaleString('tr-TR')}`,
    `Sürüm: ${__SURUM__}`,
    `Tarayıcı: ${navigator.userAgent}`,
    `Ekran: ${document.body.dataset.ekran ?? '?'}, ${innerWidth}×${innerHeight}, kitaplıkta ${eserSayisi} eser, ${standalone() ? 'ana ekrandan' : 'tarayıcıdan'}`,
    '', 'Son iletiler:', ...(sonIletiler.length ? sonIletiler.map((m) => '- ' + m) : ['(yok)']),
    '', 'Ne yapıyordun? (buraya bir iki cümle yaz)',
  ].join('\n')
}

async function sorunBildir(eserSayisi: number) {
  const metin = sorunRaporu(eserSayisi)
  const d = metinPenceresi('Sorun raporu', metin, '<p class="alt">Ses kaydın bu rapora girmez.</p><button class="dugme birincil tam" id="rapor-paylas">Paylaş</button>')
  d.querySelector('#rapor-paylas')!.addEventListener('click', async () => {
    try {
      if (navigator.share) await navigator.share({ title: 'Nota Uyumu sorun raporu', text: metin })
      else { await navigator.clipboard.writeText(metin); bildir(`Rapor panoya kopyalandı; WhatsApp'a yapıştırabilirsin.`) }
    } catch { /* kullanıcı paylaşımı kapattı */ }
  })
}

export async function paketYukle(f: File) {
  try {
    const { baslik, eserler } = paketiAc(new Uint8Array(await f.arrayBuffer()))
    for (const e of eserler) await db.eserKaydet(e)
    void db.kaliciDepolamaIste()
    bildir(eserler.length === 1 ? `${baslik} açıldı.` : `${baslik} açıldı: ${eserler.length} eser.`)
    if (eserler.length === 1) await eserAc(eserler[0].id)
    else await kitaplik()
  } catch (e) {
    bildir(e instanceof PaketHatasi ? e.message : 'Paket açılamadı. Dosya bozuk olabilir; şeften yeniden göndermesini iste.')
  }
}

// ------------------------------------------------------------------ eser

export async function eserAc(id: string) {
  const e = await db.eser(id)
  if (!e) { bildir('Eser bulunamadı.'); return kitaplik() }
  const ozet = JSON.parse(notaOzeti(e.nota)) as Ozet
  const sonParti = await db.oku<string | null>('son-parti|' + id, null)
  const sesler = ozet.partiler.filter((p) => !p.eslik)
  const parti = sesler.find((p) => p.id === sonParti)?.id ?? (sesler[0] ?? ozet.partiler[0]).id
  if (!secim || secim.eser.id !== id) secim = { eser: e, ozet, parti, ilk: 1, son: ozet.olculer.length }
  else secim = { ...secim, eser: e, ozet }
  await eserEkrani()
}

async function eserEkrani() {
  const s = secim!
  const o = s.ozet
  const rekor = await enIyi()
  const bpm = Math.round(o.tempo * ayarlar.tempo / 100)
  const sesVar = !!s.eser.ses
  const tumu = s.ilk === 1 && s.son === o.olculer.length
  ekran('eser', `
    <div class="ust"><button class="geri" id="geri" aria-label="Eserlere dön"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M15 5l-7 7 7 7"/></svg></button></div>
    <h1 class="sayfa">${esc(o.baslik)}</h1>
    <p class="alt">${esc([o.besteci, `${o.olculer.length} ölçü`, o.tempo > 0 && !o.kayittan ? `${Math.round(o.tempo)} vuruş/dk` : null, sureMetni(o.sure)].filter(Boolean).join(', '))}</p>
    <h2 class="ara">Partin</h2>
    <div class="liste" role="radiogroup" aria-label="Parti">
      ${o.partiler.filter((p) => !p.eslik).map((p) => {
        const r = rekor[s.eser.id + '|' + p.id]
        return `<button class="satir-btn parti" role="radio" aria-checked="${p.id === s.parti}" data-parti="${esc(p.id)}">
          <span class="isaret" aria-hidden="true"></span><span class="bilgi"><div class="ad">${esc(p.ad)}</div><div class="alt">${esc(p.aralik)}, ${p.notaSayisi} nota</div></span>
          ${r !== undefined ? `<span class="en-iyi"><span class="alt">en iyi</span> <span style="color:${renk(r)}">%${Math.round(r * 100)}</span></span>` : ''}
        </button>`
      }).join('')}
    </div>
    <h2 class="ara">Çalışma</h2>
    <div class="bolum">
      <label class="alan" for="tempo">Tempo <span class="deger">${o.kayittan ? (ayarlar.tempo === 100 ? 'kayıttaki gibi' : `kaydın %${ayarlar.tempo} hızı`) : `%${ayarlar.tempo}${o.tempo > 0 ? `, ${bpm} vuruş/dk` : ''}`}</span></label>
      <input id="tempo" type="range" min="40" max="130" step="5" value="${ayarlar.tempo}">
      ${o.kayittan ? '<p class="alt">Notalar, şerit ve puanlama çalışma sesinin zamanlamasını izler; yavaşlamalar ve duraklamalar da buna dahil.</p>' : `<button class="dugme yalin" id="dokun-tempo">Tempoyu dokunarak ver</button>`}
      ${o.olculer.length > 1 ? `
      <label class="alan">Ölçüler <span class="deger">${tumu ? `hepsi, ${esc(o.olculer[0])}–${esc(o.olculer[o.olculer.length - 1])}` : `${esc(o.olculer[s.ilk - 1])}–${esc(o.olculer[s.son - 1])}`}</span></label>
      <div class="iki">
        <select id="ilk" aria-label="İlk ölçü">${o.olculer.map((l, i) => `<option value="${i + 1}" ${i + 1 === s.ilk ? 'selected' : ''}>${esc(l)}</option>`).join('')}</select>
        <span aria-hidden="true" style="flex:0">–</span>
        <select id="son" aria-label="Son ölçü">${o.olculer.map((l, i) => `<option value="${i + 1}" ${i + 1 === s.son ? 'selected' : ''}>${esc(l)}</option>`).join('')}</select>
      </div>` : ''}
      <label class="alan">Ne kadar titiz?</label>
      <div class="secim" role="group" aria-label="Tolerans">
        ${[[50, 'Rahat'], [35, 'Normal'], [20, 'Titiz']].map(([c, ad]) => `<button data-tol="${c}" aria-pressed="${ayarlar.tolerans === c}">${ad} ±${c}¢</button>`).join('')}
      </div>
    </div>
    <h2 class="ara">Ses</h2>
    <div class="bolum">
      <label class="alan" for="kendi">Kendi partin <span class="deger">${duzey(ayarlar.kendi)}</span></label>
      <input id="kendi" type="range" min="0" max="1" step="0.05" value="${ayarlar.kendi}">
      <label class="alan" for="diger">Diğer partiler <span class="deger">${duzey(ayarlar.diger)}</span></label>
      <input id="diger" type="range" min="0" max="1" step="0.05" value="${ayarlar.diger}">
      ${o.partiler.some((p) => p.eslik) ? `<label class="alan" for="piyano">Piyano eşliği <span class="deger">${duzey(ayarlar.piyano)}</span></label>
      <input id="piyano" type="range" min="0" max="1" step="0.05" value="${ayarlar.piyano}">` : ''}
      ${sesVar ? `<label class="alan" for="eslik">Çalışma sesi <span class="deger">${duzey(ayarlar.eslik)}${ayarlar.tempo !== 100 ? `, %${ayarlar.tempo} hızda, perdesi korunur` : ''}</span></label>
      <input id="eslik" type="range" min="0" max="1" step="0.05" value="${ayarlar.eslik}">` : ''}
      ${!o.kayittan ? anahtar('metronom', 'Metronom', ayarlar.metronom) : ''}
      ${anahtar('oktav', 'Oktav farkını affet (ör. erkek, kadın partisini çalışırken)', ayarlar.oktavAffet)}
      ${anahtar('kulaklik', 'Kulaklık takılı', ayarlar.kulaklik)}
      <p class="alt">Kulaklık yoksa söylerken kendi partin çalmaz; mikrofon yalnız seni duysun. Kablolu kulaklıkla ölçüm daha doğru olur.</p>
      <details><summary>Gecikme ayarı</summary>
        <label class="alan" for="gecikme">Gecikme <span class="deger">${ayarlar.gecikmeMs} ms</span></label>
        <input id="gecikme" type="range" min="0" max="400" step="10" value="${ayarlar.gecikmeMs}">
        <p class="alt">Kulaklığı çıkar, telefonu sessiz bir odada bırak ve Ölç'e dokun: birkaç saniye kısa bipler çalar, mikrofon ne kadar geç duyduğunu ölçer.</p>
        <button class="dugme ikincil" id="gecikme-olc">Gecikmeyi ölç</button>
        <p class="alt">Çizgin notalardan hep sonra geliyorsa artır, önce geliyorsa azalt. Bluetooth kulaklıkta çoğu zaman 250–350 ms uyar.</p>
      </details>
    </div>
    <p><button class="dugme yalin" id="sil" style="color:var(--uzak);padding:0">Eseri bu cihazdan sil</button></p>
    <div class="alt-cubuk"><div class="ic">
      <button class="dugme ikincil" id="dinle">Dinle</button>
      <button class="dugme birincil" id="soyle">Söyle</button>
    </div></div>
  `)
  on('#geri', 'click', () => { secim = null; void kitaplik() })
  on('#sil', 'click', async () => {
    if (!confirm(`${o.baslik} bu cihazdan silinsin mi? Skorların da silinir.`)) return
    await db.eserSil(s.eser.id); secim = null; bildir('Eser silindi.'); await kitaplik()
  })
  app().querySelectorAll<HTMLButtonElement>('.parti').forEach((b) => b.addEventListener('click', () => {
    s.parti = b.dataset.parti!; void db.yaz('son-parti|' + s.eser.id, s.parti); void eserEkrani()
  }))
  const aralik = (id: string, fn: (v: number) => void) => on(id, 'change', (e) => { fn(Number((e.target as HTMLInputElement).value)); ayarKaydet(); void eserEkrani() })
  aralik('#tempo', (v) => { ayarlar.tempo = v })
  const dt = new DokunTempo()
  on('#dokun-tempo', 'click', (e) => {
    const bpm = dt.dokun(performance.now() / 1000)
    const b = e.currentTarget as HTMLButtonElement
    if (isNaN(bpm)) { b.textContent = `Dokunmaya devam et (${dt.sayi})`; return }
    if (o.tempo > 0) ayarlar.tempo = Math.min(130, Math.max(40, Math.round(bpm / o.tempo * 20) * 5))
    b.textContent = `${Math.round(bpm)} vuruş/dk, tempo %${ayarlar.tempo}`
    ayarKaydet()
    const r = document.querySelector<HTMLInputElement>('#tempo'); if (r) r.value = String(ayarlar.tempo)
  })
  aralik('#kendi', (v) => { ayarlar.kendi = v })
  aralik('#diger', (v) => { ayarlar.diger = v })
  aralik('#piyano', (v) => { ayarlar.piyano = v })
  aralik('#eslik', (v) => { ayarlar.eslik = v })
  aralik('#gecikme', (v) => { ayarlar.gecikmeMs = v })
  on('#gecikme-olc', 'click', async () => {
    const d = $<HTMLButtonElement>('#gecikme-olc'); d.disabled = true; d.textContent = 'Dinliyor…'
    try {
      const ms = await gecikmeOlc()
      if (ms < 0) bildir('Ölçülemedi: bipler net duyulmadı. Kulaklığı çıkar, sesi aç, sessiz bir yerde yeniden dene.')
      else {
        ayarlar.gecikmeMs = Math.round(ms / 10) * 10; ayarKaydet()
        bildir(`Gecikme ${ms} ms ölçüldü ve ayarlandı.`); return eserEkrani()
      }
    } catch (e) { bildir(e instanceof MikrofonIzniYok ? 'Ölçüm için mikrofon izni gerekli. Adres çubuğundaki kilit simgesinden mikrofona izin ver.' : (e as Error).message) }
    d.disabled = false; d.textContent = 'Gecikmeyi ölç'
  })
  on('#ilk', 'change', (e) => { s.ilk = Number((e.target as HTMLSelectElement).value); if (s.son < s.ilk) s.son = s.ilk; void eserEkrani() })
  on('#son', 'change', (e) => { s.son = Number((e.target as HTMLSelectElement).value); if (s.ilk > s.son) s.ilk = s.son; void eserEkrani() })
  app().querySelectorAll<HTMLButtonElement>('[data-tol]').forEach((b) => b.addEventListener('click', () => { ayarlar.tolerans = Number(b.dataset.tol); ayarKaydet(); void eserEkrani() }))
  const anahtarBagla = (id: string, fn: (v: boolean) => void) => on('#' + id, 'change', (e) => { fn((e.target as HTMLInputElement).checked); ayarKaydet() })
  anahtarBagla('metronom', (v) => { ayarlar.metronom = v })
  anahtarBagla('oktav', (v) => { ayarlar.oktavAffet = v })
  anahtarBagla('kulaklik', (v) => { ayarlar.kulaklik = v })
  on('#dinle', 'click', () => void calis(true))
  on('#soyle', 'click', () => void calis(false))
}

function duzey(g: number) { return g <= 0.01 ? 'Kapalı' : `%${Math.round(g * 100)}` }
function anahtar(id: string, ad: string, acik: boolean) {
  return `<label class="anahtar" for="${id}"><span>${ad}</span><input type="checkbox" role="switch" id="${id}" ${acik ? 'checked' : ''}></label>`
}

// ------------------------------------------------------------------ çalışma

interface Canli { t: number; midi: number; derece: number }

/** Kaydı perdesi korunarak yavaşlatır; eser ve tempo başına bir kez hesaplanır. */
const esnetmeOnbellegi = new Map<string, AudioBuffer>()
async function esnetilmis(id: string, kayit: AudioBuffer, tempo: number): Promise<AudioBuffer> {
  const anahtar = `${id}|${tempo}`
  const var_ = esnetmeOnbellegi.get(anahtar)
  if (var_) return var_
  bildir(`Çalışma sesi %${tempo} hıza ayarlanıyor…`)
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

async function calis(dinle: boolean) {
  const s = secim!
  // Ses bağlamı dokunuşun içinde başlatılmalı (iOS)
  try { await sesHazirla() } catch { bildir('Ses başlatılamadı. Sayfayı yenileyip yeniden dene.'); return }
  const calisma = new Calisma(s.eser.nota, s.parti, ayarlar.tempo, s.ilk, s.son, ayarlar.tolerans, ayarlar.oktavAffet)
  const hoparlor = !dinle && !ayarlar.kulaklik
  let eslik: AudioBuffer | null = null
  if (s.eser.ses && ayarlar.eslik > 0 && !hoparlor) {
    try {
      eslik = await sesCoz(s.eser.ses.veri)
      if (ayarlar.tempo !== 100) eslik = await esnetilmis(s.eser.id, eslik, ayarlar.tempo)
    } catch { bildir('Çalışma sesi bu tarayıcıda açılamadı; yerine notalardan üretilen ses çalacak.') }
  }
  // Ek görev 3 §4: ayrı parti kayıtları. Dinlerken ve kulaklıkla söylerken kendi partin de kendi kaydından çalar;
  // hoparlörle söylerken kendi kaydın çalmaz, öbür partiler gerçek kayıtlarından çalar.
  const partiKayitlari: Array<{ parti: string; buf: AudioBuffer; duzey: number; kayma: number }> = []
  for (const p of s.eser.partiSesleri ?? []) {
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
  let sonCent = NaN
  const notalar = calisma.notalar()
  const olculer = JSON.parse(calisma.olculer()) as Array<[number, number, string]>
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
    hoparlorDurumu: (durum, yok) => {
      puanYok = yok
      if (yok) puanNedeni = durum.startsWith('Ses yolu') ? `${durum}.` : ''
      const el = document.getElementById('durum')
      if (el) el.textContent = hoparlor ? `Hoparlör modu: ${durum.replace(/\.$/, '')}. Kendi partin çalmaz.` : durum
    },
    olcum: (t, midi, guv = true) => {
      const d = calisma.ornekEkleG(t, midi, guv)
      canli.push({ t, midi: calisma.gosterilenMidi, derece: d })
      if (canli.length > 4000) canli.splice(0, 1000)
      sonCent = calisma.sonCent
    },
  })
  oturum?.durdur()
  oturum = yeni
  const partiAdi = s.ozet.partiler.find((p) => p.id === s.parti)?.ad ?? ''
  ekran('calisma', `
    <div class="ust"><button class="geri" id="geri" aria-label="Durdur ve geri dön"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M15 5l-7 7 7 7"/></svg></button>
      <div class="bosluk"><h1 class="ust-baslik">${esc(partiAdi)}</h1><div class="alt">${dinle ? 'Dinliyorsun' : 'Söylüyorsun'}${ayarlar.tempo !== 100 ? `, %${ayarlar.tempo} hız` : ''}</div></div>
      <div class="alt" id="olcu" aria-live="off"></div></div>
    <div class="geri-sayim" id="sayim" aria-live="assertive"></div>
    <canvas class="serit" id="serit" aria-label="Kayan porte: hedef notalar ve senin sesin"></canvas>
    <div class="gosterge"><span class="alt" id="durum">${dinle ? 'Kendi partin önde çalıyor.' : hoparlor ? 'Hoparlör modu: ses ayarlanıyor… Kısa bir tarama sesi duyacaksın.' : ''}</span><span class="cent" id="cent" aria-live="off"></span></div>
    <div class="ilerleme"><div id="ilerleme"></div></div>
    <div class="alt-cubuk"><div class="ic"><button class="dugme ${dinle ? 'ikincil' : 'birincil'}" id="bitir">${dinle ? 'Durdur' : 'Bitir'}</button></div></div>
  `)
  on('#geri', 'click', () => { yeni.durdur(); oturum = null; void eserEkrani() })
  on('#bitir', 'click', () => bitir(true))
  try {
    await yeni.baslat()
  } catch (e) {
    yeni.durdur(); oturum = null
    const ad = (e as Error).name
    bildir(ad === 'NotAllowedError' ? 'Mikrofon izni verilmedi. Tarayıcının adres çubuğundaki kilit simgesinden mikrofona izin ver, sonra yeniden dene.'
      : ad === 'NotFoundError' ? 'Mikrofon bulunamadı. Kulaklığın mikrofonunu tak ya da telefonun kendi mikrofonunu dene.'
      : (e as Error).message || 'Başlatılamadı. Sayfayı yenileyip yeniden dene.')
    return eserEkrani()
  }
  ;(window as unknown as { __nuTestBasladi?: (b: unknown) => void }).__nuTestBasladi?.({
    t0: yeni.baslangicZamani, kayma: calisma.oynatmaKaymasi, notalar: Array.from(notalar), dinle,
  })

  const canvas = $<HTMLCanvasElement>('#serit')
  const g = canvas.getContext('2d')!
  let lo = Infinity, hi = -Infinity
  for (let i = 0; i < notalar.length; i += 4) { lo = Math.min(lo, notalar[i + 2]); hi = Math.max(hi, notalar[i + 2]) }
  if (!isFinite(lo)) { lo = 55; hi = 67 }
  lo -= 3; hi += 3
  let bitirildi = false
  const css = getComputedStyle(document.documentElement)
  const R = (ad: string) => css.getPropertyValue('--' + ad).trim()
  const renkler = { porte: R('porte'), cizgi: R('cizgi'), hedef: R('hedef'), vurgu: R('vurgu'), metin: R('metin'), soluk: R('soluk'), dogru: R('dogru'), yakin: R('yakin'), uzak: R('uzak') }

  function bitir(elle: boolean) {
    if (bitirildi) return
    bitirildi = true
    const son = yeni.eserZamani()
    yeni.durdur(); oturum = null
    if (dinle) return void eserEkrani()
    if (puanYok) { bildir(puanNedeni || 'Bu ortamda güvenilir puan verilemedi. Puan için kulaklık tak ya da sesi kıs.'); return void eserEkrani() }
    if (son - calisma.baslangic < 1.5 || calisma.ornekSayisi === 0) {
      bildir('Değerlendirmek için biraz daha uzun söyle.')
      return void eserEkrani()
    }
    void sonucHesapla(calisma, elle ? son : calisma.bitis)
  }

  const ciz = () => {
    if (bitirildi || oturum !== yeni) return
    const now = yeni.eserZamani()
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
    // ölçü çizgileri
    g.strokeStyle = renkler.cizgi; g.lineWidth = 1
    for (const [b] of olculer) { const xx = x(b); if (xx >= 0 && xx <= W) { g.beginPath(); g.moveTo(xx, 0); g.lineTo(xx, H); g.stroke() } }
    // hedef notalar
    for (let i = 0; i < notalar.length; i += 4) {
      const st = notalar[i], du = notalar[i + 1], m = notalar[i + 2]
      if (st > now + sonra || st + du < now - once) continue
      const x0 = x(st), x1 = x(st + du)
      g.fillStyle = st <= now && now < st + du ? renkler.vurgu : renkler.hedef
      g.globalAlpha = 0.85
      g.beginPath(); g.roundRect(x0, y(m) - satir * 0.45, Math.max(4, x1 - x0 - 2), satir * 0.9, 5); g.fill()
      g.globalAlpha = 1
      g.fillStyle = renkler.metin; g.fillText(perdeAdi(m), x0 + 3, y(m) - satir * 0.5 - 3)
    }
    // söylenen perde
    for (const c of canli) {
      if (c.t < now - once || isNaN(c.midi)) continue
      g.fillStyle = c.derece === 0 ? renkler.dogru : c.derece === 1 ? renkler.yakin : c.derece === 2 ? renkler.uzak : renkler.soluk
      g.beginPath(); g.arc(x(c.t), y(c.midi), 3, 0, Math.PI * 2); g.fill()
    }
    // şimdi çizgisi
    g.strokeStyle = renkler.metin; g.lineWidth = 2
    g.beginPath(); g.moveTo(x(now), 0); g.lineTo(x(now), H); g.stroke()

    const sayim = $('#sayim')
    if (now < calisma.baslangic) {
      const vurus = yeni.onSayimSn > 0 ? yeni.onSayimSn / Math.max(1, Math.round(yeni.onSayimSn / 0.5)) : 0.5
      sayim.textContent = String(Math.max(1, Math.ceil((calisma.baslangic - now) / Math.max(0.2, vurus))))
    } else sayim.textContent = ''
    $('#olcu').textContent = now >= calisma.baslangic ? `Ölçü ${calisma.olcuEtiketi(now)}` : ''
    const cent = $('#cent')
    if (!dinle && !isNaN(sonCent)) {
      cent.textContent = `${sonCent >= 0 ? '+' : '−'}${Math.abs(Math.round(sonCent))}¢`
      cent.style.color = Math.abs(sonCent) <= ayarlar.tolerans ? 'var(--dogru)' : Math.abs(sonCent) <= ayarlar.tolerans * 2 ? 'var(--yakin)' : 'var(--uzak)'
    } else cent.textContent = ''
    $('#ilerleme').style.width = `${yeni.ilerleme() * 100}%`
    if (yeni.bitti || now > calisma.bitis + 0.4) return bitir(false)
    requestAnimationFrame(ciz)
  }
  requestAnimationFrame(ciz)
}

// ------------------------------------------------------------------ sonuç

async function sonucHesapla(calisma: Calisma, bitisAni: number) {
  const s = secim!
  const r = JSON.parse(calisma.degerlendir(bitisAni)) as Rapor
  if (r.puanGosterilir === false) {
    bildir(`Notaların yalnız %${Math.round((r.degerlendirilenOran ?? 0) * 100)}'i hoparlör yüzünden güvenle değerlendirilebildi; puan verilmedi. Puan için kulaklık tak.`)
    return void eserEkrani()
  }
  sonRapor = r
  sonYeniRekor = false
  const tumu = s.ilk === 1 && s.son === s.ozet.olculer.length
  if (tumu && r.notaSayisi > 0) {
    const rekor = await enIyi()
    const k = s.eser.id + '|' + s.parti
    if ((rekor[k] ?? -1) < r.genel) { rekor[k] = r.genel; await db.yaz('en-iyi', rekor); sonYeniRekor = true }
  }
  sonucEkrani()
}

function sonucEkrani() {
  const r = sonRapor!, s = secim!
  const pct = Math.round(r.genel * 100)
  const C = 2 * Math.PI * 88
  const zor = r.zor
  const aralikMetni = zor.length === 0 ? '' : (() => {
    const a = Math.min(...zor.map((m) => m.sira)), b = Math.max(...zor.map((m) => m.sira))
    return a === b ? `${s.ozet.olculer[a - 1]}. ölçü` : `${s.ozet.olculer[a - 1]}–${s.ozet.olculer[b - 1]}. ölçüler`
  })()
  const temiz = r.olculer.filter((m) => m.dogruluk >= 0.8).length
  ekran('sonuc', `
    <div class="ust"><button class="geri" id="geri" aria-label="Esere dön"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M15 5l-7 7 7 7"/></svg></button><h1 class="bosluk ust-baslik">${esc(r.parti)}</h1></div>
    <p class="yuzde" id="yuzde"><span class="gorunmez">Genel sonuç: </span>%${pct}</p>
    <p>${esc(hukum(r.genel))} ${r.olculer.length ? `${r.olculer.length} ölçünün ${temiz} tanesinde perde yerindeydi.` : ''}</p>
    ${sonYeniRekor ? `<p style="color:var(--vurgu);font:var(--etiket)">Bu partideki en iyi sonucun.</p>` : ''}
    ${r.egilimMetni ? `<div class="not-kutusu">${esc(r.egilimMetni)}</div>` : ''}
    ${(r.degerlendirilenOran ?? 1) < 0.999 ? `<div class="not-kutusu">Hoparlör yüzünden notaların %${Math.round(100 - (r.degerlendirilenOran ?? 1) * 100)}'i güvenle değerlendirilemedi. Puan yalnız değerlendirilen %${Math.round((r.degerlendirilenOran ?? 1) * 100)}'ten hesaplandı. Tam değerlendirme için kulaklık tak.</div>` : ''}
    ${r.sesliOran < 0.45 ? `<div class="not-kutusu">Mikrofon seni notaların yalnız %${Math.round(r.sesliOran * 100)}'inde duydu. Telefonu biraz yaklaştır ya da daha gür söyle.</div>` : ''}
    <h2 class="ara">Ölçüler</h2>
    <div class="olcu-seridi">${r.olculer.map((m) => `<button class="olcu" data-sira="${m.sira}" aria-label="Ölçü ${esc(m.etiket)}: yüzde ${Math.round(m.dogruluk * 100)}. Yalnız bu ölçüyü çalış"><span class="karo" style="background:color-mix(in srgb, ${renk(m.dogruluk)} 10%, var(--yuzey));color:${renk(m.dogruluk)}">${Math.round(m.dogruluk * 100)}</span><small>${esc(m.etiket)}</small></button>`).join('')}</div>
    <p class="alt">Bir ölçüye dokun, yalnız onu çalış.</p>
    ${zor.length ? `<button class="dugme ikincil tam" id="zor">Zor yerleri çalış: ${esc(aralikMetni)}</button>` : ''}
    <p><button class="dugme ikincil tam" id="paylas">Sonucumu şefe gönder</button></p>
    <p class="gizlilik">Şefe yalnız sonuç kartı gider; ses kaydın telefonunda kalır.</p>
    <div class="alt-cubuk"><div class="ic"><button class="dugme birincil" id="tekrar">Tekrar söyle</button></div></div>
  `)
  on('#geri', 'click', () => void eserEkrani())
  on('#tekrar', 'click', () => void calis(false))
  app().querySelectorAll<HTMLButtonElement>('.olcu').forEach((b) => b.addEventListener('click', () => {
    const k = Number(b.dataset.sira); s.ilk = k; s.son = k; void eserEkrani()
  }))
  on('#zor', 'click', () => {
    s.ilk = Math.min(...zor.map((m) => m.sira)); s.son = Math.max(...zor.map((m) => m.sira)); void eserEkrani()
  })
  on('#paylas', 'click', async () => {
    const parti = s.ozet.partiler.find((p) => p.id === s.parti)?.ad ?? r.parti
    const tumu = s.ilk === 1 && s.son === s.ozet.olculer.length
    const kart = kartCiz({
      eser: s.ozet.baslik, parti, aralik: tumu ? null : `Ölçü ${s.ozet.olculer[s.ilk - 1]}–${s.ozet.olculer[s.son - 1]}`,
      genel: r.genel, zor: r.zor, tarih: new Date(),
      egilim: r.egilimCent == null ? null : r.egilimCent <= -12 ? `Genelde ${Math.round(-r.egilimCent)} cent pes` : r.egilimCent >= 12 ? `Genelde ${Math.round(r.egilimCent)} cent tiz` : 'Perde ne pes ne tiz',
    })
    const metin = `${s.ozet.baslik}, ${parti}: %${pct}` + (r.zor.length ? `. Zorlandığım ölçüler: ${r.zor.map((m) => m.etiket).join(', ')}` : '')
    const sonuc = await kartPaylas(kart, metin)
    if (sonuc === 'indirildi') bildir('Sonuç kartı indirildi. WhatsApp\'tan gönderebilirsin.')
  })
}

function hukum(a: number) { return a >= 0.9 ? 'Temiz söyledin.' : a >= 0.75 ? 'İyi gidiyor.' : a >= 0.55 ? 'Yerine oturuyor.' : 'Bu bölüme biraz daha zaman ver.' }

// ------------------------------------------------------------------ başlangıç

export async function baslat() {
  const kayitli = await db.oku<Partial<Ayarlar>>('ayarlar', {})
  if ((kayitli.ayarSurumu ?? 1) < 2) delete kayitli.oktavAffet // K-018: oktav varsayılanı artık "hata"
  ayarlar = { ...db.VARSAYILAN_AYARLAR, ...kayitli, ayarSurumu: 2 }
  await kitaplik()
  // Sürüm değiştiyse Yenilikler bir kez gösterilir (ilk kurulumda değil: o zaman söylenecek yenilik yok)
  const gorulen = await db.oku<string | null>('gorulenSurum', null)
  if (gorulen !== __SURUM__) {
    await db.yaz('gorulenSurum', __SURUM__)
    if (gorulen !== null || (await db.eserler()).length > 0) yenilikleriGoster()
  }
}
