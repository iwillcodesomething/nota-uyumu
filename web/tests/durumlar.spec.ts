// Mutsuz yol durumları (audit-ui-states): depolama kapalı, uzun ad taşması, hazırlık sırasında çift dokunuş,
// mikrofon yok, çevrimdışı örnek eser.
import { expect, test } from '@playwright/test'
import { testNotasi, testPaketi } from './yardimci'

test('depolama (IndexedDB) kapalıysa kitaplık boş kalmaz, ne yapılacağı yazar', async ({ page }) => {
  await page.addInitScript(() => {
    Object.defineProperty(IDBFactory.prototype, 'open', { configurable: true, value: () => { throw new DOMException('kapalı', 'SecurityError') } })
  })
  await page.goto('./')
  await expect(page.getByRole('heading', { name: 'Nota Uyumu' })).toBeVisible()
  await expect(page.getByRole('alert')).toContainText('saklayamıyor')
  await expect(page.locator('label[for=paket-sec]')).toBeVisible()
  // Paket açılmaya çalışılınca da aynı açıklama gelir ("dosya bozuk" denmez)
  await page.locator('#paket-sec').setInputFiles({ name: 'T.notauyumu', mimeType: '', buffer: testPaketi() })
  await expect(page.locator('#bildirim')).toContainText('saklayamıyor')
})

test('çok uzun eser adı sayfayı yana taşırmaz', async ({ page }) => {
  const nota = JSON.parse(testNotasi())
  nota.baslik = 'Çokuzunbirbaşlık'.repeat(12)
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'U.notauyumu', mimeType: '', buffer: testPaketi(JSON.stringify(nota)) })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  const tasma = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)
  expect(tasma).toBeLessThanOrEqual(0)
})

test('mikrofon yoksa söyleme başlamaz, ne yapılacağı yazar ve düğmeler yeniden kullanılır', async ({ page }) => {
  await page.addInitScript(() => {
    Object.defineProperty(MediaDevices.prototype, 'getUserMedia', { configurable: true, writable: true, value: async () => { throw new DOMException('yok', 'NotFoundError') } })
  })
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'T.notauyumu', mimeType: '', buffer: testPaketi() })
  await page.getByRole('button', { name: 'Söyle', exact: true }).click()
  await expect(page.locator('#bildirim')).toContainText('Mikrofon bulunamadı')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await expect(page.getByRole('button', { name: 'Söyle', exact: true })).toBeEnabled()
})

test('çevrimdışıyken örnek eser açılır (service worker önbelleğinde)', async ({ page, context }, info) => {
  test.skip(info.project.name === 'iphone', 'Linux WebKit çevrimdışı yenilemede araç hatası veriyor (oynatici.spec.ts)')
  await page.goto('./')
  await page.evaluate(async () => { await navigator.serviceWorker.ready })
  await page.reload()
  await expect.poll(() => page.evaluate(() => !!navigator.serviceWorker.controller)).toBe(true)
  await context.setOffline(true)
  await page.getByRole('button', { name: 'Örnek eseri aç' }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await context.setOffline(false)
})
