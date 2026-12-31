package com.xemophon.aljabr.modules.algebra.polynomials

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xemophon.aljabr.ui.components.buttons.CalcButtonAction
import com.xemophon.aljabr.ui.components.buttons.ShortCalcButtons
import com.xemophon.aljabr.ui.components.buttons.ShortGridMode
import com.xemophon.aljabr.ui.components.engine.CalcBox
import com.xemophon.aljabr.ui.components.engine.CalcBoxViewModel
import com.xemophon.aljabr.ui.components.engine.CalculatorMode
import com.xemophon.aljabr.ui.components.input.mathHardwareKeyHandler
import com.xemophon.aljabr.ui.components.screens.CalculatorScaffold
import com.xemophon.aljabr.ui.components.screens.PolynomialReport
import com.xemophon.aljabr.ui.components.screens.PolynomialResult
import com.xemophon.aljabr.ui.components.screens.ResponsiveCalculatorLayout

@Composable
fun PolyCalc(
    viewModel: CalcBoxViewModel = viewModel(),
    onOpenDrawer: () -> Unit
) {
    LaunchedEffect(Unit) {
        viewModel.calculatorMode = CalculatorMode.POLYNOMIALS
    }

    BackHandler(enabled = viewModel.polynomialResult != null) {
        viewModel.handleAction(CalcButtonAction.Clear)
    }

    PolyContent(
        displayText = viewModel.displayText,
        resultText = viewModel.resultText,
        cursorIndex = viewModel.cursorIndex,
        polynomialResult = viewModel.polynomialResult,
        onUpdateCursorIndex = { viewModel.updateCursorIndex(it) },
        onAction = { viewModel.handleAction(it) },
        onOpenDrawer = onOpenDrawer
    )
}

@Composable
fun PolyContent(
    displayText: String,
    resultText: String,
    cursorIndex: Int,
    polynomialResult: PolynomialResult? = null,
    onUpdateCursorIndex: (Int) -> Unit,
    onAction: (CalcButtonAction) -> Unit,
    onOpenDrawer: () -> Unit
) {
    CalculatorScaffold(
        title = { Text("Polynomial Solver") },
        onOpenDrawer = onOpenDrawer,
    ) { padding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .mathHardwareKeyHandler(onAction),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            if (polynomialResult != null) {
                PolynomialReport(
                    result = polynomialResult,
                    onClear = { onAction(CalcButtonAction.Clear) }
                )
            } else {
                ResponsiveCalculatorLayout(
                    portraitKeypadFraction = 0.56f,
                    displayContent = {
                        CalcBox(
                            expression = displayText,
                            result = resultText,
                            cursorIndex = cursorIndex,
                            onCursorIndexChange = onUpdateCursorIndex,
                            modifier = Modifier.fillMaxSize()
                        )
                    },
                    keypadContent = {
                        ShortCalcButtons(
                            modifier = Modifier.fillMaxSize(),
                            gridMode = ShortGridMode.Polynomials,
                            onAction = onAction
                        )
                    }
                )
            }
        }
    }
}
