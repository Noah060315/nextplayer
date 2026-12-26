package dev.anilbeesetti.nextplayer.core.data.tmdb

import dev.anilbeesetti.nextplayer.core.data.BuildConfig
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.database.dao.TmdbMetadataDao
import dev.anilbeesetti.nextplayer.core.database.entities.TmdbMetadataEntity
import dev.anilbeesetti.nextplayer.core.model.TmdbMediaType
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.model.VideoTitleMetadata
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single

interface TmdbMetadataRepository {
    fun observeAllMetadata(): Flow<Map<String, VideoTitleMetadata>>
    fun effectiveApiKey(configuredKey: String): String
    suspend fun syncVideos(videos: List<Video>, forceRefresh: Boolean = false)
    suspend fun clearCache()
}

@Single(binds = [TmdbMetadataRepository::class])
class LocalTmdbMetadataRepository(
    private val tmdbMetadataDao: TmdbMetadataDao,
    private val fileMetadataExtractor: FileMetadataExtractor,
    private val tmdbApiClient: TmdbApiClient,
    private val preferencesRepository: PreferencesRepository,
) : TmdbMetadataRepository {

    override fun observeAllMetadata(): Flow<Map<String, VideoTitleMetadata>> =
        tmdbMetadataDao.observeAll().map { entities ->
            entities.associate { entity ->
                entity.uriString to entity.toModel()
            }
        }

    override fun effectiveApiKey(configuredKey: String): String =
        configuredKey.trim().ifBlank { BuildConfig.DEFAULT_TMDB_API_KEY.trim() }

    override suspend fun syncVideos(videos: List<Video>, forceRefresh: Boolean) {
        if (videos.isEmpty()) return
        withContext(Dispatchers.IO) {
            val currentPrefs = preferencesRepository.applicationPreferences.value
            val apiKey = effectiveApiKey(currentPrefs.tmdbApiKey)
            val hasApiKey = apiKey.isNotEmpty()
            val needsParserUpgrade = currentPrefs.tmdbParserVersion < CURRENT_PARSER_VERSION
            val cachedByUri = tmdbMetadataDao.getAll().associateBy { it.uriString }

            val videosToProcess = videos.filter { video ->
                val existing = cachedByUri[video.uriString]
                when {
                    forceRefresh || needsParserUpgrade -> true
                    existing == null -> true
                    existing.sourceModified != video.dateModified -> true
                    hasApiKey && !existing.syncedWithTmdbKey -> true
                    else -> false
                }
            }
            if (videosToProcess.isEmpty()) {
                if (needsParserUpgrade) {
                    preferencesRepository.updateApplicationPreferences {
                        it.copy(tmdbParserVersion = CURRENT_PARSER_VERSION)
                    }
                }
                return@withContext
            }

            // Deduplicate TMDB lookups across episodes of the same show within a single sync pass.
            val searchCache = ConcurrentHashMap<QueryCacheKey, TmdbSearchMatch?>()
            val semaphore = Semaphore(permits = MAX_CONCURRENT_PROBES)
            val now = System.currentTimeMillis()

            val updatedEntities = coroutineScope {
                videosToProcess.map { video ->
                    async {
                        semaphore.withPermit {
                            resolveVideoMetadata(
                                video = video,
                                apiKey = apiKey,
                                hasApiKey = hasApiKey,
                                searchCache = searchCache,
                                syncedAt = now,
                            )
                        }
                    }
                }.awaitAll()
            }

            if (updatedEntities.isNotEmpty()) {
                tmdbMetadataDao.upsertAll(updatedEntities)
            }
            if (needsParserUpgrade) {
                preferencesRepository.updateApplicationPreferences {
                    it.copy(tmdbParserVersion = CURRENT_PARSER_VERSION)
                }
            }
        }
    }

    override suspend fun clearCache() {
        tmdbMetadataDao.clearAll()
    }

    private suspend fun resolveVideoMetadata(
        video: Video,
        apiKey: String,
        hasApiKey: Boolean,
        searchCache: ConcurrentHashMap<QueryCacheKey, TmdbSearchMatch?>,
        syncedAt: Long,
    ): TmdbMetadataEntity {
        val embedded = fileMetadataExtractor.extract(
            uriString = video.uriString,
            path = video.path,
        )
        val parsed = VideoMetadataParser.parse(
            fileNameWithExtension = video.nameWithExtension,
            filePath = video.path,
            embedded = embedded,
        )

        val match = if (hasApiKey && parsed.shouldQueryTmdb) {
            val cacheKey = QueryCacheKey(
                title = parsed.title.lowercase(),
                year = parsed.year,
                mediaType = parsed.mediaType,
            )
            if (searchCache.containsKey(cacheKey)) {
                searchCache[cacheKey]
            } else {
                val fetched = tmdbApiClient.search(
                    query = parsed,
                    apiKey = apiKey,
                )
                if (fetched != null) {
                    searchCache[cacheKey] = fetched
                }
                fetched
            }
        } else {
            null
        }

        val episodeTitle = embedded.title
            ?.trim()
            ?.takeIf {
                it.isNotBlank() &&
                    !it.equals(
                        parsed.title,
                        ignoreCase = true,
                    ) &&
                    !it.equals(
                        match?.title,
                        ignoreCase = true,
                    )
            }

        return TmdbMetadataEntity(
            uriString = video.uriString,
            parsedTitle = parsed.title,
            parsedYear = parsed.year,
            seasonNumber = parsed.seasonNumber,
            episodeNumber = parsed.episodeNumber,
            mediaType = (match?.mediaType ?: parsed.mediaType).name,
            tmdbId = match?.tmdbId,
            title = match?.title ?: parsed.title,
            overview = match?.overview,
            posterUrl = match?.posterUrl,
            backdropUrl = match?.backdropUrl,
            releaseYear = match?.releaseYear ?: parsed.year,
            rating = match?.rating,
            episodeTitle = episodeTitle,
            sourceModified = video.dateModified,
            lastSyncedAt = syncedAt,
            syncedWithTmdbKey = hasApiKey,
        )
    }

    private data class QueryCacheKey(
        val title: String,
        val year: Int?,
        val mediaType: TmdbMediaType,
    )

    private companion object {
        const val MAX_CONCURRENT_PROBES = 3
        const val CURRENT_PARSER_VERSION = 2
    }
}

private fun TmdbMetadataEntity.toModel(): VideoTitleMetadata = VideoTitleMetadata(
    uriString = uriString,
    parsedTitle = parsedTitle,
    parsedYear = parsedYear,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    mediaType = runCatching {
        TmdbMediaType.valueOf(mediaType)
    }.getOrDefault(TmdbMediaType.UNKNOWN),
    tmdbId = tmdbId,
    title = title,
    overview = overview,
    posterUrl = posterUrl,
    backdropUrl = backdropUrl,
    releaseYear = releaseYear,
    rating = rating,
    episodeTitle = episodeTitle,
    sourceModified = sourceModified,
    lastSyncedAt = lastSyncedAt,
    syncedWithTmdbKey = syncedWithTmdbKey,
)
