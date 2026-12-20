package com.musacmyk.artiin.komik

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.musacmyk.artiin.terjemah.GalatTerjemah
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
    /** Average height of one text line, used to size the translation. */
    val tinggiBaris: Float = 0f,
) {
    val lebar get() = kanan - kiri
    val tinggi get() = bawah - atas
}

/**
 * Reads text from pictures with ML Kit through Google Play services. The script model is chosen from
 * the source language; models are fetched by Play services the first time they are needed.
 */
object Ocr {
    private val klien = HashMap<String, TextRecognizer>()

    enum class Aksara(val label: String) { LATIN("Latin"), MANDARIN("Mandarin"), JEPANG("Jepang"), KOREA("Korea"), DEVANAGARI("Devanagari") }

    fun aksara(dari: String?): Aksara = when (dari) {
        "zh" -> Aksara.MANDARIN
        "ja" -> Aksara.JEPANG
        "ko" -> Aksara.KOREA
        "hi", "mr" -> Aksara.DEVANAGARI
        else -> Aksara.LATIN
    }

    /** Languages whose script these models cannot read at all. */
    fun tidakDidukung(dari: String?) = dari in setOf("ar", "fa", "he", "ur", "th", "ka", "el", "ru", "uk", "be", "bg", "mk", "bn", "gu", "kn", "ta", "te")

    @Synchronized
    private fun ambil(a: Aksara): TextRecognizer = klien.getOrPut(a.name) {
        when (a) {
            Aksara.LATIN -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            Aksara.MANDARIN -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
            Aksara.JEPANG -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
            Aksara.KOREA -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
            Aksara.DEVANAGARI -> TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        }
    }

    /** Makes sure Play services has the reading model for this script (downloads it once). */
    suspend fun siapkan(context: Context, dari: String?) {
        val r = ambil(aksara(dari))
        val client = ModuleInstall.getClient(context)
        try {
            if (client.areModulesAvailable(r).await().areModulesAvailable()) return
            client.installModules(ModuleInstallRequest.newBuilder().addApi(r).build()).await()
        } catch (e: Exception) {
            throw GalatTerjemah("Model pembaca teks gambar belum bisa diunduh lewat Google Play Services. " +
                "Pastikan tersambung ke internet dan Google Play Services aktif, lalu coba lagi.")
        }
    }

    /** All text pieces on a page. Very tall pages (webtoons) are read in overlapping strips. */
    suspend fun baca(bmp: Bitmap, dari: String?): List<Kotak> {
        val r = ambil(aksara(dari))
        val tinggiPotong = maxOf(1600, bmp.width * 2)
        val tumpang = 240
        val mentah = ArrayList<Pair<Rect, List<String>>>()
        var y = 0
        while (y < bmp.height) {
            val h = minOf(tinggiPotong, bmp.height - y)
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
                val box = b.boundingBox ?: continue
                val cy = box.centerY()
                // Keep a block from the strip where its centre is away from the edges, so blocks in
                // the overlap are not counted twice.
                if (y > 0 && cy < tumpang / 2) continue
                if (!akhir && cy > h - tumpang / 2) continue
                box.offset(0, y)
                mentah += box to b.lines.map { it.text }
            }
            if (akhir) break
            y += h - tumpang
        }
        return gabung(mentah, dari)
    }

    /** Merges pieces of one bubble that the reader split, drops noise, and orders them for reading. */
    private fun gabung(mentah: List<Pair<Rect, List<String>>>, dari: String?): List<Kotak> {
        data class B(var r: Rect, val baris: MutableList<String>, var jumlahBaris: Int)
        val list = mentah.map { (r, l) -> B(Rect(r), l.toMutableList(), maxOf(1, l.size)) }.toMutableList()
        var berubah = true
        while (berubah) {
            berubah = false
            loop@ for (i in list.indices) for (j in i + 1 until list.size) {
                val a = list[i]; val b = list[j]
                val tb = minOf(a.r.height() / a.jumlahBaris, b.r.height() / b.jumlahBaris).coerceAtLeast(8)
                val jarakY = maxOf(0, maxOf(a.r.top, b.r.top) - minOf(a.r.bottom, b.r.bottom))
                val tumpangX = minOf(a.r.right, b.r.right) - maxOf(a.r.left, b.r.left)
                val sempit = minOf(a.r.width(), b.r.width()).coerceAtLeast(1)
                if (jarakY <= tb * 0.8 && tumpangX > sempit * 0.3) {
                    val atasDulu = a.r.top <= b.r.top
                    val gabungan = if (atasDulu) a.baris + b.baris else b.baris + a.baris
                    a.r.union(b.r)
                    a.baris.clear(); a.baris.addAll(gabungan)
                    a.jumlahBaris += b.jumlahBaris
                    list.removeAt(j)
                    berubah = true
                    break@loop
                }
            }
        }
        val kananKeKiri = dari == "ja"
        val cjk = dari in setOf("ja", "zh")
        return list.map { b -> Triple(b, gabungBaris(b.baris, cjk), b.r.height().toFloat() / b.jumlahBaris) }
            .filter { (_, t, _) -> t.count { it.isLetter() } >= 2 }
            .sortedWith(compareBy<Triple<B, String, Float>> { it.first.r.top / 60 }
                .thenBy { if (kananKeKiri) -it.first.r.right else it.first.r.left })
            .mapIndexed { i, (b, t, tinggi) ->
                Kotak(i + 1, b.r.left.toFloat(), b.r.top.toFloat(), b.r.right.toFloat(), b.r.bottom.toFloat(), t, tinggiBaris = tinggi)
            }
    }

    private fun gabungBaris(baris: List<String>, cjk: Boolean): String {
        val sb = StringBuilder()
        for (l in baris.map { it.trim() }.filter { it.isNotEmpty() }) {
            if (sb.isNotEmpty()) {
                if (sb.last() == '-' && l.first().isLetter()) sb.setLength(sb.length - 1) else if (!cjk) sb.append(' ')
            }
            sb.append(l)
        }
        return rapikanKapital(sb.toString())
    }

    /** Comics often use ALL CAPS, which translates badly: turn it into normal sentence case. */
    private fun rapikanKapital(t: String): String {
        val huruf = t.filter { it.isLetter() }
        if (huruf.length < 4 || huruf.count { it.isUpperCase() } < huruf.length * 0.8) return t
        val sb = StringBuilder(t.lowercase())
        var awal = true
        for (i in sb.indices) {
            val c = sb[i]
            if (awal && c.isLetter()) { sb.setCharAt(i, c.uppercaseChar()); awal = false }
            if (c in ".!?") awal = true
        }
        return Regex("(?<![\\p{L}])i(?=[\\s'’,.!?]|$)").replace(sb.toString(), "I")
    }
}
