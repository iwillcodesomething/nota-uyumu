#!/usr/bin/env python3
"""Otomatik uyum kontrolleri (docs/UYUM-GOREVI.md §3). CI'da zorunlu; ihlalde çıkış kodu 1.

Kontroller: telif, gizlilik, maliyet, lisans, metin, erisilebilirlik, surec, iddia.
Kullanım: python3 scripts/uyum_kontrol.py [kontrol ...]   (boş: hepsi)
İzin listeleri: scripts/uyum/*.txt (her satır: desen  # gerekçe). Bir istisna eklemek gerekçe ister.
Ortam: UYUM_ESKI=<commit> (surec ve telif geçmiş taraması için karşılaştırma tabanı; CI'da push öncesi commit),
       UYUM_ZORLA_ITILDI=true (CI: main'e zorla itme olayı).
"""
import glob, fnmatch, json, os, re, subprocess, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
UYUM = os.path.join(KOK, "scripts", "uyum")
hatalar, uyarilar = [], []


def git(*a):
    return subprocess.run(["git", *a], capture_output=True, text=True, cwd=KOK).stdout


def dosyalar():
    return [f for f in git("ls-files").splitlines() if os.path.exists(os.path.join(KOK, f))]


def izin(ad):
    p = os.path.join(UYUM, ad)
    if not os.path.exists(p):
        return []
    out = []
    for s in open(p, encoding="utf-8"):
        s = s.split("#")[0].strip()
        if s:
            out.append(s)
    return out


def eslesir(yol, desenler):
    return any(fnmatch.fnmatch(yol, d) for d in desenler)


def oku(f):
    try:
        return open(os.path.join(KOK, f), encoding="utf-8").read()
    except (UnicodeDecodeError, IsADirectoryError, FileNotFoundError):
        return None


def hata(kontrol, mesaj):
    hatalar.append(f"[{kontrol}] {mesaj}")


def uyari(kontrol, mesaj):
    uyarilar.append(f"[{kontrol}] {mesaj}")


# ---------------------------------------------------------------- telif
MEDYA = re.compile(r"\.(pdf|mp3|wav|m4a|ogg|flac|aac|opus|musicxml|mxl|png|jpe?g|webp|gif|tiff?|bmp|nuk|notauyumu)$", re.I)


def telif():
    izinli = izin("telif-izinli.txt")
    for f in dosyalar():
        if f.startswith("testdata-ozel/"):
            hata("telif", f"testdata-ozel/ depoda olmamalı: {f}")
        elif MEDYA.search(f) and not eslesir(f, izinli):
            hata("telif", f"izin listesinde olmayan medya/nota dosyası: {f} (scripts/uyum/telif-izinli.txt)")
    # T16 (02.12.2026): geçmişten silinen telifli içerik geri gelmemeli (eski geçmişe dayalı dal birleştirilirse)
    yasakli = ["0d420261eec287a06fc0659379bc8f578486c1db"]  # fotograf.jpg (kaynağı belgesiz nota fotoğrafı)
    try:
        nesneler = subprocess.run(["git", "rev-list", "--objects", "HEAD"], cwd=KOK, capture_output=True, text=True, timeout=120).stdout
        for b in yasakli:
            if b in nesneler:
                hata("telif", f"geçmişten silinen telifli içerik yeniden geçmişte ({b[:12]}): eski geçmişe dayalı bir dal birleştirilmiş olabilir; dalı yeni geçmişe taşı (git rebase --onto)")
    except Exception as e:
        uyari("telif", f"geçmiş denetimi yapılamadı: {e}")
    # Geçmiş: tabandan bu yana eklenen ikili dosyalar
    taban = os.environ.get("UYUM_ESKI")
    if taban:
        for f in git("diff", "--diff-filter=A", "--name-only", f"{taban}..HEAD").splitlines():
            if MEDYA.search(f) and not eslesir(f, izinli):
                hata("telif", f"{taban} sonrasında eklenen izinsiz medya dosyası: {f}")
    if ".gitignore" in dosyalar() and "testdata-ozel" not in oku(".gitignore"):
        hata("telif", ".gitignore testdata-ozel/'i dışlamıyor")


# ---------------------------------------------------------------- gizlilik
GIZLI = [
    (re.compile(r"-----BEGIN [A-Z ]*PRIVATE KEY-----"), "özel anahtar"),
    (re.compile(r"\bAKIA[0-9A-Z]{16}\b"), "AWS anahtarı"),
    (re.compile(r"\bgh[pousr]_[A-Za-z0-9]{30,}\b"), "GitHub belirteci"),
    (re.compile(r"\bAIza[0-9A-Za-z_\-]{35}\b"), "Google API anahtarı"),
    (re.compile(r"\bsk-[A-Za-z0-9]{20,}\b"), "API anahtarı"),
    (re.compile(r"(?i)\b(store|key)Password\s*[=:]\s*\"[^\"$]{4,}\""), "keystore parolası"),
    (re.compile(r"(?i)\b(api[_-]?key|secret|token|password|parola)\s*[=:]\s*[\"'][A-Za-z0-9/+_\-]{16,}[\"']"), "gizli değer"),
]
AG = re.compile(r"HttpURLConnection|openConnection\(|OkHttp|Retrofit|ktor\.client|\bfetch\(|XMLHttpRequest|sendBeacon|WebSocket\(|navigator\.share")


def gizlilik():
    izinli_ag = izin("ag-izinli.txt")
    for f in dosyalar():
        if re.search(r"\.(jks|keystore|p12|pem|key)$", f) or os.path.basename(f) in ("google-services.json", "local.properties", ".env"):
            hata("gizlilik", f"gizli dosya depoda: {f}")
            continue
        if MEDYA.search(f) or f.endswith((".onnx", ".jar", ".woff2", ".ttf")):
            continue
        s = oku(f)
        if s is None:
            continue
        for desen, ad in GIZLI:
            if desen.search(s):
                hata("gizlilik", f"{ad} kalıbı: {f}")
        # Ses kaydını dışarı gönderebilecek ağ çağrısı (ürün kodu)
        if f.startswith(("app/src/main/", "web/src/", "core/src/commonMain/", "core/src/jsMain/", "core/src/jvmMain/")) and AG.search(s):
            for i, satir in enumerate(s.splitlines(), 1):
                if AG.search(satir) and not eslesir(f"{f}:{satir.strip()}", izinli_ag):
                    hata("gizlilik", f"izin listesinde olmayan ağ çağrısı: {f}:{i}: {satir.strip()[:100]} (scripts/uyum/ag-izinli.txt)")


# ---------------------------------------------------------------- maliyet
UCRETLI = re.compile(r"firebase|crashlytics|google-services|play-services-ads|analytics|sentry|bugsnag|datadog|newrelic|amplitude|mixpanel|onesignal|appcenter|revenuecat|openai|anthropic|azure|aws-sdk", re.I)


def bagimliliklar():
    out = set()
    for f in ("app/build.gradle.kts", "core/build.gradle.kts", "build.gradle.kts", "settings.gradle.kts"):
        s = oku(f) or ""
        for m in re.finditer(r"(?:implementation|api|testImplementation|androidTestImplementation|compileOnly|runtimeOnly)\(\s*(?:platform\()?\"([^\":]+:[^\":]+)", s):
            out.add(m.group(1))
        for m in re.finditer(r"id\(\"([^\"]+)\"\)", s):
            out.add("eklenti:" + m.group(1))
    try:
        p = json.load(open(os.path.join(KOK, "web/package.json")))
        for k in ("dependencies", "devDependencies"):
            out.update("npm:" + n for n in p.get(k, {}))
    except FileNotFoundError:
        pass
    return out


def maliyet():
    izinli = izin("bagimlilik-izinli.txt")
    for b in sorted(bagimliliklar()):
        if UCRETLI.search(b):
            hata("maliyet", f"ücretli/izleyen servis bağımlılığı: {b}")
        elif not eslesir(b, izinli):
            uyari("maliyet", f"izin listesinde olmayan bağımlılık (lisans ve ücret kontrol edilip scripts/uyum/bagimlilik-izinli.txt'e eklenmeli): {b}")


# ---------------------------------------------------------------- lisans
def lisans():
    notlar = oku("THIRD_PARTY_NOTICES.md") or ""
    for satir in izin("lisans-eslem.txt"):
        desen, _, ad = satir.partition("=>")
        desen, ad = desen.strip(), ad.strip()
        if any(fnmatch.fnmatch(b, desen) for b in bagimliliklar()) and ad.lower() not in notlar.lower():
            hata("lisans", f"{desen} kullanılıyor ama THIRD_PARTY_NOTICES.md'de '{ad}' yok")
    # GOREV-7 B1: bildirim otomatik üretilir; üretici --kontrol kipinde farkı (yeni bağımlılık, değişen lisans) yakalar
    r = subprocess.run([sys.executable, os.path.join(KOK, "scripts", "lisans_uret.py"), "--kontrol"], capture_output=True, text=True, cwd=KOK)
    if r.returncode != 0:
        hata("lisans", "THIRD_PARTY_NOTICES.md ve Lisanslar ekranı verisi güncel değil (python3 scripts/lisans_uret.py [--gradle]): "
             + " | ".join(r.stdout.strip().splitlines()[-6:]))
    r = subprocess.run([sys.executable, os.path.join(KOK, "scripts", "test_lisans_uret.py")], capture_output=True, text=True, cwd=KOK)
    if r.returncode != 0:
        hata("lisans", "lisans üretici testi başarısız (scripts/test_lisans_uret.py): " + (r.stderr.strip().splitlines() or ["?"])[-1])
    # APK'ya giren doğrudan Gradle bağımlılıkları Gradle listesinde mi (liste --gradle ile yenilenir; CI build işi tam ağacı denetler)
    listede = {":".join(x.split("\t")[0].split(":")[:2]) for x in (oku("scripts/lisans/android-bagimliliklar.txt") or "").splitlines() if x and not x.startswith("#")}
    for m in re.finditer(r"^\s*implementation\(\s*\"([^\":]+:[^\":]+)", oku("app/build.gradle.kts") or "", re.M):
        if m.group(1) not in listede:
            hata("lisans", f"{m.group(1)} APK'ya giriyor ama lisans bildiriminde yok (python3 scripts/lisans_uret.py --gradle)")
    if not os.path.exists(os.path.join(KOK, "LICENSE")) or "AFFERO" not in (oku("LICENSE") or "").upper():
        hata("lisans", "LICENSE AGPL-3.0 değil ya da yok")
    kaynak = "github.com/iwillcodesomething/nota-uyumu"
    web = "".join(oku(f) or "" for f in dosyalar() if f.startswith("web/src/") and f.endswith(".ts"))
    if kaynak not in web:
        hata("lisans", "web oynatıcıda AGPL kaynak kodu bağlantısı yok")
    app = "".join(oku(f) or "" for f in dosyalar() if f.startswith("app/src/main/") and f.endswith((".kt", ".xml")))
    if kaynak not in app or "AGPL" not in app:
        hata("lisans", "Android uygulamasında AGPL ve kaynak kodu bağlantısı yok")


# ---------------------------------------------------------------- metin
# TASARIM.md §3 ve humanizer kalıpları. Yalnız arayüz metni kaynakları taranır.
YASAK = [
    (re.compile(r"!(?=\s|\"|'|`|<|$)"), "ünlem"),
    (re.compile(r" · "), "' · ' simge dizisi (virgül kullan)"),
    (re.compile(r"♩"), "'♩' simgesi (vuruş/dk yaz)"),
    (re.compile(r"başarıyla", re.I), "'başarıyla'"),
    (re.compile(r"\b(Harika|Mükemmel|Süper|Muhteşem|Tebrikler)\b"), "abartı/tezahürat"),
    (re.compile(r"\b(Çok iyi|Gelişiyor|Zayıf|Başarısız oldun)\b"), "karne dili"),
    (re.compile(r"\b(çalışalım|başlayalım|yapalım|bakalım|edelim|görelim)\b", re.I), "biz-dili"),
    (re.compile(r"\b[A-ZÇĞİÖŞÜ]{4,}(?:\s+[A-ZÇĞİÖŞÜ]{2,})+\b"), "büyük harfli etiket"),
]
TR_HARF = re.compile(r"[çğıöşüÇĞİÖŞÜ]|\b(ve|bir|ile|için|söyle|parti|nota|eser)\b")


def arayuz_metinleri():
    """(dosya, satır no, metin) — Android strings.xml ve web metin modülü."""
    out = []
    for f in dosyalar():
        if re.match(r"app/src/main/res/values[^/]*/strings[^/]*\.xml$", f):
            for i, s in enumerate((oku(f) or "").splitlines(), 1):
                m = re.search(r"<string[^>]*>(.*)</string>", s)
                if m:
                    out.append((f, i, m.group(1).replace("\\'", "'")))
        elif f == "web/src/metinler.ts":
            for i, s in enumerate((oku(f) or "").splitlines(), 1):
                if s.strip().startswith(("//", "*", "/*")):
                    continue
                for m in re.finditer(r"(['`\"])((?:\\.|(?!\1).)*)\1", s):
                    out.append((f, i, m.group(2)))
    return out


def metin():
    izinli = izin("metin-izinli.txt")
    for f, i, s in arayuz_metinleri():
        for desen, ad in YASAK:
            if desen.search(s) and not eslesir(f"{f}:{s}", izinli):
                hata("metin", f"{ad}: {f}:{i}: {s[:90]}")
    # Tek kaynak: Kotlin/TS kodunda arayüze giden sabit Türkçe metin kalmamalı
    for f in dosyalar():
        tek = f.startswith("app/src/main/java/") and f.endswith(".kt")
        web = f.startswith("web/src/") and f.endswith(".ts") and f != "web/src/metinler.ts"
        if not (tek or web):
            continue
        for i, s in enumerate((oku(f) or "").splitlines(), 1):
            t = s.strip()
            if t.startswith(("//", "*", "/*", "import", "Log.")):
                continue
            for m in re.finditer(r"\"((?:\\.|[^\"\\])*)\"" if tek else r"(['`])((?:\\.|(?!\1).)*)\1", s):
                v = m.group(1) if tek else m.group(2)
                if len(v) >= 3 and " " in v and TR_HARF.search(v) and not eslesir(f"{f}:{v}", izinli):
                    hata("metin", f"tek kaynak dışında arayüz metni: {f}:{i}: {v[:70]}")


# ---------------------------------------------------------------- erişilebilirlik
def erisilebilirlik():
    lint = (oku("app/build.gradle.kts") or "") + (oku("app/lint.xml") or "")
    if not re.search(r"\blint\s*\{", lint) and not oku("app/lint.xml"):
        hata("erisilebilirlik", "Android lint yapılandırması yok (app/build.gradle.kts lint { } ya da app/lint.xml)")
    testler = "".join(oku(f) or "" for f in dosyalar() if f.startswith("web/tests/"))
    if "axe" not in testler:
        hata("erisilebilirlik", "web testlerinde axe denetimi yok")
    ci = "".join(oku(f) or "" for f in dosyalar() if f.startswith(".github/workflows/"))
    if "lintDebug" not in ci:
        hata("erisilebilirlik", "CI Android lint çalıştırmıyor")
    # Compose: tıklanabilir simgelerde açıklama
    for f in dosyalar():
        if f.startswith("app/src/main/java/") and f.endswith(".kt"):
            for i, s in enumerate((oku(f) or "").splitlines(), 1):
                if re.search(r"Icon\([^)]*contentDescription\s*=\s*null", s) and "IconButton" in s:
                    hata("erisilebilirlik", f"düğme simgesinde açıklama yok: {f}:{i}")


# ---------------------------------------------------------------- süreç
def surec():
    if not os.path.exists(os.path.join(KOK, ".githooks", "pre-push")):
        hata("surec", ".githooks/pre-push (gönderim öncesi derleme denetimi, UYUM #42) yok")
    if os.environ.get("UYUM_ZORLA_ITILDI") == "true":
        hata("surec", "main dalına zorla itme (force-push) yapıldı")
    # DoD tablosu son.json ile tutarlı mı
    progress = oku("PROGRESS.md") or ""
    if "<!-- DOD-BAS -->" in progress and os.path.exists(os.path.join(KOK, "docs/olcumler/son.json")):
        r = subprocess.run([sys.executable, os.path.join(KOK, "scripts/durum_tablosu.py"), "--yazdir"], capture_output=True, text=True, cwd=KOK)
        beklenen = r.stdout.strip()
        a = progress.index("<!-- DOD-BAS -->") + len("<!-- DOD-BAS -->")
        b = progress.index("<!-- DOD-SON -->")
        if r.returncode != 0 or progress[a:b].strip() != beklenen:
            hata("surec", "PROGRESS.md DoD tablosu docs/olcumler/son.json ile tutarsız (python3 scripts/durum_tablosu.py çalıştır)")
    else:
        hata("surec", "PROGRESS.md'de otomatik DoD tablosu işaretleri ya da docs/olcumler/son.json yok")
    # Görev 6 §0.1: başta etkin görevin tablosu, eski görevler Tamamlandı'da özet
    r = subprocess.run([sys.executable, os.path.join(KOK, "scripts/test_durum_tablosu.py")], capture_output=True, text=True, cwd=KOK)
    if r.returncode != 0:
        hata("surec", "durum tablosu testi başarısız (scripts/test_durum_tablosu.py): " + (r.stderr.strip().splitlines() or ["?"])[-1])
    # GOREV-7 B2: gönderim öncesi kanca çekirdek testlerini (JVM ve JS) çalıştırır; yerelde kanca etkin mi
    kanca = oku(".githooks/pre-push") or ""
    for t in (":core:jvmTest", ":core:jsTest"):
        if t not in kanca:
            hata("surec", f".githooks/pre-push {t} çalıştırmıyor (push öncesi çekirdek testleri, GOREV-7 B2)")
    if not os.environ.get("CI") and git("config", "core.hooksPath").strip().rstrip("/").split("/")[-1:] != [".githooks"]:
        uyari("surec", "gönderim öncesi kanca etkin değil: git config core.hooksPath .githooks (skills_kur.sh her oturumda ayarlar)")
    # Küçük ve tek konulu commit (UYUM #41, GOREV-7 B2): çok dosyalı ya da çok alana dağılan commit uyarı (birleştirmeler hariç)
    taban = os.environ.get("UYUM_ESKI")
    if taban:
        for h in git("log", "--no-merges", "--format=%H", f"{taban}..HEAD").split():
            if neden := cok_konulu(git("show", "--name-only", "--format=", h).splitlines()):
                uyari("surec", f"commit {h[:7]} {neden} (bir commit bir konu)")
    # Ölçüt değiştiren commit mesajında önce → sonra (son.json farkından; UYUM #50, GOREV-7 B2)
    if taban:
        notlar = json.loads(oku("docs/olcumler/commit-notlari.json") or "{}")
        for c in git("log", "--no-merges", "--format=%H", f"{taban}..HEAD", "--", "docs/olcumler/son.json").split():
            # Gönderilmiş bir commit'in mesajı düzeltilemez (geçmiş yeniden yazılmaz); önce → sonra notu ayrı dosyada
            mesaj = git("log", "-1", "--format=%B", c) + "\n" + next((v for k, v in notlar.items() if c.startswith(k)), "")
            degisen = olcut_farki(git("show", f"{c}^:docs/olcumler/son.json"), git("show", f"{c}:docs/olcumler/son.json"))
            if sorun := once_sonra_eksik(mesaj, degisen):
                hata("surec", f"son.json'u değiştiren commit {c[:7]}: {sorun} (mesaja ya da docs/olcumler/commit-notlari.json'a yaz)")
    # GOREV-7 B4: UYUM.md'de "kısmi" ya da "✗" madde kalmaz; özet tablo satırlarla tutarlı
    r = subprocess.run([sys.executable, os.path.join(KOK, "scripts", "uyum_tablo.py"), "kontrol"], capture_output=True, text=True, cwd=KOK)
    if r.returncode != 0:
        for s in r.stdout.strip().splitlines()[:10]:
            hata("surec", "docs/UYUM.md: " + s)
    r = subprocess.run([sys.executable, os.path.join(KOK, "scripts", "test_uyum_surec.py")], capture_output=True, text=True, cwd=KOK)
    if r.returncode != 0:
        hata("surec", "süreç kontrolü testi başarısız (scripts/test_uyum_surec.py): " + (r.stderr.strip().splitlines() or ["?"])[-1])
    # GOREV-7 EK1 §4.3: etkin bir görevin ele aldığı madde "kalıcı sınır" olamaz ("planlandı (G7 §x)" olur)
    for s in kalici_sinir_cakismalari(oku("docs/UYUM.md") or "", etkin_gorev_belgeleri()):
        hata("surec", "docs/UYUM.md: " + s)
    r = subprocess.run([sys.executable, os.path.join(KOK, "scripts", "test_uyum_siniflandirma.py")], capture_output=True, text=True, cwd=KOK)
    if r.returncode != 0:
        hata("surec", "sınıflandırma testi başarısız (scripts/test_uyum_siniflandirma.py): " + (r.stderr.strip().splitlines() or ["?"])[-1])
    # GOREV-7 EK1 §5: ölçüm kuyruğu, önbellek ve belirlenimcilik yardımcılarının birim testleri
    for t in ("test_olcum_kuyrugu.py", "test_onbellek.py", "test_belirlenimcilik.py"):
        if os.path.exists(os.path.join(KOK, "scripts", t)):
            r = subprocess.run([sys.executable, os.path.join(KOK, "scripts", t)], capture_output=True, text=True, cwd=KOK)
            if r.returncode != 0:
                hata("surec", f"{t} başarısız: " + (r.stderr.strip().splitlines() or ["?"])[-1])


# ---------------------------------------------------------------- kalıcı sınır denetimi (GOREV-7 EK1 §4.3)
def etkin_gorev_belgeleri():
    """scripts/uyum/etkin-gorev.txt'teki belgeler: {yol: metin}. Görev kapanınca liste güncellenir."""
    return {f: oku(f) or "" for f in izin("etkin-gorev.txt")}


# Konu eşlemesinde sayılmayan genel sözcükler (5 harflik kök)
GENEL = {"olmal", "yapıl", "ölçül", "edili", "kayıt", "kayıd", "gerçe", "değer", "varsa", "yoksa", "olara", "üzeri",
         "nasıl", "bütün", "sonra", "önce", "ayrı", "kural", "uygul", "kulla", "göster", "yalnı", "hedef"}


def _kucuk(s):
    return s.replace("İ", "i").replace("I", "ı").lower()


def _kokler(metin):
    return {w[:5] for w in re.findall(r"[a-zçğıöşü]{5,}", _kucuk(metin))} - GENEL


def kalici_sinir_cakismalari(uyum, etkin):
    """"kalıcı sınır" satırları için çakışmalar: (a) etkin belge satırı numarayla anıyor (#N; "PR #N" değil),
    (b) satırın kendi kanıtı etkin göreve atıf yapıyor (ör. "GOREV-7 A4 deniyor"), (c) kural metninin en az iki
    ayırt edici sözcüğü etkin belgenin aynı maddesinde (başlık, liste ya da tablo satırı) geçiyor."""
    import importlib.util
    spec = importlib.util.spec_from_file_location("uyum_tablo", os.path.join(KOK, "scripts", "uyum_tablo.py"))
    ut = importlib.util.module_from_spec(spec); spec.loader.exec_module(ut)
    numaralar = {}
    gorevler = set()
    for yol, metin in etkin.items():
        m = re.search(r"GOREV-(\d+)", yol)
        if m:
            gorevler.add(m.group(1))
        for n in re.findall(r"(?<!PR )(?<!PR)#(\d+[a-z]?)\b", metin):
            numaralar.setdefault(n, yol)
    atif = re.compile(r"(?:GOREV-|Görev |G)(" + "|".join(sorted(gorevler) or ["-"]) + r")(?:-?EK\d+)?\s*(?:(?!B4\b)[A-F]\d|§\s*\d)")  # B4: sınıflandırmanın kendisi, plan değil
    out = []
    for _, _, h in ut.satirlar(uyum):
        if h[4] != "kalıcı sınır":
            continue
        no = h[0]
        if no in numaralar:
            out.append(f"#{no} kalıcı sınır ama {numaralar[no]} bu maddeyi #{no} diye anıyor: planlandı (G… §…) yap")
            continue
        if m := atif.search(h[5]):
            out.append(f"#{no} kalıcı sınır ama kanıt etkin göreve atıf yapıyor ('{m.group(0)}'): planlandı yap")
            continue
        kok = _kokler(h[1])
        for yol, metin in etkin.items():
            for satir in metin.split("\n"):
                if not re.match(r"\s*(#|[-*]|\d+\.|\|)", satir):
                    continue
                ortak = {k for k in kok if re.search(r"\b" + re.escape(k), _kucuk(satir))}
                if len(ortak) >= 2:
                    out.append(f"#{no} kalıcı sınır ama konusu {yol} içindeki bir maddeye giriyor ({', '.join(sorted(ortak))}: {satir.strip()[:60]})")
                    break
            else:
                continue
            break
    return out


# Commit'in alanı: dosyanın ilk klasörü; birlikte üretilen dosyalar (ölçüm, durum tablosu, ekran görüntüsü, lisans çıktısı) sayılmaz
ESLIK = ("PROGRESS.md", "docs/olcumler/", "docs/ekranlar/", "THIRD_PARTY_NOTICES.md", "app/src/main/assets/lisans/", "scripts/lisans/", "docs/UYUM.md")


def cok_konulu(dosyalar):
    """Tek konu sezgisi: 40'tan fazla dosya ya da 12'den fazla dosyanın 4 ya da daha çok alana dağılması. Sorun yoksa None."""
    dosyalar = [d for d in dosyalar if d.strip()]
    asil = [d for d in dosyalar if not d.startswith(ESLIK)]
    alanlar = {d.split("/")[0] if "/" in d else "kök" for d in asil}
    if len(dosyalar) > 40:
        return f"{len(dosyalar)} dosya"
    if len(asil) > 12 and len(alanlar) >= 4:
        return f"{len(asil)} dosya, {len(alanlar)} ayrı alan ({', '.join(sorted(alanlar))})"
    return None


def olcut_farki(eski, yeni):
    """İki son.json metni arasında değeri değişen ölçütler: {ad: (önce, sonra)}. Okunamazsa boş."""
    def degerler(t):
        try:
            return {k: v.get("deger") if isinstance(v, dict) else v for k, v in json.loads(t).get("olcutler", {}).items()}
        except (ValueError, AttributeError):
            return {}
    a, b = degerler(eski), degerler(yeni)
    return {k: (a.get(k), b.get(k)) for k in sorted(set(a) | set(b)) if a.get(k) != b.get(k)}


# Sayılı önce → sonra: "98,4 → 98,8", "%7,8 → %4,9", "— → %98,3", "5 -> 0"
ONCE_SONRA = re.compile(r"(\d|—)[^\n→]{0,12}(→|->)\s*\S{0,4}\d")


def once_sonra_eksik(mesaj, degisen):
    """Değer değiştiyse mesajda sayılı "önce → sonra" olmalı; değişmediyse en az "→" (ör. "önce → sonra aynı"). Sorun yoksa None."""
    if degisen:
        if not ONCE_SONRA.search(mesaj):
            ornek = ", ".join(f"{k} {a} → {b}" for k, (a, b) in list(degisen.items())[:3])
            return f"değişen ölçütler için sayılı önce → sonra yok (ör. {ornek})"
    elif "→" not in mesaj and "->" not in mesaj:
        return "önce → sonra satırı yok (değer değişmediyse \"önce → sonra aynı\" yaz)"
    return None


# ---------------------------------------------------------------- iddia
SAYI = re.compile(r"(?<![\w.,/-])(\d+(?:[.,]\d+)?)\s*(puan|ms|%)|%\s*(\d+(?:[.,]\d+)?)")


def iddia():
    # Kaynaklar: son ölçüm, başlangıç (DoD tablosunun başlangıç sütunu), PDF okuma ölçüm geçmişi
    kaynaklar = []
    for k in ("docs/olcumler/son.json", "docs/olcumler/baslangic.json", "docs/olcumler/g3-baslangic.json", "docs/olcumler/karar3-akort.json", "docs/olcumler/hakem-ozet.json", "docs/olcumler/arka-plan.json", "docs/olcumler/orijinal-tempo.json", "docs/olcumler/onlemler.json", "docs/olcumler/g4-puanlama.json", "docs/olcumler/guven.json", "docs/gercek-test-gecmisi.json",
              # Görev 5: her T maddesinin ölçüm dosyası (docs/olcumler/g5-*.json)
              *sorted(os.path.relpath(f, KOK) for f in glob.glob(os.path.join(KOK, "docs/olcumler/g5-*.json"))),
              # Görev 6: alt ajan ölçüm dosyaları (docs/olcumler/g6-*.json)
              *sorted(os.path.relpath(f, KOK) for f in glob.glob(os.path.join(KOK, "docs/olcumler/g6-*.json"))),
              # Görev 7: başlangıç ve alt ajan ölçüm dosyaları (docs/olcumler/g7-*.json)
              *sorted(os.path.relpath(f, KOK) for f in glob.glob(os.path.join(KOK, "docs/olcumler/g7-*.json")))):
        try:
            kaynaklar.append(json.load(open(os.path.join(KOK, k), encoding="utf-8")))
        except FileNotFoundError:
            if k.endswith("son.json"):
                hata("iddia", "docs/olcumler/son.json yok")
                return
    son = kaynaklar
    degerler = set()

    def topla(x):
        if isinstance(x, (int, float)) and not isinstance(x, bool):
            for v in (x, x * 100):
                degerler.update({round(v, 1), round(v), round(v, 2)})
        elif isinstance(x, dict):
            for v in x.values():
                topla(v)
        elif isinstance(x, list):
            for v in x:
                topla(v)
        elif isinstance(x, str):
            for m in re.finditer(r"\d+(?:\.\d+)?", x):
                topla(float(m.group()))
    topla(son)
    for f in izin("iddia-dosyalari.txt"):
        s = oku(f)
        if s is None:
            continue
        for i, satir in enumerate(s.splitlines(), 1):
            if "<!-- olcum-disi" in satir or satir.lstrip().startswith(("|---", "<!--")):
                continue
            for m in SAYI.finditer(satir):
                v = float((m.group(1) or m.group(3)).replace(",", "."))
                if v not in degerler and round(v, 1) not in degerler and round(v) not in degerler:
                    hata("iddia", f"son.json'a bağlanmayan sayı {m.group(0)!r}: {f}:{i} (ölçüm değeri değilse satıra <!-- olcum-disi: neden --> ekle)")


# ---------------------------------------------------------------- apk (K-035)
def apk():
    """APK boyutu bütçesi: sürümler arasında +10 MB'tan büyük artış gerekçe ister (docs/olcumler/apk-boyut.json)."""
    if not os.path.exists(os.path.join(KOK, "docs/olcumler/apk-boyut.json")):
        hata("apk", "docs/olcumler/apk-boyut.json yok (APK boyutu kaydı, K-035)")
        return
    sys.path.insert(0, os.path.join(KOK, "scripts"))
    import apk_boyut
    for h in apk_boyut.ihlaller(apk_boyut.kayitlar()):
        hata("apk", h)
    r = subprocess.run([sys.executable, os.path.join(KOK, "scripts/test_apk_boyut.py")], capture_output=True, text=True)
    if r.returncode != 0:
        hata("apk", "APK boyutu kuralı testi başarısız (scripts/test_apk_boyut.py): " + (r.stderr.strip().splitlines() or ["?"])[-1])


KONTROLLER = {"telif": telif, "gizlilik": gizlilik, "maliyet": maliyet, "lisans": lisans, "metin": metin,
              "erisilebilirlik": erisilebilirlik, "surec": surec, "iddia": iddia, "apk": apk}


def main():
    secilen = sys.argv[1:] or list(KONTROLLER)
    for k in secilen:
        KONTROLLER[k]()
    for u in uyarilar:
        print("UYARI " + u)
    for h in hatalar:
        print("HATA  " + h)
    ozet = {k: sum(1 for h in hatalar if h.startswith(f"[{k}]")) for k in secilen}
    print("Uyum kontrolü: " + ", ".join(f"{k} {'✓' if n == 0 else f'✗ {n}'}" for k, n in ozet.items()))
    sys.exit(1 if hatalar else 0)


if __name__ == "__main__":
    main()
