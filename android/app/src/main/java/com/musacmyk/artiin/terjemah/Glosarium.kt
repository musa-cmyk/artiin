package com.musacmyk.artiin.terjemah

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * One glossary rule. [ganti] empty = keep [istilah] as it is (names, religious terms);
 * [ke] empty = for every target language, else only for that one.
 */
data class EntriGlosarium(val istilah: String, val ganti: String, val ke: String = "") {
    val tetap get() = ganti.isBlank()
}

/**
 * Terms the machine must not translate freely. Before translating, each term is swapped for a
 * placeholder the engine leaves alone; afterwards the placeholder becomes the chosen wording.
 */
object Glosarium {
    private lateinit var prefs: SharedPreferences
    private val _daftar = MutableStateFlow<List<EntriGlosarium>>(emptyList())
    val daftar: StateFlow<List<EntriGlosarium>> = _daftar

    @Synchronized
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.getSharedPreferences("glosarium", Context.MODE_PRIVATE)
        _daftar.value = runCatching {
            val a = JSONArray(prefs.getString("daftar", "[]"))
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                EntriGlosarium(o.getString("istilah"), o.optString("ganti"), o.optString("ke"))
            }
        }.getOrDefault(emptyList())
    }

    fun tambah(e: EntriGlosarium) {
        if (e.istilah.isBlank()) return
        simpan(_daftar.value.filterNot { it.istilah.equals(e.istilah.trim(), true) && it.ke == e.ke } +
            e.copy(istilah = e.istilah.trim(), ganti = e.ganti.trim()))
    }

    fun hapus(e: EntriGlosarium) = simpan(_daftar.value - e)

    private fun simpan(list: List<EntriGlosarium>) {
        val sorted = list.sortedBy { it.istilah.lowercase() }
        _daftar.value = sorted
        val a = JSONArray()
        sorted.forEach { a.put(JSONObject().put("istilah", it.istilah).put("ganti", it.ganti).put("ke", it.ke)) }
        prefs.edit().putString("daftar", a.toString()).apply()
    }

    /** Translates [teks] with the glossary applied. */
    suspend fun terjemahkan(mesin: MesinTerjemah, teks: String, dari: String, ke: String): String {
        val aturan = _daftar.value.filter { it.ke.isEmpty() || it.ke == ke }
            .sortedByDescending { it.istilah.length } // longer terms first ("New York City" before "New York")
        if (aturan.isEmpty()) return mesin.terjemahkan(teks, dari, ke)
        val dipakai = ArrayList<EntriGlosarium>()
        var sumber = teks
        for (e in aturan) {
            val pola = pola(e.istilah, dari)
            if (!pola.containsMatchIn(sumber)) continue
            sumber = pola.replace(sumber, penanda(dipakai.size))
            dipakai += e
        }
        if (dipakai.isEmpty()) return mesin.terjemahkan(teks, dari, ke)
        var hasil = mesin.terjemahkan(sumber, dari, ke)
        dipakai.forEachIndexed { i, e ->
            // The engine may change the placeholder's case or put spaces in it.
            val p = Regex(penanda(i).toCharArray().joinToString("\\s*"), RegexOption.IGNORE_CASE)
            hasil = p.replace(hasil, Regex.escapeReplacement(if (e.tetap) e.istilah else e.ganti))
        }
        return hasil
    }

    /** A made-up word engines copy unchanged: "Zqx" + index letters + "Qz". */
    private fun penanda(i: Int) = "Zqx" + ('a' + i % 26) + ('a' + i / 26 % 26) + "Qz"

    /** Whole words for languages with spaces; plain matching for Chinese, Japanese and Thai. */
    private fun pola(istilah: String, dari: String): Regex {
        val inti = Regex.escape(istilah)
        val batas = dari !in setOf("ja", "zh", "th")
        return Regex(if (batas) "(?<![\\p{L}\\p{N}])$inti(?![\\p{L}\\p{N}])" else inti, RegexOption.IGNORE_CASE)
    }
}
