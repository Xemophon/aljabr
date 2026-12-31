package com.xemophon.aljabr.modules.series.taylor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xemophon.aljabr.data.SymjaUtils
import com.xemophon.aljabr.ui.components.buttons.AdvancedButtonsGrid
import com.xemophon.aljabr.ui.components.buttons.AdvancedGridMode
import com.xemophon.aljabr.ui.components.engine.CalcBoxViewModel
import com.xemophon.aljabr.ui.components.engine.CalculatorFocus
import com.xemophon.aljabr.ui.components.engine.CalculatorMode
import com.xemophon.aljabr.ui.components.input.MathEditableText
import com.xemophon.aljabr.ui.components.input.mathHardwareKeyHandler
import com.xemophon.aljabr.ui.components.screens.CalculatorScaffold
import com.xemophon.aljabr.ui.components.screens.InputFieldSmall
import com.xemophon.aljabr.ui.components.screens.ResponsiveCalculatorLayout
import com.xemophon.aljabr.ui.components.screens.ScrollableLatexView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaylorCalc(onOpenDrawer: () -> Unit) {
    val viewModel: CalcBoxViewModel = viewModel()

    LaunchedEffect(Unit) {
        viewModel.calculatorMode = CalculatorMode.TAYLOR
    }

    CalculatorScaffold(
        title = { Text("Taylor Series Expansion") },
        onOpenDrawer = onOpenDrawer
    ) { padding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .mathHardwareKeyHandler { viewModel.handleAction(it) },
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            ResponsiveCalculatorLayout(
                portraitKeypadFraction = 0.56f,
                displayContent = {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            TaylorDisplay(
                                expression = viewModel.displayText,
                                center = viewModel.targetText,
                                order = viewModel.orderText,
                                result = viewModel.resultText,
                                focus = viewModel.currentFocus,
                                cursorIndex = viewModel.cursorIndex,
                                onFocusChange = { viewModel.setFocus(it) },
                                onCursorIndexChange = { viewModel.updateCursorIndex(it) }
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            InputFieldSmall(
                                label = "Center (a)",
                                value = viewModel.targetText,
                                isFocused = viewModel.currentFocus == CalculatorFocus.TARGET,
                                cursorIndex = -1,
                                modifier = Modifier.weight(1f),
                                onClick = { viewModel.setFocus(CalculatorFocus.TARGET) }
                            )
                            InputFieldSmall(
                                label = "Order (n)",
                                value = viewModel.orderText,
                                isFocused = viewModel.currentFocus == CalculatorFocus.ORDER,
                                cursorIndex = -1,
                                modifier = Modifier.weight(1f),
                                onClick = { viewModel.setFocus(CalculatorFocus.ORDER) }
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                    }
                },
                keypadContent = {
                    AdvancedButtonsGrid(
                        modifier = Modifier.fillMaxSize(),
                        gridMode = AdvancedGridMode.Taylor,
                        onAction = { viewModel.handleAction(it) }
                    )
                }
            )
        }
    }
}

@Composable
fun TaylorDisplay(
    expression: String,
    center: String,
    order: String,
    result: String,
    focus: CalculatorFocus,
    cursorIndex: Int,
    onFocusChange: (CalculatorFocus) -> Unit,
    onCursorIndexChange: (Int) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        if (result.isEmpty()) {
            val base = if (expression == "0") "" else expression
            Box(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(8.dp)
            ) {
                MathEditableText(
                    text = base,
                    placeholder = "f(x)",
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontSize = if (base.length > 12) 24.sp else 32.sp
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
        } else {
            val aLatex = remember(center) {
                if (center.isBlank() || center == "0") "0" else SymjaUtils.toLaTeX(center)
            }
            val nLatex = remember(order) { order.ifEmpty { "n" } }
            val resultLatex = remember(result) {
                if (result == "Error") "Error" else SymjaUtils.toLaTeX(result)
            }
            val centerTerm = if (center.isBlank() || center == "0") "x" else "(x - $aLatex)"
            val prefix = "\\sum_{k=0}^{$nLatex} \\frac{f^{(k)}($aLatex)}{k!} $centerTerm^k = "

            ScrollableLatexView(
                expression = prefix + resultLatex,
                isAlreadyLatex = true,
                fontSize = if (result.length > 20) 18.sp else 24.sp,
                color = MaterialTheme.colorScheme.primary,
                onClick = { onFocusChange(CalculatorFocus.EXPRESSION) },
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}
