package com.musacmyk.artiin.kerja

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import com.musacmyk.artiin.dokumen.DokumenTerjemah
import com.musacmyk.artiin.dokumen.GalatDokumen
import com.musacmyk.artiin.dokumen.HasilSimpan
import com.musacmyk.artiin.dokumen.Jenis
import com.musacmyk.artiin.dokumen.OpsiSimpan
import com.musacmyk.artiin.dokumen.PembukaDokumen
import com.musacmyk.artiin.dokumen.Simpan
import com.musacmyk.artiin.lang.DaftarBahasa
import com.musacmyk.artiin.lang.PaketBahasa
import com.musacmyk.artiin.standar.Diagnostik
import com.musacmyk.artiin.standar.Standar
import com.musacmyk.artiin.terjemah.DeteksiBahasa
import com.musacmyk.artiin.terjemah.GalatTerjemah
import com.musacmyk.artiin.terjemah.Glosarium
import com.musacmyk.artiin.terjemah.MesinOffline
import com.musacmyk.artiin.terjemah.MesinTerjemah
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

/** The one engine the whole app uses. Swap or add an online engine here later. */
object Mesin {
    val aktif: MesinTerjemah by lazy { MesinOffline() }

    /** Translation with the user's glossary applied; use this everywhere. */
    suspend fun terjemahkan(teks: String, dari: String, ke: String) = Glosarium.terjemahkan(aktif, teks, dari, ke)
}

/** Files picked together, waiting to be translated one after another. */
data class Antrean(val file: List<Pair<String, Uri>>, val ke: Int = 0, val berhasil: Int = 0, val gagal: List<String> = emptyList()) {
    val selesai get() = ke >= file.size
}

data class StatusKerja(
    val dok: DokumenTerjemah? = null,
    val membuka: Boolean = false,
    /** Riwayat entry holding the original copy and progress; null until translation starts. */
    val idRiwayat: String? = null,
    /** Source language actually used (chosen or detected). */
    val dari: String? = null,
    val ke: String? = null,
    val berjalan: Boolean = false,
    val terjemahan: Map<Int, String> = emptyMap(),
    val galat: String? = null,
    /** A language pack the user still needs to download before translating. */
    val perluPaket: String? = null,
    val menyimpan: Boolean = false,
    val hasil: HasilSimpan? = null,
    val format: Jenis? = null,
    /** Translations edited since the last save. */
    val adaPerubahan: Boolean = false,
    /** Picked several files: waiting for "Terjemahkan semua", or running through them. */
    val antrean: Antrean? = null,
) {
    val total get() = dok?.segmen?.size ?: 0
    val selesai get() = terjemahan.size
    val tuntas get() = total > 0 && selesai >= total
    val persen get() = if (total == 0) 0 else (selesai * 100 / total)
}

/**
 * Document translation, kept outside the screen so it continues while the app is in the background
 * (LayananTerjemah keeps the process alive and shows progress). Progress is written to Riwayat
 * every few seconds, so stopping, or Android closing the app, never loses what is done.
 */
object Kerja {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(StatusKerja())
    val state: StateFlow<StatusKerja> = _state
    private var job: Job? = null
    private var bytes: ByteArray? = null
    private var opsiTerakhir = OpsiSimpan()

    // ------------------------------------------------------------ opening
    fun buka(context: Context, uri: Uri) {
        if (_state.value.berjalan) return
        job?.cancel()
        _state.value = StatusKerja(membuka = true)
        val app = context.applicationContext
        job = scope.launch(Dispatchers.IO) {
            try {
                bukaSekarang(app, uri)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.value = StatusKerja(galat = pesanBuka(e))
            }
        }
    }

    private fun bukaSekarang(context: Context, uri: Uri) {
        val (nama, isi) = PembukaDokumen.baca(context, uri)
        val dok = PembukaDokumen.dariBytes(nama, isi, context.contentResolver.getType(uri))
        bytes = isi
        _state.update { StatusKerja(dok = dok, antrean = it.antrean, berjalan = it.berjalan) }
    }

    private fun pesanBuka(e: Throwable) = if (e is GalatDokumen) e.message ?: "File tidak bisa dibuka."
    else {
        Diagnostik.log("BUKA", "Gagal membuka dokumen: ${e.javaClass.simpleName}", e)
        "File ini tidak bisa dibuka (${e.javaClass.simpleName})."
    }

    /** Several files at once: they are listed first, then translated in a row with the same languages. */
    fun bukaBanyak(context: Context, uris: List<Uri>) {
        if (_state.value.berjalan || uris.isEmpty()) return
        if (uris.size == 1) return buka(context, uris.first())
        job?.cancel()
        bytes = null
        _state.value = StatusKerja(antrean = Antrean(uris.map { PembukaDokumen.namaFile(context, it) to it }))
    }

    /** Opens a document from Riwayat with its translations, ready to continue, correct or save. */
    fun bukaRiwayat(entri: EntriRiwayat) {
        if (_state.value.berjalan) return
        job?.cancel()
        _state.value = StatusKerja(membuka = true)
        job = scope.launch(Dispatchers.IO) {
            try {
                val isi = Riwayat.asli(entri.id)
                val dok = PembukaDokumen.dariBytes(entri.nama, isi)
                bytes = isi
                _state.value = StatusKerja(
                    dok = dok, idRiwayat = entri.id, dari = entri.dari, ke = entri.ke,
                    terjemahan = Riwayat.terjemahan(entri.id), hasil = entri.hasil, format = entri.format,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.value = StatusKerja(galat = pesanBuka(e))
            }
        }
    }

    fun tutup() {
        if (_state.value.berjalan) return
        job?.cancel()
        bytes = null
        _state.value = StatusKerja()
    }

    // ------------------------------------------------------------ translating
    /** [dari] null means "detect automatically". Changing languages starts the translation over. */
    fun mulai(context: Context, dari: String?, ke: String, opsi: OpsiSimpan) {
        val s = _state.value
        if (s.berjalan || (s.dok == null && s.antrean == null)) return
        opsiTerakhir = opsi
        val app = context.applicationContext
        job = scope.launch {
            _state.update { it.copy(berjalan = true, galat = null, perluPaket = null) }
            ContextCompat.startForegroundService(app, Intent(app, LayananTerjemah::class.java))
            val antrean = _state.value.antrean
            if (antrean == null || antrean.selesai) {
                jalankan(app, dari, ke, opsi)
                _state.update { it.copy(berjalan = false) }
                return@launch
            }
            var a: Antrean = antrean
            // A file that stopped half-way (missing pack, "Berhenti") is continued, not reopened.
            var lanjutkanYangTerbuka = _state.value.dok != null
            for (i in antrean.ke until antrean.file.size) {
                if (!currentCoroutineContext().isActive) break
                val (nama, uri) = antrean.file[i]
                a = a.copy(ke = i)
                if (!lanjutkanYangTerbuka) {
                    _state.update { StatusKerja(berjalan = true, membuka = true, antrean = a) }
                    val terbuka = try {
                        withContext(Dispatchers.IO) { bukaSekarang(app, uri) }
                        true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        a = a.copy(gagal = a.gagal + "$nama: ${pesanBuka(e)}")
                        false
                    }
                    _state.update { it.copy(berjalan = true, membuka = false, antrean = a) }
                    if (!terbuka) continue
                }
                lanjutkanYangTerbuka = false
                when (jalankan(app, dari, ke, opsi)) {
                    Hasil.BERHASIL -> a = a.copy(berhasil = a.berhasil + 1)
                    Hasil.GAGAL -> a = a.copy(gagal = a.gagal + "$nama: ${_state.value.galat ?: "gagal"}")
                    Hasil.BERHENTI -> { _state.update { it.copy(antrean = a) }; break }
                }
                _state.update { it.copy(antrean = a) }
            }
            if (a.berhasil + a.gagal.size >= a.file.size) a = a.copy(ke = a.file.size)
            _state.update { it.copy(berjalan = false, antrean = a) }
        }
    }

    private enum class Hasil { BERHASIL, GAGAL, BERHENTI }

    private suspend fun jalankan(app: Context, dari: String?, ke: String, opsi: OpsiSimpan): Hasil {
        val dok = _state.value.dok ?: return Hasil.GAGAL
        try {
            val sumber = dari ?: DeteksiBahasa.kenali(dok.segmen.take(40).joinToString(" ") { it.asli })
                ?: throw GalatTerjemah("Bahasa dokumen tidak bisa dikenali. Pilih bahasa asalnya secara manual.")
            val kurang = listOf(sumber, ke).firstOrNull { !PaketBahasa.terpasang(it) }
            if (kurang != null) {
                _state.update { it.copy(dari = sumber, perluPaket = kurang,
                    galat = "Dokumen ini berbahasa ${DaftarBahasa.nama(sumber)}. Unduh paket bahasa ${DaftarBahasa.nama(kurang)} dulu.") }
                return Hasil.BERHENTI
            }
            val s0 = _state.value
            val lanjut = s0.dari == sumber && s0.ke == ke
            val id = s0.idRiwayat ?: withContext(Dispatchers.IO) {
                Riwayat.baru(dok.nama, dok.jenis, bytes ?: ByteArray(0), dok.segmen.size)
            }
            _state.update {
                it.copy(idRiwayat = id, dari = sumber, ke = ke, format = dok.formatUntuk(opsi),
                    terjemahan = if (lanjut) it.terjemahan else emptyMap(), hasil = if (lanjut) it.hasil else null)
            }
            val hasil = HashMap(_state.value.terjemahan)
            var terakhirLapor = 0L
            var terakhirSimpan = System.currentTimeMillis()
            try {
                for (seg in dok.segmen) {
                    if (!currentCoroutineContext().isActive) break
                    if (seg.id in hasil) continue
                    hasil[seg.id] = Mesin.terjemahkan(seg.asli, sumber, ke)
                    val now = System.currentTimeMillis()
                    if (now - terakhirLapor > 250 || hasil.size == dok.segmen.size) {
                        terakhirLapor = now
                        val salinan = HashMap(hasil)
                        _state.update { it.copy(terjemahan = salinan) }
                    }
                    if (now - terakhirSimpan > 4000) {
                        terakhirSimpan = now
                        simpanProgres()
                    }
                }
            } finally {
                val salinan = HashMap(hasil)
                _state.update { it.copy(terjemahan = salinan) }
                simpanProgres()
            }
            if (!_state.value.tuntas) return Hasil.BERHENTI
            simpanSekarang(app, opsi)
            Standar.recordSuccess()
            return if (_state.value.hasil != null) Hasil.BERHASIL else Hasil.GAGAL
        } catch (e: CancellationException) {
            throw e
        } catch (e: GalatTerjemah) {
            _state.update { it.copy(galat = e.message) }
            return Hasil.GAGAL
        } catch (e: Throwable) {
            Diagnostik.log("TERJEMAH", "${dok.jenis} gagal diterjemahkan", e)
            _state.update { it.copy(galat = "Terjadi kesalahan saat menerjemahkan (${e.javaClass.simpleName}).") }
            return Hasil.GAGAL
        }
    }

    private fun simpanProgres() {
        val s = _state.value
        val id = s.idRiwayat ?: return
        Riwayat.simpan(id, s.dari, s.ke, s.terjemahan, s.hasil, s.format)
    }

    fun berhenti() {
        job?.cancel()
        _state.update { it.copy(berjalan = false, membuka = false) }
        scope.launch(Dispatchers.IO) { simpanProgres() }
    }

    fun tutupGalat() = _state.update { it.copy(galat = null, perluPaket = null) }

    fun ubah(id: Int, teks: String) {
        _state.update { it.copy(terjemahan = it.terjemahan + (id to teks), adaPerubahan = true) }
        scope.launch(Dispatchers.IO) { simpanProgres() }
    }

    // ------------------------------------------------------------ saving
    /** Saves now (also a partial translation: untranslated parts keep the original text). */
    fun simpan(context: Context, opsi: OpsiSimpan = opsiTerakhir) {
        if (_state.value.menyimpan || _state.value.dok == null) return
        opsiTerakhir = opsi
        scope.launch { simpanSekarang(context.applicationContext, opsi) }
    }

    private fun simpanSekarang(context: Context, opsi: OpsiSimpan) {
        val s = _state.value
        val dok = s.dok ?: return
        val ke = s.ke ?: return
        val format = dok.formatUntuk(opsi)
        _state.update { it.copy(menyimpan = true) }
        try {
            val tulis = { out: java.io.OutputStream -> dok.tulis(out, s.terjemahan, ke, opsi) }
            // After edits the same file is overwritten when the format is the same; if the user moved
            // or deleted it, a new one is made.
            val lama = s.hasil?.takeIf { h ->
                h.mime == format.mime && runCatching { context.contentResolver.openOutputStream(h.uri, "wt")!!.use(tulis) }.isSuccess
            }
            val hasil = lama ?: Simpan.simpan(context, Simpan.namaHasil(dok.nama, DaftarBahasa.nama(ke), format), format.mime, tulis)
            _state.update { it.copy(menyimpan = false, hasil = hasil, format = format, adaPerubahan = false) }
            simpanProgres()
        } catch (e: Throwable) {
            Diagnostik.log("SIMPAN", "${dok.jenis} gagal disimpan", e)
            val pesan = if (e is SecurityException && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q)
                "Izin penyimpanan dibutuhkan untuk menyimpan ke folder Download."
            else "Hasil gagal disimpan (${e.message ?: e.javaClass.simpleName})."
            _state.update { it.copy(menyimpan = false, galat = pesan) }
        }
    }
}
