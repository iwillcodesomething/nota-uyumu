// Görev 6 D1–D3 önce/sonra ekran görüntüleri (web, telefon boyutu 390×844, deviceScaleFactor 2). Kullanım:
//   npm run build && (npm run preview &) && node tests/g6-ekranlar.mjs ../docs/ekranlar/g6/<once|sonra>
// Yalnız kendi örnek eserimiz (Isınma Korali, public/ornek.nuk); telifli içerik yok.
import { chromium } from 'playwright'
import { readFileSync, mkdirSync } from 'node:fs'
const out = process.argv[2] ?? 'ekranlar-g6'
mkdirSync(out, { recursive: true })
const b = await chromium.launch({ ...(process.env.PW_CHROMIUM ? { executablePath: process.env.PW_CHROMIUM } : {}) })
const c = await b.newContext({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 2, locale: 'tr-TR', colorScheme: process.env.RENK ?? 'light' })
const p = await c.newPage()
async function cek(ad, tam = true) {
  await p.waitForTimeout(300)
  const st = await p.addStyleTag({ content: '#bildirim{display:none!important}' })
  await p.screenshot({ path: `${out}/web-${ad}.png`, fullPage: tam })
  await st.evaluate((e) => e.remove())
}
// 1. Yeni kurulum: ilk açılış (KVKK onayı, yeni sürümde parti sorusu da)
await p.goto(`http://localhost:${process.env.PW_PORT ?? 4173}/`); await p.waitForLoadState('networkidle')
await cek('1-ilk-acilis', false)
// Onay (yeni sürümde parti düğmesi aynı zamanda onaydır)
const parti = p.getByRole('button', { name: 'Bas 1', exact: true })
if (await parti.count()) await parti.click()
else await p.getByRole('button', { name: 'Anladım, devam et' }).click()
await p.waitForTimeout(300)
// 2. Boş kitaplık (ilk açılış rehberi)
await cek('2-kitaplik-bos')
// 3. Eser açıldı, 4. kitaplıkta eser
await p.locator('#paket-sec').setInputFiles({ name: 'Isınma Korali.notauyumu', mimeType: 'application/octet-stream', buffer: readFileSync('public/ornek.nuk') })
await p.waitForSelector('body[data-ekran=eser]')
await cek('3-eser')
await p.locator('#geri').click(); await p.waitForSelector('body[data-ekran=kitaplik]')
await cek('4-kitaplik')
const ayarlar = p.locator('#ayarlar')
if (await ayarlar.count()) { await ayarlar.click(); await p.waitForSelector('body[data-ekran=ayarlar]'); await cek('5-ayarlar') }
await b.close()
console.log('ekranlar →', out)
