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
