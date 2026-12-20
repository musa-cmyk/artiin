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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Keeps a long translation running when the app is in the background, with a progress notification. */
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
        if (intent?.action == AKSI_BERHENTI) Kerja.berhenti()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        ServiceCompat.startForeground(this, ID, notif(Kerja.state.value), type)
        if (wake == null) {
            wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "artiin:terjemah")
                .apply { acquire(3 * 3600_000L) }
            scope.launch {
                Kerja.state.map { Triple(it.berjalan, it.selesai, it.total) }.distinctUntilChanged().collect { (jalan, _, _) ->
                    val s = Kerja.state.value
                    val nm = getSystemService(NotificationManager::class.java)
                    if (jalan) nm.notify(ID, notif(s)) else selesai(s)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun selesai(s: StatusKerja) {
        val nm = getSystemService(NotificationManager::class.java)
        if (s.tuntas && s.dok != null) {
            nm.notify(ID_SELESAI, NotificationCompat.Builder(this, KANAL_SELESAI)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("Terjemahan selesai")
                .setContentText(s.dok.nama)
                .setContentIntent(bukaApp())
                .setAutoCancel(true).build())
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notif(s: StatusKerja): Notification {
        val berhenti = PendingIntent.getService(this, 1, Intent(this, LayananTerjemah::class.java).setAction(AKSI_BERHENTI),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this, KANAL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Menerjemahkan ${s.dok?.nama ?: "dokumen"}")
            .setContentText("${s.selesai} dari ${s.total} bagian · ${s.persen}%")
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
