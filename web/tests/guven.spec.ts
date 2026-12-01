// GOREV-3-EK §2.1 (DoD 8): kayda tam oturmayan (hizalama güveni düşük) ölçüler nota şeridinde gri görünür, puana
// katılmaz; sonuçta değerlendirilen ölçü oranı yazar; bir bölümün yarısından çoğu güvensizse kaydı ve formu kontrol
// etme önerisi çıkar.
import { expect, test } from '@playwright/test'
import { sahteMikrofon, testNotasi, testPaketi } from './yardimci'
import { M } from '../src/metinler'

/** Test notası; [guven] ölçü sırasıyla (null: bilinmiyor). */
function guvenliNota(guven: Array<number | null>): string {
  const n = JSON.parse(testNotasi())
  n.olculer.forEach((o: Record<string, unknown>, i: number) => { if (guven[i] != null) o.guven = guven[i] })
  return JSON.stringify(n)
}

test('kayda oturmayan ölçüler gri, puana katılmaz, oran ve kontrol önerisi yazar', async ({ page }) => {
  await sahteMikrofon(page, 0)
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'G.notauyumu', mimeType: '', buffer: testPaketi(guvenliNota([0.97, 0.2, 0.1, 0.3])) })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await page.getByRole('radio', { name: /Bas/ }).click()
  await page.evaluate(() => {
    const r = document.querySelector<HTMLInputElement>('#gecikme')!
    r.value = '0'; r.dispatchEvent(new Event('change'))
  })
  await page.getByRole('button', { name: 'Söyle', exact: true }).click()
  // Çalışırken: güvensiz ölçüler şeritte gri işaretli, o ölçüye gelince ileti görünür
  await expect(page.locator('#serit')).toHaveAttribute('data-gri', '2,3,4')
  await expect(page.locator('#oturmadi')).toHaveText(M.calisma.oturmadi, { timeout: 15_000 })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 30_000 })
  // Yalnız 1. ölçü değerlendirildi
  await expect(page.getByText(M.sonuc.olcuOrani(25))).toBeVisible()
  await expect(page.getByText(M.sonuc.kayitKontrol)).toBeVisible()
  await expect(page.locator('.olcu')).toHaveCount(1)
})

test('güveni bilinmeyen ya da yüksek ölçüler normal görünür, oran yazmaz', async ({ page }) => {
  await sahteMikrofon(page, 0)
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'H.notauyumu', mimeType: '', buffer: testPaketi(guvenliNota([0.99, null, 0.95, null])) })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await page.getByRole('radio', { name: /Bas/ }).click()
  await page.getByRole('button', { name: 'Söyle', exact: true }).click()
  await expect(page.locator('#serit')).toHaveAttribute('data-gri', '')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 30_000 })
  await expect(page.getByText(/Değerlendirilen ölçü oranı/)).toHaveCount(0)
})
