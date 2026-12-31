package com.xemophon.aljabr.modules.calculus.limits

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xemophon.aljabr.ui.components.buttons.AdvancedButtonsGrid
import com.xemophon.aljabr.ui.components.buttons.AdvancedGridMode
import com.xemophon.aljabr.ui.components.buttons.CalcButtonAction
import com.xemophon.aljabr.ui.components.buttons.LimitType
import com.xemophon.aljabr.ui.components.engine.CalcBoxViewModel
import com.xemophon.aljabr.ui.components.engine.CalculatorFocus
import com.xemophon.aljabr.ui.components.engine.CalculatorMode
import com.xemophon.aljabr.ui.components.input.MathEditableText
import com.xemophon.aljabr.ui.components.input.mathHardwareKeyHandler
import com.xemophon.aljabr.ui.components.screens.CalculatorScaffold
import com.xemophon.aljabr.ui.components.screens.ResponsiveCalculatorLayout
import com.xemophon.aljabr.ui.theme.AlJabrTheme

@Composable
fun Limits(onOpenDrawer: () -> Unit) {
    val viewModel: CalcBoxViewModel = viewModel()

    LaunchedEffect(Unit) {
        viewModel.calculatorMode = CalculatorMode.LIMITS
    }

    LimitsContent(
        displayText = viewModel.displayText,
        targetText = viewModel.targetText,
        resultText = viewModel.resultText,
        currentFocus = viewModel.currentFocus,
        limitType = viewModel.limitType,
        cursorIndex = viewModel.cursorIndex,
        onFocusChange = { viewModel.setFocus(it) },
        onCursorIndexChange = { viewModel.updateCursorIndex(it) },
        onAction = { viewModel.handleAction(it) },
        onOpenDrawer = onOpenDrawer,
    )
}

@Composable
fun LimitsContent(
    displayText: String,
    targetText: String,
    resultText: String,
    currentFocus: CalculatorFocus,
    limitType: LimitType,
    cursorIndex: Int,
    onFocusChange: (CalculatorFocus) -> Unit,
    onCursorIndexChange: (Int) -> Unit,
    onAction: (CalcButtonAction) -> Unit,
    onOpenDrawer: () -> Unit
) {
    CalculatorScaffold(
        title = { Text("Limits") },
        onOpenDrawer = onOpenDrawer
    ) { padding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .mathHardwareKeyHandler(onAction),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            ResponsiveCalculatorLayout(
                portraitKeypadFraction = 0.62f,
                displayContent = {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        LimitDisplay(
                            expression = displayText,
                            target = targetText,
                            result = resultText,
                            focus = currentFocus,
                            cursorIndex = cursorIndex,
                            onFocusChange = onFocusChange,
                            onCursorIndexChange = onCursorIndexChange
                        )
                    }
                },
                keypadContent = {
                    AdvancedButtonsGrid(
                        modifier = Modifier.fillMaxSize(),
                        gridMode = AdvancedGridMode.Limits(limitType),
                        onAction = onAction
                    )
                }
            )
        }
    }
}

@Composable
fun LimitDisplay(
    expression: String,
    target: String,
    result: String,
    focus: CalculatorFocus,
    cursorIndex: Int,
    onFocusChange: (CalculatorFocus) -> Unit,
    onCursorIndexChange: (Int) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        if (result.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clickable { onFocusChange(CalculatorFocus.TARGET) }
                        .padding(4.dp)
                ) {
                    Text(
                        text = "lim",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = if (focus == CalculatorFocus.TARGET) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "x ➔ ",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (focus == CalculatorFocus.TARGET) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            fontSize = 18.sp
                        )
                        Text(
                            text = target.ifEmpty { "a" },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (focus == CalculatorFocus.TARGET) FontWeight.Bold else FontWeight.Normal,
                            color = if (focus == CalculatorFocus.TARGET) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            fontSize = 18.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Box(modifier = Modifier.padding(8.dp)) {
                    val base = if (expression == "0") "" else expression
                    MathEditableText(
                        text = base,
                        placeholder = "f(x)",
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = if (base.length > 10) 30.sp else 44.sp,
                            fontWeight = if (focus == CalculatorFocus.EXPRESSION) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (focus == CalculatorFocus.EXPRESSION) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        cursorIndex = if (focus == CalculatorFocus.EXPRESSION && cursorIndex != -1) cursorIndex.coerceIn(0, base.length) else -1,
                        showCursor = focus == CalculatorFocus.EXPRESSION && cursorIndex != -1,
                        maxLines = 1,
                        softWrap = false,
                        onTap = { onFocusChange(CalculatorFocus.EXPRESSION) },
                        onCursorIndexChange = { idx ->
                            onFocusChange(CalculatorFocus.EXPRESSION)
                            onCursorIndexChange(idx)
                        }
                    )
                }
            }
        } else {
            Text(
                text = result,
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                autoSize = TextAutoSize.StepBased(
                    minFontSize = 20.sp,
                    maxFontSize = 56.sp,
                    stepSize = 2.sp
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun LimitPreview() {
    AlJabrTheme {
        var displayText by remember { mutableStateOf("sin(x)/x") }
        var targetText by remember { mutableStateOf("0") }
        var resultText by remember { mutableStateOf("1") }
        var currentFocus by remember { mutableStateOf(CalculatorFocus.EXPRESSION) }
        var limitType by remember { mutableStateOf(LimitType.FINITE) }
        var cursorIndex by remember { mutableIntStateOf(8) }

        LimitsContent(
            displayText = displayText,
            targetText = targetText,
            resultText = resultText,
            currentFocus = currentFocus,
            limitType = limitType,
            cursorIndex = cursorIndex,
            onFocusChange = { currentFocus = it },
            onCursorIndexChange = { cursorIndex = it },
            onAction = { action ->
                when (action) {
                    is CalcButtonAction.Symbol -> {
                        if (currentFocus == CalculatorFocus.EXPRESSION) {
                            displayText += action.formula
                        } else {
                            targetText += action.formula
                        }
                    }
                    is CalcButtonAction.Limits -> {
                        limitType = action.type
                        if (action.type == LimitType.INFINITE) targetText = "∞"
                    }
                    is CalcButtonAction.Clear -> {
                        displayText = ""
                        targetText = ""
                        resultText = ""
                    }
                    else -> {}
                }
            },
            onOpenDrawer = {}
        )
    }
}
