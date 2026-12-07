# v4.2 envanteri (Görev 7 §5–§6, çalışma ekranı)

Dal `v42-calisma` (taban `4ec7668`), worktree `.claude/worktrees/v42`. Başlangıç: 06.12.2026 21:00 (İstanbul).
Durum sözcükleri: **VAR** (kodda tam), **KISMİ** (bir kısmı var), **YOK**.

## 1. Envanter (taban 4ec7668)

| Madde | Durum | Kanıt (dosya) | Eksik |
|---|---|---|---|
| §5.1 Porte görünümü (varsayılan), web | YOK | `web/src/ui.ts` `calis()` yalnız `<canvas id="serit">` piyano rulosu çizer. `web/src/kontrol.ts` `porteSvg` yalnız Kontrol sonucu için perde daireleri çizer (gerçek gravür değil, Kontrol dosyası, dokunulmaz) | OSMD/Verovio yok; `web/package.json`'da bağımlılık yok |
| §5.1 Porte görünümü, Android | YOK | `ui/PracticeScreen.kt` `PianoRoll`. `ui/KontrolPorte.kt` Kontrol sonucu için daire çizimi (gravür değil; açıklamasında "mevcut ekranlarda yazılı nota çizen bileşen yok") | WebView + WASM ya da NDK yok |
| §5.1 Parti vurgusu, imleç, canlı nota başı rengi, sözler, tekrar/D.S. imleci | YOK (porteye bağlı) | Tekrar/D.S. açılımı çekirdekte var (`Form.kt`, `LoadedPiece.score` açılmış hâl); sözler rulo üstünde var (`PianoRoll` `n.lyric`) | Porte üstünde hiçbiri yok |
| §5.1 Rulo ikinci görünüm, tercih hatırlanır | YOK | Tek görünüm | Görünüm anahtarı ve tercih |
| §5.2 Dikey ölçek ±2 yarım ses | KISMİ | Android `PianoRoll`: `lowestMidi - 3`, `highestMidi + 3`, en az 14 satır. Web `ui.ts`: `lo -= 3; hi += 3` | ±3 → ±2; ortak hesap |
| §5.2 Perde çizgisi 50 ms medyan + üstel yumuşatma (yalnız gösterim) | YOK | Android `UiDurumlari.kt` `SessionView.add` ham `shownMidi`; web `canli.push({midi: calisma.gosterilenMidi})` ham | Yumuşatıcı yok |
| §5.2 Ses yokken çizgi kesilir | KISMİ | Android: iki örnek arası < 80 ms ve ikisi de sesliyse çizgi (sessizlikte kesiliyor). Web: çizgi yok, nokta çiziyor | Web'de çizgi yok; kural ortak değil |
| §5.2 Nota değişiminde dikey bağlantı yok | YOK | Android çizgi hedef nota değişince de birleşiyor | Kesme kuralı |
| §5.3 Renk açıklaması (ilk kullanımda bir kez, sonra "?") | YOK | Yalnız Kontrol'de `M.kontrol.porteRenkler`; çalışma ekranında yok | Hepsi |
| §6.1 İlerleme geçmişi (son 10 deneme, genel + ölçü puanı) | YOK | Android `Library.kt` yalnız `best` (eser\|parti → en iyi); web `en-iyi` kv. Kontrol geçmişi ayrı (`kontrol/KontrolGecmisi.kt`, dokunulmaz) | Depo, grafik, "en çok gelişen ölçü" |
| §6.1 Veri biçimi sürümü 4 + taşıma testi | YOK | Android `data/VeriTasima.kt` `SURUM = 3`, test `VeriTasimaTest`; web `db.ts` `VERI_SURUMU = 3` | Sürüm 4 ve taşıma |
| §6.2 Kayıt kalitesi uyarısı (arka plan oranı) | KISMİ | Oran yalnız test kodunda: `core/src/jvmTest/.../Hakem.kt` `belirginlik` + `GercekPuanTest` (ortanca; Bisiklet 0,16, Kızılcık 0,28–0,48, `docs/olcumler/arka-plan.json`) | Ürün kodu, eşik, hazırlayan iletisi, pakete yazma, korist notu |
| §6.3 Cihaz kontrolü sihirbazı | YOK | Ayrı parçalar var: gecikme ölçümü (Gelişmiş ayarlar "Gecikmeyi ölç", `LatencyMeasure`), kulaklık algılama (`AppViewModel`), bellek izci (`data/BellekIzci.kt`); `docs/CIHAZ-KONTROL.md` elle liste | Ayarlar → "Cihaz kontrolü" tek akış, JSON + özet, web sürümü |
| §6.4 Tablet yerleşimi | YOK | `WindowSizeClass` kullanımı yok (grep boş); `PracticeScreen` tek sütun | İki sütun, bölünmüş ekran, tablet profili testi |

YASAKLI-YONTEMLER: porte, rulo, yumuşatma, tablet, geçmiş için kayıt yok (Y-30 "medyan" puanlama içindir, gösterim değil).

## 2. Sıra ve ilerleme (güncellenir)

| # | Madde | Durum | Commit | Testler |
|---|---|---|---|---|
| 1 | §5.2 piyano rulosu | derlendi, hedefli testler yeşil | 267dba2 (aşağı) | `RuloGosterimiTest` (commonTest) |
| 2 | §5.3 renk açıklaması | derlendi, hedefli testler yeşil | 267dba2 | `CalismaEkraniV42Test` (Robolectric), `calisma-v42.spec.ts` |
| 3 | §6.1 ilerleme geçmişi (veri sürümü 4) | derlendi, hedefli testler yeşil | 267dba2 | `IlerlemeGecmisiTest`, `VeriTasimaTest` (beklenti değişti: 3→4), `dayaniklilik.spec.ts` (3→4), `calisma-v42.spec.ts` |
| 4 | §6.2 kayıt kalitesi | derlendi, hedefli testler yeşil | 267dba2 | `ArkaPlanOraniTest`, `ArkaPlanOraniDenklikTest` (jvm), `PaketArkaPlanTest` |
| 5 | §6.4 tablet | derlendi, hedefli testler yeşil | 267dba2 | `TabletYerlesimiTest` (6 yapılandırma) |
| 6 | §6.3 cihaz kontrolü | Android (Ayarlar → sihirbaz, `gecikmeOlcHam`, `Library.omrDene`, paylaşım) ve web (`web/src/cihaz.ts`, Ayarlar düğmesi) yazıldı; hedefli testler yeşil | 267dba2 | `CihazKontroluTest` (common + Robolectric), `calisma-v42.spec.ts` (cihaz kontrolü) |
| 7 | §5.1 porte | K-083 (OSMD 3.0.0). Uygulama dal `v42-porte`: çekirdek `porte/PorteDilimi.kt` (ölçü dilimleri, sürücü verisi), ortak sürücü `assets/porte/surucu.js`, web `web/src/porte.ts` + `ui.ts`, Android `ui/PorteGorunumu.kt` (WebView + WebViewAssetLoader). Ayrıntı §3 | dd5984f; v42-porte | `PorteDilimiTest` (common), `PorteGorunumuTest` (Robolectric), `porte.spec.ts` (Playwright), `scripts/porte_olcum.mjs` |

**Durum (07.12.2026):** WIP commit'leri tek commit'te toplandı (267dba2; beklentisi değişen testler mesajda).
`ArkaPlanOraniTest` sınırı 0,05 kaldı, sentetik girdi 3 harmoniğe indirildi. `lisans_uret.py --gradle` değişiklik
üretmedi (material3-window-size-class önceden eklenmişti), `uyum_kontrol.py` yeşil. Hedefli testler yeşil: core jvmTest
37 + jsNodeTest 25, `:core:webCekirdek`, app Robolectric 24, web tsc + Playwright (masaustu, telefon) 26.

Kalan (v4.2 DoD'ye göre):
1. §5.1 porte görünümü uygulaması (KARAR yazılınca): OSMD varlıkları (web + Android WebView), MusicXmlWriter ile ölçü
   dilimleri, parti vurgusu, imleç, canlı nota başı rengi (yalnız gösterim; renk mantığı K-082 gereği değişmez),
   sözler, tekrar/D.S. takibi, rulo/porte tercihi; dilim boyu ve ilk çizim süresi kuyrukta ölçülür.
2. Ekran görüntüleri (açık/karanlık, telefon/tablet), humanizer ve TASARIM §3 lint'i.
3. Tam test takımı (pre-push kancası) ve sürüm.

## 3. §5.1 porte görünümü (dal `v42-porte`, 07.12.2026)

| Madde | Durum | Kanıt |
|---|---|---|
| Web: OSMD doğrudan | VAR | `web/src/porte.ts` (kütüphane eser ekranında boşta önceden yüklenir), `ui.ts` `calis()` |
| Android: çevrimdışı WebView | VAR (cihazda doğrulanmadı) | `ui/PorteGorunumu.kt`: `WebViewAssetLoader` (`/assets/`), bilinmeyen her adres boş 403, `blockNetworkLoads`, INTERNET izni yok; WebView eser ekranında önceden kurulur |
| Parti vurgulu, öbürleri soluk / gizli | VAR | sürücü: vurgu bandı + soluk örtü; "Öbür partileri gizle" (OSMD `Instrument.Visible`), tercih kalır |
| İmleç ölçü ve vuruşla | VAR | sürücü `konum()`: ölçü içinde vuruş saatleriyle parça parça doğrusal (MusicXmlWriter.locate ile aynı), nota girişleri arasında x |
| Canlı nota başı rengi | VAR | renk kararı yok: Android `SessionView.noteAccuracy` + `Palette.accuracy` (rulodaki kural); web aynı sayaç (`Calisma.notaIsabetiEkle`, `ornekEkleG`'ye dokunmadan) + `puanRengi` |
| Sözler | VAR | `MusicXmlWriter` sözleri yazar, OSMD porte altında çizer; dilim sınırında taşan nota sözsüz |
| Tekrar / D.S. | VAR | porte çalınma sırasıyla (form açılmış eser) yazılır, ölçüler notadaki numarasıyla; imleç zamandan konuma doğrudan gider (`PorteDilimiTest.tekrarAcilimindaPorteCalinmaSirasiyla`) |
| Rulo ikinci görünüm, tercih hatırlanır | VAR | web kv `calisma-gorunum`, Android `calisma_gorunum` tercihleri |
| Ölçü dilimleri, dilim boyu ölçülerek | VAR; boy kuyruk ölçümüyle kesinleşecek | `PorteDilimi.VARSAYILAN_BOY`, `scripts/porte_olcum.mjs` |
| Lisans | VAR | `bilesenler.json` (OSMD + paketlenmiş bileşenler, AndroidX WebKit), `assets/lisans/OSMD-paketi.txt` |

Ölçüm ve test durumu (07.12.2026):
- Kuyruk #109 (`node scripts/porte_olcum.mjs docs/olcumler/v42-porte-olcum.json`, dilim 4/8/16 × CPU 1×/4×, 672 ölçü) bekliyor;
  sonuç gelince `docs/olcumler/v42-porte-olcum.md` yazılır, `VARSAYILAN_BOY`/`DILIM_BOYU` (şimdi 8) gerekirse değişir.
  "İlk çizim ≤ 1 sn" ve "60 fps" bu ölçümden önce İDDİA EDİLMEZ. Ön deneme (sahte köprülü sayfa, masaüstü, tek koşu):
  8 ölçülük ilk dilim ≈ 133 ms; kanıt sayılmaz.
- APK: yeni varlıklar sıkıştırılmış ≈ 0,39 MB (OSMD ≈ 384 KB) + `androidx.webkit` (ölçülmedi; sürüm APK'sı derlenmedi).
- Testler: `PorteDilimiTest` yeşil; Robolectric `PorteGorunumuTest` 4/4, `CalismaEkraniV42Test` 4/4, `TabletYerlesimiTest` 6/6;
  Playwright `porte.spec.ts` 8/8 (masaüstü + telefon); `uyum_kontrol.py` yeşil (OSMD'nin kullanılmayan XHR yolu ağ izin
  listesinde, gerekçesiyle).
- Cihazda doğrulanmadı: INTERNET izinsiz WebView'da çizim, S25+'ta 60 fps.
