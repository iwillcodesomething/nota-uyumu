# Devir notu

Yalnız son özet, takvim ve açık işler (Ekrem 07.12 hafıza diyeti). Eski devir notları `docs/hafiza/arsiv/`;
kararlar/yasaklar/ilerleme için önce `docs/hafiza/DIZIN-*.md`, tam metin gerektiğinde grep. Son güncelleme: 15.12.2026 gece İstanbul.

## EKREM İÇİN ÖZET — 15.12 gece: K-128 ve K-129 (sessizken uğultu kırmızısı)

1. K-124 testi düzeltmesi PR #29'a, K-126 PR #30 olarak gönderildi; deneme.571 çıktı (Ekrem'in S25+ testi bekleniyor).
2. K-127 (yalnız düzlük) held-out'ta vibratosuz doğru notada 1 kırmızı yaptı, geri alındı (Y-247).
3. K-128: düzlük + şebeke frekansı katı. Held-out 801–805: sus + uğultu kırmızı 136–156/246 → 0, doğru söyleyişte kare
   atılmadı, yanlış yakalama aynı; `CanliNotaSayaciTest` 21/21. Dal k127-canli-hiz (k126 üstünde), gönderilmedi.
4. K-129: uğultunun perdesi 5 sn hatırlanıyor; kulaklıkta öbür parti çalarken kalan uğultu kırmızısı held-out'ta
   7–8/245 → 0. Dal k127-canli-hiz, gönderilmedi. Sıradaki: kısık (pp) notalar gri.

## EKREM İÇİN ÖZET — 14.12 akşam: K-126 (hızlı notada canlı kırmızı)

1. K-124 gönderildi (PR #29, deneme.569; yerel ön denetim Ekrem'in açık onayıyla atlandı).
2. K-126: 0,2 sn'den kısa notada canlı renk kırmızı yerine gri. Held-out (20–23): doğru söyleyişte kırmızı 13/217 → 4/217,
   uzun yanlış yakalama aynı (13/15), komşu kırmızı 8 → 3/48. Ödün: çok kısa yanlış nota canlıda kırmızı olmaz.
   Dal k126-canli-kisa-birim (k124-kapi-sozlu üstünde), gönderilmedi: yerel ön denetimi atlamak için Ekrem'in yeni açık
   onayı gerekir.
3. Sıradaki: canlı ölçerin hızlı geçişte gecikmesi (SwiftF0 penceresi, `CanliKayma`); yeni held-out kümesi gerekir.

## EKREM İÇİN ÖZET — 14.12: K-124 (arka plan uyarısı) ve K-125 (hızlı geçiş)

1. K-123 gönderildi (PR #28, deneme.567).
2. Ekrem (S25+, kulaklık, sessiz oda, 150 vuruş/dk sözlü parça): "arka planda konuşma vardı; puan verilmedi". Neden
   (sentetik): kapı ünsüzlü hızlı heceleri konuşma sanıyor. K-124: söyleyiş yazılı ezgiyi notadan notaya izliyorsa kapının
   kapattığı kare geri gelir. Held-out: puansız kayıt 2/8 → 0/8, kabul %62 → %98; konuşma testlerinde zarar yok.
   Dal k124-kapi-sozlu (k120-canli-vibrato üstünde). Göndermek yerel ön denetimin atlanmasını gerektiriyor; Ekrem'in onayı.
3. K-125: hızlı sözlü söyleyişte canlı renk doğru söyleyişin %7–10'unu kırmızı yapıyor. Renk kuralı adayı held-out'ta
   tutmadı, geri alındı (Y-246; held-out 10–13 harcandı, sonraki 20–23). Sıradaki iş canlı ölçerin hızlı geçişte gecikmesi
   ve yumuşatması (SwiftF0 akışı, 1024 pencere, `CanliKayma`). Sonuç ekranı bu senaryoda doğru sayıyor.

## EKREM İÇİN ÖZET — 13.12: K-123 (susarken eşlik sızıntısı)

1. Bulgu: canlı renk testleri eski YIN zincirini ölçüyordu; uygulamanın varsayılanı SwiftF0 zinciri. Onda susarken
   kulaklıktan sızan öbür parti notaların %80–90'ını kırmızı yapıyor (deneme.563 ve 565'te de). K-120 bu zincirde de tutuyor.
2. K-123: kısık, hedeften uzak ve o anda çalan eşlik notasının perdesindeki kare renge sayılmaz. Held-out'ta sızıntı
   kırmızısı SwiftF0 200–215 → 1–24 / 254 nota, YIN 29–37 → 0–10; doğru, yanlış ve kısık söyleyişte değişiklik yok.
   Sıfır ölçütü tutmadı; iyileştirdiği için kaldı. Held-out 601–605 harcandı.
3. Açık: rms 0,003 sızıntının tepeleri kısık söyleyişle aynı düzeyde. SwiftF0 zincirinde bant sınırlı gürültüde birkaç
   kümede birer nota ve 50 Hz uğultuda notaların çoğu kırmızı (YIN'de 0). Yeni aday için yeni held-out kümeleri gerekir.
4. Dal k120-canli-vibrato (PR #28) üstünde; göndermek yerel ön denetimin atlanmasını gerektiriyor (bulutta Android
   derlemesi koşmuyor), bunun için Ekrem'in onayı gerekiyor. main'e "birleştir" olmadan gitmez.

## EKREM İÇİN ÖZET — 13.12: K-120 (canlı renkte vibrato)

1. K-120: vibratolu doğru söyleyişte Söyle ekranında kırmızı nota held-out'ta %30,5 → %4,9 (12/246); sessizlikte 0,
   yanlış uzun nota 40/40 kırmızı. Renk notanın oktava katlanmış merkez sapmasından (sonuç ekranıyla aynı ölçek).
2. Susarken eşlik sızıntısı: K-121 ve K-122 adayları dev'de tutmadı (Y-244, Y-245); held-out 601–605 harcanmadı, sıradaki
   aday için kullanılabilir. S25+ denemesi (eşlik kulaklıkta, korist susuyor) gerçek düzeyi gösterecek.
3. Dal k120-canli-vibrato, taslak PR (#27'nin üstüne); main'e Ekrem'in "birleştir"i olmadan gitmez.

## EKREM İÇİN ÖZET — 13.12: K-119 (5.562 S25+ bildirimi)

1. PR #15–#26 main'e birleşti; imzalı Nota Uyumu 5.562 (koşu 562) yayında.
2. Ekrem: hiç ses çıkarmayınca da Söyle'de notalar kırmızıya dönüyor. Kök neden canlı renk sayacının sessiz kareyi yanlış
   sayması (kulaklık değil). K-119 (`CanliNotaSayaci`): ses yokken nota gri; dev ve held-out'ta dört sessizlik türünde 0
   kırmızı. Rengi merkez sapmadan vermek tutmadı (Y-243).
3. Sıradaki aday: canlı renkte doğru söyleyişte %11–33 kırmızı ve susarken öbür partinin kısık sızıntısında kırmızı
   (docs/olcumler/k119-canli-renk-onkayit.md "Sonuç"). Yeni held-out tohumlarıyla.

## EKREM İÇİN ÖZET — koro sürümü 2. tur (12.12): K-114…K-118

1. K-114: hızlı geçişte yanlış notayı yakalama %87,5 → %93,8 (held-out %84,4 → %93,8); kabul, gri, taşma değişmedi.
   Birimde doğru söylenen ikinci uzun nota yanlışı örtüyordu; artık yeni birim başlatıyor (`UzunAyriBirimTest`).
2. K-115: ekranlar korist gözüyle denetlendi. Cihaz kontrolü "siz" → "sen"; Söyle sonucunda gri notalar tek kutuda,
   neden varsa nedenle; dokunma hedefi ve kontrast sorunu yok.
3. `docs/KOROYA-SUNUM.md`: şefe tanıtım paragrafı, gruba duyuru, provada 5 dk gösterim, sık sorulanlar.
4. K-116/K-117: kısık (pp) söyleyişte gri ölçüldü (dinamik %17,4, −20 dB kayıtta %43,9; ses türü kapısı mutlak düzeye
   duyarlı). İki ön-kayıtlı aday tutmadı (Y-241, Y-242); en yakını (tepe zarfı) dinamikte %6,6, −20 dB'de %3,9. K-118:
   sonuç metni "başka sesler" yerine "net ayırt edilemedi" + "daha gür söyle".
5. Açık: pil ve kapalı uygulama S25+'ta; Kontrol/Çalış sonuç başlığı biçimi farklı (bilerek); kısık söyleyişte gri.

## EKREM İÇİN ÖZET — koro sürümü (12.12): taslak PR #17–#23

1. K-106: iPhone WebKit testindeki yarış kökten düzeltildi (PR #16; #496 kırmızı → #498 yeşil, deneme.497).
2. K-107 (PR #17): `PuanlamaKabulTest` sentetik insan sesiyle dört partide kabul %98,1, yakalama %96,9, gri %1,6; taşma
   %3,9 → %0,8 (kısa üye kendi karelerine göre). CI'da her PR'da tablo ve gerileme tabanı.
3. K-108 (PR #18): ilk açılış tanıtımı, mikrofon reddinde "Ayarları aç", bildirim reddi iletisi.
4. K-109 (PR #19): Kontrol'de sessiz kayıt iletisi.
5. K-110 (PR #20): emülatörde 30 dk Söyle bellek testi; `docs/S25-DENEME.md` 5 dk S25+ denemesi.
6. K-111 (PR #21): sürüm notu, korist belgesi (Kontrol ve zor ölçü), `docs/DURUM.md`, yol haritası.
7. K-112 (PR #22): `KoroAkisiTest` PDF → Dinle → Söyle → pes ölçü kırmızı + "pes" ipucu → yeniden çalış; emülatörde yeşil.
8. K-113 (PR #23): hızlı geçişte kaçan yanlış notalar için ön-kayıtlı yöntem held-out'ta etkisiz, açılmadı (Y-240).
9. Emülatör: 30 dk Söyle PSS tepe 291 MB, 5. dk'dan sona +39 MB (cihaz-testi #90).
10. K-108 `TanitimTest` CI'daki tam birim koşusunda AppNotIdleException veriyordu (K-108…K-113 APK'ları çıkmadı); test
    elle ilerleyen saate geçti, zincir yeniden itildi (`docs/SKILLS.md` 12.12 kaydı).
11. Terim: Ekrem 12.12'de "bölüm kalsın" dedi. Açık: hızlı geçişte yakalama %87,5; imzalı sürüm Ekrem'in main
    birleştirme onayından sonra; pil ve kapalı uygulama S25+'ta (`docs/S25-DENEME.md`).

## EKREM İÇİN ÖZET — v7 P4–P6 taslak PR #16 (11.12): atlama ipucu, Önce dinle, Bugünün çalışması

1. K-104: zor yerdeki sapan notaların çoğu geniş bir atlamadan (≥ tam dörtlü) sonra geliyorsa ipucu aralığın adını söyler.
2. K-105: çalışma planındaki döngünün ortalaması %60'ın altındaysa "Önce dinle" düğmesi partiyi o ölçülerde çalar.
3. K-106: kitaplıkta "Bugünün çalışması": son 14 günün geçmişinden eserler arası en zayıf kalıcı döngü, tek dokunuşla açılır.
4. Ara APK'lar: v5.0.0-deneme.491 (K-104), .492 (K-105), .493 (K-106). PR #16'nın tabanı k103 (zincir #15'in devamı).
5. S25+'ta dene: `docs/CIHAZ-TESTI-20DK.md` §1b.
6. Veri ya da ölçüm isteyen, bu turda yapılmayanlar: giriş gecikmesi ve uzun notada düşme ipucu (K-103), OMR fermatasını
   hizalamada kullanmak, şarkı sözü okuma (telefonda Tesseract yok), dinamikler, eşlikli kayıtta haksız kırmızı, Bas'ta
   eşlik uyarısı, S25+ gecikmesi, K-082 gerçek kayıt ölçümleri, OMR bağ çıktısı (homr modelleri bulut oturumunda yok).

## EKREM İÇİN ÖZET — K-089 taslak PR (11.12): doğru söyleneni hata sayma

1. Neden: Söyle'de kayıt eser zamanına sabit 120 ms gecikmeyle konuyor; kulaklık (özellikle Bluetooth) ya da korist
   bundan geç kalınca hızlı notalarda doğru notalar kırmızı oluyordu. Eşliksizde tempo kayması da aynı etkiyi yapıyordu.
   Ayrıca kısa notalar uzun bir zincir kurup yanlış notayı gizliyor, kırmızıyı komşu notalara taşıyordu.
2. Çözüm: `ZamanKaymasi` (kaymayı perde izinden kestirip geri alır) + kısa nota zincirinin sınırı (`zincirSinirli`).
3. Benzetim: haksız kırmızı gecikmede %4–41 → %0, tempo kaymasında %28–53 → %1–2; hızlı notada hata yakalama %50–61 → %90–94.
4. AÇIK: gerçek kayıt ölçümü (testdata-ozel, A2, tam gerileme) yapılmadı; merge'den önce koşulmalı (K-087).
5. S25+'ta dene: kulaklıkla (varsa Bluetooth da) bildiğin hızlı bir pasajı doğru söyle → doğru notalar kırmızı olmamalı;
   bir notayı bilerek yarım ses pes söyle → o nota kırmızı, komşuları değil; eşliksizde biraz yavaşlayarak söyle → kırmızı yağmuru olmamalı.

## EKREM İÇİN ÖZET — v5.0 (K-087, 08.12)

1. Açıldı (varsayılan, Android + web): D canlı gösterge (Söyle) ve Kontrol A1E+A2E (eşliksiz kayıtta haksız hata azaltma).
2. Önce → sonra: canlı yanıp sönme gerçek 70,9 → 1,5/dk; Kontrol eşliksiz haksız %2,5 → %0,6; yakalama aynı (tam gerileme yeşil).
3. Çıkarıldı: O1 k3 (A2 ürün denkliği bozuldu). İki bekleyen karar "öneri kabul" (K-088); eşlikli gri gösterim v5.0 sonrası.
4. v5 test kümesi (bir kez): eşliksiz haksız %0,6, kulaklık %1,4, susarken puanlanan 0; açık: eşliksiz yakalama %95,2 < %99.
5. S25+'ta dene: Söyle'de bir parçayı söyle; renk titremeden mi geliyor, ~0,5 sn gecikme rahatsız ediyor mu, pil/ısı nasıl.
6. Kontrol'de kulaklıksız (eşliksiz) kendi kaydını yükle; doğru notalar kırmızı mı, bilerek yanlış söylediğin nota yakalanıyor mu.
Varsayımlar: "hata yakalama" kesin sonuç sayıldı; web D yalnız sentetikte ölçüldü; yeniden üretilen Kontrol külliyatı sha256 ile doğrulanamadı.

## ESKİ: EKREM'İN KARARI GEREKİYOR (07.12) — kapandı: canlı gösterge K-087 ile açıldı; eşlikli gösterim ve göreli perde K-088 "öneri kabul"

**Yeni canlı gösterge varsayılan olsun mu?** Ölçüt (≤ 1 kırmızı/dk) tutmadı ama yanıp sönme 70 → 3,3/dk (sentetik),
71 → 1,5/dk (gerçek) indi; bedeli yarım saniye gecikme ve kısa hata notalarının canlıda kırmızı olmaması. **Öneri:**
deneysel anahtarla kalsın; S25+'ta G1–G5 adımlarından (gecikme, işlem yükü, his) sonra karar.

**Eşlikli kayıtta ölçülemeyen notalar nasıl gösterilsin?** (K-082 M, 07.12) Söyle'de eşlikli kayıtta doğru söylenen
notaların %11,2'si haksız kırmızı (eşliksizde %3,7); M teşhisi: bunların 53/99'unda ölçer EŞLİĞİN sesini ölçüyor. Ölçer
düzeyinde denenen yöntemler (A, B, P, O, M) tutmadı: eşliğin iç sesi şarkıcıdan daha sürekli, hedefe bakmadan ayırmak
gerçek hataları da gizliyor. **Öneri:** Kontrol'deki çok perdeli kare işaretiyle eşlik baskın notalar kırmızı yerine gri
("eşlik yüzünden güvenle ölçülemedi") gösterilsin; ön-kayıtla ölçülür, gri ≤ %10 sınırı korunur, aşarsa "kulaklık tak"
iletisi. Seçenek: hiçbir şey değiştirmemek (eşlikli Söyle'de haksız kırmızı sürer). Karar bekleyen iş durur, diğerleri sürer.

**Eşliksizde şarkıcının kendi akortuna uyan ama yazılıdan 60–100 c sapan nota kırmızı olsun mu?** (K-082 C, 08.12)
C (akort kayması) gerçek Kızılcıklar Bass'ta haksız kırmızıyı %9,2 → %4,6 indiriyor (14 kısa nota sarıya geçiyor, yeni
kırmızı yok) ama aynı mekanizma bütün parçayı yarım ses pes söyleyeni gerçek kayıtta kısmen affediyor (−100 c'de yeşil
+2,0 puan) → ön-kayıt kuralıyla TUTMADI (Y-210…Y-213). **Öneri:** önce Kızılcıklar Bass'taki 14 notayı dinle (liste:
`k082-C-sonuc.md`); "doğru" dersen göreli perde esas alınır ve C2b dış yarıda bir kez koşulur; "tiz" dersen C kapanır.

## EKREM İÇİN ÖZET — önizleme: yeni canlı gösterge (K-082 D, 07.12)

1. Önce: doğru söylerken canlı gösterge dakikada 70–150 kez kırmızı yanıp sönüyordu.
2. Sonra (anahtar açıkken): dışarıda tutulan yarıda sentetik 3,3/dk (Bas 8,1), gerçek kayıt 1,5/dk (Bas 0,4). Hedef ≤ 1/dk TUTMADI.
3. Uzun (≥ 400 ms) hata notasını gösterme %89,5 → %86,4; oktav %90,9 → %100; kırmızı ≈ 0,5 sn geç yanar; kısa hatalar yalnız sonuçta.
4. Canlıda kırmızı olup sonuçta kırmızı olmayan doğru nota: %57–60 → %2–3. Kesin sonuç (Söyle sonucu) değişmedi.
5. Varsayılan KAPALI: Eser → ayarlar → Gelişmiş → "Deneysel: yeni canlı gösterge". Web'de henüz yok.
6. Telefonda yetişip yetişmediği ölçülmedi; anahtar oturum sonunda gecikme ve işlem yükünü gösterir.

**S25+ adımları (CIHAZ-KONTROL G):** (1) anahtarı aç; (2) kulaklıkla bildiğin eseri 1 dk normal söyle: kırmızı çok seyrek
olmalı; (3) bir notayı bilerek yarım ses pes ve uzun söyle: ≈ 0,5 sn'de kırmızı; (4) sonucu gör; (5) Gelişmiş'teki
"Son oturum: gecikme … ms, işlem yükü %…" satırını bildir. **Tarih:** v5.0 iyimser 11.12, kötümser 13.12 (değişmedi).

Ayrıntı: `docs/olcumler/k082-D-sonuc.md`, ön-kayıt + EK 1–3 `docs/olcumler/k082-D-onkayit.md`. YASAKLI: Y-150…Y-152.

**K-082 öbür yöntemler (07.12 08:50 UTC):** K (Kontrol eşlik kapısı) tutmadı, Y-170…Y-174; kök neden: gerçek "kendi ses"
kayıtlarında başka ses / alt oktav tepeleri var (etiket şüpheli) → Ekrem'den: hangi kayıt gerçekten kulaklıkla/eşliksiz,
ya da koşulu bilinen 2–3 + 2–3 yeni kayıt. B (zaman penceresi) ara sonucu: tutmadı (rapor bekleniyor). A (algısal perde),
P (perde kestirimi), O (oktav kararı) ve OSMD porte alt ajanlarda sürüyor (limit 06:40–08:30 UTC arası durdurdu, yeniden
başlatıldı). 09:35 UTC: porte bitti (yukarıdaki karar); C (akort) alt ajanda başladı (Y-210…); E (bas) P bitince (örtüşüyor). Ölçüm düzeltmesi: insan-dogrusu-v1'de `KulliyatVeri.planliKesin` kullanılır
(planli fermatalarda 0,1–0,4 sn kaydırıyor).

**Önizleme ÇIKTI: `v5.0.0-deneme.463`** (07.12 15:18 UTC, c59f02f, Releases'ta NotaUyumu.apk). İçinde: yeni canlı
gösterge (deneysel anahtar, varsayılan kapalı), OSMD porte görünümü (K-085), K-082 A/B/P/O bayrakları (hepsi kapalı).
deneme.453'ten beri çıkmamasının nedeni üç CI kırığıydı: web metin denetimi, porte SVG'sinin iPhone'da Bitir'i örtmesi,
Android lint (izin açıklaması D eklemesiyle yerinden kaymıştı). Üçü düzeltildi; testler gevşetilmedi.

## Açık işler (öncelik sırası, Ekrem 07.12 öğle)

1. **D önizlemesi S25+'a:** CI yeşil → `v5.0.0-deneme.N` Releases'ta APK ile doğrula; numarayı bu özete yaz.
2. **Kontrol eşlik kapısı: K2 TUTMADI → gerekçeli ENGEL** (Y-220…Y-222; `docs/olcumler/k082-K2-sonuc.md`). Etiket
   denetimi ölçtü: "kendi ses" sanılan 5 gerçek kaydın 3'ünde öbür partiler gerçekten var (J'entends çok sesli; Kızılcık
   Alto/Soprano'da yabancı tepelerin %88–90'ı öbür partilerde) → kapı orada haklı. Gerçek yanlış alarm 2 Bas kaydında
   (Bisiklet Bass_yeni, Kızılcıklar Bass). En iyi aday S2 (zayıf tepeyi sayma, L25): dış yarıda kendi ses 3/249 → 0/249,
   hoparlör 77/77 korundu; gerçek 2 Bas'ta yine 2/2 → seçilmedi (gerçek kazanır). Koşulu bilinen kayıt gelince ilk aday S2.
3. **A, B, P, O TUTMADI** (birleşti, bayraklar kapalı; Y-160…162, Y-180, Y-190…192, Y-200…201). O1 (kör oktav yalnız
   bölünmüş ölçümde) eğitimde zararsız + 8 nota düzeldi, dışta örnek yok → kapalı; varsayılan için A2 + unison kaydı gerek.
   ORTAK BULGU: haksız kırmızı ÖLÇER katmanında — eşlikli kayıtta eşliğin perdesi (eşlikli %11,2, eşliksiz %3,7) ve gerçek
   Bas (%9,2, gri %15,8). Sonraki yöntem bu iki satıra ön-kayıtlı tek iş olmalı (öneri: sentetik eşlikli + Bas dilimi).
3b. **M (ölçer katmanı) TUTMADI → ENGEL** (Y-230…232; `docs/olcumler/k082-M-sonuc.md`). Gerçek Bas sorunu ölçer
   değil: Kızılcıklar Bas 28 haksızın 21'i sınırda TİZ (58–125 c), 19'u < 250 ms; Bisiklet Bas 0. Ekrem'in kulak denetimi açık.
4. C akort kayması TUTMADI (yukarıdaki karar; Y-210…Y-213). Durdurulmuş: B′ (k082-B worktree, ön-kayıt EK 2). E (bas aralığı)
   başlamadı; yukarıdaki ortak bulguyla birleştirilmesi önerilir.
5. Porte (v4.2 §5.1) birleşti (K-085); performans (#110, `docs/olcumler/v42-porte-olcum.md`): ilk çizim ≤ 1 sn tuttu
   (1× 123 ms, 4× 630 ms); 60 fps 1×'te tuttu, 4× yavaşlatmada 51 fps (tutmadı). S25+ WebView ölçümü Ekrem'de.
6. v4.3: bayrak kapalı; K-082 bitmeden yeni tur yok.

## Dikkat

- Ağır iş yalnız `scripts/agir_is.sh` altında (≤ 2); ana oturum push'u `AGIR_IS_BEKLE=0.5` ile. `./gradlew --stop` asla.
- Gönderim kancası çalışırken ana kopyada kod değiştirme/birleştirme yapma (07.12'de yarış derlemeyi düşürdü). Dal silme
  push'u da kancayı tetikler: yalnız silme için `--no-verify` (kod gitmez).
- K-082 ölçümlerinde `KulliyatVeri.planliKesin`; test kümesi kilometre taşı başına bir kez; testdata-ozel asla commit.
- Disk %97 (07.12): birleşmiş worktree'ler silindi; yeni worktree açmadan `df -h` bak.

## Ekrem'den beklenen

- Canlı gösterge varsayılan kararı (S25+ G1–G5 sonrası).
- Kontrol için (K2 ENGEL'ini açar): (1) eşliksiz 2–3 kayıt; (2) çalışma kaydı KULAKLIKTAN çalarken 2–3 kayıt + kulaklık
  türü; (3) aynı kayıt HOPARLÖRDEN çalarken 1–2 kayıt; (4) Bisiklet Bass_yeni ve Kızılcıklar Bass nasıl alındı.
- Uzak dal temizliği: oturum vekili dal silmeyi reddediyor (403, politika). Birleşmiş 24 uzak dal GitHub'dan elle
  silinebilir: `hiz-onbellek hizlandirma-2 k081-kapsam k082-K k082-teshis k082-veri kontrol-cokme-duzelt pdf-okuma
  pr12-duzeltme v42-calisma v43-nota-okuma v5-*` (birleşmiş olanlar; tam liste `git branch -r --merged`). Birleşmemiş 8
  uzak dal (v5-refustu-tur4/8a/8b/yer7/hizalama, v5-sizinti-a/b, hiz-ci) bilerek bırakıldı.
- Tenor ve eşlikli gerçek kayıtlar; "doğru söyledim" kayıtları; zenodo.org ağ izni (açık veri kümeleri için).

## Takvim (İstanbul saati; 06.12 20:30 güncel; K-081 kapsamıyla yeniden kuruldu)

**Kapsam (K-081):** Kontrol yalnız eşliksiz ve kulaklıklı kayıt; referans hoparlördeyken kayıt kapsam dışı. K-076
hizalama/sızıntı/puanlama turları (tur 7, 8a, 8b) durduruldu; bu satırlar takvimden çıktı (~14–20 iş saati).

**Dayanak (gerçek süreler, 06.12):** alt ajan turu duvar saati: hizalama 4,2 sa, puanlama 2,5 sa, sızıntı 1,8 sa, tur 6
2,3 sa, çökme düzeltmesi 2,2 sa, DoD envanteri + kabul testleri 2,0 sa; kuyruk ölçümü 3–16 dk; tam sentetik 126 dk
(CI 21–23 dk). Limit duraklaması günde bir ~5 sa 15 dk (her bitiş tarihine dahil). Paralel alt ajan en çok 5.

| İş | Tahmini iş saati | Dayanak | Bitiş iyimser | Bitiş kötümser |
|---|---|---|---|---|
| Çökme düzeltmesi + DoD kabul testleri birleşti → önizleme | CI 0,75 | CI 440: 45 dk | 06.12 21:30 | 06.12 23:00 |
| K-081 arayüz (anahtar kaldır, not, eşlik iletisi; Android + web) → önizleme | 2–3 | çökme ajanı 2,2 sa | 07.12 10:00 | 07.12 16:00 |
| Yakalama/değ. yok, kulaklık + eşliksiz (teşhis + 2–3 yöntem) | 4–6 + 1 tur | puanlama turu 2,5 sa, tur 6 2,3 sa | 08.12 18:00 | 09.12 18:00 |
| DoD eksikleri (web A/B, mutlak anahtar, kayma grafiği, piyanolu referans, web yeniden kontrol, ekran görüntüleri, hikâye 6) | 20–24 (2 ajan paralel) | envanter ajanının süre tablosu | 08.12 22:00 | 09.12 22:00 |
| **Yakalama karar noktası** (tutmazsa gerekçeli ENGEL önerisi) | — | — | **09.12 18:00** | **09.12 18:00** |
| v5 tam ölçüm (v3, test kümesi bir kez, v4 gerileme, DoD, sürüm notu) | 4–5 | tam sentetik 126 dk + belge | 10.12 12:00 | 11.12 12:00 |
| S25+ cihaz denetimi (Ekrem; CIHAZ-KONTROL §F 30–40 dk) | Ekrem | — | 10.12 | 11.12 |
| **v5.0** | — | — | **10.12 18:00** | **12.12 12:00** |
| v4.2 (Görev 7 §5–6 çalışma ekranı) | 8–12 | X2 17 sa / X4 1,5 sa aralığı | 12.12 | 14.12 |
| v4.3 (Görev 7 §7 nota okuma) | 8–12 | aynı | 13.12 | 15.12 |

Kayma koşulu: yakalama. Kapsam daralınca açık 18 puandan ~9–10 puana indi (kulaklık %89,6, eşliksiz %88,8; hedef
referans ses ≥ %98, nota ≥ %99; değ. yok kulaklıkta %10,4 > %10). 09.12 18:00'de kalan açık ve denenen yöntem sayısıyla
ENGEL önerisi Ekrem'e gider (DoD: "hepsi ✓ ya da gerekçeli ENGEL").

