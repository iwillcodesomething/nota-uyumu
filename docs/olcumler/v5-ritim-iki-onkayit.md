# v5 ritim (a) GİRİŞ uyarısı (K-075) — ön-kayıt (dev ölçümünden ÖNCE commit)

Tarih: 05.12.2026. Dal `v5-ritim-iki` (taban ae11511, v5-kontrol). Ekrem kararı K-075: Kontrol'de ritim geri bildirimi yok;
Y-54'ten FARKLI iki yöntem, her biri ayrı varsayılan-kapalı ayar. İki ajanlı düzen: bu belge yalnız **(a) GİRİŞ** (sus /
nefes sonrası girişte erken / geç). **(b) EĞİLİM ayrı ajanda: dal `v5-ritim-egilim`, `docs/olcumler/v5-ritim-egilim-onkayit.md`;
burada ölçülmez.** Sözleşme `KontrolSonucu.kt` DEĞİŞMEZ. **Seçim yalnız dev; test yarısına dokunulmaz.** §2–§5 sonradan
değiştirilmez (değişirse tarihli Ek).

Y-54'ten fark: Y-54 her nota başlangıcında kayan 4/6 notalık pencereyi önceki 8 notaya göre sınadı (bir kayıtta yüzlerce
test, uzun ufuk). (a) yalnız GİRİŞTE (önünde yazılı sus ya da nefes olan nota) tek test yapar; referans girişten ÖNCEKİ
cümlenin yerel temposu; kayma giriş grubu (giriş + sonraki ≤ 2 nota) ile doğrulanır; |kayma| ≥ 100 ms şartı (ritim
ölçütü). Test sayısı kayıt başına ~1–6.

## 1. Gerçek kayıtlarda girişlerin doğal sapması (ölçüm; `scripts/kontrol_ritim_iki.py`, yalnız özet)

Veri: Ekrem'in 5 tek parti kaydı (v5-ritim-onkayit §1 ile aynı 812 etiketli nota başı `dogru`). Yazılı süreler OMR
notasından (`cikti/skor/<eser>.json`; 812 notanın hepsi eşleşti). **Giriş** = önündeki yazılı nota bitişinden ≥ 0,5 dörtlük
yazılı sus olan nota. Referans: girişten önceki ≤ 8 (≥ 4) etiketli notanın Huber doğrusu (aynı bölümde; A3 tempo
sıçramaları sınır). d = giriş grubunun (giriş + aynı cümlede sonraki ≤ 2 nota) artık ortalaması; d1 yalnız giriş notası;
z = d / √(σ²(VIF/k + 1/K + h²/Sxx) + (κ·h·tempo)²), σ = max(40, σ̂) ms, VIF 1,1, κ 0,016 (Y-54 ölçümü). **İç notalar**: önünde
sus olmayan notalar, AYNI yordam (her notayı giriş sayıp öncesinden kestirim) — karşılaştırma ufku benzer.

| Küme | n | d medyan | d σ_MAD | \|d\| p50 / p90 / p95 / p99 / en çok (ms) | d1 σ_MAD, \|d1\| p95 | z σ_MAD, \|z\| p95 / p99 / en çok | ufuk h medyan |
|---|---|---|---|---|---|---|---|
| Girişler | 66 | +0,8 | 68,4 | 46 / 141 / 215 / 691 / 1095 | 67,5, 227 | 0,9, 2,5 / 7,6 / 12,7 | 4,9 sn |
| İç notalar | 632 | +2,8 | 62,2 | 42 / 150 / 222 / 404 / 815 | 65,5, 217 | 0,9, 2,7 / 4,3 / 10,1 | 4,1 sn |

Kayıt başına giriş (n, d σ_MAD): J'entends S-T 10, 24 ms; Kızılcık Alto 21, 64; Kızılcık Soprano 26, 83; Kızılcıklar Bass
9, 63 (medyan +55); Bisiklet Bass 0 (yazılı sus yok).

**Okuma:** girişler iç notalardan KESKİN DEĞİL: çekirdek aynı (σ_MAD 68 / 62 ms, \|d\| p95 215 / 222), kuyruk girişte daha
ağır (\|z\| p99 7,6 / 4,3; iki aykırı: Kızılcık Alto +1095 ms tek notalık grup — büyük olasılıkla fermata ya da sus
uzatması; Kızılcık Soprano −474 / −377 ms). Sapmanın çoğu ~5 sn ufukta doğal tempo oynamasından (κ·h ≈ 80 ms); z ölçeği
(σ 40, κ 0,016) iki kümede de kalibre (σ_MAD 0,9). **Eşik türetme:** giriş için ayrı σ gerekmedi (dağılım iç notalarla
aynı) → z modeli değişmeden; eşik c, girişlerin \|z\| kuyruğundan (p95 2,5) yukarıda ızgara {3; 3,5; 4; 4,5; 5}.

**Gerçek kayıt denetimi** (aynı tanım, grup ≥ 2 nota, \|d\| ≥ 100 ms; §2 kuralı): değerlendirilen 58 giriş (aday 66, değ.
yok %12,1). Haksız: c 3,0 ve 3,5 → 1/58 (%1,7; Kızılcık Soprano −474 ms z −3,9), c ≥ 4,0 → 0/58; sıçrama sınırsız 0/59 (her c).
Not: bu kayıtlar hem türetme kaynağı hem denetim (ayrı tutulmuş gerçek veri yok) → gerçek haksız oranı iyimser olabilir.
Grup ≥ 2 kuralı (§2) bu tablo görüldükten SONRA yazıldı (gerekçe: tek notalık grupta kalıcı kayma doğrulanamaz; R-3);
grup ≥ 1 ile c 5'te bile 1/66 (+1095 ms, z 12,7). Sınır: gerçek veride nota sonu yok → nefes girişi ve fermata denetimi
(önceki notanın tutulma uzaması) burada uygulanamaz; ürün yolunda uygulanır.

## 2. Yöntem (`core/.../kontrol/GirisRitim.kt`; Python eşi `scripts/kontrol_ritim_iki.py`)

Girdi: motorun ölçtüğü nota başları (değerlendirilemedi, eksik, kapsanan, aynı perdeli bitişik notalar hariç — Y-54 ile
aynı nokta kümesi), yazılı zaman, bükme temposu τ, σ̂ (iki komşulu z'den, /√1,5).
1. **Giriş:** (i) yazılı sus: notanın yazılı başı, partide önceki yazılı notaların en geç bitişinden ≥ 0,5 dörtlük sonra
   (dörtlük süresi notanın ölçüsünden: (bitiş − başlangıç) / dörtlük sayısı); (ii) nefes: hemen önceki yazılı nota ölçülmüş
   ve bitişi ile bu nota başı arası kayıtta ≥ 0,25 sn. Önceki nota serbest uzatılmışsa (ölçülen süre − yazılı süre × τ ≥
   0,35 sn: fermata; R-3) giriş DEĞERLENDİRİLMEZ.
2. **Bölüm sınırı** (bağlam ve grup için): giriş OLMAYAN notada serbest uzama ≥ 0,35 sn, ≥ 4 sn ölçülmemiş aralık, yazılı
   tempo değişimi (ölçünün sn/dörtlük'ü önceki ölçülmüş notanınkinden > %2 farklı). Girişin kendi geç gelişi sınır sayılmaz
   (ölçülen odur).
3. **Test:** bağlam = aynı bölümde önceki ≤ 8 (≥ 4) nokta, Huber doğrusu (δ = 1,5σ); grup = giriş + sonraki ≤ 2 nokta (araya
   giriş, sınır ya da ≥ 0,35 sn serbest uzama girmeden); grup < 2 nota → değerlendirilmez. m = grup artıklarının ortalaması;
   z = m / √(σ²(VIF/k + 1/K + h²/Sxx) + (κ·h·b)²), b bağlam eğimi.
4. **Uyarı:** \|z\| ≥ c VE \|m\| ≥ 100 ms. Sözleşmede: `KontrolHatasi(ERKEN | GEC, grup ölçüleri, grup nota indeksleri, yon,
   miktarMs = m, kayitBas/Son)`; nota rengi değişmez (perdeden). Gösterilen tür mevcut `BolumRitim.tur` (öncesinde kayıtta
   ≥ 0,25 sn sessizlik → erken/geç giriş; değilse acele/sürükleme) — DEĞİŞMEZ; yakalanan giriş hatalarında gösterilen türün
   doğruluğu raporlanır (hedefsiz).
5. Ayar `SembolikKontrolMotoru.Ayar.girisRitim: GirisRitim.Ayar?`, varsayılan **null (kapalı)**. Ölçümde `KONTROL_GIRIS_Z`.

## 3. Külliyat eki (dev yalnız; `scripts/kontrol_kulliyat.py --giris N`)

Sentetik eserlerde yazılı sus yok (r2 dev 150: 6922 ardışık nota çiftinde 0). Yeni kök `testdata-ozel/kontrol-giris/dev`:
150 `giris` koşulu örneği (kg-0000…; dev eserlerinden — r2 ile aynı prosedürel havuz —, tohum 6060 + 70 000 + i, tam kapsam).
Eser kopyası `<kimlik>~sus`: en çok notalı partide giriş olacak notadan önceki nota silinir (giriş ölçü başındaysa sus ≥ 0,5,
değilse ≥ 1 dörtlük; silinen nota fermatasız, bağsız; iki sus arası ≥ 4 nota; en çok 10); tempo eğrisi aynı tohumdan.
i mod 3 = 0 → **temiz** (sus var, hata yok); diğerleri 1 (< 40 sn ya da < 3 giriş) / 2 giriş hatası: ERKEN_GIRIS /
GEC_GIRIS Δ, **KALICI** (girişten itibaren bütün notalar ±Δ; şarkıcı yeni konumdan sürer; erken girişte sus kısalır),
girişten önce ≥ 8 nota. Boylar: büyük Δ 250 ms, küçük Δ 150 ms (K-072 ile aynı). Test kümesi üretilmez. Varsayım: prosedürel
eserler seyrek (ufuk uzun; κ·h büyük); gerçek koro partisinde yakalama daha yüksek olabilir.

## 4. Ölçütler (motor dökümü `KONTROL_DOKUM` → `kontrol_ritim_iki.py --degerlendir`)

Koşu: `KONTROL_GIRIS_Z=3.0` ile tek koşu; tanı her değerlendirilen girişin z ve m'sini yazar; ızgara çevrimdışı (motor
c ile aynı karar). Değ. yok her satırda.
a) **Haksız ritim uyarısı (birincil, hedef ≤ %2)**, birim = **değerlendirilen giriş** (temiz kayıtta uyarılan giriş /
   değerlendirilen giriş). Temiz küme = yeri olan, eşliksiz, külliyatta ERKEN/GEC ya da bölüm/giriş ritim hatası eklenmemiş
   kayıt. Üç küme ayrı ayrı: (1) kg temiz (50 kayıt), (2) r2 dev 150 temiz küme (yazılı sus yok; yalnız nefes girişleri —
   değerlendirilen giriş sayısı küçük olabilir), (3) gerçek 5 kayıt (§1 denetimi, sıçrama sınırlı). Değ. yok (kg) = 1 −
   değerlendirilen / kayıttaki aday giriş (önündeki boşluk > 0,2 sn). İkincil: kayıt düzeyi (≥ 1 uyarılı kayıt / temiz kayıt).
b) **Yakalama:** giriş hatası yakalandı = aynı girişte (nota indeksi, kayıt başı ±0,5 sn) aynı yönlü uyarı. Değ. yok =
   giriş değerlendirilmedi. **Hedefler: büyük (Δ 250) ≥ %80; küçük (Δ 150) ≥ %40.**
c) **c seçimi:** ızgara {3,0; 3,5; 4,0; 4,5; 5,0}; dev'de (a)'nın ÜÇ kümesinde de haksız ≤ %2 olan EN KÜÇÜK c. Hiçbiri tutmazsa
   c = 5,0 ve "tutmadı".
d) Öbür satırlar: (a) yalnız hata listesine ERKEN/GEC ekler, nota renklerine dokunmaz → yer, perde/oktav/eksik, ton, eşlik
   satırları tanım gereği aynı; r2 dev'de seçilen c ile haksız HEPSI (nota düzeyi) önce / sonra raporlanır.

## 5. Kabul ve geri alma

Kabul: (a) üç kümede ≤ %2 (seçilen c) VE (b) büyük ≥ %80. Kabulde ayar (Android / web) ile açılır, uyarı mevcut turuncu
Türkçe ritim satırında (R-3). Tutmazsa: ölçüt ve hedef gevşetilmez; `girisRitim = null` kalır, YASAKLI Y-55.
**Beklenti (ölçümden önce):** ~5 sn ufukta doğal sapma sd ≈ 90–100 ms → Δ 250 ms için z ≈ 2,5–3; c ≥ 3'te büyük boy yakalama
≈ %30–55, küçük ≈ %5–20 → (b) büyük olasılıkla TUTMAZ; haksız (a) muhtemelen tutar.

## Sonuç (05.12.2026, ölçümden SONRA; dev yalnız, test yarısına dokunulmadı)

Koşu: ölçüm kuyruğu #75 (ana kuyruk), `KONTROL_GIRIS_Z=3.0`, motor 5f4e3c2; r2 dev 150 (çıkarım önbelleği r2 tur 4'le aynı) ve
kg dev 150 (100 giriş hatası: büyük 46, küçük 54; hata yerleşemeyen 21 hatalı tarifli kayıt tanım gereği temiz kümeye girdi: 71 temiz kayıt). Değerlendirme `kontrol_ritim_iki.py --degerlendir`. Değ. yok parantezde.

| Satır (hedef) | c = 3,0 | 3,5 | 4,0 | 4,5 | 5,0 |
|---|---|---|---|---|---|
| Haksız, kg temiz (≤ %2), birim değerlendirilen giriş | 1/81 %1,2 (%66,1) | %1,2 | %1,2 | %1,2 | %1,2 |
| Haksız, r2 dev temiz küme (≤ %2) | 1/6 %16,7 (aday yazılı giriş 0; yalnız nefes girişi) | %16,7 | %16,7 | %16,7 | %16,7 |
| Haksız, gerçek 5 kayıt (≤ %2; §1) | 1/58 %1,7 (%12,1) | %1,7 | 0/58 %0 | %0 | %0 |
| — kayıt düzeyi (hedefsiz): kg / r2 | 1/71 / 1/72 | aynı | aynı | aynı | aynı |
| Yakalama büyük Δ 250 (≥ %80) | 0/46 %0 (%65,2) | %0 | %0 | %0 | %0 |
| Yakalama küçük Δ 150 (≥ %40) | 0/54 %0 (%61,1) | %0 | %0 | %0 | %0 |

Haksız uyarılar: kg-0084 +2589 ms (z 16; yer/bükme kayması), r2 kd-0051 +929 ms (z 6,3; nefes girişi). Değerlendirilen hata
girişlerinde (büyük 16, küçük 21) yönlü kayma doğru yakalanıyor (medyan 209 / 167 ms) ama yönlü z medyan 1,3 / 1,2 (p90 2,3 /
1,8): seyrek sentetik eserde ufuk uzun, doğal tempo oynaması (κ·h) ve bağlam uydurma belirsizliği sd'yi ≈ 150 ms'ye çıkarıyor.
Temiz kg girişlerinde \|ms\| p50 52 / p95 215 ms, \|z\| p95 1,47. Değ. yok yüksek (%61–66): girişten önce ≥ 4 ölçülmüş nota
olmayan ya da grubu 2 notaya ulaşmayan girişler. Gösterilen tür (c 3, yakalanan yok): hedefsiz, ölçülemedi. Nota düzeyi
satırlar (r2 dev 150): yer %90,8 / %0,8 / %8,4, haksız temiz %1,89 (1,6), gürültü %3,27 (7,0), HEPSI %1,77 (27,5) — K-072 sonrasıyla
bit bit aynı (giriş uyarısı yalnız hata listesine ekler; r2'de 1 uyarı).

**c seçimi (§4 c):** r2 temiz kümede hiçbir c'de ≤ %2 değil (n 6; tek nefes girişi uyarısı) → kural gereği c = 5,0, "tutmadı".
**Kabul (§5): TUTMADI** — (a) haksız r2'de tutmadı (kg ve gerçek kayıtta tuttu), (b) yakalama büyük %0 ≪ %80. Kök neden §1'de
görülen: girişler iç notalardan keskin değil; giriş öncesi cümleden ~5 sn ileriye dış kestirimin doğal belirsizliği (gerçek
\|d\| p95 215 ms) 150–250 ms'lik giriş hatasıyla aynı büyüklükte. **Karar:** `Ayar.girisRitim = null` (varsayılan kapalı),
YASAKLI Y-55; arayüze ayar eklenmedi. Ölçüt ve hedef gevşetilmedi.
