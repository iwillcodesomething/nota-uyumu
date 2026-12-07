# İnsan parametreleri (K-082 §4.2)

Üreten: `scripts/insan_parametreleri.py` (sürüm 1); ham nicelikler `docs/olcumler/insan-parametreleri.json` (üreteç bunu okur).
Kaynak: hakem etiketli 4 gerçek kayıt (eşliksiz, tek parti), yalnız hakemin UYUYOR dediği notalar;
perde SwiftF0 (hedeften bağımsız), yazılı yer skor JSON'undan. Açık veri kümeleri indirilemedi (zenodo.org ağ
izni yok; `docs/hafiza/VERI-ENVANTERI.md` §D), bu yüzden bütün satırlar bu dört kayıttan.

| Kayıt | Parti | Eşlik | Nota | Doğru (hakem) | Ölçülen | Zaman örneği | Akort genel / aralık / eğim |
|---|---|---|---|---|---|---|---|
| Bisiklet_Bass_yeni.wav | Bas | eşliksiz | 104 | 99 | 98 | 56 | -3.7 c / 8.02 c / -1.59 c/dk |
| K_z_lc_k_-_Alto.m4a | Alto | eşliksiz | 270 | 244 | 175 | 236 | 19.93 c / 10.35 c / -2.15 c/dk |
| K_z_lc_k_-_Soprano.m4a | Soprano | eşliksiz | 368 | 341 | 144 | 328 | 20.7 c / 36.39 c / -0.82 c/dk |
| K_z_lc_klar_Bass_F_rat.mp3 | Bas | eşliksiz | 396 | 360 | 209 | 331 | 28.68 c / 42.39 c / 12.22 c/dk |

**Sınırlar (açıkça):** Tenor partisinin hakem etiketli kaydı yok: Tenor satırı yok, üreteç Tenor için Bas ve Alto
havuzunu birleştirir (varsayım). Eşlikli kayıtta hakem etiketi yok: eşlikli akort kayması ÖLÇÜLMEDİ. Kayıt düzeyindeki
akort satırlarında örnek = kayıt sayısı (en çok 4): dağılım değil, gözlem. Soprano ve Alto tek kayıttan (tek şarkıcı).
n < 30 olan hücreler *italik* ve 'az' işaretli.

İşaretli ölçütlerde (sapma, düşüş) alt uç da gerekir: p5 ve p10 ayrı sütunda.

| Ölçüt | Birim | Parti | Ortanca | p90 | p95 | p5 / p10 | n | Kaynak | Tanım |
|---|---|---|---|---|---|---|---|---|---|
| Vibrato hızı | Hz | Soprano | *4.913* | *5.261* | *5.316* | 4.718 / 4.736 | 4 (az) | Kızılcık Soprano | çekirdekte (sabitlenme → bırakma − 100 ms, ≥ 0,5 sn) 3,5–9 Hz bandındaki tayf tepesi; yalnız vibratolu notalar |
|  |  | Alto | *4.608* | *5.615* | *5.768* | 3.998 / 4.089 | 6 (az) | Kızılcık Alto |  |
|  |  | Bas | *4.12* | *6.079* | *7.156* | 3.644 / 3.705 | 18 (az) | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | *4.272* | *5.75* | *6.635* | 3.683 / 3.809 | 28 (az) | 4 kayıt |  |
| Vibrato genliği (±) | cent | Soprano | *12.318* | *14.434* | *14.821* | 10.415 / 10.696 | 4 (az) | Kızılcık Soprano | aynı bant geçiren bileşenin √2·std'si (yarım tepe-tepe); yalnız vibratolu notalar |
|  |  | Alto | *11.653* | *16.78* | *17.968* | 9.344 / 9.677 | 6 (az) | Kızılcık Alto |  |
|  |  | Bas | *11.899* | *18.093* | *20.379* | 8.374 / 8.593 | 18 (az) | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | *11.937* | *17.987* | *19.385* | 8.506 / 8.907 | 28 (az) | 4 kayıt |  |
| Vibratolu nota payı | oran | Soprano | *ort. 0.444* | — | — | — | 9 (az) | Kızılcık Soprano | bant gücü payı ≥ 0,5 ve genlik ≥ 8 c; ortanca yerine ortalama anlamlıdır |
|  |  | Alto | *ort. 0.4* | — | — | — | 15 (az) | Kızılcık Alto |  |
|  |  | Bas | ort. 0.217 | — | — | — | 83 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | ort. 0.262 | — | — | — | 107 | 4 kayıt |  |
| Çekirdek dalgalanması (hepsi) | cent | Soprano | *10.133* | *13.144* | *14.176* | 6.545 / 6.877 | 9 (az) | Kızılcık Soprano | vibrato bandı genliği, vibratosuz notalar dâhil |
|  |  | Alto | *9.01* | *17.255* | *19.292* | 5.158 / 5.541 | 15 (az) | Kızılcık Alto |  |
|  |  | Bas | 7.266 | 16.694 | 17.967 | 3.037 / 3.872 | 83 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | 7.793 | 16.638 | 18.815 | 3.475 / 4.209 | 107 | 4 kayıt |  |
| Kayarak girişli nota payı | oran | Soprano | ort. 0.197 | — | — | — | 71 | Kızılcık Soprano | legato olmayan girişte ilk iki kare merkezden ≥ 20 c uzak VE sabitlenme ≥ 48 ms (3 kare) |
|  |  | Alto | ort. 0.2 | — | — | — | 70 | Kızılcık Alto |  |
|  |  | Bas | ort. 0.395 | — | — | — | 86 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | ort. 0.273 | — | — | — | 227 | 4 kayıt |  |
| Kayarak girişte alttan payı | oran | Soprano | *ort. 0.643* | — | — | — | 14 (az) | Kızılcık Soprano | kayarak girişlerin alttan olanları |
|  |  | Alto | *ort. 0.786* | — | — | — | 14 (az) | Kızılcık Alto |  |
|  |  | Bas | ort. 0.559 | — | — | — | 34 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | ort. 0.629 | — | — | — | 62 | 4 kayıt |  |
| Kayarak giriş derinliği (alttan) | cent | Soprano | *122.903* | *176.668* | *233.27* | 85.194 / 91.349 | 9 (az) | Kızılcık Soprano | ilk iki kare ortalaması − merkez (işaret çevrilmiş) |
|  |  | Alto | *105.791* | *126.826* | *139.086* | 41.546 / 44.166 | 11 (az) | Kızılcık Alto |  |
|  |  | Bas | *90.561* | *164.079* | *175.719* | 50.07 / 55.719 | 19 (az) | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | 103.058 | 153.386 | 175.719 | 43.642 / 55.719 | 39 | 4 kayıt |  |
| Kayarak giriş süresi (alttan) | ms | Soprano | *96.0* | *128.0* | *128.0* | 64.0 / 64.0 | 9 (az) | Kızılcık Soprano | sesli başlangıç → sabitlenme (11 kare düzleştirilmiş eğri merkezin ±25 c içinde 4 kare) |
|  |  | Alto | *80.0* | *128.0* | *128.0* | 64.0 / 64.0 | 11 (az) | Kızılcık Alto |  |
|  |  | Bas | *96.0* | *147.2* | *160.0* | 76.8 / 92.8 | 19 (az) | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | 96.0 | 131.2 | 145.6 | 64.0 / 64.0 | 39 | 4 kayıt |  |
| Kayarak giriş derinliği (üstten) | cent | Soprano | *35.912* | *75.151* | *79.889* | 23.114 / 25.828 | 5 (az) | Kızılcık Soprano | ilk iki kare ortalaması − merkez |
|  |  | Alto | *31.291* | *54.334* | *57.214* | 25.914 / 26.512 | 3 (az) | Kızılcık Alto |  |
|  |  | Bas | *86.444* | *184.323* | *211.996* | 33.082 / 35.767 | 15 (az) | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | *60.937* | *157.415* | *193.21* | 25.624 / 28.973 | 23 (az) | 4 kayıt |  |
| Kayarak giriş süresi (üstten) | ms | Soprano | *96.0* | *147.2* | *153.6* | 54.4 / 60.8 | 5 (az) | Kızılcık Soprano | sesli başlangıç → sabitlenme |
|  |  | Alto | *64.0* | *76.8* | *78.4* | 49.6 / 51.2 | 3 (az) | Kızılcık Alto |  |
|  |  | Bas | *112.0* | *153.6* | *169.6* | 48.0 / 60.8 | 15 (az) | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | *96.0* | *156.8* | *160.0* | 48.0 / 48.0 | 23 (az) | 4 kayıt |  |
| Sabitlenme süresi (bütün legato olmayan girişler) | ms | Soprano | 0.0 | 96.0 | 120.0 | 0.0 / 0.0 | 71 | Kızılcık Soprano | sesli başlangıç → sabitlenme |
|  |  | Alto | 0.0 | 80.0 | 104.8 | 0.0 / 0.0 | 70 | Kızılcık Alto |  |
|  |  | Bas | 16.0 | 128.0 | 156.0 | 0.0 / 0.0 | 86 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | 0.0 | 112.0 | 128.0 | 0.0 / 0.0 | 227 | 4 kayıt |  |
| Sabitlenme / sesli süre | oran | Soprano | ort. 0.089 | — | — | — | 71 | Kızılcık Soprano | §3 üst sınırı (%40) ile karşılaştırma için |
|  |  | Alto | ort. 0.076 | — | — | — | 70 | Kızılcık Alto |  |
|  |  | Bas | ort. 0.134 | — | — | — | 86 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | ort. 0.102 | — | — | — | 227 | 4 kayıt |  |
| Nota sonu düşüşü | cent | Soprano | *1.488* | *18.825* | *20.334* | -18.738 / -14.083 | 28 (az) | Kızılcık Soprano | son 80 ms ortancası − merkez (arkasından sus/boşluk gelen notalar); eksi = düşüş |
|  |  | Alto | *-5.2* | *15.048* | *28.383* | -31.817 / -24.865 | 24 (az) | Kızılcık Alto |  |
|  |  | Bas | -2.48 | 13.569 | 17.313 | -55.849 / -34.465 | 56 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | -1.164 | 15.574 | 19.795 | -36.326 / -26.14 | 108 | 4 kayıt |  |
| Akort: kaydın genel sapması (eşliksiz) | cent | Soprano | *20.704* | *20.704* | *20.704* | 20.704 / 20.704 | 1 (az) | Kızılcık Soprano | doğru notaların merkez ortancası (yazılıya göre); örnek = kayıt |
|  |  | Alto | *19.93* | *19.93* | *19.93* | 19.93 / 19.93 | 1 (az) | Kızılcık Alto |  |
|  |  | Bas | *12.491* | *25.443* | *27.062* | -2.08 / -0.461 | 2 (az) | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | *20.317* | *26.288* | *27.484* | -0.155 / 3.39 | 4 (az) | 4 kayıt |  |
| Akort kayması aralığı (eşliksiz) | cent | Soprano | *36.395* | *36.395* | *36.395* | 36.395 / 36.395 | 1 (az) | Kızılcık Soprano | ±10 sn kayan ortancanın en büyük − en küçük; örnek = kayıt |
|  |  | Alto | *10.35* | *10.35* | *10.35* | 10.35 / 10.35 | 1 (az) | Kızılcık Alto |  |
|  |  | Bas | *25.203* | *38.952* | *40.67* | 9.735 / 11.454 | 2 (az) | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | *23.373* | *40.591* | *41.49* | 8.367 / 8.717 | 4 (az) | 4 kayıt |  |
| Akort kayması eğimi (eşliksiz) | cent/dk | Soprano | *-0.82* | *-0.82* | *-0.82* | -0.82 / -0.82 | 1 (az) | Kızılcık Soprano | Theil–Sen; örnek = kayıt |
|  |  | Alto | *-2.149* | *-2.149* | *-2.149* | -2.149 / -2.149 | 1 (az) | Kızılcık Alto |  |
|  |  | Bas | *5.315* | *10.835* | *11.525* | -0.896 / -0.206 | 2 (az) | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | *-1.203* | *8.305* | *10.26* | -2.065 / -1.98 | 4 (az) | 4 kayıt |  |
| Nota başına tonlama sapması (kayma çıkarılmış) | cent | Soprano | 0.0 | 20.729 | 30.757 | -41.083 / -31.103 | 144 | Kızılcık Soprano | merkez − ±10 sn kayan ortanca |
|  |  | Alto | 0.071 | 18.472 | 24.496 | -28.93 / -18.427 | 175 | Kızılcık Alto |  |
|  |  | Bas | 0.0 | 23.613 | 29.76 | -42.441 / -27.361 | 307 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | 0.0 | 21.012 | 28.568 | -41.186 / -25.831 | 626 | 4 kayıt |  |
| Zamanlama: giriş sapması | ms | Soprano | -1.308 | 60.214 | 89.733 | -72.473 / -56.0 | 328 | Kızılcık Soprano | sesli başlangıç − yerel tempo doğrusu (±6 komşu, Theil–Sen, yazılı vuruş konumu) |
|  |  | Alto | 0.0 | 66.933 | 86.583 | -192.513 / -101.409 | 236 | Kızılcık Alto |  |
|  |  | Bas | -0.0 | 108.509 | 191.2 | -238.016 / -98.56 | 387 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | -0.0 | 70.857 | 134.836 | -154.737 / -74.571 | 951 | 4 kayıt |  |
| Zamanlama: |giriş sapması| | ms | Soprano | 27.201 | 80.0 | 119.067 | 2.421 / 5.064 | 328 | Kızılcık Soprano | yukarıdakinin mutlak değeri |
|  |  | Alto | 24.636 | 134.613 | 196.106 | 0.654 / 3.752 | 236 | Kızılcık Alto |  |
|  |  | Bas | 33.87 | 221.44 | 365.736 | 2.294 / 5.334 | 387 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | 30.857 | 141.714 | 216.571 | 1.798 / 4.988 | 951 | 4 kayıt |  |
| Zamanlama: bitiş sapması | ms | Soprano | -50.778 | 30.6 | 49.2 | -253.201 / -177.901 | 328 | Kızılcık Soprano | sesli bitiş − yazılı bitişin aynı doğrudaki yeri (eksi = erken bırakma) |
|  |  | Alto | -7.143 | 48.0 | 77.1 | -225.328 / -174.817 | 236 | Kızılcık Alto |  |
|  |  | Bas | -8.0 | 60.8 | 124.13 | -232.797 / -152.607 | 380 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | -19.257 | 47.815 | 80.0 | -234.73 / -169.558 | 944 | 4 kayıt |  |
| Ünlü gecikmesi | ms | Soprano | 0.0 | 16.0 | 32.0 | 0.0 / 0.0 | 52 | Kızılcık Soprano | sessizlikten sonra perde başlamadan önceki perdesiz ama enerjili (taban + 6 dB) kareler; 0 = doğrudan ünlü. Kayıtların dinamik aralığı ≈ 13 dB: yankı/gürültü karışabilir, kaba |
|  |  | Alto | 0.0 | 16.0 | 32.0 | 0.0 / 0.0 | 58 | Kızılcık Alto |  |
|  |  | Bas | 0.0 | 16.0 | 16.0 | 0.0 / 0.0 | 80 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | 0.0 | 16.0 | 32.0 | 0.0 / 0.0 | 190 | 4 kayıt |  |
| Notalar arası boşluk (yazılıda sus yok) | ms | Soprano | 0.0 | 192.0 | 288.0 | 0.0 / 0.0 | 232 | Kızılcık Soprano | sesli bitiş → sonraki sesli başlangıç |
|  |  | Alto | 0.0 | 160.0 | 224.0 | 0.0 / 0.0 | 171 | Kızılcık Alto |  |
|  |  | Bas | 0.0 | 128.0 | 179.2 | 0.0 / 0.0 | 297 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | 0.0 | 160.0 | 224.8 | 0.0 / 0.0 | 700 | 4 kayıt |  |
| Kesik geçişte boşluk (yazılıda sus yok) | ms | Soprano | 112.0 | 288.0 | 336.0 | 16.0 / 32.0 | 101 | Kızılcık Soprano | legato olmayan geçişlerde sesli bitiş → sonraki sesli başlangıç |
|  |  | Alto | 96.0 | 240.0 | 329.6 | 9.6 / 35.2 | 53 | Kızılcık Alto |  |
|  |  | Bas | 104.0 | 256.0 | 298.4 | 0.0 / 16.0 | 68 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | 104.0 | 272.0 | 335.2 | 16.0 / 16.0 | 222 | 4 kayıt |  |
| Nefes boşluğu (≥ 150 ms, yazılıda sus yok) | ms | Soprano | 240.0 | 352.0 | 352.0 | 171.2 / 176.0 | 35 | Kızılcık Soprano | aynı, yalnız ≥ 150 ms |
|  |  | Alto | *216.0* | *374.4* | *433.6* | 160.0 / 160.0 | 20 (az) | Kızılcık Alto |  |
|  |  | Bas | *224.0* | *336.0* | *352.0* | 160.0 / 176.0 | 21 (az) | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | 224.0 | 352.0 | 368.0 | 160.0 / 160.0 | 76 | 4 kayıt |  |
| Kesintisiz (legato) geçiş payı | oran | Soprano | ort. 0.565 | — | — | — | 232 | Kızılcık Soprano | yazılıda sus olmayan ardışık notalarda sesin kesilmediği geçişler |
|  |  | Alto | ort. 0.69 | — | — | — | 171 | Kızılcık Alto |  |
|  |  | Bas | ort. 0.771 | — | — | — | 297 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | ort. 0.683 | — | — | — | 700 | 4 kayıt |  |
| Legato geçiş süresi | ms | Soprano | *32.0* | *256.0* | *261.6* | 26.4 / 32.0 | 14 (az) | Kızılcık Soprano | farklı perdeli kesintisiz geçişte aralığın %15 → %85'i |
|  |  | Alto | *16.0* | *272.0* | *272.0* | 0.0 / 0.0 | 20 (az) | Kızılcık Alto |  |
|  |  | Bas | 64.0 | 262.4 | 283.2 | 16.0 / 32.0 | 67 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | 64.0 | 272.0 | 272.0 | 0.0 / 16.0 | 101 | 4 kayıt |  |
| Legato geçişte hedefi aşma | cent | Soprano | *40.523* | *94.091* | *106.99* | 5.231 / 9.099 | 14 (az) | Kızılcık Soprano | %85'ten sonraki 150 ms içinde hedefin ötesine en büyük taşma |
|  |  | Alto | *52.051* | *176.165* | *200.874* | 4.78 / 7.341 | 20 (az) | Kızılcık Alto |  |
|  |  | Bas | 18.486 | 84.426 | 114.049 | 0.0 / 3.124 | 67 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | 23.761 | 108.546 | 169.742 | 0.0 / 4.235 | 101 | 4 kayıt |  |
| Kısa süreli titreme, bas aralığı (< Sol3) | cent | Bas | 6.821 | 15.608 | 18.245 | 2.583 / 3.081 | 158 | Bisiklet Bas + Kızılcıklar Bas | çekirdekte perde − 5 karelik kayan ortalama, std |
|  |  | Hepsi | 6.821 | 15.608 | 18.245 | 2.583 / 3.081 | 158 | 4 kayıt |  |
| Kısa süreli titreme, Sol3 ve üstü | cent | Soprano | 7.576 | 19.699 | 25.498 | 2.966 / 3.482 | 107 | Kızılcık Soprano | aynı |
|  |  | Alto | 5.019 | 15.591 | 19.251 | 2.592 / 2.944 | 139 | Kızılcık Alto |  |
|  |  | Bas | 4.313 | 11.962 | 14.957 | 1.328 / 1.696 | 78 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | 5.417 | 16.013 | 21.256 | 1.885 / 2.574 | 324 | 4 kayıt |  |
| ±50 c dışı çekirdek karesi, bas aralığı | oran | Bas | 0.0 | 0.103 | 0.125 | 0.0 / 0.0 | 158 | Bisiklet Bas + Kızılcıklar Bas | çekirdek karelerinden merkezden > 50 c olanların payı |
|  |  | Hepsi | 0.0 | 0.103 | 0.125 | 0.0 / 0.0 | 158 | 4 kayıt |  |
| ±50 c dışı çekirdek karesi, Sol3 ve üstü | oran | Soprano | 0.0 | 0.125 | 0.148 | 0.0 / 0.0 | 107 | Kızılcık Soprano | aynı |
|  |  | Alto | 0.0 | 0.106 | 0.125 | 0.0 / 0.0 | 139 | Kızılcık Alto |  |
|  |  | Bas | 0.0 | 0.059 | 0.118 | 0.0 / 0.0 | 78 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | 0.0 | 0.111 | 0.125 | 0.0 / 0.0 | 324 | 4 kayıt |  |
| Oktav katlanan kare payı (perde kestirimi) | oran | Soprano | 0.0 | 0.0 | 0.044 | 0.0 / 0.0 | 144 | Kızılcık Soprano | SwiftF0 karesi yazılıdan > 600 c, ±1200 ile katlanınca < 300 c |
|  |  | Alto | 0.0 | 0.0 | 0.044 | 0.0 / 0.0 | 175 | Kızılcık Alto |  |
|  |  | Bas | 0.0 | 0.0 | 0.058 | 0.0 / 0.0 | 307 | Bisiklet Bas + Kızılcıklar Bas |  |
|  |  | Hepsi | 0.0 | 0.0 | 0.055 | 0.0 / 0.0 | 626 | 4 kayıt |  |

Eşlikli akort kayması: ölçülemedi (etiketli eşlikli kayıt yok; jentends_le_moulin.mp3 ve Bisiklet çalışma
kayıtları çok sesli, hakem etiketi yok). Üreteçte eşlikli kayıtta kayma eşliksiz dağılımın yarısıyla sınırlanır
(varsayım, `scripts/insan_korist.py` KAYMA_ESLIKLI_CARPAN).


## Doğrulama: sentetik külliyat aynı ölçümle (insan-dogrusu-v1, doğru eşler)

`python3 scripts/insan_parametreleri.py --dogrula testdata-ozel/insan-dogrusu-v1` (60 kayıt, yalnız hatasız
notalar; etiketteki sesli başlangıç/bitiş kullanılır). Amaç: üretecin örneklediği dağılım ölçüldüğünde gerçeğe yakın
mı? Fark büyükse üreteç ayarı değil, bu tablo bildirilir.

| Ölçüt | Gerçek ortanca / p90 (n) | Sentetik ortanca / p90 (n) |
|---|---|---|
| vibrato_var (ortalama) | 0.262 / 1.0 (107) | 0.194 / 1.0 (527) |
| vibrato_hz | 4.272 / 5.75 (28) | 4.578 / 6.219 (102) |
| vibrato_c | 11.937 / 17.987 (28) | 11.441 / 15.494 (102) |
| cekirdek_dalga_c | 7.793 / 16.638 (107) | 5.262 / 12.6 (527) |
| giris_kayma_var (ortalama) | 0.273 / 1.0 (227) | 0.374 / 1.0 (631) |
| sabitlenme_ms | 0.0 / 112.0 (227) | 0.0 / 112.0 (631) |
| son_dusus_c | -1.164 / 15.574 (108) | -0.228 / 18.092 (448) |
| unlu_gecikme_ms | 0.0 / 16.0 (190) | 0.0 / 0.0 (485) |
| dogal_sapma_c | 0.0 / 21.012 (626) | 0.0 / 19.28 (1147) |
| titreme_ust_aralik_c | 5.417 / 16.013 (324) | 3.485 / 8.615 (1037) |
| titreme_bas_araligi_c | 6.821 / 15.608 (158) | 3.477 / 5.966 (108) |
