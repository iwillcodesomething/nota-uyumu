// GOREV-6 D5: yedi hata senaryosu (web). Her birinde anlaşılır bir Türkçe ileti çıkar ve uygulama ayakta kalır
// (ardından geçerli bir paket açılıp çalınabilir). Ayrıca v2.x verisinin v3'e taşınması.
import { expect, test, type Page } from '@playwright/test'
import { sahteMikrofon, soyle, testNotasi, testPaketi } from './yardimci'

async function paketiSec(page: Page, ad: string, veri: Buffer) {
  await page.locator('#paket-sec').setInputFiles({ name: ad, mimeType: '', buffer: veri })
}

/** Uygulama ayakta: geçerli paket açılır ve Dinle çalışır. */
async function ayakta(page: Page) {
  if ((await page.locator('body').getAttribute('data-ekran')) !== 'kitaplik') {
    await page.goto('./')
  }
  await paketiSec(page, 'Test Konseri.notauyumu', testPaketi())
  await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
  await page.getByRole('button', { name: 'Dinle', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  await page.getByRole('button', { name: 'Durdur', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
}

/**
 * Sayfanın kendi betiğinde yakalanmamış hata (WebKit, page.evaluate içinden fırlatılanı sayfanın 'error' olayına
 * iletmiyor; gerçek bir çökme de sayfanın kendi kodundan gelir).
 */
async function sayfadaCalistir(page: Page, kod: string) {
  await page.evaluate((k) => { const s = document.createElement('script'); s.textContent = k; document.head.appendChild(s) }, kod)
}

test('1. hata yakalayıcı: hata günlüğe yazılır, sonraki açılışta bir kez sorulur, rapor paylaşılır', async ({ page }) => {
  await page.addInitScript(() => {
    const w = window as unknown as { __nuPaylasilan?: string }
    Object.defineProperty(Navigator.prototype, 'share', { configurable: true, value: async (v: { text: string }) => { w.__nuPaylasilan = v.text } })
  })
  await page.goto('./')
  await expect(page.getByRole('heading', { name: 'Nota Uyumu' })).toBeVisible()
  await sayfadaCalistir(page, "setTimeout(function () { throw new Error('deneme çökmesi') }, 0)")
  await expect.poll(() => page.evaluate(() => localStorage.getItem('nu-hata-gunlugu') ?? '')).toContain('deneme çökmesi')
  // Reddedilmiş söz de yazılır
  await sayfadaCalistir(page, "Promise.reject(new Error('deneme reddi'))")
  await expect.poll(() => page.evaluate(() => localStorage.getItem('nu-hata-gunlugu') ?? '')).toContain('deneme reddi')

  await page.reload()
  const soru = page.getByRole('dialog', { name: 'Uygulama kapandı' })
  await expect(soru).toContainText('Uygulama beklenmedik şekilde kapandı. Hata raporunu paylaşmak ister misin?')
  await soru.getByRole('button', { name: 'Raporu paylaş' }).click()
  await expect(soru).toBeHidden()
  const paylasilan = await page.evaluate(() => (window as unknown as { __nuPaylasilan?: string }).__nuPaylasilan ?? '')
  expect(paylasilan).toContain('deneme çökmesi')
  expect(paylasilan).toContain('Sürüm:')
  // Bir kez sorulur
  await page.reload()
  await expect(page.getByRole('heading', { name: 'Nota Uyumu' })).toBeVisible()
  await expect(page.getByRole('dialog', { name: 'Uygulama kapandı' })).toHaveCount(0)
  await ayakta(page)
})

test('1b. çökme sorusu "Şimdi değil" ile kapanır ve bir daha sorulmaz', async ({ page }) => {
  await page.goto('./')
  await sayfadaCalistir(page, "setTimeout(function () { throw new Error('ikinci deneme') }, 0)")
  await expect.poll(() => page.evaluate(() => localStorage.getItem('nu-cokme-bekliyor'))).toBe('1')
  await page.reload()
  await page.getByRole('dialog', { name: 'Uygulama kapandı' }).getByRole('button', { name: 'Şimdi değil' }).click()
  await page.reload()
  await expect(page.getByRole('heading', { name: 'Nota Uyumu' })).toBeVisible()
  await expect(page.getByRole('dialog', { name: 'Uygulama kapandı' })).toHaveCount(0)
})

test('2. yarım inmiş ya da bozuk paket', async ({ page }) => {
  await page.goto('./')
  const tam = testPaketi()
  await paketiSec(page, 'Yarim.notauyumu', tam.subarray(0, Math.floor(tam.length * 0.6)))
  await expect(page.locator('#bildirim')).toContainText('eksik inmiş olabilir')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  await ayakta(page)
})

test('3. desteklenmeyen dosya (ses dosyası, belge)', async ({ page }) => {
  await page.goto('./')
  await paketiSec(page, 'sarki.mp3', Buffer.concat([Buffer.from('ID3'), Buffer.alloc(4000, 7)]))
  await expect(page.locator('#bildirim')).toContainText('Koro Paketi değil')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  await ayakta(page)
})

test('4. dolu depolama: yer kalmadığı söylenir, kitaplık bozulmaz', async ({ page }) => {
  await page.addInitScript(() => {
    const asil = IDBObjectStore.prototype.put
    ;(window as unknown as { __nuDolu: boolean }).__nuDolu = true
    IDBObjectStore.prototype.put = function (this: IDBObjectStore, ...a: Parameters<IDBObjectStore['put']>) {
      if ((window as unknown as { __nuDolu: boolean }).__nuDolu && this.name === 'eserler') throw new DOMException('dolu', 'QuotaExceededError')
      return asil.apply(this, a)
    }
  })
  await page.goto('./')
  await paketiSec(page, 'Test Konseri.notauyumu', testPaketi())
  await expect(page.locator('#bildirim')).toContainText('Telefonda yer kalmadı')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  await page.evaluate(() => { (window as unknown as { __nuDolu: boolean }).__nuDolu = false })
  await ayakta(page)
})

test('5. mikrofon izni reddi: ne yapılacağı yazar, Dinle izinsiz çalışır', async ({ page }) => {
  await page.addInitScript(() => {
    Object.defineProperty(MediaDevices.prototype, 'getUserMedia', { configurable: true, writable: true, value: async () => { throw new DOMException('izin yok', 'NotAllowedError') } })
  })
  await page.goto('./')
  await paketiSec(page, 'T.notauyumu', testPaketi())
  await soyle(page)
  await expect(page.locator('#bildirim')).toContainText('Mikrofon izni verilmedi')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await expect(page.getByRole('button', { name: 'Söyle', exact: true })).toBeEnabled()
  await ayakta(page)
})

/** Ses aygıtı listesi testten değiştirilebilir (window.__nuAygitlar). */
async function sahteAygitlar(page: Page) {
  await page.addInitScript(() => {
    const w = window as unknown as { __nuAygitlar: Array<{ kind: string; deviceId: string; label: string; groupId: string }> }
    w.__nuAygitlar = [
      { kind: 'audioinput', deviceId: 'dahili', label: 'Dahili mikrofon', groupId: '1' },
      { kind: 'audiooutput', deviceId: 'hoparlor', label: 'Hoparlör', groupId: '1' },
      { kind: 'audioinput', deviceId: 'kulaklik-mik', label: 'Kulaklık mikrofonu', groupId: '2' },
      { kind: 'audiooutput', deviceId: 'kulaklik', label: 'Kulaklık', groupId: '2' },
    ]
    Object.defineProperty(MediaDevices.prototype, 'enumerateDevices', { configurable: true, value: async () => w.__nuAygitlar.map((d) => ({ ...d, toJSON: () => d })) })
  })
}

test('6. kulaklık çıkarılınca çalma durur, ne olduğu yazar; takılınca durmaz', async ({ page }) => {
  await sahteAygitlar(page)
  await page.goto('./')
  await paketiSec(page, 'T.notauyumu', testPaketi())
  await page.getByRole('button', { name: 'Dinle', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  // Yeni aygıt takılması kesinti değil
  await page.evaluate(() => {
    const w = window as unknown as { __nuAygitlar: Array<{ kind: string; deviceId: string; label: string; groupId: string }> }
    w.__nuAygitlar = [...w.__nuAygitlar, { kind: 'audiooutput', deviceId: 'bt', label: 'Bluetooth', groupId: '3' }]
    navigator.mediaDevices.dispatchEvent(new Event('devicechange'))
  })
  await page.waitForTimeout(300)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  // Kulaklık çıktı
  await page.evaluate(() => {
    const w = window as unknown as { __nuAygitlar: Array<{ kind: string; deviceId: string }> }
    w.__nuAygitlar = w.__nuAygitlar.filter((d) => !d.deviceId.startsWith('kulaklik'))
    navigator.mediaDevices.dispatchEvent(new Event('devicechange'))
  })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await expect(page.locator('#bildirim')).toContainText('Kulaklık çıkınca çalma durdu')
  await ayakta(page)
})

test('7. arama gelince (ses bağlamı dışarıdan durdu) ve uygulamadan çıkınca çalışma durur', async ({ page }) => {
  await sahteMikrofon(page, 0)
  await page.goto('./')
  await paketiSec(page, 'T.notauyumu', testPaketi())
  await page.getByRole('button', { name: 'Dinle', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  // Telefon araması: işletim sistemi ses bağlamını durdurur (Android'de "suspended", iOS'ta "interrupted")
  await page.evaluate(() => (window as unknown as { __nuSesBaglami: AudioContext }).__nuSesBaglami.suspend())
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await expect(page.locator('#bildirim')).toContainText('Arama ya da başka bir uygulama sesi aldığı için çalışma durdu')
  // Uygulamadan çıkma (arama ekranı öne geçti). EK2 E4: Dinle arka planda (kilit ekranı denetimleriyle) sürer,
  // Söyle durur (tarayıcıda arka planda mikrofon yok)
  const gizle = () => page.evaluate(() => {
    Object.defineProperty(document, 'visibilityState', { configurable: true, get: () => 'hidden' })
    document.dispatchEvent(new Event('visibilitychange'))
  })
  await page.getByRole('button', { name: 'Dinle', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  await gizle()
  await page.waitForTimeout(500)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  await page.evaluate(() => { Object.defineProperty(document, 'visibilityState', { configurable: true, get: () => 'visible' }) })
  await page.getByRole('button', { name: 'Durdur', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await soyle(page, 'esliksiz')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  await gizle()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await expect(page.locator('#bildirim')).toContainText('Uygulamadan çıkıldığı için çalışma durdu')
  await page.evaluate(() => { Object.defineProperty(document, 'visibilityState', { configurable: true, get: () => 'visible' }) })
  await ayakta(page)
})

test('v2.x verisi v3 okuyucusuyla okunur ve taşınır: eser, en iyi sonuç, ayarlar ve son parti korunur', async ({ page }) => {
  // v2.6.246'nın yazdığı biçimde veri (paket.ts ve ui.ts o sürümde böyle yazıyordu); aynı kökenden, uygulama açılmadan
  await page.route('**/bos.html', (r) => r.fulfill({ contentType: 'text/html', body: '<!doctype html><title>bos</title>' }))
  await page.goto('./bos.html')
  await page.evaluate(async (nota) => {
    await new Promise<void>((tamam, hata) => {
      const r = indexedDB.open('nota-uyumu', 1)
      r.onupgradeneeded = () => { r.result.createObjectStore('eserler', { keyPath: 'id' }); r.result.createObjectStore('kv') }
      r.onerror = () => hata(r.error)
      r.onsuccess = () => {
        const tx = r.result.transaction(['eserler', 'kv'], 'readwrite')
        tx.objectStore('eserler').put({ id: 'paket-1/test-korali', paketId: 'paket-1', paketBaslik: 'Test Konseri', baslik: 'Test Korali', besteci: 'Deneme', tempo: 120, nota, sesGruplari: ['Soprano', 'Bas'], eklenme: 1764000000000 })
        // v2.x'te yarım yazılmış bir kayıt (eklenme ve başlık yok): açılışı takmamalı
        tx.objectStore('eserler').put({ id: 'paket-1/yarim', paketId: 'paket-1', paketBaslik: 'Test Konseri', tempo: 120, nota, sesGruplari: ['Bas'] })
        const kv = tx.objectStore('kv')
        kv.put({ tempo: 100, tolerans: 40, oktavAffet: false, kendi: 0.9, diger: 0.35, eslik: 0.7, metronom: true, gecikmeMs: 150, kulaklik: false, piyano: 0.3, ayarSurumu: 3 }, 'ayarlar')
        kv.put({ 'paket-1/test-korali|p1-v1': 0.83 }, 'en-iyi')
        kv.put('p1-v1', 'son-parti|paket-1/test-korali')
        kv.put('2.6.0', 'gorulenSurum')
        tx.oncomplete = () => { r.result.close(); tamam() }
        tx.onerror = () => hata(tx.error)
      }
    })
  }, testNotasi())
  await page.goto('./')
  // Sürüm değiştiği (2.6.0 → güncel) ve eser olduğu için Yenilikler açılır; beklenip kapatılır
  const yenilikler = page.getByRole('dialog', { name: 'Yenilikler' })
  await expect(yenilikler).toBeVisible()
  await yenilikler.getByRole('button', { name: 'Kapat' }).click()
  await expect(yenilikler).toHaveCount(0)
  await page.getByRole('button', { name: /Test Korali/ }).click()
  await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
  await expect(page.getByRole('radio', { name: /Bas/ })).toHaveAttribute('aria-checked', 'true')
  // G6 D2: parti seçici kompakt; en iyi sonuç seçili partinin bilgi satırında
  await expect(page.locator('#pbilgi')).toContainText('%83')
  await expect(page.locator('[data-tol="40"]')).toHaveAttribute('aria-pressed', 'true')
  const surum = await page.evaluate(() => new Promise((tamam) => {
    const r = indexedDB.open('nota-uyumu')
    r.onsuccess = () => { const q = r.result.transaction('kv').objectStore('kv').get('veriSurumu'); q.onsuccess = () => tamam(q.result) }
  }))
  // Görev 7 §6.1: güncel biçim sürümü 4 (ilerleme geçmişi); v2.x verisi doğrudan 4'e taşınır
  expect(surum).toBe(4)
})
