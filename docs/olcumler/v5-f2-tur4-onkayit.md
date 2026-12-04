# v5 F2 tur 4 — Kontrol yer: mutlak perde yolunda özdeş bölüm denetimi (ön-kayıt; ölçümden ÖNCE commit edilir)

Tarih: 04.12.2026. Dal `v5-yer-tekrar` (taban 3b2da30, v5-kontrol). Önceki turlar: `v5-f2-onkayit.md`,
`v5-f2-tur2-onkayit.md`, `v5-f2-tur3-onkayit.md`. Kapsam YALNIZ YER (görev F2 yer ölçütü: "bulamadığında yanlış yer
yerine bulamadım"). Ritim, eşlik ve nota ölçümü değişmez. **Seçim yalnız dev (150) yarısında; test yarısına dokunulmaz.**
Ölçüt tanımları tur 1 §2 ile aynı (`KontrolKulliyatTest.yerDogruMu`); her satırda değerlendirilemedi oranı verilir.

## 0. Bulgu (taban, tur 3 = 3b2da30)

Eserde iki yerde geçen bölümün KISA (8 nota) kaydında motor "bulamadım" yerine ilk geçişi seçiyor. Neden: yer iki yoldan
bulunur. Aralık yolu (Smith–Waterman, aralık dizisi) ikinci, örtüşmeyen adayı hesaplar ve motor tur 2 Y3 kuralıyla
(`ozdesOran` 0,80; iki adayın baş VE son yazılı ölçüsü ±1 içinde değilse özdeş) Bulunamadi döner. Kısa kayıtta aralık
yolu z/kapsama eşiğini geçemeyince MUTLAK perde yolu (ön-kayıt tur 1 Ek 1) devreye girer; bu yol `ikinciPuan = 0`
döndürdüğü için denetim hiç yapılmıyor ve SW'nin ilk bulduğu geçiş seçiliyor. Sentetik örnek (birim test): 8 nota, bir
notası bir tam ses yanlış, eserde ölçü 1–2 = 9–10 → tur 3 "ölçü 1–2". Uçtan uca örnek (bas, ölçü 1–3 = 5–7, kayıt ölçü
1–2): tur 3 "ölçü 1–2".

## 1. Değişiklik (tek)

`SembolikHizalama.mutlak`: en iyi eşleşmeden sonra ikinci aday, birincinin yazılı notaları yasak, AYNI kaydırma T ile
(genel ton tek; T taraması yalnız birinci için) `swMutlak` yeniden; `ikinciPuan` / `ikinciYol` döner, `mutlakYol = true`.
Motor (`SembolikKontrolMotoru`, `Ayar.ozdesMutlak`): aralık yolundaki AYNI kural (oran 0,80 ve "aynı yer" tanımı
değişmeden) mutlak yoldan bulunan yere de uygulanır. Yeni eşik ya da ızgara yok; `ozdesOran` tur 2'de seçildiği gibi.
`ozdesMutlak = false` tur 3 davranışıdır (taban koşusu bununla, aynı dalda).

**Y-46'dan farkı:** Y-46 (kısa kayıtta bölüt < 6 / < 8 → bulamadım) kısa kayıtların HEPSİNİ, eserde tek yere oturanlar
dahil, reddetti; doğru yer %90,1 → %85,5 düştü, yanlış yer aynı kaldı. Burada uzunluk eşiği yok: yalnız mutlak yolun
bulduğu yerde puanca yakın (≥ 0,80 ×) İKİNCİ bir aday BAŞKA yazılı ölçülerde varsa bulamadım. Eserde tek yere oturan kısa
kayıt etkilenmez. Beklenti: doğru yerden yalnız gerçekten belirsiz (iki yerde geçen) kısa kayıtlar düşer.

## 2. Kabul kuralı (dev, tam koşu; taban `KONTROL_OZDES_MUTLAK=0`, aday varsayılan)

- Yer yanlış (yeri olan + ilgisiz) ARTMAZ.
- Yer doğru en çok 1 puan düşer (%90,1 → ≥ %89,1).
- Öbür satırlar gerilemez: ilgisiz doğru ret, hata yakalama HEPSI, tür doğruluğu, haksız ceza (temiz / gürültü / HEPSI),
  eşlik işareti, ton ±10 c. (Yeri bulunamayan kayıtta notalar puanlanmaz; nota satırlarındaki kayıt kümesi küçülebilir —
  değ. yok oranıyla birlikte verilir, kural 3.)
- Tutmazsa değişiklik kapalı (`ozdesMutlak = false`) ve YASAKLI'ya Y-49'dan yazılır.

## Sonuç

(ölçümden sonra eklenecek)
