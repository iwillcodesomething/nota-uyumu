# K-082 C — akort kayması: ön-kayıt (ölçümden ÖNCE commit edilir)

Tarih: 07.12.2026. Dal `k082-C` (taban bbf9d82). Görev: `docs/gorevler/GOREV-INSAN-DOGRUSU.md` §3 (akort kayması tanımı),
§6 C, §7. Teşhis: `docs/olcumler/insan-dogrusu-teshis.md` (Söyle sonucu haksız kırmızısında akort payı %5 = 3/57 nota, hepsi
Kızılcıklar Bass; kayıtta +23 → +40 c, tepe +49 c). Bu belge adayları, ızgarayı, seçim kuralını ve ölçütleri ölçümden önce
sabitler; değişirse tarihli Ek yazılır, eski satır silinmez. Telif: yalnız özet sayılar commit edilir.

## 1. Hipotez

Ürünün akort kestirimi (Karar #3) yalnız hedefe ±25 c yakın kareleri alır; şarkıcı +35…+50 c kaydığında dağılımın ucunu
görür (A1 teşhisi: +9…+13 c) ve kaymış ama kendi içinde doğru notalar sarı/kırmızı olur. Kaymayı dağılımın gövdesinden
kestiren bir yöntem, gerçek Bas kaydında akort kaynaklı haksız kırmızıyı düşürür; hata yakalamayı düşürmez.

**Beklenti (dürüst sınır):** teşhise göre akort payı küçük (gerçek 3/57 nota); insanlaştırılmış kümede üretecin kayması
da küçük (eğitim etiketleri, `kayma_cent` mutlak: eşliksiz ortanca 19 c, p95 27 c, en çok 30 c; eşlikli p95 12 c, en çok
13 c). C tek başına DoD'yi (Bas ≤ %5) büyük olasılıkla tutturamaz; ölçülecek olan C'nin katkısı ve bedelidir.

## 2. Veri ve bölme

| Satır | Kaynak | Eğitim (seçim) | Dış (aday başına BİR kez) |
|---|---|---|---|
| İnsanlaştırılmış | `testdata-ozel/insan-dogrusu-v1`, bölme `docs/olcumler/insan-dogrusu-v1-bolme.json` | `egitim` 110 kayıt / 55 eser | `disarida` 54 kayıt / 27 eser |
| Gerçek tek sesli | `testdata-ozel/ses` + `hakem/` | eser k_z_lc_klar_oldu_mu_1: Kızılcık Alto, Kızılcık Soprano, Kızılcıklar Bass | Bisiklet Bass_yeni, J'entends soprano-tenor |

- `test` kümesi (18 eser) AÇILMAZ; ölçüm testi `test` kipini reddeder.
- İnsanlaştırılmış: zaman çizelgesi `KulliyatVeri.planliKesin`; etiket i ↔ nota i; kayıt 40 sn'de kesik. Doğru eş (temiz):
  haksız kırmızı; hata eşi (hatali): yakalama.
- Gerçek: "doğru" = hakem sınıfı yok ya da UYUYOR (K-082 A ile aynı sayım; taban 57/1268 beklenir); KAYIT_SAPMASI
  notaları "gerçek hata" bilgi satırı. Gerçek kayıtta eklenen hata yok: yakalama yalnız insanlaştırılmış kümeden.
- Gerçek eğitim yarısı yansız DEĞİL: Y-49 (A1 ızgarası) aynı Kızılcık kayıtlarında ölçüldü ve yöntem fikirleri o
  teşhisten geliyor. Gerçek dış yarı (Bisiklet Bass, J'entends) bu yöntem ailesiyle seçimde hiç kullanılmadı.
- Ölçüm: ses Söyle sonucunun ürün yolundan BİR kez geçer (`SoyleSonrasiOlcum.olc` + `oktavla`), kareler git dışı
  önbelleğe yazılır; adaylar aynı karelerle `Scorer.evaluate` ile puanlanır (ölçüm katmanı değişmez).

## 3. Ölçütler (hepsi; Bas HER satırda ayrı; her satırda gri oranı)

1. Doğru söyleyişte haksız kırmızı (accuracy < 0,5; payda değerlendirilen nota) ≤ %5, HER partide (S, A, T, Bas);
   insanlaştırılmış ve gerçek ayrı.
2. Hata yakalama (insanlaştırılmış hata eşi; yarım ses, tam ses, oktav, yanlış nota, pes/tiz 100/200 c birleşik) ≥ %98.
3. A2: ≥ 80 c hata notaları (2'nin oktav dışı türleri) ≥ %99; yarım ses ve oktav ayrı satır.
4. Değerlendirilemeyen (gri; payda bütün etiketli nota) ≤ %10, her parti. Gri artışıyla gelen iyileşme sayılmaz.
5. **Genel pes/tiz denetimi** ("yarım ses pes söyleyen doğru sayılmasın"): doğru eşin kareleri, ölçüm zincirinden SONRA
   ve puanlamadan ÖNCE toptan k cent kaydırılır, k ∈ {−100, +100, −50, +50}. Raporlanan: kırmızı / yeşil (accuracy ≥
   0,999) nota payı, taban ve aday. Şart: k = ±100'de adayın kırmızı payı tabandan en çok 1 puan düşük, yeşil payı
   tabandan en çok 0,5 puan yüksek. k = ±50 raporlanır; eşlikli kayıtta yeşil payı tabandan en çok 2 puan yüksek olabilir.
   Sınır: ses yeniden üretilmez; ölçerin kaydırılmış seste farklı davranması bu denetimde görünmez.
6. ±25 c tolerans ve `hataCent` DEĞİŞMEZ; ölçüm (kare) katmanı ve değerlendirilebilirlik kuralları değişmez.

Taban = bayrak kapalı ürün (`ScoringSettings()`), aynı kareler. Not: K-082 A/B ölçümlerinde taban eğitimde yakalama
%97,6–98,6, Soprano grisi %14: ölçüt 2 ve 4 tabanda da tutmuyor olabilir; mutlak DoD kararı ayrıca, seçim tabana göre.

## 4. Adaylar (en çok 3)

Ortak: bayrak `ScoringSettings.akortKaymasi` (varsayılan `null` = kapalı, bit bit aynı). En çok kayma `enCok`: eşliksiz
45 c (bugünkü `maxTuningCents`), **eşlikli 20 c**. Eşlikli sınırın gerekçesi (ölçülen): eğitim etiketlerinde eşlikli
kayıtların gerçek kayması en çok 13 c (p95 12 c); 20 c bunun üstünde ve tolerans (25 c) altında, yani eşliğe göre 50 c
pes söyleyen yeşil olamaz (|d| ≥ 30 c). Sınır: etiketli GERÇEK eşlikli kayıt yok; üretecin eşlikli kayması bir varsayım
(eşliksizin yarısı). Ölçümde kayıt koşulu etiketten (`kosul.eslik`) alınır; ürüne bağlama (Söyle'de eşlik çalıyor mu)
ayrı iş.

- **C1 — izleyen kabul penceresi (İZLE):** Karar #3 kestirimi gibi hedefe göre kare sapmalarından, ama kabul penceresi
  (genişliği aynen ±25 c) 0'a değil bir önceki kestirime ortalanır. Yarım saniyelik adımlar, ±W sn pencere, ≥ 15 kare;
  adım başına değişim en çok H c (yavaş kayma); ilk adımda yakınsayana kadar yinelenir (en çok 10). Izgara: W ∈ {6, 12},
  H ∈ {2, 5}.
- **C2 — hedefsiz ızgara + yalnız lehte (IZGARA):** mevcut A1 `AkortIzgarasi` (hedefsiz, cent mod 100) ikinci kestirim
  olarak; her puanlama biriminde ürün kestirimi ve ızgaradan ortancası hedefe yakın olan kullanılır. Yani ızgara notayı
  yalnız iyileştirebilir. Izgara: W ∈ {6, 12}.
- **C3 — nota düzeyi iki geçiş (NOTA):** ilk geçişte (kayma düşülmeden) her birimin merkez sapması; kayma = merkezi
  |sapma| < `hataCent` olan (kısa olmayan, değerlendirilmiş) birimlerin ±W sn'deki ortancası (≥ 5 birim; azsa 0). İkinci
  geçiş bu kaymayla. Izgara: W ∈ {6, 12}.

"Kayma ayrıca raporlanır": seçilen adayın kestirimi rapora ilk/son 10 sn ortancası olarak yazılır (bilgi).

### Y-1 ve hedef bilgisinin sınırı

- Hiçbir aday ölçümü (kareleri, sesli/sessiz kararını, değerlendirilebilirliği) değiştirmez; "ses yoksa ölçme" yok.
- C2'nin kestirimi hedeften bağımsız; hedef yalnız "iki kestirimden hangisi" seçiminde (nota düzeyi, yalnız lehte)
  kullanılır. Bunun bedeli (hata notasının da lehine çalışması) ölçüt 2, 3 ve 5 ile ölçülür.
- C1 ve C3 hedefi bugünkü ürün (Karar #3) gibi yalnız yavaş kayma istatistiğine hangi karenin/notanın gireceğini
  seçmekte kullanır. Sınırları: C1 ±25 c pencere + adım hızı; C3 |sapma| < hataCent + ortanca; hepsi `enCok` ile kesilir.

## 5. YASAKLI ve kararlardan farkı

- **Y-49 (A1 hedefsiz ızgara, tek başına):** haksızı Soprano ve Alto'da artırdı (ortalama ızgara, doğru notaları
  −25…−60 c'ye itti; W 6'da dal değişimi). C2 ızgarayı ürün kestiriminin YERİNE değil YANINA koyar ve yalnız lehte
  kullanır: Y-49'un gerileme mekanizması (doğru notanın itilmesi) kural gereği oluşamaz; karşılığında yakalama riski
  ölçülür. C1 ve C3 ızgara kullanmaz (mod 100 yok, dal belirsizliği yok); ortalama yerine ortanca (gövdeyi izler).
- **Karar #3 (±60 → ±35 → ±25 kare kabul penceresi):** pencere genişletilmez. C1'de genişlik aynı, merkez kayar. C3 kare
  değil nota merkezi kullanır ve kırmızı olmayan notalarla sınırlıdır; Karar #3'ün gerekçesi (geniş pencerede hata
  karelerinin kaymayı çekmesi) C3'te ortanca + ≥ 5 birim ile sınırlanır, yine de ölçüt 2–3 ile ölçülür.
- **Y-12/Y-14 (plato/vibrato merkezi), Y-160…Y-162 (algısal perde), Y-180 (zaman penceresi):** birim merkezi, çekirdek ve
  pencere aynen; yalnız kayma kestirimi değişir.
- **Y-37 k / Y-48 / Y-152 (nota başına katlama):** nota başına perde düzeltmesi yok.

## 6. Seçim kuralı ve karar

- **Seçim YALNIZ eğitimde** (insanlaştırılmış eğitim + gerçek eğitim), aday başına ızgarasından bir ayar. Uygunluk:
  (a) haksız kırmızı insanlaştırılmış her partide ≤ taban ve gerçek eğitim her kayıtta ≤ taban (nota sayısıyla);
  (b) gri hiçbir partide artmaz (en çok +0,1 puan); (c) yakalama birleşik ve A2 tabandan en çok 1 nota düşük; yarım ses
  ve oktav ayrı ayrı en çok 0,5 puan düşük; (d) ölçüt 5.
  Uygunlar içinde: gerçek eğitim Bas haksızı en düşük → eşitlikte insanlaştırılmış toplam haksız en düşük → küçük W, H.
- Eğitimde uygun ayarı olmayan aday TUTMADI: dış yarı o aday için harcanmaz, YASAKLI'ya (Y-210…) yazılır.
- **Dış yarı:** uygun adayın seçilen ayarı bir kez koşar (insanlaştırılmış dış + gerçek dış). "İyileşme tuttu" = dışta
  (a)–(d) sağlanır ve haksız kırmızı en az bir satırda düşer. "DoD tuttu" = ölçüt 1–4'ün mutlak değerleri de sağlanır.
  Gerçek ile insanlaştırılmış çelişirse gerçek kazanır.
- Üç aday da tutmazsa gerekçeli ENGEL; ölçüt gevşetilmez.

## Ek 1 (08.12.2026; eğitim ölçümünden SONRA, Ek 1 adayı ölçülmeden ÖNCE; dış yarı hiç koşulmadı)

### E1.1 Eğitim sonucu: üç aday da §6'ya göre UYGUN DEĞİL (ayrıntı `k082-C-sonuc.md`)

Taban `a08d77f` birleştirildi (A/B/P/O/M bayrakları kapalı; altın değer testi aynı). 8 ayarın hiçbiri uygun değil:

- **C1 (İZLE), 4 ayar:** gerçek Kızılcık Soprano haksız 13 → 20 ((a) bozuldu); genel −100 c kaydırmada kırmızı payı
  insanlaştırılmışta −4,4…−12,7 puan, gerçekte −65 puan ((d) bozuldu): pencere kaymış gövdeyi izleyip −45 c'ye oturuyor.
- **C3 (NOTA), 2 ayar:** gerçek Soprano 13 → 14/15 (a); yarım ses −0,6 puan (c); −100 c'de kırmızı −1,1…−5,2 puan
  (insanlaştırılmış), −10,7…−29,9 puan (gerçek) (d).
- **C2 (IZGARA + lehte), 2 ayar:** (a), (b) tutuyor (insanlaştırılmış haksız 211 → 196/197, gerçek Kızılcıklar Bass 28 →
  11/12, Soprano 13 → 12, Alto 4 → 3); W 12'de (c) de tutuyor. Ama (d): gerçekte −100 c kaydırmada kırmızı −22,8 puan,
  insanlaştırılmış eşlikli −50 c'de yeşil +5,3…+6,4 puan.

Teşhis (C2, kayıt kayıt): −100 c'deki düşüşün tamamı Kızılcık Alto'dan (kırmızı 210 → 9 / 244). Izgara "önceki değere en
yakın dal" kuralıyla bu kayıtta −45 c dalına oturuyor (kaydırılmamış kayıtta da; orada lehte kuralı zararı önlüyor); −100 c
kaydırılınca gerçek sapma ≈ −75 c iken −45 c "kayma" sayılıp affediliyor. Soprano ve Bass'ta −100 c'de C2 = taban
(298 → 298, 145 → 145). Eşlikli +6 puanın nedeni: üretecin şarkıcısı birkaç cent tiz; −50 c kaydırma ≈ −44 c eder, 20 c
sınırıyla |d| ≈ 24 c ≤ 25 c yeşil kalıyor (ön-kayıttaki "|d| ≥ 30" hesabı şarkıcının kendi sapmasını saymıyordu).

### E1.2 Sonradan eklenen aday (ön-kayıt dışı; "en çok 3 aday" sınırının dışında, ayrı işaretlenir)

- **C2b — IZGARA + lehte, ana dal, yalnız eşliksiz:** C2 ile aynı; iki fark: (1) ızgara dal sürekliliği YOK: her adımda
  dairesel ortalamanın ana değeri g ∈ (−50, 50] (en çok `enCok`); böylece kestirim ±100 c toptan kaymaya DEĞİŞMEZ
  (mod 100), yarım ses pes/tiz söyleyişte ızgara sapması ≈ ±100 c kalır ve lehte kuralı ürün kestirimini seçer;
  (2) eşlikli kayıtta aday KAPALI (taban): eşlik mutlak referanstır, kayma affı bugünkü üründen fazla olmaz.
  Izgara: W ∈ {6, 12}. Bedeli (bilinen): ≥ 50 c kayan şarkıcıda ızgara ters dala geçer, lehte kuralı tabana düşürür
  (kazanç yok, zarar yok).
- Seçim, ölçütler ve §6 aynen; (d) şartları değişmedi. Gerçek eğitim yarısı bu aday için artık yansız değil (teşhis o
  kayıtlardan); karar dış yarıdan (insanlaştırılmış dış + gerçek dış, BİR kez). C1, C2, C3 için dış yarı harcanmaz.
- Y-49'dan farkı (ek): Y-49'un W 6 Alto hatası (dal değişimi) burada kural gereği oluşamaz (dal yok).
