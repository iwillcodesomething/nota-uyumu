# GÖREV 4: Gerçek cihaz geri bildirimini düzelt (hızlı tur, v2.5)

> Önceki görev belgelerindeki bütün kurallar geçerli: 0 TL, telif, KVKK, AGPL, uyum kontrolü, humanizer ve TASARIM §3, ölçmeden iddia yok, ölçütü gevşetme yok, main'e force-push yok. Bu belgeyi `docs/GOREV-4.md` olarak ekle, PROGRESS.md'yi bu görevin DoD'u ile yeniden başlat. Çıkış noktası: `main` = v2.4.211.
> **Amaç:** Ekrem'in S25+ üzerindeki gerçek testinde çıkan sorunları **2–3 saat içinde** düzeltip v2.5'i yayımlamak. Kapsam aşağıdakiyle sınırlı; aklına gelen başka işleri `SONRAKI-ADIMLAR.md`'ye yaz.

---

## 0. Ekrem'in gerçek cihaz testi (S25+, v2.4.211)

| Test | Sonuç |
|---|---|
| Kulaklıkla söyleme | ✔ Puan anlamlı |
| Hoparlörle söyleme | ✘ Uygulama kendi sesini duyuyor, puan anlamsız |
| Kızılcıklar (PDF + bas çalışma sesi) | ✘ "Çok yavaş"; kayıt da yavaşlatılmış çalıyor |
| Kızılcıklar puanlama | ✘ "Notayı çok bölüyor gibi, azıcık kaysam affetmiyor" |

Koro hocası perde toleransı olarak **±25 cent** kullanıyor.

## 0.1 Bekleyen kararlar (Ekrem onayladı)
- **KVKK (GIZLILIK-PLANI G1):** Web oynatıcı ilk açılışta tek seferlik bildirim + onay gösterir. Metin:
  - Başlık: `Başlamadan önce`
  - Gövde: `Bu sayfa GitHub'ın sunucularında barındırılıyor. Sayfayı açtığında IP adresin GitHub'ın yurt dışındaki sunucularında kayda geçebilir. Ses kayıtların ve nota dosyaların telefonundan çıkmaz.`
  - Düğme: `Anladım, devam et`. Bağlantı: `Gizlilik metnini oku`.
  - Davranış:
    - Onay verilmeden paket açma, dinleme ve mikrofon kullanılamaz.
    - Onay cihazda saklanır (sürümlü; okunamazsa yeniden sorulur) ve ayarlardan geri alınabilir.
    - Erişilebilir ve Playwright testli olmalı.
- **DoD 4/4a:** 10 centlik ölçüm payı kabul edildi. **Şart:** 80 cent ve üzeri sapma hiçbir ayarda ve koşulda yeşil gösterilmez; bunu test et ve `PUANLAMA.md`'ye yaz.

---

## 1. İş paketleri ve paralel düzen (en hızlı yol)

En fazla 3 alt ajan çalıştır, her biri kendi worktree'sinde. **Dosya sahipliğine uy, başkasının dosyasına dokunma.** Ana oturum en kritik işi (A) yürütür; alt ajanlar bitince testleri yeşil olarak ana dala birleştirir, çakışmaları ana oturum çözer.

### A: Puanlama: notayı bölme ve ±25 cent (ANA OTURUM)
**Dosyalar:** `Scoring.kt`, `Pitch*.kt`, `Yin.kt`, OMR'nin bağ (tie) çıktısı (`OmrScoreBuilder` içindeki yalnız bağ kısmı), ilgili testler.

1. **Varsayılan tolerans ±25 cent** (hocanın standardı). Ayarlarda "Rahat (±40)" seçeneği olsun. Sarı ve kırmızı eşikler toleransa göre ölçeklensin; ≥ 80 cent hiçbir ayarda yeşil olmasın.
2. **Nota düzeyinde değerlendirme** (±25'in adil çalışması için şart):
   - Her nota için giriş ve çıkış geçişlerini (portamento) at.
   - Tutulan kısmın vibrato ortalamalı **merkez perdesini** tek değer olarak puanla. Kare kare isabet oranı kullanılmasın.
   - Ölçerin tutulan notalardaki belirsizliğini ölç; hedef std ≤ 5 cent.
3. **Bölme sorunu:**
   - Bağlı notalar (tie) ve aynı perdeli legato zincirleri **tek nota** sayılsın. OMR'nin kaybettiği bağları ölç ve düzelt (ölçü çizgisini aşan aynı perdeli ardışık notalar bağ adayıdır; görüntüden doğrula).
   - 150 ms'den kısa notalar tek başına puanlanmasın.
   - Melizmalar (aynı heceye düşen nota grubu) grup olarak değerlendirilsin.
   - Zamanlama payı nota uzunluğuna oranlı olsun; kısa notada pay sıfıra inmesin.
4. **Ölç (önce → sonra), ±25 ve ±40 için ayrı ayrı:** Kızılcıklar (3 kayıt) ve Bisiklet bas, hakemle doğrulanmış notalarda.
   - doğru söylenmiş kayıtların puanı,
   - haksız ceza (hedef ≤ %2, ±25'te),
   - hata yakalama (≥ 80 c: hedef ≥ %99, ölçüt değişmez),
   - bölünmüş nota sayısı (önce/sonra).

### B: "Çok yavaş" hatası (alt ajan 1)
**Dosyalar:** tempo haritası ve oynatma (`TempoMap*`, `AudioEngine*`/oynatıcı, zaman esnetme), `Library.importAligned` ve form açılımının süre hesabı, ilgili testler.

1. Ekrem'in akışını birebir yeniden üret: Kızılcıklar PDF → Eser hazırla → bas kaydı ekle → Dinle ve Söyle (emülatör + JVM).
   "Yavaş" olan **kaydın sesi** de olabilir, **kayan nota şeridi** de; ikisine de bak.
2. Kök nedeni bul ve yaz. Olasılıklar:
   - Notada tempo yoksa sabit bir varsayılan mı kullanılıyor?
   - "Orijinal tempo" kayıttan gelen tempo haritasını gerçekten kullanıyor mu?
   - Yavaşlatma oranı (%) önceki oturumdan ya da varsayılandan takılı mı kalıyor?
   - Form açılımı (tekrar, D.S.) süreleri iki kez sayıyor mu?
   - OMR'de ölçü süreleri yanlış mı ("tam sus 4 çeyrek" türü)?
   - Zaman esnetmede örnekleme hızı uyuşmazlığı var mı (44,1 ↔ 48 kHz)?
3. **Kural:** Kayıt eklenmiş eserde varsayılan "Orijinal tempo, %100" olsun. Ekranda hangi tempo ve hızda çalındığı açıkça yazsın.
4. **Test:** Kızılcıklar ve Bisiklet'te kayıt süresi ile uygulamanın %100 çalma süresi ±%1 içinde eşleşsin. Emülatörde Dinle, gerçek zamanla ölçülsün.

### C: Hoparlör → "Eşliksiz söyle" (alt ajan 2)
**Dosyalar:** Söyleme ekranı ve oturum akışı (Android `ui/practice*`, web `practice*`), hoparlör bayrağı, metinler, `HOPARLOR.md`. Ses motorunun iç yapısına dokunma; yalnız mevcut API'yi kullan.

1. **K-024:** Hoparlörle puanlama kapatılıyor. Hoparlör modu kodu deneysel bayrağa alınır, arayüzden kalkar.
2. Kulaklık takılı değilse "Söyle" iki seçenek sunsun:
   - (a) `Kulaklık tak`
   - (b) `Eşliksiz söyle`: Başlangıç notası (istenirse akor) çalınır, sonra uygulama **tamamen susar**. Tempo ekranda görsel vuruşla (yanıp sönen nokta/çizgi) verilir; hiç ses çıkmaz. Korist dinlenir ve normal puanlanır.
3. Kulaklık algılama kalibrasyondan geliyor; belirsizse kullanıcıya sor.
4. Android ve web. Emülatörde eşliksiz mod + enjekte sesle uçtan uca test; Playwright testi.

### D: KVKK onayı + metinler + belgeler (alt ajan 3)
**Dosyalar:** web açılış onayı (web/ altında yalnız onay bileşeni ve gizlilik), `docs/` (KORISTLER-ICIN, EKREM-KILAVUZU, GIZLILIK-PLANI, PUANLAMA, HOPARLOR, UYUM), Yenilikler metni.

1. §0.1'deki KVKK onayı ve Playwright testi.
2. A, B ve C'den gelen değişiklikleri kılavuzlara ve Yenilikler'e işle: ±25 varsayılan, eşliksiz söyle, hoparlörle puan yok, tempo göstergesi.
3. Bütün yeni metinler humanizer ve TASARIM §3'ten geçsin; uyum kontrolü yeşil olsun.

---

## 2. Hız kuralları
- **Ölçüm:** Ara denemelerde yalnızca Kızılcıklar (3 kayıt) + Bisiklet bas, önbellekli. Tam `tam_olcum.sh` yalnız birleştirmeden önce bir kez.
- **CI:** Commit'leri toplu gönder, CI'ı bekleme, başka işe geç; kırmızı olursa dön.
- **Hatırlatıcı:** Kullanım limitine yaklaşırsan "PROGRESS.md'yi oku, Görev 4'e devam et" hatırlatıcısını kur. PROGRESS.md'yi her alt ajan birleştirmesinden sonra güncelle.
- **Takılma:** Bir sorun 3 denemede çözülmezse ENGEL yaz, kanıtla raporla ve devam et.

## 3. Definition of Done (v2.5)

| # | Ölçüt | Hedef |
|---|---|---|
| 1 | Varsayılan tolerans | ±25 cent, nota düzeyinde merkez perde; ≥ 80 c hiçbir ayarda yeşil değil |
| 2 | Doğru söylenmiş kayıtlarda haksız ceza (±25, doğrulanmış notalar) | ≤ %2 (Kızılcıklar ve Bisiklet ayrı) |
| 3 | Hata yakalama (≥ 80 c) | ≥ %99 (ölçüt değişmez) |
| 4 | Bölünmüş nota | Bağlı ve aynı perdeli legato notalar tek; önce/sonra sayısı raporlu |
| 5 | Tempo / hız | Kayıt ile %100 çalma süresi ±%1; kayıtlı eserde varsayılan "Orijinal tempo, %100", ekranda görünür |
| 6 | Hoparlör | Puanlama kapalı; "Eşliksiz söyle" Android ve web'de çalışıyor ve test ediliyor |
| 7 | KVKK onayı | Web'de çalışıyor ve test ediliyor |
| 8 | Sürüm | Uyum + testler yeşil → PR → main → v2.5 imzalı APK + web yayını + Pages duman testi |

## 4. Son rapor (Ekrem'e, en fazla 10 satır, sade Türkçe)
- "Yavaş" sorununun nedeni ve çözümü
- "Notayı bölme" sorununun nedeni ve çözümü
- Kızılcıklar önce/sonra puanı
- Kulaklık olmadan nasıl çalışılır
- APK ve web linki
- Hâlâ tutmayan bir şey varsa o
