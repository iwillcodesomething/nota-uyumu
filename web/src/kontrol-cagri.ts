// K-076: Kontrol çekirdek çağrısı (worker ve ana iş parçacığı ortak). Çalınan kayıt yoksa eski kapı (`kontrolEt`) aynen
// çağrılır (sonuç bit bit aynı); varsa `kontrolEtReferansla`. DOM'a dokunmaz (worker'da da yüklenir).
import type { KontrolIstegi } from './kontrol'

type Ilerleme = (adim: string, oran: number) => void
type Eski = (notaJson: string, eserId: string, parti: string, kaynak: string, ses: Float32Array, ornekleme: number, baslangic: number, ilerle: Ilerleme) => string
type Refli = (notaJson: string, eserId: string, parti: string, kaynak: string, ses: Float32Array, ornekleme: number, baslangic: number,
  calinan: Float32Array, calinanOrnekleme: number, notaZamaninda: boolean, ilerle: Ilerleme) => string

export function kontrolCagir(d: KontrolIstegi, ilerle: Ilerleme, eski: Eski, refli: Refli): string {
  return d.calinan
    ? refli(d.notaJson, d.eserId, d.parti, d.kaynak, d.ses, d.ornekleme, d.baslangicOlcusu, d.calinan, d.calinanOrnekleme ?? 0, !!d.calinanNotaZamaninda, ilerle)
    : eski(d.notaJson, d.eserId, d.parti, d.kaynak, d.ses, d.ornekleme, d.baslangicOlcusu, ilerle)
}
