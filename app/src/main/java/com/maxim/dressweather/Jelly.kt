package com.maxim.dressweather

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.tanh

// «Резиновый» отклик как в iOS: кнопка тянется за пальцем, растягивается и пружинит назад.
// Если задержать палец на кнопке, её можно тянуть в любую сторону без прокрутки экрана.
internal fun Modifier.jelly(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val pull = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val press = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val click by rememberUpdatedState(onClick)

    pointerInput(enabled) {
        if (!enabled) return@pointerInput
        val limit = 12.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var grabbed = false
            scope.launch { press.animateTo(1f, spring(0.55f, 600f)) }
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    val delta = change.position - down.position
                    if (!change.pressed) {
                        // После захвата обычный клик отменён, поэтому нажимаем сами
                        if (grabbed) {
                            change.consume()
                            val inside = change.position.x in -limit..(size.width + limit) &&
                                change.position.y in -limit..(size.height + limit)
                            if (inside) click()
                        }
                        break
                    }
                    if (!grabbed && change.uptimeMillis - down.uptimeMillis > 150) grabbed = true
                    if (grabbed && change.positionChanged()) change.consume()
                    val target = Offset(limit * tanh(delta.x / (limit * 4)), limit * tanh(delta.y / (limit * 4)))
                    scope.launch { pull.snapTo(target) }
                    if (!grabbed) {
                        // Если жест забрала прокрутка, отпускаем кнопку
                        val after = awaitPointerEvent(PointerEventPass.Final)
                        if (after.changes.any { it.id == down.id && it.isConsumed && it.pressed && it.positionChanged() }) break
                    }
                }
            } finally {
                scope.launch { pull.animateTo(Offset.Zero, spring(0.4f, 350f)) }
                scope.launch { press.animateTo(0f, spring(0.4f, 400f)) }
            }
        }
    }.graphicsLayer {
        val max = 12.dp.toPx()
        val x = abs(pull.value.x) / max
        val y = abs(pull.value.y) / max
        translationX = pull.value.x
        translationY = pull.value.y
        scaleX = 1f + 0.04f * press.value + 0.07f * x - 0.03f * y
        scaleY = 1f + 0.04f * press.value + 0.10f * y - 0.04f * x
    }
}

@Composable
internal fun JellyTextButton(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    TextButton(onClick = onClick, modifier = modifier.jelly(onClick = onClick), content = content)
}
