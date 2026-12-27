package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.media.ImageAssetHelper
import com.example.data.media.MergeClipInput
import com.example.data.media.SelectedVideoInfo
import com.example.data.media.VideoFileHelper
import com.example.data.media.VideoMergeHelper
import com.example.data.model.CinovaFormatters
import com.example.data.model.Series
import com.example.data.model.SeriesEpisodeDraft
import com.example.data.model.SeriesFormSubmission
import com.example.ui.theme.CinemaBorder
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceHigh
import com.example.ui.theme.CinovaGold
import com.example.ui.theme.CinovaGoldSoft
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun AdminSeriesFormDialog(
    initial: Series?,
    isBusy: Boolean,
    uploadProgress: Float?,
    uploadLabel: String?,
    onCancelUpload: () -> Unit,
    onSave: (SeriesFormSubmission) -> Unit,
    onError: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var yearStr by remember { mutableStateOf((initial?.releaseYear ?: 2025L).toString()) }
    var genre by remember { mutableStateOf(initial?.genre.orEmpty()) }
    var rating by remember { mutableStateOf(initial?.rating.orEmpty()) }
    var posterUrl by remember { mutableStateOf(initial?.posterUrl.orEmpty()) }
    var backdropUrl by remember { mutableStateOf(initial?.backdropUrl.orEmpty()) }
    var mergeIntoSingleVideo by remember { mutableStateOf(initial?.mergeIntoSingleVideo ?: false) }
    var mergedVideoUrl by remember { mutableStateOf(initial?.mergedVideoUrl.orEmpty()) }
    var published by remember { mutableStateOf(initial?.published ?: true) }
    var featured by remember { mutableStateOf(initial?.featured ?: false) }

    var newPosterB64 by remember { mutableStateOf<String?>(null) }
    var posterPreview by remember { mutableStateOf<Bitmap?>(null) }
    var newBackdropB64 by remember { mutableStateOf<String?>(null) }
    var backdropPreview by remember { mutableStateOf<Bitmap?>(null) }
    var selectedMergedVideo by remember { mutableStateOf<SelectedVideoInfo?>(null) }

    var episodes by remember {
        mutableStateOf(
            initial?.sortedEpisodes()?.map { ep ->
                SeriesEpisodeDraft(
                    id = ep.id,
                    seasonNumber = ep.seasonNumber,
                    episodeNumber = ep.episodeNumber,
                    title = ep.title,
                    description = ep.description,
                    duration = ep.duration,
                    videoUrl = ep.videoUrl,
                    videoStoragePath = ep.videoStoragePath,
                    videoFileName = ep.videoFileName,
                    videoSizeBytes = ep.videoSizeBytes,
                    chapterStartMs = ep.chapterStartMs,
                )
            } ?: listOf(
                SeriesEpisodeDraft(
                    id = "ep_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                    seasonNumber = 1L,
                    episodeNumber = 1L,
                    title = "Episode 1",
                )
            )
        )
    }

    var pendingEpisodePickId by remember { mutableStateOf<String?>(null) }
    var isMergingLocally by remember { mutableStateOf(false) }
    var localMergeStatus by remember { mutableStateOf<String?>(null) }
    var localMergeProgress by remember { mutableStateOf<Float?>(null) }
    val locked = isBusy || isMergingLocally

    val posterPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                ImageAssetHelper.encodeUriToJpeg(context, uri, maxDimensionPx = 720).onSuccess {
                    newPosterB64 = it.base64Data
                    posterPreview = it.previewBitmap
                }.onFailure { onError(it.message ?: "Poster encoding failed") }
            }
        }
    }

    val backdropPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                ImageAssetHelper.encodeUriToJpeg(context, uri, maxDimensionPx = 1080).onSuccess {
                    newBackdropB64 = it.base64Data
                    backdropPreview = it.previewBitmap
                }.onFailure { onError(it.message ?: "Backdrop encoding failed") }
            }
        }
    }

    val mergedVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            selectedMergedVideo = VideoFileHelper.readVideoInfo(context, uri)
            mergeIntoSingleVideo = true
        }
    }

    val episodeVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        val targetId = pendingEpisodePickId
        pendingEpisodePickId = null
        if (uri != null && targetId != null) {
            val info = VideoFileHelper.readVideoInfo(context, uri)
            episodes = episodes.map { if (it.id == targetId) it.copy(selectedVideo = info) else it }
        }
    }

    val selectedClipsCount = episodes.count { it.selectedVideo != null }

    AlertDialog(
        onDismissRequest = { if (!locked) onDismiss() },
        containerColor = CinemaSurface,
        title = { Text(if (initial == null) "Add New Series" else "Edit Series", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("Series Title") }, enabled = !locked, singleLine = true,
                    colors = cinovaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("series_title_input")
                )
                OutlinedTextField(
                    value = description, onValueChange = { description = it },
                    label = { Text("Synopsis / Description") }, enabled = !locked, minLines = 2, maxLines = 4,
                    colors = cinovaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("series_desc_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = yearStr, onValueChange = { yearStr = it.filter(Char::isDigit).take(4) },
                        label = { Text("Year") }, enabled = !locked,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
                        colors = cinovaTextFieldColors(), modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = rating, onValueChange = { rating = it.take(10) },
                        label = { Text("Rating (opt)") }, enabled = !locked, singleLine = true,
                        colors = cinovaTextFieldColors(), modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = genre, onValueChange = { genre = it },
                    label = { Text("Genre (e.g. Drama, Thriller)") }, enabled = !locked, singleLine = true,
                    colors = cinovaTextFieldColors(), modifier = Modifier.fillMaxWidth()
                )

                // Artwork pickers
                OutlinedButton(
                    onClick = { posterPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !locked,
                    border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, tint = CinovaGold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (posterPreview != null) "Poster Selected" else "Upload Poster Image", color = CinovaGold)
                }
                if (posterPreview != null) {
                    Image(
                        bitmap = posterPreview!!.asImageBitmap(),
                        contentDescription = "Poster preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.height(92.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)).border(1.dp, CinovaGold, RoundedCornerShape(8.dp))
                    )
                }
                OutlinedTextField(value = posterUrl, onValueChange = { posterUrl = it }, label = { Text("Or Poster HTTPS URL (opt)") }, enabled = !locked, singleLine = true, colors = cinovaTextFieldColors(), modifier = Modifier.fillMaxWidth())

                OutlinedButton(
                    onClick = { backdropPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !locked,
                    border = BorderStroke(1.dp, CinemaBorder),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, tint = TextSecondary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (backdropPreview != null) "Backdrop Selected" else "Upload Backdrop (opt)", color = TextSecondary)
                }
                OutlinedTextField(value = backdropUrl, onValueChange = { backdropUrl = it }, label = { Text("Or Backdrop HTTPS URL (opt)") }, enabled = !locked, singleLine = true, colors = cinovaTextFieldColors(), modifier = Modifier.fillMaxWidth())

                // MERGE ALL SEASONS & EPISODES INTO ONE VIDEO
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CinemaSurfaceHigh,
                    border = BorderStroke(1.dp, CinovaGold.copy(alpha = if (mergeIntoSingleVideo) 0.75f else 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.MergeType, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Merge all seasons & episodes",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CinovaGold
                                    )
                                    Text(
                                        text = "Play the entire series inside one continuous video",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Switch(
                                checked = mergeIntoSingleVideo,
                                onCheckedChange = { mergeIntoSingleVideo = it },
                                enabled = !locked,
                                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF140D00), checkedTrackColor = CinovaGold),
                                modifier = Modifier.testTag("series_merge_toggle")
                            )
                        }

                        if (mergeIntoSingleVideo) {
                            Button(
                                onClick = {
                                    mergedVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                },
                                enabled = !locked,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CinovaGold.copy(alpha = 0.16f),
                                    contentColor = CinovaGold,
                                ),
                                border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pick_merged_series_video_button")
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    when {
                                        selectedMergedVideo != null -> "Replace Merged Series Video"
                                        !initial?.mergedVideoFileName.isNullOrBlank() -> "Replace Uploaded Merged Video"
                                        else -> "Upload One Full Merged Video"
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (selectedClipsCount >= 2) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            isMergingLocally = true
                                            localMergeProgress = 0f
                                            localMergeStatus = "Preparing clips to merge…"
                                            val clips = episodes
                                                .sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
                                                .mapNotNull { ep ->
                                                    ep.selectedVideo?.let { vid ->
                                                        MergeClipInput(episodeId = ep.id, label = ep.codeLabel(), uri = vid.uri)
                                                    }
                                                }
                                            val res = VideoMergeHelper.mergeClipsLosslessly(
                                                context = context,
                                                seriesTitle = title.ifBlank { "Cinova Series" },
                                                clips = clips,
                                                onProgress = { msg, frac ->
                                                    localMergeStatus = msg
                                                    localMergeProgress = frac
                                                }
                                            )
                                            isMergingLocally = false
                                            localMergeProgress = null
                                            res.onSuccess { out ->
                                                selectedMergedVideo = out.videoInfo
                                                episodes = episodes.map { ep ->
                                                    val offset = out.chapterStartMsByEpisodeId[ep.id]
                                                    if (offset != null) ep.copy(chapterStartMs = offset, selectedVideo = null) else ep
                                                }
                                                localMergeStatus = "Merged ${clips.size} clips into ${out.videoInfo.fileName} (${CinovaFormatters.formatBytes(out.videoInfo.sizeBytes)})! Chapter timestamps set automatically."
                                            }.onFailure { err ->
                                                localMergeStatus = null
                                                onError(err.message ?: "Could not merge clips on device.")
                                            }
                                        }
                                    },
                                    enabled = !locked,
                                    border = BorderStroke(1.dp, StatusGreen.copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("merge_selected_clips_button")
                                ) {
                                    Icon(Icons.Default.MergeType, contentDescription = null, tint = StatusGreen)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Merge $selectedClipsCount Clips Into 1 MP4", color = StatusGreen, fontWeight = FontWeight.SemiBold)
                                }
                            }

                            if (selectedMergedVideo != null) {
                                val info = selectedMergedVideo!!
                                val sz = CinovaFormatters.formatBytes(info.sizeBytes)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(info.fileName, style = MaterialTheme.typography.bodySmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(if (sz.isNotBlank()) "Merged video ready • $sz" else "Merged video ready", style = MaterialTheme.typography.labelSmall, color = StatusGreen)
                                    }
                                    IconButton(onClick = { selectedMergedVideo = null }, enabled = !locked) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove merged video", tint = TextSecondary)
                                    }
                                }
                            } else if (!initial?.mergedVideoFileName.isNullOrBlank()) {
                                val sz = CinovaFormatters.formatBytes(initial!!.mergedVideoSizeBytes)
                                Text(
                                    text = if (sz.isNotBlank()) "Current merged file: ${initial.mergedVideoFileName} ($sz)" else "Current merged file: ${initial.mergedVideoFileName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (!localMergeStatus.isNullOrBlank()) {
                                Text(localMergeStatus!!, style = MaterialTheme.typography.labelSmall, color = CinovaGoldSoft)
                            }
                            if (isMergingLocally && localMergeProgress != null) {
                                LinearProgressIndicator(
                                    progress = { localMergeProgress!! },
                                    color = StatusGreen,
                                    trackColor = CinemaBorder,
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                                )
                            }

                            OutlinedTextField(
                                value = mergedVideoUrl, onValueChange = { mergedVideoUrl = it },
                                label = { Text("Or Merged Video HTTPS URL (opt)") }, enabled = !locked, singleLine = true,
                                colors = cinovaTextFieldColors(), modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Tip: If you upload separate episodes below instead, Cinova still merges all seasons & episodes into one continuous gapless video stream when this toggle is ON.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                // Seasons & Episodes Builder
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Seasons & Episodes (${episodes.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                val nextSeason = (episodes.maxOfOrNull { it.seasonNumber } ?: 0L) + 1L
                                episodes = episodes + SeriesEpisodeDraft(
                                    id = "ep_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                                    seasonNumber = nextSeason,
                                    episodeNumber = 1L,
                                    title = "Episode 1",
                                )
                            },
                            enabled = !locked,
                            modifier = Modifier.height(48.dp).testTag("add_season_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(16.dp))
                            Text("Season", color = CinovaGold)
                        }
                        TextButton(
                            onClick = {
                                val targetSeason = episodes.maxOfOrNull { it.seasonNumber } ?: 1L
                                val nextEp = (episodes.filter { it.seasonNumber == targetSeason }.maxOfOrNull { it.episodeNumber } ?: 0L) + 1L
                                episodes = episodes + SeriesEpisodeDraft(
                                    id = "ep_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                                    seasonNumber = targetSeason,
                                    episodeNumber = nextEp,
                                    title = "Episode $nextEp",
                                )
                            },
                            enabled = !locked,
                            modifier = Modifier.height(48.dp).testTag("add_episode_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(16.dp))
                            Text("Episode", color = CinovaGold)
                        }
                    }
                }

                episodes.forEach { ep ->
                    EpisodeDraftCard(
                        draft = ep,
                        enabled = !locked,
                        showChapterField = mergeIntoSingleVideo,
                        onUpdate = { updated ->
                            episodes = episodes.map { if (it.id == ep.id) updated else it }
                        },
                        onPickVideo = {
                            pendingEpisodePickId = ep.id
                            episodeVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        onDelete = {
                            episodes = episodes.filterNot { it.id == ep.id }
                        }
                    )
                }

                if (isBusy && (uploadLabel != null || uploadProgress != null)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (uploadProgress != null) {
                            LinearProgressIndicator(
                                progress = { uploadProgress },
                                color = CinovaGold,
                                trackColor = CinemaBorder,
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                            )
                        } else {
                            LinearProgressIndicator(
                                color = CinovaGold,
                                trackColor = CinemaBorder,
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                            )
                        }
                        if (!uploadLabel.isNullOrBlank()) {
                            Text(uploadLabel, style = MaterialTheme.typography.labelSmall, color = CinovaGoldSoft)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Published", color = TextPrimary)
                    Switch(
                        checked = published, onCheckedChange = { published = it }, enabled = !locked,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF140D00), checkedTrackColor = CinovaGold)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Featured Series Banner", color = TextPrimary)
                    Switch(
                        checked = featured, onCheckedChange = { featured = it }, enabled = !locked,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF140D00), checkedTrackColor = CinovaGold)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val year = yearStr.toLongOrNull() ?: 2025L
                    onSave(
                        SeriesFormSubmission(
                            existingId = initial?.id,
                            title = title,
                            description = description,
                            releaseYear = year,
                            genre = genre,
                            rating = rating,
                            posterUrl = posterUrl,
                            existingPosterAssetId = initial?.posterAssetId.orEmpty(),
                            newPosterBase64 = newPosterB64,
                            backdropUrl = backdropUrl,
                            existingBackdropAssetId = initial?.backdropAssetId.orEmpty(),
                            newBackdropBase64 = newBackdropB64,
                            mergeIntoSingleVideo = mergeIntoSingleVideo,
                            mergedVideoUrl = mergedVideoUrl,
                            existingMergedStoragePath = initial?.mergedVideoStoragePath.orEmpty(),
                            existingMergedFileName = initial?.mergedVideoFileName.orEmpty(),
                            existingMergedSizeBytes = initial?.mergedVideoSizeBytes ?: 0L,
                            selectedMergedVideo = selectedMergedVideo,
                            episodes = episodes,
                            published = published,
                            featured = featured,
                        )
                    )
                },
                enabled = !locked,
                colors = ButtonDefaults.buttonColors(containerColor = CinovaGold, contentColor = Color(0xFF140D00)),
                modifier = Modifier.testTag("save_series_button")
            ) {
                Text(
                    when {
                        isMergingLocally -> "Merging..."
                        isBusy && uploadProgress != null -> "Uploading ${(uploadProgress * 100).toInt()}%"
                        isBusy -> "Saving..."
                        selectedMergedVideo != null || selectedClipsCount > 0 -> "Upload & Save"
                        else -> "Save Series"
                    }
                )
            }
        },
        dismissButton = {
            if (isBusy && uploadProgress != null) {
                TextButton(onClick = onCancelUpload, modifier = Modifier.testTag("cancel_series_upload_button")) {
                    Text("Cancel Upload", color = StatusRed)
                }
            } else {
                TextButton(onClick = onDismiss, enabled = !locked) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        }
    )
}

@Composable
private fun EpisodeDraftCard(
    draft: SeriesEpisodeDraft,
    enabled: Boolean,
    showChapterField: Boolean,
    onUpdate: (SeriesEpisodeDraft) -> Unit,
    onPickVideo: () -> Unit,
    onDelete: () -> Unit,
) {
    var chapterText by remember(draft.id, draft.chapterStartMs) {
        mutableStateOf(
            if (draft.chapterStartMs > 0L) CinovaFormatters.formatDurationMs(draft.chapterStartMs) else ""
        )
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CinemaSurfaceHigh,
        border = BorderStroke(1.dp, CinemaBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = draft.codeLabel(),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = CinovaGold
                )
                IconButton(onClick = onDelete, enabled = enabled) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove ${draft.codeLabel()}", tint = StatusRed, modifier = Modifier.size(18.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = draft.seasonNumber.toString(),
                    onValueChange = { v -> onUpdate(draft.copy(seasonNumber = v.filter(Char::isDigit).take(2).toLongOrNull()?.coerceAtLeast(1L) ?: 1L)) },
                    label = { Text("Season") }, enabled = enabled,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
                    colors = cinovaTextFieldColors(), modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = draft.episodeNumber.toString(),
                    onValueChange = { v -> onUpdate(draft.copy(episodeNumber = v.filter(Char::isDigit).take(3).toLongOrNull()?.coerceAtLeast(1L) ?: 1L)) },
                    label = { Text("Episode") }, enabled = enabled,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
                    colors = cinovaTextFieldColors(), modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = draft.duration,
                    onValueChange = { onUpdate(draft.copy(duration = it)) },
                    label = { Text("Dur.") }, enabled = enabled, singleLine = true,
                    colors = cinovaTextFieldColors(), modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = draft.title,
                onValueChange = { onUpdate(draft.copy(title = it)) },
                label = { Text("Episode Title") }, enabled = enabled, singleLine = true,
                colors = cinovaTextFieldColors(), modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(
                onClick = onPickVideo,
                enabled = enabled,
                border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Default.UploadFile, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        draft.selectedVideo != null -> "Selected: ${draft.selectedVideo.fileName}"
                        draft.videoFileName.isNotBlank() -> "File: ${draft.videoFileName}"
                        else -> "Upload ${draft.codeLabel()} Video"
                    },
                    color = CinovaGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showChapterField) {
                OutlinedTextField(
                    value = chapterText,
                    onValueChange = { txt ->
                        chapterText = txt
                        onUpdate(draft.copy(chapterStartMs = CinovaFormatters.parseTimestampToMs(txt)))
                    },
                    label = { Text("Merged video start (e.g. 42:15 or 1:25:00)") },
                    enabled = enabled,
                    singleLine = true,
                    colors = cinovaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            OutlinedTextField(
                value = draft.videoUrl,
                onValueChange = { onUpdate(draft.copy(videoUrl = it)) },
                label = { Text("Or Episode URL (opt)") },
                enabled = enabled,
                singleLine = true,
                colors = cinovaTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
