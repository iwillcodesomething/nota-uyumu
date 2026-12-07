# v4.2 §5.1 porte performansı (kuyruk #110, 07.12.2026)

Kaynak: `docs/olcumler/v42-porte-olcum.json` (`scripts/porte_olcum.mjs`; iş dalı f515926; OSMD 3.0.0; 672 ölçülük
eser, Bas partisi 4 partiden; telefon ekranı 412 × 915; 5 tekrar, ortanca; Chromium masaüstünde, CPU 1× ve 4× yavaşlatma).
#109 geçersizdi (başlarken makine yükü 5,25); #110 boş makinede koştu. Değerlendirilemeyen koşu: 0/30.

| CPU | Dilim | İlk çizim | Görünür alan dolu | fps | Kare p95 | Takılma | Yığın |
|---|---|---|---|---|---|---|---|
| 1× | 4 | 92 ms | 134 ms | 60,0 | 16,7 ms | %0,0 | 24,8 MB |
| 1× | **8 (ürün)** | 123 ms | 123 ms | 59,8 | 16,8 ms | %0,4 | 31,6 MB |
| 1× | 16 | 155 ms | 155 ms | 58,8 | 16,8 ms | %0,8 | 26,3 MB |
| 4× | 4 | 416 ms | 563 ms | 50,3 | 16,8 ms | %4,4 | 28,0 MB |
| 4× | **8 (ürün)** | 630 ms | 630 ms | 50,8 | 16,8 ms | %2,0 | 24,8 MB |
| 4× | 16 | 828 ms | 829 ms | 55,0 | 16,8 ms | %0,5 | 23,4 MB |

**Ölçütler:** ilk çizim ≤ 1 sn: **TUTTU** (her satırda; en kötü 4× / 16 ölçü 828 ms). 60 fps: 1×'te tuttu (58,8–60),
**4×'te TUTMADI** (50–55 fps; kare p95 16,8 ms, düşüş takılma kareleri kaynaklı). Dilim boyu 8 kalır: 4'e göre 4×'te
takılma yarı, 16'ya göre ilk çizim 200 ms daha hızlı.

**Sınırlar:** 4× yavaşlatma orta segment telefonun vekilidir, cihaz ölçümü değildir. S25+ ve WebView (Android) ölçülmedi
(CIHAZ-KONTROL; Ekrem). APK boyut farkı (sürüm derlemesi) ölçülmedi; varlıklar sıkıştırılmış ≈ 0,39 MB.
