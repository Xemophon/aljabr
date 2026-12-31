package com.xemophon.aljabr.ui.components.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xemophon.aljabr.ui.components.input.MathEditableText
import com.xemophon.aljabr.ui.theme.Dimens

/**
 * Standard small input field used across calculator screens (BDE, Taylor, Convertor, etc.)
 */
@Composable
fun InputFieldSmall(
    label: String,
    value: String,
    isFocused: Boolean,
    modifier: Modifier = Modifier,
    isReadOnly: Boolean = false,
    cursorIndex: Int = -1,
    onCursorIndexChange: ((Int) -> Unit)? = null,
    onClick: () -> Unit,
) {
    val scrollState = rememberScrollState()

    // Auto-scroll to end when value changes if focused
    LaunchedEffect(value) {
        if (isFocused) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    Column(
        modifier = modifier.padding(Dimens.PaddingSmall),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = when {
                isFocused -> MaterialTheme.colorScheme.primary
                isReadOnly -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
        )

        Spacer(modifier = Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp, max = 72.dp)
                .clip(RoundedCornerShape(Dimens.ButtonCornerRadiusStandard))
                .background(
                    when {
                        isFocused -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                        isReadOnly -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.2f)
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
                    }
                )
                .border(
                    width = if (isFocused) 2.dp else 1.dp,
                    color = when {
                        isFocused -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = RoundedCornerShape(Dimens.ButtonCornerRadiusStandard)
                )
                .then(if (!isReadOnly) Modifier.clickable { onClick() } else Modifier)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            val effectiveCursor = if (!isReadOnly && isFocused) {
                if (cursorIndex == -1) value.length else cursorIndex.coerceIn(0, value.length)
            } else {
                -1
            }

            MathEditableText(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                ),
                color = if (isReadOnly) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                cursorIndex = effectiveCursor,
                showCursor = !isReadOnly && isFocused,
                maxLines = 1,
                softWrap = false,
                onTap = if (!isReadOnly) onClick else null,
                onCursorIndexChange = if (!isReadOnly) onCursorIndexChange else null,
                modifier = Modifier.horizontalScroll(scrollState)
            )
        }
    }
}

/**
 * Enhanced Math Data Member Box for arrays and dynamic lists (e.g. Descriptives Statistics).
 */
@Composable
fun MathDataMemberBox(
    indexPrefix: String,
    value: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onClick() },
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = indexPrefix,
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(8.dp))
            MathEditableText(
                text = value,
                placeholder = if (isSelected) "" else "0",
                style = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Start),
                color = MaterialTheme.colorScheme.onSurface,
                placeholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                cursorIndex = if (isSelected) value.length else -1,
                showCursor = isSelected,
                maxLines = 1,
                softWrap = false,
                onTap = onClick
            )
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(
                onClick = onRemove,
                modifier = Modifier.sizeIn(minWidth = 40.dp, minHeight = 40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove item",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
