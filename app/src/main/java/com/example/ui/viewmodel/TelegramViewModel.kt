package com.example.ui.viewmodel

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.TelegramChannelEntity
import com.example.data.local.TelegramMediaEntity
import com.example.data.model.MediaItemModel
import com.example.data.model.SortOption
import com.example.data.model.SortOrder
import com.example.data.model.formatDuration
import com.example.data.model.formatFileSize
import com.example.data.telegram.TdApiException
import com.example.data.telegram.TelegramAuthState
import com.example.data.telegram.TelegramClientManager
import com.example.data.telegram.TelegramCredentialsStatus
import com.example.data.telegram.TelegramCredentialsStore
import com.example.data.telegram.TelegramRepository
import com.example.data.telegram.formatTelegramDate
import com.example.data.telegram.sortAndFilterTelegramChannels
import com.example.data.telegram.sortAndFilterTelegramMedia
import com.example.data.telegram.telegramMediaToModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class TelegramChannelDisplayItem(
    val chatId: Long,
    val title: String,
    val chatType: String,
    val typeBadge: String,
    val isPinned: Boolean,
    val avatarLocalPath: String?,
    val newFilesCount: Int,
    val hasUnseen: Boolean,
    val mediaCountCached: Int,
    val lastMediaTitle: String?,
    val formattedDate: String
)

@Immutable
data class TelegramMediaDisplayItem(
    val messageKey: String,
    val chatId: Long,
    val messageId: Long,
    val title: String,
    val caption: String,
    val fileName: String,
    val channelTitle: String,
    val isVideo: Boolean,
    val typeLabel: String,
    val formattedDuration: String,
    val formattedSize: String,
    val formattedDate: String,
    val thumbnailPath: String?,
    val miniThumbnailBase64: String?,
    val isDownloaded: Boolean,
    val mediaModel: MediaItemModel
)

@Immutable
data class TelegramUiState(
    val authState: TelegramAuthState = TelegramAuthState.Idle,
    val credentialsStatus: TelegramCredentialsStatus = TelegramCredentialsStatus(),
    val selectedChatId: Long? = null,
    val selectedChannelTitle: String? = null,
    val isFoldersView: Boolean = true,
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption.DATE,
    val sortOrder: SortOrder = SortOrder.DESC,
    val channels: List<TelegramChannelDisplayItem> = emptyList(),
    val mediaItems: List<TelegramMediaDisplayItem> = emptyList(),
    val playableQueue: List<MediaItemModel> = emptyList(),
    val isSubmittingAuth: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val floodWaitSeconds: Int? = null,
    val isOffline: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class TelegramViewModel(
    private val appContext: Context,
    private val credentialsStore: TelegramCredentialsStore,
    private val clientManager: TelegramClientManager,
    private val repository: TelegramRepository,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val selectedChatId = MutableStateFlow<Long?>(null)
    private val isFoldersView = MutableStateFlow(true)
    private val isSearchActive = MutableStateFlow(false)
    private val searchQuery = MutableStateFlow("")
    private val sortOption = MutableStateFlow(SortOption.DATE)
    private val sortOrder = MutableStateFlow(SortOrder.DESC)
    private val isSubmittingAuth = MutableStateFlow(false)
    private val isRefreshing = MutableStateFlow(false)
    private val isLoadingMore = MutableStateFlow(false)
    private val floodWaitSeconds = MutableStateFlow<Int?>(null)
    private val isOffline = MutableStateFlow(false)
    private val localErrorMessage = MutableStateFlow<String?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)

    @Volatile
    private var hasSyncedChannelsThisOpen = false

    private val activeMediaEntitiesFlow = selectedChatId.flatMapLatest { chatId ->
        if (chatId != null) {
            repository.observeMediaForChat(chatId)
        } else {
            repository.observeAllMedia()
        }
    }

    private data class BrowseControlState(
        val selectedChatId: Long?,
        val isFoldersView: Boolean,
        val isSearchActive: Boolean,
        val searchQuery: String,
        val sortOption: SortOption,
        val sortOrder: SortOrder
    )

    private val browseControlFlow = combine(
        combine(selectedChatId, isFoldersView, isSearchActive) { chatId, folders, search ->
            Triple(chatId, folders, search)
        },
        combine(searchQuery, sortOption, sortOrder) { query, sortOpt, sortOrd ->
            Triple(query, sortOpt, sortOrd)
        }
    ) { (chatId, folders, search), (query, sortOpt, sortOrd) ->
        BrowseControlState(
            selectedChatId = chatId,
            isFoldersView = folders,
            isSearchActive = search,
            searchQuery = query,
            sortOption = sortOpt,
            sortOrder = sortOrd
        )
    }

    private data class LoadingAndErrorState(
        val isSubmittingAuth: Boolean,
        val isRefreshing: Boolean,
        val isLoadingMore: Boolean,
        val floodWaitSeconds: Int?,
        val isOffline: Boolean,
        val localError: String?,
        val managerError: String?,
        val status: String?
    )

    private val loadingErrorFlow = combine(
        combine(isSubmittingAuth, isRefreshing, isLoadingMore, floodWaitSeconds) { sub, ref, more, fw ->
            LoadingFlagsSlice(sub, ref, more, fw)
        },
        combine(isOffline, localErrorMessage, clientManager.lastError, statusMessage) { off, locErr, mgrErr, st ->
            ErrorStatusSlice(off, locErr, mgrErr, st)
        }
    ) { flags, errs ->
        LoadingAndErrorState(
            isSubmittingAuth = flags.isSubmittingAuth,
            isRefreshing = flags.isRefreshing,
            isLoadingMore = flags.isLoadingMore,
            floodWaitSeconds = flags.floodWaitSeconds,
            isOffline = errs.isOffline,
            localError = errs.localError,
            managerError = errs.managerError,
            status = errs.status
        )
    }

    private data class LoadingFlagsSlice(
        val isSubmittingAuth: Boolean,
        val isRefreshing: Boolean,
        val isLoadingMore: Boolean,
        val floodWaitSeconds: Int?
    )

    private data class ErrorStatusSlice(
        val isOffline: Boolean,
        val localError: String?,
        val managerError: String?,
        val status: String?
    )

    private data class CacheAndAuthSlice(
        val authState: TelegramAuthState,
        val credsStatus: TelegramCredentialsStatus,
        val rawChannels: List<TelegramChannelEntity>,
        val rawMedia: List<TelegramMediaEntity>,
        val hasMoreMap: Map<Long, Boolean>
    )

    private val cacheAndAuthFlow = combine(
        clientManager.authState,
        credentialsStore.statusFlow,
        repository.observeChannels(),
        activeMediaEntitiesFlow,
        repository.hasMoreByChatFlow
    ) { auth, creds, channels, media, hasMoreMap ->
        CacheAndAuthSlice(
            authState = auth,
            credsStatus = creds,
            rawChannels = channels,
            rawMedia = media,
            hasMoreMap = hasMoreMap
        )
    }

    val uiState: StateFlow<TelegramUiState> = combine(
        cacheAndAuthFlow,
        browseControlFlow,
        loadingErrorFlow
    ) { cacheAuth, ctrl, loadErr ->
        val visibleChannels = sortAndFilterTelegramChannels(
            channels = cacheAuth.rawChannels,
            query = if (ctrl.selectedChatId == null && ctrl.isFoldersView) ctrl.searchQuery else ""
        ).map { ch -> ch.toDisplayItem() }

        val visibleMediaEntities = sortAndFilterTelegramMedia(
            items = cacheAuth.rawMedia,
            sortOption = ctrl.sortOption,
            sortOrder = ctrl.sortOrder,
            query = ctrl.searchQuery
        )
        val visibleMedia = visibleMediaEntities.map { it.toDisplayItem() }
        val playableQueue = visibleMedia.map { it.mediaModel }

        val selectedTitle = ctrl.selectedChatId?.let { id ->
            cacheAuth.rawChannels.firstOrNull { it.chatId == id }?.title ?: "Channel"
        }
        val hasMore = ctrl.selectedChatId?.let { id ->
            cacheAuth.hasMoreMap[id] ?: true
        } ?: false

        TelegramUiState(
            authState = cacheAuth.authState,
            credentialsStatus = cacheAuth.credsStatus,
            selectedChatId = ctrl.selectedChatId,
            selectedChannelTitle = selectedTitle,
            isFoldersView = ctrl.isFoldersView,
            isSearchActive = ctrl.isSearchActive,
            searchQuery = ctrl.searchQuery,
            sortOption = ctrl.sortOption,
            sortOrder = ctrl.sortOrder,
            channels = visibleChannels,
            mediaItems = visibleMedia,
            playableQueue = playableQueue,
            isSubmittingAuth = loadErr.isSubmittingAuth,
            isRefreshing = loadErr.isRefreshing,
            isLoadingMore = loadErr.isLoadingMore,
            hasMore = hasMore,
            floodWaitSeconds = loadErr.floodWaitSeconds,
            isOffline = loadErr.isOffline,
            errorMessage = loadErr.localError ?: loadErr.managerError,
            statusMessage = loadErr.status
        )
    }
        .flowOn(defaultDispatcher)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = TelegramUiState(
                authState = clientManager.authState.value,
                credentialsStatus = credentialsStore.statusFlow.value
            )
        )

    init {
        clientManager.acquireUi()
        repository.ensureLiveUpdatesAttached()
        clientManager.ensureStarted()

        viewModelScope.launch {
            clientManager.authState.collect { auth ->
                isSubmittingAuth.value = false
                if (auth is TelegramAuthState.Ready && !hasSyncedChannelsThisOpen) {
                    hasSyncedChannelsThisOpen = true
                    refreshChannelsInternal(silentIfCached = true)
                }
            }
        }
    }

    override fun onCleared() {
        repository.setActiveViewingChat(null)
        clientManager.releaseUi()
        super.onCleared()
    }

    fun retryConnect() {
        localErrorMessage.value = null
        clientManager.clearError()
        isOffline.value = false
        floodWaitSeconds.value = null
        hasSyncedChannelsThisOpen = false
        repository.ensureLiveUpdatesAttached()
        if (clientManager.ensureStarted() && clientManager.authState.value is TelegramAuthState.Ready) {
            hasSyncedChannelsThisOpen = true
            refreshCurrent()
        }
    }

    fun submitPhoneNumber(phone: String) {
        viewModelScope.launch {
            localErrorMessage.value = null
            clientManager.clearError()
            isSubmittingAuth.value = true
            clientManager.submitPhoneNumber(phone)
                .onFailure { err ->
                    isSubmittingAuth.value = false
                    handleTdError(err)
                }
        }
    }

    fun submitAuthCode(code: String) {
        viewModelScope.launch {
            localErrorMessage.value = null
            clientManager.clearError()
            isSubmittingAuth.value = true
            clientManager.submitAuthCode(code)
                .onFailure { err ->
                    isSubmittingAuth.value = false
                    handleTdError(err)
                }
        }
    }

    fun submitPassword(password: String) {
        viewModelScope.launch {
            localErrorMessage.value = null
            clientManager.clearError()
            isSubmittingAuth.value = true
            clientManager.submitPassword(password)
                .onFailure { err ->
                    isSubmittingAuth.value = false
                    handleTdError(err)
                }
        }
    }

    fun logOut() {
        viewModelScope.launch {
            localErrorMessage.value = null
            clientManager.clearError()
            isSubmittingAuth.value = true
            selectedChatId.value = null
            repository.setActiveViewingChat(null)
            hasSyncedChannelsThisOpen = false
            clientManager.logOut()
                .onSuccess {
                    repository.clearAllCacheOnLogout()
                    statusMessage.value = "Logged out of Telegram"
                }
                .onFailure { err ->
                    handleTdError(err)
                }
            isSubmittingAuth.value = false
        }
    }

    fun selectChannel(chatId: Long?) {
        selectedChatId.value = chatId
        repository.setActiveViewingChat(chatId)
        if (chatId != null) {
            viewModelScope.launch {
                repository.markChannelSeen(chatId)
                if (clientManager.authState.value is TelegramAuthState.Ready) {
                    loadInitialChannelPage(chatId, reset = true)
                }
            }
        }
    }

    fun togglePinChannel(chatId: Long) {
        viewModelScope.launch {
            repository.toggleChannelPinned(chatId)
        }
    }

    fun toggleFoldersView() {
        val next = !isFoldersView.value
        isFoldersView.value = next
        if (!next && selectedChatId.value != null) {
            selectedChatId.value = null
            repository.setActiveViewingChat(null)
        }
    }

    fun setSearchActive(active: Boolean) {
        isSearchActive.value = active
        if (!active) searchQuery.value = ""
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setSort(option: SortOption, order: SortOrder) {
        sortOption.value = option
        sortOrder.value = order
    }

    fun refreshCurrent() {
        val chatId = selectedChatId.value
        if (chatId != null) {
            viewModelScope.launch {
                loadInitialChannelPage(chatId, reset = true)
            }
        } else {
            viewModelScope.launch {
                refreshChannelsInternal(silentIfCached = false)
            }
        }
    }

    fun loadNextPage() {
        val chatId = selectedChatId.value ?: return
        if (isLoadingMore.value || isRefreshing.value) return
        if (clientManager.authState.value !is TelegramAuthState.Ready) return
        val hasMore = repository.hasMoreByChatFlow.value[chatId] ?: true
        if (!hasMore) return

        viewModelScope.launch {
            isLoadingMore.value = true
            repository.loadMediaPage(chatId = chatId, query = "", reset = false)
                .onSuccess {
                    isOffline.value = false
                    floodWaitSeconds.value = null
                }
                .onFailure { err ->
                    handleTdError(err)
                }
            isLoadingMore.value = false
        }
    }

    fun clearError() {
        localErrorMessage.value = null
        clientManager.clearError()
    }

    fun clearStatus() {
        statusMessage.value = null
    }

    private suspend fun refreshChannelsInternal(silentIfCached: Boolean) {
        if (isRefreshing.value) return
        if (!silentIfCached || uiState.value.channels.isEmpty()) {
            isRefreshing.value = true
        }
        repository.refreshChannels()
            .onSuccess {
                isOffline.value = false
                floodWaitSeconds.value = null
            }
            .onFailure { err ->
                handleTdError(err)
            }
        isRefreshing.value = false
    }

    private suspend fun loadInitialChannelPage(chatId: Long, reset: Boolean) {
        if (isRefreshing.value) return
        isRefreshing.value = true
        repository.loadMediaPage(chatId = chatId, query = "", reset = reset)
            .onSuccess {
                isOffline.value = false
                floodWaitSeconds.value = null
            }
            .onFailure { err ->
                handleTdError(err)
            }
        isRefreshing.value = false
    }

    private fun handleTdError(err: Throwable) {
        if (err is TdApiException) {
            if (err.floodWaitSeconds != null) {
                floodWaitSeconds.value = err.floodWaitSeconds
            }
            if (err.isNetworkError) {
                isOffline.value = true
            }
        }
        localErrorMessage.value = err.message ?: "Telegram error occurred."
    }

    private fun TelegramChannelEntity.toDisplayItem(): TelegramChannelDisplayItem {
        val typeBadge = when (chatType) {
            "SAVED" -> "Saved"
            "GROUP" -> "Group"
            else -> "Channel"
        }
        return TelegramChannelDisplayItem(
            chatId = chatId,
            title = title,
            chatType = chatType,
            typeBadge = typeBadge,
            isPinned = isPinned || isFavorite,
            avatarLocalPath = avatarLocalPath,
            newFilesCount = newFilesCount,
            hasUnseen = hasUnseen && newFilesCount > 0,
            mediaCountCached = mediaCountCached,
            lastMediaTitle = lastMediaTitle,
            formattedDate = formatTelegramDate(lastMessageDateSec)
        )
    }

    private fun TelegramMediaEntity.toDisplayItem(): TelegramMediaDisplayItem {
        val ext = fileName.substringAfterLast('.', "").uppercase().takeIf { it.length in 2..5 }
        val typeLabel = ext ?: if (isVideo) "VIDEO" else "AUDIO"
        val dur = if (durationSec > 0) formatDuration(durationSec.toLong() * 1000L) else ""
        return TelegramMediaDisplayItem(
            messageKey = messageKey,
            chatId = chatId,
            messageId = messageId,
            title = title,
            caption = caption,
            fileName = fileName,
            channelTitle = channelTitle,
            isVideo = isVideo,
            typeLabel = typeLabel,
            formattedDuration = dur,
            formattedSize = formatFileSize(sizeBytes),
            formattedDate = formatTelegramDate(dateSec),
            thumbnailPath = thumbnailPath,
            miniThumbnailBase64 = miniThumbnailBase64,
            isDownloaded = isDownloaded,
            mediaModel = telegramMediaToModel(this)
        )
    }

    class Factory(
        private val appContext: Context,
        private val credentialsStore: TelegramCredentialsStore,
        private val clientManager: TelegramClientManager,
        private val repository: TelegramRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TelegramViewModel(
                appContext = appContext,
                credentialsStore = credentialsStore,
                clientManager = clientManager,
                repository = repository
            ) as T
        }
    }
}
