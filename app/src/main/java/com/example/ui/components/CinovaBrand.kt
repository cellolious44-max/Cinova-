package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Movie
import com.example.data.model.Series
import com.example.data.model.PaymentStatus
import com.example.data.model.PlanTier
import com.example.data.model.SubscriptionStatus
import com.example.ui.theme.CinemaBorder
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceHigh
import com.example.ui.theme.CinovaAmber
import com.example.ui.theme.CinovaGold
import com.example.ui.theme.CinovaGoldSoft
import com.example.ui.theme.CinovaYellow
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenContainer
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedContainer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.TierGoldenBg
import com.example.ui.theme.TierGoldenBorderDark
import com.example.ui.theme.TierGoldenBorderLight
import com.example.ui.theme.TierGoldenBorderMid
import com.example.ui.theme.TierNormalAccent
import com.example.ui.theme.TierNormalBg
import com.example.ui.theme.TierNormalBorder
import com.example.ui.theme.TierSilverAccent
import com.example.ui.theme.TierSilverBg
import com.example.ui.theme.TierSilverBorderDark
import com.example.ui.theme.TierSilverBorderLight

val CinovaAccentBrush = Brush.linearGradient(
    colors = listOf(CinovaYellow, CinovaGold, CinovaAmber)
)

/**
 * Centralized official Cinova logo asset.
 * Uses the user-uploaded logo exactly as provided without stretching or redesigning.
 */
@Composable
fun CinovaLogo(
    size: Dp = 44.dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painterResource(id = R.drawable.cinova_logo),
        contentDescription = stringResource(id = R.string.cd_cinova_logo),
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
    )
}

@Composable
fun CinovaHeaderBrand(modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        CinovaLogo(size = 38.dp, cornerRadius = 10.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = "CINOVA",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = CinovaGold
            )
            Text(
                text = "Nepal Cinema",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
        }
    }
}

@Composable
fun CinovaGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String = "gradient_button",
) {
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (enabled) CinovaAccentBrush else Brush.linearGradient(listOf(CinemaSurfaceHigh, CinemaSurfaceHigh))
            )
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (enabled) Color(0xFF140D00) else TextTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
    }
}

@Composable
fun CinovaRemoteOrAssetImage(
    url: String,
    assetId: String,
    imageCache: Map<String, Bitmap>,
    onRequestAsset: (String) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    LaunchedEffect(assetId) {
        if (assetId.isNotBlank() && !imageCache.containsKey(assetId)) {
            onRequestAsset(assetId)
        }
    }
    val cachedBitmap = if (assetId.isNotBlank()) imageCache[assetId] else null
    when {
        cachedBitmap != null -> {
            Image(
                bitmap = cachedBitmap.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier
            )
        }
        url.isNotBlank() -> {
            AsyncImage(
                model = url,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier
            )
        }
        else -> {
            Box(
                modifier = modifier.background(
                    Brush.verticalGradient(listOf(CinemaSurfaceHigh, CinemaSurface))
                ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Movie,
                    contentDescription = null,
                    tint = TextTertiary.copy(alpha = 0.55f),
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}

@Composable
fun TierBadge(tier: PlanTier, modifier: Modifier = Modifier) {
    val (bg, fg, border) = when (tier) {
        PlanTier.NORMAL -> Triple(TierNormalBg, TierNormalAccent, TierNormalBorder)
        PlanTier.SILVER -> Triple(TierSilverBg, TierSilverAccent, TierSilverBorderLight.copy(alpha = 0.6f))
        PlanTier.GOLDEN -> Triple(TierGoldenBg, CinovaGoldSoft, TierGoldenBorderMid)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.WorkspacePremium,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = tier.label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = fg
            )
        }
    }
}

fun tierCardBackground(tier: PlanTier): Brush = when (tier) {
    PlanTier.NORMAL -> Brush.verticalGradient(listOf(Color(0xFF171A22), TierNormalBg))
    PlanTier.SILVER -> Brush.linearGradient(listOf(Color(0xFF232833), TierSilverBg, Color(0xFF181C24)))
    PlanTier.GOLDEN -> Brush.linearGradient(listOf(Color(0xFF2A2007), TierGoldenBg, Color(0xFF1B1206)))
}

fun tierCardBorder(tier: PlanTier): BorderStroke = when (tier) {
    PlanTier.NORMAL -> BorderStroke(1.dp, TierNormalBorder)
    PlanTier.SILVER -> BorderStroke(
        1.5.dp,
        Brush.linearGradient(listOf(TierSilverBorderLight, TierSilverBorderDark, TierSilverBorderLight.copy(alpha = 0.7f)))
    )
    PlanTier.GOLDEN -> BorderStroke(
        1.8.dp,
        Brush.linearGradient(listOf(TierGoldenBorderLight, TierGoldenBorderMid, TierGoldenBorderDark))
    )
}

fun tierAccentColor(tier: PlanTier): Color = when (tier) {
    PlanTier.NORMAL -> TierNormalAccent
    PlanTier.SILVER -> TierSilverAccent
    PlanTier.GOLDEN -> CinovaGold
}

@Composable
fun SubscriptionStatusChip(status: SubscriptionStatus, modifier: Modifier = Modifier) {
    val (bg, fg, label) = when (status) {
        SubscriptionStatus.ACTIVE -> Triple(StatusGreenContainer, StatusGreen, "ACTIVE")
        SubscriptionStatus.EXPIRED -> Triple(StatusRedContainer, StatusRed, "EXPIRED")
        SubscriptionStatus.CANCELED -> Triple(StatusRedContainer, StatusRed, "CANCELED")
        SubscriptionStatus.NONE -> Triple(CinemaSurfaceHigh, TextSecondary, "NO PLAN")
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun PaymentStatusChip(status: PaymentStatus, modifier: Modifier = Modifier) {
    val (bg, fg, label) = when (status) {
        PaymentStatus.PENDING -> Triple(StatusAmberContainer, StatusAmber, "PENDING")
        PaymentStatus.APPROVED -> Triple(StatusGreenContainer, StatusGreen, "APPROVED")
        PaymentStatus.REJECTED -> Triple(StatusRedContainer, StatusRed, "REJECTED")
        PaymentStatus.CANCELED -> Triple(CinemaSurfaceHigh, TextSecondary, "CANCELED")
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun MoviePosterCard(
    movie: Movie,
    isSubscribed: Boolean,
    imageCache: Map<String, Bitmap>,
    onRequestAsset: (String) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("movie_card_${movie.id}"),
        shape = RoundedCornerShape(16.dp),
        color = CinemaSurface,
        border = BorderStroke(1.dp, CinemaBorder.copy(alpha = 0.7f))
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(CinemaSurfaceHigh)
            ) {
                CinovaRemoteOrAssetImage(
                    url = movie.posterUrl,
                    assetId = movie.posterAssetId,
                    imageCache = imageCache,
                    onRequestAsset = onRequestAsset,
                    contentDescription = "${movie.title} poster",
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.55f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.78f)
                            )
                        )
                )
                if (!isSubscribed) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Subscription required",
                            tint = CinovaGold,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(14.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = CinovaGold.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Watch now",
                            tint = Color(0xFF140D00),
                            modifier = Modifier
                                .padding(5.dp)
                                .size(16.dp)
                        )
                    }
                }
                if (movie.rating.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.7f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = CinovaGold,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = movie.rating,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = movie.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${movie.releaseYear} • ${movie.genre}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SeriesPosterCard(
    series: Series,
    isSubscribed: Boolean,
    imageCache: Map<String, Bitmap>,
    onRequestAsset: (String) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("series_card_${series.id}"),
        shape = RoundedCornerShape(16.dp),
        color = CinemaSurface,
        border = BorderStroke(1.dp, CinemaBorder.copy(alpha = 0.7f))
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(CinemaSurfaceHigh)
            ) {
                CinovaRemoteOrAssetImage(
                    url = series.posterUrl,
                    assetId = series.posterAssetId,
                    imageCache = imageCache,
                    onRequestAsset = onRequestAsset,
                    contentDescription = "${series.title} poster",
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.52f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.82f)
                            )
                        )
                )
                if (!isSubscribed) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Subscription required",
                            tint = CinovaGold,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(14.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = CinovaGold.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Watch series",
                            tint = Color(0xFF140D00),
                            modifier = Modifier
                                .padding(5.dp)
                                .size(16.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (series.mergeIntoSingleVideo) CinovaGold else Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    val sCount = series.seasonNumbers().size
                    val badgeLabel = when {
                        series.mergeIntoSingleVideo -> "MERGED"
                        sCount > 0 -> "${sCount}S • ${series.episodes.size}E"
                        else -> "SERIES"
                    }
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (series.mergeIntoSingleVideo) Color(0xFF140D00) else CinovaGoldSoft,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = series.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = series.summaryLabel(),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ShimmerBox(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val offset by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(CinemaSurface, CinemaSurfaceHigh, CinemaSurface),
                start = Offset(offset, 0f),
                end = Offset(offset + 300f, 200f)
            )
        )
    )
}

@Composable
fun CinovaEmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(CinemaSurfaceHigh)
                .border(1.dp, CinovaGold.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CinovaGold.copy(alpha = 0.85f),
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CinovaGold,
                    contentColor = Color(0xFF140D00)
                ),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_state_action")
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
fun CinovaConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CinemaSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) StatusRed else CinovaGold,
                    contentColor = if (isDestructive) Color.White else Color(0xFF140D00)
                ),
                modifier = Modifier.testTag("dialog_confirm_button")
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dialog_cancel_button")
            ) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
