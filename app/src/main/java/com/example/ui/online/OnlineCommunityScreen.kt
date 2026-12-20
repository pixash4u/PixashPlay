package com.example.ui.online

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.online.ONLINE_ADMIN_SEED_EMAIL
import com.example.online.OnlineLinkUtils
import com.example.online.OnlineMediaType
import com.example.online.OnlinePost
import com.example.online.OnlinePostDraft
import com.example.online.OnlinePostStatus
import com.example.online.OnlineReport
import com.example.online.OnlineVisibility
import com.example.ui.theme.LocalPixashColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnlineCommunityScreen(
    viewModel: OnlineViewModel,
    onBack: () -> Unit,
    onPlayOnlineMedia: (playUrl: String, type: OnlineMediaType, title: String) -> Unit,
    onOpenNetworkStream: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val glass = LocalPixashColors.current

    var editingDraft by remember { mutableStateOf<OnlinePostDraft?>(null) }
    var reportingPost by remember { mutableStateOf<OnlinePost?>(null) }

    DisposableEffect(Unit) {
        viewModel.onScreenOpened(context)
        onDispose { viewModel.onScreenClosed() }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeStatusMessage()
        }
    }
    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeErrorMessage()
        }
    }

    Scaffold(
        containerColor = glass.backgroundTop,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("online_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = glass.textPrimary
                    )
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Online Community",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.isConfigured) {
                            state.currentUser?.displayName?.ifBlank { state.currentUser?.email.orEmpty() }
                                ?: "Browse shared cloud links"
                        } else {
                            "Not set up yet"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (state.isConfigured) {
                    if (state.currentUser != null) {
                        IconButton(
                            onClick = viewModel::signOut,
                            modifier = Modifier.testTag("online_sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out", tint = glass.textPrimary)
                        }
                    } else {
                        TextButton(
                            onClick = { viewModel.signInWithGoogle(context) },
                            enabled = !state.isSigningIn,
                            modifier = Modifier.testTag("online_sign_in_button")
                        ) {
                            Text(if (state.isSigningIn) "Signing in…" else "Sign in")
                        }
                    }
                    IconButton(
                        onClick = {
                            when (state.activeTab) {
                                OnlineTab.FEED -> viewModel.refreshPublicFeed()
                                OnlineTab.MY_POSTS -> viewModel.refreshMyPosts()
                                OnlineTab.ADMIN -> viewModel.refreshAdminQueue()
                            }
                        },
                        modifier = Modifier.testTag("online_refresh_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = glass.textPrimary)
                    }
                }
            }
        },
        floatingActionButton = {
            if (state.isConfigured && state.currentUser != null) {
                FloatingActionButton(
                    onClick = {
                        viewModel.clearLinkCheck()
                        editingDraft = OnlinePostDraft()
                    },
                    modifier = Modifier
                        .navigationBarsPadding()
                        .testTag("online_share_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Share link")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            if (!state.isConfigured) {
                OnlineNotConfiguredContent(
                    onOpenNetworkStream = onOpenNetworkStream
                )
            } else {
                val visibleTabs = remember(state.currentUser) {
                    buildList {
                        add(OnlineTab.FEED)
                        add(OnlineTab.MY_POSTS)
                        if (state.currentUser?.isAdmin == true) add(OnlineTab.ADMIN)
                    }
                }
                val selectedIndex = visibleTabs.indexOf(state.activeTab).coerceAtLeast(0)

                Column(modifier = Modifier.fillMaxSize()) {
                    TabRow(selectedTabIndex = selectedIndex) {
                        visibleTabs.forEach { tab ->
                            Tab(
                                selected = state.activeTab == tab,
                                onClick = { viewModel.selectTab(tab) },
                                text = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("online_tab_${tab.name.lowercase()}")
                            )
                        }
                    }

                    when (state.activeTab) {
                        OnlineTab.FEED -> OnlineFeedContent(
                            state = state,
                            onFilterType = viewModel::setTypeFilter,
                            onSearchChange = viewModel::setSearchQuery,
                            onRefresh = viewModel::refreshPublicFeed,
                            onLoadMore = viewModel::loadMorePublicFeed,
                            onPlay = { post -> onPlayOnlineMedia(post.playUrl, post.type, post.title) },
                            onReport = { post ->
                                if (state.currentUser == null) {
                                    viewModel.signInWithGoogle(context)
                                } else {
                                    reportingPost = post
                                }
                            },
                            onDeleteOwn = viewModel::deletePost
                        )

                        OnlineTab.MY_POSTS -> {
                            if (state.currentUser == null) {
                                OnlineSignInPrompt(
                                    isSigningIn = state.isSigningIn,
                                    hasWebClientId = state.hasGoogleClientId,
                                    onSignIn = { viewModel.signInWithGoogle(context) }
                                )
                            } else {
                                OnlineMyPostsContent(
                                    state = state,
                                    onRefresh = viewModel::refreshMyPosts,
                                    onPlay = { post -> onPlayOnlineMedia(post.playUrl, post.type, post.title) },
                                    onEdit = { post ->
                                        viewModel.clearLinkCheck()
                                        editingDraft = OnlinePostDraft(
                                            existingPostId = post.id,
                                            sourceUrl = post.sourceUrl,
                                            playUrl = post.playUrl,
                                            provider = post.provider,
                                            type = post.type,
                                            title = post.title,
                                            description = post.description,
                                            visibility = post.visibility,
                                            showName = post.showName,
                                            tagsText = post.tags.joinToString(", "),
                                            language = post.language,
                                            thumbnailB64 = post.thumbnailB64,
                                            durationMs = post.durationMs,
                                            mimeType = post.mimeType,
                                            rightsConfirmed = true
                                        )
                                    },
                                    onDelete = viewModel::deletePost
                                )
                            }
                        }

                        OnlineTab.ADMIN -> OnlineAdminContent(
                            state = state,
                            onRefresh = viewModel::refreshAdminQueue,
                            onInitializeConfig = viewModel::initializeAdminConfig,
                            onToggleRequireApproval = viewModel::setRequireApproval,
                            onPlay = { post -> onPlayOnlineMedia(post.playUrl, post.type, post.title) },
                            onModerate = viewModel::moderatePost,
                            onHandleReport = viewModel::handleReport
                        )
                    }
                }
            }
        }
    }

    editingDraft?.let { draft ->
        OnlineShareDialog(
            initialDraft = draft,
            requireApproval = state.requireApproval,
            isSaving = state.isSavingPost,
            isCheckingLink = state.isCheckingLink,
            linkCheckResult = state.linkCheckResult,
            onTestLink = viewModel::testLink,
            onPreviewUrl = { url, type, title -> onPlayOnlineMedia(url, type, title) },
            onCompressThumb = { uri -> viewModel.compressThumbnail(context, uri) },
            onDismiss = {
                editingDraft = null
                viewModel.clearLinkCheck()
            },
            onSubmit = { updated ->
                viewModel.savePost(updated) { editingDraft = null }
            }
        )
    }

    reportingPost?.let { post ->
        OnlineReportDialog(
            postTitle = post.title,
            onDismiss = { reportingPost = null },
            onSubmit = { reason, note ->
                viewModel.reportPost(post.id, reason, note)
                reportingPost = null
            }
        )
    }
}

@Composable
fun OnlineNotConfiguredContent(
    onOpenNetworkStream: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
            .widthIn(max = 560.dp)
            .testTag("online_not_configured_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.CloudOff,
            contentDescription = "Online backend not set up yet",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp)
        )
        Text(
            text = "Online community is not set up yet",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Pixash Play stays fast and completely offline-first until you connect your free Firebase Spark-plan project. No media files are ever uploaded to Firebase.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Quick setup checklist", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("1. Create Firebase project \"pixash-play\" (free Spark plan).", style = MaterialTheme.typography.bodySmall)
                Text("2. Add Android app with package:", style = MaterialTheme.typography.bodySmall)
                Text("com.aistudio.pixash.kxmpzq", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                Text("3. Add SHA-1 & SHA-256 of app/pixash-release.jks, enable Google Sign-In, and place google-services.json inside app/.", style = MaterialTheme.typography.bodySmall)
                Text("4. Create Firestore in production mode and paste firestore.rules.", style = MaterialTheme.typography.bodySmall)
                Text("5. Seed admins/config with $ONLINE_ADMIN_SEED_EMAIL (see ONLINE_SETUP.md).", style = MaterialTheme.typography.bodySmall)
            }
        }
        Button(
            onClick = onOpenNetworkStream,
            modifier = Modifier.testTag("online_open_network_fallback")
        ) {
            Icon(Icons.Rounded.Lan, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Play a direct link instead")
        }
    }
}

@Composable
private fun OnlineSignInPrompt(
    isSigningIn: Boolean,
    hasWebClientId: Boolean,
    onSignIn: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Rounded.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text("Sign in to share links", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (hasWebClientId) {
                "Sign in with your Google account to manage your shared cloud links and report broken streams."
            } else {
                "Enable Google Sign-In in Firebase console and re-download app/google-services.json to sign in."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onSignIn,
            enabled = !isSigningIn && hasWebClientId,
            modifier = Modifier.testTag("online_google_signin_cta")
        ) {
            if (isSigningIn) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text("Sign in with Google")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OnlineFeedContent(
    state: OnlineUiState,
    onFilterType: (OnlineMediaType?) -> Unit,
    onSearchChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onPlay: (OnlinePost) -> Unit,
    onReport: (OnlinePost) -> Unit,
    onDeleteOwn: (String) -> Unit
) {
    val filtered = remember(state.publicFeed, state.typeFilter, state.searchQuery) {
        val q = state.searchQuery.trim().lowercase()
        state.publicFeed.filter { post ->
            val typeOk = state.typeFilter == null || post.type == state.typeFilter
            val queryOk = q.isEmpty() ||
                post.title.lowercase().contains(q) ||
                post.description.lowercase().contains(q) ||
                post.language.lowercase().contains(q) ||
                post.tags.any { it.lowercase().contains(q) }
            typeOk && queryOk
        }
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshingFeed,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "feed_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search cached online posts…") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("online_search_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.typeFilter == null,
                            onClick = { onFilterType(null) },
                            label = { Text("All") }
                        )
                        FilterChip(
                            selected = state.typeFilter == OnlineMediaType.VIDEO,
                            onClick = { onFilterType(OnlineMediaType.VIDEO) },
                            label = { Text("Video") }
                        )
                        FilterChip(
                            selected = state.typeFilter == OnlineMediaType.AUDIO,
                            onClick = { onFilterType(OnlineMediaType.AUDIO) },
                            label = { Text("Audio") }
                        )
                    }
                }
            }

            if (filtered.isEmpty() && !state.isRefreshingFeed) {
                item(key = "feed_empty") {
                    Text(
                        text = "No approved online posts yet. Pull to refresh or share a direct cloud link.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
            } else {
                items(filtered, key = { it.id }) { post ->
                    val isOwner = state.currentUser?.uid == post.ownerUid
                    OnlinePostCard(
                        post = post,
                        showStatusBadge = false,
                        onPlay = { onPlay(post) },
                        onReport = { onReport(post) },
                        onDelete = if (isOwner) ({ onDeleteOwn(post.id) }) else null
                    )
                }
                if (state.hasMoreFeed) {
                    item(key = "load_more") {
                        OutlinedButton(
                            onClick = onLoadMore,
                            enabled = !state.isLoadingMoreFeed,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("online_load_more_button")
                        ) {
                            Text(if (state.isLoadingMoreFeed) "Loading…" else "Load 20 more")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OnlineMyPostsContent(
    state: OnlineUiState,
    onRefresh: () -> Unit,
    onPlay: (OnlinePost) -> Unit,
    onEdit: (OnlinePost) -> Unit,
    onDelete: (String) -> Unit
) {
    PullToRefreshBox(
        isRefreshing = state.isRefreshingMine,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.myPosts.isEmpty() && !state.isRefreshingMine) {
                item(key = "mine_empty") {
                    Text(
                        text = "You have not shared any links yet. Tap + to add a Google Drive, Dropbox, OneDrive, or direct media link.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
            } else {
                items(state.myPosts, key = { it.id }) { post ->
                    OnlinePostCard(
                        post = post,
                        showStatusBadge = true,
                        onPlay = { onPlay(post) },
                        onEdit = { onEdit(post) },
                        onDelete = { onDelete(post.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun OnlineAdminContent(
    state: OnlineUiState,
    onRefresh: () -> Unit,
    onInitializeConfig: () -> Unit,
    onToggleRequireApproval: (Boolean) -> Unit,
    onPlay: (OnlinePost) -> Unit,
    onModerate: (String, OnlinePostStatus) -> Unit,
    onHandleReport: (String, String?) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "admin_settings") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Moderation Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Require approval", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "New public posts wait in Pending before going live.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.requireApproval,
                            onCheckedChange = onToggleRequireApproval,
                            modifier = Modifier.testTag("admin_require_approval_switch")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onInitializeConfig) { Text("Initialize config") }
                        OutlinedButton(onClick = onRefresh) { Text("Refresh queue") }
                    }
                }
            }
        }

        item(key = "pending_header") {
            Text(
                "Pending posts (${state.pendingPosts.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (state.pendingPosts.isEmpty()) {
            item(key = "pending_empty") {
                Text("No posts waiting for review.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(state.pendingPosts, key = { "pending_${it.id}" }) { post ->
                OnlineAdminPostCard(
                    post = post,
                    onPlay = { onPlay(post) },
                    onApprove = { onModerate(post.id, OnlinePostStatus.APPROVED) },
                    onReject = { onModerate(post.id, OnlinePostStatus.REJECTED) }
                )
            }
        }

        item(key = "reports_header") {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                "Open reports (${state.unhandledReports.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (state.unhandledReports.isEmpty()) {
            item(key = "reports_empty") {
                Text("No unhandled reports.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(state.unhandledReports, key = { "report_${it.id}" }) { report ->
                OnlineReportCard(
                    report = report,
                    onDismiss = { onHandleReport(report.id, null) },
                    onRemovePost = { onHandleReport(report.id, report.postId) }
                )
            }
        }
    }
}

@Composable
private fun OnlinePostCard(
    post: OnlinePost,
    showStatusBadge: Boolean,
    onPlay: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onReport: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val thumbBitmap = remember(post.thumbnailB64) {
        OnlineLinkUtils.decodeThumbnailBytes(post.thumbnailB64)?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .testTag("online_post_card_${post.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(104.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                if (thumbBitmap != null) {
                    Image(
                        bitmap = thumbBitmap,
                        contentDescription = post.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (post.type == OnlineMediaType.VIDEO) Icons.Rounded.VideoFile else Icons.Rounded.AudioFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = post.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildList {
                    add(post.type.label)
                    add(post.provider.label)
                    if (post.language.isNotBlank()) add(post.language)
                }.joinToString(" • ")
                Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                Text(
                    text = buildString {
                        append(post.displayPosterLabel)
                        if (showStatusBadge) {
                            append(" • ")
                            append(if (post.visibility == OnlineVisibility.PRIVATE) "Private" else post.status.label)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onEdit != null) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit post")
                }
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete post", tint = MaterialTheme.colorScheme.error)
                }
            } else if (onReport != null) {
                IconButton(onClick = onReport) {
                    Icon(Icons.Rounded.Flag, contentDescription = "Report post")
                }
            }
        }
    }
}

@Composable
private fun OnlineAdminPostCard(
    post: OnlinePost,
    onPlay: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(post.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                "By ${post.ownerName.ifBlank { post.ownerUid }} • ${post.provider.label} • ${post.type.label}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(post.playUrl, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onPlay) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Test")
                }
                Button(onClick = onApprove) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Approve")
                }
                TextButton(onClick = onReject) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reject")
                }
            }
        }
    }
}

@Composable
private fun OnlineReportCard(
    report: OnlineReport,
    onDismiss: () -> Unit,
    onRemovePost: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Post ${report.postId} • ${report.reason.label}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (report.note.isNotBlank()) {
                Text(report.note, style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDismiss) { Text("Dismiss") }
                Button(onClick = onRemovePost) { Text("Remove post") }
            }
        }
    }
}
