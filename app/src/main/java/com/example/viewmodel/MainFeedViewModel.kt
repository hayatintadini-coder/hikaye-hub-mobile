package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Bookmark
import com.example.data.Story
import com.example.data.StoryCategory
import com.example.data.StoryDraftInput
import com.example.data.StoryRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DiscoverSort(val labelTr: String) {
    NEWEST("En Yeni"),
    POPULAR("En Beğenilen"),
}

class MainFeedViewModel(
    private val repository: StoryRepository,
    val currentUserId: String,
    private val initialDisplayName: String,
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow<StoryCategory?>(null)
    val selectedCategory: StateFlow<StoryCategory?> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOrder = MutableStateFlow(DiscoverSort.NEWEST)
    val sortOrder: StateFlow<DiscoverSort> = _sortOrder.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val publishedStories: StateFlow<UiState<List<Story>>> =
        repository.observePublishedStories(currentUserId)
            .map<List<Story>, UiState<List<Story>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing published stories", rootError)
                emit(UiState.Error("Hikayeler yüklenemedi. Lütfen bağlantınızı kontrol edin."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    val myStories: StateFlow<UiState<List<Story>>> =
        repository.observeMyStories(currentUserId)
            .map<List<Story>, UiState<List<Story>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing user stories", rootError)
                emit(UiState.Error("Hikayeleriniz yüklenemedi."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    val bookmarks: StateFlow<UiState<List<Bookmark>>> =
        repository.observeBookmarks(currentUserId)
            .map<List<Bookmark>, UiState<List<Bookmark>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing bookmarks", rootError)
                emit(UiState.Error("Kaydedilenler yüklenemedi."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    val userProfile: StateFlow<UserProfile?> =
        repository.observeUserProfile(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing user profile", firestoreError ?: error)
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = null,
            )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, initialDisplayName)
        }
    }

    fun selectCategory(category: StoryCategory?) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOrder(sort: DiscoverSort) {
        _sortOrder.value = sort
    }

    fun currentAuthorName(): String {
        val profileName = userProfile.value?.displayName?.trim().orEmpty()
        return profileName.ifBlank { initialDisplayName.ifBlank { "Yazar" } }
    }

    fun toggleBookmark(story: Story, isBookmarked: Boolean) {
        viewModelScope.launch {
            val result = repository.toggleBookmark(story, isBookmarked)
            result.onSuccess {
                _events.tryEmit(
                    if (isBookmarked) "Kaydedilenlerden çıkarıldı."
                    else "Hikaye kaydedilenlere eklendi.",
                )
            }.onFailure {
                _events.tryEmit("İşlem tamamlanamadı. Lütfen tekrar deneyin.")
            }
        }
    }

    fun removeBookmarkByStoryId(bookmark: Bookmark) {
        val proxy = Story(
            id = bookmark.storyId,
            title = bookmark.title,
            summary = bookmark.summary,
            authorName = bookmark.authorName,
            category = bookmark.category,
            coverTheme = bookmark.coverTheme,
            readMinutes = bookmark.readMinutes,
        )
        toggleBookmark(proxy, isBookmarked = true)
    }

    fun createStory(
        input: StoryDraftInput,
        onSuccess: (String) -> Unit,
    ) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            val result = repository.createStory(currentAuthorName(), input)
            _isSaving.value = false
            result.onSuccess { newId ->
                _events.tryEmit(
                    if (input.visibility.name == "DRAFT") "Taslak kaydedildi."
                    else "Hikayen toplulukla paylaşıldı!",
                )
                onSuccess(newId)
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Hikaye kaydedilemedi.")
            }
        }
    }

    fun updateStory(
        storyId: String,
        input: StoryDraftInput,
        onSuccess: () -> Unit,
    ) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            val result = repository.updateStory(storyId, currentAuthorName(), input)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit("Hikaye güncellendi.")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Hikaye güncellenemedi.")
            }
        }
    }

    fun deleteStory(storyId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.deleteStory(storyId)
            result.onSuccess {
                _events.tryEmit("Hikaye silindi.")
                onSuccess()
            }.onFailure {
                _events.tryEmit("Hikaye silinemedi. Lütfen tekrar deneyin.")
            }
        }
    }

    fun updateProfile(
        displayName: String,
        bio: String,
        favoriteCategory: StoryCategory,
        onSuccess: () -> Unit = {},
    ) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            val result = repository.updateUserProfile(currentUserId, displayName, bio, favoriteCategory)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit("Profil güncellendi.")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Profil kaydedilemedi.")
            }
        }
    }

    private companion object {
        const val TAG = "MainFeedVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
