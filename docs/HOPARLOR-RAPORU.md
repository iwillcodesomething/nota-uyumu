# Kulaklıksız söylemede puan ne kadar güvenilir?

Kısa cevap: telefonun sesi kısıkken ve oda sessizken güvenilir. Telefonun sesi senin sesinden yüksek gelirse uygulama artık puan vermiyor, çünkü o durumda doğru söylediğin notaların bir kısmını duyamıyor. Yanlış söylediğin notayı hiçbir durumda doğru saymıyor. En doğru sonuç için kulaklık tak.

## Ne denendi

İki tür deneme yapıldı.

1. **Bilgisayarda kurulan odalar:** sessiz oda, normal oda, yankılı salon, gürültülü oda; telefonun sesi kısık, orta ve yüksek. Koristin sesi bilgisayarda üretildi. Bu odalarda uygulama doğru söyleneni hiç cezalandırmadı, yanlışı hiç doğru saymadı; puan, kulaklıkla alınan puandan en çok 4–5 puan farklıydı.
2. **Gerçek bir korist sesiyle:** Bisiklet'in bas kaydı koristin yerine kondu, telefon öbür dört partiyi çaldı, aynı odalar kuruldu. Notaların yaklaşık yarısına bilerek yanlış söyleyiş eklendi.

## Gerçek sesle sonuç

| Durum | Doğru söylenen notayı yanlış sayma | Yanlış söyleneni doğru sayma | Uygulama puan veriyor mu |
|---|---|---|---|
| Sessiz oda, telefon kısık | 37 notadan 1'i | hiç | evet |
| Oda, telefon orta seste | 35 notadan 5'i | hiç | hayır |
| Oda, telefon yüksek seste | 36 notadan 14'ü | hiç | hayır |
| Yankılı salon, orta ses | 36 notadan 5'i | hiç | hayır |
| Yankılı salon yüksek ses, gürültülü oda | — | — | hayır |

Yani gerçek sesle uygulama yanlışı hiç kaçırmadı, ama telefonun sesi açıldıkça doğru söylenen notaların bir kısmını "duyamadı". Üç ayrı düzeltme denendi; sessiz odada durum çok iyileşti (önce her 6 notadan 1'i yanlış sayılıyordu), orta ve yüksek seste kısmen.

Bu yüzden uygulama artık söylerken senin sesinin telefonun sesine göre ne kadar güçlü olduğunu ölçüyor. Telefonun sesi senin sesinden yüksek geliyorsa puan göstermiyor ve "Telefonun sesini kıs ya da kulaklık tak" diyor. Böylece puanın gösterildiği her durumda, doğru söylenen notalardan yanlış sayılan 37'de 1'e indi. Hedefimiz 100'de 1; sessiz odada da henüz tam tutmuyor.

## Ne yapmalısın

- **Kulaklıkla çalış.** Kulaklıkla puan güvenilir (doğru söylenmiş kayıtta 100 üzerinden 99,5).
- Kulaklık yoksa **telefonun sesini kıs**, sessiz bir odada çalış.
- Uygulama gürültülü ya da çok yankılı bir ortamda, ya da telefonun sesi senin sesinden yüksekse puan vermez ve ne yapman gerektiğini söyler.

## Sırada ne var

Bilgisayardaki oda modeli gerçek bir odayı tam taklit etmeyebilir. Bu yüzden asıl karar iki telefonla yapılacak gerçek denemeyle verilecek (`docs/CIHAZ-TESTI-20DK.md`, 3. bölüm: bir telefon uygulamayı çalıştırır, öbürü test koristini çalar). Bu denemede uygulama, senin sesinin telefonun sesine oranını cihaz kaydına yazar; puan verme sınırı gerekirse bu gerçek ölçümle yeniden ayarlanır.

Teknik ayrıntı ve ölçüm tabloları: `docs/HOPARLOR.md`, `docs/GERCEK-TEST-SONUCLARI.md` (K-022), `docs/KARARLAR.md` K-017, K-022 ve K-023.
