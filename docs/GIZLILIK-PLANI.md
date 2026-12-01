# Gizlilik: veri envanteri ve plan (KVKK)

> plan-privacy-compliance skill'iyle hazırlandı (01.12.2026). Bu bir hukuk görüşü değildir; envanter koddan çıkarıldı, gizlilik metniyle karşılaştırıldı. Belirsiz kalan noktalar "Hukuki görüş gerekebilir" diye işaretli.

Uygulamanın gizlilik metni (Android `gizlilik_notu`, web `M.genel.gizlilik`): "Kaydın telefonundan çıkmaz. Söylediğin yalnız bu telefonda değerlendirilir. Dışarıya yalnız senin paylaştığın sonuç kartı ve paketler gider."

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
| Web: IP adresi, tarayıcı bilgisi | Web oynatıcıyı açarken GitHub Pages sunucusu | GitHub'ın sunucu kayıtları | GitHub (ABD) | GitHub'ın politikasına göre | GitHub Pages barındırması |

Üçüncü taraf analiz, reklam ya da çökme toplama kitaplığı yok (`scripts/uyum_kontrol.sh` maliyet ve gizlilik denetimleri bunu her gönderimde sınar). Uygulama hiçbir sunucuya veri göndermez; ağ çağrıları yalnız aynı siteden örnek paket ve lisans metni okur (`scripts/uyum/ag-izinli.txt`).

## 2. Bulgular

| # | Bulgu | Gereklilik | Önem | Kanıt |
|---|---|---|---|---|
| G1 | Web oynatıcıyı açan herkesin IP adresi GitHub Pages sunucu kayıtlarına düşer; GitHub yurt dışındadır. Gizlilik metni bunu söylemiyor ("Kaydın telefonundan çıkmaz" doğru, ama sayfa ziyareti bilgisi GitHub'a gider) | KVKK md. 10 (aydınlatma), md. 9 (yurt dışına aktarım) | P1 | `web/` GitHub Pages'te barınıyor |
| G2 | Sorun raporu cihaz modeli ve son iletileri içerir; paylaşmadan önce kullanıcıya içerik gösteriliyor mu? | KVKK md. 10 (aydınlatma) | P2 | `SorunRaporu.olustur`: paylaşım ekranında metin görünür (kullanıcı gönderilecek metni görür) |
| G3 | Koro üyeleri arasında çocuk olabilir; uygulama kişisel veri toplamadığı için ek önlem gerekmiyor | KVKK genel ilke | — | Envanter |
| G4 | Toplanan ile beyan edilen arasında fark yok: mikrofon sesi saklanmıyor ve dışarı çıkmıyor | — | — (uyumlu) | `uyum_kontrol: gizlilik` (ses gönderen ağ çağrısı yok) |

Hukuki görüş gerekebilir: G1'de GitHub Pages ziyaret kayıtlarının KVKK açısından "yurt dışına aktarım" sayılıp sayılmadığı ve bunun için açık rıza gerekip gerekmediği.

## 3. Plan

- **P1 (G1):** Web oynatıcının gizlilik metnine bir cümle eklenir: "Bu sayfa GitHub'da barınıyor; sayfayı açtığında GitHub bağlantı bilgilerini (IP adresi gibi) kendi kayıtlarında tutar. Söylediğin ve kayıtların GitHub'a gitmez." GitHub'ın gizlilik bildirimine bağlantı verilir. Uygulama: `web/src/metinler.ts` (M.genel.gizlilik). **Bu sürümde yapıldı.**
- **P2 (G2):** Sorun raporu paylaşılmadan önce içeriği gösterilir (bugün paylaşım ekranında görünüyor); ekranda "Rapor şu bilgileri içerir: sürüm, telefon modeli, son iletiler" cümlesi var mı, cihaz testinde bakılır (`CIHAZ-TESTI-20DK` 1.1'den sonra Hakkında, Sorun bildir).

Mağaza etiketi: uygulama Play Store'da değil (APK doğrudan dağıtılıyor); Data Safety formu bugün gerekmiyor. Mağazaya çıkılırsa yukarıdaki envanter formu doldurmak için yeterli.
