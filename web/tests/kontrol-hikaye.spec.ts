import { readFileSync } from 'node:fs'
import { expect, test, type Page } from '@playwright/test'
import { KONTROL_BAS, kontrolPaketi, soylenmisKayit, wav } from './yardimci'

// v5 K10: GOREV-v5-KONTROL §B kullanıcı hikâyelerinin web kabul testleri (tarayıcıda, ÜRÜN motoru: gerçek çekirdek,
// Web Worker). Kayıtlar sentetiktir (soylenmisKayit; gerçek kayıt yok). Web'de olmayan yetenekler (PDF'ten nota okuma ve
// referans sesten nota çıkarma: K-048, yalnız Android) burada sınanmaz; liste docs/olcumler/v5-dod-envanter.md'de.
// Hikâye 1'in web karşılığı: eser telefonda (PDF'ten) hazırlanıp paketle gelir. Hikâye 6 (A/B dinleme) ve analiz
// sırasında "sekme açık kalmalı" iletisi tests/kontrol-ab.spec.ts'te.

async function kontrolAc(page: Page) {
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'Test.nuk', mimeType: 'application/octet-stream', buffer: kontrolPaketi() })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await page.locator('#geri').click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  await page.locator('#sekme-kontrol').click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol')
  await page.locator('#kontrol-parti').selectOption({ label: 'Bas' })
}

/** Bas partisinin [bas]..[son] ölçüleri; [cent] bütün notalarda kayma; [degistir] (sıra, midi) → söylenen midi. */
function basKaydi(bas: number, son: number, cent = 0, degistir: (k: number, m: number) => number = (_k, m) => m) {
  return soylenmisKayit(KONTROL_BAS.slice((bas - 1) * 4, son * 4).map((m, k) => degistir(k, m) + cent / 100))
}

async function sonucBekle(page: Page) {
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol-sonuc', { timeout: 90_000 })
}

async function dogruYuzde(page: Page): Promise<number> {
  const t = (await page.locator('#kontrol-dogru').textContent()) ?? ''
  return Number(/%(\d+)/.exec(t)?.[1] ?? -1)
}

test.describe('Kontrol kullanıcı hikâyeleri (web)', () => {
  // 2. "Hocanın gruba attığı Bas kaydına göre, WhatsApp'tan attığım kendi sesli mesajımı kontrol etmek istiyorum."
  // Web'de karşılaştırma kaynağı paketteki nota (referans sesten nota çıkarma yalnız Android, K-048); sesli mesajın
  // kendisi (Ogg/Opus, 16 kHz, 24 kbit/sn; tests/veri/whatsapp-bas-3-6.opus, sentetik) açılıp kontrol edilir.
  test('hikâye 2: WhatsApp sesli mesajı (Ogg/Opus) açılır ve hatası yerinde bulunur', async ({ page }) => {
    await kontrolAc(page)
    await page.locator('#kontrol-dosya').setInputFiles({
      name: 'PTT-20261206-WA0001.opus', mimeType: 'audio/ogg', buffer: readFileSync(new URL('./veri/whatsapp-bas-3-6.opus', import.meta.url)),
    })
    await sonucBekle(page)
    await expect(page.locator('#kontrol-ozet')).toContainText('Bas partisi, ölçü 3–6')
    const satirlar = await page.locator('.kontrol-hata[data-durum="hata"] .kontrol-metin').allTextContents()
    expect(satirlar.some((s) => s.startsWith('Ölçü 4: '))).toBe(true)
  })

  // K-109 (Bitti C): mikrofon kapalıyken alınmış sessiz kayıt analize girmez; ne yapılacağını söyleyen ileti görünür
  // (Android KontrolHikayeTest.hikaye9 ile aynı metin).
  test('sessiz kayıtta anlaşılır ileti, analiz yapılmaz', async ({ page }) => {
    await kontrolAc(page)
    await page.locator('#kontrol-dosya').setInputFiles({ name: 'sessiz.wav', mimeType: 'audio/wav', buffer: Buffer.from(wav(new Float32Array(22050 * 6))) })
    await expect(page.locator('#bildirim')).toHaveText('Kayıtta ses duyulmadı. Mikrofonun önü açık olsun, telefonu yakına koyup yeniden kaydet ya da başka bir kayıt seç.', { timeout: 30_000 })
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol')
  })

  // 4. "Eserin yalnız ortasını kaydettim; uygulama yerini kendisi bulsun."
  test('hikâye 4: eserin ortası (ölçü 2–5) kendiliğinden bulunur, ölçü sorulmaz', async ({ page }) => {
    await kontrolAc(page)
    await page.locator('#kontrol-dosya').setInputFiles(basKaydi(2, 5))
    await sonucBekle(page)
    await expect(page.locator('#kontrol-ozet')).toContainText('Bas partisi, ölçü 2–5')
    await expect(page.locator('.kontrol-hata[data-durum="hata"]')).toHaveCount(0)
  })

  // 5. "Eşliksiz söyledim ve hepsi biraz pes; her nota kırmızı olmasın, genel pesliği ayrıca söylesin."
  test('hikâye 5: bütün notalar 40 cent pes: kırmızı yok, genel pesliği söylenir', async ({ page }) => {
    await kontrolAc(page)
    await page.locator('#kontrol-dosya').setInputFiles(basKaydi(3, 6, -40))
    await sonucBekle(page)
    await expect(page.locator('#kontrol-ton')).toContainText(/^Genel olarak .* pes söyledin\./)
    await expect(page.locator('.kontrol-hata[data-durum="hata"]')).toHaveCount(0)
    expect(await dogruYuzde(page)).toBeGreaterThanOrEqual(90)
  })

  // 7. "Hatalı bölümü yavaşlatıp döngüde çalışıp, yalnız o bölümü yeniden kaydedip ilerlememi görmek istiyorum."
  test('hikâye 7: "Bu bölümü çalış" o ölçülerle açar, yavaşlatılır; yeniden kayıtta önce/sonra ilerleme görünür', async ({ page }) => {
    await kontrolAc(page)
    await page.locator('#kontrol-dosya').setInputFiles(basKaydi(3, 6, 0, (k, m) => (k === 5 || k === 6 ? m - 2 : m)))
    await sonucBekle(page)
    const once = await dogruYuzde(page)
    await expect(page.locator('#kontrol-calis')).toContainText(/^Bu bölümü çalış: Ölçü 4/)
    await page.locator('#kontrol-calis').click()
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
    await expect(page.locator('#ilk')).toHaveValue('4')
    await expect(page.locator('#son')).toHaveValue('4')
    // yavaşlat (%60)
    await page.locator('#tempo').fill('60')
    await page.locator('#tempo').dispatchEvent('change')
    await expect(page.locator('#tempo')).toHaveValue('60')
    // aynı bölümü yeniden kaydet ve kontrol et (bu kez doğru)
    await page.locator('#geri').click()
    await page.locator('#sekme-kontrol').click()
    await page.locator('#kontrol-parti').selectOption({ label: 'Bas' })
    await page.locator('#kontrol-dosya').setInputFiles(basKaydi(3, 6))
    await sonucBekle(page)
    await expect(page.locator('#kontrol-once-sonra')).toContainText('Önceki kontrole göre')
    expect(await dogruYuzde(page)).toBeGreaterThan(once)
    await expect(page.locator('#kontrol-zaman .kontrol-zaman-satir')).toHaveCount(2)
  })

  // 7 (web, eser sayfası): "Bu bölümü çalış" ile gelinen eser sayfasında "Bu bölümü yeniden kontrol et": Kontrol eser ve
  // parti sorulmadan açılır, yalnız o bölümün kaydı kontrol edilir, önce/sonra görünür (Android ESER_BOLUM_YENIDEN ile aynı).
  test('hikâye 7: eser sayfasından "Bu bölümü yeniden kontrol et"; eser ve parti sorulmaz, önce/sonra görünür', async ({ page }) => {
    await kontrolAc(page)
    await page.locator('#kontrol-dosya').setInputFiles(basKaydi(3, 6, 0, (k, m) => (k === 5 || k === 6 ? m - 2 : m)))
    await sonucBekle(page)
    const once = await dogruYuzde(page)
    await page.locator('#kontrol-calis').click()
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
    await expect(page.locator('#eser-bolum-metni')).toHaveText('Kontrol sonucundan çalışıyorsun: Bas partisi, Ölçü 4')
    await page.locator('#eser-bolum-yeniden').click()
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol')
    await expect(page.locator('#kontrol-hedef')).toContainText('Hazır: Test Korali, Bas partisi')
    await expect(page.locator('#kontrol-hedef')).toContainText('Ölçü 4 için bir kayıt seç ya da şimdi kaydet. Eser ve parti sorulmaz.')
    await expect(page.locator('#kontrol-eser')).toBeHidden()
    await expect(page.locator('#kontrol-parti')).toBeHidden()
    // yalnız bölümden itibaren yeniden kaydedilir (ölçü 4–6), bu kez doğru
    await page.locator('#kontrol-dosya').setInputFiles(basKaydi(4, 6))
    await sonucBekle(page)
    await expect(page.locator('#kontrol-ozet')).toContainText('Bas partisi, ölçü 4–6')
    await expect(page.locator('#kontrol-once-sonra')).toContainText('Önceki kontrole göre')
    expect(await dogruYuzde(page)).toBeGreaterThan(once)
    // bölüm başlığı yeniden kontrolden sonra kalkar; "Kaydımı kontrol et" eser ve partiyi seçili açar, Vazgeç seçicileri geri getirir
    await page.locator('#geri').click()
    await page.locator('#sekme-calis').click()
    await page.locator('.satir-btn.eser').filter({ hasText: 'Test Korali' }).first().click()
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
    await expect(page.locator('#eser-bolum')).toHaveCount(0)
    await page.getByRole('radio', { name: /Bas/ }).click()
    await page.locator('#eser-kontrol').click()
    await expect(page.locator('#kontrol-hedef')).toContainText('Hazır: Test Korali, Bas partisi')
    await expect(page.locator('#kontrol-hedef')).toContainText('Bir kayıt seç ya da şimdi kaydet. Eser ve parti sorulmaz.')
    await page.locator('#kontrol-hedef-vazgec').click()
    await expect(page.locator('#kontrol-hedef')).toHaveCount(0)
    await expect(page.locator('#kontrol-parti')).toBeVisible()
  })

  // 8. "Uzun kaydın analizi ekran kapalıyken bitsin, bildirim gelsin." Web karşılığı: analiz Web Worker'da koşar, arayüz
  // donmaz (ekran kapalı analiz ve bildirim yalnız Android; web'de sekme arka plandayken tarayıcı işi askıya alabilir).
  test('hikâye 8: uzun kaydın analizi Web Worker\'da, arayüz donmadan biter', async ({ page }) => {
    await kontrolAc(page)
    await page.evaluate(() => {
      const w = window as unknown as { __enUzun: number }
      w.__enUzun = 0
      let son = performance.now()
      setInterval(() => { const t = performance.now(); w.__enUzun = Math.max(w.__enUzun, t - son); son = t }, 50)
    })
    // Bas ölçü 1–8, iki kez arka arkaya (~33 sn)
    const iki = [...KONTROL_BAS, ...KONTROL_BAS]
    await page.locator('#kontrol-dosya').setInputFiles(soylenmisKayit(iki))
    await expect(page.locator('body')).toHaveAttribute('data-ekran', /^kontrol-(sonuc|soru)$/, { timeout: 120_000 })
    await expect(page.locator('body')).toHaveAttribute('data-kontrol', 'worker')
    const enUzun = await page.evaluate(() => (window as unknown as { __enUzun: number }).__enUzun)
    expect(enUzun, 'ana iş parçacığında en uzun kesinti (ms)').toBeLessThan(1500)
  })
})
