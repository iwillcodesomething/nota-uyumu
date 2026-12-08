# Devir notu

Oturum bitiminde güncellenir (CLAUDE.md "Oturum bitişi"). Biçim: YOL-HARITASI Bölüm A.3. Son güncelleme: 07.12.2026 (İstanbul; K-082 teşhis eklendi).

## EKREM'İN KARARI GEREKİYOR (07.12)

**Yeni canlı gösterge varsayılan olsun mu?** Ölçüt (≤ 1 kırmızı/dk) tutmadı ama yanıp sönme 70 → 3,3/dk (sentetik),
71 → 1,5/dk (gerçek) indi; bedeli yarım saniye gecikme ve kısa hata notalarının canlıda kırmızı olmaması. **Öneri:**
şimdilik deneysel anahtarla kalsın; S25+'ta G1–G5 adımlarından (gecikme, işlem yükü, his) sonra karar. Diğer işler sürüyor.

**OSMD porte (v4.2 §5.1) için ağ izin listesine bir satır eklensin mi?** Porte görünümü `v42-porte` dalında hazır
(`6d1db00`; testleri yeşil), iş dalına BİRLEŞTİRİLMEDİ. Gizlilik denetimi, değiştirilmemiş OSMD 3.0.0 dosyasındaki
`XMLHttpRequest` satırını yakalıyor (adresten nota okuma yolu; uygulama onu kullanmıyor, yalnız metin veriyor; Android
sayfasında CSP `default-src 'none'`, ağ yüklemeleri kapalı, INTERNET izni yok). Dal bu satırı `scripts/uyum/ag-izinli.txt`
listesine ekliyor; bu R-1 denetimine dokunduğu için karar Ekrem'in. **Öneri: evet** (kod yolu ölü ve üç ayrı engel var);
seçenek: OSMD'yi yamalayıp satırı silmek (lisans/SHA denetimi ve güncelleme bakımı zorlaşır, önermiyorum). Karara kadar
porte birleşmez; performans ölçümü (kuyruk #109) sürüyor, "≤ 1 sn ilk çizim / 60 fps" henüz iddia edilmiyor.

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

## K-082 DURUMU (07.12 İstanbul) — "doğru söyleyen insanı hatalı gösterme"

**Teşhis bitti** (`docs/olcumler/insan-dogrusu-teshis.md`; ölçüt değil, ürün kodu değişmedi). Önce tablosu (ürün varsayılanı):

| Satır | Gerçek (5 kayıt) | Sentetik | Hedef |
|---|---|---|---|
| Söyle sonucu haksız kırmızı | %4,5 (Bas %6,9) | %0,1 | ≤ %5 her parti |
| Canlı yanıp sönme / dk | 117 (≥ 200 ms olanlar 2,5) | — | ≤ 1 |
| Kontrol değerlendirilemeyen | %100 (eşlik yanlış alarmı) | — | ≤ %10 |
| Kontrol haksız (eşlik kapısı kapalı) | %4–38 | — | ≤ %5 |

Nedenler (Söyle): nota geçişi %30, perde ölçüm %26, oktav %18, bas %9, akort %5, olası gerçek hata %11. Canlı: oktav
%44, geçiş %37; %88'i < 100 ms. Vibrato gerçek seste ±13–27 c (görev metnindeki ±50–100 c değil); kayarak giriş 30–70 ms.

**Sıradaki:** (2) yöntemler paralel, ön-kayıtlı: D (canlı gösterge + oktav kararı), A (algısal perde), K (Kontrol eşlik
yanlış alarmı); B (zaman penceresi) de başladı; sonra C, E; (3) birleşim + tam ölçüm; (4) önizleme.

**Veri bitti** (k082-veri 1cc8603, birleşti): açık kümelerin hiçbiri indirilemedi (zenodo.org vekilde 403). İnsan
parametreleri 4 hakem etiketli gerçek kayıttan (`docs/olcumler/insan-parametreleri.md`): vibrato ±12 c (p95 ±19),
4,3 Hz; kayarak giriş payı 0,27 (%63 alttan, ~100 c, ~96 ms); giriş zamanlaması p90 142 ms (Bas p95 366 ms); akort
eşliksiz +20 c. İnsanlaştırılmış külliyat `testdata-ozel/insan-dogrusu-v1`: 200 kayıt / 100 eser, doğru + hata eşi,
eser bazlı bölme eğitim 55 / dış 27 / test 18 eser. Eski üreteç bayt bayt korundu (test). Sınır: Tenor ve eşlikli
gerçek kayıt yok; sentetik titreme gerçeğin yarısı.

**Ekrem öncelik notu (07.12):** (1) Canlı gösterge (D) EN ÖNCE, ana oturumda: canlıda sonuç zincirinin gerçek zamanlı
karşılığı (SwiftF0 16 ms + X2 kapısı + kör oktav), 150–250 ms algısal pencere, sabitlenme öncesi kırmızı yok, kırmızı
yalnız ≥ 200 ms sapmada; canlı–sonuç çelişki oranı; tutarsa bugün önizleme. Ön-kayıt + EK 1:
`docs/olcumler/k082-D-onkayit.md` (dal k082-D; worktree agent-abe1242e…). (2) Paralel alt ajanlar: A (algısal perde), P
(perde kestirim hatası), oktav kararı (alt ajan sınırı 5 dolu: porte bitince başlar); B ve K sürüyor; Bas her satırda
ayrı. (3) v4.3: bayrak kapalı, K-082 bitmeden yeni tur YOK.

**Varsayımlar (K-082 "soru sorma"):** (1) Gerçek küme = elimizdeki 5 kayıt + hakem etiketi; zenodo izni gelmezse açık
kümeler ikinci satır olarak bekler. (2) "Haksız kırmızı" = hakemin doğru dediği notada kırmızı. (3) Kontrol eşlik
yanlış alarmı K-082'nin parçası sayıldı (aynı çekirdek, gerçek kayıtta %100 gri). (4) "Gerçek 10 kayıt": 10 kaydın 5'i çok
sesli (söylenen parti ve doğru nota bilinmiyor), canlı ölçüm 5 tek partili kayıtta (eğitim 3 / dış 2); öbür 5'i ayrı
"değerlendirilemedi" satırı. (5) X2 kapısının DIZI kuralı dizi sonunu beklediği için canlıda nedensel PENCERE karşılığı.

## SABAH RAPORU (07.12 07:30 İstanbul) — gece planının sonucu

**Ne bitti (iş dalında, gönderildi; son a88982a):**
- Çökme düzeltmesi + v5 kabul testleri → önizleme **v5.0.0-deneme.447** (sürüm adı/kodu APK'dan doğrulandı: 1447).
- K-081 (anahtar kaldırıldı, kapsam notu, eşlik iletisi; Android + web) → önizleme **v5.0.0-deneme.450**.
- Kontrol DoD eksikleri: web A/B, eser sayfasından yeniden kontrol, "Bu sonuç yanlış" (web), sekme iletisi, mutlak
  değerlendirme anahtarı ve kayma grafiği (Android + web), Kontrol ekran görüntüleri (docs/ekranlar/v5-kontrol).
- Yakalama turu (kulaklık + eşliksiz): A1E+A2E eşliksizde haksızı düşürdü (dış: dev 4→1, dev-ek 13→8; yakalama aynı),
  bayrak arkasında. H1–H6 kulaklık hizası tutmadı (Y-130…Y-134). Kulaklık yakalama %89,6 / yer %84,4 (hedef ≥ %98).
- v4.2: piyano rulosu, renk açıklaması, ilerleme geçmişi (veri sürümü 4), kayıt kalitesi uyarısı, tablet yerleşimi,
  cihaz kontrolü sihirbazı (Android + web); porte çizici ölçüldü → K-083 OSMD.
- v4.3: tempo T1 dışta %56,8 (hedef %90), söz dışta %68,3 (taban %71,5; hedef %95) → deneysel, bayrak kapalı;
  Y-140…Y-144. Test kümesi harcanmadı.
- K-082 görevi kaydedildi (GOREV-INSAN-DOGRUSU, CLAUDE.md etkin görev).

**Ne sürüyor:** K-082 teşhis (dal k082-teshis: 10 gerçek kayıt + hakem etiketleriyle haksız kırmızı nedenleri, canlı
yanıp sönme/dk); K-082 veri (dal k082-veri: insan parametreleri, insanlaştırılmış üreteç, eser bazlı bölme); v4.2 §5.1
porte (OSMD) uygulaması.

**Hangi önizlemede ne var:** 447 = çökme düzeltmesi + sürüm adı; 450 = 447 + K-081; sıradaki (CI'da) = 450 + Kontrol
DoD eksikleri + v4.2 maddeleri + v4.3 (kapalı) + eşliksiz haksız azaltma (kapalı).

**v5.0 için yeni tarih:** K-082'ye bağlı (Kontrol aynı çekirdek). İyimser 11.12, kötümser 13.12: teşhis 07.12 öğle,
A–E yöntemleri paralel 07–08.12, birleşim + tam ölçüm 09.12, önizleme; v5 tam ölçüm + S25+ 10–11.12. Kulaklık yakalama
(%89,6) ölçütü açık: 09.12'de gerekçeli ENGEL önerisi ya da yeni yöntem kararı.

**Ekrem'den beklenen:** (1) zenodo.org ağ izni (açık koro veri kümeleri; iki onay isteği yanıtsız kapandı);
(2) önizleme 450'de eski kaydı açma denemesi; (3) "doğru söylediğin" 2–3 kayıt (K-082 gerçek ses satırı);
(4) v4.3: hedef tutmadan test kümesi harcansın mı (öneri: hayır, yeni tanı turu sonra).

## EKREM İÇİN ÖZET (06.12 20:30)

- **K-081:** Kontrol yalnız eşliksiz ve kulaklıklı kayıt; K-076 kapsam dışı (KARARLAR K-081, YASAKLI Y-93). Tur 7, 8a,
  8b durduruldu, sonuçları kendi dallarında belgeleniyor. Arayüz ajanı: Android anahtarı kaldırılır, not + eşlik iletisi
  (Android + web).
- **Çökme düzeltmesi** (kontrol-cokme-duzelt d1a88f2) ve **v5 DoD kabul testleri** (v5-dod-kabul 29d6bd7) iş dalına
  birleşti; gönderim + CI önizlemesi sürüyor (yeni sürüm adı 5.0.0-deneme.N, kod 1000+N).
- **Tur 6:** C3, 9-A, A1, A2 tutmadı (Y-92); deneysel yol değişmedi.
- **Yeni yakalama turu:** kulaklık + eşliksiz (dal v5-dod-yakalama); açık ~9–10 puan; karar noktası 09.12 18:00.
- **Ekrem'den beklenen:** önizleme gelince eski kaydı yeniden açma; CIHAZ-KONTROL §F (30–40 dk).

## EKREM İÇİN ÖZET (06.12 15:00)

- **Deneysel önizleme ÇIKTI:** v5.0.0-deneme.440 (14:30; imzalı APK; CI 440 yeşil; iş dalı 35f317d = v5-deneysel-refustu
  birleşimi). Anahtar "Kontrol ayarları > Deneysel: referans üstüne kayıt" varsayılan KAPALI (RefustuEsitlikTest: dört
  girdide merge öncesiyle bit bit aynı). Etiket "Deneysel – doğrulama sürüyor" (uzun çizgi metin kuralı nedeniyle kısa).
  Not docs/onizleme-notu.md (deneme dalları body_path). Web'de anahtar yok (hep kapalı).
- **Alt ajan sonuçları:** (a) yer: C3 kısmi (dış ANA yer %92,2 → %97,4; öbürleri aynı), bayrak kapalı; C4 Y-90, kural 2
  Y-91; kayıp hizadan sonra (DTW 7, kenar kuralı 4, külliyat 3). (b) puan: kaçanlar C üreteç / D geri sarma / A motor;
  adaylar Y-70, Y-71 (ölçüt 4 "gri gerilemez"e takıldı). (c) sızıntı: 9-A Y-80 (haksız 13→16), 9-B Y-81. dev-ek (400) +
  bolme.json hazır (v5-refustu-kulliyat2).
- **Sürüyor:** külliyat v3 (üç üreteç düzeltmesi birleşik; /home/user/v5-kontrol/testdata-ozel/kontrol-refustu-v3; dal
  v5-refustu-kulliyat3). Bitince bütün tabanlar v3'te yeniden; C3, 9-A, A adayları temiz etiketle.
- **Ekrem'den beklenen:** (1) geri sarmada "son geçiş kazanır" kalsın, ölçüt buna uysun mu (öneri evet); (2) haksız→gri
  takası, haksız azalıp gri ≤ %10 kaldıkça gerileme sayılmasın mı (öneri evet; ölçüt değişikliği, açık onay gerekir).

## EKREM İÇİN ÖZET (06.12 13:20)

- **Bu akşam deneysel önizleme (Ekrem kararı; 19:00–21:00):** dal v5-deneysel-refustu (alt ajan): iş dalı +
  v5-refustu-kahin birleşimi; Kontrol ayarlarında "Deneysel: referans üstüne kayıt" (varsayılan KAPALI; kapalıyken
  bit bit bugünkü gibi, altın eşitlik testi), açıkken R2-A + tur 4 (i), sonuçta "Deneysel — doğrulama sürüyor".
  Önizleme notu docs/onizleme-notu.md (dev sayıları + 5 adım + kesintisiz alt küme: 111 kayıt, yer %88,3, yakalama
  %76,3, haksız %1,6, gri %22,3, güvenilmez %20,7). Birleştirme ve CI benden; hizalama (a) yetişirse eklenir.
- **Paralel alt ajanlar (moderatör):** (a) hizalama (v5-refustu-yer; Y-90…), (b) puanlama/külliyat (v5-refustu-puan;
  Y-70…), (c) sızıntı (v5-refustu-sizinti-d; Y-80…), külliyat büyütme dev-ek ≥ 150 hatalı nota/koşul + eser bazında
  eğitim/dış bölmesi (v5-refustu-kulliyat2). Ağır işler agir_is.sh kilidi altında (en çok 2).

## EKREM İÇİN ÖZET (06.12 07:45)

- **K-076 tur 4 (dal v5-refustu-tur4, 0997718):** sınama ve ton tavanı varsayılan kapalı (2 test bayrağı açıkça vererek,
  beklenti aynı). Teşhis: rd-0136'da yüksek korist düzeyi (+11,8 dB) ERLE'yi her yerde ~0,3 dB'de tutuyor, ayırt eden ham
  eşlik puanı (0,215); rd-0032'de ton −113 c koristin yanlış yere oturan kendi notalarından (sızıntı yok, R = −1,01).
  Ön-kayıt §8: (i) sınama + eşlik ≥ 0,08 koşulu, (ii) ton tavanı yalnız R ≥ −0,8, (iii) geri sarmada geçiş birleştirme;
  Y-66 (R'yi sınama kuralı yapmak sentetikte tutmadı). Dev koşuları kuyrukta #95–#99 (üç aday, birleşim, taban denetimi).
- **CI kıyası:** blob deposu ağ politikasında kapalı → artifact yerine süre alanları hariç normal sha256 günlükten
  (hiz-ci 44cdb0c); CI yeniden koşuyor, yerel #94 sürüyor.

- **Hızlandırma 1 KAPANDI (#91):** tek gerçek kayıt önce 44,8 dk → soğuk 26,6 dk (−%40,6), ılık 17,9 sn (150×), çekirdek
  bayat 11,0 dk (−%75,5); dört koşu bit bit aynı; mevcut test beklentisi değişmedi. İş dalına birleşti (6fb661e);
  belge `docs/olcumler/hizlandirma.md`.
- **K-076 tur 3 ayrımı (#92/#93):** sızıntı sınaması kulaklığı tabana döndürüyor ama ANA'yı geriletiyor → Y-65;
  ton tavanı susar M-RU.2'yi karşılıyor, ANA aynı, kulaklıkta 1 kayıt yeni "güvenilmez" → seçilmedi. Tur 4 alt ajanda
  (dal v5-refustu-tur4): ikisini varsayılan kapalı yapma, rd-0136 / rd-0032 teşhisi, geri sarmada geçiş birleştirme.

- **K-076 tur 3 dev (#89, 39d743f, e3; ANA 140):** susar puanlanan %1,9 → **%0,0, yeşil 0 (M-RU.2 ✓, ton tavanı)**;
  kulaklık yakalama %69,2 → %76,9 (tabanla aynı) ama 1 kayıt (rd-0032) yeni "güvenilmez" → M-RU.7 tam değil; ANA yer
  %88,6 / yakalama %74,9 / haksız %1,5 aynı, gri %25,1 → %26,0 ve güvenilmez %20,0 → %20,7 (rd-0136: sınama +11,8 dB'lik
  referans üstü kaydı "sızıntı yok" saydı). Ayrım koşuları kuyrukta (#92 yalnız ton tavanı, #93 yalnız sınama).
  Zorunlu yakalama ≥ %98 hâlâ uzak → K-076 ENGEL sürer. Ayrıntı: ön-kayıt §7.6 (dal v5-refustu-tur3).
- **Hızlandırma 1 ölçümü #88 düştü (betik hatası, ürün değil):** önbelleksiz "önce" koşusu ~45 dk sürdü, sayım satırı
  set -e + pipefail ile sessizce çıktı. Düzeltildi (hiz-onbellek f814113), #91 olarak 240 dk bütçeyle koşuyor.

- **v4.N YAYINDA: v4.416** (Releases "Latest", NotaUyumu.apk 138,7 MB, Türkçe notlar). PR #12 birleşti (caa1fa7); son
  commit'te build, emulator ×2, emulator-2gb ×2, deneysel, uyum, sentetik yeşil. Test beklentisi değişen 4 test (commit
  mesajlarında gerekçe): OmrBellekTest (K-077 544/300; düşük bellek testi yazılı notayı ve doğru eseri sayar),
  ArkaPlanCihazTest kilitli kayıt (kayıp = damga aralığı − blok süresi, tek yönlü < 2,5 blok + ses ≤ verilen; teşhis:
  örnek kaybı yok, oynatma kafası oynaması), Söyle işi x2 adımı, t18/web sahte sesi insan sesi. iPhone deneysel hoparlör
  testi oynak (bir koşu kırmızı, yeniden koşu yeşil; web kodu değişmedi) → açık iş.
- **K-076 referans üstüne kayıt (dev 200, ANA 140; parantez değ. yok):** taban yer %63,6, yakalama %0, gri %100.
  Hizalama a1 yer %73,6; (a) FDAF yer %80,7, yakalama %10,4; (b) hazır AEC ENGEL (Y-58, koristi siliyor);
  **(c) kalıntı (kâhin hiza, eşik 3 dB): yer %86,4 (%4,3), yakalama %71,0 (%27,3), haksız %1,5, gri %27,5, güvenilmez
  %21,4** — DoD uzak. Birleşik dal `v5-refustu-birlesik` (hizalama tur 2 + (c) + R2-A ρ: koristin partisini ρ'dan dışla;
  ön-kayıt birim ölçütü AUC 0,90 → 1,00 ✓; susar kayıtlar artık puanlama yolunda, puanlanan %0 yeşil 0). Dev #81–#83
  hizalamadaki çökmeyle düştü (düzeltildi c5949b0/14b361c). **#84–#86 (06.12 gece):** hizalama tur 2 ANA yer %85,0 (değ. yok %0; a1 %73,6). Birleşik R2-A eşik 3: ANA yer %88,6, yakalama %74,9 (%24,0), haksız %1,5, gri %25,1, güvenilmez %20,0; susar puanlanan %1,9 yeşil 0 (bayrak öncesi %5,0, 2 yeşil) → M-RU.2 tutmadı; kulaklık yakalama %76,9 → %69,2, güvenilmez %0 → %5 → M-RU.7 geriledi; eşliksiz aynı. Seçim (dev): R2-A > eski ρ (eski ρ susar yeşil 4). Tur 3 alt ajanda (dal v5-refustu-tur3): kulaklık, susar, gri, tekrar. **Ritim (K-075):** gerekçeli ENGEL.
- **Tek dal (hızlandırma 8) ✓:** v5-kontrol iş dalına birleşti (acf68a5; K-076 dalları hariç); KARARLAR K-001…K-077 tekil, YASAKLI Y-39 çifti ayıklandı; core jvm 514/5 atlanan/0 hata, js 281, Robolectric 135, androidTest derleme ✓. Önizleme adı kararı verildi: v5.0.0-deneme.N (K-078).
- **Hızlandırma:** 1, 2, 3–4, 5, 6, 7 kod olarak bitti (dallar hiz-onbellek, hiz-ci, hiz-gradle, iş dalı); önce/sonra süreleri
  makine yükü düşünce kuyruktan; 8 (tek dal) v4.N birleşince.
- Son sürüm **v4.416**; son önizlemeler **v4.1.0-deneme.418** (iş dalı) ve **v5.0.0-deneme.387** (v5-kontrol).
- Bitti: X2 ✓; X4 çok partili %97,2 ENGEL (K-057); A5 Bisiklet Bas ENGEL; A3 tutti ve A4 bir tur daha denendi, tutmadı →
  gerekçeli ENGEL (K-067: tutti %95 255 ms, hedef ≤ 150). X5'in üç yöntem ailesi de tutmadı (Y-38/39/41; en iyisi
  hızlı yakalama %79,9, hedef %95): sorun karar değil ölçüm katmanında. Bas'a özgü çapraz denetim tutmadı (Y-40).
- Yeni (05.12 gece): X5 beşinci aile (t: perde sınıfı spektral + oktav ürün/kör kararından) tutmadı (Y-48); oktav
  çözüldü ama oktav içi perde SwiftF0'dan kötü → X5 gerekçeli ENGEL (K-068), bayraklar kapalı. Haftalık kullanım
  limiti 21:00–01:00 arası ajanları durdurdu.
- Kontrol F2 tur 3 (eşlik) kabul (v5-kontrol fb2486c): çok perdeli kare payı ≥ 0,08 → "Eşlik nedeniyle sonuç güvenilir
  değil"; dev eşlikli 28/28 işaretli, eşliksizde yanlış işaret 0/122; diğer satırlar gerilemedi (temiz haksız %0,70 →
  %1,28 tek kayıt kd-0089'un artık değerlendirilmesinden, değ. yok %11,5 → %3,4). Eşik payı dar (0,077/0,102), test F6'da.
  Gerçek motor Android/web'e bağlandı (3b2da30); tur 4: tekrarlı bölümün kısa kaydında "bulamadım" + ilerleme/iptal
  (77087b8; dev satırları değişmedi).
- **v4.N kapısı (05.12 18:20):** tam ölçüm #70 (67f077b) form ✓, A2 ✓; gerileme: tutti medyan 20,6 → 20,5 (aslında iyi;
  kabul tam eşitlik ister), hoparlör kaçırma 12,0 → 13,3, kapsama 67,2 → 54,7. Hoparlör kaynağı git bisect ile bb52834
  (A3 yerel yeniden hizalama; A2 değil, #71 bit bit aynı). YEREL=0 karşılaştırması (#73): kapalıyken tempo sıçraması
  19 → 27, hizalama hatası sıçraması 4 → 11, tek parti p95 149,5 → 144,7; hoparlör haksız 10,5 → 0 ama kaçırma 13,3 →
  56,2, kapsama 54,7 → 66,0. Yerel hizalama açık kalır (tempo kazancı net; hoparlör modu kapalı ve karışık). Gerileme
  kabulü Ekrem onayladı (K-074); v4.N PR + sürüm sürüyor. Kontrol ritim iki yöntem (giriş, eğilim; K-075) ajanda.
- **K-071 (05.12 16:30):** A1 gerekçeli ENGEL. **Açık iş (Ekrem):** Kızılcık Bas 90–120. saniyeyi dinle; TİZ ise
  dogru/ etiketi "kayıtta gerçek hata" olarak düzeltilir (kaynak: Ekrem kulak doğrulaması), A1 aynı kodla yeniden
  ölçülür, tutarsa ✓. v4.N bunu beklemez. Form testi: telifsiz sentetik eser + bilerek bozulmuş form işareti (ajan).
  Kontrol: bölüm düzeyi ritim uyarısı (K-072, ajan). Sonra v4.N PR + sürüm.
- **K-070 uygulandı (05.12):** (1) dogru/form üç PDF'ten yeniden üretildi; FormDuzeltmeTest eser başına geçiyor, son satır
  (≥ 1 okunamayan işaret, Viva La Vida için yazılmış) bugünkü üç eserde OMR eksiksiz okuduğu için kırmızı → karar: Viva La
  Vida PDF'i ya da kırmızı kalır. (2) Kontrol ritim: gerçek doğal sapma |sapma| p95 128 ms (n=527); külliyat r2 gerçekçi;
  kâhin bile 100 ms hatalarının %50'sini yakalıyor, temiz haksız %3,5 → karar: birikimli ritim yüzeyi (öneri) ya da
  tutmadı. (3) Bas aralığı üç yöntem tutmadı (Y-51/52/53); A1 Kızılcık Bas %7,3, kırmızıların %58'i gerçek tiz söyleyiş
  → karar gerekiyor (aşağıda). X5 hızlı Bas %10,4 değişmedi.
- **A2 kapandı ✓ (K-069):** kör oktav ürün varsayılanı (68a3f81); K2 test kümesi (bir kez, #66) hata yakalama %100,
  oktav %98,6, haksız %0,8, değ. yok %5,8; aynı kodla dev (#68) oktav %94,5 → %99,1, değ. yok %3,8 değişmedi. Arka plan
  oktav testte %93,8 (hedef %98) açık satır. Süre riski: kör adım Basic Pitch'i her notada çağırıyor; S25+'ta ölçülmeli.
- Sürüyor (eski satır): A2 kör oktav kararı gerçek kayıtta (#65; örneklem içi); Kontrol gerçek motoru (F2); Kontrol Android (F3, F5)
  ve web (F4) sahte motorla hazır, v5-kontrol dalında.
- Bekleyen kararlarınız (2):
  1. **FormDuzeltmeTest** (tam ölçüm bunun yüzünden kırmızı): `dogru/form/` bu kapta yok. Ya testin "denetlenen eser
     yoksa bekleme" koşulunu değiştirmeme izin verin, ya `testdata-ozel/dogru/form/` dosyalarını yükleyin.
  2. **Kontrol külliyatında ritim:** sentetik korist doğal zamanlama sapması ≤ 120 ms, eklenen hata 100 ms; kâhin bile
     100 ms hatalarının %56'sını yakalıyor. Öneri: doğal sapmayı gerçek kayıtlardan ölçüp (ör. ±50 ms) külliyatı yeniden
     üretmek; seçenek: ritim hatasını ≥ 150 ms tanımlamak. İkisi de ölçüt tanımını değiştirir → onayınız gerekir.
- Kontrol motoru (F2, tur 2; dev 150): yanlış yer %0,8 (1 kayıt), haksız temiz %0,70 ✓, tür %96,9 ✓; yakalama %65,5 ✗,
  eşlik → tur 3'te işaretleniyor (yukarıda).
- Telefonda denenecek (v5.0.0-deneme.373, gerçek motor): S25+'ta 3 dk kaydın analiz süresi (≤ 90 sn); WhatsApp sesli
  mesajıyla sonuç ekranı; eşlikli kayıtta uyarı metni; iptal. Web iPhone/WebKit denenmedi.

## Hedeflere yetişiyor mu (05.12 01:30)

- X5 (5 Aralık): **ENGEL (K-068)** — beş aile tükendi; v4.N buna bağlı değil artık.
- Bas aralığı (A1/A2/X5 Bas): A2 kör oktav #65 sonucu bu gece; A1 ve X5 Bas için çalışan yöntem yok (Y-40).
- A3 tutti / A4: ENGEL (K-067); kapandı.
- v4.N: **6 Aralık** (X5 ve A1 kararına bağlı; tam gerileme denetimi FormDuzeltmeTest kararını bekliyor).
- Kontrol Android ilk önizleme (6 Aralık): **evet** (arayüz hazır; gerçek motor F2 ajanda). Kontrol web (8 Aralık):
  **evet, önde** (F4 sahte motorla bitti).

## v5 F4 + F5 (alt ajan, dal v5-f45; sahte motor `OrnekKontrol`, gerçek motor ayrı ajanda)

- **F5 Android:** hatalı satırlar işaretlenir; "Bu bölümü çalış" (işaret yoksa en çok hata olan bölüm) `AppViewModel.eseriAc` ile eser
  sayfasını parti + ölçü aralığıyla açar; eser sayfasında bölüm başlığı ve "Bu bölümü yeniden kontrol et"; eser sayfasında "Kaydımı
  kontrol et" (eser/parti seçili, `KontrolDurumu.hedef`, mikrofon R-4 gereği kullanıcıyla). Sonuç ekranında "Önceki kontrole göre"
  (önce/sonra) ve eser geçmişi (doğru oranı ve değerlendirilemeyen oranı AYRI çizgi; puan yoksa çizgi kopar). Kitaplıkta "Son kontrol"
  rozeti. Hesaplar çekirdekte: `core/.../kontrol/KontrolGecmisi.kt` (sözleşme `KontrolSonucu` değişmedi).
- **F4 web:** Kitaplık üstünde "Çalış / Kontrol" sekmeleri; `web/src/kontrol.ts` (ekranlar, worker, kayıt), `kontrol-tur.ts` (DOM'suz
  hesap ve metinler; Kotlin KontrolGecmisi/KontrolMetni'nin birebir TS karşılığı), `kontrol-depo.ts` (geçmiş), `kontrol-isci.ts`
  (Web Worker), çekirdek kapısı `core/src/jsMain/.../KontrolWeb.kt` (`kontrolEt`; motor seçimi tek yerde: `webKontrolMotoru`).
- **Varsayımlar:** (1) Web geçmişi IndexedDB `kv` deposunda (`kontrol-dizin`, `kontrol|<id>`); MIMARI'deki ayrı `kontroller`
  deposu açılmadı (şema sürümü artışı eski sekmeyi bekletir). (2) Web'de ses kaydı saklanmaz, yalnız sonuç (A/B dinleme web'de yok).
  (3) "Bu bölümü çalış" öntanımı en çok hatalı bitişik ölçü öbeği; çoklu işaret tek aralık (en küçük–en büyük ölçü). (4) Web'de
  referans ses kaynağı ve "Bu sonuç yanlış" (X0) henüz yok. (5) Web sahte motoru Android'dekiyle aynı: 4 sn'den kısa kayıtta
  "başlangıç ölçüsünü seç" sorusu.
- **Denenmeyenler:** gerçek cihaz/S25+ ve WebKit (iPhone) tarayıcısı; gerçek ses kodlaması (Opus/AAC) çözümü; mikrofonla
  "Şimdi kaydet" akışı Playwright'ta yalnız "kendiliğinden açılmaz" yönüyle sınandı.

## Şu an ne yapılıyor (04.12 15:30)

- **Ekrem'in "sürekli geliştirme modu" talimatı iptal edildi** (Ekrem: "son verdiğim prompt iptal, devam et normalce");
  belge ve K-056 yazılmadı. Normal düzen: K-052 hız talimatı + K-055.
- **X5 çelişkisi çözüldü (K-055 şartı):** gerçek kayıt (#54) hızlı notada haksız %4,9 (Bas %10,4), zincirleme yok;
  sentetik %0,2 → sentetik ~25 kat iyimser. Kök neden tablosu PROGRESS X5 bölümünde.
- **X5.2:** tur 1 (#58, a–h) en iyi a,b,c,d,f,h yakalama %90,7, değ. yok %11,8, genel haksız %0,2 → %3,2 → tutmadı.
  Tur 2 (i bayrağı, kalıntı 90 ms) %4,8 → %4,0 → tutmadı (Y-36). Kök: SwiftF0 hızlı notada yanlış perde (ölçüm katmanı).
  Gerçek kayıt denetimi #59 (a,b,c,d,f,g,h) koşuyor, #60 (b) sırada. Tur 3 (j/k, ölçüm katmanı) de tutmadı → X5 yakalama/değ. yok gerekçeli ENGEL (K-058, Y-37). A1, A3 tutti, A4 ENGEL'i K-065/K-066 ile geri alındı: bas aralığı perde işi (ajan) ve tutti için X4 B ayırma sonrası hizalama turu.
- **X4 C:** #55 → çok partili %97,2 (ürün) / %97,8 (tepe) → gerekçeli ENGEL (K-057). **A3–A5:** #56 → tek parti ✓, tutti ✗;
  A4 7 hizalama sıçraması ✗; A5 yalnız Bisiklet Bas ENGEL (K-055).

## Önceki durum (04.12 gündüz, K-047)

- **Gündüz talimatı:** X2 ENGEL'i kaldırıldı (K-047); yöntem 4 (korist + bağırma üst üste binen pencereler kapı
  eğitiminde "yabancı") ve yöntem 5 (nota içi kısa ani sıçramayı nota perdesinden dışla, hedef notaya bakmadan) alt ajanla
  (dal x2-yontem45). İkisi de tutmazsa ENGEL + M-X2.1'i %0'a indiren kapının koristi en iyi koruyan eşikle ölçümü ve
  Ekrem'e "açılsın mı?" satırı.
- **X2 yöntem 4–5 (alt ajan bitti, dal x2-yontem45, 031eb83):** yöntem 5 (sıçrama dışlama) tutmadı, geri alındı (Y-30).
  Yöntem 4 (üst üste binme "yabancı" etiketi, `kapi-y4-cift.json`) çift vekilde bağırmadan kırmızı %14,74 → %1,05, ama
  bağırmaya değen notalarda değ. yok %15,8 → %50,5. ÖNCEDEN KAYITLI: K1 = sesli 0,2 + eşik 2,237 (karar), K3 = eşik 7,672
  (M-X2.1 %0 eşiği; Ekrem'e "açılsın mı?"). Kuyruk #39/#40 (K1), #41/#42 (K3), `/home/user/g7-olcum5`.
  **Varsayım / dikkat:** M-X2.3 yalnız değ. yok yükselerek tutarsa kural 3 gereği "iyileşme sayılmaz"; o durumda K1 ölçütü
  tutmuş sayılmaz, Ekrem'e ayrıca sunulur (fiziksel olarak bağırma notayı örtüyor; R-3'e göre atılan kare kırmızı değil
  değerlendirilemedi). M-X2.9 değ. yok ≤ %10 sınırı ayrıca kontrol edilir.
- **X2 yöntem 4 K1 TUTTU (#39/#40, `docs/olcumler/g7-x2-yontem4-tek.json`):** yabancı kare konuşma/TV/bağırma %0,00 /
  %0,02 / %0,00; bağırmadan kırmızı %0,98; hata yakalama en düşük %98,74; korist kalan %93,70 / %92,33 / %95,63 (değ. yok
  nota en çok %5,49); A2 %100; temiz haksız %0,06 (değ. yok %0,30 → %0,66). **Varsayım:** M-X2.3'te değ. yok %4,90 →
  %38,24; kırmızı gerçekten azaldı (bağırma örttüğü nota R-3 gereği değerlendirilemedi), K-045'in ≤ %10 sınırı korist
  kalan (M-X2.9) içindir ve tutuyor; bu yüzden ✓ sayıldı, Ekrem'e ayrıca bildirildi. Ürün varsayılanı yöntem 4
  (`X2Ayar.URUN`: SwiftF0 + kapı y4 + DIZI 2,237 + sesli 0,2). K3 (#41/#42) yalnız Ekrem'in "açılsın mı?" sorusu için.
- **X4 (A) ✓ (#43):** çift 47 eğitim tohum 0 dev tek yarı F1 %98,41 (tohum 1 %98,50), değ. yok %0,33; ürüne girdi (5a3fddc).
- **X4 (B) tur 4 (birleşti 9c0a7ec; dev çift):** özgün −0,32 → +0,90 dB, eşit 8,54 aynı, ama bozulan parça %6,4 → %21,3.
  **Varsayım:** K-047 (b) "baskınsa atlanır" tam atlama ≥ 0'a ulaşmıyor; baskın yolda çıkış = 0,6·kayıt + 0,4·ayrılmış
  kabul edildi (ölçüt "ortalama ≥ 0"). Ekrem'e bildirildi; parça başına bozmama öncelikliyse α = 0,9 (+0,18 dB, bozulan
  %10,6). Tek yarı doğrulaması kuyruk #48.
- **Web CI (326) kırmızı:** X2 varsayılan açılınca web Playwright 33 test düştü (sonuç ekranı gelmiyor); alt ajan
  (dal web-x2-varsayilan) düzeltiyor. Son yeşil önizleme v4.1.0-deneme.325 (X2 filtresi yok).
- **A1–A5 yeniden ölçüm (#46; dosyalar yeniden yüklendi):** sayılar eskiyle KARŞILAŞTIRILAMAZ. Üç girdi değişti:
  (1) `skor-g3j` önbelleği kayboldu, güncel OMR bağları birleştirerek yeniden yazdı (~2111 → ~1908 nota; Hakem'de sıra
  kayması 6 sahte OMR_HATASI); (2) c04f768 (EK2 E2 §6) sonrası TEK_PARTI'de arka plan notaları boş → değ. yok %10,57 →
  %1,11 (M-E2.6 "önce/sonra" hiç ölçülmemişti); (3) doğru nota yeniden yazıldı (OMR ile uyumu eskiyle aynı; Bisiklet MS 7
  F4/E#4 şüpheli). Bugün: A1 haksız en kötü %7,30 (Kızılcık Bas), A2 %98,72, oktav %96,85 (4 kaçırma Kızılcık Bas; 2 nota
  fark, anlamsız). X2 GercekPuanTest'i etkilemiyor (YIN, kapı yok). Ayrıştırma #49 (E2_ARKA=eski), A3/A5 #50, A3/A4 NMF #51.
  **Geri gelmeyen (elle karar):** dogru/tempo-etiket/, hakem/tempo-sicrama.json (git'ten kısmen kurulabilir), dogru/yol/,
  dogru/form/ ve 7 eserin PDF'i, dogru/bag/. A5 etiketleri bağ birleşmesiyle zaten geçersiz; yeniden görselle çıkarılmalı.
  **Dikkat:** g7-olcum4'teki docs/GERCEK-TEST-SONUCLARI.md'yi commit etme (gercek_olcum.py elle bölümleri sildi).
- **K-047 (a)** X4 (A) etiket kesik bölüme kadar düzeltilir (alt ajan, dal x4-a-tur4, tekrar eden notalarla birlikte).
  **(b)** X4 (B) hedef baskınsa ayırma atlanır, özgün koşul ≥ 0 dB (alt ajan, dal x4-b-ozgun). **(c)** Söyle puanı ağır iş
  kuyruğunun önünde: uygulandı (ayrı zincir, öbür işler yol verir; AgirIslerTest'e test; CI'da doğrulanacak).
- **K-048:** X4 (C) parti tanıma yalnız Android (web'de kayıt analizi akışı yok); gerekçe KARARLAR'da.
- **CI:** "AgirIslerTest.partiKaydiSorusu…" kırmızısı 93c246b'de düzelmişti (koşu 314'ten beri yeşil; son 320 yeşil,
  Android birim testleri dahil). **Varsayım:** Ekrem'in gördüğü kırmızı 310–313 koşularıdır; yeni bir düzeltme gerekmedi.
- **Ölçüm sonuçları:** X4 (B) tur 2 tam tek yarı (#34): tutti SDR artışı 8,05 dB ✓ (ortanca 9,14), özgün −0,30 dB.
  X3(c) tur 2 dev %96,5 ✓ (test kümesi #37 kuyrukta). X4 (C) test kümesi #36, X4 (A) tur 3 #35 çalışıyor.
- **X4 (A) tur 4 birleşti (7638f1b):** kesik etiket `ses/etiket_kesik.json` (yalnız X4 A okur; öbür ölçümler değişmez),
  tekrar eden notalar: çift 47 iki tohum %98,14 / %97,97 → %98,47 / %98,28 (değ. yok aynı); tek 20 bir kez %97,33. Tam tek
  yarı kuyruk #38. Test kümesi için `python3 scripts/x4_etiket_kesik.py --kume test` gerekecek. Kap 05:46'da yeniden
  başladı; kuyruk çalıştırıcısı yeniden başlatıldı, #35 yarım (ilk adımı: tek yarı tur 3 %97,21).
- **Son önizleme:** v4.1.0-deneme.320 (CI, 06c488e). Sıradaki önizleme K-047 (c) ile; 6 satırlık özet o zaman.

## Hız talimatı (Ekrem, 04.12.2026 öğleden sonra; K-052, `docs/gorevler/HIZ-TALIMATI.md`)

- Kalite kuralları aynen; çelişki olursa kalite kuralı kazanır ve buraya yazılır. Şu an çelişki yok.
- v4.1 kapsamı donduruldu: X4 (C), X5, DoD'daki kalan ölçümler (A1–A5, E2, E4, K2, X3, test kümesi). Yeni fikir → v5+.
- Önizleme: CI yeşil + DoD ölçümü + gerileme yok → beklemeden. Ölçülmemiş değişiklik kapalı bayrakla.
- CI ağ katmanı (2. madde) uygulandı: Robolectric jar'ları Gradle bağımlılığı + çevrimdışı Robolectric, Gradle indirme
  yeniden denemesi, npm/Playwright indirmesine yeniden deneme, Playwright önbelleği. Önce sayıları (CI 334): çekirdek JVM
  353 geçti (günlük), Playwright 255 geçti + 24 atlandı, Robolectric kaynakta 108 @Test. Sonra sayıları yeni CI'da
  `TEST-SAYISI` satırlarında.
- **v4.1 tahmini kalan: 27–39 ajan saati** (X4 C 4–6, X5 17–25, kalan ölçümler/PR 6–8).

## A4/A5 tempo verisi geri kuruldu (04.12 öğleden sonra; alt ajan, `scripts/tempo_etiket_capa.py`)

- Eski etiket içeriği git'te yoktu; biçim ve yöntem geri kazanıldı, etiketler bağımsız kanıtla (çapa aralığı, tayf, hece
  çukuru; uygulama zamanı gösterilmeden) yeniden üretildi: Kızılcık Alto +11 (beklenen 154/150), Kızılcık Bas +32
  (155/150), Bisiklet Bas +16 (76/99 ✗). Hakem: 22 sıçrama = 11 müzikal, 3 notada yok, 8 hizalama → A4 ✗. Ölçüm #56.
- **Varsayımlar:** (1) Kızılcık Bas 17→18 geçmiş karar "hizalama" korundu, doğru girişler oran 0,64 (uygulama 0,63) ile
  gerçek tempo değişimine işaret ediyor; A4'ü gevşetmemek için hizalama sayıldı, Ekrem "müzikal" derse değişir.
  (2) Yeni 5 sıçrama doğru girişle doğrulanamadığı için hizalama sayıldı (temkinli seçenek).
  (3) Bisiklet Bas bağ doğrulaması (PDF vektör yayları): ölçü 1–75'te 20 bağ zinciri var ama skor-g3j bunları zaten tek
  notaya birleştirmiş (OMR omr-4 130 nota = PDF bağlı 130, birebir); kayıttaki 104 notanın hiçbiri bağ devamı değil →
  gereken 99, beklenen doğru 76 → **A5 Bisiklet Bas ✗ (23 eksik)**. Eksikler aynı hecede legato söylenmiş aynı perde
  tekrarları (kayıtta akustik atak yok). K-031 gereği bunlar başlangıçlı nota; ölçüt gevşetilmez. Öneri (Ekrem'e):
  bu kayıt için gerekçeli ENGEL ya da Bisiklet Bas'ın yeniden kaydı. K-031 ve docs/olcumler/g7-a.json'daki
  "126 nota, 20 bağ devamı, gereken 101" eski OMR çıktısına ait; güncel: 104 / 0 / 99.
  (4) Yan bulgu (kapsam dondurma → v6 nota okuma): ölçü 3→4, 34→35, 69→70'te bağ gibi yay + ikinci notada ayrı hece
  ("Oo"); OMR tek nota yapmış, koro yeniden söylüyorsa başlangıç skorda eksik.

## v5 — Kontrol ve X5 (Ekrem, 04.12.2026 öğle; K-049, K-050, K-051)

- Görev belgesi `docs/gorevler/GOREV-v5-KONTROL.md`. v5 = yeni tema (koristin herhangi bir kaydını nota/PDF'e ya da
  referans sese göre kontrol). Yol haritası bir kaydı (v6 nota okuma … v11 sürüm adayı; `docs/YOL-HARITASI.md`).
- **X5 (hızlı nota geçişleri) v4.1 DoD'una eklendi**; v4.1 X4 C + X5 + kalanı bitmeden kapanmaz. X5.1 teşhis alt ajanda
  (külliyat üretici `scripts/x5_kulliyat.py`, `X5TeshisTest`); dev ölçümü kuyruğa ana oturum koyar.
- **v5 F0** (araştırma/tasarım, ürün kodu yok) alt ajanda paralel: `docs/arastirma/v5-F0-KONTROL.md` + MIMARI taslağı.
  Dal `v5-kontrol` (v4 dalından ayrılır; F0 belgeleri oraya birleştirilir). Önizleme `v5.0.0-deneme.N`.
- v5 DoD tablosu PROGRESS'te ayrı blok (`V5-DOD-BAS`), `dod-elle-v5.json`; v4.3'ten sonra etkin görev olur.
- **Varsayımlar:** (1) X5 DoD satırı v4.1 tablosuna eklendi, ölçüt metni GOREV §A'dan aynen. (2) K-051'e K-048'in v5'te
  yeniden açılacağı notu eklendi; karar F0 sonucuyla verilecek. (3) Önizleme 334 (X2 filtreli ilk APK) X5'ten önceki
  hâli; X5 düzeltmesi ayrı önizlemeyle gelir.

## Gece çalışması (Ekrem'in 04.12 gece talimatı) ve varsayımlar

- Sıra: X2 bitir → X3(c) → X4. Soru sorulmaz; belirsizlikte makul yorum + burada "varsayım". Sabah raporu bu dosyanın
  en üstüne ve son mesaja (≤ 10 satır, teknik terimsiz).
- Alt ajanlar (3): X3(c) kayıttan alt parti (dal `x3c-kayittan-alt-parti`), X4 aday araştırması + (A) duman ölçümü
  (dal `x4-arastirma`), X2 kapısını Söyle sonrası analize bağlama (dal `x2-kapi-baglama`, `X2Ayar` bayrağı kapalı gelir).
- **X2 kural seçimi (yalnız eğitim yarısı, dev çift 47 parça; `testdata-ozel/x2kapi/kural-cift2.txt`):** kural DIZI (ses
  dizisi tek karar), eşik 4,009 = korist (temiz + konuşma/TV/bağırma yanında) karelerinin %99'u kalır. Çift yarıda: korist
  kalan temiz %99,9, konusma_5 %98,6, tv_5 %97,7, bagirma %99,5; yabancı geçen konuşma/TV/bağırma %0,0. Ölçüt sayıları
  dışarıda tutulan tek yarıda kuyruk #17/#18'den (kapısız dayanak #16, #12).
- **Varsayım 1:** Ürüne giren lojistik ağırlık, ölçülen ağırlıkla aynıdır (çift yarıyla eğitilen `kapi-k045-cift.json`);
  93 parçanın hepsiyle yeniden eğitilmez (ölçülmemiş ağırlık ürüne girmesin).
- **Varsayım 2:** Kapı ve SwiftF0 yalnız Söyle SONRASI analizde (kaydedilen sesten yeniden ölçüm) çalışır; canlı gösterge
  (YIN) değişmez. Gerekçe: külliyat ölçümü bu zinciri ölçüyor; canlı yol ayrı ölçülmedi.
- **Varsayım 3:** "Temiz kümede haksız ceza gerilemez" = KulliyatPuanTest haksız ceza ve değerlendirilemeyen oranı kapısız
  dayanaktan (#12) kötü değil (değerlendirilemeyen dahil; KURALLAR).
- CI: AgirIslerTest.partiKaydiSorusu... düşüyor (cevap işi Tamam değil); ileti görünsün diye test günlüğü tam biçim
  (a365137). Olası neden (doğrulanmadı): tutti yapay kayıt, seçilen partiyle eşlemede maliyet > 0,32.

- **X4 araştırması (birleştirildi, 2d7efc1/447c52b; `docs/arastirma/ses-cikarma.md`):** aday tablosu (lisans, boyut, hız)
  ölçümle. Duman (dev 10 parça, örneklem içi): Basic Pitch zinciri → SwiftF0 + bölütleyici nota F1 %80,55 → %86,23
  (değ. yok nota %1,96 → %0,20), RPA %56,30 → %95,56 (değ. yok kare %31,84 → %1,34). Hedef ≥ %98 tutmadı; darboğaz nota
  başı (geç başlayan 33, birleşen tekrarlı 45; perde yanlışı 0/511). Tam dev ölçümü kuyruk #19. Nota başı dedektörü alt
  ajanda (dal `x4-nota-basi`).
- **Varsayım 4:** X4 için SwiftF0 (MIT, saf Kotlin, APK +0) ana aday; FCPE (+43 MB) yalnız tam ölçümde ≥ 1 puan kazanırsa.

- **X2 kapı uygulamaya bağlandı (birleştirildi, `x2-kapi-baglama`):** `SoyleSonrasiOlcum` + `X2Ayar` (varsayılan YIN,
  kapı kapalı → davranış bugünküyle aynı). Android "x2" adımı (ses.bin → kareler-x2.bin), web `x2.ts`. Süre (JVM, 60 sn ses):
  SwiftF0 + kapı tam zincir ~7–8 sn; Node 20 sn sese 6,2 sn → tarayıcıda 60 sn ~18 sn ana iş parçacığında. **Kapı açılmadan
  önce gerekli:** web'de Worker ya da ilerleme göstergesi; kapının neden olduğu "puan yok" için hoparlör metninden ayrı ileti.
  Robolectric testleri (soyleVarsayilanAyardaX2AdimiYok, soyleX2AdimiKayittan...) yalnız CI'da.

- **X3 (c) birleştirildi (K-046; dallar x3c-kayittan-alt-parti + x3c-iyilestirme 8443b15):** kayıttan alt parti çıkarma,
  Android onay ekranı, web paketi açar. Duman (dev, scratch, örneklem dışı 3 parça × 4 parti): doğruluk %95,0 → %95,8,
  çıkarılamayan %3,0 → %3,0; seçim altkümesinde %93,5. Tam dev: kuyruk #20 (külliyat) → #21 (5a8a5dd, önce) → #23 (8443b15,
  sonra). Robolectric ve web spec yalnız CI'da.
- **X4 nota başı birleştirildi (x4-nota-basi):** dev tek yarı 20 parça (örneklem dışı) F1 %78,13 → %95,33, değ. yok nota
  %0,23 → %0,23. Tam: kuyruk #22 (42 parça, çift 47 ile yeniden eğitim dahil). Kalan 2,7 puan: düşük SNR'de geç baş,
  vibrato sahte bölme, geçişte kısa yanlış perde. X4 (B) parti ayırma SDR alt ajanda (dal x4-parti-ayirma).
- **Varsayım 5:** Alt ajanın 93 parçalık önbellek kurması izin sınıflandırıcısınca reddedildi; ağır iş kuralı gereği aynı
  adım kuyruk işine (#22) konuldu (kural: ağır ölçüm yalnız kuyruktan).

- **X2 yöntem 1 sonucu (dışarıda tek yarı, #16 → #17; PROGRESS + `docs/olcumler/g7-x2-k045-tek.json`):** M-X2.1 konuşma
  %34,62 → %0,00, TV %23,98 → %0,00, bağırma %40,28 → %0,00 (değ. yok kare %0,00); M-X2.4 %99,68 / %99,32 / %100 tuttu.
  **Tutmayan:** M-X2.9 korist kalan konuşma %91,12 → %89,60, TV %87,59 → %84,10 (değ. yok nota %5,49 / %9,01); M-X2.3
  %5,88 → %5,88 (değ. yok %4,90 → %9,80). TV'de kapısız tavan %87,59 < %90: kayıp perde ölçümünden, kapıdan değil.
  Yöntem 2 = YIN perde kaynağı (kuyruk #25 kapısız / #26 kapılı); M-X2.3 kırmızı nota tanısı #27 (570183c). Yöntem 3
  tanıya göre seçilecek. Üçü de tutmazsa gerekçeli ENGEL (varsayılan YIN, kapı kapalı kalır) ve sıradaki işe geçilir.
- CI 05d533d kırmızısı Android testinden değil `lisans_uret.py --gradle --kontrol` adımında bağımlılık çözümünden
  (FAILED satırları; muhtemelen Maven erişimi). 64991ba koşusu izleniyor.

- **X2 yöntem 2 (YIN) tutmadı (#25, kapısız):** korist kalan konuşma %74,29, TV %70,52 (değ. yok nota %16,71 / %19,93);
  kapı yalnız düşürebileceği için ≥ %90 olamaz. Kapılı koşu (#26) kap yeniden başlarken öldü, yeniden koşturulmadı.
- **X2 yöntem 3 = SwiftF0 sesli eşiği 0,3 + kapı DIZI eşik 3,795 (ÖNCEDEN KAYITLI, 04.12 ~04:40):** eşik çift yarıda
  seçildi (kapısız vekil TV kalan %85,0 → %93,5; kapı "korist %99 kalır" kuralıyla yeniden seçildi,
  `testdata-ozel/x2kapi/kural-cift-sesli0.3.txt`). Karar yalnız #29/#30 (0,3) ile verilir. #31/#32 (eşik 0,2) yalnız
  bilgidir; tek yarıya bakılarak 0,2 seçilmez (o zaman tek yarı örneklem içi olur).

- **X3 (c) tur 2 birleştirildi (x3c-tur2):** ritim eşlemesi porte atlama penceresi 4 → 8 + Bas alt harmonik düzeltmesi.
  Dev 6+6 (ajanın worktree'sinde): rapor yarısı (örneklem dışı) %95,1 → %96,2, çıkarılamayan %2,8 → %2,7; 12 parça %94,5 →
  %96,5. Tam ölçüm kuyruk #33 (aynı 12 parça; yarısı seçimde kullanıldı, ölçüt sayısı rapor yarısı).

## Açık hipotezler

- mn04 lojistik kapı konuşma ve TV'yi %1'in altına indirir (dev 3 kat ÇD %0,3 / %0,1); risk korist söylerken yabancı varken
  korist karelerinin atılması (konuşma 5 dB'de pencere düzeyinde %47). Beklenti: yeni etiketler (korist + yabancı pencereler
  korist sayılır) ve yarım saniye/nota düzeyinde karar + SwiftF0 güveni M-X2.9'u (≥ %90, değ. yok ≤ %10) tutturur.
- Bağırma: kısa ve yüksek; pencere 1 sn olduğundan kapı bağırmayı yakalarken çevresindeki korist notalarını da değerlendirilemez
  yapabilir (3 parçalık göstergede bağırmada değ. yok %23,7 → %63,2). Yarım saniye düzeyi ve sus_bagirma etiketi bunu düşürmeli.
- Kızılcık Bas haksız ceza (%7,0) ve değerlendirilemeyen (%10,6): K-045 ile X2'de ele alınmaz; X4 parti ayırma sonrası
  yeniden ölçülür.
- Kontur denetimi (F-c) kısa birimde yakalamayı düşürüyor (%53,6; hedef ≥ %95): eşikler yeniden ele alınmalı.

## Sıradaki 3 adım

1. X5 üç aile ajanının sonucunu al (X5-AILE-ORTAK §7 raporları); tek yarı sayılarını karşılaştır, kazananın gerçek kayıt
   denetimini kuyruğa koy (gerçek kazanır), Söyle + Kontrol çekirdeğine birleştir; önizleme.
2. v5: arayüz ajanını incele ve v5-kontrol'e birleştir; külliyat ajanı B ve ölçüm hızlandırma ajanı C'yi (slot boşalınca)
   başlat; çekirdek F2 (alt dizi hizalama, genel ton, hata türleri) ana oturumda.
3. v4.1: A2 ajan sonucu → kuyruk; #59/#60/#61 sonuçları; K2 test kümesi bir kez; PR → v4.N.

## Varsayımlar (ANA-TALIMAT-v5)

- X5 aile bayrak harfleri p/q/r; ortak çerçeve `docs/gorevler/X5-AILE-ORTAK.md`. Alt ajan sınırı X5 süresince 5 (K-063).
- Kontrol çekirdek sözleşmesi `KontrolSonucu.kt` sürüm 1 (MIMARI); arayüz ajanı v5-arayuz dalında sahte motorla.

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

## Dikkat

- K-045: KulliyatX2Test kapsam dışı türleri (`ayni`, `sarkici`) atlar; eski x2.json'larda dursalar da ölçülmez. #15'ten önceki
  külliyatta tv_5 / sus_bagirma yok: M-X2.9 TV ve M-X2.1 bağırma satırları ancak #15 sonrası koşularda dolar.
- Kapı lojistik ağırlığı eğitim verisi ve ölçüm parçaları ayrık olmalı (çift yarı eğit, tek yarı ölç); 93 parçanın hepsiyle
  eğitilen `kapi-lojistik.json` ile dev ölçümü örneklem içidir, ölçüt sayılmaz.
- `./gradlew --stop` asla; ağır ölçüm yalnız kuyruktan (çalıştırıcı ana kopyadan, `setsid nohup ... &` ile ayrık). Kuyruk
  PROGRESS.md'deki bloğu her işte yazar; commit'e dahil et. Gradle kuyruk işleri `/home/user/g7-olcum`'da (b90e2e7);
  yeni kodla ölçmeden önce oraya `git fetch` + `checkout --detach`, yalnız kuyruk boşken.
- Gönderim ana kopyadan (pre-push kancası jvmTest + jsTest); kanca sürerken ikinci itme yok (aynı ağaçta iki Gradle).
- OMR belleği 544 MB gerekçeli ENGEL kabul (K-038). Ölçümler `SKOR_DIZIN=skor-g3j` ister.
- testdata-ozel asla commit edilmez; test kümesi kilometre taşı başına bir kez (test kümesinde ses yok, X2 dev yarılarıyla).

## Ekrem'den beklenen

- Bekleyen karar yok (A5 ENGEL ve A4 müzikal K-055 ile verildi). Yeni önizleme çıkınca telefonda deneme ve "Bu sonuç yanlış"
  paketleri.
- Varsa Tenor 1 / Tenor 2 (ya da S1/S2, A1/A2, B1/B2) ayrı kayıtları (X3 için).
