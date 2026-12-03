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
