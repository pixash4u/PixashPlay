package com.example.playback

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates heavy background I/O (library rescans, thumbnail decoding, metadata probing)
 * while video playback is active so concurrent storage reads cannot starve ExoPlayer.
 */
object PlaybackContentionGuard {

    @Volatile
    var isVideoPlaybackActive: Boolean = false
        private set

    private val _videoPlaybackActiveFlow = MutableStateFlow(false)
    val videoPlaybackActiveFlow: StateFlow<Boolean> = _videoPlaybackActiveFlow.asStateFlow()

    fun setVideoPlaybackActive(active: Boolean) {
        if (isVideoPlaybackActive == active) return
        isVideoPlaybackActive = active
        _videoPlaybackActiveFlow.value = active
    }
}
