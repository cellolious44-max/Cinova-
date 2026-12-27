package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Unpublished
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.example.data.media.SelectedVideoInfo
import com.example.data.media.VideoFileHelper
import com.example.data.model.CinovaAccount
import com.example.data.model.CinovaFormatters
import com.example.data.model.Movie
import com.example.data.model.PaymentRequest
import com.example.data.model.PaymentStatus
import com.example.data.model.SubscriptionStatus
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
import kotlinx.coroutines.launch

@Composable
fun AdminHomeScreen(
    movies: List<Movie>,
    seriesCount: Int = 0,
    members: List<CinovaAccount>,
    paymentRequests: List<PaymentRequest>,
    nowTickMillis: Long,
    imageCache: Map<String, Bitmap>,
    isBusy: Boolean,
    movieUploadProgress: Float?,
    movieUploadLabel: String?,
    onCancelVideoUpload: () -> Unit,
    onRequestAsset: (String) -> Unit,
    onSaveMovie: (
        existingId: String?,
        title: String,
        description: String,
        releaseYear: Long,
        genre: String,
        duration: String,
        rating: String,
        posterUrl: String,
        existingPosterAssetId: String,
        newPosterBase64: String?,
        backdropUrl: String,
        existingBackdropAssetId: String,
        newBackdropBase64: String?,
        videoUrl: String,
        existingVideoStoragePath: String,
        existingVideoFileName: String,
        existingVideoSizeBytes: Long,
        selectedVideo: SelectedVideoInfo?,
        published: Boolean,
        featured: Boolean,
        onSuccess: () -> Unit,
    ) -> Unit,
    onTogglePublished: (Movie) -> Unit,
    onDeleteMovie: (Movie) -> Unit,
    onShowError: (String) -> Unit,
) {
    var editingMovie by remember { mutableStateOf<Movie?>(null) }
    var showMovieForm by remember { mutableStateOf(false) }
    var movieToDelete by remember { mutableStateOf<Movie?>(null) }

    val activeSubscribers = members.count { it.effectiveSubscriptionStatus(nowTickMillis) == SubscriptionStatus.ACTIVE }
    val expiredSubscribers = members.count { it.effectiveSubscriptionStatus(nowTickMillis) == SubscriptionStatus.EXPIRED }
    val pendingRequests = paymentRequests.count { it.statusEnum() == PaymentStatus.PENDING }

    Scaffold(
        containerColor = CinemaBlack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingMovie = null
                    showMovieForm = true
                },
                containerColor = CinovaGold,
                contentColor = Color(0xFF140D00),
                modifier = Modifier.testTag("admin_add_movie_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add movie")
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
                            text = "ADMIN",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = CinovaGold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // KPI Summary Cards
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item { AdminStatCard("Movies", "${movies.size}", CinovaGold) }
                    item { AdminStatCard("Series", "$seriesCount", CinovaGoldSoft) }
                    item { AdminStatCard("Members", "${members.size}", TextPrimary) }
                    item { AdminStatCard("Active Subs", "$activeSubscribers", StatusGreen) }
                    item { AdminStatCard("Expired Subs", "$expiredSubscribers", StatusRed) }
                    item { AdminStatCard("Pending Req", "$pendingRequests", StatusAmber) }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Movie Catalog", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    TextButton(
                        onClick = {
                            editingMovie = null
                            showMovieForm = true
                        },
                        modifier = Modifier.height(48.dp).testTag("admin_add_movie_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Movie", color = CinovaGold, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (movies.isEmpty()) {
                item {
                    CinovaEmptyState(
                        icon = Icons.Outlined.Movie,
                        title = "No Movies Added",
                        subtitle = "Upload your first full movie video, poster, and artwork to populate Cinova.",
                        actionLabel = "Add First Movie",
                        onAction = {
                            editingMovie = null
                            showMovieForm = true
                        }
                    )
                }
            } else {
                items(movies, key = { it.id }) { movie ->
                    AdminMovieRowCard(
                        movie = movie,
                        imageCache = imageCache,
                        onRequestAsset = onRequestAsset,
                        onEdit = {
                            editingMovie = movie
                            showMovieForm = true
                        },
                        onTogglePublished = { onTogglePublished(movie) },
                        onDelete = { movieToDelete = movie }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showMovieForm) {
        AdminMovieFormDialog(
            initial = editingMovie,
            isBusy = isBusy,
            uploadProgress = movieUploadProgress,
            uploadLabel = movieUploadLabel,
            onCancelUpload = onCancelVideoUpload,
            onSave = { title, desc, year, genre, dur, rating, pUrl, pAsset, newPB64, bUrl, bAsset, newBB64, vUrl, vPath, vName, vSize, selectedVideo, pub, feat ->
                onSaveMovie(
                    editingMovie?.id, title, desc, year, genre, dur, rating,
                    pUrl, pAsset, newPB64, bUrl, bAsset, newBB64,
                    vUrl, vPath, vName, vSize, selectedVideo, pub, feat
                ) {
                    showMovieForm = false
                }
            },
            onError = onShowError,
            onDismiss = {
                if (!isBusy) showMovieForm = false
            }
        )
    }

    if (movieToDelete != null) {
        CinovaConfirmDialog(
            title = "Delete Movie?",
            message = "Are you sure you want to permanently delete \"${movieToDelete!!.title}\"?",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                val target = movieToDelete!!
                movieToDelete = null
                onDeleteMovie(target)
            },
            onDismiss = { movieToDelete = null }
        )
    }
}

@Composable
private fun AdminStatCard(label: String, value: String, valueColor: Color) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CinemaSurface,
        border = BorderStroke(1.dp, CinemaBorder),
        modifier = Modifier.width(126.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1)
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = valueColor
            )
        }
    }
}

@Composable
private fun AdminMovieRowCard(
    movie: Movie,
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
                url = movie.posterUrl,
                assetId = movie.posterAssetId,
                imageCache = imageCache,
                onRequestAsset = onRequestAsset,
                contentDescription = "${movie.title} poster",
                modifier = Modifier
                    .width(68.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(10.dp))
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = movie.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${movie.releaseYear} • ${movie.genre} • ${movie.duration}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (movie.published) StatusGreenContainer else CinemaSurfaceHigh
                    ) {
                        Text(
                            text = if (movie.published) "PUBLISHED" else "DRAFT",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (movie.published) StatusGreen else TextTertiary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (movie.featured) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = CinovaGold.copy(alpha = 0.18f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.Star, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(11.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("FEATURED", style = MaterialTheme.typography.labelSmall, color = CinovaGoldSoft)
                            }
                        }
                    }
                }
                if (movie.videoFileName.isNotBlank()) {
                    val sizeText = CinovaFormatters.formatBytes(movie.videoSizeBytes)
                    Text(
                        text = if (sizeText.isNotBlank()) "File: ${movie.videoFileName} ($sizeText)" else "File: ${movie.videoFileName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CinovaGoldSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_movie_${movie.id}")) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit movie", tint = CinovaGold, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onTogglePublished, modifier = Modifier.testTag("toggle_publish_${movie.id}")) {
                        Icon(
                            imageVector = if (movie.published) Icons.Default.Unpublished else Icons.Default.Publish,
                            contentDescription = if (movie.published) "Unpublish movie" else "Publish movie",
                            tint = if (movie.published) StatusAmber else StatusGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_movie_${movie.id}")) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete movie", tint = StatusRed, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminMovieFormDialog(
    initial: Movie?,
    isBusy: Boolean,
    uploadProgress: Float?,
    uploadLabel: String?,
    onCancelUpload: () -> Unit,
    onSave: (
        title: String,
        desc: String,
        year: Long,
        genre: String,
        duration: String,
        rating: String,
        posterUrl: String,
        existingPosterAssetId: String,
        newPosterBase64: String?,
        backdropUrl: String,
        existingBackdropAssetId: String,
        newBackdropBase64: String?,
        videoUrl: String,
        existingVideoStoragePath: String,
        existingVideoFileName: String,
        existingVideoSizeBytes: Long,
        selectedVideo: SelectedVideoInfo?,
        published: Boolean,
        featured: Boolean,
    ) -> Unit,
    onError: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var yearStr by remember { mutableStateOf((initial?.releaseYear ?: 2025L).toString()) }
    var genre by remember { mutableStateOf(initial?.genre.orEmpty()) }
    var duration by remember { mutableStateOf(initial?.duration.orEmpty()) }
    var rating by remember { mutableStateOf(initial?.rating.orEmpty()) }
    var posterUrl by remember { mutableStateOf(initial?.posterUrl.orEmpty()) }
    var backdropUrl by remember { mutableStateOf(initial?.backdropUrl.orEmpty()) }
    var videoUrl by remember { mutableStateOf(initial?.videoUrl.orEmpty()) }
    var published by remember { mutableStateOf(initial?.published ?: true) }
    var featured by remember { mutableStateOf(initial?.featured ?: false) }

    var newPosterB64 by remember { mutableStateOf<String?>(null) }
    var posterPreview by remember { mutableStateOf<Bitmap?>(null) }
    var newBackdropB64 by remember { mutableStateOf<String?>(null) }
    var backdropPreview by remember { mutableStateOf<Bitmap?>(null) }
    var selectedVideo by remember { mutableStateOf<SelectedVideoInfo?>(null) }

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

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            selectedVideo = VideoFileHelper.readVideoInfo(context, uri)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CinemaSurface,
        title = { Text(if (initial == null) "Add New Movie" else "Edit Movie", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Movie Title") }, enabled = !isBusy, singleLine = true, colors = cinovaTextFieldColors(), modifier = Modifier.fillMaxWidth().testTag("movie_title_input"))
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Synopsis / Description") }, enabled = !isBusy, minLines = 2, maxLines = 4, colors = cinovaTextFieldColors(), modifier = Modifier.fillMaxWidth().testTag("movie_desc_input"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = yearStr, onValueChange = { yearStr = it.filter(Char::isDigit).take(4) }, label = { Text("Year") }, enabled = !isBusy, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, colors = cinovaTextFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = rating, onValueChange = { rating = it.take(10) }, label = { Text("Rating (opt)") }, enabled = !isBusy, singleLine = true, colors = cinovaTextFieldColors(), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = genre, onValueChange = { genre = it }, label = { Text("Genre") }, enabled = !isBusy, singleLine = true, colors = cinovaTextFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = duration, onValueChange = { duration = it }, label = { Text("Duration (e.g. 2h 15m)") }, enabled = !isBusy, singleLine = true, colors = cinovaTextFieldColors(), modifier = Modifier.weight(1f))
                }

                // Poster upload
                OutlinedButton(
                    onClick = { posterPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !isBusy,
                    border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, tint = CinovaGold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (posterPreview != null) "Poster Selected (Tap to Replace)" else "Upload Poster Image", color = CinovaGold)
                }
                if (posterPreview != null) {
                    Image(
                        bitmap = posterPreview!!.asImageBitmap(),
                        contentDescription = "Poster preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.height(100.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)).border(1.dp, CinovaGold, RoundedCornerShape(8.dp))
                    )
                }
                OutlinedTextField(value = posterUrl, onValueChange = { posterUrl = it }, label = { Text("Or Poster HTTPS URL (opt)") }, enabled = !isBusy, singleLine = true, colors = cinovaTextFieldColors(), modifier = Modifier.fillMaxWidth())

                // Backdrop upload
                OutlinedButton(
                    onClick = { backdropPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !isBusy,
                    border = BorderStroke(1.dp, CinemaBorder),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, tint = TextSecondary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (backdropPreview != null) "Backdrop Selected" else "Upload Backdrop (opt)", color = TextSecondary)
                }
                if (backdropPreview != null) {
                    Image(
                        bitmap = backdropPreview!!.asImageBitmap(),
                        contentDescription = "Backdrop preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(90.dp).clip(RoundedCornerShape(8.dp))
                    )
                }
                OutlinedTextField(value = backdropUrl, onValueChange = { backdropUrl = it }, label = { Text("Or Backdrop HTTPS URL (opt)") }, enabled = !isBusy, singleLine = true, colors = cinovaTextFieldColors(), modifier = Modifier.fillMaxWidth())

                // Direct Full Movie Video File Upload (Zero-permission Android Photo Picker)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CinemaSurfaceHigh,
                    border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Movie Video File",
                            style = MaterialTheme.typography.labelLarge,
                            color = CinovaGold
                        )
                        Button(
                            onClick = {
                                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CinovaGold.copy(alpha = 0.16f),
                                contentColor = CinovaGold,
                            ),
                            border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pick_movie_video_button")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    selectedVideo != null -> "Replace Selected Video"
                                    !initial?.videoFileName.isNullOrBlank() -> "Replace Uploaded Movie Video"
                                    else -> "Upload Full Movie Video"
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (selectedVideo != null) {
                            val info = selectedVideo!!
                            val sizeLabel = CinovaFormatters.formatBytes(info.sizeBytes)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = info.fileName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (sizeLabel.isNotBlank()) "Ready to upload • $sizeLabel" else "Ready to upload",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StatusGreen
                                    )
                                }
                                IconButton(
                                    onClick = { selectedVideo = null },
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("clear_selected_video_button")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove selected video", tint = TextSecondary)
                                }
                            }
                        } else if (!initial?.videoFileName.isNullOrBlank()) {
                            val existingSize = CinovaFormatters.formatBytes(initial!!.videoSizeBytes)
                            Text(
                                text = if (existingSize.isNotBlank()) "Current file: ${initial.videoFileName} ($existingSize)" else "Current file: ${initial.videoFileName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isBusy && (uploadLabel != null || uploadProgress != null)) {
                            Spacer(modifier = Modifier.height(2.dp))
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
                                Text(
                                    text = uploadLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CinovaGoldSoft
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = videoUrl,
                    onValueChange = { videoUrl = it },
                    label = { Text("Or Streaming URL (opt fallback)") },
                    placeholder = { Text("https://.../stream.m3u8") },
                    enabled = !isBusy,
                    singleLine = true,
                    colors = cinovaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("movie_video_url_input")
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Published", color = TextPrimary)
                    Switch(
                        checked = published,
                        onCheckedChange = { published = it },
                        enabled = !isBusy,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF140D00), checkedTrackColor = CinovaGold)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Featured Hero Banner", color = TextPrimary)
                    Switch(
                        checked = featured,
                        onCheckedChange = { featured = it },
                        enabled = !isBusy,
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
                        title, description, year, genre, duration, rating,
                        posterUrl, initial?.posterAssetId.orEmpty(), newPosterB64,
                        backdropUrl, initial?.backdropAssetId.orEmpty(), newBackdropB64,
                        videoUrl,
                        initial?.videoStoragePath.orEmpty(),
                        initial?.videoFileName.orEmpty(),
                        initial?.videoSizeBytes ?: 0L,
                        selectedVideo,
                        published, featured
                    )
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = CinovaGold, contentColor = Color(0xFF140D00)),
                modifier = Modifier.testTag("save_movie_button")
            ) {
                Text(
                    when {
                        isBusy && uploadProgress != null -> "Uploading ${(uploadProgress * 100).toInt()}%"
                        isBusy -> "Saving..."
                        selectedVideo != null -> "Upload & Save"
                        else -> "Save Movie"
                    }
                )
            }
        },
        dismissButton = {
            if (isBusy && uploadProgress != null) {
                TextButton(onClick = onCancelUpload, modifier = Modifier.testTag("cancel_video_upload_button")) {
                    Text("Cancel Upload", color = StatusRed)
                }
            } else {
                TextButton(onClick = onDismiss, enabled = !isBusy) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        }
    )
}
