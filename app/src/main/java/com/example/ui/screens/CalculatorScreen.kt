package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CalcHistoryEntry
import com.example.data.SyncSnapshot
import com.example.domain.AngleMode
import com.example.ui.audio.CalculatorSoundPlayer
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.CalculatorUiState
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(
    state: CalculatorUiState,
    historyState: UiState<SyncSnapshot<CalcHistoryEntry>>,
    currencySymbol: String,
    soundEnabled: Boolean = true,
    onToggleSound: () -> Unit = {},
    onInput: (String) -> Unit,
    onReciprocal: () -> Unit,
    onToggleSign: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onEvaluate: () -> Unit,
    onToggleAngleMode: () -> Unit,
    onToggleScientific: () -> Unit,
    onMemoryClear: () -> Unit,
    onMemoryRecall: () -> Unit,
    onMemoryAdd: () -> Unit,
    onMemorySubtract: () -> Unit,
    onUseHistoryItem: (CalcHistoryEntry, Boolean) -> Unit,
    onDeleteHistoryEntry: (String) -> Unit,
    onClearHistory: (List<CalcHistoryEntry>) -> Unit,
    onSendResultToLedger: (String) -> Unit,
    forcedScientificMode: Boolean? = null,
    modifier: Modifier = Modifier
) {
    val soundPlayer = remember { CalculatorSoundPlayer() }
    DisposableEffect(Unit) {
        onDispose { soundPlayer.release() }
    }
    var showHistorySheet by remember { mutableStateOf(false) }
    var secondSciPage by remember { mutableStateOf(false) }

    val historySnap = (historyState as? UiState.Success)?.data
    val historyCount = historySnap?.items?.size ?: 0

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 720.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CalculatorMainPane(
                    state = state,
                    forcedScientificMode = forcedScientificMode,
                    secondSciPage = secondSciPage,
                    onToggleSciPage = { secondSciPage = !secondSciPage },
                    historyCount = historyCount,
                    showHistoryButton = false,
                    currencySymbol = currencySymbol,
                    soundEnabled = soundEnabled,
                    soundPlayer = soundPlayer,
                    onToggleSound = onToggleSound,
                    onOpenHistory = {},
                    onInput = onInput,
                    onReciprocal = onReciprocal,
                    onToggleSign = onToggleSign,
                    onBackspace = onBackspace,
                    onClear = onClear,
                    onEvaluate = onEvaluate,
                    onToggleAngleMode = onToggleAngleMode,
                    onToggleScientific = onToggleScientific,
                    onMemoryClear = onMemoryClear,
                    onMemoryRecall = onMemoryRecall,
                    onMemoryAdd = onMemoryAdd,
                    onMemorySubtract = onMemorySubtract,
                    onSendResultToLedger = onSendResultToLedger,
                    modifier = Modifier
                        .weight(1.3f)
                        .fillMaxHeight()
                )

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .weight(0.9f)
                        .fillMaxHeight()
                ) {
                    HistoryLogPanel(
                        historyState = historyState,
                        currencySymbol = currencySymbol,
                        onUseHistoryItem = onUseHistoryItem,
                        onDeleteEntry = onDeleteHistoryEntry,
                        onClearAll = onClearHistory,
                        onSendToLedger = onSendResultToLedger
                    )
                }
            }
        } else {
            CalculatorMainPane(
                state = state,
                forcedScientificMode = forcedScientificMode,
                secondSciPage = secondSciPage,
                onToggleSciPage = { secondSciPage = !secondSciPage },
                historyCount = historyCount,
                showHistoryButton = true,
                currencySymbol = currencySymbol,
                soundEnabled = soundEnabled,
                soundPlayer = soundPlayer,
                onToggleSound = onToggleSound,
                onOpenHistory = { showHistorySheet = true },
                onInput = onInput,
                onReciprocal = onReciprocal,
                onToggleSign = onToggleSign,
                onBackspace = onBackspace,
                onClear = onClear,
                onEvaluate = onEvaluate,
                onToggleAngleMode = onToggleAngleMode,
                onToggleScientific = onToggleScientific,
                onMemoryClear = onMemoryClear,
                onMemoryRecall = onMemoryRecall,
                onMemoryAdd = onMemoryAdd,
                onMemorySubtract = onMemorySubtract,
                onSendResultToLedger = onSendResultToLedger,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }

    if (showHistorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = sheetState
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(480.dp)
            ) {
                HistoryLogPanel(
                    historyState = historyState,
                    currencySymbol = currencySymbol,
                    onUseHistoryItem = { entry, resOnly ->
                        onUseHistoryItem(entry, resOnly)
                        showHistorySheet = false
                    },
                    onDeleteEntry = onDeleteHistoryEntry,
                    onClearAll = onClearHistory,
                    onSendToLedger = { amount ->
                        showHistorySheet = false
                        onSendResultToLedger(amount)
                    }
                )
            }
        }
    }
}

@Composable
private fun CalculatorMainPane(
    state: CalculatorUiState,
    forcedScientificMode: Boolean?,
    secondSciPage: Boolean,
    onToggleSciPage: () -> Unit,
    historyCount: Int,
    showHistoryButton: Boolean,
    currencySymbol: String,
    soundEnabled: Boolean,
    soundPlayer: CalculatorSoundPlayer,
    onToggleSound: () -> Unit,
    onOpenHistory: () -> Unit,
    onInput: (String) -> Unit,
    onReciprocal: () -> Unit,
    onToggleSign: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onEvaluate: () -> Unit,
    onToggleAngleMode: () -> Unit,
    onToggleScientific: () -> Unit,
    onMemoryClear: () -> Unit,
    onMemoryRecall: () -> Unit,
    onMemoryAdd: () -> Unit,
    onMemorySubtract: () -> Unit,
    onSendResultToLedger: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    val s = LocalAppStrings.current
    val effectiveSci = forcedScientificMode ?: state.scientificExpanded

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Control Strip: DEG/RAD, SCI toggle, Sound toggle, History button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (effectiveSci) {
                    FilterChip(
                        selected = true,
                        onClick = {
                            if (soundEnabled) soundPlayer.playMemoryOrToggle(view)
                            onToggleAngleMode()
                        },
                        label = {
                            Text(
                                text = if (state.angleMode == AngleMode.DEG) "DEG" else "RAD",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        modifier = Modifier.testTag("angle_mode_toggle")
                    )
                }
                if (forcedScientificMode == null) {
                    FilterChip(
                        selected = state.scientificExpanded,
                        onClick = {
                            if (soundEnabled) soundPlayer.playMemoryOrToggle(view)
                            onToggleScientific()
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Science,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = if (state.scientificExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Sci") },
                        modifier = Modifier.testTag("scientific_toggle")
                    )
                }
                Surface(
                    color = if (soundEnabled) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { onToggleSound() }
                        .testTag("calc_sound_toggle")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (soundEnabled) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = if (soundEnabled) "Mute dialpad sound" else "Enable dialpad sound",
                            tint = if (soundEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val numericCandidate = state.expression.toDoubleOrNull()
                    ?: state.livePreview.removePrefix("= ").toDoubleOrNull()
                if (numericCandidate != null && numericCandidate > 0.0) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                val cleaned = if (state.expression.toDoubleOrNull() != null) {
                                    state.expression
                                } else {
                                    state.livePreview.removePrefix("= ")
                                }
                                onSendResultToLedger(cleaned)
                            }
                            .testTag("send_to_khata_chip")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${s.useInPrefix} $currencySymbol",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (showHistoryButton) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onOpenHistory)
                            .testTag("calc_history_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = "Calculation history",
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "$historyCount",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                    }
                }
            }
        }

        // Display Tape Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.9f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.memoryValue != 0.0) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "M",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Text(
                        text = if (state.lastExpression.isNotEmpty()) "${state.lastExpression} =" else s.ready,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.End
                ) {
                    val exprScroll = rememberScrollState()
                    Text(
                        text = state.expression.ifEmpty { "0" },
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = if (state.expression.length > 14) 28.sp else 38.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier
                            .horizontalScroll(exprScroll)
                            .testTag("calc_display_expression")
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    val subLineText = state.errorText ?: state.livePreview.ifEmpty { " " }
                    val subLineColor = if (state.errorText != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    Text(
                        text = subLineText,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = subLineColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("calc_display_preview")
                    )
                }
            }
        }

        // Memory Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "MC" to onMemoryClear,
                "MR" to onMemoryRecall,
                "M+" to onMemoryAdd,
                "M−" to onMemorySubtract
            ).forEach { (label, action) ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (soundEnabled) soundPlayer.playMemoryOrToggle(view)
                            action()
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Scientific Pad
        AnimatedVisibility(visible = effectiveSci) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val sciRows = if (!secondSciPage) {
                    listOf(
                        listOf("2nd" to "PAGE", "sin" to "sin(", "cos" to "cos(", "tan" to "tan(", "ln" to "ln(", "log" to "log("),
                        listOf("√" to "√(", "x²" to "^2", "xʸ" to "^", "(" to "(", ")" to ")", "π" to "π")
                    )
                } else {
                    listOf(
                        listOf("1st" to "PAGE", "sin⁻¹" to "asin(", "cos⁻¹" to "acos(", "tan⁻¹" to "atan(", "eˣ" to "e^(", "10ˣ" to "10^("),
                        listOf("∛" to "∛(", "x³" to "^3", "1/x" to "RECIP", "|x|" to "abs(", "n!" to "!", "e" to "e")
                    )
                }
                sciRows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        row.forEach { (label, action) ->
                            val isPageBtn = action == "PAGE"
                            CalcKeyButton(
                                label = label,
                                containerColor = if (isPageBtn) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                                },
                                contentColor = if (isPageBtn) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                compact = true,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (soundEnabled) soundPlayer.playDigitOrSymbol(action, view)
                                    when (action) {
                                        "PAGE" -> onToggleSciPage()
                                        "RECIP" -> onReciprocal()
                                        else -> onInput(action)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                            )
                        }
                    }
                }
            }
        }

        // Standard Keypad (5 rows x 4 cols)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(2.1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CalcKeyButton(
                    label = "AC",
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (soundEnabled) soundPlayer.playClearOrBackspace(view)
                        onClear()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("calc_key_ac")
                )
                CalcKeyButton(
                    label = "±",
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (soundEnabled) soundPlayer.playDigitOrSymbol("±", view)
                        onToggleSign()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                CalcKeyButton(
                    label = "%",
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (soundEnabled) soundPlayer.playDigitOrSymbol("%", view)
                        onInput("%")
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                CalcKeyButton(
                    label = "÷",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (soundEnabled) soundPlayer.playDigitOrSymbol("÷", view)
                        onInput("÷")
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }

            val digitRows = listOf(
                listOf("7", "8", "9", "×"),
                listOf("4", "5", "6", "−"),
                listOf("1", "2", "3", "+")
            )
            digitRows.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEachIndexed { idx, symbol ->
                        val isOp = idx == 3
                        CalcKeyButton(
                            label = symbol,
                            containerColor = if (isOp) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            contentColor = if (isOp) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (soundEnabled) soundPlayer.playDigitOrSymbol(symbol, view)
                                onInput(symbol)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("calc_key_$symbol")
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (soundEnabled) soundPlayer.playClearOrBackspace(view)
                            onBackspace()
                        }
                        .testTag("calc_key_backspace")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                            contentDescription = "Backspace",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                CalcKeyButton(
                    label = "0",
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (soundEnabled) soundPlayer.playDigitOrSymbol("0", view)
                        onInput("0")
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("calc_key_0")
                )
                CalcKeyButton(
                    label = ".",
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (soundEnabled) soundPlayer.playDigitOrSymbol(".", view)
                        onInput(".")
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("calc_key_dot")
                )
                CalcKeyButton(
                    label = "=",
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (soundEnabled) soundPlayer.playEquals(view)
                        onEvaluate()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("calc_key_equals")
                )
            }
        }
    }
}

@Composable
private fun CalcKeyButton(
    label: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(if (compact) 12.dp else 16.dp),
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = if (compact) 0.dp else 1.dp,
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 12.dp else 16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = label,
                fontFamily = if (compact) JetBrainsMonoFontFamily else MaterialTheme.typography.titleLarge.fontFamily,
                fontSize = if (compact) 13.sp else 22.sp,
                fontWeight = if (compact) FontWeight.Medium else FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
fun HistoryLogPanel(
    historyState: UiState<SyncSnapshot<CalcHistoryEntry>>,
    currencySymbol: String,
    onUseHistoryItem: (CalcHistoryEntry, Boolean) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearAll: (List<CalcHistoryEntry>) -> Unit,
    onSendToLedger: (String) -> Unit
) {
    val s = LocalAppStrings.current
    Column(modifier = Modifier.fillMaxSize()) {
        val items = (historyState as? UiState.Success)?.data?.items.orEmpty()
        val pendingIds = (historyState as? UiState.Success)?.data?.pendingIds.orEmpty()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = s.calcHistoryTitle,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = s.calcHistorySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (items.isNotEmpty()) {
                TextButton(
                    onClick = { onClearAll(items) },
                    modifier = Modifier.testTag("clear_calc_history_button")
                ) {
                    Text(s.clearAll)
                }
            }
        }
        HorizontalDivider()

        when (historyState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("...", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(historyState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                if (items.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = s.noCalcYet,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = s.noCalcDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(items, key = { it.id }) { entry ->
                            val isPending = entry.id in pendingIds
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onUseHistoryItem(entry, true) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = entry.angleMode,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                            Icon(
                                                imageVector = if (isPending) Icons.Rounded.Sync else Icons.Rounded.CloudDone,
                                                contentDescription = if (isPending) "Pending sync" else "Synced",
                                                tint = if (isPending) {
                                                    MaterialTheme.colorScheme.tertiary
                                                } else {
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                                },
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = entry.expression,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "= ${entry.result}",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            TextButton(
                                                onClick = { onUseHistoryItem(entry, false) },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                Text(s.loadExpr, style = MaterialTheme.typography.labelSmall)
                                            }
                                            val asNum = entry.result.toDoubleOrNull()
                                            if (asNum != null && asNum > 0.0) {
                                                TextButton(
                                                    onClick = { onSendToLedger(entry.result) },
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                                ) {
                                                    Text(
                                                        "${s.useInPrefix} $currencySymbol (${s.toKhata})",
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    IconButton(
                                        onClick = { onDeleteEntry(entry.id) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete entry",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
