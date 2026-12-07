import { expect, test, type Page } from '@playwright/test'
import { sahteMikrofon, soyle, testPaketi } from './yardimci'

// Görev 7 §5.3 (renk açıklaması), §6.1 (ilerleme geçmişi, veri biçimi sürümü 4) web davranışı.

async function kv(page: Page, anahtar: string): Promise<unknown> {
  return page.evaluate((k) => new Promise((tamam) => {
    const r = indexedDB.open('nota-uyumu')
    r.onsuccess = () => { const q = r.result.transaction('kv').objectStore('kv').get(k); q.onsuccess = () => { r.result.close(); tamam(q.result) } }
  }), anahtar)
}

async function eserAc(page: Page) {
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'Test.nuk', mimeType: 'application/octet-stream', buffer: testPaketi() })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await page.getByRole('radio', { name: /Bas/ }).click()
  await page.evaluate(() => { const r = document.querySelector<HTMLInputElement>('#gecikme')!; r.value = '0'; r.dispatchEvent(new Event('change')) })
}

test('renk açıklaması ilk Söyle\'de bir kez çıkar, sonra yalnız "?" ile', async ({ page }) => {
  await sahteMikrofon(page, 0)
  await eserAc(page)
  await soyle(page)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  const kart = page.locator('#renk-aciklamasi')
  await expect(kart).toBeVisible()
  await expect(kart).toContainText('Yeşil: perde yerinde.')
  await expect(kart).toContainText('Sarı: biraz pes ya da tiz.')
  await expect(kart).toContainText('Kırmızı: perde kaçtı.')
  await expect(kart).toContainText('Gri: bu kısım değerlendirilemedi.')
  await expect(page.getByRole('button', { name: 'Renklerin anlamı' })).toHaveAttribute('aria-expanded', 'true')
  await kart.getByRole('button', { name: 'Anladım' }).click()
  await expect(kart).toBeHidden()
  await expect.poll(() => kv(page, 'renk-aciklamasi')).toBe(true)
  // İkinci Söyle: kendiliğinden açılmaz; "?" açar
  await page.locator('#geri').click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await soyle(page)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  await expect(kart).toBeHidden()
  await page.getByRole('button', { name: 'Renklerin anlamı' }).click()
  await expect(kart).toBeVisible()
})

test('ilerleme geçmişi: iki denemeden sonra grafik, kayıt sürüm 4 biçiminde', async ({ page }) => {
  test.setTimeout(120_000)
  await sahteMikrofon(page, 0)
  await eserAc(page)
  for (let i = 0; i < 2; i++) {
    await soyle(page)
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 40_000 })
    if (i === 0) {
      await expect(page.locator('#gecmis-grafigi')).toHaveCount(0)
      await page.locator('#geri').click()
      await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
    }
  }
  const grafik = page.locator('#gecmis-grafigi')
  await expect(grafik).toBeVisible()
  await expect(grafik).toHaveAttribute('aria-label', /^Son 2 denemenin genel sonucu, eskiden yeniye: %\d+, %\d+\.$/)
  expect(await kv(page, 'veriSurumu')).toBe(4)
  const gecmis = JSON.parse(String(await kv(page, 'gecmis'))) as Record<string, Array<{ t: number; g: number; o: Array<[number, string, number]> }>>
  const anahtarlar = Object.keys(gecmis)
  expect(anahtarlar).toHaveLength(1)
  const denemeler = gecmis[anahtarlar[0]]
  expect(denemeler).toHaveLength(2)
  expect(denemeler[0].o.length).toBeGreaterThan(0)
  expect(denemeler[0].t).toBeLessThanOrEqual(denemeler[1].t)
})

test('v3 verisi sürüm 4\'e taşınır: en iyi sonuç kalır, geçmiş boş başlar; bozuk geçmiş yedeklenip boşaltılır', async ({ page }) => {
  await page.route('**/bos.html', (r) => r.fulfill({ contentType: 'text/html', body: '<!doctype html><title>bos</title>' }))
  await page.goto('./bos.html')
  await page.evaluate(() => new Promise<void>((tamam, hata) => {
    const r = indexedDB.open('nota-uyumu', 1)
    r.onupgradeneeded = () => { r.result.createObjectStore('eserler', { keyPath: 'id' }); r.result.createObjectStore('kv') }
    r.onerror = () => hata(r.error)
    r.onsuccess = () => {
      const tx = r.result.transaction(['kv'], 'readwrite')
      const kvd = tx.objectStore('kv')
      kvd.put(3, 'veriSurumu')
      kvd.put({ 'e|b': 0.83 }, 'en-iyi')
      kvd.put('{"e|b":[{"t":', 'gecmis')
      tx.oncomplete = () => { r.result.close(); tamam() }
    }
  }))
  await page.goto('./')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', /.+/)
  await expect.poll(() => kv(page, 'veriSurumu')).toBe(4)
  expect(await kv(page, 'gecmis')).toBe('{}')
  expect(await kv(page, 'gecmis-bozuk-yedek')).toBe('{"e|b":[{"t":')
  expect(await kv(page, 'en-iyi')).toEqual({ 'e|b': 0.83 })
})

test('cihaz kontrolü (§6.3): adımlar, atlama ve rapor dosyası', async ({ page }) => {
  await sahteMikrofon(page, 0, 'sinus')
  await page.goto('./')
  await page.locator('#ayarlar').click()
  await page.locator('#cihaz-kontrolu').click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'cihaz')
  await expect(page.locator('#cihaz-adim')).toHaveText('Adım 1 / 8')
  await page.locator('#cihaz-sonraki').click()
  await page.locator('#cihaz-olc').click() // sessiz
  await expect(page.locator('#cihaz-sonuc')).toHaveText('Kayıt alındı.', { timeout: 10_000 })
  await page.locator('#cihaz-sonraki').click()
  await page.locator('#cihaz-olc').click() // sesli
  await expect(page.locator('#cihaz-sonuc')).toContainText('Mikrofon: gürültü tabanı', { timeout: 10_000 })
  await page.locator('#cihaz-sonraki').click()
  await page.locator('#cihaz-atla').click() // gecikme
  await expect(page.locator('#cihaz-adim')).toHaveText('Adım 5 / 8')
  await page.locator('#cihaz-atla').click() // çıkışlar
  await page.locator('#cihaz-olc').click() // dinle: Chromium outputLatency/baseLatency bildirir
  await expect(page.locator('#cihaz-sonuc')).toContainText('Dinle ses gecikmesi:')
  await page.locator('#cihaz-sonraki').click()
  await expect(page.locator('#cihaz-sonuc')).toContainText('Kaydırma:', { timeout: 10_000 })
  await page.locator('#cihaz-sonraki').click()
  const rapor = page.locator('#cihaz-rapor')
  await expect(rapor).toContainText('Nota Uyumu cihaz kontrolü')
  await expect(rapor).toContainText('Yapılamadı: gecikme: kullanıcı atladı')
  await expect(rapor).toContainText('Yapılamadı: cikis: kullanıcı atladı')
  const indir = page.waitForEvent('download')
  await page.locator('#cihaz-paylas').click()
  const d = await indir
  expect(d.suggestedFilename()).toBe('cihaz-kontrolu.json')
  const fs = await import('node:fs')
  const o = JSON.parse(fs.readFileSync((await d.path())!, 'utf8'))
  expect(o.bicim).toBe('nota-uyumu-cihaz-kontrolu')
  expect(o.platform).toBe('web')
  expect(o.mikrofon.sesDbfs).toBeLessThan(0)
  expect(o.akicilik.kare).toBeGreaterThanOrEqual(10)
  await page.locator('#cihaz-bitir').click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'ayarlar')
})
