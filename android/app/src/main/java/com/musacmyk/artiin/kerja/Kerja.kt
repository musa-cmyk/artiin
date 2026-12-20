package com.musacmyk.artiin.kerja

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import com.musacmyk.artiin.dokumen.DokumenTerjemah
import com.musacmyk.artiin.dokumen.GalatDokumen
import com.musacmyk.artiin.dokumen.HasilSimpan
import com.musacmyk.artiin.dokumen.OpsiSimpan
import com.musacmyk.artiin.dokumen.PembukaDokumen
import com.musacmyk.artiin.dokumen.Simpan
import com.musacmyk.artiin.lang.DaftarBahasa
import com.musacmyk.artiin.lang.PaketBahasa
import com.musacmyk.artiin.standar.Diagnostik
import com.musacmyk.artiin.standar.Standar
import com.musacmyk.artiin.terjemah.DeteksiBahasa
import com.musacmyk.artiin.terjemah.GalatTerjemah
import com.musacmyk.artiin.terjemah.MesinOffline
import com.musacmyk.artiin.terjemah.MesinTerjemah
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** The one engine the whole app uses. Swap or add an online engine here later. */
object Mesin {
    val aktif: MesinTerjemah by lazy { MesinOffline() }
}

data class StatusKerja(
    val dok: DokumenTerjemah? = null,
    val membuka: Boolean = false,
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
    /** Translations edited since the last save. */
    val adaPerubahan: Boolean = false,
) {
    val total get() = dok?.segmen?.size ?: 0
    val selesai get() = terjemahan.size
    val tuntas get() = total > 0 && selesai >= total
    val persen get() = if (total == 0) 0 else (selesai * 100 / total)
}

/**
 * Document translation, kept outside the screen so it continues while the app is in the background
 * (LayananTerjemah keeps the process alive and shows progress). Stopping keeps what is done, and
 * starting again continues from there.
 */
object Kerja {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(StatusKerja())
    val state: StateFlow<StatusKerja> = _state
    private var job: Job? = null
    private var opsiTerakhir = OpsiSimpan()

    fun buka(context: Context, uri: Uri) {
        job?.cancel()
        _state.value = StatusKerja(membuka = true)
        scope.launch(Dispatchers.IO) {
            try {
                val dok = PembukaDokumen.buka(context.applicationContext, uri)
                _state.value = StatusKerja(dok = dok)
            } catch (e: GalatDokumen) {
                _state.value = StatusKerja(galat = e.message)
            } catch (e: Throwable) {
                Diagnostik.log("BUKA", "Gagal membuka dokumen: ${e.javaClass.simpleName}", e)
                _state.value = StatusKerja(galat = "File ini tidak bisa dibuka (${e.javaClass.simpleName}).")
            }
        }
    }

    fun tutup() {
        job?.cancel()
        _state.value = StatusKerja()
    }

    fun tutupGalat() = _state.update { it.copy(galat = null, perluPaket = null) }

    /** [dari] null means "detect automatically". Changing languages starts the translation over. */
    fun mulai(context: Context, dari: String?, ke: String, opsi: OpsiSimpan) {
        val s = _state.value
        val dok = s.dok ?: return
        if (s.berjalan) return
        opsiTerakhir = opsi
        val app = context.applicationContext
        job = scope.launch {
            _state.update { it.copy(berjalan = true, galat = null, perluPaket = null) }
            ContextCompat.startForegroundService(app, android.content.Intent(app, LayananTerjemah::class.java))
            try {
                val sumber = dari ?: DeteksiBahasa.kenali(dok.segmen.take(40).joinToString(" ") { it.asli })
                    ?: throw GalatTerjemah("Bahasa dokumen tidak bisa dikenali. Pilih bahasa asalnya secara manual.")
                val kurang = listOf(sumber, ke).firstOrNull { !PaketBahasa.terpasang(it) }
                if (kurang != null) {
                    _state.update { it.copy(berjalan = false, dari = sumber, perluPaket = kurang,
                        galat = "Dokumen ini berbahasa ${DaftarBahasa.nama(sumber)}. Unduh paket bahasa ${DaftarBahasa.nama(kurang)} dulu.") }
                    return@launch
                }
                val lanjut = _state.value.dari == sumber && _state.value.ke == ke
                _state.update { it.copy(dari = sumber, ke = ke, terjemahan = if (lanjut) it.terjemahan else emptyMap(), hasil = if (lanjut) it.hasil else null) }
                val hasil = HashMap(_state.value.terjemahan)
                var terakhirLapor = 0L
                for (seg in dok.segmen) {
                    if (!isActive) break
                    if (seg.id in hasil) continue
                    hasil[seg.id] = Mesin.aktif.terjemahkan(seg.asli, sumber, ke)
                    val now = System.currentTimeMillis()
                    if (now - terakhirLapor > 250 || hasil.size == dok.segmen.size) {
                        terakhirLapor = now
                        val salinan = HashMap(hasil)
                        _state.update { it.copy(terjemahan = salinan) }
                    }
                }
                _state.update { it.copy(terjemahan = HashMap(hasil), berjalan = false) }
                if (_state.value.tuntas) {
                    simpanSekarang(app, opsi)
                    Standar.recordSuccess()
                }
            } catch (e: CancellationException) {
                _state.update { it.copy(berjalan = false) }
                throw e
            } catch (e: GalatTerjemah) {
                _state.update { it.copy(berjalan = false, galat = e.message) }
            } catch (e: Throwable) {
                Diagnostik.log("TERJEMAH", "${dok.jenis} gagal diterjemahkan", e)
                _state.update { it.copy(berjalan = false, galat = "Terjadi kesalahan saat menerjemahkan (${e.javaClass.simpleName}).") }
            }
        }
    }

    fun berhenti() {
        job?.cancel()
        _state.update { it.copy(berjalan = false) }
    }

    fun ubah(id: Int, teks: String) = _state.update { it.copy(terjemahan = it.terjemahan + (id to teks), adaPerubahan = true) }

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
        _state.update { it.copy(menyimpan = true) }
        try {
            val tulis = { out: java.io.OutputStream -> dok.tulis(out, s.terjemahan, ke, opsi) }
            // After edits, the same file is overwritten; if the user moved or deleted it, a new one is made.
            val lama = s.hasil?.takeIf { h ->
                runCatching { context.contentResolver.openOutputStream(h.uri, "wt")!!.use(tulis) }.isSuccess
            }
            val hasil = lama ?: Simpan.simpan(context, Simpan.namaHasil(dok.nama, DaftarBahasa.nama(ke), dok.jenis), dok.jenis.mime, tulis)
            _state.update { it.copy(menyimpan = false, hasil = hasil, adaPerubahan = false) }
        } catch (e: Throwable) {
            Diagnostik.log("SIMPAN", "${dok.jenis} gagal disimpan", e)
            val pesan = if (e is SecurityException && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q)
                "Izin penyimpanan dibutuhkan untuk menyimpan ke folder Download."
            else "Hasil gagal disimpan (${e.message ?: e.javaClass.simpleName})."
            _state.update { it.copy(menyimpan = false, galat = pesan) }
        }
    }
}
