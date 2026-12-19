package com.vybe.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Environment
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

data class Track(val path: String, val title: String, val artist: String, val playlist: String)

/** Biblioteca: as subpastas de Music/VYBE sao as playlists (igual ao VYBE Player do computador). */
object Library {
    private val EXTENSIONS = setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "flac")
    private val covers = LruCache<String, Bitmap>(80)
    const val NO_PLAYLIST = "Sem playlist"

    fun root(ctx: Context): File {
        val base = ctx.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: ctx.filesDir
        return File(base, "VYBE").also { it.mkdirs() }
    }

    fun scan(ctx: Context): List<Track> {
        val root = root(ctx)
        val result = mutableListOf<Track>()
        root.walkTopDown().maxDepth(2)
            .filter { it.isFile && it.extension.lowercase() in EXTENSIONS }
            .sortedBy { it.path }
            .forEach { file ->
                val playlist = if (file.parentFile == root) NO_PLAYLIST else file.parentFile!!.name
                var title = file.nameWithoutExtension.replace(Regex("^\\d+ - "), "")
                var artist = ""
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(file.path)
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                        ?.takeIf { it.isNotBlank() }?.let { title = it }
                    artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: ""
                } catch (_: Exception) {
                } finally {
                    retriever.release()
                }
                result += Track(file.path, title, artist, playlist)
            }
        return result
    }

    /** Capa embutida no arquivo (o yt-dlp grava a miniatura dentro do MP3). */
    fun cover(path: String): ImageBitmap? {
        covers.get(path)?.let { return it.asImageBitmap() }
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            val bytes = retriever.embeddedPicture ?: return null
            val full = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val side = 256
            val scale = side.toFloat() / maxOf(full.width, full.height)
            val small = if (scale < 1f) {
                Bitmap.createScaledBitmap(full, (full.width * scale).toInt(), (full.height * scale).toInt(), true)
            } else full
            covers.put(path, small)
            small.asImageBitmap()
        } catch (_: Exception) {
            null
        } finally {
            retriever.release()
        }
    }
}
