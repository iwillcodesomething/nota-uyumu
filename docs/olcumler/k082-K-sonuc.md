# K-082 K — Kontrol eşlik kapısı yanlış alarmı: sonuç (07.12.2026)

Ön-kayıt: `k082-K-onkayit.md` (0e6c6a7, Ek 1 c168886; ikisi de ölçümden önce). Döküm `EslikKapisiDokumTest`
(`ESLIK_DOKUM`, git dışı), aday puanları ve tablolar `scripts/k082_eslik_kapisi.py`. Tabanın Python yeniden üretimi
Kotlin `EslikAlgisi.puan` ile 774 kaydın hepsinde |fark| ≤ 0,005. Test kümeleri açılmadı. Değerlendirilemeyen (puan NaN)
bütün satırlarda 0.

## Sonuç: tutan aday yok, ürün kodu değişmedi, bayrak eklenmedi

Gerçek 5 tek partili kayıtta yanlış alarmı 0'a indiren aday yok. Eğitimde ve dışta tutan tek aday K1 (durağan taban,
D = 10 dB, eşik 0,06) gerçek satırda 5/5 → 4/5. Ön-kayıt kuralı "gerçek kazanır": seçilmedi (Y-170…Y-174).

## Önce → sonra (kayıt düzeyi; işaretlenen / kayıt)

| Satır | Taban (0,08) eğitim | K1-d10 (0,06) eğitim | Taban dış | K1-d10 dış | K2-g0,3 (0,04) dış |
|---|---|---|---|---|---|
| R-v3 eşliksiz (yanlış alarm) | 1/118 | 0/118 | 2/102 | 0/102 | 0/102 |
| R-v3 kulaklık (yanlış alarm) | 0/118 | 0/118 | 0/102 | 0/102 | 0/102 |
| İD-v1 kendi ses (yanlış alarm) | **6/84 (%7,1)** | 4/84 (%4,8) | 1/45 | 1/45 | 1/45 |
| R-v3 hoparlörden eşlik (yakalama) | 63/63 | 63/63 | 77/77 | 77/77 | **76/77** |
| R-v3 susar | 9/9 | 9/9 | 11/11 | 11/11 | 11/11 |
| İD-v1 eşlikli (sentetik, yardımcı) | 26/26 | 26/26 | 9/9 | 9/9 | 9/9 |
| **Gerçek tek parti (yanlış alarm)** | 5/5 | 4/5 | (bölünmez) | 4/5 | 4/5 |
| Gerçek çok ses (yakalama) | 5/5 | 5/5 | | 5/5 | 5/5 |

Eğitimde ölçüt 1 + 3'ü hiçbir eşikte tutmayanlar: taban (0,08'de İD-v1 %7,1; 0,10'da hoparlör 62/63), K1-d6, K2-g0,8,
K3, K4, F (K1-d10 + K2-g0,3). Ayrıntı: Y-170…Y-174.

Gerçek kayıt puanları (taban → K1-d10; eşik 0,08 → 0,06): tek parti Bisiklet Bass 0,57 → 0,32, J'entends soprano-tenor
0,57 → 0,31, Kızılcık Alto 0,41 → 0,30, Kızılcık Soprano 0,41 → 0,31, Kızılcıklar Bass 0,09 → 0,04; çok ses Bisiklet
tutti 0,84–0,88 → 0,64–0,77, J'entends Alto_Bas 0,66 → 0,37, piyanolu J'entends 0,54 → 0,40. Hiçbir adayda tek parti ile
çok ses arasında eşik yok (en iyi durumda bile soprano-tenor ≥ piyanolu kayıt).

## Kök neden (kare dökümü; gerçek ile sentetik çelişiyor, gerçek kazanır)

Sentetik kendi-ses kayıtlarında taban zaten ≤ 0,18; gerçek tek partililerde 0,41–0,57. Yabancı tepeler vibrato, yankı ya
da durağan gürültü değil (K1/K2 bunları hedefledi, gerçekte puanı ancak ~%30–45 düşürdü). Yabancı tepelerin f/f0 dağılımı:
- Bisiklet Bass_yeni: 1,5 / 2,5 / 4,5 / 3,5 / 7,5 × f0 (f0 ortanca 218 Hz = yazılı A3, oktav hatası değil): f0/2'nin tek
  harmonikleri, yani alt oktavda bir kaynak ya da alt harmonikli (çift periyotlu) fonasyon.
- J'entends soprano-tenor: 1,0 / 0,5 / 1,5 × f0: alt oktavda ikinci bir ses (adı da iki parti diyor).
- Kızılcık Alto/Soprano: 2,5 / 1,5 / 1,0 / 0,5 × f0; `ArkaPlanOrani` bu kayıtlarda 0,28 / 0,48 (öbür partiler duyuluyor).

Yani gerçek 5 kaydın en az 3'ünde koristin kendi sesinden başka ses ya da alt oktav bileşeni var; kapı "başka ses"i doğru
duyuyor. "Yalnız kendi ses" etiketi bu kayıtlar için şüpheli. Ayrıştırmak için hangi kaydın gerçekten kulaklıkla/eşliksiz
alındığını Ekrem'in doğrulaması ya da yeni, bilinen koşullu gerçek kayıt (eşliksiz 2–3, kulaklıklı 2–3) gerekir.

## Kapı açıkken gerçek 5 kayıtta Kontrol (teşhisten, aynı kod)

Kapı kapatılınca (`insan-dogrusu-teshis.md`, teşhis yolu `eslikEsik = ∞`): eşlenen 499 doğru notada kırmızı %28,4, gri
%6,8 (Soprano %37,6 / %10,6, Alto %19,7 / %2,9, Bas %4,4 / %2,2, S/T* %37,0 / %8,0); Kızılcıklar Bass'ta yer bulunamadı. K1
yalnız Kızılcıklar Bass'ın kapısını açardı; orada yer bulunamadığı için notalar yine gri kalırdı. Kırmızının kökü 30–57 c
bandı ve Kontrol'ün kendi kestirimi (A/C işi).
