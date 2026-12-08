# v5 ritim (b) EĞİLİM — bölüm boyunca tempo eğimi (K-075) — ön-kayıt (ölçümden ÖNCE commit)

Tarih: 05.12.2026. Dal `v5-ritim-egilim` (taban ae11511, v5-kontrol). Ekrem kararı K-075: Kontrol'de ritim geri bildirimi
yok; Y-54'ten farklı iki yöntem ayrı ajanlarda deneniyor — (a) GİRİŞ (`v5-ritim-iki`, başka ajan), (b) EĞİLİM (bu belge).
Sözleşme `KontrolSonucu.kt` DEĞİŞMEZ. **Seçim yalnız dev; test yarısına dokunulmaz.** §1–§5 ölçümden sonra değiştirilmez
(değişirse tarihli Ek). Ayar varsayılan KAPALI (`SembolikKontrolMotoru.Ayar.ritimEgilim = null`); açmak ana oturumun işi.

## 0. Y-43 / Y-54'ten farkı

- Y-43: Theil–Sen ile tek notanın yerini (dış kestirim) bulmak — nota düzeyi; fermata/rit. sıçraması tek taraflı uydurmayı
  bozdu. Burada Theil–Sen yer bulmaz: yeri ve sınırları bilinen bir bölümde **tempo eğimini** (yazılı sn → kayıt sn) kestirir.
- Y-54: bağlam doğrusunu h sn ileriye uzatıp penceredeki **konum kaymasını** sınadı; belirsizlik (κ·h)² ufukla büyüdü
  (seyrek eserde 130–190 ms) ve bilinmeyen fermata/rit. yanlış alarm üretti. Burada sınanan **iki eğimin oranıdır**
  (bölüm eğimi / komşu bağlam eğimi): dış kestirim yok, h terimi yok; doğal tempo oynaması doğrudan eğim farkının varyansına
  κ² olarak girer. Fermata/rit./tempo işaretli ölçüler **yazılı bilgiden** dışarıda bırakılır (Y-54'ün "tekrar denemeden
  önce" koşulu) ve sus sonrası ilk nota eğime girmez.

## 1. Doğal sapma modeli (önceden ölçülmüş; yeni ölçüm yok)

σ = max(40 ms, σ̂) (gerçek σ_MAD 40,5; σ̂ kaydın iki komşulu sapmasından /√1,5, K-072 ile aynı); notalar arası ρ ≈ 0
(düzeltilmiş ρ1–3 +0,02 / −0,04 / +0,06) → VIF = 1,1; doğal yerel tempo oynaması κ = 0,016 (bağlam ile sonraki notalar
arasındaki tempo farkının ölçeği: dış kestirim fazlası κ·h ⇔ eğim farkı κ). Theil–Sen'in Gauss gürültüde OLS'e göre
asimptotik verimi ≈ 0,91 → varyans çarpanı E = 1,1.

## 2. Yöntem (`core/.../kontrol/RitimEgilim.kt`; Python eşi `scripts/kontrol_ritim_egilim.py gercek`)

Girdi: motorun ölçtüğü nota başları b (değerlendirilemedi, eksik, kapsanan, başlangıcı ölçülemeyen notalar hariç; K-072
ile aynı nokta listesi), yazılı zaman w (çalınma sırasına açılmış yazılı sn), çalınma ölçüsü, yazılı ölçü, bükme temposu τ.

1. **İşaretli ölçüler (dışarıda, bölüm sınırı):** yazılı ölçü m işaretli ⇔ (i) dörtlük başına süresi önceki ya da sonraki
   ölçüden > %2 farklı (yazılı tempo değişimi; MusicXML okuyucu rit./fermata/a tempo'yu tempo haritasına katar) ya da
   (ii) ölçü içi vuruş aralıkları > %2 eşitsiz ya da (iii) dışarıdan verilen işaret listesinde (Ayar alanı; külliyatta
   üretecin rit. ölçüsü + sonraki ölçü ve fermata ölçüsü — sentetik `nota.json` bu işaretleri taşımaz, MusicXML'den gelen
   eserde (i)/(ii) yakalar; gerçek 5 kayıtta A3 `sicramalar` ölçüsü ve sonraki).
2. **Sus sonrası ilk nota:** yazılı başı önceki yazılı notanın bitişinden ≥ 0,05 sn sonra → eğime girmez (sınır değil).
3. **Bölüm sınırı (gözlenen, R-3):** ardışık iki nota başı arası beklenenden ≥ 0,35 sn uzun (fermata/nefes) ya da yazılı
   aralık × τ ≥ 4 sn, ya da araya işaretli ölçü giriyor.
4. **Birim:** 4 çalınma ölçülük blok (1–4, 5–8, …) ∩ bölüm = "bölüm parçası". Sınanır: ≥ 6 nokta ve yazılı açıklık × τ
   ≥ 3 sn. Gerçek kayıtta blok = 16 dörtlük (K-072 ile aynı birim).
5. **Bağlam:** aynı bölümde parçadan hemen önceki ≤ 12 nokta (≥ 5, açıklık ≥ 3 sn), daha önce uyarı almış parçaların
   noktaları atlanarak (uyarı bitince tempo dönerse ters yönlü "yankı" uyarısı çıkmaz); önde yetmezse parçadan hemen
   sonraki ≤ 12 nokta (**Ek 1 ile kalktı**). İkisi de yoksa parça sınanmaz (değ. yok sayılır, ayrıca raporlanır).
6. **Eğim:** β = Theil–Sen (çift eğimlerinin ortancası) b ~ w; d = β_parça / β_bağlam − 1 (d < 0 acele, d > 0 sürükleme).
7. **Güven aralığı:** Var(d) = E·VIF·σ²·(1/Sxx_parça + 1/Sxx_bağlam) / β_bağlam² + κ² (Sxx yazılı sn² cinsinden);
   z = d / √Var(d). **Uyarı: |z| ≥ c.** Uyarı = `KontrolHatasi(ERKEN (acele) | GEC (sürükleme), olcuBas..olcuSon = parça,
   notaIndeksleri = parça notaları, yon, miktarMs = d × parça açıklığı(kayıt sn) / 2 × 1000 (parçada ortalama birikim))`.
   Nota rengi değişmez (yalnız perde). Yeni alan yok.
8. **c, yalnız dev'de, ön-kayıtlı ızgaradan:** c ∈ {2,5; 3,0; 3,5; 4,0}. Kural: r2 dev temiz kümede haksız blok ≤ %2 VE
   gerçek 5 kayıtta haksız blok ≤ %2 olan EN KÜÇÜK c. Hiçbiri tutmazsa c = 4,0 ve "tutmadı". (Gerçek 5 kayıt ayrı bir test
   yarısı değildir — K-072 emsali; varsayım olarak raporlanır.) Analitik dayanak: Gauss H0'da parça başına iki yönlü
   p(c = 3) = 0,27 %.

## 3. Külliyat (değişmez; yeniden üretilmez)

- Temiz: `testdata-ozel/kontrol-ritim-r2` dev 150 (K-072 temiz küme tanımı) + `kontrol-bolum-r3` dev 96'nın hatasız kayıtları.
- Yakalama: `kontrol-bolum-r3` dev 96'daki ACELE / SURUKLEME hataları (α 0,20: 24; α 0,10: 19 — 6 nota boyunca hız 1 →
  1+α doğrusal, sonra eski tempo, kayma kalıcı). Külliyatta acele/sürükleme türü VAR; yeni külliyat parçası üretilmez.
  Giriş hataları (ERKEN_/GEC_GIRIS) bu yöntemin hedefi değil, yalnız raporlanır.
- Sentetik eserlerin rit./fermata işaretleri `nota.json`'da yok: üreteçten (`kulliyat_nota.prosedurel(tohum)`; ses yok)
  türetilip AYRI kökte `testdata-ozel/kontrol-egilim/isaretler.json`'a yazılır; ölçüm koşucusu bunu (iii) olarak verir.
  Varsayım: uygulamada MusicXML bu işaretleri tempo haritasıyla taşır.
- Çıkarım önbelleği K-072 koşusununkiyle aynı (yalnız hız). Sonuçlar `testdata-ozel/kontrol-egilim/sonuc/...` (paylaşılan
  sonuç dosyaları ezilmez; `KONTROL_SONUC`).

## 4. Ölçütler (K-072 §4 tanımları; `NotaDegerlendirme.bolumTopla`, değişmez)

a) **Haksız ritim uyarısı (birincil, hedef ≤ %2):** r2 dev temiz küme, 4 ölçülük blok; blok değ. yok = yer yok ya da
   < 4 değerlendirilen nota. Ayrıca kr hatasız kayıtlar. Ek satır (kural 3): sınanabilen parça oranı (§2.5 değ. yok).
b) **Haksız, gerçek 5 kayıt** (etiketli nota başları, motor yok; Python eşi; 16 dörtlük blok, ≥ 4 notalı blok
   değerlendirilir). Hedef ≤ %2. Bu kayıtlar ritim hatasız varsayılır (varsayım).
c) **Yakalama:** aynı yönlü ERKEN/GEC uyarısı hata aralığına [kayıt_bas − 0,5, kayıt_son + 2,0] sn değer. Değ. yok = yer
   yok ya da aralıkta < 4 değerlendirilen nota. **Hedef: ACELE+SURUKLEME α 0,20 ≥ %80; α 0,10 ≥ %40.** Giriş türleri ve tür
   doğruluğu raporlanır, hedefsiz.
d) Öbür satırlar (yer, perde/oktav/eksik, haksız nota düzeyi, eşlik, ton) r2 dev 150'de kapalı/açık: beklenen bit-aynı
   (eğilim yalnız ERKEN/GEC uyarısı ekler; nota düzeyi satırlar ERKEN/GEC'yi K-072'den beri saymaz).

## 5. Kabul ve geri alma

Kabul: (a) ve (b) ≤ %2 (seçilen c'de) VE (c) α 0,20 ≥ %80. Tutarsa ayar varsayılan kapalı kalır, raporda "tuttu" denir
(açmayı ana oturum yapar; (a)+(b) birleşimi ayrıca ölçülür). Haksız tutar, yakalama tutmazsa "kısmen" raporlanır, ayar
kapalı kalır, karar Ekrem'e. Haksız tutmazsa: kapalı, YASAKLI Y-57'den. Ölçüt ve hedef gevşetilmez.

## Ek 1 (05.12.2026, ÖLÇÜMDEN ÖNCE; yalnız birim test görüldü)

§2.5'teki "önde yetmezse sonraki bağlam" kalktı: birim testte (ölçü 5'ten itibaren %15 sürükleme) bölümün ilk parçası
sonraki (yavaş) bağlamla karşılaştırılınca ters yönlü "acele" uyarısı aldı. Tempo eğilimi önceki tempoya göre değişimdir;
bölümün ilk parçası artık sınanmaz (değ. yok; sınanamayan parça payı raporlanır). Başka değişiklik yok; külliyat, gerçek
kayıt ve dev ölçümü bu Ek'ten önce koşulmadı.

## Sonuç (05.12.2026, ölçümden SONRA; dev yalnız, test yarısına dokunulmadı)

Koşular: r2 dev 150 ve kr dev 96 (çıkarım önbelleği K-072 koşusuyla aynı), her c için ayrı; işaretler
`kontrol_ritim_egilim.py isaret` (60 eserin 60'ında rit. ve/veya fermata ölçüsü); gerçek 5 kayıt `... gercek`. Sonuçlar
`testdata-ozel/kontrol-egilim/sonuc/` (git dışı). Değ. yok parantezde; "sınanamayan" = §2.5'te bağlamı ya da ≥ 6 notası
olmayan parça payı (kural 3).

| Satır (hedef) | c = 2,5 | c = 3,0 | c = 3,5 | c = 4,0 |
|---|---|---|---|---|
| Haksız blok, r2 temiz küme (≤ %2) | 0/68 %0 (%20,6) | %0 | %0 | %0 |
| — r2 HEPSI temiz küme / kayıt düzeyi | 0/238 (%32,8) / 0/72 | aynı | aynı | aynı |
| — sınanamayan parça, r2 (temiz / bütün) | %91,7 / %90,2 | aynı | aynı | aynı |
| Haksız blok, kr hatasız 15 kayıt | 0/39 (%25,6) | 0/39 | 0/39 | 0/39 |
| Haksız blok, GERÇEK 5 kayıt (≤ %2), sıçrama işaretli (sıçramasız) | 3/70 %4,3 (%2,9) | 2/70 %2,9 (%2,9) | 1/70 %1,4 (%1,4) | 0/70 %0 (%0) |
| — sınanamayan parça, gerçek | %64,7 | %64,7 | %64,7 | %64,7 |
| ACELE+SURUKLEME α 0,20 yakalama (≥ %80) | 7/24 %29,2 (%16,7) | 5/24 %20,8 | 5/24 %20,8 | 5/24 %20,8 |
| ACELE+SURUKLEME α 0,10 yakalama (≥ %40) | 2/19 %10,5 (%10,5) | 2/19 %10,5 | 0/19 %0 | 0/19 %0 |
| Giriş hataları (hedefsiz), 65 | 3/65 | 1/65 | 1/65 | 1/65 |
| — sınanamayan parça, kr | %85,8 | %85,8 | %85,8 | %85,8 |

Tür doğruluğu (yakalananlarda, ACELE/SURUKLEME) %100. Öbür satırlar (yer %90,8 / %0,8 / %8,4; perde/oktav/eksik; haksız
nota düzeyi; eşlik; ton; K-072 bölüm satırları) eğilim kapalı ile c = 3,5 arasında bit-aynı (r2 dev 150).

**c seçimi (§2.8):** r2 temiz her c'de %0; gerçek ≤ %2 ilk c = 3,5 → **c = 3,5**. Gerçekteki tek uyarı (Kızılcık Alto,
eserin sonu, d +8,4 %, z 3,8) büyük olasılıkla işaretsiz bitiş yavaşlaması (gerçek eserin rit./fermata işaretleri veri
olarak yok; yalnız A3 sıçramaları işaretli — varsayım).
**Kabul (§5): TUTMADI (kısmen).** (a)/(b) haksız tutuyor ama parçaların %65–92'si sınanamıyor: seyrek sentetik eserde 4
ölçülük blokta ≥ 6 nota ve önünde aynı bölümde ≥ 5 nota (≥ 3 sn) nadiren var; işaretli ölçüler ve gözlenen boşluklar
bölümleri daha da kısaltıyor. (c) yakalama α 0,20 %20,8 ≪ %80: külliyattaki acele/sürükleme 6 notalık geçici rampa (sonra
eski tempo) — blok eğimine yarısı kadar yansıyor ve çoğu blok sınanmıyor. **Karar:** varsayılan KAPALI
(`Ayar.ritimEgilim = null`, ayar alanı ve arayüz metni hazır); YASAKLI Y-57. Arayüzde ritim satırı metni "acele ediyorsun /
sürüklüyorsun" (Android + web).
