package com.xemophon.aljabr.modules.calculus.integrate.geometric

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

enum class GeoIntegFocus {
    NONE,
    F_XY,
    P_XY,
    Q_XY,
    F_Z,
    EXPLICIT_G,
    PARAM_X,
    PARAM_Y,
    PARAM_Z,
    LOWER_BOUND,
    UPPER_BOUND,
    COMPLEX_Z0,
    COMPLEX_Z1,
    RADIUS_R,
    CENTER_X0,
    CENTER_Y0,
    ELLIPSE_A,
    ELLIPSE_B,
    VERTEX_X,
    VERTEX_Y
}

class GeoIntegViewModel : ViewModel() {
    var mode by mutableStateOf(GeoIntegMode.LINE_1)
        private set

    var line1CurveType by mutableStateOf(Line1CurveType.PARAMETRIC)
        private set

    var line2Method by mutableStateOf(Line2Method.PARAMETRIC)
        private set

    var greenContourType by mutableStateOf(GreenContourType.CIRCLE)
        private set

    var complexMethod by mutableStateOf(ComplexIntegralMethod.CAUCHY_CIRCLE)
        private set

    var currentFocus by mutableStateOf(GeoIntegFocus.NONE)
        private set

    var focusedVertexIndex by mutableIntStateOf(-1)
        private set

    // Integrands
    var fXYText by mutableStateOf("x^2 + y^2")
        private set
    var pXYText by mutableStateOf("-y")
        private set
    var qXYText by mutableStateOf("x")
        private set
    var fZText by mutableStateOf("e^z / (z - 1)^2")
        private set

    // Curve definitions
    var explicitGText by mutableStateOf("x^2")
        private set
    var paramXText by mutableStateOf("cos(t)")
        private set
    var paramYText by mutableStateOf("sin(t)")
        private set
    var paramZText by mutableStateOf("")
        private set
    var lowerBoundText by mutableStateOf("0")
        private set
    var upperBoundText by mutableStateOf("2*pi")
        private set

    // Polygonal vertices
    val vertices = mutableStateListOf(
        Vertex2D("0", "0"),
        Vertex2D("1", "0"),
        Vertex2D("1", "1")
    )
    var closePolygonalContour by mutableStateOf(false)
        private set

    // Green's theorem parameters
    var radiusRText by mutableStateOf("2")
        private set
    var centerX0Text by mutableStateOf("1")
        private set
    var centerY0Text by mutableStateOf("0")
        private set
    var ellipseAText by mutableStateOf("3")
        private set
    var ellipseBText by mutableStateOf("2")
        private set

    // Complex integral endpoints / center
    var complexZ0Text by mutableStateOf("0")
        private set
    var complexZ1Text by mutableStateOf("1 + i")
        private set

    var cursorIndex by mutableIntStateOf(-1)
        private set

    var geoIntegResult by mutableStateOf<GeoIntegResult?>(null)
        private set

    var isCalculating by mutableStateOf(false)
        private set

    fun selectMode(newMode: GeoIntegMode) {
        mode = newMode
        geoIntegResult = null
        dismissFocus()
    }

    fun selectLine1CurveType(type: Line1CurveType) {
        line1CurveType = type
        if (type == Line1CurveType.EXPLICIT) {
            lowerBoundText = "0"
            upperBoundText = "1"
        } else if (type == Line1CurveType.PARAMETRIC) {
            lowerBoundText = "0"
            upperBoundText = "2*pi"
        }
        dismissFocus()
    }

    fun selectLine2Method(method: Line2Method) {
        line2Method = method
        if (method == Line2Method.EXPLICIT) {
            lowerBoundText = "0"
            upperBoundText = "1"
        } else if (method == Line2Method.PARAMETRIC) {
            lowerBoundText = "0"
            upperBoundText = "2*pi"
        }
        dismissFocus()
    }

    fun selectGreenContourType(type: GreenContourType) {
        greenContourType = type
        dismissFocus()
    }

    fun selectComplexMethod(method: ComplexIntegralMethod) {
        complexMethod = method
        dismissFocus()
    }

    fun toggleClosePolygonalContour() {
        closePolygonalContour = !closePolygonalContour
    }

    fun addVertex() {
        vertices.add(Vertex2D("0", "0"))
    }

    fun removeVertex(index: Int) {
        if (vertices.size > 2 && index in vertices.indices) {
            vertices.removeAt(index)
            if (focusedVertexIndex == index) dismissFocus()
            else if (focusedVertexIndex > index) focusedVertexIndex--
        }
    }

    fun setFocus(focus: GeoIntegFocus, vertexIdx: Int = -1) {
        currentFocus = focus
        focusedVertexIndex = vertexIdx
        cursorIndex = getActiveText().length
    }

    fun dismissFocus() {
        currentFocus = GeoIntegFocus.NONE
        focusedVertexIndex = -1
        cursorIndex = -1
    }

    private fun getFocusTargets(): List<Pair<GeoIntegFocus, Int>> {
        return when (mode) {
            GeoIntegMode.LINE_1 -> when (line1CurveType) {
                Line1CurveType.EXPLICIT -> listOf(
                    GeoIntegFocus.F_XY to -1,
                    GeoIntegFocus.EXPLICIT_G to -1,
                    GeoIntegFocus.LOWER_BOUND to -1,
                    GeoIntegFocus.UPPER_BOUND to -1
                )
                Line1CurveType.PARAMETRIC -> listOf(
                    GeoIntegFocus.F_XY to -1,
                    GeoIntegFocus.PARAM_X to -1,
                    GeoIntegFocus.PARAM_Y to -1,
                    GeoIntegFocus.PARAM_Z to -1,
                    GeoIntegFocus.LOWER_BOUND to -1,
                    GeoIntegFocus.UPPER_BOUND to -1
                )
                Line1CurveType.POLYGONAL -> buildList {
                    add(GeoIntegFocus.F_XY to -1)
                    vertices.indices.forEach { i ->
                        add(GeoIntegFocus.VERTEX_X to i)
                        add(GeoIntegFocus.VERTEX_Y to i)
                    }
                }
            }
            GeoIntegMode.LINE_2 -> when (line2Method) {
                Line2Method.EXPLICIT -> listOf(
                    GeoIntegFocus.P_XY to -1,
                    GeoIntegFocus.Q_XY to -1,
                    GeoIntegFocus.EXPLICIT_G to -1,
                    GeoIntegFocus.LOWER_BOUND to -1,
                    GeoIntegFocus.UPPER_BOUND to -1
                )
                Line2Method.PARAMETRIC -> listOf(
                    GeoIntegFocus.P_XY to -1,
                    GeoIntegFocus.Q_XY to -1,
                    GeoIntegFocus.PARAM_X to -1,
                    GeoIntegFocus.PARAM_Y to -1,
                    GeoIntegFocus.LOWER_BOUND to -1,
                    GeoIntegFocus.UPPER_BOUND to -1
                )
                Line2Method.POLYGONAL -> buildList {
                    add(GeoIntegFocus.P_XY to -1)
                    add(GeoIntegFocus.Q_XY to -1)
                    vertices.indices.forEach { i ->
                        add(GeoIntegFocus.VERTEX_X to i)
                        add(GeoIntegFocus.VERTEX_Y to i)
                    }
                }
                Line2Method.GREEN -> buildList {
                    add(GeoIntegFocus.P_XY to -1)
                    add(GeoIntegFocus.Q_XY to -1)
                    when (greenContourType) {
                        GreenContourType.CIRCLE -> add(GeoIntegFocus.RADIUS_R to -1)
                        GreenContourType.SHIFTED_CIRCLE -> {
                            add(GeoIntegFocus.CENTER_X0 to -1)
                            add(GeoIntegFocus.CENTER_Y0 to -1)
                            add(GeoIntegFocus.RADIUS_R to -1)
                        }
                        GreenContourType.ELLIPSE -> {
                            add(GeoIntegFocus.ELLIPSE_A to -1)
                            add(GeoIntegFocus.ELLIPSE_B to -1)
                        }
                        GreenContourType.POLYGON -> vertices.indices.forEach { i ->
                            add(GeoIntegFocus.VERTEX_X to i)
                            add(GeoIntegFocus.VERTEX_Y to i)
                        }
                    }
                }
            }
            GeoIntegMode.COMPLEX_LINE -> when (complexMethod) {
                ComplexIntegralMethod.PARAMETRIC -> listOf(
                    GeoIntegFocus.F_Z to -1,
                    GeoIntegFocus.PARAM_X to -1,
                    GeoIntegFocus.PARAM_Y to -1,
                    GeoIntegFocus.LOWER_BOUND to -1,
                    GeoIntegFocus.UPPER_BOUND to -1
                )
                ComplexIntegralMethod.NEWTON_LEIBNIZ -> listOf(
                    GeoIntegFocus.F_Z to -1,
                    GeoIntegFocus.COMPLEX_Z0 to -1,
                    GeoIntegFocus.COMPLEX_Z1 to -1
                )
                ComplexIntegralMethod.CAUCHY_CIRCLE -> listOf(
                    GeoIntegFocus.F_Z to -1,
                    GeoIntegFocus.COMPLEX_Z0 to -1,
                    GeoIntegFocus.RADIUS_R to -1
                )
            }
        }
    }

    fun nextFocus() {
        val list = getFocusTargets()
        if (list.isEmpty()) return
        val idx = list.indexOf(currentFocus to focusedVertexIndex)
        val next = list[if (idx == -1) 0 else (idx + 1) % list.size]
        setFocus(next.first, next.second)
    }

    fun prevFocus() {
        val list = getFocusTargets()
        if (list.isEmpty()) return
        val idx = list.indexOf(currentFocus to focusedVertexIndex)
        val prev = list[if (idx <= 0) list.lastIndex else idx - 1]
        setFocus(prev.first, prev.second)
    }

    fun getFocusedTitle(): String {
        return when (currentFocus) {
            GeoIntegFocus.NONE -> ""
            GeoIntegFocus.F_XY -> "f(x, y[, z])"
            GeoIntegFocus.P_XY -> "P(x, y)"
            GeoIntegFocus.Q_XY -> "Q(x, y)"
            GeoIntegFocus.F_Z -> "f(z)"
            GeoIntegFocus.EXPLICIT_G -> "Curve y = g(x)"
            GeoIntegFocus.PARAM_X -> "x(t)"
            GeoIntegFocus.PARAM_Y -> "y(t)"
            GeoIntegFocus.PARAM_Z -> "z(t) (optional 3D)"
            GeoIntegFocus.LOWER_BOUND -> if (isExplicitMode()) "Lower bound a" else "Lower bound α"
            GeoIntegFocus.UPPER_BOUND -> if (isExplicitMode()) "Upper bound b" else "Upper bound β"
            GeoIntegFocus.COMPLEX_Z0 -> if (complexMethod == ComplexIntegralMethod.CAUCHY_CIRCLE) "Circle Center z₀" else "Lower endpoint z₀"
            GeoIntegFocus.COMPLEX_Z1 -> "Upper endpoint z₁"
            GeoIntegFocus.RADIUS_R -> "Radius R"
            GeoIntegFocus.CENTER_X0 -> "Center x₀"
            GeoIntegFocus.CENTER_Y0 -> "Center y₀"
            GeoIntegFocus.ELLIPSE_A -> "Semi-axis a"
            GeoIntegFocus.ELLIPSE_B -> "Semi-axis b"
            GeoIntegFocus.VERTEX_X -> "Vertex P${focusedVertexIndex + 1} — x"
            GeoIntegFocus.VERTEX_Y -> "Vertex P${focusedVertexIndex + 1} — y"
        }
    }

    fun getFocusedPlaceholder(): String {
        return when (currentFocus) {
            GeoIntegFocus.F_XY -> "x^2 + y^2"
            GeoIntegFocus.P_XY -> "-y"
            GeoIntegFocus.Q_XY -> "x"
            GeoIntegFocus.F_Z -> "e^z / (z - 1)^2"
            GeoIntegFocus.EXPLICIT_G -> "x^2"
            GeoIntegFocus.PARAM_X -> "cos(t)"
            GeoIntegFocus.PARAM_Y -> "sin(t)"
            GeoIntegFocus.PARAM_Z -> "optional (leave blank for 2D)"
            GeoIntegFocus.LOWER_BOUND -> "0"
            GeoIntegFocus.UPPER_BOUND -> "2*pi"
            GeoIntegFocus.COMPLEX_Z0 -> "0"
            GeoIntegFocus.COMPLEX_Z1 -> "1 + i"
            GeoIntegFocus.RADIUS_R -> "2"
            GeoIntegFocus.CENTER_X0 -> "1"
            GeoIntegFocus.CENTER_Y0 -> "0"
            GeoIntegFocus.ELLIPSE_A -> "3"
            GeoIntegFocus.ELLIPSE_B -> "2"
            GeoIntegFocus.VERTEX_X -> "0"
            GeoIntegFocus.VERTEX_Y -> "0"
            GeoIntegFocus.NONE -> ""
        }
    }

    fun isExplicitMode(): Boolean {
        return (mode == GeoIntegMode.LINE_1 && line1CurveType == Line1CurveType.EXPLICIT) ||
            (mode == GeoIntegMode.LINE_2 && line2Method == Line2Method.EXPLICIT)
    }

    fun updateCursorIndex(index: Int) {
        cursorIndex = index.coerceIn(0, getActiveText().length)
    }

    fun getActiveText(): String {
        return when (currentFocus) {
            GeoIntegFocus.NONE -> ""
            GeoIntegFocus.F_XY -> fXYText
            GeoIntegFocus.P_XY -> pXYText
            GeoIntegFocus.Q_XY -> qXYText
            GeoIntegFocus.F_Z -> fZText
            GeoIntegFocus.EXPLICIT_G -> explicitGText
            GeoIntegFocus.PARAM_X -> paramXText
            GeoIntegFocus.PARAM_Y -> paramYText
            GeoIntegFocus.PARAM_Z -> paramZText
            GeoIntegFocus.LOWER_BOUND -> lowerBoundText
            GeoIntegFocus.UPPER_BOUND -> upperBoundText
            GeoIntegFocus.COMPLEX_Z0 -> complexZ0Text
            GeoIntegFocus.COMPLEX_Z1 -> complexZ1Text
            GeoIntegFocus.RADIUS_R -> radiusRText
            GeoIntegFocus.CENTER_X0 -> centerX0Text
            GeoIntegFocus.CENTER_Y0 -> centerY0Text
            GeoIntegFocus.ELLIPSE_A -> ellipseAText
            GeoIntegFocus.ELLIPSE_B -> ellipseBText
            GeoIntegFocus.VERTEX_X -> vertices.getOrNull(focusedVertexIndex)?.x ?: ""
            GeoIntegFocus.VERTEX_Y -> vertices.getOrNull(focusedVertexIndex)?.y ?: ""
        }
    }

    private fun updateActiveText(newText: String, newCursor: Int) {
        when (currentFocus) {
            GeoIntegFocus.NONE -> {}
            GeoIntegFocus.F_XY -> fXYText = newText
            GeoIntegFocus.P_XY -> pXYText = newText
            GeoIntegFocus.Q_XY -> qXYText = newText
            GeoIntegFocus.F_Z -> fZText = newText
            GeoIntegFocus.EXPLICIT_G -> explicitGText = newText
            GeoIntegFocus.PARAM_X -> paramXText = newText
            GeoIntegFocus.PARAM_Y -> paramYText = newText
            GeoIntegFocus.PARAM_Z -> paramZText = newText
            GeoIntegFocus.LOWER_BOUND -> lowerBoundText = newText
            GeoIntegFocus.UPPER_BOUND -> upperBoundText = newText
            GeoIntegFocus.COMPLEX_Z0 -> complexZ0Text = newText
            GeoIntegFocus.COMPLEX_Z1 -> complexZ1Text = newText
            GeoIntegFocus.RADIUS_R -> radiusRText = newText
            GeoIntegFocus.CENTER_X0 -> centerX0Text = newText
            GeoIntegFocus.CENTER_Y0 -> centerY0Text = newText
            GeoIntegFocus.ELLIPSE_A -> ellipseAText = newText
            GeoIntegFocus.ELLIPSE_B -> ellipseBText = newText
            GeoIntegFocus.VERTEX_X -> if (focusedVertexIndex in vertices.indices) {
                vertices[focusedVertexIndex] = vertices[focusedVertexIndex].copy(x = newText)
            }
            GeoIntegFocus.VERTEX_Y -> if (focusedVertexIndex in vertices.indices) {
                vertices[focusedVertexIndex] = vertices[focusedVertexIndex].copy(y = newText)
            }
        }
        cursorIndex = newCursor
    }

    fun handleAction(action: CalcButtonAction) {
        when (action) {
            is CalcButtonAction.Clear -> updateActiveText("", 0)
            is CalcButtonAction.Done -> dismissFocus()
            is CalcButtonAction.Calculate -> computeResult()
            is CalcButtonAction.Backspace,
            is CalcButtonAction.Symbol,
            is CalcButtonAction.Variable,
            is CalcButtonAction.Constant,
            is CalcButtonAction.Scientific -> {
                val currentText = getActiveText()
                val state = MathInputHandler.reduce(
                    state = InputState(currentText, cursorIndex),
                    action = action,
                    config = InputConfig.EmptyExpression
                )
                updateActiveText(state.text, state.cursorIndex)
            }
            else -> {}
        }
    }

    fun clearAllFields() {
        fXYText = ""
        pXYText = ""
        qXYText = ""
        fZText = ""
        explicitGText = ""
        paramXText = ""
        paramYText = ""
        paramZText = ""
        lowerBoundText = ""
        upperBoundText = ""
        complexZ0Text = ""
        complexZ1Text = ""
        radiusRText = ""
        centerX0Text = ""
        centerY0Text = ""
        ellipseAText = ""
        ellipseBText = ""
        geoIntegResult = null
        dismissFocus()
    }

    fun clearResult() {
        geoIntegResult = null
    }

    fun computeResult() {
        dismissFocus()
        val snapshotVertices = vertices.toList()
        viewModelScope.launch {
            isCalculating = true
            val res = withContext(Dispatchers.Default) {
                when (mode) {
                    GeoIntegMode.LINE_1 -> when (line1CurveType) {
                        Line1CurveType.EXPLICIT -> GeoIntegFunc.calculateLine1Explicit(
                            fXY = fXYText,
                            yOfX = explicitGText,
                            lowerX = lowerBoundText,
                            upperX = upperBoundText
                        )
                        Line1CurveType.PARAMETRIC -> GeoIntegFunc.calculateLine1Parametric(
                            fExpr = fXYText,
                            paramX = paramXText,
                            paramY = paramYText,
                            paramZ = paramZText,
                            lowerT = lowerBoundText,
                            upperT = upperBoundText
                        )
                        Line1CurveType.POLYGONAL -> GeoIntegFunc.calculateLine1Polygonal(
                            fXY = fXYText,
                            vertices = snapshotVertices,
                            closedContour = closePolygonalContour
                        )
                    }
                    GeoIntegMode.LINE_2 -> when (line2Method) {
                        Line2Method.EXPLICIT -> GeoIntegFunc.calculateLine2Explicit(
                            pXY = pXYText,
                            qXY = qXYText,
                            yOfX = explicitGText,
                            lowerX = lowerBoundText,
                            upperX = upperBoundText
                        )
                        Line2Method.PARAMETRIC -> GeoIntegFunc.calculateLine2Parametric(
                            pXY = pXYText,
                            qXY = qXYText,
                            paramX = paramXText,
                            paramY = paramYText,
                            lowerT = lowerBoundText,
                            upperT = upperBoundText
                        )
                        Line2Method.POLYGONAL -> GeoIntegFunc.calculateLine2Polygonal(
                            pXY = pXYText,
                            qXY = qXYText,
                            vertices = snapshotVertices,
                            closedContour = closePolygonalContour
                        )
                        Line2Method.GREEN -> GeoIntegFunc.calculateGreensTheorem(
                            pXY = pXYText,
                            qXY = qXYText,
                            contourType = greenContourType,
                            radiusR = radiusRText,
                            centerX0 = centerX0Text,
                            centerY0 = centerY0Text,
                            semiAxisA = ellipseAText,
                            semiAxisB = ellipseBText,
                            vertices = snapshotVertices
                        )
                    }
                    GeoIntegMode.COMPLEX_LINE -> GeoIntegFunc.calculateComplexLineIntegral(
                        method = complexMethod,
                        fZ = fZText,
                        paramX = paramXText,
                        paramY = paramYText,
                        lowerT = lowerBoundText,
                        upperT = upperBoundText,
                        z0 = complexZ0Text,
                        z1 = complexZ1Text,
                        radiusR = radiusRText
                    )
                }
            }
            geoIntegResult = res
            isCalculating = false
        }
    }
}
