# Kulaklıksız söylemede puan ne kadar güvenilir?

Kısa cevap: telefonun sesi kısıkken ve oda sessizken güvenilir. Ses yükseldikçe uygulama doğru söylediğin bazı notaları kaçırabiliyor, ama yanlış söylediğin notayı doğru saymıyor. En doğru sonuç için kulaklık tak.

## Ne denendi

İki tür deneme yapıldı.

1. **Bilgisayarda kurulan odalar:** sessiz oda, normal oda, yankılı salon, gürültülü oda; telefonun sesi kısık, orta ve yüksek. Koristin sesi bilgisayarda üretildi. Bu odalarda uygulama doğru söyleneni hiç cezalandırmadı, yanlışı hiç doğru saymadı; puan, kulaklıkla alınan puandan en çok 4–5 puan farklıydı.
2. **Gerçek bir korist sesiyle:** Bisiklet'in bas kaydı koristin yerine kondu, telefon öbür dört partiyi çaldı, aynı odalar kuruldu. Notaların yaklaşık yarısına bilerek yanlış söyleyiş eklendi.

## Gerçek sesle sonuç

| Durum | Doğru söylenen notayı yanlış sayma | Yanlış söyleneni doğru sayma |
|---|---|---|
| Sessiz oda, telefon kısık | 37 notadan 1'i | hiç |
| Oda, telefon orta seste | 35 notadan 5'i | hiç |
| Oda, telefon yüksek seste | 36 notadan 14'ü | hiç |
| Yankılı salon, orta ses | 36 notadan 5'i | hiç |
| Yankılı salon yüksek ses, gürültülü oda | puan verilmiyor | — |

Yani gerçek sesle uygulama yanlışı hiç kaçırmadı, ama telefonun sesi açıldıkça doğru söylenen notaların bir kısmını "duyamadı". Bu hedefimizin altında (en çok 100 notada 1). Üç ayrı düzeltme denendi; sessiz odada durum çok iyileşti (önce her 6 notadan 1'i yanlış sayılıyordu), orta ve yüksek seste kısmen.

## Ne yapmalısın

- **Kulaklıkla çalış.** Kulaklıkla puan güvenilir (doğru söylenmiş kayıtta 100 üzerinden 99,5).
- Kulaklık yoksa **telefonun sesini kıs**, sessiz bir odada çalış.
- Uygulama gürültülü ya da çok yankılı bir ortamda puan vermez ve "Puan için kulaklık tak ya da sesi kıs" der.

## Sırada ne var

Bilgisayardaki oda modeli gerçek bir odayı tam taklit etmeyebilir. Bu yüzden asıl karar iki telefonla yapılacak gerçek denemeyle verilecek (`docs/CIHAZ-TESTI-20DK.md`, 3. bölüm: bir telefon uygulamayı çalıştırır, öbürü test koristini çalar). Gerçek odada da orta seste haksız ceza çıkarsa, uygulama orta ve yüksek seste de puan vermeyecek şekilde ayarlanacak.

Teknik ayrıntı ve ölçüm tabloları: `docs/HOPARLOR.md`, `docs/GERCEK-TEST-SONUCLARI.md` (K-022), `docs/KARARLAR.md` K-017 ve K-022.
