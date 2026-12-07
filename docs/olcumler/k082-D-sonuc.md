# K-082 yöntem D sonucu: canlı gösterge (07.12.2026)

Ön-kayıt ve ekleri: `docs/olcumler/k082-D-onkayit.md` (§1–5, EK 1–3; hepsi ilgili ölçümden önce commit edildi).
Kod: dal `k082-D`. Ölçüm testi `CanliAlgisalOlcumTest` (yalnız `CANLI_D` ile), sayım `scripts/k082_d_olc.py`.
Test kümesi koşulmadı. Dışarıda tutulan yarı bir kez koşuldu (iki aday önceden sabit).

## Ekrem için özet

1. Bugünkü canlı gösterge doğru söyleyişte dakikada 70–150 kez kırmızı yanıp sönüyor. Yeni zincirle (SwiftF0 + 150 ms
   algısal perde + 250 ms histerezis) bu, dışarıda tutulan yarıda sentetikte 3,3'e, gerçek kayıtta 1,5'e indi.
2. Hedef (en çok 1/dk) TUTMADI: sentetikte 3,3/dk, Bas'ta 8,1/dk. Bu yüzden yeni gösterge varsayılan değil; yalnız
   "Deneysel: yeni canlı gösterge" anahtarıyla açılıyor.
3. Bedeli: kırmızı yaklaşık yarım saniye geç yanıyor (bugün 45 ms) ve kısa hata notaları canlıda kırmızı olmuyor.
   400 ms'den uzun hata notalarını gösterme %89,5 → %86,4; bütün hata notalarında %88,8 → %61,7. Kesin sonuç değişmiyor.
4. Canlı renk ile Söyle sonucu arasındaki çelişki (canlıda kırmızı, sonuçta değil) %57–60 → %2–3.
5. Yanıp sönmeyi 1–2/dk'ya indiren ek kurallar (geçiş payı, oktav histerezisi) hata göstermeyi %62–74'e düşürdü; alınmadı.
6. Telefonda gerçek zamanlı yetişip yetişmediği henüz ölçülmedi (bilgisayarda işlem yükü gerçek zamanın %13'ü).

## Dışarıda tutulan yarı (karar satırları)

Bugünkü ürün = `YIN/taban`. Ürün adayı = `SW/W150-X50-O0-H250`. Kural adayı = `SWK/W150-H250-G300-K500`.
Sentetik: insan-dogrusu-v1 dışarıda (54 kayıt / 27 eser, 26,4 dk). Gerçek: Bisiklet Bass_yeni + J'entends soprano-tenor
(4,5 dk). Gri = doğru notaların karelerinde ölçümsüz kare payı. Gecikme = girdi akış gecikmesi + ilk kırmızıya kadar süre.

| Satır | Ölçü | Bugünkü ürün | Ürün adayı | Kural adayı |
|---|---|---:|---:|---:|
| Sentetik | Yanıp sönme/dk (hedef ≤ 1) | 70,5 | **3,3** | 2,2 |
| Sentetik | ≥ 200 ms sürenler/dk | 8,4 | 0,9 | 0,5 |
| Sentetik, Bas | Yanıp sönme/dk | 56,4 | **8,1** | 5,1 |
| Gerçek | Yanıp sönme/dk | 70,9 | **1,5** | 0,4 |
| Gerçek, Bas | Yanıp sönme/dk | 27,0 | 0,4 | 0,0 |
| Sentetik | Gri | %10,7 | %5,2 | %20,1 |
| Gerçek | Gri | %3,8 | %0,6 | %7,0 |
| Sentetik | ≥ 400 ms hata notasını gösterme | %89,5 | %86,4 | %61,8 |
| Sentetik | Bütün hata notalarını gösterme | %88,8 | %61,7 | %42,3 |
| Sentetik | Oktav hatası (≥ 400 ms) | %90,9 | %100 | %47,7 |
| Sentetik | Yarım ses (≥ 400 ms) | %100 | %95,1 | %78,7 |
| Sentetik | Toplam gecikme, ortanca / p90 | 45 / 137 ms | 520 / 624 ms | 562 / 846 ms |
| Sentetik | Çelişki: canlı kırmızı, sonuç değil (doğru nota) | %57,2 | %2,9 | %1,7 |
| Gerçek | Çelişki: canlı kırmızı, sonuç değil (doğru nota) | %60,5 | %1,6 | %0,0 |
| Sentetik | Hata notası: sonuç kırmızı, canlıda hiç kırmızı yok | %4,1 | %26,3 | %39,8 |
| JVM | İşlem süresi / ses süresi | 0,009 | 0,133 | 0,105 |

**Karar (ön-kayıt E1.3 / E3.2):** kural adayı sentetik dışta 2,2/dk (> 1) ve gösterme %61,8 (< %90) → **DoD tutmadı**;
Y-150. Ürün adayı da DoD'yi tutmuyor (3,3/dk; Bas 8,1/dk); bayrak varsayılan KAPALI kalır (`ScoringSettings.canliAlgisal
= null`, `PracticePrefs.yeniCanliGosterge = false`). Varsayılan yapma kararı Ekrem'in.

Aynı gösterge bugünkü YIN girdisiyle (`YIN/W150-X50-O0-H250`): 7,5/dk sentetik, 1,1/dk gerçek, gösterme %76,8. Kazancın
büyük kısmı SwiftF0 girdisinden geliyor; web'de (SwiftF0 girdisi bağlı değil) yalnız bu satır geçerli olur.

## Eğitim yarısı (seçim)

| Satır | Bugünkü ürün | Ürün adayı | Kural adayı |
|---|---:|---:|---:|
| Sentetik yanıp sönme/dk (Bas) | 79,3 (47,9) | 2,61 (3,62) | 1,59 (2,07) |
| Gerçek yanıp sönme/dk (Bas) | 151 (179) | 2,17 (4,9) | 1,34 (3,92) |
| ≥ 400 ms hata gösterme / oktav | %87,5 / %94,9 | %84,7 / %96,9 | %63,7 / %52 |
| Toplam gecikme ortancası | 45 ms | 518 ms | 553 ms |
| Çelişki (a), sentetik / gerçek | %57,7 / %58,9 | %2,0 / %0,7 | %1,0 / %0,5 |

44 aday × 3 girdinin hiçbiri eğitimde ≤ 1/dk'yı tutmadı. Düzeltme öncesi ilk ölçüm (yanlış zaman çizelgesi) EK 2 E2.1'de.

## Ne denendi, ne tuttu

- **Tuttu (kısmen):** SwiftF0 girdisi + sabitlenme öncesi kırmızı yok + 150 ms ortanca pencere + 250 ms histerezis:
  yanıp sönme 20–50 kat az, hata gösterme 3 puan içinde; ≤ 1/dk değil.
- **Tutmadı → YASAKLI:** Y-150 (kural adayı: nedensel X2 kapısı + geçiş payı 300 ms + oktav histerezisi 500 ms),
  Y-151 (canlıda X2 kapısının nedensel PENCERE karşılığı: gri %5 → %20, yanıp sönmeye katkısı yok),
  Y-152 (göstergenin 500 ms çoğunluk oktav katlaması O1: O0'dan iyi değil).
- **Ölçüm düzeltmesi:** `KulliyatVeri.planliKesin` (EK 2 E2.2); A, B, P ve O ajanlarına bildirildi.

## Sınırlar

- Gerçek satır 5 tek partili kayıt (eğitim 3 / dış 2); çok sesli 5 kayıt değerlendirilemedi. Gerçek kayıtlarda eklenen
  hata yok; hata gösterme yalnız sentetikte ölçüldü.
- Canlı taklitte cihaz gecikmesi 0; SwiftF0 toplu çalıştı (akışla denklik `CanliSwiftGirdiTest`). Üründe bloklar 4'er
  biriktirilir: sabit gecikme 176 + 93 = 269 ms (ölçümdeki 176 ms yerine).
- Telefonda işlem yükü ve gecikme ölçülmedi: Gelişmiş bölümündeki "Son oturum: …" satırı S25+'ta okunur (CIHAZ-KONTROL).
- Web'de SwiftF0 girdisi yok; `canliAlgisal` bayrağı web çekirdeğine bağlı ama arayüzde anahtar yok.
