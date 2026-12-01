// Büyük yazı (UYUM #117, WCAG 1.4.4 ve 1.4.10): yazı %200 iken sayfa yana taşmaz, ana düğmeler görünür ve kullanılabilir.
import { expect, test } from '@playwright/test'
import { testPaketi } from './yardimci'

test('yazı %200 iken yatay taşma yok, düğmeler görünür', async ({ page }) => {
  await page.goto('./')
  await page.addStyleTag({ content: 'html { font-size: 200% !important; }' })
  const tasma = async () => page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)
  expect(await tasma()).toBeLessThanOrEqual(1)
  await page.locator('#paket-sec').setInputFiles({ name: 'T.notauyumu', mimeType: '', buffer: testPaketi() })
  await page.getByText('Test Korali').first().click()
  expect(await tasma()).toBeLessThanOrEqual(1)
  await expect(page.getByRole('button', { name: /Dinle/ }).first()).toBeVisible()
  await expect(page.getByRole('button', { name: /Söyle/ }).first()).toBeVisible()
})
