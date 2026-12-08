package com.example.data

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.FavoriteTrackEntity
import com.example.data.local.ImportedTrackEntity
import com.example.data.local.PlayerPreferences
import com.example.data.local.SonicaDatabase
import com.example.data.local.UserPlaybackPrefs
import com.example.model.Album
import com.example.model.RepeatModeState
import com.example.model.Track
import com.example.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class MusicRepository(private val context: Context) {
    private val dao = SonicaDatabase.getInstance(context).sonicaDao()
    private val prefs = PlayerPreferences(context)
    private val studioTracksList: List<Track> = StudioCatalog.studioTracks(context.packageName)
    private val artCache = ConcurrentHashMap<String, ByteArray?>()

    val albums: List<Album> = StudioCatalog.studioAlbums

    val allTracksFlow: Flow<List<Track>> = dao.observeImportedTracks().combine(
        dao.observeFavoriteIds(),
    ) { imported, _ ->
        val deviceTracks = imported.map { entity ->
            Track(
                id = entity.id,
                title = entity.title,
                artist = entity.artist,
                album = entity.album,
                genre = "Archivo local",
                durationMs = entity.durationMs,
                uriString = entity.uriString,
                artworkResId = null,
                accentColorHex = 0xFF8F7CFFL,
                source = TrackSource.DEVICE,
            )
        }
        deviceTracks + studioTracksList
    }

    val favoriteIdsFlow: Flow<Set<String>> = dao.observeFavoriteIds().combine(
        dao.observeImportedTracks(),
    ) { favIds, _ -> favIds.toSet() }

    val preferencesFlow: Flow<UserPlaybackPrefs> = prefs.prefsFlow

    suspend fun toggleFavorite(trackId: String, currentlyFavorite: Boolean) {
        if (currentlyFavorite) {
            dao.removeFavorite(trackId)
        } else {
            dao.addFavorite(FavoriteTrackEntity(trackId = trackId, addedAt = System.currentTimeMillis()))
        }
    }

    suspend fun removeImportedTrack(trackId: String) {
        dao.deleteImportedTrack(trackId)
        dao.removeFavorite(trackId)
    }

    suspend fun setDarkTheme(enabled: Boolean) = prefs.setDarkTheme(enabled)

    suspend fun setShuffle(enabled: Boolean) = prefs.setShuffle(enabled)

    suspend fun setRepeatMode(mode: RepeatModeState) = prefs.setRepeatMode(mode)

    suspend fun setEqSettings(enabled: Boolean, preset: Int, bassBoost: Int) =
        prefs.setEqSettings(enabled, preset, bassBoost)

    suspend fun importLocalAudioUris(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext 0
        val entities = mutableListOf<ImportedTrackEntity>()
        val now = System.currentTimeMillis()
        for ((index, uri) in uris.withIndex()) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (_: SecurityException) {
                // Some document providers only grant temporary read access; continue gracefully
            } catch (_: Exception) {
            }

            val metadata = extractMetadata(uri)
            entities.add(
                ImportedTrackEntity(
                    id = "local_${uri.toString().hashCode()}",
                    uriString = uri.toString(),
                    title = metadata.title,
                    artist = metadata.artist,
                    album = metadata.album,
                    durationMs = metadata.durationMs,
                    addedAt = now + index,
                ),
            )
        }
        if (entities.isNotEmpty()) {
            dao.insertImportedTracks(entities)
        }
        entities.size
    }

    suspend fun loadEmbeddedArt(uriString: String): ByteArray? = withContext(Dispatchers.IO) {
        if (artCache.containsKey(uriString)) {
            return@withContext artCache[uriString]
        }
        val bytes = try {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, Uri.parse(uriString))
            val pic = retriever.embeddedPicture
            retriever.release()
            pic
        } catch (_: Exception) {
            null
        }
        artCache[uriString] = bytes
        bytes
    }

    private data class ExtractedAudioMeta(
        val title: String,
        val artist: String,
        val album: String,
        val durationMs: Long,
    )

    private fun extractMetadata(uri: Uri): ExtractedAudioMeta {
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var durationMs = 0L

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        if (title.isNullOrBlank()) {
            title = queryDisplayName(uri)?.substringBeforeLast('.') ?: "Pista local"
        }

        return ExtractedAudioMeta(
            title = title.trim(),
            artist = artist?.takeIf { it.isNotBlank() }?.trim() ?: "Artista desconocido",
            album = album?.takeIf { it.isNotBlank() }?.trim() ?: "Archivo del dispositivo",
            durationMs = durationMs.coerceAtLeast(0L),
        )
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else {
                        null
                    }
                }
        } catch (_: Exception) {
            null
        }
    }
}
