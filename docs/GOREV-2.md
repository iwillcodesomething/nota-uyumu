# GÖREV 2: Nota Uyumu'yu profesyonel kullanıma hazır hale getir

> Önceki görev `docs/GOREV.md`'de. Oradaki kurallar (0 TL, sunucu yok, KVKK, AGPL, `PROGRESS.md`, hatırlatıcı, skill'ler, humanizer, `main`'e force-push yok) **aynen geçerli**. Bu görev onların üzerine eklenir. Çakışma olursa bu belge geçerlidir.
>
> Bu görevi `docs/GOREV-2.md` olarak repoya ekle. `PROGRESS.md`'yi bu görevin Definition of Done'ına göre yeniden başlat; eski içeriği "Koro v1 (tamamlandı)" başlığı altında özetle.

---

## 0. Durum: Ekrem'in geri bildirimi

v1 (sürüm v2.2.38 ve sonrası) Ekrem'in gerçek telefonunda denendi. Özeti:

- **Yalnızca koro partileri olan eserlerde** (SATB, SSATB, SSA) nota okuma iyi çalışıyor.
- **Piyano eşliği olan eserlerde** okuma bozuluyor: partiler karışıyor. En kötü sonuç ekteki **"J'entends"** PDF'inde.
- **Çalışma sesinin orijinal temposunda söyleyebilmek** kritik. Bugün uygulama, şefin kaydının gerçek temposunu (yavaşlamalar, fermatalar, tempo değişimleri dahil) yeterince iyi algılamıyor ve izlemiyor.
- Ekrem'in hedefi: "Uygulama ÇOK ÇOK daha iyi olmalı ve **profesyonel kullanıma hazır** olmalı."

---

## 0.5 Skill'ler: bu sefer gerçekten kur ve kullan (zorunlu, ilk iş)

Önceki oturumda (`docs/SKILLS.md`) **hiçbir skill kurulmadı.** Gerekçe şuydu: "`/plugin install` komutunu ajan çalıştıramıyor; ilkeler elle uygulandı." Sonuç: Ekrem uygulamayı açtığında **hâlâ yapay zekâ yapmış gibi duruyor.** Bu kabul edilemez.

`/plugin` komutuna gerek yok. Skill'ler, içinde `SKILL.md` olan klasörlerdir ve **proje skill'i** olarak `.claude/skills/<ad>/` altına konunca Claude Code tarafından okunur. Herkese açık GitHub repoları bu ortamda `git clone` ile indirilebiliyor.

**Kurulum:**
1. `scripts/skills_kur.sh` yaz. Bu betik aşağıdaki repoları **belirli bir commit'e sabitleyerek** (`--depth 1` + commit SHA'sı betikte yazılı) geçici bir klasöre klonlasın ve yalnızca skill klasörlerini `.claude/skills/` altına kopyalasın. Hook, betik veya `SessionStart` kancası kopyalanmaz; yalnızca `SKILL.md` ve onun referans dosyaları.
2. `.claude/skills/` klasörünü `.gitignore`'a ekle. Üçüncü taraf skill'ler, lisansları yeniden dağıtıma izin verse bile repoya kopyalanmasın; betik her oturumda yeniden kursun.
3. `.claude/settings.json` içine, oturum başında `scripts/skills_kur.sh`'i çalıştıran bir `SessionStart` hook'u ekle. Betik, skill'ler zaten kuruluysa hızlıca çıkmalı.
4. Betiği **şimdi** çalıştır. Yeni eklenen skill'ler bu oturumda Skill aracında görünmüyorsa, her birinin `SKILL.md`'sini ve referans dosyalarını **Read ile oku ve talimatlarını adım adım uygula.** "İlkelerini elle uyguladım" demek yeterli değil. Skill'in kendi kontrol listesini ve iş akışını gerçekten çalıştır.
5. Kurmadan önce her `SKILL.md`'yi ve klasördeki dosyaları oku. Zararlı veya alakasız talimat varsa o skill'i ekleme ve nedenini yaz.

**Kurulacak skill'ler (en az bunlar):**

| Skill | Kaynak | Ne için |
|---|---|---|
| humanizer | https://github.com/blader/humanizer | Tüm arayüz metinleri, kılavuzlar, sürüm notları |
| frontend-design | https://github.com/anthropics/skills (`skills/frontend-design`) | Web oynatıcı ve genel görsel dil |
| webapp-testing | https://github.com/anthropics/skills (`skills/webapp-testing`) | Playwright ile ekran görüntüsü ve test |
| superpowers çekirdek skill'leri | https://github.com/obra/superpowers (`skills/` altındaki brainstorming, writing-plans, executing-plans, test-driven-development, systematic-debugging, verification-before-completion, dispatching-parallel-agents) | İş akışı; hook'lar hariç |
| Kotlin / Compose | https://github.com/Kotlin/kotlin-agent-skills, https://github.com/chrisbanes/skills | Android arayüzü ve KMP kodu |
| Android | https://github.com/rcosteira79/android-skills veya https://github.com/dpconde/claude-android-skill (okuyup daha iyi olanı seç) | Compose ekranları |
| UX / erişilebilirlik / PWA denetimi | https://skills.sh/kensaurus/skills (audit-ux, audit-accessibility, enhance-pwa, uiux-enhancement) | Denetim |
| sounds-on-the-web | https://github.com/raphaelsalaja/skill | Ses arayüzü denetimi |

**Kanıt zorunlu.** `docs/SKILLS.md`'yi baştan yaz. Her skill için şunları göster:
- kurulu mu (commit SHA'sı),
- hangi ekranda veya dosyada kullanıldı,
- **somut kanıt:** humanizer öncesi/sonrası metin örnekleri, frontend-design kararları, denetim skill'lerinin bulduğu sorunlar ve yapılan düzeltmeler.

Bir skill gerçekten kurulamadıysa hatanın tam metnini yaz. Bu durumda Ekrem'e `PROGRESS.md`'de, skill'i claude.ai'de eklenti olarak nasıl ekleyeceğini adım adım anlat.

---

## 0.6 İş paketi D: "yapay zekâ yapmış gibi" görünümü bitir

**Hedef:** Uygulama, bir koro için özenle tasarlanmış bir ürün gibi görünsün ve konuşsun.

1. **Mevcut durumu belgele.** Android (emülatör) ve web (Playwright, telefon boyutunda) için **her ekranın ekran görüntüsünü** al, kendin görsel olarak incele. Yapay zekâ izlerini listele, örneğin:
   - jenerik kart ızgaraları, her şeyin ortalanmış olması
   - mor-mavi gradyanlar, gereksiz emoji ve ikonlar
   - her başlıkta aynı kalıp, "✨ Harika!" tarzı coşkulu ya da boş metinler
   - tutarsız boşluklar, sistem fontunun özensiz kullanımı
   - tüm butonların aynı ağırlıkta olması, net bir hiyerarşinin olmaması

   Listeyi `docs/TASARIM.md`'ye yaz.
2. **Görsel kimlik (frontend-design skill'iyle).** Koro ve nota dünyasından beslenen, sade ve profesyonel bir yön belirle: tipografi (nota ve söz için okunaklı bir yazı ailesi; Türkçe karakter desteği şart), sınırlı bir renk paleti, ikon dili, boşluk ölçeği, hareket ilkeleri. Bunları Android teması ve web CSS değişkenleri olarak **tek kaynaktan** uygula. Karanlık ve aydınlık tema; prova salonunda okunaklı kontrast.
3. **Metinler (humanizer skill'iyle).** humanizer'ın kalıp listesini Türkçeye uyarlayıp `docs/TASARIM.md`'ye ekle. Uygulamadaki **her** metni, Android `strings.xml`'i ve web metinlerini bu listeyle tek tek düzelt. Ses tonu: bir koro şefinin koriste konuşması gibi; kısa, net, sıcak ama abartısız. Öncesi/sonrası tablosu ekle.
4. **Tekrar denetle.** Değişikliklerden sonra ekran görüntülerini yeniden al, audit-ux ve audit-accessibility skill'leriyle denetle. Hiçbir yapay zekâ izi kalmayana kadar tekrarla. Son ekran görüntüleri repoya girebilir (telifli nota içermemeli; örnek eser "Isınma Korali" kullan).

---

## 1. Test dosyaları: zorunlu ve en önemli kısım

Ekrem bu oturuma **gerçek koro PDF'leri ve çalışma sesleri** ekledi (en az "J'entends"). İlk iş:

1. **Dosyaları bul.** Oturuma yüklenen dosyaları tara. Bulamazsan `PROGRESS.md`'de "EKREM'İN KARARI GEREKİYOR" başlığı altında dosyaları nasıl vereceğini sor. Bu arada sentetik testlerle ilerle.
2. **Telif kuralı (kesin):** Repo herkese açık. Bu dosyalar ve bunlardan üretilen görüntüler, MusicXML ve sesler **hiçbir zaman commit edilmez.**
   - Dosyaları `testdata-ozel/` klasörüne koy ve klasörü `.gitignore`'a ekle.
   - Repoya yalnızca **sayısal sonuçlar** (yüzdeler, süreler) ve dosya adları girer.
   - Dosyalardan birini repoda commit edilmiş bulursan dokunma ve git geçmişini değiştirme. Durumu `PROGRESS.md`'de Ekrem'e bildir.
3. **Doğru cevap (ground truth) oluştur.** Her test eseri için doğru notayı hazırla:
   - Ekrem MusicXML vermişse onu kullan.
   - Vermemişse en az 2 sayfa / 16 ölçü için doğru notayı **sen** hazırla. PDF sayfasını görsel olarak incele, ölçü ölçü yaz, Verovio ile çizip orijinalle görsel olarak karşılaştırarak doğrula.
   - Belirsiz bir yer varsa işaretle ve ölçüme katma.
4. **Ölçüm düzeneği.** `scripts/` altına yerel bir betik ekle: `testdata-ozel/` içindeki her eser için OMR, hizalama ve tempo ölçümlerini çalıştırıp `docs/GERCEK-TEST-SONUCLARI.md`'ye tablo yazsın. Her iyileştirmeden **önce ve sonra** çalıştır, iki sonucu da tabloya koy.
5. **CI'da gerçek dosyalar (isteğe bağlı):** Bunu yalnızca Ekrem ayrı bir **private** repo ve bir okuma token'ı (GitHub secret) verirse yap. Aksi halde gerçek dosyalarla ölçüm yerelde yapılır, CI sentetik testlerle devam eder. Bu kararı Ekrem'e bırak.

---

## 2. İş paketi A: piyano eşlikli partisyonlarda nota okuma

**Hedef:** Koro + piyano partisyonlarında koro partileri doğru okunsun. Piyano hiçbir zaman bir ses partisiyle karışmasın ve ayrı bir "eşlik" partisi olarak okunsun.

**Sorunun kökü olabilecek noktalar (kendin doğrula):**
- **Sistem yapısı:** Koro porteleri köşeli parantezle (bracket), piyano iki portesi küme paranteziyle (brace) gruplanır. Brace/bracket algılama ve porte gruplarının sistem içindeki konumu kullanılmalı.
- **Değişken porte sayısı:** Piyano girişi, ara bölümler ve "boş porteleri gizle" (French score) yüzünden sistemlerdeki porte sayısı değişir. Partiler sistemden sisteme **yanlış eşleniyor** olabilir.
- **Ayırt edici ipuçları:** Koro portelerinin altında söz vardır, piyanonun altında yoktur. Piyano porteleri akor yoğunluğu, ses aralığı ve çok sesli yazımla ayrılır. Sistem başındaki parti adları (S, A, T, B, Piano, Pf.) okunabiliyorsa kullanılmalı.
- **Piyano portesinin içeriği:** homr gibi tek porte modelleri yoğun akorlarda zorlanır. Piyano portesi kötü okunsa bile koro partilerini **bozmamalı.**

**Yapılacaklar:**
1. "J'entends" ve diğer piyanolu eserlerde hataları **sınıflandır**: parti eşleme hatası mı, porte bulma hatası mı, nota tanıma hatası mı, anahtar/oktav hatası mı? Sonucu `docs/OMR-ARASTIRMA.md`'ye ekle.
2. Sistem ve porte rolü tespitini iyileştir: brace/bracket, söz şeridi, ses aralığı ve yoğunluk, parti adları ve önceki sistemlerle tutarlılık. Her portenin rolü için olasılık hesaplayan bir sınıflandırıcı kur ve eşlemeyi tüm eser boyunca tutarlı yap (örneğin Viterbi tarzı).
3. **Çalışma sesiyle doğrulama:** Kayıtla uyumsuz portelerin rolünü (koro mu piyano mu) yeniden değerlendir. Mevcut `ScoreAligner.agreement` / `noteHints` buna temel olabilir.
4. **homr 617'yi yeniden değerlendir.** Önceki ölçümde 566 daha iyiydi, ama 617'nin sistem bulma iyileştirmeleri piyanolu sayfalarda fark yaratabilir. Gerçek dosyalarla ölç; gerekirse iki modeli birlikte kullan. Audiveris'i de (bilgisayarda, gerçek dosyalarla) karşılaştırmaya kat.
5. **Düzeltme ekranı:** Kullanıcı bir portenin rolünü tek dokunuşla değiştirebilsin ("bu porte piyano", "bu Alto 2"). Parti eşlemesi sistem sistem görsel olarak kontrol edilebilsin.
6. **Eşlik çalma:** Piyano partisi okunduysa, çalışırken isteğe bağlı eşlik olarak çalınabilsin. Puanlamaya ve ses partisi seçimine **girmesin.**

---

## 3. İş paketi B: tempo, orijinal tempoda söyleme ve tempo algılama

**Hedef:** Korist, şefin çalışma sesindeki **gerçek zamanlamayla** (rubato, ritardando, fermata, tempo değişimleri dahil) söyleyebilsin. Uygulamanın ürettiği ses, nota şeridi ve puanlama bu zamanlamayı birebir izlesin. İstenirse her şey **perde bozulmadan** yavaşlatılabilsin.

**Yapılacaklar:**
1. **Tempo algılamayı ölç.** Gerçek dosyalarda bugünkü hizalamanın (`ScoreAligner.align` / `retime`) zamanlama hatasını ölç: nota başlangıçlarında ms cinsinden medyan ve %95 hata. Ground truth için birkaç bölümde nota başlangıçlarını kayıttan elle işaretle (spektrogramı görsel olarak inceleyerek).
2. **Tempo haritası:** Kayıttan nota ve ölçü düzeyinde bir tempo haritası çıkar.
   - Onset ve vuruş takibi + DTW hizalamayı birleştir.
   - Fermata ve uzun duraklamalarda hizalamanın kaymamasını sağla.
   - Tekrarlar ve dolaplar (volta) varsa doğru yolu bul (repoda tekrar desteği başlangıcı var).
   - Haritayı Koro Paketi'ne kaydet (paket biçimini geriye uyumlu genişlet ve `docs/PAKET-BICIMI.md`'yi güncelle).
3. **Nota üzerindeki tempo işaretleri:** "♩ = 72", "Andante", "rit.", "a tempo", fermata gibi işaretleri okumayı araştır ve mümkünse ekle (OCR veya homr çıktısı). Kayıt yoksa bunlar kullanılsın. İkisi de yoksa **tap tempo** (dokunarak tempo verme) sun.
4. **"Orijinal tempo" modu:** Eser kayıtla hazırlandıysa varsayılan mod bu olsun. Sentezlenen partiler, kayan nota şeridi, metronom ve puanlama tempo haritasını izlesin.
5. **Perde bozulmadan yavaşlatma (%50–100), hem gerçek kayıt hem sentez için:**
   - **Android:** `AudioTrack`/`PlaybackParams` veya Sonic / SoundTouch benzeri bir zaman esnetme kitaplığı (lisansı AGPL ile uyumlu olmalı).
   - **Web:** `preservesPitch` + `playbackRate`, SoundTouchJS veya rubberband-wasm; iOS Safari'de doğrula.
   - Tempo haritası yavaşlatmayla birlikte ölçeklensin.
6. **Puanlama:** Rubato yüzünden gelen küçük zamanlama farkları perde hatası sayılmasın. Mevcut akort kayması affı ve kısa sessizlik toleransıyla birlikte çalışsın.

---

## 4. İş paketi C: profesyonel kullanıma hazırlık

1. **Kalıcı model kaynağı.** homr 566 modelleri şu an v2.2.15 APK'sının içinden alınıyor; o sürüm silinirse derleme bozulur.
   - İki `.onnx` dosyasını (ve kullanılacaksa 617'yi) `homr-modelleri-566` gibi ayrı ve kalıcı bir GitHub sürümüne yükle.
   - `scripts/homr_modelleri.sh`'i bu kaynağa geçir. SHA-256 doğrulaması kalsın.
   - Lisans bildirimini güncelle.
2. **Dayanıklılık:**
   - 20+ sayfalık PDF'ler, 10+ dakikalık kayıtlar ve düşük bellekli telefonlar.
   - Uzun işlemlerde ilerleme göstergesi, kalan süre ve **iptal**.
   - Uygulama arka plana alınıp geri gelince kaldığı yerden devam.
   - Hiçbir durumda veri kaybı yok: düzeltmeler otomatik kaydedilsin, skorlar korunsun.
3. **Performans:** S25+'ta sayfa başına OMR süresini ve çalışma sırasında arayüz akıcılığını ölç ve iyileştir. Mikrofon-ekran gecikmesi için otomatik **gecikme ölçümü** (hoparlör-mikrofon tıklama testi) ekle.
4. **Hata görünürlüğü:** Çökme ve hata durumunda kullanıcıya anlaşılır bir Türkçe mesaj göster. "Hata raporunu paylaş" seçeneği, sunucusuz olarak bir metin dosyası üretip WhatsApp veya e-postayla gönderilebilsin.
5. **Arayüz kalitesi:**
   - frontend-design, sounds-on-the-web, accessibility ve UX denetim skill'leriyle Android ve web arayüzünü gözden geçir.
   - Tutarlılık, boş durumlar, yükleme durumları, erişilebilirlik (TalkBack/VoiceOver etiketleri, kontrast, büyük yazı).
   - Tüm metinleri humanizer ilkeleriyle son kez oku.
6. **Otomatik cihaz testleri:** `cihaz-testi.yml` ile emülatörde uçtan uca senaryolar (paket aç, dinle, sahte mikrofonla söyle, sonuç). Web tarafında Playwright'a WebKit (Safari motoru) projesi ekle.
7. **Sürüm kalitesi:** Her sürümde Türkçe sürüm notları. Uygulama içinde "Yenilikler" ekranı ve sürüm numarası.

---

## 5. Definition of Done (sayısal hedefler)

Hepsi sağlanınca dur. Ölçülemeyen bir hedef varsa nedenini ve en iyi ulaşılan değeri raporla.

| # | Ölçüt | Hedef |
|---|---|---|
| 1 | Gerçek test dosyalarında koro partisi nota doğruluğu (LCS benzerliği, otomatik, elle düzeltmeden önce) | Yalnız koro eserlerinde **≥ %97**; piyanolu eserlerde **≥ %92**. "J'entends" için önce/sonra değerleri ayrıca raporlanır. |
| 2 | Piyano portesinin ses partisi sanılması | **0** (tüm test dosyalarında) |
| 3 | Parti eşleme (sistemden sisteme doğru parti) | **%100** |
| 4 | Tempo haritası, nota başlangıç hatası (gerçek kayıtlar) | medyan **≤ 60 ms**, %95 **≤ 150 ms**; fermata sonrası kayma yok |
| 5 | Orijinal tempo modu ve perde bozulmadan %50–100 yavaşlatma | Android ve web'de çalışıyor; testli |
| 6 | Model kaynağı | Kalıcı ayrı sürümde; CI ondan alıyor |
| 7 | Testler | core JVM + JS, Playwright (Chromium + WebKit), emülatör uçtan uca; CI yeşil |
| 8 | Yayın | İmzalı APK sürümü + canlı web oynatıcı + Türkçe sürüm notları |
| 9a | Skill'ler | `scripts/skills_kur.sh` + SessionStart hook çalışıyor; tablodaki skill'ler kurulu; `docs/SKILLS.md`'de her biri için somut kullanım kanıtı var |
| 9b | Tasarım ve metin | `docs/TASARIM.md`'deki yapay zekâ izlerinin hepsi giderildi; tüm ekranların öncesi/sonrası görüntüleri ve metin tablosu var |
| 9 | Belgeler | `docs/GERCEK-TEST-SONUCLARI.md`, güncel `EKREM-KILAVUZU.md`, `KORISTLER-ICIN.md`, `CIHAZ-KONTROL.md` (piyanolu eser ve orijinal tempo senaryolarıyla) |

---

## 6. Çalışma sırası

0. Skill'leri kur (0.5) ve kurulduklarını doğrula. Bu adım atlanamaz.
1. Test dosyalarını bul, `testdata-ozel/` ve `.gitignore`'u ayarla, ground truth'u hazırla, ölçüm betiğini yaz, **başlangıç ölçümünü** al. `PROGRESS.md`'yi yeniden başlat ve hatırlatıcıyı kur.
2. Kalıcı model kaynağı (C1); küçük iş, riski hemen kapatır.
3. A: hata sınıflandırması, porte rolü sınıflandırıcısı, tutarlı eşleme, kayıtla doğrulama, homr 617/Audiveris karşılaştırması, düzeltme ekranında rol değiştirme, eşlik çalma.
4. B: tempo ölçümü, tempo haritası, tempo işaretleri, orijinal tempo modu, perde bozulmadan yavaşlatma (Android + web).
5. C: dayanıklılık, performans, gecikme ölçümü, hata raporu, otomatik cihaz testleri.
5b. D: ekran görüntüleriyle yapay zekâ izi denetimi, görsel kimlik, humanizer ile metin elden geçirme, yeniden denetim. (A ve B ile paralel yürüyebilir.)
6. Her iş paketinden sonra ölçüm betiğini çalıştır ve tabloyu güncelle. **Ölçümle iyileşmeyen değişikliği geri al.**
7. Definition of Done doğrulaması (verification-before-completion), yayın ve son rapor.

Bağımsız işler için alt ajanları paralel kullan (dispatching-parallel-agents). Örnek: OMR iyileştirmesi ile tempo haritası aynı anda ilerleyebilir.

---

## 7. Son rapor (Ekrem'e, Türkçe, teknik terimsiz)

- Önce/sonra tablosu: her test eseri için doğruluk ve tempo hatası, sade dille ("J'entends'te 100 notadan 71'i doğruydu, şimdi 95'i").
- Ne değişti, Ekrem nasıl dener (5 adım)
- APK ve web bağlantıları
- Bilinen sınırlamalar
- Ekrem'in yapması gerekenler
- Sonraki 3 öneri
