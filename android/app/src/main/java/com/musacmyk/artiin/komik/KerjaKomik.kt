package com.musacmyk.artiin.komik

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.LruCache
import androidx.core.content.ContextCompat
import com.musacmyk.artiin.dokumen.GalatDokumen
import com.musacmyk.artiin.dokumen.HasilSimpan
import com.musacmyk.artiin.dokumen.Simpan
import com.musacmyk.artiin.kerja.LayananTerjemah
import com.musacmyk.artiin.kerja.Mesin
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class StatusKomik(
    /** Folder in RiwayatKomik with this comic's pages and progress. */
    val id: String? = null,
    val sumber: SumberKomik? = null,
    val membuka: Boolean = false,
    val dari: String? = null,
    val ke: String? = null,
    val berjalan: Boolean = false,
    /** Text pieces found per page (page index → pieces), with their translations. */
    val halaman: Map<Int, List<Kotak>> = emptyMap(),
    val tahap: String? = null,
    val galat: String? = null,
    val perluPaket: String? = null,
    val menyimpan: Boolean = false,
    val hasil: List<HasilSimpan> = emptyList(),
    val format: JenisKomik? = null,
    /** Bumped after each edit so previews redraw. */
    val versi: Int = 0,
    val adaPerubahan: Boolean = false,
) {
    val total get() = sumber?.jumlah ?: 0
    val selesai get() = halaman.size
    val tuntas get() = total > 0 && selesai >= total
    val persen get() = if (total == 0) 0 else selesai * 100 / total
    val jumlahKotak get() = halaman.values.sumOf { it.size }
}

/**
 * Comic and picture translation: read the text on each page, translate it, and write it back
 * into the bubbles. Runs in the background like document translation.
 */
object KerjaKomik {
    /** Pages are read and drawn at this width; enough for phones and print, light on memory. */
    const val LEBAR = 1600
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(StatusKomik())
    val state: StateFlow<StatusKomik> = _state
    private var job: Job? = null
    private val pratinjau = object : LruCache<String, Bitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val kunciGambar = Mutex()

    fun buka(context: Context, uris: List<Uri>) {
        if (_state.value.berjalan || uris.isEmpty()) return
        val app = context.applicationContext
        muat {
            val id = RiwayatKomik.idBaru()
            try {
                StatusKomik(id = id, sumber = PembukaKomik.buka(app, uris, RiwayatKomik.folder(id)))
            } catch (e: Throwable) {
                RiwayatKomik.folder(id).deleteRecursively()
                throw e
            }
        }
    }

    /** Opens a comic from Riwayat with its translated pages, ready to continue, correct or save. */
    fun bukaRiwayat(e: EntriKomik) {
        if (_state.value.berjalan) return
        muat {
            StatusKomik(id = e.id, sumber = PembukaKomik.dariFolder(RiwayatKomik.folder(e.id)), dari = e.dari, ke = e.ke,
                halaman = RiwayatKomik.halaman(e.id), hasil = e.hasil, format = e.format)
        }
    }

    private fun muat(buka: () -> StatusKomik) {
        lepas()
        _state.value = StatusKomik(membuka = true)
        job = scope.launch(Dispatchers.IO) {
            _state.value = try {
                buka()
            } catch (e: CancellationException) {
                throw e
            } catch (e: GalatDokumen) {
                StatusKomik(galat = e.message)
            } catch (e: Throwable) {
                Diagnostik.log("KOMIK", "Gagal membuka", e)
                StatusKomik(galat = "File ini tidak bisa dibuka (${e.javaClass.simpleName}).")
            }
        }
    }

    /** Lets go of the open comic; one that was never translated is not kept. */
    private fun lepas() {
        job?.cancel()
        val s = _state.value
        s.sumber?.tutup()
        pratinjau.evictAll()
        if (s.id != null && !RiwayatKomik.tersimpan(s.id)) RiwayatKomik.folder(s.id).deleteRecursively()
    }

    fun tutup() {
        if (_state.value.berjalan) return
        lepas()
        _state.value = StatusKomik()
    }

    fun mulai(context: Context, dari: String?, ke: String, format: JenisKomik?) {
        val s = _state.value
        val sumber = s.sumber ?: return
        if (s.berjalan) return
        val app = context.applicationContext
        job = scope.launch {
            _state.update { it.copy(berjalan = true, galat = null, perluPaket = null, tahap = "Menyiapkan…") }
            ContextCompat.startForegroundService(app, Intent(app, LayananTerjemah::class.java))
            try {
                if (dari != null && Ocr.tidakDidukung(dari)) throw GalatTerjemah(
                    "Teks bergambar berbahasa ${DaftarBahasa.nama(dari)} belum bisa dibaca. Yang didukung: huruf Latin " +
                        "(Inggris, Indonesia, dll.), Jepang, Korea, Mandarin, dan Hindi.")
                if (!PaketBahasa.terpasang(ke)) return@launch perlu(ke, null)
                var sumberBahasa = if (s.ke == ke && s.dari != null && (dari == null || dari == s.dari)) s.dari else dari
                val mulaiUlang = s.ke != ke || (dari != null && dari != s.dari)
                if (mulaiUlang) {
                    _state.update { it.copy(halaman = emptyMap(), hasil = emptyList()) }
                    s.id?.let(RiwayatKomik::kosongkan)
                    pratinjau.evictAll()
                }
                _state.update { it.copy(ke = ke, format = format ?: sumber.jenis) }
                for (i in 0 until sumber.jumlah) {
                    if (!currentCoroutineContext().isActive) break
                    if (i in _state.value.halaman) continue
                    _state.update { it.copy(tahap = "Membaca halaman ${i + 1} dari ${sumber.jumlah}…") }
                    val baca = kunciGambar.withLock {
                        val bmp = withContext(Dispatchers.IO) { sumber.muat(i, LEBAR) }
                        try { Ocr.baca(bmp, sumberBahasa) } finally { bmp.recycle() }
                    }
                    val kotak = baca.kotak
                    if (sumberBahasa == null && kotak.isNotEmpty()) {
                        val kenal = baca.bahasa ?: DeteksiBahasa.kenali(kotak.joinToString(" ") { it.asli })
                        if (kenal != null) {
                            sumberBahasa = kenal
                            _state.update { it.copy(dari = kenal) }
                        }
                    }
                    val src = sumberBahasa
                    if (src != null && !PaketBahasa.terpasang(src)) return@launch perlu(src, src)
                    _state.update { it.copy(tahap = "Menerjemahkan halaman ${i + 1} dari ${sumber.jumlah}…") }
                    val hasil = kotak.map { k -> if (src == null) k else k.copy(terjemahan = Mesin.terjemahkan(k.asli, src, ke)) }
                    _state.update { it.copy(dari = src ?: it.dari, halaman = it.halaman + (i to hasil)) }
                    s.id?.let { RiwayatKomik.simpanHalaman(it, i, hasil); RiwayatKomik.simpanMeta(it, _state.value) }
                }
                if (_state.value.tuntas) {
                    if (_state.value.dari == null) throw GalatTerjemah("Tidak ada teks yang terbaca di gambar ini.")
                    simpanSekarang(app)
                    Standar.recordSuccess()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: GalatTerjemah) {
                _state.update { it.copy(galat = e.message) }
            } catch (e: Throwable) {
                Diagnostik.log("KOMIK", "Gagal menerjemahkan", e)
                _state.update { it.copy(galat = "Terjadi kesalahan (${e.javaClass.simpleName}).") }
            } finally {
                _state.update { it.copy(berjalan = false, tahap = null) }
            }
        }
    }

    private fun perlu(kode: String, dariHalaman: String?) {
        _state.update {
            it.copy(perluPaket = kode, dari = dariHalaman ?: it.dari,
                galat = (if (dariHalaman != null) "Teks di gambar berbahasa ${DaftarBahasa.nama(kode)}. " else "") +
                    "Unduh paket bahasa ${DaftarBahasa.nama(kode)} dulu.")
        }
    }

    fun berhenti() {
        job?.cancel()
        _state.update { it.copy(berjalan = false, tahap = null) }
    }

    fun ubahKotak(hal: Int, id: Int, teks: String, aktif: Boolean) {
        _state.update { s ->
            val list = s.halaman[hal] ?: return@update s
            s.copy(halaman = s.halaman + (hal to list.map { if (it.id == id) it.copy(terjemahan = teks, aktif = aktif) else it }),
                versi = s.versi + 1, adaPerubahan = true)
        }
        val s = _state.value
        val list = s.halaman[hal] ?: return
        s.id?.let { id2 -> scope.launch(Dispatchers.IO) { RiwayatKomik.simpanHalaman(id2, hal, list) } }
    }

    fun aturFormat(f: JenisKomik) = _state.update { it.copy(format = f) }

    /** A translated page, scaled to [lebar] for the screen. */
    suspend fun pratinjau(hal: Int, lebar: Int, nomor: Boolean): Bitmap? {
        val s = _state.value
        val sumber = s.sumber ?: return null
        val kunci = "$hal:${s.versi}:$lebar:$nomor:${s.halaman[hal]?.size}"
        pratinjau.get(kunci)?.let { return it }
        return kunciGambar.withLock {
            withContext(Dispatchers.Default) {
                val bmp = sumber.muat(hal, LEBAR)
                PenataTeks.gambar(bmp, s.halaman[hal].orEmpty(), nomor)
                val kecil = if (bmp.width > lebar) Bitmap.createScaledBitmap(bmp, lebar, (bmp.height.toLong() * lebar / bmp.width).toInt(), true)
                    .also { if (it !== bmp) bmp.recycle() } else bmp
                kecil.also { pratinjau.put(kunci, it) }
            }
        }
    }

    // ------------------------------------------------------------ saving
    fun simpan(context: Context) {
        if (_state.value.menyimpan || _state.value.sumber == null) return
        scope.launch { simpanSekarang(context.applicationContext) }
    }

    private suspend fun simpanSekarang(context: Context) {
        val s = _state.value
        val sumber = s.sumber ?: return
        val ke = s.ke ?: return
        val format = s.format ?: sumber.jenis
        val bahasa = DaftarBahasa.nama(ke)
        _state.update { it.copy(menyimpan = true, tahap = "Menyimpan…") }
        try {
            val hasil = kunciGambar.withLock {
                withContext(Dispatchers.IO) {
                    fun halaman(i: Int): Bitmap = sumber.muat(i, LEBAR).also { PenataTeks.gambar(it, s.halaman[i].orEmpty()) }
                    when (format) {
                        JenisKomik.GAMBAR -> {
                            val folder = Simpan.aman(sumber.nama.substringBeforeLast('.')) + " ($bahasa)"
                            (0 until sumber.jumlah).map { i ->
                                val bmp = halaman(i)
                                try {
                                    Simpan.simpan(context, "%03d.jpg".format(i + 1), "image/jpeg",
                                        { out -> bmp.compress(Bitmap.CompressFormat.JPEG, 92, out) }, subfolder = folder)
                                } finally { bmp.recycle() }
                            }
                        }
                        JenisKomik.CBZ -> listOf(Simpan.simpan(context, Simpan.namaHasil(sumber.nama, bahasa, "cbz"), format.mime, { out ->
                            ZipOutputStream(out).use { zip ->
                                for (i in 0 until sumber.jumlah) {
                                    val bmp = halaman(i)
                                    val bytes = ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }.toByteArray()
                                    bmp.recycle()
                                    zip.putNextEntry(ZipEntry("%03d.jpg".format(i + 1)).apply {
                                        method = ZipEntry.STORED; size = bytes.size.toLong(); compressedSize = bytes.size.toLong()
                                        crc = CRC32().apply { update(bytes) }.value
                                    })
                                    zip.write(bytes)
                                    zip.closeEntry()
                                }
                            }
                        }))
                        JenisKomik.PDF -> listOf(Simpan.simpan(context, Simpan.namaHasil(sumber.nama, bahasa, "pdf"), format.mime, { out ->
                            tulisPdf(out, sumber.jumlah, ::halaman)
                        }))
                    }
                }
            }
            _state.update { it.copy(menyimpan = false, tahap = null, hasil = hasil, adaPerubahan = false) }
            s.id?.let { RiwayatKomik.simpanMeta(it, _state.value) }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            Diagnostik.log("KOMIK", "Gagal menyimpan", e)
            _state.update { it.copy(menyimpan = false, tahap = null, galat = "Hasil gagal disimpan (${e.message ?: e.javaClass.simpleName}).") }
        }
    }

    /** One PDF page per picture; very tall pages (webtoons) are cut into several PDF pages. */
    private fun tulisPdf(out: java.io.OutputStream, jumlah: Int, halaman: (Int) -> Bitmap) {
        val pdf = PdfDocument()
        var nomor = 0
        try {
            for (i in 0 until jumlah) {
                val bmp = halaman(i)
                val lebarPt = 595
                val skala = lebarPt.toFloat() / bmp.width
                val potongPx = (bmp.width * 3).coerceAtLeast(1)
                var y = 0
                while (y < bmp.height) {
                    val h = minOf(potongPx, bmp.height - y)
                    val page = pdf.startPage(PdfDocument.PageInfo.Builder(lebarPt, (h * skala).toInt().coerceAtLeast(1), ++nomor).create())
                    page.canvas.scale(skala, skala)
                    page.canvas.drawBitmap(bmp, Rect(0, y, bmp.width, y + h), Rect(0, 0, bmp.width, h), null)
                    pdf.finishPage(page)
                    y += h
                }
                bmp.recycle()
            }
            pdf.writeTo(out)
        } finally {
            pdf.close()
        }
    }
}
