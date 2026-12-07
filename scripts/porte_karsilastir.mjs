#!/usr/bin/env node
// Görev 7 §5.1: porte çizicilerinin (OpenSheetMusicDisplay, Verovio WASM) boyut ve hız karşılaştırması.
// Kullanım (ağır iş; kesin sayılar yalnız ölçüm kuyruğundan, makine boşken):
//   node scripts/porte_karsilastir.mjs <osmd.min.js> <verovio-module.mjs> [cikti.json]
// Girdi: app/src/main/assets/isinma-korali.musicxml (telifsiz, 8 ölçü × 4 parti) ve onun 84 kez tekrarıyla kurulan
// 672 ölçülük eser (Görev 7 §5.1 performans hedefi: 672 ölçülük eserde görünür kısmın ilk çizimi ≤ 1 sn).
// Ölçülenler (her biri 5 tekrarın ortancası, Chromium headless, CPU 4× yavaşlatma ile telefon benzetimi ayrıca):
//   yukle: kütüphanenin yüklenip hazır olması (Verovio: WASM derlemesi dahil)
//   ilk: notanın okunup ilk sayfanın / ilk 16 ölçünün SVG'ye çizilmesi (görünür kısım)
//   tum: bütün eserin çizilmesi
import { chromium } from '../web/node_modules/@playwright/test/index.mjs'
import fs from 'node:fs'
import path from 'node:path'
import zlib from 'node:zlib'

const [osmdYol, vrvYol, cikti] = process.argv.slice(2)
if (!osmdYol || !vrvYol) { console.error('kullanım: porte_karsilastir.mjs <osmd.min.js> <verovio-module.mjs> [cikti.json]'); process.exit(2) }
const kok = path.dirname(path.dirname(new URL(import.meta.url).pathname))
const kaynak = fs.readFileSync(path.join(kok, 'app/src/main/assets/isinma-korali.musicxml'), 'utf8')

/** Her partinin ölçülerini [kez] kez arka arkaya koyar; ilk ölçüdeki attributes/direction yalnız başta kalır. */
function tekrarla(xml, kez) {
  return xml.replace(/<part id="([^"]+)">([\s\S]*?)<\/part>/g, (_, id, ic) => {
    const olculer = ic.match(/<measure[\s\S]*?<\/measure>/g)
    const sade = olculer.map((m, i) => i === 0 ? m.replace(/<attributes>[\s\S]*?<\/attributes>/, '').replace(/<direction[\s\S]*?<\/direction>/g, '') : m)
    const hepsi = []
    for (let k = 0; k < kez; k++) for (let i = 0; i < olculer.length; i++) {
      const m = k === 0 ? olculer[i] : sade[i]
      hepsi.push(m.replace(/<measure number="\d+"/, `<measure number="${k * olculer.length + i + 1}"`))
    }
    return `<part id="${id}">\n${hepsi.join('\n')}\n</part>`
  })
}
const uzun = tekrarla(kaynak, 84)
const olcuSayisi = (uzun.match(/<part id="P1">[\s\S]*?<\/part>/)[0].match(/<measure /g) || []).length

const boyut = (f) => { const b = fs.readFileSync(f); return { bayt: b.length, gzip: zlib.gzipSync(b, { level: 9 }).length, brotli: zlib.brotliCompressSync(b).length } }

const TEKRAR = Number(process.env.PORTE_TEKRAR || 5)
const ortanca = (a) => { const s = [...a].sort((x, y) => x - y); return s[Math.floor(s.length / 2)] }

async function olc(tarayici, yavaslatma) {
  const sonuc = {}
  for (const [ad, betik] of [['osmd', osmdYol], ['verovio', vrvYol]]) {
    const r = { yukle: [], ilkKisa: [], ilk: [], tum: [], yigin: [] }
    for (let t = 0; t < TEKRAR; t++) {
      const sayfa = await tarayici.newPage({ viewport: { width: 412, height: 915 } })
      const cdp = await sayfa.context().newCDPSession(sayfa)
      if (yavaslatma > 1) await cdp.send('Emulation.setCPUThrottlingRate', { rate: yavaslatma })
      await sayfa.setContent('<!doctype html><meta charset="utf-8"><div id="p" style="width:412px"></div>')
      const kod = fs.readFileSync(betik, 'utf8')
      const o = await sayfa.evaluate(async ({ ad, kod, esm, kisa, uzun }) => {
        const t0 = performance.now()
        let ciz
        if (ad === 'osmd') {
          const s = document.createElement('script'); s.textContent = kod; document.head.append(s)
          const O = window.opensheetmusicdisplay
          const yeni = () => new O.OpenSheetMusicDisplay(document.getElementById('p'), { autoResize: false, backend: 'svg', drawTitle: false })
          const yukle = performance.now() - t0
          ciz = async (xml, ilkN) => {
            document.getElementById('p').innerHTML = ''
            const osmd = yeni()
            const a = performance.now(); await osmd.load(xml)
            if (ilkN) osmd.setOptions({ drawUpToMeasureNumber: ilkN })
            osmd.render(); return performance.now() - a
          }
          return { yukle, ilkKisa: await ciz(kisa, 0), ilk: await ciz(uzun, 16), tum: await ciz(uzun, 0) }
        } else {
          const url = URL.createObjectURL(new Blob([kod], { type: 'text/javascript' }))
          const modul = await (await import(url)).default()
          const { VerovioToolkit } = await import(URL.createObjectURL(new Blob([esm], { type: 'text/javascript' })))
          const tk = new VerovioToolkit(modul)
          const yukle = performance.now() - t0
          const vciz = (xml, ilk) => {
            const a = performance.now()
            tk.setOptions({ pageWidth: 412 * 100 / 40, scale: 40, adjustPageHeight: true, breaks: 'auto' })
            tk.loadData(xml)
            if (ilk) document.getElementById('p').innerHTML = tk.renderToSVG(1)
            else { const n = tk.getPageCount(); let h = ''; for (let i = 1; i <= n; i++) h += tk.renderToSVG(i); document.getElementById('p').innerHTML = h }
            return performance.now() - a
          }
          return { yukle, ilkKisa: vciz(kisa, true), ilk: vciz(uzun, true), tum: vciz(uzun, false) }
        }
      }, { ad, kod, esm: ad === 'verovio' ? fs.readFileSync(path.join(path.dirname(vrvYol), 'verovio.mjs'), 'utf8') : '', kisa: kaynak, uzun })
      const yigin = (await cdp.send('Runtime.getHeapUsage')).usedSize
      for (const k of ['yukle', 'ilkKisa', 'ilk', 'tum']) r[k].push(o[k])
      r.yigin.push(yigin)
      await sayfa.close()
    }
    sonuc[ad] = Object.fromEntries(Object.entries(r).map(([k, v]) => [k, Math.round(ortanca(v))]))
  }
  return sonuc
}

const tarayici = await chromium.launch()
const sonuc = {
  tarih: new Date().toISOString(), olcuSayisi, tekrar: TEKRAR,
  surumler: {
    osmd: JSON.parse(fs.readFileSync(path.join(path.dirname(osmdYol), '..', 'package.json'), 'utf8')).version,
    verovio: JSON.parse(fs.readFileSync(path.join(path.dirname(vrvYol), '..', 'package.json'), 'utf8')).version,
  },
  boyut: { osmd: boyut(osmdYol), verovio: boyut(vrvYol) },
  masaustu: await olc(tarayici, 1),
  telefon4x: await olc(tarayici, 4),
  birim: 'ms (yigin: bayt)',
}
await tarayici.close()
const metin = JSON.stringify(sonuc, null, 1)
if (cikti) fs.writeFileSync(cikti, metin + '\n')
console.log(metin)
