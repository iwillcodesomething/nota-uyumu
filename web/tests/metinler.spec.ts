// Metin denetimi (docs/UYUM-GOREVI.md §3 "Metin", docs/TASARIM.md §3): bütün arayüz metinleri src/metinler.ts'te,
// hiçbiri yasak kalıpları içermez. Tarayıcı açmaz; Node'da koşar (yalnız "masaustu" projesinde).
import { expect, test } from '@playwright/test'
import { readFileSync, readdirSync } from 'node:fs'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { M, olcuAraligi, yuzdeAyrilma, yuzdeIyelik, yuzdeIyelikBulunma } from '../src/metinler'

const BURASI = dirname(fileURLToPath(import.meta.url))

test.beforeEach(({}, info) => { test.skip(info.project.name !== 'masaustu', 'Node denetimi; bir kez koşması yeter') })

/** Metin modülündeki bütün metinler; işlevler örnek değerlerle çağrılır. */
function hepsi(): Array<{ yol: string; metin: string }> {
  const out: Array<{ yol: string; metin: string }> = []
  const ornek = (n: number) => [0, 1, 3, 6, 9, 10, 40, 50, 60, 85, 100][n % 11]
  const gez = (v: unknown, yol: string) => {
    if (typeof v === 'string') out.push({ yol, metin: v })
    else if (typeof v === 'function' && yol.endsWith('.nedenOzet')) {
      // Görev 7 Ek 1 §1.4: girdisi (neden anahtarı, sayı) listesi; dört anahtarın hepsi denenir
      const n: Array<[string, number]> = [['kisa', 1], ['belirsiz', 3], ['hizalama', 6], ['arkaplan', 10]]
      gez((v as (a: unknown) => unknown)(n), `${yol}(hepsi)`)
      gez((v as (a: unknown) => unknown)(n.slice(0, 1)), `${yol}(tek)`)
    } else if (typeof v === 'function') {
      for (let i = 0; i < 3; i++) {
        const args = Array.from({ length: v.length }, (_, k) => ornek(i + k))
        gez((v as (...a: unknown[]) => unknown)(...args), `${yol}(${i})`)
      }
    } else if (Array.isArray(v)) v.forEach((x, i) => gez(x, `${yol}[${i}]`))
    else if (v && typeof v === 'object') for (const [k, x] of Object.entries(v)) gez(x, `${yol}.${k}`)
  }
  gez(M, 'M')
  return out
}

const KURALLAR: Array<[string, RegExp]> = [
  ['ünlem', /!/],
  ['orta nokta ayırıcı', /\s·\s|·/],
  ['nota simgesi', /[♩♪♫]/],
  ['uzun tire bağlacı', /—|\s–\s|\s--\s/],
  ['"başarıyla"', /başarıyla/i],
  ['abartılı övgü', /\b(harika|mükemmel|muhteşem|süper|bravo|tebrik)/i],
  ['karne dili', /\b(çok iyi|gelişiyor|zayıf|başarısız|çalışalım|aferin)\b/i],
  ['biz dili', /(^|[\s(])(biz|bizim|bize|hadi|haydi)([\s,.)]|$)|[a-zçğıöşü]{2,}(alım|elim)\b/i],
  ['simge ¢', /¢/],
  ['kıvrık tırnak', /[“”]/],
  ['etiket + iki nokta ikilemesi ("Gizlilik: ...")', /^(Gizlilik|Not|Uyarı|İpucu|Bilgi):/],
]
// Büyük harfli etiket: 3+ harflik tamamı büyük kelime (kısaltmalar hariç)
const KISALTMALAR = new Set(['GNU', 'AGPL', 'MB', 'PDF', 'WAV', 'MIDI', 'ZIP', 'APK', 'XML'])

test('arayüz metinleri TASARIM.md §3 kurallarına uyar', () => {
  const ihlaller: string[] = []
  for (const { yol, metin } of hepsi()) {
    for (const [ad, re] of KURALLAR) if (re.test(metin)) ihlaller.push(`${yol}: ${ad}: ${metin}`)
    for (const k of metin.match(/\b[A-ZÇĞİÖŞÜ]{3,}\b/g) ?? []) if (!KISALTMALAR.has(k)) ihlaller.push(`${yol}: büyük harfli kelime ${k}: ${metin}`)
  }
  expect(ihlaller).toEqual([])
})

test('arayüz metni yalnız src/metinler.ts içinde (başka kaynak dosyasında Türkçe metin yok)', () => {
  const kok = resolve(BURASI, '../src')
  const dosyalar = readdirSync(kok).filter((f) => /\.(ts|js)$/.test(f) && f !== 'metinler.ts')
  const bulunan: string[] = []
  for (const f of [...dosyalar.map((d) => resolve(kok, d)), resolve(BURASI, '../vite.config.ts'), resolve(BURASI, '../index.html')]) {
    readFileSync(f, 'utf8').split('\n').forEach((satir, i) => {
      // Yorumları at (satır ve blok yorumu, HTML yorumu)
      const kod = satir.replace(/\/\/.*$/, '').replace(/^\s*\*.*$/, '').replace(/\/\*.*?\*\//g, '').replace(/<!--.*?-->/g, '')
      // Tırnak içindeki parçalar; ${...} ifadeleri metin sayılmaz
      for (const m of kod.matchAll(/(['"`])((?:\\.|(?!\1).)*)\1/g)) {
        const ic = m[2].replace(/\$\{[^}]*\}/g, ' ')
        // HTML içinde etiketler arası görünür metin ya da düz Türkçe/çok kelimeli cümle
        const gorunur = ic.replace(/<[^>]*>/g, ' ')
        if (/[çğıöşüÇĞİÖŞÜ]/.test(gorunur) || /\b[A-ZÇĞİÖŞÜ][a-zçğıöşü]+ [a-zçğıöşü]{2,}/.test(gorunur)) {
          bulunan.push(`${f.split('/web/')[1]}:${i + 1}: ${m[0].slice(0, 80)}`)
        }
      }
    })
  }
  expect(bulunan).toEqual([])
})

test('Türkçe ekler sayıya göre doğru (yüzde kırkı, yüzde altısı, yüzde ellisinden)', () => {
  expect([0, 3, 6, 9, 10, 40, 45, 50, 60, 85, 90, 100].map(yuzdeIyelik))
    .toEqual(["%0'ı", "%3'ü", "%6'sı", "%9'u", "%10'u", "%40'ı", "%45'i", "%50'si", "%60'ı", "%85'i", "%90'ı", "%100'ü"])
  expect([40, 6, 3, 100].map(yuzdeIyelikBulunma)).toEqual(["%40'ında", "%6'sında", "%3'ünde", "%100'ünde"])
  expect([3, 6, 40, 50, 60, 100, 85].map(yuzdeAyrilma)).toEqual(["%3'ten", "%6'dan", "%40'tan", "%50'den", "%60'tan", "%100'den", "%85'ten"])
  expect(olcuAraligi('3', '3')).toBe('3. ölçü')
  expect(olcuAraligi('3', '6')).toBe('3–6. ölçüler')
})
