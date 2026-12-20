package com.musacmyk.artiin.layar

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.IntentCompat
import com.musacmyk.artiin.MainActivity
import com.musacmyk.artiin.R
import com.musacmyk.artiin.kerja.Mesin
import com.musacmyk.artiin.komik.Ocr
import com.musacmyk.artiin.komik.PenataTeks
import com.musacmyk.artiin.lang.DaftarBahasa
import com.musacmyk.artiin.lang.PaketBahasa
import com.musacmyk.artiin.standar.Diagnostik
import com.musacmyk.artiin.terjemah.DeteksiBahasa
import com.musacmyk.artiin.terjemah.GalatTerjemah
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Screen translation: a floating button over any app. Tapping it takes a picture of the screen
 * (with Android's screen-capture permission), reads the text, and shows the translated screen on
 * top; tap the result to close it. Long-press the button to turn it off.
 */
class LayananLayar : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var wm: WindowManager
    private var projection: MediaProjection? = null
    private var vd: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var lebar = 0
    private var tinggi = 0
    private var gelembung: TextView? = null
    private var hasil: ImageView? = null
    private var sibuk = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WindowManager::class.java)
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(KANAL, "Terjemah layar", NotificationManager.IMPORTANCE_LOW))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == AKSI_MATI) {
            stopSelf()
            return START_NOT_STICKY
        }
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else 0
        ServiceCompat.startForeground(this, ID, notif(), type)
        if (projection != null) return START_NOT_STICKY
        val kode = intent?.getIntExtra(EXTRA_KODE, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        val data = intent?.let { IntentCompat.getParcelableExtra(it, EXTRA_DATA, Intent::class.java) }
        if (kode != Activity.RESULT_OK || data == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            val mpm = getSystemService(MediaProjectionManager::class.java)
            val p = mpm.getMediaProjection(kode, data) ?: throw IllegalStateException("izin ditolak")
            p.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { stopSelf() }
            }, Handler(Looper.getMainLooper()))
            projection = p
            siapkanLayar()
            tampilkanGelembung()
            _aktif.value = true
        } catch (e: Exception) {
            Diagnostik.log("LAYAR", "Terjemah layar gagal dimulai", e)
            Toast.makeText(this, "Terjemah layar tidak bisa dimulai.", Toast.LENGTH_LONG).show()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun ukuranLayar(): Triple<Int, Int, Int> {
        val dpi = resources.displayMetrics.densityDpi
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.currentWindowMetrics.bounds
            Triple(b.width(), b.height(), dpi)
        } else {
            val m = DisplayMetrics()
            @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(m)
            Triple(m.widthPixels, m.heightPixels, dpi)
        }
    }

    /** One virtual display for the whole session (Android 14 allows only one per permission). */
    @SuppressLint("WrongConstant")
    private fun siapkanLayar() {
        val (w, h, dpi) = ukuranLayar()
        lebar = w; tinggi = h
        val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        val lama = reader
        reader = r
        val v = vd
        if (v == null) {
            vd = projection!!.createVirtualDisplay("artiin-layar", w, h, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, null)
        } else {
            v.resize(w, h, dpi)
            v.surface = r.surface
        }
        lama?.close()
    }

    @SuppressLint("ClickableViewAccessibility", "SetTextI18n")
    private fun tampilkanGelembung() {
        val d = resources.displayMetrics.density
        val ukuran = (54 * d).toInt()
        val v = TextView(this).apply {
            text = "A文"
            textSize = 15f
            setTextColor(Color.rgb(198, 244, 50))
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.rgb(20, 33, 61)) }
            elevation = 8 * d
            contentDescription = "Terjemahkan layar"
        }
        val lp = WindowManager.LayoutParams(ukuran, ukuran, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (resources.displayMetrics.widthPixels - ukuran - 12 * d).toInt()
            y = (resources.displayMetrics.heightPixels * 0.35f).toInt()
        }
        var awalX = 0; var awalY = 0; var sentuhX = 0f; var sentuhY = 0f; var geser = false; var waktu = 0L
        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    awalX = lp.x; awalY = lp.y; sentuhX = e.rawX; sentuhY = e.rawY; geser = false; waktu = System.currentTimeMillis()
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - sentuhX; val dy = e.rawY - sentuhY
                    if (abs(dx) > 12 * d || abs(dy) > 12 * d) geser = true
                    if (geser) { lp.x = awalX + dx.toInt(); lp.y = awalY + dy.toInt(); wm.updateViewLayout(v, lp) }
                }
                MotionEvent.ACTION_UP -> if (!geser) {
                    if (System.currentTimeMillis() - waktu > 700) {
                        Toast.makeText(this, "Terjemah layar dimatikan", Toast.LENGTH_SHORT).show()
                        stopSelf()
                    } else terjemahkan()
                }
            }
            true
        }
        wm.addView(v, lp)
        gelembung = v
    }

    private fun terjemahkan() {
        if (sibuk) return
        tutupHasil()
        sibuk = true
        val g = gelembung
        scope.launch {
            try {
                // Hide the button so it is not in the picture, then take the next frame.
                reader?.acquireLatestImage()?.close()
                g?.visibility = View.INVISIBLE
                val bmp = tangkap()
                g?.visibility = View.VISIBLE
                g?.text = "…"
                if (bmp == null) {
                    Toast.makeText(this@LayananLayar, "Layar tidak bisa ditangkap. Coba lagi.", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val berhasil = withContext(Dispatchers.Default) { proses(bmp) }
                if (berhasil) tampilkanHasil(bmp) else bmp.recycle()
            } catch (e: GalatTerjemah) {
                Toast.makeText(this@LayananLayar, e.message, Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Diagnostik.log("LAYAR", "Terjemah layar gagal", e)
                Toast.makeText(this@LayananLayar, "Gagal menerjemahkan layar.", Toast.LENGTH_SHORT).show()
            } finally {
                g?.visibility = View.VISIBLE
                g?.text = "A文"
                sibuk = false
            }
        }
    }

    private suspend fun tangkap(): Bitmap? {
        val (w, h, _) = ukuranLayar()
        if (w != lebar || h != tinggi) { siapkanLayar(); delay(300) } // rotated
        delay(220)
        repeat(8) {
            val img = reader?.acquireLatestImage()
            if (img != null) {
                return try {
                    val plane = img.planes[0]
                    val px = plane.pixelStride
                    val lebarBaris = plane.rowStride / px
                    val penuh = Bitmap.createBitmap(lebarBaris, img.height, Bitmap.Config.ARGB_8888)
                    penuh.copyPixelsFromBuffer(plane.buffer)
                    if (lebarBaris == img.width) penuh
                    else {
                        // Rows carry padding: crop it off into a new drawable bitmap.
                        val potong = Bitmap.createBitmap(img.width, img.height, Bitmap.Config.ARGB_8888)
                        android.graphics.Canvas(potong).drawBitmap(penuh, 0f, 0f, null)
                        penuh.recycle()
                        potong
                    }
                } finally {
                    img.close()
                }
            }
            delay(100)
        }
        return null
    }

    /** Reads, translates and paints the translations onto [bmp]. False when there was no text. */
    private suspend fun proses(bmp: Bitmap): Boolean {
        val prefs = getSharedPreferences("artiin", Context.MODE_PRIVATE)
        val pilihan = prefs.getString("dari", null)
        val ke = prefs.getString("ke", "id") ?: "id"
        if (!PaketBahasa.terpasang(ke)) throw GalatTerjemah("Paket bahasa ${DaftarBahasa.nama(ke)} belum diunduh. Buka Artiin → tab Bahasa.")
        if (pilihan != null && Ocr.tidakDidukung(pilihan)) throw GalatTerjemah("Teks berbahasa ${DaftarBahasa.nama(pilihan)} di layar belum bisa dibaca.")
        Ocr.siapkan(this, pilihan)
        val kotak = Ocr.baca(bmp, pilihan)
        if (kotak.isEmpty()) throw GalatTerjemah("Tidak ada teks yang terbaca di layar.")
        val src: String = pilihan ?: DeteksiBahasa.kenali(kotak.joinToString(" ") { it.asli })
            ?: throw GalatTerjemah("Bahasa di layar tidak bisa dikenali. Pilih bahasa asal di Artiin.")
        if (!PaketBahasa.terpasang(src)) throw GalatTerjemah("Teks di layar berbahasa ${DaftarBahasa.nama(src)}. Unduh paketnya di Artiin → tab Bahasa.")
        if (src == ke) throw GalatTerjemah("Teks di layar sudah berbahasa ${DaftarBahasa.nama(ke)}.")
        PenataTeks.gambar(bmp, kotak.map { it.copy(terjemahan = Mesin.terjemahkan(it.asli, src, ke)) })
        return true
    }

    /** Shows the translated screenshot exactly over the screen; tap anywhere to close. */
    private fun tampilkanHasil(bmp: Bitmap) {
        val v = ImageView(this).apply {
            scaleType = ImageView.ScaleType.MATRIX
            setImageBitmap(bmp)
            setOnClickListener { tutupHasil() }
            contentDescription = "Hasil terjemahan layar. Ketuk untuk menutup."
        }
        val lp = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        wm.addView(v, lp)
        // The window may start below the status bar: shift the picture so every pixel sits where it was.
        v.post {
            val loc = IntArray(2)
            v.getLocationOnScreen(loc)
            v.imageMatrix = Matrix().apply { setTranslate(-loc[0].toFloat(), -loc[1].toFloat()) }
        }
        hasil = v
        // Keep the button above the result.
        gelembung?.let { g -> runCatching { wm.removeView(g); wm.addView(g, g.layoutParams) } }
    }

    private fun tutupHasil() {
        hasil?.let { v ->
            runCatching { wm.removeView(v) }
            ((v.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap)?.recycle()
        }
        hasil = null
    }

    private fun notif(): Notification {
        val mati = PendingIntent.getService(this, 2, Intent(this, LayananLayar::class.java).setAction(AKSI_MATI),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val buka = PendingIntent.getActivity(this, 3, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, KANAL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Terjemah layar aktif")
            .setContentText("Ketuk tombol A文 untuk menerjemahkan layar. Tahan tombolnya untuk mematikan.")
            .setOngoing(true)
            .setContentIntent(buka)
            .addAction(0, "Matikan", mati)
            .build()
    }

    override fun onDestroy() {
        _aktif.value = false
        tutupHasil()
        gelembung?.let { runCatching { wm.removeView(it) } }
        gelembung = null
        runCatching { vd?.release() }
        runCatching { reader?.close() }
        runCatching { projection?.stop() }
        projection = null
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val KANAL = "layar"
        private const val ID = 9
        const val EXTRA_KODE = "kode"
        const val EXTRA_DATA = "data"
        const val AKSI_MATI = "mati"
        private val _aktif = MutableStateFlow(false)
        val aktif: StateFlow<Boolean> = _aktif
    }
}
