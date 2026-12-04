# Hız talimatı (Ekrem, 04.12.2026)

> Aynen kaydedildi. Karar: K-052. Rapor Türkçe.

ÜST KURAL: Bu talimat hiçbir kalite kuralını gevşetmez. İddia = ölçüm, dev/test ayrımı, test kümesi bir kez, ölçüt
gevşetme yok, 3 yöntem → gerekçeli ENGEL, DEVIR/PROGRESS güncelleme sıklığı ve bütün KURALLAR aynen geçerlidir. Bu
talimatla bir kalite kuralı çelişirse KALİTE KURALI kazanır; çelişkiyi DEVIR'e yaz.

1. **Boşta bekleme yok.** Ölçüm sürerken 3 alt ajan başka işlerde çalışır. Kilit: süre/hız ölçümleri yalnız makine
   boşken alınır (paralel iş varken alınan süre geçersizdir, OGRENILENLER'deki gibi). Doğruluk ölçümleri paralellikten
   etkilenmez; etkilendiği görülürse ölçüm sırasında paralel iş durdurulur.
2. **CI'daki ağ kaynaklı tutarsızlık.** Maven 429 ve benzeri indirme hatalarını bir kez kökten çöz: bağımlılık
   önbelleği, ağ katmanında yeniden deneme. Kilit: hiçbir test silinmez, atlanmaz, @Ignore edilmez, şartı (assert)
   gevşetilmez, zaman aşımı gerçek bir hatayı gizleyecek kadar uzatılmaz. Yalnız ağ/indirme katmanı değişir.
   Değişiklikten önce ve sonra aynı test sayısı koşmalı; raporda iki sayıyı da yaz.
3. **Önizlemeyi bekletme.** Birleşen bir özellik şu üç şart sağlanınca beklemeden önizleme olur: (a) CI yeşil, (b) o
   özelliğin DoD ölçümü yapılmış, (c) tam gerileme denetiminde hiçbir ölçüt gerilememiş. Kilit: ölçülmemiş ya da
   ölçütü tutmamış değişiklik ürüne varsayılan olarak girmez (X2'de olduğu gibi kapalı bayrakla kalır).
4. **Kapsam dondurma.** v4.1 kapsamı donduruldu: X4 (C), X5 ve DoD'daki kalan ölçümler. Yeni fikirler v5 ve sonrasına
   yazılır. Kilit: DoD'daki hiçbir madde çıkarılmaz ya da ertelenmez.
5. **Görünürlük.** Her önizlemede Ekrem'e 6 satırlık teknik terimsiz özet, S25+'ta ne deneyeceği ve v4.1'in tahmini
   kalan süresi (saat olarak).
