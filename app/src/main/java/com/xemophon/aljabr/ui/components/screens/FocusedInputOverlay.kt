package com.xemophon.aljabr.ui.components.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xemophon.aljabr.ui.components.input.MathEditableText
import com.xemophon.aljabr.ui.theme.Dimens

/**
 * Reusable modal input focus overlay for large-screen editing (Matrix, Fourier, Distributions, etc.).
 * Adapts proportionally to portrait phones, short/split-screen viewports, landscape phones, and tablets.
 */
@Composable
fun FocusedInputOverlay(
    value: String,
    title: String,
    onDismiss: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    cursorIndex: Int = value.length,
    onCursorIndexChange: ((Int) -> Unit)? = null,
    keypadContent: @Composable () -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss() }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val isWideCompactHeight = maxWidth > maxHeight && (maxWidth >= 560.dp || maxHeight < 520.dp)

        if (isWideCompactHeight) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    FocusedPreviewBox(
                        value = value,
                        placeholder = placeholder,
                        cursorIndex = cursorIndex,
                        onCursorIndexChange = onCursorIndexChange,
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .widthIn(max = 440.dp)
                            .heightIn(min = 72.dp, max = 120.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .widthIn(max = 440.dp)
                            .clickable(enabled = false) { },
                        color = MaterialTheme.colorScheme.inversePrimary,
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 6.dp
                    ) {
                        OverlayNavigationBar(
                            title = title,
                            onPrev = onPrev,
                            onNext = onNext
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1.1f)
                        .widthIn(max = Dimens.KeypadMaxWidth)
                        .fillMaxHeight()
                        .clickable(enabled = false) { },
                    color = MaterialTheme.colorScheme.inversePrimary,
                    shape = RoundedCornerShape(24.dp),
                    tonalElevation = 8.dp
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        keypadContent()
                    }
                }
            }
        } else {
            val previewMaxHeight = (maxHeight * 0.16f).coerceIn(72.dp, 120.dp)
            val keypadTargetHeight = (maxHeight * 0.50f).coerceIn(220.dp.coerceAtMost(maxHeight * 0.58f), 390.dp)

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(modifier = Modifier.weight(1f))

                FocusedPreviewBox(
                    value = value,
                    placeholder = placeholder,
                    cursorIndex = cursorIndex,
                    onCursorIndexChange = onCursorIndexChange,
                    modifier = Modifier
                        .fillMaxWidth(0.86f)
                        .widthIn(max = 460.dp)
                        .height(previewMaxHeight)
                )

                Spacer(modifier = Modifier.weight(1f))

                Surface(
                    modifier = Modifier
                        .widthIn(max = Dimens.KeypadMaxWidth)
                        .fillMaxWidth()
                        .clickable(enabled = false) { },
                    color = MaterialTheme.colorScheme.inversePrimary,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    tonalElevation = 8.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OverlayNavigationBar(
                            title = title,
                            onPrev = onPrev,
                            onNext = onNext
                        )

                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(keypadTargetHeight)
                        ) {
                            keypadContent()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayNavigationBar(
    title: String,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrev) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous")
        }

        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
        )

        IconButton(onClick = onNext) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next")
        }
    }
}

@Composable
private fun FocusedPreviewBox(
    value: String,
    placeholder: String,
    cursorIndex: Int,
    onCursorIndexChange: ((Int) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(value) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
            .clickable(enabled = false) { }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = value,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "ValueTransition"
        ) { targetValue ->
            MathEditableText(
                text = targetValue,
                placeholder = placeholder,
                style = MaterialTheme.typography.headlineLarge.copy(textAlign = TextAlign.Center),
                color = MaterialTheme.colorScheme.onSurface,
                placeholderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                cursorIndex = cursorIndex.coerceIn(0, targetValue.length),
                showCursor = true,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(
                    minFontSize = 18.sp,
                    maxFontSize = 32.sp,
                    stepSize = 1.sp
                ),
                onCursorIndexChange = onCursorIndexChange,
                modifier = Modifier.horizontalScroll(scrollState)
            )
        }
    }
}
