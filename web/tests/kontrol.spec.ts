import { expect, test, type Page } from '@playwright/test'
import { bolum, dogruOrani, enHataliAralik, gecmisOzeti, griOrani, hataliAraliklar, hataMetni, hucre, miktar, noktalar, oncekiyleKarsilastir, ozet, ritimTuru, rozet, satirlar, secimAraligi, zamanSatiri, type KNota, type KSonuc, type KayitOzeti } from '../src/kontrol-tur'
import { KONTROL_BAS, kontrolPaketi, soylenmisKayit } from './yardimci'

// v5 F4 (web Kontrol sekmesi). İlk bölüm Node'da (DOM yok): Kotlin KontrolGecmisi/KontrolMetni ile aynı kurallar, aynı örnekler.
// İkinci bölüm tarayıcıda: dosyadan ses → eser ve parti → analiz (ÜRÜN motoru: gerçek çekirdek, Web Worker) → sonuç →
// geçmiş. Kayıtlar sentetik söylenmiş sestir (soylenmisKayit; gerçek kayıt yok). Mikrofon yalnız "Şimdi kaydet" ile istenir
// (R-4); dış ağ isteği yok (R-1).

const nota = (i: number, olcu: number, durum: KNota['durum']): KNota => ({ i, olcu, midi: 60, bas: 0, son: 0.5, durum, cent: null, ms: null, gri: durum === 'DEGERLENDIRILEMEDI' ? 'GURULTU' : null })
const hata = (bas: number, son = bas) => ({ tur: 'PERDE' as const, olcuBas: bas, olcuSon: son, notalar: [0], yon: -1, cent: 100, ms: null, bas: 0, son: 1 })
function sonuc(p: Partial<KSonuc> & { notalar: KNota[] }): KSonuc {
  return { surum: 1, eserId: 'e', parti: 'A', kaynak: 'NOTA', yer: { tur: 'bulundu', olcuBas: 1, olcuSon: 8, kayitBasSn: 0 }, hatalar: [], ton: null, ...p }
}
const ORNEK = sonuc({
  notalar: [nota(0, 1, 'DOGRU'), nota(1, 2, 'DOGRU'), nota(2, 3, 'HATALI'), nota(3, 4, 'HATALI'), nota(4, 5, 'DEGERLENDIRILEMEDI'), nota(5, 7, 'HATALI'), nota(6, 8, 'DOGRU')],
  hatalar: [hata(3, 4), hata(7)],
})

test.describe('Kontrol hesapları (Node)', () => {
  test.beforeEach(({}, info) => { test.skip(info.project.name !== 'masaustu', 'Node denetimi; bir kez koşması yeter') })

  test('bölüm: gri hata sayılmaz, oranı ayrı verilir; yalnız gri bölümde puan yok', () => {
    const o = bolum(ORNEK, 1, 8)!
    expect([o.dogru, o.hatali, o.gri]).toEqual([3, 3, 1])
    expect(dogruOrani(o)).toBeCloseTo(0.5)
    expect(griOrani(o)).toBeCloseTo(1 / 7)
    const g = bolum(ORNEK, 5, 6)!
    expect(dogruOrani(g)).toBeNull()
    expect(griOrani(g)).toBe(1)
    expect(bolum(ORNEK, 20, 25)).toBeNull()
  })

  test('eşlik nedeniyle güvenilmezse puan ve öbek yok', () => {
    const e = { ...ORNEK, eslikGuvenilmez: true }
    expect(dogruOrani(bolum(e, 1, 8)!)).toBeNull()
    expect(hataliAraliklar(e)).toEqual([])
    expect(ozet(e).dogruYuzde).toBeNull()
    expect(satirlar(e)).toEqual([])
    expect(rozet(e, 0)).not.toContain('doğru')
  })

  test('hatalı öbekler bitişik ölçüleri birleştirir; en çok hata olan seçilir; seçim aralığı', () => {
    expect(hataliAraliklar(ORNEK)).toEqual([[3, 4], [7, 7]])
    expect(enHataliAralik(ORNEK)).toEqual([3, 4])
    expect(enHataliAralik(sonuc({ notalar: [nota(0, 1, 'DOGRU')] }))).toBeNull()
    expect(secimAraligi([9, 3, 4])).toEqual([3, 9])
    expect(secimAraligi([])).toBeNull()
  })

  test('noktalar ve önce/sonra: eser ve partiye göre, eskiden yeniye', () => {
    const k = (id: string, tarih: number, s: KSonuc): KayitOzeti => ({ id, tarih, sonuc: s })
    const a = k('a', 100, ORNEK)
    const b = k('b', 300, sonuc({ notalar: [nota(0, 3, 'DOGRU'), nota(1, 4, 'DOGRU'), nota(2, 5, 'HATALI')], yer: { tur: 'bulundu', olcuBas: 3, olcuSon: 5, kayitBasSn: 0 } }))
    const baska = k('c', 200, sonuc({ parti: 'B', notalar: ORNEK.notalar }))
    const yok = k('d', 400, sonuc({ notalar: [], yer: { tur: 'bulunamadi', neden: 'x' } }))
    const tum = [b, baska, a, yok]
    expect(noktalar(tum, 'e').map((n) => n.id)).toEqual(['a', 'c', 'b'])
    expect(noktalar(tum, 'e', 'A').map((n) => n.id)).toEqual(['a', 'b'])
    const o = oncekiyleKarsilastir(tum, b)!
    expect([o.bas, o.son]).toEqual([3, 5])
    expect(dogruOrani(o.once)).toBeCloseTo(0) // ölçü 3 ve 4 hatalı, ölçü 5 gri: değerlendirilen 2 nottan 0 doğru
    expect(oncekiyleKarsilastir(tum, a)).toBeNull()
  })

  test('metinler Android KontrolMetni ile aynı', () => {
    expect(miktar(10)).toBe('biraz')
    expect(miktar(100)).toBe('yarım ses')
    expect(miktar(-200)).toBe('1 ses')
    expect(miktar(300)).toBe('1 buçuk ses')
    const s = satirlar(ORNEK).map((r) => r.metin)
    expect(s).toContain('Ölçü 3: 1. nota yarım ses pes')
    expect(s).toContain('Ölçü 5: 1. nota değerlendirilemedi (ortam sesi)')
    expect(ozet(ORNEK).degerlendirilemeyenYuzde).toBe(14)
    expect(ozet(ORNEK).dogruYuzde).toBe(50)
    expect(hucre(bolum(ORNEK, 5, 6)!)).toEqual(['doğru oranı hesaplanamadı', '%100 değerlendirilemedi', '0 hata'])
    expect(gecmisOzeti(ORNEK)).toBe('Ölçü 1–8, notaların %50 doğru')
    const n = noktalar([{ id: 'x', tarih: 0, sonuc: sonuc({ notalar: [nota(0, 1, 'DEGERLENDIRILEMEDI')] }) }], 'e')[0]
    expect(zamanSatiri(n)).toContain('doğru oranı hesaplanamadı, %100 değerlendirilemedi')
  })

  test('K-072 bölüm ritim uyarısı: tür ve metin Android ile aynı, satır turuncu (kırmızı değil)', () => {
    const n = (i: number, olcu: number, bas: number, son: number): KNota => ({ i, olcu, midi: 60, bas, son, durum: 'DOGRU', cent: 0, ms: 0, gri: null })
    const notalar = [n(0, 3, 0, 0.45), n(1, 3, 0.5, 0.95), n(2, 4, 1.4, 1.9), n(3, 4, 1.9, 2.4), n(4, 5, 2.4, 2.9)]
    const giris = { tur: 'GEC' as const, olcuBas: 4, olcuSon: 5, notalar: [2, 3, 4], yon: 1, cent: null, ms: 300, bas: 1.4, son: 2.9 }
    const acele = { tur: 'ERKEN' as const, olcuBas: 4, olcuSon: 5, notalar: [3, 4], yon: -1, cent: null, ms: -400, bas: 1.9, son: 2.9 }
    const s = sonuc({ notalar, hatalar: [giris, acele] })
    expect(ritimTuru(s, giris)).toBe('GEC_GIRIS')   // öncesinde 0,45 sn sessizlik
    expect(ritimTuru(s, acele)).toBe('ACELE')       // bitişik nota
    expect(hataMetni(giris, 1, 'GEC_GIRIS')).toBe('Ölçü 4–5: bu girişe geç başladın (bölümde ortalama 0,3 sn geride)')
    expect(hataMetni(acele, 1, 'ACELE')).toBe('Ölçü 4–5: acele ettin, tempo hızlandı (bölümde ortalama 0,4 sn önde)')
    expect(hataMetni({ ...giris, olcuSon: 4 }, 1)).toBe('Ölçü 4: sürükledin, tempo yavaşladı (bölümde ortalama 0,3 sn geride)')
    expect(satirlar(s).map((r) => r.uyari)).toEqual([true, true])
  })
})

// ------------------------------------------------------------------ tarayıcı

/** Paket yüklenir, Kontrol sekmesi açılır. */
async function kontrolAc(page: Page) {
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'Test.nuk', mimeType: 'application/octet-stream', buffer: kontrolPaketi() })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await page.locator('#geri').click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  await page.locator('#sekme-kontrol').click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol')
}

/** Bas partisinin [bas]..[son] ölçülerini söyleyen sentetik kayıt; [degistir] (sıra, midi) → söylenen midi. */
function basKaydi(bas: number, son: number, degistir: (k: number, m: number) => number = (_k, m) => m) {
  return soylenmisKayit(KONTROL_BAS.slice((bas - 1) * 4, son * 4).map((m, k) => degistir(k, m)))
}

test.describe('Kontrol sekmesi', () => {
  test('dosyadan ses → sonuç: özet, değerlendirilemeyen ayrı, porte, Türkçe hata satırları; geçmişte kalır', async ({ page }) => {
    const disIstek: string[] = []
    page.on('request', (r) => { const u = r.url(); if (!u.startsWith('http://localhost') && !u.startsWith('blob:') && !u.startsWith('data:')) disIstek.push(u) })
    // R-4: mikrofon kendiliğinden açılmaz
    await page.addInitScript(() => {
      ;(window as unknown as { __mikrofonIstegi: number }).__mikrofonIstegi = 0
      const md = navigator.mediaDevices
      if (md) { const g = md.getUserMedia.bind(md); md.getUserMedia = (...a) => { (window as unknown as { __mikrofonIstegi: number }).__mikrofonIstegi++; return g(...a) } }
    })
    await kontrolAc(page)
    await page.locator('#kontrol-parti').selectOption({ label: 'Bas' })
    // ölçü 3–6; ölçü 4'ün ikinci notası iki yarım ses tiz
    await page.locator('#kontrol-dosya').setInputFiles(basKaydi(3, 6, (k, m) => (k === 5 ? m + 2 : m)))
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol-sonuc', { timeout: 60_000 })
    await expect(page.locator('body')).toHaveAttribute('data-kontrol', /^(worker|ana)$/)
    await expect(page.locator('#kontrol-dogru')).toContainText(/Notaların %\d+ doğru/)
    await expect(page.locator('#kontrol-ozet')).toContainText('Bas partisi, ölçü 3–6')
    // porte ve satırlar
    await expect(page.locator('#kontrol-porte')).toBeVisible()
    expect(await page.locator('.porte-daire').count()).toBeGreaterThan(0)
    const satirlar = await page.locator('.kontrol-metin').allTextContents()
    expect(satirlar.length).toBeGreaterThan(0)
    for (const s of satirlar) expect(s).toMatch(/^Ölçü \d+: /)
    expect(satirlar.some((s) => s.startsWith('Ölçü 4: '))).toBe(true)
    // gri satır kırmızı değil
    for (const li of await page.locator('.kontrol-hata[data-durum="gri"] .kontrol-nokta').all()) {
      expect(await li.evaluate((e) => (e as HTMLElement).style.background)).toContain('--hedef')
    }
    // geçmişte kalır (yeniden yüklense de)
    await page.reload()
    await page.locator('#sekme-kontrol').click()
    await expect(page.locator('.kontrol-ac')).toHaveCount(1)
    await expect(page.locator('.kontrol-ac')).toContainText('Test Korali')
    // kitaplıkta rozet
    await page.locator('#sekme-calis').click()
    await expect(page.locator('.kontrol-rozet')).toContainText(/^Son kontrol: /)
    expect(await page.evaluate(() => (window as unknown as { __mikrofonIstegi: number }).__mikrofonIstegi)).toBe(0)
    expect(disIstek).toEqual([])
  })

  test('ikinci kontrol önceki kontrolle yan yana; silme geri alınır; "Bu bölümü çalış" eser sayfasını aralıkla açar', async ({ page }) => {
    await kontrolAc(page)
    await page.locator('#kontrol-parti').selectOption({ label: 'Bas' })
    await page.locator('#kontrol-dosya').setInputFiles(basKaydi(3, 6, (k, m) => (k === 5 ? m + 2 : m)))
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol-sonuc', { timeout: 60_000 })
    await expect(page.locator('#kontrol-once-sonra')).toHaveCount(0) // ilk kontrolün önceki kaydı yok
    await page.locator('#geri').click()
    await page.waitForTimeout(20)
    await page.locator('#kontrol-parti').selectOption({ label: 'Bas' })
    // aynı bölüm yeniden (yine bir hata: "Bu bölümü çalış" en hatalı aralığı önerir)
    await page.locator('#kontrol-dosya').setInputFiles(basKaydi(3, 6, (k, m) => (k === 9 ? m - 2 : m)))
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol-sonuc', { timeout: 60_000 })
    await expect(page.locator('#kontrol-once-sonra')).toBeVisible()
    await expect(page.locator('#kontrol-once-sonra')).toContainText('Önceki kontrole göre')
    await expect(page.locator('#kontrol-zaman')).toContainText(/ölçü \d+–\d+: /)
    // gri oran, doğru oranından ayrı satır
    await expect(page.locator('#kontrol-once-sonra')).toContainText(/değerlendirilemedi/)
    // bu bölümü çalış
    const calis = page.locator('#kontrol-calis')
    await expect(calis).toContainText(/^Bu bölümü çalış: Ölçü/)
    await calis.click()
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
    // silme + geri al
    await page.locator('#geri').click()
    await page.locator('#sekme-kontrol').click()
    await expect(page.locator('.kontrol-ac')).toHaveCount(2)
    page.once('dialog', (d) => void d.accept())
    await page.locator('.kontrol-sil').first().click()
    await expect(page.locator('.kontrol-ac')).toHaveCount(1)
    await page.locator('#geri-al').click()
    await expect(page.locator('.kontrol-ac')).toHaveCount(2)
  })

  test('K-076 "hangi kaydı çaldın?": eserin kaydı yoksa yalnız dosya ve hiçbir şey; seçilen dosya kayıtta duyulmazsa söylenir', async ({ page }) => {
    await kontrolAc(page)
    await expect(page.locator('label[for="kontrol-calinan"]')).toHaveText('Kaydı alırken hangi kaydı çaldın?')
    expect(await page.locator('#kontrol-calinan option').evaluateAll((o) => o.map((x) => (x as HTMLOptionElement).value))).toEqual(['dosya', 'yok'])
    await expect(page.locator('#kontrol-calinan')).toHaveValue('yok')
    await expect(page.locator('#kontrol-calinan-dosya-alani')).toBeHidden()
    // K-077: girdi arayüzü ritimden söz etmez
    expect((await page.locator('.kontrol-alanlar').innerText()).toLowerCase()).not.toMatch(/ritim|tempo/)
    await page.locator('#kontrol-calinan').selectOption('dosya')
    await expect(page.locator('#kontrol-calinan-dosya-alani')).toBeVisible()
    // çalınan: başka bir ezgi (bu kayıtta duyulmaz)
    await page.locator('#kontrol-calinan-dosya').setInputFiles({ ...soylenmisKayit(KONTROL_BAS.slice(0, 8).map((m) => m + 7)), name: 'whatsapp.wav' })
    await expect(page.locator('#kontrol-calinan-dosya-sec')).toHaveText('whatsapp.wav')
    await page.locator('#kontrol-parti').selectOption({ label: 'Bas' })
    await page.locator('#kontrol-dosya').setInputFiles(basKaydi(3, 6))
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol-sonuc', { timeout: 60_000 })
    await expect(page.locator('#bildirim')).toContainText('Seçtiğin kayıt kayıtta duyulmadı')
    await expect(page.locator('#kontrol-ozet')).toContainText('Bas partisi, ölçü 3–6')
  })

  test('eserde iki yerde geçen bölümde yer bulunamaz: başlangıç ölçüsü sorulur, geçersiz değer reddedilir, yanıtla sonuç gelir', async ({ page }) => {
    await kontrolAc(page)
    await page.locator('#kontrol-parti').selectOption({ label: 'Bas' })
    // bas ölçü 1–3 = 5–7: kayıt eserde tek yere oturmaz
    await page.locator('#kontrol-dosya').setInputFiles(basKaydi(1, 3))
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol-soru', { timeout: 60_000 })
    await expect(page.locator('#kontrol-soru-tamam')).toBeVisible()
    await page.locator('#kontrol-olcu').fill('99')
    await page.locator('#kontrol-soru-tamam').click()
    await expect(page.locator('#kontrol-olcu-hata')).toHaveText('1 ile 8 arasında bir ölçü numarası yaz.')
    await page.locator('#kontrol-olcu').fill('5')
    await page.locator('#kontrol-soru-tamam').click()
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol-sonuc', { timeout: 60_000 })
    await expect(page.locator('#kontrol-ozet')).toContainText('Bas partisi, ölçü 5–7')
  })

  test('eser yokken dürüst ileti; çözülemeyen dosya iletiyle reddedilir', async ({ page }) => {
    await page.goto('./')
    await page.locator('#sekme-kontrol').click()
    await expect(page.locator('#kontrol-esersiz')).toContainText('Notayı telefonda hazırla ya da paket olarak aç')
    await page.locator('#kontrol-kitapliga').click()
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  })

  test('çözülemeyen ses dosyası: Türkçe ileti, ekran kontrole döner', async ({ page }) => {
    await kontrolAc(page)
    await page.locator('#kontrol-dosya').setInputFiles({ name: 'bozuk.wav', mimeType: 'audio/wav', buffer: Buffer.from('bu ses degil') })
    await expect(page.locator('#bildirim')).toContainText('Bu ses dosyası açılamadı')
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol')
  })
})
