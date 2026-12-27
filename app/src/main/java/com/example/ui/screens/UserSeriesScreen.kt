package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CinovaFormatters
import com.example.data.model.PlaybackRequest
import com.example.data.model.Series
import com.example.data.model.SeriesEpisode
import com.example.ui.components.CinovaEmptyState
import com.example.ui.components.CinovaGradientButton
import com.example.ui.components.CinovaHeaderBrand
import com.example.ui.components.CinovaRemoteOrAssetImage
import com.example.ui.components.SeriesPosterCard
import com.example.ui.components.ShimmerBox
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaBorder
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceHigh
import com.example.ui.theme.CinovaGold
import com.example.ui.theme.CinovaGoldSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun UserSeriesScreen(
    seriesList: List<Series>,
    isLoading: Boolean,
    isSubscribed: Boolean,
    imageCache: Map<String, Bitmap>,
    onRequestAsset: (String) -> Unit,
    onSelectSeries: (Series) -> Unit,
    onViewPlans: () -> Unit,
) {
    val featured = seriesList.firstOrNull { it.featured } ?: seriesList.firstOrNull()
    val genres = seriesList.map { it.genre }.filter { it.isNotBlank() }.distinct()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBlack),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CinovaHeaderBrand()
                if (!isSubscribed) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = CinovaGold.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onViewPlans)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Plans", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = CinovaGold)
                        }
                    }
                }
            }
        }

        if (isLoading) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    ShimmerBox(modifier = Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(22.dp)))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        repeat(3) {
                            ShimmerBox(modifier = Modifier.weight(1f).aspectRatio(2f / 3f).clip(RoundedCornerShape(16.dp)))
                        }
                    }
                }
            }
        } else if (seriesList.isEmpty()) {
            item {
                CinovaEmptyState(
                    icon = Icons.Outlined.VideoLibrary,
                    title = "No Series Published Yet",
                    subtitle = "Multi-season shows and merged full-series streams added by the Cinova admin will appear here.",
                    actionLabel = "View Subscription Plans",
                    onAction = onViewPlans
                )
            }
        } else {
            if (featured != null) {
                item {
                    FeaturedSeriesBanner(
                        series = featured,
                        isSubscribed = isSubscribed,
                        imageCache = imageCache,
                        onRequestAsset = onRequestAsset,
                        onClick = { onSelectSeries(featured) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            if (genres.size > 1) {
                genres.forEach { genre ->
                    val genreItems = seriesList.filter { it.genre.equals(genre, ignoreCase = true) }
                    if (genreItems.isNotEmpty()) {
                        item(key = "sgenre_$genre") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(genre, style = MaterialTheme.typography.titleLarge, color = TextPrimary, modifier = Modifier.padding(horizontal = 16.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(genreItems, key = { "${genre}_${it.id}" }) { s ->
                                        SeriesPosterCard(
                                            series = s,
                                            isSubscribed = isSubscribed,
                                            imageCache = imageCache,
                                            onRequestAsset = onRequestAsset,
                                            onClick = { onSelectSeries(s) },
                                            modifier = Modifier.width(148.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "All Series (${seriesList.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            val chunked = seriesList.chunked(2)
            items(chunked.size) { rowIndex ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    chunked[rowIndex].forEach { s ->
                        SeriesPosterCard(
                            series = s,
                            isSubscribed = isSubscribed,
                            imageCache = imageCache,
                            onRequestAsset = onRequestAsset,
                            onClick = { onSelectSeries(s) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (chunked[rowIndex].size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedSeriesBanner(
    series: Series,
    isSubscribed: Boolean,
    imageCache: Map<String, Bitmap>,
    onRequestAsset: (String) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.28f)),
        color = CinemaSurface,
        modifier = modifier
            .fillMaxWidth()
            .height(330.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("featured_series_banner")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            CinovaRemoteOrAssetImage(
                url = series.backdropUrl.ifBlank { series.posterUrl },
                assetId = series.backdropAssetId.ifBlank { series.posterAssetId },
                imageCache = imageCache,
                onRequestAsset = onRequestAsset,
                contentDescription = "${series.title} artwork",
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.15f),
                        0.45f to Color.Black.copy(alpha = 0.45f),
                        1f to Color(0xF5070709)
                    )
                )
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = CinovaGold,
                modifier = Modifier.align(Alignment.TopStart).padding(14.dp)
            ) {
                Text(
                    text = if (series.mergeIntoSingleVideo) "MERGED SERIES" else "FEATURED SERIES",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color(0xFF140D00),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Column(
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = series.title,
                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${series.releaseYear} • ${series.genre} • ${series.summaryLabel()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = CinovaGoldSoft,
                    maxLines = 1
                )
                Text(
                    text = series.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Button(
                    onClick = onClick,
                    colors = ButtonDefaults.buttonColors(containerColor = CinovaGold, contentColor = Color(0xFF140D00)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        imageVector = if (isSubscribed) Icons.Default.PlayArrow else Icons.Default.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSubscribed && series.mergeIntoSingleVideo) "Watch All Merged" else if (isSubscribed) "Browse Seasons" else "View Details",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun SeriesDetailsScreen(
    series: Series,
    isSubscribed: Boolean,
    imageCache: Map<String, Bitmap>,
    onRequestAsset: (String) -> Unit,
    onStartPlayback: (PlaybackRequest) -> Unit,
    onViewSubscriptionPlans: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val seasons = remember(series) { series.seasonNumbers() }
    var selectedSeason by remember(series.id) { mutableLongStateOf(seasons.firstOrNull() ?: 1L) }
    val seasonEpisodes = remember(series, selectedSeason) { series.episodesForSeason(selectedSeason) }
    val allPlayable = remember(series) { series.playableEpisodes() }
    val hasSingleMerged = series.hasSingleMergedFile()

    Box(modifier = Modifier.fillMaxSize().background(CinemaBlack)) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(modifier = Modifier.fillMaxWidth().height(270.dp)) {
                CinovaRemoteOrAssetImage(
                    url = series.backdropUrl.ifBlank { series.posterUrl },
                    assetId = series.backdropAssetId.ifBlank { series.posterAssetId },
                    imageCache = imageCache,
                    onRequestAsset = onRequestAsset,
                    contentDescription = "${series.title} backdrop",
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.55f),
                            0.5f to Color.Black.copy(alpha = 0.25f),
                            1f to CinemaBlack
                        )
                    )
                )
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier.padding(16.dp).align(Alignment.TopStart)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("series_details_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Bottom) {
                    CinovaRemoteOrAssetImage(
                        url = series.posterUrl,
                        assetId = series.posterAssetId,
                        imageCache = imageCache,
                        onRequestAsset = onRequestAsset,
                        contentDescription = "${series.title} poster",
                        modifier = Modifier.width(108.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp))
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(series.title, style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(16.dp))
                            Text("${series.releaseYear}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Text("•", color = TextTertiary)
                            Text(series.summaryLabel(), style = MaterialTheme.typography.bodySmall, color = CinovaGoldSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = CinemaSurfaceHigh,
                                border = BorderStroke(1.dp, CinemaBorder)
                            ) {
                                Text(series.genre, style = MaterialTheme.typography.labelMedium, color = CinovaGoldSoft, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                            if (series.rating.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(series.rating, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                }
                            }
                        }
                    }
                }

                if (isSubscribed) {
                    if (hasSingleMerged) {
                        CinovaGradientButton(
                            text = "Watch Full Merged Series",
                            onClick = { onStartPlayback(PlaybackRequest.SeriesMergedFile(series = series)) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "play_merged_series_button"
                        )
                    } else if (allPlayable.isNotEmpty()) {
                        CinovaGradientButton(
                            text = if (series.mergeIntoSingleVideo) "Play All Seasons Merged (${allPlayable.size} Ep)" else "Play From S${allPlayable.first().seasonNumber} E${allPlayable.first().episodeNumber}",
                            onClick = {
                                onStartPlayback(
                                    PlaybackRequest.SeriesPlaylist(
                                        series = series,
                                        episodes = allPlayable,
                                        startIndex = 0,
                                        mergedMode = series.mergeIntoSingleVideo,
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "play_all_series_button"
                        )
                        if (!series.mergeIntoSingleVideo && allPlayable.size > 1) {
                            OutlinedButton(
                                onClick = {
                                    onStartPlayback(
                                        PlaybackRequest.SeriesPlaylist(
                                            series = series,
                                            episodes = allPlayable,
                                            startIndex = 0,
                                            mergedMode = true,
                                        )
                                    )
                                },
                                border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("binge_merged_button")
                            ) {
                                Icon(Icons.Default.MergeType, contentDescription = null, tint = CinovaGold)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play All Back-to-Back (Merged)", color = CinovaGold, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = StatusAmberContainer,
                        border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.msg_subscription_required), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = CinovaGoldSoft)
                            }
                            CinovaGradientButton(
                                text = stringResource(R.string.cta_view_plans),
                                onClick = onViewSubscriptionPlans,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Synopsis", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text(series.description, style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
                }

                if (seasons.isNotEmpty()) {
                    Text(
                        text = if (hasSingleMerged) "Seasons & Chapters" else "Seasons & Episodes",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(seasons) { season ->
                            val active = season == selectedSeason
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (active) CinovaGold else CinemaSurface,
                                border = BorderStroke(1.dp, if (active) CinovaGold else CinemaBorder),
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { selectedSeason = season }
                                    .testTag("season_chip_$season")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 18.dp)
                                ) {
                                    Text(
                                        text = "Season $season",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (active) Color(0xFF140D00) else TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        seasonEpisodes.forEach { ep ->
                            EpisodeRowCard(
                                episode = ep,
                                isSubscribed = isSubscribed,
                                isChapterMode = hasSingleMerged,
                                onClick = {
                                    if (!isSubscribed) {
                                        onViewSubscriptionPlans()
                                    } else if (hasSingleMerged) {
                                        onStartPlayback(
                                            PlaybackRequest.SeriesMergedFile(
                                                series = series,
                                                startEpisodeId = ep.id,
                                            )
                                        )
                                    } else if (ep.hasPlayableVideo()) {
                                        val startIdx = allPlayable.indexOfFirst { it.id == ep.id }.coerceAtLeast(0)
                                        onStartPlayback(
                                            PlaybackRequest.SeriesPlaylist(
                                                series = series,
                                                episodes = allPlayable,
                                                startIndex = startIdx,
                                                mergedMode = series.mergeIntoSingleVideo,
                                            )
                                        )
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun EpisodeRowCard(
    episode: SeriesEpisode,
    isSubscribed: Boolean,
    isChapterMode: Boolean,
    onClick: () -> Unit,
) {
    val canPlay = isChapterMode || episode.hasPlayableVideo()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CinemaSurface,
        border = BorderStroke(1.dp, CinemaBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = canPlay || !isSubscribed, onClick = onClick)
            .testTag("episode_row_${episode.codeLabel()}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (canPlay) CinovaGold.copy(alpha = 0.16f) else CinemaSurfaceHigh,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (!isSubscribed) Icons.Default.Lock else Icons.Default.PlayArrow,
                        contentDescription = if (canPlay) "Play ${episode.codeLabel()}" else "Unavailable",
                        tint = if (canPlay) CinovaGold else TextTertiary
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = episode.codeLabel(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                        color = CinovaGold
                    )
                    if (isChapterMode && episode.chapterStartMs > 0L) {
                        Text(
                            text = "@ ${CinovaFormatters.formatDurationMs(episode.chapterStartMs)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = CinovaGoldSoft
                        )
                    } else if (episode.duration.isNotBlank()) {
                        Text(episode.duration, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                    }
                }
                Text(
                    text = episode.title.ifBlank { "Episode ${episode.episodeNumber}" },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (episode.description.isNotBlank()) {
                    Text(
                        text = episode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!canPlay) {
                    Text("Video not uploaded yet", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                }
            }
        }
    }
}
