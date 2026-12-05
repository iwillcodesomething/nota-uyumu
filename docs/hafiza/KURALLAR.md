# Ürün kuralları

Ölçütlerin ve kararların üstündeki kalıcı ilkeler. Ayrıntılı kararlar `KARARLAR.md`'de.

- **R-1 (0 TL, ağ yok):** Uygulama hiçbir ağ çağrısı yapmaz; dış API yok. Ses kayıtları cihazdan çıkmaz.
- **R-2 (oktav hatası):** Bir notanın çoğunluğu gerçekten bir oktav kaymışsa nota hatadır (K-018).
- **R-3 (gürültü kırmızıya dönüşmez, EK2 E3):** Uygulama bir bölümden emin değilse o bölümü puanlamaz ve
  "değerlendirilemedi (ortam sesi)" der. Koristin doğru söylediği bir nota dış ses yüzünden hata sayılmaz. R-2 bozulmaz:
  kısa ve dış kaynaklı bir sıçrama artık bütün notayı belirleyemez.
- **R-4 (arka planda kendiliğinden mikrofon yok, EK2 E4):** Mikrofon yalnız kullanıcı "Söyle"yi başlattığında açılır;
  arka planda kendiliğinden kayıt başlamaz; "Kaydı durdur" bildirimden her zaman erişilebilir.
- **R-5 (puanlanan her kare koristin sesi, EK3 X2; R-3'ün genişletilmesi):** Puanlanan her kare koristin kendi sesi
  olmalı. Bir karenin koriste ait olduğundan emin değilsen o kareyi puanlama. Dış ses hiçbir zaman kırmızıya dönüşmez;
  koristin gerçek hatası da gürültü bahanesiyle gizlenmez (R-2).
- **R-6 (model eklenebilir, K-037):** Ölçülerek doğruluğu artıran model APK'ya eklenebilir; lisans (AGPL uyumu), cihazda
  süre ve bellek ölçülür ve yazılır. Model sonradan indirilmez (R-1).
