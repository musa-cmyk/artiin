package com.musacmyk.artiin.lang

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.musacmyk.artiin.standar.Diagnostik
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class StatusPaket(
    val terpasang: Set<String> = emptySet(),
    val mengunduh: Set<String> = emptySet(),
    /** Last download error per language, shown under that language. */
    val gagal: Map<String, String> = emptyMap(),
    val dimuat: Boolean = false,
)

/**
 * Language packs are only downloaded when the user taps "Unduh". Nothing is installed up front.
 * A pack is ML Kit's offline translation model for that language (about 30 MB).
 */
object PaketBahasa {
    const val PERKIRAAN_MB = 30
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val manager by lazy { RemoteModelManager.getInstance() }
    private val _state = MutableStateFlow(StatusPaket())
    val state: StateFlow<StatusPaket> = _state

    fun muatUlang() {
        scope.launch {
            runCatching { manager.getDownloadedModels(TranslateRemoteModel::class.java).await() }
                .onSuccess { models -> _state.update { it.copy(terpasang = models.map { m -> m.language }.toSet(), dimuat = true) } }
                .onFailure { e ->
                    Diagnostik.log("PAKET", "Daftar paket gagal dibaca", e)
                    _state.update { it.copy(dimuat = true) }
                }
        }
    }

    fun terpasang(kode: String) = kode in _state.value.terpasang

    fun unduh(kode: String, wifiSaja: Boolean) {
        if (kode in _state.value.mengunduh || terpasang(kode)) return
        _state.update { it.copy(mengunduh = it.mengunduh + kode, gagal = it.gagal - kode) }
        scope.launch {
            val model = TranslateRemoteModel.Builder(kode).build()
            val syarat = DownloadConditions.Builder().apply { if (wifiSaja) requireWifi() }.build()
            runCatching { manager.download(model, syarat).await() }
                .onSuccess { _state.update { it.copy(terpasang = it.terpasang + kode, mengunduh = it.mengunduh - kode) } }
                .onFailure { e ->
                    Diagnostik.log("PAKET", "Unduh ${DaftarBahasa.nama(kode)} gagal: ${e.message}")
                    val pesan = if (wifiSaja) "Gagal mengunduh. Pastikan tersambung ke Wi-Fi, atau matikan \"Unduh hanya lewat Wi-Fi\"."
                    else "Gagal mengunduh. Periksa koneksi internet lalu coba lagi."
                    _state.update { it.copy(mengunduh = it.mengunduh - kode, gagal = it.gagal + (kode to pesan)) }
                }
        }
    }

    fun hapus(kode: String) {
        scope.launch {
            runCatching { manager.deleteDownloadedModel(TranslateRemoteModel.Builder(kode).build()).await() }
                .onSuccess { _state.update { it.copy(terpasang = it.terpasang - kode) } }
                .onFailure { e -> Diagnostik.log("PAKET", "Hapus ${DaftarBahasa.nama(kode)} gagal", e) }
        }
    }
}
