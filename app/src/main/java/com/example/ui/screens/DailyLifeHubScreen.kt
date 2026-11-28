package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.CurrencyFormatter
import com.example.data.CurrencyRateService
import com.example.data.CurrencyRatesSnapshot
import com.example.data.LedgerTransaction
import com.example.data.SyncSnapshot
import com.example.data.TxType
import com.example.domain.CalendarDate
import com.example.domain.ScientificCalculatorEngine
import com.example.domain.VoiceMathParser
import com.example.share.ReceiptExportEngine
import com.example.ui.components.ShareStatementSheet
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PayableRose
import com.example.ui.theme.ReceivableEmerald
import com.example.ui.viewmodel.LedgerSummary
import com.example.ui.viewmodel.UiState
import java.util.Locale

enum class DailyLifeTool(val label: String) {
    HISAAB_BOOK("Hisaab Book"),
    VOICE_CALC("Voice Calc"),
    CURRENCY("Currency Converter");

    fun localizedLabel(s: AppStrings): String = when (this) {
        HISAAB_BOOK -> s.toolHisaabBook
        VOICE_CALC -> s.toolVoiceCalc
        CURRENCY -> s.toolCurrency
    }
}

@Composable
fun DailyLifeHubScreen(
    selectedTool: DailyLifeTool,
    onSelectTool: (DailyLifeTool) -> Unit,
    appLanguage: AppLanguage = AppLanguage.ENGLISH,
    summary: LedgerSummary,
    transactionsState: UiState<SyncSnapshot<LedgerTransaction>>,
    currencySymbol: String,
    currencyRates: CurrencyRatesSnapshot,
    isRefreshingRates: Boolean,
    onRefreshCurrencyRates: () -> Unit,
    onSaveQuickHisaab: (note: String, amountRaw: String, isCashIn: Boolean) -> Boolean,
    onDeleteTransaction: (LedgerTransaction) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DailyLifeTool.entries.forEach { tool ->
                FilterChip(
                    selected = selectedTool == tool,
                    onClick = { onSelectTool(tool) },
                    label = { Text(tool.localizedLabel(s)) },
                    modifier = Modifier.testTag("daily_tool_${tool.name.lowercase()}")
                )
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTool) {
                DailyLifeTool.HISAAB_BOOK -> HisaabBookPane(
                    summary = summary,
                    transactionsState = transactionsState,
                    currencySymbol = currencySymbol,
                    onSaveQuickHisaab = onSaveQuickHisaab,
                    onDeleteTransaction = onDeleteTransaction,
                    onShowMessage = onShowMessage
                )
                DailyLifeTool.VOICE_CALC -> VoiceCalculatorPane(
                    appLanguage = appLanguage,
                    currencySymbol = currencySymbol,
                    onSaveToHisaabBook = { note, amt ->
                        if (onSaveQuickHisaab(note, amt, false)) {
                            onSelectTool(DailyLifeTool.HISAAB_BOOK)
                        }
                    },
                    onShowMessage = onShowMessage
                )
                DailyLifeTool.CURRENCY -> CurrencyConverterPane(
                    snapshot = currencyRates,
                    isRefreshing = isRefreshingRates,
                    onRefresh = onRefreshCurrencyRates
                )
            }
        }
    }
}

@Composable
private fun HisaabBookPane(
    summary: LedgerSummary,
    transactionsState: UiState<SyncSnapshot<LedgerTransaction>>,
    currencySymbol: String,
    onSaveQuickHisaab: (String, String, Boolean) -> Boolean,
    onDeleteTransaction: (LedgerTransaction) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val s = LocalAppStrings.current
    var noteText by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var isCashIn by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }

    val allTxs = (transactionsState as? UiState.Success)?.data?.items.orEmpty()
    val hisaabNotes = remember(allTxs) {
        allTxs.filter { it.category == "Hisaab Book" || !it.note.isNullOrBlank() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.EditNote, null, tint = MaterialTheme.colorScheme.primary)
                        Text(s.quickHisaabBookTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedButton(
                        onClick = { showShareSheet = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(s.shareBtn)
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !isCashIn,
                        onClick = { isCashIn = false },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text(s.kharchOut) }
                    SegmentedButton(
                        selected = isCashIn,
                        onClick = { isCashIn = true },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text(s.aamdaniIn) }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Bijli bill", "Doodh", "Ration", "Chai-Nashta", "Petrol", "Sabzi").forEach { preset ->
                        FilterChip(
                            selected = noteText == preset,
                            onClick = { noteText = preset },
                            label = { Text(preset) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it.take(80) },
                        label = { Text(s.noteHint) },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f).testTag("hisaab_note_input")
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() || it == '.' }
                            if (clean.count { it == '.' } <= 1) amountText = clean
                        },
                        label = { Text("${s.amtShortLabel} ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.9f).testTag("hisaab_amount_input")
                    )
                }

                Button(
                    onClick = {
                        if (onSaveQuickHisaab(noteText, amountText, isCashIn)) {
                            noteText = ""
                            amountText = ""
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("hisaab_save_button")
                ) {
                    Icon(Icons.Rounded.BookmarkAdd, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(s.saveHisaabBookBtn)
                }
            }
        }

        if (hisaabNotes.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = s.noHisaabNotes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(hisaabNotes, key = { it.id }) { tx ->
                    val isGot = tx.txTypeEnum() == TxType.GOT
                    val dateStr = CalendarDate.fromLocalEpochMillis(tx.txDateEpochMs).formatDisplay()
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.note?.takeIf { it.isNotBlank() } ?: tx.partyName ?: tx.category,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "$dateStr • ${tx.category}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = (if (isGot) "+" else "−") + CurrencyFormatter.formatCents(tx.amountCents, currencySymbol),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (isGot) ReceivableEmerald else PayableRose
                            )
                            IconButton(onClick = { onDeleteTransaction(tx) }) {
                                Icon(Icons.Rounded.DeleteOutline, "Delete entry", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showShareSheet) {
        val doc = remember(summary, hisaabNotes, currencySymbol) {
            ReceiptExportEngine.fromLedger(summary, hisaabNotes, currencySymbol)
        }
        ShareStatementSheet(
            data = doc,
            onMessage = onShowMessage,
            onDismiss = { showShareSheet = false }
        )
    }
}

@Composable
private fun VoiceCalculatorPane(
    appLanguage: AppLanguage,
    currencySymbol: String,
    onSaveToHisaabBook: (note: String, amount: String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val s = LocalAppStrings.current
    var spokenText by remember { mutableStateOf("1200 ka 10% discount") }
    var isListening by remember { mutableStateOf(false) }

    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.forLanguageTag(appLanguage.speechLocaleTag)
            }
        }
        engine
    }
    DisposableEffect(appLanguage) {
        tts.language = Locale.forLanguageTag(appLanguage.speechLocaleTag)
        onDispose { }
    }
    DisposableEffect(Unit) {
        onDispose { tts.shutdown() }
    }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }
    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isListening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) {
                isListening = false
                onShowMessage("Mic couldn't hear clearly — tap mic again or type below")
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = matches?.firstOrNull()
                if (!best.isNullOrBlank()) {
                    spokenText = best
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) spokenText = partial
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose { speechRecognizer?.destroy() }
    }

    val startVoiceCapture = {
        if (speechRecognizer == null) {
            onShowMessage("Voice recognition service unavailable on this device; type your phrase below")
        } else {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, appLanguage.speechLocaleTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Bolo: 1200 ka 10% discount")
            }
            isListening = true
            speechRecognizer.startListening(intent)
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceCapture()
        } else {
            onShowMessage("Microphone permission denied; type your query below")
        }
    }

    val result = remember(spokenText) { VoiceMathParser.parseAndEvaluate(spokenText) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(s.voiceCalcTitle, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = s.voiceCalcSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = {
                        if (isListening) {
                            speechRecognizer?.stopListening()
                            isListening = false
                        } else {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) startVoiceCapture() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("voice_mic_button")
                ) {
                    Icon(if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic, null)
                    Spacer(Modifier.size(8.dp))
                    Text(if (isListening) s.listeningTapStop else s.tapMicSpeak)
                }

                OutlinedTextField(
                    value = spokenText,
                    onValueChange = { spokenText = it },
                    label = { Text(s.spokenQueryLabel) },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("voice_text_input")
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "1200 ka 10% discount",
                        "500 me 18% gst jodo",
                        "250 guna 4",
                        "2000 ka 15%"
                    ).forEach { chip ->
                        FilterChip(
                            selected = spokenText == chip,
                            onClick = { spokenText = chip },
                            label = { Text(chip) }
                        )
                    }
                }

                Surface(
                    color = if (result.isError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (result.interpretedFormula.isNotBlank()) {
                            Text(
                                text = result.interpretedFormula,
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (!result.isError) "= $currencySymbol${result.answerText}" else result.answerText,
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (result.isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f).testTag("voice_answer_text")
                            )
                            if (!result.isError) {
                                IconButton(onClick = {
                                    tts.speak("Answer is ${result.answerText}", TextToSpeech.QUEUE_FLUSH, null, "voice_ans")
                                }) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Speak answer")
                                }
                            }
                        }
                        Text(result.detailNote, style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (!result.isError && result.numericAnswer != null && result.numericAnswer > 0.0) {
                    OutlinedButton(
                        onClick = {
                            onSaveToHisaabBook(
                                spokenText.take(60),
                                ScientificCalculatorEngine.formatResult(result.numericAnswer)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(s.saveResultHisaabBtn)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun CurrencyConverterPane(
    snapshot: CurrencyRatesSnapshot,
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    val s = LocalAppStrings.current
    var amountText by remember { mutableStateOf("100") }
    var fromCode by remember { mutableStateOf("USD") }
    var toCode by remember { mutableStateOf("INR") }

    val amount = amountText.toDoubleOrNull() ?: 0.0
    val converted = remember(amount, fromCode, toCode, snapshot) {
        CurrencyRateService.convert(amount, fromCode, toCode, snapshot.ratesFromUsd)
    }
    val toInfo = CurrencyRateService.SUPPORTED_CURRENCIES.firstOrNull { it.code == toCode }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CurrencyExchange, null, tint = MaterialTheme.colorScheme.primary)
                        Text(s.currencyConverterTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedButton(
                        onClick = onRefresh,
                        enabled = !isRefreshing,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("refresh_currency_rates")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.size(6.dp))
                        Text(s.liveRateBtn)
                    }
                }

                Text(
                    text = if (snapshot.isLiveFetched) "Live/Cached: ${snapshot.lastUpdatedLabel}" else snapshot.lastUpdatedLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        val clean = raw.filter { it.isDigit() || it == '.' }
                        if (clean.count { it == '.' } <= 1) amountText = clean
                    },
                    label = { Text("${s.amountLabel} ($fromCode)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("currency_amount_input")
                )

                Text(s.fromCurrency, style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CurrencyRateService.SUPPORTED_CURRENCIES.forEach { info ->
                        FilterChip(
                            selected = fromCode == info.code,
                            onClick = { fromCode = info.code },
                            label = { Text("${info.symbol} ${info.code}") }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.toCurrency, style = MaterialTheme.typography.labelMedium)
                    IconButton(onClick = {
                        val tmp = fromCode
                        fromCode = toCode
                        toCode = tmp
                    }) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap currencies", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CurrencyRateService.SUPPORTED_CURRENCIES.forEach { info ->
                        FilterChip(
                            selected = toCode == info.code,
                            onClick = { toCode = info.code },
                            label = { Text("${info.symbol} ${info.code}") }
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("$amountText $fromCode =", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "${toInfo?.symbol.orEmpty()}${String.format(Locale.US, "%,.2f", converted)} $toCode",
                            style = MaterialTheme.typography.headlineMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                HorizontalDivider()
                Text(s.allCurrenciesComparison, style = MaterialTheme.typography.labelMedium)
                CurrencyRateService.SUPPORTED_CURRENCIES.filter { it.code != fromCode }.forEach { target ->
                    val valInTarget = CurrencyRateService.convert(amount, fromCode, target.code, snapshot.ratesFromUsd)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${target.name} (${target.code})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "${target.symbol}${String.format(Locale.US, "%,.2f", valInTarget)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
