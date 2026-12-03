# Performans ve sağlamlık

Ölçüm: `core/src/jvmTest/.../SaglamlikTest.kt` (JVM, geliştirme makinesi, ONNX Runtime 2 iş parçacığı) ve
emülatör testleri (`app/src/androidTest/.../UcuncuUcTest.kt`, `NU_TEST` günlük satırları). Bellek: test süresince
kullanılan yığının en yüksek artışı.

| İş | Girdi | Süre | Bellek | Not |
|---|---|---|---|---|
| Kayıt çözümleme (Basic Pitch) | 10,5 dk ses | 8,0 sn | 160 MB | 54 545 kare; telefonda 3–6 kat yavaş beklenir |
| Perdeyi bozmadan yavaşlatma (%50) | 10,5 dk ses | 1,5 sn | 332 MB | Web 22,05 kHz'e indirip esnetir: 4 dk ses 1,0–1,4 sn (Chromium) |
| Nota okuma (homr) | 24 sayfa | 122 sn (sayfa başı 5,1 sn) | 553 MB | 672 ölçü; ölçü sayısı tek sayfanın tam 24 katı |
| Yarıda bırakma | 24 sayfalık okuma, 3. sayfada Vazgeç | hemen | — | İş 3. sayfadan sonra durur, hiçbir şey kaydedilmez |
| Tempo haritası | 16 ölçü, rubato + ritardando + fermata | — | — | nota başlangıç hatası medyan 6 ms, %95 13 ms, fermata sonrası 8 ms |

Telefonda (orta sınıf Android) beklenen: nota okuma sayfa başı 15–30 sn, 20 sayfa 5–10 dk. Bu yüzden okuma
penceresi ekranı açık tutar, ilerlemeyi gösterir ve Vazgeç düğmesi vardır. Düzeltme ekranındaki değişiklikler
her değişiklikten 0,6 sn sonra taslak olarak yazılır; uygulama kapanırsa bir sonraki açılışta geri gelir.

Otomatik gecikme ölçümü: 8 bip (880 Hz, 0,3 sn, 0,8 sn arayla), ölçüm yaklaşık 7,5 sn. En az 4 bip duyulmalı ve
ortadaki yarının yayılması 60 ms'yi geçmemeli; yoksa sonuç verilmez (yanlış değer yazmaktansa).

## Görev 6 D6: performans tabanı

Hedefler: soğuk açılış ≤ 2 sn, Dinle'ye basınca ses ≤ 300 ms, çökme yok. Uzun eser: 24 sayfaya denk, telifsiz sentetik
eser (672 ölçü, dört parti, 10 752 nota, yaklaşık 27 dakika; `web/tests/yardimci.ts` `uzunNota`, Android
`PerformansTest.uzunEser`). Dinle → ses: dokunuştan ilk ses kaynağının çalmaya başladığı ana (web'de zamanlama beklemesi
ve tarayıcının çıkış gecikmesi dahil; Android'de ses çıkışının oynatma konumu ilerleyene kadar). Üç basışın ortancası.

### Web (Playwright, `web/tests/performans.spec.ts`; geliştirme makinesi, headless Chromium, 02.12.2026)

| Ölçüm | Masaüstü | Telefon (Pixel 7 görünümü) | Hedef |
|---|---|---|---|
| Soğuk açılış (önbellek boş, kitaplık görünene kadar) | 156–214 ms | 127–212 ms | ≤ 2000 ms |
| İlk boyama | 104–120 ms | 84–180 ms | |
| Kısa eser, paket açma | 143–186 ms | 150–199 ms | |
| Kısa eser, Dinle → ses (ilk basış / ortanca) | 246 / 107 ms | 131–203 / 99–106 ms | ≤ 300 ms |
| Uzun eser, paket açma (85 KB) | 306–346 ms | 445–720 ms | |
| Uzun eser, Dinle → ses (ilk basış / ortanca) | 187 / 157 ms | 168–225 / 149 ms | ≤ 300 ms |
| Uzun eser çalarken JS yığını | 6 MB | 6 MB | |

Düzeltme: Dinle önceden bütün eserin sesini tek seferde üretiyordu. Uzun eserde Dinle → ses **33 067 ms** ölçüldü
(Chromium, aynı makine). Ses artık akış hâlinde üretilir: ilk yarım saniye hazır olunca çalar, kalan parçalar ses
bağlamının kendi hızında art arda zamanlanır ve çalan yerin 6 sn önü hazır tutulur (`WebCore.karisimHazirla`,
`karisimParca`; `ses.ts`). Başlangıç payı 150 ms'den 50 ms'ye indi. Kısa eserde Dinle → ses 301–373 ms'den 99–109 ms'ye
düştü. Hoparlör modu (deneysel, K-024) referans için bütün karışımı ister; o yol değişmedi.

### Android (emülatör; CI `cihaz-testi.yml`)

- Soğuk açılış: `scripts/android_olcum.sh com.notauyumu.studio 7` (release APK, `am force-stop` + `am start -W`, TotalTime
  ortancası; > 2000 ms ise iş kırmızı).
- Paket açma, Dinle → ses, bellek: `PerformansTest` (androidTest), `NU_TEST D6 ...` günlük satırları. Android eşliği zaten
  akış hâlinde üretiyordu (`SynthRenderer`, `PracticeEngine.playLoop`); uzun eserde önceden üretim yok.
- Bu bölümün Android sayıları ilk emülatör koşusundan sonra yazılacak (yerelde emülatör yok).

## G7 §4.4: nota okuma belleği (ve §4.5 APK boyutu, durduruldu)

### Nota okuma belleği (24 sayfa)

Ölçüm: `core/src/jvmTest/.../OmrBellekOlcumTest.kt` (JVM; `BELLEK_OLCUM=1`, yığın sınırı `BELLEK_XMX`). 24 ayrı sayfa
nesnesi (uygulamadaki gibi her sayfa ayrı çizilir; eski satırdaki 553 MB aynı sayfa nesnesinin 24 kez kullanılmasıyla
ölçülmüştü, gerçeği küçük gösteriyordu), model yükleme dahil. "RSS artışı": Java yığını + ONNX Runtime'ın yerel belleği
(model ağırlıkları, ara tensörler). Emülatörde PSS: `OmrBellekTest` (CI, 2 GB RAM profili).

| Ölçüm | Önce (v3.0, fp32) | Sonra (fp32, K-035) | Hedef |
|---|---|---|---|
| Yığın tepesi (çöp dahil) | 1594 MB (sınır 2 GB) | 149 MB (sınır 300 MB) | |
| Tutulan yığın tepesi (çöp toplama sonrası) | — | 19 MB | |
| RSS artışı tepesi (yığın + ONNX Runtime) | 2366 MB | 544 MB | ≤ 300 MB: **tutmadı** (ENGEL, aşağıda) |
| 300 MB yığın sınırıyla 24 sayfa | — | çökmeden bitti, 672 ölçü | çökmeden biter |
| OMR süresi (24 sayfa) | 1395 sn (makine yüklüyken) | 737 sn (makine yüklüyken; kuyruk "geçersiz" dedi) | |
| Nota okuma doğruluk farkı (8 eser, fp32 tabana göre) | 0 (taban) | 0 nota (`scripts/omr_esitlik.py`) | 0 |
| Emülatör PSS tepesi (2 GB RAM) | — | yalnız CI (`OmrBellekTest`) | ≤ 300 MB |

Sonra ölçümü: kuyruk #7 (`BELLEK_OLCUM=1 BELLEK_XMX=300m BELLEK_YOL=sayfa`), modeller yüklenince RSS +141 MB, JVM'in
ayırdığı yığın +135 MB; doğruluk: kuyruk #6, 8 eserin her birinde nota farkı 0 (`docs/olcumler/g7-omr-esitlik.json`).
03.12.2026. Süre sayıları makine başka işlerle yüklüyken alındı; karşılaştırma için değil, mertebe için.

Kalan 544 MB'ın dağılımı (sayfa sayısı artınca büyümüyor; 2 sayfa fp32 513 MB): modeller yüklenince +141 MB (fp32
kodlayıcı 52,9 + kod çözücü 47,4 MB ve ONNX Runtime'ın ağırlık paketleri), JVM'in ayırdığı yığın +70–135 MB, geri kalan
≈ 250 MB kodlayıcının (ConvNeXt, girdi modelde sabit 256 × 1280) çalışırken açtığı ara tensörler. Denemeler (modele
dokunmadan): ONNX bellek havuzu ve desen önbelleğini kapatmak 647 → 455 MB (tutuldu; çıktı aynı); tek iş parçacığı
419 MB ama okuma iki kat yavaş (bırakıldı); ağırlık ön paketlemesini kapatmak 423 MB, %30 yavaş (bırakıldı); ONNX grafik iyileştirme düzeyi ve iş parçacığı (2 sayfa, fp32, kuyruk #8–#11): varsayılan 456 MB / 17 sn, EXTENDED 495 MB / 17 sn, BASIC 497 MB / 21 sn, 2 iş parçacığı 491 MB / 22 sn; hiçbiri daha iyi değil, varsayılan kaldı. 8 bit
kodlayıcı 503 MB verdi ama doğruluk korumasını geçmedi ve K-035 ile modellere dokunmak kapandı. **ENGEL:** ≤ 300 MB için
kodlayıcının ara tensörlerini küçültmek gerekiyor (girdiyi parçalara bölmek ya da daha küçük model); ikisi de model
değişikliği. JVM sayısı Android'deki PSS'in yerine geçmez (JVM'in kendi yükü dahil); kesin değer emülatör PSS'iyle CI'da.

Ne değişti: sayfalar sırası gelince yüklenir ve okunduktan sonra yalnız kayıpsız sıkıştırılmış hâli tutulur (1920 px
sayfa 4275 KB → 152 KB; form işaretleri ve söz için sonra tek tek açılır); aydınlatma düzeltmesinin ara dizisi Int →
bayt (21 MB → 5 MB), kutu ortalaması Long → Int integral (42 → 21 MB); ONNX oturumu süreçte tek örnek, CPU bellek
havuzu ve desen önbelleği kapalı; fotoğraf 1920 px genişliğe yakın açılır. Modeller değişmedi (fp32).
Düşük bellekte okuma sayfa sonunda durur, okunan sayfalar kaydedilir ve kullanıcıya söylenir (`BellekIzci`).

### APK boyutu

APK küçültme çalışması Ekrem'in kararıyla durduruldu (K-035): modeller özgün 32 bit, paketleme ve ABI ayarları
v3.0'daki gibi. Denemelerin sonucu kayıt için `docs/olcumler/g7-nicemleme.json`'da (8 bit kodlayıcı doğruluk korumasını
geçmedi; 16 bit kodlayıcı 8 eserde aynı sonucu verdi ama yalnız 8 eserde doğrulandığı için alınmadı). v3.0.259 dağılımı:
homr kodlayıcı 52,9 MB, kod çözücü 47,4 MB, ONNX Runtime arm64 18,5 MB + armeabi-v7a 13,1 MB, kod 1,3 MB, Basic Pitch
0,2 MB, kaynaklar ve yazı tipleri 0,4 MB; toplam 133,9 MB. Boyut artık izlenir: `docs/olcumler/apk-boyut.json`,
uyum_kontrol `apk` (sürümler arasında +10 MB'tan büyük artış gerekçe ister).
