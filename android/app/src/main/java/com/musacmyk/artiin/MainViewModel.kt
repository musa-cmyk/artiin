package com.musacmyk.artiin

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.musacmyk.artiin.dokumen.Jenis
import com.musacmyk.artiin.dokumen.OpsiSimpan
import com.musacmyk.artiin.kerja.Kerja
import com.musacmyk.artiin.komik.KerjaKomik
import com.musacmyk.artiin.web.TujuanUnduh
import com.musacmyk.artiin.web.Unduhan
import com.musacmyk.artiin.kerja.Mesin
import com.musacmyk.artiin.lang.DaftarBahasa
import com.musacmyk.artiin.lang.PaketBahasa
import com.musacmyk.artiin.standar.Diagnostik
import com.musacmyk.artiin.standar.Standar
import com.musacmyk.artiin.terjemah.DeteksiBahasa
import com.musacmyk.artiin.terjemah.GalatTerjemah
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class Tab { DOKUMEN, KOMIK, WEB, TEKS, BAHASA }

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("artiin", Context.MODE_PRIVATE)

    var tab by mutableStateOf(Tab.DOKUMEN)

    /** Source language; null = detect automatically. Shared by the document and text tabs. */
    var dari by mutableStateOf(prefs.getString("dari", null))
        private set
    var ke by mutableStateOf(prefs.getString("ke", "id") ?: "id")
        private set
    var wifiSaja by mutableStateOf(prefs.getBoolean("wifi_saja", false))
        private set
    var dwibahasa by mutableStateOf(prefs.getBoolean("dwibahasa", false))
        private set

    // Text tab
    var teksMasuk by mutableStateOf("")
    var teksHasil by mutableStateOf("")
        private set
    var teksTerdeteksi by mutableStateOf<String?>(null)
        private set
    var teksProses by mutableStateOf(false)
        private set
    var teksGalat by mutableStateOf<String?>(null)
        private set
    var teksPerluPaket by mutableStateOf<String?>(null)
        private set
    private var teksJob: Job? = null

    fun pilihDari(kode: String?) {
        dari = kode
        prefs.edit().putString("dari", kode).apply()
    }

    fun pilihKe(kode: String) {
        ke = kode
        prefs.edit().putString("ke", kode).apply()
    }

    /** Swapping needs a known source; with auto-detect the last detected language is used. */
    fun tukar() {
        val asal = dari ?: teksTerdeteksi ?: Kerja.state.value.dari ?: KerjaKomik.state.value.dari ?: return
        val lamaKe = ke
        pilihKe(asal)
        pilihDari(lamaKe)
        if (teksHasil.isNotBlank()) { teksMasuk = teksHasil; teksHasil = ""; teksTerdeteksi = null }
    }

    fun aturWifiSaja(v: Boolean) { wifiSaja = v; prefs.edit().putBoolean("wifi_saja", v).apply() }

    fun aturDwibahasa(v: Boolean) { dwibahasa = v; prefs.edit().putBoolean("dwibahasa", v).apply() }

    fun unduhPaket(kode: String) = PaketBahasa.unduh(kode, wifiSaja)

    // ------------------------------------------------------------ documents
    fun bukaDokumen(uri: Uri) {
        tab = Tab.DOKUMEN
        Kerja.buka(getApplication(), uri)
    }

    fun bukaBanyak(uris: List<Uri>) {
        tab = Tab.DOKUMEN
        Kerja.bukaBanyak(getApplication(), uris)
    }

    /** Output format for documents that offer a choice (PDF → PDF or Word). */
    var format by mutableStateOf(prefs.getString("format", null)?.let { runCatching { Jenis.valueOf(it) }.getOrNull() })
        private set

    fun aturFormat(j: Jenis) { format = j; prefs.edit().putString("format", j.name).apply() }

    private fun opsi() = OpsiSimpan(dwibahasa, format)

    fun mulaiDokumen() = Kerja.mulai(getApplication(), dari, ke, opsi())

    fun simpanDokumen() = Kerja.simpan(getApplication(), opsi())

    // ------------------------------------------------------------ comics & pictures
    fun bukaKomik(uris: List<Uri>) {
        tab = Tab.KOMIK
        KerjaKomik.buka(getApplication(), uris)
    }

    fun mulaiKomik() = KerjaKomik.mulai(getApplication(), dari, ke, KerjaKomik.state.value.format)

    // ------------------------------------------------------------ links & web
    /** A page the browser tab should open next. */
    var webMinta by mutableStateOf<String?>(null)
    var tampilLink by mutableStateOf(false)

    /** A link to a file is downloaded and opened in the right tab; a web page opens in the browser tab. */
    fun bukaLink(link: String) {
        tampilLink = false
        Unduhan.unduh(getApplication(), link) { t ->
            when (t) {
                is TujuanUnduh.Dokumen -> bukaDokumen(t.uri)
                is TujuanUnduh.Komik -> bukaKomik(listOf(t.uri))
                is TujuanUnduh.Halaman -> { tab = Tab.WEB; webMinta = t.url }
            }
        }
    }

    // ------------------------------------------------------------ text
    fun terimaTeks(teks: String) {
        Unduhan.linkDari(teks)?.let { return bukaLink(it) }
        tab = Tab.TEKS
        teksMasuk = teks
        teksHasil = ""
        terjemahTeks()
    }

    fun terjemahTeks() {
        val masuk = teksMasuk
        if (masuk.isBlank()) return
        teksJob?.cancel()
        teksGalat = null
        teksPerluPaket = null
        teksProses = true
        teksJob = viewModelScope.launch {
            try {
                val sumber = dari ?: DeteksiBahasa.kenali(masuk)
                    ?: throw GalatTerjemah("Bahasa teks tidak bisa dikenali. Pilih bahasa asalnya secara manual.")
                teksTerdeteksi = if (dari == null) sumber else null
                listOf(sumber, ke).firstOrNull { !PaketBahasa.terpasang(it) }?.let { k ->
                    teksPerluPaket = k
                    throw GalatTerjemah(
                        if (k == sumber && dari == null) "Teks ini berbahasa ${DaftarBahasa.nama(k)}. Unduh paketnya dulu."
                        else "Paket bahasa ${DaftarBahasa.nama(k)} belum diunduh."
                    )
                }
                teksHasil = Mesin.terjemahkan(masuk, sumber, ke)
                Standar.recordSuccess()
            } catch (e: GalatTerjemah) {
                teksGalat = e.message
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                Diagnostik.log("TEKS", "Terjemah teks gagal", e)
                teksGalat = "Terjadi kesalahan (${e.javaClass.simpleName})."
            } finally {
                teksProses = false
            }
        }
    }

    fun hapusTeks() {
        teksJob?.cancel()
        teksMasuk = ""
        teksHasil = ""
        teksTerdeteksi = null
        teksGalat = null
        teksPerluPaket = null
    }
}
