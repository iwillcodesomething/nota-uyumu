#!/usr/bin/env python3
"""Ölçüm kuyruğu (GOREV-7 EK1 §5). Ağır işler (tam ölçüm, faktöriyel deney, test kümesi, emülatör, performans)
tek kuyrukta, eklenme sırasıyla ve birer birer çalışır. Alt ajanlar ağır işi kendileri başlatmaz, kuyruğa ekler.

Kullanım:
  python3 scripts/olcum_kuyrugu.py ekle --ad "tam ölçüm" --komut "scripts/tam_olcum.sh --etiket x" --dizin . [--tur tam_olcum] [--butce-dk 30]
  python3 scripts/olcum_kuyrugu.py durum [--json] [--progress]     (--progress: PROGRESS.md'deki bloğu da yazar)
  python3 scripts/olcum_kuyrugu.py calistir [--bekleme-yok] [--yuk-esigi 1.0] [--bosluk-bekle-dk 30]
  python3 scripts/olcum_kuyrugu.py rapor                           (süreler ve bütçe aşımları)
  python3 scripts/olcum_kuyrugu.py iptal <no>

Türler ve süre bütçeleri (dk): faktoriyel 40, tam_olcum 30, test_kumesi 30; emulator, performans, diger bütçesiz.
Çalıştırıcı tek: dosya kilidi (calistirici.kilit) ikinci çalıştırıcıyı reddeder (çıkış kodu 3). İş, OLCUM_KUYRUGU_IS=1
ve OLCUM_KUYRUGU_NO=<no> ortamıyla çalışır; çıktısı gunluk/<no>.log'a yazılır. "== Ad" ile başlayan çıktı satırları
aşama sınırıdır, her aşamanın süresi kaydedilir (bütçe aşılınca zamanın nereye gittiği görünür).

Performans işleri yalnız makine boşken başlar: 1 dakikalık yük ortalaması eşiğin altına inene kadar beklenir (en çok
--bosluk-bekle-dk). İş sürerken başka süreçlerin kullandığı işlemci (/proc/stat toplamı − işin süreç ağacı) örneklenir.
Başlarken makine boş değilse ya da iş sürerken başka süreçler ortalama 0,5 çekirdekten fazla kullandıysa sonuç
"geçersiz" işaretlenir: o koşunun süre ve bellek değerleri kullanılmaz. Tepe bellek işin süreç ağacının en büyük
RSS'idir (Gradle işlerinde --no-daemon kullan; daemon'un belleği ağaca girmez).

PROGRESS.md: çalıştırıcı ana çalışma kopyasının PROGRESS.md'sindeki KUYRUK-BAS/KUYRUK-SON bloğunu yeniler (hangi
çalışma ağacından açılırsa açılsın; OLCUM_PROGRESS ile başka dosya). Blok madde listesidir, tablo değil.

Kuyruk dizini: OLCUM_KUYRUK_DIZIN, yoksa testdata-ozel/kuyruk (çalışma ağaçlarında testdata-ozel ana kopyaya bağ
olduğundan bütün ajanlar aynı kuyruğu görür), o da yoksa ~/.cache/nota-uyumu/kuyruk.
"""
import argparse, contextlib, fcntl, json, os, re, signal, subprocess, sys, threading, time

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TURLER = ["tam_olcum", "faktoriyel", "test_kumesi", "emulator", "performans", "diger"]
BUTCE_DK = {"faktoriyel": 40, "tam_olcum": 30, "test_kumesi": 30}
DIGER_ESIK = 0.5  # performans işi sürerken başka süreçlere izin verilen ortalama çekirdek
BAS, SON = "<!-- KUYRUK-BAS -->", "<!-- KUYRUK-SON -->"


def varsayilan_dizin():
    if os.environ.get("OLCUM_KUYRUK_DIZIN"):
        return os.environ["OLCUM_KUYRUK_DIZIN"]
    ozel = os.path.join(KOK, "testdata-ozel")
    if os.path.isdir(ozel):
        return os.path.join(os.path.realpath(ozel), "kuyruk")
    return os.path.expanduser("~/.cache/nota-uyumu/kuyruk")


def yuk_ortalamasi():
    return os.getloadavg()[0]


def _jiffy_mesgul():
    with open("/proc/stat") as f:
        v = [int(x) for x in f.readline().split()[1:]]
    return sum(v) - v[3] - (v[4] if len(v) > 4 else 0)  # boşta ve G/Ç beklemesi hariç


def _agac_jiffy(kok_pid):
    """kok_pid ve bütün torunlarının utime+stime toplamı (yaşayanlar)."""
    cocuklar, cpu = {}, {}
    for p in os.listdir("/proc"):
        if not p.isdigit():
            continue
        try:
            with open(f"/proc/{p}/stat") as f:
                s = f.read()
        except OSError:
            continue
        a = s[s.rindex(")") + 2:].split()
        cocuklar.setdefault(int(a[1]), []).append(int(p))
        cpu[int(p)] = int(a[11]) + int(a[12])
    top, yigin = 0, [kok_pid]
    while yigin:
        p = yigin.pop()
        top += cpu.get(p, 0)
        yigin.extend(cocuklar.get(p, []))
    return top


def diger_cpu_olc(pid, sn):
    """sn saniye boyunca işin süreç ağacı dışındaki süreçlerin kullandığı ortalama çekirdek sayısı."""
    hz = os.sysconf("SC_CLK_TCK")
    t0, m0, a0 = time.monotonic(), _jiffy_mesgul(), _agac_jiffy(pid)
    time.sleep(sn)
    t1, m1, a1 = time.monotonic(), _jiffy_mesgul(), _agac_jiffy(pid)
    # Biten torunların süresi a1'den düşer; negatif farkı 0 say (tahmin muhafazakâr: başkasına yazılır)
    return max(0.0, ((m1 - m0) - max(0, a1 - a0)) / hz / max(t1 - t0, 1e-6))


def performans_gecerli(yuk_once, yuk_esik, diger_cekirdek, diger_esik=DIGER_ESIK):
    """(geçerli mi, neden)."""
    if yuk_once >= yuk_esik:
        return False, f"başlarken makine boş değildi (yük {yuk_once:.2f} ≥ {yuk_esik:g})"
    if diger_cekirdek > diger_esik:
        return False, f"iş sürerken başka süreçler ortalama {diger_cekirdek:.2f} çekirdek kullandı (> {diger_esik:g})"
    return True, ""


class Kuyruk:
    def __init__(self, dizin=None, yuk=yuk_ortalamasi, diger_cpu=diger_cpu_olc):
        self.dizin = dizin or varsayilan_dizin()
        os.makedirs(os.path.join(self.dizin, "gunluk"), exist_ok=True)
        self.yol = os.path.join(self.dizin, "kuyruk.json")
        self.yuk, self.diger_cpu = yuk, diger_cpu

    @contextlib.contextmanager
    def durum_kilidi(self):
        with open(os.path.join(self.dizin, "kuyruk.kilit"), "a") as k:
            fcntl.flock(k, fcntl.LOCK_EX)
            try:
                d = {"son_no": 0, "isler": []}
                if os.path.exists(self.yol):
                    with open(self.yol, encoding="utf-8") as f:
                        d = json.load(f)
                yield d
                gecici = self.yol + ".yeni"
                with open(gecici, "w", encoding="utf-8") as f:
                    json.dump(d, f, ensure_ascii=False, indent=1)
                os.replace(gecici, self.yol)
            finally:
                fcntl.flock(k, fcntl.LOCK_UN)

    def isler(self):
        with self.durum_kilidi() as d:
            return [dict(i) for i in d["isler"]]

    def ekle(self, ad, komut, dizin, tur="diger", butce_dk=None):
        if tur not in TURLER:
            raise ValueError(f"tür şunlardan biri olmalı: {', '.join(TURLER)}")
        if not os.path.isdir(dizin):
            raise ValueError(f"dizin yok: {dizin}")
        with self.durum_kilidi() as d:
            d["son_no"] += 1
            d["isler"].append({
                "no": d["son_no"], "ad": ad, "komut": komut, "dizin": os.path.abspath(dizin), "tur": tur,
                "butce_dk": butce_dk if butce_dk is not None else BUTCE_DK.get(tur),
                "ekleyen": os.path.basename(os.getcwd()), "eklenme": time.time(), "durum": "bekliyor",
                "baslama": None, "bitis": None, "sure_sn": None, "cikis_kodu": None, "asamalar": [],
                "gunluk": os.path.join(self.dizin, "gunluk", f"{d['son_no']}.log"), "butce_asildi": False,
                "tepe_bellek_mb": None, "performans_gecerli": None, "not": "",
            })
            return d["son_no"]

    def iptal(self, no):
        with self.durum_kilidi() as d:
            for i in d["isler"]:
                if i["no"] == no and i["durum"] == "bekliyor":
                    i["durum"] = "iptal"
                    return True
        return False

    def calistir(self, bekleme=True, yuk_esigi=1.0, bosluk_bekle_sn=1800, progress=None, yaz=print):
        """Bekleyen işleri sırayla çalıştırır. Başka çalıştırıcı varsa 3 döner."""
        kilit = open(os.path.join(self.dizin, "calistirici.kilit"), "a")
        try:
            fcntl.flock(kilit, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            yaz("Kuyrukta başka bir çalıştırıcı var; işler onun sırasıyla çalışacak.")
            return 3
        try:
            with self.durum_kilidi() as d:  # kilidi biz tuttuğumuza göre "çalışıyor" görünen iş, ölmüş bir çalıştırıcının
                for i in d["isler"]:
                    if i["durum"] == "calisiyor":
                        i.update(durum="basarisiz", bitis=time.time())
                        i["not"] = f"çalıştırıcı durdu (pid {i.get('calistirici_pid')}), iş yarım kaldı; yeniden eklenmeli"
            while True:
                with self.durum_kilidi() as d:
                    sira = next((i for i in d["isler"] if i["durum"] == "bekliyor"), None)
                    if sira:
                        sira.update(durum="calisiyor", calistirici_pid=os.getpid(), baslama=time.time())
                if not sira:
                    if not bekleme:
                        return 0
                    time.sleep(5)
                    continue
                self._progress(progress)
                yaz(f"#{sira['no']} {sira['ad']} başlıyor ({sira['tur']})")
                sonuc = self._kos(sira, yuk_esigi, bosluk_bekle_sn)
                with self.durum_kilidi() as d:
                    for i in d["isler"]:
                        if i["no"] == sira["no"]:
                            i.update(sonuc)
                yaz(f"#{sira['no']} {sira['ad']}: {sonuc['durum']}, {sure_metni(sonuc['sure_sn'])}"
                    + (" (bütçe aşıldı)" if sonuc["butce_asildi"] else ""))
                self._progress(progress)
        finally:
            fcntl.flock(kilit, fcntl.LOCK_UN)
            kilit.close()

    def _progress(self, yol):
        if yol:
            progress_guncelle(yol, self.isler())

    def _kos(self, i, yuk_esigi, bosluk_bekle_sn):
        perf = i["tur"] == "performans"
        yuk_once = self.yuk()
        if perf:
            bitis = time.monotonic() + bosluk_bekle_sn
            while yuk_once >= yuk_esigi and time.monotonic() < bitis:
                time.sleep(min(5.0, max(0.05, bitis - time.monotonic())))
                yuk_once = self.yuk()
        ortam = dict(os.environ, OLCUM_KUYRUGU_IS="1", OLCUM_KUYRUGU_NO=str(i["no"]))
        bas = time.time(); t0 = time.monotonic()
        asamalar, olcumler = [], []
        with open(i["gunluk"], "w", encoding="utf-8") as g:
            # K-077: iş ağır iş kilidinin (scripts/agir_is.sh, en fazla 2 eş zamanlı) içinde koşar; iç içe Gradle slot almaz
            agir = os.path.join(KOK, "scripts", "agir_is.sh")
            argv = [agir, "bash", "-c", i["komut"]] if os.access(agir, os.X_OK) else ["bash", "-c", i["komut"]]
            try:
                p = subprocess.Popen(argv, cwd=i["dizin"], env=ortam, stdout=subprocess.PIPE,
                                     stderr=subprocess.STDOUT, text=True, errors="replace", start_new_session=True)
            except OSError as e:  # dizin silinmiş vb.: iş başarısız, çalıştırıcı sürer
                g.write(f"iş başlatılamadı: {e}\n")
                return {"durum": "basarisiz", "cikis_kodu": -1, "baslama": bas, "bitis": time.time(),
                        "sure_sn": round(time.time() - bas, 3), "asamalar": [], "tepe_bellek_mb": None,
                        "butce_asildi": False, "not": f"başlatılamadı: {e}"}
            dur = threading.Event()
            if perf:
                def ornekle():
                    while not dur.is_set():
                        olcumler.append(self.diger_cpu(p.pid, 2.0))
                        dur.wait(0.05)
                th = threading.Thread(target=ornekle, daemon=True); th.start()
            try:
                for satir in p.stdout:
                    g.write(satir); g.flush()
                    m = re.match(r"==\s*(.+?)\s*$", satir)
                    if m:
                        simdi = time.monotonic() - t0
                        if asamalar:
                            asamalar[-1]["sure_sn"] = round(simdi - asamalar[-1]["bas_sn"], 3)
                        asamalar.append({"ad": m.group(1), "bas_sn": round(simdi, 3), "sure_sn": None})
                _, st, ru = os.wait4(p.pid, 0)
                p.returncode = kod = os.waitstatus_to_exitcode(st)
            except KeyboardInterrupt:
                os.killpg(p.pid, signal.SIGTERM)
                raise
            finally:
                dur.set()
        sure = time.monotonic() - t0
        if asamalar:
            asamalar[-1]["sure_sn"] = round(sure - asamalar[-1]["bas_sn"], 3)
        butce = i.get("butce_dk")
        sonuc = {"durum": "bitti" if kod == 0 else "basarisiz", "cikis_kodu": kod, "baslama": bas, "bitis": time.time(),
                 "sure_sn": round(sure, 3), "asamalar": asamalar, "tepe_bellek_mb": round(ru.ru_maxrss / 1024, 1),
                 "butce_asildi": bool(butce is not None and sure > butce * 60), "yuk_once": round(yuk_once, 2)}
        if perf:
            diger = sum(olcumler) / len(olcumler) if olcumler else 0.0
            sonuc["performans_gecerli"], sonuc["not"] = performans_gecerli(yuk_once, yuk_esigi, diger)
            sonuc["diger_cekirdek"] = round(diger, 2)
            if not sonuc["performans_gecerli"]:
                sonuc["not"] = "süre ve bellek geçersiz: " + sonuc["not"]
        return sonuc


def sure_metni(sn):
    if sn is None:
        return "—"
    return f"{sn:.1f} sn" if sn < 60 else f"{sn / 60:.1f} dk"


DURUM_AD = {"bekliyor": "bekliyor", "calisiyor": "çalışıyor", "bitti": "bitti", "basarisiz": "başarısız", "iptal": "iptal"}


def durum_metni(isler, son=15):
    """Markdown tablo: bekleyen, çalışan ve son biten işler."""
    acik = [i for i in isler if i["durum"] in ("bekliyor", "calisiyor")]
    biten = [i for i in isler if i["durum"] not in ("bekliyor", "calisiyor")][-son:]
    L = ["| # | İş | Tür | Ekleyen | Durum | Süre | Bütçe | Not |", "|---|---|---|---|---|---|---|---|"]
    for i in biten + acik:
        sure = i["sure_sn"]
        if i["durum"] == "calisiyor" and i.get("baslama"):
            sure = time.time() - i["baslama"]
        notlar = [i.get("not") or ""]
        if i.get("performans_gecerli") is False and "geçersiz" not in notlar[0]:
            notlar.insert(0, "geçersiz")
        if i.get("butce_asildi"):
            notlar.insert(0, "bütçe aşıldı")
        if i["durum"] == "basarisiz" and i.get("cikis_kodu") is not None:
            notlar.append(f"çıkış {i['cikis_kodu']}, günlük {i['gunluk']}")
        L.append(f"| {i['no']} | {i['ad']} | {i['tur']} | {i.get('ekleyen', '')} | {DURUM_AD.get(i['durum'], i['durum'])} | "
                 f"{sure_metni(sure)} | {str(i['butce_dk']) + ' dk' if i.get('butce_dk') is not None else '—'} | "
                 f"{'; '.join(n for n in notlar if n)} |")
    ozet = f"Bekleyen {sum(i['durum'] == 'bekliyor' for i in isler)}, çalışan {sum(i['durum'] == 'calisiyor' for i in isler)}."
    return ozet + "\n\n" + "\n".join(L)


def rapor_metni(isler):
    """Tür başına süreler ve bütçe aşımları (aşan işin en uzun aşamalarıyla)."""
    L = ["Biten işlerin süreleri (tür başına son koşu):", ""]
    son = {}
    for i in isler:
        if i["durum"] in ("bitti", "basarisiz") and i.get("sure_sn") is not None:
            son[i["tur"]] = i
    for t, i in son.items():
        L.append(f"- {t}: #{i['no']} {i['ad']}, {sure_metni(i['sure_sn'])}"
                 + (f" (bütçe {i['butce_dk']} dk)" if i.get("butce_dk") is not None else ""))
    L += ["", "Bütçe aşımları:", ""]
    asan = [i for i in isler if i.get("butce_asildi")]
    if not asan:
        L.append("- yok")
    for i in asan:
        en = sorted((a for a in i.get("asamalar", []) if a.get("sure_sn") is not None), key=lambda a: -a["sure_sn"])[:3]
        L.append(f"- #{i['no']} {i['ad']} ({i['tur']}): {sure_metni(i['sure_sn'])}, bütçe {i['butce_dk']} dk. "
                 + ("En uzun aşamalar: " + ", ".join(f"{a['ad']} {sure_metni(a['sure_sn'])}" for a in en) if en
                    else "Aşama satırı yok (komut '== Ad' satırı yazmıyor)."))
    return "\n".join(L)


def durum_listesi(isler, son=10):
    """PROGRESS.md için madde listesi (orada tablo yalnız etkin görevin DoD'u olabilir, test_durum_tablosu)."""
    acik = [i for i in isler if i["durum"] in ("bekliyor", "calisiyor")]
    biten = [i for i in isler if i["durum"] not in ("bekliyor", "calisiyor")][-son:]
    L = [f"Bekleyen {sum(i['durum'] == 'bekliyor' for i in isler)}, çalışan {sum(i['durum'] == 'calisiyor' for i in isler)}.", ""]
    for i in biten + acik:
        sure = i["sure_sn"]
        if i["durum"] == "calisiyor" and i.get("baslama"):
            sure = time.time() - i["baslama"]
        ek = []
        if i.get("butce_dk") is not None:
            ek.append(f"bütçe {i['butce_dk']} dk" + (", aşıldı" if i.get("butce_asildi") else ""))
        if i.get("performans_gecerli") is False:
            ek.append("süre ve bellek geçersiz")
        if i["durum"] == "basarisiz" and i.get("cikis_kodu") is not None:
            ek.append(f"çıkış {i['cikis_kodu']}")
        if i.get("not") and "geçersiz" not in i["not"]:
            ek.append(i["not"])
        L.append(f"- #{i['no']} {i['ad']} ({i['tur']}, ekleyen {i.get('ekleyen', '?')}): {DURUM_AD.get(i['durum'], i['durum'])}"
                 + (f", {sure_metni(sure)}" if sure is not None else "") + (f"; {'; '.join(ek)}" if ek else ""))
    return "\n".join(L)


def ana_progress(ortam=None):
    """Güncellenecek PROGRESS.md: OLCUM_PROGRESS, yoksa ana çalışma kopyasınınki (çalışma ağaçları ortak git dizinini paylaşır)."""
    ortam = os.environ if ortam is None else ortam
    if ortam.get("OLCUM_PROGRESS"):
        return ortam["OLCUM_PROGRESS"]
    try:
        ortak = subprocess.run(["git", "rev-parse", "--path-format=absolute", "--git-common-dir"], cwd=KOK,
                               capture_output=True, text=True, timeout=10).stdout.strip()
        if ortak:
            return os.path.join(os.path.dirname(ortak), "PROGRESS.md")
    except (OSError, subprocess.SubprocessError):
        pass
    return os.path.join(KOK, "PROGRESS.md")


def progress_guncelle(yol, isler):
    """PROGRESS.md'de KUYRUK-BAS/KUYRUK-SON arasını yeniler. İşaret yoksa dokunmaz, False döner."""
    if not os.path.exists(yol):
        return False
    s = open(yol, encoding="utf-8").read()
    if BAS not in s or SON not in s:
        return False
    a, b = s.index(BAS) + len(BAS), s.index(SON)
    govde = (f"\n_`python3 scripts/olcum_kuyrugu.py durum --progress` ile güncellenir; "
             f"son güncelleme {time.strftime('%Y-%m-%d %H:%M')}._\n\n" + durum_listesi(isler) + "\n\n" + rapor_metni(isler) + "\n")
    open(yol, "w", encoding="utf-8").write(s[:a] + govde + s[b:])
    return True


def main(argv=None):
    ap = argparse.ArgumentParser(description="Ölçüm kuyruğu (GOREV-7 EK1 §5)")
    alt = ap.add_subparsers(dest="islem", required=True)
    e = alt.add_parser("ekle"); e.add_argument("--ad", required=True); e.add_argument("--komut", required=True)
    e.add_argument("--dizin", default="."); e.add_argument("--tur", default="diger", choices=TURLER)
    e.add_argument("--butce-dk", type=float)
    d = alt.add_parser("durum"); d.add_argument("--json", action="store_true"); d.add_argument("--progress", action="store_true")
    c = alt.add_parser("calistir"); c.add_argument("--bekleme-yok", action="store_true")
    c.add_argument("--yuk-esigi", type=float, default=float(os.environ.get("OLCUM_YUK_ESIGI", "1.0")))
    c.add_argument("--bosluk-bekle-dk", type=float, default=30.0)
    c.add_argument("--progress-yok", action="store_true")
    alt.add_parser("rapor")
    i = alt.add_parser("iptal"); i.add_argument("no", type=int)
    a = ap.parse_args(argv)
    k = Kuyruk()
    progress = ana_progress()
    if a.islem == "ekle":
        no = k.ekle(a.ad, a.komut, a.dizin, a.tur, a.butce_dk)
        sira = sum(1 for x in k.isler() if x["durum"] in ("bekliyor", "calisiyor"))
        print(f"Kuyruğa eklendi: #{no} {a.ad} ({a.tur}); önünde {sira - 1} iş var. Kuyruk: {k.dizin}")
        return 0
    if a.islem == "durum":
        isler = k.isler()
        if a.json:
            print(json.dumps(isler, ensure_ascii=False, indent=1))
        else:
            print(durum_metni(isler))
        if a.progress:
            print("PROGRESS.md güncellendi" if progress_guncelle(progress, isler) else "PROGRESS.md'de kuyruk işaretleri yok")
        return 0
    if a.islem == "calistir":
        return k.calistir(bekleme=not a.bekleme_yok, yuk_esigi=a.yuk_esigi, bosluk_bekle_sn=a.bosluk_bekle_dk * 60,
                          progress=None if a.progress_yok else progress)
    if a.islem == "rapor":
        print(rapor_metni(k.isler()))
        return 0
    if a.islem == "iptal":
        print("iptal edildi" if k.iptal(a.no) else "bekleyen böyle bir iş yok")
        return 0


if __name__ == "__main__":
    sys.exit(main())
