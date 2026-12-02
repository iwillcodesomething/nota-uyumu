// KVKK bilgilendirmesi ve onayı (docs/GOREV-4.md §0.1, src/onay.ts). Öbür testlerde onay playwright.config.ts'te
// önceden verilmiş sayılır; bu dosya o ön onayı kaldırır ve onayın kendisini sınar.
import { expect, test, type Page } from '@playwright/test'
import { sahteMikrofon, testPaketi } from './yardimci'

test.use({ storageState: { cookies: [], origins: [] } })

const BASLIK = 'Başlamadan önce'
const GOVDE = "Bu sayfa GitHub'ın sunucularında barındırılıyor. Sayfayı açtığında IP adresin GitHub'ın yurt dışındaki sunucularında kayda geçebilir. Ses kayıtların ve nota dosyaların telefonundan çıkmaz."

const pencere = (page: Page) => page.getByRole('dialog', { name: BASLIK })
const tamam = (page: Page) => pencere(page).getByRole('button', { name: 'Anladım, devam et' })
const kayit = (page: Page) => page.evaluate(() => localStorage.getItem('kvkk-onay'))

/** getUserMedia çağrılarını sayar (sahte mikrofondan sonra eklenir, onu sarar). */
async function mikrofonSayaci(page: Page) {
  await page.addInitScript(() => {
    const w = window as unknown as Record<string, any>
    w.__nuMikSayisi = 0
    const asil = MediaDevices.prototype.getUserMedia
    Object.defineProperty(MediaDevices.prototype, 'getUserMedia', { configurable: true, writable: true, value: function (this: MediaDevices, ...a: unknown[]) {
      w.__nuMikSayisi++
      return (asil as (...x: unknown[]) => Promise<MediaStream>).apply(this, a)
    } })
  })
}
const mikSayisi = (page: Page) => page.evaluate(() => (window as unknown as { __nuMikSayisi: number }).__nuMikSayisi)

async function onayla(page: Page) {
  await expect(pencere(page)).toBeVisible()
  await tamam(page).click()
  await expect(pencere(page)).toHaveCount(0)
}

test('ilk açılışta pencere çıkar: metin birebir, başlıkla etiketli, modal; onaydan sonra yeniden yüklemede sorulmaz', async ({ page }) => {
  await page.goto('./')
  await expect(pencere(page)).toBeVisible()
  await expect(pencere(page)).toHaveAttribute('aria-modal', 'true')
  await expect(pencere(page).getByRole('heading', { name: BASLIK })).toBeVisible()
  await expect(pencere(page).locator('#onay-govde')).toHaveText(GOVDE)
  await expect(pencere(page)).toHaveAccessibleDescription(GOVDE)
  await expect(pencere(page).getByRole('link', { name: 'Gizlilik metnini oku' })).toBeVisible()
  expect(await kayit(page)).toBeNull()
  await onayla(page)
  expect(await kayit(page)).toBe('1')
  await page.reload()
  await expect(page.getByRole('heading', { name: 'Nota Uyumu' })).toBeVisible()
  await page.waitForTimeout(500)
  await expect(pencere(page)).toHaveCount(0)
})

test('klavye: odak düğmede açılır, Tab ve Shift+Tab pencerede kalır, Enter onaylar', async ({ page }, info) => {
  test.skip(info.project.name === 'iphone', 'klavye denetimi Chromium projelerinde')
  // Görev 6: parti biliniyorsa pencerede yalnız bağlantı ve düğme var (parti sorusu yok); parti sorusunun klavyesi aşağıda
  await page.addInitScript(() => { try { localStorage.setItem('nu-parti', 'B1') } catch { /* */ } })
  await page.goto('./')
  await expect(tamam(page)).toBeFocused()
  const bag = pencere(page).getByRole('link', { name: 'Gizlilik metnini oku' })
  await page.keyboard.press('Tab')
  await expect(bag).toBeFocused()
  await page.keyboard.press('Tab')
  await expect(tamam(page)).toBeFocused()
  await page.keyboard.press('Shift+Tab')
  await expect(bag).toBeFocused()
  await page.keyboard.press('Shift+Tab')
  await expect(tamam(page)).toBeFocused()
  await page.keyboard.press('Enter')
  await expect(pencere(page)).toHaveCount(0)
  expect(await kayit(page)).toBe('1')
})

test('"Gizlilik metnini oku" gizlilik metnini açar; kapatınca onay penceresine dönülür', async ({ page }) => {
  await page.goto('./')
  await pencere(page).getByRole('link', { name: 'Gizlilik metnini oku' }).click()
  const gizlilik = page.getByRole('dialog', { name: 'Gizlilik' })
  await expect(gizlilik).toBeVisible()
  await expect(gizlilik).toContainText('Kaydın telefonundan çıkmaz')
  await expect(gizlilik).toContainText('Gizlilik onayını geri al')
  await gizlilik.getByRole('button', { name: 'Kapat' }).click()
  await expect(gizlilik).toHaveCount(0)
  await expect(pencere(page)).toBeVisible()
  expect(await kayit(page)).toBeNull()
  await onayla(page)
})

test('onaysız paket açılmaz, örnek eser açılmaz; onay verilince seçilen paket açılır', async ({ page }) => {
  await page.goto('./')
  await expect(pencere(page)).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(pencere(page)).toHaveCount(0)
  // Dosya seçme düğmesi önce sorar (dosya seçici açılmaz)
  await page.locator('label[for=paket-sec]').click()
  await expect(pencere(page)).toBeVisible()
  await page.keyboard.press('Escape')
  // Pencere kapanınca kitaplık yeniden çizilir (dosya alanı yenilenir); kapanmadan dosya verilirse eski alana gider
  await expect(pencere(page)).toHaveCount(0)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  // Dosya bir yoldan seçilse de açılmadan önce sorulur; vazgeçilirse açılmaz
  await page.locator('#paket-sec').setInputFiles({ name: 'T.notauyumu', mimeType: '', buffer: testPaketi() })
  await expect(pencere(page)).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(pencere(page)).toHaveCount(0)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  await expect(page.locator('.eser')).toHaveCount(0)
  // Örnek eser de aynı kapıdan geçer
  const ornek = page.locator('#ornek')
  if (await ornek.count()) {
    await ornek.click()
    await expect(pencere(page)).toBeVisible()
    await page.keyboard.press('Escape')
    await expect(page.locator('.eser')).toHaveCount(0)
  }
  expect(await kayit(page)).toBeNull()
  // Onay verilince bekleyen paket açılır
  await page.locator('#paket-sec').setInputFiles({ name: 'T.notauyumu', mimeType: '', buffer: testPaketi() })
  await onayla(page)
  await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
})

test('onay geri alınınca dinleme, söyleme ve gecikme ölçümü yeniden sorar; mikrofon açılmaz', async ({ page }) => {
  await sahteMikrofon(page, 0)
  await mikrofonSayaci(page)
  await page.goto('./')
  await onayla(page)
  await page.locator('#paket-sec').setInputFiles({ name: 'T.notauyumu', mimeType: '', buffer: testPaketi() })
  await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
  // Ayarlar'daki bağlantıyla geri al (Görev 6 D1: kitaplıkta değil)
  await page.locator('#geri').click()
  await page.getByRole('button', { name: 'Ayarlar' }).click()
  await page.getByRole('link', { name: 'Gizlilik onayını geri al' }).click()
  await expect(page.locator('#bildirim')).toContainText('Onayın geri alındı')
  expect(await kayit(page)).toBeNull()
  await expect(page.getByRole('link', { name: 'Gizlilik onayını geri al' })).toHaveCount(0)
  await page.locator('#geri').click()
  await page.locator('.eser').click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  for (const ad of ['Dinle', 'Söyle']) {
    await page.getByRole('button', { name: ad, exact: true }).click()
    await expect(pencere(page)).toBeVisible()
    await page.keyboard.press('Escape')
    await expect(pencere(page)).toHaveCount(0)
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  }
  await page.getByText('Gecikme ayarı').click()
  await page.getByRole('button', { name: 'Gecikmeyi ölç' }).click()
  await expect(pencere(page)).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(pencere(page)).toHaveCount(0)
  expect(await mikSayisi(page)).toBe(0)
  // Onay verilince istenen işlem sürer: söyleme başlar, mikrofon açılır
  await page.getByRole('button', { name: 'Söyle', exact: true }).click()
  await onayla(page)
  // K-024: onaydan sonra Söyle sorusu gelir (kulaklık ya da eşliksiz)
  const soru = page.getByRole('dialog', { name: 'Kulaklık takılı mı?' })
  await soru.getByRole('button', { name: 'Kulaklık tak', exact: true }).click()
  await soru.getByRole('button', { name: 'Başla', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  await expect.poll(() => mikSayisi(page)).toBe(1)
  // Bir sonraki açılışta yeniden sorulmaz (parti seçilmediği için yalnız "Partin ne?" sorulur, Görev 6 D2)
  await page.reload()
  await expect(page.getByRole('heading', { name: 'Nota Uyumu' })).toBeVisible()
  await page.waitForTimeout(500)
  await expect(pencere(page)).toHaveCount(0)
  await expect(page.getByRole('dialog', { name: 'Partin ne?' })).toBeVisible()
})

for (const [ad, deger] of [['bozuk değer', 'evet'], ['eski sürüm', '0'], ['bilinmeyen sürüm', '2']] as const) {
  test(`kayıtlı onay okunamazsa yeniden sorulur: ${ad}`, async ({ page }) => {
    await page.addInitScript((d) => { if (!sessionStorage.getItem('kuruldu')) { localStorage.setItem('kvkk-onay', d); sessionStorage.setItem('kuruldu', '1') } }, deger)
    await page.goto('./')
    await onayla(page)
    expect(await kayit(page)).toBe('1')
  })
}

test('depolama kapalıysa sorulur; onay bu oturumda geçerli olur, paket açılır', async ({ page }) => {
  await page.addInitScript(() => {
    Object.defineProperty(window, 'localStorage', { configurable: true, get: () => { throw new DOMException('kapalı', 'SecurityError') } })
  })
  await page.goto('./')
  await onayla(page)
  await page.locator('#paket-sec').setInputFiles({ name: 'T.notauyumu', mimeType: '', buffer: testPaketi() })
  await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
  await expect(pencere(page)).toHaveCount(0)
})

test('yazı %200 iken pencere yana taşmaz, düğme görünür ve kullanılır', async ({ page }) => {
  await page.goto('./')
  await expect(pencere(page)).toBeVisible()
  await page.addStyleTag({ content: 'html { font-size: 200% !important; }' })
  const tasma = await pencere(page).evaluate((d) => ({ ic: d.scrollWidth - d.clientWidth, sayfa: d.getBoundingClientRect().right - window.innerWidth }))
  expect(tasma.ic).toBeLessThanOrEqual(1)
  expect(tasma.sayfa).toBeLessThanOrEqual(1)
  await tamam(page).scrollIntoViewIfNeeded()
  await expect(tamam(page)).toBeInViewport()
  await tamam(page).click()
  await expect(pencere(page)).toHaveCount(0)
})
