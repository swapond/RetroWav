package app.retrowave.player.data.media

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import app.retrowave.player.data.db.TrackEntity
import app.retrowave.player.util.DiagnosticLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/**
 * Google Play-compliant scoped storage scanner using MediaStore and
 * Storage Access Framework (SAF) persistent document URIs.
 * Captures folder paths cleanly for Folder browsing.
 */
class MediaStoreScanner(private val context: Context) {

    suspend fun scanDeviceMusic(): List<TrackEntity> = withContext(Dispatchers.IO) {
        val results = mutableListOf<TrackEntity>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val projectionList = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DISPLAY_NAME
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.Audio.Media.RELATIVE_PATH)
        } else {
            @Suppress("DEPRECATION")
            projectionList.add(MediaStore.Audio.Media.DATA)
        }

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 5000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        val now = System.currentTimeMillis()
        val albumArtBase = Uri.parse("content://media/external/audio/albumart")

        runCatching {
            context.contentResolver.query(collection, projectionList.toTypedArray(), selection, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1
                @Suppress("DEPRECATION")
                val dataCol = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                } else -1

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, mediaId)
                    val rawTitle = cursor.getString(titleCol).orEmpty()
                    val displayName = cursor.getString(nameCol).orEmpty()
                    val title = rawTitle.ifBlank { displayName.substringBeforeLast('.') }.ifBlank { "Untitled Tape" }
                    val artist = cursor.getString(artistCol)?.takeIf { it != "<unknown>" && it.isNotBlank() } ?: "Unknown Artist"
                    val album = cursor.getString(albumCol)?.takeIf { it != "<unknown>" && it.isNotBlank() } ?: "Local Library"
                    val albumId = cursor.getLong(albumIdCol)
                    // Only attach album art URI when albumId is valid (> 0); UI still falls back cleanly on load error
                    val artUri = if (albumId > 0L) ContentUris.withAppendedId(albumArtBase, albumId).toString() else null
                    val mime = cursor.getString(mimeCol) ?: "audio/mpeg"
                    val ext = displayName.substringAfterLast('.', "").uppercase().ifBlank { mimeToFormat(mime) }

                    val folderName = when {
                        relPathCol >= 0 -> cursor.getString(relPathCol)
                            ?.trim('/')
                            ?.substringAfterLast('/')
                            ?.ifBlank { "Device Storage" } ?: "Device Storage"
                        dataCol >= 0 -> cursor.getString(dataCol)
                            ?.substringBeforeLast('/')
                            ?.substringAfterLast('/')
                            ?.ifBlank { "Device Storage" } ?: "Device Storage"
                        else -> "Device Storage"
                    }

                    results.add(
                        TrackEntity(
                            id = "ms_$mediaId",
                            contentUri = contentUri.toString(),
                            title = title,
                            artist = artist,
                            album = album,
                            format = ext,
                            durationMs = cursor.getLong(durationCol).coerceAtLeast(0L),
                            sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                            mimeType = mime,
                            albumArtUri = artUri,
                            folderName = folderName,
                            addedAt = now
                        )
                    )
                }
            }
        }.onFailure { err ->
            DiagnosticLogger.log("MediaStore", "Scan failed: ${err.message}", isError = true)
        }

        DiagnosticLogger.log("MediaStore", "Scanned ${results.size} local music track(s)")
        results
    }

    suspend fun importSafUris(uris: List<Uri>): List<TrackEntity> = withContext(Dispatchers.IO) {
        val imported = mutableListOf<TrackEntity>()
        val now = System.currentTimeMillis()

        for (uri in uris) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            val meta = extractSafMetadata(uri, now)
            if (meta != null) {
                imported.add(meta)
            }
        }
        DiagnosticLogger.log("SAF", "Imported ${imported.size} audio file(s)")
        imported
    }

    private fun extractSafMetadata(uri: Uri, now: Long): TrackEntity? {
        return runCatching {
            var displayName = "Imported Track"
            var sizeBytes = 0L
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = c.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) sizeBytes = c.getLong(sizeIdx).coerceAtLeast(0L)
                }
            }

            val mime = context.contentResolver.getType(uri) ?: "audio/mpeg"
            val retriever = MediaMetadataRetriever()
            var title: String? = null
            var artist: String? = null
            var album: String? = null
            var durationMs = 0L

            try {
                retriever.setDataSource(context, uri)
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } catch (err: Exception) {
                DiagnosticLogger.log("SAF", "Metadata read warning for $displayName: ${err.message}")
            } finally {
                runCatching { retriever.release() }
            }

            val folderHint = uri.lastPathSegment
                ?.substringBeforeLast('/', "")
                ?.substringAfterLast(':', "")
                ?.substringAfterLast('/')
                ?.takeIf { it.isNotBlank() }
                ?: "Imported Files"

            val ext = displayName.substringAfterLast('.', "").uppercase().ifBlank { mimeToFormat(mime) }
            TrackEntity(
                id = "saf_${sha1Short(uri.toString())}",
                contentUri = uri.toString(),
                title = title?.takeIf { it.isNotBlank() } ?: displayName.substringBeforeLast('.'),
                artist = artist?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
                album = album?.takeIf { it.isNotBlank() } ?: "Imported Files",
                format = ext,
                durationMs = durationMs.coerceAtLeast(0L),
                sizeBytes = sizeBytes,
                mimeType = mime,
                albumArtUri = null,
                folderName = folderHint,
                addedAt = now
            )
        }.onFailure { err ->
            DiagnosticLogger.log("SAF", "Failed to import URI $uri: ${err.message}", isError = true)
        }.getOrNull()
    }

    private fun mimeToFormat(mime: String): String = when {
        mime.contains("flac", true) -> "FLAC"
        mime.contains("wav", true) -> "WAV"
        mime.contains("ogg", true) || mime.contains("opus", true) -> "OGG"
        mime.contains("mp4", true) || mime.contains("aac", true) || mime.contains("m4a", true) -> "M4A"
        else -> "MP3"
    }

    private fun sha1Short(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-1").digest(input.toByteArray())
        return bytes.take(8).joinToString("") { "%02x".format(it) }
    }
}
