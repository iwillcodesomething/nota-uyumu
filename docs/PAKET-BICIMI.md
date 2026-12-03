# Koro Paketi biçimi (`.notauyumu` (eski: `.nuk`)) — sürüm 2 (alt partisiz paketler sürüm 1 yazılır)

Koro Paketi, bir ya da birden çok eserin **hazırlanmış** hâlini tek dosyada taşır. Şef ya da hazırlayan kişi paketi bir kez üretir, koro WhatsApp grubuna atar; koristler Android uygulamasında ya da web oynatıcıda açar. Paket hiçbir sunucuya yüklenmez.

Kaynak kod: `core/src/main/kotlin/com/notauyumu/core/paket/` (Kotlin), `web/src/paket.ts` (web).
Testler: `core/src/test/kotlin/com/notauyumu/core/PaketTest.kt`, `web/tests/`.

## Dosya

- Standart **zip** arşivi, uzantı `.nuk`, MIME `application/x-nota-uyumu-paket` (WhatsApp gibi uygulamalar çoğu zaman `application/zip` ya da `application/octet-stream` gönderir; uygulamalar içeriğe bakarak tanır).
- Kökte **`paket.json`** (manifest) zorunludur ve arşivdeki ilk dosyadır.
- JSON ve MusicXML dosyaları sıkıştırılır (DEFLATE); ses ve görüntüler zaten sıkıştırılmış olduğu için olduğu gibi (STORED) konur.
- Tüm metinler UTF-8.

```
paket.json
eserler/1/nota.json          zorunlu
eserler/1/nota.musicxml      isteğe bağlı (MuseScore için)
eserler/1/ses-1.m4a          isteğe bağlı çalışma sesi (AAC)
eserler/1/sayfa-01.jpg       isteğe bağlı PDF sayfa görüntüsü
eserler/2/...
```

Yollar göreli olmalı; `..`, `/` ile başlayan, `\` ya da `:` içeren yollar reddedilir (zip-slip koruması). Açılmış toplam boyut 300 MB, dosya sayısı 2000 ile sınırlıdır.

## `paket.json`

```json
{
  "bicim": "nota-uyumu-koro-paketi",
  "surum": 1,
  "uygulama": "Nota Uyumu 2.3.0",
  "olusturma": "2026-11-30T12:00:00Z",
  "baslik": "Bahar Konseri 2026",
  "eserler": [
    {
      "id": "kizilciklar",
      "baslik": "Kızılcıklar Oldu mu?",
      "besteci": "Anonim · düz. X",
      "tempo": 72,
      "sesGruplari": ["Soprano", "Alto", "Tenor", "Bas"],
      "nota": "eserler/1/nota.json",
      "musicxml": "eserler/1/nota.musicxml",
      "sesler": [
        { "dosya": "eserler/1/ses-1.m4a", "tur": "audio/mp4", "ad": "Bas çalışma sesi",
          "parti": "p3-v1", "rol": "eslik", "kayma": 0 }
      ],
      "sayfalar": ["eserler/1/sayfa-01.jpg"]
    }
  ]
}
```

| Alan | Zorunlu | Açıklama |
|------|---------|----------|
| `bicim` | evet | Sabit: `nota-uyumu-koro-paketi` |
| `surum` | evet | Tam sayı. Okuyucu, desteklediğinden büyük sürümü "uygulamayı güncelle" mesajıyla reddeder. |
| `uygulama`, `olusturma` | hayır | Bilgi amaçlı. |
| `baslik` | hayır | Paketin adı (repertuvar). Yoksa ilk eserin adı. |
| `eserler[]` | evet | En az bir eser. |
| `eserler[].id` | evet | Paket içinde tekil. Aynı paketi tekrar açınca aynı eserin üzerine yazmak için kullanılır. |
| `eserler[].nota` | evet | `nota.json` yolu. |
| `eserler[].musicxml` | hayır | Düzeltilmiş notanın MusicXML hâli. |
| `eserler[].sesler[]` | hayır | Çalışma sesleri. `tur`: `audio/mp4` (AAC, önerilen: iPhone dâhil her yerde çalar) ya da `audio/ogg` (Opus). `parti`: sesin ait olduğu partinin `id`'si; tutti için `null`. `rol`: `eslik` (nota bu kayda göre zamanlanmıştır, eş zamanlı çalınabilir) ya da `referans` (yalnızca dinleme). `kayma`: kaydın nota zamanında başladığı saniye. |
| `eserler[].sayfalar[]` | hayır | Nota sayfası görüntüleri (JPEG/PNG/WebP). |

Bilinmeyen alanlar okuyucular tarafından yok sayılır; bu yüzden **yeni alan eklemek sürümü artırmaz**. Var olan bir alanın anlamı değişirse ya da yeni bir alan zorunlu olursa `surum` bir artırılır.

## `nota.json`

Uygulamanın iç nota modeli (`Score`). Zamanlar **%100 tempoda saniye** cinsindendir; tempo değişimi ve kayda göre esnetme zamanların içine işlenmiştir. Sayılar en fazla 6 ondalık hane ile yazılır.

```json
{
  "bicim": "nota-uyumu-nota",
  "surum": 1,
  "baslik": "Isınma Korali",
  "besteci": "Nota Uyumu",
  "tempo": 72,
  "kayittan": false,
  "olculer": [
    { "etiket": "1", "bas": 0, "son": 3.333333, "vuruslar": [0, 0.833333, 1.666667, 2.5], "ceyrek": 4 }
  ],
  "partiler": [
    { "id": "p0-v1", "ad": "Soprano", "parti": "Soprano",
      "notalar": [[76, 0, 0.833333, 1, 1, "Hep"], [74, 0.833333, 0.833333, 1, 2]] }
  ]
}
```

- `olculer[]`: sırası ölçü sırasıdır (1 tabanlı). `etiket` notada yazan numaradır (anakruz için `"0"`, tekrarlar açıldıysa aynı etiket birden çok kez geçebilir). `ceyrek`: ölçünün çeyrek nota cinsinden uzunluğu (4/4 → 4, 6/8 → 3; bilinmiyorsa 0).
- `partiler[].notalar[]`: `[midi, başlangıç_sn, süre_sn, ölçü_sırası, akor_grubu, söz?, legato?]`. Aynı `akor_grubu` aynı anda başlayan akor notalarıdır. `söz` isteğe bağlıdır; hece tireleri metnin içinde tutulur (`"a-"`, `"-ma"`).
- `legato` (isteğe bağlı 7. alan, G5 T10): `1` ise nota aynı hattaki bir sonraki notaya bağ eğrisiyle bağlıdır (yeni atak yok). Sözsüz legato notasında 6. alan `null` yazılır. Aynı perdeli bağ (tie) bu alanla değil, notaların tek uzun notaya birleştirilmesiyle taşınır. Alan yoksa `false`; eski okuyucular alanı yok sayar.
- `kayittan: true` ise eser bir ses kaydına göre zamanlanmıştır (ör. "nota + kayıt" hizalaması).
- `olculer[].guven` (isteğe bağlı, 0..1): kayda göre zamanlanmış eserde ölçünün kayda doğru oturduğunun olasılığı (GOREV-3-EK §2.1). `OlcuGuveni.ESIK` (0,88) altındaki ölçüler puana katılmaz ve nota şeridinde gri görünür. Alan yoksa ölçü güvenilir sayılır; eski okuyucular alanı yok sayar.
- **Tempo haritası:** ayrı bir alan değildir; `olculer[].baslangic/bitis/vuruslar` ve nota başlangıçları kaydın gerçek zamanlamasını (rubato, ritardando, fermata, tekrarlar açılmış) taşır. Ölçüler eşit uzunlukta değilse okuyucu tempoyu bunlardan çıkarır; "Orijinal tempo" bu zamanların kendisidir. Yöntem: `docs/KARARLAR.md` K-013.
- **Eşlik (piyano):** `partiler[].parti` değeri `"Piyano"` olan parti eşliktir: söylenecek partiler listesinde gösterilmez, puanlanmaz, ayrı ses düzeyiyle çalar. Piyanonun iki eli ayrı parti olabilir (`"ad": "Piyano, sağ el"`; 1 (ek 3) öncesi paketlerde `"Piyano · sağ el"`). Eski okuyucular bunu sıradan bir parti olarak görür; içerik bozulmaz.
- **Form (isteğe bağlı, Görev 3):** `form` alanı eserin tekrar ve dönüş işaretlerini taşır. Ölçüler bu alanda **notada yazıldığı sırayla** (tekrarlar açılmadan, 1 tabanlı ölçü sırası) verilir. Çalma ve hizalama, form açılarak yapılır (`Score.formaGoreAc`):

  ```json
  "form": { "tekrarBas": [1], "tekrarSon": [4], "dolaplar": [[4, 1], [5, 2]], "segno": 6, "coda": 20,
            "codayaGit": 16, "ds": 19, "dc": null, "fine": null, "kaynak": "omr" }
  ```

  `dolaplar`: `[ölçü, dolap no]` çiftleri. `kaynak`: `"omr"` (nota okumadan) ya da `"kullanici"` (form düzenleyiciden). Alan yoksa ya da boşsa eser düz çalınır. Eski okuyucular alanı yok sayar.

  `donusteTekrar` (isteğe bağlı, `true`/`false`): D.S./D.C. sonrasında tekrarlar yeniden alınır mı. Yalnız form düzenleyicide seçildiyse yazılır; yoksa çalma baskı kuralıyla yapılır (dönüşte tekrar yok, son dolap) ve kayıt hizalaması iki yorumu da dener. Okuyucular, işaretsiz bir `"kaynak": "kullanici"` formunu "kullanıcı tekrar olmadığını onayladı" diye saklar; boş bir `"omr"` formu yok sayılır.

  Okuyucular eseri çalarken, söyletirken ve puanlarken formu açar; ölçü aralığı seçimi açılmış sıradadır (Android ve web aynı). Kayda göre zamanlanmış eserde (`kayittan: true`) ölçüler zaten açıktır ve `form` yazılmaz.

- **Alt partiler (sürüm 2, EK3 X3, K-042):** Bölünmüş bir parti (ör. Tenor → Tenor 1, Tenor 2) iki ayrı parti olarak yazılır; ikisinin de `parti` alanı eski parti adıdır (`"Tenor"`), `ad` alanı `"Tenor 1"` / `"Tenor 2"`. Her birinde isteğe bağlı `altParti` alanı vardır:

  ```json
  { "id": "p1-v1-a1", "ad": "Tenor 1", "parti": "Tenor", "notalar": [...],
    "altParti": { "grup": "p1-v1", "no": 1, "yol": "akor", "eskiId": "p1-v1", "eskiAd": "Tenor" } }
  ```

  `grup`: iki alt partiyi bağlayan kimlik (bölünmeden önceki hattın kimliği). `no`: 1 (üst) ya da 2 (alt). `yol`: `"akor"` (akorlardan: üstteki nota 1, alttaki 2), `"ses"` (MusicXML'in 1. ve 2. sesi), `"ortak"` (notada bölünme yok, ikisi aynı notalar). `eskiId`, `eskiAd`: "Bölmeyi kaldır" için. Bir grupta tam olarak 1 ve 2 numaralı iki parti ve tek bir yol olmalı; olmazsa okuyucu `altParti` alanını yok sayar ve partileri sıradan parti olarak açar. Alt partisi olan eser `nota.json` sürüm 2, onu taşıyan paket `paket.json` sürüm 2 yazılır; alt partisiz eser ve paketler sürüm 1 ve önceki sürümle bayt bayt aynıdır. Sürüm 1 okuyucu sürüm 2 paketi "uygulamayı güncelle" iletisiyle reddeder.

## Uyumluluk kuralları

1. Okuyucu `bicim`'i kontrol eder, `surum`'u desteklediği en yüksek sürümle karşılaştırır.
2. Okuyucu bilinmeyen alanları yok sayar.
3. Yazıcı aynı girdiden **bayt bayt aynı** paketi üretir (zip zaman damgaları sıfırlanır, dosyalar sıralı yazılır). Bu, gidiş-dönüş testinde doğrulanır.
4. Paket şifrelenmez ve imzalanmaz; koro grubu içinde paylaşılır. Koristin kendi ses kayıtları pakete **hiçbir zaman** girmez.

## Sürüm geçmişi

| Sürüm | Tarih | Değişiklik |
|-------|-------|------------|
| 1 | 30.11.2026 | İlk sürüm. |
| 1 (ek 2) | 30.11.2026 | Uzantı `.notauyumu` oldu (WhatsApp türü okunaklı gösterir). İçerik aynı; okuyucular uzantıya bakmaz, `.nuk` açılmaya devam eder. |
| 1 (ek 3) | 01.12.2026 | İsteğe bağlı `form` alanı (tekrar, dolap, D.S./D.C., Coda, Fine). Parti adlarında ayırıcı virgül oldu. Biçim sürümü değişmedi; eski paketler açılır, eski okuyucular `form`'u yok sayar. |
| 1 (ek 4) | 01.12.2026 | Form düzenleyici: `form.donusteTekrar` (isteğe bağlı, yalnız seçildiyse yazılır), kullanıcının boş formu saklanır, okuyucular formu açarak çalar ve puanlar. Biçim sürümü değişmedi; seçim yapılmamış formlar önceki sürümle bayt bayt aynı yazılır. |
| 2 | 03.12.2026 | Alt partiler (EK3 X3): partilerde isteğe bağlı `altParti` alanı. Yalnız alt partisi olan eserler ve paketler sürüm 2 yazılır; sürüm 1 paketler değişmeden açılır (taşıma testi `AltPartiTest.eskiPaketTasinir`). |
| 1 (ek) | 30.11.2026 | Eşlik rolü (`parti: "Piyano"`) ve tempo haritasının ölçü/vuruş zamanlarıyla taşınması belgelendi. Biçim değişmedi; eski paketler açılır. |
