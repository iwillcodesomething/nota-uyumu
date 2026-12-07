// Görev 7 §5.1 (K-083): çalışma ekranının porte görünümü. Çizim OpenSheetMusicDisplay 3.0.0 (BSD-3-Clause) ile,
// sürücü Android ile ortak (app/src/main/assets/porte/surucu.js). Dosyalar derlemeye varlık olarak girer, service worker
// önbelleğe alır: ağ çağrısı yok (R-1). Kütüphane eser ekranı açılınca önceden yüklenir (çalışma ekranı beklemez).
import osmdUrl from '../../app/src/main/assets/porte/opensheetmusicdisplay.min.js?url'
import surucuUrl from '../../app/src/main/assets/porte/surucu.js?url'
import * as db from './db'

/** Sürücünün (surucu.js) web'in kullandığı yüzü. */
export interface Porte {
  zaman(t: number): void
  renk(i: number, renk: string | null): void
  digerleri(mod: 'soluk' | 'gizli'): void
  yik(): void
  olcum: { ilkCizimMs: number | null; cizimler: Array<{ dilim: number; ms: number }> }
}

interface PorteSinifi {
  new (kap: HTMLElement, ayar: unknown, s: {
    xml: (i: number) => string
    zoom?: number
    renkler?: { metin?: string; vurgu?: string; bant?: string; zemin?: string }
    digerleri?: 'soluk' | 'gizli'
    baslangicOlcu?: number
    onIlkCizim?: (ms: number) => void
    onHata?: (e: unknown) => void
  }): Porte
}

declare global {
  interface Window { NotaPorte?: PorteSinifi; opensheetmusicdisplay?: unknown; __nuPorte?: Porte }
}

export type Gorunum = 'porte' | 'rulo'
const GORUNUM = 'calisma-gorunum'
const DIGERLERI = 'porte-digerleri'

/** Seçilen görünüm (porte varsayılan, Görev 7 §5.1); bu tarayıcıda hatırlanır. */
export const gorunumOku = async (): Promise<Gorunum> => (await db.oku<Gorunum>(GORUNUM, 'porte')) === 'rulo' ? 'rulo' : 'porte'
export const gorunumYaz = (g: Gorunum) => db.yaz(GORUNUM, g)
export const digerleriOku = async (): Promise<'soluk' | 'gizli'> => (await db.oku<string>(DIGERLERI, 'soluk')) === 'gizli' ? 'gizli' : 'soluk'
export const digerleriYaz = (m: 'soluk' | 'gizli') => db.yaz(DIGERLERI, m)

function betik(src: string): Promise<void> {
  return new Promise((tamam, hata) => {
    const s = document.createElement('script')
    s.src = src
    s.async = false
    s.onload = () => tamam()
    s.onerror = () => hata(new Error(src))
    document.head.append(s)
  })
}

let yukleme: Promise<PorteSinifi> | null = null
/** Kütüphaneyi (bir kez) yükler. Eser ekranında boşta çağrılır; çalışma ekranı aynı sözü bekler. */
export function porteYukle(): Promise<PorteSinifi> {
  if (!yukleme) {
    yukleme = (async () => {
      if (!window.opensheetmusicdisplay) await betik(osmdUrl)
      if (!window.NotaPorte) await betik(surucuUrl)
      if (!window.NotaPorte) throw new Error('NotaPorte')
      return window.NotaPorte
    })()
    yukleme.catch(() => { yukleme = null })
  }
  return yukleme
}

/** Ekran açılmadan önce, tarayıcı boşken yükle (hata sessiz; çalışma ekranı yeniden dener, olmazsa ruloya döner). */
export function porteOnYukle() {
  const is = () => { porteYukle().catch(() => { /* çalışma ekranında yeniden denenir */ }) }
  const w = window as unknown as { requestIdleCallback?: (f: () => void, o?: { timeout: number }) => void }
  if (w.requestIdleCallback) w.requestIdleCallback(is, { timeout: 1500 }); else setTimeout(is, 200)
}

/** Porte ölçü dilimi boyu (çekirdek PorteDilimi.VARSAYILAN_BOY ile aynı; ölçüm docs/olcumler/v42-porte-olcum.md). */
export const DILIM_BOYU = 8
