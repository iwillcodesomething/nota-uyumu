import { readFileSync } from 'node:fs'
import AxeBuilder from '@axe-core/playwright'
import { expect, test, type Page } from '@playwright/test'
import { strFromU8, unzipSync } from 'fflate'
import { AB_EN_KISA_SN, abNotaJson, dogruNotalar, kayitAraligi, satirlar, type KNota, type KSonuc } from '../src/kontrol-tur'
import { KONTROL_BAS, kontrolPaketi, soylenmisKayit } from './yardimci'

// v5 DoD web eksikleri (docs/olcumler/v5-dod-envanter.md §1 ve §6): hikâye 6 A/B dinleme (satır kimliğiyle), Kontrol'de
// "Bu sonuç yanlış" hata dosyası (indirme; ağ yok, R-1), analiz sırasında "sekme açık kalmalı" iletisi. İlk bölüm Node'da
// (Android KontrolDinleyici / HataSatiri.kayitAraligi kuralları), ikinci bölüm tarayıcıda ürün motoruyla (gerçek çekirdek,
// Web Worker). Kayıtlar sentetiktir (soylenmisKayit; gerçek kayıt yok).

const nota = (i: number, olcu: number, midi: number, bas: number | null, son: number | null, durum: KNota['durum'] = 'DOGRU'): KNota =>
  ({ i, olcu, midi, bas, son, durum, cent: null, ms: null, gri: durum === 'DEGERLENDIRILEMEDI' ? 'SESSIZ' : null })

const ORNEK: KSonuc = {
  surum: 2, eserId: 'e', parti: 'p1-v1', kaynak: 'NOTA', yer: { tur: 'bulundu', olcuBas: 3, olcuSon: 4, kayitBasSn: 0.8 }, ton: null,
  notalar: [nota(8, 3, 52, 0.8, 1.27), nota(9, 3, 55, 1.3, 1.77, 'HATALI'), nota(10, 3, 57, null, null, 'DEGERLENDIRILEMEDI'), nota(13, 4, 52, 3.3, 3.77, 'HATALI')],
  hatalar: [
    { tur: 'PERDE', olcuBas: 3, olcuSon: 3, notalar: [9], yon: -1, cent: -200, ms: null, bas: 1.3, son: 1.77 },
    { tur: 'EKSIK_NOTA', olcuBas: 4, olcuSon: 4, notalar: [13], yon: 0, cent: null, ms: null, bas: 3.3, son: 3.3 },
    { tur: 'FAZLA_NOTA', olcuBas: 4, olcuSon: 4, notalar: [13], yon: 0, cent: null, ms: null, bas: 3.4, son: 3.6 },
  ],
}
const NOTA = JSON.stringify({ partiler: [{ id: 'p0-v1', ad: 'Soprano', notalar: [] }, { id: 'p1-v1', ad: 'Bas', notalar: KONTROL_BAS.map((m, i) => [m, i * 0.5, 0.5, Math.floor(i / 4) + 1, i]) }] })

test.describe('A/B dinleme kuralları (Node)', () => {
  test.beforeEach(({}, info) => { test.skip(info.project.name !== 'masaustu', 'Node denetimi; bir kez koşması yeter') })

  test('kayıt dilimi: hata aralığı, eksik nota hariç; gri satırda notanın yeri; yeri olmayan notada yok (Android kayitAraligi)', () => {
    const r = satirlar(ORNEK)
    const by = (k: string) => r.find((x) => x.kimlik === k)!
    expect(kayitAraligi(ORNEK, by('9:3'))).toEqual([1.3, 1.77])
    // birleşik satır (EKSIK + FAZLA aynı notada): eksik notanın kayıtta yeri yok, fazla notanınki alınır
    expect(by('13:4').turler).toEqual(['EKSIK_NOTA', 'FAZLA_NOTA'])
    expect(kayitAraligi(ORNEK, by('13:4'))).toEqual([3.4, 3.6])
    // gri satır, kayıtta yeri yok
    expect(kayitAraligi(ORNEK, by('10:3'))).toBeNull()
  })

  test('doğru notalar partinin yazılı notalarından (eser zamanı); eser yoksa sonuçtaki perdeler, süre kayıttan', () => {
    const r = satirlar(ORNEK)
    const by = (k: string) => r.find((x) => x.kimlik === k)!
    expect(dogruNotalar(NOTA, ORNEK, by('9:3'))).toEqual([{ midi: KONTROL_BAS[9], bas: 4.5, sure: 0.5 }])
    expect(dogruNotalar(NOTA, ORNEK, by('10:3'))).toEqual([{ midi: KONTROL_BAS[10], bas: 5, sure: 0.5 }])
    // eser silinmiş ya da nota bozuk: sonuçtaki yazılı perde, süre kayıttan (en az 0,45 sn); kayıtta yoksa 0,6 sn
    const yedek = dogruNotalar(null, ORNEK, by('9:3'))
    expect(yedek.map((n) => [n.midi, n.bas])).toEqual([[55, 0]])
    expect(yedek[0].sure).toBeCloseTo(0.47, 6)
    expect(dogruNotalar('bozuk', ORNEK, by('10:3'))).toEqual([{ midi: 57, bas: 0, sure: 0.6 }])
  })

  test('sentez notası: tek parti, ilk notadan başlar, en kısa süre 0,45 sn, sonda pay', () => {
    const j = JSON.parse(abNotaJson([{ midi: 50, bas: 4, sure: 0.25 }, { midi: 52, bas: 4.5, sure: 0.5 }]))
    expect(j.bicim).toBe('nota-uyumu-nota')
    expect(j.partiler).toHaveLength(1)
    expect(j.partiler[0].notalar).toEqual([[50, 0, AB_EN_KISA_SN, 1, 0], [52, 0.5, 0.5, 1, 1]])
    expect(j.olculer[0].son).toBeCloseTo(1.15)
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

/** Bas ölçü 3–6; ölçü 4'ün ikinci notası (eserin 14. notası, yazılı midi 52) bir ses pes (50). */
const HATALI = () => soylenmisKayit(KONTROL_BAS.slice(8, 24).map((m, k) => (k === 5 ? m - 2 : m)))

async function sonucBekle(page: Page) {
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol-sonuc', { timeout: 90_000 })
}

/** Son çalınan A/B parçasının iki bölümünün perdesi (MIDI, özilinti; parçanın ortasından 0,25 sn). */
async function abPerdeleri(page: Page): Promise<{ dogru: number; kayit: number | null; araSn: number }> {
  return page.evaluate(() => {
    const p = (window as unknown as { __nuAbParca: { ornekler: Float32Array; hiz: number; dogruSonu: number; kayitBasi: number } }).__nuAbParca
    const perde = (bas: number, son: number) => {
      const orta = Math.floor((bas + son) / 2), n = Math.floor(0.25 * p.hiz)
      const x = p.ornekler.subarray(Math.max(bas, orta - (n >> 1)), Math.min(son, orta + (n >> 1)))
      const enK = Math.floor(p.hiz / 700), enB = Math.floor(p.hiz / 60)
      const r = (l: number) => { let s = 0, a = 0, b = 0; for (let i = 0; i + l < x.length; i++) { s += x[i] * x[i + l]; a += x[i] * x[i]; b += x[i + l] * x[i + l] } return s / Math.sqrt(a * b + 1e-12) }
      const d: number[] = []
      for (let l = enK; l <= enB; l++) d.push(r(l))
      const en = Math.max(...d)
      // oktav hatasına karşı: en büyüğün %90'ını geçen ilk yerel tepe
      let k = d.findIndex((v, i) => v >= 0.9 * en && i > 0 && v >= d[i - 1] && v >= (d[i + 1] ?? -1))
      if (k < 0) k = d.indexOf(en)
      return 69 + 12 * Math.log2(p.hiz / (k + enK) / 440)
    }
    return {
      dogru: perde(0, p.dogruSonu),
      kayit: p.kayitBasi >= 0 ? perde(p.kayitBasi, p.ornekler.length) : null,
      araSn: p.kayitBasi >= 0 ? (p.kayitBasi - p.dogruSonu) / p.hiz : -1,
    }
  })
}

test.describe('Kontrol sonucu: A/B dinleme (hikâye 6)', () => {
  test('hata satırına dokununca önce doğrusu (yazılı perde), sonra koristin kaydından o dilim; Tekrar dinle, Durdur', async ({ page }) => {
    const disIstek: string[] = []
    page.on('request', (r) => { const u = r.url(); if (!u.startsWith('http://localhost') && !u.startsWith('blob:') && !u.startsWith('data:')) disIstek.push(u) })
    await kontrolAc(page)
    await page.locator('#kontrol-dosya').setInputFiles(HATALI())
    await sonucBekle(page)
    await expect(page.locator('#kontrol-ab-ipucu')).toBeVisible()
    await expect(page.locator('#kontrol-ab')).toBeHidden()
    const satir = page.locator('.kontrol-hata[data-durum="hata"]').filter({ hasText: /^\s*Ölçü 4: 2\. nota/ })
    await expect(satir).toHaveCount(1)
    const kimlik = await satir.getAttribute('data-kimlik')
    expect(kimlik).toBe('13:4') // satır kimliği (nota indeksi:ölçü, K-079)
    await satir.locator('.kontrol-dinle').click()
    const panel = page.locator('#kontrol-ab')
    await expect(panel).toBeVisible()
    await expect(page.locator(`.kontrol-hata[data-kimlik="${kimlik}"]`)).toHaveAttribute('data-secili', '1')
    await expect(page.locator('#kontrol-ab-satir')).toHaveText(/^Ölçü 4: 2\. nota/)
    await expect(panel).toHaveAttribute('data-faz', 'dogrusu')
    await expect(page.locator('#kontrol-ab-durum')).toHaveText('Önce doğrusu çalıyor')
    await expect(panel).toHaveAttribute('data-kayit', 'var')
    await expect(panel).toHaveAttribute('data-faz', 'senin', { timeout: 5000 })
    await expect(page.locator('#kontrol-ab-durum')).toHaveText('Şimdi senin kaydın çalıyor')
    await expect(panel).toHaveAttribute('data-faz', 'bitti', { timeout: 5000 })
    await expect(page.locator('#kontrol-ab-durum')).toHaveText('Doğrusu ve senin kaydın')
    // sesin içeriği: doğrusu yazılı perde (52), kayıt dilimi koristin söylediği (50); arada 300 ms
    const p = await abPerdeleri(page)
    expect(Math.abs(p.dogru - KONTROL_BAS[13]), `doğrusu ${p.dogru.toFixed(2)}`).toBeLessThan(0.5)
    expect(Math.abs((p.kayit ?? 0) - (KONTROL_BAS[13] - 2)), `kayıt ${p.kayit?.toFixed(2)}`).toBeLessThan(0.5)
    expect(p.araSn).toBeCloseTo(0.3, 2)
    // tekrar dinle
    await page.locator('#kontrol-ab-tekrar').click()
    await expect(panel).toHaveAttribute('data-faz', 'dogrusu')
    await expect(panel).toHaveAttribute('data-faz', 'bitti', { timeout: 8000 })
    // erişilebilirlik: A/B paneli açıkken ciddi/kritik axe ihlali yok (aydınlık ve karanlık)
    for (const tema of ['light', 'dark'] as const) {
      await page.emulateMedia({ colorScheme: tema })
      await page.waitForTimeout(400)
      const r = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa', 'best-practice']).analyze()
      expect(r.violations.filter((v) => v.impact === 'serious' || v.impact === 'critical').map((v) => `${tema}: ${v.id} ${v.nodes.slice(0, 2).map((n) => n.target.join(' ')).join(' | ')}`)).toEqual([])
    }
    await page.emulateMedia({ colorScheme: 'light' })
    // durdur: panel kapanır, seçim kalkar
    await page.locator('#kontrol-ab-durdur').click()
    await expect(panel).toBeHidden()
    await expect(page.locator('.kontrol-hata[data-secili]')).toHaveCount(0)
    expect(disIstek).toEqual([])
  })

  test('geçmişten açılan kontrolde (sayfa yenilense de) kayıt dinlenir; silinince ses de silinir, Geri al geri getirir', async ({ page }) => {
    await kontrolAc(page)
    await page.locator('#kontrol-dosya').setInputFiles(HATALI())
    await sonucBekle(page)
    await page.reload()
    await page.locator('#sekme-kontrol').click()
    await page.locator('.kontrol-ac').first().click()
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol-sonuc')
    await page.locator('.kontrol-hata[data-kimlik="13:4"] .kontrol-dinle').click()
    await expect(page.locator('#kontrol-ab')).toHaveAttribute('data-kayit', 'var')
    await expect(page.locator('#kontrol-ab')).toHaveAttribute('data-faz', 'bitti', { timeout: 8000 })
    expect((await abPerdeleri(page)).kayit).not.toBeNull()
    // depo: kontrol başına bir ses anahtarı
    const sesAnahtarlari = () => page.evaluate(async () => {
      const db: IDBDatabase = await new Promise((ok, red) => { const r = indexedDB.open('nota-uyumu'); r.onsuccess = () => ok(r.result); r.onerror = () => red(r.error) })
      const anahtarlar: IDBValidKey[] = await new Promise((ok) => { const r = db.transaction('kv').objectStore('kv').getAllKeys(); r.onsuccess = () => ok(r.result) })
      db.close()
      return anahtarlar.map(String).filter((k) => k.startsWith('kontrol-ses|'))
    })
    expect(await sesAnahtarlari()).toHaveLength(1)
    page.once('dialog', (d) => void d.accept())
    await page.locator('#kontrol-sil').click()
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol')
    expect(await sesAnahtarlari()).toHaveLength(0)
    await page.locator('#geri-al').click()
    await expect(page.locator('.kontrol-ac')).toHaveCount(1)
    expect(await sesAnahtarlari()).toHaveLength(1)
  })

  test('sesi saklanmamış (eski) kontrolde yalnız doğrusu çalar ve bu dürüstçe söylenir; gri satır da dinlenir', async ({ page }) => {
    await page.goto('./')
    await page.locator('#paket-sec').setInputFiles({ name: 'Test.nuk', mimeType: 'application/octet-stream', buffer: kontrolPaketi() })
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
    const eserId = await page.evaluate(async () => {
      const db: IDBDatabase = await new Promise((ok, red) => { const r = indexedDB.open('nota-uyumu'); r.onsuccess = () => ok(r.result); r.onerror = () => red(r.error) })
      const ids: IDBValidKey[] = await new Promise((ok) => { const r = db.transaction('eserler').objectStore('eserler').getAllKeys(); r.onsuccess = () => ok(r.result) })
      db.close()
      return String(ids[0])
    })
    await page.evaluate(async (json) => {
      const db: IDBDatabase = await new Promise((ok, red) => { const r = indexedDB.open('nota-uyumu'); r.onsuccess = () => ok(r.result); r.onerror = () => red(r.error) })
      const kayit = { id: 'k1-sessiz', eserId: JSON.parse(json).eserId, baslik: 'Test Korali', partiAdi: 'Bas', tarih: 1_765_000_000_000, sonuc: json }
      await new Promise<void>((ok, red) => {
        const tx = db.transaction('kv', 'readwrite'); const st = tx.objectStore('kv')
        st.put(kayit, 'kontrol|k1-sessiz'); st.put(['k1-sessiz'], 'kontrol-dizin')
        tx.oncomplete = () => ok(); tx.onerror = () => red(tx.error)
      })
      db.close()
    }, JSON.stringify({ ...ORNEK, eserId }))
    await page.reload()
    await page.locator('#sekme-kontrol').click()
    await page.locator('.kontrol-ac').first().click()
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol-sonuc')
    await page.locator('.kontrol-hata[data-kimlik="9:3"] .kontrol-dinle').click()
    const panel = page.locator('#kontrol-ab')
    await expect(panel).toHaveAttribute('data-kayit', 'yok')
    await expect(page.locator('#kontrol-ab-ileti')).toHaveText('Bu kontrolün ses kaydı bu cihazda saklanmamış. Yalnız doğrusu çalıyor.')
    await expect(panel).toHaveAttribute('data-faz', 'bitti', { timeout: 5000 })
    // doğrusu eserin yazılı notasından (Bas, eserin 10. notası)
    expect(Math.abs((await abPerdeleri(page)).dogru - KONTROL_BAS[9])).toBeLessThan(0.5)
    // gri satır (kayıtta yeri yok): yalnız doğrusu, "dinlenecek yer yok"
    await page.locator('.kontrol-hata[data-kimlik="10:3"] .kontrol-dinle').click()
    await expect(page.locator('#kontrol-ab-satir')).toHaveText(/^Ölçü 3: 3\. nota değerlendirilemedi/)
    await expect(page.locator('#kontrol-ab-ileti')).toHaveText('Bu notada senin kaydından dinlenecek bir yer yok. Yalnız doğrusu çalıyor.')
    await expect(panel).toHaveAttribute('data-faz', 'bitti', { timeout: 5000 })
    expect(Math.abs((await abPerdeleri(page)).dogru - KONTROL_BAS[10])).toBeLessThan(0.5)
  })
})

// ------------------------------------------------------------------ "Bu sonuç yanlış" (Kontrol)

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
  await expect(page.locator('#bildirim')).toContainText('Hata dosyası indirildi')
  return { ad: d.suggestedFilename(), dosyalar: unzipSync(new Uint8Array(readFileSync((await d.path())!))) }
}

test.describe('Kontrol sonucu: "Bu sonuç yanlış"', () => {
  test.beforeEach(async ({ page }) => {
    // Başsız tarayıcıda Web Share genelde yok; olsa da indirme yolu sınansın
    await page.addInitScript(() => { Object.defineProperty(Navigator.prototype, 'share', { configurable: true, value: undefined }) })
  })

  test('hata dosyası indirilir (Android ile aynı içerik); onaysız ses yok, onaylı özgün kayıt var; ağ isteği yok', async ({ page }) => {
    const disIstek: string[] = []
    page.on('request', (r) => { const u = r.url(); if (!u.startsWith('http://localhost') && !u.startsWith('blob:') && !u.startsWith('data:')) disIstek.push(u) })
    await kontrolAc(page)
    const kayit = HATALI()
    await page.locator('#kontrol-dosya').setInputFiles(kayit)
    await sonucBekle(page)
    // geliştirici yardımı kapalıyken de görünür (Android Kontrol menüsü gibi)
    const { ad, dosyalar } = await paketiIndir(page, 'burada doğru söyledim', false)
    expect(ad).toMatch(/^nota-uyumu-hata-\d{8}-\d{6}\.zip$/)
    expect(Object.keys(dosyalar).sort()).toEqual(['hata.json', 'kontrol-sonuc.json'])
    const hata = JSON.parse(strFromU8(dosyalar['hata.json']))
    expect(hata).toMatchObject({
      bicim: 'nota-uyumu-hata', surum: 1, platform: 'web', not: 'burada doğru söyledim', hamKayitVar: false, onay: { hamKayit: false },
      eser: { baslik: 'Test Korali', id: expect.stringMatching(/test-korali$/) }, parti: { lineId: 'p1-v1', ad: 'Bas' },
      olcuAraligi: { ilk: 3, son: 6 }, ayarlar: { ekran: 'kontrol', kaynak: 'NOTA' },
    })
    expect(hata.uygulama.surum).toMatch(/^\d+\.\d+/)
    const sonuc = JSON.parse(strFromU8(dosyalar['kontrol-sonuc.json']))
    expect(sonuc.parti).toBe('p1-v1')
    expect(sonuc.hatalar.some((h: { olcuBas: number }) => h.olcuBas === 4)).toBe(true)
    expect(hata.ayarlar.sonucSurumu).toBe(sonuc.surum)

    const onayli = await paketiIndir(page, '', true)
    expect(Object.keys(onayli.dosyalar).sort()).toEqual(['hata.json', 'kayit.wav', 'kontrol-sonuc.json'])
    expect(Buffer.from(onayli.dosyalar['kayit.wav']).equals(kayit.buffer)).toBe(true) // özgün dosya, baytı baytına
    const h2 = JSON.parse(strFromU8(onayli.dosyalar['hata.json']))
    expect(h2.hamKayitVar).toBe(true)
    expect(h2.not).toBeNull()
    expect(disIstek).toEqual([])
  })
})

// ------------------------------------------------------------------ ekran kapalı analiz yok: dürüst ileti

test('analiz sürerken "bu sekme açık kalmalı" iletisi görünür (web\'de ekran kapalı analiz ve bildirim yok)', async ({ page }) => {
  await kontrolAc(page)
  await page.locator('#kontrol-dosya').setInputFiles(soylenmisKayit([...KONTROL_BAS, ...KONTROL_BAS]))
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kontrol-analiz')
  await expect(page.locator('#kontrol-sekme-notu')).toHaveText(/^Analiz sürerken bu sekme açık kalmalı\. /)
  await expect(page.locator('#kontrol-sekme-notu')).toContainText('bitince bildirim de gelmez')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', /^kontrol-(sonuc|soru)$/, { timeout: 120_000 })
})
