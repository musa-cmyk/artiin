package com.musacmyk.artiin.ui

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.musacmyk.artiin.MainViewModel
import com.musacmyk.artiin.web.WebKerja

/** Browser tab: open a site, then translate its text or its comic pictures in place. */
@Composable
fun WebTab(vm: MainViewModel, pad: PaddingValues) {
    val w by WebKerja.state.collectAsState()
    val context = LocalContext.current
    val fokus = LocalFocusManager.current
    var alamat by remember { mutableStateOf(w.url) }
    var mengetik by remember { mutableStateOf(false) }
    if (!mengetik && alamat != w.url) alamat = w.url

    LaunchedEffect(vm.webMinta) {
        vm.webMinta?.let { WebKerja.buka(it); vm.webMinta = null }
    }
    BackHandler(enabled = w.bisaMundur) { WebKerja.mundur() }

    Column(Modifier.fillMaxSize().padding(top = pad.calculateTopPadding(), bottom = pad.calculateBottomPadding()).imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (w.bisaMundur) IconButton(onClick = { WebKerja.mundur() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") }
            OutlinedTextField(
                alamat, { alamat = it; mengetik = true },
                placeholder = { Text("Ketik alamat situs atau cari") }, singleLine = true,
                shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f),
                textStyle = MaterialTheme.typography.bodyMedium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { mengetik = false; fokus.clearFocus(); WebKerja.buka(alamat) }),
            )
            if (w.url.isNotEmpty()) IconButton(onClick = { WebKerja.muatUlang() }) { Icon(Icons.Filled.Refresh, "Muat ulang") }
        }
        if (w.muat < 100 && w.url.isNotEmpty()) LinearProgressIndicator(progress = { w.muat / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp)) {
            AndroidView(
                factory = { ctx -> WebKerja.webView(ctx).also { (it.parent as? ViewGroup)?.removeView(it) } },
                modifier = Modifier.fillMaxSize(),
            )
            if (w.url.isEmpty()) Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.padding(24.dp)) {
                    Label("Web & komik online")
                    Spacer(Modifier.size(8.dp))
                    Text("Buka situs, lalu terjemahkan di tempat.", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.size(8.dp))
                    Text("• Terjemahkan teks: isi artikel atau halaman web diganti terjemahannya.\n" +
                        "• Terjemahkan komik: gambar komik atau webtoon yang sudah tampil dibaca, diterjemahkan, dan ditimpa. " +
                        "Gulir ke bawah lalu tekan lagi untuk gambar berikutnya.\n" +
                        "• Ketuk Asli untuk membandingkan.\n\n" +
                        "Gunakan untuk bacaan pribadi. Situs yang melindungi gambarnya tidak bisa diterjemahkan.",
                        fontSize = 13.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                w.galat?.let { g ->
                    Pesan(g) {
                        Row {
                            w.perluPaket?.let { TombolUnduhPaket(it, vm) }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = WebKerja::tutupGalat) { Text("Tutup") }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                BarisBahasa(vm, terdeteksi = if (vm.dari == null) w.dari else null)
                Spacer(Modifier.height(8.dp))
                if (w.berjalan) Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(w.tahap ?: "Memproses…", fontSize = 13.sp, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = WebKerja::berhenti, shape = RoundedCornerShape(10.dp)) { Text("Berhenti") }
                } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val aktif = w.url.isNotEmpty() && w.muat >= 60
                    Tombol("Teks", Modifier.weight(1f), enabled = aktif) { WebKerja.terjemahTeks(context, vm.dari, vm.ke) }
                    Tombol("Komik", Modifier.weight(1f), enabled = aktif) { WebKerja.terjemahGambar(context, vm.dari, vm.ke) }
                    if (w.teksSelesai > 0 || w.gambarSelesai > 0) OutlinedButton(
                        onClick = { WebKerja.tampilkan(if (w.tampil == "asli") "terjemahan" else "asli") },
                        shape = RoundedCornerShape(12.dp), modifier = Modifier.height(48.dp),
                    ) { Text(if (w.tampil == "asli") "Terjemahan" else "Asli") }
                }
                if (!w.berjalan && WebKerja.adaGambar && w.gambarSelesai > 0) TextButton(
                    onClick = { vm.bukaKomik(WebKerja.gambarAsli(context)) }, contentPadding = PaddingValues(0.dp),
                ) { Text("Simpan komik ini (buka di tab Komik)", fontSize = 13.sp) }
            }
        }
    }
}
