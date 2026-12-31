package com.xemophon.aljabr.ui.components.input

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xemophon.aljabr.R
import com.xemophon.aljabr.ui.components.buttons.CalcButtonAction
import com.xemophon.aljabr.ui.components.buttons.Variables

/**
 * Displays a math expression with a real tap-to-place cursor and a custom-drawn blinking caret.
 * Avoids injecting a literal '|' character into the text (eliminating layout jitter/rewrapping)
 * and snaps tapped offsets to valid token boundaries via [MathInputHandler.snapCursorToTokenBoundary].
 */
@Composable
fun MathEditableText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    placeholderColor: Color = color.copy(alpha = 0.4f),
    cursorIndex: Int = -1,
    showCursor: Boolean = cursorIndex != -1,
    cursorColor: Color = MaterialTheme.colorScheme.primary,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true,
    overflow: TextOverflow = TextOverflow.Clip,
    autoSize: TextAutoSize? = null,
    onTap: (() -> Unit)? = null,
    onCursorIndexChange: ((Int) -> Unit)? = null
) {
    val isShowingPlaceholder = text.isEmpty() && placeholder.isNotEmpty()
    val displayedText = if (isShowingPlaceholder) placeholder else text
    val displayedColor = if (isShowingPlaceholder) placeholderColor else color

    val cursorAlpha = if (showCursor) {
        val infiniteTransition = rememberInfiniteTransition(label = "MathCursor")
        val alpha by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "MathCursorAlpha"
        )
        alpha
    } else {
        0f
    }

    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    val tapModifier = if (onCursorIndexChange != null || onTap != null) {
        Modifier.pointerInput(text, onCursorIndexChange, onTap) {
            detectTapGestures { offset ->
                onTap?.invoke()
                if (onCursorIndexChange != null) {
                    if (text.isEmpty()) {
                        onCursorIndexChange(0)
                    } else {
                        val layout = textLayoutResult
                        if (layout != null) {
                            val rawOffset = layout.getOffsetForPosition(offset)
                            val snapped = MathInputHandler.snapCursorToTokenBoundary(text, rawOffset)
                            onCursorIndexChange(snapped)
                        } else {
                            onCursorIndexChange(text.length)
                        }
                    }
                }
            }
        }
    } else {
        Modifier
    }

    val cursorDrawModifier = if (showCursor) {
        Modifier.drawWithContent {
            drawContent()
            val layout = textLayoutResult ?: return@drawWithContent
            val effectiveIndex = if (isShowingPlaceholder) {
                0
            } else {
                val safe = if (cursorIndex == -1) text.length else cursorIndex.coerceIn(0, text.length)
                safe.coerceIn(0, displayedText.length)
            }
            val cursorRect = runCatching { layout.getCursorRect(effectiveIndex) }.getOrNull()
                ?: return@drawWithContent
            val strokePx = 2.5.dp.toPx()
            val x = cursorRect.left.coerceIn(strokePx / 2f, (size.width - strokePx / 2f).coerceAtLeast(strokePx / 2f))
            val verticalInset = (cursorRect.height * 0.1f).coerceAtLeast(1f)
            val top = (cursorRect.top + verticalInset).coerceAtLeast(0f)
            val bottom = (cursorRect.bottom - verticalInset).coerceAtMost(size.height)
            if (bottom > top) {
                drawLine(
                    color = cursorColor.copy(alpha = cursorAlpha),
                    start = Offset(x, top),
                    end = Offset(x, bottom),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }
        }
    } else {
        Modifier
    }

    BasicText(
        text = displayedText,
        style = style.copy(color = displayedColor),
        maxLines = maxLines,
        softWrap = softWrap,
        overflow = overflow,
        autoSize = autoSize,
        onTextLayout = { textLayoutResult = it },
        modifier = modifier
            .then(tapModifier)
            .then(cursorDrawModifier)
    )
}

/**
 * Translates physical keyboard events (for tablets, foldables, Chromebooks, and desktop mode)
 * into [CalcButtonAction] dispatches.
 */
fun Modifier.mathHardwareKeyHandler(
    onAction: (CalcButtonAction) -> Unit
): Modifier = this.onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

    val action: CalcButtonAction? = when (event.key) {
        Key.Backspace, Key.Delete -> CalcButtonAction.Backspace(R.drawable.backspace)
        Key.Enter, Key.NumPadEnter -> CalcButtonAction.Calculate
        Key.Escape -> CalcButtonAction.Clear
        else -> {
            val ch = event.utf16CodePoint.takeIf { it > 0 }?.toChar()
            when (ch) {
                in '0'..'9' -> CalcButtonAction.Symbol(ch.toString())
                '.' -> CalcButtonAction.Symbol(".")
                '+' -> CalcButtonAction.Symbol("+")
                '-' -> CalcButtonAction.Symbol("-")
                '*' -> CalcButtonAction.Symbol("×", "*")
                '/' -> CalcButtonAction.Symbol("÷", "/")
                '^' -> CalcButtonAction.Symbol("^")
                '(' -> CalcButtonAction.Symbol("(")
                ')' -> CalcButtonAction.Symbol(")")
                '%' -> CalcButtonAction.Symbol("%")
                '=' -> CalcButtonAction.Calculate
                'x', 'X' -> CalcButtonAction.Variable("x", Variables.X)
                'y', 'Y' -> CalcButtonAction.Variable("y", Variables.Y)
                'z', 'Z' -> CalcButtonAction.Variable("z", Variables.Z)
                else -> null
            }
        }
    }

    if (action != null) {
        onAction(action)
        true
    } else {
        false
    }
}
