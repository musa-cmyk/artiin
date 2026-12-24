package com.musacmyk.artiin.komik

import android.content.Context
import android.net.Uri
import com.musacmyk.artiin.dokumen.HasilSimpan
import com.musacmyk.artiin.standar.Diagnostik
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class EntriKomik(
    val id: String,
    val nama: String,
    val dari: String?,
    val ke: String?,
    val total: Int,
    val selesai: Int,
    val waktu: Long,
    val format: JenisKomik?,
    val hasil: List<HasilSimpan>,
    val ukuran: Long,
) {
    val tuntas get() = total > 0 && selesai >= total
    val persen get() = if (total == 0) 0 else selesai * 100 / total
}

/**
 * Comics kept on the phone: the original pages plus every bubble read and translated so far, one
 * small file per page. A comic can be continued, corrected or saved again after the app was closed.
 */
object RiwayatKomik {
    private lateinit var dir: File
    private val _daftar = MutableStateFlow<List<EntriKomik>>(emptyList())
    val daftar: StateFlow<List<EntriKomik>> = _daftar

    @Synchronized
    fun init(context: Context) {
        if (::dir.isInitialized) return
        dir = File(context.filesDir, "riwayat_komik").apply { mkdirs() }
        // Comics that were opened but never translated leave no entry behind.
        dir.listFiles()?.filter { !File(it, META).exists() }?.forEach { it.deleteRecursively() }
        muat()
    }

    fun folder(id: String) = File(dir, id)
    fun idBaru() = System.currentTimeMillis().toString(36) + "-" + UUID.randomUUID().toString().take(6)
    fun tersimpan(id: String) = File(folder(id), META).exists()

    @Synchronized
    fun muat() {
        _daftar.value = (dir.listFiles() ?: emptyArray()).mapNotNull { f -> runCatching { baca(f) }.getOrNull() }
            .sortedByDescending { it.waktu }
    }

    private fun baca(f: File): EntriKomik? {
        val m = JSONObject(File(f, META).takeIf { it.exists() }?.readText() ?: return null)
        val h = m.optJSONArray("hasil") ?: JSONArray()
        return EntriKomik(
            id = f.name, nama = m.getString("nama"), dari = m.optString("dari").ifBlank { null }, ke = m.optString("ke").ifBlank { null },
            total = m.optInt("total"), selesai = f.list()?.count { it.startsWith("hal_") && it.endsWith(".json") } ?: 0,
            waktu = m.optLong("waktu"),
            format = JenisKomik.entries.firstOrNull { it.name == m.optString("format") },
            hasil = (0 until h.length()).map { h.getJSONObject(it) }.map {
                HasilSimpan(Uri.parse(it.getString("uri")), it.getString("nama"), it.getString("mime"), it.optString("sub").ifBlank { null })
            },
            ukuran = f.walkTopDown().filter { it.isFile }.sumOf { it.length() },
        )
    }

    /** Everything about the comic except its pages' text. */
    @Synchronized
    fun simpanMeta(id: String, s: StatusKomik) = aman {
        val hasil = JSONArray()
        s.hasil.forEach { hasil.put(JSONObject().put("uri", it.uri.toString()).put("nama", it.nama).put("mime", it.mime).put("sub", it.subfolder ?: "")) }
        tulis(File(folder(id), META), JSONObject()
            .put("nama", s.sumber?.nama ?: "Komik").put("total", s.total).put("dari", s.dari ?: "").put("ke", s.ke ?: "")
            .put("format", s.format?.name ?: "").put("waktu", System.currentTimeMillis()).put("hasil", hasil).toString())
        muat()
    }

    @Synchronized
    fun simpanHalaman(id: String, hal: Int, kotak: List<Kotak>) = aman {
        val a = JSONArray()
        for (k in kotak) a.put(JSONObject().put("id", k.id).put("l", k.kiri.toDouble()).put("t", k.atas.toDouble())
            .put("r", k.kanan.toDouble()).put("b", k.bawah.toDouble()).put("asli", k.asli)
            .put("terjemahan", k.terjemahan ?: JSONObject.NULL).put("aktif", k.aktif).put("baris", k.tinggiBaris.toDouble()))
        tulis(File(folder(id), "hal_$hal.json"), a.toString())
    }

    fun halaman(id: String): Map<Int, List<Kotak>> = (folder(id).listFiles() ?: emptyArray()).mapNotNull { f ->
        val hal = Regex("hal_(\\d+)\\.json").matchEntire(f.name)?.groupValues?.get(1)?.toInt() ?: return@mapNotNull null
        runCatching {
            val a = JSONArray(f.readText())
            hal to (0 until a.length()).map { a.getJSONObject(it) }.map {
                Kotak(it.getInt("id"), it.getDouble("l").toFloat(), it.getDouble("t").toFloat(), it.getDouble("r").toFloat(),
                    it.getDouble("b").toFloat(), it.getString("asli"), if (it.isNull("terjemahan")) null else it.getString("terjemahan"),
                    it.getBoolean("aktif"), it.getDouble("baris").toFloat())
            }
        }.getOrNull()
    }.toMap()

    /** Forgets the pages' text (the languages changed), keeping the original pages. */
    @Synchronized
    fun kosongkan(id: String) {
        folder(id).listFiles()?.filter { it.name.startsWith("hal_") }?.forEach { it.delete() }
    }

    @Synchronized
    fun hapus(id: String) {
        folder(id).deleteRecursively()
        muat()
    }

    private fun aman(blok: () -> Unit) {
        try { blok() } catch (e: Exception) { Diagnostik.log("RIWAYAT", "Progres komik gagal disimpan", e) }
    }

    private fun tulis(target: File, isi: String) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(isi)
        if (!tmp.renameTo(target)) { target.delete(); tmp.renameTo(target) }
    }

    private const val META = "meta.json"
}
