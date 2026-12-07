# K-082 K2 — Kontrol eşlik kapısı yanlış alarmı, ikinci tur: sonuç (07.12.2026)

## Ekrem için özet (önce → sonra)

1. Önce: "kendi sesim" denen 5 gerçek kaydın 5'i de "eşlikli" sayılıyor, Kontrol hiçbirini değerlendirmiyordu (%100 gri).
2. Ölçtüm: bu 5 kaydın 3'ünde (J'entends soprano-tenor, Kızılcık Alto, Kızılcık Soprano) öbür partiler açıkça duyuluyor; kapı orada HAKLI.
3. Kalan 2'de (Bisiklet Bass_yeni, Kızılcıklar Bass) arka plan zayıf (kulaklık sızıntısı düzeyi); bunlar değerlendirilmeli ama hâlâ "eşlikli" sayılıyor.
4. Denenen 3 yöntemden hiçbiri bu 2 kaydı kurtarıp hoparlör eşliğini kaçırmamayı birlikte başaramadı: ürün değişmedi, bayrak yok.
5. En iyisi (düzey kapısı) sentetikte tabandan iyi (yanlış alarm 3/249 → 0/249, hoparlör 77/77) ama gerçek 2 kayıtta yine 2/2 alarm.
6. ENGEL: koşulu BİLİNEN yeni kayıt gerekiyor (aşağıda §5): eşliksiz 2–3, kulaklıklı 2–3, hoparlörden eşlikli 1–2; her birinin nasıl alındığı yazılı.

Ön-kayıt: `k082-K2-onkayit.md` (e8a5074; etiket denetimi + adaylar, aday ölçümünden önce). Araçlar: `EslikEtiketDenetimTest`
(`ESLIK_ETIKET`, git dışı), önceki turun tepe dökümü (`EslikKapisiDokumTest`), `scripts/k082_k2.py` (etiket / atif / aday /
tablo). Tabanın Python yeniden üretimi Kotlin `EslikAlgisi.puan` ile 774 kaydın hepsinde |fark| ≤ 0,005. Değerlendirilemeyen
(puan NaN) bütün satırlarda 0. Test kümeleri açılmadı. R-v3'ün ham verisi diskte yok: R-v3 satırları önceki turun dökümünden.

## 1. Etiket denetimi (kayıt başına; tablolar ön-kayıt §1)

| Kayıt | Susta | Şarkı sürerken yabancı tepeler | Karar |
|---|---|---|---|
| J'entends soprano-tenor | 14,5 sn sus; sesli karelerin %86'sı öbür partinin o anki perdesi | %77 öbür partiyle açıklanıyor (zaman şansı %58) | **çok sesli** (etiket yanlış) |
| Kızılcık Alto | partide uzun sus yok | %90 açıklanan (şans %62); ikinci yabancı tepe −15 dB içinde karelerin %12'si | **öbür partiler belirgin** |
| Kızılcık Soprano | 0,5 sn, kendi komşu notası | %88 açıklanan (şans %63); −15 dB içinde %22 | **öbür partiler belirgin** |
| Bisiklet Bass_yeni | 2,9 sn, ortanca −21 dB, sesli kare kendi komşu notası | %88 açıklanan (şans %46) ama −20 dB içinde yalnız %7,6 | **kendi ses + zayıf arka plan** |
| Kızılcıklar Bass | 1,3 sn, %20 sesli, kimsenin perdesi değil | az yabancı tepe; %62 açıklanan (şans %42) | **büyük ölçüde kendi ses** |

"Etiket şüpheli" sorusu ölçümle kapandı: 3 kayıt gerçekten çok sesli (ayrı satır), "kendi ses" ölçütü 2 kayıtta (0/2).

## 2. Eğitim yarısı (seçim; işaretlenen / kayıt)

| Aday, ayar, eşik | R-v3 eşliksiz | R-v3 kulaklık | İD-v1 kendi | İD-v1 kendi Bas | R-v3 hoparlör | R-v3 susar | İD-v1 eşlikli |
|---|---|---|---|---|---|---|---|
| Taban 0,08 | 1/118 | 0/118 | **6/84 (%7,1)** | 0/14 | 63/63 | 9/9 | 26/26 |
| S1 sus kanıtı (T 1–2 sn, V 0,2–0,4) | 1/118 | 0/118 | 6/84 | 0/14 | (ölçülemez) | | 26/26 |
| S2 L20, 0,04 | 0/118 | 0/118 | 3/84 | 0/14 | 63/63 | 9/9 | 26/26 |
| **S2 L25, 0,08 (seçilen)** | 0/118 | 0/118 | 1/84 (%1,2) | 0/14 | 63/63 | 9/9 | 26/26 |
| S2 L15 (en iyi: 0,04) | 0/118 | 0/118 | 1/84 | 0/14 | 60/63 | 8/9 | 26/26 |
| S3 B15 (0,04 / 0,06) | 0/118 / 0/118 | 1/118 / 0/118 | 6/84 / 2/84 | 0/14 | 63/63 / 62/63 | 9/9 | 26/26 |
| S3 B18, B21 | 0 | ≤ 1/118 | ≤ 3/84 | 0/14 | en çok 61/63, 57/63 | | |

- S1: İD-v1'in Bach koralleri partide ≥ 0,8 sn sus içermiyor (110 kaydın hepsinde sus 0 sn): S1 sentetikte hiçbir şey
  değiştirmiyor, R-v3'te ölçülemiyor. Seçilemez (ön-kayıt §3).
- S3: hiçbir eşikte hem İD-v1 kendi ≤ %5 hem hoparlör 63/63 yok. Dış harcanmadı.
- S2: L20 (0,04) ve L25 (0,06; 0,08) tutuyor; kural (yanlış alarm en düşük, sonra 0,08'e yakın) → L25, 0,08.

## 3. Dış yarı (aday başına bir kez) ve gerçek satır

| Satır | Taban 0,08 dış | S2 L25 0,08 dış |
|---|---|---|
| R-v3 eşliksiz (yanlış alarm) | 2/102 | 0/102 |
| R-v3 kulaklık (yanlış alarm) | 0/102 | 0/102 |
| İD-v1 kendi (yanlış alarm) | 1/45 | 0/45 |
| İD-v1 kendi Bas | 0/8 | 0/8 |
| R-v3 hoparlörden eşlik (yakalama) | 77/77 | 77/77 |
| R-v3 susar | 11/11 | 11/11 |
| İD-v1 eşlikli | 9/9 | 9/9 |
| **Gerçek kendi ses (denetimle; yanlış alarm)** | 2/2 | **2/2 (ölçüt 0/2 TUTMADI)** |
| Gerçek, başka parti belirgin (ayrı satır) | 3/3 | 3/3 |
| Gerçek çok ses (yakalama) | 5/5 | 5/5 |
| S1 (taban + T 1 sn, V 0,4) gerçek kendi ses | — | 1/2 (yalnız Kızılcıklar Bass kurtulur) |

Gerçek puanlar (taban → S2 L25; eşik 0,08): Bisiklet Bass 0,566 → 0,214; Kızılcıklar Bass 0,095 → 0,086; Kızılcık Alto
0,406 → 0,338; Kızılcık Soprano 0,414 → 0,371; soprano-tenor 0,569 → 0,311; çok ses 0,498–0,847 (piyanolu 0,498). Değerlendirilemeyen
her satırda 0.

## 4. Karar

Tutan aday yok; ürün kodu değişmedi, bayrak eklenmedi. "Gerçek kazanır": S2 sentetikte tabandan açıkça iyi (yanlış alarm
dışta 3/249 → 0/249, hoparlör 77/77) ama gerçek "kendi ses" 2 kayıtta alarm sürüyor (Bisiklet Bass 0,21; Kızılcıklar Bass
0,086, eşiğin hemen üstü). YASAKLI: Y-220 (S1), Y-221 (S2), Y-222 (S3).

Kök: Ekrem'in kayıtlarında koristin sesinin yanında öbür partiler de duyuluyor (3 kayıtta belirgin, 2 kayıtta zayıf).
Zayıf arka planı (kulaklık sızıntısı) belirgin arka plandan (hoparlör, birlikte söyleyen) ayıracak gerçek örnek yok: elimizdeki
"zayıf" 2 kaydın düzeyi ve kaynağı (kulaklık mı, uzak hoparlör mü) bilinmiyor, sentetik kulaklık sızıntısı ise gerçekteki
kadar güçlü değil (R-v3 kulaklık her adayda 0 alarm; gerçek Bisiklet Bass 0,21).

## 5. ENGEL — Ekrem'den gereken kayıtlar

Telefonla, Kontrol'ü kullanacağın gibi; her kaydın adına koşulu yaz (ör. `Kizilcik_Alto_kulaklik.m4a`):
1. **Eşliksiz 2–3 kayıt:** odada yalnızsın, hiçbir şey çalmıyor, partini söylüyorsun (Kızılcık ve Bisiklet olur).
2. **Kulaklıklı 2–3 kayıt:** çalışma kaydı (öbür partiler) KULAKLIKTAN çalıyor, sen söylüyorsun. Kulaklık türünü yaz (kulak içi / kulak üstü).
3. **Hoparlörden eşlikli 1–2 kayıt:** aynı çalışma kaydı telefonun ya da bilgisayarın hoparlöründen çalıyor.
4. Elindeki 5 kaydın nasıl alındığını hatırlıyorsan yaz (özellikle Bisiklet Bass_yeni ve Kızılcıklar Bass: kulaklık mı, hoparlör mü?).

Bu kayıtlarla (2)'nin düzeyi ölçülür; S2 (düzey kapısı) ya da benzeri bir eşik gerçek kulaklık sızıntısında seçilebilir.
Sentetik kulaklık sızıntısı gerçek düzeye göre yeniden ayarlanmalı (R-v3 kulaklık koşulu bugün gerçekten zayıf).
