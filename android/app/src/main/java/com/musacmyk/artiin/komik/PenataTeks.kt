package com.musacmyk.artiin.komik

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint

/**
 * Writes translations onto a page: each bubble's text is covered with the bubble's own colour and
 * the translation is fitted inside, as large as it can be. On busy backgrounds the cover becomes a
 * soft rounded label instead.
 */
object PenataTeks {
    private val huruf = Typeface.create("sans-serif-condensed", Typeface.BOLD)

    /** Draws onto [bmp] in place. With [nomor], each piece gets its number (for the editor). */
    fun gambar(bmp: Bitmap, kotak: List<Kotak>, nomor: Boolean = false) {
        val c = Canvas(bmp)
        val isi = Paint(Paint.ANTI_ALIAS_FLAG)
        for (k in kotak) {
            val hasil = k.terjemahan
            if (!k.aktif || hasil.isNullOrBlank()) {
                if (nomor) tandai(c, k, aktif = false)
                continue
            }
            val pad = maxOf(3f, k.tinggiBaris * 0.25f)
            val r = RectF(k.kiri - pad, k.atas - pad, k.kanan + pad, k.bawah + pad)
            r.intersect(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat())
            val (warna, rata) = warnaLatar(bmp, r)
            isi.color = warna
            isi.alpha = if (rata) 255 else 238
            val sudut = if (rata) pad else minOf(r.height(), r.width()) * 0.18f
            c.drawRoundRect(r, sudut, sudut, isi)
            tulis(c, hasil, r, if (terang(warna)) Color.rgb(20, 20, 20) else Color.WHITE, k.tinggiBaris)
            if (nomor) tandai(c, k, aktif = true)
        }
    }

    /** Fits [teks] into [r]: largest size that fits, centred; grows the area a little if even small text overflows. */
    private fun tulis(c: Canvas, teks: String, r: RectF, warna: Int, tinggiBaris: Float) {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = huruf; color = warna }
        val maks = (if (tinggiBaris > 0) tinggiBaris * 1.15f else r.height() * 0.4f).coerceIn(10f, 96f)
        val min = 9f
        var area = RectF(r)
        var layout: StaticLayout? = null
        for (percobaan in 0 until 3) {
            val lebar = (area.width() * 0.94f).toInt().coerceAtLeast(10)
            var lo = min
            var hi = maks
            var terbaik: StaticLayout? = null
            while (hi - lo > 0.5f) {
                val mid = (lo + hi) / 2
                p.textSize = mid
                val l = buat(teks, p, lebar)
                if (l.height <= area.height() * 0.96f && muatKata(l, teks)) { terbaik = l; lo = mid } else hi = mid
            }
            if (terbaik != null) { p.textSize = lo; layout = buat(teks, p, lebar); break }
            area = RectF(area.left - area.width() * 0.15f, area.top - area.height() * 0.1f,
                area.right + area.width() * 0.15f, area.bottom + area.height() * 0.25f)
        }
        val l = layout ?: run { p.textSize = min; buat(teks, p, (area.width() * 0.94f).toInt().coerceAtLeast(10)) }
        c.save()
        c.translate(area.centerX() - l.width / 2f, area.centerY() - l.height / 2f)
        l.draw(c)
        c.restore()
    }

    private fun buat(t: String, p: TextPaint, lebar: Int): StaticLayout =
        StaticLayout.Builder.obtain(t, 0, t.length, p, lebar)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_LTR)
            .setLineSpacing(0f, 0.95f).setIncludePad(false).build()

    /** A size is only good if no single word had to be broken across lines. */
    private fun muatKata(l: StaticLayout, t: String): Boolean {
        for (i in 0 until l.lineCount - 1) {
            val end = l.getLineEnd(i)
            if (end in 1 until t.length && t[end - 1].isLetter() && t[end].isLetter()) return false
        }
        return true
    }

    /**
     * The most common colour around and inside the text area (the bubble's paper), and whether it
     * covers most of the area (a plain bubble) or not (art behind the text).
     */
    private fun warnaLatar(bmp: Bitmap, r: RectF): Pair<Int, Boolean> {
        val hitung = HashMap<Int, Int>()
        val sampel = ArrayList<Int>()
        val langkah = maxOf(1, (minOf(r.width(), r.height()) / 24).toInt())
        var y = r.top.toInt()
        while (y < r.bottom.toInt()) {
            var x = r.left.toInt()
            while (x < r.right.toInt()) {
                val px = bmp.getPixel(x.coerceIn(0, bmp.width - 1), y.coerceIn(0, bmp.height - 1))
                val q = (Color.red(px) shr 4 shl 8) or (Color.green(px) shr 4 shl 4) or (Color.blue(px) shr 4)
                hitung[q] = (hitung[q] ?: 0) + 1
                sampel += px
                x += langkah
            }
            y += langkah
        }
        if (sampel.isEmpty()) return Color.WHITE to true
        val (modus, n) = hitung.maxBy { it.value }
        val cocok = sampel.filter { px ->
            ((Color.red(px) shr 4 shl 8) or (Color.green(px) shr 4 shl 4) or (Color.blue(px) shr 4)) == modus
        }
        val rata = cocok.map { Color.red(it) }.average().toInt()
        val hijau = cocok.map { Color.green(it) }.average().toInt()
        val biru = cocok.map { Color.blue(it) }.average().toInt()
        return Color.rgb(rata, hijau, biru) to (n >= sampel.size * 0.55)
    }

    private fun terang(c: Int) = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) > 140

    private fun tandai(c: Canvas, k: Kotak, aktif: Boolean) {
        val rad = maxOf(14f, k.tinggiBaris * 0.6f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (aktif) Color.rgb(20, 33, 61) else Color.GRAY }
        c.drawCircle(k.kiri, k.atas, rad, p)
        p.color = if (aktif) Color.rgb(198, 244, 50) else Color.WHITE
        p.textSize = rad * 1.1f
        p.typeface = Typeface.DEFAULT_BOLD
        p.textAlign = Paint.Align.CENTER
        c.drawText(k.id.toString(), k.kiri, k.atas + rad * 0.38f, p)
        if (!aktif) {
            val garis = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.GRAY; style = Paint.Style.STROKE; strokeWidth = 2f }
            c.drawRect(k.kiri, k.atas, k.kanan, k.bawah, garis)
        }
    }
}
