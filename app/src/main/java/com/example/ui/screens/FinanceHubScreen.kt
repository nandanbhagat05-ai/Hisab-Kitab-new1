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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.KhataParty
import com.example.data.LedgerTransaction
import com.example.data.PaymentSchedule
import com.example.data.ScheduleDirection
import com.example.data.SyncSnapshot
import com.example.data.TxType
import com.example.domain.CalendarDate
import com.example.domain.ScheduleFrequency
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.viewmodel.LedgerSummary
import com.example.ui.viewmodel.UiState

enum class FinanceTool(val label: String) {
    KHATA("Khata & Hisab"),
    CASH_COUNT("Cash Count"),
    GST("GST"),
    DISCOUNT_PROFIT("Discount & Profit"),
    EMI_SIP_FD("EMI / SIP / FD"),
    SPLIT_BILL("Split Bill"),
    SCHEDULES("Schedules");

    fun localizedLabel(s: AppStrings): String = when (this) {
        KHATA -> s.toolKhata
        CASH_COUNT -> s.toolCashCount
        GST -> s.toolGst
        DISCOUNT_PROFIT -> s.toolDiscountProfit
        EMI_SIP_FD -> s.toolEmiSipFd
        SPLIT_BILL -> s.toolSplitBill
        SCHEDULES -> s.toolSchedules
    }
}

@Composable
fun FinanceHubScreen(
    selectedTool: FinanceTool,
    onSelectTool: (FinanceTool) -> Unit,
    summary: LedgerSummary,
    partiesState: UiState<SyncSnapshot<KhataParty>>,
    transactionsState: UiState<SyncSnapshot<LedgerTransaction>>,
    schedulesState: UiState<SyncSnapshot<PaymentSchedule>>,
    cashCounts: Map<Long, Int>,
    cashTargetRaw: String,
    cashOtherPlusRaw: String,
    cashOtherMinusRaw: String,
    appLanguage: com.example.ui.i18n.AppLanguage,
    isOnline: Boolean,
    isCloudSignedIn: Boolean,
    isSyncing: Boolean,
    currencySymbol: String,
    prefilledAmountFromCalc: String?,
    onConsumePrefilledAmount: () -> Unit,
    onSendToKhata: (String) -> Unit,
    onSendToCalculator: (String) -> Unit,
    onOpenSyncSettings: () -> Unit,
    onAddParty: (String, String?, com.example.data.PartyCategory, String?) -> Unit,
    onDeleteParty: (KhataParty, List<LedgerTransaction>) -> Unit,
    onAddTransaction: (KhataParty?, TxType, String, String, String?, Long) -> Boolean,
    onDeleteTransaction: (LedgerTransaction) -> Unit,
    onCashCountChange: (Long, Int) -> Unit,
    onCashIncrement: (Long, Int) -> Unit,
    onCashTargetChange: (String) -> Unit,
    onCashOtherPlusChange: (String) -> Unit,
    onCashOtherMinusChange: (String) -> Unit,
    onCashReset: () -> Unit,
    onAddSchedule: (String, KhataParty?, String, ScheduleDirection, ScheduleFrequency, Int, CalendarDate, Int) -> Boolean,
    onMarkSchedulePaid: (PaymentSchedule, List<KhataParty>) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val partyList = (partiesState as? UiState.Success)?.data?.items.orEmpty()
    val s = LocalAppStrings.current

    val isCashCount = selectedTool == FinanceTool.CASH_COUNT

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = if (isCashCount) 2.dp else 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FinanceTool.entries.forEach { tool ->
                FilterChip(
                    selected = selectedTool == tool,
                    onClick = { onSelectTool(tool) },
                    label = { Text(tool.localizedLabel(s), maxLines = 1) },
                    modifier = Modifier
                        .then(if (isCashCount) Modifier.padding(vertical = 0.dp) else Modifier)
                        .testTag("finance_tool_${tool.name.lowercase()}")
                )
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTool) {
                FinanceTool.KHATA -> LedgerScreen(
                    summary = summary,
                    partiesState = partiesState,
                    transactionsState = transactionsState,
                    isOnline = isOnline,
                    isCloudSignedIn = isCloudSignedIn,
                    isSyncing = isSyncing,
                    onOpenSyncSettings = onOpenSyncSettings,
                    currencySymbol = currencySymbol,
                    prefilledAmountFromCalc = prefilledAmountFromCalc,
                    onConsumePrefilledAmount = onConsumePrefilledAmount,
                    onAddParty = onAddParty,
                    onDeleteParty = onDeleteParty,
                    onAddTransaction = onAddTransaction,
                    onDeleteTransaction = onDeleteTransaction,
                    onShowMessage = onShowMessage
                )
                FinanceTool.CASH_COUNT -> CashCounterScreen(
                    currencySymbol = currencySymbol,
                    appLanguage = appLanguage,
                    counts = cashCounts,
                    targetRaw = cashTargetRaw,
                    otherPlusRaw = cashOtherPlusRaw,
                    otherMinusRaw = cashOtherMinusRaw,
                    onCountChange = onCashCountChange,
                    onIncrement = onCashIncrement,
                    onTargetChange = onCashTargetChange,
                    onOtherPlusChange = onCashOtherPlusChange,
                    onOtherMinusChange = onCashOtherMinusChange,
                    onReset = onCashReset,
                    onSaveCashEntry = { isCashIn, amountPlain, note, txDateEpochMs ->
                        onAddTransaction(
                            null,
                            if (isCashIn) TxType.GOT else TxType.GAVE,
                            amountPlain,
                            "Cash Counter",
                            note,
                            txDateEpochMs
                        )
                    },
                    onViewEntries = { onSelectTool(FinanceTool.KHATA) },
                    onSendToCalculator = onSendToCalculator,
                    onShowMessage = onShowMessage
                )
                FinanceTool.GST -> GstCalculatorPane(
                    currencySymbol = currencySymbol,
                    onSendToLedger = onSendToKhata
                )
                FinanceTool.DISCOUNT_PROFIT -> DiscountAndProfitPane(
                    currencySymbol = currencySymbol
                )
                FinanceTool.EMI_SIP_FD -> EmiSipFdPane(
                    currencySymbol = currencySymbol
                )
                FinanceTool.SPLIT_BILL -> SplitBillPane(
                    currencySymbol = currencySymbol
                )
                FinanceTool.SCHEDULES -> SchedulesTabContent(
                    schedulesState = schedulesState,
                    parties = partyList,
                    currencySymbol = currencySymbol,
                    onAddSchedule = onAddSchedule,
                    onMarkSchedulePaid = onMarkSchedulePaid,
                    onDeleteSchedule = onDeleteSchedule
                )
            }
        }
    }
}
