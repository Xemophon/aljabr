package com.xemophon.aljabr.modules.calculus.laplace

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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

enum class LaplaceCalcMode(val title: String) {
    DIRECT("ℒ Direct"),
    INVERSE("ℒ⁻¹ Inverse"),
    CAUCHY_ODE("Cauchy ODE"),
    VOLTERRA("Volterra")
}

enum class LaplaceFocus {
    NONE,
    EXPR,
    ODE_EQ,
    ODE_Y0,
    ODE_DY0,
    ODE_D2Y0,
    VOLTERRA_A,
    VOLTERRA_B,
    VOLTERRA_KERNEL,
    VOLTERRA_RHS
}

class LaplaceViewModel : ViewModel() {

    var mode by mutableStateOf(LaplaceCalcMode.DIRECT)
        private set

    var currentFocus by mutableStateOf(LaplaceFocus.EXPR)
        private set

    var cursorIndex by mutableIntStateOf(0)
        private set

    // Direct / Inverse transform fields
    var directExpr by mutableStateOf("")
        private set
    var inverseExpr by mutableStateOf("")
        private set
    var transformResult by mutableStateOf("")
        private set

    // Cauchy ODE via Laplace (PDF §6.1)
    var odeEquation by mutableStateOf("y'' + 3*y' + 2*y = e^(-t)")
        private set
    var odeY0 by mutableStateOf("0")
        private set
    var odeDy0 by mutableStateOf("1")
        private set
    var odeD2y0 by mutableStateOf("0")
        private set
    var odeResult by mutableStateOf<OperationalOdeResult?>(null)
        private set

    // Volterra convolution integral equation (PDF §6.2)
    var volterraA by mutableStateOf("1")
        private set
    var volterraB by mutableStateOf("1")
        private set
    var volterraKernel by mutableStateOf("e^t")
        private set
    var volterraRhs by mutableStateOf("1")
        private set
    var volterraResult by mutableStateOf<VolterraResult?>(null)
        private set

    var isCalculating by mutableStateOf(false)
        private set

    fun selectMode(newMode: LaplaceCalcMode) {
        mode = newMode
        transformResult = ""
        odeResult = null
        volterraResult = null
        currentFocus = when (newMode) {
            LaplaceCalcMode.DIRECT, LaplaceCalcMode.INVERSE -> LaplaceFocus.EXPR
            LaplaceCalcMode.CAUCHY_ODE, LaplaceCalcMode.VOLTERRA -> LaplaceFocus.NONE
        }
        cursorIndex = getActiveText().length
    }

    fun setFocus(focus: LaplaceFocus) {
        currentFocus = focus
        if (mode == LaplaceCalcMode.DIRECT || mode == LaplaceCalcMode.INVERSE) {
            transformResult = ""
        }
        cursorIndex = getActiveText().length
    }

    fun dismissOverlay() {
        if (mode == LaplaceCalcMode.CAUCHY_ODE || mode == LaplaceCalcMode.VOLTERRA) {
            currentFocus = LaplaceFocus.NONE
            cursorIndex = -1
        }
    }

    fun updateCursorIndex(index: Int) {
        cursorIndex = index.coerceIn(0, getActiveText().length)
    }

    fun getOverlayTargets(): List<LaplaceFocus> {
        return when (mode) {
            LaplaceCalcMode.CAUCHY_ODE -> listOf(
                LaplaceFocus.ODE_EQ,
                LaplaceFocus.ODE_Y0,
                LaplaceFocus.ODE_DY0,
                LaplaceFocus.ODE_D2Y0
            )
            LaplaceCalcMode.VOLTERRA -> listOf(
                LaplaceFocus.VOLTERRA_A,
                LaplaceFocus.VOLTERRA_B,
                LaplaceFocus.VOLTERRA_KERNEL,
                LaplaceFocus.VOLTERRA_RHS
            )
            else -> emptyList()
        }
    }

    fun nextFocus() {
        val list = getOverlayTargets()
        if (list.isEmpty()) return
        val idx = list.indexOf(currentFocus)
        setFocus(list[if (idx == -1) 0 else (idx + 1) % list.size])
    }

    fun prevFocus() {
        val list = getOverlayTargets()
        if (list.isEmpty()) return
        val idx = list.indexOf(currentFocus)
        setFocus(list[if (idx <= 0) list.lastIndex else idx - 1])
    }

    fun getFocusedTitle(): String = when (currentFocus) {
        LaplaceFocus.EXPR -> if (mode == LaplaceCalcMode.INVERSE) "F(p)" else "f(t)"
        LaplaceFocus.ODE_EQ -> "ODE Equation in y, y', y'', y'''"
        LaplaceFocus.ODE_Y0 -> "y(0)"
        LaplaceFocus.ODE_DY0 -> "y'(0)"
        LaplaceFocus.ODE_D2Y0 -> "y''(0)"
        LaplaceFocus.VOLTERRA_A -> "Coefficient a"
        LaplaceFocus.VOLTERRA_B -> "Coefficient b"
        LaplaceFocus.VOLTERRA_KERNEL -> "Kernel k(t)  [for k(t - τ)]"
        LaplaceFocus.VOLTERRA_RHS -> "Right-Hand Side f(t)"
        LaplaceFocus.NONE -> ""
    }

    fun getFocusedPlaceholder(): String = when (currentFocus) {
        LaplaceFocus.EXPR -> if (mode == LaplaceCalcMode.INVERSE) "1/(p - 2)" else "t^2 * e^(-t)"
        LaplaceFocus.ODE_EQ -> "y'' + 3*y' + 2*y = e^(-t)"
        LaplaceFocus.ODE_Y0 -> "0"
        LaplaceFocus.ODE_DY0 -> "0"
        LaplaceFocus.ODE_D2Y0 -> "0"
        LaplaceFocus.VOLTERRA_A -> "1"
        LaplaceFocus.VOLTERRA_B -> "1"
        LaplaceFocus.VOLTERRA_KERNEL -> "e^t"
        LaplaceFocus.VOLTERRA_RHS -> "1"
        LaplaceFocus.NONE -> ""
    }

    fun getActiveText(): String = when (currentFocus) {
        LaplaceFocus.EXPR -> if (mode == LaplaceCalcMode.INVERSE) inverseExpr else directExpr
        LaplaceFocus.ODE_EQ -> odeEquation
        LaplaceFocus.ODE_Y0 -> odeY0
        LaplaceFocus.ODE_DY0 -> odeDy0
        LaplaceFocus.ODE_D2Y0 -> odeD2y0
        LaplaceFocus.VOLTERRA_A -> volterraA
        LaplaceFocus.VOLTERRA_B -> volterraB
        LaplaceFocus.VOLTERRA_KERNEL -> volterraKernel
        LaplaceFocus.VOLTERRA_RHS -> volterraRhs
        LaplaceFocus.NONE -> ""
    }

    private fun updateActiveText(newText: String, newCursor: Int) {
        when (currentFocus) {
            LaplaceFocus.EXPR -> if (mode == LaplaceCalcMode.INVERSE) inverseExpr = newText else directExpr = newText
            LaplaceFocus.ODE_EQ -> odeEquation = newText
            LaplaceFocus.ODE_Y0 -> odeY0 = newText
            LaplaceFocus.ODE_DY0 -> odeDy0 = newText
            LaplaceFocus.ODE_D2Y0 -> odeD2y0 = newText
            LaplaceFocus.VOLTERRA_A -> volterraA = newText
            LaplaceFocus.VOLTERRA_B -> volterraB = newText
            LaplaceFocus.VOLTERRA_KERNEL -> volterraKernel = newText
            LaplaceFocus.VOLTERRA_RHS -> volterraRhs = newText
            LaplaceFocus.NONE -> {}
        }
        cursorIndex = newCursor
    }

    fun handleAction(action: CalcButtonAction) {
        when (action) {
            is CalcButtonAction.Laplace -> {
                selectMode(if (action.text == "Reverse") LaplaceCalcMode.INVERSE else LaplaceCalcMode.DIRECT)
            }
            is CalcButtonAction.Clear -> {
                if (transformResult.isNotEmpty()) {
                    transformResult = ""
                    cursorIndex = getActiveText().length
                } else {
                    updateActiveText("", 0)
                }
            }
            is CalcButtonAction.Done -> dismissOverlay()
            is CalcButtonAction.Calculate -> compute()
            is CalcButtonAction.Backspace,
            is CalcButtonAction.Symbol,
            is CalcButtonAction.Scientific,
            is CalcButtonAction.Constant,
            is CalcButtonAction.Variable,
            is CalcButtonAction.Misc -> {
                if (mode == LaplaceCalcMode.DIRECT || mode == LaplaceCalcMode.INVERSE) {
                    transformResult = ""
                    if (currentFocus == LaplaceFocus.NONE) currentFocus = LaplaceFocus.EXPR
                }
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

    fun clearAll() {
        when (mode) {
            LaplaceCalcMode.DIRECT -> {
                directExpr = ""
                transformResult = ""
                cursorIndex = 0
            }
            LaplaceCalcMode.INVERSE -> {
                inverseExpr = ""
                transformResult = ""
                cursorIndex = 0
            }
            LaplaceCalcMode.CAUCHY_ODE -> {
                odeEquation = ""
                odeY0 = "0"
                odeDy0 = "0"
                odeD2y0 = "0"
                odeResult = null
                dismissOverlay()
            }
            LaplaceCalcMode.VOLTERRA -> {
                volterraA = "1"
                volterraB = "1"
                volterraKernel = ""
                volterraRhs = ""
                volterraResult = null
                dismissOverlay()
            }
        }
    }

    fun clearReport() {
        odeResult = null
        volterraResult = null
        transformResult = ""
    }

    fun compute() {
        dismissOverlay()
        viewModelScope.launch {
            isCalculating = true
            try {
                when (mode) {
                    LaplaceCalcMode.DIRECT -> {
                        if (directExpr.isNotBlank()) {
                            transformResult = withContext(Dispatchers.Default) {
                                LaplaceFunc.calculateLaplace(directExpr, isInverse = false)
                            }
                            cursorIndex = -1
                        }
                    }
                    LaplaceCalcMode.INVERSE -> {
                        if (inverseExpr.isNotBlank()) {
                            transformResult = withContext(Dispatchers.Default) {
                                LaplaceFunc.calculateLaplace(inverseExpr, isInverse = true)
                            }
                            cursorIndex = -1
                        }
                    }
                    LaplaceCalcMode.CAUCHY_ODE -> {
                        odeResult = withContext(Dispatchers.Default) {
                            LaplaceFunc.solveCauchyOdeOperational(odeEquation, odeY0, odeDy0, odeD2y0)
                        }
                    }
                    LaplaceCalcMode.VOLTERRA -> {
                        volterraResult = withContext(Dispatchers.Default) {
                            LaplaceFunc.solveVolterraDetailed(volterraA, volterraB, volterraKernel, volterraRhs)
                        }
                    }
                }
            } finally {
                isCalculating = false
            }
        }
    }
}
