package com.xemophon.aljabr.ui.components.buttons

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.xemophon.aljabr.R
import com.xemophon.aljabr.ui.theme.Dimens
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

sealed interface CalcButtonAction {
    data class Symbol(val text: String, val formula: String = text) : CalcButtonAction
    data class Scientific(val text: String, val type: ScientificType) : CalcButtonAction
    data class Constant(val text: String, val type: Constants) : CalcButtonAction
    data class Variable(val text: String, val type: Variables) : CalcButtonAction
    data class Parameter(val text: String, val type: com.xemophon.aljabr.ui.components.buttons.Parameter) : CalcButtonAction
    data class Misc(val text: String, val type: com.xemophon.aljabr.ui.components.buttons.Misc) : CalcButtonAction
    data class Limits(val text: String, val type: LimitType) : CalcButtonAction
    data class Integrals(val text: String, val type: IntegralType) : CalcButtonAction
    data class Differentiate(val text: String = "d/dx") : CalcButtonAction
    data class DifferentiateSingle(val text: String = "d/dx") : CalcButtonAction
    data class DifferentiateComplex(val text: String = "Complex") : CalcButtonAction
    data class Laplace(val text: String) : CalcButtonAction
    data object Clear : CalcButtonAction
    data object Calculate : CalcButtonAction
    data object Graph : CalcButtonAction
    data object Done : CalcButtonAction
    data class Backspace(@param:DrawableRes val iconRes: Int) : CalcButtonAction
}

enum class CalcContext {
    BASIC,
    GRAPH,
    BDE,
    POLYNOMIALS,
    SINGLE_VARIABLE,
    MULTI_VARIABLE,
    COMPLEX_DIFF,
    SINGLE_VARIABLE_INTEGRATION,
    MULTI_VARIABLE_INTEGRATION;

    val isIntegration: Boolean
        get() = this == SINGLE_VARIABLE_INTEGRATION || this == MULTI_VARIABLE_INTEGRATION

    val hasDedicatedClearButton: Boolean
        get() = this == BASIC || this == GRAPH || this == SINGLE_VARIABLE || this == SINGLE_VARIABLE_INTEGRATION
}

fun CalcButtonAction.getAdditionalActions(
    calcContext: CalcContext = CalcContext.BASIC
): List<CalcButtonAction> {
    return when (this) {
        is CalcButtonAction.Scientific -> {
            when (type) {
                ScientificType.SIN -> listOf(
                    CalcButtonAction.Scientific("sin⁻¹", ScientificType.ASIN),
                    CalcButtonAction.Scientific("sinh", ScientificType.SINH),
                    CalcButtonAction.Scientific("sinh⁻¹", ScientificType.ASINH)
                )
                ScientificType.COS -> listOf(
                    CalcButtonAction.Scientific("cos⁻¹", ScientificType.ACOS),
                    CalcButtonAction.Scientific("cosh", ScientificType.COSH),
                    CalcButtonAction.Scientific("cosh⁻¹", ScientificType.ACOSH)
                )
                ScientificType.TAN -> listOf(
                    CalcButtonAction.Scientific("tan⁻¹", ScientificType.ATAN),
                    CalcButtonAction.Scientific("tanh", ScientificType.TANH),
                    CalcButtonAction.Scientific("tanh⁻¹", ScientificType.ATANH)
                )
                ScientificType.LOG -> listOf(
                    CalcButtonAction.Scientific("ln", ScientificType.LN),
                    CalcButtonAction.Symbol(",", " , ")
                )
                ScientificType.SQRT -> listOf(
                    CalcButtonAction.Scientific("Abs", ScientificType.ABS)
                )
                else -> emptyList()
            }
        }

        is CalcButtonAction.Constant -> {
            when (type) {
                Constants.PI -> when {
                    calcContext == CalcContext.BASIC -> listOf(
                        CalcButtonAction.Constant("j", Constants.I),
                        CalcButtonAction.Constant("φ", Constants.PHI)
                    )
                    calcContext.isIntegration -> listOf(
                        CalcButtonAction.Constant("∞", Constants.INF),
                        CalcButtonAction.Constant("i", Constants.I)
                    )
                    calcContext == CalcContext.COMPLEX_DIFF -> listOf(
                        CalcButtonAction.Constant("i", Constants.I)
                    )
                    else -> emptyList()
                }

                Constants.E -> when {
                    calcContext == CalcContext.BDE -> listOf(
                        CalcButtonAction.Constant("π", Constants.PI)
                    )
                    else -> emptyList()
                }
                else -> emptyList()
            }
        }

        is CalcButtonAction.Variable -> {
            when (type) {
                Variables.Z -> if (calcContext == CalcContext.COMPLEX_DIFF || calcContext.isIntegration) {
                    listOf(
                        CalcButtonAction.Variable("x", Variables.X),
                        CalcButtonAction.Variable("y", Variables.Y)
                    )
                } else emptyList()
                Variables.P -> listOf(CalcButtonAction.Variable("s", Variables.S))
                Variables.S -> listOf(CalcButtonAction.Variable("p", Variables.P))
                Variables.X -> if (calcContext == CalcContext.BDE) {
                    listOf(CalcButtonAction.Variable("t", Variables.T))
                } else emptyList()
                else -> emptyList()
            }
        }

        is CalcButtonAction.Symbol -> {
            when (text) {
                "^" -> listOf(
                    CalcButtonAction.Symbol("x²", "^2"),
                    CalcButtonAction.Symbol("x³", "^3")
                )
                "=" -> if(calcContext == CalcContext.BDE) listOf(CalcButtonAction.Calculate) else emptyList()
                "0x" -> listOf(
                    CalcButtonAction.Symbol("A"),
                    CalcButtonAction.Symbol("B"),
                    CalcButtonAction.Symbol("C"),
                    CalcButtonAction.Symbol("D"),
                    CalcButtonAction.Symbol("E"),
                    CalcButtonAction.Symbol("F")
                )
                else -> emptyList()
            }
        }

        is CalcButtonAction.Backspace -> {
            if (calcContext.hasDedicatedClearButton) {
                emptyList()
            } else {
                listOf(CalcButtonAction.Clear)
            }
        }

        else -> emptyList()
    }
}

enum class ScientificType { SQRT, SIN, COS, TAN, LOG, ASIN, ACOS, ATAN, SINH, COSH, TANH, ASINH, ACOSH, ATANH, LN, FACTORIAL, ABS }

enum class Constants { PI, I, PHI, E, INF }
enum class Variables { X, Y, Z, ZC, T, S, P, A }
enum class Misc { PRIME }
enum class Parameter { N }
enum class LimitType { FINITE, INFINITE }
enum class IntegralType { DEFINITE, INDEFINITE, DOUBLE, NDOUBLE }

val NumberButtonGrid : List<List<CalcButtonAction>> = listOf(
    listOf(
        CalcButtonAction.Clear,
        CalcButtonAction.Symbol("( )"),
        CalcButtonAction.Symbol("%"),
    ),
    listOf(
        CalcButtonAction.Symbol("7"),
        CalcButtonAction.Symbol("8"),
        CalcButtonAction.Symbol("9"),
    ),
    listOf(
        CalcButtonAction.Symbol("4"),
        CalcButtonAction.Symbol("5"),
        CalcButtonAction.Symbol("6"),
    ),
    listOf(
        CalcButtonAction.Symbol("1"),
        CalcButtonAction.Symbol("2"),
        CalcButtonAction.Symbol("3"),
    ),
    listOf(
        CalcButtonAction.Symbol("0"),
        CalcButtonAction.Symbol("."),
        CalcButtonAction.Backspace(R.drawable.backspace),
    )
)

val ShortButtonGrid : List<List<CalcButtonAction>> = listOf(
    listOf(
        CalcButtonAction.Clear,
        CalcButtonAction.Constant("π", Constants.PI),
        CalcButtonAction.Symbol("( )"),
        CalcButtonAction.Symbol("^"),
    ),
    listOf(
        CalcButtonAction.Symbol("7"),
        CalcButtonAction.Symbol("8"),
        CalcButtonAction.Symbol("9"),
        CalcButtonAction.Symbol("÷", "/")
    ),
    listOf(
        CalcButtonAction.Symbol("4"),
        CalcButtonAction.Symbol("5"),
        CalcButtonAction.Symbol("6"),
        CalcButtonAction.Symbol("×", "*")
    ),
    listOf(
        CalcButtonAction.Symbol("1"),
        CalcButtonAction.Symbol("2"),
        CalcButtonAction.Symbol("3"),
        CalcButtonAction.Symbol("-")
    ),
    listOf(
        CalcButtonAction.Symbol("0"),
        CalcButtonAction.Symbol("."),
        CalcButtonAction.Backspace(R.drawable.backspace),
        CalcButtonAction.Symbol("+")
    )
)

val StandardButtonsGrid : List<List<CalcButtonAction>> = listOf(
    listOf(
        CalcButtonAction.Clear,
        CalcButtonAction.Symbol("( )"),
        CalcButtonAction.Symbol("%"),
        CalcButtonAction.Symbol("÷", "/")
    ),
    listOf(
        CalcButtonAction.Symbol("7"),
        CalcButtonAction.Symbol("8"),
        CalcButtonAction.Symbol("9"),
        CalcButtonAction.Symbol("×", "*")
    ),
    listOf(
        CalcButtonAction.Symbol("4"),
        CalcButtonAction.Symbol("5"),
        CalcButtonAction.Symbol("6"),
        CalcButtonAction.Symbol("-")
    ),
    listOf(
        CalcButtonAction.Symbol("1"),
        CalcButtonAction.Symbol("2"),
        CalcButtonAction.Symbol("3"),
        CalcButtonAction.Symbol("+")
    ),
    listOf(
        CalcButtonAction.Symbol("0"),
        CalcButtonAction.Symbol("."),
        CalcButtonAction.Backspace(R.drawable.backspace),
        CalcButtonAction.Calculate
    )
)

val ScientificButtonsGrid : List<List<CalcButtonAction>> = listOf(
    listOf(
        CalcButtonAction.Scientific("sin", ScientificType.SIN),
        CalcButtonAction.Scientific("cos", ScientificType.COS),
        CalcButtonAction.Scientific("tan", ScientificType.TAN),
        CalcButtonAction.Scientific("log", ScientificType.LOG)
    ),
    listOf(
        CalcButtonAction.Scientific("√", ScientificType.SQRT),
        CalcButtonAction.Constant("π", Constants.PI),
        CalcButtonAction.Constant("e", Constants.E),
        CalcButtonAction.Symbol("^")
    )
)

val MultipleVariableGrid : List<List<CalcButtonAction>> = listOf(
    listOf(
        CalcButtonAction.Variable("x", Variables.X),
        CalcButtonAction.Variable("y", Variables.Y),
        CalcButtonAction.Symbol("("),
        CalcButtonAction.Symbol(")")
    ),
    listOf(
        CalcButtonAction.Scientific("sin", ScientificType.SIN),
        CalcButtonAction.Scientific("cos", ScientificType.COS),
        CalcButtonAction.Scientific("tan", ScientificType.TAN),
        CalcButtonAction.Scientific("log", ScientificType.LOG)
    ),
    listOf(
        CalcButtonAction.Constant("π", Constants.PI),
        CalcButtonAction.Constant("e", Constants.E),
        CalcButtonAction.Symbol("^"),
        CalcButtonAction.Symbol("÷", "/")
    ),
    listOf(
        CalcButtonAction.Symbol("7"),
        CalcButtonAction.Symbol("8"),
        CalcButtonAction.Symbol("9"),
        CalcButtonAction.Symbol("×", "*"),
    ),
    listOf(
        CalcButtonAction.Symbol("4"),
        CalcButtonAction.Symbol("5"),
        CalcButtonAction.Symbol("6"),
        CalcButtonAction.Symbol("+")
    ),
    listOf(
        CalcButtonAction.Symbol("1"),
        CalcButtonAction.Symbol("2"),
        CalcButtonAction.Symbol("3"),
        CalcButtonAction.Symbol("-")
    ),
    listOf(
        CalcButtonAction.Symbol("0"),
        CalcButtonAction.Symbol("."),
        CalcButtonAction.Backspace(R.drawable.backspace),
        CalcButtonAction.Calculate
    )
)
val SingleVariableGrid : List<List<CalcButtonAction>> = listOf(
    listOf(
        CalcButtonAction.Variable("x", Variables.X),
        CalcButtonAction.Symbol("("),
        CalcButtonAction.Symbol(")"),
        CalcButtonAction.Clear
    ),
    listOf(
        CalcButtonAction.Scientific("sin", ScientificType.SIN),
        CalcButtonAction.Scientific("cos", ScientificType.COS),
        CalcButtonAction.Scientific("tan", ScientificType.TAN),
        CalcButtonAction.Scientific("log", ScientificType.LOG)
    ),
    listOf(
        CalcButtonAction.Constant("π", Constants.PI),
        CalcButtonAction.Constant("e", Constants.E),
        CalcButtonAction.Symbol("^"),
        CalcButtonAction.Symbol("÷", "/")
    ),
    listOf(
        CalcButtonAction.Symbol("7"),
        CalcButtonAction.Symbol("8"),
        CalcButtonAction.Symbol("9"),
        CalcButtonAction.Symbol("×", "*"),
    ),
    listOf(
        CalcButtonAction.Symbol("4"),
        CalcButtonAction.Symbol("5"),
        CalcButtonAction.Symbol("6"),
        CalcButtonAction.Symbol("+")
    ),
    listOf(
        CalcButtonAction.Symbol("1"),
        CalcButtonAction.Symbol("2"),
        CalcButtonAction.Symbol("3"),
        CalcButtonAction.Symbol("-")
    ),
    listOf(
        CalcButtonAction.Symbol("0"),
        CalcButtonAction.Symbol("."),
        CalcButtonAction.Backspace(R.drawable.backspace),
        CalcButtonAction.Calculate
    )
)

val BdePrimaryGrid : List<List<CalcButtonAction>> = listOf(
    listOf(
        CalcButtonAction.Variable("y", Variables.Y),
        CalcButtonAction.Misc("'", Misc.PRIME),
        CalcButtonAction.Variable("x", Variables.X),
        CalcButtonAction.Clear
    ),
    listOf(
        CalcButtonAction.Symbol("( )"),
        CalcButtonAction.Symbol("^"),
        CalcButtonAction.Variable("t", Variables.T),
        CalcButtonAction.Symbol("÷", "/")
    ),
    listOf(
        CalcButtonAction.Symbol("7"),
        CalcButtonAction.Symbol("8"),
        CalcButtonAction.Symbol("9"),
        CalcButtonAction.Symbol("×", "*")
    ),
    listOf(
        CalcButtonAction.Symbol("4"),
        CalcButtonAction.Symbol("5"),
        CalcButtonAction.Symbol("6"),
        CalcButtonAction.Symbol("-")
    ),
    listOf(
        CalcButtonAction.Symbol("1"),
        CalcButtonAction.Symbol("2"),
        CalcButtonAction.Symbol("3"),
        CalcButtonAction.Symbol("+")
    ),
    listOf(
        CalcButtonAction.Symbol("0"),
        CalcButtonAction.Symbol("."),
        CalcButtonAction.Backspace(R.drawable.backspace),
        CalcButtonAction.Symbol("=", "=")
    )
)

val BdeSecondaryGrid : List<List<CalcButtonAction>> = listOf(
    listOf(
        CalcButtonAction.Scientific("sin", ScientificType.SIN),
        CalcButtonAction.Scientific("cos", ScientificType.COS),
        CalcButtonAction.Scientific("tan", ScientificType.TAN),
        CalcButtonAction.Scientific("ln", ScientificType.LN)
    ),
    listOf(
        CalcButtonAction.Scientific("√", ScientificType.SQRT),
        CalcButtonAction.Constant("e", Constants.E),
        CalcButtonAction.Constant("π", Constants.PI),
        CalcButtonAction.Symbol("^")
    ),
    listOf(
        CalcButtonAction.Symbol("7"),
        CalcButtonAction.Symbol("8"),
        CalcButtonAction.Symbol("9"),
        CalcButtonAction.Symbol("÷", "/")
    ),
    listOf(
        CalcButtonAction.Symbol("4"),
        CalcButtonAction.Symbol("5"),
        CalcButtonAction.Symbol("6"),
        CalcButtonAction.Symbol("×", "*")
    ),
    listOf(
        CalcButtonAction.Symbol("1"),
        CalcButtonAction.Symbol("2"),
        CalcButtonAction.Symbol("3"),
        CalcButtonAction.Symbol("-")
    ),
    listOf(
        CalcButtonAction.Symbol("0"),
        CalcButtonAction.Symbol("."),
        CalcButtonAction.Backspace(R.drawable.backspace),
        CalcButtonAction.Symbol("+")
    )
)

@Composable
fun CalcButtonContent(
    action: CalcButtonAction,
    textStyle: TextStyle,
    contentColor: Color,
    iconSize: Dp = 24.dp,
    isExpanded: Boolean = false,
    maxFontSize: TextUnit = if (isExpanded) 24.sp else 30.sp,
    minFontSize: TextUnit = 11.sp
) {
    val label = when (action) {
        is CalcButtonAction.Backspace -> {
            Icon(
                painter = painterResource(id = action.iconRes),
                contentDescription = "Backspace",
                modifier = Modifier.size(iconSize),
                tint = contentColor
            )
            return
        }
        is CalcButtonAction.Symbol -> action.text
        is CalcButtonAction.Misc -> action.text
        is CalcButtonAction.Scientific -> action.text
        is CalcButtonAction.Constant -> action.text
        is CalcButtonAction.Integrals -> action.text
        is CalcButtonAction.Differentiate -> action.text
        is CalcButtonAction.DifferentiateSingle -> action.text
        is CalcButtonAction.DifferentiateComplex -> action.text
        is CalcButtonAction.Laplace -> action.text
        is CalcButtonAction.Variable -> action.text
        is CalcButtonAction.Parameter -> action.text
        is CalcButtonAction.Limits -> action.text
        CalcButtonAction.Calculate -> "="
        CalcButtonAction.Done -> "✔"
        CalcButtonAction.Graph -> "Graph"
        CalcButtonAction.Clear -> "C"
    }

    val effectiveMax = if (action is CalcButtonAction.Graph) {
        if (isExpanded) Dimens.GraphButtonTextSizeExpanded else Dimens.GraphButtonTextSizeStandard
    } else {
        maxFontSize
    }

    Text(
        text = label,
        style = textStyle.copy(fontWeight = FontWeight.Bold),
        color = contentColor,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        autoSize = TextAutoSize.StepBased(
            minFontSize = minFontSize,
            maxFontSize = if (effectiveMax.value < minFontSize.value) minFontSize else effectiveMax,
            stepSize = 1.sp
        ),
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun CalcButton(
    action: CalcButtonAction,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    isExpanded: Boolean = false,
    calcContext: CalcContext = CalcContext.BASIC,
    onActionSelected: ((CalcButtonAction) -> Unit)? = null,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var showPopup by remember { mutableStateOf(false) }
    var didRepeatBackspace by remember { mutableStateOf(false) }

    val extraActions = remember(action, calcContext) { action.getAdditionalActions(calcContext) }
    val supportsRepeatDelete = action is CalcButtonAction.Backspace && extraActions.isEmpty()
    val currentOnClick by rememberUpdatedState(onClick)

    LaunchedEffect(isPressed, supportsRepeatDelete) {
        if (isPressed && supportsRepeatDelete) {
            delay(380.milliseconds)
            didRepeatBackspace = true
            while (true) {
                currentOnClick()
                delay(65.milliseconds)
            }
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "ButtonScale"
    )

    val targetCornerRadius =
        if (isExpanded) Dimens.ButtonCornerRadiusExpanded else Dimens.ButtonCornerRadiusStandard
    val animatedCornerRadius by animateDpAsState(
        targetValue = targetCornerRadius,
        label = "CornerRadius"
    )

    val animatedContainerColor by animateColorAsState(
        targetValue = containerColor,
        label = "ContainerColor"
    )
    val animatedContentColor by animateColorAsState(
        targetValue = contentColor,
        label = "ContentColor"
    )

    val density = LocalDensity.current
    val popupMarginPx = remember(density) { with(density) { 12.dp.roundToPx() } }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(animatedCornerRadius))
            .background(animatedContainerColor)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = {
                    if (didRepeatBackspace) {
                        didRepeatBackspace = false
                    } else {
                        onClick()
                    }
                },
                onLongClick = if (extraActions.isNotEmpty()) {
                    { showPopup = true }
                } else {
                    null
                }
            )
    ) {
        val minDim = minOf(maxWidth, maxHeight)
        val dotSize = (minDim * 0.09f).coerceIn(4.dp, 6.dp)
        val dotPadding = (minDim * 0.12f).coerceIn(4.dp, 8.dp)
        val dynamicIconSize = (minDim * if (isExpanded) 0.42f else 0.46f).coerceIn(18.dp, 34.dp)
        val dynamicMaxFontSp = (minDim.value * if (isExpanded) 0.44f else 0.46f).coerceIn(13f, 32f).sp

        if (extraActions.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = dotPadding, end = dotPadding)
                    .size(dotSize)
                    .background(
                        color = animatedContentColor.copy(alpha = 0.6f),
                        shape = CircleShape
                    )
            )
        }

        CalcButtonContent(
            action = action,
            textStyle = MaterialTheme.typography.titleLarge,
            contentColor = animatedContentColor,
            iconSize = dynamicIconSize,
            isExpanded = isExpanded,
            maxFontSize = dynamicMaxFontSp,
            minFontSize = 11.sp
        )

        if (showPopup && extraActions.isNotEmpty()) {
            Popup(
                popupPositionProvider = remember(popupMarginPx) {
                    object : PopupPositionProvider {
                        override fun calculatePosition(
                            anchorBounds: IntRect,
                            windowSize: IntSize,
                            layoutDirection: LayoutDirection,
                            popupContentSize: IntSize
                        ): IntOffset {
                            var y = anchorBounds.top - popupContentSize.height - popupMarginPx
                            if (y < popupMarginPx) {
                                y = anchorBounds.bottom + popupMarginPx
                            }

                            val preferredX = anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2
                            val maxX = windowSize.width - popupContentSize.width - popupMarginPx
                            val x = preferredX.coerceIn(popupMarginPx, maxOf(popupMarginPx, maxX))

                            return IntOffset(x, y)
                        }
                    }
                },
                onDismissRequest = { showPopup = false },
                properties = PopupProperties(
                    focusable = true,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = true
                )
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp
                ) {
                    FlowRow(
                        maxItemsInEachRow = 3,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(8.dp)
                    ) {
                        extraActions.forEach { extraAction ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .widthIn(min = 60.dp, max = 80.dp)
                                    .height(56.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                    .clickable {
                                        showPopup = false
                                        (onActionSelected ?: { _ -> onClick() }).invoke(extraAction)
                                    }
                            ) {
                                CalcButtonContent(
                                    action = extraAction,
                                    textStyle = MaterialTheme.typography.titleLarge,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    iconSize = 26.dp,
                                    isExpanded = true,
                                    maxFontSize = 22.sp,
                                    minFontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun AdditionalButtons(
    buttons: List<@Composable () -> Unit>,
    modifier: Modifier = Modifier
) {
    if (buttons.isEmpty()) return

    val pageCount = (buttons.size + 2) / 3
    val pagerState = rememberPagerState(pageCount = { pageCount })

    HorizontalPager(
        state = pagerState,
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        pageSize = PageSize.Fill,
        snapPosition = SnapPosition.Center
    ) { page ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)
        ) {
            val startIndex = page * 3
            val endIndex = minOf(startIndex + 3, buttons.size)
            val itemCount = endIndex - startIndex
            val missingItems = 3 - itemCount

            if (missingItems > 0) {
                Spacer(modifier = Modifier.weight(missingItems / 2f))
            }

            for (i in startIndex until endIndex) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    buttons[i]()
                }
            }

            if (missingItems > 0) {
                Spacer(modifier = Modifier.weight(missingItems / 2f))
            }
        }
    }
}