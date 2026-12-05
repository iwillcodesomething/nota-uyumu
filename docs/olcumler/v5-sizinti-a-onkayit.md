# v5 referans üstü — sızıntı çıkarma (a): kendi uyarlamalı süzgecimiz + Wiener, ÖN-KAYIT EKİ (K-076 m.3(a), 05.12.2026)

Ana ön-kayıt `v5-refustu-onkayit.md`'ye ektir; ölçütleri ondan alır, gevşetmez. Bu belge ölçümden ÖNCE commit edilir.
Seçim (parametre) yalnız `dev`; `test` kilometre taşında bir kez. Her satırda değ. yok (gri) oranı verilir; gri oranını
yükselterek gelen iyileşme sayılmaz. Gerçek kayıt sentetikle çelişirse gerçek kazanır.

## 1. Yöntem (`core/.../kontrol/SizintiGiderici.kt`, commonMain saf Kotlin; Android + web ortak)

Girdi: kayıt `y`, HİZALANMIŞ çalınan referans `x` (kayıt zaman çizgisinde; hizalama ve saat kayması doğrusal düzeltmesi
başka ajanın `ReferansHizalama`'sı — bu iş onu varsayar), örnekleme hızı. Çıktı: temizlenmiş kayıt + kare başına kalıntı
oranı (API'nin parçası, §3).

- STFT alanı (pencere üst sınırı 64 ya da 128 ms, 2'nin kuvveti; atlama pencere/4; kök-Hann analiz/sentez). Her bölmede (bin) evrişimli
  aktarım işlevi (CTF): `Ŷ(k,l) = Σ_{m=0}^{K-1} H_k(m) X(k, l-m+D)`, K = süzgeç süresi / atlama (≥ 250 ms yankı kuyruğu),
  D = nedensel olmayan pay (hizalama hatası için, ≈ 20 ms). Bölmeler arası (çapraz bant) terim yok sayılır; hoparlör doğrusal
  olmayanlığı (hafif tanh doyma) yalnız kalıntı kestirimine (Wiener) bırakılır.
- Uyarlama: bölme başına NLMS (bölümlenmiş blok frekans alanı süzgecinin STFT eşdeğeri), değişken adım + çift konuşma
  denetimi (Valin 2007 MDF tarzı): `μ(k,l) = clamp(η_k(l)·|Ŷ|² / |E|², μmin, μmax)`; `η` (sızıntı katsayısı) |E|² ile |Ŷ|²'nin
  yinelemeli kovaryansından. Korist sesliyken |E|² büyür → adım küçülür.
- İKİ GEÇİŞ, nedensel olmayan: geçiş 1 kaydı SONDAN BAŞA uyarlar (süzgeç kaydın başında yakınsamış olur), ~1 sn aralıkla
  süzgeç anlık görüntüsü ve bölme başına artık güç saklanır. Geçiş 2 BAŞTAN SONA, geçiş 1'in son süzgeciyle başlar ve aynı
  kuralla uyarlanır; çıkarmada kullanılan süzgeç = ileri süzgeç ile geri anlık görüntüsünün (doğrusal ara değerli) artık güce
  ters orantılı ağırlıklı ortalaması (yumuşatılmış süzgeç; saat kayması kalıntısını izlemeyi uyarlama sürdürür).
- Wiener son süzgeci: kalıntı PSD `R(k,l) = η̂_k·|Ŷ(k,l)|²` (+ süzgeç kuyruğundan üstel geç yankı terimi), `η̂_k` kaydın
  TAMAMINDAN (|E|², |Ŷ|² kovaryansı / var(|Ŷ|²), [ηmin, 1]); kazanç karar-güdümlü `G = max(Gmin, ξ/(1+ξ))`.
  Koristin partisi referanstaysa korist |Ŷ|² ile ilintili olur → η̂ büyür → kalıntı FAZLA kestirilir (gri yönüne, güvenli).

## 2. Parametre ızgarası (yalnız dev'de seçilir)

| Parametre | Değerler |
|---|---|
| süzgeç süresi | 300, 500 ms |
| STFT penceresi (üst sınır) | 64 ; 128 ms |
| μmax / μmin | 0,3 / 0,02 ; 0,1 / 0,01 |
| ηmin (Wiener) | 0,01 ; 0,03 |
| Gmin (Wiener tabanı) | 0,1 ; 0,2 |
| nota kalıntı eşiği (korist / kalıntı, dB) | 0 ; 3 ; 6 |
| Wiener | açık ; kapalı (yalnız süzgeç) |
| ηtavan (η̂ üst sınırı; koristin partisi referanstayken şişmeye karşı) | 1,0 (sınırsız) ; 0,1 ; 0,03 |
| kalıntı güvenlik payı (dB) | 0 ; 3 |
| η̂ kestirimi | kovaryans ; bant grubu (16) oran yüzdeliği q = 0,1 ; 0,25 |

Ek (05.12, ölçümden önce; birim sentetikte görüldü: kovaryans η̂ aynı parti korist varken şişiyor, tek tük notada yerel
kalıntı η̂'nın 4 katı): ηtavan ve güvenlik payı ızgaraya eklendi; kalıntı oranı bant toplamında çıkarma + R' oldu.

Sabit: D ≈ 20 ms, anlık görüntü aralığı ≈ 1 sn, analiz bandı 100–5000 Hz (kalıntı oranı için).

## 3. Kalıntı oranı ve gri kararı (API; K-076 §4 kritik risk)

Kare başına `oran_dB(l) = 10·log10(max(Σ_k |E|² / Σ_k R' − 1, 10⁻⁶))` ([−60, 60]; bant 100–5000 Hz; Σ R' ≈ 0 iken +60),
`R'(k,l) = pay · max(R(k,l), ½R(k±1,l), ρ·R'(k,l−1))`: komşu bölme (çapraz bant + doğrusal olmayan sızıntı) ve sönen kuyruk;
ρ geri süzgecin doğrudan yol sonrası musluk enerjisi eğiminden ([0,3; 0,9]). Wiener kazancı R ile (R' değil). Nota için:
notanın kayıt aralığındaki karelerin ORTANCA oranı < eşik → nota DEGERLENDIRILEMEDI (`GriNeden.ESLIK`), asla DOGRU/HATALI
(kalıntı baskın). Motor bayrağı `SembolikKontrolMotoru.Ayar.sizintiGiderici` (varsayılan null = KAPALI; bayraksızken motor
bit bit aynı). Bayrak açıkken kayıt düzeyi "eşlik nedeniyle güvenilir değil" yalnız gri (ESLIK) > %10 iken (K-076).

## 4. Ölçütler ve seçim kuralı

Zorunlu (motor + `testdata-ozel/kontrol-refustu` dev, kuyruktan): **M-RU.2** (korist susarken puanlanan ≤ %1, yeşil = 0)
ve **M-RU.4** (yakalama ≥ %98; koristin partisi referanstayken ayrıca ≥ %98). Bunlar tutan yapılandırmalar içinde sırayla
**M-RU.3** (haksız ≤ %5) ve **M-RU.5** (gri ≤ %10) — önce hedefi tutan, eşitlikte gri oranı düşük olan. M-RU.7 gerilemez.

Vekil (birim test, sentetik; yalnız yönlendirme, seçim ölçütü değil):
- **ERLE** (dB) = 10·log10(P(sızıntı) / P(çıktı)), korist SUSARKEN, referansın etkin olduğu kareler.
- **SDR** (ölçek değişmez) çıktı ↔ korist hedefi ve ΔSDR = SDR(çıktı) − SDR(giriş), korist sesliyken.
- Korist susarken kalan enerji (dB, girişe göre) ve o kareler/notalarda kalıntı oranı; ayırt edicilik: korist susan vs
  söyleyen notaların oranı (aynı parti hoca sesi referanstayken), eşikte yanlış "korist var" oranı.
- Hız: 3 dk kayıt JVM süresi; S25+ tahmini = JVM × 1,5 (tahmin, ölçüm değil).

Ürüne açma (bayrak varsayılan AÇIK) yalnız M-RU.2 ve M-RU.4 dev'de tutarsa; tutmazsa bayrak kapalı, YASAKLI'ya Y-60'tan.

## 5. Önceki deneme farkı (Y-17, K-017)

Y-17: PBFDAF canlı (nedensel) Söyle puanlamasında, sentez tınısı + hedefi bilen perdenin üstüne; iyileştirmedi. Fark: (1)
burada çıkarmasız motor eşlikli kaydın tamamını gri sayıyor (teşhis §4) — taban çok düşük; (2) çevrimdışı iki geçiş, geri +
ileri yumuşatılmış süzgeç, nedensel olmayan pay; (3) hedef nota maskesi yerine kovaryansa dayalı değişken adım; (4) kalıntı
oranıyla nota düzeyi gri koruması (asla yeşil). (b) ajanı hazır AEC'yi (Speex/AEC3), (c) nota bilgili NMF'yi bu çıktının
üstünde ölçer.

## 6. Duman sonucu (05.12; ön-kayıt sonrası, SEÇİM DEĞİL; kâhin hizalama, varsayılan ayar: pencere 128 ms, süzgeç 300 ms, q 0,25, eşik 6 dB)

`KONTROL_REFUSTU=1 KONTROL_REFUSTU_KUME=duman KONTROL_REFUSTU_SIZINTI=a` (10 örnek; çıktı `sonuc/duman/refustu-sizinti-a.md`).
Taban (çıkarmasız) → (a): ANA yer %50 → %100 (değ. yok %50 → %0); gri %100 → %75; yakalama %0 → %50 (n=8, değ. yok %50);
haksız — → %9,1 (değ. yok %77); güvenilmez %100 → %83. Koristin partisi referansta yokken gri %39,5 / yakalama %100 (n=4);
VARKEN gri %100 (kalıntı korunağı her notayı gri yaptı: güvenli yön, ayırt edemiyor). Susar (2): puanlanan 0, yeşil 0.
Kulaklıklı (1): gri %100 (sızıntı yokken süzgeç koristin aynı partisini referanstan öğreniyor → kalıntı fazla kestirimi).
Birim sentetik vekiller: ERLE 20–23 dB (rt60 0,2–0,9; aac 64 23,5 / opus 24 20,5), ΔSDR +3…+9 dB; saat kayması kalıntısı
±%0,001 → ERLE 22 dB, düzeltilmemiş %0,01 → 11,7 dB, %0,1 → 4,5 dB (doğrusal düzeltme hizalamada şart); 3 dk 22,05 kHz JVM 3,0 sn.
Dev ızgarası kuyruktan (ölçüm yapılmadı).
