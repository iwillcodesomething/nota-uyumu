# Puanlama kabul ölçümü (Bitti tanımı A)

Soru: koro koristi robot gibi söylemediği için YANLIŞ sayılıyor mu, yarım ses ve üstü yanlış nota yakalanıyor mu, hata
komşu notaya taşıyor mu? Öğretmen toleransı ±25 cent.

## Nasıl ölçülüyor

- `core/src/jvmTest/.../PuanlamaKabulTest.kt`, ses `InsanSesi.kt` (test yardımcısı). Gerçek kayıt yok, ağ yok; her şey
  tohumdan belirlenimci üretilir.
- Melodi `InsanSoyleyici.melodi` ile, dört partinin aralığında (Soprano 60–79, Alto 55–74, Tenor 48–67, Bas 40–60 MIDI).
  Ses: partiye göre ölçekli ünlü formantları (külliyat sentezindeki), nota başına rastgele ünlü, şarkıcı formantı, hafif
  genlik titremesi, oda gürültüsü.
- Ses ürünün Söyle sonrası zincirinden geçer: `SoyleSonrasiOlcum.olc` (SwiftF0 + mn04 kapısı, `X2Ayar.URUN`) →
  `oktavla` (Basic Pitch kanıtı) → `puanla` (`ScoringSettings.toleransla(25.0)`). Ölçer de ölçüme girer.
- Kırmızı: değerlendirilen ve doğruluğu < 0,5 (sonuç ekranıyla aynı). Gri (değerlendirilemedi) doğru sayılmaz.
- Senaryolar: `temel` (vibrato 55 c, nota başı σ 35 ms, legato kayış, akort kayması ±15 c), `vibrato` (80 c),
  `giris150` (kayıt boyu ve cümle girişi ±150 ms), `hizli` (120–144 vuruş/dk, sekizlik ve onaltılık legato), `nefes`
  (nota sonunda 120–240 ms kesik ve nefes sesi), `uzun-dusus` (uzun notada 20 c düşüş, %40 ses azalması).
- Yanlış söyleyiş: her melodide 4 nota (≥ 200 ms, komşularından farklı perdede) ±100 c (%70) ya da ±200 c.
- Ölçütler: doğru kabul (doğru notalardan değerlendirilen ve kırmızı olmayan / bütün notalar) ≥ %95; yakalama (yanlış
  notalardan kırmızı olan) ≥ %90; taşma (yanlış notanın, doğru söyleyişte kırmızı olmayan komşusundan yanlış söyleyişte
  kırmızı olan) ≤ %5.
- CI: ana iş akışının `:core:jvmTest` adımında her koşuda; tablo iş özetine (GITHUB_STEP_SUMMARY) ve
  `core/build/puanlama-kabul.md`'ye yazılır. Süre yaklaşık 9 dk. Taban çizgisinin altına inerse test düşer
  (kabul < %97, yakalama < %95,8, taşma > %1,5); hedefler raporlanır.
- Ortam değişkenleri: `KABUL_TOHUM` (tohum sayısı, 2), `KABUL_TOHUM_BAS` (ilk tohum, 0; dışarıda tutulan yarı 10),
  `KABUL_SENARYO`, `KABUL_AYAR=k107-kapali|k107-acik`, `KABUL_TESHIS=1` (taşma satırları).

## Sonuç (12.12.2026, K-107 sonrası, tohum 0–1, 2.680 doğru nota, 192 yanlış nota)

| Ölçüt | Değer | Hedef |
|---|---|---|
| Doğru söylenen nota doğru sayılıyor | %98,1 | ≥ %95, tuttu |
| Yanlış nota yakalanıyor | %96,9 | ≥ %90, tuttu |
| Komşu notaya taşma | %0,8 | ≤ %5, tuttu |
| Gri (bilgi) | %1,6 | |

Parti: Soprano kabul %99,3 / yakalama %95,8; Alto %97,2 / %97,9; Tenor %98,0 / %97,9; Bas %98,0 / %95,8. Bas'ın düşük
aralığı (MIDI 40–60, 82–262 Hz) öbür partilerle aynı düzeyde izleniyor.

Senaryo: temel %98,4 / %100; vibrato %98,2 / %100; giris150 %99,5 / %96,9; hizli %98,0 / %87,5 (taşma %3,1); nefes
%95,8 / %96,9 (gri %4,2, en yüksek); uzun-dusus %98,7 / %100.

Dışarıda tutulan tohum 10–11: kabul %97,3, gri %2,4, yakalama %96,9, taşma %0,8.

K-107 öncesi (aynı küme): kabul ve yakalama aynı, taşma %3,9 (`hizli` %21,9). Ayrıntı: k107-kisa-uye-onkayit.md.

## Sınırlar

- Sentetik ses, gerçek koristin tınısı ve oda akustiği değildir; sonuç ürün zincirinin "insan gibi ama temiz" sese
  davranışıdır. Gerçek kayıtla doğrulama Ekrem'in S25+ denemesindedir (veri istenmez).
- Açık: `hizli` senaryosunda yakalama %84–88; kısa yanlış notanın bir kısmı yeşil birimin sonucunu devralıyor. Ayrı
  ön-kayıt gerekir. `nefes` senaryosunda gri %4–7 (nota sonu kesildiği için az kare).
