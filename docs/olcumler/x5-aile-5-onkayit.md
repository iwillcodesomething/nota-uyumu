# X5 aile 5 — perde sınıfı spektral, oktav ürünün kararından (bayrak `t`): ön-kayıt (04.12.2026, ölçümden önce)

Çerçeve: `docs/gorevler/X5-AILE-ORTAK.md`. Bu belge ilk ölçümden önce commit edilir; sonradan değişen her şey
"ön-kayıttan sapma" başlığıyla sonuna eklenir.

## Gerekçe

Aile 4 (Y-42, bayrak `s`) hızlı notada perdeyi notanın kararlı penceresinden tek hedefsiz spektral kestirimle aldı;
M1 (doğru hızlı notada |r| > 100 c) %6,0 → %22–32'ye çıktı, büyük kısmı oktav (SHS yukarı, ACF aşağı). Oktav dışı kalan
M1 taban %4,2, ACF G50 %3,5; M2 (eklenen hatada |r| < 60 c) %12,4 → en iyi %5,6. Y-42'nin açık bıraktığı soru: perde
SINIFI (oktav içi cent) spektral kestirimden, OKTAV ise ürünün bugün zaten verdiği karardan gelirse ne olur?

## Yöntem (t)

Hızlı notada (yazılı süresi < 250 ms ve akor grubunda tek; `X5Spektral.hizliMi`) yeni kod
`core/src/commonMain/kotlin/com/notauyumu/core/X5SinifOktav.kt`; ürün yolunda `SoyleSonrasiOlcum.oktavla(..., x5, ses,
sr, ez)` içinde, `if (x5.t)` dalında, OKTAV KARARINDAN SONRA uygulanır.

1. **Perde sınıfı:** aile 4'ün kestiricisi aynen (`X5Spektral.kestir`; SHS Hermes 10 harmonik ya da bütün parçanın tek
   normalize fark fonksiyonu ACF), notanın eser zamanındaki yazılı penceresinden başından G·süre dışlanarak; kalan
   < 30 ms ise nota değişmez. Kestirim m_s (MIDI, kesirli). Yazılı perde kullanılmaz.
2. **Oktav (başvuru R):** ürünün kare düzeyi akışı (HedefliOlcer, (a) açıksa SwiftF0 ızgarası) + `OktavKarari.duzelt`
   (ürünün bugünkü çağrısı: `SoyleSonrasiOlcum.oktavla`, varsayılan parametreler) çıktısında notanın yazılı penceresi
   [baş, son) içindeki güvenilir sesli karelerin perde ortancası. OktavKarari'nın hedefli adımı ürünün bugün kullandığı
   kadar; yeni bir hedef kullanımı eklenmez. Pencerede güvenilir sesli kare yoksa nota değişmez.
3. **Birleşim:** m = m_s + 12·round((R − m_s)/12) (m_s'nin R'ye en yakın oktav kopyası). Notanın penceresindeki güvenilir
   sesli her karenin perdesi m olur. Sessiz, güvenilmez, kapının kapattığı kareler ve yavaş notalar (≥ 250 ms) aynen
   (ölçülebilen nota kümesi değişmez; değerlendirilemeyen bu katmanda artamaz).
4. **İkinci varyant (oktav kaynağı = kör oktav):** R, `OktavKarari(korOktav = true, korEnAzKare = 0)` çıktısından alınır
   (A2 #65'te tutan ayar: her notada ortancanın bir oktav altı/üstü Basic Pitch'e sorulur; hedefsiz). Yalnız hızlı
   notaların R'si için kullanılır; öbür kareler ürünün oktav kararından (yavaş notalar ürünle aynı kalsın).

Serbest parametreler (yalnız dev çift yarıda): kestirici {SHS, ACF} × G {0,25; 0,50} × oktav kaynağı {ürün, kör} = 8
varyant. Ürün ayarı (`X5SinifOktav.VARSAYILAN`) teşhiste seçilen varyanttır; şimdilik SHS, G 0,25, ürün oktavı.

## YASAKLI farkı

- **Y-37 k** (komşu notaların ölçülen perdelerine göre ±1200/±1902 c katlama): t komşu bağlamı kullanmaz; katlama
  başvurusu notanın KENDİ ürün ölçümüdür (kendi penceresindeki karelerin oktav kararı sonrası ortancası). Ayrıca k ölçülen
  perdeyi katlıyordu (perde sınıfı yine SwiftF0'dan); t'de perde sınıfı ham sesin spektral kestiriminden gelir, SwiftF0
  karelerinden yalnız oktav alınır.
- **Y-42 (s)**: s perdeyi OKTAVIYLA birlikte tek spektral kestirimden aldı (oktav kararsız: SHS yukarı, ACF aşağı) ve
  oktav kararından ÖNCE uygulandı. t yalnız oktav içi cent'i spektral kestirimden alır; oktav ürünün kare akışı + oktav
  kararından (ya da kör oktavdan), oktav kararından SONRA.
- **Y-1 / Y-3 / Y-4:** kestirim ve katlama hedefsiz; hiçbir kare hedefe göre atılmaz. OktavKarari'nın hedefli adımı ürünün
  bugünkü davranışı (değişmez, yeni hedef kullanımı yok); kör varyant tamamen hedefsiz.
- **Y-38** (oylama) yok; **Y-39** (kare medyanı nota perdesi) değil: medyan yalnız oktavı seçer, perde sınıfı spektral
  kestirimden; **Y-12** (plato/vibrato) yok; **Y-13** (belirsizde gri) yok: kestirim yoksa nota eskisi gibi.
- **Y-40** (YIN–SwiftF0 çaprazı, gri): gri yok, kare atılmaz.

## Aşama 1 — teşhis (seçim değil; yalnız dev ÇİFT yarı)

Komut: yeni `X5TTeshisTest` (jvmTest; X5STeshisTest ile aynı zincir, parça ve yarı seçimi; ürün zinciri SoyleSonrasiOlcum
+ X2 kapısı + Basic Pitch oktav kararı). Ölçüm bayrakları a,f (karar) ve bayraksız (bilgi). Her nota: d = güvenilir sesli
karelerin ortancası − yazılı (cent), T = ortanca(d_j, j ∈ i±4, j ≠ i), r = d − T (aile 2/4 ile aynı).

- **M1:** doğru hızlı notalarda |r| > 100 c oranı; **M2:** eklenen hatalı hızlı notalarda |r| < 60 c oranı; her satırda
  ölçülemeyen hızlı nota oranı (d yok) ve n.
- Satırlar: taban (t kapalı = ürün), bilgi satırı "kör" (yalnız hızlı notada kör oktav, spektral yok), 8 t varyantı.

**Durma eşiği (Y-42'nin aynısı):** taban a,f ölçümüyle (Y-42'de M1 %6,0, M2 %12,4; bu koşuda yeniden hesaplanır ve
tutarlılığı yazılır). En iyi t varyantında (M1 + M2 en küçük) M1 ve M2'nin İKİSİ de tabanın en çok yarısına inmeli
ve ölçülemeyen hızlı nota oranı artmamalı. Tutmazsa dur: tek yarıya gidilmez; bayrak kapalı kalır; YASAKLI'ya Y-48.

## Aşama 2 — karar (yalnız eşik tutarsa; dev TEK yarı, BİR kez)

`X5TeshisTest` (`X5_YARI=tek`, `X5_ZINCIR=urun`) seçilen varyantla `a,f,t` ve taban `X5_YONTEM=` (gerekirse `a,f`).
X5 hedefleri (gevşetilmez): hızlı yakalama ≥ %95; hızlı değ. yok ≤ %10; < 150 ms haksız ≤ %5 (< 100 ms ayrıca,
gerilemez); genel haksız tabandan gerilemez; komşu 3 notada haksız genelden ≤ 1 puan. Değ. yok artışıyla gelen iyileşme
sayılmaz. Tek yarı hızlı test boyutundaysa (dakikalar) ajan koşar; ağırsa ana oturuma kuyruk komutu önerilir. Test
kümesine dokunulmaz; gerçek kayıt koşturulmaz.
