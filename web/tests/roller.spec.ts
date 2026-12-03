import { expect, test, type Page } from '@playwright/test'
import { mkdirSync, writeFileSync } from 'node:fs'
import { sahteMikrofon, soyle, testPaketi } from './yardimci'

// G7 §4.3 (docs/ROLLER.md): web oynatıcı yalnız korist rolündedir; hazırlayan araçlarının (Android'de "Eser hazırlayan
// benim" anahtarıyla açılanlar) hiçbiri web'de yoktur. Her ekranın düğmeleri test-results/roller-web.txt'ye yazılır.
const HAZIRLAYAN_YALNIZ = [
  'Eser hazırla', 'Fotoğraf çek', 'Galeriden', 'Ses kaydından parti çıkar',
  'Notayı düzelt', 'Kayıtla eşleştir', 'Formu düzelt', 'Parti kaydı ekle',
  'Nota nota ayrıntıyı dışa aktar (CSV)', 'Eser hazırlayan benim', 'ikiye böl', 'Bölmeyi kaldır',
]

async function dugmeler(page: Page): Promise<string[]> {
  return page.evaluate(() => {
    const gorunur = (e: Element) => { const r = (e as HTMLElement).getBoundingClientRect(); return r.width > 0 && r.height > 0 && !(e as HTMLElement).closest('[hidden], dialog:not([open])') }
    return [...new Set([...document.querySelectorAll('button, a[href], [role=button], label[for=paket-sec], label:has(input[type=radio])')]
      .filter(gorunur)
      .map((e) => (e.getAttribute('aria-label') ?? (e as HTMLElement).innerText ?? '').replace(/\s+/g, ' ').trim())
      .filter((t) => t.length > 0))]
  })
}

test('korist (web) ekranlarında hazırlayan düğmesi yok', async ({ page }, info) => {
  await sahteMikrofon(page, 0.4)
  const ekranlar: Record<string, string[]> = {}
  await page.goto('./')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  ekranlar['Kitaplık (boş)'] = await dugmeler(page)
  await page.locator('#paket-sec').setInputFiles({ name: 'Test.nuk', mimeType: 'application/octet-stream', buffer: testPaketi() })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  ekranlar['Eser'] = await dugmeler(page)
  await page.getByRole('radio', { name: /Bas/ }).click()
  await page.evaluate(() => { const r = document.querySelector<HTMLInputElement>('#gecikme')!; r.value = '0'; r.dispatchEvent(new Event('change')) })
  await soyle(page)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  ekranlar['Söyleme'] = await dugmeler(page)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 40_000 })
  ekranlar['Sonuç'] = await dugmeler(page)
  await page.locator('#geri').click()
  await page.locator('#geri').click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  ekranlar['Kitaplık'] = await dugmeler(page)
  await page.locator('#ayarlar').click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'ayarlar')
  ekranlar['Ayarlar'] = await dugmeler(page)
  mkdirSync('test-results', { recursive: true })
  writeFileSync(`test-results/roller-web-${info.project.name}.txt`, Object.entries(ekranlar).map(([k, v]) => `${k}: ${v.join(' | ')}`).join('\n') + '\n')
  const hepsi = Object.values(ekranlar).flat()
  const bulunan = HAZIRLAYAN_YALNIZ.filter((h) => hepsi.some((e) => e === h || e.startsWith(h + ' ') || e.endsWith(' ' + h)))
  expect(bulunan).toEqual([])
  // Korist düğmeleri yerinde (rol tablosunun karşı denetimi)
  for (const k of ['Dinle', 'Söyle']) expect(ekranlar['Eser']).toContain(k)
  expect(ekranlar['Sonuç']).toContain('Tekrar söyle')
})
