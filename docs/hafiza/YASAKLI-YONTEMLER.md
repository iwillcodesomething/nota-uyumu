# Denenip geri alınan yöntemler (tekrarlanmaz)

Burada ölçümle denenmiş ve iyileştirmediği için geri alınmış yöntemler durur. Aynı yöntemi yeniden denemek isteyen,
önce buradaki farkını yazar (GOREV-7 §2, GOREV-v4-EK2 §0.2). Kaynak: commit mesajları ve GERCEK-TEST-SONUCLARI.

| # | Yöntem | Ne zaman | Ölçüm (önce → sonra) | Neden geri alındı |
|---|---|---|---|---|
| Y-1 | Hedefte (hedefli kanıtta) ses yoksa ölçmeme (YIN'e düşmeden boş) | G5 T1 | canlı gösterge yanlış söyleyişte boş; e2e 3 hata | ürün davranışını bozdu |
| Y-2 | Öbür partilerin o anki perdesindeki YIN ölçümünü arka plan sayma | G5 T1 | Soprano haksız ceza %7,5 → %10,0 | iyileştirmedi |
| Y-3 | Oktav adayını hedefli kanıtla (HedefliPerde) doğrulama | G5 T1 | oktav yakalama %98,3 → %95,7 | gerileme |
| Y-4 | 35–150 c'de YIN'i hedefli kanıtla değiştirme | G6 T1 | Bas %8,5; belirsizlik Alto 5 → 96 c, Bas 10 → 112 c | gerileme |
| Y-5 | "Tepe sahibi" kuralı (refineOnsets) | G6 T7 | hata yakalama %98,8 → %98,6, payla %99,1 → %98,8 | kapalı (tepeSahibi=false) |
| Y-6 | Yumuşak tempo çapa zinciri | G6 T7 | Kızılcık Bas haksız %9,9 → %12,8 | kapalı (capaCeza=0) |
| Y-7 | Tuttide partilerin başlangıç olasılıklarını toplama | G6 T9 | %95 214 ms, kaçırma %4,02 | iyileştirmedi |
| Y-8 | Uzlaşma yoksa çapa kurmama | G6 T9 | %95 229 ms, kaçırma %4,62 | iyileştirmedi |
| Y-9 | Aynı perdeli birleştirmeyi yalnız legato/bağla sınırlama | G5 T10 | Bisiklet %0 → %1,0, Soprano %6,4 → %11,0 | gerileme (K-026) |
| Y-10 | Kare düzeyinde kısıtlı DTW (yerel hizalama, deneme 1) | G7 A3 | tek parti %95 150,3 → 152,2 ms | gerçek değişimleri sildi |
| Y-11 | Aday tepeler arasında kısıtlı zincir (yerel hizalama, deneme 2) | G7 A3 | tek parti %95 → 162,0 ms | gerileme |
| Y-12 | Plato/vibrato merkezi (F-a) | G7 Ek 1 §1 | haksız ceza ana etkisi +1,36 puan (000: %7,83 → 100: %9,34) | gerileme |
| Y-13 | Güvenlik kuralı: plato yok ya da ölçer belirsiz → değerlendirilemedi (F-b) | G7 Ek 1 §1 | hata yakalama +0,14 ama değ. yok +1,08, hata eklenen notada değ. yok +2,24 puan | iyileşme değerlendirilemeyeni artırarak geldi (kabul edilmez) |
| Y-14 | A1 ilk sürümleri (plato/vibrato/portamento kurallarıyla merkez, v1–v2) | G7 A1 | Kızılcık Bas haksız %9,1; değ. yok > %10 | gerileme; yerine faktöriyel deney |
| Y-15 | OMR kodlayıcısını 8 bite nicemleme | G7 §4.5 | koro doğruluğu 0,9945 → 0,9937; parti eşleme 1,0 → 0,9917 | Ek 1 §3 doğruluk korumasını geçmedi |
| Y-16 | OMR kodlayıcısını 16 bite indirme ve APK küçültme | G7 §4.5 | doğruluk 8 eserde aynı; risk yalnız 8 eserle sınanmıştı | Ekrem kararı K-035: modeller 32 bit, tek APK |
| Y-17 | Yankı silici (PBFDAF) hoparlör zincirinde | G3 EK §4.3 | gürültülü odada haksız ceza %0 → %0,4; öbür koşullarda fark yok | iyileştirmedi (K-017) |
| Y-18 | Hoparlörden çalarken puanlama | G4 | gerçek sesle orta/yüksek seste haksız ceza %11–39 | kapatıldı, yerine Eşliksiz söyle (K-024) |
| Y-19 | Hakem güncellemesini (KAYIT_SAPMASI) ölçüte katmak | G7 A1 | 4 kayıtta yalnız 2 nota, biri zayıf kanıt; Bas %7,53 → %6,97 | kanıt yetersiz, ölçüte katılmadı |
| Y-20 | OMR girdi bölmesini (tile) küçültmek | G7 K-035 | model girdisi sabit 256×1280 | uygulanamaz (modele dokunmadan) |
| Y-21 | Kişiye özgü ses imzası (WeSpeaker CAM++/ResNet34 gömmesi, tanıma kaydı, enrollment) ile kare kapısı | EK3 X2.2 | korist %99 kalırken susma anında geçen yabancı kare: CAM++ 1 sn %78–97, ResNet34 1 sn %33–95 (`scripts/x2_fizibilite_gomme.py`) | kapsam dışı (K-040): ses imzası ve 25–28 MB model eklenmez |
| Y-22 | X2'de nota bilgili ayırma (arkada başka şarkıcı / başka parti için) | EK3 X2 | denenmedi; mn04 kapısıyla başka şarkıcı geçen %5,0 (3 kat ÇD, dev) | kapsam dışı (K-045): korist sessiz ortamda söyler; X4 parti ayırma ayrı iş |
| Y-23 | X3 (c) kayıttan alt partide eşlemeyi son çapada kesmek (çapa dışı pay 1,5 → 0,5 sn) | EK3 X3 (c) | 3 dev parça × 4 parti (seçim altkümesi): doğruluk %93,5 → %93,5, çıkarılamayan %4,6 → %4,9; fazla notaların nedeni çapa sınırı değil ifade kayması (Bas) | geri alındı (8443b15 öncesi denendi) |
| Y-24 | X4 nota başı: lojistik model; 32 gizli birim; güçlü L2 (0,01) | EK3 X4 (A) | eğitim yarısı 20 parça iç doğrulama F1: lojistik %87,40 / 16 birim MLP %93,31; 32 birim %92,64; L2 0,01 %95,92 / 1e-4 %96,96 | 16 birimli MLP, L2 1e-4 tutuldu |
| Y-25 | X4 (A) bölütleyiciye Basic Pitch onset'i eklemek | EK3 X4 (A) | dev 10 parça duman: F1 %86,23 → %84,48 (değ. yok nota %0,20 aynı) | geri alındı; zincirde Basic Pitch gereksiz |
| Y-26 | X3 (c) çıkarmada SESLI eşiğini 0,18 → 0,22 (sus pasajında yanlış 'çıkarılamadı' için) | EK3 X3 (c) | 6+6 dev parça: seçim %95,9 → %96,2 (çık. %2,8 → %1,4), rapor %95,6 → %95,6 (656/686 → 654/684), Bas %93,7 → %93,0 | geri alındı; göreli gürültü tabanı denenmedi |
| Y-27 | X4 (A) nota başı: yalnız bağlamı ±8 → ±12 kare; yalnız vibrato/perde kırılması özellikleri; tekrar başı karelerine ×3 ağırlık; bol_esik 0,85; yalnız tayf şekli | EK3 X4 (A) | çift yarı D+O 40 (iki tohum) F1, taban %97,56 / %97,15: bağlam %97,41 / %97,14; vibrato %97,11; ×3 ağırlık %97,74 (±12), %97,82 (±8); bol_esik %97,85 (birleşik 19 → 16, sahte bölme artar); tayf şekli %97,74 / %97,64; değ. yok %0,10 aynı | geri alındı; seçilen birleşim (tayf + vibrato + ikinci fark, ±12) %97,95 |
| Y-28 | X4 (C) parti tanımada ayırma payını tek başına (Basic Pitch'te bulunma şartı olmadan) kullanmak; ayırma yolunda ≥ 2 bulunan nota şartı; maliyetçe yakın "çok partili" eşleme adayını seçmek | EK3 X4 (C) | dev 21 parça (313 kayıt), eşik 0,10–0,25: çok partili %99–100 ama tek parti %84,6–96,6, Bas %67–91, sahte parti %0,9–4,8 (ayırma komşu perdeye/harmoniğe sızar); ≥ 2 nota: dev 36 parça çok %94,4, ikili %95,1 (1 nota: %97,8 / %97,9); yakın aday: +1 kayıt, ayırmayla birlikte ek kazanç 0 | geri alındı; seçilen: bulunan ≥ 1 özgü nota + pay ≥ 0,12 |
| Y-29 | X4 (A) nota başı: öğrenilen 2. aşama sınır sınıflandırıcısı (lojistik, elle + kare özellikleri); vibrato yeniden başlama tepesinden ek bölme adayı; 1. aşamada iki tohumun olasılık ortalaması | EK3 X4 (A) | çift 47 parça, iki tohum ortalaması, taban %98,06 (değ. yok aynı): sınıflandırıcı en iyi %98,37 (kural %98,38 ile aynı, daha karmaşık), elle özelliklerle %98,25; ek bölme adayı 818 adayın 3'ü doğru, %98,36 → %98,37; olasılık ortalaması %98,05 (tepeler 0,93 altına iner, birleşik 20 → 24) | uygulanmadı; seçilen: geniş birleştirme + vibrato gecikmeli bölme kuralı |
| Y-30 | X2 yöntem 5: nota içindeki kısa ani sıçrama bölütünü (≤ 1 sn, bağlamdan ≥ 300 c uzak, ≥ 5 dB yüksek) nota perdesinden dışlamak (hedefe bakmadan) | EK3 X2 (K-047) | çift yarı vekil, yöntem 3 kapısı: bağırmadan kırmızı %14,74 → %5,56–7,45 (hiçbir ayarda ≤ %1 değil); gerçek oktav hatası yakalanan nota 69 → 37–68, hatalı notada değ. yok %0 → %2,01; yöntem 4 kapısıyla birlikte %1,05 → %1,06 | geri alındı (031eb83); gerçek oktav hatalarını gizliyor |
| Y-31 | X4 (C) tepe belirginliğinde: önceki notalar için ayrı yankı penceresi (0,8 / 1,2 sn); ESIK_C 160 ya da TEPE_C 80 / ESIK_C 200; eşzamanlılık 0,5 sn; çift sayıda notada alt orta değer; tepe düşükken Basic Pitch'in "var"ını reddetmek | EK3 X4 (C) tur 2 | dev çift yarı: 1,2 sn yankı çok partili %100 → %99,4, sahte %0,1 → %0,2; ESIK_C 160 tek %99,1, sahte %0,3; TEPE_C 80 tek %99,1–99,4; 0,5 sn platoyu daraltır; alt orta ayrım payını sıfırlar; reddetme sahteyi değiştirmedi | koda girmedi (seçilen: TEPE_ESIK 9, en az 2 nota) |
| Y-32 | X4 (B) özgün koşulda atlama ölçüsü olarak ham ayırma payı, sabit şablonlu (W) pay, NMF'siz çakışmasız harmonik enerjisi; sentetik kalibrasyonun 12 harmonikli / piyanosuz çeşitleri; atlama eşiği 0,0 dB | EK3 X4 (B) tur 3 (K-047 b) | dev çift yarı: özgün −0,79…+0,06 (bozulan ≥ %21); harmonik enerjisinde parti yanlılığı ±10 dB; eşik 0,0 dB özgün +0,04 ama eşit 8,54 → 5,96 | koda girmedi (seçilen: baskınlık ≥ 1,5 dB, özgün −0,32) |

Anahtar sözcükler (arama için): oktav, hedefli, YIN, tepe, arka plan, hoparlör (K-024: puanlama kapalı), AEC (K-017:
yankı silici bağlanmadı), gürültü (bu tabloya EK2 E3'te eklenecek), ses imzası / konuşmacı gömmesi / enrollment (Y-21, K-040), başka şarkıcı / nota bilgili ayırma (Y-22, K-045), alt parti çapa (Y-23), alt parti sesli eşiği (Y-26), nota başı / onset (Y-24, Y-25, Y-27, Y-29), parti tanıma / ayırma payı / tepe belirginliği (Y-28, Y-31), ayırma atlama / baskınlık (Y-32), sıçrama / aykırı perde / medyan (Y-30).
