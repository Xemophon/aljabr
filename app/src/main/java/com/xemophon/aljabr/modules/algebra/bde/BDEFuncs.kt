package com.xemophon.aljabr.modules.algebra.bde

import com.xemophon.aljabr.data.SymjaUtils
import com.xemophon.aljabr.modules.calculus.laplace.LaplaceFunc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.matheclipse.core.eval.ExprEvaluator
import org.matheclipse.core.interfaces.IExpr
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

data class BDEResult(
    val equation: String,
    val solution: List<String>,
    val rawSolution: List<String> = emptyList(),
    val methodUsed: String? = null,
    val error: String? = null
)

object BDEFuncs {

    private data class OdeCondition(
        val order: Int,
        val x0: String,
        val y0: String
    )

    private data class ParsedOde(
        val residual: String,          // Expression in x and yd0, yd1, ..., ydN representing LHS - RHS == 0
        val order: Int,
        val dsolveEquation: String,    // Canonical Symja DSolve equation using y[x], y'[x], ...
        val userIndepVar: String       // "x" or "t"
    )

    private val STANDALONE_X_REGEX = Regex("""\bx\b""")
    private val STANDALONE_T_REGEX = Regex("""\bt\b""")

    suspend fun solveOde(
        expression: String,
        conditions: List<String> = emptyList(),
        particularSolution: String = ""
    ): BDEResult =
        withContext(Dispatchers.Default) {
            val timedOutResult = withTimeoutOrNull(10000L.milliseconds) {
                SymjaUtils.evaluate { eval ->
                    try {
                        val parsed = parseOde(eval, expression)
                            ?: return@evaluate BDEResult(expression, emptyList(), error = "Empty or invalid differential equation")

                        // Allow Riccati particular solution y1(x) either via dedicated parameter or via a condition "y1 = ..."
                        val (parsedConditions, condParticular) = parseConditionsAndParticular(conditions, parsed.userIndepVar)
                        val effectiveParticular = particularSolution.trim().ifBlank { condParticular ?: "" }

                        // 1. Try Linear n-th order methods (PDF §5.1 Constant-Coeff Homogeneous,
                        //    §5.2 Euler Homogeneous, §6.1 Laplace Operational Method for Cauchy problems)
                        val linearResult = trySolveLinearNthOrder(eval, parsed, parsedConditions)
                        if (linearResult != null && linearResult.first.isNotEmpty()) {
                            return@evaluate buildResult(expression, linearResult.first, parsed.userIndepVar, linearResult.second)
                        }

                        // 2. Try First-Order ODE methods (PDF §4.1–§4.5):
                        //    Linear in y, Separable, Bernoulli, Linear in x, Homogeneous, Reducible, Riccati
                        if (parsed.order == 1) {
                            val firstOrderResult = trySolveFirstOrder(eval, parsed, parsedConditions, effectiveParticular)
                            if (firstOrderResult != null) {
                                if (firstOrderResult.error != null) {
                                    return@evaluate BDEResult(expression, emptyList(), methodUsed = firstOrderResult.method, error = firstOrderResult.error)
                                }
                                if (firstOrderResult.solutions.isNotEmpty()) {
                                    return@evaluate buildResult(expression, firstOrderResult.solutions, parsed.userIndepVar, firstOrderResult.method)
                                }
                            }
                        }

                        // 3. Fallback to Symja DSolve with canonical y[x] syntax + post-hoc IC solving
                        val dsolveSolutions = trySymjaDSolve(eval, parsed, parsedConditions)
                        if (!dsolveSolutions.isNullOrEmpty()) {
                            return@evaluate buildResult(expression, dsolveSolutions, parsed.userIndepVar, "Symbolic DSolve")
                        }

                        BDEResult(
                            expression,
                            emptyList(),
                            error = "Could not solve differential equation analytically."
                        )
                    } catch (e: Exception) {
                        BDEResult(expression, emptyList(), error = e.message ?: "ODE solution failed")
                    }
                }
            }

            timedOutResult ?: BDEResult(
                expression,
                emptyList(),
                error = "Computation timed out (10s limit). The differential equation is too complex or cannot be solved analytically."
            )
        }

    private data class FirstOrderOutcome(
        val solutions: List<String>,
        val method: String? = null,
        val error: String? = null
    )

    private fun buildResult(
        originalExpr: String,
        rawSolutionsInX: List<String>,
        userIndepVar: String,
        methodUsed: String? = null
    ): BDEResult {
        val restoredRaw = rawSolutionsInX.map { sol ->
            if (userIndepVar != "x") {
                sol.replace(STANDALONE_X_REGEX, userIndepVar)
            } else {
                sol
            }
        }.distinct()

        val formatted = restoredRaw.map { sol ->
            formatOdeSolution(sol)
        }
        return BDEResult(originalExpr, formatted, restoredRaw, methodUsed = methodUsed)
    }

    private fun formatOdeSolution(rawSol: String): String {
        return if (rawSol.contains("==")) {
            val parts = rawSol.split("==", limit = 2)
            "${SymjaUtils.formatResult(parts[0].trim())} = ${SymjaUtils.formatResult(parts[1].trim())}"
        } else {
            SymjaUtils.formatResult(rawSol)
        }
    }

    // =========================================================================
    // PARSING & CANONICALIZATION
    // =========================================================================

    private fun parseOde(eval: ExprEvaluator, rawInput: String): ParsedOde? {
        var cleaned = SymjaUtils.prepareForSymja(rawInput).trim()
        if (cleaned.isBlank()) return null

        // Unwrap DSolve(...) if user entered it directly
        if (cleaned.startsWith("DSolve", ignoreCase = true)) {
            val inner = cleaned.substringAfter("(").substringBeforeLast(")")
                .substringAfter("[").substringBeforeLast("]")
            val firstPart = inner.split(",").firstOrNull()?.trim() ?: ""
            cleaned = firstPart.removePrefix("{").removeSuffix("}")
        }

        cleaned = cleaned.replace(" ", "")

        // Detect independent variable: use 't' if 't' appears and 'x' does not
        val hasX = STANDALONE_X_REGEX.containsMatchIn(cleaned)
        val hasT = STANDALONE_T_REGEX.containsMatchIn(cleaned)
        val userIndepVar = if (!hasX && hasT) "t" else "x"
        if (userIndepVar == "t") {
            cleaned = cleaned.replace(STANDALONE_T_REGEX, "x")
        }

        // Convert Leibniz derivatives to prime notation
        cleaned = cleaned
            .replace(Regex("""d\^4y/dx\^4""", RegexOption.IGNORE_CASE), "y''''")
            .replace(Regex("""d\^3y/dx\^3""", RegexOption.IGNORE_CASE), "y'''")
            .replace(Regex("""d\^2y/dx\^2""", RegexOption.IGNORE_CASE), "y''")
            .replace(Regex("""dy/dx""", RegexOption.IGNORE_CASE), "y'")

        // Build placeholder version (yd0, yd1, yd2, ...) AND canonical DSolve version (y[x], y'[x], ...)
        var placeholderEq = cleaned
        // Replace y'''(x), y'''[x], y''' etc. from highest order down to 0
        for (k in 6 downTo 1) {
            val primes = "'".repeat(k)
            val regexWithArg = Regex("""\by${Regex.escape(primes)}(?:\(x\)|\[x])""")
            val regexBare = Regex("""\by${Regex.escape(primes)}(?!')""")
            placeholderEq = placeholderEq
                .replace(regexWithArg, "yd$k")
                .replace(regexBare, "yd$k")
        }
        placeholderEq = placeholderEq
            .replace(Regex("""\by[\[(]x[\])]"""), "yd0")
            .replace(Regex("""\by(?![A-Za-z0-9_'(\[])"""), "yd0")

        // Split LHS and RHS
        val (lhs, rhs) = when {
            placeholderEq.contains("==") -> {
                val parts = placeholderEq.split("==", limit = 2)
                parts[0] to parts[1]
            }
            placeholderEq.contains("=") -> {
                val parts = placeholderEq.split("=", limit = 2)
                parts[0] to parts[1]
            }
            else -> placeholderEq to "0"
        }

        if (lhs.isBlank()) return null
        val residual = safeEval(eval, "Expand[($lhs) - ($rhs)]") ?: "(($lhs) - ($rhs))"

        // Determine highest derivative order present
        var order = 0
        for (k in 6 downTo 1) {
            if (safeEval(eval, "FreeQ[$residual, yd$k]") == "False") {
                order = k
                break
            }
        }
        if (order == 0) return null

        // Build canonical Symja DSolve equation using y[x], Derivative[k][y][x]
        var dsolveLhs = lhs
        var dsolveRhs = rhs
        for (k in 6 downTo 1) {
            val sym = if (k == 1) "y'[x]" else if (k == 2) "y''[x]" else "Derivative[$k][y][x]"
            dsolveLhs = dsolveLhs.replace(Regex("""\byd$k\b"""), sym)
            dsolveRhs = dsolveRhs.replace(Regex("""\byd$k\b"""), sym)
        }
        dsolveLhs = dsolveLhs.replace(Regex("""\byd0\b"""), "y[x]")
        dsolveRhs = dsolveRhs.replace(Regex("""\byd0\b"""), "y[x]")

        return ParsedOde(
            residual = residual,
            order = order,
            dsolveEquation = "$dsolveLhs == $dsolveRhs",
            userIndepVar = userIndepVar
        )
    }

    private fun parseConditionsAndParticular(
        conditions: List<String>,
        userIndepVar: String
    ): Pair<List<OdeCondition>, String?> {
        val result = mutableListOf<OdeCondition>()
        var particular: String? = null
        val condRegex = Regex("""^y('*)\s*[\[(]([^)\]]+)[\])]\s*==?\s*(.+)$""")
        val y1Regex = Regex("""^y1(?:\s*[\[(][xt][\])])?\s*==?\s*(.+)$""", RegexOption.IGNORE_CASE)

        for (raw in conditions) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            val prep = SymjaUtils.prepareForSymja(trimmed).replace(" ", "")
            val y1Match = y1Regex.matchEntire(prep)
            if (y1Match != null) {
                var expr = y1Match.groupValues[1].trim()
                if (userIndepVar == "t") {
                    expr = expr.replace(STANDALONE_T_REGEX, "x")
                }
                if (expr.isNotEmpty()) particular = expr
                continue
            }
            val match = condRegex.matchEntire(prep)
            if (match != null) {
                val order = match.groupValues[1].length
                val x0 = match.groupValues[2].trim()
                val y0 = match.groupValues[3].trim()
                if (x0.isNotEmpty() && y0.isNotEmpty()) {
                    result.add(OdeCondition(order, x0, y0))
                }
            }
        }
        return result to particular
    }

    // =========================================================================
    // LINEAR n-TH ORDER ODEs (PDF §5.1, §5.2, §6.1)
    // =========================================================================

    private fun trySolveLinearNthOrder(
        eval: ExprEvaluator,
        parsed: ParsedOde,
        conditions: List<OdeCondition>
    ): Pair<List<String>, String>? {
        val n = parsed.order
        val ydVars = (0..n).map { "yd$it" }
        val coeffs = mutableListOf<String>()

        // Check linearity in yd0..ydN
        for (k in 0..n) {
            val ck = safeEval(eval, "Simplify[D[${parsed.residual}, yd$k]]") ?: return null
            // Coefficient must not depend on any yd_j
            if (ydVars.any { safeEval(eval, "FreeQ[$ck, $it]") != "True" }) return null
            coeffs.add(ck)
        }

        val zeroRules = ydVars.joinToString(", ") { "$it -> 0" }
        val rhsTerm = safeEval(eval, "Simplify[ReplaceAll[${parsed.residual}, {$zeroRules}]]") ?: return null
        val linearSum = (0..n).joinToString(" + ") { "(${coeffs[it]}) * yd$it" }
        val verify = safeEval(eval, "Simplify[Expand[(${parsed.residual}) - (($linearSum) + ($rhsTerm))]]")
        if (verify != "0") return null

        val cn = coeffs[n]
        if (cn == "0") return null
        val gExpr = safeEval(eval, "Simplify[-($rhsTerm)]") ?: return null

        // Check if constant coefficients (after dividing by cn)
        val normCoeffs = coeffs.map { safeEval(eval, "Simplify[($it) / ($cn)]") ?: return null }
        val isConstCoeff = normCoeffs.all { safeEval(eval, "FreeQ[$it, x]") == "True" }
        val isHomogeneous = gExpr == "0"

        // --- PDF §5.1: Linear Homogeneous n-th Order ODE with Constant Coefficients ---
        if (isConstCoeff && isHomogeneous) {
            val charPolyTerms = (0..n).map { j ->
                when (j) {
                    0 -> "(${normCoeffs[0]})"
                    1 -> "(${normCoeffs[1]}) * k"
                    else -> "(${normCoeffs[j]}) * k^$j"
                }
            }
            val charPoly = safeEval(eval, "Expand[${charPolyTerms.joinToString(" + ")}]")
                ?: charPolyTerms.joinToString(" + ")
            val generalSol = buildConstantCoeffHomogeneousSolution(eval, charPoly, n, isEuler = false)
                ?: return null
            val finalSol = if (conditions.isNotEmpty()) {
                applyInitialConditionsToLinearSolution(eval, generalSol, n, conditions) ?: generalSol
            } else {
                generalSol
            }
            return listOf(finalSol) to "Linear Homogeneous ODE (Constant Coefficients)"
        }

        // --- PDF §6.1: Operational Method (Laplace Transform) for Linear Constant-Coeff Cauchy Problem ---
        if (isConstCoeff && n >= 2 && conditions.size >= n) {
            val laplaceSol = trySolveByLaplaceOperationalMethod(eval, normCoeffs, gExpr, cn, n, conditions)
            if (laplaceSol != null) {
                return listOf(laplaceSol) to "Operational Method (Laplace Transform)"
            }
        }

        // --- PDF §5.2: Euler (Cauchy-Euler) Homogeneous ODE ---
        // a_0 x^n y^(n) + a_1 x^(n-1) y^(n-1) + ... + a_n y = 0 (x > 0)
        if (!isConstCoeff && isHomogeneous && n >= 2) {
            val eulerCoeffs = mutableListOf<String>()
            var isEuler = true
            for (m in 0..n) {
                val bm = safeEval(eval, "Simplify[(${coeffs[m]} / x^$m) / (($cn) / x^$n)]")
                if (bm == null || safeEval(eval, "FreeQ[$bm, x]") != "True") {
                    isEuler = false
                    break
                }
                eulerCoeffs.add(bm)
            }

            if (isEuler) {
                // Substitution x = E^t transforms x^m y^(m) -> k*(k-1)*...*(k-m+1)
                val fallingTerms = (0..n).map { m ->
                    val falling = if (m == 0) "1" else (0 until m).joinToString(" * ") { "(k - $it)" }
                    "(${eulerCoeffs[m]}) * ($falling)"
                }
                val charPoly = safeEval(eval, "Expand[${fallingTerms.joinToString(" + ")}]")
                    ?: fallingTerms.joinToString(" + ")

                val generalSol = buildConstantCoeffHomogeneousSolution(eval, charPoly, n, isEuler = true)
                    ?: return null
                val finalSol = if (conditions.isNotEmpty()) {
                    applyInitialConditionsToLinearSolution(eval, generalSol, n, conditions) ?: generalSol
                } else {
                    generalSol
                }
                return listOf(finalSol) to "Euler Homogeneous ODE"
            }
        }

        return null
    }

    /**
     * Builds the general solution of a linear homogeneous constant-coefficient ODE
     * (or Euler ODE when isEuler = true, using t = Log[x] and E^(k*t) = x^k)
     * directly from the characteristic polynomial roots and their multiplicities (PDF §5.1 & §5.2).
     */
    private fun buildConstantCoeffHomogeneousSolution(
        eval: ExprEvaluator,
        charPoly: String,
        order: Int,
        isEuler: Boolean
    ): String? {
        val roots = LaplaceFunc.extractRootsWithMultiplicity(eval, charPoly, "k")
        if (roots.isEmpty() || roots.sumOf { it.second } != order) return null

        val terms = mutableListOf<String>()
        var constIndex = 1
        val processedComplex = mutableListOf<Pair<String, String>>() // (alpha, beta) pairs already handled

        fun nextConst(): String = if (order == 1) "C" else "C${constIndex++}"

        for ((root, mult) in roots) {
            val reExpr = safeEval(eval, "Simplify[ComplexExpand[Re[$root]]]") ?: continue
            val imExpr = safeEval(eval, "Simplify[ComplexExpand[Im[$root]]]") ?: continue
            val imNum = safeEval(eval, "N[$imExpr]")?.toDoubleOrNull()

            val isReal = imExpr == "0" || (imNum != null && abs(imNum) < 1e-7)

            if (isReal) {
                // Real root k with multiplicity s:
                // Constant-coeff: (C1 + C2*x + ... + Cs*x^(s-1)) * E^(k*x)
                // Euler:          (C1 + C2*Log[x] + ... + Cs*Log[x]^(s-1)) * x^k
                val polyParts = (0 until mult).map { j ->
                    val c = nextConst()
                    when (j) {
                        0 -> c
                        1 -> if (isEuler) "$c * Log[x]" else "$c * x"
                        else -> if (isEuler) "$c * Log[x]^$j" else "$c * x^$j"
                    }
                }
                val polyStr = if (polyParts.size == 1) polyParts[0] else "(${polyParts.joinToString(" + ")})"
                val baseFactor = if (reExpr == "0") {
                    "1"
                } else if (isEuler) {
                    "x^($reExpr)"
                } else {
                    "E^(($reExpr) * x)"
                }
                terms.add(if (baseFactor == "1") polyStr else "($polyStr) * ($baseFactor)")
            } else {
                // Complex conjugate pair alpha +/- i*beta with multiplicity s:
                // Only process the positive-imaginary member (beta > 0) once per conjugate pair.
                val betaAbs = safeEval(eval, "Simplify[Abs[$imExpr]]") ?: imExpr
                val alreadyHandled = processedComplex.any { (aPrev, bPrev) ->
                    areEqual(eval, aPrev, reExpr) && areEqual(eval, bPrev, betaAbs)
                }
                if (alreadyHandled) continue
                processedComplex.add(reExpr to betaAbs)

                val cosPolyParts = (0 until mult).map { j ->
                    val c = nextConst()
                    when (j) {
                        0 -> c
                        1 -> if (isEuler) "$c * Log[x]" else "$c * x"
                        else -> if (isEuler) "$c * Log[x]^$j" else "$c * x^$j"
                    }
                }
                val sinPolyParts = (0 until mult).map { j ->
                    val c = nextConst()
                    when (j) {
                        0 -> c
                        1 -> if (isEuler) "$c * Log[x]" else "$c * x"
                        else -> if (isEuler) "$c * Log[x]^$j" else "$c * x^$j"
                    }
                }
                val cosPoly = if (cosPolyParts.size == 1) cosPolyParts[0] else "(${cosPolyParts.joinToString(" + ")})"
                val sinPoly = if (sinPolyParts.size == 1) sinPolyParts[0] else "(${sinPolyParts.joinToString(" + ")})"
                val trigArg = if (isEuler) "($betaAbs) * Log[x]" else "($betaAbs) * x"
                val trigCombo = "(($cosPoly) * Cos[$trigArg] + ($sinPoly) * Sin[$trigArg])"

                val envFactor = if (reExpr == "0") {
                    "1"
                } else if (isEuler) {
                    "x^($reExpr)"
                } else {
                    "E^(($reExpr) * x)"
                }
                terms.add(if (envFactor == "1") trigCombo else "($envFactor) * $trigCombo")
            }
        }

        if (terms.isEmpty()) return null
        val combined = terms.joinToString(" + ")
        return safeEval(eval, "Simplify[$combined]") ?: combined
    }

    /**
     * Solves Cauchy initial/boundary conditions by differentiating the general solution
     * and solving the resulting linear system for C1, C2, ..., Cn (PDF §5.1).
     */
    private fun applyInitialConditionsToLinearSolution(
        eval: ExprEvaluator,
        generalSol: String,
        order: Int,
        conditions: List<OdeCondition>
    ): String? {
        val constNames = if (order == 1) listOf("C") else (1..order).map { "C$it" }
        val presentConsts = constNames.filter { safeEval(eval, "FreeQ[$generalSol, $it]") == "False" }
        if (presentConsts.isEmpty()) return generalSol

        val eqs = mutableListOf<String>()
        for (cond in conditions) {
            val deriv = if (cond.order == 0) {
                generalSol
            } else {
                safeEval(eval, "D[$generalSol, {x, ${cond.order}}]") ?: continue
            }
            val atX0 = safeEval(eval, "Simplify[ReplaceAll[$deriv, x -> (${cond.x0})]]") ?: continue
            eqs.add("($atX0) == (${cond.y0})")
        }
        if (eqs.isEmpty()) return null

        val varsList = "{${presentConsts.joinToString(", ")}}"
        val eqsList = "{${eqs.joinToString(", ")}}"
        val solveRes = safeEval(eval, "Solve[$eqsList, $varsList]") ?: return null
        val rules = SymjaUtils.parseSolveResult(solveRes).firstOrNull() ?: return null
        if (!rules.contains("->")) return null

        val substituted = safeEval(eval, "Simplify[ReplaceAll[$generalSol, {$rules}]]") ?: return null
        return if (isInvalidResult(substituted)) null else substituted
    }

    /**
     * PDF §6.1: Operational Method (Laplace Transform) for Cauchy problem of linear ODEs
     * with constant coefficients:
     *   a_n y^(n) + ... + a_0 y = g(x), with y(x0), y'(x0), ..., y^(n-1)(x0).
     */
    private fun trySolveByLaplaceOperationalMethod(
        eval: ExprEvaluator,
        normCoeffs: List<String>,
        gExpr: String,
        cn: String,
        order: Int,
        conditions: List<OdeCondition>
    ): String? {
        // Verify all conditions share the same x0 and cover orders 0..order-1
        val x0 = conditions.firstOrNull()?.x0 ?: return null
        if (conditions.any { !areEqual(eval, it.x0, x0) }) return null

        val icByOrder = mutableMapOf<Int, String>()
        for (c in conditions) {
            icByOrder[c.order] = c.y0
        }
        for (k in 0 until order) {
            if (!icByOrder.containsKey(k)) return null
        }

        val gNorm = safeEval(eval, "Simplify[($gExpr) / ($cn)]") ?: return null
        val isZeroShift = areEqual(eval, x0, "0")

        // Shift t = x - x0 so initial conditions are at t = 0
        val gInT = if (isZeroShift) {
            safeEval(eval, "ReplaceAll[$gNorm, x -> t]") ?: return null
        } else {
            safeEval(eval, "Simplify[ReplaceAll[$gNorm, x -> (t + ($x0))]]") ?: return null
        }

        val gLaplace = LaplaceFunc.directLaplaceRaw(eval, gInT, "t", "s") ?: return null

        // Characteristic polynomial P(s) = Sum_{m=0}^n a_m * s^m
        val pPoly = (0..order).joinToString(" + ") { m ->
            when (m) {
                0 -> "(${normCoeffs[0]})"
                1 -> "(${normCoeffs[1]}) * s"
                else -> "(${normCoeffs[m]}) * s^$m"
            }
        }

        // Initial condition polynomial from L[y^(m)] = s^m F(s) - Sum_{j=0}^{m-1} s^(m-1-j) y^(j)(0)
        val icTerms = mutableListOf<String>()
        for (m in 1..order) {
            val am = normCoeffs[m]
            if (am == "0") continue
            for (j in 0 until m) {
                val yj0 = icByOrder[j] ?: continue
                if (yj0 == "0") continue
                val sPow = m - 1 - j
                val sFactor = if (sPow == 0) "1" else "s^$sPow"
                icTerms.add("($am) * ($sFactor) * ($yj0)")
            }
        }
        val icPoly = if (icTerms.isEmpty()) "0" else icTerms.joinToString(" + ")

        val fImage = safeEval(eval, "Together[(($gLaplace) + ($icPoly)) / ($pPoly)]") ?: return null
        val yInT = LaplaceFunc.inverseLaplaceRaw(eval, fImage, "s", "t") ?: return null

        val yInX = if (isZeroShift) {
            safeEval(eval, "Simplify[ReplaceAll[$yInT, t -> x]]") ?: return null
        } else {
            safeEval(eval, "Simplify[ReplaceAll[$yInT, t -> (x - ($x0))]]") ?: return null
        }

        return if (isInvalidResult(yInX)) null else yInX
    }

    // =========================================================================
    // FIRST-ORDER ODEs (PDF §4.1 – §4.5)
    // =========================================================================

    private fun trySolveFirstOrder(
        eval: ExprEvaluator,
        parsed: ParsedOde,
        conditions: List<OdeCondition>,
        particularSolution: String = ""
    ): FirstOrderOutcome? {
        val ic = conditions.firstOrNull { it.order == 0 }

        // Normalize particular solution variable t -> x if ODE uses t
        val cleanedParticular = particularSolution.trim().takeIf { it.isNotEmpty() }?.let { raw ->
            val stripped = raw.replace(Regex("""^y1(?:\([xt]\))?\s*=\s*""", RegexOption.IGNORE_CASE), "")
            var prep = SymjaUtils.prepareForSymja(stripped)
            if (parsed.userIndepVar == "t") {
                prep = prep.replace(STANDALONE_T_REGEX, "x")
            }
            prep
        }

        // Solve residual == 0 for yd1 (i.e. y')
        val solveYPrime = safeEval(eval, "Solve[(${parsed.residual}) == 0, yd1]") ?: return null
        val branches = SymjaUtils.parseSolveResult(solveYPrime).mapNotNull { entry ->
            if (entry.contains("->")) {
                val rhs = entry.substringAfter("->").trim()
                safeEval(eval, "Simplify[ReplaceAll[$rhs, yd0 -> y]]")
            } else null
        }.distinct()

        if (branches.isEmpty()) return null

        val allSolutions = mutableListOf<String>()
        var detectedMethod: String? = null
        var firstError: String? = null
        for (fXY in branches) {
            val outcome = solveFirstOrderExplicit(eval, fXY, ic, cleanedParticular)
            if (outcome != null) {
                if (outcome.solutions.isNotEmpty()) {
                    allSolutions.addAll(outcome.solutions)
                    if (detectedMethod == null) detectedMethod = outcome.method
                } else if (outcome.error != null && firstError == null) {
                    firstError = outcome.error
                    detectedMethod = outcome.method
                }
            }
        }

        return when {
            allSolutions.isNotEmpty() -> FirstOrderOutcome(allSolutions.distinct(), detectedMethod)
            firstError != null -> FirstOrderOutcome(emptyList(), detectedMethod, firstError)
            else -> null
        }
    }

    private fun solveFirstOrderExplicit(
        eval: ExprEvaluator,
        fXY: String,
        ic: OdeCondition?,
        userParticularY1: String? = null
    ): FirstOrderOutcome? {
        // If user explicitly provided a particular solution y1(x), prioritize Riccati solver
        if (!userParticularY1.isNullOrBlank()) {
            trySolveRiccati(eval, fXY, ic, userParticularY1)?.let { return it }
        }

        // 1. PDF §4.3a: Linear in y: y' = X1(x)*y + X2(x)
        trySolveLinearInY(eval, fXY, ic)?.let {
            return FirstOrderOutcome(listOf(it), "Linear 1st-Order ODE (in y)")
        }

        // 2. PDF §4.4: General Bernoulli: y' = X1(x)*y + X2(x)*y^n (n != 0, 1)
        trySolveBernoulli(eval, fXY, ic)?.let {
            return FirstOrderOutcome(it, "Bernoulli ODE")
        }

        // 3. PDF §4.1: Separable: y' = A(x) * B(y)
        trySolveSeparable(eval, fXY, ic)?.let {
            return FirstOrderOutcome(it, "Separable ODE")
        }

        // 4. PDF §4.3b: Linear in x: x' = Y1(y)*x + Y2(y)
        trySolveLinearInX(eval, fXY, ic)?.let {
            return FirstOrderOutcome(it, "Linear 1st-Order ODE (in x)")
        }

        // 5. PDF §4.2b: Homogeneous: y' = phi(y / x)
        trySolveHomogeneous1stOrder(eval, fXY, ic)?.let {
            return FirstOrderOutcome(it, "Homogeneous 1st-Order ODE")
        }

        // 6. PDF §4.2a: Reducible via z = a*x + b*y + c: y' = f(a*x + b*y + c)
        trySolveLinearArgumentReducible(eval, fXY, ic)?.let {
            return FirstOrderOutcome(it, "Reducible ODE (z = ax + by + c)")
        }

        // 7. PDF §4.5: Riccati: y' = X0(x) + X1(x)*y + X2(x)*y^2
        trySolveRiccati(eval, fXY, ic, userParticularY1)?.let { return it }

        return null
    }

    /**
     * PDF §4.3a: Linear 1st-order ODE in y: y' = X1(x)*y + X2(x)
     * Formula: y = E^(Int[X1(x) dx]) * (C + Int[X2(x) * E^(-Int[X1(x) dx]) dx])
     */
    private fun trySolveLinearInY(
        eval: ExprEvaluator,
        fXY: String,
        ic: OdeCondition?
    ): String? {
        val d2 = safeEval(eval, "Simplify[D[$fXY, {y, 2}]]") ?: return null
        if (d2 != "0") return null

        val x1 = safeEval(eval, "Simplify[D[$fXY, y]]") ?: return null
        val x2 = safeEval(eval, "Simplify[ReplaceAll[$fXY, y -> 0]]") ?: return null
        if (safeEval(eval, "FreeQ[$x1, y]") != "True") return null
        if (safeEval(eval, "FreeQ[$x2, y]") != "True") return null

        val sol = solveLinearFirstOrderFormula(eval, x1, x2, "x") ?: return null
        return if (ic != null) {
            applySingleConstantIc(eval, sol, "x", ic.x0, ic.y0) ?: sol
        } else {
            sol
        }
    }

    /**
     * Core PDF §4.3 formula:
     *   u' = P(v)*u + Q(v) => u = E^(Int[P(v) dv]) * (C + Int[Q(v) * E^(-Int[P(v) dv]) dv])
     */
    private fun solveLinearFirstOrderFormula(
        eval: ExprEvaluator,
        pExpr: String,
        qExpr: String,
        indepVar: String
    ): String? {
        val intP = safeIntegrate(eval, pExpr, indepVar) ?: return null
        val expIntP = safeEval(eval, "Simplify[E^($intP)]") ?: return null
        val expNegIntP = safeEval(eval, "Simplify[E^(-($intP))]") ?: return null

        val integrand = safeEval(eval, "Simplify[($qExpr) * ($expNegIntP)]") ?: "($qExpr) * ($expNegIntP)"
        val intQ = if (qExpr == "0") "0" else safeIntegrate(eval, integrand, indepVar) ?: return null

        val general = safeEval(eval, "Simplify[($expIntP) * (C + ($intQ))]") ?: return null
        return if (isInvalidResult(general)) null else general
    }

    /**
     * PDF §4.1: Separable ODE: y' = A(x) * B(y)
     * Algorithm: dy/B(y) = A(x) dx => Int[1/B(y) dy] = Int[A(x) dx] + C
     */
    private fun trySolveSeparable(
        eval: ExprEvaluator,
        fXY: String,
        ic: OdeCondition?
    ): List<String>? {
        val (aX, bY) = factorSeparable(eval, fXY) ?: return null

        // Special case B(y) == 0 -> y' = 0 -> y = C
        if (bY == "0") {
            return listOf(ic?.y0 ?: "C")
        }

        val leftInt = safeIntegrate(eval, "1 / ($bY)", "y") ?: return null
        val rightInt = safeIntegrate(eval, aX, "x") ?: return null

        return finalizeImplicitOrExplicitSolution(eval, leftInt, rightInt, ic)
    }

    private fun factorSeparable(eval: ExprEvaluator, expr: String): Pair<String, String>? {
        val factored: IExpr = try {
            eval.eval("Factor[Together[$expr]]")
        } catch (_: Exception) {
            return null
        }

        val factors = if (factored.isTimes) {
            (1 until factored.size()).map { factored.getAt(it).toString() }
        } else {
            listOf(factored.toString())
        }

        val xFactors = mutableListOf<String>()
        val yFactors = mutableListOf<String>()

        for (f in factors) {
            val freeX = safeEval(eval, "FreeQ[$f, x]") == "True"
            val freeY = safeEval(eval, "FreeQ[$f, y]") == "True"
            when {
                freeX && freeY -> xFactors.add("($f)")
                freeY -> xFactors.add("($f)")
                freeX -> yFactors.add("($f)")
                else -> {
                    // Check if a power like (x*y)^k or E^(x + y) splits cleanly
                    val expandedPow = trySplitSeparablePowerOrExp(eval, f) ?: return null
                    xFactors.add("(${expandedPow.first})")
                    yFactors.add("(${expandedPow.second})")
                }
            }
        }

        val aX = if (xFactors.isEmpty()) "1" else safeEval(eval, "Simplify[${xFactors.joinToString(" * ")}]") ?: return null
        val bY = if (yFactors.isEmpty()) "1" else safeEval(eval, "Simplify[${yFactors.joinToString(" * ")}]") ?: return null

        // Verify product reproduces fXY
        val check = safeEval(eval, "Simplify[($expr) - (($aX) * ($bY))]")
        return if (check == "0") aX to bY else null
    }

    private fun trySplitSeparablePowerOrExp(eval: ExprEvaluator, factorStr: String): Pair<String, String>? {
        val ast = eval.eval(factorStr)
        if (!ast.isPower) return null
        val base = ast.first().toString()
        val exp = ast.second().toString()
        // Handle E^(g(x) + h(y)) = E^g(x) * E^h(y)
        if (base == "E") {
            val expExpanded = eval.eval("Expand[$exp]")
            val addTerms = if (expExpanded.isPlus) {
                (1 until expExpanded.size()).map { expExpanded.getAt(it).toString() }
            } else {
                listOf(expExpanded.toString())
            }
            val xTerms = mutableListOf<String>()
            val yTerms = mutableListOf<String>()
            for (t in addTerms) {
                val freeX = safeEval(eval, "FreeQ[$t, x]") == "True"
                val freeY = safeEval(eval, "FreeQ[$t, y]") == "True"
                when {
                    freeY -> xTerms.add("($t)")
                    freeX -> yTerms.add("($t)")
                    else -> return null
                }
            }
            val xPart = if (xTerms.isEmpty()) "1" else "E^(${xTerms.joinToString(" + ")})"
            val yPart = if (yTerms.isEmpty()) "1" else "E^(${yTerms.joinToString(" + ")})"
            return xPart to yPart
        }
        return null
    }

    /**
     * PDF §4.4: General Bernoulli ODE: y' = X1(x)*y + X2(x)*y^n (n != 0, 1)
     * Algorithm:
     *   1. Detect exponent n symbolically via H = D[F/y, y] => n = 2 + y * D[H, y] / H
     *   2. Substitute z = y^(1 - n), z' = (1 - n)*y^(-n)*y'
     *   3. Solve linear ODE z' = (1 - n)*X1(x)*z + (1 - n)*X2(x)
     *   4. Back-substitute y = z^(1 / (1 - n))
     */
    private fun trySolveBernoulli(
        eval: ExprEvaluator,
        fXY: String,
        ic: OdeCondition?
    ): List<String>? {
        val q = safeEval(eval, "Simplify[($fXY) / y]") ?: return null
        val h = safeEval(eval, "Simplify[D[$q, y]]") ?: return null
        if (h == "0" || isInvalidResult(h)) return null

        val dh = safeEval(eval, "Simplify[D[$h, y]]") ?: return null
        val nExpr = safeEval(eval, "Simplify[2 + (y * ($dh)) / ($h)]") ?: return null
        if (safeEval(eval, "FreeQ[$nExpr, x]") != "True" || safeEval(eval, "FreeQ[$nExpr, y]") != "True") {
            return null
        }
        if (nExpr == "0" || nExpr == "1" || isInvalidResult(nExpr)) return null

        val x2 = safeEval(eval, "Simplify[($h) / ((($nExpr) - 1) * y^(($nExpr) - 2))]") ?: return null
        if (safeEval(eval, "FreeQ[$x2, y]") != "True") return null

        val x1 = safeEval(eval, "Simplify[($q) - ($x2) * y^(($nExpr) - 1)]") ?: return null
        if (safeEval(eval, "FreeQ[$x1, y]") != "True") return null

        // Verify exact Bernoulli structure: F == X1*y + X2*y^n
        val verify = safeEval(eval, "Simplify[($fXY) - (($x1) * y + ($x2) * y^($nExpr))]")
        if (verify != "0") return null

        val oneMinusN = safeEval(eval, "Simplify[1 - ($nExpr)]") ?: return null
        val pZ = safeEval(eval, "Simplify[($oneMinusN) * ($x1)]") ?: return null
        val qZ = safeEval(eval, "Simplify[($oneMinusN) * ($x2)]") ?: return null

        var zSol = solveLinearFirstOrderFormula(eval, pZ, qZ, "x") ?: return null

        // Apply IC z(x0) = y0^(1 - n) if provided
        if (ic != null) {
            val z0 = safeEval(eval, "Simplify[(${ic.y0})^($oneMinusN)]")
            if (z0 != null && !isInvalidResult(z0)) {
                zSol = applySingleConstantIc(eval, zSol, "x", ic.x0, z0) ?: zSol
            }
        }

        val oneMinusNInt = oneMinusN.toIntOrNull()
        val invPower = safeEval(eval, "Simplify[1 / ($oneMinusN)]") ?: "(1/($oneMinusN))"

        // If 1 - n is an even positive integer (e.g., n = -1 => 1-n = 2 => y^2 = z), consider +/- branches
        if (oneMinusNInt != null && oneMinusNInt > 0 && oneMinusNInt % 2 == 0) {
            val posBranch = safeEval(eval, "Simplify[($zSol)^($invPower)]") ?: "($zSol)^($invPower)"
            val negBranch = safeEval(eval, "Simplify[-($posBranch)]") ?: "-($posBranch)"
            if (ic != null) {
                val y0Num = safeEval(eval, "N[${ic.y0}]")?.toDoubleOrNull()
                return if (y0Num != null && y0Num < 0) listOf(negBranch) else listOf(posBranch)
            }
            return listOf(posBranch, negBranch)
        }

        val ySol = safeEval(eval, "Simplify[($zSol)^($invPower)]") ?: "($zSol)^($invPower)"
        return if (isInvalidResult(ySol)) null else listOf(ySol)
    }

    /**
     * PDF §4.3b: Linear 1st-order ODE in x: x' = Y1(y)*x + Y2(y), where x' = dx/dy = 1/y'
     * Formula: x = E^(Int[Y1(y) dy]) * (C + Int[Y2(y) * E^(-Int[Y1(y) dy]) dy])
     */
    private fun trySolveLinearInX(
        eval: ExprEvaluator,
        fXY: String,
        ic: OdeCondition?
    ): List<String>? {
        val gXY = safeEval(eval, "Simplify[1 / ($fXY)]") ?: return null
        if (isInvalidResult(gXY)) return null

        val d2 = safeEval(eval, "Simplify[D[$gXY, {x, 2}]]") ?: return null
        if (d2 != "0") return null

        val y1 = safeEval(eval, "Simplify[D[$gXY, x]]") ?: return null
        val y2 = safeEval(eval, "Simplify[ReplaceAll[$gXY, x -> 0]]") ?: return null
        if (safeEval(eval, "FreeQ[$y1, x]") != "True") return null
        if (safeEval(eval, "FreeQ[$y2, x]") != "True") return null

        var xSol = solveLinearFirstOrderFormula(eval, y1, y2, "y") ?: return null

        if (ic != null) {
            xSol = applySingleConstantIc(eval, xSol, "y", ic.y0, ic.x0) ?: xSol
        }

        // Try to solve explicitly for y if clean, otherwise present exact x = x(y)
        val explicitY = tryExplicitSolveForY(eval, "x == ($xSol)")
        return if (!explicitY.isNullOrEmpty()) {
            explicitY
        } else {
            listOf("x == $xSol")
        }
    }

    /**
     * PDF §4.2b: Homogeneous 1st-order ODE: y' = phi(y/x)
     * Substitution: z = y/x => y = x*z => x * dz/dx = phi(z) - z
     * Separable: Int[dz / (phi(z) - z)] = Log[x] + C
     */
    private fun trySolveHomogeneous1stOrder(
        eval: ExprEvaluator,
        fXY: String,
        ic: OdeCondition?
    ): List<String>? {
        val phiZ = safeEval(eval, "Simplify[ReplaceAll[$fXY, y -> (zHom * x)]]") ?: return null
        if (safeEval(eval, "FreeQ[$phiZ, x]") != "True") return null

        val diff = safeEval(eval, "Simplify[($phiZ) - zHom]") ?: return null
        if (diff == "0") {
            // z' = 0 => y/x = C => y = C*x
            if (ic != null) {
                val cVal = safeEval(eval, "Simplify[(${ic.y0}) / (${ic.x0})]")
                if (cVal != null && !isInvalidResult(cVal)) {
                    val ySol = safeEval(eval, "Simplify[($cVal) * x]") ?: "($cVal)*x"
                    return listOf(ySol)
                }
            }
            return listOf("C * x")
        }

        val leftZ = safeIntegrate(eval, "1 / ($diff)", "zHom") ?: return null
        val leftXY = safeEval(eval, "Simplify[ReplaceAll[$leftZ, zHom -> (y / x)]]") ?: return null
        return finalizeImplicitOrExplicitSolution(eval, leftXY, "Log[Abs[x]]", ic)
    }

    /**
     * PDF §4.2a: ODE reducible via linear substitution z = a*x + b*y + c (b != 0):
     *   y' = f(a*x + b*y + c) => z' = b*f(z) + a (separable)
     */
    private fun trySolveLinearArgumentReducible(
        eval: ExprEvaluator,
        fXY: String,
        ic: OdeCondition?
    ): List<String>? {
        val fx = safeEval(eval, "Simplify[D[$fXY, x]]") ?: return null
        val fy = safeEval(eval, "Simplify[D[$fXY, y]]") ?: return null
        if (fx == "0" || fy == "0") return null

        val r = safeEval(eval, "Simplify[($fx) / ($fy)]") ?: return null
        if (safeEval(eval, "FreeQ[$r, x]") != "True" || safeEval(eval, "FreeQ[$r, y]") != "True") {
            return null
        }

        // Put z = r*x + y => y = z - r*x, z' = r + f(z)
        val fZ = safeEval(eval, "Simplify[ReplaceAll[$fXY, y -> (zLin - ($r) * x)]]") ?: return null
        if (safeEval(eval, "FreeQ[$fZ, x]") != "True") return null

        val denom = safeEval(eval, "Simplify[($fZ) + ($r)]") ?: return null
        if (denom == "0") {
            // z' = 0 => r*x + y = C => y = C - r*x
            val general = safeEval(eval, "Simplify[C - ($r) * x]") ?: "C - ($r)*x"
            val finalSol = if (ic != null) {
                applySingleConstantIc(eval, general, "x", ic.x0, ic.y0) ?: general
            } else general
            return listOf(finalSol)
        }

        val leftZ = safeIntegrate(eval, "1 / ($denom)", "zLin") ?: return null
        val leftXY = safeEval(eval, "Simplify[ReplaceAll[$leftZ, zLin -> (($r) * x + y)]]") ?: return null
        return finalizeImplicitOrExplicitSolution(eval, leftXY, "x", ic)
    }

    /**
     * PDF §4.5: Riccati ODE: y' = X0(x) + X1(x)*y + X2(x)*y^2
     * Given a particular solution y1(x), substitute y = y1(x) + 1/z =>
     *   z' = -(X1 + 2*X2*y1)*z - X2  (linear in z)
     */
    private fun trySolveRiccati(
        eval: ExprEvaluator,
        fXY: String,
        ic: OdeCondition?,
        userParticularY1: String? = null
    ): FirstOrderOutcome? {
        val d3 = safeEval(eval, "Simplify[D[$fXY, {y, 3}]]") ?: return null
        if (d3 != "0") return null

        val x2 = safeEval(eval, "Simplify[D[$fXY, {y, 2}] / 2]") ?: return null
        val x0 = safeEval(eval, "Simplify[ReplaceAll[$fXY, y -> 0]]") ?: return null
        val x1 = safeEval(eval, "Simplify[ReplaceAll[D[$fXY, y], y -> 0]]") ?: return null
        if (x2 == "0" || x0 == "0") return null
        if (safeEval(eval, "FreeQ[$x0, y]") != "True" ||
            safeEval(eval, "FreeQ[$x1, y]") != "True" ||
            safeEval(eval, "FreeQ[$x2, y]") != "True"
        ) return null

        val y1 = if (!userParticularY1.isNullOrBlank()) {
            val check = safeEval(
                eval,
                "Simplify[D[$userParticularY1, x] - (($x0) + ($x1) * ($userParticularY1) + ($x2) * ($userParticularY1)^2)]"
            )
            if (check != "0") {
                return FirstOrderOutcome(
                    solutions = emptyList(),
                    method = "Riccati ODE",
                    error = "Provided y₁(x) = ${SymjaUtils.formatResult(userParticularY1)} does not satisfy the Riccati equation."
                )
            }
            userParticularY1
        } else {
            findRiccatiParticularSolution(eval, x0, x1, x2)
                ?: return FirstOrderOutcome(
                    solutions = emptyList(),
                    method = "Riccati ODE",
                    error = "Riccati equation detected — enter a known particular solution y₁(x) to solve via y = y₁(x) + 1/z."
                )
        }

        // Linear ODE for z: z' = -(X1 + 2*X2*y1)*z - X2
        val pZ = safeEval(eval, "Simplify[-(($x1) + 2 * ($x2) * ($y1))]") ?: return null
        val qZ = safeEval(eval, "Simplify[-($x2)]") ?: return null

        var zSol = solveLinearFirstOrderFormula(eval, pZ, qZ, "x") ?: return null

        if (ic != null) {
            val y1AtX0 = safeEval(eval, "Simplify[ReplaceAll[$y1, x -> (${ic.x0})]]")
            if (y1AtX0 != null) {
                val diff0 = safeEval(eval, "Simplify[(${ic.y0}) - ($y1AtX0)]")
                if (diff0 == "0") {
                    return FirstOrderOutcome(listOf(y1), "Riccati ODE (y₁ = ${SymjaUtils.formatResult(y1)})")
                }
                val z0 = safeEval(eval, "Simplify[1 / ($diff0)]")
                if (z0 != null && !isInvalidResult(z0)) {
                    zSol = applySingleConstantIc(eval, zSol, "x", ic.x0, z0) ?: zSol
                }
            }
        }

        val ySol = safeEval(eval, "Simplify[($y1) + 1 / ($zSol)]") ?: return null
        return if (isInvalidResult(ySol)) null else FirstOrderOutcome(
            listOf(ySol),
            "Riccati ODE (y₁ = ${SymjaUtils.formatResult(y1)})"
        )
    }

    private fun findRiccatiParticularSolution(
        eval: ExprEvaluator,
        x0: String,
        x1: String,
        x2: String
    ): String? {
        fun isSolution(cand: String): Boolean {
            val check = safeEval(
                eval,
                "Simplify[D[$cand, x] - (($x0) + ($x1) * ($cand) + ($x2) * ($cand)^2)]"
            )
            return check == "0"
        }

        // 1. Constant solution y1 = c: X0 + X1*c + X2*c^2 == 0
        val constSolve = safeEval(eval, "Solve[($x0) + ($x1) * cRic + ($x2) * cRic^2 == 0, cRic]")
        if (constSolve != null) {
            for (entry in SymjaUtils.parseSolveResult(constSolve)) {
                val cand = entry.substringAfter("->", "").trim()
                if (cand.isNotEmpty() && safeEval(eval, "FreeQ[$cand, x]") == "True" && isSolution(cand)) {
                    return cand
                }
            }
        }

        // 2. Common textbook particular solutions for Riccati equations
        val candidates = listOf(
            "x", "-x", "2*x", "-2*x", "1/x", "-1/x", "2/x", "-2/x",
            "x^2", "-x^2", "1/x^2", "-1/x^2", "E^x", "-E^x", "E^(-x)", "-E^(-x)",
            "Sin[x]", "Cos[x]", "x + 1", "x - 1", "-x + 1", "-x - 1"
        )
        for (cand in candidates) {
            if (isSolution(cand)) return cand
        }
        return null
    }

    // =========================================================================
    // SYMJA DSOLVE FALLBACK
    // =========================================================================

    private fun trySymjaDSolve(
        eval: ExprEvaluator,
        parsed: ParsedOde,
        conditions: List<OdeCondition>
    ): List<String>? {
        val condEqs = conditions.map { c ->
            val lhs = when (c.order) {
                0 -> "y[${c.x0}]"
                1 -> "y'[${c.x0}]"
                2 -> "y''[${c.x0}]"
                else -> "Derivative[${c.order}][y][${c.x0}]"
            }
            "$lhs == ${c.y0}"
        }

        val cmd = if (condEqs.isEmpty()) {
            "DSolve[${parsed.dsolveEquation}, y[x], x]"
        } else {
            val all = listOf(parsed.dsolveEquation) + condEqs
            "DSolve[{${all.joinToString(", ")}}, y[x], x]"
        }

        val res = safeEval(eval, cmd)
        if (res != null && !res.startsWith("DSolve")) {
            val sols = extractDSolveSolutions(res)
            if (sols.isNotEmpty()) return sols
        }

        // If DSolve with ICs failed, solve general DSolve first then substitute ICs
        if (condEqs.isNotEmpty()) {
            val genRes = safeEval(eval, "DSolve[${parsed.dsolveEquation}, y[x], x]")
            if (genRes != null && !genRes.startsWith("DSolve")) {
                val genSols = extractDSolveSolutions(genRes)
                if (genSols.isNotEmpty()) {
                    val solvedWithIc = genSols.mapNotNull { sol ->
                        // Symja uses C[1], C[2], ...
                        val renamed = sol
                            .replace("C[1]", if (parsed.order == 1) "C" else "C1")
                            .replace("C[2]", "C2")
                            .replace("C[3]", "C3")
                            .replace("C[4]", "C4")
                        applyInitialConditionsToLinearSolution(eval, renamed, parsed.order, conditions)
                    }
                    if (solvedWithIc.isNotEmpty()) return solvedWithIc
                }
            }
        }

        return null
    }

    private fun extractDSolveSolutions(res: String): List<String> {
        return SymjaUtils.parseSolveResult(res).mapNotNull { rule ->
            if (rule.contains("->")) {
                rule.substringAfter("->").trim()
                    .replace("C[1]", "C1")
                    .replace("C[2]", "C2")
                    .replace("C[3]", "C3")
                    .replace("C[4]", "C4")
            } else null
        }.distinct()
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun finalizeImplicitOrExplicitSolution(
        eval: ExprEvaluator,
        leftExpr: String,
        rightExpr: String,
        ic: OdeCondition?
    ): List<String> {
        val cValue: String = if (ic != null) {
            val l0 = safeEval(eval, "Simplify[ReplaceAll[$leftExpr, {x -> (${ic.x0}), y -> (${ic.y0})}]]")
            val r0 = safeEval(eval, "Simplify[ReplaceAll[$rightExpr, {x -> (${ic.x0}), y -> (${ic.y0})}]]")
            if (l0 != null && r0 != null) {
                val c = safeEval(eval, "Simplify[($l0) - ($r0)]")
                if (c != null && !isInvalidResult(c)) c else "C"
            } else "C"
        } else {
            "C"
        }

        val rhsWithC = safeEval(eval, "Simplify[($rightExpr) + ($cValue)]") ?: "($rightExpr) + ($cValue)"
        val eq = "($leftExpr) == ($rhsWithC)"

        val explicit = tryExplicitSolveForY(eval, eq)
        if (!explicit.isNullOrEmpty()) {
            // If IC was given and multiple branches exist (e.g., +/- Sqrt), pick the matching branch
            if (ic != null && explicit.size > 1) {
                val matching = explicit.filter { branch ->
                    val valAtX0 = safeEval(eval, "Simplify[ReplaceAll[$branch, x -> (${ic.x0})]]")
                    valAtX0 != null && areEqual(eval, valAtX0, ic.y0)
                }
                if (matching.isNotEmpty()) return matching
            }
            return explicit
        }

        val cleanLeft = safeEval(eval, "Simplify[$leftExpr]") ?: leftExpr
        return listOf("$cleanLeft == $rhsWithC")
    }

    private fun tryExplicitSolveForY(eval: ExprEvaluator, equation: String): List<String>? {
        fun extractYBranches(solveRes: String?): List<String>? {
            if (solveRes == null || solveRes == "{}" || solveRes.startsWith("Solve") || solveRes.contains("InverseFunction")) {
                return null
            }
            val branches = SymjaUtils.parseSolveResult(solveRes).mapNotNull { entry ->
                val parts = entry.split("->")
                if (parts.size == 2 && parts[0].trim() == "y") {
                    val rhs = parts[1].trim()
                    val simp = safeEval(eval, "Simplify[$rhs]") ?: rhs
                    if (!isInvalidResult(simp) && !simp.contains("InverseFunction") && !simp.contains("ProductLog")) {
                        simp
                    } else null
                } else null
            }.distinct()
            return branches.ifEmpty { null }
        }

        extractYBranches(safeEval(eval, "Solve[$equation, y]"))?.let { return it }

        // If equation involves Log terms (e.g. Log[1 - y] - Log[y] == x), exponentiating both sides
        // converts it into an algebraic rational equation that Solve handles directly.
        if (equation.contains("Log") && equation.contains("==")) {
            val sides = equation.split("==", limit = 2)
            val expLhs = safeEval(eval, "Simplify[Exp[${sides[0]}]]")
            val expRhs = safeEval(eval, "Simplify[Exp[${sides[1]}]]")
            if (expLhs != null && expRhs != null) {
                extractYBranches(safeEval(eval, "Solve[($expLhs) == ($expRhs), y]"))?.let { return it }
            }
        }
        return null
    }

    private fun applySingleConstantIc(
        eval: ExprEvaluator,
        solExpr: String,
        indepVar: String,
        x0: String,
        y0: String
    ): String? {
        val atX0 = safeEval(eval, "Simplify[ReplaceAll[$solExpr, $indepVar -> ($x0)]]") ?: return null
        val solveC = safeEval(eval, "Solve[($atX0) == ($y0), C]") ?: return null
        val cRule = SymjaUtils.parseSolveResult(solveC).firstOrNull() ?: return null
        if (!cRule.contains("->")) return null
        val cVal = cRule.substringAfter("->").trim()
        val finalSol = safeEval(eval, "Simplify[ReplaceAll[$solExpr, C -> ($cVal)]]") ?: return null
        return if (isInvalidResult(finalSol)) null else finalSol
    }

    private fun safeIntegrate(eval: ExprEvaluator, expr: String, varName: String): String? {
        val res = safeEval(eval, "Simplify[Integrate[$expr, $varName]]") ?: return null
        return if (res.contains("Integrate", ignoreCase = true) || isInvalidResult(res)) null else res
    }

    private fun areEqual(eval: ExprEvaluator, a: String, b: String): Boolean {
        if (a == b) return true
        val diff = safeEval(eval, "Simplify[($a) - ($b)]")
        if (diff == "0") return true
        val numDiff = safeEval(eval, "N[Abs[($a) - ($b)]]")?.toDoubleOrNull() ?: return false
        return abs(numDiff) < 1e-6
    }

    private fun safeEval(eval: ExprEvaluator, command: String): String? {
        return try {
            val res = eval.eval(command).toString()
            if (res == "\$Failed" || res == "\$Aborted") null else res
        } catch (_: Exception) {
            null
        }
    }

    private fun isInvalidResult(res: String): Boolean {
        return res.isBlank() ||
            res == "\$Failed" ||
            res.contains("Indeterminate") ||
            res.contains("ComplexInfinity") ||
            res.contains("DirectedInfinity") ||
            res.contains("Solve[") ||
            res.contains("DSolve[")
    }
}
