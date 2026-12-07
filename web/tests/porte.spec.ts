import { expect, test, type Page } from '@playwright/test'
import { sahteMikrofon, soyle, testPaketi, uzunPaket } from './yardimci'

// Görev 7 §5.1 (K-083): porte görünümü (OSMD). Porte varsayılan; imleç ilerler; çalışılan parti vurgulu, öbürleri soluk
// ya da gizli; nota başı rengi canlı veriden; rulo ikinci görünüm, seçim hatırlanır. Hız ölçümü: scripts/porte_olcum.mjs.

async function kv(page: Page, anahtar: string): Promise<unknown> {
  return page.evaluate((k) => new Promise((tamam) => {
    const r = indexedDB.open('nota-uyumu')
    r.onsuccess = () => { const q = r.result.transaction('kv').objectStore('kv').get(k); q.onsuccess = () => { r.result.close(); tamam(q.result) } }
  }), anahtar)
}

async function eserAc(page: Page, paket = testPaketi(), parti = /Bas/) {
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'Test.nuk', mimeType: 'application/octet-stream', buffer: paket })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await page.getByRole('radio', { name: parti }).click()
  await page.evaluate(() => { const r = document.querySelector<HTMLInputElement>('#gecikme')!; r.value = '0'; r.dispatchEvent(new Event('change')) })
}

const imlecKonumu = (page: Page) => page.locator('.porte-imlec').evaluate((el) => {
  const m = /translate\(([-\d.]+)px, *([-\d.]+)px\)/.exec((el as HTMLElement).style.transform)
  return { x: m ? Number(m[1]) : NaN, y: m ? Number(m[2]) : NaN, olcu: Number((el as HTMLElement).dataset.olcu ?? 0), gorunur: (el as HTMLElement).style.display !== 'none' }
})

test('porte varsayılan: çizilir, imleç ölçü ve vuruşla ilerler, parti vurgulu', async ({ page }, info) => {
  await sahteMikrofon(page, 0)
  await eserAc(page)
  await soyle(page)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  const porte = page.locator('#porte')
  await expect(porte).toBeVisible()
  await expect(page.locator('#serit')).toBeHidden()
  await expect(page.getByRole('button', { name: 'Porte', exact: true })).toHaveAttribute('aria-pressed', 'true')
  await expect(porte).toHaveAttribute('data-porte-hazir', '1', { timeout: 15_000 })
  await expect(porte.locator('svg').first()).toBeVisible()
  const ms = await page.evaluate(() => window.__nuPorte?.olcum.ilkCizimMs ?? null)
  expect(ms).not.toBeNull()
  info.annotations.push({ type: 'ilk çizim (ms)', description: String(Math.round(ms!)) })
  // 4 ölçü, iki parti: tek dilim; Soprano (öbür parti) soluk örtülü, Bas vurgu bandında
  await expect(porte.locator('.porte-dilim')).toHaveCount(1)
  expect(await porte.locator('.porte-soluk').count()).toBeGreaterThan(0)
  expect(await porte.locator('.porte-bant').count()).toBeGreaterThan(0)
  // İmleç: ölçü 1'den ilerler; x ölçü içinde artar, sonra ölçü numarası artar
  await expect.poll(async () => (await imlecKonumu(page)).gorunur, { timeout: 10_000 }).toBe(true)
  // Geri sayımda imleç ölçü 1'in başında bekler; söyleme başlayınca ileri gider (geri gitmez)
  const a = await imlecKonumu(page)
  await expect.poll(async () => { const b = await imlecKonumu(page); return b.olcu > a.olcu || (b.olcu === a.olcu && b.x > a.x + 2) }, { timeout: 10_000 }).toBe(true)
  await expect.poll(async () => (await imlecKonumu(page)).olcu, { timeout: 10_000 }).toBeGreaterThanOrEqual(3)
  // Söylenen notaların başı canlı renkli (puanlamanın verdiği renk; sahte mikrofon notaları tam söyler → yeşil)
  await expect.poll(() => page.evaluate(() => [...document.querySelectorAll<SVGElement>('#porte svg path')].some((p) => p.style.fill === 'var(--dogru)')), { timeout: 10_000 }).toBe(true)
})

test('öbür partileri gizle: porte yeniden çizilir, tercih kalır', async ({ page }) => {
  await sahteMikrofon(page, 0)
  await eserAc(page)
  await soyle(page)
  const porte = page.locator('#porte')
  await expect(porte).toHaveAttribute('data-porte-hazir', '1', { timeout: 15_000 })
  const portelerOnce = await porte.locator('svg .vf-stave').count()
  await page.getByLabel('Öbür partileri gizle').check()
  await expect.poll(() => kv(page, 'porte-digerleri')).toBe('gizli')
  await expect(porte.locator('.porte-dilim[data-durum="cizildi"]')).toHaveCount(1, { timeout: 10_000 })
  await expect(porte.locator('.porte-soluk')).toHaveCount(0)
  const portelerSonra = await porte.locator('svg .vf-stave').count()
  expect(portelerSonra).toBeLessThan(portelerOnce)
  // Yeniden açınca işaretli gelir
  await page.locator('#geri').click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await soyle(page)
  await expect(page.getByLabel('Öbür partileri gizle')).toBeChecked()
})

test('piyano rulosu ikinci görünüm; seçim hatırlanır', async ({ page }) => {
  await sahteMikrofon(page, 0)
  await eserAc(page)
  await soyle(page)
  await expect(page.locator('#porte')).toBeVisible()
  await page.getByRole('button', { name: 'Piyano rulosu', exact: true }).click()
  await expect(page.locator('#serit')).toBeVisible()
  await expect(page.locator('#porte')).toBeHidden()
  await expect(page.getByLabel('Öbür partileri gizle')).toBeHidden()
  await expect.poll(() => kv(page, 'calisma-gorunum')).toBe('rulo')
  await page.locator('#geri').click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await soyle(page)
  await expect(page.getByRole('button', { name: 'Piyano rulosu', exact: true })).toHaveAttribute('aria-pressed', 'true')
  await expect(page.locator('#serit')).toBeVisible()
  await expect(page.locator('#porte')).toBeHidden()
  // Porteye dönüş
  await page.getByRole('button', { name: 'Porte', exact: true }).click()
  await expect(page.locator('#porte')).toHaveAttribute('data-porte-hazir', '1', { timeout: 15_000 })
  await expect.poll(() => kv(page, 'calisma-gorunum')).toBe('porte')
})

test('672 ölçülük eser dilimlerle çizilir: ilk dilim hazır, uzaktakiler çizilmez', async ({ page }, info) => {
  test.setTimeout(120_000)
  await sahteMikrofon(page, 0)
  await eserAc(page, uzunPaket())
  await page.getByRole('button', { name: 'Dinle', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  const porte = page.locator('#porte')
  await expect(porte).toHaveAttribute('data-porte-hazir', '1', { timeout: 30_000 })
  await expect(porte.locator('.porte-dilim')).toHaveCount(84)
  const cizili = await porte.locator('.porte-dilim[data-durum="cizildi"]').count()
  expect(cizili).toBeGreaterThanOrEqual(1)
  expect(cizili).toBeLessThanOrEqual(8)
  const ms = await page.evaluate(() => window.__nuPorte?.olcum.ilkCizimMs ?? null)
  info.annotations.push({ type: 'ilk çizim, 672 ölçü (ms)', description: String(Math.round(ms ?? -1)) })
  // Aşağı kaydırınca yeni dilim çizilir (elle kaydırma imleç izlemeyi birkaç saniye bırakır)
  await porte.dispatchEvent('wheel')
  await porte.evaluate((el) => { el.scrollTop = el.scrollHeight / 2 })
  await expect.poll(async () => porte.locator('.porte-dilim[data-durum="cizildi"]').evaluateAll((d) => d.map((x) => Number((x as HTMLElement).dataset.dilim)).some((i) => i > 20)), { timeout: 20_000 }).toBe(true)
})
