package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.LedgerTransaction
import com.example.data.PartyCategory
import com.example.data.TxType
import com.example.domain.CalendarDate
import com.example.share.ReceiptExportEngine
import com.example.ui.components.CalendarDatePickerModal
import com.example.ui.components.ShareStatementSheet
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PayableRose
import com.example.ui.theme.ReceivableEmerald

private val TX_CATEGORIES = listOf(
    "General", "Cash", "UPI", "Sales", "Supplies", "Rent", "Salary", "Bills", "Travel"
)

@Composable
fun AddPartyDialog(
    onAddParty: (name: String, phone: String?, category: PartyCategory, notes: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(PartyCategory.CUSTOMER) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.newPartyTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(80)
                        showError = false
                    },
                    label = { Text(s.partyNameLabel) },
                    placeholder = { Text("e.g., Sharma Traders") },
                    isError = showError && name.trim().isEmpty(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("party_name_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(s.accountType, style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PartyCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(30) },
                    label = { Text(s.phoneOptional) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(200) },
                    label = { Text(s.notesOptional) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        showError = true
                    } else {
                        onAddParty(name.trim(), phone.trim().ifEmpty { null }, category, notes.trim().ifEmpty { null })
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("confirm_add_party_button")
            ) {
                Text(s.createPartyBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(s.cancelBtn)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionSheet(
    currencySymbol: String,
    parties: List<KhataParty>,
    initialParty: KhataParty?,
    initialTxType: TxType,
    prefilledAmount: String?,
    onSave: (
        party: KhataParty?,
        txType: TxType,
        amountRaw: String,
        category: String,
        note: String?,
        txDateEpochMs: Long
    ) -> Boolean,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var txType by remember { mutableStateOf(initialTxType) }
    var amountText by remember { mutableStateOf(prefilledAmount ?: "") }
    var selectedParty by remember { mutableStateOf(initialParty) }
    var selectedCategory by remember { mutableStateOf("General") }
    var note by remember { mutableStateOf("") }
    var txDate by remember { mutableStateOf(CalendarDate.today()) }
    var showDatePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (selectedParty != null) {
                    "${selectedParty!!.name}"
                } else {
                    s.newEntryTitle
                },
                style = MaterialTheme.typography.titleLarge
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = txType == TxType.GAVE,
                    onClick = { txType = TxType.GAVE },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("tx_type_gave")
                ) {
                    Text(if (selectedParty != null) s.youGaveMinus else s.cashOutMinus)
                }
                SegmentedButton(
                    selected = txType == TxType.GOT,
                    onClick = { txType = TxType.GOT },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("tx_type_got")
                ) {
                    Text(if (selectedParty != null) s.youGotPlus else s.cashInPlus)
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    val filtered = input.filter { it.isDigit() || it == '.' }
                    if (filtered.count { it == '.' } <= 1) {
                        amountText = filtered
                    }
                },
                label = { Text("${s.amountLabel} ($currencySymbol)") },
                prefix = { Text("$currencySymbol ", fontFamily = JetBrainsMonoFontFamily) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_amount_input")
            )

            if (parties.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = s.linkToPartyOptional,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedParty == null,
                            onClick = { selectedParty = null },
                            label = { Text(s.cashbookOnly) }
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

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = s.categoryLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TX_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text(s.billItemNoteLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showDatePicker = true }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = "Select date",
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = txDate.formatDisplay(),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val ok = onSave(
                        selectedParty,
                        txType,
                        amountText,
                        selectedCategory,
                        note.trim().ifEmpty { null },
                        txDate.toLocalEpochMillis()
                    )
                    if (ok) onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (txType == TxType.GOT) ReceivableEmerald else PayableRose
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_transaction_button")
            ) {
                Text(
                    text = if (txType == TxType.GAVE) s.saveEntryGave else s.saveEntryGot,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }

    if (showDatePicker) {
        CalendarDatePickerModal(
            initialDate = txDate,
            onDateSelected = {
                txDate = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyDetailSheet(
    party: KhataParty,
    transactions: List<LedgerTransaction>,
    pendingIds: Set<String>,
    currencySymbol: String,
    onAddEntry: (TxType) -> Unit,
    onDeleteTransaction: (LedgerTransaction) -> Unit,
    onDeleteParty: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmDeleteParty by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = party.name.take(2).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column {
                        Text(party.name, style = MaterialTheme.typography.titleLarge)
                        val meta = listOfNotNull(party.categoryEnum().label, party.phone).joinToString(" • ")
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = { confirmDeleteParty = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete party",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = when {
                                party.netBalanceCents > 0 -> s.youWillGet
                                party.netBalanceCents < 0 -> s.youWillGive
                                else -> s.filterSettled
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = CurrencyFormatter.formatCents(kotlin.math.abs(party.netBalanceCents), currencySymbol),
                            style = MaterialTheme.typography.headlineMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = when {
                                party.netBalanceCents > 0 -> ReceivableEmerald
                                party.netBalanceCents < 0 -> PayableRose
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${s.youGaveBtn}: ${CurrencyFormatter.formatCents(party.totalGivenCents, currencySymbol)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                        Text(
                            text = "${s.youGotBtn}: ${CurrencyFormatter.formatCents(party.totalGotCents, currencySymbol)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onAddEntry(TxType.GAVE) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.ArrowUpward, null, tint = PayableRose, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(s.youGaveBtn, color = PayableRose)
                }
                Button(
                    onClick = { onAddEntry(TxType.GOT) },
                    colors = ButtonDefaults.buttonColors(containerColor = ReceivableEmerald),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.ArrowDownward, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(s.youGotBtn)
                }
            }

            OutlinedButton(
                onClick = { showShareSheet = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("share_party_statement_button")
            ) {
                Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(s.shareStatementBtn)
            }

            HorizontalDivider()

            Text(
                text = "${s.partyLedgerLabel} (${transactions.size})",
                style = MaterialTheme.typography.titleSmall
            )

            if (transactions.isEmpty()) {
                Text(
                    text = "No transactions recorded with ${party.name} yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(transactions, key = { it.id }) { tx ->
                        val isGot = tx.txTypeEnum() == TxType.GOT
                        val isPending = tx.id in pendingIds
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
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
                                        Text(
                                            text = if (isGot) s.youGotBtn else s.youGaveBtn,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isGot) ReceivableEmerald else PayableRose
                                        )
                                        Text(
                                            text = "• ${CalendarDate.fromLocalEpochMillis(tx.txDateEpochMs).formatDisplay()}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Icon(
                                            imageVector = if (isPending) Icons.Rounded.Sync else Icons.Rounded.CloudDone,
                                            contentDescription = null,
                                            tint = if (isPending) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    if (!tx.note.isNullOrBlank()) {
                                        Text(
                                            text = tx.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = CurrencyFormatter.formatCents(tx.amountCents, currencySymbol),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = if (isGot) ReceivableEmerald else PayableRose,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(
                                    onClick = { onDeleteTransaction(tx) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete transaction",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmDeleteParty) {
        AlertDialog(
            onDismissRequest = { confirmDeleteParty = false },
            title = { Text("${s.deleteBtn} ${party.name}?") },
            text = { Text("This removes ${party.name} and all ${transactions.size} linked entries from your Khatabook.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteParty = false
                        onDeleteParty()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(s.deleteBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteParty = false }) {
                    Text(s.cancelBtn)
                }
            }
        )
    }

    if (showShareSheet) {
        val docData = remember(party, transactions, currencySymbol) {
            ReceiptExportEngine.fromParty(party, transactions, currencySymbol)
        }
        ShareStatementSheet(
            data = docData,
            onMessage = onShowMessage,
            onDismiss = { showShareSheet = false }
        )
    }
}
