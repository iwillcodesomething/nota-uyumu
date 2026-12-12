import { expect, test, type Page } from '@playwright/test'
import { testPaketi } from './yardimci'

// K-106 (v7 P6): kitaplıkta "Bugünün çalışması": geçmişteki en zayıf kalıcı döngü eser, parti, ölçü ve tempoyla açılır.

async function kv(page: Page, anahtar: string): Promise<unknown> {
  return page.evaluate((k) => new Promise((tamam) => {
    const r = indexedDB.open('nota-uyumu')
    r.onsuccess = () => { const q = r.result.transaction('kv').objectStore('kv').get(k); q.onsuccess = () => { r.result.close(); tamam(q.result) } }
  }), anahtar)
}

async function kvYaz(page: Page, anahtar: string, deger: unknown) {
  await page.evaluate(([k, d]) => new Promise<void>((tamam) => {
    const r = indexedDB.open('nota-uyumu')
    r.onsuccess = () => { const tx = r.result.transaction('kv', 'readwrite'); tx.objectStore('kv').put(d, k as string); tx.oncomplete = () => { r.result.close(); tamam() } }
  }), [anahtar, deger] as const)
}

async function eserKimligi(page: Page): Promise<string> {
  return page.evaluate(() => new Promise<string>((tamam) => {
    const r = indexedDB.open('nota-uyumu')
    r.onsuccess = () => { const q = r.result.transaction('eserler').objectStore('eserler').getAllKeys(); q.onsuccess = () => { r.result.close(); tamam(String(q.result[0])) } }
  }))
}

test('geçmiş yokken öneri görünmez; ısrarlı zayıf ölçü önerilir ve dokununca o parti, ölçü ve tempoyla açılır', async ({ page }) => {
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'Test.nuk', mimeType: 'application/octet-stream', buffer: testPaketi() })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await page.getByRole('radio', { name: /Bas/ }).click()
  await page.goto('./')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  await expect(page.locator('#gunluk-calisma')).toHaveCount(0)

  // Soprano'nun son üç denemesinde 2. ölçü zayıf (ortalama %40): öneri tempo %70 (%100'ün %70'i)
  const id = await eserKimligi(page), simdi = Date.now()
  const deneme = (t: number) => ({ t, g: 0.8, o: [[1, '1', 0.95], [2, '2', 0.4], [3, '3', 0.95], [4, '4', 0.95]], p: 100 })
  await kvYaz(page, 'gecmis', JSON.stringify({ [`${id}|p0-v1`]: [deneme(simdi - 3000), deneme(simdi - 2000), deneme(simdi - 1000)] }))
  await page.goto('./')
  const kart = page.locator('#gunluk-calisma')
  await expect(kart).toBeVisible()
  await expect(kart).toContainText('Bugünün çalışması')
  await expect(kart).toContainText('Son denemelerinde en çok burada zorlandın (ortalama %40).')
  await kart.getByRole('button', { name: 'Test Korali: 2. ölçü, tempo %70' }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await expect(page.getByRole('radio', { name: /Soprano/ })).toBeChecked()
  await expect(page.locator('#ilk')).toHaveValue('2')
  await expect(page.locator('#son')).toHaveValue('2')
  await expect.poll(async () => ((await kv(page, 'ayarlar')) as { tempo?: number } | undefined)?.tempo).toBe(70)
})
