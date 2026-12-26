package dev.anilbeesetti.nextplayer.core.data.tmdb

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.core.net.toUri
import java.io.File
import org.koin.core.annotation.Single

data class EmbeddedFileMetadata(
    val title: String? = null,
    val album: String? = null,
    val year: Int? = null,
)

interface FileMetadataExtractor {
    fun extract(uriString: String, path: String): EmbeddedFileMetadata
}

/**
 * Lightweight container header reader that extracts embedded title/album/year tags
 * without decoding video frames.
 */
@Single(binds = [FileMetadataExtractor::class])
class AndroidFileMetadataExtractor(private val context: Context) : FileMetadataExtractor {

    override fun extract(uriString: String, path: String): EmbeddedFileMetadata {
        val retriever = MediaMetadataRetriever()
        return try {
            val configured = runCatching {
                if (uriString.isNotBlank()) {
                    retriever.setDataSource(
                        context,
                        uriString.toUri(),
                    )
                    true
                } else {
                    false
                }
            }.getOrDefault(false) || runCatching {
                if (path.isNotBlank() && File(path).canRead()) {
                    retriever.setDataSource(path)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)

            if (!configured) return EmbeddedFileMetadata()

            val rawTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()
                ?.takeIf { it.isNotBlank() }
            val rawAlbum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.trim()
                ?.takeIf { it.isNotBlank() }
            val rawYear = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)
            val parsedYear = rawYear?.let { YEAR_IN_TAG_REGEX.find(it)?.value?.toIntOrNull() }

            EmbeddedFileMetadata(
                title = rawTitle,
                album = rawAlbum,
                year = parsedYear,
            )
        } catch (_: Throwable) {
            EmbeddedFileMetadata()
        } finally {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    retriever.close()
                } else {
                    retriever.release()
                }
            }
        }
    }

    private companion object {
        val YEAR_IN_TAG_REGEX = Regex("""\b(19\d{2}|20\d{2})\b""")
    }
}
