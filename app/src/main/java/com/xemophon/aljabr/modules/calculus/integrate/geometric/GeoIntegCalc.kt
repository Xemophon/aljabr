package com.xemophon.aljabr.modules.calculus.integrate.geometric

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xemophon.aljabr.ui.components.buttons.ButtonGrid
import com.xemophon.aljabr.ui.components.buttons.CalcButtonAction
import com.xemophon.aljabr.ui.components.buttons.CalcContext
import com.xemophon.aljabr.ui.components.buttons.Constants
import com.xemophon.aljabr.ui.components.buttons.MultipleVariableGrid
import com.xemophon.aljabr.ui.components.buttons.SegmentedToggleButtons
import com.xemophon.aljabr.ui.components.buttons.Variables
import com.xemophon.aljabr.ui.components.screens.CalculatorScaffold
import com.xemophon.aljabr.ui.components.screens.FocusedInputOverlay
import com.xemophon.aljabr.ui.components.screens.GeoIntegReport
import com.xemophon.aljabr.ui.components.screens.LoadingIndicator
import com.xemophon.aljabr.ui.theme.AlJabrTheme
import com.xemophon.aljabr.ui.theme.Dimens

@Composable
fun GeoIntegCalc(
    onOpenDrawer: () -> Unit,
    viewModel: GeoIntegViewModel = viewModel()
) {
    BackHandler(
        enabled = viewModel.geoIntegResult != null ||
            viewModel.isCalculating ||
            viewModel.currentFocus != GeoIntegFocus.NONE
    ) {
        when {
            viewModel.currentFocus != GeoIntegFocus.NONE -> viewModel.dismissFocus()
            else -> viewModel.clearResult()
        }
    }

    CalculatorScaffold(
        title = { Text("Line & Complex Integrals") },
        onOpenDrawer = onOpenDrawer
    ) { padding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            if (viewModel.isCalculating) {
                LoadingIndicator(
                    modifier = Modifier.fillMaxSize(),
                    message = "Evaluating Integral..."
                )
            } else if (viewModel.geoIntegResult != null) {
                GeoIntegReport(
                    result = viewModel.geoIntegResult!!,
                    onClear = { viewModel.clearResult() }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Primary Category Selector: Line I (§3.1) | Line II (§3.2) | Complex (§2.2)
                    SegmentedToggleButtons(
                        options = GeoIntegMode.entries.map { it to it.title },
                        selectedOption = viewModel.mode,
                        onOptionSelected = { viewModel.selectMode(it) }
                    )

                    when (viewModel.mode) {
                        GeoIntegMode.LINE_1 -> Line1Section(viewModel)
                        GeoIntegMode.LINE_2 -> Line2Section(viewModel)
                        GeoIntegMode.COMPLEX_LINE -> ComplexLineSection(viewModel)
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Solve & Clear Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { viewModel.computeResult() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.3f)
                        ) {
                            Icon(Icons.Default.Calculate, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Solve")
                        }

                        Button(
                            onClick = { viewModel.clearAllFields() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear", color = MaterialTheme.colorScheme.onError)
                        }
                    }
                }
            }
        }
    }

    // Focused Input Overlay with context-sensitive keypad
    if (viewModel.currentFocus != GeoIntegFocus.NONE && viewModel.geoIntegResult == null && !viewModel.isCalculating) {
        val keypadOverrides = when (viewModel.currentFocus) {
            GeoIntegFocus.F_Z -> mapOf(
                (0 to 0) to CalcButtonAction.Variable("z", Variables.Z),
                (0 to 1) to CalcButtonAction.Constant("i", Constants.I),
                (0 to 2) to CalcButtonAction.Symbol("( )"),
                (0 to 3) to CalcButtonAction.Clear
            )
            GeoIntegFocus.COMPLEX_Z0, GeoIntegFocus.COMPLEX_Z1 -> mapOf(
                (0 to 0) to CalcButtonAction.Constant("i", Constants.I),
                (0 to 1) to CalcButtonAction.Symbol("("),
                (0 to 2) to CalcButtonAction.Symbol(")"),
                (0 to 3) to CalcButtonAction.Clear
            )
            GeoIntegFocus.PARAM_X, GeoIntegFocus.PARAM_Y, GeoIntegFocus.PARAM_Z -> mapOf(
                (0 to 0) to CalcButtonAction.Variable("t", Variables.T),
                (0 to 1) to CalcButtonAction.Symbol("("),
                (0 to 2) to CalcButtonAction.Symbol(")"),
                (0 to 3) to CalcButtonAction.Clear
            )
            GeoIntegFocus.F_XY -> if (viewModel.mode == GeoIntegMode.LINE_1 && viewModel.line1CurveType == Line1CurveType.PARAMETRIC) {
                mapOf(
                    (0 to 0) to CalcButtonAction.Variable("x", Variables.X),
                    (0 to 1) to CalcButtonAction.Variable("y", Variables.Y),
                    (0 to 2) to CalcButtonAction.Variable("z", Variables.Z),
                    (0 to 3) to CalcButtonAction.Symbol("( )")
                )
            } else emptyMap()
            GeoIntegFocus.EXPLICIT_G -> mapOf(
                (0 to 0) to CalcButtonAction.Variable("x", Variables.X),
                (0 to 1) to CalcButtonAction.Symbol("("),
                (0 to 2) to CalcButtonAction.Symbol(")"),
                (0 to 3) to CalcButtonAction.Clear
            )
            else -> emptyMap()
        }

        FocusedInputOverlay(
            value = viewModel.getActiveText(),
            title = "Editing ${viewModel.getFocusedTitle()}",
            placeholder = viewModel.getFocusedPlaceholder(),
            cursorIndex = viewModel.cursorIndex,
            onCursorIndexChange = { viewModel.updateCursorIndex(it) },
            onDismiss = { viewModel.dismissFocus() },
            onPrev = { viewModel.prevFocus() },
            onNext = { viewModel.nextFocus() },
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
                        onAction = { viewModel.handleAction(it) },
                        modifier = Modifier.weight(1f),
                        buttonModifier = Modifier.fillMaxHeight(),
                        overrides = keypadOverrides,
                        calcContext = CalcContext.MULTI_VARIABLE_INTEGRATION
                    )
                }
            }
        )
    }
}

@Composable
private fun Line1Section(viewModel: GeoIntegViewModel) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SegmentedToggleButtons(
            options = Line1CurveType.entries.map { it to it.title },
            selectedOption = viewModel.line1CurveType,
            onOptionSelected = { viewModel.selectLine1CurveType(it) }
        )

        GeoIntegInputBox(
            label = if (viewModel.line1CurveType == Line1CurveType.PARAMETRIC) "f(x, y[, z])" else "f(x, y)",
            value = viewModel.fXYText,
            placeholder = "x^2 + y^2",
            isFocused = viewModel.currentFocus == GeoIntegFocus.F_XY,
            cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.F_XY) viewModel.cursorIndex else -1,
            onClick = { viewModel.setFocus(GeoIntegFocus.F_XY) },
            prefixText = "∫꜀ ",
            suffixText = " ds"
        )

        when (viewModel.line1CurveType) {
            Line1CurveType.EXPLICIT -> {
                GeoIntegInputBox(
                    label = "Curve y = g(x)",
                    value = viewModel.explicitGText,
                    placeholder = "x^2",
                    isFocused = viewModel.currentFocus == GeoIntegFocus.EXPLICIT_G,
                    cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.EXPLICIT_G) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(GeoIntegFocus.EXPLICIT_G) },
                    prefixText = "y = "
                )
                BoundsRow(viewModel, lowerLabel = "Lower x (a)", upperLabel = "Upper x (b)")
            }
            Line1CurveType.PARAMETRIC -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GeoIntegInputBox(
                        label = "x(t)",
                        value = viewModel.paramXText,
                        placeholder = "cos(t)",
                        isFocused = viewModel.currentFocus == GeoIntegFocus.PARAM_X,
                        cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.PARAM_X) viewModel.cursorIndex else -1,
                        onClick = { viewModel.setFocus(GeoIntegFocus.PARAM_X) },
                        modifier = Modifier.weight(1f)
                    )
                    GeoIntegInputBox(
                        label = "y(t)",
                        value = viewModel.paramYText,
                        placeholder = "sin(t)",
                        isFocused = viewModel.currentFocus == GeoIntegFocus.PARAM_Y,
                        cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.PARAM_Y) viewModel.cursorIndex else -1,
                        onClick = { viewModel.setFocus(GeoIntegFocus.PARAM_Y) },
                        modifier = Modifier.weight(1f)
                    )
                }
                GeoIntegInputBox(
                    label = "z(t) — optional (leave blank for 2D)",
                    value = viewModel.paramZText,
                    placeholder = "optional 3D curve z(t)",
                    isFocused = viewModel.currentFocus == GeoIntegFocus.PARAM_Z,
                    cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.PARAM_Z) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(GeoIntegFocus.PARAM_Z) }
                )
                BoundsRow(viewModel, lowerLabel = "Lower t (α)", upperLabel = "Upper t (β)")
            }
            Line1CurveType.POLYGONAL -> {
                PolygonalVerticesEditor(viewModel, forceClosed = false)
            }
        }
    }
}

@Composable
private fun Line2Section(viewModel: GeoIntegViewModel) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SegmentedToggleButtons(
            options = Line2Method.entries.map { it to it.title },
            selectedOption = viewModel.line2Method,
            onOptionSelected = { viewModel.selectLine2Method(it) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GeoIntegInputBox(
                label = "P(x, y)",
                value = viewModel.pXYText,
                placeholder = "-y",
                isFocused = viewModel.currentFocus == GeoIntegFocus.P_XY,
                cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.P_XY) viewModel.cursorIndex else -1,
                onClick = { viewModel.setFocus(GeoIntegFocus.P_XY) },
                prefixText = if (viewModel.line2Method == Line2Method.GREEN) "∮ " else "∫ ",
                suffixText = " dx",
                modifier = Modifier.weight(1f)
            )
            GeoIntegInputBox(
                label = "Q(x, y)",
                value = viewModel.qXYText,
                placeholder = "x",
                isFocused = viewModel.currentFocus == GeoIntegFocus.Q_XY,
                cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.Q_XY) viewModel.cursorIndex else -1,
                onClick = { viewModel.setFocus(GeoIntegFocus.Q_XY) },
                prefixText = "+ ",
                suffixText = " dy",
                modifier = Modifier.weight(1f)
            )
        }

        when (viewModel.line2Method) {
            Line2Method.EXPLICIT -> {
                GeoIntegInputBox(
                    label = "Curve y = g(x)",
                    value = viewModel.explicitGText,
                    placeholder = "x^2",
                    isFocused = viewModel.currentFocus == GeoIntegFocus.EXPLICIT_G,
                    cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.EXPLICIT_G) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(GeoIntegFocus.EXPLICIT_G) },
                    prefixText = "y = "
                )
                BoundsRow(viewModel, lowerLabel = "Lower x (a)", upperLabel = "Upper x (b)")
            }
            Line2Method.PARAMETRIC -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GeoIntegInputBox(
                        label = "x(t)",
                        value = viewModel.paramXText,
                        placeholder = "cos(t)",
                        isFocused = viewModel.currentFocus == GeoIntegFocus.PARAM_X,
                        cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.PARAM_X) viewModel.cursorIndex else -1,
                        onClick = { viewModel.setFocus(GeoIntegFocus.PARAM_X) },
                        modifier = Modifier.weight(1f)
                    )
                    GeoIntegInputBox(
                        label = "y(t)",
                        value = viewModel.paramYText,
                        placeholder = "sin(t)",
                        isFocused = viewModel.currentFocus == GeoIntegFocus.PARAM_Y,
                        cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.PARAM_Y) viewModel.cursorIndex else -1,
                        onClick = { viewModel.setFocus(GeoIntegFocus.PARAM_Y) },
                        modifier = Modifier.weight(1f)
                    )
                }
                BoundsRow(viewModel, lowerLabel = "Lower t (α)", upperLabel = "Upper t (β)")
            }
            Line2Method.POLYGONAL -> {
                PolygonalVerticesEditor(viewModel, forceClosed = false)
            }
            Line2Method.GREEN -> {
                Text(
                    text = "Closed Contour Region D (Positively Oriented)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                SegmentedToggleButtons(
                    options = GreenContourType.entries.map { it to it.title },
                    selectedOption = viewModel.greenContourType,
                    onOptionSelected = { viewModel.selectGreenContourType(it) }
                )
                when (viewModel.greenContourType) {
                    GreenContourType.CIRCLE -> {
                        GeoIntegInputBox(
                            label = "Radius R  (x² + y² = R²)",
                            value = viewModel.radiusRText,
                            placeholder = "2",
                            isFocused = viewModel.currentFocus == GeoIntegFocus.RADIUS_R,
                            cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.RADIUS_R) viewModel.cursorIndex else -1,
                            onClick = { viewModel.setFocus(GeoIntegFocus.RADIUS_R) },
                            prefixText = "R = "
                        )
                    }
                    GreenContourType.SHIFTED_CIRCLE -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GeoIntegInputBox(
                                label = "Center x₀",
                                value = viewModel.centerX0Text,
                                placeholder = "1",
                                isFocused = viewModel.currentFocus == GeoIntegFocus.CENTER_X0,
                                cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.CENTER_X0) viewModel.cursorIndex else -1,
                                onClick = { viewModel.setFocus(GeoIntegFocus.CENTER_X0) },
                                modifier = Modifier.weight(1f)
                            )
                            GeoIntegInputBox(
                                label = "Center y₀",
                                value = viewModel.centerY0Text,
                                placeholder = "0",
                                isFocused = viewModel.currentFocus == GeoIntegFocus.CENTER_Y0,
                                cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.CENTER_Y0) viewModel.cursorIndex else -1,
                                onClick = { viewModel.setFocus(GeoIntegFocus.CENTER_Y0) },
                                modifier = Modifier.weight(1f)
                            )
                            GeoIntegInputBox(
                                label = "Radius R",
                                value = viewModel.radiusRText,
                                placeholder = "2",
                                isFocused = viewModel.currentFocus == GeoIntegFocus.RADIUS_R,
                                cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.RADIUS_R) viewModel.cursorIndex else -1,
                                onClick = { viewModel.setFocus(GeoIntegFocus.RADIUS_R) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    GreenContourType.ELLIPSE -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GeoIntegInputBox(
                                label = "Semi-axis a  (x²/a²)",
                                value = viewModel.ellipseAText,
                                placeholder = "3",
                                isFocused = viewModel.currentFocus == GeoIntegFocus.ELLIPSE_A,
                                cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.ELLIPSE_A) viewModel.cursorIndex else -1,
                                onClick = { viewModel.setFocus(GeoIntegFocus.ELLIPSE_A) },
                                modifier = Modifier.weight(1f)
                            )
                            GeoIntegInputBox(
                                label = "Semi-axis b  (y²/b²)",
                                value = viewModel.ellipseBText,
                                placeholder = "2",
                                isFocused = viewModel.currentFocus == GeoIntegFocus.ELLIPSE_B,
                                cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.ELLIPSE_B) viewModel.cursorIndex else -1,
                                onClick = { viewModel.setFocus(GeoIntegFocus.ELLIPSE_B) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    GreenContourType.POLYGON -> {
                        PolygonalVerticesEditor(viewModel, forceClosed = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun ComplexLineSection(viewModel: GeoIntegViewModel) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SegmentedToggleButtons(
            options = ComplexIntegralMethod.entries.map { it to it.title },
            selectedOption = viewModel.complexMethod,
            onOptionSelected = { viewModel.selectComplexMethod(it) }
        )

        GeoIntegInputBox(
            label = "Complex Function f(z)",
            value = viewModel.fZText,
            placeholder = "e^z / (z - 1)^2",
            isFocused = viewModel.currentFocus == GeoIntegFocus.F_Z,
            cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.F_Z) viewModel.cursorIndex else -1,
            onClick = { viewModel.setFocus(GeoIntegFocus.F_Z) },
            prefixText = if (viewModel.complexMethod == ComplexIntegralMethod.CAUCHY_CIRCLE) "∮ " else "∫ ",
            suffixText = " dz"
        )

        when (viewModel.complexMethod) {
            ComplexIntegralMethod.PARAMETRIC -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GeoIntegInputBox(
                        label = "Re z(t) = x(t)",
                        value = viewModel.paramXText,
                        placeholder = "cos(t)",
                        isFocused = viewModel.currentFocus == GeoIntegFocus.PARAM_X,
                        cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.PARAM_X) viewModel.cursorIndex else -1,
                        onClick = { viewModel.setFocus(GeoIntegFocus.PARAM_X) },
                        modifier = Modifier.weight(1f)
                    )
                    GeoIntegInputBox(
                        label = "Im z(t) = y(t)",
                        value = viewModel.paramYText,
                        placeholder = "sin(t)",
                        isFocused = viewModel.currentFocus == GeoIntegFocus.PARAM_Y,
                        cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.PARAM_Y) viewModel.cursorIndex else -1,
                        onClick = { viewModel.setFocus(GeoIntegFocus.PARAM_Y) },
                        modifier = Modifier.weight(1f)
                    )
                }
                BoundsRow(viewModel, lowerLabel = "Lower t (α)", upperLabel = "Upper t (β)")
            }
            ComplexIntegralMethod.NEWTON_LEIBNIZ -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GeoIntegInputBox(
                        label = "Lower Endpoint z₀",
                        value = viewModel.complexZ0Text,
                        placeholder = "0",
                        isFocused = viewModel.currentFocus == GeoIntegFocus.COMPLEX_Z0,
                        cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.COMPLEX_Z0) viewModel.cursorIndex else -1,
                        onClick = { viewModel.setFocus(GeoIntegFocus.COMPLEX_Z0) },
                        modifier = Modifier.weight(1f)
                    )
                    GeoIntegInputBox(
                        label = "Upper Endpoint z₁",
                        value = viewModel.complexZ1Text,
                        placeholder = "1 + i",
                        isFocused = viewModel.currentFocus == GeoIntegFocus.COMPLEX_Z1,
                        cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.COMPLEX_Z1) viewModel.cursorIndex else -1,
                        onClick = { viewModel.setFocus(GeoIntegFocus.COMPLEX_Z1) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            ComplexIntegralMethod.CAUCHY_CIRCLE -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GeoIntegInputBox(
                        label = "Circle Center z₀",
                        value = viewModel.complexZ0Text,
                        placeholder = "0",
                        isFocused = viewModel.currentFocus == GeoIntegFocus.COMPLEX_Z0,
                        cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.COMPLEX_Z0) viewModel.cursorIndex else -1,
                        onClick = { viewModel.setFocus(GeoIntegFocus.COMPLEX_Z0) },
                        modifier = Modifier.weight(1f)
                    )
                    GeoIntegInputBox(
                        label = "Radius R  (|z - z₀| = R)",
                        value = viewModel.radiusRText,
                        placeholder = "2",
                        isFocused = viewModel.currentFocus == GeoIntegFocus.RADIUS_R,
                        cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.RADIUS_R) viewModel.cursorIndex else -1,
                        onClick = { viewModel.setFocus(GeoIntegFocus.RADIUS_R) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BoundsRow(
    viewModel: GeoIntegViewModel,
    lowerLabel: String,
    upperLabel: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GeoIntegInputBox(
            label = lowerLabel,
            value = viewModel.lowerBoundText,
            placeholder = "0",
            isFocused = viewModel.currentFocus == GeoIntegFocus.LOWER_BOUND,
            cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.LOWER_BOUND) viewModel.cursorIndex else -1,
            onClick = { viewModel.setFocus(GeoIntegFocus.LOWER_BOUND) },
            modifier = Modifier.weight(1f)
        )
        GeoIntegInputBox(
            label = upperLabel,
            value = viewModel.upperBoundText,
            placeholder = "1",
            isFocused = viewModel.currentFocus == GeoIntegFocus.UPPER_BOUND,
            cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.UPPER_BOUND) viewModel.cursorIndex else -1,
            onClick = { viewModel.setFocus(GeoIntegFocus.UPPER_BOUND) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PolygonalVerticesEditor(
    viewModel: GeoIntegViewModel,
    forceClosed: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!forceClosed) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Close contour (Pₖ → P₁)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Switch(
                    checked = viewModel.closePolygonalContour,
                    onCheckedChange = { viewModel.toggleClosePolygonalContour() }
                )
            }
        }

        viewModel.vertices.forEachIndexed { idx, vertex ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GeoIntegInputBox(
                    label = "P${idx + 1} x",
                    value = vertex.x,
                    placeholder = "0",
                    isFocused = viewModel.currentFocus == GeoIntegFocus.VERTEX_X && viewModel.focusedVertexIndex == idx,
                    cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.VERTEX_X && viewModel.focusedVertexIndex == idx) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(GeoIntegFocus.VERTEX_X, idx) },
                    modifier = Modifier.weight(1f)
                )
                GeoIntegInputBox(
                    label = "P${idx + 1} y",
                    value = vertex.y,
                    placeholder = "0",
                    isFocused = viewModel.currentFocus == GeoIntegFocus.VERTEX_Y && viewModel.focusedVertexIndex == idx,
                    cursorIndex = if (viewModel.currentFocus == GeoIntegFocus.VERTEX_Y && viewModel.focusedVertexIndex == idx) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(GeoIntegFocus.VERTEX_Y, idx) },
                    modifier = Modifier.weight(1f)
                )
                if (viewModel.vertices.size > 2) {
                    IconButton(
                        onClick = { viewModel.removeVertex(idx) },
                        modifier = Modifier.padding(top = 16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Remove vertex",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = { viewModel.addVertex() },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add Vertex")
        }
    }
}

@Composable
fun GeoIntegInputBox(
    label: String,
    value: String,
    placeholder: String,
    isFocused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cursorIndex: Int = -1,
    prefixText: String? = null,
    suffixText: String? = null
) {
    val infiniteTransition = rememberInfiniteTransition(label = "Cursor")
    val cursorAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "CursorAlpha"
    )

    val scrollState = rememberScrollState()

    LaunchedEffect(value, isFocused) {
        if (isFocused) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    Column(
        modifier = modifier.padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(2.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(Dimens.ButtonCornerRadiusStandard))
                .border(
                    width = if (isFocused) 2.dp else 1.dp,
                    color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(Dimens.ButtonCornerRadiusStandard)
                )
                .clickable { onClick() },
            color = if (isFocused) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.4f),
            shape = RoundedCornerShape(Dimens.ButtonCornerRadiusStandard)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (prefixText != null) {
                    Text(
                        text = prefixText,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }

                val annotatedText = buildAnnotatedString {
                    if (value.isEmpty() && !isFocused) {
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))) {
                            append(placeholder)
                        }
                    } else if (isFocused) {
                        val safeCursor = if (cursorIndex == -1) value.length else cursorIndex.coerceIn(0, value.length)
                        append(value.substring(0, safeCursor))
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary.copy(alpha = cursorAlpha))) {
                            append("|")
                        }
                        append(value.substring(safeCursor))
                    } else {
                        append(value)
                    }
                }

                Text(
                    text = annotatedText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .horizontalScroll(scrollState),
                    textAlign = TextAlign.Start
                )

                if (suffixText != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = suffixText,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun GeoIntegPreview() {
    AlJabrTheme {
        GeoIntegCalc(onOpenDrawer = {})
    }
}
