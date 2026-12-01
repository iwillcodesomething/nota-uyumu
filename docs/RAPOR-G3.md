# Görev 3 raporu (sade özet)

> Ekrem için. Bütün sayılar ölçümden; kaynakları `docs/olcumler/` altında. Teknik ayrıntı: `docs/GERCEK-TEST-SONUCLARI.md`.

## Ne değişti: önce ve sonra

| Konu | Önce | Şimdi |
|---|---|---|
| Tekrar ve dönüş işaretlerini okuma (10 eser, 45 işaret) | 22'si okunuyordu | 44'ü okunuyor (%97,8); kaçan bir işaret form düzenleyiciyle düzeltilir |
| Kaydı notaya doğru sırayla oturtma (10 kayıt) | Kızılcıklar'da tekrarlar karışıyordu | en kötü kayıtta bile %98,5 doğru yol |
| Kızılcıklar Alto kaydının puanı | 65,8 | 89,8 |
| Kızılcıklar Soprano kaydının puanı | 57,8 | 60,8 |
| Kızılcıklar Bas kaydının puanı | 58,2 | 66,7 |
| Bisiklet Bas kaydının puanı (tek sesli, temiz kayıt) | 99 | 99,5 |
| Yanlış söylenen notayı yakalama | eski tanımla yarısı | 80 cent ve üstü için %98,9 |
| Tempo: notanın kayıttaki gerçek başlangıcına uzaklık (ortanca) | ölçülemiyordu | tek parti 31,6 ms, tutti 9,6 ms |
| Kulaklıksız söylemede yanlışı doğru sayma | 4,8 | 0, her durumda |
| Kulaklıksız söylemede, puan gösterilen durumlarda doğruyu yanlış sayma (en kötü) | 100 notada 39 | 37 notada 1 |

Uygulamada yeni olanlar (sürüm 2.4):
- Tekrarlar ve dönüşler okunuyor ve telefonda düzeltilebiliyor.
- Kayda oturmayan ölçüler gri görünüyor ve puana katılmıyor.
- Oktav farkı artık hata sayılıyor; ayardan affedilebilir.
- 35–80 cent arası "biraz pes/tiz" sarı gösteriliyor.
- Büyük yazıda ekranlar bozulmuyor.

## Referans kayıtlar ne kadar güvenilir

Her kaydı nota nota, sayfadaki doğru notayla karşılaştırdım:

| Kayıt | Nota | Kaydı söyleyenin farklı söylediği | Kayıtta öbür partiler de duyuluyor mu |
|---|---|---|---|
| Bisiklet Bas | 126 | 0 | hayır |
| Kızılcıklar Alto | 300 | 15 | biraz |
| Kızılcıklar Soprano | 397 | 12 | evet, belirgin |
| Kızılcıklar Bas | 410 | 15 | evet, belirgin |

Örnek: Kızılcıklar Bas kaydında 410 notadan 15'i notadan farklı söylenmiş. Bunlar puandan çıkarıldı.

Kızılcıklar kayıtlarında arka planda öbür partiler de çalıyor. Uygulamanın perde ölçeri bu durumda bazen başka partinin sesine kayıyor. Kulaklıkla çalışan bir koristte mikrofon yalnız onu duyar, bu sorun olmaz. Bu yüzden Kızılcıklar'da 95 puan hedefi tutmadı. Temiz Bisiklet kaydında tutuyor (99,5).

## Hangi durumlarda puan verilmiyor

- Kulaklıksız söylerken oda çok gürültülüyse ya da ses yüksek ve oda yankılıysa. Uygulama "Puan için kulaklık tak ya da sesi kıs" der.
- Kulaklıksız söylerken telefonun sesi koristin sesinden yüksek geliyorsa. Uygulama "Telefonun sesini kıs ya da kulaklık tak" der.
- Kaydın notaya oturmadığı ölçülerde. Bu ölçüler gri görünür.
- Telefonun senin partinle aynı perdeyi çaldığı birkaç anda.

## Linkler

- Önizleme APK (son doğrulanmış): sürümler sayfasındaki en üstteki "önizleme", https://github.com/iwillcodesomething/nota-uyumu/releases
- Web oynatıcı: https://iwillcodesomething.github.io/nota-uyumu/ (PR birleşince yeniden yayımlanır ve otomatik olarak denetlenir)
- 20 dakikalık cihaz testi: `docs/CIHAZ-TESTI-20DK.md` (S25+, Tab S10+, iki telefonla hoparlör, Mac Safari ve iOS Simülatörü)
- Kulaklıksız söyleme raporu: `docs/HOPARLOR-RAPORU.md`

## Hâlâ tutmayanlar ve nedenleri

1. **Kızılcıklar kayıtlarında 95 puan.** Kayıtlarda öbür partiler arka planda duyuluyor. Çözüm: her partinin kulaklıkla, yalnız kendi partisini söylediği birer kayıt.
2. **Kulaklıksız söyleme.** Telefon orta ya da yüksek seste olunca doğru söylenen notaların bir kısmı yanlış sayılıyordu. Uygulama artık bu durumda puan göstermiyor. Puanın gösterildiği sessiz odada 37 notadan 1'i yanlış sayılıyor; hedef 100'de 1. Yanlışı doğru sayma hiç yok. Sınır, iki telefonla yapılacak gerçek denemeyle yeniden ayarlanacak.
3. **Tempo.** Ortanca hata hedefin içinde. Ama büyük sapmalar hâlâ fazla: tek partide %3,54, tuttide %5,42; hedef %2. Ayrıca bazı kayıtlarda güvenilir ölçüm için yeterli nota yok.
4. **J'entends.**
   - Kaydın başında ve sonunda birkaç tempo sıçraması kaldı.
   - "Soprano ve Tenor" kaydında bir oktav aşağıda ses bulunamadı. İki grup aynı oktavda söylüyor gibi.
5. **Kayda oturmayan ölçüleri bulma.** Ölçümde yanlış ölçülerin %0,52'si güvenilir sayıldı; hedef %1'in altında. Ancak bunun başka kayıtlarda da tutup tutmayacağı henüz kesin değil.

## Senin kararın gereken iki konu

1. **Hata yakalama ölçütü.** 80 centlik sınırın hemen üstündeki notaları ölçer bazen sarı gösteriyor. Ölçümde 10 centlik pay bırakılırsa oran %99,5 olur ve hedef tutar. Uygulamanın kendi eşikleri değişmez.
2. **Web oynatıcı ve KVKK.** Sayfayı açanın IP adresi GitHub'ın kayıtlarına düşüyor. Bu bilgi gizlilik metnine yazıldı. Bunun hukukçuya sorulmasını isteyebilirsin.

## Kurallara uyum

217 kural tek tek çıkarıldı (`docs/UYUM.md`). Uyum kontrolü her gönderimde otomatik çalışıyor; kırmızıysa APK yayımlanmıyor. Ayrıntılı sayılar ve tutmayan maddeler `docs/UYUM.md` özetinde.
