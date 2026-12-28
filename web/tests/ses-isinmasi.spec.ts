import { expect, test } from '@playwright/test'

// V13: yerleşik ses ısınması (Android V8'in web karşılığı). Kitaplıkta bir kez eklenir, her eser gibi açılır; eklendikten
// sonra düğme kaybolur ve ısınma eser listesinde görünür.

test('ses ısınması kitaplıktan açılır ve listede kalır', async ({ page }) => {
  await page.goto('./')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  await page.locator('#isinma').click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await expect(page.locator('h1, h2').filter({ hasText: 'Ses ısınması' }).first()).toBeVisible()
  await page.goto('./')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  await expect(page.locator('#isinma')).toHaveCount(0)
  await expect(page.locator('.eser').filter({ hasText: 'Ses ısınması' })).toHaveCount(1)
})

// V14 (Android V11): eser sayfasında "Akorda notanı duy"; basınca akor çalar, düğme durdurmaya döner.
test('akorda notanı duy düğmesi akoru çalar ve durdurur', async ({ page }) => {
  await page.goto('./')
  await page.locator('#isinma').click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  const d = page.locator('#akor-dinle')
  await expect(d).toContainText('1. ölçü')
  await d.click()
  await expect(d).toHaveText('Akoru durdur')
  await d.click()
  await expect(d).toContainText('Akorda notanı duy')
})
