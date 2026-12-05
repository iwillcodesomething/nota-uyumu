# X5 üç aile — ortak çerçeve (K-061, ANA-TALIMAT-v5 §3)

Her aile ajanı önce bunu, sonra `CLAUDE.md`, `docs/gorevler/ANA-TALIMAT-v5.md` §1 ve §3, `PROGRESS.md` "X5 (K-050)"
bölümü (tur 1–3 tabloları), `docs/hafiza/YASAKLI-YONTEMLER.md` (Y-1, Y-3, Y-4, Y-12–Y-14, Y-24–Y-29, Y-36, Y-37) okur.

## Sorun (ölçülen)

- Ürün zinciri (Söyle sonrası: SwiftF0 + mn04 X2 kapısı, `SoyleSonrasiOlcum.olc(..., x5 = ...)`; puanlama `Scorer` /
  `Scoring.kt`) hızlı notayı (< 250 ms) komşularla birime katar ve birim merkezini puanlar. Sonuç: hızlı notada haksız
  ceza sentetik %0,2, **gerçek kayıtta %4,9 (Kızılcık Bas %10,4)**; hata yakalama sentetik %18, gerçek %20.
- Tur 1–3 (kare düzeyi düzeltmeler a–k): zincir kesme (c) + tekrar ayrı (h) yakalamayı %90,7'ye çıkarıyor ama doğru
  notada haksız cezayı genel %0,2 → %2,5–3,4'e çıkarıyor; değ. yok %11,8. Haksız ve gerçek hata kareleri aynı sınıflarda
  (önceki notanın perdesi ~90 ms, > 600 c kaba ölçüm, az sesli kare).

## Ölçütler (aynen, gevşetilmez)

< 150 ms notada haksız ceza ≤ %5 (< 100 ms ayrıca); hızlı notada hata yakalama ≥ %95; hızlı nota değerlendirilemeyen
≤ %10; komşu 3 notada haksız ceza genelden ≤ 1 puan fazla; genel (temiz) haksız ceza tabandan (%0,2) gerilemez; A1, A2
(≥ %99), X2–X4 gerilemez. Her satırda değ. yok; değ. yok artırarak gelen iyileşme sayılmaz.

## Düzen

1. **Ön-kayıt ilk iş:** `docs/olcumler/x5-aile-<N>-onkayit.md` (yöntem, YASAKLI'dan farkı, seçilecek serbest
   parametreler ve aralıkları, karar kuralı). Ölçümden ÖNCE commit.
2. **Bayrak:** yöntem `X5Yontem`'e (core/src/commonMain/kotlin/com/notauyumu/core/X5.kt) yalnız sana ayrılan harfle
   eklenir, varsayılan KAPALI; `X5Ayar.URUN` değişmez. Aile 1 = `p`, aile 2 = `q`, aile 3 = `r`. Başka ailenin harfine ve
   dosyalarına dokunma; ortak dosyada (Scoring.kt, SoyleSonrasiOlcum.kt) değişikliği küçük ve kendi `if (x5.<harf>)`
   dalında tut (birleştirme çakışmasını azaltır).
3. **Ölçüm:** sentetik X5 külliyatı `testdata-ozel/x5` (dev 40; test 30 — TEST KÜMESİNE DOKUNMA). Worktree kökünde
   `ln -s /home/user/nota-uyumu/testdata-ozel testdata-ozel` (yoksa). Komut:
   `X5=1 X5_KUME=dev X5_YARI=cift X5_ZINCIR=urun X5_DIZIN=/home/user/nota-uyumu/testdata-ozel/x5 X5_YONTEM=<harfler> ./gradlew -q :core:jvmTest --rerun --tests '*X5TeshisTest*' -i | grep -E "X5 TOPLU|^ +(<100|100-150|150-250|hizli|yavas|genel|zincirleme)"`
   Seçim/eğitim yalnız `X5_YARI=cift`; karar `X5_YARI=tek` ile BİR kez (seçim bittikten sonra). Taban karşılaştırması:
   `X5_YONTEM=` (boş) ve gerekirse `a,b,c,d,f,h,i`. Eşik ızgarasını mümkünse tek koşuda tara (ANA-TALIMAT §5 b).
   Not: koşular `testdata-ozel/x5/sonuc-*.json` yazar; dosya adına aile harfi girer, sorun değil.
4. **Ağır ölçüm yok:** GercekPuanTest (~80 dk), KulliyatPuanTest, tam_olcum.sh koşturma. Gerçek kayıt denetimi için
   ana oturuma tam komutu ver (örnek: `GERCEK_SES=1 SKOR_DIZIN=skor-g3j X5_URUN=1 X5_GERCEK=1 X5_YONTEM=<harfler>
   SES_CIKTI=/home/user/nota-uyumu/testdata-ozel/cikti-v41-x5 ./gradlew :core:jvmTest --rerun --tests '*GercekPuanTest*' -i`;
   rapor `python3 scripts/x5_gercek_rapor.py --girdi .../x5-gercek-notalar-x5urun-x5<harfler>.json`).
   `./gradlew --stop` asla.
5. **Test:** `X5YontemTest.kt`'ye bayrağın için ≥ 3 birim test; `./gradlew :core:jvmTest --tests '*X5YontemTest*'
   --tests '*Puanlama*' --tests '*CommonCore*'` yeşil, mevcut beklentiler değişmez; `:core:compileKotlinJs` derlenir
   (commonMain); `python3 scripts/uyum_kontrol.py` yeşil.
6. **Commit** worktree dalına (Türkçe; sonda `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>` ve
   `Claude-Session: https://claude.ai/code/session_01AnLSuNUKkfbxQLAMGLtx87`). Push yok. testdata-ozel commit edilmez.
7. **Rapor (≤ 30 satır):** ön-kayıt özeti; çift yarı seçim tablosu; tek yarı karar tablosu (hızlı haksız, < 100 ms
   haksız, hızlı değ. yok, yakalama (değ. yok), genel haksız, zincirleme hatalı/hatasız) taban ile yan yana; ölçütlerin
   her biri tuttu/tutmadı; gerçek kayıt komutu; commit + dal. Ölçmediğin şeyi iddia etme; tutmadıysa "tutmadı" de.
