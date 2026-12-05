#!/usr/bin/env python3
"""EK3 X4 (A) prototip ölçümü: tek parti kaydından nota (M-X4.1) ve perde (M-X4.2), Basic Pitch zincirine karşı.

Taban çizgisi (önce): uygulamadaki tek parti zinciri, Basic Pitch `nmp.onnx` → `BasicPitch.notes(36..84)` →
`VoiceSplitter.monophonic` (x4_ortak'ta birebir Python aktarımı). Perde (RPA) için Basic Pitch kontur çıktısı.
Adaylar (sonra): perde kaynağı {swiftf0, fcpe, crepe_tiny, pesto} + prototip bölütleyici (`x4_ortak.perdeden_notalar`),
zarf çukuru + Basic Pitch onset'i (tekrarlanan nota bölme) ya da yalnız zarf çukuru ("_yalin", Basic Pitch'siz);
"_yalin_nb": yalın + öğrenilmiş nota başı (x4_nota_basi_model.json; dev'in çift yarısında eğitildi, --yari tek ile ölç).

Külliyat: KulliyatVeri düzeni (<kok>/<kume>/<parça>/ses/temiz.wav + etiket.json). Doğru cevap etiketten: nota (bas, son,
midi; temizde hata yok) ve sentezin perde izinin aynısı (x4_ortak.referans_perde_izi). Hepsi tek iş parçacığı.

Kullanım (duman, ≤ 10 parça):
  <venv>/bin/python scripts/x4_nota_olc.py --kok /home/user/nota-uyumu/testdata-ozel/kulliyat --n 10 \
      --kaynaklar swiftf0,fcpe,crepe_tiny,pesto --cikti sonuc.json
Tam ölçüm: --n 0 (kümedeki bütün parçalar). torch gerektiren kaynaklar (fcpe, crepe_tiny, pesto) için torch,
torchfcpe, torchcrepe, pesto-pitch kurulu bir Python; swiftf0 için swift-f0 paketi (ONNX, MIT).
"""
import argparse
import json
import os
import sys
import time

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import x4_ortak as xo  # noqa: E402

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BP_MODEL = os.path.join(KOK, "app", "src", "main", "assets", "basic-pitch", "nmp.onnx")


# -------------------------------------------------------------------------------------- model çalıştırıcılar

class BasicPitchOrt:
    def __init__(self):
        import onnxruntime as ort
        o = ort.SessionOptions()
        o.intra_op_num_threads = 1
        o.inter_op_num_threads = 1
        self.s = ort.InferenceSession(BP_MODEL, o, providers=["CPUExecutionProvider"])
        self.girdi = self.s.get_inputs()[0].name

    def calistir(self, x22):
        note, onset, kontur = [], [], []
        for w in xo.bp_pencereler(x22):
            c, o_, n_ = self.s.run(["StatefulPartitionedCall:0", "StatefulPartitionedCall:2", "StatefulPartitionedCall:1"],
                                   {self.girdi: w[None, :, None]})
            kontur.append(c[0]); onset.append(o_[0]); note.append(n_[0])
        L = len(x22)
        return xo.bp_birlestir(note, L), xo.bp_birlestir(onset, L), xo.bp_birlestir(kontur, L)


class _SwiftF0Ort:
    """swift-f0 0.3.0 `SwiftF0.detect` (16 kHz girişte) aktarımı; model core/src/jvmTest/resources/swiftf0/model.onnx."""
    HOP, PENCERE, SOL, ILERI, SESSIZ = 256, 1875, 11, 10, 1e-3
    FMIN, FMAX = 46.875, 2093.75

    def __init__(self):
        import onnxruntime as ort
        o = ort.SessionOptions()
        o.intra_op_num_threads = 1
        self.s = ort.InferenceSession(os.path.join(KOK, "core", "src", "jvmTest", "resources", "swiftf0", "model.onnx"), o,
                                      providers=["CPUExecutionProvider"])

    def _calis(self, x):
        p, g = self.s.run(["pitch", "confidence"], {"audio": x[None, :].astype(np.float32),
                                                    "fmin": np.asarray(self.FMIN, np.float32), "fmax": np.asarray(self.FMAX, np.float32)})
        p, g = np.asarray(p[0], np.float64), np.asarray(g[0], np.float64)
        n = len(g)
        h = x[: n * self.HOP].reshape(n, self.HOP) if len(x) >= self.HOP else x[None, :]
        g[np.abs(h).max(axis=1) < self.SESSIZ] = 0.0
        return p, g

    def detect(self, x, sr):
        assert sr == 16000
        n = max(1, len(x) // self.HOP)
        P, G = [], []
        for bas in range(0, n, self.PENCERE):
            son = min(bas + self.PENCERE, n)
            sol = max(0, bas - self.SOL)
            w = x[sol * self.HOP:(son + self.ILERI) * self.HOP] if son < n else x[sol * self.HOP:]
            p, g = self._calis(w)
            P.append(p[bas - sol:son - sol]); G.append(g[bas - sol:son - sol])
        p, g = np.concatenate(P), np.concatenate(G)

        class _R:
            pass
        r = _R()
        r.timestamps, r.pitch_hz, r.confidence = np.arange(len(p)) * self.HOP / 16000.0, p, g
        return r


def _torch_tek():
    import torch
    torch.set_num_threads(1)
    try:
        torch.set_num_interop_threads(1)
    except RuntimeError:  # yalnız ilk çağrıda ayarlanabilir
        pass
    return torch


class Kaynak:
    """Perde kaynağı: calistir(x16) → (zaman, hz, güven) ; güven ≥ 0,5 sesli sayılır (x4_ortak.perdeden_notalar)."""
    def __init__(self, ad):
        self.ad = ad
        if ad == "swiftf0":
            try:
                import swift_f0
                self.m = swift_f0.SwiftF0(threads=1)
            except ImportError:  # paket yoksa depodaki aynı model (sha256 6385e8c2…, swift-f0 0.3.0) ile aynı çağrı
                self.m = _SwiftF0Ort()
        elif ad == "fcpe":
            torch = _torch_tek()
            import torchfcpe
            self.m = torchfcpe.spawn_bundled_infer_model(device="cpu")
        elif ad in ("crepe_tiny", "crepe_full"):
            _torch_tek()
        elif ad == "pesto":
            _torch_tek()
        else:
            raise ValueError(ad)

    def calistir(self, x16):
        if self.ad == "swiftf0":
            r = self.m.detect(x16, 16000)
            return np.asarray(r.timestamps), np.asarray(r.pitch_hz), np.asarray(r.confidence)
        import torch
        if self.ad == "fcpe":
            with torch.no_grad():
                f0 = self.m.infer(torch.from_numpy(x16)[None, :, None], sr=16000, decoder_mode="local_argmax",
                                  threshold=0.006, f0_min=50, f0_max=1100, interp_uv=False)
            f0 = f0[0, :, 0].numpy().astype(np.float64)
            z = np.arange(len(f0)) * 0.01
            return z, f0, (f0 > 0).astype(np.float64)
        if self.ad.startswith("crepe"):
            import torchcrepe
            with torch.no_grad():
                f0, per = torchcrepe.predict(torch.from_numpy(x16)[None, :], 16000, hop_length=160, fmin=50, fmax=1100,
                                             model=self.ad.split("_")[1], return_periodicity=True, batch_size=256,
                                             device="cpu", decoder=torchcrepe.decode.weighted_argmax)
            f0 = f0[0].numpy().astype(np.float64); per = per[0].numpy().astype(np.float64)
            z = np.arange(len(f0)) * 0.01
            # torchcrepe belgelerindeki sessizlik eşiği 0,21; güveni 0,5 eşiğine taşımak için ölçekle (varsayım)
            return z, f0, np.clip(per / 0.42, 0, 1)
        if self.ad == "pesto":
            import pesto
            with torch.no_grad():
                z, f0, conf, _ = pesto.predict(torch.from_numpy(x16), 16000, step_size=10.0)
            return z.numpy() / 1000.0 if z.max() > 1000 else z.numpy(), f0.numpy().astype(np.float64), conf.numpy().astype(np.float64)
        raise ValueError(self.ad)


# --------------------------------------------------------------------------------------------------- ana

def parcalari_sec(kok, kume, n, atla_duman=False, yari="hepsi"):
    """n > 0: eşit aralıklı n parça (bach ve prosedürel karışık; belirlenimci). n = 0: hepsi; atla_duman ise duman
    ölçümünün (aynı kümede n = 10) parçaları dışarıda kalır (bölütleyici ayarları onlarda seçildi).
    yari: hepsi | cift (sıra indeksi çift: nota başı dedektörünün EĞİTİM yarısı) | tek (ÖLÇÜM yarısı); n ve duman
    seçimi yarının içinden yapılır (duman parçaları bütün kümedeki eşit aralıklı 10 parçadır)."""
    d = os.path.join(kok, kume)
    hep = sorted(p for p in os.listdir(d) if os.path.isfile(os.path.join(d, p, "ses", "temiz.wav")))
    duman_tum = {hep[i] for i in np.linspace(0, len(hep) - 1, 10).round().astype(int)}
    tum = hep[0::2] if yari == "cift" else hep[1::2] if yari == "tek" else hep

    def esit(k):
        return [tum[i] for i in np.linspace(0, len(tum) - 1, k).round().astype(int)]
    if n <= 0 or n >= len(tum):
        duman = duman_tum if atla_duman else set()
        secili = [p for p in tum if p not in duman]
    else:
        secili = esit(n)
    return [os.path.join(d, p) for p in secili]


def topla(satirlar, anahtar):
    e = sum(s[anahtar]["eslesen"] for s in satirlar)
    nr = sum(s[anahtar]["n_ref"] for s in satirlar)
    nt = sum(s[anahtar]["n_tah"] for s in satirlar)
    p = e / nt if nt else 0.0
    r = e / nr if nr else 0.0
    by = sum(s[anahtar]["deg_yok"] * s[anahtar]["n_ref"] for s in satirlar)
    hata = {}
    for sat in satirlar:
        for k, v in sat[anahtar]["hata"].items():
            hata[k] = hata.get(k, 0) + v
    return {"n_parca": len(satirlar), "n_ref": nr, "n_tah": nt, "f1": 2 * p * r / (p + r) if p + r else 0.0,
            "kesinlik": p, "duyarlik": r, "deg_yok": by / nr if nr else 0.0, "hata": hata,
            "n_kesik": sum(s[anahtar].get("n_kesik", 0) for s in satirlar)}


def topla_rpa(satirlar, anahtar):
    satirlar = [s for s in satirlar if anahtar in s]
    n = sum(s[anahtar]["n_kare"] for s in satirlar)
    o = {"n_parca": len(satirlar), "n_kare": n}
    for k in ("rpa", "rpa_ham", "rpa_oktavsiz", "deg_yok"):
        o[k] = sum(s[anahtar][k] * s[anahtar]["n_kare"] for s in satirlar) / n if n else 0.0
    return o


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--kok", default=os.environ.get("KULLIYAT_DIZIN", os.path.join(KOK, "testdata-ozel", "kulliyat")))
    ap.add_argument("--kume", default="dev")
    ap.add_argument("--ozel", default=None, help="testdata-ozel kökü (Bach kaynağı için; varsayılan --kok'un üstü)")
    ap.add_argument("--n", type=int, default=10, help="parça sayısı (0 = hepsi)")
    ap.add_argument("--kaynaklar", default="swiftf0")
    ap.add_argument("--atla-duman", action="store_true", help="--n 0 ile: duman parçalarını (ayar seçimi) dışarıda bırak")
    ap.add_argument("--ayar", default="{}", help="perdeden_notalar ayarı (JSON)")
    ap.add_argument("--yari", default="hepsi", choices=["hepsi", "cift", "tek"],
                    help="dev kümesinin yarısı (cift: nota başı EĞİTİM yarısı, tek: ÖLÇÜM yarısı)")
    ap.add_argument("--nb-model", default=os.path.join(KOK, "scripts", "x4_nota_basi_model.json"),
                    help="öğrenilmiş nota başı modeli (x4_nota_basi.py egit); yoksa '_yalin_nb' satırı üretilmez")
    ap.add_argument("--onbellek", default=None, help="model çıktılarının .npz önbelleği (ayar denemesinde modeller yeniden koşmaz)")
    ap.add_argument("--kesik-duzelt", action="store_true",
                    help="BİLGİ (eski etiketle): 75 sn'de kesilen parçada etikete giremeyen son notalara düşen tahminleri "
                         "sayma. Ölçüt satırı varsayılandır: düzeltilmiş etiket (etiket_kesik.json, K-047 a), süzgeçsiz")
    ap.add_argument("--eski-etiket", action="store_true",
                    help="BİLGİ: etiket_kesik.json eklenmeden, yalnız etiket.json (K-047 a öncesi sayılar)")
    ap.add_argument("--cikti", default=None)
    a = ap.parse_args(argv)
    ayar = json.loads(a.ayar)
    a.ozel = a.ozel or os.path.dirname(os.path.abspath(a.kok))
    kaynak_adlari = [k for k in a.kaynaklar.split(",") if k]
    if a.kume == "test":
        raise SystemExit("test kümesine bu araştırma betiğiyle dokunulmaz (ölçüm disiplini)")
    parcalar = parcalari_sec(a.kok, a.kume, a.n, a.atla_duman, a.yari)
    nb_model = json.load(open(a.nb_model, encoding="utf-8")) if a.nb_model and os.path.exists(a.nb_model) else None
    if nb_model is not None and a.yari != "tek":
        print("UYARI: nota başı modeli dev'in çift yarısında eğitildi; dışarıda tutulan sonuç için --yari tek", flush=True)
    bp = None
    kaynaklar = {}
    sureler = {"basicpitch": 0.0, **{k: 0.0 for k in kaynak_adlari}}
    ses_suresi = 0.0
    satirlar = []
    for pd in parcalar:
        ad = os.path.basename(pd)
        etiket = xo.etiket_oku(pd, duzelt=not (a.eski_etiket or a.kesik_duzelt))
        x, sr = xo.wav_oku(os.path.join(pd, "ses", "temiz.wav"))
        ses_suresi += len(x) / sr
        x22 = xo.yeniden_ornekle(x, sr, xo.BP_SR)
        x16 = xo.yeniden_ornekle(x, sr, 16000)
        ob = os.path.join(a.onbellek, ad + ".npz") if a.onbellek else None
        kayit = dict(np.load(ob)) if ob and os.path.exists(ob) else {}
        if "bp_note" not in kayit:
            bp = bp or BasicPitchOrt()
            t0 = time.process_time()
            kayit["bp_note"], kayit["bp_onset"], kayit["bp_kontur"] = bp.calistir(x22)
            sureler["basicpitch"] += time.process_time() - t0
        for k in kaynak_adlari:
            if k + "_hz" not in kayit:
                kaynaklar[k] = kaynaklar.get(k) or Kaynak(k)
                t0 = time.process_time()
                kayit[k + "_z"], kayit[k + "_hz"], kayit[k + "_g"] = kaynaklar[k].calistir(x16)
                sureler[k] += time.process_time() - t0
        if ob:
            os.makedirs(a.onbellek, exist_ok=True)
            np.savez(ob, **kayit)
        note, onset, kontur = kayit["bp_note"], kayit["bp_onset"], kayit["bp_kontur"]
        bp_z = xo.bp_kare_zamani(np.arange(len(note)))
        zarf = xo.zarf_db(x, sr)
        ref = xo.referans_notalar(etiket)
        ks = xo.etiket_kesik_sonu(etiket) if a.kesik_duzelt else None
        rr = xo.referans_perde_izi(pd, a.ozel, 0.01, notalar=etiket["notalar"])
        satir = {"parca": ad, "parti": etiket["parti_ad"], "sure_sn": len(x) / sr, "kesik_ek": etiket["kesik_ek"]}
        taban = xo.monofonik(xo.bp_notalar(note, onset, min_midi=xo.SES_MIN_MIDI, max_midi=xo.SES_MAX_MIDI))
        satir["nota:basicpitch"] = xo.nota_olcutu(ref, taban, kesik_sonu=ks)
        kf0, kg = xo.bp_kontur_f0(kontur)
        if rr is not None:
            rz, rm, rs = rr
            satir["rpa:basicpitch"] = xo.rpa(rz, rm, rs, bp_z, kf0, kg >= 0.3)
        for k in kaynak_adlari:
            z, hz, g = kayit[k + "_z"], kayit[k + "_hz"], kayit[k + "_g"]
            if rr is not None:
                satir["rpa:" + k] = xo.rpa(rz, rm, rs, z, hz, g >= 0.5)
            bp_not = xo.perdeden_notalar(z, hz, g, onset=(bp_z, onset), zarf=zarf, ayar=ayar)
            satir["nota:" + k] = xo.nota_olcutu(ref, bp_not, kesik_sonu=ks)
            yalin = xo.perdeden_notalar(z, hz, g, onset=None, zarf=zarf, ayar=ayar)
            satir["nota:" + k + "_yalin"] = xo.nota_olcutu(ref, yalin, kesik_sonu=ks)
            if nb_model is not None:
                O = xo.nb_ozellikler(x16, z, hz, g)
                p = xo.nb_olasilik(nb_model, O)
                nb = xo.nb_uygula(yalin, np.arange(len(p)) * xo.NB_HOP, p, nb_model.get("uygula_ayar"), perde=(z, hz, g))
                satir["nota:" + k + "_yalin_nb"] = xo.nota_olcutu(ref, nb, kesik_sonu=ks)
        satirlar.append(satir)
        print(ad, etiket["parti_ad"], " ".join(f"{k.split(':')[1]}={v['f1']:.3f}" for k, v in satir.items() if k.startswith("nota:")),
              " ".join(f"{k.split(':')[1]}={v['rpa']:.3f}" for k, v in satir.items() if k.startswith("rpa:")), flush=True)
    nota_anahtar = sorted({k for s in satirlar for k in s if k.startswith("nota:")})
    rpa_anahtar = sorted({k for s in satirlar for k in s if k.startswith("rpa:")})
    ozet = {"kume": a.kume, "yari": a.yari, "n_parca": len(satirlar), "ses_sn": ses_suresi, "ayar": ayar,
            "etiket": "eski" if (a.eski_etiket or a.kesik_duzelt) else "duzeltilmis (K-047 a)",
            "kesik_duzelt": a.kesik_duzelt, "kesik_ek": sum(s["kesik_ek"] for s in satirlar),
            "nb_model": os.path.relpath(a.nb_model, KOK) if nb_model is not None else None,
            "nb_uygula_ayar": nb_model.get("uygula_ayar") if nb_model is not None else None,
            "nota": {k[5:]: topla(satirlar, k) for k in nota_anahtar},
            "rpa": {k[4:]: topla_rpa(satirlar, k) for k in rpa_anahtar},
            "cpu_sn": sureler, "parcalar": satirlar}
    print("\nM-X4.1 nota (perde + başlangıç ±50 ms), mikro toplam:")
    for k, v in ozet["nota"].items():
        print(f"  {k:22s} F1 {100*v['f1']:6.2f}  kesinlik {100*v['kesinlik']:6.2f}  duyarlık {100*v['duyarlik']:6.2f}"
              f"  değ.yok {100*v['deg_yok']:5.2f}  (n_ref {v['n_ref']}, n_parça {v['n_parca']})  {v['hata']}")
    print("M-X4.2 RPA ±50 c (ref sesli kareler):")
    for k, v in ozet["rpa"].items():
        print(f"  {k:22s} RPA {100*v['rpa']:6.2f}  ham {100*v['rpa_ham']:6.2f}  oktavsız {100*v['rpa_oktavsiz']:6.2f}"
              f"  değ.yok {100*v['deg_yok']:5.2f}  (n_kare {v['n_kare']})")
    print("CPU sn (tek iş parçacığı, yeni koşulan modeller):", {k: round(v, 1) for k, v in sureler.items()})
    if a.cikti:
        with open(a.cikti, "w", encoding="utf-8") as f:
            json.dump(ozet, f, ensure_ascii=False, indent=1)
    return ozet


if __name__ == "__main__":
    main()
