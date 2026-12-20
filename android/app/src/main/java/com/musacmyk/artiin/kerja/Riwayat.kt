package com.musacmyk.artiin.kerja

import android.content.Context
import android.net.Uri
import com.musacmyk.artiin.dokumen.HasilSimpan
import com.musacmyk.artiin.dokumen.Jenis
import com.musacmyk.artiin.standar.Diagnostik
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class EntriRiwayat(
    val id: String,
    val nama: String,
    val jenis: Jenis,
    val dari: String?,
    val ke: String?,
    val total: Int,
    val selesai: Int,
    val waktu: Long,
    val hasil: HasilSimpan?,
    val format: Jenis?,
    val ukuran: Long,
) {
    val tuntas get() = total > 0 && selesai >= total
    val persen get() = if (total == 0) 0 else selesai * 100 / total
}

/**
 * Every translated document is kept on the phone (a copy of the original plus the translations so
 * far), so a long job survives the app being closed and can be continued, corrected or saved again
 * later. Everything stays in the app's private storage until the user deletes it.
 */
object Riwayat {
    private lateinit var dir: File
    private val _daftar = MutableStateFlow<List<EntriRiwayat>>(emptyList())
    val daftar: StateFlow<List<EntriRiwayat>> = _daftar

    @Synchronized
    fun init(context: Context) {
        if (::dir.isInitialized) return
        dir = File(context.filesDir, "riwayat").apply { mkdirs() }
        muat()
    }

    private fun folder(id: String) = File(dir, id)

    @Synchronized
    fun muat() {
        if (!::dir.isInitialized) return
        _daftar.value = (dir.listFiles() ?: emptyArray()).mapNotNull { f -> runCatching { baca(f) }.getOrNull() }
            .sortedByDescending { it.waktu }
    }

    private fun baca(f: File): EntriRiwayat? {
        val m = File(f, "meta.json").takeIf { it.exists() }?.readText()?.let(::JSONObject) ?: return null
        val hasil = m.optString("hasilUri").takeIf { it.isNotBlank() }?.let {
            HasilSimpan(Uri.parse(it), m.optString("hasilNama"), m.optString("hasilMime"))
        }
        return EntriRiwayat(
            id = f.name, nama = m.getString("nama"), jenis = Jenis.valueOf(m.getString("jenis")),
            dari = m.optString("dari").ifBlank { null }, ke = m.optString("ke").ifBlank { null },
            total = m.optInt("total"), selesai = m.optInt("selesai"), waktu = m.optLong("waktu"), hasil = hasil,
            format = m.optString("format").ifBlank { null }?.let { runCatching { Jenis.valueOf(it) }.getOrNull() },
            ukuran = f.listFiles()?.sumOf { it.length() } ?: 0L,
        )
    }

    /** Keeps a private copy of the original; returns the new entry's id. */
    @Synchronized
    fun baru(nama: String, jenis: Jenis, bytes: ByteArray, total: Int): String {
        val id = System.currentTimeMillis().toString(36) + "-" + UUID.randomUUID().toString().take(6)
        val f = folder(id).apply { mkdirs() }
        File(f, "asli.bin").writeBytes(bytes)
        tulisMeta(f, JSONObject().put("nama", nama).put("jenis", jenis.name).put("total", total).put("waktu", System.currentTimeMillis()))
        muat()
        return id
    }

    @Synchronized
    fun simpan(
        id: String, dari: String?, ke: String?, terjemahan: Map<Int, String>, hasil: HasilSimpan?, format: Jenis?,
    ) {
        val f = folder(id)
        val metaFile = File(f, "meta.json")
        if (!metaFile.exists()) return
        try {
            val t = JSONObject()
            for ((k, v) in terjemahan) t.put(k.toString(), v)
            tulisAtomik(File(f, "terjemahan.json"), t.toString())
            val m = JSONObject(metaFile.readText())
                .put("dari", dari ?: "").put("ke", ke ?: "").put("selesai", terjemahan.size)
                .put("waktu", System.currentTimeMillis()).put("format", format?.name ?: "")
                .put("hasilUri", hasil?.uri?.toString() ?: "").put("hasilNama", hasil?.nama ?: "").put("hasilMime", hasil?.mime ?: "")
            tulisMeta(f, m)
            muat()
        } catch (e: Exception) {
            Diagnostik.log("RIWAYAT", "Progres gagal disimpan", e)
        }
    }

    fun asli(id: String): ByteArray = File(folder(id), "asli.bin").readBytes()

    fun terjemahan(id: String): Map<Int, String> {
        val f = File(folder(id), "terjemahan.json").takeIf { it.exists() } ?: return emptyMap()
        val o = runCatching { JSONObject(f.readText()) }.getOrNull() ?: return emptyMap()
        val out = HashMap<Int, String>()
        for (k in o.keys()) k.toIntOrNull()?.let { out[it] = o.getString(k) }
        return out
    }

    @Synchronized
    fun hapus(id: String) {
        folder(id).deleteRecursively()
        muat()
    }

    private fun tulisMeta(f: File, m: JSONObject) = tulisAtomik(File(f, "meta.json"), m.toString())

    /** Write to a temp file first so a crash mid-write never leaves a broken file. */
    private fun tulisAtomik(target: File, isi: String) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(isi)
        if (!tmp.renameTo(target)) { target.delete(); tmp.renameTo(target) }
    }
}
