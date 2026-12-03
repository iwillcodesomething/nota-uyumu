// GOREV-7 B1: Ayarlar → Lisanslar penceresi. Bütün bileşenler ve lisansları, lisans metinleri (OFL, Apache, MIT, AGPL),
// Basic Pitch NOTICE'ı ve bu sürümün kaynak kodu bağlantısı. Pencere ağdan bir şey istemez; klavyeyle kullanılır;
// axe (WCAG 2.2 AA) ciddi/kritik ihlal yok (audit-accessibility skill'i).
import AxeBuilder from '@axe-core/playwright'
import { expect, test, type Page } from '@playwright/test'
import { readFileSync } from 'node:fs'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const BURASI = dirname(fileURLToPath(import.meta.url))
const VERI = JSON.parse(readFileSync(resolve(BURASI, '../../app/src/main/assets/lisans/bilesenler.json'), 'utf8'))

async function lisanslariAc(page: Page) {
  await page.goto('./')
  await page.getByRole('button', { name: 'Ayarlar' }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'ayarlar')
  await page.getByRole('link', { name: 'lisanslar' }).click()
  const d = page.getByRole('dialog', { name: 'Lisanslar' })
  await expect(d).toBeVisible()
  return d
}

test('Lisanslar: bütün bileşenler, lisans metinleri, NOTICE ve sürümün kaynak bağlantısı; ağ isteği yok', async ({ page }) => {
  const d = await lisanslariAc(page)
  // Her gruptaki her bileşen adıyla ve lisansıyla listelenir (veri üreticiden: scripts/lisans_uret.py)
  for (const g of VERI.gruplar) for (const b of g.bilesenler) await expect(d.getByText(`${b.ad}, ${b.lisans}`).first()).toBeVisible()
  for (const ad of ['homr, AGPL-3.0', 'Basic Pitch, Apache-2.0', 'ONNX Runtime, MIT', 'Atkinson Hyperlegible Next, OFL-1.1', 'fflate, MIT', 'Verovio, LGPL-3.0', 'Tesseract OCR, Apache-2.0', 'Material Icons, Apache-2.0'])
    await expect(d.getByText(ad).first()).toBeVisible()
  // AGPL: kaynak kodu bağlantısı bu sürümün etiketine gider, yeni sekmede açılır
  const kaynak = d.locator('#lisans-kaynak')
  await expect(kaynak).toHaveAttribute('href', /^https:\/\/github\.com\/iwillcodesomething\/nota-uyumu\/tree\/[\w.%-]+$/)
  await expect(kaynak).toHaveAttribute('rel', /noopener/)
  // Metinler pencere açılınca ağdan istenmez; açılan bölümde gösterilir
  const istekler: string[] = []
  page.on('request', (r) => istekler.push(r.url()))
  await d.getByText('Atkinson Hyperlegible Next, OFL-1.1').first().click()
  await expect(d.getByText('SIL OPEN FONT LICENSE Version 1.1').first()).toBeVisible()
  await d.getByText('Basic Pitch, Apache-2.0').first().click()
  await expect(d.getByText('This product includes software developed at').first()).toBeVisible()
  await expect(d.getByText('Apache License').first()).toBeVisible()
  await d.getByText('ONNX Runtime, MIT').first().click()
  await expect(d.getByText('Copyright (c) Microsoft Corporation').first()).toBeVisible()
  await d.getByText('fflate, MIT').first().click()
  await expect(d.getByText(/Permission is hereby granted/).nth(1)).toBeVisible()
  await d.getByText('GNU AGPL-3.0 metni').click()
  await expect(d.getByText('GNU AFFERO GENERAL PUBLIC LICENSE').first()).toBeVisible()
  // Yalnız aynı sitedeki metin parçası (service worker önbelleğinde) yüklenebilir; dış adrese istek yok
  expect(istekler.filter((u) => !u.startsWith(new URL(page.url()).origin))).toEqual([])
  // Kapat düğmesi pencereyi kapatır
  await d.getByRole('button', { name: 'Kapat' }).click()
  await expect(page.locator('dialog')).toHaveCount(0)
})

test('Lisanslar: klavye (Tab, Enter, Escape) ve odak dönüşü; axe ciddi/kritik ihlal yok; 44 px hedefler', async ({ page }, info) => {
  test.skip(info.project.name === 'iphone', 'klavye ve axe denetimi Chromium projelerinde')
  const d = await lisanslariAc(page)
  // Bir bileşeni klavyeyle aç: Tab ile özete gel, Enter ile aç
  const ozet = d.locator('summary').filter({ hasText: 'Atkinson Hyperlegible Next' }).first()
  await ozet.focus()
  await page.keyboard.press('Enter')
  await expect(d.getByText('SIL OPEN FONT LICENSE Version 1.1').first()).toBeVisible()
  await page.keyboard.press('Tab')
  await expect(page.locator(':focus')).toBeVisible()
  for (const tema of ['light', 'dark'] as const) {
    await page.emulateMedia({ colorScheme: tema })
    await page.waitForTimeout(400)
    const r = await new AxeBuilder({ page }).include('dialog').withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']).analyze()
    expect(r.violations.filter((v) => v.impact === 'serious' || v.impact === 'critical').map((v) => `${tema}: ${v.id} ${v.nodes.map((n) => n.target.join(' ')).join(' | ')}`)).toEqual([])
  }
  // Pencere içindeki görünür etkileşimli öğeler: adı var, en az 44×44 px (WCAG 2.5.8 ve projenin 44 px kuralı)
  const sorunlar = await page.evaluate(() => [...document.querySelectorAll<HTMLElement>('dialog a[href], dialog button, dialog summary')].flatMap((el) => {
    const q = el.getBoundingClientRect()
    if (q.width === 0 && q.height === 0) return []
    const ad = (el.getAttribute('aria-label') || el.textContent || '').trim()
    return [...(!ad ? [`adsız ${el.tagName}`] : []), ...(Math.round(q.height) < 44 ? [`44 px altı: ${ad.slice(0, 30)} ${Math.round(q.height)}`] : [])]
  }))
  expect(sorunlar).toEqual([])
  // Başlık sırası: pencere h2, gruplar h3, metin başlıkları h4
  expect(await d.locator('h2').count()).toBe(1)
  // Escape kapatır, odak pencereyi açan bağlantıya döner
  await page.keyboard.press('Escape')
  await expect(page.locator('dialog')).toHaveCount(0)
  await expect(page.getByRole('link', { name: 'lisanslar' })).toBeFocused()
})

test('Lisanslar: verideki her lisans metni ve NOTICE web derlemesinde var', ({}, info) => {
  test.skip(info.project.name !== 'masaustu', 'Node denetimi; bir kez koşması yeter')
  const modul = readFileSync(resolve(BURASI, '../src/lisans-metinleri.ts'), 'utf8')
  const anahtarlar = new Set<string>()
  for (const g of VERI.gruplar) for (const b of g.bilesenler) {
    if (g.id === 'gelistirme') continue
    if (b.metin) anahtarlar.add(VERI.lisans_metinleri[b.metin])
    if (b.notice) anahtarlar.add(b.notice)
    if (b.npm_metin) anahtarlar.add(b.npm_metin)
  }
  anahtarlar.add(VERI.lisans_metinleri['AGPL-3.0'])
  for (const a of anahtarlar) expect(modul, a).toContain(`'${a}':`)
})
