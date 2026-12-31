package com.xemophon.aljabr.modules.calculus.integrate.geometric

import com.xemophon.aljabr.data.SymjaUtils
import com.xemophon.aljabr.modules.algebra.complex.ComplexFuncs
import com.xemophon.aljabr.modules.basic.CalcFuncs
import org.matheclipse.core.eval.ExprEvaluator

enum class GeoIntegMode(val title: String) {
    LINE_1("Line I (ds)"),
    LINE_2("Line II (dx, dy)"),
    COMPLEX_LINE("Complex ∫f(z)dz")
}

enum class Line1CurveType(val title: String) {
    EXPLICIT("y = g(x)"),
    PARAMETRIC("Parametric"),
    POLYGONAL("Polygonal")
}

enum class Line2Method(val title: String) {
    EXPLICIT("y = g(x)"),
    PARAMETRIC("Parametric"),
    POLYGONAL("Polygonal"),
    GREEN("Green's")
}

enum class GreenContourType(val title: String) {
    CIRCLE("Circle"),
    SHIFTED_CIRCLE("Shifted Circle"),
    ELLIPSE("Ellipse"),
    POLYGON("Polygon")
}

enum class ComplexIntegralMethod(val title: String) {
    PARAMETRIC("Parametric"),
    NEWTON_LEIBNIZ("Newton–Leibniz"),
    CAUCHY_CIRCLE("Cauchy |z-z₀|=R")
}

data class Vertex2D(
    val x: String = "0",
    val y: String = "0"
)

data class GeoIntegDetail(
    val label: String,
    val value: String,
    val rawValue: String? = null
)

data class GeoIntegResult(
    val modeTitle: String,
    val antiDerivativeResult: String? = null,
    val rawAntiDerivative: String? = null,
    val symbolicResult: String,
    val rawSymbolicResult: String = "",
    val numericResult: String? = null,
    val rawNumericResult: String? = null,
    val formulaLatex: String = "",
    val details: List<GeoIntegDetail> = emptyList(),
    val error: String? = null
)

object GeoIntegFunc {

    /**
     * Warms up the CAS engine for integration on a background thread.
     */
    fun warmUp() {
        try {
            SymjaUtils.evaluate { eval ->
                eval.eval("Integrate[x*y, x, y]")
            }
        } catch (_: Throwable) {
        }
    }

    // =========================================================================
    // PDF §3.1: LINE INTEGRALS OF THE FIRST KIND  ∫_C f(x, y[, z]) ds
    // =========================================================================

    fun calculateLine1Explicit(
        fXY: String,
        yOfX: String,
        lowerX: String,
        upperX: String
    ): GeoIntegResult {
        if (fXY.isBlank() || yOfX.isBlank() || lowerX.isBlank() || upperX.isBlank()) {
            return GeoIntegResult("Line Integral I (Explicit)", symbolicResult = "Error", error = "Fill in f(x, y), y = g(x), and x bounds [a, b].")
        }
        return try {
            SymjaUtils.evaluate { eval ->
                val f = SymjaUtils.prepareForSymja(fXY)
                val g = SymjaUtils.prepareForSymja(yOfX)
                val a = SymjaUtils.prepareForSymja(lowerX)
                val b = SymjaUtils.prepareForSymja(upperX)

                val dg = eval.eval("Simplify[D[$g, x]]").toString()
                val ds = eval.eval("Simplify[Sqrt[1 + ($dg)^2]]").toString()
                val fSub = eval.eval("Simplify[ReplaceAll[$f, y -> ($g)]]").toString()
                val integrand = eval.eval("Simplify[TrigReduce[Expand[($fSub) * ($ds)]]]").toString()

                val indefCmd = "Simplify[Integrate[$integrand, x]]"
                val symCmd = "Simplify[Integrate[$integrand, {x, $a, $b}]]"
                val formulaLatex = "\\int_{${SymjaUtils.toLaTeX(lowerX)}}^{${SymjaUtils.toLaTeX(upperX)}} f(x, g(x))\\sqrt{1 + [g'(x)]^2}\\,dx"

                val tuple = evaluateAntiAndSymbolicAndNumeric(
                    eval = eval,
                    indefCmd = indefCmd,
                    symCmd = symCmd,
                    integrand = integrand,
                    boundsList = listOf("x" to (a to b)),
                    lowerBoundLatex = SymjaUtils.toLaTeX(lowerX),
                    upperBoundLatex = SymjaUtils.toLaTeX(upperX)
                )

                GeoIntegResult(
                    modeTitle = "Line Integral I — Explicit y = g(x)",
                    antiDerivativeResult = tuple.antiDeriv,
                    rawAntiDerivative = tuple.rawAnti,
                    symbolicResult = tuple.symRes,
                    rawSymbolicResult = tuple.rawSym,
                    numericResult = tuple.numRes,
                    rawNumericResult = tuple.rawNum,
                    formulaLatex = formulaLatex,
                    details = listOf(
                        GeoIntegDetail("Arc element ds", "${SymjaUtils.formatResult(ds)} dx", ds)
                    )
                )
            }
        } catch (e: Exception) {
            GeoIntegResult("Line Integral I (Explicit)", symbolicResult = "Error", error = e.message ?: "Calculation failed")
        }
    }

    fun calculateLine1Parametric(
        fExpr: String,
        paramX: String,
        paramY: String,
        paramZ: String = "",
        lowerT: String,
        upperT: String
    ): GeoIntegResult {
        if (fExpr.isBlank() || paramX.isBlank() || paramY.isBlank() || lowerT.isBlank() || upperT.isBlank()) {
            return GeoIntegResult("Line Integral I (Parametric)", symbolicResult = "Error", error = "Fill in f, x(t), y(t), and t bounds [α, β].")
        }
        return try {
            SymjaUtils.evaluate { eval ->
                val f = SymjaUtils.prepareForSymja(fExpr)
                val (xt, yt) = normalizeParametricCurve(eval, paramX, paramY)
                val zt = paramZ.trim().takeIf { it.isNotEmpty() }?.let { SymjaUtils.prepareForSymja(it) }
                val a = SymjaUtils.prepareForSymja(lowerT)
                val b = SymjaUtils.prepareForSymja(upperT)

                val subRules = if (zt != null) {
                    "{x -> ($xt), y -> ($yt), z -> ($zt)}"
                } else {
                    "{x -> ($xt), y -> ($yt)}"
                }
                val fSub = eval.eval("Simplify[ReplaceAll[$f, $subRules]]").toString()
                val ds = computeSimplifiedArcElement(eval, xt, yt, zt)
                val integrand = eval.eval("Simplify[TrigReduce[Expand[($fSub) * ($ds)]]]").toString()

                val indefCmd = "Simplify[Integrate[$integrand, t]]"
                val symCmd = "Simplify[Integrate[$integrand, {t, $a, $b}]]"
                val formulaLatex = if (zt != null) {
                    "\\int_{${SymjaUtils.toLaTeX(lowerT)}}^{${SymjaUtils.toLaTeX(upperT)}} f(x(t), y(t), z(t))\\sqrt{[x'(t)]^2 + [y'(t)]^2 + [z'(t)]^2}\\,dt"
                } else {
                    "\\int_{${SymjaUtils.toLaTeX(lowerT)}}^{${SymjaUtils.toLaTeX(upperT)}} f(x(t), y(t))\\sqrt{[x'(t)]^2 + [y'(t)]^2}\\,dt"
                }

                val tuple = evaluateAntiAndSymbolicAndNumeric(
                    eval = eval,
                    indefCmd = indefCmd,
                    symCmd = symCmd,
                    integrand = integrand,
                    boundsList = listOf("t" to (a to b)),
                    lowerBoundLatex = SymjaUtils.toLaTeX(lowerT),
                    upperBoundLatex = SymjaUtils.toLaTeX(upperT)
                )

                GeoIntegResult(
                    modeTitle = if (zt != null) "Line Integral I — 3D Parametric" else "Line Integral I — Parametric",
                    antiDerivativeResult = tuple.antiDeriv,
                    rawAntiDerivative = tuple.rawAnti,
                    symbolicResult = tuple.symRes,
                    rawSymbolicResult = tuple.rawSym,
                    numericResult = tuple.numRes,
                    rawNumericResult = tuple.rawNum,
                    formulaLatex = formulaLatex,
                    details = listOf(
                        GeoIntegDetail("Arc element ds", "${SymjaUtils.formatResult(ds)} dt", ds)
                    )
                )
            }
        } catch (e: Exception) {
            GeoIntegResult("Line Integral I (Parametric)", symbolicResult = "Error", error = e.message ?: "Calculation failed")
        }
    }

    fun calculateLine1Polygonal(
        fXY: String,
        vertices: List<Vertex2D>,
        closedContour: Boolean = false
    ): GeoIntegResult {
        if (fXY.isBlank() || vertices.size < 2) {
            return GeoIntegResult("Line Integral I (Polygonal)", symbolicResult = "Error", error = "Enter f(x, y) and at least 2 vertices.")
        }
        return try {
            SymjaUtils.evaluate { eval ->
                val f = SymjaUtils.prepareForSymja(fXY)
                val segPairs = buildSegmentPairs(vertices, closedContour)
                val segmentRawResults = mutableListOf<String>()
                val details = mutableListOf<GeoIntegDetail>()

                for ((idx, pair) in segPairs.withIndex()) {
                    val (p1, p2) = pair
                    val x1 = SymjaUtils.prepareForSymja(p1.x.ifBlank { "0" })
                    val y1 = SymjaUtils.prepareForSymja(p1.y.ifBlank { "0" })
                    val x2 = SymjaUtils.prepareForSymja(p2.x.ifBlank { "0" })
                    val y2 = SymjaUtils.prepareForSymja(p2.y.ifBlank { "0" })

                    val dx = "($x2) - ($x1)"
                    val dy = "($y2) - ($y1)"
                    val xt = "($x1) + t * ($dx)"
                    val yt = "($y1) + t * ($dy)"
                    val len = eval.eval("Simplify[Sqrt[($dx)^2 + ($dy)^2]]").toString()
                    val fSub = eval.eval("Simplify[ReplaceAll[$f, {x -> ($xt), y -> ($yt)}]]").toString()
                    val integrand = eval.eval("Simplify[Expand[($fSub) * ($len)]]").toString()
                    val segSym = eval.eval("Simplify[Integrate[$integrand, {t, 0, 1}]]").toString()

                    val effectiveSeg = if (segSym.contains("Integrate", ignoreCase = true) || segSym == "\$Failed") {
                        eval.eval("NIntegrate[$integrand, {t, 0, 1}]").toString()
                    } else segSym

                    segmentRawResults.add(effectiveSeg)
                    details.add(
                        GeoIntegDetail(
                            label = "Segment C${idx + 1}: (${p1.x}, ${p1.y}) → (${p2.x}, ${p2.y})",
                            value = SymjaUtils.formatResult(effectiveSeg),
                            rawValue = effectiveSeg
                        )
                    )
                }

                val sumRaw = eval.eval("Simplify[${segmentRawResults.joinToString(" + ") { "($it)" }}]").toString()
                val symFormatted = SymjaUtils.formatResult(sumRaw)
                val numVal = try {
                    val n = SymjaUtils.calculateNumerical(sumRaw, useRadians = true, precision = 6)
                    if (n.isNotEmpty() && n != symFormatted) n else null
                } catch (_: Exception) { null }

                GeoIntegResult(
                    modeTitle = "Line Integral I — Polygonal Path",
                    symbolicResult = symFormatted,
                    rawSymbolicResult = sumRaw,
                    numericResult = numVal,
                    rawNumericResult = numVal,
                    formulaLatex = "\\int_C f(x, y)\\,ds = \\sum_{j=1}^{${segPairs.size}} \\int_{C_j} f(x, y)\\,ds",
                    details = details
                )
            }
        } catch (e: Exception) {
            GeoIntegResult("Line Integral I (Polygonal)", symbolicResult = "Error", error = e.message ?: "Calculation failed")
        }
    }

    // =========================================================================
    // PDF §3.2: LINE INTEGRALS OF THE SECOND KIND  ∫_C P dx + Q dy  &  GREEN'S
    // =========================================================================

    fun calculateLine2Explicit(
        pXY: String,
        qXY: String,
        yOfX: String,
        lowerX: String,
        upperX: String
    ): GeoIntegResult {
        if ((pXY.isBlank() && qXY.isBlank()) || yOfX.isBlank() || lowerX.isBlank() || upperX.isBlank()) {
            return GeoIntegResult("Line Integral II (Explicit)", symbolicResult = "Error", error = "Fill in P(x, y), Q(x, y), y = g(x), and x bounds [a, b].")
        }
        return try {
            SymjaUtils.evaluate { eval ->
                val p = SymjaUtils.prepareForSymja(pXY.ifBlank { "0" })
                val q = SymjaUtils.prepareForSymja(qXY.ifBlank { "0" })
                val g = SymjaUtils.prepareForSymja(yOfX)
                val a = SymjaUtils.prepareForSymja(lowerX)
                val b = SymjaUtils.prepareForSymja(upperX)

                val dg = eval.eval("Simplify[D[$g, x]]").toString()
                val pSub = eval.eval("Simplify[ReplaceAll[$p, y -> ($g)]]").toString()
                val qSub = eval.eval("Simplify[ReplaceAll[$q, y -> ($g)]]").toString()
                val integrand = eval.eval("Simplify[TrigReduce[Expand[($pSub) + ($qSub) * ($dg)]]]").toString()

                val indefCmd = "Simplify[Integrate[$integrand, x]]"
                val symCmd = "Simplify[Integrate[$integrand, {x, $a, $b}]]"
                val formulaLatex = "\\int_{${SymjaUtils.toLaTeX(lowerX)}}^{${SymjaUtils.toLaTeX(upperX)}} \\left[P(x, g(x)) + Q(x, g(x)) g'(x)\\right] dx"

                val tuple = evaluateAntiAndSymbolicAndNumeric(
                    eval = eval,
                    indefCmd = indefCmd,
                    symCmd = symCmd,
                    integrand = integrand,
                    boundsList = listOf("x" to (a to b)),
                    lowerBoundLatex = SymjaUtils.toLaTeX(lowerX),
                    upperBoundLatex = SymjaUtils.toLaTeX(upperX)
                )

                GeoIntegResult(
                    modeTitle = "Line Integral II — Explicit y = g(x)",
                    antiDerivativeResult = tuple.antiDeriv,
                    rawAntiDerivative = tuple.rawAnti,
                    symbolicResult = tuple.symRes,
                    rawSymbolicResult = tuple.rawSym,
                    numericResult = tuple.numRes,
                    rawNumericResult = tuple.rawNum,
                    formulaLatex = formulaLatex
                )
            }
        } catch (e: Exception) {
            GeoIntegResult("Line Integral II (Explicit)", symbolicResult = "Error", error = e.message ?: "Calculation failed")
        }
    }

    fun calculateLine2Parametric(
        pXY: String,
        qXY: String,
        paramX: String,
        paramY: String,
        lowerT: String,
        upperT: String
    ): GeoIntegResult {
        if ((pXY.isBlank() && qXY.isBlank()) || paramX.isBlank() || paramY.isBlank() || lowerT.isBlank() || upperT.isBlank()) {
            return GeoIntegResult("Line Integral II (Parametric)", symbolicResult = "Error", error = "Fill in P(x, y), Q(x, y), x(t), y(t), and t bounds [α, β].")
        }
        return try {
            SymjaUtils.evaluate { eval ->
                val p = SymjaUtils.prepareForSymja(pXY.ifBlank { "0" })
                val q = SymjaUtils.prepareForSymja(qXY.ifBlank { "0" })
                val (xt, yt) = normalizeParametricCurve(eval, paramX, paramY)
                val a = SymjaUtils.prepareForSymja(lowerT)
                val b = SymjaUtils.prepareForSymja(upperT)

                val dx = eval.eval("Simplify[D[$xt, t]]").toString()
                val dy = eval.eval("Simplify[D[$yt, t]]").toString()
                val pSub = eval.eval("Simplify[ReplaceAll[$p, {x -> ($xt), y -> ($yt)}]]").toString()
                val qSub = eval.eval("Simplify[ReplaceAll[$q, {x -> ($xt), y -> ($yt)}]]").toString()

                val integrand = eval.eval("Simplify[TrigReduce[Expand[($pSub) * ($dx) + ($qSub) * ($dy)]]]").toString()
                val indefCmd = "Simplify[Integrate[$integrand, t]]"
                val symCmd = "Simplify[Integrate[$integrand, {t, $a, $b}]]"

                val formulaLatex = "\\int_{${SymjaUtils.toLaTeX(lowerT)}}^{${SymjaUtils.toLaTeX(upperT)}} \\left[P(x(t), y(t)) x'(t) + Q(x(t), y(t)) y'(t)\\right] dt"

                val tuple = evaluateAntiAndSymbolicAndNumeric(
                    eval = eval,
                    indefCmd = indefCmd,
                    symCmd = symCmd,
                    integrand = integrand,
                    boundsList = listOf("t" to (a to b)),
                    lowerBoundLatex = SymjaUtils.toLaTeX(lowerT),
                    upperBoundLatex = SymjaUtils.toLaTeX(upperT)
                )

                GeoIntegResult(
                    modeTitle = "Line Integral II — Parametric",
                    antiDerivativeResult = tuple.antiDeriv,
                    rawAntiDerivative = tuple.rawAnti,
                    symbolicResult = tuple.symRes,
                    rawSymbolicResult = tuple.rawSym,
                    numericResult = tuple.numRes,
                    rawNumericResult = tuple.rawNum,
                    formulaLatex = formulaLatex
                )
            }
        } catch (e: Exception) {
            GeoIntegResult("Line Integral II (Parametric)", symbolicResult = "Error", error = e.message ?: "Calculation failed")
        }
    }

    fun calculateLine2Polygonal(
        pXY: String,
        qXY: String,
        vertices: List<Vertex2D>,
        closedContour: Boolean = false
    ): GeoIntegResult {
        if ((pXY.isBlank() && qXY.isBlank()) || vertices.size < 2) {
            return GeoIntegResult("Line Integral II (Polygonal)", symbolicResult = "Error", error = "Enter P(x, y), Q(x, y), and at least 2 vertices.")
        }
        return try {
            SymjaUtils.evaluate { eval ->
                val p = SymjaUtils.prepareForSymja(pXY.ifBlank { "0" })
                val q = SymjaUtils.prepareForSymja(qXY.ifBlank { "0" })
                val segPairs = buildSegmentPairs(vertices, closedContour)
                val segmentRawResults = mutableListOf<String>()
                val details = mutableListOf<GeoIntegDetail>()

                for ((idx, pair) in segPairs.withIndex()) {
                    val (p1, p2) = pair
                    val x1 = SymjaUtils.prepareForSymja(p1.x.ifBlank { "0" })
                    val y1 = SymjaUtils.prepareForSymja(p1.y.ifBlank { "0" })
                    val x2 = SymjaUtils.prepareForSymja(p2.x.ifBlank { "0" })
                    val y2 = SymjaUtils.prepareForSymja(p2.y.ifBlank { "0" })

                    val dx = "($x2) - ($x1)"
                    val dy = "($y2) - ($y1)"
                    val xt = "($x1) + t * ($dx)"
                    val yt = "($y1) + t * ($dy)"
                    val pSub = eval.eval("Simplify[ReplaceAll[$p, {x -> ($xt), y -> ($yt)}]]").toString()
                    val qSub = eval.eval("Simplify[ReplaceAll[$q, {x -> ($xt), y -> ($yt)}]]").toString()
                    val integrand = eval.eval("Simplify[Expand[($pSub) * ($dx) + ($qSub) * ($dy)]]").toString()
                    val segSym = eval.eval("Simplify[Integrate[$integrand, {t, 0, 1}]]").toString()

                    val effectiveSeg = if (segSym.contains("Integrate", ignoreCase = true) || segSym == "\$Failed") {
                        eval.eval("NIntegrate[$integrand, {t, 0, 1}]").toString()
                    } else segSym

                    segmentRawResults.add(effectiveSeg)
                    details.add(
                        GeoIntegDetail(
                            label = "Segment C${idx + 1}: (${p1.x}, ${p1.y}) → (${p2.x}, ${p2.y})",
                            value = SymjaUtils.formatResult(effectiveSeg),
                            rawValue = effectiveSeg
                        )
                    )
                }

                val sumRaw = eval.eval("Simplify[${segmentRawResults.joinToString(" + ") { "($it)" }}]").toString()
                val symFormatted = SymjaUtils.formatResult(sumRaw)
                val numVal = try {
                    val n = SymjaUtils.calculateNumerical(sumRaw, useRadians = true, precision = 6)
                    if (n.isNotEmpty() && n != symFormatted) n else null
                } catch (_: Exception) { null }

                GeoIntegResult(
                    modeTitle = if (closedContour) "Line Integral II — Closed Polygon" else "Line Integral II — Polygonal Path",
                    symbolicResult = symFormatted,
                    rawSymbolicResult = sumRaw,
                    numericResult = numVal,
                    rawNumericResult = numVal,
                    formulaLatex = "\\int_C (P\\,dx + Q\\,dy) = \\sum_{j=1}^{${segPairs.size}} \\int_{C_j} (P\\,dx + Q\\,dy)",
                    details = details
                )
            }
        } catch (e: Exception) {
            GeoIntegResult("Line Integral II (Polygonal)", symbolicResult = "Error", error = e.message ?: "Calculation failed")
        }
    }

    /**
     * PDF §3.2: Green's Theorem for positively oriented closed contour C:
     *   ∮_C (P dx + Q dy) = ∬_D (∂Q/∂x - ∂P/∂y) dx dy
     * Supports:
     * - CIRCLE:         x² + y² = R²         (polar: x = r cos α, y = r sin α, J = r)
     * - SHIFTED_CIRCLE: (x - x₀)² + (y - y₀)² = R² (shifted polar: x = x₀ + r cos α, y = y₀ + r sin α, J = r)
     * - ELLIPSE:        x²/a² + y²/b² = 1    (generalized polar: x = a r cos α, y = b r sin α, J = a*b*r, r ∈ [0, 1])
     * - POLYGON:        Closed polygon vertices P₁ → P₂ → ... → Pₖ → P₁
     */
    fun calculateGreensTheorem(
        pXY: String,
        qXY: String,
        contourType: GreenContourType,
        radiusR: String = "1",
        centerX0: String = "0",
        centerY0: String = "0",
        semiAxisA: String = "2",
        semiAxisB: String = "1",
        vertices: List<Vertex2D> = emptyList()
    ): GeoIntegResult {
        if (pXY.isBlank() && qXY.isBlank()) {
            return GeoIntegResult("Green's Theorem", symbolicResult = "Error", error = "Enter P(x, y) and Q(x, y).")
        }
        return try {
            SymjaUtils.evaluate { eval ->
                val p = SymjaUtils.prepareForSymja(pXY.ifBlank { "0" })
                val q = SymjaUtils.prepareForSymja(qXY.ifBlank { "0" })
                val dQdx = eval.eval("Simplify[D[$q, x]]").toString()
                val dPdy = eval.eval("Simplify[D[$p, y]]").toString()
                val curl = eval.eval("Simplify[($dQdx) - ($dPdy)]").toString()

                if (contourType == GreenContourType.POLYGON) {
                    if (vertices.size < 3) {
                        return@evaluate GeoIntegResult("Green's Theorem (Polygon)", symbolicResult = "Error", error = "A closed polygon needs at least 3 vertices.")
                    }
                    val polyRes = calculateLine2Polygonal(pXY, qXY, vertices, closedContour = true)
                    return@evaluate polyRes.copy(
                        modeTitle = "Green's Theorem — Closed Polygon",
                        formulaLatex = "\\oint_C (P\\,dx + Q\\,dy) = \\iint_D \\left(\\frac{\\partial Q}{\\partial x} - \\frac{\\partial P}{\\partial y}\\right) dx\\,dy",
                        details = listOf(
                            GeoIntegDetail("∂Q/∂x - ∂P/∂y", SymjaUtils.formatResult(curl), curl)
                        ) + polyRes.details
                    )
                }

                val (subX, subY, jacobian, rUpper, coordNote) = when (contourType) {
                    GreenContourType.CIRCLE -> {
                        val rClean = SymjaUtils.prepareForSymja(radiusR.ifBlank { "1" })
                        CoordTransform(
                            xExpr = "r * Cos[alpha]",
                            yExpr = "r * Sin[alpha]",
                            jacobian = "r",
                            rUpper = rClean,
                            note = "Polar: x = r cos α, y = r sin α, J = r, r ∈ [0, ${SymjaUtils.formatResult(rClean)}]"
                        )
                    }
                    GreenContourType.SHIFTED_CIRCLE -> {
                        val rClean = SymjaUtils.prepareForSymja(radiusR.ifBlank { "1" })
                        val x0 = SymjaUtils.prepareForSymja(centerX0.ifBlank { "0" })
                        val y0 = SymjaUtils.prepareForSymja(centerY0.ifBlank { "0" })
                        CoordTransform(
                            xExpr = "($x0) + r * Cos[alpha]",
                            yExpr = "($y0) + r * Sin[alpha]",
                            jacobian = "r",
                            rUpper = rClean,
                            note = "Shifted Polar: x = ${SymjaUtils.formatResult(x0)} + r cos α, y = ${SymjaUtils.formatResult(y0)} + r sin α, J = r"
                        )
                    }
                    GreenContourType.ELLIPSE -> {
                        val aClean = SymjaUtils.prepareForSymja(semiAxisA.ifBlank { "2" })
                        val bClean = SymjaUtils.prepareForSymja(semiAxisB.ifBlank { "1" })
                        CoordTransform(
                            xExpr = "($aClean) * r * Cos[alpha]",
                            yExpr = "($bClean) * r * Sin[alpha]",
                            jacobian = "($aClean) * ($bClean) * r",
                            rUpper = "1",
                            note = "Generalized Polar: x = ${SymjaUtils.formatResult(aClean)}r cos α, y = ${SymjaUtils.formatResult(bClean)}r sin α, J = a·b·r, r ∈ [0, 1]"
                        )
                    }
                    GreenContourType.POLYGON -> error("Unreachable")
                }

                val curlSub = eval.eval("Simplify[ReplaceAll[$curl, {x -> ($subX), y -> ($subY)}]]").toString()
                val integrand = eval.eval("Simplify[TrigReduce[Expand[($curlSub) * ($jacobian)]]]").toString()

                val innerRes = eval.eval("Simplify[Integrate[$integrand, {r, 0, $rUpper}]]").toString()
                val symRaw = eval.eval("Simplify[Integrate[$innerRes, {alpha, 0, 2*Pi}]]").toString()
                val hasClosed = !symRaw.contains("Integrate", ignoreCase = true) && symRaw != "\$Failed"

                val symFormatted = if (hasClosed) SymjaUtils.formatResult(symRaw) else "No closed form solution"
                val numVal = if (hasClosed) {
                    try {
                        val n = SymjaUtils.calculateNumerical(symRaw, useRadians = true, precision = 6)
                        if (n.isNotEmpty() && n != symFormatted) n else null
                    } catch (_: Exception) { null }
                } else {
                    try {
                        val n = eval.eval("NIntegrate[NIntegrate[$integrand, {r, 0, $rUpper}], {alpha, 0, 2*Pi}]").toString().toDoubleOrNull()
                        n?.let { CalcFuncs.formatResult(it, 6) }
                    } catch (_: Exception) { null }
                }

                GeoIntegResult(
                    modeTitle = "Green's Theorem — ${contourType.title}",
                    symbolicResult = symFormatted,
                    rawSymbolicResult = if (hasClosed) symRaw else "",
                    numericResult = numVal,
                    rawNumericResult = numVal,
                    formulaLatex = "\\oint_C (P\\,dx + Q\\,dy) = \\iint_D \\left(\\frac{\\partial Q}{\\partial x} - \\frac{\\partial P}{\\partial y}\\right) dx\\,dy",
                    details = listOf(
                        GeoIntegDetail("∂Q/∂x - ∂P/∂y", SymjaUtils.formatResult(curl), curl),
                        GeoIntegDetail("Coordinate Transform", coordNote)
                    )
                )
            }
        } catch (e: Exception) {
            GeoIntegResult("Green's Theorem", symbolicResult = "Error", error = e.message ?: "Green's theorem evaluation failed")
        }
    }

    // =========================================================================
    // PDF §2.2: COMPLEX INTEGRALS  ∫_L f(z) dz  (WRAPPED AS GeoIntegResult)
    // =========================================================================

    fun calculateComplexLineIntegral(
        method: ComplexIntegralMethod,
        fZ: String,
        paramX: String,
        paramY: String,
        lowerT: String,
        upperT: String,
        z0: String,
        z1: String,
        radiusR: String
    ): GeoIntegResult {
        val cRes = when (method) {
            ComplexIntegralMethod.PARAMETRIC ->
                ComplexFuncs.integrateComplexParametric(fZ, paramX, paramY, lowerT, upperT)
            ComplexIntegralMethod.NEWTON_LEIBNIZ ->
                ComplexFuncs.integrateComplexNewtonLeibniz(fZ, z0, z1)
            ComplexIntegralMethod.CAUCHY_CIRCLE ->
                ComplexFuncs.integrateComplexCauchyCircle(fZ, z0, radiusR)
        }

        val details = buildList {
            cRes.analyticNote?.let { add(GeoIntegDetail("Analysis", it)) }
            for (pole in cRes.poles) {
                val status = when {
                    pole.isOnContour -> "ON contour"
                    pole.isInside -> "INSIDE (Res = ${pole.residue ?: "?"})"
                    else -> "OUTSIDE (excluded)"
                }
                val orderLabel = if (pole.order > 1) "order ${pole.order}" else "simple"
                add(GeoIntegDetail("Pole z = ${pole.pole} ($orderLabel)", status))
            }
        }

        return GeoIntegResult(
            modeTitle = cRes.methodTitle,
            antiDerivativeResult = cRes.antiDerivativeLatex,
            symbolicResult = cRes.symbolicResult,
            rawSymbolicResult = cRes.rawSymbolicResult,
            numericResult = cRes.numericResult,
            rawNumericResult = cRes.numericResult,
            formulaLatex = cRes.formulaLatex,
            details = details,
            error = cRes.error
        )
    }

    // =========================================================================
    // INTERNAL HELPERS
    // =========================================================================

    private data class CoordTransform(
        val xExpr: String,
        val yExpr: String,
        val jacobian: String,
        val rUpper: String,
        val note: String
    )

    private fun buildSegmentPairs(vertices: List<Vertex2D>, closed: Boolean): List<Pair<Vertex2D, Vertex2D>> {
        val pairs = mutableListOf<Pair<Vertex2D, Vertex2D>>()
        for (i in 0 until vertices.size - 1) {
            pairs.add(vertices[i] to vertices[i + 1])
        }
        if (closed && vertices.size >= 3) {
            pairs.add(vertices.last() to vertices.first())
        }
        return pairs
    }

    private fun normalizeParametricCurve(
        eval: ExprEvaluator,
        paramX: String,
        paramY: String
    ): Pair<String, String> {
        var xt = SymjaUtils.prepareForSymja(paramX)
        var yt = SymjaUtils.prepareForSymja(paramY)

        val hasT = eval.eval("FreeQ[$xt, t]").toString() == "False" ||
            eval.eval("FreeQ[$yt, t]").toString() == "False"
        val hasX = eval.eval("FreeQ[$xt, x]").toString() == "False" ||
            eval.eval("FreeQ[$yt, x]").toString() == "False"

        if (!hasT && hasX) {
            xt = eval.eval("ReplaceAll[$xt, x -> t]").toString()
            yt = eval.eval("ReplaceAll[$yt, x -> t]").toString()
        }
        return xt to yt
    }

    private fun computeSimplifiedArcElement(
        eval: ExprEvaluator,
        xt: String,
        yt: String,
        zt: String? = null
    ): String {
        val dx = eval.eval("Simplify[D[$xt, t]]").toString()
        val dy = eval.eval("Simplify[D[$yt, t]]").toString()
        val sqSumExpr = if (zt != null) {
            val dz = eval.eval("Simplify[D[$zt, t]]").toString()
            "($dx)^2 + ($dy)^2 + ($dz)^2"
        } else {
            "($dx)^2 + ($dy)^2"
        }
        val dsSq = eval.eval("Simplify[TrigReduce[Expand[$sqSumExpr]]]").toString()
        return eval.eval("Simplify[Sqrt[$dsSq]]").toString()
    }

    private fun evaluateAntiAndSymbolicAndNumeric(
        eval: ExprEvaluator,
        indefCmd: String,
        symCmd: String,
        integrand: String,
        boundsList: List<Pair<String, Pair<String, String>>>,
        lowerBoundLatex: String? = null,
        upperBoundLatex: String? = null
    ): Tuple6Result {
        val rawAnti: String? = try {
            val res = eval.eval(indefCmd).toString()
            if (res.contains("Integrate", ignoreCase = true) || res == "\$Failed") null else res
        } catch (_: Exception) {
            null
        }

        val antiDerivLatex = if (rawAnti != null) {
            val latexPart = SymjaUtils.toLaTeX(rawAnti)
            if (lowerBoundLatex != null && upperBoundLatex != null) {
                "\\left[ $latexPart \\right]_{$lowerBoundLatex}^{$upperBoundLatex}"
            } else {
                latexPart
            }
        } else {
            null
        }

        val rawSym = try {
            eval.eval(symCmd).toString()
        } catch (_: Exception) {
            "\$Failed"
        }

        val hasClosedForm = !rawSym.contains("Integrate", ignoreCase = true) &&
            rawSym != "\$Failed" &&
            !rawSym.contains("Indeterminate") &&
            !rawSym.contains("ComplexInfinity")

        val symRes = if (!hasClosedForm) "No closed form solution" else SymjaUtils.formatResult(rawSym)

        var rawNum: String? = null
        var numRes: String? = null

        if (hasClosedForm) {
            try {
                val calculatedNum = SymjaUtils.calculateNumerical(rawSym, useRadians = true, precision = 6)
                if (calculatedNum.isNotEmpty() && calculatedNum != symRes) {
                    rawNum = calculatedNum
                    numRes = calculatedNum
                }
            } catch (_: Exception) {
            }
        } else {
            try {
                var nCmd = integrand
                for ((v, bounds) in boundsList) {
                    nCmd = "NIntegrate[$nCmd, {$v, ${bounds.first}, ${bounds.second}}]"
                }
                val nResStr = eval.eval(nCmd).toString()
                val nDouble = nResStr.toDoubleOrNull()
                if (nDouble != null && !nDouble.isNaN() && !nDouble.isInfinite()) {
                    val formattedN = CalcFuncs.formatResult(nDouble, 6)
                    rawNum = formattedN
                    numRes = formattedN
                }
            } catch (_: Exception) {
            }
        }

        val finalNumericResult = if (numRes != null && numRes != symRes) numRes else null
        val finalRawNumericResult = if (numRes != null && numRes != symRes) rawNum else null

        return Tuple6Result(
            antiDeriv = antiDerivLatex,
            rawAnti = rawAnti,
            symRes = symRes,
            rawSym = if (!hasClosedForm) "" else rawSym,
            numRes = finalNumericResult,
            rawNum = finalRawNumericResult
        )
    }

    private data class Tuple6Result(
        val antiDeriv: String?,
        val rawAnti: String?,
        val symRes: String,
        val rawSym: String,
        val numRes: String?,
        val rawNum: String?
    )
}
