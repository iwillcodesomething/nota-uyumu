# Sonraki adımlar (Görev 4 kapsamı dışında kalanlar)

Görev 4 sırasında görülen, ama bu turun kapsamına girmeyen işler. Sıra öneridir.

1. **Kızılcıklar için arka plansız parti kayıtları.** Haksız ceza ve puan hedefleri Kızılcıklar'da, kayıtlarda öbür partiler de duyulduğu için tutmuyor (PROGRESS, ENGEL). Her partiden kulaklıkla, yalnız kendi partisini söyleyen birer kayıt bu ölçümü temizler.
2. **OMR bağ çıktısı.** homr modeli bağ bilgisini tahmin ediyor (`out_slurs`), `HomrModel` bu çıktıyı kullanmıyor. Puanlama aynı perdeli ardışık notaları zaten birleştiriyor; ama nota şeridinde ve MusicXML dışa aktarımında bağlar görünmüyor. Bağ çıktısının sözlüğü bulunup ölçülerek eklenebilir.
3. **Hoparlör modu (deneysel).** K-024 ile arayüzden kalktı. ±25 varsayılanı ve birim puanlamasıyla deneysel modun ölçütleri geriledi (yanlışı doğru sayma %23,1, kapsama %68,8; `gerileme-kabul.json`). Yeniden açılacaksa eşikleri birim puanlamasına göre yeniden ayarlanmalı.
4. **Melizma grupları.** Sözlü MusicXML'de aynı heceye düşen notalar tek birim; OMR söz okumadığı için PDF'ten gelen eserlerde melizma birimi oluşmuyor.
5. **Tempo doğru verisi** (Görev 3'ten): 9 kayıtta 150'den az güvenilir başlangıç var; tempo %95 ve kaçırma hedefleri tutmuyor.
6. **Cihaz testi:** `docs/CIHAZ-TESTI-20DK.md`; Eşliksiz söyle, KVKK onayı ve "Kayıttaki tempo, %100" adımları eklenmeli.
7. **Kararsız WebKit testi.** Deneysel hoparlör modunun WebKit testi (`oynatici.spec.ts`, "yarım ses kayan") d04eb33'te iki denemede de düştü: benzetilmiş odada kalibrasyon "ses yüksek ve oda yankılı" buldu; aynı çalışmada öbür değişken geçti, işin yeniden çalıştırılmasında yeşil. Kalibrasyon bu görevde değişmedi. Mod deneysel kaldığı sürece izlenmeli; sık tekrarlarsa sahte odanın yankı süresi sabitlenmeli.
