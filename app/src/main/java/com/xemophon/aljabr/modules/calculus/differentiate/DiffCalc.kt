package com.xemophon.aljabr.modules.calculus.differentiate

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xemophon.aljabr.modules.algebra.complex.AnalyticRecoveryResult
import com.xemophon.aljabr.modules.algebra.complex.ComplexFuncs
import com.xemophon.aljabr.modules.calculus.integrate.geometric.GeoIntegInputBox
import com.xemophon.aljabr.ui.components.buttons.AdvancedButtonsGrid
import com.xemophon.aljabr.ui.components.buttons.AdvancedGridMode
import com.xemophon.aljabr.ui.components.buttons.ButtonGrid
import com.xemophon.aljabr.ui.components.buttons.CalcButtonAction
import com.xemophon.aljabr.ui.components.buttons.CalcContext
import com.xemophon.aljabr.ui.components.buttons.Constants
import com.xemophon.aljabr.ui.components.buttons.MultipleVariableGrid
import com.xemophon.aljabr.ui.components.buttons.SegmentedToggleButtons
import com.xemophon.aljabr.ui.components.engine.CalcBoxViewModel
import com.xemophon.aljabr.ui.components.engine.CalculatorFocus
import com.xemophon.aljabr.ui.components.engine.CalculatorMode
import com.xemophon.aljabr.ui.components.input.InputConfig
import com.xemophon.aljabr.ui.components.input.InputState
import com.xemophon.aljabr.ui.components.input.MathEditableText
import com.xemophon.aljabr.ui.components.input.MathInputHandler
import com.xemophon.aljabr.ui.components.input.mathHardwareKeyHandler
import com.xemophon.aljabr.ui.components.screens.AnalyticRecoveryReport
import com.xemophon.aljabr.ui.components.screens.AnalysisReport
import com.xemophon.aljabr.ui.components.screens.AnalysisResult
import com.xemophon.aljabr.ui.components.screens.CalculatorScaffold
import com.xemophon.aljabr.ui.components.screens.CalculusStep
import com.xemophon.aljabr.ui.components.screens.FocusedInputOverlay
import com.xemophon.aljabr.ui.components.screens.LoadingIndicator
import com.xemophon.aljabr.ui.components.screens.ResponsiveCalculatorLayout
import com.xemophon.aljabr.ui.components.screens.ScrollableLatexView
import com.xemophon.aljabr.ui.components.screens.StepsBottomSheet
import com.xemophon.aljabr.ui.theme.AlJabrTheme
import com.xemophon.aljabr.ui.theme.Dimens
import kotlinx.coroutines.launch

private enum class ComplexSubMode(val title: String) {
    ANALYZE("Differentiate & Analyze"),
    RECOVER("Recover f(z) = u + iv")
}

private enum class RecoveryFocus {
    NONE,
    GIVEN_EXPR,
    Z0,
    W0
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiffCalc(onOpenDrawer: () -> Unit) {
    val viewModel: CalcBoxViewModel = viewModel()

    LaunchedEffect(Unit) {
        viewModel.calculatorMode = CalculatorMode.DIFFERENTIATE
    }

    if (viewModel.showStepsSheet) {
        StepsBottomSheet(
            steps = viewModel.stepsList,
            isCalculating = viewModel.isCalculatingSteps,
            sheetState = rememberModalBottomSheetState(),
            onDismissRequest = { viewModel.showStepsSheet = false },
        )
    }

    BackHandler(enabled = viewModel.analysisResult != null) {
        viewModel.handleAction(CalcButtonAction.Clear)
    }

    DiffCalcContent(
        displayText = viewModel.displayText,
        cursorIndex = viewModel.cursorIndex,
        resultText = viewModel.resultText,
        diffGridMode = viewModel.diffGridMode,
        analysisResult = viewModel.analysisResult,
        steps = viewModel.stepsList,
        isCalculating = viewModel.isCalculating,
        isCalculatingSteps = viewModel.isCalculatingSteps,
        onShowStepsClick = { viewModel.showStepsSheet = true },
        onFocusChange = { viewModel.setFocus(it) },
        onCursorIndexChange = { viewModel.updateCursorIndex(it) },
        onRunAnalysis = { viewModel.runFullAnalysis() },
        onAction = { viewModel.handleAction(it) },
        onOpenDrawer = onOpenDrawer
    )
}

@Composable
fun DiffCalcContent(
    displayText: String,
    cursorIndex: Int,
    resultText: String = "",
    diffGridMode: String,
    analysisResult: AnalysisResult?,
    steps: List<CalculusStep> = emptyList(),
    isCalculating: Boolean = false,
    isCalculatingSteps: Boolean = false,
    onShowStepsClick: () -> Unit = {},
    onFocusChange: (CalculatorFocus) -> Unit,
    onCursorIndexChange: (Int) -> Unit,
    onRunAnalysis: () -> Unit = {},
    onAction: (CalcButtonAction) -> Unit,
    onOpenDrawer: () -> Unit
) {
    // PDF §2.1: Analytic Function Recovery state when in Complex mode
    var complexSubMode by remember { mutableStateOf(ComplexSubMode.ANALYZE) }
    var recoveryIsRealPart by remember { mutableStateOf(true) }
    var recoveryExpr by remember { mutableStateOf("x^2 - y^2") }
    var recoveryZ0 by remember { mutableStateOf("0") }
    var recoveryW0 by remember { mutableStateOf("3*i") }
    var recoveryFocus by remember { mutableStateOf(RecoveryFocus.NONE) }
    var recoveryCursor by remember { mutableIntStateOf(0) }
    var recoveryResult by remember { mutableStateOf<AnalyticRecoveryResult?>(null) }
    var isRecovering by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(diffGridMode) {
        if (diffGridMode != "Complex") {
            complexSubMode = ComplexSubMode.ANALYZE
            recoveryFocus = RecoveryFocus.NONE
            recoveryResult = null
        }
    }

    BackHandler(enabled = recoveryResult != null || recoveryFocus != RecoveryFocus.NONE) {
        when {
            recoveryFocus != RecoveryFocus.NONE -> recoveryFocus = RecoveryFocus.NONE
            recoveryResult != null -> recoveryResult = null
        }
    }

    fun getRecoveryActiveText(): String = when (recoveryFocus) {
        RecoveryFocus.GIVEN_EXPR -> recoveryExpr
        RecoveryFocus.Z0 -> recoveryZ0
        RecoveryFocus.W0 -> recoveryW0
        RecoveryFocus.NONE -> ""
    }

    fun setRecoveryActiveText(text: String, newCursor: Int) {
        when (recoveryFocus) {
            RecoveryFocus.GIVEN_EXPR -> recoveryExpr = text
            RecoveryFocus.Z0 -> recoveryZ0 = text
            RecoveryFocus.W0 -> recoveryW0 = text
            RecoveryFocus.NONE -> {}
        }
        recoveryCursor = newCursor
    }

    fun runRecovery() {
        recoveryFocus = RecoveryFocus.NONE
        scope.launch {
            isRecovering = true
            try {
                recoveryResult = ComplexFuncs.reconstructAnalyticFunction(
                    expression = recoveryExpr,
                    isRealPart = recoveryIsRealPart,
                    z0 = recoveryZ0.ifBlank { null },
                    w0 = recoveryW0.ifBlank { null }
                )
            } finally {
                isRecovering = false
            }
        }
    }

    CalculatorScaffold(
        title = {
            Text(
                if (diffGridMode == "Complex" && complexSubMode == ComplexSubMode.RECOVER) {
                    "Analytic Function Recovery"
                } else {
                    "Differentiate"
                }
            )
        },
        onOpenDrawer = onOpenDrawer
    ) { padding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .mathHardwareKeyHandler(onAction),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            when {
                isCalculating || isCalculatingSteps || isRecovering -> {
                    LoadingIndicator(
                        modifier = Modifier.fillMaxSize(),
                        message = when {
                            isRecovering -> "Reconstructing Analytic Function..."
                            diffGridMode == "Complex" -> "Computing Complex Derivative..."
                            else -> "Calculating Derivative..."
                        }
                    )
                }
                recoveryResult != null -> {
                    AnalyticRecoveryReport(
                        result = recoveryResult!!,
                        onClear = { recoveryResult = null }
                    )
                }
                analysisResult != null -> {
                    AnalysisReport(
                        result = analysisResult,
                        steps = steps,
                        isCalculatingSteps = isCalculatingSteps,
                        onShowStepsClick = onShowStepsClick,
                        onClear = { onAction(CalcButtonAction.Clear) }
                    )
                }
                diffGridMode == "Complex" && complexSubMode == ComplexSubMode.RECOVER -> {
                    // Dedicated PDF §2.1 Analytic Function Recovery form
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SegmentedToggleButtons(
                            options = ComplexSubMode.entries.map { it to it.title },
                            selectedOption = complexSubMode,
                            onOptionSelected = { complexSubMode = it }
                        )

                        SegmentedToggleButtons(
                            options = listOf(true to "Given u(x, y) [Real]", false to "Given v(x, y) [Imag]"),
                            selectedOption = recoveryIsRealPart,
                            onOptionSelected = { recoveryIsRealPart = it }
                        )

                        GeoIntegInputBox(
                            label = if (recoveryIsRealPart) "Real Part u(x, y)" else "Imaginary Part v(x, y)",
                            value = recoveryExpr,
                            placeholder = if (recoveryIsRealPart) "x^2 - y^2" else "2*x*y",
                            isFocused = recoveryFocus == RecoveryFocus.GIVEN_EXPR,
                            cursorIndex = if (recoveryFocus == RecoveryFocus.GIVEN_EXPR) recoveryCursor else -1,
                            onClick = {
                                recoveryFocus = RecoveryFocus.GIVEN_EXPR
                                recoveryCursor = recoveryExpr.length
                            },
                            prefixText = if (recoveryIsRealPart) "u = " else "v = "
                        )

                        Text(
                            text = "Optional Initial Condition  f(z₀) = w₀  (determines C)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GeoIntegInputBox(
                                label = "z₀ (e.g. 0 or 1+i)",
                                value = recoveryZ0,
                                placeholder = "optional",
                                isFocused = recoveryFocus == RecoveryFocus.Z0,
                                cursorIndex = if (recoveryFocus == RecoveryFocus.Z0) recoveryCursor else -1,
                                onClick = {
                                    recoveryFocus = RecoveryFocus.Z0
                                    recoveryCursor = recoveryZ0.length
                                },
                                modifier = Modifier.weight(1f)
                            )
                            GeoIntegInputBox(
                                label = "w₀ = f(z₀)",
                                value = recoveryW0,
                                placeholder = "optional",
                                isFocused = recoveryFocus == RecoveryFocus.W0,
                                cursorIndex = if (recoveryFocus == RecoveryFocus.W0) recoveryCursor else -1,
                                onClick = {
                                    recoveryFocus = RecoveryFocus.W0
                                    recoveryCursor = recoveryW0.length
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = { runRecovery() },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Icon(Icons.Default.Calculate, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Recover f(z)")
                            }
                            Button(
                                onClick = {
                                    recoveryExpr = ""
                                    recoveryZ0 = ""
                                    recoveryW0 = ""
                                    recoveryResult = null
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                )
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Clear")
                            }
                        }
                    }
                }
                else -> {
                    ResponsiveCalculatorLayout(
                        portraitKeypadFraction = 0.62f,
                        displayContent = {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (diffGridMode == "Complex") {
                                    SegmentedToggleButtons(
                                        options = ComplexSubMode.entries.map { it to it.title },
                                        selectedOption = complexSubMode,
                                        onOptionSelected = { complexSubMode = it },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    DiffDisplay(
                                        expression = displayText,
                                        result = resultText,
                                        diffGridMode = diffGridMode,
                                        cursorIndex = cursorIndex,
                                        onFocusChange = onFocusChange,
                                        onCursorIndexChange = onCursorIndexChange,
                                        showStepsButton = steps.isNotEmpty() || isCalculatingSteps,
                                        onShowStepsClick = onShowStepsClick,
                                        onRunAnalysis = onRunAnalysis
                                    )
                                }
                            }
                        },
                        keypadContent = {
                            AdvancedButtonsGrid(
                                modifier = Modifier.fillMaxSize(),
                                gridMode = AdvancedGridMode.Differentiation(diffGridMode),
                                onAction = onAction
                            )
                        }
                    )
                }
            }
        }
    }

    // Focused input overlay for Analytic Recovery fields
    if (diffGridMode == "Complex" && complexSubMode == ComplexSubMode.RECOVER && recoveryFocus != RecoveryFocus.NONE && recoveryResult == null && !isRecovering) {
        val focusList = listOf(RecoveryFocus.GIVEN_EXPR, RecoveryFocus.Z0, RecoveryFocus.W0)
        val overrides = if (recoveryFocus == RecoveryFocus.GIVEN_EXPR) {
            emptyMap()
        } else {
            mapOf(
                (0 to 0) to CalcButtonAction.Constant("i", Constants.I),
                (0 to 1) to CalcButtonAction.Symbol("("),
                (0 to 2) to CalcButtonAction.Symbol(")"),
                (0 to 3) to CalcButtonAction.Clear
            )
        }

        FocusedInputOverlay(
            value = getRecoveryActiveText(),
            title = when (recoveryFocus) {
                RecoveryFocus.GIVEN_EXPR -> if (recoveryIsRealPart) "Editing u(x, y)" else "Editing v(x, y)"
                RecoveryFocus.Z0 -> "Editing z₀"
                RecoveryFocus.W0 -> "Editing w₀ = f(z₀)"
                RecoveryFocus.NONE -> ""
            },
            placeholder = when (recoveryFocus) {
                RecoveryFocus.GIVEN_EXPR -> if (recoveryIsRealPart) "x^2 - y^2" else "2*x*y"
                RecoveryFocus.Z0 -> "0"
                RecoveryFocus.W0 -> "3*i"
                RecoveryFocus.NONE -> ""
            },
            cursorIndex = recoveryCursor,
            onCursorIndexChange = { recoveryCursor = it.coerceIn(0, getRecoveryActiveText().length) },
            onDismiss = { recoveryFocus = RecoveryFocus.NONE },
            onPrev = {
                val idx = focusList.indexOf(recoveryFocus)
                recoveryFocus = focusList[if (idx <= 0) focusList.lastIndex else idx - 1]
                recoveryCursor = getRecoveryActiveText().length
            },
            onNext = {
                val idx = focusList.indexOf(recoveryFocus)
                recoveryFocus = focusList[(idx + 1) % focusList.size]
                recoveryCursor = getRecoveryActiveText().length
            },
            keypadContent = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = Dimens.PaddingCompact, vertical = Dimens.PaddingSmall),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpacingCompact)
                ) {
                    ButtonGrid(
                        gridData = MultipleVariableGrid,
                        isExpanded = true,
                        spacing = Dimens.SpacingCompact,
                        onAction = { act ->
                            when (act) {
                                is CalcButtonAction.Clear -> setRecoveryActiveText("", 0)
                                is CalcButtonAction.Done -> recoveryFocus = RecoveryFocus.NONE
                                is CalcButtonAction.Calculate -> runRecovery()
                                else -> {
                                    val st = MathInputHandler.reduce(
                                        state = InputState(getRecoveryActiveText(), recoveryCursor),
                                        action = act,
                                        config = InputConfig.EmptyExpression
                                    )
                                    setRecoveryActiveText(st.text, st.cursorIndex)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        buttonModifier = Modifier.fillMaxHeight(),
                        overrides = overrides,
                        calcContext = CalcContext.COMPLEX_DIFF
                    )
                }
            }
        )
    }
}

@Composable
fun DiffDisplay(
    expression: String,
    result: String = "",
    diffGridMode: String,
    cursorIndex: Int,
    onFocusChange: (CalculatorFocus) -> Unit,
    onCursorIndexChange: (Int) -> Unit,
    showStepsButton: Boolean = false,
    onShowStepsClick: () -> Unit = {},
    onRunAnalysis: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        if (showStepsButton) {
            IconButton(
                onClick = onShowStepsClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.List,
                    contentDescription = "Show Steps",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (result.isEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    // Fraction notation d/dx or ∂/∂z
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (diffGridMode == "Single") "d" else "∂",
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Box(
                            modifier = Modifier
                                .width(32.dp)
                                .height(2.dp)
                                .background(MaterialTheme.colorScheme.onSurface)
                        )
                        Text(
                            text = when (diffGridMode) {
                                "Single" -> "dx"
                                "Complex" -> "∂z"
                                else -> "∂f"
                            },
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "[",
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                            val base = if (expression == "0") "" else expression
                            MathEditableText(
                                text = base,
                                placeholder = if (diffGridMode == "Complex") "f(z)" else "f(x)",
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontSize = if (base.length > 10) 28.sp else 40.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                cursorIndex = if (cursorIndex != -1) cursorIndex.coerceIn(0, base.length) else -1,
                                showCursor = cursorIndex != -1,
                                maxLines = 1,
                                softWrap = false,
                                onTap = { onFocusChange(CalculatorFocus.EXPRESSION) },
                                onCursorIndexChange = { idx ->
                                    onFocusChange(CalculatorFocus.EXPRESSION)
                                    onCursorIndexChange(idx)
                                }
                            )
                        }

                        Text(
                            text = "]",
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ScrollableLatexView(
                        expression = result,
                        fontSize = if (result.length > 15) 24.sp else 32.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(16.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    ElevatedCard(
                        onClick = onRunAnalysis,
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Text(
                            text = "View Detailed Analysis",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun DiffPreview() {
    AlJabrTheme {
        var displayText by remember { mutableStateOf("x^2") }
        var cursorIndex by remember { mutableIntStateOf(3) }
        var diffGridMode by remember { mutableStateOf("Single") }

        DiffCalcContent(
            displayText = displayText,
            cursorIndex = cursorIndex,
            resultText = "",
            diffGridMode = diffGridMode,
            analysisResult = null,
            onFocusChange = {},
            onCursorIndexChange = { cursorIndex = it },
            onRunAnalysis = {},
            onAction = { action ->
                when (action) {
                    is CalcButtonAction.Symbol -> {
                        displayText += action.formula
                        cursorIndex = displayText.length
                    }
                    is CalcButtonAction.Differentiate -> diffGridMode = "Multiple"
                    is CalcButtonAction.DifferentiateSingle -> diffGridMode = "Single"
                    is CalcButtonAction.Clear -> {
                        displayText = ""
                        cursorIndex = 0
                    }
                    else -> {}
                }
            },
            onOpenDrawer = {}
        )
    }
}
