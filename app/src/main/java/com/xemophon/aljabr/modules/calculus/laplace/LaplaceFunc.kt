package com.xemophon.aljabr.modules.calculus.laplace

import com.xemophon.aljabr.data.SymjaUtils
import org.matheclipse.core.eval.ExprEvaluator
import org.matheclipse.core.interfaces.IExpr
import kotlin.math.abs

object LaplaceFunc {

    private val STANDALONE_S_REGEX = Regex("""\bs\b""", RegexOption.IGNORE_CASE)
    private val STANDALONE_P_REGEX = Regex("""\bp\b""", RegexOption.IGNORE_CASE)
    private val STANDALONE_T_REGEX = Regex("""\bt\b""", RegexOption.IGNORE_CASE)
    private val STANDALONE_X_REGEX = Regex("""\bx\b""", RegexOption.IGNORE_CASE)

    fun calculateLaplace(
        expression: String,
        isInverse: Boolean = false,
        useRationalize: Boolean = false
    ): String {
        return try {
            var rawExpr = expression.trim()
            if (rawExpr.isBlank()) return ""

            if (isInverse) {
                // Target image variable in F(s) / F(p) is normalized to 's'.
                val hasS = STANDALONE_S_REGEX.containsMatchIn(rawExpr)
                val hasP = STANDALONE_P_REGEX.containsMatchIn(rawExpr)
                if (!hasS) {
                    rawExpr = if (hasP) {
                        rawExpr.replace(STANDALONE_P_REGEX, "s")
                    } else {
                        rawExpr
                            .replace(STANDALONE_T_REGEX, "s")
                            .replace(STANDALONE_X_REGEX, "s")
                    }
                }
            } else {
                // Target time variable in f(t) is normalized to 't'.
                val hasT = STANDALONE_T_REGEX.containsMatchIn(rawExpr)
                if (!hasT) {
                    rawExpr = rawExpr
                        .replace(STANDALONE_S_REGEX, "t")
                        .replace(STANDALONE_P_REGEX, "t")
                        .replace(STANDALONE_X_REGEX, "t")
                }
            }

            val cleanedExpr = SymjaUtils.prepareForSymja(rawExpr)

            val result = SymjaUtils.evaluate { eval ->
                if (isInverse) {
                    inverseLaplaceRaw(eval, cleanedExpr, "s", "t")
                } else {
                    directLaplaceRaw(eval, cleanedExpr, "t", "s")
                }
            }

            if (result == null || isInvalidLaplaceResult(result)) {
                "Error"
            } else {
                SymjaUtils.formatResult(result)
            }
        } catch (_: Exception) {
            "Error"
        }
    }

    /**
     * Solves a Volterra integral equation of the second kind with a convolution kernel:
     *   a * y(t) + b * Integral[k(t - tau) * y(tau), {tau, 0, t}] = f(t)
     * using Borel's convolution theorem:
     *   L[k * y] = K(s) * F(s) => F(s) = R(s) / (a + b * K(s)) => y(t) = L^-1[F(s)].
     */
    fun solveVolterraConvolution(
        a: String,
        b: String,
        kernel: String,
        rhs: String
    ): String {
        return try {
            val aClean = SymjaUtils.prepareForSymja(a.ifBlank { "1" })
            val bClean = SymjaUtils.prepareForSymja(b.ifBlank { "1" })
            val kClean = SymjaUtils.prepareForSymja(
                kernel.trim().replace(STANDALONE_X_REGEX, "t")
            )
            val rhsClean = SymjaUtils.prepareForSymja(
                rhs.trim().replace(STANDALONE_X_REGEX, "t")
            )

            val result = SymjaUtils.evaluate { eval ->
                val kImage = directLaplaceRaw(eval, kClean, "t", "s") ?: return@evaluate null
                val rImage = directLaplaceRaw(eval, rhsClean, "t", "s") ?: return@evaluate null
                val fImage = eval.eval("Together[($rImage) / (($aClean) + ($bClean) * ($kImage))]").toString()
                if (isInvalidLaplaceResult(fImage)) return@evaluate null
                inverseLaplaceRaw(eval, fImage, "s", "t")
            }

            if (result == null || isInvalidLaplaceResult(result)) "Error" else SymjaUtils.formatResult(result)
        } catch (_: Exception) {
            "Error"
        }
    }

    internal fun directLaplaceRaw(
        eval: ExprEvaluator,
        expr: String,
        tVar: String = "t",
        sVar: String = "s"
    ): String? {
        val ratExpr = safeEval(eval, "Rationalize[$expr]") ?: expr

        // 1. Expand into additive terms so linearity always applies cleanly.
        val expanded = safeEval(eval, "Expand[$ratExpr]") ?: ratExpr
        val terms = splitAdditiveTerms(eval, expanded)

        val transformedTerms = mutableListOf<String>()
        for (term in terms) {
            val transformed = directLaplaceTerm(eval, term, tVar, sVar) ?: return null
            transformedTerms.add("($transformed)")
        }

        val combined = transformedTerms.joinToString(" + ")
        val simplified = safeEval(eval, "Simplify[$combined]") ?: combined
        return if (isInvalidLaplaceResult(simplified)) null else simplified
    }

    private fun directLaplaceTerm(
        eval: ExprEvaluator,
        term: String,
        tVar: String,
        sVar: String
    ): String? {
        // Constant wrt t: L[c] = c / s
        if (isFreeOf(eval, term, tVar)) {
            return safeEval(eval, "Simplify[($term)/$sVar]")
        }

        // First try Symja's built-in LaplaceTransform
        val symjaRes = safeEval(eval, "Simplify[LaplaceTransform[$term, $tVar, $sVar]]")
        if (symjaRes != null && !isInvalidLaplaceResult(symjaRes)) {
            return symjaRes
        }

        // Try table-based direct Laplace for products like c * t^n * E^(a*t) * Sin/Cos(b*t)
        return directLaplaceByTable(eval, term, tVar, sVar)
    }

    private fun directLaplaceByTable(
        eval: ExprEvaluator,
        term: String,
        tVar: String,
        sVar: String
    ): String? {
        // Factor out exponential shift E^(a*t) if present: L[E^(a*t) * g(t)] = G(s - a)
        val exprAst = eval.eval(term)
        val factors = if (exprAst.isTimes) {
            (1 until exprAst.size()).map { exprAst.getAt(it) }
        } else {
            listOf(exprAst)
        }

        var coeff = "1"
        var expShift = "0"
        var tPower = 0
        var trigKind: String? = null // "Sin", "Cos", "Sinh", "Cosh"
        var trigFreq = "0"

        for (f in factors) {
            val fStr = f.toString()
            if (isFreeOf(eval, fStr, tVar)) {
                coeff = "($coeff)*($fStr)"
                continue
            }
            if (fStr == tVar) {
                tPower += 1
                continue
            }
            // Power: t^n or E^(a*t)
            if (f.isPower) {
                val base = f.first().toString()
                val exponent = f.second().toString()
                if (base == tVar) {
                    val n = exponent.toIntOrNull()
                    if (n != null && n >= 0) {
                        tPower += n
                        continue
                    } else return null
                }
                if (base == "E") {
                    val lin = extractLinearIn(eval, exponent, tVar) ?: return null
                    expShift = "($expShift) + (${lin.first})"
                    if (lin.second != "0") {
                        coeff = "($coeff)*E^(${lin.second})"
                    }
                    continue
                }
                return null
            }
            // Sin/Cos/Sinh/Cosh(b*t)
            val head = f.head().toString()
            if (head in listOf("Sin", "Cos", "Sinh", "Cosh") && f.argSize() == 1 && trigKind == null) {
                val arg = f.first().toString()
                val lin = extractLinearIn(eval, arg, tVar) ?: return null
                if (lin.second == "0") {
                    trigKind = head
                    trigFreq = lin.first
                    continue
                }
                return null
            }
            return null
        }

        // Base transform without E^(a*t) and without t^n
        val baseS = when (trigKind) {
            null -> "1 / $sVar"
            "Sin" -> "($trigFreq) / ($sVar^2 + ($trigFreq)^2)"
            "Cos" -> "$sVar / ($sVar^2 + ($trigFreq)^2)"
            "Sinh" -> "($trigFreq) / ($sVar^2 - ($trigFreq)^2)"
            "Cosh" -> "$sVar / ($sVar^2 - ($trigFreq)^2)"
            else -> return null
        }

        // Apply frequency differentiation for t^n: L[t^n * g(t)] = (-1)^n * d^n/ds^n G(s)
        val afterPower = if (tPower == 0) {
            baseS
        } else if (trigKind == null) {
            // L[t^n] = n! / s^(n+1)
            "Factorial[$tPower] / $sVar^(${tPower + 1})"
        } else {
            "((-1)^$tPower) * D[$baseS, {$sVar, $tPower}]"
        }

        // Apply frequency shift s -> s - a for E^(a*t)
        val shifted = if (safeEval(eval, "Simplify[$expShift == 0]") == "True") {
            afterPower
        } else {
            "ReplaceAll[$afterPower, $sVar -> ($sVar - ($expShift))]"
        }

        val finalRes = safeEval(eval, "Simplify[($coeff) * ($shifted)]")
        return if (finalRes != null && !isInvalidLaplaceResult(finalRes)) finalRes else null
    }

    /**
     * Exact symbolic Inverse Laplace Transform following the guide's algorithm:
     * 1. Partial fraction decomposition (Apart)
     * 2. Direct table inversion for linear poles c/(s-a)^n and irreducible quadratics (Ms+N)/(s^2+Bs+C) via completing the square
     * 3. Heaviside / Cauchy residue inversion for higher-degree denominators that don't factor over Q
     * 4. Symja InverseLaplaceTransform fallback for non-rational images (e.g., delay exponentials)
     */
    internal fun inverseLaplaceRaw(
        eval: ExprEvaluator,
        expr: String,
        sVar: String = "s",
        tVar: String = "t"
    ): String? {
        val ratExpr = safeEval(eval, "Rationalize[$expr]") ?: expr
        val combined = safeEval(eval, "Together[$ratExpr]") ?: ratExpr

        // Step 1: Decompose into partial fractions over Q
        val apartExpr = safeEval(eval, "Apart[$combined, $sVar]") ?: combined
        val terms = splitAdditiveTerms(eval, apartExpr)

        val invertedTerms = mutableListOf<String>()
        var allSucceeded = true

        for (term in terms) {
            val inv = invertSingleTerm(eval, term, sVar, tVar)
            if (inv == null || isInvalidLaplaceResult(inv)) {
                allSucceeded = false
                break
            }
            invertedTerms.add("($inv)")
        }

        if (allSucceeded && invertedTerms.isNotEmpty()) {
            val sumExpr = invertedTerms.joinToString(" + ")
            val simplified = safeEval(eval, "Simplify[$sumExpr]") ?: sumExpr
            if (!isInvalidLaplaceResult(simplified)) {
                return simplified
            }
        }

        // Step 2: If term-by-term failed on a proper rational function, apply full residue inversion
        val residueRes = invertRationalByResidues(eval, combined, sVar, tVar)
        if (residueRes != null && !isInvalidLaplaceResult(residueRes)) {
            return residueRes
        }

        // Step 3: Final fallback to Symja's InverseLaplaceTransform
        val symjaRes = safeEval(eval, "Simplify[InverseLaplaceTransform[$ratExpr, $sVar, $tVar]]")
        return if (symjaRes != null && !isInvalidLaplaceResult(symjaRes)) symjaRes else null
    }

    private fun invertSingleTerm(
        eval: ExprEvaluator,
        term: String,
        sVar: String,
        tVar: String
    ): String? {
        val togetherTerm = safeEval(eval, "Together[$term]") ?: term
        val num = safeEval(eval, "Expand[Numerator[$togetherTerm]]") ?: return null
        val den = safeEval(eval, "Expand[Denominator[$togetherTerm]]") ?: return null

        val isNumPoly = safeEval(eval, "PolynomialQ[$num, $sVar]") == "True"
        val isDenPoly = safeEval(eval, "PolynomialQ[$den, $sVar]") == "True"

        if (isNumPoly && isDenPoly) {
            val degNum = safeEval(eval, "Exponent[$num, $sVar]")?.toIntOrNull() ?: 0
            val degDen = safeEval(eval, "Exponent[$den, $sVar]")?.toIntOrNull() ?: 0

            if (degDen == 0) {
                // Constant term -> c * DiracDelta[t] via Symja fallback
                return safeEval(eval, "Simplify[InverseLaplaceTransform[$togetherTerm, $sVar, $tVar]]")
            }

            if (degNum < degDen) {
                // Case A: Pure power of a linear factor: den = lc * (s - a)^n
                val linearPowRes = invertLinearPowerTerm(eval, num, den, degDen, sVar, tVar)
                if (linearPowRes != null) return linearPowRes

                // Case B: Quadratic denominator A*s^2 + B*s + C
                if (degDen == 2) {
                    val quadRes = invertQuadraticTerm(eval, num, den, sVar, tVar)
                    if (quadRes != null) return quadRes
                }

                // Case C: Repeated irreducible quadratic A*((s - a)^2 + b^2)^2
                if (degDen == 4) {
                    val repQuadRes = invertRepeatedQuadraticTerm(eval, num, den, sVar, tVar)
                    if (repQuadRes != null) return repQuadRes
                }

                // Case D: General higher-degree rational term via Cauchy residues
                val residueRes = invertRationalByResidues(eval, togetherTerm, sVar, tVar)
                if (residueRes != null) return residueRes
            }
        }

        // Non-rational or improper fallback: try Symja InverseLaplaceTransform
        val symjaRes = safeEval(eval, "Simplify[InverseLaplaceTransform[$togetherTerm, $sVar, $tVar]]")
        return if (symjaRes != null && !isInvalidLaplaceResult(symjaRes)) symjaRes else null
    }

    /**
     * Inverts N(s) / (lc * (s - a)^n) using:
     *   L^-1[ 1 / (s - a)^m ] = t^(m-1) / (m-1)! * E^(a*t)
     */
    private fun invertLinearPowerTerm(
        eval: ExprEvaluator,
        num: String,
        den: String,
        n: Int,
        sVar: String,
        tVar: String
    ): String? {
        val lc = safeEval(eval, "Coefficient[$den, $sVar, $n]") ?: return null
        val cPrev = safeEval(eval, "Coefficient[$den, $sVar, ${n - 1}]") ?: return null
        val a = safeEval(eval, "Simplify[-($cPrev) / ($n * ($lc))]") ?: return null

        // Verify den == lc * (s - a)^n
        val check = safeEval(eval, "Simplify[Expand[($den) - ($lc) * ($sVar - ($a))^$n]]")
        if (check != "0") return null

        // Expand num(u + a) in powers of u = s - a
        val shiftedNum = safeEval(eval, "Expand[ReplaceAll[$num, $sVar -> (uShift + ($a))]]") ?: return null

        val parts = mutableListOf<String>()
        for (k in 0 until n) {
            val ck = safeEval(eval, "Simplify[Coefficient[$shiftedNum, uShift, $k] / ($lc)]") ?: continue
            if (ck == "0") continue
            val m = n - k // pole power: 1/(s-a)^m -> t^(m-1)/(m-1)! * E^(a*t)
            val tPart = when (m) {
                1 -> "1"
                2 -> tVar
                else -> "($tVar^${m - 1} / Factorial[${m - 1}])"
            }
            parts.add("(($ck) * $tPart)")
        }

        if (parts.isEmpty()) return "0"
        val polyInT = parts.joinToString(" + ")
        val expPart = if (safeEval(eval, "Simplify[$a == 0]") == "True") {
            "1"
        } else {
            "E^(($a) * $tVar)"
        }
        return safeEval(eval, "Simplify[($polyInT) * ($expPart)]")
    }

    /**
     * Inverts (M*s + N) / (A*s^2 + B*s + C) by completing the square (when Delta < 0)
     * or factoring over R (when Delta > 0).
     */
    private fun invertQuadraticTerm(
        eval: ExprEvaluator,
        num: String,
        den: String,
        sVar: String,
        tVar: String
    ): String? {
        val bigA = safeEval(eval, "Coefficient[$den, $sVar, 2]") ?: return null
        val bigB = safeEval(eval, "Coefficient[$den, $sVar, 1]") ?: return null
        val bigC = safeEval(eval, "Coefficient[$den, $sVar, 0]") ?: return null
        val mCoeff = safeEval(eval, "Coefficient[$num, $sVar, 1]") ?: return null
        val nCoeff = safeEval(eval, "Coefficient[$num, $sVar, 0]") ?: return null

        val discExpr = safeEval(eval, "Simplify[($bigB)^2 - 4 * ($bigA) * ($bigC)]") ?: return null
        val discNum = safeEval(eval, "N[$discExpr]")?.toDoubleOrNull() ?: return null

        val p1 = safeEval(eval, "Simplify[($bigB) / ($bigA)]") ?: return null
        val p0 = safeEval(eval, "Simplify[($bigC) / ($bigA)]") ?: return null
        val m = safeEval(eval, "Simplify[($mCoeff) / ($bigA)]") ?: return null
        val n0 = safeEval(eval, "Simplify[($nCoeff) / ($bigA)]") ?: return null

        return when {
            discNum < -1e-12 -> {
                // Irreducible quadratic: (s - a)^2 + b^2
                // a = -p1 / 2, b = Sqrt[p0 - a^2]
                val a = safeEval(eval, "Simplify[-($p1) / 2]") ?: return null
                val bSq = safeEval(eval, "Simplify[($p0) - ($a)^2]") ?: return null
                val b = safeEval(eval, "Simplify[Sqrt[$bSq]]") ?: return null

                // m*s + n0 = m*(s - a) + (m*a + n0)
                val sinCoeff = safeEval(eval, "Simplify[(($m) * ($a) + ($n0)) / ($b)]") ?: return null
                val trigPart = "(($m) * Cos[($b) * $tVar] + ($sinCoeff) * Sin[($b) * $tVar])"
                val expPart = if (safeEval(eval, "Simplify[$a == 0]") == "True") {
                    "1"
                } else {
                    "E^(($a) * $tVar)"
                }
                safeEval(eval, "Simplify[($expPart) * ($trigPart)]")
            }
            discNum > 1e-12 -> {
                // Two distinct real roots r1, r2 = (-p1 +/- Sqrt[p1^2 - 4*p0]) / 2
                val sqrtD = safeEval(eval, "Simplify[Sqrt[($p1)^2 - 4 * ($p0)]]") ?: return null
                val r1 = safeEval(eval, "Simplify[(-($p1) + ($sqrtD)) / 2]") ?: return null
                val r2 = safeEval(eval, "Simplify[(-($p1) - ($sqrtD)) / 2]") ?: return null
                val c1 = safeEval(eval, "Simplify[(($m) * ($r1) + ($n0)) / (($r1) - ($r2))]") ?: return null
                val c2 = safeEval(eval, "Simplify[(($m) * ($r2) + ($n0)) / (($r2) - ($r1))]") ?: return null
                safeEval(eval, "Simplify[($c1) * E^(($r1) * $tVar) + ($c2) * E^(($r2) * $tVar)]")
            }
            else -> null // Delta == 0 already handled by invertLinearPowerTerm
        }
    }

    /**
     * Inverts N(s) / (lc * ((s - a)^2 + b^2)^2).
     */
    private fun invertRepeatedQuadraticTerm(
        eval: ExprEvaluator,
        num: String,
        den: String,
        sVar: String,
        tVar: String
    ): String? {
        val lc = safeEval(eval, "Coefficient[$den, $sVar, 4]") ?: return null
        val c3 = safeEval(eval, "Coefficient[$den, $sVar, 3]") ?: return null
        val c2 = safeEval(eval, "Coefficient[$den, $sVar, 2]") ?: return null

        // ((s - a)^2 + b^2)^2 = s^4 - 4a s^3 + (6a^2 + 2b^2) s^2 + ...
        val a = safeEval(eval, "Simplify[-($c3) / (4 * ($lc))]") ?: return null
        val bSq = safeEval(eval, "Simplify[(($c2) / ($lc) - 6 * ($a)^2) / 2]") ?: return null
        val bSqNum = safeEval(eval, "N[$bSq]")?.toDoubleOrNull() ?: return null
        if (bSqNum <= 1e-12) return null

        val check = safeEval(eval, "Simplify[Expand[($den) - ($lc) * (($sVar - ($a))^2 + ($bSq))^2]]")
        if (check != "0") return null

        val b = safeEval(eval, "Simplify[Sqrt[$bSq]]") ?: return null
        val shiftedNum = safeEval(eval, "Expand[ReplaceAll[$num, $sVar -> (uShift + ($a))]]") ?: return null

        val d0 = safeEval(eval, "Simplify[Coefficient[$shiftedNum, uShift, 0] / ($lc)]") ?: "0"
        val d1 = safeEval(eval, "Simplify[Coefficient[$shiftedNum, uShift, 1] / ($lc)]") ?: "0"
        val d2 = safeEval(eval, "Simplify[Coefficient[$shiftedNum, uShift, 2] / ($lc)]") ?: "0"
        val d3 = safeEval(eval, "Simplify[Coefficient[$shiftedNum, uShift, 3] / ($lc)]") ?: "0"

        // Standard exact inverses for u^k / (u^2 + b^2)^2 where u = s - a:
        val term0 = "(($d0) * (Sin[($b)*$tVar] - ($b)*$tVar*Cos[($b)*$tVar]) / (2 * ($b)^3))"
        val term1 = "(($d1) * ($tVar * Sin[($b)*$tVar]) / (2 * ($b)))"
        val term2 = "(($d2) * (Sin[($b)*$tVar] + ($b)*$tVar*Cos[($b)*$tVar]) / (2 * ($b)))"
        val term3 = "(($d3) * (Cos[($b)*$tVar] - ($b)*$tVar*Sin[($b)*$tVar] / 2))"

        val expPart = if (safeEval(eval, "Simplify[$a == 0]") == "True") "1" else "E^(($a)*$tVar)"
        return safeEval(eval, "Simplify[($expPart) * ($term0 + $term1 + $term2 + $term3)]")
    }

    /**
     * General proper rational function inversion using Cauchy's Residue Theorem (Bromwich integral):
     *   L^-1[F(s)] = Sum_{poles a_k} Res_{s = a_k}( F(s) * E^(s*t) )
     * where for a pole a of multiplicity m:
     *   Res = 1/(m-1)! * Limit[ D[(s - a)^m * F(s) * E^(s*t), {s, m-1}], s -> a ]
     */
    private fun invertRationalByResidues(
        eval: ExprEvaluator,
        rationalExpr: String,
        sVar: String,
        tVar: String
    ): String? {
        val together = safeEval(eval, "Together[$rationalExpr]") ?: return null
        val num = safeEval(eval, "Numerator[$together]") ?: return null
        val den = safeEval(eval, "Denominator[$together]") ?: return null

        if (safeEval(eval, "PolynomialQ[$num, $sVar]") != "True") return null
        if (safeEval(eval, "PolynomialQ[$den, $sVar]") != "True") return null

        val degNum = safeEval(eval, "Exponent[$num, $sVar]")?.toIntOrNull() ?: return null
        val degDen = safeEval(eval, "Exponent[$den, $sVar]")?.toIntOrNull() ?: return null
        if (degDen <= 0 || degNum >= degDen) return null

        val poles = extractRootsWithMultiplicity(eval, den, sVar)
        if (poles.isEmpty()) return null

        // Verify sum of multiplicities equals degDen so no pole was missed
        if (poles.sumOf { it.second } != degDen) return null

        val residueParts = mutableListOf<String>()
        for ((pole, mult) in poles) {
            val gExpr = safeEval(eval, "Cancel[(($sVar - ($pole))^$mult) * ($together)]") ?: return null
            val target = "($gExpr) * E^($sVar * $tVar)"
            val derivExpr = if (mult == 1) {
                target
            } else {
                "D[$target, {$sVar, ${mult - 1}}]"
            }
            val atPole = safeEval(eval, "Simplify[Limit[$derivExpr, $sVar -> ($pole)] / Factorial[${mult - 1}]]")
                ?: safeEval(eval, "Simplify[ReplaceAll[$derivExpr, $sVar -> ($pole)] / Factorial[${mult - 1}]]")
                ?: return null
            if (isInvalidLaplaceResult(atPole)) return null
            residueParts.add("($atPole)")
        }

        val totalSum = residueParts.joinToString(" + ")
        // ComplexExpand converts pairs of complex exponentials E^((a+ib)t) + E^((a-ib)t) into real E^(at)*Cos/Sin(bt)
        val realExpanded = safeEval(eval, "Simplify[ComplexExpand[Re[$totalSum]]]")
            ?: safeEval(eval, "Simplify[ComplexExpand[$totalSum]]")
            ?: safeEval(eval, "Simplify[$totalSum]")
            ?: return null

        return if (isInvalidLaplaceResult(realExpanded)) null else realExpanded
    }

    /**
     * Extracts roots of a polynomial along with their algebraic multiplicities.
     */
    internal fun extractRootsWithMultiplicity(
        eval: ExprEvaluator,
        polyExpr: String,
        varName: String
    ): List<Pair<String, Int>> {
        val cleanPoly = safeEval(eval, "Expand[$polyExpr]") ?: polyExpr
        val deg = safeEval(eval, "Exponent[$cleanPoly, $varName]")?.toIntOrNull() ?: return emptyList()
        if (deg <= 0) return emptyList()

        val solveStr = safeEval(eval, "Solve[($cleanPoly) == 0, $varName]") ?: ""
        var rawRoots = parseSolveValues(solveStr, varName)

        if (rawRoots.isEmpty()) {
            val nSolveStr = safeEval(eval, "NSolve[($cleanPoly) == 0, $varName]") ?: ""
            rawRoots = parseSolveValues(nSolveStr, varName)
        }
        if (rawRoots.isEmpty()) return emptyList()

        // Deduplicate roots (symbolically & numerically) and determine exact multiplicity via derivatives
        val distinctRoots = mutableListOf<String>()
        for (r in rawRoots) {
            val alreadyPresent = distinctRoots.any { existing ->
                areExpressionsEqual(eval, existing, r)
            }
            if (!alreadyPresent) {
                distinctRoots.add(r)
            }
        }

        val result = mutableListOf<Pair<String, Int>>()
        for (r in distinctRoots) {
            var mult = 0
            var currentDeriv = cleanPoly
            while (mult < deg) {
                val valAtR = safeEval(eval, "Simplify[ReplaceAll[$currentDeriv, $varName -> ($r)]]")
                val isZero = valAtR == "0" || isNumericallyZero(eval, valAtR)
                if (isZero) {
                    mult++
                    currentDeriv = safeEval(eval, "D[$currentDeriv, $varName]") ?: break
                } else {
                    break
                }
            }
            if (mult > 0) {
                result.add(r to mult)
            }
        }
        return result
    }

    private fun parseSolveValues(solveRes: String, varName: String): List<String> {
        if (solveRes.isBlank() || solveRes == "{}" || solveRes.startsWith("Solve") || solveRes.startsWith("NSolve")) {
            return emptyList()
        }
        return SymjaUtils.parseSolveResult(solveRes).mapNotNull { entry ->
            val parts = entry.split("->")
            if (parts.size == 2 && parts[0].trim() == varName) {
                parts[1].trim()
            } else null
        }
    }

    private fun areExpressionsEqual(eval: ExprEvaluator, a: String, b: String): Boolean {
        if (a == b) return true
        val diff = safeEval(eval, "Simplify[($a) - ($b)]")
        if (diff == "0") return true
        return isNumericallyZero(eval, diff)
    }

    private fun isNumericallyZero(eval: ExprEvaluator, expr: String?): Boolean {
        if (expr == null) return false
        val numVal = safeEval(eval, "N[Abs[$expr]]")?.toDoubleOrNull() ?: return false
        return abs(numVal) < 1e-7
    }

    private fun splitAdditiveTerms(eval: ExprEvaluator, expr: String): List<String> {
        val ast: IExpr = eval.eval(expr)
        return if (ast.isPlus) {
            (1 until ast.size()).map { ast.getAt(it).toString() }
        } else {
            listOf(ast.toString())
        }
    }

    private fun extractLinearIn(eval: ExprEvaluator, expr: String, varName: String): Pair<String, String>? {
        if (safeEval(eval, "PolynomialQ[$expr, $varName]") != "True") return null
        val deg = safeEval(eval, "Exponent[$expr, $varName]")?.toIntOrNull() ?: return null
        if (deg > 1) return null
        val a = safeEval(eval, "Simplify[Coefficient[$expr, $varName, 1]]") ?: return null
        val b = safeEval(eval, "Simplify[Coefficient[$expr, $varName, 0]]") ?: return null
        return a to b
    }

    private fun isFreeOf(eval: ExprEvaluator, expr: String, varName: String): Boolean {
        return safeEval(eval, "FreeQ[$expr, $varName]") == "True"
    }

    private fun safeEval(eval: ExprEvaluator, command: String): String? {
        return try {
            val res = eval.eval(command).toString()
            if (res == "\$Failed" || res == "\$Aborted") null else res
        } catch (_: Exception) {
            null
        }
    }

    private fun isInvalidLaplaceResult(result: String): Boolean {
        return result.isBlank() ||
            result.contains("LaplaceTransform") ||
            result.contains("InverseLaplaceTransform") ||
            result.contains("Indeterminate") ||
            result.contains("ComplexInfinity") ||
            result.contains("DirectedInfinity") ||
            result.contains("\$Failed") ||
            result.contains("Error") ||
            result.contains("Limit[")
    }
}
