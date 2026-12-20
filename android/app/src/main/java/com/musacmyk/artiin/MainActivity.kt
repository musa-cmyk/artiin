package com.musacmyk.artiin

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.musacmyk.artiin.ui.ArtiinTheme
import com.musacmyk.artiin.ui.ArtiinUi

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    private val askPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        // Android 8–9 need storage permission to save into Download/Artiin;
        // Android 13+ asks before an app may show the progress notification.
        val needed = when {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q -> Manifest.permission.WRITE_EXTERNAL_STORAGE
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> Manifest.permission.POST_NOTIFICATIONS
            else -> null
        }
        if (needed != null && ContextCompat.checkSelfPermission(this, needed) != PackageManager.PERMISSION_GRANTED) {
            askPermission.launch(needed)
        }
        setContent { ArtiinTheme { ArtiinUi(vm) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /** "Bagikan → Artiin" (text or a file) and "Buka dengan → Artiin". */
    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SEND -> {
                val file = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                if (file != null && gambar(intent, file)) vm.bukaKomik(listOf(file))
                else if (file != null) vm.bukaDokumen(file)
                else intent.getStringExtra(Intent.EXTRA_TEXT)?.let(vm::terimaTeks)
            }
            Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                ?.takeIf { it.isNotEmpty() }?.let { list -> if (gambar(intent, list.first())) vm.bukaKomik(list) else vm.bukaBanyak(list) }
            Intent.ACTION_VIEW -> intent.data?.let { uri -> if (gambar(intent, uri)) vm.bukaKomik(listOf(uri)) else vm.bukaDokumen(uri) }
        }
    }

    /** Pictures and comic archives go to the Komik tab. */
    private fun gambar(intent: Intent, uri: Uri): Boolean {
        val mime = intent.type ?: contentResolver.getType(uri) ?: ""
        val nama = com.musacmyk.artiin.dokumen.PembukaDokumen.namaFile(this, uri).lowercase()
        return mime.startsWith("image/") || mime.contains("comicbook") || nama.endsWith(".cbz")
    }
}
