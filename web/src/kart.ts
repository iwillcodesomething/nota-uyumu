// "Sonucumu şefe gönder" kartı: 1080×1350 PNG. Tarayıcıda çizilir; ses kaydı karta girmez.
export interface KartBilgisi {
  eser: string
  parti: string
  aralik: string | null
  genel: number
  zor: Array<{ etiket: string; dogruluk: number }>
  egilim: string | null
  tarih: Date
  /** Değerlendirilen ölçü oranı (0..1); 1 ya da yoksa yazılmaz (GOREV-3-EK §2.1). */
  olcuOrani?: number
}

import { M, olcuAdi } from './metinler'
import { puanRengi } from './core'

// Kart her zaman aydınlık: WhatsApp'ta ve çıktıda okunaklı (tasarim/tokens.json, aydınlık tema)
const T = { zemin: '#F6F7F9', yuzey: '#FFFFFF', cizgi: '#D5DAE3', metin: '#1B2130', soluk: '#566074', vurgu: '#2A55B8', yuzey2: '#ECEFF4' }
// G7 §4.2: kural çekirdekte (PuanRengi); kart açık zeminde, sayılar büyük yazı (3:1 yeterli)
const KART_RENK: Record<string, string> = { yesil: '#1C7C54', sari: '#B58900', kirmizi: '#C0392B' }
const renk = (a: number) => KART_RENK[puanRengi(a)]

export function kartCiz(k: KartBilgisi): HTMLCanvasElement {
  const W = 1080, H = 1350
  const c = document.createElement('canvas')
  c.width = W; c.height = H
  const g = c.getContext('2d')!
  g.fillStyle = T.zemin; g.fillRect(0, 0, W, H)
  const yazi = 'Atkinson, system-ui, sans-serif'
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
  // Sol kenarda dolma kalem mavisi şerit
  g.fillStyle = T.vurgu; g.fillRect(0, 0, 18, H)
  yaz(M.kart.ust, 90, 120, `600 32px ${yazi}`, T.vurgu)
  yaz(sigdir(k.eser, `700 64px ${yazi}`, W - 180), 90, 220, `700 64px ${yazi}`, T.metin)
  yaz(sigdir([k.parti, k.aralik].filter(Boolean).join(', '), `400 40px ${yazi}`, W - 180), 90, 285, `400 40px ${yazi}`, T.soluk)
  yaz(`%${Math.round(k.genel * 100)}`, 90, 560, `700 220px ${yazi}`, renk(k.genel))
  yaz(M.kart.dogruPerdede, 96, 625, `400 40px ${yazi}`, T.soluk)
  // En zor ölçüler
  g.fillStyle = T.cizgi; g.fillRect(90, 720, W - 180, 2)
  yaz(k.zor.length ? M.kart.zorOlculer : M.kart.zorYok, 90, 800, `600 38px ${yazi}`, T.metin)
  const colW = (W - 180) / 3
  k.zor.slice(0, 3).forEach((m, i) => {
    yaz(olcuAdi(m.etiket), 90 + i * colW, 900, `700 48px ${yazi}`, T.metin)
    yaz(`%${Math.round(m.dogruluk * 100)}`, 90 + i * colW, 960, `400 40px ${yazi}`, renk(m.dogruluk))
  })
  if (k.olcuOrani != null && k.olcuOrani < 0.999) yaz(M.kart.olcuOrani(Math.round(k.olcuOrani * 100)), 90, 1090, `400 34px ${yazi}`, T.soluk)
  if (k.egilim) yaz(k.egilim, 90, 1150, `400 34px ${yazi}`, T.soluk)
  yaz(k.tarih.toLocaleString('tr-TR', { day: 'numeric', month: 'long', year: 'numeric', hour: '2-digit', minute: '2-digit' }), 90, 1210, `400 34px ${yazi}`, T.soluk)
  return c
}

/** Web Share API ile paylaşır; desteklenmiyorsa görseli indirir. Dönen değer: 'paylasildi' | 'indirildi' | 'vazgecildi'. */
export async function kartPaylas(c: HTMLCanvasElement, metin: string): Promise<'paylasildi' | 'indirildi' | 'vazgecildi'> {
  const blob: Blob = await new Promise((res, rej) => c.toBlob((b) => (b ? res(b) : rej(new Error(M.kart.cizilemedi))), 'image/png'))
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
