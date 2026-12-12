# Skill'ler

Görev 2 / 0.5 gereği skill'ler bu oturumda **kuruldu, okundu ve uygulandı**. Bu belge hangi skill'in hangi
sürümden geldiğini, nerede kullanıldığını ve bunun kanıtını gösterir.

## Kurulum

- Betik: `scripts/skills_kur.sh`. Her depo **sabit bir commit**'ten alınır. Yalnız `SKILL.md`, onun başvuru
  dosyaları (`references/*.md`) ve lisans/atıf dosyaları kopyalanır. Hook, betik, `.claude-plugin`,
  `.cursor-plugin`, README, CHANGELOG, AGENTS.md ve CLAUDE.md kopyalanmaz.
- Hedef: `.claude/skills/` (git dışı; `.gitignore`). Her oturum başında `.claude/settings.json` içindeki
  SessionStart kancası betiği çalıştırır. Betik ağ yoksa ya da bir depo inmezse oturumu durdurmaz (her zaman 0
  ile çıkar), kurulu sürüm betiğin kendi özetiyle damgalanır; betik değişmedikçe yeniden indirmez.
- Kurulumdan önce her deponun dosya listesi ve seçilen skill'lerin SKILL.md'si okundu; hiçbiri betik
  çalıştırmayı gerektirmiyor. Betik içeren klasörler (ör. `scripts/`) zaten kopyalanmıyor.

## Kurulu skill'ler (24)

| Skill | Depo @ commit | Nerede kullanıldı | Kanıt |
|---|---|---|---|
| humanizer | blader/humanizer @ a32f244 | Bütün arayüz metinleri (Android + web), hata iletileri, kılavuzlar | `docs/TASARIM.md` §3: 12 kalıbın Türkçe karşılığı ve 30+ satırlık önce/sonra tablosu; commit 94f8818, d0af46e |
| frontend-design | anthropics/skills @ e4bb5d9 | Görsel kimlik: "nota kâğıdı ve dolma kalem", tek cesur öğe (kayan porte), şablon dışı yazı tipi seçimi | `tasarim/tokens.json`, `docs/TASARIM.md` §2; commit d0af46e |
| webapp-testing | anthropics/skills @ e4bb5d9 | Web ekran görüntüsü ve denetim betikleri: önce sayfanın yüklenmesini bekle, sonra seçici ile eylem | `web/tests/ekranlar.mjs`, `web/tests/erisilebilirlik.mjs` |
| audit-ux | kensaurus/skills @ 088aafc | Adım 0 bağlamı, Nielsen H1–H10, mikro metin, Fitts/Von Restorff/tepe-son | `docs/TASARIM.md` §4 (bulgu, önem P0–P2, durum) |
| audit-accessibility | kensaurus/skills @ 088aafc | axe-core taraması, başlık sırası, dil, etiket, 2.5.8 hedef boyutu, 2.4.11 odak örtülmesi, Tab sırası | `web/tests/erisilebilirlik.mjs`; `docs/TASARIM.md` §5: 8 ihlal → 0; karo kontrastı 4,16 → 4,52:1; commit ce48fd9 |
| audit-uiux-design-system | kensaurus/skills @ 088aafc | Tek token kaynağı, iki temada aynı roller, kontrast tablosu | `scripts/tasarim_uret.py`, `scripts/kontrast.py` (eşik tutmazsa 1 ile çıkar) |
| plan-antislop | kensaurus/skills @ 088aafc | Önceki arayüzdeki "yapay zekâ işi" izlerinin listesi (metin, arayüz, bilgi düzeni) | `docs/TASARIM.md` §1 (12 iz) |
| audit-ui-states | kensaurus/skills @ 088aafc | Hata durumları: her ileti ne oldu + ne yapılacak; web'de mikrofon izni reddi ve mikrofon yok ayrı | commit "Hata metinleri…"; `docs/TASARIM.md` §3 son satırlar |
| enhance-pwa | kensaurus/skills @ 088aafc | Manifest, service worker, çevrimdışı açılış testi (Chromium); WebKit'te test aracının sınırı belgelendi | `web/tests/oynatici.spec.ts` "çevrimdışı çalışır" testi |
| sounds-on-the-web | raphaelsalaja/skill @ f2ebb04 | Ses kuralları denetimi: görsel karşılık (ön sayım ekranda yazılı), aç/kapa (metronom anahtarı), ses düzeyi (parti, diğerleri, piyano kaydırıcıları) | `web/src/ui.ts` eser ve söyleme ekranları |
| android-ux | rcosteira79/android-skills @ fa39ae2 | M3 uygunluk denetimi (10 başlık), hızlı grep kontrolleri; bölüm başlıklarına `heading()`, satırlara `Role.RadioButton`, temaya token'lardan şekil ölçeği | `docs/TASARIM.md` §6 |
| compose | rcosteira79/android-skills @ fa39ae2 | Renk, yazı ölçeği ve şekiller `MaterialTheme` üzerinden; özel renk rolleri (doğru/yakın/uzak, porte) şimdilik genel bir nesnede, `CompositionLocal`'a taşınması sonraki adım | `ui/Theme.kt`; `docs/SONRAKI-ADIMLAR.md` |
| kmp-boundaries | rcosteira79/android-skills @ fa39ae2 | Perdeyi bozmadan yavaşlatma (WSOLA) ve dokunarak tempo ortak Kotlin'de; platform yalnız ses çözme ve çalma | `core/.../TimeStretch.kt`, `TapTempo.kt`; web'de `WebCore.kt` cephesi |
| compose-component-design | chrisbanes/skills @ 47a65a2 | Satır bileşenleri: `Modifier` kökte, tıklama ve seçim rolü kökte | `PieceScreen.LineRow`, `LibraryScreen.PieceCard` |
| compose-state-and-effects | chrisbanes/skills @ 47a65a2 | Ekran testi: arka plan yüklemesi ve sonsuz kare döngüsü varken boşta bekleme yerine saati elle ilerletme | `app/src/test/.../EkranGoruntuleriTest.kt` |
| compose-performance | chrisbanes/skills @ 47a65a2 | Söyleme ekranında kare başına okunan durum yalnız canvas çizim aşamasında okunur | `PracticeScreen.PianoRoll` (değişmedi, denetlendi) |
| compose-animations | chrisbanes/skills @ 47a65a2 | İncelendi; yeni animasyon eklenmedi (hareket süresi token'ı 150 ms, hareket azaltma web'de uygulanıyor) | — |
| systematic-debugging | obra/superpowers @ 22f0b46 | CI'de tempo testinin p95 = 229 ms vermesi. İlk denememde kök neden bulunmadan süzgeç ekledim ve fermatayı bozdu; kurala dönüp tanı çıktısı ekledim, kök neden test düzeneğindeydi (zaman eğrisi fermata sıçramasının üzerinden ara değerleniyordu) | commit 433b2ca (tanı), 9f9504d (kök neden düzeltmesi) |
| verification-before-completion | obra/superpowers @ 22f0b46 | Her "tamam" demeden önce komut çıktısı: JVM+JS testleri, Playwright 14/14, axe 0 ihlal, kontrast betiği 0 çıkış | `PROGRESS.md` DoD tablosundaki her satırın yanında komut ve çıktı |
| test-driven-development | obra/superpowers @ 22f0b46 | Önce kırmızı test: J'entends parti karışması (`OmrLogicTest`), tempo haritası, yavaşlatma testleri hedefle yazılıp sonra kod | `OmrLogicTest.builder_twoVoicesWithPiano…`, `TempoHaritasiTest`, `oynatici.spec.ts` yavaşlatma testi |
| writing-plans | obra/superpowers @ 22f0b46 | Görev 2'nin DoD'a bağlı iş planı | `PROGRESS.md` |
| executing-plans | obra/superpowers @ 22f0b46 | Plan adım adım, her adım sonunda commit ve CI | git geçmişi |
| brainstorming | obra/superpowers @ 22f0b46 | Porte rolü için seçenekler (bağlı çizgi, anahtar, akor oranı) karşılaştırılıp birleştirildi | `docs/KARARLAR.md` K-011 |
| dispatching-parallel-agents | obra/superpowers @ 22f0b46 | Görev 2'de kullanılmadı. UYUM denetiminde kullanıldı: kural envanteri, web ve Android skill denetimi üç ayrı ajanda (web ve Android ayrı git çalışma ağaçlarında) | Çalıştırma kayıtları bölümü |

Kurulmayanlar: **Kotlin/kotlin-agent-skills** (içerikleri JPA, AGP 9 göçü ve araç zinciri; bu projeye uygun
skill yok), **dpconde/claude-android-skill** (rcosteira79 aynı alanı daha kapsamlı karşılıyor).

## Kurulamayan ya da kaynakta bulunmayan skill'ler

| Skill | Durum | Gerekçe |
|---|---|---|
| uiux-enhancement (kensaurus, GOREV-2 tablosu) | uygulanamaz: kaynakta yok | Sabitlenen commit'te (088aafc) bu adla bir skill yok. Depoda `commands/uiux.md` bir komut dosyasıdır, skill değildir. Aynı alanı kurulu `audit-uiux-design-system` ve `plan-antislop` karşılıyor. |
| Kotlin/kotlin-agent-skills | kurulmadı | İçeriği JPA, AGP 9 göçü ve araç zinciri; bu projeye uyan skill yok (Görev 2 kararı). |
| dpconde/claude-android-skill | kurulmadı | rcosteira79/android-skills aynı alanı daha kapsamlı karşılıyor (GOREV-2 "okuyup daha iyi olanı seç"). |
| session-start-hook (ortamın kendi skill'i) | uygulanamaz | Ortamın sağladığı skill; SessionStart kancası zaten `.claude/settings.json`'da. |

## Çalıştırma kayıtları (UYUM denetimi)

Her kayıt: skill, tarih, commit, bulgu sayısı, düzeltilen, açık kalan ve gerekçe. Web ve Android arayüz skill'lerinin
kayıtları `docs/skills-kayit/web.md` ve `docs/skills-kayit/android.md` dosyalarında.

| Skill | Tarih | Commit | Bulgu | Düzeltilen | Açık kalan ve gerekçe |
|---|---|---|---|---|---|
| verification-before-completion | 01.12.2026 | ccd7f72 | 2: (1) 2c134b8 mesajı doğrulama eşiği düzeltilmeden ölçülen puanları bildiriyordu (98,7 / 96,2 / 79,3); (2) form okuma 44/45 değeri OCR açıkken ölçülmüştü, son.json'daki eski dosya 41/45 gösteriyordu | 2: koşullar `GERCEK-TEST-SONUCLARI.md`'de yazıldı, bağlayıcı değer son.json; ajan raporları git farkından doğrulanıyor | 0 |
| systematic-debugging | 01.12.2026 | 02a7faa | 1: tempo doğru verisinde kök neden bulunmadan iki düzeltme denenmişti (tek aday, oran ölçütü) | 1: 1. aşamaya dönüldü, en büyük hata görseli incelendi; kök neden: bağlı notanın girişi aynı perdeli sonraki notaya atanıyordu. Düzeltme sonrası ortanca 318 → 42,8 ms (tek parti) | Kuyruk (%95 528–750 ms, kaçırma %12–21) için 1. aşama sürüyor; tempo "belirsiz" |
| test-driven-development | 01.12.2026 | d988d04 | 4: puanlama sözleşmesi değişiklikleri (sınır bandı, oktav varsayılanı, akort penceresi, rubato paydası) önce kırmızı test yazılmadan yapılmıştı | 4: `PuanlamaSozlesmesiTest` (6 test). Her değişiklik geri alınınca ilgili test kırmızı oldu (M1–M4); ilk rubato testi M4'ü yakalamadı, kısa notalarla yeniden yazıldı ve yakaladı | 0 |
| dispatching-parallel-agents | 01.12.2026 | — | 0 | — | Bağımsız üç alan (envanter, web, Android) paralel; web ve Android ayrı çalışma ağaçlarında, birleştirmeden önce tam test |
| writing-plans, executing-plans | 01.12.2026 | 15ed197 | 1: PROGRESS DoD tablosu güncel değildi (EK B7) | 1: tablo artık son.json'dan üretiliyor; uyum_kontrol: surec farkı denetliyor | 0 |
| brainstorming | 01.12.2026 | — | 0 | — | Yeni özellik tasarımı yok; form düzenleyici (EK §3.1) başlarken uygulanacak |
| omr-notes | 01.12.2026 | Neanderthal/omr-notes @ bddff2e (kuruldu) | 1: önerdiği kalite kapısındaki denetimlerden (ölçü süresi ölçü işaretiyle tutuyor mu, partiler birlikte başlıyor mu, ölçü sayıları eşit mi) ölçü süresi denetimi bizim OMR'de yok | 0 | Açık: OMR çıktısına ölçü süresi denetimi ve düzeltme ekranında uyarı (GOREV-3 sonrası iş listesinde). Skill'in Audiveris/oemer Python zinciri telefonda ve sunucusuz çalışmaz (0 TL, sunucu yok); yalnız yöntemi alındı. Önceki kayıttaki "kaynağı belirtilmemiş" notu yanlıştı (kaynak GOREV.md §5'te). |
| audit-security | 01.12.2026 | kensaurus/skills @ 088aafc (kuruldu) | 3: (1) fflate 0.8.2'de bozuk ZIP64 ile sonsuz döngü (GHSA-px8p-9vwx-vf98), (2) .mxl açmada boyut sınırı yok, (3) paket adlarının HTML'e kaçışsız yazılması riski | 3: fflate 0.8.3, .mxl sınırı (TDD, MusicXmlParserTest), `web/tests/guvenlik.spec.ts` (XSS ve bozuk paket; kaçışın doğru çalıştığı doğrulandı) | 0. Sunucu, oturum, veritabanı yok: kimlik, IDOR, RLS ve başlık maddeleri uygulanamaz (GitHub Pages başlık ayarına izin vermez). XML dış varlıkları zaten kapalı; Android paket okuma yol temizliği ve boyut sınırı zaten var |
| kmp-libraries-expert | 01.12.2026 | JetBrains/klibs-io @ 90397b5 (okundu, kurulmadı) | 0 | — | Uygulanamaz: çekirdek ortak kodda üçüncü taraf KMP kitaplığı yok (yalnız Kotlin standart kitaplığı; `core/build.gradle.kts`). Kitaplık eklenirse kullanılacak |
| skill-creator | 01.12.2026 | anthropics/skills @ e4bb5d9 (kuruldu) | 0 | — | Uygulanamaz: bu görevde yeni skill yazılmıyor. Proje bilgisi PROGRESS.md ve docs/ içinde |
| plan-privacy-compliance | 01.12.2026 | kensaurus/skills @ 088aafc (kuruldu, "daha fazlasını ara" taramasından) | 2: (G1) web oynatıcıyı açanın IP adresi GitHub Pages kayıtlarına düşüyor, gizlilik metni bunu söylemiyordu; (G2) sorun raporunun içeriği | 1: G1 web gizlilik metnine eklendi; envanter ve plan `docs/GIZLILIK-PLANI.md` | G2 cihaz testinde bakılacak; G1'in KVKK açısından "yurt dışına aktarım" sayılıp sayılmadığı hukuki görüş ister (EKREM'İN KARARI GEREKİYOR'a eklendi) |
| systematic-debugging, test-driven-development, verification-before-completion | 03.12.2026 | G7 A3–A5 (alt ajan 1) | 3: (1) A3'te kısıtlı DTW'nin ilk iki biçimi sıçramayı kaldırırken gerçek tempo değişimlerini de siliyordu; (2) hakemin 73→74 oranı (1,32) ölçü başı doğrularıyla 1,41 çıkıyor; (3) Bisiklet Bas'ın 55 eksik doğru başlangıcının 20'si bağ devamı (homr bağı okumuyor) | 3: kök neden görsellerle bulundu (`SicramaYerelGorselTest`), güçlü çapalar zorunlu yapıldı; YerelHizalamaTest, NmfAyirmaTest ve test_olcum_topla.py önce kırmızı görüldü; sentetik `:core:jvmTest` ve uyum kontrolü yeşil | A3 4 sıçrama ve A5 ENGEL; gerçek kayıt ölçümünün bir kısmı ana oturumun sırasında |

### Görev 7 §4 (alt ajan 3: ekran görüntüleri, renk, roller, OMR belleği, APK boyutu)

| Skill | Tarih | Commit | Nasıl kullanıldı | Bulgu ve sonuç |
|---|---|---|---|---|
| test-driven-development | 03.12.2026 | 49a15fa, 51ed08a, 1fd7c83 | Her davranış önce kırmızı testle: `PuanRengiTest` (derlenmedi → eşik testi iki kez yanlış sınırla kırmızı, yuvarlama kuralı netleşti), `SonucEkraniTest` (renk eski kahverengiye döndürülünce "göstergede sarı yok" ile kırmızı), `OrnekSoyleyisTest` (ilk sürümde Alto +90 c birimi bağlı notaya düşüyordu: plan nota değil birim sırasına çevrildi), `RollerTest` (ilk eşleme "Eser hazırlayan benim" açıklamasını yanlışlıkla hazırlayan düğmesi saydı: eşleme kuralı düzeltildi) | 4 test dosyası; her biri kırmızıdan yeşile |
| verification-before-completion | 03.12.2026 | bu dal | Her iddiadan önce komut: uyum_kontrol, ilgili Robolectric/Playwright testleri, release APK boyutu, bellek ölçümü; rapordaki sayılar komut çıktısından | Emülatör testleri (OmrBellekTest) yerelde koşulmadı: raporda "yalnız CI" diye ayrıldı |
| compose | 03.12.2026 | 49a15fa | Sonuç ekranı: renk semantik özelliği (`PuanRengiAnahtari`) ve `testTag` ile test edilebilir; `ResultContent` değişmez veri + geri çağrılar alır (önizlenebilir, testte doğrudan çizilir) | — |
| compose-performance | 03.12.2026 | 49a15fa | Gösterge yayının animasyon değeri yalnız çizimde okunur (karede yeniden oluşturma yok); ölçü kutusunun alt çizgisi `drawBehind` ile çizim aşamasında | Yeni kare hızında durum okuması eklenmedi |
| android-ux | 03.12.2026 | 49a15fa | M3 denetiminin renk ve erişilebilirlik maddeleri: sarı grafik zeminde 3:1 (`#B58900`), sayı her renkte metin renginde (4,5:1), renk tek başına anlam taşımaz (sayı + alt çizgi) | %75 göstergesi kahverengi (#9A5F06) → altın sarısı |
| frontend-design | 03.12.2026 | 49a15fa | Web karolarında renk zeminde ve alt çizgide, büyük yüzdenin altında renk çubuğu; tasarım tokenlarına yeni `sari` rolü (tek kaynak `tasarim/tokens.json`) | — |
| webapp-testing | 03.12.2026 | 49a15fa, 1fd7c83, 51ed08a | Playwright: önce `data-ekran` beklenir, sonra seçici; `sonuc-renk.spec.ts`, `roller.spec.ts`; ekran görüntüleri `ekranlar.mjs` (ayrı kapı `PW_PORT`) | Web ve Android aynı söyleyişe aynı puanları verdi (89; 100 100 88 100 50 100 100 77) |
| audit-performance | 03.12.2026 | bu dal | Önce ölç, darboğazı bul, tek eksen değiştir, yeniden ölç: OMR belleğinde 24 sayfanın özgün + hazırlanmış görüntüleri birlikte tutuluyordu; APK'da baskın kalem modeller | Bellek ve APK önce → sonra: `docs/PERFORMANS.md` "G7 §4.4–4.5" |

## "Daha fazlasını ara" kaynakları (GOREV.md §5)

01.12.2026'da tarandı. Aranan konular: Web Audio, AudioWorklet, iOS Safari, service worker, Playwright, GitHub Actions, MusicXML, müzik teorisi, KVKK. Yöntem: dört GitHub listesi klonlanıp bu sözcüklerle arandı; iki site ağ izni olmadığı için açılamadı.

| Kaynak | Bulunan | Karar |
|---|---|---|
| hesreallyhim/awesome-claude-code | "Claude Code GitHub Actions" (CI'da Claude çalıştırma), claudio (ses kancaları) | Kurulmadı: CI zaten GitHub Actions'ta, Claude çalıştırmaya gerek yok; claudio ilgisiz |
| travisvn/awesome-claude-skills | lackeyjb/playwright-skill | Kurulmadı: webapp-testing (Anthropic) aynı işi yapıyor ve kurulu |
| ComposioHQ/awesome-claude-skills | Ses dosyası üretme/çevirme araçları (metinden sese) | Kurulmadı: ilgisiz (uygulama ses üretmiyor, perde ölçüyor) |
| VoltAgent/awesome-agent-skills | Playwright test skill'leri (bulut sağlayıcıya bağlı), GitHub Actions | Kurulmadı: bulut hesabı gerektiriyor (0 TL kuralı) ya da kurulu olanlarla örtüşüyor |
| skills.sh | Açılamadı (DNS hatası, ağ izni yok). Kaynağı olan kensaurus/skills deposu GitHub'dan tarandı: `plan-privacy-compliance` (KVKK/GDPR), `test-playwright`, `audit-responsive` | `plan-privacy-compliance` uygulanacak (aşağıda); öbürleri kurulu skill'lerle örtüşüyor |
| composables.com/skills | Açılamadı (DNS hatası, ağ izni yok) | Compose için chrisbanes ve rcosteira79 kurulu; site açılabildiğinde yeniden bakılacak |

Web Audio, AudioWorklet, iOS Safari ses kısıtları ve MusicXML için hiçbir kaynakta skill bulunmadı. Bu konular `docs/CIHAZ-KONTROL.md` (iOS), `docs/PAKET-BICIMI.md` ve `docs/KARARLAR.md`'de belgeli.

## Görev 6 ve Görev 7 çalıştırma kayıtları

Görev 6'da iş ana oturum ve üç alt ajan arasında bölündü (PROGRESS "İş dağılımı": A tempo ve hizalama, B korist modu
arayüzü, C dayanıklılık ve yardım); her alt ajan ayrı çalışma ağacında çalıştı, birleştirmeyi ana oturum yaptı
(c2116af). Görev 7 v3.1'de aynı düzen sürüyor: ana oturum A1–A2, alt ajan 1 A3–A5, alt ajan 2 B1–B4, alt ajan 3 §4
(GOREV-7 §8). Aşağıdaki kayıtlar alt ajan 2'nin (B1–B4: lisans üretimi, Lisanslar ekranı, süreç denetimleri, belge borcu)
çalıştırmalarıdır.

| Skill | Tarih | Yer | Bulgu | Düzeltilen | Açık kalan ve gerekçe |
|---|---|---|---|---|---|
| dispatching-parallel-agents | 03.12.2026 | GOREV-7 §8 | 0 | — | Dosya sahipliği görevde yazılı; bu alt ajan çalışma/sonuç ekranlarına dokunmadı, AppViewModel/LibraryScreen'de yalnız eski lisans penceresini kaldırdı, AyarlarScreen'de tek satır |
| audit-accessibility | 03.12.2026 | Lisanslar penceresi (web), Lisanslar ekranı (Android) | 2: (1) açılır bölüm başlıkları (`summary`) 44 px hedefin altında kalacaktı; (2) eski pencere lisans metnini tek uzun `pre` içinde veriyordu, bileşen başına başlık yoktu | 2: `dialog.lisanslar summary` en az 44 px; her bileşen kendi açılır bölümünde, h2 → h3 → h4 sırası. axe (wcag2a/aa, 21, 22aa) iki temada 0 ciddi/kritik; Tab, Enter ile açma, Escape ile kapama ve odağın bağlantıya dönmesi testli (`web/tests/lisanslar.spec.ts`); Android: başlık semantiği, `Role.Button` + açık/kapalı durum açıklaması, 48 dp hedef testi (`LisanslarEkraniTest`) | Firecrawl araştırması ve Sentry adımları uygulanamaz (ağ çağrısı yok, Sentry yok). Ekran okuyucuyla gerçek cihaz denemesi v3.2 cihaz kontrolüne kaldı |
| audit-security | 03.12.2026 | `web/src/lisanslar.ts`, `ui/LisanslarScreen.kt`, `scripts/lisans_uret.py` | 2: (1) metin anahtarı nesneden doğrudan okunuyordu (`__proto__` gibi bir anahtar düz metin yerine nesne döndürürdü); (2) bileşen adresleri bağlantıya süzgeçsiz yazılabilirdi | 2: `hasOwnProperty` denetimi; bağlantılar yalnız `https://` ise yazılır (web ve Android), dış sekme `rel="noopener noreferrer"`. Bütün `innerHTML` değerleri kaçışlı; `npm audit` 0 açık; üretici kabuk kullanmaz (liste argümanlı `subprocess`), POM'ları yalnız yerel önbellekten okur | 0. Veri derleme anında depodan gelir, kullanıcı girdisi değildir; süzgeçler savunma amaçlı |
| humanizer | 03.12.2026 | Lisanslar metinleri (`strings_lisans.xml`, `metinler.ts` `lisanslar`), bileşen açıklamaları (`scripts/lisans/bilesenler.json`), UYUM.md ve GERCEK-TEST-SONUCLARI eklemeleri | 2: "NOTICE dosyası" büyük harfli etiket (TASARIM §3 k12, `metinler.spec.ts` yakaladı); açıklamalarda "önemli", "güçlü" gibi süs sözcüğü yok, ama bir açıklama aynı şeyi iki kez söylüyordu (Atkinson lisans metni satırı) | 2: "Telif bildirimi"; yinelenen satır üreticide birleştirildi | 0 |
| verification-before-completion | 03.12.2026 | B1–B4 | Her iddia komut çıktısıyla: `python3 scripts/uyum_kontrol.py` (sekiz kontrol ✓), `scripts/test_lisans_uret.py` 7/7, `scripts/test_uyum_surec.py` 9/9, `:app:testDebugUnitTest`, `:app:lintDebug`, Playwright masaüstü + telefon | — | Yerelde `ilk-acilis.spec.ts`'in 3 "kayıtlı parti" testi bu değişiklikten önce de (fe71d07) kırmızı; değişiklik onları etkilemiyor (aynı komutla karşılaştırıldı) |
| systematic-debugging | 03.12.2026 | `LisanslarEkraniTest` | 1: test tek başına geçiyor, bütün birim testleriyle koşunca 3'ü AppNotIdleException veriyordu | 1: ikişerli koşularla (Korist, Ekran, Dayanıklılık + Lisanslar) yeniden üretilemedi, tam koşuda her seferinde üretildi. Saat elle ilerletilince bu kez kaydırma takıldı, tıklamadan sonra durum da yeniden çizilmedi (ağaç dökümünde durum 'Kapalı' kaldı). Çalışan hipotez: süreç genelindeki anlık görüntü bildirimi önceki testin ana döngüsüne bağlı kalıyor. Test artık kaydırmıyor (uzun pencere), semantik tıklama yapıyor ve `Snapshot.sendApplyNotifications()` ile ana döngüyü kendisi ilerletiyor; tam koşu 36/36 | Hipotez doğrudan kanıtlanmadı; ürün kodunu etkilemiyor (yalnız Robolectric düzeni) |
| test-driven-development | 03.12.2026 | `scripts/test_lisans_uret.py`, `scripts/test_uyum_surec.py` | 1: üretici testleri kodla birlikte yazıldı, önce kırmızı görülmedi | 1: geriye dönük mutasyon: Gradle listesinden `exifinterface` silinince uyum kontrolü iki hata verdi (aile boş, doğrudan bağımlılık bildirimde yok), liste geri gelince yeşil | 0 |
| compose, android-ux | 03.12.2026 | `ui/LisanslarScreen.kt` | 0 | — | Tam ekran `Dialog` + `LazyColumn`; metinler `strings_lisans.xml`'de; uzun lisans metni yalnız açılınca okunur (`remember`) |

### Görev 7 Ek 1 §2 (alt ajan 1: test külliyatı ve genelleme güvencesi)

| Skill | Tarih | Yer | Bulgu | Düzeltilen | Açık kalan ve gerekçe |
|---|---|---|---|---|---|
| test-driven-development | 03.12.2026 | `scripts/kulliyat_testleri.py` (39 test), `kulliyat/KulliyatDumanTest.kt` (5 test) | Her modülün testi önce yazıldı ve modül yokken kırmızı görüldü (nota, ses, gravür, üretim, ölçüm betiği). Duman testi ilk koşuda yeşildi; bir notanın perdesi elle değiştirilince kırmızıya döndüğü görüldü (mutasyon), dosya üreticiyle geri yazıldı | Kapalı porte gidiş-dönüş testi, Scorer birim kuralı testi ve test kümesi tek koşu kuralı testleri kodu yönlendirdi | 0 |
| systematic-debugging | 03.12.2026 | `KulliyatPuanTest` küçük alt küme | 1: hata yakalama %74 görünüyordu. Tanı satırları (KULLIYAT_TANI=1) kaçırılan bütün hataların 2–3 notalı Scorer biriminde olduğunu gösterdi; üretici hatayı yalnız tek notaya ekliyordu, birimin merkez perdesi hatayı gizliyordu | 1: hata birimi Scorer.birimler kuralıyla (bitişik aynı perde, 150 ms'den kısa, hecesiz) üretiliyor; ölçümde birimi uyuşmayan hata ayrı sayılıyor (`birim_uyumsuz`, küçük alt kümede 0). Yakalama %95,5 | Kalan kaçırmalar ve tempo kaçırmasının fermata çevresinde toplanması uygulamanın davranışı; ayar ana oturumun |
| verification-before-completion | 03.12.2026 | §2 teslimi | `python3 scripts/kulliyat_testleri.py` 39/39, `scripts/test_*.py` yeşil, `python3 scripts/uyum_kontrol.py` sekiz kontrol ✓, `:core:jvmTest` (raporda), küçük alt kümede (10 parça) puan, tempo ve 3 parçalık OMR koşusu | — | Tam üretim ve dev/test ölçümü ölçüm kuyruğunda (ağır iş kuralı) |

### Görev 7 Ek 1, alt ajan 3 (§4 uyum sınıflandırması, §5 ölçüm altyapısı)

| Skill | Tarih | Yer | Bulgu | Düzeltilen | Açık kalan ve gerekçe |
|---|---|---|---|---|---|
| test-driven-development | 03.12.2026 | `scripts/test_uyum_siniflandirma.py`, `test_olcum_kuyrugu.py`, `test_onbellek.py`, `test_belirlenimcilik.py` | Python testleri koddan önce yazıldı ve kırmızı görüldü (modül yok ya da "planlandı" durumu reddediliyor). Gerçek UYUM.md'ye karşı test, eski 6 kalıcı sınırın hepsini yakaladı; sınıflandırma ondan sonra değişti. Kuyruk testleri iki gerçek hata buldu: alt komut adı `--komut` bağımsız değişkeniyle çakışıyordu; kuyruk bloğu PROGRESS'te tablo olunca `test_durum_tablosu` kırılıyordu | 2: alt komut `islem` oldu; blok madde listesi oldu ve ana kopyanın PROGRESS.md'sine yazılıyor | Kotlin `OnbellekTest` kodla birlikte yazıldı, önce kırmızı görülmedi. Yerine mutasyon: `Onbellek.kt`'de eksik dosya işareti değiştirilince 4 testten 1'i kırmızı, geri alınınca yeşil |
| verification-before-completion | 03.12.2026 | §4, §5 | Her iddia komut çıktısıyla: `uyum_kontrol.py` sekiz kontrol ✓; Python testleri 14 + 19 + 10 + 7 yeşil; `:core:jvmTest --tests "*OnbellekTest*" --tests "*BelirlenimcilikTest*"` 5/5; `belirlenimcilik.py` iki ayrı Gradle koşusunda "iki koşu birebir aynı"; önbellek sözleşme örneği `sha256sum` ile elle hesaplanıp aynı çıktı; `tam_olcum.sh` geçici kuyruk dizinine yalnız ekleme yaptı (ölçüm başlatılmadı) | — | Bütün `:core:jvmTest` yerelde koşulmadı (makine paylaşılıyor, yük 8); CI'daki çekirdek test adımı koşacak |
| humanizer | 03.12.2026 | `docs/EKREM-YAPILACAKLAR.md`, UYUM.md eklemeleri, betik iletileri | Metinler yazıldıktan sonra kalıplara göre okundu (karşıtlık kalıbı, tek satırlık kapanış, tire, süs sözcüğü, kalın etiket): bulgu 0. İş satırları emir kipinde ve somut (hangi cihaz, hangi adım, ne gönderilecek) | — | 0 |

### EK2 E1 (alakasız dosya seçince çökme), alt ajan

| Skill | Tarih | Yer | Bulgu | Düzeltilen | Açık kalan ve gerekçe |
|---|---|---|---|---|---|
| systematic-debugging | 03.12.2026 | bütün içe aktarma noktaları | Önce yeniden üretme: 40 girdilik sentetik külliyat her noktaya verildi (`IceYenidenUretmeTest`, `IceKulliyatTest`). Kök nedenler: `vm.import` yalnız `Exception` yakalıyordu (derin JSON → `StackOverflowError`, büyük dosya → `OutOfMemoryError` uygulamayı düşürüyordu); JSON ayrıştırıcıda derinlik sınırı yoktu; paket eser eser yazılıyordu (yarım veri); tür uzantıdan tahmin ediliyordu | Derinlik ≤ 64 kökte; boyut okumadan önce; içerik sihirli baytla; atomik yerleşme; yakalama `Throwable` | 0 |
| systematic-debugging | 03.12.2026 | `:app:testDebugUnitTest` tam koşu | 2: (1) yeni testler eklenince `LisanslarEkraniTest` tam koşuda 4/4 AppNotIdleException verdi. İkili koşularla daraltıldı: `IceKulliyatTest`in her yöntemi tek başına Lisanslar ile yeşil, Robolectric'te etkinlik kuran `tuhafIntentler` öbür yöntemlerle birlikte koşunca kırmızı. (2) `AndroidViewModelFactory.getInstance` ilk testin Application nesnesini saklıyor; sonraki testte vm başka klasöre yazıyordu (kitaplıkta eser görünmedi) | (1) Intent okuması `MainActivity.gelenAdres`e ayrıldı; Robolectric testi etkinlik kurmadan onu ve içe aktarmayı dener, etkinliğin kendisi `IceIntentTest`te (CI). (2) Her testte yeni fabrika ve `ViewModelStore`, test sonunda `clear()`. Tam koşu 43/43 | Lisanslar testinin önceki testlerden etkilenmesi (Görev 7 kaydı) açık; bu iş ona dokunmadı |
| test-driven-development | 03.12.2026 | `GuvenliIceTest`, `IceKulliyatTest`, `IceMesajlariTest`, `ice.spec.ts` | Külliyat testleri kırmızı commitlendi (43f9023), katman sonra yazıldı. Sonradan bulunan iki hata da önce kırmızı testle: UTF-16 BOM'lu çöp MP3 sanılıyordu (FF FE, MPEG katman I eşzamanı); varlık denetimi yalnız ilk 64 KB'a bakıyordu | 2 | 0 |
| audit-security | 03.12.2026 | `core/ice`, `PaketZip`, `Json`, `MusicXmlParser`, `IceGirisi`, `Library.importPackageFile`, `MainActivity.handleIntent`, `web/src/paket.ts`, `ui.ts` `bildir` | 1 orta: XML varlık (ENTITY) denetimi ilk 64 KB'la sınırlıydı; 100 KB'lık yorumla doldurulmuş önsöz "milyar gülüş" dosyasını ayrıştırıcıya geçiriyordu (JDK kendi genişleme sınırıyla durduruyor, Android'in ayrıştırıcısında bu sınıra güvenilemez). Geçen denetimler: ZIP yol aşımı (adda ve manifestte, `canonicalPath` ikinci kat), eser kimliği dosya adına süzülerek giriyor (`nuk-` + harf/rakam), bildirilen boyuta güvenilmiyor (gerçek bayt sayılıyor), dış DTD/varlık çözümü kapalı, web "Ayrıntılar" `textContent` ile yazılıyor (XSS yok), Intent'ten gelen ek `as? Uri` ile okunuyor, `npm audit --omit=dev` 0 açık | 1: denetim bütün dosyaya, UTF-16'da sıfır baytlar atlanarak (`varlikTanimiOnsozunSonundaDaYakalanir`) | Düşük: başka bir uygulama `file://` adresiyle uygulamanın kendi özel dosyasını "Birlikte aç"a verebilir; dosya yalnız nota olarak ayrıştırılır, dışarı çıkmaz, içerik denetiminden geçemez. Firecrawl/Sentry adımları uygulanamaz (ağ yok, Sentry yok) |
| humanizer | 03.12.2026 | `strings_ice.xml`, `metinler.ts` `M.ice`, `docs/MIMARI.md` | Taslak iletilerde teknik sözcük ("arşiv merkez dizini", "manifest"), edilgen ve öznesiz cümle, bazı iletilerde eylem önerisi yoktu | Her ileti: ne seçildi, ne bekleniyordu, ne yapılmalı; teknik bilgi yalnız "Ayrıntılar"da. `IceMesajlariTest` her kod × amaç × tür için yüzde işareti, istisna adı, ünlem olmadığını ve eylem fiiliyle bittiğini denetler | 0 |
| verification-before-completion | 03.12.2026 | E1 | Her iddia komut çıktısıyla (çekirdek, Android birim, Playwright, uyum_kontrol); 10.000 girdilik fuzz ölçüm kuyruğunda | — | `IceIntentTest` yalnız CI emülatöründe; yerelde derlendi, koşulmadı |

### v4.1 hafıza sistemi (YOL-HARITASI Bölüm A), H7 testi

| Skill | Tarih | Yer | Bulgu | Düzeltilen | Açık kalan ve gerekçe |
|---|---|---|---|---|---|
| verification-before-completion (H7) | 03.12.2026 | `CLAUDE.md`, `docs/hafiza/DEVIR.md` | Boş bağlamlı alt ajan (yalnız bu iki dosyayı okudu) etkin görevi (v4.1 = EK2 + Görev 7 + Ek 1, E1 → E4 sırası, K-036 sürüm adları), sıradaki adımı (E1 fuzz #15 sonucu → E1'i g7-ana'ya birleştir → E2 → önizleme) ve 5 kritik kuralı (ağ yok, telif/testdata-ozel, ölçmeden iddia yok + değerlendirilemeyen oranı, PR ile main, ağır ölçüm kuyruktan + `--stop` yasak) doğru söyledi; uydurma yok | 1: alt ajan, oturum bağlamındaki eski yol listesini (docs/KURALLAR.md) fark etti; eski yollara yönlendirme notu bırakıldı | — |

### Koro sürümü (K-108 TanitimTest), 12.12.2026

| Skill | Tarih | Yer | Bulgu | Düzeltilen | Açık kalan ve gerekçe |
|---|---|---|---|---|---|
| systematic-debugging | 12.12.2026 | `TanitimTest.kartUcAdimiGosterirVeAnladimKapatir` | CI'da tam birim koşusunda `setContent` AppNotIdleException (#505, #506, #510, #511, #516); #500 (K-107) yeşil, yalnız K-108'in eklediği test kırmızı. Kart durağan (animasyon yok), belirti `LisanslarEkraniTest` 03.12 kaydıyla aynı | Depodaki öbür Compose testleri gibi elle ilerleyen saat, `ilerlet()` ve semantik OnClick; beklentiler aynı | Önceki testlerden kalan kare isteğinin kaynağı hâlâ doğrudan kanıtlanmadı (Lisanslar kaydıyla aynı açık) |
