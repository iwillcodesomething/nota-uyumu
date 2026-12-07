# K-082 K — Kontrol eşlik kapısının yanlış alarmı: ön-kayıt (ölçümden ÖNCE commit edilir)

Tarih: 07.12.2026. Dal `k082-K` (taban 5508d4e + origin/k082-veri 1cc8603). Görev: `docs/gorevler/GOREV-INSAN-DOGRUSU.md`
(K-082), teşhis `docs/olcumler/insan-dogrusu-teshis.md` (Kontrol satırı: gerçek 5 kayıtta 5/5 "eşlik", değerlendirilemeyen
%100). Kapsam YALNIZ eşlik kapısı (K-051 `EslikAlgisi`, eşik 0,08; K-081: Kontrol yalnız koristin kendi sesi, hoparlörden
eşlik algılanınca ileti). Kapı açıldıktan sonra doğru notadaki kırmızı (%4–38) A/B/C yöntemlerinin işidir; burada yalnız
ölçülüp raporlanır. Bu belge aday ızgarası ve seçim kuralıyla birlikte ölçümden önce sabitlendi; değişirse tarihli Ek
yazılır, eski satır silinmez.

## 1. Veri ve etiket (kayıt düzeyi)

| Satır | Kaynak | "Kendi ses" (eşlik YOK, işaretlenmemeli) | "Eşlik VAR" (işaretlenmeli) |
|---|---|---|---|
| R-v3 | `kontrol-refustu-v3` dev + dev-ek (sentetik korist, v3 + K-079; `bolme.json` eğitim/dış) | `esliksiz`, `kulaklik` | `refustu` (hoca + piyano HOPARLÖRDEN, oda, telefon mikrofonu: asıl negatif sınıf); `susar` ayrı satır (yalnız hoparlör) |
| İD-v1 | `insan-dogrusu-v1` (insanlaştırılmış korist, K-082 §4.3; `docs/olcumler/insan-dogrusu-v1-bolme.json` eğitim/dışarıda) | `kosul.eslik = false` | `kosul.eslik = true` (sentetik eşlik doğrudan karışık, −9…−3 dB; yardımcı satır) |
| Gerçek | `testdata-ozel/ses` (10 kayıt; bölünmez, ayrı satır) | teşhisteki 5 tek partili kayıt (Bisiklet Bass_yeni, Kızılcık Alto, Kızılcık Soprano, Kızılcıklar Bass, J'entends soprano-tenor) | öbür 5 (Bisiklet Alto/Mezzo/Soprano tutti, J'entends Alto_Bas, jentends_le_moulin.mp3 parti + piyano): K-081 "başka sesler" |

- Her kayıtta İD-v1 için `temiz` eşi kullanılır (doğru söyleyiş). Test kümeleri (R-v3 `test`, İD-v1 `test`) AÇILMAZ.
- Bölme: R-v3 kayıt başına `bolme.json` (eser SHA-1), İD-v1 eser bazında (`sha1('insan-dogrusu-v1:' + eser)`). İki külliyat
  arasında aynı Bach eseri bulunabilir (külliyatlar ayrı üretildi); kayıt düzeyinde tek eşikli kapı için sızıntı riski küçük,
  rapora yazılır.
- Gerçek satır seçimde KULLANILMAZ; her aday için seçilen eşikte bir kez raporlanır. Gerçek ile sentetik çelişirse gerçek
  kazanır: gerçek ölçütü tutmayan aday, sentetikte ne olursa olsun seçilmez.
- Değerlendirilemeyen (kayıt düzeyi): puanı hesaplanamayan (sesli kare yok → NaN, kapı karar vermez) kayıt payı, her satırda.

## 2. Ölçütler

1. Kendi-ses yanlış alarmı (işaretlenen / kendi-ses kayıt) ≤ %5, HER satırda ayrı (R-v3 eşliksiz, R-v3 kulaklık, İD-v1 kendi).
2. Gerçek 5 tek partili kayıtta yanlış alarm 0/5.
3. Hoparlörden eşlik (R-v3 `refustu`) yakalama, aynı yarıdaki taban (eşik 0,08, bugünkü ürün) değerinden düşük değil.
   `susar`, İD-v1 eşlikli ve gerçek çok sesli 5 kayıt ayrı satırda raporlanır; gerçek çok seslide taban işaretli sayısı
   gerilemez (aksi durumda aday seçilmez).
4. Değerlendirilemeyen oranı tabana göre artmaz.

## 3. Taban (ölçülecek, değiştirilmez)

`EslikAlgisi` tur 3: sesli karede (her 2. SwiftF0 karesi) 70 ms Hann, 80–4000 Hz; belirgin tepe (±20 kutu ortancasından
≥ 12 dB, kare tepesinden ≤ 40 dB aşağı); kendi = şimdiki f0 ya da son 0,3 sn'deki kendi perdelerinin harmoniğine ±70 c;
≥ 2 yabancı tepeli kare payı ≥ 0,08 → eşlik.

## 4. Adaylar (en çok 3 + birleşim; hedef notaya ve yazılı partiye bakmaz, Y-1)

Ortak eşik ızgarası (kayıt puanı): {0,04; 0,06; 0,08; 0,10; 0,12; 0,15; 0,20; 0,25; 0,30}. Taban tepe tanımı (12 dB / 40 dB /
±70 c) aynen.

- **K1 — durağan taban düşümü:** kaydın sesli karelerindeki kutu başına ORTANCA spektrumu (durağan uğultu, oda/cihaz tonu,
  kodek tabanı) çıkarılır; tepe ancak o kutunun ortanca düzeyinden ≥ D dB yüksekse sayılır. D ∈ {6, 10}. Gerekçe: gerçek kayıtta
  durağan tonal gürültü ve kodek kalıntısı korist perdesi değiştikçe "yabancı" kalır; piyano/öbür sesler durağan değildir.
- **K2 — zamansal kalıcılık + uzun yankı:** yabancı tepe ancak bir önceki analiz karesinde de (±70 c) yabancı tepe varsa
  sayılır (P = 2 ardışık analiz karesi ≈ 64 ms); kendi geçmiş penceresi G ∈ {0,3; 0,8} sn. Gerekçe: nefes, ünsüz, vibrato
  yarığı ve kodek tepeleri anlık; eşlikte yabancı harmonikler süreklidir. Oda yankısı (rt60 0,5–1 sn) 0,3 sn'yi aşar.
- **K3 — yabancı harmonik dizi:** kare çok perdeli sayılmak için ≥ 2 yabancı tepeden en az ikisi ortak bir yabancı temelin
  (55–1100 Hz, h ≤ 8, ±70 c) harmonikleri olmalı ve o temel kendi referanslardan birinin harmoniği/alt harmoniği (1/2, 1/3)
  olmamalı. Gerekçe: başka ses/piyano kendi harmonik dizisini getirir; rastgele gürültü tepeleri getirmez.
- **F — birleşim:** eğitimde ölçüt 1–4'ü tutan adayların birleşimi (aynı ızgara, her adayın seçilen parametresiyle).

## 5. Seçim kuralı ve bölme

- Her aday için parametre + eşik YALNIZ eğitim yarısında (R-v3 dev-eğitim + dev-ek-eğitim, İD-v1 eğitim) seçilir: ölçüt 1
  ve 3'ü (eğitimde) sağlayanlar arasında R-v3 `refustu` yakalaması en yüksek olan; eşitlikte kendi-ses yanlış alarmı en
  düşük, sonra eşiğin taban 0,08'e yakın olanı.
- Dış yarı (R-v3 dev-dış + dev-ek-dış, İD-v1 dışarıda) her aday için seçilen ayarda BİR kez koşulur; karar dışta ölçüt 1 ve
  3'e göre, ardından gerçek satır (ölçüt 2, 3). Tutmayan aday `YASAKLI-YONTEMLER.md` Y-170…Y-179.
- Tutan aday `KontrolAyari.eslikKapisiV2` (varsayılan KAPALI) bayrağına girer; kapalıyken motor bit bit aynı (mevcut
  testler). Seçilen ayarla gerçek 5 kayıtta Kontrol yeniden koşulur (`InsanDogrusuTeshisTest`) ve doğru notada gri ve kırmızı
  oranı raporlanır (ölçüt değil; A/B/C'nin girdisi). Ürüne alma ayrı karar.

## 6. YASAKLI farkı

- **Y-47** (harmonik dışı tepe ENERJİ payı ortalaması, ±%3): ayırmadı, vibrato ve kendi yankı yabancı sayılıyordu. Burada
  ölçü tur 3'ün kare payı kalır; K1 durağan tabanı, K2 süreklilik ve uzun yankıyı, K3 ortak yabancı temeli ekler. Enerji
  oranı ve ±%3 tolerans kullanılmaz.
- **Y-44** (yazılı perde aralığıyla süzme): hiçbir aday yazılı partiye ya da hedef notaya bakmaz.
- **Y-62…Y-92** (referans üstü sızıntı/hizalama): referans sesi ya da hiza kullanılmaz; yalnız kaydın kendi spektrumu.
- Eşik gevşetme tek başına aday değildir: taban yöntemin eşiği de ızgarada ölçülür ve raporlanır, ama seçilebilmesi için
  ölçüt 1–4'ü tutması gerekir (yeni yöntem sayılmaz).

## Ek 1 (07.12.2026, eğitim/dış ölçümünden ÖNCE; gerçek kayıtların kare dökümüne bakıldıktan SONRA)

Döküm aracı (`EslikKapisiDokumTest`) ilk olarak gerçek 10 kayıtta koştu (taban Python yeniden üretimi Kotlin puanıyla
|fark| ≤ 0,001). Taban puan: tek partili 5 kayıt 0,57 / 0,57 / 0,41 / 0,41 / 0,09; çok sesli 5 kayıt 0,84 / 0,88 / 0,87 /
0,66 / 0,54 (piyanolu jentends 0,54 < Bisiklet Bass 0,57: tabanda hiçbir eşik ayırmıyor). K1–K3 aynı sırayı koruyor (yanlış
alarmı en çok düşüren K2-g0,8: tek parti 0,36 / 0,20 / 0,16 / 0,15 / 0,01, çok ses 0,62–0,68 / 0,26 / 0,14). Yabancı tepelerin
f/f0 dağılımı: Bisiklet Bass 1,5 / 2,5 / 4,5 / 3,5 / 7,5 × f0 (yarım tam sayılı: f0/2 alt harmoniği, alt oktavda bir kaynak ya da
alt harmonikli fonasyon; f0 ortancası 218 Hz, yazılı partiyle uyumlu, oktav hatası değil); J'entends soprano-tenor 1,0 / 0,5 /
1,5 × f0 (alt oktavda ikinci ses: adı ve 0,5 × f0 tepesi tenorun birlikte söylediğini düşündürüyor); Kızılcık Alto 2,5 / 1,5 /
1,0 / 0,5 × f0 (`ArkaPlanOrani` bu kayıtlarda 0,28 / 0,48: öbür partiler arka planda duyuluyor). **Bu yüzden gerçek satır
artık yansız değildir ve etiketin kendisi (5 kaydın gerçekten "yalnız kendi ses" olup olmadığı) şüphelidir;** rapora yazılır.

Bu gözleme dayanan tek ek aday (seçim kuralı, ızgara ve ölçütler aynen):

- **K4 — alt oktav kendi:** "kendi" referanslara her kendi perdenin alt oktavı (f0/2) da eklenir (şimdiki kare + geçmiş
  penceresi G = 0,3 sn); yani f0/2'nin harmonikleri (0,5; 1,5; 2,5 … × f0) yabancı sayılmaz. Bedeli: koristin bir oktav
  altında çalan/söyleyen eşlik görünmez olur; terslerin (üçlü, beşli) yabancılığı kalır. Y-48 (ürün oktavından katlama) ile
  ilgisi yok: perde kestirimi ve oktav kararı değişmez, yalnız eşlik algısının "kendi" kümesi.
