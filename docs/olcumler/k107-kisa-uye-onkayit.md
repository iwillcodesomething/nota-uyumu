# K-107 — karışık birimde kısa üyenin kırmızıyı devralmaması: ön-kayıt (12.12.2026, ölçümden önce)

Bu belge yöntemin ilk ölçümünden önce commit edilir; sonradan değişen her şey "ön-kayıttan sapma" başlığıyla sonuna eklenir.

## Gerekçe (teşhis, 12.12)

Puanlama kabul ölçümü (`PuanlamaKabulTest`, sentetik insan sesi, ürün zinciri SwiftF0 → kapı → oktav → Scorer, ±25 c)
tohum 2 ile: kabul %98,1, yakalama %96,9, taşma %3,9; ama `hizli` senaryosunda (120–144 vuruş/dk) taşma %21,9 (32 komşu
notadan 7'si; Alto %25, Tenor %31, Bas %25). Teşhis çıktısı (`KABUL_TESHIS=1`): 14 taşmanın 14'ü de aynı yapı:

- yanlış söylenen nota uzun (≥ 208 ms), taşan komşu kısa (104–125 ms, < `KISA_NOTA_SN` 150 ms);
- ikisi aynı birimde (`grup` aynı): K-089 kısa notayı uzun komşusuna katıyor; birimin merkezi uzun notanın karelerinden
  (`anaSapmalar`), sonuç (kırmızı) birimin BÜTÜN notalarına yazılıyor;
- taşan kısa notanın doğru söyleyişteki sapması −19…+7 c (doğru söylenmiş), yanlış söyleyişte rapor edilen sapma birimin
  merkezi (±100/±200 c).

Yani kırmızı uzun notaya ait bir kararı, kendisi doğru söylenmiş kısa komşuya taşıyor. Kapsam belgesi bunu açıkça hata
sayıyor ("hızlı nota geçişlerinin komşu notaya taşması ... düzeltilecek hata").

## Yöntem (bayrak `ScoringSettings.kisaUyeAyri`)

Yalnız şu durumda değişir: birim karışık (K-089 `anaSapmalar` kullanıldı: birimde farklı perdeli ≥ 2 grup, merkez uzun
notanın karelerinden) VE birimin sonucu kırmızı (`acc < 0,5`). Bu birimdeki her kısa üye (yazılı süresi < 150 ms ve perdesi
uzun notadan farklı) için:

1. Üyenin kendi yazılı penceresindeki (başı + min(%25, 30 ms) sonrası, sonu) güvenilir sesli karelerin sapmaları alınır
   (birimin zaten hesaplanmış `sapmalar` listesinden, zamanına göre; yeni ölçüm yok).
2. ≥ 3 kare varsa üyenin merkezi `merkezPerde(bu sapmalar)`, puanı `notaPuani(merkez, kare, penceredeki kare, s)`; sonuç
   kodu `sonucKodu` ile. Uzun notanın ve birimin öbür üyelerinin sonucu değişmez.
3. < 3 kare varsa üye birimin sonucunu eskisi gibi devralır (gri ÜRETİLMEZ).

Birim yeşilse hiçbir şey değişmez; dolayısıyla doğru söyleyişte (birim yeşil) yeni kırmızı ya da gri oluşamaz. Değişiklik
yalnız kırmızı birimdeki kısa notayı kendi karelerine göre yeşile/sarıya çevirebilir ya da kırmızı bırakır.

Genel puan (ağırlıklı doğruluk) birimin puanıyla eskisi gibi hesaplanır (yalnız nota sonuçları değişir).

## YASAKLI farkı

- **Y-36** (zincir kesme, x5.c): her notayı kendi biriminde puanlıyordu; hızlı notada SwiftF0'ın yanlış perdesi doğru
  söylenmiş notaya HAKSIZ kırmızı veriyordu. Burada birimler aynı kalır, yeşil birimde hiçbir şey değişmez; kısa notanın
  kendi kareleri yalnız ZATEN kırmızı olan sonucunu kurtarmak için okunur. Haksız kırmızı artamaz (tasarım gereği).
- **Y-41 / Y-37**: öğrenilmiş karar ya da ölçüm katmanı değişikliği yok.
- **Y-180**: hizalama/pencere kaydırma yok.

## Ölçütler (hepsi tutmalı; değilse geri alınır, YASAKLI-YONTEMLER'e yazılır)

Geliştirme yarısı: `PuanlamaKabulTest` tohum 0–1 (`KABUL_TOHUM=2`). Dışarıda tutulan yarı: tohum 10–11
(`KABUL_TOHUM=2 KABUL_TOHUM_BAS=10`), bir kez, yöntem dondurulduktan sonra.

1. `hizli` senaryosu taşma ≤ %5 (iki yarıda da).
2. Toplam taşma artmaz; toplam kabul −0,2 puandan fazla düşmez; toplam yakalama düşmez; gri +0,2 puandan fazla artmaz.
3. X5 sentetik külliyatı dev (40 parça, `X5=1 X5_KUME=dev X5_ZINCIR=urun`, `X5TeshisTest`): `urun:haksiz_nota` ve
   `urun:deg_yok_nota` toplamları artmaz.

Tutarsa bayrağın varsayılanı açılır (ürün), karar K-107 olarak yazılır; ürün dışı yollar (canlı puan) değişmez.
