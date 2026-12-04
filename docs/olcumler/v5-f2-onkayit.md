# v5 F2 — KontrolMotoru ön-kaydı (ölçümden ÖNCE commit edilir)

Tarih: 04.12.2026. Dal `v5-f2-motor` (taban 68a3cee). Görev: GOREV-v5-KONTROL §D F2, ANA-TALIMAT-v5 §4.
Bu belge ölçüm koşulmadan yazıldı; aşağıdaki tanım, aday ızgarası ve seçim kuralı sonradan değiştirilmez. Değişirse yeni
ön-kayıt (tarih + neden) eklenir, eski satır silinmez.

## 1. Yöntem (S2 yedeği + F0 §3–4; F0 §7 "üç yöntem kuralı"nda S2)

1. Çıkarım: `SestenNotaCikarma.ayrintili` (X4 A: SwiftF0 16 ms kareler + nota başı modeli) → kayıt notaları + kare perdesi.
2. Yer: `SembolikHizalama.bul` (H3, aralık Smith–Waterman, z + kapsama; eşikler F1'deki gibi, DEĞİŞMEZ). Kullanıcı başlangıç
   ölçüsü verdiyse yer kararı atlanır, hizalama o ölçüden başlar.
3. Nota hizalaması: SW eşleşmelerinden zaman bükmesi (yazılı sn → kayıt sn, parça parça doğrusal); bulunan bölgede yazılı
   notalar ↔ kayıt notaları tek yönlü DP (eşleşme: perde farkı + başlangıç farkı; atlama: eksik / fazladan). Eşleşmeyen yazılı
   notanın penceresi sesli ve perdesi kendi notasına yakınsa "kapsanan" (bağ/birleşmiş tekrar; ritmi ölçülmez).
4. Perde ölçümü hedefe bakmaz (Y-1): eşleşen bölütün kararlı çekirdeği (baştan/sondan min(60 ms, %25) dışarıda) içindeki
   güvenilir karelerin ortancası; < 3 güvenilir kare → DEGERLENDIRILEMEDI (KISA_NOTA / OLCULEMEDI).
5. Genel ton: d_i = ölçülen − yazılı (cent), |d − ortanca| > 150 c dışarıda; doğrusal model a + b·t, Huber (δ = 25 c, IRLS);
   bir-dışarıda (i. notaya uygulanan ton i. nota çıkarılarak kestirilir). Sapma = d_i − ton_LOO(t_i). `GenelTon.kaymaCent`
   kayıt başındaki (t = 0) değer, `egimCentDk` eğim (külliyat `ton` alanıyla aynı tanım).
6. Sınıflama: |s − 1200k| < 150, k ≠ 0 → OKTAV; |s| ≥ E_p → PERDE; yerel tempo ile önceki ve sonraki komşudan iki ayrı
   beklenen başlangıç, iki fark aynı işaretli ve küçüğü |·| ≥ E_r → ERKEN/GEC; eşleşmeyen + penceresi sessiz → EKSIK_NOTA;
   eşleşmeyen kayıt bölütü ≥ 150 ms, komşu yazılı notalardan ≥ 150 c uzak → FAZLA_NOTA. Ardışık aynı tür + yön birleşir.
7. K-051: eşlikli kümede haksız ceza ölçülür; ≤ %5 tutmazsa eşlik algısı ile `eslikNedeniyleGuvenilmez` (F2'de algı yoksa
   bu satır "tutmadı / algı yok" diye raporlanır, puan kapatılmaz — karar ana oturumun).

## 2. Ölçütler (KontrolKulliyatTest, `KONTROL_KULLIYAT_KUME=dev`; test yarısına dokunulmaz)

Eşleme: motorun `KontrolNotasi`'ı külliyat notasına (nota_indeksi = yazılı parti sırası, olcu = çalınma ölçüsü) çiftiyle
eşlenir; motorun vermediği külliyat notası "değerlendirilemedi" sayılır (gizlenmez, gri oranına girer).

| Satır | Pay / payda | Hedef (DoD) |
|---|---|---|
| Yer | doğru yer / yeri olan; yanlış yer / hepsi; ilgisizde doğru ret | ≥ %98, yanlış 0 |
| Hata yakalama (tür tür, ±50/100/200 c ayrı) | hatanın notasını (FAZLA'da zamanını) kapsayan bir `KontrolHatasi` var / eklenen hata | ≥ %99 |
| Doğru ölçü | yakalananlarda hatanın ölçü aralığı notanın ölçüsünü içeriyor | ≥ %98 |
| Tür doğruluğu | yakalananlarda tür aynı | ≥ %95 |
| Haksız ceza (koşul koşul) | HATALI / hatasız + etkilenmemiş + değerlendirilen nota | temiz ≤ %2, gürültü ≤ %5, eşlik ≤ %5 |
| Ton | kayıt başına ortalama |ô(t) − o(t)| ≤ 10 c olan kayıt payı; ton koşullarında haksız ceza | toplu kırmızı yok; ±10 c |
| Değerlendirilemedi | gri / külliyat notası, HER satırda | ≤ %10 |

## 3. Dev'de seçilecek parametreler (tek koşu, eşik taraması ham sapmalardan sonradan; §5b)

- E_p (perde eşiği, cent): {30, 35, 40, 45, 50, 57}. E_r (ritim eşiği, ms): {50, 60, 70, 80, 100}.
- Seçim kuralı (önceden): temiz koşulda haksız ceza ≤ %2 VE gürültüde ≤ %5 sağlayan en küçük E_p; aynı kuralla E_r.
  Hiçbiri sağlamazsa en büyük aday ve ölçüt "tutmadı" yazılır (gevşetme yok).
- Geliştirme `KONTROL_KULLIYAT_SINIR=20` (dev'in ilk 20'si) ile; sonda bir kez tam dev (150). Çıkarım önbelleği (kare perdesi +
  notalar) yalnız hızlandırma; sonuç önbellekli/önbelleksiz aynı olmalı.

## Ek 1 (04.12.2026, ilk dev geliştirme koşularından sonra; son tam dev koşusundan ÖNCE commit)

Neden: ilk koşularda (dev, `KONTROL_KULLIYAT_SINIR=20/40` ve keşif amaçlı tam dev) yer bulma %69–89, eşlikte haksız ceza
%17–42 çıktı; toplam haksız cezanın çoğu ritimden geliyordu. Değişiklikler ve seçim kuralları (hepsi dev; test yarısına
dokunulmadı):

1. **Yer:** aralık SW bulamazsa mutlak perde SW'si (T ∈ {−1, 0, +1} yarım ses, aynı null yöntemi). Keşif koşusunda (eşik 0)
   kapsamayı geçen ilgisiz kayıtların en büyük z'si 0,35. Aday {2; 2,5; 3; 4; 5}; kural: (ilgisizde en büyük z + 1,5) ≤ eşik
   olan en küçük aday → **2,0**. Yer ölçü aralığı SW'nin yerel eşleşmesinden değil, bölgedeki (kayda tamamı düşen) yazılı
   notalardan; bölgenin başındaki/sonundaki eşleşmeyen notalar bölgeden çıkar (eksik sayılmaz).
2. **Eşlik algısı (K-051):** `EslikAlgisi` (sesli karelerde f0 harmonikleri dışındaki belirgin tonal tepelerin enerji payı,
   hedefe bakmaz). Aday {0,12; 0,14; 0,15; 0,17; 0,20}; kural: eşliksiz kayıtlarda işaretlenme ≤ %2 olan en küçük → **0,14**
   (dev'de eşliksiz 103 kayıttan 2'si ≥ 0,14). İşaretli kayıtta `eslikNedeniyleGuvenilmez`, notalar gri (ESLIK), hata yok.
3. **Eşik seçimi kaynağa göre** (§3'ün yerine): E_p = temizde PERDE/OKTAV kaynaklı haksız ≤ %1 VE gürültüde ≤ %2,5 olan en
   küçük aday; E_r = temizde ERKEN/GEC kaynaklı haksız ≤ %1 VE gürültüde ≤ %2,5 olan en küçük aday; sağlanmazsa en büyük aday
   ve "tutmadı". Neden: toplam haksız cezanın çoğu ritimden; toplamla seçim perde eşiğini gereksizce yükseltiyordu. Kök neden
   (külliyat, kâhin): doğal atak sapması ≤ 120 ms, eklenen ritim hatası 100/200 ms; gerçek başlangıç bilinse bile hatasız
   notaların 100 ms eşikte %1,2'si, 50 ms'de %12,6'sı eşiği aşıyor; 100 ms hatalarının %24'ü 100 ms altında kalıyor.
4. **Geliştirme kuralları (dev'de, sabit):** kısa bölütte (< 150 ms) çekirdekte ≥ 5 kare yoksa gri (KISA_NOTA); < 150 ms
   pencerede eksik nota denmez (gri); DP'de zaman maliyeti tavanı 8, uzun notanın aynı perdeli parçaları ucuz atlanır;
   aynı perdeli bitişik notada da ritim ölçülür (atlama kuralı açıkken ERKEN/GEC yakalama %32/%36, kapalıyken %56/%72).
5. **Değerlendirme eşlemesi:** külliyat notası motor notasına aynı nota_indeksi + en yakın kayıt zamanı (≤ 1,5 sn) ile; hata
   ölçüsü yazılı ölçüye çevrilerek karşılaştırılır (tekrarlı formda aynı müziğin öbür geçişi doğru ölçü).
