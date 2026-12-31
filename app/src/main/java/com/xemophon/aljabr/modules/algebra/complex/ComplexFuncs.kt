package com.xemophon.aljabr.modules.algebra.complex

import com.xemophon.aljabr.data.SymjaUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.matheclipse.core.eval.ExprEvaluator

data class AnalyticRecoveryResult(
    val conjugatePart: String,
    val fullFunction: String,
    val rawConjugatePart: String = "",
    val rawFullFunction: String = "",
    val isHarmonic: Boolean = true,
    val constantValue: String? = null,
    val error: String? = null
)

object ComplexFuncs {

    /**
     * Finds the harmonic conjugate part of an analytic function f(z) = u(x, y) + i*v(x, y)
     * following the Cauchy-Riemann algorithm (du/dx = dv/dy, du/dy = -dv/dx):
     * - If given u(x, y), part='x', verifies u is harmonic (u_xx + u_yy == 0) and returns v(x, y).
     * - If given v(x, y), part='y', verifies v is harmonic (v_xx + v_yy == 0) and returns u(x, y).
     * Returns null if the input is not harmonic or cannot be integrated analytically.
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
     * Reconstructs an analytic function f(z) = u(x, y) + i*v(x, y) from either its real part u(x, y)
     * (isRealPart = true) or imaginary part v(x, y) (isRealPart = false), optionally determining the
     * real integration constant C from an initial condition f(z0) = w0.
     *
     * Algorithm:
     * 1. Verify Laplace's harmonicity condition: d²u/dx² + d²u/dy² == 0 (or for v).
     * 2. Compute partial derivatives and apply Cauchy-Riemann equations.
     * 3. Integrate the first CR equation wrt y (or x), introducing unknown function phi(x) (or phi(y)).
     * 4. Differentiate wrt the other variable, equate to the second CR equation to get phi'(x) (or phi'(y)),
     *    verifying phi' depends only on that variable.
     * 5. Integrate phi' to obtain phi + C, forming f(z) = u(x, y) + i*v(x, y).
     * 6. If f(z0) = w0 is provided, substitute (x0, y0) to solve for the real constant C.
     */
    suspend fun reconstructAnalyticFunction(
        expression: String,
        isRealPart: Boolean = true,
        z0: String? = null,
        w0: String? = null
    ): AnalyticRecoveryResult = withContext(Dispatchers.Default) {
        SymjaUtils.evaluate { eval ->
            try {
                val expr = SymjaUtils.prepareForSymja(expression)
                if (expr.isBlank()) {
                    return@evaluate AnalyticRecoveryResult("", "", isHarmonic = false, error = "Empty expression")
                }

                // Step 1: Verify harmonicity (Laplacian == 0)
                val laplacian = eval.eval("Simplify[D[$expr, {x, 2}] + D[$expr, {y, 2}]]").toString()
                if (laplacian != "0") {
                    return@evaluate AnalyticRecoveryResult(
                        conjugatePart = "",
                        fullFunction = "",
                        isHarmonic = false,
                        error = "Function is not harmonic (Δ = ${SymjaUtils.formatResult(laplacian)} ≠ 0); no analytic function exists."
                    )
                }

                val rawConjugateBase = if (isRealPart) {
                    // Given u(x, y), find v(x, y): dv/dy = du/dx, dv/dx = -du/dy
                    val duDx = eval.eval("Simplify[D[$expr, x]]").toString()
                    val minusDuDy = eval.eval("Simplify[-D[$expr, y]]").toString()

                    val v0 = eval.eval("Simplify[Integrate[$duDx, y]]").toString()
                    if (v0.contains("Integrate")) {
                        return@evaluate AnalyticRecoveryResult("", "", error = "Could not integrate ∂u/∂x with respect to y")
                    }
                    val dv0Dx = eval.eval("Simplify[D[$v0, x]]").toString()
                    val phiPrime = eval.eval("Simplify[($minusDuDy) - ($dv0Dx)]").toString()
                    if (eval.eval("FreeQ[$phiPrime, y]").toString() != "True") {
                        return@evaluate AnalyticRecoveryResult("", "", isHarmonic = false, error = "Cauchy-Riemann conditions are inconsistent")
                    }

                    val phi = eval.eval("Simplify[Integrate[$phiPrime, x]]").toString()
                    if (phi.contains("Integrate")) {
                        return@evaluate AnalyticRecoveryResult("", "", error = "Could not integrate φ'(x)")
                    }
                    eval.eval("Simplify[($v0) + ($phi)]").toString()
                } else {
                    // Given v(x, y), find u(x, y): du/dx = dv/dy, du/dy = -dv/dx
                    val dvDy = eval.eval("Simplify[D[$expr, y]]").toString()
                    val minusDvDx = eval.eval("Simplify[-D[$expr, x]]").toString()

                    val u0 = eval.eval("Simplify[Integrate[$dvDy, x]]").toString()
                    if (u0.contains("Integrate")) {
                        return@evaluate AnalyticRecoveryResult("", "", error = "Could not integrate ∂v/∂y with respect to x")
                    }
                    val du0Dy = eval.eval("Simplify[D[$u0, y]]").toString()
                    val phiPrime = eval.eval("Simplify[($minusDvDx) - ($du0Dy)]").toString()
                    if (eval.eval("FreeQ[$phiPrime, x]").toString() != "True") {
                        return@evaluate AnalyticRecoveryResult("", "", isHarmonic = false, error = "Cauchy-Riemann conditions are inconsistent")
                    }

                    val phi = eval.eval("Simplify[Integrate[$phiPrime, y]]").toString()
                    if (phi.contains("Integrate")) {
                        return@evaluate AnalyticRecoveryResult("", "", error = "Could not integrate φ'(y)")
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

                AnalyticRecoveryResult(
                    conjugatePart = SymjaUtils.formatResult(rawConjugateFinal),
                    fullFunction = SymjaUtils.formatResult(rawFullFinal),
                    rawConjugatePart = rawConjugateFinal,
                    rawFullFunction = rawFullFinal,
                    isHarmonic = true,
                    constantValue = constantVal?.let { SymjaUtils.formatResult(it) }
                )
            } catch (e: Exception) {
                AnalyticRecoveryResult("", "", isHarmonic = false, error = e.message ?: "Analytic recovery failed")
            }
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
