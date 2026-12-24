package com.musacmyk.artiin.komik

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.musacmyk.artiin.dokumen.GalatDokumen
import com.musacmyk.artiin.dokumen.PembukaDokumen
import org.json.JSONArray
import java.io.File
import java.util.zip.ZipFile

enum class JenisKomik(val label: String, val ekstensi: String, val mime: String) {
    GAMBAR("Gambar", "jpg", "image/jpeg"),
    CBZ("CBZ", "cbz", "application/vnd.comicbook+zip"),
    PDF("PDF", "pdf", "application/pdf"),
}

/**
 * Pages of a comic or a set of pictures. Everything is copied into the app first, so pages
 * can be read again later (previews, saving, Riwayat) without the original file.
 */
abstract class SumberKomik(val nama: String, val jenis: JenisKomik) {
    abstract val jumlah: Int
    /** Page [i] as a mutable bitmap no wider than [lebarMaks] pixels. */
    abstract fun muat(i: Int, lebarMaks: Int): Bitmap
    open fun tutup() {}
}

private class SumberGambar(nama: String, private val file: List<File>) : SumberKomik(nama, JenisKomik.GAMBAR) {
    override val jumlah get() = file.size
    override fun muat(i: Int, lebarMaks: Int): Bitmap = dekode(lebarMaks) { opts -> BitmapFactory.decodeFile(file[i].path, opts) }
}

private class SumberCbz(nama: String, private val file: File) : SumberKomik(nama, JenisKomik.CBZ) {
    private val zip = ZipFile(file)
    private val entri = zip.entries().toList().filter { !it.isDirectory && GAMBAR.any { e -> it.name.endsWith(e, true) } }
        .filterNot { it.name.startsWith("__MACOSX") }.sortedWith { a, b -> bandingAlami(a.name, b.name) }
    override val jumlah get() = entri.size
    override fun muat(i: Int, lebarMaks: Int): Bitmap = synchronized(zip) {
        val bytes = zip.getInputStream(entri[i]).use { it.readBytes() }
        dekode(lebarMaks) { opts -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) }
    }
    override fun tutup() {
        runCatching { zip.close() }
    }
}

private class SumberPdf(nama: String, file: File) : SumberKomik(nama, JenisKomik.PDF) {
    private val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(fd)
    override val jumlah get() = renderer.pageCount
    override fun muat(i: Int, lebarMaks: Int): Bitmap = synchronized(renderer) {
        renderer.openPage(i).use { p ->
            val w = minOf(lebarMaks, maxOf(p.width * 2, 1))
            val h = maxOf(1, (w.toLong() * p.height / p.width).toInt())
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.WHITE)
                p.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
        }
    }
    override fun tutup() {
        runCatching { renderer.close() }
        runCatching { fd.close() }
    }
}

private val GAMBAR = listOf(".jpg", ".jpeg", ".png", ".webp", ".bmp", ".gif")

/** "page2" before "page10". */
internal fun bandingAlami(a: String, b: String): Int {
    val re = Regex("\\d+|\\D+")
    val x = re.findAll(a.lowercase()).map { it.value }.toList()
    val y = re.findAll(b.lowercase()).map { it.value }.toList()
    for (i in 0 until minOf(x.size, y.size)) {
        val p = x[i]
        val q = y[i]
        val c = if (p[0].isDigit() && q[0].isDigit()) {
            val pn = p.trimStart('0')
            val qn = q.trimStart('0')
            if (pn.length != qn.length) pn.length.compareTo(qn.length) else pn.compareTo(qn)
        } else p.compareTo(q)
        if (c != 0) return c
    }
    return x.size - y.size
}

/** Decodes with subsampling, then scales to at most [lebarMaks] wide; always returns a mutable ARGB bitmap. */
private fun dekode(lebarMaks: Int, decode: (BitmapFactory.Options?) -> Bitmap?): Bitmap {
    val ukur = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    decode(ukur)
    if (ukur.outWidth <= 0) throw GalatDokumen("Gambar tidak bisa dibaca.")
    var sample = 1
    while (ukur.outWidth / (sample * 2) >= lebarMaks) sample *= 2
    val bmp = decode(BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 })
        ?: throw GalatDokumen("Gambar tidak bisa dibaca.")
    val hasil = if (bmp.width > lebarMaks) {
        Bitmap.createScaledBitmap(bmp, lebarMaks, (bmp.height.toLong() * lebarMaks / bmp.width).toInt().coerceAtLeast(1), true)
            .also { if (it !== bmp) bmp.recycle() }
    } else bmp
    if (hasil.isMutable && hasil.config == Bitmap.Config.ARGB_8888) return hasil
    val salin = Bitmap.createBitmap(hasil.width, hasil.height, Bitmap.Config.ARGB_8888)
    Canvas(salin).drawBitmap(hasil, 0f, 0f, null)
    hasil.recycle()
    return salin
}

object PembukaKomik {
    private const val NAMA = "nama.json"
    private const val MAKS_BYTE = 400L * 1024 * 1024

    /** Pictures (one or many), a CBZ, or a PDF (scanned book or comic). */
    fun buka(context: Context, uris: List<Uri>, dir: File): SumberKomik {
        dir.mkdirs()
        val nama = uris.map { PembukaDokumen.namaFile(context, it) }
        val ext = nama.map { it.substringAfterLast('.', "").lowercase() }
        var total = 0L
        uris.forEachIndexed { i, uri ->
            val f = File(dir, "%04d.%s".format(i, ext[i].ifBlank { "bin" }))
            (context.contentResolver.openInputStream(uri) ?: throw GalatDokumen("File tidak bisa dibuka.")).use { input ->
                f.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAKS_BYTE) throw GalatDokumen("File terlalu besar (lebih dari 400 MB).")
                        out.write(buf, 0, n)
                    }
                }
            }
        }
        File(dir, NAMA).writeText(JSONArray(nama).toString())
        return dariFolder(dir)
    }

    /** Opens pages copied earlier by [buka]. */
    fun dariFolder(dir: File): SumberKomik {
        val nama = JSONArray(File(dir, NAMA).readText()).let { a -> (0 until a.length()).map { a.getString(it) } }
        val ext = nama.map { it.substringAfterLast('.', "").lowercase() }
        val salin = nama.indices.map { i -> File(dir, "%04d.%s".format(i, ext[i].ifBlank { "bin" })) }
        if (nama.size == 1 && ext[0] in setOf("cbz", "zip")) {
            val s = SumberCbz(nama[0], salin[0])
            if (s.jumlah == 0) throw GalatDokumen("Tidak ada gambar di dalam file ini.")
            return s
        }
        if (nama.size == 1 && ext[0] == "pdf") return try {
            SumberPdf(nama[0], salin[0])
        } catch (e: SecurityException) {
            throw GalatDokumen("PDF ini dikunci kata sandi.")
        } catch (e: Exception) {
            throw GalatDokumen("PDF ini rusak atau tidak bisa dibaca.")
        }
        val gambar = salin.indices.filter { ".${ext[it]}" in GAMBAR }
        if (gambar.isEmpty()) throw GalatDokumen("Pilih gambar (JPG, PNG, WEBP), satu file CBZ, atau satu file PDF.")
        val urut = gambar.sortedWith { a, b -> bandingAlami(nama[a], nama[b]) }
        val judul = if (urut.size == 1) nama[urut[0]] else nama[urut[0]].substringBeforeLast('.') + " (+${urut.size - 1})"
        return SumberGambar(judul, urut.map { salin[it] })
    }
}
