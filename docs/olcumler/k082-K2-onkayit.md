# K-082 K2 — Kontrol eşlik kapısı yanlış alarmı, ikinci tur: ön-kayıt (aday ölçümünden ÖNCE commit edilir)

Tarih: 07.12.2026. Dal `k082-K2` (taban `ccr-c625953d-t56843` 86bb3e7). Önceki tur: `k082-K-onkayit.md`, `k082-K-sonuc.md`
(K1–K4, F tutmadı; Y-170…Y-174). Bu belge §1'deki etiket denetiminden (teşhis, ölçüt değil) SONRA, §3'teki adayların eğitim
ve dış yarıda herhangi bir ölçümünden ÖNCE yazıldı. Değişirse tarihli Ek; eski satır silinmez.

## 1. Etiket denetimi (teşhis; yapıldı, sonuç aşağıda)

Soru: teşhisin "yalnız kendi ses" saydığı 5 gerçek tek partili kayıtta koristten başka ses var mı? Araçlar (git dışı döküm):
`EslikEtiketDenetimTest` (`ESLIK_ETIKET`; nota kayıt zamanına [KayitAnalizi.analiz] ile, hakemin kullandığı hiza),
önceki turun spektral tepe dökümü (`EslikKapisiDokumTest`), `scripts/k082_k2.py etiket|atif`.

**(a) Sus aralıkları.** Hedef partinin iç susları (ardışık notalar arası boşluk ≥ 0,8 sn, iki uçtan 0,15 sn kırpılmış).
Sesli = SwiftF0 karesi (Kontrol'ün kendi çıkarımı). dB: 40 ms RMS, nota çekirdeklerinin ortanca düzeyine göre.

| Kayıt | Sus (adet / sn) | Susta sesli kare | Susta düzey (ortanca / %90) | Öbür partiler susta yazılı | Sesli sus karesinin perdesi |
|---|---|---|---|---|---|
| Bisiklet Bass_yeni | 3 / 2,9 | %69 | −21 / −3 dB | %22 | %94 hedefin komşu notası (kuyruk / erken giriş), %6 öbür parti |
| J'entends soprano-tenor | 3 / 14,5 | %50 | −17 / −12 dB | %92 | **%86 öbür partinin o anki yazılı perdesi** (perde sınıfı ±60 c) |
| Kızılcık Alto | 0 / 0 | — | — | — | (partide ≥ 0,8 sn sus yok) |
| Kızılcık Soprano | 1 / 0,5 | %94 | −18 / −14 dB | %0 | %94 hedefin komşu notası |
| Kızılcıklar Bass | 2 / 1,3 | %20 | −17 / −13 dB | %0 | ne öbür parti ne komşu |

**(b) Şarkı sürerken yabancı tepelerin kaynağı.** Tabanın (EslikAlgisi tur 3) yabancı saydığı tepelerin, öbür partilerin O
ANDA yazılı notalarının harmoniğine (h ≤ 10, ±70 c) düşme payı; iki şans denetimi: öbür partiler ±1/±2 yarım ses kaydırılmış
(perde şansı) ve ±2/±3 sn kaydırılmış (zaman şansı; aynı tonda, başka akor). "f0/2 dışı": f0/2'nin tek katları (alt
harmonik ailesi) çıkarılmış. Yalnız hedef partinin yazılı notası sürerken.

| Kayıt (etiket) | Yabancı tepe öbür partiyle açıklanan | Perde şansı | Zaman şansı | f0/2 dışı: açıklanan / zaman şansı | f0/2 tek kat payı |
|---|---|---|---|---|---|
| Bisiklet Bass_yeni (kendi) | %91,6 | %35,4 | %54,3 | %88,2 / %46,3 | %58,6 |
| J'entends soprano-tenor (kendi) | %79,5 | %35,6 | %59,9 | %76,7 / %58,0 | %17,0 |
| Kızılcık Alto (kendi) | %91,6 | %57,8 | %67,0 | %90,0 / %62,0 | %30,1 |
| Kızılcık Soprano (kendi) | %89,5 | %55,6 | %67,0 | %88,1 / %63,1 | %24,8 |
| Kızılcıklar Bass (kendi) | %68,5 | %41,8 | %46,0 | %61,5 / %42,2 | %55,6 |
| Bisiklet Alto/Mezzo/Soprano (tutti) | %95–97 | %41–47 | %66–71 | %95–97 / %64–69 | %22–26 |
| J'entends Alto_Bas (iki parti) | %55,8 | %33,1 | %47,4 | %49,3 / %43,8 | %21,8 |
| jentends_le_moulin (parti + piyano) | %66,6 | %39,6 | %61,4 | %60,3 / %56,6 | %35,9 |

Karenin İKİNCİ en güçlü yabancı tepesinin kare tepesine göre düzeyi (çok perdeli karar bu tepeye bağlı; pay = o düzeyin
üstünde ≥ 2 yabancı tepeli kare payı; 40 dB taban puanıdır):

| Kayıt | −10 dB | −15 dB | −20 dB | −25 dB | −30 dB | −40 dB (taban) |
|---|---|---|---|---|---|---|
| Bisiklet Bass_yeni | 0,003 | 0,019 | 0,076 | 0,214 | 0,376 | 0,566 |
| J'entends soprano-tenor | 0,069 | 0,139 | 0,212 | 0,311 | 0,429 | 0,569 |
| Kızılcık Alto | 0,029 | 0,119 | 0,261 | 0,338 | 0,385 | 0,406 |
| Kızılcık Soprano | 0,099 | 0,220 | 0,312 | 0,371 | 0,400 | 0,413 |
| Kızılcıklar Bass | 0,017 | 0,047 | 0,075 | 0,086 | 0,092 | 0,095 |
| Bisiklet tutti (3) | 0,13–0,14 | 0,35–0,53 | 0,69–0,76 | 0,81–0,85 | 0,83–0,87 | 0,84–0,88 |
| J'entends Alto_Bas | 0,130 | 0,311 | 0,479 | 0,576 | 0,627 | 0,659 |
| jentends_le_moulin (piyano) | 0,232 | 0,383 | 0,460 | 0,498 | 0,527 | 0,543 |

**Denetim kararı (kayıt başına):**
- **J'entends soprano-tenor: çok sesli (etiket yanlış).** Susların %92'sinde öbür parti yazılı ve sesli sus karelerinin %86'sı
  öbür partinin perdesinde; şarkı sürerken de yabancı tepeler öbür partiyi iki şansın üstünde izliyor; adı da iki parti diyor.
- **Kızılcık Alto, Kızılcık Soprano: arka planda öbür partiler belirgin (etiket yanlış).** Yabancı tepelerin %90'ı öbür
  partilerin o anki notasında (zaman şansı %62–63, perde şansı %56–58); ikinci yabancı tepe −15 dB içinde karelerin %12–22'sinde
  (piyanolu kayıtta %38). `ArkaPlanOrani` 0,28 / 0,48 (önceki tur). Sus kanıtı yok (partide uzun sus yok).
- **Bisiklet Bass_yeni: öbür partiler duyuluyor ama ZAYIF.** Açıklama %88 (zaman şansı %46): başka partiler kesin var; ama
  ikinci yabancı tepe −20 dB içinde karelerin yalnız %7,6'sında; susları sessiz (ortanca −21 dB) ve sesli sus kareleri kendi
  komşu notası. Kulaklık sızıntısı ya da uzak hoparlör düzeyi. Yabancı tepelerin %59'u f0/2 tek katları (alt harmonik).
- **Kızılcıklar Bass: büyük ölçüde kendi ses.** Yabancı tepe az (taban 0,094, eşik 0,08'in hemen üstü); açıklama %62 (şans
  %42), susları sessiz.

Sonuç: 5 kaydın 3'ünde koristten başka ses kapının görmesi gereken düzeyde var (kapı doğru); 2'si (Bisiklet Bass,
Kızılcıklar Bass) "kendi ses + zayıf arka plan". K-081 kulaklıklı kaydı değerlendirir: kulaklık sızıntısı düzeyindeki zayıf
arka plan "eşlik" sayılmamalıdır. **Uyarı (yansızlık):** −10…−40 dB tablosu gerçek kayıtlarda adaylardan önce görüldü; S2'nin
düzeyi bu yüzden gerçek satırda yansız sınanamaz. Seçim yalnız eğitimde yapılır (aşağıda); gerçek satır yalnız raporlanır
ve "gerçek kazanır" kuralıyla veto eder.

## 2. Satırlar ve ölçütler (önceki K ile aynı, gevşetme yok)

| Satır | Kayıtlar | Ölçüt |
|---|---|---|
| R-v3 eşliksiz, R-v3 kulaklık (dökümden; ham veri diskte yok) | eğitim / dış | yanlış alarm ≤ %5, HER satırda |
| İD-v1 kendi ses (Bas ayrı satır; Bas = parti grubu Bas) | eğitim / dışarıda | yanlış alarm ≤ %5 (Bas dahil her satır) |
| R-v3 hoparlörden eşlik (`refustu`) | eğitim / dış | yakalama tabandan düşmez (eğitim 63/63, dış 77/77) |
| R-v3 `susar`, İD-v1 eşlikli | | raporlanır; tabandan düşmez |
| **Gerçek kendi ses (denetimle)** | Bisiklet Bass_yeni, Kızılcıklar Bass | **yanlış alarm 0/2** |
| Gerçek, etiket denetimi "başka parti belirgin" | J'entends soprano-tenor, Kızılcık Alto, Kızılcık Soprano | ayrı satır; işaretlenmesi yanlış alarm DEĞİL; raporlanır |
| Gerçek çok ses | öbür 5 | yakalama 5/5 gerilemez |
| Değerlendirilemeyen (puan NaN) | her satır | ≤ %10 ve tabandan artmaz |

Önceki turun 0/5 ölçütü denetimle 0/2'ye iner; bu ölçüt gevşetmesi değil etiket düzeltmesidir (3 kayıt ölçülmüş kanıtla
çok sesli). Ekrem bu 3 kaydın gerçekten eşliksiz alındığını söylerse denetim yanlış demektir: o zaman önceki 0/5 geçerli.

## 3. Adaylar (en çok 3; hedef notaya ve yazılı partinin PERDESİNE bakmaz, Y-1/Y-44)

Ortak kayıt puanı eşik ızgarası: {0,04; 0,06; 0,08; 0,10; 0,12; 0,15; 0,20; 0,25; 0,30}.

- **S1 — sus kanıtı (kayıt düzeyi, önerilen yön):** taban puan eşiği aşsa da partinin yazılı sus aralıkları (Kontrol'ün
  bükmesiyle kayıt zamanına taşınmış; ≥ 0,8 sn boşluk, uçlardan 0,15 sn kırpılmış) toplam ≥ T sn ve oradaki SwiftF0 sesli kare
  payı < V ise kayıt "kendi ses" sayılır (değerlendirilir). T ∈ {1, 2} sn, V ∈ {0,2; 0,4}; taban eşiği 0,08 sabit. Sus yoksa
  kanıt yok → taban kararı. Y-1 tartışması: sus aralığı notanın ZAMANINI kullanır, PERDESİNİ değil; hedef perdeye bakıp "ses
  yoksa ölçme" yapılmaz, tersine korist susarken ses varsa bu korist dışı kaynağın kanıtıdır (eşlik susmaz, korist susar).
  Bedeli: korist sus yerinde söylerse (erken giriş) "eşlik" sanılabilir; bu gri olur, kırmızı değil (R-3).
  **Ölçülebilirlik:** R-v3'ün ham verisi ve notası diskte yok (yalnız önceki tur dökümü); S1 yalnız İD-v1 (planlı yazılı
  zaman `plan_bas/plan_son`, ürün bükmesinin kâhin yaklaşığı: iyimser) ve gerçek kayıtta ölçülür. Hoparlör yakalaması
  ölçülemediği için S1 bu turda SEÇİLEMEZ; yalnız raporlanır. Denetim tablosuna göre beklenti: gerçekte hiçbir kaydı
  kurtarmaz (Kızılcık'ta sus yok, soprano-tenor'un susu öbür partiyle dolu).
- **S2 — düzey kapısı (baskınlık):** yabancı tepe yalnız kare tepesinden en çok L dB aşağıdaysa sayılır (taban 40 dB);
  L ∈ {15, 20, 25}. Gerekçe: K-081 kulaklıklı kaydı değerlendirir; kulaklık sızıntısı / uzak arka plan korist sesinin çok
  altındadır ve SwiftF0 koristin perdesini izler. Hoparlörden eşlik koristle yarışacak düzeydedir. Y-47 farkı: enerji payı
  ortalaması değil, kare payı kalır; yalnız tepe tanımının alt sınırı değişir (tur 1'den beri hiç ölçülmedi).
- **S3 — belirginlik kapısı:** yabancı tepe yerel ortancadan ≥ B dB yüksekse sayılır (taban 12); B ∈ {15, 18, 21}, L = 40.
  Gerekçe: zayıf/geniş bantlı arka plan tepesi yerel tabandan az sivrilir. K1 (Y-170, kayıt ortancasına göre durağan
  taban) farkı: karşılaştırma kaydın uzun süreli ortancasına değil, aynı karenin ±20 kutu komşuluğuna (tabanın kendi ölçüsü)
  ve eşiği yükseltmektir.

Birleşim yok (3 aday sınırı).

## 4. Seçim kuralı ve bölme (önceki turla aynı)

- Parametre + eşik YALNIZ eğitim yarısında (R-v3 dev-eğitim + dev-ek-eğitim, İD-v1 eğitim): kendi-ses ölçütlerini (R-v3
  eşliksiz, kulaklık, İD-v1 kendi, İD-v1 Bas) ve hoparlör yakalamasını (63/63) tutanlar arasında R-v3 hoparlör yakalaması en
  yüksek; eşitlikte İD-v1 kendi yanlış alarmı en düşük; sonra eşik 0,08'e en yakın.
- Dış yarı (R-v3 dev-dış + dev-ek-dış, İD-v1 dışarıda) aday başına seçilen ayarda BİR kez. Test kümeleri açılmaz.
- Gerçek satır seçimde kullanılmaz; seçilen ayarda bir kez raporlanır; "gerçek kendi ses 0/2" ya da "gerçek çok ses 5/5"
  tutmazsa aday seçilmez (gerçek kazanır).
- Tutan aday `EslikAlgisi` içinde VARSAYILAN KAPALI bayrağa (`KontrolAyari`/motor ayarı) girer; kapalıyken bit bit aynı
  (test). Tutmayan aday YASAKLI Y-220…Y-229.
- Ölçüm: önceki turun dökümü (774 kayıt + gerçek 10; tepe dökümü 6 dB / 50 dB gevşek, S2 ve S3'ün bütün ayarları içinde) ve
  Python yeniden üretimi (taban |Kotlin − Python| ≤ 0,005, önceki tur). S1 için İD-v1 `etiket.json` planlı zamanları.
