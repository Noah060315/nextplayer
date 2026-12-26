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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.MediaTitleGroup
import dev.anilbeesetti.nextplayer.core.model.TitleEpisode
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
import dev.anilbeesetti.nextplayer.core.ui.theme.toArtworkShape
import dev.anilbeesetti.nextplayer.core.ui.theme.toCardShape
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionManager
import dev.anilbeesetti.nextplayer.feature.videopicker.state.rememberSelectionManager
import java.util.Locale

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
    onOpenSettings: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val isTv = remember { context.isTelevision }
    val glass = LocalFrostedGlass.current

    var selectedSeriesGroup by remember { mutableStateOf<MediaTitleGroup?>(null) }
    var bannerDismissed by rememberSaveable { mutableStateOf(false) }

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

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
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
                    )
                }
            }

            if (hasBothSections) {
                item(
                    key = "section_library_titles",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    ListSectionTitle(
                        text = "${stringResource(
                            R.string.tmdb_library_titles,
                        )} (${matchedGroups.size})",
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
                        selectedSeriesGroup = group
                    } else {
                        onVideoClick(group.primaryVideo.uriString.toUri())
                    }
                }
                val handleLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    group.videos.forEach { selectionManager.toggleVideoSelection(it) }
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
                        text = "${stringResource(
                            R.string.tmdb_other_videos,
                        )} (${otherGroups.size})",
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
                        group.videos.forEach { selectionManager.toggleVideoSelection(it) }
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
            onDismissRequest = { selectedSeriesGroup = null },
            sheetState = sheetState,
            containerColor = if (glass.isEnabled) {
                glass.strongGlass
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ) {
            TitleSeriesSheetContent(
                group = group,
                onPlayEpisode = { video ->
                    selectedSeriesGroup = null
                    onVideoClick(video.uriString.toUri())
                },
                onPlayAll = {
                    val uris = group.videos.map { it.uriString.toUri() }
                    selectedSeriesGroup = null
                    onPlayVideos(uris)
                },
            )
        }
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
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    video: Video,
    titleGroup: MediaTitleGroup?,
    preferences: ApplicationPreferences,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val glass = LocalFrostedGlass.current
    val shape = preferences.titleCardShape.toCardShape()
    val artworkShape = preferences.titleCardShape.toArtworkShape()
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
            .clickable(onClick = onClick)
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
    val shape = preferences.titleCardShape.toCardShape()
    val artworkShape = preferences.titleCardShape.toArtworkShape()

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
            if (group.episodes.size > 1) {
                InfoChip(
                    text = "${group.episodes.size}",
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    backgroundColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(8.dp),
                )
            } else if (preferences.showDurationField &&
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
    val shape = preferences.titleCardShape.toCardShape()
    val artworkShape = preferences.titleCardShape.toArtworkShape()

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
    onPlayEpisode: (Video) -> Unit,
    onPlayAll: () -> Unit,
) {
    val context = LocalContext.current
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
                    .clip(RoundedCornerShape(12.dp))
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
            onClick = onPlayAll,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = NextIcons.Play,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = stringResource(R.string.play_all))
        }

        Text(
            text = stringResource(R.string.tmdb_episodes),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            items(
                items = group.episodes,
                key = { it.video.uriString },
            ) { episode ->
                EpisodeRow(
                    episode = episode,
                    onClick = { onPlayEpisode(episode.video) },
                )
            }
        }
    }
}

@Composable
private fun EpisodeRow(episode: TitleEpisode, onClick: () -> Unit) {
    val context = LocalContext.current
    val glass = LocalFrostedGlass.current
    val shape = RoundedCornerShape(12.dp)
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
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                },
            )
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .width(88.dp)
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(8.dp))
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
            episode.video.playedPercentage?.let { progress ->
                ProgressStrip(
                    progress = progress,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val heading = listOfNotNull(
                episode.episodeCode,
                episode.episodeTitle ?: episode.video.displayName,
            ).joinToString(separator = " • ")
            Text(
                text = heading,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (episode.video.formattedDuration.isNotBlank()) {
                Text(
                    text = episode.video.formattedDuration,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)),
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = clamped)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
private fun ProgressStrip(progress: Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(4.dp)
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.45f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(
                    fraction = progress.coerceIn(
                        0f,
                        1f,
                    ),
                )
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}

@Composable
private fun buildMetadataLine(group: MediaTitleGroup): String {
    val parts = mutableListOf<String>()
    group.releaseYear?.let { parts.add(it.toString()) }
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
