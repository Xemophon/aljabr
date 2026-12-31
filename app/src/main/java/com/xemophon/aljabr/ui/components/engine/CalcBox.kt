package com.xemophon.aljabr.ui.components.engine

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xemophon.aljabr.ui.components.input.MathEditableText

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CalcBox(
    expression: String,
    result: String,
    modifier: Modifier = Modifier,
    cursorIndex: Int = -1,
    onCursorIndexChange: (Int) -> Unit = {},
    showStepsButton: Boolean = false,
    onShowStepsClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    LaunchedEffect(expression) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth()
    ) {
        val isCompactHeight = maxHeight < 150.dp
        val verticalPadding = if (isCompactHeight) 8.dp else 16.dp
        val horizontalPadding = if (maxWidth < 340.dp) 12.dp else 20.dp

        val maxExprFont = if (isCompactHeight) 28f else 40f
        val minExprFont = if (isCompactHeight) 20f else 28f
        val maxResultFont = if (isCompactHeight) 36.sp else 60.sp
        val minResultFont = 18.sp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            horizontalAlignment = Alignment.End,
        ) {
            if (showStepsButton) {
                IconButton(
                    onClick = onShowStepsClick,
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.List,
                        contentDescription = "Show Steps",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.BottomEnd
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState),
                    horizontalAlignment = Alignment.End
                ) {
                    val expressionFontSize by animateFloatAsState(
                        targetValue = when {
                            expression.length > 22 -> minExprFont
                            expression.length > 12 -> (minExprFont + maxExprFont) / 2f
                            else -> maxExprFont
                        },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "ExpressionFontSize"
                    )

                    val textStyle = MaterialTheme.typography.displayMedium.copy(
                        fontSize = expressionFontSize.sp,
                        fontWeight = FontWeight.Light,
                        textAlign = TextAlign.End,
                        lineHeight = (expressionFontSize * 1.15f).sp
                    )

                    MathEditableText(
                        text = expression,
                        style = textStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        cursorIndex = cursorIndex,
                        showCursor = cursorIndex != -1,
                        onCursorIndexChange = onCursorIndexChange,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            AnimatedContent(
                targetState = result,
                transitionSpec = {
                    val isAppearing = targetState.isNotEmpty() && initialState.isEmpty()
                    val isDisappearing = targetState.isEmpty() && initialState.isNotEmpty()

                    if (isAppearing) {
                        (slideInVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 } +
                            fadeIn(animationSpec = tween(220)) +
                            scaleIn(initialScale = 0.92f))
                            .togetherWith(fadeOut(animationSpec = tween(90)))
                    } else if (isDisappearing) {
                        fadeIn(animationSpec = tween(90))
                            .togetherWith(
                                slideOutVertically { it / 3 } +
                                    fadeOut(animationSpec = tween(180)) +
                                    scaleOut(targetScale = 0.92f)
                            )
                    } else {
                        val isIncreasing = (targetState.toDoubleOrNull() ?: 0.0) >= (initialState.toDoubleOrNull() ?: 0.0)
                        val slideOffset = { height: Int -> if (isIncreasing) height else -height }

                        (slideInVertically(
                            animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
                            initialOffsetY = slideOffset
                        ) + fadeIn(animationSpec = tween(150)))
                            .togetherWith(
                                slideOutVertically(
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    targetOffsetY = { -slideOffset(it) }
                                ) + fadeOut(animationSpec = tween(150))
                            )
                    } using SizeTransform(clip = false)
                },
                label = "ResultAnimation",
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd
            ) { targetResult ->
                if (targetResult.isNotEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Spacer(modifier = Modifier.height(if (isCompactHeight) 4.dp else 8.dp))
                        Text(
                            text = targetResult,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            autoSize = TextAutoSize.StepBased(
                                minFontSize = minResultFont,
                                maxFontSize = maxResultFont,
                                stepSize = 2.sp
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = {
                                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                                        clipboard?.setPrimaryClip(ClipData.newPlainText("Result", targetResult))
                                        Toast.makeText(context, "Copied result", Toast.LENGTH_SHORT).show()
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}
