# PROGRESS — v4.1: Görev 7 + Ek 1 + EK2 (K-036)

> Hiç bağlamı olmayan yeni bir oturum yalnız `CLAUDE.md`, `docs/hafiza/DEVIR.md` ve bu dosyayla devam edebilmelidir.
> Görev tanımları: `docs/gorevler/GOREV-v4-EK2.md` (önce, E1 → E4), `docs/GOREV-7.md`, `docs/GOREV-7-EK1.md`.
> Hafıza: `docs/hafiza/` (kurallar, kararlar, yasaklı yöntemler, ölçütler, sözlük, öğrenilenler, mimari, devir).
> Çalışma dalı: `ccr-c625953d-t56843`; geliştirme `g7-ana`, ölçüm kopyası `/home/user/g7-olcum`. Çıkış: `main` = v3.0.259.
> Önizlemeler `v4.1.0-deneme.N`, sürümler `v4.N` (K-036). Uygulama hiçbir ağ çağrısı yapmaz.

## Definition of Done (etkin görev: v4.1, EK2 + Görev 7 + Ek 1)

Bu tablo `scripts/durum_tablosu.py` ile üretilir ve her zaman etkin görevin DoD'udur (`AKTIF`); elle düzenleme. Ölçülmeyen maddeler `docs/olcumler/dod-elle-v41.json`'dan, başlangıç `docs/olcumler/g7-baslangic.json`'dan okunur. Test: `scripts/test_durum_tablosu.py` (uyum kontrolü çalıştırır).

<!-- DOD-BAS -->
| # | Ölçüt | Hedef | Başlangıç (v3.0.259) | Son | Durum |
|---|---|---|---|---|---|
| E1 | Alakasız dosyada çökme yok (M-E1) | Fuzz 10 000 girdi: çökme 0, asılı 0, yarım veri 0 | — | sürüyor: güvenli içe aktarma alt ajanda; yerelde 300 girdi çökme 0; 10 000 girdilik fuzz kuyrukta (#15) | açık |
| E2 | Tek parti algılama (M-E2) | Tek parti ≥ %99 (her parti ≥ %98); harmonikten sahte parti ≤ %1; T1 kötüleşmez | — | sürüyor: alt ajanda (harmonik farkındalığı, nota bilgili varlık ölçüsü, sormalı karar) | açık |
| E3 | Gürültüye dayanıklı puanlama (M-E3, R-3) | Gürültü kırmızıya dönüşmez; R-2 bozulmaz | — | başlamadı (E2'den sonra) | açık |
| E4 | Arka planda çalışma (M-E4, R-4) | Çalma ve kayıt uygulama arka plandayken sürer; kendiliğinden mikrofon yok | — | başlamadı (E3'ten sonra) | açık |
| A1 | Arka planlı kayıt (T1) | Haksız ceza ≤ %5; değerlendirilemeyen ≤ %10; Bisiklet gerilemez | Haksız ceza ±25, arka planlı kayıtta en kötü: 7,8 %; Değerlendirilemeyen nota, en kötü: 10,5 %; Haksız ceza ±25, Bisiklet: 0 % | Haksız ceza ±25, arka planlı kayıtta en kötü: 7,8 %; Değerlendirilemeyen nota, en kötü: 10,5 %; Haksız ceza ±25, Bisiklet: 0 % | ✗ faktöriyel seçim 001 (kontur): Bas haksız %7,53, değ. yok %10,51 (dev, G7 Ek 1 §1); ENGEL adayı |
| A2 | Hata yakalama (T2) | ≥ %99; oktav ≥ %98 | Yakalanan hata: 98,8 %; Oktav hatası yakalama: 98,3 % | Yakalanan hata: 98,8 %; Oktav hatası yakalama: 98,3 % | ✗ |
| A3 | Tempo (yerel hizalama) | Tek parti ve tutti: %95 ≤ 150 ms, kaçırma ≤ %2 | Tek parti, %95 hata: 150,3 ms [güven aralığı 125–172] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, kaçırma: 1,27 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, %95 hata: 226,9 ms [güven aralığı 196–259] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, kaçırma: 3,48 % (belirsiz: doğru veri yöntemi henüz güvenilir değil) | Tek parti, %95 hata: 150,3 ms [güven aralığı 125–172] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, kaçırma: 1,27 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, %95 hata: 226,9 ms [güven aralığı 196–259] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, kaçırma: 3,48 % (belirsiz: doğru veri yöntemi henüz güvenilir değil) | ✗ |
| A4 | Tempo sıçraması | Hizalama hatası sınıfında 0 | Tempo sıçraması (hakeme göre hizalama hatası): 5 sıçrama | Tempo sıçraması (hakeme göre hizalama hatası): 5 sıçrama | ✗ |
| A5 | Tempo doğru verisi | ≥ 150 başlangıç/kayıt | 150'den az doğru başlangıcı olan kayıt: 2 kayıt | 150'den az doğru başlangıcı olan kayıt: 2 kayıt | ✗ |
| B | Uyum borcu (B1–B4) | UYUM açık madde yok; uyum_kontrol yeşil | — | ✓ B1–B4 kapandı (uyum_kontrol yeşil) | ✓ |
| C | Doğruluk ve güvenilirlik (§4 1–5) | OMR belleği 24 sayfada ≤ 300 MB artış; doğruluk farkı 0 | — | sürüyor: OMR belleği fp32 ile yeniden ölçülüyor (kuyruk #6–#11) | açık |
| K1 | Faktöriyel deney (Ek 1 §1) | 8 kombinasyon + hakem satırı; kısa birim ve neden kodları raporlu | — | ✓ 8 kombinasyon + hakem satırı (g7-a-faktoriyel.json); kısa birim yakalaması kuyrukta (#12) | ✓ |
| K2 | Test külliyatı (Ek 1 §2) | Dev/test ayrımı; test kümesi kilometre taşı başına bir kez | — | sürüyor: külliyat birleşti; tam üretim ve dev ölçümü kuyrukta (#13, #14) | açık |
| H | Hafıza sistemi | docs/hafiza/; DEVIR A.3 biçiminde; H7 testi geçti | — | ✓ docs/hafiza/ (8 belge, eski yollarda yönlendirme); DEVIR A.3 biçiminde; CLAUDE.md oturum protokolü; YASAKLI-YONTEMLER 20 kayıt; H7 testi geçti (SKILLS.md) | ✓ |
| — | Gerileme | tam_olcum.sh yeşil; hiçbir ölçüt gerilemedi | — | açık | açık |
| — | Sürüm | Hepsi ✓ ya da gerekçeli ENGEL ise v4.N: imzalı APK + web + Türkçe sürüm notu | — | açık | açık |

_Üretildi: `scripts/durum_tablosu.py`, ölçüm commit'i 999f3fc (2026-12-03)._
<!-- DOD-SON -->

## İş dağılımı

- Ana oturum: A1/A2 (faktöriyel deney, puanlama), ölçüm kuyruğu çalıştırıcısı, birleştirmeler, sürüm.
- Alt ajanlar (en fazla 3, worktree): E1 güvenli içe aktarma; E2 tek parti algılama; §4 doğruluk/OMR belleği.

## Aktif iş

- EK2 E1 (fuzz kuyrukta) ve E2 (alt ajanda); bitince önizleme `v4.1.0-deneme.N` ve 6 satırlık rapor.
- Kuyruk: OMR belleği fp32 (#6–#11), kısa birim yakalama (#12), külliyat üretimi ve dev ölçümü (#13, #14), E1 fuzz (#15).

## Ölçüm kuyruğu (GOREV-7 EK1 §5)

Ağır işler (tam ölçüm, faktöriyel deney, test kümesi, emülatör, performans) yalnız kuyruktan çalışır. Alt ajan ekler:
`python3 scripts/olcum_kuyrugu.py ekle --ad "..." --tur faktoriyel --komut "..." --dizin .`; ana oturum tek
çalıştırıcıyı açar: `python3 scripts/olcum_kuyrugu.py calistir`. `scripts/tam_olcum.sh` kuyruk dışından çağrılınca
kendini kuyruğa ekler. Aşağıdaki blok çalıştırıcı her iş başlayıp bittiğinde yenilenir; elle düzenleme.

<!-- KUYRUK-BAS -->
_`python3 scripts/olcum_kuyrugu.py durum --progress` ile güncellenir; son güncelleme 2026-12-03 12:04._

Bekleyen 6, çalışan 1.

- #1 G7 Ek1 faktöriyel deney (8 kombinasyon + hakem satırı) (faktoriyel, ekleyen nota-uyumu): başarısız, 19.2 dk; bütçe 40 dk; çıkış 1
- #2 alt3 APK boyutu (fp16, sıkıştırılmış) (diger, ekleyen agent-a6f6157872e5320a2): iptal
- #3 alt3 OMR bellek 24 sayfa (fp16 kodlayıcı) (performans, ekleyen agent-a6f6157872e5320a2): iptal
- #4 alt3 homr_modelleri.sh fp16 yeniden üretim (SHA) (diger, ekleyen agent-a6f6157872e5320a2): iptal
- #5 G7 Ek1 faktöriyel deney (yeniden; ayrı ölçüm kopyası) (faktoriyel, ekleyen nota-uyumu): bitti, 10.9 dk; bütçe 40 dk
- #6 alt3 OMR esitlik fp32 varsayilan ayar (8 eser, fark 0 olmali) (diger, ekleyen agent-a6f6157872e5320a2): bitti, 27.0 dk
- #7 alt3 OMR bellek 24 sayfa fp32 varsayilan (performans, ekleyen agent-a6f6157872e5320a2): bitti, 12.5 dk; süre ve bellek geçersiz
- #15 EK2 E1 fuzz 10000 (diger, ekleyen agent-a4b9c2aaf8aa4f1e0): bitti, 11.7 sn
- #16 EK2 E2 T1 bas haksız ceza ÖNCE (E2_ARKA=eski) (diger, ekleyen agent-a5061334ada5db185): bitti, 49.1 sn
- #17 EK2 E2 T1 bas haksız ceza SONRA (arkaPlanNotalari) (diger, ekleyen agent-a5061334ada5db185): bitti, 29.0 sn
- #12 G7 Ek1 kontur kısa birim yakalama (001 ve 000) (faktoriyel, ekleyen nota-uyumu): çalışıyor, 0.0 sn; bütçe 40 dk
- #13 EK1 §2 külliyat üretimi (tam) (diger, ekleyen nota-uyumu): bekliyor
- #14 EK1 §2 külliyat dev ölçümü (diger, ekleyen nota-uyumu): bekliyor
- #8 alt3 OMR bellek 2 sayfa fp32 ayar=genis (performans, ekleyen agent-a6f6157872e5320a2): bekliyor
- #9 alt3 OMR bellek 2 sayfa fp32 ayar=temel (performans, ekleyen agent-a6f6157872e5320a2): bekliyor
- #10 alt3 OMR bellek 2 sayfa fp32 ayar=t2 (performans, ekleyen agent-a6f6157872e5320a2): bekliyor
- #11 alt3 OMR bellek 2 sayfa fp32 varsayilan (performans, ekleyen agent-a6f6157872e5320a2): bekliyor

Biten işlerin süreleri (tür başına son koşu):

- faktoriyel: #5 G7 Ek1 faktöriyel deney (yeniden; ayrı ölçüm kopyası), 10.9 dk (bütçe 40 dk)
- diger: #17 EK2 E2 T1 bas haksız ceza SONRA (arkaPlanNotalari), 29.0 sn
- performans: #7 alt3 OMR bellek 24 sayfa fp32 varsayilan, 12.5 dk

Bütçe aşımları:

- yok
<!-- KUYRUK-SON -->

## Oturum başlangıcı (her yeni oturumda)

1. Skill'ler: `SessionStart` hook'u `scripts/skills_kur.sh`'i çalıştırır (`.claude/settings.json`). Hook çalışmadıysa elle çalıştır. Skill'ler `.claude/skills/` altındadır (git dışı); Skill aracında görünmüyorsa `SKILL.md`'yi Read ile okuyup uygula.
2. Gerçek test dosyaları: `testdata-ozel/` (git dışı, **asla commit edilmez**). Bulut oturumu yeniden başlarsa bu klasör boş olur; Ekrem'in yüklediği PDF'ler `/root/.claude/uploads/<oturum>/` altındadır, `testdata-ozel/<ad>.pdf` olarak kopyala (dosya adındaki `xxxxxxxx-` önekini at). Doğru notalar `testdata-ozel/dogru/*.txt` (kaybolursa `docs/GERCEK-TEST-SONUCLARI.md`'deki kapsamla yeniden yazılmalı).
2b. Gerçek ses kayıtları (Ek görev 3): `testdata-ozel/ses/` (git dışı). Oturum yeniden başlarsa `/root/.claude/uploads/31fa8276-c72a-5873-aaf7-767fae8e3ac6/` altındaki `*.wav, *.m4a, *.mp3` dosyalarını, adlarındaki `xxxxxxxx-` önekini atarak oraya kopyala. Orada da yoksa Ekrem'den yeniden yüklemesini iste. Doğrulama: `testdata-ozel/ses/manifest.json` SHA-256 (`python3 scripts/ses_envanteri.py` yeniden üretir; karşılaştırma için önce eskisini sakla).
3. Ölçüm: `python3 scripts/gercek_olcum.py --etiket "<ne değişti>" [--eser a,b]` → `docs/GERCEK-TEST-SONUCLARI.md`.
4. Yerel derleme: Android SDK `/opt/android-sdk` (yoksa `docs/hafiza/KARARLAR.md` K-003), `local.properties` içinde `sdk.dir`. Kotlin/JS için `-PyerelNode`.

## Açık sorunlar / ENGEL

- Görev 6'dan devreden ENGEL'ler (T1, T2, T7, T9) bu görevin A1–A5 maddeleridir (yukarıdaki tablo).
- GitHub Actions artifact'ları bu oturumdan indirilemiyor (ağ politikası); CI çıktıları günlükten okunuyor.

## EKREM'İN KARARI GEREKİYOR

- (şu an yok) T11 kararı verildi (02.12.2026): şarkı sözü okuma deneysel kalır, uygulamaya bağlanmaz; doğruluk ≥ %95 olursa yeniden değerlendirilir.

## EKREM'İN YAPMASI GEREKENLER

1. Pages: kod tarafında ayar gerekmiyor (son yayın başarılı). Sayfa yine açılmazsa: Settings → Pages → Build and deployment → Source: "GitHub Actions" seçili olmalı.
2. Gerçek cihaz testleri: `docs/CIHAZ-KONTROL.md` D1–D9 (20 dakikalık plan §G'de hazırlanacak).
3. ~~`main` dalını koru~~ Yapıldı (01.12.2026): "main koruması" kural seti etkin; silme ve zorla itme yasak, `uyum` ve `build` kontrolleri ve PR zorunlu (GitHub API ile doğrulandı).
4. **20 dakikalık cihaz testi:** `docs/CIHAZ-TESTI-20DK.md` (S25+, Tab S10+, iki cihazlı hoparlör, Mac Safari ve iOS Simülatörü). Doldurup bana gönder.
5. **Uzaktan gerçek cihaz (isteğe bağlı; yapmazsan iş durmaz):**
   - Firebase Test Lab: console.firebase.google.com → Google hesabınla gir → **Proje ekle** (ad: nota-uyumu, Analytics'i kapat) → soldan **Test Lab** → **İlk testini çalıştır** → **Robo** → sürüm sayfasındaki APK'yı yükle → cihaz olarak bir Samsung seç → **Başlat**. Ücretsiz Spark planı kredi kartı istemez; günlük sınırlı sayıda gerçek cihaz testi verir. Sonuç sayfasının bağlantısını bana gönder.
   - BrowserStack açık kaynak programı: browserstack.com/open-source → **Apply** → GitHub hesabınla başvur, depo adresini yaz (github.com/iwillcodesomething/nota-uyumu). Onaylanırsa gerçek iPhone'da web oynatıcıyı deneyebiliriz.
6. **Kızılcıklar için arka plansız tek parti kaydı (isteğe bağlı, DoD 3 için):** her partiden birinin kulaklıkla, yalnız kendi partisini söylediği kayıt (telefonla, sessiz oda). Gönderirsen DoD 3'ü onlarla ölçerim.

## Tamamlandı (kapanan görevler, özet)

Kapanan görevlerin tabloları git geçmişinde; özetler `docs/olcumler/gorev-ozetleri.json`'dan üretilir.

<!-- ESKI-BAS -->
- **Koro v1 (PR #4, #5; v2.2.38):** Koro Paketi, Eser Hazırla, düzeltme ekranı, KMP çekirdek, web oynatıcı.
- **Görev 2 + Ek görev 1–2 (PR #6; v2.3.100):** piyanolu partisyonlar (koro doğruluğu ≥ %97,7, piyano karışması 0), tempo haritası, perde bozulmadan yavaşlatma, tasarım, `.notauyumu` uzantısı, hoparlörle puanlama (K-017).
- **Ek görev 3 (PR #7; v2.3.124):** kayıt tanıma ve özeti, ayrı parti kayıtları, gerçek kayıtla ölçümler (`docs/GERCEK-TEST-SONUCLARI.md`).
- **Görev 3 + EK (PR #8; v2.4.211):** 12 DoD maddesinden 4'ü ✓ (form işaretleri, ölçü yolu, sınır gösterimi, hizalama güveni); kalanlar Görev 4–5'e devredildi. Son tablo: `git show 54cde5d:PROGRESS.md` (Görev 3 ölçüm tablosu).
- **Görev 4 (PR #9; v2.5.222):** ±25 cent, birim düzeyinde merkez perde, Eşliksiz söyle (K-024), kayıttaki tempo %100, web KVKK onayı. Bisiklet haksız ceza %0; Kızılcıklar ENGEL (arka plan). Son tablo: `git show 54cde5d:PROGRESS.md`.
- **Görev 5 (PR #10; v2.6.246):** 16 maddeden 11'i ✓ (T3–T6, T8, T10, T12–T16), 5 ENGEL: T1 (haksız ceza Soprano %27,6 → %7,5, Bas %23,4 → %9,4), T2 (%98,8), T7 (93 → 20 sıçrama), T9 (kısmen), T11 (%88,1). Geçmiş temizlendi (T16). Son tablo: `git show 54cde5d:PROGRESS.md`.
- **Görev 6 (PR #11; v3.0.259):** D1–D6 ✓ (korist modu, parti hatırlama, 2 dokunuşta ilk ses, güncelleme, dayanıklılık, performans); 4 ENGEL: T1 (Bas %7,8), T2 (%98,8), T7 (5 hizalama sıçraması), T9 (tutti %95 226,9 ms). Son tablo: `git show 67d861e:PROGRESS.md`.
<!-- ESKI-SON -->
