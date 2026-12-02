// Erişilebilirlik (WCAG 2.2 AA; audit-accessibility skill'i): her ekranda axe-core, aydınlık ve karanlık temada.
// Ciddi (serious) ya da kritik (critical) ihlal testi düşürür. Ayrıca: her etkileşimli öğenin erişilebilir adı var,
// dokunma hedefleri en az 44×44 px, klavyeyle ayar değiştirince odak yerinde kalır.
import AxeBuilder from '@axe-core/playwright'
import { expect, test, type Page } from '@playwright/test'
import { sahteMikrofon, testPaketi } from './yardimci'

const ETIKETLER = ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa', 'best-practice']

async function denetle(page: Page, ekran: string) {
  const sonuc: string[] = []
  for (const tema of ['light', 'dark'] as const) {
    await page.emulateMedia({ colorScheme: tema })
    // Tema değişince düğme zemini 150 ms geçişle değişir; axe geçişin ortasını ölçmesin
    await page.waitForTimeout(400)
    const r = await new AxeBuilder({ page }).withTags(ETIKETLER).analyze()
    for (const v of r.violations) {
      if (v.impact === 'serious' || v.impact === 'critical') {
        sonuc.push(`${ekran} (${tema}): ${v.id} [${v.impact}] ${v.nodes.slice(0, 3).map((n) => n.target.join(' ')).join(' | ')}`)
      }
    }
  }
  await page.emulateMedia({ colorScheme: 'light' })
  // Ad ve dokunma hedefi: görünür her etkileşimli öğe
  const sorunlar = await page.evaluate(() => {
    const out: string[] = []
    const els = [...document.querySelectorAll<HTMLElement>('a[href],button,input,select,textarea,summary,[role=radio],[role=button],[tabindex="0"]')]
    for (const el of els) {
      if ((el as HTMLInputElement).type === 'hidden' || (el as HTMLInputElement).type === 'file') continue
      const st = getComputedStyle(el)
      if (st.visibility === 'hidden' || st.display === 'none') continue
      // Etiketin içindeki onay kutusunda dokunulan yer bütün etiket satırıdır
      const hedef = el.closest('label') ?? el
      const q = hedef.getBoundingClientRect()
      if (q.width === 0 && q.height === 0) continue
      const ad = (el.getAttribute('aria-label') || (el.getAttribute('aria-labelledby') ? document.getElementById(el.getAttribute('aria-labelledby')!)?.textContent : '')
        || (el as HTMLInputElement).labels?.[0]?.textContent || el.textContent || '').trim()
      const kim = `${el.tagName.toLowerCase()}${el.id ? '#' + el.id : ''} "${ad.slice(0, 30)}"`
      if (!ad) out.push(`adsız: ${kim}`)
      if (Math.round(q.width) < 44 || Math.round(q.height) < 44) out.push(`44 px altı: ${kim} ${Math.round(q.width)}×${Math.round(q.height)}`)
    }
    return out
  })
  return [...sonuc, ...sorunlar.map((s) => `${ekran}: ${s}`)]
}

test('erişilebilirlik: bütün ekranlar (axe ciddi/kritik ihlal yok, adlar, 44 px hedefler)', async ({ page }, info) => {
  test.skip(info.project.name === 'iphone', 'axe denetimi Chromium projelerinde')
  test.setTimeout(120_000)
  await sahteMikrofon(page, 0)
  const sorunlar: string[] = []
  await page.goto('./')
  await expect(page.getByRole('heading', { name: 'Nota Uyumu' })).toBeVisible()
  sorunlar.push(...await denetle(page, 'kitaplik-bos'))
  // Görev 6 D1: yardım ve lisanslar Ayarlar'da
  await page.getByRole('button', { name: 'Ayarlar' }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'ayarlar')
  sorunlar.push(...await denetle(page, 'ayarlar'))
  await page.getByText('Gruptan gelen dosyayı nasıl açarım?').click()
  sorunlar.push(...await denetle(page, 'ayarlar-yardim'))
  await page.getByRole('link', { name: 'lisanslar' }).click()
  await expect(page.locator('dialog')).toBeVisible()
  sorunlar.push(...await denetle(page, 'lisans-penceresi'))
  await page.keyboard.press('Escape')
  await expect(page.locator('dialog')).toHaveCount(0)
  await page.locator('#geri').click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  await page.locator('#paket-sec').setInputFiles({ name: 'Test.notauyumu', mimeType: '', buffer: testPaketi() })
  await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
  await page.getByText('Gecikme ayarı').click()
  sorunlar.push(...await denetle(page, 'eser'))
  await page.locator('#geri').click()
  await expect(page.locator('.eser')).toHaveCount(1)
  sorunlar.push(...await denetle(page, 'kitaplik'))
  await page.locator('.eser').click()
  await page.getByRole('radio', { name: /Bas/ }).click()
  await page.evaluate(() => { const r = document.querySelector<HTMLInputElement>('#gecikme')!; r.value = '0'; r.dispatchEvent(new Event('change')) })
  // K-024: Söyle'nin kulaklık sorusu (iki adımı da)
  await page.getByRole('button', { name: 'Söyle', exact: true }).click()
  sorunlar.push(...await denetle(page, 'soyle-soru'))
  await page.getByRole('button', { name: 'Kulaklık tak', exact: true }).click()
  sorunlar.push(...await denetle(page, 'soyle-bekle'))
  await page.getByRole('button', { name: 'Başla', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  sorunlar.push(...await denetle(page, 'calisma'))
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 40_000 })
  sorunlar.push(...await denetle(page, 'sonuc'))
  expect(sorunlar).toEqual([])
})

test('klavye: parti oklarla seçilir, ayar değişince odak ve kaydırma yeri korunur, ekran değişince odak başlıkta', async ({ page }, info) => {
  test.skip(info.project.name === 'iphone', 'klavye denetimi Chromium projelerinde')
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'Test.notauyumu', mimeType: '', buffer: testPaketi() })
  await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeFocused()
  // Radyo grubu tek Tab durağı; ok tuşu seçimi değiştirir ve odak yeni seçili partide kalır
  await page.getByRole('radio', { name: /Soprano/ }).focus()
  await page.keyboard.press('ArrowDown')
  await expect(page.getByRole('radio', { name: /Bas/ })).toHaveAttribute('aria-checked', 'true')
  await expect(page.getByRole('radio', { name: /Bas/ })).toBeFocused()
  await expect(page.getByRole('radio', { name: /Soprano/ })).toHaveAttribute('tabindex', '-1')
  // Tolerans düğmesi: ekran yeniden çizilir, odak aynı düğmede, sayfa başa sıçramaz
  const titiz = page.getByRole('button', { name: /Rahat/ }) // Görev 4: seçenekler Normal (±25) ve Rahat (±40)
  await titiz.scrollIntoViewIfNeeded()
  const once = await page.evaluate(() => window.scrollY)
  await titiz.focus()
  await page.keyboard.press('Enter')
  await expect(titiz).toHaveAttribute('aria-pressed', 'true')
  await expect(titiz).toBeFocused()
  expect(Math.abs((await page.evaluate(() => window.scrollY)) - once)).toBeLessThan(2)
  // Sürgü: klavyeyle değişince odak sürgüde kalır
  const kendi = page.locator('#kendi')
  await kendi.focus()
  await page.keyboard.press('ArrowLeft')
  await expect(kendi).toBeFocused()
})

// KVKK onay penceresi (src/onay.ts): ön onay kaldırılır, pencere axe ile iki temada ve 44 px hedeflerle denetlenir
test.describe('onay penceresi', () => {
  test.use({ storageState: { cookies: [], origins: [] } })
  test('erişilebilirlik: KVKK onay penceresi ve gizlilik metni (axe ciddi/kritik ihlal yok, adlar, 44 px hedefler)', async ({ page }, info) => {
    test.skip(info.project.name === 'iphone', 'axe denetimi Chromium projelerinde')
    await page.goto('./')
    await expect(page.getByRole('dialog', { name: 'Başlamadan önce' })).toBeVisible()
    const sorunlar = await denetle(page, 'onay')
    await page.getByRole('link', { name: 'Gizlilik metnini oku' }).click()
    await expect(page.getByRole('dialog', { name: 'Gizlilik' })).toBeVisible()
    sorunlar.push(...await denetle(page, 'onay-gizlilik'))
    expect(sorunlar).toEqual([])
  })
})
