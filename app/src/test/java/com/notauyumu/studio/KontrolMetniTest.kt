package com.notauyumu.studio

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.Note
import com.notauyumu.core.kontrol.GenelTon
import com.notauyumu.core.kontrol.GriNeden
import com.notauyumu.core.kontrol.HataTuru
import com.notauyumu.core.kontrol.KaynakTuru
import com.notauyumu.core.kontrol.KontrolHatasi
import com.notauyumu.core.kontrol.KontrolNotasi
import com.notauyumu.core.kontrol.KontrolSonucu
import com.notauyumu.core.kontrol.NotaDurumu
import com.notauyumu.core.kontrol.YerSonucu
import com.notauyumu.studio.ui.KontrolMetni
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** v5 F3: sonuç ekranının durum modeli ve hata listesi metinleri (teknik terimsiz, Türkçe). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class KontrolMetniTest {
    private val ctx = ApplicationProvider.getApplicationContext<Application>()

    /** Parti notaları: önce 10. ve 11. ölçüler (indeks 0..19), 12. ölçüde dört nota (20..23), 14. ölçüde iki nota (24..25). */
    private val notalar = (0 until 20).map { Note(60, it * 0.5, 0.5, 10 + it / 10, null, it) } +
        (20..23).map { Note(60 + it % 5, (it - 20) * 0.5, 0.5, 12, null, it) } + (24..25).map { Note(62, (it - 20) * 0.5, 0.5, 14, null, it) }

    private fun sonuc(eslik: Boolean = false) = KontrolSonucu(
        eserId = "e1", parti = "alto", kaynak = KaynakTuru.NOTA, yer = YerSonucu.Bulundu(12, 14, 1.0),
        notalar = listOf(
            KontrolNotasi(20, 12, 60, 1.0, 1.5, NotaDurumu.DOGRU, 5.0, 10.0),
            KontrolNotasi(21, 12, 61, 1.5, 2.0, NotaDurumu.DOGRU, -5.0, 0.0),
            KontrolNotasi(22, 12, 62, 2.0, 2.5, NotaDurumu.HATALI, -100.0, null),
            KontrolNotasi(23, 12, 63, null, null, NotaDurumu.DEGERLENDIRILEMEDI, griNeden = GriNeden.GURULTU),
            KontrolNotasi(24, 14, 62, 3.0, 3.5, NotaDurumu.HATALI, null, -200.0),
            KontrolNotasi(25, 14, 62, 3.5, 4.0, NotaDurumu.DEGERLENDIRILEMEDI, griNeden = GriNeden.KISA_NOTA),
        ),
        hatalar = listOf(
            KontrolHatasi(HataTuru.PERDE, 12, 12, listOf(22), -1, miktarCent = 100.0, kayitBasSn = 2.0, kayitSonSn = 2.5),
            KontrolHatasi(HataTuru.ERKEN, 14, 14, listOf(24), -1, miktarMs = 200.0, kayitBasSn = 3.0, kayitSonSn = 3.5),
        ),
        ton = GenelTon(-15.0, 0.0), eslikNedeniyleGuvenilmez = eslik,
    )

    @Test fun hataMetinleriTurkceVeTeknikTerimsiz() {
        val satirlar = KontrolMetni.satirlar(ctx, sonuc(), notalar)
        assertEquals(
            listOf(
                "Ölçü 12: 3. nota yarım ses pes",
                "Ölçü 12: 4. nota değerlendirilemedi (ortam sesi)",
                "Ölçü 14: bu girişe erken başladın (bölümde ortalama 0,2 sn önde)",
                "Ölçü 14: 2. nota değerlendirilemedi (çok kısa nota)",
            ),
            satirlar.map { it.metin },
        )
        assertEquals(listOf(false, true, false, true), satirlar.map { it.gri })
        // K-072: ERKEN/GEC bölüm ritim uyarısıdır (turuncu satır), kırmızı hata değil
        assertEquals(listOf(false, false, true, false), satirlar.map { it.uyari })
        assertTrue(satirlar.none { s -> listOf("cent", "Hz", "sapma").any { s.metin.contains(it, ignoreCase = true) } })
    }

    @Test fun miktarSozcukleri() {
        fun m(c: Double) = KontrolMetni.miktar(ctx, c)
        assertEquals("biraz", m(-15.0))
        assertEquals("yarım ses", m(100.0))
        assertEquals("1 ses", m(210.0))
        assertEquals("1 buçuk ses", m(-300.0))
        assertEquals("2 ses", m(400.0))
    }

    @Test fun oktavEksikVeFazlaMetinleri() {
        fun h(t: HataTuru, yon: Int) = KontrolHatasi(t, 9, 9, listOf(0), yon, kayitBasSn = 0.0, kayitSonSn = 1.0)
        assertEquals("Ölçü 9: 1. nota bir oktav tiz", KontrolMetni.hataMetni(ctx, h(HataTuru.OKTAV, 1), 1))
        assertEquals("Ölçü 9: 2. nota söylenmemiş", KontrolMetni.hataMetni(ctx, h(HataTuru.EKSIK_NOTA, 0), 2))
        assertEquals("Ölçü 9: fazladan bir nota söylenmiş", KontrolMetni.hataMetni(ctx, h(HataTuru.FAZLA_NOTA, 0), 1))
        // K-072 bölüm ritim uyarısı: tür verilmezse yönden (geç → sürükleme); aralık "9–11"
        assertEquals("Ölçü 9: sürüklüyorsun, tempo yavaşlıyor (bölümde ortalama 0,3 sn geride)", KontrolMetni.hataMetni(ctx, h(HataTuru.GEC, 1).copy(miktarMs = 250.0), 1))
        assertEquals("Ölçü 9–11: acele ediyorsun, tempo hızlanıyor (bölümde ortalama 0,4 sn önde)",
            KontrolMetni.hataMetni(ctx, h(HataTuru.ERKEN, -1).copy(olcuSon = 11, miktarMs = -400.0), 1))
        assertEquals("Ölçü 9: bu girişe geç başladın (bölümde ortalama 0,3 sn geride)",
            KontrolMetni.hataMetni(ctx, h(HataTuru.GEC, 1).copy(miktarMs = 300.0), 1, com.notauyumu.core.kontrol.BolumRitim.Tur.GEC_GIRIS))
    }

    @Test fun ozetDegerlendirilemeyeniAyriGosterir() {
        val o = KontrolMetni.ozet(ctx, sonuc())
        // 2 doğru, 2 hatalı, 2 gri: oran değerlendirilenler içinde; gri ayrı
        assertEquals(50, o.dogruYuzde)
        assertEquals(33, o.degerlendirilemeyenYuzde)
        assertEquals("Genel olarak biraz pes söyledin. Notalar bu kayma düzeltilerek değerlendirildi.", o.tonCumlesi)
        assertEquals(12, o.olcuBas); assertEquals(14, o.olcuSon)
        assertEquals(2, o.hataSayisi)
    }

    /** v5 hikâye 5: web kontrol-ton.spec.ts'deki Node denetimiyle aynı girdiler, aynı sonuç (iki platform aynı cümleyi kurar). */
    @Test fun kaymaVerisiVeCumlesiWebIleAyni() {
        fun n(i: Int, bas: Double, cent: Double?, d: NotaDurumu = NotaDurumu.DOGRU) =
            KontrolNotasi(i, 1 + i / 4, 60, bas, bas + 0.5, d, cent, null, if (d == NotaDurumu.DEGERLENDIRILEMEDI) GriNeden.SESSIZ else null)
        fun s(notalar: List<KontrolNotasi>, ton: GenelTon?, eslik: Boolean = false) =
            KontrolSonucu("e", "A", KaynakTuru.NOTA, YerSonucu.Bulundu(1, 8, 0.0), notalar, emptyList(), ton, eslikNedeniyleGuvenilmez = eslik)
        val ton = GenelTon(-10.0, -60.0)
        assertEquals(-40.0, KontrolMetni.tonDegeri(ton, 30.0), 1e-9)
        val notalar = listOf(n(0, 0.0, 2.0), n(1, 29.75, -3.0), n(2, 59.75, 1.0), n(3, 10.0, null, NotaDurumu.DEGERLENDIRILEMEDI), n(4, 20.0, 400.0, NotaDurumu.HATALI))
        val k = KontrolMetni.kayma(s(notalar, ton))!!
        assertEquals("gri ve kaba hata dışarıda", listOf(-8L, -43L, -69L), k.noktalar.map { Math.round(it.cent) })
        assertEquals(-10.25, k.tonBas, 1e-9); assertEquals(-70.0, k.tonSon, 1e-9) // son noktanın ortası t = 60 sn
        assertEquals("Başta biraz pes, sonda yarım ses pes. Kayıt ilerledikçe giderek pesleştin.", KontrolMetni.kaymaCumlesi(ctx, k))
        assertEquals(listOf(2.0, -3.0, 1.0), KontrolMetni.kayma(s(notalar, ton), mutlak = true)!!.noktalar.map { it.cent })
        assertNull(KontrolMetni.kayma(s(notalar, null)))
        assertNull(KontrolMetni.kayma(s(notalar, ton, eslik = true)))
        assertNull(KontrolMetni.kayma(s(notalar.take(2), ton)))
        val sabit = KontrolMetni.kayma(s(listOf(n(0, 0.0, 0.0), n(1, 10.0, 0.0), n(2, 20.0, 0.0)), GenelTon(-100.0, 0.0)))!!
        assertEquals("Başta yarım ses pes, sonda yarım ses pes. Ton kayıt boyunca aşağı yukarı aynı kaldı.", KontrolMetni.kaymaCumlesi(ctx, sabit))
    }

    @Test fun tonCumlesiMutlakta() {
        val ton = GenelTon(-30.0, 0.0)
        assertEquals("Genel olarak biraz pes söyledin. Notalar bu kayma düzeltilerek değerlendirildi.", KontrolMetni.tonCumlesi(ctx, ton, false))
        assertEquals("Genel olarak biraz pes söyledin. Mutlak değerlendirme açık: notalar bu kayma düzeltilmeden değerlendirildi.", KontrolMetni.tonCumlesi(ctx, ton, true))
        assertTrue(KontrolMetni.tonCumlesi(ctx, GenelTon(120.0, 0.0), true)!!.contains("yarım ses tiz söyledin. Mutlak değerlendirme açık"))
        assertEquals("Genel olarak perden doğru söyledin.", KontrolMetni.tonCumlesi(ctx, GenelTon(5.0, 0.0), true))
        assertNull(KontrolMetni.tonCumlesi(ctx, null, true))
    }

    @Test fun eslikNedeniyleGuvenilmezsePuanVeListeYok() {
        val s = sonuc(eslik = true)
        val o = KontrolMetni.ozet(ctx, s)
        assertNull(o.dogruYuzde)
        assertNull(o.tonCumlesi)
        assertTrue(o.eslikGuvenilmez)
        assertTrue(KontrolMetni.satirlar(ctx, s, notalar).isEmpty())
        // K-081: "güvenilir değil" damgası yerine açıklayan ve ne yapılacağını söyleyen ileti
        assertEquals("Bu kayıtta eşlik ya da başka sesler duyuluyor; sonuç verilemez. Kontrol yalnız kendi sesinin olduğu kayıtlarda çalışır. Referansı kulaklıktan dinleyerek yeniden kaydet.",
            ctx.getString(R.string.kontrol_eslik_ileti))
    }

    @Test fun notaSirasiOlcuIcindeHesaplanir() {
        assertEquals(1, KontrolMetni.siraOlcude(notalar, 20, 12))
        assertEquals(4, KontrolMetni.siraOlcude(notalar, 23, 12))
        assertEquals(2, KontrolMetni.siraOlcude(notalar, 25, 14))
        assertEquals(1, KontrolMetni.siraOlcude(null, 25, 14))
    }

    @Test fun bulunamayanYerOzetiBosDegildir() {
        val s = KontrolSonucu("e1", "alto", KaynakTuru.NOTA, YerSonucu.Bulunamadi("x"), emptyList(), emptyList(), null)
        val o = KontrolMetni.ozet(ctx, s)
        assertNull(o.dogruYuzde); assertNull(o.olcuBas)
    }

    // ---------------------------------------------------------------- K-079: nota başına tek satır

    /** Aynı notada PERDE + FAZLA + ritim uyarısı ve gri notada FAZLA: tek satır, bütün türler metinde (birincil önce). */
    @Test fun ayniNotadakiHatalarTekSatirdaBirlesir() {
        val s = sonuc().copy(hatalar = sonuc().hatalar + listOf(
            KontrolHatasi(HataTuru.FAZLA_NOTA, 12, 12, listOf(22), 0, kayitBasSn = 2.3, kayitSonSn = 2.45),
            KontrolHatasi(HataTuru.FAZLA_NOTA, 12, 12, listOf(23), 0, kayitBasSn = 2.6, kayitSonSn = 2.8),
        ))
        val satirlar = KontrolMetni.satirlar(ctx, s, notalar)
        assertEquals(
            listOf(
                "Ölçü 12: 3. nota yarım ses pes + fazladan nota",
                "Ölçü 12: fazladan bir nota söylenmiş + değerlendirilemedi (ortam sesi)",
                "Ölçü 14: bu girişe erken başladın (bölümde ortalama 0,2 sn önde)",
                "Ölçü 14: 2. nota değerlendirilemedi (çok kısa nota)",
            ),
            satirlar.map { it.metin },
        )
        assertEquals(listOf(HataTuru.PERDE, HataTuru.FAZLA_NOTA), satirlar[0].turler)
        assertEquals(2.0 to 2.5, satirlar[0].kayitAraligi)
        assertEquals(listOf("22:12", "23:12", "24:14", "25:14"), satirlar.map { it.kimlik })
    }

    /**
     * Fuzz (satır düzeyi değişmezi): rastgele ham sonuçlarda (aynı notaya 1–4 hata, gri notalar, tekrar işaretli formda aynı
     * yazılı nota iki ölçüde) satır kimliği ve (nota, ölçü) tekil; satırlardaki hata türleri hamdakilerle aynı çoklu küme
     * (hiçbir tür kaybolmaz); her gri nota bir satırda görünür.
     */
    @Test fun rastgeleSonuclardaSatirTekilVeTurKaybolmaz() {
        val turler = HataTuru.values()
        repeat(300) { t ->
            val r = kotlin.random.Random(t)
            val ns = (0 until 24).map { i ->
                val olcu = 10 + i / 4 + (if (i >= 12) 4 else 0)
                val gri = r.nextDouble() < 0.2
                KontrolNotasi(i % 12, olcu, 60, 1.0 + i, 1.4 + i, if (gri) NotaDurumu.DEGERLENDIRILEMEDI else NotaDurumu.DOGRU, griNeden = if (gri) GriNeden.GURULTU else null)
            }
            val hs = ArrayList<KontrolHatasi>()
            for (n in ns) repeat(if (r.nextDouble() < 0.4) r.nextInt(1, 5) else 0) {
                val tur = turler[r.nextInt(turler.size)]
                val son = (ns.indexOf(n) + r.nextInt(0, 3)).coerceAtMost(ns.size - 1)
                hs += KontrolHatasi(tur, n.olcu, ns[son].olcu.coerceAtLeast(n.olcu), (ns.indexOf(n)..son).map { ns[it].notaIndeksi }, listOf(-1, 1)[r.nextInt(2)],
                    miktarCent = 120.0, miktarMs = 150.0, kayitBasSn = n.kayitBasSn!! + r.nextDouble(0.0, 0.3), kayitSonSn = n.kayitSonSn!! + 0.3)
            }
            val ham = KontrolSonucu("e", "a", KaynakTuru.NOTA, YerSonucu.Bulundu(10, 20, 1.0), ns, hs.sortedBy { it.kayitBasSn }, null)
            val satirlar = KontrolMetni.satirlar(ctx, ham, null)
            assertEquals("tohum $t kimlik", satirlar.size, satirlar.map { it.kimlik }.toSet().size)
            assertEquals("tohum $t konum", satirlar.size, satirlar.map { it.notaIndeksi to it.olcu }.toSet().size)
            assertEquals("tohum $t tür", ham.hatalar.map { it.tur }.sorted(), satirlar.flatMap { it.turler }.sorted())
            val yonlu = satirlar.mapNotNull { it.hata }.flatMap { listOf(it) + it.ekler }.map { it.tur to it.yon }.sortedBy { it.toString() }
            assertEquals("tohum $t yön", ham.hatalar.map { it.tur to it.yon }.sortedBy { it.toString() }, yonlu)
            for (n in ns.filter { it.durum == NotaDurumu.DEGERLENDIRILEMEDI })
                assertTrue("tohum $t gri nota ${n.notaIndeksi}@${n.olcu} satırda yok", satirlar.any { it.notaIndeksi == n.notaIndeksi && it.olcu == n.olcu })
            // birleşik satır metni her türü taşır (ek sayısı kadar " + ")
            for (st in satirlar.filter { it.hata != null }) {
                val ekMetinSayisi = st.hata!!.ekler.map { KontrolMetni.ekMetni(ctx, ham, it) }.distinct().size
                val gri = if (st.nota?.durum == NotaDurumu.DEGERLENDIRILEMEDI) 1 else 0
                assertEquals("tohum $t metin: ${st.metin}", ekMetinSayisi + gri, st.metin.split(" + ").size - 1)
            }
        }
    }
}
