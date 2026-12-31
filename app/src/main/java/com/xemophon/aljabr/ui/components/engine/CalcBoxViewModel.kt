package com.xemophon.aljabr.ui.components.engine

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xemophon.aljabr.data.SettingsRepository
import com.xemophon.aljabr.data.StorageUtils
import com.xemophon.aljabr.data.SymjaUtils
import com.xemophon.aljabr.modules.basic.CalcFuncs
import com.xemophon.aljabr.modules.graphMaker.GraphGenerator
import com.xemophon.aljabr.ui.components.buttons.CalcButtonAction
import com.xemophon.aljabr.ui.components.buttons.IntegralType
import com.xemophon.aljabr.ui.components.buttons.LimitType
import com.xemophon.aljabr.ui.components.input.InputConfig
import com.xemophon.aljabr.ui.components.input.InputState
import com.xemophon.aljabr.ui.components.input.MathInputHandler
import com.xemophon.aljabr.ui.components.screens.AnalysisResult
import com.xemophon.aljabr.ui.components.screens.CalculusStep
import com.xemophon.aljabr.ui.components.screens.PolynomialResult
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

enum class CalculatorMode { STANDARD, GRAPH, LIMITS, INTEGRATE, INTEGRATE_2D, DIFFERENTIATE, POLYNOMIALS, TAYLOR, LAPLACE, ODE }
enum class CalculatorFocus { EXPRESSION, TARGET, INTEG_LOWER, INTEG_UPPER, INTEG_INNER_LOWER, INTEG_INNER_UPPER, ORDER }

class CalcBoxViewModel @JvmOverloads constructor(
    application: Application,
    odeStateHolder: OdeStateHolder = DefaultOdeStateHolder(),
) : AndroidViewModel(application), OdeStateHolder by odeStateHolder {

    private val settingsRepository = SettingsRepository(application)

    val isOdeConditionFocused: Boolean
        get() = isOdeConditionFocused(calculatorMode)

    val isOdeParticularFocused: Boolean
        get() = isOdeParticularFocused(calculatorMode)

    var precision by mutableIntStateOf(4)
        private set

    var useRationalize by mutableStateOf(value = false)

    var useSimplify by mutableStateOf(value = true)

    var displayText by mutableStateOf("0")
        private set

    var cursorIndex by mutableIntStateOf(1)
        private set

    var resultText by mutableStateOf("")
        private set

    var targetText by mutableStateOf("")
        private set

    var lowerLimitText by mutableStateOf("")
        private set

    var upperLimitText by mutableStateOf("")
        private set

    var innerLowerLimitText by mutableStateOf("")
        private set

    var innerUpperLimitText by mutableStateOf("")
        private set

    var orderText by mutableStateOf("5")
        private set

    var analysisResult by mutableStateOf<AnalysisResult?>(null)
        private set

    var polynomialResult by mutableStateOf<PolynomialResult?>(null)
        private set

    var isCalculating by mutableStateOf(false)
        private set

    var diffGridMode by mutableStateOf("Single") // "Single" or "Multiple"
    var laplaceMode by mutableStateOf("Laplace") // "Laplace" or "Reverse"

    var currentFocus by mutableStateOf(CalculatorFocus.EXPRESSION)
        private set

    var calculatorMode by mutableStateOf(CalculatorMode.STANDARD)
    var limitType by mutableStateOf(LimitType.FINITE)
    var integType by mutableStateOf(IntegralType.DEFINITE)
    var calculationEnabled by mutableStateOf(value = true)
    var useRadians by mutableStateOf(false)
    var showSteps by mutableStateOf(false)
        private set
    var autoClearCache by mutableStateOf(false)
        private set

    var showStepsSheet by mutableStateOf(false)

    var integrationAxis by mutableStateOf("X") // "X" or "Y"

    var isCalculatingSteps by mutableStateOf(false)
        private set

    val stepsList = mutableStateListOf<CalculusStep>()

    private var lastExpression = ""
    private var isShowingResult = false

    fun handleAction(action: CalcButtonAction) {
        if ((action !is CalcButtonAction.Calculate) && (action !is CalcButtonAction.Graph) && (action !is CalcButtonAction.Clear)) {
            if ((calculatorMode == CalculatorMode.INTEGRATE) || (calculatorMode == CalculatorMode.INTEGRATE_2D) || (calculatorMode == CalculatorMode.LIMITS) ||
                (calculatorMode == CalculatorMode.POLYNOMIALS) || (calculatorMode == CalculatorMode.TAYLOR) ||
                (calculatorMode == CalculatorMode.LAPLACE) || (calculatorMode == CalculatorMode.ODE)) {
                resultText = ""
                isShowingResult = false
            }
        }

        when (action) {
            is CalcButtonAction.Calculate -> calculateResult()
            is CalcButtonAction.Clear -> clearAll()
            is CalcButtonAction.Backspace,
            is CalcButtonAction.Symbol,
            is CalcButtonAction.Scientific,
            is CalcButtonAction.Constant,
            is CalcButtonAction.Variable,
            is CalcButtonAction.Misc -> {
                applyEditingAction(action)
                updateInstantResult()
            }

            is CalcButtonAction.Limits -> {
                switchLimitMode(action.type)
            }

            is CalcButtonAction.Integrals -> {
                val isSameType = when (action.type) {
                    IntegralType.DOUBLE, IntegralType.NDOUBLE -> integType == IntegralType.DOUBLE || integType == IntegralType.NDOUBLE
                    else -> action.type == integType
                }

                if (isSameType && (action.type == IntegralType.DOUBLE || action.type == IntegralType.NDOUBLE)) {
                    integrationAxis = if (integrationAxis == "X") "Y" else "X"
                    integType = action.type
                } else {
                    switchIntegMode(action.type)
                }
            }

            is CalcButtonAction.Graph -> { /* Handled in UI */ }

            is CalcButtonAction.Differentiate -> {
                diffGridMode = "Multiple"
            }

            is CalcButtonAction.DifferentiateSingle -> {
                diffGridMode = "Single"
            }

            is CalcButtonAction.DifferentiateComplex -> {
                diffGridMode = "Complex"
            }
            is CalcButtonAction.Laplace -> {
                laplaceMode = action.text
            }
            CalcButtonAction.Done -> { /* Handled in UI */ }

            else -> {}
        }
    }

    fun toggleAngleUnit() {
        viewModelScope.launch {
            settingsRepository.setUseRadians(!useRadians)
        }
    }

    fun setFocus(focus: CalculatorFocus) {
        currentFocus = focus
        setOdeConditionFocus(-1)
        if (resultText.isNotEmpty()) resultText = ""
        if (focus == CalculatorFocus.EXPRESSION) {
            cursorIndex = displayText.length
        } else {
            cursorIndex = -1
        }
    }

    fun updateCursorIndex(index: Int) {
        cursorIndex = MathInputHandler.snapCursorToTokenBoundary(displayText, index)
        isShowingResult = false
        if (cursorIndex != -1) {
            currentFocus = CalculatorFocus.EXPRESSION
            setOdeConditionFocus(-1)
        }
    }

    private fun applyEditingAction(action: CalcButtonAction) {
        // 1. ODE boundary condition & Riccati particular solution fields
        if (isOdeParticularFocused) {
            val updated = MathInputHandler.reduce(
                state = InputState(odeParticularSolution, odeParticularSolution.length),
                action = action,
                config = InputConfig.EmptyExpression
            )
            odeParticularSolution = updated.text
            return
        }
        if (isOdeConditionFocused) {
            val current = odeConditions[odeConditionFocusIndex]
            val updated = MathInputHandler.reduce(
                state = InputState(current, current.length),
                action = action,
                config = InputConfig.OdeCondition
            )
            odeConditions[odeConditionFocusIndex] = updated.text
            return
        }

        // 2. Limits target field
        if (calculatorMode == CalculatorMode.LIMITS && currentFocus == CalculatorFocus.TARGET) {
            if (limitType == LimitType.FINITE) {
                val updated = MathInputHandler.reduce(
                    state = InputState(targetText, targetText.length),
                    action = action,
                    config = InputConfig.SignedDecimal
                )
                targetText = updated.text
            }
            return
        }

        // 3. Taylor center (target) and order fields
        if (calculatorMode == CalculatorMode.TAYLOR) {
            when (currentFocus) {
                CalculatorFocus.TARGET -> {
                    val updated = MathInputHandler.reduce(
                        state = InputState(targetText, targetText.length),
                        action = action,
                        config = InputConfig.SignedDecimal
                    )
                    targetText = updated.text
                    return
                }
                CalculatorFocus.ORDER -> {
                    val updated = MathInputHandler.reduce(
                        state = InputState(orderText, orderText.length),
                        action = action,
                        config = InputConfig.UnsignedInteger
                    )
                    orderText = updated.text
                    return
                }
                else -> {}
            }
        }

        // 4. Integration bound fields
        if (calculatorMode == CalculatorMode.INTEGRATE || calculatorMode == CalculatorMode.INTEGRATE_2D) {
            when (currentFocus) {
                CalculatorFocus.INTEG_LOWER -> {
                    lowerLimitText = MathInputHandler.reduce(
                        state = InputState(lowerLimitText, lowerLimitText.length),
                        action = action,
                        config = InputConfig.EmptyExpression
                    ).text
                    return
                }
                CalculatorFocus.INTEG_UPPER -> {
                    upperLimitText = MathInputHandler.reduce(
                        state = InputState(upperLimitText, upperLimitText.length),
                        action = action,
                        config = InputConfig.EmptyExpression
                    ).text
                    return
                }
                CalculatorFocus.INTEG_INNER_LOWER -> {
                    innerLowerLimitText = MathInputHandler.reduce(
                        state = InputState(innerLowerLimitText, innerLowerLimitText.length),
                        action = action,
                        config = InputConfig.EmptyExpression
                    ).text
                    return
                }
                CalculatorFocus.INTEG_INNER_UPPER -> {
                    innerUpperLimitText = MathInputHandler.reduce(
                        state = InputState(innerUpperLimitText, innerUpperLimitText.length),
                        action = action,
                        config = InputConfig.EmptyExpression
                    ).text
                    return
                }
                else -> {}
            }
        }

        // 5. Main expression field
        if (cursorIndex == -1) {
            cursorIndex = displayText.length
            currentFocus = CalculatorFocus.EXPRESSION
            resultText = ""
            isShowingResult = false
        }

        val normalizedAction = if (calculatorMode == CalculatorMode.LAPLACE && action is CalcButtonAction.Variable) {
            val varText = if (laplaceMode == "Reverse") "s" else "t"
            action.copy(text = varText)
        } else {
            action
        }

        val config = InputConfig.Default.copy(
            clearOnNextDigit = isShowingResult && calculatorMode == CalculatorMode.STANDARD
        )
        val state = MathInputHandler.reduce(
            state = InputState(displayText, cursorIndex),
            action = normalizedAction,
            config = config
        )
        displayText = state.text
        cursorIndex = state.cursorIndex
        isShowingResult = false
    }

    private fun hasImaginaryUnit(input: String): Boolean {
        return input.contains("j", ignoreCase = true) || input.contains("i", ignoreCase = true)
    }

    private fun hasEmptyFunctions(input: String): Boolean {
        if (input.isBlank()) return false
        val funcs = listOf(
            "arcsinh", "arccosh", "arctanh", "asinh", "acosh", "atanh",
            "arcsin", "arccos", "arctan", "asin", "acos", "atan",
            "sinh", "cosh", "tanh", "sin", "cos", "tan",
            "log10", "log", "ln", "abs", "sqrt", "√"
        )

        for (func in funcs) {
            var index = 0
            while (index < input.length) {
                val found = input.indexOf(func, index, ignoreCase = true)
                if (found == -1) break

                val isStartValid = found == 0 || !input[found - 1].isLetter()
                if (isStartValid) {
                    var endPos = found + func.length
                    if (endPos < input.length && input[endPos] == '(') {
                        endPos++
                    }

                    var argString = input.substring(endPos)
                    val closeParen = argString.indexOf(')')
                    if (closeParen != -1) {
                        argString = argString.substring(0, closeParen)
                    }

                    val hasOperand = argString.any { ch ->
                        ch.isDigit() || ch in setOf('π', 'e', 'φ', 'j', 'i', 'x', 'y', 'z', 't', 's')
                    } || listOf("pi", "phi", "inf", "infinity").any { argString.contains(it, ignoreCase = true) }

                    if (!hasOperand) {
                        return true
                    }
                }
                index = found + func.length
            }
        }
        return false
    }

    private fun isUnwantedFunctionOutput(res: String): Boolean {
        if (res.isBlank()) return true
        val lower = res.lowercase()
        return lower.contains("sindeg") ||
               lower.contains("cosdeg") ||
               lower.contains("tandeg") ||
               lower.contains("arcsindeg") ||
               lower.contains("arccosdeg") ||
               lower.contains("arctandeg") ||
               lower.contains("sin()") ||
               lower.contains("cos()") ||
               lower.contains("tan()") ||
               lower.contains("asin()") ||
               lower.contains("acos()") ||
               lower.contains("atan()") ||
               lower.contains("sqrt()") ||
               lower.contains("log()") ||
               lower.contains("ln()") ||
               lower.contains("√()")
    }

    private fun computeBasicResult(input: String): String {
        if (hasEmptyFunctions(input)) {
            return ""
        }
        val res = if (useRationalize || hasImaginaryUnit(input)) {
            SymjaUtils.calculateNumerical(input, useRadians, useRationalize, precision)
        } else {
            val numResult = CalcFuncs.calculateExpression(input, useRadians = useRadians)
            if (numResult.isNaN()) {
                SymjaUtils.calculateNumerical(input, useRadians, useRationalize, precision)
            } else {
                CalcFuncs.formatResult(numResult, precision)
            }
        }
        return if (isUnwantedFunctionOutput(res)) "" else res
    }

    private fun updateInstantResult() {
        if (!calculationEnabled || displayText == "0" || displayText.isBlank() ||
            calculatorMode == CalculatorMode.LIMITS ||
            calculatorMode == CalculatorMode.INTEGRATE ||
            calculatorMode == CalculatorMode.INTEGRATE_2D ||
            calculatorMode == CalculatorMode.DIFFERENTIATE ||
            calculatorMode == CalculatorMode.TAYLOR ||
            calculatorMode == CalculatorMode.POLYNOMIALS ||
            calculatorMode == CalculatorMode.LAPLACE ||
            calculatorMode == CalculatorMode.ODE
        ) {
            resultText = ""
            return
        }

        if (!shouldPerformInstantCalculation(displayText)) {
            resultText = ""
            return
        }

        resultText = try {
            val result = computeBasicResult(displayText)
            if (result == "Error") "" else result
        } catch (_: Exception) {
            ""
        }
    }

    private fun shouldPerformInstantCalculation(input: String): Boolean {
        if (hasEmptyFunctions(input)) {
            return false
        }
        val operators = setOf('+', '-', '×', '÷', '*', '/', '^', '%', '(', '√', 'π', 'e', 'φ', 'j', 'i', 'x', 'y')
        val hasScientific = listOf(
            "sin", "cos", "tan", "log", "ln", "asin", "acos", "atan",
            "abs", "sinh", "cosh", "tanh", "asinh", "acosh", "atanh", "sqrt"
        ).any { input.contains(it) }
        return input.any { it in operators } || hasScientific
    }

    private fun calculateResult() {
        if (displayText.isEmpty() || displayText == "0") return

        if (calculatorMode == CalculatorMode.LIMITS) {
            runLimitCalculation()
            return
        }
        if (calculatorMode == CalculatorMode.INTEGRATE) {
            runIntegrationCalculation()
            return
        }
        if (calculatorMode == CalculatorMode.DIFFERENTIATE) {
            runDifferentiateCalculation()
            return
        }
        if (calculatorMode == CalculatorMode.POLYNOMIALS) {
            runPolynomialCalculation()
            return
        }
        if (calculatorMode == CalculatorMode.TAYLOR) {
            runTaylorCalculation()
            return
        }
        if (calculatorMode == CalculatorMode.LAPLACE) {
            runLaplaceCalculation()
            return
        }
        if (calculatorMode == CalculatorMode.ODE) {
            runOdeCalculation()
            return
        }

        stepsList.clear()

        if (resultText.isNotEmpty() && resultText != "Error") {
            displayText = resultText
            resultText = ""
            cursorIndex = displayText.length
            isShowingResult = true
        } else {
            try {
                val result = computeBasicResult(displayText)
                if (result != "Error" && result.isNotEmpty()) {
                    displayText = result
                    resultText = ""
                    cursorIndex = displayText.length
                    isShowingResult = true
                }
            } catch (_: Exception) {
                displayText = "Error"
                resultText = ""
                cursorIndex = displayText.length
                isShowingResult = false
            }
        }
    }

    private fun runLimitCalculation() {
        if (displayText.isBlank() || targetText.isBlank()) return
        stepsList.clear()
        isCalculating = true
        viewModelScope.launch {
            try {
                val res = LimitsEngine.calculateLimit(displayText, targetText, useRationalize)
                lastExpression = displayText
                resultText = res
                cursorIndex = -1
                isShowingResult = true
            } catch (e: Exception) {
                resultText = "Error"
                isShowingResult = false
            } finally {
                isCalculating = false
            }
        }
    }

    private fun runIntegrationCalculation() {
        if (displayText.isEmpty() || displayText == "0") return

        stepsList.clear()
        isCalculating = true
        viewModelScope.launch {
            try {
                when (integType) {
                    IntegralType.DOUBLE -> {
                        val res = IntegrationEngine.integrateDoubleIndefinite(
                            displayText = displayText,
                            axis = integrationAxis,
                            useRadians = useRadians,
                            useRationalize = useRationalize,
                            useSimplify = useSimplify
                        )
                        if (res.isNotEmpty()) {
                            resultText = res
                        }
                    }
                    IntegralType.NDOUBLE -> {
                        resultText = IntegrationEngine.integrateDoubleDefinite(
                            displayText = displayText,
                            lowerLimitText = lowerLimitText,
                            upperLimitText = upperLimitText,
                            innerLowerLimitText = innerLowerLimitText,
                            innerUpperLimitText = innerUpperLimitText,
                            axis = integrationAxis,
                            useRadians = useRadians,
                            useRationalize = useRationalize,
                            useSimplify = useSimplify,
                            precision = precision
                        )
                    }
                    IntegralType.INDEFINITE -> {
                        if (showSteps) {
                            isCalculatingSteps = true
                            try {
                                val resultAndSteps = IntegrationEngine.integrateIndefiniteWithSteps(displayText, showSteps)
                                if (resultAndSteps != null) {
                                    val (result, steps) = resultAndSteps
                                    if (result.isNotEmpty()) {
                                        resultText = result
                                        if (steps.isNotEmpty()) {
                                            stepsList.addAll(steps)
                                            showStepsSheet = true
                                        }
                                    }
                                } else {
                                    val res = IntegrationEngine.integrateIndefinite(displayText, useRationalize, useSimplify)
                                    if (res.isNotEmpty()) {
                                        resultText = res
                                    }
                                }
                            } finally {
                                isCalculatingSteps = false
                            }
                        } else {
                            val res = IntegrationEngine.integrateIndefinite(displayText, useRationalize, useSimplify)
                            if (res.isNotEmpty()) {
                                resultText = res
                            }
                        }
                    }
                    else -> {
                        resultText = IntegrationEngine.integrateStandard(
                            displayText = displayText,
                            lowerLimitText = lowerLimitText,
                            upperLimitText = upperLimitText,
                            useRadians = useRadians,
                            useRationalize = useRationalize,
                            useSimplify = useSimplify,
                            precision = precision,
                            integType = integType
                        )
                    }
                }
            } catch (e: Exception) {
                resultText = "Calculation Error"
            } finally {
                isCalculating = false
            }
        }
    }

    private fun runDifferentiateCalculation() {
        if (displayText.isEmpty() || displayText == "0") return
        stepsList.clear()

        if (showSteps) {
            viewModelScope.launch {
                isCalculatingSteps = true
                showStepsSheet = true
                try {
                    val (result, steps) = DifferentiationEngine.differentiateWithSteps(displayText, showSteps)
                    if (result.isNotEmpty()) {
                        resultText = result
                        if (steps.isNotEmpty()) {
                            stepsList.addAll(steps)
                            showStepsSheet = true
                        }
                    }
                    isShowingResult = true
                } catch (e: Exception) {
                    resultText = "Error"
                } finally {
                    isCalculatingSteps = false
                }
            }
        } else {
            isCalculating = true
            viewModelScope.launch {
                try {
                    val (res, analysis) = DifferentiationEngine.differentiateWithAnalysis(
                        displayText,
                        diffGridMode,
                        useRationalize
                    )
                    analysisResult = analysis
                    if (res.isNotEmpty()) {
                        resultText = res
                    }
                    isShowingResult = true
                } catch (e: Exception) {
                    resultText = "Error"
                } finally {
                    isCalculating = false
                }
            }
        }
    }

    fun runFullAnalysis() {
        if (displayText.isEmpty() || displayText == "0") return
        isCalculating = true
        viewModelScope.launch {
            try {
                analysisResult = DifferentiationEngine.fullAnalysis(displayText, diffGridMode)
            } catch (_: Exception) {
            } finally {
                isCalculating = false
            }
        }
    }

    private fun runPolynomialCalculation() {
        if (displayText.isEmpty() || displayText == "0") return
        isCalculating = true
        viewModelScope.launch {
            try {
                polynomialResult = PolynomialEngine.analyzePolynomial(displayText, useRationalize)
                isShowingResult = true
            } catch (_: Exception) {
            } finally {
                isCalculating = false
            }
        }
    }

    private fun runOdeCalculation() {
        if (displayText.isEmpty() || displayText == "0") return
        isCalculating = true
        viewModelScope.launch {
            try {
                bdeResult = OdeEngine.solveOde(displayText, odeConditions, odeParticularSolution)
                isShowingResult = true
            } catch (_: Exception) {
            } finally {
                isCalculating = false
            }
        }
    }

    private fun runTaylorCalculation() {
        if (displayText.isBlank()) return
        stepsList.clear()
        isCalculating = true
        viewModelScope.launch {
            try {
                val res = TaylorEngine.calculateTaylor(displayText, targetText, orderText)
                if (res != "Error" && res.isNotEmpty()) {
                    resultText = res
                    isShowingResult = true
                }
            } catch (e: Exception) {
                resultText = "Error"
            } finally {
                isCalculating = false
            }
        }
    }

    private fun runLaplaceCalculation() {
        if (displayText.isBlank() || displayText == "0") return
        stepsList.clear()
        isCalculating = true
        viewModelScope.launch {
            try {
                val res = LaplaceEngine.calculateLaplace(displayText, laplaceMode, useRationalize)
                lastExpression = displayText
                resultText = res
                cursorIndex = -1
                isShowingResult = true
            } catch (e: Exception) {
                resultText = "Error"
                isShowingResult = false
            } finally {
                isCalculating = false
            }
        }
    }

    private fun clearAll() {
        if ((calculatorMode == CalculatorMode.LIMITS || calculatorMode == CalculatorMode.POLYNOMIALS ||
                    calculatorMode == CalculatorMode.TAYLOR || calculatorMode == CalculatorMode.LAPLACE ||
                    calculatorMode == CalculatorMode.ODE) && isShowingResult) {
            resultText = ""
            isShowingResult = false
            polynomialResult = null
            clearOdeState()
            cursorIndex = displayText.length
            return
        }

        displayText = "0"
        cursorIndex = 1
        resultText = ""
        analysisResult = null
        polynomialResult = null
        clearOdeState()
        targetText = if (calculatorMode == CalculatorMode.LIMITS && limitType == LimitType.INFINITE) "∞" else ""
        lowerLimitText = ""
        upperLimitText = ""
        innerLowerLimitText = ""
        innerUpperLimitText = ""
        orderText = "5"
        isShowingResult = false

        GraphGenerator.clearCache()
        if (autoClearCache) {
            StorageUtils.clearAppCache(getApplication())
        }
    }

    private fun switchLimitMode(type: LimitType) {
        limitType = type
        targetText = if (type == LimitType.INFINITE) "∞" else ""
        if (type == LimitType.FINITE) {
            currentFocus = CalculatorFocus.TARGET
        }
        resultText = ""
    }

    private fun switchIntegMode(type: IntegralType) {
        integType = type
        if (type == IntegralType.DEFINITE || type == IntegralType.NDOUBLE) {
            currentFocus = CalculatorFocus.INTEG_LOWER
        } else {
            currentFocus = CalculatorFocus.EXPRESSION
        }
        lowerLimitText = ""
        upperLimitText = ""
        innerLowerLimitText = ""
        innerUpperLimitText = ""
        resultText = ""
    }

    init {
        viewModelScope.launch {
            settingsRepository.useRadiansFlow.collectLatest {
                useRadians = it
                updateInstantResult()
            }
        }
        viewModelScope.launch {
            settingsRepository.precisionFlow.collectLatest {
                precision = it
                updateInstantResult()
            }
        }
        viewModelScope.launch {
            settingsRepository.showStepsFlow.collectLatest {
                showSteps = it
            }
        }
        viewModelScope.launch {
            settingsRepository.autoClearCacheFlow.collectLatest {
                autoClearCache = it
            }
        }
        viewModelScope.launch {
            settingsRepository.useRationalizeFlow.collectLatest {
                useRationalize = it
                updateInstantResult()
            }
        }
        viewModelScope.launch {
            settingsRepository.useSimplifyFlow.collectLatest {
                useSimplify = it
                updateInstantResult()
            }
        }
    }
}
