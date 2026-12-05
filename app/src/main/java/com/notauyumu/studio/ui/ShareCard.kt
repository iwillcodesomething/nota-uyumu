package com.notauyumu.studio.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import com.notauyumu.core.PerformanceReport
import com.notauyumu.studio.R
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * "Sonucumu şefe gönder" kartı: WhatsApp'a gönderilebilecek 1080×1350 PNG. Sunucu yok; kart telefonda çizilir.
 * İçerik: eser, parti, genel yüzde, en zor 3 ölçü, tarih. Ses kaydı karta girmez.
 */
object ShareCard {
    const val W = 1080
    const val H = 1350

    fun render(context: Context, pieceTitle: String, lineName: String, report: PerformanceReport, rangeLabel: String?, date: Date = Date()): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val k = AydinlikRenkler
        c.drawColor(k.zemin.toArgb())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val serif = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        val sans = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        val sansBold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        val amber = k.vurgu.toArgb(); val text = k.metin.toArgb(); val muted = k.soluk.toArgb()
        val surface = k.yuzey.toArgb()

        fun t(s: String, x: Float, y: Float, size: Float, color: Int, tf: Typeface, align: Paint.Align = Paint.Align.LEFT) {
            p.textSize = size; p.color = color; p.typeface = tf; p.textAlign = align; p.style = Paint.Style.FILL
            c.drawText(s, x, y, p)
        }
        fun fit(s: String, size: Float, tf: Typeface, maxW: Float): String {
            p.textSize = size; p.typeface = tf
            if (p.measureText(s) <= maxW) return s
            var k = s.length
            while (k > 1 && p.measureText(s.take(k) + "…") > maxW) k--
            return s.take(k) + "…"
        }

        t(context.getString(R.string.app_name), 80f, 130f, 34f, amber, sansBold)
        t(fit(pieceTitle, 66f, serif, W - 160f), 80f, 240f, 66f, text, serif)
        t(fit(listOfNotNull(lineName, rangeLabel).joinToString(", "), 40f, sans, W - 160f), 80f, 305f, 40f, muted, sans)

        // Yüzde halkası
        val pct = (report.overall * 100).roundToInt()
        // G7 §4.2: tek kural çekirdekte (web kartıyla aynı)
        fun acc(a: Double) = when (com.notauyumu.core.PuanRengi.of(a)) {
            com.notauyumu.core.PuanRengi.YESIL -> k.dogru
            com.notauyumu.core.PuanRengi.SARI -> k.sari
            com.notauyumu.core.PuanRengi.KIRMIZI -> k.uzak
        }.toArgb()
        val ringColor = acc(report.overall)
        val cx = W / 2f; val cy = 620f; val r = 210f
        p.style = Paint.Style.STROKE; p.strokeWidth = 34f; p.strokeCap = Paint.Cap.ROUND
        p.color = k.porte.toArgb(); c.drawCircle(cx, cy, r, p)
        p.color = ringColor; c.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), -90f, 360f * report.overall.toFloat().coerceIn(0f, 1f), false, p)
        t(context.getString(R.string.yuzde, pct), cx, cy + 50f, 150f, text, serif, Paint.Align.CENTER)
        t(context.getString(R.string.kart_dogru_perdede), cx, cy + 110f, 36f, muted, sans, Paint.Align.CENTER)

        // En zor ölçüler
        val weak = report.weakestMeasures(3)
        val boxTop = 920f
        p.style = Paint.Style.FILL; p.color = surface
        c.drawRoundRect(RectF(80f, boxTop, W - 80f, boxTop + 250f), 24f, 24f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = k.cizgi.toArgb()
        c.drawRoundRect(RectF(80f, boxTop, W - 80f, boxTop + 250f), 24f, 24f, p); p.style = Paint.Style.FILL
        t(context.getString(R.string.kart_zor_olculer), 120f, boxTop + 70f, 30f, muted, sansBold)
        if (weak.isEmpty()) {
            t(context.getString(R.string.kart_zor_olcu_yok), 120f, boxTop + 160f, 48f, text, sans)
        } else {
            val colW = (W - 240f) / 3
            weak.forEachIndexed { i, m ->
                val x = 120f + i * colW
                t(context.getString(R.string.kart_olcu, m.label), x, boxTop + 150f, 46f, text, sansBold)
                t(context.getString(R.string.yuzde, (m.accuracy * 100).roundToInt()), x, boxTop + 210f, 40f, acc(m.accuracy), sans)
            }
        }
        val tendency = report.tendencyCents?.let { cts ->
            when {
                cts <= -12 -> context.getString(R.string.kart_egilim_pes, (-cts).roundToInt())
                cts >= 12 -> context.getString(R.string.kart_egilim_tiz, cts.roundToInt())
                else -> context.getString(R.string.kart_perde_dengede)
            }
        }
        if (report.degerlendirilenOlcuOrani < 0.999)
            t(context.getString(R.string.kart_olcu_orani, (report.degerlendirilenOlcuOrani * 100).roundToInt()), 80f, 1195f, 34f, muted, sans)
        tendency?.let { t(it, 80f, 1240f, 34f, muted, sans) }
        t(SimpleDateFormat("d MMMM yyyy, HH:mm", Locale("tr")).format(date), 80f, 1290f, 34f, muted, sans)
        return bmp
    }

    /** Kartı önbelleğe yazar ve dosyayı döner. */
    fun save(context: Context, bmp: Bitmap): File {
        val dir = File(context.cacheDir, "paylas").apply { mkdirs() }
        val f = File(dir, "sonuc.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return f
    }
}
