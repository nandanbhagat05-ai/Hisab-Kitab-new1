package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CurrencyFormatter
import com.example.domain.CashDenomination
import com.example.domain.CashDenominationEngine
import com.example.domain.CashTallyRow
import com.example.share.ReceiptExportEngine
import com.example.ui.components.CashCounterBottomDock
import com.example.ui.components.CurrencyNoteWithSteppers
import com.example.ui.components.ShareStatementSheet
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

@Composable
fun CashCounterScreen(
    currencySymbol: String,
    appLanguage: AppLanguage,
    counts: Map<Long, Int>,
    targetRaw: String,
    otherPlusRaw: String,
    otherMinusRaw: String,
    onCountChange: (denomCents: Long, newCount: Int) -> Unit,
    onIncrement: (denomCents: Long, delta: Int) -> Unit,
    onTargetChange: (String) -> Unit,
    onOtherPlusChange: (String) -> Unit,
    onOtherMinusChange: (String) -> Unit,
    onReset: () -> Unit,
    onSaveCashEntry: (isCashIn: Boolean, amountPlain: String, note: String, txDateEpochMs: Long) -> Unit,
    onViewEntries: () -> Unit,
    onSendToCalculator: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val s = LocalAppStrings.current
    val listState = rememberLazyListState()

    var showShareSheet by remember { mutableStateOf(false) }
    var selectedDateTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val summary = remember(currencySymbol, counts, targetRaw, otherPlusRaw, otherMinusRaw) {
        CashDenominationEngine.calculateSummary(
            currencySymbol = currencySymbol,
            counts = counts,
            targetRaw = targetRaw,
            otherPlusRaw = otherPlusRaw,
            otherMinusRaw = otherMinusRaw
        )
    }

    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
        }
        instance
    }
    DisposableEffect(tts) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val boardBg = Color(0xFF050A08)
    val headerBg = Color(0xFF0A2E22)
    val rowDivider = Color(0xFF14533C)
    val brightGold = Color(0xFFFACC15)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(boardBg)
    ) {
        // Top Tally Payer Strip (Yellow input box + Tally hint / live difference)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBg)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = brightGold,
                modifier = Modifier
                    .width(110.dp)
                    .height(34.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.weight(1f)
                    ) {
                        BasicTextField(
                            value = targetRaw,
                            onValueChange = { input ->
                                val filtered = input.filter { it.isDigit() || it == '.' }
                                if (filtered.count { it == '.' } <= 1) {
                                    onTargetChange(filtered.take(12))
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                color = Color(0xFF0E1411)
                            ),
                            cursorBrush = SolidColor(Color(0xFF064E3B)),
                            decorationBox = { inner ->
                                if (targetRaw.isEmpty()) {
                                    Text(
                                        text = "0",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF1A2420).copy(alpha = 0.65f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                inner()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cash_target_input")
                        )
                    }
                    if (targetRaw.isNotEmpty()) {
                        IconButton(
                            onClick = { onTargetChange("") },
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = s.clearBtn,
                                tint = Color(0xFF1A2420),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            if (summary.differenceCents == null) {
                Text(
                    text = "◀ ${s.enterAmountToTallyPayer}",
                    color = Color(0xFFDDE7E2),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                val diff = summary.differenceCents
                val (badgeBg, badgeText) = when {
                    diff == 0L -> Color(0xFF15803D) to "✓ ${s.exactMatch}"
                    diff > 0L -> Color(0xFF0369A1) to "${s.excessPrefix} +${CurrencyFormatter.formatCents(diff, currencySymbol)}"
                    else -> Color(0xFFB91C1C) to "${s.shortByPrefix} ${CurrencyFormatter.formatCents(abs(diff), currencySymbol)}"
                }
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = badgeText,
                        color = Color.White,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Adaptive Denomination List: fills full screen cleanly so all 9 notes show at once!
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val rowCount = summary.rows.size.coerceAtLeast(1)
            val rowHeight = (maxHeight / rowCount).coerceIn(33.dp, 46.dp)
            val noteHeight = (rowHeight - 4.dp).coerceIn(29.dp, 40.dp)
            val inputHeight = (rowHeight - 5.dp).coerceIn(28.dp, 38.dp)

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(vertical = 0.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(summary.rows, key = { it.denomination.cents }) { row ->
                    VisualDenominationRow(
                        row = row,
                        rowHeight = rowHeight,
                        noteHeight = noteHeight,
                        inputHeight = inputHeight,
                        dividerColor = rowDivider,
                        onCountChange = { newCount ->
                            onCountChange(row.denomination.cents, newCount)
                        },
                        onIncrement = { delta ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onIncrement(row.denomination.cents, delta)
                        }
                    )
                }
            }
        }

        // Online Amount / Other Plus & Other Minus Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF07130E))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            OtherAmountField(
                value = otherPlusRaw,
                onValueChange = onOtherPlusChange,
                placeholder = "${s.otherPlusHint} $currencySymbol",
                isPlus = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("cash_other_plus_input")
            )

            Text(
                text = "◀ ${s.onlineAmountLabel} ▶",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 12.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier
                    .width(84.dp)
                    .padding(horizontal = 2.dp)
            )

            OtherAmountField(
                value = otherMinusRaw,
                onValueChange = onOtherMinusChange,
                placeholder = s.otherMinusHint,
                isPlus = false,
                modifier = Modifier
                    .weight(1f)
                    .testTag("cash_other_minus_input")
            )
        }

        // Bottom Summary, Words, TTS, Save Out/In, View Entry, Date & Time, Receipt
        val hasAnyInput = summary.totalPieces > 0 ||
            targetRaw.isNotEmpty() ||
            otherPlusRaw.isNotEmpty() ||
            otherMinusRaw.isNotEmpty()

        CashCounterBottomDock(
            summary = summary,
            currencySymbol = currencySymbol,
            appLanguage = appLanguage,
            hasAnyInput = hasAnyInput,
            selectedDateTimeMs = selectedDateTimeMs,
            onDateTimeChange = { selectedDateTimeMs = it },
            onReset = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onReset()
            },
            onCopyBreakdown = {
                val text = CashDenominationEngine.formatShareableSummary(summary, currencySymbol)
                clipboard.setText(AnnotatedString(text))
                onShowMessage(s.cashBreakdownCopied)
            },
            onSpeakTotal = {
                if (ttsReady) {
                    val ttsLocale = when (appLanguage) {
                        AppLanguage.HINDI -> Locale("hi", "IN")
                        AppLanguage.MARATHI -> Locale("mr", "IN")
                        else -> Locale("en", "IN")
                    }
                    tts.language = ttsLocale
                    val textToSpeak = "${summary.amountInWords}. ${summary.totalPieces} ${s.pcsUnit}"
                    tts.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, null, "cash_total")
                } else {
                    onShowMessage(summary.amountInWords)
                }
            },
            onOpenShareSheet = { showShareSheet = true },
            onSaveOut = {
                if (summary.totalCents <= 0L) {
                    onShowMessage(s.enterCashFirstMsg)
                } else {
                    val plain = CashDenominationEngine.centsToPlainDecimal(summary.totalCents)
                    val note = CashDenominationEngine.formatLedgerNote(summary, currencySymbol)
                    onSaveCashEntry(false, plain, note, selectedDateTimeMs)
                }
            },
            onViewEntries = onViewEntries,
            onSaveIn = {
                if (summary.totalCents <= 0L) {
                    onShowMessage(s.enterCashFirstMsg)
                } else {
                    val plain = CashDenominationEngine.centsToPlainDecimal(summary.totalCents)
                    val note = CashDenominationEngine.formatLedgerNote(summary, currencySymbol)
                    onSaveCashEntry(true, plain, note, selectedDateTimeMs)
                }
            },
            onScrollTop = {
                scope.launch { listState.animateScrollToItem(0) }
            },
            onScrollBottom = {
                scope.launch {
                    val lastIdx = (summary.rows.size - 1).coerceAtLeast(0)
                    listState.animateScrollToItem(lastIdx)
                }
            },
            onSendToCalculator = {
                val plain = CashDenominationEngine.centsToPlainDecimal(summary.totalCents)
                onSendToCalculator(plain)
            }
        )
    }

    if (showShareSheet) {
        val docData = remember(summary, currencySymbol) {
            ReceiptExportEngine.fromCashTally(summary, currencySymbol)
        }
        ShareStatementSheet(
            data = docData,
            onMessage = onShowMessage,
            onDismiss = { showShareSheet = false }
        )
    }
}

@Composable
private fun VisualDenominationRow(
    row: CashTallyRow,
    rowHeight: Dp,
    noteHeight: Dp,
    inputHeight: Dp,
    dividerColor: Color,
    onCountChange: (Int) -> Unit,
    onIncrement: (Int) -> Unit
) {
    val active = row.count > 0
    val denomText = formatDenominationMultiplierLabel(row.denomination)
    val subtotalFormatted = CurrencyFormatter.formatCents(row.subtotalCents, "").trim()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .background(if (active) Color(0xFF0A1D15) else Color(0xFF050A08))
            .testTag("cash_row_${row.denomination.cents}")
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CurrencyNoteWithSteppers(
                denomination = row.denomination,
                count = row.count,
                onIncrement = onIncrement,
                noteHeight = noteHeight
            )

            Text(
                text = "$denomText ×",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.width(54.dp)
            )

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.White,
                border = if (active) BorderStroke(1.5.dp, Color(0xFFFACC15)) else null,
                modifier = Modifier
                    .width(66.dp)
                    .height(inputHeight)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    BasicTextField(
                        value = if (row.count == 0) "" else row.count.toString(),
                        onValueChange = { raw ->
                            val digits = raw.filter(Char::isDigit).take(6)
                            onCountChange(digits.toIntOrNull() ?: 0)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = Color(0xFF111815)
                        ),
                        cursorBrush = SolidColor(Color(0xFF064E3B)),
                        decorationBox = { inner ->
                            if (row.count == 0) {
                                Text(
                                    text = "0",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF6B7B74),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            inner()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .testTag("cash_qty_${row.denomination.cents}")
                    )
                }
            }

            Text(
                text = "= $subtotalFormatted",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 15.sp,
                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Bold,
                color = if (active) Color(0xFFFACC15) else Color(0xFFE5C14A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .testTag("cash_subtotal_${row.denomination.cents}")
            )
        }

        HorizontalDivider(
            color = dividerColor,
            thickness = 0.6.dp
        )
    }
}

private fun formatDenominationMultiplierLabel(denomination: CashDenomination): String {
    val clean = denomination.label
        .replace("₹", "")
        .replace("$", "")
        .replace("€", "")
        .replace("£", "")
    val num = clean.toIntOrNull()
    return if (num != null && num in 1..9) {
        String.format(Locale.US, "%02d", num)
    } else {
        clean
    }
}

@Composable
private fun OtherAmountField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isPlus: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        modifier = modifier.height(34.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 5.dp)
        ) {
            if (!isPlus) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(20.dp)
                        .background(Color(0xFFB71C28), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.weight(1f)
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = { input ->
                        val filtered = input.filter { it.isDigit() || it == '.' }
                        if (filtered.count { it == '.' } <= 1) {
                            onValueChange(filtered.take(10))
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = Color(0xFF111815)
                    ),
                    cursorBrush = SolidColor(Color(0xFF064E3B)),
                    decorationBox = { inner ->
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF54645E),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        inner()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (isPlus) {
                Spacer(Modifier.width(4.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(20.dp)
                        .background(Color(0xFF0E7C5B), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}
