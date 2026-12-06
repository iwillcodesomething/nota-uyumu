import { expect, test, type Page } from '@playwright/test'
import { kayma, kaymaCumlesi, tonCumlesiAyarli, tonDegeri, type KNota, type KSonuc } from '../src/kontrol-tur'
import { KONTROL_BAS, kontrolPaketi, soylenmisKayit } from './yardimci'

// v5 hikâye 5 (web): "Mutlak değerlendirme" anahtarı (ton düzeltmesi kapatılır; çekirdek KontrolAyari.mutlak) ve yavaş
// kayma grafiği (çekirdek TonKestirimi: ton(t) = kaymaCent + egimCentDk/60 · t). İlk bölüm Node'da, ikinci bölüm tarayıcıda
// ürün motoruyla. Kayıtlar sentetiktir (soylenmisKayit; gerçek kayıt yok).

const n = (i: number, bas: number, cent: number | null, durum: KNota['durum'] = 'DOGRU'): KNota =>
  ({ i, olcu: 1 + Math.floor(i / 4), midi: 60, bas, son: bas + 0.5, durum, cent, ms: null, gri: durum === 'DEGERLENDIRILEMEDI' ? 'SESSIZ' : null })
const sonuc = (notalar: KNota[], ton: KSonuc['ton'], eslik = false): KSonuc =>
  ({ surum: 2, eserId: 'e', parti: 'A', kaynak: 'NOTA', yer: { tur: 'bulundu', olcuBas: 1, olcuSon: 8, kayitBasSn: 0 }, notalar, hatalar: [], ton, eslikGuvenilmez: eslik })

test.describe('genel ton ve kayma (Node)', () => {
  test.beforeEach(({}, info) => { test.skip(info.project.name !== 'masaustu', 'Node denetimi; bir kez koşması yeter') })

  test('kayma noktaları ham sapmadır (göreli sapma + ton); mutlakta olduğu gibi; gri, kaba hata ve eşlikte yok', () => {
    const ton = { kaymaCent: -10, egimCentDk: -60 } // dakikada 60 cent pesleşme: t=30 sn'de −40
    expect(tonDegeri(ton, 30)).toBeCloseTo(-40)
    const s = sonuc([n(0, 0, 2), n(1, 29.75, -3), n(2, 59.75, 1), n(3, 10, null, 'DEGERLENDIRILEMEDI'), n(4, 20, 400, 'HATALI')], ton)
    const k = kayma(s)!
    expect(k.noktalar.map((p) => Math.round(p.cent))).toEqual([-8, -43, -69]) // gri ve oktav hatası (kaba) dışarıda
    expect(k.tonBas).toBeCloseTo(-10.25)
    expect(k.tonSon).toBeCloseTo(-70) // son noktanın ortası t = 60 sn
    expect(kaymaCumlesi(k)).toBe('Başta biraz pes, sonda yarım ses pes. Kayıt ilerledikçe giderek pesleştin.')
    expect(kayma(s, true)!.noktalar.map((p) => p.cent)).toEqual([2, -3, 1])
    expect(kayma(sonuc(s.notalar, null))).toBeNull()
    expect(kayma(sonuc(s.notalar, ton, true))).toBeNull()
    expect(kayma(sonuc(s.notalar.slice(0, 2), ton))).toBeNull()
    const sabit = kayma(sonuc([n(0, 0, 0), n(1, 10, 0), n(2, 20, 0)], { kaymaCent: -100, egimCentDk: 0 }))!
    expect(kaymaCumlesi(sabit)).toBe('Başta yarım ses pes, sonda yarım ses pes. Ton kayıt boyunca aşağı yukarı aynı kaldı.')
  })

  test('ton cümlesi: mutlakta "düzeltilmeden"; ton küçükse ya da kapalıyken eski cümle', () => {
    const ton = { kaymaCent: -30, egimCentDk: 0 }
    expect(tonCumlesiAyarli(ton, false)).toBe('Genel olarak biraz pes söyledin. Notalar bu kayma düzeltilerek değerlendirildi.')
    expect(tonCumlesiAyarli(ton, true)).toBe('Genel olarak biraz pes söyledin. Mutlak değerlendirme açık: notalar bu kayma düzeltilmeden değerlendirildi.')
    expect(tonCumlesiAyarli({ kaymaCent: 120, egimCentDk: 0 }, true)).toContain('yarım ses tiz söyledin. Mutlak değerlendirme açık')
    expect(tonCumlesiAyarli({ kaymaCent: 5, egimCentDk: 0 }, true)).toBe('Genel olarak perden doğru söyledin.')
    expect(tonCumlesiAyarli(null, true)).toBeNull()
  })
})

// ------------------------------------------------------------------ tarayıcı

async function kontrolAc(page: Page) {
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'Test.nuk', mimeType: 'application/octet-stream', buffer: kontrolPaketi() })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await page.locator('#geri').click()
  await page.locator('#sekme-kontrol').click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol')
  await page.locator('#kontrol-parti').selectOption({ label: 'Bas' })
}

/**
 * Bas ölçü 1–8, yavaş (0,7 sn arayla, ~23 sn: eğim kestirilir), −30 centten −110 cente giderek pesleşen. Başta da pes:
 * özet cümlesi çekirdeğin kayıt başındaki tonunu (kaymaCent, t = 0) söyler; 0'dan başlayan kaymada "perden doğru" derdi.
 */
const PESLESEN = () => soylenmisKayit(KONTROL_BAS.map((m, k) => m - 0.3 - (0.8 * k) / (KONTROL_BAS.length - 1)), 22050, 0.7)

async function sonucBekle(page: Page) {
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol-sonuc', { timeout: 90_000 })
}

test.describe('Kontrol: mutlak değerlendirme ve kayma grafiği (hikâye 5)', () => {
  test('giderek pesleşen kayıt: kayma grafiği ve cümlesi; mutlak açıkken notalar düzeltilmez, kırmızı artar; ayar kalıcı', async ({ page }) => {
    await kontrolAc(page)
    const anahtar = page.getByRole('switch', { name: 'Mutlak değerlendirme' })
    await expect(anahtar).not.toBeChecked() // varsayılan kapalı
    await expect(page.locator('#kontrol-mutlak-aciklama')).toContainText('her nota yazılı perdesine göre')
    await page.locator('#kontrol-dosya').setInputFiles(PESLESEN())
    await sonucBekle(page)
    await expect(page.locator('#kontrol-ton')).toContainText('düzeltilerek değerlendirildi')
    await expect(page.locator('#kontrol-kayma')).toBeVisible()
    await expect(page.locator('#kontrol-kayma-ozet')).toContainText('Kayıt ilerledikçe giderek pesleştin.')
    await expect(page.locator('#kontrol-kayma-grafik')).toHaveAttribute('aria-label', /^Ton grafiği\. /)
    expect(await page.locator('.kayma-nokta').count()).toBeGreaterThanOrEqual(20)
    // ton çizgisi soldan sağa iner (SVG'de y aşağı doğru büyür)
    const [y1, y2] = await page.locator('#kontrol-kayma-ton').evaluate((e) => [Number(e.getAttribute('y1')), Number(e.getAttribute('y2'))])
    expect(y2).toBeGreaterThan(y1 + 10)
    const goreliHata = await page.locator('.porte-daire[data-durum="HATALI"]').count()

    // mutlak açık: aynı kayıt
    await page.locator('#geri').click()
    await page.locator('#kontrol-parti').selectOption({ label: 'Bas' })
    await page.getByRole('switch', { name: 'Mutlak değerlendirme' }).check()
    await page.locator('#kontrol-dosya').setInputFiles(PESLESEN())
    await sonucBekle(page)
    await expect(page.locator('#kontrol-ton')).toContainText('Mutlak değerlendirme açık: notalar bu kayma düzeltilmeden değerlendirildi.')
    await expect(page.locator('#kontrol-kayma-ozet')).toContainText('giderek pesleştin')
    const mutlakHata = await page.locator('.porte-daire[data-durum="HATALI"]').count()
    expect(mutlakHata, `göreli ${goreliHata}, mutlak ${mutlakHata}`).toBeGreaterThan(goreliHata)
    // ayar bu cihazda kalır
    await page.reload()
    await page.locator('#sekme-kontrol').click()
    await expect(page.getByRole('switch', { name: 'Mutlak değerlendirme' })).toBeChecked()
  })
})
