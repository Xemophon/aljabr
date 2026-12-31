package com.xemophon.aljabr.modules.algebra.complex

import com.xemophon.aljabr.data.SymjaUtils
import com.xemophon.aljabr.modules.basic.CalcFuncs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.matheclipse.core.eval.ExprEvaluator
import kotlin.math.abs

data class AnalyticRecoveryResult(
    val conjugatePart: String,
    val fullFunction: String,
    val rawConjugatePart: String = "",
    val rawFullFunction: String = "",
    val fOfZ: String? = null,
    val isHarmonic: Boolean = true,
    val constantValue: String? = null,
    val givenPartLabel: String = "u(x, y)",
    val foundPartLabel: String = "v(x, y)",
    val error: String? = null
)

data class ComplexPoleInfo(
    val pole: String,
    val order: Int,
    val distanceToCenter: Double? = null,
    val isInside: Boolean,
    val isOnContour: Boolean = false,
    val residue: String? = null
)

data class ComplexIntegralResult(
    val methodTitle: String,
    val formulaLatex: String,
    val analyticNote: String? = null,
    val antiDerivativeLatex: String? = null,
    val poles: List<ComplexPoleInfo> = emptyList(),
    val symbolicResult: String,
    val rawSymbolicResult: String = "",
    val numericResult: String? = null,
    val error: String? = null
)

object ComplexFuncs {

    /**
     * Finds the harmonic conjugate part of an analytic function f(z) = u(x, y) + i*v(x, y)
     * following the Cauchy-Riemann algorithm (du/dx = dv/dy, du/dy = -dv/dx).
     */
    suspend fun findConjugatePart(expression: String, part: Char): String? = withContext(Dispatchers.Default) {
        val isRealPart = when (part) {
            'x' -> true
            'y' -> false
            else -> return@withContext null
        }
        val res = reconstructAnalyticFunction(expression, isRealPart = isRealPart)
        if (res.error != null || !res.isHarmonic) null else res.conjugatePart
    }

    /**
     * PDF §2.1: Reconstructs an analytic function f(z) = u(x, y) + i*v(x, y) from either its
     * real part u(x, y) (isRealPart = true) or imaginary part v(x, y) (isRealPart = false),
     * optionally determining the real integration constant C from f(z0) = w0.
     */
    suspend fun reconstructAnalyticFunction(
        expression: String,
        isRealPart: Boolean = true,
        z0: String? = null,
        w0: String? = null
    ): AnalyticRecoveryResult = withContext(Dispatchers.Default) {
        val givenLabel = if (isRealPart) "u(x, y)" else "v(x, y)"
        val foundLabel = if (isRealPart) "v(x, y)" else "u(x, y)"
        SymjaUtils.evaluate { eval ->
            try {
                val expr = SymjaUtils.prepareForSymja(expression)
                if (expr.isBlank()) {
                    return@evaluate AnalyticRecoveryResult(
                        "", "", isHarmonic = false,
                        givenPartLabel = givenLabel, foundPartLabel = foundLabel,
                        error = "Empty expression"
                    )
                }

                // Step 1: Verify harmonicity (Laplacian == 0)
                val laplacian = eval.eval("Simplify[D[$expr, {x, 2}] + D[$expr, {y, 2}]]").toString()
                if (laplacian != "0") {
                    return@evaluate AnalyticRecoveryResult(
                        conjugatePart = "",
                        fullFunction = "",
                        isHarmonic = false,
                        givenPartLabel = givenLabel,
                        foundPartLabel = foundLabel,
                        error = "Function is not harmonic (Δ = ${SymjaUtils.formatResult(laplacian)} ≠ 0); no analytic function exists."
                    )
                }

                val rawConjugateBase = if (isRealPart) {
                    val duDx = eval.eval("Simplify[D[$expr, x]]").toString()
                    val minusDuDy = eval.eval("Simplify[-D[$expr, y]]").toString()

                    val v0 = eval.eval("Simplify[Integrate[$duDx, y]]").toString()
                    if (v0.contains("Integrate")) {
                        return@evaluate AnalyticRecoveryResult("", "", givenPartLabel = givenLabel, foundPartLabel = foundLabel, error = "Could not integrate ∂u/∂x with respect to y")
                    }
                    val dv0Dx = eval.eval("Simplify[D[$v0, x]]").toString()
                    val phiPrime = eval.eval("Simplify[($minusDuDy) - ($dv0Dx)]").toString()
                    if (eval.eval("FreeQ[$phiPrime, y]").toString() != "True") {
                        return@evaluate AnalyticRecoveryResult("", "", isHarmonic = false, givenPartLabel = givenLabel, foundPartLabel = foundLabel, error = "Cauchy-Riemann conditions are inconsistent")
                    }

                    val phi = eval.eval("Simplify[Integrate[$phiPrime, x]]").toString()
                    if (phi.contains("Integrate")) {
                        return@evaluate AnalyticRecoveryResult("", "", givenPartLabel = givenLabel, foundPartLabel = foundLabel, error = "Could not integrate φ'(x)")
                    }
                    eval.eval("Simplify[($v0) + ($phi)]").toString()
                } else {
                    val dvDy = eval.eval("Simplify[D[$expr, y]]").toString()
                    val minusDvDx = eval.eval("Simplify[-D[$expr, x]]").toString()

                    val u0 = eval.eval("Simplify[Integrate[$dvDy, x]]").toString()
                    if (u0.contains("Integrate")) {
                        return@evaluate AnalyticRecoveryResult("", "", givenPartLabel = givenLabel, foundPartLabel = foundLabel, error = "Could not integrate ∂v/∂y with respect to x")
                    }
                    val du0Dy = eval.eval("Simplify[D[$u0, y]]").toString()
                    val phiPrime = eval.eval("Simplify[($minusDvDx) - ($du0Dy)]").toString()
                    if (eval.eval("FreeQ[$phiPrime, x]").toString() != "True") {
                        return@evaluate AnalyticRecoveryResult("", "", isHarmonic = false, givenPartLabel = givenLabel, foundPartLabel = foundLabel, error = "Cauchy-Riemann conditions are inconsistent")
                    }

                    val phi = eval.eval("Simplify[Integrate[$phiPrime, y]]").toString()
                    if (phi.contains("Integrate")) {
                        return@evaluate AnalyticRecoveryResult("", "", givenPartLabel = givenLabel, foundPartLabel = foundLabel, error = "Could not integrate φ'(y)")
                    }
                    eval.eval("Simplify[($u0) + ($phi)]").toString()
                }

                // Step 6: Determine real constant C if initial condition f(z0) = w0 is supplied
                var constantVal: String? = null
                val rawConjugateFinal: String
                val rawFullFinal: String

                if (!z0.isNullOrBlank() && !w0.isNullOrBlank()) {
                    val cVal = solveConstantFromInitialCondition(eval, rawConjugateBase, isRealPart, z0, w0)
                    constantVal = cVal
                    val cSym = cVal ?: "C"
                    rawConjugateFinal = eval.eval("Simplify[($rawConjugateBase) + ($cSym)]").toString()
                    rawFullFinal = if (isRealPart) {
                        eval.eval("Simplify[($expr) + I * ($rawConjugateFinal)]").toString()
                    } else {
                        eval.eval("Simplify[($rawConjugateFinal) + I * ($expr)]").toString()
                    }
                } else {
                    rawConjugateFinal = rawConjugateBase
                    rawFullFinal = if (isRealPart) {
                        eval.eval("Simplify[($expr) + I * (($rawConjugateBase) + C)]").toString()
                    } else {
                        eval.eval("Simplify[(($rawConjugateBase) + C) + I * ($expr)]").toString()
                    }
                }

                // Express f(z) purely in terms of z via identity theorem: f(z) = f(x -> z, y -> 0)
                val fOfZFormatted = try {
                    val candidate = eval.eval("Simplify[ReplaceAll[$rawFullFinal, {x -> z, y -> 0}]]").toString()
                    if (!candidate.contains("\$Failed") &&
                        !candidate.contains("Indeterminate") &&
                        !candidate.contains("ComplexInfinity") &&
                        eval.eval("FreeQ[$candidate, x]").toString() == "True" &&
                        eval.eval("FreeQ[$candidate, y]").toString() == "True"
                    ) {
                        SymjaUtils.formatResult(candidate)
                    } else null
                } catch (_: Exception) {
                    null
                }

                AnalyticRecoveryResult(
                    conjugatePart = SymjaUtils.formatResult(rawConjugateFinal),
                    fullFunction = SymjaUtils.formatResult(rawFullFinal),
                    rawConjugatePart = rawConjugateFinal,
                    rawFullFunction = rawFullFinal,
                    fOfZ = fOfZFormatted,
                    isHarmonic = true,
                    constantValue = constantVal?.let { SymjaUtils.formatResult(it) },
                    givenPartLabel = givenLabel,
                    foundPartLabel = foundLabel
                )
            } catch (e: Exception) {
                AnalyticRecoveryResult(
                    "", "", isHarmonic = false,
                    givenPartLabel = givenLabel, foundPartLabel = foundLabel,
                    error = e.message ?: "Analytic recovery failed"
                )
            }
        }
    }

    /**
     * PDF §2.2 Method 1: Complex integral along parametric curve z(t) = x(t) + i*y(t), t ∈ [α, β]:
     *   ∫_L f(z) dz = ∫_α^β f(z(t)) * z'(t) dt
     * Supports f expressed in z (and zBar) OR directly in x, y!
     */
    fun integrateComplexParametric(
        fExpr: String,
        xOfT: String,
        yOfT: String,
        lowerT: String,
        upperT: String
    ): ComplexIntegralResult {
        if (fExpr.isBlank() || xOfT.isBlank() || yOfT.isBlank() || lowerT.isBlank() || upperT.isBlank()) {
            return ComplexIntegralResult(
                methodTitle = "Complex Integral (Parametric)",
                formulaLatex = "",
                symbolicResult = "Error",
                error = "Fill in f(z), x(t), y(t), and t bounds [α, β]."
            )
        }
        return try {
            SymjaUtils.evaluate { eval ->
                val fClean = SymjaUtils.prepareForSymja(fExpr)
                var xt = SymjaUtils.prepareForSymja(xOfT)
                var yt = SymjaUtils.prepareForSymja(yOfT)
                val a = SymjaUtils.prepareForSymja(lowerT)
                val b = SymjaUtils.prepareForSymja(upperT)

                // Normalize explicit x -> t if user wrote curve in x
                val hasT = eval.eval("FreeQ[$xt, t]").toString() == "False" ||
                    eval.eval("FreeQ[$yt, t]").toString() == "False"
                val hasX = eval.eval("FreeQ[$xt, x]").toString() == "False" ||
                    eval.eval("FreeQ[$yt, x]").toString() == "False"
                if (!hasT && hasX) {
                    xt = eval.eval("ReplaceAll[$xt, x -> t]").toString()
                    yt = eval.eval("ReplaceAll[$yt, x -> t]").toString()
                }

                val zt = "(($xt) + I * ($yt))"
                val zBarT = "(($xt) - I * ($yt))"
                val dzDt = eval.eval("Simplify[D[$zt, t]]").toString()

                val fSub = eval.eval(
                    "Simplify[ReplaceAll[$fClean, {z -> $zt, zBar -> $zBarT, x -> ($xt), y -> ($yt)}]]"
                ).toString()

                val integrand = eval.eval("Simplify[TrigReduce[Expand[($fSub) * ($dzDt)]]]").toString()

                val antiRaw = eval.eval("Simplify[Integrate[$integrand, t]]").toString()
                val antiLatex = if (!antiRaw.contains("Integrate", ignoreCase = true) && antiRaw != "\$Failed") {
                    "\\left[ ${SymjaUtils.toLaTeX(antiRaw)} \\right]_{${SymjaUtils.toLaTeX(lowerT)}}^{${SymjaUtils.toLaTeX(upperT)}}"
                } else null

                val symRaw = eval.eval("Simplify[Integrate[$integrand, {t, $a, $b}]]").toString()
                val hasClosed = !symRaw.contains("Integrate", ignoreCase = true) &&
                    symRaw != "\$Failed" && !symRaw.contains("Indeterminate")

                val symFormatted = if (hasClosed) SymjaUtils.formatResult(symRaw) else "No closed form solution"
                val numFormatted = computeComplexNumeric(eval, if (hasClosed) symRaw else null, integrand, a, b)

                val formulaLatex = "\\int_{${SymjaUtils.toLaTeX(lowerT)}}^{${SymjaUtils.toLaTeX(upperT)}} f\\!\\left(z(t)\\right) z'(t)\\,dt"

                ComplexIntegralResult(
                    methodTitle = "Complex Integral (Parametric)",
                    formulaLatex = formulaLatex,
                    antiDerivativeLatex = antiLatex,
                    symbolicResult = symFormatted,
                    rawSymbolicResult = if (hasClosed) symRaw else "",
                    numericResult = numFormatted
                )
            }
        } catch (e: Exception) {
            ComplexIntegralResult(
                methodTitle = "Complex Integral (Parametric)",
                formulaLatex = "",
                symbolicResult = "Error",
                error = e.message ?: "Complex parametric integration failed"
            )
        }
    }

    /**
     * PDF §2.2 Method 2: Newton-Leibniz Formula for analytic f(z):
     *   ∫_{z0}^{z1} f(z) dz = Φ(z1) - Φ(z0)
     * Verifies Cauchy-Riemann analyticity before applying path independence.
     */
    fun integrateComplexNewtonLeibniz(
        fExpr: String,
        z0Expr: String,
        z1Expr: String
    ): ComplexIntegralResult {
        if (fExpr.isBlank() || z0Expr.isBlank() || z1Expr.isBlank()) {
            return ComplexIntegralResult(
                methodTitle = "Complex Integral (Newton–Leibniz)",
                formulaLatex = "",
                symbolicResult = "Error",
                error = "Fill in f(z), lower endpoint z₀, and upper endpoint z₁."
            )
        }
        return try {
            SymjaUtils.evaluate { eval ->
                val fClean = SymjaUtils.prepareForSymja(fExpr)
                val z0Clean = SymjaUtils.prepareForSymja(z0Expr)
                val z1Clean = SymjaUtils.prepareForSymja(z1Expr)

                // Check Cauchy-Riemann analyticity
                val fXY = eval.eval("Simplify[ReplaceAll[$fClean, {z -> (x + I * y), zBar -> (x - I * y)}]]").toString()
                val dfdzBar = eval.eval("Simplify[ComplexExpand[1/2 * (D[$fXY, x] + I * D[$fXY, y])]]").toString()
                if (dfdzBar != "0") {
                    return@evaluate ComplexIntegralResult(
                        methodTitle = "Complex Integral (Newton–Leibniz)",
                        formulaLatex = "",
                        analyticNote = "Cauchy–Riemann NOT satisfied (∂f/∂z̄ ≠ 0).",
                        symbolicResult = "Error",
                        error = "Function is not analytic (∂f/∂z̄ = ${SymjaUtils.formatResult(dfdzBar)} ≠ 0). Integral depends on the path — use Parametric method instead."
                    )
                }

                // Express purely in z if entered via x, y
                val hasZ = eval.eval("FreeQ[$fClean, z]").toString() == "False"
                val fZ = if (hasZ) fClean else {
                    eval.eval("Simplify[ReplaceAll[$fXY, {x -> z, y -> 0}]]").toString()
                }

                val phi = eval.eval("Simplify[Integrate[$fZ, z]]").toString()
                if (phi.contains("Integrate", ignoreCase = true) || phi == "\$Failed") {
                    return@evaluate ComplexIntegralResult(
                        methodTitle = "Complex Integral (Newton–Leibniz)",
                        formulaLatex = "",
                        analyticNote = "Cauchy–Riemann satisfied (analytic).",
                        symbolicResult = "Error",
                        error = "Could not find elementary antiderivative Φ(z)."
                    )
                }

                val phi1 = eval.eval("Simplify[ReplaceAll[$phi, z -> ($z1Clean)]]").toString()
                val phi0 = eval.eval("Simplify[ReplaceAll[$phi, z -> ($z0Clean)]]").toString()
                val diffRaw = eval.eval("Simplify[ComplexExpand[($phi1) - ($phi0)]]").toString()
                val symFormatted = SymjaUtils.formatResult(diffRaw)
                val numFormatted = computeComplexNumeric(eval, diffRaw, null, null, null)

                val formulaLatex = "\\int_{${SymjaUtils.toLaTeX(z0Clean)}}^{${SymjaUtils.toLaTeX(z1Clean)}} ${SymjaUtils.toLaTeX(fZ)}\\,dz = \\Phi(z_1) - \\Phi(z_0)"
                val antiLatex = "\\Phi(z) = ${SymjaUtils.toLaTeX(phi)}"

                ComplexIntegralResult(
                    methodTitle = "Complex Integral (Newton–Leibniz)",
                    formulaLatex = formulaLatex,
                    analyticNote = "Cauchy–Riemann satisfied (analytic; path-independent)",
                    antiDerivativeLatex = antiLatex,
                    symbolicResult = symFormatted,
                    rawSymbolicResult = diffRaw,
                    numericResult = numFormatted
                )
            }
        } catch (e: Exception) {
            ComplexIntegralResult(
                methodTitle = "Complex Integral (Newton–Leibniz)",
                formulaLatex = "",
                symbolicResult = "Error",
                error = e.message ?: "Newton–Leibniz evaluation failed"
            )
        }
    }

    /**
     * PDF §2.2 Method 3: Cauchy's Integral Formula on closed circle |z - z0| = R:
     * 1. Find all poles a_k of f(z) and their exact multiplicities m_k = n_k + 1.
     * 2. Check which poles lie strictly inside |z - z0| < R vs outside |z - z0| > R.
     * 3. For each interior pole a_k of multiplicity n + 1, compute
     *      Res(f, a_k) = (1/n!) * lim_{z->a_k} d^n/dz^n [(z - a_k)^(n+1) * f(z)]
     *    and sum: ∮_C f(z) dz = 2πi * Σ_{inside} Res(f, a_k).
     */
    fun integrateComplexCauchyCircle(
        fExpr: String,
        centerZ0: String,
        radiusR: String
    ): ComplexIntegralResult {
        if (fExpr.isBlank() || centerZ0.isBlank() || radiusR.isBlank()) {
            return ComplexIntegralResult(
                methodTitle = "Cauchy Integral Formula",
                formulaLatex = "",
                symbolicResult = "Error",
                error = "Fill in f(z), center z₀, and radius R."
            )
        }
        return try {
            SymjaUtils.evaluate { eval ->
                val fClean = SymjaUtils.prepareForSymja(fExpr)
                val z0Clean = SymjaUtils.prepareForSymja(centerZ0)
                val rClean = SymjaUtils.prepareForSymja(radiusR)

                val rVal = eval.eval("N[$rClean]").toString().toDoubleOrNull()
                if (rVal == null || rVal <= 0.0 || rVal.isNaN() || rVal.isInfinite()) {
                    return@evaluate ComplexIntegralResult(
                        methodTitle = "Cauchy Integral Formula",
                        formulaLatex = "",
                        symbolicResult = "Error",
                        error = "Radius R must be a positive real number."
                    )
                }

                val togetherF = eval.eval("Together[$fClean]").toString()
                val den = eval.eval("Denominator[$togetherF]").toString()
                val formulaLatex = "\\oint_{|z - (${SymjaUtils.toLaTeX(z0Clean)})| = ${SymjaUtils.toLaTeX(rClean)}} ${SymjaUtils.toLaTeX(fClean)}\\,dz = 2\\pi i \\sum_{a_k \\in \\operatorname{int}(C)} \\operatorname{Res}(f, a_k)"

                val polesInfo = mutableListOf<ComplexPoleInfo>()
                val interiorRawResidues = mutableListOf<String>()

                if (den != "1" && eval.eval("FreeQ[$den, z]").toString() == "False") {
                    var solveRes = eval.eval("Solve[($den) == 0, z]").toString()
                    if (solveRes == "{}" || solveRes.startsWith("Solve")) {
                        solveRes = eval.eval("NSolve[($den) == 0, z]").toString()
                    }
                    val rawPoles = SymjaUtils.parseSolveResult(solveRes).mapNotNull { entry ->
                        val parts = entry.split("->")
                        if (parts.size == 2 && parts[0].trim() == "z") parts[1].trim() else null
                    }

                    // Deduplicate poles numerically/symbolically
                    val distinctPoles = mutableListOf<String>()
                    for (p in rawPoles) {
                        val exists = distinctPoles.any { ex ->
                            val d = eval.eval("N[Abs[($ex) - ($p)]]").toString().toDoubleOrNull()
                            d != null && d < 1e-6
                        }
                        if (!exists) distinctPoles.add(p)
                    }

                    for (pole in distinctPoles) {
                        var mult = 0
                        for (m in 1..6) {
                            val gExpr = eval.eval("Cancel[(z - ($pole))^$m * ($togetherF)]").toString()
                            val lim = eval.eval("Simplify[Limit[$gExpr, z -> ($pole)]]").toString()
                            val isInf = lim.contains("Infinity") || lim.contains("Indeterminate") || lim.contains("Limit[")
                            if (!isInf) {
                                mult = if (m == 1 && lim == "0") 0 else m
                                break
                            }
                        }
                        if (mult <= 0) continue

                        val dist = eval.eval("N[Abs[($pole) - ($z0Clean)]]").toString().toDoubleOrNull()
                        val isOnContour = dist != null && abs(dist - rVal) <= 1e-6
                        val isInside = dist != null && dist < rVal - 1e-6

                        if (isOnContour) {
                            polesInfo.add(
                                ComplexPoleInfo(
                                    pole = SymjaUtils.formatResult(pole),
                                    order = mult,
                                    distanceToCenter = dist,
                                    isInside = false,
                                    isOnContour = true
                                )
                            )
                            return@evaluate ComplexIntegralResult(
                                methodTitle = "Cauchy Integral Formula",
                                formulaLatex = formulaLatex,
                                poles = polesInfo,
                                symbolicResult = "Error",
                                error = "Pole z = ${SymjaUtils.formatResult(pole)} lies directly ON the contour |z - z₀| = R."
                            )
                        }

                        var residueFormatted: String? = null
                        if (isInside) {
                            val nOrder = mult - 1
                            val gExpr = eval.eval("Cancel[(z - ($pole))^$mult * ($togetherF)]").toString()
                            val derivExpr = if (nOrder == 0) gExpr else "D[$gExpr, {z, $nOrder}]"
                            val resVal = eval.eval("Simplify[Limit[$derivExpr, z -> ($pole)] / Factorial[$nOrder]]").toString()
                            if (!resVal.contains("Limit[") && !resVal.contains("Indeterminate") && !resVal.contains("Infinity")) {
                                interiorRawResidues.add(resVal)
                                residueFormatted = SymjaUtils.formatResult(resVal)
                            }
                        }

                        polesInfo.add(
                            ComplexPoleInfo(
                                pole = SymjaUtils.formatResult(pole),
                                order = mult,
                                distanceToCenter = dist,
                                isInside = isInside,
                                isOnContour = false,
                                residue = residueFormatted
                            )
                        )
                    }
                }

                val integralRaw = if (interiorRawResidues.isEmpty()) {
                    "0"
                } else {
                    val sumRes = interiorRawResidues.joinToString(" + ") { "($it)" }
                    eval.eval("Simplify[2 * Pi * I * ($sumRes)]").toString()
                }

                val note = when {
                    polesInfo.isEmpty() -> "No singular points found; by Cauchy's theorem the integral is 0."
                    interiorRawResidues.isEmpty() -> "All poles lie outside |z - z₀| = R; by Cauchy's theorem the integral is 0."
                    else -> "${polesInfo.count { it.isInside }} interior pole(s), ${polesInfo.count { !it.isInside }} exterior pole(s) excluded."
                }

                val numFormatted = computeComplexNumeric(eval, integralRaw, null, null, null)

                ComplexIntegralResult(
                    methodTitle = "Cauchy Integral Formula",
                    formulaLatex = formulaLatex,
                    analyticNote = note,
                    poles = polesInfo,
                    symbolicResult = SymjaUtils.formatResult(integralRaw),
                    rawSymbolicResult = integralRaw,
                    numericResult = numFormatted
                )
            }
        } catch (e: Exception) {
            ComplexIntegralResult(
                methodTitle = "Cauchy Integral Formula",
                formulaLatex = "",
                symbolicResult = "Error",
                error = e.message ?: "Cauchy integral calculation failed"
            )
        }
    }

    private fun computeComplexNumeric(
        eval: ExprEvaluator,
        symRaw: String?,
        integrand: String?,
        lower: String?,
        upper: String?
    ): String? {
        return try {
            val re: Double?
            val im: Double?
            if (symRaw != null) {
                re = eval.eval("N[Re[$symRaw]]").toString().toDoubleOrNull()
                im = eval.eval("N[Im[$symRaw]]").toString().toDoubleOrNull()
            } else if (integrand != null && lower != null && upper != null) {
                val reInt = eval.eval("ComplexExpand[Re[$integrand]]").toString()
                val imInt = eval.eval("ComplexExpand[Im[$integrand]]").toString()
                re = eval.eval("NIntegrate[$reInt, {t, $lower, $upper}]").toString().toDoubleOrNull()
                im = eval.eval("NIntegrate[$imInt, {t, $lower, $upper}]").toString().toDoubleOrNull()
            } else {
                return null
            }

            if (re == null || im == null || re.isNaN() || im.isNaN()) return null
            val reClean = if (abs(re) < 1e-9) 0.0 else re
            val imClean = if (abs(im) < 1e-9) 0.0 else im
            when {
                imClean == 0.0 -> CalcFuncs.formatResult(reClean, 6)
                reClean == 0.0 -> "${CalcFuncs.formatResult(imClean, 6)}i"
                imClean > 0.0 -> "${CalcFuncs.formatResult(reClean, 6)} + ${CalcFuncs.formatResult(imClean, 6)}i"
                else -> "${CalcFuncs.formatResult(reClean, 6)} - ${CalcFuncs.formatResult(abs(imClean), 6)}i"
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun solveConstantFromInitialCondition(
        eval: ExprEvaluator,
        conjugateBase: String,
        isRealPart: Boolean,
        z0Str: String,
        w0Str: String
    ): String? {
        return try {
            val z0Clean = SymjaUtils.prepareForSymja(z0Str)
            val w0Clean = SymjaUtils.prepareForSymja(w0Str)

            val x0 = eval.eval("Simplify[ComplexExpand[Re[$z0Clean]]]").toString()
            val y0 = eval.eval("Simplify[ComplexExpand[Im[$z0Clean]]]").toString()
            val targetConjugateAtZ0 = if (isRealPart) {
                eval.eval("Simplify[ComplexExpand[Im[$w0Clean]]]").toString()
            } else {
                eval.eval("Simplify[ComplexExpand[Re[$w0Clean]]]").toString()
            }

            val baseAtZ0 = eval.eval("Simplify[ReplaceAll[$conjugateBase, {x -> ($x0), y -> ($y0)}]]").toString()
            val cVal = eval.eval("Simplify[($targetConjugateAtZ0) - ($baseAtZ0)]").toString()
            if (cVal.contains("\$Failed") || cVal.contains("Indeterminate")) null else cVal
        } catch (_: Exception) {
            null
        }
    }
}
