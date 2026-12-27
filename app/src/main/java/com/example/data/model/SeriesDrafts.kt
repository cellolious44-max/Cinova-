package com.example.data.model

import com.example.data.media.SelectedVideoInfo

/**
 * Editable episode row inside the Admin Series editor before upload/save.
 */
data class SeriesEpisodeDraft(
    val id: String,
    val seasonNumber: Long = 1L,
    val episodeNumber: Long = 1L,
    val title: String = "",
    val description: String = "",
    val duration: String = "",
    val videoUrl: String = "",
    val videoStoragePath: String = "",
    val videoFileName: String = "",
    val videoSizeBytes: Long = 0L,
    val chapterStartMs: Long = 0L,
    val selectedVideo: SelectedVideoInfo? = null,
) {
    fun codeLabel(): String = "S${seasonNumber}E${episodeNumber}"
    fun toEpisode(): SeriesEpisode = SeriesEpisode(
        id = id,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        title = title.trim(),
        description = description.trim(),
        duration = duration.trim(),
        videoUrl = videoUrl.trim(),
        videoStoragePath = videoStoragePath.trim(),
        videoFileName = videoFileName.trim(),
        videoSizeBytes = videoSizeBytes.coerceAtLeast(0L),
        chapterStartMs = chapterStartMs.coerceAtLeast(0L),
    )
}

/**
 * Complete form submission payload for creating or updating a Series.
 */
data class SeriesFormSubmission(
    val existingId: String?,
    val title: String,
    val description: String,
    val releaseYear: Long,
    val genre: String,
    val rating: String,
    val posterUrl: String,
    val existingPosterAssetId: String,
    val newPosterBase64: String?,
    val backdropUrl: String,
    val existingBackdropAssetId: String,
    val newBackdropBase64: String?,
    val mergeIntoSingleVideo: Boolean,
    val mergedVideoUrl: String,
    val existingMergedStoragePath: String,
    val existingMergedFileName: String,
    val existingMergedSizeBytes: Long,
    val selectedMergedVideo: SelectedVideoInfo?,
    val episodes: List<SeriesEpisodeDraft>,
    val published: Boolean,
    val featured: Boolean,
)

/**
 * Launch descriptor passed into VideoPlayerScreen for unified Movies & Series playback.
 */
sealed interface PlaybackRequest {
    data class MoviePlayback(val movie: Movie) : PlaybackRequest

    /**
     * Plays a single merged video file containing all seasons & episodes, with synced chapter markers.
     */
    data class SeriesMergedFile(
        val series: Series,
        val startEpisodeId: String? = null,
    ) : PlaybackRequest

    /**
     * Plays all (or selected) episodes across seasons continuously as one seamless merged video stream.
     */
    data class SeriesPlaylist(
        val series: Series,
        val episodes: List<SeriesEpisode>,
        val startIndex: Int = 0,
        val mergedMode: Boolean = false,
    ) : PlaybackRequest
}
