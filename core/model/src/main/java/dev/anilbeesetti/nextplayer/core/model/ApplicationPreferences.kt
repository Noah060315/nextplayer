package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.Serializable

@Serializable
data class ApplicationPreferences(
    val sortBy: Sort.By = Sort.By.TITLE,
    val sortOrder: Sort.Order = Sort.Order.ASCENDING,
    val themeConfig: ThemeConfig = ThemeConfig.SYSTEM,
    val useHighContrastDarkTheme: Boolean = false,
    val useDynamicColors: Boolean = true,
    val useFrostedGlass: Boolean = true,
    val frostedGlassTransparency: Float = DEFAULT_FROSTED_GLASS_TRANSPARENCY,
    val frostedGlassBlurIntensity: Float = DEFAULT_FROSTED_GLASS_BLUR_INTENSITY,
    val frostedGlassLook: Float = DEFAULT_FROSTED_GLASS_LOOK,
    val frostedGlassBackgroundPath: String = "",
    val titleCardShape: TitleCardShape = TitleCardShape.ROUNDED,
    val markLastPlayedMedia: Boolean = true,
    val isHistoryPaused: Boolean = false,
    val includeNetworkWatchHistory: Boolean = true,
    val excludeFolders: List<String> = emptyList(),
    val mediaViewMode: MediaViewMode = MediaViewMode.TITLES,
    val mediaLayoutMode: MediaLayoutMode = MediaLayoutMode.LIST,
    val tmdbApiKey: String = "",
    val tmdbParserVersion: Int = 0,

    // Network browser
    val networkSortBy: Sort.By = Sort.By.TITLE,
    val networkSortOrder: Sort.Order = Sort.Order.ASCENDING,
    val networkMediaLayoutMode: MediaLayoutMode = MediaLayoutMode.LIST,

    // Fields
    val showDurationField: Boolean = true,
    val showFolderDurationField: Boolean = true,
    val showExtensionField: Boolean = false,
    val showPathField: Boolean = true,
    val showResolutionField: Boolean = false,
    val showSizeField: Boolean = false,
    val showThumbnailField: Boolean = true,
    val showPlayedProgress: Boolean = true,

    val newVideoThresholdDays: Int = 7,

    // Thumbnail generation
    val thumbnailGenerationStrategy: ThumbnailGenerationStrategy =
        ThumbnailGenerationStrategy.FRAME_AT_PERCENTAGE,
    val thumbnailFramePosition: Float = DEFAULT_THUMBNAIL_FRAME_POSITION,
) {

    companion object {
        const val DEFAULT_THUMBNAIL_FRAME_POSITION = 0.33f
        const val DEFAULT_FROSTED_GLASS_TRANSPARENCY = 0.65f
        const val DEFAULT_FROSTED_GLASS_BLUR_INTENSITY = 0.55f
        const val DEFAULT_FROSTED_GLASS_LOOK = 0.55f
    }
}
