package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Unpublished
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CinovaFormatters
import com.example.data.model.Series
import com.example.data.model.SeriesFormSubmission
import com.example.ui.components.CinovaConfirmDialog
import com.example.ui.components.CinovaEmptyState
import com.example.ui.components.CinovaHeaderBrand
import com.example.ui.components.CinovaRemoteOrAssetImage
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaBorder
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceHigh
import com.example.ui.theme.CinovaGold
import com.example.ui.theme.CinovaGoldSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenContainer
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun AdminSeriesScreen(
    seriesList: List<Series>,
    imageCache: Map<String, Bitmap>,
    isBusy: Boolean,
    uploadProgress: Float?,
    uploadLabel: String?,
    onCancelUpload: () -> Unit,
    onRequestAsset: (String) -> Unit,
    onSaveSeries: (SeriesFormSubmission, onSuccess: () -> Unit) -> Unit,
    onTogglePublished: (Series) -> Unit,
    onDeleteSeries: (Series) -> Unit,
    onShowError: (String) -> Unit,
) {
    var editingSeries by remember { mutableStateOf<Series?>(null) }
    var showSeriesForm by remember { mutableStateOf(false) }
    var seriesToDelete by remember { mutableStateOf<Series?>(null) }

    val totalEpisodes = seriesList.sumOf { it.episodes.size }
    val mergedCount = seriesList.count { it.mergeIntoSingleVideo }

    Scaffold(
        containerColor = CinemaBlack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingSeries = null
                    showSeriesForm = true
                },
                containerColor = CinovaGold,
                contentColor = Color(0xFF140D00),
                modifier = Modifier.testTag("admin_add_series_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add series")
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CinovaHeaderBrand()
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = CinovaGold.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "SERIES",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = CinovaGold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item { SeriesStatChip("Series", "${seriesList.size}", CinovaGold) }
                    item { SeriesStatChip("Episodes", "$totalEpisodes", TextPrimary) }
                    item { SeriesStatChip("Merged", "$mergedCount", StatusGreen) }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Series Catalog", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    TextButton(
                        onClick = {
                            editingSeries = null
                            showSeriesForm = true
                        },
                        modifier = Modifier.height(48.dp).testTag("admin_add_series_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Series", color = CinovaGold, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (seriesList.isEmpty()) {
                item {
                    CinovaEmptyState(
                        icon = Icons.Outlined.VideoLibrary,
                        title = "No Series Added",
                        subtitle = "Add a series with multiple seasons and episodes, or merge all seasons and episodes into one continuous video.",
                        actionLabel = "Add First Series",
                        onAction = {
                            editingSeries = null
                            showSeriesForm = true
                        }
                    )
                }
            } else {
                items(seriesList, key = { it.id }) { series ->
                    AdminSeriesRowCard(
                        series = series,
                        imageCache = imageCache,
                        onRequestAsset = onRequestAsset,
                        onEdit = {
                            editingSeries = series
                            showSeriesForm = true
                        },
                        onTogglePublished = { onTogglePublished(series) },
                        onDelete = { seriesToDelete = series }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showSeriesForm) {
        AdminSeriesFormDialog(
            initial = editingSeries,
            isBusy = isBusy,
            uploadProgress = uploadProgress,
            uploadLabel = uploadLabel,
            onCancelUpload = onCancelUpload,
            onSave = { submission ->
                onSaveSeries(submission) { showSeriesForm = false }
            },
            onError = onShowError,
            onDismiss = {
                if (!isBusy) showSeriesForm = false
            }
        )
    }

    if (seriesToDelete != null) {
        CinovaConfirmDialog(
            title = "Delete Series?",
            message = "Delete \"${seriesToDelete!!.title}\" and all ${seriesToDelete!!.episodes.size} episode(s)? Uploaded video files will also be removed.",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                val target = seriesToDelete!!
                seriesToDelete = null
                onDeleteSeries(target)
            },
            onDismiss = { seriesToDelete = null }
        )
    }
}

@Composable
private fun SeriesStatChip(label: String, value: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CinemaSurface,
        border = BorderStroke(1.dp, CinemaBorder),
        modifier = Modifier.width(120.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1)
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = color
            )
        }
    }
}

@Composable
private fun AdminSeriesRowCard(
    series: Series,
    imageCache: Map<String, Bitmap>,
    onRequestAsset: (String) -> Unit,
    onEdit: () -> Unit,
    onTogglePublished: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CinemaSurface,
        border = BorderStroke(1.dp, CinemaBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CinovaRemoteOrAssetImage(
                url = series.posterUrl,
                assetId = series.posterAssetId,
                imageCache = imageCache,
                onRequestAsset = onRequestAsset,
                contentDescription = "${series.title} poster",
                modifier = Modifier
                    .width(68.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(10.dp))
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = series.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${series.releaseYear} • ${series.genre} • ${series.summaryLabel()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (series.published) StatusGreenContainer else CinemaSurfaceHigh
                    ) {
                        Text(
                            text = if (series.published) "PUBLISHED" else "DRAFT",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (series.published) StatusGreen else TextTertiary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (series.mergeIntoSingleVideo) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = CinovaGold.copy(alpha = 0.2f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.MergeType, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("MERGED", style = MaterialTheme.typography.labelSmall, color = CinovaGold)
                            }
                        }
                    }
                    if (series.featured) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = CinovaGold.copy(alpha = 0.14f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.Star, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(11.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("TOP", style = MaterialTheme.typography.labelSmall, color = CinovaGoldSoft)
                            }
                        }
                    }
                }
                if (series.mergedVideoFileName.isNotBlank()) {
                    val sz = CinovaFormatters.formatBytes(series.mergedVideoSizeBytes)
                    Text(
                        text = if (sz.isNotBlank()) "Merged file: ${series.mergedVideoFileName} ($sz)" else "Merged file: ${series.mergedVideoFileName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CinovaGoldSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_series_${series.id}")) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit series", tint = CinovaGold, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onTogglePublished, modifier = Modifier.testTag("toggle_publish_series_${series.id}")) {
                        Icon(
                            imageVector = if (series.published) Icons.Default.Unpublished else Icons.Default.Publish,
                            contentDescription = if (series.published) "Unpublish series" else "Publish series",
                            tint = if (series.published) StatusAmber else StatusGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_series_${series.id}")) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete series", tint = StatusRed, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}
