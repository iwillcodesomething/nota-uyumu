import { expect, test } from '@playwright/test'
import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { sahteMikrofon, soyle, testPaketi } from './yardimci'

// EK3 X2 (K-045): Söyle sonrası ölçüm çekirdekte (SoyleSonrasiOlcum; ayar X2Ayar, tek yer). Web yalnız ses ve (kapı açıkken)
// sınıflandırıcı ağırlığını verir. Kapı kapalıyken ağırlık yükleyicisi (dinamik import) ve mn04.bin sayfaca hiç istenmez;
// açıkken aynı kökten istenir. Her iki durumda dış ağ isteği yok (R-1) ve sonuç ekranı gelir.

/** X2Ayar'ın bugünkü değeri çekirdek kaynağından okunur (test, ayar değişince kendiliğinden uyar). */
function x2Ayar(): { kapiAcik: boolean; yenidenOlcer: boolean } {
  const yol = fileURLToPath(new URL('../../core/src/commonMain/kotlin/com/notauyumu/core/SoyleSonrasiOlcum.kt', import.meta.url))
  const k = readFileSync(yol, 'utf8')
  const kapiAcik = /const val KAPI_ACIK: Boolean = true/.test(k)
  const swift = /val PERDE_KAYNAGI: PerdeKaynagi = PerdeKaynagi\.SWIFTF0/.test(k)
  return { kapiAcik, yenidenOlcer: kapiAcik || swift }
}

test('Söyle sonrası ölçüm: ağırlık yalnız kapı açıkken yüklenir, dış istek yok, sonuç gelir', async ({ page }) => {
  const ayar = x2Ayar()
  const disIstek: string[] = []
  page.on('request', (r) => { const u = r.url(); if (!u.startsWith('http://localhost') && !u.startsWith('blob:') && !u.startsWith('data:')) disIstek.push(u) })
  await sahteMikrofon(page, 0)
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'Test.nuk', mimeType: 'application/octet-stream', buffer: testPaketi() })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await page.getByRole('radio', { name: /Bas/ }).click()
  await page.evaluate(() => { const r = document.querySelector<HTMLInputElement>('#gecikme')!; r.value = '0'; r.dispatchEvent(new Event('change')) })
  await soyle(page)
  if (ayar.kapiAcik) {
    // Sahte mikrofon yalın sinüs çalar; mn04 onu insan sesi saymayabilir (bütün kareler değerlendirilemedi → puan yok).
    // Burada sınanan: zincir hatasız biter (sonuç ya da "puan verilmedi" ile eser ekranı), ağırlık aynı kökten.
    await expect(page.locator('body')).not.toHaveAttribute('data-ekran', 'calisma', { timeout: 120_000 })
  } else {
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 60_000 })
  }
  // Sayfanın kendi istekleri (service worker'ın önbelleğe alması sayılmaz)
  const kaynaklar = await page.evaluate(() => performance.getEntriesByType('resource').map((e) => e.name))
  const agirlik = kaynaklar.filter((u) => /mn04[^/]*\.bin|siniflandirici/.test(u))
  if (ayar.kapiAcik) {
    expect(agirlik.length).toBeGreaterThan(0)
    for (const u of agirlik) expect(u.startsWith('http://localhost')).toBe(true)
  } else {
    expect(agirlik).toEqual([])
  }
  expect(disIstek).toEqual([])
})
