package com.musacmyk.artiin.kerja

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.musacmyk.artiin.MainActivity
import com.musacmyk.artiin.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import com.musacmyk.artiin.komik.KerjaKomik
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Keeps a long translation running when the app is in the background, with a progress notification. */
/** What the notification shows, from whichever job (document or comic) is running. */
private data class Progres(val jalan: Boolean, val judul: String, val selesai: Int, val total: Int, val tuntas: Boolean, val satuan: String) {
    val persen get() = if (total == 0) 0 else selesai * 100 / total
}

private fun progresSekarang(d: StatusKerja, k: com.musacmyk.artiin.komik.StatusKomik): Progres = when {
    k.berjalan -> Progres(true, k.sumber?.nama ?: "komik", k.selesai, k.total, k.tuntas, "halaman")
    d.berjalan -> Progres(true, d.dok?.nama ?: "dokumen", d.selesai, d.total, d.tuntas, "bagian")
    k.tuntas && k.hasil.isNotEmpty() && k.sumber != null -> Progres(false, k.sumber.nama, k.selesai, k.total, true, "halaman")
    else -> Progres(false, d.dok?.nama ?: "", d.selesai, d.total, d.tuntas, "bagian")
}

class LayananTerjemah : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(KANAL, "Proses terjemahan", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel(KANAL_SELESAI, "Terjemahan selesai", NotificationManager.IMPORTANCE_DEFAULT))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == AKSI_BERHENTI) { Kerja.berhenti(); KerjaKomik.berhenti() }
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        ServiceCompat.startForeground(this, ID, notif(progresSekarang(Kerja.state.value, KerjaKomik.state.value)), type)
        if (wake == null) {
            wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "artiin:terjemah")
                .apply { acquire(3 * 3600_000L) }
            scope.launch {
                combine(Kerja.state, KerjaKomik.state, ::progresSekarang).distinctUntilChanged().collect { p ->
                    val nm = getSystemService(NotificationManager::class.java)
                    if (p.jalan) nm.notify(ID, notif(p)) else selesai(p)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun selesai(s: Progres) {
        val nm = getSystemService(NotificationManager::class.java)
        if (s.tuntas && s.judul.isNotBlank()) {
            nm.notify(ID_SELESAI, NotificationCompat.Builder(this, KANAL_SELESAI)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("Terjemahan selesai")
                .setContentText(s.judul)
                .setContentIntent(bukaApp())
                .setAutoCancel(true).build())
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notif(s: Progres): Notification {
        val berhenti = PendingIntent.getService(this, 1, Intent(this, LayananTerjemah::class.java).setAction(AKSI_BERHENTI),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this, KANAL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Menerjemahkan ${s.judul}")
            .setContentText("${s.selesai} dari ${s.total} ${s.satuan} · ${s.persen}%")
            .setProgress(maxOf(s.total, 1), s.selesai, s.total == 0)
            .setOngoing(true).setOnlyAlertOnce(true)
            .setContentIntent(bukaApp())
            .addAction(0, "Berhenti", berhenti)
            .build()
    }

    private fun bukaApp() = PendingIntent.getActivity(this, 0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)

    override fun onDestroy() {
        scope.cancel()
        wake?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    companion object {
        private const val KANAL = "proses"
        private const val KANAL_SELESAI = "selesai"
        private const val ID = 7
        private const val ID_SELESAI = 8
        const val AKSI_BERHENTI = "berhenti"
    }
}
