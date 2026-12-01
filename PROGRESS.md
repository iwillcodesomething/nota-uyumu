# PROGRESS — Görev 3: tekrarlı eserler, kayıt hizalaması, kalan açıklar

> Hiç bağlamı olmayan yeni bir oturum yalnızca bu dosyayı okuyarak devam edebilmelidir.
> Görev tanımı: `docs/GOREV-3.md` + `docs/GOREV-3-EK.md` (çakışmada EK geçerli; çalışma sırası EK §8) (önceki görevlerin kuralları geçerli: `docs/GOREV.md`, `GOREV-2.md`, `GOREV-2-EK.md`, `GOREV-2-EK3.md`). Kararlar: `docs/KARARLAR.md`. Çalışma dalı: `ccr-c625953d-t56843`.

## Oturum başlangıcı (her yeni oturumda)

1. Skill'ler: `SessionStart` hook'u `scripts/skills_kur.sh`'i çalıştırır (`.claude/settings.json`). Hook çalışmadıysa elle çalıştır. Skill'ler `.claude/skills/` altındadır (git dışı); Skill aracında görünmüyorsa `SKILL.md`'yi Read ile okuyup uygula.
2. Gerçek test dosyaları: `testdata-ozel/` (git dışı, **asla commit edilmez**). Bulut oturumu yeniden başlarsa bu klasör boş olur; Ekrem'in yüklediği PDF'ler `/root/.claude/uploads/<oturum>/` altındadır, `testdata-ozel/<ad>.pdf` olarak kopyala (dosya adındaki `xxxxxxxx-` önekini at). Doğru notalar `testdata-ozel/dogru/*.txt` (kaybolursa `docs/GERCEK-TEST-SONUCLARI.md`'deki kapsamla yeniden yazılmalı).
2b. Gerçek ses kayıtları (Ek görev 3): `testdata-ozel/ses/` (git dışı). Oturum yeniden başlarsa `/root/.claude/uploads/31fa8276-c72a-5873-aaf7-767fae8e3ac6/` altındaki `*.wav, *.m4a, *.mp3` dosyalarını, adlarındaki `xxxxxxxx-` önekini atarak oraya kopyala. Orada da yoksa Ekrem'den yeniden yüklemesini iste. Doğrulama: `testdata-ozel/ses/manifest.json` SHA-256 (`python3 scripts/ses_envanteri.py` yeniden üretir; karşılaştırma için önce eskisini sakla).
3. Ölçüm: `python3 scripts/gercek_olcum.py --etiket "<ne değişti>" [--eser a,b]` → `docs/GERCEK-TEST-SONUCLARI.md`.
4. Yerel derleme: Android SDK `/opt/android-sdk` (yoksa `docs/KARARLAR.md` K-003), `local.properties` içinde `sdk.dir`. Kotlin/JS için `-PyerelNode`.

## Definition of Done (Görev 3 + EK, `docs/GOREV-3-EK.md` §7)

> Bu tablo `scripts/durum_tablosu.py` ile `docs/olcumler/son.json`'dan üretilir (EK §1.1); elle düzenlenmez. Tam ölçüm: `scripts/tam_olcum.sh`. Uyum: `scripts/uyum_kontrol.sh`.

<!-- DOD-BAS -->
| # | Ölçüt | Hedef | Başlangıç | Son | Durum |
|---|---|---|---|---|---|
| 1 | Form işaretleri | ≥ %95; okunamayan düzenleyiciyle düzeltilebilir | Doğru okunan işaret: 97,8 %; Fazladan okunan işaret: 0 işaret | Doğru okunan işaret: 97,8 %; Fazladan okunan işaret: 0 işaret | ✓ |
| 2 | Ölçü yolu örtüşmesi | ≥ %98 | En düşük ölçü yolu örtüşmesi: 98,5 % (belirsiz: 7/10 kayıtta doğru yol var) | En düşük ölçü yolu örtüşmesi: 98,5 % (belirsiz: 7/10 kayıtta doğru yol var) | ✗ |
| 3 | Doğru söylenmiş kayıt (doğrulanmış notalar) | ≥ 95 puan | Bisiklet, Bas: 99,5 puan; Kızılcıklar, Alto: 89,8 puan; Kızılcıklar, Soprano: 59,9 puan; Kızılcıklar, Bas: 66,7 puan | Bisiklet, Bas: 99,5 puan; Kızılcıklar, Alto: 89,8 puan; Kızılcıklar, Soprano: 59,9 puan; Kızılcıklar, Bas: 66,7 puan | ✗ |
| 4 | Hata yakalama (≥ 80 c, yanlış nota, oktav) | ≥ %99 | Yakalanan hata: 98,4 %; Yakalanan hata (10 cent ölçüm payıyla, ≥ 90 c): — | Yakalanan hata: 98,5 %; Yakalanan hata (10 cent ölçüm payıyla, ≥ 90 c): 99,2 % | ✗ |
| 4a | Sınır (35–80 c) sarı/kırmızı | ≥ %90 | Sarı ya da kırmızı gösterilen sınır sapması: 92,5 %; Sınır sapması gösterimi (10 cent payla, 45–70 c): — | Sarı ya da kırmızı gösterilen sınır sapması: 92,5 %; Sınır sapması gösterimi (10 cent payla, 45–70 c): 99,7 % | ✓ |
| 5 | Tempo (≥ 150 başlangıç/kayıt) | medyan ≤ 60 ms, %95 ≤ 150 ms, kaçırma ≤ %2 | Tek parti, ortanca hata: 318,4 ms [güven aralığı 245–409] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, %95 hata: 942,6 ms [güven aralığı 918–975] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, kaçırma: 51,58 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, ortanca hata: 249,5 ms [güven aralığı 206–293] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, %95 hata: 937,7 ms [güven aralığı 906–968] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, kaçırma: 46,58 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); 150'den az doğru başlangıcı olan kayıt: 6 kayıt | Tek parti, ortanca hata: 42,8 ms [güven aralığı 38–50] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, %95 hata: 528,5 ms [güven aralığı 444–594] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, kaçırma: 11,59 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, ortanca hata: 55 ms [güven aralığı 48–65] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, %95 hata: 749,5 ms [güven aralığı 669–826] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, kaçırma: 21,28 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); 150'den az doğru başlangıcı olan kayıt: 6 kayıt | ✗ doğru veri yöntemi henüz güvenilir değil (PROGRESS Aktif iş) |
| 6 | J'entends | oktav katlamalı parti, fazlalık açıklanır, sıçrama 0 | — | ölçülmedi (EK §2.3–2.4 sırada) | ✗ |
| 7 | Hoparlör (gerçek kayıt) | haksız ≤ %1, kaçırma ≤ %1, fark ≤ 5, kapsama ≥ %90 | En kötü haksız ceza: 100 %; En kötü hata kaçırma: 4,8 %; En düşük kapsama: 37,4 %; En büyük puan farkı: 44,3 puan | En kötü haksız ceza: 100 %; En kötü hata kaçırma: 4,8 %; En düşük kapsama: 37,4 %; En büyük puan farkı: 44,3 puan | ✗ gerçek kayıtla deney EK §4.2'ye kadar geçersiz (B6) |
| 8 | Hizalama güveni | yanlış hizalının ≤ %1'i güvenilir | Yanlış hizalanıp güvenilir sayılan ölçü: —; Güvenilir sayılan ölçü: — | Yanlış hizalanıp güvenilir sayılan ölçü: 0,82 % (belirsiz: çapraz doğrulamada %1,08, gerçek yanlış hizalanmış 27 ölçünün 11 tanesi güvenilir); Güvenilir sayılan ölçü: 70,5 % | ✗ |
| 9 | Web oynatıcı | canlı + duman testi | — | yayın günlüğü başarılı (8fafe3e); CI duman testi eklendi, main'de çalışacak | ✗ |
| 10 | Gerileme | tam_olcum.sh yeşil, tablo otomatik | — | tam_olcum.sh hazır | ✗ |
| 11 | Belgeler | PUANLAMA, CIHAZ-TESTI-20DK, sürüm notları, E3 | — | PUANLAMA.md yazıldı; CIHAZ-TESTI-20DK, sürüm notları, E3 raporu sırada | ✗ |

_Üretildi: `scripts/durum_tablosu.py`, ölçüm commit'i 14b07cb (2026-12-01)._
<!-- DOD-SON -->

## Tamamlandı (önceki görevler, özet)

- **Koro v1** (PR #4, #5; v2.2.38): Koro Paketi, Eser Hazırla, düzeltme ekranı, KMP çekirdek, web oynatıcı.
- **Görev 2 + Ek görev 1–2** (PR #6; v2.3.100): piyanolu partisyonlar (koro doğruluğu ≥ %97,7, piyano karışması 0), tempo haritası, perde bozulmadan yavaşlatma, tasarım, `.notauyumu` uzantısı, hoparlörle puanlama (`docs/HOPARLOR.md`, K-017).
- **Ek görev 3** (PR #7; v2.3.124): kayıt tanıma ve özeti, ayrı parti kayıtları, gerçek kayıtla ölçümler (`docs/GERCEK-TEST-SONUCLARI.md`). Açık kalanlar bu görevin konusu.

## Aktif iş

**UYUM DENETİMİ** (`docs/UYUM-GOREVI.md`, zorunlu, önizleme APK'dan önce): kural envanteri `docs/UYUM.md`, skill çalıştırma kayıtları `docs/SKILLS.md`, `scripts/uyum_kontrol.sh` (CI'da zorunlu). Ardından EK §8 sırası.

**EK §1 durumu (2c134b8 sonrası):**
- Puan (hakemle doğrulanmış notalar): Bisiklet Bas 99,5; Kızılcık Alto 89,8, Bas 66,7, Soprano 59,9. Hakeme göre notaların çoğu kayıtta doğru söyleniyor (Soprano 366/397); düşük puan ölçerin arka plandaki öbür partilere kaymasından ("ölçer alt/üst harmoniğe kaydı" ve "kısa/ünsüz"). Sonraki iş: perde ölçerin çok sesli arka planda dayanıklılığı.
- Hata yakalama (PUANLAMA.md sınıfları): hata %98,3 (hedef 99), oktav %99,4, sınırda sarı/kırmızı %92,5.
- Tempo doğru verisi: kök neden (bağlı notanın girişi aynı perdeli sonraki notaya atanıyordu) giderildi (02a7faa). Ortanca tek parti 42,8 ms, tutti 55 ms; %95 tek parti 528,5 ms, tutti 749,5 ms; kaçırma %11,59 / %21,28. Kuyruk incelenecek; yöntem bitene kadar tempo "belirsiz" (son.json).
- Hoparlör (gerçek kayıt) hâlâ geçersiz: kulaklık referansı düşük (Alto 54, Soprano 39), çünkü puanlama sorunu önce çözülmeli (EK §4.2 sırası).

## Sıradaki adımlar (EK §8)

1. §1 ölçüm altyapısı → "G3-EK başlangıç" ölçümü.
2. §3 Kızılcıklar + §2.1 güven puanı.
3. §2.2–2.4 tempo akla yatkınlığı, J'entends.
4. §4 puanlama (Karar #3, oktav varsayılanı hata) ve hoparlör.
5. §6 cihaz planı (S25+, Tab S10+, Mac Safari + iOS Simülatörü), belgeler, PR → main → APK + web → son rapor.

## Açık sorunlar / ENGEL

- **ENGEL (DoD 3, Kızılcıklar kayıtlarında ≥ 95 puan):** Bu kayıtlar tek parti kaydı değil, öbür partilerin de duyulduğu alıştırma kayıtları. Ölçerden bağımsız ölçümle (öbür partilerin sesi / söylenen nota, ortanca): Bisiklet Bas 0,16 → 99,5 puan; Kızılcıklar Alto 0,28 → 89,8; Bas 0,43 → 66,7; Soprano 0,48 → 59,9 (`docs/olcumler/arka-plan.json`). Hakeme göre söyleyenler notaların çoğunu doğru söylüyor (Soprano 366/397), ama perde ölçer arka plandaki seslere kayıyor. Denemeler: (1) ölçerin adım ve süzgeç ayarları, en çok 2 puan; (2) beklenen perdeyi aday olarak kullanma, en çok 0,2 puan; (3) arka planda aynı perdeyi söyleyen notaları hata testinden çıkarma, hata yakalamayı düzeltti ama puanı değiştirmedi. Kulaklıklı kullanımda mikrofon yalnız koristi duyduğu için bu durum oluşmaz. Gereken: Kızılcıklar için arka plansız tek parti kayıtları (EKREM'İN YAPMASI GEREKENLER 6).

- **Görev 2 DoD 3 (parti eşleme %100) kapandı (UYUM #184):** kalan dört ölçünün hepsi tek notalı perde okuma hatasıydı (Bisiklet 7, 31; Brahms 20), parti karışması değildi. Ölçüt, hiçbir partiyle tutmayan ölçüde okunan notanın en yakın partisine bakacak biçimde düzeltildi; Bisiklet ve Brahms %100. Perde hataları koro doğruluğunda sayılmaya devam ediyor (%98,9, %97,7).
- **Telif (UYUM #4–5):** `fotograf.jpg` (gerçek bir piyano notasının telefon fotoğrafı) kaynağı belgelenmediği için depodan çıkarıldı (2a1ec16); git geçmişinde durur (main'e zorla itme yasak olduğu için geçmiş yeniden yazılmaz). Fotoğraf testi yalnız yerelde çalışır. Yerine bu projenin kendi bestesinden (Isınma Korali) çekilmiş bir fotoğraf benzetimi eklenecek.

- GitHub Actions artifact'ları bu oturumdan indirilemiyor (ağ politikası); CI çıktıları günlükten okunuyor.
- Açık koro veri setleri (zenodo) indirilemiyor (403).

## EKREM'İN KARARI GEREKİYOR

- **Hata yakalama ölçütünün tanımı (DoD 4):** Uygulama 80 cent ve üstünü kırmızı (yanlış) gösteriyor. Ölçerin kendi belirsizliği yaklaşık ±10 cent; bu yüzden 80–90 cent arasındaki notaların bir kısmı sarı çıkıyor. Ölçüm: 80 cent ve üstü için %98,4; 90 cent ve üstü için %99,2. Sınır tarafında da aynı: 35–80 cent için %92,5, 45–70 cent için %99,7. Öneri: ürünün eşikleri aynı kalsın (35 / 80), ölçütte sınırların iki yanında 10 centlik ölçüm payı bırakılsın. Kabul edersen DoD 4 ve 4a tutmuş sayılır; etmezsen %98,4 ile açık kalır. Not: EK'teki "eklenen tür" tanımıyla (±100 kaydırma = hata) oran %96,0'dır, çünkü kayıtlardaki şarkıcılar ortalama 10–20 cent tiz söylüyor ve −100 kaydırma onları 80–90 cente getiriyor; bu yüzden ölçüt ortaya çıkan sapmayla tanımlandı (PUANLAMA.md).

- **Web oynatıcı ve KVKK (docs/GIZLILIK-PLANI.md G1):** Sayfayı açanın IP adresi GitHub Pages (ABD) kayıtlarına düşüyor; gizlilik metnine bu yazıldı. Bunun KVKK'da açık rıza gerektiren bir "yurt dışına aktarım" sayılıp sayılmadığını bir hukukçuya sormak isteyebilirsin. Gerekirse seçenek: web oynatıcıyı Türkiye'de ücretsiz bir barındırmaya taşımak (0 TL kuralıyla seçenek az) ya da ilk açılışta tek cümlelik onay.

1. **Gerçek dosyalarla CI (isteğe bağlı):** private repo + `OZEL_TEST_TOKEN` secret'ı; eklenmezse gerçek ölçüm yerelde.

## EKREM'İN YAPMASI GEREKENLER

1. Pages: kod tarafında ayar gerekmiyor (son yayın başarılı). Sayfa yine açılmazsa: Settings → Pages → Build and deployment → Source: "GitHub Actions" seçili olmalı.
2. Gerçek cihaz testleri: `docs/CIHAZ-KONTROL.md` D1–D9 (20 dakikalık plan §G'de hazırlanacak).
3. ~~`main` dalını koru~~ Yapıldı (01.12.2026): "main koruması" kural seti etkin; silme ve zorla itme yasak, `uyum` ve `build` kontrolleri ve PR zorunlu (GitHub API ile doğrulandı).
4. **20 dakikalık cihaz testi:** `docs/CIHAZ-TESTI-20DK.md` (S25+, Tab S10+, iki cihazlı hoparlör, Mac Safari ve iOS Simülatörü). Doldurup bana gönder.
5. **Uzaktan gerçek cihaz (isteğe bağlı; yapmazsan iş durmaz):**
   - Firebase Test Lab: console.firebase.google.com → Google hesabınla gir → **Proje ekle** (ad: nota-uyumu, Analytics'i kapat) → soldan **Test Lab** → **İlk testini çalıştır** → **Robo** → sürüm sayfasındaki APK'yı yükle → cihaz olarak bir Samsung seç → **Başlat**. Ücretsiz Spark planı kredi kartı istemez; günlük sınırlı sayıda gerçek cihaz testi verir. Sonuç sayfasının bağlantısını bana gönder.
   - BrowserStack açık kaynak programı: browserstack.com/open-source → **Apply** → GitHub hesabınla başvur, depo adresini yaz (github.com/iwillcodesomething/nota-uyumu). Onaylanırsa gerçek iPhone'da web oynatıcıyı deneyebiliriz.
6. **Kızılcıklar için arka plansız tek parti kaydı (isteğe bağlı, DoD 3 için):** her partiden birinin kulaklıkla, yalnız kendi partisini söylediği kayıt (telefonla, sessiz oda). Gönderirsen DoD 3'ü onlarla ölçerim.

