import { expect, test, type Page } from '@playwright/test'
import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { sahteMikrofon, soyle, testPaketi, type SahteSes } from './yardimci'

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
  // Sahte mikrofon sentetik insan sesi söyler (yardimci.ts SahteSes): ürün ayarıyla (kapı açıksa mn04 dâhil) sonuç gelir
  await sahteMikrofon(page, 0)
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'Test.nuk', mimeType: 'application/octet-stream', buffer: testPaketi() })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await page.getByRole('radio', { name: /Bas/ }).click()
  await page.evaluate(() => { const r = document.querySelector<HTMLInputElement>('#gecikme')!; r.value = '0'; r.dispatchEvent(new Event('change')) })
  await soyle(page)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 60_000 })
  // Kapı sentetik sesi insan sesi sayar: puan gösterilir
  await expect(page.locator('#yuzde')).toBeVisible()
  if (ayar.yenidenOlcer) await expect(page.locator('body')).toHaveAttribute('data-x2', /^(worker|ana)$/)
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

// EK3 X2: Söyle sonrası ölçüm Web Worker'da koşar (ana iş parçacığı donmaz); worker yoksa ana iş parçacığında. İki yolda da
// erişilebilir bekleme göstergesi (role=status, aria-live) çıkar. Ürün ayarı (X2Ayar) kapalı olabileceği için yol, test
// kancası __NU_X2_TEST_AYARI__ ile açılır (Android'deki IsKancalari.x2Ayar karşılığı).
async function x2Ac(page: Page, ayar: { kapiAcik?: boolean; perdeKaynagi?: string }, workerYok = false) {
  // Tanı: tarayıcıya özgü hatalar CI günlüğünde görünsün (WebKit'te kapı yolu)
  page.on('pageerror', (e) => console.log(`[x2 sayfa hatası] ${e.message}`))
  page.on('console', (m) => { if (m.type() === 'error' || m.type() === 'warning') console.log(`[x2 konsol ${m.type()}] ${m.text()}`) })
  await page.addInitScript(([a, yok]) => {
    const w = window as unknown as Record<string, unknown>
    w.__NU_X2_TEST_AYARI__ = a
    if (yok) Object.defineProperty(window, 'Worker', { configurable: true, value: undefined })
    // Göstergenin metinleri ve gösterge çıktıktan sonra ana iş parçacığındaki en uzun boşluk (ms) kaydedilir
    const metinler: string[] = []
    w.__x2Metinler = metinler
    w.__x2EnUzunBosluk = 0
    let son = 0
    setInterval(() => {
      const t = performance.now()
      if (son) w.__x2EnUzunBosluk = Math.max(w.__x2EnUzunBosluk as number, t - son)
      if (son || metinler.length) son = t
    }, 20)
    // Söyle sonrası ölçümün süresi: gösterge çıktığı andan sonuç ya da eser ekranına geçişe kadar (ms)
    new MutationObserver(() => {
      const e = document.body?.dataset.ekran
      if (w.__x2Bas != null && w.__x2Sure == null && e && e !== 'calisma') w.__x2Sure = performance.now() - (w.__x2Bas as number)
    }).observe(document, { subtree: true, attributes: true, attributeFilter: ['data-ekran'] })
    new MutationObserver(() => {
      const el = document.getElementById('x2-bekle')
      if (el?.textContent && w.__x2Bas == null) w.__x2Bas = performance.now()
      const m = el?.textContent ?? ''
      if (el && m && metinler[metinler.length - 1]?.endsWith(m) !== true)
        metinler.push(`${el.getAttribute('role')}|${el.getAttribute('aria-live')}|${el.querySelector('progress') ? 'progress' : ''}|${m}`)
    }).observe(document, { subtree: true, childList: true, characterData: true })
  }, [ayar, workerYok] as const)
}

async function x2Soyle(page: Page, tur: SahteSes = 'ses') {
  await sahteMikrofon(page, 0, tur)
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'Test.nuk', mimeType: 'application/octet-stream', buffer: testPaketi() })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await page.getByRole('radio', { name: /Bas/ }).click()
  await page.evaluate(() => { const r = document.querySelector<HTMLInputElement>('#gecikme')!; r.value = '0'; r.dispatchEvent(new Event('change')) })
  await soyle(page)
}

const BEKLE = 'status|polite|progress|Söylediğin inceleniyor, biraz bekle…'
const oku = <T>(page: Page, ad: string) => page.evaluate((a) => (window as unknown as Record<string, T>)[a], ad)

test('Söyle sonrası ölçüm Web Worker\'da: bekleme göstergesi çıkar, sonuç gelir', async ({ page }) => {
  await x2Ac(page, { perdeKaynagi: 'SWIFTF0' })
  await x2Soyle(page)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 60_000 })
  await expect(page.locator('body')).toHaveAttribute('data-x2', 'worker')
  expect(await oku<string[]>(page, '__x2Metinler')).toEqual([BEKLE])
  console.log(`[x2 süre] worker ${Math.round(await oku<number>(page, '__x2Sure'))} ms`)
  // Ölçüm worker'dayken ana iş parçacığı donmaz (bu makinede: worker 34 ms, ana iş parçacığında 3054 ms)
  expect(await oku<number>(page, '__x2EnUzunBosluk')).toBeLessThan(1000)
})

test('Söyle sonrası ölçüm: worker yoksa ana iş parçacığında, göstergeyle', async ({ page }) => {
  await x2Ac(page, { perdeKaynagi: 'SWIFTF0' }, true)
  await x2Soyle(page)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 60_000 })
  await expect(page.locator('body')).toHaveAttribute('data-x2', 'ana')
  expect(await oku<string[]>(page, '__x2Metinler')).toEqual([BEKLE])
  console.log(`[x2 süre] ana iş parçacığı ${Math.round(await oku<number>(page, '__x2Sure'))} ms`)
})

// Sahte mikrofon konuşmaya benzer ses verir (SahteSes 'konusma'): mn04 onu insan şarkısı saymıyor, kapı notaların çoğunu
// kapatır. Puan verilmez ve metin hoparlörü değil, kapının gerçek nedenini söyler (Android kapi_puan_yok ile aynı anlam).
test('Söyle sonrası kapı bütün notaları kapatınca "arka planda başka ses" metni çıkar', async ({ page }) => {
  await x2Ac(page, { kapiAcik: true })
  await x2Soyle(page, 'konusma')
  // Eser ekranı söylemeden önce de açık: önce çalışmaya geçildiğini bekle (WebKit'te Başla'dan sonra geçiş gecikebiliyor)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma', { timeout: 30_000 })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser', { timeout: 120_000 })
  console.log(`[x2 kapı] bildirim="${await page.locator('#bildirim').textContent()}" x2="${await page.locator('body').getAttribute('data-x2')}"`)
  await expect(page.locator('body')).toHaveAttribute('data-x2', 'worker')
  await expect(page.locator('#bildirim')).toHaveText('Arka planda konuşma ya da başka bir ses vardı; puan verilmedi. Bu bölümü sessiz bir yerde yeniden söyle.')
  expect(await oku<string[]>(page, '__x2Metinler')).toEqual([BEKLE])
})
