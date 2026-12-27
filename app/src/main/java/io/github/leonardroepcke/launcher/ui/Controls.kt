package io.github.leonardroepcke.launcher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val pressedScale = 0.95f

enum class Emphasis { Plain, Active, Primary, Danger }

@Composable
internal fun Modifier.pressable(onTap: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed) pressedScale else 1f, tween(fastMillis), label = "press")
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }.clickable(source, indication = null, onClick = onTap)
}

internal fun Modifier.inert(enabled: Boolean): Modifier {
    if (!enabled) return this
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
}

@Composable
internal fun RowScope.TextButton(
    label: String,
    tag: String,
    emphasis: Emphasis = Emphasis.Plain,
    weight: Float = 1f,
    onTap: () -> Unit,
) {
    val fill by animateColorAsState(
        when (emphasis) {
            Emphasis.Plain, Emphasis.Danger -> keyBackground
            Emphasis.Active -> accentSoft
            Emphasis.Primary -> accentColor
        },
        tween(fastMillis),
        label = "fill",
    )
    val textColor = when (emphasis) {
        Emphasis.Primary -> background
        Emphasis.Danger -> errorColor
        else -> keyTextColor
    }
    val quiet = emphasis == Emphasis.Plain || emphasis == Emphasis.Danger
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .weight(weight)
            .height(52.dp)
            .testTag(tag)
            .pressable(onTap)
            .clip(controlShape)
            .background(fill)
            .border(1.dp, if (quiet) keyBorder else accentColor, controlShape)
            .padding(horizontal = 4.dp),
    ) {
        BasicText(
            label,
            style = uiStyle.copy(color = textColor, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun Pill(label: String, tag: String, onTap: () -> Unit) {
    BasicText(
        label,
        style = uiStyle.copy(color = accentColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
        maxLines = 1,
        modifier = Modifier
            .testTag(tag)
            .pressable(onTap)
            .padding(vertical = 6.dp)
            .clip(pillShape)
            .background(accentSoft)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    )
}
