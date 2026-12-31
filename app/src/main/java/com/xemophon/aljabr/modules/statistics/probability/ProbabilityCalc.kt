package com.xemophon.aljabr.modules.statistics.probability

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xemophon.aljabr.modules.calculus.integrate.geometric.GeoIntegInputBox
import com.xemophon.aljabr.ui.components.buttons.ButtonGrid
import com.xemophon.aljabr.ui.components.buttons.CalcButtonAction
import com.xemophon.aljabr.ui.components.buttons.CalcContext
import com.xemophon.aljabr.ui.components.buttons.SegmentedToggleButtons
import com.xemophon.aljabr.ui.components.buttons.ShortButtonGrid
import com.xemophon.aljabr.ui.components.buttons.Variables
import com.xemophon.aljabr.ui.components.screens.AnalysisSectionHeader
import com.xemophon.aljabr.ui.components.screens.CalculatorScaffold
import com.xemophon.aljabr.ui.components.screens.FocusedInputOverlay
import com.xemophon.aljabr.ui.components.screens.LatexResultCard
import com.xemophon.aljabr.ui.components.screens.LoadingIndicator
import com.xemophon.aljabr.ui.components.screens.ReportScreen
import com.xemophon.aljabr.ui.components.screens.ResultItemCard
import com.xemophon.aljabr.ui.theme.Dimens

@Composable
fun ProbabilityCalc(
    onOpenDrawer: () -> Unit,
    viewModel: ProbabilityViewModel = viewModel()
) {
    BackHandler(
        enabled = viewModel.hasAnyResult ||
            viewModel.isCalculating ||
            viewModel.currentFocus != ProbFocus.NONE
    ) {
        when {
            viewModel.currentFocus != ProbFocus.NONE -> viewModel.dismissFocus()
            else -> viewModel.clearResult()
        }
    }

    CalculatorScaffold(
        title = { Text("Probability & Discrete RV") },
        onOpenDrawer = onOpenDrawer
    ) { padding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            when {
                viewModel.isCalculating -> {
                    LoadingIndicator(
                        modifier = Modifier.fillMaxSize(),
                        message = "Calculating Probability..."
                    )
                }
                viewModel.classicalResult != null -> {
                    ClassicalProbReport(viewModel.classicalResult!!) { viewModel.clearResult() }
                }
                viewModel.conditionalResult != null -> {
                    ConditionalProbReport(viewModel.conditionalResult!!) { viewModel.clearResult() }
                }
                viewModel.totalBayesResult != null -> {
                    TotalBayesReport(viewModel.totalBayesResult!!) { viewModel.clearResult() }
                }
                viewModel.drvResult != null -> {
                    DiscreteRvReport(viewModel.drvResult!!) { viewModel.clearResult() }
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SegmentedToggleButtons(
                            options = ProbabilityMode.entries.map { it to it.title },
                            selectedOption = viewModel.mode,
                            onOptionSelected = { viewModel.selectMode(it) }
                        )

                        when (viewModel.mode) {
                            ProbabilityMode.BASIC -> BasicProbabilitySection(viewModel)
                            ProbabilityMode.TOTAL_BAYES -> TotalBayesSection(viewModel)
                            ProbabilityMode.DISCRETE_RV -> DiscreteRvSection(viewModel)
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
                                onClick = { viewModel.clearInputs() },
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
            }
        }
    }

    if (viewModel.currentFocus != ProbFocus.NONE && !viewModel.hasAnyResult && !viewModel.isCalculating) {
        val overrides = if (viewModel.currentFocus == ProbFocus.DRV_P) {
            mapOf(
                (0 to 1) to CalcButtonAction.Variable("a", Variables.A)
            )
        } else {
            mapOf(
                (0 to 1) to CalcButtonAction.Done
            )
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
                        gridData = ShortButtonGrid,
                        isExpanded = true,
                        spacing = Dimens.SpacingCompact,
                        onAction = { viewModel.handleAction(it) },
                        modifier = Modifier.weight(1f),
                        buttonModifier = Modifier.fillMaxHeight(),
                        overrides = overrides,
                        calcContext = CalcContext.BASIC
                    )
                }
            }
        )
    }
}

@Composable
private fun BasicProbabilitySection(viewModel: ProbabilityViewModel) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SegmentedToggleButtons(
            options = BasicProbSubMode.entries.map { it to it.title },
            selectedOption = viewModel.basicSubMode,
            onOptionSelected = { viewModel.selectBasicSubMode(it) }
        )

        if (viewModel.basicSubMode == BasicProbSubMode.CLASSICAL) {
            LatexResultCard("P(A) = \\frac{m}{n}")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GeoIntegInputBox(
                    label = "Favorable cases m",
                    value = viewModel.mText,
                    placeholder = "3",
                    isFocused = viewModel.currentFocus == ProbFocus.CLASSICAL_M,
                    cursorIndex = if (viewModel.currentFocus == ProbFocus.CLASSICAL_M) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(ProbFocus.CLASSICAL_M) },
                    modifier = Modifier.weight(1f)
                )
                GeoIntegInputBox(
                    label = "Total cases n",
                    value = viewModel.nText,
                    placeholder = "8",
                    isFocused = viewModel.currentFocus == ProbFocus.CLASSICAL_N,
                    cursorIndex = if (viewModel.currentFocus == ProbFocus.CLASSICAL_N) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(ProbFocus.CLASSICAL_N) },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            LatexResultCard("P(A \\mid B) = \\frac{P(A \\cap B)}{P(B)}")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GeoIntegInputBox(
                    label = "P(A ∩ B)",
                    value = viewModel.pIntersectionText,
                    placeholder = "0.15",
                    isFocused = viewModel.currentFocus == ProbFocus.COND_P_INTERSECT,
                    cursorIndex = if (viewModel.currentFocus == ProbFocus.COND_P_INTERSECT) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(ProbFocus.COND_P_INTERSECT) },
                    modifier = Modifier.weight(1f)
                )
                GeoIntegInputBox(
                    label = "P(B)",
                    value = viewModel.pBText,
                    placeholder = "0.5",
                    isFocused = viewModel.currentFocus == ProbFocus.COND_P_B,
                    cursorIndex = if (viewModel.currentFocus == ProbFocus.COND_P_B) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(ProbFocus.COND_P_B) },
                    modifier = Modifier.weight(1f)
                )
            }
            GeoIntegInputBox(
                label = "P(A) — optional (checks independence & P(B|A))",
                value = viewModel.pAText,
                placeholder = "optional",
                isFocused = viewModel.currentFocus == ProbFocus.COND_P_A,
                cursorIndex = if (viewModel.currentFocus == ProbFocus.COND_P_A) viewModel.cursorIndex else -1,
                onClick = { viewModel.setFocus(ProbFocus.COND_P_A) }
            )
        }
    }
}

@Composable
private fun TotalBayesSection(viewModel: ProbabilityViewModel) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LatexResultCard("P(A) = \\sum_{i=1}^n P(H_i)P(A\\mid H_i), \\quad P(H_k\\mid A) = \\frac{P(H_k)P(A\\mid H_k)}{P(A)}")

        viewModel.hypotheses.forEachIndexed { idx, pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GeoIntegInputBox(
                    label = "P(H${idx + 1})",
                    value = pair.first,
                    placeholder = "1/3",
                    isFocused = viewModel.currentFocus == ProbFocus.HYPO_P_H && viewModel.focusedRowIndex == idx,
                    cursorIndex = if (viewModel.currentFocus == ProbFocus.HYPO_P_H && viewModel.focusedRowIndex == idx) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(ProbFocus.HYPO_P_H, idx) },
                    modifier = Modifier.weight(1f)
                )
                GeoIntegInputBox(
                    label = "P(A | H${idx + 1})",
                    value = pair.second,
                    placeholder = "0.05",
                    isFocused = viewModel.currentFocus == ProbFocus.HYPO_P_A_GIVEN_H && viewModel.focusedRowIndex == idx,
                    cursorIndex = if (viewModel.currentFocus == ProbFocus.HYPO_P_A_GIVEN_H && viewModel.focusedRowIndex == idx) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(ProbFocus.HYPO_P_A_GIVEN_H, idx) },
                    modifier = Modifier.weight(1f)
                )
                if (viewModel.hypotheses.size > 1) {
                    IconButton(
                        onClick = { viewModel.removeHypothesis(idx) },
                        modifier = Modifier.padding(top = 16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Remove hypothesis",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = { viewModel.addHypothesis() },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add Hypothesis H${viewModel.hypotheses.size + 1}")
        }
    }
}

@Composable
private fun DiscreteRvSection(viewModel: ProbabilityViewModel) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Distribution Table (xᵢ, pᵢ) — use parameter 'a' in pᵢ to solve Σpᵢ = 1",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )

        viewModel.drvRows.forEachIndexed { idx, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GeoIntegInputBox(
                    label = "x${idx + 1}",
                    value = row.first,
                    placeholder = "${idx}",
                    isFocused = viewModel.currentFocus == ProbFocus.DRV_X && viewModel.focusedRowIndex == idx,
                    cursorIndex = if (viewModel.currentFocus == ProbFocus.DRV_X && viewModel.focusedRowIndex == idx) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(ProbFocus.DRV_X, idx) },
                    modifier = Modifier.weight(1f)
                )
                GeoIntegInputBox(
                    label = "p${idx + 1}",
                    value = row.second,
                    placeholder = "0.25 or a",
                    isFocused = viewModel.currentFocus == ProbFocus.DRV_P && viewModel.focusedRowIndex == idx,
                    cursorIndex = if (viewModel.currentFocus == ProbFocus.DRV_P && viewModel.focusedRowIndex == idx) viewModel.cursorIndex else -1,
                    onClick = { viewModel.setFocus(ProbFocus.DRV_P, idx) },
                    modifier = Modifier.weight(1f)
                )
                if (viewModel.drvRows.size > 1) {
                    IconButton(
                        onClick = { viewModel.removeDrvRow(idx) },
                        modifier = Modifier.padding(top = 16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Remove row",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = { viewModel.addDrvRow() },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add (xᵢ, pᵢ) Entry")
        }

        Text(
            text = "Optional Interval Probability",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GeoIntegInputBox(
                label = "Lower a",
                value = viewModel.intervalLowerText,
                placeholder = "a",
                isFocused = viewModel.currentFocus == ProbFocus.DRV_INTERVAL_A,
                cursorIndex = if (viewModel.currentFocus == ProbFocus.DRV_INTERVAL_A) viewModel.cursorIndex else -1,
                onClick = { viewModel.setFocus(ProbFocus.DRV_INTERVAL_A) },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = viewModel.lowerInclusive,
                onClick = { viewModel.toggleLowerInclusive() },
                label = { Text(if (viewModel.lowerInclusive) "≤ X" else "< X") },
                modifier = Modifier.padding(top = 16.dp)
            )
            FilterChip(
                selected = viewModel.upperInclusive,
                onClick = { viewModel.toggleUpperInclusive() },
                label = { Text(if (viewModel.upperInclusive) "≤ b" else "< b") },
                modifier = Modifier.padding(top = 16.dp)
            )
            GeoIntegInputBox(
                label = "Upper b",
                value = viewModel.intervalUpperText,
                placeholder = "b",
                isFocused = viewModel.currentFocus == ProbFocus.DRV_INTERVAL_B,
                cursorIndex = if (viewModel.currentFocus == ProbFocus.DRV_INTERVAL_B) viewModel.cursorIndex else -1,
                onClick = { viewModel.setFocus(ProbFocus.DRV_INTERVAL_B) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

// =========================================================================
// RESULT REPORTS
// =========================================================================

@Composable
private fun ClassicalProbReport(result: ClassicalProbResult, onClear: () -> Unit) {
    ReportScreen(
        title = "Classical Probability",
        error = result.error,
        onClear = onClear
    ) {
        if (result.formulaLatex.isNotEmpty()) {
            item { AnalysisSectionHeader("Formula") }
            item { LatexResultCard(result.formulaLatex) }
        }
        item { AnalysisSectionHeader("Result") }
        item { ResultItemCard(label = "Exact Fraction", displayText = result.exactFraction) }
        item { ResultItemCard(label = "Decimal & Percent", displayText = "${result.decimalValue}  (${result.percentValue})") }
    }
}

@Composable
private fun ConditionalProbReport(result: ConditionalProbResult, onClear: () -> Unit) {
    ReportScreen(
        title = "Conditional Probability & Independence",
        error = result.error,
        onClear = onClear
    ) {
        item { AnalysisSectionHeader("Conditional Probability") }
        item {
            ResultItemCard(
                label = "P(A | B) = P(A ∩ B) / P(B)",
                displayText = "${result.pAGivenBExact}  (≈ ${result.pAGivenBDecimal})"
            )
        }
        if (result.pBGivenAExact != null) {
            item {
                ResultItemCard(
                    label = "P(B | A) = P(A ∩ B) / P(A)",
                    displayText = "${result.pBGivenAExact}  (≈ ${result.pBGivenADecimal})"
                )
            }
        }
        if (result.independenceStatus != null) {
            item { AnalysisSectionHeader("Independence Check") }
            result.pATimesPB?.let { prod ->
                item { ResultItemCard(label = "P(A) · P(B)", displayText = prod) }
            }
            item { ResultItemCard(label = "Conclusion", displayText = result.independenceStatus) }
        }
    }
}

@Composable
private fun TotalBayesReport(result: TotalBayesResult, onClear: () -> Unit) {
    ReportScreen(
        title = "Total Probability & Bayes' Theorem",
        error = result.error,
        onClear = onClear
    ) {
        result.hypothesisSumWarning?.let { warn ->
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = warn,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        item { AnalysisSectionHeader("Law of Total Probability") }
        item {
            ResultItemCard(
                label = "P(A) = Σ P(Hᵢ) · P(A | Hᵢ)",
                displayText = "${result.totalProbExact}  (≈ ${result.totalProbDecimal})"
            )
        }

        if (result.rows.isNotEmpty()) {
            item { AnalysisSectionHeader("Bayes' Posterior Probabilities") }
            items(result.rows) { row ->
                ResultItemCard(
                    label = "P(H${row.index} | A)  [P(H${row.index})·P(A|H${row.index}) = ${row.jointProduct}]",
                    displayText = "${row.posteriorExact}  (≈ ${row.posteriorDecimal})"
                )
            }
        }
    }
}

@Composable
private fun DiscreteRvReport(result: DiscreteRvResult, onClear: () -> Unit) {
    ReportScreen(
        title = "Discrete Random Variable (ДСВ)",
        error = result.error,
        onClear = onClear
    ) {
        result.warning?.let { warn ->
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = warn,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if (result.parameterName != null && result.parameterValueExact != null) {
            item { AnalysisSectionHeader("1. Unknown Parameter (${result.parameterName})") }
            item {
                ResultItemCard(
                    label = "From Σ pᵢ = 1 with pᵢ ≥ 0",
                    displayText = "${result.parameterName} = ${result.parameterValueExact}  (≈ ${result.parameterValueDecimal})"
                )
            }
            result.rejectedRootsNote?.let { note ->
                item { ResultItemCard(label = "Excluded Root(s)", displayText = note) }
            }
        }

        if (result.resolvedEntries.isNotEmpty()) {
            item { AnalysisSectionHeader("Distribution Table") }
            item {
                val xRow = result.resolvedEntries.joinToString(" & ") { it.xExact }
                val pRow = result.resolvedEntries.joinToString(" & ") { it.pExact }
                val cols = "c|".repeat(result.resolvedEntries.size + 1).removeSuffix("|")
                LatexResultCard("\\begin{array}{$cols} x_i & $xRow \\\\ \\hline p_i & $pRow \\end{array}")
            }
        }

        if (result.cdfPiecewiseLatex.isNotEmpty()) {
            item { AnalysisSectionHeader("2. Cumulative Distribution Function F(x)") }
            item { LatexResultCard(result.cdfPiecewiseLatex) }
        }

        result.intervalProb?.let { iv ->
            item { AnalysisSectionHeader("3. Interval Probability") }
            item { LatexResultCard("${iv.labelLatex} = ${iv.exactValue} \\approx ${iv.decimalValue}") }
            item { ResultItemCard(label = "Method 1 — via F(x)", displayText = iv.methodCdfLatex, isAlreadyLatex = true) }
            item { ResultItemCard(label = "Method 2 — Direct Table Sum", displayText = iv.methodDirectLatex, isAlreadyLatex = true) }
        }

        if (result.expectedValueExact.isNotEmpty()) {
            item { AnalysisSectionHeader("4. Numerical Characteristics") }
            item {
                ResultItemCard(
                    label = "Expected Value  M(X) = E(X) = Σ xᵢpᵢ",
                    displayText = "${result.expectedValueExact}  (≈ ${result.expectedValueDecimal})"
                )
            }
            item {
                ResultItemCard(
                    label = "Second Moment  M(X²) = Σ xᵢ²pᵢ",
                    displayText = "${result.secondMomentExact}  (≈ ${result.secondMomentDecimal})"
                )
            }
            item {
                ResultItemCard(
                    label = "Variance  D(X) = M(X²) − [M(X)]²",
                    displayText = "${result.varianceExact}  (≈ ${result.varianceDecimal})"
                )
            }
            item {
                ResultItemCard(
                    label = "Standard Deviation  σₓ = √D(X)",
                    displayText = "${result.stdDevExact}  (≈ ${result.stdDevDecimal})"
                )
            }
        }
    }
}
