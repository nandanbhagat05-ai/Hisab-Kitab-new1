package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.CalcHistoryEntry
import com.example.data.SyncSnapshot
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.viewmodel.CalculatorUiState
import com.example.ui.viewmodel.UiState

enum class StudentTool(val label: String) {
    SCIENTIFIC("Scientific"),
    EQUATION("Equation Solver"),
    PERCENTAGE("Percentage"),
    UNIT_CONVERTER("Unit Converter"),
    AGE_AND_DATE("Age & Date");

    fun localizedLabel(s: AppStrings): String = when (this) {
        SCIENTIFIC -> s.toolScientific
        EQUATION -> s.toolEquation
        PERCENTAGE -> s.toolPercentage
        UNIT_CONVERTER -> s.toolUnits
        AGE_AND_DATE -> s.toolAgeDate
    }
}

@Composable
fun StudentHubScreen(
    selectedTool: StudentTool,
    onSelectTool: (StudentTool) -> Unit,
    calcState: CalculatorUiState,
    calcHistoryState: UiState<SyncSnapshot<CalcHistoryEntry>>,
    currencySymbol: String,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onCalcInput: (String) -> Unit,
    onReciprocal: () -> Unit,
    onToggleSign: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onEvaluate: () -> Unit,
    onToggleAngleMode: () -> Unit,
    onMemoryClear: () -> Unit,
    onMemoryRecall: () -> Unit,
    onMemoryAdd: () -> Unit,
    onMemorySubtract: () -> Unit,
    onUseHistoryItem: (CalcHistoryEntry, Boolean) -> Unit,
    onDeleteHistoryEntry: (String) -> Unit,
    onClearHistory: (List<CalcHistoryEntry>) -> Unit,
    onSendResultToLedger: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var ageDateSubMode by remember { mutableIntStateOf(0) } // 0=Age, 1=Date

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StudentTool.entries.forEach { tool ->
                FilterChip(
                    selected = selectedTool == tool,
                    onClick = { onSelectTool(tool) },
                    label = { Text(tool.localizedLabel(s)) },
                    modifier = Modifier.testTag("student_tool_${tool.name.lowercase()}")
                )
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTool) {
                StudentTool.SCIENTIFIC -> CalculatorScreen(
                    state = calcState,
                    historyState = calcHistoryState,
                    currencySymbol = currencySymbol,
                    soundEnabled = soundEnabled,
                    onToggleSound = onToggleSound,
                    onInput = onCalcInput,
                    onReciprocal = onReciprocal,
                    onToggleSign = onToggleSign,
                    onBackspace = onBackspace,
                    onClear = onClear,
                    onEvaluate = onEvaluate,
                    onToggleAngleMode = onToggleAngleMode,
                    onToggleScientific = {},
                    onMemoryClear = onMemoryClear,
                    onMemoryRecall = onMemoryRecall,
                    onMemoryAdd = onMemoryAdd,
                    onMemorySubtract = onMemorySubtract,
                    onUseHistoryItem = onUseHistoryItem,
                    onDeleteHistoryEntry = onDeleteHistoryEntry,
                    onClearHistory = onClearHistory,
                    onSendResultToLedger = onSendResultToLedger,
                    forcedScientificMode = true
                )
                StudentTool.EQUATION -> EquationSolverPane()
                StudentTool.PERCENTAGE -> PercentageCalculatorPane()
                StudentTool.UNIT_CONVERTER -> UnitConverterPane()
                StudentTool.AGE_AND_DATE -> Column(modifier = Modifier.fillMaxSize()) {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        SegmentedButton(
                            selected = ageDateSubMode == 0,
                            onClick = { ageDateSubMode = 0 },
                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                        ) { Text(s.ageCalculatorChip) }
                        SegmentedButton(
                            selected = ageDateSubMode == 1,
                            onClick = { ageDateSubMode = 1 },
                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                        ) { Text(s.dateDiffOffsetChip) }
                    }
                    if (ageDateSubMode == 0) {
                        AgeCalculatorPane(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 16.dp)
                        )
                    } else {
                        DateCalculatorPane(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}
