package com.musacmyk.artiin.web

import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.URLUtil
import androidx.core.content.FileProvider
import com.musacmyk.artiin.standar.Diagnostik
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder

data class StatusUnduh(
    val url: String? = null,
    val berjalan: Boolean = false,
    val diterima: Long = 0,
    val total: Long = -1,
    val galat: String? = null,
)

/** Where a finished download should go. */
sealed interface TujuanUnduh {
    data class Dokumen(val uri: Uri) : TujuanUnduh
    data class Komik(val uri: Uri) : TujuanUnduh
    /** The link is a web page, not a file: open it in the browser tab. */
    data class Halaman(val url: String) : TujuanUnduh
}

/**
 * Fetches a file from a link (direct links, public Google Drive / Docs / Dropbox links) into the
 * app's cache, then hands it to the document or comic tab like a picked file.
 */
object Unduhan {
    private const val MAKS = 400L * 1024 * 1024
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(StatusUnduh())
    val state: StateFlow<StatusUnduh> = _state
    private var job: Job? = null

    /** The link inside a shared text, if the text is (almost) only a link. */
    fun linkDari(teks: String): String? {
        val t = teks.trim()
        val m = Regex("https?://\\S+").find(t) ?: return null
        return if (t.length - m.value.length <= 60) m.value.trimEnd('.', ',', ')', '"', '\'') else null
    }

    fun unduh(context: Context, link: String, selesai: (TujuanUnduh) -> Unit) {
        job?.cancel()
        val url = normal(link.trim())
        _state.value = StatusUnduh(url = url, berjalan = true)
        val app = context.applicationContext
        job = scope.launch {
            try {
                val tujuan = ambil(app, url)
                _state.value = StatusUnduh()
                withContext(Dispatchers.Main) { selesai(tujuan) }
            } catch (e: CancellationException) {
                _state.value = StatusUnduh()
                throw e
            } catch (e: Exception) {
                Diagnostik.log("UNDUH", "Gagal mengunduh: ${e.javaClass.simpleName} ${e.message}")
                _state.value = StatusUnduh(url = url, galat = e.message?.takeIf { e is GalatUnduh }
                    ?: "Link tidak bisa diunduh. Periksa koneksi internet dan pastikan link bisa dibuka tanpa login.")
            }
        }
    }

    fun batal() {
        job?.cancel()
        _state.value = StatusUnduh()
    }

    fun tutupGalat() { _state.value = StatusUnduh() }

    private class GalatUnduh(pesan: String) : Exception(pesan)

    /** Turns share/view links of common hosts into direct download links. */
    fun normal(link: String): String {
        val u = if (!link.startsWith("http://") && !link.startsWith("https://")) "https://$link" else link
        Regex("drive\\.google\\.com/(?:file/d/|open\\?id=|uc\\?(?:export=download&)?id=)([\\w-]+)").find(u)?.let {
            return "https://drive.usercontent.google.com/download?id=${it.groupValues[1]}&export=download&confirm=t"
        }
        Regex("docs\\.google\\.com/document/d/([\\w-]+)").find(u)?.let {
            return "https://docs.google.com/document/d/${it.groupValues[1]}/export?format=docx"
        }
        Regex("docs\\.google\\.com/presentation/d/([\\w-]+)").find(u)?.let {
            return "https://docs.google.com/presentation/d/${it.groupValues[1]}/export/pdf"
        }
        if (u.contains("dropbox.com/") && !u.contains("dl=1")) {
            return u.replace("dl=0", "dl=1").let { if (it.contains("dl=1")) it else it + (if (it.contains('?')) "&" else "?") + "dl=1" }
        }
        return u
    }

    private suspend fun ambil(context: Context, awal: String): TujuanUnduh {
        var url = awal
        fun buka(u: String) = (URL(u).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", UA)
            CookieManager.getInstance().getCookie(u)?.let { setRequestProperty("Cookie", it) }
        }
        var conn = buka(url)
        var lompat = 0
        while (true) {
            val kode = conn.responseCode
            if (kode in 300..399 && lompat < 8) {
                val ke = conn.getHeaderField("Location") ?: break
                url = URL(URL(url), ke).toString()
                conn.disconnect()
                conn = buka(url)
                lompat++
                continue
            }
            if (kode == 401 || kode == 403) throw GalatUnduh("File ini butuh login atau tidak dibagikan untuk umum.")
            if (kode == 404) throw GalatUnduh("File tidak ditemukan (404). Periksa linknya.")
            if (kode !in 200..299) throw GalatUnduh("Server menolak (kode $kode).")
            break
        }
        try {
            val tipe = conn.contentType?.substringBefore(';')?.trim()?.lowercase() ?: ""
            val disp = conn.getHeaderField("Content-Disposition")
            var nama = namaDari(disp, url, tipe)
            if (tipe == "text/html" && !nama.endsWith(".html")) {
                // A web page (or a Drive "can't scan for viruses" page that needs a login): open it in the browser.
                return TujuanUnduh.Halaman(awal)
            }
            val total = conn.contentLengthLong
            if (total > MAKS) throw GalatUnduh("File terlalu besar (lebih dari 400 MB).")
            _state.value = _state.value.copy(total = total)
            val dir = File(context.cacheDir, "unduhan").apply { deleteRecursively(); mkdirs() }
            nama = nama.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(120)
            val f = File(dir, nama)
            conn.inputStream.use { input ->
                f.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var n0 = 0L
                    var lapor = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        n0 += n
                        if (n0 > MAKS) throw GalatUnduh("File terlalu besar (lebih dari 400 MB).")
                        out.write(buf, 0, n)
                        if (n0 - lapor > 256 * 1024) { lapor = n0; _state.value = _state.value.copy(diterima = n0) }
                    }
                }
            }
            val uri = FileProvider.getUriForFile(context, context.packageName + ".files", f)
            val ext = nama.substringAfterLast('.', "").lowercase()
            return if (tipe.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "cbz") || tipe.contains("comicbook"))
                TujuanUnduh.Komik(uri) else TujuanUnduh.Dokumen(uri)
        } finally {
            conn.disconnect()
        }
    }

    /** File name from Content-Disposition, else from the URL; adds an extension from the content type. */
    private fun namaDari(disp: String?, url: String, tipe: String): String {
        var nama = disp?.let { d ->
            Regex("filename\\*=(?:UTF-8'')?([^;]+)", RegexOption.IGNORE_CASE).find(d)?.groupValues?.get(1)
                ?.let { runCatching { URLDecoder.decode(it.trim('"'), "UTF-8") }.getOrNull() }
                ?: Regex("filename=\"?([^\";]+)\"?", RegexOption.IGNORE_CASE).find(d)?.groupValues?.get(1)
        } ?: URLUtil.guessFileName(url, disp, tipe)
        nama = nama.trim().ifBlank { "unduhan" }
        val ext = when (tipe) {
            "application/pdf" -> "pdf"
            "application/epub+zip" -> "epub"
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
            "text/plain" -> "txt"
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "application/vnd.comicbook+zip", "application/x-cbz" -> "cbz"
            else -> null
        }
        val punya = nama.substringAfterLast('.', "").lowercase()
        if (ext != null && punya != ext && !(ext == "jpg" && punya == "jpeg")) nama = nama.removeSuffix(".bin") + ".$ext"
        return nama
    }

    const val UA = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"
}
