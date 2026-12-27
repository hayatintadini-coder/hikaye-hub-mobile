package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CoverTheme
import com.example.data.Story
import com.example.data.StoryCategory
import com.example.data.StoryDraftInput
import com.example.data.StoryVisibility
import com.example.data.estimateReadMinutes
import com.example.data.parseTags
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CoverArtwork
import com.example.ui.theme.LoraFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StoryEditorScreen(
    editingStory: Story?,
    isSaving: Boolean,
    onBack: () -> Unit,
    onSubmit: (StoryDraftInput) -> Unit,
) {
    BackHandler { if (!isSaving) onBack() }

    var title by remember(editingStory?.id) { mutableStateOf(editingStory?.title.orEmpty()) }
    var summary by remember(editingStory?.id) { mutableStateOf(editingStory?.summary.orEmpty()) }
    var content by remember(editingStory?.id) { mutableStateOf(editingStory?.content.orEmpty()) }
    var category by remember(editingStory?.id) {
        mutableStateOf(editingStory?.categoryEnum ?: StoryCategory.KURGU)
    }
    var coverTheme by remember(editingStory?.id) {
        mutableStateOf(editingStory?.coverThemeEnum ?: CoverTheme.DESK)
    }
    var tagsRaw by remember(editingStory?.id) {
        mutableStateOf(editingStory?.tags?.joinToString(", ").orEmpty())
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedTags by remember(tagsRaw) { derivedStateOf { parseTags(tagsRaw) } }
    val wordCount by remember(content) {
        derivedStateOf { content.trim().split(Regex("\\s+")).count { it.isNotBlank() } }
    }
    val readMinutes by remember(content) { derivedStateOf { estimateReadMinutes(content) } }

    fun submitWithVisibility(visibility: StoryVisibility) {
        val cleanTitle = title.trim()
        val cleanContent = content.trim()
        when {
            cleanTitle.length < 3 -> {
                validationError = "Başlık en az 3 karakter olmalıdır."
                return
            }
            cleanContent.length < 10 -> {
                validationError = "Hikaye metni en az 10 karakter olmalıdır."
                return
            }
        }
        validationError = null
        onSubmit(
            StoryDraftInput(
                title = cleanTitle,
                summary = summary.trim(),
                content = cleanContent,
                category = category,
                coverTheme = coverTheme,
                tags = parsedTags,
                visibility = visibility,
            ),
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                tonalElevation = 1.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            enabled = !isSaving,
                            modifier = Modifier.testTag("editor_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Geri",
                            )
                        }
                        Text(
                            text = if (editingStory == null) "Yeni Hikaye" else "Hikayeyi Düzenle",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    Text(
                        text = "$wordCount kelime • $readMinutes dk",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { submitWithVisibility(StoryVisibility.DRAFT) },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("save_draft_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_save_draft), maxLines = 1)
                    }
                    Button(
                        onClick = { submitWithVisibility(StoryVisibility.PUBLISHED) },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.1f)
                            .height(50.dp)
                            .testTag("publish_story_button"),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Publish,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (editingStory?.visibilityEnum == StoryVisibility.PUBLISHED) {
                                    stringResource(R.string.action_update)
                                } else {
                                    stringResource(R.string.action_publish)
                                },
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 700.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Live editorial cover preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 7.5f)
                        .clip(RoundedCornerShape(20.dp)),
                ) {
                    CoverArtwork(
                        coverTheme = coverTheme,
                        contentDescription = "Kapak önizlemesi",
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x2214191D), Color(0xCC14191D)),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp),
                    ) {
                        CategoryBadge(category = category, onDarkBackground = true)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = title.ifBlank { "Hikayenin başlığı burada görünecek" },
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color(0xFFFFFDF9),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Cover picker
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Kapak Teması",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(
                        contentPadding = PaddingValues(end = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(CoverTheme.entries, key = { it.name }) { themeOption ->
                            val selected = coverTheme == themeOption
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                ),
                                modifier = Modifier
                                    .width(104.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { coverTheme = themeOption }
                                    .testTag("cover_option_${themeOption.name.lowercase()}"),
                            ) {
                                Column {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(54.dp),
                                    ) {
                                        CoverArtwork(
                                            coverTheme = themeOption,
                                            contentDescription = themeOption.labelTr,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Seçili",
                                                tint = Color.White,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(4.dp)
                                                    .size(18.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = themeOption.labelTr,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Category selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Kategori",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(StoryCategory.entries, key = { it.name }) { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.labelTr) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = cat.accentColor,
                                    selectedLabelColor = Color.White,
                                ),
                                modifier = Modifier.testTag("editor_category_${cat.name.lowercase()}"),
                            )
                        }
                    }
                }

                if (validationError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Başlık") },
                    placeholder = { Text("Örn. Sisli İskelede Son Vapur") },
                    singleLine = true,
                    supportingText = { Text("${title.length}/120") },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_title_input"),
                )

                OutlinedTextField(
                    value = summary,
                    onValueChange = { if (it.length <= 240) summary = it },
                    label = { Text("Kısa özet (isteğe bağlı)") },
                    placeholder = { Text("Okuyucuları hikayene çekecek tek cümlelik bir giriş…") },
                    maxLines = 3,
                    supportingText = { Text("${summary.length}/240 — boş bırakılırsa ilk satırlardan oluşturulur") },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_summary_input"),
                )

                OutlinedTextField(
                    value = content,
                    onValueChange = { if (it.length <= 20000) content = it },
                    label = { Text("Hikayen") },
                    placeholder = { Text("Bir varmış, bir yokmuş… ya da tam da dün sabah yaşanan o an…") },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = LoraFontFamily),
                    minLines = 9,
                    supportingText = { Text("${content.length}/20.000 karakter") },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_content_input"),
                )

                OutlinedTextField(
                    value = tagsRaw,
                    onValueChange = { tagsRaw = it },
                    label = { Text("Etiketler (isteğe bağlı, en fazla 5)") },
                    placeholder = { Text("istanbul, deniz, sonbahar") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_tags_input"),
                )

                if (parsedTags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        parsedTags.forEach { tag ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50),
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
