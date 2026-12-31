package com.xemophon.aljabr.modules.calculus.integrate.geometric

import com.xemophon.aljabr.data.SymjaUtils
import com.xemophon.aljabr.modules.basic.CalcFuncs
import com.xemophon.aljabr.ui.components.buttons.IntegralType
import org.matheclipse.core.eval.ExprEvaluator

data class GeoIntegResult(
    val modeTitle: String,
    val antiDerivativeResult: String? = null,
    val rawAntiDerivative: String? = null,
    val symbolicResult: String,
    val rawSymbolicResult: String = "",
    val numericResult: String? = null,
    val rawNumericResult: String? = null,
    val formulaLatex: String = "",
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

    /**
     * Calculates symbolic and numeric results for Geometric Integration modes.
     */
    fun calculateGeoInteg(
        mode: GeoIntegMode,
        fXY: String,
        pXY: String,
        qXY: String,
        fXYZ: String,
        paramX: String,
        paramY: String,
        upperT: String,
        lowerT: String,
        upperX: String,
        lowerX: String,
        upperY: String,
        lowerY: String,
        upperZ: String,
        lowerZ: String,
        orderStr: String
    ): GeoIntegResult {
        return try {
            SymjaUtils.evaluate { eval ->
                when (mode) {
                    GeoIntegMode.ARC_LINE -> calculateArcLine(eval, paramX, paramY, lowerT, upperT)
                    GeoIntegMode.SCALAR_LINE -> calculateScalarLine(eval, fXY, paramX, paramY, lowerT, upperT)
                    GeoIntegMode.VECTOR_LINE -> calculateVectorLine(eval, pXY, qXY, paramX, paramY, lowerT, upperT)
                    GeoIntegMode.SURFACE -> calculateSurface(eval, fXY, lowerX, upperX, lowerY, upperY)
                    GeoIntegMode.VOLUME -> calculateVolume(eval, fXYZ, lowerX, upperX, lowerY, upperY, lowerZ, upperZ, orderStr)
                }
            }
        } catch (e: Exception) {
            GeoIntegResult(
                modeTitle = mode.title,
                symbolicResult = "Error",
                error = e.message ?: "Calculation failed"
            )
        }
    }

    /**
     * Normalizes parametric curve (x(t), y(t)): if the user entered an explicit curve
     * using variable x instead of t (e.g., x(t) = x, y(t) = x^2), rewrites x -> t cleanly.
     */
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

    /**
     * Computes and simplifies the differential arc length ds/dt = Sqrt[x'(t)^2 + y'(t)^2]
     * using TrigReduce + Simplify BEFORE integration so circular/elliptic curves integrate cleanly.
     */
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

    private fun calculateArcLine(
        eval: ExprEvaluator,
        paramX: String,
        paramY: String,
        lowerT: String,
        upperT: String
    ): GeoIntegResult {
        val (xt, yt) = normalizeParametricCurve(eval, paramX, paramY)
        val a = SymjaUtils.prepareForSymja(lowerT)
        val b = SymjaUtils.prepareForSymja(upperT)

        val integrand = computeSimplifiedArcElement(eval, xt, yt)
        val indefCmd = "Simplify[Integrate[$integrand, t]]"
        val symCmd = "Simplify[Integrate[$integrand, {t, $a, $b}]]"

        val formulaLatex = "\\int_{${SymjaUtils.toLaTeX(lowerT)}}^{${SymjaUtils.toLaTeX(upperT)}} \\sqrt{\\left[x'(t)\\right]^2 + \\left[y'(t)\\right]^2} \\, dt"

        val (antiDeriv, rawAnti, symRes, rawSym, numRes, rawNum) = evaluateAntiAndSymbolicAndNumeric(
            eval = eval,
            indefCmd = indefCmd,
            symCmd = symCmd,
            integrand = integrand,
            boundsList = listOf("t" to Pair(a, b)),
            lowerBoundLatex = SymjaUtils.toLaTeX(lowerT),
            upperBoundLatex = SymjaUtils.toLaTeX(upperT)
        )

        return GeoIntegResult(
            modeTitle = "Arc Length Integral",
            antiDerivativeResult = antiDeriv,
            rawAntiDerivative = rawAnti,
            symbolicResult = symRes,
            rawSymbolicResult = rawSym,
            numericResult = numRes,
            rawNumericResult = rawNum,
            formulaLatex = formulaLatex
        )
    }

    /**
     * Line Integral of the 1st Kind (PDF §3.1):
     *   ∫_C f(x, y) ds = ∫_a^b f(x(t), y(t)) * Sqrt[x'(t)^2 + y'(t)^2] dt
     */
    private fun calculateScalarLine(
        eval: ExprEvaluator,
        fXY: String,
        paramX: String,
        paramY: String,
        lowerT: String,
        upperT: String
    ): GeoIntegResult {
        val f = SymjaUtils.prepareForSymja(fXY)
        val (xt, yt) = normalizeParametricCurve(eval, paramX, paramY)
        val a = SymjaUtils.prepareForSymja(lowerT)
        val b = SymjaUtils.prepareForSymja(upperT)

        val fSub = eval.eval("Simplify[ReplaceAll[$f, {x -> ($xt), y -> ($yt)}]]").toString()
        val ds = computeSimplifiedArcElement(eval, xt, yt)
        val integrand = eval.eval("Simplify[TrigReduce[Expand[($fSub) * ($ds)]]]").toString()
        val indefCmd = "Simplify[Integrate[$integrand, t]]"
        val symCmd = "Simplify[Integrate[$integrand, {t, $a, $b}]]"

        val formulaLatex = "\\int_{${SymjaUtils.toLaTeX(lowerT)}}^{${SymjaUtils.toLaTeX(upperT)}} f(x(t), y(t)) \\sqrt{\\left(x'(t)\\right)^2 + \\left(y'(t)\\right)^2} \\, dt"

        val (antiDeriv, rawAnti, symRes, rawSym, numRes, rawNum) = evaluateAntiAndSymbolicAndNumeric(
            eval = eval,
            indefCmd = indefCmd,
            symCmd = symCmd,
            integrand = integrand,
            boundsList = listOf("t" to Pair(a, b)),
            lowerBoundLatex = SymjaUtils.toLaTeX(lowerT),
            upperBoundLatex = SymjaUtils.toLaTeX(upperT)
        )

        return GeoIntegResult(
            modeTitle = "Scalar Line Integral",
            antiDerivativeResult = antiDeriv,
            rawAntiDerivative = rawAnti,
            symbolicResult = symRes,
            rawSymbolicResult = rawSym,
            numericResult = numRes,
            rawNumericResult = rawNum,
            formulaLatex = formulaLatex
        )
    }

    /**
     * Line Integral of the 2nd Kind (PDF §3.2):
     *   ∫_C P(x, y) dx + Q(x, y) dy = ∫_a^b [P(x(t), y(t))*x'(t) + Q(x(t), y(t))*y'(t)] dt
     */
    private fun calculateVectorLine(
        eval: ExprEvaluator,
        pXY: String,
        qXY: String,
        paramX: String,
        paramY: String,
        lowerT: String,
        upperT: String
    ): GeoIntegResult {
        val p = SymjaUtils.prepareForSymja(pXY)
        val q = SymjaUtils.prepareForSymja(qXY)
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

        val formulaLatex = "\\int_{${SymjaUtils.toLaTeX(lowerT)}}^{${SymjaUtils.toLaTeX(upperT)}} \\left[ P(x(t),y(t)) x'(t) + Q(x(t),y(t)) y'(t) \\right] dt"

        val (antiDeriv, rawAnti, symRes, rawSym, numRes, rawNum) = evaluateAntiAndSymbolicAndNumeric(
            eval = eval,
            indefCmd = indefCmd,
            symCmd = symCmd,
            integrand = integrand,
            boundsList = listOf("t" to Pair(a, b)),
            lowerBoundLatex = SymjaUtils.toLaTeX(lowerT),
            upperBoundLatex = SymjaUtils.toLaTeX(upperT)
        )

        return GeoIntegResult(
            modeTitle = "Vector Line Integral",
            antiDerivativeResult = antiDeriv,
            rawAntiDerivative = rawAnti,
            symbolicResult = symRes,
            rawSymbolicResult = rawSym,
            numericResult = numRes,
            rawNumericResult = rawNum,
            formulaLatex = formulaLatex
        )
    }

    /**
     * Surface Area of explicit surface z = f(x, y) over region R:
     *   S = ∬_R Sqrt[1 + (df/dx)^2 + (df/dy)^2] dA
     */
    private fun calculateSurface(
        eval: ExprEvaluator,
        fXY: String,
        lowerX: String,
        upperX: String,
        lowerY: String,
        upperY: String
    ): GeoIntegResult {
        val f = SymjaUtils.prepareForSymja(fXY)
        val ax = SymjaUtils.prepareForSymja(lowerX)
        val bx = SymjaUtils.prepareForSymja(upperX)
        val cy = SymjaUtils.prepareForSymja(lowerY)
        val dy = SymjaUtils.prepareForSymja(upperY)

        val fx = eval.eval("Simplify[D[$f, x]]").toString()
        val fy = eval.eval("Simplify[D[$f, y]]").toString()
        val integrand = eval.eval("Simplify[Sqrt[1 + ($fx)^2 + ($fy)^2]]").toString()
        val indefCmd = "Simplify[Integrate[Integrate[$integrand, y], x]]"
        val symCmd = "Simplify[Integrate[Integrate[$integrand, {y, $cy, $dy}], {x, $ax, $bx}]]"

        val formulaLatex = "S = \\iint_R \\sqrt{1 + \\left(\\frac{\\partial f}{\\partial x}\\right)^2 + \\left(\\frac{\\partial f}{\\partial y}\\right)^2} \\, dA"

        val (antiDeriv, rawAnti, symRes, rawSym, numRes, rawNum) = evaluateAntiAndSymbolicAndNumeric(
            eval = eval,
            indefCmd = indefCmd,
            symCmd = symCmd,
            integrand = integrand,
            boundsList = listOf("y" to Pair(cy, dy), "x" to Pair(ax, bx))
        )

        return GeoIntegResult(
            modeTitle = "Surface Integral",
            antiDerivativeResult = antiDeriv,
            rawAntiDerivative = rawAnti,
            symbolicResult = symRes,
            rawSymbolicResult = rawSym,
            numericResult = numRes,
            rawNumericResult = rawNum,
            formulaLatex = formulaLatex
        )
    }

    private fun calculateVolume(
        eval: ExprEvaluator,
        fXYZ: String,
        lowerX: String,
        upperX: String,
        lowerY: String,
        upperY: String,
        lowerZ: String,
        upperZ: String,
        orderStr: String
    ): GeoIntegResult {
        val f = SymjaUtils.prepareForSymja(fXYZ)
        val ax = SymjaUtils.prepareForSymja(lowerX)
        val bx = SymjaUtils.prepareForSymja(upperX)
        val cy = SymjaUtils.prepareForSymja(lowerY)
        val dy = SymjaUtils.prepareForSymja(upperY)
        val ez = SymjaUtils.prepareForSymja(lowerZ)
        val fz = SymjaUtils.prepareForSymja(upperZ)

        val boundsMap = mapOf(
            "dx" to ("x" to Pair(ax, bx)),
            "dy" to ("y" to Pair(cy, dy)),
            "dz" to ("z" to Pair(ez, fz))
        )

        val diffTokens = orderStr.split(" ").filter { it.startsWith("d") }
        val boundsList = diffTokens.mapNotNull { boundsMap[it] }

        var symCmd = f
        var indefCmd = f
        for ((v, bounds) in boundsList) {
            symCmd = "Integrate[$symCmd, {$v, ${bounds.first}, ${bounds.second}}]"
            indefCmd = "Integrate[$indefCmd, $v]"
        }
        symCmd = "Simplify[$symCmd]"
        indefCmd = "Simplify[$indefCmd]"

        val formulaLatex = "\\iiint_R f(x,y,z) \\, dV"

        val (antiDeriv, rawAnti, symRes, rawSym, numRes, rawNum) = evaluateAntiAndSymbolicAndNumeric(
            eval = eval,
            indefCmd = indefCmd,
            symCmd = symCmd,
            integrand = f,
            boundsList = boundsList
        )

        return GeoIntegResult(
            modeTitle = "Volume Integral",
            antiDerivativeResult = antiDeriv,
            rawAntiDerivative = rawAnti,
            symbolicResult = symRes,
            rawSymbolicResult = rawSym,
            numericResult = numRes,
            rawNumericResult = rawNum,
            formulaLatex = formulaLatex
        )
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
        // 1. Anti-derivative evaluation (indefinite integral before bounds substitution)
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

        // 2. Symbolic definite integral evaluation
        val rawSym = try {
            eval.eval(symCmd).toString()
        } catch (_: Exception) {
            "\$Failed"
        }

        val hasClosedForm = !rawSym.contains("Integrate", ignoreCase = true) &&
            rawSym != "\$Failed" &&
            !rawSym.contains("Indeterminate") &&
            !rawSym.contains("ComplexInfinity")

        val symRes = if (!hasClosedForm) {
            "No closed form solution"
        } else {
            SymjaUtils.formatResult(rawSym)
        }

        // 3. Numeric evaluation (forced decimal float)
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
            // Fallback to NIntegrate when no symbolic closed form exists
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

    /**
     * Evaluates line integrals of 1st kind (CURVET1, PDF §3.1) and 2nd kind (CURVET2, PDF §3.2):
     * - CURVET1:
     *   - 2 args "f(x,y), g(x)" -> explicit y = g(x): ∫ f(x, g(x)) Sqrt[1 + g'(x)^2] dx
     *   - 3 args "f(x,y), x(t), y(t)" -> parametric: ∫ f(x(t), y(t)) Sqrt[x'(t)^2 + y'(t)^2] dt
     *   - 4 args "f(x,y,z), x(t), y(t), z(t)" -> 3D space curve: ∫ f(x(t),y(t),z(t)) Sqrt[x'^2+y'^2+z'^2] dt
     * - CURVET2:
     *   - 3 args "P(x,y), Q(x,y), g(x)" -> explicit y = g(x): ∫ (P(x,g(x)) + Q(x,g(x))*g'(x)) dx
     *   - 4 args "P(x,y), Q(x,y), x(t), y(t)" -> parametric: ∫ (P*x'(t) + Q*y'(t)) dt
     */
    fun integrateCurve(
        expression: String,
        lower: String,
        upper: String,
        useRadians: Boolean = true,
        useRationalize: Boolean = false,
        useSimplify: Boolean = true,
        type: IntegralType = IntegralType.CURVET1
    ): String {
        return try {
            SymjaUtils.evaluate { eval ->
                val parts = SymjaUtils.splitTopLevelCommas(expression).map { it.trim() }.filter { it.isNotEmpty() }
                if (parts.isEmpty()) return@evaluate "Error"

                val lStr = SymjaUtils.prepareForSymja(lower, useRadians)
                val uStr = SymjaUtils.prepareForSymja(upper, useRadians)

                val (integrand, intVar) = when (type) {
                    IntegralType.CURVET1 -> when (parts.size) {
                        2 -> {
                            val f = SymjaUtils.prepareForSymja(parts[0], useRadians)
                            val g = SymjaUtils.prepareForSymja(parts[1], useRadians)
                            val dg = eval.eval("Simplify[D[$g, x]]").toString()
                            val fSub = eval.eval("Simplify[ReplaceAll[$f, y -> ($g)]]").toString()
                            val ds = eval.eval("Simplify[Sqrt[1 + ($dg)^2]]").toString()
                            eval.eval("Simplify[TrigReduce[Expand[($fSub) * ($ds)]]]").toString() to "x"
                        }
                        3 -> {
                            val f = SymjaUtils.prepareForSymja(parts[0], useRadians)
                            val (xt, yt) = normalizeParametricCurve(eval, parts[1], parts[2])
                            val fSub = eval.eval("Simplify[ReplaceAll[$f, {x -> ($xt), y -> ($yt)}]]").toString()
                            val ds = computeSimplifiedArcElement(eval, xt, yt)
                            eval.eval("Simplify[TrigReduce[Expand[($fSub) * ($ds)]]]").toString() to "t"
                        }
                        4 -> {
                            val f = SymjaUtils.prepareForSymja(parts[0], useRadians)
                            val xt = SymjaUtils.prepareForSymja(parts[1], useRadians)
                            val yt = SymjaUtils.prepareForSymja(parts[2], useRadians)
                            val zt = SymjaUtils.prepareForSymja(parts[3], useRadians)
                            val fSub = eval.eval("Simplify[ReplaceAll[$f, {x -> ($xt), y -> ($yt), z -> ($zt)}]]").toString()
                            val ds = computeSimplifiedArcElement(eval, xt, yt, zt)
                            eval.eval("Simplify[TrigReduce[Expand[($fSub) * ($ds)]]]").toString() to "t"
                        }
                        else -> SymjaUtils.prepareForSymja(expression, useRadians) to "t"
                    }
                    IntegralType.CURVET2 -> when (parts.size) {
                        3 -> {
                            val p = SymjaUtils.prepareForSymja(parts[0], useRadians)
                            val q = SymjaUtils.prepareForSymja(parts[1], useRadians)
                            val g = SymjaUtils.prepareForSymja(parts[2], useRadians)
                            val dg = eval.eval("Simplify[D[$g, x]]").toString()
                            val pSub = eval.eval("Simplify[ReplaceAll[$p, y -> ($g)]]").toString()
                            val qSub = eval.eval("Simplify[ReplaceAll[$q, y -> ($g)]]").toString()
                            eval.eval("Simplify[TrigReduce[Expand[($pSub) + ($qSub) * ($dg)]]]").toString() to "x"
                        }
                        4 -> {
                            val p = SymjaUtils.prepareForSymja(parts[0], useRadians)
                            val q = SymjaUtils.prepareForSymja(parts[1], useRadians)
                            val (xt, yt) = normalizeParametricCurve(eval, parts[2], parts[3])
                            val dx = eval.eval("Simplify[D[$xt, t]]").toString()
                            val dy = eval.eval("Simplify[D[$yt, t]]").toString()
                            val pSub = eval.eval("Simplify[ReplaceAll[$p, {x -> ($xt), y -> ($yt)}]]").toString()
                            val qSub = eval.eval("Simplify[ReplaceAll[$q, {x -> ($xt), y -> ($yt)}]]").toString()
                            eval.eval("Simplify[TrigReduce[Expand[($pSub) * ($dx) + ($qSub) * ($dy)]]]").toString() to "t"
                        }
                        else -> SymjaUtils.prepareForSymja(expression, useRadians) to "t"
                    }
                    else -> SymjaUtils.prepareForSymja(expression, useRadians) to "t"
                }

                val core = if (useRationalize) {
                    "Integrate[Rationalize[$integrand], {$intVar, Rationalize[$lStr], Rationalize[$uStr]}]"
                } else {
                    "Integrate[$integrand, {$intVar, $lStr, $uStr}]"
                }
                val cmd = if (useSimplify) "Simplify[$core]" else core
                val res = eval.eval(cmd).toString()

                if (res.contains("Integrate", ignoreCase = true) || res == "\$Failed") {
                    val numRes = eval.eval("NIntegrate[$integrand, {$intVar, $lStr, $uStr}]").toString()
                    val numVal = numRes.toDoubleOrNull()
                    if (numVal != null && !numVal.isNaN()) {
                        return@evaluate CalcFuncs.formatResult(numVal, 6)
                    }
                }
                SymjaUtils.formatResult(res)
            }
        } catch (_: Exception) {
            "Error"
        }
    }

    /**
     * Evaluates definite integral applications for an explicit curve y = f(x) over [a, b]:
     * - ARC:   ∫_a^b Sqrt[1 + f'(x)^2] dx  (PDF §3.1)
     * - XVOL:  π * ∫_a^b f(x)^2 dx
     * - YVOL:  2π * ∫_a^b x * f(x) dx
     * - XSURF: 2π * ∫_a^b f(x) * Sqrt[1 + f'(x)^2] dx
     * - YSURF: 2π * ∫_a^b x * Sqrt[1 + f'(x)^2] dx
     */
    fun integrateApplication(
        expression: String,
        lower: String,
        upper: String,
        useRadians: Boolean = true,
        useRationalize: Boolean = false,
        useSimplify: Boolean = true,
        type: IntegralType = IntegralType.ARC
    ): String {
        return try {
            SymjaUtils.evaluate { eval ->
                val f = SymjaUtils.prepareForSymja(expression, useRadians)
                val lStr = SymjaUtils.prepareForSymja(lower, useRadians)
                val uStr = SymjaUtils.prepareForSymja(upper, useRadians)

                val df = eval.eval("Simplify[D[$f, x]]").toString()
                val ds = eval.eval("Simplify[Sqrt[1 + ($df)^2]]").toString()

                val integrand = when (type) {
                    IntegralType.ARC -> ds
                    IntegralType.XVOL -> "Pi * ($f)^2"
                    IntegralType.YVOL -> "2 * Pi * x * ($f)"
                    IntegralType.XSURF -> "2 * Pi * ($f) * ($ds)"
                    IntegralType.YSURF -> "2 * Pi * x * ($ds)"
                    else -> f
                }

                val simplifiedIntegrand = eval.eval("Simplify[$integrand]").toString()
                val core = if (useRationalize) {
                    "Integrate[Rationalize[$simplifiedIntegrand], {x, Rationalize[$lStr], Rationalize[$uStr]}]"
                } else {
                    "Integrate[$simplifiedIntegrand, {x, $lStr, $uStr}]"
                }
                val cmd = if (useSimplify) "Simplify[$core]" else core
                val res = eval.eval(cmd).toString()

                if (res.contains("Integrate", ignoreCase = true) || res == "\$Failed") {
                    val numRes = eval.eval("NIntegrate[$simplifiedIntegrand, {x, $lStr, $uStr}]").toString()
                    val numVal = numRes.toDoubleOrNull()
                    if (numVal != null && !numVal.isNaN()) {
                        return@evaluate CalcFuncs.formatResult(numVal, 6)
                    }
                }
                SymjaUtils.formatResult(res)
            }
        } catch (_: Exception) {
            "Error"
        }
    }
}
