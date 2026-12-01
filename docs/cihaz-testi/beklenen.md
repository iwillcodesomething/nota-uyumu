# İki telefonlu hoparlör testi: beklenen sonuç

Dosya: `test-koristi-soprano.wav` (Isınma Korali, Soprano; telifsiz örnek eser). Başta ön sayım kadar (4 vuruş) sessizlik var.
Doğru sayılması gereken notalar ✓, yanlış sayılması gerekenler ✗; ±50 cent sınırdadır (iki sonuç da kabul).

| # | Ölçü | Nota | Söylenen | Beklenen |
|---|---|---|---|---|
| 1 | 1 | Mi5 | doğru | ✓ |
| 2 | 1 | Re5 | doğru | ✓ |
| 3 | 2 | Do5 | +100 cent | ✗ |
| 4 | 2 | Do5 | +20 cent | ✓ |
| 5 | 3 | Mi5 | doğru | ✓ |
| 6 | 3 | Fa5 | küçük üçlü tiz (yanlış nota) | ✗ |
| 7 | 4 | Re5 | -20 cent | ✓ |
| 8 | 4 | Re5 | doğru | ✓ |
| 9 | 5 | Do5 | -100 cent | ✗ |
| 10 | 5 | Si4 | doğru | ✓ |
| 11 | 6 | La4 | doğru perde, 120 ms geç | ✓ |
| 12 | 6 | Sol4 | doğru | ✓ |
| 13 | 7 | La4 | +50 cent | sınır |
| 14 | 7 | Si4 | doğru | ✓ |
| 15 | 8 | Do5 | doğru | ✓ |

Toplam: 11 doğru, 3 yanlış, 1 sınır. Beklenen genel puan yaklaşık %73.
