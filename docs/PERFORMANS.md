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
