import { expect, test } from '@playwright/test'
import { cokEserliPaket, deneyselHoparlor, kayitliTestPaketi, partiKayitliTestPaketi, sahteMikrofon, soyle, testNotasi, testPaketi } from './yardimci'

async function paketAc(page: import('@playwright/test').Page) {
  await page.goto('./')
  await expect(page.getByRole('heading', { name: 'Nota Uyumu' })).toBeVisible()
  await page.locator('#paket-sec').setInputFiles({ name: 'Test Konseri.nuk', mimeType: 'application/octet-stream', buffer: testPaketi() })
  await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
}

async function gecikmeSifirla(page: import('@playwright/test').Page) {
  await page.evaluate(() => {
    const r = document.querySelector<HTMLInputElement>('#gecikme')!
    r.value = '0'; r.dispatchEvent(new Event('change'))
  })
  await expect(page.locator('label[for=gecikme] .deger')).toHaveText('0 ms')
}

test('paket açılır, partiler listelenir, nota kayıpsız saklanır (gidiş-dönüş)', async ({ page }) => {
  await paketAc(page)
  await expect(page.getByRole('radio', { name: /Soprano/ })).toBeVisible()
  await expect(page.getByRole('radio', { name: /Bas/ })).toBeVisible()
  await expect(page.getByText('4 ölçü')).toBeVisible()
  // IndexedDB'deki nota, paketteki notanın Kotlin çekirdeğiyle yeniden yazılmış hâliyle aynı olmalı
  const saklanan = await page.evaluate(() => new Promise<string>((res, rej) => {
    const r = indexedDB.open('nota-uyumu')
    r.onsuccess = () => {
      const q = r.result.transaction('eserler').objectStore('eserler').getAll()
      q.onsuccess = () => res((q.result as Array<{ nota: string }>)[0].nota)
      q.onerror = () => rej(q.error)
    }
  }))
  expect(JSON.parse(saklanan)).toEqual(JSON.parse(testNotasi()))
  // Kitaplıkta görünür; sayfa yenilenince kalır
  await page.reload()
  await expect(page.getByRole('button', { name: /Test Korali/ })).toBeVisible()
})

test('bozuk ya da yabancı dosya anlaşılır bir mesajla reddedilir', async ({ page }) => {
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'x.nuk', mimeType: 'application/octet-stream', buffer: Buffer.from('bu bir zip değil') })
  await expect(page.locator('#bildirim')).toContainText('Koro Paketi değil')
})

test('dinleme başlar, ilerler ve durdurulur', async ({ page }) => {
  await paketAc(page)
  await page.getByRole('button', { name: 'Dinle', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  await expect.poll(async () => page.locator('#ilerleme').evaluate((e) => parseFloat((e as HTMLElement).style.width)), { timeout: 15_000 }).toBeGreaterThan(5)
  await page.getByRole('button', { name: 'Durdur', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
})

test('doğru söyleyen sahte mikrofon yüksek puan alır; sonuç kartı paylaşılır', async ({ page }) => {
  await sahteMikrofon(page, 0)
  await paketAc(page)
  await page.getByRole('radio', { name: /Bas/ }).click()
  await gecikmeSifirla(page)
  await soyle(page)
  // GOREV-5 T4: doğru söylerken en yakın nota hedefin kendisi; ayrıca yazılmaz
  await expect(page.locator('#cent')).toHaveText(/^(Tam \S+|\S+'(ten|tan|den|dan) \d{1,2} cent (tiz|pes))$/, { timeout: 20_000 })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 30_000 })
  const yuzde = Number((await page.locator('#yuzde').innerText()).replace(/\D/g, ''))
  expect(yuzde).toBeGreaterThanOrEqual(80)
  // GOREV-5 T6: notalar tolerans içinde, eğilim tavsiyesi yok
  await expect(page.locator('#egilim')).not.toHaveText(/kalıyorsun/)
  await expect(page.getByText('en iyi sonucun')).toBeVisible()
  // Paylaşım: başsız tarayıcıda Web Share yok → görsel indirilir
  const indirme = page.waitForEvent('download')
  await page.getByRole('button', { name: 'Sonucumu şefe gönder' }).click()
  expect((await indirme).suggestedFilename()).toBe('nota-uyumu-sonuc.png')
})

test('yanlış perdeden söyleyen sahte mikrofon düşük puan alır ve zor ölçüler önerilir', async ({ page }) => {
  await sahteMikrofon(page, 3)
  await paketAc(page)
  await page.getByRole('radio', { name: /Bas/ }).click()
  await gecikmeSifirla(page)
  await soyle(page)
  // GOREV-5 T4: canlı göstergede cent ve nota adı aynı referansa (hedefe) bağlı: "Do3'ten 300 cent tiz (Mi♭3'e yakın)"
  await expect(page.locator('#cent')).toHaveText(/^\S+'(ten|tan|den|dan) (29\d|30\d) cent tiz \(\S+'(e|a|ye|ya) yakın\)$/, { timeout: 20_000 })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 30_000 })
  const yuzde = Number((await page.locator('#yuzde').innerText()).replace(/\D/g, ''))
  expect(yuzde).toBeLessThan(30)
  // GOREV-5 T6: yarım sesi aşan eğilim "biraz" demez
  await expect(page.locator('#egilim')).toHaveText(/^Notaların çoğunda tiz kalıyorsun, ortalama \d+ cent\.$/)
  // GOREV-5 T5: en fazla 3 döngü önerisi; ilki en düşük puanlı yer
  await expect(page.getByRole('heading', { name: 'Zor yerleri çalış' })).toBeVisible()
  const zor = page.getByRole('button', { name: /^Zor yeri çalış: / })
  expect(await zor.count()).toBeGreaterThan(0)
  expect(await zor.count()).toBeLessThanOrEqual(3)
  await zor.first().click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
})

test('ilk açılıştan sonra çevrimdışı çalışır ve ana ekrana eklenebilir', async ({ page, context }) => {
  await page.goto('./')
  const manifest = await page.evaluate(async () => (await fetch(document.querySelector<HTMLLinkElement>('link[rel=manifest]')!.href)).json())
  expect(manifest.display).toBe('standalone')
  expect(manifest.icons.some((i: { sizes: string }) => i.sizes === '512x512')).toBe(true)
  await page.evaluate(async () => { await navigator.serviceWorker.ready })
  await page.reload() // service worker sayfayı denetlesin
  await expect.poll(() => page.evaluate(() => !!navigator.serviceWorker.controller)).toBe(true)
  // Playwright'ın Linux WebKit'i, service worker'lı sayfayı çevrimdışı yenilerken iç hata veriyor (tarayıcı
  // değil, test aracının sınırı). Orada denetleyici kontrolüyle yetinilir; çevrimdışı açılış Chromium'da sınanır.
  if (test.info().project.name === 'iphone') return
  await context.setOffline(true)
  await page.reload()
  await expect(page.getByRole('heading', { name: 'Nota Uyumu' })).toBeVisible()
  await context.setOffline(false)
})

test('çalışma sesi %70 tempoda perdesi korunarak yavaşlatılır ve nota şeridiyle birlikte çalar', async ({ page }) => {
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'k.nuk', mimeType: 'application/octet-stream', buffer: kayitliTestPaketi() })
  await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
  await page.evaluate(() => { const r = document.querySelector<HTMLInputElement>('#tempo')!; r.value = '70'; r.dispatchEvent(new Event('change')) })
  await expect(page.locator('label[for=eslik] .deger')).toContainText('perdesi korunur')
  await page.getByRole('button', { name: 'Dinle', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  // 8 sn'lik kayıt %70 hızda ≈ 11,4 sn
  await expect.poll(() => page.evaluate(() => (window as unknown as { __nuEslikSure?: number }).__nuEslikSure ?? 0), { timeout: 15_000 }).toBeGreaterThan(11)
  const sure = await page.evaluate(() => (window as unknown as { __nuEslikSure: number }).__nuEslikSure)
  expect(sure).toBeLessThan(11.8)
  await page.getByRole('button', { name: 'Durdur', exact: true }).click()
})

test('Yenilikler ve sorun raporu açılır; rapor sürümü içerir, ses kaydı içermez', async ({ page }) => {
  await page.goto('./')
  // Görev 6 D1: kitaplıkta yalnız eserler ve tek düğme; Yenilikler ve sorun bildir Ayarlar'da
  await page.getByRole('button', { name: 'Ayarlar' }).click()
  await page.getByRole('link', { name: 'Yenilikler' }).click()
  await expect(page.locator('dialog')).toContainText('Piyanolu partisyonlar')
  await page.locator('dialog').getByRole('button', { name: 'Kapat' }).click()
  await page.getByRole('link', { name: 'sorun bildir' }).click()
  await expect(page.locator('dialog pre')).toContainText('Sürüm: 2.6.0')
  await expect(page.locator('dialog')).toContainText('Ses kaydın bu rapora girmez')
})

test('gecikme otomatik ölçülür: mikrofon bipleri 200 ms geç duyunca ayar ~200 ms olur', async ({ page }) => {
  await page.addInitScript(() => {
    const w = window as unknown as Record<string, unknown>
    // WebKit'te sayfa açılırken navigator.mediaDevices örneğine atama kalıcı olmuyor; prototipe tanımlanır
    Object.defineProperty(MediaDevices.prototype, 'getUserMedia', { configurable: true, writable: true, value: async () => {
      const ctx = w.__nuSesBaglami as AudioContext
      const d = ctx.createMediaStreamDestination()
      // Uygulamanın çaldığı her 880 Hz bip, "odada" 200 ms sonra mikrofona ulaşır
      const asil = OscillatorNode.prototype.start
      OscillatorNode.prototype.start = function (when?: number) {
        asil.call(this, when)
        if (Math.abs(this.frequency.value - 880) < 1 && !(this as unknown as { yanki?: boolean }).yanki) {
          const o = ctx.createOscillator(); (o as unknown as { yanki: boolean }).yanki = true
          const g = ctx.createGain(); g.gain.value = 0.4
          o.frequency.value = 880; o.connect(g); g.connect(d)
          asil.call(o, (when ?? 0) + 0.2); o.stop((when ?? 0) + 0.5)
        }
      }
      return d.stream
    } })
  })
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'k.nuk', mimeType: 'application/octet-stream', buffer: kayitliTestPaketi() })
  page.on('console', (m) => console.log('TARAYICI', test.info().project.name, m.type(), m.text()))
  page.on('pageerror', (e) => console.log('TARAYICI_HATA', test.info().project.name, e.message))
  console.log('GUM', test.info().project.name, await page.evaluate(() => navigator.mediaDevices.getUserMedia.toString().slice(0, 60)))
  await page.getByText('Gecikme ayarı').click()
  await page.getByRole('button', { name: 'Gecikmeyi ölç' }).click()
  await expect(page.locator('#bildirim')).toContainText('ölçüldü', { timeout: 20_000 })
  const ms = Number(await page.locator('#gecikme').inputValue())
  expect(ms).toBeGreaterThanOrEqual(150)
  expect(ms).toBeLessThanOrEqual(260)
})

test('Koro Paketi her uzantıyla açılır: .notauyumu, eski .nuk, iPhone Dosyalar (tür bilgisi boş) ve WhatsApp (octet-stream)', async ({ page }) => {
  await page.goto('./')
  for (const [ad, tur] of [['Bahar Konseri.notauyumu', ''], ['Bahar Konseri.nuk', 'application/octet-stream'], ['WhatsApp Document 2026-11-30.zip', 'application/zip']] as const) {
    await page.locator('#paket-sec').setInputFiles({ name: ad, mimeType: tur, buffer: testPaketi() })
    await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
    await page.locator('#geri').click()
  }
  // Aynı paket üç kez açıldı: eser çoğalmaz
  await expect(page.locator('.eser')).toHaveCount(1)
  // Görev 6 D1: adımlar Ayarlar'da; düğmenin adı "Gruptan gelen eseri aç"
  await page.getByRole('button', { name: 'Ayarlar' }).click()
  await page.getByText('Gruptan gelen dosyayı nasıl açarım?').click()
  await expect(page.locator('ol.adimlar')).toContainText('Gruptan gelen eseri aç')
})

/**
 * Hoparlör modu (kulaklık yok) uçtan uca: sahte mikrofon, uygulamanın hoparlöre verdiği her sesi 120 ms gecikme ve
 * zayıflamayla "odadan" duyar (kalibrasyon sweep'i dâhil). Korist de duyduğuyla senkron, 120 ms geç ve harmonikli
 * bir sesle doğru söyler. Beklenen: kalibrasyon hoparlörü bulur ("Hoparlör modu"), puan yüksek; aynı korist yarım ses
 * kaydırınca puan düşük (yanlışı doğru sayma yok).
 * [mikGecikmeMs]: sahte mikrofonun açılması bu kadar sürer (WebKit'te mikrofon akışı geç başlar; GOREV-5 T12).
 */
async function hoparlorluOda(page: import('@playwright/test').Page, kaydirma: number, mikGecikmeMs = 0) {
  await page.addInitScript(([k, gecikmeMs]) => {
    const w = window as unknown as Record<string, any>
    const asil = AudioNode.prototype.connect as (...a: unknown[]) => unknown
    // Oda: hoparlöre (destination) bağlanan her düğüm, sayfa açılışından itibaren, ayrıca 120 ms gecikmeli ve
    // zayıflatılmış olarak sahte mikrofona gider (kalibrasyon sweep'i dâhil)
    function oda(c: BaseAudioContext) {
      if (!w.__nuOda) {
        const dest = (c as AudioContext).createMediaStreamDestination()
        const gecikme = c.createDelay(1); gecikme.delayTime.value = 0.12
        const g = c.createGain(); g.gain.value = 0.25
        asil.call(gecikme, g); asil.call(g, dest)
        w.__nuOda = { dest, gecikme }
      }
      return w.__nuOda
    }
    ;(AudioNode.prototype as unknown as { connect: unknown }).connect = function (this: AudioNode, hedef: unknown, ...r: unknown[]) {
      const sonuc = asil.call(this, hedef, ...r)
      if (hedef instanceof AudioDestinationNode) asil.call(this, oda(this.context).gecikme)
      return sonuc
    }
    Object.defineProperty(MediaDevices.prototype, 'getUserMedia', { configurable: true, writable: true, value: async () => {
      if (gecikmeMs > 0) await new Promise((r) => setTimeout(r, gecikmeMs))
      const c: AudioContext = w.__nuSesBaglami
      const { dest } = oda(c)
      // Korist: harmonikli ses (1/k, 10 harmonik)
      const re = new Float32Array(11), im = new Float32Array(11)
      for (let i = 1; i <= 10; i++) im[i] = 1 / i
      const osc = c.createOscillator(); osc.setPeriodicWave(c.createPeriodicWave(re, im))
      const g = c.createGain(); g.gain.value = 0
      asil.call(osc, g); asil.call(g, dest); osc.start()
      w.__nuSahte = { osc, g }
      return dest.stream
    } })
    w.__nuTestBasladi = (b: { t0: number; kayma: number; notalar: number[]; dinle: boolean }) => {
      if (b.dinle || !w.__nuSahte) return
      const { osc, g } = w.__nuSahte
      for (let i = 0; i < b.notalar.length; i += 4) {
        const st = b.notalar[i], du = b.notalar[i + 1], m = b.notalar[i + 2] + k
        const t = b.t0 + (st - b.kayma) + 0.12
        osc.frequency.setValueAtTime(440 * Math.pow(2, (m - 69) / 12), t)
        g.gain.setValueAtTime(0.15, t + 0.01)
        g.gain.setValueAtTime(0, t + du - 0.03)
      }
    }
  }, [kaydirma, mikGecikmeMs] as const)
}

for (const [ad, kaydirma, beklenen] of [['doğru söyleyen yüksek puan alır', 0, 'yuksek'], ['yarım ses kayan düşük puan alır', 1, 'dusuk']] as const) {
  test(`hoparlör modu (kulaklık yok): korist ${ad} @deneysel`, async ({ page }) => {
    await deneyselHoparlor(page)
    await hoparlorluOda(page, kaydirma)
    await paketAc(page)
    await page.getByRole('radio', { name: /Bas/ }).click()
    await page.getByRole('button', { name: 'Söyle', exact: true }).click()
    await expect(page.locator('#durum')).toContainText('Hoparlör modu: Hazır', { timeout: 15_000 })
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 40_000 })
    const yuzde = Number((await page.locator('#yuzde').innerText()).replace(/\D/g, ''))
    if (beklenen === 'yuksek') expect(yuzde).toBeGreaterThanOrEqual(85)
    else expect(yuzde).toBeLessThanOrEqual(15)
    // 2.8: değerlendirme gerçek zamandan belirgin hızlı (sayfa iş parçacığında, işlem/ses oranı)
    const yuk = await page.evaluate(() => (window as unknown as { __nuHoparlorYuk: { ms: number; sn: number } }).__nuHoparlorYuk)
    console.log(`HOPARLOR_WEB_YUK oran=${(yuk.ms / 1000 / yuk.sn).toFixed(4)} ses=${yuk.sn.toFixed(1)} sn`)
    expect(yuk.ms / 1000 / yuk.sn).toBeLessThan(0.25)
  })
}

// GOREV-5 T12: kalibrasyon sweep'i mikrofonun ilk bloğundan sonra zamanlanır. Eskiden sweep mikrofon açılmadan önce
// zamanlanıyordu; mikrofon geç açılınca (WebKit) sweep'in başı kaçıyor, oda "gürültülü", "yankılı" ya da "kulaklık"
// sanılıyordu (Chromium'da 560 ms gecikmeyle "Ortam gürültülü", 700 ms ile "Kulaklık algılandı" yeniden üretildi).
test('deneysel hoparlör modu: mikrofon geç açılsa da (700 ms) kalibrasyon hoparlörü bulur @deneysel', async ({ page }) => {
  await deneyselHoparlor(page)
  await hoparlorluOda(page, 0, 700)
  await paketAc(page)
  await page.getByRole('radio', { name: /Bas/ }).click()
  await page.getByRole('button', { name: 'Söyle', exact: true }).click()
  await expect(page.locator('#durum')).toContainText('Hoparlör modu: Hazır', { timeout: 15_000 })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 40_000 })
  expect(Number((await page.locator('#yuzde').innerText()).replace(/\D/g, ''))).toBeGreaterThanOrEqual(85)
})

test('deneysel hoparlör modu: söylerken ses yolu değişirse (kulaklık takıldı/çıkarıldı) bu oturumda puan verilmez @deneysel', async ({ page }) => {
  await deneyselHoparlor(page)
  await hoparlorluOda(page, 0)
  await paketAc(page)
  await page.getByRole('radio', { name: /Bas/ }).click()
  await page.getByRole('button', { name: 'Söyle', exact: true }).click()
  await expect(page.locator('#durum')).toContainText('Hoparlör modu: Hazır', { timeout: 15_000 })
  await page.evaluate(() => navigator.mediaDevices.dispatchEvent(new Event('devicechange')))
  await expect(page.locator('#durum')).toContainText('Ses yolu değişti')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser', { timeout: 40_000 })
  await expect(page.getByText('Ses yolu değişti: puan için baştan başlat')).toBeVisible()
})

test('ayrı parti kayıtları: dinlerken her parti kendi kaydından çalar, eşliksiz söylerken hiçbiri çalmaz', async ({ page }) => {
  await sahteMikrofon(page, 0)
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'p.notauyumu', mimeType: 'application/octet-stream', buffer: partiKayitliTestPaketi() })
  await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
  await page.getByRole('radio', { name: /Bas/ }).click()
  await page.getByRole('button', { name: 'Dinle', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  await expect.poll(() => page.evaluate(() => (window as unknown as { __nuPartiKayitlari?: string[] }).__nuPartiKayitlari?.slice().sort())).toEqual(['p0-v1', 'p1-v1'])
  await page.getByRole('button', { name: 'Durdur', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  // Kulaklık yok, eşliksiz söyle (K-024): hiçbir kayıt çalmaz, yalnız başlangıç notası
  await page.evaluate(() => { (window as unknown as { __nuPartiKayitlari?: string[] }).__nuPartiKayitlari = undefined })
  await soyle(page, 'esliksiz')
  await expect.poll(() => page.evaluate(() => (window as unknown as { __nuPartiKayitlari?: string[] }).__nuPartiKayitlari), { timeout: 15_000 }).toEqual([])
})

test('form: tekrar ve dolaplar gösterilir, puanlama çalınma sırasıyla yapılır', async ({ page }) => {
  // 1–2 tekrar, 2. ölçü 1. dolap, 3. ölçü 2. dolap: çalınma sırası 1, 2, 1, 3, 4
  const nota = JSON.parse(testNotasi())
  nota.form = { tekrarBas: [], tekrarSon: [2], dolaplar: [[2, 1], [3, 2]], segno: null, coda: null, codayaGit: null, ds: null, dc: null, fine: null, kaynak: 'kullanici' }
  await sahteMikrofon(page, 0)
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'form.notauyumu', mimeType: 'application/octet-stream', buffer: testPaketi(JSON.stringify(nota)) })
  await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
  await expect(page.getByRole('heading', { name: 'Tekrarlar ve dönüşler' })).toBeVisible()
  await expect(page.locator('#form-metni')).toHaveText('1–2 → 2 kez, dolap 1: 2, dolap 2: 3')
  await expect(page.locator('#form-yolu')).toHaveText('1–2, 1, 3–4')
  await expect(page.getByText('Şefin bu formu elle düzeltti.')).toBeVisible()
  // Yazılı ölçü sayısı 4; ölçü seçimi çalınma sırasındaki 5 geçişi listeler
  await expect(page.getByText('4 ölçü')).toBeVisible()
  await expect(page.locator('#son option')).toHaveCount(5)
  await page.getByRole('radio', { name: /Bas/ }).click()
  await gecikmeSifirla(page)
  await soyle(page)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 30_000 })
  const yuzde = Number((await page.locator('#yuzde').innerText()).replace(/\D/g, ''))
  expect(yuzde).toBeGreaterThanOrEqual(80)
  await expect(page.locator('.olcu-seridi .olcu')).toHaveCount(5)
})

test('formu olmayan eserde form bölümü görünmez', async ({ page }) => {
  await paketAc(page)
  await expect(page.getByRole('heading', { name: 'Tekrarlar ve dönüşler' })).toHaveCount(0)
})

test('çok eserli paket: eserler kitaplıkta listelenir, her biri kendi partileriyle açılır; yeniden açınca çoğalmaz ve son parti hatırlanır', async ({ page }) => {
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'Bahar Konseri.notauyumu', mimeType: 'application/octet-stream', buffer: cokEserliPaket() })
  await expect(page.locator('#bildirim')).toContainText('Bahar Konseri')
  await expect(page.getByRole('button', { name: /Test Korali/ })).toBeVisible()
  await expect(page.getByRole('button', { name: /İkinci Eser/ })).toBeVisible()
  await page.getByRole('button', { name: /İkinci Eser/ }).click()
  await expect(page.getByRole('heading', { name: 'İkinci Eser' })).toBeVisible()
  await expect(page.getByRole('radio', { name: /Alto/ })).toBeVisible()
  await expect(page.getByRole('radio', { name: /Soprano/ })).toHaveCount(0)
  // Öbür eser: iki parti; Bas seçilir (son parti kaydedilir)
  await page.goto('./')
  await page.getByRole('button', { name: /Test Korali/ }).click()
  await page.getByRole('radio', { name: /Bas/ }).click()
  await expect(page.getByRole('radio', { name: /Bas/ })).toHaveAttribute('aria-checked', 'true')
  // Aynı paket yeniden açılır (koriste paket iki kez gelmiş): eserler çoğalmaz
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'Bahar Konseri.notauyumu', mimeType: 'application/octet-stream', buffer: cokEserliPaket() })
  await expect(page.getByRole('button', { name: /Test Korali/ })).toHaveCount(1)
  await expect(page.getByRole('button', { name: /İkinci Eser/ })).toHaveCount(1)
  // Tarayıcı kapatılıp açılır gibi: sayfa yeniden yüklenir; eserler ve son seçilen parti kalır
  await page.reload()
  await page.getByRole('button', { name: /Test Korali/ }).click()
  await expect(page.getByRole('radio', { name: /Bas/ })).toHaveAttribute('aria-checked', 'true')
})
