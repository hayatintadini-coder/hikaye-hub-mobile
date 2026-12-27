package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StoryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Devam etmek için Google ile giriş yapmalısınız.")

    private fun handleStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootException = firestoreError ?: (error as? Exception)
        if (rootException != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(rootException, operationType, path)
        }
    }

    // --- Published Community Feed (Query strictly aligned with visibility == 'PUBLISHED') ---
    fun observePublishedStories(expectedUid: String): Flow<List<Story>> =
        db.collection(COLLECTION_STORIES)
            .whereEqualTo("visibility", StoryVisibility.PUBLISHED.name)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Story::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, COLLECTION_STORIES, expectedUid)
                throw error
            }

    // --- Current User's Stories (Published + Drafts; aligned with authorId == uid) ---
    fun observeMyStories(userId: String): Flow<List<Story>> =
        db.collection(COLLECTION_STORIES)
            .whereEqualTo("authorId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Story::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, COLLECTION_STORIES, userId)
                throw error
            }

    // --- Single Story Real-Time Observation ---
    fun observeStory(storyId: String, expectedUid: String): Flow<Story?> =
        db.collection(COLLECTION_STORIES).document(storyId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(
                    Story::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            }
            .catch { error ->
                handleStreamError(error, OperationType.GET, "$COLLECTION_STORIES/$storyId", expectedUid)
                throw error
            }

    // --- Current User Like Marker ---
    fun observeIsLiked(storyId: String, userId: String): Flow<Boolean> =
        db.collection(COLLECTION_STORIES).document(storyId)
            .collection(SUBCOLLECTION_LIKES).document(userId)
            .snapshots()
            .map { it.exists() }
            .catch { error ->
                handleStreamError(
                    error,
                    OperationType.GET,
                    "$COLLECTION_STORIES/$storyId/$SUBCOLLECTION_LIKES/$userId",
                    userId,
                )
                throw error
            }

    // --- Story Comments (Query strictly aligned with storyVisibility == 'PUBLISHED') ---
    fun observeComments(storyId: String, expectedUid: String): Flow<List<StoryComment>> =
        db.collection(COLLECTION_STORIES).document(storyId)
            .collection(SUBCOLLECTION_COMMENTS)
            .whereEqualTo("storyVisibility", StoryVisibility.PUBLISHED.name)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    StoryComment::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                handleStreamError(
                    error,
                    OperationType.LIST,
                    "$COLLECTION_STORIES/$storyId/$SUBCOLLECTION_COMMENTS",
                    expectedUid,
                )
                throw error
            }

    // --- User Bookmarks ---
    fun observeBookmarks(userId: String): Flow<List<Bookmark>> = flow {
        val path = "$COLLECTION_USERS/$userId/$SUBCOLLECTION_BOOKMARKS"
        emitAll(
            db.collection(COLLECTION_USERS).document(userId)
                .collection(SUBCOLLECTION_BOOKMARKS)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Bookmark::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    // --- User Profile ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection(COLLECTION_USERS).document(userId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            }
            .catch { error ->
                handleStreamError(error, OperationType.GET, "$COLLECTION_USERS/$userId", userId)
                throw error
            }

    suspend fun ensureUserProfile(
        userId: String,
        fallbackDisplayName: String,
    ): Result<Unit> {
        val docPath = "$COLLECTION_USERS/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum sahibi uyuşmuyor." }
            val ref = db.collection(COLLECTION_USERS).document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = fallbackDisplayName.trim().ifBlank { "Yazar" }.take(60)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "bio" to "",
                    "favoriteCategory" to StoryCategory.KURGU.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        userId: String,
        displayName: String,
        bio: String,
        favoriteCategory: StoryCategory,
    ): Result<Unit> {
        val docPath = "$COLLECTION_USERS/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum sahibi uyuşmuyor." }
            val cleanName = displayName.trim()
            val cleanBio = bio.trim()
            require(cleanName.length in 1..60) { "Yazar adı 1 ile 60 karakter arasında olmalıdır." }
            require(cleanBio.length <= 240) { "Biyografi en fazla 240 karakter olabilir." }

            val ref = db.collection(COLLECTION_USERS).document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "bio" to cleanBio,
                        "favoriteCategory" to favoriteCategory.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "displayName" to cleanName,
                        "bio" to cleanBio,
                        "favoriteCategory" to favoriteCategory.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Story CRUD ---
    suspend fun createStory(
        authorName: String,
        input: StoryDraftInput,
    ): Result<String> {
        var docPath = COLLECTION_STORIES
        return try {
            val uid = requireUserId()
            val cleanTitle = input.title.trim()
            val cleanContent = input.content.trim()
            val cleanAuthorName = authorName.trim().ifBlank { "Yazar" }.take(60)
            val cleanSummary = deriveSummary(input.summary, cleanContent)
            val cleanTags = input.tags.map { it.trim().take(24) }.filter { it.isNotBlank() }.distinct().take(5)

            require(cleanTitle.length in 3..120) { "Başlık 3 ile 120 karakter arasında olmalıdır." }
            require(cleanContent.length in 10..20000) { "Hikaye metni en az 10, en fazla 20.000 karakter olabilir." }

            val docRef = db.collection(COLLECTION_STORIES).document()
            docPath = docRef.path

            val payload = mapOf(
                "authorId" to uid,
                "authorName" to cleanAuthorName,
                "title" to cleanTitle,
                "summary" to cleanSummary,
                "content" to cleanContent,
                "category" to input.category.name,
                "coverTheme" to input.coverTheme.name,
                "tags" to cleanTags,
                "visibility" to input.visibility.name,
                "readMinutes" to estimateReadMinutes(cleanContent),
                "likeCount" to 0L,
                "commentCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateStory(
        storyId: String,
        authorName: String,
        input: StoryDraftInput,
    ): Result<Unit> {
        val docPath = "$COLLECTION_STORIES/$storyId"
        return try {
            requireUserId()
            require(storyId.isNotBlank()) { "Hikaye kimliği geçersiz." }
            val cleanTitle = input.title.trim()
            val cleanContent = input.content.trim()
            val cleanAuthorName = authorName.trim().ifBlank { "Yazar" }.take(60)
            val cleanSummary = deriveSummary(input.summary, cleanContent)
            val cleanTags = input.tags.map { it.trim().take(24) }.filter { it.isNotBlank() }.distinct().take(5)

            require(cleanTitle.length in 3..120) { "Başlık 3 ile 120 karakter arasında olmalıdır." }
            require(cleanContent.length in 10..20000) { "Hikaye metni en az 10, en fazla 20.000 karakter olabilir." }

            val updates = mapOf(
                "authorName" to cleanAuthorName,
                "title" to cleanTitle,
                "summary" to cleanSummary,
                "content" to cleanContent,
                "category" to input.category.name,
                "coverTheme" to input.coverTheme.name,
                "tags" to cleanTags,
                "visibility" to input.visibility.name,
                "readMinutes" to estimateReadMinutes(cleanContent),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection(COLLECTION_STORIES).document(storyId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        val docPath = "$COLLECTION_STORIES/$storyId"
        return try {
            requireUserId()
            require(storyId.isNotBlank()) { "Hikaye kimliği geçersiz." }
            db.collection(COLLECTION_STORIES).document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Atomic Like Toggle (WriteBatch matches exists/existsAfter rules) ---
    suspend fun toggleLike(storyId: String, currentlyLiked: Boolean): Result<Unit> {
        val storyPath = "$COLLECTION_STORIES/$storyId"
        return try {
            val uid = requireUserId()
            require(storyId.isNotBlank()) { "Hikaye kimliği geçersiz." }
            val storyRef = db.collection(COLLECTION_STORIES).document(storyId)
            val likeRef = storyRef.collection(SUBCOLLECTION_LIKES).document(uid)

            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(likeRef)
                batch.update(storyRef, mapOf("likeCount" to FieldValue.increment(-1L)))
            } else {
                batch.set(
                    likeRef,
                    mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
                batch.update(storyRef, mapOf("likeCount" to FieldValue.increment(1L)))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, storyPath)
            Result.failure(e)
        }
    }

    // --- Bookmarks ---
    suspend fun toggleBookmark(story: Story, currentlyBookmarked: Boolean): Result<Unit> {
        var docPath = "$COLLECTION_USERS/unauthenticated/$SUBCOLLECTION_BOOKMARKS/${story.id}"
        return try {
            val uid = requireUserId()
            require(story.id.isNotBlank()) { "Hikaye kimliği geçersiz." }
            val bookmarkRef = db.collection(COLLECTION_USERS).document(uid)
                .collection(SUBCOLLECTION_BOOKMARKS).document(story.id)
            docPath = bookmarkRef.path

            if (currentlyBookmarked) {
                bookmarkRef.delete().await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "storyId" to story.id,
                    "title" to story.title.take(120).ifBlank { "Hikaye" },
                    "summary" to story.summary.take(240),
                    "authorName" to story.authorName.take(60).ifBlank { "Yazar" },
                    "category" to story.categoryEnum.name,
                    "coverTheme" to story.coverThemeEnum.name,
                    "readMinutes" to story.readMinutes.coerceIn(1L, 120L),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                bookmarkRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Comments (Atomic counter update with WriteBatch) ---
    suspend fun addComment(
        storyId: String,
        authorName: String,
        rawText: String,
    ): Result<Unit> {
        val storyRef = db.collection(COLLECTION_STORIES).document(storyId)
        val commentsPath = "$COLLECTION_STORIES/$storyId/$SUBCOLLECTION_COMMENTS"
        return try {
            val uid = requireUserId()
            val cleanText = rawText.trim()
            val cleanAuthorName = authorName.trim().ifBlank { "Yazar" }.take(60)
            require(storyId.isNotBlank()) { "Hikaye kimliği geçersiz." }
            require(cleanText.length in 1..600) { "Yorum 1 ile 600 karakter arasında olmalıdır." }

            val commentRef = storyRef.collection(SUBCOLLECTION_COMMENTS).document()
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "storyId" to storyId,
                    "authorId" to uid,
                    "authorName" to cleanAuthorName,
                    "text" to cleanText,
                    "storyVisibility" to StoryVisibility.PUBLISHED.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(storyRef, mapOf("commentCount" to FieldValue.increment(1L)))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, commentsPath)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(storyId: String, commentId: String): Result<Unit> {
        val commentPath = "$COLLECTION_STORIES/$storyId/$SUBCOLLECTION_COMMENTS/$commentId"
        return try {
            requireUserId()
            require(storyId.isNotBlank() && commentId.isNotBlank()) { "Geçersiz yorum kimliği." }
            val storyRef = db.collection(COLLECTION_STORIES).document(storyId)
            val commentRef = storyRef.collection(SUBCOLLECTION_COMMENTS).document(commentId)
            val batch = db.batch()
            batch.delete(commentRef)
            batch.update(storyRef, mapOf("commentCount" to FieldValue.increment(-1L)))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, commentPath)
            Result.failure(e)
        }
    }

    companion object {
        const val COLLECTION_USERS = "users"
        const val COLLECTION_STORIES = "stories"
        const val SUBCOLLECTION_LIKES = "likes"
        const val SUBCOLLECTION_COMMENTS = "comments"
        const val SUBCOLLECTION_BOOKMARKS = "bookmarks"
    }
}
