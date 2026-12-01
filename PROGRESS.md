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
| 1 | Form işaretleri | ≥ %95; okunamayan düzenleyiciyle düzeltilebilir | form_isaret: 97,8 %; form_fazla: 0 işaret | form_isaret: 97,8 %; form_fazla: 0 işaret | ✓ |
| 2 | Ölçü yolu örtüşmesi | ≥ %98 | yol_ortusme_en_dusuk: 98,5 % (belirsiz: 7/10 kayıtta doğru yol var) | yol_ortusme_en_dusuk: 98,5 % | ✓ |
| 3 | Doğru söylenmiş kayıt (doğrulanmış notalar) | ≥ 95 puan | puan:Bisiklet_Bass_yeni.wav: 99,5 puan; puan:Jentends_le_moulin_soprano-tenor.m4a: —; puan:K_z_lc_k_-_Alto.m4a: 89,8 puan; puan:K_z_lc_k_-_Soprano.m4a: 59,9 puan; puan:K_z_lc_klar_Bass_F_rat.mp3: 66,7 puan | puan:Bisiklet_Bass_yeni.wav: 99,5 puan; puan:Jentends_le_moulin_soprano-tenor.m4a: 85,1 puan; puan:K_z_lc_k_-_Alto.m4a: 89,8 puan; puan:K_z_lc_k_-_Soprano.m4a: 60,8 puan; puan:K_z_lc_klar_Bass_F_rat.mp3: 66,7 puan | ✗ |
| 4 | Hata yakalama (≥ 80 c, yanlış nota, oktav) | ≥ %99 | hata_yakalama: 98,4 % | hata_yakalama: 96,8 % | ✗ |
| 4a | Sınır (35–80 c) sarı/kırmızı | ≥ %90 | sinir_gosterim: 92,5 % | sinir_gosterim: 91,2 % | ✓ |
| 5 | Tempo (≥ 150 başlangıç/kayıt) | medyan ≤ 60 ms, %95 ≤ 150 ms, kaçırma ≤ %2 | tempo_tek_medyan: 318,4 ms (belirsiz: doğru veri yöntemi henüz güvenilir değil); tempo_tek_p95: 942,6 ms (belirsiz: doğru veri yöntemi henüz güvenilir değil); tempo_tek_kacirma: 51,58 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); tempo_tutti_medyan: 249,5 ms (belirsiz: doğru veri yöntemi henüz güvenilir değil); tempo_tutti_p95: 937,7 ms (belirsiz: doğru veri yöntemi henüz güvenilir değil); tempo_tutti_kacirma: 46,58 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); tempo_az_dogru_veri: 6 kayıt | tempo_tek_medyan: 31,6 ms (belirsiz: doğru veri yöntemi henüz güvenilir değil); tempo_tek_p95: 197,9 ms (belirsiz: doğru veri yöntemi henüz güvenilir değil); tempo_tek_kacirma: 3,54 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); tempo_tutti_medyan: 9,6 ms (belirsiz: doğru veri yöntemi henüz güvenilir değil); tempo_tutti_p95: 314,6 ms (belirsiz: doğru veri yöntemi henüz güvenilir değil); tempo_tutti_kacirma: 5,42 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); tempo_az_dogru_veri: 9 kayıt | ✗ doğru veri yöntemi henüz güvenilir değil (PROGRESS Aktif iş) |
| 6 | J'entends | oktav katlamalı parti, fazlalık açıklanır, sıçrama 0 | jentends_tempo_sicrama: —; jentends_oktav_ikizi: — | jentends_tempo_sicrama: 14 sıçrama; jentends_oktav_ikizi: 0 kayıt (soprano-tenor kaydında bir oktav aşağıda ses bulunamadı (PROGRESS Aktif iş)) | ✗ notada olmayan ses açıklandı (OMR hatası; kalan hizalama ±0,2 sn); oktav ikizi ve sıçrama 0 tutmadı (PROGRESS Aktif iş) |
| 7 | Hoparlör (gerçek kayıt) | haksız ≤ %1, kaçırma ≤ %1, fark ≤ 5, kapsama ≥ %90 | hoparlor_haksiz_en_kotu: 100 %; hoparlor_kacirma_en_kotu: 4,8 %; hoparlor_kapsama_en_dusuk: 37,4 %; hoparlor_puan_farki_en_kotu: 44,3 puan | hoparlor_haksiz_en_kotu: 100 %; hoparlor_kacirma_en_kotu: 4,8 %; hoparlor_kapsama_en_dusuk: 37,4 %; hoparlor_puan_farki_en_kotu: 44,3 puan | ✗ gerçek kayıtla deney EK §4.2'ye kadar geçersiz (B6) |
| 8 | Hizalama güveni | yanlış hizalının ≤ %1'i güvenilir | — | ölçülmedi (EK §2.1 sırada) | ✗ |
| 9 | Web oynatıcı | canlı + duman testi | — | yayın günlüğü başarılı (8fafe3e); CI duman testi eklendi, main'de çalışacak | ✗ |
| 10 | Gerileme | tam_olcum.sh yeşil, tablo otomatik | — | tam_olcum.sh hazır | ✗ |
| 11 | Belgeler | PUANLAMA, CIHAZ-TESTI-20DK, sürüm notları, E3 | — | PUANLAMA.md yazıldı; CIHAZ-TESTI-20DK, sürüm notları, E3 raporu sırada | ✗ |

_Üretildi: `scripts/durum_tablosu.py`, ölçüm commit'i b7fb15f (2026-12-01)._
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
- Tempo doğru verisi: kök neden (bağlı notanın girişi aynı perdeli sonraki notaya atanıyordu) giderildi (02a7faa). Ortanca tek parti 42,8 ms, tutti 55 ms; %95 tek parti 528,5 ms, tutti 749,5 ms; kaçırma %11,59 / %21,28. Kuyruk incelenecek; yöntem bitene kadar tempo "belirsiz" (son.json). <!-- olcum-disi: 14b07cb ölçümü (önceki doğru cevap yöntemi); güncel değerler aşağıda -->

**EK §2.2–2.4, J'entends (dal `jentends`; OMR önbelleği `SKOR_DIZIN=skor-g3j`, ölçü uzunluğu düzeltmesinden sonra yeniden okundu):**
- Doğru ölçü yolu 3 J'entends kaydı için yazıldı (`testdata-ozel/dogru/yol/`): notada tekrar/D.S. yok, düz 1–97. DoD 2 artık 10 kayıtta ölçülüyor (en düşük %98,5, Kızılcık).
- §2.2 kök neden: ×1,5–1,8 "sıçramalar" OMR hatasıydı (2/4 eserde 37 ölçü 2,5–5,5 çeyrek okunmuş: tam sus 4 çeyrek sayılıyor, piyanoda 16'lık→8'lik). `OmrScoreBuilder` düzeltildi (OMR koro doğruluğu gerilemedi: Brahms 97,7 → 98,7, Viva 98,0 → 99,1, öbürleri aynı). Yol örtüşmesi Alto-Bas 67,1 → 100, soprano-tenor 82,7 → 100, tutti 97,9 → 99,0. Ardından hizalamaya ölçü düzeyinde eğim kısıtı (0,5–2,0) ve tempo düzgünlüğü cezası eklendi (`ScoreAligner.duzgunSinirlar`); yalnız DTW'nin ×1,4'ten fazla sıçradığı yerlerin çevresinde uygulanır (bütün sınırlara uygulanınca Bisiklet'in kayıtla uyumu geriliyordu). Ardışık ölçüler arası > ×1,4 sıçrama (`KayitAnalizi.tempoSicramalari`, özet uyarı verir): Alto-Bas 18 → 3, soprano-tenor 30 → 7, tutti 17 → 4. **0 olmadı (ENGEL):** kalanlar kaydın başındaki/sonundaki notada olmayan bölümün (giriş, kuyruk) formu bilinmeyen eserde serbest sıçramayla rastgele ölçülere bağlanmasından (S-T yolu "7–17, 9–56, …, 55–57", tutti "…, 59–60") ve nota başlangıcı inceltmesinden (refineOnsets; ör. Alto-Bas 30→31) geliyor. Bisiklet: yol örtüşmesi, kayıtla uyum ve puan değişmedi. Notadaki rit./accel./fermata metinleri henüz okunmuyor (Score modelinde alan yok); gevşeme son 2 ölçüde, bölüm başında ve ölçü süresi değişen yerde.
- §2.3: oktavı koruyan parti tespiti (`KayitAnalizi.oktavIkizleri`, Basic Pitch ±12 etkinliği; harmonik sızıntısı ve başka partinin oktav katlaması ayıklanır), özet "Bu kayıtta Soprano ve Tenor birlikte (oktav aralıklı) söylüyor." (sentetik testte doğru). **Gerçek soprano-tenor kaydında bir oktav aşağıda ses yok:** soprano partisinin −12 uyumu 0,02 (yazılı oktav 0,76), ham spektrumda f0/2, 3f0/2 enerjisi tek sesli kontrol kayıtlarıyla aynı (≈0). Kayıtta iki grup aynı oktavda (unison) ya da yalnız bir grup söylüyor. Eşik gevşetilmedi (gerçek ikiz olmayan adayların en yüksek uyumu 0,21).
- §2.4 notada olmayan ses: %13,7 / 17,4 / 20,3 → %7,7 / 9,6 / 9,6 (Alto-Bas / soprano-tenor / tutti). Kök neden aynı OMR hatası (piyano notaları yanlış zamandaydı: OMR_HATASI). Kalanın dökümü (`KayitAnalizi.aciklanmayanDokum`, `testdata-ozel/hakem/<kayıt>-fazla.json`): tutti+piyano HIZALAMA_HATASI (aynı ses ±0,2 sn içinde notada: başlangıç/bitiş, piyano tınlaması) %7,2, BELIRSIZ %1,8, HESAPLAMA (3./5. harmonik) %0,6; DUZENLEME_FARKI yok. Soprano-tenor'da %1,8 "düzenleme farkı" görünen ölçüler yanlış bağlanan giriş/kuyruk bölümleri, yani hizalama. Farklı düzenleme bulunmadığı için bölüm güveni düşürülmedi.
- Tempo kuyruğu (§1.2): büyük hatalı (> 300 ms) notalarda notanın perdesi hangi anda baskın diye bakıldı: tek partili kayıtlarda 71 notanın 38'inde yalnız uygulamanın zamanında, 4'ünde yalnız doğru cevapta. Kuyruğun çoğu **doğru cevap yönteminin** hatasıydı. İki düzeltme: (1) aynı perdeli komşu nota bütün duyulan partilerde (ve bir oktav pesteki notalarda) aranır; (2) aday, girişinden sonra notanın perdesi komşu perdelerden baskın değilse kabul edilmez. Sonuç: tek parti medyan 42,8 → 31,6 ms, %95 528,5 → 197,9 ms, kaçırma %11,6 → 3,5; tutti medyan 55 → 9,6, %95 749,5 → 314,6, kaçırma %21,3 → 5,4. Bedeli: doğru cevaplı nota ~1750 → 1192 (150'nin altında kalan kayıt 6 → 9) ve yalnız perdesi baskın notalar ölçülüyor (seçim yanlılığı olabilir). Kalan büyük hataların yaklaşık yarısında perde yalnız doğru cevapta baskın: bunlar uygulamanın gerçek zamanlama hatası. Tempo hâlâ "belirsiz".
- Puanlama kümesine soprano-tenor kaydı girdi (artık tek parti, notada olmayan ses < %12): 85,1 puan, PDF ile doğrulanmadı. Toplu hata yakalama bu yüzden 98,4 → 96,8 görünüyor; önceki 4 kayıtla: hata %98,8, oktav %99,4 (birlikte %98,9), sınır %92,4. Kızılcık puan: Alto 89,8, Soprano 59,9 → 60,8, Bas 66,7. Hoparlör bu dalda yeniden ölçülmedi.

## Sıradaki adımlar (EK §8)

1. §1 ölçüm altyapısı → "G3-EK başlangıç" ölçümü.
2. §3 Kızılcıklar + §2.1 güven puanı.
3. §2.2–2.4 tempo akla yatkınlığı, J'entends.
4. §4 puanlama (Karar #3, oktav varsayılanı hata) ve hoparlör.
5. §6 cihaz planı (S25+, Tab S10+, Mac Safari + iOS Simülatörü), belgeler, PR → main → APK + web → son rapor.

## Açık sorunlar / ENGEL

- **Görev 2 DoD 3 (parti eşleme %100) kapandı (UYUM #184):** kalan dört ölçünün hepsi tek notalı perde okuma hatasıydı (Bisiklet 7, 31; Brahms 20), parti karışması değildi. Ölçüt, hiçbir partiyle tutmayan ölçüde okunan notanın en yakın partisine bakacak biçimde düzeltildi; Bisiklet ve Brahms %100. Perde hataları koro doğruluğunda sayılmaya devam ediyor (%98,9, %97,7).
- **Telif (UYUM #4–5):** `fotograf.jpg` (gerçek bir piyano notasının telefon fotoğrafı) kaynağı belgelenmediği için depodan çıkarıldı (2a1ec16); git geçmişinde durur (main'e zorla itme yasak olduğu için geçmiş yeniden yazılmaz). Fotoğraf testi yalnız yerelde çalışır. Yerine bu projenin kendi bestesinden (Isınma Korali) çekilmiş bir fotoğraf benzetimi eklenecek.

- GitHub Actions artifact'ları bu oturumdan indirilemiyor (ağ politikası); CI çıktıları günlükten okunuyor.
- Açık koro veri setleri (zenodo) indirilemiyor (403).

## EKREM'İN KARARI GEREKİYOR

1. **Gerçek dosyalarla CI (isteğe bağlı):** private repo + `OZEL_TEST_TOKEN` secret'ı; eklenmezse gerçek ölçüm yerelde.

## EKREM'İN YAPMASI GEREKENLER

1. Pages: kod tarafında ayar gerekmiyor (son yayın başarılı). Sayfa yine açılmazsa: Settings → Pages → Build and deployment → Source: "GitHub Actions" seçili olmalı.
2. Gerçek cihaz testleri: `docs/CIHAZ-KONTROL.md` D1–D9 (20 dakikalık plan §G'de hazırlanacak).
3. ~~`main` dalını koru~~ Yapıldı (01.12.2026): "main koruması" kural seti etkin; silme ve zorla itme yasak, `uyum` ve `build` kontrolleri ve PR zorunlu (GitHub API ile doğrulandı).
