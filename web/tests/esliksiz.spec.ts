// Eşliksiz söyle (K-024): kulaklık yokken uygulama yalnız başlangıç notasını verir, sonra susar; tempo ekranda
// görsel vuruşla gelir; mikrofon yalnız koristi duyar ve normal puanlanır. Hoparlörle puanlama arayüzde yok.
import { expect, test, type Page } from '@playwright/test'
import { sahteMikrofon, soyle, testPaketi } from './yardimci'

async function paketAc(page: Page) {
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'Test Konseri.notauyumu', mimeType: 'application/octet-stream', buffer: testPaketi() })
  await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
  await page.getByRole('radio', { name: /Bas/ }).click()
  await page.evaluate(() => { const r = document.querySelector<HTMLInputElement>('#gecikme')!; r.value = '0'; r.dispatchEvent(new Event('change')) })
}

/**
 * Hoparlöre giden ses: hoparlöre (destination) bağlanan her düğüm ayrıca bir çözümleyiciye bağlanır; 20 ms'de bir
 * son pencerenin en büyük genliği ses bağlamı saatiyle kaydedilir (window.__nuCikis).
 */
async function cikisiDinle(page: Page) {
  await page.addInitScript(() => {
    const w = window as unknown as Record<string, any>
    const asil = AudioNode.prototype.connect as (...a: unknown[]) => unknown
    w.__nuCikis = [] as Array<[number, number]>
    function cozumleyici(c: BaseAudioContext): AnalyserNode {
      if (!w.__nuCozumleyici) {
        const a = (c as AudioContext).createAnalyser(); a.fftSize = 1024
        w.__nuCozumleyici = a
        const veri = new Float32Array(a.fftSize)
        setInterval(() => {
          a.getFloatTimeDomainData(veri)
          let m = 0
          for (const v of veri) m = Math.max(m, Math.abs(v))
          w.__nuCikis.push([c.currentTime, m])
        }, 20)
      }
      return w.__nuCozumleyici
    }
    ;(AudioNode.prototype as unknown as { connect: unknown }).connect = function (this: AudioNode, hedef: unknown, ...r: unknown[]) {
      const sonuc = asil.call(this, hedef, ...r)
      if (hedef instanceof AudioDestinationNode) asil.call(this, cozumleyici(this.context))
      return sonuc
    }
  })
}

test('Söyle kulaklık için sorar: iki seçenek var, hoparlör seçeneği yok', async ({ page }) => {
  await paketAc(page)
  await expect(page.locator('#kulaklik')).toHaveCount(0)
  await page.getByRole('button', { name: 'Söyle', exact: true }).click()
  const soru = page.getByRole('dialog', { name: 'Kulaklık takılı mı?' })
  await expect(soru).toBeVisible()
  await expect(soru.getByRole('button', { name: 'Kulaklık tak', exact: true })).toBeVisible()
  await expect(soru.getByRole('button', { name: 'Eşliksiz söyle', exact: true })).toBeVisible()
  await expect(soru.getByRole('switch', { name: 'Başlangıçta akoru da çal' })).toBeVisible()
  await expect(page.getByText(/hoparlör modu|hoparlörle söyle/i)).toHaveCount(0)
  // Kulaklık tak: takınca Başla
  await soru.getByRole('button', { name: 'Kulaklık tak', exact: true }).click()
  await expect(soru).toContainText(`Kulaklığı tak, sonra Başla'ya bas.`)
  await expect(soru.getByRole('button', { name: 'Başla', exact: true })).toBeFocused()
  await soru.getByRole('button', { name: 'Vazgeç', exact: true }).click()
  await expect(page.getByRole('dialog')).toHaveCount(0)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
})

for (const [ad, kaydirma] of [['doğru söyleyen yüksek puan alır', 0], ['yanlış perdeden söyleyen düşük puan alır', 3]] as const) {
  test(`eşliksiz söyle: başlangıç notasından sonra hiç ses çıkmaz, vuruş görünür; ${ad}`, async ({ page }) => {
    await cikisiDinle(page)
    await sahteMikrofon(page, kaydirma)
    await paketAc(page)
    await soyle(page, 'esliksiz')
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
    await expect(page.locator('#durum')).toContainText('Eşliksiz')
    const vurus = page.getByRole('img', { name: 'Tempo vuruşu' })
    await expect(vurus).toBeVisible()
    await expect(page.locator('.vurus-nokta')).toHaveCount(4, { timeout: 5_000 })
    await expect(page.locator('.vurus-nokta[data-simdi="1"]')).toHaveCount(1)
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 30_000 })
    const yuzde = Number((await page.locator('#yuzde').innerText()).replace(/\D/g, ''))
    if (kaydirma === 0) expect(yuzde).toBeGreaterThanOrEqual(80)
    else expect(yuzde).toBeLessThan(30)
    // Ses çıkışı: başlangıç notası duyulur, sustuğu andan oturumun sonuna kadar tam sessizlik
    const { bilgi, cikis } = await page.evaluate(() => {
      const w = window as unknown as Record<string, any>
      return { bilgi: w.__nuTestBilgi as { t0: number; kayma: number; esliksizSessizlik: number }, cikis: w.__nuCikis as Array<[number, number]> }
    })
    const sessizAn = bilgi.t0 + (bilgi.esliksizSessizlik - bilgi.kayma)
    const once = cikis.filter(([t]) => t > bilgi.t0 + 0.1 && t < sessizAn - 0.1).map(([, m]) => m)
    const sonra = cikis.filter(([t]) => t > sessizAn + 0.15).map(([, m]) => m)
    console.log(`ESLIKSIZ_WEB yuzde=${yuzde} once_max=${Math.max(...once).toFixed(3)} sonra_max=${Math.max(...sonra)} sonra_olcum=${sonra.length}`)
    expect(Math.max(...once)).toBeGreaterThan(0.02)
    expect(sonra.length).toBeGreaterThan(100) // ≈ 8 sn'lik eser boyunca
    expect(Math.max(...sonra)).toBe(0)
  })
}

test('hareket azaltma tercihinde vuruş yanıp sönmez: sabit gösterge ve metin', async ({ page }) => {
  await page.emulateMedia({ reducedMotion: 'reduce' })
  await sahteMikrofon(page, 0)
  await paketAc(page)
  await soyle(page, 'esliksiz')
  await expect(page.locator('#vurus-metni')).toHaveText(/^Vuruş [1-4] \/ 4$/, { timeout: 5_000 })
  const simdiki = page.locator('.vurus-nokta[data-simdi="1"]')
  await expect(simdiki).toHaveCount(1)
  // Vuruştan sonra da tam görünür kalır (sönmez)
  await page.waitForTimeout(400)
  expect(await page.locator('.vurus-nokta[data-simdi="1"]').evaluate((e) => (e as HTMLElement).style.opacity)).toBe('1')
  await page.getByRole('button', { name: 'Bitir', exact: true }).click()
})
