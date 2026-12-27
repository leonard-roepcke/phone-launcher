package io.github.leonardroepcke.launcher.ui

import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import io.github.leonardroepcke.launcher.core.DragItem
import io.github.leonardroepcke.launcher.core.DropTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal class Zone<T> {
    var value: T? = null
    var coordinates: LayoutCoordinates? = null

    fun bounds(): Rect? = coordinates?.takeIf { it.isAttached }?.boundsInRoot()
}

internal data class Source(val item: DragItem, val instant: Boolean)

@Stable
internal class DragController(private val scope: CoroutineScope) {
    val sources = mutableListOf<Zone<Source>>()
    val targets = mutableListOf<Zone<(Float) -> DropTarget>>()
    var accepts: (DragItem, DropTarget) -> Boolean = { _, _ -> false }
    var onPickup: () -> Unit = {}
    var onHover: () -> Unit = {}
    var onDrop: (DragItem, DropTarget) -> Unit = { _, _ -> }

    var item by mutableStateOf<DragItem?>(null)
        private set
    var hovered by mutableStateOf<DropTarget?>(null)
        private set
    var ghost by mutableStateOf<DragItem?>(null)
        private set
    var position by mutableStateOf(Offset.Zero)
        private set
    var presence by mutableFloatStateOf(0f)
        private set

    private var origin = Offset.Zero
    private var travelled = false
    private var motion: Job? = null

    fun sourceAt(point: Offset): Source? = sources.lastOrNull { it.bounds()?.contains(point) == true }?.value

    fun pickUp(source: Source, point: Offset) {
        origin = point
        position = point
        travelled = source.instant
        item = source.item
        ghost = source.item
        motion?.cancel()
        motion = scope.launch { animate(0f, 1f, animationSpec = tween(fastMillis)) { value, _ -> presence = value } }
        onPickup()
    }

    fun moveTo(point: Offset, slop: Float) {
        position = point
        travelled = travelled || (point - origin).getDistance() > slop
        refresh()
    }

    fun refresh() {
        val target = if (travelled) targetAt(position) else null
        if (target == hovered) return
        hovered = target
        if (target != null) onHover()
    }

    fun release() {
        val dropped = item
        val target = hovered
        val landing = if (target == null) origin else landingOf(target)
        item = null
        hovered = null
        fly(landing)
        if (dropped != null && target != null) onDrop(dropped, target)
    }

    fun cancel() {
        if (item == null) return
        item = null
        hovered = null
        fly(origin)
    }

    private fun fly(landing: Offset) {
        val start = position
        motion?.cancel()
        motion = scope.launch {
            animate(Offset.VectorConverter, start, landing, animationSpec = tween(fastMillis)) { value, _ ->
                position = value
                presence = 1f - progressOf(start, landing, value)
            }
            presence = 0f
            ghost = null
        }
    }

    private fun progressOf(start: Offset, end: Offset, now: Offset): Float {
        val whole = (end - start).getDistance()
        return if (whole == 0f) 1f else ((now - start).getDistance() / whole).coerceIn(0f, 1f)
    }

    private fun targetAt(point: Offset): DropTarget? {
        val dragged = item ?: return null
        return targets.asReversed().firstNotNullOfOrNull { zone ->
            val bounds = zone.bounds()?.takeIf { it.contains(point) } ?: return@firstNotNullOfOrNull null
            zone.value?.invoke((point.x - bounds.left) / bounds.width)?.takeIf { accepts(dragged, it) }
        }
    }

    private fun landingOf(target: DropTarget): Offset {
        if (target is DropTarget.DockSlot || target == DropTarget.OffDock) return position
        return targets.lastOrNull { it.bounds()?.contains(position) == true }?.bounds()?.center ?: position
    }
}

internal val LocalDrag = staticCompositionLocalOf<DragController> { error("no drag controller") }

@Composable
internal fun rememberDragController(): DragController {
    val scope = rememberCoroutineScope()
    return remember { DragController(scope) }
}

@Composable
private fun <T> Modifier.zone(zones: MutableList<Zone<T>>, value: T?): Modifier {
    val zone = remember { Zone<T>() }
    SideEffect { zone.value = value }
    DisposableEffect(zones, zone) {
        zones += zone
        onDispose { zones -= zone }
    }
    return onGloballyPositioned { zone.coordinates = it }
}

@Composable
internal fun Modifier.dragSource(item: DragItem?, instant: Boolean = false): Modifier =
    zone(LocalDrag.current.sources, item?.let { Source(it, instant) })

@Composable
internal fun Modifier.dropTarget(target: DropTarget?): Modifier =
    zone(LocalDrag.current.targets, target?.let { fixed -> { _: Float -> fixed } })

@Composable
internal fun Modifier.dropTargetAt(resolve: (Float) -> DropTarget): Modifier = zone(LocalDrag.current.targets, resolve)

internal fun Modifier.dragRoot(controller: DragController): Modifier = pointerInput(controller) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val source = controller.sourceAt(down.position) ?: return@awaitEachGesture
        val start = if (source.instant) awaitMove(down.id, down.position) else awaitHold(down.id, down.position)
        if (start == null) return@awaitEachGesture
        controller.pickUp(source, start)
        try {
            if (follow(down.id, controller)) controller.release()
        } finally {
            controller.cancel()
        }
    }
}

private suspend fun AwaitPointerEventScope.awaitMove(id: PointerId, start: Offset): Offset? {
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.find { it.id == id } ?: return null
        if (!change.pressed) return null
        if ((change.position - start).getDistance() <= viewConfiguration.touchSlop) continue
        change.consume()
        return change.position
    }
}

private suspend fun AwaitPointerEventScope.awaitHold(id: PointerId, start: Offset): Offset? {
    val interrupted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.find { it.id == id } ?: break
            if (!change.pressed || (change.position - start).getDistance() > viewConfiguration.touchSlop) break
        }
        true
    }
    return if (interrupted == null) start else null
}

private suspend fun AwaitPointerEventScope.follow(id: PointerId, controller: DragController): Boolean {
    val slop = viewConfiguration.touchSlop * 2
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val change = event.changes.find { it.id == id } ?: return false
        val aborted = change.isConsumed
        event.changes.forEach { it.consume() }
        if (!change.pressed) return !aborted
        controller.moveTo(change.position, slop)
    }
}
