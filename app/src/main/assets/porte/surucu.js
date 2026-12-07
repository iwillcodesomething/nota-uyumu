/*
 * Nota Uyumu porte sürücüsü (Görev 7 §5.1, K-083). Web oynatıcı ve Android WebView aynı dosyayı kullanır.
 * Lisans: AGPL-3.0 (Nota Uyumu). Çizimi OpenSheetMusicDisplay 3.0.0 (BSD-3-Clause) yapar; bu dosya yalnız onu yönetir:
 *   - eser ölçü dilimleriyle çizilir (her dilim ayrı MusicXML, çekirdek PorteDilimi); görünen dilim ve bir sonraki
 *     çizilir, uzaktakiler bırakılır;
 *   - çalışılan partinin portesi vurgulu, diğerleri soluk ya da gizli;
 *   - imleç ölçü ve vuruşa göre ilerler (ölçü içinde vuruş saatleriyle parça parça doğrusal, MusicXmlWriter ile aynı);
 *   - nota başı rengi dışarıdan verilir (renk(), puanlamanın canlı verisi; sürücü renk kararı vermez, K-082).
 * Ağ çağrısı yapmaz (R-1). Sınıf adları ve veri biçimi: core/.../porte/PorteDilimi.kt ayarJson.
 */
(function (kok) {
  'use strict'

  var BIRIM = 10 // OSMD birimi → CSS pikseli (zoom ile çarpılır)
  var EN_COK_CIZILI = 8 // aynı anda çizili tutulan dilim sayısı (bellek)

  function sinirla(x, a, b) { return x < a ? a : x > b ? b : x }

  /**
   * @param {HTMLElement} kap kaydırılan kap (overflow-y: auto)
   * @param {object} ayar PorteDilimi.ayarJson'un çözülmüş hâli
   * @param {object} s seçenekler: xml(i) → string | Promise<string>, zoom, renkler {metin, vurgu, bant, zemin},
   *   digerleri 'soluk' | 'gizli', baslangicOlcu (1 tabanlı), onIlkCizim(ms), onCizim(i, ms), O (OSMD ad alanı)
   */
  function NotaPorte(kap, ayar, s) {
    this.kap = kap
    this.ayar = ayar
    this.s = s || {}
    this.O = this.s.O || kok.opensheetmusicdisplay
    if (!this.O) throw new Error('OpenSheetMusicDisplay yüklü değil')
    this.zoom = this.s.zoom || 0.75
    this.renkler = this.s.renkler || {}
    this.digerleriModu = this.s.digerleri === 'gizli' ? 'gizli' : 'soluk'
    this.bolum = ayar.bolum || 12
    this.olculer = ayar.olculer
    this.notaRenkleri = {} // nota sırası → css rengi
    this.olcum = { ilkCizimMs: null, cizimler: [] }
    this.kuyruk = []
    this.isleniyor = false
    this.t = -Infinity
    this.saatAyari = null
    this.izle = true
    this.elleKaydirmaSonu = 0
    this.sonSistem = null
    this.yikildi = false
    this.olcuYuksekligi = null // ilk çizimden sonra ölçülür (px / ölçü)
    this._kur()
  }

  NotaPorte.prototype._kur = function () {
    var self = this
    var kap = this.kap
    kap.classList.add('nota-porte')
    kap.textContent = ''
    var ic = document.createElement('div')
    ic.className = 'porte-ic'
    ic.style.position = 'relative'
    kap.appendChild(ic)
    this.ic = ic
    var imlec = document.createElement('div')
    imlec.className = 'porte-imlec'
    imlec.setAttribute('aria-hidden', 'true')
    imlec.style.cssText = 'position:absolute;left:0;top:0;width:3px;border-radius:2px;pointer-events:none;z-index:3;display:none;will-change:transform;background:' + (this.renkler.vurgu || '#1f6feb')
    ic.appendChild(imlec)
    this.imlec = imlec
    var tahmin = this._tahminiOlcuYuksekligi()
    this.dilimler = this.ayar.dilimler.map(function (d, i) {
      var el = document.createElement('div')
      el.className = 'porte-dilim'
      el.dataset.dilim = String(i)
      el.dataset.durum = 'bos'
      el.style.position = 'relative'
      el.style.minHeight = Math.round(tahmin * (d[1] - d[0] + 1)) + 'px'
      ic.appendChild(el)
      return { i: i, ilk: d[0], son: d[1], el: el, osmd: null, durum: 'bos', olcu: null, notalar: null, sistemler: null, sonKullanim: 0 }
    })
    // Görünüme yaklaşan dilim çizilir (görünen ve bir ekran ötesi)
    if (typeof IntersectionObserver === 'function') {
      this.gozcu = new IntersectionObserver(function (girdiler) {
        girdiler.forEach(function (g) { if (g.isIntersecting) self.iste(Number(g.target.dataset.dilim)) })
      }, { root: kap, rootMargin: '50% 0px 50% 0px' })
      this.dilimler.forEach(function (d) { self.gozcu.observe(d.el) })
    }
    // Elle kaydırma imleç izlemeyi kısa süre bırakır
    var elle = function () { self.elleKaydirmaSonu = performance.now() + 4000 }
    kap.addEventListener('wheel', elle, { passive: true })
    kap.addEventListener('touchstart', elle, { passive: true })
    kap.addEventListener('keydown', elle)
    this.genislik = kap.clientWidth
    if (typeof ResizeObserver === 'function') {
      this.boyutGozcu = new ResizeObserver(function () {
        var w = self.kap.clientWidth
        if (!w || Math.abs(w - self.genislik) < 2) return
        self.genislik = w
        clearTimeout(self.boyutZamani)
        self.boyutZamani = setTimeout(function () { self._yenidenCiz() }, 150)
      })
      this.boyutGozcu.observe(kap)
    }
    var ilk = this.dilimSirasi(Math.max(0, (this.s.baslangicOlcu || 1) - 1))
    this.iste(ilk, true)
    if (ilk + 1 < this.dilimler.length) this.iste(ilk + 1)
  }

  /** Henüz çizilmemiş dilimin yer tutucu yüksekliği için ölçü başına tahmin (px). */
  NotaPorte.prototype._tahminiOlcuYuksekligi = function () {
    if (this.olcuYuksekligi) return this.olcuYuksekligi
    var parti = this.digerleriModu === 'gizli' ? 1 : Math.max(1, this.ayar.partiler.length)
    var sistemBasinaOlcu = Math.max(1, Math.round((this.kap.clientWidth || 400) / (190 * this.zoom)))
    return (parti * 11 + 6) * BIRIM * this.zoom / sistemBasinaOlcu
  }

  /** 0 tabanlı ölçü sırasının dilimi. */
  NotaPorte.prototype.dilimSirasi = function (mi) {
    var d = this.dilimler
    for (var i = 0; i < d.length; i++) if (mi + 1 <= d[i].son) return i
    return d.length - 1
  }

  /** Dilimi çizim kuyruğuna koyar; [once] true ise kuyruğun başına. */
  NotaPorte.prototype.iste = function (i, once) {
    var d = this.dilimler[i]
    if (!d || d.durum === 'cizildi' || d.durum === 'ciziliyor' || this.kuyruk.indexOf(i) >= 0) return
    if (once) this.kuyruk.unshift(i); else this.kuyruk.push(i)
    this._isle()
  }

  NotaPorte.prototype._isle = function () {
    var self = this
    if (this.isleniyor || this.yikildi) return
    var i = this.kuyruk.shift()
    if (i === undefined) return
    this.isleniyor = true
    Promise.resolve().then(function () { return self._ciz(self.dilimler[i]) }).catch(function (e) {
      self.dilimler[i].durum = 'hata'
      self.dilimler[i].el.dataset.durum = 'hata'
      if (self.s.onHata) self.s.onHata(e)
    }).then(function () {
      self.isleniyor = false
      // Ana iş parçacığını bir kare bırak: kaydırma ve imleç takılmasın
      setTimeout(function () { self._isle() }, 0)
    })
  }

  NotaPorte.prototype._secenekler = function () {
    var r = this.renkler
    var o = {
      autoResize: false, backend: 'svg', drawTitle: false, drawSubtitle: false, drawComposer: false, drawLyricist: false,
      drawCredits: false, drawPartNames: false, drawPartAbbreviations: false, drawMetronomeMarks: false,
      drawMeasureNumbers: true, measureNumberInterval: 1, useXMLMeasureNumbers: true, autoBeam: false, followCursor: false,
      newSystemFromXML: false, newPageFromXML: false, pageFormat: 'Endless', drawingParameters: 'compacttight',
    }
    if (r.metin) { o.defaultColorMusic = r.metin; o.defaultColorLabel = r.metin; o.defaultColorTitle = r.metin }
    return o
  }

  NotaPorte.prototype._ciz = function (d) {
    var self = this
    var t0 = performance.now()
    d.durum = 'ciziliyor'
    d.el.dataset.durum = 'ciziliyor'
    return Promise.resolve(this.s.xml(d.i)).then(function (xml) {
      if (self.yikildi) return
      var icerik = document.createElement('div')
      icerik.className = 'porte-icerik'
      icerik.style.position = 'relative'
      icerik.style.zIndex = '1'
      var osmd = new self.O.OpenSheetMusicDisplay(icerik, self._secenekler())
      try { osmd.setLogLevel('error') } catch (e) { /* eski sürüm */ }
      // OSMD ölçüyü kabın genişliğine göre yapar: kap belgede ve genişliği belli olmalı
      d.el.textContent = ''
      d.el.appendChild(icerik)
      return osmd.load(xml).then(function () {
        if (self.yikildi) return
        var parti = self.ayar.parti
        if (self.digerleriModu === 'gizli' && parti >= 0) {
          osmd.Sheet.Instruments.forEach(function (ins, j) { ins.Visible = j === parti })
        }
        osmd.zoom = self.zoom
        osmd.render()
        d.osmd = osmd
        self._geometri(d)
        self._katmanlar(d)
        self._renkleriUygula(d)
        d.durum = 'cizildi'
        d.el.dataset.durum = 'cizildi'
        d.el.style.minHeight = ''
        d.sonKullanim = performance.now()
        var h = d.el.offsetHeight
        if (!self.olcuYuksekligi && h > 0) {
          self.olcuYuksekligi = h / (d.son - d.ilk + 1)
          self._tahminleriGuncelle()
        }
        var ms = performance.now() - t0
        self.olcum.cizimler.push({ dilim: d.i, ms: ms })
        if (self.olcum.ilkCizimMs === null) {
          self.olcum.ilkCizimMs = ms
          self.kap.dataset.porteHazir = '1'
          if (self.s.onIlkCizim) self.s.onIlkCizim(ms)
        }
        if (self.s.onCizim) self.s.onCizim(d.i, ms)
        self._birak()
        self._imleciCiz(true)
      })
    })
  }

  NotaPorte.prototype._tahminleriGuncelle = function () {
    var self = this
    this.dilimler.forEach(function (d) {
      if (d.durum === 'bos' || d.durum === 'birakildi') {
        if (d.durum === 'bos') d.el.style.minHeight = Math.round(self.olcuYuksekligi * (d.son - d.ilk + 1)) + 'px'
      }
    })
  }

  /** Çizili dilim sayısı sınırı aşınca imlece en uzak olanlar bırakılır (yüksekliği yer tutucu olarak kalır). */
  NotaPorte.prototype._birak = function () {
    var cizili = this.dilimler.filter(function (d) { return d.durum === 'cizildi' })
    if (cizili.length <= EN_COK_CIZILI) return
    var simdiki = this.simdikiDilim === undefined ? 0 : this.simdikiDilim
    cizili.sort(function (a, b) { return Math.abs(b.i - simdiki) - Math.abs(a.i - simdiki) })
    for (var k = 0; k < cizili.length - EN_COK_CIZILI; k++) {
      var d = cizili[k]
      var h = d.el.offsetHeight
      try { d.osmd.clear() } catch (e) { /* zaten boş */ }
      d.osmd = null
      d.olcu = null
      d.notalar = null
      d.sistemler = null
      d.el.textContent = ''
      d.el.style.minHeight = h + 'px'
      d.durum = 'bos'
      d.el.dataset.durum = 'bos'
    }
  }

  NotaPorte.prototype._yenidenCiz = function () {
    var self = this
    var cizili = []
    this.dilimler.forEach(function (d) {
      if (d.durum !== 'cizildi') return
      cizili.push(d.i)
      try { d.osmd.clear() } catch (e) { /* boş */ }
      d.osmd = null
      d.el.style.minHeight = d.el.offsetHeight + 'px'
      d.el.textContent = ''
      d.durum = 'bos'
      d.el.dataset.durum = 'bos'
    })
    var simdiki = this.simdikiDilim || 0
    cizili.sort(function (a, b) { return Math.abs(a - simdiki) - Math.abs(b - simdiki) })
    cizili.forEach(function (i) { self.iste(i) })
  }

  /** Çalışılan partinin ölçü geometrisi (px, dilim içeriğine göre) ve nota başı öğeleri. */
  NotaPorte.prototype._geometri = function (d) {
    var osmd = d.osmd
    var olcek = BIRIM * this.zoom
    var parti = this.ayar.parti
    var ins = parti >= 0 ? osmd.Sheet.Instruments[parti] : null
    var ml = osmd.GraphicSheet.MeasureList
    var olcu = []
    var girisler = [] // {div (mutlak), basliklar[]}
    for (var k = 0; k < ml.length; k++) {
      var gmi = d.ilk - 1 + k
      var o = this.olculer[gmi]
      var satir = ml[k] || []
      var gm = null
      for (var j = 0; j < satir.length; j++) {
        if (satir[j] && (!ins || satir[j].ParentStaff.ParentInstrument === ins)) { gm = satir[j]; break }
      }
      if (!gm || !o) { olcu.push(null); continue }
      var ps = gm.PositionAndShape
      var sl = gm.ParentStaffLine.PositionAndShape
      var x0 = ps.AbsolutePosition.x * olcek
      var x1 = (ps.AbsolutePosition.x + ps.Size.width) * olcek
      var y0 = sl.AbsolutePosition.y * olcek
      var noktalar = []
      for (var e = 0; e < gm.staffEntries.length; e++) {
        var se = gm.staffEntries[e]
        var div = se.relInMeasureTimestamp.RealValue * 4 * this.bolum
        noktalar.push({ div: div, x: se.PositionAndShape.AbsolutePosition.x * olcek })
        var basliklar = []
        for (var v = 0; v < se.graphicalVoiceEntries.length; v++) {
          var notalar = se.graphicalVoiceEntries[v].notes
          for (var n = 0; n < notalar.length; n++) {
            var gn = notalar[n]
            if (gn.sourceNote && gn.sourceNote.isRest && gn.sourceNote.isRest()) continue
            try { basliklar = basliklar.concat(gn.getNoteheadSVGs() || []) } catch (err) { /* çizilmemiş nota */ }
          }
        }
        if (basliklar.length) girisler.push({ div: o[2] + div, basliklar: basliklar })
      }
      noktalar.sort(function (a, b) { return a.div - b.div })
      olcu.push({ x0: x0, x1: x1, y0: y0 - 1.5 * olcek, y1: y0 + 5.5 * olcek, noktalar: noktalar, uzunluk: o[3] })
    }
    d.olcu = olcu
    // Nota sırası → nota başı öğeleri (mutlak bölüm aralığı çakışan girişler; bağlı parçalar dahil)
    var notalar = this.ayar.notalar
    var bas = this.olculer[d.ilk - 1][2]
    var son = this.olculer[d.son - 1][2] + this.olculer[d.son - 1][3]
    var harita = {}
    for (var i = 0; i < notalar.length; i++) {
      var a = notalar[i][0], b = notalar[i][1]
      if (b <= bas || a >= son) continue
      var el = []
      for (var g = 0; g < girisler.length; g++) if (girisler[g].div >= a - 1e-6 && girisler[g].div < b - 1e-6) el = el.concat(girisler[g].basliklar)
      if (el.length) harita[i] = el
    }
    d.notalar = harita
    // Sistemler: her sistemin çalışılan partisinin dikey bandı ve öbür partilerinkiler
    var sistemler = []
    var sayfalar = osmd.GraphicSheet.MusicPages
    for (var p = 0; p < sayfalar.length; p++) {
      var ss = sayfalar[p].MusicSystems
      for (var q = 0; q < ss.length; q++) {
        var bantlar = []
        var hatlar = ss[q].StaffLines
        for (var h = 0; h < hatlar.length; h++) {
          var lps = hatlar[h].PositionAndShape
          bantlar.push({
            kendi: !ins || hatlar[h].ParentStaff.ParentInstrument === ins,
            y0: (lps.AbsolutePosition.y + lps.BorderMarginTop) * olcek,
            y1: (lps.AbsolutePosition.y + lps.BorderMarginBottom) * olcek,
          })
        }
        sistemler.push(bantlar)
      }
    }
    d.sistemler = sistemler
  }

  /** Vurgu bandı (çalışılan parti) ve soluklaştırma örtüsü (öbür partiler). */
  NotaPorte.prototype._katmanlar = function (d) {
    var r = this.renkler
    var w = d.el.clientWidth
    var self = this
    d.sistemler.forEach(function (bantlar) {
      bantlar.forEach(function (b) {
        var k = document.createElement('div')
        k.setAttribute('aria-hidden', 'true')
        var y0 = b.y0 - 4, h = b.y1 - b.y0 + 8
        if (b.kendi) {
          if (self.ayar.partiler.length < 2 || self.digerleriModu === 'gizli') return
          k.className = 'porte-bant'
          k.style.cssText = 'position:absolute;left:0;width:' + w + 'px;top:' + y0 + 'px;height:' + h + 'px;z-index:0;pointer-events:none;border-radius:6px;background:' + (r.bant || 'rgba(31,111,235,.08)')
        } else {
          k.className = 'porte-soluk'
          k.style.cssText = 'position:absolute;left:0;width:' + w + 'px;top:' + y0 + 'px;height:' + h + 'px;z-index:2;pointer-events:none;opacity:.6;background:' + (r.zemin || '#fff')
        }
        d.el.appendChild(k)
      })
    })
  }

  NotaPorte.prototype._renkleriUygula = function (d) {
    if (!d.notalar) return
    for (var i in this.notaRenkleri) if (d.notalar[i]) boya(d.notalar[i], this.notaRenkleri[i])
  }

  function boya(el, renk) {
    for (var k = 0; k < el.length; k++) {
      el[k].style.fill = renk || ''
      el[k].style.stroke = renk || ''
    }
  }

  /** Nota başı rengi: [i] çalışılan hattın nota sırası; renk null ise varsayılana döner. Rengi çağıran verir. */
  NotaPorte.prototype.renk = function (i, renk) {
    if (renk) this.notaRenkleri[i] = renk; else delete this.notaRenkleri[i]
    for (var k = 0; k < this.dilimler.length; k++) {
      var d = this.dilimler[k]
      if (d.notalar && d.notalar[i]) boya(d.notalar[i], renk)
    }
  }

  /** Bir kerede birden çok renk: {sıra: renk | null}. */
  NotaPorte.prototype.renkler_ = function (harita) {
    for (var i in harita) this.renk(Number(i), harita[i])
  }

  NotaPorte.prototype.digerleri = function (mod) {
    mod = mod === 'gizli' ? 'gizli' : 'soluk'
    if (mod === this.digerleriModu) return
    this.digerleriModu = mod
    this.olcuYuksekligi = null
    this._yenidenCiz()
  }

  /** Eser zamanı (sn): imleç bu ana gider (web her karede çağırır). */
  NotaPorte.prototype.zaman = function (t) {
    this.saatAyari = null
    this.t = t
    this._imleciCiz(false)
  }

  /**
   * Saat: [t] anından itibaren [hiz] ile ilerler (Android: köprü çağrısı seyrek, imleç kendi karesinde yürür). hiz 0: durur.
   */
  NotaPorte.prototype.saat = function (t, hiz) {
    var self = this
    this.saatAyari = { t: t, p: performance.now(), hiz: hiz || 0 }
    this.t = t
    if (this.saatDongusu) return
    var dongu = function () {
      if (self.yikildi || !self.saatAyari) { self.saatDongusu = null; return }
      var a = self.saatAyari
      self.t = a.t + (performance.now() - a.p) / 1000 * a.hiz
      self._imleciCiz(false)
      self.saatDongusu = requestAnimationFrame(dongu)
    }
    this.saatDongusu = requestAnimationFrame(dongu)
  }

  /** [t] anının konumu: 0 tabanlı ölçü sırası ve ölçü içindeki bölüm (MusicXmlWriter.locate ile aynı). */
  NotaPorte.prototype.konum = function (t) {
    var o = this.olculer
    if (!o.length) return null
    var lo = 0, hi = o.length - 1
    while (lo < hi) { var m = (lo + hi + 1) >> 1; if (o[m][0] <= t + 1e-6) lo = m; else hi = m - 1 }
    var x = o[lo]
    var bas = x[0], son = x[1], len = x[3], vur = x[4] || []
    var pts = vur.length >= 2 && Math.abs(vur[0] - bas) < 1e-3 ? vur.concat([son]) : [bas, son]
    var segs = pts.length - 1
    var k = 0
    for (var j = 0; j < pts.length; j++) if (pts[j] <= t + 1e-9) k = j
    k = sinirla(k, 0, segs - 1)
    var a = pts[k], b = pts[k + 1]
    var f = b > a ? sinirla((t - a) / (b - a), 0, 1) : 0
    return { olcu: lo, div: sinirla((k + f) / segs * len, 0, len) }
  }

  NotaPorte.prototype._imleciCiz = function (yeniCizim) {
    var konum = this.konum(this.t)
    if (!konum || this.t === -Infinity) { this.imlec.style.display = 'none'; return }
    var di = this.dilimSirasi(konum.olcu)
    if (di !== this.simdikiDilim) {
      this.simdikiDilim = di
      this.iste(di, true)
      if (di + 1 < this.dilimler.length) this.iste(di + 1)
    }
    var d = this.dilimler[di]
    var g = d.durum === 'cizildi' && d.olcu ? d.olcu[konum.olcu - (d.ilk - 1)] : null
    if (!g) { this.imlec.style.display = 'none'; return }
    // Ölçü içinde x: girişlerin (nota/sus başları) x'leri arasında bölüme göre doğrusal
    var nk = g.noktalar
    var x
    if (!nk.length) x = g.x0 + (g.x1 - g.x0) * konum.div / Math.max(1, g.uzunluk)
    else {
      var onceki = { div: 0, x: Math.min(nk[0].x, g.x0 + 4) }
      var sonraki = { div: g.uzunluk, x: g.x1 - 2 }
      for (var i = 0; i < nk.length; i++) {
        if (nk[i].div <= konum.div) onceki = nk[i]
        else { sonraki = nk[i]; break }
      }
      var f = sonraki.div > onceki.div ? (konum.div - onceki.div) / (sonraki.div - onceki.div) : 0
      x = onceki.x + (sonraki.x - onceki.x) * sinirla(f, 0, 1)
    }
    var ust = d.el.offsetTop + g.y0
    this.imlec.style.display = 'block'
    this.imlec.style.height = Math.round(g.y1 - g.y0) + 'px'
    this.imlec.style.transform = 'translate(' + Math.round(x) + 'px,' + Math.round(ust) + 'px)'
    this.imlec.dataset.olcu = String(konum.olcu + 1)
    // İzleme: imlecin sistemi değişince (ya da yeni çizimde) kap kaydırılır; elle kaydırınca 4 sn beklenir
    var sistem = di + ':' + Math.round(g.y0)
    if (this.izle && (sistem !== this.sonSistem || yeniCizim) && performance.now() > this.elleKaydirmaSonu) {
      var hedef = Math.max(0, ust - this.kap.clientHeight * 0.18)
      if (Math.abs(this.kap.scrollTop - hedef) > 4) {
        var hareketAz = kok.matchMedia && kok.matchMedia('(prefers-reduced-motion: reduce)').matches
        if (this.kap.scrollTo) this.kap.scrollTo({ top: hedef, behavior: hareketAz || yeniCizim ? 'auto' : 'smooth' })
        else this.kap.scrollTop = hedef
      }
    }
    this.sonSistem = sistem
  }

  NotaPorte.prototype.yik = function () {
    this.yikildi = true
    this.saatAyari = null
    if (this.saatDongusu) cancelAnimationFrame(this.saatDongusu)
    if (this.gozcu) this.gozcu.disconnect()
    if (this.boyutGozcu) this.boyutGozcu.disconnect()
    this.dilimler.forEach(function (d) { if (d.osmd) try { d.osmd.clear() } catch (e) { /* boş */ } })
    this.kap.textContent = ''
  }

  NotaPorte.surum = '1'
  kok.NotaPorte = NotaPorte
})(typeof window !== 'undefined' ? window : this)
