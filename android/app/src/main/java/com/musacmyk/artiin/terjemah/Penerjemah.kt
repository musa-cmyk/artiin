package com.musacmyk.artiin.terjemah

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.musacmyk.artiin.lang.DaftarBahasa
import com.musacmyk.artiin.lang.PaketBahasa
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.text.BreakIterator
import java.util.Locale

class GalatTerjemah(pesan: String) : Exception(pesan)

/**
 * The translation engine behind the app. Today it is offline (ML Kit); an online engine can be
 * added later by implementing this interface, without touching the screens or document code.
 */
interface MesinTerjemah {
    suspend fun terjemahkan(teks: String, dari: String, ke: String): String
    fun tutup()
}

class MesinOffline : MesinTerjemah {
    private val penerjemah = HashMap<String, Translator>()
    private val siap = HashSet<String>()
    private val kunci = Mutex()

    private suspend fun ambil(dari: String, ke: String): Translator = kunci.withLock {
        val key = "$dari>$ke"
        val t = penerjemah.getOrPut(key) {
            Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(dari).setTargetLanguage(ke).build())
        }
        if (key !in siap) {
            // Both packs were chosen and downloaded by the user; this only fetches what ML Kit itself
            // still needs (e.g. its English bridge) and is a no-op when everything is on the phone.
            runCatching { t.downloadModelIfNeeded(DownloadConditions.Builder().build()).await() }
            siap += key
        }
        t
    }

    override suspend fun terjemahkan(teks: String, dari: String, ke: String): String {
        if (dari == ke || !teks.any { it.isLetter() }) return teks
        for (k in listOf(dari, ke)) {
            if (!PaketBahasa.terpasang(k)) throw GalatTerjemah("Paket bahasa ${DaftarBahasa.nama(k)} belum diunduh.")
        }
        val t = ambil(dari, ke)
        val lead = teks.takeWhile { it.isWhitespace() }
        val trail = teks.takeLastWhile { it.isWhitespace() }
        val inti = teks.trim()
        // ML Kit works best on sentence-sized input and may cut very long input, so long
        // paragraphs are translated sentence by sentence.
        val hasil = if (inti.length <= BATAS) terjemahSatu(t, inti)
        else {
            val bagian = ArrayList<String>()
            for (kalimat in potong(inti, dari)) bagian += terjemahSatu(t, kalimat)
            bagian.joinToString(if (tanpaSpasi(ke)) "" else " ")
        }
        return lead + hasil + trail
    }

    private suspend fun terjemahSatu(t: Translator, s: String): String {
        if (!s.any { it.isLetter() }) return s
        return try {
            t.translate(s).await()
        } catch (e: Exception) {
            throw GalatTerjemah("Penerjemah gagal: ${e.message ?: "kesalahan tidak diketahui"}")
        }
    }

    override fun tutup() {
        penerjemah.values.forEach { runCatching { it.close() } }
        penerjemah.clear()
        siap.clear()
    }

    companion object {
        private const val BATAS = 500

        private fun tanpaSpasi(kode: String) = kode in setOf("ja", "zh", "th")

        /** Splits into sentences, then hard-wraps anything still too long at a space. */
        fun potong(teks: String, kode: String): List<String> {
            val bi = BreakIterator.getSentenceInstance(Locale.forLanguageTag(kode))
            bi.setText(teks)
            val out = ArrayList<String>()
            var start = bi.first()
            var end = bi.next()
            val buf = StringBuilder()
            while (end != BreakIterator.DONE) {
                val s = teks.substring(start, end)
                if (buf.length + s.length > BATAS && buf.isNotEmpty()) { out += buf.toString().trim(); buf.clear() }
                buf.append(s)
                start = end
                end = bi.next()
            }
            if (buf.isNotBlank()) out += buf.toString().trim()
            return out.flatMap { s -> if (s.length <= BATAS * 2) listOf(s) else s.chunked(BATAS) }.filter { s -> s.isNotBlank() }
        }
    }
}

object DeteksiBahasa {
    private val client by lazy { LanguageIdentification.getClient() }

    /** ML Kit code of the most likely language, or null when unsure or not translatable. */
    suspend fun kenali(teks: String): String? {
        val contoh = teks.filter { !it.isDigit() }.take(1500).trim()
        if (contoh.length < 3) return null
        return runCatching { DaftarBahasa.normalisasi(client.identifyLanguage(contoh).await()) }.getOrNull()
    }
}
