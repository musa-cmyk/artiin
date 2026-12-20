package com.musacmyk.artiin.lang

import com.google.mlkit.nl.translate.TranslateLanguage
import java.util.Locale

/** A language ML Kit can translate offline. [kode] is ML Kit's BCP-47 code ("id", "ar", "zh", …). */
data class Bahasa(val kode: String, val nama: String) {
    val rtl: Boolean get() = kode in RTL
    companion object {
        private val RTL = setOf("ar", "fa", "he", "ur")
    }
}

object DaftarBahasa {
    /** Indonesian names; anything ML Kit adds later falls back to the system's name for it. */
    private val NAMA = mapOf(
        "af" to "Afrikaans", "ar" to "Arab", "be" to "Belarus", "bg" to "Bulgaria", "bn" to "Bengali",
        "ca" to "Katalan", "cs" to "Ceko", "cy" to "Wales", "da" to "Denmark", "de" to "Jerman",
        "el" to "Yunani", "en" to "Inggris", "eo" to "Esperanto", "es" to "Spanyol", "et" to "Estonia",
        "fa" to "Persia", "fi" to "Finlandia", "fr" to "Prancis", "ga" to "Irlandia", "gl" to "Galisia",
        "gu" to "Gujarati", "he" to "Ibrani", "hi" to "Hindi", "hr" to "Kroasia", "ht" to "Kreol Haiti",
        "hu" to "Hungaria", "id" to "Indonesia", "is" to "Islandia", "it" to "Italia", "ja" to "Jepang",
        "ka" to "Georgia", "kn" to "Kannada", "ko" to "Korea", "lt" to "Lituania", "lv" to "Latvia",
        "mk" to "Makedonia", "mr" to "Marathi", "ms" to "Melayu", "mt" to "Malta", "nl" to "Belanda",
        "no" to "Norwegia", "pl" to "Polandia", "pt" to "Portugis", "ro" to "Rumania", "ru" to "Rusia",
        "sk" to "Slovakia", "sl" to "Slovenia", "sq" to "Albania", "sv" to "Swedia", "sw" to "Swahili",
        "ta" to "Tamil", "te" to "Telugu", "th" to "Thai", "tl" to "Tagalog", "tr" to "Turki",
        "uk" to "Ukraina", "ur" to "Urdu", "vi" to "Vietnam", "zh" to "Mandarin",
    )

    /** Shown first in pickers. */
    val POPULER = listOf("id", "en", "ar", "ja", "ko", "zh", "ms")

    val semua: List<Bahasa> by lazy {
        TranslateLanguage.getAllLanguages().map { Bahasa(it, nama(it)) }.sortedBy { it.nama }
    }

    fun nama(kode: String): String = NAMA[kode]
        ?: Locale.forLanguageTag(kode).getDisplayLanguage(Locale("id")).replaceFirstChar { it.uppercase() }.ifBlank { kode }

    fun cari(kode: String?): Bahasa? = kode?.let { k -> semua.firstOrNull { it.kode == k } }

    /** Language ID codes → ML Kit codes ("iw" → "he", "in" → "id"); null when ML Kit can't translate it. */
    fun normalisasi(kode: String?): String? {
        val k = when (val base = kode?.substringBefore('-')?.lowercase()) {
            null, "", "und" -> return null
            "iw" -> "he"
            "in" -> "id"
            "nb", "nn" -> "no"
            "fil" -> "tl"
            else -> base
        }
        return TranslateLanguage.fromLanguageTag(k)
    }
}
