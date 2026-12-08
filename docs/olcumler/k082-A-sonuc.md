# K-082 yöntem A sonucu: algısal perde (07.12.2026) — TUTMADI

Ön-kayıt: `docs/olcumler/k082-A-onkayit.md` (Ek 1–4). Kod: `AlgisalPerde.kt`. Ürün davranışı değişmedi, çünkü
`ScoringSettings.algisalPerde` ve `SembolikKontrolMotoru.Ayar.algisalPerde` bayrakları varsayılan olarak **kapalı**
(null). Ölçüm: `K082AOlcumTest` + `scripts/k082_a_olc.py`. Ham dökümler git dışında (scratchpad).

**Karar:** Dört aday da eğitimde ön-kayıt §5'i geçemedi. V1–V3 gri koşulunu aşıyor (+0,66…+1,42 puan). V4'ün haksız
kırmızısı tabanla aynı kaldı (211 → 211). Bu yüzden dışarıda tutulan küme **harcanmadı**, test kümesine dokunulmadı.
Aday kalmadığı için A2 (`GercekPuanTest ALGISAL=…`) koşulmadı. Gerçek 5 kayıtta dört aday da tabandan kötü çıktı;
ön-kayda göre gerçek kazanır. YASAKLI'ya Y-160…Y-162 olarak yazıldı.

## Önce → sonra: doğru söylenen notada haksız kırmızı (gri)

| Küme | Ayar | Soprano | Alto | Tenor | Bas | S/T\* | Toplam |
|---|---|---|---|---|---|---|---|
| eğitim (110) | taban | %4,6 (%14,2) | %6,9 (%7,2) | %0,9 (%4,4) | %5,4 (%8,7) | — | %5,35 (%9,8) |
| eğitim | V1 | %4,0 (%15,1) | %5,5 (%9,2) | %0,9 (%5,2) | %4,7 (%9,9) | — | %4,46 (%11,2) |
| eğitim | V2 | %4,5 (%14,6) | %6,1 (%8,1) | %0,9 (%5,2) | %5,2 (%9,4) | — | %4,96 (%10,5) |
| eğitim | V3 | %4,4 (%14,6) | %5,9 (%8,1) | %0,9 (%5,2) | %5,5 (%9,4) | — | %4,88 (%10,5) |
| eğitim | V4 | %4,9 (%14,2) | %6,5 (%7,2) | %0,9 (%4,4) | %6,0 (%8,7) | — | %5,35 (%9,8) |
| gerçek (5) | taban | %3,9 (%2,1) | %1,6 (%0,0) | — | %6,9 (%12,3) | %4,2 (%3,4) | %4,5 (%5,5) |
| gerçek | V1 | %6,2 (%5,3) | %2,5 (%0,8) | — | %7,2 (%15,4) | %3,2 (%5,4) | %5,1 (%8,0) |
| gerçek | V2 | %6,3 (%2,1) | %2,5 (%0,0) | — | %8,2 (%12,8) | %4,2 (%3,7) | %5,7 (%5,7) |
| gerçek | V3 | %5,4 (%2,1) | %2,5 (%0,0) | — | %7,7 (%12,8) | %4,2 (%3,7) | %5,3 (%5,7) |
| gerçek | V4 | %3,6 (%2,1) | %1,2 (%0,0) | — | %7,9 (%12,3) | %4,2 (%3,4) | %4,7 (%5,5) |
| dış (54) | — | koşulmadı | | | | | |

Gerçek tabanı teşhisle bire bir aynı (57/1268), ölçüm yolu böylece doğrulandı. Eğitimde eşliksiz / eşlikli kayıt
(bilgi): taban %3,7 / %11,2, V4 %3,6 / %11,3. Eşlikli kayıtta ölçer kimi notada eşliğin perdesini ölçüyor; bu A'nın
kapsamı dışında. Tabanda Soprano grisi %14,2, yani §7'nin "gri ≤ %10" DoD satırı tabanda da tutmuyor.

## Hata yakalama (eğitim, hata eşi; gri)

| Satır | taban | V1 | V2 | V3 | V4 |
|---|---|---|---|---|---|
| Birleşik (yarım, tam, oktav, yanlış nota, pes/tiz 100/200) | %97,6 (%25,0) | %97,7 (%26,2) | %97,6 (%25,4) | %97,6 (%25,4) | %97,5 (%25,0) |
| Yarım ses | %95,8 (%5,6) | %95,8 (%6,8) | %95,8 (%6,8) | %95,8 (%6,8) | %95,8 (%5,6) |
| Oktav | %99,3 (%18,9) | %99,2 (%21,3) | %99,3 (%18,9) | %99,3 (%18,9) | %100 (%18,9) |
| Bas birleşik | %97,0 (%35,3) | %96,9 | %97,0 | %97,0 | %93,9 (%35,3) |
| Hızlı nota haksız (< 150 ms) | %1,7 (%8,0) | aynı | aynı | aynı | aynı |
| Gerçek hata (hakem KAYIT_SAPMASI) kırmızı | 14/29 | 10/26 | 13/29 | 13/29 | 13/29 |

## Neden tutmadı (eğitimde teşhis)

- Gri artışının hepsi `DEG_YOK_ARKAPLAN`'dan. Pencere notanın yazılı başına genişleyince kapının güvenmediği kare oranı
  artıyor. V4 bunu kapattı.
- Taban ile V2 arasında 34 kırmızı düzeldi, 30 yeni kırmızı çıktı. Yeni kırmızıların çoğunda "ikinci yarı" seviyesi,
  ölçerin sıçradığı karelere oturmuş (yüzlerce ya da binlerce cent). V4 bütün pencere ortancasıyla bunu kapattı, ama
  kazanç da sıfırlandı.
- Gerçek kayıtta değişen notaların çoğu sınırda (50 c → 60–70 c). Bunlar teşhisin "tutarlı sapma (gerçek pes/tiz
  adayı)" notaları: algısal çekirdek sapmayı daha büyük ölçüyor. Tabanın sabit payı (min(120 ms, %20)) kayarak girişi
  zaten büyük ölçüde atıyor. Söyle'nin haksız kırmızısı çekirdek seçiminden değil, ölçer katmanından (oktav/harmonik
  sıçraması, eşlik, perde kestirimi) ve gerçek 50–70 c sapmalardan geliyor. Bunlar oktav ajanının ve P'nin kapsamında.

## Kontrol

Çekirdek Kontrol'e bağlandı (`SembolikKontrolMotoru.Ayar.algisalPerde`, kapalı). Ölçüm testinde `K082A_KONTROL=1`
ile koşar. Aday kalmadığı için Kontrol bilgi satırı koşulmadı.
