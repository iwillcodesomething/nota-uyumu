#!/usr/bin/env node
// Görev 7 §5.1, K-083 "açık" maddesi: porte görünümünün (OSMD 3.0.0 + ortak sürücü) ilk çizim süresi ve kaydırma akıcılığı,
// dilim boyuna göre (4, 8, 16 ölçü). Kesin sayılar yalnız ölçüm kuyruğundan (makine boşken):
//   python3 scripts/olcum_kuyrugu.py ekle --tur performans --ad "v4.2 §5.1 porte ölçümü" --komut "node scripts/porte_olcum.mjs docs/olcumler/v42-porte-olcum.json"
// Ön koşul: web/src/cekirdek (./gradlew -PyerelNode :core:webCekirdek). Girdi: 672 ölçülük sentetik eser (web/tests/yardimci.ts
// uzunNota ile aynı üretim; telifsiz), Bas partisi; dilimler çekirdekteki PorteDilimi ile (Calisma.porteAyari/porteDilimi).
// Ölçülenler (PORTE_TEKRAR tekrarın ortancası; Chromium headless, 412 × 915, porte kabı 457 px; CPU 1× ve 4× yavaşlatma):
//   yukle   : kütüphane ve sürücünün yüklenip hazır olması (uygulamada eser ekranında önceden yapılır, ilk çizime girmez)
//   ilk     : sürücü kurulumundan ilk dilimin (görünür kısım) çizilmesine
//   ilkIki  : ilk iki dilimin (görünen + sonraki) çizilmesine
//   gorunur : görünür kısmın (kap yüksekliği) baştan itibaren çizili dilimlerle dolmasına; Görev 7 §5.1 "ilk çizim ≤ 1 sn"
//             ölçütü bu sayıdır (kütüphane önceden yüklü)
//   kaydirma: 4 sn boyunca her karede 10 px kaydırma (600 px/sn), yeni dilimler yolda çizilir; fps, kare süresi p95,
//             20 ms'yi aşan kare oranı
import { chromium } from '../web/node_modules/@playwright/test/index.mjs'
import fs from 'node:fs'
import path from 'node:path'

const kok = path.dirname(path.dirname(new URL(import.meta.url).pathname))
const cikti = process.argv[2]
const TEKRAR = Number(process.env.PORTE_TEKRAR || 5)
const BOYLAR = (process.env.PORTE_BOYLAR || '4,8,16').split(',').map(Number)
const YAVASLATMALAR = (process.env.PORTE_YAVAS || '1,4').split(',').map(Number)
const OLCU = Number(process.env.PORTE_OLCU || 672)

const { Calisma } = await import(path.join(kok, 'web/src/cekirdek/nota-uyumu-core.mjs'))
const varlik = (f) => fs.readFileSync(path.join(kok, 'app/src/main/assets/porte', f), 'utf8')
const osmd = varlik('opensheetmusicdisplay.min.js')
const surucu = varlik('surucu.js')

/** web/tests/yardimci.ts uzunNota ile aynı: 4/4, 100 vuruş/dk, dört parti, gam döngüsü (telifsiz, sentetik). */
function uzunNota(olcuSayisi) {
  const sn = 0.6
  const olculer = Array.from({ length: olcuSayisi }, (_, i) => ({
    etiket: String(i + 1), bas: i * 4 * sn, son: (i + 1) * 4 * sn, vuruslar: [0, 1, 2, 3].map((b) => (i * 4 + b) * sn), ceyrek: 4,
  }))
  const gam = [0, 2, 4, 5, 7, 9, 11, 12, 11, 9, 7, 5, 4, 2]
  const parti = (id, ad, k, kayma) => ({
    id, ad, parti: ad,
    notalar: Array.from({ length: olcuSayisi * 4 }, (_, j) => [k + gam[(j + kayma) % gam.length], j * sn, sn, Math.floor(j / 4) + 1, j + 1]),
  })
  return JSON.stringify({
    bicim: 'nota-uyumu-nota', surum: 1, baslik: 'Uzun Deneme', besteci: null, tempo: 100, kayittan: false, olculer,
    partiler: [parti('s', 'Soprano', 67, 0), parti('a', 'Alto', 60, 3), parti('t', 'Tenor', 55, 5), parti('b', 'Bas', 43, 7)],
  })
}

const nota = uzunNota(OLCU)
const c = new Calisma(nota, 'b', 100, 1, OLCU, 25, false)
const girdiler = Object.fromEntries(BOYLAR.map((boy) => {
  const ayar = JSON.parse(c.porteAyari(boy))
  const xml = ayar.dilimler.map(([a, b]) => c.porteDilimi(a, b))
  return [boy, { ayar, xml }]
}))

const ortanca = (a) => { const s = [...a].filter((x) => x != null && !Number.isNaN(x)).sort((x, y) => x - y); return s.length ? s[Math.floor(s.length / 2)] : null }
const yuvarla = (x, n = 1) => x == null ? null : Math.round(x * 10 ** n) / 10 ** n

async function bir(tarayici, boy, yavas) {
  const sayfa = await tarayici.newPage({ viewport: { width: 412, height: 915 } })
  const cdp = await sayfa.context().newCDPSession(sayfa)
  if (yavas > 1) await cdp.send('Emulation.setCPUThrottlingRate', { rate: yavas })
  await sayfa.setContent('<!doctype html><meta charset="utf-8"><style>body{margin:0}#kap{height:457px;overflow-y:auto}</style><div id="kap"></div>')
  const { ayar, xml } = girdiler[boy]
  const r = await sayfa.evaluate(async ({ osmd, surucu, ayar, xml }) => {
    const ekle = (kod) => { const s = document.createElement('script'); s.textContent = kod; document.head.append(s) }
    const t0 = performance.now()
    ekle(osmd); ekle(surucu)
    const yukle = performance.now() - t0
    await new Promise((r) => setTimeout(r, 300))
    let ikinci = null
    let gorunur = null
    const kapH = document.getElementById('kap').clientHeight
    const t1 = performance.now()
    const ilk = await new Promise((tamam) => {
      const p = new window.NotaPorte(document.getElementById('kap'), ayar, {
        xml: (i) => xml[i], baslangicOlcu: 1, zoom: 0.75,
        renkler: { metin: '#1B2130', vurgu: '#2A55B8', zemin: '#FFFFFF', bant: 'rgba(42,85,184,.1)' },
        onIlkCizim: () => tamam(performance.now() - t1),
        onCizim: () => {
          const simdi = performance.now() - t1
          if (p.olcum.cizimler.length === 2 && ikinci === null) ikinci = simdi
          if (gorunur === null) {
            let h = 0
            for (const d of p.dilimler) { if (d.durum !== 'cizildi') break; h += d.el.offsetHeight }
            if (h >= kapH) gorunur = simdi
          }
        },
      })
      window.__p = p
    })
    await new Promise((r) => { const bak = () => ((ikinci !== null && gorunur !== null) || performance.now() - t1 > 20000 ? r() : setTimeout(bak, 20)); bak() })
    await new Promise((r) => setTimeout(r, 1000))
    // Kaydırma: 4 sn, her karede 10 px; kare aralıkları
    const kap = document.getElementById('kap')
    const araliklar = []
    await new Promise((tamam) => {
      let onceki = performance.now(); const bas = onceki
      const kare = (t) => {
        araliklar.push(t - onceki); onceki = t
        kap.scrollTop += 10
        if (t - bas < 4000) requestAnimationFrame(kare); else tamam()
      }
      requestAnimationFrame(kare)
    })
    const sure = araliklar.slice(1).reduce((a, b) => a + b, 0)
    const s = araliklar.slice(1).sort((a, b) => a - b)
    const cizilen = window.__p.olcum.cizimler.length
    return {
      yukle, ilk, ilkIki: ikinci, gorunur, fps: (s.length) / (sure / 1000), p95: s[Math.floor(s.length * 0.95)], takilma: s.filter((x) => x > 20).length / s.length,
      cizilenDilim: cizilen, yigin: performance.memory ? performance.memory.usedJSHeapSize / 1048576 : null,
    }
  }, { osmd, surucu, ayar, xml })
  await sayfa.close()
  return r
}

const tarayici = await chromium.launch()
const sonuc = { tarih: new Date().toISOString(), tekrar: TEKRAR, olcuSayisi: OLCU, parti: 'Bas (4 partiden)', ekran: '412 × 915, kap 457 px', osmd: '3.0.0', satirlar: [] }
for (const yavas of YAVASLATMALAR) {
  for (const boy of BOYLAR) {
    const k = []
    for (let t = 0; t < TEKRAR; t++) k.push(await bir(tarayici, boy, yavas))
    const o = (a) => ortanca(k.map((x) => x[a]))
    const satir = {
      cpu: `${yavas}×`, dilimBoyu: boy, dilimSayisi: girdiler[boy].ayar.dilimler.length,
      yukleMs: yuvarla(o('yukle'), 0), ilkMs: yuvarla(o('ilk'), 0), ilkIkiMs: yuvarla(o('ilkIki'), 0), gorunurMs: yuvarla(o('gorunur'), 0),
      fps: yuvarla(o('fps')), kareP95Ms: yuvarla(o('p95')), takilmaOrani: yuvarla(o('takilma'), 3), yiginMB: yuvarla(o('yigin')),
      ham: k.map((x) => ({ ilk: yuvarla(x.ilk, 0), gorunur: yuvarla(x.gorunur, 0), fps: yuvarla(x.fps) })),
    }
    sonuc.satirlar.push(satir)
    console.log(JSON.stringify(satir))
  }
}
await tarayici.close()
if (cikti) fs.writeFileSync(path.join(kok, cikti), JSON.stringify(sonuc, null, 1) + '\n')
