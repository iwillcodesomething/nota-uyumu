# Hızlandırma — önce/sonra ölçümleri (K-064, Ekrem'in 8 maddesi)

Kural (Ekrem): hiçbir ölçüm sonucu ve test değişmez; her madde "önce/sonra süre + sonuçlar bit bit aynı + test sayısı
aynı" kanıtıyla kapanır. Gerçek kayıtlar GitHub'a gitmez (yalnız sha256 özetleri burada).

## Madde 1 — ölçüm önbelleği ürün zincirine (dal hiz-onbellek, ace7295 + f814113)

Kuyruk #91 (06.12.2026), `scripts/onbellek_hiz_olcumu.sh`; tek gerçek kayıt (Soprano), `GercekPuanTest` ürün zinciri
(X5_URUN=1 X5_GERCEK=1), `--max-workers=1`, derleme ayrı ve önce. Önce = 53243ca (önbelleksiz).

| Koşu | Süre | Önceye göre | Çıktılar (4 dosya, sha256) |
|---|---|---|---|
| önce (53243ca, önbellek kapalı) | 2687,3 sn (44,8 dk) | — | referans |
| sonra, soğuk (boş önbellek) | 1597,3 sn (26,6 dk) | −%40,6 | bit bit aynı |
| sonra, ılık (her şey önbellekte) | 17,9 sn | −%99,3 (150×) | bit bit aynı |
| sonra, çekirdek bayat (çekirdek kodu değişmiş gibi; SwiftF0 + oktav kanıtı önbellekte) | 658,9 sn (11,0 dk) | −%75,5 | bit bit aynı |

Önbellek dosyaları: swiftf0 83, oktavkanit 3399, cekirdek 83. Soğuk koşunun da hızlanması aynı koşu içindeki
yinelenen çağrıların (aynı parça için SwiftF0/oktav kanıtı) önbellekten gelmesinden.

Not (dürüstlük): "önce" koşusunun yaklaşık 90 sn'si başka worktree'de gönderim kancasının derlemesiyle çakıştı (kanca
durduruldu). En kötü durumda 90 sn düşülürse önce 2597 sn, soğuk kazanç −%38,5; sonuç değişmez.

Testler: mevcut testlerin hiçbiri silinmedi ya da gevşetilmedi; beklentisi değişen test yok. Yeni: `OlcumOnbellekTest`
genişledi, `UrunKestiriciDenklikTest` (önbellekli ve önbelleksiz ürün kestiricisi denkliği). Üç külliyat testinde yalnız
önbellek kancasının çağrı biçimi değişti (KulliyatPuanTest, KulliyatX2Test, X5TeshisTest; beklentiler aynı).

İlk deneme #88 betik hatasıyla düştü (önbelleksiz koşuda sayım satırı; OGRENILENLER 06.12), ürün kodu değil.

## Madde 5–6 — CI sentetik matris ile yerel tam koşu kıyası (dal hiz-ci, 06.12.2026)

Yerel: kuyruk #94, `scripts/sentetik_tam.sh hepsi hepsi` (76c2d59), **125,7 dk**. CI: `sentetik-olcum.yml` 20 dilim +
birleştirme, üç koşu (47617029111 76c2d59; 47620941382 44cdb0c; 47627605436 00d6448; ölçülen kod üçünde aynı, yalnız kıyas
betiği değişti), her biri **21–23 dk** duvar saati. Artifact deposu ağ politikasında kapalı olduğundan kıyas günlükten:
süre alanları hariç normal sha256 ve küçük dosyaların içeriği (`ci_yerel_kiyas.py --ozet/--ci-ozet`).

| Dosya (dev ve test) | CI ↔ yerel | CI koşusu ↔ CI koşusu | Sonuç |
|---|---|---|---|
| kulliyat x2, puan (10 dilimden birleşen ağır ölçüm) | aynı | aynı | belirlenimci; CI resmî sayılabilir |
| x3c, x5 | aynı | aynı | belirlenimci; CI resmî sayılabilir |
| e2 | dev farklı, test bazen aynı | farklı | **belirlenimsiz** (kanıt sayıları ±1, oranlar 3. basamakta) |
| kulliyat omr | farklı (nota doğruluğu 80,26 / 80,25; bağ bulma 75,0 / 73,6; bellek tepesi makineye bağlı) | farklı | **belirlenimsiz** |
| kulliyat tempo | dev bir koşuda aynı, test farklı (tek medyan 13,04 / 13,05; tutti p95 618,9 / 617,5) | farklı | **belirlenimsiz** |

Sonuç: x2, puan, x3c ve x5 ölçümleri CI'da 6 kat kısa sürede bit bit aynı (süre alanı hariç) çıkıyor; bunlar için CI
koşusu yerel tam koşunun yerine geçebilir. e2, OMR ve tempo ölçümleri aynı commit'te koşudan koşuya değişiyor; bu
hızlandırmadan bağımsız, ölçümün kendisindeki belirlenimsizlik (olası kaynaklar: çok iş parçacıklı ONNX çıkarımı, eş
zamanlı toplama sırası). Bu üç ölçüt için tek koşuluk fark iddiası yapılmamalı; kaynak bulunup giderilene dek CI
resmî sayılmaz. OMR `omr_bellek_tepe` makineye bağlı bir başarım ölçüsüdür; kıyasta süre alanı gibi ayrılmalı.
