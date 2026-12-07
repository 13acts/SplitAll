package com.splitall.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * A list row that can be swiped to the left to reveal trailing actions.
 *
 * The row itself is only a tap target: tapping it calls [onClick] (used to
 * expand details), never to navigate. Actions stay hidden until the user
 * swipes, so a normal tap can never trigger Edit/Delete by accident.
 *
 * Only one row should be open at a time; the caller keeps [open] in state and
 * closes the previous row when another opens.
 */
@Composable
fun SwipeRevealRow(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    actionWidth: Dp = 152.dp,
    content: @Composable () -> Unit,
) {
    val actionWidthPx = with(LocalDensity.current) { actionWidth.toPx() }
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(open) {
        offset.animateTo(
            targetValue = if (open) -actionWidthPx else 0f,
            animationSpec = tween(durationMillis = 220),
        )
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.matchParentSize(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
            content = actions,
        )
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .fillMaxWidth()
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            offset.snapTo((offset.value + delta).coerceIn(-actionWidthPx, 0f))
                        }
                    },
                    onDragStopped = { velocity ->
                        val shouldOpen =
                            offset.value < -actionWidthPx / 2f || velocity < -900f
                        onOpenChange(shouldOpen)
                        offset.animateTo(
                            targetValue = if (shouldOpen) -actionWidthPx else 0f,
                            animationSpec = tween(durationMillis = 220),
                        )
                    },
                )
                .clickable {
                    if (open) onOpenChange(false) else onClick()
                },
        ) {
            content()
        }
    }
}
