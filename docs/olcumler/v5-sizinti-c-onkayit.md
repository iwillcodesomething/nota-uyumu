# v5 Kontrol — referans üstüne kayıt, yöntem (c): nota bilgili kalıntı temizleme — ön-kayıt EK'i (K-076 3c, 05.12.2026)

Ana ön-kayıt: `docs/olcumler/v5-refustu-onkayit.md` (külliyat §1, ölçütler §2). Bu ek ölçümden ÖNCE commit edilir; ölçüt
gevşetilmez; seçim yalnız `dev` yarısında, `test` kilometre taşında bir kez. Her satırda değ. yok oranı verilir.

## 1. Yöntem (`KalintiTemizleyici`, commonMain, saf Kotlin, ağ yok)

Girdi: kayıt — ham kayıt YA DA (a) uyarlamalı süzgeç/Wiener ya da (b) hazır AEC çıktısı (aynı arayüz, `FloatArray`); çalınan
referans dosyası; referans ↔ kayıt hizası (parçalı: kayıt başı/sonu, referans başı, hız; üründe `ReferansHizalama`, ölçümde
§3); referansın notadaki yeri (eser saniyesi = referans saniyesi − baş boşluğu); eser ve koristin partisi.

Model (doğrusal STFT büyüklüğü, ~90 ms Hann, %75 örtüşme, 5 kHz'e kadar; KL ıraksaması, çarpımsal güncelleme):
`V ≈ L + K + N`.
- `L(k,t) = Σ_τ G(k,τ)·P(k,t−τ)`: P referansın kayıt zamanına hizalanmış spektrogramı; G frekansa ve kısa gecikmeye (−2…+12
  kare, ≈ −0,1…+0,7 sn) bağlı aktarım işlevi (hoparlör + oda + mikrofon + kalan hizalama hatası). Bu "referans spektrogramı
  aktarım işleviyle ölçeklenmiş" bileşendir: referanstaki bütün partiler + piyano (koristin kendi partisi dahil) şablonu
  bilinen tek bileşende; G zamanla değişmez (yalnız kutu × gecikme parametre), bu yüzden korist enerjisini zamanla izleyemez.
- `K = W·H`: koristin yazılı perde aralığı ± 13 yarım ses (oktav ve perde hatası dahil) için harmonik tarak şablonları; W ilk
  10 yinelemede sabit, sonra uyarlanır. Nota bilgisi: perde kümesi koristin partisinden; nota başına oran penceresi
  hiza + yazılı notadan / motorun ölçtüğü perdeden.
- `N`: düz gürültü/ünsüz bileşeni (korist tarafında kalır, orana girmez).
- Temizlenmiş kayıt: Wiener maskesi `M = (K+N)^p / ((K+N)^p + (β·L)^p)`, ISTFT. 5 kHz üstüne karenin üst bant maskesi.
- **Nota başına kalıntı oranı (K-076 §4):** temizlenmiş sesteki korist kestirimi / kalan sızıntı, `Σ(M·K)² / Σ(M·L)²`, notanın
  kayıt penceresinde, motorun temizlenmiş sesten ÖLÇTÜĞÜ perdenin ilk 6 harmoniğinde (yarım ses kutuları). Referansta koristin
  kendi partisi varken: korist susuyorsa ölçülen perde hocanın kalıntısıdır, o kutularda K ≈ 0 → oran düşük → nota gri; korist
  yanlış söylüyorsa ölçülen perde hocanınkinden farklı kutularda → oran yüksek → değerlendirilir. Oran < eşik: nota
  `DEGERLENDIRILEMEDI` (`GriNeden.ESLIK`), asla yeşil.

Motor entegrasyonu (`SembolikKontrolMotoru.Ayar.kalinti`, varsayılan **null = KAPALI**; bayraksız davranış bit bit aynı):
çalınan referans ve hiza varsa kayıt temizlenir → çıkarım temizlenmiş sesten → ölçülen her nota (ve FAZLA_NOTA adayı bölüt)
oran eşiğinin altındaysa gri; eksik nota kararı için gri komşu "sesli" sayılmaz. Bayrak açıkken kayıt düzeyi K-051 eşlik
kapısı (eşlik puanı ≥ 0,08) yerine K-076 kuralı: kalıntı nedeniyle gri nota oranı > %10 → "eşlik nedeniyle güvenilir değil"
(mevcut davranış: notalar gri, hata yok).

## 2. Parametre ızgarası (yalnız dev'de seçilir)

| Parametre | Değerler |
|---|---|
| Girdi | ham kayıt; (a) çıktısı; (b) çıktısı (hazır oldukça; yoksa yalnız ham) |
| Oran eşiği `oranEsikDb` | −3, 0, **3**, 6 dB (tek koşuda hepsi; temizleme ortak) |
| Maske üssü `p` | 1, **2** |
| Sızıntı çarpanı `β` | **1**, 2 |
| Aktarım gecikmesi `gecikmeSonra` | 8, **12**, 16 kare |
| Yineleme | 30 (sabit) |

Kalın: başlangıç (birim testlerde kullanılan) değerleri; seçim değildir.

## 3. Hiza varsayımı

Hizalama ayrı ajanda (`ReferansHizalama`). Bu ekin ölçümünde hiza `dogruluk.json` `refustu.referans_yeri.parcalar`dan
(bilinen) verilir: sonuç (c)'nin hizalama hatasız ÜST SINIRIdır; ürün sayısı hizalamayla birlikte ayrıca ölçülür. Yer
(M-RU.1) motorun kendi yer bulmasıdır (hiza motorun yer kararına girmez).

## 4. Seçim kuralı ve ölçütler (ana ön-kayıt §2'den, değişmez)

1. Zorunlu: M-RU.2 (korist susarken puanlanan ≤ %1, yeşil = 0) VE M-RU.4 (yakalama ≥ %98; ayrıca referansta koristin
   partisi varken ≥ %98).
2. Zorunluları geçen ayarlar arasında en düşük M-RU.3 (haksız ≤ %5), eşitlikte en düşük M-RU.5 (gri ≤ %10), sonra en ucuz.
3. Hiçbiri zorunluları geçmezse: gerekçeli ENGEL, `YASAKLI-YONTEMLER` Y-62'den itibaren; değ. yok'u yükselterek gelen
   iyileşme sayılmaz (M-RU.5 ve M-RU.6 her satırda raporlanır).
4. Ayrıca: M-RU.7 (eşliksiz ve kulaklıklı alt küme gerilemez; bayrak yalnız çalınan referans + hiza varken etkin),
   M-RU.8 süre (3 dk kayıt, JVM; S25+ ayrıca).
5. (a)/(b) çıktısıyla birleşim ölçülürse aynı kural; ham girdiyle kıyas aynı tabloda.

Birim testler (sentetik, telifsiz; `KalintiTemizleyiciTest`): korist susarken (referansta kendi partisi var/yok) eşik üstü
nota 0; aynı parti referanstayken doğru + yanlış söyleyen koristin notaları ile susan koristin kalıntısı arasında AUC ≥ 0,98 ve
yanlış söylenen notaların hepsi eşik üstü; temizleme korist SDR'sini ≥ 3 dB artırır; ön temizlenmiş girdi aynı arayüzden.

## 5. Koşu

Duman (yalnız yol doğrulaması, seçim değil): `KONTROL_REFUSTU=1 KONTROL_REFUSTU_KUME=duman KONTROL_REFUSTU_KALINTI=1`.
Dev (kuyruktan; ızgaranın her (p, β, gecikme) noktası bir iş, eşikler aynı işte):
`python3 scripts/olcum_kuyrugu.py ekle ...` (komut DEVIR/rapor'da).
