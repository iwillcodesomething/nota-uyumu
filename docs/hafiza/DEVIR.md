# Devir notu

Oturum bitiminde güncellenir (CLAUDE.md "Oturum bitişi"). Biçim: YOL-HARITASI Bölüm A.3. Son güncelleme: 03.12.2026 22:20 (İstanbul).

## Şu an ne yapılıyor

- Etkin görev: **v4.1 = EK3 + EK2 + Görev 7 + Ek 1** (K-036, K-038, K-040). Sıra: X0 → X1 → X2 (E3 dahil) → X3 → X4 → E4,
  sonra v4.1'in kalanı → v4.2 → v4.3.
- **Bitti ve birleşti (bu dal):** E1, E2 (kısmen), X0 ("Bu sonuç yanlış" + yerel hata paketi), X1 (kayıt başına silme +
  Geri al), E4 (Dinle kilit ekranı/bildirim, Söyle önplan servisi + parça parça kayıt, OMR WorkManager, web Media
  Session; f501743), X3 (a)(b) (alt partiler S1/S2…B1/B2, akordan çıkarma ve öneri sentetikte %100; 0228482).
  Son önizleme **v4.1.0-deneme.294** (5db20fe; X0, X1 + eser silme düzeltmesi, E4, X3): CI tam yeşil, Ekrem'e not verildi.
- **X1 açığı (Ekrem, 03.12 akşam):** Android "Eseri sil" en iyi sonuçları da siliyordu (veri kaybı). a857897: eser çöpe
  taşınır, 10 sn Geri al; sonuçlar ve son parti hiç silinmez; aynı MusicXML yeniden eklenince SHA-256 ile yeni esere geçer
  (kayıttan/OMR'den gelen eserde geçmez, sonuç yine saklıdır). EserSilmeTest (5) CI'da geçti. Lint iki hatası (E4 kodu:
  bildirim izni, media3 SessionError) giderildi; CI artık bütün lint hatalarını yazar.
  Web'de eser silme sonuçlara dokunmuyor (db.ts eserSil yalnız eser kaydını siler; 'en-iyi' kalır).
- **K-040 (Ekrem, 03.12 akşam):** X2 hedefi aynı (TV, konuşma, bağırma, müzik, başka melodi, arkadaki partiler puanlanmaz);
  "yanımda aynı partiyi söyleyen" kapsam dışı (KulliyatX2Test'ten çıktı); kişisel ses imzası/tanıma kaydı yok (Y-21).
  M-X2.1 önce (deneme.271 zinciri, K-040 kapsamı): %23,6, hedef ≤ %1.
- **X2.3:** SwiftF0 (MIT, 135 KB) ham perde izleyici olarak YIN'den her senaryoda iyi (temiz RPA %96,5 / %75,9; konuşma
  5 dB %82,6 / %42,3). Saf Kotlin aktarımı alt ajanda (altın test ONNX'e karşı); zincire bağlama ana oturumda.
- **CI:** Robolectric jar önbelleği + ağ hatasında yeniden deneme eklendi (862136f); lisans denetimi çevrimdışı FAILED
  durumunda ağdan yeniden çözüyor (30af535); web: çalışma başlarken gizlenen sayfa artık kaçmıyor (a7c12c9), Media
  Session testi WebKit'te prototipte sarılıyor. Son tam yeşil CI bekleniyor (Robolectric'in hepsi ilk kez önbellekle).
- Ortam: Android SDK `/opt/android-sdk`; WebKit kurulamıyor (cdn.playwright.dev engelli) → iphone projesi yalnız CI'da;
  `testdata-ozel/ses` (gerçek kayıtlar) bu kapta YOK; WeSpeaker modelleri `testdata-ozel/modeller/` (yalnız kayıt için).

## Açık hipotezler

- X2.1 kök nedenleri (dev 93 parça): YIN_UZAK (YIN yabancı perdeyi koristin yanlış perdesi sayıyor) ~%60, HEDEFLI_BULDU
  %10–23, YIN_KABUL %16–28; konuşma/TV'de dizilerin çoğu < 150 ms. Beklenti: SwiftF0 güveni + kısa ses elemesi +
  düzey/yakınlık + yüksek bant harmonikliği birlikte (hedefe bakmayan kapı, K-040 madde 2) YIN_UZAK ve kısa dizileri
  keser. Tek başına düzey, uzaklık, gömme %33–99 geçiriyor (PROGRESS X2.2) → birleşim şart; ölçülmedi.
- Kızılcık Bas haksız ceza (%7,0) ve değerlendirilemeyen (%10,6) büyük ölçüde arkadaki öbür partilerden; nota bilgili
  perde ayırma (K-040 madde 3) ve X4 bunu düşürebilir. E2'nin T1'e etkisi 0 çıktı.
- Kontur denetimi (F-c) kısa birimde yakalamayı düşürüyor (28'in 15'i, %53,6; hedef ≥ %95): eşikler (50/80 c) ve komşu
  seçimi yeniden ele alınmalı, gerekirse F-c YASAKLI'ya.

## Sıradaki 3 adım

1. #8 (KulliyatPuanTest dev, SwiftF0) bitince puan önce/sonra tablosunu PROGRESS'e yaz (X2 önce/sonra tablosu yazıldı:
   SwiftF0 korist söylerken her ölçütte önde, M-X2.1 %23,6 → %35,9 kötü). Varsayılan perde kaynağı YIN kalır.
2. Kare kapısı (madde 2) keşfi: korist %95 kalırken yabancı en az %55 geçiyor (PROGRESS) → tek başına yetmez. Madde 3
   (nota bilgili ayırma) ve kapıyı SwiftF0 ile birlikte dene; tutmazsa gerekçeli ENGEL (madde 4).
3. Kulliyat testlerini parçalara göre 4 çekirdeğe dağıt (SwiftF0 ölçümü 90 dk sürdü). Sonra A3–A5 yamaları (aşağıda).

## Takvim (İstanbul saati; günde bir ~5 sa 15 dk limit duraklaması varsayıldı)

| İş | Ajan saati | Tahmini bitiş |
|---|---|---|
| CI yeşil + önizleme (X0, X1, E4, X3) + Ekrem notu | 1 | 3 Aralık gece |
| X2: SwiftF0 bağlama + ölçüm | 3–4 | 4 Aralık öğle |
| X2: kare kapısı (madde 2) + ölçüm; gerekirse madde 3 | 6–8 | 5 Aralık |
| A3–A5 yamalarının birleştirilmesi (`devir-yamalari/g7-a3-a5`, çakışma GercekPuanTest/olcum_topla) + yeniden ölçüm | 3–4 | 5 Aralık (X2 ölçümleriyle aynı kuyrukta) |
| X3 (c) + X4 (A, B, C) | 12–18 | 7 Aralık |
| v4.1'in kalanı (A1/A2 yeniden ölçüm, test kümesi bir kez, tam ölçüm, PR, v4.N) | 6–8 | 8 Aralık |
| v4.2 (Görev 7 §5–6) | 16–20 | 10 Aralık |
| v4.3 (Görev 7 §7) | 8–10 | 11 Aralık |

## Dikkat

- **Birleştirilmemiş iş:** G7 A3–A5 alt ajanının 5 commit'i (yerel hizalama, nota bilgili NMF, hece çukuru, K-031)
  `docs/hafiza/devir-yamalari/g7-a3-a5/*.patch` olarak saklandı (dal yalnız eski kapta vardı). Uygulama:
  `git am docs/hafiza/devir-yamalari/g7-a3-a5/*.patch`; GercekPuanTest.kt ve olcum_topla.py'de çakışma beklenir. Ölçümleri
  yeniden koşulacak.
- **Ölçüm durumu:** kuyruk #13'ün kök nedeni (`kulliyat_nota._yazim`: bemollü tonda natürel perde) 2af5acb'de düzeldi;
  külliyat bu kapta yeniden üretildi (kuyruk #1) ve dev ölçümü yeniden koştu (#2; eski #14'ün yerine geçer). X2 külliyatı
  SURUM 2 (K-040): eski kapta kalan `sus_ayni.wav`/`tanima.wav` yeniden üretimde silinir; KulliyatX2Test zaten atlar.
  #7 OMR 24 sayfa bellek ölçümü makine meşgulken alındı (süre geçersiz; bellek sayısı tek sürece ait).
- OMR belleği 544 MB (hedef ≤ 300 MB) **gerekçeli ENGEL olarak kabul** (K-038). Kızılcık Bas haksız ceza ve hata
  yakalama X2 ve X4'ten sonra yeniden ölçülür; ENGEL ancak o zaman yazılır.
- Ölçümler `SKOR_DIZIN=skor-g3j` ister (eski `cikti/skor` önbelleği bozuk eşleme verir).
- `./gradlew --stop` asla; ağır ölçüm yalnız kuyruktan (`python3 scripts/olcum_kuyrugu.py calistir` ana kopyadan, tek).
  Kuyruk PROGRESS.md'deki bloğu her işte yazar; commit'e dahil et.
- Gönderim ana kopyadan (pre-push kancası jvmTest + jsTest; geçici worktree'de homr modelleri olmadığından 2 test düşer).
- testdata-ozel asla commit edilmez; test kümesi kilometre taşı başına bir kez (`kulliyat_olc.py --kume test`).
- Model eklenebilir (K-037): lisans (AGPL uyumu), cihazda süre ve bellek ölçülüp yazılır; model APK içinde gelir.

## Ekrem'den beklenen

- Yeni önizleme çıkınca telefonda deneme ve yanlış bulunan sonuçlar için "Bu sonuç yanlış" paketlerini WhatsApp/Drive
  ile gönderme (testdata-ozel/saha/'ya konur, commit edilmez). Ses imzası için kayıt istenmiyor (K-040).
- Varsa Tenor 1 / Tenor 2 (ya da S1/S2, A1/A2, B1/B2) ayrı kayıtları (X3 için).
- Bekleyen karar yok.
