# Nota Uyumu yol haritası: V1–V7 (20.12.2026)

Başlangıç: imzalı Nota Uyumu 5.584 (main) + taslak PR #33 (deneme.585: Kontrol'de kulaklık mikrofonu, kısık yavaş
cümlede gri düzeltmesi K-132). Ekrem'in 5.584 sonrası sözü: "büyük oranda düzeldi ama hâlâ bir şeyler eksik gibi".

Yazılırken mevcut özellikler tarandı (563 metin, `ui/` ekranları) ve zaten olanlar tekrar önerilmedi: zor yerler ve
günlük çalışma planı, tempo basamağı (temiz söyleyince hızlandır), son denemeler ve gelişme, oktav affı, eşliksiz başta
akor, sonuç kartını şefe gönderme, Koro Paketi, Kontrol (herhangi bir kaydı notaya göre denetleme), cihaz kontrolü
sihirbazı, hata paketi ve onu yeniden puanlayan `SahaPaketiTest`.

**Neden V7'de duruyor:** V8 ve sonrası için aklıma gelenler (iPhone/web eşitliği, tablet düzeni, nota okuma kalitesi)
Ekrem'in kullanımında karşılığı olmayan ya da ayrı büyük projeler. Şişirmemek için V7'de durdum.

Ortak kurallar her sürümde geçerli: 0 TL, ağ ve dış API yok, her şey cihazda; doğru söyleyen koristi asla yanlış
saymamak (±25 cent); ürün yöntemi değişirse held-out ölçümden önce ön-kayıt; her sürüm kendi dalında taslak PR; main'e
birleşme ve imzalı sürüm yalnız Ekrem "birleştir" deyince; telefonda denenmeyen hiçbir şey "bitti" sayılmaz.

## Durum (21.12.2026 sabahı)

| Sürüm | Durum |
|---|---|
| V1 | Kod ve testler tamam (yerelde); telefonda denenmedi |
| V2 | Kod ve testler tamam (yerelde); telefonda denenmedi |
| V3 | Held-out ölçütleri tuttu; kod tamam (yerelde); telefonda denenmedi |
| V4 | Kod ve testler tamam (yerelde); telefonda ve WhatsApp'ta denenmedi |
| V5 | Gerçek oda kaydı bekliyor; saha tablosu hazır |
| V6 | Bir aday denendi, ön-kayıt ölçütü tutmadı (Y-250); açık |
| V7 | Başlanmadı |

## V1: gerçek kayıt döngüsü (saha verisi)

- **Ne ekler:** Sonuç ekranındaki "Bu sonuç yanlış" düğmesi geliştirici ayarı gerekmeden herkese görünür. Pencerede tek
  dokunuşla ne yanlış olduğu seçilir: "doğru söyledim, kırmızı çıktı", "yanlış söyledim, yeşil çıktı", "gri kaldı",
  "başka". Seçim pakete (`hata.json` → `sorun`) yazılır; `SahaPaketiTest` paketi bu yönle birlikte raporlar.
  Kitaplık dosyaları bir anda yazılır (geçici dosya + ad değiştirme; Android testindeki yarışın kök nedeni).
- **Neden:** Kalan büyük sorunların hepsi (oda konuşması, gerçek dört partili koro, Bluetooth mikrofon etkisi) gerçek
  kayıt bekliyor. Düğme gizli olduğu için kayıt gelmiyor. Koristin bir dokunuşla "burası yanlış" demesi, sentetikten
  gerçeğe geçişin tek yolu.
- **Doğrulama:** çekirdek testleri (yeni alan gidiş-dönüş, eski paket okunur); Android CI; telefonda bir paket
  hazırlayıp gönderme (Ekrem).
- **Tahmini süre:** 2 saat (tahmin).

## V2: ilk notanı bul

- **Ne ekler:** Eser ekranında "İlk notanı bul": uygulama partinin ilk notasını 2 sn çalar, sonra dinler; ekranda notanın
  adı ve kaç cent tiz/pes olduğu görünür; ±25 cent içinde 1 sn tutunca "Buldun" der. Çalma ve dinleme sırayla olduğu için
  kulaklıksız da çalışır (mikrofon çalınan sesi duymaz).
- **Neden:** Eşliksiz girişte ilk notayı tutturamamak korist için en sık sorun; şu an uygulama yalnız söyledikten sonra
  "pes kaldın" diyor. Partinin ilk notasını bulmak koro provasının başındaki işin aynısı.
- **Doğrulama:** çekirdekte durum makinesi sentetik tonlarla (doğru, 30 cent pes, oktav kayık, sessizlik, gürültü);
  doğru ses 1 sn'de "buldun" olmalı, 30 cent pes olmamalı. Telefonda Bas partisiyle bir deneme (Ekrem).
- **Tahmini süre:** 3 saat (tahmin).

## V3: giriş zamanlaması (erken/geç girdin)

- **Ne ekler:** Sonuç ekranında, susmadan sonra gelen girişlerde (cümle başları) "3. ölçüde geç girdin, yaklaşık 0,3 sn"
  gibi bir satır. Yalnız bilgi: puanı değiştirmez, nota rengini değiştirmez; emin olunmayan girişte hiçbir şey demez.
- **Neden:** Uygulama şu an yalnız perdeye bakıyor. Koroda girişler en az perde kadar önemli ve şefin en çok düzelttiği şey.
- **Doğrulama:** ön-kayıt; sentetik söyleyiş: doğal ±80 ms oynamalı doğru korist girişlerin en çok %1'inde uyarı alır,
  250 ms geç/erken girişlerin en az %90'ı yakalanır; gecikme telafisi hatası ±40 ms iken de tutmalı.
- **Tahmini süre:** 3–4 saat (tahmin).

## V4: şef özeti

- **Ne ekler:** "Sonucumu şefe gönder" sonuç kartının yanına küçük bir sonuç dosyası ekler (puan, parti, ölçü ölçü
  yüzdeler; ses yok). Şef birden çok dosyayı uygulamada açınca parti × ölçü tablosu çıkar: hangi partide hangi ölçüler
  zor, kaç kişi göndermiş. Her şey WhatsApp ile, sunucusuz.
- **Neden:** Koro katmanının en küçük, en işe yarar parçası: şef provadan önce nereye zaman ayıracağını görür.
- **Doğrulama:** çekirdekte dosya gidiş-dönüş, bozuk/yabancı dosya reddi, birleştirme hesabı; telefonda iki sonuç
  dosyasını açma (Ekrem).
- **Tahmini süre:** 3 saat (tahmin).

## V5: oda konuşması kırmızısı

- **Ne ekler:** Odada konuşma varken susan ya da doğru söyleyen koristte çıkan haksız kırmızıyı azaltır (K-124'ün −5 dB
  konuşmada held-out 60–63'te %1,2 artırdığı haksız kırmızı dahil).
- **Neden:** 5.584 sonrası açık kalan en görünür hata. Sentetik konuşma gerçek oda sesini temsil etmiyor (Y-249).
- **Doğrulama:** önce Ekrem'in V1 ile gönderdiği oda kayıtları; ön-kayıt; held-out'ta haksız kırmızı düşmeli, yakalama
  düşmemeli.
- **Tahmini süre:** kayıtlar geldikten sonra 1 gün (tahmin).

## V6: canlı rengin hızı

- **Ne ekler:** Hızlı sözlü bölümde canlı rengin geç ve yanlış yanması (K-125) için canlı ölçerin kendisini hızlandırma.
- **Neden:** K-126 kısa notayı gri bırakarak kırmızıyı %6'dan %1,8'e indirdi ama ölçer hâlâ yavaş; hızlı bölümde canlı
  renk az şey söylüyor.
- **Doğrulama:** ön-kayıt; held-out hızlı sözlü senaryoda doğru söyleyişte kırmızı ≤%1, yanlış nota yakalama aynı.
- **Tahmini süre:** 1–2 gün (tahmin).

## V7: kulaklıksız (hoparlör) mod

- **Ne ekler:** Kulaklık takmadan eşlikle söyleyip güvenilir puan alma.
- **Neden:** Herkesin her provada kulaklığı yok. Şu an hoparlör modu notaların çoğunu "değerlendirilemedi" bırakıyor.
- **Doğrulama:** K-074 şartı (A3 yerel hizalama gerilemesi giderilmeden açılmaz); gerçek cihazda yankı ölçümü.
- **Tahmini süre:** 3–5 gün (tahmin).
