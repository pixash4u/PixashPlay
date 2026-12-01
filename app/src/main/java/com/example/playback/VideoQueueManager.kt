package com.example.playback

import androidx.compose.runtime.Immutable
import com.example.data.model.MediaItemModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Immutable
data class VideoQueueState(
    val queue: List<MediaItemModel> = emptyList(),
    val currentIndex: Int = 0
)

class VideoQueueManager {

    private val _state = MutableStateFlow(VideoQueueState())
    val state: StateFlow<VideoQueueState> = _state.asStateFlow()

    fun setQueue(items: List<MediaItemModel>, currentIndex: Int = 0) {
        if (items.isEmpty()) {
            _state.value = VideoQueueState()
            return
        }
        _state.value = VideoQueueState(
            queue = items,
            currentIndex = currentIndex.coerceIn(0, items.lastIndex)
        )
    }

    fun setCurrentIndex(index: Int) {
        _state.update { s ->
            if (s.queue.isEmpty()) s
            else s.copy(currentIndex = index.coerceIn(0, s.queue.lastIndex))
        }
    }

    fun playNext(item: MediaItemModel) {
        _state.update { s ->
            if (s.queue.isEmpty()) {
                VideoQueueState(queue = listOf(item), currentIndex = 0)
            } else {
                val mutable = s.queue.toMutableList()
                val existingIdx = mutable.indexOfFirst { it.uri == item.uri }
                var cur = s.currentIndex
                if (existingIdx == cur) return@update s
                if (existingIdx >= 0) {
                    mutable.removeAt(existingIdx)
                    if (existingIdx < cur) cur--
                }
                val insertAt = (cur + 1).coerceIn(0, mutable.size)
                mutable.add(insertAt, item)
                s.copy(queue = mutable, currentIndex = cur.coerceIn(0, mutable.lastIndex))
            }
        }
    }

    fun addToQueue(item: MediaItemModel) {
        _state.update { s ->
            if (s.queue.isEmpty()) {
                VideoQueueState(queue = listOf(item), currentIndex = 0)
            } else if (s.queue.any { it.uri == item.uri }) {
                s
            } else {
                s.copy(queue = s.queue + item)
            }
        }
    }

    fun reorder(fromIndex: Int, toIndex: Int) {
        _state.update { s ->
            val (reordered, newCurrent) = reorderList(s.queue, s.currentIndex, fromIndex, toIndex)
            s.copy(queue = reordered, currentIndex = newCurrent)
        }
    }

    fun removeAt(index: Int) {
        _state.update { s ->
            if (index !in s.queue.indices) return@update s
            val mutable = s.queue.toMutableList()
            mutable.removeAt(index)
            if (mutable.isEmpty()) {
                VideoQueueState()
            } else {
                val nextCur = when {
                    index < s.currentIndex -> s.currentIndex - 1
                    index == s.currentIndex -> s.currentIndex.coerceAtMost(mutable.lastIndex)
                    else -> s.currentIndex
                }
                s.copy(queue = mutable, currentIndex = nextCur)
            }
        }
    }

    fun removeByUri(uri: String) {
        val idx = _state.value.queue.indexOfFirst { it.uri == uri }
        if (idx >= 0) removeAt(idx)
    }

    fun clearQueueKeepingCurrent() {
        _state.update { s ->
            val current = s.queue.getOrNull(s.currentIndex)
            if (current == null) VideoQueueState()
            else VideoQueueState(queue = listOf(current), currentIndex = 0)
        }
    }

    companion object {
        fun <T> reorderList(
            items: List<T>,
            currentIndex: Int,
            fromIndex: Int,
            toIndex: Int
        ): Pair<List<T>, Int> {
            if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) {
                return items to currentIndex
            }
            val mutable = items.toMutableList()
            val moved = mutable.removeAt(fromIndex)
            mutable.add(toIndex, moved)
            val updatedCur = when (currentIndex) {
                fromIndex -> toIndex
                in (minOf(fromIndex, toIndex)..maxOf(fromIndex, toIndex)) -> {
                    if (fromIndex < toIndex) currentIndex - 1 else currentIndex + 1
                }
                else -> currentIndex
            }
            return mutable to updatedCur
        }
    }
}
