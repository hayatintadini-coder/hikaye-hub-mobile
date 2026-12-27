package com.example.data

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.CategoryDaily
import com.example.ui.theme.CategoryFiction
import com.example.ui.theme.CategoryMemoir
import com.example.ui.theme.CategoryMystery
import com.example.ui.theme.CategoryNature
import com.example.ui.theme.CategoryPoetry
import com.example.ui.theme.CategorySciFi
import com.example.ui.theme.CategoryTravel
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.ceil

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class StoryCategory(val labelTr: String, val accentColor: Color) {
    KURGU("Kurgu", CategoryFiction),
    GEZI("Gezi", CategoryTravel),
    ANI("Anı", CategoryMemoir),
    GIZEM("Gizem", CategoryMystery),
    DOGA("Doğa", CategoryNature),
    SIIR("Şiir", CategoryPoetry),
    BILIM_KURGU("Bilim Kurgu", CategorySciFi),
    GUNLUK("Günlük", CategoryDaily);

    companion object {
        fun fromRaw(raw: String?): StoryCategory =
            entries.firstOrNull { it.name == raw } ?: KURGU
    }
}

enum class CoverTheme(
    val labelTr: String,
    @param:DrawableRes val drawableRes: Int?,
    val gradientStart: Color,
    val gradientEnd: Color,
    val onCoverTint: Color,
) {
    TRAVEL(
        labelTr = "Ege Kıyısı",
        drawableRes = R.drawable.img_cover_travel,
        gradientStart = Color(0xFF2B6F78),
        gradientEnd = Color(0xFFD68D5B),
        onCoverTint = Color(0xFFFFFDF9),
    ),
    MYSTERY(
        labelTr = "Gece Sisi",
        drawableRes = R.drawable.img_cover_mystery,
        gradientStart = Color(0xFF1C252C),
        gradientEnd = Color(0xFF3E4B72),
        onCoverTint = Color(0xFFF5EFE3),
    ),
    NATURE(
        labelTr = "Çam Ormanı",
        drawableRes = R.drawable.img_cover_nature,
        gradientStart = Color(0xFF3F6254),
        gradientEnd = Color(0xFF8C9F7D),
        onCoverTint = Color(0xFFFFFDF9),
    ),
    DESK(
        labelTr = "Yazar Masası",
        drawableRes = R.drawable.img_welcome_hero,
        gradientStart = Color(0xFF7D5438),
        gradientEnd = Color(0xFFD99B66),
        onCoverTint = Color(0xFFFFFDF9),
    ),
    WARM_PAPER(
        labelTr = "Klasik Kağıt",
        drawableRes = null,
        gradientStart = Color(0xFFBF4D2B),
        gradientEnd = Color(0xFFE19F66),
        onCoverTint = Color(0xFFFFFDF9),
    ),
    NIGHT_INK(
        labelTr = "Gece Mürekkebi",
        drawableRes = null,
        gradientStart = Color(0xFF1C252C),
        gradientEnd = Color(0xFF425B84),
        onCoverTint = Color(0xFFF2ECE2),
    );

    companion object {
        fun fromRaw(raw: String?): CoverTheme =
            entries.firstOrNull { it.name == raw } ?: DESK
    }
}

enum class StoryVisibility {
    PUBLISHED,
    DRAFT;

    companion object {
        fun fromRaw(raw: String?): StoryVisibility =
            entries.firstOrNull { it.name == raw } ?: PUBLISHED
    }
}

enum class ReaderSurface(val labelTr: String) {
    PAPER("Kağıt"),
    SEPIA("Sepya"),
    NIGHT("Gece"),
}

enum class AppThemeMode(val labelTr: String) {
    SYSTEM("Sistem"),
    LIGHT("Açık"),
    DARK("Koyu"),
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val bio: String = "",
    val favoriteCategory: String = StoryCategory.KURGU.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val title: String = "",
    val summary: String = "",
    val content: String = "",
    val category: String = StoryCategory.KURGU.name,
    val coverTheme: String = CoverTheme.DESK.name,
    val tags: List<String> = emptyList(),
    val visibility: String = StoryVisibility.PUBLISHED.name,
    val readMinutes: Long = 1L,
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val categoryEnum: StoryCategory get() = StoryCategory.fromRaw(category)
    val coverThemeEnum: CoverTheme get() = CoverTheme.fromRaw(coverTheme)
    val visibilityEnum: StoryVisibility get() = StoryVisibility.fromRaw(visibility)
}

@Keep
@IgnoreExtraProperties
data class StoryComment(
    @DocumentId val id: String = "",
    val storyId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val text: String = "",
    val storyVisibility: String = StoryVisibility.PUBLISHED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Bookmark(
    @DocumentId val id: String = "",
    val userId: String = "",
    val storyId: String = "",
    val title: String = "",
    val summary: String = "",
    val authorName: String = "",
    val category: String = StoryCategory.KURGU.name,
    val coverTheme: String = CoverTheme.DESK.name,
    val readMinutes: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val categoryEnum: StoryCategory get() = StoryCategory.fromRaw(category)
    val coverThemeEnum: CoverTheme get() = CoverTheme.fromRaw(coverTheme)
}

data class StoryDraftInput(
    val title: String,
    val summary: String,
    val content: String,
    val category: StoryCategory,
    val coverTheme: CoverTheme,
    val tags: List<String>,
    val visibility: StoryVisibility,
)

fun estimateReadMinutes(content: String): Long {
    val wordCount = content.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    val mins = ceil(wordCount / 180.0).toLong()
    return mins.coerceIn(1L, 120L)
}

fun deriveSummary(rawSummary: String, content: String): String {
    val trimmedSummary = rawSummary.trim()
    if (trimmedSummary.isNotEmpty()) return trimmedSummary.take(240)
    val normalized = content.replace(Regex("\\s+"), " ").trim()
    if (normalized.length <= 160) return normalized
    return normalized.take(157).trimEnd() + "…"
}

fun parseTags(rawInput: String): List<String> =
    rawInput.split(",", "#", " ")
        .map { it.trim().lowercase(Locale("tr", "TR")).take(24) }
        .filter { it.isNotBlank() }
        .distinct()
        .take(5)

fun formatTurkishDate(timestamp: Timestamp?): String {
    val effective = timestamp ?: return "Az önce"
    val formatter = SimpleDateFormat("d MMM yyyy", Locale("tr", "TR"))
    return formatter.format(effective.toDate())
}

fun initialsFromName(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "A"
        parts.size == 1 -> parts.first().take(1).uppercase(Locale("tr", "TR"))
        else -> (parts.first().take(1) + parts.last().take(1)).uppercase(Locale("tr", "TR"))
    }
}
