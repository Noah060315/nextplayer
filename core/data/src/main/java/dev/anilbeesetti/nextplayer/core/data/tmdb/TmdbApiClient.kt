package dev.anilbeesetti.nextplayer.core.data.tmdb

import dev.anilbeesetti.nextplayer.core.model.TmdbMediaType
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Single

data class TmdbSearchMatch(
    val tmdbId: Int,
    val mediaType: TmdbMediaType,
    val title: String,
    val overview: String?,
    val posterUrl: String?,
    val backdropUrl: String?,
    val releaseYear: Int?,
    val rating: Double?,
)

interface TmdbApiClient {
    suspend fun search(query: ParsedVideoQuery, apiKey: String): TmdbSearchMatch?
}

@Single(binds = [TmdbApiClient::class])
class HttpTmdbApiClient : TmdbApiClient {

    internal var baseUrl: String = DEFAULT_BASE_URL

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    override suspend fun search(query: ParsedVideoQuery, apiKey: String): TmdbSearchMatch? =
        withContext(Dispatchers.IO) {
            val trimmedKey = apiKey.trim()
            if (trimmedKey.isEmpty() || !query.shouldQueryTmdb) return@withContext null

            val endpoint = when (query.mediaType) {
                TmdbMediaType.TV -> "search/tv"
                TmdbMediaType.MOVIE -> "search/movie"
                TmdbMediaType.UNKNOWN -> "search/multi"
            }

            val primaryMatch = executeSearch(
                endpoint = endpoint,
                query = query.title,
                year = query.year,
                expectedType = query.mediaType,
                apiKey = trimmedKey,
            )

            if (primaryMatch != null) return@withContext primaryMatch

            // If movie/tv search with a strict year missed, retry without year filter
            // (still scoring against year and enforcing strict title similarity).
            if (query.year != null) {
                val withoutYear = executeSearch(
                    endpoint = endpoint,
                    query = query.title,
                    year = query.year,
                    sendYearParam = false,
                    expectedType = query.mediaType,
                    apiKey = trimmedKey,
                )
                if (withoutYear != null) return@withContext withoutYear
            }

            if (endpoint != "search/multi") {
                return@withContext executeSearch(
                    endpoint = "search/multi",
                    query = query.title,
                    year = query.year,
                    sendYearParam = false,
                    expectedType = TmdbMediaType.UNKNOWN,
                    apiKey = trimmedKey,
                )
            }

            null
        }

    private fun executeSearch(
        endpoint: String,
        query: String,
        year: Int?,
        expectedType: TmdbMediaType,
        apiKey: String,
        sendYearParam: Boolean = true,
    ): TmdbSearchMatch? {
        val encodedQuery = URLEncoder.encode(
            query,
            Charsets.UTF_8.name(),
        )
        val isBearerToken = apiKey.length > 40 || apiKey.startsWith("eyJ")
        val urlBuilder = StringBuilder("$baseUrl/$endpoint?query=$encodedQuery&include_adult=false")
        if (!isBearerToken) {
            urlBuilder.append("&api_key=").append(
                URLEncoder.encode(
                    apiKey,
                    Charsets.UTF_8.name(),
                ),
            )
        }
        if (sendYearParam && year != null) {
            when (endpoint) {
                "search/movie" -> urlBuilder.append("&year=").append(year)
                "search/tv" -> urlBuilder.append("&first_air_date_year=").append(year)
            }
        }

        val connection = (URL(urlBuilder.toString()).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty(
                "Accept",
                "application/json",
            )
            if (isBearerToken) {
                setRequestProperty(
                    "Authorization",
                    "Bearer $apiKey",
                )
            }
        }

        return try {
            if (connection.responseCode !in 200..299) return null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val response = json.decodeFromString<TmdbSearchResponse>(body)
            val normalizedQuery = normalizeForMatch(query)
            if (normalizedQuery.length < 2) return null

            val bestScored = response.results
                .asSequence()
                .filter { it.mediaType != "person" }
                .filter { !(it.title ?: it.name).isNullOrBlank() }
                .mapNotNull { result ->
                    scoreCandidate(
                        result = result,
                        normalizedQuery = normalizedQuery,
                        queryYear = year,
                    )
                }
                .maxByOrNull { it.score } ?: return null

            val best = bestScored.result
            val resolvedType = when (best.mediaType?.lowercase()) {
                "tv" -> TmdbMediaType.TV

                "movie" -> TmdbMediaType.MOVIE

                else -> when (expectedType) {
                    TmdbMediaType.TV -> TmdbMediaType.TV

                    TmdbMediaType.MOVIE -> TmdbMediaType.MOVIE

                    TmdbMediaType.UNKNOWN -> if (!best.name.isNullOrBlank() &&
                        best.title.isNullOrBlank()
                    ) {
                        TmdbMediaType.TV
                    } else {
                        TmdbMediaType.MOVIE
                    }
                }
            }

            val resolvedTitle = (best.title ?: best.name)?.trim() ?: return null
            val resolvedYear = (best.releaseDate ?: best.firstAirDate)?.take(4)?.toIntOrNull()

            TmdbSearchMatch(
                tmdbId = best.id,
                mediaType = resolvedType,
                title = resolvedTitle,
                overview = best.overview?.trim()?.takeIf { it.isNotBlank() },
                posterUrl = best.posterPath?.takeIf {
                    it.isNotBlank()
                }?.let { "$POSTER_BASE_URL$it" },
                backdropUrl = best.backdropPath?.takeIf {
                    it.isNotBlank()
                }?.let { "$BACKDROP_BASE_URL$it" },
                releaseYear = resolvedYear,
                rating = best.voteAverage?.takeIf { it > 0.0 },
            )
        } catch (_: Throwable) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private data class ScoredCandidate(val result: TmdbSearchResult, val score: Double)

    private fun scoreCandidate(
        result: TmdbSearchResult,
        normalizedQuery: String,
        queryYear: Int?,
    ): ScoredCandidate? {
        val candidateTitles = listOfNotNull(
            result.title,
            result.name,
            result.originalTitle,
            result.originalName,
        ).map(::normalizeForMatch).filter { it.isNotBlank() }

        if (candidateTitles.isEmpty()) return null

        val similarity = candidateTitles.maxOf {
            titleSimilarity(
                normalizedQuery,
                it,
            )
        }
        val candidateYear = (result.releaseDate ?: result.firstAirDate)?.take(4)?.toIntOrNull()
        val yearDiff = if (queryYear != null && candidateYear != null) {
            abs(candidateYear - queryYear)
        } else {
            null
        }

        // Reject unrelated TMDB results rather than assigning a wrong title.
        val minSimilarity = when {
            yearDiff == 0 -> 0.58
            yearDiff == 1 -> 0.65
            else -> 0.72
        }
        if (similarity < minSimilarity) return null

        // If the filename explicitly specified a year and the candidate is far off, reject unless
        // the title is an exact match and very close.
        if (yearDiff != null && yearDiff > 2 && similarity < 0.96) return null

        var score = similarity * 600.0
        if (candidateTitles.any { it == normalizedQuery }) score += 250.0
        when (yearDiff) {
            0 -> score += 160.0
            1 -> score += 60.0
            null -> Unit
            else -> score -= (yearDiff * 40.0).coerceAtMost(200.0)
        }
        if (!result.posterPath.isNullOrBlank()) score += 25.0
        val popularityBoost = ln(1.0 + (result.popularity ?: 0.0).coerceAtLeast(0.0)) * 12.0
        score += popularityBoost.coerceAtMost(60.0)

        return ScoredCandidate(
            result = result,
            score = score,
        )
    }

    internal fun titleSimilarity(query: String, candidate: String): Double {
        if (query == candidate) return 1.0
        if (query.isEmpty() || candidate.isEmpty()) return 0.0

        val qTokens = query.split(' ').filter { it.isNotBlank() }.toSet()
        val cTokens = candidate.split(' ').filter { it.isNotBlank() }.toSet()
        val intersection = qTokens.intersect(cTokens).size
        val union = qTokens.union(cTokens).size
        val jaccard = if (union > 0) intersection.toDouble() / union.toDouble() else 0.0

        val maxLen = max(
            query.length,
            candidate.length,
        )
        val editRatio = 1.0 - (
            levenshtein(
                query,
                candidate,
            ).toDouble() / maxLen.toDouble()
            )

        // Reward cases where the query is an exact prefix/word subset (e.g. missing subtitle
        // like "Mission Impossible" vs "Mission Impossible Fallout") only when overlap is strong.
        val subsetBonus = if (qTokens.isNotEmpty() &&
            cTokens.containsAll(qTokens) &&
            qTokens.size.toDouble() / cTokens.size.toDouble() >= 0.6
        ) {
            0.12
        } else {
            0.0
        }

        return (0.55 * jaccard + 0.45 * editRatio + subsetBonus).coerceIn(
            0.0,
            1.0,
        )
    }

    private fun normalizeForMatch(text: String): String {
        val decomposed = Normalizer.normalize(
            text,
            Normalizer.Form.NFD,
        )
        val noDiacritics = DIACRITICS_REGEX.replace(
            decomposed,
            "",
        )
        return noDiacritics
            .lowercase()
            .replace(
                '&',
                ' ',
            )
            .replace(
                NON_ALNUM_REGEX,
                " ",
            )
            .replace(
                MULTISPACE_REGEX,
                " ",
            )
            .trim()
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length

        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(
                        curr[j - 1] + 1,
                        prev[j] + 1,
                    ),
                    prev[j - 1] + cost,
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }

    @Serializable
    private data class TmdbSearchResponse(val results: List<TmdbSearchResult> = emptyList())

    @Serializable
    private data class TmdbSearchResult(
        val id: Int,
        @SerialName("media_type")
        val mediaType: String? = null,
        val title: String? = null,
        val name: String? = null,
        @SerialName("original_title")
        val originalTitle: String? = null,
        @SerialName("original_name")
        val originalName: String? = null,
        val overview: String? = null,
        @SerialName("poster_path")
        val posterPath: String? = null,
        @SerialName("backdrop_path")
        val backdropPath: String? = null,
        @SerialName("release_date")
        val releaseDate: String? = null,
        @SerialName("first_air_date")
        val firstAirDate: String? = null,
        @SerialName("vote_average")
        val voteAverage: Double? = null,
        val popularity: Double? = null,
    )

    companion object {
        const val DEFAULT_BASE_URL = "https://api.themoviedb.org/3"

        // Compact poster size (w342) keeps network & memory footprint light on mobile and TV.
        const val POSTER_BASE_URL = "https://image.tmdb.org/t/p/w342"
        const val BACKDROP_BASE_URL = "https://image.tmdb.org/t/p/w780"
        private const val CONNECT_TIMEOUT_MS = 6_000
        private const val READ_TIMEOUT_MS = 6_000
        private val DIACRITICS_REGEX = Regex("""\p{InCombiningDiacriticalMarks}+""")
        private val NON_ALNUM_REGEX = Regex("""[^\p{L}\p{N}]+""")
        private val MULTISPACE_REGEX = Regex("""\s+""")
    }
}
