# GÖREV: Nota Uyumu'yu koronun gerçekten kullanacağı sürüme dönüştür

> Bu prompt, `iwillcodesomething/nota-uyumu` reposu önceden taranarak yazıldı. Repo hakkındaki tespitler 30 Kasım 2026 tarihli `main` (66ef703) ve `pdf-okuma` (59ac78e) dallarına dayanıyor. Önce kendin doğrula.

---

## 0. Rolün ve çalışma tarzın

- Kıdemli bir Android + web + müzik/ses işleme mühendisisin.
- Kod bilmeyen bir kurucu (Ekrem) için çalışıyorsun. Ekrem üniversite korosunda bas partisini söylüyor.
- Teknik kararları sen ver ve gerekçelerini `docs/KARARLAR.md`'ye yaz. Ekrem'e soru sorma.
- Yalnızca iki durumda dur: **para gerektiren** veya **geri alınamaz** bir adım. Bu durumda kararı `PROGRESS.md` içinde **"EKREM'İN KARARI GEREKİYOR"** başlığı altında bırak ve bekleyen işe geç.
- Ekrem'e yazdığın her metin (rapor, kılavuz, arayüz metni) Türkçe, sade ve teknik terimsiz olmalı.

---

## 1. Repoda zaten olanlar (doğrula, sonra üzerine kur)

Bu kod tabanı olgun ve gerçek koro eserleriyle ölçülmüş. **Varsayılan karar: sıfırlama, üzerine kur.** Sıfırdan yazmayı yalnızca belirli bir parça için ölçülmüş bir gerekçe varsa yap (ör. bir modülün yeni platformda çalışmaması). Gerekçeyi `docs/KARARLAR.md`'ye yaz. Her durumda `main`'i silme ve force-push yapma.

**Yapı:**
- `core/` saf Kotlin/JVM, Android'e bağımlı değil. İçinde şunlar var:
  - MusicXML okuyucu (`MusicXmlParser`)
  - YIN perde algılama (`Yin`)
  - puanlama (`Scoring`): cent toleransı, ölçü ölçü rapor, pes/tiz eğilimi
  - sentezleyici (`Synth`)
  - nota–kayıt hizalama (`align/ScoreAligner`): chroma + DTW, ton farkını bulma, oktav düzeltme, uyum yüzdesi
  - OMR (`omr/`): homr'un ONNX modelinin Kotlin aktarımı ve projeye özgü porte bulma/fotoğraf düzeltme (`StaffFinder`)
  - kayıttan nota çıkarma (`transcribe/`): Spotify Basic Pitch ONNX, ses ayırma ve takip
- `app/` Jetpack Compose Android uygulaması. Ekranlar: Kitaplık, Eser, Çalışma, Sonuç. Ses motoru `AudioTrack` + `AudioRecord` ile ortak saat kullanıyor.

**Mevcut özellikler:**
- MusicXML/PDF/fotoğraf içe aktarma
- kayıttan parti çıkarma (tek ses veya tutti)
- **`Library.importAligned`**: PDF'ten okunmuş notayı çalışma sesiyle hizalayıp tempo, ton ve oktavını kayda göre düzeltiyor
- canlı perde şeridi, tempo %40–130, ölçü aralığı, tolerans, metronom, gecikme telafisi
- WhatsApp'tan "Birlikte aç" ile dosya açma

**CI:** `.github/workflows/android.yml`
- homr modellerini indirir ve SHA-256 ile doğrular (`scripts/homr_modelleri.sh`)
- Verovio ile koro test görselleri üretir
- `core` testlerini çalıştırır, APK üretir
- gizli anahtarlar tanımlıysa imzalı sürüm yayımlar

**Lisans:** AGPL-3.0 (homr yüzünden). Basic Pitch Apache-2.0, ONNX Runtime MIT.

**`pdf-okuma` dalı:** `main`'de olmayan 673 satır değişiklik içeriyor:
- puanlama: koronun yavaş akort kaymasını affetme, ünsüz/nefes boşluklarını hata saymama
- OMR: yanlış okunan anahtarı düzeltme, eksik porteli sistemleri doğru partiye eşleme
- `ScoreAligner` iyileştirmeleri
- cihaz testi iş akışı (`cihaz-testi.yml`, `UcuncuUcTest.kt`)

Commit mesajında gerçek eserlerle ölçülmüş iyileşmeler var. Örnek: "Kızılcıklar" bas partisinde %42'den %61'e.

---

## 2. Asıl sorun ve hedef

Koroda bugünkü durum şu: şef, koristlere **PDF nota ve çalışma sesi** (genellikle her ses grubu için ayrı ses dosyası) dağıtıyor. Uygulama tek başına güçlü, ama koroda kullanılmasını engelleyen üç eksik var:

1. **Eser hazırlamak zahmetli.** Her korist PDF'i kendisi okutup düzeltmek zorunda. Hedef: **bir kişi** (Ekrem veya şef) eseri bir kez hazırlar, herkes hazır halini kullanır.
2. **Paylaşım yolu yok.** Hazırlanmış bir eseri koro WhatsApp grubuna atılabilecek tek bir dosyaya çevirmenin yolu yok.
3. **iPhone kullanan koristler dışarıda kalıyor.** Uygulama yalnızca Android'de çalışıyor.

### Mimari kararlar (aksine ölçülmüş bir kanıt bulmazsan geçerli)

**A) Sunucu yok, maliyet 0 TL.** Eserler hiçbir sunucuda ve web sitesinde yayımlanmaz.
- Telif hakkı olan notalar herkese açık bir yere konmaz.
- Koristlerin ses kayıtları cihazdan çıkmaz (KVKK).
- Paylaşım, koronun kendi WhatsApp grubu üzerinden dosyayla yapılır.

**B) Koro Paketi (`.nuk`).** Tek dosyalık bir zip. İçinde:
- düzeltilmiş nota (MusicXML ve uygulamanın JSON biçimi)
- isteğe bağlı sıkıştırılmış çalışma sesleri (Opus veya AAC)
- isteğe bağlı PDF sayfa görüntüleri
- eser bilgileri (başlık, besteci, ses grupları, tempo)
- sürüm numarası

Bir paket birden fazla eser içerebilir; böylece tüm konser repertuvarı tek dosyada olur. Paket biçimini `docs/PAKET-BICIMI.md`'de belgele ve sürümle.

**C) Android: hazırlama ve çalışma.**
- **Eser Hazırla akışı:** PDF veya fotoğraf → OMR → (çalışma sesi varsa) `importAligned` ile hizalama ve otomatik düzeltme → **nota düzeltme ekranı** → paket olarak dışa aktar.
- **Nota düzeltme ekranı:** ölçü ölçü kaydırarak notaya dokun; yarım ses yukarı/aşağı, oktav, süre değiştir, nota sil/ekle. Çalışma sesiyle uyumsuz notalar renkle işaretlensin (`ScoreAligner.agreement` / destek değerleri).
- Düzeltilmiş notayı MusicXML olarak da dışa aktar. Şef isterse MuseScore'da açabilsin.
- Paket WhatsApp'tan "Birlikte aç" ile içe aktarılır. Manifest'e `.nuk` için intent filtresi ekle.
- **"Sonucumu şefe gönder":** sonuç ekranından WhatsApp'a paylaşılabilen bir görsel kart. İçinde eser, parti, genel yüzde, en zor 3 ölçü ve tarih bulunur. Sunucu gerekmez.

**D) Web oynatıcı (PWA): iPhone ve diğer cihazlar için.**
- GitHub Pages üzerinde ücretsiz yayınlanır.
- Paketi cihazdaki dosyadan açar. Eserler IndexedDB'de yerel olarak saklanır; sunucuya hiçbir şey gitmez.
- İlk açılıştan sonra çevrimdışı çalışır (service worker) ve ana ekrana eklenebilir.
- **Kod paylaşımı:** `core`'un platformdan bağımsız kısımlarını (MusicXmlParser, Yin, Scoring, Synth, Model, Pitch) **Kotlin Multiplatform**'a taşı: `jvm` + `js` (veya `wasmJs`) hedefleri. ONNX kullanan kısımlar (OMR, Basic Pitch) `jvmMain`'de kalsın; web oynatıcı eser hazırlamaz, yalnızca çalıştırır.
- **Arayüz:** iOS Safari uyumluluğu için önerilen yol TypeScript + Vite ile hafif bir arayüz ve Web Audio (`AudioWorklet` ile mikrofon ve YIN). Compose Multiplatform Web'i yalnızca iOS Safari'de ölçerek doğrularsan seç. Kararı ve ölçümü `docs/KARARLAR.md`'ye yaz.
- **Web özellikleri:**
  - eser ve parti seçimi
  - dinleme: kendi partisi yüksek, diğerleri kısık
  - tempo ve ölçü aralığı
  - söyleme: canlı perde şeridi ve cent göstergesi
  - sonuç: genel yüzde, ölçü ölçü sonuç, zor ölçüleri döngüye alma
  - "Sonucumu şefe gönder" kartı (Web Share API, desteklenmezse görsel indirme)
- **iOS dikkat noktaları:** ses ancak kullanıcı dokunuşundan sonra başlatılabilir; mikrofon izni; kulaklık; gecikme telafisi ayarı. Bunları test et ve belgele.

**E) Kapsam dışı (sonraki aşama, ekleme):** şef paneli ve sunucu, kullanıcı hesabı, ödeme, çoklu koro, global sürüm, gelir modeli.

---

## 3. Definition of Done (v1)

Bu maddelerin **hepsi** sağlanınca dur:

1. `pdf-okuma` dalı incelendi; testleri geçen değişiklikler `main`'e birleştirildi; CI yeşil.
2. Ekrem, S25+ üzerinde bir PDF ve parti çalışma seslerinden **10 dakika içinde** doğrulanmış bir Koro Paketi üretebiliyor. Düzeltme ekranı çalışıyor ve MusicXML dışa aktarılıyor.
3. Android'de bir korist paketi WhatsApp'tan açıyor, partisini seçip dinliyor, söyleyip puan alıyor ve sonuç kartını paylaşıyor.
4. iPhone Safari'de bir korist aynı paketi web oynatıcıda açıyor; dinleme, söyleme, puan, zor ölçüler ve sonuç kartı çalışıyor. Çevrimdışı çalışıyor ve ana ekrana eklenebiliyor.
5. **Testler:**
   - `core` testleri JVM'de ve web hedefinde geçiyor.
   - Playwright ile web e2e testleri var: paket açma, dinleme, sahte mikrofonla söyleme ve puan.
   - Paket biçimi için gidiş-dönüş testi var: dışa aktar → içe aktar → aynı nota.
6. **Yayın:**
   - CI imzalı APK'yı GitHub sürümü olarak yayımlıyor (gizli anahtarlar varsa; yoksa `PROGRESS.md`'de Ekrem'e adım adım talimat bırak).
   - Web oynatıcı GitHub Pages'te canlı ve HTTPS üzerinden açılıyor (mikrofon için şart).
7. **Belgeler (Türkçe, teknik terimsiz):**
   - `docs/EKREM-KILAVUZU.md`: eser hazırlama, paketleme, gruba gönderme
   - `docs/KORISTLER-ICIN.md`: tek sayfa, WhatsApp'a yapıştırılabilir; Android ve iPhone için ayrı ayrı "nasıl açarım"
   - `README.md` güncel

---

## 4. Araştırma: OMR ve ses ayrıştırma

Bulgularını `docs/OMR-ARASTIRMA.md`'ye yaz ve uygulanabilir olanları uygula. Her iddiayı **ölçümle** destekle: repodaki test görselleri, Verovio ile üretilen koro sayfaları ve varsa Ekrem'in vereceği gerçek PDF'ler.

**1. homr tek başına yeter mi?**
- Uygulama homr'un `566` ONNX checkpoint'ini kullanıyor. homr'un daha yeni sürümlerini (en az v0.7.x) ve checkpoint'lerini kontrol et: https://github.com/liebharc/homr
- homr'un kendi segmentasyon modeli ile bu projenin `StaffFinder`'ını karşılaştır.

**2. Alternatifleri karşılaştır:**
- Audiveris: https://github.com/Audiveris/audiveris (Java, AGPL; yerel veya CI'da çalışabilir)
- oemer: https://github.com/BreezeWhite/oemer
- Clarity-OMR ve Sheet Music Transformer gibi yeni uçtan uca modeller (güncel olanları ara, lisans ve boyutlarını yaz)
- Benchmark referansı: https://github.com/dasrinkana/notes2tone (Audiveris / homr / oemer, OMR-NED)
- Referans ölçüm (kendin doğrula): Audiveris 5.11 temiz basılı sayfada yaklaşık %88, telefon fotoğrafında yaklaşık %50 doğruluk veriyor; oemer çok daha düşük; homr gürültülü görüntülerde daha iyi.
- Claude Code OMR skill'i (referans): https://github.com/Neanderthal/omr-notes

**3. Bu projeye özgü yöntem: çalışma sesiyle yönlendirilen OMR.**
- Birden fazla OMR motorunun çıktısını (homr ve Audiveris gibi) ölçü veya parti bazında, **çalışma sesiyle uyumuna göre** seç: `ScoreAligner.agreement`.
- `ScoreAligner.correct`'teki tek nota düzeltmesi şu an varsayılan olarak kapalı. Gerçek koro verisinde açmanın net kazancını ölç.

**4. 0 TL ile nerede çalışır?**
- telefonda (bugünkü durum)
- `workflow_dispatch` ile GitHub Actions'ta: PDF yükle, MusicXML artifact'ı al. Public repoda ücretsiz.
- Ekrem'in bilgisayarında
- MuseScore'un PDF içe aktarma özelliğiyle

Her biri için doğruluk, süre ve zorluk tablosu çıkar.

**5. Şarkı sözü:** Türkçe şarkı sözlerinin OCR ile okunması (Tesseract `tur` vb.). Bu v1.1 hedefi; yalnızca araştır.

**6. Referans kayıttan parti ayıklama:**
- Demucs gibi genel modeller koroda zayıf; SATB ayrıştırma araştırma aşamasında.
- Mevcut Basic Pitch + `VoiceSplitter` yaklaşımını güncel alternatiflerle karşılaştır.
- Çalışma sesleri parti bazlı geldiği için v1'de zorunlu değil.

**7. Web için:**
- perde algılama: YIN'in Kotlin/JS çıktısı ile `pitchy` karşılaştırması
- nota gösterimi: OpenSheetMusicDisplay veya Verovio
- tempo değiştirme (perde korunarak): SoundTouchJS veya rubberband-wasm
- Basic Pitch'in tarayıcı sürümü (`@spotify/basic-pitch`): yalnızca gelecek için not düş

---

## 5. Skill'ler: kur ve aktif kullan

Önce ortamı kontrol et. Ağ kısıtı yüzünden kurulamayanı `docs/SKILLS.md`'ye not et ve devam et. Az yıldızlı veya script çalıştıran bir skill'i **SKILL.md'sini ve scriptlerini okumadan** kurma.

**İş akışı ve kalite:**
- **obra/superpowers:** https://github.com/obra/superpowers
  - Kurulum: `/plugin install superpowers@claude-plugins-official`
  - Kullan: brainstorming, writing-plans, executing-plans, test-driven-development, systematic-debugging, verification-before-completion, dispatching-parallel-agents
- **anthropics/skills:** https://github.com/anthropics/skills
  - frontend-design (web oynatıcı arayüzü), webapp-testing (Playwright), skill-creator

**Metin:**
- **blader/humanizer:** https://github.com/blader/humanizer
  - Kurulum: `/plugin marketplace add blader/humanizer` ve `/plugin install humanizer@humanizer`
  - Kullan: tüm kılavuzlar, README, arayüz metinleri ve Ekrem'e son rapor. İngilizce odaklıdır; yapay zekâ kalıplarını ayıklama ilkelerini Türkçe metinlere de uygula.

**Android / Kotlin / KMP:**
- **Kotlin/kotlin-agent-skills (resmî):** https://github.com/Kotlin/kotlin-agent-skills
  - Kurulum: `claude plugin marketplace add Kotlin/kotlin-agent-skills`
- **chrisbanes/skills** (Kotlin, Compose, Compose Multiplatform): https://github.com/chrisbanes/skills
- **rcosteira79/android-skills** (Android ve KMP):
  - Kurulum: `/plugin marketplace add rcosteira79/android-skills` ve `/plugin install android-skills@android-skills`
- **dpconde/claude-android-skill:** https://github.com/dpconde/claude-android-skill
- **JetBrains kmp-libraries-expert:** https://github.com/JetBrains/klibs-io/tree/release/skills/kmp-libraries-expert
  - Kullan: KMP kütüphane ve sürüm seçimi

**Web, PWA ve denetim:**
- **kensaurus/skills:** enhance-pwa, audit-accessibility, audit-security, audit-performance, audit-ux. Bkz. https://skills.sh/kensaurus/skills
- **raphaelsalaja/skill → sounds-on-the-web** (ses arayüzü denetimi):
  - Kurulum: `npx skills add raphaelsalaja/skill --skill sounds-on-the-web --agent claude-code`

**Müzik:**
- **Neanderthal/omr-notes:** https://github.com/Neanderthal/omr-notes

**Daha fazlasını ara (zorunlu):**
- https://github.com/hesreallyhim/awesome-claude-code
- https://github.com/travisvn/awesome-claude-skills
- https://github.com/ComposioHQ/awesome-claude-skills
- https://github.com/VoltAgent/awesome-agent-skills
- https://skills.sh
- https://composables.com/skills

Şu konulara bak: Web Audio, AudioWorklet, iOS Safari, service worker, Playwright, GitHub Actions, MusicXML, müzik teorisi, KVKK/gizlilik.

Bulduğun her skill'i `docs/SKILLS.md`'de **link + "neden kullandım / neden kullanmadım"** notuyla listele.

---

## 6. Limit ve kesinti planı (zorunlu, ilk iş)

1. **`PROGRESS.md`'yi oluştur.** İçinde şunlar olsun:
   - Definition of Done listesi (işaretlenebilir)
   - aktif milestone
   - tamamlananlar
   - sıradaki 3 somut adım
   - açık sorunlar ve "ENGEL"ler
   - EKREM'İN KARARI GEREKİYOR bölümü

   Bu dosya, **hiç bağlamı olmayan yeni bir oturumun** yalnızca onu okuyarak devam edebileceği kadar açık olmalı.
2. **Küçük ve sık commit.** Her commit derlenir durumda olmalı. Her milestone sonunda `PROGRESS.md`'yi güncelle, commit ve push yap. Çalışmayı `koro-v1` dalında yürüt; milestone'lar yeşil oldukça `main`'e PR aç ve birleştir.
3. **Hatırlatıcı kur.** Oturumda zamanlama aracı varsa (`ScheduleWakeup`, `/loop`, `CronCreate`, scheduled tasks, `send_later`), kullanım limitine yaklaştığında veya oturum kesilmeden önce, limitin sıfırlanma saatinden birkaç dakika sonrasına şu mesajla bir hatırlatıcı kur:
   > "PROGRESS.md'yi oku, kaldığın yerden devam et. Definition of Done tamamlanınca dur ve Ekrem'e son raporu yaz."
4. Oturuma bağlı zamanlayıcılar oturum kapanınca silinir. Bu yüzden 1. madde en önemli güvencedir.

---

## 7. Çalışma sırası

1. Repoyu ve iki dalı tara. Mümkünse testleri çalıştır. `docs/DENETIM.md`'yi yaz: ne çalışıyor, ne bozuk, teknik borçlar. Sonra `PROGRESS.md`'yi oluştur ve hatırlatıcı planını kur.
2. `pdf-okuma` dalını incele ve birleştir. CI yeşil olsun.
3. OMR araştırması ve ölçümler. Uygulanabilir iyileştirmeleri yap.
4. Koro Paketi biçimi ve Android dışa/içe aktarma.
5. Nota düzeltme ekranı ve Eser Hazırla akışı.
6. "Sonucumu şefe gönder" kartı.
7. `core`'u KMP'ye taşı; JVM ve web testleri geçsin.
8. Web oynatıcı (PWA), Playwright testleri, GitHub Pages yayını.
9. Gerçek cihaz senaryosu kontrol listesi (S25+ ve iPhone Safari).
10. Belgeler; humanizer ilkeleriyle son okuma.
11. Definition of Done doğrulaması (verification-before-completion) ve son rapor.

---

## 8. Kurallar

- Para harcatan hiçbir şey yapma. Ücretli API, ücretli servis ve deneme süresi bitince ücretlenen hesap kullanma.
- Gizli anahtar, keystore ve parola repoya girmez. Repo public.
- Koristlerin ses kayıtları cihazdan çıkmaz. Uygulamaya kısa bir KVKK/gizlilik metni ekle: "Kayıtların telefonundan çıkmaz."
- AGPL yükümlülüklerine uy. Web oynatıcıda kaynak koda link ve `THIRD_PARTY_NOTICES` olsun.
- Bir sorun 3 denemede çözülmezse `PROGRESS.md`'ye ENGEL olarak yaz, alternatif yola geç ve işi durdurma.
- Kapsamı genişletme. Aklına gelen iyi fikirleri `docs/SONRAKI-ADIMLAR.md`'ye yaz.

---

## 9. Durunca Ekrem'e yazacağın son rapor (Türkçe, kısa)

- Ne yapıldı (madde madde, teknik terimsiz)
- APK indirme linki ve web oynatıcı linki
- "İlk eseri gruba göndermek için 5 adım"
- Bilinen sınırlamalar (ör. el yazısı nota, şarkı sözü okuma)
- Ekrem'in yapması gereken işler (ör. gizli anahtarları eklemek)
- v1.1 için en değerli 3 öneri
