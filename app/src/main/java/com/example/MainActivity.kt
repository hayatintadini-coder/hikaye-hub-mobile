package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.performSignOut
import com.example.data.AppThemeMode
import com.example.data.Story
import com.example.data.StoryRepository
import com.example.data.StoryVisibility
import com.example.data.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.MyStoriesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.StoryDetailScreen
import com.example.ui.screens.StoryEditorScreen
import com.example.ui.theme.AnlatiTheme
import com.example.viewmodel.MainFeedViewModel
import com.example.viewmodel.StoryDetailViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    DISCOVER(R.string.nav_discover, Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_discover"),
    SAVED(R.string.nav_saved, Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder, "nav_saved"),
    MY_STORIES(R.string.nav_my_stories, Icons.Rounded.AutoStories, Icons.Outlined.AutoStories, "nav_my_stories"),
    PROFILE(R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.PersonOutline, "nav_profile"),
}

private sealed interface OverlayRoute {
    data object None : OverlayRoute
    data class Detail(val storyId: String) : OverlayRoute
    data class Editor(val editingStory: Story? = null) : OverlayRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var themeMode by remember { mutableStateOf(AppThemeMode.SYSTEM) }
            val darkTheme = when (themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            AnlatiTheme(darkTheme = darkTheme) {
                AnlatiApp(
                    themeMode = themeMode,
                    onThemeModeChanged = { themeMode = it },
                )
            }
        }
    }
}

@Composable
private fun AnlatiApp(
    themeMode: AppThemeMode,
    onThemeModeChanged: (AppThemeMode) -> Unit,
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedShell(
                currentUserId = uid,
                userDisplayName = user.displayName ?: "Yazar",
                userEmail = user.email,
                themeMode = themeMode,
                onThemeModeChanged = onThemeModeChanged,
            )
        }
    }
}

@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String?,
    themeMode: AppThemeMode,
    onThemeModeChanged: (AppThemeMode) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val mainViewModel: MainFeedViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainFeedViewModel(
                    repository = StoryRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = userDisplayName,
                )
            }
        },
    )

    val storiesState by mainViewModel.publishedStories.collectAsStateWithLifecycle()
    val myStoriesState by mainViewModel.myStories.collectAsStateWithLifecycle()
    val bookmarksState by mainViewModel.bookmarks.collectAsStateWithLifecycle()
    val userProfile by mainViewModel.userProfile.collectAsStateWithLifecycle()
    val selectedCategory by mainViewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by mainViewModel.searchQuery.collectAsStateWithLifecycle()
    val sortOrder by mainViewModel.sortOrder.collectAsStateWithLifecycle()
    val isSaving by mainViewModel.isSaving.collectAsStateWithLifecycle()

    val bookmarkedIds by remember(bookmarksState) {
        derivedStateOf {
            (bookmarksState as? UiState.Success)?.data?.map { it.storyId }?.toSet().orEmpty()
        }
    }
    val effectiveAuthorName = userProfile?.displayName?.ifBlank { userDisplayName } ?: userDisplayName

    var activeTab by remember { mutableStateOf(MainTab.DISCOVER) }
    var overlayRoute by remember { mutableStateOf<OverlayRoute>(OverlayRoute.None) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(mainViewModel) {
        mainViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    when (val route = overlayRoute) {
        is OverlayRoute.Detail -> {
            val detailViewModel: StoryDetailViewModel = viewModel(
                key = "${currentUserId}_story_${route.storyId}",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        StoryDetailViewModel(
                            repository = StoryRepository(db),
                            storyId = route.storyId,
                            currentUserId = currentUserId,
                        )
                    }
                },
            )
            StoryDetailScreen(
                viewModel = detailViewModel,
                currentAuthorName = effectiveAuthorName,
                isBookmarked = route.storyId in bookmarkedIds,
                onBack = { overlayRoute = OverlayRoute.None },
                onEditClick = { story -> overlayRoute = OverlayRoute.Editor(editingStory = story) },
                onBookmarkToggle = { story, isBookmarked ->
                    mainViewModel.toggleBookmark(story, isBookmarked)
                },
            )
        }

        is OverlayRoute.Editor -> {
            StoryEditorScreen(
                editingStory = route.editingStory,
                isSaving = isSaving,
                onBack = {
                    val editing = route.editingStory
                    overlayRoute = if (editing != null) OverlayRoute.Detail(editing.id) else OverlayRoute.None
                },
                onSubmit = { draftInput ->
                    val existing = route.editingStory
                    if (existing == null) {
                        mainViewModel.createStory(draftInput) { newId ->
                            overlayRoute = if (draftInput.visibility == StoryVisibility.PUBLISHED) {
                                OverlayRoute.Detail(newId)
                            } else {
                                activeTab = MainTab.MY_STORIES
                                OverlayRoute.None
                            }
                        }
                    } else {
                        mainViewModel.updateStory(existing.id, draftInput) {
                            overlayRoute = OverlayRoute.Detail(existing.id)
                        }
                    }
                },
            )
        }

        is OverlayRoute.None -> {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    floatingActionButton = {
                        if (activeTab == MainTab.DISCOVER || activeTab == MainTab.MY_STORIES) {
                            ExtendedFloatingActionButton(
                                onClick = { overlayRoute = OverlayRoute.Editor() },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                    )
                                },
                                text = { Text(stringResource(R.string.action_write_story)) },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier
                                    .navigationBarsPadding()
                                    .testTag("write_story_fab"),
                            )
                        }
                    },
                    bottomBar = {
                        if (!useNavigationRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { activeTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes),
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                        modifier = Modifier.testTag(tab.testTag),
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    if (useNavigationRail) {
                                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                                    } else {
                                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                                    },
                                ),
                            ),
                    ) {
                        if (useNavigationRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                header = {
                                    FloatingActionButton(
                                        onClick = { overlayRoute = OverlayRoute.Editor() },
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(vertical = 8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = stringResource(R.string.action_write_story),
                                        )
                                    }
                                },
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { activeTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes),
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                        modifier = Modifier.testTag(tab.testTag),
                                    )
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = activeTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "main_tab_transition",
                            modifier = Modifier.weight(1f),
                        ) { tab ->
                            when (tab) {
                                MainTab.DISCOVER -> DiscoverScreen(
                                    storiesState = storiesState,
                                    bookmarkedIds = bookmarkedIds,
                                    selectedCategory = selectedCategory,
                                    searchQuery = searchQuery,
                                    sortOrder = sortOrder,
                                    authorDisplayName = effectiveAuthorName,
                                    onCategorySelected = mainViewModel::selectCategory,
                                    onSearchQueryChanged = mainViewModel::updateSearchQuery,
                                    onSortChanged = mainViewModel::setSortOrder,
                                    onStoryClick = { story -> overlayRoute = OverlayRoute.Detail(story.id) },
                                    onBookmarkToggle = mainViewModel::toggleBookmark,
                                    onWriteStoryClick = { overlayRoute = OverlayRoute.Editor() },
                                )

                                MainTab.SAVED -> BookmarksScreen(
                                    bookmarksState = bookmarksState,
                                    onOpenStory = { storyId -> overlayRoute = OverlayRoute.Detail(storyId) },
                                    onRemoveBookmark = mainViewModel::removeBookmarkByStoryId,
                                    onExploreClick = { activeTab = MainTab.DISCOVER },
                                )

                                MainTab.MY_STORIES -> MyStoriesScreen(
                                    myStoriesState = myStoriesState,
                                    onOpenStory = { story -> overlayRoute = OverlayRoute.Detail(story.id) },
                                    onEditStory = { story -> overlayRoute = OverlayRoute.Editor(editingStory = story) },
                                    onDeleteStory = { story -> mainViewModel.deleteStory(story.id) },
                                    onWriteStoryClick = { overlayRoute = OverlayRoute.Editor() },
                                )

                                MainTab.PROFILE -> {
                                    val myList = (myStoriesState as? UiState.Success)?.data.orEmpty()
                                    val pubCount = myList.count { it.visibilityEnum == StoryVisibility.PUBLISHED }
                                    val draftCount = myList.count { it.visibilityEnum == StoryVisibility.DRAFT }
                                    val totalLikes = myList.sumOf { it.likeCount }
                                    ProfileScreen(
                                        userProfile = userProfile,
                                        fallbackName = userDisplayName,
                                        userEmail = userEmail,
                                        publishedCount = pubCount,
                                        draftCount = draftCount,
                                        savedCount = bookmarkedIds.size,
                                        totalLikes = totalLikes,
                                        themeMode = themeMode,
                                        isSaving = isSaving,
                                        onThemeModeChanged = onThemeModeChanged,
                                        onSaveProfile = { name, bio, cat, onDone ->
                                            mainViewModel.updateProfile(name, bio, cat, onDone)
                                        },
                                        onSignOutClick = {
                                            performSignOut(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
