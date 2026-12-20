package com.musacmyk.artiin.ui

import android.content.ClipboardManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musacmyk.artiin.web.StatusUnduh
import com.musacmyk.artiin.web.Unduhan

/** "Tempel link": a link to a file (PDF, Word, EPUB, picture, CBZ) or to a web page. */
@Composable
fun DialogLink(onBuka: (String) -> Unit, onTutup: () -> Unit) {
    val context = LocalContext.current
    var link by remember {
        // Pre-fill with a link from the clipboard, if there is one.
        val clip = runCatching {
            context.getSystemService(ClipboardManager::class.java)?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
        }.getOrNull()
        mutableStateOf(clip?.let(Unduhan::linkDari) ?: "")
    }
    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text("Buka dari link") },
        text = {
            Column {
                Text("Link file (PDF, Word, EPUB, TXT, gambar, CBZ), termasuk link Google Drive/Docs atau Dropbox yang dibagikan " +
                    "untuk umum. Link halaman web dibuka di tab Web.", fontSize = 13.sp, lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(link, { link = it }, placeholder = { Text("https://…") }, singleLine = true,
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onBuka(link) }, enabled = link.isNotBlank()) { Text("Buka") } },
        dismissButton = { TextButton(onClick = onTutup) { Text("Batal") } },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

@Composable
fun DialogUnduh(s: StatusUnduh) {
    AlertDialog(
        onDismissRequest = { if (!s.berjalan) Unduhan.tutupGalat() },
        title = { Text(if (s.galat != null) "Tidak bisa diunduh" else "Mengunduh…") },
        text = {
            Column {
                Text(s.url ?: "", fontSize = 12.sp, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                if (s.galat != null) Text(s.galat, fontSize = 14.sp, lineHeight = 19.sp)
                else {
                    if (s.total > 0) LinearProgressIndicator(progress = { (s.diterima.toFloat() / s.total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Text("%.1f MB".format(s.diterima / 1048576.0) + (if (s.total > 0) " dari %.1f MB".format(s.total / 1048576.0) else ""),
                        fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            if (s.berjalan) TextButton(onClick = Unduhan::batal) { Text("Batal") }
            else TextButton(onClick = Unduhan::tutupGalat) { Text("Tutup") }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}
