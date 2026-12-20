package com.musacmyk.artiin.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musacmyk.artiin.lang.DaftarBahasa
import com.musacmyk.artiin.terjemah.EntriGlosarium
import com.musacmyk.artiin.terjemah.Glosarium

/** Glossary editor: terms kept as they are, or always translated the same way. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LembarGlosarium(keSekarang: String, onTutup: () -> Unit) {
    val daftar by Glosarium.daftar.collectAsState()
    var istilah by remember { mutableStateOf("") }
    var ganti by remember { mutableStateOf("") }
    var khusus by remember { mutableStateOf(false) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onTutup, sheetState = sheet, containerColor = MaterialTheme.colorScheme.surface) {
        LazyColumn(Modifier.fillMaxWidth().navigationBarsPadding(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp)) {
            item {
                Text("Glosarium", style = MaterialTheme.typography.titleLarge)
                Text("Istilah yang selalu diterjemahkan dengan cara yang sama, atau tidak diterjemahkan sama sekali " +
                    "(nama orang, istilah agama, istilah teknis). Berlaku untuk dokumen dan teks.",
                    fontSize = 13.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(istilah, { istilah = it }, label = { Text("Istilah di teks asli") }, singleLine = true,
                    placeholder = { Text("mis. shalat") }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(ganti, { ganti = it }, label = { Text("Jadi (kosongkan = tidak diterjemahkan)") }, singleLine = true,
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(khusus, { khusus = it })
                    Text("Hanya saat menerjemahkan ke ${DaftarBahasa.nama(keSekarang)}", fontSize = 13.sp)
                }
                Tombol("Tambah", Modifier.fillMaxWidth(), enabled = istilah.isNotBlank()) {
                    Glosarium.tambah(EntriGlosarium(istilah, ganti, if (khusus) keSekarang else ""))
                    istilah = ""; ganti = ""
                }
                Spacer(Modifier.height(16.dp))
                if (daftar.isEmpty()) Text("Belum ada istilah.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else Label("${daftar.size} istilah")
            }
            items(daftar, key = { it.istilah + "|" + it.ke }) { e ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(e.istilah + "  →  " + (if (e.tetap) e.istilah else e.ganti), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text((if (e.tetap) "Tidak diterjemahkan" else "Selalu diterjemahkan begini") +
                            (if (e.ke.isNotEmpty()) " · ke ${DaftarBahasa.nama(e.ke)}" else " · semua bahasa"),
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { Glosarium.hapus(e) }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}
