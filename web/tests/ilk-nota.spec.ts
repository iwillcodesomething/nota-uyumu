import AxeBuilder from '@axe-core/playwright'
import { expect, test, type Page } from '@playwright/test'

// V16 (Android V2, V9, V12): "İlk notanı bul" ve "Zor aralıkları çalış" web'de. Ses ısınması eseri yerleşik olduğu için
// paket gerekmez; ilk parti (Soprano) açılır, ilk notası Do4 (MIDI 60).

async function isinmaAc(page: Page) {
  await page.goto('./')
  await page.locator('#isinma').click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
}

test('mikrofon açılamazsa pencere bunu söyler, Tekrar dinle yeniden açılır', async ({ page }) => {
  await page.addInitScript(() => {
    Object.defineProperty(MediaDevices.prototype, 'getUserMedia', { configurable: true, writable: true, value: async () => { throw new DOMException('izin yok', 'NotAllowedError') } })
  })
  await isinmaAc(page)
  await page.locator('#ilk-ses-bul').click()
  await expect(page.locator('#ilk-ses-baslik')).toHaveText('İlk notan: Do4')
  await expect(page.locator('#ilk-ses-durum')).toHaveText('Mikrofon açılamadı. Mikrofon iznini kontrol et.')
  await expect(page.locator('#ilk-ses-tekrar')).toBeEnabled()
})

test('hedef notayı tutan ses "Buldun" alır', async ({ page }, info) => {
  test.skip(info.project.name !== 'masaustu', 'sahte mikrofonlu dinleme bir tarayıcıda sınanır')
  // Sahte mikrofon: Do4 (261,63 Hz) sürekli; pencere çalmayı bitirince dinlemeye başlar
  await page.addInitScript(() => {
    Object.defineProperty(MediaDevices.prototype, 'getUserMedia', { configurable: true, writable: true, value: async () => {
      const c = new AudioContext()
      const o = c.createOscillator(); o.frequency.value = 261.63
      const g = c.createGain(); g.gain.value = 0.3
      const dest = c.createMediaStreamDestination()
      o.connect(g); g.connect(dest); o.start()
      return dest.stream
    } })
  })
  await isinmaAc(page)
  await page.locator('#ilk-ses-bul').click()
  await expect(page.locator('#ilk-ses-durum')).toHaveText('Buldun. Bu notayla başlayabilirsin.', { timeout: 20_000 })
})

test('zor aralıklar düğmesi aralık sayısını gösterir, Sonraki sıradaki aralığa geçer', async ({ page }) => {
  await page.addInitScript(() => {
    Object.defineProperty(MediaDevices.prototype, 'getUserMedia', { configurable: true, writable: true, value: async () => { throw new DOMException('izin yok', 'NotAllowedError') } })
  })
  await isinmaAc(page)
  const d = page.locator('#zor-sicrama')
  await expect(d).toHaveText(/^Zor aralıkları çalış \(\d+\)$/)
  await d.click()
  await expect(page.locator('#ilk-ses-baslik')).toHaveText(/^Aralık 1\/\d+: /)
  await expect(page.locator('#ilk-ses-tekrar')).toBeEnabled()
  await page.locator('#ilk-ses-sonraki').click()
  await expect(page.locator('#ilk-ses-baslik')).toHaveText(/^Aralık 2\/\d+: /)
})

// V21: pencere ve yeni düğmeler erişilebilirlik denetiminden geçer (axe-core, ciddi ve kritik ihlal yok)
test('ilk notanı bul penceresi erişilebilirlik denetimi', async ({ page }) => {
  await page.addInitScript(() => {
    Object.defineProperty(MediaDevices.prototype, 'getUserMedia', { configurable: true, writable: true, value: async () => { throw new DOMException('izin yok', 'NotAllowedError') } })
  })
  await isinmaAc(page)
  await page.locator('#ilk-ses-bul').click()
  await expect(page.locator('#ilk-ses-tekrar')).toBeEnabled()
  await expect(page.locator('#ilk-ses-ilerleme')).toHaveAttribute('aria-label', 'Notayı tutma süresi')
  const r = await new AxeBuilder({ page }).include('#ilk-ses').withTags(['wcag2a', 'wcag2aa', 'wcag21aa', 'wcag22aa']).analyze()
  expect(r.violations.filter((v) => v.impact === 'serious' || v.impact === 'critical').map((v) => v.id)).toEqual([])
})
