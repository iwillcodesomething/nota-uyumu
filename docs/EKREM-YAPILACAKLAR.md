# Ekrem'in yapacakları

`docs/UYUM.md`'de "Ekrem'e bağlı" olan her madde burada, kısa sürenden uzun sürene doğru sıralı (GOREV-7 EK1 §4.4).
Bir iş bitince sonucu bana gönder; satırı ölçümle ✓ yaparım. Süreler tahmindir ve kurulumu saymaz.

İlk üç iş (93, 94, 217) v3.2'deki cihaz kontrolü sihirbazını ister (Ayarlar → Cihaz kontrolü, GOREV-7 §6.3). Sihirbaz
çıkınca bu üçünü tek oturumda yapabilirsin. Diğerleri bugünkü sürümle yapılabilir.

`python3 scripts/uyum_tablo.py kontrol` bu listenin UYUM.md ile aynı kaldığını denetler: her Ekrem'e bağlı satır burada,
süreler aynı, sıra kısadan uzuna.

| Sıra | UYUM | İş | Tahmini süre |
|---|---|---|---|
| 1 | #94 | 93'teki sihirbaz koşusu yeter, işlemci yükü aynı dosyaya yazılıyor. Orta seviye bir Android telefon varsa sihirbazı onda da çalıştırıp dosyayı gönder. | 5 dk |
| 2 | #93 | S25+'ta hazırlayan modunu aç, sihirbazı baştan sona çalıştır, çıkan dosyayı gönder (OMR süresi, tepe bellek, ekran yenileme hızı, kaydırma akıcılığı). | 10 dk |
| 3 | #217 | Tab S10+'ta sihirbazı çalıştır. Sonra CIHAZ-TESTI-20DK'daki tablet adımını yap (yatay yön, bölünmüş ekran) ve dosyayı gönder. | 15 dk |
| 4 | #173 | S25+'ta CIHAZ-TESTI-20DK A adımı: bir PDF ve çalışma seslerinden paket üret, süreyi tut, sonucu gönder. | 20 dk |
| 5 | #211 | CIHAZ-TESTI-20DK'daki iki cihazlı hoparlör adımı: bir telefon partiyi hoparlörden çalar, öbürü dinleyip puanlar. Çıkan CSV'yi gönder. | 20 dk |
| 6 | #179 | Mac'te Safari ile web oynatıcıda CIHAZ-TESTI-20DK §4 adımlarını yap (paket açma, dinleme, söyleme, puan, çevrimdışı, ana ekran). Xcode kuruluysa aynısını iOS Simülatörü'nde tekrarla. Xcode yoksa indirmesi bu süreye eklenir. | 45 dk |
| 7 | #206b | Kızılcıklar'ın her partisinden (Soprano, Alto, Tenor, Bas) bir korist kulaklık takıp sessiz bir odada yalnız kendi partisini söylesin; telefonla kaydedip gönder. DoD 3 bu kayıtlarla ölçülür. Koristlerle buluşmak gerektiği için en uzun iş bu. | 2 saat |

PROGRESS.md'deki "EKREM'İN YAPMASI GEREKENLER" bölümünde isteğe bağlı işler de var (Firebase Test Lab, BrowserStack
başvurusu). Onlar bir UYUM maddesini kapatmadığı için bu listede yok.
