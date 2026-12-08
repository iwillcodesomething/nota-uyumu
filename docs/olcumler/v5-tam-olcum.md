# v5.0 tam ölçüm (K-087, 08.12.2026)

Kod f45bf51 (D canlı gösterge + Kontrol A1E/A2E varsayılan; O1 k3 gerileme denetiminde çıkarıldı).

## Tam gerileme (kuyruk #111, 5,0 dk): YEŞİL

Kabul edilmemiş gerileme yok (yalnız önceden onaylı K-074 hoparlör ve Görev 5/6 satırları). Seçilmiş satırlar:
hata yakalama %99,1 (≥ 99), oktav yakalama %100 (≥ 98), değerlendirilemeyen en kötü %1,2 (≤ 10), sınır gösterim %94,3.
Tam satırlar: `docs/olcumler/son.json`, `docs/PROGRESS-v5.md`.

## Kontrol TEST kümesi (kuyruk #114; bir kez; 120 örnek; ürün ayarı A1E+A2E)

Külliyat `kontrol-refustu-v3` kapsayıcı yenilendiği için yeniden üretildi (#113, `--surum 3`, aynı tohumlar). Varsayım:
eskisiyle bayt aynılığı sha256 ile doğrulanamadı (kayıtlı sağlama yok). #112 bayrak eksikliğiyle atlandı (test okunmadı).

| Koşul | Haksız (değ. yok) | Yakalama (değ. yok) | Gri | Hedef |
|---|---|---|---|---|
| eşliksiz (12) | %0,6 (%1,2) | %95,2 (%4,8) n=21 | %1,3 | haksız ≤ 2, yakalama ≥ 99 |
| kulaklık (12) | %1,4 (%4,2) | %100 (%0) n=18 | %4,0 | haksız ≤ 2, yakalama ≥ 98 |
| referans üstüne (84) | — (%100) | — (%100) | %100 | ürün eşlik kapısıyla değerlendirmiyor |
| susar (12) | susarken puanlanan %0 (yeşil 0) | — | — | ≤ %1 |

Sonuç: haksız ve susarken puanlama hedefte. v5 DoD açık kalan: eşliksiz yakalama %95,2 < %99 (21 hatadan 1'i gri,
kaçırılan kırmızı yok) ve referans üstüne kayıt ürün kapısında değerlendirilmiyor (hedef açık; K-087 gereği sürüm çıkar).
