package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Story
import com.example.data.StoryCategory
import com.example.data.UiState
import com.example.data.formatTurkishDate
import com.example.ui.components.AuthorAvatar
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CoverArtwork
import com.example.ui.components.EmptyStoriesState
import com.example.ui.components.ErrorStateView
import com.example.viewmodel.DiscoverSort
import java.util.Locale

@Composable
fun DiscoverScreen(
    storiesState: UiState<List<Story>>,
    bookmarkedIds: Set<String>,
    selectedCategory: StoryCategory?,
    searchQuery: String,
    sortOrder: DiscoverSort,
    authorDisplayName: String,
    onCategorySelected: (StoryCategory?) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onSortChanged: (DiscoverSort) -> Unit,
    onStoryClick: (Story) -> Unit,
    onBookmarkToggle: (Story, Boolean) -> Unit,
    onWriteStoryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isSearchOpen by remember { mutableStateOf(searchQuery.isNotBlank()) }

    val filteredStories by remember(storiesState, selectedCategory, searchQuery, sortOrder) {
        derivedStateOf {
            val all = (storiesState as? UiState.Success)?.data.orEmpty()
            val query = searchQuery.trim().lowercase(Locale("tr", "TR"))
            val matching = all.filter { story ->
                val catOk = selectedCategory == null || story.categoryEnum == selectedCategory
                val queryOk = query.isEmpty() ||
                    story.title.lowercase(Locale("tr", "TR")).contains(query) ||
                    story.summary.lowercase(Locale("tr", "TR")).contains(query) ||
                    story.authorName.lowercase(Locale("tr", "TR")).contains(query) ||
                    story.tags.any { it.lowercase(Locale("tr", "TR")).contains(query) }
                catOk && queryOk
            }
            when (sortOrder) {
                DiscoverSort.NEWEST -> matching
                DiscoverSort.POPULAR -> matching.sortedByDescending { it.likeCount }
            }
        }
    }

    val showFeaturedHero = selectedCategory == null && searchQuery.isBlank() && filteredStories.isNotEmpty()
    val heroStory = if (showFeaturedHero) filteredStories.first() else null
    val listStories = if (showFeaturedHero) filteredStories.drop(1) else filteredStories

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("discover_story_list"),
            contentPadding = PaddingValues(bottom = 104.dp),
        ) {
            item(key = "header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "Hoş geldin, $authorDisplayName",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = {
                                if (isSearchOpen && searchQuery.isNotEmpty()) {
                                    onSearchQueryChanged("")
                                }
                                isSearchOpen = !isSearchOpen
                            },
                            modifier = Modifier.testTag("toggle_search_button"),
                        ) {
                            Icon(
                                imageVector = if (isSearchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = if (isSearchOpen) "Aramayı kapat" else "Hikaye ara",
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }

                    AnimatedVisibility(visible = isSearchOpen) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChanged,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.search_placeholder),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchQueryChanged("") }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Temizle",
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, end = 8.dp)
                                .testTag("search_input"),
                        )
                    }
                }
            }

            item(key = "categories") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "cat_all") {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { onCategorySelected(null) },
                            label = { Text("Tümü") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.testTag("category_chip_all"),
                        )
                    }
                    items(StoryCategory.entries, key = { it.name }) { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = {
                                onCategorySelected(if (selectedCategory == category) null else category)
                            },
                            label = { Text(category.labelTr) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = category.accentColor,
                                selectedLabelColor = Color.White,
                            ),
                            modifier = Modifier.testTag("category_chip_${category.name.lowercase()}"),
                        )
                    }
                }
            }

            when (storiesState) {
                is UiState.Loading -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 80.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "error") {
                        ErrorStateView(message = storiesState.message)
                    }
                }

                is UiState.Success -> {
                    if (filteredStories.isEmpty()) {
                        item(key = "empty") {
                            val isFiltering = selectedCategory != null || searchQuery.isNotBlank()
                            EmptyStoriesState(
                                title = if (isFiltering) "Eşleşen hikaye bulunamadı" else stringResource(R.string.empty_discover_title),
                                subtitle = if (isFiltering) {
                                    "Farklı bir kategori veya anahtar kelime deneyebilirsin."
                                } else {
                                    stringResource(R.string.empty_discover_subtitle)
                                },
                                showIllustration = !isFiltering,
                                actionLabel = if (isFiltering) "Filtreleri Temizle" else stringResource(R.string.action_write_story),
                                onActionClick = {
                                    if (isFiltering) {
                                        onCategorySelected(null)
                                        onSearchQueryChanged("")
                                    } else {
                                        onWriteStoryClick()
                                    }
                                },
                            )
                        }
                    } else {
                        if (heroStory != null) {
                            item(key = "hero_${heroStory.id}") {
                                FeaturedStoryHeroCard(
                                    story = heroStory,
                                    isBookmarked = heroStory.id in bookmarkedIds,
                                    onClick = { onStoryClick(heroStory) },
                                    onBookmarkToggle = {
                                        onBookmarkToggle(heroStory, heroStory.id in bookmarkedIds)
                                    },
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                                )
                            }
                        }

                        if (listStories.isNotEmpty() || selectedCategory != null || searchQuery.isNotBlank()) {
                            item(key = "sort_row") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = selectedCategory?.labelTr ?: "Son Paylaşımlar",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        DiscoverSort.entries.forEach { option ->
                                            val selected = sortOrder == option
                                            Surface(
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    Color.Transparent
                                                },
                                                shape = RoundedCornerShape(50),
                                                onClick = { onSortChanged(option) },
                                            ) {
                                                Text(
                                                    text = option.labelTr,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        items(listStories, key = { it.id }) { story ->
                            val isBookmarked = story.id in bookmarkedIds
                            StoryFeedCard(
                                story = story,
                                isBookmarked = isBookmarked,
                                onClick = { onStoryClick(story) },
                                onBookmarkToggle = { onBookmarkToggle(story, isBookmarked) },
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedStoryHeroCard(
    story: Story,
    isBookmarked: Boolean,
    onClick: () -> Unit,
    onBookmarkToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("featured_story_card"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 11f),
        ) {
            CoverArtwork(
                coverTheme = story.coverThemeEnum,
                contentDescription = story.title,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x331C252C),
                                Color(0xE014191D),
                            ),
                            startY = 90f,
                        ),
                    ),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = "Öne Çıkan",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    CategoryBadge(category = story.categoryEnum, onDarkBackground = true)
                }
                IconButton(
                    onClick = onBookmarkToggle,
                    modifier = Modifier.testTag("hero_bookmark_button"),
                ) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (isBookmarked) "Kaydı kaldır" else "Kaydet",
                        tint = Color.White,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(20.dp),
            ) {
                Text(
                    text = story.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color(0xFFFFFDF9),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (story.summary.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = story.summary,
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = Color(0xFFE7DFD3),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AuthorAvatar(
                        name = story.authorName,
                        size = 26.dp,
                        accentColor = Color(0xFFFFE5B8),
                    )
                    Text(
                        text = story.authorName,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFFFFDF9),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = "• ${story.readMinutes} dk",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFDCD3C5),
                    )
                }
            }
        }
    }
}

@Composable
fun StoryFeedCard(
    story: Story,
    isBookmarked: Boolean,
    onClick: () -> Unit,
    onBookmarkToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("story_card_${story.id}"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CategoryBadge(category = story.categoryEnum)
                        Text(
                            text = formatTurkishDate(story.createdAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = story.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (story.summary.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = story.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                CoverArtwork(
                    coverTheme = story.coverThemeEnum,
                    contentDescription = story.title,
                    modifier = Modifier
                        .size(width = 88.dp, height = 96.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    AuthorAvatar(
                        name = story.authorName,
                        size = 26.dp,
                        accentColor = story.categoryEnum.accentColor,
                    )
                    Text(
                        text = story.authorName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "${story.readMinutes} dk",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.FavoriteBorder,
                        contentDescription = "Beğeni sayısı",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = story.likeCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = "Yorum sayısı",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = story.commentCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    IconButton(
                        onClick = onBookmarkToggle,
                        modifier = Modifier.testTag("bookmark_button_${story.id}"),
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = if (isBookmarked) "Kaydı kaldır" else "Kaydet",
                            tint = if (isBookmarked) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
