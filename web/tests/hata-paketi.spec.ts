import { expect, test, type Page } from '@playwright/test'
import { unzipSync, strFromU8 } from 'fflate'
import { readFileSync } from 'node:fs'
import { sahteMikrofon, soyle, testPaketi } from './yardimci'

// EK3 X0: "Bu sonuç yanlış" hata dosyası. Web'de hazırlayan rolü yok: düğme yalnız Ayarlar → "Geliştirici yardımı"
// açıkken görünür. Dosya çekirdekte kurulur (Android ile aynı şema, docs/HATA-PAKETI.md); ağ çağrısı yok, indirilir.

async function gelistiriciYardimi(page: Page, acik: boolean) {
  await page.locator('#ayarlar').click()
  const anahtar = page.getByRole('switch', { name: 'Geliştirici yardımı' })
  await expect(anahtar).not.toBeChecked()
  if (acik) await anahtar.check()
  await page.getByRole('button', { name: 'Eserlere dön' }).click()
}

async function sonucaKadarSoyle(page: Page) {
  await page.locator('#paket-sec').setInputFiles({ name: 'Test.nuk', mimeType: 'application/octet-stream', buffer: testPaketi() })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await page.getByRole('radio', { name: /Bas/ }).click()
  await page.evaluate(() => { const r = document.querySelector<HTMLInputElement>('#gecikme')!; r.value = '0'; r.dispatchEvent(new Event('change')) })
  await soyle(page)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 40_000 })
}

async function paketiIndir(page: Page, not: string, kayit: boolean): Promise<{ ad: string; dosyalar: Record<string, Uint8Array> }> {
  await page.getByRole('button', { name: 'Bu sonuç yanlış' }).click()
  const pencere = page.getByRole('dialog', { name: 'Bu sonuç yanlış mı?' })
  await expect(pencere).toBeVisible()
  const kutu = pencere.getByRole('checkbox', { name: 'Ham kaydı ekle' })
  await expect(kutu).not.toBeChecked() // varsayılan kapalı (açık onay)
  await expect(pencere.locator('#hata-kvkk')).toContainText('hiçbir yere göndermez')
  await pencere.getByRole('textbox', { name: 'Kısa not (isteğe bağlı)' }).fill(not)
  if (kayit) await kutu.check()
  const indirme = page.waitForEvent('download')
  await pencere.getByRole('button', { name: 'Dosyayı hazırla' }).click()
  const d = await indirme
  return { ad: d.suggestedFilename(), dosyalar: unzipSync(new Uint8Array(readFileSync((await d.path())!))) }
}

test.beforeEach(async ({ page }) => {
  // Başsız tarayıcıda Web Share genelde yok; olsa da indirme yolu sınansın
  await page.addInitScript(() => { Object.defineProperty(Navigator.prototype, 'share', { configurable: true, value: undefined }) })
})

test('geliştirici yardımı açıkken hata dosyası indirilir; onaysız ses yok, onaylı kayit.wav var', async ({ page }) => {
  const istekler: string[] = []
  page.on('request', (r) => { if (!r.url().startsWith('http://localhost') && !r.url().startsWith('blob:') && !r.url().startsWith('data:')) istekler.push(r.url()) })
  await sahteMikrofon(page, 0)
  await page.goto('./')
  await gelistiriciYardimi(page, true)
  await sonucaKadarSoyle(page)

  const { ad, dosyalar } = await paketiIndir(page, 'arkada TV vardı', false)
  expect(ad).toMatch(/^nota-uyumu-hata-\d{8}-\d{6}\.zip$/)
  expect(Object.keys(dosyalar).sort()).toEqual(['analiz.json', 'hata.json'])
  const hata = JSON.parse(strFromU8(dosyalar['hata.json']))
  expect(hata).toMatchObject({
    bicim: 'nota-uyumu-hata', surum: 1, platform: 'web', not: 'arkada TV vardı', hamKayitVar: false, onay: { hamKayit: false },
    eser: { baslik: 'Test Korali', id: expect.stringMatching(/test-korali$/) }, parti: { lineId: 'p1-v1', ad: 'Bas' },
    olcuAraligi: { ilk: 1, son: 4 }, ayarlar: { yol: 'kulaklik', tempoYuzde: 100, gecikmeMs: 0, toleransCent: 25 },
  })
  expect(hata.uygulama.surum).toMatch(/^\d+\.\d+/)
  const analiz = JSON.parse(strFromU8(dosyalar['analiz.json']))
  expect(analiz.kareAlanlari).toEqual(['t', 'midi', 'hz', 'guvenilir'])
  expect(analiz.kareler.length).toBeGreaterThan(50)
  expect(analiz.notalar.length).toBe(4)
  expect(analiz.genel).toBeGreaterThan(0.5)

  // Onaylı: ses pakete girer (mono 16 bit, 22,05 kHz)
  const onayli = await paketiIndir(page, '', true)
  expect(Object.keys(onayli.dosyalar).sort()).toEqual(['analiz.json', 'hata.json', 'kayit.wav'])
  const wav = onayli.dosyalar['kayit.wav']
  expect(strFromU8(wav.subarray(0, 4))).toBe('RIFF')
  const v = new DataView(wav.buffer, wav.byteOffset)
  expect(v.getUint32(24, true)).toBe(22050)
  expect(v.getUint16(34, true)).toBe(16)
  expect(wav.length).toBeGreaterThan(44 + 22050 * 2 * 3) // en az 3 sn
  const h2 = JSON.parse(strFromU8(onayli.dosyalar['hata.json']))
  expect(h2.hamKayitVar).toBe(true)
  expect(h2.kayit.hiz).toBe(22050)
  expect(istekler).toEqual([]) // R-1: dış istek yok
})

test('geliştirici yardımı kapalıyken "Bu sonuç yanlış" düğmesi yok', async ({ page }) => {
  await sahteMikrofon(page, 0)
  await page.goto('./')
  await gelistiriciYardimi(page, false)
  await sonucaKadarSoyle(page)
  await expect(page.getByRole('button', { name: 'Sonucumu şefe gönder' })).toBeVisible()
  await expect(page.getByRole('button', { name: 'Bu sonuç yanlış' })).toHaveCount(0)
})
