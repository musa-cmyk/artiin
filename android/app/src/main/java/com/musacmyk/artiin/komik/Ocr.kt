package com.musacmyk.artiin.komik

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.musacmyk.artiin.terjemah.GalatTerjemah
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await

/** One piece of text on a page (usually a speech bubble), in the page bitmap's pixels. */
data class Kotak(
    val id: Int,
    val kiri: Float,
    val atas: Float,
    val kanan: Float,
    val bawah: Float,
    val asli: String,
    val terjemahan: String? = null,
    /** Off = leave this spot as it is (sound effects, signs the user wants to keep). */
    val aktif: Boolean = true,
    /** Average height of one text line (column width for vertical text), used to size the translation. */
    val tinggiBaris: Float = 0f,
) {
    val lebar get() = kanan - kiri
    val tinggi get() = bawah - atas
}

/** What was read from a page. [bahasa] is set when the script alone tells the language (Japanese, Korean, Chinese). */
data class HasilBaca(val kotak: List<Kotak>, val bahasa: String?)

/**
 * Reads text from pictures with ML Kit. The reading models are part of the app, so this works
 * offline and without Google Play services from the first use.
 */
object Ocr {
    private val klien = HashMap<Aksara, TextRecognizer>()

    fun aksara(dari: String): Aksara = when (dari) {
        "zh" -> Aksara.MANDARIN
        "ja" -> Aksara.JEPANG
        "ko" -> Aksara.KOREA
        "hi", "mr" -> Aksara.DEVANAGARI
        else -> Aksara.LATIN
    }

    /** Languages whose script these models cannot read at all. */
    fun tidakDidukung(dari: String?) = dari in setOf("ar", "fa", "he", "ur", "th", "ka", "el", "ru", "uk", "be", "bg", "mk", "bn", "gu", "kn", "ta", "te")

    @Synchronized
    private fun ambil(a: Aksara): TextRecognizer = klien.getOrPut(a) {
        when (a) {
            Aksara.LATIN -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            Aksara.MANDARIN -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
            Aksara.JEPANG -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
            Aksara.KOREA -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
            Aksara.DEVANAGARI -> TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        }
    }

    /**
     * All text pieces on a page. With [dari] null ("Deteksi otomatis") every script is tried and the
     * one that fits the page is used.
     */
    suspend fun baca(bmp: Bitmap, dari: String?): HasilBaca {
        if (dari != null) {
            val a = aksara(dari)
            return HasilBaca(SusunTeks.susun(bacaBlok(bmp, a), a), dari)
        }
        val semua = coroutineScope { Aksara.entries.map { a -> async { a to bacaBlok(bmp, a) } }.awaitAll() }.toMap()
        val a = SusunTeks.pilihAksara(semua.mapValues { (_, blok) -> blok.flatten().joinToString("\n") { it.teks } })
        return HasilBaca(SusunTeks.susun(semua.getValue(a), a), SusunTeks.bahasa(a))
    }

    /** Text blocks as lines. Very tall pages (webtoons) are read in overlapping strips. */
    internal suspend fun bacaBlok(bmp: Bitmap, a: Aksara): List<List<BarisTeks>> {
        val r = ambil(a)
        val tinggiPotong = maxOf(1600, bmp.width * 2)
        val tumpang = 240
        val hasil = ArrayList<List<BarisTeks>>()
        var y = 0
        while (y < bmp.height) {
            // A short remainder is read together with this strip.
            val h = if (bmp.height - y <= tinggiPotong + tumpang) bmp.height - y else tinggiPotong
            val potong = if (y == 0 && h == bmp.height) bmp else Bitmap.createBitmap(bmp, 0, y, bmp.width, h)
            val teks = try {
                r.process(InputImage.fromBitmap(potong, 0)).await()
            } catch (e: Exception) {
                throw GalatTerjemah("Pembaca teks gambar gagal: ${e.message ?: "kesalahan tidak diketahui"}")
            } finally {
                if (potong !== bmp) potong.recycle()
            }
            val akhir = y + h >= bmp.height
            for (b in teks.textBlocks) {
                val cy = b.boundingBox?.centerY() ?: continue
                // Keep a block from the strip where its centre is away from the edges, so blocks in
                // the overlap are not counted twice.
                if (y > 0 && cy < tumpang / 2) continue
                if (!akhir && cy >= h - tumpang / 2) continue
                hasil += b.lines.mapNotNull { l ->
                    l.boundingBox?.let { BarisTeks(it.left, it.top + y, it.right, it.bottom + y, l.text) }
                }
            }
            if (akhir) break
            y += h - tumpang
        }
        return hasil
    }
}
