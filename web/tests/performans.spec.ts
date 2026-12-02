import { expect, test } from '@playwright/test'
import { mkdirSync, writeFileSync } from 'node:fs'
import { testPaketi, uzunPaket } from './yardimci'

/**
 * GOREV-6 D6: performans tabanı (web). Soğuk açılış, paket açma, Dinle'ye basınca ses başlama gecikmesi ve uzun eserde
 * (24 sayfaya denk sentetik eser, yardimci.uzunNota) bellek. Hedefler: soğuk açılış ≤ 2 sn, Dinle → ses ≤ 300 ms.
 * Sonuçlar test-results/performans-<proje>.json'a yazılır.
 *
 * Ses başlama: Dinle'ye basıldığı an (pointerdown) ile ilk ses kaynağının çalmaya başladığı an arası. İlk kaynak
 * zamanlanırken kalan bekleme (when - currentTime) ve çıkış gecikmesi (baseLatency + outputLatency) eklenir.
 */
const sonuc: Record<string, number> = {}

test.describe.configure({ mode: 'serial' })

test.afterAll(async ({}, info) => {
  mkdirSync('test-results', { recursive: true })
  writeFileSync(`test-results/performans-${info.project.name}.json`, JSON.stringify(sonuc, null, 2))
  console.log(`PERFORMANS ${info.project.name} ${JSON.stringify(sonuc)}`)
})

/** Ses kaynaklarının start() çağrılarını ve Dinle'ye basılma anını kaydeder. */
async function sesOlcer(page: import('@playwright/test').Page) {
  await page.addInitScript(() => {
    const w = window as unknown as { __nuBasildi?: number; __nuIlkSes?: number; __nuAyrinti?: number[] }
    document.addEventListener('pointerdown', (e) => {
      if ((e.target as HTMLElement)?.closest?.('#dinle')) { w.__nuBasildi = performance.now(); w.__nuIlkSes = undefined }
    }, true)
    const asil = AudioBufferSourceNode.prototype.start
    AudioBufferSourceNode.prototype.start = function (this: AudioBufferSourceNode, when = 0, ...r: number[]) {
      if (w.__nuBasildi !== undefined && w.__nuIlkSes === undefined) {
        const c = this.context as AudioContext & { outputLatency?: number }
        const bekleme = Math.max(0, when - c.currentTime) + (c.baseLatency ?? 0) + (c.outputLatency ?? 0)
        w.__nuIlkSes = performance.now() + bekleme * 1000
        // Ayrıntı: [dokunuştan start() çağrısına ms, zamanlama beklemesi ms, çıkış gecikmesi ms]
        w.__nuAyrinti = [performance.now() - w.__nuBasildi, Math.max(0, when - c.currentTime) * 1000, ((c.baseLatency ?? 0) + (c.outputLatency ?? 0)) * 1000].map(Math.round)
      }
      return asil.call(this, when, ...r)
    } as typeof asil
  })
}

async function dinleGecikmesi(page: import('@playwright/test').Page): Promise<number> {
  await page.getByRole('button', { name: 'Dinle', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma', { timeout: 30_000 })
  const ms = await page.waitForFunction(() => {
    const w = window as unknown as { __nuBasildi?: number; __nuIlkSes?: number }
    return w.__nuIlkSes !== undefined && w.__nuBasildi !== undefined ? w.__nuIlkSes - w.__nuBasildi : null
  }, undefined, { timeout: 30_000 })
  const toplam = Math.round((await ms.jsonValue()) as number)
  console.log('Dinle → ses ayrıntı [işlem, zamanlama, çıkış] ms:', await page.evaluate(() => (window as unknown as { __nuAyrinti?: number[] }).__nuAyrinti))
  return toplam
}

test('soğuk açılış ≤ 2 sn (ilk açılış, önbellek boş)', async ({ browser, baseURL }) => {
  // Önbelleksiz yeni bağlam: service worker ve HTTP önbelleği boş
  const ctx = await browser.newContext({ baseURL, storageState: { cookies: [], origins: [{ origin: new URL(baseURL!).origin, localStorage: [{ name: 'kvkk-onay', value: '1' }] }] } })
  const page = await ctx.newPage()
  const t0 = Date.now()
  await page.goto('./')
  await expect(page.getByRole('heading', { name: 'Nota Uyumu' })).toBeVisible()
  const kitaplikHazir = await page.evaluate(() => performance.now())
  const fcp = await page.evaluate(() => performance.getEntriesByName('first-contentful-paint')[0]?.startTime ?? -1)
  sonuc.sogukAcilisMs = Math.round(kitaplikHazir)
  sonuc.ilkBoyamaMs = Math.round(fcp)
  sonuc.sogukAcilisDisaridanMs = Date.now() - t0
  expect(sonuc.sogukAcilisMs).toBeLessThanOrEqual(2000)
  // İkinci açılış (önbellekli; service worker devrede)
  await page.reload()
  await expect(page.getByRole('heading', { name: 'Nota Uyumu' })).toBeVisible()
  sonuc.ikinciAcilisMs = Math.round(await page.evaluate(() => performance.now()))
  await ctx.close()
})

test('kısa eserde Dinle → ses ≤ 300 ms', async ({ page, browserName }) => {
  await sesOlcer(page)
  await page.goto('./')
  const t = Date.now()
  await page.locator('#paket-sec').setInputFiles({ name: 'Test Konseri.notauyumu', mimeType: 'application/octet-stream', buffer: testPaketi() })
  await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
  sonuc.paketAcmaKisaMs = Date.now() - t
  // Üç Dinle: ilki ses bağlamını ilk kez açar. Ölçüt ortanca (makine yükünden gelen tek seferlik gecikme ölçütü
  // bozmasın); ilk basış ayrıca raporlanır.
  const sureler: number[] = []
  for (let i = 0; i < 3; i++) {
    sureler.push(await dinleGecikmesi(page))
    await page.getByRole('button', { name: 'Durdur', exact: true }).click()
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  }
  sonuc.dinleSesKisaIlkMs = sureler[0]
  sonuc.dinleSesKisaMs = [...sureler].sort((a, b) => a - b)[1]
  // Linux'taki WebKit (iPhone görünümü) gerçek iPhone'un ses çıkışını temsil etmez: değer raporlanır, ölçüt Chromium'da
  if (browserName === 'chromium') expect(sonuc.dinleSesKisaMs).toBeLessThanOrEqual(300)
})

test('uzun eser (24 sayfa): paket açma, Dinle → ses ≤ 300 ms, bellek', async ({ page, browserName }) => {
  await sesOlcer(page)
  await page.goto('./')
  const paket = uzunPaket()
  sonuc.uzunPaketKB = Math.round(paket.length / 1024)
  const t = Date.now()
  await page.locator('#paket-sec').setInputFiles({ name: 'Uzun Deneme.notauyumu', mimeType: 'application/octet-stream', buffer: paket })
  await expect(page.getByRole('heading', { name: 'Uzun Deneme' })).toBeVisible({ timeout: 60_000 })
  sonuc.paketAcmaUzunMs = Date.now() - t
  await expect(page.getByText('672 ölçü')).toBeVisible()
  const sureler = [await dinleGecikmesi(page)]
  for (let i = 0; i < 2; i++) {
    await page.getByRole('button', { name: 'Durdur', exact: true }).click()
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
    sureler.push(await dinleGecikmesi(page))
  }
  sonuc.dinleSesUzunIlkMs = sureler[0]
  sonuc.dinleSesUzunMs = [...sureler].sort((a, b) => a - b)[1]
  // Çalarken 3 sn: çökme yok, ilerliyor
  await page.waitForTimeout(3000)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  if (browserName === 'chromium') {
    const cdp = await page.context().newCDPSession(page)
    await cdp.send('HeapProfiler.collectGarbage')
    await cdp.send('Performance.enable')
    const m = await cdp.send('Performance.getMetrics')
    const yigin = m.metrics.find((x) => x.name === 'JSHeapUsedSize')?.value ?? 0
    sonuc.uzunEserJsYiginiMB = Math.round(yigin / 1048576)
  }
  await page.getByRole('button', { name: 'Durdur', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  if (browserName === 'chromium') expect(sonuc.dinleSesUzunMs).toBeLessThanOrEqual(300)
})
