package com.musacmyk.artiin.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musacmyk.artiin.MainViewModel
import com.musacmyk.artiin.Tab
import com.musacmyk.artiin.dokumen.Jenis
import com.musacmyk.artiin.dokumen.OpsiSimpan
import com.musacmyk.artiin.dokumen.Segmen
import com.musacmyk.artiin.dokumen.Simpan
import com.musacmyk.artiin.kerja.Antrean
import com.musacmyk.artiin.kerja.EntriRiwayat
import com.musacmyk.artiin.kerja.Kerja
import com.musacmyk.artiin.kerja.Riwayat
import com.musacmyk.artiin.kerja.StatusKerja
import com.musacmyk.artiin.lang.DaftarBahasa
import com.musacmyk.artiin.lang.PaketBahasa

private val MIME = arrayOf(
    Jenis.PDF.mime, Jenis.DOCX.mime, Jenis.EPUB.mime, "text/plain",
    // Some file managers report EPUB/DOCX as a generic type.
    "application/octet-stream", "application/zip",
)

@Composable
fun DokumenTab(vm: MainViewModel, pad: PaddingValues) {
    val k by Kerja.state.collectAsState()
    val paket by PaketBahasa.state.collectAsState()
    val pilihFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.bukaBanyak(uris)
    }
    val gantiFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::bukaDokumen) }
    val riwayat by Riwayat.daftar.collectAsState()
    var edit by remember { mutableStateOf<Segmen?>(null) }
    var hapus by remember { mutableStateOf<EntriRiwayat?>(null) }
    val antrean = k.antrean
    val dok = k.dok

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 8.dp,
            bottom = pad.calculateBottomPadding() + 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (paket.dimuat && paket.terpasang.isEmpty()) item {
            Pesan("Belum ada paket bahasa di HP ini. Pilih dan unduh bahasa yang Anda perlukan di tab Bahasa.", galat = false) {
                TextButton(onClick = { vm.tab = Tab.BAHASA }, contentPadding = PaddingValues(0.dp)) { Text("Buka tab Bahasa") }
            }
        }
        if (antrean != null && (dok == null || antrean.selesai)) {
            item { PanelAntrean(k, antrean, vm) }
            k.galat?.let { g -> if (!antrean.selesai) item { Pesan(g) { k.perluPaket?.let { TombolUnduhPaket(it, vm) } } } }
        } else if (dok == null) {
            item {
                Panel(padding = PaddingValues(22.dp)) {
                    Label("Terjemahkan dokumen")
                    Spacer(Modifier.size(8.dp))
                    Text("Pilih file, Artiin menerjemahkannya di HP Anda.", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.size(6.dp))
                    Text("PDF, Word (.docx), EPUB, dan TXT. Hasilnya file baru di folder Download/${Simpan.FOLDER}; file asli tidak diubah.",
                        fontSize = 14.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.size(18.dp))
                    if (k.membuka) Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Membaca file…", fontSize = 14.sp)
                    } else {
                        Tombol("Pilih file", Modifier.fillMaxWidth()) { pilihFile.launch(MIME) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Bisa memilih beberapa file sekaligus.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f))
                            TextButton(onClick = { vm.tampilLink = true }) { Text("Tempel link") }
                        }
                    }
                }
            }
            k.galat?.let { g -> item { Pesan(g) } }
            item {
                Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Info("Berjalan offline", "Setelah paket bahasa diunduh, tidak perlu internet.")
                    Info("Bisa ditinggal", "Dokumen panjang tetap diterjemahkan saat aplikasi ditutup; lihat notifikasinya.")
                    Info("Bisa dikoreksi", "Periksa hasil per paragraf dan ubah sebelum disimpan ulang.")
                }
            }
            if (riwayat.isNotEmpty()) {
                item {
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
                        Label("Riwayat")
                        Spacer(Modifier.weight(1f))
                        Text("${riwayat.size} dokumen · ${ukuran(riwayat.sumOf { it.ukuran })}", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(riwayat, key = { it.id }) { e -> ItemRiwayat(e, onBuka = { Kerja.bukaRiwayat(e) }, onHapus = { hapus = e }) }
            }
        } else {
            if (antrean != null) item { BannerAntrean(antrean) }
            item { PanelDokumen(k, vm, onGanti = { gantiFile.launch(MIME) }) }
            k.galat?.let { g ->
                item { Pesan(g) { k.perluPaket?.let { TombolUnduhPaket(it, vm) } } }
            }
            k.hasil?.let { item { PanelHasil(k, vm) } }
            if (k.terjemahan.isNotEmpty()) {
                item {
                    Column(Modifier.padding(top = 6.dp)) {
                        Label("Pratinjau")
                        Text("Ketuk terjemahan untuk mengubahnya.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(dok.segmen, key = { it.id }) { s -> ItemSegmen(s, k.terjemahan[s.id], dok.segmen.getOrNull(s.id - 1)?.halaman) { edit = s } }
            }
        }
    }

    hapus?.let { e ->
        AlertDialog(
            onDismissRequest = { hapus = null },
            title = { Text("Hapus dari riwayat?") },
            text = { Text("Salinan dan progres \"${e.nama}\" dihapus dari Artiin. File hasil yang sudah tersimpan di folder Download tidak ikut terhapus.") },
            confirmButton = { TextButton(onClick = { Riwayat.hapus(e.id); hapus = null }) { Text("Hapus") } },
            dismissButton = { TextButton(onClick = { hapus = null }) { Text("Batal") } },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }

    edit?.let { s ->
        var teks by remember(s.id) { mutableStateOf(k.terjemahan[s.id] ?: "") }
        AlertDialog(
            onDismissRequest = { edit = null },
            title = { Text("Ubah terjemahan") },
            text = {
                Column {
                    Text(s.asli, fontSize = 13.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 6, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.size(10.dp))
                    OutlinedTextField(teks, { teks = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp), shape = RoundedCornerShape(12.dp))
                }
            },
            confirmButton = { TextButton(onClick = { Kerja.ubah(s.id, teks); edit = null }) { Text("Simpan") } },
            dismissButton = { TextButton(onClick = { edit = null }) { Text("Batal") } },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }
}

@Composable
private fun Info(judul: String, isi: String) {
    Row {
        Text("•", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp))
        Text(buildString { append(judul); append(". "); append(isi) }, fontSize = 13.sp, lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PanelDokumen(k: StatusKerja, vm: MainViewModel, onGanti: () -> Unit) {
    val dok = k.dok ?: return
    Panel {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(dok.nama, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val halaman = dok.segmen.maxOfOrNull { it.halaman } ?: 0
                Text("${dok.jenis.label} · ${dok.segmen.size} bagian" + (if (halaman > 0) " · $halaman halaman" else ""),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!k.berjalan) TextButton(onClick = onGanti) { Text("Ganti") }
            if (!k.berjalan) TextButton(onClick = Kerja::tutup) { Text("Tutup") }
        }
        dok.catatan?.let {
            Spacer(Modifier.size(6.dp))
            Text(it, fontSize = 12.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.size(14.dp))
        BarisBahasa(vm, terdeteksi = if (vm.dari == null) k.dari else null)
        if (dok.bisaDwibahasa) Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Dwibahasa", fontSize = 14.sp)
                Text("Teks asli ditulis di atas setiap terjemahan", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(vm.dwibahasa, vm::aturDwibahasa, enabled = !k.berjalan)
        }
        if (dok.formatHasil.size > 1) PilihFormat(dok.formatHasil, dok.formatUntuk(OpsiSimpan(format = vm.format)), !k.berjalan, vm::aturFormat)
        Spacer(Modifier.size(14.dp))
        val bahasaSama = k.ke == vm.ke && (vm.dari == null || vm.dari == k.dari)
        when {
            k.berjalan -> {
                LinearProgressIndicator(progress = { k.persen / 100f }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.size(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (k.dari == null) "Mengenali bahasa…" else "${k.selesai} dari ${k.total} bagian · ${k.persen}%",
                        fontSize = 13.sp, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = Kerja::berhenti, shape = RoundedCornerShape(10.dp)) { Text("Berhenti") }
                }
            }
            k.tuntas && bahasaSama -> Text("✓ Selesai diterjemahkan ke ${DaftarBahasa.nama(k.ke ?: vm.ke)}",
                color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            k.selesai > 0 && bahasaSama -> {
                Text("Berhenti di ${k.selesai} dari ${k.total} bagian.", fontSize = 13.sp)
                Spacer(Modifier.size(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tombol("Lanjutkan", Modifier.weight(1f), onClick = vm::mulaiDokumen)
                    OutlinedButton(onClick = vm::simpanDokumen, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                        Text("Simpan sebagian")
                    }
                }
            }
            else -> Tombol("Terjemahkan ke ${DaftarBahasa.nama(vm.ke)}", Modifier.fillMaxWidth(), onClick = vm::mulaiDokumen)
        }
    }
}

@Composable
private fun PanelHasil(k: StatusKerja, vm: MainViewModel) {
    val h = k.hasil ?: return
    val context = LocalContext.current
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Text(if (k.tuntas) "Tersimpan" else "Tersimpan sebagian", fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(h.lokasi, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.size(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tombol("Buka", Modifier.weight(1f)) {
                    if (!Simpan.buka(context, h)) android.widget.Toast.makeText(context,
                        "Belum ada aplikasi untuk membuka file ${k.dok?.jenis?.label ?: ""} ini.", android.widget.Toast.LENGTH_SHORT).show()
                }
                OutlinedButton(onClick = { Simpan.bagikan(context, h) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                    Text("Bagikan")
                }
            }
            if (k.adaPerubahan) {
                Spacer(Modifier.size(8.dp))
                OutlinedButton(onClick = vm::simpanDokumen, enabled = !k.menyimpan, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(if (k.menyimpan) "Menyimpan…" else "Simpan perubahan")
                }
            }
        }
    }
}

@Composable
private fun ItemSegmen(s: Segmen, hasil: String?, halamanSebelum: Int?, onEdit: () -> Unit) {
    Column {
        if (s.halaman > 0 && s.halaman != halamanSebelum) {
            Text("Halaman ${s.halaman}", fontSize = 11.sp, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp))
        }
        Panel(padding = PaddingValues(14.dp)) {
            Text(s.asli, fontSize = 13.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
            Text(hasil ?: "Belum diterjemahkan", fontSize = 15.sp, lineHeight = 21.sp,
                color = if (hasil == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().clickable(enabled = hasil != null, onClick = onEdit))
        }
    }
}

@Composable
private fun PilihFormat(pilihan: List<Jenis>, terpilih: Jenis, aktif: Boolean, onPilih: (Jenis) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Simpan sebagai", fontSize = 14.sp, modifier = Modifier.weight(1f))
        pilihan.forEach { j ->
            FilterChip(selected = j == terpilih, onClick = { onPilih(j) }, enabled = aktif, label = { Text(j.label) },
                modifier = Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
private fun PanelAntrean(k: StatusKerja, a: Antrean, vm: MainViewModel) {
    Panel {
        if (a.selesai) {
            Label("Selesai")
            Spacer(Modifier.size(6.dp))
            Text("${a.berhasil} dari ${a.file.size} file berhasil diterjemahkan", style = MaterialTheme.typography.titleLarge)
            Text("Semua hasil ada di Download/${Simpan.FOLDER} dan di daftar Riwayat.", fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            a.gagal.forEach { g ->
                Text("• $g", fontSize = 12.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(Modifier.size(14.dp))
            Tombol("Selesai", Modifier.fillMaxWidth(), onClick = Kerja::tutup)
            return@Panel
        }
        Label("${a.file.size} file dipilih")
        Spacer(Modifier.size(8.dp))
        a.file.forEachIndexed { i, (nama, _) ->
            Text("${i + 1}. $nama", fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (i < a.ke) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(vertical = 2.dp))
        }
        Spacer(Modifier.size(14.dp))
        BarisBahasa(vm, terdeteksi = null)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Dwibahasa", fontSize = 14.sp)
                Text("Untuk TXT dan PDF", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(vm.dwibahasa, vm::aturDwibahasa, enabled = !k.berjalan)
        }
        if (a.file.any { it.first.endsWith(".pdf", true) }) {
            PilihFormat(listOf(Jenis.PDF, Jenis.DOCX), vm.format ?: Jenis.PDF, !k.berjalan, vm::aturFormat)
            Text("Pilihan ini untuk file PDF.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.size(14.dp))
        if (k.membuka) Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            Text("Membuka file ${a.ke + 1} dari ${a.file.size}…", fontSize = 14.sp)
        } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tombol(if (a.ke > 0) "Lanjutkan" else "Terjemahkan semua", Modifier.weight(1f), onClick = vm::mulaiDokumen)
            OutlinedButton(onClick = Kerja::tutup, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(48.dp)) { Text("Batal") }
        }
    }
}

@Composable
private fun BannerAntrean(a: Antrean) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text("File ${minOf(a.ke + 1, a.file.size)} dari ${a.file.size} · ${a.berhasil} selesai" +
            (if (a.gagal.isNotEmpty()) " · ${a.gagal.size} gagal" else ""),
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(12.dp))
    }
}

@Composable
private fun ItemRiwayat(e: EntriRiwayat, onBuka: () -> Unit, onHapus: () -> Unit) =
    BarisRiwayat(e.nama, e.dari, e.ke, e.tuntas, e.persen, e.waktu, onBuka, onHapus)

/** One history entry (document or comic). */
@Composable
internal fun BarisRiwayat(
    nama: String, dari: String?, ke: String?, tuntas: Boolean, persen: Int, waktu: Long, onBuka: () -> Unit, onHapus: () -> Unit,
) {
    Panel(Modifier.clickable(onClick = onBuka), padding = PaddingValues(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(nama, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val arah = if (dari != null && ke != null) "${DaftarBahasa.nama(dari)} → ${DaftarBahasa.nama(ke)}" else "Belum diterjemahkan"
                Text("$arah · " + (if (tuntas) "selesai" else "$persen%") + " · " +
                    android.text.format.DateFormat.format("d MMM HH:mm", waktu),
                    fontSize = 12.sp, color = if (tuntas) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.secondary)
            }
            TextButton(onClick = onHapus) { Text("Hapus", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp) }
        }
    }
}

internal fun ukuran(b: Long): String = when {
    b >= 1024L * 1024 -> "%.1f MB".format(b / 1048576.0)
    else -> "${(b / 1024).coerceAtLeast(1)} KB"
}
