package com.musacmyk.artiin

import android.app.Application
import com.musacmyk.artiin.lang.PaketBahasa
import com.musacmyk.artiin.standar.Diagnostik
import com.musacmyk.artiin.standar.Standar
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class ArtiinApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Diagnostik.init(this) { mapOf("Paket" to PaketBahasa.state.value.terpasang.sorted().joinToString(", ").ifBlank { "-" }) }
        Standar.init(this)
        PDFBoxResourceLoader.init(this)
        PaketBahasa.muatUlang()
    }
}
