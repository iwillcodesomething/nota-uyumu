# Ölçüt kimlikleri

Otomatik ölçütlerin anahtarları `docs/olcumler/son.json`'da (üretici `scripts/olcum_topla.py`). Bu dosya görev ölçütlerine
kalıcı kimlik verir.

## EK2 (gerçek kullanım sorunları)

| Kimlik | Ölçüt | Hedef |
|---|---|---|
| M-E1.1 | Bozuk girdi külliyatında çökme | 0 (JVM, Android, web) |
| M-E1.2 | Mutasyon fuzz'ı (10.000 girdi) | çökme 0, asılı kalma 0 (girdi başı ≤ 5 sn) |
| M-E1.3 | Başarısız içe aktarmadan sonra yarım veri | 0 |
| M-E1.4 | Her ret için Türkçe, eylem öneren mesaj | %100 |
| M-E1.5 | Geçerli paketlerde gerileme | 0 |
| M-E2.1 | Tek parti kayıtlarının "tek parti" sınıflanması | ≥ %99 (her parti ≥ %98) |
| M-E2.2 | Doğru partinin bulunması | ≥ %99 |
| M-E2.3 | Çok partili kayıtların "çok partili" sınıflanması | ≥ %98 |
| M-E2.4 | İki partili karışımlarda iki partinin bulunması | ≥ %95 |
| M-E2.5 | Yalnız harmonikten doğan sahte parti algısı | ≤ %1 |
| M-E2.6 | T1 bas haksız ceza | düzeltme öncesine göre kötüleşmez |
| M-E3.1–M-E3.10 | Gürültü, ani ses ve vibratoya dayanıklılık | `gorevler/GOREV-v4-EK2.md` E3 |
| M-E4.1–M-E4.7 | Arka planda ve kapalıyken çalışma | `gorevler/GOREV-v4-EK2.md` E4 |

## Bölüm D (bütçeler)

| Kimlik | Ölçüt | Hedef |
|---|---|---|
| M-D1 | APK boyutu | İzlenir; sürümler arasında +10 MB'tan büyük artış gerekçe ister (K-035; eski "≤ 60 MB" bütçesi kaldırıldı) |
| M-D2 | OMR belleği, 24 sayfa | Toplam işlem belleği artışı ≤ 300 MB; nota okuma doğruluğu birebir aynı |
