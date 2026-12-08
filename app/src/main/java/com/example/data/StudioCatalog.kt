package com.example.data

import com.example.R
import com.example.model.Album
import com.example.model.Track
import com.example.model.TrackSource

object StudioCatalog {
    private fun rawUri(packageName: String, resId: Int): String =
        "android.resource://$packageName/$resId"

    fun studioTracks(packageName: String): List<Track> = listOf(
        Track(
            id = "studio_lluvia_lofi",
            title = "Lluvia de Neón",
            artist = "Kuro & Sónica Lab",
            album = "Nocturno Lo-Fi",
            genre = "Lo-Fi Chill",
            durationMs = 24_000L,
            uriString = rawUri(packageName, R.raw.track_lluvia_lofi),
            artworkResId = R.drawable.img_album_nocturno,
            accentColorHex = 0xFFFF6B4AL,
            source = TrackSource.STUDIO,
        ),
        Track(
            id = "studio_horizonte_chill",
            title = "Horizonte Urbano",
            artist = "Kuro & Sónica Lab",
            album = "Nocturno Lo-Fi",
            genre = "Downtempo",
            durationMs = 24_000L,
            uriString = rawUri(packageName, R.raw.track_horizonte_chill),
            artworkResId = R.drawable.img_album_nocturno,
            accentColorHex = 0xFFFF6B4AL,
            source = TrackSource.STUDIO,
        ),
        Track(
            id = "studio_brisa_acustica",
            title = "Brisa de Olivo",
            artist = "Mateo Soler",
            album = "Brisa Mediterránea",
            genre = "Acústico",
            durationMs = 24_000L,
            uriString = rawUri(packageName, R.raw.track_brisa_acustica),
            artworkResId = R.drawable.img_album_brisa,
            accentColorHex = 0xFFF7B267L,
            source = TrackSource.STUDIO,
        ),
        Track(
            id = "studio_cafe_bossa",
            title = "Café del Puerto",
            artist = "Mateo Soler",
            album = "Brisa Mediterránea",
            genre = "Bossa Jazz",
            durationMs = 24_000L,
            uriString = rawUri(packageName, R.raw.track_cafe_bossa),
            artworkResId = R.drawable.img_album_brisa,
            accentColorHex = 0xFFF7B267L,
            source = TrackSource.STUDIO,
        ),
        Track(
            id = "studio_aurora_ambient",
            title = "Aurora Boreal",
            artist = "Nébula Sur",
            album = "Aurora Polar",
            genre = "Ambient",
            durationMs = 26_000L,
            uriString = rawUri(packageName, R.raw.track_aurora_ambient),
            artworkResId = R.drawable.img_album_aurora,
            accentColorHex = 0xFF3DD69EL,
            source = TrackSource.STUDIO,
        ),
        Track(
            id = "studio_pulso_neon",
            title = "Pulso en Ámbar",
            artist = "Vektor 99",
            album = "Arquitectura Sonora",
            genre = "Synthwave",
            durationMs = 24_000L,
            uriString = rawUri(packageName, R.raw.track_pulso_neon),
            artworkResId = R.drawable.img_album_pulso,
            accentColorHex = 0xFF8F7CFFL,
            source = TrackSource.STUDIO,
        ),
    )

    val studioAlbums: List<Album> = listOf(
        Album(
            id = "album_nocturno",
            title = "Nocturno Lo-Fi",
            subtitle = "Beats cálidos para noches de lluvia",
            artist = "Kuro & Sónica Lab",
            artworkResId = R.drawable.img_album_nocturno,
            accentColorHex = 0xFFFF6B4AL,
            trackIds = listOf("studio_lluvia_lofi", "studio_horizonte_chill"),
        ),
        Album(
            id = "album_brisa",
            title = "Brisa Mediterránea",
            subtitle = "Cuerdas acústicas y bossa al atardecer",
            artist = "Mateo Soler",
            artworkResId = R.drawable.img_album_brisa,
            accentColorHex = 0xFFF7B267L,
            trackIds = listOf("studio_brisa_acustica", "studio_cafe_bossa"),
        ),
        Album(
            id = "album_aurora",
            title = "Aurora Polar",
            subtitle = "Paisajes ambientales de enfoque profundo",
            artist = "Nébula Sur",
            artworkResId = R.drawable.img_album_aurora,
            accentColorHex = 0xFF3DD69EL,
            trackIds = listOf("studio_aurora_ambient"),
        ),
        Album(
            id = "album_pulso",
            title = "Arquitectura Sonora",
            subtitle = "Sintetizadores analógicos y energía nocturna",
            artist = "Vektor 99",
            artworkResId = R.drawable.img_album_pulso,
            accentColorHex = 0xFF8F7CFFL,
            trackIds = listOf("studio_pulso_neon"),
        ),
    )
}
