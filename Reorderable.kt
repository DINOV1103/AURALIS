package uz.dinov.auralis.ui

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex

/**
 * LazyColumn ichida sudrab tartiblash (pleylist va navbat uchun). Kutubxonasiz, yengil.
 * headerCount — ro'yxatdan oldingi LazyColumn elementlari soni.
 */
@Stable
class ReorderState(
    val listState: LazyListState,
    private val headerCount: Int,
    private val size: () -> Int,
    private val onMove: (Int, Int) -> Unit,
    private val onEnd: (from: Int, to: Int) -> Unit,
) {
    var draggingIndex by mutableStateOf<Int?>(null)
        private set
    var offset by mutableFloatStateOf(0f)
        private set
    private var startIndex = -1

    fun start(index: Int) { draggingIndex = index; startIndex = index; offset = 0f }

    fun drag(delta: Float) {
        offset += delta
        val idx = draggingIndex ?: return
        val visible = listState.layoutInfo.visibleItemsInfo
        val current = visible.firstOrNull { it.index == idx + headerCount } ?: return
        val middle = current.offset + offset + current.size / 2f
        val target = visible.firstOrNull {
            val li = it.index - headerCount
            it.index != current.index && li in 0 until size() && middle >= it.offset && middle <= it.offset + it.size
        } ?: return
        val to = target.index - headerCount
        onMove(idx, to)
        offset += current.offset - target.offset
        draggingIndex = to
    }

    fun end() {
        val to = draggingIndex
        if (to != null && startIndex >= 0 && startIndex != to) onEnd(startIndex, to)
        draggingIndex = null; offset = 0f; startIndex = -1
    }
}

@Composable
fun rememberReorderState(listState: LazyListState, headerCount: Int, size: () -> Int, onMove: (Int, Int) -> Unit, onEnd: (Int, Int) -> Unit): ReorderState =
    remember(listState, headerCount) { ReorderState(listState, headerCount, size, onMove, onEnd) }

/** Sudralayotgan element uchun siljish va qatlam. */
fun Modifier.reorderItem(state: ReorderState, index: Int): Modifier {
    val dragging = state.draggingIndex == index
    return this.zIndex(if (dragging) 1f else 0f).graphicsLayer {
        translationY = if (dragging) state.offset else 0f
        scaleX = if (dragging) 1.02f else 1f
        scaleY = if (dragging) 1.02f else 1f
        shadowElevation = if (dragging) 16f else 0f
    }
}

/** Tutqich: uzoq bosib sudrash. indexOf — joriy indeksni qaytaradi (qayta tartiblashdan keyin ham to'g'ri). */
fun Modifier.dragHandle(state: ReorderState, key: Any, indexOf: () -> Int): Modifier = this.pointerInput(key) {
    detectDragGesturesAfterLongPress(
        onDragStart = { state.start(indexOf()) },
        onDrag = { change, amount -> change.consume(); state.drag(amount.y) },
        onDragEnd = { state.end() },
        onDragCancel = { state.end() },
    )
}
