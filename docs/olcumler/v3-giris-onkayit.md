# V3 ön-kayıt: giriş zamanlaması (erken/geç girdin)

Tarih: 20.12.2026. Bu belge held-out ölçümünden önce yazıldı; ölçütler sonradan gevşetilmez.

## Ne

Sonuç ekranına yeni bir bilgi satırı: susmadan sonra gelen notalarda (cümle girişi) korist yazılı başlangıçtan
0,17 sn ve daha fazla erken ya da geç başladıysa "3. ölçüde geç girdin (yaklaşık 0,3 sn)". Puanı ve nota rengini
değiştirmez. Kod: `core/.../GirisZamanlamasi.kt`, ürün ayarı `GirisZamanlamasi.URUN`.

## Dev'de seçilenler (tohum 0–4; held-out'tan önce donduruldu)

- Eşik 0,17 sn (0,20'de dev yakalama %85,2, 0,17'de %92,6; haksız uyarı ikisinde de 0).
- Kayıt başına ortanca kaymaya göre değerlendirme (`goreli`) kapalı: dev'de yakalama %74 → %59, haksız %0 → %3.
- Kapı öncesi ölçümle geri uzatma (`kapiOncesiGeri`) açık: sözlü dev'de (tohum 2–4) yakalama %88,6 → %94,3, haksız 0.
  Öbür partilerin ya da eşliğin hedefe yakın notası çalarken geri uzatılmaz (birim testi).
- Yanlılık 0 (dev ortanca ölçüm hatası sözsüz 0,000 sn, sözlü +0,023 sn; düzeltilmedi).
- Genel kayma: en az 3 giriş, %70'i aynı yönde, ortanca ≥ eşik.

## Ölçüm

`GirisZamanlamasiOlcumTest` (`GIRIS_OLCUM=1`): sentetik insan sesi (`InsanSesi`, kayıt boyu ±40 ms gecikme telafisi
hatası) ürünün Söyle sonrası zincirinden (SwiftF0 + kapı + oktav kararı) geçer. Koşullar: `dogru` (her girişte
δ ∈ U(−80, +80) ms), `karisik` (girişlerin %35'inde δ = ±250 ms), `hep-gec` (bütün girişler +250 ± 30 ms).
Dört parti. Held-out: `GIRIS_TOHUM_BAS=60 GIRIS_TOHUM=3`, bir kez sözsüz (`GIRIS_SOZ=0`) ve bir kez sözlü (`GIRIS_SOZ=0.3`).

## Ölçütler (held-out, her iki koşulda ayrı ayrı; gevşetilmez)

1. Haksız uyarı (kaydırılmamış girişlerde uyarı, `dogru` + `karisik` + `hep-gec` ayrı ayrı) ≤ %1.
2. 250 ms kaydırılan girişlerde doğru yönde uyarı ≥ %90.
3. `hep-gec` kayıtlarının ≥ %90'ında genel kayma doğru yönde; `dogru` ve `karisik` kayıtlarında yanlış genel kayma 0.
4. Ölçülen giriş oranı ≥ %90.

Ölçütlerden biri tutmazsa özellik ürüne bağlanmaz (kod kalır, sonuç ekranında gösterilmez) ve YASAKLI-YONTEMLER'e yazılır.

## Y-55 ile ilişkisi

Y-55 (v5 Kontrol giriş uyarısı) tutmadı ve "dış zaman referansı (metronom / eşlik)" şartıyla yasaklandı: Kontrol'de
kayıt herhangi bir kayıttır, giriş koristin kendi önceki notalarına göre ölçülüyordu. V3 yalnız Söyle'de, eşlik ya da
kayıt çalarken (gecikme telafisiyle) çalışır: şart sağlanıyor. Eşliksiz söyleyişte hesaplanmaz. Y-55'in gerçek
kayıtlarında girişlerin koristin kendi temposuna göre p95 sapması 215–222 ms'ydi; eşliğe göre sapmanın gerçekte ne
olduğu bilinmiyor. Gerçek kullanımda uyarı sık çıkarsa eşik ön-kayıtla yeniden ölçülür.

## Sınırlar (ölçülmedi)

Kulaklıktan sızan öbür partiler ve eşlik held-out'ta yok; gerçek koro kaydı yok; telefonda denenmedi.

## Sonuç (20.12.2026, held-out tohum 60–62, bir kez)

| Koşul | Ölçüt 1 haksız uyarı | Ölçüt 2 yakalama (250 ms) | Ölçüt 3 genel kayma | Ölçüt 4 ölçülen |
|---|---|---|---|---|
| Sözsüz | 0/98 doğru, 0/66 karışık, 0/98 hep-geç | 32/32 (%100) | hep-geç 12/12 doğru yönde; yanlış 0/24 | %99,0–100 |
| Sözlü (%30 hece ünsüzü) | 0/98, 0/66, 0/98 | 32/32 (%100) | 12/12; yanlış 0/24 | %98,0–100 |

Dört ölçüt de iki koşulda tuttu; özellik sonuç ekranına bağlandı. Ölçüm hatası (doğru koşul, ölçülen − söylenen):
ortanca +3/+5 ms, %5–%95 −32…+66 ms. Örneklem küçük (koşul başına 98 giriş, 32 kaydırılmış giriş): %1 sınırının
güven aralığı geniş. Sızıntı, eşlik, gerçek koro ve telefon ölçülmedi.
