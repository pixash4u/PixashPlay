package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import com.example.R
import com.example.data.model.MediaItemModel
import com.example.data.model.SortOption
import com.example.data.model.SortOrder
import com.example.data.telegram.TelegramAuthState
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.PixashCyan
import com.example.ui.theme.PixashElectricBlue
import com.example.ui.viewmodel.TelegramChannelDisplayItem
import com.example.ui.viewmodel.TelegramMediaDisplayItem
import com.example.ui.viewmodel.TelegramUiState
import kotlinx.coroutines.flow.distinctUntilChanged
import java.io.File

@Composable
fun TelegramScreen(
    uiState: TelegramUiState,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetryConnect: () -> Unit,
    onSubmitPhone: (String) -> Unit,
    onSubmitCode: (String) -> Unit,
    onSubmitPassword: (String) -> Unit,
    onLogOut: () -> Unit,
    onSelectChannel: (Long?) -> Unit,
    onTogglePinChannel: (Long) -> Unit,
    onToggleFoldersView: () -> Unit,
    onToggleSearch: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectSort: (SortOption, SortOrder) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onPlayVideo: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onPlayAudio: (List<MediaItemModel>, Int) -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current

    BackHandler {
        if (uiState.selectedChatId != null) {
            onSelectChannel(null)
        } else {
            onBack()
        }
    }

    var showSortMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    val hasCachedLibrary = uiState.channels.isNotEmpty() || uiState.mediaItems.isNotEmpty()
    val showLibraryBody = when (uiState.authState) {
        is TelegramAuthState.Ready -> true
        is TelegramAuthState.Connecting,
        is TelegramAuthState.Idle -> hasCachedLibrary
        else -> false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(glass.backgroundTop)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 900.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassIconButton(
                    onClick = {
                        if (uiState.selectedChatId != null) onSelectChannel(null) else onBack()
                    },
                    size = 48.dp,
                    modifier = Modifier.testTag("telegram_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = glass.textPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    val headerTitle = when {
                        uiState.selectedChatId != null -> uiState.selectedChannelTitle ?: "Channel"
                        else -> stringResource(R.string.telegram_title)
                    }
                    val headerSubtitle = when (val auth = uiState.authState) {
                        is TelegramAuthState.NeedsApiCredentials -> "API setup required"
                        is TelegramAuthState.WaitPhoneNumber -> "Sign in with phone"
                        is TelegramAuthState.WaitCode -> "Enter verification code"
                        is TelegramAuthState.WaitPassword -> "Two-step verification"
                        is TelegramAuthState.LoggingOut -> "Logging out…"
                        is TelegramAuthState.Ready -> {
                            val namePart = auth.displayName.takeIf { it.isNotBlank() } ?: "Connected"
                            if (uiState.selectedChatId != null) {
                                "${uiState.mediaItems.size} media files"
                            } else if (uiState.isFoldersView) {
                                "$namePart • ${uiState.channels.size} folders"
                            } else {
                                "$namePart • ${uiState.mediaItems.size} files"
                            }
                        }
                        else -> if (hasCachedLibrary) "Cached offline library" else "Connecting…"
                    }
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = headerSubtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (showLibraryBody) {
                    LiquidGlassIconButton(
                        onClick = { onToggleSearch(!uiState.isSearchActive) },
                        size = 48.dp,
                        highlighted = uiState.isSearchActive,
                        modifier = Modifier.testTag("telegram_search_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isSearchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Search Telegram",
                            tint = if (uiState.isSearchActive) glass.onSelectedContainer else glass.textPrimary
                        )
                    }

                    if (uiState.selectedChatId == null) {
                        LiquidGlassIconButton(
                            onClick = onToggleFoldersView,
                            size = 48.dp,
                            highlighted = !uiState.isFoldersView,
                            modifier = Modifier.testTag("telegram_view_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (uiState.isFoldersView) {
                                    Icons.AutoMirrored.Rounded.ViewList
                                } else {
                                    Icons.Rounded.Folder
                                },
                                contentDescription = if (uiState.isFoldersView) {
                                    "Switch to flat media list"
                                } else {
                                    "Switch to channel folders"
                                },
                                tint = if (!uiState.isFoldersView) glass.onSelectedContainer else glass.textPrimary
                            )
                        }
                    }

                    if (uiState.selectedChatId != null || !uiState.isFoldersView) {
                        Box {
                            LiquidGlassIconButton(
                                onClick = { showSortMenu = true },
                                size = 48.dp,
                                modifier = Modifier.testTag("telegram_sort_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = "Sort Telegram media",
                                    tint = glass.textPrimary
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                containerColor = glass.cardColor,
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                listOf(
                                    Triple("Newest first", SortOption.DATE, SortOrder.DESC),
                                    Triple("Oldest first", SortOption.DATE, SortOrder.ASC),
                                    Triple("Name (A–Z)", SortOption.NAME, SortOrder.ASC),
                                    Triple("Size (Largest)", SortOption.SIZE, SortOrder.DESC)
                                ).forEach { (label, opt, ord) ->
                                    val selected = uiState.sortOption == opt && uiState.sortOrder == ord
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = label,
                                                color = if (selected) glass.folderTintIcon else glass.textPrimary,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            showSortMenu = false
                                            onSelectSort(opt, ord)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Box {
                        LiquidGlassIconButton(
                            onClick = { showOverflowMenu = true },
                            size = 48.dp,
                            modifier = Modifier.testTag("telegram_more_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Telegram options",
                                tint = glass.textPrimary
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            containerColor = glass.cardColor,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Refresh", color = glass.textPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = glass.textPrimary)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onRefresh()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Telegram Settings", color = glass.textPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Settings, contentDescription = null, tint = glass.textPrimary)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenSettings()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.telegram_logout), color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onLogOut()
                                }
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showLibraryBody && uiState.isSearchActive) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = if (uiState.selectedChatId == null && uiState.isFoldersView) {
                                "Search channels & folders…"
                            } else {
                                "Search videos, audio, captions…"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = glass.folderTintIcon,
                        unfocusedBorderColor = glass.dividerColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .testTag("telegram_search_input")
                )
            }
        }

        // Offline / error banner when showing cached or live UI
        val activeError = uiState.errorMessage
        if (!activeError.isNullOrBlank() && showLibraryBody) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 900.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = PixashCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = activeError,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRetryConnect) {
                        Text("Retry", color = glass.folderTintIcon)
                    }
                    IconButton(onClick = onDismissError, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss error", tint = glass.textSecondary)
                    }
                }
            }
        }

        // Body content
        Box(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 900.dp)
                .align(Alignment.CenterHorizontally)
                .fillMaxWidth()
        ) {
            when {
                uiState.authState is TelegramAuthState.NeedsApiCredentials -> {
                    NeedsApiCredentialsCard(
                        onOpenSettings = onOpenSettings,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp)
                    )
                }

                uiState.authState is TelegramAuthState.WaitPhoneNumber ||
                    uiState.authState is TelegramAuthState.WaitCode ||
                    uiState.authState is TelegramAuthState.WaitPassword -> {
                    TelegramLoginContent(
                        authState = uiState.authState,
                        isLoading = uiState.isSubmittingAuth,
                        errorMessage = uiState.errorMessage,
                        onSubmitPhone = onSubmitPhone,
                        onSubmitCode = onSubmitCode,
                        onSubmitPassword = onSubmitPassword,
                        onOpenSettings = onOpenSettings,
                        onLogOut = onLogOut
                    )
                }

                uiState.authState is TelegramAuthState.LoggingOut || (!showLibraryBody) -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = glass.folderTintIcon)
                        Text(
                            text = if (uiState.authState is TelegramAuthState.LoggingOut) {
                                "Logging out of Telegram…"
                            } else {
                                "Connecting to Telegram…"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textSecondary
                        )
                        if (!activeError.isNullOrBlank()) {
                            Text(
                                text = activeError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                            LiquidGlassPill(
                                selected = true,
                                onClick = onRetryConnect,
                                modifier = Modifier.height(44.dp)
                            ) {
                                Text(
                                    text = "Retry Connection",
                                    color = glass.onSelectedContainer,
                                    modifier = Modifier.padding(horizontal = 18.dp)
                                )
                            }
                        }
                    }
                }

                uiState.selectedChatId == null && uiState.isFoldersView -> {
                    TelegramChannelsList(
                        channels = uiState.channels,
                        isRefreshing = uiState.isRefreshing,
                        onSelectChannel = { onSelectChannel(it.chatId) },
                        onTogglePin = { onTogglePinChannel(it.chatId) },
                        onRefresh = onRefresh
                    )
                }

                else -> {
                    TelegramMediaList(
                        items = uiState.mediaItems,
                        playableQueue = uiState.playableQueue,
                        isChannelSelected = uiState.selectedChatId != null,
                        isRefreshing = uiState.isRefreshing,
                        isLoadingMore = uiState.isLoadingMore,
                        hasMore = uiState.hasMore,
                        onLoadMore = onLoadMore,
                        onRefresh = onRefresh,
                        onPlayVideo = onPlayVideo,
                        onPlayAudio = onPlayAudio
                    )
                }
            }
        }
    }
}

@Composable
private fun NeedsApiCredentialsCard(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(24.dp),
        elevated = true,
        modifier = modifier
            .fillMaxWidth()
            .testTag("telegram_needs_credentials_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(glass.folderTintBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = glass.folderTintIcon,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = "Connect Your Telegram Account",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Enter your personal api_id and api_hash in Settings > Telegram. Credentials stay encrypted on this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.telegram_api_help),
                style = MaterialTheme.typography.labelLarge,
                color = PixashCyan,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            LiquidGlassPill(
                selected = true,
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("telegram_open_settings_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = glass.onSelectedContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Open Settings > Telegram",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.onSelectedContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun TelegramLoginContent(
    authState: TelegramAuthState,
    isLoading: Boolean,
    errorMessage: String?,
    onSubmitPhone: (String) -> Unit,
    onSubmitCode: (String) -> Unit,
    onSubmitPassword: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onLogOut: () -> Unit
) {
    val glass = LocalPixashColors.current
    var phoneInput by rememberSaveable { mutableStateOf("") }
    var codeInput by rememberSaveable { mutableStateOf("") }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(24.dp),
            elevated = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val (icon, title, subtitle) = when (authState) {
                    is TelegramAuthState.WaitPhoneNumber -> Triple(
                        Icons.Rounded.Phone,
                        "Sign in with Phone Number",
                        "Include your country code (for example +1 555 123 4567)."
                    )
                    is TelegramAuthState.WaitCode -> Triple(
                        Icons.Rounded.Send,
                        "Verification Code",
                        authState.hint.ifBlank { "Enter the code Telegram sent to your device." }
                    )
                    is TelegramAuthState.WaitPassword -> Triple(
                        Icons.Rounded.Lock,
                        "Two-Step Verification",
                        if (authState.passwordHint.isNotBlank()) {
                            "Hint: ${authState.passwordHint}"
                        } else {
                            "Enter your Telegram cloud password."
                        }
                    )
                    else -> Triple(Icons.Rounded.Phone, "Telegram", "")
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(glass.folderTintBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = glass.folderTintIcon,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                            .padding(10.dp)
                    )
                }

                when (authState) {
                    is TelegramAuthState.WaitPhoneNumber -> {
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { phoneInput = it },
                            label = { Text("Phone number") },
                            placeholder = { Text("+1234567890") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { if (!isLoading) onSubmitPhone(phoneInput) }
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("telegram_phone_input")
                        )
                        LiquidGlassPill(
                            selected = true,
                            onClick = { if (!isLoading) onSubmitPhone(phoneInput) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("telegram_submit_phone_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    color = glass.onSelectedContainer,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = "Continue",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.onSelectedContainer
                                )
                            }
                        }
                    }

                    is TelegramAuthState.WaitCode -> {
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it },
                            label = { Text("Verification code") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { if (!isLoading) onSubmitCode(codeInput) }
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("telegram_code_input")
                        )
                        LiquidGlassPill(
                            selected = true,
                            onClick = { if (!isLoading) onSubmitCode(codeInput) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("telegram_submit_code_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    color = glass.onSelectedContainer,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = "Verify Code",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.onSelectedContainer
                                )
                            }
                        }
                    }

                    is TelegramAuthState.WaitPassword -> {
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text("2FA Password") },
                            singleLine = true,
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { if (!isLoading) onSubmitPassword(passwordInput) }
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("telegram_password_input")
                        )
                        LiquidGlassPill(
                            selected = true,
                            onClick = { if (!isLoading) onSubmitPassword(passwordInput) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("telegram_submit_password_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    color = glass.onSelectedContainer,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = "Sign In",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.onSelectedContainer
                                )
                            }
                        }
                    }

                    else -> Unit
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("API Settings", color = glass.textSecondary)
                    }
                    if (authState !is TelegramAuthState.WaitPhoneNumber) {
                        TextButton(
                            onClick = onLogOut,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Start over", color = glass.folderTintIcon)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelegramChannelsList(
    channels: List<TelegramChannelDisplayItem>,
    isRefreshing: Boolean,
    onSelectChannel: (TelegramChannelDisplayItem) -> Unit,
    onTogglePin: (TelegramChannelDisplayItem) -> Unit,
    onRefresh: () -> Unit
) {
    val glass = LocalPixashColors.current
    val listState = rememberLazyListState()

    if (channels.isEmpty() && !isRefreshing) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassSurface(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = glass.folderTintIcon,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "No Telegram channels loaded",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary
                    )
                    Text(
                        text = "Your Telegram channels, groups, and Saved Messages will appear here as folders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    LiquidGlassPill(
                        selected = true,
                        onClick = onRefresh,
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text(
                            text = "Refresh Channels",
                            color = glass.onSelectedContainer,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (isRefreshing) {
            item(key = "tg_channels_loading", contentType = "loading_banner") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        color = glass.folderTintIcon,
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Refreshing channels…",
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textSecondary
                    )
                }
            }
        }

        items(
            items = channels,
            key = { it.chatId },
            contentType = { "tg_channel" }
        ) { channel ->
            TelegramChannelFolderCard(
                channel = channel,
                onClick = { onSelectChannel(channel) },
                onTogglePin = { onTogglePin(channel) }
            )
        }
    }
}

@Composable
private fun TelegramChannelFolderCard(
    channel: TelegramChannelDisplayItem,
    onClick: () -> Unit,
    onTogglePin: () -> Unit
) {
    val glass = LocalPixashColors.current
    val context = LocalContext.current

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        lightweight = true,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("telegram_channel_${channel.chatId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Channel avatar
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(glass.folderTintBg)
                    .border(1.dp, glass.dividerColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                val avatarPath = channel.avatarLocalPath
                if (!avatarPath.isNullOrBlank() && File(avatarPath).exists()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(File(avatarPath))
                            .size(144, 144)
                            .scale(Scale.FILL)
                            .crossfade(false)
                            .build(),
                        contentDescription = channel.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    when (channel.chatType) {
                        "SAVED" -> Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = channel.title,
                            tint = glass.folderTintIcon,
                            modifier = Modifier.size(24.dp)
                        )
                        "GROUP" -> Icon(
                            imageVector = Icons.Rounded.Group,
                            contentDescription = channel.title,
                            tint = glass.folderTintIcon,
                            modifier = Modifier.size(24.dp)
                        )
                        else -> Text(
                            text = channel.title.take(1).uppercase().ifBlank { "T" },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.folderTintIcon
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = channel.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (channel.hasUnseen) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(PixashElectricBlue)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "New (${channel.newFilesCount})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

                val subtitleParts = buildList {
                    add(channel.typeBadge)
                    if (channel.mediaCountCached > 0) {
                        add("${channel.mediaCountCached} files")
                    }
                    if (!channel.lastMediaTitle.isNullOrBlank()) {
                        add(channel.lastMediaTitle)
                    } else if (channel.formattedDate.isNotBlank()) {
                        add(channel.formattedDate)
                    }
                }
                Text(
                    text = subtitleParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onTogglePin,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("telegram_pin_${channel.chatId}")
            ) {
                Icon(
                    imageVector = if (channel.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (channel.isPinned) "Unpin channel" else "Pin channel",
                    tint = if (channel.isPinned) glass.folderTintIcon else glass.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun TelegramMediaList(
    items: List<TelegramMediaDisplayItem>,
    playableQueue: List<MediaItemModel>,
    isChannelSelected: Boolean,
    isRefreshing: Boolean,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onPlayVideo: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onPlayAudio: (List<MediaItemModel>, Int) -> Unit
) {
    val glass = LocalPixashColors.current
    val listState = rememberLazyListState()

    val videoQueue = remember(playableQueue) { playableQueue.filter { it.isVideo } }
    val audioQueue = remember(playableQueue) { playableQueue.filter { !it.isVideo } }

    LaunchedEffect(listState, items.size, hasMore, isChannelSelected) {
        if (!isChannelSelected || !hasMore) return@LaunchedEffect
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = layoutInfo.totalItemsCount
            total > 0 && lastVisible >= (total - 8).coerceAtLeast(0)
        }
            .distinctUntilChanged()
            .collect { nearBottom ->
                if (nearBottom) {
                    onLoadMore()
                }
            }
    }

    if (items.isEmpty() && !isRefreshing) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassSurface(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = glass.folderTintIcon,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "No audio or video files yet",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary
                    )
                    Text(
                        text = "Open a channel folder or tap Refresh to fetch its audio, video, and media document messages.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    LiquidGlassPill(
                        selected = true,
                        onClick = onRefresh,
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text(
                            text = "Refresh Media",
                            color = glass.onSelectedContainer,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (isRefreshing) {
            item(key = "tg_media_refreshing", contentType = "loading_banner") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        color = glass.folderTintIcon,
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Loading media from Telegram…",
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textSecondary
                    )
                }
            }
        }

        items(
            items = items,
            key = { it.messageKey },
            contentType = { "tg_media" }
        ) { item ->
            TelegramMediaRowCard(
                item = item,
                showChannelName = !isChannelSelected,
                onClick = {
                    val model = item.mediaModel
                    if (model.isVideo) {
                        val queue = videoQueue.ifEmpty { listOf(model) }
                        onPlayVideo(model, queue)
                    } else {
                        val queue = audioQueue.ifEmpty { listOf(model) }
                        val idx = queue.indexOfFirst { it.uri == model.uri }.coerceAtLeast(0)
                        onPlayAudio(queue, idx)
                    }
                }
            )
        }

        if (isLoadingMore) {
            item(key = "tg_media_loading_more", contentType = "loading_more") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        color = glass.folderTintIcon,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Loading older messages…",
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun TelegramMediaRowCard(
    item: TelegramMediaDisplayItem,
    showChannelName: Boolean,
    onClick: () -> Unit
) {
    val glass = LocalPixashColors.current
    val context = LocalContext.current

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        lightweight = true,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("telegram_media_${item.messageKey}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Thumbnail
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.folderTintBg)
                    .border(0.75.dp, glass.dividerColor, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                val thumbPath = item.thumbnailPath
                val hasDiskThumb = !thumbPath.isNullOrBlank() && File(thumbPath).exists()
                if (hasDiskThumb) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(File(thumbPath))
                            .size(160, 160)
                            .scale(Scale.FILL)
                            .crossfade(false)
                            .build(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val miniBmp = remember(item.miniThumbnailBase64) {
                        item.miniThumbnailBase64?.let { b64 ->
                            runCatching {
                                val bytes = Base64.decode(b64, Base64.DEFAULT)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                            }.getOrNull()
                        }
                    }
                    if (miniBmp != null) {
                        Image(
                            bitmap = miniBmp,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = if (item.isVideo) Icons.Rounded.Movie else Icons.Rounded.MusicNote,
                            contentDescription = item.title,
                            tint = glass.folderTintIcon,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                if (item.formattedDuration.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = item.formattedDuration,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title.ifBlank { item.fileName },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val secondaryLine = item.caption
                    .takeIf { it.isNotBlank() && it != item.title }
                    ?: item.fileName.takeIf { it.isNotBlank() && it != item.title }
                if (!secondaryLine.isNullOrBlank()) {
                    Text(
                        text = secondaryLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (item.isVideo) Icons.Rounded.Movie else Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = glass.folderTintIcon,
                        modifier = Modifier.size(14.dp)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(glass.cardElevated)
                            .border(0.75.dp, glass.dividerColor, RoundedCornerShape(6.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = item.typeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textPrimary,
                            maxLines = 1
                        )
                    }
                    val metaText = buildList {
                        if (showChannelName && item.channelTitle.isNotBlank()) add(item.channelTitle)
                        add(item.formattedSize)
                        if (item.formattedDate.isNotBlank()) add(item.formattedDate)
                    }.joinToString(" • ")
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (item.isDownloaded) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Cached locally",
                            tint = PixashCyan,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}
