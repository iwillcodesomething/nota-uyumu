# Platform sınırları: arka planda ve kapalıyken çalışma (EK2 E4)

Bunlar ENGEL değildir; platformun izin verdiği en iyi davranış uygulandı. Android uygulamasında Dinle, Söyle ve nota
okuma arka planda sürer (ayrıntı `docs/hafiza/MIMARI.md`, "Arka planda ve kapalıyken çalışma").

## Web oynatıcı (PWA)

| Platform | Dinle | Söyle | Ağır işler |
|---|---|---|---|
| Android Chrome | Kilit ekranında ve bildirimde oynat/duraklat, ±1 ölçü (Media Session). Ekran kapanınca çalma çoğunlukla sürer; tarayıcı sekmeyi askıya alırsa durur. | Ekran kilitlenince ya da sekme gizlenince kayıt kesilir (kesinti kuralı); arka planda mikrofon yok. | Sekme açık ve öndeyken. |
| iOS Safari / ana ekran uygulaması | Media Session denetimleri iOS 15+'ta görünür; arka planda Web Audio çalması iOS'a bağlıdır, kilitlenince durabilir. | Arka planda mikrofon yok. Söyle ilk kez başlarken bir kez "iPhone'da kayıt sırasında ekranı açık tut" notu gösterilir. | Sekme açık ve öndeyken. |
| Masaüstü | Medya tuşları ve sistem medya denetimi (Media Session). | Pencere arka planda olsa da sekme görünürken sürer. | Sekme açıkken. |

## Android

- Uygulama son uygulamalardan kaydırılıp kapatılırsa Dinle durur; kalınan ölçü saklanır. Söyle durur; kaydın yazılmış
  parçaları sonraki açılışta "Yarım kalan çalışma" olarak sorulur.
- "Durmaya zorla" (force-stop) WorkManager işlerini sistemce siler; uygulama yeniden açılınca yarım iş kontrol
  noktasından sürdürülür.
- Mikrofon hiçbir zaman kendiliğinden açılmaz: kayıt servisi yalnız uygulama öndeyken ve kullanıcı Söyle'ye basınca başlar.
- Bazı üreticiler (Samsung "Uyuyan uygulamalar") arka plan işlerini kısabilir; Ayarlar → "Arka planda kesintisiz çalışma" ilgili
  ekranı açar (K-039).
