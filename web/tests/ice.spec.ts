// EK2 E1: bozuk ve alakasız dosya külliyatı web oynatıcıda ("Gruptan gelen eseri aç"). Her girdide: sayfada
// yakalanmamış hata yok, ileti M.ice kataloğundan (Türkçe, eylem öneren), kitaplık boş kalır (yarım veri yok), ardından
// geçerli paket açılır. Külliyat testin kendisinde üretilir (sentetik; Android/JVM karşılığı core/ice/BozukKulliyat.kt).
import { expect, test, type Page } from '@playwright/test'
import { zipSync, strToU8 } from 'fflate'
import { readFileSync } from 'node:fs'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { M } from '../src/metinler'
import { testNotasi, testPaketi } from './yardimci'

function rastgele(n: number, tohum: number): Uint8Array {
  const b = new Uint8Array(n)
  let x = tohum >>> 0 || 1
  for (let i = 0; i < n; i++) { x ^= x << 13; x >>>= 0; x ^= x >>> 17; x ^= x << 5; x >>>= 0; b[i] = x & 255 }
  return b
}
const bas = (...p: Array<Uint8Array | string | number[]>) => Buffer.concat(p.map((x) => Buffer.from(typeof x === 'string' ? strToU8(x) : x)))
const manifest = (o: { surum?: number; bicim?: string; eserler?: unknown } = {}) => JSON.stringify({
  bicim: o.bicim ?? 'nota-uyumu-koro-paketi', surum: o.surum ?? 1, baslik: 'Deneme',
  eserler: o.eserler ?? [{ id: 'e1', baslik: 'Eser', tempo: 90, sesGruplari: ['Soprano'], nota: 'eserler/1/nota.json', sesler: [], sayfalar: [] }],
})
const zip = (d: Record<string, Uint8Array | string>, level: 0 | 9 = 6 as 9) =>
  Buffer.from(zipSync(Object.fromEntries(Object.entries(d).map(([k, v]) => [k, typeof v === 'string' ? strToU8(v) : v])), { level }))
const paketle = (m: string, nota: string = testNotasi()) => zip({ 'paket.json': m, 'eserler/1/nota.json': nota })

const KULLIYAT: Array<[string, string, () => Buffer]> = [
  ['0 bayt', 'a.notauyumu', () => Buffer.alloc(0)],
  ['rastgele bayt', 'a.notauyumu', () => Buffer.from(rastgele(64 * 1024, 1))],
  ['PK ile başlayan rastgele', 'a.notauyumu', () => bas([0x50, 0x4b, 3, 4], rastgele(8192, 2))],
  ['PDF', 'nota.pdf', () => bas('%PDF-1.4\n1 0 obj<</Type/Catalog>>endobj\ntrailer<</Root 1 0 R>>\n%%EOF\n')],
  ['JPG', 'foto.jpg', () => bas([0xff, 0xd8, 0xff, 0xe0, 0, 16], 'JFIF', rastgele(2048, 3))],
  ['PNG', 'foto.png', () => bas([0x89, 0x50, 0x4e, 0x47, 13, 10, 26, 10], rastgele(1024, 4))],
  ['MP3', 'sarki.mp3', () => bas('ID3', [3, 0, 0, 0, 0, 0, 0], rastgele(4096, 5))],
  ['M4A', 'kayit.m4a', () => bas([0, 0, 0, 0x20], 'ftypM4A ', rastgele(4096, 6))],
  ['OGG', 'kayit.ogg', () => bas('OggS', rastgele(4096, 7))],
  ['APK', 'uygulama.apk', () => zip({ 'AndroidManifest.xml': rastgele(512, 8), 'classes.dex': bas('dex\n035\0', rastgele(1024, 9)) })],
  ["başka uygulamanın ZIP'i", 'arsiv.zip', () => zip({ 'okubeni.txt': 'merhaba', 'veri/tablo.csv': 'a,b\n1,2\n' })],
  ['Word belgesi', 'belge.notauyumu', () => zip({ '[Content_Types].xml': '<Types/>', 'word/document.xml': '<w:document/>' })],
  ['kesik ZIP', 'yarim.notauyumu', () => { const t = testPaketi(); return t.subarray(0, Math.floor(t.length * 0.6)) }],
  ['yol aşımlı ZIP', 'a.notauyumu', () => zip({ 'paket.json': manifest(), 'eserler/1/nota.json': testNotasi(), '../../disari.txt': 'x' })],
  ['manifestte yol aşımı', 'a.notauyumu', () => paketle(manifest({ eserler: [{ id: 'e1', nota: '../nota.json', sesler: [] }] }))],
  ['zip bombası (64 MB sıfır)', 'a.notauyumu', () => zip({ 'paket.json': manifest(), 'eserler/1/nota.json': new Uint8Array(64 * 1024 * 1024) }, 9)],
  ['çok dosyalı ZIP', 'a.notauyumu', () => zip({ 'paket.json': manifest(), 'eserler/1/nota.json': testNotasi(), ...Object.fromEntries(Array.from({ length: 5000 }, (_, i) => [`d/${i}.txt`, 'x'])) })],
  ['bozuk JSON manifest', 'a.notauyumu', () => paketle('{"bicim":"nota-uyumu-koro-paketi","surum":1,"eserler":[{"id":')],
  ['manifest yanlış yapı', 'a.notauyumu', () => paketle(manifest({ eserler: [1, 2, 3] }))],
  ['manifest çok derin', 'a.notauyumu', () => paketle('['.repeat(200000))],
  ['başka biçim manifest', 'a.notauyumu', () => paketle(manifest({ bicim: 'baska-uygulama' }))],
  ['gelecek sürüm manifesti', 'a.notauyumu', () => paketle(manifest({ surum: 99 }))],
  ['eser yok', 'a.notauyumu', () => paketle(manifest({ eserler: [] }))],
  ['nota.json bozuk', 'a.notauyumu', () => paketle(manifest(), '{"bicim":"nota-uyumu-nota","partiler":[{')],
  ['nota.json yanlış yapı', 'a.notauyumu', () => paketle(manifest(), '{"bicim":"nota-uyumu-nota","surum":1,"olculer":[1],"partiler":[{"id":"S","notalar":[["x"]]}]}')],
  ['nota.json çok derin', 'a.notauyumu', () => paketle(manifest(), '{"a":'.repeat(100000))],
  ['ikinci eseri bozuk paket', 'a.notauyumu', () => zip({
    'paket.json': manifest({ eserler: [{ id: 'e1', baslik: 'Bir', nota: 'eserler/1/nota.json', sesler: [] }, { id: 'e2', baslik: 'İki', nota: 'eserler/2/nota.json', sesler: [] }] }),
    'eserler/1/nota.json': testNotasi(), 'eserler/2/nota.json': '{bozuk',
  })],
  ['HTML', 'sayfa.notauyumu', () => bas('<html><body>merhaba</body></html>')],
  ['JSON metni', 'a.notauyumu', () => bas(manifest())],
]

/** Kataloğun bütün iletileri (her kod; yanlış tür her tür adıyla). */
function katalog(): Set<string> {
  const k = new Set<string>(Object.values(M.ice.kodlar))
  for (const t of [...Object.keys(M.ice.turler), 'BILINMIYOR', 'BOS']) k.add(M.ice.yanlisTur(t))
  return k
}

async function eserSayisi(page: Page): Promise<number> {
  return page.evaluate(() => new Promise<number>((coz) => {
    const r = indexedDB.open('nota-uyumu')
    r.onsuccess = () => {
      const db = r.result
      if (!db.objectStoreNames.contains('eserler')) { coz(0); return }
      const q = db.transaction('eserler', 'readonly').objectStore('eserler').count()
      q.onsuccess = () => { coz(q.result); db.close() }
      q.onerror = () => coz(-1)
    }
    r.onerror = () => coz(-1)
  }))
}

test('M-E1.4: çekirdeğin her ret kodunun web metni var; Türkçe ve eylem öneren', ({}, info) => {
  test.skip(info.project.name !== 'masaustu', 'Node denetimi')
  const kaynak = readFileSync(resolve(dirname(fileURLToPath(import.meta.url)), '../../core/src/commonMain/kotlin/com/notauyumu/core/ice/IceHata.kt'), 'utf8')
  const govde = kaynak.slice(kaynak.indexOf('enum class IceHataKodu'), kaynak.indexOf('enum class DosyaTuru'))
  const kodlar = [...govde.matchAll(/^\s{4}([A-Z_]+),/gm)].map((m) => m[1])
  expect(kodlar.length).toBeGreaterThan(10)
  const eylem = /(seç|dene|iste|kullan|güncelle|ver|aktar|sil|bak|ekle|aç|yenile|gönderebilirsin)\.$/
  for (const k of kodlar) {
    const m = k === 'YANLIS_TUR' ? M.ice.yanlisTur('PDF') : M.ice.kodlar[k]
    expect(m, k).toBeTruthy()
    expect(eylem.test(m), `${k}: ${m}`).toBe(true)
  }
  for (const t of [...Object.keys(M.ice.turler), 'BILINMIYOR']) expect(eylem.test(M.ice.yanlisTur(t)), t).toBe(true)
  expect(M.ice.yanlisTur('PDF')).toBe("Bu bir Koro Paketi değil, bir PDF dosyası. Notayı eklemek için Android uygulamasındaki Eser hazırla'yı kullan.")
})

test.describe('EK2 E1: bozuk girdi külliyatı', () => {
  test.beforeEach(({}, info) => { test.skip(info.project.name !== 'masaustu', 'külliyat bir tarayıcıda yeterli; mobil projeler aynı kodu koşar') })

  test('her bozuk girdi katalogdaki iletiyle reddedilir; sayfa ayakta, kitaplık boş', async ({ page }) => {
    test.setTimeout(240_000)
    const hatalar: string[] = []
    page.on('pageerror', (e) => hatalar.push(e.message))
    await page.goto('./')
    const K = katalog()
    const sonuc: string[] = []
    for (const [ad, dosyaAdi, uret] of KULLIYAT) {
      await page.evaluate(() => { const b = document.getElementById('bildirim')!; b.textContent = ''; b.classList.remove('goster') })
      await page.locator('#paket-sec').setInputFiles({ name: dosyaAdi, mimeType: '', buffer: uret() })
      await expect(page.locator('#bildirim.goster'), ad).not.toBeEmpty({ timeout: 20_000 })
      // İleti metni (Ayrıntılar bölümü hariç)
      const ileti = await page.evaluate(() => document.getElementById('bildirim')!.firstChild?.textContent ?? '')
      const ayrinti = await page.locator('#bildirim details pre').textContent().catch(() => null)
      sonuc.push(`${ad}: ${ileti} [${ayrinti?.split('\n')[0] ?? '-'}]`)
      expect(K.has(ileti), `${ad}: katalog dışı ileti: ${ileti}`).toBe(true)
      await expect(page.locator('body')).toHaveAttribute('data-ekran', 'kitaplik')
      expect(await eserSayisi(page), `${ad}: yarım veri`).toBe(0)
    }
    console.log(sonuc.join('\n'))
    expect(hatalar).toEqual([])
    // Ayakta: geçerli paket açılır
    await page.locator('#paket-sec').setInputFiles({ name: 'Test Konseri.notauyumu', mimeType: '', buffer: testPaketi() })
    await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
  })

  test('1 GB dosya okunmadan reddedilir', async ({ page }) => {
    await page.goto('./')
    // 1 GB'lık veri üretilmez: boyutu 1 GB görünen dosya seçiciye verilir; uygulama boyutu okumadan önce denetler
    await page.locator('#paket-sec').waitFor({ state: 'attached' })
    await page.evaluate(() => {
      const f = new File([new Uint8Array(16)], 'bos-1gb.notauyumu')
      Object.defineProperty(f, 'size', { value: 1024 * 1024 * 1024 })
      Object.defineProperty(f, 'arrayBuffer', { value: () => { throw new Error('okunmamalıydı') } })
      const g = document.querySelector<HTMLInputElement>('#paket-sec')!
      Object.defineProperty(g, 'files', { configurable: true, get: () => [f] })
      g.dispatchEvent(new Event('change'))
    })
    await expect(page.locator('#bildirim.goster')).toContainText(M.ice.kodlar.COK_BUYUK)
    expect(await eserSayisi(page)).toBe(0)
  })

  test('ret iletisinde teknik ayrıntı yalnız Ayrıntılar altında', async ({ page }) => {
    await page.goto('./')
    await page.locator('#paket-sec').setInputFiles({ name: 'a.notauyumu', mimeType: '', buffer: paketle(manifest({ surum: 99 })) })
    await expect(page.locator('#bildirim.goster')).toContainText(M.ice.kodlar.SURUM_YENI)
    const ileti = await page.evaluate(() => document.getElementById('bildirim')!.firstChild?.textContent ?? '')
    expect(ileti).toBe(M.ice.kodlar.SURUM_YENI)
    await page.locator('#bildirim summary').click()
    await expect(page.locator('#bildirim details pre')).toContainText('SURUM_YENI')
  })
})
