# K-076 tur 8b — sızıntı kaynaklı gri ve "güvenilmez" bayrağı (ön-kayıt; ÖLÇÜMDEN ÖNCE yazıldı ve commit edildi)

Dal `v5-refustu-tur8b` (766126e'den). Külliyat v3 + K-079 (`/home/user/v5-kontrol/testdata-ozel/kontrol-refustu-v3`,
değiştirilmez). Sonuç kökü ayrı (`.../scratchpad/k3t8b/sonuc`). Bu belge §1–§5 ölçümden önce commit edilir; sonuçlar §6'ya
sonradan eklenir, §1–§5 değişmez.

## 1. Taban, yarılar, ölçüt (tur 6 ön-kaydıyla aynı; gevşetme yok)

- **Taban T (deneysel yol):** `KONTROL_REFUSTU_KALINTI=1 KONTROL_KALINTI_ESIKLER=3,5 KONTROL_KALINTI_SINAMA=0.5
  KONTROL_KALINTI_SINAMA_ESLIK=1` (R2-A + tur 4 (i)); ürün eşiği e3 (e5 yalnız bilgi). T bu dalda yeniden koşulur; tur 6'nın
  T koşusuyla (`k3t6/sonuc/T-dev-egitim`, `T-dev-ek-egitim`) `olcutler` + `ayrinti` bit bit aynı olmalı (bayraklar kapalıyken
  motorun değişmediğinin külliyat kanıtı; birim kanıtı `KalintiTur8bTest`).
- **Seçim yalnız EĞİTİM yarısında** (`KONTROL_REFUSTU_BOLME=egitim`; dev eğitim 91 kayıt, dev-ek eğitim 217). Dış yarı
  (`dis`) yöntem başına BİR kez, yalnız eğitimde tutan için. Test kümesine dokunulmaz.
- **Ölçüt:** `v5-refustu-tur6-onkayit.md` §4'ün 1–8. maddeleri AYNEN (satırlar: dev `ANA`, `ANA:duraklatmali`,
  `kosul:kulaklik`, `kosul:esliksiz`, `kosul:susar`; dev-ek `kosul:kulaklik`, `kosul:esliksiz`; e3). Özetle: haksız (oran ve
  nota sayısı) hiçbir satırda artmaz; susar puanlanan T'den kötü değil ve yeşil 0, bayrak öncesi yeşil artmaz; kulaklık ve
  eşliksiz (dev, dev-ek) gerilemez; yer / yakalama düşmez; güvenilmez artmaz; gri artışı ancak K-080'in üç şartı (haksız
  azalır, gri ≤ %10, yakalama düşmez) birlikte tutarsa gerileme sayılmaz; en az bir satırda kesin iyileşme. **"Değ. yok
  yükselerek gelen iyileşme sayılmaz."** Değerlendirme betiği tur 6'nınkiyle aynı (`k3t6/degerlendir.py`, değiştirilmeden).
- Her satırda değ. yok oranı raporlanır.

## 2. Teşhis (eğitim, T, e3; `KalintiGriTeshisTest`, ölçüt değil): ANA'da gri kalan 1264 notanın kuralı

Sınıf, gri kalan her külliyat notası için (bayrak öncesi karar `kayitGriEsik = 2` ile aynı temizlik ve çıkarımdan):

| Gri nedeni (ANA, eğitim, 63 kayıt) | TAM kâhin hiza | Ürün hizası (T) |
|---|---|---|
| **Kayıt bayrağı** (kalıntı grisi > %10 → bütün notalar gri): bayrak öncesi YEŞİL olan doğru nota | 104 (8,2 puan) | 116 (9,2) |
| Kayıt bayrağı: bayrak öncesi yakalanmış hata (kırmızı, doğru) | 7 | 10 |
| Kayıt bayrağı: bayrak öncesi haksız kırmızı | 1 | 6 |
| Nota kalıntı grisi (ESLIK, oran < 3 dB), bayraksız kayıtta / bayraklı kayıtta | 15 / 26 | 11 / 28 |
| Eşleşmedi: geri sarmada önceki geçiş (K-079, yapısal) | 18 | 18 |
| Eşleşmedi: diğer (bölge/hiza kenarı) | 15 | 122 |
| KISA_NOTA / OLCULEMEDI / oktav ötesi | 12 | 17 |
| **Toplam gri** | **198 (%15,7)** | **328 (%25,9)** |

- Bayraklı kayıt: kâhinde 6 (rd-0009, rd-0024, rd-0046, rd-0097, rd-0143, rd-0181), üründe 8 (+rd-0079, rd-0099). Kalıntı
  grisi oranı 0,103–0,333; bayrak öncesi puanlanan 7–29 nota, kalıntı grisi 1–7 (hepsinde puanlanan > kalıntı grisi).
- **Sızıntı sınaması ANA'da hiçbir kaydı bayraksız yola göndermedi** (63/63 kalıntı yolunda): sınama eşiği ANA grisine
  katkı vermiyor; yalnız kulaklıkta etkin. Bu yüzden bu turda sınama eşiği aday değil.
- Kayıt bayrağının üründe açtığı 6 haksız: rd-0046 (+2411 c iki oktav, 0,42 / 0,25 sn notada sahte EKSİK, +189 c), rd-0024 ve
  rd-0079 aynı eserin 17. notası (+106 / +92 c; hemen ardından gelen notalar eşleşmemiş: bölge sonu hiza hatası). Hiçbiri
  kalıntı oranı düşük değil (söylenen perdede 9–17 dB): sızıntıdan değil, motor / hiza kenarından. Bayrağı tümden kaldırmak
  (9-A, Y-80) bu yüzden haksızı artırdı.
- Nota kalıntı grisinde (41, kâhin) doğru notaların çoğu partili kayıtta hocanın aynı perdesinde: söylenen perdede oran
  −8…+4 dB (E − K 1–4 dB). Hatalı olanlar (7) EKSİK (oran −60…−4: pencerede hocanın kalıntısı), PERDE 2, FAZLA 1.
- Susar (eğitim): bayraklı susar kayıtlarında bayrak öncesi YEŞİL 0 (kâhin ve ürün); üründe rd-0088 2 kırmızı.

Okuma: sızıntı kaynaklı gri payı üründe ~13,5 puan (bayrak 10,4 + nota kalıntı grisi 3,1); bunun 9,2 puanı bayrak öncesi
yeşil olan doğru notalar. Kâhinde bayrak tümden yerelleşse ANA gri %15,7 → %7,4 olurdu (yeşiller kalırsa).

## 3. Yöntemler (üçü de `KalintiTemizleyici.Ayar`'da, varsayılan KAPALI; kapalıyken bit bit aynı — `KalintiTur8bTest`)

Ortak koşul (Y-A, Y-B): yalnız kayıt bayrağı kalıntı grisinden geldiyse (ton tavanı değil) ve bayrak öncesi puanlanan nota
sayısı kalıntı grisi nota sayısından BÜYÜKSE (9-A'nın ayrımı: korist açıkça ölçülüyor; susar benzeri kayıtta eski tam bayrak
sürer). Kayıt her durumda "eşlik nedeniyle güvenilir değil" kalır (M-RU.6 sayımı değişmez).

- **Y-A — bayrakta yeşil korunur** (`bayrakYesilKorur`, env `KONTROL_KALINTI_YESIL_KORU=1`, etiket `-yk`): bayraklı kayıtta
  yalnız KIRMIZI notalar griye döner ve hata listesi boşalır; kalıntı sınamasından (nota oranı ≥ eşik) geçmiş yeşiller kalır.
  Gerekçe: sızıntının sahte kırmızı mekanizması (öbür partilerin / piyanonun kalıntısını korist sanmak; motor / hiza kenarı
  hataları) bayrağın koruduğu yön; sahte yeşil yalnız kalıntı yazılı perdedeyken olur ve onu nota oranı zaten griye atar.
  **Y-80'den (9-A) farkı:** bayrak kalkmaz; kırmızılar eskisi gibi gri kalır → haksız ve yakalama yapısal olarak değişmez (9-A
  haksız 14 → 20 bu yolla olamaz); yalnız yeşiller açılır. Beklenen: ANA gri −116 nota (%25,9 → ~%16,7), başka satır aynı;
  risk: dış yarıdaki bayraklı susar kayıtlarında bayrak öncesi yeşil (ortak koşul buna karşı).
- **Y-B — bölüt başına bayrak** (`bolutOlcu = 4`, env `KONTROL_KALINTI_BOLUT=4`, etiket `-bo4`): bayraklı kayıtta notalar 4
  yazılı ölçülük bölütlere ayrılır (açılmış ölçü numarası); bölütte ürün eşiğiyle kalıntı grisi > %10 × bölüt notası ise o
  bölütün bütün notaları gri ve bölüte değen hatalar düşer; öbür bölütlerde karar (yeşil ve kırmızı) kalır. 4 ölçü değeri
  taranmaz (bölüm ritim uyarısının blok boyu; tek değer). Y-80'den farkı: kalıntı grisinin yoğun olduğu bölütler gri kalır.
  Beklenen risk: teşhisteki bölge sonu haksızları (rd-0024 / rd-0079 17. nota) kalıntı grisinden uzak bölütte → haksız artabilir.
- **Y-C — ayrı nota eşiği 0 dB** (`notaEsikDb = 0`, env `KONTROL_KALINTI_NOTA_ESIK=0`, etiket `-ne0.0`): notanın kendi kalıntı
  grisi kararı oran < 0 dB ile (korist gücü kalıntı kestiriminden az: "kalıntı baskın"ın tam tanımı; e3 korist ≥ 2 × kalıntı
  istiyordu); kayıt bayrağı sayımı, yer kırpması ve FAZLA süzgeci e3 ile kalır (bayrak eskisiyle aynı kayıtlara konur). Tek
  değer, tarama yok. YASAKLI'da eşik için kayıt yok (Y-63 ρ kestirimiydi, eşik değil; ızgara {3, 5, 7, 9} e3'ü seçmişti, 3'ün
  altı hiç ölçülmedi). Risk: hocanın aynı perdedeki kalıntısı 0–3 dB'de ölçülürse sahte yeşil (susar) ya da sahte kırmızı.
- **Birleşim:** eğitimde tek başına tutanların hepsi birlikte (Y-A ile Y-B aynı kayda iki farklı yerel kural olduğu için
  birlikte açılamaz; ikisi de tutarsa Y-B, Y-A'nın yeşil kuralını içerir, birleşim Y-B + Y-C ya da Y-A + Y-C koşulur ve
  tur 6 §5.5 sıralamasıyla seçilir).

Denenmeyen (gerekçe ölçümden önce): düzey dilimli ρ'yu yalnız koristin sustuğu karelerden öğrenmek (Y-63 tekrarı): sessiz
karelerde hocanın sesi de susuyor (partili kayıtta koristin partisi = hocanınki), öğrenilen düzey eğrisi piyano / öbür
partilerden; sahte yeşil riskinin olduğu hücreler (hocanın aynı perdesi) öğrenme verisinde yok. Bu turda ölçülmez.

## 4. Başarı ölçütü

§1'deki tur 6 §4 maddeleri (1–8) aynen, taban T'nin EĞİTİM koşusuna karşı; dış yarıda T'nin dış koşusuna karşı.

## 5. Sıra

1. T eğitim (dev + dev-ek) bu dalda; tur 6 T'siyle bit bit eşitlik denetimi. T dış: tur 6'nın T dış koşuları
   (`k3t6/sonuc/T-dev-dis`, `T-dev-ek-dis`) bayraklar kapalıyken aynı koddan olduğu için yeniden koşulmaz (eşitlik eğitimde
   gösterilir).
2. Y-A, Y-B, Y-C eğitimde (dev + dev-ek), her biri ayrı; `degerlendir.py` kararı.
3. Tutanların birleşimi (§3) eğitimde.
4. Eğitimde tutan her aday / birleşim dış yarıda BİR kez; tur 6 §5.5 kuralıyla seçim. Deneysel yola (KontrolAyari) bu tur
   GİRMEZ (görev talimatı: KontrolAyari'ye dokunulmaz); dışta da tutan aday "deneysel yola önerilir" olarak raporlanır.
5. Tutmayan: YASAKLI Y-120'den itibaren.

## 6. Sonuçlar

(ölçümden sonra eklenecek)

## K-081 ile durduruldu (06.12.2026)

Ekrem kararı K-081: referans hoparlördeyken alınan kayıt kapsam dışı; K-076 ve sızıntı turları kapandı. Bu tur §2 teşhisinden
sonra, aday ölçümü BAŞLAMADAN durduruldu.

- **Ölçülen:** yalnız §2 teşhisi (eğitim yarısı, T ayarı, e3; TAM kâhin ve ürün hizası; ayrıca susar ve kulaklık teşhisi).
  Gri sınıflaması §2 tablosunda: üründe ANA grisinin (%25,9 = 328 nota) 132'si kayıt bayrağından (116'sı bayrak öncesi
  yeşil doğru nota, 10 yakalanmış hata, 6 haksız), 39'u nota kalıntı grisinden, 122'si hiza/bölge kenarında eşleşmeyen
  notadan, 18'i K-079 önceki geçişten; kâhinde (%15,7 = 198) bayrak 112, nota kalıntı grisi 41, kenar 15, önceki geçiş 18.
  Sızıntı sınaması ANA'da hiçbir kaydı bayraksız yola göndermedi. Bayrağın gizlediği 6 haksız sızıntıdan değil (söylenen
  perdede oran 9–17 dB; iki oktav, kısa notada sahte EKSİK, bölge sonu hiza hatası).
- **Ölçülmeyen:** Y-A, Y-B, Y-C hiçbir yarıda koşulmadı; taban T bu dalda yeniden koşulmadı; dış yarıya dokunulmadı.
  **Seçim yapılmadı;** hiçbir aday "tuttu" ya da "tutmadı" sayılmaz.
- **Kod:** üç bayrak (`bayrakYesilKorur`, `bolutOlcu`, `notaEsikDb`) `KalintiTemizleyici.Ayar`'da varsayılan kapalı; kapalıyken
  motor yolu eskisiyle aynı (yeni dallar yalnız bayrak açıkken çalışır; kayıt bayrağı sayımı notaEsikDb null iken eski ifade).
  `KalintiTur8bTest` yazıldı ama durdurma nedeniyle KOŞULMADI (ağır iş kilidi doluydu); birleştirilmeden önce koşulmalı.
  Teşhis testi `KalintiGriTeshisTest` (yalnız `KALINTI_GRI=1`). Teşhis çıktıları: `.../scratchpad/k3t8b/teshis/`.
