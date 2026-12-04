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
