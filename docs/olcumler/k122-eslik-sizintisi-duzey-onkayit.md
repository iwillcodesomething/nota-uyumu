# K-122 ön-kayıt: eşlik sızıntısında düzey kapısı (13.12.2026)

## Önce: K-121 tutmadı
K-121 adayı (hedefli kanıttan gelen kare hata eşiğinin ötesindeyse sayılmaz; ön-kayıt k121-eslik-sizintisi-onkayit) dev'de
sızıntıyı sıfırladı (rms 0,001 ve 0,002'de 0 kırmızı) ama ölçüt 2 ve 3'ü tutmadı: normal söyleyişte ±100 c yanlış uzun
notaların 2'si kırmızı olmadı (70/72), kısık söyleyişte yanlış uzun notaların kırmızısı 19 → 16 / 36. Dev'de bakılan b
varyantı (yalnız oktav adayından gelen hedefli kare) de tutmadı (sızıntıda 2 kırmızı, kısık 17/36). Held-out (601–605)
harcanmadı. Y-244.

Ders: hedefli kanıt dalı, kısık söyleyen koristin yanlış notasını da sızıntıyı da aynı yoldan buluyor; daldan ayrılamıyor.
Ayıran şey düzey: InsanSesi'de −20 dB kısık söyleyişin sesli pencerelerinde rms ortancası ≈ 0,007 (Bas ve Tenor, %10'luk
dilim 0,004–0,005); sızıntı rms 0,001–0,002.

## Aday (tek)
K-121'deki kural yalnız **kısık** hedefli karelere: perde hedefli kanıttan geldiyse ve o karenin hedefli penceresinin
rms'i [HEDEFLI_KISIK_RMS] = **0,003** (≈ −50 dBFS) altındaysa, oktav katlanmış sapması hata eşiğinin ötesindeki kare
sayılmaz (ne doğru ne yanlış). Daha yüksek düzeydeki hedefli kare ve YIN karesi eskisi gibi. Gerekçe: o düzeydeki ses
koristin değil kulaklık sızıntısı olma olasılığı yüksek; doğru yöndeki kare yine sayılır. Dal ve düzey bilgisi
`PitchSample.hedefliRms` (varsayılan null; puanlama okumaz). Ölçüm, puanlama ve sonuç ekranı değişmez.

## Ölçütler (K-121 ile aynı, hepsi)
Dev: Bas 119/401/402/403/501/502/503, Tenor 504/505. Held-out (bir kez): Bas 601/602/603 (söyleyiş 31/32/33), Tenor
604/605 (34/35).
1. Eşlik sızıntısı rms 0,001 ve 0,002: 0 kırmızı nota.
2. Doğru söyleyişte kırmızı ≤ %5; dört sessizlik türünde 0 kırmızı; 200 c ve ±100 c yanlış uzun notaların hepsi kırmızı.
3. Kısık söyleyiş (−20 dB): yanlış (200 c) uzun notalardan kırmızı olan sayısı adaydan önceki kuraldan az değil; doğru kısık
   söyleyişte kırmızı ≤ %5.

Raporlanan: sızıntı rms 0,003 / 0,005 / 0,01. Tutmazsa geri alınır, YASAKLI'ya yazılır.

## Sonuç (13.12.2026) — tutmadı, geri alındı
Dev: kısık yanlış notalarda kırmızı 19/36 = önceki 19 (ölçüt 3 ✓), kısık doğruda 5/450 ✓, ama sızıntı rms 0,001/0,002'de
kırmızı kaldı (401: 2, 402: 1, 501: 1+2, 502: 1, 503: 1+5, 504: 1+3; ölçüt 1 ✗). Sızıntı kareleri düzey kapısını yer yer
aşıyor; düzey ve dal tek başına sızıntıyı kısık söyleyişten ayırmıyor. Held-out harcanmadı. Y-245.
