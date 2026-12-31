package com.xemophon.aljabr.ui.components.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hrm.latex.renderer.Latex
import com.hrm.latex.renderer.model.LatexConfig
import com.hrm.latex.renderer.model.LatexTheme
import com.xemophon.aljabr.data.SymjaUtils
import com.xemophon.aljabr.modules.algebra.bde.BDEResult
import com.xemophon.aljabr.modules.algebra.complex.AnalyticRecoveryResult
import com.xemophon.aljabr.modules.calculus.integrate.geometric.GeoIntegResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

data class ComplexAnalysisInfo(
    val substitutedExpr: String,
    val dfdz: String,
    val dfdzbar: String,
    val cauchyRiemannSatisfied: Boolean,
    val dxdz: String,
    val dydz: String,
    val poles: List<String> = emptyList(),
    val residues: List<String> = emptyList(),
    val contourIntegral: String = ""
)

data class AnalysisResult(
    val variables: List<String>,
    val derivatives: List<NamedExpression>,
    val localMaxima: List<String> = emptyList(),
    val localMinima: List<String> = emptyList(),
    val inflectionPoints: List<String> = emptyList(),
    val stationaryPoints: List<String> = emptyList(),
    val saddlePoints: List<String> = emptyList(),
    val error: String? = null,
    val complexInfo: ComplexAnalysisInfo? = null
)

data class NamedExpression(val name: String, val expression: String, val rawExpression: String = "")

data class FourierResult(
    val l: String,
    val a0: String,
    val anGeneral: String? = null,
    val bnGeneral: String? = null,
    val rawL: String = "",
    val rawA0: String = "",
    val rawAnGeneral: String? = null,
    val rawBnGeneral: String? = null,
    val fullSeries: String = "",
    val error: String? = null
)

data class PolynomialResult(
    val expression: String,
    val variable: String,
    val roots: List<String>,
    val rawRoots: List<String> = emptyList(),
    val factoredForm: String? = null,
    val rawFactoredForm: String? = null,
    val pfdForm: String? = null,
    val rawPfdForm: String? = null,
    val error: String? = null
)

@Composable
fun AnalysisSectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.padding(vertical = 4.dp)
    )
}

@Composable
fun ResultItemCard(
    label: String? = null,
    displayText: String,
    rawValue: String? = null,
    isAlreadyLatex: Boolean = false
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (label != null) {
                Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            }
            ScrollableLatexView(
                expression = displayText,
                rawValue = rawValue,
                isAlreadyLatex = isAlreadyLatex,
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(top = if (label != null) 4.dp else 0.dp)
            )
        }
    }
}

@Composable
fun ReportScreen(
    title: String,
    error: String? = null,
    onClear: () -> Unit,
    content: LazyListScope.() -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }

        if (error != null) {
            item {
                Text(text = "Error: $error", color = MaterialTheme.colorScheme.error)
            }
        } else {
            content()
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
            ElevatedCard(
                onClick = onClear,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.padding(16.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(text = "Clear and Return", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
fun MatrixReport(
    title: String,
    result: String,
    onLoadA: (() -> Unit)? = null,
    onLoadB: (() -> Unit)? = null,
    onClear: () -> Unit
) {
    ReportScreen(
        title = title,
        onClear = onClear
    ) {
        item {
            AnalysisSectionHeader("Resulting Matrix / Value")
        }
        item {
            ResultItemCard(displayText = result)
        }

        if (onLoadA != null || onLoadB != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    onLoadA?.let {
                        OutlinedButton(
                            onClick = it,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Load into A")
                        }
                    }
                    onLoadB?.let {
                        OutlinedButton(
                            onClick = it,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Load into B")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GeoIntegReport(
    result: GeoIntegResult,
    onClear: () -> Unit
) {
    ReportScreen(
        title = result.modeTitle,
        error = result.error,
        onClear = onClear
    ) {
        if (result.formulaLatex.isNotEmpty()) {
            item { AnalysisSectionHeader("Applied Formula") }
            item { LatexResultCard(result.formulaLatex) }
        }

        if (result.details.isNotEmpty()) {
            item { AnalysisSectionHeader("Intermediate Details") }
            items(result.details) { detail ->
                ResultItemCard(
                    label = detail.label,
                    displayText = detail.value,
                    rawValue = detail.rawValue
                )
            }
        }

        result.antiDerivativeResult?.let { antiDeriv ->
            item { AnalysisSectionHeader("Anti-Derivative") }
            item {
                if (antiDeriv.contains("\\")) {
                    LatexResultCard(antiDeriv)
                } else {
                    ResultItemCard(
                        label = "Indefinite Expression",
                        displayText = antiDeriv,
                        rawValue = result.rawAntiDerivative?.ifEmpty { null }
                    )
                }
            }
        }

        item { AnalysisSectionHeader("Result") }
        item {
            ResultItemCard(
                label = "Symbolic Solution",
                displayText = result.symbolicResult,
                rawValue = result.rawSymbolicResult.ifEmpty { null }
            )
        }

        result.numericResult?.let { numRes ->
            item {
                ResultItemCard(
                    label = "Numerical Approximation",
                    displayText = numRes,
                    rawValue = result.rawNumericResult?.ifEmpty { null }
                )
            }
        }
    }
}

@Composable
fun AnalyticRecoveryReport(
    result: AnalyticRecoveryResult,
    onClear: () -> Unit
) {
    ReportScreen(
        title = "Analytic Function Recovery",
        error = result.error,
        onClear = onClear
    ) {
        item { AnalysisSectionHeader("Harmonicity Check (Laplace Δ = 0)") }
        item {
            ResultItemCard(
                label = "Given ${result.givenPartLabel}",
                displayText = if (result.isHarmonic) "Harmonic (Δ = 0) — Analytic function exists" else "Not Harmonic"
            )
        }

        if (result.conjugatePart.isNotEmpty()) {
            item { AnalysisSectionHeader("Harmonic Conjugate") }
            item {
                ResultItemCard(
                    label = result.foundPartLabel,
                    displayText = result.conjugatePart,
                    rawValue = result.rawConjugatePart.ifEmpty { null }
                )
            }
        }

        result.constantValue?.let { cVal ->
            item {
                ResultItemCard(
                    label = "Integration Constant C (from f(z₀) = w₀)",
                    displayText = "C = $cVal"
                )
            }
        }

        if (result.fullFunction.isNotEmpty()) {
            item { AnalysisSectionHeader("Reconstructed Function f(z) = u + iv") }
            item {
                ResultItemCard(
                    label = "In terms of (x, y)",
                    displayText = result.fullFunction,
                    rawValue = result.rawFullFunction.ifEmpty { null }
                )
            }
        }

        result.fOfZ?.let { fz ->
            item {
                ResultItemCard(
                    label = "In terms of z",
                    displayText = fz
                )
            }
        }
    }
}

@Composable
fun FourierReport(
    result: FourierResult,
    onClear: () -> Unit
) {
    ReportScreen(
        title = "Fourier Series Analysis",
        error = result.error,
        onClear = onClear
    ) {
        item { AnalysisSectionHeader("Transformation Parameters") }
        item { ResultItemCard("Half-period (L)", result.l, rawValue = result.rawL.ifEmpty { null }) }
        item { ResultItemCard("DC Component (a₀)", result.a0, rawValue = result.rawA0.ifEmpty { null }) }

        if (result.anGeneral != null || result.bnGeneral != null) {
            item { AnalysisSectionHeader("General Fourier Coefficients") }
            result.anGeneral?.let { item { ResultItemCard("aₙ (Symbolic)", it, rawValue = result.rawAnGeneral) } }
            result.bnGeneral?.let { item { ResultItemCard("bₙ (Symbolic)", it, rawValue = result.rawBnGeneral) } }

            item { AnalysisSectionHeader("General Form (Summation)") }
            
            // Simplify the argument once
            val rawL = result.rawL.ifEmpty { result.l }
            val argLatex = SymjaUtils.toLaTeX("(n * Pi * x) / ($rawL)")
            
            val anPart = result.rawAnGeneral?.let { raw ->
                if (raw == "0" || raw.isBlank()) ""
                else {
                    val latex = SymjaUtils.toLaTeX(raw, assumeIntegerN = true)
                    "\\left(${latex}\\right) \\cos\\left(${argLatex}\\right)" 
                }
            } ?: result.anGeneral?.let { formatted ->
                if (formatted == "0" || formatted.isBlank()) ""
                else {
                    val latex = SymjaUtils.toLaTeX(formatted, assumeIntegerN = true)
                    "\\left(${latex}\\right) \\cos\\left(${argLatex}\\right)" 
                }
            } ?: ""
            
            val bnPart = result.rawBnGeneral?.let { raw ->
                if (raw == "0" || raw.isBlank()) ""
                else {
                    val latex = SymjaUtils.toLaTeX(raw, assumeIntegerN = true)
                    "\\left(${latex}\\right) \\sin\\left(${argLatex}\\right)" 
                }
            } ?: result.bnGeneral?.let { formatted ->
                if (formatted == "0" || formatted.isBlank()) ""
                else {
                    val latex = SymjaUtils.toLaTeX(formatted, assumeIntegerN = true)
                    "\\left(${latex}\\right) \\sin\\left(${argLatex}\\right)" 
                }
            } ?: ""
            
            val innerSum = when {
                anPart.isNotEmpty() && bnPart.isNotEmpty() -> "$anPart + $bnPart"
                anPart.isNotEmpty() -> anPart
                bnPart.isNotEmpty() -> bnPart
                else -> ""
            }
            
            val rawA0 = result.rawA0
            val a0Part = if (rawA0.isNotEmpty() && rawA0 != "0" && !rawA0.contains("Integrate") && result.a0 != "0" && result.a0 != "Undefined") {
                val a0Latex = SymjaUtils.toLaTeX("($rawA0) / 2")
                "$a0Latex + "
            } else ""
            
            val fullFormula = if (innerSum.isNotEmpty()) {
                "f(x) = $a0Part \\sum_{n=1}^{\\infty} \\left[ $innerSum \\right]"
            } else {
                "f(x) = ${if (a0Part.isNotEmpty()) a0Part.removeSuffix(" + ") else "0"}"
            }
            
            item { LatexResultCard(fullFormula) }
        }
    }
}

@Composable
fun LatexResultCard(latex: String) {
    LatexDisplayCard(expression = latex, isAlreadyLatex = true, color = MaterialTheme.colorScheme.secondary)
}

@Composable
fun AnalysisReport(
    result: AnalysisResult,
    steps: List<CalculusStep> = emptyList(),
    isCalculatingSteps: Boolean = false,
    onShowStepsClick: () -> Unit = {},
    onClear: () -> Unit
) {
    ReportScreen(
        title = "Analysis Result",
        error = result.error,
        onClear = onClear
    ) {
        // Derivatives
        item { 
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnalysisSectionHeader("Derivatives", Modifier.weight(1f))
                if (steps.isNotEmpty() || isCalculatingSteps) {
                     Text(
                         text = "Steps",
                         color = MaterialTheme.colorScheme.primary,
                         modifier = Modifier.clickable { onShowStepsClick() }.padding(end = 8.dp),
                         fontWeight = FontWeight.Bold
                     )
                }
            }
        }
        items(result.derivatives) { deriv ->
            ResultItemCard(deriv.name, deriv.expression, deriv.rawExpression)
        }

        // Maxima
        if (result.localMaxima.isNotEmpty()) {
            item { AnalysisSectionHeader("Local Maxima") }
            items(result.localMaxima) { point ->
                ResultItemCard("Maximum", point)
            }
        }

        // Minima
        if (result.localMinima.isNotEmpty()) {
            item { AnalysisSectionHeader("Local Minima") }
            items(result.localMinima) { point ->
                ResultItemCard("Minimum", point)
            }
        }

        // Inflection Points
        if (result.inflectionPoints.isNotEmpty()) {
            item { AnalysisSectionHeader("Inflection Points") }
            items(result.inflectionPoints) { point ->
                ResultItemCard("Inflection", point)
            }
        }

        // Saddle Points
        if (result.saddlePoints.isNotEmpty()) {
            item { AnalysisSectionHeader("Saddle Points") }
            items(result.saddlePoints) { point ->
                ResultItemCard("Saddle", point)
            }
        }

        // Other Stationary Points
        if (result.stationaryPoints.isNotEmpty()) {
            item { AnalysisSectionHeader("Stationary Points") }
            items(result.stationaryPoints) { point ->
                ResultItemCard("Stationary", point)
            }
        }

        // Complex Analysis / Cauchy-Riemann Check
        result.complexInfo?.let { complex ->
            item { AnalysisSectionHeader("Complex Analysis & Cauchy-Riemann") }
            item {
                ResultItemCard("Substituted Function f(x+iy, x-iy)", complex.substitutedExpr)
            }
            item {
                val statusText = if (complex.cauchyRiemannSatisfied) "Satisfied ~ Holomorphic & Analytic" else "Not Satisfied ~ Non-Holomorphic"
                ResultItemCard("Cauchy-Riemann Equations Check", statusText)
            }
            if (complex.poles.isNotEmpty()) {
                item { AnalysisSectionHeader("Singular Points (z₀)") }
                items(complex.poles) { pole ->
                    ResultItemCard("Pole z₀", pole)
                }
            }
            if (complex.residues.isNotEmpty()) {
                item { AnalysisSectionHeader("Residues") }
                items(complex.residues) { res ->
                    ResultItemCard("Residue", res)
                }
            }
            if (complex.contourIntegral.isNotEmpty()) {
                item { AnalysisSectionHeader("Contour Integral ∮") }
                item {
                    ResultItemCard("Result", complex.contourIntegral)
                }
            }
        }
    }
}

@Composable
fun PolynomialReport(
    result: PolynomialResult,
    onClear: () -> Unit
) {
    ReportScreen(
        title = "Polynomial Analysis",
        error = result.error,
        onClear = onClear
    ) {
        // Roots Section
        if (result.roots.isNotEmpty()) {
            item { AnalysisSectionHeader("Roots (Numerical)") }
            items(result.roots.indices.toList()) { index ->
                val root = result.roots[index]
                val rawRoot = result.rawRoots.getOrNull(index)
                ResultItemCard(displayText = root, rawValue = rawRoot)
            }
        } else {
            item { Text(text = "No roots found", style = MaterialTheme.typography.bodyLarge) }
        }

        // Factored Form
        result.factoredForm?.let { factored ->
            item { AnalysisSectionHeader("Factored Form") }
            item {
                ResultItemCard(displayText = factored, rawValue = result.rawFactoredForm)
            }
        }

        // Partial Fraction Decomposition
        result.pfdForm?.let { pfd ->
            item { AnalysisSectionHeader("Partial Fraction Decomposition") }
            item {
                ResultItemCard(displayText = pfd, rawValue = result.rawPfdForm)
            }
        }
    }
}

@Composable
fun OdeReport(
    result: BDEResult,
    onClear: () -> Unit
) {
    ReportScreen(
        title = "Differential Equation Solution",
        error = result.error,
        onClear = onClear
    ) {
        result.methodUsed?.let { method ->
            item { AnalysisSectionHeader("Classification & Method") }
            item {
                ResultItemCard(label = "Applied Method", displayText = method)
            }
        }

        if (result.solution.isNotEmpty()) {
            item { AnalysisSectionHeader("Solution") }
            items(result.solution.indices.toList()) { index ->
                val sol = result.solution[index]
                val rawSol = result.rawSolution.getOrNull(index)
                ResultItemCard(displayText = sol, rawValue = rawSol)
            }
        } else {
            item { Text(text = "No analytical solution found", style = MaterialTheme.typography.bodyLarge) }
        }
    }
}

object AnalysisFunc {

    fun complexAnalysis(expression: String): AnalysisResult {
        return try {
            val cleaned = SymjaUtils.prepareForSymja(expression)
            if (cleaned.isBlank()) return AnalysisResult(emptyList(), emptyList(), error = "Empty expression")

            SymjaUtils.evaluate { eval ->
                val hasZ = eval.eval("FreeQ[$cleaned, z]").toString() == "False"
                val hasX = eval.eval("FreeQ[$cleaned, x]").toString() == "False"
                val hasY = eval.eval("FreeQ[$cleaned, y]").toString() == "False"

                // 1. Substitute z -> x + I*y cleanly via Symja ReplaceAll (never raw string replace)
                val fXY = if (hasZ) {
                    eval.eval("Simplify[ReplaceAll[$cleaned, z -> (x + I * y)]]").toString()
                } else {
                    cleaned
                }

                // 2. Partial derivatives and Wirtinger derivatives
                val dfdxRaw = eval.eval("Simplify[D[$fXY, x]]").toString()
                val dfdyRaw = eval.eval("Simplify[D[$fXY, y]]").toString()
                val dfdzBarRaw = eval.eval("Simplify[1/2 * (($dfdxRaw) + I * ($dfdyRaw))]").toString()

                // 3. Cauchy-Riemann check (PDF §2.1):
                //    Split f(x + i*y) = u(x, y) + i*v(x, y) and check u_x == v_y and u_y == -v_x,
                //    as well as Wirtinger condition df/dz_bar == 0.
                val crByWirtinger = dfdzBarRaw == "0" ||
                    eval.eval("Simplify[ComplexExpand[$dfdzBarRaw]]").toString() == "0"

                val crByUV = try {
                    val u = eval.eval("Simplify[ComplexExpand[Re[$fXY]]]").toString()
                    val v = eval.eval("Simplify[ComplexExpand[Im[$fXY]]]").toString()
                    if (!u.contains("Re[") && !v.contains("Im[")) {
                        val eq1 = eval.eval("Simplify[D[$u, x] - D[$v, y]]").toString()
                        val eq2 = eval.eval("Simplify[D[$u, y] + D[$v, x]]").toString()
                        eq1 == "0" && eq2 == "0"
                    } else {
                        crByWirtinger
                    }
                } catch (_: Exception) {
                    crByWirtinger
                }
                val isCrSatisfied = crByWirtinger || crByUV

                val dfdzRaw = if (hasZ && !hasX && !hasY && isCrSatisfied) {
                    eval.eval("Simplify[D[$cleaned, z]]").toString()
                } else {
                    eval.eval("Simplify[1/2 * (($dfdxRaw) - I * ($dfdyRaw))]").toString()
                }

                // 4. Express f in terms of z for pole / residue / Cauchy integral formula (PDF §2.2 Method 3)
                val fZ = if (hasZ && !hasX && !hasY) {
                    cleaned
                } else {
                    eval.eval("Simplify[ReplaceAll[$fXY, {x -> ((z + zBarConj) / 2), y -> ((z - zBarConj) / (2 * I))}]]").toString()
                }

                val polesList = mutableListOf<String>()
                val formattedResidues = mutableListOf<String>()
                val rawResidues = mutableListOf<String>()

                if (eval.eval("FreeQ[$fZ, zBarConj]").toString() == "True") {
                    try {
                        val togetherF = eval.eval("Together[$fZ]").toString()
                        val den = eval.eval("Denominator[$togetherF]").toString()
                        if (den != "1" && eval.eval("FreeQ[$den, z]").toString() == "False") {
                            var solveRes = eval.eval("Solve[($den) == 0, z]").toString()
                            if (solveRes == "{}" || solveRes.startsWith("Solve")) {
                                solveRes = eval.eval("NSolve[($den) == 0, z]").toString()
                            }
                            val rawPoles = SymjaUtils.parseSolveResult(solveRes).mapNotNull { entry ->
                                val parts = entry.split("->")
                                if (parts.size == 2 && parts[0].trim() == "z") parts[1].trim() else null
                            }.distinct()

                            for (pole in rawPoles) {
                                // Determine exact pole multiplicity m = n + 1 (PDF §2.2 Method 3)
                                var mult = 0
                                for (m in 1..6) {
                                    val gExpr = eval.eval("Cancel[(z - ($pole))^$m * ($togetherF)]").toString()
                                    val lim = eval.eval("Simplify[Limit[$gExpr, z -> ($pole)]]").toString()
                                    val isInfinite = lim.contains("Infinity") || lim.contains("Indeterminate") || lim.contains("Limit[")
                                    if (!isInfinite) {
                                        if (m == 1 && lim == "0") {
                                            // Removable singularity, not a pole
                                            mult = 0
                                        } else {
                                            mult = m
                                        }
                                        break
                                    }
                                }
                                if (mult <= 0) continue

                                val poleLabel = if (mult > 1) {
                                    "${SymjaUtils.formatResult(pole)} (order $mult)"
                                } else {
                                    SymjaUtils.formatResult(pole)
                                }
                                polesList.add(poleLabel)

                                // Cauchy Integral Formula / Residue for pole of multiplicity m = n + 1:
                                //   Res(f, a) = 1 / (m - 1)! * Limit[ D[(z - a)^m * f(z), {z, m - 1}], z -> a ]
                                val nOrder = mult - 1
                                val gExpr = eval.eval("Cancel[(z - ($pole))^$mult * ($togetherF)]").toString()
                                val derivExpr = if (nOrder == 0) gExpr else "D[$gExpr, {z, $nOrder}]"
                                val resVal = eval.eval("Simplify[Limit[$derivExpr, z -> ($pole)] / Factorial[$nOrder]]").toString()

                                if (!resVal.contains("Limit[") && !resVal.contains("Indeterminate") && !resVal.contains("Infinity")) {
                                    rawResidues.add(resVal)
                                    formattedResidues.add(SymjaUtils.formatResult(resVal))
                                }
                            }
                        }
                    } catch (_: Exception) {}
                }

                // 5. Contour integral over a positively oriented closed contour enclosing all poles:
                //    ∮_C f(z) dz = 2*Pi*I * Sum[Res(f, a_k)]  (computed from RAW Symja residues!)
                val contourIntegral = try {
                    if (rawResidues.isNotEmpty()) {
                        val sumRes = rawResidues.joinToString(" + ") { "($it)" }
                        val integralRes = eval.eval("Simplify[2 * Pi * I * ($sumRes)]").toString()
                        SymjaUtils.formatResult(integralRes)
                    } else {
                        "0 (No poles found / Integral is 0)"
                    }
                } catch (_: Exception) {
                    "Could not evaluate contour integral"
                }

                val formattedSubst = SymjaUtils.formatResult(fXY)
                val formattedDfDz = SymjaUtils.formatResult(dfdzRaw)
                val formattedDfDzBar = SymjaUtils.formatResult(dfdzBarRaw)

                val derivatives = listOf(
                    NamedExpression("∂f/∂z", formattedDfDz, dfdzRaw),
                    NamedExpression("∂f/∂z̄", formattedDfDzBar, dfdzBarRaw),
                    NamedExpression("∂f/∂x", SymjaUtils.formatResult(dfdxRaw), dfdxRaw),
                    NamedExpression("∂f/∂y", SymjaUtils.formatResult(dfdyRaw), dfdyRaw)
                )

                val complexInfo = ComplexAnalysisInfo(
                    substitutedExpr = formattedSubst,
                    dfdz = formattedDfDz,
                    dfdzbar = formattedDfDzBar,
                    cauchyRiemannSatisfied = isCrSatisfied,
                    dxdz = dfdxRaw,
                    dydz = dfdyRaw,
                    poles = polesList.distinct(),
                    residues = formattedResidues,
                    contourIntegral = contourIntegral
                )

                AnalysisResult(
                    variables = listOf("z", "z̄"),
                    derivatives = derivatives,
                    complexInfo = complexInfo
                )
            }
        } catch (e: Exception) {
            AnalysisResult(emptyList(), emptyList(), error = e.message ?: "Complex analysis failed")
        }
    }

    fun fullAnalysis(expression: String): AnalysisResult {
        return try {
            val cleaned = SymjaUtils.prepareForSymja(expression)
            if (cleaned.isBlank()) return AnalysisResult(emptyList(), emptyList(), error = "Empty expression")

            SymjaUtils.evaluate { eval ->
                // Get variables
                val varsExpr = eval.eval("Variables[$cleaned]")
                val rawVars = varsExpr.toString().removeSurrounding("{", "}").split(",").map { it.trim() }.filter { it.isNotEmpty() }
                
                // Filter to only include simple symbols (avoiding things like "Sin(x)")
                val vars = rawVars.filter { v -> 
                    v.all { it.isLetter() || it.isDigit() } && !v.contains("(") && !v.contains("[")
                }

                if (vars.size > 2) {
                    return@evaluate AnalysisResult(vars, emptyList(), error = "Maximum 2 variables supported")
                }

                if (vars.isEmpty()) {
                     // Constant function
                     val firstDeriv = eval.eval("D[$cleaned, x]").toString()
                     return@evaluate AnalysisResult(
                         listOf("x"),
                         listOf(NamedExpression("f'(x)", SymjaUtils.formatResult(firstDeriv), firstDeriv))
                     )
                }

                if (vars.size == 1) {
                    val v = vars[0]
                    val f1Raw = eval.eval("Simplify[D[$cleaned, $v]]").toString()
                    val f2Raw = eval.eval("Simplify[D[$cleaned, {$v, 2}]]").toString()
                    
                    val statPointsRes = try {
                        eval.eval("Solve[D[$cleaned, $v] == 0, $v]").toString()
                    } catch (e: Exception) { "Could not solve" }
                    
                    val inflPointsRes = try {
                        eval.eval("Solve[D[$cleaned, {$v, 2}] == 0, $v]").toString()
                    } catch (e: Exception) { "Could not solve" }

                    // Singular points where D[f, v] is undefined but f(v) is defined
                    val singPointsRes = try {
                        val deriv = "D[$cleaned, $v]"
                        eval.eval("Solve[Denominator[Together[$deriv]] == 0, $v]").toString()
                    } catch (e: Exception) { "{}" }

                    val (maxima, minima, others) = classifyStationaryPoints(statPointsRes, singPointsRes, cleaned, v)

                    AnalysisResult(
                        variables = vars,
                        derivatives = listOf(
                            NamedExpression("f'($v)", SymjaUtils.formatResult(f1Raw), f1Raw),
                            NamedExpression("f''($v)", SymjaUtils.formatResult(f2Raw), f2Raw)
                        ),
                        localMaxima = maxima,
                        localMinima = minima,
                        stationaryPoints = others,
                        inflectionPoints = calculatePoints(inflPointsRes, cleaned, vars)
                    )
                } else {
                    // 2 variables: x and y usually
                    val x = vars.find { it == "x" } ?: vars[0]
                    val y = vars.find { it == "y" && it != x } ?: vars[1]
                    
                    val fxRaw = eval.eval("Simplify[D[$cleaned, $x]]").toString()
                    val fyRaw = eval.eval("Simplify[D[$cleaned, $y]]").toString()
                    val fxxRaw = eval.eval("Simplify[D[$cleaned, {$x, 2}]]").toString()
                    val fyyRaw = eval.eval("Simplify[D[$cleaned, {$y, 2}]]").toString()
                    val fxyRaw = eval.eval("Simplify[D[$cleaned, $x, $y]]").toString()
                    
                    val critPointsRes = try {
                        eval.eval("Solve[{D[$cleaned, $x] == 0, D[$cleaned, $y] == 0}, {$x, $y}]").toString()
                    } catch (e: Exception) { "Could not solve" }

                    val (maxima, minima, saddles, others) = classifyStationaryPoints2D(critPointsRes, cleaned, x, y)

                    AnalysisResult(
                        variables = listOf(x, y),
                        derivatives = listOf(
                            NamedExpression("f_$x", SymjaUtils.formatResult(fxRaw), fxRaw),
                            NamedExpression("f_$y", SymjaUtils.formatResult(fyRaw), fyRaw),
                            NamedExpression("f_$x$x", SymjaUtils.formatResult(fxxRaw), fxxRaw),
                            NamedExpression("f_$y$y", SymjaUtils.formatResult(fyyRaw), fyyRaw),
                            NamedExpression("f_$x$y", SymjaUtils.formatResult(fxyRaw), fxyRaw)
                        ),
                        localMaxima = maxima,
                        localMinima = minima,
                        saddlePoints = saddles,
                        stationaryPoints = others
                    )
                }
            }
        } catch (e: Exception) {
            AnalysisResult(emptyList(), emptyList(), error = e.message ?: "Analysis failed")
        }
    }

    private fun classifyStationaryPoints2D(
        solveRes: String,
        originalExpr: String,
        xVar: String,
        yVar: String
    ): Fourth<List<String>, List<String>, List<String>, List<String>> {
        val solutions = SymjaUtils.parseSolveResult(solveRes)
        
        val maxima = mutableListOf<String>()
        val minima = mutableListOf<String>()
        val saddles = mutableListOf<String>()
        val others = mutableListOf<String>()

        val fxxExpr = "D[$originalExpr, {$xVar, 2}]"
        val fyyExpr = "D[$originalExpr, {$yVar, 2}]"
        val fxyExpr = "D[$originalExpr, $xVar, $yVar]"

        for (sol in solutions) {
            try {
                SymjaUtils.evaluate { eval ->
                    // sol is like "x -> 0, y -> 0"
                    val fValExpr = eval.eval("ReplaceAll[$originalExpr, {$sol}]")
                    val fValStr = fValExpr.toString()
                    if (fValStr.contains("Infinity") || fValStr.contains("Indeterminate")) return@evaluate

                    // Check for complex solutions
                    val parts = sol.split(",").map { it.trim() }
                    var isComplex = false
                    val coords = mutableListOf<String>()
                    for (part in parts) {
                        val valStr = part.split("->").last().trim()
                        val imPart = eval.eval("Im[N[$valStr]]").toString().toDoubleOrNull()
                        if (imPart == null || abs(imPart) > 1e-9) {
                            isComplex = true
                            break
                        }
                        coords.add(SymjaUtils.formatResult(valStr))
                    }
                    if (isComplex) return@evaluate

                    val pointStr = "(${coords.joinToString(", ")}, ${SymjaUtils.formatResult(fValStr)})"

                    // Hessian components
                    val fxxVal = eval.eval("N[ReplaceAll[$fxxExpr, {$sol}]]").toString().toDoubleOrNull()
                    val fyyVal = eval.eval("N[ReplaceAll[$fyyExpr, {$sol}]]").toString().toDoubleOrNull()
                    val fxyVal = eval.eval("N[ReplaceAll[$fxyExpr, {$sol}]]").toString().toDoubleOrNull()

                    if (fxxVal != null && fyyVal != null && fxyVal != null) {
                        val detH = fxxVal * fyyVal - fxyVal * fxyVal
                        if (detH > 1e-9) {
                            if (fxxVal > 1e-9) minima.add(pointStr)
                            else if (fxxVal < -1e-9) maxima.add(pointStr)
                            else others.add(pointStr)
                        } else if (detH < -1e-9) {
                            saddles.add(pointStr)
                        } else {
                            others.add(pointStr) // Inconclusive
                        }
                    } else {
                        others.add(pointStr)
                    }
                }
            } catch (_: Exception) {}
        }

        return Fourth(maxima.distinct(), minima.distinct(), saddles.distinct(), others.distinct())
    }

    data class Fourth<out A, out B, out C, out D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )

    private fun classifyStationaryPoints(
        solveRes: String,
        singularRes: String,
        originalExpr: String,
        variable: String
    ): Triple<List<String>, List<String>, List<String>> {
        val solutions = SymjaUtils.parseSolveResult(solveRes)
        val singulars = SymjaUtils.parseSolveResult(singularRes)

        val allCandidateRules = (solutions + singulars).distinct()
        
        val maxima = mutableListOf<String>()
        val minima = mutableListOf<String>()
        val others = mutableListOf<String>()

        for (sol in allCandidateRules) {
            try {
                SymjaUtils.evaluate { eval ->
                    val f2Expr = eval.eval("D[$originalExpr, {$variable, 2}]")
                    val xValStr = sol.split("->").last().trim()
                    // Filter complex solutions
                    val imPart = eval.eval("Im[N[$xValStr]]").toString().toDoubleOrNull()
                    if (imPart == null || abs(imPart) > 1e-9) return@evaluate

                    // Check if f(x) exists
                    val yValExpr = eval.eval("ReplaceAll[$originalExpr, {$sol}]")
                    val yValStr = yValExpr.toString()
                    if (yValStr.contains("Infinity") || yValStr.contains("Indeterminate")) return@evaluate

                    val pointStr = "(${SymjaUtils.formatResult(xValStr)}, ${SymjaUtils.formatResult(yValStr)})"

                    // Second derivative test
                    val d2ValExpr = eval.eval("ReplaceAll[$f2Expr, {$sol}]")
                    val d2ValStr = d2ValExpr.toString()
                    val d2Val = d2ValStr.toDoubleOrNull()

                    if (d2Val != null) {
                        if (d2Val < -1e-9) maxima.add(pointStr)
                        else if (d2Val > 1e-9) minima.add(pointStr)
                        else {
                            // d2Val == 0, use neighborhood test
                            val type = neighborhoodTest(originalExpr, variable, xValStr)
                            when (type) {
                                1 -> maxima.add(pointStr)
                                -1 -> minima.add(pointStr)
                                else -> others.add(pointStr)
                            }
                        }
                    } else {
                        // Symbolic result or undefined d2Val, use neighborhood test
                        val type = neighborhoodTest(originalExpr, variable, xValStr)
                        when (type) {
                            1 -> maxima.add(pointStr)
                            -1 -> minima.add(pointStr)
                            else -> others.add(pointStr)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        return Triple(maxima.distinct(), minima.distinct(), others.distinct())
    }

    private fun neighborhoodTest(expr: String, variable: String, xCenterStr: String): Int {
        return SymjaUtils.evaluate { eval ->
            try {
                val xCenter = eval.eval("N[$xCenterStr]").toString().toDoubleOrNull() ?: return@evaluate 0
                val eps = 1e-5
                
                val yCenter = eval.eval("N[ReplaceAll[$expr, $variable -> $xCenter]]").toString().toDoubleOrNull() ?: return@evaluate 0
                val yLeft = eval.eval("N[ReplaceAll[$expr, $variable -> ${xCenter - eps}]]").toString().toDoubleOrNull() ?: return@evaluate 0
                val yRight = eval.eval("N[ReplaceAll[$expr, $variable -> ${xCenter + eps}]]").toString().toDoubleOrNull() ?: return@evaluate 0

                if (yCenter > yLeft + 1e-11 && yCenter > yRight + 1e-11) 1 // Max
                else if (yCenter < yLeft - 1e-11 && yCenter < yRight - 1e-11) -1 // Min
                else 0
            } catch (_: Exception) {
                0
            }
        }
    }

    private fun calculatePoints(solveRes: String, originalExpr: String, variables: List<String>): List<String> {
        val solutions = SymjaUtils.parseSolveResult(solveRes)
        if (solutions.isEmpty()) return emptyList()

        val points = mutableListOf<String>()

        for (sol in solutions) {
            try {
                SymjaUtils.evaluate { eval ->
                    if (variables.size == 1) {
                        val xValStr = sol.split("->").last().trim()
                        // Filter complex solutions
                        val imPart = eval.eval("Im[N[$xValStr]]").toString().toDoubleOrNull()
                        if (imPart == null || abs(imPart) > 1e-9) return@evaluate

                        // Check if f(x) exists
                        val yValExpr = eval.eval("ReplaceAll[$originalExpr, {$sol}]")
                        val yValStr = yValExpr.toString()
                        if (yValStr.contains("Infinity") || yValStr.contains("Indeterminate")) return@evaluate

                        points.add("(${SymjaUtils.formatResult(xValStr)}, ${SymjaUtils.formatResult(yValStr)})")
                    } else {
                        // Expecting something like "x -> 1, y -> 2"
                        val yValExpr = eval.eval("ReplaceAll[$originalExpr, {$sol}]")
                        val yValStr = yValExpr.toString()
                        if (yValStr.contains("Infinity") || yValStr.contains("Indeterminate")) return@evaluate

                        val parts = sol.split(",").map { it.trim() }
                        val coords = variables.map { v ->
                            parts.find { it.startsWith(v) }?.split("->")?.last()?.trim() ?: "?"
                        }
                        points.add("(${coords.joinToString(", ") { SymjaUtils.formatResult(it) }}, ${SymjaUtils.formatResult(yValStr)})")
                    }
                }
            } catch (e: Exception) {
                // Fallback to formatting the raw solution if evaluation fails
                points.add(SymjaUtils.formatResult(sol))
            }
        }
        return points.distinct()
    }
}
