package com.notauyumu.core.kontrol

import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import kotlin.random.Random

/**
 * v5 F3 için SAHTE motor: gerçek analiz çekirdeği (hizalama, ton kestirimi, sınıflama) gelene kadar arayüzün uçtan uca
 * denenmesi içindir. Sese bakmaz; verilen eserin seçili partisinden 8–16 ölçülük bir bölüm seçip tohumlu (aynı girdi,
 * aynı çıktı) bir [KontrolSonucu] üretir. Üretimde kullanılmaz; gerçek motor aynı [KontrolMotoru] arayüzünü uygular.
 */
class OrnekKontrol(
    private val tohum: Long = 7L,
    private val mod: Mod = Mod.NORMAL,
) : KontrolMotoru {

    enum class Mod {
        /** Yer bulunur; çoğu doğru, birkaç hata, birkaç gri. */
        NORMAL,
        /** Başlangıç ölçüsü verilmedikçe [YerSonucu.Bulunamadi]; verilince NORMAL gibi. */
        BULUNAMADI,
        /** NORMAL + eşlik nedeniyle güvenilmez bayrağı (K-051). */
        ESLIKLI,
    }

    override fun kontrolEt(girdi: KontrolGirdisi, ilerleme: (adim: String, oran: Double) -> Unit): KontrolSonucu {
        ilerleme("Kayıt okunuyor", 0.1)
        val eser = girdi.eser
        val hat = hatBul(eser, girdi.parti)
        val rnd = Random(tohum xor girdi.eserId.hashCode().toLong() xor (girdi.parti.hashCode().toLong() shl 20))
        val olcuSayisi = eser.measures.size
        if (mod == Mod.BULUNAMADI && girdi.baslangicOlcusu == null) {
            ilerleme("Yer aranıyor", 0.6)
            return KontrolSonucu(girdi.eserId, girdi.parti, girdi.kaynak, YerSonucu.Bulunamadi("Kayıt eserde güvenle bir yere oturmadı"),
                emptyList(), emptyList(), null)
        }
        // 8–16 ölçülük bölüm (eser kısaysa tamamı)
        val uzunluk = minOf(olcuSayisi, 8 + rnd.nextInt(9))
        val enGec = (olcuSayisi - uzunluk + 1).coerceAtLeast(1)
        val bas = (girdi.baslangicOlcusu ?: (1 + rnd.nextInt(enGec))).coerceIn(1, enGec)
        val son = bas + uzunluk - 1
        ilerleme("Yer aranıyor", 0.4)

        val bolum = hat.notes.withIndex().filter { it.value.measureIndex in bas..son }
        val ilkOlcuBasi = eser.measures.getOrNull(bas - 1)?.startSec ?: bolum.firstOrNull()?.value?.startSec ?: 0.0
        val kayitBasSn = 1.5

        // Sorunlu notaların yeri: karışık sıra; çoğu nota doğru kalır
        val sorunSayisi = minOf(SORUN_SIRASI.size, maxOf(1, bolum.size / 4))
        val yerler = bolum.indices.shuffled(rnd).take(sorunSayisi)
        val atama = HashMap<Int, Sorun>()
        yerler.forEachIndexed { k, i -> atama[i] = SORUN_SIRASI[k] }

        ilerleme("Notalar karşılaştırılıyor", 0.7)
        val notalar = ArrayList<KontrolNotasi>()
        val hatalar = ArrayList<KontrolHatasi>()
        bolum.forEachIndexed { i, (nIdx, n) ->
            val bas0 = kayitBasSn + (n.startSec - ilkOlcuBasi)
            val son0 = bas0 + n.durationSec
            when (val s = atama[i]) {
                null -> notalar += KontrolNotasi(nIdx, n.measureIndex, n.midi, bas0, son0, NotaDurumu.DOGRU,
                    sapmaCent = rnd.nextDouble(-15.0, 15.0), zamanSapmaMs = rnd.nextDouble(-60.0, 60.0))
                is Sorun.Gri -> notalar += KontrolNotasi(nIdx, n.measureIndex, n.midi, bas0, son0, NotaDurumu.DEGERLENDIRILEMEDI, griNeden = s.neden)
                is Sorun.Hata -> {
                    val isaret = if (rnd.nextBoolean()) 1 else -1
                    val cent: Double? = when (s.tur) {
                        HataTuru.PERDE -> isaret * (100.0 + 100.0 * rnd.nextInt(2))
                        HataTuru.OKTAV -> isaret * 1200.0
                        else -> null
                    }
                    val ms: Double? = when (s.tur) {
                        HataTuru.ERKEN -> -rnd.nextDouble(150.0, 300.0)
                        HataTuru.GEC -> rnd.nextDouble(150.0, 300.0)
                        else -> null
                    }
                    val eksik = s.tur == HataTuru.EKSIK_NOTA
                    notalar += KontrolNotasi(nIdx, n.measureIndex, n.midi, if (eksik) null else bas0, if (eksik) null else son0, NotaDurumu.HATALI,
                        sapmaCent = cent, zamanSapmaMs = ms)
                    val yon = when (s.tur) {
                        HataTuru.PERDE, HataTuru.OKTAV -> isaret
                        HataTuru.ERKEN -> -1
                        HataTuru.GEC -> 1
                        else -> 0
                    }
                    hatalar += KontrolHatasi(s.tur, n.measureIndex, n.measureIndex, listOf(nIdx), yon, cent?.let { kotlin.math.abs(it) },
                        ms?.let { kotlin.math.abs(it) }, bas0, son0)
                }
            }
        }
        ilerleme("Sonuç hazırlanıyor", 0.95)
        return KontrolSonucu(
            eserId = girdi.eserId, parti = girdi.parti, kaynak = girdi.kaynak,
            yer = YerSonucu.Bulundu(bas, son, kayitBasSn),
            notalar = notalar, hatalar = hatalar,
            ton = GenelTon(kaymaCent = -15.0, egimCentDk = 1.5),
            eslikNedeniyleGuvenilmez = mod == Mod.ESLIKLI,
        ).tekillestir()
    }

    private fun hatBul(eser: Score, parti: String): VoiceLine =
        eser.lines.firstOrNull { it.id == parti } ?: eser.lines.firstOrNull { it.name == parti }
            ?: eser.voices.firstOrNull() ?: eser.lines.first()

    private sealed class Sorun {
        class Hata(val tur: HataTuru) : Sorun()
        class Gri(val neden: GriNeden) : Sorun()
    }

    private companion object {
        /** Bölümde sırayla kullanılan sorunlar (az nota varsa baştan kesilir; hata ve gri karışık). */
        val SORUN_SIRASI: List<Sorun> = listOf(
            Sorun.Hata(HataTuru.PERDE), Sorun.Gri(GriNeden.GURULTU), Sorun.Hata(HataTuru.ERKEN), Sorun.Gri(GriNeden.KISA_NOTA),
            Sorun.Hata(HataTuru.OKTAV), Sorun.Hata(HataTuru.GEC), Sorun.Hata(HataTuru.EKSIK_NOTA), Sorun.Gri(GriNeden.ESLIK),
        )
    }
}
