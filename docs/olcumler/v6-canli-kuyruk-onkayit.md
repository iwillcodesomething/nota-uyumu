# V6 ön-kayıt: canlı renkte nota sonuna sızan sonraki nota

Tarih: 21.12.2026. Bu belge held-out ölçümünden önce yazıldı; ölçütler sonradan gevşetilmez.

## Sorun

K-126'dan sonra hızlı sözlü söyleyişte (120/150 vuruş/dk) doğru söyleyişin canlı renginde kalan kırmızılar
(`CanliNotaSayaciTest.hizli_sozlu_soyleyis`, dev tohum 0–3: 4/227) 0,20–0,25 sn'lik notalarda. Teşhis (`K125_TANI`):
notanın ilk 0,1–0,15 sn'si hedefte, son 0,05–0,1 sn'sinde ölçüm sonraki notanın perdesinde (±10 c). Sonraki nota o anda
henüz hedef değil (yazılı başlangıcı gelmedi), kare bu notaya sayılıyor ve merkezi kaydırıyor. Neden: korist sonraki
notaya biraz erken geçiyor, ölçüm penceresi (46 ms) ve `CanliKayma` gecikme kestirimi kareyi ~50 ms öne alıyor.

## Aday (dev'de seçildi, held-out'tan önce donduruldu)

`CanliNotaSayaci.KUYRUK`: kare hedefe ±tolerans dışında, notanın yazılı sonuna `KUYRUK_SN` (0,10 sn) yakın ve
ölçülen perde partideki sonraki notanın perde sınıfına `KUYRUK_CENT` (50 c) yakınsa renge sayılmaz. Sonuç ekranı, puan,
anlık nokta değişmez. Dev (tohum 0–3): doğru kırmızı 4/227 → 2/227, gri 39 → 41, kısa yanlış yakalama 16/24 aynı,
komşu kırmızı 1/48 aynı.

### Dev düzeltmesi (21.12.2026, held-out'tan önce)

İlk aday bütün sınıfta (dev) doğru söyleyişte griyi yarıya indirdi (K127 toplam doğru 17 → 9/450) ama uzun yanlış nota
yakalamasını 70/72 → 69/72 düşürdü (504 Tenor 6/8 → 5/8; ölçüt 5 dev'de tutmadı). Aday daraltıldı: kural yalnız yazılı
süresi `KUYRUK_EN_UZUN_SN` (0,40 sn) altındaki notalarda. Held-out bu daraltılmış adayla, bir kez.

## Ölçütler (held-out `HIZLI_KUME=heldout3`, tohum 30–33, bir kez; kural kapalı ve açık aynı tohumlarda)

1. Doğru söyleyişte kırmızı (açık) ≤ %1 ve ≤ kapalı.
2. ≥ 0,2 sn yanlış nota yakalama (açık) ≥ kapalı; bütün kısa yanlış yakalama ≥ kapalı − 1.
3. Komşu kırmızı (açık) ≤ kapalı.
4. Gri artışı ≤ 2 puan (yüzde).
5. `CanliNotaSayaciTest` sınıfının bütün testleri kural açıkken geçer; öbür senaryoların (uzun yanlış yakalama, sessizlik,
   sızıntı, uğultu, kısık, vibrato) çıktı satırları kural kapalıyla aynı ya da yalnız gri/kırmızı azalma yönünde.

Ölçütlerden biri tutmazsa kural kapalı kalır ve YASAKLI-YONTEMLER'e yazılır.

## Sonuç (21.12.2026, dev'de durdu; held-out harcanmadı)

İkinci aday bütün sınıfta (dev): hızlı sözlü doğru kırmızı 4 → 2/227 (%0,9), gri 39 → 41; uzun yanlış yakalama 70/72
aynı; doğru söyleyişte gri toplamları azaldı (K127 doğru 17 → 9/450, kısık −20 dB 12 → 7/450, vibratosuz 15 → 7/450).
Ama iki satırda gri 1 arttı (K127 402 vibratosuz 2 → 3, K120 505 kısık 0 → 1). Ölçüt 5 satır düzeyinde yazıldığı için
tutmadı; kural ürüne girmedi, kod geri alındı (Y-250). Held-out tohumları (30–33) harcanmadı.
