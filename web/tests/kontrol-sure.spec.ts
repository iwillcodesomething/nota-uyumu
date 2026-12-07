import { expect, test } from '@playwright/test'
import { soylenmisKayit, testPaketi } from './yardimci'

// v5 K9 (web ayağı): 3 dakikalık kaydın Kontrol analizi süresi (dosya seçiminden sonuç ekranına). ÖLÇÜMDÜR, zorunlu
// koşuda çalışmaz: yalnız K9_OLCUM=1 ile (ölçüm kuyruğundan, makine boşken; kural 6). Eser ve kayıt sentetik: 90 ölçülük
// tekrarsız ezgi (belirlenimci), ♩ = 0,5 sn; kayıt eserin tamamı (~3 dk). Sonuç satırı: "NU_K9 {json}".

const OLCUM = process.env.K9_OLCUM === '1'

/** 90 ölçü × 4 nota, Bas aralığı, komşu notalar farklı (belirlenimci LCG; tekrarlayan bölüm yok). */
function ezgi(): number[] {
  let d = 7, p = 50
  const r = () => { d = (Math.imul(1664525, d) + 1013904223) >>> 0; return d / 4294967296 }
  return Array.from({ length: 360 }, (_, i) => {
    if (i > 0) { let a = 0; while (a === 0) a = Math.floor(r() * 9) - 4; p = Math.min(60, Math.max(43, p + a)) }
    return p
  })
}

function uzunPaket(notalar: number[]): Buffer {
  const olculer = Array.from({ length: 90 }, (_, i) => ({ etiket: String(i + 1), bas: i * 2, son: (i + 1) * 2, vuruslar: [0, 0.5, 1, 1.5].map((b) => i * 2 + b), ceyrek: 4 }))
  return testPaketi(JSON.stringify({
    bicim: 'nota-uyumu-nota', surum: 1, baslik: 'Uzun Koral', besteci: 'Deneme', tempo: 120, kayittan: false, olculer,
    partiler: [{ id: 'p0-v1', ad: 'Bas', parti: 'Bas', notalar: notalar.map((m, i) => [m, i * 0.5, 0.5, Math.floor(i / 4) + 1, i + 1]) }],
  }))
}

test('K9 web: 3 dk kaydın Kontrol süresi', async ({ page }, info) => {
  test.skip(!OLCUM, 'ölçüm: yalnız K9_OLCUM=1 (kuyruktan)')
  test.setTimeout(15 * 60_000)
  const n = ezgi()
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'Uzun.nuk', mimeType: 'application/octet-stream', buffer: uzunPaket(n) })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await page.locator('#geri').click()
  await page.locator('#sekme-kontrol').click()
  const kayit = soylenmisKayit(n)
  const t0 = Date.now()
  await page.locator('#kontrol-dosya').setInputFiles(kayit)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', /^kontrol-(sonuc|soru)$/, { timeout: 14 * 60_000 })
  const sn = (Date.now() - t0) / 1000
  const ekran = await page.locator('body').getAttribute('data-ekran')
  const yol = await page.locator('body').getAttribute('data-kontrol')
  const ozet = ekran === 'kontrol-sonuc' ? await page.locator('#kontrol-ozet').innerText() : ''
  console.log('NU_K9 ' + JSON.stringify({ proje: info.project.name, kayitSn: Math.round((0.8 + n.length * 0.5 + 0.8) * 10) / 10, analizSn: Math.round(sn * 10) / 10, ekran, yol, ozet: ozet.replace(/\s+/g, ' ').trim() }))
})
