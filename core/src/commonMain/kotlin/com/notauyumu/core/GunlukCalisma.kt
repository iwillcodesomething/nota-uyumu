package com.notauyumu.core

/**
 * Kitaplığın "Bugünün çalışması" önerisi (v7 pedagoji P6, K-106): [eserId] eserinin [parti] partisinde [yer] döngüsü,
 * [tempoYuzde] açılışta uygulanacak tempo ([CalismaPlani]'nın önerisi; öneri yoksa o partinin son denemesindeki tempo),
 * [sonDenemeMs] o partinin son denemesinin zamanı.
 */
data class GunlukOneri(val eserId: String, val parti: String, val yer: KaliciZorYer, val tempoYuzde: Int, val sonDenemeMs: Long)

/**
 * v7 pedagoji (K-106): eserler arası tek öneri. [CalismaPlani] yalnız sonuç ekranında, bitirilen eser ve parti için
 * çalışır; koristin kitaplığı açtığında "nereden başlayayım" sorusunun cevabı yoktu. Bu seçim ilerleme geçmişindeki
 * her eser ve parti için [CalismaPlani.oner]'i çalıştırır ve en zayıf kalıcı zor yeri seçer.
 *
 * Kurallar (çalışma kuralı, ölçülmüş iddia değil):
 * - Yalnız kitaplıkta duran eserler ([eserler]) ve son [TAZE_GUN] gün içinde denenmiş partiler aday olur (eski geçmiş
 *   bugünün durumunu anlatmaz).
 * - Aday döngülerin en düşük ortalamalısı seçilir; eşitlikte son denenen önce.
 * - Tempo: o partinin son denemesindeki tempo (yoksa %100) şimdiki tempo sayılır; öneri [CalismaPlani]'nın kuralıdır.
 *
 * Çekirdek metin üretmez; Android ve web aynı kararı kullanır.
 */
object GunlukCalisma {
    const val TAZE_GUN = 14
    private const val GUN_MS = 24L * 3600 * 1000

    fun sec(gecmis: Map<String, List<Deneme>>, eserler: Set<String>, simdiMs: Long): GunlukOneri? =
        gecmis.mapNotNull { (anahtar, liste) ->
            val ayrac = anahtar.lastIndexOf('|')
            if (ayrac <= 0 || ayrac == anahtar.lastIndex) return@mapNotNull null
            val eser = anahtar.substring(0, ayrac); val parti = anahtar.substring(ayrac + 1)
            if (eser !in eserler || liste.isEmpty()) return@mapNotNull null
            val son = liste.maxBy { it.zamanMs }
            if (son.zamanMs > simdiMs || son.zamanMs < simdiMs - TAZE_GUN * GUN_MS) return@mapNotNull null
            val taban = son.tempo ?: 100
            val plan = CalismaPlani.oner(liste, taban) ?: return@mapNotNull null
            val yer = plan.yerler.firstOrNull() ?: return@mapNotNull null
            GunlukOneri(eser, parti, yer, plan.tempoYuzde ?: taban, son.zamanMs)
        }.minWithOrNull(compareBy<GunlukOneri> { it.yer.ortalama }.thenByDescending { it.sonDenemeMs })
}
