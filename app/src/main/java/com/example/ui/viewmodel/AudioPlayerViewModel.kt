package com.example.ui.viewmodel

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.lyrics.LrcParser
import com.example.data.lyrics.LrcRepository
import com.example.data.lyrics.ParsedLrc
import com.example.data.model.LyricsTextSize
import com.example.data.model.MediaItemModel
import com.example.data.repository.PreferencesRepository
import com.example.playback.AudioPlaybackState
import com.example.playback.EqualizerUiState
import com.example.playback.PlaybackController
import com.example.playback.SleepTimerOption
import com.example.playback.VisualizerUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class LyricsUiState(
    val isLoading: Boolean = false,
    val trackUri: String? = null,
    val parsedLrc: ParsedLrc? = null,
    val activeLineIndex: Int = -1,
    val syncDelayMs: Long = 0L,
    val hasLinkedFolders: Boolean = false,
    val lyricsTextSize: LyricsTextSize = LyricsTextSize.MEDIUM,
    val fetchLyricsOnline: Boolean = false,
    val errorMessage: String? = null
)

class AudioPlayerViewModel(
    private val playbackController: PlaybackController,
    private val preferencesRepository: PreferencesRepository,
    private val lrcRepository: LrcRepository
) : ViewModel() {

    val playbackState: StateFlow<AudioPlaybackState> = playbackController.state
    val positionMs: StateFlow<Long> = playbackController.positionMsFlow
    val equalizerState: StateFlow<EqualizerUiState> = playbackController.audioEffectsManager.state
    val visualizerState: StateFlow<VisualizerUiState> = playbackController.audioEffectsManager.visualizerState
    val closeAppEvents: SharedFlow<Unit> = playbackController.closeAppEvents

    private val _lyricsBaseState = MutableStateFlow(LyricsUiState())
    private var lyricsLoadJob: Job? = null

    val lyricsState: StateFlow<LyricsUiState> = combine(
        positionMs,
        _lyricsBaseState,
        preferencesRepository.preferencesFlow
            .map { Triple(it.linkedLyricTreeUris.isNotEmpty(), it.lyricsTextSize, it.fetchLyricsOnline) }
            .distinctUntilChanged()
    ) { posMs, base, prefTriple ->
        val activeIndex = base.parsedLrc?.let { lrc ->
            LrcParser.findActiveLineIndex(
                lines = lrc.lines,
                positionMs = posMs,
                syncDelayMs = base.syncDelayMs
            )
        } ?: -1
        base.copy(
            activeLineIndex = activeIndex,
            hasLinkedFolders = prefTriple.first,
            lyricsTextSize = prefTriple.second,
            fetchLyricsOnline = prefTriple.third
        )
    }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = LyricsUiState()
        )

    init {
        viewModelScope.launch {
            playbackController.connect()
            val prefs = preferencesRepository.preferencesFlow.first()
            playbackController.audioEffectsManager.setEnabled(prefs.equalizerEnabled)
            playbackController.audioEffectsManager.selectPreset(prefs.equalizerPresetIndex)
            playbackController.audioEffectsManager.setBassBoost(prefs.bassBoostStrength)
        }
        viewModelScope.launch {
            playbackState
                .map { it.currentItem }
                .distinctUntilChanged { old, new -> old?.uri == new?.uri }
                .collect { item ->
                    loadLyricsForItem(item)
                }
        }
        viewModelScope.launch {
            var lastFetchFlag: Boolean? = null
            preferencesRepository.preferencesFlow
                .map { it.fetchLyricsOnline }
                .distinctUntilChanged()
                .collect { enabled ->
                    if (lastFetchFlag == false && enabled) {
                        val current = playbackState.value.currentItem
                        if (current != null && _lyricsBaseState.value.parsedLrc == null) {
                            loadLyricsForItem(current)
                        }
                    }
                    lastFetchFlag = enabled
                }
        }
    }

    fun setUiVisible(visible: Boolean) {
        playbackController.setUiVisible(visible)
        if (!visible) {
            playbackController.audioEffectsManager.stopVisualizer()
        }
    }

    fun restoreLastSessionIfEnabled() {
        playbackController.restoreSavedSessionIfEnabled(preferencesRepository)
    }

    fun persistSessionNow() {
        playbackController.persistSessionNow()
    }

    fun playAudio(items: List<MediaItemModel>, index: Int, sourceLabel: String = "Songs") {
        playbackController.playAudioQueue(items, index, sourceLabel)
    }

    fun playPrivateAudio(
        items: List<MediaItemModel>,
        index: Int,
        privateIds: Map<String, String>
    ) {
        playbackController.playPrivateAudioQueue(items, index, privateIds)
    }

    fun stopAndClearIfPrivate() {
        playbackController.stopAndClearIfPrivate()
    }

    fun playAudioShuffled(items: List<MediaItemModel>, sourceLabel: String = "Songs") {
        playbackController.playAudioQueueShuffled(items, sourceLabel)
    }

    fun playNext(item: MediaItemModel) {
        playbackController.playNext(item)
    }

    fun addToQueue(item: MediaItemModel) {
        playbackController.addToQueue(item)
    }

    fun addAllToQueue(items: List<MediaItemModel>, sourceLabel: String = "Songs") {
        playbackController.addAllToQueue(items, sourceLabel)
    }

    fun updateTrackInQueue(updated: MediaItemModel) {
        playbackController.updateTrackInQueue(updated)
    }

    fun removeTrackFromQueue(mediaUri: String) {
        playbackController.removeTrackFromQueue(mediaUri)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        playbackController.moveQueueItem(fromIndex, toIndex)
    }

    fun removeQueueItemAt(index: Int) {
        playbackController.removeQueueItemAt(index)
    }

    fun shuffleRemainingQueue() {
        playbackController.shuffleRemainingQueue()
    }

    fun clearQueueKeepingCurrent() {
        playbackController.clearQueueKeepingCurrent()
    }

    fun setLyricsTextSize(size: LyricsTextSize) {
        viewModelScope.launch {
            preferencesRepository.setLyricsTextSize(size)
        }
    }

    fun pauseForVideo() {
        playbackController.pauseAndClearForVideo()
    }

    fun pauseAndClearForVideo() {
        playbackController.pauseAndClearForVideo()
    }

    fun togglePlayPause() = playbackController.togglePlayPause()

    fun next() = playbackController.skipToNext()

    fun previous() = playbackController.skipToPrevious()

    fun skipToIndex(index: Int) = playbackController.skipToIndex(index)

    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)

    fun toggleShuffle() = playbackController.toggleShuffle()

    fun cycleRepeat() = playbackController.cycleRepeatMode()

    fun setPlaybackSpeed(speed: Float) {
        playbackController.setPlaybackSpeed(speed)
        viewModelScope.launch { preferencesRepository.setPlaybackSpeed(speed) }
    }

    fun setSleepTimer(option: SleepTimerOption) = playbackController.setSleepTimer(option)

    fun setSleepTimerMinutes(minutes: Int) = playbackController.setSleepTimerMinutes(minutes)

    fun setEqualizerEnabled(enabled: Boolean) {
        playbackController.audioEffectsManager.setEnabled(enabled)
        persistEq()
    }

    fun selectEqualizerPreset(index: Int) {
        playbackController.audioEffectsManager.selectPreset(index)
        persistEq()
    }

    fun setEqualizerBand(bandIndex: Int, levelMb: Int) {
        playbackController.audioEffectsManager.setBandLevel(bandIndex, levelMb)
        persistEq()
    }

    fun setBassBoost(strength: Int) {
        playbackController.audioEffectsManager.setBassBoost(strength)
        persistEq()
    }

    fun setVirtualizer(strength: Int) {
        playbackController.audioEffectsManager.setVirtualizer(strength)
    }

    fun setLoudnessGain(gainMb: Int) {
        playbackController.audioEffectsManager.setLoudnessGain(gainMb)
    }

    fun startVisualizer(hasPermission: Boolean) {
        playbackController.audioEffectsManager.startVisualizer(hasPermission)
    }

    fun stopVisualizer() {
        playbackController.audioEffectsManager.stopVisualizer()
    }

    fun toggleVisualizerMode() {
        playbackController.audioEffectsManager.toggleVisualizerMode()
    }

    fun rescanLyricsForCurrentTrack() {
        loadLyricsForItem(playbackState.value.currentItem)
    }

    fun loadManualLrcUri(uri: Uri) {
        val currentItem = playbackState.value.currentItem ?: return
        lyricsLoadJob?.cancel()
        lyricsLoadJob = viewModelScope.launch {
            _lyricsBaseState.update { it.copy(isLoading = true, errorMessage = null) }
            lrcRepository.loadFromUri(uri)
                .onSuccess { parsed ->
                    lrcRepository.setManualLrcForTrack(currentItem.uri, uri.toString())
                    _lyricsBaseState.update {
                        it.copy(
                            isLoading = false,
                            trackUri = currentItem.uri,
                            parsedLrc = parsed,
                            syncDelayMs = 0L,
                            errorMessage = null
                        )
                    }
                }
                .onFailure {
                    _lyricsBaseState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Could not parse .lrc file. Make sure it contains valid [mm:ss.xx] lyric timestamps."
                        )
                    }
                }
        }
    }

    fun linkLyricsFolderUri(treeUri: Uri) {
        viewModelScope.launch {
            preferencesRepository.addLinkedLyricTreeUri(treeUri.toString())
            loadLyricsForItem(playbackState.value.currentItem)
        }
    }

    fun adjustLyricSyncDelay(deltaMs: Long) {
        _lyricsBaseState.update {
            val next = (it.syncDelayMs + deltaMs).coerceIn(-5000L, 5000L)
            it.copy(syncDelayMs = next)
        }
    }

    fun resetLyricSyncDelay() {
        _lyricsBaseState.update { it.copy(syncDelayMs = 0L) }
    }

    fun clearLyricsError() {
        _lyricsBaseState.update { it.copy(errorMessage = null) }
    }

    fun retryCurrent() = playbackController.retryCurrentTrack()

    fun clearError() = playbackController.clearError()

    private fun loadLyricsForItem(item: MediaItemModel?) {
        lyricsLoadJob?.cancel()
        if (item == null) {
            _lyricsBaseState.value = LyricsUiState()
            return
        }
        lyricsLoadJob = viewModelScope.launch {
            _lyricsBaseState.value = LyricsUiState(
                isLoading = true,
                trackUri = item.uri,
                parsedLrc = null,
                syncDelayMs = 0L
            )
            val prefs = preferencesRepository.preferencesFlow.first()
            val parsed = lrcRepository.findAndLoadLyrics(
                item = item,
                linkedTreeUris = prefs.linkedLyricTreeUris,
                fetchOnline = prefs.fetchLyricsOnline
            )
            _lyricsBaseState.update {
                if (it.trackUri == item.uri) {
                    it.copy(
                        isLoading = false,
                        parsedLrc = parsed,
                        errorMessage = null
                    )
                } else it
            }
        }
    }

    private fun persistEq() {
        val eq = equalizerState.value
        viewModelScope.launch {
            preferencesRepository.setEqualizer(
                enabled = eq.isEnabled,
                presetIndex = eq.selectedPresetIndex,
                bassStrength = eq.bassBoostStrength
            )
        }
    }

    class Factory(
        private val playbackController: PlaybackController,
        private val preferencesRepository: PreferencesRepository,
        private val lrcRepository: LrcRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AudioPlayerViewModel(playbackController, preferencesRepository, lrcRepository) as T
        }
    }
}
