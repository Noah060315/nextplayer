package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.media.services.MediaOperationsService
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.MediaTitleGroup
import dev.anilbeesetti.nextplayer.core.model.TitleEpisode
import dev.anilbeesetti.nextplayer.core.model.TitleSeason
import dev.anilbeesetti.nextplayer.core.model.TmdbMediaType
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.RestorableFocusState
import dev.anilbeesetti.nextplayer.core.ui.components.rememberRestorableFocusState
import dev.anilbeesetti.nextplayer.core.ui.components.restorableFocusGroup
import dev.anilbeesetti.nextplayer.core.ui.components.restorableFocusItem
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.plus
import dev.anilbeesetti.nextplayer.core.ui.theme.LocalFrostedGlass
import dev.anilbeesetti.nextplayer.core.ui.theme.frostedGlassSurface
import dev.anilbeesetti.nextplayer.core.ui.theme.frostedModalBlur
import dev.anilbeesetti.nextplayer.core.ui.theme.toArtworkShape
import dev.anilbeesetti.nextplayer.core.ui.theme.toCardShape
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.DeleteConfirmationDialog
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionManager
import dev.anilbeesetti.nextplayer.feature.videopicker.state.rememberSelectionManager
import dev.anilbeesetti.nextplayer.feature.videopicker.state.toSelectedVideo
import java.util.Locale

private const val ALL_SEASONS_KEY = "all"
private const val UNKNOWN_SEASON_KEY = "unknown"

private sealed interface HoldActionTarget {
    val title: String
    val videos: List<Video>
    val isWatched: Boolean
        get() = videos.isNotEmpty() && videos.all { it.isWatched }

    data class TitleTarget(val group: MediaTitleGroup) : HoldActionTarget {
        override val title: String get() = group.title
        override val videos: List<Video> get() = group.videos
    }

    data class EpisodeTarget(val group: MediaTitleGroup, val episode: TitleEpisode) :
        HoldActionTarget {
        override val title: String get() = episode.cleanDisplayTitle(group.title)
        override val videos: List<Video> get() = listOf(episode.video)
    }

    data class ContinueWatchingTarget(val video: Video, val titleGroup: MediaTitleGroup?) :
        HoldActionTarget {
        override val title: String get() = titleGroup?.title ?: video.displayName
        override val videos: List<Video> get() = listOf(video)
    }
}

@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalMaterial3Api::class,
)
@Composable
fun TitlesHomeView(
    titleGroups: List<MediaTitleGroup>,
    recentlyPlayedVideo: Video?,
    preferences: ApplicationPreferences,
    hasConfiguredTmdbKey: Boolean,
    contentPadding: PaddingValues = PaddingValues(),
    selectionManager: SelectionManager = rememberSelectionManager(),
    lazyGridState: LazyGridState = rememberLazyGridState(),
    modifier: Modifier = Modifier,
    focusState: RestorableFocusState = rememberRestorableFocusState(),
    autoFocus: Boolean = true,
    onVideoClick: (Uri) -> Unit,
    onPlayVideos: (List<Uri>) -> Unit,
    onSetVideosWatched: (List<String>, Boolean) -> Unit = { _, _ -> },
    onDeleteVideos: (List<Uri>, Boolean) -> Unit = { _, _ -> },
    onOpenSettings: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val isTv = remember { context.isTelevision }
    val glass = LocalFrostedGlass.current

    var selectedSeriesGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var actionTarget by remember { mutableStateOf<HoldActionTarget?>(null) }
    var pendingDeleteVideos by remember { mutableStateOf<List<Video>?>(null) }
    var bannerDismissed by rememberSaveable { mutableStateOf(false) }

    val selectedSeriesGroup = remember(
        selectedSeriesGroupId,
        titleGroups,
    ) {
        selectedSeriesGroupId?.let { id ->
            titleGroups.firstOrNull { it.id == id && it.episodes.isNotEmpty() }
        }
    }

    val matchedGroups = remember(titleGroups) {
        titleGroups.filter { it.isTmdbMatched || it.mediaType != TmdbMediaType.UNKNOWN }
    }
    val otherGroups = remember(titleGroups) {
        titleGroups.filter { !it.isTmdbMatched && it.mediaType == TmdbMediaType.UNKNOWN }
    }
    val hasBothSections = matchedGroups.isNotEmpty() && otherGroups.isNotEmpty()
    val recentTitleGroup = remember(
        recentlyPlayedVideo,
        titleGroups,
    ) {
        recentlyPlayedVideo?.let { recent ->
            titleGroups.firstOrNull { group ->
                group.episodes.any { it.video.uriString == recent.uriString }
            }
        }
    }

    val minCardWidth = if (isTv) 160.dp else 116.dp
    val modalOpen = selectedSeriesGroup != null || actionTarget != null

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .frostedModalBlur(
                active = modalOpen,
                palette = glass,
            ),
    ) {
        val horizontalPadding = 12.dp
        val itemSpacing = 10.dp
        val availableWidth = (maxWidth - horizontalPadding * 2).coerceAtLeast(120.dp)
        val gridColumns = when (preferences.mediaLayoutMode) {
            MediaLayoutMode.LIST -> 1

            MediaLayoutMode.GRID -> (availableWidth / minCardWidth).toInt().coerceIn(
                2,
                6,
            )
        }

        LazyVerticalGrid(
            modifier = Modifier
                .fillMaxSize()
                .restorableFocusGroup(
                    state = focusState,
                    ready = autoFocus && titleGroups.isNotEmpty(),
                ),
            state = lazyGridState,
            columns = GridCells.Fixed(count = gridColumns),
            contentPadding = contentPadding + PaddingValues(
                horizontal = horizontalPadding,
                vertical = 10.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(itemSpacing),
            horizontalArrangement = Arrangement.spacedBy(itemSpacing),
        ) {
            if (!hasConfiguredTmdbKey && !bannerDismissed) {
                item(
                    key = "tmdb_setup_banner",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    TmdbSetupBanner(
                        onConfigureClick = onOpenSettings,
                        onDismissClick = { bannerDismissed = true },
                    )
                }
            }

            if (recentlyPlayedVideo != null) {
                item(
                    key = "continue_watching",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    ContinueWatchingCard(
                        video = recentlyPlayedVideo,
                        titleGroup = recentTitleGroup,
                        preferences = preferences,
                        onClick = { onVideoClick(recentlyPlayedVideo.uriString.toUri()) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            actionTarget = HoldActionTarget.ContinueWatchingTarget(
                                video = recentlyPlayedVideo,
                                titleGroup = recentTitleGroup,
                            )
                        },
                    )
                }
            }

            if (hasBothSections) {
                item(
                    key = "section_library_titles",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    ListSectionTitle(
                        text = "${
                            stringResource(R.string.tmdb_library_titles)
                        } (${matchedGroups.size})",
                        contentPadding = PaddingValues(
                            start = 4.dp,
                            top = 8.dp,
                            bottom = 2.dp,
                        ),
                    )
                }
            }

            val primaryList = if (hasBothSections) matchedGroups else titleGroups
            items(
                items = primaryList,
                key = { it.id },
            ) { group ->
                val isSelected by remember(
                    selectionManager,
                    group,
                ) {
                    derivedStateOf {
                        group.videos.all { selectionManager.isVideoSelected(it) }
                    }
                }
                val handleClick = {
                    if (selectionManager.isInSelectionMode) {
                        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        group.videos.forEach { selectionManager.toggleVideoSelection(it) }
                    } else if (group.isSeries && group.episodes.size > 1) {
                        selectedSeriesGroupId = group.id
                    } else {
                        onVideoClick(group.primaryVideo.uriString.toUri())
                    }
                }
                val handleLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (selectionManager.isInSelectionMode) {
                        group.videos.forEach { selectionManager.toggleVideoSelection(it) }
                    } else {
                        actionTarget = HoldActionTarget.TitleTarget(group = group)
                    }
                }

                if (preferences.mediaLayoutMode == MediaLayoutMode.GRID) {
                    TitlePosterCard(
                        group = group,
                        preferences = preferences,
                        selected = isSelected,
                        isRecentlyPlayed = group.episodes.any {
                            it.video.uriString == recentlyPlayedVideo?.uriString
                        },
                        modifier = Modifier.restorableFocusItem(
                            focusState,
                            group.id,
                        ),
                        onClick = handleClick,
                        onLongClick = handleLongClick,
                    )
                } else {
                    TitleListCard(
                        group = group,
                        preferences = preferences,
                        selected = isSelected,
                        isRecentlyPlayed = group.episodes.any {
                            it.video.uriString == recentlyPlayedVideo?.uriString
                        },
                        modifier = Modifier.restorableFocusItem(
                            focusState,
                            group.id,
                        ),
                        onClick = handleClick,
                        onLongClick = handleLongClick,
                    )
                }
            }

            if (hasBothSections) {
                item(
                    key = "section_other_videos",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    ListSectionTitle(
                        text = "${
                            stringResource(R.string.tmdb_other_videos)
                        } (${otherGroups.size})",
                        contentPadding = PaddingValues(
                            start = 4.dp,
                            top = 12.dp,
                            bottom = 2.dp,
                        ),
                    )
                }

                items(
                    items = otherGroups,
                    key = { it.id },
                ) { group ->
                    val isSelected by remember(
                        selectionManager,
                        group,
                    ) {
                        derivedStateOf {
                            group.videos.all { selectionManager.isVideoSelected(it) }
                        }
                    }
                    val handleClick = {
                        if (selectionManager.isInSelectionMode) {
                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            group.videos.forEach { selectionManager.toggleVideoSelection(it) }
                        } else {
                            onVideoClick(group.primaryVideo.uriString.toUri())
                        }
                    }
                    val handleLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (selectionManager.isInSelectionMode) {
                            group.videos.forEach { selectionManager.toggleVideoSelection(it) }
                        } else {
                            actionTarget = HoldActionTarget.TitleTarget(group = group)
                        }
                    }

                    if (preferences.mediaLayoutMode == MediaLayoutMode.GRID) {
                        TitlePosterCard(
                            group = group,
                            preferences = preferences,
                            selected = isSelected,
                            isRecentlyPlayed = group.episodes.any {
                                it.video.uriString == recentlyPlayedVideo?.uriString
                            },
                            modifier = Modifier.restorableFocusItem(
                                focusState,
                                group.id,
                            ),
                            onClick = handleClick,
                            onLongClick = handleLongClick,
                        )
                    } else {
                        TitleListCard(
                            group = group,
                            preferences = preferences,
                            selected = isSelected,
                            isRecentlyPlayed = group.episodes.any {
                                it.video.uriString == recentlyPlayedVideo?.uriString
                            },
                            modifier = Modifier.restorableFocusItem(
                                focusState,
                                group.id,
                            ),
                            onClick = handleClick,
                            onLongClick = handleLongClick,
                        )
                    }
                }
            }
        }
    }

    selectedSeriesGroup?.let { group ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedSeriesGroupId = null },
            sheetState = sheetState,
            containerColor = if (glass.isEnabled) {
                glass.modalGlass
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            TitleSeriesSheetContent(
                group = group,
                recentlyPlayedVideo = recentlyPlayedVideo,
                preferences = preferences,
                onPlayEpisode = { video ->
                    selectedSeriesGroupId = null
                    onVideoClick(video.uriString.toUri())
                },
                onPlayVideos = { videos ->
                    val uris = videos.map { it.uriString.toUri() }
                    selectedSeriesGroupId = null
                    onPlayVideos(uris)
                },
                onLongClickEpisode = { episode ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    actionTarget = HoldActionTarget.EpisodeTarget(
                        group = group,
                        episode = episode,
                    )
                },
            )
        }
    }

    actionTarget?.let { target ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { actionTarget = null },
            sheetState = sheetState,
            containerColor = if (glass.isEnabled) {
                glass.modalGlass
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            TitleItemActionSheet(
                target = target,
                onPlay = {
                    actionTarget = null
                    if (target.videos.size == 1) {
                        onVideoClick(target.videos.first().uriString.toUri())
                    } else {
                        onPlayVideos(target.videos.map { it.uriString.toUri() })
                    }
                },
                onToggleWatched = {
                    val uris = target.videos.map { it.uriString }
                    val newWatched = !target.isWatched
                    actionTarget = null
                    onSetVideosWatched(
                        uris,
                        newWatched,
                    )
                },
                onDelete = {
                    val videosToDelete = target.videos
                    actionTarget = null
                    pendingDeleteVideos = videosToDelete
                },
                onSelectMultiple = if (target is HoldActionTarget.TitleTarget) {
                    {
                        actionTarget = null
                        target.group.videos.forEach { selectionManager.selectVideo(it) }
                    }
                } else {
                    null
                },
            )
        }
    }

    pendingDeleteVideos?.let { videosToDelete ->
        DeleteConfirmationDialog(
            selectionItems = videosToDelete.map { it.toSelectedVideo() }.toSet(),
            trashSupported = MediaOperationsService.supportsTrash(),
            onConfirm = { permanently ->
                pendingDeleteVideos = null
                onDeleteVideos(
                    videosToDelete.map { it.uriString.toUri() },
                    permanently,
                )
            },
            onCancel = { pendingDeleteVideos = null },
        )
    }
}

@Composable
private fun TitleItemActionSheet(
    target: HoldActionTarget,
    onPlay: () -> Unit,
    onToggleWatched: () -> Unit,
    onDelete: () -> Unit,
    onSelectMultiple: (() -> Unit)?,
) {
    val subtitle = when (target) {
        is HoldActionTarget.TitleTarget -> buildMetadataLine(target.group)

        is HoldActionTarget.EpisodeTarget -> listOfNotNull(
            target.episode.episodeCode,
            target.episode.video.formattedDuration.takeIf { it.isNotBlank() },
        ).joinToString(separator = " • ")

        is HoldActionTarget.ContinueWatchingTarget -> listOfNotNull(
            target.titleGroup?.episodes
                ?.firstOrNull { it.video.uriString == target.video.uriString }
                ?.episodeCode,
            target.video.formattedDuration.takeIf { it.isNotBlank() },
        ).joinToString(separator = " • ")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                horizontal = 16.dp,
                vertical = 8.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = 4.dp,
                vertical = 4.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = target.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        ActionSheetRow(
            icon = if (target.isWatched) NextIcons.CheckBoxOutline else NextIcons.CheckBox,
            label = stringResource(
                if (target.isWatched) R.string.mark_as_unwatched else R.string.mark_as_watched,
            ),
            tint = MaterialTheme.colorScheme.primary,
            onClick = onToggleWatched,
        )
        ActionSheetRow(
            icon = NextIcons.Delete,
            label = stringResource(R.string.delete),
            tint = MaterialTheme.colorScheme.error,
            onClick = onDelete,
        )
        ActionSheetRow(
            icon = NextIcons.Play,
            label = stringResource(R.string.play),
            tint = MaterialTheme.colorScheme.onSurface,
            onClick = onPlay,
        )
        if (onSelectMultiple != null) {
            ActionSheetRow(
                icon = NextIcons.SelectAll,
                label = stringResource(R.string.select_multiple),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onSelectMultiple,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun ActionSheetRow(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    val glass = LocalFrostedGlass.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (glass.isEnabled) {
                    Modifier.frostedGlassSurface(
                        shape = shape,
                        palette = glass,
                        borderWidth = 0.8.dp,
                    )
                } else {
                    Modifier
                        .clip(shape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                },
            )
            .clickable(onClick = onClick)
            .padding(
                horizontal = 16.dp,
                vertical = 14.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = if (tint == MaterialTheme.colorScheme.error) {
                tint
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

@Composable
private fun TmdbSetupBanner(onConfigureClick: () -> Unit, onDismissClick: () -> Unit) {
    val glass = LocalFrostedGlass.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (glass.isEnabled) {
                    Modifier.frostedGlassSurface(
                        shape = shape,
                        palette = glass,
                    )
                } else {
                    Modifier
                        .clip(shape)
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f))
                },
            )
            .clickable(onClick = onConfigureClick)
            .padding(
                horizontal = 14.dp,
                vertical = 10.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = NextIcons.Movie,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.tmdb_setup_banner_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.tmdb_setup_banner_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = onDismissClick,
            modifier = Modifier.size(28.dp),
        ) {
            Icon(
                imageVector = NextIcons.Close,
                contentDescription = stringResource(R.string.cancel),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContinueWatchingCard(
    video: Video,
    titleGroup: MediaTitleGroup?,
    preferences: ApplicationPreferences,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val context = LocalContext.current
    val glass = LocalFrostedGlass.current
    val shape = preferences.titleCardShape.toCardShape(isWide = true)
    val artworkShape = preferences.titleCardShape.toArtworkShape(isLandscape = true)
    val displayTitle = titleGroup?.title ?: video.displayName
    val episodeTag = titleGroup?.episodes
        ?.firstOrNull { it.video.uriString == video.uriString }
        ?.episodeCode

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (glass.isEnabled) {
                    Modifier.frostedGlassSurface(
                        shape = shape,
                        palette = glass,
                    )
                } else {
                    Modifier
                        .clip(shape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                },
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(104.dp)
                .aspectRatio(16f / 10f)
                .clip(artworkShape)
                .background(MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp)),
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(titleGroup?.backdropUrl ?: titleGroup?.posterUrl ?: video.uriString)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.continue_watching),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (preferences.showPlayedProgress) {
                UnderTitleProgressBar(progress = video.playedPercentage ?: 0f)
            }
            val subtitle = listOfNotNull(
                episodeTag,
                video.formattedDuration.takeIf { it.isNotBlank() },
            ).joinToString(separator = " • ")
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = NextIcons.Play,
                contentDescription = stringResource(R.string.play),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TitlePosterCard(
    group: MediaTitleGroup,
    preferences: ApplicationPreferences,
    selected: Boolean,
    isRecentlyPlayed: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val context = LocalContext.current
    val glass = LocalFrostedGlass.current
    val shape = preferences.titleCardShape.toCardShape(isWide = false)
    val artworkShape = preferences.titleCardShape.toArtworkShape(isLandscape = false)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                when {
                    selected ->
                        Modifier
                            .clip(shape)
                            .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f))
                            .border(
                                2.dp,
                                MaterialTheme.colorScheme.primary,
                                shape,
                            )

                    glass.isEnabled -> Modifier.frostedGlassSurface(
                        shape = shape,
                        palette = glass,
                    )

                    else ->
                        Modifier
                            .clip(shape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                },
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(artworkShape)
                .background(MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp)),
        ) {
            Icon(
                imageVector = if (group.isSeries) NextIcons.Tv else NextIcons.Movie,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(36.dp),
            )
            if (preferences.showThumbnailField) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(group.posterUrl ?: group.primaryVideo.uriString)
                        .crossfade(true)
                        .build(),
                    contentDescription = group.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.65f),
                            ),
                        ),
                    ),
            )
            group.rating?.let { rating ->
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(
                            horizontal = 6.dp,
                            vertical = 2.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = NextIcons.Star,
                        contentDescription = null,
                        tint = Color(0xFFFFC107),
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.1f",
                            rating,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                }
            }
            if (group.isWatched) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = NextIcons.Check,
                        contentDescription = stringResource(R.string.watched),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            } else if (group.episodes.size > 1) {
                InfoChip(
                    text = "${group.episodes.size}",
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    backgroundColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(8.dp),
                )
            }
            if (group.episodes.size == 1 &&
                preferences.showDurationField &&
                group.primaryVideo.formattedDuration.isNotBlank()
            ) {
                InfoChip(
                    text = group.primaryVideo.formattedDuration,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp),
                    backgroundColor = Color.Black.copy(alpha = 0.65f),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(6.dp),
                )
            }
        }

        Column(
            modifier = Modifier.padding(
                horizontal = 4.dp,
                vertical = 2.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = group.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isRecentlyPlayed && preferences.markLastPlayedMedia) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (preferences.showPlayedProgress) {
                UnderTitleProgressBar(progress = group.playedPercentage ?: 0f)
            }
            val metaLine = buildMetadataLine(group)
            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TitleListCard(
    group: MediaTitleGroup,
    preferences: ApplicationPreferences,
    selected: Boolean,
    isRecentlyPlayed: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val context = LocalContext.current
    val glass = LocalFrostedGlass.current
    val shape = preferences.titleCardShape.toCardShape(isWide = true)
    val artworkShape = preferences.titleCardShape.toArtworkShape(isLandscape = false)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                when {
                    selected ->
                        Modifier
                            .clip(shape)
                            .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f))
                            .border(
                                2.dp,
                                MaterialTheme.colorScheme.primary,
                                shape,
                            )

                    glass.isEnabled -> Modifier.frostedGlassSurface(
                        shape = shape,
                        palette = glass,
                    )

                    else ->
                        Modifier
                            .clip(shape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                },
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(74.dp)
                .aspectRatio(2f / 3f)
                .clip(artworkShape)
                .background(MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp)),
        ) {
            Icon(
                imageVector = if (group.isSeries) NextIcons.Tv else NextIcons.Movie,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(28.dp),
            )
            if (preferences.showThumbnailField) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(group.posterUrl ?: group.primaryVideo.uriString)
                        .crossfade(true)
                        .build(),
                    contentDescription = group.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (group.isWatched) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = NextIcons.Check,
                        contentDescription = stringResource(R.string.watched),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = group.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isRecentlyPlayed && preferences.markLastPlayedMedia) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (preferences.showPlayedProgress) {
                UnderTitleProgressBar(progress = group.playedPercentage ?: 0f)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                group.rating?.let { rating ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            imageVector = NextIcons.Star,
                            contentDescription = null,
                            tint = Color(0xFFFFC107),
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.1f",
                                rating,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                val metaLine = buildMetadataLine(group)
                if (metaLine.isNotBlank()) {
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val secondaryText = group.overview
                ?: if (group.episodes.size == 1 && preferences.showDurationField) {
                    group.primaryVideo.formattedDuration.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            if (!secondaryText.isNullOrBlank()) {
                Text(
                    text = secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TitleSeriesSheetContent(
    group: MediaTitleGroup,
    recentlyPlayedVideo: Video?,
    preferences: ApplicationPreferences,
    onPlayEpisode: (Video) -> Unit,
    onPlayVideos: (List<Video>) -> Unit,
    onLongClickEpisode: (TitleEpisode) -> Unit,
) {
    val context = LocalContext.current
    val seasons = remember(group.episodes) { group.seasons }
    val defaultSeasonKey = remember(
        group.id,
        seasons,
        recentlyPlayedVideo?.uriString,
    ) {
        if (seasons.size <= 1) {
            seasons.firstOrNull()?.seasonKey() ?: ALL_SEASONS_KEY
        } else {
            val recentSeason = recentlyPlayedVideo?.let { recent ->
                seasons.firstOrNull { season ->
                    season.episodes.any { it.video.uriString == recent.uriString }
                }
            }
            val firstUnwatched = seasons.firstOrNull { !it.isWatched }
            (recentSeason ?: firstUnwatched ?: seasons.first()).seasonKey()
        }
    }
    var selectedSeasonKey by rememberSaveable(group.id) { mutableStateOf(defaultSeasonKey) }
    val activeSeasonKey = remember(
        selectedSeasonKey,
        seasons,
    ) {
        when {
            seasons.size <= 1 -> seasons.firstOrNull()?.seasonKey() ?: ALL_SEASONS_KEY
            selectedSeasonKey == ALL_SEASONS_KEY -> ALL_SEASONS_KEY
            seasons.any { it.seasonKey() == selectedSeasonKey } -> selectedSeasonKey
            else -> seasons.first().seasonKey()
        }
    }
    val selectedSeason = remember(
        seasons,
        activeSeasonKey,
    ) {
        seasons.firstOrNull { it.seasonKey() == activeSeasonKey }
    }
    val visibleSeasons = remember(
        seasons,
        activeSeasonKey,
        selectedSeason,
    ) {
        if (activeSeasonKey == ALL_SEASONS_KEY || selectedSeason == null) {
            seasons
        } else {
            listOf(selectedSeason)
        }
    }
    val playVideos = remember(
        visibleSeasons,
        group.videos,
    ) {
        if (visibleSeasons.size == 1) visibleSeasons.first().videos else group.videos
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                horizontal = 16.dp,
                vertical = 8.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(76.dp)
                    .aspectRatio(2f / 3f)
                    .clip(preferences.titleCardShape.toArtworkShape(isLandscape = false))
                    .background(MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp)),
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(group.posterUrl ?: group.primaryVideo.uriString)
                        .crossfade(true)
                        .build(),
                    contentDescription = group.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildMetadataLine(group)
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = group.overview ?: stringResource(R.string.tmdb_no_overview),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Button(
            onClick = { onPlayVideos(playVideos) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = NextIcons.Play,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(
                    if (seasons.size > 1 && selectedSeason != null) {
                        R.string.tmdb_play_season
                    } else {
                        R.string.play_all
                    },
                ),
            )
        }

        if (seasons.size > 1) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = seasons,
                    key = { it.seasonKey() },
                ) { season ->
                    val key = season.seasonKey()
                    FilterChip(
                        selected = activeSeasonKey == key,
                        onClick = { selectedSeasonKey = key },
                        label = {
                            Text(
                                text = season.displayLabel(),
                                color = if (activeSeasonKey == key) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        },
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = activeSeasonKey == key,
                            selectedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
                item(key = ALL_SEASONS_KEY) {
                    FilterChip(
                        selected = activeSeasonKey == ALL_SEASONS_KEY,
                        onClick = { selectedSeasonKey = ALL_SEASONS_KEY },
                        label = {
                            Text(
                                text = stringResource(R.string.tmdb_all_seasons),
                                color = if (activeSeasonKey == ALL_SEASONS_KEY) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        },
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = activeSeasonKey == ALL_SEASONS_KEY,
                            selectedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            visibleSeasons.forEach { season ->
                item(key = "header_${season.seasonKey()}") {
                    SeasonSectionHeader(
                        season = season,
                        showProgress = preferences.showPlayedProgress,
                    )
                }
                items(
                    items = season.episodes,
                    key = { it.video.uriString },
                ) { episode ->
                    EpisodeRow(
                        showTitle = group.title,
                        episode = episode,
                        preferences = preferences,
                        onClick = { onPlayEpisode(episode.video) },
                        onLongClick = { onLongClickEpisode(episode) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SeasonSectionHeader(season: TitleSeason, showProgress: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                top = 4.dp,
                bottom = 2.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = season.displayLabel(),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = pluralStringResource(
                    R.plurals.tmdb_episode_count,
                    season.episodes.size,
                    season.episodes.size,
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (showProgress && (season.playedPercentage ?: 0f) > 0f) {
            UnderTitleProgressBar(progress = season.playedPercentage ?: 0f)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpisodeRow(
    showTitle: String,
    episode: TitleEpisode,
    preferences: ApplicationPreferences,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val context = LocalContext.current
    val glass = LocalFrostedGlass.current
    val shape = preferences.titleCardShape.toCardShape(isWide = true)
    val artworkShape = preferences.titleCardShape.toArtworkShape(isLandscape = true)
    val badgeText = episode.episodeNumber?.let { "E%02d".format(it) } ?: episode.episodeCode
    val cleanTitle = remember(
        episode.video.uriString,
        episode.episodeTitle,
        episode.video.displayName,
        showTitle,
    ) {
        episode.cleanDisplayTitle(showTitle = showTitle)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (glass.isEnabled) {
                    Modifier.frostedGlassSurface(
                        shape = shape,
                        palette = glass,
                        borderWidth = 0.8.dp,
                    )
                } else {
                    Modifier
                        .clip(shape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                },
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .width(92.dp)
                .aspectRatio(16f / 10f)
                .clip(artworkShape)
                .background(MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp)),
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(episode.video.uriString)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (!badgeText.isNullOrBlank()) {
                InfoChip(
                    text = badgeText,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp),
                    backgroundColor = Color.Black.copy(alpha = 0.7f),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(6.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = cleanTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (preferences.showPlayedProgress) {
                UnderTitleProgressBar(progress = episode.video.playedPercentage ?: 0f)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (episode.video.formattedDuration.isNotBlank()) {
                    Text(
                        text = episode.video.formattedDuration,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (episode.video.isWatched) {
                    Icon(
                        imageVector = NextIcons.CheckBox,
                        contentDescription = stringResource(R.string.watched),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        Icon(
            imageVector = NextIcons.Play,
            contentDescription = stringResource(R.string.play),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun UnderTitleProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val clamped = progress.coerceIn(
        0f,
        1f,
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)),
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = clamped.coerceAtLeast(0.03f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

private fun TitleSeason.seasonKey(): String = seasonNumber?.toString() ?: UNKNOWN_SEASON_KEY

@Composable
private fun TitleSeason.displayLabel(): String = when (val num = seasonNumber) {
    null -> stringResource(R.string.tmdb_other_episodes)

    0 -> stringResource(R.string.tmdb_specials_season)

    else -> stringResource(
        R.string.tmdb_season_number,
        num,
    )
}

@Composable
private fun buildMetadataLine(group: MediaTitleGroup): String {
    val parts = mutableListOf<String>()
    group.releaseYear?.let { parts.add(it.toString()) }
    if (group.distinctSeasonCount > 1) {
        parts.add(
            pluralStringResource(
                R.plurals.tmdb_season_count,
                group.distinctSeasonCount,
                group.distinctSeasonCount,
            ),
        )
    }
    when {
        group.episodes.size > 1 -> parts.add(
            pluralStringResource(
                R.plurals.tmdb_episode_count,
                group.episodes.size,
                group.episodes.size,
            ),
        )

        group.mediaType == TmdbMediaType.TV -> parts.add(stringResource(R.string.tmdb_tv_show))

        group.mediaType == TmdbMediaType.MOVIE -> parts.add(stringResource(R.string.tmdb_movie))
    }
    return parts.joinToString(separator = " • ")
}
