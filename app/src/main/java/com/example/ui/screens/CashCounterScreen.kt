package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CurrencyFormatter
import com.example.domain.CashDenominationEngine
import com.example.domain.CashTallyRow
import com.example.share.ReceiptExportEngine
import com.example.ui.components.ShareStatementSheet
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PayableRose
import com.example.ui.theme.ReceivableEmerald
import kotlin.math.abs

@Composable
fun CashCounterScreen(
    currencySymbol: String,
    counts: Map<Long, Int>,
    targetRaw: String,
    onCountChange: (denomCents: Long, newCount: Int) -> Unit,
    onIncrement: (denomCents: Long, delta: Int) -> Unit,
    onTargetChange: (String) -> Unit,
    onReset: () -> Unit,
    onSendToLedger: (String) -> Unit,
    onSendToCalculator: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val s = LocalAppStrings.current
    var showShareSheet by remember { mutableStateOf(false) }

    val summary = remember(currencySymbol, counts, targetRaw) {
        CashDenominationEngine.calculateSummary(currencySymbol, counts, targetRaw)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Hero Summary Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                MaterialTheme.colorScheme.surface
                            )
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Payments,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = s.cashCounterTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "${summary.totalPieces} ${s.pcsUnit}",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("cash_total_pieces")
                            )
                        }
                    }

                    Text(
                        text = CurrencyFormatter.formatCents(summary.totalCents, currencySymbol),
                        style = MaterialTheme.typography.displaySmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("cash_grand_total")
                    )

                    Text(
                        text = summary.amountInWords,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    AnimatedVisibility(visible = summary.differenceCents != null) {
                        val diff = summary.differenceCents ?: 0L
                        val diffColor = when {
                            diff == 0L -> ReceivableEmerald
                            diff > 0L -> MaterialTheme.colorScheme.primary
                            else -> PayableRose
                        }
                        val diffText = when {
                            diff == 0L -> s.exactMatch
                            diff > 0L -> "${s.excessPrefix} +${CurrencyFormatter.formatCents(diff, currencySymbol)}"
                            else -> "${s.shortByPrefix} ${CurrencyFormatter.formatCents(abs(diff), currencySymbol)}"
                        }
                        Surface(
                            color = diffColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = diffText,
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = diffColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Quick action buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val plain = CashDenominationEngine.centsToPlainDecimal(summary.totalCents)
                                onSendToLedger(plain)
                            },
                            enabled = summary.totalCents > 0L,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1.25f)
                                .height(46.dp)
                                .testTag("cash_send_to_khata")
                        ) {
                            Icon(Icons.Rounded.AccountBalanceWallet, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(s.toKhata, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                val plain = CashDenominationEngine.centsToPlainDecimal(summary.totalCents)
                                onSendToCalculator(plain)
                            },
                            enabled = summary.totalCents > 0L,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("cash_send_to_calc")
                        ) {
                            Icon(Icons.Rounded.Calculate, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(5.dp))
                            Text(s.toCalc, maxLines = 1)
                        }

                        IconButton(
                            onClick = { showShareSheet = true },
                            enabled = summary.totalCents > 0L,
                            modifier = Modifier
                                .size(46.dp)
                                .testTag("cash_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share cash slip as JPG or PDF",
                                tint = if (summary.totalCents > 0L) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                }
                            )
                        }

                        IconButton(
                            onClick = {
                                val text = CashDenominationEngine.formatShareableSummary(summary, currencySymbol)
                                clipboard.setText(AnnotatedString(text))
                                onShowMessage(s.cashBreakdownCopied)
                            },
                            enabled = summary.totalCents > 0L,
                            modifier = Modifier
                                .size(46.dp)
                                .testTag("cash_copy_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy cash breakdown"
                            )
                        }

                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onReset()
                            },
                            enabled = summary.totalPieces > 0 || targetRaw.isNotEmpty(),
                            modifier = Modifier
                                .size(46.dp)
                                .testTag("cash_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear cash counter",
                                tint = if (summary.totalPieces > 0 || targetRaw.isNotEmpty()) {
                                    PayableRose
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Optional Target Cash Compare Field
        OutlinedTextField(
            value = targetRaw,
            onValueChange = { input ->
                val filtered = input.filter { it.isDigit() || it == '.' }
                if (filtered.count { it == '.' } <= 1) {
                    onTargetChange(filtered.take(12))
                }
            },
            label = { Text("${s.expectedTargetCash} ($currencySymbol)") },
            prefix = { Text("$currencySymbol ", fontFamily = JetBrainsMonoFontFamily) },
            trailingIcon = {
                if (targetRaw.isNotEmpty()) {
                    TextButton(onClick = { onTargetChange("") }) {
                        Text(s.clearBtn)
                    }
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cash_target_input")
        )

        // Denomination List
        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(summary.rows, key = { it.denomination.cents }) { row ->
                DenominationRowCard(
                    row = row,
                    currencySymbol = currencySymbol,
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
private fun DenominationRowCard(
    row: CashTallyRow,
    currencySymbol: String,
    onCountChange: (Int) -> Unit,
    onIncrement: (Int) -> Unit
) {
    val active = row.count > 0
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        tonalElevation = if (active) 2.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cash_row_${row.denomination.cents}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Denomination Badge
            Surface(
                color = if (row.denomination.isCoin) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                shape = if (row.denomination.isCoin) CircleShape else RoundedCornerShape(10.dp),
                modifier = Modifier.widthIn(min = 66.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = row.denomination.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (row.denomination.isCoin) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        }
                    )
                }
            }

            // Stepper & Direct Quantity Input
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                ) {
                    IconButton(
                        onClick = { onIncrement(-1) },
                        enabled = row.count > 0,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("cash_minus_${row.denomination.cents}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Decrease ${row.denomination.label}",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier
                        .width(56.dp)
                        .height(42.dp)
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
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            decorationBox = { innerTextField ->
                                if (row.count == 0) {
                                    Text(
                                        text = "0",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                innerTextField()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .testTag("cash_qty_${row.denomination.cents}")
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                ) {
                    IconButton(
                        onClick = { onIncrement(1) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("cash_plus_${row.denomination.cents}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Increase ${row.denomination.label}",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Line Subtotal
            Text(
                text = CurrencyFormatter.formatCents(row.subtotalCents, currencySymbol),
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .testTag("cash_subtotal_${row.denomination.cents}")
            )
        }
    }
}
