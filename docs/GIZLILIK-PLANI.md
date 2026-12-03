# Gizlilik: veri envanteri ve plan (KVKK)

> plan-privacy-compliance skill'iyle hazırlandı (01.12.2026). Bu bir hukuk görüşü değildir; envanter koddan çıkarıldı, gizlilik metniyle karşılaştırıldı. Belirsiz kalan noktalar "Hukuki görüş gerekebilir" diye işaretli.

Uygulamanın gizlilik metni (Android `gizlilik_notu`, web `M.genel.gizlilik`): "Kaydın telefonundan çıkmaz. Söylediğin yalnız bu telefonda değerlendirilir. Dışarıya yalnız senin paylaştığın sonuç kartı ve paketler gider." Android'e EK2 E4 ile eklenen cümle: "Ekran kilitliyken kayıt sürerse bildirimde \"Kayıt yapılıyor\" yazar; \"Kaydı durdur\" ile her an durdurabilirsin." Web'e: "Sekme arka plana geçince ya da ekran kilitlenince kayıt durur; mikrofon arka planda açık kalmaz."

## 1. Veri envanteri (koddan)

| Veri | Nerede toplanır | Nerede saklanır | Kiminle paylaşılır | Saklama süresi | Dayanak |
|---|---|---|---|---|---|
| Mikrofon sesi (korist söylerken) | `PracticeEngine` (Android), AudioWorklet (web) | Saklanmaz: bellekte perdeye çevrilir, ses atılır | Kimseyle | Oturum süresi | Kullanıcının başlattığı işlem; izin ekranı (RECORD_AUDIO, tarayıcı mikrofon izni) |
| Perde ölçümleri ve puan, en iyi skorlar | Puanlama | Telefonda uygulama verisi (Android), IndexedDB (web) | Kimseyle; kullanıcı isterse sonuç kartı | Uygulama silinene ya da eser silinene kadar | Uygulamanın işlevi |
| Sonuç kartı (eser, parti, yüzde, zor ölçüler, tarih) | Sonuç ekranı | Geçici dosya | Kullanıcının seçtiği kişi ya da grup (WhatsApp vb.) | Paylaşım uygulamasına bağlı | Kullanıcının açık eylemi |
| Nota nota ayrıntı (CSV) | Sonuç ekranı, isteğe bağlı | Geçici dosya | Kullanıcının seçtiği kişi | Aynı | Kullanıcının açık eylemi (cihaz testi için) |
| Sorun raporu: sürüm, cihaz markası ve modeli, Android sürümü, son iletiler, son çökme izi | `SorunRaporu` | Çökme izi `son_cokme.txt` (uygulama verisi) | Kullanıcının seçtiği kişi | Bir sonraki rapora kadar | Kullanıcının açık eylemi |
| Ölçülen gecikme, ayarlar | Ayarlar | Uygulama verisi, IndexedDB | Kimseyle | Uygulama silinene kadar | İşlev |
| Koro Paketleri (nota, çalışma sesi) | Kullanıcı açar | Uygulama verisi, IndexedDB | Kimseyle (kullanıcı yeniden paylaşabilir) | Silinene kadar | İşlev |
| Web: KVKK onayı (`kvkk-onay` = `1`) | Web oynatıcının ilk açılıştaki "Başlamadan önce" penceresi (`web/src/onay.ts`) | Tarayıcının localStorage'ı, yalnız bu cihazda | Kimseyle | Kullanıcı geri alana ya da tarayıcı verisini silene kadar | Aydınlatma kaydı (KVKK md. 10) |
| Web: IP adresi, tarayıcı bilgisi | Web oynatıcıyı açarken GitHub Pages sunucusu | GitHub'ın sunucu kayıtları | GitHub (ABD) | GitHub'ın politikasına göre | GitHub Pages barındırması |

Üçüncü taraf analiz, reklam ya da çökme toplama kitaplığı yok (`scripts/uyum_kontrol.sh` maliyet ve gizlilik denetimleri bunu her gönderimde sınar). Uygulama hiçbir sunucuya veri göndermez; ağ çağrıları yalnız aynı siteden örnek paket ve lisans metni okur (`scripts/uyum/ag-izinli.txt`).

## 2. Bulgular

| # | Bulgu | Gereklilik | Önem | Kanıt |
|---|---|---|---|---|
| G1 (kapandı, v2.5) | Web oynatıcıyı açan herkesin IP adresi GitHub Pages sunucu kayıtlarına düşer; GitHub yurt dışındadır. Gizlilik metni bunu söylemiyor ("Kaydın telefonundan çıkmaz" doğru, ama sayfa ziyareti bilgisi GitHub'a gider) | KVKK md. 10 (aydınlatma), md. 9 (yurt dışına aktarım) | P1 | `web/` GitHub Pages'te barınıyor |
| G2 | Sorun raporu cihaz modeli ve son iletileri içerir; paylaşmadan önce kullanıcıya içerik gösteriliyor mu? | KVKK md. 10 (aydınlatma) | P2 | `SorunRaporu.olustur`: paylaşım ekranında metin görünür (kullanıcı gönderilecek metni görür) |
| G3 | Koro üyeleri arasında çocuk olabilir; uygulama kişisel veri toplamadığı için ek önlem gerekmiyor | KVKK genel ilke | — | Envanter |
| G4 | Toplanan ile beyan edilen arasında fark yok: mikrofon sesi saklanmıyor ve dışarı çıkmıyor | — | — (uyumlu) | `uyum_kontrol: gizlilik` (ses gönderen ağ çağrısı yok) |

Hukuki görüş gerekebilir: G1'de GitHub Pages ziyaret kayıtlarının KVKK açısından "yurt dışına aktarım" sayılıp sayılmadığı ve bunun için açık rıza gerekip gerekmediği.

## 3. Plan

- **P1 (G1):** Web oynatıcının gizlilik metnine bir cümle eklenir: "Bu sayfa GitHub'da barınıyor; sayfayı açtığında GitHub bağlantı bilgilerini (IP adresi gibi) kendi kayıtlarında tutar. Söylediğin ve kayıtların GitHub'a gitmez." GitHub'ın gizlilik bildirimine bağlantı verilir. Uygulama: `web/src/metinler.ts` (M.genel.gizlilik). **Bu sürümde yapıldı.**
- **G1 kapandı (v2.5, GOREV-4 §0.1):** Web oynatıcı ilk açılışta "Başlamadan önce" penceresini gösterir: "Bu sayfa GitHub'ın sunucularında barındırılıyor. Sayfayı açtığında IP adresin GitHub'ın yurt dışındaki sunucularında kayda geçebilir. Ses kayıtların ve nota dosyaların telefonundan çıkmaz." Kullanıcı "Anladım, devam et"e dokunmadan paket açılmaz (dosya seçme, örnek eser), dinleme, söyleme ve gecikme ölçümü başlamaz, mikrofon açılmaz. Pencereden "Gizlilik metnini oku" ile gizlilik metni açılır.
  - Onay yalnız tarayıcıda saklanır (localStorage, `kvkk-onay` = `1`, sürümlü). Değer yoksa, bozuksa ya da başka bir sürümse yeniden sorulur; depolama kapalıysa onay o sayfa oturumu boyunca geçerlidir ve sonraki açılışta yeniden sorulur. Bilgilendirme metni değişirse `ONAY_SURUMU` artırılır ve herkese yeniden sorulur.
  - Kitaplığın altındaki "Gizlilik onayını geri al" onayı siler; bir sonraki işlemde yeniden sorulur.
  - Test: `web/tests/onay.spec.ts` (ilk açılış, onaysız paket/dinleme/mikrofon engeli, gizlilik metni, yeniden yükleme, bozuk ve eski değer, depolama kapalı, geri alma, klavye ve odak, büyük yazı) ve `web/tests/erisilebilirlik.spec.ts` (pencere için axe, iki tema).
  - Yukarıdaki hukuki görüş notu duruyor: pencere aydınlatma için eklendi; yurt dışına aktarım için açık rıza gerekip gerekmediğine bir hukukçu bakmalı.
- **P2 (G2):** Sorun raporu paylaşılmadan önce içeriği gösterilir (bugün paylaşım ekranında görünüyor); ekranda "Rapor şu bilgileri içerir: sürüm, telefon modeli, son iletiler" cümlesi var mı, cihaz testinde bakılır (`CIHAZ-TESTI-20DK` 1.1'den sonra Hakkında, Sorun bildir).

Mağaza etiketi: uygulama Play Store'da değil (APK doğrudan dağıtılıyor); Data Safety formu bugün gerekmiyor. Mağazaya çıkılırsa yukarıdaki envanter formu doldurmak için yeterli.
