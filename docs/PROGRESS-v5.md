# v5 — Kontrol: Definition of Done

K-049; görev `docs/gorevler/GOREV-v5-KONTROL.md` §E. v4.3'ten sonra etkin görev olur. Elle durumlar `docs/olcumler/dod-elle-v5.json`. Bu dosya `scripts/durum_tablosu.py` ile üretilir.

| # | Ölçüt | Hedef | Başlangıç (v4.1) | Son | Durum |
|---|---|---|---|---|---|
| K1 | Hata yakalama (tür tür) | Nota kaynağıyla ≥ %99; referans ses kaynağıyla ≥ %98 | — | açık; F0 araştırma/tasarım bitti (docs/arastirma/v5-F0-KONTROL.md, dal v5-kontrol): ilk seçim ScoreAligner'ı commonMain'e taşıma + SwiftF0 özellikleri, yedek aralık tabanlı yerel eşleme | açık |
| K2 | Haksız ceza | Temiz ≤ %2; ev gürültüsü ≤ %5; eşlikli prova ≤ %5 (tutmazsa puan yok, uyarı; K-051) | — | açık | açık |
| K3 | Hatanın yeri ve türü | Doğru ölçüde gösterme ≥ %98; hata türü doğruluğu ≥ %95 | — | açık | açık |
| K4 | Kısmi kayıtta yer bulma (15–60 sn) | ≥ %98; bulamazsa yanlış yer yerine "bulamadım" | — | açık | açık |
| K5 | Genel ton | ±20–100 c sabit ve yavaş kaymada notalar topluca kırmızı olmaz; kayma ±10 c içinde bildirilir | — | açık | açık |
| K6 | Referans ses → nota uyumu | PDF'e göre raporlanır | — | açık | açık |
| K7 | Değerlendirilemeyen | ≤ %10 (her koşul ayrı) | — | açık | açık |
| K8 | Hızlı notalar | X5 ölçütleri Kontrol'de de tutar | — | açık | açık |
| K9 | Süre | 3 dk kayıt S25+ sınıfında raporlu (hedef ≤ 90 sn); web ayrı | — | açık; ölçülmedi: S25+ CIHAZ-KONTROL F9 (kronometre), web kontrol-sure.spec.ts (K9_OLCUM=1, kuyruk) | açık |
| K10 | Kullanıcı hikâyeleri | 8 hikâyenin 8'i kabul testiyle geçer | — | açık; kabul testleri (dal v5-dod-kabul, docs/olcumler/v5-dod-envanter.md): Android 7/8 (KontrolHikayeTest; 6. A/B akışı kontrol-cokme-duzelt birleşmesinden sonra), web 5/8 (kontrol-hikaye.spec.ts; 1 ve 3 K-048 gereği yok, 6 A/B ürün eksiği) | açık |
| K11 | Testler | commonTest, Robolectric, cihaz, Playwright; fuzz yeni giriş yolları; CIHAZ-KONTROL S25+ adımları | — | açık; commonTest, Robolectric, Playwright var; KontrolFuzzTest eklendi; CIHAZ-KONTROL §F eklendi; eksik: Kontrol cihaz testi (androidTest), Kontrol ekran görüntüleri | açık |
| — | Gerileme | v4'ün bütün ölçütleri (A1, A2, X2–X5, E1–E4) gerilemez | — | açık | açık |
| — | Sürüm | Hepsi ✓ ya da gerekçeli ENGEL ise v5.0: imzalı APK + web + Türkçe sürüm notu | — | açık | açık |

_Üretildi: `scripts/durum_tablosu.py`, ölçüm commit'i f45bf51 (2026-12-08)._
