# GitHub desteğine başvuru: geçmişten silinen dosyanın önbellekten de silinmesi (T16)

> **Durum (Ekrem kararı, 02.12.2026):** şimdilik gönderilmeyecek. Bir telif bildirimi gelirse bu metin olduğu gibi gönderilir.

Başvuru yeri: https://support.github.com/contact → "Remove sensitive data" ya da "Removing cached views". Gönderen depo sahibi olmalı (iwillcodesomething hesabı). Aşağıdaki İngilizce metni olduğu gibi yapıştır.

---

**Subject:** Request to remove cached views and pull request references to a removed file (iwillcodesomething/nota-uyumu)

Hello GitHub Support,

I am the owner of the public repository **iwillcodesomething/nota-uyumu**. An image file whose copyright status is undocumented was committed to the repository and later deleted. I have now removed it from the entire history with `git filter-repo` and force-pushed all branches and tags (2 December 2026).

The file (same content, blob `0d420261eec287a06fc0659379bc8f578486c1db`) existed at these paths:

- `app/src/androidTest/assets/fotograf.jpg`
- `core/src/test/resources/omr/fotograf.jpg`
- `core/src/jvmTest/resources/omr/fotograf.jpg`

Commits in the old history that added, moved or deleted it:

- `9e44b5de1dc78e1d6a257327b8f25684a8ba692e` (added)
- `66b4484fa17f6bffc5f860a87b7e7cc5c79049af`
- `7708b8b66e363de928909da6163a88c1a5a77077` (moved)
- `2a1ec16947f3b1dfc98616721bb7f187a7974c69` (deleted)

The read-only pull request references of all closed pull requests still contain the old history: **#1, #2, #3, #4, #5, #6, #7, #8, #9**. There are no open pull requests and no forks.

Could you please:

1. remove cached views of the commits above and of the file,
2. dereference or remove the old history referenced by pull requests #1–#9 (the pull request pages themselves can stay),
3. run garbage collection so that blob `0d420261eec287a06fc0659379bc8f578486c1db` is no longer reachable on GitHub.

Thank you.

---

## Türkçe özet

- Dosya, yeni geçmişte hiçbir dalda ve etikette yok (yerelde içerik özetiyle doğrulandı).
- Kapanmış 9 PR'ın GitHub'daki salt okunur referansları eski geçmişi tutuyor. Bunları biz değiştiremiyoruz; GitHub desteği siler.
- Çatal yok, açık PR yok.
