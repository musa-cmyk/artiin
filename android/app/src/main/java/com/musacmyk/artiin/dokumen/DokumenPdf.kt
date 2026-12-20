package com.musacmyk.artiin.dokumen

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import com.musacmyk.artiin.lang.Bahasa
import com.musacmyk.artiin.lang.DaftarBahasa
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.OutputStream

/**
 * PDF: text is read page by page and the translation is laid out again as a clean A4 PDF, one
 * section per original page. Pictures and multi-column layouts are not carried over.
 * PdfBox needs PDFBoxResourceLoader.init() once (done in ArtiinApp).
 */
class DokumenPdf(override val nama: String, bytes: ByteArray) : DokumenTerjemah {
    override val jenis = Jenis.PDF
    override val bisaDwibahasa = true
    override val formatHasil = listOf(Jenis.PDF, Jenis.DOCX)
    override val catatan = "Hasil berupa file baru (PDF atau Word) berisi teks terjemahan, disusun mengikuti halaman aslinya. " +
        "Gambar dan tata letak kolom tidak ikut."
    override val segmen: List<Segmen>
    private val jumlahHalaman: Int

    init {
        val seg = ArrayList<Segmen>()
        var halaman = 0
        try {
            PDDocument.load(bytes).use { doc ->
                halaman = doc.numberOfPages
                val stripper = PDFTextStripper()
                stripper.setSortByPosition(true)
                stripper.setParagraphStart(PENANDA)
                stripper.setParagraphEnd("")
                stripper.setLineSeparator("\n")
                stripper.setPageEnd("")
                for (h in 1..halaman) {
                    stripper.setStartPage(h)
                    stripper.setEndPage(h)
                    paragrafDari(stripper.getText(doc)).forEach { seg += Segmen(seg.size, it, h) }
                }
            }
        } catch (e: InvalidPasswordException) {
            throw GalatDokumen("PDF ini dikunci kata sandi. Buka kuncinya dulu, lalu coba lagi.")
        } catch (e: GalatDokumen) {
            throw e
        } catch (e: Exception) {
            throw GalatDokumen(
                if (e.message?.contains("permission", true) == true) "Pembuat PDF ini tidak mengizinkan teksnya disalin."
                else "PDF ini rusak atau tidak bisa dibaca."
            )
        }
        jumlahHalaman = halaman
        segmen = seg
    }

    override fun tulis(out: OutputStream, terjemahan: Map<Int, String>, ke: String, opsi: OpsiSimpan) {
        if (formatUntuk(opsi) == Jenis.DOCX) {
            var halaman = 0
            val isi = segmen.flatMap { s ->
                val baru = halaman != 0 && s.halaman != halaman
                halaman = s.halaman
                listOfNotNull(
                    if (opsi.dwibahasa) DocxBaru.Paragraf(s.asli, asli = true, halamanBaru = baru) else null,
                    DocxBaru.Paragraf(terjemahan[s.id] ?: s.asli, halamanBaru = baru && !opsi.dwibahasa),
                )
            }
            DocxBaru.tulis(out, isi, rtl = Bahasa(ke, DaftarBahasa.nama(ke)).rtl)
            return
        }
        val pdf = PdfDocument()
        val teks = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = Color.rgb(25, 25, 25) }
        val asli = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9.5f; color = Color.rgb(120, 120, 120) }
        val lebar = (LEBAR - 2 * TEPI).toInt()
        var nomor = 0
        var page: PdfDocument.Page? = null
        var y = 0f
        fun halamanBaru() {
            page?.let { pdf.finishPage(it) }
            page = pdf.startPage(PdfDocument.PageInfo.Builder(LEBAR.toInt(), TINGGI.toInt(), ++nomor).create())
            y = TEPI
        }
        fun gambar(isi: String, paint: TextPaint, jarakBawah: Float) {
            val l = StaticLayout.Builder.obtain(isi, 0, isi.length, paint, lebar)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_LTR)
                .setLineSpacing(0f, 1.25f).build()
            var baris = 0
            while (baris < l.lineCount) {
                val ruang = TINGGI - TEPI - y
                var akhir = baris
                while (akhir < l.lineCount && l.getLineBottom(akhir) - l.getLineTop(baris) <= ruang) akhir++
                if (akhir == baris) {
                    if (y > TEPI) { halamanBaru(); continue }
                    akhir = baris + 1
                }
                val atas = l.getLineTop(baris).toFloat()
                val bawah = l.getLineBottom(akhir - 1).toFloat()
                val c: Canvas = page!!.canvas
                c.save()
                c.translate(TEPI, y - atas)
                c.clipRect(0f, atas, lebar.toFloat(), bawah)
                l.draw(c)
                c.restore()
                y += bawah - atas
                baris = akhir
                if (baris < l.lineCount) halamanBaru()
            }
            y += jarakBawah
        }
        val perHalaman = segmen.groupBy { it.halaman }
        for (h in 1..jumlahHalaman) {
            val isi = perHalaman[h] ?: continue
            halamanBaru()
            for (s in isi) {
                if (opsi.dwibahasa) gambar(s.asli, asli, 3f)
                gambar(terjemahan[s.id] ?: s.asli, teks, 9f)
            }
        }
        if (page == null) halamanBaru()
        page?.let { pdf.finishPage(it) }
        try {
            pdf.writeTo(out)
        } finally {
            pdf.close()
        }
    }

    companion object {
        private const val PENANDA = "\u0002"
        private const val LEBAR = 595f   // A4 in points
        private const val TINGGI = 842f
        private const val TEPI = 56f

        /** Rebuilds paragraphs from a page's lines, joining words broken with a hyphen. */
        fun paragrafDari(teksHalaman: String): List<String> {
            var bagian = teksHalaman.split(PENANDA).map { it.lines().filter { l -> l.isNotBlank() } }.filter { it.isNotEmpty() }
            // When PdfBox found no paragraph breaks, guess them: a short line ending a sentence ends a paragraph.
            if (bagian.size <= 1 && (bagian.firstOrNull()?.size ?: 0) > 3) {
                val baris = bagian.first()
                val panjang = baris.maxOf { it.trim().length }
                val hasil = ArrayList<List<String>>()
                var buf = ArrayList<String>()
                for (b in baris) {
                    buf += b
                    val t = b.trim()
                    if (t.isNotEmpty() && t.last() in ".!?:。！？\"”" && t.length < panjang * 0.8) { hasil += buf; buf = ArrayList() }
                }
                if (buf.isNotEmpty()) hasil += buf
                bagian = hasil
            }
            return bagian.map { gabung(it) }.filter { it.isNotBlank() }
        }

        private fun gabung(baris: List<String>): String {
            val sb = StringBuilder()
            for (b in baris.map { it.trim() }) {
                if (sb.isEmpty()) { sb.append(b); continue }
                val last = sb.last()
                when {
                    last == '-' && b.firstOrNull()?.isLowerCase() == true -> sb.setLength(sb.length - 1)
                    tanpaSpasi(last) || tanpaSpasi(b.first()) -> Unit
                    else -> sb.append(' ')
                }
                sb.append(b)
            }
            return sb.toString()
        }

        /** Chinese, Japanese and Thai don't put spaces between words. */
        private fun tanpaSpasi(c: Char): Boolean {
            val b = Character.UnicodeBlock.of(c)
            return b == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS || b == Character.UnicodeBlock.HIRAGANA ||
                b == Character.UnicodeBlock.KATAKANA || b == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION ||
                b == Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS || b == Character.UnicodeBlock.THAI
        }
    }
}
