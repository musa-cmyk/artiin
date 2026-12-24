package com.musacmyk.artiin.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.musacmyk.artiin.MainViewModel
import com.musacmyk.artiin.layar.LayananLayar

/** Turns the floating "translate the screen" button on or off. */
@Composable
fun PanelLayar(vm: MainViewModel) {
    val context = LocalContext.current
    val aktif by LayananLayar.aktif.collectAsState()
    var jelaskanIzin by remember { mutableStateOf(false) }
    val rekam = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val data = r.data
        if (r.resultCode == Activity.RESULT_OK && data != null) {
            ContextCompat.startForegroundService(context, Intent(context, LayananLayar::class.java)
                .putExtra(LayananLayar.EXTRA_KODE, r.resultCode).putExtra(LayananLayar.EXTRA_DATA, data))
        }
    }
    Panel {
        Label("Terjemah layar")
        Spacer(Modifier.size(6.dp))
        Text(if (aktif) "Tombol A文 sedang aktif" else "Terjemahkan apa pun di layar", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text("Tombol mengambang di atas aplikasi lain: aplikasi komik, Chrome, media sosial. Ketuk tombolnya untuk melihat " +
            "terjemahan layar saat itu; ketuk lagi untuk menutup. Tahan tombolnya untuk mematikan. Memakai bahasa di bawah ini.",
            fontSize = 13.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(12.dp))
        BarisBahasa(vm, terdeteksi = null)
        Spacer(Modifier.size(12.dp))
        if (aktif) OutlinedButton(onClick = {
            context.startService(Intent(context, LayananLayar::class.java).setAction(LayananLayar.AKSI_MATI))
        }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) { Text("Matikan tombol mengambang") }
        else Tombol("Aktifkan tombol mengambang", Modifier.fillMaxWidth()) {
            if (!Settings.canDrawOverlays(context)) jelaskanIzin = true
            else rekam.launch(LayananLayar.mintaRekam(context))
        }
        Text("Aplikasi yang melindungi layarnya (misalnya aplikasi bank atau sebagian aplikasi komik berbayar) " +
            "akan tertangkap hitam dan tidak bisa diterjemahkan.", fontSize = 11.sp, lineHeight = 15.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
    }
    if (jelaskanIzin) AlertDialog(
        onDismissRequest = { jelaskanIzin = false },
        title = { Text("Izinkan tampil di atas aplikasi lain") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Nyalakan izin \"Tampilkan di atas aplikasi lain\" untuk Artiin, lalu kembali ke sini dan tekan Aktifkan lagi. " +
                    "Setelah itu Android menanyakan izin merekam layar. Layar hanya ditangkap saat Anda mengetuk tombol A文, dan tidak disimpan.",
                    fontSize = 14.sp, lineHeight = 20.sp)
                Spacer(Modifier.size(12.dp))
                Tombol("Buka izin", Modifier.fillMaxWidth()) {
                    bukaSetelan(context, Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                }
                Spacer(Modifier.size(16.dp))
                Text("Muncul peringatan akses ditolak?", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("Android 15 ke atas menahan izin ini untuk aplikasi yang dipasang dari file APK. Cara membukanya:\n" +
                    "1. Tekan OK pada peringatan itu.\n" +
                    "2. Buka Info aplikasi lewat tombol di bawah.\n" +
                    "3. Ketuk titik tiga (⋮) di kanan atas, pilih \"Izinkan setelan terbatas\". Di sebagian HP pilihan ini ada langsung di halamannya.\n" +
                    "4. Kembali ke sini dan tekan Buka izin lagi.",
                    fontSize = 13.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.size(8.dp))
                OutlinedButton(onClick = { bukaSetelan(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS) },
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) { Text("Buka Info aplikasi") }
            }
        },
        confirmButton = { TextButton(onClick = { jelaskanIzin = false }) { Text("Tutup") } },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

private fun bukaSetelan(context: android.content.Context, halaman: String) {
    runCatching { context.startActivity(Intent(halaman, Uri.parse("package:" + context.packageName))) }
}
