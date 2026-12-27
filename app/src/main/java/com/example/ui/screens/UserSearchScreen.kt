package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.data.model.Movie
import com.example.data.model.Series
import com.example.ui.components.CinovaEmptyState
import com.example.ui.components.MoviePosterCard
import com.example.ui.components.SeriesPosterCard
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaBorder
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinovaGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private sealed interface SearchResultItem {
    data class MovieItem(val movie: Movie) : SearchResultItem
    data class SeriesItem(val series: Series) : SearchResultItem
}

@Composable
fun UserSearchScreen(
    movies: List<Movie>,
    series: List<Series> = emptyList(),
    isSubscribed: Boolean,
    imageCache: Map<String, Bitmap>,
    onRequestAsset: (String) -> Unit,
    onSelectMovie: (Movie) -> Unit,
    onSelectSeries: (Series) -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("All") }
    var selectedGenre by remember { mutableStateOf("All") }

    val typeFilters = remember { listOf("All", "Movies", "Series") }
    val genres = remember(movies, series) {
        listOf("All") + (movies.map { it.genre.trim() } + series.map { it.genre.trim() })
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }

    val filtered = remember(movies, series, query, selectedType, selectedGenre) {
        val q = query.trim()
        val matchingMovies = if (selectedType == "Series") emptyList() else movies.filter { movie ->
            val matchesGenre = selectedGenre == "All" || movie.genre.equals(selectedGenre, ignoreCase = true)
            val matchesQuery = q.isBlank() ||
                movie.title.contains(q, ignoreCase = true) ||
                movie.genre.contains(q, ignoreCase = true) ||
                movie.description.contains(q, ignoreCase = true)
            matchesGenre && matchesQuery
        }.map { SearchResultItem.MovieItem(it) }

        val matchingSeries = if (selectedType == "Movies") emptyList() else series.filter { s ->
            val matchesGenre = selectedGenre == "All" || s.genre.equals(selectedGenre, ignoreCase = true)
            val matchesQuery = q.isBlank() ||
                s.title.contains(q, ignoreCase = true) ||
                s.genre.contains(q, ignoreCase = true) ||
                s.description.contains(q, ignoreCase = true)
            matchesGenre && matchesQuery
        }.map { SearchResultItem.SeriesItem(it) }

        matchingMovies + matchingSeries
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = "Search", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search movies or series...", color = TextSecondary) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CinovaGold) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }, modifier = Modifier.testTag("search_clear_button")) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                colors = cinovaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("search_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                typeFilters.forEach { label ->
                    val active = selectedType == label
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) CinovaGold else CinemaSurface,
                        border = BorderStroke(1.dp, if (active) CinovaGold else CinemaBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { selectedType = label }
                            .testTag("search_type_${label.lowercase()}")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
                                color = if (active) Color(0xFF140D00) else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        if (genres.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                items(genres) { genre ->
                    val active = genre == selectedGenre
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) CinovaGold.copy(alpha = 0.22f) else CinemaSurface,
                        border = BorderStroke(1.dp, if (active) CinovaGold else CinemaBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { selectedGenre = genre }
                            .testTag("search_genre_${genre.lowercase()}")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
                            Text(
                                text = genre,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
                                color = if (active) CinovaGold else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            CinovaEmptyState(
                icon = Icons.Outlined.SearchOff,
                title = "No results found",
                subtitle = if (query.isBlank() && selectedGenre == "All" && selectedType == "All") {
                    "No movies or series are published in the catalog yet."
                } else {
                    "Try a different title or clear your filters."
                },
                actionLabel = if (query.isNotBlank() || selectedGenre != "All" || selectedType != "All") "Clear Filters" else null,
                onAction = {
                    query = ""
                    selectedType = "All"
                    selectedGenre = "All"
                }
            )
        } else {
            val chunked = filtered.chunked(2)
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Text(
                        text = "${filtered.size} result${if (filtered.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                items(chunked.size) { index ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        chunked[index].forEach { item ->
                            when (item) {
                                is SearchResultItem.MovieItem -> MoviePosterCard(
                                    movie = item.movie,
                                    isSubscribed = isSubscribed,
                                    imageCache = imageCache,
                                    onRequestAsset = onRequestAsset,
                                    onClick = { onSelectMovie(item.movie) },
                                    modifier = Modifier.weight(1f)
                                )
                                is SearchResultItem.SeriesItem -> SeriesPosterCard(
                                    series = item.series,
                                    isSubscribed = isSubscribed,
                                    imageCache = imageCache,
                                    onRequestAsset = onRequestAsset,
                                    onClick = { onSelectSeries(item.series) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        if (chunked[index].size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}
