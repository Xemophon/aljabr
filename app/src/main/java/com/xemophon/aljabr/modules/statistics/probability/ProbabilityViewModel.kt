package com.xemophon.aljabr.modules.statistics.probability

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xemophon.aljabr.ui.components.buttons.CalcButtonAction
import com.xemophon.aljabr.ui.components.input.InputConfig
import com.xemophon.aljabr.ui.components.input.InputState
import com.xemophon.aljabr.ui.components.input.MathInputHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ProbabilityMode(val title: String) {
    BASIC("Classical & Cond."),
    TOTAL_BAYES("Total & Bayes"),
    DISCRETE_RV("Discrete RV")
}

enum class BasicProbSubMode(val title: String) {
    CLASSICAL("Classical m/n"),
    CONDITIONAL("Conditional P(A|B)")
}

enum class ProbFocus {
    NONE,
    CLASSICAL_M,
    CLASSICAL_N,
    COND_P_INTERSECT,
    COND_P_B,
    COND_P_A,
    HYPO_P_H,
    HYPO_P_A_GIVEN_H,
    DRV_X,
    DRV_P,
    DRV_INTERVAL_A,
    DRV_INTERVAL_B
}

data class EditablePair(
    val first: String = "",
    val second: String = ""
)

class ProbabilityViewModel : ViewModel() {

    var mode by mutableStateOf(ProbabilityMode.DISCRETE_RV)
        private set

    var basicSubMode by mutableStateOf(BasicProbSubMode.CLASSICAL)
        private set

    var currentFocus by mutableStateOf(ProbFocus.NONE)
        private set

    var focusedRowIndex by mutableIntStateOf(-1)
        private set

    var cursorIndex by mutableIntStateOf(-1)
        private set

    // §1.1 Classical & Conditional
    var mText by mutableStateOf("3")
        private set
    var nText by mutableStateOf("8")
        private set
    var pIntersectionText by mutableStateOf("0.15")
        private set
    var pBText by mutableStateOf("0.5")
        private set
    var pAText by mutableStateOf("0.3")
        private set

    // §1.1 Total Probability & Bayes hypotheses: (P(H_i), P(A|H_i))
    val hypotheses = mutableStateListOf(
        EditablePair("0.5", "0.02"),
        EditablePair("0.3", "0.03"),
        EditablePair("0.2", "0.05")
    )

    // §1.2 Discrete Random Variable table: (x_i, p_i) — supports unknown parameter 'a'!
    val drvRows = mutableStateListOf(
        EditablePair("-1", "0.2"),
        EditablePair("0", "a"),
        EditablePair("2", "2*a"),
        EditablePair("4", "0.2")
    )
    var intervalLowerText by mutableStateOf("0")
        private set
    var intervalUpperText by mutableStateOf("4")
        private set
    var lowerInclusive by mutableStateOf(true)
        private set
    var upperInclusive by mutableStateOf(false)
        private set

    // Results
    var classicalResult by mutableStateOf<ClassicalProbResult?>(null)
        private set
    var conditionalResult by mutableStateOf<ConditionalProbResult?>(null)
        private set
    var totalBayesResult by mutableStateOf<TotalBayesResult?>(null)
        private set
    var drvResult by mutableStateOf<DiscreteRvResult?>(null)
        private set

    var isCalculating by mutableStateOf(false)
        private set

    val hasAnyResult: Boolean
        get() = classicalResult != null || conditionalResult != null || totalBayesResult != null || drvResult != null

    fun selectMode(newMode: ProbabilityMode) {
        mode = newMode
        clearResult()
        dismissFocus()
    }

    fun selectBasicSubMode(sub: BasicProbSubMode) {
        basicSubMode = sub
        clearResult()
        dismissFocus()
    }

    fun toggleLowerInclusive() {
        lowerInclusive = !lowerInclusive
    }

    fun toggleUpperInclusive() {
        upperInclusive = !upperInclusive
    }

    fun addHypothesis() {
        hypotheses.add(EditablePair("", ""))
    }

    fun removeHypothesis(index: Int) {
        if (hypotheses.size > 1 && index in hypotheses.indices) {
            hypotheses.removeAt(index)
            if (focusedRowIndex == index) dismissFocus()
            else if (focusedRowIndex > index) focusedRowIndex--
        }
    }

    fun addDrvRow() {
        drvRows.add(EditablePair("", ""))
    }

    fun removeDrvRow(index: Int) {
        if (drvRows.size > 1 && index in drvRows.indices) {
            drvRows.removeAt(index)
            if (focusedRowIndex == index) dismissFocus()
            else if (focusedRowIndex > index) focusedRowIndex--
        }
    }

    fun setFocus(focus: ProbFocus, rowIdx: Int = -1) {
        currentFocus = focus
        focusedRowIndex = rowIdx
        cursorIndex = getActiveText().length
    }

    fun dismissFocus() {
        currentFocus = ProbFocus.NONE
        focusedRowIndex = -1
        cursorIndex = -1
    }

    fun updateCursorIndex(index: Int) {
        cursorIndex = index.coerceIn(0, getActiveText().length)
    }

    private fun getFocusTargets(): List<Pair<ProbFocus, Int>> {
        return when (mode) {
            ProbabilityMode.BASIC -> when (basicSubMode) {
                BasicProbSubMode.CLASSICAL -> listOf(ProbFocus.CLASSICAL_M to -1, ProbFocus.CLASSICAL_N to -1)
                BasicProbSubMode.CONDITIONAL -> listOf(
                    ProbFocus.COND_P_INTERSECT to -1,
                    ProbFocus.COND_P_B to -1,
                    ProbFocus.COND_P_A to -1
                )
            }
            ProbabilityMode.TOTAL_BAYES -> buildList {
                hypotheses.indices.forEach { i ->
                    add(ProbFocus.HYPO_P_H to i)
                    add(ProbFocus.HYPO_P_A_GIVEN_H to i)
                }
            }
            ProbabilityMode.DISCRETE_RV -> buildList {
                drvRows.indices.forEach { i ->
                    add(ProbFocus.DRV_X to i)
                    add(ProbFocus.DRV_P to i)
                }
                add(ProbFocus.DRV_INTERVAL_A to -1)
                add(ProbFocus.DRV_INTERVAL_B to -1)
            }
        }
    }

    fun nextFocus() {
        val list = getFocusTargets()
        if (list.isEmpty()) return
        val idx = list.indexOf(currentFocus to focusedRowIndex)
        val next = list[if (idx == -1) 0 else (idx + 1) % list.size]
        setFocus(next.first, next.second)
    }

    fun prevFocus() {
        val list = getFocusTargets()
        if (list.isEmpty()) return
        val idx = list.indexOf(currentFocus to focusedRowIndex)
        val prev = list[if (idx <= 0) list.lastIndex else idx - 1]
        setFocus(prev.first, prev.second)
    }

    fun getFocusedTitle(): String = when (currentFocus) {
        ProbFocus.CLASSICAL_M -> "Favorable cases m"
        ProbFocus.CLASSICAL_N -> "Total cases n"
        ProbFocus.COND_P_INTERSECT -> "P(A ∩ B)"
        ProbFocus.COND_P_B -> "P(B)"
        ProbFocus.COND_P_A -> "P(A) (optional — for independence)"
        ProbFocus.HYPO_P_H -> "P(H${focusedRowIndex + 1})"
        ProbFocus.HYPO_P_A_GIVEN_H -> "P(A | H${focusedRowIndex + 1})"
        ProbFocus.DRV_X -> "Value x${focusedRowIndex + 1}"
        ProbFocus.DRV_P -> "Probability p${focusedRowIndex + 1} (may use parameter a)"
        ProbFocus.DRV_INTERVAL_A -> "Interval Lower Bound"
        ProbFocus.DRV_INTERVAL_B -> "Interval Upper Bound"
        ProbFocus.NONE -> ""
    }

    fun getFocusedPlaceholder(): String = when (currentFocus) {
        ProbFocus.CLASSICAL_M -> "3"
        ProbFocus.CLASSICAL_N -> "8"
        ProbFocus.COND_P_INTERSECT -> "0.15"
        ProbFocus.COND_P_B -> "0.5"
        ProbFocus.COND_P_A -> "optional"
        ProbFocus.HYPO_P_H -> "0.5 or 1/2"
        ProbFocus.HYPO_P_A_GIVEN_H -> "0.02"
        ProbFocus.DRV_X -> "0"
        ProbFocus.DRV_P -> "0.2 or 2*a"
        ProbFocus.DRV_INTERVAL_A -> "optional"
        ProbFocus.DRV_INTERVAL_B -> "optional"
        ProbFocus.NONE -> ""
    }

    fun getActiveText(): String = when (currentFocus) {
        ProbFocus.CLASSICAL_M -> mText
        ProbFocus.CLASSICAL_N -> nText
        ProbFocus.COND_P_INTERSECT -> pIntersectionText
        ProbFocus.COND_P_B -> pBText
        ProbFocus.COND_P_A -> pAText
        ProbFocus.HYPO_P_H -> hypotheses.getOrNull(focusedRowIndex)?.first ?: ""
        ProbFocus.HYPO_P_A_GIVEN_H -> hypotheses.getOrNull(focusedRowIndex)?.second ?: ""
        ProbFocus.DRV_X -> drvRows.getOrNull(focusedRowIndex)?.first ?: ""
        ProbFocus.DRV_P -> drvRows.getOrNull(focusedRowIndex)?.second ?: ""
        ProbFocus.DRV_INTERVAL_A -> intervalLowerText
        ProbFocus.DRV_INTERVAL_B -> intervalUpperText
        ProbFocus.NONE -> ""
    }

    private fun updateActiveText(newText: String, newCursor: Int) {
        when (currentFocus) {
            ProbFocus.CLASSICAL_M -> mText = newText
            ProbFocus.CLASSICAL_N -> nText = newText
            ProbFocus.COND_P_INTERSECT -> pIntersectionText = newText
            ProbFocus.COND_P_B -> pBText = newText
            ProbFocus.COND_P_A -> pAText = newText
            ProbFocus.HYPO_P_H -> if (focusedRowIndex in hypotheses.indices) {
                hypotheses[focusedRowIndex] = hypotheses[focusedRowIndex].copy(first = newText)
            }
            ProbFocus.HYPO_P_A_GIVEN_H -> if (focusedRowIndex in hypotheses.indices) {
                hypotheses[focusedRowIndex] = hypotheses[focusedRowIndex].copy(second = newText)
            }
            ProbFocus.DRV_X -> if (focusedRowIndex in drvRows.indices) {
                drvRows[focusedRowIndex] = drvRows[focusedRowIndex].copy(first = newText)
            }
            ProbFocus.DRV_P -> if (focusedRowIndex in drvRows.indices) {
                drvRows[focusedRowIndex] = drvRows[focusedRowIndex].copy(second = newText)
            }
            ProbFocus.DRV_INTERVAL_A -> intervalLowerText = newText
            ProbFocus.DRV_INTERVAL_B -> intervalUpperText = newText
            ProbFocus.NONE -> {}
        }
        cursorIndex = newCursor
    }

    fun handleAction(action: CalcButtonAction) {
        when (action) {
            is CalcButtonAction.Clear -> updateActiveText("", 0)
            is CalcButtonAction.Done -> dismissFocus()
            is CalcButtonAction.Calculate -> compute()
            is CalcButtonAction.Backspace,
            is CalcButtonAction.Symbol,
            is CalcButtonAction.Variable,
            is CalcButtonAction.Constant,
            is CalcButtonAction.Scientific -> {
                val current = getActiveText()
                val safeCursor = if (cursorIndex < 0) current.length else cursorIndex
                val state = MathInputHandler.reduce(
                    state = InputState(current, safeCursor),
                    action = action,
                    config = InputConfig.EmptyExpression
                )
                updateActiveText(state.text, state.cursorIndex)
            }
            else -> {}
        }
    }

    fun clearResult() {
        classicalResult = null
        conditionalResult = null
        totalBayesResult = null
        drvResult = null
    }

    fun clearInputs() {
        when (mode) {
            ProbabilityMode.BASIC -> {
                mText = ""
                nText = ""
                pIntersectionText = ""
                pBText = ""
                pAText = ""
            }
            ProbabilityMode.TOTAL_BAYES -> {
                hypotheses.clear()
                hypotheses.add(EditablePair("", ""))
                hypotheses.add(EditablePair("", ""))
            }
            ProbabilityMode.DISCRETE_RV -> {
                drvRows.clear()
                drvRows.add(EditablePair("", ""))
                drvRows.add(EditablePair("", ""))
                intervalLowerText = ""
                intervalUpperText = ""
            }
        }
        clearResult()
        dismissFocus()
    }

    fun compute() {
        dismissFocus()
        val hypoSnapshot = hypotheses.map { it.first to it.second }
        val drvSnapshot = drvRows.map { it.first to it.second }
        viewModelScope.launch {
            isCalculating = true
            try {
                when (mode) {
                    ProbabilityMode.BASIC -> when (basicSubMode) {
                        BasicProbSubMode.CLASSICAL -> {
                            classicalResult = withContext(Dispatchers.Default) {
                                ProbabilityFunc.calculateClassical(mText, nText)
                            }
                        }
                        BasicProbSubMode.CONDITIONAL -> {
                            conditionalResult = withContext(Dispatchers.Default) {
                                ProbabilityFunc.calculateConditional(pIntersectionText, pBText, pAText)
                            }
                        }
                    }
                    ProbabilityMode.TOTAL_BAYES -> {
                        totalBayesResult = withContext(Dispatchers.Default) {
                            ProbabilityFunc.calculateTotalAndBayes(hypoSnapshot)
                        }
                    }
                    ProbabilityMode.DISCRETE_RV -> {
                        drvResult = withContext(Dispatchers.Default) {
                            ProbabilityFunc.analyzeDiscreteRV(
                                entries = drvSnapshot,
                                intervalLower = intervalLowerText,
                                intervalUpper = intervalUpperText,
                                lowerInclusive = lowerInclusive,
                                upperInclusive = upperInclusive
                            )
                        }
                    }
                }
            } finally {
                isCalculating = false
            }
        }
    }
}
