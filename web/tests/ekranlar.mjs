// Tasarım denetimi için web oynatıcının ekran görüntüleri (telefon boyutu). Kullanım:
//   npm run build && (npm run preview &) && node tests/ekranlar.mjs ../docs/ekranlar/<etiket>
// Örnek eser: Isınma Korali (public/ornek.nuk). Söyleme ekranı sahte mikrofonla doldurulur.
import { chromium } from 'playwright'
import { readFileSync, mkdirSync } from 'node:fs'
const out = process.argv[2] ?? 'ekranlar'
mkdirSync(out, { recursive: true })
const b = await chromium.launch({ ...(process.env.PW_CHROMIUM ? { executablePath: process.env.PW_CHROMIUM } : {}), args: ['--autoplay-policy=no-user-gesture-required'] })
const c = await b.newContext({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 2, locale: 'tr-TR', colorScheme: process.env.RENK ?? 'dark' })
const p = await c.newPage()
// KVKK onayı önceden verilmiş sayılır (src/onay.ts); onay penceresi tests/onay.spec.ts'te sınanır
await p.addInitScript(() => { try { localStorage.setItem('kvkk-onay', '1') } catch {} })
await p.addInitScript(() => {
  const w = window
  navigator.mediaDevices.getUserMedia = async () => {
    const ctx = w.__nuSesBaglami; const osc = ctx.createOscillator(); const g = ctx.createGain(); g.gain.value = 0
    const d = ctx.createMediaStreamDestination(); osc.connect(g); g.connect(d); osc.start(); w.__nuSahte = { osc, g }; return d.stream
  }
  w.__nuTestBasladi = (bb) => {
    if (bb.dinle) return
    const { osc, g } = w.__nuSahte
    for (let i = 0; i < bb.notalar.length; i += 4) {
      const t = bb.t0 + (bb.notalar[i] - bb.kayma), m = bb.notalar[i + 2] + (bb.notalar[i + 3] % 3 === 0 ? 0.6 : 0.05)
      osc.frequency.setValueAtTime(440 * Math.pow(2, (m - 69) / 12), t); g.gain.setValueAtTime(0.3, t + 0.01); g.gain.setValueAtTime(0, t + bb.notalar[i + 1] - 0.03)
    }
  }
})
// Tam sayfa çekimde sabit öğeler (alt eylem çubuğu, bildirim) sayfanın ortasına düşer; çekimden önce
// bildirim gizlenir ve alt çubuk akışa alınır. Uygulamanın kendisi değişmez.
async function tamSayfa(path) {
  const st = await p.addStyleTag({ content: '.alt-cubuk{position:static!important} main{padding-bottom:0!important} #bildirim{display:none!important}' })
  await p.screenshot({ path, fullPage: true })
  await st.evaluate((e) => e.remove())
}
await p.goto('http://localhost:4173/'); await p.waitForLoadState('networkidle')
await tamSayfa(`${out}/web-0-bos-kitaplik.png`)
await p.locator('#paket-sec').setInputFiles({ name: 'ornek.nuk', mimeType: 'application/octet-stream', buffer: readFileSync('public/ornek.nuk') })
await p.waitForSelector('body[data-ekran=eser]'); await p.waitForTimeout(300)
await tamSayfa(`${out}/web-2-eser.png`)
await p.locator('#geri').click(); await p.waitForTimeout(200)
await tamSayfa(`${out}/web-1-kitaplik.png`)
await p.locator('.eser').first().click(); await p.waitForSelector('body[data-ekran=eser]')
await p.evaluate(() => { const r = document.querySelector('#gecikme'); r.value = '0'; r.dispatchEvent(new Event('change')) })
await p.locator('#soyle').click()
// K-024: Söyle kulaklık için sorar; ekran görüntüsü kulaklıklı yoldan (Kulaklık tak → Başla)
await p.locator('#kulaklik-tak').click()
await p.locator('#soru-basla').click()
await p.waitForTimeout(9000)
await p.screenshot({ path: `${out}/web-3-calisma.png` })
await p.waitForSelector('body[data-ekran=sonuc]', { timeout: 60000 })
await p.waitForTimeout(400)
await tamSayfa(`${out}/web-4-sonuc.png`)
await b.close()
console.log('ekranlar →', out)
