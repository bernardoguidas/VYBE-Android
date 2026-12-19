package com.vybe.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** Estado do download, observado pela tela "Baixar". */
object DownloadState {
    val log = MutableStateFlow<List<String>>(emptyList())
    val running = MutableStateFlow(false)
    val progress = MutableStateFlow(0f)
    fun add(line: String) = log.update { (it + line).takeLast(300) }
}

/** Roda o yt-dlp em primeiro plano para o Android nao matar o download com a tela apagada. */
class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            try { YoutubeDL.getInstance().destroyProcessById(PROCESS_ID) } catch (_: Exception) {}
            DownloadState.add("Download cancelado.")
            return START_NOT_STICKY
        }
        val text = intent?.getStringExtra(EXTRA_TEXT)?.trim().orEmpty()
        if (text.isEmpty() || DownloadState.running.value) return START_NOT_STICKY
        val whole = intent!!.getBooleanExtra(EXTRA_WHOLE, true)
        val searchPlaylist = intent.getBooleanExtra(EXTRA_SEARCH_PLAYLIST, false)
        val subfolder = intent.getBooleanExtra(EXTRA_SUBFOLDER, true)

        startAsForeground()
        DownloadState.running.value = true
        DownloadState.progress.value = 0f
        scope.launch {
            try {
                runDownload(text, whole, searchPlaylist, subfolder)
            } finally {
                DownloadState.running.value = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun runDownload(text: String, wholeRequested: Boolean, searchPlaylist: Boolean, subfolder: Boolean) {
        DownloadState.add("Iniciando...")
        while (!Boot.ready && Boot.error == null) delay(200)
        Boot.error?.let { DownloadState.add("Erro ao iniciar o yt-dlp: $it"); return }

        val isUrl = text.startsWith("http://") || text.startsWith("https://")
        var target = text
        var whole = wholeRequested
        try {
            if (!isUrl && searchPlaylist) {
                DownloadState.add("Procurando a playlist \"$text\"...")
                target = resolvePlaylist(text) ?: run {
                    DownloadState.add("Nao achei nenhuma playlist com esse nome.")
                    return
                }
                whole = true
            } else if (!isUrl) {
                target = "ytsearch1:$text"
                whole = false
            }

            val root = Library.root(this).absolutePath
            val template = when {
                whole && subfolder -> "$root/%(playlist_title)s/%(playlist_index)03d - %(title)s.%(ext)s"
                whole -> "$root/%(playlist_index)03d - %(title)s.%(ext)s"
                else -> "$root/%(title)s.%(ext)s"
            }

            val request = YoutubeDLRequest(target).apply {
                addOption("-f", "bestaudio/best")
                addOption("-x")
                addOption("--audio-format", "mp3")
                addOption("--audio-quality", "320K")
                addOption("--embed-thumbnail")
                addOption("--convert-thumbnails", "jpg")
                addOption("--add-metadata")
                addOption("--ignore-errors")
                addOption("--no-mtime")
                addOption(if (whole) "--yes-playlist" else "--no-playlist")
                addOption("-o", template)
                cookiesFile()?.let { addOption("--cookies", it.absolutePath) }
            }
            DownloadState.add("Baixando: $target")
            YoutubeDL.getInstance().execute(request, PROCESS_ID, callback = { progress, _, line ->
                if (progress >= 0f) DownloadState.progress.value = (progress / 100f).coerceIn(0f, 1f)
                if (line.isNotBlank()) DownloadState.add(line.trim())
            })
            DownloadState.progress.value = 1f
            DownloadState.add("Concluido. As musicas ja aparecem na aba Player.")
        } catch (e: Exception) {
            val message = e.message ?: e.toString()
            DownloadState.add("ERRO: ${message.take(600)}")
            if (message.contains("Sign in to confirm", ignoreCase = true) || message.contains("not a bot", ignoreCase = true)) {
                DownloadState.add(">>> O YouTube pediu login. Em Config, importe um cookies.txt do YouTube e tente de novo.")
            }
        }
    }

    /** Primeira playlist que o YouTube acha para o nome (devolve o link dela). */
    private fun resolvePlaylist(name: String): String? {
        val query = Uri.encode(name)
        val request = YoutubeDLRequest("https://www.youtube.com/results?search_query=$query&sp=EgIQAw%3D%3D").apply {
            addOption("--flat-playlist")
            addOption("--playlist-items", "1")
            addOption("--print", "url")
            addOption("--ignore-errors")
            cookiesFile()?.let { addOption("--cookies", it.absolutePath) }
        }
        val response = YoutubeDL.getInstance().execute(request)
        return response.out.lines().map { it.trim() }.firstOrNull { it.startsWith("http") }
    }

    private fun cookiesFile(): File? = File(filesDir, "cookies.txt").takeIf { it.isFile }

    private fun startAsForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Downloads", NotificationManager.IMPORTANCE_LOW),
            )
        }
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle("VYBE Player")
            .setContentText("Baixando musicas...")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val ACTION_CANCEL = "com.vybe.player.CANCEL"
        const val EXTRA_TEXT = "text"
        const val EXTRA_WHOLE = "whole"
        const val EXTRA_SEARCH_PLAYLIST = "searchPlaylist"
        const val EXTRA_SUBFOLDER = "subfolder"
        const val PROCESS_ID = "vybe-download"
        private const val CHANNEL = "downloads"
        private const val NOTIFICATION_ID = 7
    }
}
