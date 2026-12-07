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

### 3b. Kesin ölçüm (kuyruk #108, 06.12.2026; `v42-porte-karsilastirma.json`)

Aynı girdi ve tanımlar, 5 tekrar, makine kuyrukta tek iş. Birim ms; yığın MB.

| | yükleme | 8 ölçü çizimi | 672 ölçü, görünür kısım | 672 ölçü, tamamı | JS yığını |
|---|---|---|---|---|---|
| OSMD, masaüstü | 117 | 118 | 728 | 1 432 | 14,3 |
| Verovio, masaüstü | 270 | 135 | 1 256 | 2 192 | 31,6 |
| OSMD, CPU 4× yavaş | 622 | 779 | 2 888 | 6 213 | 14,3 |
| Verovio, CPU 4× yavaş | 1 078 | 521 | 6 612 | 10 524 | 31,6 |

Ön ölçümden fark: 8 ölçülük kısa parçada 4× yavaşlatmada Verovio daha hızlı (521 / 779 ms; OSMD 1,5 kat yavaş);
masaüstünde ikisi yakın (118 / 135). Yükleme, uzun eser ve bellekte OSMD önde kalıyor (4× yavaşlatmada görünür kısım
2,3 kat, tamamı 1,7 kat hızlı; yığın 2,2 kat küçük). 4× yavaşlatmada görünür kısım OSMD'de de 2,9 sn: "≤ 1 sn" hedefi bütün eseri
vererek tutmuyor; dilimli çizimin süresi ayrıca ölçülmeli (bkz. §5 açık nokta).

## 4. Ortak davranışın karşılanması (belge incelemesi, ölçüm değil)

| Gereksinim | OSMD | Verovio |
|---|---|---|
| Partinin portesi vurgulu, diğerleri soluk/gizli | `Instrument.Visible`, renk seçenekleri | `select` / CSS ile SVG öğeleri |
| Ölçü ve vuruşa göre imleç | Yerleşik `cursor` (zaman damgalı) | `getElementsAtTime` + kendi imleci |
| Canlı nota başı rengi | Grafik notanın SVG öğesine erişim (`getSVGGElement`) | SVG `id` ile |
| Sözler | Var | Var |
| Tekrar / D.S. | İmleç yazılı sırayla gider; açılım çekirdekteki `Form` eşlemesiyle (çalınan zaman → yazılı ölçü) | Aynı yol |

Girdi notu: elle yazılmış `isinma-korali.musicxml` tenor partisinde yazılı perde (G5) ile `<transpose octave-change -1>`
ve `clef-octave-change -1` birlikte kullanılıyor; OSMD bu durumda tenoru bir oktav tiz çiziyor (çekirdek okuyucu doğru
okuyor). Porte görünümüne giden MusicXML `MusicXmlWriter`'dan üretilecek; o sesli perde + `clef-octave-change` yazar,
`transpose` yazmaz, bu sorun orada yok. Ölçüm için girdinin bu farkı süreyi etkilemez.

## 5. KARAR önerisi (Ekrem yazar; kuyruk #108 sonucuyla tamamlandı)

**Öneri (K-0xx taslağı):** Görev 7 §5.1 porte görünümü için **OpenSheetMusicDisplay 3.0.0 (BSD-3-Clause)**; web'de
doğrudan, Android'de çevrimdışı WebView içinde (varlıklar APK'da, `WebViewAssetLoader`, ağ izni yok, R-1). Verovio
WASM ve Verovio NDK seçenekleri reddedilir. Eser çekirdekte ölçü dilimlerine bölünür (`MusicXmlWriter`), yalnız görünen
ve bir sonraki dilim çizilir.

Gerekçe (sayılar #108, 5 tekrarın ortancası; `v42-porte-karsilastirma.json`):
1. Lisans: BSD en serbest olanı; AGPL ile çatışma ve LGPL yeniden bağlama yükümlülüğü yok.
2. Boyut: gzip 0,38 MB / 2,37 MB, 6 kat küçük; APK boyut hedefi için önemli.
3. Hız: yükleme 1,7–2,3 kat, 672 ölçülük eserde görünür kısım 1,7–2,3 kat, bütün eser 1,5–1,7 kat hızlı (masaüstü
   ve 4× yavaşlatma); JS yığını 14,3 / 31,6 MB.
4. Tek ters sonuç: 8 ölçülük kısa parçada 4× yavaşlatmada Verovio 1,5 kat hızlı (521 / 779 ms; masaüstünde 135 /
   118, OSMD önde). Dilimli düzende ilk açılışta yükleme + 8 ölçü çizimi toplamı OSMD 1 401 ms, Verovio 1 599 ms; sıralama
   değişmiyor.
5. Tek kod iki platformda; NDK yolu ayrı bir SVG çizici ve CI'da CMake derlemesi ister.

Açık nokta (ölçüm sonucu, iddia değil): 4× yavaşlatmada OSMD'de yükleme + 8 ölçü bile 1,4 sn, yani "672 ölçü, ilk
çizim ≤ 1 sn" hedefi bu benzetimde tutmuyor. Görev 7 §9'a göre ENGEL olabilecek tek performans maddesi 60 fps; ilk çizim
zorunlu. Bu yüzden uygulamada (a) kütüphane ekran açılmadan önce yüklenir (yükleme süresi ilk çizimden çıkar),
(b) dilim boyu ölçülerek seçilir (4, 8, 16 ölçü), (c) hedef dilimli düzen kuyrukta ölçülerek ve S25+'ta cihaz kontrolü
raporuyla doğrulanır. 4× CPU yavaşlatması S25+ için kötümser bir benzetimdir; gerçek cihaz sayısı gelmeden karşılandığı
söylenmez.
