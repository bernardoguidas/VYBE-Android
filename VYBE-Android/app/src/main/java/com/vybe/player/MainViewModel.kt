package com.vybe.player

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainViewModel(app: Application) : AndroidViewModel(app) {
    var tracks by mutableStateOf<List<Track>>(emptyList()); private set
    var selectedPlaylist by mutableStateOf("Todas")
    val playlists: List<String> get() = tracks.map { it.playlist }.distinct()
    val shown: List<Track> get() = if (selectedPlaylist == "Todas") tracks else tracks.filter { it.playlist == selectedPlaylist }

    var current by mutableStateOf<Track?>(null); private set
    var isPlaying by mutableStateOf(false); private set
    var shuffle by mutableStateOf(false); private set
    var repeat by mutableIntStateOf(Player.REPEAT_MODE_OFF); private set
    var position by mutableLongStateOf(0L); private set
    var duration by mutableLongStateOf(0L); private set

    var cookiesInstalled by mutableStateOf(cookiesFile().isFile); private set
    var updateStatus by mutableStateOf(""); private set

    private var controller: MediaController? = null

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) { this@MainViewModel.isPlaying = isPlaying }
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            current = tracks.firstOrNull { it.path == mediaItem?.mediaId }
        }
        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) { shuffle = shuffleModeEnabled }
        override fun onRepeatModeChanged(repeatMode: Int) { repeat = repeatMode }
    }

    init {
        val context = getApplication<Application>()
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            controller = future.get().also { it.addListener(listener) }
        }, ContextCompat.getMainExecutor(context))

        refresh()
        viewModelScope.launch {
            DownloadState.running.collect { running -> if (!running) refresh() }
        }
        viewModelScope.launch {
            while (true) {
                controller?.let {
                    position = it.currentPosition.coerceAtLeast(0L)
                    duration = it.duration.takeIf { d -> d != C.TIME_UNSET } ?: 0L
                }
                delay(500)
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            tracks = withContext(Dispatchers.IO) { Library.scan(getApplication()) }
            if (selectedPlaylist != "Todas" && selectedPlaylist !in playlists) selectedPlaylist = "Todas"
        }
    }

    fun play(list: List<Track>, index: Int) {
        val c = controller ?: return
        val items = list.map { track ->
            MediaItem.Builder()
                .setMediaId(track.path)
                .setUri(Uri.fromFile(File(track.path)))
                .setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist).build())
                .build()
        }
        c.setMediaItems(items, index, 0L)
        c.prepare()
        c.play()
        current = list[index]
    }

    fun togglePlay() { controller?.let { if (it.isPlaying) it.pause() else it.play() } }
    fun next() { controller?.seekToNext() }
    fun previous() { controller?.seekToPrevious() }
    fun seekFraction(fraction: Float) { if (duration > 0) controller?.seekTo((fraction * duration).toLong()) }
    fun toggleShuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }
    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    private fun cookiesFile() = File(getApplication<Application>().filesDir, "cookies.txt")

    fun importCookies(uri: Uri) {
        val context = getApplication<Application>()
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                cookiesFile().outputStream().use { input.copyTo(it) }
            }
            updateStatus = "cookies.txt importado."
        } catch (e: Exception) {
            updateStatus = "Nao consegui importar: ${e.message}"
        }
        cookiesInstalled = cookiesFile().isFile
    }

    fun removeCookies() {
        cookiesFile().delete()
        cookiesInstalled = false
        updateStatus = "cookies.txt removido."
    }

    fun updateYtDlp() {
        updateStatus = "Atualizando o yt-dlp..."
        viewModelScope.launch {
            updateStatus = withContext(Dispatchers.IO) {
                try {
                    val status = YoutubeDL.getInstance().updateYoutubeDL(getApplication<Application>())
                    "yt-dlp: ${status ?: "ja esta na versao mais recente"}"
                } catch (e: Exception) {
                    "Falha ao atualizar: ${e.message}"
                }
            }
        }
    }

    override fun onCleared() {
        controller?.removeListener(listener)
        controller?.release()
        super.onCleared()
    }
}
