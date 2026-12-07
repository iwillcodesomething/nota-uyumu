# K-082 O sonuç: Söyle sonucunda oktav kararı kaynaklı haksız kırmızı (07.12.2026)

Ön-kayıt: `k082-O-onkayit.md` (commit `3c34fd4`, ölçümden önce). Dal `k082-O`. Ürün kodu varsayılanı DEĞİŞMEDİ
(`OktavAyar.URUN = KAPALI`; kapalıyken oktav adımı bit bit eskisi, `OktavAyarTest.kapaliykenUrunleAyni`).
Yeniden üretim: `K082_O=gercek,egitim K082_O_HATA=1 K082_O_VARYANT=... K082_O_CIKTI=<dizin> OLCUM_ONBELLEK=1 scripts/agir_is.sh
./gradlew :core:jvmTest --tests com.notauyumu.core.K082OktavTest --rerun`, sonra `python3 -I scripts/k082_oktav.py <dizin> --ayrinti`.

## Özet

1. Teşhisteki "oktav" sınıfı (gerçek, 10 nota) aslında dört ayrı şey: OktavKarari'nın kendi hatası 2, kestiricinin gerçek oktav
   atlaması 1, bırakılan notanın kuyruğundaki düşük güvenli uzak perde 3, oktavla ilgisiz başka perde 4.
2. **O1 (kör oktav adımı yalnız ölçüm bölünmüşse taşır, `k3`)** eğitimde OktavKarari kaynaklı bütün haksız kırmızıları sildi
   (gerçek 45 → 43, sentetik eşliksiz 112 → 109, eşlikli 99 → 96), hiçbir yakalamayı ve griyi değiştirmedi. Dış yarıda hiçbir
   notaya dokunmadı (o alt sınıftan örnek yok): zararsız ama dışta kazanç gösterilemedi → ön-kayda göre TUTTU sayılmadı, bayrak kapalı.
3. **O2 (güven ağırlıklı çoğunluk)** gerçekte iyi (45 → 39; Bas 28 → 22), eşlikli sentetikte zararlı (99 → 107) → elendi (Y-200).
4. **O3 (çelişkide gri)** O1 ile aynı kazanç ama gri artışı ve 1 oktav hatasının griye kaçmasıyla → elendi (Y-201).
5. Kör adımı tümden kapatmak (K-069 öncesi) çözüm değil: gerçekte 1, eşlikli sentetikte 1 oktav hatası kaçıyor.

## 1. Alt sınıf tablosu (tabanda oktav sınıfı haksız kırmızı; kare kare)

Soru 1: kestirici mi, OktavKarari mı? Soru 2: notanın tamamı mı, bir kısmı mı? ("puanlama" = notanın kendi ölçümü hedefte,
kırmızı aynı birimdeki komşu notanın merkezinden geliyor; kökü o komşunun alt sınıfıdır.)

**Gerçek, 5 kayıt (10 nota):**

| Parti | OktavKarari (tamamı) | + aynı birim | Kestirici oktav atlaması (ikinci yarı) | Düşük güvenli uzak perde (kuyruk) | Başka perde, yüksek güven |
|---|---:|---:|---:|---:|---:|
| Soprano | 1 | 1 | 1 | 1 | 0 |
| Alto | 0 | 0 | 0 | 1 | 0 |
| **Bas** | 0 | 0 | 0 | 1 | 0 |
| S/T\* (dış) | 0 | 0 | 0 | 0 | 4 (tek birim, +800 c) |

**Sentetik (insan-dogrusu-v1), eğitim yarısı:**

| Koşul | Parti | OktavKarari (tamamı) | + aynı birim | Kestirici oktav | Düşük güvenli uzak perde | Başka perde, yüksek güven | Hedefli ölçer |
|---|---|---:|---:|---:|---:|---:|---:|
| eşliksiz | Soprano | 0 | 0 | 0 | 1 (orta) | 0 | 0 |
| eşliksiz | Alto | 1 | 2 | 0 | 0 | 0 | 0 |
| eşliksiz | Tenor, **Bas** | 0 | 0 | 0 | 0 | 0 | 0 |
| eşlikli | Soprano | 0 | 1 | 0 | 21 (baş 1, orta 4, son 7, tamamı 9) | 0 | 0 |
| eşlikli | Alto | 3 | 1 | 1 | 10 | 4 | 1 |
| eşlikli | Tenor | 0 | 0 | 0 | 2 | 0 | 0 |
| eşlikli | **Bas** | 0 | 0 | 2 (son) | 3 | 1 | 3 |

Bulgular:
- **OktavKarari hatasının mekanizması:** kör adımın kanıtı, öbür partinin AYNI perdeyi söylediği kareleri hedef perdeden çıkarıyor
  (`ortalama`: eşlik koruması). Unison anında hedef perdenin kanıtı düşük kalıyor, Basic Pitch'in ikinci harmoniği (üst oktav,
  ör. 0,31 ≥ 0,3 ve 2 kat) kazanıyor ve baştan sona doğru ölçülmüş (SwiftF0 güveni 1,0) nota bir oktav yukarı taşınıyor.
  Kızılcık Soprano 106,47'de Basic Pitch'in ham ortalaması hedefte 0,56, üst oktavda 0,31'di.
- **Eşlikli sentetik kayıtta** oktav sınıfının neredeyse tamamı oktav değil: kestirici kayıttaki eşliğin (öbür partilerin) perdesini
  ölçüyor (−1 900, −700, +2 780 c…). Bu sızıntı/eşlik sorunudur (X2 kapısı, Kontrol K işi), oktav kararının değil.
- Sentetik eşliksizde oktav sınıfı 4/3 056 (%0,13): sentetik bu sınıfta gerçeğe (6/881, %0,7) göre ≈ 5 kat iyimser.

## 2. Eğitim (seçim): gerçek eğitim = Kızılcık 3 kayıt; sentetik eğitim = 110 kayıt

Hücre: haksız kırmızı (oktav sınıfı nota) / gri. Yakalama: oktav; yarım ses (parantez: hatalı notada gri).

| Veri | Varyant | Soprano | Alto | Tenor | **Bas** | Toplam | Oktav yakalama | Yarım ses yakalama |
|---|---|---|---|---|---|---|---|---|
| Gerçek | taban | %3,9 (4) / %2,1 | %1,6 (1) / %0,0 | — | **%9,2 (1) / %15,8** | %5,1 45/881 (6) / %6,8 | 118/118 (gri 2) | 116/118 (gri 2) |
| Gerçek | **O1 k3** (= k2) | %3,3 (2) / %2,1 | %1,6 (1) / %0,0 | — | %9,2 (1) / %15,8 | %4,9 43/881 (4) / %6,8 | 118/118 (2) | 116/118 (2) |
| Gerçek | O2 c100 | %3,9 (2) / %2,1 | %1,6 (0) / %0,0 | — | %7,3 (0) / %15,8 | %4,4 39/881 (2) / %6,8 | 118/118 (2) | 116/118 (2) |
| Gerçek | O3 g2 | %3,3 (2) / **%2,6** | %1,6 (1) / %0,0 | — | %9,2 (1) / %15,8 | %4,9 43/879 (4) / %7,0 | 118/118 (2) | 116/118 (2) |
| Gerçek | k2+c100 (F) | %3,3 (0) / %2,1 | %1,6 (0) / %0,0 | — | %7,3 (0) / %15,8 | %4,2 37/881 (0) / %6,8 | 118/118 (2) | 116/118 (2) |
| Gerçek | korkapali (başvuru) | %3,3 / %2,1 | %1,6 / %0,0 | — | %9,2 / %15,8 | %4,9 43/881 (4) | **117/118** | 116/118 |
| Sentetik eşliksiz | taban | %2,7 (1) / %15,7 | %5,4 (3) / %8,5 | %0,5 (0) / %1,0 | **%1,1 (0) / %3,6** | %3,7 112/3056 (4) / %10,5 | 101/102 (28) | 127/129 (10) |
| Sentetik eşliksiz | **O1 k3** | %2,7 (1) / %15,7 | %5,2 (0) / %8,5 | %0,5 / %1,0 | %1,1 / %3,6 | %3,6 109/3056 (1) / %10,5 | 101/102 (28) | 127/129 (10) |
| Sentetik eşliksiz | O2 (dört ayar) | taban ile aynı | aynı | aynı | aynı | %3,7 112/3056 (4) / %10,5 | aynı | aynı |
| Sentetik eşliksiz | O3 g2 | %2,7 / %15,7 | %5,2 (0) / **%8,7** | aynı | aynı | %3,6 109/3053 (1) / %10,6 | 101/102 (28) | 127/129 (10) |
| Sentetik eşlikli | taban | %12,0 (22) / %7,9 | %12,8 (20) / %1,4 | %1,4 (2) / %8,9 | **%17,3 (9) / %20,3** | %11,2 99/885 (53) / %7,2 | 35/35 (4) | 33/38 (0) |
| Sentetik eşlikli | **O1 k3** | %12,0 (22) / %7,9 | %12,0 (17) / %1,4 | %1,4 / %8,9 | %17,3 (9) / %20,3 | %10,8 96/885 (50) / %7,2 | 35/35 (4) | 33/38 (0) |
| Sentetik eşlikli | O2 c100 | **%14,7 (31)** / %7,9 | **%13,4 (26)** / %1,4 | **%2,1** / %8,9 | %14,4 (4) / %21,1 | **%12,1 107/884 (63)** / %7,3 | 35/35 (4) | 33/38 (0) |
| Sentetik eşlikli | O2 c50 / c50g70 | — | — | — | — | %12,0 106/885 (58) | 35/35 | 33/38 |
| Sentetik eşlikli | O3 g2 | %12,0 / %7,9 | %11,8 (17) / **%2,2** | %1,4 / %8,9 | %16,5 (8) / %21,1 | %10,7 94/881 (49) / %7,7 | **34/34 (5)** | 33/38 (0) |
| Sentetik eşlikli | korkapali (başvuru) | %12,3 | %12,0 | %1,4 | %17,3 | %11,0 97/885 (51) | **34/35** | 33/38 |

Seçim kuralının uygulanması:
- **O1:** kural 1–3 sağlandı (yakalama, gri aynı; haksız hiçbir partide artmadı). k2 = k3 (nota nota aynı) → daha sıkı olan **k3**.
- **O2:** kural 3 tutmadı (sentetik eşlikli Soprano 35 → 43, Alto 45 → 47, Tenor 2 → 3; dört ayarda da). Elendi → **Y-200**.
  Gerçekte düzelen notaların bir kısmı yine kırmızı kalıyor (ör. Kızılcık Alto 61,69: merkez −1 187 → +43 c ama doğruluk 0,499;
  korist notayı erken bıraktığı için sesli payı < %60). Ekranda "oktav hatası" yerine doğru neden görünür ama ölçüt düzelmez.
- **O3:** kural 2 (gri gerçek Soprano +0,5 puan, eşlikli Alto +0,8 puan) ve kural 1 (eşlikli oktav yakalanan 35 → 34) tutmadı.
  Elendi → **Y-201**.
- Birleşim: tek aile tuttuğu için birleşim dış yarıya gitmedi (k2+c100 O2'nin eşlikli zararını taşıyor: 104/884).

## 3. Dış yarı (O1 k3, bir kez): sentetik `disarida` 54 kayıt + gerçek dış (Bisiklet Bass_yeni, J'entends soprano-tenor)

| Veri | Varyant | Soprano | Alto | Tenor | **Bas** | S/T\* | Toplam | Oktav yakalama | Yarım ses yakalama |
|---|---|---|---|---|---|---|---|---|---|
| Gerçek dış | taban | — | — | — | **%0,0 (0) / %0,0** | %4,2 (4) / %3,4 | %3,1 12/387 (4) / %2,5 | 72/73 (gri 7) | 77/80 (gri 0) |
| Gerçek dış | O1 k3 | — | — | — | %0,0 (0) / %0,0 | %4,2 (4) / %3,4 | %3,1 12/387 (4) / %2,5 | 72/73 (7) | 77/80 (0) |
| Sentetik dış eşliksiz | taban | %3,3 (0) / %14,6 | %7,6 (0) / %36,6 | %1,1 (0) / %4,7 | **%3,6 (2) / %2,3** | — | %4,4 55/1255 (2) / %21,0 | 53/53 (19) | 52/53 (10) |
| Sentetik dış eşliksiz | O1 k3 | aynı | aynı | aynı | aynı | — | %4,4 55/1255 (2) / %21,0 | 53/53 (19) | 52/53 (10) |
| Sentetik dış eşlikli | taban | %17,8 (6) / %20,7 | %17,4 (8) / %6,5 | %3,6 (1) / %0,0 | **%23,7 (13) / %10,6** | — | %17,5 43/246 (28) / %11,5 | 10/10 (1) | 14/18 (0) |
| Sentetik dış eşlikli | O1 k3 | aynı | aynı | aynı | aynı | — | %17,5 43/246 (28) / %11,5 | 10/10 (1) | 14/18 (0) |

Dış yarı ölçütü: (i) haksız artmadı ✓, (ii) yakalama düşmedi ✓, (iii) gri artmadı ✓, (iv) oktav sınıfı azalmadı ✗ (O1 dışta
hiçbir notayı değiştirmedi; dıştaki oktav sınıfı notalarının hiçbiri OktavKarari alt sınıfından değil: sentetik eşliksiz 2 nota
kestirici, gerçek 4 nota başka perde). Ön-kayıttaki "bilinen güç sınırı" gerçekleşti: **zararsız, kazanç yalnız örneklem içinde
(eğitim) gösterildi; TUTTU sayılmaz, bayrak kapalı.**

## 4. DoD satırları (O1 k3 açıkken; taban → sonra)

| Satır | Gerçek eğitim | Gerçek dış | Sentetik eşliksiz (eğitim / dış) | Hedef |
|---|---|---|---|---|
| Haksız kırmızı Soprano | %3,9 → %3,3 | — | %2,7 → %2,7 / %3,3 → %3,3 | ≤ %5 |
| Haksız kırmızı Alto | %1,6 → %1,6 | — | %5,4 → %5,2 / %7,6 → %7,6 | ≤ %5 ✗ (oktav dışı) |
| Haksız kırmızı Tenor | — | — | %0,5 → %0,5 / %1,1 → %1,1 | ≤ %5 |
| Haksız kırmızı **Bas** | %9,2 → %9,2 | %0,0 → %0,0 | %1,1 → %1,1 / %3,6 → %3,6 | ≤ %5 ✗ (gerçek; oktav dışı) |
| Oktav yakalama | 118/118 → 118/118 | 72/73 → 72/73 | 101/102 → 101/102 / 53/53 → 53/53 | gerilemez ✓ |
| Yarım ses yakalama | 116/118 → 116/118 | 77/80 → 77/80 | 127/129 → 127/129 / 52/53 → 52/53 | gerilemez ✓ |
| Gri (doğru nota) | %6,8 → %6,8 (Bas %15,8) | %2,5 → %2,5 | %10,5 → %10,5 / %21,0 → %21,0 | ≤ %10 ✗ (tabanda da; O1 değiştirmiyor) |

Gri > %10 satırları (gerçek Bas, sentetik Soprano/Alto) ve haksız > %5 satırları tabanın kendi durumudur; bu işin adayları onları
ne iyileştirdi ne kötüleştirdi. A2 ≥ %99'un resmi ölçümü (GercekPuanTest) koşulmadı: bayrak kapalı, ürün ve A2 bit bit aynı.

## 5. Ne tuttu, ne YASAKLI

- **O1 `k3`:** eğitimde tuttu, dışta güç yok → kapalı bayrakta. YASAKLI'ya yazılmadı (zarar ölçülmedi, karar verilemedi).
- **O2:** Y-200. **O3:** Y-201.
- Hedeflenmeyenler: "başka perde, yüksek güven" (J'entends 4 nota) ve eşlikli kayıttaki eşlik perdeleri oktav kararının konusu değil.

## 6. Ürüne alma önerisi

- O1'i (`OktavAyar(korBolunme = 3)`) varsayılan yapmadan önce: (1) GercekPuanTest `X5_URUN=1` bayrak açık bir kez (A2 ≥ %99, oktav
  %100 korunuyor mu; test bugün bayrağı okumuyor, `A2Olcum.gercekPuanOktavKarari`'na tek satır gerekir), (2) OktavKarari alt
  sınıfından en az birkaç yeni gerçek örnek (unison anı içeren tek partili kayıt). Risk düşük: O1 yalnız bugün taşınan ve ölçümü
  bölünmemiş notalara dokunur; eğitimde sonucu değişen 8 notanın (gerçek 2, sentetik 6) hepsi haksız kırmızıydı.
- Daha köklü düzeltme adayı (bu işte ölçülmedi, ön-kayıt ister): kör adımda öbür partinin aynı perdesini kanıttan çıkarma kuralını
  yalnız eşlik gerçekten duyuluyorsa uygulamak. K-069'un yakaladığı oktav hataları (korkapali'de kaçan 2 nota) O1'de korunuyor.
- O2'nin gerçekteki kazancı (Bas 28 → 22) "korist notayı erken bıraktı, kuyrukta kestirici çöpü" sınıfından; A (algısal çekirdek)
  ve B (zaman penceresi) ile birlikte, eşliksiz kayıt şartıyla yeniden ele alınabilir (Y-200'deki fark notu).
- Web: Basic Pitch kanıtı olmadığı için oktav adımı bugün de ölçümleri değiştirmiyor; O1 Android Söyle sonucunu etkiler.
  Kontrol motoru `OktavKarari`yı çağırmıyor (oktavı kendi yolunda karara bağlıyor); bayrak Söyle sonucunun tek oktav adımında.
