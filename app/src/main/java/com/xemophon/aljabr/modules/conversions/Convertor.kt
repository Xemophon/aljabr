package com.xemophon.aljabr.modules.conversions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xemophon.aljabr.ui.components.buttons.CalcButtonAction
import com.xemophon.aljabr.ui.components.buttons.Constants
import com.xemophon.aljabr.ui.components.buttons.HorizontalSeparator
import com.xemophon.aljabr.ui.components.buttons.ShortCalcButtons
import com.xemophon.aljabr.ui.components.buttons.ShortGridMode
import com.xemophon.aljabr.ui.components.input.mathHardwareKeyHandler
import com.xemophon.aljabr.ui.components.screens.CalculatorScaffold
import com.xemophon.aljabr.ui.components.screens.InputFieldSmall
import com.xemophon.aljabr.ui.components.screens.ResponsiveCalculatorLayout
import com.xemophon.aljabr.ui.theme.Dimens

@Composable
fun ConvertorPage(
    onOpenDrawer: () -> Unit,
    viewModel: ConvertorViewModel = viewModel(),
) {
    val labels = viewModel.getLabels()
    val subLabels = viewModel.getSubLabels()
    val pagerState = rememberPagerState { ConversionMode.entries.size }

    LaunchedEffect(pagerState.currentPage) {
        viewModel.onModeChanged(ConversionMode.entries[pagerState.currentPage])
    }

    CalculatorScaffold(
        title = { Text("Convertor") },
        onOpenDrawer = onOpenDrawer
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .mathHardwareKeyHandler { viewModel.handleAction(it) },
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            val letterMode = when (viewModel.mode) {
                ConversionMode.ANGLE -> CalcButtonAction.Constant("π", Constants.PI)
                ConversionMode.COMPLEX -> CalcButtonAction.Constant("j", Constants.I)
                ConversionMode.NUMSYS -> CalcButtonAction.Symbol("0x")
            }

            ResponsiveCalculatorLayout(
                portraitKeypadFraction = 0.56f,
                displayContent = {
                    Column(modifier = Modifier.fillMaxSize()) {
                        HorizontalSeparator(
                            text = when (viewModel.mode) {
                                ConversionMode.ANGLE -> "Angle Convertor"
                                ConversionMode.COMPLEX -> "Complex Convertor"
                                ConversionMode.NUMSYS -> "Number System Convertor"
                            }
                        )

                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.weight(1f)
                        ) { _ ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Dimens.PaddingNormal),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ConvertorSide(
                                    label = labels.first,
                                    subLabels = subLabels.first,
                                    values = viewModel.primaryValue to viewModel.primaryValue2,
                                    isSideFocused = viewModel.selectedField == SelectedField.PRIMARY,
                                    selectedSubField = viewModel.selectedSubField,
                                    cursors = viewModel.primaryCursor to viewModel.primaryCursor2,
                                    onSideClick = { viewModel.selectedField = SelectedField.PRIMARY },
                                    onSubFieldClick = { viewModel.selectedSubField = it },
                                    onCursorChange = { sub, idx -> viewModel.updateCursor(SelectedField.PRIMARY, sub, idx) },
                                    modifier = Modifier.weight(1f)
                                )

                                IconButton(
                                    onClick = { viewModel.swapFields() },
                                    modifier = Modifier.padding(top = 20.dp)
                                ) {
                                    Icon(Icons.Default.SyncAlt, contentDescription = "Swap")
                                }

                                ConvertorSide(
                                    label = labels.second,
                                    subLabels = subLabels.second,
                                    values = viewModel.secondaryValue to viewModel.secondaryValue2,
                                    isSideFocused = viewModel.selectedField == SelectedField.SECONDARY,
                                    selectedSubField = viewModel.selectedSubField,
                                    cursors = viewModel.secondaryCursor to viewModel.secondaryCursor2,
                                    onSideClick = { viewModel.selectedField = SelectedField.SECONDARY },
                                    onSubFieldClick = { viewModel.selectedSubField = it },
                                    onCursorChange = { sub, idx -> viewModel.updateCursor(SelectedField.SECONDARY, sub, idx) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = Dimens.PaddingSmall),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            ConversionMode.entries.forEachIndexed { index, _ ->
                                Box(
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (pagerState.currentPage == index) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                        )
                                )
                            }
                        }
                    }
                },
                keypadContent = {
                    ShortCalcButtons(
                        modifier = Modifier.fillMaxSize(),
                        gridMode = ShortGridMode.Convertor,
                        overrides = mapOf((0 to 1) to letterMode),
                        onAction = { viewModel.handleAction(it) }
                    )
                }
            )
        }
    }
}

@Composable
fun ConvertorSide(
    label: String,
    subLabels: Pair<String, String>,
    values: Pair<String, String>,
    isSideFocused: Boolean,
    selectedSubField: SubField,
    cursors: Pair<Int, Int>,
    onSideClick: () -> Unit,
    onSubFieldClick: (SubField) -> Unit,
    onCursorChange: (SubField, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxHeight(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = if (isSideFocused) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(bottom = 4.dp)
        )

        InputFieldSmall(
            label = subLabels.first,
            value = values.first,
            isFocused = isSideFocused && selectedSubField == SubField.MAIN,
            isReadOnly = !isSideFocused,
            cursorIndex = cursors.first,
            onCursorIndexChange = { onCursorChange(SubField.MAIN, it) },
            modifier = Modifier.weight(1f),
            onClick = {
                onSideClick()
                onSubFieldClick(SubField.MAIN)
            }
        )

        if (subLabels.second.isNotEmpty()) {
            InputFieldSmall(
                label = subLabels.second,
                value = values.second,
                isFocused = isSideFocused && selectedSubField == SubField.EXTRA,
                isReadOnly = !isSideFocused,
                cursorIndex = cursors.second,
                onCursorIndexChange = { onCursorChange(SubField.EXTRA, it) },
                modifier = Modifier.weight(1f),
                onClick = {
                    onSideClick()
                    onSubFieldClick(SubField.EXTRA)
                }
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}
