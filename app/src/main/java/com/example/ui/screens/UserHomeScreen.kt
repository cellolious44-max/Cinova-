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
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LocalMovies
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.model.Movie
import com.example.ui.components.CinovaEmptyState
import com.example.ui.components.CinovaGradientButton
import com.example.ui.components.CinovaHeaderBrand
import com.example.ui.components.CinovaRemoteOrAssetImage
import com.example.ui.components.MoviePosterCard
import com.example.ui.components.ShimmerBox
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaBorder
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceHigh
import com.example.ui.theme.CinovaGold
import com.example.ui.theme.CinovaGoldSoft
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun UserHomeScreen(
    movies: List<Movie>,
    isLoading: Boolean,
    isSubscribed: Boolean,
    imageCache: Map<String, Bitmap>,
    onRequestAsset: (String) -> Unit,
    onSelectMovie: (Movie) -> Unit,
    onViewPlans: () -> Unit,
) {
    val featured = movies.firstOrNull { it.featured } ?: movies.firstOrNull()
    val genres = movies.map { it.genre }.filter { it.isNotBlank() }.distinct()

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
                            .testTag("home_subscribe_pill")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WorkspacePremium,
                                contentDescription = null,
                                tint = CinovaGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Plans",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = CinovaGold
                            )
                        }
                    }
                }
            }
        }

        if (isLoading) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(22.dp))
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        repeat(3) {
                            ShimmerBox(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        }
                    }
                }
            }
        } else if (movies.isEmpty()) {
            item {
                CinovaEmptyState(
                    icon = Icons.Outlined.LocalMovies,
                    title = "No Movies Published Yet",
                    subtitle = "New Nepali and international titles added by the Cinova admin will appear here right away.",
                    actionLabel = "View Subscription Plans",
                    onAction = onViewPlans
                )
            }
        } else {
            if (featured != null) {
                item {
                    FeaturedHeroBanner(
                        movie = featured,
                        isSubscribed = isSubscribed,
                        imageCache = imageCache,
                        onRequestAsset = onRequestAsset,
                        onClick = { onSelectMovie(featured) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Latest Releases",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(movies, key = { it.id }) { movie ->
                            MoviePosterCard(
                                movie = movie,
                                isSubscribed = isSubscribed,
                                imageCache = imageCache,
                                onRequestAsset = onRequestAsset,
                                onClick = { onSelectMovie(movie) },
                                modifier = Modifier.width(148.dp)
                            )
                        }
                    }
                }
            }

            if (genres.size > 1) {
                genres.forEach { genre ->
                    val genreMovies = movies.filter { it.genre.equals(genre, ignoreCase = true) }
                    if (genreMovies.isNotEmpty()) {
                        item(key = "genre_$genre") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = genre,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(genreMovies, key = { "${genre}_${it.id}" }) { movie ->
                                        MoviePosterCard(
                                            movie = movie,
                                            isSubscribed = isSubscribed,
                                            imageCache = imageCache,
                                            onRequestAsset = onRequestAsset,
                                            onClick = { onSelectMovie(movie) },
                                            modifier = Modifier.width(144.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Full Catalog Grid rows
            item {
                Text(
                    text = "All Movies (${movies.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            val chunked = movies.chunked(2)
            items(chunked.size) { rowIndex ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    chunked[rowIndex].forEach { movie ->
                        MoviePosterCard(
                            movie = movie,
                            isSubscribed = isSubscribed,
                            imageCache = imageCache,
                            onRequestAsset = onRequestAsset,
                            onClick = { onSelectMovie(movie) },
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
private fun FeaturedHeroBanner(
    movie: Movie,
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
            .height(350.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("featured_hero_banner")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            CinovaRemoteOrAssetImage(
                url = movie.backdropUrl.ifBlank { movie.posterUrl },
                assetId = movie.backdropAssetId.ifBlank { movie.posterAssetId },
                imageCache = imageCache,
                onRequestAsset = onRequestAsset,
                contentDescription = "${movie.title} featured artwork",
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.15f),
                            0.45f to Color.Black.copy(alpha = 0.4f),
                            1f to Color(0xF5070709)
                        )
                    )
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = CinovaGold,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
            ) {
                Text(
                    text = "FEATURED",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color(0xFF140D00),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = movie.title,
                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("${movie.releaseYear}", style = MaterialTheme.typography.bodySmall, color = CinovaGoldSoft)
                    Text("•", color = TextTertiary)
                    Text(movie.genre, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("•", color = TextTertiary)
                    Text(movie.duration, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    if (movie.rating.isNotBlank()) {
                        Text("•", color = TextTertiary)
                        Icon(Icons.Default.Star, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(14.dp))
                        Text(movie.rating, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    }
                }
                Text(
                    text = movie.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CinovaGold,
                            contentColor = Color(0xFF140D00)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp).testTag("hero_watch_button")
                    ) {
                        Icon(
                            imageVector = if (isSubscribed) Icons.Default.PlayArrow else Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSubscribed) "Watch Now" else "View Details",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MovieDetailsScreen(
    movie: Movie,
    isSubscribed: Boolean,
    imageCache: Map<String, Bitmap>,
    onRequestAsset: (String) -> Unit,
    onWatchNow: () -> Unit,
    onViewSubscriptionPlans: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
            ) {
                CinovaRemoteOrAssetImage(
                    url = movie.backdropUrl.ifBlank { movie.posterUrl },
                    assetId = movie.backdropAssetId.ifBlank { movie.posterAssetId },
                    imageCache = imageCache,
                    onRequestAsset = onRequestAsset,
                    contentDescription = "${movie.title} backdrop",
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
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
                    modifier = Modifier
                        .padding(16.dp)
                        .align(Alignment.TopStart)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("details_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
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
                        url = movie.posterUrl,
                        assetId = movie.posterAssetId,
                        imageCache = imageCache,
                        onRequestAsset = onRequestAsset,
                        contentDescription = "${movie.title} poster",
                        modifier = Modifier
                            .width(110.dp)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = movie.title,
                            style = MaterialTheme.typography.headlineLarge,
                            color = TextPrimary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(16.dp))
                            Text("${movie.releaseYear}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.Outlined.AccessTime, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(16.dp))
                            Text(movie.duration, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = CinemaSurfaceHigh,
                                border = BorderStroke(1.dp, CinemaBorder)
                            ) {
                                Text(
                                    text = movie.genre,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CinovaGoldSoft,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (movie.rating.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(movie.rating, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                }
                            }
                        }
                    }
                }

                if (isSubscribed) {
                    CinovaGradientButton(
                        text = "Watch Now",
                        onClick = onWatchNow,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "details_watch_now_button"
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = StatusAmberContainer,
                        border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.msg_subscription_required),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = CinovaGoldSoft
                                )
                            }
                            CinovaGradientButton(
                                text = stringResource(R.string.cta_view_plans),
                                onClick = onViewSubscriptionPlans,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "details_view_plans_button"
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Synopsis", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text(
                        text = movie.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}
