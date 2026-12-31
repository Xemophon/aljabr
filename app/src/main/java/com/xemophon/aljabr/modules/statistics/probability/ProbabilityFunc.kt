package com.xemophon.aljabr.modules.statistics.probability

import com.xemophon.aljabr.data.SymjaUtils
import com.xemophon.aljabr.modules.basic.CalcFuncs
import org.matheclipse.core.eval.ExprEvaluator
import kotlin.math.abs

data class ClassicalProbResult(
    val m: String,
    val n: String,
    val exactFraction: String,
    val decimalValue: String,
    val percentValue: String,
    val formulaLatex: String,
    val error: String? = null
)

data class ConditionalProbResult(
    val pAAndB: String,
    val pB: String,
    val pA: String? = null,
    val pAGivenBExact: String,
    val pAGivenBDecimal: String,
    val pBGivenAExact: String? = null,
    val pBGivenADecimal: String? = null,
    val independenceStatus: String? = null,
    val pATimesPB: String? = null,
    val error: String? = null
)

data class BayesHypothesisRow(
    val index: Int,
    val pHi: String,
    val pAGivenHi: String,
    val jointProduct: String,
    val posteriorExact: String,
    val posteriorDecimal: String
)

data class TotalBayesResult(
    val totalProbExact: String,
    val totalProbDecimal: String,
    val hypothesisSumWarning: String? = null,
    val rows: List<BayesHypothesisRow>,
    val error: String? = null
)

data class DrvEntry(
    val xExact: String,
    val xNumeric: Double,
    val pExact: String,
    val pNumeric: Double
)

data class DrvCdfInterval(
    val conditionLatex: String,
    val valueExact: String,
    val valueDecimal: String
)

data class DrvIntervalProbResult(
    val labelLatex: String,
    val exactValue: String,
    val decimalValue: String,
    val methodCdfLatex: String,
    val methodDirectLatex: String
)

data class DiscreteRvResult(
    val parameterName: String? = null,
    val parameterValueExact: String? = null,
    val parameterValueDecimal: String? = null,
    val rejectedRootsNote: String? = null,
    val resolvedEntries: List<DrvEntry> = emptyList(),
    val cdfIntervals: List<DrvCdfInterval> = emptyList(),
    val cdfPiecewiseLatex: String = "",
    val intervalProb: DrvIntervalProbResult? = null,
    val expectedValueExact: String = "",
    val expectedValueDecimal: String = "",
    val secondMomentExact: String = "",
    val secondMomentDecimal: String = "",
    val varianceExact: String = "",
    val varianceDecimal: String = "",
    val stdDevExact: String = "",
    val stdDevDecimal: String = "",
    val warning: String? = null,
    val error: String? = null
)

object ProbabilityFunc {

    /**
     * PDF §1.1: Classical probability P(A) = m / n
     */
    fun calculateClassical(mExpr: String, nExpr: String, precision: Int = 6): ClassicalProbResult {
        if (mExpr.isBlank() || nExpr.isBlank()) {
            return ClassicalProbResult(mExpr, nExpr, "", "", "", "", error = "Please enter both m and n.")
        }
        return try {
            SymjaUtils.evaluate { eval ->
                val mClean = SymjaUtils.prepareForSymja(mExpr)
                val nClean = SymjaUtils.prepareForSymja(nExpr)
                val mVal = evalDouble(eval, mClean)
                val nVal = evalDouble(eval, nClean)

                if (mVal == null || nVal == null) {
                    return@evaluate ClassicalProbResult(mExpr, nExpr, "", "", "", "", error = "Invalid numeric expressions for m or n.")
                }
                if (nVal <= 0.0) {
                    return@evaluate ClassicalProbResult(mExpr, nExpr, "", "", "", "", error = "Total outcomes n must be greater than 0.")
                }
                if (mVal < 0.0 || mVal > nVal + 1e-12) {
                    return@evaluate ClassicalProbResult(mExpr, nExpr, "", "", "", "", error = "Favorable outcomes m must satisfy 0 ≤ m ≤ n.")
                }

                val exactRaw = eval.eval("Simplify[Rationalize[($mClean) / ($nClean)]]").toString()
                val decimal = mVal / nVal
                val exactFormatted = SymjaUtils.formatResult(exactRaw)
                val decFormatted = CalcFuncs.formatResult(decimal, precision)
                val pctFormatted = "${CalcFuncs.formatResult(decimal * 100.0, 2)}%"
                val formulaLatex = "P(A) = \\frac{m}{n} = \\frac{${SymjaUtils.toLaTeX(mClean)}}{${SymjaUtils.toLaTeX(nClean)}} = ${SymjaUtils.toLaTeX(exactRaw)}"

                ClassicalProbResult(
                    m = SymjaUtils.formatResult(mClean),
                    n = SymjaUtils.formatResult(nClean),
                    exactFraction = exactFormatted,
                    decimalValue = decFormatted,
                    percentValue = pctFormatted,
                    formulaLatex = formulaLatex
                )
            }
        } catch (e: Exception) {
            ClassicalProbResult(mExpr, nExpr, "", "", "", "", error = e.message ?: "Calculation failed")
        }
    }

    /**
     * PDF §1.1: Conditional probability P(A|B) = P(A ∩ B) / P(B) and independence check
     */
    fun calculateConditional(
        pIntersectionExpr: String,
        pBExpr: String,
        pAExpr: String = "",
        precision: Int = 6
    ): ConditionalProbResult {
        if (pIntersectionExpr.isBlank() || pBExpr.isBlank()) {
            return ConditionalProbResult(
                pIntersectionExpr, pBExpr, pAExpr.ifBlank { null },
                "", "", error = "Enter P(A ∩ B) and P(B)."
            )
        }
        return try {
            SymjaUtils.evaluate { eval ->
                val pABClean = SymjaUtils.prepareForSymja(pIntersectionExpr)
                val pBClean = SymjaUtils.prepareForSymja(pBExpr)
                val pABVal = evalDouble(eval, pABClean)
                val pBVal = evalDouble(eval, pBClean)

                if (pABVal == null || pBVal == null) {
                    return@evaluate ConditionalProbResult(
                        pIntersectionExpr, pBExpr, null, "", "",
                        error = "Invalid probability expressions."
                    )
                }
                if (pBVal <= 0.0 || pBVal > 1.0 + 1e-9) {
                    return@evaluate ConditionalProbResult(
                        pIntersectionExpr, pBExpr, null, "", "",
                        error = "P(B) must be in (0, 1]."
                    )
                }
                if (pABVal < -1e-9 || pABVal > pBVal + 1e-9) {
                    return@evaluate ConditionalProbResult(
                        pIntersectionExpr, pBExpr, null, "", "",
                        error = "P(A ∩ B) must satisfy 0 ≤ P(A ∩ B) ≤ P(B)."
                    )
                }

                val condRaw = eval.eval("Simplify[Rationalize[($pABClean) / ($pBClean)]]").toString()
                val condDec = pABVal / pBVal

                var pBGivenAExact: String? = null
                var pBGivenADec: String? = null
                var independenceStatus: String? = null
                var pATimesPBStr: String? = null

                if (pAExpr.isNotBlank()) {
                    val pAClean = SymjaUtils.prepareForSymja(pAExpr)
                    val pAVal = evalDouble(eval, pAClean)
                    if (pAVal != null && pAVal > 0.0 && pAVal <= 1.0 + 1e-9) {
                        if (pABVal <= pAVal + 1e-9) {
                            val bGivenARaw = eval.eval("Simplify[Rationalize[($pABClean) / ($pAClean)]]").toString()
                            pBGivenAExact = SymjaUtils.formatResult(bGivenARaw)
                            pBGivenADec = CalcFuncs.formatResult(pABVal / pAVal, precision)
                        }
                        val prodRaw = eval.eval("Simplify[Rationalize[($pAClean) * ($pBClean)]]").toString()
                        val prodVal = pAVal * pBVal
                        pATimesPBStr = "${SymjaUtils.formatResult(prodRaw)} (${CalcFuncs.formatResult(prodVal, precision)})"
                        independenceStatus = if (abs(pABVal - prodVal) < 1e-7) {
                            "Independent: P(A ∩ B) = P(A) · P(B)"
                        } else {
                            "Dependent: P(A ∩ B) ≠ P(A) · P(B)"
                        }
                    }
                }

                ConditionalProbResult(
                    pAAndB = SymjaUtils.formatResult(pABClean),
                    pB = SymjaUtils.formatResult(pBClean),
                    pA = pAExpr.ifBlank { null },
                    pAGivenBExact = SymjaUtils.formatResult(condRaw),
                    pAGivenBDecimal = CalcFuncs.formatResult(condDec, precision),
                    pBGivenAExact = pBGivenAExact,
                    pBGivenADecimal = pBGivenADec,
                    independenceStatus = independenceStatus,
                    pATimesPB = pATimesPBStr
                )
            }
        } catch (e: Exception) {
            ConditionalProbResult(pIntersectionExpr, pBExpr, null, "", "", error = e.message ?: "Calculation failed")
        }
    }

    /**
     * PDF §1.1: Law of Total Probability & Bayes' Theorem
     *   P(A) = Σ P(H_i) * P(A | H_i)
     *   P(H_k | A) = P(H_k) * P(A | H_k) / P(A)
     */
    fun calculateTotalAndBayes(
        hypotheses: List<Pair<String, String>>,
        precision: Int = 6
    ): TotalBayesResult {
        val nonEmpty = hypotheses.filter { it.first.isNotBlank() || it.second.isNotBlank() }
        if (nonEmpty.isEmpty()) {
            return TotalBayesResult("", "", null, emptyList(), error = "Add at least one hypothesis Hᵢ with P(Hᵢ) and P(A|Hᵢ).")
        }
        return try {
            SymjaUtils.evaluate { eval ->
                val cleanedPairs = mutableListOf<Pair<String, String>>()
                val numericPairs = mutableListOf<Pair<Double, Double>>()

                for ((idx, pair) in nonEmpty.withIndex()) {
                    if (pair.first.isBlank() || pair.second.isBlank()) {
                        return@evaluate TotalBayesResult(
                            "", "", null, emptyList(),
                            error = "Hypothesis H${idx + 1} is missing P(H${idx + 1}) or P(A|H${idx + 1})."
                        )
                    }
                    val phClean = SymjaUtils.prepareForSymja(pair.first)
                    val paClean = SymjaUtils.prepareForSymja(pair.second)
                    val phVal = evalDouble(eval, phClean)
                    val paVal = evalDouble(eval, paClean)
                    if (phVal == null || paVal == null) {
                        return@evaluate TotalBayesResult(
                            "", "", null, emptyList(),
                            error = "Invalid numeric expression in hypothesis H${idx + 1}."
                        )
                    }
                    if (phVal < -1e-9 || phVal > 1.0 + 1e-9 || paVal < -1e-9 || paVal > 1.0 + 1e-9) {
                        return@evaluate TotalBayesResult(
                            "", "", null, emptyList(),
                            error = "All probabilities in H${idx + 1} must be in [0, 1]."
                        )
                    }
                    cleanedPairs.add(phClean to paClean)
                    numericPairs.add(phVal to paVal)
                }

                val sumH = numericPairs.sumOf { it.first }
                val warning = if (abs(sumH - 1.0) > 1e-5) {
                    "Note: Σ P(Hᵢ) = ${CalcFuncs.formatResult(sumH, 4)} ≠ 1 (hypotheses should form a complete system)."
                } else null

                val jointExprs = cleanedPairs.map { (ph, pa) -> "Rationalize[($ph) * ($pa)]" }
                val totalRaw = eval.eval("Simplify[${jointExprs.joinToString(" + ")}]").toString()
                val totalVal = numericPairs.sumOf { it.first * it.second }

                if (totalVal <= 1e-15) {
                    return@evaluate TotalBayesResult(
                        totalProbExact = "0",
                        totalProbDecimal = "0",
                        hypothesisSumWarning = warning,
                        rows = emptyList(),
                        error = "P(A) = 0, so Bayes posterior probabilities P(Hₖ|A) are undefined."
                    )
                }

                val rows = cleanedPairs.mapIndexed { idx, (ph, pa) ->
                    val jointRaw = eval.eval("Simplify[Rationalize[($ph) * ($pa)]]").toString()
                    val postRaw = eval.eval("Simplify[($jointRaw) / ($totalRaw)]").toString()
                    val (phVal, paVal) = numericPairs[idx]
                    val postDec = (phVal * paVal) / totalVal
                    BayesHypothesisRow(
                        index = idx + 1,
                        pHi = SymjaUtils.formatResult(ph),
                        pAGivenHi = SymjaUtils.formatResult(pa),
                        jointProduct = SymjaUtils.formatResult(jointRaw),
                        posteriorExact = SymjaUtils.formatResult(postRaw),
                        posteriorDecimal = CalcFuncs.formatResult(postDec, precision)
                    )
                }

                TotalBayesResult(
                    totalProbExact = SymjaUtils.formatResult(totalRaw),
                    totalProbDecimal = CalcFuncs.formatResult(totalVal, precision),
                    hypothesisSumWarning = warning,
                    rows = rows
                )
            }
        } catch (e: Exception) {
            TotalBayesResult("", "", null, emptyList(), error = e.message ?: "Calculation failed")
        }
    }

    /**
     * PDF §1.2: Complete analysis of a Discrete Random Variable (ДСВ):
     * 1. Solve for unknown parameter `a` (if present in p_i) via Σ p_i = 1 with p_i ≥ 0.
     * 2. Construct step cumulative distribution function F(x) = P(X < x).
     * 3. Compute interval probability P(low </≤ X </≤ high) via both F(x) and direct sum.
     * 4. Compute numerical characteristics: M(X), M(X²), D(X), σ_X.
     */
    fun analyzeDiscreteRV(
        entries: List<Pair<String, String>>,
        intervalLower: String = "",
        intervalUpper: String = "",
        lowerInclusive: Boolean = true,
        upperInclusive: Boolean = false,
        precision: Int = 6
    ): DiscreteRvResult {
        val nonEmpty = entries.filter { it.first.isNotBlank() || it.second.isNotBlank() }
        if (nonEmpty.isEmpty()) {
            return DiscreteRvResult(error = "Enter at least one (xᵢ, pᵢ) pair in the distribution table.")
        }

        return try {
            SymjaUtils.evaluate { eval ->
                val rawX = mutableListOf<String>()
                val rawP = mutableListOf<String>()
                val numX = mutableListOf<Double>()

                for ((idx, pair) in nonEmpty.withIndex()) {
                    if (pair.first.isBlank() || pair.second.isBlank()) {
                        return@evaluate DiscreteRvResult(error = "Row ${idx + 1} is missing x${idx + 1} or p${idx + 1}.")
                    }
                    val xc = SymjaUtils.prepareForSymja(pair.first)
                    val pc = SymjaUtils.prepareForSymja(pair.second)
                    val xv = evalDouble(eval, xc)
                        ?: return@evaluate DiscreteRvResult(error = "Value x${idx + 1} must be a real number.")
                    rawX.add(xc)
                    rawP.add(pc)
                    numX.add(xv)
                }

                // Step 1: Detect unknown parameter (e.g., 'a') in p_i
                val sumPExpr = rawP.joinToString(" + ") { "Rationalize[$it]" }
                val varsRaw = eval.eval("Variables[$sumPExpr]").toString()
                    .removeSurrounding("{", "}")
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && it.all { ch -> ch.isLetter() } && it != "Pi" && it != "E" && it != "I" }

                if (varsRaw.size > 1) {
                    return@evaluate DiscreteRvResult(error = "At most one unknown parameter (e.g. a) is supported in probabilities.")
                }

                var paramName: String? = null
                var paramExact: String? = null
                var paramDec: String? = null
                var rejectedNote: String? = null
                val resolvedPRaw = mutableListOf<String>()
                val resolvedPNum = mutableListOf<Double>()

                if (varsRaw.size == 1) {
                    val pVar = varsRaw.first()
                    paramName = pVar
                    var solveStr = eval.eval("Solve[($sumPExpr) == 1, $pVar]").toString()
                    if (solveStr == "{}" || solveStr.startsWith("Solve")) {
                        solveStr = eval.eval("NSolve[($sumPExpr) == 1, $pVar]").toString()
                    }
                    val candidates = SymjaUtils.parseSolveResult(solveStr).mapNotNull { entry ->
                        val parts = entry.split("->")
                        if (parts.size == 2 && parts[0].trim() == pVar) parts[1].trim() else null
                    }.distinct()

                    if (candidates.isEmpty()) {
                        return@evaluate DiscreteRvResult(error = "Could not solve Σ pᵢ = 1 for parameter $pVar.")
                    }

                    val validCandidates = mutableListOf<Pair<String, Double>>()
                    val rejectedCandidates = mutableListOf<String>()

                    for (cand in candidates) {
                        // Must be real
                        val imVal = evalDouble(eval, "Im[$cand]")
                        val reVal = evalDouble(eval, "Re[$cand]")
                        if (reVal == null || (imVal != null && abs(imVal) > 1e-7)) {
                            rejectedCandidates.add(SymjaUtils.formatResult(cand))
                            continue
                        }
                        val allValid = rawP.all { pExpr ->
                            val pv = evalDouble(eval, "ReplaceAll[$pExpr, $pVar -> ($cand)]")
                            pv != null && pv >= -1e-9 && pv <= 1.0 + 1e-9
                        }
                        if (allValid) {
                            validCandidates.add(cand to reVal)
                        } else {
                            rejectedCandidates.add(SymjaUtils.formatResult(cand))
                        }
                    }

                    if (validCandidates.isEmpty()) {
                        return@evaluate DiscreteRvResult(
                            error = "No valid root for $pVar satisfies pᵢ ≥ 0 (found: ${candidates.joinToString { SymjaUtils.formatResult(it) }})."
                        )
                    }

                    val chosen = validCandidates.first()
                    paramExact = SymjaUtils.formatResult(chosen.first)
                    paramDec = CalcFuncs.formatResult(chosen.second, precision)
                    if (rejectedCandidates.isNotEmpty()) {
                        rejectedNote = "Rejected $pVar = ${rejectedCandidates.joinToString(", ")} (violates pᵢ ≥ 0)"
                    }

                    for (pExpr in rawP) {
                        val sub = eval.eval("Simplify[Rationalize[ReplaceAll[$pExpr, $pVar -> (${chosen.first})]]]").toString()
                        val subVal = evalDouble(eval, sub) ?: 0.0
                        resolvedPRaw.add(sub)
                        resolvedPNum.add(subVal)
                    }
                } else {
                    for (pExpr in rawP) {
                        val cleaned = eval.eval("Simplify[Rationalize[$pExpr]]").toString()
                        val pv = evalDouble(eval, cleaned)
                            ?: return@evaluate DiscreteRvResult(error = "Invalid probability expression: $pExpr")
                        if (pv < -1e-9 || pv > 1.0 + 1e-9) {
                            return@evaluate DiscreteRvResult(error = "Probability $pExpr = ${CalcFuncs.formatResult(pv, 4)} must be in [0, 1].")
                        }
                        resolvedPRaw.add(cleaned)
                        resolvedPNum.add(pv)
                    }
                }

                val sumPVal = resolvedPNum.sum()
                val warning = if (abs(sumPVal - 1.0) > 1e-5) {
                    "Warning: Σ pᵢ = ${CalcFuncs.formatResult(sumPVal, 4)} ≠ 1."
                } else null

                // Sort by x_1 < x_2 < ... < x_n (merging duplicate x values if any)
                val sortedIndices = numX.indices.sortedBy { numX[it] }
                val sortedRawX = sortedIndices.map { rawX[it] }
                val sortedNumX = sortedIndices.map { numX[it] }
                val sortedRawP = sortedIndices.map { resolvedPRaw[it] }
                val sortedNumP = sortedIndices.map { resolvedPNum[it] }

                val resolvedEntries = sortedRawX.indices.map { i ->
                    DrvEntry(
                        xExact = SymjaUtils.formatResult(sortedRawX[i]),
                        xNumeric = sortedNumX[i],
                        pExact = SymjaUtils.formatResult(sortedRawP[i]),
                        pNumeric = sortedNumP[i]
                    )
                }

                // Step 2: Build CDF F(x) = P(X < x) (PDF §1.2 convention)
                val cdfIntervals = mutableListOf<DrvCdfInterval>()
                val caseRows = mutableListOf<String>()

                val x1Latex = SymjaUtils.toLaTeX(sortedRawX.first())
                cdfIntervals.add(DrvCdfInterval("x \\le $x1Latex", "0", "0"))
                caseRows.add("0, & x \\le $x1Latex")

                var cumRaw = "0"
                var cumNum = 0.0
                for (k in 0 until sortedRawX.size - 1) {
                    cumRaw = eval.eval("Simplify[($cumRaw) + (${sortedRawP[k]})]").toString()
                    cumNum += sortedNumP[k]
                    val xkLatex = SymjaUtils.toLaTeX(sortedRawX[k])
                    val xNextLatex = SymjaUtils.toLaTeX(sortedRawX[k + 1])
                    val cond = "$xkLatex < x \\le $xNextLatex"
                    cdfIntervals.add(
                        DrvCdfInterval(
                            conditionLatex = cond,
                            valueExact = SymjaUtils.formatResult(cumRaw),
                            valueDecimal = CalcFuncs.formatResult(cumNum, precision)
                        )
                    )
                    caseRows.add("${SymjaUtils.toLaTeX(cumRaw)}, & $cond")
                }

                val xnLatex = SymjaUtils.toLaTeX(sortedRawX.last())
                cdfIntervals.add(DrvCdfInterval("x > $xnLatex", "1", "1"))
                caseRows.add("1, & x > $xnLatex")

                val cdfPiecewiseLatex = "F(x) = \\begin{cases} ${caseRows.joinToString(" \\\\ ")} \\end{cases}"

                // Step 3: Interval probability (optional)
                val intervalResult = if (intervalLower.isNotBlank() && intervalUpper.isNotBlank()) {
                    computeIntervalProbability(
                        eval = eval,
                        sortedNumX = sortedNumX,
                        sortedRawP = sortedRawP,
                        sortedNumP = sortedNumP,
                        lowerExpr = intervalLower,
                        upperExpr = intervalUpper,
                        lowerInclusive = lowerInclusive,
                        upperInclusive = upperInclusive,
                        precision = precision
                    )
                } else null

                // Step 4: Numerical characteristics (MX, MX², DX, σX)
                val mxExpr = sortedRawX.indices.joinToString(" + ") { i ->
                    "Rationalize[(${sortedRawX[i]}) * (${sortedRawP[i]})]"
                }
                val mx2Expr = sortedRawX.indices.joinToString(" + ") { i ->
                    "Rationalize[(${sortedRawX[i]})^2 * (${sortedRawP[i]})]"
                }

                val mxRaw = eval.eval("Simplify[$mxExpr]").toString()
                val mx2Raw = eval.eval("Simplify[$mx2Expr]").toString()
                val dxRaw = eval.eval("Simplify[($mx2Raw) - ($mxRaw)^2]").toString()
                val sigmaRaw = eval.eval("Simplify[Sqrt[$dxRaw]]").toString()

                val mxNum = sortedNumX.indices.sumOf { sortedNumX[it] * sortedNumP[it] }
                val mx2Num = sortedNumX.indices.sumOf { sortedNumX[it] * sortedNumX[it] * sortedNumP[it] }
                val dxNum = (mx2Num - mxNum * mxNum).coerceAtLeast(0.0)
                val sigmaNum = kotlin.math.sqrt(dxNum)

                DiscreteRvResult(
                    parameterName = paramName,
                    parameterValueExact = paramExact,
                    parameterValueDecimal = paramDec,
                    rejectedRootsNote = rejectedNote,
                    resolvedEntries = resolvedEntries,
                    cdfIntervals = cdfIntervals,
                    cdfPiecewiseLatex = cdfPiecewiseLatex,
                    intervalProb = intervalResult,
                    expectedValueExact = SymjaUtils.formatResult(mxRaw),
                    expectedValueDecimal = CalcFuncs.formatResult(mxNum, precision),
                    secondMomentExact = SymjaUtils.formatResult(mx2Raw),
                    secondMomentDecimal = CalcFuncs.formatResult(mx2Num, precision),
                    varianceExact = SymjaUtils.formatResult(dxRaw),
                    varianceDecimal = CalcFuncs.formatResult(dxNum, precision),
                    stdDevExact = SymjaUtils.formatResult(sigmaRaw),
                    stdDevDecimal = CalcFuncs.formatResult(sigmaNum, precision),
                    warning = warning
                )
            }
        } catch (e: Exception) {
            DiscreteRvResult(error = e.message ?: "Discrete RV calculation failed")
        }
    }

    private fun computeIntervalProbability(
        eval: ExprEvaluator,
        sortedNumX: List<Double>,
        sortedRawP: List<String>,
        sortedNumP: List<Double>,
        lowerExpr: String,
        upperExpr: String,
        lowerInclusive: Boolean,
        upperInclusive: Boolean,
        precision: Int
    ): DrvIntervalProbResult? {
        val aClean = SymjaUtils.prepareForSymja(lowerExpr)
        val bClean = SymjaUtils.prepareForSymja(upperExpr)
        val aVal = evalDouble(eval, aClean) ?: return null
        val bVal = evalDouble(eval, bClean) ?: return null

        val leftOp = if (lowerInclusive) "\\le" else "<"
        val rightOp = if (upperInclusive) "\\le" else "<"
        val aLatex = SymjaUtils.toLaTeX(aClean)
        val bLatex = SymjaUtils.toLaTeX(bClean)
        val labelLatex = "P($aLatex $leftOp X $rightOp $bLatex)"

        val matchingIndices = sortedNumX.indices.filter { i ->
            val x = sortedNumX[i]
            val passLeft = if (lowerInclusive) x >= aVal - 1e-12 else x > aVal + 1e-12
            val passRight = if (upperInclusive) x <= bVal + 1e-12 else x < bVal - 1e-12
            passLeft && passRight
        }

        val probRaw = if (matchingIndices.isEmpty()) {
            "0"
        } else {
            eval.eval("Simplify[${matchingIndices.joinToString(" + ") { "(${sortedRawP[it]})" }}]").toString()
        }
        val probNum = matchingIndices.sumOf { sortedNumP[it] }

        // Method 1 (via F(x) = P(X < x))
        fun evalCdfAt(boundVal: Double): String {
            val idxs = sortedNumX.indices.filter { sortedNumX[it] < boundVal - 1e-12 }
            return if (idxs.isEmpty()) "0" else eval.eval("Simplify[${idxs.joinToString(" + ") { "(${sortedRawP[it]})" }}]").toString()
        }

        fun evalPointMass(boundVal: Double): String {
            val idxs = sortedNumX.indices.filter { abs(sortedNumX[it] - boundVal) <= 1e-12 }
            return if (idxs.isEmpty()) "0" else eval.eval("Simplify[${idxs.joinToString(" + ") { "(${sortedRawP[it]})" }}]").toString()
        }

        val fB = evalCdfAt(bVal)
        val fA = evalCdfAt(aVal)
        val pAtB = evalPointMass(bVal)
        val pAtA = evalPointMass(aVal)

        val methodCdfLatex = when {
            lowerInclusive && !upperInclusive ->
                "F($bLatex) - F($aLatex) = ${SymjaUtils.toLaTeX(fB)} - ${SymjaUtils.toLaTeX(fA)} = ${SymjaUtils.toLaTeX(probRaw)}"
            lowerInclusive && upperInclusive ->
                "F($bLatex) - F($aLatex) + P(X=$bLatex) = ${SymjaUtils.toLaTeX(fB)} - ${SymjaUtils.toLaTeX(fA)} + ${SymjaUtils.toLaTeX(pAtB)} = ${SymjaUtils.toLaTeX(probRaw)}"
            !lowerInclusive && !upperInclusive ->
                "F($bLatex) - F($aLatex) - P(X=$aLatex) = ${SymjaUtils.toLaTeX(fB)} - ${SymjaUtils.toLaTeX(fA)} - ${SymjaUtils.toLaTeX(pAtA)} = ${SymjaUtils.toLaTeX(probRaw)}"
            else ->
                "F($bLatex) - F($aLatex) + P(X=$bLatex) - P(X=$aLatex) = ${SymjaUtils.toLaTeX(probRaw)}"
        }

        val methodDirectLatex = if (matchingIndices.isEmpty()) {
            "0 \\text{ (no } x_i \\text{ in interval)}"
        } else {
            val terms = matchingIndices.joinToString(" + ") { SymjaUtils.toLaTeX(sortedRawP[it]) }
            "$terms = ${SymjaUtils.toLaTeX(probRaw)}"
        }

        return DrvIntervalProbResult(
            labelLatex = labelLatex,
            exactValue = SymjaUtils.formatResult(probRaw),
            decimalValue = CalcFuncs.formatResult(probNum, precision),
            methodCdfLatex = methodCdfLatex,
            methodDirectLatex = methodDirectLatex
        )
    }

    private fun evalDouble(eval: ExprEvaluator, expr: String): Double? {
        return try {
            eval.eval("N[$expr]").toString().toDoubleOrNull()?.takeIf { !it.isNaN() && !it.isInfinite() }
        } catch (_: Exception) {
            null
        }
    }
}
