// PWA (enhance-pwa): manifest kurulabilirlik alanları, ana ekrana ekleme düğmesi, service worker önbellek listesi.
import { expect, test } from '@playwright/test'
import { testPaketi } from './yardimci'

test('manifest kurulabilir: ad, başlangıç adresi, 192/512 ve maskable simge, açıklama metin modülünden', async ({ page }) => {
  await page.goto('./')
  const m = await page.evaluate(async () => (await fetch(document.querySelector<HTMLLinkElement>('link[rel=manifest]')!.href)).json())
  expect(m).toMatchObject({ id: './', name: 'Nota Uyumu', start_url: './', display: 'standalone', lang: 'tr' })
  expect(m.description).toContain('nerede kaydığını gör')
  const boyutlar = m.icons.map((i: { sizes: string; purpose: string }) => `${i.sizes} ${i.purpose}`)
  expect(boyutlar).toEqual(expect.arrayContaining(['192x192 any', '512x512 any', '512x512 maskable']))
  for (const i of m.icons) expect((await page.request.get(i.src)).status()).toBe(200)
  // Service worker'ın önbellek listesinde aynı adres iki kez yok (cache.addAll reddeder)
  const sw = await (await page.request.get('./sw.js')).text()
  const liste = JSON.parse(sw.match(/const DOSYALAR = (\[.*\])/)![1]) as string[]
  expect(new Set(liste).size).toBe(liste.length)
  expect(liste).toEqual(expect.arrayContaining(['./', './manifest.webmanifest', './lisanslar.txt']))
})

test('ana ekrana ekle: tarayıcı istemi bastırılır, eser varken yazılı düğme çıkar ve istemi açar', async ({ page }, info) => {
  test.skip(info.project.name === 'iphone', 'beforeinstallprompt yalnız Chromium tarayıcılarında')
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'T.notauyumu', mimeType: '', buffer: testPaketi() })
  await page.locator('#geri').click()
  await expect(page.getByRole('button', { name: 'Ana ekrana ekle' })).toHaveCount(0)
  const bastirildi = await page.evaluate(() => {
    const e = new Event('beforeinstallprompt', { cancelable: true }) as Event & { prompt: () => Promise<void> }
    ;(window as unknown as { __istem: number }).__istem = 0
    e.prompt = async () => { (window as unknown as { __istem: number }).__istem++ }
    window.dispatchEvent(e)
    return e.defaultPrevented
  })
  expect(bastirildi).toBe(true)
  await page.getByRole('button', { name: 'Ana ekrana ekle' }).click()
  await expect.poll(() => page.evaluate(() => (window as unknown as { __istem: number }).__istem)).toBe(1)
  await expect(page.getByRole('button', { name: 'Ana ekrana ekle' })).toHaveCount(0)
})

// GOREV-5 T14: GitHub Pages bilinmeyen adreste 404.html'i verir; sayfa uygulamanın köküne (/nota-uyumu/) yönlendirir
test('404 sayfası bilinmeyen adresten uygulamanın köküne yönlendirir', async ({ page }) => {
  const sayfa = await (await page.request.get('./404.html')).text()
  expect(sayfa).toContain('location.replace')
  await page.route('https://ornek.github.io/**', (r) => {
    const yol = new URL(r.request().url()).pathname
    if (yol === '/nota-uyumu/') return r.fulfill({ status: 200, contentType: 'text/html', body: '<title>kok</title>' })
    return r.fulfill({ status: 404, contentType: 'text/html', body: sayfa })
  })
  await page.goto('https://ornek.github.io/nota-uyumu/boyle/bir/sayfa')
  await expect(page).toHaveURL('https://ornek.github.io/nota-uyumu/')
  await expect(page).toHaveTitle('kok')
})
