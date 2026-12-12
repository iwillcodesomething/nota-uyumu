import { expect, test } from '@playwright/test'

// K-108 (B): ilk kullanımda kitaplıkta üç adımlık kısa tanıtım; "Anladım" ile kapanır ve bir daha görünmez.

test('üç adımlık tanıtım ilk açılışta görünür, Anladım ile kalıcı olarak kapanır', async ({ page }) => {
  await page.goto('./')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  const kart = page.locator('#tanitim')
  await expect(kart).toBeVisible()
  await expect(kart.getByRole('heading', { name: 'Üç adımda çalış' })).toBeVisible()
  await expect(kart.locator('li')).toHaveText([
    'Eserini aç ve partini seç.',
    'Partini önce dinle, sonra kulaklıkla söyle.',
    'Sonuçta kırmızı ölçüye dokun, yalnız orayı yeniden çalış. Kendi kaydını Kontrol\'den de puanlatabilirsin.',
  ])
  await kart.getByRole('button', { name: 'Anladım' }).click()
  await expect(kart).toHaveCount(0)
  await page.reload()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  await expect(page.locator('#tanitim')).toHaveCount(0)
})
