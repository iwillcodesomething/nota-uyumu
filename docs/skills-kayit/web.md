# Web oynatıcı: skill çalıştırma kayıtları (UYUM denetimi, 01.12.2026)

Ajan kullanım sınırına takılınca iş devralındı (son commit 934acd9), ana dala 0699a20 ile birleştirildi.
Doğrulama (birleştirme sonrası): `npm run build` geçti; Playwright Chromium (masaüstü, telefon) 47 geçti, 0 kaldı, 6 atlandı.
WebKit (iphone) yerelde kurulu değil, CI'da koşar. `scripts/uyum_kontrol.sh` metin ve erişilebilirlik ✓.

| Skill | Tarih | Commit | Bulgu | Düzeltilen | Açık kalan + gerekçe |
|---|---|---|---|---|---|
| humanizer + metin tek kaynak | 01.12.2026 | 9b8d356 | Arayüz metinleri ui.ts, kart.ts, paket.ts, ses.ts ve manifest içinde dağınıktı | Bütün metinler `web/src/metinler.ts`'te; `tests/metinler.spec.ts` TASARIM §3 kurallarını denetliyor | Çekirdekten gelen ortak iletiler core/'da (Android ile ortak) |
| audit-accessibility | 01.12.2026 | bd8c7d0 | axe denetimi CI testinde değildi; etiket, hedef boyutu ve odak sorunları | `tests/erisilebilirlik.spec.ts` (@axe-core/playwright, ciddi/kritik ihlalde kırmızı) | 0 |
| audit-ui-states | 01.12.2026 | e3a8ab8 | Mutsuz yollar (boş, hata, çevrimdışı) testsizdi | `tests/durumlar.spec.ts` ve ilgili metinler | 0 |
| enhance-pwa | 01.12.2026 | 934acd9 | Yeni sürüm etkinleşince kullanıcıya söylenmiyordu; manifest kurulabilirlik testi yoktu | Yeni sürüm bildirimi; `tests/pwa.spec.ts` | Ajan bu noktada durdu; frontend-design, audit-ux, audit-uiux-design-system, sounds-on-the-web, plan-antislop için yeni tur 14:50 UTC'den sonra (sınır) |
| webapp-testing | 01.12.2026 | 9b8d356–934acd9 | — | Yeni testler sayfa yüklenmesini bekleyip rol/etiketle seçiyor | 0 |
| frontend-design, audit-ux, audit-uiux-design-system, sounds-on-the-web, plan-antislop | — | — | Bu turda çalıştırılamadı (ajan sınırı) | — | Açık: önceki tur kanıtı docs/SKILLS.md tablosunda; yeni tur sırada |

Commit'ler:
```
934acd9 Web: PWA yeni sürüm bildirimi ve PWA testi (enhance-pwa; ajan sınıra takıldı, devralınarak commit edildi)
e3a8ab8 Web: mutsuz yol durumları (audit-ui-states)
bd8c7d0 Web: erişilebilirlik (audit-accessibility) ve axe-core Playwright testi
9b8d356 Web: arayüz metinleri tek modülde (src/metinler.ts), metin denetimi testi
```
