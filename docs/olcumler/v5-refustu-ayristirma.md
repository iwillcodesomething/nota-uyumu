# K-076 darboğaz ayrıştırması — kâhin hiza × sızıntı (moderatör denetimi, 06.12.2026)

Dev 200 (ANA = referans üstü 140, kulaklık 20, eşliksiz 20, susar 20), eşik 3 dB, R2-A ayarları. Tam kâhin (dal
v5-refustu-kahin d21ae6c, `KONTROL_KAHIN_TAM=1`): hiza, yer ve temizleme hizası `dogruluk.json`'dan; çıkarım, puanlama
ve bayraklar ürünle aynı (kâhin yokken motor bit bit aynı, `KontrolKahiniTest`). Kuyruk #100 (kâhin bayraklı), #101
(kâhin bayraksız), #102 (ürün bayraksız, aynı kod; önceki sonuçla aynı), ürün bayraklı = R2-A (#99'da bit bit doğrulandı).
Hücre: yer / yakalama (değ. yok) / haksız / gri / güvenilmez. n (hatalı nota): ANA 183, kulaklık 26, eşliksiz 25 —
kulaklık ve eşliksiz hücrelerinde 1 nota ≈ 4 puan; bu iki sütun yön gösterir, ince fark taşımaz.

| Hiza | Sızıntı yok: kulaklık (bayraksız yol) | Sızıntı var: ANA (bayraklı, R2-A) | Referans yok: eşliksiz |
|---|---|---|---|
| ürün | %80,0 / %76,9 (%23,1) / %3,5 / %25,6 / %0,0 | %88,6 / %74,9 (%24,0) / %1,5 / %25,1 / %20,0 | %85,0 / %88,0 (%12,0) / %1,3 / %5,0 / %0,0 |
| kâhin | %100 / **%92,3** (%7,7) / %2,9 / %9,6 / %0,0 | %100 / **%82,5** (%15,3) / %1,5 / %16,2 / %14,3 | %100 / %88,0 (%12,0) / %1,0 / %5,3 / %0,0 |

Ek satırlar: kulaklık bayraklı yolda ürün %69,2 → kâhin %84,6; ANA bayraksız yolda yakalama her iki hizada %0 (eşlik
kapısı hepsini "güvenilir değil" yapar). Susar (bayraklı): ürün puanlanan %1,9 (0 yeşil) → kâhin %3,0 (2 yeşil): doğru hiza
kalıntı notalarını yazılı perdeye daha iyi oturtuyor.

## Okuma (ANA'da hedefe 23,1 puan açık: %74,9 → %98)

1. **Hizalama: ~7,6 puan** (ANA ürün %74,9 → kâhin %82,5; gri 25,1 → 16,2). Kulaklıkta etkisi daha büyük: %76,9 → %92,3.
   Kâhinle yer her koşulda %100: yer kaybının tamamı hizalamada, yer ölçütünde hata yok.
2. **Sızıntı/temizleme: ~9,8 puan** (kâhin hizada kulaklık %92,3 ↔ ANA %82,5).
3. **Puanlama/motor/külliyat: ~5,7 puan** (kâhin + sızıntı yok %92,3 < %98). Eşliksiz (referans hiç yok) %88,0: motorun
   kendi tavanı da %98'in altında. Moderatörün kuralına göre bu hücre düşük → sorun puanlama ya da külliyatta da var
   (eklenen hata tanımı/etiket incelenmeli).

Sonuç: üç kaynak da gerçek; en büyük iki pay sızıntı (~10) ve hizalama (~8), üçüncüsü motor/puanlama (~6, eşliksizde
~10). Sonraki tur sırası: (a) hizalama (yer ≥ %99 ve ~8 puan; yer sınıflaması dal v5-refustu-yer), (b) kâhin + sızıntı yok
hücresindeki ve eşliksizdeki kaçan 2 + 3 hatalı notanın tek tek incelenmesi (puanlama mı, külliyat etiketi mi), (c) sızıntı.
