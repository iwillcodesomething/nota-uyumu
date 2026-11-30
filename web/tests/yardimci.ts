import { zipSync, strToU8 } from 'fflate'
import type { Page } from '@playwright/test'

/**
 * Test eseri: 4/4, ♩=120, 4 ölçü, iki parti. Bas: Do3 Re3 Mi3 Fa3 (ölçü başına bir birlik), Soprano: üstte akor.
 * Biçim: docs/PAKET-BICIMI.md (nota.json sürüm 1).
 */
export function testNotasi(): string {
  const olculer = [0, 1, 2, 3].map((i) => ({ etiket: String(i + 1), bas: i * 2, son: (i + 1) * 2, vuruslar: [0, 0.5, 1, 1.5].map((b) => i * 2 + b), ceyrek: 4 }))
  const bas = [48, 50, 52, 53].map((m, i) => [m, i * 2, 2, i + 1, i + 1])
  const sop = [72, 74, 76, 77].map((m, i) => [m, i * 2, 2, i + 1, i + 11, i === 0 ? 'Ey' : undefined].filter((x) => x !== undefined))
  return JSON.stringify({
    bicim: 'nota-uyumu-nota', surum: 1, baslik: 'Test Korali', besteci: 'Deneme', tempo: 120, kayittan: false,
    olculer,
    partiler: [
      { id: 'p0-v1', ad: 'Soprano', parti: 'Soprano', notalar: sop },
      { id: 'p1-v1', ad: 'Bas', parti: 'Bas', notalar: bas },
    ],
  })
}

export function testPaketi(nota = testNotasi()): Buffer {
  const manifest = {
    bicim: 'nota-uyumu-koro-paketi', surum: 1, uygulama: 'test', olusturma: '2026-11-30T00:00:00Z', baslik: 'Test Konseri',
    eserler: [{ id: 'test-korali', baslik: 'Test Korali', besteci: 'Deneme', tempo: 120, sesGruplari: ['Soprano', 'Bas'], nota: 'eserler/1/nota.json', musicxml: null, sesler: [], sayfalar: [] }],
  }
  return Buffer.from(zipSync({ 'paket.json': strToU8(JSON.stringify(manifest)), 'eserler/1/nota.json': strToU8(nota) }))
}

/**
 * Sahte mikrofon: getUserMedia, uygulamanın kendi ses bağlamında bir osilatör akışı döndürür. Oturum başlayınca
 * uygulama __nuTestBasladi kancasını çağırır; osilatör partinin notalarını tam zamanında (+ kaydırma yarım ses) çalar.
 */
export async function sahteMikrofon(page: Page, kaydirma = 0) {
  await page.addInitScript((k) => {
    const w = window as unknown as Record<string, any>
    w.__nuKaydirma = k
    navigator.mediaDevices.getUserMedia = async () => {
      const c: AudioContext = w.__nuSesBaglami
      const osc = c.createOscillator()
      const g = c.createGain(); g.gain.value = 0
      const dest = c.createMediaStreamDestination()
      osc.connect(g); g.connect(dest); osc.start()
      w.__nuSahte = { osc, g }
      return dest.stream
    }
    w.__nuTestBasladi = (b: { t0: number; kayma: number; notalar: number[]; dinle: boolean }) => {
      w.__nuTestBilgi = b
      if (b.dinle || !w.__nuSahte) return
      const { osc, g } = w.__nuSahte
      for (let i = 0; i < b.notalar.length; i += 4) {
        const st = b.notalar[i], du = b.notalar[i + 1], m = b.notalar[i + 2] + w.__nuKaydirma
        const t = b.t0 + (st - b.kayma)
        osc.frequency.setValueAtTime(440 * Math.pow(2, (m - 69) / 12), t)
        g.gain.setValueAtTime(0.3, t + 0.01)
        g.gain.setValueAtTime(0, t + du - 0.03)
      }
    }
  }, kaydirma)
}
