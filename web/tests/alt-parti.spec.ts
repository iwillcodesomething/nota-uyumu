// EK3 X3 (web): alt partiler. Sürüm 2 paket (Tenor 1 / Tenor 2) açılır, parti seçicide iki alt parti ayrı görünür;
// kayıtlı partisi bölünmüş partiye düşen korist bir kez seçime yönlendirilir; çalışma seçilen alt partinin notalarıyla
// puanlanır. Android karşılığı: app/src/test/.../AltPartiAndroidTest.kt. Nota testin kendisinin (telifli eser yok).
import { expect, test, type Page } from '@playwright/test'
import { strToU8, zipSync } from 'fflate'
import { sahteMikrofon, soyle, testNotasi, testPaketi } from './yardimci'

const T1 = [64, 65, 67, 69]
const T2 = [60, 62, 64, 65]

/**
 * Soprano + Tenor 1/2 (akorlardan bölünmüş). [ayni]: iki alt parti aynı notaları söyler (ortak yol). [kayittan]: notada
 * olmayan bölünme, Tenor 2'nin notaları kayıttan çıkarılıp kabul edilmiş (X3 (c), yol "kayit").
 */
function altPartiliNota(ayni = false, kayittan = false): string {
  const n = JSON.parse(testNotasi())
  const hat = (midi: number[], ilk: number) => midi.map((m, i) => [m, i * 2, 2, i + 1, ilk + i])
  const yol = kayittan ? 'kayit' : ayni ? 'ortak' : 'akor'
  n.surum = 2
  n.partiler = [
    n.partiler[0],
    { id: 'p1-v1-a1', ad: 'Tenor 1', parti: 'Tenor', notalar: hat(T1, 21), altParti: { grup: 'p1-v1', no: 1, yol, eskiId: 'p1-v1', eskiAd: 'Tenor' } },
    { id: 'p1-v1-a2', ad: 'Tenor 2', parti: 'Tenor', notalar: hat(ayni ? T1 : T2, 31), altParti: { grup: 'p1-v1', no: 2, yol, eskiId: 'p1-v1', eskiAd: 'Tenor' } },
  ]
  return JSON.stringify(n)
}

function surum2Paketi(nota: string): Buffer {
  const manifest = {
    bicim: 'nota-uyumu-koro-paketi', surum: 2, uygulama: 'test', olusturma: '2026-12-03T00:00:00Z', baslik: 'Divisi Konseri',
    eserler: [{ id: 'divisi', baslik: 'Test Korali', besteci: 'Deneme', tempo: 120, sesGruplari: ['Soprano', 'Tenor 1', 'Tenor 2'], nota: 'eserler/1/nota.json', musicxml: null, sesler: [], sayfalar: [] }],
  }
  return Buffer.from(zipSync({ 'paket.json': strToU8(JSON.stringify(manifest)), 'eserler/1/nota.json': strToU8(nota) }))
}

const partili = (kod: string) => ({ cookies: [], origins: [{ origin: 'http://localhost:' + (process.env.PW_PORT ?? '4173'), localStorage: [{ name: 'kvkk-onay', value: '1' }, { name: 'nu-parti', value: kod }] }] })

async function ac(page: Page, paket: Buffer) {
  await page.goto('./')
  await expect(page.getByRole('heading', { name: 'Nota Uyumu' })).toBeVisible()
  await page.locator('#paket-sec').setInputFiles({ name: 'Divisi.notauyumu', mimeType: '', buffer: paket })
  await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
}

const ls = (page: Page, k: string) => page.evaluate((a) => localStorage.getItem(a), k)

test.describe('korist partisi T2', () => {
  test.use({ storageState: partili('T2') })

  test('sürüm 2 paket açılır; bir kez Tenor 1 / Tenor 2 sorulur, seçim kayıtlı parti olur', async ({ page }) => {
    await ac(page, surum2Paketi(altPartiliNota()))
    const soru = page.getByRole('dialog', { name: 'Tenor ikiye bölünmüş' })
    await expect(soru).toBeVisible()
    await expect(soru).toContainText('Tenor 1 ve Tenor 2 ayrı notalar söylüyor')
    // Kayıtlı parti T2 → Tenor 2 açıldı; seçici iki alt partiyi ayrı gösterir
    await expect(soru.getByRole('button', { name: 'Tenor 2', exact: true })).toHaveAttribute('aria-pressed', 'true')
    await soru.getByRole('button', { name: 'Tenor 1', exact: true }).click()
    await expect(soru).toBeHidden()
    await expect(page.getByRole('radio', { name: 'Tenor 1' })).toHaveAttribute('aria-checked', 'true')
    await expect(page.getByRole('radio', { name: 'Tenor 2' })).toHaveAttribute('aria-checked', 'false')
    await expect(page.getByRole('radio', { name: 'Soprano' })).toBeVisible()
    expect(await ls(page, 'nu-parti')).toBe('T1')
    await expect.poll(() => ls(page, 'nu-alt-parti-onay')).toBe('1') // dialog 'close' olayı gizlenmeden sonra gelir
    // Yeniden açılışta sorulmaz; kayıtlı parti T1 → Tenor 1
    await page.reload()
    await page.getByRole('button', { name: /Test Korali/ }).click()
    await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
    await expect(page.getByRole('radio', { name: 'Tenor 1' })).toHaveAttribute('aria-checked', 'true')
    await expect(page.getByRole('dialog', { name: 'Tenor ikiye bölünmüş' })).toHaveCount(0)
  })

  test('Kapat da bir kez sayılır; parti değişmez', async ({ page }) => {
    await ac(page, surum2Paketi(altPartiliNota()))
    const soru = page.getByRole('dialog', { name: 'Tenor ikiye bölünmüş' })
    await soru.getByRole('button', { name: 'Kapat', exact: true }).click()
    await expect(soru).toBeHidden()
    await expect(page.getByRole('radio', { name: 'Tenor 2' })).toHaveAttribute('aria-checked', 'true')
    expect(await ls(page, 'nu-parti')).toBe('T2')
    await expect.poll(() => ls(page, 'nu-alt-parti-onay')).toBe('1') // dialog 'close' olayı gizlenmeden sonra gelir
  })

  test('alt partiler aynı notalardaysa sorulmaz', async ({ page }) => {
    await ac(page, surum2Paketi(altPartiliNota(true)))
    await expect(page.getByRole('radio', { name: 'Tenor 2' })).toHaveAttribute('aria-checked', 'true')
    await expect(page.getByRole('dialog', { name: 'Tenor ikiye bölünmüş' })).toHaveCount(0)
  })

  test('kayıttan çıkarılmış alt partiler (X3 (c)) açılır; farklı oldukları için bir kez sorulur', async ({ page }) => {
    await ac(page, surum2Paketi(altPartiliNota(false, true)))
    const soru = page.getByRole('dialog', { name: 'Tenor ikiye bölünmüş' })
    await expect(soru).toBeVisible()
    await expect(soru.getByRole('button', { name: 'Tenor 2', exact: true })).toHaveAttribute('aria-pressed', 'true')
    await soru.getByRole('button', { name: 'Kapat', exact: true }).click()
    await expect(page.getByRole('radio', { name: 'Tenor 1' })).toBeVisible()
    await expect(page.getByRole('radio', { name: 'Tenor 2' })).toHaveAttribute('aria-checked', 'true')
  })

  test('eski (sürüm 1) paket bozulmadan açılır, soru yok', async ({ page }) => {
    // Sürüm 1, altParti alanı yok; Tenor tek parti (T2 → en yakın "Tenor")
    const eski = JSON.parse(testNotasi())
    eski.partiler[1] = { ...eski.partiler[1], ad: 'Tenor', parti: 'Tenor' }
    await ac(page, testPaketi(JSON.stringify(eski)))
    await expect(page.getByRole('radio', { name: 'Soprano' })).toBeVisible()
    await expect(page.getByRole('radio', { name: 'Tenor' })).toHaveAttribute('aria-checked', 'true')
    await expect(page.locator('dialog[open]')).toHaveCount(0)
  })
})

test.describe('korist partisi T1', () => {
  test.use({ storageState: partili('T1') })

  test('çalışma seçilen alt partinin notalarıyla puanlanır', async ({ page }) => {
    await sahteMikrofon(page, 0)
    await ac(page, surum2Paketi(altPartiliNota()))
    const soru = page.getByRole('dialog', { name: 'Tenor ikiye bölünmüş' })
    await soru.getByRole('button', { name: 'Tenor 1', exact: true }).click()
    await page.evaluate(() => {
      const r = document.querySelector<HTMLInputElement>('#gecikme')!
      r.value = '0'; r.dispatchEvent(new Event('change'))
    })
    await soyle(page)
    await expect.poll(() => page.evaluate(() => (window as unknown as { __nuTestBilgi?: { notalar: number[] } }).__nuTestBilgi?.notalar ?? null), { timeout: 20_000 }).not.toBeNull()
    const notalar = await page.evaluate(() => (window as unknown as { __nuTestBilgi: { notalar: number[] } }).__nuTestBilgi.notalar)
    expect(notalar.filter((_, i) => i % 4 === 2)).toEqual(T1)
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 30_000 })
    expect(Number((await page.locator('#yuzde').innerText()).replace(/\D/g, ''))).toBeGreaterThanOrEqual(80)
  })
})
