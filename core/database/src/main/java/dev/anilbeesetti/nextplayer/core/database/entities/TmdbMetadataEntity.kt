package dev.anilbeesetti.nextplayer.core.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tmdb_metadata",
    indices = [
        Index(value = ["tmdb_id"]),
    ],
)
data class TmdbMetadataEntity(
    @PrimaryKey
    @ColumnInfo(name = "uri")
    val uriString: String,
    @ColumnInfo(name = "parsed_title")
    val parsedTitle: String,
    @ColumnInfo(name = "parsed_year")
    val parsedYear: Int? = null,
    @ColumnInfo(name = "season_number")
    val seasonNumber: Int? = null,
    @ColumnInfo(name = "episode_number")
    val episodeNumber: Int? = null,
    @ColumnInfo(name = "media_type")
    val mediaType: String = "UNKNOWN",
    @ColumnInfo(name = "tmdb_id")
    val tmdbId: Int? = null,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "overview")
    val overview: String? = null,
    @ColumnInfo(name = "poster_url")
    val posterUrl: String? = null,
    @ColumnInfo(name = "backdrop_url")
    val backdropUrl: String? = null,
    @ColumnInfo(name = "release_year")
    val releaseYear: Int? = null,
    @ColumnInfo(name = "rating")
    val rating: Double? = null,
    @ColumnInfo(name = "episode_title")
    val episodeTitle: String? = null,
    @ColumnInfo(name = "source_modified")
    val sourceModified: Long = 0L,
    @ColumnInfo(name = "last_synced_at")
    val lastSyncedAt: Long = 0L,
    @ColumnInfo(name = "synced_with_tmdb_key")
    val syncedWithTmdbKey: Boolean = false,
)
