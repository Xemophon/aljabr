package com.xemophon.aljabr.modules.calculus.laplace

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xemophon.aljabr.data.SymjaUtils
import com.xemophon.aljabr.modules.calculus.integrate.geometric.GeoIntegInputBox
import com.xemophon.aljabr.ui.components.buttons.BdePrimaryGrid
import com.xemophon.aljabr.ui.components.buttons.ButtonGrid
import com.xemophon.aljabr.ui.components.buttons.CalcButtonAction
import com.xemophon.aljabr.ui.components.buttons.CalcContext
import com.xemophon.aljabr.ui.components.buttons.SegmentedToggleButtons
import com.xemophon.aljabr.ui.components.buttons.SingleVariableGrid
import com.xemophon.aljabr.ui.components.buttons.Variables
import com.xemophon.aljabr.ui.components.input.MathEditableText
import com.xemophon.aljabr.ui.components.input.mathHardwareKeyHandler
import com.xemophon.aljabr.ui.components.screens.AnalysisSectionHeader
import com.xemophon.aljabr.ui.components.screens.CalculatorScaffold
import com.xemophon.aljabr.ui.components.screens.FocusedInputOverlay
import com.xemophon.aljabr.ui.components.screens.LatexResultCard
import com.xemophon.aljabr.ui.components.screens.LoadingIndicator
import com.xemophon.aljabr.ui.components.screens.ReportScreen
import com.xemophon.aljabr.ui.components.screens.ResponsiveCalculatorLayout
import com.xemophon.aljabr.ui.components.screens.ResultItemCard
import com.xemophon.aljabr.ui.components.screens.ScrollableLatexView
import com.xemophon.aljabr.ui.theme.Dimens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LaplaceCalc(
    onOpenDrawer: () -> Unit,
    viewModel: LaplaceViewModel = viewModel()
) {
    BackHandler(
        enabled = viewModel.odeResult != null ||
            viewModel.volterraResult != null ||
            viewModel.isCalculating ||
            (viewModel.mode in listOf(LaplaceCalcMode.CAUCHY_ODE, LaplaceCalcMode.VOLTERRA) && viewModel.currentFocus != LaplaceFocus.NONE)
    ) {
        when {
            viewModel.mode in listOf(LaplaceCalcMode.CAUCHY_ODE, LaplaceCalcMode.VOLTERRA) &&
                viewModel.currentFocus != LaplaceFocus.NONE -> viewModel.dismissOverlay()
            else -> viewModel.clearReport()
        }
    }

    val titleText = when (viewModel.mode) {
        LaplaceCalcMode.DIRECT -> "Laplace Transform"
        LaplaceCalcMode.INVERSE -> "Inverse Laplace Transform"
        LaplaceCalcMode.CAUCHY_ODE -> "Laplace — Cauchy ODE"
        LaplaceCalcMode.VOLTERRA -> "Volterra Integral Equation"
    }

    CalculatorScaffold(
        title = { Text(titleText) },
        onOpenDrawer = onOpenDrawer
    ) { padding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .mathHardwareKeyHandler { viewModel.handleAction(it) },
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            when {
                viewModel.isCalculating -> {
                    LoadingIndicator(
                        modifier = Modifier.fillMaxSize(),
                        message = "Computing Laplace Operational Solution..."
                    )
                }
                viewModel.odeResult != null -> {
                    OperationalOdeReport(
                        result = viewModel.odeResult!!,
                        onClear = { viewModel.clearReport() }
                    )
                }
                viewModel.volterraResult != null -> {
                    VolterraReport(
                        result = viewModel.volterraResult!!,
                        onClear = { viewModel.clearReport() }
                    )
                }
                viewModel.mode == LaplaceCalcMode.DIRECT || viewModel.mode == LaplaceCalcMode.INVERSE -> {
                    LaplaceTransformScreen(viewModel = viewModel)
                }
                else -> {
                    LaplaceFormScreen(viewModel = viewModel)
                }
            }
        }
    }

    // Focused input overlay for Cauchy ODE and Volterra form fields
    if ((viewModel.mode == LaplaceCalcMode.CAUCHY_ODE || viewModel.mode == LaplaceCalcMode.VOLTERRA) &&
        viewModel.currentFocus != LaplaceFocus.NONE &&
        viewModel.odeResult == null &&
        viewModel.volterraResult == null &&
        !viewModel.isCalculating
    ) {
        val isOdeEq = viewModel.currentFocus == LaplaceFocus.ODE_EQ
        val grid = if (isOdeEq) BdePrimaryGrid else SingleVariableGrid
        val overrides = if (isOdeEq) {
            mapOf((0 to 2) to CalcButtonAction.Variable("t", Variables.T))
        } else {
            mapOf((0 to 0) to CalcButtonAction.Variable("t", Variables.T))
        }

        FocusedInputOverlay(
            value = viewModel.getActiveText(),
            title = "Editing ${viewModel.getFocusedTitle()}",
            placeholder = viewModel.getFocusedPlaceholder(),
            cursorIndex = viewModel.cursorIndex,
            onCursorIndexChange = { viewModel.updateCursorIndex(it) },
            onDismiss = { viewModel.dismissOverlay() },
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
                        gridData = grid,
                        isExpanded = true,
                        spacing = Dimens.SpacingCompact,
                        onAction = { viewModel.handleAction(it) },
                        modifier = Modifier.weight(1f),
                        buttonModifier = Modifier.fillMaxHeight(),
                        overrides = overrides,
                        calcContext = if (isOdeEq) CalcContext.BDE else CalcContext.SINGLE_VARIABLE
                    )
                }
            }
        )
    }
}

@Composable
private fun LaplaceTransformScreen(viewModel: LaplaceViewModel) {
    val isInverse = viewModel.mode == LaplaceCalcMode.INVERSE
    val expr = if (isInverse) viewModel.inverseExpr else viewModel.directExpr

    ResponsiveCalculatorLayout(
        portraitKeypadFraction = 0.62f,
        displayContent = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SegmentedToggleButtons(
                    options = LaplaceCalcMode.entries.map { it to it.title },
                    selectedOption = viewModel.mode,
                    onOptionSelected = { viewModel.selectMode(it) }
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    LaplaceDisplay(
                        expression = expr,
                        result = viewModel.transformResult,
                        isInverse = isInverse,
                        cursorIndex = viewModel.cursorIndex,
                        onFocus = { viewModel.setFocus(LaplaceFocus.EXPR) },
                        onCursorIndexChange = { viewModel.updateCursorIndex(it) }
                    )
                }
            }
        },
        keypadContent = {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.inversePrimary,
                shape = RoundedCornerShape(topStart = Dimens.LandingPageCornerRadius, topEnd = Dimens.LandingPageCornerRadius)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(Dimens.PaddingNormal),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)
                ) {
                    ButtonGrid(
                        gridData = SingleVariableGrid,
                        modifier = Modifier.weight(1f),
                        isExpanded = true,
                        spacing = Dimens.SpacingSmall,
                        onAction = { viewModel.handleAction(it) },
                        buttonModifier = Modifier.fillMaxHeight(),
                        overrides = mapOf(
                            (0 to 0) to if (isInverse) {
                                CalcButtonAction.Variable("p", Variables.P)
                            } else {
                                CalcButtonAction.Variable("t", Variables.T)
                            }
                        ),
                        calcContext = CalcContext.SINGLE_VARIABLE
                    )
                }
            }
        }
    )
}

@Composable
private fun LaplaceFormScreen(viewModel: LaplaceViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SegmentedToggleButtons(
            options = LaplaceCalcMode.entries.map { it to it.title },
            selectedOption = viewModel.mode,
            onOptionSelected = { viewModel.selectMode(it) }
        )

        if (viewModel.mode == LaplaceCalcMode.CAUCHY_ODE) {
            LatexResultCard("\\mathcal{L}[y^{(n)}] = p^n F(p) - p^{n-1} y(0) - \\cdots - y^{(n-1)}(0)")

            GeoIntegInputBox(
                label = "Linear Constant-Coeff ODE (in t)",
                value = viewModel.odeEquation,
                placeholder = "y'' + 3*y' + 2*y = e^(-t)",
                isFocused = viewModel.currentFocus == LaplaceFocus.ODE_EQ,
                cursorIndex = if (viewModel.currentFocus == LaplaceFocus.ODE_EQ) viewModel.cursorIndex else -1,
                onClick = { viewModel.setFocus(LaplaceFocus.ODE_EQ) }
            )

            Text(
                text = "Initial Conditions at t = 0",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GeoIntegInputBox(
                    label = "y(0)",
                    value = viewModel.odeY0,
                    placeholder = "0",
                    isFocused = viewModel.currentFocus == LaplaceFocus.ODE_Y0,
                    cursorIndex = if (viewModel.currentFocus == LaplaceFocus.ODE_Y0) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(LaplaceFocus.ODE_Y0) },
                    modifier = Modifier.weight(1f)
                )
                GeoIntegInputBox(
                    label = "y'(0)",
                    value = viewModel.odeDy0,
                    placeholder = "0",
                    isFocused = viewModel.currentFocus == LaplaceFocus.ODE_DY0,
                    cursorIndex = if (viewModel.currentFocus == LaplaceFocus.ODE_DY0) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(LaplaceFocus.ODE_DY0) },
                    modifier = Modifier.weight(1f)
                )
                GeoIntegInputBox(
                    label = "y''(0)",
                    value = viewModel.odeD2y0,
                    placeholder = "0",
                    isFocused = viewModel.currentFocus == LaplaceFocus.ODE_D2Y0,
                    cursorIndex = if (viewModel.currentFocus == LaplaceFocus.ODE_D2Y0) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(LaplaceFocus.ODE_D2Y0) },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            // Volterra convolution integral equation (PDF §6.2)
            LatexResultCard("a\\,y(t) + b\\int_0^t k(t - \\tau)\\,y(\\tau)\\,d\\tau = f(t)")

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GeoIntegInputBox(
                    label = "Coeff a",
                    value = viewModel.volterraA,
                    placeholder = "1",
                    isFocused = viewModel.currentFocus == LaplaceFocus.VOLTERRA_A,
                    cursorIndex = if (viewModel.currentFocus == LaplaceFocus.VOLTERRA_A) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(LaplaceFocus.VOLTERRA_A) },
                    modifier = Modifier.weight(1f)
                )
                GeoIntegInputBox(
                    label = "Coeff b",
                    value = viewModel.volterraB,
                    placeholder = "1",
                    isFocused = viewModel.currentFocus == LaplaceFocus.VOLTERRA_B,
                    cursorIndex = if (viewModel.currentFocus == LaplaceFocus.VOLTERRA_B) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(LaplaceFocus.VOLTERRA_B) },
                    modifier = Modifier.weight(1f)
                )
            }

            GeoIntegInputBox(
                label = "Convolution Kernel k(t)  [represents k(t − τ)]",
                value = viewModel.volterraKernel,
                placeholder = "e^t",
                isFocused = viewModel.currentFocus == LaplaceFocus.VOLTERRA_KERNEL,
                cursorIndex = if (viewModel.currentFocus == LaplaceFocus.VOLTERRA_KERNEL) viewModel.cursorIndex else -1,
                onClick = { viewModel.setFocus(LaplaceFocus.VOLTERRA_KERNEL) },
                prefixText = "k(t) = "
            )

            GeoIntegInputBox(
                label = "Right-Hand Side f(t)",
                value = viewModel.volterraRhs,
                placeholder = "1",
                isFocused = viewModel.currentFocus == LaplaceFocus.VOLTERRA_RHS,
                cursorIndex = if (viewModel.currentFocus == LaplaceFocus.VOLTERRA_RHS) viewModel.cursorIndex else -1,
                onClick = { viewModel.setFocus(LaplaceFocus.VOLTERRA_RHS) },
                prefixText = "f(t) = "
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = { viewModel.compute() },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1.3f)
            ) {
                Icon(Icons.Default.Calculate, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Solve")
            }
            Button(
                onClick = { viewModel.clearAll() },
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

@Composable
fun LaplaceDisplay(
    expression: String,
    result: String,
    isInverse: Boolean,
    cursorIndex: Int,
    onFocus: () -> Unit,
    onCursorIndexChange: (Int) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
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
                    placeholder = if (isInverse) "F(p)" else "f(t)",
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontSize = if (base.length > 12) 24.sp else 34.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    cursorIndex = if (cursorIndex != -1) cursorIndex.coerceIn(0, base.length) else -1,
                    showCursor = cursorIndex != -1,
                    maxLines = 1,
                    softWrap = false,
                    onTap = onFocus,
                    onCursorIndexChange = { idx ->
                        onFocus()
                        onCursorIndexChange(idx)
                    }
                )
            }
        } else {
            val prefix = if (isInverse) {
                val exprLatex = remember(expression) { SymjaUtils.toLaTeX(expression) }
                """\mathcal{L}^{-1}\left\{$exprLatex\right\} = """
            } else {
                val exprLatex = remember(expression) { SymjaUtils.toLaTeX(expression) }
                """\mathcal{L}\left\{$exprLatex\right\} = """
            }

            val resultLatex = remember(result) {
                if (result == "Error") "Error" else SymjaUtils.toLaTeX(result)
            }

            ScrollableLatexView(
                expression = prefix + resultLatex,
                isAlreadyLatex = true,
                fontSize = if (result.length > 20) 18.sp else 24.sp,
                color = MaterialTheme.colorScheme.primary,
                onClick = onFocus,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun OperationalOdeReport(
    result: OperationalOdeResult,
    onClear: () -> Unit
) {
    ReportScreen(
        title = "Operational Method (Laplace ODE)",
        error = result.error,
        onClear = onClear
    ) {
        if (result.imageF.isNotEmpty()) {
            item { AnalysisSectionHeader("Laplace Image F(p)") }
            item { ResultItemCard(label = "F(p) = ℒ[y(t)]", displayText = result.imageF, rawValue = result.rawImageF.ifEmpty { null }) }
        }
        result.partialFractions?.let { pfd ->
            item { AnalysisSectionHeader("Partial Fraction Decomposition") }
            item { ResultItemCard(label = "F(p) decomposed", displayText = pfd) }
        }
        if (result.solution.isNotEmpty()) {
            item { AnalysisSectionHeader("Time-Domain Solution y(t) = ℒ⁻¹[F(p)]") }
            item { ResultItemCard(label = "y(t)", displayText = result.solution, rawValue = result.rawSolution.ifEmpty { null }) }
        }
    }
}

@Composable
private fun VolterraReport(
    result: VolterraResult,
    onClear: () -> Unit
) {
    ReportScreen(
        title = "Volterra Integral Equation",
        error = result.error,
        onClear = onClear
    ) {
        if (result.equationLatex.isNotEmpty()) {
            item { AnalysisSectionHeader("Equation") }
            item { LatexResultCard(result.equationLatex) }
        }
        if (result.kernelImage.isNotEmpty() || result.rhsImage.isNotEmpty()) {
            item { AnalysisSectionHeader("Borel Convolution Transforms") }
            if (result.kernelImage.isNotEmpty()) {
                item { ResultItemCard(label = "K(p) = ℒ[k(t)]", displayText = result.kernelImage) }
            }
            if (result.rhsImage.isNotEmpty()) {
                item { ResultItemCard(label = "R(p) = ℒ[f(t)]", displayText = result.rhsImage) }
            }
        }
        if (result.solutionImage.isNotEmpty()) {
            item { AnalysisSectionHeader("Image F(p) = R(p) / (a + b·K(p))") }
            item { ResultItemCard(label = "F(p)", displayText = result.solutionImage) }
        }
        result.partialFractions?.let { pfd ->
            item { AnalysisSectionHeader("Partial Fraction Decomposition") }
            item { ResultItemCard(label = "F(p) decomposed", displayText = pfd) }
        }
        if (result.solution.isNotEmpty()) {
            item { AnalysisSectionHeader("Solution y(t) = ℒ⁻¹[F(p)]") }
            item { ResultItemCard(label = "y(t)", displayText = result.solution, rawValue = result.rawSolution.ifEmpty { null }) }
        }
    }
}
