# K-082 yöntem M sonucu: ölçer katmanında çok adaylı perde (07.12.2026) — TUTMADI, gerekçeli ENGEL

Ekrem için özet (önce → sonra; eğitim 110 kayıt, doğru söylenen nota):

1. Teşhis: eşlikli kayıtta haksız kırmızının yarısından çoğu (53/99) ölçerin eşliğin bir sesini (çoğu iç ses ve kök) ölçmesinden geliyor. Gerçek Bas'ta ise sorun ölçer değil: kırmızıların çoğu 60–125 c tiz söylenmiş kısa notalar.
2. Denenen: ölçer her karede tek perde yerine 3 aday versin, şarkıcının izi hedefe bakılmadan seçilsin (M1 süreklilik, M2 + kaydın kendi ses aralığı, M3 + Basic Pitch adayları).
3. Haksız kırmızı %5,4 → M1 %5,8, M2 %5,4, M3 %5,5. Eşlikli %11,2 → %12,9 / %11,5 / %11,8. Hiçbiri düşürmedi.
4. Bas (sentetik): %5,4 → %5,5 / %5,4 / %5,4. Gri %9,8 → %10,0–10,1. Gerçek Kızılcıklar Bas: %9,2 → %9,2 / %7,9 / %7,9.
5. M2 ve M3 kayda bilerek eklenmiş 6 hatayı gizledi (4 oktav, 2 pes/tiz 100 c); oktav yakalama %99,3 → %97,1 / %97,8. Bu kabul edilemez.
6. Karar: üç aday da tutmadı (YASAKLI Y-230…232); bayrak kapalı, ürün değişmedi; dış yarı ve teste dokunulmadı. Neden: eşliğin sesi şarkıcıdan daha sürekli; hedefe bakmadan "hangisi şarkıcı" ayrılamıyor.

Ön-kayıt: `k082-M-onkayit.md` (commit `f720eec`, ölçümden önce). Ölçüm: `K082M=insan|gercek` `K082MTest`
(`scripts/agir_is.sh`), tablolar `python3 -I scripts/k082_m.py tablo <dizin> --kume e|g`. Ham dökümler scratchpad'de
(git dışı). Taban aynı koşuda `cokAday = null`; P/A teşhisiyle bire bir aynı (eğitim 211/3941, eşlikli 99/885, gerçek
57/1268): ölçüm yolu doğrulandı.

## 1. Teşhis (ön-kayıt §1'in özeti)

- Eşlikli sentetik, 99 haksız: eşlik sesi 53 (kök 20, iç ses 28, üst ses 5), eşlik oktavı 12, kendi oktavı/harmoniği 7,
  yakın 9, diğer 18. Notaların 87/96'sında sapma notanın tamamında; ölçer dalı çoğunlukla `YIN_UZAK`.
- Şarkıcının gerçek perdesi sapan karelerde SwiftF0 2.–3. adayında %39, Basic Pitch'te %60 (birinde %62).
- Gerçek: Kızılcıklar Bas haksız 28/303 (gri %15,8): 21 sınırda sapma (19 tiz, 58–125 c), 6 büyük sapma, 1 sesli pay.
  Alt harmonik ve oktav 0. Kısa nota 19/28. Gri 57: kısa nota 41, kare kapısı 15. Bisiklet Bas 0 haksız, 0 gri.
- 5 gerçek kaydın 3'ünde öbür partiler duyuluyor (k082-K2-sonuc etiket denetimi: J'entends çok sesli, Kızılcık Alto ve
  Soprano'da belirgin). Bu yüzden gerçek satırdaki "doğru" etiketi o üç kayıtta tek sesli kayıt varsayımıyla okunmalı.

## 2. Eğitim: haksız kırmızı (oran (kırmızı/değerlendirilen) / gri)

| Aday | Soprano | Alto | Tenor | **Bas** | Toplam |
|---|---|---|---|---|---|
| taban | %4,6 (66/1445) / %14,2 | %6,9 (122/1780) / %7,2 | %0,9 (3/347) / %4,4 | **%5,4 (20/369) / %8,7** | %5,4 (211/3941) / %9,8 |
| M1 | %5,1 (74) / %14,4 | %7,2 (127) / %7,5 | %1,4 (5) / %4,1 | %5,5 (20/365) / %9,7 | %5,8 (226/3930) / %10,1 |
| M2 | %4,8 (70) / %14,2 | %6,8 (121) / %7,5 | %0,9 (3) / %4,7 | %5,4 (20/367) / %9,2 | %5,4 (214/3932) / %10,0 |
| M3 | %5,2 (75) / %14,2 | %6,7 (119) / %7,6 | %0,9 (3) / %4,4 | %5,4 (20/369) / %8,7 | %5,5 (217/3934) / %10,0 |

Eşlikli dilim:

| Aday | Soprano | Alto | Tenor | **Bas** | Eşlikli |
|---|---|---|---|---|---|
| taban | %12,0 (35/292) / %7,9 | %12,8 (45/351) / %1,4 | %1,4 (2/144) / %8,9 | **%17,3 (17/98) / %20,3** | %11,2 (99/885) / %7,2 |
| M1 | %14,9 (43) / %8,8 | %14,1 (49) / %2,5 | %2,8 (4) / %8,2 | %18,1 (17/94) / %23,6 | %12,9 (113/875) / %8,3 |
| M2 | %13,4 (39) / %7,9 | %12,4 (43) / %2,8 | %1,4 (2) / %9,5 | %17,7 (17/96) / %22,0 | %11,5 (101/877) / %8,1 |
| M3 | %15,1 (44) / %7,9 | %11,9 (41) / %3,1 | %1,4 (2) / %8,9 | %17,3 (17/98) / %20,3 | %11,8 (104/879) / %7,9 |

Eşliksiz dilim: taban %3,7 (112/3056) / gri %10,5 (Bas %1,1 / %3,6); üç aday da %3,7 (113/3055) / %10,6 (Bas aynı).
Değişen notalar (eşlikli, doğru eş): M1 1 düzeldi / 15 bozuldu, M2 11 / 13, M3 14 / 19.

Hızlı nota (< 150 ms) haksız: taban %1,7 (2/115) / gri %8,0 → üç aday %3,6 (4/112) / %10,4 (Bas grisi 0 → %12,0).

## 3. Eğitim: yakalama (hata eşi; oran / gri)

| Satır | taban | M1 | M2 | M3 |
|---|---|---|---|---|
| Birleşik (yarım, tam, oktav, yanlış nota, pes/tiz 100/200) | %97,6 (613/628) / %25,0 | aynı | %96,8 (609/629) / %24,9 | %97,0 (609/628) / %25,0 |
| **Bas** birleşik | %97,0 (64/66) / %35,3 | aynı | aynı | %96,9 (63/65) / %36,3 |
| Yarım ses | %95,8 (160/167) / %5,6 | aynı | aynı | aynı |
| Oktav | %99,3 (136/137) / %18,9 | aynı | **%97,1 (134/138)** | **%97,8 (134/137)** |
| Pes/tiz 100 c | %98,3 (59/60) | aynı | **%95,0 (57/60)** | **%95,0 (57/60)** |
| Eşlikli birleşik | %96,0 (145/151) / %20,1 | aynı | %94,0 (140/149) / %21,2 | %93,9 (139/148) / %21,7 |
| Hata eşinde doğru notada kırmızı | %4,9 / %13,1 | %5,3 | %5,2 | %5,1 |

Gizlenen hata (tabanda kırmızı, adayda değil): M1 0; M2 6 (oktav 2 yeşil/sarı + 2 gri, pes/tiz 100 c 2); M3 6
(oktav 1 + 3 gri, pes/tiz 2). Yeni yakalanan: M2 ve M3 2 oktav. Yarım ses yakalaması hiçbir adayda değişmedi; birim
testte (`CokAdayTest`) yarım ses pes söylenen nota üç ayarda da yarım ses pes ölçülüyor.

## 4. Gerçek 5 kayıt (bilgi + veto; doğru nota haksız / gri)

| Kayıt | taban | M1 | M2 | M3 |
|---|---|---|---|---|
| Kızılcık Soprano | %3,9 (13/334) / %2,1 | %4,2 (14) | %4,2 (14) | %4,2 (14) |
| Kızılcık Alto | %1,6 (4/244) / %0,0 | %1,6 (4) | %1,2 (3) | %1,2 (3) |
| J'entends S/T\* | %4,2 (12/285) / %3,4 | aynı | aynı | aynı |
| **Kızılcıklar Bas** | **%9,2 (28/303) / %15,8** | %9,2 (28) / %15,8 | %7,9 (24) / %15,8 | %7,9 (24) / %15,8 |
| **Bisiklet Bas** | **%0,0 (0/102) / %0,0** | aynı | aynı | aynı |
| Toplam | %4,5 (57/1268) / %5,5 | %4,6 (58) | %4,2 (53) | %4,2 (53) |
| KAYIT_SAPMASI yakalama | 14/29 | 14/29 | 14/29 | 14/29 |

Gerçekte M2/M3 Bas'ta 4 nota düzeltti, gri değişmedi. Ama sentetikte toplam haksızı düşürmediler ve hata gizlediler;
gerçek kümedeki küçük kazanç (5 kayıt, 4 nota) yakalama kaybını dengelemez. "Gerçek kazanır" kuralı burada yalnız
gerçeğin BOZULMASINI veto eder; gerçekte iyileşme, sentetikteki hata gizlemeyi kabul ettirmez (ön-kayıt §6 (c)).

## 5. Seçim kuralı (ön-kayıt §6) ve karar

| Koşul | M1 | M2 | M3 |
|---|---|---|---|
| (a) toplam haksız ≥ 3 nota düşer; parti/dilimde +0,2'den çok artmaz | ✗ (+15; Soprano +0,5, eşlikli +1,7) | ✗ (+3; Soprano +0,2, eşlikli +0,3) | ✗ (+6; Soprano +0,6, eşlikli +0,6) |
| (b) gri partide +0,2'den çok artmaz, toplam artmaz | ✗ (Bas +1,0) | ✗ (Bas +0,5, toplam +0,2) | ✗ (Alto +0,4) |
| (c) yarım ses / oktav yakalanan sayısı düşmez; birleşik ≥ −0,3 | ✓ | ✗ (oktav 136 → 134, birleşik −0,8) | ✗ (oktav 136 → 134, −0,6) |
| (d) hızlı haksız ≤ +0,5 | ✗ (+1,9) | ✗ | ✗ |
| (e) gerçek veto | ✓ | ✓ | ✓ |

Uygun aday yok → M TUTMADI. Dış yarıya ve teste gidilmedi; A2 resmi koşusu yapılmadı (bayrak kapalı, ürün bit bit aynı:
`CokAdayTest.kapaliykenOlcumBitBitAyniAcikkenYarimSesPesKalir`, `adayliAlgilamaAnaSonucuDegistirmez`).

## 6. Neden tutmadı (bozulan notalardan)

- **Süreklilik yanlış tarafı seçiyor.** Eşliğin iç sesi uzun, sabit notalar çalıyor; şarkıcının melodisi daha çok
  sıçrıyor. Hedefe bakmayan bir süreklilik ölçütü bu yüzden eşliği "daha sürekli iz" sayıyor. Viterbi sesli bölüt
  boyunca (legato cümlede birkaç nota) eşlikte kalıyor; örnek bwv11.6 Alto: 4 ardışık doğru nota −10 c'den −423 c'ye.
- **Kendi aralığı önseli** (M2) eşliğin kökünü kısmen ayıklıyor (11 düzeldi), ama aralığın dışına düşen GERÇEK hataları
  (oktav, 100 c pes/tiz) komşu adaya çekiyor: hatayı gizliyor. Bu, Y-37 k / Y-30'un ölçer katmanındaki karşılığı.
- **Daha çok aday** (M3, kapsama %39 → %62) seçimi düzeltmiyor: doğru aday kümede olsa da onu eşlikten ayıracak hedefsiz
  bir özellik yok. P'nin bulgusuyla aynı kök: eşlikteki kare de güçlü, periyodik ve sürekli.

## 7. Gerekçeli ENGEL ve sonraki yol

Üç aday tutmadığı için ölçer katmanında "hedefe bakmadan aday seçimi" ailesi ENGEL (Y-230…Y-232). Yeniden açmak için
farkın şunlardan biri olması gerekir:

1. **Şarkıcıya özgü, eşlikte olmayan bir işaret:** sentetik eşlik piyano benzeri (sönümlü, sabit perde), insan sesi
   vibratolu ve kaymalı; ama gerçek kayıtlarda "eşlik" öbür korist sesleri olduğu için bu ayrım gerçekte taşınmaz
   (gerçek kazanır). Ölçülmedi.
2. **Kaydın türüne göre yol:** Kontrol F2'nin "çok perdeli kare payı" işareti eşlikli kaydı zaten %100 ayırıyor
   (Y-47 sonrası tur 3). Eşlikli kayıtta haksız kırmızıyı gri ya da "eşlik nedeniyle güvenilir değil" ile göstermek
   ürün kararıdır (R-3, gri ≤ %10 sınırı); ölçer işi değil. Öneri: Ekrem'e sorulacak karar.
3. **Kulaklık/sessiz ortam** (K-045 varsayımı): korist eşliği kulaklıktan dinlerse kayıtta eşlik yok; eşlikli sentetik
   satırı kullanım koşulunu temsil etmez. Gerçek kayıtlarda öbür partilerin duyulması (3/5) bu varsayımın tutmadığını
   gösteriyor; bu da veri/kullanım kararı.

Gerçek Bas (Kızılcıklar) için ölçer adayı yok: kırmızıların çoğu sınırda tiz söyleyiş. Ekrem'in kulak doğrulaması
(DEVIR açık iş: Kızılcık Bas 90–120. sn) bu satırın gerçek hata mı haksız mı olduğunu belirler.

## 8. Kod (dalda, kapalı)

- `SwiftF0.detectAdayli` (detect ile bit bit aynı + kare başına 3 logit tepesi), `CokAday.kt` (Viterbi seçimi,
  `incelt`), `HedefliOlcer(korIz)`, `SoyleSonrasiOlcum.olc(cokAday, adaylar, ekAday)`; hepsi varsayılan kapalı.
  Ürüne alma önerilmez. Ölçüm altyapısı (`K082MTest`, `scripts/k082_m.py teshis|tablo`) eşlikli/eşliksiz ve Bas
  dilimini ayrı veriyor; sonraki ölçer işleri yeniden kullanabilir.
