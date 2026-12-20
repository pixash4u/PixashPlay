package com.example.ui.online

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.online.LinkCheckResult
import com.example.online.LinkNormalizationResult
import com.example.online.OnlineLinkUtils
import com.example.online.OnlineMediaType
import com.example.online.OnlinePost
import com.example.online.OnlinePostDraft
import com.example.online.OnlinePostStatus
import com.example.online.OnlineReport
import com.example.online.OnlineReportReason
import com.example.online.OnlineRepository
import com.example.online.OnlineUserProfile
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OnlineTab(val label: String) {
    FEED("Feed"),
    MY_POSTS("My Posts"),
    ADMIN("Admin")
}

@Immutable
data class OnlineUiState(
    val isConfigured: Boolean = false,
    val hasGoogleClientId: Boolean = false,
    val activeTab: OnlineTab = OnlineTab.FEED,
    val typeFilter: OnlineMediaType? = null,
    val searchQuery: String = "",
    val currentUser: OnlineUserProfile? = null,
    val isSigningIn: Boolean = false,
    val requireApproval: Boolean = true,
    val publicFeed: List<OnlinePost> = emptyList(),
    val myPosts: List<OnlinePost> = emptyList(),
    val pendingPosts: List<OnlinePost> = emptyList(),
    val unhandledReports: List<OnlineReport> = emptyList(),
    val isRefreshingFeed: Boolean = false,
    val isLoadingMoreFeed: Boolean = false,
    val hasMoreFeed: Boolean = false,
    val isRefreshingMine: Boolean = false,
    val isLoadingAdmin: Boolean = false,
    val isSavingPost: Boolean = false,
    val linkCheckResult: LinkCheckResult? = null,
    val isCheckingLink: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class OnlineViewModel(
    private val repository: OnlineRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OnlineUiState(
            isConfigured = repository.isConfigured(),
            hasGoogleClientId = repository.hasGoogleWebClientId()
        )
    )
    val uiState: StateFlow<OnlineUiState> = _uiState.asStateFlow()

    private var lastPublicDoc: DocumentSnapshot? = null
    private var lastMineDoc: DocumentSnapshot? = null
    private var liveFeedJob: Job? = null
    private var hasAttemptedAutoSignIn = false

    init {
        viewModelScope.launch {
            repository.observeCachedPublicFeed()
                .catch { e -> if (e is CancellationException) throw e }
                .collect { cached ->
                    _uiState.update { it.copy(publicFeed = cached) }
                }
        }
        viewModelScope.launch {
            repository.observeCachedMyPosts()
                .catch { e -> if (e is CancellationException) throw e }
                .collect { cached ->
                    _uiState.update { it.copy(myPosts = cached) }
                }
        }
    }

    fun onScreenOpened(activityContext: Context) {
        val configured = repository.isConfigured()
        val hasWebClient = repository.hasGoogleWebClientId()
        _uiState.update { it.copy(isConfigured = configured, hasGoogleClientId = hasWebClient) }
        if (!configured) return

        // Refresh public feed immediately (Room cache already visible)
        if (_uiState.value.publicFeed.isEmpty() || lastPublicDoc == null) {
            refreshPublicFeed()
        }
        // Attach open-screen-only live listener for top 20 approved public posts
        startLiveFeedListener()

        viewModelScope.launch {
            val reqApproval = repository.fetchRequireApproval()
            _uiState.update { it.copy(requireApproval = reqApproval) }

            val existing = repository.currentUser()
            if (existing != null) {
                refreshProfileAndMine(existing)
            } else if (!hasAttemptedAutoSignIn && hasWebClient) {
                hasAttemptedAutoSignIn = true
                val signedIn = repository.attemptSilentSignIn(activityContext)
                if (signedIn != null) {
                    refreshProfileAndMine(signedIn)
                }
            }
        }
    }

    fun onScreenClosed() {
        liveFeedJob?.cancel()
        liveFeedJob = null
    }

    private fun startLiveFeedListener() {
        liveFeedJob?.cancel()
        liveFeedJob = viewModelScope.launch {
            repository.observeLivePublicTop20()
                .catch { e ->
                    if (e is CancellationException) throw e
                    _uiState.update { it.copy(errorMessage = e.message) }
                }
                .collect { liveTop ->
                    repository.cachePublicPosts(liveTop)
                }
        }
    }

    fun selectTab(tab: OnlineTab) {
        _uiState.update { it.copy(activeTab = tab, errorMessage = null) }
        when (tab) {
            OnlineTab.MY_POSTS -> {
                if (_uiState.value.currentUser != null && _uiState.value.myPosts.isEmpty()) {
                    refreshMyPosts()
                }
            }
            OnlineTab.ADMIN -> {
                if (_uiState.value.currentUser?.isAdmin == true) {
                    refreshAdminQueue()
                }
            }
            OnlineTab.FEED -> Unit
        }
    }

    fun setTypeFilter(type: OnlineMediaType?) {
        _uiState.update { it.copy(typeFilter = type) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun signInWithGoogle(activityContext: Context) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSigningIn = true, errorMessage = null) }
            val result = repository.signInWithGoogle(activityContext)
            result.onSuccess { user ->
                _uiState.update { it.copy(isSigningIn = false, statusMessage = "Signed in as ${user.displayName ?: user.email ?: "user"}") }
                refreshProfileAndMine(user)
            }.onFailure { err ->
                if (err is CancellationException) {
                    _uiState.update { it.copy(isSigningIn = false) }
                } else {
                    _uiState.update { it.copy(isSigningIn = false, errorMessage = err.message ?: "Sign-in failed.") }
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            lastMineDoc = null
            _uiState.update {
                it.copy(
                    currentUser = null,
                    myPosts = emptyList(),
                    pendingPosts = emptyList(),
                    unhandledReports = emptyList(),
                    activeTab = if (it.activeTab == OnlineTab.ADMIN) OnlineTab.FEED else it.activeTab,
                    statusMessage = "Signed out."
                )
            }
        }
    }

    private fun refreshProfileAndMine(user: com.google.firebase.auth.FirebaseUser) {
        viewModelScope.launch {
            val profile = repository.loadUserProfileAndAdminFlag(user)
            _uiState.update { it.copy(currentUser = profile) }
            refreshMyPosts()
            if (profile.isAdmin) {
                refreshAdminQueue()
            }
        }
    }

    fun refreshPublicFeed() {
        if (!_uiState.value.isConfigured) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingFeed = true, errorMessage = null) }
            repository.fetchPublicFeedPage(after = null, replaceCache = true)
                .onSuccess { page ->
                    lastPublicDoc = page.lastSnapshot
                    _uiState.update { it.copy(isRefreshingFeed = false, hasMoreFeed = page.hasMore) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isRefreshingFeed = false,
                            errorMessage = err.message ?: "Could not load online feed."
                        )
                    }
                }
        }
    }

    fun loadMorePublicFeed() {
        val state = _uiState.value
        if (!state.isConfigured || state.isLoadingMoreFeed || !state.hasMoreFeed || lastPublicDoc == null) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreFeed = true) }
            repository.fetchPublicFeedPage(after = lastPublicDoc, replaceCache = false)
                .onSuccess { page ->
                    lastPublicDoc = page.lastSnapshot
                    _uiState.update { it.copy(isLoadingMoreFeed = false, hasMoreFeed = page.hasMore) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoadingMoreFeed = false, errorMessage = err.message) }
                }
        }
    }

    fun refreshMyPosts() {
        val uid = _uiState.value.currentUser?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingMine = true, errorMessage = null) }
            repository.fetchMyPostsPage(uid = uid, after = null, replaceCache = true)
                .onSuccess { page ->
                    lastMineDoc = page.lastSnapshot
                    _uiState.update { it.copy(isRefreshingMine = false) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isRefreshingMine = false, errorMessage = err.message) }
                }
        }
    }

    fun testLink(rawUrl: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingLink = true, linkCheckResult = null) }
            val result = OnlineLinkUtils.testLink(rawUrl)
            _uiState.update { it.copy(isCheckingLink = false, linkCheckResult = result) }
        }
    }

    fun clearLinkCheck() {
        _uiState.update { it.copy(linkCheckResult = null) }
    }

    suspend fun compressThumbnail(context: Context, uri: Uri): Result<String> =
        OnlineLinkUtils.compressThumbnailToBase64(context, uri)

    fun savePost(draft: OnlinePostDraft, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingPost = true, errorMessage = null) }
            val norm = OnlineLinkUtils.normalizeLink(draft.sourceUrl)
            if (norm is LinkNormalizationResult.Rejected) {
                _uiState.update { it.copy(isSavingPost = false, errorMessage = norm.reason) }
                return@launch
            }
            val res = repository.savePost(draft, _uiState.value.requireApproval)
            res.onSuccess {
                val message = when {
                    draft.visibility.wireValue == "private" -> "Saved to your private online links."
                    _uiState.value.requireApproval -> "Submitted for review."
                    else -> "Published to Online feed."
                }
                _uiState.update { it.copy(isSavingPost = false, statusMessage = message, linkCheckResult = null) }
                refreshMyPosts()
                if (!_uiState.value.requireApproval) refreshPublicFeed()
                onSuccess()
            }.onFailure { err ->
                _uiState.update { it.copy(isSavingPost = false, errorMessage = err.message ?: "Failed to save post.") }
            }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            repository.deletePost(postId)
                .onSuccess {
                    _uiState.update { it.copy(statusMessage = "Post deleted.") }
                    refreshMyPosts()
                    refreshPublicFeed()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Could not delete post.") }
                }
        }
    }

    fun reportPost(postId: String, reason: OnlineReportReason, note: String) {
        viewModelScope.launch {
            repository.submitReport(postId, reason, note)
                .onSuccess { _uiState.update { it.copy(statusMessage = "Report submitted. Thank you.") } }
                .onFailure { err -> _uiState.update { it.copy(errorMessage = err.message ?: "Could not submit report.") } }
        }
    }

    // --- Admin ---
    fun refreshAdminQueue() {
        if (_uiState.value.currentUser?.isAdmin != true) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingAdmin = true) }
            val pending = repository.fetchPendingPosts().getOrElse { emptyList() }
            val reports = repository.fetchUnhandledReports().getOrElse { emptyList() }
            val req = repository.fetchRequireApproval()
            _uiState.update {
                it.copy(
                    isLoadingAdmin = false,
                    pendingPosts = pending,
                    unhandledReports = reports,
                    requireApproval = req
                )
            }
        }
    }

    fun initializeAdminConfig() {
        viewModelScope.launch {
            repository.seedAdminAndModerationConfig()
                .onSuccess {
                    _uiState.update { it.copy(statusMessage = "Admin & moderation config initialized.") }
                    refreshAdminQueue()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Could not initialize config.") }
                }
        }
    }

    fun setRequireApproval(enabled: Boolean) {
        viewModelScope.launch {
            repository.setRequireApproval(enabled)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            requireApproval = enabled,
                            statusMessage = if (enabled) "Approval required for public posts." else "Public posts publish immediately."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Could not update moderation setting.") }
                }
        }
    }

    fun moderatePost(postId: String, status: OnlinePostStatus) {
        viewModelScope.launch {
            repository.moderatePost(postId, status)
                .onSuccess {
                    _uiState.update { it.copy(statusMessage = "Marked as ${status.label}.") }
                    refreshAdminQueue()
                    refreshPublicFeed()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Moderation action failed.") }
                }
        }
    }

    fun handleReport(reportId: String, removePostId: String?) {
        viewModelScope.launch {
            repository.markReportHandled(reportId, removePostId)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            statusMessage = if (removePostId != null) "Post removed and report closed." else "Report dismissed."
                        )
                    }
                    refreshAdminQueue()
                    if (removePostId != null) refreshPublicFeed()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Could not update report.") }
                }
        }
    }

    fun consumeStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun consumeErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    class Factory(private val repository: OnlineRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = OnlineViewModel(repository) as T
    }
}
