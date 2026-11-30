// "Sonucumu şefe gönder" kartı: 1080×1350 PNG. Tarayıcıda çizilir; ses kaydı karta girmez.
export interface KartBilgisi {
  eser: string
  parti: string
  aralik: string | null
  genel: number
  zor: Array<{ etiket: string; dogruluk: number }>
  egilim: string | null
  tarih: Date
}

const renk = (a: number) => (a >= 0.8 ? '#4fc3a1' : a >= 0.55 ? '#f2b544' : '#ef6f6c')

export function kartCiz(k: KartBilgisi): HTMLCanvasElement {
  const W = 1080, H = 1350
  const c = document.createElement('canvas')
  c.width = W; c.height = H
  const g = c.getContext('2d')!
  g.fillStyle = '#12141a'; g.fillRect(0, 0, W, H)
  const serif = 'Georgia, "Times New Roman", serif'
  const sans = '-apple-system, system-ui, "Segoe UI", Roboto, sans-serif'
  const yaz = (s: string, x: number, y: number, font: string, color: string, align: CanvasTextAlign = 'left') => {
    g.font = font; g.fillStyle = color; g.textAlign = align; g.fillText(s, x, y)
  }
  const sigdir = (s: string, font: string, max: number) => {
    g.font = font
    if (g.measureText(s).width <= max) return s
    let n = s.length
    while (n > 1 && g.measureText(s.slice(0, n) + '…').width > max) n--
    return s.slice(0, n) + '…'
  }
  yaz('NOTA UYUMU', 80, 130, `bold 34px ${sans}`, '#f2b544')
  yaz(sigdir(k.eser, `bold 66px ${serif}`, W - 160), 80, 240, `bold 66px ${serif}`, '#f1eee7')
  yaz(sigdir([k.parti, k.aralik].filter(Boolean).join('  ·  '), `40px ${sans}`, W - 160), 80, 305, `40px ${sans}`, '#9ca1ae')

  const cx = W / 2, cy = 620, r = 210
  g.lineCap = 'round'; g.lineWidth = 34
  g.strokeStyle = '#323745'; g.beginPath(); g.arc(cx, cy, r, 0, Math.PI * 2); g.stroke()
  g.strokeStyle = renk(k.genel); g.beginPath(); g.arc(cx, cy, r, -Math.PI / 2, -Math.PI / 2 + Math.PI * 2 * Math.min(1, Math.max(0, k.genel))); g.stroke()
  yaz(`%${Math.round(k.genel * 100)}`, cx, cy + 50, `bold 150px ${serif}`, '#f1eee7', 'center')
  yaz('doğru perdede', cx, cy + 110, `36px ${sans}`, '#9ca1ae', 'center')

  const top = 920
  g.fillStyle = '#1b1e26'
  g.beginPath(); g.roundRect(80, top, W - 160, 250, 36); g.fill()
  yaz('EN ZOR ÖLÇÜLER', 120, top + 70, `bold 30px ${sans}`, '#9ca1ae')
  if (k.zor.length === 0) yaz('Zorlanılan ölçü yok', 120, top + 160, `48px ${sans}`, '#f1eee7')
  const colW = (W - 240) / 3
  k.zor.slice(0, 3).forEach((m, i) => {
    yaz(`Ölçü ${m.etiket}`, 120 + i * colW, top + 150, `bold 46px ${sans}`, '#f1eee7')
    yaz(`%${Math.round(m.dogruluk * 100)}`, 120 + i * colW, top + 210, `40px ${sans}`, renk(m.dogruluk))
  })
  if (k.egilim) yaz(k.egilim, 80, 1240, `34px ${sans}`, '#9ca1ae')
  yaz(k.tarih.toLocaleString('tr-TR', { day: 'numeric', month: 'long', year: 'numeric', hour: '2-digit', minute: '2-digit' }), 80, 1290, `34px ${sans}`, '#9ca1ae')
  return c
}

/** Web Share API ile paylaşır; desteklenmiyorsa görseli indirir. Dönen değer: 'paylasildi' | 'indirildi' | 'vazgecildi'. */
export async function kartPaylas(c: HTMLCanvasElement, metin: string): Promise<'paylasildi' | 'indirildi' | 'vazgecildi'> {
  const blob: Blob = await new Promise((res, rej) => c.toBlob((b) => (b ? res(b) : rej(new Error('Kart çizilemedi'))), 'image/png'))
  const dosya = new File([blob], 'nota-uyumu-sonuc.png', { type: 'image/png' })
  const nav = navigator as Navigator & { canShare?: (d: ShareData) => boolean }
  if (nav.share && nav.canShare?.({ files: [dosya] })) {
    try { await nav.share({ files: [dosya], text: metin }); return 'paylasildi' } catch (e) {
      if ((e as DOMException)?.name === 'AbortError') return 'vazgecildi'
    }
  }
  const a = document.createElement('a')
  a.href = URL.createObjectURL(blob); a.download = 'nota-uyumu-sonuc.png'
  document.body.appendChild(a); a.click(); a.remove()
  setTimeout(() => URL.revokeObjectURL(a.href), 5000)
  return 'indirildi'
}
