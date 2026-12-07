import { mkdirSync } from 'node:fs'
import { expect, test, type Page } from '@playwright/test'
import { KONTROL_BAS, kontrolPaketi, soylenmisKayit } from './yardimci'

// v5 DoD "ekran görüntüleri gerçek zincirden" (web): Kontrol ekranları, ürün motoruyla (gerçek çekirdek, Web Worker) analiz
// edilmiş sentetik kayıtlarla, aydınlık ve karanlık temada. Yalnız EKRAN_DIZIN verilince koşar (zorunlu koşuda değil):
//   npm run build && EKRAN_DIZIN=../docs/ekranlar/v5-kontrol npx playwright test tests/kontrol-ekranlar.spec.ts --project=telefon
// Eser: Test Korali (bu projenin sentetik test eseri; telif yok). Kayıtlar soylenmisKayit (gerçek ses yok).

const DIZIN = process.env.EKRAN_DIZIN

async function cek(page: Page, ad: string, tam = true) {
  const st = await page.addStyleTag({ content: '.alt-cubuk{position:static!important} #kontrol-alt-bosluk{display:none!important} #bildirim{display:none!important}' })
  await page.waitForTimeout(250)
  await page.screenshot({ path: `${DIZIN}/${ad}.png`, fullPage: tam })
  await st.evaluate((e) => e.remove())
}

for (const tema of ['light', 'dark'] as const) {
  test(`Kontrol ekranları (${tema})`, async ({ page }, info) => {
    test.skip(!DIZIN || info.project.name !== 'telefon', 'yalnız EKRAN_DIZIN ile, telefon profilinde')
    test.setTimeout(300_000)
    const d = `${DIZIN}/web-${tema}`
    mkdirSync(d, { recursive: true })
    const ad = (s: string) => `web-${tema}/${s}`
    await page.emulateMedia({ colorScheme: tema })
    await page.goto('./')
    await page.locator('#paket-sec').setInputFiles({ name: 'Test.nuk', mimeType: 'application/octet-stream', buffer: kontrolPaketi() })
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
    await page.locator('#geri').click()
    await page.locator('#sekme-kontrol').click()
    await page.locator('#kontrol-parti').selectOption({ label: 'Bas' })
    await cek(page, ad('k1-kontrol-bos'))
    // analiz ekranı (uzun kayıt: iletiler görünür kalsın)
    await page.locator('#kontrol-dosya').setInputFiles(soylenmisKayit(KONTROL_BAS.map((m, k) => m - (0.6 * k) / 31 + (k === 13 ? -2 : 0)), 22050, 0.7))
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol-analiz')
    await cek(page, ad('k2-analiz'), false)
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol-sonuc', { timeout: 120_000 })
    await cek(page, ad('k3-sonuc'))
    // A/B paneli
    await page.locator('.kontrol-hata[data-durum="hata"] .kontrol-dinle').first().click()
    await expect(page.locator('#kontrol-ab')).toHaveAttribute('data-faz', /^(dogrusu|senin)$/)
    await cek(page, ad('k4-ab'), false)
    await page.locator('#kontrol-ab-durdur').click()
    // "Bu sonuç yanlış" penceresi
    await page.locator('#kontrol-yanlis').click()
    await expect(page.getByRole('dialog')).toBeVisible()
    await cek(page, ad('k5-yanlis'), false)
    await page.keyboard.press('Escape')
    // bölümü çalış → eser sayfası → yeniden kontrol
    await page.locator('#kontrol-calis').click()
    await expect(page.locator('#eser-bolum')).toBeVisible()
    await cek(page, ad('k6-eser-bolum'), false)
    await page.locator('#eser-bolum-yeniden').click()
    await expect(page.locator('#kontrol-hedef')).toBeVisible()
    await cek(page, ad('k7-hedef'))
    // yer sorusu (eserde iki yerde geçen bölüm)
    await page.locator('#kontrol-hedef-vazgec').click()
    await page.locator('#kontrol-parti').selectOption({ label: 'Bas' })
    await page.locator('#kontrol-dosya').setInputFiles(soylenmisKayit(KONTROL_BAS.slice(0, 12)))
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol-soru', { timeout: 90_000 })
    await cek(page, ad('k8-yer-sorusu'))
    await page.locator('#kontrol-soru-vazgec').click()
    await cek(page, ad('k9-gecmis'))
  })
}
