// Güvenlik (audit-security): paket, koristin dışarıdan aldığı tek girdi. İçindeki adlar sayfaya kod olarak değil,
// metin olarak yazılmalı (XSS). Bozuk paket oynatıcıyı kilitlememeli.
import { expect, test } from '@playwright/test'
import { strToU8, zipSync } from 'fflate'
import { testNotasi } from './yardimci'

const ZARARLI = '<img src=x onerror="window.__xss=1">'

function zararliPaket(): Buffer {
  const nota = JSON.parse(testNotasi())
  nota.baslik = 'Korali ' + ZARARLI
  nota.besteci = ZARARLI
  nota.partiler[0].ad = 'Soprano ' + ZARARLI
  const manifest = {
    bicim: 'nota-uyumu-koro-paketi', surum: 1, uygulama: 'test', olusturma: '2026-12-01T00:00:00Z', baslik: 'Konser ' + ZARARLI,
    eserler: [{ id: 'x', baslik: 'Korali ' + ZARARLI, besteci: ZARARLI, tempo: 120, sesGruplari: ['Soprano ' + ZARARLI, 'Bas'], nota: 'eserler/1/nota.json', musicxml: null, sesler: [], sayfalar: [] }],
  }
  return Buffer.from(zipSync({ 'paket.json': strToU8(JSON.stringify(manifest)), 'eserler/1/nota.json': strToU8(JSON.stringify(nota)) }))
}

test('paketteki adlar sayfaya kod olarak yazılmaz (XSS)', async ({ page }) => {
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'Z.notauyumu', mimeType: '', buffer: zararliPaket() })
  await expect(page.getByText(ZARARLI).first()).toBeVisible()
  // Eser sayfasına gir: parti adları da metin olarak görünür
  await page.getByText('Korali', { exact: false }).first().click()
  await page.waitForTimeout(300)
  expect(await page.evaluate(() => (window as unknown as { __xss?: number }).__xss)).toBeUndefined()
  expect(await page.locator('img[src="x"]').count()).toBe(0)
})

test('bozuk paket oynatıcıyı kilitlemez, anlaşılır hata verir', async ({ page }) => {
  await page.goto('./')
  // ZIP imzasıyla başlayan ama bozuk veri
  const bozuk = Buffer.concat([Buffer.from([0x50, 0x4b, 0x03, 0x04]), Buffer.alloc(2000, 0xff)])
  await page.locator('#paket-sec').setInputFiles({ name: 'B.notauyumu', mimeType: '', buffer: bozuk })
  await expect(page.locator('#bildirim.goster')).not.toBeEmpty({ timeout: 5000 })
  // Sayfa yanıt vermeye devam eder
  expect(await page.evaluate(() => 1 + 1)).toBe(2)
})
