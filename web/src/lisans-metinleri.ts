// Lisans ve NOTICE metinleri (GOREV-7 B1). Ayrı parça olarak derlenir; Lisanslar penceresi açılınca yüklenir.
// Anahtarlar app/src/main/assets/lisans/bilesenler.json'daki "metin", "notice" ve "npm_metin" değerleridir
// (üretici: scripts/lisans_uret.py). Yeni bir npm üretim paketi eklenirse metni buraya da eklenir; test denetler.
import agpl from '../../app/src/main/assets/lisans/AGPL-3.0.txt?raw'
import apache from '../../app/src/main/assets/lisans/Apache-2.0.txt?raw'
import mitOnnx from '../../app/src/main/assets/lisans/MIT-onnxruntime.txt?raw'
import mitSwiftF0 from '../../app/src/main/assets/lisans/MIT-swiftf0.txt?raw'
import mitEfficientAT from '../../app/src/main/assets/lisans/MIT-efficientat.txt?raw'
import bsdSpeexdsp from '../../app/src/main/assets/lisans/BSD-3-speexdsp.txt?raw'
import ofl from '../../app/src/main/assets/lisans/OFL-atkinson.txt?raw'
import basicPitchNotice from '../../app/src/main/assets/basic-pitch/NOTICE.txt?raw'
import fflate from '../node_modules/fflate/LICENSE?raw'

export const METINLER: Record<string, string> = {
  'lisans/AGPL-3.0.txt': agpl,
  'lisans/Apache-2.0.txt': apache,
  'lisans/MIT-onnxruntime.txt': mitOnnx,
  'lisans/MIT-swiftf0.txt': mitSwiftF0,
  'lisans/MIT-efficientat.txt': mitEfficientAT,
  'lisans/BSD-3-speexdsp.txt': bsdSpeexdsp,
  'lisans/OFL-atkinson.txt': ofl,
  'basic-pitch/NOTICE.txt': basicPitchNotice,
  'fflate/LICENSE': fflate,
}
