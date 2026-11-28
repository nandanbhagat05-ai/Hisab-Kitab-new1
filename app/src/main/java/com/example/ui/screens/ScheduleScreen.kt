package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CurrencyFormatter
import com.example.data.KhataParty
import com.example.data.PaymentSchedule
import com.example.data.ScheduleDirection
import com.example.data.SyncSnapshot
import com.example.domain.CalendarDate
import com.example.domain.DateAndAgeEngine
import com.example.domain.ScheduleFrequency
import com.example.ui.components.CalendarDatePickerModal
import com.example.ui.components.ClickableDateField
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PayableRose
import com.example.ui.theme.ReceivableEmerald
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    schedulesState: UiState<SyncSnapshot<PaymentSchedule>>,
    parties: List<KhataParty>,
    currencySymbol: String,
    onAddSchedule: (
        title: String,
        party: KhataParty?,
        amountRaw: String,
        direction: ScheduleDirection,
        frequency: ScheduleFrequency,
        customIntervalDays: Int,
        startDate: CalendarDate,
        totalInstallments: Int
    ) -> Boolean,
    onMarkSchedulePaid: (PaymentSchedule, List<KhataParty>) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var selectedTool by remember { mutableIntStateOf(0) } // 0 = Recurring Dues, 1 = Date Calc, 2 = Age Calc
    var showCreateScheduleSheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            SegmentedButton(
                selected = selectedTool == 0,
                onClick = { selectedTool = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                modifier = Modifier.testTag("tool_recurring_dues")
            ) {
                Text(s.schedulesTab)
            }
            SegmentedButton(
                selected = selectedTool == 1,
                onClick = { selectedTool = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                modifier = Modifier.testTag("tool_date_calc")
            ) {
                Text(s.dateCalcTab)
            }
            SegmentedButton(
                selected = selectedTool == 2,
                onClick = { selectedTool = 2 },
                shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                modifier = Modifier.testTag("tool_age_calc")
            ) {
                Text(s.ageCalcTab)
            }
        }

        when (selectedTool) {
            0 -> RecurringSchedulesPane(
                schedulesState = schedulesState,
                parties = parties,
                currencySymbol = currencySymbol,
                onOpenCreate = { showCreateScheduleSheet = true },
                onMarkPaid = { sched -> onMarkSchedulePaid(sched, parties) },
                onDelete = onDeleteSchedule,
                modifier = Modifier.weight(1f)
            )
            1 -> DateCalculatorPane(modifier = Modifier.weight(1f))
            2 -> AgeCalculatorPane(modifier = Modifier.weight(1f))
        }
    }

    if (showCreateScheduleSheet) {
        CreateScheduleSheet(
            currencySymbol = currencySymbol,
            parties = parties,
            onSave = onAddSchedule,
            onDismiss = { showCreateScheduleSheet = false }
        )
    }
}

@Composable
fun SchedulesTabContent(
    schedulesState: UiState<SyncSnapshot<PaymentSchedule>>,
    parties: List<KhataParty>,
    currencySymbol: String,
    onAddSchedule: (
        title: String,
        party: KhataParty?,
        amountRaw: String,
        direction: ScheduleDirection,
        frequency: ScheduleFrequency,
        customIntervalDays: Int,
        startDate: CalendarDate,
        totalInstallments: Int
    ) -> Boolean,
    onMarkSchedulePaid: (PaymentSchedule, List<KhataParty>) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateScheduleSheet by remember { mutableStateOf(false) }

    RecurringSchedulesPane(
        schedulesState = schedulesState,
        parties = parties,
        currencySymbol = currencySymbol,
        onOpenCreate = { showCreateScheduleSheet = true },
        onMarkPaid = { sched -> onMarkSchedulePaid(sched, parties) },
        onDelete = onDeleteSchedule,
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    )

    if (showCreateScheduleSheet) {
        CreateScheduleSheet(
            currencySymbol = currencySymbol,
            parties = parties,
            onSave = onAddSchedule,
            onDismiss = { showCreateScheduleSheet = false }
        )
    }
}

@Composable
private fun RecurringSchedulesPane(
    schedulesState: UiState<SyncSnapshot<PaymentSchedule>>,
    parties: List<KhataParty>,
    currencySymbol: String,
    onOpenCreate: () -> Unit,
    onMarkPaid: (PaymentSchedule) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = onOpenCreate,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("create_schedule_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(s.planRecurringBtn)
        }

        when (schedulesState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(schedulesState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val snap = schedulesState.data
                val schedules = snap.items
                if (schedules.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EventRepeat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(s.noSchedulesYet, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Set up EMIs, shop rent, supplier payouts, or customer collections with automatic next-due date calculation and one-tap HisabKitab logging.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    val today = CalendarDate.today()
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(schedules, key = { it.id }) { sched ->
                            val isPending = sched.id in snap.pendingIds
                            val dueDate = CalendarDate.fromIso(sched.nextDueDateIso) ?: today
                            val daysLeft = DateAndAgeEngine.daysBetween(today, dueDate)
                            val isReceivable = sched.directionEnum() == ScheduleDirection.RECEIVABLE
                            val statusBadgeText = when {
                                !sched.active -> "Completed"
                                daysLeft < 0L -> "Overdue by ${-daysLeft}d"
                                daysLeft == 0L -> "Due Today"
                                else -> "Due in ${daysLeft}d"
                            }
                            val statusColor = when {
                                !sched.active -> MaterialTheme.colorScheme.onSurfaceVariant
                                daysLeft < 0L -> PayableRose
                                daysLeft <= 3L -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.primary
                            }

                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(sched.title, style = MaterialTheme.typography.titleMedium)
                                                Icon(
                                                    imageVector = if (isPending) Icons.Rounded.Sync else Icons.Rounded.CloudDone,
                                                    contentDescription = null,
                                                    tint = if (isPending) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                            val subtitle = buildString {
                                                append(sched.frequencyEnum().label)
                                                if (sched.frequencyEnum() == ScheduleFrequency.CUSTOM_DAYS) {
                                                    append(" (${sched.customIntervalDays}d)")
                                                }
                                                if (!sched.partyName.isNullOrBlank()) {
                                                    append(" • ${sched.partyName}")
                                                }
                                            }
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Text(
                                            text = CurrencyFormatter.formatCents(sched.amountCents, currencySymbol),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isReceivable) ReceivableEmerald else PayableRose
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "Next: ${dueDate.formatDisplay()} (${dueDate.dayOfWeekName().take(3)})",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                            val progress = if (sched.totalInstallments > 0L) {
                                                "${sched.paidInstallments}/${sched.totalInstallments} installments"
                                            } else {
                                                "${sched.paidInstallments} logged • Ongoing"
                                            }
                                            Text(
                                                text = progress,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Surface(
                                            color = statusColor.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = statusBadgeText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = statusColor,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (sched.active) {
                                            Button(
                                                onClick = { onMarkPaid(sched) },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (isReceivable) ReceivableEmerald else MaterialTheme.colorScheme.primary
                                                ),
                                                modifier = Modifier.height(40.dp)
                                            ) {
                                                Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.size(6.dp))
                                                Text(
                                                    text = if (isReceivable) s.markReceivedLog else s.markPaidLog,
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                        } else {
                                            Spacer(Modifier.size(1.dp))
                                        }
                                        IconButton(
                                            onClick = { onDelete(sched.id) },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete schedule",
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateScheduleSheet(
    currencySymbol: String,
    parties: List<KhataParty>,
    onSave: (
        title: String,
        party: KhataParty?,
        amountRaw: String,
        direction: ScheduleDirection,
        frequency: ScheduleFrequency,
        customIntervalDays: Int,
        startDate: CalendarDate,
        totalInstallments: Int
    ) -> Boolean,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf(ScheduleDirection.PAYABLE) }
    var frequency by remember { mutableStateOf(ScheduleFrequency.MONTHLY) }
    var customDays by remember { mutableStateOf("30") }
    var installmentsText by remember { mutableStateOf("6") }
    var startDate by remember { mutableStateOf(CalendarDate.today()) }
    var selectedParty by remember { mutableStateOf<KhataParty?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val parsedInstallments = installmentsText.toIntOrNull()?.coerceIn(0, 360) ?: 0
    val parsedCustomDays = customDays.toIntOrNull()?.coerceIn(1, 3650) ?: 30
    val previewCount = if (parsedInstallments == 0) 4 else parsedInstallments.coerceAtMost(5)
    val previewDates = remember(startDate, frequency, parsedCustomDays, previewCount) {
        DateAndAgeEngine.generateRecurringSchedule(startDate, frequency, parsedCustomDays, previewCount)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Recurring Payment Planner", style = MaterialTheme.typography.titleLarge)

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = direction == ScheduleDirection.PAYABLE,
                    onClick = { direction = ScheduleDirection.PAYABLE },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text("Payable (Out)")
                }
                SegmentedButton(
                    selected = direction == ScheduleDirection.RECEIVABLE,
                    onClick = { direction = ScheduleDirection.RECEIVABLE },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text("Receivable (In)")
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80) },
                label = { Text("Schedule Name*") },
                placeholder = { Text("e.g., Shop Rent, Supplier EMI") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("schedule_title_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { input ->
                        val filtered = input.filter { it.isDigit() || it == '.' }
                        if (filtered.count { it == '.' } <= 1) amount = filtered
                    },
                    label = { Text("Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("schedule_amount_input")
                )

                OutlinedTextField(
                    value = installmentsText,
                    onValueChange = { installmentsText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Cycles (0=∞)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.9f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Frequency", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScheduleFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = frequency == freq,
                            onClick = { frequency = freq },
                            label = { Text(freq.label) }
                        )
                    }
                }
            }

            if (frequency == ScheduleFrequency.CUSTOM_DAYS) {
                OutlinedTextField(
                    value = customDays,
                    onValueChange = { customDays = it.filter(Char::isDigit).take(4) },
                    label = { Text("Repeat Every (Days)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            ClickableDateField(
                label = "First Due Date",
                date = startDate,
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth()
            )

            if (parties.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Link Party (Optional)", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedParty == null,
                            onClick = { selectedParty = null },
                            label = { Text("None") }
                        )
                        parties.forEach { party ->
                            FilterChip(
                                selected = selectedParty?.id == party.id,
                                onClick = { selectedParty = party },
                                label = { Text(party.name) }
                            )
                        }
                    }
                }
            }

            // Live Schedule Date Preview
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Calculated Upcoming Dates",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    previewDates.forEachIndexed { idx, d ->
                        Text(
                            text = "#${idx + 1}  ${d.formatDisplay()} (${d.dayOfWeekName().take(3)})",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                    val cents = CurrencyFormatter.parseAmountToCents(amount)
                    if (cents != null && parsedInstallments > 0) {
                        Text(
                            text = "Total Planned (${parsedInstallments}x): ${CurrencyFormatter.formatCents(cents * parsedInstallments, currencySymbol)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val ok = onSave(
                        title,
                        selectedParty,
                        amount,
                        direction,
                        frequency,
                        parsedCustomDays,
                        startDate,
                        parsedInstallments
                    )
                    if (ok) onDismiss()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_schedule_button")
            ) {
                Text("Save Recurring Schedule")
            }
        }
    }

    if (showDatePicker) {
        CalendarDatePickerModal(
            initialDate = startDate,
            onDateSelected = {
                startDate = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
fun DateCalculatorPane(modifier: Modifier = Modifier) {
    val s = LocalAppStrings.current
    val today = remember { CalendarDate.today() }
    var startDate by remember { mutableStateOf(today) }
    var endDate by remember { mutableStateOf(DateAndAgeEngine.addMonths(today, 1)) }
    var pickingStart by remember { mutableStateOf<Boolean?>(null) }

    // Offset Calculator state
    var offsetBaseDate by remember { mutableStateOf(today) }
    var pickingOffsetBase by remember { mutableStateOf(false) }
    var isAddOffset by remember { mutableStateOf(true) }
    var offsetYears by remember { mutableStateOf("0") }
    var offsetMonths by remember { mutableStateOf("1") }
    var offsetWeeks by remember { mutableStateOf("0") }
    var offsetDays by remember { mutableStateOf("0") }

    val diff = remember(startDate, endDate) {
        DateAndAgeEngine.calculateDifference(startDate, endDate)
    }

    val sign = if (isAddOffset) 1 else -1
    val offsetResult = remember(offsetBaseDate, isAddOffset, offsetYears, offsetMonths, offsetWeeks, offsetDays) {
        DateAndAgeEngine.addOffset(
            start = offsetBaseDate,
            years = sign * (offsetYears.toIntOrNull() ?: 0).coerceAtMost(200),
            months = sign * (offsetMonths.toIntOrNull() ?: 0).coerceAtMost(2400),
            weeks = sign * (offsetWeeks.toIntOrNull() ?: 0).coerceAtMost(5000),
            days = sign * (offsetDays.toIntOrNull() ?: 0).coerceAtMost(36500)
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Section 1: Date Difference
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.DateRange, null, tint = MaterialTheme.colorScheme.primary)
                    Text(s.dateDiffTitle, style = MaterialTheme.typography.titleMedium)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ClickableDateField(
                        label = s.startDate,
                        date = startDate,
                        onClick = { pickingStart = true },
                        modifier = Modifier.weight(1f),
                        testTag = "diff_start_date"
                    )
                    ClickableDateField(
                        label = s.endDate,
                        date = endDate,
                        onClick = { pickingStart = false },
                        modifier = Modifier.weight(1f),
                        testTag = "diff_end_date"
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${diff.years} yrs, ${diff.months} mos, ${diff.days} days",
                            style = MaterialTheme.typography.headlineMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("date_diff_result")
                        )
                        Text(
                            text = "Total Days: ${diff.totalDays}  •  Weeks: ${diff.totalWeeks}w ${diff.remainderDays}d  •  Weekdays (Mon–Fri): ${diff.businessDays}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Section 2: Add / Subtract Date Offset
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(s.addSubDuration, style = MaterialTheme.typography.titleMedium)

                ClickableDateField(
                    label = s.referenceDate,
                    date = offsetBaseDate,
                    onClick = { pickingOffsetBase = true },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isAddOffset,
                        onClick = { isAddOffset = true },
                        label = { Text("+ Add") }
                    )
                    FilterChip(
                        selected = !isAddOffset,
                        onClick = { isAddOffset = false },
                        label = { Text("− Subtract") }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = offsetYears,
                        onValueChange = { offsetYears = it.filter(Char::isDigit).take(3) },
                        label = { Text("Years") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = offsetMonths,
                        onValueChange = { offsetMonths = it.filter(Char::isDigit).take(3) },
                        label = { Text("Months") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = offsetWeeks,
                        onValueChange = { offsetWeeks = it.filter(Char::isDigit).take(3) },
                        label = { Text("Weeks") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = offsetDays,
                        onValueChange = { offsetDays = it.filter(Char::isDigit).take(4) },
                        label = { Text("Days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = s.targetDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "${offsetResult.formatDisplay()} (${offsetResult.dayOfWeekName()})",
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    if (pickingStart != null) {
        val isStart = pickingStart!!
        CalendarDatePickerModal(
            initialDate = if (isStart) startDate else endDate,
            onDateSelected = {
                if (isStart) startDate = it else endDate = it
                pickingStart = null
            },
            onDismiss = { pickingStart = null }
        )
    }

    if (pickingOffsetBase) {
        CalendarDatePickerModal(
            initialDate = offsetBaseDate,
            onDateSelected = {
                offsetBaseDate = it
                pickingOffsetBase = false
            },
            onDismiss = { pickingOffsetBase = false }
        )
    }
}

@Composable
fun AgeCalculatorPane(modifier: Modifier = Modifier) {
    val s = LocalAppStrings.current
    val today = remember { CalendarDate.today() }
    var birthDate by remember { mutableStateOf(CalendarDate(1998, 5, 15)) }
    var asOfDate by remember { mutableStateOf(today) }
    var pickingBirth by remember { mutableStateOf<Boolean?>(null) }

    val age = remember(birthDate, asOfDate) {
        DateAndAgeEngine.calculateAge(birthDate, asOfDate)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Cake, null, tint = MaterialTheme.colorScheme.primary)
                    Text(s.ageTitle, style = MaterialTheme.typography.titleMedium)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ClickableDateField(
                        label = s.dateOfBirth,
                        date = birthDate,
                        onClick = { pickingBirth = true },
                        modifier = Modifier.weight(1f),
                        testTag = "age_birth_date"
                    )
                    ClickableDateField(
                        label = s.asOfDate,
                        date = asOfDate,
                        onClick = { pickingBirth = false },
                        modifier = Modifier.weight(1f),
                        testTag = "age_asof_date"
                    )
                }

                if (age == null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Date of birth must be on or before the target date.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = s.exactAge,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${age.years} Years, ${age.months} Months, ${age.days} Days",
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.testTag("age_result_text")
                            )
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMiniCard(
                            label = s.totalMonths,
                            value = "${age.totalMonths}",
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = s.totalWeeks,
                            value = "${age.totalWeeks}",
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = s.totalDays,
                            value = "${age.totalDays}",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = s.nextBirthday,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = "${age.nextBirthdayDate.formatDisplay()} (${age.nextBirthdayDate.dayOfWeekName()})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            Text(
                                text = if (age.daysUntilNextBirthday == 0L) "Today!" else "In ${age.daysUntilNextBirthday}d",
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }
        }
    }

    if (pickingBirth != null) {
        val isBirth = pickingBirth!!
        CalendarDatePickerModal(
            initialDate = if (isBirth) birthDate else asOfDate,
            onDateSelected = {
                if (isBirth) birthDate = it else asOfDate = it
                pickingBirth = null
            },
            onDismiss = { pickingBirth = null }
        )
    }
}

@Composable
private fun StatMiniCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
