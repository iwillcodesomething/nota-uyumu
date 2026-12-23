import { expect, test } from '@playwright/test'
import { readFileSync } from 'node:fs'
import { sahteMikrofon, soyle, testPaketi } from './yardimci'

// V20: sonuç ekranına V15 ("Söyleyişini dinle") ve V18 ("Şef için sonuç dosyası") ile gelen düğmeler uçtan uca. Sahte
// mikrofon notaları zamanında söyler; oturum sesi yalnız bellekte tutulur ve sonuç ekranında çalınır. Şef dosyası
// Android'in okuduğu biçimdedir (nota-uyumu-sonuc, sürüm 1); masaüstü Chromium'da paylaşım yok, dosya indirilir.

test('sonuç ekranında söyleyişini dinle ve şef için sonuç dosyası', async ({ page }, info) => {
  test.skip(info.project.name !== 'masaustu', 'indirme ve sahte mikrofonlu oturum bir tarayıcıda sınanır')
  await sahteMikrofon(page, 0)
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'Test.nuk', mimeType: 'application/octet-stream', buffer: testPaketi() })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await page.getByRole('radio', { name: /Bas/ }).click()
  await page.evaluate(() => { const r = document.querySelector<HTMLInputElement>('#gecikme')!; r.value = '0'; r.dispatchEvent(new Event('change')) })
  await soyle(page)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 40_000 })

  // V15: bellekteki oturum sesi çalınır; yeniden basınca durur
  const dinle = page.locator('#kendini-dinle')
  await expect(dinle).toHaveText('Söyleyişini dinle')
  await dinle.click()
  await expect(dinle).toHaveText('Dinlemeyi durdur')
  await dinle.click()
  await expect(dinle).toHaveText('Söyleyişini dinle')

  // V18: şef dosyası indirilir ve Android'in beklediği alanları taşır (ses ve kişi adı yok)
  const indirme = page.waitForEvent('download')
  await page.locator('#sef-dosyasi').click()
  const d = await indirme
  expect(d.suggestedFilename()).toMatch(/^nota-uyumu-sonuc-\d{14}\.nusonuc$/)
  const k = JSON.parse(readFileSync((await d.path())!, 'utf8')) as Record<string, unknown>
  expect(k.bicim).toBe('nota-uyumu-sonuc')
  expect(k.surum).toBe(1)
  expect((k.parti as { ad: string }).ad).toMatch(/Bas/)
  expect(Array.isArray(k.olculer) && (k.olculer as unknown[]).length).toBeGreaterThan(0)
  expect(Object.keys(k)).not.toContain('ses')
})
