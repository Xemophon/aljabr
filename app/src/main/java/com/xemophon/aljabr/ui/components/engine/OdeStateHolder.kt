package com.xemophon.aljabr.ui.components.engine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.xemophon.aljabr.modules.algebra.bde.BDEResult

/**
 * Focus sentinel values for [OdeStateHolder.odeConditionFocusIndex]:
 * - `-1`: main ODE expression
 * - `-2`: optional Riccati particular solution y₁(x)
 * - `>= 0`: index into [odeConditions]
 */
object OdeFocus {
    const val MAIN = -1
    const val PARTICULAR_SOLUTION = -2
}

interface OdeStateHolder {
    var bdeResult: BDEResult?
    val odeConditions: SnapshotStateList<String>
    var odeParticularSolution: String
    var odeConditionFocusIndex: Int

    fun isOdeConditionFocused(calculatorMode: CalculatorMode): Boolean
    fun isOdeParticularFocused(calculatorMode: CalculatorMode): Boolean
    fun setOdeConditionFocus(index: Int)
    fun addOdeCondition()
    fun removeOdeCondition(index: Int)
    fun clearOdeState()
}

class DefaultOdeStateHolder : OdeStateHolder {
    override var bdeResult by mutableStateOf<BDEResult?>(null)
    override val odeConditions = mutableStateListOf<String>()
    override var odeParticularSolution by mutableStateOf("")
    override var odeConditionFocusIndex by mutableIntStateOf(OdeFocus.MAIN)

    override fun isOdeConditionFocused(calculatorMode: CalculatorMode): Boolean {
        return (calculatorMode == CalculatorMode.ODE) &&
            (odeConditionFocusIndex >= 0) &&
            (odeConditionFocusIndex in odeConditions.indices)
    }

    override fun isOdeParticularFocused(calculatorMode: CalculatorMode): Boolean {
        return (calculatorMode == CalculatorMode.ODE) &&
            (odeConditionFocusIndex == OdeFocus.PARTICULAR_SOLUTION)
    }

    override fun setOdeConditionFocus(index: Int) {
        odeConditionFocusIndex = index
    }

    override fun addOdeCondition() {
        odeConditions.add("")
        odeConditionFocusIndex = odeConditions.size - 1
    }

    override fun removeOdeCondition(index: Int) {
        if (index in odeConditions.indices) {
            odeConditions.removeAt(index)
            if (odeConditionFocusIndex == index) {
                odeConditionFocusIndex = OdeFocus.MAIN
            } else if (odeConditionFocusIndex > index) {
                odeConditionFocusIndex -= 1
            }
        }
    }

    override fun clearOdeState() {
        bdeResult = null
        odeConditions.clear()
        odeParticularSolution = ""
        odeConditionFocusIndex = OdeFocus.MAIN
    }
}
