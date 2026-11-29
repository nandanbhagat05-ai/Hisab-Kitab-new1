package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CalcHistoryEntry
import com.example.data.CurrencyFormatter
import com.example.data.CurrencyRateService
import com.example.data.CurrencyRatesSnapshot
import com.example.data.HisabCalcRepository
import com.example.data.KhataParty
import com.example.data.LedgerTransaction
import com.example.data.PartyCategory
import com.example.data.PaymentSchedule
import com.example.data.ScheduleDirection
import com.example.data.SyncSnapshot
import com.example.data.TxType
import com.example.data.UserPreferencesRepository
import com.example.domain.AngleMode
import com.example.domain.CalendarDate
import com.example.domain.EvalResult
import com.example.domain.ScheduleFrequency
import com.example.domain.ScientificCalculatorEngine
import com.example.ui.i18n.AppLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class CalculatorUiState(
    val expression: String = "",
    val livePreview: String = "",
    val lastExpression: String = "",
    val lastAnswer: Double = 0.0,
    val lastAnswerFormatted: String = "0",
    val memoryValue: Double = 0.0,
    val angleMode: AngleMode = AngleMode.DEG,
    val scientificExpanded: Boolean = true,
    val errorText: String? = null,
    val justEvaluated: Boolean = false
)

data class LedgerSummary(
    val totalReceivableCents: Long = 0L,
    val totalPayableCents: Long = 0L,
    val todayCashInCents: Long = 0L,
    val todayCashOutCents: Long = 0L,
    val totalCashInCents: Long = 0L,
    val totalCashOutCents: Long = 0L,
    val pendingSyncCount: Int = 0
)

class HisabCalcViewModel(
    private val repository: HisabCalcRepository,
    private val preferencesRepository: UserPreferencesRepository,
    onlineStatusFlow: Flow<Boolean>
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val isOnline: StateFlow<Boolean> = onlineStatusFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = true
    )

    val isSyncing: StateFlow<Boolean> = (repository.isSyncing ?: MutableStateFlow(false))

    val currencySymbol: StateFlow<String> = preferencesRepository.currencySymbol.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = "₹"
    )

    val calcSoundEnabled: StateFlow<Boolean> = preferencesRepository.calcSoundEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = true
    )

    val appLanguage: StateFlow<AppLanguage> = preferencesRepository.appLanguage.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = AppLanguage.ENGLISH
    )

    val currencyRatesState: StateFlow<CurrencyRatesSnapshot> = preferencesRepository.currencyRatesCache.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CurrencyRateService.parseRatesCache(null)
    )

    private val _isRefreshingRates = MutableStateFlow(false)
    val isRefreshingRates: StateFlow<Boolean> = _isRefreshingRates.asStateFlow()

    private val _calculatorState = MutableStateFlow(CalculatorUiState())
    val calculatorState: StateFlow<CalculatorUiState> = _calculatorState.asStateFlow()

    private val _cashCounts = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val cashCounts: StateFlow<Map<Long, Int>> = _cashCounts.asStateFlow()

    private val _cashTargetRaw = MutableStateFlow("")
    val cashTargetRaw: StateFlow<String> = _cashTargetRaw.asStateFlow()

    private val _cashOtherPlusRaw = MutableStateFlow("")
    val cashOtherPlusRaw: StateFlow<String> = _cashOtherPlusRaw.asStateFlow()

    private val _cashOtherMinusRaw = MutableStateFlow("")
    val cashOtherMinusRaw: StateFlow<String> = _cashOtherMinusRaw.asStateFlow()

    val calcHistoryState: StateFlow<UiState<SyncSnapshot<CalcHistoryEntry>>> =
        wrapStream(repository.observeCalcHistory(), "calc_history")

    val partiesState: StateFlow<UiState<SyncSnapshot<KhataParty>>> =
        wrapStream(repository.observeParties(), "khata_parties")

    val transactionsState: StateFlow<UiState<SyncSnapshot<LedgerTransaction>>> =
        wrapStream(repository.observeTransactions(), "ledger_transactions")

    val schedulesState: StateFlow<UiState<SyncSnapshot<PaymentSchedule>>> =
        wrapStream(repository.observeSchedules(), "payment_schedules")

    val ledgerSummary: StateFlow<LedgerSummary> = combine(
        partiesState,
        transactionsState
    ) { partiesUi, txUi ->
        val parties = (partiesUi as? UiState.Success)?.data?.items.orEmpty()
        val transactions = (txUi as? UiState.Success)?.data?.items.orEmpty()

        val receivable = parties.filter { it.netBalanceCents > 0L }.sumOf { it.netBalanceCents }
        val payable = parties.filter { it.netBalanceCents < 0L }.sumOf { abs(it.netBalanceCents) }

        val todayIso = CalendarDate.today().toIso()
        val todayTxs = transactions.filter {
            CalendarDate.fromLocalEpochMillis(it.txDateEpochMs).toIso() == todayIso
        }
        val todayIn = todayTxs.filter { it.txTypeEnum() == TxType.GOT }.sumOf { it.amountCents }
        val todayOut = todayTxs.filter { it.txTypeEnum() == TxType.GAVE }.sumOf { it.amountCents }
        val totalIn = transactions.filter { it.txTypeEnum() == TxType.GOT }.sumOf { it.amountCents }
        val totalOut = transactions.filter { it.txTypeEnum() == TxType.GAVE }.sumOf { it.amountCents }

        LedgerSummary(
            totalReceivableCents = receivable,
            totalPayableCents = payable,
            todayCashInCents = todayIn,
            todayCashOutCents = todayOut,
            totalCashInCents = totalIn,
            totalCashOutCents = totalOut,
            pendingSyncCount = 0
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = LedgerSummary()
    )

    init {
        viewModelScope.launch {
            preferencesRepository.angleMode.collect { savedMode ->
                _calculatorState.update { state ->
                    if (state.angleMode == savedMode) state
                    else recomputePreview(state.copy(angleMode = savedMode))
                }
            }
        }
    }

    private fun <T> wrapStream(flow: Flow<T>, label: String): StateFlow<UiState<T>> {
        return flow
            .map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing $label", error)
                emit(UiState.Error(error.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
    }

    fun triggerCloudSync(showToast: Boolean = true) {
        viewModelScope.launch {
            val res = repository.syncWithCloudIfSignedIn()
            if (showToast) {
                res.onSuccess { _events.tryEmit("Cloud sync complete") }
                    .onFailure { _events.tryEmit(it.localizedMessage ?: "Cloud sync failed") }
            }
        }
    }

    // --- BACKUP ---

    suspend fun generateBackupJson(): Result<String> = repository.exportBackupJson()

    fun importBackupJson(jsonText: String) {
        viewModelScope.launch {
            val res = repository.importBackupJson(jsonText)
            res.onSuccess { count -> _events.tryEmit("Imported $count records") }
                .onFailure { _events.tryEmit("Invalid backup file") }
        }
    }

    // --- CALCULATOR ACTIONS ---

    fun onCalcInput(token: String) {
        _calculatorState.update { state ->
            val isBinaryOp = token in setOf("+", "−", "×", "÷", "^")
            val isPostfix = token in setOf("!", "%", "^2", "^3")
            val nextExpr = if (state.justEvaluated) {
                if (isBinaryOp || isPostfix) {
                    state.lastAnswerFormatted + token
                } else {
                    token
                }
            } else {
                state.expression + token
            }
            recomputePreview(
                state.copy(
                    expression = nextExpr,
                    errorText = null,
                    justEvaluated = false
                )
            )
        }
    }

    fun onReciprocalInput() {
        _calculatorState.update { state ->
            val current = state.expression.ifEmpty { state.lastAnswerFormatted }
            val nextExpr = "1÷($current)"
            recomputePreview(state.copy(expression = nextExpr, errorText = null, justEvaluated = false))
        }
    }

    fun onToggleSign() {
        _calculatorState.update { state ->
            val expr = state.expression
            if (expr.isEmpty()) return@update state
            val next = if (expr.startsWith("-(") && expr.endsWith(")")) {
                expr.removePrefix("-(").removeSuffix(")")
            } else if (expr.startsWith("-")) {
                expr.drop(1)
            } else {
                "-($expr)"
            }
            recomputePreview(state.copy(expression = next, errorText = null, justEvaluated = false))
        }
    }

    fun onBackspace() {
        _calculatorState.update { state ->
            if (state.expression.isEmpty()) return@update state
            val trimmed = removeLastLogicalToken(state.expression)
            recomputePreview(
                state.copy(
                    expression = trimmed,
                    errorText = null,
                    justEvaluated = false
                )
            )
        }
    }

    fun onClear() {
        _calculatorState.update { state ->
            state.copy(
                expression = "",
                livePreview = "",
                errorText = null,
                justEvaluated = false
            )
        }
    }

    fun onToggleAngleMode() {
        val nextMode = if (_calculatorState.value.angleMode == AngleMode.DEG) AngleMode.RAD else AngleMode.DEG
        _calculatorState.update { state ->
            recomputePreview(state.copy(angleMode = nextMode, errorText = null))
        }
        viewModelScope.launch {
            preferencesRepository.setAngleMode(nextMode)
        }
    }

    fun onToggleScientific() {
        _calculatorState.update { it.copy(scientificExpanded = !it.scientificExpanded) }
    }

    fun onMemoryClear() {
        _calculatorState.update { it.copy(memoryValue = 0.0) }
        _events.tryEmit("Memory cleared")
    }

    fun onMemoryRecall() {
        val formatted = ScientificCalculatorEngine.formatResult(_calculatorState.value.memoryValue)
        onCalcInput(formatted)
    }

    fun onMemoryAdd() {
        val currentVal = resolveCurrentNumericValue() ?: return
        _calculatorState.update { it.copy(memoryValue = it.memoryValue + currentVal) }
        _events.tryEmit("Added to memory")
    }

    fun onMemorySubtract() {
        val currentVal = resolveCurrentNumericValue() ?: return
        _calculatorState.update { it.copy(memoryValue = it.memoryValue - currentVal) }
        _events.tryEmit("Subtracted from memory")
    }

    private fun resolveCurrentNumericValue(): Double? {
        val state = _calculatorState.value
        val target = state.expression.ifBlank { return state.lastAnswer }
        return when (val eval = ScientificCalculatorEngine.evaluate(target, state.angleMode, state.lastAnswer)) {
            is EvalResult.Success -> eval.value
            is EvalResult.Error -> {
                _events.tryEmit(eval.message)
                null
            }
        }
    }

    fun onEvaluateAndSave() {
        val state = _calculatorState.value
        val expr = state.expression.trim()
        if (expr.isEmpty()) return

        when (val result = ScientificCalculatorEngine.evaluate(expr, state.angleMode, state.lastAnswer)) {
            is EvalResult.Success -> {
                _calculatorState.update {
                    it.copy(
                        expression = result.formatted,
                        livePreview = "",
                        lastExpression = expr,
                        lastAnswer = result.value,
                        lastAnswerFormatted = result.formatted,
                        errorText = null,
                        justEvaluated = true
                    )
                }
                if (expr != result.formatted) {
                    viewModelScope.launch {
                        repository.saveCalcHistory(
                            expression = expr,
                            result = result.formatted,
                            angleMode = state.angleMode.name
                        )
                    }
                }
            }
            is EvalResult.Error -> {
                _calculatorState.update {
                    it.copy(errorText = result.message, livePreview = "")
                }
            }
        }
    }

    fun onUseHistoryItem(entry: CalcHistoryEntry, loadResultOnly: Boolean) {
        _calculatorState.update { state ->
            val valueToLoad = if (loadResultOnly) entry.result else entry.expression
            val nextExpr = if (state.justEvaluated || state.expression.isEmpty()) {
                valueToLoad
            } else {
                state.expression + valueToLoad
            }
            recomputePreview(
                state.copy(
                    expression = nextExpr,
                    errorText = null,
                    justEvaluated = false
                )
            )
        }
    }

    fun onDeleteHistoryEntry(entryId: String) {
        viewModelScope.launch {
            val res = repository.deleteCalcHistoryEntry(entryId)
            res.onFailure { _events.tryEmit("Unable to remove history item") }
        }
    }

    fun onClearHistory(entries: List<CalcHistoryEntry>) {
        viewModelScope.launch {
            val res = repository.clearCalcHistory(entries.map { it.id })
            res.onSuccess { _events.tryEmit("Calculation history cleared") }
                .onFailure { _events.tryEmit("Unable to clear history") }
        }
    }

    private fun recomputePreview(state: CalculatorUiState): CalculatorUiState {
        val expr = state.expression.trim()
        if (expr.isEmpty()) return state.copy(livePreview = "")
        val res = ScientificCalculatorEngine.evaluate(expr, state.angleMode, state.lastAnswer)
        val preview = when (res) {
            is EvalResult.Success -> if (res.formatted == expr) "" else "= ${res.formatted}"
            is EvalResult.Error -> ""
        }
        return state.copy(livePreview = preview)
    }

    private fun removeLastLogicalToken(expr: String): String {
        val suffixes = listOf(
            "asin(", "acos(", "atan(", "sqrt(", "cbrt(",
            "sin(", "cos(", "tan(", "log(", "abs(", "exp(",
            "ln(", "10^(", "e^(", "Ans", "√(", "∛("
        )
        for (s in suffixes) {
            if (expr.endsWith(s)) {
                return expr.dropLast(s.length)
            }
        }
        return expr.dropLast(1)
    }

    // --- CASH DENOMINATION CALCULATOR ACTIONS ---

    fun onCashCountChanged(denomCents: Long, newCount: Int) {
        val safe = newCount.coerceIn(0, 999_999)
        _cashCounts.update { current ->
            if (safe == 0) current - denomCents else current + (denomCents to safe)
        }
    }

    fun onIncrementCashDenom(denomCents: Long, delta: Int) {
        _cashCounts.update { current ->
            val updated = ((current[denomCents] ?: 0) + delta).coerceIn(0, 999_999)
            if (updated == 0) current - denomCents else current + (denomCents to updated)
        }
    }

    fun onCashTargetChanged(raw: String) {
        _cashTargetRaw.value = raw
    }

    fun onCashOtherPlusChanged(raw: String) {
        _cashOtherPlusRaw.value = raw
    }

    fun onCashOtherMinusChanged(raw: String) {
        _cashOtherMinusRaw.value = raw
    }

    fun onResetCashCounter() {
        _cashCounts.value = emptyMap()
        _cashTargetRaw.value = ""
        _cashOtherPlusRaw.value = ""
        _cashOtherMinusRaw.value = ""
        _events.tryEmit("Cash counter cleared")
    }

    fun loadValueIntoCalculator(rawValue: String) {
        if (rawValue.isBlank()) return
        _calculatorState.update { state ->
            recomputePreview(
                state.copy(
                    expression = rawValue,
                    errorText = null,
                    justEvaluated = false
                )
            )
        }
    }

    fun emitMessage(message: String) {
        _events.tryEmit(message)
    }

    // --- PREFERENCES ---

    fun setCurrencySymbol(symbol: String) {
        viewModelScope.launch {
            preferencesRepository.setCurrencySymbol(symbol)
        }
    }

    fun toggleCalcSound() {
        val next = !calcSoundEnabled.value
        viewModelScope.launch {
            preferencesRepository.setCalcSoundEnabled(next)
        }
        _events.tryEmit(if (next) "Dialpad sound ON" else "Dialpad sound muted")
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesRepository.setAppLanguage(language)
        }
    }

    fun refreshCurrencyRates() {
        if (_isRefreshingRates.value) return
        viewModelScope.launch {
            _isRefreshingRates.value = true
            val res = CurrencyRateService.fetchLiveUsdRates()
            res.onSuccess { snapshot ->
                preferencesRepository.saveCurrencyRates(snapshot)
                _events.tryEmit("Live currency rates updated")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Offline: using saved rates")
            }
            _isRefreshingRates.value = false
        }
    }

    fun saveQuickHisaab(note: String, amountRaw: String, isCashIn: Boolean): Boolean {
        val cleanNote = note.trim()
        if (cleanNote.isEmpty()) {
            _events.tryEmit("Enter a note (e.g. Bijli bill)")
            return false
        }
        return addTransaction(
            party = null,
            txType = if (isCashIn) TxType.GOT else TxType.GAVE,
            amountRaw = amountRaw,
            category = "Hisaab Book",
            note = cleanNote,
            txDateEpochMs = System.currentTimeMillis()
        )
    }

    // --- KHATABOOK & HISABKITAB ACTIONS ---

    fun addParty(name: String, phone: String?, category: PartyCategory, notes: String?) {
        viewModelScope.launch {
            val res = repository.addParty(name, phone, category, notes)
            res.onSuccess { _events.tryEmit("Added $name to Khatabook") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to add party") }
        }
    }

    fun deleteParty(party: KhataParty, partyTransactions: List<LedgerTransaction>) {
        viewModelScope.launch {
            val res = repository.deleteParty(party.id, partyTransactions.map { it.id })
            res.onSuccess { _events.tryEmit("Deleted ${party.name}") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to delete party") }
        }
    }

    fun addTransaction(
        party: KhataParty?,
        txType: TxType,
        amountRaw: String,
        category: String,
        note: String?,
        txDateEpochMs: Long
    ): Boolean {
        val cents = CurrencyFormatter.parseAmountToCents(amountRaw)
        if (cents == null) {
            _events.tryEmit("Enter a valid positive amount")
            return false
        }
        viewModelScope.launch {
            val res = repository.addTransaction(
                party = party,
                txType = txType,
                amountCents = cents,
                category = category,
                note = note,
                txDateEpochMs = txDateEpochMs
            )
            res.onSuccess {
                val label = if (txType == TxType.GAVE) "Recorded You Gave" else "Recorded You Got"
                _events.tryEmit(label)
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Failed to save transaction")
            }
        }
        return true
    }

    fun deleteTransaction(tx: LedgerTransaction) {
        viewModelScope.launch {
            val res = repository.deleteTransaction(tx)
            res.onSuccess { _events.tryEmit("Transaction deleted") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to delete transaction") }
        }
    }

    // --- RECURRING PAYMENT SCHEDULES ---

    fun addPaymentSchedule(
        title: String,
        party: KhataParty?,
        amountRaw: String,
        direction: ScheduleDirection,
        frequency: ScheduleFrequency,
        customIntervalDays: Int,
        startDate: CalendarDate,
        totalInstallments: Int
    ): Boolean {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            _events.tryEmit("Enter a schedule title")
            return false
        }
        val cents = CurrencyFormatter.parseAmountToCents(amountRaw)
        if (cents == null) {
            _events.tryEmit("Enter a valid positive amount")
            return false
        }
        viewModelScope.launch {
            val res = repository.addPaymentSchedule(
                title = cleanTitle,
                party = party,
                amountCents = cents,
                direction = direction,
                frequency = frequency,
                customIntervalDays = customIntervalDays.toLong(),
                startDateIso = startDate.toIso(),
                totalInstallments = totalInstallments.toLong()
            )
            res.onSuccess { _events.tryEmit("Payment schedule saved") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save schedule") }
        }
        return true
    }

    fun markSchedulePaid(schedule: PaymentSchedule, parties: List<KhataParty>) {
        viewModelScope.launch {
            val linkedExists = schedule.partyId != null && parties.any { it.id == schedule.partyId }
            val res = repository.markSchedulePaidAndLog(schedule, linkedExists)
            res.onSuccess { _events.tryEmit("Logged installment & updated next due date") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to mark paid") }
        }
    }

    fun deleteSchedule(scheduleId: String) {
        viewModelScope.launch {
            val res = repository.deleteSchedule(scheduleId)
            res.onSuccess { _events.tryEmit("Schedule removed") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to remove schedule") }
        }
    }

    companion object {
        private const val TAG = "HisabCalcVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
