# Hoparlörle puanlama: ölçümler (ara durum)

Görev: `docs/GOREV-2-EK.md` §2. Durum: **sürüyor**. Katmanlar ortak çekirdekte yazıldı ve deneyde ölçüldü;
henüz uygulamaya bağlanmadı (uygulama bugün hoparlörde YIN ile puanlıyor). Sıra: Ek görev 3'ten sonra.

## Deney düzeneği

`core/src/jvmTest/.../HoparlorDeneyi.kt`. Isınma Korali'nin 4 partisi, her biri 6 kez, rastgele hatalarla
"söylenir". Sentetik korist: formantlı ses, vibrato (±25–40 cent, 5–6 Hz), ünsüz ve nefes. Öbür partiler telefon
hoparlöründen çalar: küçük hoparlör modeli (300 Hz altı zayıf, yumuşak kırpma), oda dürtü yanıtı (RT60 0,3–1,2 sn),
gürültü. Hatalar: 0, ±20 cent (doğru), ±50 cent (sınır), ±100 cent, yanlış nota (+300 cent) (yanlış), geç giriş (doğru).

Ölçütler:
- **Haksız ceza:** kulaklıkla doğru sayılan doğru bir söyleyişin hoparlör yüzünden yanlış sayılması.
- **Yanlışı doğru sayma:** ≥ 100 cent hatalı notanın doğru sayılması.
- **±50 cent:** tolerans (±35) sınırında olduğu için ayrı raporlanır; hoparlörlü kararın kulaklıklıyla aynı olma oranı.
- **Kapsama:** unison/oktav anları dışındaki notalardan değerlendirilenlerin oranı.

Komut: `HOPARLOR_DENEYI=1 ZINCIR=yin,hedefli ./gradlew :core:jvmTest --tests '*HoparlorDeneyiTest*'`.

## Sonuçlar (orta ses, oda RT60 0,5 sn; ilk satır kendi parti de çalarken)

| Katman | Haksız ceza | Yanlışı doğru sayma | Kapsama | Puan farkı medyan / %95 |
|---|---|---|---|---|
| Hiçbiri (kendi parti hoparlörde, YIN) | %5,0 | %49,8 | %100 | 16,5 / 32,5 |
| 2.1 (kendi parti çalmaz), YIN | %56,6 | %21,9 | %100 | 24,6 / 47,7 |
| 2.1 + 2.5 (hedefi bilen perde, kalibrasyonla) | %1,3 | %5,3 | %100 | 4,2 / 11,0 |
| Hedef | ≤ %1 | ≤ %1 | ≥ %90 | ≤ 2 / ≤ 5 |

Tüm koşullar (2.1 + 2.5): haksız ceza %1,3–4,0, yanlışı doğru sayma %0–6,1; en kötü durum gürültülü oda (haksız
ceza %4,0) ve yankılı salonda yüksek ses (%2,0). Kulaklık koşulunda da yanlışı doğru sayma %6,9: kalan hata
hoparlörden değil tahmin yönteminden geliyor (sıradaki iş).

## Ara bulgular

- 2.1 tek başına yetmiyor: kör YIN, hoparlördeki öbür partilerin perdesini koristinki sanıyor.
- Pencere sızıntısı (Hann yan lobları) ve nefes gürültüsünün tepeleri "kanıt" sanılıyordu; yanlış notanın üçte biri
  doğru sayılıyordu. Sızıntı ve yerel taban denetimi eklendi.
- Kalibrasyon (log sweep): gecikmeyi 1 ms içinde, RT60'ı ±0,05 sn içinde buluyor; kulaklığı ayırt ediyor.
- Henüz yok: 2.4 yankı silici, puan farkının küçültülmesi, arayüz (2.6), gerçek kayıtlarla deney (Ek görev 3 §6),
  iki telefonlu cihaz testi.
