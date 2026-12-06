# v4.2 §5.1: porte çizici karşılaştırması (OSMD / Verovio)

Görev 7 §5.1 seçimi lisans, boyut ve hız ölçümüyle `KARARLAR.md`'ye yazılacak. Bu belge karar önerisinin dayanağı;
KARAR'ı Ekrem yazar. Ölçüm betiği `scripts/porte_karsilastir.mjs` (kuyruk #108, `performans`, 5 tekrar, makine boşken);
çıktı `docs/olcumler/v42-porte-karsilastirma.json`.

## 1. Adaylar

| | OpenSheetMusicDisplay (OSMD) | Verovio (WASM) | Verovio (NDK, yerel) |
|---|---|---|---|
| Sürüm | 3.0.0 (21.11.2026) | 6.4.1 (03.11.2026) | 6.4.1 (kaynaktan derleme) |
| Lisans | BSD-3-Clause; içindeki VexFlow MIT, JSZip MIT/GPLv3 çift | LGPL-3.0-only | LGPL-3.0-only |
| AGPL-3.0 uygulamayla uyum | Uyumlu (izin verici) | Uyumlu; LGPL yükümlülüğü: kütüphanenin değiştirilebilir/yeniden bağlanabilir olması ve kaynağın sunulması (ayrı dosya olarak dağıtınca sağlanır) | Uyumlu; `.so` ayrı paylaşımlı kütüphane olarak kalmalı |
| Girdi | MusicXML (bizde `MusicXmlWriter` var) | MusicXML, MEI | aynı |
| Web | Doğrudan JS | WASM modülü (base64 gömülü tek dosya) | yok |
| Android | Çevrimdışı WebView (`WebViewAssetLoader`, ağ yok) | Çevrimdışı WebView + WASM | JNI; Compose `Canvas`'a SVG çizimi ayrıca gerekir |

## 2. Boyut (ölçüldü, `npm` paketlerinin dağıtım dosyaları)

| Dosya | Ham | gzip -9 | brotli |
|---|---|---|---|
| OSMD `opensheetmusicdisplay.min.js` | 1 495 913 B (1,43 MB) | 385 763 B | 309 139 B |
| Verovio `verovio-module.mjs` (WASM gömülü) | 7 400 749 B (7,06 MB) | 2 367 206 B | 1 820 504 B |

APK'da varlıklar zip'le sıkıştırılır: OSMD ≈ +0,4 MB, Verovio WASM ≈ +2,4 MB. Verovio NDK: ölçülmedi (arm64 `.so`
tahmini birkaç MB + yazı tipi verisi; CI'da CMake derlemesi gerekir). EK1 §3 APK boyut hedefi (≤ 60 MB) baskısı altında
fark önemli.

## 3. Hız (ÖN ölçüm, makine meşgulken: yük ortalaması 9; kesin sayı kuyruk #108)

Girdi: Isınma Korali (8 ölçü, 4 parti, telifsiz) ve 84 kez tekrarıyla 672 ölçülük eser. Chromium headless, 412 px
genişlik. "ilk": 672 ölçülük eserin okunup görünür kısmının (OSMD ilk 16 ölçü, Verovio ilk sayfa) çizilmesi.
Birim ms, tek tekrar.

| | yükleme | 8 ölçü çizimi | 672 ölçü, görünür kısım | 672 ölçü, tamamı | JS yığını |
|---|---|---|---|---|---|
| OSMD, masaüstü | 105 | 161 | 1 095 | 2 288 | 14,3 MB |
| Verovio, masaüstü | 518 | 299 | 1 990 | 2 207 | 31,6 MB |
| OSMD, CPU 4× yavaş (telefon benzetimi) | 489 | 567 | 3 070 | 5 850 | 14,3 MB |
| Verovio, CPU 4× yavaş | 1 223 | 961 | 6 184 | 9 628 | 31,6 MB |

Gözlem: 672 ölçülük eseri bütün olarak kütüphaneye vermek iki adayda da "ilk çizim ≤ 1 sn" hedefini tutmuyor (ikisi de
bütün eseri okuyup yerleştiriyor). Kısa parça (8 ölçü) çizimi OSMD'de 4× yavaşlatmada bile 567 ms. Bu yüzden önerilen
düzen, eseri çekirdekte ölçü dilimlerine bölmek (`MusicXmlWriter` ile 16 ölçülük parçalar) ve yalnız görünen ile bir
sonraki dilimi çizmek; kaydırma ilerledikçe sonraki dilim arka planda hazırlanır. Bu düzenin süresi kuyrukta ayrıca
ölçülecek (iddia değil).

## 4. Ortak davranışın karşılanması (belge incelemesi, ölçüm değil)

| Gereksinim | OSMD | Verovio |
|---|---|---|
| Partinin portesi vurgulu, diğerleri soluk/gizli | `Instrument.Visible`, renk seçenekleri | `select` / CSS ile SVG öğeleri |
| Ölçü ve vuruşa göre imleç | Yerleşik `cursor` (zaman damgalı) | `getElementsAtTime` + kendi imleci |
| Canlı nota başı rengi | Grafik notanın SVG öğesine erişim (`getSVGGElement`) | SVG `id` ile |
| Sözler | Var | Var |
| Tekrar / D.S. | İmleç yazılı sırayla gider; açılım çekirdekteki `Form` eşlemesiyle (çalınan zaman → yazılı ölçü) | Aynı yol |

## 5. KARAR önerisi (Ekrem yazar)

**Öneri:** Porte görünümü için **OpenSheetMusicDisplay (BSD-3-Clause)**; web'de doğrudan, Android'de çevrimdışı WebView
içinde (varlıklar APK'da, `WebViewAssetLoader`, ağ izni yok, R-1). Verovio WASM ve NDK seçenekleri reddedilir.

Gerekçe: (1) lisans en serbest olanı, AGPL ile çatışma ve LGPL yeniden bağlama yükümlülüğü yok; (2) boyut 5 kat küçük
(gzip 0,39 MB / 2,37 MB), APK hedefi için önemli; (3) ön ölçümde kısa parçada çizim 1,9 kat, yükleme 2,5–5 kat hızlı,
bellek yarısından az; (4) tek kod iki platformda; NDK yolu ayrı bir SVG çizici ve CI derlemesi ister.
Koşul: kuyruk #108 kesin sayıları sıralamayı değiştirmezse; dilimli çizimle "672 ölçü, görünür kısım ≤ 1 sn" hedefi
ölçülerek doğrulanır, tutmazsa ENGEL (Görev 7 §9: 60 fps ENGEL olabilir, ilk çizim değil).
