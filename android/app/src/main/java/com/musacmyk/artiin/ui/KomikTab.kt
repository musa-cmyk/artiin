package com.musacmyk.artiin.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musacmyk.artiin.MainViewModel
import com.musacmyk.artiin.Tab
import com.musacmyk.artiin.dokumen.Simpan
import com.musacmyk.artiin.komik.EntriKomik
import com.musacmyk.artiin.komik.JenisKomik
import com.musacmyk.artiin.komik.KerjaKomik
import com.musacmyk.artiin.komik.Ocr
import com.musacmyk.artiin.komik.RiwayatKomik
import com.musacmyk.artiin.komik.StatusKomik
import com.musacmyk.artiin.lang.DaftarBahasa
import com.musacmyk.artiin.lang.PaketBahasa

private val MIME_KOMIK = arrayOf("image/*", "application/vnd.comicbook+zip", "application/zip", "application/pdf",
    "application/x-cbz", "application/octet-stream")

/** Komik & gambar: read the text in pictures, translate it and write it back into the bubbles. */
@Composable
fun KomikTab(vm: MainViewModel, pad: PaddingValues) {
    val k by KerjaKomik.state.collectAsState()
    val paket by PaketBahasa.state.collectAsState()
    val pilih = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.bukaKomik(uris)
    }
    var edit by remember { mutableStateOf<Int?>(null) }
    val riwayat by RiwayatKomik.daftar.collectAsState()
    var hapus by remember { mutableStateOf<EntriKomik?>(null) }
    val sumber = k.sumber

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 8.dp,
            bottom = pad.calculateBottomPadding() + 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (paket.dimuat && paket.terpasang.isEmpty()) item {
            Pesan("Belum ada paket bahasa di HP ini. Unduh bahasa yang Anda perlukan di tab Bahasa.", galat = false) {
                TextButton(onClick = { vm.tab = Tab.BAHASA }, contentPadding = PaddingValues(0.dp)) { Text("Buka tab Bahasa") }
            }
        }
        if (sumber == null) {
            item {
                Panel(padding = PaddingValues(22.dp)) {
                    Label("Komik & gambar")
                    Spacer(Modifier.size(8.dp))
                    Text("Terjemahkan teks di dalam gambar.", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.size(6.dp))
                    Text("Halaman komik, manga, webtoon, foto, atau PDF hasil scan. Artiin membaca teks di setiap balon, " +
                        "menerjemahkannya, lalu menuliskannya kembali di tempat yang sama.",
                        fontSize = 14.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.size(18.dp))
                    if (k.membuka) Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Membuka…", fontSize = 14.sp)
                    } else {
                        Tombol("Pilih gambar atau komik", Modifier.fillMaxWidth()) { pilih.launch(MIME_KOMIK) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Beberapa gambar sekaligus, satu file CBZ, atau satu PDF.", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            TextButton(onClick = { vm.tampilLink = true }) { Text("Tempel link") }
                        }
                        TextButton(onClick = { vm.tab = Tab.WEB }, contentPadding = PaddingValues(0.dp)) {
                            Text("Baca komik online? Buka di tab Web", fontSize = 13.sp)
                        }
                    }
                }
            }
            k.galat?.let { g -> item { Pesan(g) } }
            if (riwayat.isNotEmpty()) {
                item {
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
                        Label("Riwayat komik")
                        Spacer(Modifier.weight(1f))
                        Text("${riwayat.size} komik · ${ukuran(riwayat.sumOf { it.ukuran })}", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(riwayat, key = { it.id }) { e ->
                    BarisRiwayat(e.nama, e.dari, e.ke, e.tuntas, e.persen, e.waktu, onBuka = { KerjaKomik.bukaRiwayat(e) }, onHapus = { hapus = e })
                }
            }
            item { PanelLayar(vm) }
            item {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("Bisa membaca huruf Latin (Inggris, Indonesia, Spanyol, dll.), Jepang, Korea, Mandarin, dan Hindi. " +
                        "Deteksi otomatis mengenali semuanya; kalau hasilnya keliru, pilih bahasa asalnya.",
                        fontSize = 12.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(12.dp))
                }
            }
        } else {
            item { PanelKomik(k, vm, onGanti = { pilih.launch(MIME_KOMIK) }) }
            k.galat?.let { g -> item { Pesan(g) { k.perluPaket?.let { TombolUnduhPaket(it, vm) } } } }
            if (k.hasil.isNotEmpty()) item { PanelHasilKomik(k) }
            if (k.halaman.isNotEmpty()) {
                item {
                    Column(Modifier.padding(top = 6.dp)) {
                        Label("Pratinjau")
                        Text("Ketuk halaman untuk memperbaiki teksnya.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(k.halaman.keys.sorted(), key = { it }) { i ->
                    HalamanPratinjau(i, k, onClick = { edit = i })
                }
            }
        }
    }
    hapus?.let { e ->
        AlertDialog(
            onDismissRequest = { hapus = null },
            title = { Text("Hapus dari riwayat?") },
            text = { Text("Salinan dan progres \"${e.nama}\" dihapus dari Artiin. Hasil yang sudah tersimpan di folder Download tidak ikut terhapus.") },
            confirmButton = { TextButton(onClick = { RiwayatKomik.hapus(e.id); hapus = null }) { Text("Hapus") } },
            dismissButton = { TextButton(onClick = { hapus = null }) { Text("Batal") } },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }
    edit?.let { i -> EditorHalaman(i, k, onTutup = { edit = null }) }
}

@Composable
private fun PanelKomik(k: StatusKomik, vm: MainViewModel, onGanti: () -> Unit) {
    val sumber = k.sumber ?: return
    val context = LocalContext.current
    Panel {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(sumber.nama, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${sumber.jenis.label} · ${sumber.jumlah} halaman" + (if (k.halaman.isNotEmpty()) " · ${k.jumlahKotak} teks ditemukan" else ""),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!k.berjalan) TextButton(onClick = onGanti) { Text("Ganti") }
            if (!k.berjalan) TextButton(onClick = KerjaKomik::tutup) { Text("Tutup") }
        }
        Spacer(Modifier.size(14.dp))
        BarisBahasa(vm, terdeteksi = if (vm.dari == null) k.dari else null)
        if (vm.dari != null && Ocr.tidakDidukung(vm.dari)) {
            Text("Teks bergambar berbahasa ${DaftarBahasa.nama(vm.dari!!)} belum bisa dibaca.", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp))
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Simpan sebagai", fontSize = 14.sp, modifier = Modifier.weight(1f))
            JenisKomik.entries.forEach { j ->
                FilterChip(selected = (k.format ?: sumber.jenis) == j, onClick = { KerjaKomik.aturFormat(j) }, enabled = !k.berjalan,
                    label = { Text(j.label) }, modifier = Modifier.padding(start = 6.dp))
            }
        }
        Spacer(Modifier.size(14.dp))
        val bahasaSama = k.ke == vm.ke && (vm.dari == null || vm.dari == k.dari)
        when {
            k.berjalan || k.menyimpan -> {
                LinearProgressIndicator(progress = { k.persen / 100f }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.size(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(k.tahap ?: "${k.selesai} dari ${k.total} halaman", fontSize = 13.sp, modifier = Modifier.weight(1f))
                    if (k.berjalan) OutlinedButton(onClick = KerjaKomik::berhenti, shape = RoundedCornerShape(10.dp)) { Text("Berhenti") }
                }
            }
            k.tuntas && bahasaSama -> Text("✓ Selesai diterjemahkan ke ${DaftarBahasa.nama(k.ke ?: vm.ke)}",
                color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            k.selesai > 0 && bahasaSama -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tombol("Lanjutkan", Modifier.weight(1f), onClick = vm::mulaiKomik)
                OutlinedButton(onClick = { KerjaKomik.simpan(context) }, shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp)) { Text("Simpan sebagian") }
            }
            else -> Tombol("Terjemahkan ke ${DaftarBahasa.nama(vm.ke)}", Modifier.fillMaxWidth(), onClick = vm::mulaiKomik)
        }
    }
}

@Composable
private fun PanelHasilKomik(k: StatusKomik) {
    val context = LocalContext.current
    val h = k.hasil
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Text(if (h.size > 1) "Tersimpan ${h.size} gambar" else "Tersimpan", fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(if (h.size > 1) h.first().lokasi.substringBeforeLast('/') + "/" else h.first().lokasi, fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.size(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tombol("Buka", Modifier.weight(1f)) {
                    if (!Simpan.buka(context, h.first())) Toast.makeText(context, "Belum ada aplikasi untuk membuka file ini.", Toast.LENGTH_SHORT).show()
                }
                OutlinedButton(onClick = { Simpan.bagikanBanyak(context, h) }, shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp)) { Text("Bagikan") }
            }
            if (k.adaPerubahan) {
                Spacer(Modifier.size(8.dp))
                OutlinedButton(onClick = { KerjaKomik.simpan(context) }, enabled = !k.menyimpan, shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()) { Text(if (k.menyimpan) "Menyimpan…" else "Simpan ulang dengan perubahan") }
            }
        }
    }
}

@Composable
private fun GambarHalaman(i: Int, k: StatusKomik, nomor: Boolean, modifier: Modifier = Modifier) {
    val bmp by produceState<Bitmap?>(null, i, k.versi, k.halaman[i]?.size, nomor) {
        value = runCatching { KerjaKomik.pratinjau(i, 720, nomor) }.getOrNull()
    }
    val b = bmp
    if (b == null) Box(modifier.fillMaxWidth().aspectRatio(0.7f).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp) }
    else Image(b.asImageBitmap(), "Halaman ${i + 1}", contentScale = ContentScale.FillWidth,
        modifier = modifier.fillMaxWidth().aspectRatio(b.width.toFloat() / b.height.coerceAtLeast(1)))
}

@Composable
private fun HalamanPratinjau(i: Int, k: StatusKomik, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick)) {
        Text("Halaman ${i + 1} · ${k.halaman[i]?.size ?: 0} teks", fontSize = 11.sp, letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
        Box(Modifier.clip(RoundedCornerShape(12.dp))) { GambarHalaman(i, k, nomor = false) }
    }
}

/** Page editor: numbered pieces on the picture, and each piece's text to fix or switch off. */
@Composable
private fun EditorHalaman(i: Int, k: StatusKomik, onTutup: () -> Unit) {
    val kotak = k.halaman[i].orEmpty()
    val teks = remember(i) { mutableStateMapOf<Int, String>().apply { kotak.forEach { put(it.id, it.terjemahan ?: "") } } }
    val aktif = remember(i) { mutableStateMapOf<Int, Boolean>().apply { kotak.forEach { put(it.id, it.aktif) } } }
    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text("Halaman ${i + 1}") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
                Box(Modifier.clip(RoundedCornerShape(10.dp))) { GambarHalaman(i, k, nomor = true) }
                Spacer(Modifier.size(10.dp))
                if (kotak.isEmpty()) Text("Tidak ada teks yang terbaca di halaman ini.", fontSize = 13.sp)
                kotak.forEach { b ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${b.id}", fontWeight = FontWeight.Bold, modifier = Modifier.width(24.dp))
                        Text(b.asli, fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Switch(aktif[b.id] ?: true, { aktif[b.id] = it })
                    }
                    if (aktif[b.id] != false) OutlinedTextField(teks[b.id] ?: "", { teks[b.id] = it }, shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(start = 24.dp), textStyle = MaterialTheme.typography.bodyMedium)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
                }
                Text("Matikan sakelar untuk membiarkan bagian itu seperti aslinya (misalnya efek suara).", fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                kotak.forEach { b ->
                    val t = teks[b.id] ?: ""
                    val a = aktif[b.id] ?: true
                    if (t != (b.terjemahan ?: "") || a != b.aktif) KerjaKomik.ubahKotak(i, b.id, t, a)
                }
                onTutup()
            }) { Text("Terapkan") }
        },
        dismissButton = { TextButton(onClick = onTutup) { Text("Batal") } },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}
