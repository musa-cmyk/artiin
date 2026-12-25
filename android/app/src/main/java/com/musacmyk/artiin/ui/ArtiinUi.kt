package com.musacmyk.artiin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.musacmyk.artiin.MainViewModel
import com.musacmyk.artiin.Tab
import com.musacmyk.artiin.kerja.Kerja
import com.musacmyk.artiin.web.Unduhan
import com.musacmyk.artiin.web.WebKerja
import com.musacmyk.artiin.standar.Diagnostik
import com.musacmyk.artiin.standar.Standar
import com.musacmyk.artiin.standar.ui.AboutDialog
import com.musacmyk.artiin.standar.ui.ByLine
import com.musacmyk.artiin.standar.ui.CrashOfferDialog
import com.musacmyk.artiin.standar.ui.ImportantDialog
import com.musacmyk.artiin.standar.ui.NotifBell
import com.musacmyk.artiin.standar.ui.NotifPanel
import com.musacmyk.artiin.standar.ui.NudgeDialog
import com.musacmyk.artiin.standar.ui.ReportDialog
import com.musacmyk.artiin.standar.ui.Splash
import com.musacmyk.artiin.standar.ui.SupportDialog
import kotlinx.coroutines.delay

@Composable
fun ArtiinUi(vm: MainViewModel) {
    var splash by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(800); splash = false }
    if (splash) {
        Splash("Terjemahkan dokumen, offline")
        return
    }
    val std by Standar.state.collectAsState()
    val crashed by Diagnostik.crashed.collectAsState()
    val kerja by Kerja.state.collectAsState()
    val unduh by Unduhan.state.collectAsState()
    val mintaUnduh by WebKerja.mintaUnduh.collectAsState()
    LaunchedEffect(mintaUnduh) { mintaUnduh?.let { WebKerja.selesaiMinta(); vm.bukaLink(it) } }
    var notif by remember { mutableStateOf(false) }
    var dukung by remember { mutableStateOf(false) }
    var tentang by remember { mutableStateOf(false) }
    var lapor by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Kepala(
                unread = std.unread,
                onBell = { notif = true },
                onDukung = { dukung = true }, onTentang = { tentang = true }, onLapor = { lapor = true },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                ItemTab(vm, Tab.DOKUMEN, "Dokumen", Icons.AutoMirrored.Filled.List)
                ItemTab(vm, Tab.KOMIK, "Komik", Icons.Filled.Face)
                ItemTab(vm, Tab.WEB, "Web", Icons.Filled.Search)
                ItemTab(vm, Tab.TEKS, "Teks", Icons.Filled.Create)
                ItemTab(vm, Tab.BAHASA, "Bahasa", Icons.Filled.Settings)
            }
        },
    ) { pad ->
        when (vm.tab) {
            Tab.DOKUMEN -> DokumenTab(vm, pad)
            Tab.KOMIK -> KomikTab(vm, pad)
            Tab.WEB -> WebTab(vm, pad)
            Tab.TEKS -> TeksTab(vm, pad)
            Tab.BAHASA -> BahasaTab(vm, pad)
        }
    }

    if (vm.tampilLink) DialogLink(onBuka = vm::bukaLink, onTutup = { vm.tampilLink = false })
    if (unduh.berjalan || unduh.galat != null) DialogUnduh(unduh)
    if (notif) NotifPanel(std, onClose = { notif = false })
    std.important?.let { if (!notif) ImportantDialog(it) }
    if (dukung) SupportDialog(std.donation, onClose = { dukung = false })
    if (tentang) AboutDialog(std.installedVersion, onSupport = { tentang = false; dukung = true }, onClose = { tentang = false })
    if (lapor) ReportDialog(onClose = { lapor = false })
    if (crashed && !lapor) CrashOfferDialog(onReport = { lapor = true })
    if (std.showNudge && !dukung && !notif) NudgeDialog(onSupport = { dukung = true })
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ItemTab(vm: MainViewModel, tab: Tab, label: String, icon: ImageVector) {
    NavigationBarItem(
        selected = vm.tab == tab, onClick = { vm.tab = tab },
        icon = { Icon(icon, null) }, label = { Text(label) },
        colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.secondaryContainer),
    )
}

@Composable
private fun Kepala(unread: Int, onBell: () -> Unit, onDukung: () -> Unit, onTentang: () -> Unit, onLapor: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(
        // Its own background: pages scroll underneath the header and must not show through it
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Artiin", style = MaterialTheme.typography.headlineLarge)
            ByLine()
        }
        NotifBell(unread, onBell)
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Filled.MoreVert, "Menu", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("☕ Dukung Pengembang") }, onClick = { menu = false; onDukung() })
                DropdownMenuItem(text = { Text("Laporkan masalah") }, onClick = { menu = false; onLapor() })
                DropdownMenuItem(text = { Text("Tentang") }, onClick = { menu = false; onTentang() })
            }
        }
    }
}
