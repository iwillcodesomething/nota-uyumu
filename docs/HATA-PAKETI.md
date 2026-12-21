# Hata paketi biçimi (`nota-uyumu-hata`, sürüm 1)

EK3 X0. Sonuç ekranındaki **Bu sonuç yanlış** düğmesi (Android: V1'den, 20.12.2026, beri herkese görünür; web: yalnız
Geliştirici yardımı) bu paketi cihazda kurar. Uygulama paketi hiçbir yere göndermez (R-1): Android'de sistem
paylaşım sayfası açılır, web'de Web Share API (dosyayla) ya da indirme. Kullanıcı paketi kendi eliyle gönderir.

Kodu: `core/src/commonMain/kotlin/com/notauyumu/core/hata/HataPaketi.kt`. Android ve web aynı kodla aynı JSON'u üretir.
Açma: `scripts/hata_paketi_ac.sh <paket.zip>...` → `testdata-ozel/saha/<paket-adı>/` (git dışı).

## Dosya

- Ad: `nota-uyumu-hata-YYYYMMDD-HHMMSS.zip` (cihazın yerel saati).
- ZIP, sıkıştırmasız (stored), UTF-8 adlar, sabit tarih (1980-01-01): aynı içerik aynı bayt.
- Girdiler, bu sırayla:

| Dosya | Ne zaman | İçerik |
|---|---|---|
| `hata.json` | her zaman | bağlam: sürüm, cihaz, eser, parti, ölçü aralığı, ayarlar, not, onay |
| `analiz.json` | her zaman | puanlamanın elindekiler: kare kare perde, nota sonuçları, genel |
| `kayit.wav` | yalnız kullanıcı "Ham kaydı ekle"yi işaretlediyse | oturumun mikrofon sesi, mono 16 bit PCM |

Onay yoksa `kayit.wav` hiçbir koşulda pakete girmez (`HataPaketi.paketle`; testler: çekirdek `HataPaketiTest`, Android
`HataPaketiTest`, `web/tests/hata-paketi.spec.ts`).

## `hata.json`

```json
{
  "bicim": "nota-uyumu-hata", "surum": 1,
  "uygulama": { "surum": "4.1.0-deneme.1", "kod": 410 },
  "platform": "android",
  "cihaz": "Google Pixel 7, Android 15 (API 35)",
  "tarih": "2026-12-03T14:05:09",
  "eser": { "baslik": "Test Korali", "id": "test-korali" },
  "parti": { "lineId": "p1-v1", "ad": "Bas" },
  "olcuAraligi": { "ilk": 1, "son": 4, "ilkEtiket": "1", "sonEtiket": "4" },
  "ayarlar": { "yol": "kulaklik", "tempoYuzde": 100, "gecikmeMs": 120, "toleransCent": 25, "oktavAffet": false, "...": "..." },
  "not": "arkada TV vardı",
  "hamKayitVar": false,
  "onay": { "hamKayit": false },
  "kayit": null
}
```

- `uygulama.kod`: Android versionCode; web'de `null`. `cihaz`: Android üretici, model, sürüm; web'de tarayıcı kimliği.
- `olcuAraligi`: çalınma sırasındaki (form açılmış) 1 tabanlı sıra ve notadaki etiketler.
- `ayarlar`: düz anahtar → değer. Ortak anahtarlar: `yol` (`kulaklik` | `esliksiz` | `hoparlor`), `tempoYuzde`,
  `gecikmeMs`, `toleransCent`, `oktavAffet`, `kendiDuzey`, `digerDuzey`, `piyanoDuzey`, `kayitDuzey`, `metronom`,
  `hoparlorDeneysel`, `gelistiriciYardimi`. Android ek: `esliksizAkor`, `hazirlayan`. Okuyucu bilinmeyen anahtarı yok sayar.
- `sorun` (V1, isteğe bağlı): pencerede tek dokunuşla seçilen tür: `dogru-kirmizi` (doğru söyledim, kırmızı çıktı),
  `yanlis-yesil` (yanlış söyledim, yeşil çıktı), `gri` (değerlendirilmedi), `baska`. Seçilmediyse anahtar hiç yazılmaz
  (seçimsiz paket önceki sürümle bayt bayt aynı); okuyucu bilinmeyen değeri yok sayar. `SahaPaketiTest` tablosunda
  `sorun` sütunu.
- `not`: kullanıcının kısa notu (en çok 500 karakter); boşsa `null`.
- `hamKayitVar`: pakette `kayit.wav` var mı. `onay.hamKayit`: kullanıcı kutuyu işaretledi mi (işaretleyip ses yoksa,
  ör. deneysel hoparlör modunda Android, `hamKayitVar` false kalır).
- `kayit` (yalnız ses varsa): `{ "hiz": 22050, "baslangicSn": -0.42, "sureSn": 31.8 }`; `baslangicSn` ilk örneğin eser
  zamanı (gecikme telafisi uygulanmış), perde kareleriyle aynı eksen.

## `analiz.json`

```json
{
  "bicim": "nota-uyumu-hata-analiz", "surum": 1,
  "genel": 0.82, "degerlendirilenOran": 1, "sesliOran": 0.93, "egilimCent": 4.1,
  "degerlendirilenOlcuOrani": 1, "puanGosterilir": true,
  "ek": { "kalibrasyon": null, "oktavKarari": "oktav_supheli=1 duzeltilen=0 ...", "baslangicSn": 0, "bitisSn": 8, "...": "..." },
  "olculer": [ { "sira": 1, "etiket": "1", "dogruluk": 0.9 } ],
  "notaAlanlari": ["sira","olcu","nota","midi","basSn","sureSn","degerlendirildi","puan","ortalamaCent","merkezCent","neden","kontur","sesliOran","grup","hizalamaGuvensiz"],
  "notalar": [ [1, 1, "Do3", 48, 0, 2, true, 0.97, 3.2, 2.8, "DOGRU", false, 0.95, -1, false] ],
  "kareAlanlari": ["t","midi","hz","guvenilir"],
  "kareler": [ [0.012, 48.03, 131.0, 1], [0.035, null, null, 1] ]
}
```

- `kareler`: puanlamaya giren perde kareleri, zaman sırasında (Android'de Basic Pitch oktav kararı uygulanmış hâli).
  `t` eser saniyesi, `midi` YIN + medyan süzgeci (null: sessiz), `hz` aynı perde Hz olarak, `guvenilir` hedefli kararın
  (HedefliAkis) ya da hoparlör değerlendiricisinin sonucu (0: puana girmedi).
- `notalar`: CSV'deki (`sonuc-ayrinti.csv`) alanlar ve fazlası. `neden` NedenKodu adı (`DOGRU`, `SINIR`, `HATA_PERDE`,
  `HATA_OKTAV`, `KONTUR_*`, `DEG_YOK_*`); `kontur` kısa birim; `merkezCent` kararın dayandığı medyan sapma.
- `ek`: platforma özgü tanı. Android: `kalibrasyon`, `oktavKarari`, `baslangicSn`, `bitisSn`, `toleransCent`, `hataCent`,
  `sertSinir`, `hamKareSayisi`. Web: `bitisAni`, `kayitHizi`.
- Sayılar 6 ondalık haneye yuvarlanır (`paket/Json.kt`).

## `kayit.wav`

Mono, 16 bit PCM, 22 050 Hz (Android `PracticeEngine.ANALYSIS_RATE`; web mikrofon akışı doğrusal ara değerle bu hıza
indirilir). Android'de kulaklıklı ve eşliksiz söylemede tutulan oturum sesidir (`ZamanliSes`, en çok 15 dakika); web'de
yalnız Geliştirici yardımı açıkken, sekmenin belleğinde tutulur.

## Uyumluluk

- Okuyucu `bicim` ve `surum`u denetler; `surum` 1..güncel arası okunur, büyüğü reddedilir.
- Yeni alan eklemek sürümü artırmaz; anlamı değişen alan sürümü artırır ve burada yazılır.
