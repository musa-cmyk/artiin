package com.musacmyk.artiin.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musacmyk.artiin.MainViewModel
import com.musacmyk.artiin.lang.Bahasa
import com.musacmyk.artiin.lang.DaftarBahasa
import com.musacmyk.artiin.lang.PaketBahasa
import com.musacmyk.artiin.lang.StatusPaket

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(padding), content = content)
    }
}

@Composable
fun Label(teks: String) {
    Text(teks.uppercase(), fontSize = 11.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun Pesan(teks: String, galat: Boolean = true, aksi: (@Composable () -> Unit)? = null) {
    Surface(
        color = if (galat) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(teks, fontSize = 13.sp, lineHeight = 18.sp,
                color = if (galat) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer)
            aksi?.invoke()
        }
    }
}

/** "Unduh paket X" button with live progress, used wherever a missing pack blocks the user. */
@Composable
fun TombolUnduhPaket(kode: String, vm: MainViewModel) {
    val paket by PaketBahasa.state.collectAsState()
    when {
        kode in paket.terpasang -> Text("✓ ${DaftarBahasa.nama(kode)} sudah terpasang", fontSize = 13.sp,
            color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 6.dp))
        kode in paket.mengunduh -> Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
            Text("Mengunduh ${DaftarBahasa.nama(kode)}…", fontSize = 13.sp)
        }
        else -> OutlinedButton(onClick = { vm.unduhPaket(kode) }, shape = RoundedCornerShape(10.dp), modifier = Modifier.padding(top = 6.dp)) {
            Text("Unduh ${DaftarBahasa.nama(kode)} (±${PaketBahasa.PERKIRAAN_MB} MB)")
        }
    }
}

/** From [⇄] To row. Tapping a side opens the language sheet. */
@Composable
fun BarisBahasa(vm: MainViewModel, terdeteksi: String?) {
    var pilih by remember { mutableStateOf<String?>(null) } // "dari" or "ke"
    Row(verticalAlignment = Alignment.CenterVertically) {
        Pemilih(
            label = "Dari",
            nilai = vm.dari?.let(DaftarBahasa::nama) ?: ("Deteksi otomatis" + (terdeteksi?.let { " · ${DaftarBahasa.nama(it)}" } ?: "")),
            modifier = Modifier.weight(1f),
        ) { pilih = "dari" }
        TextButton(onClick = vm::tukar, enabled = vm.dari != null || terdeteksi != null) { Text("⇄", fontSize = 20.sp) }
        Pemilih(label = "Ke", nilai = DaftarBahasa.nama(vm.ke), modifier = Modifier.weight(1f)) { pilih = "ke" }
    }
    when (pilih) {
        "dari" -> LembarBahasa("Bahasa asal", vm.dari, bolehOtomatis = true, vm = vm, onTutup = { pilih = null }) { vm.pilihDari(it) }
        "ke" -> LembarBahasa("Terjemahkan ke", vm.ke, bolehOtomatis = false, vm = vm, onTutup = { pilih = null }) { it?.let(vm::pilihKe) }
    }
}

@Composable
private fun Pemilih(label: String, nilai: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(nilai, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f))
                Icon(Icons.Filled.KeyboardArrowDown, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * Language sheet. Only downloaded languages can be chosen; others show an "Unduh" button so the
 * user decides what gets installed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LembarBahasa(
    judul: String, terpilih: String?, bolehOtomatis: Boolean, vm: MainViewModel,
    onTutup: () -> Unit, onPilih: (String?) -> Unit,
) {
    val paket by PaketBahasa.state.collectAsState()
    var cari by remember { mutableStateOf("") }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onTutup, sheetState = sheet, containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(judul, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(cari, { cari = it }, placeholder = { Text("Cari bahasa") }, singleLine = true,
                shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
        }
        val daftar = urutkan(paket, cari)
        LazyColumn(Modifier.fillMaxWidth().navigationBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (bolehOtomatis && cari.isBlank()) item {
                BarisPilihan("Deteksi otomatis", "Artiin mengenali bahasa asalnya", terpilih == null, true, onClick = { onPilih(null); onTutup() })
            }
            items(daftar, key = { it.kode }) { b ->
                val ada = b.kode in paket.terpasang
                BarisPilihan(
                    b.nama,
                    when {
                        ada -> "Terpasang"
                        b.kode in paket.mengunduh -> "Mengunduh…"
                        else -> paket.gagal[b.kode] ?: "Belum diunduh · ±${PaketBahasa.PERKIRAAN_MB} MB"
                    },
                    b.kode == terpilih, ada,
                    onUnduh = if (ada || b.kode in paket.mengunduh) null else { { vm.unduhPaket(b.kode) } },
                ) { onPilih(b.kode); onTutup() }
            }
        }
    }
}

/** Downloaded first, then popular, then the rest alphabetically. */
fun urutkan(paket: StatusPaket, cari: String): List<Bahasa> {
    val q = cari.trim().lowercase()
    return DaftarBahasa.semua.filter { q.isEmpty() || it.nama.lowercase().contains(q) || it.kode == q }
        .sortedWith(compareBy<Bahasa>({ it.kode !in paket.terpasang }, { DaftarBahasa.POPULER.indexOf(it.kode).let { i -> if (i < 0) 99 else i } }, { it.nama }))
}

@Composable
private fun BarisPilihan(
    nama: String, ket: String, terpilih: Boolean, bisaDipilih: Boolean,
    onUnduh: (() -> Unit)? = null, onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = bisaDipilih, onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(nama, fontSize = 16.sp, fontWeight = if (terpilih) FontWeight.SemiBold else FontWeight.Normal,
                color = if (bisaDipilih) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(ket, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (terpilih) Icon(Icons.Filled.Check, "Terpilih", tint = MaterialTheme.colorScheme.secondary)
        if (onUnduh != null) TextButton(onClick = onUnduh) { Text("Unduh") }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(horizontal = 20.dp))
}

@Composable
fun Tombol(teks: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    androidx.compose.material3.Button(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(12.dp),
        modifier = modifier.height(48.dp)) {
        Text(teks, fontWeight = FontWeight.SemiBold)
    }
}
