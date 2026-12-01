# GÖREV 3: Tekrarlı eserler, kayıt hizalaması ve kalan açıklar → "gerçek koroda güvenle kullanılır" sürüm

> Önceki görevler: `docs/GOREV.md`, `docs/GOREV-2.md`, `docs/GOREV-2-EK.md`, `docs/GOREV-2-EK3.md`. Oradaki bütün kurallar **aynen geçerli**: 0 TL, sunucu yok, telifli dosya commit edilmez, KVKK, AGPL, `main`'e force-push yok, skill'ler, humanizer, ölçmeden iddia yok, iyileşmeyen değişikliği geri alma.
> Bu belgeyi `docs/GOREV-3.md` olarak repoya ekle. Durum: `main` = v2.3.124 (8fafe3e).

---

## 0. Başlangıç (zorunlu, ilk 15 dakika)

1. `scripts/skills_kur.sh` çalışsın. Skill'ler Skill aracında görünmüyorsa `SKILL.md`'leri Read ile okuyup uygula. Bu görevde özellikle şunları **gerçekten** kullan:
   - systematic-debugging, test-driven-development, verification-before-completion, dispatching-parallel-agents
   - humanizer (bütün metinler)
   - webapp-testing
2. `testdata-ozel/` klasörünü geri yükle: PDF'ler, 10 ses kaydı ve doğru notalar. Kaynakları `PROGRESS.md`'nin "Oturum başlangıcı" bölümünde yazıyor. Manifest'teki SHA-256 değerleriyle doğrula. Eksik dosya varsa `PROGRESS.md`'de bana sor ve sentetik testlerle devam et.
3. **`PROGRESS.md`'yi temizle ve yeniden başlat.** Bugünkü dosyada eskimiş satırlar var: "çalışma sesi verilmedi", tamamlanmış işlerin "Sıradaki adımlar"da durması, tarihi geçmiş hatırlatıcı.
   - Görev 2 ve ek görevlerin sonuçlarını kısa bir "Tamamlandı" özetine indir.
   - Bu görevin Definition of Done'ını (§9) ekle.
   - Limit ve kesinti planını yeniden kur: `PROGRESS.md` + sık commit + zamanlama aracı varsa limit sıfırlanmasından sonrası için "PROGRESS.md'yi oku, devam et" hatırlatıcısı.
4. **Başlangıç ölçümü.** Mevcut bütün ölçüm betiklerini (`gercek_olcum.py`, tempo, puanlama, hoparlör deneyi) bugünkü `main` üzerinde çalıştır ve sonuçları "G3 başlangıç" etiketiyle kaydet. Bundan sonraki her değişiklik bu temele göre ölçülür.

---

## 1. İş paketi A: tekrar, dolap, D.S./D.C., Coda ve Fine (en önemli iş)

**Sorun:** Kızılcıklar gibi kıtaları tekrarlanan eserlerde kayıtla nota arasındaki hizalama yer yer kayıyor. Bu yüzden doğru söylenmiş kayıtlar 58–66 puan alıyor. Hedef 95. Ses envanterinde ölçü yolları dağınık (ör. "1–4, 3–13, 6–18, 14–18, 6–13…").

**Yapılacaklar:**
1. **Kök neden.** Kızılcıklar'ın her kaydı için gerçek ölçü yolunu (kaydın hangi sırayla hangi ölçüleri söylediğini) çıkar:
   - kroma/spektrogram ve hizalama yolunu görsel olarak incele,
   - notadaki tekrar işaretlerini gözle oku.

   Bunu "doğru yol" olarak `testdata-ozel/dogru/` altına yaz. Hizalamanın nerede ve neden saptığını sınıflandır: işaret okunmadı mı, yol yanlış mı açıldı, kayıt bir bölümü atladı mı, farklı kıta sayısı mı var?
2. **Notadan form okuma.** OMR çıktısından şunları çıkar:
   - tekrar çizgileri (‖: :‖) ve dolaplar (1., 2. volta),
   - D.S., D.C., segno, coda, "al Coda", "al Fine", Fine.

   Simgeler homr çıktısından gelmiyorsa ölçü çizgisi çevresinde görüntü analizi yap. Metin işaretleri için Türkçe ve İtalyanca OCR kullan (Tesseract `tur` + `ita`). Hangi yöntemin işe yaradığını ölç.
3. **Form düzenleyici (düzeltme ekranında).** Kullanıcı okunan formu görsün ve tek dokunuşla düzeltebilsin. Örnek gösterim: "1–16 → 2 kez, dolap 1: 15–16, dolap 2: 17–18, D.S. al Coda". Hem Android'de hem web oynatıcıda. Form Koro Paketi'ne kaydedilsin; paket biçimi geriye uyumlu kalsın ve `PAKET-BICIMI.md` güncellensin.
4. **Forma uyan hizalama.** Notayı tek bir doğrusal dizi olarak değil, bir **yol grafiği** olarak modelle. Düğümler ölçü ya da bölüm; kenarlar normal akış ve işaretlerin izin verdiği sıçramalar.
   - Kaydı bu grafikte en iyi yolu bulan bir hizalamayla eşle: DTW/HMM ile Viterbi.
   - Sıçramalara yalnızca işaretli noktalarda izin ver.
   - Çalışma kayıtları bazen bir bölümü yeniden başlatır ya da atlar. Bunun için bölüm sınırlarında **cezalı** "yeniden başlama" ve "atlama" kenarları ekle. Ceza değerlerini ölçümle ayarla.
   - Form okunamadıysa, yalnızca güven puanı yüksek tekrar adaylarına izin veren bir yedek mod kullan.
5. **Güven ve dürüstlük.** Hizalama güveni bölüm bölüm hesaplansın. Güveni düşük bölümler:
   - puana katılmasın,
   - arayüzde "kayıt bu bölümde notaya tam oturmadı" diye gösterilsin.

   Korist hizalama hatası yüzünden asla düşük puan almasın.
6. **Ölç:**
   - her kayıt için doğru ölçü yoluyla örtüşme yüzdesi,
   - doğru kayıtların puanı,
   - nota başlangıç hatası (tempo).

   Bisiklet ve J'entends sonuçları **gerilememeli**.

## 2. İş paketi B: J'entends kayıtlarının hizalaması ve parti tespiti

**Şüpheli bulgular:**
- Ses envanterinde ölçü yolları dağınık (1–6, 10–29, 57–83, 57–97).
- Eserde olmayan çok sayıda "hızlanma ×1,5–1,8" görünüyor.
- `Jentends_le_moulin_soprano-tenor.m4a` "tek parti" sanılmış.
- Notada karşılığı olmayan ses oranı %14–20.

**Yapılacaklar:**
1. Her J'entends kaydı için gerçek içeriği belirle:
   - Hangi partiler var? Soprano ve tenor bir oktav aralıkla aynı melodiyi söylüyor olabilir; bunu "iki parti, oktav" olarak tanı.
   - Piyano var mı, giriş ve aralar nerede?
   - Kayıt bu PDF'le aynı düzenleme mi, ton ya da form farkı var mı?

   Karar için görsel kanıt kullan: spektrogram, piano-roll ve notanın üst üste çizimi. Görselleri yalnızca `testdata-ozel/`'e kaydet.
2. **Oktav ve çift parti tespiti:** Bir kayıt birden fazla partiyi içeriyorsa (unison ya da oktav) partilerin hepsini tanı ve kullanıcıya göster. Puanlamada koristin seçtiği partiyi kullan.
3. **"Notada olmayan ses" oranının kaynağını bul:** piyano, farklı düzenleme, hizalama hatası ya da hesaplama hatası. Hesaplama yanlışsa düzelt. Farklı düzenlemeyse kullanıcıya açıkça söyle: "Bu kayıt notadaki düzenlemeden farklı görünüyor."
4. **Akla yatkın olmayan tempo değişimlerini işaretle:** ×1,4'ü aşan ani tempo sıçramaları, notada işareti olmayan büyük değişimler. Bunlar hizalama hatası belirtisidir; hizalama bu ipucuyla kendini düzeltsin ya da o bölümün güveni düşsün.
5. A'daki yol grafiği hizalamasını J'entends'e de uygula. Bu eserin tekrar ve form yapısını doğru oku.

## 3. İş paketi C: tempo hedefinin tamamı

**Hedef:** Tek partili ve tutti/piyanolu kayıtlarda, ayrı ayrı:

| Ölçüt | Hedef |
|---|---|
| Nota başlangıcı hatası, medyan | ≤ 60 ms |
| Nota başlangıcı hatası, %95 | ≤ 150 ms |
| Fermata sonrası kayma | ≤ 60 ms |

Bugün tek partili kayıtlarda %95 hatası 500 ms.

1. A ve B'den sonra yeniden ölç. Sorun büyük ihtimalle tekrar kaymasından geliyor.
2. Hedef hâlâ tutmuyorsa kalan hataları sınıflandır: ünsüz başlangıçlar, legato geçişler, nefes, portamento. Başlangıç oturtmayı bu sınıflara göre iyileştir. Ölçüm doğrulamazsa değişikliği geri al.
3. Orijinal tempo modunu %50, %70 ve %100 hızda bütün kayıtlarla uçtan uca yeniden doğrula.

## 4. İş paketi D: puanlama ve hoparlör kapanışı

1. **Karar #3 onaylandı.** Akort kayması affı yalnızca tolerans içindeki (±35 cent) ölçümlerden hesaplansın.
   - Kulaklık ve hoparlör modlarında önce/sonra ölç.
   - Hedef: yanlışı doğru sayma her koşulda **≤ %1**; doğru kayıtlarda puan düşüşü **≤ 1**.
2. **2.4 yankı silici (kendi AEC'miz).** Yazıldı ama ürüne bağlanmadı.
   - Zorlu koşullarda (yankılı salon + yüksek ses, gürültülü ortam) katkısını ölç.
   - Bu koşullarda puan verilebilen durum sayısını artırıyor ve hedefleri bozmuyorsa ürüne bağla. Önce Android, sonra web `AudioWorklet`. İşlemci yükünü ölç.
   - Bağlamıyorsan gerekçeyi ölçümle yaz.
3. **Hoparlör deneyini gerçek kayıtlarla yinele** (önceki deneme hizalama yüzünden geçersizdi):
   - korist: Bisiklet ve (A'dan sonra) Kızılcıklar parti kayıtları ve bunların hata eklenmiş kopyaları,
   - hoparlör: diğer partilerin gerçek kayıtları.

   Hedefler E2'dekiyle aynı.
4. **Puanlamayı bütün gerçek kayıtlarla doğrula:**
   - Doğru söylenmiş her kayıt **≥ 95 puan** alsın. Kayıt gerçekten hatalıysa kanıtla göster ve bu ölçümden çıkar.
   - Eklenen hataların **≥ %99**'u yakalansın.

## 5. İş paketi E: web oynatıcının yayını (GitHub Pages)

`https://iwillcodesomething.github.io/nota-uyumu/` hâlâ açılmıyor.

1. Son `main` CI çalışmasının `pages` işinin günlüğünü oku ve nedeni bul. Olası nedenler: Pages ayarı kapalı ya da yanlış kaynak, `environment: github-pages` koruma kuralı, izinler, artifact yolu, çalışmanın tetiklenmemesi.
2. Kod veya iş akışı tarafında çözülebiliyorsa düzelt. Sorun depo ayarındaysa bana tam olarak hangi ekranda neyi seçeceğimi yaz.
3. Yayın sonrası doğrula: sayfa açılıyor, service worker çevrimdışı çalışıyor, örnek paket açılıyor. Doğrulamayı CI'da bir "yayın sonrası duman testi" adımı olarak yap.

## 6. İş paketi F: genel sağlamlık ve gerileme koruması

1. **Gerileme paketi.** Bütün gerçek eserler (PDF + kayıtlar) ve sentetik testler tek komutla çalışsın: `scripts/tam_olcum.sh`. Çıktısı, önceki en iyi değerlerle karşılaştırmalı bir tablo olsun. Bir ölçüt gerilerse betik hata versin.
2. **Gerçek koro senaryoları için ek testler:** form değiştirme, parti değiştirme, kayıt değiştirme, eski paketlerin açılması, çok eserli paket, uygulamanın yarıda kapatılıp açılması. Emülatör + Playwright (Chromium + WebKit).
3. **Hata mesajları ve boş durumlar:** Yeni eklenen her özellik (form düzenleyici, güven uyarıları, çift parti) için Türkçe ve sade metinler yaz; humanizer kontrol listesinden geçir. Ekran görüntülerini `docs/ekranlar/`'a ekle. Telifli nota görünmesin; "Isınma Korali" kullan.

## 7. İş paketi G: benim için gerçek cihaz test planı

Bugüne kadar uygulama gerçek telefonda sistemli olarak denenmedi. Benim yapacağım **tek bir 20 dakikalık test planı** hazırla: `docs/CIHAZ-TESTI-20DK.md`. Her adım "şunu yap, şunu görmelisin" biçiminde olsun:
1. S25+'a APK'yı kur (indirme linki, "bilinmeyen kaynak" izni).
2. Kızılcıklar'ı PDF + kayıtla hazırla: süreyi ve elle düzeltme sayısını not et.
3. Formu kontrol et, paketi WhatsApp'a gönder.
4. Bas partisini kulaklıkla söyle, sonra hoparlörle söyle; puanları not et.
5. iPhone'da web oynatıcıdan paketi aç ve söyle.
6. İki telefonlu hoparlör testi (önceden hazırlanmış D1–D9).
7. Sonuçları tek dokunuşla dışa aktarıp sana geri gönder.

Uygulamaya bu test için bir "test modu" ya da sonuç dışa aktarma gerekiyorsa ekle.

## 8. İş paketi H: kapanış

1. **Belgeler:**
   - KARARLAR (yeni kararlar), OMR-ARASTIRMA (form okuma), PAKET-BICIMI, HOPARLOR, GERCEK-TEST-SONUCLARI, THIRD_PARTY_NOTICES (Tesseract vb.),
   - kılavuzlar: EKREM-KILAVUZU, KORISTLER-ICIN (form düzenleyici ve güven uyarıları),
   - README, SONRAKI-ADIMLAR.
2. **Hoparlör raporu (E3):** Önceki görevden kalan sade dilli hoparlör güvenilirlik raporunu yaz.
3. **Yayın:** PR → CI yeşil → `main`'e birleştir → imzalı APK + web yayını + Türkçe sürüm notları ("Yenilikler" penceresi dahil).

## 9. Definition of Done

Hepsi sağlanınca dur. Ulaşılamayan bir hedef varsa üç denemeden sonra `ENGEL` olarak yaz; ulaşılan en iyi değeri ve nedenini raporla.

| # | Ölçüt | Hedef |
|---|---|---|
| 1 | Tekrar, dolap, D.S./D.C. okuma (gerçek eserlerdeki bütün işaretler) | ≥ %95 doğru okunur; okunamayan form düzenleyiciyle düzeltilebilir |
| 2 | Kayıt ölçü yolu, doğru yolla örtüşme (10 kayıt) | ≥ %98 |
| 3 | Doğru söylenmiş kayıtların puanı (Kızılcıklar dahil bütün kayıtlar) | ≥ 95 |
| 4 | Eklenen hataları yakalama | ≥ %99 |
| 5 | Tempo, tek parti ve tutti ayrı | medyan ≤ 60 ms, %95 ≤ 150 ms, fermata sonrası ≤ 60 ms |
| 6 | J'entends: parti tespiti (çift parti, oktav), "notada olmayan ses" nedeni, akla yatkın olmayan tempo uyarısı | açıklanmış ve düzeltilmiş |
| 7 | Hoparlör (kulaklık modu ve gerçek kayıtlar dahil): yanlışı doğru sayma | ≤ %1 her koşulda |
| 7a | Hoparlör: haksız ceza | ≤ %1 |
| 7b | Hoparlör: puan farkı | medyan ≤ 2, %95 ≤ 5 |
| 8 | Hizalama güveni düşük bölümler | puana katılmaz, arayüzde gösterilir |
| 9 | Web oynatıcı | canlı ve duman testli |
| 10 | Gerileme | `tam_olcum.sh` yeşil; önceki hiçbir ölçüt gerilemedi (OMR doğruluğu, elle düzeltme yükü ≤ %1, piyano 0) |
| 11 | Belgeler, 20 dakikalık cihaz test planı, sürüm | tamam |

## 10. Son rapor (bana, Türkçe, teknik terimsiz, kısa)

- Önce/sonra tablosu. Her eser için: "Kızılcıklar'da doğru söylenmiş bas kaydı 62 puan alıyordu, şimdi 97".
- Tekrarlı eserlerde ne değişti ve formu nasıl kontrol ederim.
- J'entends kayıtlarında ne bulundu.
- Hoparlörle puanlama hangi koşullarda güvenilir.
- APK ve web linkleri.
- 20 dakikalık test planına bağlantı.
- Neyin hâlâ tutmadığı, varsa.
