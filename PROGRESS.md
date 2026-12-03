# PROGRESS — v4.1: Görev 7 + Ek 1 + EK2 (K-036)

> Hiç bağlamı olmayan yeni bir oturum yalnız `CLAUDE.md`, `docs/hafiza/DEVIR.md` ve bu dosyayla devam edebilmelidir.
> Görev tanımları: `docs/gorevler/GOREV-v4-EK2.md` (önce, E1 → E4), `docs/GOREV-7.md`, `docs/GOREV-7-EK1.md`.
> Hafıza: `docs/hafiza/` (kurallar, kararlar, yasaklı yöntemler, ölçütler, sözlük, öğrenilenler, mimari, devir).
> Çalışma dalı: `ccr-c625953d-t56843`; geliştirme `g7-ana`, ölçüm kopyası `/home/user/g7-olcum`. Çıkış: `main` = v3.0.259.
> Önizlemeler `v4.1.0-deneme.N`, sürümler `v4.N` (K-036). Uygulama hiçbir ağ çağrısı yapmaz.

## Definition of Done (etkin görev: v4.1, EK2 + Görev 7 + Ek 1)

Bu tablo `scripts/durum_tablosu.py` ile üretilir ve her zaman etkin görevin DoD'udur (`AKTIF`); elle düzenleme. Ölçülmeyen maddeler `docs/olcumler/dod-elle-v41.json`'dan, başlangıç `docs/olcumler/g7-baslangic.json`'dan okunur. Test: `scripts/test_durum_tablosu.py` (uyum kontrolü çalıştırır).

<!-- DOD-BAS -->
| # | Ölçüt | Hedef | Başlangıç (v3.0.259) | Son | Durum |
|---|---|---|---|---|---|
| E1 | Alakasız dosyada çökme yok (M-E1) | Fuzz 10 000 girdi: çökme 0, asılı 0, yarım veri 0 | — | ✓ fuzz 10 000 girdi (kuyruk #15): çökme 0, asılı 0, yarım veri 0, en uzun 40 ms; önce 2 çökme + 1 yarım veri → 0; Türkçe eylem öneren iletiler (IceMesajlariTest, ice.spec); IceIntentTest yalnız CI'da | ✓ |
| E2 | Tek parti algılama (M-E2) | Tek parti ≥ %99 (her parti ≥ %98); harmonikten sahte parti ≤ %1; T1 kötüleşmez | — | kısmen (test kümesi, sentetik): tek parti %96,2 → %98,7 (Bas %90,0 → %96,7), doğru parti %100, sahte parti %0 ✓; çok partili %62,5 → %85,0 ve ikili %46,9 → %87,5 hedef altı (ENGEL adayı); gerçek 4 tek parti kaydının 4'ü tek parti; belirsizde soruyor, reddetmiyor; T1 etkisi kuyrukta (#16, #17) | açık |
| X0 | Yanlış sonucu bildirme (EK3 X0) | Bu sonuç yanlış düğmesi + yerel hata paketi + hata_paketi_ac.sh | — | ✓ birleşti (2e6eaff): 'Bu sonuç yanlış' düğmesi (yalnız hazırlayan), yerel hata paketi (hata.json, analiz.json; kayıt yalnız açık onayla), scripts/hata_paketi_ac.sh; web 4/4; Android HataPaketiTest beklemesi 459a867'de düzeltildi, CI'da doğrulanıyor | ✓ |
| X1 | Tek kayıt silme (EK3 X1) | Diğer kayıtlar etkilenmez; Geri al çalışır; veri kaybı 0 | — | ✓ birleşti (2e6eaff): kayıt başına silme, toplu silme ayrı, onay + 10 sn Geri al, çöp klasörü; web eser-silme 8/8; Android KayitSilmeTest CI'da geçti (47136540248). Android 'Eseri sil' en iyi sonuçları da siliyordu (veri kaybı): düzeltildi, eser çöpe taşınır, 10 sn Geri al, sonuçlar silinmez, aynı nota yeniden eklenince geri gelir; EserSilmeTest 5 test CI'da geçti (47177978443); önizleme v4.1.0-deneme.294 | ✓ |
| X2 | Dış ve alakasız sesler (EK3 X2, E3 dahil; M-X2) | Korist susarken puanlanan yabancı kare ≤ %1; yanında melodi haksız ≤ %5; hata yakalama gürültüde ≥ %98 | — | sürüyor: X2.1 teşhis ✓ (dev 93 parça: M-X2.1 %23,6 K-040 kapsamında, hedef ≤ %1); X2.2 kişisel ses imzası kapsam dışı (K-040, Y-21); X2.3 SwiftF0 seçildi (ham RPA temiz %96,5 / YIN %75,9), çekirdeğe aktarılıyor; sonra hedefe bakmayan kare kapısı ve nota bilgili parti ayırma | açık |
| X3 | Alt partiler S1/S2, A1/A2, T1/T2, B1/B2 (EK3 X3) | Akordan alt parti ≥ %98; kayıttan ≥ %95; öneri ≥ %95; eski paket açılır | — | kısmen: (a) akordan alt parti ve (b) ortak nota birleşti (0228482): sentetik 4×70 eser, akordan çıkarma S/A/T/B %100 (17 132 nota, değ. yok %0), öneri 4×40/40 (%100), taşıma testi ✓, Android/web aynı kural; AltPartiAndroidTest CI'da; (c) kayıttan çıkarma X4'ü bekler (≥ %95 hedefi açık) | açık |
| X4 | Sesten çıkarma (EK3 X4; M-X4) | Nota çıkarma ≥ %98; parti ayırma SDR ≥ 8 dB; çok partili tanıma ≥ %98 | — | başlamadı | açık |
| E4 | Arka planda çalışma (M-E4, R-4) | Çalma ve kayıt uygulama arka plandayken sürer; kendiliğinden mikrofon yok | — | kısmen: birleşti (f501743) — Dinle kilit ekranı/bildirim, Söyle önplan servisi + parça parça kayıt, OMR WorkManager, web Media Session; Robolectric ArkaPlanTest ve cihaz senaryoları CI'da doğrulanacak; S25+ adımları CIHAZ-KONTROL E1–E11. Eksik (K-043): ağır işlerden yalnız OMR arka planda; referans/parti kaydı analizi, Söyle sonrası hizalama+puan, paket hazırlama ve X4 için genel altyapı yok → bunlar bitmeden ✓ olmaz | açık |
| A1 | Arka planlı kayıt (T1) | Haksız ceza ≤ %5; değerlendirilemeyen ≤ %10; Bisiklet gerilemez | Haksız ceza ±25, arka planlı kayıtta en kötü: 7,8 %; Değerlendirilemeyen nota, en kötü: 10,5 %; Haksız ceza ±25, Bisiklet: 0 % | Haksız ceza ±25, arka planlı kayıtta en kötü: 7,8 %; Değerlendirilemeyen nota, en kötü: 10,5 %; Haksız ceza ±25, Bisiklet: 0 % | ✗ faktöriyel seçim 001 (kontur): Kızılcık Bas haksız %7,0, değ. yok %10,6; X2 ve X4'ten sonra yeniden ölçülecek (K-038) |
| A2 | Hata yakalama (T2) | ≥ %99; oktav ≥ %98 | Yakalanan hata: 98,8 %; Oktav hatası yakalama: 98,3 % | Yakalanan hata: 98,8 %; Oktav hatası yakalama: 98,3 % | ✗ |
| A3 | Tempo (yerel hizalama) | Tek parti ve tutti: %95 ≤ 150 ms, kaçırma ≤ %2 | Tek parti, %95 hata: 150,3 ms [güven aralığı 125–172] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, kaçırma: 1,27 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, %95 hata: 226,9 ms [güven aralığı 196–259] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, kaçırma: 3,48 % (belirsiz: doğru veri yöntemi henüz güvenilir değil) | Tek parti, %95 hata: 150,3 ms [güven aralığı 125–172] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, kaçırma: 1,27 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, %95 hata: 226,9 ms [güven aralığı 196–259] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, kaçırma: 3,48 % (belirsiz: doğru veri yöntemi henüz güvenilir değil) | ✗ |
| A4 | Tempo sıçraması | Hizalama hatası sınıfında 0 | Tempo sıçraması (hakeme göre hizalama hatası): 5 sıçrama | Tempo sıçraması (hakeme göre hizalama hatası): 5 sıçrama | ✗ |
| A5 | Tempo doğru verisi | ≥ 150 başlangıç/kayıt | 150'den az doğru başlangıcı olan kayıt: 2 kayıt | 150'den az doğru başlangıcı olan kayıt: 2 kayıt | ✗ |
| B | Uyum borcu (B1–B4) | UYUM açık madde yok; uyum_kontrol yeşil | — | ✓ B1–B4 kapandı (uyum_kontrol yeşil) | ✓ |
| C | Doğruluk ve güvenilirlik (§4 1–5) | OMR belleği 24 sayfada ≤ 300 MB artış; doğruluk farkı 0 | — | ✓ / gerekçeli ENGEL kabul (K-038): OMR 24 sayfa RSS artışı 2366 → 544 MB (hedef ≤ 300), yığın 1594 → 149 MB, doğruluk farkı 0 (8 eser); puan rengi tek kural, roller, ekran görüntüleri gerçek zincirden | ✓ |
| K1 | Faktöriyel deney (Ek 1 §1) | 8 kombinasyon + hakem satırı; kısa birim ve neden kodları raporlu | — | ✓ 8 kombinasyon + hakem satırı; kısa birim: haksız 11/14 → 4/13 ama yakalama F-c ile %53,6 (15/28; F-c kapalı 4/4) — ele alınacak | ✓ |
| K2 | Test külliyatı (Ek 1 §2) | Dev/test ayrımı; test kümesi kilometre taşı başına bir kez | — | altyapı birleşti; #13 kök nedeni (_yazim, bemollü tonda natürel perde) 2af5acb'de düzeldi; tam üretim yeniden koştu (kuyruk #1, 13,1 dk) ve dev ölçümü tamamlandı (#2, 30,3 dk; eski #14'ün yerine). Test kümesi kilometre taşında bir kez | açık |
| H | Hafıza sistemi | docs/hafiza/; DEVIR A.3 biçiminde; H7 testi geçti | — | ✓ docs/hafiza/ (8 belge, eski yollarda yönlendirme); DEVIR A.3 biçiminde; CLAUDE.md oturum protokolü; YASAKLI-YONTEMLER 21 kayıt; H7 testi geçti (SKILLS.md) | ✓ |
| — | Gerileme | tam_olcum.sh yeşil; hiçbir ölçüt gerilemedi | — | açık | açık |
| — | Sürüm | Hepsi ✓ ya da gerekçeli ENGEL ise v4.N: imzalı APK + web + Türkçe sürüm notu | — | açık | açık |

_Üretildi: `scripts/durum_tablosu.py`, ölçüm commit'i 999f3fc (2026-12-03)._
<!-- DOD-SON -->

## EK3 X2.1 teşhis (dev kümesi, 93 parça; kuyruk #5, 03.12.2026; zincir = v4.1.0-deneme.271)

Ölçüm: `KulliyatX2Test` (`scripts/x2_kulliyat.py` senaryoları; yabancı kaynak aynı odada, DRR 6–12 dB düşük, aynı telefon
mikrofonu). Ham sonuç `testdata-ozel/kulliyat/sonuc/dev/x2.json`. Her satırda değerlendirilemeyen oranı yanında.

| X2 ölçütü | Hedef | Önce (deneme.271) | Değerlendirilemeyen |
|---|---|---|---|
| M-X2.1 korist susarken puanlanan yabancı kare (K-040: konuşma, TV, farklı melodi) | ≤ %1 | %23,6 (n=636 819 kare; aynı x2.json'dan, aynı parti çıkarılarak) | kare %0,1 (dört senaryonun toplamı; senaryo başına ayrı yazılmamıştı) |
| – konuşma (−10 dB) / TV (−3 dB) / farklı melodi (−6 dB) | | %15,2 / %17,5 / %38,0 | |
| – (kapsam dışı, K-040) aynı parti ikinci şarkıcı (−6 dB); eski toplam dördüyle %35,0 | | %69,5 | |
| M-X2.2 yanında melodi, haksız ceza: 0 / 5 / 10 dB | ≤ %5 | %18,9 / %5,5 / %2,2 (temiz %0,5–0,7) | %26,4 / %16,4 / %8,9 (temiz %3,9) |
| M-X2.2 konuşma 5 dB, haksız ceza | ≤ %5 | %3,3 | %17,5 |
| M-X2.3 bağırmadan kırmızı | ≤ %1 | %11,2 (n=187) | %8,6 |
| M-X2.4 gürültüde hata yakalama (hepsi) | ≥ %98 | %97,8 (melodi %96,1; konuşma %98,2; bağırma %99,0) | hatalı notada %24–34 |

**Kök nedenler (puanlanan yabancı karelerin karar dalı, `HedefliYol`):**

| Kök neden (EK3 X2.1 sınıfı) | Kanıt | Pay |
|---|---|---|
| Ses etkinliği tespiti eksik: "bu ses koristin mi?" kapısı yok | YIN'in tek kapısı RMS 0,008 ve güven 0,75; her periyodik ses aday | bütün yabancı kareler |
| YIN'in yabancı sese kilitlenmesi (YIN_UZAK: hedefte ses yok, YIN'in yabancı perdesi koristin yanlış perdesi sayılıyor) | konuşma %59, TV %62, farklı melodi %62 | en büyük |
| Hedefli aramanın yabancı sesin harmoniğini hedef bantta bulması (HEDEFLI_BULDU) | konuşma %22, TV %23, melodi %10, aynı parti %16 | ikinci |
| Rastlantısal yakınlık: yabancı perde hedefin ±150 c'unda (YIN_KABUL) | konuşma %19, TV %16, melodi %28 | üçüncü |
| Başka şarkıcı, aynı parti: perde koristinkiyle aynı (YIN_KABUL %82) | kapsam dışı (K-040: korist o durumda kayıt almaz) | — |
| Kısa sesler (< 150 ms dizi) | konuşmada 8157 kısa / 11 uzun dizi; TV 9566 / 43 | konuşma/TV'de baskın |
| Uzun süreli konuşma/TV | uzun dizi az; ama dizilerin toplamı notaların %46–50'sini puanlatıyor | |
| Kulaklık sızıntısı | sentetik kümede yok; saha paketleri (X0) gerekli | ölçülmedi |
| Eşik ayarı | düzey, periyodiklik, tayf eğimi dağılımları korist ve yabancıda örtüşüyor (keşif: 2 parça) | eşik ayarıyla çözülmez |

**YASAKLI farkı:** Y-1 (hedefte ses yoksa ölçmeme) ve Y-2 (öbür partilerin perdesinde YIN'i arka plan sayma) hedefe ya da
notaya bakarak eliyordu. X2.2 kapısı hedef notaya bakmaz: yalnız koristin kendi ses imzasına (tanıma kaydından tını, düzey,
yakınlık) göre "bu kare koristin mi?" diye sorar. Emin değilse kare `guvenilir=false` (DEG_YOK_ARKAPLAN) olur, susmuş
sayılmaz (kırmızıya dönüşmez, R-5), ama hatası gizlenmez: M-X2.4 ve hatalı notada değerlendirilemeyen oranı birlikte izlenir.

## EK3 X2.2 fizibilite (keşif, ölçüt değil; dev, 15–30 parça, 03.12.2026)

Soru: korist karelerinin %99'u kalacak eşikte, korist susarken yabancı karelerin kaçı "koristin" sayılıyor (hedef M-X2.1 ≤ %1)?

| Kare ayırıcı | Konuşma | TV | Farklı melodi | Aynı parti (K-040 kapsam dışı) |
|---|---|---|---|---|
| WeSpeaker CAM++ gömmesi, 0,5 sn / 1 sn pencere | %85 / %78 | %91 / %89 | %94 / %93 | %98 / %97 |
| WeSpeaker ResNet34 gömmesi, 0,5 sn / 1 sn pencere | %62 / %33 | %81 / %60 | %93 / %87 | %97 / %95 |
| Tanıma kaydına göre kare düzeyi (periyodik kareler) | %81 | %97 | %95 | %97 |
| Yüksek bant (2–5 kHz) harmonikliği (uzaklık) | %97 | %96 | %99 | %99 |

Değerlendirilemedi oranı: bu keşifte kapı uygulanmadı; karar kapısı korist karelerinin %1'ini atacak biçimde kuruldu
(korist tarafında %1 değerlendirilemez). Sonuç: hiçbiri tek başına hedefe yaklaşmıyor; en iyisi ResNet34 1 sn (konuşma %33).
Sınır: sentetik yabancı sesler koristle aynı kaynak-süzgeç sentezleyicisinden geliyor; kimlik gömmesi burada gerçekte
olduğundan kötü görünebilir. **K-040:** kişiye özgü ses imzası eklenmez (Y-21); bu tablo yalnız kayıt içindir.
Yeniden üretim (ölçüm = betik): `python3 -I scripts/x2_fizibilite_gomme.py testdata-ozel/kulliyat/dev <model.onnx> 15`
(WeSpeaker modelleri `testdata-ozel/modeller/`, commit edilmez), `scripts/x2_fizibilite_duzey.py ... 30`,
`scripts/x2_fizibilite_uzaklik.py ... 30` (ikisi 03.12'de yeniden koşuldu, aynı sayılar). Düzey ve uzaklık kapı
bileşeni olarak K-040 (2)'de yeniden değerlendirilir.

## EK3 X2.3 perde çıkarıcı karşılaştırması (keşif; dev, 20 parça, 1244 nota, 03.12.2026)

Doğru perde: nota içi (baştan 80 ms, sondan 40 ms atılır), yazılı perde + doğal sapma + kayma. YIN = PitchTracker'ın
numpy eşi (46 ms pencere, güven > 0,75, medyan 5); SwiftF0 0.3.0 (MIT, 135 KB ONNX, 16 ms kare, güven ≥ 0,5).
Yeniden üretim: `python3 -I scripts/x2_perde_karsilastir.py testdata-ozel/kulliyat/dev <swift_f0 paket dizini> 20`
(paket: `pip download --no-deps swift-f0==0.3.0` tekerleğinin açılmış hali).
"Ölçülemeyen kare" değerlendirilemedi oranıdır (RPA'da yanlış sayılır). Uygulama zincirindeki hedefli arama ve oktav
kararı burada yok: bu ham perde izleyici karşılaştırmasıdır, puan değil.

| Perde senaryosu | Yöntem | RPA ±50 c | RPA ±(50 c + vibrato) | Ölçülemeyen kare | Nota ortancası ±50 c | n kare / nota |
|---|---|---|---|---|---|---|
| sahne arkaplan_temiz | SwiftF0 | %83.8 | %86.8 | %8.2 | %91.6 | 54919 / 1244 |
| sahne arkaplan_temiz | YIN | %53.7 | %54.8 | %26.5 | %71.1 | 37828 / 1244 |
| sahne temiz | SwiftF0 | %96.5 | %98.7 | %0.4 | %99.6 | 54919 / 1244 |
| sahne temiz | YIN | %75.9 | %77.0 | %10.0 | %88.1 | 37828 / 1244 |
| sahne x2/bagirma | SwiftF0 | %94.9 | %97.0 | %0.6 | %98.2 | 54919 / 1244 |
| sahne x2/bagirma | YIN | %71.5 | %72.6 | %13.7 | %85.1 | 37828 / 1244 |
| sahne x2/konusma_5 | SwiftF0 | %82.6 | %85.4 | %6.0 | %92.6 | 54919 / 1244 |
| sahne x2/konusma_5 | YIN | %42.3 | %43.2 | %41.9 | %71.9 | 37828 / 1244 |
| sahne x2/melodi_0 | SwiftF0 | %59.7 | %63.7 | %5.0 | %66.4 | 54919 / 1244 |
| sahne x2/melodi_0 | YIN | %27.0 | %28.8 | %42.3 | %45.5 | 37828 / 1244 |
| sahne x2/melodi_10 | SwiftF0 | %90.0 | %92.5 | %2.6 | %96.7 | 54919 / 1244 |
| sahne x2/melodi_10 | YIN | %60.8 | %62.0 | %21.1 | %78.6 | 37828 / 1244 |
| sahne x2/melodi_5 | SwiftF0 | %79.3 | %82.3 | %4.1 | %87.8 | 54919 / 1244 |
| sahne x2/melodi_5 | YIN | %45.0 | %46.2 | %31.7 | %65.8 | 37828 / 1244 |

Sonuç: SwiftF0 her senaryoda önde (temiz %96,5 / YIN %75,9; konuşma 5 dB %82,6 / %42,3; melodi 0 dB %59,7 / %27,0) ve
ölçülemeyen kare oranını da düşürüyor. M-X2.7 (gürültülü vokalde ≥ %97) henüz tutmuyor. Karar: SwiftF0 çekirdeğe saf
Kotlin olarak alınır (Android ve web aynı kod, ONNX Runtime gerekmez), sonra zincirde KulliyatPuanTest/KulliyatX2Test
ile önce/sonra ölçülür.

**Saf Kotlin SwiftF0 (K-041, 03.12.2026; zincire bağlı değil):** `core/commonMain` `SwiftF0.kt`. Altın test
(`SwiftF0AltinTest`, ONNX Runtime ile, 16 sentetik giriş, 4313 kare / 3790 sesli): en büyük |Δperde| 0,244 cent, |Δgüven|
0,0049 (ölçüt ±1 cent / ±0,01), sesli kararı farklı kare 0. 10 sn ses: JVM 583 ms (RTF 0,058), Node.js 2016 ms (RTF 0,20);
akış (256 ms blok) JVM 1327 ms. Akış gecikmesi 176 ms + blok. Android süresi/belleği zincire bağlanınca ölçülecek (M-X2.8).

## EK3 X2 önce/sonra: YIN ve SwiftF0 (KulliyatX2Test dev, 93 parça; kuyruk #6 / #7, ff9ca93, 03.12.2026)

Kör perde kaynağı dışında zincir aynı (kapı yok). Her satırda değerlendirilemeyen oranı; iyileşme o oranı yükselterek gelmiyor
(SwiftF0'da her senaryoda düşüyor).

| Ölçüt (hedef) | YIN | SwiftF0 | Değerlendirilemeyen YIN / SwiftF0 |
|---|---|---|---|
| M-X2.1 korist susarken puanlanan yabancı kare (≤ %1) | %23,6 | %35,9 | %0,0 / %0,0 (n 636 819) |
| M-X2.1 alt sınıf konuşma | %15,2 | %33,8 | sınıf içinde aynı |
| M-X2.1 alt sınıf TV | %17,5 | %23,4 | sınıf içinde aynı |
| M-X2.1 alt sınıf farklı melodi | %38,0 | %50,5 | sınıf içinde aynı |
| M-X2.2 yanında melodi, haksız ceza (≤ %5) | %8,3 | %6,0 | 0 dB %26,4 / %13,4; 5 dB %16,4 / %5,0; 10 dB %8,9 / %1,4 |
| M-X2.2 yanında konuşma 5 dB, haksız ceza | %3,3 | %1,8 | %17,5 / %3,6 |
| M-X2.3 bağırmadan kırmızı nota (≤ %1) | %11,2 | %5,5 | %8,6 / %5,0 |
| M-X2.4 hata yakalama, gürültülü (≥ %98) | %97,8 | %99,5 | melodi %29,9 / %23,7; konuşma %34,1 / %23,5; bağırma %24,0 / %20,5 |
| Temiz kümede haksız ceza (bilgi) | %0,5–0,7 | %0,03 | %3,8 / %0,2 |
| Ölçüm süresi | 22,8 dk | 90,4 dk | — |

Sonuç: SwiftF0 korist söylerken her ölçütte önde (M-X2.4 hedefi ilk kez tuttu), ama korist susarken yabancı sesi daha iyi
izlediği için M-X2.1 kötüleşti (%23,6 → %35,9). Varsayılan perde kaynağı değişmedi; SwiftF0 ancak kapı ya da ayırma ile
birlikte M-X2.1'i düşürürse varsayılan olur. Puan (KulliyatPuanTest, #8) sürüyor.

## EK3 X2 önce/sonra: puan (KulliyatPuanTest dev, 93 parça; kuyruk #2 YIN / #9 SwiftF0, 03.12.2026)

| Puan ölçütü | YIN | SwiftF0 | n YIN / SwiftF0 |
|---|---|---|---|
| Temiz kayıt, haksız ceza | %0,57 | %0,03 | 3175 / 3294 |
| Temiz kayıt, değerlendirilemeyen | %3,85 | %0,24 | 3302 / 3302 |
| Arkada öbür partiler, haksız ceza | %3,30 | %1,80 | 2996 / 3164 |
| Arkada öbür partiler, değerlendirilemeyen | %9,27 | %4,18 | 3302 / 3302 |
| Hata yakalama (sapma ≥ 80 c) | %100 | %100 | 438 / 441 |
| Oktav hatası yakalama | %94,5 | %100 | 110 / 117 |
| Arkada öbür partiler, oktav yakalama | %91,3 | %100 | 103 / 112 |
| Hatalı notada değerlendirilemeyen | %22,4 | %20,4 | 1077 / 1077 |
| Arkada öbür partiler, hatalı notada değerlendirilemeyen | %27,5 | %22,3 | 1077 / 1077 |
| En kötü parti haksız ceza | %0,94 (Tenor) | %0,11 (Alto) | 426 / 927 |
| Ölçüm süresi | 6,5 dk | 30,3 dk | — |

Sonuç: korist söylerken SwiftF0 puanda her ölçütte önde ve değerlendirilemeyen oranı her satırda düşük (iyileşme o orandan
gelmiyor). Tek engel M-X2.1 (korist susarken yabancı ses %23,6 → %35,9; yukarıdaki tablo). SwiftF0 bir kare kapısıyla
birlikte M-X2.1'i en az YIN düzeyine indirirse varsayılan olur.

## EK3 X2 kare kapısı keşfi (K-040 madde 2; keşif, ölçüt değil; dev, 15 parça, 03.12.2026)

Hedef notaya bakmayan öznitelikler birlikte: SwiftF0 güveni, kesintisiz perde dizisi (16 ms kare), düzey (dBFS, 32 ms),
alçak/yüksek bant harmonikliği. Korist susarken (sus_*) yabancı sesli karelerden kapıdan geçen pay; korist (temiz) kalan
≥ %95 koşuluyla en iyi eşik takımları. n: korist 46 145, konuşma 29 904, TV 19 705, farklı melodi 41 952 sesli kare.
Yeniden üretim: `python3 -I scripts/x2_kapi_kesif2.py testdata-ozel/kulliyat/dev <swift_f0 paket dizini> 15`

| Eşik takımı | Korist kalan | Konuşma geçen | TV geçen | Farklı melodi geçen |
|---|---|---|---|---|
| güven 0,5, dizi ≥ 7, düzey ≥ −30 dBFS | %95,2 | %26,6 | %63,1 | %54,6 |
| güven 0,5, dizi ≥ 19, düzey ≥ −32 dBFS | %95,8 | %19,7 | %25,1 | %65,7 |
| güven 0,5, dizi ≥ 13, düzey ≥ −32 dBFS | %96,8 | %29,8 | %44,2 | %68,3 |
| güven 0,5, dizi ≥ 19, düzey ≥ −35 dBFS | %96,8 | %29,8 | %27,4 | %80,4 |

Sonuç: kare düzeyinde hedefe bakmayan kapı, koristin %95'ini korurken yabancı seslerin en az %55'ini geçiriyor (en kötü
sınıf); M-X2.1 ≤ %1 için yetmez. Yüksek bant harmonikliği 15 parçada ayırmadı (korist %10'luk dilimi 0,27). Düzey mutlak
dBFS'tir (telefona ve kazanca bağlı); ürüne bu biçimde girmez. Sıradaki: yöntem 3 (nota bilgili ayırma), sonra gerekirse
gerekçeli ENGEL (K-040 madde 4).

## EK3 X2 ses türü sınıflandırıcısı fizibilitesi (K-043; keşif, ölçüt değil)

Hazır AudioSet sınıflandırıcıları ONNX'e çevrildi, log-mel ön işlemesi numpy ile yazıldı (özgün TF / torch çıktısıyla en büyük
fark: YAMNet puanı 1,0e-5, EfficientAT logiti 2e-5). Dev, 15 parça; pencere 1 sn (YAMNet 0,975 sn, adım 0,48 sn; EfficientAT
adım 0,5 sn). Korist eşiği: temiz pencerelerin %95'i kalır. Hedef notaya bakılmaz (Y-1). n (pencere, YAMNet / EfficientAT):
korist 1693 / 1627, konuşma 1458 / 1391, TV 1735 / 1652, başka şarkıcı 1729 / 1650; melodi_5 ve konusma_5 korist 1693 / 1627.
Yeniden üretim: `python3 -I scripts/x2_siniflandirici_fizibilite.py testdata-ozel/kulliyat/dev <model dizini> <swift_f0 paket> 15`

| Aday ve özellik | Lisans (kod / ağırlık) | ONNX | Süre / ses sn (1 çekirdek) | Katmanlar |
|---|---|---|---|---|
| aday YAMNet | Apache-2.0 / Apache-2.0 | 14,9 MB | 8,0 ms | 27 Conv (BN katlı, derinlemesine), ReLU, ortalama havuz, Dense |
| aday EfficientAT mn04_as | MIT / MIT (GitHub sürümü) | 4,0 MB | 7,0 ms | MobileNetV3: Conv, HardSwish, ReLU, SE (Gemm, Sigmoid), Dense |
| aday EfficientAT mn01_as | MIT / MIT | 0,6 MB | 6,1 ms | mn04 ile aynı, dar |
| aday EfficientAT mn10_as | MIT / MIT | 19,5 MB | ölçülmedi | 1 sn pencerede bozuk (özgün torch'ta da en büyük logit 104); dışarıda |

| Aday ve kural (pencere) | Korist kalan | Konuşma geçen | TV geçen | Başka şarkıcı geçen | melodi_5 korist kalan | konusma_5 korist kalan |
|---|---|---|---|---|---|---|
| YAMNet şarkı − konuşma (eğitimsiz) | %95,0 | %71,7 | %85,0 | %83,9 | %98,5 | %98,8 |
| mn04 şarkı − konuşma (eğitimsiz) | %95,0 | %56,1 | %71,1 | %86,0 | %97,8 | %89,7 |
| mn01 konuşma yok (eğitimsiz) | %95,0 | %57,8 | %70,6 | %88,6 | %96,1 | %89,5 |
| YAMNet lojistik, bütün logitler (3 kat ÇD) | %88,7 | %6,8 | %25,6 | %57,6 | %85,6 | %58,8 |
| mn04 lojistik, bütün logitler (3 kat ÇD) | %83,8 | %0,1 | %0,2 | %5,0 | %54,9 | %21,3 |

| Birleşim (SwiftF0 sesli karesi) | Korist kalan | Konuşma geçen | TV geçen | Başka şarkıcı geçen | melodi_5 korist kalan | konusma_5 korist kalan |
|---|---|---|---|---|---|---|
| mn04 lojistik + güven 0,5 | %95,0 | %0,4 | %0,9 | %19,9 | %80,6 | %47,0 |
| mn04 lojistik + güven 0,5, dizi ≥ 13 | %95,1 | %0,8 | %1,0 | %26,0 | %71,3 | %47,6 |
| mn01 lojistik + güven 0,5 | %95,0 | %4,1 | %2,6 | %42,7 | %87,1 | %61,9 |
| YAMNet lojistik + güven 0,5, dizi ≥ 19 | %95,3 | %24,2 | %25,6 | %82,3 | %74,6 | %71,7 |

Kare n: korist 46 145, konuşma 29 904, TV 19 705, başka şarkıcı 41 952, melodi_5 44 288, konusma_5 43 140. Birleşimde
sınıflandırıcı eşiği, çapraz doğrulama puanlarının korist %5 diliminden seçildi (eşik seçimi örneklem içi; kapı keşfiyle aynı).

Sonuç: hazır sınıf olasılıkları tek başına ayırmıyor (eğitimsiz kurallarda en iyi sınıf bile %56 geçiyor; sentetik korist
çoğunlukla "Music" diye etiketleniyor). Ayırma, bu külliyatta eğitilen lojistik katmandan geliyor: mn04 ile konuşma ve TV
%1'in altına iniyor, ama başka şarkıcı %20–26 kalıyor ve korist söylerken yabancı varsa korist karesinin yarısı atılıyor
(konusma_5 %47 kalır: "değerlendirilemedi" oranı yükselir). Lojistik katman sentezleyicinin konuşmasına ve odasına göre
öğrendi; gerçek sese genellemesi ölçülmedi. Lojistik eşiği çapraz doğrulamada korist %95'i tutmuyor (%84–89).

## İş dağılımı

- Ana oturum: A1/A2 (faktöriyel deney, puanlama), ölçüm kuyruğu çalıştırıcısı, birleştirmeler, sürüm.
- Alt ajanlar (en fazla 3, worktree): E1 güvenli içe aktarma; E2 tek parti algılama; §4 doğruluk/OMR belleği.

## Aktif iş

- Devir (03.12.2026 21:30): yeni oturum `docs/hafiza/DEVIR.md`'den başlar. Sıra X0 → X1 → X2 → X3 → X4 → E4 (K-038, K-040).
- Son önizleme v4.1.0-deneme.273 (X0 + X1). Sıradaki önizleme: E4 + X3 + X1 eser silme düzeltmesi (a857897), CI yeşil olunca.
- Kuyruk: #11–#14 X2 mn04 kapısı, dışarıda tutulan değerlendirme (dev tek sıralı 46 parça; lojistik katman çift sıralı 47
  parçayla eğitildi, `testdata-ozel/x2kapi/`). #11/#12 kapısız SwiftF0, #13/#14 kapılı. Çalışan alt ajan yok.
- G7 A3–A5 sentetik külliyat önce/sonra (KulliyatTempoTest dev, 93 parça; #2 önce / #10 sonra 8d3386f; değerlendirilemeyen
  %0, hizalama güveni kapsamı %100 her ikisinde): tek kaçırma %18,5 → %18,3, tutti kaçırma %19,7 → %19,5, tek medyan
  13,0 → 13,0 ms, tek p95 619,1 → 622,3 ms, yol örtüşmesi %99,6 → %99,6. Etki yok denecek kadar küçük; A3–A5 gerçek
  kayıtları hedefliyor, DoD A3–A5 satırları ancak `testdata-ozel/ses` geri gelince GercekPuanTest ile ölçülür.

## OMR belleği önce/sonra (G7 §4.4, K-035; JVM, 24 sayfa, fp32)

- Yığın tepesi: önce (v3.0) 1594 MB → sonra 149 MB (çöp toplama sonrası 19 MB).
- RSS artışı tepesi: önce 2366 MB → sonra 544 MB; hedef ≤ 300 MB, gerekçeli ENGEL olarak kabul (K-038).
- Nota okuma doğruluğu farkı (8 eser): 0 nota (hedef 0).

Kalan 544 MB: modeller ~141 MB, JVM yığını 70–135 MB, kodlayıcı ara tensörleri ~250 MB (sabit 256 × 1280 girdi).
Süreler makine yüklüyken alındı (geçersiz). Android PSS kesin değeri CI emülatör işinde (`OmrBellekTest`).

## Ölçüm kuyruğu (GOREV-7 EK1 §5)

Ağır işler (tam ölçüm, faktöriyel deney, test kümesi, emülatör, performans) yalnız kuyruktan çalışır. Alt ajan ekler:
`python3 scripts/olcum_kuyrugu.py ekle --ad "..." --tur faktoriyel --komut "..." --dizin .`; ana oturum tek
çalıştırıcıyı açar: `python3 scripts/olcum_kuyrugu.py calistir`. `scripts/tam_olcum.sh` kuyruk dışından çağrılınca
kendini kuyruğa ekler. Aşağıdaki blok çalıştırıcı her iş başlayıp bittiğinde yenilenir; elle düzenleme.

<!-- KUYRUK-BAS -->
_`python3 scripts/olcum_kuyrugu.py durum --progress` ile güncellenir; son güncelleme 2026-12-03 20:22._

Bekleyen 3, çalışan 1.

- #1 EK1 §2 külliyat üretimi (tam, #13 yeniden) (diger, ekleyen nota-uyumu): bitti, 13.1 dk
- #2 EK1 §2 külliyat dev ölçümü (#14 yeniden) (diger, ekleyen nota-uyumu): bitti, 30.3 dk
- #3 EK3 X2.5 yabancı ses külliyatı üretimi (diger, ekleyen nota-uyumu): bitti, 10.8 dk
- #4 EK3 X2.1 teşhis: KulliyatX2Test dev (önce, v4.1.0-deneme.271 zinciri) (diger, ekleyen nota-uyumu): iptal
- #5 EK3 X2.1 teşhis: KulliyatX2Test dev (önce; ölçüm kopyası) (diger, ekleyen nota-uyumu): bitti, 23.4 dk
- #6 EK3 X2 önce: KulliyatX2Test dev, YIN (K-040 kapsamı, ff9ca93) (diger, ekleyen nota-uyumu): bitti, 22.8 dk
- #7 EK3 X2.3 sonra: KulliyatX2Test dev, SwiftF0 (ff9ca93) (diger, ekleyen nota-uyumu): bitti, 90.4 dk
- #8 EK3 X2.3 sonra: KulliyatPuanTest dev, SwiftF0 (ff9ca93) (diger, ekleyen nota-uyumu): başarısız; çalıştırıcı durdu (pid 16963), iş yarım kaldı; yeniden eklenmeli
- #9 EK3 X2.3 sonra: KulliyatPuanTest dev, SwiftF0 (ff9ca93; #8 yeniden, çalıştırıcı süre sınırında öldü) (diger, ekleyen nota-uyumu): bitti, 30.4 dk
- #10 G7 A3–A5 sonrası: KulliyatTempoTest dev (8d3386f) (diger, ekleyen nota-uyumu): bitti, 1.4 dk
- #11 EK3 X2 önce (dışarıda, dev tek yarı): KulliyatX2Test SwiftF0 kapısız (b90e2e7) (diger, ekleyen nota-uyumu): çalışıyor, 0.0 sn
- #12 EK3 X2 önce (dışarıda, dev tek yarı): KulliyatPuanTest SwiftF0 kapısız (b90e2e7) (diger, ekleyen nota-uyumu): bekliyor
- #13 EK3 X2 sonra (dışarıda): KulliyatX2Test SwiftF0+mn04 kapı, çift yarı ağırlık (b90e2e7) (diger, ekleyen nota-uyumu): bekliyor
- #14 EK3 X2 sonra (dışarıda): KulliyatPuanTest SwiftF0+mn04 kapı, çift yarı ağırlık (b90e2e7) (diger, ekleyen nota-uyumu): bekliyor

Biten işlerin süreleri (tür başına son koşu):

- diger: #10 G7 A3–A5 sonrası: KulliyatTempoTest dev (8d3386f), 1.4 dk

Bütçe aşımları:

- yok
<!-- KUYRUK-SON -->

## Oturum başlangıcı (her yeni oturumda)

1. Skill'ler: `SessionStart` hook'u `scripts/skills_kur.sh`'i çalıştırır (`.claude/settings.json`). Hook çalışmadıysa elle çalıştır. Skill'ler `.claude/skills/` altındadır (git dışı); Skill aracında görünmüyorsa `SKILL.md`'yi Read ile okuyup uygula.
2. Gerçek test dosyaları: `testdata-ozel/` (git dışı, **asla commit edilmez**). Bulut oturumu yeniden başlarsa bu klasör boş olur; Ekrem'in yüklediği PDF'ler `/root/.claude/uploads/<oturum>/` altındadır, `testdata-ozel/<ad>.pdf` olarak kopyala (dosya adındaki `xxxxxxxx-` önekini at). Doğru notalar `testdata-ozel/dogru/*.txt` (kaybolursa `docs/GERCEK-TEST-SONUCLARI.md`'deki kapsamla yeniden yazılmalı).
2b. Gerçek ses kayıtları (Ek görev 3): `testdata-ozel/ses/` (git dışı). Oturum yeniden başlarsa `/root/.claude/uploads/31fa8276-c72a-5873-aaf7-767fae8e3ac6/` altındaki `*.wav, *.m4a, *.mp3` dosyalarını, adlarındaki `xxxxxxxx-` önekini atarak oraya kopyala. Orada da yoksa Ekrem'den yeniden yüklemesini iste. Doğrulama: `testdata-ozel/ses/manifest.json` SHA-256 (`python3 scripts/ses_envanteri.py` yeniden üretir; karşılaştırma için önce eskisini sakla).
3. Ölçüm: `python3 scripts/gercek_olcum.py --etiket "<ne değişti>" [--eser a,b]` → `docs/GERCEK-TEST-SONUCLARI.md`.
4. Yerel derleme: Android SDK `/opt/android-sdk` (yoksa `docs/hafiza/KARARLAR.md` K-003), `local.properties` içinde `sdk.dir`. Kotlin/JS için `-PyerelNode`.

## Açık sorunlar / ENGEL

- Görev 6'dan devreden ENGEL'ler (T1, T2, T7, T9) bu görevin A1–A5 maddeleridir (yukarıdaki tablo).
- GitHub Actions artifact'ları bu oturumdan indirilemiyor (ağ politikası); CI çıktıları günlükten okunuyor.

## EKREM'İN KARARI GEREKİYOR

- (şu an yok) T11 kararı verildi (02.12.2026): şarkı sözü okuma deneysel kalır, uygulamaya bağlanmaz; doğruluk ≥ %95 olursa yeniden değerlendirilir.

## EKREM'İN YAPMASI GEREKENLER

1. Pages: kod tarafında ayar gerekmiyor (son yayın başarılı). Sayfa yine açılmazsa: Settings → Pages → Build and deployment → Source: "GitHub Actions" seçili olmalı.
2. Gerçek cihaz testleri: `docs/CIHAZ-KONTROL.md` D1–D9 (20 dakikalık plan §G'de hazırlanacak).
3. ~~`main` dalını koru~~ Yapıldı (01.12.2026): "main koruması" kural seti etkin; silme ve zorla itme yasak, `uyum` ve `build` kontrolleri ve PR zorunlu (GitHub API ile doğrulandı).
4. **20 dakikalık cihaz testi:** `docs/CIHAZ-TESTI-20DK.md` (S25+, Tab S10+, iki cihazlı hoparlör, Mac Safari ve iOS Simülatörü). Doldurup bana gönder.
5. **Uzaktan gerçek cihaz (isteğe bağlı; yapmazsan iş durmaz):**
   - Firebase Test Lab: console.firebase.google.com → Google hesabınla gir → **Proje ekle** (ad: nota-uyumu, Analytics'i kapat) → soldan **Test Lab** → **İlk testini çalıştır** → **Robo** → sürüm sayfasındaki APK'yı yükle → cihaz olarak bir Samsung seç → **Başlat**. Ücretsiz Spark planı kredi kartı istemez; günlük sınırlı sayıda gerçek cihaz testi verir. Sonuç sayfasının bağlantısını bana gönder.
   - BrowserStack açık kaynak programı: browserstack.com/open-source → **Apply** → GitHub hesabınla başvur, depo adresini yaz (github.com/iwillcodesomething/nota-uyumu). Onaylanırsa gerçek iPhone'da web oynatıcıyı deneyebiliriz.
6. **Kızılcıklar için arka plansız tek parti kaydı (isteğe bağlı, DoD 3 için):** her partiden birinin kulaklıkla, yalnız kendi partisini söylediği kayıt (telefonla, sessiz oda). Gönderirsen DoD 3'ü onlarla ölçerim.

## Tamamlandı (kapanan görevler, özet)

Kapanan görevlerin tabloları git geçmişinde; özetler `docs/olcumler/gorev-ozetleri.json`'dan üretilir.

<!-- ESKI-BAS -->
- **Koro v1 (PR #4, #5; v2.2.38):** Koro Paketi, Eser Hazırla, düzeltme ekranı, KMP çekirdek, web oynatıcı.
- **Görev 2 + Ek görev 1–2 (PR #6; v2.3.100):** piyanolu partisyonlar (koro doğruluğu ≥ %97,7, piyano karışması 0), tempo haritası, perde bozulmadan yavaşlatma, tasarım, `.notauyumu` uzantısı, hoparlörle puanlama (K-017).
- **Ek görev 3 (PR #7; v2.3.124):** kayıt tanıma ve özeti, ayrı parti kayıtları, gerçek kayıtla ölçümler (`docs/GERCEK-TEST-SONUCLARI.md`).
- **Görev 3 + EK (PR #8; v2.4.211):** 12 DoD maddesinden 4'ü ✓ (form işaretleri, ölçü yolu, sınır gösterimi, hizalama güveni); kalanlar Görev 4–5'e devredildi. Son tablo: `git show 54cde5d:PROGRESS.md` (Görev 3 ölçüm tablosu).
- **Görev 4 (PR #9; v2.5.222):** ±25 cent, birim düzeyinde merkez perde, Eşliksiz söyle (K-024), kayıttaki tempo %100, web KVKK onayı. Bisiklet haksız ceza %0; Kızılcıklar ENGEL (arka plan). Son tablo: `git show 54cde5d:PROGRESS.md`.
- **Görev 5 (PR #10; v2.6.246):** 16 maddeden 11'i ✓ (T3–T6, T8, T10, T12–T16), 5 ENGEL: T1 (haksız ceza Soprano %27,6 → %7,5, Bas %23,4 → %9,4), T2 (%98,8), T7 (93 → 20 sıçrama), T9 (kısmen), T11 (%88,1). Geçmiş temizlendi (T16). Son tablo: `git show 54cde5d:PROGRESS.md`.
- **Görev 6 (PR #11; v3.0.259):** D1–D6 ✓ (korist modu, parti hatırlama, 2 dokunuşta ilk ses, güncelleme, dayanıklılık, performans); 4 ENGEL: T1 (Bas %7,8), T2 (%98,8), T7 (5 hizalama sıçraması), T9 (tutti %95 226,9 ms). Son tablo: `git show 67d861e:PROGRESS.md`.
<!-- ESKI-SON -->
