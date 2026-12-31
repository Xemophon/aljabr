package com.xemophon.aljabr.modules.calculus.integrate.standard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xemophon.aljabr.ui.components.buttons.AdvancedButtonsGrid
import com.xemophon.aljabr.ui.components.buttons.AdvancedGridMode
import com.xemophon.aljabr.ui.components.buttons.CalcButtonAction
import com.xemophon.aljabr.ui.components.buttons.IntegralType
import com.xemophon.aljabr.ui.components.engine.CalcBoxViewModel
import com.xemophon.aljabr.ui.components.engine.CalculatorFocus
import com.xemophon.aljabr.ui.components.engine.CalculatorMode
import com.xemophon.aljabr.ui.components.input.MathEditableText
import com.xemophon.aljabr.ui.components.input.mathHardwareKeyHandler
import com.xemophon.aljabr.ui.components.screens.CalculatorScaffold
import com.xemophon.aljabr.ui.components.screens.CalculusStep
import com.xemophon.aljabr.ui.components.screens.ResponsiveCalculatorLayout
import com.xemophon.aljabr.ui.components.screens.ScrollableLatexView
import com.xemophon.aljabr.ui.components.screens.StepsBottomSheet
import com.xemophon.aljabr.ui.theme.AlJabrTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntegCalc(onOpenDrawer: () -> Unit) {
    val viewModel: CalcBoxViewModel = viewModel()

    LaunchedEffect(Unit) {
        viewModel.calculatorMode = CalculatorMode.INTEGRATE
    }

    if (viewModel.showStepsSheet) {
        StepsBottomSheet(
            steps = viewModel.stepsList,
            isCalculating = viewModel.isCalculatingSteps,
            sheetState = rememberModalBottomSheetState(),
            onDismissRequest = { viewModel.showStepsSheet = false },
        )
    }

    IntegCalcContent(
        displayText = viewModel.displayText,
        lowerLimitText = viewModel.lowerLimitText,
        upperLimitText = viewModel.upperLimitText,
        innerLowerLimitText = viewModel.innerLowerLimitText,
        innerUpperLimitText = viewModel.innerUpperLimitText,
        resultText = viewModel.resultText,
        currentFocus = viewModel.currentFocus,
        integType = viewModel.integType,
        integrationAxis = viewModel.integrationAxis,
        cursorIndex = viewModel.cursorIndex,
        steps = viewModel.stepsList,
        isCalculatingSteps = viewModel.isCalculatingSteps,
        onShowStepsClick = { viewModel.showStepsSheet = true },
        onFocusChange = { viewModel.setFocus(it) },
        onCursorIndexChange = { viewModel.updateCursorIndex(it) },
        onAction = { viewModel.handleAction(it) },
        onOpenDrawer = onOpenDrawer
    )
}

@Composable
fun IntegCalcContent(
    displayText: String,
    lowerLimitText: String,
    upperLimitText: String,
    innerLowerLimitText: String = "",
    innerUpperLimitText: String = "",
    resultText: String,
    currentFocus: CalculatorFocus,
    integType: IntegralType,
    integrationAxis: String = "X",
    cursorIndex: Int,
    steps: List<CalculusStep> = emptyList(),
    isCalculatingSteps: Boolean = false,
    onShowStepsClick: () -> Unit = {},
    onFocusChange: (CalculatorFocus) -> Unit,
    onCursorIndexChange: (Int) -> Unit,
    onAction: (CalcButtonAction) -> Unit,
    onOpenDrawer: () -> Unit
) {
    CalculatorScaffold(
        title = { Text("Standard Integration") },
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
                        IntegDisplay(
                            expression = displayText,
                            lower = lowerLimitText,
                            upper = upperLimitText,
                            innerLower = innerLowerLimitText,
                            innerUpper = innerUpperLimitText,
                            result = resultText,
                            focus = currentFocus,
                            integType = integType,
                            integrationAxis = integrationAxis,
                            cursorIndex = cursorIndex,
                            onFocusChange = onFocusChange,
                            onCursorIndexChange = onCursorIndexChange,
                            showStepsButton = steps.isNotEmpty() || isCalculatingSteps,
                            onShowStepsClick = onShowStepsClick
                        )
                    }
                },
                keypadContent = {
                    AdvancedButtonsGrid(
                        modifier = Modifier.fillMaxSize(),
                        gridMode = AdvancedGridMode.Integration1D(integType, integrationAxis),
                        onAction = onAction
                    )
                }
            )
        }
    }
}

@Composable
private fun IntegralSymbolWithBounds(
    upperText: String,
    upperPlaceholder: String,
    lowerText: String,
    lowerPlaceholder: String,
    isUpperFocused: Boolean,
    isLowerFocused: Boolean,
    onUpperClick: () -> Unit,
    onLowerClick: () -> Unit
) {
    Row(
        modifier = Modifier.height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "∫",
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 68.sp),
            color = MaterialTheme.colorScheme.onSurface
        )
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(start = 2.dp, top = 2.dp, bottom = 2.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = upperText.ifEmpty { upperPlaceholder },
                modifier = Modifier
                    .clickable { onUpperClick() }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                fontWeight = if (isUpperFocused) FontWeight.Bold else FontWeight.Normal,
                color = if (isUpperFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = lowerText.ifEmpty { lowerPlaceholder },
                modifier = Modifier
                    .clickable { onLowerClick() }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                fontWeight = if (isLowerFocused) FontWeight.Bold else FontWeight.Normal,
                color = if (isLowerFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun IntegDisplay(
    expression: String,
    lower: String,
    upper: String,
    innerLower: String = "",
    innerUpper: String = "",
    result: String,
    focus: CalculatorFocus,
    integType: IntegralType,
    integrationAxis: String = "X",
    cursorIndex: Int,
    onFocusChange: (CalculatorFocus) -> Unit,
    onCursorIndexChange: (Int) -> Unit,
    showStepsButton: Boolean = false,
    onShowStepsClick: () -> Unit = {}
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
                    when (integType) {
                        IntegralType.INDEFINITE -> {
                            Text(
                                text = "∫",
                                style = MaterialTheme.typography.displayLarge.copy(fontSize = 68.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IntegralType.DOUBLE -> {
                            Text(
                                text = "∫∫",
                                style = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IntegralType.NDOUBLE -> {
                            IntegralSymbolWithBounds(
                                upperText = upper,
                                upperPlaceholder = "b",
                                lowerText = lower,
                                lowerPlaceholder = "a",
                                isUpperFocused = focus == CalculatorFocus.INTEG_UPPER,
                                isLowerFocused = focus == CalculatorFocus.INTEG_LOWER,
                                onUpperClick = { onFocusChange(CalculatorFocus.INTEG_UPPER) },
                                onLowerClick = { onFocusChange(CalculatorFocus.INTEG_LOWER) }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            IntegralSymbolWithBounds(
                                upperText = innerUpper,
                                upperPlaceholder = "d",
                                lowerText = innerLower,
                                lowerPlaceholder = "c",
                                isUpperFocused = focus == CalculatorFocus.INTEG_INNER_UPPER,
                                isLowerFocused = focus == CalculatorFocus.INTEG_INNER_LOWER,
                                onUpperClick = { onFocusChange(CalculatorFocus.INTEG_INNER_UPPER) },
                                onLowerClick = { onFocusChange(CalculatorFocus.INTEG_INNER_LOWER) }
                            )
                        }
                        else -> {
                            IntegralSymbolWithBounds(
                                upperText = upper,
                                upperPlaceholder = "b",
                                lowerText = lower,
                                lowerPlaceholder = "a",
                                isUpperFocused = focus == CalculatorFocus.INTEG_UPPER,
                                isLowerFocused = focus == CalculatorFocus.INTEG_LOWER,
                                onUpperClick = { onFocusChange(CalculatorFocus.INTEG_UPPER) },
                                onLowerClick = { onFocusChange(CalculatorFocus.INTEG_LOWER) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    val base = if (expression == "0") "" else expression
                    val defaultPlaceholder = when (integType) {
                        IntegralType.DOUBLE, IntegralType.NDOUBLE -> "f(x,y)"
                        else -> "f(x)"
                    }
                    val differentialSuffix = when (integType) {
                        IntegralType.DOUBLE, IntegralType.NDOUBLE -> if (integrationAxis == "Y") " ∂x∂y" else " ∂y∂x"
                        else -> " ∂x"
                    }
                    val fontSize = when {
                        base.length > 15 -> 22.sp
                        base.length > 10 -> 30.sp
                        else -> 40.sp
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                    ) {
                        MathEditableText(
                            text = base,
                            placeholder = defaultPlaceholder,
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontSize = fontSize,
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
                        Text(
                            text = differentialSuffix,
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontSize = fontSize,
                                fontWeight = FontWeight.Normal
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                ScrollableLatexView(
                    expression = result,
                    fontSize = if (result.length > 15) 28.sp else 40.sp,
                    color = MaterialTheme.colorScheme.secondary,
                    onClick = { onFocusChange(CalculatorFocus.EXPRESSION) },
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun IntegPreview() {
    AlJabrTheme {
        var displayText by remember { mutableStateOf("x^2") }
        var lowerLimitText by remember { mutableStateOf("0") }
        var upperLimitText by remember { mutableStateOf("1") }
        var resultText by remember { mutableStateOf("") }
        var currentFocus by remember { mutableStateOf(CalculatorFocus.EXPRESSION) }
        var integType by remember { mutableStateOf(IntegralType.DEFINITE) }
        var cursorIndex by remember { mutableIntStateOf(3) }

        IntegCalcContent(
            displayText = displayText,
            lowerLimitText = lowerLimitText,
            upperLimitText = upperLimitText,
            resultText = resultText,
            currentFocus = currentFocus,
            integType = integType,
            cursorIndex = cursorIndex,
            onFocusChange = { currentFocus = it },
            onCursorIndexChange = { cursorIndex = it },
            onAction = { action ->
                when (action) {
                    is CalcButtonAction.Symbol -> {
                        when (currentFocus) {
                            CalculatorFocus.EXPRESSION -> displayText += action.formula
                            CalculatorFocus.INTEG_LOWER -> lowerLimitText += action.formula
                            CalculatorFocus.INTEG_UPPER -> upperLimitText += action.formula
                            else -> {}
                        }
                    }
                    is CalcButtonAction.Integrals -> integType = action.type
                    is CalcButtonAction.Clear -> {
                        displayText = ""
                        lowerLimitText = ""
                        upperLimitText = ""
                        resultText = ""
                    }
                    else -> {}
                }
            },
            onOpenDrawer = {}
        )
    }
}
