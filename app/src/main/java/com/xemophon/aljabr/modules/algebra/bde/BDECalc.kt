package com.xemophon.aljabr.modules.algebra.bde

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xemophon.aljabr.ui.components.buttons.CalcButtonAction
import com.xemophon.aljabr.ui.components.buttons.SegmentedToggleButtons
import com.xemophon.aljabr.ui.components.buttons.ShortCalcButtons
import com.xemophon.aljabr.ui.components.buttons.ShortGridMode
import com.xemophon.aljabr.ui.components.engine.CalcBox
import com.xemophon.aljabr.ui.components.engine.CalcBoxViewModel
import com.xemophon.aljabr.ui.components.engine.CalculatorMode
import com.xemophon.aljabr.ui.components.engine.OdeFocus
import com.xemophon.aljabr.ui.components.input.mathHardwareKeyHandler
import com.xemophon.aljabr.ui.components.screens.CalculatorScaffold
import com.xemophon.aljabr.ui.components.screens.InputFieldSmall
import com.xemophon.aljabr.ui.components.screens.LoadingIndicator
import com.xemophon.aljabr.ui.components.screens.OdeReport
import com.xemophon.aljabr.ui.components.screens.ResponsiveCalculatorLayout
import kotlinx.coroutines.launch

@Composable
fun BDECalc(
    viewModel: CalcBoxViewModel = viewModel(),
    onOpenDrawer: () -> Unit,
) {
    LaunchedEffect(Unit) {
        viewModel.calculatorMode = CalculatorMode.ODE
    }

    BackHandler(enabled = (viewModel.bdeResult != null) || viewModel.isCalculating) {
        viewModel.handleAction(CalcButtonAction.Clear)
    }

    BDEContent(
        displayText = viewModel.displayText,
        resultText = viewModel.resultText,
        cursorIndex = viewModel.cursorIndex,
        bdeResult = viewModel.bdeResult,
        isCalculating = viewModel.isCalculating,
        odeConditions = viewModel.odeConditions,
        odeParticularSolution = viewModel.odeParticularSolution,
        odeConditionFocusIndex = viewModel.odeConditionFocusIndex,
        onConditionFocus = { viewModel.setOdeConditionFocus(it) },
        onParticularFocus = { viewModel.setOdeConditionFocus(OdeFocus.PARTICULAR_SOLUTION) },
        onAddCondition = { viewModel.addOdeCondition() },
        onRemoveCondition = { viewModel.removeOdeCondition(it) },
        onClearParticular = {
            viewModel.odeParticularSolution = ""
            if (viewModel.odeConditionFocusIndex == OdeFocus.PARTICULAR_SOLUTION) {
                viewModel.setOdeConditionFocus(OdeFocus.MAIN)
            }
        },
        onMainFocus = { viewModel.setOdeConditionFocus(OdeFocus.MAIN) },
        onUpdateCursorIndex = { viewModel.updateCursorIndex(it) },
        onAction = { viewModel.handleAction(it) },
        onOpenDrawer = onOpenDrawer,
    )
}

@Composable
fun BDEContent(
    displayText: String,
    resultText: String,
    cursorIndex: Int,
    bdeResult: BDEResult? = null,
    isCalculating: Boolean = false,
    odeConditions: List<String>,
    odeParticularSolution: String = "",
    odeConditionFocusIndex: Int,
    onConditionFocus: (Int) -> Unit,
    onParticularFocus: () -> Unit = {},
    onAddCondition: () -> Unit,
    onRemoveCondition: (Int) -> Unit,
    onClearParticular: () -> Unit = {},
    onMainFocus: () -> Unit,
    onUpdateCursorIndex: (Int) -> Unit,
    onAction: (CalcButtonAction) -> Unit,
    onOpenDrawer: () -> Unit,
) {
    var showRiccatiField by remember { mutableStateOf(odeParticularSolution.isNotBlank()) }
    LaunchedEffect(odeParticularSolution) {
        if (odeParticularSolution.isNotBlank()) showRiccatiField = true
    }

    CalculatorScaffold(
        title = { Text("Differential Equation Solver") },
        onOpenDrawer = onOpenDrawer,
    ) { padding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .mathHardwareKeyHandler(onAction),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            when {
                isCalculating -> {
                    LoadingIndicator(
                        modifier = Modifier.fillMaxSize(),
                        message = "Solving Differential Equation...",
                    )
                }
                bdeResult != null -> {
                    OdeReport(
                        result = bdeResult,
                        onClear = { onAction(CalcButtonAction.Clear) }
                    )
                }
                else -> {
                    ResponsiveCalculatorLayout(
                        portraitKeypadFraction = 0.56f,
                        displayContent = {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item {
                                    Text(
                                        text = "Differential Equation (e.g. y'' + 3y' + 2y = e^(-t))",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onMainFocus() }
                                    ) {
                                        CalcBox(
                                            expression = displayText,
                                            result = resultText,
                                            cursorIndex = if (odeConditionFocusIndex == OdeFocus.MAIN) cursorIndex else -1,
                                            onCursorIndexChange = onUpdateCursorIndex,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 84.dp, max = 124.dp)
                                        )
                                    }
                                }

                                // Primary Solve & Clear action bar (no more hidden long-press!)
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { onAction(CalcButtonAction.Calculate) },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1.4f)
                                        ) {
                                            Icon(Icons.Default.Calculate, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Solve ODE")
                                        }
                                        OutlinedButton(
                                            onClick = onAddCondition,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Condition")
                                        }
                                    }
                                }

                                // Optional Riccati particular solution y1(x) (PDF §4.5)
                                item {
                                    if (showRiccatiField) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            InputFieldSmall(
                                                label = "Riccati Particular Solution y₁(x)",
                                                value = odeParticularSolution,
                                                isFocused = odeConditionFocusIndex == OdeFocus.PARTICULAR_SOLUTION,
                                                cursorIndex = if (odeConditionFocusIndex == OdeFocus.PARTICULAR_SOLUTION) odeParticularSolution.length else -1,
                                                modifier = Modifier.weight(1f),
                                                onClick = onParticularFocus
                                            )
                                            IconButton(
                                                onClick = {
                                                    onClearParticular()
                                                    showRiccatiField = false
                                                },
                                                modifier = Modifier.padding(top = 20.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Remove Particular Solution",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = {
                                                showRiccatiField = true
                                                onParticularFocus()
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Add Riccati Particular Solution y₁(x)")
                                        }
                                    }
                                }

                                if (odeConditions.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "Cauchy Initial Conditions (e.g. y(0)=1, y'(0)=0)",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }
                                    itemsIndexed(odeConditions) { index, condition ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            InputFieldSmall(
                                                label = "Condition ${index + 1}",
                                                value = condition,
                                                isFocused = odeConditionFocusIndex == index,
                                                cursorIndex = if (odeConditionFocusIndex == index) condition.length else -1,
                                                modifier = Modifier.weight(1f),
                                                onClick = { onConditionFocus(index) }
                                            )
                                            IconButton(
                                                onClick = { onRemoveCondition(index) },
                                                modifier = Modifier.padding(top = 20.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Remove Condition",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        keypadContent = {
                            val pagerState = rememberPagerState(pageCount = { 2 })
                            val scope = rememberCoroutineScope()

                            Column(modifier = Modifier.fillMaxSize()) {
                                SegmentedToggleButtons(
                                    options = listOf(0 to "ODE (y, ', x, t)", 1 to "Functions (sin, ln, e)"),
                                    selectedOption = pagerState.currentPage,
                                    onOptionSelected = { target ->
                                        scope.launch { pagerState.animateScrollToPage(target) }
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )

                                HorizontalPager(
                                    state = pagerState,
                                    modifier = Modifier.weight(1f).fillMaxWidth()
                                ) { page ->
                                    when (page) {
                                        0 -> ShortCalcButtons(
                                            modifier = Modifier.fillMaxSize(),
                                            gridMode = ShortGridMode.BDE(isSecondary = false),
                                            onAction = onAction
                                        )
                                        1 -> ShortCalcButtons(
                                            modifier = Modifier.fillMaxSize(),
                                            gridMode = ShortGridMode.BDE(isSecondary = true),
                                            onAction = onAction
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}
