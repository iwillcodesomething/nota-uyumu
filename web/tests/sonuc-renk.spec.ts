import { expect, test } from '@playwright/test'
import { sahteMikrofon, soyle, testPaketi } from './yardimci'

// G7 §4.2: sonuç ekranındaki genel puan ve ölçü kutuları yeşil/sarı/kırmızı kuralına bağlı (çekirdek PuanRengi,
// Android ile aynı; docs/PUANLAMA.md "Renk kuralı"): %85 ve üstü yeşil, %50–84 sarı, altı kırmızı.
const beklenen = (yuzde: number) => (yuzde >= 85 ? 'yesil' : yuzde >= 50 ? 'sari' : 'kirmizi')

for (const [ad, kaydirma] of [['biraz tiz (+40 cent)', 0.4], ['yanlış (+300 cent)', 3]] as const) {
  test(`renk kuralı ekrandaki sayıyla tutarlı: ${ad}`, async ({ page }) => {
    await sahteMikrofon(page, kaydirma)
    await page.goto('./')
    await page.locator('#paket-sec').setInputFiles({ name: 'Test.nuk', mimeType: 'application/octet-stream', buffer: testPaketi() })
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'eser')
    await page.getByRole('radio', { name: /Bas/ }).click()
    await page.evaluate(() => { const r = document.querySelector<HTMLInputElement>('#gecikme')!; r.value = '0'; r.dispatchEvent(new Event('change')) })
    await soyle(page)
    await expect(page.locator('body')).toHaveAttribute('data-ekran', 'sonuc', { timeout: 40_000 })
    const genel = page.locator('#yuzde')
    const yuzde = Number((await genel.innerText()).replace(/\D/g, ''))
    await expect(genel).toHaveAttribute('data-renk', beklenen(yuzde))
    const karolar = page.locator('.olcu .karo')
    const n = await karolar.count()
    expect(n).toBeGreaterThan(0)
    for (let i = 0; i < n; i++) {
      const k = karolar.nth(i)
      await expect(k).toHaveAttribute('data-renk', beklenen(Number(await k.innerText())))
    }
    // Göstergedeki çubuk tasarım belgesindeki rengi alır (sarı: kahverengi #9A5F06 değil)
    const renkler = await page.evaluate(() => {
      const css = getComputedStyle(document.documentElement)
      const el = document.querySelector('#yuzde')!
      const cubuk = getComputedStyle(el, '::after').backgroundColor
      const tok = (ad: string) => { const d = document.createElement('div'); d.style.color = css.getPropertyValue(ad); document.body.append(d); const c = getComputedStyle(d).color; d.remove(); return c }
      return { cubuk, yesil: tok('--dogru'), sari: tok('--sari'), kirmizi: tok('--uzak') }
    })
    const r = beklenen(yuzde)
    expect(renkler.cubuk).toBe(r === 'yesil' ? renkler.yesil : r === 'sari' ? renkler.sari : renkler.kirmizi)
    expect(renkler.cubuk).not.toBe('rgb(154, 95, 6)')
  })
}
