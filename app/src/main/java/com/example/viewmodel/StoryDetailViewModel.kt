package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Story
import com.example.data.StoryComment
import com.example.data.StoryRepository
import com.example.data.UiState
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

class StoryDetailViewModel(
    private val repository: StoryRepository,
    val storyId: String,
    val currentUserId: String,
) : ViewModel() {

    private val _isSubmittingComment = MutableStateFlow(false)
    val isSubmittingComment: StateFlow<Boolean> = _isSubmittingComment.asStateFlow()

    private val _isTogglingLike = MutableStateFlow(false)
    val isTogglingLike: StateFlow<Boolean> = _isTogglingLike.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val storyState: StateFlow<UiState<Story?>> =
        repository.observeStory(storyId, currentUserId)
            .map<Story?, UiState<Story?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing story $storyId", firestoreError ?: error)
                emit(UiState.Error("Hikaye görüntülenemedi."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    val isLiked: StateFlow<Boolean> =
        repository.observeIsLiked(storyId, currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing like status", firestoreError ?: error)
                emit(false)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = false,
            )

    val commentsState: StateFlow<UiState<List<StoryComment>>> =
        repository.observeComments(storyId, currentUserId)
            .map<List<StoryComment>, UiState<List<StoryComment>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing comments", firestoreError ?: error)
                emit(UiState.Error("Yorumlar yüklenemedi."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    fun toggleLike(currentlyLiked: Boolean) {
        if (_isTogglingLike.value) return
        _isTogglingLike.value = true
        viewModelScope.launch {
            val result = repository.toggleLike(storyId, currentlyLiked)
            _isTogglingLike.value = false
            result.onFailure {
                _events.tryEmit("Beğeni güncellenemedi.")
            }
        }
    }

    fun addComment(authorName: String, text: String, onSuccess: () -> Unit) {
        val clean = text.trim()
        if (clean.isEmpty()) {
            _events.tryEmit("Lütfen yorumunuzu yazın.")
            return
        }
        if (clean.length > 600) {
            _events.tryEmit("Yorum en fazla 600 karakter olabilir.")
            return
        }
        if (_isSubmittingComment.value) return
        _isSubmittingComment.value = true
        viewModelScope.launch {
            val result = repository.addComment(storyId, authorName, clean)
            _isSubmittingComment.value = false
            result.onSuccess {
                _events.tryEmit("Yorumun paylaşıldı.")
                onSuccess()
            }.onFailure {
                _events.tryEmit("Yorum gönderilemedi.")
            }
        }
    }

    fun deleteComment(commentId: String) {
        viewModelScope.launch {
            val result = repository.deleteComment(storyId, commentId)
            result.onSuccess {
                _events.tryEmit("Yorum silindi.")
            }.onFailure {
                _events.tryEmit("Yorum silinemedi.")
            }
        }
    }

    fun deleteStory(onDeleted: () -> Unit) {
        viewModelScope.launch {
            val result = repository.deleteStory(storyId)
            result.onSuccess {
                _events.tryEmit("Hikaye silindi.")
                onDeleted()
            }.onFailure {
                _events.tryEmit("Hikaye silinemedi.")
            }
        }
    }

    private companion object {
        const val TAG = "StoryDetailVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
