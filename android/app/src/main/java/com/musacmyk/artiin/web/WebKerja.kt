package com.musacmyk.artiin.web

import android.annotation.SuppressLint
import android.content.Context
import android.content.MutableContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import com.musacmyk.artiin.kerja.Mesin
import com.musacmyk.artiin.komik.Ocr
import com.musacmyk.artiin.komik.PenataTeks
import com.musacmyk.artiin.lang.DaftarBahasa
import com.musacmyk.artiin.lang.PaketBahasa
import com.musacmyk.artiin.standar.Diagnostik
import com.musacmyk.artiin.standar.Standar
import com.musacmyk.artiin.terjemah.DeteksiBahasa
import com.musacmyk.artiin.terjemah.GalatTerjemah
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class StatusWeb(
    val url: String = "",
    val judul: String = "",
    val muat: Int = 100,
    val bisaMundur: Boolean = false,
    val berjalan: Boolean = false,
    val tahap: String? = null,
    val galat: String? = null,
    val perluPaket: String? = null,
    val dari: String? = null,
    /** "terjemahan" or "asli": what the page currently shows. */
    val tampil: String = "terjemahan",
    val teksSelesai: Int = 0,
    val gambarSelesai: Int = 0,
    val gambarGagal: Int = 0,
)

/**
 * The in-app browser. One WebView lives here (not in the screen) so the page survives switching
 * tabs. Text is translated in place; comic pictures are fetched, read, translated and served back
 * to the page from the app's cache under a private address.
 */
@SuppressLint("SetJavaScriptEnabled")
object WebKerja {
    private const val HOST = "https://artiin.invalid/"
    private const val MAKS_GAMBAR = 40 * 1024 * 1024
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _minta = MutableStateFlow<String?>(null)
    /** A file link the page wants to download; the screen hands it to Unduhan and clears it. */
    val mintaUnduh: StateFlow<String?> = _minta
    fun selesaiMinta() { _minta.value = null }
    private val _state = MutableStateFlow(StatusWeb())
    val state: StateFlow<StatusWeb> = _state
    private var wrapper: MutableContextWrapper? = null
    private var web: WebView? = null
    /** Read once on the main thread: WebView settings may not be touched from the download threads. */
    @Volatile private var agen = Unduhan.UA
    private var job: Job? = null
    /** Not View.post: that waits until the tab is on screen again, and results would hang while another tab is open. */
    private val utama = Handler(Looper.getMainLooper())
    private var sesi = 0
    private lateinit var dir: File
    private var ke = "id"
    private var dariPilihan: String? = null
    private val terjemahanTeks = HashMap<String, String>()
    /** Original picture files of this page, in order, for "Buka di tab Komik". */
    private val asliGambar = ArrayList<File>()

    fun webView(context: Context): WebView {
        val w = web
        if (w != null) {
            wrapper?.baseContext = context
            return w
        }
        dir = File(context.applicationContext.cacheDir, "web").apply { deleteRecursively(); mkdirs() }
        val wr = MutableContextWrapper(context)
        wrapper = wr
        return WebView(wr).apply {
            settings.javaScriptEnabled = true
            agen = settings.userAgentString
            settings.domStorageEnabled = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            // A link to a file (PDF, EPUB, picture…) goes to the downloader, then to the right tab.
            setDownloadListener { url, _, _, _, _ -> _minta.value = url }
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                    halamanBaru()
                    _state.update { it.copy(url = url, bisaMundur = view.canGoBack()) }
                }

                override fun onPageFinished(view: WebView, url: String) {
                    _state.update { it.copy(url = url, judul = view.title ?: "", bisaMundur = view.canGoBack()) }
                }

                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                    val u = request.url.toString()
                    if (!u.startsWith(HOST)) return null
                    val f = File(dir, u.removePrefix(HOST).substringAfterLast('/'))
                    return if (f.exists()) WebResourceResponse("image/jpeg", null, f.inputStream()) else null
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, p: Int) { _state.update { it.copy(muat = p) } }
                override fun onReceivedTitle(view: WebView, title: String?) { _state.update { it.copy(judul = title ?: "") } }
            }
            web = this
        }
    }

    fun buka(input: String) {
        val t = input.trim()
        if (t.isEmpty()) return
        val url = when {
            t.startsWith("http://") || t.startsWith("https://") -> t
            !t.contains(' ') && t.contains('.') -> "https://$t"
            else -> "https://duckduckgo.com/?q=" + Uri.encode(t)
        }
        _state.update { it.copy(url = url) }
        web?.loadUrl(url)
    }

    fun mundur(): Boolean = web?.takeIf { it.canGoBack() }?.let { it.goBack(); true } ?: false
    fun muatUlang() = web?.reload()

    private fun halamanBaru() {
        job?.cancel()
        sesi++
        terjemahanTeks.clear()
        asliGambar.clear()
        _state.update { StatusWeb(url = it.url, judul = it.judul, muat = it.muat, bisaMundur = it.bisaMundur) }
    }

    private fun js(kode: String) {
        val w = web ?: return
        utama.post { w.evaluateJavascript(kode, null) }
    }

    private fun siapkanJs(context: Context) {
        val skrip = context.assets.open("artiin_web.js").bufferedReader().use { it.readText() }
        js(skrip)
    }

    fun terjemahTeks(context: Context, dari: String?, ke: String) {
        if (_state.value.berjalan) return
        this.ke = ke; dariPilihan = dari
        if (!PaketBahasa.terpasang(ke)) return perlu(ke)
        _state.update { it.copy(galat = null, perluPaket = null, tampil = "terjemahan", berjalan = true, tahap = "Mengumpulkan teks…") }
        siapkanJs(context)
        tanya("text") { json, s0 -> prosesTeks(json, s0) }
    }

    fun terjemahGambar(context: Context, dari: String?, ke: String) {
        if (_state.value.berjalan) return
        this.ke = ke; dariPilihan = dari
        if (!PaketBahasa.terpasang(ke)) return perlu(ke)
        _state.update { it.copy(galat = null, perluPaket = null, tampil = "terjemahan", berjalan = true, tahap = "Mencari gambar…") }
        siapkanJs(context)
        val app = context.applicationContext
        tanya("images") { json, s0 -> prosesGambar(app, json, s0) }
    }

    fun tampilkan(mode: String) {
        _state.update { it.copy(tampil = mode) }
        js("window.__artiin && __artiin.show('$mode');")
    }

    fun berhenti() {
        job?.cancel()
        _state.update { it.copy(berjalan = false, tahap = null) }
    }

    fun tutupGalat() = _state.update { it.copy(galat = null, perluPaket = null) }

    private fun perlu(kode: String) {
        _state.update { it.copy(berjalan = false, tahap = null, perluPaket = kode, galat = "Unduh paket bahasa ${DaftarBahasa.nama(kode)} dulu.") }
    }

    /** Original pictures of this page as files, to open them in the Komik tab (save as CBZ/PDF, fix bubbles). */
    fun gambarAsli(context: Context): List<Uri> =
        asliGambar.filter { it.exists() }.map { FileProvider.getUriForFile(context, context.packageName + ".files", it) }

    val adaGambar get() = asliGambar.isNotEmpty()

    /**
     * Runs a page helper and hands its answer to [olah]. The app asks the page, never the other way
     * round: sites get no object they could call to start work in Artiin.
     */
    private fun tanya(fungsi: String, olah: suspend (String, Int) -> Unit) {
        val w = web ?: return
        val s0 = sesi
        utama.post {
            w.evaluateJavascript("__artiin.show('terjemahan'); __artiin.$fungsi();") { jawab ->
                val json = runCatching { JSONTokener(jawab).nextValue() as? String }.getOrNull() ?: "[]"
                if (s0 == sesi && _state.value.berjalan) job = scope.launch { olah(json, s0) }
            }
        }
    }

    private suspend fun prosesTeks(json: String, s0: Int) {
        try {
            val arr = JSONArray(json)
            val item = (0 until arr.length()).map { arr.getJSONObject(it) }.map { it.getInt("i") to it.getString("t") }
            if (item.isEmpty()) {
                _state.update { it.copy(berjalan = false, tahap = null, galat = if (it.teksSelesai == 0) "Tidak ada teks baru di halaman ini." else null) }
                return
            }
            val dari = dariPilihan ?: _state.value.dari ?: DeteksiBahasa.kenali(item.take(80).joinToString(" ") { it.second })
                ?: throw GalatTerjemah("Bahasa halaman tidak bisa dikenali. Pilih bahasa asalnya.")
            if (!PaketBahasa.terpasang(dari)) {
                _state.update { it.copy(berjalan = false, tahap = null, dari = dari, perluPaket = dari,
                    galat = "Halaman ini berbahasa ${DaftarBahasa.nama(dari)}. Unduh paketnya dulu.") }
                return
            }
            _state.update { it.copy(dari = dari) }
            val kirim = JSONArray()
            var n = 0
            for ((i, t) in item) {
                if (!currentCoroutineContext().isActive || s0 != sesi) return
                val inti = t.trim()
                val hasil = terjemahanTeks[inti] ?: Mesin.terjemahkan(inti, dari, ke).also { terjemahanTeks[inti] = it }
                kirim.put(JSONObject().put("i", i).put("t", hasil))
                n++
                if (kirim.length() >= 25) {
                    js("__artiin.setText(${kirim});")
                    while (kirim.length() > 0) kirim.remove(0)
                    _state.update { it.copy(teksSelesai = it.teksSelesai + 25, tahap = "Menerjemahkan teks… $n dari ${item.size}") }
                }
            }
            if (kirim.length() > 0) js("__artiin.setText(${kirim});")
            _state.update { it.copy(berjalan = false, tahap = null, teksSelesai = it.teksSelesai + kirim.length()) }
            Standar.recordSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: GalatTerjemah) {
            _state.update { it.copy(berjalan = false, tahap = null, galat = e.message) }
        } catch (e: Throwable) {
            Diagnostik.log("WEB", "Terjemah teks halaman gagal", e)
            _state.update { it.copy(berjalan = false, tahap = null, galat = "Terjadi kesalahan (${e.javaClass.simpleName}).") }
        }
    }

    private suspend fun prosesGambar(context: Context, json: String, s0: Int) {
        try {
            val arr = JSONArray(json)
            val item = (0 until arr.length()).map { arr.getJSONObject(it) }.map { it.getInt("i") to it.getString("src") }
                .filter { (_, src) -> src.startsWith("https://") || src.startsWith("http://") }
            if (item.isEmpty()) {
                _state.update { it.copy(berjalan = false, tahap = null, galat = "Tidak ada gambar komik baru di layar. " +
                    "Gulir ke bawah supaya gambar berikutnya termuat, lalu tekan lagi.") }
                return
            }
            var dari = dariPilihan ?: _state.value.dari
            if (dari != null && Ocr.tidakDidukung(dari)) throw GalatTerjemah("Teks bergambar berbahasa ${DaftarBahasa.nama(dari)} belum bisa dibaca.")
            val referer = _state.value.url
            for ((n, pair) in item.withIndex()) {
                val (i, src) = pair
                if (!currentCoroutineContext().isActive || s0 != sesi) return
                _state.update { it.copy(tahap = "Gambar ${n + 1} dari ${item.size}…") }
                val bytes = try {
                    withContext(Dispatchers.IO) { ambilGambar(src, referer) }
                } catch (e: Exception) {
                    _state.update { it.copy(gambarGagal = it.gambarGagal + 1) }
                    continue
                }
                val asli = File(dir, "s${s0}_asli_%03d.jpg".format(asliGambar.size + 1)).apply { writeBytes(bytes) }
                asliGambar += asli
                val bmp = withContext(Dispatchers.IO) { dekode(bytes) } ?: run {
                    _state.update { it.copy(gambarGagal = it.gambarGagal + 1) }
                    null
                } ?: continue
                try {
                    val baca = Ocr.baca(bmp, dari)
                    val kotak = baca.kotak
                    if (dari == null && kotak.isNotEmpty()) dari = baca.bahasa ?: DeteksiBahasa.kenali(kotak.joinToString(" ") { it.asli })
                    val src2 = dari
                    if (src2 != null && !PaketBahasa.terpasang(src2)) {
                        _state.update { it.copy(berjalan = false, tahap = null, dari = src2, perluPaket = src2,
                            galat = "Teks di gambar berbahasa ${DaftarBahasa.nama(src2)}. Unduh paketnya dulu.") }
                        return
                    }
                    if (src2 == null || kotak.isEmpty()) continue
                    _state.update { it.copy(dari = src2) }
                    val diterjemah = kotak.map { it.copy(terjemahan = Mesin.terjemahkan(it.asli, src2, ke)) }
                    PenataTeks.gambar(bmp, diterjemah)
                    val nama = "s${s0}_g$i.jpg"
                    withContext(Dispatchers.IO) { File(dir, nama).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
                    js("__artiin.setImage($i, '$HOST$nama');")
                    _state.update { it.copy(gambarSelesai = it.gambarSelesai + 1) }
                } finally {
                    bmp.recycle()
                }
            }
            val s = _state.value
            _state.update { it.copy(berjalan = false, tahap = null,
                galat = if (s.gambarSelesai == 0 && s.gambarGagal > 0) "Gambar di situs ini tidak bisa diambil (dilindungi situsnya)." else null) }
            if (s.gambarSelesai > 0) Standar.recordSuccess()
            else if (s.gambarGagal == 0) _state.update { it.copy(galat = "Tidak ada teks yang terbaca di gambar yang tampil.") }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GalatTerjemah) {
            _state.update { it.copy(berjalan = false, tahap = null, galat = e.message) }
        } catch (e: Throwable) {
            Diagnostik.log("WEB", "Terjemah gambar halaman gagal", e)
            _state.update { it.copy(berjalan = false, tahap = null, galat = "Terjadi kesalahan (${e.javaClass.simpleName}).") }
        }
    }

    /** Fetches a picture like the page would: with the site's cookies and the page as referrer. */
    private fun ambilGambar(src: String, referer: String): ByteArray {
        var url = src
        repeat(5) {
            val c = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", agen)
                setRequestProperty("Referer", referer)
                setRequestProperty("Accept", "image/avif,image/webp,image/*,*/*")
                CookieManager.getInstance().getCookie(url)?.let { setRequestProperty("Cookie", it) }
            }
            try {
                val kode = c.responseCode
                if (kode in 300..399) {
                    url = URL(URL(url), c.getHeaderField("Location") ?: throw Exception("redirect")).toString()
                    return@repeat
                }
                if (kode !in 200..299) throw Exception("HTTP $kode")
                if (c.contentLengthLong > MAKS_GAMBAR) throw Exception("Gambar terlalu besar")
                return c.inputStream.use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        if (out.size() > MAKS_GAMBAR) throw Exception("Gambar terlalu besar")
                    }
                    out.toByteArray()
                }
            } finally {
                c.disconnect()
            }
        }
        throw Exception("Terlalu banyak pengalihan")
    }

    private fun dekode(bytes: ByteArray): Bitmap? {
        val ukur = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, ukur)
        if (ukur.outWidth <= 0) return null
        var sample = 1
        while (ukur.outWidth / (sample * 2) >= 1600) sample *= 2
        val b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
            inSampleSize = sample; inMutable = true; inPreferredConfig = Bitmap.Config.ARGB_8888
        }) ?: return null
        if (b.isMutable) return b
        return b.copy(Bitmap.Config.ARGB_8888, true).also { b.recycle() }
    }
}
