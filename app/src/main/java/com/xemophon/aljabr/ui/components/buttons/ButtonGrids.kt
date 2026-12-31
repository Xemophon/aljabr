package com.xemophon.aljabr.ui.components.buttons

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring.StiffnessLow
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xemophon.aljabr.ui.theme.Dimens

@Composable
private fun CalcButtonSheet(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(spacing: Dp, isCompact: Boolean) -> Unit
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.inversePrimary,
        shape = AbsoluteRoundedCornerShape(
            topLeft = Dimens.LandingPageCornerRadius,
            topRight = Dimens.LandingPageCornerRadius
        )
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isCompact = maxHeight < 360.dp || maxWidth < 340.dp
            val pad = if (isCompact) Dimens.PaddingCompact else Dimens.PaddingNormal
            val spacing = if (isCompact) Dimens.SpacingCompact else Dimens.SpacingSmall

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = pad, vertical = pad),
                verticalArrangement = Arrangement.spacedBy(spacing)
            ) {
                content(spacing, isCompact)
            }
        }
    }
}

sealed class ShortGridMode {
    data object Convertor : ShortGridMode()
    data object Polynomials : ShortGridMode()
    data class BDE(val isSecondary: Boolean = false) : ShortGridMode()
    data object Limits : ShortGridMode()
    data object Functions : ShortGridMode()
    data object Distributions : ShortGridMode()
    data object Descriptives : ShortGridMode()
}

@Composable
fun ShortCalcButtons(
    modifier: Modifier = Modifier,
    gridMode: ShortGridMode,
    overrides: Map<Pair<Int, Int>, CalcButtonAction> = emptyMap(),
    onAction: (CalcButtonAction) -> Unit,
) {
    CalcButtonSheet(modifier.fillMaxHeight()) { spacing, _ ->
        val selectedGrid = when (gridMode) {
            ShortGridMode.Descriptives -> NumberButtonGrid
            ShortGridMode.Distributions -> NumberButtonGrid
            is ShortGridMode.BDE -> if (gridMode.isSecondary) BdeSecondaryGrid else BdePrimaryGrid
            else -> ShortButtonGrid
        }

        val defaultOverrides = when (gridMode) {
            ShortGridMode.Convertor -> mapOf((0 to 1) to CalcButtonAction.Constant("φ", Constants.PHI))
            ShortGridMode.Polynomials -> mapOf(
                (0 to 0) to CalcButtonAction.Variable("x", Variables.X),
                (0 to 1) to CalcButtonAction.Symbol("( )"),
                (0 to 2) to CalcButtonAction.Symbol("^"),
                (4 to 3) to CalcButtonAction.Calculate,
                (3 to 3) to CalcButtonAction.Symbol("+"),
                (2 to 3) to CalcButtonAction.Symbol("-"),
                (1 to 3) to CalcButtonAction.Symbol("×", "*"),
                (0 to 3) to CalcButtonAction.Symbol("÷", "/")
            )
            is ShortGridMode.BDE -> emptyMap()
            ShortGridMode.Distributions -> mapOf(
                (0 to 1) to CalcButtonAction.Symbol("%"),
                (0 to 2) to CalcButtonAction.Done
            )
            ShortGridMode.Descriptives -> mapOf(
                (0 to 2) to CalcButtonAction.Done
            )
            ShortGridMode.Functions -> mapOf(
                (0 to 0) to CalcButtonAction.Variable("x", Variables.X),
                (0 to 2) to CalcButtonAction.Symbol("( )"),
                (0 to 1) to CalcButtonAction.Constant("π", Constants.PI),
                (0 to 3) to CalcButtonAction.Symbol("^"),
            )
            else -> emptyMap()
        }

        ButtonGrid(
            gridData = selectedGrid,
            modifier = Modifier.weight(1f),
            calcContext = when (gridMode) {
                ShortGridMode.Polynomials -> CalcContext.POLYNOMIALS
                ShortGridMode.Functions -> CalcContext.POLYNOMIALS
                is ShortGridMode.BDE -> CalcContext.BDE
                else -> CalcContext.BASIC
            },
            isExpanded = true,
            spacing = spacing,
            onAction = onAction,
            buttonModifier = Modifier.fillMaxHeight(),
            overrides = defaultOverrides + overrides
        )
    }
}

@Composable
fun CalcButtons(
    modifier: Modifier = Modifier,
    isExpanded: Boolean = false,
    useRadians: Boolean = false,
    onToggleExpand: () -> Unit,
    onToggleAngleUnit: () -> Unit,
    onAction: (CalcButtonAction) -> Unit
) {
    val transition = updateTransition(targetState = isExpanded, label = "ScientificTransition")
    val expandFraction by transition.animateFloat(
        transitionSpec = {
            spring(stiffness = StiffnessLow, dampingRatio = 0.8f)
        },
        label = "ExpandFraction"
    ) { state ->
        if (state) 1f else 0f
    }

    CalcButtonSheet(modifier) { spacing, isCompact ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(
                spacing,
                Alignment.CenterHorizontally
            )
        ) {
            Button(
                onClick = onToggleExpand,
                contentPadding = PaddingValues(
                    horizontal = if (isCompact) 14.dp else 20.dp,
                    vertical = if (isCompact) 6.dp else 8.dp
                ),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                )
            ) {
                AnimatedContent(
                    targetState = if (isExpanded) "Standard" else "Scientific",
                    transitionSpec = {
                        fadeIn() togetherWith fadeOut()
                    },
                    label = "ToggleButtonText"
                ) { targetText ->
                    Text(
                        text = targetText,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = if (isCompact) 14.sp else Dimens.TextSizeToggle,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            AnimatedVisibility(visible = isExpanded) {
                AngleUnitSwitch(
                    modifier = Modifier.padding(start = spacing),
                    useRadians = useRadians,
                    onToggleAngleUnit = onToggleAngleUnit
                )
            }
        }

        // Height-budgeted container so 5 standard rows + 2 animated scientific rows
        // always fit cleanly inside the keypad sheet on every screen size and orientation.
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val standardRows = StandardButtonsGrid.size
            val sciRows = ScientificButtonsGrid.size
            val effectiveRows = standardRows + sciRows * expandFraction
            val totalSpacing = spacing * (standardRows - 1 + sciRows * expandFraction)
            val availableHeight = (maxHeight - totalSpacing).coerceAtLeast(160.dp)
            val rowHeight = (availableHeight / effectiveRows)
                .coerceIn(Dimens.KeypadRowMinHeight.coerceAtMost(availableHeight / effectiveRows), Dimens.KeypadRowMaxHeightStandard)
            val sciRowHeight = (rowHeight * 0.9f).coerceAtLeast(32.dp)

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(spacing, Alignment.Bottom)
            ) {
                if (expandFraction > 0.01f) {
                    Layout(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clipToBounds()
                            .graphicsLayer { alpha = expandFraction },
                        content = {
                            Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                                ButtonGrid(
                                    gridData = ScientificButtonsGrid,
                                    modifier = Modifier.height(sciRowHeight),
                                    isExpanded = true,
                                    spacing = spacing,
                                    onAction = onAction,
                                    buttonModifier = Modifier.fillMaxHeight(),
                                    calcContext = CalcContext.BASIC
                                )
                            }
                        }
                    ) { measurables, constraints ->
                        val placeable = measurables.first().measure(constraints)
                        val animatedHeight = (placeable.height * expandFraction).toInt()

                        layout(placeable.width, animatedHeight) {
                            val yOffset = animatedHeight - placeable.height
                            placeable.placeRelative(0, yOffset)
                        }
                    }
                }

                ButtonGrid(
                    gridData = StandardButtonsGrid,
                    modifier = Modifier.weight(1f),
                    isExpanded = isExpanded,
                    spacing = spacing,
                    onAction = onAction,
                    buttonModifier = Modifier.fillMaxHeight(),
                    calcContext = CalcContext.BASIC
                )
            }
        }
    }
}

sealed class AdvancedGridMode {
    data class Limits(val currentType: LimitType) : AdvancedGridMode()
    data class Integration1D(val currentType: IntegralType, val axis: String = "X") : AdvancedGridMode()
    data class Differentiation(val currentMode: String) : AdvancedGridMode()
    data class Laplace(val currentMode: String) : AdvancedGridMode()
    data object Taylor : AdvancedGridMode()
    data object Graph : AdvancedGridMode()
}

@Composable
fun AdvancedButtonsGrid(
    modifier: Modifier = Modifier,
    gridMode: AdvancedGridMode,
    onSecondaryAction: (() -> Unit)? = null,
    onAction: (CalcButtonAction) -> Unit
) = CalcButtonSheet(modifier) { spacing, isCompact ->
    val selectedGrid = when (gridMode) {
        is AdvancedGridMode.Differentiation -> if (gridMode.currentMode == "Single") SingleVariableGrid else MultipleVariableGrid
        is AdvancedGridMode.Integration1D -> if (
            gridMode.currentType == IntegralType.DOUBLE ||
            gridMode.currentType == IntegralType.NDOUBLE
        ) MultipleVariableGrid else SingleVariableGrid
        is AdvancedGridMode.Graph -> MultipleVariableGrid
        else -> SingleVariableGrid
    }

    val buttons = mutableListOf<@Composable () -> Unit>()

    when (gridMode) {
        is AdvancedGridMode.Graph -> {
            buttons.add {
                Button(
                    onClick = { onSecondaryAction?.invoke() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = if (isCompact) 4.dp else 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Graph",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 16.sp, stepSize = 1.sp)
                    )
                }
            }
            buttons.add {
                Button(
                    onClick = { onAction(CalcButtonAction.Clear) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = if (isCompact) 4.dp else 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Clear",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onError,
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 16.sp, stepSize = 1.sp)
                    )
                }
            }
        }

        is AdvancedGridMode.Limits -> {
            buttons.add {
                ModeToggleButton(
                    label = "x ➔ a",
                    isSelected = gridMode.currentType == LimitType.FINITE,
                    isCompact = isCompact,
                    onClick = { onAction(CalcButtonAction.Limits("Finite", LimitType.FINITE)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            buttons.add {
                ModeToggleButton(
                    label = "x ➔ ∞",
                    isSelected = gridMode.currentType == LimitType.INFINITE,
                    isCompact = isCompact,
                    onClick = { onAction(CalcButtonAction.Limits("Infinity", LimitType.INFINITE)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        is AdvancedGridMode.Integration1D -> {
            buttons.add {
                ModeToggleButton(
                    label = "∫",
                    isSelected = gridMode.currentType == IntegralType.INDEFINITE,
                    isCompact = isCompact,
                    onClick = { onAction(CalcButtonAction.Integrals("∫", IntegralType.INDEFINITE)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            buttons.add {
                ModeToggleButton(
                    label = "∫ₐᵇ",
                    isSelected = gridMode.currentType == IntegralType.DEFINITE,
                    isCompact = isCompact,
                    onClick = { onAction(CalcButtonAction.Integrals("∫ab", IntegralType.DEFINITE)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            buttons.add {
                ModeToggleButton(
                    label = if (gridMode.currentType == IntegralType.DOUBLE) "∬ (${if (gridMode.axis == "X") "I" else "II"})" else "∬",
                    isSelected = gridMode.currentType == IntegralType.DOUBLE,
                    isCompact = isCompact,
                    onClick = { onAction(CalcButtonAction.Integrals("∫∫", IntegralType.DOUBLE)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            buttons.add {
                ModeToggleButton(
                    label = if (gridMode.currentType == IntegralType.NDOUBLE) "∬d (${if (gridMode.axis == "X") "I" else "II"})" else "∬d",
                    isSelected = gridMode.currentType == IntegralType.NDOUBLE,
                    isCompact = isCompact,
                    onClick = { onAction(CalcButtonAction.Integrals("∫∫d", IntegralType.NDOUBLE)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        is AdvancedGridMode.Differentiation -> {
            buttons.add {
                ModeToggleButton(
                    label = "∂/∂x",
                    isSelected = gridMode.currentMode == "Single",
                    isCompact = isCompact,
                    onClick = { onAction(CalcButtonAction.DifferentiateSingle("d/dx")) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            buttons.add {
                ModeToggleButton(
                    label = "∂/∂f",
                    isSelected = gridMode.currentMode == "Multiple",
                    isCompact = isCompact,
                    onClick = { onAction(CalcButtonAction.Differentiate("∇f")) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            buttons.add {
                ModeToggleButton(
                    label = "∂/∂z",
                    isSelected = gridMode.currentMode == "Complex",
                    isCompact = isCompact,
                    onClick = { onAction(CalcButtonAction.DifferentiateComplex("Complex")) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        is AdvancedGridMode.Taylor -> {
            /* No extra mode buttons */
        }

        is AdvancedGridMode.Laplace -> {
            buttons.add {
                ModeToggleButton(
                    label = "ℒ",
                    isSelected = gridMode.currentMode == "Laplace",
                    isCompact = isCompact,
                    onClick = { onAction(CalcButtonAction.Laplace("Laplace")) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            buttons.add {
                ModeToggleButton(
                    label = "ℒ⁻¹",
                    isSelected = gridMode.currentMode == "Reverse",
                    isCompact = isCompact,
                    onClick = { onAction(CalcButtonAction.Laplace("Reverse")) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    AdditionalButtons(buttons = buttons)

    ButtonGrid(
        gridData = selectedGrid,
        modifier = Modifier.weight(1f),
        isExpanded = true,
        spacing = spacing,
        onAction = onAction,
        buttonModifier = Modifier.fillMaxHeight(),
        overrides = when (gridMode) {
            is AdvancedGridMode.Graph -> {
                mapOf((6 to 3) to CalcButtonAction.Symbol("="))
            }
            is AdvancedGridMode.Differentiation -> {
                if (gridMode.currentMode == "Complex") {
                    mapOf(
                        (0 to 0) to CalcButtonAction.Variable("z", Variables.Z),
                        (0 to 1) to CalcButtonAction.Constant("i", Constants.I),
                        (0 to 2) to CalcButtonAction.Symbol("( )"),
                        (0 to 3) to CalcButtonAction.Clear
                    )
                } else {
                    emptyMap()
                }
            }
            is AdvancedGridMode.Laplace -> {
                if (gridMode.currentMode == "Reverse") {
                    mapOf((0 to 0) to CalcButtonAction.Variable("p", Variables.P))
                } else {
                    mapOf((0 to 0) to CalcButtonAction.Variable("t", Variables.T))
                }
            }
            else -> emptyMap()
        },
        calcContext = when (gridMode) {
            is AdvancedGridMode.Graph -> CalcContext.GRAPH
            is AdvancedGridMode.Integration1D -> {
                if (selectedGrid == MultipleVariableGrid) CalcContext.MULTI_VARIABLE_INTEGRATION
                else CalcContext.SINGLE_VARIABLE_INTEGRATION
            }
            is AdvancedGridMode.Differentiation -> {
                if (gridMode.currentMode == "Complex") CalcContext.COMPLEX_DIFF
                else if (selectedGrid == MultipleVariableGrid) CalcContext.MULTI_VARIABLE
                else CalcContext.SINGLE_VARIABLE
            }
            else -> {
                if (selectedGrid == MultipleVariableGrid) CalcContext.MULTI_VARIABLE
                else CalcContext.SINGLE_VARIABLE
            }
        }
    )
}

@Composable
private fun ModeToggleButton(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false
) {
    Button(
        onClick = onClick,
        contentPadding = PaddingValues(
            horizontal = if (isCompact) 6.dp else 10.dp,
            vertical = if (isCompact) 4.dp else 8.dp
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (isSelected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant
        ),
        modifier = modifier.heightIn(min = if (isCompact) 36.dp else 40.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 11.sp,
                maxFontSize = if (isCompact) 14.sp else 16.sp,
                stepSize = 1.sp
            )
        )
    }
}

@Composable
fun ButtonGrid(
    gridData: List<List<CalcButtonAction>>,
    modifier: Modifier = Modifier,
    calcContext: CalcContext = CalcContext.BASIC,
    isExpanded: Boolean,
    spacing: Dp = Dimens.SpacingSmall,
    onAction: (CalcButtonAction) -> Unit,
    buttonModifier: Modifier = Modifier,
    overrides: Map<Pair<Int, Int>, CalcButtonAction> = emptyMap()
) {
    val colorScheme = MaterialTheme.colorScheme
    gridData.forEachIndexed { rowIndex, row ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(modifier),
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            row.forEachIndexed { colIndex, action ->
                val baseAction = overrides[rowIndex to colIndex] ?: action
                val colors = remember(baseAction, colorScheme) { getButtonColors(baseAction, colorScheme) }

                CalcButton(
                    action = baseAction,
                    isExpanded = isExpanded,
                    containerColor = colors.containerColor,
                    contentColor = colors.contentColor,
                    modifier = Modifier
                        .weight(1f)
                        .then(buttonModifier),
                    calcContext = calcContext,
                    onActionSelected = onAction,
                    onClick = { onAction(baseAction) }
                )
            }
        }
    }
}

@Composable
private fun AngleUnitSwitch(
    useRadians: Boolean,
    onToggleAngleUnit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)
    ) {
        Switch(
            checked = useRadians,
            onCheckedChange = { onToggleAngleUnit() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.inversePrimary,
                checkedTrackColor = MaterialTheme.colorScheme.onPrimary,
                uncheckedThumbColor = MaterialTheme.colorScheme.secondary,
                uncheckedTrackColor = MaterialTheme.colorScheme.onSecondary,
            ),
            thumbContent = {
                Text(
                    text = if (useRadians) "Rad" else "Deg",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = Dimens.TextSizeSwitchLabel,
                    maxLines = 1,
                    softWrap = false
                )
            }
        )
    }
}

private data class ButtonColorPalette(val containerColor: Color, val contentColor: Color)

private fun getButtonColors(action: CalcButtonAction, colorScheme: ColorScheme): ButtonColorPalette {
    return when (action) {
        is CalcButtonAction.Calculate -> ButtonColorPalette(
            containerColor = colorScheme.primary,
            contentColor = colorScheme.onPrimary
        )

        is CalcButtonAction.Clear, is CalcButtonAction.Backspace -> ButtonColorPalette(
            containerColor = colorScheme.tertiaryContainer,
            contentColor = colorScheme.onTertiaryContainer
        )

        is CalcButtonAction.Symbol -> {
            val text = action.text
            when {
                text == "=" -> ButtonColorPalette(
                    containerColor = colorScheme.primary,
                    contentColor = colorScheme.onPrimary
                )

                text in listOf("÷", "×", "-", "+") -> ButtonColorPalette(
                    containerColor = colorScheme.primaryContainer,
                    contentColor = colorScheme.onPrimaryContainer
                )

                text in listOf("(", ")", "( )", "^", "π", "e", "%") -> ButtonColorPalette(
                    containerColor = colorScheme.secondaryContainer,
                    contentColor = colorScheme.onSecondaryContainer
                )

                text.all { it.isDigit() || it == '.' } -> ButtonColorPalette(
                    containerColor = colorScheme.surfaceContainerHigh,
                    contentColor = colorScheme.onSurface
                )

                else -> ButtonColorPalette(
                    containerColor = colorScheme.secondaryContainer,
                    contentColor = colorScheme.onSecondaryContainer
                )
            }
        }

        is CalcButtonAction.Scientific -> ButtonColorPalette(
            containerColor = colorScheme.secondaryContainer,
            contentColor = colorScheme.onSecondaryContainer
        )

        is CalcButtonAction.Constant -> ButtonColorPalette(
            containerColor = colorScheme.secondaryContainer,
            contentColor = colorScheme.onSecondaryContainer
        )

        is CalcButtonAction.Variable -> ButtonColorPalette(
            containerColor = colorScheme.secondaryContainer,
            contentColor = colorScheme.onSecondaryContainer
        )

        else -> ButtonColorPalette(
            containerColor = colorScheme.surfaceContainerHigh,
            contentColor = colorScheme.onSurface
        )
    }
}
