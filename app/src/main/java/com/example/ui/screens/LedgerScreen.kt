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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CurrencyFormatter
import com.example.data.KhataParty
import com.example.data.LedgerTransaction
import com.example.data.PartyCategory
import com.example.data.SyncSnapshot
import com.example.data.TxType
import com.example.domain.CalendarDate
import com.example.domain.DateAndAgeEngine
import com.example.share.ReceiptExportEngine
import com.example.ui.components.ShareStatementSheet
import com.example.ui.components.SyncStatusChip
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PayableRose
import com.example.ui.theme.ReceivableEmerald
import com.example.ui.viewmodel.LedgerSummary
import com.example.ui.viewmodel.UiState
import kotlin.math.abs

private enum class PartyFilter {
    ALL,
    TO_GET,
    TO_GIVE,
    SETTLED;

    fun localizedLabel(s: AppStrings): String = when (this) {
        ALL -> s.filterAll
        TO_GET -> s.filterToReceive
        TO_GIVE -> s.filterToPay
        SETTLED -> s.filterSettled
    }
}

private enum class CashbookFilter {
    ALL,
    CASH_IN,
    CASH_OUT;

    fun localizedLabel(s: AppStrings): String = when (this) {
        ALL -> s.filterAll
        CASH_IN -> s.filterCashIn
        CASH_OUT -> s.filterCashOut
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerScreen(
    summary: LedgerSummary,
    partiesState: UiState<SyncSnapshot<KhataParty>>,
    transactionsState: UiState<SyncSnapshot<LedgerTransaction>>,
    isOnline: Boolean,
    isCloudSignedIn: Boolean = false,
    isSyncing: Boolean = false,
    onOpenSyncSettings: () -> Unit = {},
    currencySymbol: String,
    prefilledAmountFromCalc: String?,
    onConsumePrefilledAmount: () -> Unit,
    onAddParty: (name: String, phone: String?, category: PartyCategory, notes: String?) -> Unit,
    onDeleteParty: (KhataParty, List<LedgerTransaction>) -> Unit,
    onAddTransaction: (
        party: KhataParty?,
        txType: TxType,
        amountRaw: String,
        category: String,
        note: String?,
        txDateEpochMs: Long
    ) -> Boolean,
    onDeleteTransaction: (LedgerTransaction) -> Unit,
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0 = Khatabook, 1 = HisabKitab
    var searchQuery by remember { mutableStateOf("") }
    var partyFilter by remember { mutableStateOf(PartyFilter.ALL) }
    var cashbookFilter by remember { mutableStateOf(CashbookFilter.ALL) }

    var showAddPartyDialog by remember { mutableStateOf(false) }
    var showShareLedgerSheet by remember { mutableStateOf(false) }
    var txSheetConfig by remember { mutableStateOf<Triple<KhataParty?, TxType, String?>?>(null) }
    var activePartyId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(prefilledAmountFromCalc) {
        if (!prefilledAmountFromCalc.isNullOrBlank()) {
            txSheetConfig = Triple(null, TxType.GAVE, prefilledAmountFromCalc)
            onConsumePrefilledAmount()
        }
    }

    val partiesSnap = (partiesState as? UiState.Success)?.data ?: SyncSnapshot()
    val txSnap = (transactionsState as? UiState.Success)?.data ?: SyncSnapshot()
    val parties = partiesSnap.items
    val transactions = txSnap.items

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Balance & Sync Overview Card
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
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                MaterialTheme.colorScheme.surface
                            )
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = s.khataTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { showShareLedgerSheet = true },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("share_ledger_report_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share ledger as WhatsApp JPG or PDF",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            SyncStatusChip(
                                isOnline = isOnline,
                                pendingSyncCount = summary.pendingSyncCount,
                                isCloudSignedIn = isCloudSignedIn,
                                isSyncing = isSyncing,
                                onClick = onOpenSyncSettings
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = s.youWillGet,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = CurrencyFormatter.formatCents(summary.totalReceivableCents, currencySymbol),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = ReceivableEmerald,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = s.youWillGive,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = CurrencyFormatter.formatCents(summary.totalPayableCents, currencySymbol),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = PayableRose,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${s.todayIn}: ${CurrencyFormatter.formatCents(summary.todayCashInCents, currencySymbol)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = ReceivableEmerald
                        )
                        Text(
                            text = "${s.todayOut}: ${CurrencyFormatter.formatCents(summary.todayCashOutCents, currencySymbol)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = PayableRose
                        )
                    }
                }
            }
        }

        // Sub-Tab Switcher
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = selectedSubTab == 0,
                onClick = { selectedSubTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.testTag("tab_khatabook")
            ) {
                Text("${s.tabKhatabook} (${parties.size})")
            }
            SegmentedButton(
                selected = selectedSubTab == 1,
                onClick = { selectedSubTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.testTag("tab_hisabkitab")
            ) {
                Text("${s.tabHisabKitab} (${transactions.size})")
            }
        }

        // Quick Action Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (selectedSubTab == 0) {
                Button(
                    onClick = { showAddPartyDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("add_party_button")
                ) {
                    Icon(Icons.Rounded.PersonAdd, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(s.addParty)
                }
                OutlinedButton(
                    onClick = { txSheetConfig = Triple(null, TxType.GAVE, null) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_entry_button")
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(s.quickEntry)
                }
            } else {
                OutlinedButton(
                    onClick = { txSheetConfig = Triple(null, TxType.GAVE, null) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("cash_out_button")
                ) {
                    Icon(Icons.Rounded.ArrowUpward, null, tint = PayableRose, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(s.cashOut, color = PayableRose)
                }
                Button(
                    onClick = { txSheetConfig = Triple(null, TxType.GOT, null) },
                    colors = ButtonDefaults.buttonColors(containerColor = ReceivableEmerald),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("cash_in_button")
                ) {
                    Icon(Icons.Rounded.ArrowDownward, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(s.cashIn)
                }
            }
        }

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(if (selectedSubTab == 0) s.searchPartiesHint else s.searchTxHint)
            },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (selectedSubTab == 0) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PartyFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = partyFilter == filter,
                        onClick = { partyFilter = filter },
                        label = { Text(filter.localizedLabel(s)) }
                    )
                }
            }

            when (partiesState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(partiesState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    val filteredParties = parties.filter { party ->
                        val matchesSearch = searchQuery.isBlank() ||
                            party.name.contains(searchQuery, ignoreCase = true) ||
                            (party.phone?.contains(searchQuery, ignoreCase = true) == true)
                        val matchesFilter = when (partyFilter) {
                            PartyFilter.ALL -> true
                            PartyFilter.TO_GET -> party.netBalanceCents > 0L
                            PartyFilter.TO_GIVE -> party.netBalanceCents < 0L
                            PartyFilter.SETTLED -> party.netBalanceCents == 0L
                        }
                        matchesSearch && matchesFilter
                    }

                    if (filteredParties.isEmpty()) {
                        EmptyLedgerCard(
                            title = if (parties.isEmpty()) s.startKhatabook else s.noMatchingParties,
                            subtitle = if (parties.isEmpty()) s.startKhatabookDesc else s.tryClearingSearch
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(filteredParties, key = { it.id }) { party ->
                                PartyCard(
                                    party = party,
                                    isPending = party.id in partiesSnap.pendingIds,
                                    currencySymbol = currencySymbol,
                                    onClick = { activePartyId = party.id }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CashbookFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = cashbookFilter == filter,
                        onClick = { cashbookFilter = filter },
                        label = { Text(filter.localizedLabel(s)) }
                    )
                }
            }

            when (transactionsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(transactionsState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    val filteredTx = transactions.filter { tx ->
                        val matchesSearch = searchQuery.isBlank() ||
                            tx.category.contains(searchQuery, ignoreCase = true) ||
                            (tx.note?.contains(searchQuery, ignoreCase = true) == true) ||
                            (tx.partyName?.contains(searchQuery, ignoreCase = true) == true)
                        val matchesType = when (cashbookFilter) {
                            CashbookFilter.ALL -> true
                            CashbookFilter.CASH_IN -> tx.txTypeEnum() == TxType.GOT
                            CashbookFilter.CASH_OUT -> tx.txTypeEnum() == TxType.GAVE
                        }
                        matchesSearch && matchesType
                    }

                    if (filteredTx.isEmpty()) {
                        EmptyLedgerCard(
                            title = if (transactions.isEmpty()) s.noHisabEntries else s.noMatchingTx,
                            subtitle = s.tapCashInOutDesc
                        )
                    } else {
                        val todayIso = CalendarDate.today().toIso()
                        val yesterdayIso = DateAndAgeEngine.addDays(CalendarDate.today(), -1).toIso()
                        val grouped = filteredTx.groupBy {
                            CalendarDate.fromLocalEpochMillis(it.txDateEpochMs).toIso()
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            grouped.forEach { (dateIso, dayTxs) ->
                                val dayTitle = when (dateIso) {
                                    todayIso -> s.todayLabel
                                    yesterdayIso -> s.yesterdayLabel
                                    else -> CalendarDate.fromIso(dateIso)?.formatDisplay() ?: dateIso
                                }
                                val dayNet = dayTxs.sumOf {
                                    if (it.txTypeEnum() == TxType.GOT) it.amountCents else -it.amountCents
                                }
                                item(key = "header_$dateIso") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = dayTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Net ${CurrencyFormatter.formatCents(dayNet, currencySymbol, includeSign = true)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = if (dayNet >= 0) ReceivableEmerald else PayableRose
                                        )
                                    }
                                }
                                items(dayTxs, key = { it.id }) { tx ->
                                    TransactionRowCard(
                                        tx = tx,
                                        isPending = tx.id in txSnap.pendingIds,
                                        currencySymbol = currencySymbol,
                                        onDelete = { onDeleteTransaction(tx) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddPartyDialog) {
        AddPartyDialog(
            onAddParty = onAddParty,
            onDismiss = { showAddPartyDialog = false }
        )
    }

    val currentSheet = txSheetConfig
    if (currentSheet != null) {
        AddTransactionSheet(
            currencySymbol = currencySymbol,
            parties = parties,
            initialParty = currentSheet.first,
            initialTxType = currentSheet.second,
            prefilledAmount = currentSheet.third,
            onSave = onAddTransaction,
            onDismiss = { txSheetConfig = null }
        )
    }

    val selectedParty = activePartyId?.let { id -> parties.firstOrNull { it.id == id } }
    if (selectedParty != null) {
        val partyTxs = transactions.filter { it.partyId == selectedParty.id }
        PartyDetailSheet(
            party = selectedParty,
            transactions = partyTxs,
            pendingIds = txSnap.pendingIds,
            currencySymbol = currencySymbol,
            onAddEntry = { type ->
                txSheetConfig = Triple(selectedParty, type, null)
            },
            onDeleteTransaction = onDeleteTransaction,
            onDeleteParty = {
                onDeleteParty(selectedParty, partyTxs)
                activePartyId = null
            },
            onShowMessage = onShowMessage,
            onDismiss = { activePartyId = null }
        )
    }

    if (showShareLedgerSheet) {
        val docData = remember(summary, transactions, currencySymbol) {
            ReceiptExportEngine.fromLedger(summary, transactions, currencySymbol)
        }
        ShareStatementSheet(
            data = docData,
            onMessage = onShowMessage,
            onDismiss = { showShareLedgerSheet = false }
        )
    }
}

@Composable
private fun PartyCard(
    party: KhataParty,
    isPending: Boolean,
    currencySymbol: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("party_card_${party.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = party.name.take(2).uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = party.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = if (isPending) Icons.Rounded.Sync else Icons.Rounded.CloudDone,
                        contentDescription = if (isPending) "Pending sync" else "Synced",
                        tint = if (isPending) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = listOfNotNull(party.categoryEnum().label, party.phone).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val s = LocalAppStrings.current
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyFormatter.formatCents(abs(party.netBalanceCents), currencySymbol),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        party.netBalanceCents > 0L -> ReceivableEmerald
                        party.netBalanceCents < 0L -> PayableRose
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Text(
                    text = when {
                        party.netBalanceCents > 0L -> s.youllGetShort
                        party.netBalanceCents < 0L -> s.youllGiveShort
                        else -> s.filterSettled
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TransactionRowCard(
    tx: LedgerTransaction,
    isPending: Boolean,
    currencySymbol: String,
    onDelete: () -> Unit
) {
    val isGot = tx.txTypeEnum() == TxType.GOT
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (isGot) ReceivableEmerald.copy(alpha = 0.14f)
                        else PayableRose.copy(alpha = 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isGot) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = if (isGot) ReceivableEmerald else PayableRose,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = tx.partyName ?: tx.category,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = tx.category,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                    Icon(
                        imageVector = if (isPending) Icons.Rounded.Sync else Icons.Rounded.CloudDone,
                        contentDescription = null,
                        tint = if (isPending) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        modifier = Modifier.size(13.dp)
                    )
                }
                if (!tx.note.isNullOrBlank()) {
                    Text(
                        text = tx.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = (if (isGot) "+" else "-") + CurrencyFormatter.formatCents(tx.amountCents, currencySymbol),
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = if (isGot) ReceivableEmerald else PayableRose
            )

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete transaction",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyLedgerCard(title: String, subtitle: String) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AccountBalanceWallet,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(42.dp)
            )
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
