# V23 ön-kayıt: "İlk notanı bul"da geniş vibrato

Tarih: 23.12.2026. Bu belge held-out ölçümünden önce yazıldı; ölçütler sonradan gevşetilmez.

## Bulgu (ölçüm, ürün değişmeden)

`IlkNotaVibratoOlcumTest` (ILK_VIB=1; harmonikli sentetik ses → PitchTracker → IlkNotaBulucu, hedef 43/48/55/60/67,
vibrato hızı 5/6/7 Hz, tohum 1–4, 6 sn ses). Doğru söyleyişte (sapma 0) "Buldun": vibrato ±25…±70 c 60/60; ±80 c 46/60;
±100 c 40/60. 30 c pes söyleyişte: ±70 c'a kadar 0/60, ±100 c'ta 3/60 (haksız "Buldun"). Mevcut `IlkNotaBulucuTest`
vibratoyu en çok ±40 c ile sınıyordu. Geniş vibratolu (±80 c ve üstü) doğru söyleyen korist "Buldun"u geç alıyor ya
da hiç alamıyor; ±100 c'ta yarım cümlelik vibrato döngüsü pencerenin merkezini kaydırıp 30 c pes sesi içeri alıyor.

## Aday (dev'de ayarlanır, held-out'tan önce dondurulur)

`IlkNotaBulucu.vibratoYumusatSn` (w): karar penceresindeki sesli değerler, merkez, iki yarı merkezi ve çeyrekler
arası açıklık hesaplanmadan önce ±w/2 içindeki sesli değerlerin ortalamasıyla yumuşatılır (bir vibrato döngüsü
ortalanınca vibrato söner; kayarak geçiş eğimi sönmez). w = 0 eski davranış. Ekrandaki sayı ve ilerleme değişmez.
Hedefe bakan bir şey yok; yalnız sesin kendisi yumuşatılır.

## Ölçütler

Dev: yukarıdaki küme (tohum 1–4). Held-out: hedef 41/46/53/58/65/70, vibrato hızı 4,5/5,5/6,5 Hz, tohum 11–16, bir kez;
aday kapalı (w = 0) ve açık aynı seslerde. Vibrato kümesi ±25/±50/±70/±80/±100 c; sapma 0, ±12 c (doğru) ve −30, +30,
−40 c (yanlış).

1. Doğru söyleyişte "Buldun" (açık): vibrato ≤ ±70 c'ta %100; ±80 ve ±100 c'ta ≥ %95.
2. Yanlış söyleyişte (±30, −40 c) "Buldun" (açık): bütün vibratolarda 0 ve ≤ kapalı.
3. Doğru söyleyişte "Buldun" süresinin ortancası (açık) ≤ kapalı + 0,2 sn.
4. Gerileme yok: `IlkNotaBulucuTest` aday açıkken bütün testleriyle geçer (oktav, kayarak geçen ses, sessizlik dahil).

Ölçütlerden biri tutmazsa aday ürüne girmez ve YASAKLI-YONTEMLER'e yazılır.

## Dev sonucu (23.12.2026; held-out harcanmadı)

Dev kümesinde (vibrato ±25/±50/±70/±80/±100 c; sapma 0, ±12, ±30, −40 c; her hücre 60 ses):

| w (sn) | doğru, ±80 c | doğru, ±100 c | +30 c, ±100 c | −30 c, ±100 c | ≤ ±80 c'ta yanlış |
|---|---|---|---|---|---|
| 0 (ürün) | 50–51/60 | 39–40/60 | 4/60 | 5/60 | 0 |
| 0,15 | 60/60 | 60/60 | 1/60 | 4/60 | 0 |
| 0,20 | 60/60 | 60/60 | 1/60 | 3/60 | 0 |
| 0,25 | 60/60 | 60/60 | 1/60 | 5/60 | 0 |

Doğru söyleyişte ölçüt 1 tuttu, süre ortancası aynı (1,28 sn). Ölçüt 2 (yanlışta 0) ±100 c'ta tutmadı: yumuşatma
yanlış "Buldun"u azalttı ama sıfırlamadı. Yan deneme: merkezi %10–%90 yüzdeliğin ortasıyla almak (kısmi döngüye
dayanıklı olsun diye) yanlış "Buldun"u artırdı (±100 c, −30 c: 23/60). Dev'de ölçüt tutmadığı için held-out koşulmadı;
kod geri alındı (Y-252). Ölçüm testi (`IlkNotaVibratoOlcumTest`, ILK_VIB=1) kaldı.

Sonraki deneme için: ±100 c'taki yanlış "Buldun" ürün ayarında da var (4–5/60). Yanlış bulmanın kaynağı (ölçer hatası mı,
yavaş titreme mi) ayrıca teşhis edilmeli; merkezi vibrato döngüsüne hizalayan bir kestirim ve yeni held-out kümesi gerekir.

## V24 ek ölçüm: kayarak giriş (23.12.2026)

`IlkNotaVibratoOlcumTest.kayarakGiris` (ILK_KAYMA=1): doğru söyleyiş (vibrato ±40 c), notaya 0,15/0,3/0,5 sn'de −500,
−200, −100, +100, +300 c'tan doğrusal kayarak giriş; hedef 43/48/55/60/67, vibrato 5/6 Hz, tohum 1–4. Her hücrede 40/40
"Buldun"; ortanca 1,28 sn (kaymasız ile aynı), en geç 1,42 sn (−500 c, 0,5 sn). Aralık söylerken alttan ya da üstten
kayarak girmek bulmayı geciktirmiyor; ürün değişikliği gerekmedi.

## V25 ek ölçüm: Bas'ta zayıf temel (23.12.2026)

`IlkNotaVibratoOlcumTest.zayifTemel` (ILK_TEMEL=1): doğru söyleyiş, hedef 40/43/48/52/55 (Mi2–Sol3), temel genliği 1;
0,3; 0,1; 0 (temelsiz, yalnız harmonikler), vibrato ±30 c, 5/6 Hz, tohum 1–5. Her hücrede 10/10 "Buldun", hiçbirinde
"bir oktav tiz" yok. Temeli zayıf Bas sesi ilk notayı bulmada oktav hatasına yol açmıyor (sentetik ses).

## V27 teşhis: ±100 c vibratoda 30 c yanlış sesin "Buldun" alması (23.12.2026)

`IlkNotaVibratoOlcumTest.yanlisBuldunTeshisi` (ILK_TESHIS=1; ürün ayarı, dev seslerinde ±30 c, ±100 c vibrato). 9
yanlış "Buldun"un hepsinde "Buldun" anındaki 1 sn'lik pencere: 44 karenin hepsi sesli, ölçülen ortalama −23,1…−24,9 c
(−30 c'ta) ve +25,2…+25,8 c (+30 c'ta), ölçülen vibrato genişliği ±50–60 c (ölçerin 46 ms penceresi gerçek ±100 c'u
daraltıyor). Sesin içindeki yavaş titreme (rastgele yürüyüş) ve geniş vibratoda ortalamanın kestirim payı birlikte,
6 sn'lik seste kayan pencerelerden birinde ortalamayı sınırın (±25 c) 1–7 c içine getiriyor. Yani hata, karar
kuralında hedefe kayan bir yanlılık değil; sınırın 5 c dışındaki sesin, geniş vibratoda ölçüm payı içinde kalması.
−40 c'ta hiçbir vibratoda yanlış "Buldun" yok. Yeni bir deneme ±30 c için ölçütü bu kestirim payıyla birlikte, yeni
bir ön-kayıt ve yeni held-out kümesiyle tanımlamalı; V23'ün ölçütü değiştirilmedi.
