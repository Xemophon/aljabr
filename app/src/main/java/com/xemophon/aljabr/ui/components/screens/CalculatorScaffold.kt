package com.xemophon.aljabr.ui.components.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xemophon.aljabr.ui.theme.Dimens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScaffold(
    title: @Composable () -> Unit,
    onOpenDrawer: () -> Unit,
    navigationIcon: ImageVector = Icons.Default.Menu,
    navBarColor: Color = MaterialTheme.colorScheme.inversePrimary,
    navigationIconAction: () -> Unit = onOpenDrawer,
    navigationIconContentDescription: String = "Open Drawer",
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        containerColor = navBarColor,
        topBar = {
            CenterAlignedTopAppBar(
                title = title,
                navigationIcon = {
                    IconButton(onClick = navigationIconAction) {
                        Icon(navigationIcon, contentDescription = navigationIconContentDescription)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    titleContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    ) { padding ->
        content(padding)
    }
}

/**
 * Adaptive display + keypad split layout that fits universally across compact phones,
 * tall phones, landscape phones, foldables, split-screen windows, and tablets.
 *
 * - In landscape / wide viewports, arranges display and keypad side-by-side in a two-pane [Row].
 * - In portrait viewports, allocates a bounded height budget for the keypad and caps width on tablets
 *   so the display is never pushed off-screen and buttons never become oversized.
 */
@Composable
fun ResponsiveCalculatorLayout(
    modifier: Modifier = Modifier,
    portraitKeypadFraction: Float = 0.58f,
    maxPortraitKeypadHeight: Dp = 540.dp,
    displayContent: @Composable () -> Unit,
    keypadContent: @Composable () -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideTwoPane = maxWidth > maxHeight && (maxWidth >= 560.dp || maxHeight < 500.dp)

        if (isWideTwoPane) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    displayContent()
                }
                Box(
                    modifier = Modifier
                        .weight(1.1f)
                        .widthIn(max = Dimens.KeypadMaxWidth)
                        .fillMaxHeight()
                ) {
                    keypadContent()
                }
            }
        } else {
            val minKeypad = 220.dp.coerceAtMost(maxHeight * 0.65f)
            val maxKeypad = maxPortraitKeypadHeight.coerceAtMost(maxHeight * 0.68f).coerceAtLeast(minKeypad)
            val targetKeypadHeight = (maxHeight * portraitKeypadFraction).coerceIn(minKeypad, maxKeypad)

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    displayContent()
                }
                Box(
                    modifier = Modifier
                        .widthIn(max = Dimens.KeypadMaxWidth)
                        .fillMaxWidth()
                        .height(targetKeypadHeight)
                ) {
                    keypadContent()
                }
            }
        }
    }
}

/**
 * High-level layout template for calculator screens.
 * Manages scaffold, back button handling, loading state, display vs report view switching, and bottom keypad.
 */
@Suppress("unused")
@Composable
fun CalculatorScreenLayout(
    titleText: String,
    onOpenDrawer: () -> Unit,
    modifier: Modifier = Modifier,
    isCalculating: Boolean = false,
    loadingMessage: String = "Calculating...",
    isReportView: Boolean = false,
    onClearReport: (() -> Unit)? = null,
    reportContent: (@Composable () -> Unit)? = null,
    keypadContent: (@Composable () -> Unit)? = null,
    displayContent: @Composable () -> Unit
) {
    if (isReportView && onClearReport != null) {
        BackHandler {
            onClearReport()
        }
    }

    CalculatorScaffold(
        title = { Text(titleText) },
        onOpenDrawer = onOpenDrawer
    ) { padding ->
        Surface(
            modifier = modifier
                .fillMaxSize()
                .padding(padding),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            when {
                isCalculating -> {
                    LoadingIndicator(
                        modifier = Modifier.fillMaxSize(),
                        message = loadingMessage
                    )
                }
                isReportView && reportContent != null -> {
                    reportContent()
                }
                keypadContent != null -> {
                    ResponsiveCalculatorLayout(
                        displayContent = displayContent,
                        keypadContent = keypadContent
                    )
                }
                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            displayContent()
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}
