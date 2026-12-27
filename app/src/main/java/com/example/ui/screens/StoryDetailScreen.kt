package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ReaderSurface
import com.example.data.Story
import com.example.data.StoryComment
import com.example.data.StoryVisibility
import com.example.data.UiState
import com.example.data.formatTurkishDate
import com.example.ui.components.AuthorAvatar
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CoverArtwork
import com.example.ui.components.EmptyStoriesState
import com.example.ui.components.ErrorStateView
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.NightReaderBackground
import com.example.ui.theme.NightReaderInk
import com.example.ui.theme.NightReaderMuted
import com.example.ui.theme.PaperIvory
import com.example.ui.theme.SepiaBackground
import com.example.ui.theme.SepiaInk
import com.example.ui.theme.SepiaMuted
import com.example.ui.theme.SlateInk
import com.example.ui.theme.WarmStone
import com.example.viewmodel.StoryDetailViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StoryDetailScreen(
    viewModel: StoryDetailViewModel,
    currentAuthorName: String,
    isBookmarked: Boolean,
    onBack: () -> Unit,
    onEditClick: (Story) -> Unit,
    onBookmarkToggle: (Story, Boolean) -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val storyState by viewModel.storyState.collectAsStateWithLifecycle()
    val isLiked by viewModel.isLiked.collectAsStateWithLifecycle()
    val commentsState by viewModel.commentsState.collectAsStateWithLifecycle()
    val isSubmittingComment by viewModel.isSubmittingComment.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var readerSurface by remember { mutableStateOf(ReaderSurface.PAPER) }
    var readerFontSize by remember { mutableFloatStateOf(17f) }
    var showReaderSettings by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var commentDraft by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val surfaceBg by animateColorAsState(
        targetValue = when (readerSurface) {
            ReaderSurface.PAPER -> MaterialTheme.colorScheme.background
            ReaderSurface.SEPIA -> SepiaBackground
            ReaderSurface.NIGHT -> NightReaderBackground
        },
        label = "reader_bg",
    )
    val inkColor = when (readerSurface) {
        ReaderSurface.PAPER -> MaterialTheme.colorScheme.onBackground
        ReaderSurface.SEPIA -> SepiaInk
        ReaderSurface.NIGHT -> NightReaderInk
    }
    val mutedColor = when (readerSurface) {
        ReaderSurface.PAPER -> MaterialTheme.colorScheme.onSurfaceVariant
        ReaderSurface.SEPIA -> SepiaMuted
        ReaderSurface.NIGHT -> NightReaderMuted
    }
    val cardColor = when (readerSurface) {
        ReaderSurface.PAPER -> MaterialTheme.colorScheme.surface
        ReaderSurface.SEPIA -> Color(0xFFFAF2E1)
        ReaderSurface.NIGHT -> Color(0xFF1E262C)
    }

    Scaffold(
        containerColor = surfaceBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        val storyData = storyState
        when (storyData) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                    contentAlignment = Alignment.Center,
                ) {
                    ErrorStateView(message = storyData.message, onRetry = onBack)
                }
            }

            is UiState.Success -> {
                val story = storyData.data
                if (story == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyStoriesState(
                            title = "Hikaye bulunamadı",
                            subtitle = "Bu hikaye silinmiş veya yayından kaldırılmış olabilir.",
                            showIllustration = false,
                            actionLabel = "Geri Dön",
                            onActionClick = onBack,
                        )
                    }
                    return@Scaffold
                }

                val isAuthor = story.authorId == viewModel.currentUserId
                val isPublished = story.visibilityEnum == StoryVisibility.PUBLISHED
                val comments = (commentsState as? UiState.Success)?.data.orEmpty()

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp),
                        contentPadding = PaddingValues(bottom = 48.dp),
                    ) {
                        item(key = "hero_cover") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 10f),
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
                                                    Color(0x8814191D),
                                                    Color.Transparent,
                                                    Color(0x6614191D),
                                                ),
                                            ),
                                        ),
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .windowInsetsPadding(
                                            WindowInsets.safeDrawing.only(
                                                WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                                            ),
                                        )
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.36f),
                                        shape = CircleShape,
                                    ) {
                                        IconButton(
                                            onClick = onBack,
                                            modifier = Modifier.testTag("detail_back_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = "Geri",
                                                tint = Color.White,
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.36f),
                                            shape = CircleShape,
                                        ) {
                                            IconButton(
                                                onClick = { showReaderSettings = true },
                                                modifier = Modifier.testTag("reader_settings_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.TextFields,
                                                    contentDescription = "Okuma ayarları",
                                                    tint = Color.White,
                                                )
                                            }
                                        }
                                        if (isAuthor) {
                                            Box {
                                                Surface(
                                                    color = Color.Black.copy(alpha = 0.36f),
                                                    shape = CircleShape,
                                                ) {
                                                    IconButton(
                                                        onClick = { showOverflowMenu = true },
                                                        modifier = Modifier.testTag("story_more_button"),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.MoreVert,
                                                            contentDescription = "Diğer seçenekler",
                                                            tint = Color.White,
                                                        )
                                                    }
                                                }
                                                DropdownMenu(
                                                    expanded = showOverflowMenu,
                                                    onDismissRequest = { showOverflowMenu = false },
                                                ) {
                                                    DropdownMenuItem(
                                                        text = { Text("Düzenle") },
                                                        leadingIcon = {
                                                            Icon(Icons.Rounded.Edit, contentDescription = null)
                                                        },
                                                        onClick = {
                                                            showOverflowMenu = false
                                                            onEditClick(story)
                                                        },
                                                    )
                                                    DropdownMenuItem(
                                                        text = { Text("Sil", color = MaterialTheme.colorScheme.error) },
                                                        leadingIcon = {
                                                            Icon(
                                                                Icons.Rounded.DeleteOutline,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.error,
                                                            )
                                                        },
                                                        onClick = {
                                                            showOverflowMenu = false
                                                            showDeleteConfirm = true
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "story_body") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 22.dp, vertical = 22.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CategoryBadge(category = story.categoryEnum)
                                    if (!isPublished) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.tertiaryContainer,
                                            shape = RoundedCornerShape(50),
                                        ) {
                                            Text(
                                                text = "Taslak",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = story.title,
                                    style = MaterialTheme.typography.displaySmall,
                                    color = inkColor,
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    AuthorAvatar(
                                        name = story.authorName,
                                        size = 38.dp,
                                        accentColor = story.categoryEnum.accentColor,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = story.authorName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = inkColor,
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = formatTurkishDate(story.createdAt),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = mutedColor,
                                            )
                                            Text("•", style = MaterialTheme.typography.bodySmall, color = mutedColor)
                                            Icon(
                                                imageVector = Icons.Rounded.Schedule,
                                                contentDescription = null,
                                                tint = mutedColor,
                                                modifier = Modifier.size(13.dp),
                                            )
                                            Text(
                                                text = "${story.readMinutes} dk okuma",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = mutedColor,
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(18.dp))
                                HorizontalDivider(color = mutedColor.copy(alpha = 0.2f))
                                Spacer(modifier = Modifier.height(22.dp))

                                val paragraphs = remember(story.content) {
                                    story.content.split(Regex("\n+")).map { it.trim() }.filter { it.isNotEmpty() }
                                }
                                paragraphs.forEachIndexed { index, paragraph ->
                                    Text(
                                        text = paragraph,
                                        fontFamily = LoraFontFamily,
                                        fontSize = readerFontSize.sp,
                                        lineHeight = (readerFontSize * 1.68f).sp,
                                        color = inkColor,
                                    )
                                    if (index < paragraphs.lastIndex) {
                                        Spacer(modifier = Modifier.height(16.dp))
                                    }
                                }

                                if (story.tags.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(24.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        story.tags.forEach { tag ->
                                            Surface(
                                                color = mutedColor.copy(alpha = 0.12f),
                                                shape = RoundedCornerShape(50),
                                            ) {
                                                Text(
                                                    text = "#$tag",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = mutedColor,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(26.dp))
                                Surface(
                                    color = cardColor,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, mutedColor.copy(alpha = 0.18f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                    ) {
                                        if (isPublished) {
                                            TextButton(
                                                onClick = { viewModel.toggleLike(isLiked) },
                                                modifier = Modifier.testTag("detail_like_button"),
                                            ) {
                                                Icon(
                                                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                    contentDescription = if (isLiked) "Beğeniyi geri al" else "Beğen",
                                                    tint = if (isLiked) MaterialTheme.colorScheme.primary else mutedColor,
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = story.likeCount.toString(),
                                                    color = if (isLiked) MaterialTheme.colorScheme.primary else inkColor,
                                                )
                                            }
                                        }
                                        TextButton(
                                            onClick = { onBookmarkToggle(story, isBookmarked) },
                                            modifier = Modifier.testTag("detail_bookmark_button"),
                                        ) {
                                            Icon(
                                                imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                                contentDescription = if (isBookmarked) "Kaydı kaldır" else "Kaydet",
                                                tint = if (isBookmarked) MaterialTheme.colorScheme.primary else mutedColor,
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (isBookmarked) "Kaydedildi" else "Kaydet",
                                                color = if (isBookmarked) MaterialTheme.colorScheme.primary else inkColor,
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_SUBJECT, story.title)
                                                    putExtra(
                                                        Intent.EXTRA_TEXT,
                                                        "${story.title}\n— ${story.authorName}\n\n${story.summary}\n\n(Anlatı'da paylaşıldı)",
                                                    )
                                                }
                                                context.startActivity(Intent.createChooser(sendIntent, "Hikayeyi paylaş"))
                                            },
                                            modifier = Modifier.testTag("detail_share_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = "Paylaş",
                                                tint = mutedColor,
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Paylaş", color = inkColor)
                                        }
                                    }
                                }
                            }
                        }

                        if (isPublished) {
                            item(key = "comments_header") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 22.dp)
                                        .padding(top = 8.dp, bottom = 12.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ChatBubbleOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            text = "Yorumlar (${story.commentCount})",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = inkColor,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedTextField(
                                            value = commentDraft,
                                            onValueChange = { if (it.length <= 600) commentDraft = it },
                                            placeholder = { Text("Bu hikaye hakkında düşünceni yaz…") },
                                            maxLines = 4,
                                            shape = RoundedCornerShape(16.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedContainerColor = cardColor,
                                                unfocusedContainerColor = cardColor,
                                                focusedTextColor = inkColor,
                                                unfocusedTextColor = inkColor,
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("comment_input"),
                                        )
                                        Surface(
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = CircleShape,
                                        ) {
                                            IconButton(
                                                onClick = {
                                                    viewModel.addComment(
                                                        authorName = currentAuthorName,
                                                        text = commentDraft,
                                                        onSuccess = { commentDraft = "" },
                                                    )
                                                },
                                                enabled = !isSubmittingComment && commentDraft.isNotBlank(),
                                                modifier = Modifier.testTag("send_comment_button"),
                                            ) {
                                                if (isSubmittingComment) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(18.dp),
                                                        color = MaterialTheme.colorScheme.onPrimary,
                                                        strokeWidth = 2.dp,
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                                        contentDescription = "Yorum gönder",
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (comments.isEmpty()) {
                                item(key = "no_comments") {
                                    Text(
                                        text = "Henüz yorum yok. İlk yorumu sen bırakabilirsin.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = mutedColor,
                                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                                    )
                                }
                            } else {
                                items(comments, key = { it.id }) { comment ->
                                    CommentItemCard(
                                        comment = comment,
                                        isOwnComment = comment.authorId == viewModel.currentUserId,
                                        cardColor = cardColor,
                                        inkColor = inkColor,
                                        mutedColor = mutedColor,
                                        onDelete = { viewModel.deleteComment(comment.id) },
                                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }

                        item(key = "bottom_inset") {
                            Spacer(modifier = Modifier.navigationBarsPadding())
                        }
                    }
                }
            }
        }
    }

    if (showReaderSettings) {
        ModalBottomSheet(onDismissRequest = { showReaderSettings = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Text(
                    text = "Okuma Görünümü",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Yazı Boyutu (${readerFontSize.toInt()} pt)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = readerFontSize,
                    onValueChange = { readerFontSize = it },
                    valueRange = 14f..24f,
                    steps = 4,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Sayfa Tonu",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ReaderSurface.entries.forEach { surfaceOption ->
                        val selected = readerSurface == surfaceOption
                        val previewBg = when (surfaceOption) {
                            ReaderSurface.PAPER -> PaperIvory
                            ReaderSurface.SEPIA -> SepiaBackground
                            ReaderSurface.NIGHT -> NightReaderBackground
                        }
                        val previewText = when (surfaceOption) {
                            ReaderSurface.PAPER -> SlateInk
                            ReaderSurface.SEPIA -> SepiaInk
                            ReaderSurface.NIGHT -> NightReaderInk
                        }
                        Surface(
                            color = previewBg,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else WarmStone.copy(alpha = 0.35f),
                            ),
                            onClick = { readerSurface = surfaceOption },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = surfaceOption.labelTr,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = previewText,
                                modifier = Modifier.padding(vertical = 14.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hikayeyi Sil") },
            text = { Text("Bu hikaye kalıcı olarak silinecek. Emin misin?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteStory(onDeleted = onBack)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Vazgeç")
                }
            },
        )
    }
}

@Composable
private fun CommentItemCard(
    comment: StoryComment,
    isOwnComment: Boolean,
    cardColor: Color,
    inkColor: Color,
    mutedColor: Color,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = cardColor,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, mutedColor.copy(alpha = 0.14f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AuthorAvatar(
                name = comment.authorName,
                size = 30.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = comment.authorName,
                        style = MaterialTheme.typography.titleSmall,
                        color = inkColor,
                    )
                    Text(
                        text = formatTurkishDate(comment.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = comment.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = inkColor,
                )
            }
            if (isOwnComment) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Yorumu sil",
                        tint = mutedColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
