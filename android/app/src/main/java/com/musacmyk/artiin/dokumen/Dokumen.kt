package com.musacmyk.artiin.dokumen

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.OutputStream

class GalatDokumen(pesan: String) : Exception(pesan)

enum class Jenis(val label: String, val ekstensi: String, val mime: String) {
    TXT("Teks", "txt", "text/plain"),
    DOCX("Word", "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
    EPUB("EPUB", "epub", "application/epub+zip"),
    PDF("PDF", "pdf", "application/pdf"),
}

/** One translatable piece: a paragraph, heading, list item or table cell. [halaman] is 1-based for PDF, else 0. */
data class Segmen(val id: Int, val asli: String, val halaman: Int = 0)

data class OpsiSimpan(
    /** Original paragraph above each translation (TXT and PDF). */
    val dwibahasa: Boolean = false,
)

/**
 * A document read into segments. [tulis] always rebuilds from the original bytes, so the user can
 * edit translations in the preview and save again as often as they like. Segments without a
 * translation keep their original text.
 */
interface DokumenTerjemah {
    val nama: String
    val jenis: Jenis
    val segmen: List<Segmen>
    /** A short note about how the result will look, shown before translating. */
    val catatan: String?
    val bisaDwibahasa: Boolean get() = false
    fun tulis(out: OutputStream, terjemahan: Map<Int, String>, ke: String, opsi: OpsiSimpan)
}

object PembukaDokumen {
    private const val MAKS_BYTE = 60L * 1024 * 1024

    fun namaFile(context: Context, uri: Uri): String {
        val dariProvider = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        return dariProvider ?: uri.lastPathSegment?.substringAfterLast('/') ?: "dokumen"
    }

    fun jenisDari(nama: String, mime: String?): Jenis? {
        val ext = nama.substringAfterLast('.', "").lowercase()
        Jenis.entries.firstOrNull { it.ekstensi == ext }?.let { return it }
        if (ext == "text" || ext == "md" || ext == "srt") return Jenis.TXT
        return Jenis.entries.firstOrNull { it.mime == mime }
    }

    fun buka(context: Context, uri: Uri): DokumenTerjemah {
        val nama = namaFile(context, uri)
        if (nama.endsWith(".doc", true)) throw GalatDokumen("File .doc lama belum didukung. Simpan ulang sebagai .docx dari Word/WPS.")
        val jenis = jenisDari(nama, context.contentResolver.getType(uri))
            ?: throw GalatDokumen("Format \"$nama\" belum didukung. Pilih file PDF, DOCX, EPUB, atau TXT.")
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val buf = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(chunk)
                if (n < 0) break
                total += n
                if (total > MAKS_BYTE) throw GalatDokumen("File terlalu besar (lebih dari 60 MB).")
                buf.write(chunk, 0, n)
            }
            buf.toByteArray()
        } ?: throw GalatDokumen("File tidak bisa dibuka.")
        val dok = when (jenis) {
            Jenis.TXT -> DokumenTxt(nama, bytes)
            Jenis.DOCX -> DokumenDocx(nama, bytes)
            Jenis.EPUB -> DokumenEpub(nama, bytes)
            Jenis.PDF -> DokumenPdf(nama, bytes)
        }
        if (dok.segmen.isEmpty()) throw GalatDokumen(
            if (jenis == Jenis.PDF) "Tidak ada teks yang bisa dibaca di PDF ini. Kemungkinan PDF hasil scan (berupa gambar); " +
                "membaca teks dari gambar akan hadir di versi berikutnya."
            else "Tidak ada teks yang bisa diterjemahkan di file ini."
        )
        return dok
    }
}
