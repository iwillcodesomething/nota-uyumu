# v5 DoD envanteri — motor doğruluğundan bağımsız maddeler (06.12.2026)

Kapsam: GOREV-v5-KONTROL §B (8 kullanıcı hikâyesi), §D F3/F4/F5, §E K9 ve K11. Motor doğruluğu (K1–K8) bu belgenin
konusu değildir. Dal `v5-dod-kabul` (taban `ccr-c625953d-t56843` f6002d1). Satır listesi dosyalarına (KontrolScreen.kt,
KontrolMetni.kt, KontrolDurumu.kt, KontrolPorte.kt, strings_kontrol.xml, web kontrol.ts / kontrol-tur.ts / metinler.ts) ve
motor/kalıntı koduna dokunulmadı: o dosyalarda dal `kontrol-cokme-duzelt` ve tur 6 ajanı çalışıyor. "Sonra" işaretli
işler o birleşmeden sonradır.

Durum: **VAR** = ürün kodu + kabul testi; **KISMİ** = akış var, hikâyenin bir parçası eksik; **YOK** = ürün kodu yok.

## 1. Kullanıcı hikâyeleri × platform

| # | Hikâye | Android | Android testi | Web | Web testi |
|---|---|---|---|---|---|
| 1 | Telefon kaydı, hocanın PDF'ine göre | **VAR**: Kontrol → "PDF ya da fotoğraf ekle" → nota okuma ağır işi → parti → analiz (eser sayfası açılmaz) | `KontrolHikayeTest.hikaye1_provaKaydiHocaninPdfineGoreHatalar` (OMR modeli kancayla, perde izi ürün motoru) | **YOK** (K-048: nota okuma yalnız Android; web'de eser paketle gelir). Kontrol ekranında PDF seçeneği ve bunu söyleyen ileti yok | — |
| 2 | WhatsApp sesli mesajı, hocanın Bas kaydına göre | **VAR**: Paylaş (audio/ogg) → onay → "Referans ses ekle" → kayıttan eser (tek parti) → analiz, kaynak REFERANS. **KISMİ**: §C2 "ikinci kanıt" (ses–ses hizalama, `KontrolGirdisi.referansSes`) iş tarafından verilmiyor; "notada ve kayıtta farklı" gösterimi yok | `hikaye2_whatsappSesliMesajiHocaninKaydinaGore`; `KontrolAkisTest.paylasimSesTurundenTanir` | **KISMİ**: Ogg/Opus sesli mesaj açılır ve kontrol edilir; karşılaştırma kaynağı yalnız paketteki nota (referans sesten nota çıkarma K-048) | `kontrol-hikaye.spec.ts` "hikâye 2" (sentetik `tests/veri/whatsapp-bas-3-6.opus`) |
| 3 | Piyanolu/tutti referans, yalnız benim partim | **KISMİ**: Kitaplıkta tutti kayıttan eser (hazırlayan modu) → Kontrol → kitaplıktan seç → kendi partin: çalışıyor. Kontrol'ün kendi "Referans ses ekle" düğmesi yalnız tek parti (`KontrolDurumu.referansEkle` → `RecordingKind.SINGLE`); korist partisini kendiliğinden seçme (X4 C) yok | `hikaye3_tuttiReferanstaYalnizKendiPartim` (tutti yolu) | **YOK** (K-048) | — |
| 4 | Ortadan kayıt, yer kendiliğinden | **VAR** (bulamazsa "Başlangıç ölçüsünü seç") | `hikaye4_ortasiKaydedilenKayittaYerKendiligindenBulunur`; `KontrolAkisTest.urunMotoruGercekAnalizYapar`, `yerBulunamazsaBaslangicOlcusuSorulurVeYenidenCalisir` | **VAR** | "hikâye 4"; `kontrol.spec.ts` "iki yerde geçen bölüm" |
| 5 | Hepsi biraz pes: toplu kırmızı yok, genel ton söylenir | **VAR** (özet cümlesi "Genel olarak … pes söyledin"). **KISMİ**: "Mutlak değerlendirme" anahtarı arayüzde yok (motorda `Ayar.mutlak` var); yavaş kayma grafiği yok (yalnız `egimCentDk` verisi) | `hikaye5_hepsiBirazPesTopluKirmiziYokGenelTonSoylenir` (−40 c, ±10 c); `KontrolEkraniTest.ozetDogruOraniniVeDegerlendirilemeyeniAyriGosterir` | **VAR**, aynı iki eksik | "hikâye 5" |
| 6 | Hataya dokun: önce doğrusu, sonra benimki | **VAR** (satıra dokun → A/B, Tekrar dinle, Durdur). Akış kabul testi **sonra** (`KontrolDurumu.abDinle` + satır listesi, dal kontrol-cokme-duzelt) | `KontrolEkraniTest.abSesiOnceDogrusuAraSonraKayit` (ses hazırlığı) | **VAR** (dal v5-dod-web): satıra dokun → doğrusu (çekirdek sentezi, yalnız o satırın notaları) → 300 ms → kaydından o dilim; Tekrar dinle, Durdur; seçim satır kimliğiyle. Ses IndexedDB'de kayıtla birlikte saklanır/silinir; sesi olmayan eski kayıtta yalnız doğrusu ve dürüst ileti | `kontrol-ab.spec.ts` (Node 3 + tarayıcı 3; sesin perdesi sınanır) |
| 7 | Bölümü yavaş/döngüde çalış, yalnız onu yeniden kaydet, ilerlemeyi gör | **VAR**: "Bu bölümü çalış" → eser sayfası o ölçüler + parti; tempo %60; "Bu bölümü yeniden kontrol et" → eser/parti sorulmaz → önce/sonra + zaman çizgisi. Döngü: Dinle seçili aralığı çalar (ayrı "döngü" düğmesi görev belgesinde açık değil; cihazda F6'da bakılır) | `hikaye7_bolumuYavasCalisYenidenKaydetIlerlemeGor`; `KontrolTekrarTest` (8) | **VAR** (dal v5-dod-web): "Bu bölümü çalış" aralıkla açar, tempo; eser sayfasında bölüm başlığı + "Bu bölümü yeniden kontrol et" ve "Kaydımı kontrol et" (eser/parti sorulmaz, analiz bölümün ilk ölçüsünden); önce/sonra | "hikâye 7" (iki test); `kontrol.spec.ts` "ikinci kontrol…" |
| 8 | Uzun kaydın analizi ekran kapalıyken biter, bildirim gelir | **VAR** (ağır iş K-044: süreç ölse de kaldığı adımdan; "Kontrol bitti" bildirimi; dokununca sonuç). **Düzeltilen hata**: soğuk açılışta bildirime dokunmak sonucu açmıyordu (aşağıda) | `hikaye8_uzunKayitArkadaBiterBildirimleSonucAcilir` (3 dk, kesilip sürme, bildirim, tek kayıt) | **KISMİ**: analiz Web Worker'da, arayüz donmaz. Ekran kapalı/bildirim yok (tarayıcı sınırı; KARAR önerisi v5-dod-web raporunda); analiz ekranında "Analiz sürerken bu sekme açık kalmalı…" iletisi | "hikâye 8" (Worker, en uzun ana iş parçacığı kesintisi < 1,5 sn); `kontrol-ab.spec.ts` ileti testi |

Özet: Android'de 8 hikâyenin 7'si kabul testli (6. hikâyenin akış testi satır listesi birleşmesinden sonra); web'de 5 hikâye testli,
1 / 3 / 6 yok (1 ve 3 K-048 gereği; 6 ürün eksiği).

## 2. Aşamalar (F3/F4/F5)

| Aşama | Var | Eksik |
|---|---|---|
| F3 Android Kontrol + Paylaş + sonuç | Sekme, dosyadan seç, "Şimdi kaydet", Paylaş (audio/*, Ogg), KVKK onayı, eser (kitaplık/PDF/referans), parti, K-076 "hangi kaydı çaldın" (deneysel, varsayılan kapalı), ağır iş, sonuç (özet, porte, ölçü ölçü liste, ton, eşlik uyarısı), "Bu sonuç yanlış" hata paketi, silme + Geri al | Kontrol'de tutti referans; "Mutlak değerlendirme" anahtarı; yavaş kayma grafiği; §C2 "notada ve kayıtta farklı"; ekran görüntüleri gerçek zincirden |
| F4 Web Kontrol | Sekme, dosyadan seç + sürükle bırak, "Şimdi kaydet" (R-4), Worker'da ürün motoru, sonuç (özet, porte, liste, ton), geçmiş, rozet, silme + Geri al, yer sorusu; A/B dinleme, "Bu sonuç yanlış" (indirilen zip; v5-dod-web) | PDF/referans olmadığını söyleyen ileti + KARAR (K-048/K-051 yeniden değerlendirme); ekran kapalı analiz KARAR'ı (öneri raporda) |
| F5 Tekrar çalış, geçmiş, A/B | Android tam; web: bölüm çalış + önce/sonra + zaman çizgisi + A/B + eser sayfasından yeniden kontrol (v5-dod-web) | — |

## 3. K9 süre (3 dk kayıt)

| Platform | Durum |
|---|---|
| S25+ | **ÖLÇÜLMEDİ**. Uygulama analiz süresini kaydetmiyor; ölçüm Ekrem'in kronometresiyle (CIHAZ-KONTROL F9). Öneri: Kontrol ağır işinin adım sürelerini iş klasörüne yazıp hata paketine koymak (~1 sa; `KontrolTuru`/`AgirIsler`, satır listesi dışı). |
| Web | Ölçüm testi yazıldı: `web/tests/kontrol-sure.spec.ts` (90 ölçülük tekrarsız sentetik eser, 3 dk sentetik kayıt; yalnız `K9_OLCUM=1`, kuyruktan). Henüz koşmadı. Not: JVM'de yalnız kalıntı temizleme süresi var (`KalintiHizTest`), uçtan uca Kontrol süresi değil. |

## 4. K11 testler

| Tür | Durum |
|---|---|
| commonTest | VAR: `core/src/commonTest/.../kontrol/` 15 dosya (uçtan uca 9, sembolik motor 19, hizalama, geçmiş, eşlik, ritim…) |
| Robolectric | VAR: KontrolAkisTest 11, KontrolEkraniTest 6, KontrolMetniTest 7, KontrolTekrarTest 8, **+ KontrolHikayeTest 7 (yeni)** |
| Cihaz testleri (androidTest) | **YOK** Kontrol'e özgü: gerçek MediaCodec ile Ogg/Opus çözme, Paylaş intent'iyle açılış, WorkManager altında Kontrol işi (~3 sa + emülatör kuyruğu). Genel ağır iş `ArkaPlanCihazTest`'te |
| Playwright | VAR: kontrol.spec.ts 11; **+ kontrol-hikaye.spec.ts 5 (yeni)**; kontrol-sure.spec.ts (ölçüm, kapalı) |
| Fuzz, yeni giriş yolları | Dosya başı (Ogg/Opus, M4A, MP3…) `IceFuzzTest`/`IceKulliyatTest`'te; **+ `KontrolFuzzTest` (yeni)**: çözülmüş sesin ürün motoruna girişi, 20 bozuk/uç girdi (boş, NaN, sonsuz, DC, gürültü, kırpılma, yanlış örnekleme hızı…): çökme ve asılma yok, alakasız seste yer uydurulmaz |
| Ekran görüntüleri gerçek zincirden | **YOK** Kontrol için (`docs/ekranlar`'da Kontrol yok; `ekranlar.mjs` Kontrol'e uzatılmalı, Android için Robolectric görüntüsü) ~2 sa, satır listesi birleşmesinden sonra |
| CIHAZ-KONTROL S25+ adımları | **EKLENDİ**: `docs/CIHAZ-KONTROL.md` §F (F1–F14; S25+ ve Tab S10+, web F14) |

## 5. Bu dalda bulunan ve düzeltilen ürün hataları

1. **Bildirimden açılış (hikâye 8)**: uygulama kapalıyken biten Kontrol'ün "Kontrol bitti" bildirimine dokununca uygulama
   açılıyor ama sonuç ekranı açılmıyordu (açılış denetimi işi "açmadan" işliyor, `agirIsSonucunaGit` iş zaten işlendiği
   için isteği yok sayıyordu; kullanıcı Kitaplık'ta kalıyordu). `AppViewModel.kontrolIsSonucu`: istek bırakılır, sonuç
   işlenince açılır. Test düzeltmeden önce kırmızıydı (`hikaye8…`: "beklenen durum gelmedi: sonuç ekranı").
2. **Fuzz**: anlamsız örnekleme hızında (1 Hz) motor `NegativeArraySizeException` ile çöküyordu (ürün yolunda ulaşılamaz;
   Android ve web yeniden örnekler). `UrunKontrol` sözleşmeyi açıkça denetler (`EN_AZ_ORNEKLEME` = 4000, Türkçe
   `IllegalArgumentException`). Motor koduna dokunulmadı.

## 6. Kalan eksikler ve gerçekçi süreler

| İş | Dosyalar | Ne zaman | Süre |
|---|---|---|---|
| Hikâye 6 Android akış kabul testi (satıra dokun → A/B fazları) | test; `KontrolDurumu.abDinle` | cokme birleşmesinden sonra | 1 sa |
| Kontrol'de tutti/piyanolu "Referans ses ekle" (parti sayısı tahmini, partiyi seç) + test | KontrolDurumu, KontrolScreen, strings | sonra | 2–3 sa |
| "Mutlak değerlendirme" anahtarı (Android + web) + test | KontrolScreen, kontrol.ts, KontrolTuru/ayar | sonra | 2 sa |
| Yavaş kayma grafiği (Android + web) | KontrolScreen, kontrol.ts | sonra | 3–4 sa |
| Web A/B dinleme (hikâye 6) + Playwright | kontrol.ts, ses.ts | sonra | 0,5–1 gün |
| Web eser sayfasından "Kaydımı kontrol et" / "Bu bölümü yeniden kontrol et" | ui.ts, kontrol.ts | sonra | 3 sa |
| Web "Bu sonuç yanlış" Kontrol'de | kontrol.ts, hata-paketi.ts | sonra | 2 sa |
| Web'de PDF/referans/ekran kapalı analiz için KARAR + dürüst ileti (K-048/K-051 yeniden değerlendirme) | KARARLAR, kontrol.ts | sonra | 1 sa |
| §C2 ikinci kanıt (ses–ses) ve "notada ve kayıtta farklı" | KontrolTuru + motor | motor turu (K1/K6) | 1–2 gün |
| Android cihaz testi (Opus çözme, Paylaş, WorkManager) | androidTest | şimdi yapılabilir | 3 sa + emülatör |
| Kontrol ekran görüntüleri gerçek zincirden | ekranlar.mjs, Robolectric | sonra | 2 sa |
| K9 S25+ süresinin uygulamada kaydı (hata paketine) | KontrolTuru, AgirIsler | şimdi yapılabilir | 1 sa |
| K9 web ölçümü | kuyruk: `K9_OLCUM=1 npx playwright test tests/kontrol-sure.spec.ts --project=masaustu` | kuyruk | 15 dk |
| K9 S25+ ve CIHAZ-KONTROL §F | Ekrem | — | 30–40 dk |
