# Hoparlörle puanlama: ölçümler ve sonuç

Görev: `docs/GOREV-2-EK.md` §2. Durum: **puanlama kapalı** (v2.5, K-024). Bu belgenin geri kalanı hoparlör modunun
ölçüm geçmişidir; kod deneysel bayrağın arkasında durur.

## v2.5: hoparlörle puan yok, yerine "Eşliksiz söyle" (K-024)

- **Neden:** Ekrem S25+ üzerinde kulaklıksız söyledi: "Uygulama kendi sesini duyuyor, puan anlamsız". Ölçümler de
  aynısını söylüyordu: gerçek sesle orta ve yüksek hoparlör sesinde haksız ceza %11–39 (K-022, ENGEL). K-023 kapısı
  bu koşullarda puanı gizledi, ama o zaman da kullanıcı çoğu oturumda puan alamıyordu. Kulaklıksız puanı güvenilir
  kılmanın ölçülmüş bir yolu bulunamadı.
- **Şimdi:** Kulaklık takılı değilse Söyle iki seçenek sunar: `Kulaklık tak` ya da `Eşliksiz söyle`. Eşliksiz
  söylerken ön sayımda yalnız kendi partinin ilk notası (istenirse akor) çalar, sonra uygulama susar; tempo ekranda
  vuruş noktalarıyla verilir. Mikrofona uygulamanın sesi girmediği için puanlama kulaklıklı yolla aynıdır.
- **Kulaklık algılama:** Kalibrasyon sweep'i artık çalmadığından Android çıkış aygıtlarının türüne bakar
  (`core` `KulaklikAlgilama`; türü belli olmayan çıkışta kullanıcıya sorar). Web her seferinde sorar.
- **Deneysel bayrak:** Hoparlör modunun bütün kodu (kalibrasyon, hedefi bilen değerlendirici, K-022 eşikleri, K-023
  kapısı) duruyor ve testleri çalışıyor. Arayüzde yok; yalnız ölçüm için açılır: Android `HoparlorDeneysel.acik = true`
  (`PracticeEngine.kt`), web tarayıcıda `localStorage.setItem('nu-hoparlor-deneysel', '1')`. Açıkken kulaklık takılı
  değilse eski hoparlör modu kullanılır. Aşağıdaki tablolarda "ürün" yazan katmanlar bu bayrağın arkasındadır.
- **Testler:** `EsliksizTest` (JVM), `web/tests/esliksiz.spec.ts` (Playwright: ses çıkışı başlangıç notasından sonra
  tam 0, sahte mikrofonla puan), emülatörde `UcuncuUcTest.t18_esliksizSoyleUctanUca`. Hoparlör modunun Playwright
  testleri bayrak açılarak çalışmaya devam eder.

## Kısa sonuç

- Kulaklık olmadan, telefon hoparlöründen öbür partiler çalarken, **sessiz odada ve normal bir odada (kısık, orta,
  yüksek ses) ve yankılı salonda orta seste** uygulama puan verir. Gerçekçi bir koristte bu koşulların hepsinde
  bütün hedefler tutuyor: haksız ceza ≤ %0,1, yanlışı doğru sayma %0, puan farkı medyan ≤ 0,3 / %95 ≤ 3,0,
  kapsama %100.
- **Gürültülü ortamda** ve **yankılı salonda yüksek seste** hedefler tutmuyor (haksız ceza %12–15 ve %1–5). Bu
  koşulları kalibrasyon tanıyor; uygulama puan vermiyor, "Puan için kulaklık tak ya da sesi kıs" diyor (2.9).
- Notaların yarıdan fazlasının hatalı ya da sınırda olduğu **zorlama** karışımında hedefler tam tutmuyor:
  yanlışı doğru sayma %1,8–2,1 (bunun %0,7–1,1'i hoparlörden; geri kalanını kulaklıkla da aynı puanlama doğru
  sayıyor), puan farkının %95'i 6–8 (hedef ≤ 5), yüksek seste haksız ceza %1,1 (hedef ≤ 1). Aşağıda neden ve
  yapılan denemeler.

## Ürüne giren katmanlar

| Katman | Durum | Nerede |
|---|---|---|
| 2.1 Kendi parti çalmaz, tutti kayıt çalmaz, sentez tınısı tasarlandı (temel + 0,3 × 2. harmonik) | ürün | `MixSettings.hoparlorTinisi`, `AppViewModel`, web `karisim(…, hoparlor)` |
| 2.2 Kalibrasyon (log sweep 1,5 sn): gecikme, dürtü yanıtı, ERL, 64 bant kazancı, gürültü, RT60, bozulma, kulaklık algılama; ses yolu değişince oturum geçersiz | ürün | `hoparlor/Kalibrasyon.kt` |
| 2.3 Ham mikrofon: Android `UNPROCESSED` (yoksa `VOICE_RECOGNITION`), web yankı/gürültü/kazanç işlemesi kapalı | ürün | `PracticeEngine`, `ses.ts` |
| 2.4 Kendi yankı silicimiz (PBFDAF, NLMS, sweep'le ön eğitim, hedef harmonik maskesi, ayrışma koruması) | yazıldı, ölçüldü, **ürüne bağlanmadı** (K-017) | `hoparlor/PbfdafYankiSiler.kt` |
| 2.5 Hedefi bilen perde: hedef ve oktav adayları, çalan perdelerin harmonik bantları dışlanır, ≥ 10 dB yankı / 15 dB taban kanıtı, harmonik bütünlüğü ve tutarlılığı, rakip hipotez, nota düzeyinde karar | ürün | `hoparlor/HedefliPerde.kt`, `HoparlorDegerlendirici.kt` |
| 2.6 Arayüz: hoparlör modu ve kalibrasyon durumu, gri notalar, değerlendirilen nota oranı, puan yalnız değerlendirilen notalardan | ürün | `PracticeScreen`, `ResultScreen`, web `ui.ts` |
| 2.9 Puan yok: gürültülü ortam; yüksek ses + yankılı salon; ses yolu değişti; değerlendirilen nota < %50 | ürün | `Kalibrasyon.Sonuc.puanYok`, `PerformanceReport.puanGosterilir` |

## Deney düzeneği

`core/src/jvmTest/.../HoparlorDeneyi.kt`. Isınma Korali'nin 4 partisi rastgele hatalarla "söylenir".

- **Sentetik korist:** formantlı ses, vibrato (±25–40 cent, 5–6 Hz), ±4 cent rastgele eğilim, ünsüz, nefes.
  Korist hoparlörden duyduğuyla eşzamanlı söyler.
- **Hoparlör ve oda:** küçük hoparlör modeli (300 Hz altı zayıf, yumuşak kırpma; ses arttıkça bozulma artar),
  oda dürtü yanıtı (RT60 0,3–1,2 sn), gürültü. Kalibrasyon aynı hoparlör ve odadan geçen sweep'le yapılır.
- **Hatalar:** 0, ±20 cent, geç giriş (doğru); ±50 cent (tolerans ±35'in sınırında, ayrı raporlanır); ±100 cent
  (yarım ses) ve yanlış nota (+300 cent) (yanlış); oktav kayması (tiz partiler bir oktav pes, pes partiler bir oktav
  tiz; puanlama oktavı affettiği için doğru sayılmalı).
- **Karışımlar:** *zorlama*: her nota bu 10 türden eşit olasılıkla (notaların ~%60'ı hatalı ya da sınırda);
  *gerçekçi*: %55 kusursuz, %15 ±20 cent, %8 geç giriş, %8 ±50, %9 yarım ses, %3 yanlış nota, %2 oktav.
- **Açık veri setleri** (Dagstuhl ChoirSet, Choral Singing Dataset, ESMUC): indirme bu ortamdan engelli (zenodo
  403). ENGEL olarak kaydedildi; gerçek kayıtlarla deney Ek görev 3'teki 10 kayıtla yapılacak (yalnız yerelde).

**Ölçütler** (değerlendirilen notalarda):
- *Haksız ceza:* kulaklıkla doğru sayılan doğru bir söyleyişin hoparlörle yanlış sayılması.
- *Yanlışı doğru sayma:* ≥ 100 cent hatalı notanın doğru sayılması; parantez içinde kulaklıkla yanlış sayılıp
  hoparlörle doğru sayılanlar (hoparlör kaynaklı). "Kulaklıkla da" sütunu puanlamanın kendisinden gelen payı gösterir.
- *Kapsama:* unison/oktav anları dışındaki notalardan değerlendirilenlerin oranı.
- *Puan farkı:* aynı notalarda hoparlörlü puan ile kulaklıklı puan farkı (100 üzerinden), parça başına.
- *Cent hatası (RMSE):* ölçülen ortalama sapma ile söylenen sapmanın farkı (±100 cent'e kadar hatalarda).

Komutlar:
```
ZINCIR=yin,aecyin,hedefli,hepsi HOPARLOR_DENEYI=1 TOHUM=6 ./gradlew :core:jvmTest --tests '*HoparlorDeneyiTest*'
ZINCIR=hedefli HOPARLOR_DENEYI=1 TOHUM=20 [DAGILIM=gercekci] ./gradlew :core:jvmTest --tests '*HoparlorDeneyiTest*'
```

## Hedefler

| Ölçüt | Hedef |
|---|---|
| Haksız ceza | ≤ %1 |
| Yanlışı doğru sayma | ≤ %1 |
| Puan farkı | medyan ≤ 2, %95 ≤ 5 |
| Kapsama (unison/oktav hariç) | ≥ %90 |

## Sonuçlar

### Katman tablosu (zorlama karışımı, her koşulda 4 parti × 6 tekrar)

| Katman | Koşul | Haksız ceza | Yanlışı doğru sayma: toplam (hoparlör kaynaklı) | Kulaklıkla da doğru sayılan yanlış | Kapsama | Puan farkı medyan / %95 | Cent hatası RMSE (kulaklık) | Nota (doğru / yanlış) | Ürün puan veriyor |
|---|---|---|---|---|---|---|---|---|---|---|
| Yalnız 2.1 (kör YIN) | sessiz oda, hoparlör kısık | %24,2 | %1,1 (%0,0) | %1,1 | %100 | 13,8 / 29,5 | 182,6 (2,4) | 178 / 92 | evet |
| Yalnız 2.1 (kör YIN) | oda, hoparlör orta | %58,4 | %19,6 (%18,7) | %1,1 | %100 | 48,0 / 61,4 | 282,8 (2,4) | 178 / 92 | evet |
| Yalnız 2.1 (kör YIN) | oda, hoparlör yüksek | %63,5 | %35,9 (%35,2) | %1,1 | %100 | 43,3 / 57,1 | 301,8 (2,4) | 178 / 92 | evet |
| Yalnız 2.1 (kör YIN) | yankılı salon, orta | %56,7 | %16,3 (%15,4) | %1,1 | %100 | 45,2 / 61,8 | 277,0 (2,4) | 178 / 92 | evet |
| Yalnız 2.1 (kör YIN) | yankılı salon, yüksek | %69,1 | %41,3 (%40,7) | %1,1 | %100 | 44,6 / 64,6 | 297,6 (2,4) | 178 / 92 | **hayır (2.9)** |
| Yalnız 2.1 (kör YIN) | gürültülü oda | %59,0 | %14,1 (%13,2) | %1,1 | %100 | 47,2 / 61,5 | 284,3 (4,4) | 178 / 92 | **hayır (2.9)** |
| Hiçbiri (kendi parti de çalıyor, kör YIN) | oda, hoparlör orta — kendi parti çalıyor | %1,7 | %38,0 (%37,4) | %1,1 | %100 | 14,1 / 27,8 | 62,9 (2,4) | 178 / 92 | evet |
| 2.1 + 2.5 (ürün) | sessiz oda, hoparlör kısık | %0,6 | %1,4 (%0,0) | %1,4 | %100 | 2,4 / 5,9 | 6,6 (2,4) | 162 / 70 | evet |
| 2.1 + 2.5 (ürün) | oda, hoparlör orta | %0,6 | %1,4 (%0,0) | %1,4 | %100 | 1,5 / 4,0 | 6,5 (2,4) | 162 / 71 | evet |
| 2.1 + 2.5 (ürün) | oda, hoparlör yüksek | %1,2 | %0,0 (%0,0) | %0,0 | %100 | 2,0 / 5,5 | 6,6 (2,4) | 161 / 70 | evet |
| 2.1 + 2.5 (ürün) | yankılı salon, orta | %1,2 | %1,4 (%0,0) | %1,4 | %100 | 1,8 / 6,0 | 6,7 (2,4) | 162 / 70 | evet |
| 2.1 + 2.5 (ürün) | yankılı salon, yüksek | %3,9 | %1,6 (%1,6) | %0,0 | %100 | 1,7 / 8,5 | 7,5 (2,4) | 155 / 64 | **hayır (2.9)** |
| 2.1 + 2.5 (ürün) | gürültülü oda | %11,6 | %1,5 (%1,5) | %0,0 | %100 | 10,0 / 24,9 | 7,5 (4,7) | 146 / 67 | **hayır (2.9)** |
| 2.1 + 2.5 (ürün) | oda, hoparlör orta — kendi parti çalıyor | %0,0 | %0,0 (%0,0) | %0,0 | %8 | 0,0 / 0,0 | 0,0 (0,0) | 15 / 0 | hayır (değerlendirilen < %50) |
| 2.1 + 2.4 | sessiz oda, hoparlör kısık | %13,5 | %1,1 (%0,0) | %1,1 | %100 | 6,5 / 25,4 | 137,8 (2,4) | 178 / 92 | evet |
| 2.1 + 2.4 | oda, hoparlör orta | %21,9 | %1,1 (%1,1) | %1,1 | %100 | 14,1 / 30,3 | 166,9 (2,4) | 178 / 92 | evet |
| 2.1 + 2.4 | oda, hoparlör yüksek | %29,2 | %8,7 (%7,7) | %1,1 | %100 | 13,4 / 41,1 | 191,5 (2,4) | 178 / 92 | evet |
| 2.1 + 2.4 | yankılı salon, orta | %14,6 | %1,1 (%1,1) | %1,1 | %100 | 11,3 / 30,4 | 141,9 (2,4) | 178 / 92 | evet |
| 2.1 + 2.4 | yankılı salon, yüksek | %28,7 | %5,4 (%5,5) | %1,1 | %100 | 20,2 / 39,8 | 198,5 (2,4) | 178 / 92 | **hayır (2.9)** |
| 2.1 + 2.4 | gürültülü oda | %20,8 | %1,1 (%1,1) | %1,1 | %100 | 12,5 / 28,6 | 168,1 (4,4) | 178 / 92 | **hayır (2.9)** |
| 2.1 + 2.4 | oda, hoparlör orta — kendi parti çalıyor | %1,7 | %4,3 (%3,3) | %1,1 | %100 | 2,5 / 12,8 | 40,2 (2,4) | 178 / 92 | evet |
| 2.1 + 2.4 + 2.5 (hepsi) | sessiz oda, hoparlör kısık | %0,6 | %0,0 (%0,0) | %0,0 | %100 | 1,7 / 5,2 | 6,8 (2,4) | 159 / 69 | evet |
| 2.1 + 2.4 + 2.5 (hepsi) | oda, hoparlör orta | %0,6 | %1,5 (%1,5) | %0,0 | %100 | 2,3 / 7,5 | 6,9 (2,4) | 161 / 68 | evet |
| 2.1 + 2.4 + 2.5 (hepsi) | oda, hoparlör yüksek | %1,3 | %1,5 (%1,5) | %0,0 | %100 | 2,8 / 12,7 | 7,0 (2,4) | 158 / 67 | evet |
| 2.1 + 2.4 + 2.5 (hepsi) | yankılı salon, orta | %1,2 | %1,4 (%0,0) | %1,4 | %100 | 1,7 / 7,5 | 6,7 (2,4) | 161 / 69 | evet |
| 2.1 + 2.4 + 2.5 (hepsi) | yankılı salon, yüksek | %2,6 | %1,6 (%1,6) | %0,0 | %100 | 2,7 / 9,3 | 7,4 (2,4) | 152 / 62 | **hayır (2.9)** |
| 2.1 + 2.4 + 2.5 (hepsi) | gürültülü oda | %8,2 | %1,6 (%1,6) | %0,0 | %100 | 10,3 / 24,9 | 7,5 (4,7) | 146 / 62 | **hayır (2.9)** |
| 2.1 + 2.4 + 2.5 (hepsi) | oda, hoparlör orta — kendi parti çalıyor | %0,0 | %0,0 (%0,0) | %0,0 | %6 | 0,0 / 0,0 | 0,0 (0,0) | 12 / 0 | hayır (değerlendirilen < %50) |

### Ürün zinciri, zorlama karışımı (4 parti × 20 tekrar)

| Koşul | Haksız ceza | Yanlışı doğru sayma: toplam (hoparlör kaynaklı) | Kulaklıkla da doğru sayılan yanlış | Kapsama | Puan farkı medyan / %95 | Cent hatası RMSE (kulaklık) | Nota (doğru / yanlış) | Ürün puan veriyor |
|---|---|---|---|---|---|---|---|---|---|
| sessiz oda, hoparlör kısık | %0,4 | %1,8 (%0,7) | %1,1 | %100 | 1,5 / 8,1 | 6,9 (2,5) | 538 / 279 | evet |
| oda, hoparlör orta | %0,6 | %2,1 (%1,1) | %1,1 | %100 | 1,3 / 6,1 | 7,1 (2,4) | 537 / 283 | evet |
| oda, hoparlör yüksek | %1,1 | %1,8 (%1,1) | %0,7 | %100 | 1,8 / 8,3 | 7,2 (2,4) | 533 / 281 | evet |
| yankılı salon, orta | %0,9 | %2,1 (%1,1) | %1,1 | %100 | 1,5 / 7,8 | 7,1 (2,5) | 534 / 282 | evet |
| yankılı salon, yüksek | %5,4 | %1,9 (%1,6) | %0,8 | %100 | 1,7 / 11,9 | 7,8 (2,5) | 502 / 257 | **hayır (2.9)** |
| gürültülü oda | %14,7 | %2,3 (%1,9) | %0,8 | %100 | 8,0 / 24,8 | 7,8 (5,2) | 475 / 265 | **hayır (2.9)** |
| oda, hoparlör orta — kendi parti çalıyor | %0,0 | %0,0 (%0,0) | %0,0 | %9 | 0,0 / 0,0 | 0,0 (0,0) | 57 / 0 | hayır (değerlendirilen < %50) |

### Ürün zinciri, gerçekçi karışım (4 parti × 20 tekrar)

| Koşul | Haksız ceza | Yanlışı doğru sayma: toplam (hoparlör kaynaklı) | Kulaklıkla da doğru sayılan yanlış | Kapsama | Puan farkı medyan / %95 | Cent hatası RMSE (kulaklık) | Nota (doğru / yanlış) | Ürün puan veriyor |
|---|---|---|---|---|---|---|---|---|---|
| sessiz oda, hoparlör kısık | %0,0 | %0,0 (%0,0) | %0,0 | %100 | 0,1 / 2,5 | 4,9 (2,4) | 912 / 117 | evet |
| oda, hoparlör orta | %0,0 | %0,0 (%0,0) | %0,0 | %100 | 0,1 / 2,5 | 4,7 (2,4) | 913 / 113 | evet |
| oda, hoparlör yüksek | %0,1 | %0,0 (%0,0) | %0,0 | %100 | 0,2 / 3,0 | 5,0 (2,4) | 912 / 113 | evet |
| yankılı salon, orta | %0,0 | %0,0 (%0,0) | %0,0 | %100 | 0,3 / 2,7 | 5,0 (2,4) | 912 / 113 | evet |
| yankılı salon, yüksek | %0,9 | %0,0 (%0,0) | %0,0 | %100 | 0,7 / 6,6 | 5,8 (2,4) | 860 / 105 | **hayır (2.9)** |
| gürültülü oda | %11,9 | %0,0 (%0,0) | %0,0 | %100 | 10,1 / 25,4 | 7,2 (3,5) | 798 / 107 | **hayır (2.9)** |
| oda, hoparlör orta — kendi parti çalıyor | %0,0 | %0,0 (%0,0) | %0,0 | %1 | 0,0 / 0,0 | 0,0 (0,0) | 9 / 0 | hayır (değerlendirilen < %50) |


## Katmanların etkisi (oda, orta ses)

- **Hiçbiri** (kendi parti de hoparlörde, kör YIN): yanlış notaların %38'i doğru sayılıyor; korist hoparlördeki
  kendi partisinin perdesini "söylemiş" sayılıyor.
- **Yalnız 2.1:** kendi parti susunca kör YIN öbür partilerin perdesini koristinki sanıyor: haksız ceza %58.
- **+ 2.4 yankı silici:** haksız cezayı %58'den %22'ye indiriyor, yeterli değil.
- **+ 2.5 hedefi bilen perde:** haksız ceza %0,6, hoparlör kaynaklı yanlışı doğru sayma %0, puan farkı
  1,5 / 4,0. Ürüne giren zincir bu.
- **2.4 + 2.5 birlikte:** 2.5'e göre iyileştirmiyor; yüksek seste puan farkı %95'i 5,5'ten 12,7'ye çıkıyor
  (yankı silicinin artığı kanıt eşiğini şaşırtıyor). Bu yüzden 2.4 ürüne bağlanmadı.

## Hedefin tutmadığı yerler (2.9)

| Koşul | Ne tutmuyor | Uygulama ne yapıyor |
|---|---|---|
| Gürültülü ortam (kalibrasyonda taban > −45 dBFS) | haksız ceza %12–15, puan farkı %95 ~25 | puan yok: "Ortam gürültülü: puan için kulaklık tak" |
| Yankılı salon + yüksek ses (bozulma > −42 dB ve RT60 > 1 sn) | haksız ceza %1–5, puan farkı %95 6,6–11,9 | puan yok: "Ses yüksek ve oda yankılı: puan için sesi kıs ya da kulaklık tak" |
| Notaların çoğu çalan partilerle unison/oktav | değerlendirilen < %50 | puan yok: "… puan için kulaklık tak" |
| Söylerken ses yolu değişti | kalibrasyon geçersiz | puan yok: "Ses yolu değişti: puan için baştan başlat" |
| Zorlama karışımı (notaların ~%60'ı hatalı/sınırda) | yanlışı doğru sayma %1,8–2,1; puan farkı %95 6–8; yüksek seste haksız ceza %1,1 | puan verilir (aşağıda neden) |

Zorlama karışımındaki fazlalığın nedeni: puanlamanın **akort kayması affı** (son ±6 sn'deki ±60 cent içindeki
ölçümlerin medyanı, en çok 45 cent). Çok sayıda +50 centlik nota bu medyanı kaydırınca +90 centlik bir nota "akort
kaymasına göre" doğru sayılıyor. Kulaklıkla da aynı olay oluyor (tablodaki "kulaklıkla da" sütunu, %0,7–1,1);
hoparlörde unison notalar değerlendirilmediği için medyan daha az ölçümden çıkıyor ve fark biraz büyüyor. Gerçek
bir koristte (gerçekçi karışım) bu durum görülmedi: yanlışı doğru sayma %0. Bu, kulaklık modunu da etkileyen bir
puanlama kuralı; değiştirmek Ekrem'in kararını gerektirir (SONRAKI-ADIMLAR).

Denenen ve geri alınanlar (3 deneme):
1. Arama bandını ±130'dan ±170 cent'e genişletmek: hedefe doğru çekilme azaldı ama haksız ceza %0,6 → %6,8.
2. ±1 yarım ses adaylarını ayrıca sınamak: cent hatası 6,5 → 3,2'ye indi, ama yanlışı doğru sayma %1,4 → %3,8 ve
   puan farkı %95 4,0 → 8,8 (yarım ses hataları artık doğru ölçülünce akort affı onları daha sık kurtarıyor).
3. Aday eşiğini daraltmak: değişiklik yok.

Daha önce denenip ölçülerek bırakılanlar: gürültüye göre bütünlük eşiği, "tutarsız kare → bilinmiyor", ortalama
yerine medyan (medyan kaldı).

## Gerçek cihaz testi (2.7e)

- Test dosyası: `docs/cihaz-testi/test-koristi-soprano.wav` (Isınma Korali, Soprano; 11 doğru, 3 yanlış nota,
  yerleri sabit) ve beklenen tablo `docs/cihaz-testi/beklenen.md`. Üretim:
  `CIHAZ_TESTI_URET=1 ./gradlew :core:jvmTest --tests '*CihazTestiDosyasi*'`.
- Adımlar: `docs/CIHAZ-KONTROL.md` D1–D9 (iki telefon; ses düzeyleri; yankılı oda; kulaklık; ses yolu değişimi;
  gürültülü ortam; orta seviye cihaz).
- Sonuç ekranında **Nota nota ayrıntıyı dışa aktar (CSV)**: her nota için değerlendirildi / puan; ilk satırda
  kalibrasyon (gecikme, ERL, RT60, bozulma, gürültü, kulaklık) ve işlemci yükü ile cihaz modeli. Ses kaydı içermez.
  Ekrem'in sonuçları gelince eşikler (kanıt 10 dB, taban 15 dB, puan yok sınırları) gerçek veriye göre ayarlanacak.

## Performans (2.8)

| Ortam | İşlem süresi / ses süresi |
|---|---|
| JVM (test makinesi), 60 sn ses | 0,006 |
| Android emülatör (CI, x86_64) | 0,019 |
| Web, Chromium (test makinesi, Playwright) | 0,06 |
| Samsung S25+ ve orta seviye Android | cihaz testinde CSV'ye kendiliğinden yazılır (D4, D9) |

Ortak mantık KMP çekirdeğinde (`core/.../hoparlor`), Android ve web aynı kodu kullanıyor. Web'de mikrofon
AudioWorklet'le yakalanıyor, değerlendirme sayfa iş parçacığında çalışıyor (K-017).

## Yankı silici (2.4), K-022 ayarlarıyla yeniden ölçüm (01.12.2026, GOREV-3-EK §4.3)

Sentetik deney, gerçekçi dağılım, 6 koşul, hoparlör modunda sert sınır eğrisi; "2.5 hedefli" ile "2.4 + 2.5":

| Koşul | 2.5: haksız / yanlışı doğru / puan farkı %95 | 2.4 + 2.5: haksız / yanlışı doğru / puan farkı %95 | Puan veriliyor mu |
|---|---|---|---|
| sessiz oda, kısık | %0 / %0 / 3,0 | %0 / %0 / 2,9 | evet |
| oda, orta | %0 / %0 / 4,2 | %0 / %0 / 4,7 | evet |
| oda, yüksek | %0 / %0 / 4,2 | %0 / %0 / 4,0 | evet |
| yankılı salon, orta | %0 / %0 / 4,3 | %0 / %0 / 2,7 | evet |
| yankılı salon, yüksek | %0 / %0 / 2,4 | %0 / %0 / 3,9 | hayır (iki zincirde de) |
| gürültülü oda | %0 / %0 / 1,6 | %0,4 / %0 / 2,3 | hayır (iki zincirde de) |

Sonuç: yankı silici puan verilebilen koşul sayısını artırmıyor (puan verme kararı kalibrasyondan) ve gürültülü odada haksız cezayı biraz artırıyor. Uygulamaya bağlanmadı; kod deneysel olarak kalıyor (K-017 geçerli).
