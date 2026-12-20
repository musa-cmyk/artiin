package com.musacmyk.artiin.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musacmyk.artiin.MainViewModel
import com.musacmyk.artiin.lang.Bahasa
import com.musacmyk.artiin.lang.PaketBahasa
import com.musacmyk.artiin.terjemah.Glosarium

/** Kelola Bahasa: the user picks which language packs live on the phone. */
@Composable
fun BahasaTab(vm: MainViewModel, pad: PaddingValues) {
    val paket by PaketBahasa.state.collectAsState()
    var cari by remember { mutableStateOf("") }
    var hapus by remember { mutableStateOf<Bahasa?>(null) }
    var glosarium by remember { mutableStateOf(false) }
    val jumlahIstilah by Glosarium.daftar.collectAsState()
    val daftar = urutkan(paket, cari)
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 8.dp,
            bottom = pad.calculateBottomPadding() + 32.dp),
    ) {
        item {
            Panel {
                Label("Kelola bahasa")
                Spacer(Modifier.size(6.dp))
                Text("${paket.terpasang.size} bahasa terpasang", style = MaterialTheme.typography.titleLarge)
                Text("Sekitar ${paket.terpasang.size * PaketBahasa.PERKIRAAN_MB} MB. Setiap bahasa ±${PaketBahasa.PERKIRAAN_MB} MB, " +
                    "diunduh sekali lalu bisa dipakai tanpa internet.",
                    fontSize = 13.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.size(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Unduh hanya lewat Wi-Fi", fontSize = 14.sp)
                        Text("Hemat kuota data seluler", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(vm.wifiSaja, vm::aturWifiSaja)
                }
            }
            Spacer(Modifier.size(12.dp))
            Panel(padding = PaddingValues(start = 18.dp, top = 12.dp, bottom = 12.dp, end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Glosarium", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(if (jumlahIstilah.isEmpty()) "Atur istilah yang tidak boleh diterjemahkan bebas"
                            else "${jumlahIstilah.size} istilah", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { glosarium = true }) { Text("Atur") }
                }
            }
            Spacer(Modifier.size(14.dp))
            OutlinedTextField(cari, { cari = it }, placeholder = { Text("Cari bahasa") }, singleLine = true,
                shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.size(8.dp))
        }
        items(daftar, key = { it.kode }) { b ->
            val ada = b.kode in paket.terpasang
            val unduh = b.kode in paket.mengunduh
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(b.nama, fontSize = 16.sp, fontWeight = if (ada) FontWeight.SemiBold else FontWeight.Normal)
                    val gagal = paket.gagal[b.kode]
                    Text(
                        when {
                            ada -> "Terpasang"
                            unduh -> "Mengunduh…"
                            gagal != null -> gagal
                            else -> "±${PaketBahasa.PERKIRAAN_MB} MB"
                        } + (if (b.rtl) " · kanan ke kiri" else ""),
                        fontSize = 12.sp, lineHeight = 16.sp,
                        color = if (gagal != null && !ada) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                when {
                    unduh -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    ada -> TextButton(onClick = { hapus = b }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
                    else -> OutlinedButton(onClick = { vm.unduhPaket(b.kode) }, shape = RoundedCornerShape(10.dp)) { Text("Unduh") }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Text("Terjemahan antara dua bahasa yang bukan Inggris (misalnya Arab ↔ Indonesia) melewati bahasa Inggris " +
                    "di dalam mesin, jadi hasilnya bisa sedikit kurang halus.",
                    fontSize = 12.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(12.dp))
            }
        }
    }
    if (glosarium) LembarGlosarium(vm.ke, onTutup = { glosarium = false })
    hapus?.let { b ->
        AlertDialog(
            onDismissRequest = { hapus = null },
            title = { Text("Hapus ${b.nama}?") },
            text = { Text("Paket ini dihapus dari HP (±${PaketBahasa.PERKIRAAN_MB} MB). Anda bisa mengunduhnya lagi kapan saja.") },
            confirmButton = { TextButton(onClick = { PaketBahasa.hapus(b.kode); hapus = null }) { Text("Hapus") } },
            dismissButton = { TextButton(onClick = { hapus = null }) { Text("Batal") } },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }
}
