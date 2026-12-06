import AxeBuilder from '@axe-core/playwright'
import { expect, test, type Page } from '@playwright/test'
import { bolum, dogruOrani, enHataliAralik, gecmisOzeti, griOrani, hataliAraliklar, hataMetni, hucre, miktar, noktalar, oncekiyleKarsilastir, ozet, ritimTuru, rozet, satirlar, secimAraligi, sonucOku, tekillestir, hatalarAcik, zamanSatiri, type KHata, type KNota, type KSonuc, type KayitOzeti } from '../src/kontrol-tur'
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
    expect(hataMetni(acele, 1, 'ACELE')).toBe('Ölçü 4–5: acele ediyorsun, tempo hızlanıyor (bölümde ortalama 0,4 sn önde)')
    expect(hataMetni({ ...giris, olcuSon: 4 }, 1)).toBe('Ölçü 4: sürüklüyorsun, tempo yavaşlıyor (bölümde ortalama 0,3 sn geride)')
    expect(satirlar(s).map((r) => r.uyari)).toEqual([true, true])
  })
})

// K-079: motor aynı notaya birden çok hata koyduğunda (PERDE + iki FAZLA, gri notada FAZLA) liste nota başına tek satır.
const YINELENEN: KSonuc = sonuc({
  yer: { tur: 'bulundu', olcuBas: 2, olcuSon: 3, kayitBasSn: 1 },
  notalar: [
    { i: 4, olcu: 2, midi: 60, bas: 1, son: 1.45, durum: 'DOGRU', cent: 3, ms: null, gri: null },
    { i: 5, olcu: 2, midi: 62, bas: 1.5, son: 1.7, durum: 'HATALI', cent: 100, ms: null, gri: null },
    { i: 6, olcu: 2, midi: 64, bas: null, son: null, durum: 'DEGERLENDIRILEMEDI', cent: null, ms: null, gri: 'SESSIZ' },
    { i: 9, olcu: 3, midi: 62, bas: 3.5, son: 3.95, durum: 'HATALI', cent: 1200, ms: null, gri: null },
  ],
  hatalar: [
    { tur: 'PERDE', olcuBas: 2, olcuSon: 2, notalar: [5], yon: 1, cent: 100, ms: null, bas: 1.5, son: 1.7 },
    { tur: 'FAZLA_NOTA', olcuBas: 2, olcuSon: 2, notalar: [5], yon: 0, cent: null, ms: null, bas: 1.72, son: 1.85 },
    { tur: 'FAZLA_NOTA', olcuBas: 2, olcuSon: 2, notalar: [5], yon: 0, cent: null, ms: null, bas: 1.86, son: 1.98 },
    { tur: 'FAZLA_NOTA', olcuBas: 2, olcuSon: 2, notalar: [6], yon: 0, cent: null, ms: null, bas: 2.1, son: 2.3 },
    { tur: 'OKTAV', olcuBas: 3, olcuSon: 3, notalar: [9], yon: 1, cent: 1200, ms: null, bas: 3.5, son: 3.95 },
  ],
})
const YINELENEN_METIN = [
  'Ölçü 2: 2. nota yarım ses tiz + 2 fazladan nota',
  'Ölçü 2: fazladan bir nota söylenmiş + değerlendirilemedi (ses duyulmadı)',
  'Ölçü 3: 1. nota bir oktav tiz',
]

test.describe('Kontrol K-079: nota başına tek satır (Node)', () => {
  test.beforeEach(({}, info) => { test.skip(info.project.name !== 'masaustu', 'Node denetimi; bir kez koşması yeter') })

  test('aynı notadaki hatalar tek satırda; bütün türler metinde; kimlik tekil; eski kayıt birleşir, hata kaybolmaz', () => {
    const r = satirlar(YINELENEN)
    expect(r.map((x) => x.metin)).toEqual(YINELENEN_METIN)
    expect(r.map((x) => x.kimlik)).toEqual(['5:2', '6:2', '9:3'])
    expect(r[0].turler).toEqual(['PERDE', 'FAZLA_NOTA', 'FAZLA_NOTA'])
    const y = sonucOku(JSON.stringify(YINELENEN))
    expect(y.hatalar.length).toBe(3)
    expect(hatalarAcik(y)).toEqual(YINELENEN.hatalar)
    // yinelenme yoksa aynı nesne (Kotlin tekillestir ile aynı)
    expect(tekillestir(ORNEK)).toBe(ORNEK)
  })

  test('fuzz: rastgele sonuçlarda satır kimliği ve (nota, ölçü) tekil, tür/yön çoklu kümesi korunur', () => {
    const turler: KHata['tur'][] = ['PERDE', 'OKTAV', 'ERKEN', 'GEC', 'EKSIK_NOTA', 'FAZLA_NOTA']
    let tohum = 1
    const rnd = () => { tohum = (tohum * 1103515245 + 12345) % 2147483648; return tohum / 2147483648 }
    const anahtar = (h: { tur: string; yon: number }) => `${h.tur}/${h.yon}`
    for (let t = 0; t < 300; t++) {
      const ns: KNota[] = Array.from({ length: 24 }, (_, i) => {
        const gri = rnd() < 0.2
        return { i: i % 12, olcu: 10 + Math.floor(i / 4) + (i >= 12 ? 4 : 0), midi: 60, bas: 1 + i, son: 1.4 + i, durum: gri ? 'DEGERLENDIRILEMEDI' : 'DOGRU', cent: null, ms: null, gri: gri ? 'GURULTU' : null }
      })
      const hs: KHata[] = []
      ns.forEach((n, k) => {
        const adet = rnd() < 0.4 ? 1 + Math.floor(rnd() * 4) : 0
        for (let a = 0; a < adet; a++) {
          const son = Math.min(ns.length - 1, k + Math.floor(rnd() * 3))
          hs.push({ tur: turler[Math.floor(rnd() * turler.length)], olcuBas: n.olcu, olcuSon: Math.max(n.olcu, ns[son].olcu),
            notalar: ns.slice(k, son + 1).map((x) => x.i), yon: rnd() < 0.5 ? -1 : 1, cent: 120, ms: 150, bas: (n.bas as number) + rnd() * 0.3, son: (n.son as number) + 0.3 })
        }
      })
      const ham = sonuc({ notalar: ns, hatalar: hs.sort((a, b) => a.bas - b.bas) })
      const r = satirlar(ham)
      expect(new Set(r.map((x) => x.kimlik)).size).toBe(r.length)
      expect(new Set(r.map((x) => `${x.notaIndeksi}:${x.olcu}`)).size).toBe(r.length)
      expect(r.flatMap((x) => x.turler).sort()).toEqual(ham.hatalar.map((h) => h.tur).sort())
      const tekil = tekillestir(ham)
      expect(tekil.hatalar.flatMap((h) => [h, ...(h.ekler ?? [])]).map(anahtar).sort()).toEqual(ham.hatalar.map(anahtar).sort())
      expect(hatalarAcik(tekil).length).toBe(ham.hatalar.length)
      for (const n of ns.filter((x) => x.durum === 'DEGERLENDIRILEMEDI')) expect(r.some((x) => x.notaIndeksi === n.i && x.olcu === n.olcu)).toBe(true)
    }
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

  test('K-079: aynı notaya PERDE + FAZLA düşen eski kayıt açılır; liste nota başına tek satır, iki tür yazar; işaret satır kimliğiyle', async ({ page }) => {
    await page.goto('./')
    await expect(page.locator('body')).toHaveAttribute('data-ekran', /.+/)
    // K-079 öncesi biçimde kayıt (ekler alanı yok, aynı notaya beş hata satırı) doğrudan cihaz deposuna
    await page.evaluate(async (json) => {
      const db: IDBDatabase = await new Promise((ok, red) => { const r = indexedDB.open('nota-uyumu', 1); r.onsuccess = () => ok(r.result); r.onerror = () => red(r.error)
        r.onupgradeneeded = () => { r.result.createObjectStore('eserler', { keyPath: 'id' }); r.result.createObjectStore('kv') } })
      const kayit = { id: 'k1-eski', eserId: 'e', baslik: 'Yinelenen', partiAdi: 'Alto', tarih: 1_765_000_000_000, sonuc: json }
      await new Promise<void>((ok, red) => {
        const tx = db.transaction('kv', 'readwrite'); const st = tx.objectStore('kv')
        st.put(kayit, 'kontrol|k1-eski'); st.put(['k1-eski'], 'kontrol-dizin')
        tx.oncomplete = () => ok(); tx.onerror = () => red(tx.error)
      })
      db.close()
    }, JSON.stringify(YINELENEN))
    await page.reload()
    await page.locator('#sekme-kontrol').click()
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol')
    await page.locator('.kontrol-ac').first().click()
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol-sonuc')
    await expect(page.locator('#kontrol-liste .kontrol-hata')).toHaveCount(3)
    expect(await page.locator('.kontrol-metin').allTextContents()).toEqual(YINELENEN_METIN)
    await expect(page.locator('.kontrol-hata[data-kimlik="5:2"]')).toHaveAttribute('data-turler', 'PERDE FAZLA_NOTA FAZLA_NOTA')
    // kimlikler tekil
    const kimlikler = await page.locator('.kontrol-hata').evaluateAll((l) => l.map((e) => (e as HTMLElement).dataset.kimlik))
    expect(new Set(kimlikler).size).toBe(3)
    // işaret (seçim) satır kimliğiyle: yalnız 5:2 satırı → "Bu bölümü çalış: Ölçü 2"
    await expect(page.locator('#kontrol-calis')).toContainText('Ölçü 2–3')
    await page.locator('.kontrol-hata[data-kimlik="5:2"]').evaluate((e) => e.scrollIntoView({ block: 'center' }))
    await page.locator('.kontrol-hata[data-kimlik="5:2"] .kontrol-sec').check()
    await expect(page.locator('#kontrol-calis')).toHaveText(/Ölçü 2$/)
    await page.locator('.kontrol-hata[data-kimlik="5:2"] .kontrol-sec').uncheck()
    await expect(page.locator('#kontrol-calis')).toContainText('Ölçü 2–3')
    // gri notadaki FAZLA satırı (6:2) işaretlenebilir hata satırıdır
    // alt çubuk (sabit) görünür alandaki son satırı örter; kullanıcı gibi satırı ortaya kaydır
    await page.locator('.kontrol-hata[data-kimlik="6:2"]').evaluate((e) => e.scrollIntoView({ block: 'center' }))
    await page.locator('.kontrol-hata[data-kimlik="6:2"] .kontrol-sec').check()
    await expect(page.locator('#kontrol-calis')).toHaveText(/Ölçü 2$/)
  })

  // K-081: Kontrol yalnız koristin kendi sesinin olduğu kayıtlar içindir.
  const KAPSAM_NOTU = 'Kontrol yalnız kendi sesinin olduğu kayıtlarda çalışır. Referansı kulaklıktan dinleyerek kaydet; hoparlörden çalan eşlik ya da başka sesler varsa sonuç verilemez.'
  const ESLIK_ILETI = 'Bu kayıtta eşlik ya da başka sesler duyuluyor; sonuç verilemez. Kontrol yalnız kendi sesinin olduğu kayıtlarda çalışır. Referansı kulaklıktan dinleyerek yeniden kaydet.'

  /** axe (WCAG 2.2 AA) aydınlık ve karanlık temada: ciddi ya da kritik ihlal yok (kontrast dahil). */
  async function axeTemiz(page: Page) {
    const ihlal: string[] = []
    for (const tema of ['light', 'dark'] as const) {
      await page.emulateMedia({ colorScheme: tema })
      await page.waitForTimeout(400)
      const r = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']).analyze()
      for (const v of r.violations) if (v.impact === 'serious' || v.impact === 'critical') ihlal.push(`${tema}: ${v.id} ${v.nodes.map((n) => n.target.join(' ')).join(' | ')}`)
    }
    await page.emulateMedia({ colorScheme: 'light' })
    expect(ihlal).toEqual([])
  }

  test('K-081: kapsam notu kayıt seçmeden önce görünür (eser varken ve yokken), erişilebilir', async ({ page }) => {
    await page.goto('./')
    await page.locator('#sekme-kontrol').click()
    await expect(page.locator('#kontrol-kapsam-notu')).toHaveText(KAPSAM_NOTU)
    await kontrolAc(page)
    const not = page.locator('#kontrol-kapsam-notu')
    await expect(not).toBeVisible()
    await expect(not).toHaveText(KAPSAM_NOTU)
    // ekran okuyucu: düz metin paragrafı, gizli değil
    expect(await not.evaluate((e) => e.tagName + '|' + (e.getAttribute('aria-hidden') ?? ''))).toBe('P|')
    // kayıt seçme düğmelerinden önce
    const notAlt = (await not.boundingBox())!.y + (await not.boundingBox())!.height
    expect(notAlt).toBeLessThanOrEqual((await page.locator('#kontrol-dosyadan').boundingBox())!.y)
    await axeTemiz(page)
  })

  test('K-081: eşlikli kayıt: puan ve "güvenilir değil" damgası yerine ileti; renkli nota ve ölçü ölçü liste yok', async ({ page }) => {
    await page.goto('./')
    await expect(page.locator('body')).toHaveAttribute('data-ekran', /.+/)
    // eşlik kapısının "güvenilir değil" dediği sonuç (doğru ve hatalı notalar olsa da) doğrudan cihaz deposuna
    await page.evaluate(async (json) => {
      const db: IDBDatabase = await new Promise((ok, red) => { const r = indexedDB.open('nota-uyumu', 1); r.onsuccess = () => ok(r.result); r.onerror = () => red(r.error)
        r.onupgradeneeded = () => { r.result.createObjectStore('eserler', { keyPath: 'id' }); r.result.createObjectStore('kv') } })
      const kayit = { id: 'k-eslik', eserId: 'e', baslik: 'Eşlikli', partiAdi: 'Alto', tarih: 1_765_000_000_000, sonuc: json }
      await new Promise<void>((ok, red) => {
        const tx = db.transaction('kv', 'readwrite'); const st = tx.objectStore('kv')
        st.put(kayit, 'kontrol|k-eslik'); st.put(['k-eslik'], 'kontrol-dizin')
        tx.oncomplete = () => ok(); tx.onerror = () => red(tx.error)
      })
      db.close()
    }, JSON.stringify({ ...YINELENEN, eslikGuvenilmez: true }))
    await page.reload()
    await page.locator('#sekme-kontrol').click()
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol')
    await page.locator('.kontrol-ac').first().click()
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol-sonuc')
    await expect(page.locator('#kontrol-eslik')).toHaveText(ESLIK_ILETI)
    await expect(page.locator('#kontrol-eslik')).toHaveAttribute('role', 'status')
    await expect(page.locator('body')).not.toContainText('Eşlik nedeniyle sonuç güvenilir değil')
    await expect(page.locator('#kontrol-dogru')).toHaveCount(0)
    await expect(page.locator('#kontrol-ozet')).not.toContainText('doğru')
    // R-3: renkli (yeşil/kırmızı) nota yok; porte, ölçü ölçü liste ve "Bu bölümü çalış" yok
    await expect(page.locator('#kontrol-porte')).toHaveCount(0)
    await expect(page.locator('.porte-daire')).toHaveCount(0)
    await expect(page.locator('.kontrol-hata')).toHaveCount(0)
    await expect(page.locator('#kontrol-calis')).toHaveCount(0)
    await axeTemiz(page)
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
