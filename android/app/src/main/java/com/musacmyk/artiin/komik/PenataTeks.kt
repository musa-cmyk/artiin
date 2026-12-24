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
    fun gambar(bmp: Bitmap, kotak: List<Kotak>, nomor: Boolean = false) = gambar(bmp, Canvas(bmp), kotak, nomor, padat = false)

    /** Only the labels, on a transparent picture the size of [bmp]: laid over the live screen by Terjemah layar. */
    fun lapisan(bmp: Bitmap, kotak: List<Kotak>): Bitmap {
        val hasil = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
        gambar(bmp, Canvas(hasil), kotak, nomor = false, padat = true)
        return hasil
    }

    private fun gambar(sumber: Bitmap, c: Canvas, kotak: List<Kotak>, nomor: Boolean, padat: Boolean) {
        val isi = Paint(Paint.ANTI_ALIAS_FLAG)
        val batas = RectF(0f, 0f, sumber.width.toFloat(), sumber.height.toFloat())
        for (k in kotak) {
            val hasil = k.terjemahan
            if (!k.aktif || hasil.isNullOrBlank()) {
                if (nomor) tandai(c, k, aktif = false)
                continue
            }
            val pad = maxOf(3f, k.tinggiBaris * 0.25f)
            val r = RectF(k.kiri - pad, k.atas - pad, k.kanan + pad, k.bawah + pad)
            if (!r.intersect(batas)) continue
            val (warna, rata) = warnaLatar(sumber, r)
            isi.color = warna
            isi.alpha = if (rata || padat) 255 else 238
            val sudut = if (rata) pad else minOf(r.height(), r.width()) * 0.18f
            c.drawRoundRect(r, sudut, sudut, isi)
            val (l, area) = tata(hasil, r, batas, if (terang(warna)) Color.rgb(20, 20, 20) else Color.WHITE, k.tinggiBaris)
            // Text that needed more room than the original gets its own backing, so it stays readable.
            if (!r.contains(area)) {
                val perlu = RectF(area.centerX() - l.width / 2f, area.centerY() - l.height / 2f,
                    area.centerX() + l.width / 2f, area.centerY() + l.height / 2f)
                c.drawRoundRect(perlu, pad, pad, isi)
            }
            c.save()
            c.translate(area.centerX() - l.width / 2f, area.centerY() - l.height / 2f)
            l.draw(c)
            c.restore()
            if (nomor) tandai(c, k, aktif = true)
        }
    }

    /**
     * Fits [teks] into [r]: the largest size that fits. If only tiny text would fit (a narrow column of
     * vertical Japanese, say), the area grows a few times, always staying inside the page.
     */
    private fun tata(teks: String, r: RectF, batas: RectF, warna: Int, tinggiBaris: Float): Pair<StaticLayout, RectF> {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = huruf; color = warna }
        val maks = (if (tinggiBaris > 0) tinggiBaris * 1.15f else r.height() * 0.4f).coerceIn(10f, 96f)
        val layak = (maks * 0.55f).coerceAtLeast(9f)
        var area = RectF(r)
        var terbaik: Pair<StaticLayout, RectF>? = null
        for (percobaan in 0 until 5) {
            val lebar = (area.width() * 0.94f).toInt().coerceAtLeast(10)
            var lo = 0f
            var a = 9f
            var b = maks
            while (b - a > 0.5f) {
                val mid = (a + b) / 2
                p.textSize = mid
                val l = buat(teks, p, lebar)
                if (l.height <= area.height() * 0.96f && muatKata(l, teks)) { lo = mid; a = mid } else b = mid
            }
            if (lo > 0f) {
                terbaik = buat(teks, TextPaint(p).apply { textSize = lo }, lebar) to area
                if (lo >= layak) break
            }
            val sempit = area.height() > area.width() * 1.5f
            area = tumbuh(area, if (sempit) 0.5f else 0.15f, if (sempit) 0f else 0.15f, batas)
        }
        return terbaik ?: run {
            p.textSize = 9f
            buat(teks, p, (area.width() * 0.94f).toInt().coerceAtLeast(10)) to area
        }
    }

    /** [a] made wider and taller by these shares, shifted back inside [batas]. */
    private fun tumbuh(a: RectF, x: Float, y: Float, batas: RectF): RectF {
        val w = minOf(a.width() * (1 + x), batas.width())
        val h = minOf(a.height() * (1 + y), batas.height())
        val kiri = (a.centerX() - w / 2).coerceIn(batas.left, batas.right - w)
        val atas = (a.centerY() - h / 2).coerceIn(batas.top, batas.bottom - h)
        return RectF(kiri, atas, kiri + w, atas + h)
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
            if (end in 1 until t.length && berspasi(t[end - 1]) && berspasi(t[end])) return false
        }
        return true
    }

    /** Letters of scripts that put spaces between words (Chinese, Japanese and Thai may break anywhere). */
    private fun berspasi(c: Char) = c.isLetter() && c !in '\u0E00'..'\u0E7F' && c !in '\u3040'..'\u30FF' && c !in '\u3400'..'\u9FFF'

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
