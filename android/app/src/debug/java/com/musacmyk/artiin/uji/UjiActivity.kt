package com.musacmyk.artiin.uji

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import com.musacmyk.artiin.layar.LayananLayar

/** Test builds only: stands in for "another app" and starts Terjemah layar like the real button does. */
class UjiActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (intent.getBooleanExtra("terlindungi", false)) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val html = intent.getStringExtra("html")
        if (html != null) setContentView(android.webkit.WebView(this).apply {
            settings.useWideViewPort = true
            loadDataWithBaseURL("https://contoh.invalid/", html, "text/html", "utf-8", null)
        }) else setContentView(TextView(this).apply {
            text = intent.getStringExtra("teks")
            textSize = 24f
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(48, 48, 48, 48)
        })
        if (intent.getBooleanExtra("rekam", false)) startActivityForResult(LayananLayar.mintaRekam(this), 1)
    }

    override fun onActivityResult(kode: Int, hasil: Int, data: Intent?) {
        super.onActivityResult(kode, hasil, data)
        if (hasil == RESULT_OK && data != null) startForegroundService(Intent(this, LayananLayar::class.java)
            .putExtra(LayananLayar.EXTRA_KODE, hasil).putExtra(LayananLayar.EXTRA_DATA, data))
    }
}
