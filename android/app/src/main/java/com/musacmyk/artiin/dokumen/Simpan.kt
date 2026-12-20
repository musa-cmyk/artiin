package com.musacmyk.artiin.dokumen

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.OutputStream

data class HasilSimpan(val uri: Uri, val nama: String, val mime: String, val subfolder: String? = null) {
    /** Where the user can find it, in plain words. */
    val lokasi get() = "Download/${Simpan.FOLDER}/" + (subfolder?.let { "$it/" } ?: "") + nama
}

/** Results go to Download/Artiin as new files; the original document is never changed. */
object Simpan {
    const val FOLDER = "Artiin"

    fun namaHasil(asli: String, bahasa: String, jenis: Jenis): String = namaHasil(asli, bahasa, jenis.ekstensi)

    fun namaHasil(asli: String, bahasa: String, ekstensi: String): String = "${aman(asli.substringBeforeLast('.'))} ($bahasa).$ekstensi"

    /** File-system safe name. */
    fun aman(nama: String) = nama.ifBlank { "dokumen" }.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80)

    /** Android 8–9 need the storage permission for this; newer versions don't. */
    val perluIzin get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q

    fun simpan(context: Context, nama: String, mime: String, tulis: (OutputStream) -> Unit, subfolder: String? = null): HasilSimpan {
        val relatif = FOLDER + (subfolder?.let { "/" + aman(it) } ?: "")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, nama)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + relatif)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw GalatDokumen("Tidak bisa membuat file di folder Download.")
            try {
                resolver.openOutputStream(uri)!!.use(tulis)
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
            // MediaStore may have renamed it ("… (1).pdf") when the name was taken.
            val akhir = runCatching {
                resolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull() ?: nama
            return HasilSimpan(uri, akhir, mime, subfolder?.let(::aman))
        }
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), relatif).apply { mkdirs() }
        var f = File(dir, nama)
        var i = 1
        while (f.exists()) f = File(dir, nama.substringBeforeLast('.') + " ($i)." + nama.substringAfterLast('.')).also { i++ }
        try {
            f.outputStream().use(tulis)
        } catch (e: Exception) {
            f.delete()
            throw e
        }
        MediaScannerConnection.scanFile(context, arrayOf(f.absolutePath), arrayOf(mime), null)
        return HasilSimpan(FileProvider.getUriForFile(context, context.packageName + ".files", f), f.name, mime, subfolder?.let(::aman))
    }

    fun buka(context: Context, h: HasilSimpan): Boolean = runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(h.uri, h.mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess

    fun bagikanBanyak(context: Context, hasil: List<HasilSimpan>) {
        if (hasil.size == 1) return bagikan(context, hasil.first())
        val send = Intent(Intent.ACTION_SEND_MULTIPLE).setType(hasil.first().mime)
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(hasil.map { it.uri }))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { context.startActivity(Intent.createChooser(send, "Bagikan hasil").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun bagikan(context: Context, h: HasilSimpan) {
        val send = Intent(Intent.ACTION_SEND).setType(h.mime).putExtra(Intent.EXTRA_STREAM, h.uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { context.startActivity(Intent.createChooser(send, "Bagikan hasil").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
