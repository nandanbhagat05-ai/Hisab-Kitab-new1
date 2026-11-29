package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CurrencyFormatter
import com.example.domain.CashTallySummary
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashCounterBottomDock(
    summary: CashTallySummary,
    currencySymbol: String,
    appLanguage: AppLanguage,
    hasAnyInput: Boolean,
    selectedDateTimeMs: Long,
    onDateTimeChange: (Long) -> Unit,
    onReset: () -> Unit,
    onCopyBreakdown: () -> Unit,
    onSpeakTotal: () -> Unit,
    onOpenShareSheet: () -> Unit,
    onSaveOut: () -> Unit,
    onViewEntries: () -> Unit,
    onSaveIn: () -> Unit,
    onScrollTop: () -> Unit,
    onScrollBottom: () -> Unit,
    onSendToCalculator: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val locale = remember(appLanguage) {
        when (appLanguage) {
            AppLanguage.HINDI -> Locale("hi", "IN")
            AppLanguage.MARATHI -> Locale("mr", "IN")
            else -> Locale.ENGLISH
        }
    }
    val dateFormatted = remember(selectedDateTimeMs) {
        SimpleDateFormat("dd/MM/yyyy", Locale.ENGLISH).format(Date(selectedDateTimeMs))
    }
    val timeFormatted = remember(selectedDateTimeMs) {
        SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date(selectedDateTimeMs)).lowercase(Locale.ENGLISH)
    }
    val weekdayLocal = remember(selectedDateTimeMs, locale) {
        SimpleDateFormat("EEEE", locale).format(Date(selectedDateTimeMs))
    }
    val weekdayShort = remember(selectedDateTimeMs) {
        SimpleDateFormat("EEE", Locale.ENGLISH).format(Date(selectedDateTimeMs))
    }

    val darkEmerald = Color(0xFF064E3B)
    val deepMaroon = Color(0xFF7F1D1D)
    val brightGold = Color(0xFFFACC15)

    Surface(
        color = Color(0xFFF4F8F5),
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Row 1: Clear | Total Notes (N) | Grand Total (₹) | Copy List
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = darkEmerald,
                    modifier = Modifier
                        .size(width = 40.dp, height = 36.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .clickable(enabled = hasAnyInput, onClick = onReset)
                        .testTag("cash_reset_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear cash counter",
                            tint = if (hasAnyInput) Color.White else Color.White.copy(alpha = 0.45f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // N (Total Pieces) pill
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = Color(0xFFFEF9DB),
                    border = BorderStroke(1.dp, Color(0xFF9EB5A8)),
                    modifier = Modifier
                        .weight(0.75f)
                        .height(36.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "N",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = darkEmerald
                        )
                        Text(
                            text = summary.totalPieces.toString(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = Color(0xFF111815),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("cash_total_pieces")
                        )
                    }
                }

                // Grand Total pill (Bright Yellow)
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = brightGold,
                    border = BorderStroke(1.2.dp, darkEmerald),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(36.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = currencySymbol,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = darkEmerald
                        )
                        Text(
                            text = CurrencyFormatter.formatCents(summary.totalCents, "").trim(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = Color(0xFF0A1410),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("cash_grand_total")
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = darkEmerald,
                    modifier = Modifier
                        .size(width = 40.dp, height = 36.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .clickable(onClick = onCopyBreakdown)
                        .testTag("cash_copy_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                            contentDescription = "Copy cash breakdown",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Row 2: Speaker (TTS) | Amount in Words | Share
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .background(Color.White, RoundedCornerShape(7.dp))
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onSpeakTotal,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("cash_speak_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = s.speakAmountDesc,
                        tint = Color(0xFF111815),
                        modifier = Modifier.size(19.dp)
                    )
                }

                Text(
                    text = summary.amountInWords,
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF111815),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                )

                IconButton(
                    onClick = onOpenShareSheet,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("cash_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share cash slip as JPG or PDF",
                        tint = Color(0xFF111815),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Row 3: Save Out | View Entry | Save In | ↑ | ↓
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onSaveOut,
                    colors = ButtonDefaults.buttonColors(containerColor = deepMaroon),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 5.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .testTag("cash_save_out_button")
                ) {
                    Text(
                        text = s.saveOutBtn,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onViewEntries,
                    colors = ButtonDefaults.buttonColors(containerColor = darkEmerald),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 5.dp),
                    modifier = Modifier
                        .weight(1.05f)
                        .height(34.dp)
                        .testTag("cash_view_entry_button")
                ) {
                    Text(
                        text = s.viewEntryBtn,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onSaveIn,
                    colors = ButtonDefaults.buttonColors(containerColor = darkEmerald),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 5.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .testTag("cash_save_in_button")
                ) {
                    Text(
                        text = s.saveInBtn,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = darkEmerald,
                    modifier = Modifier
                        .size(width = 32.dp, height = 34.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .clickable(onClick = onScrollTop)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "Scroll to top denomination",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = darkEmerald,
                    modifier = Modifier
                        .size(width = 32.dp, height = 34.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .clickable(onClick = onScrollBottom)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = "Scroll to bottom denomination",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = Color(0xFFD5E2DA), thickness = 0.6.dp)

            // Row 4: Date & Time Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = darkEmerald,
                        modifier = Modifier
                            .size(15.dp)
                            .clickable { onDateTimeChange(System.currentTimeMillis()) }
                    )
                    Text(
                        text = weekdayLocal,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF1F2D27),
                        maxLines = 1
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .clickable { showDatePicker = true }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = dateFormatted,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0E1B16)
                    )
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Change date",
                        tint = darkEmerald,
                        modifier = Modifier.size(11.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .clickable { showTimePicker = true }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = timeFormatted,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0E1B16)
                    )
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Change time",
                        tint = darkEmerald,
                        modifier = Modifier.size(11.dp)
                    )
                }

                Text(
                    text = weekdayShort,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF3E5249)
                )
            }

            // Row 5: Bottom Action Strip (Receipt | Income - Expense | To Calc)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onOpenShareSheet,
                    colors = ButtonDefaults.buttonColors(containerColor = darkEmerald),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(34.dp)
                ) {
                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(14.dp), tint = Color.White)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = s.receiptBtn,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onViewEntries,
                    colors = ButtonDefaults.buttonColors(containerColor = darkEmerald),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .height(34.dp)
                        .testTag("cash_send_to_khata")
                ) {
                    Text(
                        text = s.incomeExpenseBtn,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onSendToCalculator,
                    enabled = summary.totalCents != 0L,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = darkEmerald,
                        disabledContainerColor = darkEmerald.copy(alpha = 0.45f)
                    ),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(34.dp)
                        .testTag("cash_send_to_calc")
                ) {
                    Icon(Icons.Rounded.Calculate, null, modifier = Modifier.size(14.dp), tint = Color.White)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = s.toCalc,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDateTimeMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = datePickerState.selectedDateMillis
                        if (picked != null) {
                            val currentCal = Calendar.getInstance().apply { timeInMillis = selectedDateTimeMs }
                            val pickedCal = Calendar.getInstance().apply { timeInMillis = picked }
                            currentCal.set(
                                pickedCal.get(Calendar.YEAR),
                                pickedCal.get(Calendar.MONTH),
                                pickedCal.get(Calendar.DAY_OF_MONTH)
                            )
                            onDateTimeChange(currentCal.timeInMillis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(s.doneBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(s.cancelBtn)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val initCal = remember(selectedDateTimeMs) {
            Calendar.getInstance().apply { timeInMillis = selectedDateTimeMs }
        }
        val timePickerState = rememberTimePickerState(
            initialHour = initCal.get(Calendar.HOUR_OF_DAY),
            initialMinute = initCal.get(Calendar.MINUTE),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val updatedCal = Calendar.getInstance().apply {
                            timeInMillis = selectedDateTimeMs
                            set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                            set(Calendar.MINUTE, timePickerState.minute)
                        }
                        onDateTimeChange(updatedCal.timeInMillis)
                        showTimePicker = false
                    }
                ) {
                    Text(s.doneBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(s.cancelBtn)
                }
            },
            text = {
                TimePicker(state = timePickerState)
            }
        )
    }
}
