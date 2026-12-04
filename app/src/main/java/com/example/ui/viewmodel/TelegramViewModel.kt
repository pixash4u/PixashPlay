package com.example.ui.viewmodel

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.PixashApplication
import com.example.data.local.TelegramChannelEntity
import com.example.data.local.TelegramMediaEntity
import com.example.data.model.MediaItemModel
import com.example.data.model.SortOption
import com.example.data.model.SortOrder
import com.example.data.model.formatDuration
import com.example.data.model.formatFileSize
import com.example.data.repository.MediaEditHelper
import com.example.data.repository.MediaRepository
import com.example.data.repository.PreferencesRepository
import com.example.data.telegram.TdApiException
import com.example.data.telegram.TelegramAuthState
import com.example.data.telegram.TelegramClientManager
import com.example.data.telegram.TelegramCredentialsStatus
import com.example.data.telegram.TelegramCredentialsStore
import com.example.data.telegram.TelegramDownloadItemState
import com.example.data.telegram.TelegramDownloadManager
import com.example.data.telegram.TelegramDownloadStatus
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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
    val mimeType: String,
    val formattedDuration: String,
    val formattedSize: String,
    val formattedDate: String,
    val thumbnailPath: String?,
    val miniThumbnailBase64: String?,
    val isDownloaded: Boolean,
    val isOfflinePinned: Boolean = false,
    val localFilePath: String? = null,
    val downloadedBytes: Long = 0L,
    val sizeBytes: Long = 0L,
    val downloadState: TelegramDownloadItemState? = null,
    val isFavorite: Boolean = false,
    val mediaModel: MediaItemModel
)

@Immutable
data class TelegramMediaDetails(
    val messageKey: String,
    val title: String,
    val fileName: String,
    val channelTitle: String,
    val isVideo: Boolean,
    val codecOrFormat: String,
    val mimeType: String,
    val formattedSize: String,
    val formattedDuration: String,
    val formattedDate: String,
    val localFilePath: String?,
    val isOfflinePinned: Boolean
)

data class TelegramPlayQueueResult(
    val isVideo: Boolean,
    val queue: List<MediaItemModel>,
    val startIndex: Int,
    val channelTitle: String
)

fun buildChannelPlayQueue(
    items: List<TelegramMediaDisplayItem>,
    startMessageKey: String? = null,
    shuffle: Boolean = false,
    channelTitle: String = "Telegram"
): TelegramPlayQueueResult? {
    if (items.isEmpty()) return null
    val anchor = if (startMessageKey != null) {
        items.firstOrNull { it.messageKey == startMessageKey } ?: items.first()
    } else {
        items.first()
    }
    val matching = items.filter { it.isVideo == anchor.isVideo }
    if (matching.isEmpty()) return null
    val queueModels = if (shuffle) {
        matching.map { it.mediaModel }.shuffled()
    } else {
        matching.map { it.mediaModel }
    }
    val startIndex = if (!shuffle && startMessageKey != null) {
        matching.indexOfFirst { it.messageKey == anchor.messageKey }.coerceAtLeast(0)
    } else {
        0
    }
    val resolvedTitle = anchor.channelTitle.ifBlank { channelTitle }
    return TelegramPlayQueueResult(
        isVideo = anchor.isVideo,
        queue = queueModels,
        startIndex = startIndex,
        channelTitle = resolvedTitle
    )
}

@Immutable
data class TelegramUiState(
    val authState: TelegramAuthState = TelegramAuthState.Idle,
    val credentialsStatus: TelegramCredentialsStatus = TelegramCredentialsStatus(),
    val selectedChatId: Long? = null,
    val selectedChannelTitle: String? = null,
    val isFoldersView: Boolean = true,
    val isDownloadsView: Boolean = false,
    val activePlayedListIsVideo: Boolean? = null,
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption.DATE,
    val sortOrder: SortOrder = SortOrder.DESC,
    val channels: List<TelegramChannelDisplayItem> = emptyList(),
    val mediaItems: List<TelegramMediaDisplayItem> = emptyList(),
    val downloadsItems: List<TelegramMediaDisplayItem> = emptyList(),
    val selectedMessageKeys: Set<String> = emptySet(),
    val activeDownloadCount: Int = 0,
    val favoriteUris: Set<String> = emptySet(),
    val playableQueue: List<MediaItemModel> = emptyList(),
    val detailsTarget: TelegramMediaDetails? = null,
    val pendingShareLink: String? = null,
    val pendingOpenLink: String? = null,
    val isSubmittingAuth: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val floodWaitSeconds: Int? = null,
    val isOffline: Boolean = false,
    val isLowStorage: Boolean = false,
    val tempStorageUsedBytes: Long = 0L,
    val streamWifiOnly: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class TelegramViewModel(
    private val appContext: Context,
    private val credentialsStore: TelegramCredentialsStore,
    private val clientManager: TelegramClientManager,
    private val repository: TelegramRepository,
    private val downloadManager: TelegramDownloadManager? =
        (appContext.applicationContext as? PixashApplication)?.telegramDownloadManager,
    private val mediaRepository: MediaRepository? =
        (appContext.applicationContext as? PixashApplication)?.mediaRepository,
    private val preferencesRepository: PreferencesRepository? =
        (appContext.applicationContext as? PixashApplication)?.preferencesRepository,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val selectedChatId = MutableStateFlow<Long?>(null)
    private val isFoldersView = MutableStateFlow(true)
    private val isDownloadsView = MutableStateFlow(false)
    private val activePlayedListIsVideo = MutableStateFlow<Boolean?>(null)
    private val isSearchActive = MutableStateFlow(false)
    private val searchQuery = MutableStateFlow("")
    private val sortOption = MutableStateFlow(SortOption.DATE)
    private val sortOrder = MutableStateFlow(SortOrder.DESC)
    private val selectedMessageKeys = MutableStateFlow<Set<String>>(emptySet())
    private val detailsTarget = MutableStateFlow<TelegramMediaDetails?>(null)
    private val pendingShareLink = MutableStateFlow<String?>(null)
    private val pendingOpenLink = MutableStateFlow<String?>(null)

    private val isSubmittingAuth = MutableStateFlow(false)
    private val isRefreshing = MutableStateFlow(false)
    private val isLoadingMore = MutableStateFlow(false)
    private val floodWaitSeconds = MutableStateFlow<Int?>(null)
    private val isOffline = MutableStateFlow(false)
    private val localErrorMessage = MutableStateFlow<String?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)

    @Volatile
    private var hasSyncedChannelsThisOpen = false

    @Volatile
    private var lastRetryAction: (suspend () -> Unit)? = null

    private val activeMediaEntitiesFlow = selectedChatId.flatMapLatest { chatId ->
        if (chatId != null) {
            repository.observeMediaForChat(chatId)
        } else {
            repository.observeAllMedia()
        }
    }

    private val offlineAndDownloadedFlow = repository.observeOfflineAndDownloaded()
    private val downloadStatesFlow = downloadManager?.downloadStates ?: MutableStateFlow(emptyMap())
    private val favoriteUrisFlow = mediaRepository?.observeFavoriteUris() ?: flowOf(emptySet())

    private data class BrowseControlState(
        val selectedChatId: Long?,
        val isFoldersView: Boolean,
        val isDownloadsView: Boolean,
        val activePlayedListIsVideo: Boolean?,
        val isSearchActive: Boolean,
        val searchQuery: String,
        val sortOption: SortOption,
        val sortOrder: SortOrder
    )

    private val browseControlFlow = combine(
        combine(
            selectedChatId,
            isFoldersView,
            isDownloadsView,
            activePlayedListIsVideo,
            isSearchActive
        ) { chatId, folders, downloads, playedListIsVideo, search ->
            BrowseFlags(chatId, folders, downloads, playedListIsVideo, search)
        },
        combine(searchQuery, sortOption, sortOrder) { query, sortOpt, sortOrd ->
            Triple(query, sortOpt, sortOrd)
        }
    ) { flags, (query, sortOpt, sortOrd) ->
        BrowseControlState(
            selectedChatId = flags.selectedChatId,
            isFoldersView = flags.isFoldersView,
            isDownloadsView = flags.isDownloadsView,
            activePlayedListIsVideo = flags.activePlayedListIsVideo,
            isSearchActive = flags.isSearchActive,
            searchQuery = query,
            sortOption = sortOpt,
            sortOrder = sortOrd
        )
    }

    private data class BrowseFlags(
        val selectedChatId: Long?,
        val isFoldersView: Boolean,
        val isDownloadsView: Boolean,
        val activePlayedListIsVideo: Boolean?,
        val isSearchActive: Boolean
    )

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

    private data class DownloadsAndInteractiveSlice(
        val offlineEntities: List<TelegramMediaEntity>,
        val downloadStates: Map<String, TelegramDownloadItemState>,
        val selectedKeys: Set<String>,
        val favoriteUris: Set<String>,
        val detailsTarget: TelegramMediaDetails?,
        val shareLink: String?,
        val openLink: String?
    )

    private val downloadsAndInteractiveFlow = combine(
        combine(offlineAndDownloadedFlow, downloadStatesFlow, selectedMessageKeys, favoriteUrisFlow) { offline, dlStates, selKeys, favs ->
            DownloadsCoreSlice(offline, dlStates, selKeys, favs)
        },
        combine(detailsTarget, pendingShareLink, pendingOpenLink) { details, share, open ->
            Triple(details, share, open)
        }
    ) { dlCore, (details, share, open) ->
        DownloadsAndInteractiveSlice(
            offlineEntities = dlCore.offline,
            downloadStates = dlCore.dlStates,
            selectedKeys = dlCore.selKeys,
            favoriteUris = dlCore.favs,
            detailsTarget = details,
            shareLink = share,
            openLink = open
        )
    }

    private data class DownloadsCoreSlice(
        val offline: List<TelegramMediaEntity>,
        val dlStates: Map<String, TelegramDownloadItemState>,
        val selKeys: Set<String>,
        val favs: Set<String>
    )

    val uiState: StateFlow<TelegramUiState> = combine(
        cacheAndAuthFlow,
        browseControlFlow,
        loadingErrorFlow,
        downloadsAndInteractiveFlow
    ) { cacheAuth, ctrl, loadErr, dlSlice ->
        val visibleChannels = sortAndFilterTelegramChannels(
            channels = cacheAuth.rawChannels,
            query = if (ctrl.selectedChatId == null && ctrl.isFoldersView && !ctrl.isDownloadsView) ctrl.searchQuery else ""
        ).map { ch -> ch.toDisplayItem() }

        val visibleMediaEntities = sortAndFilterTelegramMedia(
            items = cacheAuth.rawMedia,
            sortOption = ctrl.sortOption,
            sortOrder = ctrl.sortOrder,
            query = ctrl.searchQuery
        )
        val visibleMedia = visibleMediaEntities.map {
            it.toDisplayItem(
                dlState = dlSlice.downloadStates[it.messageKey],
                favoriteUris = dlSlice.favoriteUris
            )
        }
        val playableQueue = visibleMedia.map { it.mediaModel }

        val offlineByKey = dlSlice.offlineEntities.associateBy { it.messageKey }
        val activeMissingKeys = dlSlice.downloadStates.keys - offlineByKey.keys
        val activeFallbackEntities = if (activeMissingKeys.isNotEmpty()) {
            cacheAuth.rawMedia.filter { it.messageKey in activeMissingKeys }
        } else {
            emptyList()
        }
        val mergedDownloads = (dlSlice.offlineEntities + activeFallbackEntities)
            .distinctBy { it.messageKey }
            .filter {
                ctrl.searchQuery.isBlank() ||
                    it.title.contains(ctrl.searchQuery, ignoreCase = true) ||
                    it.fileName.contains(ctrl.searchQuery, ignoreCase = true) ||
                    it.channelTitle.contains(ctrl.searchQuery, ignoreCase = true)
            }
            .map {
                it.toDisplayItem(
                    dlState = dlSlice.downloadStates[it.messageKey],
                    favoriteUris = dlSlice.favoriteUris
                )
            }
        val activeDlCount = dlSlice.downloadStates.values.count {
            it.status == TelegramDownloadStatus.DOWNLOADING || it.status == TelegramDownloadStatus.QUEUED
        }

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
            isDownloadsView = ctrl.isDownloadsView,
            activePlayedListIsVideo = ctrl.activePlayedListIsVideo,
            isSearchActive = ctrl.isSearchActive,
            searchQuery = ctrl.searchQuery,
            sortOption = ctrl.sortOption,
            sortOrder = ctrl.sortOrder,
            channels = visibleChannels,
            mediaItems = visibleMedia,
            downloadsItems = mergedDownloads,
            selectedMessageKeys = dlSlice.selectedKeys,
            activeDownloadCount = activeDlCount,
            favoriteUris = dlSlice.favoriteUris,
            playableQueue = playableQueue,
            detailsTarget = dlSlice.detailsTarget,
            pendingShareLink = dlSlice.shareLink,
            pendingOpenLink = dlSlice.openLink,
            isSubmittingAuth = loadErr.isSubmittingAuth,
            isRefreshing = loadErr.isRefreshing,
            isLoadingMore = loadErr.isLoadingMore,
            hasMore = hasMore,
            floodWaitSeconds = loadErr.floodWaitSeconds,
            isOffline = loadErr.isOffline,
            isLowStorage = downloadManager?.isLowStorage?.value == true,
            tempStorageUsedBytes = downloadManager?.cacheUsedBytes?.value ?: 0L,
            streamWifiOnly = preferencesRepository?.preferencesFlow?.let { false } ?: false,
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
        downloadManager?.ensureObserverAttached()
        downloadManager?.refreshStorageStats()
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
        val customRetry = lastRetryAction
        if (customRetry != null && clientManager.authState.value is TelegramAuthState.Ready) {
            viewModelScope.launch {
                customRetry()
            }
            return
        }
        hasSyncedChannelsThisOpen = false
        repository.ensureLiveUpdatesAttached()
        downloadManager?.ensureObserverAttached()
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
            isDownloadsView.value = false
            activePlayedListIsVideo.value = null
            selectedMessageKeys.value = emptySet()
            repository.setActiveViewingChat(null)
            hasSyncedChannelsThisOpen = false
            downloadManager?.cleanupAllNonPinnedStreamingTempFilesAsync()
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
        isDownloadsView.value = false
        activePlayedListIsVideo.value = null
        selectedMessageKeys.value = emptySet()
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
        isDownloadsView.value = false
        activePlayedListIsVideo.value = null
        selectedMessageKeys.value = emptySet()
        val next = !isFoldersView.value
        isFoldersView.value = next
        if (!next && selectedChatId.value != null) {
            selectedChatId.value = null
            repository.setActiveViewingChat(null)
        }
    }

    fun toggleDownloadsView() {
        selectedMessageKeys.value = emptySet()
        activePlayedListIsVideo.value = null
        isDownloadsView.value = !isDownloadsView.value
    }

    fun setDownloadsView(enabled: Boolean) {
        selectedMessageKeys.value = emptySet()
        if (enabled) activePlayedListIsVideo.value = null
        isDownloadsView.value = enabled
    }

    fun openPlayedList(isVideo: Boolean?) {
        selectedMessageKeys.value = emptySet()
        if (isVideo != null) {
            isDownloadsView.value = false
            selectedChatId.value = null
            repository.setActiveViewingChat(null)
        }
        activePlayedListIsVideo.value = isVideo
    }

    fun toggleItemSelection(messageKey: String) {
        selectedMessageKeys.update { cur ->
            if (messageKey in cur) cur - messageKey else cur + messageKey
        }
    }

    fun selectAllVisible() {
        val list = if (isDownloadsView.value) uiState.value.downloadsItems else uiState.value.mediaItems
        selectedMessageKeys.value = list.map { it.messageKey }.toSet()
    }

    fun clearSelection() {
        selectedMessageKeys.value = emptySet()
    }

    fun downloadMedia(messageKey: String) {
        val mgr = downloadManager ?: return
        viewModelScope.launch {
            val action: suspend () -> Unit = {
                val entity = repository.getMediaByKey(messageKey)
                if (entity != null) {
                    mgr.startDownload(entity)
                        .onSuccess {
                            lastRetryAction = null
                            statusMessage.value = "Downloading \"${entity.title}\""
                        }
                        .onFailure { err -> handleTdError(err) }
                } else {
                    localErrorMessage.value = "File metadata unavailable. Tap Retry."
                }
            }
            lastRetryAction = action
            action()
        }
    }

    fun downloadSelected() {
        val mgr = downloadManager ?: return
        val keys = selectedMessageKeys.value.toList()
        if (keys.isEmpty()) return
        selectedMessageKeys.value = emptySet()
        viewModelScope.launch {
            val action: suspend () -> Unit = {
                val entities = keys.mapNotNull { repository.getMediaByKey(it) }
                if (entities.isNotEmpty()) {
                    mgr.startDownloads(entities)
                        .onSuccess { count ->
                            lastRetryAction = null
                            statusMessage.value = "Queued $count file(s) for offline download"
                        }
                        .onFailure { err -> handleTdError(err) }
                }
            }
            lastRetryAction = action
            action()
        }
    }

    fun pauseDownload(messageKey: String) {
        val mgr = downloadManager ?: return
        viewModelScope.launch {
            mgr.pauseDownload(messageKey)
        }
    }

    fun resumeDownload(messageKey: String) {
        val mgr = downloadManager ?: return
        viewModelScope.launch {
            val action: suspend () -> Unit = {
                mgr.resumeDownload(messageKey)
                    .onSuccess { lastRetryAction = null }
                    .onFailure { err -> handleTdError(err) }
            }
            lastRetryAction = action
            action()
        }
    }

    fun cancelDownload(messageKey: String) {
        val mgr = downloadManager ?: return
        viewModelScope.launch {
            mgr.cancelDownload(messageKey)
            statusMessage.value = "Download cancelled"
        }
    }

    fun removeDownload(messageKey: String) {
        val mgr = downloadManager ?: return
        viewModelScope.launch {
            mgr.removeDownload(messageKey)
            statusMessage.value = "Removed offline download"
        }
    }

    fun saveToDevice(messageKey: String) {
        val mgr = downloadManager ?: return
        viewModelScope.launch {
            val entity = repository.getMediaByKey(messageKey)
            if (entity == null) {
                localErrorMessage.value = "Media record not found."
                return@launch
            }
            mgr.saveToDevice(entity)
                .onSuccess { savedName ->
                    statusMessage.value = "Saved \"$savedName\" to device storage"
                }
                .onFailure { err ->
                    localErrorMessage.value = err.message ?: "Failed to save file to device."
                }
        }
    }

    fun toggleFavorite(item: TelegramMediaDisplayItem) {
        val repo = mediaRepository ?: return
        val wasFavorite = item.isFavorite
        viewModelScope.launch {
            repo.toggleFavorite(item.mediaModel)
            statusMessage.value = if (!wasFavorite) "Added to Favorites" else "Removed from Favorites"
        }
    }

    fun showDetails(item: TelegramMediaDisplayItem) {
        val codecOrFormat = MediaEditHelper.friendlyCodecLabel(item.mimeType)
            .ifBlank { item.typeLabel }
        detailsTarget.value = TelegramMediaDetails(
            messageKey = item.messageKey,
            title = item.title,
            fileName = item.fileName,
            channelTitle = item.channelTitle.ifBlank { "Telegram" },
            isVideo = item.isVideo,
            codecOrFormat = codecOrFormat,
            mimeType = item.mimeType,
            formattedSize = item.formattedSize,
            formattedDuration = item.formattedDuration.ifBlank { "Unknown" },
            formattedDate = item.formattedDate.ifBlank { "Unknown" },
            localFilePath = item.localFilePath,
            isOfflinePinned = item.isOfflinePinned
        )
    }

    fun dismissDetails() {
        detailsTarget.value = null
    }

    fun requestShareLink(chatId: Long, messageId: Long) {
        viewModelScope.launch {
            val action: suspend () -> Unit = {
                repository.getMessageLink(chatId, messageId)
                    .onSuccess { link ->
                        lastRetryAction = null
                        pendingShareLink.value = link
                    }
                    .onFailure { err ->
                        handleTdError(err)
                    }
            }
            lastRetryAction = action
            action()
        }
    }

    fun consumePendingShareLink() {
        pendingShareLink.value = null
    }

    fun requestOpenInTelegram(chatId: Long, messageId: Long) {
        viewModelScope.launch {
            val action: suspend () -> Unit = {
                repository.getMessageLink(chatId, messageId)
                    .onSuccess { link ->
                        lastRetryAction = null
                        pendingOpenLink.value = link
                    }
                    .onFailure { err ->
                        handleTdError(err)
                    }
            }
            lastRetryAction = action
            action()
        }
    }

    fun consumePendingOpenLink() {
        pendingOpenLink.value = null
    }

    fun buildPlayQueueFor(
        item: TelegramMediaDisplayItem? = null,
        shuffle: Boolean = false
    ): TelegramPlayQueueResult? {
        val list = if (uiState.value.isDownloadsView) uiState.value.downloadsItems else uiState.value.mediaItems
        return buildChannelPlayQueue(
            items = list,
            startMessageKey = item?.messageKey,
            shuffle = shuffle,
            channelTitle = uiState.value.selectedChannelTitle ?: "Telegram"
        )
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
                val action: suspend () -> Unit = { loadInitialChannelPage(chatId, reset = true) }
                lastRetryAction = action
                action()
            }
        } else {
            viewModelScope.launch {
                val action: suspend () -> Unit = { refreshChannelsInternal(silentIfCached = false) }
                lastRetryAction = action
                action()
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
            val action: suspend () -> Unit = {
                isLoadingMore.value = true
                repository.loadMediaPage(chatId = chatId, query = "", reset = false)
                    .onSuccess {
                        isOffline.value = false
                        floodWaitSeconds.value = null
                        lastRetryAction = null
                    }
                    .onFailure { err ->
                        handleTdError(err)
                    }
                isLoadingMore.value = false
            }
            lastRetryAction = action
            action()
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
                lastRetryAction = null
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
                lastRetryAction = null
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

    private fun TelegramMediaEntity.toDisplayItem(
        dlState: TelegramDownloadItemState?,
        favoriteUris: Set<String>
    ): TelegramMediaDisplayItem {
        val ext = fileName.substringAfterLast('.', "").uppercase().takeIf { it.length in 2..5 }
        val typeLabel = ext ?: if (isVideo) "VIDEO" else "AUDIO"
        val dur = if (durationSec > 0) formatDuration(durationSec.toLong() * 1000L) else ""
        val model = telegramMediaToModel(this)
        val completedPath = dlState?.localFilePath?.takeIf { dlState.status == TelegramDownloadStatus.COMPLETED }
            ?: localFilePath
        val resolvedModel = if (!completedPath.isNullOrBlank() && resolvedPathDiffers(model.filePath, completedPath)) {
            model.copy(filePath = completedPath)
        } else {
            model
        }
        val effectiveDownloaded = isDownloaded || dlState?.status == TelegramDownloadStatus.COMPLETED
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
            mimeType = mimeType,
            formattedDuration = dur,
            formattedSize = formatFileSize(sizeBytes),
            formattedDate = formatTelegramDate(dateSec),
            thumbnailPath = thumbnailPath,
            miniThumbnailBase64 = miniThumbnailBase64,
            isDownloaded = effectiveDownloaded,
            isOfflinePinned = isOfflinePinned || (dlState?.isOfflinePinned == true),
            localFilePath = completedPath,
            downloadedBytes = maxOf(downloadedBytes, dlState?.downloadedBytes ?: 0L),
            sizeBytes = sizeBytes,
            downloadState = dlState,
            isFavorite = resolvedModel.uri in favoriteUris,
            mediaModel = resolvedModel
        )
    }

    private fun resolvedPathDiffers(existing: String, candidate: String): Boolean =
        existing != candidate

    class Factory(
        private val appContext: Context,
        private val credentialsStore: TelegramCredentialsStore,
        private val clientManager: TelegramClientManager,
        private val repository: TelegramRepository,
        private val downloadManager: TelegramDownloadManager? =
            (appContext.applicationContext as? PixashApplication)?.telegramDownloadManager,
        private val mediaRepository: MediaRepository? =
            (appContext.applicationContext as? PixashApplication)?.mediaRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TelegramViewModel(
                appContext = appContext,
                credentialsStore = credentialsStore,
                clientManager = clientManager,
                repository = repository,
                downloadManager = downloadManager,
                mediaRepository = mediaRepository
            ) as T
        }
    }
}
