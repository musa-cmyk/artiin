package com.musacmyk.artiin.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musacmyk.artiin.MainViewModel
import com.musacmyk.artiin.lang.DaftarBahasa

@Composable
fun TeksTab(vm: MainViewModel, pad: PaddingValues) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 8.dp, bottom = pad.calculateBottomPadding() + 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Panel {
            BarisBahasa(vm, terdeteksi = vm.teksTerdeteksi)
            Spacer(Modifier.size(12.dp))
            OutlinedTextField(
                vm.teksMasuk, { vm.teksMasuk = it },
                placeholder = { Text("Ketik atau tempel teks di sini") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp), shape = RoundedCornerShape(12.dp),
            )
            Spacer(Modifier.size(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (vm.teksProses) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Menerjemahkan…", fontSize = 14.sp, modifier = Modifier.weight(1f))
                } else {
                    Tombol("Terjemahkan", Modifier.weight(1f), enabled = vm.teksMasuk.isNotBlank(), onClick = vm::terjemahTeks)
                }
                if (vm.teksMasuk.isNotEmpty()) TextButton(onClick = vm::hapusTeks) { Text("Hapus") }
            }
        }
        vm.teksGalat?.let { g -> Pesan(g) { vm.teksPerluPaket?.let { TombolUnduhPaket(it, vm) } } }
        if (vm.teksHasil.isNotBlank()) Panel {
            Label("Terjemahan · ${DaftarBahasa.nama(vm.ke)}")
            Spacer(Modifier.size(8.dp))
            SelectionContainer { Text(vm.teksHasil, fontSize = 17.sp, lineHeight = 25.sp) }
            Spacer(Modifier.size(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { salin(context, vm.teksHasil) }, shape = RoundedCornerShape(10.dp)) { Text("Salin") }
                OutlinedButton(onClick = { bagikan(context, vm.teksHasil) }, shape = RoundedCornerShape(10.dp)) { Text("Bagikan") }
            }
        }
        Text("Tip: dari aplikasi lain, pilih teks lalu Bagikan → Artiin.", fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

private fun salin(context: Context, teks: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Terjemahan", teks))
    Toast.makeText(context, "Disalin", Toast.LENGTH_SHORT).show()
}

private fun bagikan(context: Context, teks: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, teks)
    runCatching { context.startActivity(Intent.createChooser(send, "Bagikan terjemahan")) }
}
