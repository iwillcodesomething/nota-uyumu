// Görev 6 D1–D3: korist kitaplığı, partiyi hatırlama ve ilk açılış akışı.
//
// DOKUNUŞ SAYIMI (D3 ölçütü: paketle açılan yeni kurulumda ilk sese ≤ 3 dokunuş):
// - Sayılan her şey: uygulamadaki her dokunuş (KVKK onay penceresindeki dokunuş dâhil) ve dosya seçicide dosyaya
//   dokunmak. Sayılmayan tek şey uygulamayı paketle açan dokunuş (WhatsApp'ta "Paylaş → Nota Uyumu" ya da dosyaya çift
//   tıklama): o dokunuş uygulamanın dışındadır, Android'de de "dosyaya dokun, Nota Uyumu ile aç" aynı yerde durur.
// - Web'de KVKK onayı zorunlu ve bir dokunuştur. Akışı sadeleştirmek için "Partin ne?" sorusu onay penceresinde sorulur;
//   partiye dokunmak hem partiyi kaydeder hem onaydır. Paketle açılışta: parti (1) + Dinle (2) = 2 dokunuş.
// - Tarayıcı sekmesinde paket yoksa (sayfayı açıp dosyayı kendisi seçen korist) ölçüt dışı; sayısı da raporlanır:
//   parti (1) + "Gruptan gelen eseri aç" (2) + dosya seçimi (3) + Dinle (4) = 4.
// Sayaç: sayfadaki her tıklama (document, yakalama evresi) ve dosya seçici; testteki elle sayımla karşılaştırılır.
import { expect, test, type Page } from '@playwright/test'
import { cokEserliPaket, testPaketi } from './yardimci'

/** Yeni kurulum: KVKK onayı yok, parti sorulmamış. */
const YENI = { cookies: [], origins: [] }

async function tiklamaSayaci(page: Page) {
  await page.addInitScript(() => {
    const w = window as unknown as { __nuTik: number }
    w.__nuTik = 0
    // Etikete dokununca tarayıcı dosya alanına ikinci bir tıklama gönderir: o, aynı dokunuştur
    document.addEventListener('click', (e) => { if (e.isTrusted && !(e.target instanceof HTMLInputElement && e.target.type === 'file')) w.__nuTik++ }, true)
  })
}
const tiklamalar = (page: Page) => page.evaluate(() => (window as unknown as { __nuTik: number }).__nuTik)

async function sesBasladi(page: Page) {
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  await expect.poll(async () => page.locator('#ilerleme').evaluate((e) => parseFloat((e as HTMLElement).style.width)), { timeout: 15_000 }).toBeGreaterThan(1)
}

test.describe('yeni kurulum', () => {
  test.use({ storageState: YENI })

  test('D3: paylaşım hedefiyle (WhatsApp → Paylaş → Nota Uyumu) açılan yeni kurulumda ilk sese 2 dokunuş', async ({ page }, info) => {
    test.skip(info.project.name === 'iphone', 'paylaşım hedefi Android (Chromium) ana ekran uygulamasında var; iPhone Safari desteklemiyor')
    // Hazırlık: service worker kurulur (ana ekrana eklenmiş uygulama). Bu aşamada dokunuş yok.
    await page.goto('./')
    await page.waitForFunction(() => !!navigator.serviceWorker?.controller, null, { timeout: 20_000 })
    // Android paylaşım listesi uygulamaya multipart POST gönderir; service worker dosyayı alıp sayfayı ?paylasilan ile açar
    const alindi = await page.evaluate(async (bayt) => {
      const fd = new FormData()
      fd.append('paket', new File([new Uint8Array(bayt)], 'Test Konseri.notauyumu', { type: 'application/octet-stream' }))
      const r = await fetch('./paylas-al', { method: 'POST', body: fd })
      return r.ok && !!(await (await caches.open('paylasilan')).match('paket'))
    }, [...testPaketi()])
    expect(alindi).toBe(true)
    await tiklamaSayaci(page)
    // Service worker'ın yönlendirdiği adres: uygulama paketle açılır
    await page.goto('./?paylasilan=1')
    let dokunus = 0
    // 1. dokunuş: KVKK penceresindeki parti sorusu (partiye dokunmak onaydır)
    const pencere = page.getByRole('dialog', { name: 'Başlamadan önce' })
    await expect(pencere.getByRole('heading', { name: 'Partin ne?' })).toBeVisible()
    await pencere.getByRole('button', { name: 'Bas 1', exact: true }).click(); dokunus++
    // Eser doğrudan açılır, parti seçili ("Bas 1" yok, en yakın "Bas")
    await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
    await expect(page.getByRole('radio', { name: 'Bas' })).toHaveAttribute('aria-checked', 'true')
    // 2. dokunuş: Dinle
    await page.getByRole('button', { name: 'Dinle', exact: true }).click(); dokunus++
    await sesBasladi(page)
    expect(await tiklamalar(page)).toBe(dokunus)
    expect(dokunus).toBeLessThanOrEqual(3)
    console.log(`D3 web, paylaşım hedefiyle açılış: ilk sese ${dokunus} dokunuş`)
    expect(await page.evaluate(() => localStorage.getItem('kvkk-onay'))).toBe('1')
    expect(await page.evaluate(() => localStorage.getItem('nu-parti'))).toBe('B1')
  })

  test('D3: dosya ilişkilendirmesiyle (launchQueue) açılan yeni kurulumda ilk sese 2 dokunuş', async ({ page }) => {
    // Kurulu uygulamada dosyaya çift tıklama: tarayıcı dosyayı launchQueue ile verir (burada benzetilir)
    await page.addInitScript((bayt) => {
      const dosya = new File([new Uint8Array(bayt)], 'Test Konseri.notauyumu')
      // Chromium'da launchQueue yerleşik ve salt okunur: tanım üstüne yazılır
      Object.defineProperty(window, 'launchQueue', { configurable: true, value: {
        setConsumer: (f: (p: unknown) => void) => setTimeout(() => f({ files: [{ getFile: async () => dosya }] }), 50),
      } })
    }, [...testPaketi()])
    await tiklamaSayaci(page)
    await page.goto('./')
    let dokunus = 0
    await page.getByRole('dialog', { name: 'Başlamadan önce' }).getByRole('button', { name: 'Bas 2', exact: true }).click(); dokunus++
    await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
    await expect(page.getByRole('radio', { name: 'Bas' })).toHaveAttribute('aria-checked', 'true')
    await page.getByRole('button', { name: 'Dinle', exact: true }).click(); dokunus++
    await sesBasladi(page)
    expect(await tiklamalar(page)).toBe(dokunus)
    expect(dokunus).toBeLessThanOrEqual(3)
    console.log(`D3 web, dosya ilişkilendirmesiyle açılış: ilk sese ${dokunus} dokunuş`)
  })

  test('D3: tarayıcıda paket yoksa sıra: parti, rehber (iki görsel), Gruptan gelen eseri aç, Dinle (4 dokunuş, ölçüt dışı)', async ({ page }) => {
    await tiklamaSayaci(page)
    await page.goto('./')
    let dokunus = 0
    const pencere = page.getByRole('dialog', { name: 'Başlamadan önce' })
    await expect(pencere).toBeVisible()
    // Parti seçenekleri: Soprano 1/2, Alto 1/2, Tenor 1/2, Bas 1/2, Bilmiyorum
    for (const ad of ['Soprano 1', 'Soprano 2', 'Alto 1', 'Alto 2', 'Tenor 1', 'Tenor 2', 'Bas 1', 'Bas 2', 'Bilmiyorum']) {
      await expect(pencere.getByRole('button', { name: ad, exact: true })).toBeVisible()
    }
    await pencere.getByRole('button', { name: 'Soprano 2', exact: true }).click(); dokunus++
    await expect(pencere).toHaveCount(0)
    // Boş kitaplık: ilk açılış rehberi, kendi örnek eserimizle iki görsel, tek ana düğme
    const rehber = page.getByRole('region', { name: 'Eserini aç' })
    await expect(rehber).toBeVisible()
    await expect(rehber.locator('figure')).toHaveCount(2)
    await expect(rehber.locator('figcaption').first()).toContainText('Gruptaki eser dosyasına dokun')
    const ac = page.getByText('Gruptan gelen eseri aç', { exact: true }).last()
    const secici = page.waitForEvent('filechooser')
    await ac.click(); dokunus++
    await (await secici).setFiles({ name: 'Test Konseri.notauyumu', mimeType: '', buffer: testPaketi() }); dokunus++ // dosyaya dokunmak
    await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
    await expect(page.getByRole('radio', { name: 'Soprano' })).toHaveAttribute('aria-checked', 'true')
    await page.getByRole('button', { name: 'Dinle', exact: true }).click(); dokunus++
    await sesBasladi(page)
    expect(await tiklamalar(page) + 1).toBe(dokunus) // dosya seçimi sayfada tıklama değil, elle sayıldı
    console.log(`D3 web, tarayıcıda dosyayı kendisi seçen korist: ilk sese ${dokunus} dokunuş`)
  })

  test('D2: onay verilmiş ama parti sorulmamışsa (önceki sürüm) açılışta yalnız "Partin ne?" sorulur', async ({ page }) => {
    await page.addInitScript(() => { try { if (!sessionStorage.getItem('k')) { localStorage.setItem('kvkk-onay', '1'); sessionStorage.setItem('k', '1') } } catch { /* */ } })
    await page.goto('./')
    const soru = page.getByRole('dialog', { name: 'Partin ne?' })
    await expect(soru).toBeVisible()
    await expect(page.getByRole('dialog', { name: 'Başlamadan önce' })).toHaveCount(0)
    await soru.getByRole('button', { name: 'Tenor 1', exact: true }).click()
    await expect(soru).toHaveCount(0)
    expect(await page.evaluate(() => localStorage.getItem('nu-parti'))).toBe('T1')
    await page.reload()
    await expect(page.getByRole('heading', { name: 'Nota Uyumu' })).toBeVisible()
    await page.waitForTimeout(400)
    await expect(soru).toHaveCount(0)
  })
})

test.describe('kayıtlı parti', () => {
  const parti = (kod: string) => ({ cookies: [], origins: [{ origin: 'http://localhost:4173', localStorage: [{ name: 'kvkk-onay', value: '1' }, { name: 'nu-parti', value: kod }] }] })

  test.describe('Tenor 1', () => {
    test.use({ storageState: parti('T1') })
    test('D2: eserde aynı aile yoksa sorulur; seçim o eser için hatırlanır', async ({ page }) => {
      await page.goto('./')
      await page.locator('#paket-sec').setInputFiles({ name: 'T.notauyumu', mimeType: '', buffer: testPaketi() })
      const soru = page.getByRole('dialog', { name: 'Hangi partiyi çalışacaksın?' })
      await expect(soru).toBeVisible()
      await expect(soru).toContainText('Bu eserde Tenor 1 partisi yok')
      await soru.getByRole('button', { name: 'Bas', exact: true }).click()
      await expect(soru).toHaveCount(0)
      await expect(page.getByRole('radio', { name: 'Bas' })).toHaveAttribute('aria-checked', 'true')
      await page.locator('#geri').click()
      await page.getByRole('button', { name: /Test Korali/ }).click()
      await expect(page.getByRole('radio', { name: 'Bas' })).toHaveAttribute('aria-checked', 'true')
      await page.waitForTimeout(300)
      await expect(soru).toHaveCount(0)
    })
  })

  test.describe('Bas 1', () => {
    test.use({ storageState: parti('B1') })
    test('D2: her eser kayıtlı partiyle açılır (en yakın eşleşme); eserde elle seçilen parti o eser için hatırlanır', async ({ page }) => {
      await page.goto('./')
      await page.locator('#paket-sec').setInputFiles({ name: 'Bahar Konseri.notauyumu', mimeType: '', buffer: cokEserliPaket() })
      await expect(page.locator('.eser')).toHaveCount(2)
      await page.getByRole('button', { name: /Test Korali/ }).click()
      await expect(page.getByRole('radio', { name: 'Bas' })).toHaveAttribute('aria-checked', 'true')
      // Kompakt seçici: seçili partinin aralığı tek satırda
      await expect(page.locator('#parti-bilgi')).toContainText('nota')
      await page.getByRole('radio', { name: 'Soprano' }).click()
      await page.locator('#geri').click()
      await page.getByRole('button', { name: /Test Korali/ }).click()
      await expect(page.getByRole('radio', { name: 'Soprano' })).toHaveAttribute('aria-checked', 'true')
      await page.locator('#geri').click()
      // İkinci eserde tek parti var (Alto): Bas eşleşmez ama seçenek tek, sorulmaz
      await page.getByRole('button', { name: /İkinci Eser/ }).click()
      await expect(page.getByRole('radio', { name: 'Alto' })).toHaveAttribute('aria-checked', 'true')
      await page.waitForTimeout(300)
      await expect(page.getByRole('dialog', { name: 'Hangi partiyi çalışacaksın?' })).toHaveCount(0)
    })

    test('D2: parti Ayarlar\'dan değiştirilir; D1: kitaplıkta son çalışılan eser en üstte, tek ana düğme, tek satır gizlilik', async ({ page }) => {
      await page.goto('./')
      await page.locator('#paket-sec').setInputFiles({ name: 'Bahar Konseri.notauyumu', mimeType: '', buffer: cokEserliPaket() })
      await expect(page.locator('.eser')).toHaveCount(2)
      // Kitaplık: küçük başlık, eser listesi, tek birincil düğme, gizlilik tek satır + bağlantı
      await expect(page.locator('main .birincil, main label.birincil')).toHaveCount(1)
      await expect(page.locator('p.gizlilik')).toHaveCount(1)
      await expect(page.getByRole('link', { name: 'Gizlilik' })).toBeVisible()
      for (const ad of ['İkinci Eser', 'Test Korali']) {
        await page.getByRole('button', { name: new RegExp(ad) }).click()
        const soru = page.getByRole('dialog', { name: 'Hangi partiyi çalışacaksın?' })
        if (await soru.count()) await soru.getByRole('button').first().click()
        await page.getByRole('button', { name: 'Dinle', exact: true }).click()
        await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
        await page.getByRole('button', { name: 'Durdur', exact: true }).click()
        await page.locator('#geri').click()
        await expect(page.locator('.eser').first()).toContainText(ad)
      }
      // Ayarlar: parti değişir
      await page.getByRole('button', { name: 'Ayarlar' }).click()
      const grup = page.getByRole('radiogroup', { name: 'Partin' })
      await expect(grup.getByRole('radio', { name: 'Bas 1' })).toHaveAttribute('aria-checked', 'true')
      await grup.getByRole('radio', { name: 'Soprano 1' }).click()
      await expect(page.locator('#bildirim')).toContainText('Soprano 1')
      expect(await page.evaluate(() => localStorage.getItem('nu-parti'))).toBe('S1')
      await expect(grup.getByRole('radio', { name: 'Soprano 1' })).toHaveAttribute('aria-checked', 'true')
    })
  })
})
