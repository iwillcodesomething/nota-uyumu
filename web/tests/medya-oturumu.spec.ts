import { expect, test, type Page } from '@playwright/test'
import { sahteMikrofon, soyle, testPaketi } from './yardimci'

// EK2 E4 (web): Dinle'de kilit ekranı/bildirim denetimleri Media Session API ile kaydedilir; Söyle'de kaydedilmez.
// Tarayıcının setActionHandler'ı sarılır; kaydedilen işleyiciler window.__nuMedya içinde toplanır.

async function medyaIzle(page: Page) {
  await page.addInitScript(() => {
    const w = window as unknown as Record<string, any>
    w.__nuMedya = {}
    // Linux'taki Playwright WebKit'inde Media Session yok (iOS Safari'de var): uygulamanın kayıt davranışını orada da
    // sınamak için yalnız API'nin yüzeyi taklit edilir; işleyiciler aşağıda yine uygulamanın kaydettiği işlevlerdir.
    if (!navigator.mediaSession) {
      const sahte = { metadata: null as unknown, playbackState: 'none', setActionHandler: (_a: string, _f: unknown) => {}, setPositionState: () => {} }
      Object.defineProperty(navigator, 'mediaSession', { configurable: true, get: () => sahte })
      if (typeof w.MediaMetadata === 'undefined') w.MediaMetadata = class { title: string; constructor(o: { title: string }) { this.title = o.title; Object.assign(this, o) } }
    }
    // WebKit'te platform nesnesinin örneğine atama kalıcı olmuyor (yardimci.ts'deki getUserMedia notu gibi): gerçek
    // Media Session varsa işleyici prototipte sarılır, taklitte nesnenin kendisinde
    const sar = (hedef: Record<string, any>) => {
      const asil = hedef.setActionHandler as (this: unknown, ad: string, f: unknown) => void
      Object.defineProperty(hedef, 'setActionHandler', { configurable: true, writable: true, value: function (this: unknown, ad: string, f: unknown) {
        if (f) w.__nuMedya[ad] = f; else delete w.__nuMedya[ad]
        try { asil.call(this, ad, f) } catch { /* bu tarayıcıda desteklenmiyor */ }
      } })
    }
    sar(typeof w.MediaSession === 'function' ? w.MediaSession.prototype : (navigator.mediaSession as unknown as Record<string, any>))
  })
}

const kayitli = (page: Page) => page.evaluate(() => Object.keys((window as unknown as Record<string, any>).__nuMedya).sort())
const tetikle = (page: Page, ad: string) => page.evaluate((a) => (window as unknown as Record<string, any>).__nuMedya[a]({ action: a }), ad)
const durum = (page: Page) => page.evaluate(() => navigator.mediaSession?.playbackState)

async function paketAc(page: Page) {
  await page.goto('./')
  await page.locator('#paket-sec').setInputFiles({ name: 'Test Konseri.nuk', mimeType: 'application/octet-stream', buffer: testPaketi() })
  await expect(page.getByRole('heading', { name: 'Test Korali' })).toBeVisible()
}

test('Dinle kilit ekranı denetimlerini kaydeder, durdurunca kaldırır (EK2 E4)', async ({ page }) => {
  await medyaIzle(page)
  await paketAc(page)
  await page.getByRole('button', { name: 'Dinle', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  await expect.poll(() => kayitli(page)).toEqual(expect.arrayContaining(['play', 'pause', 'previoustrack', 'nexttrack', 'stop']))
  expect(await page.evaluate(() => navigator.mediaSession.metadata?.title)).toBe('Test Korali')
  expect(await durum(page)).toBe('playing')

  await tetikle(page, 'pause')
  expect(await durum(page)).toBe('paused')
  await tetikle(page, 'play')
  expect(await durum(page)).toBe('playing')
  // Bir ölçü ileri: çalma sürer, denetimler yerinde kalır
  await tetikle(page, 'nexttrack')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  await expect.poll(() => kayitli(page)).toEqual(expect.arrayContaining(['play', 'pause', 'nexttrack']))

  await page.getByRole('button', { name: 'Durdur', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
  await expect.poll(() => kayitli(page)).toEqual([])
})

// Kilit ekranından hızlı duraklat-oynat: suspend()'in statechange olayı resume() bitmeden işlenirse ses bağlamı bir an
// 'suspended' görünür. Bu kesinti (arama) sayılıp Dinle bitmemeli. Yarışı makine hızından bağımsız üretmek için
// resume() yapay olarak geciktirilir (yavaş telefon gibi); PR #16'daki iPhone düşüşünün kök nedeni buydu.
test("Hızlı duraklat-oynat Dinle'yi bitirmez (EK2 E4)", async ({ page }) => {
  await medyaIzle(page)
  await page.addInitScript(() => {
    const w = window as unknown as Record<string, any>
    const AC = (w.AudioContext ?? w.webkitAudioContext) as { prototype: Record<string, any> }
    const asil = AC.prototype.resume as (this: unknown) => Promise<void>
    Object.defineProperty(AC.prototype, 'resume', { configurable: true, writable: true, value: function (this: unknown) {
      const gecikme = w.__nuResumeGecikme as number | undefined
      return gecikme ? new Promise((r) => setTimeout(r, gecikme)).then(() => asil.call(this)) : asil.call(this)
    } })
  })
  await paketAc(page)
  await page.getByRole('button', { name: 'Dinle', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  await expect.poll(() => kayitli(page)).toEqual(expect.arrayContaining(['play', 'pause']))

  await page.evaluate(() => {
    const w = window as unknown as Record<string, any>
    w.__nuResumeGecikme = 400
    w.__nuMedya.pause({ action: 'pause' })
    w.__nuMedya.play({ action: 'play' })
  })
  // resume() sürerken ve bittikten sonra oturum yerinde kalır
  await page.waitForTimeout(800)
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  expect(await durum(page)).toBe('playing')
  expect(await kayitli(page)).toEqual(expect.arrayContaining(['play', 'pause', 'stop']))
  await expect.poll(() => page.evaluate(() => (window as unknown as { __nuSesBaglami?: AudioContext }).__nuSesBaglami?.state)).toBe('running')

  await page.getByRole('button', { name: 'Durdur', exact: true }).click()
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
})

test('Söyle kilit ekranı denetimi kaydetmez (EK2 E4)', async ({ page }) => {
  await medyaIzle(page)
  await sahteMikrofon(page, 0)
  await paketAc(page)
  await soyle(page, 'esliksiz')
  await expect(page.locator('body')).toHaveAttribute('data-ekran', 'calisma')
  await page.waitForTimeout(500)
  expect(await kayitli(page)).toEqual([])
  // Kısa eser kendiliğinden biter; sonuç ekranında da denetim yoktur
  await expect(page.locator('body')).not.toHaveAttribute('data-ekran', 'calisma', { timeout: 60_000 })
  expect(await kayitli(page)).toEqual([])
})
