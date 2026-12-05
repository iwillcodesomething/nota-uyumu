import { expect, test, type Page } from '@playwright/test'
import { partiKayitliTestPaketi } from './yardimci'

// EK3 X1 (web, yalnız korist rolü): "Eseri bu cihazdan sil" önce onay ister, silindikten sonra 10 saniye "Geri al"
// sunar; geri alınan eser parti kayıtlarıyla birlikte döner. Koristin ilerlemesi (en iyi sonuçlar, son parti) silmeyle
// hiç kaybolmaz. Sekme geri alma süresi içinde kapanırsa silme tamamdır, yarım durum kalmaz.

const ESER = /Parti Kayıtlı/

async function yukle(page: Page) {
  await page.goto('./')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  await page.locator('#paket-sec').setInputFiles({ name: 'Parti.nuk', mimeType: 'application/octet-stream', buffer: partiKayitliTestPaketi() })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
}

/** IndexedDB'den eser kayıtları (id, parti kaydı sayısı) ve kv deposundaki ilerleme. */
async function depo(page: Page) {
  return page.evaluate(() => new Promise<{ eserler: Array<{ id: string; partiSesi: number }>; enIyi: Record<string, number> | undefined; sonParti: Record<string, unknown> }>((tamam, hata) => {
    const r = indexedDB.open('nota-uyumu')
    r.onerror = () => hata(r.error)
    r.onsuccess = () => {
      const tx = r.result.transaction(['eserler', 'kv'], 'readonly')
      const e = tx.objectStore('eserler').getAll()
      const kv = tx.objectStore('kv')
      const iyi = kv.get('en-iyi')
      const anahtarlar = kv.getAllKeys()
      const degerler = kv.getAll()
      tx.oncomplete = () => {
        const sonParti: Record<string, unknown> = {}
        ;(anahtarlar.result as string[]).forEach((k, i) => { if (String(k).startsWith('son-parti|')) sonParti[String(k)] = degerler.result[i] })
        tamam({ eserler: e.result.map((x: { id: string; partiSesleri?: unknown[] }) => ({ id: x.id, partiSesi: x.partiSesleri?.length ?? 0 })), enIyi: iyi.result, sonParti })
        r.result.close()
      }
    }
  }))
}

/** Koristin ilerlemesi: seçili eserde Bas için en iyi sonuç %83 ve son seçilen parti Bas. */
async function ilerlemeYaz(page: Page, eserId: string) {
  await page.evaluate((id) => new Promise<void>((tamam, hata) => {
    const r = indexedDB.open('nota-uyumu')
    r.onerror = () => hata(r.error)
    r.onsuccess = () => {
      const tx = r.result.transaction('kv', 'readwrite')
      tx.objectStore('kv').put({ [`${id}|p1-v1`]: 0.83 }, 'en-iyi')
      tx.objectStore('kv').put('p1-v1', `son-parti|${id}`)
      tx.oncomplete = () => { r.result.close(); tamam() }
    }
  }), eserId)
}

async function sil(page: Page, kabul = true) {
  page.once('dialog', (d) => { expect(d.message()).toContain('10 saniye'); void (kabul ? d.accept() : d.dismiss()) })
  await page.getByRole('button', { name: 'Eseri bu cihazdan sil' }).click()
}

test('onay verilmezse hiçbir şey silinmez', async ({ page }) => {
  await yukle(page)
  await sil(page, false)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  expect((await depo(page)).eserler).toHaveLength(1)
})

test('silinen eser Geri al ile parti kayıtları ve ilerlemesiyle döner', async ({ page }) => {
  await yukle(page)
  const id = (await depo(page)).eserler[0].id
  await ilerlemeYaz(page, id)
  await sil(page)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  await expect(page.getByRole('button', { name: ESER })).toHaveCount(0)
  expect((await depo(page)).eserler).toHaveLength(0)
  const geriAl = page.getByRole('button', { name: 'Geri al', exact: true })
  await expect(geriAl).toBeVisible()
  await geriAl.click()
  await expect(page.locator('#bildirim')).toContainText('Eser geri alındı.')
  await expect(geriAl).toHaveCount(0)
  const d = await depo(page)
  expect(d.eserler).toEqual([{ id, partiSesi: 2 }])
  expect(d.enIyi).toEqual({ [`${id}|p1-v1`]: 0.83 })
  await page.getByRole('button', { name: ESER }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await expect(page.getByRole('radio', { name: /Bas/ })).toHaveAttribute('aria-checked', 'true')
  await expect(page.locator('#pbilgi')).toContainText('%83')
})

test('10 saniye dolunca Geri al kalkar; ilerleme korunur, eser yeniden eklenince yerindedir', async ({ page }) => {
  await yukle(page)
  const id = (await depo(page)).eserler[0].id
  await ilerlemeYaz(page, id)
  await sil(page)
  const geriAl = page.getByRole('button', { name: 'Geri al', exact: true })
  await expect(geriAl).toBeVisible()
  await page.waitForTimeout(9_000)
  await expect(geriAl).toBeVisible() // süre dolmadan duruyor
  await expect(geriAl).toHaveCount(0, { timeout: 3_000 })
  const d = await depo(page)
  expect(d.eserler).toHaveLength(0)
  expect(d.enIyi).toEqual({ [`${id}|p1-v1`]: 0.83 })
  expect(d.sonParti).toEqual({ [`son-parti|${id}`]: 'p1-v1' })
  // Aynı paket yeniden eklenince sonuç ve parti yerinde
  await page.locator('#paket-sec').setInputFiles({ name: 'Parti.nuk', mimeType: 'application/octet-stream', buffer: partiKayitliTestPaketi() })
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  expect((await depo(page)).eserler.map((e) => e.id)).toEqual([id])
  await expect(page.locator('#pbilgi')).toContainText('%83')
})

test('geri alma süresinde sekme kapanırsa silme tamamdır, kitaplık tutarlı', async ({ page }) => {
  await yukle(page)
  const id = (await depo(page)).eserler[0].id
  await ilerlemeYaz(page, id)
  await sil(page)
  await expect(page.getByRole('button', { name: 'Geri al', exact: true })).toBeVisible()
  await page.reload()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
  await expect(page.getByRole('button', { name: ESER })).toHaveCount(0)
  await expect(page.getByRole('button', { name: 'Geri al', exact: true })).toHaveCount(0)
  const d = await depo(page)
  expect(d.eserler).toHaveLength(0)
  expect(d.enIyi).toEqual({ [`${id}|p1-v1`]: 0.83 })
})
