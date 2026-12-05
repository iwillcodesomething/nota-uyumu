# v5 bölüm düzeyi ritim uyarısı (K-072) — ön-kayıt (ölçümden ÖNCE commit)

Tarih: 05.12.2026. Dal `v5-bolum-ritim` (taban a098563, v5-kontrol). Ekrem kararı (K-072): tek notalık 100 ms ritim
kırmızısı yerine BÖLÜM düzeyinde birikimli ritim uyarısı (acele, sürükleme, erken/geç giriş). Tek notanın ERKEN/GEC
kırmızısı nota renginden kalkar (perde kararı değişmez). Sözleşme `KontrolSonucu.kt` DEĞİŞMEZ. **Seçim yalnız dev; test
yarısına dokunulmaz.** Bu belge dev ölçümünden önce yazıldı; §4–§5 sonradan değiştirilmez (değişirse tarihli Ek).

## 1. Doğal sapmanın modeli (gerçek kayıt; `scripts/kontrol_bolum_ritim.py`, ses okunmaz, yalnız özet)

Veri `v5-ritim-onkayit.md` §1 ile aynı (Ekrem'in 5 tek parti kaydı, etiketli nota başları `dogru`).

a) **Gürültü düzeyi:** σ = 40 ms (gerçek σ_MAD 40,5; v5-ritim-onkayit). Kayıt başına σ̂ motorun iki komşulu sapmasından
   (σ̂_z / √1,5; z = e_j − (e_{j−1} + e_{j+1})/2 bağımsızlıkta 1,5σ² varyanslı); kullanılan σ = max(40, σ̂).
b) **Bağımsızlık denetimi:** ±8 dörtlük Huber doğrusu artıklarının gecikme 1–3 özilintisi, aynı ızgarada bağımsız
   N(0, 40 ms) benzetimiyle (200 tekrar) uydurmanın kendi ilintisinden arındırıldı. Ağırlıklı ρ̂ (düzeltilmiş) =
   +0,02 / −0,04 / +0,06 (kayıt başına ρ1 −0,12 … +0,15; Bisiklet n 14). Sonuç: notalar arası bağımsızlık yaklaşık
   tutuyor; k notalık ortalamanın varyans şişmesi VIF(4) 1,06, VIF(6) 1,09, VIF(8) 1,11 → **VIF = 1,1** kullanılır.
c) **Doğal yerel tempo oynaması (bağımsızlık modelinin tutmadığı yer):** önceki 8 notanın doğrusundan h sn ileriye dış
   kestirim hatası gürültü modelinden büyük: σ_MAD 66 / 105 / 145 ms (h 2–4 / 4–6 / 6–9 sn) — gürültü modeli 56 / 67 / 78.
   Fazla varyans (κ·h)²: κ = 0,0115 / 0,0161 / 0,0162 (ortanca 0,0115). Pencerelerin tipik ufku 3–9 sn olduğundan
   **κ = 0,016** (korunumlu üst değer). Yani doğal şarkıcı yerel tempoyu ~%1,6 oynatır; acele/sürükleme bundan ayrılmalı.

## 2. Uyarı ölçütü (`core/.../kontrol/BolumRitim.kt`; Python eşi `scripts/kontrol_bolum_ritim.py`)

Girdi: motorun ölçtüğü nota başları (değerlendirilemedi, eksik ve kapsanan notalar hariç), yazılı zaman, bükme temposu τ.
1. **Bölüm sınırı:** ardışık iki nota başı arası beklenenden (yazılı × τ) ≥ 0,35 sn uzunsa (fermata, nefes; 6σ√2) ya da
   ≥ 4 sn ölçülmemiş aralık. R-3: serbest uzatma ritim hatası sayılmaz; sınırın iki yanı karşılaştırılmaz.
2. **Test:** her başlangıç st için bağlam = aynı bölümde önceki ≤ 8 (≥ 4) nota, Huber doğrusu (δ = 1,5σ); pencere = st'den
   k ∈ {4, 6} nota (bölüm sonunda ≥ 4). m = pencere artıklarının (ortancaya göre ±3σ kırpılmış) ortalaması;
   z = m / √(σ²·(VIF/k + 1/K + h²/Sxx) + (κ·h)²), h = pencere ortası − bağlam ortası (yazılı sn).
3. **Uyarı:** |z| ≥ c. Aynı yönlü örtüşen/bitişik pencereler birleşir (miktar en güçlü pencereden). Ters yönlü bir uyarı,
   önceki uyarının bölgesi bağlamına giriyorsa (başı önceki uyarının sonundan ≤ 8 nota sonra) düşer (acele bitince
   temponun dönmesi "sürükleme" sayılmaz).
4. **c, ön-kayıtlı ızgaradan dev'de seçilir:** c ∈ {3,0; 3,5; 4,0; 4,5}; seçim kuralı: dev temiz kümede haksız blok oranı
   ≤ %2 VE gerçek 5 kayıtta (A3 tempo sıçramaları bölüm sınırı, §4 c) haksız blok oranı ≤ %2 olan EN KÜÇÜK c. Hiçbiri
   tutmazsa c = 4,5 ve "tutmadı" raporlanır. Analitik dayanak: Gauss H0'da pencere başına iki yönlü p (c = 3,5) 4,7·10⁻⁴.
5. **Sözleşmede ifade:** uyarı = `KontrolHatasi(tur = ERKEN | GEC, olcuBas..olcuSon, notaIndeksleri = bölge notaları,
   yon −1 önde / +1 geride, miktarMs = işaretli ortalama kayma, kayitBas/Son)`. Notalar renklerini yalnız perdeden alır
   (bölge notaları DOĞRU kalabilir). Gösterilen tür (`BolumRitim.tur`) mevcut alanlardan: bölgenin ilk notasından önce
   kayıtta ≥ 0,25 sn sessizlik → erken/geç giriş, yoksa acele/sürükleme. Yeni alan yok; sözleşme değişmez.
6. Tek nota ERKEN/GEC kararı (`Ayar.notaRitim`) varsayılan kapalı; eski davranış yalnız karşılaştırma için
   (`KONTROL_NOTA_RITIM=1`). Ritim belirsizlik bandı grisi de yalnız eski davranışta (ritim artık notayı griye çekmez).

## 3. Külliyat eki (dev yalnız; `scripts/kontrol_kulliyat.py --ritim N`)

r2 dev 150 (`testdata-ozel/kontrol-ritim-r2`, ayrı kökte, değişmez) + yeni kök `testdata-ozel/kontrol-bolum-r3/dev`:
96 `ritim` koşulu örneği (kr-0000…; dev eserlerinden, tohum 6060 + 50 000 + i, tam kapsam, en çok notalı parti; perde
hatası yok, gürültü/eşlik yok). Kayıt başına 1 (< 40 sn) ya da 2 bölüm hatası, hepsi KALICI (şarkıcı yeni konumdan sürer):
ACELE α (6 nota boyunca hız 1 → 1+α doğrusal; D = 6 nota aralığı 3–15 sn, içinde fermata yok), SURUKLEME α (süre çarpanı
1 → 1+α), ERKEN_GIRIS / GEC_GIRIS Δ (ölçü başı notadan itibaren −Δ / +Δ; önceki nota fermatalı değil; sentetik eserlerde
yazılı sus yok, giriş = ölçü başı). Boylar: büyük = α 0,20 / Δ 250 ms, küçük = α 0,10 / Δ 150 ms. Test kümesi üretilmez.
Varsayım: sentetik eserler seyrek (ortanca 0,53 nota/sn; 6 nota ≈ 11 sn) — gerçek koro partilerinden (≈ 2–3 nota/sn)
zor; yakalama gerçekte daha yüksek, haksız uyarı riski (uzun ufuk → κ·h büyük) burada daha düşük olabilir.

## 4. Ölçütler (KontrolKulliyatTest → kontrol.json `bolum_ritim`; `NotaDegerlendirme.bolumTopla`)

a) **Haksız ritim uyarısı (birincil, hedef ≤ %2):** temiz küme = yeri olan, eşliksiz, külliyatta ERKEN/GEC ya da bölüm
   ritim hatası EKLENMEMİŞ kayıtlar (temiz, gürültü, ton_sabit, ton_yavas ve yalnız perde/eksik/fazla hatalı kayıtlar).
   Birim = **4 ölçülük blok** (çalınma ölçüsü 1–4, 5–8, …; doğruluktaki notalardan). Blok değerlendirilir: kaydın yeri
   bulundu ve blokta ≥ 4 değerlendirilen motor notası; aksi halde değerlendirilemedi. Haksız = içinde (ölçü aralığı değen)
   ERKEN/GEC hatası olan blok / değerlendirilen blok. Önce (eski motor) için aynı tanım: tek nota ERKEN/GEC kırmızısı olan
   blok. İkincil (hedefsiz): kayıt düzeyi haksız (≥ 1 uyarılı kayıt / değerlendirilen kayıt). Değ. yok her satırda.
b) **Yakalama:** bölüm hatası yakalandı = aynı yönlü ERKEN/GEC uyarısı hata aralığına [kayıt_bas − 0,5, kayıt_son + 2,0]
   sn değiyor. Değ. yok = yer bulunamadı ya da hata aralığında < 4 değerlendirilen nota. **Hedefler: büyük boy (α 0,20,
   Δ 250) yakalama ≥ %80; küçük boy (α 0,10, Δ 150) ≥ %40.** Tür doğruluğu (acele/sürükleme vs giriş) raporlanır, hedefsiz.
   Tek nota ERKEN/GEC (r2; ±100/±200 ms): aynı yönlü uyarı notaya ±0,3 sn içinde değiyor mu — raporlanır, hedefsiz
   (K-072: tek nota kayması artık uyarı konusu değil).
c) **Gerçek kayıt denetimi** (yalnız etiketli nota başları; motor yok): aynı ölçüt Python eşiyle, birim 16 dörtlük blok;
   A3 tempo sıçramaları (`sicramalar`, yazılı tempo değişimi / ölçü uzunluğu farkı) bölüm sınırı sayılır (motor yazılı
   tempo haritasını bilir); sıçramasız da raporlanır. Bu kayıtlar ritim hatasız varsayılır (Ekrem'in kendi kaydı;
   gerçek hata içerebilir — varsayım).
d) Öbür satırlar (yer, perde/oktav/eksik yakalama, tür, haksız temiz/gürültü/HEPSI nota düzeyi, eşlik, ton): r2 dev 150'de
   önce (a098563, `KONTROL_NOTA_RITIM=1`) / sonra; değ. yok her satırda. Beklenen: nota düzeyi haksız ceza ERKEN/GEC payı
   kadar düşer (r2: HEPSI 25 kırmızı ERKEN+GEC), değ. yok ritim bandı grisi kadar düşer; perde/oktav/eksik ≈ aynı.

## 5. Kabul ve geri alma

Kabul: (a) ≤ %2 (seçilen c'de) ve (b) büyük boy ≥ %80. Biri tutmazsa sonuç "tutmadı" olarak raporlanır; ölçüt ve hedef
gevşetilmez. Haksız tutar ama yakalama tutmazsa uyarı yine de açık kalabilir (K-072 ürün kararı: tek nota kırmızısı
kalkar), karar Ekrem'e sorulur; haksız tutmazsa bölüm uyarısı kapatılır (`bolumRitim = null`), YASAKLI Y-54'ten.
