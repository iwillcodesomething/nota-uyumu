// Erişilebilirlik denetimi (WCAG 2.2 AA; audit-accessibility skill'inin otomatik adımları): her ekranda axe-core,
// başlık sırası, dil, etiketsiz denetim, 24 px altı dokunma hedefi, Tab sırası ve odak görünürlüğü.
// Kullanım: npm run build && (npm run preview &) && RENK=dark|light node tests/erisilebilirlik.mjs > sonuc.json
import { chromium } from 'playwright'
import { readFileSync } from 'node:fs'
import { createRequire } from 'node:module'
const axe = readFileSync(createRequire(import.meta.url).resolve('axe-core/axe.min.js'), 'utf8')
const b = await chromium.launch({ ...(process.env.PW_CHROMIUM ? { executablePath: process.env.PW_CHROMIUM } : {}), args: ['--autoplay-policy=no-user-gesture-required'] })
const c = await b.newContext({ viewport: { width: 390, height: 844 }, locale: 'tr-TR', colorScheme: process.env.RENK ?? 'light' })
const p = await c.newPage()
// KVKK onayı önceden verilmiş sayılır (src/onay.ts); onay penceresi tests/onay.spec.ts'te sınanır
await p.addInitScript(() => { try { localStorage.setItem('kvkk-onay', '1') } catch {} })
await p.addInitScript(() => {
  const w = window
  navigator.mediaDevices.getUserMedia = async () => {
    const ctx = w.__nuSesBaglami; const osc = ctx.createOscillator(); const g = ctx.createGain(); g.gain.value = 0
    const d = ctx.createMediaStreamDestination(); osc.connect(g); g.connect(d); osc.start(); return d.stream
  }
})

async function denetle(ekran) {
  await p.addScriptTag({ content: axe })
  const r = await p.evaluate(async () => {
    const s = await window.axe.run(document, { runOnly: { type: 'tag', values: ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa', 'best-practice'] } })
    const hedefler = [...document.querySelectorAll('a[href],button,input,select,textarea,summary,[role=button],[tabindex]')]
      .filter(el => el.tabIndex >= 0 && el.type !== 'hidden' && el.type !== 'file')
      .map(el => { const q = el.getBoundingClientRect(); return { el: el.tagName.toLowerCase() + (el.id ? '#' + el.id : ''), ad: (el.getAttribute('aria-label') || el.innerText || '').trim().slice(0, 30), w: Math.round(q.width), h: Math.round(q.height), satirIci: getComputedStyle(el).display === 'inline' } })
    return {
      ihlaller: s.violations.map(v => ({ kural: v.id, etki: v.impact, etiketler: v.tags.filter(t => t.startsWith('wcag')), adet: v.nodes.length, ornek: v.nodes.slice(0, 3).map(n => n.target.join(' ')) })),
      gecen: s.passes.length, belirsiz: s.incomplete.map(v => v.id),
      basliklar: [...document.querySelectorAll('h1,h2,h3,h4')].map(h => h.tagName + ' ' + h.textContent.trim().slice(0, 40)),
      dil: document.documentElement.lang,
      etiketsiz: [...document.querySelectorAll('input,select,textarea')].filter(el => el.type !== 'file' && !el.labels?.length && !el.getAttribute('aria-label') && !el.getAttribute('aria-labelledby')).map(el => el.id || el.name),
      kucukHedef: hedefler.filter(t => t.w > 0 && (t.w < 24 || t.h < 24) && !t.satirIci),
      hedefSayisi: hedefler.length,
    }
  })
  // Tab sırası: her odakta görünür odak halkası ve sabit alt çubuğun altında kalmama (2.4.7, 2.4.11)
  const sekme = []
  await p.evaluate(() => document.activeElement?.blur())
  for (let i = 0; i < 30; i++) {
    await p.keyboard.press('Tab')
    const o = await p.evaluate(() => {
      const el = document.activeElement; if (!el || el === document.body) return null
      const q = el.getBoundingClientRect(); const st = getComputedStyle(el)
      const pts = [[q.left + q.width / 2, q.top + q.height / 2], [q.left + 2, q.top + 2], [q.right - 2, q.bottom - 2]]
      const ortulu = pts.filter(([x, y]) => { const h = document.elementFromPoint(x, y); return h && h !== el && !el.contains(h) }).length
      return { el: el.tagName.toLowerCase() + (el.id ? '#' + el.id : ''), ad: (el.getAttribute('aria-label') || el.innerText || '').trim().slice(0, 24), halka: st.outlineStyle !== 'none' && parseFloat(st.outlineWidth) >= 2, ortulu }
    })
    if (!o) break
    if (sekme.length && sekme[0].el === o.el && sekme[0].ad === o.ad) break
    sekme.push(o)
  }
  return { ekran, ...r, sekme }
}

const sonuc = []
await p.goto('http://localhost:4173/'); await p.waitForLoadState('networkidle')
sonuc.push(await denetle('kitaplik-bos'))
await p.locator('#paket-sec').setInputFiles({ name: 'ornek.nuk', mimeType: 'application/octet-stream', buffer: readFileSync('public/ornek.nuk') })
await p.waitForSelector('body[data-ekran=eser]'); await p.waitForTimeout(300)
sonuc.push(await denetle('eser'))
await p.locator('#geri').click(); await p.waitForTimeout(200)
sonuc.push(await denetle('kitaplik'))
await p.locator('.eser').first().click(); await p.waitForSelector('body[data-ekran=eser]')
await p.evaluate(() => { const r = document.querySelector('#gecikme'); r.value = '0'; r.dispatchEvent(new Event('change')) })
await p.locator('#soyle').click()
await p.waitForTimeout(6000)
sonuc.push(await denetle('calisma'))
await p.waitForSelector('body[data-ekran=sonuc]', { timeout: 90000 })
await p.waitForTimeout(400)
sonuc.push(await denetle('sonuc'))
await b.close()
console.log(JSON.stringify(sonuc, null, 1))
