package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Story
import com.example.data.StoryVisibility
import com.example.data.UiState
import com.example.data.formatTurkishDate
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CoverArtwork
import com.example.ui.components.EmptyStoriesState
import com.example.ui.components.ErrorStateView

private enum class MyStoriesFilter(val labelTr: String) {
    PUBLISHED("Yayındakiler"),
    DRAFT("Taslaklar"),
}

@Composable
fun MyStoriesScreen(
    myStoriesState: UiState<List<Story>>,
    onOpenStory: (Story) -> Unit,
    onEditStory: (Story) -> Unit,
    onDeleteStory: (Story) -> Unit,
    onWriteStoryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeFilter by remember { mutableStateOf(MyStoriesFilter.PUBLISHED) }
    var pendingDeleteStory by remember { mutableStateOf<Story?>(null) }

    val allStories = (myStoriesState as? UiState.Success)?.data.orEmpty()
    val publishedCount by remember(allStories) {
        derivedStateOf { allStories.count { it.visibilityEnum == StoryVisibility.PUBLISHED } }
    }
    val draftCount by remember(allStories) {
        derivedStateOf { allStories.count { it.visibilityEnum == StoryVisibility.DRAFT } }
    }
    val displayedStories by remember(allStories, activeFilter) {
        derivedStateOf {
            when (activeFilter) {
                MyStoriesFilter.PUBLISHED -> allStories.filter { it.visibilityEnum == StoryVisibility.PUBLISHED }
                MyStoriesFilter.DRAFT -> allStories.filter { it.visibilityEnum == StoryVisibility.DRAFT }
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Column(modifier = Modifier.padding(bottom = 4.dp)) {
                    Text(
                        text = stringResource(R.string.nav_my_stories),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Yayınladığın hikayeler ve taslak çalışmaların",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = activeFilter == MyStoriesFilter.PUBLISHED,
                            onClick = { activeFilter = MyStoriesFilter.PUBLISHED },
                            label = { Text("${MyStoriesFilter.PUBLISHED.labelTr} ($publishedCount)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.testTag("my_stories_tab_published"),
                        )
                        FilterChip(
                            selected = activeFilter == MyStoriesFilter.DRAFT,
                            onClick = { activeFilter = MyStoriesFilter.DRAFT },
                            label = { Text("${MyStoriesFilter.DRAFT.labelTr} ($draftCount)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                            modifier = Modifier.testTag("my_stories_tab_drafts"),
                        )
                    }
                }
            }

            when (myStoriesState) {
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
                        ErrorStateView(message = myStoriesState.message)
                    }
                }

                is UiState.Success -> {
                    if (displayedStories.isEmpty()) {
                        item(key = "empty") {
                            EmptyStoriesState(
                                title = if (activeFilter == MyStoriesFilter.DRAFT) {
                                    "Taslağın bulunmuyor"
                                } else {
                                    stringResource(R.string.empty_mine_title)
                                },
                                subtitle = if (activeFilter == MyStoriesFilter.DRAFT) {
                                    "Yarım kalan fikirlerini taslak olarak kaydedip daha sonra tamamlayabilirsin."
                                } else {
                                    stringResource(R.string.empty_mine_subtitle)
                                },
                                showIllustration = false,
                                actionLabel = stringResource(R.string.action_write_story),
                                onActionClick = onWriteStoryClick,
                            )
                        }
                    } else {
                        items(displayedStories, key = { it.id }) { story ->
                            MyStoryCard(
                                story = story,
                                onOpen = { onOpenStory(story) },
                                onEdit = { onEditStory(story) },
                                onDelete = { pendingDeleteStory = story },
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDeleteStory?.let { story ->
        AlertDialog(
            onDismissRequest = { pendingDeleteStory = null },
            title = { Text("Hikayeyi Sil") },
            text = { Text("\"${story.title}\" kalıcı olarak silinecek. Emin misin?") },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteStory = null
                        onDeleteStory(story)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteStory = null }) {
                    Text("Vazgeç")
                }
            },
        )
    }
}

@Composable
private fun MyStoryCard(
    story: Story,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .testTag("my_story_card_${story.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                CoverArtwork(
                    coverTheme = story.coverThemeEnum,
                    contentDescription = story.title,
                    modifier = Modifier
                        .size(width = 74.dp, height = 82.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CategoryBadge(category = story.categoryEnum)
                        if (story.visibilityEnum == StoryVisibility.DRAFT) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(50),
                            ) {
                                Text(
                                    text = "Taslak",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = story.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${formatTurkishDate(story.updatedAt ?: story.createdAt)} • ${story.readMinutes} dk",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = story.likeCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = story.commentCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Düzenle",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Sil",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
