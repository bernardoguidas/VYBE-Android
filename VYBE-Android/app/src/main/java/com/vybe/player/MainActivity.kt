@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.vybe.player

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { VybeTheme { Root(vm) } }
    }
}

@Composable
fun VybeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF1ED760),
            onPrimary = Color.Black,
            background = Color(0xFF0E0E0E),
            surface = Color(0xFF181818),
            onBackground = Color.White,
            onSurface = Color.White,
            surfaceVariant = Color(0xFF242424),
            onSurfaceVariant = Color(0xFFB3B3B3),
        ),
        content = content,
    )
}

@Composable
fun Root(vm: MainViewModel) {
    var tab by remember { mutableIntStateOf(0) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    Scaffold(
        bottomBar = {
            Column {
                if (vm.current != null) NowPlaying(vm)
                NavigationBar {
                    NavigationBarItem(selected = tab == 0, onClick = { tab = 0 },
                        icon = { Icon(Icons.Filled.PlayArrow, null) }, label = { Text("Player") })
                    NavigationBarItem(selected = tab == 1, onClick = { tab = 1 },
                        icon = { Icon(Icons.Filled.Add, null) }, label = { Text("Baixar") })
                    NavigationBarItem(selected = tab == 2, onClick = { tab = 2 },
                        icon = { Icon(Icons.Filled.Settings, null) }, label = { Text("Config") })
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                0 -> PlayerScreen(vm)
                1 -> DownloadScreen()
                else -> SettingsScreen(vm)
            }
        }
    }
}

@Composable
fun Cover(path: String, size: Dp) {
    val bitmap by produceState<ImageBitmap?>(null, path) {
        value = withContext(Dispatchers.IO) { Library.cover(path) }
    }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(image, null, Modifier.size(size), contentScale = ContentScale.Crop)
        } else {
            Text("♪", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PlayerScreen(vm: MainViewModel) {
    val shown = vm.shown
    Column(Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(listOf("Todas") + vm.playlists) { name ->
                FilterChip(
                    selected = vm.selectedPlaylist == name,
                    onClick = { vm.selectedPlaylist = name },
                    label = { Text(name) },
                )
            }
        }
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Nenhuma música ainda.\nBaixe na aba Baixar.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(shown, key = { _, track -> track.path }) { index, track ->
                    val active = track.path == vm.current?.path
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.play(shown, index) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Cover(track.path, 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                track.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                track.artist.ifBlank { track.playlist }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val total = ms / 1000
    return "%d:%02d".format(total / 60, total % 60)
}

@Composable
fun NowPlaying(vm: MainViewModel) {
    val track = vm.current ?: return
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    Surface(tonalElevation = 3.dp) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Cover(track.path, 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                    Text(
                        track.artist.ifBlank { track.playlist }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall, color = dim,
                    )
                }
                Text("${formatTime(vm.position)} / ${formatTime(vm.duration)}", style = MaterialTheme.typography.bodySmall, color = dim)
            }
            Slider(
                value = if (vm.duration > 0) (vm.position.toFloat() / vm.duration).coerceIn(0f, 1f) else 0f,
                onValueChange = { vm.seekFraction(it) },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { vm.toggleShuffle() }) { Text("🔀", color = if (vm.shuffle) accent else dim) }
                TextButton(onClick = { vm.previous() }) { Text("⏮", color = MaterialTheme.colorScheme.onSurface) }
                Button(onClick = { vm.togglePlay() }) { Text(if (vm.isPlaying) "⏸" else "▶") }
                TextButton(onClick = { vm.next() }) { Text("⏭", color = MaterialTheme.colorScheme.onSurface) }
                TextButton(onClick = { vm.cycleRepeat() }) {
                    Text(
                        if (vm.repeat == Player.REPEAT_MODE_ONE) "🔂" else "🔁",
                        color = if (vm.repeat == Player.REPEAT_MODE_OFF) dim else accent,
                    )
                }
            }
        }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun DownloadScreen() {
    val context = LocalContext.current
    var text by rememberSaveable { mutableStateOf("") }
    var whole by rememberSaveable { mutableStateOf(true) }
    var searchPlaylist by rememberSaveable { mutableStateOf(false) }
    var subfolder by rememberSaveable { mutableStateOf(true) }
    val running by DownloadState.running.collectAsState()
    val progress by DownloadState.progress.collectAsState()
    val log by DownloadState.log.collectAsState()
    val listState = rememberLazyListState()
    LaunchedEffect(log.size) { if (log.isNotEmpty()) listState.animateScrollToItem(log.lastIndex) }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = text, onValueChange = { text = it }, singleLine = true,
            label = { Text("Link do YouTube ou nome da música") }, modifier = Modifier.fillMaxWidth(),
        )
        SwitchRow("Baixar a playlist inteira", whole) { whole = it }
        SwitchRow("Buscar por nome de playlist", searchPlaylist) { searchPlaylist = it }
        SwitchRow("Salvar playlist em subpasta", subfolder) { subfolder = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                enabled = !running && text.isNotBlank(),
                modifier = Modifier.weight(1f),
                onClick = {
                    val intent = Intent(context, DownloadService::class.java)
                        .putExtra(DownloadService.EXTRA_TEXT, text)
                        .putExtra(DownloadService.EXTRA_WHOLE, whole)
                        .putExtra(DownloadService.EXTRA_SEARCH_PLAYLIST, searchPlaylist)
                        .putExtra(DownloadService.EXTRA_SUBFOLDER, subfolder)
                    ContextCompat.startForegroundService(context, intent)
                },
            ) { Text("Baixar MP3") }
            if (running) {
                OutlinedButton(onClick = {
                    context.startService(Intent(context, DownloadService::class.java).setAction(DownloadService.ACTION_CANCEL))
                }) { Text("Cancelar") }
            }
        }
        if (running) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState) {
            items(log) { line ->
                Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importCookies(uri)
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Configurações", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            "Músicas salvas em:\n${Library.root(context).absolutePath}",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("YouTube", fontWeight = FontWeight.SemiBold)
        Text(
            "Se o YouTube pedir \"confirme que você não é um robô\", importe um arquivo cookies.txt do YouTube " +
                "(exportado do navegador do computador com uma extensão como \"Get cookies.txt LOCALLY\").",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(if (vm.cookiesInstalled) "cookies.txt: instalado" else "cookies.txt: não instalado")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { picker.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) }) { Text("Importar cookies.txt") }
            if (vm.cookiesInstalled) OutlinedButton(onClick = { vm.removeCookies() }) { Text("Remover") }
        }
        Text("yt-dlp", fontWeight = FontWeight.SemiBold)
        Text(
            "O YouTube muda com frequência. Se os downloads pararem de funcionar, atualize o yt-dlp.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = { vm.updateYtDlp() }) { Text("Atualizar yt-dlp") }
        if (vm.updateStatus.isNotBlank()) Text(vm.updateStatus, style = MaterialTheme.typography.bodySmall)
    }
}
