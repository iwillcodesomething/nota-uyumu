# v5 Kontrol — referans üstüne kayıt: ön-kayıt (K-076, 05.12.2026)

Bu belge ölçümden ÖNCE commit edilir. Ölçütler K-076/DoD'dan alınır, gevşetilmez. Seçim (eşik, yöntem) yalnız `dev`;
`test` yarısı kilometre taşında bir kez. Her satırda "değerlendirilemedi" (değ. yok) oranı verilir; değ. yok'u yükselterek
gelen iyileşme sayılmaz. Gerçek kayıt sonucu sentetikle çelişirse gerçek kazanır.

## 1. Külliyat `testdata-ozel/kontrol-refustu` (telifsiz, betikle üretilir, commit edilmez)

Kaynak eserler ve dev/test ayrımı mevcut Kontrol külliyatıyla aynı (`kulliyat_nota.kume`, eser SHA-1); mevcut
`testdata-ozel/kontrol` DEĞİŞMEZ. Her örnek: `kayit.m4a|ogg|wav` (koristin telefon kaydı), `referans.<uzantı>` (uygulamaya
verilen, çalınan dosyanın kendisi), `dogruluk.json` (mevcut alanlar + `refustu{}`).

Referans türleri (çalınan dosya): `tek_parti_piyano` (hoca sesi koristin partisi + piyano), `tutti_piyano` (bütün partiler,
koristinki dahil, + piyano), `partili_hoca` (bütün partiler, piyanosuz), `diger_partiler_piyano` (koristin partisi yok),
`yalniz_piyano`. Hoca sesi korist sentezinden farklı tını/vibrato tohumuyla.

Çalma ve kayıt zinciri: referans → hoparlör modeli {telefon, bluetooth, dizüstü} (bant geçiren + hafif doyma) → oda yankı
tepkisi (rt60 0,2–0,9 s, korist ve hoparlör için ayrı konum: farklı tepki) → telefon mikrofonu (mevcut `Ortam` mik modeli) →
sıkıştırma {m4a/aac 64–128 kb/sn, opus 24–32 kb/sn (WhatsApp), wav}. Referans dosyasının kendisi de %30 olasılıkla opus.
Değişkenler: korist/referans düzey oranı (mikrofonda, aktif güç) −6…+12 dB (GEÇİCİ aralık; Ekrem'in gerçek kayıt/referans
çiftlerinden ölçülünce bu belgeye ek olarak güncellenir, ölçümden önce); saat kayması ±(0,01–0,1) %; başlangıç ofseti
0–20 sn; duraklatma (%20: 1–2 kez 2–10 sn, korist de susar) ve geri sarma (%10: 5–20 sn geri, korist yeniden söyler).

Koşul dağılımı (dev 200, test 120): referans üstüne %70 (bunun %40'ı hatalı korist), kulaklıklı (sızıntı yok, referans
verilir) %10, eşliksiz (referans "hiçbir şey") %10, korist SUSAR (yalnız referans çalar) %10. Hata ekleme mevcut
kurallarla (perde, oktav, eksik, fazla; ritim ölçütü ayrı işte).

## 2. Ölçütler (ana satır = referans üstüne; her biri değ. yok ile)

| Kimlik | Ölçüt | Hedef |
|---|---|---|
| M-RU.1 | Yer doğru (referans biliniyor) / duraklatmalı-geri sarmalı ayrı | ≥ %99 / ≥ %98 |
| M-RU.2 | Korist susarken puanlanan nota oranı; yeşil nota sayısı | ≤ %1; 0 |
| M-RU.3 | Haksız ceza (temiz korist notası kırmızı) | ≤ %5 |
| M-RU.4 | Hata yakalama; ayrıca referansta koristin partisi varken | ≥ %98; ≥ %98 |
| M-RU.5 | Değerlendirilemeyen (gri) nota | ≤ %10 |
| M-RU.6 | Kaydın tamamına "güvenilir değil" denen kayıt | ≤ %5 |
| M-RU.7 | Eşliksiz ve kulaklıklı alt kümede mevcut v5 ölçütleri (`testdata-ozel/kontrol` dev) | gerilemez |
| M-RU.8 | 3 dk kayıt S25+ süresi (temizleme dahil) | ölçülür; uzunsa E4 + ilerleme |

Kalıntı korunağı (M-RU.2'nin ürün kuralı): nota başına korist enerjisi / kestirilen kalıntı oranı; kalıntı baskınsa nota
gri (`GriNeden` yeni değer ya da mevcut ESLIK), asla yeşil. Kayıt düzeyi "güvenilir değil" yalnız gri > %10 iken.

## 3. Aşamalar ve karşılaştırma

0. Teşhis: eski motor (ae11511) mevcut külliyatın eşlikli 28 dev örneğinde ve yeni külliyatın dev yarısında, aşama aşama
   (eşlik puanı, yer, perde çıkarma, nota durumu) tablo. Ekrem'in gerçek başarısız kayıtları gelince aynı tablo.
1. Hizalama (referans ↔ kayıt): GCC-PHAT kaba ofset, saat kayması kestirimi + doğrusal düzeltme, parçalı (bölüm bölüm)
   çapraz ilinti + kroma DTW yedek; referansın notadaki yeri referans eşlemeden → kaydın yeri. Ölçüt M-RU.1.
2. Çıkarma, üç yöntem aynı anda (ayrı ajan, ayrı ek ön-kayıt): (a) FDAF/NLMS ya da Kalman + Wiener; (b) WebRTC AEC3 /
   SpeexDSP çevrimdışı; (c) (a)/(b) + nota bilgili NMF kalan temizleme. Seçim: M-RU.2 ve M-RU.4 zorunlu, sonra M-RU.3/5.
   İkisi tutarsa birleşimi ayrıca ölçülür; hiçbiri tutmazsa gerekçeli ENGEL.
3. Puanlama: temizlenmiş kayıt → mevcut zincir (X2 kapısı, A2 kör oktav, X5 bayrakları olduğu gibi).
